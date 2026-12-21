package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CreatorFxCatalog
import com.example.model.AppliedEffectConfig
import com.example.model.EffectHubTab
import com.example.model.MasterEffectItem
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Crisp Lucide-style 24dp stroke vector icons matching the 5 Creator FX Tools:
 * Scissors (Matchcut), CircleDot (Tonekit), LayoutGrid (Gridfx), AudioWaveform (TriggerWave), Tv (Retroman).
 */
object CreatorFxIcons {

    fun iconFor(fxType: String): ImageVector = when (fxType.lowercase()) {
        CreatorFxCatalog.FX_MATCHCUT -> Scissors
        CreatorFxCatalog.FX_TONEKIT -> CircleDot
        CreatorFxCatalog.FX_GRIDFX -> LayoutGrid
        CreatorFxCatalog.FX_TRIGGERWAVE -> AudioWaveform
        CreatorFxCatalog.FX_RETROMAN -> Tv
        else -> LayoutGrid
    }

    val Scissors: ImageVector by lazy {
        ImageVector.Builder(
            name = "LucideScissors",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            val stroke = SolidColor(Color.Black)
            path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 6f)
                arcTo(3f, 3f, 0f, true, true, 3f, 6f)
                arcTo(3f, 3f, 0f, true, true, 9f, 6f)
                close()
            }
            path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 18f)
                arcTo(3f, 3f, 0f, true, true, 3f, 18f)
                arcTo(3f, 3f, 0f, true, true, 9f, 18f)
                close()
            }
            path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8.12f, 8.12f)
                lineTo(12f, 12f)
                moveTo(20f, 4f)
                lineTo(8.12f, 15.88f)
                moveTo(14.8f, 14.8f)
                lineTo(20f, 20f)
            }
        }.build()
    }

    val CircleDot: ImageVector by lazy {
        ImageVector.Builder(
            name = "LucideCircleDot",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            val stroke = SolidColor(Color.Black)
            path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(22f, 12f)
                arcTo(10f, 10f, 0f, true, true, 2f, 12f)
                arcTo(10f, 10f, 0f, true, true, 22f, 12f)
                close()
            }
            path(fill = stroke, stroke = stroke, strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(13.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, true, true, 10.5f, 12f)
                arcTo(1.5f, 1.5f, 0f, true, true, 13.5f, 12f)
                close()
            }
        }.build()
    }

    val LayoutGrid: ImageVector by lazy {
        ImageVector.Builder(
            name = "LucideLayoutGrid",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            val stroke = SolidColor(Color.Black)
            fun addSquare(x: Float, y: Float) {
                path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                    moveTo(x + 1f, y)
                    lineTo(x + 6f, y)
                    lineTo(x + 7f, y + 1f)
                    lineTo(x + 7f, y + 6f)
                    lineTo(x + 6f, y + 7f)
                    lineTo(x + 1f, y + 7f)
                    lineTo(x, y + 6f)
                    lineTo(x, y + 1f)
                    close()
                }
            }
            addSquare(3f, 3f)
            addSquare(14f, 3f)
            addSquare(14f, 14f)
            addSquare(3f, 14f)
        }.build()
    }

    val AudioWaveform: ImageVector by lazy {
        ImageVector.Builder(
            name = "LucideAudioWaveform",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            val stroke = SolidColor(Color.Black)
            path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(2f, 13f)
                lineTo(4.5f, 13f)
                lineTo(6.5f, 10f)
                lineTo(9f, 19f)
                lineTo(12f, 4f)
                lineTo(15f, 20f)
                lineTo(17.5f, 9f)
                lineTo(19.5f, 13f)
                lineTo(22f, 13f)
            }
        }.build()
    }

    val Tv: ImageVector by lazy {
        ImageVector.Builder(
            name = "LucideTv",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            val stroke = SolidColor(Color.Black)
            path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 7f)
                lineTo(20f, 7f)
                lineTo(22f, 9f)
                lineTo(22f, 20f)
                lineTo(20f, 22f)
                lineTo(4f, 22f)
                lineTo(2f, 20f)
                lineTo(2f, 9f)
                close()
            }
            path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(17f, 2f)
                lineTo(12f, 7f)
                lineTo(7f, 2f)
            }
        }.build()
    }
}

/**
 * Featured horizontal row placed at the top of Video Effects and Photo Effects tabs.
 * Shows all 5 built-in Creator FX Tools with crisp vector icons, accent tints, and zero PRO badges.
 */
@Composable
fun CreatorFxToolsRow(
    activeTab: EffectHubTab,
    activeEffect: AppliedEffectConfig?,
    onSelectTool: (MasterEffectItem) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Creator FX Tools",
                color = cs.onSurface,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = cs.surfaceVariant
            ) {
                Text(
                    text = "5 built-in",
                    color = cs.onSurfaceVariant,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("creator_fx_tools_row")
        ) {
            items(CreatorFxCatalog.tools, key = { it.id }) { spec ->
                val accent = Color(spec.accentHex)
                val isSelected = activeEffect?.effectId == spec.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) accent.copy(alpha = 0.16f) else cs.surfaceVariant.copy(alpha = 0.72f),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent else cs.outlineVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .width(98.dp)
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectTool(spec.toMasterEffectItem(activeTab)) }
                        .testTag("creator_fx_tile_${spec.fxType}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = if (isSelected) 0.28f else 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CreatorFxIcons.iconFor(spec.fxType),
                                contentDescription = spec.name,
                                tint = accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = spec.name,
                            color = cs.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = spec.subtitle,
                            color = cs.onSurfaceVariant,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Inline control panel rendered directly below the Effects grid when one of the 5
 * Creator FX Tools is active on the selected clip or FX adjustment strip.
 */
@Composable
fun CreatorFxInlineControlPanel(
    clipId: String,
    activeEffect: AppliedEffectConfig,
    hasAudioTrack: Boolean,
    onUpdateParamsJson: (String) -> Unit,
    onUpdateIntensity: (Float) -> Unit
) {
    val spec = CreatorFxCatalog.specForEffect(activeEffect) ?: return
    val accent = Color(spec.accentHex)
    val cs = MaterialTheme.colorScheme
    val parsed = remember(activeEffect.paramsJson) { CreatorFxCatalog.parseParams(activeEffect.paramsJson) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("creator_fx_controls_${spec.fxType}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Compact tool header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = CreatorFxIcons.iconFor(spec.fxType),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${spec.name} Controls",
                        color = cs.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (spec.fxType == CreatorFxCatalog.FX_TRIGGERWAVE) {
                    val statusColor = if (hasAudioTrack) Color(0xFF10B981) else Color(0xFFF59E0B)
                    val statusLabel = if (hasAudioTrack) "Audio Synced" else "120 BPM Preview"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusLabel,
                            color = statusColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            when (spec.fxType) {
                CreatorFxCatalog.FX_MATCHCUT -> {
                    var wordText by remember(clipId, activeEffect.effectId) {
                        mutableStateOf(parsed.optString("text", "CUT!"))
                    }
                    var highlightHex by remember(clipId, activeEffect.effectId) {
                        mutableStateOf(parsed.optString("highlightColor", "#FACC15"))
                    }
                    var stepFps by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("stepFps", 8.0).toFloat().coerceIn(2f, 24f))
                    }
                    var opacity by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("opacity", 0.92).toFloat().coerceIn(0.15f, 1f))
                    }

                    OutlinedTextField(
                        value = wordText,
                        onValueChange = { next ->
                            wordText = next
                            onUpdateParamsJson(CreatorFxCatalog.patchString(activeEffect.paramsJson, "text", next))
                        },
                        label = { Text("Text / Word", fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = cs.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("matchcut_text_input")
                    )

                    CreatorFxSwatchRow(
                        label = "Highlight",
                        swatches = CreatorFxCatalog.matchcutSwatches,
                        selectedHex = highlightHex,
                        accent = accent,
                        testTagPrefix = "matchcut_color"
                    ) { hex ->
                        highlightHex = hex
                        onUpdateParamsJson(CreatorFxCatalog.patchString(activeEffect.paramsJson, "highlightColor", hex))
                    }

                    CreatorFxSliderRow(
                        label = "Step Speed",
                        valueText = "${stepFps.roundToInt()} fps",
                        value = stepFps,
                        range = 2f..24f,
                        accent = accent,
                        testTag = "matchcut_fps_slider"
                    ) {
                        stepFps = it
                        onUpdateParamsJson(CreatorFxCatalog.patchInt(activeEffect.paramsJson, "stepFps", it.roundToInt()))
                    }

                    CreatorFxSliderRow(
                        label = "Opacity",
                        valueText = "${(opacity * 100f).roundToInt()}%",
                        value = opacity,
                        range = 0.15f..1.0f,
                        accent = accent,
                        testTag = "matchcut_opacity_slider"
                    ) {
                        opacity = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "opacity", it))
                    }
                }

                CreatorFxCatalog.FX_TONEKIT -> {
                    var dotSize by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("dotSize", 10.0).toFloat().coerceIn(4f, 26f))
                    }
                    var contrast by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("contrast", 1.25).toFloat().coerceIn(0.5f, 2.2f))
                    }
                    var dotAngle by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("dotAngle", 25.0).toFloat().coerceIn(-90f, 90f))
                    }
                    var blendOpacity by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("blendOpacity", 0.85).toFloat().coerceIn(0.15f, 1.0f))
                    }

                    CreatorFxSliderRow(
                        label = "Dot Size",
                        valueText = "${dotSize.roundToInt()} px",
                        value = dotSize,
                        range = 4f..26f,
                        accent = accent,
                        testTag = "tonekit_dot_size_slider"
                    ) {
                        dotSize = it
                        onUpdateParamsJson(CreatorFxCatalog.patchInt(activeEffect.paramsJson, "dotSize", it.roundToInt()))
                    }

                    CreatorFxSliderRow(
                        label = "Contrast",
                        valueText = "${String.format(Locale.US, "%.1f", contrast)}x",
                        value = contrast,
                        range = 0.5f..2.2f,
                        accent = accent,
                        testTag = "tonekit_contrast_slider"
                    ) {
                        contrast = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "contrast", it))
                    }

                    CreatorFxSliderRow(
                        label = "Dot Angle",
                        valueText = "${dotAngle.roundToInt()}°",
                        value = dotAngle,
                        range = -90f..90f,
                        accent = accent,
                        testTag = "tonekit_angle_slider"
                    ) {
                        dotAngle = it
                        onUpdateParamsJson(CreatorFxCatalog.patchInt(activeEffect.paramsJson, "dotAngle", it.roundToInt()))
                    }

                    CreatorFxSliderRow(
                        label = "Blend Opacity",
                        valueText = "${(blendOpacity * 100f).roundToInt()}%",
                        value = blendOpacity,
                        range = 0.15f..1.0f,
                        accent = accent,
                        testTag = "tonekit_opacity_slider"
                    ) {
                        blendOpacity = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "blendOpacity", it))
                    }
                }

                CreatorFxCatalog.FX_GRIDFX -> {
                    var gridCount by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optInt("gridCount", 5).toFloat().coerceIn(2f, 16f))
                    }
                    var borderWidth by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("borderWidth", 2.0).toFloat().coerceIn(0f, 10f))
                    }
                    var distortion by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("distortion", 0.35).toFloat().coerceIn(0f, 1.0f))
                    }
                    var tintHex by remember(clipId, activeEffect.effectId) {
                        mutableStateOf(parsed.optString("tintColor", "#06B6D4"))
                    }

                    CreatorFxSliderRow(
                        label = "Grid Rows/Cols",
                        valueText = "${gridCount.roundToInt()}×${gridCount.roundToInt()}",
                        value = gridCount,
                        range = 2f..16f,
                        accent = accent,
                        testTag = "gridfx_count_slider"
                    ) {
                        gridCount = it
                        onUpdateParamsJson(CreatorFxCatalog.patchInt(activeEffect.paramsJson, "gridCount", it.roundToInt()))
                    }

                    CreatorFxSliderRow(
                        label = "Border Width",
                        valueText = "${String.format(Locale.US, "%.1f", borderWidth)} px",
                        value = borderWidth,
                        range = 0f..10f,
                        accent = accent,
                        testTag = "gridfx_border_slider"
                    ) {
                        borderWidth = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "borderWidth", it))
                    }

                    CreatorFxSliderRow(
                        label = "Cell Distortion",
                        valueText = "${(distortion * 100f).roundToInt()}%",
                        value = distortion,
                        range = 0f..1.0f,
                        accent = accent,
                        testTag = "gridfx_distortion_slider"
                    ) {
                        distortion = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "distortion", it))
                    }

                    CreatorFxSwatchRow(
                        label = "Color Tint",
                        swatches = CreatorFxCatalog.gridfxSwatches,
                        selectedHex = tintHex,
                        accent = accent,
                        testTagPrefix = "gridfx_color"
                    ) { hex ->
                        tintHex = hex
                        onUpdateParamsJson(CreatorFxCatalog.patchString(activeEffect.paramsJson, "tintColor", hex))
                    }
                }

                CreatorFxCatalog.FX_TRIGGERWAVE -> {
                    var mode by remember(clipId, activeEffect.effectId) {
                        mutableStateOf(parsed.optString("mode", "pulse").lowercase())
                    }
                    var sensitivity by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("sensitivity", 0.65).toFloat().coerceIn(0.2f, 1.0f))
                    }
                    var intensity by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("intensity", activeEffect.intensity.toDouble()).toFloat().coerceIn(0.15f, 1.0f))
                    }

                    if (!hasAudioTrack) {
                        Text(
                            text = "No audio track detected — playing auto 120 BPM preview pulse. Add music on the Audio track to sync live beats.",
                            color = cs.onSurfaceVariant,
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CreatorFxCatalog.triggerWaveModes.forEach { (key, label) ->
                            val isSelected = mode == key
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) accent else cs.surface,
                                border = BorderStroke(1.dp, if (isSelected) accent else cs.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        mode = key
                                        onUpdateParamsJson(CreatorFxCatalog.patchString(activeEffect.paramsJson, "mode", key))
                                    }
                                    .testTag("triggerwave_mode_$key")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color.White else cs.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    CreatorFxSliderRow(
                        label = "Sensitivity",
                        valueText = "${(sensitivity * 100f).roundToInt()}%",
                        value = sensitivity,
                        range = 0.2f..1.0f,
                        accent = accent,
                        testTag = "triggerwave_sensitivity_slider"
                    ) {
                        sensitivity = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "sensitivity", it))
                    }

                    CreatorFxSliderRow(
                        label = "Intensity",
                        valueText = "${(intensity * 100f).roundToInt()}%",
                        value = intensity,
                        range = 0.15f..1.0f,
                        accent = accent,
                        testTag = "triggerwave_intensity_slider"
                    ) {
                        intensity = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "intensity", it))
                        onUpdateIntensity(it)
                    }
                }

                CreatorFxCatalog.FX_RETROMAN -> {
                    var scanlineStrength by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("scanlineStrength", 0.55).toFloat().coerceIn(0f, 1.0f))
                    }
                    var rgbSplit by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("rgbSplit", 5.0).toFloat().coerceIn(0f, 18f))
                    }
                    var grainAmount by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("grainAmount", 0.42).toFloat().coerceIn(0f, 1.0f))
                    }
                    var warmthFade by remember(clipId, activeEffect.effectId) {
                        mutableFloatStateOf(parsed.optDouble("warmthFade", 0.48).toFloat().coerceIn(0f, 1.0f))
                    }

                    CreatorFxSliderRow(
                        label = "Scanlines",
                        valueText = "${(scanlineStrength * 100f).roundToInt()}%",
                        value = scanlineStrength,
                        range = 0f..1.0f,
                        accent = accent,
                        testTag = "retroman_scanline_slider"
                    ) {
                        scanlineStrength = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "scanlineStrength", it))
                    }

                    CreatorFxSliderRow(
                        label = "RGB Split",
                        valueText = "${String.format(Locale.US, "%.1f", rgbSplit)} px",
                        value = rgbSplit,
                        range = 0f..18f,
                        accent = accent,
                        testTag = "retroman_rgb_slider"
                    ) {
                        rgbSplit = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "rgbSplit", it))
                    }

                    CreatorFxSliderRow(
                        label = "Grain Amount",
                        valueText = "${(grainAmount * 100f).roundToInt()}%",
                        value = grainAmount,
                        range = 0f..1.0f,
                        accent = accent,
                        testTag = "retroman_grain_slider"
                    ) {
                        grainAmount = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "grainAmount", it))
                    }

                    CreatorFxSliderRow(
                        label = "Warmth / Fade",
                        valueText = "${(warmthFade * 100f).roundToInt()}%",
                        value = warmthFade,
                        range = 0f..1.0f,
                        accent = accent,
                        testTag = "retroman_warmth_slider"
                    ) {
                        warmthFade = it
                        onUpdateParamsJson(CreatorFxCatalog.patchFloat(activeEffect.paramsJson, "warmthFade", it))
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorFxSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.width(106.dp)) {
            Text(
                text = label,
                color = cs.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(testTag)
        )
    }
}

@Composable
private fun CreatorFxSwatchRow(
    label: String,
    swatches: List<Pair<String, Color>>,
    selectedHex: String,
    accent: Color,
    testTagPrefix: String,
    onSelect: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = cs.onSurface,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(74.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            items(swatches, key = { it.first }) { (hex, color) ->
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(hex) }
                        .testTag("${testTagPrefix}_${hex.removePrefix("#").lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 24.dp else 20.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) accent else cs.outlineVariant.copy(alpha = 0.8f),
                                shape = CircleShape
                            )
                    )
                }
            }
        }
    }
}
