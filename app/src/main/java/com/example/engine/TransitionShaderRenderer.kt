package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.ClipTransitionConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Native Android Canvas + pixel-buffer renderer implementing all converted WGSL transition
 * shaders (`all_transitions.txt`) and standard `xfade` CPU fallback shapes (`transitions.rs`).
 *
 * Designed for deterministic, frame-exact parity between 60fps editor preview and MP4 export.
 */
object TransitionShaderRenderer {

    private val srcPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val nativeDstPool = ThreadLocal<Bitmap?>()

    /**
     * Renders [outBmp] -> [inBmp] according to [config] at normalized progress [rawT] in [0f..1f].
     * Returns true if handled; false if caller should fall back to standard transition compositing.
     */
    fun render(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        config: ClipTransitionConfig,
        rawT: Float
    ): Boolean {
        val linearP = rawT.coerceIn(0f, 1f)
        val progress = when (config.animateMode) {
            com.example.model.AnimatePlacementMode.ON_ENTER -> 1f - (1f - linearP) * (1f - linearP)
            com.example.model.AnimatePlacementMode.ON_EXIT -> linearP * linearP
            com.example.model.AnimatePlacementMode.BOTH,
            com.example.model.AnimatePlacementMode.WHOLE_CLIP -> linearP
        }.let { p ->
            if (config.direction == com.example.model.MotionDirection.DOWN) {
                (p * p * (3f - 2f * p)).coerceIn(0f, 1f)
            } else p
        }
        if (RustRenderBridge.isNativeAvailable && outBmp.width > 0 && outBmp.height > 0) {
            val w = outBmp.width
            val h = outBmp.height
            val existing = nativeDstPool.get()
            val dstBmp = if (existing != null && !existing.isRecycled && existing.width == w && existing.height == h && existing.isMutable) {
                existing
            } else {
                existing?.recycle()
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { nativeDstPool.set(it) }
            }
            if (RustRenderBridge.combineTransition(outBmp, inBmp, dstBmp, config, progress)) {
                canvas.drawBitmap(
                    dstBmp,
                    Rect(0, 0, w, h),
                    RectF(0f, 0f, width, height),
                    srcPaint
                )
                return true
            }
        }
        val shaderId = config.shaderEffectId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (shaderId != null) {
            return renderShaderEffect(
                canvas = canvas,
                outBmp = outBmp,
                inBmp = inBmp,
                width = width,
                height = height,
                shaderId = shaderId,
                progress = progress,
                intensity = config.intensity.coerceIn(0f, 1f),
                variantIndex = config.variantIndex
            )
        }
        val xfade = config.xfadeShape?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (xfade != null) {
            return renderXfadeShape(
                canvas = canvas,
                outBmp = outBmp,
                inBmp = inBmp,
                width = width,
                height = height,
                xfade = xfade,
                progress = progress,
                intensity = config.intensity.coerceIn(0f, 1f)
            )
        }
        return false
    }

    private fun renderShaderEffect(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        shaderId: String,
        progress: Float,
        intensity: Float,
        variantIndex: Int
    ): Boolean {
        val dst = RectF(0f, 0f, width, height)
        val smoothP = smoothstep(0f, 1f, progress)

        when (shaderId) {
            "dissolve" -> {
                drawCrossDissolve(canvas, outBmp, inBmp, dst, progress)
            }

            "fade_black" -> {
                // capcraft.fade-black: hold 0..100% -> h = hold * 0.5
                val hold = intensity * 0.5f
                canvas.drawColor(Color.BLACK)
                if (progress < 0.5f) {
                    val alpha = 1f - smoothstep(0f, (0.5f - hold * 0.5f).coerceAtLeast(0.01f), progress)
                    drawBitmapAlpha(canvas, outBmp, dst, alpha)
                } else {
                    val alpha = smoothstep((0.5f + hold * 0.5f).coerceAtMost(0.99f), 1f, progress)
                    drawBitmapAlpha(canvas, inBmp, dst, alpha)
                }
            }

            "fade_white" -> {
                val hold = intensity * 0.5f
                canvas.drawColor(Color.WHITE)
                if (progress < 0.5f) {
                    val alpha = 1f - smoothstep(0f, (0.5f - hold * 0.5f).coerceAtLeast(0.01f), progress)
                    drawBitmapAlpha(canvas, outBmp, dst, alpha)
                } else {
                    val alpha = smoothstep((0.5f + hold * 0.5f).coerceAtMost(0.99f), 1f, progress)
                    drawBitmapAlpha(canvas, inBmp, dst, alpha)
                }
            }

            "blur_dissolve" -> {
                val k = 1f - abs(progress * 2f - 1f)
                val blurStrength = (k * (0.12f + intensity * 0.88f)).coerceIn(0f, 1f)
                val blurredOut = if (blurStrength > 0.08f) VisualEffectsEngine.blurBitmapFast(outBmp, blurStrength) else outBmp
                val blurredIn = if (blurStrength > 0.08f) VisualEffectsEngine.blurBitmapFast(inBmp, blurStrength) else inBmp
                drawCrossDissolve(canvas, blurredOut, blurredIn, dst, progress)
                if (blurredOut !== outBmp && !blurredOut.isRecycled) blurredOut.recycle()
                if (blurredIn !== inBmp && !blurredIn.isRecycled) blurredIn.recycle()
            }

            "soft_mix" -> {
                renderSoftMix(canvas, outBmp, inBmp, dst, progress, spreadNorm = intensity)
            }

            "zoom" -> {
                // concat.zoom-transition: direction 0 = In, 1 = Out
                val zoomIn = variantIndex == 0
                val outScale = if (zoomIn) 1f + smoothP * 1.6f else (1f - smoothP * 0.6f).coerceAtLeast(0.15f)
                val inScale = if (zoomIn) (1.6f - smoothP * 0.6f) else (0.4f + smoothP * 0.6f)
                val cx = width * 0.5f
                val cy = height * 0.5f
                drawBitmapScaled(canvas, outBmp, dst, outScale, cx, cy, 1f - smoothP)
                drawBitmapScaled(canvas, inBmp, dst, inScale, cx, cy, smoothP)
            }

            "flash_zoom" -> {
                // capcraft.flash-zoom: zoom into outgoing, white flash at 0.5, settle back on incoming
                val late = progress >= 0.5f
                val zoomAmt = 0.5f + intensity * 0.9f
                val z = if (!late) 1f + progress * zoomAmt else 1f + (1f - progress) * zoomAmt
                val cx = width * 0.5f
                val cy = height * 0.5f
                drawBitmapScaled(canvas, if (late) inBmp else outBmp, dst, z, cx, cy, 1f)
                val flash = (1f - abs(progress - 0.5f) * 2f).coerceAtLeast(0f).pow(3f) * intensity
                if (flash > 0.01f) {
                    canvas.drawColor(Color.argb((flash * 255f).roundToInt().coerceIn(0, 255), 255, 255, 255))
                }
            }

            "pull_in" -> {
                // capcraft.pull-in: incoming grows 0.15..1.0 in center while outgoing dims behind it
                val dimStrength = intensity * 0.7f * smoothP
                drawBitmapDarkened(canvas, outBmp, dst, brightness = (1f - dimStrength).coerceIn(0.15f, 1f))
                val s = 0.15f + 0.85f * smoothP
                drawBitmapScaled(canvas, inBmp, dst, s, width * 0.5f, height * 0.5f, 1f)
            }

            "zoom_blur" -> {
                // concat.zoom-blur-transition: radial 5-tap zoom smear
                val k = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
                val baseZoom = 1f + k * (0.2f + intensity * 0.45f)
                val blurStep = k * (0.015f + intensity * 0.055f)
                val cx = width * 0.5f
                val cy = height * 0.5f
                canvas.drawColor(Color.BLACK)
                val taps = 5
                for (i in 0 until taps) {
                    val tapScale = baseZoom / (1f + i * blurStep)
                    val tapWeight = 1f / (taps - i).coerceAtLeast(1)
                    drawBitmapScaled(canvas, outBmp, dst, tapScale, cx, cy, (1f - progress) * tapWeight.coerceIn(0.18f, 1f))
                    drawBitmapScaled(canvas, inBmp, dst, tapScale, cx, cy, progress * tapWeight.coerceIn(0.18f, 1f))
                }
            }

            "push" -> {
                // Both frames translate together; 0=Left, 1=Right, 2=Up, 3=Down
                val (dx, dy) = directionVector(variantIndex)
                canvas.save()
                canvas.translate(dx * smoothP * width, dy * smoothP * height)
                canvas.drawBitmap(outBmp, null, dst, srcPaint.apply { alpha = 255 })
                canvas.restore()

                canvas.save()
                canvas.translate(-dx * (1f - smoothP) * width, -dy * (1f - smoothP) * height)
                canvas.drawBitmap(inBmp, null, dst, srcPaint.apply { alpha = 255 })
                canvas.restore()
            }

            "slide" -> {
                // Incoming slides in over stationary outgoing
                val (dx, dy) = directionVector(variantIndex)
                srcPaint.alpha = 255
                canvas.drawBitmap(outBmp, null, dst, srcPaint)
                canvas.save()
                canvas.translate(-dx * (1f - smoothP) * width, -dy * (1f - smoothP) * height)
                canvas.drawBitmap(inBmp, null, dst, srcPaint)
                canvas.restore()
            }

            "whip_pan" -> {
                // Directional multi-tap smear pan (0=Left, 1=Right)
                val dirSign = if (variantIndex == 1) 1f else -1f
                val blurAmt = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * (0.02f + intensity * 0.095f)
                val shift = smoothP * width * dirSign
                val taps = 5
                val tapAlphas = floatArrayOf(0.18f, 0.28f, 0.44f, 0.65f, 1.0f)
                for (i in 0 until taps) {
                    val norm = (i - 2) / 2f
                    val smear = norm * blurAmt * width
                    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = (tapAlphas[i] * 255f).roundToInt().coerceIn(0, 255)
                    }
                    canvas.save()
                    canvas.translate(shift + smear, 0f)
                    canvas.drawBitmap(outBmp, null, dst, p)
                    canvas.restore()

                    canvas.save()
                    canvas.translate(shift - dirSign * width + smear, 0f)
                    canvas.drawBitmap(inBmp, null, dst, p)
                    canvas.restore()
                }
            }

            "split" -> {
                // capcraft.split: outgoing splits vertically up/down revealing shaded incoming
                val shadeAmount = intensity * 0.7f * (1f - smoothP)
                drawBitmapDarkened(canvas, inBmp, dst, brightness = (1f - shadeAmount).coerceIn(0.2f, 1f))
                val halfH = height * 0.5f
                val outHalfH = outBmp.height * 0.5f
                val shiftPx = smoothP * halfH
                srcPaint.alpha = 255
                // Top half moving up
                canvas.drawBitmap(
                    outBmp,
                    Rect(0, 0, outBmp.width, outHalfH.roundToInt().coerceAtLeast(1)),
                    RectF(0f, -shiftPx, width, halfH - shiftPx),
                    srcPaint
                )
                // Bottom half moving down
                canvas.drawBitmap(
                    outBmp,
                    Rect(0, outHalfH.roundToInt(), outBmp.width, outBmp.height),
                    RectF(0f, halfH + shiftPx, width, height + shiftPx),
                    srcPaint
                )
            }

            "squeeze" -> {
                // capcraft.squeeze: outgoing pinches horizontally toward vertical center line
                val wFrac = (1f - smoothP).coerceAtLeast(0f)
                val shade = (1f - intensity * 0.6f * wFrac).coerceIn(0.25f, 1f)
                drawBitmapDarkened(canvas, inBmp, dst, brightness = shade)
                if (wFrac > 0.005f) {
                    val halfW = width * 0.5f * wFrac
                    val cx = width * 0.5f
                    srcPaint.alpha = 255
                    canvas.drawBitmap(outBmp, null, RectF(cx - halfW, 0f, cx + halfW, height), srcPaint)
                }
            }

            "rgb_split" -> {
                // concat.rgb-split-wipe: red & blue split horizontally from green, peaking mid-cut
                val k = (1f - abs(progress * 2f - 1f)) * (0.006f + intensity * 0.042f) * width
                renderRgbSplit(canvas, outBmp, inBmp, dst, smoothP, offsetPx = k)
            }

            "glitch" -> {
                // concat.glitch-transition: horizontal slice tear + RGB split peaking mid-cut
                val k = (1f - abs(progress * 2f - 1f)) * intensity
                renderSliceGlitch(canvas, outBmp, inBmp, width, height, progress, smoothP, amount = k, warpMode = false)
            }

            "glitch_warp" -> {
                // concat.glitch-warp: sine-modulated horizontal slice RGB warp
                val k = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * intensity
                renderSliceGlitch(canvas, outBmp, inBmp, width, height, progress, smoothP, amount = k, warpMode = true)
            }

            "linear_wipe" -> {
                // 0=Left->Right, 1=Right->Left, 2=Top->Bottom, 3=Bottom->Top
                val softPx = max(intensity * 0.30f * min(width, height), 2f)
                drawLinearWipe(canvas, outBmp, inBmp, width, height, smoothP, directionIndex = variantIndex, softPx = softPx)
            }

            "clock_wipe" -> {
                drawClockWipe(canvas, outBmp, inBmp, width, height, smoothP)
            }

            "blinds" -> {
                // Slats 4..20 mapped from normalized intensity 0..1
                val slatCount = (4 + (intensity * 16f).roundToInt()).coerceIn(4, 20)
                drawBlinds(canvas, outBmp, inBmp, width, height, smoothP, slatCount = slatCount)
            }

            "doors" -> {
                // Outgoing splits vertically left/right over incoming with seam shadow
                val shadowAmt = intensity * 0.6f * (1f - smoothP)
                drawBitmapDarkened(canvas, inBmp, dst, brightness = (1f - shadowAmt * 0.55f).coerceIn(0.35f, 1f))
                val openPx = smoothP * width * 0.5f
                val halfW = width * 0.5f
                val srcHalfW = (outBmp.width * 0.5f).roundToInt().coerceAtLeast(1)
                srcPaint.alpha = 255
                // Left door
                canvas.drawBitmap(
                    outBmp,
                    Rect(0, 0, srcHalfW, outBmp.height),
                    RectF(-openPx, 0f, halfW - openPx, height),
                    srcPaint
                )
                // Right door
                canvas.drawBitmap(
                    outBmp,
                    Rect(srcHalfW, 0, outBmp.width, outBmp.height),
                    RectF(halfW + openPx, 0f, width + openPx, height),
                    srcPaint
                )
                if (shadowAmt > 0.02f && smoothP in 0.02f..0.96f) {
                    val edgeShade = Paint().apply {
                        shader = LinearGradient(
                            halfW - openPx, 0f, halfW + openPx, 0f,
                            intArrayOf(
                                Color.argb((shadowAmt * 170f).roundToInt(), 0, 0, 0),
                                Color.TRANSPARENT,
                                Color.argb((shadowAmt * 170f).roundToInt(), 0, 0, 0)
                            ),
                            floatArrayOf(0f, 0.5f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(halfW - openPx, 0f, halfW + openPx, height, edgeShade)
                }
            }

            "shape_wipe" -> {
                // 0=Circle, 1=Heart, 2=Star, 3=Diamond
                val shapeName = when (variantIndex) {
                    1 -> "heart"
                    2 -> "star"
                    3 -> "diamond"
                    else -> "circle"
                }
                drawShapeWipe(canvas, outBmp, inBmp, width, height, smoothP, shape = shapeName, softness = intensity)
            }

            "diamond" -> {
                drawShapeWipe(canvas, outBmp, inBmp, width, height, smoothP, shape = "diamond", softness = intensity)
            }

            "box_wipe" -> {
                drawShapeWipe(canvas, outBmp, inBmp, width, height, smoothP, shape = "box", softness = intensity)
            }

            "cube" -> {
                // concat.cube: horizontal squeeze + pow(shade, 2.4) face darkening over #080808 gap
                canvas.drawColor(Color.rgb(8, 8, 8))
                val cx = width * 0.5f
                if (smoothP < 0.5f) {
                    val t = smoothP * 2f
                    val squeeze = cos(t * PI.toFloat() * 0.5f).coerceAtLeast(0.001f)
                    val shade = (1f - 0.65f * t).coerceIn(0.05f, 1f).pow(2.4f)
                    val halfW = cx * squeeze
                    drawBitmapDarkened(canvas, outBmp, RectF(cx - halfW, 0f, cx + halfW, height), brightness = shade)
                } else {
                    val t = (smoothP - 0.5f) * 2f
                    val squeeze = sin(t * PI.toFloat() * 0.5f).coerceAtLeast(0.001f)
                    val shade = (0.35f + 0.65f * t).coerceIn(0.05f, 1f).pow(2.4f)
                    val halfW = cx * squeeze
                    drawBitmapDarkened(canvas, inBmp, RectF(cx - halfW, 0f, cx + halfW, height), brightness = shade)
                }
            }

            "spin" -> {
                // concat.spin: turns 0.5..2.0 mapped from intensity 0..1
                val turns = 0.5f + intensity * 1.5f
                val fullDeg = turns * 360f
                val ang = smoothP * fullDeg
                val cx = width * 0.5f
                val cy = height * 0.5f
                canvas.drawColor(Color.BLACK)
                drawBitmapRotatedScaled(canvas, outBmp, dst, ang, (1f - smoothP * 0.9f).coerceAtLeast(0.05f), cx, cy, 1f - smoothP)
                drawBitmapRotatedScaled(canvas, inBmp, dst, ang - fullDeg, (0.1f + smoothP * 0.9f).coerceAtLeast(0.05f), cx, cy, smoothP)
            }

            "roll" -> {
                // capcraft.roll: rolls round center while zooming in so no corner gap shows
                val late = smoothP >= 0.5f
                val angleFactor = 0.5f + intensity
                val angleDeg = (if (late) smoothP - 1f else smoothP) * 180f * angleFactor
                val zoom = 1f + 0.8f * sin(PI.toFloat() * smoothP)
                drawBitmapRotatedScaled(
                    canvas = canvas,
                    bmp = if (late) inBmp else outBmp,
                    dst = dst,
                    degrees = angleDeg,
                    scale = zoom,
                    cx = width * 0.5f,
                    cy = height * 0.5f,
                    alpha = 1f
                )
            }

            "swirl" -> {
                val twistAmt = sin(smoothP * PI.toFloat()).coerceIn(0f, 1f) * (0.4f + intensity * 3.8f)
                renderSwirlMesh(canvas, outBmp, inBmp, width, height, smoothP, twistAmt)
            }

            "ripple" -> {
                val swell = 4f * progress * (1f - progress)
                val amp = intensity * 0.032f * swell
                renderRippleMesh(canvas, outBmp, inBmp, width, height, progress, amp)
            }

            "wave" -> {
                val bump = sin(PI.toFloat() * progress)
                val amp = intensity * 0.06f * bump
                renderWaveMesh(canvas, outBmp, inBmp, width, height, progress, amp)
            }

            "pixelize" -> {
                renderPixelize(canvas, outBmp, inBmp, width, height, progress, intensity)
            }

            "camera_shake" -> {
                // capcraft.camera-shake: high-freq jolt + 5-tap motion smear peaking mid-cut
                val swell = 4f * progress * (1f - progress)
                val joltScale = (0.01f + intensity * 0.045f) * swell
                val jx = sin(progress * 41f) * width * joltScale
                val jy = cos(progress * 33f) * height * joltScale
                val mixT = smoothstep(0.35f, 0.65f, progress)
                canvas.drawColor(Color.BLACK)
                val overscan = 1f + joltScale * 2.2f
                val cx = width * 0.5f
                val cy = height * 0.5f
                for (i in 0 until 5) {
                    val tapF = i / 4f - 0.5f
                    val ox = jx * tapF
                    val oy = jy * tapF
                    val wAlpha = 0.28f
                    drawBitmapTransformed(canvas, outBmp, dst, ox, oy, overscan, cx, cy, (1f - mixT) * wAlpha + if (i == 2) (1f - mixT) * 0.45f else 0f)
                    drawBitmapTransformed(canvas, inBmp, dst, ox, oy, overscan, cx, cy, mixT * wAlpha + if (i == 2) mixT * 0.45f else 0f)
                }
            }

            "light_leak" -> {
                // concat.light-leak-transition: narrow hot core + wider warm halo sweeping diagonally
                drawCrossDissolve(canvas, outBmp, inBmp, dst, smoothP)
                val centerFrac = smoothP * 2.2f - 0.6f
                drawDiagonalLightLeak(canvas, width, height, centerFrac, warmth = intensity, withCore = true)
            }

            "light_leak_flash" -> {
                // concat.light-leak-flash: sweeping leak + flash curve
                drawCrossDissolve(canvas, outBmp, inBmp, dst, progress)
                val flashCurve = (1f - abs(progress * 2f - 1f)).coerceIn(0f, 1f)
                val baseAlpha = (flashCurve * 0.8f * intensity).coerceIn(0f, 1f)
                if (baseAlpha > 0.01f) {
                    val p = Paint().apply {
                        color = Color.argb((baseAlpha * 235f).roundToInt().coerceIn(0, 255), 255, 224, 165)
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                    }
                    canvas.drawRect(dst, p)
                }
                drawDiagonalLightLeak(canvas, width, height, centerFrac = progress * 1.15f, warmth = intensity * 0.85f, withCore = false)
            }

            "film_burn" -> {
                // concat.film-burn: warm orange-white burn flash triangular in time
                drawCrossDissolve(canvas, outBmp, inBmp, dst, progress)
                val burn = smoothstep(0f, 0.5f, progress) * (1f - smoothstep(0.5f, 1f, progress)) * 4f
                val heat = (burn * intensity).coerceIn(0f, 1.3f)
                if (heat > 0.01f) {
                    val p = Paint().apply {
                        color = Color.argb(
                            (heat.coerceAtMost(1f) * 245f).roundToInt().coerceIn(0, 255),
                            255,
                            (218 * heat.coerceAtMost(1f)).roundToInt().coerceIn(140, 255),
                            (155 * heat.coerceAtMost(1f)).roundToInt().coerceIn(70, 240)
                        )
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                    }
                    canvas.drawRect(dst, p)
                }
            }

            else -> return false
        }
        return true
    }

    /**
     * Evaluates every standard `xfade` shape defined in `transitions.rs`.
     */
    private fun renderXfadeShape(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        xfade: String,
        progress: Float,
        intensity: Float
    ): Boolean {
        val dst = RectF(0f, 0f, width, height)
        val s = smoothstep(0f, 1f, progress)
        when (xfade) {
            "fade", "dissolve", "fadegrays", "fadefast", "fadeslow", "distance", "hblur" -> {
                drawCrossDissolve(canvas, outBmp, inBmp, dst, progress)
            }
            "fadeblack" -> {
                canvas.drawColor(Color.BLACK)
                if (progress < 0.5f) {
                    drawBitmapAlpha(canvas, outBmp, dst, 1f - 2f * progress)
                } else {
                    drawBitmapAlpha(canvas, inBmp, dst, 2f * progress - 1f)
                }
            }
            "fadewhite" -> {
                drawCrossDissolve(canvas, outBmp, inBmp, dst, progress)
                val flash = (1f - abs(2f * progress - 1f)).coerceIn(0f, 1f) * 0.6f
                if (flash > 0.01f) {
                    val p = Paint().apply {
                        color = Color.argb((flash * 255f).roundToInt(), 255, 217, 153)
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                    }
                    canvas.drawRect(dst, p)
                }
            }
            "radial" -> drawClockWipe(canvas, outBmp, inBmp, width, height, s)
            "circleopen" -> drawShapeWipe(canvas, outBmp, inBmp, width, height, s, shape = "circle", softness = 0.08f)
            "circleclose", "circlecrop" -> drawShapeWipe(canvas, outBmp, inBmp, width, height, 1f - s, shape = "circle", softness = 0.08f, invert = true)
            "rectcrop" -> drawShapeWipe(canvas, outBmp, inBmp, width, height, 1f - s, shape = "box", softness = 0.05f, invert = true)
            "wipeleft" -> drawLinearWipe(canvas, outBmp, inBmp, width, height, s, directionIndex = 1, softPx = 4f)
            "wiperight" -> drawLinearWipe(canvas, outBmp, inBmp, width, height, s, directionIndex = 0, softPx = 4f)
            "wipeup" -> drawLinearWipe(canvas, outBmp, inBmp, width, height, s, directionIndex = 3, softPx = 4f)
            "wipedown" -> drawLinearWipe(canvas, outBmp, inBmp, width, height, s, directionIndex = 2, softPx = 4f)
            "smoothleft" -> drawLinearWipe(canvas, outBmp, inBmp, width, height, s, directionIndex = 1, softPx = min(width, height) * 0.15f)
            "smoothright" -> drawLinearWipe(canvas, outBmp, inBmp, width, height, s, directionIndex = 0, softPx = min(width, height) * 0.15f)
            "smoothup" -> drawLinearWipe(canvas, outBmp, inBmp, width, height, s, directionIndex = 3, softPx = min(width, height) * 0.15f)
            "smoothdown" -> drawLinearWipe(canvas, outBmp, inBmp, width, height, s, directionIndex = 2, softPx = min(width, height) * 0.15f)
            "wipetl", "diagtl", "wipetr", "diagtr", "wipebl", "diagbl", "wipebr", "diagbr" -> {
                drawDiagonalWipe(canvas, outBmp, inBmp, width, height, s, xfade = xfade)
            }
            "horzopen", "horzclose", "vertopen", "vertclose" -> {
                drawBarsWipe(canvas, outBmp, inBmp, width, height, s, xfade = xfade)
            }
            "slideleft", "slideright", "slideup", "slidedown",
            "coverleft", "coverright", "coverup", "coverdown",
            "revealleft", "revealright", "revealup", "revealdown" -> {
                drawXfadeSlide(canvas, outBmp, inBmp, width, height, s, xfade = xfade)
            }
            "zoomin" -> {
                val cx = width * 0.5f
                val cy = height * 0.5f
                drawBitmapScaled(canvas, outBmp, dst, 1f + s * 1.6f, cx, cy, 1f - s)
                drawBitmapScaled(canvas, inBmp, dst, 1.6f - s * 0.6f, cx, cy, s)
            }
            "pixelize" -> {
                renderPixelize(canvas, outBmp, inBmp, width, height, progress, intensity.coerceAtLeast(0.45f))
            }
            else -> return false
        }
        return true
    }

    // -------------------------------------------------------------------------
    // Geometric & Optical Canvas Helpers
    // -------------------------------------------------------------------------

    private fun drawCrossDissolve(canvas: Canvas, outBmp: Bitmap, inBmp: Bitmap, dst: RectF, t: Float) {
        srcPaint.alpha = 255
        canvas.drawBitmap(outBmp, null, dst, srcPaint)
        srcPaint.alpha = (t.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        canvas.drawBitmap(inBmp, null, dst, srcPaint)
        srcPaint.alpha = 255
    }

    private fun drawBitmapAlpha(canvas: Canvas, bmp: Bitmap, dst: RectF, alpha: Float) {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        if (a <= 1) return
        srcPaint.alpha = a
        canvas.drawBitmap(bmp, null, dst, srcPaint)
        srcPaint.alpha = 255
    }

    private fun drawBitmapDarkened(canvas: Canvas, bmp: Bitmap, dst: RectF, brightness: Float) {
        val b = brightness.coerceIn(0f, 1f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (b < 0.99f) {
            p.colorFilter = ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        b, 0f, 0f, 0f, 0f,
                        0f, b, 0f, 0f, 0f,
                        0f, 0f, b, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        canvas.drawBitmap(bmp, null, dst, p)
    }

    private fun drawBitmapScaled(
        canvas: Canvas,
        bmp: Bitmap,
        dst: RectF,
        scale: Float,
        cx: Float,
        cy: Float,
        alpha: Float
    ) {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        if (a <= 1) return
        canvas.save()
        canvas.scale(scale, scale, cx, cy)
        srcPaint.alpha = a
        canvas.drawBitmap(bmp, null, dst, srcPaint)
        srcPaint.alpha = 255
        canvas.restore()
    }

    private fun drawBitmapRotatedScaled(
        canvas: Canvas,
        bmp: Bitmap,
        dst: RectF,
        degrees: Float,
        scale: Float,
        cx: Float,
        cy: Float,
        alpha: Float
    ) {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        if (a <= 1) return
        canvas.save()
        canvas.rotate(degrees, cx, cy)
        canvas.scale(scale, scale, cx, cy)
        srcPaint.alpha = a
        canvas.drawBitmap(bmp, null, dst, srcPaint)
        srcPaint.alpha = 255
        canvas.restore()
    }

    private fun drawBitmapTransformed(
        canvas: Canvas,
        bmp: Bitmap,
        dst: RectF,
        tx: Float,
        ty: Float,
        scale: Float,
        cx: Float,
        cy: Float,
        alpha: Float
    ) {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        if (a <= 1) return
        canvas.save()
        canvas.translate(tx, ty)
        canvas.scale(scale, scale, cx, cy)
        srcPaint.alpha = a
        canvas.drawBitmap(bmp, null, dst, srcPaint)
        srcPaint.alpha = 255
        canvas.restore()
    }

    private fun directionVector(variantIndex: Int): Pair<Float, Float> = when (variantIndex) {
        0 -> -1f to 0f // Left
        1 -> 1f to 0f  // Right
        2 -> 0f to -1f // Up
        else -> 0f to 1f // Down
    }

    private fun drawLinearWipe(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        p: Float,
        directionIndex: Int,
        softPx: Float
    ) {
        val dst = RectF(0f, 0f, width, height)
        if (p <= 0.002f) {
            drawBitmapAlpha(canvas, outBmp, dst, 1f)
            return
        }
        if (p >= 0.998f) {
            drawBitmapAlpha(canvas, inBmp, dst, 1f)
            return
        }
        drawBitmapAlpha(canvas, outBmp, dst, 1f)
        val layerId = canvas.saveLayer(dst, null)
        drawBitmapAlpha(canvas, inBmp, dst, 1f)

        val span = if (directionIndex <= 1) width else height
        val edgeCenter = -softPx + p * (span + 2f * softPx)
        val grad = when (directionIndex) {
            0 -> LinearGradient(
                edgeCenter - softPx, 0f, edgeCenter + softPx, 0f,
                Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            1 -> LinearGradient(
                width - (edgeCenter - softPx), 0f, width - (edgeCenter + softPx), 0f,
                Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            2 -> LinearGradient(
                0f, edgeCenter - softPx, 0f, edgeCenter + softPx,
                Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            else -> LinearGradient(
                0f, height - (edgeCenter - softPx), 0f, height - (edgeCenter + softPx),
                Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        maskPaint.shader = grad
        canvas.drawRect(dst, maskPaint)
        maskPaint.shader = null
        canvas.restoreToCount(layerId)
    }

    private fun drawDiagonalWipe(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        p: Float,
        xfade: String
    ) {
        val dst = RectF(0f, 0f, width, height)
        drawBitmapAlpha(canvas, outBmp, dst, 1f)
        if (p <= 0.002f) return
        if (p >= 0.998f) {
            drawBitmapAlpha(canvas, inBmp, dst, 1f)
            return
        }
        val (sx, sy, ex, ey) = when (xfade) {
            "wipetl", "diagtl" -> floatArrayOf(0f, 0f, width, height)
            "wipetr", "diagtr" -> floatArrayOf(width, 0f, 0f, height)
            "wipebl", "diagbl" -> floatArrayOf(0f, height, width, 0f)
            else -> floatArrayOf(width, height, 0f, 0f)
        }
        val layerId = canvas.saveLayer(dst, null)
        drawBitmapAlpha(canvas, inBmp, dst, 1f)
        val feather = 0.015f
        val lo = (p - feather).coerceIn(0f, 1f)
        val hi = (p + feather).coerceIn(lo + 0.001f, 1.001f)
        maskPaint.shader = LinearGradient(
            sx, sy, ex, ey,
            intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT),
            floatArrayOf(0f, lo, hi.coerceAtMost(1f)),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(dst, maskPaint)
        maskPaint.shader = null
        canvas.restoreToCount(layerId)
    }

    private fun drawClockWipe(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        p: Float
    ) {
        val dst = RectF(0f, 0f, width, height)
        if (p <= 0.002f) {
            drawBitmapAlpha(canvas, outBmp, dst, 1f)
            return
        }
        if (p >= 0.998f) {
            drawBitmapAlpha(canvas, inBmp, dst, 1f)
            return
        }
        drawBitmapAlpha(canvas, outBmp, dst, 1f)
        val r = hypot(width, height)
        val cx = width * 0.5f
        val cy = height * 0.5f
        val path = Path().apply {
            moveTo(cx, cy)
            arcTo(RectF(cx - r, cy - r, cx + r, cy + r), -90f, p * 360f, false)
            close()
        }
        canvas.save()
        canvas.clipPath(path)
        drawBitmapAlpha(canvas, inBmp, dst, 1f)
        canvas.restore()
    }

    private fun drawBlinds(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        p: Float,
        slatCount: Int
    ) {
        val dst = RectF(0f, 0f, width, height)
        drawBitmapAlpha(canvas, outBmp, dst, 1f)
        val count = slatCount.coerceIn(4, 20)
        val slatH = height / count
        val openH = slatH * p
        if (openH <= 0.5f) return
        canvas.save()
        val path = Path()
        for (i in 0 until count) {
            val top = i * slatH
            path.addRect(0f, top, width, top + openH, Path.Direction.CW)
        }
        canvas.clipPath(path)
        drawBitmapAlpha(canvas, inBmp, dst, 1f)
        canvas.restore()
    }

    private fun drawBarsWipe(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        p: Float,
        xfade: String
    ) {
        val dst = RectF(0f, 0f, width, height)
        val closing = xfade.endsWith("close")
        val verticalAxis = xfade.startsWith("horz") // horzopen opens top & bottom from Y=0.5
        val baseBmp = if (closing) inBmp else outBmp
        val revealBmp = if (closing) outBmp else inBmp
        val frac = if (closing) 1f - p else p
        drawBitmapAlpha(canvas, baseBmp, dst, 1f)
        if (frac <= 0.002f) return
        val rect = if (verticalAxis) {
            val hHalf = height * 0.5f * frac
            RectF(0f, height * 0.5f - hHalf, width, height * 0.5f + hHalf)
        } else {
            val wHalf = width * 0.5f * frac
            RectF(width * 0.5f - wHalf, 0f, width * 0.5f + wHalf, height)
        }
        canvas.save()
        canvas.clipRect(rect)
        drawBitmapAlpha(canvas, revealBmp, dst, 1f)
        canvas.restore()
    }

    private fun drawShapeWipe(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        p: Float,
        shape: String,
        softness: Float,
        invert: Boolean = false
    ) {
        val dst = RectF(0f, 0f, width, height)
        val bgBmp = if (invert) inBmp else outBmp
        val fgBmp = if (invert) outBmp else inBmp

        if (p <= 0.002f) {
            drawBitmapAlpha(canvas, bgBmp, dst, 1f)
            return
        }
        if (p >= 0.998f) {
            drawBitmapAlpha(canvas, fgBmp, dst, 1f)
            return
        }

        drawBitmapAlpha(canvas, bgBmp, dst, 1f)

        val cx = width * 0.5f
        val cy = height * 0.5f
        val halfDiag = hypot(width, height) * 0.5f

        if (shape == "circle") {
            val layerId = canvas.saveLayer(dst, null)
            drawBitmapAlpha(canvas, fgBmp, dst, 1f)
            val softPx = max(softness * min(width, height) * 0.12f, 3f)
            val radius = (p * (halfDiag + softPx * 2f)).coerceAtLeast(1f)
            val innerStop = ((radius - softPx) / radius).coerceIn(0f, 0.98f)
            maskPaint.shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT),
                floatArrayOf(0f, innerStop, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius, maskPaint)
            maskPaint.shader = null
            canvas.restoreToCount(layerId)
            return
        }

        // For Heart / Star / Diamond / Box: render crisp mask on lightweight bitmap & blur for API-universal softness
        val maskSide = 160
        val aspect = width / height.coerceAtLeast(1f)
        val maskW = if (aspect >= 1f) maskSide else (maskSide * aspect).roundToInt().coerceAtLeast(32)
        val maskH = if (aspect >= 1f) (maskSide / aspect).roundToInt().coerceAtLeast(32) else maskSide
        val maskBmp = Bitmap.createBitmap(maskW, maskH, Bitmap.Config.ARGB_8888)
        val mc = Canvas(maskBmp)
        val mp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

        val mCx = maskW * 0.5f
        val mCy = maskH * 0.5f
        val mReach = hypot(maskW.toFloat(), maskH.toFloat()) * 0.5f
        val path = when (shape) {
            "diamond" -> {
                val reach = p * (maskW * 0.5f + maskH * 0.5f) * 1.08f
                Path().apply {
                    moveTo(mCx, mCy - reach)
                    lineTo(mCx + reach, mCy)
                    lineTo(mCx, mCy + reach)
                    lineTo(mCx - reach, mCy)
                    close()
                }
            }
            "box" -> {
                val hx = maskW * 0.5f * p * 1.06f
                val hy = maskH * 0.5f * p * 1.06f
                Path().apply {
                    addRect(mCx - hx, mCy - hy, mCx + hx, mCy + hy, Path.Direction.CW)
                }
            }
            "star" -> {
                val outerR = p * mReach * 2.25f
                val innerR = outerR * 0.45f
                val rotOffset = -PI.toFloat() / 2f + p * 0.6f
                Path().apply {
                    for (i in 0 until 10) {
                        val r = if (i % 2 == 0) outerR else innerR
                        val a = rotOffset + i * (PI.toFloat() / 5f)
                        val px = mCx + cos(a) * r
                        val py = mCy + sin(a) * r
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
            }
            else -> {
                // Heart curve
                val scale = p * max(maskW, maskH) * 1.55f
                buildHeartPath(mCx, mCy + scale * 0.08f, scale)
            }
        }
        mc.drawPath(path, mp)

        val finalMask = if (softness > 0.04f) {
            VisualEffectsEngine.blurBitmapFast(maskBmp, (softness * 0.42f).coerceIn(0.06f, 0.45f)).also {
                if (it !== maskBmp) maskBmp.recycle()
            }
        } else maskBmp

        val layerId = canvas.saveLayer(dst, null)
        drawBitmapAlpha(canvas, fgBmp, dst, 1f)
        canvas.drawBitmap(finalMask, null, dst, maskPaint)
        canvas.restoreToCount(layerId)
        if (!finalMask.isRecycled) finalMask.recycle()
    }

    private fun buildHeartPath(cx: Float, cy: Float, size: Float): Path {
        val path = Path()
        val half = size * 0.5f
        val steps = 64
        for (i in 0..steps) {
            val t = (i.toFloat() / steps) * 2f * PI.toFloat()
            val hx = 16f * sin(t).pow(3) / 16f
            val hy = -(13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t)) / 16f
            val px = cx + hx * half
            val py = cy + hy * half
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return path
    }

    private fun drawXfadeSlide(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        s: Float,
        xfade: String
    ) {
        val dst = RectF(0f, 0f, width, height)
        val (dx, dy) = when {
            xfade.endsWith("left") -> -1f to 0f
            xfade.endsWith("right") -> 1f to 0f
            xfade.endsWith("up") -> 0f to -1f
            else -> 0f to 1f
        }
        srcPaint.alpha = 255
        when {
            xfade.startsWith("slide") -> {
                canvas.save()
                canvas.translate(dx * s * width, dy * s * height)
                canvas.drawBitmap(outBmp, null, dst, srcPaint)
                canvas.restore()

                canvas.save()
                canvas.translate(-dx * (1f - s) * width, -dy * (1f - s) * height)
                canvas.drawBitmap(inBmp, null, dst, srcPaint)
                canvas.restore()
            }
            xfade.startsWith("cover") -> {
                canvas.drawBitmap(outBmp, null, dst, srcPaint)
                canvas.save()
                canvas.translate(-dx * (1f - s) * width, -dy * (1f - s) * height)
                canvas.drawBitmap(inBmp, null, dst, srcPaint)
                canvas.restore()
            }
            else -> {
                // reveal*
                canvas.drawBitmap(inBmp, null, dst, srcPaint)
                canvas.save()
                canvas.translate(dx * s * width, dy * s * height)
                canvas.drawBitmap(outBmp, null, dst, srcPaint)
                canvas.restore()
            }
        }
    }

    private fun drawDiagonalLightLeak(
        canvas: Canvas,
        width: Float,
        height: Float,
        centerFrac: Float,
        warmth: Float,
        withCore: Boolean
    ) {
        val k = warmth.coerceIn(0f, 1f)
        if (k <= 0.01f) return
        val centerX = centerFrac * width
        val haloW = width * 0.45f
        val haloAlpha = (k * 175f).roundToInt().coerceIn(0, 220)
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
            shader = LinearGradient(
                centerX - haloW, 0f, centerX + haloW, height * 0.3f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(haloAlpha, 255, 198, 120),
                    if (withCore) Color.argb((k * 235f).roundToInt().coerceIn(0, 255), 255, 245, 218) else Color.argb(haloAlpha, 255, 220, 155),
                    Color.argb(haloAlpha, 255, 198, 120),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, haloPaint)
    }

    // -------------------------------------------------------------------------
    // Chromatic, Glitch, Pixel & Mesh Warp Helpers
    // -------------------------------------------------------------------------

    private fun renderRgbSplit(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        dst: RectF,
        smoothP: Float,
        offsetPx: Float
    ) {
        // Composite outgoing shifted R/B + incoming shifted -R/+B via ColorMatrix ADD channels
        val outAlpha = (1f - smoothP).coerceIn(0f, 1f)
        val inAlpha = smoothP.coerceIn(0f, 1f)
        canvas.drawColor(Color.BLACK)

        fun drawChannelSplit(bmp: Bitmap, alpha: Float, shiftR: Float, shiftB: Float) {
            if (alpha <= 0.01f) return
            val aInt = (alpha * 255f).roundToInt().coerceIn(0, 255)
            // Green base
            val gPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.alpha = aInt
                xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            0f, 0f, 0f, 0f, 0f,
                            0f, 1f, 0f, 0f, 0f,
                            0f, 0f, 0f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            canvas.drawBitmap(bmp, null, dst, gPaint)

            // Red channel
            val rPaint = Paint(gPaint).apply {
                colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            1f, 0f, 0f, 0f, 0f,
                            0f, 0f, 0f, 0f, 0f,
                            0f, 0f, 0f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            canvas.save()
            canvas.translate(shiftR, 0f)
            canvas.drawBitmap(bmp, null, dst, rPaint)
            canvas.restore()

            // Blue channel
            val bPaint = Paint(gPaint).apply {
                colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            0f, 0f, 0f, 0f, 0f,
                            0f, 0f, 0f, 0f, 0f,
                            0f, 0f, 1f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            canvas.save()
            canvas.translate(shiftB, 0f)
            canvas.drawBitmap(bmp, null, dst, bPaint)
            canvas.restore()
        }

        drawChannelSplit(outBmp, outAlpha, shiftR = offsetPx, shiftB = -offsetPx)
        drawChannelSplit(inBmp, inAlpha, shiftR = -offsetPx, shiftB = offsetPx)
    }

    private fun renderSliceGlitch(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        progress: Float,
        smoothP: Float,
        amount: Float,
        warpMode: Boolean
    ) {
        canvas.drawColor(Color.BLACK)
        val slices = if (warpMode) 20 else 24
        val sliceH = height / slices
        val outSliceH = outBmp.height / slices.toFloat()
        val inSliceH = inBmp.height / slices.toFloat()
        val seedTick = floor(progress * if (warpMode) 15f else 40f)
        val maxShift = width * amount * if (warpMode) 0.085f else 0.14f

        val pOut = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = ((1f - smoothP) * 255f).roundToInt().coerceIn(0, 255)
        }
        val pIn = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (smoothP * 255f).roundToInt().coerceIn(0, 255)
        }

        for (i in 0 until slices) {
            val hVal = fract(sin((i + 1f) * 12.9898f + seedTick * 78.233f) * 43758.545f)
            val shift = (hVal - 0.5f) * maxShift
            val dstTop = i * sliceH
            val dstBot = dstTop + sliceH
            val srcOutTop = (i * outSliceH).roundToInt().coerceIn(0, outBmp.height - 1)
            val srcOutBot = ((i + 1) * outSliceH).roundToInt().coerceIn(srcOutTop + 1, outBmp.height)
            val srcInTop = (i * inSliceH).roundToInt().coerceIn(0, inBmp.height - 1)
            val srcInBot = ((i + 1) * inSliceH).roundToInt().coerceIn(srcInTop + 1, inBmp.height)

            if (pOut.alpha > 1) {
                canvas.drawBitmap(outBmp, Rect(0, srcOutTop, outBmp.width, srcOutBot), RectF(shift, dstTop, width + shift, dstBot), pOut)
            }
            if (pIn.alpha > 1) {
                canvas.drawBitmap(inBmp, Rect(0, srcInTop, inBmp.width, srcInBot), RectF(-shift, dstTop, width - shift, dstBot), pIn)
            }
        }

        // Subtle chromatic edge accent on strongest tear bands
        if (amount > 0.08f) {
            val accentPaint = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
            }
            for (i in 0 until slices step 4) {
                val hVal = fract(sin((i + 3f) * 39.17f + seedTick * 19.7f) * 19531.3f)
                if (hVal > 0.55f) {
                    val y = i * sliceH
                    accentPaint.color = Color.argb((amount * 85f).roundToInt().coerceIn(0, 140), if (i % 8 == 0) 255 else 20, 40, if (i % 8 == 0) 90 else 255)
                    canvas.drawRect(0f, y, width, y + sliceH * 0.65f, accentPaint)
                }
            }
        }
    }

    private fun renderPixelize(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        progress: Float,
        intensity: Float
    ) {
        val dst = RectF(0f, 0f, width, height)
        val k = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
        val maxBlockFrac = 0.015f + intensity * 0.065f
        val blockPx = (1f + k * maxBlockFrac * min(width, height)).roundToInt().coerceAtLeast(1)
        if (blockPx <= 2) {
            drawCrossDissolve(canvas, outBmp, inBmp, dst, progress)
            return
        }
        val gridW = (width / blockPx).roundToInt().coerceIn(6, 240)
        val gridH = (height / blockPx).roundToInt().coerceIn(6, 240)

        val smallOut = Bitmap.createScaledBitmap(outBmp, gridW, gridH, true)
        val smallIn = Bitmap.createScaledBitmap(inBmp, gridW, gridH, true)
        val nearestPaint = Paint().apply { isFilterBitmap = false }
        nearestPaint.alpha = 255
        canvas.drawBitmap(smallOut, null, dst, nearestPaint)
        nearestPaint.alpha = (progress * 255f).roundToInt().coerceIn(0, 255)
        canvas.drawBitmap(smallIn, null, dst, nearestPaint)
        if (smallOut !== outBmp && !smallOut.isRecycled) smallOut.recycle()
        if (smallIn !== inBmp && !smallIn.isRecycled) smallIn.recycle()
    }

    private fun renderSoftMix(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        dst: RectF,
        progress: Float,
        spreadNorm: Float
    ) {
        // Luminance-ordered dissolve: highlights of outgoing transition first, shadows last
        val maxSide = 220f
        val scale = min(1f, maxSide / max(outBmp.width, outBmp.height).coerceAtLeast(1))
        val mw = (outBmp.width * scale).roundToInt().coerceAtLeast(16)
        val mh = (outBmp.height * scale).roundToInt().coerceAtLeast(16)
        val sOut = Bitmap.createScaledBitmap(outBmp, mw, mh, true)
        val pixels = IntArray(mw * mh)
        sOut.getPixels(pixels, 0, mw, 0, 0, mw, mh)
        if (sOut !== outBmp && !sOut.isRecycled) sOut.recycle()

        val w = max(spreadNorm * 0.6f, 0.02f)
        val pScaled = progress * (1f + w)
        for (idx in pixels.indices) {
            val c = pixels[idx]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            val k = (1f - luma).coerceIn(0f, 1f)
            val m = smoothstep(k, k + w, pScaled)
            val a = (m * 255f).roundToInt().coerceIn(0, 255)
            pixels[idx] = (a shl 24) or 0x00FFFFFF
        }

        val alphaMask = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, mw, 0, 0, mw, mh)
        }
        drawBitmapAlpha(canvas, outBmp, dst, 1f)
        val layerId = canvas.saveLayer(dst, null)
        drawBitmapAlpha(canvas, inBmp, dst, 1f)
        canvas.drawBitmap(alphaMask, null, dst, maskPaint)
        canvas.restoreToCount(layerId)
        alphaMask.recycle()
    }

    private fun renderRippleMesh(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        progress: Float,
        amp: Float
    ) {
        val cols = 24
        val rows = 24
        val verts = FloatArray((cols + 1) * (rows + 1) * 2)
        val aspect = width / height.coerceAtLeast(1f)
        var idx = 0
        for (y in 0..rows) {
            val v = y.toFloat() / rows
            for (x in 0..cols) {
                val u = x.toFloat() / cols
                val dx = (u - 0.5f) * aspect
                val dy = v - 0.5f
                val r = hypot(dx, dy)
                val bend = sin(r * 40f - progress * 25f) * amp
                val alongX = if (r > 1e-4f) dx / r else 0f
                val alongY = if (r > 1e-4f) dy / r else 0f
                val outU = (u - (alongX / aspect) * bend).coerceIn(-0.08f, 1.08f)
                val outV = (v - alongY * bend).coerceIn(-0.08f, 1.08f)
                verts[idx++] = outU * width
                verts[idx++] = outV * height
            }
        }
        val mixT = smoothstep(0.3f, 0.7f, progress)
        drawMeshDissolve(canvas, outBmp, inBmp, cols, rows, verts, verts, mixT)
    }

    private fun renderWaveMesh(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        progress: Float,
        amp: Float
    ) {
        val cols = 24
        val rows = 28
        val verts = FloatArray((cols + 1) * (rows + 1) * 2)
        var idx = 0
        for (y in 0..rows) {
            val v = y.toFloat() / rows
            val waveShift = sin(v * 24f + progress * 12f) * amp * width
            for (x in 0..cols) {
                val u = x.toFloat() / cols
                verts[idx++] = u * width - waveShift
                verts[idx++] = v * height
            }
        }
        val mixT = smoothstep(0.3f, 0.7f, progress)
        drawMeshDissolve(canvas, outBmp, inBmp, cols, rows, verts, verts, mixT)
    }

    private fun renderSwirlMesh(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        smoothP: Float,
        twistAmt: Float
    ) {
        val cols = 24
        val rows = 24
        val count = (cols + 1) * (rows + 1) * 2
        val outVerts = FloatArray(count)
        val inVerts = FloatArray(count)
        var idx = 0
        for (y in 0..rows) {
            val v = y.toFloat() / rows
            for (x in 0..cols) {
                val u = x.toFloat() / cols
                val cx = (u - 0.5f) * width
                val cy = (v - 0.5f) * height
                val d = hypot(cx, cy) / height.coerceAtLeast(1f)
                val falloff = 1f - smoothstep(0f, 0.7f, d)
                val aOut = twistAmt * falloff
                val aIn = -twistAmt * falloff
                val cOut = cos(aOut)
                val sOut = sin(aOut)
                outVerts[idx] = width * 0.5f + (cx * cOut - cy * sOut)
                outVerts[idx + 1] = height * 0.5f + (cx * sOut + cy * cOut)
                val cIn = cos(aIn)
                val sIn = sin(aIn)
                inVerts[idx] = width * 0.5f + (cx * cIn - cy * sIn)
                inVerts[idx + 1] = height * 0.5f + (cx * sIn + cy * cIn)
                idx += 2
            }
        }
        drawMeshDissolve(canvas, outBmp, inBmp, cols, rows, outVerts, inVerts, smoothP)
    }

    private fun drawMeshDissolve(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        cols: Int,
        rows: Int,
        outVerts: FloatArray,
        inVerts: FloatArray,
        mixT: Float
    ) {
        val outAlpha = ((1f - mixT) * 255f).roundToInt().coerceIn(0, 255)
        val inAlpha = (mixT * 255f).roundToInt().coerceIn(0, 255)
        canvas.drawColor(Color.BLACK)
        if (outAlpha > 1) {
            srcPaint.alpha = outAlpha
            canvas.drawBitmapMesh(outBmp, cols, rows, outVerts, 0, null, 0, srcPaint)
        }
        if (inAlpha > 1) {
            srcPaint.alpha = inAlpha
            canvas.drawBitmapMesh(inBmp, cols, rows, inVerts, 0, null, 0, srcPaint)
        }
        srcPaint.alpha = 255
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun fract(v: Float): Float = v - floor(v)
}
