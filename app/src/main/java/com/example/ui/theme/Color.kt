package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Static Obsidian Dark Studio Palette (used by DarkColorScheme & dark media overlays)
val ZuvioDarkObsidian = Color(0xFF0A0A0C)
val ZuvioDarkCharcoal = Color(0xFF141418)
val ZuvioDarkElevated = Color(0xFF1C1C23)
val ZuvioDarkSurfaceHigh = Color(0xFF24242E)
val ZuvioDarkBorder = Color(0xFF24242C)
val ZuvioDarkBorderStrong = Color(0xFF343442)
val ZuvioDarkSilver = Color(0xFFE2E8F0)
val ZuvioDarkSilverMuted = Color(0xFF94A3B8)
val ZuvioDarkCyan = Color(0xFF22D3EE)
val ZuvioDarkCyanContainer = Color(0xFF0B2F38)
val ZuvioDarkWarningBg = Color(0xFF2A0E14)
val ZuvioDarkWarningBorder = Color(0xFFDC2626)
val ZuvioDarkWarningText = Color(0xFFFECACA)

// Static Crisp White Mode Palette (Zuvio Cut Default)
val LightBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFF8FAFC)
val LightSurfaceVariant = Color(0xFFF1F5F9)
val LightSurfaceHigh = Color(0xFFE2E8F0)
val LightOnBackground = Color(0xFF0F172A)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF64748B)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineVariant = Color(0xFFE2E8F0)
val LightCyanAccent = Color(0xFF0891B2)
val LightCyanContainer = Color(0xFFCFFAFE)
val LightWarningBg = Color(0xFFFEF2F2)
val LightWarningBorder = Color(0xFFEF4444)
val LightWarningText = Color(0xFF991B1B)

// Brand Accents (consistent across White Mode & Dark Mode)
val ZuvioCrimson = Color(0xFFE11D48)
val ZuvioCrimsonBright = Color(0xFFEF4444)
val ZuvioCrimsonContainer = Color(0xFF3B0D18)
val ZuvioGreenScreen = Color(0xFF00FF00)

// Dark Mode aliases
val DarkBackground = ZuvioDarkObsidian
val DarkSurface = ZuvioDarkCharcoal
val DarkSurfaceVariant = ZuvioDarkElevated
val DarkSurfaceHigh = ZuvioDarkSurfaceHigh
val DarkOnBackground = ZuvioDarkSilver
val DarkOnSurface = ZuvioDarkSilver
val DarkOnSurfaceVariant = ZuvioDarkSilverMuted
val DarkOutline = ZuvioDarkBorderStrong
val DarkOutlineVariant = ZuvioDarkBorder

// Brand token aliases mapped to Zuvio Cut Crimson & Cyan
val BrandSkyLight = ZuvioCrimson
val BrandSkyContainerLight = Color(0xFFFFE4E9)
val BrandOnSkyContainerLight = Color(0xFF5C0A1E)

val BrandSkyDark = ZuvioCrimson
val BrandSkyContainerDark = ZuvioCrimsonContainer
val BrandOnSkyContainerDark = Color(0xFFFFD6DF)

val BrandSakuraLight = LightCyanAccent
val BrandSakuraContainerLight = LightCyanContainer
val BrandOnSakuraContainerLight = Color(0xFF083344)

val BrandSakuraDark = ZuvioDarkCyan
val BrandSakuraContainerDark = ZuvioDarkCyanContainer
val BrandOnSakuraContainerDark = Color(0xFFCFFAFE)

val BrandCoralLight = ZuvioCrimsonBright
val BrandCoralDark = ZuvioCrimsonBright

// Semantic Track Identity Colors
val TrackVideoColor = Color(0xFFE11D48)
val TrackOverlayColor = Color(0xFF0891B2)
val TrackTextColor = Color(0xFFF59E0B)
val TrackAudioColor = Color(0xFF14B8A6)

// Status Colors
val StatusDraftBgLight = Color(0xFFFEF3C7)
val StatusDraftFgLight = Color(0xFFB45309)
val StatusDraftBgDark = Color(0xFF33250B)
val StatusDraftFgDark = Color(0xFFFACC15)

val StatusCompletedBgLight = Color(0xFFDCFCE7)
val StatusCompletedFgLight = Color(0xFF15803D)
val StatusCompletedBgDark = Color(0xFF0E2F20)
val StatusCompletedFgDark = Color(0xFF4ADE80)

/**
 * Dynamic theme-reactive studio color palette provided by [ZuvioCutTheme].
 * Automatically adapts between Crisp White Mode (default) and Obsidian Dark Mode.
 */
@Immutable
data class ZuvioStudioPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val elevated: Color,
    val surfaceHigh: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentCyan: Color,
    val accentCyanContainer: Color,
    val warningBg: Color,
    val warningBorder: Color,
    val warningText: Color,
    val statusDraftBg: Color,
    val statusDraftFg: Color,
    val statusCompletedBg: Color,
    val statusCompletedFg: Color
)

val LightZuvioStudioPalette = ZuvioStudioPalette(
    isDark = false,
    background = LightBackground,
    surface = LightSurface,
    elevated = LightSurfaceVariant,
    surfaceHigh = LightSurfaceHigh,
    border = LightOutlineVariant,
    borderStrong = LightOutline,
    textPrimary = LightOnBackground,
    textSecondary = LightOnSurfaceVariant,
    accentCyan = LightCyanAccent,
    accentCyanContainer = LightCyanContainer,
    warningBg = LightWarningBg,
    warningBorder = LightWarningBorder,
    warningText = LightWarningText,
    statusDraftBg = StatusDraftBgLight,
    statusDraftFg = StatusDraftFgLight,
    statusCompletedBg = StatusCompletedBgLight,
    statusCompletedFg = StatusCompletedFgLight
)

val DarkZuvioStudioPalette = ZuvioStudioPalette(
    isDark = true,
    background = ZuvioDarkObsidian,
    surface = ZuvioDarkCharcoal,
    elevated = ZuvioDarkElevated,
    surfaceHigh = ZuvioDarkSurfaceHigh,
    border = ZuvioDarkBorder,
    borderStrong = ZuvioDarkBorderStrong,
    textPrimary = ZuvioDarkSilver,
    textSecondary = ZuvioDarkSilverMuted,
    accentCyan = ZuvioDarkCyan,
    accentCyanContainer = ZuvioDarkCyanContainer,
    warningBg = ZuvioDarkWarningBg,
    warningBorder = ZuvioDarkWarningBorder,
    warningText = ZuvioDarkWarningText,
    statusDraftBg = StatusDraftBgDark,
    statusDraftFg = StatusDraftFgDark,
    statusCompletedBg = StatusCompletedBgDark,
    statusCompletedFg = StatusCompletedFgDark
)

val LocalZuvioColors = staticCompositionLocalOf { LightZuvioStudioPalette }

// Theme-reactive Composable studio tokens so every Zuvio screen & drawer switches cleanly
val ZuvioObsidian: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.background

val ZuvioCharcoal: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.surface

val ZuvioElevated: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.elevated

val ZuvioSurfaceHigh: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.surfaceHigh

val ZuvioBorder: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.border

val ZuvioBorderStrong: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.borderStrong

val ZuvioSilver: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.textPrimary

val ZuvioSilverMuted: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.textSecondary

val ZuvioCyan: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.accentCyan

val ZuvioCyanContainer: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.accentCyanContainer

val ZuvioWarningBg: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.warningBg

val ZuvioWarningBorder: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.warningBorder

val ZuvioWarningText: Color
    @Composable @ReadOnlyComposable get() = LocalZuvioColors.current.warningText
