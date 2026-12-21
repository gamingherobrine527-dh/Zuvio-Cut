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
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import com.example.model.AppliedEffectConfig
import com.example.model.SubjectCutoutLayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.Collections
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 100% On-Device Subject/Person Cutout & Multi-Category Effect Renderer for Zuvio Cut.
 *
 * Uses ML Kit Selfie Segmentation (via [SegmentationEngine]) with automatic color-matte fallback
 * to isolate the foreground subject and drive:
 *  - [SubjectCutoutLayer.OUTLINE_EDGE]: Glowing neon / lightning / rainbow aura around the silhouette
 *  - [SubjectCutoutLayer.BEHIND_SUBJECT]: Clone Jutsu / Phantom Clone trails & particles behind the person
 *  - [SubjectCutoutLayer.SUBJECT_ONLY]: Stylized color pop / glow / sparkle restricted strictly to the subject
 *
 * Also renders full-frame procedural Video/Photo effects and parses CSS-style `canvasFilter` strings
 * (`saturate(...)`, `contrast(...)`, `brightness(...)`, `sepia(...)`, `grayscale(...)`, `hue-rotate(...)`).
 */
class SubjectCutoutEffectRenderer(
    private val onMaskReady: () -> Unit,
    private val onNoHumanDetected: ((String) -> Unit)? = null
) {
    private val segmentationEngine = SegmentationEngine()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private data class CachedCutoutEntry(
        val alphaMask: Bitmap,
        val edgeContourMask: Bitmap
    )

    private data class CachedHumanEntry(
        val edgeContourMask: Bitmap?,
        val humanDetected: Boolean
    )

    private val cutoutCache = LruCache<String, CachedCutoutEntry>(12)
    private val humanMaskCache = LruCache<String, CachedHumanEntry>(12)
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())
    private val alertedNoHumanKeys = Collections.synchronizedSet(mutableSetOf<String>())

    fun clear() {
        cutoutCache.evictAll()
        humanMaskCache.evictAll()
        inFlightKeys.clear()
        alertedNoHumanKeys.clear()
    }

    /**
     * Renders an [AppliedEffectConfig] over [sourceFrame] onto [canvas].
     * When [effect.requiresSubjectCutout] is true, isolates the subject on-device and renders
     * the requested [SubjectCutoutLayer] (`outline_edge`, `behind_subject`, `subject_only`).
     */
    fun renderEffectOverFrame(
        canvas: Canvas,
        sourceFrame: Bitmap,
        width: Float,
        height: Float,
        effect: AppliedEffectConfig,
        cacheKey: String,
        timeMs: Long,
        isExport: Boolean,
        notifyIfNoHuman: Boolean = true,
        audioBeatEnergy: Float = -1f
    ) {
        val tSec = timeMs / 1000f
        val intensity = effect.intensity.coerceIn(0.1f, 1.0f)
        val dst = RectF(0f, 0f, width, height)

        // Optional CSS-style canvasFilter color matrix
        val filterColorMatrix = parseCanvasFilterMatrix(effect.canvasFilter, intensity)

        // Built-in Creator FX Tools (Matchcut, Tonekit, Gridfx, TriggerWave, Retroman)
        if (CreatorFxRenderer.canRender(effect)) {
            CreatorFxRenderer.render(
                canvas = canvas,
                sourceFrame = sourceFrame,
                dst = dst,
                width = width,
                height = height,
                effect = effect,
                colorMatrix = filterColorMatrix,
                timeMs = timeMs,
                intensity = intensity,
                audioBeatEnergy = audioBeatEnergy
            )
            return
        }

        // Strict human-only body-segmentation (e.g., Vibrant Star Power)
        if (effect.requiresHuman && effect.engine.equals("body-segmentation", ignoreCase = true)) {
            val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                if (filterColorMatrix != null) colorFilter = ColorMatrixColorFilter(filterColorMatrix)
            }
            canvas.drawBitmap(sourceFrame, null, dst, basePaint)

            val entry = resolveHumanOnlyEntry(sourceFrame, cacheKey, isExport)
            if (entry != null && entry.humanDetected && entry.edgeContourMask != null && !entry.edgeContourMask.isRecycled) {
                val params = MasterVideoEffectEngine.parseParams(effect.paramsJson)
                val outlineColor = MasterVideoEffectEngine.parseColor(
                    params?.optString("outlineColor"),
                    effect.accentColorArgb.toInt()
                )
                val starsCount = params?.optInt("starsCount", 20) ?: 20
                MasterVideoEffectOverlays.drawVibrantStarAura(
                    canvas = canvas,
                    edgeMask = entry.edgeContourMask,
                    dst = dst,
                    w = width,
                    h = height,
                    outlineColor = outlineColor,
                    tSec = tSec,
                    intensity = intensity,
                    starsCount = starsCount
                )
            } else if (entry != null && !entry.humanDetected && notifyIfNoHuman) {
                val alertKey = "${effect.effectId}_${cacheKey.substringBeforeLast('_')}"
                if (alertedNoHumanKeys.add(alertKey)) {
                    onNoHumanDetected?.invoke(
                        "No human subject detected for ${effect.name}. Use a clip with a visible person for the star aura."
                    )
                }
            }
            return
        }

        // Bundled Master Pack six-engine rendering (canvas2d, shader-filter, blend-overlay, overlay-particles, ui-overlay)
        if (!effect.requiresSubjectCutout && MasterVideoEffectEngine.canRender(effect)) {
            MasterVideoEffectEngine.render(
                canvas = canvas,
                sourceFrame = sourceFrame,
                dst = dst,
                width = width,
                height = height,
                effect = effect,
                colorMatrix = filterColorMatrix,
                timeMs = timeMs,
                intensity = intensity
            )
            return
        }

        if (!effect.requiresSubjectCutout || effect.cutoutLayer == SubjectCutoutLayer.NONE) {
            renderFullFrameEffect(
                canvas = canvas,
                sourceFrame = sourceFrame,
                dst = dst,
                width = width,
                height = height,
                effect = effect,
                colorMatrix = filterColorMatrix,
                tSec = tSec,
                intensity = intensity
            )
            return
        }

        // Resolve or schedule on-device subject cutout mask
        val entry = resolveCutoutEntry(sourceFrame, cacheKey, isExport)
        val alphaMask = entry?.alphaMask
        val edgeMask = entry?.edgeContourMask

        when (effect.cutoutLayer) {
            SubjectCutoutLayer.OUTLINE_EDGE -> {
                // 1. Draw base frame (with optional subtle filter)
                val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    if (filterColorMatrix != null) colorFilter = ColorMatrixColorFilter(filterColorMatrix)
                }
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)

                // 2. Draw animated silhouette contour aura around the subject
                val pulse = 0.65f + 0.35f * sin(tSec * 6.5f)
                val accent = effect.accentColorArgb.toInt()
                val secondary = effect.secondaryColorArgb.toInt()
                val blendedColor = blendColors(accent, secondary, (0.5f + 0.5f * sin(tSec * 3.8f)))

                if (edgeMask != null && !edgeMask.isRecycled) {
                    // Outer neon halo pass
                    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = PorterDuffColorFilter(blendedColor, PorterDuff.Mode.SRC_IN)
                        alpha = (235f * intensity * pulse).roundToInt().coerceIn(60, 255)
                        maskFilter = BlurMaskFilter(max(6f, min(width, height) * 0.022f), BlurMaskFilter.Blur.NORMAL)
                    }
                    canvas.save()
                    val jitterX = if (effect.animKind == "flashPulse" || effect.animKind == "glitchJitter") {
                        sin(tSec * 28f) * 4f * intensity
                    } else 0f
                    canvas.translate(jitterX, 0f)
                    canvas.drawBitmap(edgeMask, null, dst, haloPaint)
                    canvas.restore()

                    // Crisp bright inner core contour
                    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        colorFilter = PorterDuffColorFilter(blendColors(blendedColor, Color.WHITE, 0.45f), PorterDuff.Mode.SRC_IN)
                        alpha = (255f * intensity).roundToInt().coerceIn(80, 255)
                    }
                    canvas.drawBitmap(edgeMask, null, dst, corePaint)

                    // Optional lightning arcs for Superpowers / flashPulse
                    if (effect.animKind == "flashPulse" || effect.name.contains("lightning", ignoreCase = true)) {
                        drawLightningArcsAroundSubject(canvas, width, height, blendedColor, tSec, intensity)
                    }
                } else {
                    // Instant soft silhouette halo fallback while ML Kit computes first frame
                    drawFallbackSubjectAura(canvas, width, height, blendedColor, tSec, intensity)
                }
            }

            SubjectCutoutLayer.BEHIND_SUBJECT -> {
                // 1. Draw backdrop frame (optionally dimmed or tinted slightly so behind-subject elements pop)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    if (filterColorMatrix != null) colorFilter = ColorMatrixColorFilter(filterColorMatrix)
                }
                canvas.drawBitmap(sourceFrame, null, dst, bgPaint)

                // Optional subtle atmospheric wash behind the subject
                val accent = effect.accentColorArgb.toInt()
                val secondary = effect.secondaryColorArgb.toInt()
                drawBehindSubjectBackdropFx(canvas, width, height, effect, accent, secondary, tSec, intensity)

                if (alphaMask != null && !alphaMask.isRecycled) {
                    val isolatedSubject = extractIsolatedSubject(sourceFrame, alphaMask)
                    try {
                        // 2. Draw clone trails (Clone Jutsu / Phantom Clone / Tri-Split) BEHIND the crisp subject
                        val spreadPx = width * (0.09f + 0.06f * sin(tSec * 3.4f)) * intensity
                        val isCloneEffect = effect.animKind == "cloneSpread" ||
                            effect.name.contains("clone", ignoreCase = true) ||
                            effect.name.contains("split", ignoreCase = true) ||
                            effect.name.contains("echo", ignoreCase = true)

                        if (isCloneEffect) {
                            val leftClonePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                colorFilter = PorterDuffColorFilter(
                                    Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent)),
                                    PorterDuff.Mode.SRC_ATOP
                                )
                                alpha = (175f * intensity).roundToInt().coerceIn(50, 220)
                            }
                            val rightClonePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                colorFilter = PorterDuffColorFilter(
                                    Color.argb(120, Color.red(secondary), Color.green(secondary), Color.blue(secondary)),
                                    PorterDuff.Mode.SRC_ATOP
                                )
                                alpha = (175f * intensity).roundToInt().coerceIn(50, 220)
                            }
                            canvas.save()
                            canvas.translate(-spreadPx, -spreadPx * 0.08f)
                            canvas.drawBitmap(isolatedSubject, null, dst, leftClonePaint)
                            canvas.restore()

                            canvas.save()
                            canvas.translate(spreadPx, spreadPx * 0.08f)
                            canvas.drawBitmap(isolatedSubject, null, dst, rightClonePaint)
                            canvas.restore()
                        }

                        // 3. Composite the crisp isolated subject cleanly in front!
                        val zoomBoost = if (effect.animKind == "zoomPulse") {
                            1f + 0.065f * intensity * (0.5f + 0.5f * sin(tSec * 4.2f))
                        } else 1f
                        canvas.save()
                        if (zoomBoost != 1f) {
                            canvas.scale(zoomBoost, zoomBoost, width * 0.5f, height * 0.5f)
                        }
                        canvas.drawBitmap(isolatedSubject, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                        canvas.restore()
                    } finally {
                        isolatedSubject.recycle()
                    }
                }
            }

            SubjectCutoutLayer.SUBJECT_ONLY -> {
                // 1. Draw slightly desaturated/clean background so subject pops dramatically
                val bgMatrix = ColorMatrix().apply { setSaturation(1f - 0.55f * intensity) }
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(bgMatrix)
                }
                canvas.drawBitmap(sourceFrame, null, dst, bgPaint)

                // 2. Render stylized subject strictly masked to foreground person
                if (alphaMask != null && !alphaMask.isRecycled) {
                    val isolatedSubject = extractIsolatedSubject(sourceFrame, alphaMask)
                    try {
                        val subjectMatrix = filterColorMatrix ?: ColorMatrix().apply {
                            setSaturation(1f + 0.48f * intensity)
                        }
                        val subjectPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            colorFilter = ColorMatrixColorFilter(subjectMatrix)
                        }
                        val bounce = if (effect.animKind == "zoomPulse" || effect.animKind == "shakeLoop") {
                            1f + 0.04f * intensity * sin(tSec * 6f)
                        } else 1f
                        canvas.save()
                        canvas.scale(bounce, bounce, width * 0.5f, height * 0.5f)
                        canvas.drawBitmap(isolatedSubject, null, dst, subjectPaint)
                        canvas.restore()

                        // Soft subject sparkles / rim shimmer
                        drawSubjectSparkles(canvas, width, height, effect.accentColorArgb.toInt(), tSec, intensity)
                    } finally {
                        isolatedSubject.recycle()
                    }
                } else {
                    canvas.drawBitmap(sourceFrame, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    drawSubjectSparkles(canvas, width, height, effect.accentColorArgb.toInt(), tSec, intensity)
                }
            }

            SubjectCutoutLayer.NONE -> {
                canvas.drawBitmap(sourceFrame, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }
        }
    }

    /**
     * Renders full-frame Video & Photo procedural effects onto [canvas] from [sourceFrame].
     */
    private fun renderFullFrameEffect(
        canvas: Canvas,
        sourceFrame: Bitmap,
        dst: RectF,
        width: Float,
        height: Float,
        effect: AppliedEffectConfig,
        colorMatrix: ColorMatrix?,
        tSec: Float,
        intensity: Float
    ) {
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (colorMatrix != null) colorFilter = ColorMatrixColorFilter(colorMatrix)
        }
        val cx = width * 0.5f
        val cy = height * 0.5f
        val accent = effect.accentColorArgb.toInt()
        val secondary = effect.secondaryColorArgb.toInt()

        when (effect.animKind) {
            "zoomPulse" -> {
                val pulse = 1f + 0.14f * intensity * (0.5f + 0.5f * sin(tSec * 4.5f))
                canvas.save()
                canvas.scale(pulse, pulse, cx, cy)
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)
                canvas.restore()
            }
            "slowZoom" -> {
                val slow = 1f + 0.12f * intensity * ((tSec * 0.18f) % 1f)
                canvas.save()
                canvas.scale(slow, slow, cx, cy)
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)
                canvas.restore()
            }
            "shakeLoop" -> {
                val dx = sin(tSec * 32f) * width * 0.022f * intensity
                val dy = cos(tSec * 27f) * height * 0.018f * intensity
                val rot = sin(tSec * 21f) * 2.2f * intensity
                canvas.save()
                canvas.scale(1.08f, 1.08f, cx, cy)
                canvas.rotate(rot, cx, cy)
                canvas.translate(dx, dy)
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)
                canvas.restore()
            }
            "swingLoop" -> {
                val angle = sin(tSec * 3.4f) * 6.5f * intensity
                canvas.save()
                canvas.scale(1.12f, 1.12f, cx, cy)
                canvas.rotate(angle, cx, cy)
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)
                canvas.restore()
            }
            "flashPulse" -> {
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)
                val beat = abs(sin(tSec * 6.2f))
                val flashAlpha = ((beat * beat * beat) * 165f * intensity).roundToInt().coerceIn(0, 220)
                if (flashAlpha > 4) {
                    canvas.drawColor(Color.argb(flashAlpha, Color.red(accent), Color.green(accent), Color.blue(accent)))
                }
            }
            "blurPulse" -> {
                val blurAmt = (0.35f + 0.55f * (0.5f + 0.5f * sin(tSec * 3.2f))) * intensity
                val blurred = VisualEffectsEngine.blurBitmapFast(sourceFrame, blurAmt)
                canvas.drawBitmap(blurred, null, dst, basePaint)
                if (blurred !== sourceFrame) blurred.recycle()
                // Crisp center focus halo
                val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, max(width, height) * 0.55f,
                        intArrayOf(Color.TRANSPARENT, Color.argb((72 * intensity).roundToInt(), Color.red(accent), Color.green(accent), Color.blue(accent))),
                        floatArrayOf(0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(dst, haloPaint)
            }
            "glitchJitter" -> {
                val shift = (sin(tSec * 26f) * width * 0.018f * intensity)
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)
                val cyanPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent)), PorterDuff.Mode.SRC_ATOP)
                    alpha = (115f * intensity).roundToInt().coerceIn(30, 175)
                }
                val redPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(Color.argb(120, Color.red(secondary), Color.green(secondary), Color.blue(secondary)), PorterDuff.Mode.SRC_ATOP)
                    alpha = (115f * intensity).roundToInt().coerceIn(30, 175)
                }
                canvas.save()
                canvas.translate(shift, 0f)
                canvas.drawBitmap(sourceFrame, null, dst, cyanPaint)
                canvas.restore()
                canvas.save()
                canvas.translate(-shift, 0f)
                canvas.drawBitmap(sourceFrame, null, dst, redPaint)
                canvas.restore()

                // Horizontal VHS / glitch scan slices
                val slicePaint = Paint().apply {
                    color = Color.argb((80 * intensity).roundToInt(), 255, 255, 255)
                }
                for (i in 0 until 4) {
                    val sy = ((sin(tSec * 14f + i * 2.3f) * 0.5f + 0.5f) * height)
                    canvas.drawRect(0f, sy, width, sy + max(2f, height * 0.005f), slicePaint)
                }
            }
            "neonPulse" -> {
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)
                val pulse = 0.55f + 0.45f * sin(tSec * 5.0f)
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(8f, min(width, height) * 0.032f)
                    shader = LinearGradient(0f, 0f, width, height, accent, secondary, Shader.TileMode.CLAMP)
                    alpha = (195f * intensity * pulse).roundToInt().coerceIn(40, 235)
                    maskFilter = BlurMaskFilter(max(10f, min(width, height) * 0.04f), BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawRect(dst, borderPaint)
            }
            "cloneSpread" -> {
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)
                val spread = width * 0.055f * intensity * (0.5f + 0.5f * sin(tSec * 3.8f))
                val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (95f * intensity).roundToInt().coerceIn(25, 130)
                }
                canvas.save()
                canvas.translate(-spread, 0f)
                canvas.drawBitmap(sourceFrame, null, dst, ghostPaint)
                canvas.restore()
                canvas.save()
                canvas.translate(spread, 0f)
                canvas.drawBitmap(sourceFrame, null, dst, ghostPaint)
                canvas.restore()
            }
            else -> {
                // shimmerGlow & default prism light sweep
                canvas.drawBitmap(sourceFrame, null, dst, basePaint)
                val sweepX = ((tSec * 0.45f) % 1.4f - 0.2f) * width
                val flarePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        sweepX, height * 0.3f, max(width, height) * 0.65f,
                        intArrayOf(
                            Color.argb((125f * intensity).roundToInt(), Color.red(accent), Color.green(accent), Color.blue(accent)),
                            Color.argb((55f * intensity).roundToInt(), Color.red(secondary), Color.green(secondary), Color.blue(secondary)),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(dst, flarePaint)
            }
        }
    }

    /**
     * Draws custom Master JSON transition flair (RGB split, neon flash, prism streak, impact shake)
     * across seam windows in [FrameCompositor].
     */
    fun drawTransitionCustomOverlay(
        canvas: Canvas,
        width: Float,
        height: Float,
        animKind: String?,
        accentArgb: Long,
        rawT: Float
    ) {
        if (animKind.isNullOrBlank()) return
        val peak = sin(rawT * PI).toFloat().coerceIn(0f, 1f)
        if (peak <= 0.04f) return
        val accent = accentArgb.toInt()
        when (animKind) {
            "glitchJitter" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 6) {
                    val y = height * ((i * 0.17f + rawT * 0.35f) % 1f)
                    val h = height * (0.015f + (i % 3) * 0.012f)
                    p.color = Color.argb((peak * 140f).roundToInt(), Color.red(accent), Color.green(accent), Color.blue(accent))
                    canvas.drawRect(0f, y, width, y + h, p)
                }
            }
            "neonPulse", "shimmerGlow" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        width * rawT, height * 0.5f, max(width, height) * 0.72f,
                        intArrayOf(
                            Color.argb((peak * 165f).roundToInt(), Color.red(accent), Color.green(accent), Color.blue(accent)),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, p)
            }
            "flashPulse" -> {
                val alpha = (peak * peak * 185f).roundToInt().coerceIn(0, 220)
                canvas.drawColor(Color.argb(alpha, Color.red(accent), Color.green(accent), Color.blue(accent)))
            }
        }
    }

    private fun resolveCutoutEntry(
        sourceFrame: Bitmap,
        cacheKey: String,
        isExport: Boolean
    ): CachedCutoutEntry? {
        cutoutCache.get(cacheKey)?.let { return it }

        if (isExport) {
            return runCatching {
                val conf = runBlocking { segmentationEngine.computeConfidenceMask(sourceFrame) }
                val alphaMask = segmentationEngine.buildMaskBitmap(conf, threshold = 0.48f, edgeFeatherPx = 3f)
                val edgeMask = buildSilhouetteEdgeBitmap(conf, threshold = 0.48f)
                CachedCutoutEntry(alphaMask, edgeMask).also { cutoutCache.put(cacheKey, it) }
            }.getOrNull()
        }

        if (inFlightKeys.add(cacheKey)) {
            val copy = sourceFrame.copy(Bitmap.Config.ARGB_8888, false)
            scope.launch {
                try {
                    val conf = segmentationEngine.computeConfidenceMask(copy)
                    val alphaMask = segmentationEngine.buildMaskBitmap(conf, threshold = 0.48f, edgeFeatherPx = 3f)
                    val edgeMask = buildSilhouetteEdgeBitmap(conf, threshold = 0.48f)
                    cutoutCache.put(cacheKey, CachedCutoutEntry(alphaMask, edgeMask))
                    onMaskReady()
                } catch (_: Throwable) {
                    // Ignore transient failure
                } finally {
                    copy.recycle()
                    inFlightKeys.remove(cacheKey)
                }
            }
        }
        return null
    }

    private fun resolveHumanOnlyEntry(
        sourceFrame: Bitmap,
        cacheKey: String,
        isExport: Boolean
    ): CachedHumanEntry? {
        humanMaskCache.get(cacheKey)?.let { return it }

        if (isExport) {
            return runCatching {
                val res = runBlocking { segmentationEngine.computeHumanOnlyMask(sourceFrame) }
                val edge = if (res.humanDetected && res.mask != null) {
                    buildSilhouetteEdgeBitmap(res.mask, threshold = 0.55f)
                } else null
                CachedHumanEntry(edge, res.humanDetected).also { humanMaskCache.put(cacheKey, it) }
            }.getOrNull()
        }

        val flightKey = "human_$cacheKey"
        if (inFlightKeys.add(flightKey)) {
            val copy = sourceFrame.copy(Bitmap.Config.ARGB_8888, false)
            scope.launch {
                try {
                    val res = segmentationEngine.computeHumanOnlyMask(copy)
                    val edge = if (res.humanDetected && res.mask != null) {
                        buildSilhouetteEdgeBitmap(res.mask, threshold = 0.55f)
                    } else null
                    humanMaskCache.put(cacheKey, CachedHumanEntry(edge, res.humanDetected))
                    onMaskReady()
                } catch (_: Throwable) {
                    // Ignore transient failure
                } finally {
                    copy.recycle()
                    inFlightKeys.remove(flightKey)
                }
            }
        }
        return null
    }

    /**
     * Extracts a crisp silhouette outline bitmap (morphological gradient: dilated - eroded foreground)
     * for neon, lightning, and rainbow body contour overlays.
     */
    private fun buildSilhouetteEdgeBitmap(
        data: ConfidenceMaskData,
        threshold: Float
    ): Bitmap {
        val w = data.width
        val h = data.height
        val bin = BooleanArray(w * h) { data.confidences[it] >= threshold }
        val pixels = IntArray(w * h)
        val radius = max(2, min(w, h) / 72)

        for (y in radius until (h - radius)) {
            val row = y * w
            for (x in radius until (w - radius)) {
                val center = bin[row + x]
                var hasFg = center
                var hasBg = !center
                if (!hasFg || !hasBg) {
                    if (bin[row + x - radius] || bin[row + x + radius] ||
                        bin[(y - radius) * w + x] || bin[(y + radius) * w + x]
                    ) hasFg = true
                    if (!bin[row + x - radius] || !bin[row + x + radius] ||
                        !bin[(y - radius) * w + x] || !bin[(y + radius) * w + x]
                    ) hasBg = true
                }
                if (hasFg && hasBg) {
                    pixels[row + x] = Color.WHITE
                }
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    private fun extractIsolatedSubject(sourceFrame: Bitmap, alphaMask: Bitmap): Bitmap {
        val w = sourceFrame.width
        val h = sourceFrame.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(sourceFrame, 0f, 0f, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        c.drawBitmap(alphaMask, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), p)
        return out
    }

    private fun drawBehindSubjectBackdropFx(
        canvas: Canvas,
        width: Float,
        height: Float,
        effect: AppliedEffectConfig,
        accent: Int,
        secondary: Int,
        tSec: Float,
        intensity: Float
    ) {
        val cx = width * 0.5f
        val cy = height * 0.48f
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, max(width, height) * 0.62f,
                intArrayOf(
                    Color.argb((120f * intensity).roundToInt(), Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Color.argb((65f * intensity).roundToInt(), Color.red(secondary), Color.green(secondary), Color.blue(secondary)),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, haloPaint)

        // Orbiting stardust particles behind subject
        val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 14) {
            val angle = tSec * (0.7f + (i % 4) * 0.25f) + i * 0.45f
            val rx = width * (0.18f + (i % 5) * 0.08f)
            val ry = height * (0.14f + (i % 4) * 0.09f)
            val px = cx + cos(angle) * rx
            val py = cy + sin(angle) * ry
            val r = (2.5f + (i % 3) * 2.2f) * (min(width, height) / 360f)
            particlePaint.color = if (i % 2 == 0) accent else secondary
            particlePaint.alpha = (180f * intensity * (0.5f + 0.5f * sin(tSec * 4f + i))).roundToInt().coerceIn(30, 230)
            canvas.drawCircle(px, py, r, particlePaint)
        }
    }

    private fun drawLightningArcsAroundSubject(
        canvas: Canvas,
        width: Float,
        height: Float,
        color: Int,
        tSec: Float,
        intensity: Float
    ) {
        val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = blendColors(color, Color.WHITE, 0.35f)
            style = Paint.Style.STROKE
            strokeWidth = max(2.5f, min(width, height) * 0.008f)
            alpha = (220f * intensity).roundToInt().coerceIn(60, 255)
            maskFilter = BlurMaskFilter(6f, BlurMaskFilter.Blur.SOLID)
        }
        val cx = width * 0.5f
        val cy = height * 0.52f
        val rx = width * 0.30f
        val ry = height * 0.36f
        for (b in 0 until 4) {
            val baseAngle = tSec * 2.2f + b * (PI.toFloat() / 2f)
            val path = Path()
            for (step in 0..5) {
                val a = baseAngle + step * 0.22f
                val jitter = sin(tSec * 36f + step * 2.7f + b) * width * 0.028f
                val x = cx + cos(a) * (rx + jitter)
                val y = cy + sin(a) * (ry + jitter)
                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, boltPaint)
        }
    }

    private fun drawFallbackSubjectAura(
        canvas: Canvas,
        width: Float,
        height: Float,
        color: Int,
        tSec: Float,
        intensity: Float
    ) {
        val pulse = 0.7f + 0.3f * sin(tSec * 5f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = max(6f, min(width, height) * 0.018f)
            alpha = (180f * intensity * pulse).roundToInt().coerceIn(40, 220)
            maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawOval(RectF(width * 0.22f, height * 0.16f, width * 0.78f, height * 0.88f), p)
    }

    private fun drawSubjectSparkles(
        canvas: Canvas,
        width: Float,
        height: Float,
        color: Int,
        tSec: Float,
        intensity: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = blendColors(color, Color.WHITE, 0.55f) }
        val sf = min(width, height) / 360f
        for (i in 0 until 8) {
            val twinkle = 0.35f + 0.65f * abs(sin(tSec * 4.5f + i * 1.3f))
            val x = width * (0.28f + ((i * 19) % 44) / 100f)
            val y = height * (0.20f + ((i * 29) % 58) / 100f)
            val r = (4f + (i % 3) * 2.2f) * sf * twinkle
            paint.alpha = (220f * intensity * twinkle).roundToInt().coerceIn(30, 240)
            canvas.drawLine(x - r, y, x + r, y, paint.apply { strokeWidth = 2f * sf })
            canvas.drawLine(x, y - r, x, y + r, paint)
        }
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val r = (Color.red(c1) * (1f - t) + Color.red(c2) * t).roundToInt()
        val g = (Color.green(c1) * (1f - t) + Color.green(c2) * t).roundToInt()
        val b = (Color.blue(c1) * (1f - t) + Color.blue(c2) * t).roundToInt()
        return Color.rgb(r, g, b)
    }

    /**
     * Parses CSS-like `canvasFilter` directives from Master JSON items (`saturate(1.4)`,
     * `contrast(1.2)`, `brightness(1.08)`, `sepia(0.35)`, `grayscale(0.6)`) into an Android [ColorMatrix].
     */
    private fun parseCanvasFilterMatrix(rawFilter: String, intensity: Float): ColorMatrix? {
        if (rawFilter.isBlank()) return null
        val lower = rawFilter.lowercase()
        val combined = ColorMatrix()
        var modified = false

        Regex("""saturate\(([\d.]+)\)""").find(lower)?.groupValues?.get(1)?.toFloatOrNull()?.let { v ->
            val sat = 1f + (v - 1f) * intensity
            val m = ColorMatrix().apply { setSaturation(sat.coerceIn(0f, 3f)) }
            combined.postConcat(m)
            modified = true
        }
        Regex("""grayscale\(([\d.]+)\)""").find(lower)?.groupValues?.get(1)?.toFloatOrNull()?.let { v ->
            val sat = (1f - v.coerceIn(0f, 1f) * intensity).coerceIn(0f, 1f)
            val m = ColorMatrix().apply { setSaturation(sat) }
            combined.postConcat(m)
            modified = true
        }
        Regex("""contrast\(([\d.]+)\)""").find(lower)?.groupValues?.get(1)?.toFloatOrNull()?.let { v ->
            val c = 1f + (v - 1f) * intensity
            val t = (-0.5f * c + 0.5f) * 255f
            val m = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(m)
            modified = true
        }
        Regex("""brightness\(([\d.]+)\)""").find(lower)?.groupValues?.get(1)?.toFloatOrNull()?.let { v ->
            val b = 1f + (v - 1f) * intensity
            val m = ColorMatrix(
                floatArrayOf(
                    b, 0f, 0f, 0f, 0f,
                    0f, b, 0f, 0f, 0f,
                    0f, 0f, b, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(m)
            modified = true
        }
        Regex("""sepia\(([\d.]+)\)""").find(lower)?.groupValues?.get(1)?.toFloatOrNull()?.let { v ->
            val s = (v.coerceIn(0f, 1f) * intensity).coerceIn(0f, 1f)
            val inv = 1f - s
            val m = ColorMatrix(
                floatArrayOf(
                    inv + s * 0.393f, s * 0.769f, s * 0.189f, 0f, 0f,
                    s * 0.349f, inv + s * 0.686f, s * 0.168f, 0f, 0f,
                    s * 0.272f, s * 0.534f, inv + s * 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(m)
            modified = true
        }

        return if (modified) combined else null
    }
}
