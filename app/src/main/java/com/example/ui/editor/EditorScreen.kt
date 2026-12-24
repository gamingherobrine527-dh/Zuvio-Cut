package com.example.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CachedAssetEntity
import com.example.data.CaptionTemplatePreset
import com.example.data.FilterPreset
import com.example.data.RemoteAssetItem
import com.example.data.SavedAudioEntity
import com.example.data.SubtitleCue
import com.example.data.TemplatePrefEntity
import com.example.data.VideoTemplatePreset
import com.example.engine.ExportSettingsConfig
import com.example.engine.FrameCompositor
import com.example.engine.SegmentationEngine
import com.example.engine.TtsVoicePreset
import com.example.ui.zuvio.OrderedMediaPickerOverlay
import com.example.ui.editor.textdrawer.DraggableTextEditDrawer
import com.example.ui.editor.textdrawer.TextDrawerMainTab
import com.example.model.AiLabUiState
import com.example.model.AnimatedFrameConfig
import com.example.model.AnimatedStickerType
import com.example.model.ApiKeySettings
import com.example.model.AspectRatioPreset
import com.example.model.AudioStemRole
import com.example.model.AvatarPersonaStyle
import com.example.model.BlendModeOption
import com.example.model.CameraTrackConfig
import com.example.model.CanvasBackgroundConfig
import com.example.model.ClipAnimationConfig
import com.example.model.ClipCropConfig
import com.example.model.ClipFadeConfig
import com.example.model.ClipMaskConfig
import com.example.model.ClipMaskShape
import com.example.model.ClipTransitionConfig
import com.example.model.VideoSvgElementConfig
import com.example.model.CollagePrintConfig
import com.example.model.ColorGradeConfig
import com.example.model.DemoSceneId
import com.example.model.DrawStroke
import com.example.model.EasingCurveType
import com.example.model.ExtensionAiEndpoint
import com.example.model.GeneratedAssetType
import com.example.model.LightEffectConfig
import com.example.model.MagnifierConfig
import com.example.model.MediaSourceType
import com.example.model.MotionOverlayPreset
import com.example.model.ProFeatureGate
import com.example.model.QuickToolAction
import com.example.model.SpaceElementConfig
import com.example.model.SpaceLibraryItem
import com.example.model.Text3DPerspectiveConfig
import com.example.model.TimelineExportSegment
import com.example.model.TrackType
import com.example.model.TtsLanguageOption
import com.example.model.UserProfile
import androidx.compose.foundation.layout.PaddingValues
import com.example.model.EffectHubTab
import com.example.ui.components.AiAvatarStudioModal
import com.example.ui.components.AiTtsStudioModal
import com.example.ui.components.ZuvioDraggableBottomSheet
import com.example.ui.icons.StudioIcons
import com.example.ui.photo.PhotoElementsSheet
import com.example.viewmodel.AssetsHubUiState
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.ExportUiState

private sealed interface ActiveDraggableSheet {
    data class Effects(val initialTab: EffectHubTab) : ActiveDraggableSheet
    data class Captions(val initialIsText: Boolean) : ActiveDraggableSheet
    data object Elements : ActiveDraggableSheet
}

@Composable
fun EditorScreen(
    state: EditorUiState,
    assetsHubState: AssetsHubUiState,
    apiKeySettings: ApiKeySettings,
    cachedAssets: List<CachedAssetEntity>,
    savedAudioList: List<SavedAudioEntity>,
    videoTemplates: List<VideoTemplatePreset>,
    templatePrefs: Map<String, TemplatePrefEntity>,
    userProfile: UserProfile,
    isDarkTheme: Boolean,
    compositor: FrameCompositor,
    segmentationEngine: SegmentationEngine,
    captionTemplates: List<CaptionTemplatePreset>,
    onBackToHome: () -> Unit,
    onToggleTheme: () -> Unit,
    onRenameTitle: (String) -> Unit,
    onSetAspectRatio: (AspectRatioPreset) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onTogglePlay: () -> Unit,
    onPausePlayback: () -> Unit = {},
    onSeek: (Long) -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleBeforeAfter: () -> Unit,
    onSplitChange: (Float) -> Unit,
    onSelectClip: (String?) -> Unit,
    onToggleTrackVisibility: (String) -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onSetTrackVolume: (String, Float) -> Unit,
    onMoveVisualTrackToIndex: (String, Int) -> Unit,
    onSetAudioMixerExpanded: (Boolean) -> Unit,
    onAddImportedMedia: (android.net.Uri, TrackType, String?, AudioStemRole?, Long?) -> Unit,
    onAddOrderedMediaClips: (List<android.net.Uri>, TrackType, String?, AudioStemRole?, Long?, Boolean) -> Unit,
    onAddDemoClip: (TrackType, DemoSceneId?, String?, AudioStemRole?, Long?) -> Unit,
    onSplitClip: () -> Unit,
    onDeleteClip: () -> Unit,
    onDuplicateClip: () -> Unit,
    onReplaceClipMedia: (android.net.Uri) -> Unit,
    onToggleKeyframe: () -> Unit,
    onSelectEasingCurve: (EasingCurveType) -> Unit,
    onToggleClipLock: () -> Unit,
    onSetBeatsModeOpen: (Boolean) -> Unit,
    onSetBeatsPlaybackSpeed: (Float) -> Unit,
    onStampBeatMarker: () -> Unit,
    onRemoveLastBeatMarker: () -> Unit,
    onClearBeatMarkers: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleClipMute: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleReverse: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onBlendModeChange: (BlendModeOption) -> Unit,
    onCropChange: ((ClipCropConfig) -> ClipCropConfig) -> Unit,
    onMaskChange: (ClipMaskShape) -> Unit,
    onUpdateMaskConfig: ((ClipMaskConfig) -> ClipMaskConfig) -> Unit = {},
    onAddSvgElement: (String, String, String, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> },
    onUpdateSvgElement: ((VideoSvgElementConfig) -> VideoSvgElementConfig) -> Unit = {},
    onTransformChange: ((com.example.model.ClipTransform) -> com.example.model.ClipTransform) -> Unit,
    onUpdateCanvasBackground: (Boolean, (CanvasBackgroundConfig) -> CanvasBackgroundConfig) -> Unit,
    onTrimClipEdge: (String, Boolean, Long, Boolean) -> Unit,
    onMoveClip: (String, Long, Int) -> Unit,
    onReorderMainVideoClips: (List<String>) -> Unit = {},
    onFreezeFrame: () -> Unit,
    onUnlinkAudio: () -> Unit,
    onTextChange: ((com.example.model.TextOverlayConfig) -> com.example.model.TextOverlayConfig) -> Unit,
    onApplyCaptionTemplate: (CaptionTemplatePreset) -> Unit,
    onImportSubtitleFile: (android.net.Uri, CaptionTemplatePreset?) -> Unit,
    onCommitCaptionCues: (List<SubtitleCue>, CaptionTemplatePreset?) -> Unit,
    onAddDrawOverlayClip: (List<DrawStroke>, Boolean) -> Unit,
    onUpdateAnimation: ((ClipAnimationConfig) -> ClipAnimationConfig) -> Unit,
    onUpdateLightEffect: ((LightEffectConfig) -> LightEffectConfig) -> Unit,
    onUpdateFades: ((ClipFadeConfig) -> ClipFadeConfig) -> Unit,
    onApplyFilterPreset: (FilterPreset) -> Unit,
    onUpdateColorGrade: ((ColorGradeConfig) -> ColorGradeConfig) -> Unit,
    onNudgeTiming: (Long, Long) -> Unit,
    onOpenBgRemover: () -> Unit,
    onUpdateAutoCutout: (Float, Float) -> Unit,
    onApplyCutoutMask: (android.graphics.Bitmap, Boolean) -> Unit,
    onDisableCutout: () -> Unit,
    onDismissCutout: () -> Unit,
    onSearchGiphy: (String) -> Unit,
    onSearchOverlays: (String, String) -> Unit,
    onSearchRemoteAudio: (String, String) -> Unit,
    onLoadCustomCdn: (String) -> Unit,
    onAddBuiltInSticker: (AnimatedStickerType) -> Unit,
    onAddBuiltInOverlay: (MotionOverlayPreset, BlendModeOption) -> Unit,
    onInsertRemoteAsset: (RemoteAssetItem, BlendModeOption) -> Unit,
    onInsertCachedAsset: (CachedAssetEntity, BlendModeOption) -> Unit,
    onExtractAudioFromVideo: (android.net.Uri) -> Unit,
    onStartVoiceRecord: () -> Unit,
    onStopVoiceRecord: () -> Unit,
    onCancelVoiceRecord: () -> Unit,
    onInsertSavedAudio: (SavedAudioEntity) -> Unit,
    onDeleteSavedAudio: (String) -> Unit,
    onToggleAudition: (String, String) -> Unit,
    onStopAudition: () -> Unit,
    onApplyVideoTemplate: (VideoTemplatePreset) -> Unit,
    onToggleTemplateBookmark: (String) -> Unit,
    onToggleTemplateBlock: (String) -> Unit,
    onStripActiveTemplate: () -> Unit,
    onSaveApiKeys: (String, String, String, String) -> Unit,
    onTimelineZoomChange: (Float) -> Unit,
    onRequestProFeature: (ProFeatureGate) -> Unit,
    onDismissProModal: () -> Unit,
    onPreviewProFreeDemo: (ProFeatureGate) -> Unit,
    onSimulatePlayBillingSubscribe: (String) -> Unit,
    onCloseAiTtsStudio: () -> Unit,
    onGenerateAiTts: (String, TtsVoicePreset, Float, Float) -> Unit,
    onCloseAiAvatarStudio: () -> Unit,
    onGenerateAiAvatar: (AvatarPersonaStyle, String, Boolean, Boolean) -> Unit,
    onStartExport: (ExportSettingsConfig, List<TimelineExportSegment>?) -> Unit,
    onCancelOrDismissExport: () -> Unit,
    onToggleFavoriteFrame: (String) -> Unit,
    onAddAnimatedFrame: (AnimatedFrameConfig, Boolean) -> Unit,
    onAddMagnifier: () -> Unit,
    onUpdateMagnifier: ((MagnifierConfig) -> MagnifierConfig) -> Unit,
    onOpenTransitionPicker: (String, Long) -> Unit,
    onCloseTransitionPicker: () -> Unit,
    onSelectTransition: (ClipTransitionConfig) -> Unit,
    onPreviewTransition: () -> Unit = {},
    onApplyTransitionToAllCuts: (ClipTransitionConfig) -> Unit,
    onAddBreakMarker: () -> Unit,
    onMoveBreakMarker: (String, Long) -> Unit,
    onDeleteBreakMarker: (String) -> Unit,
    onClearAllBreakMarkers: () -> Unit,
    onSet3DPerspectiveOpen: (Boolean) -> Unit,
    onUpdateTextPerspective3D: ((Text3DPerspectiveConfig) -> Text3DPerspectiveConfig) -> Unit,
    onSetCamera3DSheetOpen: (Boolean) -> Unit,
    onSetCamera3DEnabled: (Boolean) -> Unit,
    onUpdateCamera3D: ((CameraTrackConfig) -> CameraTrackConfig) -> Unit,
    onToggleCamera3DKeyframe: () -> Unit,
    onUpdateClipZDepth: (Float) -> Unit,
    onSetCollagePrintDrawerOpen: (Boolean) -> Unit,
    onUpdateCollagePrint: ((CollagePrintConfig) -> CollagePrintConfig) -> Unit,
    onToggleMultiSelectMode: () -> Unit,
    onToggleClipMultiSelect: (String) -> Unit,
    onGroupCompoundClip: () -> Unit,
    onUngroupCompoundClip: () -> Unit,
    onEnterCompoundClip: (String) -> Unit,
    onExitCompoundClip: () -> Unit,
    aiLabState: AiLabUiState = AiLabUiState.Idle,
    activeAiEndpoints: List<ExtensionAiEndpoint> = emptyList(),
    spacesLibrary: List<SpaceLibraryItem> = emptyList(),
    pendingQuickTool: Pair<QuickToolAction, Int>? = null,
    onConsumeQuickTool: () -> Unit = {},
    onGenerateAiInEditor: (GeneratedAssetType, String, TtsLanguageOption, Boolean, String?) -> Unit = { _, _, _, _, _ -> },
    onAddSpaceClip: (SpaceLibraryItem) -> Unit = {},
    onUpdateSpaceConfig: ((SpaceElementConfig) -> SpaceElementConfig) -> Unit = {},
    mergedTransitions: List<com.example.model.MasterTransitionItem> = com.example.data.MasterEffectsStarterCatalog.builtInTransitions,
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
    onClearClipEffect: () -> Unit = {},
    onRunAiHubEffect: (com.example.model.MasterEffectItem, String) -> Unit = { _, _ -> },
    onOpenByokSettings: () -> Unit = {},
    onSaveCustomCover: (android.graphics.Bitmap, () -> Unit) -> Unit = { _, onDone -> onDone() },
    onResetCover: (() -> Unit) -> Unit = { onDone -> onDone() },
    onToggleTextIsCaption: () -> Unit = {},
    onMoveOverlayLayer: (Boolean) -> Unit = {},
    onClearMessage: () -> Unit
) {
    val project = state.project ?: return
    val activeTimeline = state.activeEditingTimeline ?: project.timeline
    val hasAudioTrack = remember(activeTimeline.tracks) {
        com.example.engine.AudioBeatAnalyzer.hasAnyAudioClip(activeTimeline.tracks)
    }
    val snackbarHostState = remember { SnackbarHostState() }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showQuickTextDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var isExportMinimized by remember { mutableStateOf(false) }
    LaunchedEffect(state.exportState) {
        if (state.exportState is ExportUiState.Idle) {
            isExportMinimized = false
        }
    }
    val shouldShowExportModal = showExportDialog || (state.exportState !is ExportUiState.Idle && !isExportMinimized)
    var showChooseCoverModal by remember { mutableStateOf(false) }
    var showFreehandDrawModal by remember { mutableStateOf(false) }
    var showAssetsHubModal by remember { mutableStateOf(false) }
    var assetsHubInitialTopTab by remember { mutableIntStateOf(0) }
    var assetsHubInitialAssetsSubTab by remember { mutableIntStateOf(0) }
    var externalDockRequest by remember { mutableStateOf<Pair<PrimaryDockTool, Int>?>(null) }
    var activeDraggableSheet by remember { mutableStateOf<ActiveDraggableSheet?>(null) }
    var recentSvgIds by remember { mutableStateOf(emptyList<String>()) }
    var legacyAnimateNonce by remember { mutableIntStateOf(0) }
    var pendingMediaPickerTarget by remember { mutableStateOf<TrackType?>(null) }
    var pendingPickerTrackId by remember { mutableStateOf<String?>(null) }
    var pendingPickerAudioStem by remember { mutableStateOf<AudioStemRole?>(null) }
    var pendingPickerStartMs by remember { mutableStateOf<Long?>(null) }
    var pendingPickerInsertAtEnd by remember { mutableStateOf(false) }
    var stagedOrderedUris by remember { mutableStateOf<List<android.net.Uri>?>(null) }
    var isReplacePickerActive by remember { mutableStateOf(false) }
    var isMaskEditMode by remember { mutableStateOf(false) }

    BackHandler {
        when {
            stagedOrderedUris != null -> stagedOrderedUris = null
            showAssetsHubModal -> showAssetsHubModal = false
            activeDraggableSheet != null -> activeDraggableSheet = null
            showChooseCoverModal -> showChooseCoverModal = false
            shouldShowExportModal -> {
                showExportDialog = false
                if (state.exportState is ExportUiState.Exporting) {
                    isExportMinimized = true
                } else {
                    isExportMinimized = false
                    onCancelOrDismissExport()
                }
            }
            state.activeProGate != null -> onDismissProModal()
            state.isAiTtsStudioOpen -> onCloseAiTtsStudio()
            state.isAiAvatarStudioOpen -> onCloseAiAvatarStudio()
            state.isFullscreenPreview -> onToggleFullscreen()
            state.isBeatsModeOpen -> onSetBeatsModeOpen(false)
            state.isAudioMixerExpanded -> onSetAudioMixerExpanded(false)
            state.activeTransitionClipId != null -> onCloseTransitionPicker()
            state.is3DPerspectiveModeOpen -> onSet3DPerspectiveOpen(false)
            state.isCamera3DSheetOpen -> onSetCamera3DSheetOpen(false)
            state.isCollagePrintDrawerOpen -> onSetCollagePrintDrawerOpen(false)
            state.isMultiSelectMode -> onToggleMultiSelectMode()
            state.activeCompoundClipId != null -> onExitCompoundClip()
            else -> onBackToHome()
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        if (state.snackbarMessage != null) {
            snackbarHostState.showSnackbar(state.snackbarMessage)
            onClearMessage()
        }
    }

    LaunchedEffect(pendingQuickTool) {
        val req = pendingQuickTool ?: return@LaunchedEffect
        val nonce = (externalDockRequest?.second ?: 0) + 1
        when (req.first) {
            QuickToolAction.AUTO_CUT, QuickToolAction.AI_CLIPPER, QuickToolAction.ADJUST_SPEED -> {
                externalDockRequest = PrimaryDockTool.EDIT to nonce
            }
            QuickToolAction.RETOUCH, QuickToolAction.AUTO_ENHANCE -> {
                externalDockRequest = PrimaryDockTool.ADJUST to nonce
            }
            QuickToolAction.PHOTO_TOOLS, QuickToolAction.AI_PHOTO_EDITOR -> {
                externalDockRequest = PrimaryDockTool.FILTERS to nonce
            }
            QuickToolAction.COVER_MAKER -> {
                externalDockRequest = PrimaryDockTool.TEXT to nonce
            }
            QuickToolAction.AUTO_CAPTIONS -> {
                externalDockRequest = PrimaryDockTool.CAPTIONS to nonce
            }
            QuickToolAction.REMOVE_BACKGROUND -> {
                onOpenBgRemover()
            }
            QuickToolAction.SHOOT_AND_RECORD -> {
                assetsHubInitialTopTab = 1
                assetsHubInitialAssetsSubTab = 0
                showAssetsHubModal = true
            }
            QuickToolAction.MARKETING_TOOLS, QuickToolAction.AI_GENERATOR, QuickToolAction.AI_STORY_MAKER -> {
                externalDockRequest = PrimaryDockTool.AI to nonce
            }
            QuickToolAction.SPACE -> {
                externalDockRequest = PrimaryDockTool.OVERLAY to nonce
            }
        }
        onConsumeQuickTool()
    }

    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && isReplacePickerActive) {
            onReplaceClipMedia(uri)
        }
        isReplacePickerActive = false
    }

    val multiVisualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            stagedOrderedUris = uris
        } else {
            pendingMediaPickerTarget = null
            pendingPickerTrackId = null
            pendingPickerStartMs = null
            pendingPickerInsertAtEnd = false
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            if (isReplacePickerActive) {
                isReplacePickerActive = false
                onReplaceClipMedia(uri)
            } else {
                onAddImportedMedia(uri, TrackType.AUDIO, pendingPickerTrackId, pendingPickerAudioStem, pendingPickerStartMs)
            }
        }
        isReplacePickerActive = false
        pendingPickerTrackId = null
        pendingPickerAudioStem = null
        pendingPickerStartMs = null
    }

    fun handleInlineAddClip(
        trackType: TrackType,
        trackId: String?,
        startMsOverride: Long?,
        insertAtEnd: Boolean
    ) {
        when (trackType) {
            TrackType.TEXT -> {
                onAddDemoClip(TrackType.TEXT, null, trackId, null, startMsOverride)
            }
            TrackType.VIDEO, TrackType.OVERLAY -> {
                isReplacePickerActive = false
                pendingMediaPickerTarget = trackType
                pendingPickerTrackId = trackId
                pendingPickerAudioStem = null
                pendingPickerStartMs = startMsOverride
                pendingPickerInsertAtEnd = insertAtEnd
                multiVisualMediaPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
            }
            TrackType.AUDIO -> {
                isReplacePickerActive = false
                pendingPickerTrackId = trackId
                pendingPickerAudioStem = null
                pendingPickerStartMs = startMsOverride
                audioPicker.launch(arrayOf("audio/*"))
            }
        }
    }

    fun launchReplacePickerForSelectedClip() {
        isReplacePickerActive = true
        if (state.selectedClip?.sourceType == MediaSourceType.DEVICE_AUDIO ||
            state.selectedClip?.sourceType == MediaSourceType.DEMO_AUDIO
        ) {
            audioPicker.launch(arrayOf("audio/*"))
        } else {
            visualMediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (state.isFullscreenPreview) {
            // Fullscreen Preview Mode
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .padding(innerPadding)
            ) {
                PreviewCanvasPanel(
                    timeline = project.timeline,
                    compositor = compositor,
                    playheadMs = state.playheadMs,
                    renderTick = state.renderTick,
                    isPlaying = state.isPlaying,
                    isFullscreen = true,
                    isBeforeAfterEnabled = state.isBeforeAfterEnabled,
                    beforeAfterSplit = state.beforeAfterSplit,
                    onTogglePlay = onTogglePlay,
                    onSeek = onSeek,
                    onToggleFullscreen = onToggleFullscreen,
                    onToggleBeforeAfter = onToggleBeforeAfter,
                    onSplitChange = onSplitChange,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Top Editor Bar
                EditorTopBar(
                    title = project.title,
                    aspectRatio = project.timeline.aspectRatio,
                    isDarkTheme = isDarkTheme,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    onBack = onBackToHome,
                    onTitleClick = { showRenameDialog = true },
                    onSelectAspectRatio = onSetAspectRatio,
                    onToggleTheme = onToggleTheme,
                    onUndo = onUndo,
                    onRedo = onRedo,
                    onExportClick = {
                        isExportMinimized = false
                        showExportDialog = true
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                val bgExport = state.exportState
                if (bgExport is ExportUiState.Exporting && isExportMinimized) {
                    val pct = (bgExport.progress * 100f).toInt().coerceIn(0, 100)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                isExportMinimized = false
                                showExportDialog = true
                            }
                            .testTag("background_export_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Exporting in background • $pct%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "View",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Expandable Full-Height 4-Stem Audio & Beat Mixer OR Adaptive Portrait/Landscape Video Editor
                if (state.isAudioMixerExpanded) {
                    AudioBeatMixerPanel(
                        timeline = project.timeline,
                        playheadMs = state.playheadMs,
                        isPlaying = state.isPlaying,
                        selectedClipId = state.selectedClipId,
                        isDarkTheme = isDarkTheme,
                        pxPerSecond = state.timelinePxPerSec,
                        onZoomChange = onTimelineZoomChange,
                        onTogglePlay = onTogglePlay,
                        onSeek = onSeek,
                        onSelectClip = onSelectClip,
                        onToggleTrackMute = onToggleTrackMute,
                        onToggleTrackSolo = onToggleTrackSolo,
                        onTrackVolumeChange = onSetTrackVolume,
                        onPickAudioFileForStem = { trackId, stem ->
                            isReplacePickerActive = false
                            pendingPickerTrackId = trackId
                            pendingPickerAudioStem = stem
                            pendingPickerStartMs = state.playheadMs
                            audioPicker.launch(arrayOf("audio/*"))
                        },
                        onAddDemoStemClip = { trackId, stem ->
                            onAddDemoClip(TrackType.AUDIO, null, trackId, stem, state.playheadMs)
                        },
                        onOpenSoundsLibrary = {
                            assetsHubInitialTopTab = 1
                            assetsHubInitialAssetsSubTab = 0
                            showAssetsHubModal = true
                        },
                        onOpenBeatsMode = { onSetBeatsModeOpen(true) },
                        onOpenAiTts = { onRequestProFeature(ProFeatureGate.AI_TTS) },
                        onBackToVideoTimeline = { onSetAudioMixerExpanded(false) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                } else {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val isLandscape = maxWidth >= 660.dp

                    if (isLandscape) {
                        // Landscape Studio Layout: Top Split (Preview left + Inspector right), Bottom Wide Timeline
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .weight(0.54f)
                                    .fillMaxWidth()
                            ) {
                                PreviewCanvasPanel(
                                    timeline = activeTimeline,
                                    compositor = compositor,
                                    playheadMs = state.playheadMs,
                                    renderTick = state.renderTick,
                                    isPlaying = state.isPlaying,
                                    isFullscreen = false,
                                    isBeforeAfterEnabled = state.isBeforeAfterEnabled,
                                    beforeAfterSplit = state.beforeAfterSplit,
                                    selectedClip = state.selectedClip,
                                    onTogglePlay = onTogglePlay,
                                    onSeek = onSeek,
                                    onToggleFullscreen = onToggleFullscreen,
                                    onToggleBeforeAfter = onToggleBeforeAfter,
                                    onSplitChange = onSplitChange,
                                    onSelectClip = onSelectClip,
                                    onTransformSelectedClip = onTransformChange,
                                    onDeleteSelectedClip = onDeleteClip,
                                    onQuickEditText = { newText ->
                                        onTextChange { it.copy(text = newText) }
                                    },
                                    onOpenFullTextEditor = { showQuickTextDialog = true },
                                    is3DPerspectiveMode = state.is3DPerspectiveModeOpen,
                                    onUpdateTextPerspective3D = onUpdateTextPerspective3D,
                                    isMaskEditMode = isMaskEditMode,
                                    onUpdateMaskConfig = onUpdateMaskConfig,
                                    onUpdateSvgElement = onUpdateSvgElement,
                                    showLegacyTransportBar = false,
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .fillMaxHeight()
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(0.45f)
                                        .fillMaxHeight()
                                ) {
                                    when {
                                        state.is3DPerspectiveModeOpen && state.selectedClip?.sourceType == MediaSourceType.TEXT_ONLY -> {
                                            Text3DPerspectiveDrawer(
                                                clip = state.selectedClip!!,
                                                onUpdatePerspective = onUpdateTextPerspective3D,
                                                onDone = { onSet3DPerspectiveOpen(false) },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        state.isCamera3DSheetOpen -> {
                                            Camera3DAndDepthSheet(
                                                cameraConfig = project.timeline.camera3d,
                                                selectedClip = state.selectedClip,
                                                playheadMs = state.playheadMs,
                                                onSetCameraEnabled = onSetCamera3DEnabled,
                                                onUpdateCamera = onUpdateCamera3D,
                                                onToggleCameraKeyframe = onToggleCamera3DKeyframe,
                                                onUpdateClipZDepth = onUpdateClipZDepth,
                                                onDone = { onSetCamera3DSheetOpen(false) },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        state.isCollagePrintDrawerOpen -> {
                                            CollageAndPrintDrawer(
                                                selectedClip = state.selectedClip,
                                                onUpdateCollagePrint = onUpdateCollagePrint,
                                                onDone = { onSetCollagePrintDrawerOpen(false) },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        else -> CoreEditToolbar(
                                            selectedClip = state.selectedClip,
                                            timeline = activeTimeline,
                                            playheadMs = state.playheadMs,
                                            isPlaying = state.isPlaying,
                                            isDarkTheme = isDarkTheme,
                                            compositor = compositor,
                                            captionTemplates = captionTemplates,
                                            isLandscapeInspector = true,
                                            onTogglePlay = onTogglePlay,
                                            onSplit = onSplitClip,
                                            onDelete = onDeleteClip,
                                            onDuplicate = onDuplicateClip,
                                            onReplace = ::launchReplacePickerForSelectedClip,
                                            onVolumeChange = onVolumeChange,
                                            onToggleMute = onToggleClipMute,
                                            onSpeedChange = onSpeedChange,
                                            onToggleReverse = onToggleReverse,
                                            onOpacityChange = onOpacityChange,
                                            onBlendModeChange = onBlendModeChange,
                                            onCropChange = onCropChange,
                                            onMaskChange = onMaskChange,
                                            onUpdateMaskConfig = onUpdateMaskConfig,
                                            onAddSvgElement = onAddSvgElement,
                                            onUpdateSvgElement = onUpdateSvgElement,
                                            onMaskPanelActiveChange = { isMaskEditMode = it },
                                            onTransformChange = onTransformChange,
                                            onFreezeFrame = onFreezeFrame,
                                            onUnlinkAudio = onUnlinkAudio,
                                            onOpenBgRemover = onOpenBgRemover,
                                            onQuickAddText = { onAddDemoClip(TrackType.TEXT, null, null, null, null) },
                                            onOpenFreehandDraw = { showFreehandDrawModal = true },
                                            onOpenAssetsHub = { topTab, assetsSub ->
                                                assetsHubInitialTopTab = topTab
                                                assetsHubInitialAssetsSubTab = assetsSub
                                                showAssetsHubModal = true
                                            },
                                            onOpenAiAvatars = { onRequestProFeature(ProFeatureGate.AI_AVATARS) },
                                            onOpenBeatsMode = { onSetBeatsModeOpen(true) },
                                            onSetAspectRatio = onSetAspectRatio,
                                            onUpdateCanvasBackground = onUpdateCanvasBackground,
                                            onApplyCaptionTemplate = onApplyCaptionTemplate,
                                            onImportSubtitleFile = onImportSubtitleFile,
                                            onCommitCaptionCues = onCommitCaptionCues,
                                            onTextChange = onTextChange,
                                            onUpdateAnimation = onUpdateAnimation,
                                            onUpdateLightEffect = onUpdateLightEffect,
                                            onUpdateFades = onUpdateFades,
                                            onApplyFilterPreset = onApplyFilterPreset,
                                            onUpdateColorGrade = onUpdateColorGrade,
                                            onNudgeTiming = onNudgeTiming,
                                            externalToolRequest = externalDockRequest,
                                            onOpen3DPerspective = { onSet3DPerspectiveOpen(true) },
                                            onOpenCamera3DSheet = { onSetCamera3DSheetOpen(true) },
                                            onOpenCollagePrintDrawer = { onSetCollagePrintDrawerOpen(true) },
                                            onAddMagnifier = onAddMagnifier,
                                            onUpdateMagnifier = onUpdateMagnifier,
                                            onAddBreakMarker = onAddBreakMarker,
                                            aiLabState = aiLabState,
                                            activeAiEndpoints = activeAiEndpoints,
                                            spacesLibrary = spacesLibrary,
                                            onGenerateAiInEditor = onGenerateAiInEditor,
                                            onAddSpaceClip = onAddSpaceClip,
                                            onUpdateSpaceConfig = onUpdateSpaceConfig,
                                            videoEffects = videoEffects,
                                            bodyEffects = bodyEffects,
                                            photoEffects = photoEffects,
                                            aiEffects = aiEffects,
                                            userAiKeys = userAiKeys,
                                            onApplyHubEffect = onApplyHubEffect,
                                            onUpdateEffectIntensity = onUpdateEffectIntensity,
                                            onUpdateEffectDuration = onUpdateEffectDuration,
                                            onUpdateEffectTiming = onUpdateEffectTiming,
                                            onUpdateEffectParamsJson = onUpdateEffectParamsJson,
                                            hasAudioTrack = hasAudioTrack,
                                            onClearClipEffect = onClearClipEffect,
                                            onRunAiHubEffect = onRunAiHubEffect,
                                            onOpenByokSettings = onOpenByokSettings,
                                            onOpenEffectsSheet = { tab -> activeDraggableSheet = ActiveDraggableSheet.Effects(tab) },
                                            onOpenCaptionsSheet = { isText -> activeDraggableSheet = ActiveDraggableSheet.Captions(isText) },
                                            onOpenElementsSheet = { activeDraggableSheet = ActiveDraggableSheet.Elements },
                                            onOpenTextEditDrawer = { showQuickTextDialog = true },
                                            isEffectsSheetOpen = activeDraggableSheet is ActiveDraggableSheet.Effects,
                                            isCaptionsSheetOpen = activeDraggableSheet is ActiveDraggableSheet.Captions,
                                            isElementsSheetOpen = activeDraggableSheet is ActiveDraggableSheet.Elements,
                                            legacyAnimateRequestNonce = legacyAnimateNonce,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            DockedFloatingClipActionPill(
                                selectedClip = state.selectedClip,
                                playheadMs = state.playheadMs,
                                isDarkTheme = isDarkTheme,
                                onReplace = ::launchReplacePickerForSelectedClip,
                                onToggleKeyframe = onToggleKeyframe,
                                onSelectEasingCurve = onSelectEasingCurve,
                                onOpenBeatsMode = { onSetBeatsModeOpen(true) },
                                onToggleLock = onToggleClipLock,
                                onDuplicate = onDuplicateClip,
                                onDelete = onDeleteClip,
                                onQuickEditText = { showQuickTextDialog = true },
                                onOpenFontAndColor = {
                                    onSet3DPerspectiveOpen(false)
                                    externalDockRequest = PrimaryDockTool.TEXT to ((externalDockRequest?.second ?: 0) + 1)
                                },
                                onOpen3DPerspective = { onSet3DPerspectiveOpen(!state.is3DPerspectiveModeOpen) },
                                is3DPerspectiveOpen = state.is3DPerspectiveModeOpen,
                                onOpenAnimate = {
                                    onSet3DPerspectiveOpen(false)
                                    externalDockRequest = PrimaryDockTool.EFFECTS to ((externalDockRequest?.second ?: 0) + 1)
                                },
                                onEditCompoundInside = { state.selectedClipId?.let(onEnterCompoundClip) },
                                onUngroupCompound = onUngroupCompoundClip,
                                onToggleTextIsCaption = onToggleTextIsCaption,
                                isOverlayClip = activeTimeline.tracks.any { it.type == TrackType.OVERLAY && it.clips.any { c -> c.id == state.selectedClipId } },
                                showOverlayLayerControls = activeTimeline.tracks.count { it.type == TrackType.OVERLAY && it.clips.isNotEmpty() } >= 2,
                                onMoveOverlayLayer = onMoveOverlayLayer
                            )

                            VnTransportBar(
                                timeline = activeTimeline,
                                playheadMs = state.playheadMs,
                                isPlaying = state.isPlaying,
                                isDarkTheme = isDarkTheme,
                                canUndo = state.canUndo,
                                canRedo = state.canRedo,
                                isBeforeAfterEnabled = state.isBeforeAfterEnabled,
                                onTogglePlay = onTogglePlay,
                                onSeek = onSeek,
                                onUndo = onUndo,
                                onRedo = onRedo,
                                onToggleBeforeAfter = onToggleBeforeAfter,
                                onToggleFullscreen = onToggleFullscreen
                            )

                            MultiLayerTimeline(
                                timeline = activeTimeline,
                                playheadMs = state.playheadMs,
                                selectedClipId = state.selectedClipId,
                                compositor = compositor,
                                isPlaying = state.isPlaying,
                                onPausePlayback = onPausePlayback,
                                pxPerSecond = state.timelinePxPerSec,
                                onZoomChange = onTimelineZoomChange,
                                onSeek = onSeek,
                                onSelectClip = onSelectClip,
                                onToggleVisibility = onToggleTrackVisibility,
                                onToggleMute = onToggleTrackMute,
                                onMoveVisualTrackToIndex = onMoveVisualTrackToIndex,
                                onInlineAddClip = ::handleInlineAddClip,
                                onExpandAudioMixer = { onSetAudioMixerExpanded(true) },
                                onTrimClipEdge = onTrimClipEdge,
                                onMoveClip = onMoveClip,
                                onReorderMainVideoClips = onReorderMainVideoClips,
                                isMultiSelectMode = state.isMultiSelectMode,
                                multiSelectedClipIds = state.multiSelectedClipIds,
                                activeCompoundClipTitle = state.activeCompoundClip?.title,
                                onToggleMultiSelectMode = onToggleMultiSelectMode,
                                onToggleClipMultiSelect = onToggleClipMultiSelect,
                                onGroupCompoundClip = onGroupCompoundClip,
                                onEnterCompoundClip = onEnterCompoundClip,
                                onExitCompoundClip = onExitCompoundClip,
                                onOpenCamera3DSheet = { onSetCamera3DSheetOpen(true) },
                                activeTransitionClipId = state.activeTransitionClipId,
                                onOpenTransitionPicker = onOpenTransitionPicker,
                                onAddBreakMarker = onAddBreakMarker,
                                onMoveBreakMarker = onMoveBreakMarker,
                                onDeleteBreakMarker = onDeleteBreakMarker,
                                onClearAllBreakMarkers = onClearAllBreakMarkers,
                                coverThumbnailPath = project.thumbnailPath,
                                onOpenCoverPicker = { showChooseCoverModal = true },
                                modifier = Modifier
                                    .weight(0.46f)
                                    .fillMaxWidth()
                            )
                        }
                    } else {
                        // Portrait (9:16 Mobile) Layout: Hero 9:16 Preview -> Compact Timeline -> 3D/Collage Drawer OR CoreEditToolbar
                        Column(modifier = Modifier.fillMaxSize()) {
                            PreviewCanvasPanel(
                                timeline = activeTimeline,
                                compositor = compositor,
                                playheadMs = state.playheadMs,
                                renderTick = state.renderTick,
                                isPlaying = state.isPlaying,
                                isFullscreen = false,
                                isBeforeAfterEnabled = state.isBeforeAfterEnabled,
                                beforeAfterSplit = state.beforeAfterSplit,
                                selectedClip = state.selectedClip,
                                onTogglePlay = onTogglePlay,
                                onSeek = onSeek,
                                onToggleFullscreen = onToggleFullscreen,
                                onToggleBeforeAfter = onToggleBeforeAfter,
                                onSplitChange = onSplitChange,
                                onSelectClip = onSelectClip,
                                onTransformSelectedClip = onTransformChange,
                                onDeleteSelectedClip = onDeleteClip,
                                onQuickEditText = { newText ->
                                    onTextChange { it.copy(text = newText) }
                                },
                                onOpenFullTextEditor = { showQuickTextDialog = true },
                                is3DPerspectiveMode = state.is3DPerspectiveModeOpen,
                                onUpdateTextPerspective3D = onUpdateTextPerspective3D,
                                isMaskEditMode = isMaskEditMode,
                                onUpdateMaskConfig = onUpdateMaskConfig,
                                onUpdateSvgElement = onUpdateSvgElement,
                                showLegacyTransportBar = false,
                                modifier = Modifier
                                    .weight(0.56f)
                                    .fillMaxWidth()
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Compact Floating Action Pill docked directly above the timeline ruler
                            DockedFloatingClipActionPill(
                                selectedClip = state.selectedClip,
                                playheadMs = state.playheadMs,
                                isDarkTheme = isDarkTheme,
                                onReplace = ::launchReplacePickerForSelectedClip,
                                onToggleKeyframe = onToggleKeyframe,
                                onSelectEasingCurve = onSelectEasingCurve,
                                onOpenBeatsMode = { onSetBeatsModeOpen(true) },
                                onToggleLock = onToggleClipLock,
                                onDuplicate = onDuplicateClip,
                                onDelete = onDeleteClip,
                                onQuickEditText = { showQuickTextDialog = true },
                                onOpenFontAndColor = {
                                    onSet3DPerspectiveOpen(false)
                                    externalDockRequest = PrimaryDockTool.TEXT to ((externalDockRequest?.second ?: 0) + 1)
                                },
                                onOpen3DPerspective = { onSet3DPerspectiveOpen(!state.is3DPerspectiveModeOpen) },
                                is3DPerspectiveOpen = state.is3DPerspectiveModeOpen,
                                onOpenAnimate = {
                                    onSet3DPerspectiveOpen(false)
                                    externalDockRequest = PrimaryDockTool.EFFECTS to ((externalDockRequest?.second ?: 0) + 1)
                                },
                                onEditCompoundInside = { state.selectedClipId?.let(onEnterCompoundClip) },
                                onUngroupCompound = onUngroupCompoundClip,
                                onToggleTextIsCaption = onToggleTextIsCaption,
                                isOverlayClip = activeTimeline.tracks.any { it.type == TrackType.OVERLAY && it.clips.any { c -> c.id == state.selectedClipId } },
                                showOverlayLayerControls = activeTimeline.tracks.count { it.type == TrackType.OVERLAY && it.clips.isNotEmpty() } >= 2,
                                onMoveOverlayLayer = onMoveOverlayLayer
                            )

                            if (state.is3DPerspectiveModeOpen && state.selectedClip?.sourceType == MediaSourceType.TEXT_ONLY) {
                                Text3DPerspectiveDrawer(
                                    clip = state.selectedClip!!,
                                    onUpdatePerspective = onUpdateTextPerspective3D,
                                    onDone = { onSet3DPerspectiveOpen(false) }
                                )
                            } else if (state.isCamera3DSheetOpen) {
                                Camera3DAndDepthSheet(
                                    cameraConfig = project.timeline.camera3d,
                                    selectedClip = state.selectedClip,
                                    playheadMs = state.playheadMs,
                                    onSetCameraEnabled = onSetCamera3DEnabled,
                                    onUpdateCamera = onUpdateCamera3D,
                                    onToggleCameraKeyframe = onToggleCamera3DKeyframe,
                                    onUpdateClipZDepth = onUpdateClipZDepth,
                                    onDone = { onSetCamera3DSheetOpen(false) }
                                )
                            } else if (state.isCollagePrintDrawerOpen) {
                                CollageAndPrintDrawer(
                                    selectedClip = state.selectedClip,
                                    onUpdateCollagePrint = onUpdateCollagePrint,
                                    onDone = { onSetCollagePrintDrawerOpen(false) }
                                )
                            } else {
                                VnTransportBar(
                                    timeline = activeTimeline,
                                    playheadMs = state.playheadMs,
                                    isPlaying = state.isPlaying,
                                    isDarkTheme = isDarkTheme,
                                    canUndo = state.canUndo,
                                    canRedo = state.canRedo,
                                    isBeforeAfterEnabled = state.isBeforeAfterEnabled,
                                    onTogglePlay = onTogglePlay,
                                    onSeek = onSeek,
                                    onUndo = onUndo,
                                    onRedo = onRedo,
                                    onToggleBeforeAfter = onToggleBeforeAfter,
                                    onToggleFullscreen = onToggleFullscreen
                                )

                                MultiLayerTimeline(
                                    timeline = activeTimeline,
                                    playheadMs = state.playheadMs,
                                    selectedClipId = state.selectedClipId,
                                    compositor = compositor,
                                    isPlaying = state.isPlaying,
                                    onPausePlayback = onPausePlayback,
                                    pxPerSecond = state.timelinePxPerSec,
                                    onZoomChange = onTimelineZoomChange,
                                    onSeek = onSeek,
                                    onSelectClip = onSelectClip,
                                    onToggleVisibility = onToggleTrackVisibility,
                                    onToggleMute = onToggleTrackMute,
                                    onMoveVisualTrackToIndex = onMoveVisualTrackToIndex,
                                    onInlineAddClip = ::handleInlineAddClip,
                                    onExpandAudioMixer = { onSetAudioMixerExpanded(true) },
                                    onTrimClipEdge = onTrimClipEdge,
                                    onMoveClip = onMoveClip,
                                    onReorderMainVideoClips = onReorderMainVideoClips,
                                    isMultiSelectMode = state.isMultiSelectMode,
                                    multiSelectedClipIds = state.multiSelectedClipIds,
                                    activeCompoundClipTitle = state.activeCompoundClip?.title,
                                    onToggleMultiSelectMode = onToggleMultiSelectMode,
                                    onToggleClipMultiSelect = onToggleClipMultiSelect,
                                    onGroupCompoundClip = onGroupCompoundClip,
                                    onEnterCompoundClip = onEnterCompoundClip,
                                    onExitCompoundClip = onExitCompoundClip,
                                    onOpenCamera3DSheet = { onSetCamera3DSheetOpen(true) },
                                    activeTransitionClipId = state.activeTransitionClipId,
                                    onOpenTransitionPicker = onOpenTransitionPicker,
                                    onAddBreakMarker = onAddBreakMarker,
                                    onMoveBreakMarker = onMoveBreakMarker,
                                    onDeleteBreakMarker = onDeleteBreakMarker,
                                    onClearAllBreakMarkers = onClearAllBreakMarkers,
                                    coverThumbnailPath = project.thumbnailPath,
                                    onOpenCoverPicker = { showChooseCoverModal = true },
                                    modifier = Modifier
                                        .weight(0.44f)
                                        .fillMaxWidth()
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                CoreEditToolbar(
                                    selectedClip = state.selectedClip,
                                    timeline = activeTimeline,
                                    playheadMs = state.playheadMs,
                                    isPlaying = state.isPlaying,
                                    isDarkTheme = isDarkTheme,
                                    compositor = compositor,
                                    captionTemplates = captionTemplates,
                                    isLandscapeInspector = false,
                                    onTogglePlay = onTogglePlay,
                                    onSplit = onSplitClip,
                                    onDelete = onDeleteClip,
                                    onDuplicate = onDuplicateClip,
                                    onReplace = ::launchReplacePickerForSelectedClip,
                                    onVolumeChange = onVolumeChange,
                                    onToggleMute = onToggleClipMute,
                                    onSpeedChange = onSpeedChange,
                                    onToggleReverse = onToggleReverse,
                                    onOpacityChange = onOpacityChange,
                                    onBlendModeChange = onBlendModeChange,
                                    onCropChange = onCropChange,
                                    onMaskChange = onMaskChange,
                                    onUpdateMaskConfig = onUpdateMaskConfig,
                                    onAddSvgElement = onAddSvgElement,
                                    onUpdateSvgElement = onUpdateSvgElement,
                                    onMaskPanelActiveChange = { isMaskEditMode = it },
                                    onTransformChange = onTransformChange,
                                    onFreezeFrame = onFreezeFrame,
                                    onUnlinkAudio = onUnlinkAudio,
                                    onOpenBgRemover = onOpenBgRemover,
                                    onQuickAddText = { onAddDemoClip(TrackType.TEXT, null, null, null, null) },
                                    onOpenFreehandDraw = { showFreehandDrawModal = true },
                                    onOpenAssetsHub = { topTab, assetsSub ->
                                        assetsHubInitialTopTab = topTab
                                        assetsHubInitialAssetsSubTab = assetsSub
                                        showAssetsHubModal = true
                                    },
                                    onOpenAiAvatars = { onRequestProFeature(ProFeatureGate.AI_AVATARS) },
                                    onOpenBeatsMode = { onSetBeatsModeOpen(true) },
                                    onSetAspectRatio = onSetAspectRatio,
                                    onUpdateCanvasBackground = onUpdateCanvasBackground,
                                    onApplyCaptionTemplate = onApplyCaptionTemplate,
                                    onImportSubtitleFile = onImportSubtitleFile,
                                    onCommitCaptionCues = onCommitCaptionCues,
                                    onTextChange = onTextChange,
                                    onUpdateAnimation = onUpdateAnimation,
                                    onUpdateLightEffect = onUpdateLightEffect,
                                    onUpdateFades = onUpdateFades,
                                    onApplyFilterPreset = onApplyFilterPreset,
                                    onUpdateColorGrade = onUpdateColorGrade,
                                    onNudgeTiming = onNudgeTiming,
                                    externalToolRequest = externalDockRequest,
                                    onOpen3DPerspective = { onSet3DPerspectiveOpen(true) },
                                    onOpenCamera3DSheet = { onSetCamera3DSheetOpen(true) },
                                    onOpenCollagePrintDrawer = { onSetCollagePrintDrawerOpen(true) },
                                    onAddMagnifier = onAddMagnifier,
                                    onUpdateMagnifier = onUpdateMagnifier,
                                    onAddBreakMarker = onAddBreakMarker,
                                    aiLabState = aiLabState,
                                    activeAiEndpoints = activeAiEndpoints,
                                    spacesLibrary = spacesLibrary,
                                    onGenerateAiInEditor = onGenerateAiInEditor,
                                    onAddSpaceClip = onAddSpaceClip,
                                    onUpdateSpaceConfig = onUpdateSpaceConfig,
                                    videoEffects = videoEffects,
                                    bodyEffects = bodyEffects,
                                    photoEffects = photoEffects,
                                    aiEffects = aiEffects,
                                    userAiKeys = userAiKeys,
                                    onApplyHubEffect = onApplyHubEffect,
                                    onUpdateEffectIntensity = onUpdateEffectIntensity,
                                    onUpdateEffectDuration = onUpdateEffectDuration,
                                    onUpdateEffectTiming = onUpdateEffectTiming,
                                    onUpdateEffectParamsJson = onUpdateEffectParamsJson,
                                    hasAudioTrack = hasAudioTrack,
                                    onClearClipEffect = onClearClipEffect,
                                    onRunAiHubEffect = onRunAiHubEffect,
                                    onOpenByokSettings = onOpenByokSettings,
                                    onOpenEffectsSheet = { tab -> activeDraggableSheet = ActiveDraggableSheet.Effects(tab) },
                                    onOpenCaptionsSheet = { isText -> activeDraggableSheet = ActiveDraggableSheet.Captions(isText) },
                                    onOpenElementsSheet = { activeDraggableSheet = ActiveDraggableSheet.Elements },
                                    onOpenTextEditDrawer = { showQuickTextDialog = true },
                                    isEffectsSheetOpen = activeDraggableSheet is ActiveDraggableSheet.Effects,
                                    isCaptionsSheetOpen = activeDraggableSheet is ActiveDraggableSheet.Captions,
                                    isElementsSheetOpen = activeDraggableSheet is ActiveDraggableSheet.Elements,
                                    legacyAnimateRequestNonce = legacyAnimateNonce
                                )
                            }
                        }
                    }
                }
                }
            }

            // ── Reusable 3-Snap Draggable Bottom Sheets (Effects, Captions, Elements, Transitions, Assets/Audio/Templates) ──
            val sheet = activeDraggableSheet
            when (sheet) {
                is ActiveDraggableSheet.Effects -> {
                    val activeVisualClip = remember(state.selectedClip, activeTimeline, state.playheadMs) {
                        val sel = state.selectedClip
                        val isSelectedVisual = sel != null &&
                            sel.sourceType != MediaSourceType.DEVICE_AUDIO &&
                            sel.sourceType != MediaSourceType.DEMO_AUDIO &&
                            sel.sourceType != MediaSourceType.EFFECT_ADJUSTMENT
                        if (isSelectedVisual) sel
                        else {
                            val videoClips = activeTimeline.tracks
                                .filter { it.type == TrackType.VIDEO }
                                .flatMap { it.clips }
                            videoClips.firstOrNull { state.playheadMs in it.startMs..it.endMs } ?: videoClips.firstOrNull()
                        }
                    }
                    ZuvioDraggableBottomSheet(
                        onDismiss = { activeDraggableSheet = null },
                        title = "Effects Hub",
                        subtitle = "Video, Body, Photo & AI FX",
                        titleAccent = Color(0xFFE11D48),
                        sheetTestTag = "effects_draggable_sheet",
                        applyNavigationBarsPadding = false,
                        headerActions = {
                            TextButton(
                                onClick = {
                                    activeDraggableSheet = null
                                    legacyAnimateNonce++
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("effects_sheet_open_animate")
                            ) {
                                Text("Animate", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = {
                                    activeDraggableSheet = null
                                    externalDockRequest = PrimaryDockTool.ADJUST to ((externalDockRequest?.second ?: 0) + 1)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("effects_sheet_open_light")
                            ) {
                                Text("Light FX", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    ) { onCollapseIfExpanded, _, dismissSheet ->
                        EffectsHubDrawer(
                            selectedClip = state.selectedClip,
                            videoEffects = videoEffects,
                            bodyEffects = bodyEffects,
                            photoEffects = photoEffects,
                            aiEffects = aiEffects,
                            userAiKeys = userAiKeys,
                            hasActiveAiEndpoints = activeAiEndpoints.isNotEmpty(),
                            isRunningAiEffect = aiLabState is AiLabUiState.Loading,
                            initialTab = sheet.initialTab,
                            activeVisualClip = activeVisualClip,
                            samplePlayheadMs = state.playheadMs,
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
                            onOpenLegacyAnimate = {
                                dismissSheet()
                                legacyAnimateNonce++
                            },
                            onOpenLightOptics = {
                                dismissSheet()
                                externalDockRequest = PrimaryDockTool.ADJUST to ((externalDockRequest?.second ?: 0) + 1)
                            },
                            onClose = dismissSheet,
                            hideOuterChrome = true,
                            fillSheetHeight = true,
                            onItemSelected = onCollapseIfExpanded
                        )
                    }
                }

                is ActiveDraggableSheet.Captions -> {
                    ZuvioDraggableBottomSheet(
                        onDismiss = { activeDraggableSheet = null },
                        title = if (sheet.initialIsText) "Text & Templates" else "Captions & Templates",
                        subtitle = "Live animated styles, .SRT/.LRC & Mic sync",
                        titleAccent = Color(0xFFF59E0B),
                        sheetTestTag = "captions_draggable_sheet",
                        applyNavigationBarsPadding = false
                    ) { onCollapseIfExpanded, _, _ ->
                        CaptionsStudioDrawer(
                            selectedClip = state.selectedClip,
                            playheadMs = state.playheadMs,
                            isPlaying = state.isPlaying,
                            compositor = compositor,
                            templates = captionTemplates,
                            onTogglePlay = onTogglePlay,
                            onApplyTemplate = onApplyCaptionTemplate,
                            onImportSubtitleFile = onImportSubtitleFile,
                            onCommitCaptionCues = onCommitCaptionCues,
                            onUpdateText = onTextChange,
                            onUpdateTransform = onTransformChange,
                            onUpdateAnimation = onUpdateAnimation,
                            onOpenStyleEditor = {
                                activeDraggableSheet = null
                                showQuickTextDialog = true
                            },
                            fillSheetHeight = true,
                            onItemSelected = onCollapseIfExpanded
                        )
                    }
                }

                ActiveDraggableSheet.Elements -> {
                    ZuvioDraggableBottomSheet(
                        onDismiss = { activeDraggableSheet = null },
                        title = "SVG Elements",
                        subtitle = "Crisp vector shapes, lines, graphics & frames",
                        titleAccent = Color(0xFF8B5CF6),
                        sheetTestTag = "video_elements_draggable_sheet",
                        applyNavigationBarsPadding = false
                    ) { onCollapseIfExpanded, _, _ ->
                        PhotoElementsSheet(
                            recentlyUsedIds = recentSvgIds,
                            onAddShape = { shape ->
                                recentSvgIds = (listOf("shape:${shape.name}") + recentSvgIds).distinct().take(6)
                                onAddSvgElement("SHAPE", shape.name, shape.label, false, false)
                            },
                            onAddGraphic = { graphic ->
                                recentSvgIds = (listOf("graphic:${graphic.name}") + recentSvgIds).distinct().take(6)
                                onAddSvgElement("GRAPHIC", graphic.name, graphic.label, false, false)
                            },
                            onAddFrame = { frame ->
                                recentSvgIds = (listOf("frame:${frame.name}") + recentSvgIds).distinct().take(6)
                                onAddSvgElement("FRAME", frame.name, frame.label, false, false)
                            },
                            onAddConnector = { style, arrowEnd, dashed ->
                                val tok = style.name
                                recentSvgIds = (listOf("line:$tok:$arrowEnd:$dashed") + recentSvgIds).distinct().take(6)
                                onAddSvgElement("LINE", tok, if (arrowEnd) "Arrow" else "Line", arrowEnd, dashed)
                            },
                            fillSheetHeight = true,
                            onItemSelected = onCollapseIfExpanded
                        )
                    }
                }

                null -> Unit
            }

            if (state.activeTransitionPair != null) {
                val (outClip, inClip) = state.activeTransitionPair!!
                ZuvioDraggableBottomSheet(
                    onDismiss = onCloseTransitionPicker,
                    title = "Transitions (${mergedTransitions.size})",
                    subtitle = "${outClip.title} ⇄ ${inClip.title}",
                    titleAccent = MaterialTheme.colorScheme.primary,
                    sheetTestTag = "transitions_draggable_sheet",
                    applyNavigationBarsPadding = false
                ) { onCollapseIfExpanded, _, dismissSheet ->
                    TransitionsPanelDrawer(
                        outgoingClipTitle = outClip.title,
                        incomingClipTitle = inClip.title,
                        currentTransition = inClip.transitionIn,
                        isDarkTheme = isDarkTheme,
                        transitions = mergedTransitions,
                        outClip = outClip,
                        inClip = inClip,
                        compositor = compositor,
                        onSelectTransition = onSelectTransition,
                        onPreviewTransition = onPreviewTransition,
                        onApplyToAllCuts = onApplyTransitionToAllCuts,
                        onDone = dismissSheet,
                        hideOuterChrome = true,
                        fillSheetHeight = true,
                        onItemSelected = onCollapseIfExpanded
                    )
                }
            }

            // Assets, Audio & Cloud Video Templates Hub Draggable Sheet
            if (showAssetsHubModal) {
                AssetsAudioTemplatesModal(
                    hubState = assetsHubState,
                    apiKeys = apiKeySettings,
                    cachedAssets = cachedAssets,
                    savedAudioList = savedAudioList,
                    videoTemplates = videoTemplates,
                    templatePrefs = templatePrefs,
                    activeTemplateId = project.timeline.activeTemplateId,
                    activeTemplateName = project.timeline.activeTemplateName,
                    compositor = compositor,
                    onSearchGiphy = onSearchGiphy,
                    onSearchOverlays = onSearchOverlays,
                    onSearchRemoteAudio = onSearchRemoteAudio,
                    onLoadCustomCdn = onLoadCustomCdn,
                    onAddBuiltInSticker = onAddBuiltInSticker,
                    onAddBuiltInOverlay = onAddBuiltInOverlay,
                    onInsertRemoteAsset = onInsertRemoteAsset,
                    onInsertCachedAsset = onInsertCachedAsset,
                    onExtractAudioFromVideo = onExtractAudioFromVideo,
                    onStartVoiceRecord = onStartVoiceRecord,
                    onStopVoiceRecord = onStopVoiceRecord,
                    onCancelVoiceRecord = onCancelVoiceRecord,
                    onInsertSavedAudio = onInsertSavedAudio,
                    onDeleteSavedAudio = onDeleteSavedAudio,
                    onToggleAudition = onToggleAudition,
                    onStopAudition = onStopAudition,
                    onUseTemplate = onApplyVideoTemplate,
                    onToggleTemplateBookmark = onToggleTemplateBookmark,
                    onToggleTemplateBlock = onToggleTemplateBlock,
                    onStripActiveTemplate = onStripActiveTemplate,
                    onSaveApiKeys = onSaveApiKeys,
                    initialTopTab = assetsHubInitialTopTab,
                    initialAssetsSubTab = assetsHubInitialAssetsSubTab,
                    onExpandAudioMixer = {
                        showAssetsHubModal = false
                        onSetAudioMixerExpanded(true)
                    },
                    onOpenAiTts = { onRequestProFeature(ProFeatureGate.AI_TTS) },
                    onOpenAiAvatars = { onRequestProFeature(ProFeatureGate.AI_AVATARS) },
                    favoriteFrameIds = userProfile.favoriteFrameIds,
                    hasSelectedPipTarget = state.selectedClip?.sourceType in setOf(
                        MediaSourceType.DEVICE_VIDEO,
                        MediaSourceType.DEVICE_IMAGE,
                        MediaSourceType.DEMO_SCENE,
                        MediaSourceType.FREEZE_IMAGE,
                        MediaSourceType.AI_AVATAR,
                        MediaSourceType.ANIMATED_STICKER,
                        MediaSourceType.COMPOUND_CLIP
                    ),
                    selectedPipLabel = state.selectedClip?.title,
                    onToggleFavoriteFrame = onToggleFavoriteFrame,
                    onAddAnimatedFrame = onAddAnimatedFrame,
                    onOpenProUpgradeForFrames = { onRequestProFeature(ProFeatureGate.ANIMATED_FRAMES) },
                    applyNavigationBarsPadding = false,
                    onDismiss = { showAssetsHubModal = false }
                )
            }
            }

            // CapCut-style Draggable Text & Caption Edit Drawer (Light & Dark Mode synced)
            val editingTextClip = state.selectedClip
            if (showQuickTextDialog && editingTextClip?.textConfig != null) {
                DraggableTextEditDrawer(
                    clipId = editingTextClip.id,
                    config = editingTextClip.textConfig,
                    animationConfig = editingTextClip.animation,
                    templates = captionTemplates,
                    onUpdateTextConfig = onTextChange,
                    onApplyTemplate = onApplyCaptionTemplate,
                    onUpdateAnimation = onUpdateAnimation,
                    onDismiss = { showQuickTextDialog = false },
                    initialTab = TextDrawerMainTab.STYLES
                )
            }
        }
    }

    // Rename Project Title Dialog
    if (showRenameDialog) {
        var titleDraft by remember(project.title) { mutableStateOf(project.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Edit Project Title") },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameTitle(titleDraft)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Hybrid Background Remover Modal (Auto ML Kit + Manual Refine Precision)
    state.cutoutWorkState?.let { cutoutWork ->
        HybridBackgroundRemoverModal(
            workState = cutoutWork,
            segmentationEngine = segmentationEngine,
            onUpdateAutoParams = onUpdateAutoCutout,
            onApplyMask = onApplyCutoutMask,
            onDisableCutout = onDisableCutout,
            onDismiss = onDismissCutout
        )
    }

    // Freehand Draw Studio Modal
    if (showFreehandDrawModal) {
        FreehandDrawModal(
            timeline = project.timeline,
            playheadMs = state.playheadMs,
            compositor = compositor,
            onCommitDrawing = onAddDrawOverlayClip,
            onDismiss = { showFreehandDrawModal = false }
        )
    }

    // All Zuvio Cut tools are 100% unlocked locally — no Pro paywall popup.

    // AI TTS Studio Modal (On-Device Android TextToSpeech -> Real Playable WAV + Waveform)
    if (state.isAiTtsStudioOpen) {
        AiTtsStudioModal(
            isGenerating = state.isGeneratingAiProAsset,
            onGenerateTts = onGenerateAiTts,
            onDismiss = onCloseAiTtsStudio
        )
    }

    // AI Talking Avatar Studio Modal (Lip-Sync Animated Presenter Overlay + Paired Voice)
    if (state.isAiAvatarStudioOpen) {
        AiAvatarStudioModal(
            isGenerating = state.isGeneratingAiProAsset,
            onGenerateAvatar = onGenerateAiAvatar,
            onDismiss = onCloseAiAvatarStudio
        )
    }

    // Beats Marker Studio Modal (Waveform + 0.5x/1x Speed + Red Flag Beat Stamper)
    if (state.isBeatsModeOpen) {
        val beatsClip = state.selectedClip
            ?: project.timeline.tracks.firstOrNull { it.type == TrackType.AUDIO && it.clips.isNotEmpty() }?.clips?.firstOrNull()
            ?: project.timeline.tracks.flatMap { it.clips }.firstOrNull()
        if (beatsClip != null) {
            BeatsMarkerStudioModal(
                clip = beatsClip,
                playheadMs = state.playheadMs,
                isPlaying = state.isPlaying,
                playbackSpeed = state.beatsPlaybackSpeed,
                isDarkTheme = isDarkTheme,
                onTogglePlay = onTogglePlay,
                onSeek = onSeek,
                onSetPlaybackSpeed = onSetBeatsPlaybackSpeed,
                onStampBeat = onStampBeatMarker,
                onRemoveLastBeat = onRemoveLastBeatMarker,
                onClearAllBeats = onClearBeatMarkers,
                onDismiss = { onSetBeatsModeOpen(false) }
            )
        }
    }

    // 1, 2, 3 Ordered Multi-Media Selection Overlay with Floating Blue Checkmark (✓) for Timeline Insertion
    val pendingEditorUris = stagedOrderedUris
    if (pendingEditorUris != null) {
        val whereSubtitle = if (pendingPickerInsertAtEnd) {
            "Tap items in 1, 2, 3 order to append at track end"
        } else {
            "Tap items in 1, 2, 3 order to insert at playhead / middle slot"
        }
        OrderedMediaPickerOverlay(
            title = "Insert Media (1, 2, 3 Order)",
            subtitle = whereSubtitle,
            initialUris = pendingEditorUris,
            imagesOnly = false,
            onConfirmOrderedUris = { ordered ->
                val target = pendingMediaPickerTarget ?: TrackType.VIDEO
                val trackId = pendingPickerTrackId
                val startMs = pendingPickerStartMs
                val atEnd = pendingPickerInsertAtEnd
                stagedOrderedUris = null
                pendingMediaPickerTarget = null
                pendingPickerTrackId = null
                pendingPickerStartMs = null
                pendingPickerInsertAtEnd = false
                onAddOrderedMediaClips(ordered, target, trackId, null, startMs, atEnd)
            },
            onDismiss = {
                stagedOrderedUris = null
                pendingMediaPickerTarget = null
                pendingPickerTrackId = null
                pendingPickerStartMs = null
                pendingPickerInsertAtEnd = false
            }
        )
    }

    // Full-Screen Pro Export Settings Screen (Hardware H.264/AAC MP4 + Audio-Only M4A/WAV + Break Batch Parts)
    if (shouldShowExportModal) {
        ExportVideoModal(
            projectTitle = project.title,
            timeline = project.timeline,
            compositor = compositor,
            playheadMs = state.playheadMs,
            aspectRatioLabel = project.timeline.aspectRatio.label,
            durationMs = project.timeline.totalDurationMs,
            exportSegments = project.timeline.computeExportSegments(),
            exportState = state.exportState,
            onStartExport = { config, segments ->
                isExportMinimized = false
                onStartExport(config, segments)
            },
            onCancelExport = {
                showExportDialog = false
                isExportMinimized = false
                onCancelOrDismissExport()
            },
            onDismiss = {
                showExportDialog = false
                if (state.exportState is ExportUiState.Exporting) {
                    isExportMinimized = true
                } else {
                    isExportMinimized = false
                    onCancelOrDismissExport()
                }
            }
        )
    }

    if (showChooseCoverModal) {
        ChooseCoverModal(
            timeline = project.timeline,
            initialThumbnailPath = project.thumbnailPath,
            compositor = compositor,
            onSaveCover = { bmp ->
                onSaveCustomCover(bmp) {
                    showChooseCoverModal = false
                }
            },
            onResetCover = {
                onResetCover {}
            },
            onDismiss = { showChooseCoverModal = false }
        )
    }
}

@Composable
private fun EditorTopBar(
    title: String,
    aspectRatio: AspectRatioPreset,
    isDarkTheme: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onTitleClick: () -> Unit,
    onSelectAspectRatio: (AspectRatioPreset) -> Unit,
    onToggleTheme: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onExportClick: () -> Unit
) {
    var aspectMenuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(42.dp)
                    .testTag("editor_back_home")
            ) {
                Icon(
                    imageVector = StudioIcons.ArrowLeft,
                    contentDescription = stringResource(R.string.cd_back_home),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Editable Project Title
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onTitleClick)
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("editor_project_title")
            )

            // Aspect Ratio Selector Dropdown
            Box {
                Surface(
                    onClick = { aspectMenuOpen = true },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("editor_aspect_ratio_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = StudioIcons.Ratio,
                            contentDescription = "Aspect Ratio",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = aspectRatio.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                DropdownMenu(
                    expanded = aspectMenuOpen,
                    onDismissRequest = { aspectMenuOpen = false }
                ) {
                    AspectRatioPreset.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = preset.label,
                                    fontWeight = if (preset == aspectRatio) FontWeight.Bold else FontWeight.Normal,
                                    color = if (preset == aspectRatio) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                onSelectAspectRatio(preset)
                                aspectMenuOpen = false
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("editor_undo_button")
            ) {
                Icon(
                    imageVector = StudioIcons.Undo2,
                    contentDescription = stringResource(R.string.cd_undo),
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("editor_redo_button")
            ) {
                Icon(
                    imageVector = StudioIcons.Redo2,
                    contentDescription = stringResource(R.string.cd_redo),
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("editor_theme_toggle")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) StudioIcons.Sun else StudioIcons.Moon,
                    contentDescription = stringResource(R.string.cd_toggle_theme),
                    tint = if (isDarkTheme) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Button(
                onClick = onExportClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("editor_export_button")
            ) {
                Icon(StudioIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_export), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
