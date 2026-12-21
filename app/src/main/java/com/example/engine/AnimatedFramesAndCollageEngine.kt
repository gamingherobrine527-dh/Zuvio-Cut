package com.example.engine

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
import com.example.model.AnimatedFrameConfig
import com.example.model.AnimatedFrameShape
import com.example.model.AnimatedFrameStyle
import com.example.model.CollageMaskShape
import com.example.model.CollagePrintConfig
import com.example.model.CollagePrintEffectType
import com.example.model.DemoSceneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Procedural native Android Canvas renderer for Paid Animated Frame Decorations.
 * Cleanly adapts geometry around Circle (avatars), Square (1:1 clips/cards), and Rectangular (9:16/16:9) frames.
 */
object AnimatedFrameRenderer {

    fun drawAnimatedFrame(
        canvas: Canvas,
        config: AnimatedFrameConfig,
        width: Float,
        height: Float,
        timeMs: Long,
        insetFraction: Float = 0.08f
    ) {
        val bounds = computeTargetBounds(config.shape, width, height, insetFraction)
        drawAnimatedFrameInBounds(canvas, config, bounds, timeMs)
    }

    /**
     * Draws an animated decorative frame directly around an arbitrary [bounds] rectangle
     * (used by the optical Magnifier loupe and PIP overlay framing).
     */
    fun drawAnimatedFrameInBounds(
        canvas: Canvas,
        config: AnimatedFrameConfig,
        bounds: RectF,
        timeMs: Long
    ) {
        val t = (timeMs / 1000f) * config.animationSpeed.coerceIn(0.4f, 2.5f)
        val variantIdx = config.colorVariantIndex.coerceIn(0, config.style.variantSwatches.lastIndex)
        val primary = config.style.variantSwatches[variantIdx].toInt()
        val unit = min(bounds.width(), bounds.height()).coerceAtLeast(16f)

        when (config.style) {
            AnimatedFrameStyle.ANIMAL_EARS_TAIL -> drawAnimalEarsAndTail(canvas, bounds, unit, config.shape, variantIdx, primary, t)
            AnimatedFrameStyle.FALLEN_ANGEL_WINGS -> drawFallenAngelWings(canvas, bounds, unit, config.shape, variantIdx, primary, t)
            AnimatedFrameStyle.DEMON_HORNS_NOIR -> drawDemonHornsNoir(canvas, bounds, unit, config.shape, primary, t)
            AnimatedFrameStyle.WILL_O_WISP -> drawWillOWisp(canvas, bounds, unit, config.shape, primary, t)
            AnimatedFrameStyle.RAINBOW_PEARLS -> drawRainbowPearls(canvas, bounds, unit, config.shape, primary, t)
            AnimatedFrameStyle.WEB_CORNER_FRAME -> drawWebCornerFrame(canvas, bounds, unit, config.shape, primary, t)
            AnimatedFrameStyle.COMIC_POP_MARKS -> drawComicPopMarks(canvas, bounds, unit, config.shape, primary, t)
        }
    }

    private fun computeTargetBounds(
        shape: AnimatedFrameShape,
        width: Float,
        height: Float,
        insetFraction: Float
    ): RectF {
        val padX = width * insetFraction
        val padY = height * insetFraction
        return when (shape) {
            AnimatedFrameShape.CIRCLE,
            AnimatedFrameShape.SQUARE,
            AnimatedFrameShape.ROUNDED_SQUARE -> {
                val side = min(width - padX * 2f, height - padY * 2f).coerceAtLeast(24f)
                val left = (width - side) * 0.5f
                val top = (height - side) * 0.5f
                RectF(left, top, left + side, top + side)
            }
            AnimatedFrameShape.RECT -> {
                val p = min(width, height) * (insetFraction * 0.72f)
                RectF(p, p, width - p, height - p)
            }
        }
    }

    private fun drawBaseFrameBorder(
        canvas: Canvas,
        bounds: RectF,
        shape: AnimatedFrameShape,
        paint: Paint,
        cornerRadius: Float
    ) {
        when (shape) {
            AnimatedFrameShape.CIRCLE -> canvas.drawOval(bounds, paint)
            AnimatedFrameShape.SQUARE -> canvas.drawRoundRect(bounds, cornerRadius * 0.25f, cornerRadius * 0.25f, paint)
            AnimatedFrameShape.ROUNDED_SQUARE -> canvas.drawRoundRect(bounds, cornerRadius * 1.45f, cornerRadius * 1.45f, paint)
            AnimatedFrameShape.RECT -> canvas.drawRoundRect(bounds, cornerRadius * 0.85f, cornerRadius * 0.85f, paint)
        }
    }

    private fun perimeterPoint(bounds: RectF, shape: AnimatedFrameShape, normT: Float): Pair<Float, Float> {
        val frac = ((normT % 1f) + 1f) % 1f
        return if (shape == AnimatedFrameShape.CIRCLE) {
            val angle = frac * 2.0 * PI - PI * 0.5
            val rx = bounds.width() * 0.5f
            val ry = bounds.height() * 0.5f
            (bounds.centerX() + (cos(angle) * rx).toFloat()) to (bounds.centerY() + (sin(angle) * ry).toFloat())
        } else {
            val w = bounds.width()
            val h = bounds.height()
            val perim = 2f * (w + h)
            var d = frac * perim
            when {
                d < w -> (bounds.left + d) to bounds.top
                d < w + h -> bounds.right to (bounds.top + (d - w))
                d < 2f * w + h -> (bounds.right - (d - w - h)) to bounds.bottom
                else -> bounds.left to (bounds.bottom - (d - 2f * w - h))
            }
        }
    }

    private fun drawAnimalEarsAndTail(
        canvas: Canvas,
        bounds: RectF,
        unit: Float,
        shape: AnimatedFrameShape,
        variantIdx: Int, // 0=Raccoon, 1=Cat, 2=Tiger, 3=Bunny
        primary: Int,
        t: Float
    ) {
        val innerCol = when (variantIdx) {
            0 -> Color.rgb(226, 232, 240) // Raccoon silver inner
            1 -> Color.rgb(255, 214, 234) // Sakura cat blush
            2 -> Color.rgb(254, 215, 170) // Tiger cream
            else -> Color.rgb(251, 207, 232) // Bunny pink inner
        }
        val stripeCol = Color.rgb(30, 41, 59)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(3f, unit * 0.042f)
            color = primary
        }
        drawBaseFrameBorder(canvas, bounds, shape, borderPaint, unit * 0.14f)

        // Subtle inner highlight ring
        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, unit * 0.015f)
            color = Color.argb(175, Color.red(innerCol), Color.green(innerCol), Color.blue(innerCol))
        }
        val inset = RectF(bounds).apply { inset(unit * 0.025f, unit * 0.025f) }
        drawBaseFrameBorder(canvas, inset, shape, innerBorder, unit * 0.12f)

        // Top Ears (wiggling subtly)
        val earWiggle = sin(t * 3.8f) * 5.5f
        val earSpread = if (shape == AnimatedFrameShape.CIRCLE) bounds.width() * 0.30f else bounds.width() * 0.28f
        val earBaseY = bounds.top + if (shape == AnimatedFrameShape.CIRCLE) unit * 0.09f else unit * 0.02f
        val earFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary }
        val earInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = innerCol }
        val earStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, unit * 0.018f)
            color = stripeCol
        }

        for (dir in listOf(-1f, 1f)) {
            val ex = bounds.centerX() + dir * earSpread
            canvas.save()
            canvas.translate(ex, earBaseY)
            canvas.rotate(dir * (16f + earWiggle * dir))

            when (variantIdx) {
                3 -> {
                    // Tall Bunny Ears
                    val earH = unit * 0.34f
                    val earW = unit * 0.13f
                    val outer = RectF(-earW * 0.5f, -earH, earW * 0.5f, unit * 0.05f)
                    canvas.drawOval(outer, earFill)
                    canvas.drawOval(outer, earStroke)
                    val inner = RectF(-earW * 0.26f, -earH * 0.80f, earW * 0.26f, -unit * 0.02f)
                    canvas.drawOval(inner, earInnerPaint)
                }
                2 -> {
                    // Rounded Tiger Ears with dark stripes
                    val r = unit * 0.145f
                    canvas.drawCircle(0f, -r * 0.45f, r, earFill)
                    canvas.drawCircle(0f, -r * 0.45f, r * 0.58f, earInnerPaint)
                    canvas.drawCircle(0f, -r * 0.45f, r, earStroke)
                }
                else -> {
                    // Pointed Cat / Raccoon Ears
                    val earH = unit * 0.24f
                    val earW = unit * 0.19f
                    val path = Path().apply {
                        moveTo(-earW * 0.5f, unit * 0.04f)
                        quadTo(-earW * 0.35f, -earH * 0.72f, 0f, -earH)
                        quadTo(earW * 0.35f, -earH * 0.72f, earW * 0.5f, unit * 0.04f)
                        close()
                    }
                    canvas.drawPath(path, earFill)
                    val innerPath = Path().apply {
                        moveTo(-earW * 0.26f, -unit * 0.01f)
                        lineTo(0f, -earH * 0.66f)
                        lineTo(earW * 0.26f, -unit * 0.01f)
                        close()
                    }
                    canvas.drawPath(innerPath, earInnerPaint)
                    canvas.drawPath(path, earStroke)
                }
            }
            canvas.restore()
        }

        // Bottom Animated Swishing Tail
        val tailSwish = sin(t * 4.4f) * 14f
        val tailAnchorX = bounds.centerX() + bounds.width() * 0.18f
        val tailAnchorY = bounds.bottom - unit * 0.02f
        canvas.save()
        canvas.translate(tailAnchorX, tailAnchorY)
        canvas.rotate(tailSwish)
        if (variantIdx == 3) {
            // Fluffy Bunny Pom Tail
            val pomR = unit * 0.11f
            canvas.drawCircle(0f, pomR * 0.4f, pomR, earFill)
            canvas.drawCircle(-pomR * 0.45f, pomR * 0.25f, pomR * 0.65f, earFill)
            canvas.drawCircle(pomR * 0.45f, pomR * 0.25f, pomR * 0.65f, earFill)
            canvas.drawCircle(0f, pomR * 0.4f, pomR, earStroke)
        } else {
            val tailPath = Path().apply {
                moveTo(0f, 0f)
                cubicTo(unit * 0.18f, unit * 0.12f, unit * 0.26f, -unit * 0.08f, unit * 0.14f, -unit * 0.24f)
            }
            val tailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = unit * 0.095f
                strokeCap = Paint.Cap.ROUND
                color = primary
            }
            canvas.drawPath(tailPath, tailPaint)
            // Stripes for Raccoon / Tiger tail
            if (variantIdx == 0 || variantIdx == 2) {
                val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = unit * 0.028f
                    strokeCap = Paint.Cap.ROUND
                    color = stripeCol
                }
                canvas.drawLine(unit * 0.08f, unit * 0.01f, unit * 0.13f, unit * 0.07f, bandPaint)
                canvas.drawLine(unit * 0.14f, -unit * 0.06f, unit * 0.21f, -unit * 0.02f, bandPaint)
                canvas.drawLine(unit * 0.12f, -unit * 0.16f, unit * 0.19f, -unit * 0.15f, bandPaint)
            }
        }
        canvas.restore()
    }

    private fun drawFallenAngelWings(
        canvas: Canvas,
        bounds: RectF,
        unit: Float,
        shape: AnimatedFrameShape,
        variantIdx: Int,
        primary: Int,
        t: Float
    ) {
        val wingDark = if (variantIdx == 1) Color.rgb(203, 213, 225) else Color.rgb(30, 27, 75)
        val glowCol = Color.argb(150, Color.red(primary), Color.green(primary), Color.blue(primary))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(3f, unit * 0.032f)
            color = primary
            setShadowLayer(unit * 0.06f, 0f, 0f, glowCol)
        }
        drawBaseFrameBorder(canvas, bounds, shape, borderPaint, unit * 0.12f)

        // Subtle glowing halo above top center
        val haloY = bounds.top - unit * 0.045f + sin(t * 2.5f) * unit * 0.012f
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2.2f, unit * 0.020f)
            color = primary
        }
        canvas.drawOval(
            RectF(bounds.centerX() - unit * 0.16f, haloY - unit * 0.032f, bounds.centerX() + unit * 0.16f, haloY + unit * 0.032f),
            haloPaint
        )

        // Animated flapping left & right feathered wings
        val flap = sin(t * 4.2f) * 11f
        val wingAnchorY = bounds.centerY() - unit * 0.04f

        for (dir in listOf(-1f, 1f)) {
            val anchorX = if (dir < 0f) bounds.left + unit * 0.01f else bounds.right - unit * 0.01f
            canvas.save()
            canvas.translate(anchorX, wingAnchorY)
            canvas.rotate(dir * (-8f + flap))
            canvas.scale(dir, 1f)

            val featherCount = 4
            for (f in 0 until featherCount) {
                val len = unit * (0.28f - f * 0.042f)
                val angleDeg = -28f + f * 22f
                canvas.save()
                canvas.rotate(angleDeg)
                val featherPath = Path().apply {
                    moveTo(0f, 0f)
                    quadTo(len * 0.55f, -unit * 0.07f, len, -unit * 0.015f)
                    quadTo(len * 0.62f, unit * 0.065f, 0f, unit * 0.035f)
                    close()
                }
                val fPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, len, 0f, wingDark, primary, Shader.TileMode.CLAMP)
                }
                canvas.drawPath(featherPath, fPaint)
                canvas.restore()
            }
            canvas.restore()
        }
    }

    private fun drawDemonHornsNoir(
        canvas: Canvas,
        bounds: RectF,
        unit: Float,
        shape: AnimatedFrameShape,
        primary: Int,
        t: Float
    ) {
        // Pulsing noir smoke aura ring
        val pulse = 0.85f + 0.15f * sin(t * 3.8f)
        val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(5f, unit * 0.068f * pulse)
            color = Color.argb(120, 15, 10, 22)
        }
        drawBaseFrameBorder(canvas, bounds, shape, auraPaint, unit * 0.12f)

        val crimsonRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2.5f, unit * 0.026f)
            color = primary
        }
        drawBaseFrameBorder(canvas, bounds, shape, crimsonRim, unit * 0.12f)

        // Sculpted curved twin horns on top
        val hornSpread = bounds.width() * 0.25f
        val hornY = bounds.top + if (shape == AnimatedFrameShape.CIRCLE) unit * 0.08f else unit * 0.02f
        val hornPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (dir in listOf(-1f, 1f)) {
            canvas.save()
            canvas.translate(bounds.centerX() + dir * hornSpread, hornY)
            canvas.scale(dir, 1f)
            val hornPath = Path().apply {
                moveTo(-unit * 0.055f, unit * 0.04f)
                cubicTo(unit * 0.04f, -unit * 0.14f, unit * 0.18f, -unit * 0.16f, unit * 0.12f, -unit * 0.30f)
                cubicTo(unit * 0.05f, -unit * 0.18f, -unit * 0.02f, -unit * 0.11f, unit * 0.05f, unit * 0.04f)
                close()
            }
            hornPaint.shader = LinearGradient(
                0f, unit * 0.04f, unit * 0.12f, -unit * 0.30f,
                Color.rgb(24, 16, 32), primary, Shader.TileMode.CLAMP
            )
            canvas.drawPath(hornPath, hornPaint)
            canvas.restore()
        }

        // Rising ember sparks along perimeter
        val emberPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 8) {
            val pos = (i / 8f + t * 0.08f) % 1f
            val (px, py) = perimeterPoint(bounds, shape, pos)
            val driftY = -((t * 18f + i * 11f) % (unit * 0.14f))
            val alpha = (210 * (1f - abs(driftY) / (unit * 0.14f))).roundToInt().coerceIn(30, 230)
            emberPaint.color = Color.argb(alpha, Color.red(primary), Color.green(primary), Color.blue(primary))
            canvas.drawCircle(px, py + driftY, max(2f, unit * 0.018f), emberPaint)
        }
    }

    private fun drawWillOWisp(
        canvas: Canvas,
        bounds: RectF,
        unit: Float,
        shape: AnimatedFrameShape,
        primary: Int,
        t: Float
    ) {
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, unit * 0.020f)
            color = Color.argb(145, Color.red(primary), Color.green(primary), Color.blue(primary))
        }
        drawBaseFrameBorder(canvas, bounds, shape, rimPaint, unit * 0.14f)

        // 5 orbiting luminous spirit orbs with comet trails
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val orbCount = 5
        for (i in 0 until orbCount) {
            val headPos = (i.toFloat() / orbCount + t * 0.22f) % 1f
            // Trail dots
            for (step in 5 downTo 1) {
                val trailPos = (headPos - step * 0.016f + 1f) % 1f
                val (tx, ty) = perimeterPoint(bounds, shape, trailPos)
                val tr = unit * (0.042f - step * 0.0055f)
                val alpha = (150 - step * 24).coerceIn(15, 160)
                orbPaint.shader = null
                orbPaint.color = Color.argb(alpha, Color.red(primary), Color.green(primary), Color.blue(primary))
                canvas.drawCircle(tx, ty, tr, orbPaint)
            }
            val (ox, oy) = perimeterPoint(bounds, shape, headPos)
            val r = unit * (0.068f + 0.012f * sin(t * 7f + i))
            orbPaint.shader = RadialGradient(
                ox, oy, r,
                intArrayOf(Color.WHITE, primary, Color.TRANSPARENT),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(ox, oy, r, orbPaint)
        }
    }

    private fun drawRainbowPearls(
        canvas: Canvas,
        bounds: RectF,
        unit: Float,
        shape: AnimatedFrameShape,
        primary: Int,
        t: Float
    ) {
        // Iridescent shimmer ring
        val shimmerShift = sin(t * 2.2f) * bounds.width() * 0.35f
        val hazePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(4f, unit * 0.052f)
            shader = LinearGradient(
                bounds.left + shimmerShift, bounds.top, bounds.right + shimmerShift, bounds.bottom,
                intArrayOf(
                    Color.argb(140, 147, 197, 253),
                    Color.argb(150, 249, 168, 212),
                    Color.argb(150, 253, 230, 138),
                    Color.argb(140, 167, 243, 208),
                    primary
                ),
                null,
                Shader.TileMode.MIRROR
            )
        }
        drawBaseFrameBorder(canvas, bounds, shape, hazePaint, unit * 0.14f)

        // Beaded pearl border around perimeter
        val pearlCount = if (shape == AnimatedFrameShape.RECT) 32 else 22
        val pearlR = max(3f, unit * 0.032f)
        val pearlPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val palette = intArrayOf(
            Color.rgb(255, 241, 242),
            Color.rgb(224, 242, 254),
            Color.rgb(243, 232, 255),
            Color.rgb(254, 249, 195),
            Color.rgb(209, 250, 229)
        )
        for (i in 0 until pearlCount) {
            val pos = (i.toFloat() / pearlCount + t * 0.035f) % 1f
            val (px, py) = perimeterPoint(bounds, shape, pos)
            val tint = palette[i % palette.size]
            pearlPaint.shader = RadialGradient(
                px - pearlR * 0.3f, py - pearlR * 0.3f, pearlR * 1.2f,
                intArrayOf(Color.WHITE, tint, primary),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(px, py, pearlR, pearlPaint)
        }

        // Twinkling prism 4-point stars
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        for (s in 0 until 4) {
            val pos = (s * 0.25f + 0.12f + t * 0.06f) % 1f
            val (sx, sy) = perimeterPoint(bounds, shape, pos)
            val tw = 0.5f + 0.5f * abs(sin(t * 4.5f + s * 1.6f))
            val sr = unit * 0.075f * tw
            val star = Path().apply {
                moveTo(sx, sy - sr)
                quadTo(sx + sr * 0.18f, sy - sr * 0.18f, sx + sr, sy)
                quadTo(sx + sr * 0.18f, sy + sr * 0.18f, sx, sy + sr)
                quadTo(sx - sr * 0.18f, sy + sr * 0.18f, sx - sr, sy)
                quadTo(sx - sr * 0.18f, sy - sr * 0.18f, sx, sy - sr)
                close()
            }
            canvas.drawPath(star, starPaint)
        }
    }

    private fun drawWebCornerFrame(
        canvas: Canvas,
        bounds: RectF,
        unit: Float,
        shape: AnimatedFrameShape,
        primary: Int,
        t: Float
    ) {
        val silkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.6f, unit * 0.013f)
            color = primary
        }
        drawBaseFrameBorder(canvas, bounds, shape, silkPaint, unit * 0.06f)

        val webR = unit * 0.30f
        val sway = sin(t * 2.2f) * unit * 0.012f
        val corners = listOf(
            Triple(bounds.left, bounds.top, 0f),
            Triple(bounds.right, bounds.top, 90f),
            Triple(bounds.right, bounds.bottom, 180f),
            Triple(bounds.left, bounds.bottom, 270f)
        )
        corners.forEachIndexed { idx, (cx, cy, rot) ->
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(rot)
            val spokes = 5
            for (s in 0 until spokes) {
                val a = (s.toFloat() / (spokes - 1)) * (PI * 0.5)
                val ex = (cos(a) * webR).toFloat()
                val ey = (sin(a) * webR).toFloat()
                canvas.drawLine(0f, 0f, ex, ey, silkPaint)
            }
            for (ring in 1..3) {
                val rr = webR * (ring / 3.2f)
                val arcPath = Path()
                for (s in 0 until spokes) {
                    val a = (s.toFloat() / (spokes - 1)) * (PI * 0.5)
                    val px = (cos(a) * rr).toFloat() + if (s % 2 == 1) sway else 0f
                    val py = (sin(a) * rr).toFloat() + if (s % 2 == 1) sway else 0f
                    if (s == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
                }
                canvas.drawPath(arcPath, silkPaint)
            }
            // Glistening dew sparkle
            val dewAlpha = (140 + 110 * abs(sin(t * 3.6f + idx))).roundToInt()
            val dewPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(dewAlpha, 255, 255, 255) }
            canvas.drawCircle(webR * 0.42f, webR * 0.42f, max(2f, unit * 0.016f), dewPaint)
            canvas.restore()
        }
    }

    private fun drawComicPopMarks(
        canvas: Canvas,
        bounds: RectF,
        unit: Float,
        shape: AnimatedFrameShape,
        primary: Int,
        t: Float
    ) {
        val pulse = 1f + 0.08f * sin(t * 7.5f)
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(4f, unit * 0.040f)
            color = Color.rgb(15, 23, 42)
        }
        val fillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2.5f, unit * 0.022f)
            color = primary
        }
        drawBaseFrameBorder(canvas, bounds, shape, inkPaint, unit * 0.08f)
        drawBaseFrameBorder(canvas, bounds, shape, fillBorder, unit * 0.08f)

        // Manga Anger Mark (top-right)
        val ax = bounds.right - unit * 0.08f
        val ay = bounds.top + unit * 0.08f
        canvas.save()
        canvas.translate(ax, ay)
        canvas.scale(pulse, pulse)
        val markR = unit * 0.11f
        val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(3f, unit * 0.032f)
            strokeCap = Paint.Cap.ROUND
            color = primary
        }
        for (q in 0 until 4) {
            canvas.save()
            canvas.rotate(q * 90f + 45f)
            val curve = Path().apply {
                moveTo(markR * 0.32f, -markR * 0.85f)
                quadTo(markR * 0.22f, -markR * 0.22f, markR * 0.85f, -markR * 0.32f)
            }
            canvas.drawPath(curve, markPaint)
            canvas.restore()
        }
        canvas.restore()

        // Action Pop Burst (bottom-left)
        val bx = bounds.left + unit * 0.10f
        val by = bounds.bottom - unit * 0.10f
        canvas.save()
        canvas.translate(bx, by)
        canvas.rotate(sin(t * 5f) * 8f)
        canvas.scale(pulse, pulse)
        val burstR = unit * 0.14f
        val burstPath = Path()
        val pts = 12
        for (i in 0 until pts) {
            val r = if (i % 2 == 0) burstR else burstR * 0.48f
            val a = (i.toFloat() / pts) * 2.0 * PI
            val px = (cos(a) * r).toFloat()
            val py = (sin(a) * r).toFloat()
            if (i == 0) burstPath.moveTo(px, py) else burstPath.lineTo(px, py)
        }
        burstPath.close()
        canvas.drawPath(burstPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(250, 204, 21) })
        canvas.drawPath(burstPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, unit * 0.018f)
            color = Color.rgb(15, 23, 42)
        })
        canvas.restore()
    }
}

/**
 * Procedural Collage, Halftone Print, Vintage 16mm Film Texture & Creative Shape Mask Renderer.
 */
object CollagePrintAndMaskRenderer {

    fun drawCollagePrintOverlay(
        canvas: Canvas,
        config: CollagePrintConfig,
        width: Float,
        height: Float,
        timeMs: Long
    ) {
        if (config.effect == CollagePrintEffectType.NONE || config.intensity <= 0.02f) return
        val intensity = config.intensity.coerceIn(0f, 1f)
        val tSec = (timeMs / 1000f) * config.speed.coerceIn(0.3f, 2.5f)
        val unit = min(width, height)

        when (config.effect) {
            CollagePrintEffectType.BEN_DAY_HALFTONE -> {
                val step = max(14f, unit * 0.036f)
                val dotR = step * (0.20f + intensity * 0.22f)
                val cyanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((intensity * 105f).roundToInt(), 34, 211, 238)
                }
                val magPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((intensity * 95f).roundToInt(), 236, 72, 153)
                }
                val shift = (tSec * 12f) % step
                var row = 0
                var y = -step
                while (y < height + step) {
                    val xOff = if (row % 2 == 0) 0f else step * 0.5f
                    var x = -step + xOff
                    while (x < width + step) {
                        val edgeFactor = (abs(x - width * 0.5f) / (width * 0.5f) + abs(y - height * 0.5f) / (height * 0.5f)) * 0.5f
                        val r = dotR * (0.55f + 0.65f * edgeFactor)
                        canvas.drawCircle(x + shift * 0.25f, y, r, cyanPaint)
                        canvas.drawCircle(x + r * 0.55f, y + r * 0.45f, r * 0.82f, magPaint)
                        x += step
                    }
                    y += step * 0.88f
                    row++
                }
            }

            CollagePrintEffectType.ROTATING_SUNBURST -> {
                val save = canvas.saveLayer(RectF(0f, 0f, width, height), Paint().apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                })
                canvas.save()
                canvas.translate(width * 0.5f, height * 0.5f)
                canvas.rotate(tSec * 22f)
                val rayCount = 16
                val radius = max(width, height) * 1.1f
                val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        0f, 0f, radius,
                        intArrayOf(
                            Color.argb((intensity * 165f).roundToInt(), 254, 240, 138),
                            Color.argb((intensity * 110f).roundToInt(), 251, 146, 60),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                val wedgeAngle = 360f / rayCount
                for (i in 0 until rayCount step 2) {
                    val a1 = Math.toRadians((i * wedgeAngle).toDouble())
                    val a2 = Math.toRadians(((i + 0.55f) * wedgeAngle).toDouble())
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo((cos(a1) * radius).toFloat(), (sin(a1) * radius).toFloat())
                        lineTo((cos(a2) * radius).toFloat(), (sin(a2) * radius).toFloat())
                        close()
                    }
                    canvas.drawPath(path, beamPaint)
                }
                canvas.restore()
                canvas.restoreToCount(save)
            }

            CollagePrintEffectType.CANDY_STRIPE -> {
                canvas.save()
                val stripeW = max(24f, unit * 0.085f)
                val drift = (tSec * 36f) % (stripeW * 2f)
                val paintA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((intensity * 92f).roundToInt(), 244, 114, 182)
                }
                val paintB = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((intensity * 78f).roundToInt(), 56, 189, 248)
                }
                canvas.translate(width * 0.5f, height * 0.5f)
                canvas.rotate(-28f)
                val diag = max(width, height) * 1.5f
                var x = -diag + drift
                var idx = 0
                while (x < diag) {
                    canvas.drawRect(x, -diag, x + stripeW, diag, if (idx % 2 == 0) paintA else paintB)
                    x += stripeW * 1.6f
                    idx++
                }
                canvas.restore()
            }

            CollagePrintEffectType.FILM_16MM_SCRATCHES -> {
                val frame = (timeMs / 42L).toInt() // ~24fps film cadence
                // Gate luminance flicker
                val flickerAlpha = ((sin(frame * 1.7f) * 0.5f + 0.5f) * 32f * intensity).roundToInt()
                canvas.drawColor(Color.argb(flickerAlpha, 255, 244, 214))

                // Vertical film scratches
                val scratchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = max(1.2f, width * 0.0022f)
                }
                for (i in 0..4) {
                    val seed = (frame * 3571 + i * 7919) and 0x7FFFFFFF
                    val sx = ((seed % 1000) / 1000f) * width
                    scratchPaint.color = Color.argb((intensity * (80 + seed % 110)).roundToInt(), 248, 244, 232)
                    canvas.drawLine(sx, 0f, sx + (seed % 5) - 2f, height, scratchPaint)
                }

                // Dust specks & curved film hairs
                val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(1.3f, width * 0.002f)
                    color = Color.argb((intensity * 155f).roundToInt(), 240, 235, 220)
                }
                for (i in 0..16) {
                    val seed = (frame * 9973 + i * 104729) and 0x7FFFFFFF
                    val dx = (seed % 1000) / 1000f * width
                    val dy = ((seed / 1000) % 1000) / 1000f * height
                    if (i < 3) {
                        val hair = Path().apply {
                            moveTo(dx, dy)
                            quadTo(dx + 12f, dy - 9f, dx + 22f, dy + 7f)
                        }
                        canvas.drawPath(hair, dustPaint)
                    } else {
                        canvas.drawCircle(dx, dy, 1.4f + (seed % 3), dustPaint)
                    }
                }

                // 16mm rounded gate vignette border
                val gatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(10f, unit * 0.048f)
                    color = Color.argb((intensity * 210f).roundToInt(), 10, 10, 14)
                }
                canvas.drawRoundRect(
                    RectF(unit * 0.015f, unit * 0.015f, width - unit * 0.015f, height - unit * 0.015f),
                    unit * 0.07f,
                    unit * 0.07f,
                    gatePaint
                )
            }

            CollagePrintEffectType.NONE -> Unit
        }
    }

    fun buildMaskPath(shape: CollageMaskShape, width: Float, height: Float): Path? {
        if (shape == CollageMaskShape.NONE) return null
        val pad = min(width, height) * 0.075f
        val rect = RectF(pad, pad, width - pad, height - pad)
        return when (shape) {
            CollageMaskShape.TORN_PAPER -> {
                Path().apply {
                    val stepsX = 16
                    val stepsY = 22
                    val jagged = min(width, height) * 0.024f
                    moveTo(rect.left, rect.top)
                    for (i in 1..stepsX) {
                        val x = rect.left + (rect.width() * i / stepsX)
                        val dy = if (i % 2 == 0) jagged else -jagged * 0.45f
                        lineTo(x, rect.top + dy)
                    }
                    for (i in 1..stepsY) {
                        val y = rect.top + (rect.height() * i / stepsY)
                        val dx = if (i % 2 == 0) -jagged else jagged * 0.5f
                        lineTo(rect.right + dx, y)
                    }
                    for (i in 1..stepsX) {
                        val x = rect.right - (rect.width() * i / stepsX)
                        val dy = if (i % 2 == 0) -jagged else jagged * 0.45f
                        lineTo(x, rect.bottom + dy)
                    }
                    for (i in 1..stepsY) {
                        val y = rect.bottom - (rect.height() * i / stepsY)
                        val dx = if (i % 2 == 0) jagged else -jagged * 0.5f
                        lineTo(rect.left + dx, y)
                    }
                    close()
                }
            }
            CollageMaskShape.PIXEL_HEART -> {
                val unit = min(rect.width(), rect.height())
                val cell = unit / 11f
                val ox = width * 0.5f - cell * 5.5f
                val oy = height * 0.5f - cell * 5.0f
                val rows = listOf(
                    "00111011100",
                    "01111111110",
                    "11111111111",
                    "11111111111",
                    "11111111111",
                    "01111111110",
                    "00111111100",
                    "00011111000",
                    "00001110000",
                    "00000100000"
                )
                Path().apply {
                    rows.forEachIndexed { r, rowStr ->
                        rowStr.forEachIndexed { c, ch ->
                            if (ch == '1') {
                                addRect(
                                    ox + c * cell,
                                    oy + r * cell,
                                    ox + (c + 1) * cell + 0.5f,
                                    oy + (r + 1) * cell + 0.5f,
                                    Path.Direction.CW
                                )
                            }
                        }
                    }
                }
            }
            CollageMaskShape.ORNATE_GOLD_FRAME -> {
                Path().apply {
                    addRoundRect(rect, min(width, height) * 0.08f, min(width, height) * 0.08f, Path.Direction.CW)
                }
            }
            CollageMaskShape.NONE -> null
        }
    }

    fun drawMaskPostBorder(canvas: Canvas, shape: CollageMaskShape, width: Float, height: Float) {
        val unit = min(width, height)
        val pad = unit * 0.075f
        val rect = RectF(pad, pad, width - pad, height - pad)
        when (shape) {
            CollageMaskShape.TORN_PAPER -> {
                val path = buildMaskPath(shape, width, height) ?: return
                val paperEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(4f, unit * 0.022f)
                    color = Color.rgb(248, 244, 232)
                }
                canvas.drawPath(path, paperEdge)
            }
            CollageMaskShape.PIXEL_HEART -> {
                val path = buildMaskPath(shape, width, height) ?: return
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(3f, unit * 0.016f)
                    color = Color.rgb(244, 114, 182)
                }
                canvas.drawPath(path, border)
            }
            CollageMaskShape.ORNATE_GOLD_FRAME -> {
                val goldOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(8f, unit * 0.052f)
                    shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        intArrayOf(
                            Color.rgb(161, 98, 7),
                            Color.rgb(253, 224, 71),
                            Color.rgb(217, 119, 6),
                            Color.rgb(254, 240, 138),
                            Color.rgb(133, 77, 14)
                        ),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                val r = unit * 0.08f
                canvas.drawRoundRect(rect, r, r, goldOuter)
                val inner = RectF(rect).apply { inset(unit * 0.026f, unit * 0.026f) }
                val goldInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(2f, unit * 0.012f)
                    color = Color.rgb(254, 249, 195)
                }
                canvas.drawRoundRect(inner, r * 0.72f, r * 0.72f, goldInner)
                // Ornate corner medallions
                val medPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(253, 224, 71) }
                listOf(
                    rect.left to rect.top,
                    rect.right to rect.top,
                    rect.right to rect.bottom,
                    rect.left to rect.bottom
                ).forEach { (cx, cy) ->
                    canvas.drawCircle(cx, cy, unit * 0.042f, medPaint)
                }
            }
            CollageMaskShape.NONE -> Unit
        }
    }
}

/**
 * High-craft procedural showcase backdrops for the 12-second "Feature Tour: Edit Everything" Demo Project.
 */
object FeatureTourSceneRenderer {

    fun drawFeatureTourScene(
        canvas: Canvas,
        scene: DemoSceneId,
        timeMs: Long,
        width: Float,
        height: Float
    ): Boolean {
        val tSec = timeMs / 1000f
        val unit = min(width, height)
        return when (scene) {
            DemoSceneId.FEATURE_TOUR_S1_STUDIO -> {
                // Scene 1: Deep studio cobalt-to-magenta gradient with glowing orbital rings & floor spotlight
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, width, height,
                        intArrayOf(
                            Color.rgb(14, 22, 48),
                            Color.rgb(34, 48, 108),
                            Color.rgb(88, 34, 114),
                            Color.rgb(18, 20, 38)
                        ),
                        floatArrayOf(0f, 0.36f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, bg)

                val spotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        width * 0.5f, height * 0.44f, unit * 0.65f,
                        intArrayOf(Color.argb(145, 74, 143, 210), Color.argb(70, 232, 111, 165), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(width * 0.5f, height * 0.44f, unit * 0.65f, spotPaint)

                // Dynamic geometric grid horizon
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(2f, unit * 0.006f)
                }
                for (i in 1..4) {
                    val r = unit * (0.20f + i * 0.14f) + sin(tSec * 2.2f + i) * unit * 0.02f
                    ringPaint.color = Color.argb(72 - i * 12, 125, 211, 252)
                    canvas.drawCircle(width * 0.5f, height * 0.46f, r, ringPaint)
                }
                true
            }

            DemoSceneId.FEATURE_TOUR_S2_DEPTH -> {
                // Scene 2: 3D Z-Space Cyber Horizon with perspective floor grid and floating bokeh beacons
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, height,
                        intArrayOf(Color.rgb(10, 14, 28), Color.rgb(24, 30, 68), Color.rgb(42, 24, 72)),
                        null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, bg)

                val horizonY = height * 0.52f
                val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(95, 56, 189, 248)
                    strokeWidth = max(1.5f, unit * 0.004f)
                }
                for (i in -6..6) {
                    val topX = width * 0.5f + i * width * 0.06f
                    val botX = width * 0.5f + i * width * 0.24f
                    canvas.drawLine(topX, horizonY, botX, height, gridPaint)
                }
                for (r in 0..6) {
                    val f = ((r / 6f + (tSec * 0.25f) % (1f / 6f))).coerceIn(0f, 1f)
                    val y = horizonY + (height - horizonY) * (f * f)
                    canvas.drawLine(0f, y, width, y, gridPaint)
                }

                // Glowing depth monolith cards in background plane
                val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (k in 0..2) {
                    val cx = width * (0.22f + k * 0.28f)
                    val cy = height * (0.34f + sin(tSec * 2.1f + k * 1.4f) * 0.04f)
                    cardPaint.shader = LinearGradient(
                        cx - unit * 0.10f, cy - unit * 0.14f, cx + unit * 0.10f, cy + unit * 0.14f,
                        Color.argb(120, 99, 102, 241), Color.argb(60, 236, 72, 153), Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(
                        RectF(cx - unit * 0.10f, cy - unit * 0.14f, cx + unit * 0.10f, cy + unit * 0.14f),
                        unit * 0.03f, unit * 0.03f, cardPaint
                    )
                }
                true
            }

            DemoSceneId.FEATURE_TOUR_S3_WALL -> {
                // Scene 3: Architectural Warm Brick / Concrete Wall so 3D Wall-Paint & Perspective pop!
                val wallBase = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, width, height,
                        intArrayOf(Color.rgb(88, 52, 46), Color.rgb(122, 66, 54), Color.rgb(66, 42, 40)),
                        null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, wallBase)

                // Brick mortar rows
                val brickW = unit * 0.22f
                val brickH = unit * 0.10f
                val mortarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(2f, unit * 0.008f)
                    color = Color.argb(125, 36, 22, 20)
                }
                val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                var row = 0
                var y = 0f
                while (y < height + brickH) {
                    val xOff = if (row % 2 == 0) 0f else -brickW * 0.5f
                    var x = xOff
                    var col = 0
                    while (x < width + brickW) {
                        val shade = ((row * 17 + col * 31) % 30) - 15
                        tintPaint.color = Color.argb(
                            65,
                            (148 + shade).coerceIn(80, 200),
                            (78 + shade / 2).coerceIn(40, 140),
                            (62 + shade / 2).coerceIn(30, 120)
                        )
                        val rect = RectF(x, y, x + brickW, y + brickH)
                        canvas.drawRect(rect, tintPaint)
                        canvas.drawRect(rect, mortarPaint)
                        x += brickW
                        col++
                    }
                    y += brickH
                    row++
                }

                // Dramatic diagonal streetlamp spotlight sweeping slightly
                val lightX = width * (0.28f + 0.08f * sin(tSec * 1.4f))
                val lampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        lightX, height * 0.25f, max(width, height) * 0.85f,
                        intArrayOf(Color.argb(135, 255, 218, 165), Color.argb(20, 255, 160, 90), Color.argb(150, 12, 8, 10)),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, lampPaint)
                true
            }

            DemoSceneId.FEATURE_TOUR_S4_FINALE -> {
                // Scene 4: Vibrant Aurora Studio Showcase Finale
                val shift = sin(tSec * 1.6f) * width * 0.25f
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        shift, 0f, width - shift, height,
                        intArrayOf(
                            Color.rgb(24, 18, 56),
                            Color.rgb(48, 86, 178),
                            Color.rgb(198, 72, 148),
                            Color.rgb(20, 24, 48)
                        ),
                        floatArrayOf(0f, 0.35f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, bg)

                // Floating prism sparkles
                val orb = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0..8) {
                    val ox = width * ((0.12f + i * 0.11f + 0.05f * sin(tSec * 1.8f + i)).coerceIn(0.05f, 0.95f))
                    val oy = height * ((0.16f + (i % 4) * 0.21f + 0.04f * cos(tSec * 1.4f + i)).coerceIn(0.08f, 0.92f))
                    val r = unit * (0.04f + (i % 3) * 0.025f)
                    orb.shader = RadialGradient(
                        ox, oy, r,
                        intArrayOf(Color.argb(190, 255, 255, 255), Color.argb(95, 244, 114, 182), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(ox, oy, r, orb)
                }
                true
            }

            else -> false
        }
    }
}
