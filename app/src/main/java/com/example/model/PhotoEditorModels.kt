package com.example.model

import com.squareup.moshi.JsonClass
import java.util.UUID

/**
 * Standard Canva-style blank page presets for the Vector Photo & Thumbnail Editor.
 */
enum class PhotoCanvasPreset(
    val label: String,
    val subtitle: String,
    val widthPx: Int,
    val heightPx: Int,
    val ratioLabel: String
) {
    YOUTUBE_THUMBNAIL("YouTube Thumbnail", "1280 × 720 px", 1280, 720, "16:9"),
    INSTAGRAM_PORTRAIT("Instagram Post", "1080 × 1350 px", 1080, 1350, "4:5"),
    INSTAGRAM_SQUARE("Instagram / Logo", "1080 × 1080 px", 1080, 1080, "1:1"),
    STORY_REEL("Story / Reel / Status", "1080 × 1920 px", 1080, 1920, "9:16"),
    FLYER_STANDARD("Flyer (Standard)", "816 × 1056 px", 816, 1056, "8.5×11"),
    A4_PAGE("A4 Page / Poster", "2480 × 3508 px", 2480, 3508, "A4"),
    POSTER_VERTICAL("Poster (Vertical)", "1587 × 2245 px", 1587, 2245, "A2"),
    SLIDE_4_3("Classic Slide (4:3)", "1600 × 1200 px", 1600, 1200, "4:3"),
    SLIDE_16_9("Widescreen Slide", "1920 × 1080 px", 1920, 1080, "16:9"),
    YOUTUBE_BANNER("YouTube Banner", "2560 × 1440 px", 2560, 1440, "16:9"),
    SOCIAL_BANNER("FB / Blog Banner", "1200 × 630 px", 1200, 630, "1.91:1")
}

enum class PhotoFillType {
    SOLID,
    LINEAR_GRADIENT,
    RADIAL_GRADIENT
}

@JsonClass(generateAdapter = true)
data class VectorFillConfig(
    val type: PhotoFillType = PhotoFillType.SOLID,
    val solidColorArgb: Long = 0xFFFFFFFFL,
    val gradientStopsArgb: List<Long> = listOf(0xFF6366F1L, 0xFFEC4899L),
    val gradientAngleDeg: Float = 135f
)

enum class PhotoBackgroundKind {
    COLOR,
    IMAGE
}

@JsonClass(generateAdapter = true)
data class PhotoBackgroundConfig(
    val kind: PhotoBackgroundKind = PhotoBackgroundKind.COLOR,
    val fill: VectorFillConfig = VectorFillConfig(PhotoFillType.SOLID, 0xFFFFFFFFL),
    val imagePath: String? = null,
    val transparentOnExport: Boolean = false
)

enum class VectorLayerKind {
    TEXT,
    SHAPE,
    LINE_CONNECTOR,
    FREEHAND,
    GRAPHIC,
    IMAGE,
    FRAME
}

enum class PhotoTextRole(val defaultText: String, val label: String, val defaultSizeFactor: Float, val defaultBold: Boolean) {
    HEADING("Here is your heading", "Add a heading", 0.068f, true),
    SUBHEADING("Here is your subheading", "Add a subheading", 0.042f, true),
    BODY("Write your body here", "Add a little bit of body text", 0.028f, false),
    BOX("Write your phrase here", "Add a text box", 0.036f, false)
}

enum class PhotoTextAlign { LEFT, CENTER, RIGHT }
enum class PhotoTextListStyle { NONE, BULLET, NUMBERED }

enum class VectorShapeKind(val label: String) {
    SQUARE("Square"),
    ROUNDED_RECT("Rounded"),
    CIRCLE("Circle"),
    TRIANGLE("Triangle"),
    DIAMOND("Diamond"),
    PENTAGON("Pentagon"),
    STAR("Star"),
    HEART("Heart"),
    PILL("Pill"),
    BADGE("Badge")
}

enum class VectorConnectorStyle(val label: String) {
    STRAIGHT("Straight"),
    ELBOW("Elbow"),
    CURVED("Curved")
}

enum class VectorFrameKind(val label: String) {
    CIRCLE("Circle"),
    ROUNDED_ARCH("Arch"),
    STAR("Star"),
    HEART("Heart"),
    POLAROID("Polaroid"),
    HEXAGON("Hexagon"),
    DIAMOND("Diamond"),
    ROUNDED_CARD("Card")
}

enum class VectorGraphicKind(val label: String) {
    PLAY_BADGE("Play"),
    SPARKLE("Sparkle"),
    HEART_ICON("Heart"),
    BOLT("Bolt"),
    CROWN("Crown"),
    VERIFIED("Verified"),
    FIRE("Flame"),
    CAMERA("Camera"),
    MUSIC("Music"),
    LOCATION("Pin"),
    TROPHY("Trophy"),
    SPEECH_BUBBLE("Speech"),
    RIBBON("Ribbon"),
    SUN("Sun"),
    ARROW_UP_RIGHT("Arrow"),
    CHECK_CIRCLE("Check")
}

@JsonClass(generateAdapter = true)
data class VectorPoint(
    val x: Float,
    val y: Float
)

/**
 * Unified, Moshi-friendly vector layer record representing any Canva-style object
 * in document pixel space (`0..widthPx`, `0..heightPx`).
 * Bottom-to-top list order = Z-index (last item renders on top).
 */
@JsonClass(generateAdapter = true)
data class VectorLayer(
    val id: String = "lyr_${UUID.randomUUID().toString().take(8)}",
    val kind: VectorLayerKind,
    val name: String,
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val flipH: Boolean = false,
    val flipV: Boolean = false,

    // Text properties
    val textRole: PhotoTextRole = PhotoTextRole.BOX,
    val text: String = "",
    val fontId: String = "hanken_grotesk",
    val fontSizePx: Float = 42f,
    val textFill: VectorFillConfig = VectorFillConfig(PhotoFillType.SOLID, 0xFF111827L),
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val uppercase: Boolean = false,
    val textAlign: PhotoTextAlign = PhotoTextAlign.CENTER,
    val listStyle: PhotoTextListStyle = PhotoTextListStyle.NONE,
    val letterSpacingEm: Float = 0f,
    val lineHeightMult: Float = 1.18f,

    // Shape / Graphic / Frame styling
    val shapeKind: VectorShapeKind = VectorShapeKind.ROUNDED_RECT,
    val frameKind: VectorFrameKind = VectorFrameKind.CIRCLE,
    val graphicKind: VectorGraphicKind = VectorGraphicKind.SPARKLE,
    val fill: VectorFillConfig = VectorFillConfig(PhotoFillType.SOLID, 0xFF8B5CF6L),
    val strokeColorArgb: Long = 0x00000000L,
    val strokeWidthPx: Float = 0f,
    val cornerRadiusRatio: Float = 0.14f,

    // Line / Connector properties (in document pixel space)
    val connectorStyle: VectorConnectorStyle = VectorConnectorStyle.STRAIGHT,
    val startX: Float = 0f,
    val startY: Float = 0f,
    val endX: Float = 0f,
    val endY: Float = 0f,
    val controlX: Float = 0f,
    val controlY: Float = 0f,
    val arrowStart: Boolean = false,
    val arrowEnd: Boolean = false,
    val dashed: Boolean = false,

    // Freehand Bezier vector stroke (normalized relative to document pixel space)
    val freehandPoints: List<VectorPoint> = emptyList(),

    // Image / Cutout / Frame slotted photo
    val imagePath: String? = null,
    val cutoutImagePath: String? = null,
    val cutoutEnabled: Boolean = false,
    val imageZoom: Float = 1f,
    val imagePanX: Float = 0f,
    val imagePanY: Float = 0f
)

@JsonClass(generateAdapter = true)
data class PhotoDesignDocument(
    val widthPx: Int = 1080,
    val heightPx: Int = 1080,
    val presetLabel: String = "Instagram / Logo",
    val background: PhotoBackgroundConfig = PhotoBackgroundConfig(),
    val layers: List<VectorLayer> = emptyList(),
    val recentlyUsedElementIds: List<String> = emptyList(),
    val activePaletteId: String? = null,
    val activeFontSetId: String? = null
)

enum class PhotoDockTab(val label: String) {
    STYLES("Styles"),
    ELEMENTS("Elements"),
    TEXT("Text"),
    GALLERY("Gallery"),
    TOOLS("Tools"),
    BACKGROUND("Background"),
    LAYERS("Layers")
}

enum class PhotoToolMode(val label: String) {
    SELECT("Select"),
    FREEHAND_PEN("Pen"),
    QUICK_SHAPE("Shapes"),
    CONNECTOR("Lines")
}

enum class PhotoExportFormat(val label: String, val extension: String) {
    PNG("PNG", "png"),
    JPG("JPG", "jpg")
}
