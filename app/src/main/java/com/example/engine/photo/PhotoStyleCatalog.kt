package com.example.engine.photo

import com.example.model.PhotoFillType
import com.example.model.PhotoTextRole
import com.example.model.VectorFillConfig

data class PhotoStylePalette(
    val id: String,
    val name: String,
    val colors: List<Long> // [0]=Background, [1]=Heading/Primary, [2]=Subheading/Accent, [3]=Body/Support, [4]=Shape Accent
)

data class PhotoFontSet(
    val id: String,
    val name: String,
    val subtitle: String,
    val headingFontId: String,
    val subheadingFontId: String,
    val bodyFontId: String
)

data class PhotoFontOption(
    val id: String,
    val label: String
)

data class PhotoGradientPreset(
    val id: String,
    val name: String,
    val type: PhotoFillType,
    val stops: List<Long>,
    val angleDeg: Float = 135f
)

data class PhotoFontCombinationPreset(
    val id: String,
    val label: String,
    val headingText: String,
    val subText: String,
    val headingFontId: String,
    val subFontId: String,
    val headingColor: Long,
    val subColor: Long,
    val uppercaseHeading: Boolean = false
)

object PhotoStyleCatalog {

    val palettes: List<PhotoStylePalette> = listOf(
        PhotoStylePalette(
            id = "editorial_noir",
            name = "Editorial Noir",
            colors = listOf(0xFF0F172AL, 0xFFF8FAFC, 0xFF38BDF8L, 0xFFCBD5E1L, 0xFF6366F1L)
        ),
        PhotoStylePalette(
            id = "sunset_studio",
            name = "Sunset Poster",
            colors = listOf(0xFFFFF7EDL, 0xFF7C2D12L, 0xFFEA580CL, 0xFF9A3412L, 0xFFFDBA74L)
        ),
        PhotoStylePalette(
            id = "botanical_luxe",
            name = "Botanical Luxe",
            colors = listOf(0xFFECFDF5L, 0xFF064E3BL, 0xFF059669L, 0xFF065F46L, 0xFFFCD34DL)
        ),
        PhotoStylePalette(
            id = "royal_lilac",
            name = "Royal Lilac",
            colors = listOf(0xFF1E1B4BL, 0xFFFFFFFFL, 0xFFC084FCL, 0xFFE2E8F0L, 0xFFEC4899L)
        ),
        PhotoStylePalette(
            id = "minimal_mono",
            name = "Swiss Mono",
            colors = listOf(0xFFFFFFFFL, 0xFF111827L, 0xFFEF4444L, 0xFF4B5563L, 0xFF111827L)
        ),
        PhotoStylePalette(
            id = "ocean_mist",
            name = "Ocean Mist",
            colors = listOf(0xFFF0F9FFL, 0xFF0C4A6EL, 0xFF0284C7L, 0xFF334155L, 0xFF14B8A6L)
        ),
        PhotoStylePalette(
            id = "electric_pop",
            name = "Creator Pop",
            colors = listOf(0xFF111111L, 0xFFFACC15L, 0xFF22D3EEL, 0xFFF8FAFCL, 0xFFF43F5EL)
        ),
        PhotoStylePalette(
            id = "blush_sand",
            name = "Blush & Sand",
            colors = listOf(0xFFFDF2F8L, 0xFF831843L, 0xFFDB2777L, 0xFF6B7280L, 0xFFF59E0BL)
        )
    )

    val fontSets: List<PhotoFontSet> = listOf(
        PhotoFontSet(
            id = "bodoni_montserrat",
            name = "Bodoni / Montserrat",
            subtitle = "Luxury editorial pairing",
            headingFontId = "bodoni_moda",
            subheadingFontId = "montserrat",
            bodyFontId = "montserrat"
        ),
        PhotoFontSet(
            id = "arsenal_radley",
            name = "Arsenal / Radley",
            subtitle = "Refined serif contrast",
            headingFontId = "arsenal",
            subheadingFontId = "radley",
            bodyFontId = "arsenal"
        ),
        PhotoFontSet(
            id = "hanken_grotesk",
            name = "Hanken Grotesk",
            subtitle = "Clean Swiss studio",
            headingFontId = "hanken_grotesk",
            subheadingFontId = "hanken_grotesk",
            bodyFontId = "hanken_grotesk"
        ),
        PhotoFontSet(
            id = "playfair_inter",
            name = "Playfair / Inter",
            subtitle = "Modern magazine look",
            headingFontId = "playfair_display",
            subheadingFontId = "inter",
            bodyFontId = "inter"
        ),
        PhotoFontSet(
            id = "poppins_barlow",
            name = "Poppins / Barlow",
            subtitle = "Bold creator thumbnail",
            headingFontId = "poppins",
            subheadingFontId = "barlow",
            bodyFontId = "barlow"
        ),
        PhotoFontSet(
            id = "space_jakarta",
            name = "Space Grotesk / Jakarta",
            subtitle = "Tech & startup decks",
            headingFontId = "space_grotesk",
            subheadingFontId = "plus_jakarta_sans",
            bodyFontId = "inter"
        ),
        PhotoFontSet(
            id = "syne_barlow",
            name = "Syne / Barlow",
            subtitle = "Expressive poster energy",
            headingFontId = "syne",
            subheadingFontId = "barlow",
            bodyFontId = "hanken_grotesk"
        )
    )

    val allFonts: List<PhotoFontOption> = listOf(
        PhotoFontOption("bodoni_moda", "Bodoni Moda"),
        PhotoFontOption("montserrat", "Montserrat"),
        PhotoFontOption("arsenal", "Arsenal"),
        PhotoFontOption("radley", "Radley"),
        PhotoFontOption("hanken_grotesk", "Hanken Grotesk"),
        PhotoFontOption("playfair_display", "Playfair Display"),
        PhotoFontOption("inter", "Inter"),
        PhotoFontOption("poppins", "Poppins"),
        PhotoFontOption("barlow", "Barlow"),
        PhotoFontOption("space_grotesk", "Space Grotesk"),
        PhotoFontOption("syne", "Syne"),
        PhotoFontOption("outfit", "Outfit"),
        PhotoFontOption("plus_jakarta_sans", "Plus Jakarta"),
        PhotoFontOption("bebas_neue", "Bebas Neue"),
        PhotoFontOption("anton", "Anton"),
        PhotoFontOption("jetbrains_mono", "JetBrains Mono")
    )

    val defaultSolidColors: List<Long> = listOf(
        0xFFFFFFFFL, 0xFFF8FAFCL, 0xFFE2E8F0L, 0xFF94A3B8L, 0xFF475569L, 0xFF1E293BL, 0xFF000000L,
        0xFFEF4444L, 0xFFF43F5EL, 0xFFEC4899L, 0xFFA855F7L, 0xFF8B5CF6L, 0xFF6366F1L, 0xFF3B82F6L,
        0xFF0EA5E9L, 0xFF06B6D4L, 0xFF14B8A6L, 0xFF10B981L, 0xFF22C55EL, 0xFF84CC16L, 0xFFEAB308L,
        0xFFF59E0BL, 0xFFF97316L, 0xFFFEE2E2L, 0xFFEDE9FEL, 0xFFDBEAFEL, 0xFFD1FAE5L, 0xFFFEF3C7L
    )

    val gradientPresets: List<PhotoGradientPreset> = listOf(
        PhotoGradientPreset("g_violet_rose", "Aurora", PhotoFillType.LINEAR_GRADIENT, listOf(0xFF6366F1L, 0xFFA855F7L, 0xFFEC4899L), 135f),
        PhotoGradientPreset("g_sunset", "Sunset", PhotoFillType.LINEAR_GRADIENT, listOf(0xFFF97316L, 0xFFEF4444L, 0xFFDB2777L), 120f),
        PhotoGradientPreset("g_ocean", "Oceanic", PhotoFillType.LINEAR_GRADIENT, listOf(0xFF0EA5E9L, 0xFF2563EBL, 0xFF4F46E5L), 135f),
        PhotoGradientPreset("g_mint", "Mint Sky", PhotoFillType.LINEAR_GRADIENT, listOf(0xFF34D399L, 0xFF2DD4BFL, 0xFF38BDF8L), 90f),
        PhotoGradientPreset("g_midnight", "Midnight", PhotoFillType.LINEAR_GRADIENT, listOf(0xFF0F172AL, 0xFF1E1B4BL, 0xFF312E81L), 160f),
        PhotoGradientPreset("g_gold", "Champagne", PhotoFillType.LINEAR_GRADIENT, listOf(0xFFFEF3C7L, 0xFFFCD34DL, 0xFFF59E0BL), 135f),
        PhotoGradientPreset("g_peach", "Peach Cream", PhotoFillType.LINEAR_GRADIENT, listOf(0xFFFFF1F2L, 0xFFFECDD3L, 0xFFFDE68AL), 135f),
        PhotoGradientPreset("g_neon", "Cyber", PhotoFillType.LINEAR_GRADIENT, listOf(0xFF06B6D4L, 0xFF8B5CF6L, 0xFFF43F5EL), 45f),
        PhotoGradientPreset("g_radial_glow", "Spotlight", PhotoFillType.RADIAL_GRADIENT, listOf(0xFF8B5CF6L, 0xFF1E1B4BL, 0xFF09090BL), 0f),
        PhotoGradientPreset("g_radial_sun", "Solar", PhotoFillType.RADIAL_GRADIENT, listOf(0xFFFEF08AL, 0xFFF97316L, 0xFF9A3412L), 0f),
        PhotoGradientPreset("g_radial_pearl", "Pearl", PhotoFillType.RADIAL_GRADIENT, listOf(0xFFFFFFFFL, 0xFFE0E7FFL, 0xFFC7D2FEL), 0f),
        PhotoGradientPreset("g_radial_emerald", "Emerald", PhotoFillType.RADIAL_GRADIENT, listOf(0xFF34D399L, 0xFF047857L, 0xFF022C22L), 0f)
    )

    val fontCombinations: List<PhotoFontCombinationPreset> = listOf(
        PhotoFontCombinationPreset(
            id = "fc_editorial",
            label = "Editorial Title",
            headingText = "Here is your heading",
            subText = "Here is your subheading",
            headingFontId = "bodoni_moda",
            subFontId = "montserrat",
            headingColor = 0xFF111827L,
            subColor = 0xFF475569L
        ),
        PhotoFontCombinationPreset(
            id = "fc_creator",
            label = "Thumbnail Impact",
            headingText = "HERE IS YOUR HEADING",
            subText = "Here is your subheading",
            headingFontId = "anton",
            subFontId = "poppins",
            headingColor = 0xFFEF4444L,
            subColor = 0xFF111827L,
            uppercaseHeading = true
        ),
        PhotoFontCombinationPreset(
            id = "fc_minimal",
            label = "Swiss Minimal",
            headingText = "Here is your heading",
            subText = "Write your body here",
            headingFontId = "hanken_grotesk",
            subFontId = "inter",
            headingColor = 0xFF0F172AL,
            subColor = 0xFF64748BL
        ),
        PhotoFontCombinationPreset(
            id = "fc_classic",
            label = "Classic Poster",
            headingText = "Here is your heading",
            subText = "Here is your subheading",
            headingFontId = "playfair_display",
            subFontId = "barlow",
            headingColor = 0xFF1E1B4BL,
            subColor = 0xFF6366F1L
        )
    )

    fun fontForRole(set: PhotoFontSet, role: PhotoTextRole): String = when (role) {
        PhotoTextRole.HEADING -> set.headingFontId
        PhotoTextRole.SUBHEADING -> set.subheadingFontId
        PhotoTextRole.BODY, PhotoTextRole.BOX -> set.bodyFontId
    }

    fun toFillConfig(preset: PhotoGradientPreset): VectorFillConfig = VectorFillConfig(
        type = preset.type,
        solidColorArgb = preset.stops.firstOrNull() ?: 0xFFFFFFFFL,
        gradientStopsArgb = preset.stops,
        gradientAngleDeg = preset.angleDeg
    )
}
