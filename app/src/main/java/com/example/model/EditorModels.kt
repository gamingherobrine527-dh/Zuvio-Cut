package com.example.model

import com.squareup.moshi.JsonClass

enum class ProjectStatus(val label: String) {
    DRAFT("Draft"),
    COMPLETED("Completed")
}

enum class ProjectFilter(val label: String) {
    ALL("All"),
    VIDEO("Video"),
    PHOTO("Photo"),
    DRAFTS("Drafts"),
    COMPLETED("Completed")
}

enum class AspectRatioPreset(val label: String, val ratio: Float) {
    ORIGINAL("Original", 9f / 16f),
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_1_1("1:1", 1f),
    RATIO_4_5("4:5", 4f / 5f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_3_4("3:4", 3f / 4f),
    RATIO_2_1("2:1", 2f),
    RATIO_2_35_1("2.35:1", 2.35f)
}

enum class TrackType(val defaultTitle: String) {
    VIDEO("Video"),
    OVERLAY("Overlay"),
    TEXT("Text"),
    AUDIO("Audio")
}

enum class AudioStemRole(val shortLabel: String, val layerTitle: String, val accentHex: Long) {
    VOCALS("Vocals", "Layer 1: Vocals", 0xFF4A8FD2L),
    BEATS("Beats", "Layer 2: Beats", 0xFFE86FA5L),
    BASS_808("Bass/808", "Layer 3: Bass/808s", 0xFF8B5CF6L),
    SFX("SFX", "Layer 4: SFX", 0xFF14B8A6L)
}

enum class MediaSourceType {
    DEMO_SCENE,
    DEVICE_VIDEO,
    DEVICE_IMAGE,
    DEVICE_AUDIO,
    DEMO_AUDIO,
    FREEZE_IMAGE,
    TEXT_ONLY,
    DRAW_OVERLAY,
    ANIMATED_STICKER,
    MOTION_OVERLAY,
    AI_AVATAR,
    ANIMATED_FRAME,
    COMPOUND_CLIP,
    MAGNIFIER,
    SPACE_ELEMENT,
    EFFECT_ADJUSTMENT,
    SVG_ELEMENT
}

enum class SpaceShapeKind(val label: String) {
    RECTANGLE("Rectangle"),
    SQUARE("Square"),
    TRIANGLE("Triangle"),
    CIRCLE("Circle"),
    SPLIT_HORIZONTAL("Split Horizontal"),
    SPLIT_VERTICAL("Split Vertical"),
    ARCH("Arch Frame"),
    DIAMOND("Diamond"),
    FILM_STRIP("Film Frame"),
    HEXAGON("Hexagon")
}

enum class SpaceMatteMode(val label: String, val fillArgb: Long) {
    GREEN_SCREEN("Green Screen", 0xFF00FF00L),
    BLACK_MATTE("Black Matte", 0xFF000000L),
    WHITE_MATTE("White Matte", 0xFFFFFFFFL)
}

@JsonClass(generateAdapter = true)
data class SpaceElementConfig(
    val shapeKind: SpaceShapeKind = SpaceShapeKind.RECTANGLE,
    val matteMode: SpaceMatteMode = SpaceMatteMode.GREEN_SCREEN,
    val widthScale: Float = 0.62f,
    val heightScale: Float = 0.42f,
    val cornerRadiusFraction: Float = 0.08f,
    val borderWidthPx: Float = 0f,
    val borderColorArgb: Long = 0xFFFFFFFFL,
    val invertedCutout: Boolean = false,
    val label: String = "Green Screen Rect"
)

enum class BlendModeOption(val label: String) {
    NORMAL("Normal"),
    SCREEN("Screen"),
    MULTIPLY("Multiply")
}

enum class AnimatedStickerType(val label: String, val category: String, val accentHex: Long) {
    FIRE_HOT("Trending Fire", "Hot", 0xFFFF6B35L),
    VIRAL_BADGE("Viral 100%", "Hot", 0xFFE86FA5L),
    CROWN_GLOW("VIP Crown", "Hot", 0xFFF59E0BL),
    HEART_POP("Heart Burst", "Emoji", 0xFFEC4899L),
    LAUGH_BURST("LOL Spark", "Emoji", 0xFFFBBF24L),
    SPARKLE_STAR("Magic Stars", "Emoji", 0xFF60A5FAL),
    ARROW_BOUNCE("Neon Arrow", "Arrows", 0xFF38BDF8L),
    ARROW_CURVED("Swipe Pointer", "Arrows", 0xFFA855F7L),
    AUDIO_WAVEFORM("Pulse Waveform", "Audio Waveforms", 0xFF14B8A6L),
    EQ_BARS("Beat Equalizer", "Audio Waveforms", 0xFF4A8FD2L)
}

enum class MotionOverlayPreset(
    val label: String,
    val defaultBlend: BlendModeOption,
    val accentHex: Long,
    val subtitle: String
) {
    LIGHT_LEAK_WARM("Warm Light Leak", BlendModeOption.SCREEN, 0xFFFF8A4CL, "Cinematic golden lens flare"),
    BOKEH_DREAM("Sakura Bokeh", BlendModeOption.SCREEN, 0xFFF472B6L, "Floating glowing orbs"),
    FILM_DUST_RETRO("35mm Film Dust", BlendModeOption.SCREEN, 0xFFE2E8F0L, "Vintage grain & scratches"),
    VHS_SCANLINES("VHS Scanlines", BlendModeOption.SCREEN, 0xFF38BDF8L, "Retro CRT tracking lines"),
    NEON_CYBER_GRID("Neon Prism Rays", BlendModeOption.SCREEN, 0xFFA855F7L, "Diagonal cyber light beams"),
    INK_PAPER_MULTIPLY("Film Matte Paper", BlendModeOption.MULTIPLY, 0xFF94A3B8L, "Organic paper shadow wash"),
    VINTAGE_FRAME_MULTIPLY("Shadow Vignette", BlendModeOption.MULTIPLY, 0xFF475569L, "Moody dark border burn")
}

enum class DemoSceneId(val displayName: String) {
    SUNSET_PORTRAIT("Sunset Sky Portrait"),
    STUDIO_MASCOT("Mascot Cutout Overlay"),
    NEON_WAVE("Neon Beat Backdrop"),
    DREAMY_PASTEL("Pastel Horizon"),
    FEATURE_TOUR_S1_STUDIO("Scene 1: Multi-Layer Studio"),
    FEATURE_TOUR_S2_DEPTH("Scene 2: 3D Depth Stage"),
    FEATURE_TOUR_S3_WALL("Scene 3: Architectural Brick Wall"),
    FEATURE_TOUR_S4_FINALE("Scene 4: 4K Creator Showcase")
}

enum class ProceduralSfxType(val label: String) {
    WHOOSH_POP("Whoosh + Pop"),
    BASS_RISER("Bass Riser"),
    SHUTTER_GLITCH("Shutter / Glitch"),
    SPARKLE_CHIME("Sparkle Chime"),
    LOFI_GROOVE("Lo-Fi Groove")
}

enum class AnimatedFrameShape(val label: String) {
    CIRCLE("Circle"),
    SQUARE("Square"),
    ROUNDED_SQUARE("Rounded"),
    RECT("9:16 / 16:9")
}

enum class MagnifierLensShape(val label: String) {
    CIRCLE("Circle"),
    SQUARE("Square"),
    ROUNDED_SQUARE("Rounded");

    fun toFrameShape(): AnimatedFrameShape = when (this) {
        CIRCLE -> AnimatedFrameShape.CIRCLE
        SQUARE -> AnimatedFrameShape.SQUARE
        ROUNDED_SQUARE -> AnimatedFrameShape.ROUNDED_SQUARE
    }
}

@JsonClass(generateAdapter = true)
data class MagnifierConfig(
    val zoomFactor: Float = 2.0f,
    val lensSizeFraction: Float = 0.30f,
    val lensShape: MagnifierLensShape = MagnifierLensShape.CIRCLE,
    val showGlassHighlight: Boolean = true,
    val borderColorHex: Long = 0xFFFFFFFFL,
    val frame: AnimatedFrameConfig? = null
)

enum class AnimatedFrameStyle(
    val id: String,
    val label: String,
    val category: String,
    val subtitle: String,
    val priceTag: String,
    val variantNames: List<String>,
    val variantSwatches: List<Long>
) {
    ANIMAL_EARS_TAIL(
        id = "frame_animal_ears",
        label = "Animal Ears & Tail",
        category = "Creatures",
        subtitle = "Raccoon, Cat, Tiger & Bunny ears + swishing tail",
        priceTag = "",
        variantNames = listOf("Raccoon", "Sakura Cat", "Bengal Tiger", "Snow Bunny"),
        variantSwatches = listOf(0xFF64748BL, 0xFFF472B6L, 0xFFF97316L, 0xFFF8FAFC)
    ),
    FALLEN_ANGEL_WINGS(
        id = "frame_fallen_angel",
        label = "Fallen Angel Wings",
        category = "Dark Fantasy",
        subtitle = "Animated flapping feathered wings on left & right",
        priceTag = "",
        variantNames = listOf("Obsidian Violet", "Seraph White", "Rose Dusk"),
        variantSwatches = listOf(0xFF8B5CF6L, 0xFFF8FAFC, 0xFFEC4899L)
    ),
    DEMON_HORNS_NOIR(
        id = "frame_demon_horns",
        label = "Demon Horns & Noir Aura",
        category = "Dark Fantasy",
        subtitle = "Sculpted crimson horns & pulsing dark smoke aura",
        priceTag = "",
        variantNames = listOf("Crimson Noir", "Amethyst Flame", "Inferno Gold"),
        variantSwatches = listOf(0xFFEF4444L, 0xFFA855F7L, 0xFFF59E0BL)
    ),
    WILL_O_WISP(
        id = "frame_will_o_wisp",
        label = "Will-o'-the-Wisp",
        category = "Ethereal",
        subtitle = "Orbiting spirit orbs with glowing trails",
        priceTag = "",
        variantNames = listOf("Spirit Cyan", "Astral Violet", "Jade Lantern"),
        variantSwatches = listOf(0xFF38BDF8L, 0xFFC084FCL, 0xFF10B981L)
    ),
    RAINBOW_PEARLS(
        id = "frame_rainbow_pearls",
        label = "Rainbow Pearls & Shimmer",
        category = "Ethereal",
        subtitle = "Iridescent beaded border with prism haze",
        priceTag = "",
        variantNames = listOf("Prism Pearl", "Rose Opal", "Glacier Mist"),
        variantSwatches = listOf(0xFF60A5FAL, 0xFFF9A8D4L, 0xFF67E8F9L)
    ),
    WEB_CORNER_FRAME(
        id = "frame_web_corner",
        label = "Web Corner Frame",
        category = "Dark Fantasy",
        subtitle = "Intricate swaying corner webs & dew sparkles",
        priceTag = "",
        variantNames = listOf("Silver Silk", "Scarlet Web", "Cyber Neon"),
        variantSwatches = listOf(0xFFE2E8F0L, 0xFFF43F5EL, 0xFF22D3EEL)
    ),
    COMIC_POP_MARKS(
        id = "frame_comic_pop",
        label = "Comic Pop & Anger Marks",
        category = "Pop & Editorial",
        subtitle = "Pulsing manga pop bursts & kinetic accents",
        priceTag = "",
        variantNames = listOf("Manga Red", "Arcade Gold", "Pop Magenta"),
        variantSwatches = listOf(0xFFEF4444L, 0xFFFACC15L, 0xFFEC4899L)
    )
}

@JsonClass(generateAdapter = true)
data class AnimatedFrameConfig(
    val style: AnimatedFrameStyle = AnimatedFrameStyle.RAINBOW_PEARLS,
    val colorVariantIndex: Int = 0,
    val shape: AnimatedFrameShape = AnimatedFrameShape.RECT,
    val animationSpeed: Float = 1.0f
)

enum class WallBlendMode(val label: String, val shortLabel: String) {
    SOLID_DECAL("Solid Decal", "Solid"),
    WALL_PAINT_MULTIPLY("Wall Paint Multiply", "Multiply"),
    STONE_BRICK_OVERLAY("Stone/Brick Overlay", "Overlay"),
    SOFT_LIGHT("Soft Light", "Soft Light")
}

@JsonClass(generateAdapter = true)
data class Text3DPerspectiveConfig(
    val enabled: Boolean = false,
    val tiltXDeg: Float = 0f,            // -75..75
    val turnYDeg: Float = 0f,            // -75..75
    val spinZDeg: Float = 0f,            // -180..180
    val perspectiveDistance: Float = 0.55f, // 0.15..1.0
    val extrusionDepth: Float = 0f,      // 0..28
    val customPinMode: Boolean = false,
    val pinTlX: Float = 0f,              // Normalized delta relative to text box width/height
    val pinTlY: Float = 0f,
    val pinTrX: Float = 0f,
    val pinTrY: Float = 0f,
    val pinBlX: Float = 0f,
    val pinBlY: Float = 0f,
    val pinBrX: Float = 0f,
    val pinBrY: Float = 0f,
    val cornerFoldEnabled: Boolean = false,
    val cornerFoldHinge: Float = 0.5f,   // 0..1 vertical fold line
    val cornerFoldAngleDeg: Float = 30f, // -60..60
    val surfaceBlendMode: WallBlendMode = WallBlendMode.SOLID_DECAL,
    val surfaceBlendStrength: Float = 0f // 0..1
)

enum class CollagePrintEffectType(val label: String, val subtitle: String, val accentHex: Long) {
    NONE("None", "Clean frame", 0xFF64748BL),
    BEN_DAY_HALFTONE("Ben-Day Halftone", "Retro comic print dot matrix", 0xFFEC4899L),
    ROTATING_SUNBURST("Sunburst Rays", "Animated rotating pop beams", 0xFFF59E0BL),
    CANDY_STRIPE("Candy-Stripe", "Vintage diagonal stripe wash", 0xFF38BDF8L),
    FILM_16MM_SCRATCHES("16mm Film & Dust", "Scratches, hair & gate flicker", 0xFFE2E8F0L)
}

enum class CollageMaskShape(val label: String) {
    NONE("No Mask"),
    TORN_PAPER("Torn Paper"),
    PIXEL_HEART("Pixel-Heart"),
    ORNATE_GOLD_FRAME("Ornate Gold")
}

@JsonClass(generateAdapter = true)
data class CollagePrintConfig(
    val effect: CollagePrintEffectType = CollagePrintEffectType.NONE,
    val intensity: Float = 0.72f,
    val speed: Float = 1.0f,
    val maskShape: CollageMaskShape = CollageMaskShape.NONE
)

@JsonClass(generateAdapter = true)
data class CameraKeyframe(
    val timestampMs: Long,
    val panX: Float = 0f,        // -0.45..0.45
    val panY: Float = 0f,        // -0.45..0.45
    val zoomZ: Float = 0f,       // -400..500 (dolly in/out)
    val tiltDeg: Float = 0f,     // -25..25
    val dofBlur: Float = 0f,     // 0..1
    val easingToNext: EasingCurveType = EasingCurveType.EASE_IN_OUT
)

@JsonClass(generateAdapter = true)
data class CameraTrackConfig(
    val enabled: Boolean = false,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val zoomZ: Float = 0f,
    val tiltDeg: Float = 0f,
    val dofBlur: Float = 0f,
    val keyframes: List<CameraKeyframe> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CompoundClipData(
    val nestedTracks: List<TimelineTrack> = emptyList(),
    val layerCount: Int = 0
)

enum class TextFontPreset(val label: String) {
    SYSTEM("System"),
    INTER("Inter Bold"),
    MONTSERRAT("Montserrat 900"),
    BEBAS_NEUE("Bebas Neue"),
    ANTON("Anton Bold"),
    POPPINS("Poppins 800"),
    OSWALD("Oswald"),
    SYNE("Syne 800"),
    OUTFIT_BOLD("Outfit Bold"),
    PLAYFAIR_DISPLAY("Playfair Serif"),
    GREAT_VIBES("Great Vibes"),
    PACIFICO("Pacifico"),
    BALOO_2("Baloo 2"),
    JETBRAINS_MONO("Mono Studio"),
    NOTO_DEVANAGARI("Noto Devanagari")
}

enum class TextBackgroundMode(val label: String) {
    NONE("None"),
    ROUNDED_BOX("Rounded Box"),
    HUGGED_LINE("Hugged Line")
}

enum class AccountMode(val label: String) {
    GUEST("Guest Mode (Local Storage)"),
    CREATOR("Creator Account Sign-In")
}

enum class DrawPenStyle(val label: String) {
    BASIC("Basic"),
    AIRBRUSH("Airbrush"),
    NEON_GLOW("Neon Glow"),
    DASHED("Dashed")
}

enum class ClipAnimationStyle(val label: String) {
    NONE("None"),
    FADE("Fade"),
    QUANTUM_SHAKE("Quantum Shake"),
    ZOOM_POP("Zoom Pop"),
    FLIP_3D("3D Flip"),
    SLIDE_UP("Slide Up"),
    VHS_GLITCH("VHS Glitch"),
    BASS_PULSE("Bass Pulse")
}

enum class EasingCurveType(val label: String, val shortLabel: String) {
    LINEAR("Linear", "Linear"),
    EASE_IN("Ease In", "Ease In"),
    EASE_OUT("Ease Out", "Ease Out"),
    EASE_IN_OUT("Ease In-Out", "In-Out"),
    SMOOTH_BOUNCE("Smooth Bounce", "Bounce")
}

enum class TextTextureStyle(val label: String) {
    SOLID("Solid"),
    LIQUID_GOLD_FOIL("Gold Foil"),
    BRUSHED_CHROME("Chrome"),
    DISTRESSED_GRUNGE("Grunge"),
    RETRO_PAPER_GRAIN("Retro Paper"),
    HOLOGRAPHIC_GLASS("Holo Glass"),
    GLITTER_SPARKLE("Glitter"),
    MATTE_COMIC_INK("Comic Ink")
}

enum class TextAnimationStyle(val label: String) {
    NONE("None"),
    KARAOKE_PILL("Karaoke Pill"),
    SPRING_POP_IN("Spring Pop"),
    ELASTIC_BOUNCE("Elastic Bounce"),
    WAVE_RIPPLE("Wave Ripple"),
    TYPEWRITER_CURSOR("Typewriter"),
    GLITCH_FLICKER("Glitch Flicker"),
    SLIDE_UP_BLUR("Slide-Up Blur"),
    EXTRUDE_3D_POP("3D Extrude")
}

enum class ActiveWordStyle(val key: String, val label: String) {
    COLOR_POP("color_pop", "Color Pop"),
    PILL_BOX("pill_box", "Pill Box"),
    NEON_GLOW("neon_glow", "Neon Glow"),
    SCRIPT_CONTRAST("script_contrast", "Script Contrast"),
    SCALE_POP("scale_pop", "Scale Pop"),
    SCRIBBLE_RING("scribble_ring", "Scribble Ring"),
    UNDERLINE("underline", "Underline"),
    RANSOM_TILE("ransom_tile", "Ransom Tile"),
    TORN_PAPER("torn_paper", "Torn Paper"),
    STICKER_STACK("sticker_stack", "Sticker Stack");

    companion object {
        fun fromKey(raw: String?): ActiveWordStyle {
            val clean = raw?.trim()?.lowercase()?.replace("-", "_") ?: return PILL_BOX
            return entries.firstOrNull { it.key == clean || it.name.lowercase() == clean } ?: PILL_BOX
        }
    }
}

enum class SubjectCutoutLayer(val key: String, val label: String) {
    NONE("none", "Full Frame"),
    OUTLINE_EDGE("outline_edge", "Silhouette Aura"),
    BEHIND_SUBJECT("behind_subject", "Behind Subject"),
    SUBJECT_ONLY("subject_only", "Subject Only");

    companion object {
        fun fromKey(raw: String?): SubjectCutoutLayer {
            val clean = raw?.trim()?.lowercase()?.replace("-", "_") ?: return NONE
            return entries.firstOrNull { it.key == clean || it.name.lowercase() == clean } ?: NONE
        }
    }
}

enum class AnimatePlacementMode(val label: String) {
    BOTH("Both"),
    ON_ENTER("On enter"),
    ON_EXIT("On exit"),
    WHOLE_CLIP("Whole clip")
}

enum class MotionDirection(val label: String, val symbol: String) {
    UP("Up", "↑"),
    DOWN("Down", "↓")
}

@JsonClass(generateAdapter = true)
data class AppliedEffectConfig(
    val effectId: String,
    val name: String,
    val hubKind: String = "video", // video, body, photo, ai
    val category: String = "Trending",
    val animKind: String = "zoomPulse",
    val accentColorArgb: Long = 0xFFE11D48L,
    val secondaryColorArgb: Long = 0xFF22D3EEL,
    val canvasFilter: String = "",
    val intensity: Float = 0.78f,
    val requiresSubjectCutout: Boolean = false,
    val cutoutLayer: SubjectCutoutLayer = SubjectCutoutLayer.NONE,
    val sourceExtensionName: String? = null,
    val engine: String = "",
    val fxType: String = "",
    val durationMs: Long = 1800L,
    val requiresHuman: Boolean = false,
    val paramsJson: String = "",
    val animateMode: AnimatePlacementMode = AnimatePlacementMode.BOTH,
    val direction: MotionDirection = MotionDirection.UP
)

enum class LightEffectType(
    val label: String,
    val subtitle: String,
    val accentHex: Long
) {
    NONE("None", "Original lighting", 0xFF64748BL),
    GOLDEN_SUNLIGHT_RAYS("Golden Sunlight", "Warm directional sunbeams", 0xFFFFB703L),
    SUNSET_LENS_FLARE("Sunset Lens Flare", "Warm bokeh & diagonal streaks", 0xFFFB8500L),
    DREAMY_HALATION("Dreamy Halation", "Soft warm highlight bloom", 0xFFF97316L),
    FILM_LIGHT_LEAK_1("Film Light Leak 1", "Amber analog edge sweep", 0xFFFF6B35L),
    FILM_LIGHT_LEAK_2("Film Light Leak 2", "Rose-amber cinema leak", 0xFFEC4899L)
}

@JsonClass(generateAdapter = true)
data class LightEffectConfig(
    val type: LightEffectType = LightEffectType.NONE,
    val intensity: Float = 0.68f, // 0f..1f
    val angleDeg: Float = 28f,    // -60f..60f
    val warmth: Float = 0.65f     // 0f..1f
)

@JsonClass(generateAdapter = true)
data class ClipKeyframe(
    val timestampMs: Long,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val easingToNext: EasingCurveType = EasingCurveType.EASE_IN_OUT
)

enum class AvatarPersonaStyle(
    val label: String,
    val subtitle: String,
    val accentHex: Long,
    val skinHex: Long,
    val hairHex: Long,
    val outfitHex: Long
) {
    STUDIO_HOST("Studio Host", "Warm creator presenter", 0xFF4A8FD2L, 0xFFF2C6A0L, 0xFF1E293BL, 0xFF2563EBL),
    TECH_CREATOR("Tech Creator", "Crisp neon studio look", 0xFF0EA5E9L, 0xFFE6B58AL, 0xFF0F172AL, 0xFF0F766EL),
    ANIME_VTUBER("Anime VTuber", "Vibrant pastel cyber style", 0xFFE86FA5L, 0xFFFFDCC4L, 0xFFEC4899L, 0xFF7C3AEDL),
    NEWS_ANCHOR("News Anchor", "Clean broadcast blazer", 0xFFF59E0BL, 0xFFD99B66L, 0xFF27272AL, 0xFF1E3A8AL)
}

@JsonClass(generateAdapter = true)
data class AvatarOverlayConfig(
    val persona: AvatarPersonaStyle = AvatarPersonaStyle.STUDIO_HOST,
    val script: String = "Hey creators! Welcome to Zuvio Cut.",
    val lipSyncPeaks: List<Float> = emptyList(),
    val bgCutoutEnabled: Boolean = true,
    val showStudioBadge: Boolean = true
)

enum class ProFeatureGate(val title: String, val subtitle: String) {
    AI_TTS("AI TTS Voiceover", "Studio-grade neural voices & expressive pacing"),
    AI_AVATARS("AI Talking Avatars", "Lip-synced digital presenters with auto cutout"),
    ANIMATED_FRAMES("Animated Frame Decorations", "Unlock animated creator frames for video overlays & profile avatar")
}

@JsonClass(generateAdapter = true)
data class ClipTransform(
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val zDepth: Float = 0f // -1000f Far Background to +1000f Close Foreground
)

@JsonClass(generateAdapter = true)
data class CutoutConfig(
    val enabled: Boolean = false,
    val maskThreshold: Float = 0.50f,
    val edgeFeatherPx: Float = 4f,
    val autoMaskPath: String? = null,
    val manualMaskPath: String? = null
)

@JsonClass(generateAdapter = true)
data class CaptionShadowV1(
    val colorArgb: Long = 0x99000000L,
    val blurPx: Float = 8f,
    val offsetX: Float = 0f,
    val offsetY: Float = 3f
)

@JsonClass(generateAdapter = true)
data class CaptionBackgroundV1(
    val colorArgb: Long = 0xFFFFFFFFL,
    val paddingPx: Float = 14f,
    val cornerRadiusPx: Float = 10f
)

@JsonClass(generateAdapter = true)
data class CaptionLayoutV1(
    val anchor: String = "bottom-center",
    val x: Float = 0.5f,
    val y: Float = 0.85f,
    val safeArea: Boolean = true
)

@JsonClass(generateAdapter = true)
data class CaptionAnimSpecV1(
    val inType: String = "pop",
    val inDurationMs: Long = 180L,
    val inEasing: String = "ease-out",
    val outType: String = "fade",
    val outDurationMs: Long = 120L,
    val outEasing: String = "ease-in"
)

@JsonClass(generateAdapter = true)
data class CaptionTimingV1(
    val mode: String = "word",
    val minDurationMs: Long = 300L,
    val maxCharsPerLine: Int = 32
)

@JsonClass(generateAdapter = true)
data class CaptionV1Spec(
    val schemaVersion: Int = 1,
    val fontWeight: Int = 700,
    val maxWidthRatio: Float = 0.8f,
    val align: String = "center",
    val shadow: CaptionShadowV1? = null,
    val backgroundBox: CaptionBackgroundV1? = null,
    val layout: CaptionLayoutV1 = CaptionLayoutV1(),
    val animation: CaptionAnimSpecV1 = CaptionAnimSpecV1(),
    val timing: CaptionTimingV1 = CaptionTimingV1()
)

@JsonClass(generateAdapter = true)
data class TextOverlayConfig(
    val text: String = "EDIT EVERYTHING",
    val fontPreset: TextFontPreset = TextFontPreset.BEBAS_NEUE,
    val fontSizeSp: Float = 54f,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val strokeColorArgb: Long = 0xFF0F172AL,
    val strokeWidthPx: Float = 6f,
    val shadowEnabled: Boolean = true,
    val backgroundColorArgb: Long = 0x00000000L,
    val templateId: String? = null,
    val letterSpacingEm: Float = 0.02f,
    val glowColorArgb: Long = 0x00000000L,
    val glowRadiusPx: Float = 0f,
    val extrude3dDepthPx: Float = 0f,
    val extrude3dColorArgb: Long = 0x00000000L,
    val karaokeEnabled: Boolean = false,
    val karaokeHighlightArgb: Long = 0xFF4A8FD2L,
    val karaokeTextArgb: Long = 0xFFFFFFFFL,
    val fadeInMs: Long = 160L,
    val fadeOutMs: Long = 160L,
    val textureStyle: TextTextureStyle = TextTextureStyle.SOLID,
    val textAnimStyle: TextAnimationStyle = TextAnimationStyle.NONE,
    val textAnimSpeed: Float = 1.0f,
    val activeWordStyle: ActiveWordStyle = ActiveWordStyle.PILL_BOX,
    val perspective3d: Text3DPerspectiveConfig = Text3DPerspectiveConfig(),
    val v1Spec: CaptionV1Spec? = null,
    val isCaption: Boolean = false,
    // CapCut-style draggable text drawer extended properties (all backward-compatible defaults)
    val textOpacity: Float = 1f,
    val strokeOpacity: Float = 1f,
    val glowIntensity: Float = 0.85f,
    val bgMode: TextBackgroundMode = TextBackgroundMode.ROUNDED_BOX,
    val bgOpacity: Float = 1f,
    val bgHeightPad: Float = 9f,
    val bgWidthPad: Float = 16f,
    val bgOffsetX: Float = 0f,
    val bgOffsetY: Float = 0f,
    val shadowColorArgb: Long = 0xFF080A12L,
    val shadowOpacity: Float = 0.68f,
    val shadowBlurPx: Float = 10f,
    val shadowDistancePx: Float = 4f,
    val shadowAngleDeg: Float = 90f,
    val curveAmount: Float = 0f,
    val customFontPath: String? = null,
    val customFontName: String? = null
) {
    /**
     * Classifies a text clip as a Caption/Subtitle (Warm Golden Amber pill with CC badge)
     * vs. a regular Text overlay (Deep Orange pill). Supports backward compatibility with
     * legacy projects created via caption templates or karaoke specs before [isCaption] existed.
     */
    fun isEffectiveCaption(): Boolean =
        isCaption || karaokeEnabled || v1Spec != null || (templateId?.startsWith("cap", ignoreCase = true) == true)
}

@JsonClass(generateAdapter = true)
data class DrawPoint(
    val x: Float,
    val y: Float
)

@JsonClass(generateAdapter = true)
data class DrawStroke(
    val points: List<DrawPoint>,
    val penStyle: DrawPenStyle = DrawPenStyle.BASIC,
    val colorArgb: Long = 0xFFFFE600L,
    val strokeWidthPx: Float = 14f,
    val opacity: Float = 1f
)

@JsonClass(generateAdapter = true)
data class DrawOverlayConfig(
    val strokes: List<DrawStroke> = emptyList(),
    val animateReveal: Boolean = true
)

@JsonClass(generateAdapter = true)
data class ClipAnimationConfig(
    val inStyle: ClipAnimationStyle = ClipAnimationStyle.NONE,
    val inDurationMs: Long = 600L,
    val outStyle: ClipAnimationStyle = ClipAnimationStyle.NONE,
    val outDurationMs: Long = 600L,
    val comboStyle: ClipAnimationStyle = ClipAnimationStyle.NONE,
    val comboDurationMs: Long = 1200L,
    val animateMode: AnimatePlacementMode = AnimatePlacementMode.BOTH,
    val direction: MotionDirection = MotionDirection.UP
)

@JsonClass(generateAdapter = true)
data class ClipFadeConfig(
    val videoFadeInMs: Long = 0L,
    val videoFadeOutMs: Long = 0L,
    val audioFadeInMs: Long = 0L,
    val audioFadeOutMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class ColorGradeConfig(
    val filterPresetId: String = "original",
    val brightness: Float = 0f,      // -1f..1f
    val contrast: Float = 0f,        // -1f..1f
    val saturation: Float = 0f,      // -1f..1f
    val brilliance: Float = 0f,      // -1f..1f
    val sharpen: Float = 0f,         // 0f..1f
    val clarity: Float = 0f,         // -1f..1f
    val highlights: Float = 0f,      // -1f..1f
    val shadows: Float = 0f,         // -1f..1f
    val temperature: Float = 0f,     // -1f..1f
    val hue: Float = 0f,             // -180f..180f
    val fade: Float = 0f,            // 0f..1f
    val vignette: Float = 0f,        // 0f..1f
    val grain: Float = 0f,           // 0f..1f
    val backgroundOnlyBlur: Boolean = false,
    val backgroundBlurStrength: Float = 0.65f // 0.1f..1.0f
) {
    fun hasAnyAdjustment(): Boolean =
        brightness != 0f || contrast != 0f || saturation != 0f || brilliance != 0f ||
            sharpen != 0f || clarity != 0f || highlights != 0f || shadows != 0f ||
            temperature != 0f || hue != 0f || fade != 0f || vignette != 0f ||
            grain != 0f || backgroundOnlyBlur
}

enum class CanvasBackgroundType(val label: String) {
    NONE("None"),
    COLOR("Color"),
    GRADIENT("Gradient"),
    BLUR("Blur")
}

enum class BackgroundGradientPreset(
    val label: String,
    val colors: List<Long>,
    val angleDeg: Float = 135f
) {
    SKY_TO_PINK("Sky-to-Pink", listOf(0xFF38BDF8L, 0xFF818CF8L, 0xFFF472B6L), 135f),
    MIDNIGHT("Midnight", listOf(0xFF090D1AL, 0xFF1E1B4BL, 0xFF312E81L), 160f),
    SUNSET("Sunset", listOf(0xFFFF6B6BL, 0xFFF59E0BL, 0xFFEC4899L), 125f),
    NEON("Neon", listOf(0xFF06B6D4L, 0xFF9333EAL, 0xFFEC4899L), 45f),
    PASTEL("Pastel", listOf(0xFFBAE6FDL, 0xFFFBCFE8L, 0xFFFEF3C7L), 135f),
    AURORA("Aurora", listOf(0xFF0F766EL, 0xFF0EA5E9L, 0xFF6366F1L), 150f),
    OBSIDIAN_GOLD("Obsidian Gold", listOf(0xFF111827L, 0xFF292524L, 0xFFD97706L), 140f)
}

enum class BackgroundBlurPreset(val label: String, val strength: Float, val zoomScale: Float) {
    SUBTLE("Subtle", 0.30f, 1.12f),
    MEDIUM("Medium", 0.56f, 1.18f),
    STRONG("Strong", 0.80f, 1.24f),
    ULTRA("Ultra", 1.0f, 1.32f)
}

@JsonClass(generateAdapter = true)
data class CanvasBackgroundConfig(
    val type: CanvasBackgroundType = CanvasBackgroundType.NONE,
    val solidColorHex: Long = 0xFF111827L,
    val gradientPreset: BackgroundGradientPreset = BackgroundGradientPreset.SKY_TO_PINK,
    val blurPreset: BackgroundBlurPreset = BackgroundBlurPreset.MEDIUM
)

@JsonClass(generateAdapter = true)
data class ClipCropConfig(
    val left: Float = 0f,     // 0f..0.40f
    val top: Float = 0f,      // 0f..0.40f
    val right: Float = 0f,    // 0f..0.40f
    val bottom: Float = 0f,   // 0f..0.40f
    val presetLabel: String = "Free"
) {
    fun hasCrop(): Boolean = left > 0.004f || top > 0.004f || right > 0.004f || bottom > 0.004f
}

enum class ClipMaskShape(val label: String) {
    NONE("None"),
    CIRCLE("Circle"),
    ROUNDED_RECT("Square"),
    SPLIT_HORIZONTAL("Split"),
    FILMSTRIP("Cinema"),
    HEART("Heart"),
    STAR("Star")
}

@JsonClass(generateAdapter = true)
data class ClipMaskConfig(
    val widthFraction: Float = 0.72f,
    val heightFraction: Float = 0.45f,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val rotationDeg: Float = 0f,
    val featherPx: Float = 0f,
    val invert: Boolean = false
)

@JsonClass(generateAdapter = true)
data class VideoSvgElementConfig(
    val kind: String = "SHAPE", // SHAPE, GRAPHIC, FRAME, LINE
    val token: String = "STAR",
    val widthFraction: Float = 0.42f,
    val heightFraction: Float = 0.28f,
    val colorArgb: Long = 0xFF8B5CF6L,
    val strokeColorArgb: Long = 0x00000000L,
    val strokeWidthPx: Float = 8f,
    val arrowEnd: Boolean = true,
    val dashed: Boolean = false
)

enum class VideoTransitionType(val label: String, val subtitle: String) {
    NONE("None", "Hard cut"),
    FADE_IN_OUT("Fade In/Out", "Smooth dip"),
    CROSS_DISSOLVE("Cross Dissolve", "Optical blend"),
    BLACK_DIP("Black Dip", "Fade via black"),
    WHITE_FLASH("White Flash", "Bright flash"),
    SLIDE_LEFT("Slide Left", "Push left"),
    SLIDE_RIGHT("Slide Right", "Push right"),
    ZOOM_IN("Zoom In", "Punch-in zoom"),
    ZOOM_OUT("Zoom Out", "Pull-out zoom"),
    WHIP_BLUR("Whip Blur", "Fast motion blur")
}

@JsonClass(generateAdapter = true)
data class TransitionKeyframeV2(
    val t: Float = 0f,
    val opacity: Float = 1f,
    val scale: Float = 1f,
    val rotateDeg: Float = 0f,
    val translateX: Float = 0f,
    val translateY: Float = 0f,
    val blurPx: Float = 0f,
    val brightness: Float = 1f,
    val contrast: Float = 1f,
    val saturate: Float = 1f,
    val hueRotate: Float = 0f
)

@JsonClass(generateAdapter = true)
data class TransitionV2Spec(
    val schemaVersion: Int = 2,
    val easing: String = "cubic-bezier(0.2,0,0,1)",
    val blend: String = "normal",
    val outgoing: List<TransitionKeyframeV2> = emptyList(),
    val incoming: List<TransitionKeyframeV2> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ClipTransitionConfig(
    val type: VideoTransitionType = VideoTransitionType.NONE,
    val durationMs: Long = 500L,
    val customId: String? = null,
    val customName: String? = null,
    val customCategory: String? = null,
    val customAnimKind: String? = null,
    val customAccentArgb: Long = 0xFF06B6D4L,
    val canvasFilter: String? = null,
    val v2Spec: TransitionV2Spec? = null,
    val shaderEffectId: String? = null,
    val xfadeShape: String? = null,
    val intensity: Float = 0.5f,
    val paramLabel: String? = null,
    val variantIndex: Int = 0,
    val variantLabel: String? = null,
    val animateMode: AnimatePlacementMode = AnimatePlacementMode.BOTH,
    val direction: MotionDirection = MotionDirection.UP
) {
    val isActive: Boolean
        get() = (
            type != VideoTransitionType.NONE ||
                !customId.isNullOrBlank() ||
                v2Spec != null ||
                !shaderEffectId.isNullOrBlank() ||
                !xfadeShape.isNullOrBlank()
            ) && durationMs >= 100L
}

@JsonClass(generateAdapter = true)
data class BreakMarker(
    val id: String,
    val timeMs: Long
)

data class TimelineExportSegment(
    val partNumber: Int,
    val startMs: Long,
    val endMs: Long
) {
    val label: String get() = "Part $partNumber"
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(100L)
}

@JsonClass(generateAdapter = true)
data class TimelineClip(
    val id: String,
    val title: String,
    val sourceType: MediaSourceType,
    val mediaPath: String? = null,
    val demoSceneId: DemoSceneId? = null,
    val startMs: Long = 0L,
    val durationMs: Long = 6000L,
    val sourceTrimStartMs: Long = 0L,
    val sourceDurationMs: Long = 6000L,
    val volume: Float = 1.0f, // 0.0f to 2.0f (0% to 200%, default 100%)
    val isMuted: Boolean = false,
    val speed: Float = 1.0f, // 0.25x to 4.0x
    val isReversed: Boolean = false,
    val opacity: Float = 1.0f, // 0f to 1f
    val blendMode: BlendModeOption = BlendModeOption.NORMAL,
    val stickerType: AnimatedStickerType? = null,
    val motionOverlayPreset: MotionOverlayPreset? = null,
    val demoAudioStem: AudioStemRole? = null,
    val appliedTemplateId: String? = null,
    val transform: ClipTransform = ClipTransform(),
    val crop: ClipCropConfig = ClipCropConfig(),
    val maskShape: ClipMaskShape = ClipMaskShape.NONE,
    val maskConfig: ClipMaskConfig = ClipMaskConfig(),
    val svgElement: VideoSvgElementConfig? = null,
    val background: CanvasBackgroundConfig = CanvasBackgroundConfig(),
    val isFreezeFrame: Boolean = false,
    val freezeTimeMs: Long = 0L,
    val cutout: CutoutConfig = CutoutConfig(),
    val textConfig: TextOverlayConfig? = null,
    val drawConfig: DrawOverlayConfig? = null,
    val animation: ClipAnimationConfig = ClipAnimationConfig(),
    val fades: ClipFadeConfig = ClipFadeConfig(),
    val colorGrade: ColorGradeConfig = ColorGradeConfig(),
    val lightEffect: LightEffectConfig = LightEffectConfig(),
    val keyframes: List<ClipKeyframe> = emptyList(),
    val isLocked: Boolean = false,
    val beatMarkersMs: List<Long> = emptyList(),
    val avatarConfig: AvatarOverlayConfig? = null,
    val animatedFrame: AnimatedFrameConfig? = null,
    val collagePrint: CollagePrintConfig = CollagePrintConfig(),
    val proceduralSfx: ProceduralSfxType? = null,
    val compoundData: CompoundClipData? = null,
    val magnifier: MagnifierConfig? = null,
    val transitionIn: ClipTransitionConfig? = null,
    val spaceConfig: SpaceElementConfig? = null,
    val appliedEffect: AppliedEffectConfig? = null
) {
    val endMs: Long get() = startMs + durationMs
}

@JsonClass(generateAdapter = true)
data class TimelineTrack(
    val id: String,
    val type: TrackType,
    val name: String,
    val zOrder: Int,
    val isVisible: Boolean = true,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val trackVolume: Float = 1.0f,
    val audioStemRole: AudioStemRole? = null,
    val isCollapsed: Boolean = false,
    val clips: List<TimelineClip> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProjectTimeline(
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
    val originalAspectRatio: Float = 9f / 16f,
    val tracks: List<TimelineTrack> = emptyList(),
    val activeTemplateId: String? = null,
    val activeTemplateName: String? = null,
    val camera3d: CameraTrackConfig = CameraTrackConfig(),
    val canvasBackground: CanvasBackgroundConfig = CanvasBackgroundConfig(),
    val applyBackgroundToAll: Boolean = true,
    val breakMarkers: List<BreakMarker> = emptyList(),
    val isPhotoProject: Boolean = false,
    val photoDocumentJson: String? = null
) {
    val totalDurationMs: Long
        get() = tracks.flatMap { it.clips }.maxOfOrNull { it.endMs }?.coerceAtLeast(3000L) ?: 12000L

    fun effectiveAspectRatio(): Float =
        if (aspectRatio == AspectRatioPreset.ORIGINAL) {
            clampOriginalAspectRatio(originalAspectRatio)
        } else {
            aspectRatio.ratio
        }

    /**
     * Returns all valid clip-to-clip boundary (seam) timestamps on the Main Video Track.
     * Strictly excludes the start of the first clip, end of the last clip, and mid-clip interior.
     */
    fun mainTrackSeamTimesMs(): List<Long> {
        val sorted = tracks
            .filter { it.type == TrackType.VIDEO }
            .flatMap { it.clips }
            .sortedBy { it.startMs }
        if (sorted.size < 2) return emptyList()
        val seams = mutableListOf<Long>()
        for (i in 1 until sorted.size) {
            val prev = sorted[i - 1]
            val next = sorted[i]
            if (kotlin.math.abs(next.startMs - prev.endMs) <= 220L) {
                seams.add(next.startMs)
            }
        }
        return seams.distinct().sorted()
    }

    /**
     * Returns the nearest valid Main Track seam within [toleranceMs] of [timeMs], or null if none.
     */
    fun findNearestMainTrackSeam(timeMs: Long, toleranceMs: Long = 220L): Long? =
        mainTrackSeamTimesMs()
            .minByOrNull { kotlin.math.abs(it - timeMs) }
            ?.takeIf { kotlin.math.abs(it - timeMs) <= toleranceMs }

    fun computeExportSegments(): List<TimelineExportSegment> {
        val total = totalDurationMs
        val validCuts = breakMarkers
            .map { it.timeMs }
            .filter { it in 250L..(total - 250L) }
            .sorted()
            .fold(mutableListOf<Long>()) { acc, ms ->
                if (acc.isEmpty() || ms - acc.last() >= 250L) acc.add(ms)
                acc
            }
        if (validCuts.isEmpty()) {
            return listOf(TimelineExportSegment(partNumber = 1, startMs = 0L, endMs = total))
        }
        val boundaries = buildList {
            add(0L)
            addAll(validCuts)
            add(total)
        }
        val segments = mutableListOf<TimelineExportSegment>()
        var part = 1
        for (i in 0 until boundaries.lastIndex) {
            val s = boundaries[i]
            val e = boundaries[i + 1]
            if (e - s >= 200L) {
                segments.add(TimelineExportSegment(partNumber = part++, startMs = s, endMs = e))
            }
        }
        return segments.ifEmpty { listOf(TimelineExportSegment(1, 0L, total)) }
    }
}

data class VideoProject(
    val id: String,
    val title: String,
    val status: ProjectStatus,
    val aspectRatio: AspectRatioPreset,
    val durationMs: Long,
    val thumbnailPath: String?,
    val updatedAt: Long,
    val timeline: ProjectTimeline,
    val lastOpenedAt: Long = updatedAt,
    val isCustomCover: Boolean = false
)

const val ORIGINAL_RATIO_MIN: Float = 9f / 16f
const val ORIGINAL_RATIO_MAX: Float = 16f / 9f

fun clampOriginalAspectRatio(rawRatio: Float): Float =
    if (rawRatio.isFinite() && rawRatio > 0f) {
        rawRatio.coerceIn(ORIGINAL_RATIO_MIN, ORIGINAL_RATIO_MAX)
    } else {
        ORIGINAL_RATIO_MIN
    }

data class UserProfile(
    val displayName: String = "Zuvio Creator",
    val bio: String = "Short-form video & photo creator",
    val avatarBadgeId: Int = 0,
    val avatarPhotoPath: String? = null,
    val equippedFrameStyle: AnimatedFrameStyle? = null,
    val equippedFrameColorIndex: Int = 0,
    val favoriteFrameIds: Set<String> = setOf(AnimatedFrameStyle.RAINBOW_PEARLS.id, AnimatedFrameStyle.ANIMAL_EARS_TAIL.id),
    val favoriteCaptionTemplateIds: Set<String> = setOf("reel_hormozi_pop", "collage_arcade_pixel"),
    val totalExportsCount: Int = 0,
    val aiTokensUsed: Int = 18,
    val aiTokensLimit: Int = 100,
    val accountMode: AccountMode = AccountMode.GUEST,
    val creatorIdentifier: String = "",
    val isCreatorSignedIn: Boolean = false,
    val isDarkTheme: Boolean = false,
    val customLogoPath: String? = null,
    val backgroundTextureId: String = AppBackgroundTexture.DEFAULT.id,
    val backgroundGrayscale: Boolean = false
)

data class ApiKeySettings(
    val giphyApiKey: String = "",
    val pexelsApiKey: String = "",
    val pixabayApiKey: String = "",
    val freesoundApiKey: String = "",
    val lastCustomCdnUrl: String = ""
)
