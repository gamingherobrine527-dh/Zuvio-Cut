package com.example.engine

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.ActiveWordStyle
import com.example.model.ClipKeyframe
import com.example.model.EasingCurveType
import com.example.model.LightEffectConfig
import com.example.model.LightEffectType
import com.example.model.TextAnimationStyle
import com.example.model.TextFontPreset
import com.example.model.TextOverlayConfig
import com.example.model.TextTextureStyle
import com.example.model.TimelineClip
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class EvaluatedClipState(
    val offsetX: Float,
    val offsetY: Float,
    val scale: Float,
    val rotationDeg: Float,
    val opacity: Float,
    val flipH: Boolean,
    val flipV: Boolean
)

/**
 * Unified Keyframe & Easing Curve evaluator shared by Live Preview Canvas,
 * Interactive Selection Bounding Box, and Watermark-Free MP4 Export.
 */
object KeyframeEvaluator {

    const val SNAP_TOLERANCE_MS: Long = 130L

    fun evaluateEasing(curve: EasingCurveType, rawT: Float): Float {
        val t = rawT.coerceIn(0f, 1f)
        return when (curve) {
            EasingCurveType.LINEAR -> t
            EasingCurveType.EASE_IN -> t * t * t
            EasingCurveType.EASE_OUT -> 1f - (1f - t).pow(3)
            EasingCurveType.EASE_IN_OUT -> {
                if (t < 0.5f) 4f * t * t * t
                else 1f - (-2f * t + 2f).pow(3) / 2f
            }
            EasingCurveType.SMOOTH_BOUNCE -> {
                // Smooth elastic ease-out bounce that settles cleanly at 1.0
                if (t <= 0f) 0f
                else if (t >= 1f) 1f
                else {
                    val decay = exp((-6.2 * t)).toFloat()
                    val osc = cos((t * 3.15 * PI)).toFloat()
                    (1f - decay * osc).coerceIn(0f, 1.18f)
                }
            }
        }
    }

    fun evaluateClipState(clip: TimelineClip, playheadMs: Long): EvaluatedClipState {
        val t = clip.transform
        if (clip.keyframes.isEmpty()) {
            return EvaluatedClipState(
                offsetX = t.offsetX,
                offsetY = t.offsetY,
                scale = t.scale,
                rotationDeg = t.rotationDeg,
                opacity = clip.opacity.coerceIn(0f, 1f),
                flipH = t.flipH,
                flipV = t.flipV
            )
        }
        val sorted = clip.keyframes.sortedBy { it.timestampMs }
        val localMs = (playheadMs - clip.startMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))

        val first = sorted.first()
        if (localMs <= first.timestampMs || sorted.size == 1) {
            return EvaluatedClipState(
                offsetX = first.offsetX,
                offsetY = first.offsetY,
                scale = first.scale,
                rotationDeg = first.rotationDeg,
                opacity = first.opacity.coerceIn(0f, 1f),
                flipH = t.flipH,
                flipV = t.flipV
            )
        }
        val last = sorted.last()
        if (localMs >= last.timestampMs) {
            return EvaluatedClipState(
                offsetX = last.offsetX,
                offsetY = last.offsetY,
                scale = last.scale,
                rotationDeg = last.rotationDeg,
                opacity = last.opacity.coerceIn(0f, 1f),
                flipH = t.flipH,
                flipV = t.flipV
            )
        }

        // Find bounding segment [prev, next]
        var prev = first
        var next = last
        for (i in 0 until sorted.lastIndex) {
            if (localMs >= sorted[i].timestampMs && localMs <= sorted[i + 1].timestampMs) {
                prev = sorted[i]
                next = sorted[i + 1]
                break
            }
        }

        val span = (next.timestampMs - prev.timestampMs).coerceAtLeast(1L).toFloat()
        val rawT = ((localMs - prev.timestampMs) / span).coerceIn(0f, 1f)
        val eased = evaluateEasing(prev.easingToNext, rawT)

        fun lerp(a: Float, b: Float): Float = a + (b - a) * eased

        return EvaluatedClipState(
            offsetX = lerp(prev.offsetX, next.offsetX),
            offsetY = lerp(prev.offsetY, next.offsetY),
            scale = lerp(prev.scale, next.scale).coerceIn(0.15f, 4.5f),
            rotationDeg = lerp(prev.rotationDeg, next.rotationDeg),
            opacity = lerp(prev.opacity, next.opacity).coerceIn(0f, 1f),
            flipH = t.flipH,
            flipV = t.flipV
        )
    }

    fun findKeyframeNear(clip: TimelineClip, playheadMs: Long): ClipKeyframe? {
        if (clip.keyframes.isEmpty()) return null
        val localMs = (playheadMs - clip.startMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
        return clip.keyframes.minByOrNull { abs(it.timestampMs - localMs) }
            ?.takeIf { abs(it.timestampMs - localMs) <= SNAP_TOLERANCE_MS }
    }

    fun activeCurveAt(clip: TimelineClip, playheadMs: Long): EasingCurveType {
        if (clip.keyframes.isEmpty()) return EasingCurveType.EASE_IN_OUT
        val sorted = clip.keyframes.sortedBy { it.timestampMs }
        val localMs = (playheadMs - clip.startMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
        val prev = sorted.lastOrNull { it.timestampMs <= localMs + SNAP_TOLERANCE_MS } ?: sorted.first()
        return prev.easingToNext
    }
}

/**
 * Shared procedural Android Canvas renderer for all 7 Caption Textures and 8 Distinct Text Animations.
 * Consumed by BOTH the main 9:16 video canvas / MP4 export AND the #121218 live animated Caption Template cards.
 */
object TextTextureAndAnimPainter {

    fun applyTextTextureShader(
        paint: Paint,
        texture: TextTextureStyle,
        baseColorArgb: Int,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        phaseSec: Float
    ) {
        val w = (right - left).coerceAtLeast(24f)
        val h = (bottom - top).coerceAtLeast(16f)
        val shimmerShift = ((sin(phaseSec * 2.2f) + 1f) * 0.5f) * w * 0.65f

        when (texture) {
            TextTextureStyle.SOLID -> {
                paint.shader = null
                paint.color = baseColorArgb
            }
            TextTextureStyle.LIQUID_GOLD_FOIL -> {
                paint.shader = LinearGradient(
                    left - w * 0.25f + shimmerShift,
                    top,
                    right + shimmerShift * 0.35f,
                    bottom,
                    intArrayOf(
                        Color.rgb(168, 108, 20),
                        Color.rgb(255, 224, 112),
                        Color.rgb(255, 250, 205),
                        Color.rgb(232, 162, 32),
                        Color.rgb(142, 82, 14)
                    ),
                    floatArrayOf(0f, 0.28f, 0.50f, 0.74f, 1f),
                    Shader.TileMode.MIRROR
                )
            }
            TextTextureStyle.BRUSHED_CHROME -> {
                paint.shader = LinearGradient(
                    left,
                    top - h * 0.15f + (shimmerShift * 0.12f),
                    left + w * 0.22f,
                    bottom + h * 0.15f,
                    intArrayOf(
                        Color.rgb(112, 124, 142),
                        Color.rgb(245, 249, 255),
                        Color.rgb(156, 170, 192),
                        Color.rgb(255, 255, 255),
                        Color.rgb(88, 98, 116)
                    ),
                    floatArrayOf(0f, 0.26f, 0.50f, 0.74f, 1f),
                    Shader.TileMode.MIRROR
                )
            }
            TextTextureStyle.DISTRESSED_GRUNGE -> {
                val r = Color.red(baseColorArgb)
                val g = Color.green(baseColorArgb)
                val b = Color.blue(baseColorArgb)
                val dark = Color.rgb((r * 0.55f).roundToInt(), (g * 0.52f).roundToInt(), (b * 0.48f).roundToInt())
                val worn = Color.rgb(min(255, r + 35), min(255, g + 28), min(255, b + 20))
                paint.shader = LinearGradient(
                    left, top, right, bottom,
                    intArrayOf(worn, dark, baseColorArgb, dark, worn),
                    floatArrayOf(0f, 0.24f, 0.52f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            TextTextureStyle.RETRO_PAPER_GRAIN -> {
                paint.shader = LinearGradient(
                    left, top, left, bottom,
                    intArrayOf(
                        Color.rgb(254, 246, 228),
                        Color.rgb(241, 224, 192),
                        Color.rgb(225, 202, 164)
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            TextTextureStyle.HOLOGRAPHIC_GLASS -> {
                val shift = sin(phaseSec * 1.9f) * w * 0.4f
                paint.shader = LinearGradient(
                    left + shift, top, right + shift, bottom,
                    intArrayOf(
                        Color.rgb(142, 232, 255),
                        Color.rgb(248, 244, 255),
                        Color.rgb(249, 168, 212),
                        Color.rgb(196, 181, 253),
                        Color.rgb(125, 211, 252)
                    ),
                    floatArrayOf(0f, 0.25f, 0.52f, 0.76f, 1f),
                    Shader.TileMode.MIRROR
                )
            }
            TextTextureStyle.GLITTER_SPARKLE -> {
                val shift = sin(phaseSec * 3.1f) * w * 0.35f
                paint.shader = LinearGradient(
                    left - shift, top, right + shift, bottom,
                    intArrayOf(
                        Color.rgb(255, 240, 250),
                        Color.rgb(253, 186, 219),
                        Color.rgb(255, 251, 214),
                        Color.rgb(165, 220, 255),
                        Color.rgb(255, 240, 250)
                    ),
                    floatArrayOf(0f, 0.25f, 0.50f, 0.75f, 1f),
                    Shader.TileMode.MIRROR
                )
            }
            TextTextureStyle.MATTE_COMIC_INK -> {
                val topCol = if (baseColorArgb == Color.WHITE) Color.rgb(254, 240, 138) else baseColorArgb
                val botCol = Color.rgb(
                    (Color.red(topCol) * 0.86f).roundToInt(),
                    (Color.green(topCol) * 0.78f).roundToInt(),
                    (Color.blue(topCol) * 0.70f).roundToInt()
                )
                paint.shader = LinearGradient(
                    left, top, left, bottom,
                    intArrayOf(topCol, botCol),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        }
    }

    fun drawTexturePostAccents(
        canvas: Canvas,
        texture: TextTextureStyle,
        bounds: RectF,
        phaseSec: Float,
        scaleFactor: Float
    ) {
        when (texture) {
            TextTextureStyle.GLITTER_SPARKLE -> {
                val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                for (i in 0 until 7) {
                    val normX = ((i * 0.17f + 0.08f) % 0.92f) + 0.04f
                    val normY = ((i * 0.31f + 0.14f) % 0.76f) + 0.12f
                    val twinkle = (0.35f + 0.65f * abs(sin(phaseSec * 5.2f + i * 1.7f)))
                    val sx = bounds.left + bounds.width() * normX
                    val sy = bounds.top + bounds.height() * normY
                    val r = (4.5f + (i % 3) * 2.2f) * scaleFactor * twinkle
                    sparkPaint.alpha = (twinkle * 240f).roundToInt().coerceIn(40, 255)
                    val star = Path().apply {
                        moveTo(sx, sy - r)
                        quadTo(sx + r * 0.15f, sy - r * 0.15f, sx + r, sy)
                        quadTo(sx + r * 0.15f, sy + r * 0.15f, sx, sy + r)
                        quadTo(sx - r * 0.15f, sy + r * 0.15f, sx - r, sy)
                        quadTo(sx - r * 0.15f, sy - r * 0.15f, sx, sy - r)
                        close()
                    }
                    canvas.drawPath(star, sparkPaint)
                }
            }
            TextTextureStyle.DISTRESSED_GRUNGE -> {
                val gritPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(95, 18, 18, 24)
                }
                for (i in 0 until 16) {
                    val nx = ((i * 37 % 100) / 100f)
                    val ny = ((i * 53 % 100) / 100f)
                    val gx = bounds.left + bounds.width() * nx
                    val gy = bounds.top + bounds.height() * ny
                    val rw = (2f + (i % 4) * 1.4f) * scaleFactor
                    canvas.drawRect(gx, gy, gx + rw, gy + 1.5f * scaleFactor, gritPaint)
                }
            }
            TextTextureStyle.RETRO_PAPER_GRAIN -> {
                val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(46, 120, 88, 52)
                    strokeWidth = max(1f, 1.1f * scaleFactor)
                }
                for (i in 0 until 10) {
                    val nx = ((i * 29 + 7) % 100) / 100f
                    val ny = ((i * 41 + 11) % 100) / 100f
                    val x = bounds.left + bounds.width() * nx
                    val y = bounds.top + bounds.height() * ny
                    canvas.drawLine(x, y, x + 6f * scaleFactor, y + 1.5f * scaleFactor, fiberPaint)
                }
            }
            else -> Unit
        }
    }

    /**
     * Full-featured textured & animated text painter used by FrameCompositor and Caption Template live cards.
     */
    fun drawStyledText(
        canvas: Canvas,
        config: TextOverlayConfig,
        typeface: Typeface,
        lines: List<String>,
        textSizePx: Float,
        lineHeight: Float,
        maxLineWidth: Float,
        totalHeight: Float,
        width: Float,
        height: Float,
        clipElapsedMs: Long,
        clipDurationMs: Long,
        isLoopingPreview: Boolean = false
    ) {
        val scaleFactor = min(width, height) / 360f
        val speed = config.textAnimSpeed.coerceIn(0.5f, 2.5f)
        val rawSec = (clipElapsedMs / 1000f) * speed
        val animStyle = config.textAnimStyle
        val v1 = config.v1Spec

        fun evalV1Easing(name: String, raw: Float): Float {
            val t = raw.coerceIn(0f, 1f)
            return when (name.trim().lowercase()) {
                "linear" -> KeyframeEvaluator.evaluateEasing(EasingCurveType.LINEAR, t)
                "ease-in", "ease_in" -> KeyframeEvaluator.evaluateEasing(EasingCurveType.EASE_IN, t)
                "ease-in-out", "ease_in_out" -> KeyframeEvaluator.evaluateEasing(EasingCurveType.EASE_IN_OUT, t)
                else -> KeyframeEvaluator.evaluateEasing(EasingCurveType.EASE_OUT, t)
            }
        }

        // Entry / exit opacity & block transforms
        var textAlpha = 1f
        var blockScaleX = 1f
        var blockScaleY = 1f
        var blockTranslateY = 0f
        var glitchOffset = 0f
        var extraBlurAlpha = 1f
        var dynamicExtrudeBoost = 0f

        if (v1 != null) {
            val anim = v1.animation
            val inDur = anim.inDurationMs.coerceAtLeast(1L)
            val outDur = anim.outDurationMs.coerceAtLeast(1L)
            val effectiveElapsed = if (isLoopingPreview) {
                (clipElapsedMs % 1800L)
            } else {
                clipElapsedMs
            }
            val effectiveDur = if (isLoopingPreview) 1800L else clipDurationMs.coerceAtLeast(1L)

            // Entrance animation
            if (effectiveElapsed < inDur) {
                val rawIn = (effectiveElapsed.toFloat() / inDur.toFloat()).coerceIn(0f, 1f)
                val easedIn = evalV1Easing(anim.inEasing, rawIn)
                when (anim.inType.lowercase()) {
                    "pop" -> {
                        val overshoot = sin(rawIn * PI.toFloat()) * 0.08f
                        val s = (0.76f + 0.24f * easedIn + overshoot).coerceIn(0.5f, 1.12f)
                        blockScaleX = s
                        blockScaleY = s
                        textAlpha *= (easedIn * 1.4f).coerceIn(0f, 1f)
                    }
                    "scalein", "scale_in" -> {
                        val s = 0.80f + 0.20f * easedIn
                        blockScaleX = s
                        blockScaleY = s
                        textAlpha *= easedIn
                    }
                    "wordhighlight", "karaoke" -> {
                        textAlpha *= (0.4f + 0.6f * easedIn).coerceIn(0f, 1f)
                    }
                    else -> {
                        textAlpha *= easedIn
                    }
                }
            }

            // Exit animation
            val remainingMs = (effectiveDur - effectiveElapsed).coerceAtLeast(0L)
            if (anim.outDurationMs > 0L && remainingMs < outDur) {
                val rawOut = (remainingMs.toFloat() / outDur.toFloat()).coerceIn(0f, 1f)
                val easedOut = evalV1Easing(anim.outEasing, rawOut)
                textAlpha *= easedOut
            }
        } else {
            if (!isLoopingPreview) {
                if (config.fadeInMs > 0L && clipElapsedMs < config.fadeInMs) {
                    textAlpha *= (clipElapsedMs.toFloat() / config.fadeInMs).coerceIn(0f, 1f)
                }
                val remainingMs = (clipDurationMs - clipElapsedMs).coerceAtLeast(0L)
                if (config.fadeOutMs > 0L && remainingMs < config.fadeOutMs) {
                    textAlpha *= (remainingMs.toFloat() / config.fadeOutMs).coerceIn(0f, 1f)
                }
            }

            // Cycle time for looping preview cards vs real clip entry
            val cycleT = if (isLoopingPreview) ((rawSec % 2.0f) / 2.0f) else (rawSec / 0.85f).coerceIn(0f, 1f)

            when (animStyle) {
                TextAnimationStyle.SPRING_POP_IN -> {
                    val p = (cycleT * 2.2f).coerceIn(0f, 1f)
                    val eased = KeyframeEvaluator.evaluateEasing(EasingCurveType.SMOOTH_BOUNCE, p)
                    val s = 0.42f + 0.58f * eased
                    blockScaleX = s
                    blockScaleY = s
                    textAlpha *= (p * 3f).coerceIn(0f, 1f)
                }
                TextAnimationStyle.ELASTIC_BOUNCE -> {
                    val bounce = abs(sin(rawSec * 4.4f))
                    blockTranslateY = -bounce * 10f * scaleFactor
                    blockScaleX = 1f + (1f - bounce) * 0.06f
                    blockScaleY = 1f - (1f - bounce) * 0.05f
                }
                TextAnimationStyle.SLIDE_UP_BLUR -> {
                    val p = (cycleT * 2.0f).coerceIn(0f, 1f)
                    val eased = KeyframeEvaluator.evaluateEasing(EasingCurveType.EASE_OUT, p)
                    blockTranslateY = (1f - eased) * 26f * scaleFactor
                    extraBlurAlpha = (0.15f + 0.85f * eased).coerceIn(0f, 1f)
                    textAlpha *= extraBlurAlpha
                }
                TextAnimationStyle.GLITCH_FLICKER -> {
                    val burst = sin(rawSec * 15f) * sin(rawSec * 6.3f)
                    if (abs(burst) > 0.58f) {
                        glitchOffset = (burst * 8f) * scaleFactor
                        textAlpha *= if (burst > 0.82f) 0.78f else 1f
                    }
                }
                TextAnimationStyle.EXTRUDE_3D_POP -> {
                    val pulse = (0.55f + 0.45f * sin(rawSec * 3.6f))
                    dynamicExtrudeBoost = 4f + pulse * 7f
                }
                else -> Unit
            }
        }

        val alphaInt = (textAlpha * 255f).roundToInt().coerceIn(0, 255)
        if (alphaInt <= 0) return

        val saveLayer = canvas.saveLayer(RectF(0f, 0f, width, height), Paint().apply { alpha = alphaInt })
        canvas.translate(width * 0.5f, height * 0.5f + blockTranslateY)
        canvas.scale(blockScaleX, blockScaleY)
        canvas.translate(-width * 0.5f, -height * 0.5f)

        val isDevanagari = config.fontPreset == TextFontPreset.NOTO_DEVANAGARI ||
            lines.any { line -> line.any { it in '\u0900'..'\u097F' } }
        val resolvedTypeface = if (v1 != null && v1.fontWeight >= 700 && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            Typeface.create(typeface, v1.fontWeight.coerceIn(100, 1000), false)
        } else typeface
        val useFakeBold = v1 != null && v1.fontWeight >= 700
        val paintAlign = when (v1?.align?.lowercase()) {
            "left", "start" -> Paint.Align.LEFT
            "right", "end" -> Paint.Align.RIGHT
            else -> Paint.Align.CENTER
        }
        val baselineRatio = if (isDevanagari) 0.94f else 0.85f
        val startY = (height - totalHeight) * 0.5f + textSizePx * baselineRatio
        val textBounds = RectF(
            (width - maxLineWidth) * 0.5f,
            (height - totalHeight) * 0.5f,
            (width + maxLineWidth) * 0.5f,
            (height + totalHeight) * 0.5f
        )

        val effectiveLetterSpacing = if (isDevanagari) 0f else config.letterSpacingEm

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = resolvedTypeface
            isFakeBoldText = useFakeBold
            textSize = textSizePx
            letterSpacing = effectiveLetterSpacing
            textAlign = paintAlign
            if (v1 != null) {
                v1.shadow?.let { sh ->
                    setShadowLayer(
                        max(0.5f, sh.blurPx * scaleFactor),
                        sh.offsetX * scaleFactor,
                        sh.offsetY * scaleFactor,
                        sh.colorArgb.toInt()
                    )
                }
            } else if (config.shadowEnabled && config.shadowOpacity > 0.01f) {
                val angleRad = Math.toRadians(config.shadowAngleDeg.toDouble())
                val dx = (cos(angleRad) * config.shadowDistancePx).toFloat() * scaleFactor
                val dy = (sin(angleRad) * config.shadowDistancePx).toFloat() * scaleFactor
                val baseShadow = config.shadowColorArgb.toInt()
                val shAlpha = (255f * config.shadowOpacity.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
                val shColor = Color.argb(shAlpha, Color.red(baseShadow), Color.green(baseShadow), Color.blue(baseShadow))
                setShadowLayer(max(0.5f, config.shadowBlurPx * scaleFactor), dx, dy, shColor)
            }
        }
        val baseFillColor = config.textColorArgb.toInt()
        val fillAlphaInt = (Color.alpha(baseFillColor) * config.textOpacity.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        val effectiveFillColor = Color.argb(fillAlphaInt, Color.red(baseFillColor), Color.green(baseFillColor), Color.blue(baseFillColor))
        applyTextTextureShader(
            paint = fillPaint,
            texture = config.textureStyle,
            baseColorArgb = effectiveFillColor,
            left = textBounds.left,
            top = textBounds.top,
            right = textBounds.right,
            bottom = textBounds.bottom,
            phaseSec = rawSec
        )
        fillPaint.alpha = fillAlphaInt

        val effectiveStrokeWidth = when {
            config.textureStyle == TextTextureStyle.MATTE_COMIC_INK -> max(config.strokeWidthPx, 8f)
            else -> config.strokeWidthPx
        }
        val rawStrokeColor = when {
            config.textureStyle == TextTextureStyle.MATTE_COMIC_INK && Color.alpha(config.strokeColorArgb.toInt()) == 0 -> Color.rgb(15, 23, 42)
            else -> config.strokeColorArgb.toInt()
        }
        val strokeAlphaInt = (Color.alpha(rawStrokeColor) * config.strokeOpacity.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        val effectiveStrokeColor = Color.argb(strokeAlphaInt, Color.red(rawStrokeColor), Color.green(rawStrokeColor), Color.blue(rawStrokeColor))

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = resolvedTypeface
            isFakeBoldText = useFakeBold
            textSize = textSizePx
            letterSpacing = effectiveLetterSpacing
            textAlign = paintAlign
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (effectiveStrokeWidth * scaleFactor).coerceAtLeast(0f)
            color = effectiveStrokeColor
        }

        val rawGlowColor = config.glowColorArgb.toInt()
        val glowAlpha = (Color.alpha(rawGlowColor) * config.glowIntensity.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        val glowPaint = if (config.glowRadiusPx > 0.5f && glowAlpha > 0) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = resolvedTypeface
                isFakeBoldText = useFakeBold
                textSize = textSizePx
                letterSpacing = effectiveLetterSpacing
                textAlign = paintAlign
                color = Color.argb(glowAlpha, Color.red(rawGlowColor), Color.green(rawGlowColor), Color.blue(rawGlowColor))
                maskFilter = BlurMaskFilter(max(2f, config.glowRadiusPx * scaleFactor), BlurMaskFilter.Blur.NORMAL)
            }
        } else null

        val effectiveExtrudeDepth = config.extrude3dDepthPx + dynamicExtrudeBoost +
            if (config.textureStyle == TextTextureStyle.MATTE_COMIC_INK && config.extrude3dDepthPx <= 0f) 5f else 0f
        val effectiveExtrudeColor = if (Color.alpha(config.extrude3dColorArgb.toInt()) > 0) {
            config.extrude3dColorArgb.toInt()
        } else if (effectiveExtrudeDepth > 0.5f) {
            Color.rgb(15, 23, 42)
        } else 0
        val extrudePaint = if (effectiveExtrudeDepth > 0.5f && Color.alpha(effectiveExtrudeColor) > 0) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = resolvedTypeface
                isFakeBoldText = useFakeBold
                textSize = textSizePx
                letterSpacing = effectiveLetterSpacing
                textAlign = paintAlign
                color = effectiveExtrudeColor
            }
        } else null

        // Optional backdrop box/pill (supports ROUNDED_BOX block mode and HUGGED_LINE per-line pills)
        val v1Bg = v1?.backgroundBox
        val rawBgColor = v1Bg?.colorArgb ?: config.backgroundColorArgb
        val effectiveBgAlpha = (Color.alpha(rawBgColor.toInt()) * config.bgOpacity.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        val shouldDrawBg = effectiveBgAlpha > 0 && config.bgMode != com.example.model.TextBackgroundMode.NONE
        if (shouldDrawBg) {
            val bgColorInt = Color.argb(effectiveBgAlpha, Color.red(rawBgColor.toInt()), Color.green(rawBgColor.toInt()), Color.blue(rawBgColor.toInt()))
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColorInt }
            val padH = ((v1Bg?.paddingPx?.times(1.15f)) ?: config.bgWidthPad) * scaleFactor
            val padV = (v1Bg?.paddingPx ?: (if (isDevanagari) config.bgHeightPad + 4f else config.bgHeightPad)) * scaleFactor
            val cornerR = (v1Bg?.cornerRadiusPx ?: 14f) * scaleFactor
            val offX = config.bgOffsetX * scaleFactor
            val offY = config.bgOffsetY * scaleFactor

            if (config.bgMode == com.example.model.TextBackgroundMode.HUGGED_LINE && lines.size > 1) {
                lines.forEachIndexed { idx, line ->
                    val lw = fillPaint.measureText(line)
                    val ly = startY + idx * lineHeight
                    val left = (width * 0.5f - lw * 0.5f - padH + offX).coerceAtLeast(width * 0.02f)
                    val right = (width * 0.5f + lw * 0.5f + padH + offX).coerceAtMost(width * 0.98f)
                    val lineRect = RectF(
                        left,
                        ly - textSizePx * 0.86f - padV * 0.55f + offY,
                        right,
                        ly + textSizePx * 0.24f + padV * 0.55f + offY
                    )
                    canvas.drawRoundRect(lineRect, cornerR, cornerR, bgPaint)
                }
            } else {
                val left = (width * 0.5f - maxLineWidth * 0.5f - padH + offX).coerceAtLeast(width * 0.02f)
                val right = (width * 0.5f + maxLineWidth * 0.5f + padH + offX).coerceAtMost(width * 0.98f)
                val bgRect = RectF(
                    left,
                    (height - totalHeight) * 0.5f - padV + offY,
                    right,
                    (height + totalHeight) * 0.5f + padV + offY
                )
                canvas.drawRoundRect(bgRect, cornerR, cornerR, bgPaint)
            }
        }

        val isKaraoke = if (v1 != null) {
            config.karaokeEnabled || v1.animation.inType.equals("wordHighlight", ignoreCase = true)
        } else {
            config.karaokeEnabled || animStyle == TextAnimationStyle.KARAOKE_PILL
        }

        when {
            isKaraoke -> {
                val allWords = lines.map { line -> line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }
                val totalWords = allWords.sumOf { it.size }.coerceAtLeast(1)
                val progress = if (isLoopingPreview) {
                    (rawSec * 0.65f) % 1f
                } else {
                    ((clipElapsedMs.toFloat() * speed) / clipDurationMs.toFloat()).coerceIn(0f, 0.999f)
                }
                val activeGlobalIdx = (progress * totalWords).toInt().coerceIn(0, totalWords - 1)
                val wordPhase = (progress * totalWords) - activeGlobalIdx
                val activeStyle = config.activeWordStyle

                val wordFill = Paint(fillPaint).apply { textAlign = Paint.Align.LEFT }
                val wordStroke = Paint(strokePaint).apply { textAlign = Paint.Align.LEFT }
                val wordGlow = glowPaint?.let { Paint(it).apply { textAlign = Paint.Align.LEFT } }
                val accentColor = config.karaokeHighlightArgb.toInt()
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
                val spaceW = wordFill.measureText(" ")
                val topFactor = if (isDevanagari) 1.02f else 0.86f
                val bottomFactor = if (isDevanagari) 0.34f else 0.22f

                var wordCursor = 0
                allWords.forEachIndexed { lineIdx, words ->
                    val y = startY + lineIdx * lineHeight
                    val widths = words.map { wordFill.measureText(it) }
                    val totalLineW = widths.sum() + spaceW * (words.size - 1).coerceAtLeast(0)
                    var x = (width - totalLineW) * 0.5f

                    words.forEachIndexed { wIdx, word ->
                        val wWidth = widths[wIdx]
                        val isActive = wordCursor == activeGlobalIdx
                        val padX = 8f * scaleFactor
                        val padY = (if (isDevanagari) 6f else 4.5f) * scaleFactor
                        val wordRect = RectF(
                            (x - padX).coerceAtLeast(width * 0.02f),
                            y - textSizePx * topFactor - padY * 0.35f,
                            (x + wWidth + padX).coerceAtMost(width * 0.98f),
                            y + textSizePx * bottomFactor + padY * 0.35f
                        )

                        canvas.save()
                        if (isActive) {
                            when (activeStyle) {
                                ActiveWordStyle.PILL_BOX -> {
                                    canvas.drawRoundRect(wordRect, 11f * scaleFactor, 11f * scaleFactor, pillPaint)
                                }
                                ActiveWordStyle.COLOR_POP -> {
                                    // Pure high-contrast color pop without pill backdrop
                                }
                                ActiveWordStyle.NEON_GLOW -> {
                                    val neonPaint = Paint(wordFill).apply {
                                        shader = null
                                        color = accentColor
                                        maskFilter = BlurMaskFilter(max(6f, 12f * scaleFactor), BlurMaskFilter.Blur.NORMAL)
                                    }
                                    canvas.drawText(word, x, y, neonPaint)
                                    canvas.drawText(word, x, y, neonPaint)
                                }
                                ActiveWordStyle.SCRIPT_CONTRAST -> {
                                    val cx = x + wWidth * 0.5f
                                    val cy = y - textSizePx * 0.3f
                                    canvas.rotate(-5.5f, cx, cy)
                                    canvas.scale(1.12f, 1.12f, cx, cy)
                                }
                                ActiveWordStyle.SCALE_POP -> {
                                    val pop = 1f + 0.24f * sin(wordPhase.coerceIn(0f, 1f) * PI.toFloat()).coerceAtLeast(0.55f)
                                    val cx = x + wWidth * 0.5f
                                    val cy = y - textSizePx * 0.3f
                                    canvas.scale(pop, pop, cx, cy)
                                }
                                ActiveWordStyle.SCRIBBLE_RING -> {
                                    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = accentColor
                                        style = Paint.Style.STROKE
                                        strokeWidth = max(3f, 3.8f * scaleFactor)
                                        strokeCap = Paint.Cap.ROUND
                                    }
                                    val ringRect = RectF(
                                        wordRect.left - 3f * scaleFactor,
                                        wordRect.top - 2f * scaleFactor,
                                        wordRect.right + 3f * scaleFactor,
                                        wordRect.bottom + 2f * scaleFactor
                                    )
                                    canvas.save()
                                    canvas.rotate(-2.5f, ringRect.centerX(), ringRect.centerY())
                                    canvas.drawOval(ringRect, ringPaint)
                                    canvas.restore()
                                }
                                ActiveWordStyle.UNDERLINE -> {
                                    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = accentColor
                                        strokeCap = Paint.Cap.ROUND
                                    }
                                    val barH = max(4f, 5.2f * scaleFactor)
                                    val barTop = y + textSizePx * (if (isDevanagari) 0.24f else 0.14f)
                                    canvas.drawRoundRect(
                                        RectF(x, barTop, x + wWidth, barTop + barH),
                                        barH * 0.5f, barH * 0.5f, barPaint
                                    )
                                }
                                ActiveWordStyle.RANSOM_TILE -> {
                                    val cx = wordRect.centerX()
                                    val cy = wordRect.centerY()
                                    canvas.save()
                                    canvas.rotate(if (wordCursor % 2 == 0) -4.2f else 4.2f, cx, cy)
                                    canvas.drawRect(wordRect, pillPaint)
                                    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = Color.rgb(15, 23, 42)
                                        style = Paint.Style.STROKE
                                        strokeWidth = max(2f, 2.5f * scaleFactor)
                                    }
                                    canvas.drawRect(wordRect, border)
                                    canvas.restore()
                                }
                                ActiveWordStyle.TORN_PAPER -> {
                                    val paperPath = Path().apply {
                                        moveTo(wordRect.left, wordRect.top + 3f * scaleFactor)
                                        val steps = 6
                                        val dx = wordRect.width() / steps
                                        for (s in 1..steps) {
                                            lineTo(
                                                wordRect.left + s * dx,
                                                wordRect.top + (if (s % 2 == 0) 0f else 3.5f * scaleFactor)
                                            )
                                        }
                                        lineTo(wordRect.right, wordRect.bottom - 2f * scaleFactor)
                                        for (s in steps downTo 0) {
                                            lineTo(
                                                wordRect.left + s * dx,
                                                wordRect.bottom - (if (s % 2 == 0) 0f else 3.5f * scaleFactor)
                                            )
                                        }
                                        close()
                                    }
                                    canvas.drawPath(paperPath, pillPaint)
                                }
                                ActiveWordStyle.STICKER_STACK -> {
                                    val cx = x + wWidth * 0.5f
                                    val cy = y - textSizePx * 0.3f
                                    canvas.scale(1.10f, 1.10f, cx, cy)
                                    val stickerOutline = Paint(wordStroke).apply {
                                        color = Color.WHITE
                                        strokeWidth = max(8f, 13f * scaleFactor)
                                        setShadowLayer(7f * scaleFactor, 0f, 3f * scaleFactor, Color.argb(165, 10, 12, 20))
                                    }
                                    canvas.drawText(word, x, y, stickerOutline)
                                }
                            }
                        }

                        wordGlow?.let { canvas.drawText(word, x, y, it) }
                        val drawStandardStroke = effectiveStrokeWidth > 0.5f && Color.alpha(effectiveStrokeColor) > 0 &&
                            (!isActive || activeStyle !in setOf(ActiveWordStyle.PILL_BOX, ActiveWordStyle.RANSOM_TILE, ActiveWordStyle.TORN_PAPER))
                        if (drawStandardStroke) {
                            canvas.drawText(word, x, y, wordStroke)
                        }

                        if (isActive) {
                            wordFill.shader = null
                            wordFill.typeface = if (activeStyle == ActiveWordStyle.SCRIPT_CONTRAST && !isDevanagari) {
                                Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                            } else resolvedTypeface
                            wordFill.color = when (activeStyle) {
                                ActiveWordStyle.COLOR_POP,
                                ActiveWordStyle.SCALE_POP,
                                ActiveWordStyle.SCRIPT_CONTRAST,
                                ActiveWordStyle.STICKER_STACK -> accentColor
                                ActiveWordStyle.NEON_GLOW -> Color.WHITE
                                else -> config.karaokeTextArgb.toInt()
                            }
                        } else {
                            wordFill.typeface = resolvedTypeface
                            applyTextTextureShader(
                                wordFill, config.textureStyle, config.textColorArgb.toInt(),
                                textBounds.left, textBounds.top, textBounds.right, textBounds.bottom, rawSec
                            )
                        }
                        canvas.drawText(word, x, y, wordFill)
                        canvas.restore()

                        x += wWidth + spaceW
                        wordCursor++
                    }
                }
            }

            animStyle == TextAnimationStyle.WAVE_RIPPLE -> {
                val charFill = Paint(fillPaint).apply { textAlign = Paint.Align.LEFT }
                val charStroke = Paint(strokePaint).apply { textAlign = Paint.Align.LEFT }
                val charGlow = glowPaint?.let { Paint(it).apply { textAlign = Paint.Align.LEFT } }
                val charExtrude = extrudePaint?.let { Paint(it).apply { textAlign = Paint.Align.LEFT } }

                lines.forEachIndexed { lineIdx, line ->
                    val baseY = startY + lineIdx * lineHeight
                    val totalW = charFill.measureText(line)
                    var x = (width - totalW) * 0.5f
                    line.forEachIndexed { cIdx, ch ->
                        val s = ch.toString()
                        val cw = charFill.measureText(s)
                        val waveY = sin(rawSec * 5.8f + cIdx * 0.65f + lineIdx) * (7.5f * scaleFactor)
                        val y = baseY + waveY
                        charGlow?.let { canvas.drawText(s, x, y, it) }
                        if (charExtrude != null) {
                            val steps = (effectiveExtrudeDepth * scaleFactor).roundToInt().coerceIn(1, 14)
                            for (step in steps downTo 1) {
                                canvas.drawText(s, x + step * 0.65f, y + step * 0.8f, charExtrude)
                            }
                        }
                        if (effectiveStrokeWidth > 0.5f && Color.alpha(effectiveStrokeColor) > 0) {
                            canvas.drawText(s, x, y, charStroke)
                        }
                        canvas.drawText(s, x, y, charFill)
                        x += cw
                    }
                }
            }

            animStyle == TextAnimationStyle.TYPEWRITER_CURSOR -> {
                val joined = lines.joinToString("\n")
                val totalChars = joined.length.coerceAtLeast(1)
                val progress = if (isLoopingPreview) {
                    ((rawSec * 0.55f) % 1.25f).coerceIn(0f, 1f)
                } else {
                    ((clipElapsedMs.toFloat() * speed) / (clipDurationMs.coerceAtMost(2400L).toFloat())).coerceIn(0f, 1f)
                }
                val visibleCount = max(1, (totalChars * progress).roundToInt().coerceAtMost(totalChars))
                val showCursor = ((rawSec * 3.2f).toInt() % 2 == 0)
                val visibleText = joined.take(visibleCount) + if (showCursor) "|" else ""
                val visLines = visibleText.split("\n")

                visLines.forEachIndexed { idx, line ->
                    val y = startY + idx * lineHeight
                    val cx = width * 0.5f
                    glowPaint?.let { canvas.drawText(line, cx, y, it) }
                    if (effectiveStrokeWidth > 0.5f && Color.alpha(effectiveStrokeColor) > 0) {
                        canvas.drawText(line, cx, y, strokePaint)
                    }
                    canvas.drawText(line, cx, y, fillPaint)
                }
            }

            else -> {
                val anchorX = when (paintAlign) {
                    Paint.Align.LEFT -> textBounds.left
                    Paint.Align.RIGHT -> textBounds.right
                    else -> width * 0.5f
                }
                val isCurved = abs(config.curveAmount) >= 2f
                lines.forEachIndexed { idx, line ->
                    val y = startY + idx * lineHeight
                    val cx = anchorX

                    if (isCurved) {
                        val lineW = max(fillPaint.measureText(line) * 1.15f, width * 0.35f)
                        val archHeight = (config.curveAmount / 100f) * min(width, height) * 0.28f
                        val curvePath = Path().apply {
                            moveTo(cx - lineW * 0.5f, y)
                            quadTo(cx, y - archHeight, cx + lineW * 0.5f, y)
                        }
                        glowPaint?.let {
                            val p = Paint(it).apply { textAlign = Paint.Align.CENTER }
                            canvas.drawTextOnPath(line, curvePath, 0f, 0f, p)
                        }
                        if (extrudePaint != null) {
                            val p = Paint(extrudePaint).apply { textAlign = Paint.Align.CENTER }
                            val steps = (effectiveExtrudeDepth * scaleFactor).roundToInt().coerceIn(1, 18)
                            for (step in steps downTo 1) {
                                canvas.drawTextOnPath(line, curvePath, step * 0.7f, step * 0.85f, p)
                            }
                        }
                        if (effectiveStrokeWidth > 0.5f && Color.alpha(effectiveStrokeColor) > 0) {
                            val p = Paint(strokePaint).apply { textAlign = Paint.Align.CENTER }
                            canvas.drawTextOnPath(line, curvePath, 0f, 0f, p)
                        }
                        val fp = Paint(fillPaint).apply { textAlign = Paint.Align.CENTER }
                        canvas.drawTextOnPath(line, curvePath, 0f, 0f, fp)
                    } else {
                        // Chromatic RGB glitch offset for GLITCH_FLICKER
                        if (animStyle == TextAnimationStyle.GLITCH_FLICKER && abs(glitchOffset) > 0.4f) {
                            val cyanPaint = Paint(fillPaint).apply {
                                shader = null
                                color = Color.argb(190, 34, 211, 238)
                            }
                            val magPaint = Paint(fillPaint).apply {
                                shader = null
                                color = Color.argb(190, 236, 72, 153)
                            }
                            canvas.drawText(line, cx - glitchOffset, y, cyanPaint)
                            canvas.drawText(line, cx + glitchOffset, y + glitchOffset * 0.25f, magPaint)
                        }

                        // 1. Outer Glow
                        glowPaint?.let { canvas.drawText(line, cx, y, it) }
                        // 2. 3D Extrude layered shadow depth
                        if (extrudePaint != null) {
                            val steps = (effectiveExtrudeDepth * scaleFactor).roundToInt().coerceIn(1, 24)
                            for (step in steps downTo 1) {
                                canvas.drawText(line, cx + step * 0.7f, y + step * 0.85f, extrudePaint)
                            }
                        }
                        // 3. Stroke outline
                        if (effectiveStrokeWidth > 0.5f && Color.alpha(effectiveStrokeColor) > 0) {
                            canvas.drawText(line, cx, y, strokePaint)
                        }
                        // 4. Textured Primary Fill
                        canvas.drawText(line, cx, y, fillPaint)
                    }
                }
            }
        }

        // Surface texture micro-accents (Glitter sparkles, Grunge speckles, Retro paper fibers)
        drawTexturePostAccents(canvas, config.textureStyle, textBounds, rawSec, scaleFactor)

        canvas.restoreToCount(saveLayer)
    }
}

/**
 * Per-clip real-time "Light & Sunlight" atmospheric optics renderer using Screen / Overlay blend modes.
 * Runs identically during Live Preview and MP4 Export.
 */
object SunlightAndOpticsRenderer {

    fun drawLightEffect(
        canvas: Canvas,
        config: LightEffectConfig,
        width: Float,
        height: Float,
        timeMs: Long
    ) {
        if (config.type == LightEffectType.NONE || config.intensity <= 0.01f) return
        val intensity = config.intensity.coerceIn(0f, 1f)
        val warmth = config.warmth.coerceIn(0f, 1f)
        val tSec = timeMs / 1000f

        // Blend warm tint between golden yellow (#FFB703) and sunset amber (#FB8500)
        val warmR = 255
        val warmG = (212 - warmth * 68f).roundToInt().coerceIn(120, 235)
        val warmB = (80 - warmth * 65f).roundToInt().coerceIn(10, 110)

        val saveCount = canvas.saveLayer(
            RectF(0f, 0f, width, height),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            }
        )

        when (config.type) {
            LightEffectType.GOLDEN_SUNLIGHT_RAYS -> {
                val originX = width * (0.85f - (config.angleDeg / 140f)).coerceIn(0.05f, 0.95f)
                val originY = -height * 0.06f

                // Radiant warm sun core glow
                val coreRadius = max(width, height) * 0.72f
                val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        originX, originY, coreRadius,
                        intArrayOf(
                            Color.argb((intensity * 210f).roundToInt(), 255, 245, 210),
                            Color.argb((intensity * 135f).roundToInt(), warmR, warmG, warmB),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.36f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, corePaint)

                // Directional sunbeam shafts fanning outward at angleDeg
                val rayCount = 7
                val baseAngleRad = Math.toRadians((112.0 + config.angleDeg * 0.85))
                val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until rayCount) {
                    val spread = ((i - rayCount / 2f) / rayCount) * 0.95f
                    val sway = sin(tSec * 0.65f + i * 1.1f) * 0.025f
                    val angle = baseAngleRad + spread + sway
                    val halfWidthRad = 0.042f + (i % 3) * 0.018f
                    val rayLen = max(width, height) * 1.45f

                    val p1x = originX + (cos(angle - halfWidthRad) * rayLen).toFloat()
                    val p1y = originY + (sin(angle - halfWidthRad) * rayLen).toFloat()
                    val p2x = originX + (cos(angle + halfWidthRad) * rayLen).toFloat()
                    val p2y = originY + (sin(angle + halfWidthRad) * rayLen).toFloat()
                    val endX = originX + (cos(angle) * rayLen * 0.85f).toFloat()
                    val endY = originY + (sin(angle) * rayLen * 0.85f).toFloat()

                    val beamAlpha = (intensity * (85f + (i % 2) * 35f)).roundToInt().coerceIn(0, 220)
                    rayPaint.shader = LinearGradient(
                        originX, originY, endX, endY,
                        intArrayOf(
                            Color.argb(beamAlpha, 255, 238, 175),
                            Color.argb((beamAlpha * 0.55f).roundToInt(), warmR, warmG, warmB),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    val path = Path().apply {
                        moveTo(originX, originY)
                        lineTo(p1x, p1y)
                        lineTo(p2x, p2y)
                        close()
                    }
                    canvas.drawPath(path, rayPaint)
                }
            }

            LightEffectType.SUNSET_LENS_FLARE -> {
                val angleNorm = (config.angleDeg / 60f).coerceIn(-1f, 1f)
                val sunX = width * (0.22f + (angleNorm + 1f) * 0.28f)
                val sunY = height * (0.20f + sin(tSec * 0.6f) * 0.03f)
                val oppX = width - sunX
                val oppY = height - sunY

                // Primary sunset solar flare orb
                val orbR = min(width, height) * 0.48f
                val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        sunX, sunY, orbR,
                        intArrayOf(
                            Color.argb((intensity * 235f).roundToInt(), 255, 250, 230),
                            Color.argb((intensity * 150f).roundToInt(), warmR, warmG, warmB),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.35f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(sunX, sunY, orbR, orbPaint)

                // Diagonal anamorphic flare streak
                canvas.save()
                canvas.translate(sunX, sunY)
                canvas.rotate(config.angleDeg * 0.5f - 18f)
                val streakW = max(width, height) * 0.95f
                val streakH = min(width, height) * 0.045f
                val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        -streakW * 0.5f, 0f, streakW * 0.5f, 0f,
                        intArrayOf(
                            Color.TRANSPARENT,
                            Color.argb((intensity * 160f).roundToInt(), 255, 224, 150),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawOval(RectF(-streakW * 0.5f, -streakH, streakW * 0.5f, streakH), streakPaint)
                canvas.restore()

                // 6 Soft floating bokeh lens ghosts along the flare axis
                val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val steps = floatArrayOf(0.24f, 0.42f, 0.58f, 0.72f, 0.86f, 1.02f)
                steps.forEachIndexed { idx, f ->
                    val drift = sin(tSec * 1.1f + idx * 1.4f) * 0.025f
                    val gx = sunX + (oppX - sunX) * (f + drift)
                    val gy = sunY + (oppY - sunY) * (f + drift)
                    val gr = min(width, height) * (0.045f + (idx % 3) * 0.032f)
                    val col = when (idx % 3) {
                        0 -> Color.argb((intensity * 115f).roundToInt(), 255, 198, 92)
                        1 -> Color.argb((intensity * 95f).roundToInt(), 255, 132, 168)
                        else -> Color.argb((intensity * 85f).roundToInt(), 165, 225, 255)
                    }
                    ghostPaint.shader = RadialGradient(
                        gx, gy, gr,
                        intArrayOf(col, Color.argb((Color.alpha(col) * 0.35f).roundToInt(), Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(gx, gy, gr, ghostPaint)
                }
            }

            LightEffectType.DREAMY_HALATION -> {
                // Soft warm highlight bloom halos radiating across upper-center highlights
                val haloR = max(width, height) * 0.68f
                val pulse = 1f + 0.04f * sin(tSec * 1.5f)
                val cx = width * (0.5f + (config.angleDeg / 180f))
                val cy = height * 0.36f
                val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, haloR * pulse,
                        intArrayOf(
                            Color.argb((intensity * 145f).roundToInt(), 255, 236, 198),
                            Color.argb((intensity * 110f).roundToInt(), 255, (145 - warmth * 40f).roundToInt(), (75 - warmth * 30f).roundToInt()),
                            Color.argb((intensity * 45f).roundToInt(), 239, 68, 68),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.35f, 0.70f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, haloPaint)

                // Secondary subtle warm soft-focus wash using OVERLAY-style fill
                val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((intensity * 42f).roundToInt(), warmR, warmG, warmB)
                }
                canvas.drawRect(0f, 0f, width, height, washPaint)
            }

            LightEffectType.FILM_LIGHT_LEAK_1 -> {
                val sweep = (sin(tSec * 1.35f) * 0.5f + 0.5f)
                val leakX = width * (-0.08f + sweep * 0.34f)
                val leakY = height * (0.28f + cos(tSec * 0.8f) * 0.16f)
                val leakR = max(width, height) * (0.62f + sweep * 0.18f)
                val leakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        leakX, leakY, leakR,
                        intArrayOf(
                            Color.argb((intensity * 225f).roundToInt(), 255, 224, 150),
                            Color.argb((intensity * 175f).roundToInt(), 255, 118, 36),
                            Color.argb((intensity * 90f).roundToInt(), 220, 38, 38),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.34f, 0.68f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, leakPaint)
            }

            LightEffectType.FILM_LIGHT_LEAK_2 -> {
                val sweep = (cos(tSec * 1.15f) * 0.5f + 0.5f)
                val lx = width * (1.06f - sweep * 0.36f)
                val ly = height * (0.72f - sin(tSec * 0.9f) * 0.22f)
                val lr = max(width, height) * (0.66f + sweep * 0.16f)
                val leakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        lx, ly, lr,
                        intArrayOf(
                            Color.argb((intensity * 215f).roundToInt(), 255, 226, 200),
                            Color.argb((intensity * 165f).roundToInt(), 244, 114, 182),
                            Color.argb((intensity * 105f).roundToInt(), 251, 133, 0),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.36f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, leakPaint)
            }

            LightEffectType.NONE -> Unit
        }

        canvas.restoreToCount(saveCount)
    }
}
