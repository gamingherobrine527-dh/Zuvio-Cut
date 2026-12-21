package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FilterPreset
import com.example.data.FilterPresetCatalog
import com.example.engine.FrameCompositor
import com.example.model.ClipAnimationConfig
import com.example.model.ClipAnimationStyle
import com.example.model.ClipFadeConfig
import com.example.model.ColorGradeConfig
import com.example.model.LightEffectConfig
import com.example.model.LightEffectType
import com.example.model.MediaSourceType
import com.example.model.ProjectTimeline
import com.example.model.TimelineClip
import com.example.model.TrackType
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import com.example.ui.components.ProBadgeChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class EffectsCategoryTab(val label: String) {
    LIGHT_SUNLIGHT("Light & Sunlight"),
    KINETIC_MOTION("Kinetic Motion")
}

private enum class AnimSlotTab(val label: String) {
    IN("In"),
    OUT("Out"),
    COMBO("Combo")
}

@Composable
fun ClipAnimateDrawer(
    selectedClip: TimelineClip?,
    onUpdateAnimation: ((ClipAnimationConfig) -> ClipAnimationConfig) -> Unit,
    onUpdateLightEffect: ((LightEffectConfig) -> LightEffectConfig) -> Unit,
    onOpenAiAvatars: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var categoryTab by remember { mutableStateOf(EffectsCategoryTab.LIGHT_SUNLIGHT) }
    var slotTab by remember { mutableStateOf(AnimSlotTab.IN) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (onOpenAiAvatars != null) {
            Surface(
                onClick = onOpenAiAvatars,
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF59E0B).copy(alpha = 0.10f),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("effects_drawer_ai_avatars_pro_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FaceRetouchingNatural,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "AI Avatars",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Generate talking lip-sync presenter overlay",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD97706)
                    )
                }
            }
        }

        if (selectedClip == null) {
            Text(
                text = "Select any clip on the timeline to apply Light & Sunlight effects or In/Out/Combo animations.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        // Top Effects Category Switch: Light & Sunlight vs Kinetic Motion
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            EffectsCategoryTab.entries.forEachIndexed { idx, tab ->
                SegmentedButton(
                    selected = categoryTab == tab,
                    onClick = { categoryTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(idx, EffectsCategoryTab.entries.size),
                    modifier = Modifier.testTag("effects_cat_${tab.name.lowercase()}")
                ) {
                    Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        when (categoryTab) {
            EffectsCategoryTab.LIGHT_SUNLIGHT -> {
                LightAndSunlightControls(
                    lightEffect = selectedClip.lightEffect,
                    onUpdateLightEffect = onUpdateLightEffect
                )
            }

            EffectsCategoryTab.KINETIC_MOTION -> {
                val anim = selectedClip.animation

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AnimSlotTab.entries.forEachIndexed { idx, tab ->
                        SegmentedButton(
                            selected = slotTab == tab,
                            onClick = { slotTab = tab },
                            shape = SegmentedButtonDefaults.itemShape(idx, AnimSlotTab.entries.size),
                            modifier = Modifier.testTag("anim_slot_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label)
                        }
                    }
                }

                val currentStyle = when (slotTab) {
                    AnimSlotTab.IN -> anim.inStyle
                    AnimSlotTab.OUT -> anim.outStyle
                    AnimSlotTab.COMBO -> anim.comboStyle
                }
                val currentDurSec = when (slotTab) {
                    AnimSlotTab.IN -> anim.inDurationMs / 1000f
                    AnimSlotTab.OUT -> anim.outDurationMs / 1000f
                    AnimSlotTab.COMBO -> anim.comboDurationMs / 1000f
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClipAnimationStyle.entries.forEach { style ->
                        val isSelected = currentStyle == style
                        Surface(
                            onClick = {
                                onUpdateAnimation { cfg ->
                                    when (slotTab) {
                                        AnimSlotTab.IN -> cfg.copy(inStyle = style)
                                        AnimSlotTab.OUT -> cfg.copy(outStyle = style)
                                        AnimSlotTab.COMBO -> cfg.copy(comboStyle = style)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .width(96.dp)
                                .height(64.dp)
                                .testTag("anim_style_${style.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Animation,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                CompactLabeledSlider(
                    label = "${slotTab.label} Duration",
                    valueText = "${"%.1f".format(currentDurSec)}s",
                    value = currentDurSec,
                    valueRange = 0.1f..3.0f
                ) { sec ->
                    val ms = (sec * 1000f).toLong().coerceIn(100L, 3000L)
                    onUpdateAnimation { cfg ->
                        when (slotTab) {
                            AnimSlotTab.IN -> cfg.copy(inDurationMs = ms)
                            AnimSlotTab.OUT -> cfg.copy(outDurationMs = ms)
                            AnimSlotTab.COMBO -> cfg.copy(comboDurationMs = ms)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LightAndSunlightControls(
    lightEffect: LightEffectConfig,
    onUpdateLightEffect: ((LightEffectConfig) -> LightEffectConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = Color(0xFFFFB703),
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "Light & Sunlight (Screen Blend)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            if (lightEffect.type != LightEffectType.NONE) {
                Text(
                    text = lightEffect.type.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFB8500)
                )
            }
        }

        // Optical Effect Preset Cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LightEffectType.entries.forEach { effectType ->
                val isSelected = lightEffect.type == effectType
                val accent = Color(effectType.accentHex)
                Surface(
                    onClick = {
                        onUpdateLightEffect { it.copy(type = effectType) }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = if (isSelected) 2.2.dp else 1.dp,
                        color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .width(106.dp)
                        .height(82.dp)
                        .testTag("light_effect_${effectType.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (effectType == LightEffectType.NONE) {
                                        Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
                                    } else {
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFFFFF3C4),
                                                accent,
                                                Color(0xFF141520)
                                            ),
                                            center = Offset(120f, 12f),
                                            radius = 150f
                                        )
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (effectType == LightEffectType.GOLDEN_SUNLIGHT_RAYS) Icons.Rounded.WbSunny else Icons.Rounded.Flare,
                                contentDescription = effectType.label,
                                tint = if (effectType == LightEffectType.NONE) Color(0xFF94A3B8) else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = effectType.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (lightEffect.type != LightEffectType.NONE) {
            CompactLabeledSlider(
                label = "Intensity",
                valueText = "${(lightEffect.intensity * 100).roundToInt()}%",
                value = lightEffect.intensity,
                valueRange = 0f..1f
            ) { v -> onUpdateLightEffect { it.copy(intensity = v) } }

            CompactLabeledSlider(
                label = "Sun Angle",
                valueText = "${lightEffect.angleDeg.roundToInt()}°",
                value = lightEffect.angleDeg,
                valueRange = -60f..60f
            ) { v -> onUpdateLightEffect { it.copy(angleDeg = v) } }

            CompactLabeledSlider(
                label = "Warmth",
                valueText = "${(lightEffect.warmth * 100).roundToInt()}%",
                value = lightEffect.warmth,
                valueRange = 0f..1f
            ) { v -> onUpdateLightEffect { it.copy(warmth = v) } }
        }
    }
}

private enum class FilterSuiteTab(val label: String) {
    PRESETS("Filters (22)"),
    ADJUST("Adjust & Light"),
    FADES("V/A Fades")
}

private data class FilterThumbnailPack(
    val rawBase: Bitmap?,
    val gradedById: Map<String, Bitmap>
)

@Composable
fun FiltersAndQualityDrawer(
    selectedClip: TimelineClip?,
    timeline: ProjectTimeline,
    playheadMs: Long,
    compositor: FrameCompositor,
    onApplyFilterPreset: (FilterPreset) -> Unit,
    onUpdateColorGrade: ((ColorGradeConfig) -> ColorGradeConfig) -> Unit,
    onUpdateLightEffect: ((LightEffectConfig) -> LightEffectConfig) -> Unit,
    onUpdateFades: ((ClipFadeConfig) -> ClipFadeConfig) -> Unit,
    initialTabIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    var subTab by remember(initialTabIndex) {
        mutableStateOf(
            when (initialTabIndex) {
                1 -> FilterSuiteTab.ADJUST
                2 -> FilterSuiteTab.FADES
                else -> FilterSuiteTab.PRESETS
            }
        )
    }

    // Per-card Before/After Split toggle state (tap B/A badge on any filter square to compare!)
    val splitCompareState = remember { mutableStateMapOf<String, Boolean>() }

    // Find the best visual clip to capture live frame thumbnails from
    val previewClip = remember(selectedClip?.id, selectedClip?.mediaPath, selectedClip?.demoSceneId, timeline.tracks, playheadMs / 1500L) {
        val sel = selectedClip
        if (sel != null &&
            sel.sourceType != MediaSourceType.TEXT_ONLY &&
            sel.sourceType != MediaSourceType.DEVICE_AUDIO &&
            sel.sourceType != MediaSourceType.DEMO_AUDIO &&
            sel.sourceType != MediaSourceType.DRAW_OVERLAY
        ) {
            sel
        } else {
            timeline.tracks
                .firstOrNull { it.type == TrackType.VIDEO }
                ?.clips
                ?.firstOrNull { playheadMs in it.startMs..it.endMs }
                ?: timeline.tracks.firstOrNull { it.type == TrackType.VIDEO }?.clips?.firstOrNull()
        }
    }

    // Capture live 160x160 frame + pre-render all 22 Filter squares asynchronously off the UI thread
    val thumbBucket = playheadMs / 1500L
    val thumbnailPack by produceState(
        initialValue = FilterThumbnailPack(null, emptyMap()),
        key1 = previewClip?.id,
        key2 = previewClip?.mediaPath,
        key3 = thumbBucket
    ) {
        val clip = previewClip ?: return@produceState
        val pack = withContext(Dispatchers.Default) {
            val base = compositor.captureFilterBaseSquare(clip, playheadMs, sizePx = 148)
            val gradedMap = FilterPresetCatalog.presets.associate { preset ->
                preset.id to if (preset.id == "original") {
                    base
                } else {
                    compositor.applyGradeToSquareThumbnail(base, preset.grade)
                }
            }
            FilterThumbnailPack(base, gradedMap)
        }
        value = pack
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (selectedClip == null) {
            Text(
                text = "Select a clip on the timeline to apply 22 live-preview Filters, 14 Adjust sliders, Light & Sunlight optics, or Fades.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        val grade = selectedClip.colorGrade
        val fades = selectedClip.fades

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            FilterSuiteTab.entries.forEachIndexed { idx, tab ->
                SegmentedButton(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(idx, FilterSuiteTab.entries.size),
                    modifier = Modifier.testTag("filter_subtab_${tab.name.lowercase()}")
                ) {
                    Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        when (subTab) {
            FilterSuiteTab.PRESETS -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterPresetCatalog.presets.forEach { preset ->
                        val isSelected = grade.filterPresetId == preset.id
                        val isSplitActive = splitCompareState[preset.id] == true
                        val swatch = Color(preset.swatchArgb.toInt())
                        val gradedBmp = thumbnailPack.gradedById[preset.id]
                        val rawBmp = thumbnailPack.rawBase

                        Surface(
                            onClick = { onApplyFilterPreset(preset) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .width(98.dp)
                                .height(106.dp)
                                .testTag("filter_preset_${preset.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Live Video-Frame Square Thumbnail with Tap B/A Split Compare!
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(74.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(swatch, swatch.copy(alpha = 0.45f), Color(0xFF0F172A))
                                            )
                                        )
                                ) {
                                    if (gradedBmp != null) {
                                        if (isSplitActive && rawBmp != null) {
                                            // 50/50 Live Before (Left) vs After Filter (Right) inside the square!
                                            Row(modifier = Modifier.fillMaxSize()) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .clipToBounds()
                                                ) {
                                                    Image(
                                                        bitmap = rawBmp.asImageBitmap(),
                                                        contentDescription = "Before ${preset.name}",
                                                        contentScale = ContentScale.Crop,
                                                        alignment = Alignment.CenterStart,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .clipToBounds()
                                                ) {
                                                    Image(
                                                        bitmap = gradedBmp.asImageBitmap(),
                                                        contentDescription = "After ${preset.name}",
                                                        contentScale = ContentScale.Crop,
                                                        alignment = Alignment.CenterEnd,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                            // Crisp white vertical split divider
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.Center)
                                                    .width(1.8.dp)
                                                    .fillMaxHeight()
                                                    .background(Color.White)
                                            )
                                        } else {
                                            Image(
                                                bitmap = gradedBmp.asImageBitmap(),
                                                contentDescription = preset.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }

                                    // Tap-to-Toggle B/A Split Badge in Top-Right corner of Filter Square
                                    if (preset.id != "original") {
                                        Surface(
                                            onClick = {
                                                splitCompareState[preset.id] = !isSplitActive
                                            },
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isSplitActive) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Black.copy(alpha = 0.58f)
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .testTag("filter_ba_split_${preset.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Compare,
                                                    contentDescription = "Toggle Before After Split",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(10.dp)
                                                )
                                                Text(
                                                    text = "B/A",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Quick Background-Only Blur toggle right below presets
                BackgroundOnlyBlurCard(grade = grade, onUpdateColorGrade = onUpdateColorGrade)
            }

            FilterSuiteTab.ADJUST -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Manual Color & Quality", style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(
                        onClick = {
                            onUpdateColorGrade { ColorGradeConfig() }
                            onUpdateLightEffect { LightEffectConfig() }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp).testTag("reset_color_grade_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, null, Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Per-Clip Light & Sunlight Atmospheric Optics right inside Adjust!
                LightAndSunlightControls(
                    lightEffect = selectedClip.lightEffect,
                    onUpdateLightEffect = onUpdateLightEffect
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                BackgroundOnlyBlurCard(grade = grade, onUpdateColorGrade = onUpdateColorGrade)

                CompactLabeledSlider("Brightness", "${(grade.brightness * 100).roundToInt()}", grade.brightness, -1f..1f) { v ->
                    onUpdateColorGrade { it.copy(brightness = v) }
                }
                CompactLabeledSlider("Contrast", "${(grade.contrast * 100).roundToInt()}", grade.contrast, -1f..1f) { v ->
                    onUpdateColorGrade { it.copy(contrast = v) }
                }
                CompactLabeledSlider("Saturation", "${(grade.saturation * 100).roundToInt()}", grade.saturation, -1f..1f) { v ->
                    onUpdateColorGrade { it.copy(saturation = v) }
                }
                CompactLabeledSlider("Brilliance", "${(grade.brilliance * 100).roundToInt()}", grade.brilliance, -1f..1f) { v ->
                    onUpdateColorGrade { it.copy(brilliance = v) }
                }
                CompactLabeledSlider("Sharpen", "${(grade.sharpen * 100).roundToInt()}", grade.sharpen, 0f..1f) { v ->
                    onUpdateColorGrade { it.copy(sharpen = v) }
                }
                CompactLabeledSlider("Clarity", "${(grade.clarity * 100).roundToInt()}", grade.clarity, -1f..1f) { v ->
                    onUpdateColorGrade { it.copy(clarity = v) }
                }
                CompactLabeledSlider("Highlights", "${(grade.highlights * 100).roundToInt()}", grade.highlights, -1f..1f) { v ->
                    onUpdateColorGrade { it.copy(highlights = v) }
                }
                CompactLabeledSlider("Shadows", "${(grade.shadows * 100).roundToInt()}", grade.shadows, -1f..1f) { v ->
                    onUpdateColorGrade { it.copy(shadows = v) }
                }
                CompactLabeledSlider("Temp", "${(grade.temperature * 100).roundToInt()}", grade.temperature, -1f..1f) { v ->
                    onUpdateColorGrade { it.copy(temperature = v) }
                }
                CompactLabeledSlider("Hue", "${grade.hue.roundToInt()}°", grade.hue, -180f..180f) { v ->
                    onUpdateColorGrade { it.copy(hue = v) }
                }
                CompactLabeledSlider("Fade", "${(grade.fade * 100).roundToInt()}", grade.fade, 0f..1f) { v ->
                    onUpdateColorGrade { it.copy(fade = v) }
                }
                CompactLabeledSlider("Vignette", "${(grade.vignette * 100).roundToInt()}", grade.vignette, 0f..1f) { v ->
                    onUpdateColorGrade { it.copy(vignette = v) }
                }
                CompactLabeledSlider("Grain", "${(grade.grain * 100).roundToInt()}", grade.grain, 0f..1f) { v ->
                    onUpdateColorGrade { it.copy(grain = v) }
                }
            }

            FilterSuiteTab.FADES -> {
                Text("Video & Audio Fades (0.0s – 3.0s)", style = MaterialTheme.typography.labelLarge)
                CompactLabeledSlider(
                    label = "Video Fade-In",
                    valueText = "${"%.1f".format(fades.videoFadeInMs / 1000f)}s",
                    value = fades.videoFadeInMs / 1000f,
                    valueRange = 0f..3.0f
                ) { s -> onUpdateFades { it.copy(videoFadeInMs = (s * 1000f).toLong()) } }

                CompactLabeledSlider(
                    label = "Video Fade-Out",
                    valueText = "${"%.1f".format(fades.videoFadeOutMs / 1000f)}s",
                    value = fades.videoFadeOutMs / 1000f,
                    valueRange = 0f..3.0f
                ) { s -> onUpdateFades { it.copy(videoFadeOutMs = (s * 1000f).toLong()) } }

                CompactLabeledSlider(
                    label = "Audio Fade-In",
                    valueText = "${"%.1f".format(fades.audioFadeInMs / 1000f)}s",
                    value = fades.audioFadeInMs / 1000f,
                    valueRange = 0f..3.0f
                ) { s -> onUpdateFades { it.copy(audioFadeInMs = (s * 1000f).toLong()) } }

                CompactLabeledSlider(
                    label = "Audio Fade-Out",
                    valueText = "${"%.1f".format(fades.audioFadeOutMs / 1000f)}s",
                    value = fades.audioFadeOutMs / 1000f,
                    valueRange = 0f..3.0f
                ) { s -> onUpdateFades { it.copy(audioFadeOutMs = (s * 1000f).toLong()) } }
            }
        }
    }
}

@Composable
private fun BackgroundOnlyBlurCard(
    grade: ColorGradeConfig,
    onUpdateColorGrade: ((ColorGradeConfig) -> ColorGradeConfig) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (grade.backgroundOnlyBlur) 0.55f else 0.25f),
        border = BorderStroke(
            width = 1.dp,
            color = if (grade.backgroundOnlyBlur) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.BlurOn, null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Background-Only Blur", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Blurs background while keeping cutout subject sharp",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = grade.backgroundOnlyBlur,
                    onCheckedChange = { enabled ->
                        onUpdateColorGrade { it.copy(backgroundOnlyBlur = enabled) }
                    },
                    modifier = Modifier.testTag("background_only_blur_switch")
                )
            }
            if (grade.backgroundOnlyBlur) {
                CompactLabeledSlider(
                    label = "Blur Strength",
                    valueText = "${(grade.backgroundBlurStrength * 100).roundToInt()}%",
                    value = grade.backgroundBlurStrength,
                    valueRange = 0.1f..1.0f
                ) { v ->
                    onUpdateColorGrade { it.copy(backgroundBlurStrength = v) }
                }
            }
        }
    }
}
