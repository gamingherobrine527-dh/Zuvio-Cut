package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

/**
 * Selectable full-screen background textures available from Profile -> Background.
 * Each texture can independently be toggled between Normal color and Black & White.
 */
enum class AppBackgroundTexture(
    val id: String,
    val title: String,
    val subtitle: String,
    val isDarkBase: Boolean,
    val attribution: String = ""
) {
    DEFAULT(
        id = "default",
        title = "Default",
        subtitle = "Follows app theme",
        isDarkBase = false
    ),
    CYAN_GRID(
        id = "cyan_grid",
        title = "Cyan Grid",
        subtitle = "Vertical cyan-purple lines",
        isDarkBase = false,
        attribution = "kencode7 • MIT"
    ),
    POLKA_GRID(
        id = "polka_grid",
        title = "Polka Dot Grid",
        subtitle = "Crisp minimal dot pattern",
        isDarkBase = false,
        attribution = "adilsarfraz02 • MIT"
    ),
    RGB_MATRIX(
        id = "rgb_matrix",
        title = "RGB Dot Matrix",
        subtitle = "Animated glowing dot field",
        isDarkBase = true,
        attribution = "SelfMadeSystem • MIT"
    ),
    NOTEBOOK(
        id = "notebook",
        title = "Notebook Paper",
        subtitle = "Ruled sheet & pink margin",
        isDarkBase = false,
        attribution = "artvelog • MIT"
    ),
    STARRY_NIGHT(
        id = "starry_night",
        title = "Starry Night",
        subtitle = "3-layer parallax starfield",
        isDarkBase = true,
        attribution = "sinful_9361 • MIT"
    ),
    GRADIENT_ASCII(
        id = "gradient_ascii",
        title = "Gradient ASCII",
        subtitle = "Interactive horizon glyphs",
        isDarkBase = false,
        attribution = "Interactive • Shader"
    );

    /**
     * Resolves whether foreground text drawn directly on this background should use dark ink
     * (true) or light ink (false) for crisp readability.
     */
    fun prefersDarkText(isAppDarkTheme: Boolean): Boolean = when (this) {
        DEFAULT -> !isAppDarkTheme
        CYAN_GRID, POLKA_GRID, NOTEBOOK -> true
        RGB_MATRIX, STARRY_NIGHT -> false
        GRADIENT_ASCII -> !isAppDarkTheme
    }

    companion object {
        fun fromId(id: String?): AppBackgroundTexture =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * Converts a color to perceptual luminance grayscale (equivalent to CSS `filter: grayscale(100%)`)
 * when [enabled] is true, ensuring consistent rendering across all Android API levels without
 * ever affecting foreground UI elements.
 */
fun Color.applyTextureGrayscale(enabled: Boolean): Color {
    if (!enabled) return this
    val luma = (0.2126f * red + 0.7152f * green + 0.0722f * blue).coerceIn(0f, 1f)
    return Color(red = luma, green = luma, blue = luma, alpha = alpha)
}

/**
 * Ambient composition local indicating the currently active background appearance so screens
 * can expose the texture layer transparently and maintain high-contrast header typography.
 */
@Immutable
data class ZuvioBackgroundUiState(
    val texture: AppBackgroundTexture = AppBackgroundTexture.DEFAULT,
    val isGrayscale: Boolean = false,
    val isCustomActive: Boolean = false,
    val prefersDarkHeaderText: Boolean = true
)

val LocalZuvioBackgroundState = compositionLocalOf { ZuvioBackgroundUiState() }
