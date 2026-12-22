package com.example.data

import android.content.Context
import android.graphics.Color as AndroidColor
import com.example.R
import com.example.model.ActiveWordStyle
import com.example.model.CaptionAnimSpecV1
import com.example.model.CaptionBackgroundV1
import com.example.model.CaptionLayoutV1
import com.example.model.CaptionShadowV1
import com.example.model.CaptionTimingV1
import com.example.model.CaptionV1Spec
import com.example.model.ColorGradeConfig
import com.example.model.TextAnimationStyle
import com.example.model.TextFontPreset
import com.example.model.TextOverlayConfig
import com.example.model.TextTextureStyle
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class CaptionTemplatePreset(
    val id: String,
    val name: String,
    val category: String,
    val fontPreset: String,
    val fontSizeSp: Float,
    val textColorHex: String,
    val strokeColorHex: String,
    val strokeWidthPx: Float,
    val backgroundColorHex: String,
    val glowColorHex: String,
    val glowRadiusPx: Float,
    val extrude3dDepthPx: Float,
    val extrude3dColorHex: String,
    val letterSpacingEm: Float,
    val shadowEnabled: Boolean,
    val karaokeEnabled: Boolean,
    val karaokeHighlightHex: String,
    val karaokeTextHex: String,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val textureStyle: String? = null,
    val textAnimStyle: String? = null,
    val textAnimSpeed: Float? = null,
    val language: String = "en", // en, hi, kinetic
    val activeWordStyle: String? = null,
    val previewUrl: String? = null,
    val sampleText: String? = null,
    val sourceExtensionName: String? = null,
    val v1Spec: CaptionV1Spec? = null,
    val customFontPath: String? = null,
    val customFontName: String? = null
) {
    fun resolvedTextureStyle(): TextTextureStyle {
        textureStyle?.let { raw ->
            runCatching { TextTextureStyle.valueOf(raw) }.getOrNull()?.let { return it }
        }
        return when (id) {
            "reel_hormozi_pop" -> TextTextureStyle.MATTE_COMIC_INK
            "reel_viral_kinetic" -> TextTextureStyle.DISTRESSED_GRUNGE
            "reel_bold_yellow" -> TextTextureStyle.LIQUID_GOLD_FOIL
            "reel_creator_pill" -> TextTextureStyle.RETRO_PAPER_GRAIN
            "reel_syne_hype" -> TextTextureStyle.HOLOGRAPHIC_GLASS
            "hinglish_desi_gold" -> TextTextureStyle.LIQUID_GOLD_FOIL
            "hinglish_bollywood_dream" -> TextTextureStyle.GLITTER_SPARKLE
            "hinglish_shayari_soft" -> TextTextureStyle.RETRO_PAPER_GRAIN
            "hinglish_punjabi_bass" -> TextTextureStyle.BRUSHED_CHROME
            "hinglish_lofi_midnight" -> TextTextureStyle.HOLOGRAPHIC_GLASS
            "karaoke_sky_pill" -> TextTextureStyle.HOLOGRAPHIC_GLASS
            "karaoke_sakura_pop" -> TextTextureStyle.GLITTER_SPARKLE
            "karaoke_mint_box" -> TextTextureStyle.BRUSHED_CHROME
            "karaoke_sunset_sync" -> TextTextureStyle.LIQUID_GOLD_FOIL
            "karaoke_neon_box" -> TextTextureStyle.HOLOGRAPHIC_GLASS
            "neon_cyber_pink" -> TextTextureStyle.GLITTER_SPARKLE
            "neon_electric_cyan" -> TextTextureStyle.HOLOGRAPHIC_GLASS
            "neon_synth_violet" -> TextTextureStyle.BRUSHED_CHROME
            "neon_laser_mint" -> TextTextureStyle.HOLOGRAPHIC_GLASS
            "neon_sunset_fire" -> TextTextureStyle.LIQUID_GOLD_FOIL
            "3d_comic_extrude" -> TextTextureStyle.MATTE_COMIC_INK
            "3d_arcade_blue" -> TextTextureStyle.BRUSHED_CHROME
            "3d_blockbuster" -> TextTextureStyle.DISTRESSED_GRUNGE
            "3d_sticker_pastel" -> TextTextureStyle.GLITTER_SPARKLE
            "minimal_editorial_serif" -> TextTextureStyle.RETRO_PAPER_GRAIN
            "minimal_cinema_wide" -> TextTextureStyle.BRUSHED_CHROME
            "minimal_studio_lower" -> TextTextureStyle.SOLID
            "minimal_clean_mono" -> TextTextureStyle.DISTRESSED_GRUNGE
            else -> TextTextureStyle.SOLID
        }
    }

    fun resolvedAnimationStyle(): TextAnimationStyle {
        textAnimStyle?.let { raw ->
            runCatching { TextAnimationStyle.valueOf(raw) }.getOrNull()?.let { return it }
        }
        return when (id) {
            "reel_hormozi_pop" -> TextAnimationStyle.KARAOKE_PILL
            "reel_viral_kinetic" -> TextAnimationStyle.ELASTIC_BOUNCE
            "reel_bold_yellow" -> TextAnimationStyle.SPRING_POP_IN
            "reel_creator_pill" -> TextAnimationStyle.SLIDE_UP_BLUR
            "reel_syne_hype" -> TextAnimationStyle.WAVE_RIPPLE
            "hinglish_desi_gold" -> TextAnimationStyle.KARAOKE_PILL
            "hinglish_bollywood_dream" -> TextAnimationStyle.WAVE_RIPPLE
            "hinglish_shayari_soft" -> TextAnimationStyle.SLIDE_UP_BLUR
            "hinglish_punjabi_bass" -> TextAnimationStyle.ELASTIC_BOUNCE
            "hinglish_lofi_midnight" -> TextAnimationStyle.TYPEWRITER_CURSOR
            "karaoke_sky_pill",
            "karaoke_sakura_pop",
            "karaoke_mint_box",
            "karaoke_sunset_sync",
            "karaoke_neon_box" -> TextAnimationStyle.KARAOKE_PILL
            "neon_cyber_pink" -> TextAnimationStyle.GLITCH_FLICKER
            "neon_electric_cyan" -> TextAnimationStyle.GLITCH_FLICKER
            "neon_synth_violet" -> TextAnimationStyle.WAVE_RIPPLE
            "neon_laser_mint" -> TextAnimationStyle.SPRING_POP_IN
            "neon_sunset_fire" -> TextAnimationStyle.ELASTIC_BOUNCE
            "3d_comic_extrude",
            "3d_arcade_blue",
            "3d_blockbuster",
            "3d_sticker_pastel" -> TextAnimationStyle.EXTRUDE_3D_POP
            "minimal_editorial_serif" -> TextAnimationStyle.SLIDE_UP_BLUR
            "minimal_cinema_wide" -> TextAnimationStyle.SLIDE_UP_BLUR
            "minimal_studio_lower" -> TextAnimationStyle.SPRING_POP_IN
            "minimal_clean_mono" -> TextAnimationStyle.TYPEWRITER_CURSOR
            else -> if (karaokeEnabled) TextAnimationStyle.KARAOKE_PILL else TextAnimationStyle.SPRING_POP_IN
        }
    }

    fun resolvedLanguageGroup(): String {
        val lang = language.trim().lowercase()
        val cat = category.trim().lowercase()
        val sample = sampleText.orEmpty()
        return when {
            lang == "hi" || lang.contains("hindi") || lang.contains("devanagari") ||
                cat.contains("hindi") || sample.any { it in '\u0900'..'\u097F' } -> "hi"
            lang == "kinetic" || cat.contains("kinetic") || cat.contains("hook") ||
                cat.contains("trending") || cat.contains("karaoke") -> "kinetic"
            else -> "en"
        }
    }

    fun resolvedActiveWordStyle(): ActiveWordStyle {
        if (!activeWordStyle.isNullOrBlank()) return ActiveWordStyle.fromKey(activeWordStyle)
        return when {
            id.contains("neon") -> ActiveWordStyle.NEON_GLOW
            id.contains("hormozi") || id.contains("viral") -> ActiveWordStyle.SCALE_POP
            id.contains("gold") || id.contains("yellow") -> ActiveWordStyle.COLOR_POP
            id.contains("collage") || id.contains("grunge") -> ActiveWordStyle.TORN_PAPER
            id.contains("serif") || id.contains("shayari") -> ActiveWordStyle.SCRIPT_CONTRAST
            id.contains("comic") || id.contains("sticker") -> ActiveWordStyle.STICKER_STACK
            else -> ActiveWordStyle.PILL_BOX
        }
    }

    fun toTextOverlayConfig(existingText: String): TextOverlayConfig {
        val hasDevanagari = existingText.any { it in '\u0900'..'\u097F' } || resolvedLanguageGroup() == "hi"
        val parsedFont = if (hasDevanagari && fontPreset != TextFontPreset.NOTO_DEVANAGARI.name) {
            TextFontPreset.NOTO_DEVANAGARI
        } else {
            runCatching { TextFontPreset.valueOf(fontPreset) }.getOrDefault(TextFontPreset.MONTSERRAT)
        }
        val animStyle = resolvedAnimationStyle()
        val wordStyle = resolvedActiveWordStyle()
        return TextOverlayConfig(
            text = existingText,
            fontPreset = parsedFont,
            fontSizeSp = fontSizeSp,
            textColorArgb = parseHexColor(textColorHex, 0xFFFFFFFFL),
            strokeColorArgb = parseHexColor(strokeColorHex, 0x00000000L),
            strokeWidthPx = strokeWidthPx,
            shadowEnabled = shadowEnabled,
            backgroundColorArgb = parseHexColor(backgroundColorHex, 0x00000000L),
            templateId = id,
            letterSpacingEm = if (hasDevanagari) 0f else letterSpacingEm,
            glowColorArgb = parseHexColor(glowColorHex, 0x00000000L),
            glowRadiusPx = glowRadiusPx,
            extrude3dDepthPx = extrude3dDepthPx,
            extrude3dColorArgb = parseHexColor(extrude3dColorHex, 0x00000000L),
            karaokeEnabled = if (v1Spec != null) {
                karaokeEnabled
            } else {
                karaokeEnabled || animStyle == TextAnimationStyle.KARAOKE_PILL || !activeWordStyle.isNullOrBlank()
            },
            karaokeHighlightArgb = parseHexColor(karaokeHighlightHex, 0xFFE11D48L),
            karaokeTextArgb = parseHexColor(karaokeTextHex, 0xFFFFFFFFL),
            fadeInMs = fadeInMs,
            fadeOutMs = fadeOutMs,
            textureStyle = resolvedTextureStyle(),
            textAnimStyle = animStyle,
            textAnimSpeed = (textAnimSpeed ?: 1.0f).coerceIn(0.5f, 2.5f),
            activeWordStyle = wordStyle,
            v1Spec = v1Spec,
            customFontPath = customFontPath,
            customFontName = customFontName
        )
    }
}

private fun parseHexColor(hex: String, fallback: Long): Long {
    return runCatching {
        AndroidColor.parseColor(hex).toLong() and 0xFFFFFFFFL
    }.getOrDefault(fallback)
}

object CaptionTemplateCatalog {
    val categories = listOf(
        "Trending Reels",
        "Collage & Print",
        "Hinglish Lyric",
        "Karaoke Highlight",
        "Neon Glow",
        "3D Outline",
        "Minimalist"
    )

    /**
     * Built-in Zuvio Captions Core v1 pack (`zuvio.captions.v1`) matching the declarative
     * Schema v1 specification with bundled Inter typography, RGBA drop shadows, padded boxes,
     * safe-area layout anchors, and word/phrase timing.
     */
    val builtInCoreV1Presets: List<CaptionTemplatePreset> = listOf(
        CaptionTemplatePreset(
            id = "zuvio.cap.bold_bottom",
            name = "Bold Bottom",
            category = "Trending Reels",
            fontPreset = TextFontPreset.INTER.name,
            fontSizeSp = 48f,
            textColorHex = "#FFFFFF",
            strokeColorHex = "#000000",
            strokeWidthPx = 6f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#00000000",
            glowRadiusPx = 0f,
            extrude3dDepthPx = 0f,
            extrude3dColorHex = "#00000000",
            letterSpacingEm = 0f,
            shadowEnabled = true,
            karaokeEnabled = false,
            karaokeHighlightHex = "#E11D48",
            karaokeTextHex = "#FFFFFF",
            fadeInMs = 180L,
            fadeOutMs = 120L,
            textureStyle = TextTextureStyle.SOLID.name,
            textAnimStyle = TextAnimationStyle.SPRING_POP_IN.name,
            language = "en",
            sampleText = "BOLD BOTTOM",
            v1Spec = CaptionV1Spec(
                schemaVersion = 1,
                fontWeight = 700,
                maxWidthRatio = 0.8f,
                align = "center",
                shadow = CaptionShadowV1(
                    colorArgb = 0x99000000L, // rgba(0,0,0,0.6)
                    blurPx = 8f,
                    offsetX = 0f,
                    offsetY = 3f
                ),
                backgroundBox = null,
                layout = CaptionLayoutV1(anchor = "bottom-center", x = 0.5f, y = 0.85f, safeArea = true),
                animation = CaptionAnimSpecV1(
                    inType = "pop",
                    inDurationMs = 180L,
                    inEasing = "ease-out",
                    outType = "fade",
                    outDurationMs = 120L,
                    outEasing = "ease-in"
                ),
                timing = CaptionTimingV1(mode = "word", minDurationMs = 300L, maxCharsPerLine = 32)
            )
        ),
        CaptionTemplatePreset(
            id = "zuvio.cap.highlight_box",
            name = "Highlight Box",
            category = "Trending Reels",
            fontPreset = TextFontPreset.INTER.name,
            fontSizeSp = 52f,
            textColorHex = "#0F172A",
            strokeColorHex = "#00000000",
            strokeWidthPx = 0f,
            backgroundColorHex = "#FFFFFF",
            glowColorHex = "#00000000",
            glowRadiusPx = 0f,
            extrude3dDepthPx = 0f,
            extrude3dColorHex = "#00000000",
            letterSpacingEm = 0f,
            shadowEnabled = false,
            karaokeEnabled = false,
            karaokeHighlightHex = "#E11D48",
            karaokeTextHex = "#0F172A",
            fadeInMs = 200L,
            fadeOutMs = 120L,
            textureStyle = TextTextureStyle.SOLID.name,
            textAnimStyle = TextAnimationStyle.SPRING_POP_IN.name,
            language = "en",
            sampleText = "HIGHLIGHT BOX",
            v1Spec = CaptionV1Spec(
                schemaVersion = 1,
                fontWeight = 800,
                maxWidthRatio = 0.75f,
                align = "center",
                shadow = null,
                backgroundBox = CaptionBackgroundV1(
                    colorArgb = 0xFFFFFFFFL,
                    paddingPx = 14f,
                    cornerRadiusPx = 10f
                ),
                layout = CaptionLayoutV1(anchor = "center", x = 0.5f, y = 0.5f, safeArea = true),
                animation = CaptionAnimSpecV1(
                    inType = "scaleIn",
                    inDurationMs = 200L,
                    inEasing = "ease-out",
                    outType = "fade",
                    outDurationMs = 120L,
                    outEasing = "ease-in"
                ),
                timing = CaptionTimingV1(mode = "phrase", minDurationMs = 600L, maxCharsPerLine = 28)
            )
        ),
        CaptionTemplatePreset(
            id = "zuvio.cap.karaoke_pop",
            name = "Karaoke Pop",
            category = "Karaoke Highlight",
            fontPreset = TextFontPreset.INTER.name,
            fontSizeSp = 46f,
            textColorHex = "#FFFFFF",
            strokeColorHex = "#0F172A",
            strokeWidthPx = 5f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#00000000",
            glowRadiusPx = 0f,
            extrude3dDepthPx = 0f,
            extrude3dColorHex = "#00000000",
            letterSpacingEm = 0f,
            shadowEnabled = false,
            karaokeEnabled = true,
            karaokeHighlightHex = "#E11D48", // Brand Crimson default per confirmed design
            karaokeTextHex = "#FFFFFF",
            fadeInMs = 150L,
            fadeOutMs = 100L,
            textureStyle = TextTextureStyle.SOLID.name,
            textAnimStyle = TextAnimationStyle.KARAOKE_PILL.name,
            language = "kinetic",
            activeWordStyle = ActiveWordStyle.SCALE_POP.key,
            sampleText = "KARAOKE POP",
            v1Spec = CaptionV1Spec(
                schemaVersion = 1,
                fontWeight = 700,
                maxWidthRatio = 0.85f,
                align = "center",
                shadow = null,
                backgroundBox = null,
                layout = CaptionLayoutV1(anchor = "bottom-center", x = 0.5f, y = 0.8f, safeArea = true),
                animation = CaptionAnimSpecV1(
                    inType = "wordHighlight",
                    inDurationMs = 150L,
                    inEasing = "linear",
                    outType = "fade",
                    outDurationMs = 100L,
                    outEasing = "ease-in"
                ),
                timing = CaptionTimingV1(mode = "word", minDurationMs = 280L, maxCharsPerLine = 30)
            )
        )
    )

    private val builtInCollagePresets: List<CaptionTemplatePreset> = listOf(
        CaptionTemplatePreset(
            id = "collage_arcade_pixel",
            name = "8-Bit Arcade Pixel",
            category = "Collage & Print",
            fontPreset = TextFontPreset.JETBRAINS_MONO.name,
            fontSizeSp = 56f,
            textColorHex = "#38BDF8",
            strokeColorHex = "#0F172A",
            strokeWidthPx = 10f,
            backgroundColorHex = "#CC0F172A",
            glowColorHex = "#38BDF8",
            glowRadiusPx = 12f,
            extrude3dDepthPx = 10f,
            extrude3dColorHex = "#EC4899",
            letterSpacingEm = 0.08f,
            shadowEnabled = true,
            karaokeEnabled = false,
            karaokeHighlightHex = "#EC4899",
            karaokeTextHex = "#FFFFFF",
            fadeInMs = 120L,
            fadeOutMs = 120L,
            textureStyle = TextTextureStyle.MATTE_COMIC_INK.name,
            textAnimStyle = TextAnimationStyle.GLITCH_FLICKER.name,
            textAnimSpeed = 1.25f
        ),
        CaptionTemplatePreset(
            id = "collage_brush_grunge",
            name = "Brush Grunge Slash",
            category = "Collage & Print",
            fontPreset = TextFontPreset.ANTON.name,
            fontSizeSp = 66f,
            textColorHex = "#FDE047",
            strokeColorHex = "#18181B",
            strokeWidthPx = 9f,
            backgroundColorHex = "#D9EF4444",
            glowColorHex = "#00000000",
            glowRadiusPx = 0f,
            extrude3dDepthPx = 8f,
            extrude3dColorHex = "#09090B",
            letterSpacingEm = 0.04f,
            shadowEnabled = true,
            karaokeEnabled = false,
            karaokeHighlightHex = "#FACC15",
            karaokeTextHex = "#0F172A",
            fadeInMs = 140L,
            fadeOutMs = 140L,
            textureStyle = TextTextureStyle.DISTRESSED_GRUNGE.name,
            textAnimStyle = TextAnimationStyle.SPRING_POP_IN.name,
            textAnimSpeed = 1.15f
        ),
        CaptionTemplatePreset(
            id = "collage_editorial_serif",
            name = "Bold Editorial Serif",
            category = "Collage & Print",
            fontPreset = TextFontPreset.PLAYFAIR_DISPLAY.name,
            fontSizeSp = 60f,
            textColorHex = "#FEF3C7",
            strokeColorHex = "#292524",
            strokeWidthPx = 4f,
            backgroundColorHex = "#B31C1917",
            glowColorHex = "#F59E0B",
            glowRadiusPx = 6f,
            extrude3dDepthPx = 4f,
            extrude3dColorHex = "#0C0A09",
            letterSpacingEm = 0.06f,
            shadowEnabled = true,
            karaokeEnabled = false,
            karaokeHighlightHex = "#D97706",
            karaokeTextHex = "#FFFBEB",
            fadeInMs = 200L,
            fadeOutMs = 200L,
            textureStyle = TextTextureStyle.RETRO_PAPER_GRAIN.name,
            textAnimStyle = TextAnimationStyle.SLIDE_UP_BLUR.name,
            textAnimSpeed = 1.0f
        ),
        // Curated Built-In हिंदी (Hindi) Devanagari & Kinetic Hook Templates (Noto Sans Devanagari + 10 Active Word Styles)
        CaptionTemplatePreset(
            id = "hindi_crimson_pill",
            name = "हिंदी रील पिल (Pill Box)",
            category = "हिंदी (Hindi)",
            fontPreset = TextFontPreset.NOTO_DEVANAGARI.name,
            fontSizeSp = 54f,
            textColorHex = "#FFFFFF",
            strokeColorHex = "#0F172A",
            strokeWidthPx = 6f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#E11D48",
            glowRadiusPx = 6f,
            extrude3dDepthPx = 0f,
            extrude3dColorHex = "#00000000",
            letterSpacingEm = 0f,
            shadowEnabled = true,
            karaokeEnabled = true,
            karaokeHighlightHex = "#E11D48",
            karaokeTextHex = "#FFFFFF",
            fadeInMs = 140L,
            fadeOutMs = 140L,
            textureStyle = TextTextureStyle.SOLID.name,
            textAnimStyle = TextAnimationStyle.KARAOKE_PILL.name,
            textAnimSpeed = 1.0f,
            language = "hi",
            activeWordStyle = ActiveWordStyle.PILL_BOX.key,
            sampleText = "दिल से एडिट"
        ),
        CaptionTemplatePreset(
            id = "hindi_neon_shayari",
            name = "नीयन शायरी (Neon Glow)",
            category = "हिंदी (Hindi)",
            fontPreset = TextFontPreset.NOTO_DEVANAGARI.name,
            fontSizeSp = 52f,
            textColorHex = "#E0F2FE",
            strokeColorHex = "#0284C7",
            strokeWidthPx = 3f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#22D3EE",
            glowRadiusPx = 14f,
            extrude3dDepthPx = 0f,
            extrude3dColorHex = "#00000000",
            letterSpacingEm = 0f,
            shadowEnabled = true,
            karaokeEnabled = true,
            karaokeHighlightHex = "#22D3EE",
            karaokeTextHex = "#FFFFFF",
            fadeInMs = 160L,
            fadeOutMs = 160L,
            textureStyle = TextTextureStyle.HOLOGRAPHIC_GLASS.name,
            textAnimStyle = TextAnimationStyle.KARAOKE_PILL.name,
            textAnimSpeed = 1.0f,
            language = "hi",
            activeWordStyle = ActiveWordStyle.NEON_GLOW.key,
            sampleText = "सपने सच होंगे"
        ),
        CaptionTemplatePreset(
            id = "hindi_gold_color_pop",
            name = "गोल्डन हुक (Color Pop)",
            category = "हिंदी (Hindi)",
            fontPreset = TextFontPreset.NOTO_DEVANAGARI.name,
            fontSizeSp = 56f,
            textColorHex = "#FFFFFF",
            strokeColorHex = "#18181B",
            strokeWidthPx = 7f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#FACC15",
            glowRadiusPx = 8f,
            extrude3dDepthPx = 4f,
            extrude3dColorHex = "#09090B",
            letterSpacingEm = 0f,
            shadowEnabled = true,
            karaokeEnabled = true,
            karaokeHighlightHex = "#FACC15",
            karaokeTextHex = "#FACC15",
            fadeInMs = 120L,
            fadeOutMs = 120L,
            textureStyle = TextTextureStyle.LIQUID_GOLD_FOIL.name,
            textAnimStyle = TextAnimationStyle.KARAOKE_PILL.name,
            textAnimSpeed = 1.1f,
            language = "hi",
            activeWordStyle = ActiveWordStyle.COLOR_POP.key,
            sampleText = "कहानी शुरू"
        ),
        CaptionTemplatePreset(
            id = "hindi_scribble_viral",
            name = "वायरल रिंग (Scribble)",
            category = "हिंदी (Hindi)",
            fontPreset = TextFontPreset.NOTO_DEVANAGARI.name,
            fontSizeSp = 54f,
            textColorHex = "#FFFFFF",
            strokeColorHex = "#0F172A",
            strokeWidthPx = 6f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#00000000",
            glowRadiusPx = 0f,
            extrude3dDepthPx = 0f,
            extrude3dColorHex = "#00000000",
            letterSpacingEm = 0f,
            shadowEnabled = true,
            karaokeEnabled = true,
            karaokeHighlightHex = "#F43F5E",
            karaokeTextHex = "#FFF1F2",
            fadeInMs = 140L,
            fadeOutMs = 140L,
            textureStyle = TextTextureStyle.SOLID.name,
            textAnimStyle = TextAnimationStyle.KARAOKE_PILL.name,
            textAnimSpeed = 1.15f,
            language = "hi",
            activeWordStyle = ActiveWordStyle.SCRIBBLE_RING.key,
            sampleText = "ट्रेंडिंग कट"
        ),
        CaptionTemplatePreset(
            id = "kinetic_ransom_hook",
            name = "Ransom Tile Hook",
            category = "Kinetic Hooks",
            fontPreset = TextFontPreset.ANTON.name,
            fontSizeSp = 60f,
            textColorHex = "#FFFFFF",
            strokeColorHex = "#0F172A",
            strokeWidthPx = 6f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#00000000",
            glowRadiusPx = 0f,
            extrude3dDepthPx = 0f,
            extrude3dColorHex = "#00000000",
            letterSpacingEm = 0.04f,
            shadowEnabled = true,
            karaokeEnabled = true,
            karaokeHighlightHex = "#FACC15",
            karaokeTextHex = "#0F172A",
            fadeInMs = 100L,
            fadeOutMs = 100L,
            textureStyle = TextTextureStyle.SOLID.name,
            textAnimStyle = TextAnimationStyle.KARAOKE_PILL.name,
            textAnimSpeed = 1.2f,
            language = "kinetic",
            activeWordStyle = ActiveWordStyle.RANSOM_TILE.key,
            sampleText = "WAIT FOR IT"
        ),
        CaptionTemplatePreset(
            id = "kinetic_torn_paper",
            name = "Torn Paper Viral",
            category = "Kinetic Hooks",
            fontPreset = TextFontPreset.BEBAS_NEUE.name,
            fontSizeSp = 64f,
            textColorHex = "#F8FAFC",
            strokeColorHex = "#0F172A",
            strokeWidthPx = 5f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#00000000",
            glowRadiusPx = 0f,
            extrude3dDepthPx = 0f,
            extrude3dColorHex = "#00000000",
            letterSpacingEm = 0.03f,
            shadowEnabled = true,
            karaokeEnabled = true,
            karaokeHighlightHex = "#FEF3C7",
            karaokeTextHex = "#18181B",
            fadeInMs = 100L,
            fadeOutMs = 100L,
            textureStyle = TextTextureStyle.RETRO_PAPER_GRAIN.name,
            textAnimStyle = TextAnimationStyle.KARAOKE_PILL.name,
            textAnimSpeed = 1.15f,
            language = "kinetic",
            activeWordStyle = ActiveWordStyle.TORN_PAPER.key,
            sampleText = "STOP SCROLLING"
        ),
        CaptionTemplatePreset(
            id = "kinetic_sticker_stack",
            name = "Sticker Stack Pop",
            category = "Kinetic Hooks",
            fontPreset = TextFontPreset.MONTSERRAT.name,
            fontSizeSp = 58f,
            textColorHex = "#FFFFFF",
            strokeColorHex = "#0F172A",
            strokeWidthPx = 8f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#00000000",
            glowRadiusPx = 0f,
            extrude3dDepthPx = 4f,
            extrude3dColorHex = "#E11D48",
            letterSpacingEm = 0.02f,
            shadowEnabled = true,
            karaokeEnabled = true,
            karaokeHighlightHex = "#E11D48",
            karaokeTextHex = "#FFFFFF",
            fadeInMs = 100L,
            fadeOutMs = 100L,
            textureStyle = TextTextureStyle.MATTE_COMIC_INK.name,
            textAnimStyle = TextAnimationStyle.KARAOKE_PILL.name,
            textAnimSpeed = 1.25f,
            language = "kinetic",
            activeWordStyle = ActiveWordStyle.STICKER_STACK.key,
            sampleText = "NEXT LEVEL"
        ),
        CaptionTemplatePreset(
            id = "kinetic_underline_pro",
            name = "Electric Underline",
            category = "Kinetic Hooks",
            fontPreset = TextFontPreset.POPPINS.name,
            fontSizeSp = 56f,
            textColorHex = "#FFFFFF",
            strokeColorHex = "#0F172A",
            strokeWidthPx = 5f,
            backgroundColorHex = "#00000000",
            glowColorHex = "#22D3EE",
            glowRadiusPx = 8f,
            extrude3dDepthPx = 0f,
            extrude3dColorHex = "#00000000",
            letterSpacingEm = 0.02f,
            shadowEnabled = true,
            karaokeEnabled = true,
            karaokeHighlightHex = "#22D3EE",
            karaokeTextHex = "#22D3EE",
            fadeInMs = 120L,
            fadeOutMs = 120L,
            textureStyle = TextTextureStyle.SOLID.name,
            textAnimStyle = TextAnimationStyle.KARAOKE_PILL.name,
            textAnimSpeed = 1.15f,
            language = "kinetic",
            activeWordStyle = ActiveWordStyle.UNDERLINE.key,
            sampleText = "PRO CREATOR"
        )
    )

    val sampleHinglishLyrics = """
        Dil ki dhadkan bole aaj
        Sapne saare honge khaas
        Beat pe chalte jaayein hum
        Zuvio Cut har ek pal
    """.trimIndent()

    @Volatile
    private var cached: List<CaptionTemplatePreset>? = null

    fun load(context: Context): List<CaptionTemplatePreset> {
        cached?.let { return it }
        val json = runCatching {
            context.resources.openRawResource(R.raw.caption_templates)
                .bufferedReader().use { it.readText() }
        }.getOrDefault("[]")
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val type = Types.newParameterizedType(List::class.java, CaptionTemplatePreset::class.java)
        val adapter = moshi.adapter<List<CaptionTemplatePreset>>(type)
        val parsed = runCatching { adapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())
        val ordered = LinkedHashMap<String, CaptionTemplatePreset>()
        builtInCoreV1Presets.forEach { ordered[it.id] = it }
        parsed.forEach { ordered.putIfAbsent(it.id, it) }
        builtInCollagePresets.forEach { ordered.putIfAbsent(it.id, it) }
        val combined = ordered.values.toList()
        cached = combined
        return combined
    }
}

data class FilterPreset(
    val id: String,
    val name: String,
    val swatchArgb: Long,
    val grade: ColorGradeConfig
)

object FilterPresetCatalog {
    val presets: List<FilterPreset> = listOf(
        FilterPreset("original", "Original", 0xFF94A3B8L, ColorGradeConfig(filterPresetId = "original")),
        FilterPreset(
            "warm_sunset", "Warm Sunset", 0xFFF97316L,
            ColorGradeConfig(filterPresetId = "warm_sunset", temperature = 0.45f, saturation = 0.22f, contrast = 0.12f, highlights = 0.14f, vignette = 0.22f)
        ),
        FilterPreset(
            "moody_film", "Moody Film", 0xFF334155L,
            ColorGradeConfig(filterPresetId = "moody_film", contrast = 0.28f, saturation = -0.25f, shadows = -0.22f, fade = 0.18f, vignette = 0.35f, grain = 0.25f)
        ),
        FilterPreset(
            "bw_noir", "B&W Noir", 0xFF1E293BL,
            ColorGradeConfig(filterPresetId = "bw_noir", saturation = -1.0f, contrast = 0.45f, shadows = -0.18f, clarity = 0.35f, vignette = 0.45f, grain = 0.30f)
        ),
        FilterPreset(
            "oppenheimer", "Oppenheimer", 0xFFD97706L,
            ColorGradeConfig(filterPresetId = "oppenheimer", temperature = 0.38f, contrast = 0.42f, saturation = -0.18f, shadows = -0.28f, clarity = 0.40f, vignette = 0.42f, grain = 0.35f)
        ),
        FilterPreset(
            "golden_night", "Golden Night", 0xFFEAB308L,
            ColorGradeConfig(filterPresetId = "golden_night", brightness = -0.08f, temperature = 0.55f, contrast = 0.22f, brilliance = 0.18f, vignette = 0.30f)
        ),
        FilterPreset(
            "retro_print", "Retro Print", 0xFFD6A87CL,
            ColorGradeConfig(filterPresetId = "retro_print", fade = 0.32f, temperature = 0.26f, saturation = -0.15f, contrast = -0.08f, grain = 0.40f, vignette = 0.24f)
        ),
        FilterPreset(
            "vibrant_pop", "Vibrant Pop", 0xFFEC4899L,
            ColorGradeConfig(filterPresetId = "vibrant_pop", saturation = 0.45f, brilliance = 0.28f, contrast = 0.18f, clarity = 0.22f, sharpen = 0.30f)
        ),
        FilterPreset(
            "crystal_clear", "Crystal Clear", 0xFF38BDF8L,
            ColorGradeConfig(filterPresetId = "crystal_clear", clarity = 0.45f, sharpen = 0.55f, brilliance = 0.24f, contrast = 0.16f, temperature = -0.08f)
        ),
        FilterPreset(
            "sakura_pastel", "Sakura Pastel", 0xFFF9A2CAL,
            ColorGradeConfig(filterPresetId = "sakura_pastel", brightness = 0.12f, fade = 0.20f, temperature = 0.18f, hue = -14f, saturation = 0.14f)
        ),
        FilterPreset(
            "teal_orange", "Teal & Orange", 0xFF0D9488L,
            ColorGradeConfig(filterPresetId = "teal_orange", contrast = 0.26f, temperature = 0.24f, saturation = 0.25f, shadows = -0.15f, highlights = 0.15f, clarity = 0.20f)
        ),
        FilterPreset(
            "cyber_neon", "Cyber Neon", 0xFFA855F7L,
            ColorGradeConfig(filterPresetId = "cyber_neon", contrast = 0.34f, saturation = 0.52f, temperature = -0.35f, hue = 24f, vignette = 0.32f)
        ),
        FilterPreset(
            "kodak_portra", "Kodak Portra", 0xFFF59E0BL,
            ColorGradeConfig(filterPresetId = "kodak_portra", brightness = 0.06f, temperature = 0.22f, fade = 0.14f, saturation = 0.08f, shadows = 0.16f, grain = 0.18f)
        ),
        FilterPreset(
            "fuji_velvia", "Fuji Velvia", 0xFF10B981L,
            ColorGradeConfig(filterPresetId = "fuji_velvia", saturation = 0.42f, contrast = 0.25f, clarity = 0.25f, temperature = -0.06f)
        ),
        FilterPreset(
            "arctic_blue", "Arctic Blue", 0xFF60A5FAL,
            ColorGradeConfig(filterPresetId = "arctic_blue", temperature = -0.50f, brightness = 0.08f, contrast = 0.14f, saturation = -0.10f)
        ),
        FilterPreset(
            "vintage_sepia", "Vintage Sepia", 0xFF92400EL,
            ColorGradeConfig(filterPresetId = "vintage_sepia", saturation = -0.58f, temperature = 0.55f, fade = 0.26f, vignette = 0.38f, grain = 0.32f)
        ),
        FilterPreset(
            "matte_fade", "Matte Fade", 0xFF64748BL,
            ColorGradeConfig(filterPresetId = "matte_fade", fade = 0.42f, contrast = -0.14f, saturation = -0.16f, shadows = 0.18f)
        ),
        FilterPreset(
            "high_key", "High-Key Bright", 0xFFF8FAFC,
            ColorGradeConfig(filterPresetId = "high_key", brightness = 0.24f, brilliance = 0.32f, highlights = 0.22f, shadows = 0.25f, contrast = -0.05f)
        ),
        FilterPreset(
            "midnight_indigo", "Midnight Indigo", 0xFF3730A3L,
            ColorGradeConfig(filterPresetId = "midnight_indigo", brightness = -0.14f, temperature = -0.45f, contrast = 0.30f, vignette = 0.42f)
        ),
        FilterPreset(
            "emerald_cinema", "Emerald Cinema", 0xFF047857L,
            ColorGradeConfig(filterPresetId = "emerald_cinema", hue = 18f, contrast = 0.24f, shadows = -0.16f, saturation = -0.08f, vignette = 0.28f)
        ),
        FilterPreset(
            "peach_glow", "Peach Glow", 0xFFFB7185L,
            ColorGradeConfig(filterPresetId = "peach_glow", brightness = 0.10f, temperature = 0.32f, brilliance = 0.20f, fade = 0.12f, saturation = 0.16f)
        ),
        FilterPreset(
            "dramatic_chrome", "Dramatic Chrome", 0xFF475569L,
            ColorGradeConfig(filterPresetId = "dramatic_chrome", contrast = 0.48f, clarity = 0.48f, sharpen = 0.40f, saturation = -0.32f, vignette = 0.34f)
        )
    )
}
