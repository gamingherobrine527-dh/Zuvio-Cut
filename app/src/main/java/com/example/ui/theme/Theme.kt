package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZuvioLightColorScheme = lightColorScheme(
    primary = ZuvioCrimson,
    onPrimary = Color.White,
    primaryContainer = BrandSkyContainerLight,
    onPrimaryContainer = BrandOnSkyContainerLight,
    secondary = LightCyanAccent,
    onSecondary = Color.White,
    secondaryContainer = LightCyanContainer,
    onSecondaryContainer = BrandOnSakuraContainerLight,
    tertiary = ZuvioCrimsonBright,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightBackground,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightBackground,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightSurfaceHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val ZuvioDarkColorScheme = darkColorScheme(
    primary = ZuvioCrimson,
    onPrimary = Color.White,
    primaryContainer = ZuvioCrimsonContainer,
    onPrimaryContainer = Color(0xFFFFD6DF),
    secondary = ZuvioDarkCyan,
    onSecondary = Color(0xFF04262E),
    secondaryContainer = ZuvioDarkCyanContainer,
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = ZuvioCrimsonBright,
    onTertiary = Color.White,
    background = ZuvioDarkObsidian,
    onBackground = ZuvioDarkSilver,
    surface = ZuvioDarkCharcoal,
    onSurface = ZuvioDarkSilver,
    surfaceVariant = ZuvioDarkElevated,
    onSurfaceVariant = ZuvioDarkSilverMuted,
    surfaceContainerLowest = ZuvioDarkObsidian,
    surfaceContainerLow = ZuvioDarkCharcoal,
    surfaceContainer = ZuvioDarkElevated,
    surfaceContainerHigh = ZuvioDarkSurfaceHigh,
    outline = ZuvioDarkBorderStrong,
    outlineVariant = ZuvioDarkBorder,
    error = Color(0xFFEF4444),
    onError = Color.White
)

private val ZuvioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ZuvioCutTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ZuvioDarkColorScheme else ZuvioLightColorScheme
    val studioPalette = if (darkTheme) DarkZuvioStudioPalette else LightZuvioStudioPalette

    CompositionLocalProvider(LocalZuvioColors provides studioPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ZuvioShapes,
            content = content
        )
    }
}

@Composable
fun EditEverythingTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) = ZuvioCutTheme(darkTheme = darkTheme, content = content)
