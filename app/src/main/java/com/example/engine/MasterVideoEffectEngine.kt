package com.example.engine

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.AppliedEffectConfig
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Unified procedural renderer for Zuvio Cut Ultimate Master Pack video effects.
 * Guarantees identical animation timing and visual output between real-time preview and export
 * using normalized cycle progress derived from `(timeMs % durationMs) / durationMs`.
 *
 * Handles `canvas2d` and `shader-filter` directly and delegates `blend-overlay`,
 * `overlay-particles`, and `ui-overlay` to [MasterVideoEffectOverlays].
 */
object MasterVideoEffectEngine {

    fun canRender(effect: AppliedEffectConfig): Boolean = effect.engine.isNotBlank()

    fun render(
        canvas: Canvas,
        sourceFrame: Bitmap,
        dst: RectF,
        width: Float,
        height: Float,
        effect: AppliedEffectConfig,
        colorMatrix: ColorMatrix?,
        timeMs: Long,
        intensity: Float
    ) {
        val durMs = effect.durationMs.coerceIn(100L, 12000L)
        val safeTime = timeMs.coerceAtLeast(0L)
        val rawPhase = ((safeTime % durMs).toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
        val phase = if (effect.direction == com.example.model.MotionDirection.DOWN) 1f - rawPhase else rawPhase
        val envelope = when (effect.animateMode) {
            com.example.model.AnimatePlacementMode.ON_ENTER -> easeOutCubic(rawPhase)
            com.example.model.AnimatePlacementMode.ON_EXIT -> easeOutCubic(1f - rawPhase)
            com.example.model.AnimatePlacementMode.BOTH -> when {
                rawPhase < 0.25f -> easeInOut(rawPhase / 0.25f)
                rawPhase > 0.75f -> easeInOut((1f - rawPhase) / 0.25f)
                else -> 1f
            }
            com.example.model.AnimatePlacementMode.WHOLE_CLIP -> 1f
        }
        val effectiveIntensity = (intensity * envelope.coerceIn(0.15f, 1f)).coerceIn(0.05f, 1f)
        val tSec = safeTime / 1000f
        val params = parseParams(effect.paramsJson)
        val fxType = effect.fxType.lowercase()

        when (effect.engine.lowercase()) {
            "canvas2d" -> renderCanvas2D(canvas, sourceFrame, dst, width, height, fxType, params, colorMatrix, phase, tSec, effectiveIntensity)
            "shader-filter" -> renderShaderFilter(canvas, sourceFrame, dst, width, height, fxType, params, colorMatrix, phase, tSec, effectiveIntensity)
            "blend-overlay" -> MasterVideoEffectOverlays.renderBlendOverlay(canvas, sourceFrame, dst, width, height, fxType, params, colorMatrix, phase, tSec, effectiveIntensity, effect.accentColorArgb.toInt(), effect.secondaryColorArgb.toInt())
            "overlay-particles" -> MasterVideoEffectOverlays.renderParticlesOverlay(canvas, sourceFrame, dst, width, height, fxType, params, colorMatrix, phase, tSec, effectiveIntensity, effect.accentColorArgb.toInt())
            "ui-overlay" -> MasterVideoEffectOverlays.renderUiOverlay(canvas, sourceFrame, dst, width, height, fxType, params, colorMatrix, phase, tSec, effectiveIntensity, effect.accentColorArgb.toInt())
            else -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    if (colorMatrix != null) colorFilter = ColorMatrixColorFilter(colorMatrix)
                }
                canvas.drawBitmap(sourceFrame, null, dst, p)
            }
        }
    }

    internal fun parseParams(json: String): JSONObject? {
        if (json.isBlank()) return null
        return runCatching { JSONObject(json) }.getOrNull()
    }

    internal fun parseColor(raw: String?, fallback: Int): Int {
        if (raw.isNullOrBlank() || !raw.startsWith("#")) return fallback
        return runCatching { Color.parseColor(raw.trim()) }.getOrDefault(fallback)
    }

    internal fun easeInOut(t: Float): Float =
        if (t < 0.5f) 2f * t * t else 1f - (-2f * t + 2f).pow(2f) / 2f

    internal fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3f)

    internal fun easeOutElastic(t: Float): Float {
        if (t <= 0f || t >= 1f) return t.coerceIn(0f, 1f)
        return 2f.pow(-9f * t) * sin((t * 10f - 0.75f) * (2f * PI.toFloat() / 3f)) + 1f
    }

    private fun basePaint(colorMatrix: ColorMatrix? = null, alpha: Int = 255): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha.coerceIn(0, 255)
            if (colorMatrix != null) colorFilter = ColorMatrixColorFilter(colorMatrix)
        }

    private fun renderBlurredCopy(
        canvas: Canvas,
        source: Bitmap,
        dst: RectF,
        blurPx: Float,
        tintColor: Int = Color.TRANSPARENT,
        tintAlpha: Float = 0f,
        alpha: Int = 255
    ) {
        val factor = (1f / (1f + (blurPx.coerceAtLeast(1f) / 3.2f))).coerceIn(0.08f, 0.5f)
        val sw = max(8, (source.width * factor).roundToInt())
        val sh = max(8, (source.height * factor).roundToInt())
        val tiny = Bitmap.createScaledBitmap(source, sw, sh, true)
        canvas.drawBitmap(tiny, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha.coerceIn(0, 255)
        })
        tiny.recycle()
        if (tintAlpha > 0.01f) {
            canvas.drawRect(dst, Paint().apply {
                color = tintColor
                this.alpha = (tintAlpha * 255f).roundToInt().coerceIn(0, 255)
            })
        }
    }

    private fun renderCanvas2D(
        canvas: Canvas,
        source: Bitmap,
        dst: RectF,
        w: Float,
        h: Float,
        fxType: String,
        params: JSONObject?,
        cm: ColorMatrix?,
        phase: Float,
        tSec: Float,
        intensity: Float
    ) {
        val cx = w / 2f
        val cy = h / 2f
        val bp = basePaint(cm)

        when (fxType) {
            "zoom-shape" -> {
                val scaleFrom = params?.optDouble("scaleFrom", 1.0)?.toFloat() ?: 1.0f
                val scaleTo = params?.optDouble("scaleTo", 1.8)?.toFloat() ?: 1.8f
                val rot = params?.optDouble("rotate", 45.0)?.toFloat() ?: 45f
                val e = easeInOut(sin(phase * PI.toFloat()).coerceIn(0f, 1f))
                val s = 1f + (scaleFrom + (scaleTo - scaleFrom) * e - 1f) * intensity
                canvas.save()
                canvas.drawColor(Color.BLACK)
                val diamond = Path().apply {
                    val r = hypot(cx, cy) * (0.35f + 0.65f * e)
                    moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close()
                }
                canvas.clipPath(diamond)
                canvas.translate(cx, cy)
                canvas.scale(s, s)
                canvas.rotate(rot * 0.14f * (1f - e) * intensity)
                canvas.translate(-cx, -cy)
                canvas.drawBitmap(source, null, dst, bp)
                canvas.restore()
            }

            "liquid-mask", "ink-spread", "brush-reveal" -> {
                val e = easeOutCubic(phase)
                val darkCol = parseColor(params?.optString("color"), 0xFF111827.toInt())
                if (fxType == "ink-spread") {
                    canvas.drawBitmap(source, null, dst, bp)
                    val spread = e * max(w, h) * 0.65f * intensity
                    val inkP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = darkCol
                        alpha = ((1f - phase) * 215f * intensity).roundToInt().coerceIn(0, 220)
                        maskFilter = BlurMaskFilter(max(8f, w * 0.04f), BlurMaskFilter.Blur.NORMAL)
                    }
                    canvas.drawCircle(w * 0.28f, h * 0.42f, spread * 0.72f, inkP)
                    canvas.drawCircle(w * 0.72f, h * 0.58f, spread * 0.65f, inkP)
                } else {
                    canvas.drawColor(Color.BLACK)
                    canvas.save()
                    val mask = Path()
                    if (fxType == "brush-reveal") {
                        val strokes = params?.optInt("strokes", 5) ?: 5
                        val sh = h / strokes.coerceAtLeast(1)
                        for (i in 0 until strokes) {
                            val local = ((e * 1.4f) - i * 0.1f).coerceIn(0f, 1f)
                            val left = if (i % 2 == 0) 0f else w * (1f - local)
                            val right = if (i % 2 == 0) w * local else w
                            mask.addRect(left, i * sh, right, (i + 1) * sh + 2f, Path.Direction.CW)
                        }
                    } else {
                        val r = hypot(cx, cy) * (0.15f + 1.05f * e)
                        for (k in 0..7) {
                            val ang = k * (PI.toFloat() / 4f) + phase
                            val bx = cx + cos(ang) * r * 0.28f
                            val by = cy + sin(ang) * r * 0.28f
                            mask.addCircle(bx, by, r * (0.48f + 0.18f * sin(k * 2.1f)), Path.Direction.CW)
                        }
                    }
                    canvas.clipPath(mask)
                    canvas.drawBitmap(source, null, dst, bp)
                    canvas.restore()
                }
            }

            "shape-spotlight", "spotlight" -> {
                val dim = ((params?.optDouble("dim", 0.62)?.toFloat() ?: 0.62f) * intensity).coerceIn(0.15f, 0.92f)
                val radiusFrac = params?.optDouble("radius", if (fxType == "spotlight") 0.75 else 0.45)?.toFloat() ?: 0.5f
                val sides = params?.optInt("sides", 6) ?: 6
                val r = min(w, h) * radiusFrac * (0.92f + 0.12f * sin(phase * 2f * PI.toFloat()))
                canvas.drawBitmap(source, null, dst, bp)
                val sc = canvas.saveLayer(dst, null)
                canvas.drawColor(Color.argb((dim * 255f).roundToInt(), 0, 0, 0))
                val clearP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    maskFilter = BlurMaskFilter(max(6f, min(w, h) * 0.05f), BlurMaskFilter.Blur.NORMAL)
                }
                if (fxType == "shape-spotlight") {
                    val hex = Path().apply {
                        for (i in 0 until sides) {
                            val a = (2.0 * PI * i / sides) - PI / 2.0 + phase * 0.6
                            val px = cx + cos(a).toFloat() * r
                            val py = cy + sin(a).toFloat() * r
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    canvas.drawPath(hex, clearP)
                } else {
                    canvas.drawCircle(cx, cy, r, clearP)
                }
                canvas.restoreToCount(sc)
            }

            "camera-shake" -> {
                val ax = (params?.optDouble("amplitudeX", 14.0)?.toFloat() ?: 14f) * (w / 720f) * intensity * 1.4f
                val ay = (params?.optDouble("amplitudeY", 10.0)?.toFloat() ?: 10f) * (h / 1280f) * intensity * 1.4f
                val freq = params?.optDouble("frequency", 28.0)?.toFloat() ?: 28f
                val sc = 1f + ((params?.optDouble("scale", 1.06)?.toFloat() ?: 1.06f) - 1f) * intensity + 0.03f
                canvas.save()
                canvas.translate(cx + sin(tSec * freq) * ax, cy + cos(tSec * freq * 1.3f) * ay)
                canvas.scale(sc, sc)
                canvas.translate(-cx, -cy)
                canvas.drawBitmap(source, null, dst, bp)
                canvas.restore()
            }

            "curtain-reveal", "split-open", "split-close", "cinema-open", "frame-open" -> {
                val e = easeInOut(phase)
                val openAmt = if (fxType == "split-close") 1f - e else e
                val axis = params?.optString("axis", "vertical") ?: "vertical"
                val color = parseColor(params?.optString("color"), Color.BLACK)
                canvas.drawBitmap(source, null, dst, bp)
                val barP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
                val coverFrac = (1f - openAmt) * intensity
                if (fxType == "cinema-open") {
                    val barH = h * 0.28f * coverFrac
                    canvas.drawRect(0f, 0f, w, barH, barP)
                    canvas.drawRect(0f, h - barH, w, h, barP)
                } else if (fxType == "frame-open") {
                    val padX = w * 0.22f * coverFrac
                    canvas.drawRect(0f, 0f, padX, h, barP)
                    canvas.drawRect(w - padX, 0f, w, h, barP)
                } else if (axis == "horizontal") {
                    val barH = cy * coverFrac
                    canvas.drawRect(0f, 0f, w, barH, barP)
                    canvas.drawRect(0f, h - barH, w, h, barP)
                } else {
                    val barW = cx * coverFrac
                    canvas.drawRect(0f, 0f, barW, h, barP)
                    canvas.drawRect(w - barW, 0f, w, h, barP)
                }
            }

            "slice-wipe", "slice-reveal", "diagonal-wipe" -> {
                val slices = params?.optInt("slices", 6) ?: 6
                val e = easeOutCubic(phase)
                canvas.drawColor(Color.BLACK)
                if (fxType == "diagonal-wipe") {
                    canvas.save()
                    val blade = Path().apply {
                        val half = max(w, h) * (0.2f + 1.0f * e)
                        moveTo(cx - half, 0f); lineTo(cx + half, 0f)
                        lineTo(cx + half - w * 0.25f, h); lineTo(cx - half - w * 0.25f, h)
                        close()
                    }
                    canvas.clipPath(blade)
                    canvas.drawBitmap(source, null, dst, bp)
                    canvas.restore()
                } else {
                    val sh = h / slices.coerceAtLeast(1)
                    for (i in 0 until slices) {
                        val stagger = ((e * 1.3f) - (i * 0.06f)).coerceIn(0f, 1f)
                        val dir = if (i % 2 == 0) 1f else -1f
                        val shift = dir * (1f - stagger) * w * 0.55f * intensity
                        canvas.save()
                        canvas.clipRect(0f, i * sh, w, (i + 1) * sh + 1f)
                        canvas.translate(shift, 0f)
                        canvas.drawBitmap(source, null, dst, bp)
                        canvas.restore()
                    }
                }
            }

            "flash" -> {
                val flashColor = parseColor(params?.optString("color"), Color.WHITE)
                val pulses = params?.optInt("pulses", 1)?.coerceAtLeast(1) ?: 1
                val peak = params?.optDouble("peakOpacity", 0.95)?.toFloat() ?: 0.95f
                val sub = (phase * pulses) % 1f
                val env = (1f - sub).pow(2.4f)
                canvas.drawBitmap(source, null, dst, bp)
                canvas.drawRect(dst, Paint().apply {
                    color = flashColor
                    alpha = (env * peak * intensity * 255f).roundToInt().coerceIn(0, 255)
                })
            }

            "flicker", "dark-reveal" -> {
                val bright = if (fxType == "dark-reveal") {
                    0.25f + 0.75f * easeOutCubic(phase)
                } else {
                    val rate = params?.optDouble("rateHz", 14.0)?.toFloat() ?: 14f
                    val minB = params?.optDouble("brightnessMin", 0.65)?.toFloat() ?: 0.65f
                    val maxB = params?.optDouble("brightnessMax", 1.25)?.toFloat() ?: 1.25f
                    val osc = 0.5f + 0.5f * sin(tSec * rate * 2f * PI.toFloat())
                    1f + ((minB + (maxB - minB) * osc) - 1f) * intensity
                }
                val fcm = ColorMatrix().apply { setScale(bright, bright, bright, 1f) }
                if (cm != null) fcm.postConcat(cm)
                canvas.drawBitmap(source, null, dst, basePaint(fcm))
                if (fxType == "dark-reveal") {
                    val vig = RadialGradient(cx, cy, hypot(cx, cy), Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP)
                    canvas.drawRect(dst, Paint().apply {
                        shader = vig
                        alpha = ((1f - phase * 0.5f) * 210f * intensity).roundToInt().coerceIn(0, 230)
                    })
                }
            }

            "gaussian-blur", "bokeh-blur", "focus-pull", "shape-blur", "radial-blur" -> {
                val radiusPx = (params?.optDouble("radiusPx", params.optDouble("blurPx", 14.0))?.toFloat() ?: 14f) * intensity
                val frost = parseColor(params?.optString("frostTint"), Color.TRANSPARENT)
                val tintStrength = params?.optDouble("tintStrength", 0.0)?.toFloat() ?: 0f
                when (fxType) {
                    "focus-pull" -> {
                        val b = radiusPx * (1f - easeOutCubic(phase)).coerceIn(0.05f, 1f)
                        renderBlurredCopy(canvas, source, dst, b.coerceAtLeast(2f))
                        if (params?.optBoolean("showBracket", false) == true) {
                            drawFocusBrackets(canvas, cx, cy, min(w, h) * 0.24f, (1f - phase) * intensity)
                        }
                    }
                    "radial-blur", "shape-blur" -> {
                        renderBlurredCopy(canvas, source, dst, radiusPx.coerceAtLeast(4f))
                        canvas.save()
                        val clearR = min(w, h) * (params?.optDouble("clearCenter", 0.36)?.toFloat() ?: 0.36f)
                        val clip = Path()
                        if (fxType == "shape-blur") {
                            clip.addRect(cx - clearR, cy - clearR, cx + clearR, cy + clearR, Path.Direction.CW)
                        } else {
                            clip.addCircle(cx, cy, clearR, Path.Direction.CW)
                        }
                        canvas.clipPath(clip)
                        canvas.drawBitmap(source, null, dst, bp)
                        canvas.restore()
                    }
                    else -> {
                        val env = sin(phase * PI.toFloat()).coerceIn(0.25f, 1f)
                        renderBlurredCopy(canvas, source, dst, (radiusPx * env).coerceAtLeast(2f), frost, tintStrength * intensity)
                    }
                }
            }

            "vignette" -> {
                val strength = ((params?.optDouble("strength", 0.65)?.toFloat() ?: 0.65f) * intensity).coerceIn(0.15f, 0.95f)
                val col = parseColor(params?.optString("color"), Color.BLACK)
                canvas.drawBitmap(source, null, dst, bp)
                val vig = RadialGradient(cx, cy, max(cx, cy) * 1.15f, Color.TRANSPARENT, col, Shader.TileMode.CLAMP)
                canvas.drawRect(dst, Paint().apply {
                    shader = vig
                    alpha = (strength * 255f).roundToInt().coerceIn(0, 255)
                })
            }

            "zoom-blur", "zoom-pulse", "slow-zoom", "stretch", "infinite-zoom" -> {
                val scaleFrom = params?.optDouble("scaleFrom", 1.0)?.toFloat() ?: 1.0f
                val scaleTo = params?.optDouble("scaleTo", 1.25)?.toFloat() ?: 1.25f
                val sc = when (fxType) {
                    "slow-zoom" -> scaleFrom + (scaleTo - scaleFrom) * phase * intensity
                    "stretch" -> 1f + (easeOutElastic(phase) * 0.30f * intensity)
                    else -> scaleFrom + (scaleTo - scaleFrom) * sin(phase * PI.toFloat()) * intensity
                }
                canvas.drawBitmap(source, null, dst, bp)
                if (fxType == "infinite-zoom") {
                    val rings = params?.optInt("rings", 5) ?: 5
                    for (i in 1..rings) {
                        val rp = ((phase + i.toFloat() / rings) % 1f)
                        val rs = 0.35f + rp * 0.85f
                        canvas.save()
                        canvas.translate(cx, cy); canvas.scale(rs, rs); canvas.translate(-cx, -cy)
                        canvas.drawBitmap(source, null, dst, basePaint(cm, ((1f - rp) * 170f * intensity).roundToInt()))
                        canvas.restore()
                    }
                } else {
                    canvas.save()
                    canvas.translate(cx, cy); canvas.scale(sc, sc); canvas.translate(-cx, -cy)
                    canvas.drawBitmap(source, null, dst, bp)
                    if (fxType == "zoom-blur") {
                        canvas.scale(1.06f, 1.06f)
                        canvas.drawBitmap(source, null, dst, basePaint(cm, (100f * intensity).roundToInt()))
                    }
                    canvas.restore()
                }
            }

            "iris-wipe", "iris-close", "eyelid-blink" -> {
                val e = easeInOut(phase)
                val open = if (fxType == "iris-close") 1f - e else if (fxType == "eyelid-blink") abs(sin(phase * PI.toFloat() * 2f)) else e
                if (fxType == "eyelid-blink") {
                    canvas.drawBitmap(source, null, dst, bp)
                    val lidH = cy * (1f - open) * intensity
                    val lidP = Paint().apply { color = parseColor(params?.optString("color"), Color.BLACK) }
                    canvas.drawRect(0f, 0f, w, lidH, lidP)
                    canvas.drawRect(0f, h - lidH, w, h, lidP)
                } else {
                    canvas.drawColor(Color.BLACK)
                    canvas.save()
                    val r = hypot(cx, cy) * (0.04f + 0.98f * open)
                    canvas.clipPath(Path().apply { addCircle(cx, cy, r, Path.Direction.CW) })
                    canvas.drawBitmap(source, null, dst, bp)
                    canvas.restore()
                }
            }

            "split-screen", "comic-grid", "panel-split", "panel-squeeze" -> {
                val panes = params?.optInt("panes", params.optInt("cells", params.optInt("panels", 2))) ?: 2
                val layout = params?.optString("layout", "vertical") ?: "vertical"
                val gap = (params?.optDouble("gapPx", params.optDouble("borderPx", 4.0))?.toFloat() ?: 4f) * (w / 720f).coerceAtLeast(1f)
                val gridCm = if (fxType == "comic-grid") ColorMatrix().apply { setSaturation(0f) } else cm
                val p = basePaint(gridCm)
                canvas.drawColor(Color.BLACK)
                if (fxType == "comic-grid") {
                    val hw = (w - gap * 3f) / 2f
                    val hh = (h - gap * 3f) / 2f
                    val rects = listOf(
                        RectF(gap, gap, gap + hw, gap + hh),
                        RectF(gap * 2f + hw, gap, gap * 2f + hw * 2f, gap + hh),
                        RectF(gap, gap * 2f + hh, gap + hw, gap * 2f + hh * 2f),
                        RectF(gap * 2f + hw, gap * 2f + hh, gap * 2f + hw * 2f, gap * 2f + hh * 2f)
                    )
                    rects.forEachIndexed { idx, r ->
                        canvas.save(); canvas.clipRect(r)
                        val zoom = 1.0f + 0.08f * sin(phase * 2f * PI.toFloat() + idx)
                        canvas.translate(r.centerX(), r.centerY()); canvas.scale(zoom, zoom); canvas.translate(-r.centerX(), -r.centerY())
                        canvas.drawBitmap(source, null, r, p)
                        canvas.restore()
                    }
                } else if (layout == "horizontal") {
                    val ph = h / panes.coerceAtLeast(1)
                    for (i in 0 until panes) {
                        val r = RectF(0f, i * ph + gap / 2f, w, (i + 1) * ph - gap / 2f)
                        canvas.drawBitmap(source, null, r, p)
                    }
                } else {
                    val pw = w / panes.coerceAtLeast(1)
                    for (i in 0 until panes) {
                        val shift = if (fxType == "panel-split") sin(phase * PI.toFloat() + i * 0.7f) * h * 0.04f * intensity else 0f
                        val r = RectF(i * pw + gap / 2f, shift, (i + 1) * pw - gap / 2f, h + shift)
                        canvas.drawBitmap(source, null, r, p)
                    }
                }
            }

            "mirror-split" -> {
                canvas.save()
                canvas.clipRect(0f, 0f, cx, h)
                canvas.drawBitmap(source, null, dst, bp)
                canvas.restore()
                canvas.save()
                canvas.clipRect(cx, 0f, w, h)
                canvas.scale(-1f, 1f, cx, cy)
                canvas.drawBitmap(source, null, dst, bp)
                canvas.restore()
            }

            "echo-copies", "stack-cards", "card-stack", "bg-project", "card-glow", "random-collage" -> {
                val copies = params?.optInt("copies", params.optInt("cards", 3)) ?: 3
                val spread = (params?.optDouble("spread", params.optDouble("offset", 0.09))?.toFloat() ?: 0.09f) * intensity
                if (fxType == "bg-project") {
                    renderBlurredCopy(canvas, source, RectF(-w * 0.1f, -h * 0.1f, w * 1.1f, h * 1.1f), 14f)
                    val inset = w * 0.10f * intensity
                    canvas.drawBitmap(source, null, RectF(inset, inset * 1.3f, w - inset, h - inset * 1.3f), bp)
                } else if (fxType == "card-glow") {
                    canvas.drawColor(0xFF0A0D16.toInt())
                    val glowCol = parseColor(params?.optString("glowColor"), 0xFFA855F7.toInt())
                    val inset = w * 0.09f * intensity
                    val card = RectF(inset, inset * 1.2f, w - inset, h - inset * 1.2f)
                    canvas.drawRoundRect(card, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = glowCol
                        maskFilter = BlurMaskFilter(24f, BlurMaskFilter.Blur.OUTER)
                    })
                    canvas.save()
                    canvas.clipPath(Path().apply { addRoundRect(card, 24f, 24f, Path.Direction.CW) })
                    canvas.drawBitmap(source, null, card, bp)
                    canvas.restore()
                } else {
                    canvas.drawBitmap(source, null, dst, basePaint(cm, 180))
                    for (i in copies downTo 1) {
                        val ox = sin(phase * 2f * PI.toFloat() + i * 1.4f) * w * spread * (i.toFloat() / copies)
                        val oy = cos(phase * 2f * PI.toFloat() + i * 1.1f) * h * spread * 0.6f * (i.toFloat() / copies)
                        val sc = 1f - i * 0.09f
                        canvas.save()
                        canvas.translate(cx + ox, cy + oy)
                        if (fxType == "card-stack" || fxType == "random-collage") {
                            canvas.rotate((i - copies / 2f) * 6f * intensity)
                        }
                        canvas.scale(sc, sc)
                        canvas.translate(-cx, -cy)
                        canvas.drawBitmap(source, null, dst, basePaint(cm, (215 - i * 25).coerceIn(80, 220)))
                        canvas.restore()
                    }
                }
            }

            "rotate", "radial-spin", "pendulum-in", "skew-rock", "comic-swing", "page-flip-loop", "unfold", "quad-fold", "cross-split" -> {
                canvas.drawColor(Color.BLACK)
                canvas.save()
                when (fxType) {
                    "rotate" -> {
                        val turns = params?.optDouble("turns", 2.0)?.toFloat() ?: 2f
                        canvas.translate(cx, cy)
                        canvas.rotate(360f * turns * easeInOut(phase) * intensity)
                        canvas.scale(1.18f, 1.18f)
                        canvas.translate(-cx, -cy)
                        canvas.drawBitmap(source, null, dst, bp)
                    }
                    "radial-spin" -> {
                        canvas.translate(cx, cy)
                        canvas.rotate(180f * phase * intensity)
                        canvas.scale(1.12f, 1.12f)
                        canvas.translate(-cx, -cy)
                        canvas.drawBitmap(source, null, dst, bp)
                    }
                    "pendulum-in", "comic-swing" -> {
                        val deg = (params?.optDouble("angleDeg", 14.0)?.toFloat() ?: 14f) * sin(phase * 2f * PI.toFloat()) * intensity
                        canvas.translate(cx, cy); canvas.rotate(deg); canvas.scale(1.14f, 1.14f); canvas.translate(-cx, -cy)
                        canvas.drawBitmap(source, null, dst, bp)
                    }
                    "skew-rock" -> {
                        val sk = sin(phase * 4f * PI.toFloat()) * 0.14f * intensity
                        canvas.translate(cx, cy); canvas.skew(sk, sk * 0.3f); canvas.scale(1.1f, 1.1f); canvas.translate(-cx, -cy)
                        canvas.drawBitmap(source, null, dst, bp)
                    }
                    "cross-split", "quad-fold" -> {
                        val gap = (sin(phase * PI.toFloat()) * 22f * intensity)
                        val rects = listOf(
                            RectF(-gap, -gap, cx - gap * 0.2f, cy - gap * 0.2f),
                            RectF(cx + gap * 0.2f, -gap, w + gap, cy - gap * 0.2f),
                            RectF(-gap, cy + gap * 0.2f, cx - gap * 0.2f, h + gap),
                            RectF(cx + gap * 0.2f, cy + gap * 0.2f, w + gap, h + gap)
                        )
                        val srcs = listOf(
                            Rect(0, 0, source.width / 2, source.height / 2),
                            Rect(source.width / 2, 0, source.width, source.height / 2),
                            Rect(0, source.height / 2, source.width / 2, source.height),
                            Rect(source.width / 2, source.height / 2, source.width, source.height)
                        )
                        for (i in 0..3) canvas.drawBitmap(source, srcs[i], rects[i], bp)
                    }
                    else -> {
                        val sx = (0.35f + 0.65f * abs(cos(phase * PI.toFloat()))).coerceIn(0.2f, 1f)
                        canvas.translate(cx, cy); canvas.scale(sx, 1f); canvas.translate(-cx, -cy)
                        canvas.drawBitmap(source, null, dst, bp)
                    }
                }
                canvas.restore()
            }

            "multi-grid-flash", "frame-jitter", "glitch-shift", "shatter-3d", "color-bars", "marquee-frames", "wobble-frame", "slide-unlock" -> {
                when (fxType) {
                    "glitch-shift" -> {
                        val slices = params?.optInt("slices", 5) ?: 5
                        val sh = h / slices
                        val maxShift = (params?.optDouble("shiftPx", 22.0)?.toFloat() ?: 22f) * (w / 720f) * intensity
                        for (i in 0 until slices) {
                            val dir = sin(tSec * 18f + i * 2.3f)
                            canvas.save()
                            canvas.clipRect(0f, i * sh, w, (i + 1) * sh + 1f)
                            canvas.translate(dir * maxShift, 0f)
                            canvas.drawBitmap(source, null, dst, bp)
                            canvas.restore()
                        }
                    }
                    "color-bars" -> {
                        canvas.drawBitmap(source, null, dst, bp)
                        val colors = intArrayOf(0xFFEF4444.toInt(), 0xFFFACC15.toInt(), 0xFF22C55E.toInt(), 0xFF3B82F6.toInt(), 0xFFA855F7.toInt())
                        val bw = w / colors.size
                        val barP = Paint()
                        colors.forEachIndexed { idx, col ->
                            barP.color = col
                            barP.alpha = (110f * intensity).roundToInt()
                            val x = ((idx * bw + phase * w) % w)
                            canvas.drawRect(x, 0f, x + bw, h, barP)
                        }
                    }
                    "wobble-frame" -> {
                        val borderCol = parseColor(params?.optString("borderColor"), Color.BLACK)
                        val wob = (params?.optDouble("wobblePx", 8.0)?.toFloat() ?: 8f) * intensity
                        val step = (tSec * 12f).toInt()
                        val pad = max(8f, w * 0.04f)
                        canvas.drawColor(borderCol)
                        canvas.save()
                        val dx = sin(step * 1.9f) * wob
                        val dy = cos(step * 2.7f) * wob
                        canvas.drawBitmap(source, null, RectF(pad + dx, pad + dy, w - pad + dx, h - pad + dy), bp)
                        canvas.restore()
                    }
                    "slide-unlock" -> {
                        val e = easeOutCubic(phase)
                        val dy = -h * e * 0.28f * intensity
                        canvas.drawColor(Color.BLACK)
                        canvas.save(); canvas.translate(0f, dy)
                        canvas.drawBitmap(source, null, dst, bp)
                        canvas.restore()
                    }
                    "frame-jitter" -> {
                        val jit = (params?.optDouble("jitterPx", 8.0)?.toFloat() ?: 8f) * (w / 720f) * intensity
                        val step = (tSec * 12f).toInt()
                        canvas.save()
                        canvas.translate(sin(step * 3.1f) * jit, cos(step * 2.3f) * jit)
                        canvas.scale(1.06f, 1.06f, cx, cy)
                        canvas.drawBitmap(source, null, dst, bp)
                        canvas.restore()
                    }
                    else -> {
                        val cols = 2; val rows = 2
                        val cw = w / cols; val ch = h / rows
                        canvas.drawColor(Color.BLACK)
                        for (r in 0 until rows) for (c in 0 until cols) {
                            val flash = (sin(tSec * 10f + r * 2f + c * 3f) * 0.5f + 0.5f)
                            val rect = RectF(c * cw + 2f, r * ch + 2f, (c + 1) * cw - 2f, (r + 1) * ch - 2f)
                            canvas.drawBitmap(source, null, rect, basePaint(cm, (170 + 85 * flash).roundToInt()))
                        }
                    }
                }
            }

            else -> canvas.drawBitmap(source, null, dst, bp)
        }
    }

    private fun renderShaderFilter(
        canvas: Canvas,
        source: Bitmap,
        dst: RectF,
        w: Float,
        h: Float,
        fxType: String,
        params: JSONObject?,
        cm: ColorMatrix?,
        phase: Float,
        tSec: Float,
        intensity: Float
    ) {
        val cx = w / 2f
        val cy = h / 2f

        when (fxType) {
            "thermal" -> {
                val baseCm = ColorMatrix(
                    floatArrayOf(
                        -0.8f, 1.4f, 0.2f, 0f, 35f,
                        0.9f, -0.5f, 1.2f, 0f, 10f,
                        1.4f, -0.8f, -0.2f, 0f, 45f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                canvas.drawBitmap(source, null, dst, basePaint(baseCm))
                val heat = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(0xFF1D4ED8.toInt(), 0xFFEC4899.toInt(), 0xFFFACC15.toInt()),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(dst, Paint().apply {
                    shader = heat
                    alpha = (95f * intensity).roundToInt()
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                })
            }

            "rgb-split", "prism" -> {
                val shift = (params?.optDouble("offsetX", 10.0)?.toFloat() ?: 10f) * (w / 720f) * intensity *
                    (0.75f + 0.45f * sin(tSec * 9f))
                canvas.drawBitmap(source, null, dst, basePaint(cm))
                val redP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(0xAAFF2D55.toInt(), PorterDuff.Mode.SCREEN)
                    alpha = (115f * intensity).roundToInt()
                }
                val cyanP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(0xAA00E5FF.toInt(), PorterDuff.Mode.SCREEN)
                    alpha = (115f * intensity).roundToInt()
                }
                canvas.save(); canvas.translate(-shift, 0f); canvas.drawBitmap(source, null, dst, redP); canvas.restore()
                canvas.save(); canvas.translate(shift, if (fxType == "prism") shift * 0.4f else 0f); canvas.drawBitmap(source, null, dst, cyanP); canvas.restore()
                if (fxType == "prism") {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(0f, 0f, w, h, intArrayOf(0x44FF00FF, 0x2200FFFF, 0x44FFFF00), null, Shader.TileMode.CLAMP)
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                    }
                    canvas.drawRect(dst, p)
                }
            }

            "film-grain", "film-grime", "color-noise" -> {
                val fcm = ColorMatrix(cm ?: ColorMatrix())
                if (fxType == "film-grain") {
                    val sepia = ColorMatrix(floatArrayOf(0.85f, 0.25f, 0.1f, 0f, 10f, 0.2f, 0.78f, 0.1f, 0f, 5f, 0.15f, 0.2f, 0.62f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
                    fcm.postConcat(sepia)
                }
                canvas.drawBitmap(source, null, dst, basePaint(fcm))
                val seed = (tSec * 14f).toInt()
                val grainP = Paint()
                val specks = (if (fxType == "color-noise") 160 else 120)
                for (i in 0 until specks) {
                    val gx = ((i * 73 + seed * 197) % 997) / 997f * w
                    val gy = ((i * 193 + seed * 313) % 991) / 991f * h
                    grainP.color = if (fxType == "color-noise") {
                        Color.argb((75f * intensity).roundToInt(), (i * 53) % 255, (i * 97) % 255, (i * 151) % 255)
                    } else {
                        val lum = if (i % 2 == 0) 245 else 25
                        Color.argb((68f * intensity).roundToInt(), lum, lum, lum)
                    }
                    canvas.drawRect(gx, gy, gx + 3f, gy + 3f, grainP)
                }
                if (fxType == "film-grain" || fxType == "film-grime") {
                    val sx = ((seed * 131) % 997) / 997f * w
                    canvas.drawLine(sx, 0f, sx + 2f, h, Paint().apply {
                        color = 0x55FFFBEB
                        strokeWidth = 1.5f
                    })
                }
            }

            "noir-comic", "halftone", "halftone-doodle" -> {
                val ncm = ColorMatrix().apply {
                    if (fxType == "noir-comic") setSaturation(0f)
                }
                val contrast = params?.optDouble("contrast", if (fxType == "noir-comic") 1.55 else 1.2)?.toFloat() ?: 1.25f
                val t = (-0.5f * contrast + 0.5f) * 255f
                ncm.postConcat(ColorMatrix(floatArrayOf(contrast, 0f, 0f, 0f, t, 0f, contrast, 0f, 0f, t, 0f, 0f, contrast, 0f, t, 0f, 0f, 0f, 1f, 0f)))
                canvas.save()
                if (fxType == "noir-comic") {
                    val z = 1f + 0.14f * intensity
                    canvas.translate(cx, cy); canvas.scale(z, z); canvas.translate(-cx, -cy)
                }
                canvas.drawBitmap(source, null, dst, basePaint(ncm))
                canvas.restore()
                val step = max(10f, min(w, h) / 26f)
                val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (fxType == "halftone") Color.argb((85f * intensity).roundToInt(), 255, 250, 210)
                    else Color.argb((72f * intensity).roundToInt(), 15, 23, 42)
                }
                var y = step / 2f
                while (y < h) {
                    var x = step / 2f
                    while (x < w) {
                        canvas.drawCircle(x, y, step * 0.22f * intensity, dotP)
                        x += step
                    }
                    y += step
                }
            }

            "crt-scanlines", "scanline", "scanline-recolor" -> {
                canvas.drawBitmap(source, null, dst, basePaint(cm))
                val lineP = Paint().apply {
                    color = Color.argb((80f * intensity).roundToInt(), 0, 0, 0)
                    strokeWidth = max(1.5f, h / 240f)
                }
                var y = 0f
                val step = max(4f, h / 95f)
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, lineP)
                    y += step
                }
                if (fxType == "scanline" || fxType == "scanline-recolor") {
                    val barY = phase * h
                    val glowCol = parseColor(params?.optString("color"), 0xFF22D3EE.toInt())
                    canvas.drawRect(0f, barY - 10f, w, barY + 10f, Paint().apply {
                        shader = LinearGradient(0f, barY - 10f, 0f, barY + 10f, Color.TRANSPARENT, glowCol, Shader.TileMode.MIRROR)
                        alpha = (190f * intensity).roundToInt()
                    })
                }
            }

            "saturation-sweep" -> {
                val grayCm = ColorMatrix().apply { setSaturation(0f) }
                canvas.drawBitmap(source, null, dst, basePaint(grayCm))
                canvas.save()
                val splitX = w * phase
                canvas.clipRect(0f, 0f, splitX, h)
                canvas.drawBitmap(source, null, dst, basePaint(cm))
                canvas.restore()
                canvas.drawLine(splitX, 0f, splitX, h, Paint().apply {
                    color = Color.WHITE
                    strokeWidth = 3f
                    alpha = (180f * intensity).roundToInt()
                })
            }

            "swirl", "twirl", "twist", "fisheye", "water-ripple", "glass-wave", "glass-refract" -> {
                val strips = if (fxType == "glass-refract") (params?.optInt("bars", 6) ?: 6) else 18
                canvas.drawColor(Color.BLACK)
                val bh = h / strips.coerceAtLeast(1)
                for (i in 0 until strips) {
                    val ny = (i + 0.5f) / strips - 0.5f
                    val dx = when (fxType) {
                        "glass-refract" -> sin(phase * 2f * PI.toFloat() + i * 0.9f) * w * 0.045f * intensity
                        "water-ripple", "glass-wave" -> sin(ny * 18f + tSec * 6f) * w * 0.025f * intensity
                        else -> sin(ny * PI.toFloat() * 1.6f + phase * 2f * PI.toFloat()) * w * 0.04f * intensity
                    }
                    val scaleX = if (fxType == "fisheye") 1f + (1f - abs(ny) * 2f) * 0.14f * intensity else 1.06f
                    canvas.save()
                    canvas.clipRect(0f, i * bh, w, (i + 1) * bh + 1f)
                    canvas.translate(cx + dx, cy); canvas.scale(scaleX, 1.0f); canvas.translate(-cx, -cy)
                    canvas.drawBitmap(source, null, dst, basePaint(cm))
                    canvas.restore()
                }
            }

            "sharpen" -> {
                val sharpCm = ColorMatrix(cm ?: ColorMatrix())
                val c = 1f + 0.25f * intensity
                val t = (-0.5f * c + 0.5f) * 255f
                sharpCm.postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)))
                canvas.drawBitmap(source, null, dst, basePaint(sharpCm))
            }

            else -> canvas.drawBitmap(source, null, dst, basePaint(cm))
        }
    }

    private fun drawFocusBrackets(canvas: Canvas, cx: Float, cy: Float, r: Float, alphaFrac: Float) {
        val len = r * 0.35f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            alpha = (alphaFrac * 220f).roundToInt().coerceIn(0, 230)
        }
        canvas.drawLine(cx - r, cy - r, cx - r + len, cy - r, p)
        canvas.drawLine(cx - r, cy - r, cx - r, cy - r + len, p)
        canvas.drawLine(cx + r, cy - r, cx + r - len, cy - r, p)
        canvas.drawLine(cx + r, cy - r, cx + r, cy - r + len, p)
        canvas.drawLine(cx - r, cy + r, cx - r + len, cy + r, p)
        canvas.drawLine(cx - r, cy + r, cx - r, cy + r - len, p)
        canvas.drawLine(cx + r, cy + r, cx + r - len, cy + r, p)
        canvas.drawLine(cx + r, cy + r, cx + r, cy + r - len, p)
    }
}
