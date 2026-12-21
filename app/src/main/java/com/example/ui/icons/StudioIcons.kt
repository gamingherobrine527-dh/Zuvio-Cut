package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 100% offline Lucide-inspired uniform vector icon library (24x24 viewport, crisp 1.75px stroke weight,
 * round caps & round joins) used consistently across every toolbar, track header, trim handle, and modal.
 */
object StudioIcons {

    private const val STROKE_W = 1.75f

    private fun lucide(
        name: String,
        strokeWidth: Float = STROKE_W,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = STROKE_W,
        pathBuilder: PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = pathBuilder
        )
    }

    private fun PathBuilder.circlePath(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx + r, cy)
        close()
    }

    private fun PathBuilder.roundRectPath(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y)
        lineTo(x + w - r, y)
        quadTo(x + w, y, x + w, y + r)
        lineTo(x + w, y + h - r)
        quadTo(x + w, y + h, x + w - r, y + h)
        lineTo(x + r, y + h)
        quadTo(x, y + h, x, y + h - r)
        lineTo(x, y + r)
        quadTo(x, y, x + r, y)
        close()
    }

    // ---- Navigation & Trim Chevrons ----

    val ChevronLeft: ImageVector by lazy {
        lucide("ChevronLeft", strokeWidth = 2.1f) {
            strokePath(2.1f) {
                moveTo(15f, 18f)
                lineTo(9f, 12f)
                lineTo(15f, 6f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        lucide("ChevronRight", strokeWidth = 2.1f) {
            strokePath(2.1f) {
                moveTo(9f, 18f)
                lineTo(15f, 12f)
                lineTo(9f, 6f)
            }
        }
    }

    val ArrowLeft: ImageVector by lazy {
        lucide("ArrowLeft") {
            strokePath {
                moveTo(19f, 12f)
                lineTo(5f, 12f)
                moveTo(12f, 19f)
                lineTo(5f, 12f)
                lineTo(12f, 5f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        lucide("Plus", strokeWidth = 2.0f) {
            strokePath(2.0f) {
                moveTo(12f, 5f)
                lineTo(12f, 19f)
                moveTo(5f, 12f)
                lineTo(19f, 12f)
            }
        }
    }

    val X: ImageVector by lazy {
        lucide("X") {
            strokePath {
                moveTo(18f, 6f)
                lineTo(6f, 18f)
                moveTo(6f, 6f)
                lineTo(18f, 18f)
            }
        }
    }

    val Check: ImageVector by lazy {
        lucide("Check") {
            strokePath {
                moveTo(20f, 6f)
                lineTo(9f, 17f)
                lineTo(4f, 12f)
            }
        }
    }

    // ---- VN-Style Track Header Icons (Type, Layers, Music, Film) ----

    val Type: ImageVector by lazy {
        lucide("Type") {
            strokePath {
                moveTo(4f, 7f)
                lineTo(4f, 4f)
                lineTo(20f, 4f)
                lineTo(20f, 7f)
                moveTo(9f, 20f)
                lineTo(15f, 20f)
                moveTo(12f, 4f)
                lineTo(12f, 20f)
            }
        }
    }

    val Layers: ImageVector by lazy {
        lucide("Layers") {
            strokePath {
                moveTo(12f, 2.5f)
                lineTo(2.5f, 7.5f)
                lineTo(12f, 12.5f)
                lineTo(21.5f, 7.5f)
                close()
                moveTo(2.5f, 12.5f)
                lineTo(12f, 17.5f)
                lineTo(21.5f, 12.5f)
                moveTo(2.5f, 16.5f)
                lineTo(12f, 21.5f)
                lineTo(21.5f, 16.5f)
            }
        }
    }

    val Music: ImageVector by lazy {
        lucide("Music") {
            strokePath {
                moveTo(9f, 18f)
                lineTo(9f, 5f)
                lineTo(21f, 3f)
                lineTo(21f, 16f)
                circlePath(6f, 18f, 3f)
                circlePath(18f, 16f, 3f)
            }
        }
    }

    val Film: ImageVector by lazy {
        lucide("Film") {
            strokePath {
                roundRectPath(2f, 2f, 20f, 20f, 2.5f)
                moveTo(7f, 2f); lineTo(7f, 22f)
                moveTo(17f, 2f); lineTo(17f, 22f)
                moveTo(2f, 12f); lineTo(22f, 12f)
                moveTo(2f, 7f); lineTo(7f, 7f)
                moveTo(2f, 17f); lineTo(7f, 17f)
                moveTo(17f, 17f); lineTo(22f, 17f)
                moveTo(17f, 7f); lineTo(22f, 7f)
            }
        }
    }

    val Eye: ImageVector by lazy {
        lucide("Eye") {
            strokePath {
                moveTo(2f, 12f)
                quadTo(12f, 3f, 22f, 12f)
                quadTo(12f, 21f, 2f, 12f)
                close()
                circlePath(12f, 12f, 3f)
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        lucide("EyeOff") {
            strokePath {
                moveTo(3f, 3f); lineTo(21f, 21f)
                moveTo(10.6f, 10.6f)
                arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = false, 13.4f, 13.4f)
                moveTo(2f, 12f)
                quadTo(6f, 7f, 12f, 7f)
                moveTo(22f, 12f)
                quadTo(18f, 17f, 12f, 17f)
            }
        }
    }

    val Volume2: ImageVector by lazy {
        lucide("Volume2") {
            strokePath {
                moveTo(11f, 5f); lineTo(6f, 9f); lineTo(2f, 9f); lineTo(2f, 15f); lineTo(6f, 15f); lineTo(11f, 19f); close()
                moveTo(15.5f, 8.5f); quadTo(18f, 12f, 15.5f, 15.5f)
                moveTo(18.5f, 5.5f); quadTo(22.5f, 12f, 18.5f, 18.5f)
            }
        }
    }

    val VolumeX: ImageVector by lazy {
        lucide("VolumeX") {
            strokePath {
                moveTo(11f, 5f); lineTo(6f, 9f); lineTo(2f, 9f); lineTo(2f, 15f); lineTo(6f, 15f); lineTo(11f, 19f); close()
                moveTo(22f, 9f); lineTo(16f, 15f)
                moveTo(16f, 9f); lineTo(22f, 15f)
            }
        }
    }

    val Maximize2: ImageVector by lazy {
        lucide("Maximize2") {
            strokePath {
                moveTo(15f, 3f); lineTo(21f, 3f); lineTo(21f, 9f)
                moveTo(9f, 21f); lineTo(3f, 21f); lineTo(3f, 15f)
                moveTo(21f, 3f); lineTo(14f, 10f)
                moveTo(3f, 21f); lineTo(10f, 14f)
            }
        }
    }

    val GripVertical: ImageVector by lazy {
        lucide("GripVertical") {
            strokePath {
                circlePath(9f, 6f, 1f)
                circlePath(9f, 12f, 1f)
                circlePath(9f, 18f, 1f)
                circlePath(15f, 6f, 1f)
                circlePath(15f, 12f, 1f)
                circlePath(15f, 18f, 1f)
            }
        }
    }

    // ---- CapCut Dock & Contextual Edit Tools ----

    val Scissors: ImageVector by lazy {
        lucide("Scissors") {
            strokePath {
                circlePath(6f, 6f, 3f)
                circlePath(6f, 18f, 3f)
                moveTo(20f, 4f); lineTo(8.12f, 15.88f)
                moveTo(14.47f, 14.48f); lineTo(20f, 20f)
                moveTo(8.12f, 8.12f); lineTo(12f, 12f)
            }
        }
    }

    val Captions: ImageVector by lazy {
        lucide("Captions") {
            strokePath {
                roundRectPath(2f, 4f, 20f, 16f, 2.5f)
                moveTo(7f, 11f); lineTo(11f, 11f)
                moveTo(14f, 11f); lineTo(17f, 11f)
                moveTo(7f, 15f); lineTo(13f, 15f)
                moveTo(16f, 15f); lineTo(17f, 15f)
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        lucide("Sparkles") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(13.8f, 8.2f)
                lineTo(19f, 10f)
                lineTo(13.8f, 11.8f)
                lineTo(12f, 17f)
                lineTo(10.2f, 11.8f)
                lineTo(5f, 10f)
                lineTo(10.2f, 8.2f)
                close()
                moveTo(19f, 15f); lineTo(19f, 20f)
                moveTo(16.5f, 17.5f); lineTo(21.5f, 17.5f)
            }
        }
    }

    val Wand2: ImageVector by lazy {
        lucide("Wand2") {
            strokePath {
                moveTo(4f, 20f); lineTo(15f, 9f)
                moveTo(13f, 7f); lineTo(17f, 11f)
                moveTo(15f, 4f); lineTo(15f, 6f)
                moveTo(19f, 8f); lineTo(21f, 8f)
                moveTo(18f, 4f); lineTo(20f, 2f)
                moveTo(19f, 13f); lineTo(20f, 15f)
            }
        }
    }

    val SlidersHorizontal: ImageVector by lazy {
        lucide("SlidersHorizontal") {
            strokePath {
                moveTo(3f, 6f); lineTo(9f, 6f); moveTo(13f, 6f); lineTo(21f, 6f)
                circlePath(11f, 6f, 2f)
                moveTo(3f, 12f); lineTo(15f, 12f); moveTo(19f, 12f); lineTo(21f, 12f)
                circlePath(17f, 12f, 2f)
                moveTo(3f, 18f); lineTo(6f, 18f); moveTo(10f, 18f); lineTo(21f, 18f)
                circlePath(8f, 18f, 2f)
            }
        }
    }

    val Filters: ImageVector by lazy {
        lucide("Filters") {
            strokePath {
                circlePath(12f, 8.5f, 4.5f)
                circlePath(8.5f, 15f, 4.5f)
                circlePath(15.5f, 15f, 4.5f)
            }
        }
    }

    val Ratio: ImageVector by lazy {
        lucide("Ratio") {
            strokePath {
                roundRectPath(2.5f, 4.5f, 19f, 15f, 2.2f)
                moveTo(7f, 9f); lineTo(7f, 12f); lineTo(10f, 12f)
                moveTo(17f, 15f); lineTo(17f, 12f); lineTo(14f, 12f)
            }
        }
    }

    val BackgroundCanvas: ImageVector by lazy {
        lucide("BackgroundCanvas") {
            strokePath {
                roundRectPath(3f, 3f, 18f, 18f, 2.5f)
                roundRectPath(7.5f, 7.5f, 9f, 9f, 1.5f)
                moveTo(3f, 8f); lineTo(6f, 3f)
                moveTo(18f, 21f); lineTo(21f, 16f)
            }
        }
    }

    val Gauge: ImageVector by lazy {
        lucide("Gauge") {
            strokePath {
                moveTo(12f, 14f); lineTo(16f, 10f)
                moveTo(3.5f, 17f)
                arcTo(9.5f, 9.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20.5f, 17f)
            }
        }
    }

    val Crop: ImageVector by lazy {
        lucide("Crop") {
            strokePath {
                moveTo(6f, 2f); lineTo(6f, 16f); quadTo(6f, 18f, 8f, 18f); lineTo(22f, 18f)
                moveTo(18f, 22f); lineTo(18f, 8f); quadTo(18f, 6f, 16f, 6f); lineTo(2f, 6f)
            }
        }
    }

    val Move: ImageVector by lazy {
        lucide("Move") {
            strokePath {
                moveTo(5f, 9f); lineTo(2f, 12f); lineTo(5f, 15f)
                moveTo(9f, 5f); lineTo(12f, 2f); lineTo(15f, 5f)
                moveTo(15f, 19f); lineTo(12f, 22f); lineTo(9f, 19f)
                moveTo(19f, 9f); lineTo(22f, 12f); lineTo(19f, 15f)
                moveTo(2f, 12f); lineTo(22f, 12f)
                moveTo(12f, 2f); lineTo(12f, 22f)
            }
        }
    }

    val MaskCircle: ImageVector by lazy {
        lucide("MaskCircle") {
            strokePath {
                roundRectPath(3f, 3f, 18f, 18f, 2.5f)
                circlePath(12f, 12f, 4.5f)
            }
        }
    }

    val Snowflake: ImageVector by lazy {
        lucide("Snowflake") {
            strokePath {
                moveTo(12f, 2f); lineTo(12f, 22f)
                moveTo(2f, 12f); lineTo(22f, 12f)
                moveTo(4.9f, 4.9f); lineTo(19.1f, 19.1f)
                moveTo(19.1f, 4.9f); lineTo(4.9f, 19.1f)
                moveTo(9f, 4f); lineTo(12f, 7f); lineTo(15f, 4f)
                moveTo(9f, 20f); lineTo(12f, 17f); lineTo(15f, 20f)
            }
        }
    }

    val RotateCcw: ImageVector by lazy {
        lucide("RotateCcw") {
            strokePath {
                moveTo(3f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = false, 6f, 5.3f)
                lineTo(3f, 8f)
                moveTo(3f, 3f); lineTo(3f, 8f); lineTo(8f, 8f)
            }
        }
    }

    val RefreshCw: ImageVector by lazy {
        lucide("RefreshCw") {
            strokePath {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = false, isPositiveArc = false, 6f, 5.3f)
                lineTo(3f, 8f)
                moveTo(3f, 3f); lineTo(3f, 8f); lineTo(8f, 8f)
                moveTo(3f, 12f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = false, isPositiveArc = false, 18f, 18.7f)
                lineTo(21f, 16f)
                moveTo(21f, 21f); lineTo(21f, 16f); lineTo(16f, 16f)
            }
        }
    }

    val Trash2: ImageVector by lazy {
        lucide("Trash2") {
            strokePath {
                moveTo(3f, 6f); lineTo(21f, 6f)
                moveTo(8f, 6f); lineTo(8f, 4f); quadTo(8f, 3f, 9f, 3f); lineTo(15f, 3f); quadTo(16f, 3f, 16f, 4f); lineTo(16f, 6f)
                moveTo(19f, 6f); lineTo(18f, 20f); quadTo(18f, 21f, 17f, 21f); lineTo(7f, 21f); quadTo(6f, 21f, 6f, 20f); lineTo(5f, 6f)
                moveTo(10f, 11f); lineTo(10f, 17f)
                moveTo(14f, 11f); lineTo(14f, 17f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        lucide("Copy") {
            strokePath {
                roundRectPath(8f, 8f, 13f, 13f, 2f)
                moveTo(5f, 15f)
                lineTo(4f, 15f)
                quadTo(3f, 15f, 3f, 14f)
                lineTo(3f, 4f)
                quadTo(3f, 3f, 4f, 3f)
                lineTo(14f, 3f)
                quadTo(15f, 3f, 15f, 4f)
                lineTo(15f, 5f)
            }
        }
    }

    val Box3D: ImageVector by lazy {
        lucide("Box3D") {
            strokePath {
                moveTo(12f, 2.5f)
                lineTo(20.5f, 7f)
                lineTo(20.5f, 17f)
                lineTo(12f, 21.5f)
                lineTo(3.5f, 17f)
                lineTo(3.5f, 7f)
                close()
                moveTo(12f, 12f); lineTo(20.5f, 7f)
                moveTo(12f, 12f); lineTo(3.5f, 7f)
                moveTo(12f, 12f); lineTo(12f, 21.5f)
            }
        }
    }

    val VideoCam: ImageVector by lazy {
        lucide("VideoCam") {
            strokePath {
                roundRectPath(2f, 6f, 13f, 12f, 2f)
                moveTo(15f, 10f); lineTo(22f, 7f); lineTo(22f, 17f); lineTo(15f, 14f); close()
            }
        }
    }

    val LayoutGrid: ImageVector by lazy {
        lucide("LayoutGrid") {
            strokePath {
                roundRectPath(3f, 3f, 7.5f, 7.5f, 1.5f)
                roundRectPath(13.5f, 3f, 7.5f, 7.5f, 1.5f)
                roundRectPath(3f, 13.5f, 7.5f, 7.5f, 1.5f)
                roundRectPath(13.5f, 13.5f, 7.5f, 7.5f, 1.5f)
            }
        }
    }

    val Brush: ImageVector by lazy {
        lucide("Brush") {
            strokePath {
                moveTo(18.5f, 3.5f); lineTo(20.5f, 5.5f); lineTo(10f, 16f); lineTo(8f, 14f); close()
                moveTo(8f, 14f); quadTo(4f, 14.5f, 3.5f, 19.5f); quadTo(8.5f, 19f, 10f, 16f)
            }
        }
    }

    val Smile: ImageVector by lazy {
        lucide("Smile") {
            strokePath {
                circlePath(12f, 12f, 9.5f)
                moveTo(8.5f, 14.5f); quadTo(12f, 18f, 15.5f, 14.5f)
                circlePath(9f, 9.5f, 0.7f)
                circlePath(15f, 9.5f, 0.7f)
            }
        }
    }

    val FrameDecor: ImageVector by lazy {
        lucide("FrameDecor") {
            strokePath {
                moveTo(22f, 6f); lineTo(2f, 6f)
                moveTo(22f, 18f); lineTo(2f, 18f)
                moveTo(6f, 2f); lineTo(6f, 22f)
                moveTo(18f, 2f); lineTo(18f, 22f)
            }
        }
    }

    val Palette: ImageVector by lazy {
        lucide("Palette") {
            strokePath {
                moveTo(12f, 2.5f)
                arcTo(9.5f, 9.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 15.5f, 20.8f)
                quadTo(17f, 20f, 16.2f, 18.2f)
                quadTo(15.5f, 16.5f, 17.5f, 16.5f)
                lineTo(19f, 16.5f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 21.5f, 14f)
                arcTo(9.5f, 9.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 12f, 2.5f)
                circlePath(7.5f, 10.5f, 0.9f)
                circlePath(11f, 7.5f, 0.9f)
                circlePath(15.5f, 8.5f, 0.9f)
            }
        }
    }

    val DropletBlur: ImageVector by lazy {
        lucide("DropletBlur") {
            strokePath {
                moveTo(12f, 2.8f)
                lineTo(17.5f, 11f)
                arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6.5f, 11f)
                close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        lucide("Lock") {
            strokePath {
                roundRectPath(4f, 11f, 16f, 10f, 2f)
                moveTo(8f, 11f); lineTo(8f, 7f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16f, 7f)
                lineTo(16f, 11f)
            }
        }
    }

    val Unlock: ImageVector by lazy {
        lucide("Unlock") {
            strokePath {
                roundRectPath(4f, 11f, 16f, 10f, 2f)
                moveTo(8f, 11f); lineTo(8f, 7f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.6f, 5.4f)
            }
        }
    }

    val Flag: ImageVector by lazy {
        lucide("Flag") {
            strokePath {
                moveTo(4f, 21f); lineTo(4f, 4f)
                moveTo(4f, 4f); lineTo(19f, 4f); lineTo(16f, 9f); lineTo(19f, 14f); lineTo(4f, 14f)
            }
        }
    }

    val EditPen: ImageVector by lazy {
        lucide("EditPen") {
            strokePath {
                moveTo(17f, 3f); lineTo(21f, 7f); lineTo(8f, 20f); lineTo(3f, 21f); lineTo(4f, 16f); close()
            }
        }
    }

    val Undo2: ImageVector by lazy {
        lucide("Undo2") {
            strokePath {
                moveTo(9f, 14f); lineTo(4f, 9f); lineTo(9f, 4f)
                moveTo(4f, 9f); lineTo(14.5f, 9f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.5f, 20f)
                lineTo(11f, 20f)
            }
        }
    }

    val Redo2: ImageVector by lazy {
        lucide("Redo2") {
            strokePath {
                moveTo(15f, 14f); lineTo(20f, 9f); lineTo(15f, 4f)
                moveTo(20f, 9f); lineTo(9.5f, 9f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 9.5f, 20f)
                lineTo(13f, 20f)
            }
        }
    }

    val Download: ImageVector by lazy {
        lucide("Download") {
            strokePath {
                moveTo(12f, 3f); lineTo(12f, 15f)
                moveTo(7f, 10f); lineTo(12f, 15f); lineTo(17f, 10f)
                moveTo(4f, 19f); lineTo(20f, 19f)
            }
        }
    }

    val Sun: ImageVector by lazy {
        lucide("Sun") {
            strokePath {
                circlePath(12f, 12f, 4f)
                moveTo(12f, 2f); lineTo(12f, 4f)
                moveTo(12f, 20f); lineTo(12f, 22f)
                moveTo(4.9f, 4.9f); lineTo(6.3f, 6.3f)
                moveTo(17.7f, 17.7f); lineTo(19.1f, 19.1f)
                moveTo(2f, 12f); lineTo(4f, 12f)
                moveTo(20f, 12f); lineTo(22f, 12f)
                moveTo(4.9f, 19.1f); lineTo(6.3f, 17.7f)
                moveTo(17.7f, 6.3f); lineTo(19.1f, 4.9f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        lucide("Moon") {
            strokePath {
                moveTo(20.5f, 14.5f)
                arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.5f, 3.5f)
                arcTo(7f, 7f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20.5f, 14.5f)
                close()
            }
        }
    }

    val UserCutout: ImageVector by lazy {
        lucide("UserCutout") {
            strokePath {
                circlePath(12f, 8f, 3.5f)
                moveTo(5f, 20f)
                quadTo(5f, 14.5f, 12f, 14.5f)
                quadTo(19f, 14.5f, 19f, 20f)
                moveTo(19f, 4f); lineTo(21f, 4f); lineTo(21f, 6f)
                moveTo(5f, 4f); lineTo(3f, 4f); lineTo(3f, 6f)
            }
        }
    }

    val OpacityDrop: ImageVector by lazy {
        lucide("OpacityDrop") {
            strokePath {
                circlePath(12f, 12f, 8.5f)
                moveTo(12f, 3.5f); lineTo(12f, 20.5f)
                moveTo(12f, 8f); lineTo(18.5f, 8f)
                moveTo(12f, 12f); lineTo(20f, 12f)
                moveTo(12f, 16f); lineTo(18.5f, 16f)
            }
        }
    }

    val FlipH: ImageVector by lazy {
        lucide("FlipH") {
            strokePath {
                moveTo(12f, 3f); lineTo(12f, 21f)
                moveTo(8f, 6f); lineTo(3f, 18f); lineTo(8f, 18f); close()
                moveTo(16f, 6f); lineTo(21f, 18f); lineTo(16f, 18f); close()
            }
        }
    }

    val FolderComp: ImageVector by lazy {
        lucide("FolderComp") {
            strokePath {
                moveTo(3f, 6f)
                quadTo(3f, 4.5f, 4.5f, 4.5f)
                lineTo(9.5f, 4.5f)
                lineTo(11.5f, 7f)
                lineTo(19.5f, 7f)
                quadTo(21f, 7f, 21f, 8.5f)
                lineTo(21f, 18f)
                quadTo(21f, 19.5f, 19.5f, 19.5f)
                lineTo(4.5f, 19.5f)
                quadTo(3f, 19.5f, 3f, 18f)
                close()
            }
        }
    }

    val CurveWave: ImageVector by lazy {
        lucide("CurveWave") {
            strokePath {
                moveTo(3f, 19f)
                curveTo(9f, 19f, 10f, 5f, 21f, 5f)
                circlePath(3f, 19f, 1.5f)
                circlePath(21f, 5f, 1.5f)
            }
        }
    }

    val ZoomIn: ImageVector by lazy {
        lucide("ZoomIn") {
            strokePath {
                circlePath(11f, 11f, 7f)
                moveTo(21f, 21f)
                lineTo(16.65f, 16.65f)
                moveTo(11f, 8f)
                lineTo(11f, 14f)
                moveTo(8f, 11f)
                lineTo(14f, 11f)
            }
        }
    }

    val TransitionCut: ImageVector by lazy {
        lucide("TransitionCut", strokeWidth = 1.9f) {
            strokePath(1.9f) {
                // Opposing hourglass/bowtie transition seam glyph
                moveTo(4f, 6f)
                lineTo(10.5f, 12f)
                lineTo(4f, 18f)
                close()
                moveTo(20f, 6f)
                lineTo(13.5f, 12f)
                lineTo(20f, 18f)
                close()
            }
        }
    }

    val Ban: ImageVector by lazy {
        lucide("Ban", strokeWidth = 1.9f) {
            strokePath(1.9f) {
                circlePath(12f, 12f, 8.5f)
                moveTo(6.2f, 6.2f)
                lineTo(17.8f, 17.8f)
            }
        }
    }

    val BreakSlice: ImageVector by lazy {
        lucide("BreakSlice", strokeWidth = 2.0f) {
            strokePath(2.0f) {
                // Crisp cross-mark ✕ with top & bottom slice ticks
                moveTo(12f, 2.5f)
                lineTo(12f, 5.5f)
                moveTo(12f, 18.5f)
                lineTo(12f, 21.5f)
                moveTo(7.5f, 7.5f)
                lineTo(16.5f, 16.5f)
                moveTo(16.5f, 7.5f)
                lineTo(7.5f, 16.5f)
            }
        }
    }
}
