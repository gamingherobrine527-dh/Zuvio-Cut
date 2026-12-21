package com.example.ui.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AspectRatioPreset
import com.example.model.BackgroundBlurPreset
import com.example.model.BackgroundGradientPreset
import com.example.model.CanvasBackgroundConfig
import com.example.model.CanvasBackgroundType
import com.example.model.ClipCropConfig
import com.example.model.ClipMaskShape
import com.example.ui.icons.StudioIcons
import kotlin.math.roundToInt

private val SOLID_BG_SWATCHES = listOf(
    "Obsidian" to 0xFF111827L,
    "Pure Black" to 0xFF000000L,
    "Pure White" to 0xFFFFFFFFL,
    "Sky Blue" to 0xFF38BDF8L,
    "Sakura" to 0xFFF472B6L,
    "Indigo" to 0xFF4F46E5L,
    "Emerald" to 0xFF10B981L,
    "Amber" to 0xFFF59E0BL,
    "Crimson" to 0xFFEF4444L,
    "Cream" to 0xFFFEF3C7L,
    "Slate" to 0xFF334155L,
    "Lavender" to 0xFFC084FCL
)

/**
 * CapCut-style Background Tool Panel with Apply-to-All toggle and 3 tabs:
 * - Color (solid swatches + custom HSV color picker)
 * - Gradient (multi-stop studio gradients: Sky-to-Pink, Midnight, Sunset, Neon, Pastel, Aurora, Obsidian Gold)
 * - Blur (4 intensity presets: Subtle, Medium, Strong, Ultra rendering a zoomed blurred video backdrop)
 */
@Composable
fun BackgroundToolDrawer(
    currentBackground: CanvasBackgroundConfig,
    applyToAll: Boolean,
    onSetApplyToAll: (Boolean) -> Unit,
    onUpdateBackground: (applyToAll: Boolean, (CanvasBackgroundConfig) -> CanvasBackgroundConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(currentBackground.type) {
        mutableIntStateOf(
            when (currentBackground.type) {
                CanvasBackgroundType.GRADIENT -> 1
                CanvasBackgroundType.BLUR -> 2
                else -> 0
            }
        )
    }
    var showCustomPicker by remember { mutableStateOf(false) }

    val initialHsv = remember(currentBackground.solidColorHex) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(currentBackground.solidColorHex.toInt(), hsv)
        hsv
    }
    var hue by remember(currentBackground.solidColorHex) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(currentBackground.solidColorHex) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(currentBackground.solidColorHex) { mutableFloatStateOf(initialHsv[2]) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Tab selector + Apply to All toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val tabs = listOf(
                    Triple(0, "Color", StudioIcons.Palette),
                    Triple(1, "Gradient", StudioIcons.Sparkles),
                    Triple(2, "Blur", StudioIcons.DropletBlur)
                )
                tabs.forEach { (idx, label, icon) ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("bg_tab_${label.lowercase()}")
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Apply to All",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Switch(
                    checked = applyToAll,
                    onCheckedChange = { checked ->
                        onSetApplyToAll(checked)
                        onUpdateBackground(checked) { it }
                    },
                    modifier = Modifier.testTag("bg_apply_all_switch")
                )
            }
        }

        when (selectedTab) {
            // 0: COLOR TAB
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.example.ui.components.ResourceBoyMoreTile(
                        compactChip = true,
                        testTag = "bg_resource_boy_more"
                    )
                    // None / Clear chip
                    Surface(
                        onClick = {
                            onUpdateBackground(applyToAll) { it.copy(type = CanvasBackgroundType.NONE) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (currentBackground.type == CanvasBackgroundType.NONE) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            1.2.dp,
                            if (currentBackground.type == CanvasBackgroundType.NONE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .size(width = 48.dp, height = 44.dp)
                            .testTag("bg_color_none")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(StudioIcons.X, contentDescription = "Clear background", modifier = Modifier.size(14.dp))
                            Text("None", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                        }
                    }

                    // Custom Color Picker Toggle
                    Surface(
                        onClick = { showCustomPicker = !showCustomPicker },
                        shape = RoundedCornerShape(10.dp),
                        color = if (showCustomPicker) MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.2.dp,
                            if (showCustomPicker) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .size(width = 56.dp, height = 44.dp)
                            .testTag("bg_custom_color_toggle")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(StudioIcons.Palette, contentDescription = "Custom color", modifier = Modifier.size(15.dp))
                            Text("Custom", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                        }
                    }

                    // Solid Swatches
                    SOLID_BG_SWATCHES.forEach { (name, hex) ->
                        val isSelected = currentBackground.type == CanvasBackgroundType.COLOR &&
                            currentBackground.solidColorHex == hex
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) Color(0xFFFACC15) else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable {
                                    onUpdateBackground(applyToAll) {
                                        it.copy(
                                            type = CanvasBackgroundType.COLOR,
                                            solidColorHex = hex
                                        )
                                    }
                                }
                                .testTag("bg_swatch_${name.lowercase().replace(" ", "_")}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    StudioIcons.Check,
                                    contentDescription = "Selected $name",
                                    tint = if (hex == 0xFFFFFFFFL || hex == 0xFFFEF3C7L) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (showCustomPicker) {
                    val customInt = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
                    val customHexLong = (0xFF000000L or (customInt.toLong() and 0x00FFFFFFL))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(customHexLong))
                                            .border(1.dp, Color.White, CircleShape)
                                    )
                                    Text(
                                        text = "Custom Color  #%06X".format(customInt and 0xFFFFFF),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            CompactLabeledSlider("Hue", "${hue.roundToInt()}°", hue, 0f..360f) { h ->
                                hue = h
                                val c = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
                                val hex = 0xFF000000L or (c.toLong() and 0x00FFFFFFL)
                                onUpdateBackground(applyToAll) { it.copy(type = CanvasBackgroundType.COLOR, solidColorHex = hex) }
                            }
                            CompactLabeledSlider("Sat", "${(sat * 100).roundToInt()}%", sat, 0f..1f) { s ->
                                sat = s
                                val c = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
                                val hex = 0xFF000000L or (c.toLong() and 0x00FFFFFFL)
                                onUpdateBackground(applyToAll) { it.copy(type = CanvasBackgroundType.COLOR, solidColorHex = hex) }
                            }
                            CompactLabeledSlider("Bright", "${(value * 100).roundToInt()}%", value, 0f..1f) { v ->
                                value = v
                                val c = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
                                val hex = 0xFF000000L or (c.toLong() and 0x00FFFFFFL)
                                onUpdateBackground(applyToAll) { it.copy(type = CanvasBackgroundType.COLOR, solidColorHex = hex) }
                            }
                        }
                    }
                }
            }

            // 1: GRADIENT TAB
            1 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BackgroundGradientPreset.entries.forEach { preset ->
                        val isSelected = currentBackground.type == CanvasBackgroundType.GRADIENT &&
                            currentBackground.gradientPreset == preset
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .width(70.dp)
                                .clickable {
                                    onUpdateBackground(applyToAll) {
                                        it.copy(
                                            type = CanvasBackgroundType.GRADIENT,
                                            gradientPreset = preset
                                        )
                                    }
                                }
                                .testTag("bg_gradient_${preset.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 66.dp, height = 46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(preset.colors.map { Color(it) }))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color(0xFFFACC15) else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(StudioIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 2: BLUR TAB (4 Intensity Presets: Subtle, Medium, Strong, Ultra)
            2 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BackgroundBlurPreset.entries.forEach { preset ->
                        val isSelected = currentBackground.type == CanvasBackgroundType.BLUR &&
                            currentBackground.blurPreset == preset
                        Surface(
                            onClick = {
                                onUpdateBackground(applyToAll) {
                                    it.copy(
                                        type = CanvasBackgroundType.BLUR,
                                        blurPreset = preset
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color(0xFFFACC15) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(62.dp)
                                .testTag("bg_blur_${preset.name.lowercase()}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f + preset.strength * 0.55f),
                                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f + preset.strength * 0.35f),
                                                    Color.Transparent
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        StudioIcons.DropletBlur,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Draws strictly behind your video/photo and auto-frames full-screen clips (pinch anytime to resize).",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun RatioInlineDrawer(
    currentRatio: AspectRatioPreset,
    onSelectAspectRatio: (AspectRatioPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Canvas Aspect Ratio",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                val selected = preset == currentRatio
                val boxW = when (preset) {
                    AspectRatioPreset.RATIO_9_16, AspectRatioPreset.ORIGINAL -> 14.dp
                    AspectRatioPreset.RATIO_16_9 -> 24.dp
                    AspectRatioPreset.RATIO_1_1 -> 18.dp
                    AspectRatioPreset.RATIO_4_5 -> 16.dp
                    AspectRatioPreset.RATIO_4_3 -> 21.dp
                    AspectRatioPreset.RATIO_3_4 -> 15.dp
                    AspectRatioPreset.RATIO_2_1, AspectRatioPreset.RATIO_2_35_1 -> 26.dp
                }
                val boxH = when (preset) {
                    AspectRatioPreset.RATIO_9_16, AspectRatioPreset.ORIGINAL -> 22.dp
                    AspectRatioPreset.RATIO_16_9 -> 14.dp
                    AspectRatioPreset.RATIO_1_1 -> 18.dp
                    AspectRatioPreset.RATIO_4_5 -> 20.dp
                    AspectRatioPreset.RATIO_4_3 -> 16.dp
                    AspectRatioPreset.RATIO_3_4 -> 20.dp
                    AspectRatioPreset.RATIO_2_1, AspectRatioPreset.RATIO_2_35_1 -> 12.dp
                }
                Surface(
                    onClick = { onSelectAspectRatio(preset) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        width = if (selected) 1.6.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .size(width = 64.dp, height = 56.dp)
                        .testTag("ratio_option_${preset.name.lowercase()}")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = boxW, height = boxH)
                                .border(
                                    width = 1.6.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    shape = RoundedCornerShape(3.dp)
                                )
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CropInlinePanel(
    crop: ClipCropConfig,
    onUpdateCrop: ((ClipCropConfig) -> ClipCropConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val presets = listOf(
                "Reset" to ClipCropConfig(),
                "1:1 Square" to ClipCropConfig(left = 0f, top = 0.21f, right = 0f, bottom = 0.21f, presetLabel = "1:1"),
                "4:5 Portrait" to ClipCropConfig(left = 0f, top = 0.12f, right = 0f, bottom = 0.12f, presetLabel = "4:5"),
                "16:9 Cinema" to ClipCropConfig(left = 0f, top = 0.30f, right = 0f, bottom = 0.30f, presetLabel = "16:9"),
                "Pillar Box" to ClipCropConfig(left = 0.16f, top = 0.08f, right = 0.16f, bottom = 0.08f, presetLabel = "Frame")
            )
            presets.forEach { (label, cfg) ->
                FilterChip(
                    selected = crop.presetLabel == cfg.presetLabel && (label != "Reset" || !crop.hasCrop()),
                    onClick = { onUpdateCrop { cfg } },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("crop_preset_${label.lowercase().replace(" ", "_")}")
                )
            }
        }
        CompactLabeledSlider("Left/Right", "${(crop.left * 100).roundToInt()}%", crop.left, 0f..0.38f) { v ->
            onUpdateCrop { it.copy(left = v, right = v, presetLabel = "Free") }
        }
        CompactLabeledSlider("Top/Bottom", "${(crop.top * 100).roundToInt()}%", crop.top, 0f..0.38f) { v ->
            onUpdateCrop { it.copy(top = v, bottom = v, presetLabel = "Free") }
        }
    }
}

@Composable
fun MaskInlinePanel(
    currentMask: ClipMaskShape,
    maskConfig: com.example.model.ClipMaskConfig = com.example.model.ClipMaskConfig(),
    onSelectMask: (ClipMaskShape) -> Unit,
    onUpdateMaskConfig: ((com.example.model.ClipMaskConfig) -> com.example.model.ClipMaskConfig) -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ClipMaskShape.entries.forEach { shape ->
                val selected = shape == currentMask
                FilterChip(
                    selected = selected,
                    onClick = { onSelectMask(shape) },
                    leadingIcon = {
                        Icon(StudioIcons.MaskCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                    },
                    label = { Text(shape.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("clip_mask_${shape.name.lowercase()}")
                )
            }
        }
        if (currentMask != ClipMaskShape.NONE) {
            CompactLabeledSlider(
                label = "Feather",
                valueText = "${maskConfig.featherPx.roundToInt()} px",
                value = maskConfig.featherPx,
                valueRange = 0f..80f
            ) { v ->
                onUpdateMaskConfig { it.copy(featherPx = v) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = maskConfig.invert,
                    onClick = { onUpdateMaskConfig { it.copy(invert = !it.invert) } },
                    label = { Text("Invert Mask", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("clip_mask_invert_toggle")
                )
                FilterChip(
                    selected = false,
                    onClick = { onSelectMask(currentMask) },
                    label = { Text("Reset Mask", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("clip_mask_reset_button")
                )
            }
            Text(
                text = "Drag corners to scale, side bars to stretch width/height, or bottom handle to rotate.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
