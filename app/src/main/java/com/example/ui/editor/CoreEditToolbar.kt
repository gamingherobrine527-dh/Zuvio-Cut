package com.example.ui.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CaptionTemplatePreset
import com.example.data.FilterPreset
import com.example.data.SubtitleCue
import com.example.engine.FrameCompositor
import com.example.model.AspectRatioPreset
import com.example.model.BlendModeOption
import com.example.model.CanvasBackgroundConfig
import com.example.model.CanvasBackgroundType
import com.example.model.ClipAnimationConfig
import com.example.model.ClipCropConfig
import com.example.model.ClipFadeConfig
import com.example.engine.photo.PhotoStyleCatalog
import com.example.model.ClipMaskConfig
import com.example.model.ClipMaskShape
import com.example.model.ClipTransform
import com.example.model.ColorGradeConfig
import com.example.model.LightEffectConfig
import com.example.model.MagnifierConfig
import com.example.model.MediaSourceType
import com.example.model.ProjectTimeline
import com.example.model.TextOverlayConfig
import com.example.model.TimelineClip
import com.example.model.VideoSvgElementConfig
import com.example.ui.icons.StudioIcons
import com.example.ui.photo.PhotoElementsSheet
import kotlin.math.roundToInt

/**
 * CapCut-style 10-tool Default Primary Bottom Dock (single row, zero stacked duplicate bars).
 * Secondary tools (Stickers, Draw, Templates) live cleanly inside Overlay and Effects sub-menus.
 */
enum class PrimaryDockTool(
    val label: String,
    val icon: ImageVector,
    val accentPink: Boolean = false
) {
    EDIT("Edit", StudioIcons.Scissors),
    AUDIO("Audio", StudioIcons.Music, accentPink = true),
    TEXT("Text", StudioIcons.Type),
    CAPTIONS("Captions", StudioIcons.Captions, accentPink = true),
    AI("AI", StudioIcons.Sparkles, accentPink = true),
    EFFECTS("Effects", StudioIcons.Wand2),
    OVERLAY("Overlay", StudioIcons.Layers, accentPink = true),
    FILTERS("Filters", StudioIcons.Filters),
    ADJUST("Adjust", StudioIcons.SlidersHorizontal, accentPink = true),
    RATIO("Ratio", StudioIcons.Ratio),
    BACKGROUND("Background", StudioIcons.BackgroundCanvas, accentPink = true)
}

enum class DockRowMode {
    PRIMARY,
    EDIT_SUBMENU,
    OVERLAY_SUBMENU,
    EFFECTS_SUBMENU
}

enum class ActiveToolPanel {
    NONE,
    VOLUME,
    SPEED,
    OPACITY,
    CROP,
    TRANSFORM,
    MASK,
    TIMING,
    MAGNIFY,
    SPACES,
    ELEMENTS,
    SVG_STYLE
}

private data class ContextualDockAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val highlighted: Boolean = false,
    val accentTint: Color? = null,
    val dimmed: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun CoreEditToolbar(
    selectedClip: TimelineClip?,
    timeline: ProjectTimeline,
    playheadMs: Long,
    isPlaying: Boolean,
    isDarkTheme: Boolean,
    compositor: FrameCompositor,
    captionTemplates: List<CaptionTemplatePreset>,
    isLandscapeInspector: Boolean,
    onTogglePlay: () -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onReplace: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleReverse: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onBlendModeChange: (BlendModeOption) -> Unit,
    onCropChange: ((ClipCropConfig) -> ClipCropConfig) -> Unit,
    onMaskChange: (ClipMaskShape) -> Unit,
    onUpdateMaskConfig: ((ClipMaskConfig) -> ClipMaskConfig) -> Unit = {},
    onAddSvgElement: (kind: String, token: String, title: String, arrowEnd: Boolean, dashed: Boolean) -> Unit = { _, _, _, _, _ -> },
    onUpdateSvgElement: ((VideoSvgElementConfig) -> VideoSvgElementConfig) -> Unit = {},
    onMaskPanelActiveChange: (Boolean) -> Unit = {},
    onTransformChange: ((ClipTransform) -> ClipTransform) -> Unit,
    onFreezeFrame: () -> Unit,
    onUnlinkAudio: () -> Unit,
    onOpenBgRemover: () -> Unit,
    onQuickAddText: () -> Unit,
    onOpenFreehandDraw: () -> Unit,
    onOpenAssetsHub: (topTab: Int, assetsSubTab: Int) -> Unit,
    onOpenAiAvatars: () -> Unit = {},
    onOpenBeatsMode: () -> Unit = {},
    onSetAspectRatio: (AspectRatioPreset) -> Unit = {},
    onUpdateCanvasBackground: (applyToAll: Boolean, (CanvasBackgroundConfig) -> CanvasBackgroundConfig) -> Unit = { _, _ -> },
    onApplyCaptionTemplate: (CaptionTemplatePreset) -> Unit,
    onImportSubtitleFile: (android.net.Uri, CaptionTemplatePreset?) -> Unit,
    onCommitCaptionCues: (List<SubtitleCue>, CaptionTemplatePreset?) -> Unit,
    onTextChange: ((TextOverlayConfig) -> TextOverlayConfig) -> Unit,
    onUpdateAnimation: ((ClipAnimationConfig) -> ClipAnimationConfig) -> Unit,
    onUpdateLightEffect: ((LightEffectConfig) -> LightEffectConfig) -> Unit,
    onUpdateFades: ((ClipFadeConfig) -> ClipFadeConfig) -> Unit,
    onApplyFilterPreset: (FilterPreset) -> Unit,
    onUpdateColorGrade: ((ColorGradeConfig) -> ColorGradeConfig) -> Unit,
    onNudgeTiming: (Long, Long) -> Unit,
    externalToolRequest: Pair<PrimaryDockTool, Int>? = null,
    onOpen3DPerspective: () -> Unit = {},
    onOpenCamera3DSheet: () -> Unit = {},
    onOpenCollagePrintDrawer: () -> Unit = {},
    onAddMagnifier: () -> Unit = {},
    onUpdateMagnifier: ((MagnifierConfig) -> MagnifierConfig) -> Unit = {},
    onAddBreakMarker: () -> Unit = {},
    aiLabState: com.example.model.AiLabUiState = com.example.model.AiLabUiState.Idle,
    activeAiEndpoints: List<com.example.model.ExtensionAiEndpoint> = emptyList(),
    spacesLibrary: List<com.example.model.SpaceLibraryItem> = emptyList(),
    onGenerateAiInEditor: (com.example.model.GeneratedAssetType, String, com.example.model.TtsLanguageOption, Boolean, String?) -> Unit = { _, _, _, _, _ -> },
    onAddSpaceClip: (com.example.model.SpaceLibraryItem) -> Unit = {},
    onUpdateSpaceConfig: ((com.example.model.SpaceElementConfig) -> com.example.model.SpaceElementConfig) -> Unit = {},
    videoEffects: List<com.example.model.MasterEffectItem> = com.example.data.MasterEffectsStarterCatalog.builtInVideoEffects,
    bodyEffects: List<com.example.model.MasterEffectItem> = com.example.data.MasterEffectsStarterCatalog.builtInBodyEffects,
    photoEffects: List<com.example.model.MasterEffectItem> = com.example.data.MasterEffectsStarterCatalog.builtInPhotoEffects,
    aiEffects: List<com.example.model.MasterEffectItem> = com.example.data.MasterEffectsStarterCatalog.builtInAiEffects,
    userAiKeys: com.example.model.UserAiKeyConfig = com.example.model.UserAiKeyConfig(),
    onApplyHubEffect: (com.example.model.MasterEffectItem, Boolean, Float) -> Unit = { _, _, _ -> },
    onUpdateEffectIntensity: (Float) -> Unit = {},
    onUpdateEffectDuration: (Long) -> Unit = {},
    onUpdateEffectTiming: (com.example.model.AnimatePlacementMode, Long, com.example.model.MotionDirection) -> Unit = { _, dur, _ -> onUpdateEffectDuration(dur) },
    onUpdateEffectParamsJson: (String) -> Unit = {},
    hasAudioTrack: Boolean = false,
    onClearClipEffect: () -> Unit = {},
    onRunAiHubEffect: (com.example.model.MasterEffectItem, String) -> Unit = { _, _ -> },
    onOpenByokSettings: () -> Unit = {},
    onOpenEffectsSheet: ((com.example.model.EffectHubTab) -> Unit)? = null,
    onOpenCaptionsSheet: ((Boolean) -> Unit)? = null,
    onOpenElementsSheet: (() -> Unit)? = null,
    onOpenTextEditDrawer: (() -> Unit)? = null,
    isEffectsSheetOpen: Boolean = false,
    isCaptionsSheetOpen: Boolean = false,
    isElementsSheetOpen: Boolean = false,
    legacyAnimateRequestNonce: Int = 0,
    modifier: Modifier = Modifier
) {
    var dockRowMode by remember { mutableStateOf(DockRowMode.PRIMARY) }
    var activeDrawerTool by remember { mutableStateOf<PrimaryDockTool?>(null) }
    var effectsHubInitialTab by remember { mutableStateOf(com.example.model.EffectHubTab.VIDEO) }
    var showLegacyAnimateInEffects by remember { mutableStateOf(false) }
    var activeEditSubPanel by remember(selectedClip?.id) {
        mutableStateOf(
            when (selectedClip?.sourceType) {
                MediaSourceType.MAGNIFIER -> ActiveToolPanel.MAGNIFY
                MediaSourceType.SPACE_ELEMENT -> ActiveToolPanel.SPACES
                MediaSourceType.SVG_ELEMENT -> ActiveToolPanel.SVG_STYLE
                else -> ActiveToolPanel.NONE
            }
        )
    }
    var recentSvgIds by remember { mutableStateOf(emptyList<String>()) }
    var bgApplyToAll by remember(timeline.applyBackgroundToAll) { mutableStateOf(timeline.applyBackgroundToAll) }
    var lastAutoSwappedClipId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeEditSubPanel, activeDrawerTool) {
        onMaskPanelActiveChange(activeDrawerTool == null && activeEditSubPanel == ActiveToolPanel.MASK)
    }

    // CapCut behavior: selecting a clip on the timeline automatically swaps the single bottom row into Edit sub-menu;
    // selecting a Magnifier, Space, or SVG Element clip opens its inspector immediately; deselecting returns to the Primary dock.
    LaunchedEffect(selectedClip?.id) {
        val cid = selectedClip?.id
        if (cid == null) {
            lastAutoSwappedClipId = null
            if (activeEditSubPanel != ActiveToolPanel.ELEMENTS) {
                activeEditSubPanel = ActiveToolPanel.NONE
            }
            if (dockRowMode == DockRowMode.EDIT_SUBMENU) {
                dockRowMode = DockRowMode.PRIMARY
            }
        } else if (cid != lastAutoSwappedClipId) {
            lastAutoSwappedClipId = cid
            if (selectedClip.sourceType == MediaSourceType.MAGNIFIER) {
                activeDrawerTool = null
                activeEditSubPanel = ActiveToolPanel.MAGNIFY
                dockRowMode = DockRowMode.EDIT_SUBMENU
            } else if (selectedClip.sourceType == MediaSourceType.SPACE_ELEMENT) {
                activeDrawerTool = null
                activeEditSubPanel = ActiveToolPanel.SPACES
                dockRowMode = DockRowMode.EDIT_SUBMENU
            } else if (selectedClip.sourceType == MediaSourceType.SVG_ELEMENT) {
                activeDrawerTool = null
                activeEditSubPanel = ActiveToolPanel.SVG_STYLE
                dockRowMode = DockRowMode.EDIT_SUBMENU
            } else if (activeDrawerTool == null) {
                dockRowMode = DockRowMode.EDIT_SUBMENU
            }
        }
    }

    LaunchedEffect(externalToolRequest) {
        if (externalToolRequest != null) {
            when (externalToolRequest.first) {
                PrimaryDockTool.TEXT -> {
                    if (onOpenCaptionsSheet != null) {
                        activeDrawerTool = null
                        activeEditSubPanel = ActiveToolPanel.NONE
                        onOpenCaptionsSheet(true)
                    } else {
                        activeDrawerTool = PrimaryDockTool.TEXT
                        activeEditSubPanel = ActiveToolPanel.NONE
                    }
                }
                PrimaryDockTool.CAPTIONS -> {
                    if (onOpenCaptionsSheet != null) {
                        activeDrawerTool = null
                        activeEditSubPanel = ActiveToolPanel.NONE
                        onOpenCaptionsSheet(false)
                    } else {
                        activeDrawerTool = PrimaryDockTool.CAPTIONS
                        activeEditSubPanel = ActiveToolPanel.NONE
                    }
                }
                PrimaryDockTool.EFFECTS -> {
                    if (onOpenEffectsSheet != null) {
                        activeDrawerTool = null
                        activeEditSubPanel = ActiveToolPanel.NONE
                        onOpenEffectsSheet(effectsHubInitialTab)
                    } else {
                        activeDrawerTool = PrimaryDockTool.EFFECTS
                        activeEditSubPanel = ActiveToolPanel.NONE
                    }
                }
                PrimaryDockTool.OVERLAY -> {
                    activeDrawerTool = null
                    activeEditSubPanel = ActiveToolPanel.NONE
                    dockRowMode = DockRowMode.OVERLAY_SUBMENU
                }
                else -> {
                    activeDrawerTool = externalToolRequest.first
                    activeEditSubPanel = ActiveToolPanel.NONE
                }
            }
        }
    }

    LaunchedEffect(legacyAnimateRequestNonce) {
        if (legacyAnimateRequestNonce > 0) {
            showLegacyAnimateInEffects = true
            activeDrawerTool = PrimaryDockTool.EFFECTS
            activeEditSubPanel = ActiveToolPanel.NONE
        }
    }

    val cardBg = if (isDarkTheme) Color(0xFF16161E) else Color.White
    val dockBg = if (isDarkTheme) Color(0xFF0E0E14) else Color.White

    fun returnToPrimaryDock() {
        dockRowMode = DockRowMode.PRIMARY
        activeDrawerTool = null
        activeEditSubPanel = ActiveToolPanel.NONE
    }

    val effectiveBackground = remember(timeline, selectedClip?.id, bgApplyToAll) {
        if (!bgApplyToAll && selectedClip != null && selectedClip.background.type != CanvasBackgroundType.NONE) {
            selectedClip.background
        } else {
            timeline.canvasBackground
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        // 1. Optional Expandable Suite Drawer (Text/Captions, Effects, Filters, Adjust, Ratio, Background)
        val showSuiteDrawer = activeDrawerTool != null
        if (showSuiteDrawer && activeDrawerTool == PrimaryDockTool.EFFECTS && !showLegacyAnimateInEffects && onOpenEffectsSheet == null) {
            val activeVisualClip = remember(selectedClip, timeline, playheadMs) {
                val isSelectedVisual = selectedClip != null &&
                    selectedClip.sourceType != MediaSourceType.DEVICE_AUDIO &&
                    selectedClip.sourceType != MediaSourceType.DEMO_AUDIO &&
                    selectedClip.sourceType != MediaSourceType.EFFECT_ADJUSTMENT
                if (isSelectedVisual) {
                    selectedClip
                } else {
                    val videoClips = timeline.tracks
                        .filter { it.type == com.example.model.TrackType.VIDEO }
                        .flatMap { it.clips }
                    videoClips.firstOrNull { playheadMs in it.startMs..it.endMs } ?: videoClips.firstOrNull()
                }
            }
            EffectsHubDrawer(
                selectedClip = selectedClip,
                videoEffects = videoEffects,
                bodyEffects = bodyEffects,
                photoEffects = photoEffects,
                aiEffects = aiEffects,
                userAiKeys = userAiKeys,
                hasActiveAiEndpoints = activeAiEndpoints.isNotEmpty(),
                isRunningAiEffect = aiLabState is com.example.model.AiLabUiState.Loading,
                initialTab = effectsHubInitialTab,
                activeVisualClip = activeVisualClip,
                samplePlayheadMs = playheadMs,
                compositor = compositor,
                onApplyEffect = onApplyHubEffect,
                onUpdateEffectIntensity = onUpdateEffectIntensity,
                onUpdateEffectDuration = onUpdateEffectDuration,
                onUpdateEffectTiming = onUpdateEffectTiming,
                onUpdateEffectParamsJson = onUpdateEffectParamsJson,
                hasAudioTrack = hasAudioTrack,
                onClearClipEffect = onClearClipEffect,
                onRunAiEffect = onRunAiHubEffect,
                onOpenByokKeys = onOpenByokSettings,
                onOpenLegacyAnimate = { showLegacyAnimateInEffects = true },
                onOpenLightOptics = {
                    showLegacyAnimateInEffects = false
                    activeDrawerTool = PrimaryDockTool.ADJUST
                },
                onClose = { activeDrawerTool = null }
            )
        } else if (showSuiteDrawer) {
            val drawerTool = activeDrawerTool!!
            Surface(
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                color = cardBg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isLandscapeInspector) Modifier.weight(1f) else Modifier)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = when (drawerTool) {
                                PrimaryDockTool.TEXT, PrimaryDockTool.CAPTIONS -> "Text, Live Textured Templates & Sync"
                                PrimaryDockTool.EFFECTS -> "Animate, Light & Sunlight Optics"
                                PrimaryDockTool.FILTERS -> "22 Live Frame Filters (Tap B/A to Split)"
                                PrimaryDockTool.ADJUST -> "Adjust, Light & Sunlight + Fades"
                                PrimaryDockTool.RATIO -> "Canvas Aspect Ratio"
                                PrimaryDockTool.BACKGROUND -> "Canvas Background (Color · Gradient · Blur)"
                                else -> drawerTool.label
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (drawerTool == PrimaryDockTool.EFFECTS) {
                                TextButton(
                                    onClick = {
                                        showLegacyAnimateInEffects = false
                                        if (onOpenEffectsSheet != null) {
                                            activeDrawerTool = null
                                            onOpenEffectsSheet(effectsHubInitialTab)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Effects Hub", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            IconButton(
                                onClick = {
                                    showLegacyAnimateInEffects = false
                                    activeDrawerTool = null
                                },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("close_suite_drawer")
                            ) {
                                Icon(StudioIcons.X, contentDescription = "Close drawer", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    val drawerMod = if (isLandscapeInspector) {
                        Modifier.weight(1f).fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth().heightIn(max = 248.dp)
                    }

                    when (drawerTool) {
                        PrimaryDockTool.TEXT, PrimaryDockTool.CAPTIONS -> CaptionsStudioDrawer(
                            selectedClip = selectedClip,
                            playheadMs = playheadMs,
                            isPlaying = isPlaying,
                            compositor = compositor,
                            templates = captionTemplates,
                            onTogglePlay = onTogglePlay,
                            onApplyTemplate = onApplyCaptionTemplate,
                            onImportSubtitleFile = onImportSubtitleFile,
                            onCommitCaptionCues = onCommitCaptionCues,
                            onUpdateText = onTextChange,
                            onUpdateTransform = onTransformChange,
                            onUpdateAnimation = onUpdateAnimation,
                            onOpenStyleEditor = onOpenTextEditDrawer,
                            modifier = drawerMod
                        )
                        PrimaryDockTool.EFFECTS -> ClipAnimateDrawer(
                            selectedClip = selectedClip,
                            onUpdateAnimation = onUpdateAnimation,
                            onUpdateLightEffect = onUpdateLightEffect,
                            onOpenAiAvatars = onOpenAiAvatars,
                            modifier = drawerMod
                        )
                        PrimaryDockTool.FILTERS -> FiltersAndQualityDrawer(
                            selectedClip = selectedClip,
                            timeline = timeline,
                            playheadMs = playheadMs,
                            compositor = compositor,
                            onApplyFilterPreset = onApplyFilterPreset,
                            onUpdateColorGrade = onUpdateColorGrade,
                            onUpdateLightEffect = onUpdateLightEffect,
                            onUpdateFades = onUpdateFades,
                            initialTabIndex = 0,
                            modifier = drawerMod
                        )
                        PrimaryDockTool.ADJUST -> FiltersAndQualityDrawer(
                            selectedClip = selectedClip,
                            timeline = timeline,
                            playheadMs = playheadMs,
                            compositor = compositor,
                            onApplyFilterPreset = onApplyFilterPreset,
                            onUpdateColorGrade = onUpdateColorGrade,
                            onUpdateLightEffect = onUpdateLightEffect,
                            onUpdateFades = onUpdateFades,
                            initialTabIndex = 1,
                            modifier = drawerMod
                        )
                        PrimaryDockTool.RATIO -> RatioInlineDrawer(
                            currentRatio = timeline.aspectRatio,
                            onSelectAspectRatio = onSetAspectRatio,
                            modifier = drawerMod
                        )
                        PrimaryDockTool.BACKGROUND -> BackgroundToolDrawer(
                            currentBackground = effectiveBackground,
                            applyToAll = bgApplyToAll,
                            onSetApplyToAll = { bgApplyToAll = it },
                            onUpdateBackground = onUpdateCanvasBackground,
                            modifier = drawerMod
                        )
                        PrimaryDockTool.AI -> EditorAiToolBarDrawer(
                            aiState = aiLabState,
                            aspectRatio = timeline.aspectRatio,
                            activeAiEndpoints = activeAiEndpoints,
                            onGenerateAndInsert = onGenerateAiInEditor,
                            onClose = { activeDrawerTool = null },
                            modifier = drawerMod
                        )
                        else -> Unit
                    }
                }
            }
        }

        // 2. Optional Inline Slider/Control Panel (Elements, Spaces, Magnifier, SVG Style, or Volume, Speed, Crop, Mask, Transform, Opacity)
        if (!showSuiteDrawer && activeEditSubPanel != ActiveToolPanel.NONE &&
            (selectedClip != null || activeEditSubPanel == ActiveToolPanel.SPACES || activeEditSubPanel == ActiveToolPanel.ELEMENTS)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isLandscapeInspector) Modifier.weight(1f)
                        else Modifier.heightIn(max = if (activeEditSubPanel == ActiveToolPanel.ELEMENTS) 340.dp else 280.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                if (activeEditSubPanel == ActiveToolPanel.ELEMENTS) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth().testTag("video_elements_drawer")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SVG Elements (Crisp Vectors)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF8B5CF6)
                                )
                                IconButton(
                                    onClick = { activeEditSubPanel = ActiveToolPanel.NONE },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(StudioIcons.X, contentDescription = "Close elements", modifier = Modifier.size(16.dp))
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            PhotoElementsSheet(
                                recentlyUsedIds = recentSvgIds,
                                onAddShape = { shape ->
                                    recentSvgIds = (listOf("shape:${shape.name}") + recentSvgIds).distinct().take(6)
                                    onAddSvgElement("SHAPE", shape.name, shape.label, false, false)
                                    activeEditSubPanel = ActiveToolPanel.SVG_STYLE
                                },
                                onAddGraphic = { graphic ->
                                    recentSvgIds = (listOf("graphic:${graphic.name}") + recentSvgIds).distinct().take(6)
                                    onAddSvgElement("GRAPHIC", graphic.name, graphic.label, false, false)
                                    activeEditSubPanel = ActiveToolPanel.SVG_STYLE
                                },
                                onAddFrame = { frame ->
                                    recentSvgIds = (listOf("frame:${frame.name}") + recentSvgIds).distinct().take(6)
                                    onAddSvgElement("FRAME", frame.name, frame.label, false, false)
                                    activeEditSubPanel = ActiveToolPanel.SVG_STYLE
                                },
                                onAddConnector = { style, arrowEnd, dashed ->
                                    val tok = style.name
                                    recentSvgIds = (listOf("line:$tok:$arrowEnd:$dashed") + recentSvgIds).distinct().take(6)
                                    onAddSvgElement("LINE", tok, if (arrowEnd) "Arrow" else "Line", arrowEnd, dashed)
                                    activeEditSubPanel = ActiveToolPanel.SVG_STYLE
                                }
                            )
                        }
                    }
                } else if (activeEditSubPanel == ActiveToolPanel.SPACES) {
                    EditorSpacesDrawer(
                        selectedClip = selectedClip,
                        spacesLibrary = spacesLibrary,
                        onAddSpaceClip = onAddSpaceClip,
                        onUpdateSpaceConfig = onUpdateSpaceConfig,
                        onClose = { activeEditSubPanel = ActiveToolPanel.NONE }
                    )
                } else if (activeEditSubPanel == ActiveToolPanel.MAGNIFY && selectedClip?.sourceType == MediaSourceType.MAGNIFIER) {
                    MagnifierToolDrawer(
                        selectedClip = selectedClip,
                        cardBg = cardBg,
                        onUpdateMagnifier = onUpdateMagnifier,
                        onAddAnotherMagnifier = onAddMagnifier,
                        onClose = { activeEditSubPanel = ActiveToolPanel.NONE }
                    )
                } else if (selectedClip != null) {
                    EditInlineSliderPanel(
                        selectedClip = selectedClip,
                        panel = activeEditSubPanel,
                        cardBg = cardBg,
                        onClose = { activeEditSubPanel = ActiveToolPanel.NONE },
                        onVolumeChange = onVolumeChange,
                        onToggleMute = onToggleMute,
                        onSpeedChange = onSpeedChange,
                        onOpacityChange = onOpacityChange,
                        onBlendModeChange = onBlendModeChange,
                        onCropChange = onCropChange,
                        onMaskChange = onMaskChange,
                        onUpdateMaskConfig = onUpdateMaskConfig,
                        onUpdateSvgElement = onUpdateSvgElement,
                        onOpenElementsDrawer = {
                            if (onOpenElementsSheet != null) {
                                activeEditSubPanel = ActiveToolPanel.NONE
                                onOpenElementsSheet()
                            } else {
                                activeEditSubPanel = ActiveToolPanel.ELEMENTS
                            }
                        },
                        onTransformChange = onTransformChange,
                        onNudgeTiming = onNudgeTiming
                    )
                }
            }
        } else if (isLandscapeInspector && !showSuiteDrawer) {
            // Keep inspector balanced on wide screens when no slider/drawer is open
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedClip != null) {
                        "Editing: ${selectedClip.title}\nPick an action from the dock below."
                    } else {
                        "Select any clip on the timeline or pick a tool below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. SINGLE-ROW CAPCUT BOTTOM DOCK (Swaps in-place between Primary 10-tool row and Pinned '<' Contextual Sub-Menu!)
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            color = dockBg,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("single_row_bottom_dock")
        ) {
            AnimatedContent(
                targetState = dockRowMode,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                label = "capcut_single_row_dock_swap"
            ) { mode ->
                if (mode == DockRowMode.PRIMARY) {
                    // DEFAULT PRIMARY ROW: Edit, Audio, Text, Captions, Effects, Overlay, Filters, Adjust, Ratio, Background
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .testTag("primary_bottom_dock"),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(PrimaryDockTool.entries, key = { it.name }) { tool ->
                            val isSelected = when (tool) {
                                PrimaryDockTool.EFFECTS -> isEffectsSheetOpen || activeDrawerTool == tool
                                PrimaryDockTool.TEXT, PrimaryDockTool.CAPTIONS -> isCaptionsSheetOpen || activeDrawerTool == tool
                                else -> activeDrawerTool == tool
                            }
                            val activeAccent = if (tool.accentPink) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                            DockActionButton(
                                icon = tool.icon,
                                label = tool.label,
                                isSelected = isSelected,
                                accentColor = activeAccent,
                                isDarkTheme = isDarkTheme,
                                testTag = "suite_tab_${tool.name.lowercase()}",
                                onClick = {
                                    when (tool) {
                                        PrimaryDockTool.EDIT -> {
                                            activeDrawerTool = null
                                            dockRowMode = DockRowMode.EDIT_SUBMENU
                                        }
                                        PrimaryDockTool.AUDIO -> {
                                            activeDrawerTool = null
                                            onOpenAssetsHub(1, 0)
                                        }
                                        PrimaryDockTool.OVERLAY -> {
                                            activeDrawerTool = null
                                            activeEditSubPanel = ActiveToolPanel.NONE
                                            dockRowMode = DockRowMode.OVERLAY_SUBMENU
                                        }
                                        PrimaryDockTool.EFFECTS -> {
                                            activeEditSubPanel = ActiveToolPanel.NONE
                                            dockRowMode = DockRowMode.EFFECTS_SUBMENU
                                            if (onOpenEffectsSheet != null) {
                                                activeDrawerTool = null
                                                showLegacyAnimateInEffects = false
                                                onOpenEffectsSheet(effectsHubInitialTab)
                                            } else {
                                                activeDrawerTool = PrimaryDockTool.EFFECTS
                                            }
                                        }
                                        PrimaryDockTool.TEXT -> {
                                            if (selectedClip?.sourceType != MediaSourceType.TEXT_ONLY) {
                                                onQuickAddText()
                                            }
                                            activeEditSubPanel = ActiveToolPanel.NONE
                                            if (onOpenCaptionsSheet != null) {
                                                activeDrawerTool = null
                                                onOpenCaptionsSheet(true)
                                            } else {
                                                activeDrawerTool = PrimaryDockTool.TEXT
                                            }
                                        }
                                        PrimaryDockTool.CAPTIONS -> {
                                            activeEditSubPanel = ActiveToolPanel.NONE
                                            if (onOpenCaptionsSheet != null) {
                                                activeDrawerTool = null
                                                onOpenCaptionsSheet(false)
                                            } else {
                                                activeDrawerTool = if (activeDrawerTool == tool) null else tool
                                            }
                                        }
                                        PrimaryDockTool.AI,
                                        PrimaryDockTool.FILTERS,
                                        PrimaryDockTool.ADJUST,
                                        PrimaryDockTool.RATIO,
                                        PrimaryDockTool.BACKGROUND -> {
                                            activeDrawerTool = if (activeDrawerTool == tool) null else tool
                                            activeEditSubPanel = ActiveToolPanel.NONE
                                        }
                                    }
                                }
                            )
                        }
                    }
                } else {
                    // CONTEXTUAL SUB-MENU ROW with Pinned Far-Left '<' Back Button!
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val secondaryColor = MaterialTheme.colorScheme.secondary
                    val errorColor = MaterialTheme.colorScheme.error

                    val contextualItems: List<ContextualDockAction> = when (mode) {
                        DockRowMode.OVERLAY_SUBMENU -> listOf(
                            ContextualDockAction(
                                id = "overlay_elements",
                                label = "Elements",
                                icon = StudioIcons.Sparkles,
                                highlighted = isElementsSheetOpen || activeEditSubPanel == ActiveToolPanel.ELEMENTS,
                                accentTint = Color(0xFF8B5CF6)
                            ) {
                                activeDrawerTool = null
                                if (onOpenElementsSheet != null) {
                                    activeEditSubPanel = ActiveToolPanel.NONE
                                    onOpenElementsSheet()
                                } else {
                                    activeEditSubPanel = if (activeEditSubPanel == ActiveToolPanel.ELEMENTS) ActiveToolPanel.NONE else ActiveToolPanel.ELEMENTS
                                }
                            },
                            ContextualDockAction(
                                id = "overlay_spaces",
                                label = "Spaces",
                                icon = StudioIcons.LayoutGrid,
                                highlighted = activeEditSubPanel == ActiveToolPanel.SPACES,
                                accentTint = Color(0xFF4ADE80)
                            ) {
                                activeDrawerTool = null
                                activeEditSubPanel = if (activeEditSubPanel == ActiveToolPanel.SPACES) ActiveToolPanel.NONE else ActiveToolPanel.SPACES
                            },
                            ContextualDockAction("overlay_media", "Overlays", StudioIcons.Layers, accentTint = secondaryColor) {
                                onOpenAssetsHub(0, 1)
                            },
                            ContextualDockAction(
                                id = "overlay_magnify",
                                label = "Magnify",
                                icon = StudioIcons.ZoomIn,
                                highlighted = selectedClip?.sourceType == MediaSourceType.MAGNIFIER && activeEditSubPanel == ActiveToolPanel.MAGNIFY,
                                accentTint = Color(0xFF38BDF8)
                            ) {
                                activeDrawerTool = null
                                if (selectedClip?.sourceType != MediaSourceType.MAGNIFIER) {
                                    onAddMagnifier()
                                }
                                activeEditSubPanel = ActiveToolPanel.MAGNIFY
                            },
                            ContextualDockAction("overlay_frames", "Frames", StudioIcons.FrameDecor, accentTint = Color(0xFFF59E0B)) {
                                onOpenAssetsHub(0, 2)
                            },
                            ContextualDockAction("overlay_stickers", "Stickers", StudioIcons.Smile, accentTint = primaryColor) {
                                onOpenAssetsHub(0, 0)
                            },
                            ContextualDockAction("overlay_draw", "Draw", StudioIcons.Brush, accentTint = secondaryColor) {
                                onOpenFreehandDraw()
                            },
                            ContextualDockAction("overlay_cutout", "Cutout", StudioIcons.UserCutout, highlighted = selectedClip?.cutout?.enabled == true, accentTint = primaryColor) {
                                onOpenBgRemover()
                            },
                            ContextualDockAction("overlay_avatars", "AI Avatars", StudioIcons.Sparkles, accentTint = Color(0xFF8B5CF6)) {
                                onOpenAiAvatars()
                            }
                        )

                        DockRowMode.EFFECTS_SUBMENU -> listOf(
                            ContextualDockAction(
                                id = "fx_video_hub",
                                label = "Video FX",
                                icon = StudioIcons.Sparkles,
                                highlighted = (isEffectsSheetOpen || (activeDrawerTool == PrimaryDockTool.EFFECTS && !showLegacyAnimateInEffects)) && effectsHubInitialTab == com.example.model.EffectHubTab.VIDEO,
                                accentTint = Color(0xFFE11D48)
                            ) {
                                showLegacyAnimateInEffects = false
                                effectsHubInitialTab = com.example.model.EffectHubTab.VIDEO
                                if (onOpenEffectsSheet != null) {
                                    activeDrawerTool = null
                                    onOpenEffectsSheet(com.example.model.EffectHubTab.VIDEO)
                                } else {
                                    activeDrawerTool = PrimaryDockTool.EFFECTS
                                }
                            },
                            ContextualDockAction(
                                id = "fx_body_hub",
                                label = "Body FX",
                                icon = StudioIcons.UserCutout,
                                highlighted = (isEffectsSheetOpen || (activeDrawerTool == PrimaryDockTool.EFFECTS && !showLegacyAnimateInEffects)) && effectsHubInitialTab == com.example.model.EffectHubTab.BODY,
                                accentTint = Color(0xFF06B6D4)
                            ) {
                                showLegacyAnimateInEffects = false
                                effectsHubInitialTab = com.example.model.EffectHubTab.BODY
                                if (onOpenEffectsSheet != null) {
                                    activeDrawerTool = null
                                    onOpenEffectsSheet(com.example.model.EffectHubTab.BODY)
                                } else {
                                    activeDrawerTool = PrimaryDockTool.EFFECTS
                                }
                            },
                            ContextualDockAction(
                                id = "fx_photo_hub",
                                label = "Photo FX",
                                icon = StudioIcons.Wand2,
                                highlighted = (isEffectsSheetOpen || (activeDrawerTool == PrimaryDockTool.EFFECTS && !showLegacyAnimateInEffects)) && effectsHubInitialTab == com.example.model.EffectHubTab.PHOTO,
                                accentTint = Color(0xFF8B5CF6)
                            ) {
                                showLegacyAnimateInEffects = false
                                effectsHubInitialTab = com.example.model.EffectHubTab.PHOTO
                                if (onOpenEffectsSheet != null) {
                                    activeDrawerTool = null
                                    onOpenEffectsSheet(com.example.model.EffectHubTab.PHOTO)
                                } else {
                                    activeDrawerTool = PrimaryDockTool.EFFECTS
                                }
                            },
                            ContextualDockAction(
                                id = "fx_ai_hub",
                                label = "AI FX",
                                icon = StudioIcons.Sparkles,
                                highlighted = (isEffectsSheetOpen || (activeDrawerTool == PrimaryDockTool.EFFECTS && !showLegacyAnimateInEffects)) && effectsHubInitialTab == com.example.model.EffectHubTab.AI,
                                accentTint = Color(0xFFF59E0B)
                            ) {
                                showLegacyAnimateInEffects = false
                                effectsHubInitialTab = com.example.model.EffectHubTab.AI
                                if (onOpenEffectsSheet != null) {
                                    activeDrawerTool = null
                                    onOpenEffectsSheet(com.example.model.EffectHubTab.AI)
                                } else {
                                    activeDrawerTool = PrimaryDockTool.EFFECTS
                                }
                            },
                            ContextualDockAction("fx_animate", "Animate", StudioIcons.Wand2, highlighted = activeDrawerTool == PrimaryDockTool.EFFECTS && showLegacyAnimateInEffects, accentTint = primaryColor) {
                                showLegacyAnimateInEffects = true
                                activeDrawerTool = PrimaryDockTool.EFFECTS
                            },
                            ContextualDockAction(
                                id = "fx_magnify",
                                label = "Magnify",
                                icon = StudioIcons.ZoomIn,
                                highlighted = selectedClip?.sourceType == MediaSourceType.MAGNIFIER && activeEditSubPanel == ActiveToolPanel.MAGNIFY,
                                accentTint = Color(0xFF38BDF8)
                            ) {
                                activeDrawerTool = null
                                if (selectedClip?.sourceType != MediaSourceType.MAGNIFIER) {
                                    onAddMagnifier()
                                }
                                activeEditSubPanel = ActiveToolPanel.MAGNIFY
                            },
                            ContextualDockAction("fx_frames", "Frames", StudioIcons.FrameDecor, accentTint = Color(0xFFF59E0B)) {
                                activeDrawerTool = null
                                onOpenAssetsHub(0, 2)
                            },
                            ContextualDockAction("fx_collage", "Collage", StudioIcons.LayoutGrid, highlighted = selectedClip?.collagePrint?.effect != com.example.model.CollagePrintEffectType.NONE, accentTint = secondaryColor) {
                                activeDrawerTool = null
                                onOpenCollagePrintDrawer()
                            },
                            ContextualDockAction("fx_3d_cam", "3D Cam", StudioIcons.VideoCam, highlighted = timeline.camera3d.enabled, accentTint = Color(0xFF8B5CF6)) {
                                activeDrawerTool = null
                                onOpenCamera3DSheet()
                            },
                            ContextualDockAction("fx_templates", "Templates", StudioIcons.Sparkles, accentTint = Color(0xFFF59E0B)) {
                                activeDrawerTool = null
                                onOpenAssetsHub(2, 0)
                            },
                            ContextualDockAction("fx_avatars", "AI Avatars", StudioIcons.UserCutout, accentTint = Color(0xFF0EA5E9)) {
                                activeDrawerTool = null
                                onOpenAiAvatars()
                            }
                        )

                        DockRowMode.EDIT_SUBMENU -> buildEditContextualActions(
                            selectedClip = selectedClip,
                            timeline = timeline,
                            playheadMs = playheadMs,
                            activeEditSubPanel = activeEditSubPanel,
                            activeDrawerTool = activeDrawerTool,
                            primaryColor = primaryColor,
                            secondaryColor = secondaryColor,
                            errorColor = errorColor,
                            onSplit = onSplit,
                            onAddBreakMarker = onAddBreakMarker,
                            onTogglePanel = { p ->
                                activeDrawerTool = null
                                activeEditSubPanel = if (activeEditSubPanel == p) ActiveToolPanel.NONE else p
                            },
                            onOpenAnimate = {
                                activeEditSubPanel = ActiveToolPanel.NONE
                                if (onOpenEffectsSheet != null) {
                                    activeDrawerTool = null
                                    onOpenEffectsSheet(effectsHubInitialTab)
                                } else {
                                    activeDrawerTool = if (activeDrawerTool == PrimaryDockTool.EFFECTS) null else PrimaryDockTool.EFFECTS
                                }
                            },
                            onOpenTextDrawer = {
                                activeEditSubPanel = ActiveToolPanel.NONE
                                if (onOpenCaptionsSheet != null) {
                                    activeDrawerTool = null
                                    onOpenCaptionsSheet(true)
                                } else {
                                    activeDrawerTool = if (activeDrawerTool == PrimaryDockTool.TEXT) null else PrimaryDockTool.TEXT
                                }
                            },
                            onOpenTextEditDrawer = {
                                activeEditSubPanel = ActiveToolPanel.NONE
                                activeDrawerTool = null
                                if (onOpenTextEditDrawer != null) {
                                    onOpenTextEditDrawer()
                                } else if (onOpenCaptionsSheet != null) {
                                    onOpenCaptionsSheet(true)
                                }
                            },
                            onOpenElementsDrawer = {
                                activeDrawerTool = null
                                if (onOpenElementsSheet != null) {
                                    activeEditSubPanel = ActiveToolPanel.NONE
                                    onOpenElementsSheet()
                                } else {
                                    activeEditSubPanel = if (activeEditSubPanel == ActiveToolPanel.ELEMENTS) ActiveToolPanel.NONE else ActiveToolPanel.ELEMENTS
                                }
                            },
                            onOpenBgRemover = onOpenBgRemover,
                            onFreezeFrame = onFreezeFrame,
                            onToggleReverse = onToggleReverse,
                            onReplace = onReplace,
                            onDuplicate = onDuplicate,
                            onUnlinkAudio = onUnlinkAudio,
                            onDelete = onDelete,
                            onOpenBeatsMode = onOpenBeatsMode,
                            onOpen3DPerspective = {
                                activeDrawerTool = null
                                activeEditSubPanel = ActiveToolPanel.NONE
                                onOpen3DPerspective()
                            },
                            onOpenCamera3DSheet = {
                                activeDrawerTool = null
                                activeEditSubPanel = ActiveToolPanel.NONE
                                onOpenCamera3DSheet()
                            },
                            onOpenCollagePrintDrawer = {
                                activeDrawerTool = null
                                activeEditSubPanel = ActiveToolPanel.NONE
                                onOpenCollagePrintDrawer()
                            }
                        )

                        DockRowMode.PRIMARY -> emptyList()
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("contextual_subtools_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Pinned Far-Left '<' (ChevronLeft) Back Button (Restores Primary 10-tool dock immediately!)
                        Surface(
                            onClick = ::returnToPrimaryDock,
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) Color(0xFF1F2130) else Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .size(width = 40.dp, height = 48.dp)
                                .testTag("dock_back_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = StudioIcons.ChevronLeft,
                                    contentDescription = "Back to main toolbar",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(6.dp))
                        VerticalDivider(
                            modifier = Modifier.height(30.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(Modifier.width(6.dp))

                        if (mode == DockRowMode.EDIT_SUBMENU && selectedClip == null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "Tap any clip on the timeline to edit it.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        } else {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(contextualItems, key = { it.id }) { action ->
                                    DockActionButton(
                                        icon = action.icon,
                                        label = action.label,
                                        isSelected = action.highlighted,
                                        accentColor = action.accentTint ?: primaryColor,
                                        isDarkTheme = isDarkTheme,
                                        dimmed = action.dimmed,
                                        testTag = "tool_${action.id}",
                                        onClick = action.onClick
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildEditContextualActions(
    selectedClip: TimelineClip?,
    timeline: ProjectTimeline,
    playheadMs: Long,
    activeEditSubPanel: ActiveToolPanel,
    activeDrawerTool: PrimaryDockTool?,
    primaryColor: Color,
    secondaryColor: Color,
    errorColor: Color,
    onSplit: () -> Unit,
    onAddBreakMarker: () -> Unit,
    onTogglePanel: (ActiveToolPanel) -> Unit,
    onOpenAnimate: () -> Unit,
    onOpenTextDrawer: () -> Unit,
    onOpenTextEditDrawer: () -> Unit,
    onOpenElementsDrawer: () -> Unit,
    onOpenBgRemover: () -> Unit,
    onFreezeFrame: () -> Unit,
    onToggleReverse: () -> Unit,
    onReplace: () -> Unit,
    onDuplicate: () -> Unit,
    onUnlinkAudio: () -> Unit,
    onDelete: () -> Unit,
    onOpenBeatsMode: () -> Unit,
    onOpen3DPerspective: () -> Unit,
    onOpenCamera3DSheet: () -> Unit,
    onOpenCollagePrintDrawer: () -> Unit
): List<ContextualDockAction> {
    if (selectedClip == null) return emptyList()
    val isText = selectedClip.sourceType == MediaSourceType.TEXT_ONLY
    val isAudio = selectedClip.sourceType == MediaSourceType.DEVICE_AUDIO ||
        selectedClip.sourceType == MediaSourceType.DEMO_AUDIO
    val isDraw = selectedClip.sourceType == MediaSourceType.DRAW_OVERLAY

    val isMagnifier = selectedClip.sourceType == MediaSourceType.MAGNIFIER
    val isSvgElement = selectedClip.sourceType == MediaSourceType.SVG_ELEMENT
    val breakRose = Color(0xFFF43F5E)
    val nearBreakSeamMs = timeline.findNearestMainTrackSeam(playheadMs, 220L)
    val isOnValidBreakSeam = nearBreakSeamMs != null
    val hasBreakAtPlayheadSeam = nearBreakSeamMs != null &&
        timeline.breakMarkers.any { kotlin.math.abs(it.timeMs - nearBreakSeamMs) <= 100L }

    val list = mutableListOf<ContextualDockAction>()

    if (isSvgElement) {
        list += ContextualDockAction("svg_style", "Color", StudioIcons.Palette, highlighted = activeEditSubPanel == ActiveToolPanel.SVG_STYLE, accentTint = Color(0xFF8B5CF6), onClick = { onTogglePanel(ActiveToolPanel.SVG_STYLE) })
        list += ContextualDockAction("svg_elements", "Elements", StudioIcons.Sparkles, highlighted = activeEditSubPanel == ActiveToolPanel.ELEMENTS, accentTint = secondaryColor, onClick = onOpenElementsDrawer)
        list += ContextualDockAction("split", "Split", StudioIcons.Scissors, onClick = onSplit)
        list += ContextualDockAction("break_slice", "Break", StudioIcons.BreakSlice, highlighted = hasBreakAtPlayheadSeam, accentTint = breakRose, dimmed = !isOnValidBreakSeam, onClick = onAddBreakMarker)
        list += ContextualDockAction("opacity", "Blend", StudioIcons.OpacityDrop, highlighted = activeEditSubPanel == ActiveToolPanel.OPACITY, onClick = { onTogglePanel(ActiveToolPanel.OPACITY) })
        list += ContextualDockAction("transform", "Transform", StudioIcons.Move, highlighted = activeEditSubPanel == ActiveToolPanel.TRANSFORM, onClick = { onTogglePanel(ActiveToolPanel.TRANSFORM) })
        list += ContextualDockAction("animate", "Animate", StudioIcons.Wand2, highlighted = activeDrawerTool == PrimaryDockTool.EFFECTS, accentTint = primaryColor, onClick = onOpenAnimate)
        list += ContextualDockAction("duplicate", "Duplicate", StudioIcons.Copy, onClick = onDuplicate)
        list += ContextualDockAction("delete", "Delete", StudioIcons.Trash2, accentTint = errorColor, onClick = onDelete)
        return list
    }

    if (isMagnifier) {
        list += ContextualDockAction("magnify_lens", "Magnify", StudioIcons.ZoomIn, highlighted = activeEditSubPanel == ActiveToolPanel.MAGNIFY, accentTint = Color(0xFF38BDF8), onClick = { onTogglePanel(ActiveToolPanel.MAGNIFY) })
        list += ContextualDockAction("animate", "Animate", StudioIcons.Wand2, highlighted = activeDrawerTool == PrimaryDockTool.EFFECTS, accentTint = primaryColor, onClick = onOpenAnimate)
        list += ContextualDockAction("split", "Split", StudioIcons.Scissors, onClick = onSplit)
        list += ContextualDockAction("break_slice", "Break", StudioIcons.BreakSlice, highlighted = hasBreakAtPlayheadSeam, accentTint = breakRose, dimmed = !isOnValidBreakSeam, onClick = onAddBreakMarker)
        list += ContextualDockAction("opacity", "Blend", StudioIcons.OpacityDrop, highlighted = activeEditSubPanel == ActiveToolPanel.OPACITY, onClick = { onTogglePanel(ActiveToolPanel.OPACITY) })
        list += ContextualDockAction("transform", "Transform", StudioIcons.Move, highlighted = activeEditSubPanel == ActiveToolPanel.TRANSFORM, onClick = { onTogglePanel(ActiveToolPanel.TRANSFORM) })
        list += ContextualDockAction("duplicate", "Duplicate", StudioIcons.Copy, onClick = onDuplicate)
        list += ContextualDockAction("delete", "Delete", StudioIcons.Trash2, accentTint = errorColor, onClick = onDelete)
        return list
    }

    if (isText) {
        list += ContextualDockAction("text_edit", "Edit", StudioIcons.EditPen, highlighted = false, accentTint = primaryColor, onClick = onOpenTextEditDrawer)
        list += ContextualDockAction("text_style", "Style", StudioIcons.Palette, highlighted = activeDrawerTool == PrimaryDockTool.TEXT, accentTint = secondaryColor, onClick = onOpenTextEditDrawer)
        list += ContextualDockAction("3d_warp", "3D Warp", StudioIcons.Box3D, highlighted = selectedClip.textConfig?.perspective3d?.enabled == true, accentTint = Color(0xFF0EA5E9), onClick = onOpen3DPerspective)
        list += ContextualDockAction("animate", "Animate", StudioIcons.Wand2, highlighted = activeDrawerTool == PrimaryDockTool.EFFECTS, accentTint = Color(0xFF8B5CF6), onClick = onOpenAnimate)
        list += ContextualDockAction("split", "Split", StudioIcons.Scissors, onClick = onSplit)
        list += ContextualDockAction("break_slice", "Break", StudioIcons.BreakSlice, highlighted = hasBreakAtPlayheadSeam, accentTint = breakRose, dimmed = !isOnValidBreakSeam, onClick = onAddBreakMarker)
        list += ContextualDockAction("opacity", "Blend", StudioIcons.OpacityDrop, highlighted = activeEditSubPanel == ActiveToolPanel.OPACITY, onClick = { onTogglePanel(ActiveToolPanel.OPACITY) })
        list += ContextualDockAction("transform", "Transform", StudioIcons.Move, highlighted = activeEditSubPanel == ActiveToolPanel.TRANSFORM, onClick = { onTogglePanel(ActiveToolPanel.TRANSFORM) })
        list += ContextualDockAction("duplicate", "Duplicate", StudioIcons.Copy, onClick = onDuplicate)
        list += ContextualDockAction("delete", "Delete", StudioIcons.Trash2, accentTint = errorColor, onClick = onDelete)
        return list
    }

    if (isAudio) {
        list += ContextualDockAction("split", "Split", StudioIcons.Scissors, onClick = onSplit)
        list += ContextualDockAction("break_slice", "Break", StudioIcons.BreakSlice, highlighted = hasBreakAtPlayheadSeam, accentTint = breakRose, dimmed = !isOnValidBreakSeam, onClick = onAddBreakMarker)
        list += ContextualDockAction("speed", "Speed", StudioIcons.Gauge, highlighted = activeEditSubPanel == ActiveToolPanel.SPEED, onClick = { onTogglePanel(ActiveToolPanel.SPEED) })
        list += ContextualDockAction("volume", "Volume", if (selectedClip.isMuted) StudioIcons.VolumeX else StudioIcons.Volume2, highlighted = activeEditSubPanel == ActiveToolPanel.VOLUME, onClick = { onTogglePanel(ActiveToolPanel.VOLUME) })
        list += ContextualDockAction("beats", "Beats", StudioIcons.Flag, highlighted = selectedClip.beatMarkersMs.isNotEmpty(), accentTint = Color(0xFFEF4444), onClick = onOpenBeatsMode)
        list += ContextualDockAction("replace", "Replace", StudioIcons.RefreshCw, onClick = onReplace)
        list += ContextualDockAction("duplicate", "Duplicate", StudioIcons.Copy, onClick = onDuplicate)
        list += ContextualDockAction("delete", "Delete", StudioIcons.Trash2, accentTint = errorColor, onClick = onDelete)
        return list
    }

    // Video / Image / Overlay / Compound / Frame contextual actions (CapCut order with Break right next to Split!)
    list += ContextualDockAction("split", "Split", StudioIcons.Scissors, onClick = onSplit)
    list += ContextualDockAction("break_slice", "Break", StudioIcons.BreakSlice, highlighted = hasBreakAtPlayheadSeam, accentTint = breakRose, dimmed = !isOnValidBreakSeam, onClick = onAddBreakMarker)
    list += ContextualDockAction("speed", "Speed", StudioIcons.Gauge, highlighted = activeEditSubPanel == ActiveToolPanel.SPEED, onClick = { onTogglePanel(ActiveToolPanel.SPEED) })
    list += ContextualDockAction("volume", "Volume", if (selectedClip.isMuted) StudioIcons.VolumeX else StudioIcons.Volume2, highlighted = activeEditSubPanel == ActiveToolPanel.VOLUME, onClick = { onTogglePanel(ActiveToolPanel.VOLUME) })
    list += ContextualDockAction("animate", "Animate", StudioIcons.Wand2, highlighted = activeDrawerTool == PrimaryDockTool.EFFECTS, accentTint = primaryColor, onClick = onOpenAnimate)
    list += ContextualDockAction("collage_print", "FX", StudioIcons.Sparkles, highlighted = selectedClip.collagePrint.effect != com.example.model.CollagePrintEffectType.NONE, accentTint = secondaryColor, onClick = onOpenCollagePrintDrawer)
    if (!isDraw) {
        list += ContextualDockAction("bg_cutout", "Cutout", StudioIcons.UserCutout, highlighted = selectedClip.cutout.enabled, accentTint = secondaryColor, onClick = onOpenBgRemover)
    }
    list += ContextualDockAction("crop", "Crop", StudioIcons.Crop, highlighted = activeEditSubPanel == ActiveToolPanel.CROP || selectedClip.crop.hasCrop(), onClick = { onTogglePanel(ActiveToolPanel.CROP) })
    list += ContextualDockAction("transform", "Transform", StudioIcons.Move, highlighted = activeEditSubPanel == ActiveToolPanel.TRANSFORM, onClick = { onTogglePanel(ActiveToolPanel.TRANSFORM) })
    list += ContextualDockAction("mask", "Mask", StudioIcons.MaskCircle, highlighted = activeEditSubPanel == ActiveToolPanel.MASK || selectedClip.maskShape != ClipMaskShape.NONE, onClick = { onTogglePanel(ActiveToolPanel.MASK) })
    list += ContextualDockAction("opacity", "Blend", StudioIcons.OpacityDrop, highlighted = activeEditSubPanel == ActiveToolPanel.OPACITY || selectedClip.blendMode != BlendModeOption.NORMAL, onClick = { onTogglePanel(ActiveToolPanel.OPACITY) })
    list += ContextualDockAction("freeze_frame", "Freeze", StudioIcons.Snowflake, onClick = onFreezeFrame)
    list += ContextualDockAction("reverse", "Reverse", StudioIcons.RotateCcw, highlighted = selectedClip.isReversed, accentTint = Color(0xFF38BDF8), onClick = onToggleReverse)
    if (!isDraw) {
        list += ContextualDockAction("replace", "Replace", StudioIcons.RefreshCw, onClick = onReplace)
    }
    list += ContextualDockAction("3d_camera", "3D Cam", StudioIcons.VideoCam, highlighted = timeline.camera3d.enabled || kotlin.math.abs(selectedClip.transform.zDepth) > 1f, accentTint = Color(0xFF8B5CF6), onClick = onOpenCamera3DSheet)
    if (selectedClip.sourceType == MediaSourceType.DEVICE_VIDEO || selectedClip.sourceType == MediaSourceType.DEMO_SCENE) {
        list += ContextualDockAction("unlink_audio", "Extract", StudioIcons.Music, onClick = onUnlinkAudio)
    }
    list += ContextualDockAction("duplicate", "Duplicate", StudioIcons.Copy, onClick = onDuplicate)
    list += ContextualDockAction("delete", "Delete", StudioIcons.Trash2, accentTint = errorColor, onClick = onDelete)
    return list
}

@Composable
private fun DockActionButton(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    isDarkTheme: Boolean,
    testTag: String,
    dimmed: Boolean = false,
    onClick: () -> Unit
) {
    val fg = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) {
            accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.14f)
        } else {
            Color.Transparent
        },
        border = if (isSelected) BorderStroke(1.2.dp, accentColor.copy(alpha = 0.8f)) else null,
        modifier = Modifier
            .height(48.dp)
            .alpha(if (dimmed) 0.45f else 1f)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EditInlineSliderPanel(
    selectedClip: TimelineClip,
    panel: ActiveToolPanel,
    cardBg: Color,
    onClose: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onBlendModeChange: (BlendModeOption) -> Unit,
    onCropChange: ((ClipCropConfig) -> ClipCropConfig) -> Unit,
    onMaskChange: (ClipMaskShape) -> Unit,
    onUpdateMaskConfig: ((ClipMaskConfig) -> ClipMaskConfig) -> Unit = {},
    onUpdateSvgElement: ((VideoSvgElementConfig) -> VideoSvgElementConfig) -> Unit = {},
    onOpenElementsDrawer: () -> Unit = {},
    onTransformChange: ((ClipTransform) -> ClipTransform) -> Unit,
    onNudgeTiming: (Long, Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (panel) {
                        ActiveToolPanel.VOLUME -> "Volume (${(selectedClip.volume * 100).roundToInt()}%)"
                        ActiveToolPanel.SPEED -> "Playback Speed"
                        ActiveToolPanel.OPACITY -> "Opacity & Blend Mode"
                        ActiveToolPanel.CROP -> "Crop Frame"
                        ActiveToolPanel.TRANSFORM -> "Transform & Position"
                        ActiveToolPanel.MASK -> "Shape Mask"
                        ActiveToolPanel.TIMING -> "Clip Timing"
                        ActiveToolPanel.MAGNIFY -> "Magnifier Loupe"
                        ActiveToolPanel.SPACES -> "Space Element"
                        ActiveToolPanel.ELEMENTS -> "SVG Elements"
                        ActiveToolPanel.SVG_STYLE -> "SVG Element Style"
                        ActiveToolPanel.NONE -> ""
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onClose, modifier = Modifier.size(26.dp)) {
                    Icon(StudioIcons.X, contentDescription = "Close panel", modifier = Modifier.size(15.dp))
                }
            }

            when (panel) {
                ActiveToolPanel.VOLUME -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onToggleMute, modifier = Modifier.testTag("tool_volume_mute_button")) {
                            Icon(if (selectedClip.isMuted) StudioIcons.VolumeX else StudioIcons.Volume2, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selectedClip.isMuted) "Unmute" else "Mute", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { onVolumeChange(1.0f) }) { Text("100%", style = MaterialTheme.typography.labelSmall) }
                    }
                    Slider(
                        value = if (selectedClip.isMuted) 0f else selectedClip.volume,
                        onValueChange = onVolumeChange,
                        valueRange = 0f..2.0f,
                        modifier = Modifier.testTag("tool_volume_slider")
                    )
                }

                ActiveToolPanel.SPEED -> {
                    CompactLabeledSlider("Speed", "${"%.2f".format(selectedClip.speed)}x", selectedClip.speed, 0.25f..4.0f, onSpeedChange)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { spd ->
                            FilterChip(
                                selected = kotlin.math.abs(selectedClip.speed - spd) < 0.08f,
                                onClick = { onSpeedChange(spd) },
                                label = { Text("${spd}x", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                ActiveToolPanel.OPACITY -> {
                    CompactLabeledSlider("Opacity", "${(selectedClip.opacity * 100).roundToInt()}%", selectedClip.opacity, 0f..1f, onOpacityChange)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Blend:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        BlendModeOption.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedClip.blendMode == mode,
                                onClick = { onBlendModeChange(mode) },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("clip_blend_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                ActiveToolPanel.CROP -> {
                    CropInlinePanel(
                        crop = selectedClip.crop,
                        onUpdateCrop = onCropChange
                    )
                }

                ActiveToolPanel.MASK -> {
                    MaskInlinePanel(
                        currentMask = selectedClip.maskShape,
                        maskConfig = selectedClip.maskConfig,
                        onSelectMask = onMaskChange,
                        onUpdateMaskConfig = onUpdateMaskConfig
                    )
                }

                ActiveToolPanel.SVG_STYLE -> {
                    val cfg = selectedClip.svgElement ?: VideoSvgElementConfig()
                    val palette = PhotoStyleCatalog.defaultSolidColors
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        palette.forEach { argb ->
                            val isSelected = cfg.colorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color(0xFF8B5CF6) else Color.White.copy(alpha = 0.45f),
                                        shape = CircleShape
                                    )
                                    .clickable { onUpdateSvgElement { it.copy(colorArgb = argb) } }
                            )
                        }
                    }
                    if (cfg.kind == "LINE") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = cfg.arrowEnd,
                                onClick = { onUpdateSvgElement { it.copy(arrowEnd = !it.arrowEnd) } },
                                label = { Text("Arrowhead", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = cfg.dashed,
                                onClick = { onUpdateSvgElement { it.copy(dashed = !it.dashed) } },
                                label = { Text("Dashed", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        CompactLabeledSlider("Thickness", "${cfg.strokeWidthPx.roundToInt()} px", cfg.strokeWidthPx, 2f..24f) { v ->
                            onUpdateSvgElement { it.copy(strokeWidthPx = v) }
                        }
                    } else {
                        CompactLabeledSlider("Width", "${(cfg.widthFraction * 100).roundToInt()}%", cfg.widthFraction, 0.1f..0.95f) { v ->
                            onUpdateSvgElement { it.copy(widthFraction = v) }
                        }
                        CompactLabeledSlider("Height", "${(cfg.heightFraction * 100).roundToInt()}%", cfg.heightFraction, 0.1f..0.95f) { v ->
                            onUpdateSvgElement { it.copy(heightFraction = v) }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Drag side bars to stretch width/height freely",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onOpenElementsDrawer) {
                            Text("Add More", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                ActiveToolPanel.TRANSFORM -> {
                    val t = selectedClip.transform
                    CompactLabeledSlider("Scale", "${"%.2f".format(t.scale)}x", t.scale, 0.25f..2.8f) { s ->
                        onTransformChange { it.copy(scale = s) }
                    }
                    CompactLabeledSlider("Rotate", "${t.rotationDeg.roundToInt()}°", t.rotationDeg, -180f..180f) { r ->
                        onTransformChange { it.copy(rotationDeg = r) }
                    }
                    CompactLabeledSlider("Pos X", "${(t.offsetX * 100).roundToInt()}%", t.offsetX, -0.45f..0.45f) { x ->
                        onTransformChange { it.copy(offsetX = x) }
                    }
                    CompactLabeledSlider("Pos Y", "${(t.offsetY * 100).roundToInt()}%", t.offsetY, -0.45f..0.45f) { y ->
                        onTransformChange { it.copy(offsetY = y) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onTransformChange { it.copy(flipH = !it.flipH) } }, modifier = Modifier.weight(1f)) {
                            Icon(StudioIcons.FlipH, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Flip H")
                        }
                        OutlinedButton(onClick = { onTransformChange { it.copy(flipV = !it.flipV) } }, modifier = Modifier.weight(1f)) {
                            Icon(StudioIcons.RotateCcw, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Flip V")
                        }
                        OutlinedButton(onClick = { onTransformChange { ClipTransform() } }) {
                            Icon(StudioIcons.RefreshCw, "Reset Transform", Modifier.size(15.dp))
                        }
                    }
                }

                ActiveToolPanel.TIMING -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onNudgeTiming(-500L, 0L) }, modifier = Modifier.weight(1f)) { Text("-0.5s Start") }
                        OutlinedButton(onClick = { onNudgeTiming(500L, 0L) }, modifier = Modifier.weight(1f)) { Text("+0.5s Start") }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onNudgeTiming(0L, -500L) }, modifier = Modifier.weight(1f)) { Text("-0.5s Len") }
                        OutlinedButton(onClick = { onNudgeTiming(0L, 500L) }, modifier = Modifier.weight(1f)) { Text("+0.5s Len") }
                    }
                }

                ActiveToolPanel.MAGNIFY,
                ActiveToolPanel.SPACES,
                ActiveToolPanel.ELEMENTS,
                ActiveToolPanel.NONE -> Unit
            }
        }
    }
}
