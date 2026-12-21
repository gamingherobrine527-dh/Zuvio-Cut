package com.example.engine

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.ClipAnimationStyle
import com.example.model.ColorGradeConfig
import com.example.model.DrawOverlayConfig
import com.example.model.DrawPenStyle
import com.example.model.TimelineClip
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class MotionFrameState(
    val alpha: Float = 1f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val translateX: Float = 0f,
    val translateY: Float = 0f,
    val rotationDeg: Float = 0f,
    val vhsGlitchStrength: Float = 0f
)

object VisualEffectsEngine {

    /**
     * Computes combined Video Fade-In/Out and Clip In/Out/Combo animation transforms
     * deterministically from [playheadMs] so live Preview and MP4 Export match frame-for-frame.
     */
    fun computeClipMotion(
        clip: TimelineClip,
        playheadMs: Long,
        width: Float,
        height: Float
    ): MotionFrameState {
        val elapsed = (playheadMs - clip.startMs).coerceAtLeast(0L)
        val remaining = (clip.endMs - playheadMs).coerceAtLeast(0L)
        val duration = clip.durationMs.coerceAtLeast(1L)

        var alpha = 1f
        var scaleX = 1f
        var scaleY = 1f
        var tx = 0f
        var ty = 0f
        var rot = 0f
        var glitch = 0f

        // 1. Video Fade-In / Fade-Out (0.0s..3.0s)
        if (clip.fades.videoFadeInMs > 0L && elapsed < clip.fades.videoFadeInMs) {
            alpha *= (elapsed.toFloat() / clip.fades.videoFadeInMs).coerceIn(0f, 1f)
        }
        if (clip.fades.videoFadeOutMs > 0L && remaining < clip.fades.videoFadeOutMs) {
            alpha *= (remaining.toFloat() / clip.fades.videoFadeOutMs).coerceIn(0f, 1f)
        }

        // 2. IN Animation (active for BOTH and ON_ENTER)
        val anim = clip.animation
        val allowEnter = anim.animateMode == com.example.model.AnimatePlacementMode.BOTH ||
            anim.animateMode == com.example.model.AnimatePlacementMode.ON_ENTER ||
            anim.animateMode == com.example.model.AnimatePlacementMode.WHOLE_CLIP
        val allowExit = anim.animateMode == com.example.model.AnimatePlacementMode.BOTH ||
            anim.animateMode == com.example.model.AnimatePlacementMode.ON_EXIT ||
            anim.animateMode == com.example.model.AnimatePlacementMode.WHOLE_CLIP
        val dirSign = if (anim.direction == com.example.model.MotionDirection.DOWN) -1f else 1f
        if (allowEnter && anim.inStyle != ClipAnimationStyle.NONE && anim.inDurationMs > 0L && elapsed < anim.inDurationMs) {
            val p = (elapsed.toFloat() / anim.inDurationMs).coerceIn(0f, 1f)
            val m = evalAnimationStyle(anim.inStyle, p, isOut = false, width = width, height = height, elapsedMs = elapsed, dirSign = dirSign)
            alpha *= m.alpha
            scaleX *= m.scaleX
            scaleY *= m.scaleY
            tx += m.translateX
            ty += m.translateY
            rot += m.rotationDeg
            glitch = max(glitch, m.vhsGlitchStrength)
        }

        // 3. OUT Animation (active for BOTH and ON_EXIT)
        if (allowExit && anim.outStyle != ClipAnimationStyle.NONE && anim.outDurationMs > 0L && remaining < anim.outDurationMs) {
            val p = (1f - (remaining.toFloat() / anim.outDurationMs)).coerceIn(0f, 1f)
            val m = evalAnimationStyle(anim.outStyle, p, isOut = true, width = width, height = height, elapsedMs = elapsed, dirSign = dirSign)
            alpha *= m.alpha
            scaleX *= m.scaleX
            scaleY *= m.scaleY
            tx += m.translateX
            ty += m.translateY
            rot += m.rotationDeg
            glitch = max(glitch, m.vhsGlitchStrength)
        }

        // 4. COMBO Animation (runs across full clip or repeating period)
        if (anim.comboStyle != ClipAnimationStyle.NONE) {
            val cycleMs = anim.comboDurationMs.coerceIn(100L, 3000L)
            val p = ((elapsed % cycleMs).toFloat() / cycleMs.toFloat()).coerceIn(0f, 1f)
            val m = evalComboStyle(anim.comboStyle, p, width, height, elapsed, duration)
            alpha *= m.alpha
            scaleX *= m.scaleX
            scaleY *= m.scaleY
            tx += m.translateX
            ty += m.translateY
            rot += m.rotationDeg
            glitch = max(glitch, m.vhsGlitchStrength)
        }

        return MotionFrameState(
            alpha = alpha.coerceIn(0f, 1f),
            scaleX = scaleX,
            scaleY = scaleY,
            translateX = tx,
            translateY = ty,
            rotationDeg = rot,
            vhsGlitchStrength = glitch
        )
    }

    private fun evalAnimationStyle(
        style: ClipAnimationStyle,
        rawP: Float,
        isOut: Boolean,
        width: Float,
        height: Float,
        elapsedMs: Long,
        dirSign: Float = 1f
    ): MotionFrameState {
        // For IN: p goes 0 -> 1 (arriving). For OUT: p goes 0 -> 1 (departing).
        val easeOut = 1f - (1f - rawP).pow(3f)
        val t = if (isOut) 1f - easeOut else easeOut
        val inv = 1f - t
        return when (style) {
            ClipAnimationStyle.NONE -> MotionFrameState()
            ClipAnimationStyle.FADE -> MotionFrameState(alpha = t)
            ClipAnimationStyle.QUANTUM_SHAKE -> {
                val amp = inv * min(width, height) * 0.055f
                val dx = sin(elapsedMs * 0.095f) * amp
                val dy = cos(elapsedMs * 0.125f) * amp * 0.7f
                MotionFrameState(
                    alpha = (0.35f + 0.65f * t),
                    scaleX = 1f + inv * 0.08f,
                    scaleY = 1f + inv * 0.08f,
                    translateX = dx,
                    translateY = dy,
                    rotationDeg = sin(elapsedMs * 0.08f) * inv * 4.5f
                )
            }
            ClipAnimationStyle.ZOOM_POP -> {
                val overshoot = if (!isOut) {
                    val s = rawP
                    val back = 1f + 2.2f * (s - 1f).pow(3f) + 1.2f * (s - 1f).pow(2f)
                    back.coerceIn(0.15f, 1.22f)
                } else {
                    (1f - rawP * 0.75f).coerceAtLeast(0.1f)
                }
                MotionFrameState(alpha = t, scaleX = overshoot, scaleY = overshoot)
            }
            ClipAnimationStyle.FLIP_3D -> {
                val angleRad = inv * (PI.toFloat() * 0.5f)
                val sx = cos(angleRad).coerceAtLeast(0.04f)
                MotionFrameState(alpha = (0.25f + 0.75f * t), scaleX = sx, scaleY = 1f - inv * 0.08f)
            }
            ClipAnimationStyle.SLIDE_UP -> {
                val dir = (if (isOut) -1f else 1f) * dirSign
                MotionFrameState(alpha = t, translateY = dir * inv * height * 0.42f)
            }
            ClipAnimationStyle.VHS_GLITCH -> {
                val jitterX = sin(elapsedMs * 0.14f) * inv * width * 0.04f
                MotionFrameState(
                    alpha = if ((elapsedMs / 45L) % 3L == 0L && inv > 0.35f) 0.65f else t.coerceAtLeast(0.35f),
                    translateX = jitterX,
                    vhsGlitchStrength = inv
                )
            }
            ClipAnimationStyle.BASS_PULSE -> {
                val pulse = 1f + sin(rawP * PI.toFloat() * 2f) * 0.14f * (1f - rawP * 0.4f)
                MotionFrameState(alpha = (0.5f + 0.5f * t), scaleX = pulse, scaleY = pulse)
            }
        }
    }

    private fun evalComboStyle(
        style: ClipAnimationStyle,
        p: Float,
        width: Float,
        height: Float,
        elapsedMs: Long,
        @Suppress("UNUSED_PARAMETER") totalDurationMs: Long
    ): MotionFrameState {
        val wave = sin(p * 2f * PI.toFloat())
        return when (style) {
            ClipAnimationStyle.NONE -> MotionFrameState()
            ClipAnimationStyle.FADE -> MotionFrameState(alpha = 0.65f + 0.35f * cos(p * 2f * PI.toFloat()))
            ClipAnimationStyle.QUANTUM_SHAKE -> {
                val amp = min(width, height) * 0.02f
                MotionFrameState(
                    translateX = sin(elapsedMs * 0.09f) * amp,
                    translateY = cos(elapsedMs * 0.11f) * amp * 0.7f,
                    rotationDeg = sin(elapsedMs * 0.06f) * 2.2f
                )
            }
            ClipAnimationStyle.ZOOM_POP -> {
                val sc = 1f + 0.10f * abs(wave)
                MotionFrameState(scaleX = sc, scaleY = sc)
            }
            ClipAnimationStyle.FLIP_3D -> {
                val sx = cos(p * 2f * PI.toFloat())
                MotionFrameState(scaleX = if (abs(sx) < 0.05f) 0.05f else sx)
            }
            ClipAnimationStyle.SLIDE_UP -> {
                MotionFrameState(translateY = -abs(wave) * height * 0.06f)
            }
            ClipAnimationStyle.VHS_GLITCH -> {
                val burst = if (p > 0.78f) (p - 0.78f) / 0.22f else 0f
                MotionFrameState(
                    translateX = if (burst > 0f) sin(elapsedMs * 0.2f) * width * 0.025f else 0f,
                    vhsGlitchStrength = burst
                )
            }
            ClipAnimationStyle.BASS_PULSE -> {
                // Punchy 120 BPM beat thump
                val beat = ((elapsedMs % 500L) / 500f)
                val thump = 1f + (1f - beat).pow(3f) * 0.12f
                MotionFrameState(scaleX = thump, scaleY = thump)
            }
        }
    }

    /**
     * Computes audio fade-in / fade-out multiplier (`0f..1f`) for both live preview and MP4 export.
     */
    fun computeAudioFadeGain(clip: TimelineClip, playheadMs: Long): Float {
        val elapsed = (playheadMs - clip.startMs).coerceAtLeast(0L)
        val remaining = (clip.endMs - playheadMs).coerceAtLeast(0L)
        var gain = 1f
        if (clip.fades.audioFadeInMs > 0L && elapsed < clip.fades.audioFadeInMs) {
            gain *= (elapsed.toFloat() / clip.fades.audioFadeInMs).coerceIn(0f, 1f)
        }
        if (clip.fades.audioFadeOutMs > 0L && remaining < clip.fades.audioFadeOutMs) {
            gain *= (remaining.toFloat() / clip.fades.audioFadeOutMs).coerceIn(0f, 1f)
        }
        return gain
    }

    /**
     * Builds a combined Android [ColorMatrix] encoding Brightness, Contrast, Saturation,
     * Brilliance, Sharpen/Clarity tone punch, Highlights, Shadows, Temp, Hue, and Fade.
     */
    fun buildColorMatrix(grade: ColorGradeConfig): ColorMatrix {
        val cm = ColorMatrix()

        // 1. Saturation + Brilliance vibrance boost
        val sat = (1f + grade.saturation + grade.brilliance * 0.22f).coerceIn(0f, 2.5f)
        if (abs(sat - 1f) > 0.005f) {
            val satM = ColorMatrix()
            satM.setSaturation(sat)
            cm.postConcat(satM)
        }

        // 2. Hue rotation (-180..180 deg)
        if (abs(grade.hue) > 0.5f) {
            cm.postConcat(createHueMatrix(grade.hue))
        }

        // 3. Contrast + Clarity + Sharpen punch + Fade black-floor lift + Brightness + Highlights/Shadows
        val effectiveContrast = (1f + grade.contrast * 0.85f + grade.clarity * 0.35f + grade.sharpen * 0.22f - grade.fade * 0.24f)
            .coerceIn(0.35f, 2.4f)
        val brightnessOffset = (grade.brightness * 115f) +
            (grade.brilliance * 24f) +
            (grade.shadows * 38f) +
            (grade.highlights * 26f) +
            (grade.fade * 44f)
        val translate = 128f * (1f - effectiveContrast) + brightnessOffset

        // Temperature shift: warm (+R, -B) vs cool (-R, +B)
        val tempR = (1f + grade.temperature * 0.24f).coerceIn(0.65f, 1.35f)
        val tempG = (1f + grade.temperature * 0.05f).coerceIn(0.85f, 1.15f)
        val tempB = (1f - grade.temperature * 0.26f).coerceIn(0.65f, 1.35f)

        val toneM = ColorMatrix(
            floatArrayOf(
                effectiveContrast * tempR, 0f, 0f, 0f, translate,
                0f, effectiveContrast * tempG, 0f, 0f, translate,
                0f, 0f, effectiveContrast * tempB, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(toneM)
        return cm
    }

    private fun createHueMatrix(degrees: Float): ColorMatrix {
        val rad = degrees * (PI.toFloat() / 180f)
        val cosVal = cos(rad)
        val sinVal = sin(rad)
        val lumR = 0.213f
        val lumG = 0.715f
        val lumB = 0.072f
        return ColorMatrix(
            floatArrayOf(
                lumR + cosVal * (1f - lumR) + sinVal * (-lumR),
                lumG + cosVal * (-lumG) + sinVal * (-lumG),
                lumB + cosVal * (-lumB) + sinVal * (1f - lumB),
                0f, 0f,
                lumR + cosVal * (-lumR) + sinVal * 0.143f,
                lumG + cosVal * (1f - lumG) + sinVal * 0.140f,
                lumB + cosVal * (-lumB) + sinVal * (-0.283f),
                0f, 0f,
                lumR + cosVal * (-lumR) + sinVal * (-(1f - lumR)),
                lumG + cosVal * (-lumG) + sinVal * lumG,
                lumB + cosVal * (1f - lumB) + sinVal * lumB,
                0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    /**
     * Draws radial Vignette, film Grain, and VHS scanlines directly on [canvas].
     */
    fun drawPostGradingOverlays(
        canvas: Canvas,
        width: Float,
        height: Float,
        grade: ColorGradeConfig,
        vhsGlitchStrength: Float,
        timeMs: Long
    ) {
        // Vignette
        if (grade.vignette > 0.02f) {
            val radius = max(width, height) * 0.72f
            val alpha = (grade.vignette.coerceIn(0f, 1f) * 210f).roundToInt()
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    width * 0.5f,
                    height * 0.5f,
                    radius,
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(alpha, 5, 7, 12)),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width, height, vigPaint)
        }

        // Film Grain (fast deterministic PRNG speckles)
        if (grade.grain > 0.02f) {
            val count = (grade.grain * 260f).roundToInt().coerceIn(15, 280)
            var seed = ((timeMs / 40L) * 1103515245L + 12345L)
            val grainPaint = Paint().apply {
                strokeWidth = max(1.5f, width * 0.003f)
            }
            val grainAlpha = (grade.grain * 95f).roundToInt().coerceIn(12, 110)
            for (i in 0 until count) {
                seed = (seed * 1664525L + 1013904223L)
                val gx = (((seed ushr 16) and 0xFFFFL) / 65535f) * width
                seed = (seed * 1664525L + 1013904223L)
                val gy = (((seed ushr 16) and 0xFFFFL) / 65535f) * height
                grainPaint.color = if ((i and 1) == 0) {
                    Color.argb(grainAlpha, 255, 255, 255)
                } else {
                    Color.argb(grainAlpha, 12, 12, 18)
                }
                canvas.drawPoint(gx, gy, grainPaint)
            }
        }

        // VHS Glitch scanlines + chromatic bars
        if (vhsGlitchStrength > 0.05f) {
            val linePaint = Paint().apply {
                color = Color.argb((vhsGlitchStrength * 85f).roundToInt(), 0, 240, 255)
            }
            val pinkPaint = Paint().apply {
                color = Color.argb((vhsGlitchStrength * 75f).roundToInt(), 255, 40, 140)
            }
            val barH = max(3f, height * 0.012f)
            val bandY1 = ((timeMs * 0.45f) % height)
            val bandY2 = ((timeMs * 0.72f + height * 0.37f) % height)
            canvas.drawRect(0f, bandY1, width, bandY1 + barH, linePaint)
            canvas.drawRect(0f, bandY2, width, bandY2 + barH * 1.4f, pinkPaint)
        }
    }

    /**
     * Fast hardware-independent blur for Background-Only Blur (works identically in Preview & MP4 export).
     */
    fun blurBitmapFast(source: Bitmap, strength: Float): Bitmap {
        val factor = (0.06f + (1f - strength.coerceIn(0.1f, 1f)) * 0.14f).coerceIn(0.05f, 0.25f)
        val smallW = (source.width * factor).roundToInt().coerceAtLeast(18)
        val smallH = (source.height * factor).roundToInt().coerceAtLeast(18)
        val down = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val up = Bitmap.createScaledBitmap(down, source.width, source.height, true)
        if (down !== source && down !== up) down.recycle()
        return up
    }

    /**
     * Renders Freehand Draw vector strokes onto [canvas] with optional progressive reveal
     * (`progress` in `0f..1f`) across Basic, Airbrush, Neon Glow, and Dashed pen styles.
     */
    fun drawFreehandStrokes(
        canvas: Canvas,
        config: DrawOverlayConfig,
        width: Float,
        height: Float,
        revealProgress: Float
    ) {
        if (config.strokes.isEmpty()) return
        val scale = min(width, height) / 360f
        val totalStrokes = config.strokes.size

        config.strokes.forEachIndexed { idx, stroke ->
            if (stroke.points.size < 2) return@forEachIndexed
            val strokeFraction = if (!config.animateReveal) {
                1f
            } else {
                val segStart = idx.toFloat() / totalStrokes
                val segEnd = (idx + 1).toFloat() / totalStrokes
                ((revealProgress - segStart) / (segEnd - segStart)).coerceIn(0f, 1f)
            }
            if (strokeFraction <= 0.005f) return@forEachIndexed

            val fullPath = Path().apply {
                val p0 = stroke.points.first()
                moveTo(p0.x * width, p0.y * height)
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val cur = stroke.points[i]
                    val midX = ((prev.x + cur.x) * 0.5f) * width
                    val midY = ((prev.y + cur.y) * 0.5f) * height
                    quadTo(prev.x * width, prev.y * height, midX, midY)
                }
                val last = stroke.points.last()
                lineTo(last.x * width, last.y * height)
            }

            val drawPath = if (strokeFraction < 0.995f) {
                val partial = Path()
                val pm = PathMeasure(fullPath, false)
                pm.getSegment(0f, pm.length * strokeFraction, partial, true)
                partial
            } else fullPath

            val strokeW = (stroke.strokeWidthPx * scale).coerceAtLeast(2f)
            val baseColor = stroke.colorArgb.toInt()
            val alphaInt = (stroke.opacity.coerceIn(0.05f, 1f) * 255f).roundToInt()

            when (stroke.penStyle) {
                DrawPenStyle.BASIC -> {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = strokeW
                        color = baseColor
                        alpha = alphaInt
                    }
                    canvas.drawPath(drawPath, p)
                }

                DrawPenStyle.AIRBRUSH -> {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = strokeW * 1.65f
                        color = baseColor
                        alpha = (alphaInt * 0.72f).roundToInt()
                        maskFilter = BlurMaskFilter(max(4f, strokeW * 0.85f), BlurMaskFilter.Blur.NORMAL)
                    }
                    canvas.drawPath(drawPath, p)
                }

                DrawPenStyle.NEON_GLOW -> {
                    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = strokeW * 2.1f
                        color = baseColor
                        alpha = (alphaInt * 0.85f).roundToInt()
                        maskFilter = BlurMaskFilter(max(6f, strokeW * 1.1f), BlurMaskFilter.Blur.NORMAL)
                    }
                    val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = strokeW * 0.58f
                        color = Color.WHITE
                        alpha = alphaInt
                    }
                    canvas.drawPath(drawPath, glowPaint)
                    canvas.drawPath(drawPath, corePaint)
                }

                DrawPenStyle.DASHED -> {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = strokeW
                        color = baseColor
                        alpha = alphaInt
                        pathEffect = DashPathEffect(floatArrayOf(strokeW * 2.2f, strokeW * 1.7f), 0f)
                    }
                    canvas.drawPath(drawPath, p)
                }
            }
        }
    }
}
