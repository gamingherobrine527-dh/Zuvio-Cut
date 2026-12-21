package com.example.ui.editor.textdrawer

import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.TextFontPreset
import java.io.File
import kotlin.math.roundToInt

/**
 * Explicit theme-synced palette for the CapCut-style Draggable Text/Caption Edit Drawer.
 * Light Mode: #FFFFFF / #F8FAFC / #0F172A / #E2E8F0
 * Dark Mode:  #18181B / #27272A / #FFFFFF / #3F3F46
 */
@Immutable
data class TextDrawerPalette(
    val sheetBg: Color,
    val surfaceBg: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val border: Color,
    val accent: Color,
    val accentSoft: Color,
    val grabber: Color,
    val isDark: Boolean
)

@Composable
fun rememberTextDrawerPalette(): TextDrawerPalette {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (isDark) {
        TextDrawerPalette(
            sheetBg = Color(0xFF18181B),
            surfaceBg = Color(0xFF27272A),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFFA1A1AA),
            border = Color(0xFF3F3F46),
            accent = Color(0xFFE11D48),
            accentSoft = Color(0x33E11D48),
            grabber = Color(0xFF71717A),
            isDark = true
        )
    } else {
        TextDrawerPalette(
            sheetBg = Color(0xFFFFFFFF),
            surfaceBg = Color(0xFFF8FAFC),
            textPrimary = Color(0xFF0F172A),
            textMuted = Color(0xFF64748B),
            border = Color(0xFFE2E8F0),
            accent = Color(0xFFE11D48),
            accentSoft = Color(0x1AE11D48),
            grabber = Color(0xFFCBD5E1),
            isDark = false
        )
    }
}

val SharedPresetSwatches: List<Long> = listOf(
    0xFFFFFFFFL, // White
    0xFFCBD5E1L, // Light Gray
    0xFF94A3B8L, // Gray
    0xFF475569L, // Dark Gray
    0xFF000000L, // Black
    0xFFFACC15L, // Yellow
    0xFFEF4444L, // Red
    0xFF2563EBL  // Blue
)

data class BundledFontEntry(
    val preset: TextFontPreset,
    val displayName: String,
    val categories: Set<String>
)

val FontCategoryPills: List<String> = listOf(
    "Trending",
    "Brand fonts",
    "Cursive",
    "Bold",
    "Highlighted",
    "Heading",
    "Subheading",
    "Corporate",
    "Handwriting",
    "Classic"
)

val BundledFontCatalog: List<BundledFontEntry> = listOf(
    BundledFontEntry(TextFontPreset.SYSTEM, "System", setOf("Trending", "Corporate", "Subheading")),
    BundledFontEntry(TextFontPreset.ANTON, "Anton", setOf("Trending", "Bold", "Highlighted", "Heading")),
    BundledFontEntry(TextFontPreset.BEBAS_NEUE, "Bebas Neue", setOf("Trending", "Bold", "Heading")),
    BundledFontEntry(TextFontPreset.POPPINS, "Poppins", setOf("Trending", "Brand fonts", "Subheading", "Corporate")),
    BundledFontEntry(TextFontPreset.OSWALD, "Oswald", setOf("Trending", "Bold", "Heading", "Highlighted")),
    BundledFontEntry(TextFontPreset.PLAYFAIR_DISPLAY, "Playfair Display", setOf("Trending", "Classic", "Heading")),
    BundledFontEntry(TextFontPreset.GREAT_VIBES, "Great Vibes", setOf("Cursive", "Handwriting", "Classic")),
    BundledFontEntry(TextFontPreset.PACIFICO, "Pacifico", setOf("Trending", "Cursive", "Handwriting", "Highlighted")),
    BundledFontEntry(TextFontPreset.MONTSERRAT, "Montserrat", setOf("Trending", "Brand fonts", "Bold", "Corporate", "Subheading")),
    BundledFontEntry(TextFontPreset.BALOO_2, "Baloo 2", setOf("Trending", "Highlighted", "Bold", "Handwriting")),
    BundledFontEntry(TextFontPreset.INTER, "Inter", setOf("Brand fonts", "Corporate", "Subheading")),
    BundledFontEntry(TextFontPreset.OUTFIT_BOLD, "Outfit", setOf("Brand fonts", "Heading", "Subheading")),
    BundledFontEntry(TextFontPreset.SYNE, "Syne", setOf("Bold", "Highlighted", "Heading")),
    BundledFontEntry(TextFontPreset.JETBRAINS_MONO, "JetBrains Mono", setOf("Corporate", "Subheading", "Classic")),
    BundledFontEntry(TextFontPreset.NOTO_DEVANAGARI, "Noto Devanagari", setOf("Trending", "Classic", "Subheading"))
)

fun fontFamilyForPreset(preset: TextFontPreset): FontFamily = when (preset) {
    TextFontPreset.SYSTEM -> FontFamily.SansSerif
    TextFontPreset.INTER -> FontFamily(Font(R.font.inter))
    TextFontPreset.MONTSERRAT -> FontFamily(Font(R.font.montserrat))
    TextFontPreset.BEBAS_NEUE -> FontFamily(Font(R.font.bebas_neue))
    TextFontPreset.ANTON -> FontFamily(Font(R.font.anton))
    TextFontPreset.POPPINS -> FontFamily(Font(R.font.poppins))
    TextFontPreset.OSWALD -> FontFamily(Font(R.font.oswald))
    TextFontPreset.SYNE -> FontFamily(Font(R.font.syne))
    TextFontPreset.OUTFIT_BOLD -> FontFamily(Font(R.font.outfit))
    TextFontPreset.PLAYFAIR_DISPLAY -> FontFamily(Font(R.font.playfair_display))
    TextFontPreset.GREAT_VIBES -> FontFamily(Font(R.font.great_vibes))
    TextFontPreset.PACIFICO -> FontFamily(Font(R.font.pacifico))
    TextFontPreset.BALOO_2 -> FontFamily(Font(R.font.baloo_2))
    TextFontPreset.JETBRAINS_MONO -> FontFamily(Font(R.font.jetbrains_mono))
    TextFontPreset.NOTO_DEVANAGARI -> FontFamily(Font(R.font.noto_sans_devanagari))
}

fun fontFamilyFromCustomPath(path: String?): FontFamily? {
    if (path.isNullOrBlank()) return null
    val f = File(path)
    if (!f.exists() || f.length() <= 0L) return null
    return runCatching {
        val tf = Typeface.createFromFile(f)
        FontFamily(tf)
    }.getOrNull()
}

/**
 * Shared CapCut-style Color Picker Row across Text, Stroke, Glow, Background, and Shadow sub-tabs:
 * [None (Ø)] + [Eyedropper] + [Rainbow Color Wheel] + 8 Preset Swatches.
 */
@Composable
fun DrawerColorPickerRow(
    palette: TextDrawerPalette,
    selectedArgb: Long,
    showNoneOption: Boolean,
    onSelectNone: () -> Unit = {},
    onEyedropperClick: () -> Unit,
    onColorWheelClick: () -> Unit,
    onSelectColor: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val isNoneSelected = (selectedArgb ushr 24) == 0L
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showNoneOption) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceBg)
                    .border(
                        width = if (isNoneSelected) 2.2.dp else 1.dp,
                        color = if (isNoneSelected) palette.accent else palette.border,
                        shape = CircleShape
                    )
                    .clickable { onSelectNone() }
                    .testTag("drawer_color_none"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = "None",
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Eyedropper button
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(32.dp)
                .clip(CircleShape)
                .background(palette.surfaceBg)
                .border(1.dp, palette.border, CircleShape)
                .clickable { onEyedropperClick() }
                .testTag("drawer_color_eyedropper"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Colorize,
                contentDescription = "Pick color from frame",
                tint = palette.textPrimary,
                modifier = Modifier.size(17.dp)
            )
        }

        // Rainbow Color Wheel button
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(32.dp)
                .clip(CircleShape)
                .border(1.5.dp, palette.border, CircleShape)
                .clickable { onColorWheelClick() }
                .testTag("drawer_color_wheel")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color(0xFFFF0000),
                            Color(0xFFFFFF00),
                            Color(0xFF00FF00),
                            Color(0xFF00FFFF),
                            Color(0xFF0000FF),
                            Color(0xFFFF00FF),
                            Color(0xFFFF0000)
                        )
                    )
                )
                drawCircle(color = Color.White, radius = size.minDimension * 0.16f)
            }
        }

        // Standard preset swatches
        SharedPresetSwatches.forEach { swatchArgb ->
            val selected = !isNoneSelected && (selectedArgb and 0xFFFFFFL) == (swatchArgb and 0xFFFFFFL)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(swatchArgb.toInt()))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) palette.accent else palette.border,
                        shape = CircleShape
                    )
                    .clickable { onSelectColor(swatchArgb) }
            )
        }
    }
}

@Composable
fun DrawerSliderRow(
    palette: TextDrawerPalette,
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = palette.surfaceBg,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Text(
                    text = valueLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textMuted,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        )
    }
}

fun formatPercent(fraction: Float): String = "${(fraction.coerceIn(0f, 1f) * 100f).roundToInt()}%"
