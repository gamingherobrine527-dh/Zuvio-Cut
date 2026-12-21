package com.example.clipsplit.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val ClipSplitCrimson = Color(0xFFE11D48)

@Immutable
data class ClipSplitColorPalette(
    val background: Color,
    val foreground: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHigh: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorder: Color,
    val glassBorderStrong: Color,
    val glassBorderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val error: Color,
    val isDark: Boolean
)

private val ClipSplitDarkPalette = ClipSplitColorPalette(
    background = Color(0xFF000000),
    foreground = Color(0xFFFFFFFF),
    surface = Color(0xFF121212),
    surfaceElevated = Color(0xFF1E1E1E),
    surfaceHigh = Color(0xFF282828),
    glassFill = Color(0xB818181C),
    glassFillStrong = Color(0xDB202026),
    glassBorder = Color(0x29FFFFFF),
    glassBorderStrong = Color(0x52FFFFFF),
    glassBorderSubtle = Color(0x14FFFFFF),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFA1A1AA),
    error = Color(0xFFFF5C5C),
    isDark = true
)

private val ClipSplitLightPalette = ClipSplitColorPalette(
    background = Color(0xFFF8FAFC),
    foreground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF1F5F9),
    surfaceHigh = Color(0xFFE2E8F0),
    glassFill = Color(0xE8FFFFFF),
    glassFillStrong = Color(0xF5F1F5F9),
    glassBorder = Color(0x1F0F172A),
    glassBorderStrong = Color(0x330F172A),
    glassBorderSubtle = Color(0x120F172A),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    error = Color(0xFFDC2626),
    isDark = false
)

val LocalClipSplitColors = staticCompositionLocalOf { ClipSplitDarkPalette }

// Theme-synced semantic tokens consumed by all ClipSplit Studio screens & components.
// Automatically flip between crisp Light Mode and rich Dark Mode following Zuvio Cut's global theme toggle.
val FlowBlack: Color
    @Composable get() = LocalClipSplitColors.current.background

val FlowWhite: Color
    @Composable get() = LocalClipSplitColors.current.foreground

val FlowSurface: Color
    @Composable get() = LocalClipSplitColors.current.surface

val FlowSurfaceElevated: Color
    @Composable get() = LocalClipSplitColors.current.surfaceElevated

val FlowSurfaceHigh: Color
    @Composable get() = LocalClipSplitColors.current.surfaceHigh

val FlowGlassFill: Color
    @Composable get() = LocalClipSplitColors.current.glassFill

val FlowGlassFillStrong: Color
    @Composable get() = LocalClipSplitColors.current.glassFillStrong

val FlowGlassBorder: Color
    @Composable get() = LocalClipSplitColors.current.glassBorder

val FlowGlassBorderStrong: Color
    @Composable get() = LocalClipSplitColors.current.glassBorderStrong

val FlowGlassBorderSubtle: Color
    @Composable get() = LocalClipSplitColors.current.glassBorderSubtle

val FlowTextPrimary: Color
    @Composable get() = LocalClipSplitColors.current.textPrimary

val FlowTextSecondary: Color
    @Composable get() = LocalClipSplitColors.current.textSecondary

val FlowError: Color
    @Composable get() = LocalClipSplitColors.current.error

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val ClipSplitJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val ClipSplitMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private val ClipSplitDarkColorScheme = darkColorScheme(
    primary = ClipSplitCrimson,
    onPrimary = Color.White,
    secondary = Color.White,
    onSecondary = Color.Black,
    background = ClipSplitDarkPalette.background,
    onBackground = ClipSplitDarkPalette.textPrimary,
    surface = ClipSplitDarkPalette.surface,
    onSurface = ClipSplitDarkPalette.textPrimary,
    surfaceVariant = ClipSplitDarkPalette.surfaceElevated,
    onSurfaceVariant = ClipSplitDarkPalette.textSecondary,
    outline = ClipSplitDarkPalette.glassBorder,
    outlineVariant = ClipSplitDarkPalette.glassBorderSubtle,
    error = ClipSplitDarkPalette.error,
    onError = Color.Black
)

private val ClipSplitLightColorScheme = lightColorScheme(
    primary = ClipSplitCrimson,
    onPrimary = Color.White,
    secondary = Color(0xFF0F172A),
    onSecondary = Color.White,
    background = ClipSplitLightPalette.background,
    onBackground = ClipSplitLightPalette.textPrimary,
    surface = ClipSplitLightPalette.surface,
    onSurface = ClipSplitLightPalette.textPrimary,
    surfaceVariant = ClipSplitLightPalette.surfaceElevated,
    onSurfaceVariant = ClipSplitLightPalette.textSecondary,
    outline = ClipSplitLightPalette.glassBorder,
    outlineVariant = ClipSplitLightPalette.glassBorderSubtle,
    error = ClipSplitLightPalette.error,
    onError = Color.White
)

private val ClipSplitTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = ClipSplitJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = ClipSplitJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = ClipSplitJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = ClipSplitJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = ClipSplitJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = ClipSplitJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = ClipSplitMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp
    )
)

private val ClipSplitShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ClipSplitStudioTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) ClipSplitDarkPalette else ClipSplitLightPalette
    val colorScheme = if (darkTheme) ClipSplitDarkColorScheme else ClipSplitLightColorScheme
    CompositionLocalProvider(LocalClipSplitColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ClipSplitTypography,
            shapes = ClipSplitShapes,
            content = content
        )
    }
}
