package com.example.ui.editor.textdrawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClipAnimationConfig
import com.example.model.ClipAnimationStyle
import com.example.model.TextBackgroundMode
import com.example.model.TextOverlayConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class TextStyleSubTab(val label: String) {
    TEXT("Text"),
    BRAND_COLORS("Brand colors"),
    STROKE("Stroke"),
    GLOW("Glow"),
    BACKGROUND("Background"),
    SHADOW("Shadow"),
    CURVE("Curve")
}

private data class QuickAaPreset(
    val id: String,
    val label: String,
    val isNone: Boolean = false,
    val previewFill: Color,
    val previewBg: Color,
    val previewBorder: Color,
    val apply: (TextOverlayConfig) -> TextOverlayConfig
)

private val QuickAaPresets = listOf(
    QuickAaPreset(
        id = "none",
        label = "None",
        isNone = true,
        previewFill = Color.Transparent,
        previewBg = Color.Transparent,
        previewBorder = Color.Transparent,
        apply = { cfg ->
            cfg.copy(
                textColorArgb = 0xFFFFFFFFL,
                textOpacity = 1f,
                strokeWidthPx = 0f,
                glowRadiusPx = 0f,
                glowColorArgb = 0x00000000L,
                backgroundColorArgb = 0x00000000L,
                bgMode = TextBackgroundMode.NONE,
                shadowEnabled = false,
                curveAmount = 0f,
                templateId = null
            )
        }
    ),
    QuickAaPreset(
        id = "outlined",
        label = "Outline",
        previewFill = Color.White,
        previewBg = Color(0xFF1E293B),
        previewBorder = Color(0xFF0F172A),
        apply = { cfg ->
            cfg.copy(
                textColorArgb = 0xFFFFFFFFL,
                textOpacity = 1f,
                strokeColorArgb = 0xFF000000L,
                strokeWidthPx = 9f,
                strokeOpacity = 1f,
                glowRadiusPx = 0f,
                bgMode = TextBackgroundMode.NONE,
                backgroundColorArgb = 0x00000000L,
                shadowEnabled = true
            )
        }
    ),
    QuickAaPreset(
        id = "filled_box",
        label = "Box",
        previewFill = Color.Black,
        previewBg = Color.White,
        previewBorder = Color(0xFFE2E8F0),
        apply = { cfg ->
            cfg.copy(
                textColorArgb = 0xFF0F172AL,
                textOpacity = 1f,
                strokeWidthPx = 0f,
                glowRadiusPx = 0f,
                bgMode = TextBackgroundMode.ROUNDED_BOX,
                backgroundColorArgb = 0xFFFFFFFFL,
                bgOpacity = 1f,
                shadowEnabled = false
            )
        }
    ),
    QuickAaPreset(
        id = "yellow_bold",
        label = "Yellow",
        previewFill = Color(0xFFFACC15),
        previewBg = Color(0xFF18181B),
        previewBorder = Color(0xFF000000),
        apply = { cfg ->
            cfg.copy(
                textColorArgb = 0xFFFACC15L,
                textOpacity = 1f,
                strokeColorArgb = 0xFF000000L,
                strokeWidthPx = 10f,
                strokeOpacity = 1f,
                glowRadiusPx = 0f,
                bgMode = TextBackgroundMode.NONE,
                backgroundColorArgb = 0x00000000L,
                shadowEnabled = true,
                shadowOpacity = 0.8f
            )
        }
    ),
    QuickAaPreset(
        id = "red_pill",
        label = "Red Pill",
        previewFill = Color.White,
        previewBg = Color(0xFFEF4444),
        previewBorder = Color(0xFFEF4444),
        apply = { cfg ->
            cfg.copy(
                textColorArgb = 0xFFFFFFFFL,
                textOpacity = 1f,
                strokeWidthPx = 0f,
                glowRadiusPx = 0f,
                bgMode = TextBackgroundMode.HUGGED_LINE,
                backgroundColorArgb = 0xFFEF4444L,
                bgOpacity = 1f,
                shadowEnabled = false
            )
        }
    ),
    QuickAaPreset(
        id = "shadow_pop",
        label = "Shadow",
        previewFill = Color.White,
        previewBg = Color(0xFF334155),
        previewBorder = Color(0xFF475569),
        apply = { cfg ->
            cfg.copy(
                textColorArgb = 0xFFFFFFFFL,
                textOpacity = 1f,
                strokeWidthPx = 0f,
                glowRadiusPx = 0f,
                bgMode = TextBackgroundMode.NONE,
                backgroundColorArgb = 0x00000000L,
                shadowEnabled = true,
                shadowColorArgb = 0xFF000000L,
                shadowOpacity = 0.92f,
                shadowBlurPx = 12f,
                shadowDistancePx = 8f,
                shadowAngleDeg = 45f
            )
        }
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextStylesTab(
    palette: TextDrawerPalette,
    config: TextOverlayConfig,
    activeSubTab: TextStyleSubTab,
    brandColors: List<Long>,
    onSelectSubTab: (TextStyleSubTab) -> Unit,
    onUpdateConfig: ((TextOverlayConfig) -> TextOverlayConfig) -> Unit,
    onOpenColorWheelForSubTab: (TextStyleSubTab) -> Unit,
    onOpenAddBrandColor: () -> Unit,
    onRemoveBrandColor: (Long) -> Unit,
    onRequestEyedropper: (TextStyleSubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandBackgroundOffsets by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Top Quick-Style "Aa" Horizontal Strip (starts with None Ø)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickAaPresets.forEach { preset ->
                Surface(
                    onClick = { onUpdateConfig(preset.apply) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (preset.isNone) palette.surfaceBg else preset.previewBg,
                    border = BorderStroke(1.dp, if (preset.isNone) palette.border else preset.previewBorder),
                    modifier = Modifier
                        .size(width = 58.dp, height = 46.dp)
                        .testTag("quick_style_${preset.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (preset.isNone) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = "Reset style",
                                tint = palette.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = "Aa",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.previewFill
                            )
                        }
                    }
                }
            }
        }

        // 2. Style Sub-Tab Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextStyleSubTab.entries.forEach { sub ->
                val selected = activeSubTab == sub
                Surface(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectSubTab(sub) }
                        .testTag("style_subtab_${sub.name.lowercase()}"),
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) palette.accent else palette.surfaceBg,
                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sub.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else palette.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 3. Active Sub-Tab Controls
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceBg,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (activeSubTab) {
                    TextStyleSubTab.TEXT -> {
                        DrawerColorPickerRow(
                            palette = palette,
                            selectedArgb = config.textColorArgb,
                            showNoneOption = false,
                            onEyedropperClick = { onRequestEyedropper(TextStyleSubTab.TEXT) },
                            onColorWheelClick = { onOpenColorWheelForSubTab(TextStyleSubTab.TEXT) },
                            onSelectColor = { c -> onUpdateConfig { it.copy(textColorArgb = c) } }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Size",
                            value = config.fontSizeSp,
                            valueRange = 16f..140f,
                            valueLabel = "${config.fontSizeSp.roundToInt()} sp",
                            onValueChange = { v -> onUpdateConfig { it.copy(fontSizeSp = v) } }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Opacity",
                            value = config.textOpacity,
                            valueRange = 0f..1f,
                            valueLabel = formatPercent(config.textOpacity),
                            onValueChange = { v -> onUpdateConfig { it.copy(textOpacity = v) } }
                        )
                    }

                    TextStyleSubTab.BRAND_COLORS -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Saved Brand Palette",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Tap a color to apply or + to save a new hex",
                                    fontSize = 11.sp,
                                    color = palette.textMuted
                                )
                            }
                            Surface(
                                onClick = onOpenAddBrandColor,
                                shape = RoundedCornerShape(10.dp),
                                color = palette.accent,
                                modifier = Modifier.testTag("brand_color_add_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add brand color",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Add",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        if (brandColors.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No brand colors yet. Tap + Add to save one.",
                                    fontSize = 12.sp,
                                    color = palette.textMuted
                                )
                            }
                        } else {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                brandColors.forEach { argb ->
                                    val selected = (config.textColorArgb and 0xFFFFFFL) == (argb and 0xFFFFFFL)
                                    Box(modifier = Modifier.size(48.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color(argb.toInt()))
                                                .border(
                                                    width = if (selected) 2.5.dp else 1.dp,
                                                    color = if (selected) palette.accent else palette.border,
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    onUpdateConfig { it.copy(textColorArgb = argb) }
                                                }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                                .clickable { onRemoveBrandColor(argb) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove brand color",
                                                tint = Color.White,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TextStyleSubTab.STROKE -> {
                        DrawerColorPickerRow(
                            palette = palette,
                            selectedArgb = if (config.strokeWidthPx <= 0.1f) 0L else config.strokeColorArgb,
                            showNoneOption = true,
                            onSelectNone = { onUpdateConfig { it.copy(strokeWidthPx = 0f) } },
                            onEyedropperClick = { onRequestEyedropper(TextStyleSubTab.STROKE) },
                            onColorWheelClick = { onOpenColorWheelForSubTab(TextStyleSubTab.STROKE) },
                            onSelectColor = { c ->
                                onUpdateConfig {
                                    it.copy(
                                        strokeColorArgb = c,
                                        strokeWidthPx = if (it.strokeWidthPx < 1f) 6f else it.strokeWidthPx
                                    )
                                }
                            }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Thickness",
                            value = config.strokeWidthPx,
                            valueRange = 0f..24f,
                            valueLabel = "${config.strokeWidthPx.roundToInt()} px",
                            onValueChange = { v -> onUpdateConfig { it.copy(strokeWidthPx = v) } }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Opacity",
                            value = config.strokeOpacity,
                            valueRange = 0f..1f,
                            valueLabel = formatPercent(config.strokeOpacity),
                            onValueChange = { v -> onUpdateConfig { it.copy(strokeOpacity = v) } }
                        )
                    }

                    TextStyleSubTab.GLOW -> {
                        DrawerColorPickerRow(
                            palette = palette,
                            selectedArgb = if (config.glowRadiusPx <= 0.1f) 0L else config.glowColorArgb,
                            showNoneOption = true,
                            onSelectNone = {
                                onUpdateConfig { it.copy(glowRadiusPx = 0f, glowColorArgb = 0x00000000L) }
                            },
                            onEyedropperClick = { onRequestEyedropper(TextStyleSubTab.GLOW) },
                            onColorWheelClick = { onOpenColorWheelForSubTab(TextStyleSubTab.GLOW) },
                            onSelectColor = { c ->
                                onUpdateConfig {
                                    it.copy(
                                        glowColorArgb = c,
                                        glowRadiusPx = if (it.glowRadiusPx < 2f) 18f else it.glowRadiusPx
                                    )
                                }
                            }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Intensity",
                            value = config.glowIntensity,
                            valueRange = 0f..1f,
                            valueLabel = formatPercent(config.glowIntensity),
                            onValueChange = { v -> onUpdateConfig { it.copy(glowIntensity = v) } }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Range",
                            value = config.glowRadiusPx,
                            valueRange = 0f..48f,
                            valueLabel = "${config.glowRadiusPx.roundToInt()} px",
                            onValueChange = { v ->
                                onUpdateConfig {
                                    it.copy(
                                        glowRadiusPx = v,
                                        glowColorArgb = if (v > 0.5f && (it.glowColorArgb ushr 24) == 0L) 0xFF22D3EEL else it.glowColorArgb
                                    )
                                }
                            }
                        )
                    }

                    TextStyleSubTab.BACKGROUND -> {
                        DrawerColorPickerRow(
                            palette = palette,
                            selectedArgb = if (config.bgMode == TextBackgroundMode.NONE) 0L else config.backgroundColorArgb,
                            showNoneOption = true,
                            onSelectNone = {
                                onUpdateConfig {
                                    it.copy(bgMode = TextBackgroundMode.NONE, backgroundColorArgb = 0x00000000L)
                                }
                            },
                            onEyedropperClick = { onRequestEyedropper(TextStyleSubTab.BACKGROUND) },
                            onColorWheelClick = { onOpenColorWheelForSubTab(TextStyleSubTab.BACKGROUND) },
                            onSelectColor = { c ->
                                onUpdateConfig {
                                    it.copy(
                                        backgroundColorArgb = c,
                                        bgMode = if (it.bgMode == TextBackgroundMode.NONE) TextBackgroundMode.ROUNDED_BOX else it.bgMode
                                    )
                                }
                            }
                        )

                        // Mode Toggle Chips: None / Rounded Box / Hugged Line
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextBackgroundMode.entries.forEach { mode ->
                                val selected = config.bgMode == mode
                                Surface(
                                    onClick = {
                                        onUpdateConfig {
                                            it.copy(
                                                bgMode = mode,
                                                backgroundColorArgb = if (mode != TextBackgroundMode.NONE && (it.backgroundColorArgb ushr 24) == 0L) {
                                                    0xFF000000L
                                                } else if (mode == TextBackgroundMode.NONE) {
                                                    0x00000000L
                                                } else {
                                                    it.backgroundColorArgb
                                                }
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) palette.accent else palette.sheetBg,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                        Text(
                                            text = mode.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        DrawerSliderRow(
                            palette = palette,
                            label = "Opacity",
                            value = config.bgOpacity,
                            valueRange = 0f..1f,
                            valueLabel = formatPercent(config.bgOpacity),
                            onValueChange = { v -> onUpdateConfig { it.copy(bgOpacity = v) } }
                        )

                        // Expandable fine-tuning: Height, Width, Y-offset, X-offset
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expandBackgroundOffsets = !expandBackgroundOffsets }
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Size & Offset (Height, Width, X, Y)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Icon(
                                imageVector = if (expandBackgroundOffsets) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle background size and offset sliders",
                                tint = palette.textMuted
                            )
                        }
                        AnimatedVisibility(visible = expandBackgroundOffsets) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DrawerSliderRow(
                                    palette = palette,
                                    label = "Height",
                                    value = config.bgHeightPad,
                                    valueRange = 0f..40f,
                                    valueLabel = "${config.bgHeightPad.roundToInt()} px",
                                    onValueChange = { v -> onUpdateConfig { it.copy(bgHeightPad = v) } }
                                )
                                DrawerSliderRow(
                                    palette = palette,
                                    label = "Width",
                                    value = config.bgWidthPad,
                                    valueRange = 0f..64f,
                                    valueLabel = "${config.bgWidthPad.roundToInt()} px",
                                    onValueChange = { v -> onUpdateConfig { it.copy(bgWidthPad = v) } }
                                )
                                DrawerSliderRow(
                                    palette = palette,
                                    label = "Y-offset",
                                    value = config.bgOffsetY,
                                    valueRange = -60f..60f,
                                    valueLabel = "${config.bgOffsetY.roundToInt()} px",
                                    onValueChange = { v -> onUpdateConfig { it.copy(bgOffsetY = v) } }
                                )
                                DrawerSliderRow(
                                    palette = palette,
                                    label = "X-offset",
                                    value = config.bgOffsetX,
                                    valueRange = -60f..60f,
                                    valueLabel = "${config.bgOffsetX.roundToInt()} px",
                                    onValueChange = { v -> onUpdateConfig { it.copy(bgOffsetX = v) } }
                                )
                            }
                        }
                    }

                    TextStyleSubTab.SHADOW -> {
                        val rad = config.shadowAngleDeg * (PI / 180.0)
                        val ox = (cos(rad) * config.shadowDistancePx).roundToInt()
                        val oy = (sin(rad) * config.shadowDistancePx).roundToInt()
                        DrawerColorPickerRow(
                            palette = palette,
                            selectedArgb = if (!config.shadowEnabled) 0L else config.shadowColorArgb,
                            showNoneOption = true,
                            onSelectNone = { onUpdateConfig { it.copy(shadowEnabled = false) } },
                            onEyedropperClick = { onRequestEyedropper(TextStyleSubTab.SHADOW) },
                            onColorWheelClick = { onOpenColorWheelForSubTab(TextStyleSubTab.SHADOW) },
                            onSelectColor = { c ->
                                onUpdateConfig { it.copy(shadowEnabled = true, shadowColorArgb = c) }
                            }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Opacity",
                            value = config.shadowOpacity,
                            valueRange = 0f..1f,
                            valueLabel = formatPercent(config.shadowOpacity),
                            onValueChange = { v ->
                                onUpdateConfig { it.copy(shadowEnabled = true, shadowOpacity = v) }
                            }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Blur",
                            value = config.shadowBlurPx,
                            valueRange = 0f..32f,
                            valueLabel = "${config.shadowBlurPx.roundToInt()} px",
                            onValueChange = { v ->
                                onUpdateConfig { it.copy(shadowEnabled = true, shadowBlurPx = v) }
                            }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Distance",
                            value = config.shadowDistancePx,
                            valueRange = 0f..32f,
                            valueLabel = "${config.shadowDistancePx.roundToInt()} px",
                            onValueChange = { v ->
                                onUpdateConfig { it.copy(shadowEnabled = true, shadowDistancePx = v) }
                            }
                        )
                        DrawerSliderRow(
                            palette = palette,
                            label = "Angle",
                            value = config.shadowAngleDeg,
                            valueRange = -180f..180f,
                            valueLabel = "${config.shadowAngleDeg.roundToInt()}° (X:$ox Y:$oy)",
                            onValueChange = { v ->
                                onUpdateConfig { it.copy(shadowEnabled = true, shadowAngleDeg = v) }
                            }
                        )
                    }

                    TextStyleSubTab.CURVE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Arc Text Bend",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            TextButton(
                                onClick = { onUpdateConfig { it.copy(curveAmount = 0f) } },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Reset", color = palette.accent, fontSize = 12.sp)
                            }
                        }
                        DrawerSliderRow(
                            palette = palette,
                            label = "Curve",
                            value = config.curveAmount,
                            valueRange = -100f..100f,
                            valueLabel = "${config.curveAmount.roundToInt()}%",
                            onValueChange = { v -> onUpdateConfig { it.copy(curveAmount = v) } }
                        )
                        Text(
                            text = "Slide left to arch downward or right to bend upward.",
                            fontSize = 11.sp,
                            color = palette.textMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TextEffectsEmptyTab(
    palette: TextDrawerPalette,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = palette.surfaceBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = "Effects coming soon",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = "Effects will be added in a future update.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

private enum class TextAnimSlot(val label: String) {
    IN("In"),
    OUT("Out"),
    LOOP("Loop")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextAnimationsReuseTab(
    palette: TextDrawerPalette,
    animationConfig: ClipAnimationConfig,
    onUpdateAnimation: ((ClipAnimationConfig) -> ClipAnimationConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSlot by remember { mutableStateOf(TextAnimSlot.IN) }

    val selectedStyle = when (activeSlot) {
        TextAnimSlot.IN -> animationConfig.inStyle
        TextAnimSlot.OUT -> animationConfig.outStyle
        TextAnimSlot.LOOP -> animationConfig.comboStyle
    }
    val selectedDurationMs = when (activeSlot) {
        TextAnimSlot.IN -> animationConfig.inDurationMs
        TextAnimSlot.OUT -> animationConfig.outDurationMs
        TextAnimSlot.LOOP -> animationConfig.comboDurationMs
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // In / Out / Loop sub-tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextAnimSlot.entries.forEach { slot ->
                val active = activeSlot == slot
                Surface(
                    onClick = { activeSlot = slot },
                    shape = RoundedCornerShape(18.dp),
                    color = if (active) palette.accent else palette.surfaceBg,
                    border = BorderStroke(1.dp, if (active) palette.accent else palette.border),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("text_anim_slot_${slot.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = slot.label,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) Color.White else palette.textPrimary
                        )
                    }
                }
            }
        }

        // Reuse existing ClipAnimationStyle presets
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClipAnimationStyle.entries.forEach { style ->
                val selected = selectedStyle == style
                Surface(
                    onClick = {
                        onUpdateAnimation { prev ->
                            when (activeSlot) {
                                TextAnimSlot.IN -> prev.copy(inStyle = style)
                                TextAnimSlot.OUT -> prev.copy(outStyle = style)
                                TextAnimSlot.LOOP -> prev.copy(comboStyle = style)
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) palette.accentSoft else palette.surfaceBg,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) palette.accent else palette.border
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("text_anim_style_${style.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (style == ClipAnimationStyle.NONE) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = if (selected) palette.accent else palette.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = if (selected) palette.accent else palette.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = style.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) palette.accent else palette.textPrimary
                        )
                    }
                }
            }
        }

        // Duration Slider
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceBg,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Box(modifier = Modifier.padding(12.dp)) {
                val range = if (activeSlot == TextAnimSlot.LOOP) 400f..3000f else 150f..2000f
                DrawerSliderRow(
                    palette = palette,
                    label = "${activeSlot.label} Duration",
                    value = selectedDurationMs.toFloat(),
                    valueRange = range,
                    valueLabel = "${"%.2f".format(selectedDurationMs / 1000f)}s",
                    onValueChange = { ms ->
                        val v = ms.toLong()
                        onUpdateAnimation { prev ->
                            when (activeSlot) {
                                TextAnimSlot.IN -> prev.copy(inDurationMs = v)
                                TextAnimSlot.OUT -> prev.copy(outDurationMs = v)
                                TextAnimSlot.LOOP -> prev.copy(comboDurationMs = v)
                            }
                        }
                    }
                )
            }
        }
    }
}
