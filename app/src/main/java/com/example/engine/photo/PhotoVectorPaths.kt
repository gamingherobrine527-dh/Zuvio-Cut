package com.example.engine.photo

import android.graphics.Path
import android.graphics.RectF
import com.example.model.VectorConnectorStyle
import com.example.model.VectorFrameKind
import com.example.model.VectorGraphicKind
import com.example.model.VectorPoint
import com.example.model.VectorShapeKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure mathematical vector Path generators (SVG-equivalent crisp geometry at any zoom/DPI).
 * Shapes & Frames are generated in local box coordinates `[-w/2 .. +w/2, -h/2 .. +h/2]`.
 */
object PhotoVectorPaths {

    fun buildShapePath(
        kind: VectorShapeKind,
        width: Float,
        height: Float,
        cornerRadiusRatio: Float = 0.14f
    ): Path {
        val path = Path()
        val hw = width / 2f
        val hh = height / 2f
        val rect = RectF(-hw, -hh, hw, hh)
        when (kind) {
            VectorShapeKind.SQUARE -> {
                path.addRect(rect, Path.Direction.CW)
            }
            VectorShapeKind.ROUNDED_RECT -> {
                val r = min(width, height) * cornerRadiusRatio.coerceIn(0f, 0.5f)
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            VectorShapeKind.CIRCLE -> {
                path.addOval(rect, Path.Direction.CW)
            }
            VectorShapeKind.PILL -> {
                val r = min(width, height) / 2f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            VectorShapeKind.TRIANGLE -> {
                path.moveTo(0f, -hh)
                path.lineTo(hw, hh)
                path.lineTo(-hw, hh)
                path.close()
            }
            VectorShapeKind.DIAMOND -> {
                path.moveTo(0f, -hh)
                path.lineTo(hw, 0f)
                path.lineTo(0f, hh)
                path.lineTo(-hw, 0f)
                path.close()
            }
            VectorShapeKind.PENTAGON -> {
                addRegularPolygon(path, sides = 5, rx = hw, ry = hh, startDeg = -90f)
            }
            VectorShapeKind.STAR -> {
                addStar(path, points = 5, outerRx = hw, outerRy = hh, innerRatio = 0.44f)
            }
            VectorShapeKind.HEART -> {
                buildHeartPath(path, width, height)
            }
            VectorShapeKind.BADGE -> {
                addStar(path, points = 12, outerRx = hw, outerRy = hh, innerRatio = 0.84f)
            }
        }
        return path
    }

    fun buildFramePath(
        kind: VectorFrameKind,
        width: Float,
        height: Float
    ): Path {
        val path = Path()
        val hw = width / 2f
        val hh = height / 2f
        val rect = RectF(-hw, -hh, hw, hh)
        when (kind) {
            VectorFrameKind.CIRCLE -> path.addOval(rect, Path.Direction.CW)
            VectorFrameKind.ROUNDED_CARD -> {
                val r = min(width, height) * 0.14f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            VectorFrameKind.POLAROID -> {
                val r = min(width, height) * 0.03f
                path.addRoundRect(RectF(-hw * 0.88f, -hh * 0.90f, hw * 0.88f, hh * 0.56f), r, r, Path.Direction.CW)
            }
            VectorFrameKind.ROUNDED_ARCH -> {
                path.moveTo(-hw, hh)
                path.lineTo(-hw, -hh + hw.coerceAtMost(hh * 1.1f))
                path.cubicTo(-hw, -hh * 1.02f, hw, -hh * 1.02f, hw, -hh + hw.coerceAtMost(hh * 1.1f))
                path.lineTo(hw, hh)
                path.close()
            }
            VectorFrameKind.STAR -> addStar(path, points = 5, outerRx = hw, outerRy = hh, innerRatio = 0.46f)
            VectorFrameKind.HEXAGON -> addRegularPolygon(path, sides = 6, rx = hw, ry = hh, startDeg = -90f)
            VectorFrameKind.DIAMOND -> {
                path.moveTo(0f, -hh)
                path.lineTo(hw, 0f)
                path.lineTo(0f, hh)
                path.lineTo(-hw, 0f)
                path.close()
            }
            VectorFrameKind.HEART -> buildHeartPath(path, width, height)
        }
        return path
    }

    /**
     * Normalized 100x100 vector graphic glyphs scaled crisply to `[-w/2..w/2, -h/2..h/2]`.
     */
    fun buildGraphicPath(kind: VectorGraphicKind, width: Float, height: Float): Path {
        val path = Path()
        val hw = width / 2f
        val hh = height / 2f
        fun sx(u: Float) = (u - 0.5f) * width
        fun sy(v: Float) = (v - 0.5f) * height

        when (kind) {
            VectorGraphicKind.SPARKLE -> {
                path.moveTo(0f, -hh)
                path.quadTo(hw * 0.14f, -hh * 0.14f, hw, 0f)
                path.quadTo(hw * 0.14f, hh * 0.14f, 0f, hh)
                path.quadTo(-hw * 0.14f, hh * 0.14f, -hw, 0f)
                path.quadTo(-hw * 0.14f, -hh * 0.14f, 0f, -hh)
                path.close()
            }
            VectorGraphicKind.HEART_ICON -> buildHeartPath(path, width, height)
            VectorGraphicKind.BOLT -> {
                path.moveTo(sx(0.58f), sy(0.04f))
                path.lineTo(sx(0.18f), sy(0.54f))
                path.lineTo(sx(0.48f), sy(0.54f))
                path.lineTo(sx(0.40f), sy(0.96f))
                path.lineTo(sx(0.82f), sy(0.44f))
                path.lineTo(sx(0.52f), sy(0.44f))
                path.close()
            }
            VectorGraphicKind.CROWN -> {
                path.moveTo(sx(0.08f), sy(0.82f))
                path.lineTo(sx(0.12f), sy(0.28f))
                path.lineTo(sx(0.35f), sy(0.52f))
                path.lineTo(sx(0.50f), sy(0.18f))
                path.lineTo(sx(0.65f), sy(0.52f))
                path.lineTo(sx(0.88f), sy(0.28f))
                path.lineTo(sx(0.92f), sy(0.82f))
                path.close()
            }
            VectorGraphicKind.PLAY_BADGE -> {
                path.moveTo(sx(0.26f), sy(0.15f))
                path.lineTo(sx(0.86f), sy(0.50f))
                path.lineTo(sx(0.26f), sy(0.85f))
                path.close()
            }
            VectorGraphicKind.VERIFIED -> {
                addStar(path, points = 10, outerRx = hw, outerRy = hh, innerRatio = 0.78f)
                path.fillType = Path.FillType.EVEN_ODD
                val check = Path()
                check.moveTo(sx(0.32f), sy(0.52f))
                check.lineTo(sx(0.45f), sy(0.64f))
                check.lineTo(sx(0.70f), sy(0.36f))
                check.lineTo(sx(0.75f), sy(0.41f))
                check.lineTo(sx(0.45f), sy(0.74f))
                check.lineTo(sx(0.27f), sy(0.57f))
                check.close()
                path.addPath(check)
            }
            VectorGraphicKind.FIRE -> {
                path.moveTo(sx(0.52f), sy(0.04f))
                path.cubicTo(sx(0.78f), sy(0.28f), sx(0.90f), sy(0.52f), sx(0.82f), sy(0.74f))
                path.cubicTo(sx(0.74f), sy(0.92f), sx(0.58f), sy(0.96f), sx(0.50f), sy(0.96f))
                path.cubicTo(sx(0.24f), sy(0.96f), sx(0.12f), sy(0.74f), sx(0.20f), sy(0.50f))
                path.cubicTo(sx(0.26f), sy(0.34f), sx(0.38f), sy(0.24f), sx(0.38f), sy(0.18f))
                path.cubicTo(sx(0.44f), sy(0.28f), sx(0.46f), sy(0.36f), sx(0.46f), sy(0.36f))
                path.cubicTo(sx(0.52f), sy(0.26f), sx(0.54f), sy(0.16f), sx(0.52f), sy(0.04f))
                path.close()
            }
            VectorGraphicKind.CAMERA -> {
                path.addRoundRect(RectF(sx(0.08f), sy(0.28f), sx(0.92f), sy(0.84f)), width * 0.1f, width * 0.1f, Path.Direction.CW)
                path.addRoundRect(RectF(sx(0.32f), sy(0.16f), sx(0.68f), sy(0.32f)), width * 0.05f, width * 0.05f, Path.Direction.CW)
                path.fillType = Path.FillType.EVEN_ODD
                path.addCircle(0f, sy(0.56f), min(width, height) * 0.17f, Path.Direction.CW)
            }
            VectorGraphicKind.MUSIC -> {
                path.addOval(RectF(sx(0.16f), sy(0.62f), sx(0.44f), sy(0.88f)), Path.Direction.CW)
                path.addOval(RectF(sx(0.56f), sy(0.52f), sx(0.84f), sy(0.78f)), Path.Direction.CW)
                path.addRect(RectF(sx(0.36f), sy(0.18f), sx(0.44f), sy(0.76f)), Path.Direction.CW)
                path.addRect(RectF(sx(0.76f), sy(0.08f), sx(0.84f), sy(0.66f)), Path.Direction.CW)
                path.moveTo(sx(0.36f), sy(0.18f))
                path.lineTo(sx(0.84f), sy(0.08f))
                path.lineTo(sx(0.84f), sy(0.22f))
                path.lineTo(sx(0.36f), sy(0.32f))
                path.close()
            }
            VectorGraphicKind.LOCATION -> {
                path.moveTo(sx(0.50f), sy(0.96f))
                path.cubicTo(sx(0.20f), sy(0.64f), sx(0.18f), sy(0.38f), sx(0.22f), sy(0.26f))
                path.cubicTo(sx(0.30f), sy(0.08f), sx(0.70f), sy(0.08f), sx(0.78f), sy(0.26f))
                path.cubicTo(sx(0.82f), sy(0.38f), sx(0.80f), sy(0.64f), sx(0.50f), sy(0.96f))
                path.close()
                path.fillType = Path.FillType.EVEN_ODD
                path.addCircle(0f, sy(0.36f), min(width, height) * 0.14f, Path.Direction.CW)
            }
            VectorGraphicKind.TROPHY -> {
                path.moveTo(sx(0.24f), sy(0.14f))
                path.lineTo(sx(0.76f), sy(0.14f))
                path.lineTo(sx(0.70f), sy(0.56f))
                path.quadTo(sx(0.50f), sy(0.70f), sx(0.30f), sy(0.56f))
                path.close()
                path.addRect(RectF(sx(0.44f), sy(0.62f), sx(0.56f), sy(0.80f)), Path.Direction.CW)
                path.addRoundRect(RectF(sx(0.28f), sy(0.78f), sx(0.72f), sy(0.90f)), width * 0.04f, width * 0.04f, Path.Direction.CW)
            }
            VectorGraphicKind.SPEECH_BUBBLE -> {
                path.addRoundRect(RectF(sx(0.08f), sy(0.14f), sx(0.92f), sy(0.72f)), width * 0.16f, width * 0.16f, Path.Direction.CW)
                path.moveTo(sx(0.26f), sy(0.66f))
                path.lineTo(sx(0.20f), sy(0.90f))
                path.lineTo(sx(0.46f), sy(0.68f))
                path.close()
            }
            VectorGraphicKind.RIBBON -> {
                path.moveTo(sx(0.14f), sy(0.14f))
                path.lineTo(sx(0.86f), sy(0.14f))
                path.lineTo(sx(0.74f), sy(0.50f))
                path.lineTo(sx(0.86f), sy(0.86f))
                path.lineTo(sx(0.14f), sy(0.86f))
                path.lineTo(sx(0.26f), sy(0.50f))
                path.close()
            }
            VectorGraphicKind.SUN -> {
                addStar(path, points = 12, outerRx = hw, outerRy = hh, innerRatio = 0.68f)
            }
            VectorGraphicKind.ARROW_UP_RIGHT -> {
                path.moveTo(sx(0.22f), sy(0.16f))
                path.lineTo(sx(0.84f), sy(0.16f))
                path.lineTo(sx(0.84f), sy(0.78f))
                path.lineTo(sx(0.68f), sy(0.78f))
                path.lineTo(sx(0.68f), sy(0.43f))
                path.lineTo(sx(0.24f), sy(0.87f))
                path.lineTo(sx(0.13f), sy(0.76f))
                path.lineTo(sx(0.57f), sy(0.32f))
                path.lineTo(sx(0.22f), sy(0.32f))
                path.close()
            }
            VectorGraphicKind.CHECK_CIRCLE -> {
                path.addOval(rectOr(hw, hh), Path.Direction.CW)
                path.fillType = Path.FillType.EVEN_ODD
                val c = Path()
                c.moveTo(sx(0.28f), sy(0.52f))
                c.lineTo(sx(0.43f), sy(0.66f))
                c.lineTo(sx(0.72f), sy(0.36f))
                c.lineTo(sx(0.78f), sy(0.42f))
                c.lineTo(sx(0.43f), sy(0.77f))
                c.lineTo(sx(0.22f), sy(0.58f))
                c.close()
                path.addPath(c)
            }
        }
        return path
    }

    fun buildConnectorPath(
        style: VectorConnectorStyle,
        sx: Float,
        sy: Float,
        ex: Float,
        ey: Float,
        cx: Float,
        cy: Float
    ): Path {
        val path = Path()
        path.moveTo(sx, sy)
        when (style) {
            VectorConnectorStyle.STRAIGHT -> path.lineTo(ex, ey)
            VectorConnectorStyle.ELBOW -> {
                path.lineTo(cx, sy)
                path.lineTo(cx, ey)
                path.lineTo(ex, ey)
            }
            VectorConnectorStyle.CURVED -> {
                path.quadTo(cx, cy, ex, ey)
            }
        }
        return path
    }

    /**
     * Smooth midpoint quadratic Bezier path for freehand vector pen strokes.
     */
    fun buildSmoothFreehandPath(points: List<VectorPoint>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        if (points.size == 1) {
            path.moveTo(points[0].x, points[0].y)
            path.lineTo(points[0].x + 0.5f, points[0].y + 0.5f)
            return path
        }
        path.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size - 1) {
            val midX = (points[i].x + points[i + 1].x) / 2f
            val midY = (points[i].y + points[i + 1].y) / 2f
            path.quadTo(points[i].x, points[i].y, midX, midY)
        }
        val last = points.last()
        path.lineTo(last.x, last.y)
        return path
    }

    private fun rectOr(hw: Float, hh: Float) = RectF(-hw, -hh, hw, hh)

    private fun buildHeartPath(path: Path, width: Float, height: Float) {
        fun sx(u: Float) = (u - 0.5f) * width
        fun sy(v: Float) = (v - 0.5f) * height
        path.moveTo(sx(0.50f), sy(0.88f))
        path.cubicTo(sx(0.10f), sy(0.62f), sx(0.02f), sy(0.28f), sx(0.26f), sy(0.14f))
        path.cubicTo(sx(0.38f), sy(0.08f), sx(0.48f), sy(0.18f), sx(0.50f), sy(0.26f))
        path.cubicTo(sx(0.52f), sy(0.18f), sx(0.62f), sy(0.08f), sx(0.74f), sy(0.14f))
        path.cubicTo(sx(0.98f), sy(0.28f), sx(0.90f), sy(0.62f), sx(0.50f), sy(0.88f))
        path.close()
    }

    private fun addRegularPolygon(path: Path, sides: Int, rx: Float, ry: Float, startDeg: Float) {
        for (i in 0 until sides) {
            val rad = (startDeg + i * (360f / sides)) * (PI / 180.0)
            val x = (cos(rad) * rx).toFloat()
            val y = (sin(rad) * ry).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun addStar(path: Path, points: Int, outerRx: Float, outerRy: Float, innerRatio: Float) {
        val total = points * 2
        for (i in 0 until total) {
            val rad = (-90f + i * (360f / total)) * (PI / 180.0)
            val scale = if (i % 2 == 0) 1f else innerRatio
            val x = (cos(rad) * outerRx * scale).toFloat()
            val y = (sin(rad) * outerRy * scale).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }
}
