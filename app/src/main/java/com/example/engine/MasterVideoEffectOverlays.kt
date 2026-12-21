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
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Companion renderer for [MasterVideoEffectEngine] covering:
 *  - `blend-overlay` (light leaks, god rays, blooms, manga speed lines, comic flames, textures)
 *  - `overlay-particles` (butterflies, petals, leaves, snow, clouds, smoke, starfield, hearts, sparkles)
 *  - `ui-overlay` (music players, countdown 3-to-1, IG popup/frame, comic badge, dual phone, spinning CD)
 *  - `body-segmentation` (`Vibrant Star Power` golden human-only contour + twinkling stars)
 */
object MasterVideoEffectOverlays {

    private fun basePaint(cm: ColorMatrix?): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (cm != null) colorFilter = ColorMatrixColorFilter(cm)
        }

    fun renderBlendOverlay(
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
        intensity: Float,
        accent: Int,
        secondary: Int
    ) {
        canvas.drawBitmap(source, null, dst, basePaint(cm))
        val cx = w / 2f
        val cy = h / 2f

        when (fxType) {
            "light-leak", "color-leak", "retro-flash", "light-sweep", "soft-veil", "nebula-blur", "bloom" -> {
                val c1 = if (fxType == "retro-flash") MasterVideoEffectEngine.parseColor(params?.optString("warmTint"), 0xFFFEF3C7.toInt()) else accent
                val c2 = secondary
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                }
                when (fxType) {
                    "light-sweep" -> {
                        val sx = -w * 0.3f + w * 1.6f * phase
                        val bw = w * 0.22f
                        p.shader = LinearGradient(sx - bw, 0f, sx + bw, h * 0.4f, intArrayOf(Color.TRANSPARENT, c1, Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
                        p.alpha = (220f * intensity).roundToInt()
                        canvas.drawRect(dst, p)
                    }
                    "retro-flash" -> {
                        val env = (1f - phase) * (1f - phase)
                        canvas.drawRect(dst, Paint().apply {
                            color = c1
                            alpha = (env * 215f * intensity).roundToInt().coerceIn(0, 230)
                        })
                    }
                    "bloom", "soft-veil" -> {
                        val tiny = Bitmap.createScaledBitmap(source, max(12, source.width / 10), max(12, source.height / 10), true)
                        canvas.drawBitmap(tiny, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                            alpha = (120f * intensity).roundToInt()
                        })
                        tiny.recycle()
                        p.color = c1
                        p.alpha = (48f * intensity).roundToInt()
                        canvas.drawRect(dst, p)
                    }
                    else -> {
                        val lx = cx + sin(phase * 2f * PI.toFloat()) * w * 0.45f
                        p.shader = RadialGradient(lx, cy * 0.7f, max(w, h) * 0.72f, c1, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                        p.alpha = (165f * intensity).roundToInt()
                        canvas.drawRect(dst, p)
                        p.shader = RadialGradient(w - lx, h * 0.8f, max(w, h) * 0.6f, c2, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                        p.alpha = (120f * intensity).roundToInt()
                        canvas.drawRect(dst, p)
                    }
                }
            }

            "god-rays", "radial-shimmer" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accent
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                    alpha = (110f * intensity).roundToInt()
                }
                val rays = 8
                val baseAng = if (fxType == "radial-shimmer") phase * 360f else 35f + sin(tSec * 2f) * 8f
                canvas.save()
                canvas.translate(if (fxType == "radial-shimmer") cx else 0f, if (fxType == "radial-shimmer") cy else 0f)
                canvas.rotate(baseAng)
                val len = max(w, h) * 1.4f
                for (i in 0 until rays) {
                    val a = i * (2f * PI.toFloat() / rays)
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(cos(a - 0.12f) * len, sin(a - 0.12f) * len)
                        lineTo(cos(a + 0.12f) * len, sin(a + 0.12f) * len)
                        close()
                    }
                    canvas.drawPath(path, p)
                }
                canvas.restore()
            }

            "speed-lines", "manga-speedlines" -> {
                val count = params?.optInt("lines", params.optInt("count", 36)) ?: 36
                val lineCol = MasterVideoEffectEngine.parseColor(params?.optString("color"), if (fxType == "manga-speedlines") Color.BLACK else accent)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = lineCol
                    strokeCap = Paint.Cap.ROUND
                    alpha = (175f * intensity).roundToInt()
                }
                val maxR = max(w, h) * 0.85f
                for (i in 0 until count) {
                    val ang = i * (2f * PI.toFloat() / count) + (if (fxType == "speed-lines") phase * 0.8f else sin(tSec * 14f + i) * 0.03f)
                    val innerR = min(w, h) * (0.34f + 0.14f * ((i * 37) % 11) / 11f)
                    p.strokeWidth = 2f + ((i * 13) % 5)
                    canvas.drawLine(
                        cx + cos(ang) * innerR, cy + sin(ang) * innerR,
                        cx + cos(ang) * maxR, cy + sin(ang) * maxR, p
                    )
                }
            }

            "comic-lightning" -> {
                val boltCol = MasterVideoEffectEngine.parseColor(params?.optString("color"), 0xFFFDE047.toInt())
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = boltCol
                    style = Paint.Style.STROKE
                    strokeWidth = max(3f, w * 0.01f)
                    alpha = (225f * intensity * (0.65f + 0.35f * sin(tSec * 22f))).roundToInt().coerceIn(0, 255)
                }
                val seed = (tSec * 10f).toInt()
                for (b in 0 until 6) {
                    val path = Path()
                    val sx = ((b * 173 + seed * 37) % 100) / 100f * w
                    val sy = if (b % 2 == 0) 0f else h
                    path.moveTo(sx, sy)
                    var px = sx; var py = sy
                    for (seg in 1..4) {
                        px += (sin(seed + b * 5f + seg * 2.1f) * w * 0.09f)
                        py += (if (b % 2 == 0) 1f else -1f) * h * 0.11f
                        path.lineTo(px, py)
                    }
                    canvas.drawPath(path, p)
                }
            }

            "comic-flames" -> {
                val flameP = Paint(Paint.ANTI_ALIAS_FLAG)
                val tongues = 10
                val tw = w / tongues
                for (i in 0 until tongues) {
                    val fh = h * (0.14f + 0.14f * abs(sin(tSec * 7f + i * 1.1f))) * intensity
                    val fx = i * tw
                    val path = Path().apply {
                        moveTo(fx, h)
                        quadTo(fx + tw * 0.5f, h - fh * 1.4f, fx + tw, h)
                        close()
                    }
                    flameP.color = if (i % 2 == 0) accent else secondary
                    flameP.alpha = (200f * intensity).roundToInt()
                    canvas.drawPath(path, flameP)
                }
            }

            "crumpled-paper", "newspaper-print", "brush-texture", "grunge", "plastic-sheen", "doodle-burn", "sketch-doodle", "light-wave" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = if (fxType == "brush-texture") max(6f, w * 0.02f) else 2.2f
                    color = when (fxType) {
                        "plastic-sheen" -> Color.WHITE
                        "doodle-burn" -> 0xFFF97316.toInt()
                        "sketch-doodle" -> Color.WHITE
                        "light-wave" -> accent
                        "newspaper-print" -> 0xFFD97706.toInt()
                        else -> 0xFF334155.toInt()
                    }
                    alpha = (115f * intensity).roundToInt()
                }
                val step = if (fxType == "crumpled-paper" || fxType == "sketch-doodle") (tSec * 8f).toInt() else 0
                for (i in 0 until 12) {
                    val y0 = ((i * 89 + step * 31) % 100) / 100f * h
                    val path = Path().apply {
                        moveTo(0f, y0)
                        quadTo(w * 0.33f, y0 + sin(tSec * 2f + i) * h * 0.08f, w * 0.66f, y0 - cos(tSec * 2.3f + i) * h * 0.06f)
                        lineTo(w, y0 + sin(i * 1.7f) * h * 0.05f)
                    }
                    canvas.drawPath(path, p)
                }
                if (fxType == "newspaper-print") {
                    canvas.drawRect(dst, Paint().apply {
                        color = 0x55B45309
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                    })
                }
            }
        }
    }

    fun renderParticlesOverlay(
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
        intensity: Float,
        accent: Int
    ) {
        if (fxType == "heart-blur" || fxType == "sparkle-blur") {
            val tiny = Bitmap.createScaledBitmap(source, max(10, source.width / 8), max(10, source.height / 8), true)
            canvas.drawBitmap(tiny, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            tiny.recycle()
        } else {
            canvas.drawBitmap(source, null, dst, basePaint(cm))
        }

        val count = (params?.optInt("count", 18) ?: 18).coerceIn(1, 50)
        val col = MasterVideoEffectEngine.parseColor(params?.optString("color"), accent)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = col
            alpha = (225f * intensity).roundToInt().coerceIn(40, 255)
        }

        for (i in 0 until count) {
            val seedX = ((i * 173 + 41) % 997) / 997f
            val seedY = ((i * 317 + 97) % 991) / 991f
            val sz = max(5f, min(w, h) * (0.025f + (i % 4) * 0.01f))
            val fallY = when (fxType) {
                "hearts", "heart-blur", "smoke" -> ((seedY - phase * 0.85f + 2f) % 1f) * h
                "snow", "snow-bloom", "petals", "leaves" -> ((seedY + phase) % 1f) * h
                else -> (seedY + sin(tSec * 1.4f + i) * 0.08f).coerceIn(0f, 1f) * h
            }
            val px = ((seedX + sin(tSec * 1.8f + i * 1.3f) * 0.07f + (if (fxType == "cloud-drift" || fxType == "sparkle-sweep") phase else 0f) + 2f) % 1f) * w

            when (fxType) {
                "butterfly" -> {
                    val flap = 0.35f + 0.65f * abs(sin(tSec * 8f + i * 1.7f))
                    val bw = sz * 1.5f
                    p.alpha = (225f * intensity).roundToInt()
                    canvas.drawOval(RectF(px - bw * flap, fallY - sz * 0.7f, px, fallY + sz * 0.5f), p)
                    canvas.drawOval(RectF(px, fallY - sz * 0.7f, px + bw * flap, fallY + sz * 0.5f), p)
                }
                "hearts", "heart-blur" -> {
                    val hp = Path().apply {
                        moveTo(px, fallY + sz * 0.6f)
                        cubicTo(px - sz, fallY, px - sz * 0.7f, fallY - sz * 0.8f, px, fallY - sz * 0.25f)
                        cubicTo(px + sz * 0.7f, fallY - sz * 0.8f, px + sz, fallY, px, fallY + sz * 0.6f)
                        close()
                    }
                    canvas.drawPath(hp, p)
                }
                "petals", "leaves" -> {
                    canvas.save()
                    canvas.translate(px, fallY); canvas.rotate(sin(tSec * 2.5f + i) * 45f + i * 23f)
                    canvas.drawOval(RectF(-sz, -sz * 0.45f, sz, sz * 0.45f), p)
                    canvas.restore()
                }
                "cloud-drift", "smoke" -> {
                    val r = max(24f, min(w, h) * (0.14f + (i % 3) * 0.06f))
                    p.color = Color.argb((75f * intensity).roundToInt(), Color.red(col), Color.green(col), Color.blue(col))
                    p.maskFilter = BlurMaskFilter(r * 0.5f, BlurMaskFilter.Blur.NORMAL)
                    canvas.drawCircle(px, fallY, r, p)
                }
                "starfield", "sparkle-sweep", "sparkle-blur" -> {
                    val tw = 0.4f + 0.6f * abs(sin(tSec * 5f + i * 1.9f))
                    drawFourPointStar(canvas, px, fallY, sz * tw * 1.35f, p)
                }
                else -> {
                    if (fxType == "snow-bloom") {
                        p.maskFilter = BlurMaskFilter(sz * 0.6f, BlurMaskFilter.Blur.NORMAL)
                    }
                    canvas.drawCircle(px, fallY, sz * 0.45f, p)
                }
            }
        }
    }

    fun renderUiOverlay(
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
        intensity: Float,
        accent: Int
    ) {
        val bp = basePaint(cm)
        when (fxType) {
            "dual-phone" -> {
                canvas.drawColor(0xFF0F172A.toInt())
                val gap = w * 0.04f
                val pw = (w - gap * 3f) / 2f
                val ph = h * 0.72f
                val top = (h - ph) / 2f
                val frameP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 4f }
                listOf(gap, gap * 2f + pw).forEach { left ->
                    val r = RectF(left, top, left + pw, top + ph)
                    canvas.save()
                    canvas.clipPath(Path().apply { addRoundRect(r, 26f, 26f, Path.Direction.CW) })
                    canvas.drawBitmap(source, null, r, bp)
                    canvas.restore()
                    canvas.drawRoundRect(r, 26f, 26f, frameP)
                }
            }

            "countdown" -> {
                canvas.drawBitmap(source, null, dst, bp)
                val from = params?.optInt("from", 3) ?: 3
                val current = (from - (phase * from).toInt()).coerceIn(1, from)
                val cx = w / 2f; val cy = h / 2f; val r = min(w, h) * 0.24f
                canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((150f * intensity).roundToInt(), 0, 0, 0) })
                canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 4f })
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textAlign = Paint.Align.CENTER
                    textSize = r * 1.15f
                    isFakeBoldText = true
                }
                canvas.drawText("$current", cx, cy + tp.textSize * 0.35f, tp)
            }

            "player-ui" -> {
                canvas.drawBitmap(source, null, dst, bp)
                val bar = RectF(w * 0.08f, h * 0.78f, w * 0.92f, h * 0.93f)
                canvas.drawRoundRect(bar, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((185f * intensity).roundToInt(), 15, 23, 42)
                })
                val progW = (bar.width() - 36f) * phase
                canvas.drawLine(bar.left + 18f, bar.top + bar.height() * 0.42f, bar.right - 18f, bar.top + bar.height() * 0.42f, Paint().apply {
                    color = Color.argb(120, 255, 255, 255); strokeWidth = 4f
                })
                canvas.drawLine(bar.left + 18f, bar.top + bar.height() * 0.42f, bar.left + 18f + progW, bar.top + bar.height() * 0.42f, Paint().apply {
                    color = accent; strokeWidth = 5f
                })
                canvas.drawCircle(bar.centerX(), bar.top + bar.height() * 0.74f, min(w, h) * 0.032f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            }

            "cd-player" -> {
                canvas.drawBitmap(source, null, dst, bp)
                val r = min(w, h) * 0.18f
                val cx = w - r - 20f; val cy = h - r - 20f
                canvas.save(); canvas.translate(cx, cy); canvas.rotate(tSec * 120f)
                canvas.drawCircle(0f, 0f, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((210f * intensity).roundToInt(), 30, 41, 59) })
                canvas.drawCircle(0f, 0f, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.STROKE; strokeWidth = 4f })
                canvas.drawCircle(0f, 0f, r * 0.25f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                canvas.restore()
            }

            "social-popup", "social-frame", "comic-badge" -> {
                canvas.drawBitmap(source, null, dst, bp)
                val pop = 0.85f + 0.15f * sin(phase * PI.toFloat())
                val cardW = w * 0.76f * pop
                val cardH = min(h * 0.22f, cardW * 0.34f)
                val left = (w - cardW) / 2f
                val top = h * (if (fxType == "comic-badge") 0.12f else 0.70f)
                val rect = RectF(left, top, left + cardW, top + cardH)
                canvas.drawRoundRect(rect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (fxType == "comic-badge") accent else Color.argb((225f * intensity).roundToInt(), 255, 255, 255)
                })
                val label = if (fxType == "comic-badge") "SUPER LIKE ★" else "♥  Liked your post"
                canvas.drawText(label, rect.centerX(), rect.centerY() + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (fxType == "comic-badge") Color.WHITE else 0xFF0F172A.toInt()
                    textAlign = Paint.Align.CENTER
                    textSize = max(14f, rect.height() * 0.32f)
                    isFakeBoldText = true
                })
            }

            else -> canvas.drawBitmap(source, null, dst, bp)
        }
    }

    /**
     * Draws the golden glowing outline and twinkling 4-point star aura strictly around
     * a verified human silhouette mask for **Vibrant Star Power** (`requiresHuman = true`).
     */
    fun drawVibrantStarAura(
        canvas: Canvas,
        edgeMask: Bitmap,
        dst: RectF,
        w: Float,
        h: Float,
        outlineColor: Int,
        tSec: Float,
        intensity: Float,
        starsCount: Int = 20
    ) {
        val pulse = 0.72f + 0.28f * sin(tSec * 6f)
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(outlineColor, PorterDuff.Mode.SRC_IN)
            alpha = (240f * intensity * pulse).roundToInt().coerceIn(60, 255)
            maskFilter = BlurMaskFilter(max(8f, min(w, h) * 0.028f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawBitmap(edgeMask, null, dst, haloPaint)

        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
            alpha = (225f * intensity).roundToInt().coerceIn(80, 255)
        }
        canvas.drawBitmap(edgeMask, null, dst, corePaint)

        val starP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = outlineColor
            alpha = (245f * intensity).roundToInt().coerceIn(80, 255)
        }
        val whiteP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = (230f * intensity).roundToInt().coerceIn(80, 255)
        }
        val cx = w / 2f; val cy = h / 2f
        val rx = w * 0.34f; val ry = h * 0.42f
        for (i in 0 until starsCount.coerceIn(6, 32)) {
            val ang = i * (2f * PI.toFloat() / starsCount) + tSec * 0.8f
            val rMod = 0.82f + 0.28f * sin(tSec * 3.5f + i * 2.1f)
            val sx = cx + cos(ang) * rx * rMod
            val sy = cy + sin(ang) * ry * rMod
            val sr = max(6f, min(w, h) * 0.032f) * (0.55f + 0.45f * abs(sin(tSec * 5f + i)))
            drawFourPointStar(canvas, sx, sy, sr, starP)
            drawFourPointStar(canvas, sx, sy, sr * 0.48f, whiteP)
        }
    }

    private fun drawFourPointStar(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val inner = r * 0.28f
        val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + r, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + r)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - r, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        canvas.drawPath(path, paint)
    }
}
