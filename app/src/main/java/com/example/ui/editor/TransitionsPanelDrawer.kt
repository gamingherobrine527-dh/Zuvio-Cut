package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MasterEffectsStarterCatalog
import com.example.engine.FrameCompositor
import com.example.model.AnimatePlacementMode
import com.example.model.ClipTransitionConfig
import com.example.model.MotionDirection
import com.example.ui.components.UnifiedTimingPanelDialog
import com.example.model.MasterTransitionItem
import com.example.model.PreviewAnimSpec
import com.example.model.TimelineClip
import com.example.model.VideoTransitionType
import com.example.ui.icons.StudioIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Main Video Track Transitions Panel opened by tapping any '+' or active transition badge
 * between two adjacent clips on the Main Video Track.
 *
 * Supports:
 * - Preserved starter categories + cleanly appended shader pack categories
 * - Deduplicated animated transition preview strip with 'None' (Ø) pinned first
 * - Duration slider (0.1s–2.0s)
 * - Context-aware Intensity slider (e.g., Softness, Strength, Heat, Warmth, Slats, Turns)
 * - Direction & Shape mode chips for multi-variant transitions
 * - Apply to All Cuts & Done actions
 */
@Composable
fun TransitionsPanelDrawer(
    outgoingClipTitle: String,
    incomingClipTitle: String,
    currentTransition: ClipTransitionConfig?,
    isDarkTheme: Boolean,
    transitions: List<MasterTransitionItem> = MasterEffectsStarterCatalog.builtInTransitions,
    outClip: TimelineClip? = null,
    inClip: TimelineClip? = null,
    compositor: FrameCompositor? = null,
    onSelectTransition: (ClipTransitionConfig) -> Unit,
    onPreviewTransition: () -> Unit = {},
    onApplyToAllCuts: (ClipTransitionConfig) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    hideOuterChrome: Boolean = false,
    fillSheetHeight: Boolean = false,
    onItemSelected: () -> Unit = {}
) {
    val activeType = currentTransition?.type ?: VideoTransitionType.NONE
    val activeCustomId = currentTransition?.customId
    val isTransitionActive = activeType != VideoTransitionType.NONE ||
        !activeCustomId.isNullOrBlank() ||
        !currentTransition?.shaderEffectId.isNullOrBlank() ||
        !currentTransition?.xfadeShape.isNullOrBlank()

    val activeTransitionItem = remember(transitions, activeCustomId, currentTransition?.customName) {
        transitions.firstOrNull { item ->
            (!activeCustomId.isNullOrBlank() && item.id == activeCustomId) ||
                (!currentTransition?.customName.isNullOrBlank() &&
                    item.name.equals(currentTransition?.customName, ignoreCase = true))
        }
    }

    var clipPairFrames by remember(outClip?.id, inClip?.id) {
        mutableStateOf<Pair<Bitmap, Bitmap>?>(null)
    }
    LaunchedEffect(compositor, outClip?.id, inClip?.id, outClip?.mediaPath, inClip?.mediaPath, outClip?.endMs, inClip?.startMs) {
        if (compositor == null || outClip == null || inClip == null) {
            clipPairFrames = null
            return@LaunchedEffect
        }
        val captured = withContext(Dispatchers.Default) {
            val outSampleMs = (outClip.endMs - 200L).coerceIn(outClip.startMs, (outClip.endMs - 1L).coerceAtLeast(outClip.startMs))
            val inSampleMs = (inClip.startMs + 200L).coerceIn(inClip.startMs, (inClip.endMs - 1L).coerceAtLeast(inClip.startMs))
            val outBmp = compositor.captureClipThumbnailFrame(outClip, outSampleMs, width = 96, height = 72)
            val inBmp = compositor.captureClipThumbnailFrame(inClip, inSampleMs, width = 96, height = 72)
            outBmp to inBmp
        }
        clipPairFrames = captured
    }

    var durationMs by remember(currentTransition?.durationMs) {
        mutableLongStateOf((currentTransition?.durationMs ?: 500L).coerceIn(100L, 3000L))
    }
    var animateMode by remember(currentTransition?.customId, currentTransition?.animateMode) {
        mutableStateOf(currentTransition?.animateMode ?: AnimatePlacementMode.BOTH)
    }
    var direction by remember(currentTransition?.customId, currentTransition?.direction) {
        mutableStateOf(currentTransition?.direction ?: MotionDirection.UP)
    }
    var showTimingDialog by remember { mutableStateOf(false) }
    var intensity by remember(currentTransition?.customId, currentTransition?.intensity) {
        mutableFloatStateOf(
            (currentTransition?.intensity ?: activeTransitionItem?.paramMeta?.defaultNormalized ?: 0.5f)
                .coerceIn(0f, 1f)
        )
    }
    var variantIndex by remember(currentTransition?.customId, currentTransition?.variantIndex) {
        mutableIntStateOf(currentTransition?.variantIndex ?: activeTransitionItem?.defaultVariantIndex ?: 0)
    }
    var selectedCategory by remember { mutableStateOf("All") }

    val panelBg = if (isDarkTheme) Color(0xFF14151F) else MaterialTheme.colorScheme.surface
    val accentCyan = Color(0xFF06B6D4)
    val brandCrimson = Color(0xFFE11D48)

    val categories = remember(transitions) {
        val base = MasterEffectsStarterCatalog.transitionCategories
        val extras = transitions.map { it.category }.distinct().filter { cat ->
            base.none { it.equals(cat, ignoreCase = true) }
        }
        (base + extras).filter { cat ->
            cat == "All" || transitions.any { it.category.equals(cat, ignoreCase = true) }
        }
    }

    val filteredTransitions = remember(transitions, selectedCategory) {
        if (selectedCategory == "All") transitions
        else transitions.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    fun buildCurrentConfig(): ClipTransitionConfig {
        if (!isTransitionActive) {
            return ClipTransitionConfig(type = VideoTransitionType.NONE, durationMs = durationMs)
        }
        val base = currentTransition ?: ClipTransitionConfig(type = activeType)
        val item = activeTransitionItem
        val resolvedVarIdx = if (item != null && item.variantOptions.isNotEmpty()) {
            variantIndex.coerceIn(0, item.variantOptions.lastIndex)
        } else {
            variantIndex
        }
        val resolvedVarLabel = item?.variantOptions?.getOrNull(resolvedVarIdx) ?: base.variantLabel
        return base.copy(
            durationMs = durationMs,
            intensity = intensity.coerceIn(0f, 1f),
            paramLabel = item?.paramMeta?.label ?: base.paramLabel,
            variantIndex = resolvedVarIdx,
            variantLabel = resolvedVarLabel,
            animateMode = animateMode,
            direction = direction
        )
    }

    val innerContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .then(
                    if (fillSheetHeight) Modifier.fillMaxSize()
                    else Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                )
                .padding(horizontal = 12.dp, vertical = if (hideOuterChrome) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!hideOuterChrome) {
                // Header: Cut pair indicator + count badge + Close (48.dp touch target)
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
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Brush.linearGradient(listOf(brandCrimson, accentCyan))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = StudioIcons.TransitionCut,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Video Transitions",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = brandCrimson.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${transitions.size}",
                                        color = brandCrimson,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "$outgoingClipTitle  ⇄  $incomingClipTitle",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDone,
                        modifier = Modifier.testTag("transitions_panel_close")
                    ) {
                        Icon(
                            imageVector = StudioIcons.X,
                            contentDescription = "Close transitions panel",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Category Filter Tabs
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(categories) { cat ->
                    val isSelected = selectedCategory.equals(cat, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { selectedCategory = cat }
                            .testTag("transition_cat_${cat.lowercase().replace(" ", "_")}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) brandCrimson else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = cat,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Live Animated Transition Grid (Expandable 3-snap sheet) OR Strip (Compact inline mode)
            if (fillSheetHeight) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 86.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("transitions_panel_grid")
                ) {
                    item(key = "tr_none_pinned") {
                        LiveAnimatedPreviewTile(
                            title = "None",
                            previewAnim = PreviewAnimSpec(),
                            isNoneTile = true,
                            isSelected = !isTransitionActive,
                            tileWidth = 82.dp,
                            previewHeight = 58.dp,
                            testTag = "transition_opt_none",
                            onClick = {
                                onSelectTransition(
                                    ClipTransitionConfig(
                                        type = VideoTransitionType.NONE,
                                        durationMs = durationMs
                                    )
                                )
                                onItemSelected()
                            }
                        )
                    }

                    gridItems(filteredTransitions, key = { it.id }) { item ->
                        val isSelected = when {
                            !activeCustomId.isNullOrBlank() -> activeCustomId == item.id
                            else -> activeType == item.baseType && currentTransition?.customName == item.name
                        }
                        val pair = clipPairFrames
                        LiveAnimatedPreviewTile(
                            title = item.name,
                            previewAnim = item.previewAnim,
                            previewUrl = item.previewUrl,
                            isSelected = isSelected,
                            isTransitionPair = true,
                            badgeText = item.sourceExtensionName?.take(7)
                                ?: if (!item.shaderEffectId.isNullOrBlank()) null
                                else if (item.v2Spec != null) "Core v2" else null,
                            tileWidth = 82.dp,
                            previewHeight = 58.dp,
                            testTag = "transition_opt_${item.id}",
                            liveFrameKey = if (pair != null) "${outClip?.id}_${inClip?.id}_${item.id}" else null,
                            liveFrameRenderer = if (pair != null && compositor != null) {
                                { phase ->
                                    compositor.renderTransitionThumbnailFrame(
                                        outBmp = pair.first,
                                        inBmp = pair.second,
                                        config = item.toClipTransitionConfig(),
                                        rawT = phase
                                    )
                                }
                            } else null,
                            onEditClick = if (isSelected) {
                                { showTimingDialog = true }
                            } else null,
                            onClick = {
                                durationMs = item.defaultDurationMs.coerceIn(100L, 3000L)
                                val defIntensity = item.paramMeta?.defaultNormalized ?: 0.5f
                                val defVariant = item.defaultVariantIndex
                                intensity = defIntensity
                                variantIndex = defVariant
                                onSelectTransition(
                                    item.toClipTransitionConfig(
                                        durationOverrideMs = durationMs,
                                        intensityOverride = defIntensity,
                                        variantIndexOverride = defVariant
                                    ).copy(animateMode = animateMode, direction = direction)
                                )
                                onPreviewTransition()
                                onItemSelected()
                            }
                        )
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item(key = "tr_none_pinned") {
                        LiveAnimatedPreviewTile(
                            title = "None",
                            previewAnim = PreviewAnimSpec(),
                            isNoneTile = true,
                            isSelected = !isTransitionActive,
                            tileWidth = 76.dp,
                            previewHeight = 58.dp,
                            testTag = "transition_opt_none",
                            onClick = {
                                onSelectTransition(
                                    ClipTransitionConfig(
                                        type = VideoTransitionType.NONE,
                                        durationMs = durationMs
                                    )
                                )
                                onItemSelected()
                            }
                        )
                    }

                    items(filteredTransitions, key = { it.id }) { item ->
                        val isSelected = when {
                            !activeCustomId.isNullOrBlank() -> activeCustomId == item.id
                            else -> activeType == item.baseType && currentTransition?.customName == item.name
                        }
                        val pair = clipPairFrames
                        LiveAnimatedPreviewTile(
                            title = item.name,
                            previewAnim = item.previewAnim,
                            previewUrl = item.previewUrl,
                            isSelected = isSelected,
                            isTransitionPair = true,
                            badgeText = item.sourceExtensionName?.take(7)
                                ?: if (!item.shaderEffectId.isNullOrBlank()) null
                                else if (item.v2Spec != null) "Core v2" else null,
                            tileWidth = 78.dp,
                            previewHeight = 58.dp,
                            testTag = "transition_opt_${item.id}",
                            liveFrameKey = if (pair != null) "${outClip?.id}_${inClip?.id}_${item.id}" else null,
                            liveFrameRenderer = if (pair != null && compositor != null) {
                                { phase ->
                                    compositor.renderTransitionThumbnailFrame(
                                        outBmp = pair.first,
                                        inBmp = pair.second,
                                        config = item.toClipTransitionConfig(),
                                        rawT = phase
                                    )
                                }
                            } else null,
                            onEditClick = if (isSelected) {
                                { showTimingDialog = true }
                            } else null,
                            onClick = {
                                durationMs = item.defaultDurationMs.coerceIn(100L, 3000L)
                                val defIntensity = item.paramMeta?.defaultNormalized ?: 0.5f
                                val defVariant = item.defaultVariantIndex
                                intensity = defIntensity
                                variantIndex = defVariant
                                onSelectTransition(
                                    item.toClipTransitionConfig(
                                        durationOverrideMs = durationMs,
                                        intensityOverride = defIntensity,
                                        variantIndexOverride = defVariant
                                    ).copy(animateMode = animateMode, direction = direction)
                                )
                                onPreviewTransition()
                                onItemSelected()
                            }
                        )
                    }
                }
            }

            // Direction / Shape Mode Chips (when the active transition supports variants)
            val variantOptions = activeTransitionItem?.variantOptions.orEmpty()
            if (isTransitionActive && variantOptions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = activeTransitionItem?.variantChipTitle ?: "Mode",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(66.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(variantOptions) { idx, label ->
                            val chipSelected = variantIndex == idx
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        variantIndex = idx
                                        onSelectTransition(
                                            buildCurrentConfig().copy(
                                                variantIndex = idx,
                                                variantLabel = label
                                            )
                                        )
                                    }
                                    .testTag("transition_variant_chip_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (chipSelected) brandCrimson.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        if (chipSelected) brandCrimson else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Text(
                                        text = label,
                                        color = if (chipSelected) brandCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        fontWeight = if (chipSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Duration Slider (0.3s - 1.76s)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Duration",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(66.dp)
                )
                Slider(
                    value = (durationMs / 1000f).coerceIn(0.3f, 1.76f),
                    onValueChange = { sec ->
                        val rawMs = (sec * 1000f).roundToLong().coerceIn(300L, 1760L)
                        val snappedMs = when {
                            rawMs >= 1730L -> 1760L
                            rawMs <= 320L -> 300L
                            else -> ((rawMs / 50.0).roundToLong() * 50L).coerceIn(300L, 1760L)
                        }
                        durationMs = snappedMs
                        if (isTransitionActive) {
                            onSelectTransition(buildCurrentConfig().copy(durationMs = snappedMs))
                        }
                    },
                    onValueChangeFinished = {
                        if (isTransitionActive) {
                            onPreviewTransition()
                        }
                    },
                    valueRange = 0.3f..1.76f,
                    enabled = isTransitionActive,
                    colors = SliderDefaults.colors(
                        thumbColor = brandCrimson,
                        activeTrackColor = brandCrimson
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("transition_duration_slider")
                )
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = brandCrimson.copy(alpha = if (isTransitionActive) 0.14f else 0.06f),
                    border = BorderStroke(
                        0.75.dp,
                        if (isTransitionActive) brandCrimson.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    val durLabel = if (durationMs % 100L == 0L) {
                        String.format(Locale.US, "%.1fs", durationMs / 1000f)
                    } else {
                        String.format(Locale.US, "%.2fs", durationMs / 1000f)
                    }
                    Text(
                        text = durLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isTransitionActive) brandCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Intensity / Parameter Slider (0% - 100% or custom parameter unit)
            val paramMeta = activeTransitionItem?.paramMeta
            val paramLabel = paramMeta?.label ?: currentTransition?.paramLabel ?: "Intensity"
            val paramValueText = if (!isTransitionActive) {
                "--"
            } else {
                paramMeta?.formatValue(intensity) ?: "${(intensity * 100f).roundToInt()}%"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = paramLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(66.dp)
                )
                Slider(
                    value = intensity,
                    onValueChange = { next ->
                        val clamped = next.coerceIn(0f, 1f)
                        intensity = clamped
                        if (isTransitionActive) {
                            onSelectTransition(
                                buildCurrentConfig().copy(
                                    intensity = clamped,
                                    paramLabel = paramMeta?.label ?: currentTransition?.paramLabel
                                )
                            )
                        }
                    },
                    valueRange = 0f..1f,
                    enabled = isTransitionActive,
                    colors = SliderDefaults.colors(
                        thumbColor = accentCyan,
                        activeTrackColor = accentCyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("transition_intensity_slider")
                )
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = accentCyan.copy(alpha = if (isTransitionActive) 0.14f else 0.06f),
                    border = BorderStroke(
                        0.75.dp,
                        if (isTransitionActive) accentCyan.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Text(
                        text = paramValueText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isTransitionActive) accentCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Action Footer: Apply to All Cuts + Done (48.dp interactive targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onApplyToAllCuts(buildCurrentConfig()) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("transition_apply_all_cuts_btn")
                ) {
                    Icon(
                        imageVector = StudioIcons.TransitionCut,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (!isTransitionActive) "Clear All Cuts" else "Apply to All Cuts",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = brandCrimson, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("transition_done_btn")
                ) {
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }

    if (hideOuterChrome) {
        Box(modifier = modifier.fillMaxSize().testTag("transitions_panel_drawer")) {
            innerContent()
        }
    } else {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            color = panelBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 6.dp,
            modifier = modifier
                .fillMaxWidth()
                .testTag("transitions_panel_drawer")
        ) {
            innerContent()
        }
    }

    if (showTimingDialog && isTransitionActive) {
        UnifiedTimingPanelDialog(
            title = activeTransitionItem?.name ?: currentTransition?.customName ?: activeType.name.replace('_', ' '),
            subtitle = "Transition Timing & Direction",
            animateMode = animateMode,
            durationMs = durationMs,
            direction = direction,
            showDirection = true,
            onAnimateModeChange = { nextMode ->
                animateMode = nextMode
                onSelectTransition(buildCurrentConfig().copy(animateMode = nextMode))
                onPreviewTransition()
            },
            onDurationChange = { nextMs ->
                durationMs = nextMs.coerceIn(100L, 3000L)
                onSelectTransition(buildCurrentConfig().copy(durationMs = durationMs))
            },
            onDirectionChange = { nextDir ->
                direction = nextDir
                onSelectTransition(buildCurrentConfig().copy(direction = nextDir))
                onPreviewTransition()
            },
            onDismiss = { showTimingDialog = false }
        )
    }
}
