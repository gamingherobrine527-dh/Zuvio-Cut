package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BundledVideoEffectsRegistry
import com.example.data.CreatorFxCatalog
import com.example.data.MasterEffectsStarterCatalog
import com.example.engine.FrameCompositor
import com.example.model.AppliedEffectConfig
import com.example.model.AnimatePlacementMode
import com.example.model.EffectHubTab
import com.example.model.MotionDirection
import com.example.ui.components.UnifiedTimingPanelDialog
import com.example.model.MasterEffectItem
import com.example.model.MediaSourceType
import com.example.model.TimelineClip
import com.example.model.UserAiKeyConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Multi-Category Effects Hub Drawer for Zuvio Cut:
 *  1. Video Effects (Trending, Retro, Blur, Light, Shake, Glitch) — supports Clip | Timed Range toggle
 *  2. Body Effects (Trending, Superpowers, Portrait, Dark, Funny faces, Background, Selfie) — on-device Subject Cutout + Clip | Timed Range toggle
 *  3. Photo Effects (Trending, AI painting, AI Photo, Particle, Expressions, Motion, Split, Portrait, Face swap, Scene swap)
 *  4. AI Effects (AnyVid Agent, ColorPop Hair, Magic HairStyle, New-age Arts) — strictly local BYOK API key or AI JSON
 */
@Composable
fun EffectsHubDrawer(
    selectedClip: TimelineClip?,
    videoEffects: List<MasterEffectItem>,
    bodyEffects: List<MasterEffectItem>,
    photoEffects: List<MasterEffectItem>,
    aiEffects: List<MasterEffectItem>,
    userAiKeys: UserAiKeyConfig,
    hasActiveAiEndpoints: Boolean,
    isRunningAiEffect: Boolean,
    initialTab: EffectHubTab = EffectHubTab.VIDEO,
    activeVisualClip: TimelineClip? = selectedClip,
    samplePlayheadMs: Long = 0L,
    compositor: FrameCompositor? = null,
    onApplyEffect: (item: MasterEffectItem, asTimedRange: Boolean, intensity: Float) -> Unit,
    onUpdateEffectIntensity: (Float) -> Unit,
    onUpdateEffectDuration: (Long) -> Unit = {},
    onUpdateEffectTiming: (AnimatePlacementMode, Long, MotionDirection) -> Unit = { _, dur, _ -> onUpdateEffectDuration(dur) },
    onUpdateEffectParamsJson: (String) -> Unit = {},
    hasAudioTrack: Boolean = false,
    onClearClipEffect: () -> Unit,
    onRunAiEffect: (item: MasterEffectItem, customPrompt: String) -> Unit,
    onOpenByokKeys: () -> Unit,
    onOpenLegacyAnimate: () -> Unit,
    onOpenLightOptics: () -> Unit,
    onClose: () -> Unit,
    hideOuterChrome: Boolean = false,
    fillSheetHeight: Boolean = false,
    onItemSelected: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val brandCrimson = Color(0xFFE11D48)
    var showEffectTimingDialog by remember { mutableStateOf(false) }

    val previewSourceClip = activeVisualClip ?: selectedClip
    var baseClipFrame by remember(previewSourceClip?.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(
        compositor,
        previewSourceClip?.id,
        previewSourceClip?.mediaPath,
        previewSourceClip?.demoSceneId
    ) {
        if (compositor == null || previewSourceClip == null) {
            baseClipFrame = null
            return@LaunchedEffect
        }
        val captured = withContext(Dispatchers.Default) {
            val sampleMs = samplePlayheadMs.coerceIn(
                previewSourceClip.startMs,
                (previewSourceClip.endMs - 1L).coerceAtLeast(previewSourceClip.startMs)
            )
            compositor.captureClipThumbnailFrame(previewSourceClip, sampleMs, width = 96, height = 96)
        }
        baseClipFrame = captured
    }

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var selectedCategory by remember(activeTab) { mutableStateOf("All") }
    var applyAsTimedRange by remember { mutableStateOf(true) }
    var intensity by remember(selectedClip?.id, selectedClip?.appliedEffect?.effectId) {
        mutableFloatStateOf(selectedClip?.appliedEffect?.intensity ?: 0.80f)
    }
    var durationSec by remember(selectedClip?.id, selectedClip?.appliedEffect?.effectId) {
        val ms = selectedClip?.appliedEffect?.durationMs
            ?: if (selectedClip?.sourceType == MediaSourceType.EFFECT_ADJUSTMENT) selectedClip.durationMs else 1800L
        mutableFloatStateOf(ms.coerceIn(300L, 6000L) / 1000f)
    }

    var selectedAiPreset by remember(aiEffects) { mutableStateOf(aiEffects.firstOrNull()) }
    var aiPromptText by remember(selectedAiPreset?.id) {
        mutableStateOf(selectedAiPreset?.promptTemplate.orEmpty())
    }

    val currentList = when (activeTab) {
        EffectHubTab.VIDEO -> videoEffects
        EffectHubTab.BODY -> bodyEffects
        EffectHubTab.PHOTO -> photoEffects
        EffectHubTab.AI -> aiEffects
    }

    val categories = remember(activeTab, currentList) {
        when (activeTab) {
            EffectHubTab.VIDEO -> MasterEffectsStarterCatalog.videoEffectCategories
            else -> {
                val base = when (activeTab) {
                    EffectHubTab.VIDEO -> MasterEffectsStarterCatalog.videoEffectCategories
                    EffectHubTab.BODY -> MasterEffectsStarterCatalog.bodyEffectCategories
                    EffectHubTab.PHOTO -> MasterEffectsStarterCatalog.photoEffectCategories
                    EffectHubTab.AI -> MasterEffectsStarterCatalog.aiEffectCategories
                }
                val dynamicExtras = currentList.map { it.category }.distinct().filter { cat ->
                    base.none { it.equals(cat, ignoreCase = true) }
                }
                base + dynamicExtras
            }
        }
    }

    val filteredItems = remember(activeTab, currentList, selectedCategory) {
        if (selectedCategory == "All") {
            currentList
        } else if (activeTab == EffectHubTab.VIDEO) {
            currentList.filter { BundledVideoEffectsRegistry.matchesVideoCategoryTab(it.category, selectedCategory) }
        } else {
            currentList.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
    }

    val activeEffect: AppliedEffectConfig? = selectedClip?.appliedEffect

    val innerContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .then(if (fillSheetHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(horizontal = 12.dp, vertical = if (hideOuterChrome) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!hideOuterChrome) {
                // Top bar: Title + Legacy Animate/Light shortcuts + Close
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
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = brandCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Effects Hub",
                            color = cs.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = cs.surfaceVariant,
                            modifier = Modifier
                                .clickable(onClick = onOpenLegacyAnimate)
                                .testTag("effects_hub_open_animate")
                        ) {
                            Text(
                                text = "Animate",
                                color = cs.onSurfaceVariant,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = cs.surfaceVariant,
                            modifier = Modifier
                                .clickable(onClick = onOpenLightOptics)
                                .testTag("effects_hub_open_light")
                        ) {
                            Text(
                                text = "Light FX",
                                color = cs.onSurfaceVariant,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("effects_hub_close")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Effects Hub", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // 4 Sub-Tabs: Video | Body | Photo | AI Effects
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EffectHubTabItem(
                    label = "Video",
                    count = videoEffects.size,
                    icon = Icons.Rounded.Videocam,
                    selected = activeTab == EffectHubTab.VIDEO,
                    modifier = Modifier.weight(1f).testTag("effects_tab_video")
                ) { activeTab = EffectHubTab.VIDEO; selectedCategory = "All" }

                EffectHubTabItem(
                    label = "Body",
                    count = bodyEffects.size,
                    icon = Icons.Rounded.SelfImprovement,
                    selected = activeTab == EffectHubTab.BODY,
                    modifier = Modifier.weight(1f).testTag("effects_tab_body")
                ) { activeTab = EffectHubTab.BODY; selectedCategory = "All" }

                EffectHubTabItem(
                    label = "Photo",
                    count = photoEffects.size,
                    icon = Icons.Rounded.PhotoFilter,
                    selected = activeTab == EffectHubTab.PHOTO,
                    modifier = Modifier.weight(1f).testTag("effects_tab_photo")
                ) { activeTab = EffectHubTab.PHOTO; selectedCategory = "All" }

                EffectHubTabItem(
                    label = "AI FX",
                    count = aiEffects.size,
                    icon = Icons.Rounded.Bolt,
                    selected = activeTab == EffectHubTab.AI,
                    modifier = Modifier.weight(1f).testTag("effects_tab_ai")
                ) { activeTab = EffectHubTab.AI; selectedCategory = "All" }
            }

            // Featured Creator FX Tools row (top of Video Effects & Photo Effects tabs)
            if (activeTab == EffectHubTab.VIDEO || activeTab == EffectHubTab.PHOTO) {
                CreatorFxToolsRow(
                    activeTab = activeTab,
                    activeEffect = activeEffect,
                    onSelectTool = { item ->
                        onApplyEffect(item, applyAsTimedRange && activeTab != EffectHubTab.PHOTO, intensity)
                        onItemSelected()
                    }
                )
            }

            // Category Filter Pills + Resource Boy "More" tile
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "effects_resource_boy_more") {
                    com.example.ui.components.ResourceBoyMoreTile(
                        compactChip = true,
                        testTag = "effects_resource_boy_more"
                    )
                }
                items(categories) { cat ->
                    val isSelected = selectedCategory.equals(cat, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) brandCrimson else cs.surfaceVariant,
                        modifier = Modifier
                            .clickable { selectedCategory = cat }
                            .testTag("effects_cat_${cat.lowercase().replace(" ", "_")}")
                    ) {
                        Text(
                            text = cat,
                            color = if (isSelected) Color.White else cs.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Clip | Timed Range attachment toggle (Video & Body Effects)
            if (activeTab == EffectHubTab.VIDEO || activeTab == EffectHubTab.BODY) {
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
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (activeTab == EffectHubTab.BODY) "Cutout Attach:" else "Attach Mode:",
                            color = cs.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = cs.surfaceVariant,
                        border = BorderStroke(1.dp, cs.outlineVariant)
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (!applyAsTimedRange) brandCrimson else Color.Transparent)
                                    .clickable { applyAsTimedRange = false }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("effects_mode_clip")
                            ) {
                                Text(
                                    text = "Selected Clip",
                                    color = if (!applyAsTimedRange) Color.White else cs.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (applyAsTimedRange) brandCrimson else Color.Transparent)
                                    .clickable { applyAsTimedRange = true }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("effects_mode_range")
                            ) {
                                Text(
                                    text = "Timed Range Strip",
                                    color = if (applyAsTimedRange) Color.White else cs.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Live Animated Preview Grid (Full expandable sheet) OR Carousel (Compact inline mode)
            if (fillSheetHeight) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 86.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 96.dp)
                        .fillMaxWidth()
                        .testTag("effects_hub_grid")
                ) {
                    if (activeTab != EffectHubTab.AI) {
                        item(key = "fx_none") {
                            LiveAnimatedPreviewTile(
                                title = "None",
                                previewAnim = com.example.model.PreviewAnimSpec(),
                                isNoneTile = true,
                                isSelected = activeEffect == null,
                                testTag = "effects_tile_none",
                                onClick = {
                                    onClearClipEffect()
                                    onItemSelected()
                                }
                            )
                        }
                    }

                    gridItems(filteredItems, key = { it.id }) { item ->
                        val isSelected = if (activeTab == EffectHubTab.AI) {
                            selectedAiPreset?.id == item.id
                        } else {
                            activeEffect?.effectId == item.id
                        }
                        val capturedBase = baseClipFrame
                        val tileBadge = when {
                            item.requiresHuman -> "Human"
                            item.sourceExtensionName != null -> item.sourceExtensionName.take(8)
                            item.requiresSubjectCutout -> "Cutout"
                            activeTab == EffectHubTab.VIDEO && item.category.equals("Comics", ignoreCase = true) -> "Comics"
                            activeTab == EffectHubTab.VIDEO && item.category.equals("Texture", ignoreCase = true) -> "Texture"
                            activeTab == EffectHubTab.VIDEO && item.category.equals("Screen", ignoreCase = true) -> "Screen"
                            else -> null
                        }
                        LiveAnimatedPreviewTile(
                            title = item.name,
                            previewAnim = item.previewAnim,
                            previewUrl = item.previewUrl,
                            isSelected = isSelected,
                            requiresSubjectCutout = item.requiresSubjectCutout || item.requiresHuman,
                            cutoutLayer = item.cutoutLayer,
                            badgeText = tileBadge,
                            testTag = "effects_tile_${item.id}",
                            liveFrameKey = if (capturedBase != null) "${previewSourceClip?.id}_${item.id}" else null,
                            liveFrameRenderer = if (capturedBase != null && compositor != null) {
                                { phase ->
                                    compositor.renderEffectThumbnailFrame(
                                        baseFrame = capturedBase,
                                        effect = item.toAppliedEffectConfig(),
                                        cacheKey = "thumb_cutout_${previewSourceClip?.id}",
                                        phase = phase
                                    )
                                }
                            } else null,
                            onEditClick = if (activeTab != EffectHubTab.AI && isSelected) {
                                { showEffectTimingDialog = true }
                            } else null,
                            onClick = {
                                if (activeTab == EffectHubTab.AI) {
                                    selectedAiPreset = item
                                    aiPromptText = item.promptTemplate.ifBlank { "Apply ${item.name} artistic style" }
                                    onItemSelected()
                                } else {
                                    onApplyEffect(item, applyAsTimedRange && activeTab != EffectHubTab.PHOTO, intensity)
                                    onItemSelected()
                                }
                            }
                        )
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    if (activeTab != EffectHubTab.AI) {
                        item(key = "fx_none") {
                            LiveAnimatedPreviewTile(
                                title = "None",
                                previewAnim = com.example.model.PreviewAnimSpec(),
                                isNoneTile = true,
                                isSelected = activeEffect == null,
                                testTag = "effects_tile_none",
                                onClick = {
                                    onClearClipEffect()
                                    onItemSelected()
                                }
                            )
                        }
                    }

                    items(filteredItems, key = { it.id }) { item ->
                        val isSelected = if (activeTab == EffectHubTab.AI) {
                            selectedAiPreset?.id == item.id
                        } else {
                            activeEffect?.effectId == item.id
                        }
                        val capturedBase = baseClipFrame
                        val tileBadge = when {
                            item.requiresHuman -> "Human"
                            item.sourceExtensionName != null -> item.sourceExtensionName.take(8)
                            item.requiresSubjectCutout -> "Cutout"
                            activeTab == EffectHubTab.VIDEO && item.category.equals("Comics", ignoreCase = true) -> "Comics"
                            activeTab == EffectHubTab.VIDEO && item.category.equals("Texture", ignoreCase = true) -> "Texture"
                            activeTab == EffectHubTab.VIDEO && item.category.equals("Screen", ignoreCase = true) -> "Screen"
                            else -> null
                        }
                        LiveAnimatedPreviewTile(
                            title = item.name,
                            previewAnim = item.previewAnim,
                            previewUrl = item.previewUrl,
                            isSelected = isSelected,
                            requiresSubjectCutout = item.requiresSubjectCutout || item.requiresHuman,
                            cutoutLayer = item.cutoutLayer,
                            badgeText = tileBadge,
                            testTag = "effects_tile_${item.id}",
                            liveFrameKey = if (capturedBase != null) "${previewSourceClip?.id}_${item.id}" else null,
                            liveFrameRenderer = if (capturedBase != null && compositor != null) {
                                { phase ->
                                    compositor.renderEffectThumbnailFrame(
                                        baseFrame = capturedBase,
                                        effect = item.toAppliedEffectConfig(),
                                        cacheKey = "thumb_cutout_${previewSourceClip?.id}",
                                        phase = phase
                                    )
                                }
                            } else null,
                            onEditClick = if (activeTab != EffectHubTab.AI && isSelected) {
                                { showEffectTimingDialog = true }
                            } else null,
                            onClick = {
                                if (activeTab == EffectHubTab.AI) {
                                    selectedAiPreset = item
                                    aiPromptText = item.promptTemplate.ifBlank { "Apply ${item.name} artistic style" }
                                    onItemSelected()
                                } else {
                                    onApplyEffect(item, applyAsTimedRange && activeTab != EffectHubTab.PHOTO, intensity)
                                    onItemSelected()
                                }
                            }
                        )
                    }
                }
            }

            // Bottom Controls: Intensity Slider (Video/Body/Photo) OR BYOK Prompt Runner (AI Effects)
            if (activeTab == EffectHubTab.AI) {
                val hasKeyOrJson = userAiKeys.hasAnyKey || hasActiveAiEndpoints
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = if (hasKeyOrJson) Color(0xFF10B981) else Color(0xFFF59E0B),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (hasKeyOrJson) "BYOK Local Key / AI JSON Ready" else "Add your own API Key or AI JSON",
                                color = cs.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!hasKeyOrJson) {
                            Text(
                                text = "Configure Keys >",
                                color = brandCrimson,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable(onClick = onOpenByokKeys)
                                    .testTag("effects_ai_open_byok")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = aiPromptText,
                            onValueChange = { aiPromptText = it },
                            placeholder = { Text("Describe AI style transformation...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("effects_ai_prompt_input"),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = brandCrimson,
                                unfocusedBorderColor = cs.outlineVariant
                            )
                        )
                        Button(
                            onClick = {
                                val chosen = selectedAiPreset ?: aiEffects.firstOrNull() ?: return@Button
                                onRunAiEffect(chosen, aiPromptText.ifBlank { chosen.promptTemplate })
                            },
                            enabled = !isRunningAiEffect && aiPromptText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = brandCrimson),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier.testTag("effects_ai_run_button")
                        ) {
                            if (isRunningAiEffect) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Text("Run AI", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (activeEffect != null) {
                AnimatedVisibility(visible = true) {
                    if (CreatorFxCatalog.isCreatorFx(activeEffect)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = if (fillSheetHeight) 172.dp else 260.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            CreatorFxInlineControlPanel(
                                clipId = selectedClip?.id.orEmpty(),
                                activeEffect = activeEffect,
                                hasAudioTrack = hasAudioTrack,
                                onUpdateParamsJson = onUpdateEffectParamsJson,
                                onUpdateIntensity = {
                                    intensity = it
                                    onUpdateEffectIntensity(it)
                                }
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = brandCrimson, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Intensity • ${(intensity * 100f).roundToInt()}%",
                                    color = cs.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(126.dp)
                                )
                                Slider(
                                    value = intensity,
                                    onValueChange = {
                                        intensity = it
                                        onUpdateEffectIntensity(it)
                                    },
                                    valueRange = 0.15f..1.0f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = brandCrimson,
                                        activeTrackColor = brandCrimson
                                    ),
                                    modifier = Modifier.weight(1f).testTag("effects_intensity_slider")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Duration • ${String.format(Locale.US, "%.1f", durationSec)}s",
                                    color = cs.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(126.dp)
                                )
                                Slider(
                                    value = durationSec,
                                    onValueChange = {
                                        durationSec = it
                                        onUpdateEffectDuration((it * 1000f).roundToLong())
                                    },
                                    valueRange = 0.3f..6.0f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = brandCrimson,
                                        activeTrackColor = brandCrimson
                                    ),
                                    modifier = Modifier.weight(1f).testTag("effects_duration_slider")
                                )
                            }
                            if (activeEffect.requiresHuman) {
                                Text(
                                    text = "Best on clips with a visible person (ML Kit detection)",
                                    color = cs.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(start = 23.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (hideOuterChrome) {
        Box(modifier = Modifier.fillMaxSize().testTag("effects_hub_drawer")) {
            innerContent()
        }
    } else {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("effects_hub_drawer"),
            color = cs.surface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
            shadowElevation = 10.dp
        ) {
            innerContent()
        }
    }

    val currentFxForTiming = activeEffect
    if (showEffectTimingDialog && currentFxForTiming != null) {
        UnifiedTimingPanelDialog(
            title = currentFxForTiming.name,
            subtitle = "Effect Timing & Direction",
            animateMode = currentFxForTiming.animateMode,
            durationMs = currentFxForTiming.durationMs,
            direction = currentFxForTiming.direction,
            showDirection = true,
            onAnimateModeChange = { nextMode ->
                onUpdateEffectTiming(nextMode, currentFxForTiming.durationMs, currentFxForTiming.direction)
            },
            onDurationChange = { nextMs ->
                onUpdateEffectTiming(currentFxForTiming.animateMode, nextMs, currentFxForTiming.direction)
            },
            onDirectionChange = { nextDir ->
                onUpdateEffectTiming(currentFxForTiming.animateMode, currentFxForTiming.durationMs, nextDir)
            },
            onDismiss = { showEffectTimingDialog = false }
        )
    }
}

@Composable
private fun EffectHubTabItem(
    label: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val brandCrimson = Color(0xFFE11D48)
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) brandCrimson.copy(alpha = 0.12f) else cs.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) brandCrimson else cs.outlineVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) brandCrimson else cs.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                color = if (selected) brandCrimson else cs.onSurface,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (count > 0) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "$count",
                    color = if (selected) brandCrimson else cs.onSurfaceVariant,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
