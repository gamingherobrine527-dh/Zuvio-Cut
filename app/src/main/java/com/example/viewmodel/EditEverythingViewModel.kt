package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.CachedAssetEntity
import com.example.data.CaptionTemplateCatalog
import com.example.data.CaptionTemplatePreset
import com.example.data.BundledVideoEffectsRegistry
import com.example.data.CustomCdnPack
import com.example.data.FilterPreset
import com.example.data.FilterPresetCatalog
import com.example.data.MasterEffectsStarterCatalog
import com.example.data.MediaAssetStore
import com.example.model.MasterEffectItem
import com.example.model.MasterTransitionItem
import com.example.data.ProjectRepository
import com.example.data.RemoteAssetItem
import com.example.data.RemoteAssetRepository
import com.example.data.RemoteLoadResult
import com.example.data.SavedAudioEntity
import com.example.data.SubtitleCue
import com.example.data.SubtitleParser
import com.example.data.TemplatePrefEntity
import com.example.data.UserPreferencesRepository
import com.example.data.VideoTemplateCatalog
import com.example.data.VideoTemplatePreset
import com.example.engine.AudioAuditionPlayer
import com.example.engine.AudioPreviewEngine
import com.example.engine.ConfidenceMaskData
import com.example.engine.ExportResolution
import com.example.engine.ExportResult
import com.example.engine.ExportSettingsConfig
import com.example.engine.FrameCompositor
import com.example.engine.OnDeviceTtsEngine
import com.example.engine.SegmentationEngine
import com.example.engine.TtsVoicePreset
import com.example.engine.VideoAudioExtractor
import com.example.engine.VideoExporter
import com.example.engine.VoiceRecorderController
import com.example.model.AccountMode
import com.example.model.AnimatedFrameConfig
import com.example.model.AnimatedFrameStyle
import com.example.model.AnimatedStickerType
import com.example.model.ApiKeySettings
import com.example.model.AspectRatioPreset
import com.example.model.AudioStemRole
import com.example.model.AvatarOverlayConfig
import com.example.model.AvatarPersonaStyle
import com.example.model.BlendModeOption
import com.example.model.CameraTrackConfig
import com.example.model.CanvasBackgroundConfig
import com.example.model.ClipAnimationConfig
import com.example.model.ClipCropConfig
import com.example.model.ClipFadeConfig
import com.example.model.ClipMaskConfig
import com.example.model.ClipMaskShape
import com.example.model.ClipTransform
import com.example.model.VideoSvgElementConfig
import com.example.model.ClipTransitionConfig
import com.example.model.CollagePrintConfig
import com.example.model.ColorGradeConfig
import com.example.model.CutoutConfig
import com.example.model.DemoSceneId
import com.example.model.DrawOverlayConfig
import com.example.model.DrawStroke
import com.example.model.EasingCurveType
import com.example.model.LightEffectConfig
import com.example.model.MagnifierConfig
import com.example.model.MagnifierLensShape
import com.example.model.MediaSourceType
import com.example.model.MotionOverlayPreset
import com.example.model.ProFeatureGate
import com.example.model.ProjectFilter
import com.example.model.ProjectStatus
import com.example.model.ProjectTimeline
import com.example.model.Text3DPerspectiveConfig
import com.example.model.TextFontPreset
import com.example.model.TextOverlayConfig
import com.example.model.TimelineClip
import com.example.model.TimelineExportSegment
import com.example.model.TrackType
import com.example.model.UserProfile
import com.example.model.VideoProject
import com.example.model.VideoTransitionType
import com.example.model.clampOriginalAspectRatio
import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.StarterSpacesCatalog
import com.example.data.ZuvioLocalRepository
import com.example.engine.TemplateClonerEngine
import com.example.engine.ZuvioAiEngine
import com.example.model.AiLabUiState
import com.example.model.ClonedTemplateBlueprint
import com.example.model.ExtensionAiEndpoint
import com.example.model.FeedTemplateItem
import com.example.model.GeneratedAssetItem
import com.example.model.GeneratedAssetType
import com.example.model.JsonExtensionItem
import com.example.model.QuickToolAction
import com.example.model.SlotTrayRequest
import com.example.model.SpaceElementConfig
import com.example.model.SpaceLibraryItem
import com.example.model.TemplateCollectionItem
import com.example.model.TemplateSlotSpec
import com.example.model.TtsLanguageOption
import com.example.model.UserAiKeyConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: Float, val statusMessage: String) : ExportUiState
    data class Completed(val results: List<ExportResult>) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class CutoutWorkState(
    val clipId: String,
    val sourceBitmap: Bitmap,
    val confidenceData: ConfidenceMaskData?,
    val previewMaskBitmap: Bitmap?,
    val threshold: Float = 0.50f,
    val featherPx: Float = 4f,
    val isProcessing: Boolean = false
)

data class EditorUiState(
    val project: VideoProject? = null,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isFullscreenPreview: Boolean = false,
    val isAudioMixerExpanded: Boolean = false,
    val isBeatsModeOpen: Boolean = false,
    val beatsPlaybackSpeed: Float = 1.0f,
    val timelinePxPerSec: Float = 56f,
    val activeProGate: ProFeatureGate? = null,
    val isAiTtsStudioOpen: Boolean = false,
    val isAiAvatarStudioOpen: Boolean = false,
    val isGeneratingAiProAsset: Boolean = false,
    val isBeforeAfterEnabled: Boolean = false,
    val beforeAfterSplit: Float = 0.5f,
    val selectedClipId: String? = null,
    val activeTransitionClipId: String? = null,
    val isMultiSelectMode: Boolean = false,
    val multiSelectedClipIds: Set<String> = emptySet(),
    val activeCompoundClipId: String? = null,
    val is3DPerspectiveModeOpen: Boolean = false,
    val isCamera3DSheetOpen: Boolean = false,
    val isCollagePrintDrawerOpen: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val renderTick: Int = 0,
    val snackbarMessage: String? = null,
    val exportState: ExportUiState = ExportUiState.Idle,
    val cutoutWorkState: CutoutWorkState? = null
) {
    val activeCompoundClip: TimelineClip?
        get() = activeCompoundClipId?.let { cid ->
            project?.timeline?.tracks?.flatMap { it.clips }?.firstOrNull { it.id == cid }
        }

    val activeEditingTimeline: ProjectTimeline?
        get() {
            val base = project?.timeline ?: return null
            val comp = activeCompoundClip?.compoundData ?: return base
            return ProjectTimeline(
                aspectRatio = base.aspectRatio,
                originalAspectRatio = base.originalAspectRatio,
                tracks = comp.nestedTracks
            )
        }

    val selectedClip: TimelineClip?
        get() = activeEditingTimeline?.tracks?.flatMap { it.clips }?.firstOrNull { it.id == selectedClipId }

    val activeTransitionPair: Pair<TimelineClip, TimelineClip>?
        get() {
            val targetId = activeTransitionClipId ?: return null
            val tl = activeEditingTimeline ?: return null
            for (track in tl.tracks) {
                if (track.type != TrackType.VIDEO) continue
                val sorted = track.clips.sortedBy { it.startMs }
                val idx = sorted.indexOfFirst { it.id == targetId }
                if (idx > 0) {
                    return sorted[idx - 1] to sorted[idx]
                }
            }
            return null
        }
}

data class AssetsHubUiState(
    val remoteStickers: List<RemoteAssetItem> = emptyList(),
    val isLoadingStickers: Boolean = false,
    val stickerError: String? = null,
    val remoteOverlays: List<RemoteAssetItem> = emptyList(),
    val isLoadingOverlays: Boolean = false,
    val overlayError: String? = null,
    val remoteAudio: List<RemoteAssetItem> = emptyList(),
    val isLoadingAudio: Boolean = false,
    val audioError: String? = null,
    val customCdnPack: CustomCdnPack? = null,
    val isLoadingCdn: Boolean = false,
    val cdnError: String? = null,
    val downloadingAssetIds: Set<String> = emptySet(),
    val isExtractingAudio: Boolean = false,
    val isVoiceRecording: Boolean = false,
    val voiceRecordMs: Long = 0L,
    val voiceAmplitude: Float = 0.1f,
    val auditioningAudioId: String? = null
)

data class TemplateClonerUiState(
    val isOpen: Boolean = false,
    val initialUrl: String = "",
    val isAnalyzing: Boolean = false,
    val progress: Float = 0f,
    val statusText: String = "",
    val blueprint: ClonedTemplateBlueprint? = null,
    val errorMessage: String? = null,
    val highlightLocalBackup: Boolean = false
)

class EditEverythingViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    val assetStore = MediaAssetStore(application)
    private val projectRepository = ProjectRepository(database.projectDao(), assetStore)
    private val preferencesRepository = UserPreferencesRepository(application)
    private val remoteAssetRepository = RemoteAssetRepository(
        application,
        database.cachedAssetDao(),
        database.savedAudioDao()
    )
    private val voiceRecorder = VoiceRecorderController(application)
    private val auditionPlayer = AudioAuditionPlayer()

    val compositor = FrameCompositor(application)
    val segmentationEngine = SegmentationEngine()
    val captionTemplates: List<CaptionTemplatePreset> = CaptionTemplateCatalog.load(application)
    val videoTemplates: List<VideoTemplatePreset> = VideoTemplateCatalog.load(application)
    private val audioEngine = AudioPreviewEngine(viewModelScope)
    private val videoExporter = VideoExporter(application, compositor)
    private val ttsEngine = OnDeviceTtsEngine(application)
    private val zuvioLocalRepository = ZuvioLocalRepository(
        context = application,
        generatedAssetDao = database.generatedAssetDao(),
        jsonExtensionDao = database.jsonExtensionDao(),
        customTemplateDao = database.customTemplateDao(),
        savedCollectionDao = database.savedCollectionDao()
    )
    private val templateClonerEngine = TemplateClonerEngine(application)
    private var clonerJob: Job? = null
    private val zuvioAiEngine = ZuvioAiEngine(application)
    private val timelineJsonAdapter by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build().adapter(ProjectTimeline::class.java)
    }

    val userProfile: StateFlow<UserProfile> = preferencesRepository.userProfile.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserProfile()
    )

    val likedTemplateIds: StateFlow<Set<String>> = preferencesRepository.likedTemplateIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val apiKeySettings: StateFlow<ApiKeySettings> = preferencesRepository.apiKeySettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ApiKeySettings()
    )

    val userAiKeys: StateFlow<UserAiKeyConfig> = preferencesRepository.userAiKeyConfig.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserAiKeyConfig()
    )

    val cachedAssets: StateFlow<List<CachedAssetEntity>> = database.cachedAssetDao().observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedAudioList: StateFlow<List<SavedAudioEntity>> = database.savedAudioDao().observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val templatePrefs: StateFlow<Map<String, TemplatePrefEntity>> = database.templatePrefDao().observeAll()
        .combine(MutableStateFlow(Unit)) { list, _ -> list.associateBy { it.templateId } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    val generatedAssets: StateFlow<List<GeneratedAssetItem>> = zuvioLocalRepository.generatedAssets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val jsonExtensions: StateFlow<List<JsonExtensionItem>> = zuvioLocalRepository.jsonExtensions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedCollections: StateFlow<List<TemplateCollectionItem>> = zuvioLocalRepository.savedCollections.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeAiEndpoints: StateFlow<List<ExtensionAiEndpoint>> = jsonExtensions
        .map { exts -> exts.filter { it.isEnabled }.flatMap { it.aiEndpoints } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val spacesLibrary: StateFlow<List<SpaceLibraryItem>> = jsonExtensions
        .map { exts ->
            StarterSpacesCatalog.builtInSpaces + exts.filter { it.isEnabled }.flatMap { it.spaces }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StarterSpacesCatalog.builtInSpaces)

    val mergedTransitions: StateFlow<List<MasterTransitionItem>> = jsonExtensions
        .map { exts ->
            val fromPacks = exts.filter { it.isEnabled }.flatMap { it.transitions }
            val byId = LinkedHashMap<String, MasterTransitionItem>()
            val idByNormalizedName = HashMap<String, String>()
            val idByVisualKey = HashMap<String, String>()
            fun canonicalVisualKey(item: MasterTransitionItem): String {
                val n = item.name.trim().lowercase()
                return when (n) {
                    "dissolve", "cross fade", "cross-fade", "deep fade" -> "vis_dissolve"
                    "fade to black", "fade black", "black dip" -> "vis_fade_black"
                    "fade to white", "fade white" -> "vis_fade_white"
                    "linear wipe", "clean wipe" -> "vis_linear_wipe"
                    "push", "slide push" -> "vis_push"
                    "swing", "whip pan" -> "vis_whip_pan"
                    "glitch", "signal drop" -> "vis_glitch_tear"
                    "rgb split" -> "vis_rgb_split"
                    "spin", "spin in" -> "vis_spin"
                    "zoom", "snap zoom" -> "vis_zoom_in"
                    "iris", "shape wipe" -> "vis_shape_wipe"
                    else -> item.shaderEffectId?.let { "shader:$it" } ?: "name:$n"
                }
            }
            fun upsertDeduped(item: MasterTransitionItem) {
                val nameKey = item.name.trim().lowercase()
                val visKey = canonicalVisualKey(item)
                val existingByName = idByNormalizedName[nameKey]
                if (existingByName != null && existingByName != item.id) {
                    byId.remove(existingByName)
                }
                val existingByVis = idByVisualKey[visKey]
                if (existingByVis != null && existingByVis != item.id) {
                    // Built-in deduplicated shader transitions remain authoritative unless user pack explicitly overrides same ID
                    if (item.sourceExtensionName != null && byId[existingByVis]?.sourceExtensionName == null) {
                        return
                    }
                    byId.remove(existingByVis)
                }
                byId[item.id] = item
                idByNormalizedName[nameKey] = item.id
                idByVisualKey[visKey] = item.id
            }
            MasterEffectsStarterCatalog.builtInTransitions.forEach(::upsertDeduped)
            fromPacks.forEach(::upsertDeduped)
            byId.values.toList()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MasterEffectsStarterCatalog.builtInTransitions)

    private val initialBundledVideoEffects: List<MasterEffectItem> by lazy {
        BundledVideoEffectsRegistry.mergedBuiltInVideoEffects(
            context = getApplication(),
            legacyBuiltIns = MasterEffectsStarterCatalog.builtInVideoEffects
        )
    }

    val mergedVideoEffects: StateFlow<List<MasterEffectItem>> = jsonExtensions
        .map { exts ->
            val fromPacks = exts.filter { it.isEnabled }.flatMap { it.videoEffects }
            val base = initialBundledVideoEffects
            if (fromPacks.isEmpty()) {
                base
            } else {
                val seenIds = base.mapTo(HashSet()) { it.id.trim().lowercase() }
                val seenNames = base.mapTo(HashSet()) { BundledVideoEffectsRegistry.normalizeName(it.name) }
                val merged = ArrayList<MasterEffectItem>(base.size + fromPacks.size)
                merged.addAll(base)
                for (item in fromPacks) {
                    val idKey = item.id.trim().lowercase()
                    val nameKey = BundledVideoEffectsRegistry.normalizeName(item.name)
                    if (idKey.isEmpty() || nameKey.isEmpty()) continue
                    if (idKey in seenIds || nameKey in seenNames) continue
                    seenIds.add(idKey)
                    seenNames.add(nameKey)
                    merged.add(item)
                }
                merged
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialBundledVideoEffects)

    val mergedBodyEffects: StateFlow<List<MasterEffectItem>> = jsonExtensions
        .map { exts ->
            val fromPacks = exts.filter { it.isEnabled }.flatMap { it.bodyEffects }
            MasterEffectsStarterCatalog.builtInBodyEffects + fromPacks
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MasterEffectsStarterCatalog.builtInBodyEffects)

    val mergedPhotoEffects: StateFlow<List<MasterEffectItem>> = jsonExtensions
        .map { exts ->
            val fromPacks = exts.filter { it.isEnabled }.flatMap { it.photoEffects }
            MasterEffectsStarterCatalog.builtInPhotoEffects + fromPacks
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MasterEffectsStarterCatalog.builtInPhotoEffects)

    val mergedAiEffects: StateFlow<List<MasterEffectItem>> = jsonExtensions
        .map { exts ->
            val fromPacks = exts.filter { it.isEnabled }.flatMap { it.aiEffects }
            MasterEffectsStarterCatalog.builtInAiEffects + fromPacks
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MasterEffectsStarterCatalog.builtInAiEffects)

    val mergedCaptionTemplates: StateFlow<List<CaptionTemplatePreset>> = jsonExtensions
        .map { exts ->
            val fromPacks = exts.filter { it.isEnabled }.flatMap { ext ->
                ext.captions.map { cap ->
                    fun argbHex(v: Long): String = String.format("#%08X", v.toInt())
                    CaptionTemplatePreset(
                        id = cap.id,
                        name = cap.name,
                        category = cap.category,
                        fontPreset = cap.fontPreset.name,
                        fontSizeSp = cap.fontSizeSp,
                        textColorHex = argbHex(cap.textColorHex),
                        strokeColorHex = argbHex(cap.strokeColorHex),
                        strokeWidthPx = cap.strokeWidthPx,
                        backgroundColorHex = argbHex(cap.backgroundColorHex),
                        glowColorHex = argbHex(cap.glowColorHex),
                        glowRadiusPx = if (cap.glowColorHex != 0x00000000L) 12f else 0f,
                        extrude3dDepthPx = 0f,
                        extrude3dColorHex = "#00000000",
                        letterSpacingEm = 0f,
                        shadowEnabled = cap.shadowEnabled,
                        karaokeEnabled = cap.karaokeEnabled,
                        karaokeHighlightHex = argbHex(cap.highlightColorHex),
                        karaokeTextHex = argbHex(cap.textColorHex),
                        fadeInMs = cap.fadeInMs,
                        fadeOutMs = cap.fadeOutMs,
                        textAnimStyle = cap.textAnimStyle.name,
                        language = cap.language,
                        activeWordStyle = cap.activeWordStyle.key,
                        previewUrl = cap.previewUrl,
                        sampleText = cap.textSample,
                        sourceExtensionName = cap.extensionName,
                        v1Spec = cap.v1Spec
                    )
                }
            }
            val merged = LinkedHashMap<String, CaptionTemplatePreset>()
            captionTemplates.forEach { merged[it.id] = it }
            fromPacks.forEach { merged[it.id] = it }
            merged.values.toList()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), captionTemplates)

    val feedTemplates: StateFlow<List<FeedTemplateItem>> = zuvioLocalRepository.customTemplates
        .map { customList ->
            val builtInFeed = videoTemplates.mapIndexed { index, preset ->
                val handles = listOf("@zuvio_studio", "@beat_lab", "@reel_craft", "@motion_cut", "@chroma_fx")
                val creators = listOf("Zuvio Studio", "Beat Lab", "Reel Craft", "Motion Cut", "Chroma FX")
                FeedTemplateItem(
                    id = preset.id,
                    title = preset.name,
                    creatorHandle = handles[index % handles.size],
                    creatorName = creators[index % creators.size],
                    tags = listOf(
                        "#${preset.category.replace(" ", "")}",
                        "#ZuvioCut",
                        "#BeatSync"
                    ),
                    durationMs = preset.durationMs,
                    clipCount = preset.clipCount.coerceAtLeast(1),
                    aspectRatio = preset.aspectRatio,
                    baseLikesCount = 180 + (index * 73),
                    isUserUploaded = false,
                    preset = preset,
                    customTimelineJson = null
                )
            }
            customList + builtInFeed
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _aiLabState = MutableStateFlow<AiLabUiState>(AiLabUiState.Idle)
    val aiLabState: StateFlow<AiLabUiState> = _aiLabState.asStateFlow()

    private val _clonerState = MutableStateFlow(TemplateClonerUiState())
    val clonerState: StateFlow<TemplateClonerUiState> = _clonerState.asStateFlow()

    private val _slotTrayRequest = MutableStateFlow<SlotTrayRequest?>(null)
    val slotTrayRequest: StateFlow<SlotTrayRequest?> = _slotTrayRequest.asStateFlow()

    private val _pendingQuickTool = MutableStateFlow<Pair<QuickToolAction, Int>?>(null)
    val pendingQuickTool: StateFlow<Pair<QuickToolAction, Int>?> = _pendingQuickTool.asStateFlow()

    private val _assetsHubState = MutableStateFlow(AssetsHubUiState())
    val assetsHubState: StateFlow<AssetsHubUiState> = _assetsHubState.asStateFlow()

    private val _selectedFilter = MutableStateFlow(ProjectFilter.ALL)
    val selectedFilter: StateFlow<ProjectFilter> = _selectedFilter.asStateFlow()

    val allProjects: StateFlow<List<VideoProject>> = projectRepository.projects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val filteredProjects: StateFlow<List<VideoProject>> = combine(allProjects, _selectedFilter) { list, filter ->
        when (filter) {
            ProjectFilter.ALL -> list
            ProjectFilter.VIDEO -> list.filter { !it.timeline.isPhotoProject }
            ProjectFilter.PHOTO -> list.filter { it.timeline.isPhotoProject }
            ProjectFilter.DRAFTS -> list.filter { it.status == com.example.model.ProjectStatus.DRAFT }
            ProjectFilter.COMPLETED -> list.filter { it.status == com.example.model.ProjectStatus.COMPLETED }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val undoStack = ArrayDeque<ProjectTimeline>()
    private val redoStack = ArrayDeque<ProjectTimeline>()
    private var trimUndoSnapshot: ProjectTimeline? = null
    private var playbackJob: Job? = null
    private var autoPreviewEndMs: Long? = null
    private var isAutoPreviewMuted: Boolean = false
    @Volatile
    private var playbackAnchorWallNanos: Long = 0L
    @Volatile
    private var playbackAnchorPlayheadMs: Long = 0L
    private var exportJob: Job? = null
    private var voiceTimerJob: Job? = null
    private var aiGenJob: Job? = null

    init {
        compositor.setOnVideoFrameReadyListener {
            _editorState.update { it.copy(renderTick = it.renderTick + 1) }
        }
        compositor.setOnNoHumanDetectedListener { message ->
            _editorState.update { it.copy(snackbarMessage = message) }
        }
        viewModelScope.launch {
            projectRepository.ensureStarterProjectIfEmpty()
            zuvioLocalRepository.ensureDefaultCollections()
            zuvioLocalRepository.purgeBloatedTransitionPacks()
        }
    }

    // ---- Branding, Theme & Profile ----

    fun toggleTheme() {
        val next = !userProfile.value.isDarkTheme
        viewModelScope.launch { preferencesRepository.toggleTheme(next) }
    }

    fun setBackgroundTexture(texture: com.example.model.AppBackgroundTexture) {
        viewModelScope.launch {
            preferencesRepository.setBackgroundTexture(texture.id)
        }
    }

    fun setBackgroundGrayscale(grayscale: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBackgroundGrayscale(grayscale)
        }
    }

    fun setCustomAppLogo(uri: Uri) {
        viewModelScope.launch {
            val imported = assetStore.importUriToLocalStorage(uri, forcedPrefix = "app_logo")
            if (imported != null) {
                preferencesRepository.setCustomLogoPath(imported.localPath)
                showMessage("Custom app logo updated!")
            }
        }
    }

    fun resetCustomAppLogo() {
        viewModelScope.launch {
            preferencesRepository.setCustomLogoPath(null)
            showMessage("Default logo restored")
        }
    }

    fun updateProfile(displayName: String, bio: String, avatarBadgeId: Int) {
        viewModelScope.launch {
            preferencesRepository.updateProfile(displayName, bio, avatarBadgeId)
            showMessage("Creator profile updated")
        }
    }

    fun equipProfileFrame(style: AnimatedFrameStyle?, colorIndex: Int = 0) {
        viewModelScope.launch {
            preferencesRepository.equipProfileFrame(style, colorIndex)
            showMessage(if (style != null) "Equipped \"${style.label}\" profile frame!" else "Removed profile frame")
        }
    }

    fun toggleFavoriteFrame(frameId: String) {
        viewModelScope.launch {
            preferencesRepository.toggleFavoriteFrame(frameId)
        }
    }

    fun toggleFavoriteCaptionTemplate(templateId: String) {
        viewModelScope.launch {
            preferencesRepository.toggleFavoriteCaptionTemplate(templateId)
        }
    }

    fun setAvatarPhoto(uri: Uri) {
        viewModelScope.launch {
            val imported = assetStore.importUriToLocalStorage(uri, forcedPrefix = "avatar")
            if (imported != null) {
                preferencesRepository.setAvatarPhotoPath(imported.localPath)
                showMessage("Profile avatar updated locally")
            }
        }
    }

    fun showToast(message: String) {
        showMessage(message)
    }

    fun saveApiKeySettings(
        giphyKey: String,
        pexelsKey: String,
        pixabayKey: String,
        freesoundKey: String
    ) {
        viewModelScope.launch {
            preferencesRepository.saveApiKeySettings(giphyKey, pexelsKey, pixabayKey, freesoundKey)
            showMessage("API key settings saved locally")
        }
    }

    // ---- Dashboard Project Operations ----

    fun setFilter(filter: ProjectFilter) {
        _selectedFilter.value = filter
    }

    fun createNewProject(
        useDemoContent: Boolean,
        customTitle: String? = null,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val cleanTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
            val project = if (useDemoContent) {
                projectRepository.createDemoProject(cleanTitle ?: "Feature Tour: Zuvio Cut")
            } else {
                val resolvedTitle = cleanTitle ?: projectRepository.getNextUntitledTitle()
                projectRepository.createEmptyProject(resolvedTitle)
            }
            val withThumb = generateAndAttachThumbnail(project)
            projectRepository.saveProject(withThumb)
            openProject(withThumb.id)
            onCreated(withThumb.id)
        }
    }

    fun createProjectFromMedia(uri: Uri, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val imported = assetStore.importUriToLocalStorage(uri, forcedPrefix = "vid")
            val resolvedTitle = projectRepository.getNextUntitledTitle()
            val base = projectRepository.createEmptyProject(resolvedTitle)
            val nextTimeline = if (imported != null) {
                val ratio = if (imported.height > 0) imported.width.toFloat() / imported.height else 9f / 16f
                val clip = TimelineClip(
                    id = "clip_${UUID.randomUUID().toString().take(8)}",
                    title = imported.displayName,
                    sourceType = if (imported.isVideo) MediaSourceType.DEVICE_VIDEO else MediaSourceType.DEVICE_IMAGE,
                    mediaPath = imported.localPath,
                    startMs = 0L,
                    durationMs = imported.durationMs,
                    sourceDurationMs = imported.durationMs
                )
                TimelineReducer.addClipToTrack(
                    base.timeline.copy(
                        aspectRatio = AspectRatioPreset.ORIGINAL,
                        originalAspectRatio = clampOriginalAspectRatio(ratio)
                    ),
                    TrackType.VIDEO,
                    clip
                )
            } else base.timeline
            val saved = generateAndAttachThumbnail(base.copy(timeline = nextTimeline))
            projectRepository.saveProject(saved)
            openProject(saved.id)
            onCreated(saved.id)
        }
    }

    /**
     * Creates a new Video or Photo project importing multiple selected files in their exact 1 -> 2 -> 3 tap order.
     */
    fun createProjectFromMediaList(
        uris: List<Uri>,
        isPhotoProject: Boolean,
        customTitle: String? = null,
        onCreated: (String) -> Unit
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val prefix = if (isPhotoProject) "photo" else "vid"
            val importedList = uris.mapNotNull { uri ->
                assetStore.importUriToLocalStorage(uri, forcedPrefix = prefix)
            }
            val resolvedTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
                ?: if (isPhotoProject) {
                    "Photo Edit ${(allProjects.value.size + 1)}"
                } else {
                    projectRepository.getNextUntitledTitle()
                }
            val base = projectRepository.createEmptyProject(resolvedTitle)
            val nextTimeline = if (importedList.isNotEmpty()) {
                val first = importedList.first()
                val ratio = if (first.height > 0) first.width.toFloat() / first.height else if (isPhotoProject) 4f / 5f else 9f / 16f
                val orderedClips = importedList.map { imported ->
                    val clipDur = if (!imported.isVideo) 5000L else imported.durationMs
                    TimelineClip(
                        id = "clip_${UUID.randomUUID().toString().take(8)}",
                        title = imported.displayName,
                        sourceType = if (imported.isVideo) MediaSourceType.DEVICE_VIDEO else MediaSourceType.DEVICE_IMAGE,
                        mediaPath = imported.localPath,
                        startMs = 0L,
                        durationMs = clipDur,
                        sourceDurationMs = clipDur
                    )
                }
                val seedTimeline = base.timeline.copy(
                    aspectRatio = AspectRatioPreset.ORIGINAL,
                    originalAspectRatio = clampOriginalAspectRatio(ratio),
                    isPhotoProject = isPhotoProject && importedList.none { it.isVideo }
                )
                TimelineReducer.insertOrderedClipsAtPosition(
                    timeline = seedTimeline,
                    trackType = TrackType.VIDEO,
                    orderedClips = orderedClips,
                    insertAtMs = 0L,
                    insertAtEnd = true
                ).first
            } else {
                base.timeline.copy(
                    aspectRatio = if (isPhotoProject) AspectRatioPreset.RATIO_4_5 else base.timeline.aspectRatio,
                    isPhotoProject = isPhotoProject
                )
            }
            val project = base.copy(
                aspectRatio = nextTimeline.aspectRatio,
                durationMs = nextTimeline.totalDurationMs,
                timeline = nextTimeline
            )
            val saved = generateAndAttachThumbnail(project)
            projectRepository.saveProject(saved)
            openProject(saved.id)
            onCreated(saved.id)
        }
    }

    /**
     * Creates a new Video project straight from the in-app Gallery & Stock Materials picker.
     * - Automatically assigns sequential "Untitled", "Untitled 1", "Untitled 2", ...
     * - Imports gallery URIs and generates crisp PNG mattes (solid or bordered) in exact 1 -> 2 -> 3 order.
     * - Assigns 5.0s default duration for photos and solid mattes.
     * - Navigates straight to the editor with zero confirmation step.
     */
    fun createProjectFromCreationItems(
        items: List<com.example.model.NewVideoCreationItem>,
        onCreated: (String) -> Unit
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val resolvedTitle = projectRepository.getNextUntitledTitle()
            val importedList = items.mapNotNull { item ->
                when (item) {
                    is com.example.model.NewVideoCreationItem.GalleryMedia -> {
                        assetStore.importUriToLocalStorage(item.uri, forcedPrefix = "vid")
                    }
                    is com.example.model.NewVideoCreationItem.StockMatte -> {
                        assetStore.createSolidMatteImage(
                            fillColorArgb = item.fillColorArgb,
                            hasBorder = item.hasBorder,
                            borderColorArgb = item.borderColorArgb,
                            borderWidthFraction = item.borderWidthFraction,
                            displayName = item.displayName,
                            durationMs = item.durationMs
                        )
                    }
                }
            }
            val base = projectRepository.createEmptyProject(resolvedTitle)
            val nextTimeline = if (importedList.isNotEmpty()) {
                val firstReal = importedList.firstOrNull { it.isVideo } ?: importedList.first()
                val ratio = if (firstReal.height > 0) firstReal.width.toFloat() / firstReal.height else 9f / 16f
                val orderedClips = importedList.map { imported ->
                    val clipDur = if (!imported.isVideo) 5000L else imported.durationMs.coerceAtLeast(300L)
                    TimelineClip(
                        id = "clip_${UUID.randomUUID().toString().take(8)}",
                        title = imported.displayName,
                        sourceType = if (imported.isVideo) MediaSourceType.DEVICE_VIDEO else MediaSourceType.DEVICE_IMAGE,
                        mediaPath = imported.localPath,
                        startMs = 0L,
                        durationMs = clipDur,
                        sourceDurationMs = clipDur
                    )
                }
                val seedTimeline = base.timeline.copy(
                    aspectRatio = AspectRatioPreset.ORIGINAL,
                    originalAspectRatio = clampOriginalAspectRatio(ratio),
                    isPhotoProject = false
                )
                TimelineReducer.insertOrderedClipsAtPosition(
                    timeline = seedTimeline,
                    trackType = TrackType.VIDEO,
                    orderedClips = orderedClips,
                    insertAtMs = 0L,
                    insertAtEnd = true
                ).first
            } else {
                base.timeline
            }
            val project = base.copy(
                aspectRatio = nextTimeline.aspectRatio,
                durationMs = nextTimeline.totalDurationMs,
                timeline = nextTimeline
            )
            val saved = generateAndAttachThumbnail(project)
            projectRepository.saveProject(saved)
            openProject(saved.id)
            onCreated(saved.id)
        }
    }

    fun renameProject(id: String, newTitle: String) {
        viewModelScope.launch {
            projectRepository.renameProject(id, newTitle)
            if (_editorState.value.project?.id == id) {
                _editorState.update { state ->
                    state.copy(project = state.project?.copy(title = newTitle.trim().ifBlank { "Untitled Project" }))
                }
            }
        }
    }

    fun toggleProjectStatus(id: String) {
        viewModelScope.launch { projectRepository.toggleProjectStatus(id) }
    }

    fun duplicateProject(id: String) {
        viewModelScope.launch { projectRepository.duplicateProject(id) }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch { projectRepository.deleteProject(id) }
    }

    // ---- Editor Lifecycle & Playback ----

    fun openProject(projectId: String) {
        stopPlayback()
        undoStack.clear()
        redoStack.clear()
        viewModelScope.launch {
            val loadedRaw = projectRepository.getProject(projectId) ?: return@launch
            val now = System.currentTimeMillis()
            val probedOriginalRatio = if (loadedRaw.timeline.aspectRatio == AspectRatioPreset.ORIGINAL) {
                resolveOriginalAspectRatio(loadedRaw.timeline)
            } else {
                null
            }
            val loadedTimeline = loadedRaw.timeline.copy(
                originalAspectRatio = probedOriginalRatio ?: clampOriginalAspectRatio(loadedRaw.timeline.originalAspectRatio),
                tracks = TimelineReducer.normalizeSubLaneLabels(loadedRaw.timeline.tracks)
            )
            val loaded = loadedRaw.copy(
                lastOpenedAt = now,
                timeline = loadedTimeline
            )
            projectRepository.markProjectOpened(projectId)
            if (probedOriginalRatio != null &&
                kotlin.math.abs(probedOriginalRatio - loadedRaw.timeline.originalAspectRatio) > 0.005f
            ) {
                projectRepository.saveProject(loaded, touchLastOpened = true)
            }
            val defaultClip = loaded.timeline.tracks.flatMap { it.clips }.firstOrNull()?.id
            val initialPlayhead = 250L.coerceAtMost((loaded.timeline.totalDurationMs / 2L).coerceAtLeast(0L))
            _editorState.value = EditorUiState(
                project = loaded,
                playheadMs = initialPlayhead,
                selectedClipId = defaultClip,
                isAudioMixerExpanded = false
            )
            val videoClips = loaded.timeline.tracks
                .flatMap { it.clips }
                .filter { it.sourceType == MediaSourceType.DEVICE_VIDEO && !it.mediaPath.isNullOrBlank() }
            compositor.videoPool.retainOnlyPaths(videoClips.mapNotNull { it.mediaPath }.toSet())
            videoClips.forEach { clip ->
                val localMs = ((initialPlayhead - clip.startMs).coerceAtLeast(0L) * clip.speed).toLong() + clip.sourceTrimStartMs
                compositor.primeVideo(clip.mediaPath, localMs.coerceAtLeast(clip.sourceTrimStartMs))
            }
        }
    }

    fun closeEditorAndSave() {
        stopPlayback()
        val current = _editorState.value.project ?: return
        viewModelScope.launch {
            val withThumb = generateAndAttachThumbnail(current)
            projectRepository.saveProject(withThumb, touchLastOpened = false)
        }
    }

    fun togglePlayback() {
        val current = _editorState.value
        if (current.isPlaying) {
            stopPlayback()
        } else {
            val project = current.project ?: return
            val total = project.timeline.totalDurationMs.coerceAtLeast(100L)
            val startFrom = if (current.playheadMs >= total - 50L) 0L else current.playheadMs
            val initialRate = if (current.isBeatsModeOpen) {
                current.beatsPlaybackSpeed.coerceIn(0.5f, 1.0f)
            } else {
                1.0f
            }
            autoPreviewEndMs = null
            isAutoPreviewMuted = false
            playbackAnchorPlayheadMs = startFrom
            playbackAnchorWallNanos = SystemClock.elapsedRealtimeNanos()
            // Start lock-free monotonic clock read directly in Canvas draw phase at native display FPS
            compositor.playbackClock.start(startFrom, total, initialRate)
            _editorState.update { it.copy(isPlaying = true, playheadMs = startFrom) }
            audioEngine.syncPlayback(true, project.timeline, startFrom)
            playbackJob?.cancel()
            playbackJob = viewModelScope.launch {
                var activeRate = initialRate
                while (isActive && _editorState.value.isPlaying) {
                    val st = _editorState.value
                    val timeline = st.project?.timeline ?: break
                    val totalDur = timeline.totalDurationMs.coerceAtLeast(100L)
                    val targetRate = if (st.isBeatsModeOpen) {
                        st.beatsPlaybackSpeed.coerceIn(0.5f, 1.0f)
                    } else {
                        1.0f
                    }
                    val nowNanos = SystemClock.elapsedRealtimeNanos()
                    if (targetRate != activeRate) {
                        val elapsedBeforeMs = ((nowNanos - playbackAnchorWallNanos) / 1_000_000.0 * activeRate).toLong()
                        playbackAnchorPlayheadMs = (playbackAnchorPlayheadMs + elapsedBeforeMs).coerceAtLeast(0L)
                        playbackAnchorWallNanos = nowNanos
                        activeRate = targetRate
                        compositor.playbackClock.updateRate(targetRate, totalDur)
                    }
                    val nextMs = compositor.playbackClock.currentTimeMs(playbackAnchorPlayheadMs)
                    if (nextMs >= totalDur) {
                        compositor.playbackClock.stop(0L)
                        _editorState.update { it.copy(playheadMs = 0L, isPlaying = false) }
                        audioEngine.stopAll()
                        compositor.videoPool.pauseAll()
                        break
                    } else {
                        // Smooth frame-synced clock update so the fixed-center auto-scrolling timeline glides smoothly
                        _editorState.update { it.copy(playheadMs = nextMs) }
                        if (!isAutoPreviewMuted) {
                            audioEngine.syncPlayback(true, timeline, nextMs)
                        }
                    }
                    delay(16L)
                }
            }
        }
    }

    /**
     * Automatically plays a muted (zero-audio) preview window from [startMs] across [durationMs],
     * then stops and pauses cleanly right when the effect or transition ends.
     */
    fun playMutedWindowPreview(startMs: Long, durationMs: Long) {
        val project = _editorState.value.project ?: return
        val activeTl = _editorState.value.activeEditingTimeline ?: project.timeline
        val total = activeTl.totalDurationMs.coerceAtLeast(100L)
        val clampedStart = startMs.coerceIn(0L, (total - 50L).coerceAtLeast(0L))
        val clampedDur = durationMs.coerceIn(300L, 1760L)
        val endMs = (clampedStart + clampedDur).coerceAtMost(total)

        playbackJob?.cancel()
        audioEngine.stopAll()
        autoPreviewEndMs = endMs
        isAutoPreviewMuted = true
        playbackAnchorPlayheadMs = clampedStart
        playbackAnchorWallNanos = SystemClock.elapsedRealtimeNanos()
        compositor.playbackClock.start(clampedStart, endMs.coerceAtLeast(clampedStart + 100L), 1.0f)
        _editorState.update { it.copy(isPlaying = true, playheadMs = clampedStart) }

        playbackJob = viewModelScope.launch {
            while (isActive && _editorState.value.isPlaying && isAutoPreviewMuted) {
                val targetEnd = autoPreviewEndMs ?: break
                val nextMs = compositor.playbackClock.currentTimeMs(playbackAnchorPlayheadMs)
                if (nextMs >= targetEnd) {
                    compositor.playbackClock.stop(targetEnd)
                    audioEngine.stopAll()
                    compositor.videoPool.pauseAll()
                    autoPreviewEndMs = null
                    isAutoPreviewMuted = false
                    _editorState.update { it.copy(isPlaying = false, playheadMs = targetEnd) }
                    break
                } else {
                    _editorState.update { it.copy(playheadMs = nextMs) }
                }
                delay(24L)
            }
        }
    }

    fun stopPlayback() {
        val exactStoppedMs = compositor.playbackClock.currentTimeMs(_editorState.value.playheadMs)
        autoPreviewEndMs = null
        isAutoPreviewMuted = false
        compositor.playbackClock.stop(exactStoppedMs)
        playbackJob?.cancel()
        playbackJob = null
        audioEngine.stopAll()
        compositor.videoPool.pauseAll()
        _editorState.update { it.copy(isPlaying = false, playheadMs = exactStoppedMs) }
    }

    fun seekTo(ms: Long) {
        val total = _editorState.value.project?.timeline?.totalDurationMs ?: 8000L
        val clamped = ms.coerceIn(0L, total)
        autoPreviewEndMs = null
        isAutoPreviewMuted = false
        // Re-anchor real-time playback clock immediately on manual scrub
        playbackAnchorPlayheadMs = clamped
        playbackAnchorWallNanos = SystemClock.elapsedRealtimeNanos()
        compositor.playbackClock.seek(clamped, total)
        _editorState.update { it.copy(playheadMs = clamped) }
        val st = _editorState.value
        if (st.isPlaying && st.project != null) {
            audioEngine.syncPlayback(true, st.project.timeline, clamped)
        }
    }

    fun toggleFullscreenPreview() {
        _editorState.update { it.copy(isFullscreenPreview = !it.isFullscreenPreview) }
    }

    fun toggleBeforeAfter() {
        _editorState.update { it.copy(isBeforeAfterEnabled = !it.isBeforeAfterEnabled) }
    }

    fun setBeforeAfterSplit(ratio: Float) {
        _editorState.update { it.copy(beforeAfterSplit = ratio.coerceIn(0.05f, 0.95f)) }
    }

    fun selectClip(clipId: String?) {
        val currentState = _editorState.value
        val activeTl = currentState.activeEditingTimeline
        val tappedClip = clipId?.let { id ->
            activeTl?.tracks?.flatMap { it.clips }?.firstOrNull { it.id == id }
        }
        val nextPlayhead = if (tappedClip != null) {
            val fadeLeadMs = tappedClip.textConfig?.fadeInMs ?: 0L
            val visibleLead = maxOf(100L, fadeLeadMs).coerceAtMost((tappedClip.durationMs / 2L).coerceAtLeast(0L))
            val isAlreadyVisible = currentState.playheadMs > tappedClip.startMs &&
                currentState.playheadMs < tappedClip.endMs
            if (!isAlreadyVisible) {
                (tappedClip.startMs + visibleLead).coerceIn(tappedClip.startMs, tappedClip.endMs)
            } else {
                currentState.playheadMs
            }
        } else {
            currentState.playheadMs
        }
        val keep3D = currentState.is3DPerspectiveModeOpen && tappedClip?.sourceType == MediaSourceType.TEXT_ONLY
        _editorState.update {
            it.copy(
                selectedClipId = clipId,
                playheadMs = nextPlayhead,
                is3DPerspectiveModeOpen = keep3D
            )
        }
        if (currentState.isPlaying && activeTl != null && nextPlayhead != currentState.playheadMs) {
            audioEngine.syncPlayback(true, activeTl, nextPlayhead)
        }
    }

    fun updateActiveProjectTitle(newTitle: String) {
        val current = _editorState.value.project ?: return
        val updated = current.copy(title = newTitle.trim().ifBlank { "Untitled Edit" })
        _editorState.update { it.copy(project = updated) }
        viewModelScope.launch { projectRepository.saveProject(updated) }
    }

    // ---- Undo / Redo & Timeline Mutations ----

    private fun commitTimelineMutation(
        pushUndo: Boolean = true,
        selectedOverride: String? = null,
        mutator: (ProjectTimeline) -> ProjectTimeline
    ) {
        val stNow = _editorState.value
        val current = stNow.project ?: return
        val compoundId = stNow.activeCompoundClipId
        val nextTimeline = if (compoundId != null) {
            val nestedTl = stNow.activeEditingTimeline ?: return
            val mutatedNested = mutator(nestedTl)
            if (mutatedNested == nestedTl) return
            TimelineReducer.updateCompoundNestedTracks(current.timeline, compoundId, mutatedNested.tracks)
        } else {
            val mutated = mutator(current.timeline)
            if (mutated == current.timeline) return
            mutated
        }

        if (pushUndo) {
            undoStack.addLast(current.timeline)
            if (undoStack.size > 35) undoStack.removeFirst()
            redoStack.clear()
        }

        val now = System.currentTimeMillis()
        val updatedProject = current.copy(
            timeline = nextTimeline,
            durationMs = nextTimeline.totalDurationMs,
            aspectRatio = nextTimeline.aspectRatio,
            updatedAt = now,
            lastOpenedAt = now
        )
        _editorState.update { st ->
            val updatedState = st.copy(project = updatedProject)
            val activeTl = updatedState.activeEditingTimeline ?: nextTimeline
            val validSelected = selectedOverride
                ?: st.selectedClipId?.takeIf { id -> activeTl.tracks.any { t -> t.clips.any { it.id == id } } }
                ?: activeTl.tracks.flatMap { it.clips }.firstOrNull()?.id
            updatedState.copy(
                selectedClipId = validSelected,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                renderTick = st.renderTick + 1
            )
        }
        viewModelScope.launch { projectRepository.saveProject(updatedProject, touchLastOpened = true) }
        val prevFirstPath = firstMainTrackMediaPath(current.timeline)
        val nextFirstPath = firstMainTrackMediaPath(nextTimeline)
        if (prevFirstPath != nextFirstPath) {
            if (nextTimeline.aspectRatio == AspectRatioPreset.ORIGINAL) {
                refreshOriginalAspectRatioForCurrentProject()
            }
            if (!updatedProject.isCustomCover && nextFirstPath != null) {
                refreshDefaultCoverForCurrentProject()
            }
        }
    }

    private fun firstMainTrackMediaClip(timeline: ProjectTimeline): TimelineClip? =
        timeline.tracks
            .filter { it.type == TrackType.VIDEO }
            .flatMap { it.clips }
            .sortedBy { it.startMs }
            .firstOrNull { clip ->
                !clip.mediaPath.isNullOrBlank() && (
                    clip.sourceType == MediaSourceType.DEVICE_VIDEO ||
                        clip.sourceType == MediaSourceType.DEVICE_IMAGE ||
                        clip.sourceType == MediaSourceType.FREEZE_IMAGE
                    )
            }

    private fun firstMainTrackMediaPath(timeline: ProjectTimeline): String? =
        firstMainTrackMediaClip(timeline)?.mediaPath

    private suspend fun resolveOriginalAspectRatio(timeline: ProjectTimeline): Float? =
        withContext(Dispatchers.IO) {
            val firstMediaClip = firstMainTrackMediaClip(timeline) ?: return@withContext null
            val path = firstMediaClip.mediaPath ?: return@withContext null
            val raw = assetStore.probeMediaAspectRatio(
                path = path,
                isVideo = firstMediaClip.sourceType == MediaSourceType.DEVICE_VIDEO
            ) ?: return@withContext null
            clampOriginalAspectRatio(raw)
        }

    private fun refreshOriginalAspectRatioForCurrentProject() {
        val current = _editorState.value.project ?: return
        viewModelScope.launch {
            val resolved = resolveOriginalAspectRatio(current.timeline) ?: return@launch
            val latest = _editorState.value.project ?: return@launch
            if (latest.id != current.id || latest.timeline.aspectRatio != AspectRatioPreset.ORIGINAL) return@launch
            if (kotlin.math.abs(latest.timeline.originalAspectRatio - resolved) <= 0.005f) return@launch
            val updatedTimeline = latest.timeline.copy(originalAspectRatio = resolved)
            val updatedProject = latest.copy(
                timeline = updatedTimeline,
                aspectRatio = AspectRatioPreset.ORIGINAL
            )
            _editorState.update { st ->
                st.copy(
                    project = updatedProject,
                    renderTick = st.renderTick + 1
                )
            }
            projectRepository.saveProject(updatedProject, touchLastOpened = false)
        }
    }

    fun undo() {
        val current = _editorState.value.project ?: return
        if (undoStack.isEmpty()) return
        val previous = undoStack.removeLast()
        redoStack.addLast(current.timeline)
        val restored = current.copy(
            timeline = previous,
            durationMs = previous.totalDurationMs,
            aspectRatio = previous.aspectRatio
        )
        _editorState.update {
            it.copy(
                project = restored,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                renderTick = it.renderTick + 1
            )
        }
        viewModelScope.launch { projectRepository.saveProject(restored) }
    }

    fun redo() {
        val current = _editorState.value.project ?: return
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(current.timeline)
        val restored = current.copy(
            timeline = next,
            durationMs = next.totalDurationMs,
            aspectRatio = next.aspectRatio
        )
        _editorState.update {
            it.copy(
                project = restored,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                renderTick = it.renderTick + 1
            )
        }
        viewModelScope.launch { projectRepository.saveProject(restored) }
    }

    fun setAspectRatio(preset: AspectRatioPreset) {
        commitTimelineMutation { TimelineReducer.setAspectRatio(it, preset) }
        if (preset == AspectRatioPreset.ORIGINAL) {
            refreshOriginalAspectRatioForCurrentProject()
        }
    }

    fun setAudioMixerExpanded(expanded: Boolean) {
        if (expanded) {
            commitTimelineMutation(pushUndo = false) { TimelineReducer.ensureAudioStemTracks(it) }
        }
        _editorState.update { it.copy(isAudioMixerExpanded = expanded) }
    }

    fun toggleTrackVisibility(trackId: String) {
        commitTimelineMutation { TimelineReducer.toggleTrackVisibility(it, trackId) }
    }

    fun toggleTrackMute(trackId: String) {
        commitTimelineMutation { TimelineReducer.toggleTrackMute(it, trackId) }
    }

    fun toggleTrackSolo(trackId: String) {
        commitTimelineMutation(pushUndo = false) { TimelineReducer.toggleTrackSolo(it, trackId) }
    }

    fun setTrackVolume(trackId: String, volume: Float) {
        commitTimelineMutation(pushUndo = false) { TimelineReducer.setTrackVolume(it, trackId, volume) }
    }

    fun toggleTrackCollapsed(trackId: String) {
        commitTimelineMutation(pushUndo = false) { TimelineReducer.toggleTrackCollapsed(it, trackId) }
    }

    fun moveTrackOrder(trackId: String, bringForward: Boolean) {
        commitTimelineMutation { TimelineReducer.reorderTrack(it, trackId, bringForward) }
    }

    fun moveVisualTrackToIndex(trackId: String, targetDisplayIndex: Int) {
        commitTimelineMutation { TimelineReducer.moveVisualTrackToDisplayIndex(it, trackId, targetDisplayIndex) }
    }

    fun addImportedMediaClip(
        uri: Uri,
        targetTrack: TrackType,
        preferredTrackId: String? = null,
        preferredAudioStem: AudioStemRole? = null,
        startMsOverride: Long? = null
    ) {
        viewModelScope.launch {
            val imported = assetStore.importUriToLocalStorage(uri, forcedPrefix = targetTrack.name.lowercase())
            if (imported == null) {
                showMessage("Could not load selected media file")
                return@launch
            }
            val startAt = startMsOverride ?: _editorState.value.playheadMs
            val sourceType = when {
                targetTrack == TrackType.AUDIO || imported.isAudio -> MediaSourceType.DEVICE_AUDIO
                imported.isVideo -> MediaSourceType.DEVICE_VIDEO
                else -> MediaSourceType.DEVICE_IMAGE
            }
            val newClip = TimelineClip(
                id = "clip_${UUID.randomUUID().toString().take(8)}",
                title = imported.displayName,
                sourceType = sourceType,
                mediaPath = imported.localPath,
                startMs = startAt,
                durationMs = imported.durationMs,
                sourceDurationMs = imported.durationMs,
                demoAudioStem = preferredAudioStem
            )
            commitTimelineMutation(selectedOverride = newClip.id) {
                TimelineReducer.addClipToTrack(
                    timeline = it,
                    trackType = targetTrack,
                    clip = newClip,
                    preferredTrackId = preferredTrackId,
                    preferredAudioStem = preferredAudioStem
                )
            }
            if (sourceType == MediaSourceType.DEVICE_VIDEO) {
                compositor.primeVideo(imported.localPath, 0L)
            }
            showMessage("Added ${imported.displayName} to ${preferredAudioStem?.shortLabel ?: targetTrack.defaultTitle}")
        }
    }

    /**
     * Imports multiple selected videos/photos in their exact 1 -> 2 -> 3 tap order and inserts them at the exact
     * requested timeline position (Start, Middle gap/cut, Playhead split-insert, or Track End) with clean ripple-shift.
     */
    fun addOrderedMediaClipsAtPosition(
        uris: List<Uri>,
        targetTrack: TrackType,
        preferredTrackId: String? = null,
        preferredAudioStem: AudioStemRole? = null,
        insertAtMs: Long? = null,
        insertAtEnd: Boolean = false
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val importedList = uris.mapNotNull { uri ->
                assetStore.importUriToLocalStorage(uri, forcedPrefix = targetTrack.name.lowercase())
            }
            if (importedList.isEmpty()) {
                showMessage("Could not load selected media files")
                return@launch
            }
            val effectivePos = insertAtMs ?: _editorState.value.playheadMs
            val orderedClips = importedList.map { imported ->
                val sourceType = when {
                    targetTrack == TrackType.AUDIO || imported.isAudio -> MediaSourceType.DEVICE_AUDIO
                    imported.isVideo -> MediaSourceType.DEVICE_VIDEO
                    else -> MediaSourceType.DEVICE_IMAGE
                }
                TimelineClip(
                    id = "clip_${UUID.randomUUID().toString().take(8)}",
                    title = imported.displayName,
                    sourceType = sourceType,
                    mediaPath = imported.localPath,
                    startMs = effectivePos,
                    durationMs = imported.durationMs,
                    sourceDurationMs = imported.durationMs,
                    demoAudioStem = preferredAudioStem
                )
            }

            var firstInsertedId: String? = null
            commitTimelineMutation(selectedOverride = orderedClips.first().id) { tl ->
                val (updated, firstId) = TimelineReducer.insertOrderedClipsAtPosition(
                    timeline = tl,
                    trackType = targetTrack,
                    orderedClips = orderedClips,
                    insertAtMs = effectivePos,
                    insertAtEnd = insertAtEnd,
                    preferredTrackId = preferredTrackId,
                    preferredAudioStem = preferredAudioStem
                )
                firstInsertedId = firstId
                updated
            }

            importedList.filter { it.isVideo }.forEach { video ->
                compositor.primeVideo(video.localPath, 0L)
            }

            val insertedClip = _editorState.value.activeEditingTimeline?.tracks
                ?.flatMap { it.clips }
                ?.firstOrNull { it.id == firstInsertedId }
            if (insertedClip != null) {
                seekTo((insertedClip.startMs + 80L).coerceAtMost(insertedClip.endMs))
            }

            val countLabel = if (orderedClips.size == 1) orderedClips.first().title else "${orderedClips.size} clips in order"
            val whereLabel = if (insertAtEnd) "at track end" else "at playhead"
            showMessage("Inserted $countLabel $whereLabel")
        }
    }

    fun addDemoClip(
        trackType: TrackType,
        sceneId: DemoSceneId? = null,
        preferredTrackId: String? = null,
        preferredAudioStem: AudioStemRole? = null,
        startMsOverride: Long? = null
    ) {
        val startAt = startMsOverride ?: _editorState.value.playheadMs
        val newClip = when (trackType) {
            TrackType.TEXT -> TimelineClip(
                id = "txt_${UUID.randomUUID().toString().take(8)}",
                title = "Your text here",
                sourceType = MediaSourceType.TEXT_ONLY,
                startMs = startAt,
                durationMs = 4000L,
                sourceDurationMs = 4000L,
                textConfig = TextOverlayConfig(
                    text = "Your text here",
                    fontPreset = TextFontPreset.BEBAS_NEUE,
                    fontSizeSp = 54f
                )
            )
            TrackType.AUDIO -> {
                val stem = preferredAudioStem ?: AudioStemRole.BEATS
                val stemTitle = when (stem) {
                    AudioStemRole.VOCALS -> "Studio Vocal Loop"
                    AudioStemRole.BEATS -> "Lo-Fi Studio Beat"
                    AudioStemRole.BASS_808 -> "Deep 808 Sub Bass"
                    AudioStemRole.SFX -> "Cinematic Riser SFX"
                }
                TimelineClip(
                    id = "aud_${UUID.randomUUID().toString().take(8)}",
                    title = stemTitle,
                    sourceType = MediaSourceType.DEMO_AUDIO,
                    demoAudioStem = stem,
                    startMs = startAt,
                    durationMs = 6000L,
                    sourceDurationMs = 6000L,
                    volume = 1.0f
                )
            }
            TrackType.OVERLAY -> TimelineClip(
                id = "ovl_${UUID.randomUUID().toString().take(8)}",
                title = (sceneId ?: DemoSceneId.STUDIO_MASCOT).displayName,
                sourceType = MediaSourceType.DEMO_SCENE,
                demoSceneId = sceneId ?: DemoSceneId.STUDIO_MASCOT,
                startMs = startAt,
                durationMs = 6000L,
                sourceDurationMs = 6000L
            )
            TrackType.VIDEO -> TimelineClip(
                id = "vid_${UUID.randomUUID().toString().take(8)}",
                title = (sceneId ?: DemoSceneId.NEON_WAVE).displayName,
                sourceType = MediaSourceType.DEMO_SCENE,
                demoSceneId = sceneId ?: DemoSceneId.NEON_WAVE,
                startMs = startAt,
                durationMs = 6000L,
                sourceDurationMs = 6000L
            )
        }
        commitTimelineMutation(selectedOverride = newClip.id) {
            TimelineReducer.addClipToTrack(
                timeline = it,
                trackType = trackType,
                clip = newClip,
                preferredTrackId = preferredTrackId,
                preferredAudioStem = preferredAudioStem
            )
        }
        if (trackType == TrackType.TEXT) {
            seekTo((startAt + 200L).coerceAtMost(newClip.endMs))
        }
    }

    // ---- Core Clip Edit Toolbar Actions ----

    private fun ensureSelectedClipUnlocked(): TimelineClip? {
        val clip = _editorState.value.selectedClip ?: return null
        if (clip.isLocked) {
            showMessage("Clip is locked — tap Unlock in the action bar")
            return null
        }
        return clip
    }

    fun splitSelectedClip() {
        val st = _editorState.value
        val clip = ensureSelectedClipUnlocked() ?: return
        val (next, secondId) = TimelineReducer.splitClipAtPlayhead(
            st.project?.timeline ?: return,
            clip.id,
            st.playheadMs
        )
        if (secondId == null) {
            showMessage("Move playhead inside the selected clip to split")
        } else {
            commitTimelineMutation(selectedOverride = secondId) { next }
            showMessage("Clip split at playhead")
        }
    }

    fun deleteSelectedClip() {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation { TimelineReducer.deleteClip(it, clip.id) }
        showMessage("Clip deleted")
    }

    fun duplicateSelectedClip() {
        val st = _editorState.value
        val clipId = st.selectedClipId ?: return
        val (next, copyId) = TimelineReducer.duplicateClip(st.project?.timeline ?: return, clipId)
        commitTimelineMutation(selectedOverride = copyId) { next }
        showMessage("Clip duplicated")
    }

    fun replaceSelectedClipMedia(uri: Uri) {
        val clip = ensureSelectedClipUnlocked() ?: return
        viewModelScope.launch {
            val imported = assetStore.importUriToLocalStorage(uri, forcedPrefix = "rep") ?: return@launch
            compositor.invalidateMediaPath(clip.mediaPath)
            commitTimelineMutation { TimelineReducer.replaceClipMedia(it, clip.id, imported) }
            if (imported.isVideo) {
                val localMs = ((_editorState.value.playheadMs - clip.startMs).coerceAtLeast(0L) * clip.speed).toLong()
                compositor.primeVideo(imported.localPath, localMs.coerceIn(0L, imported.durationMs.coerceAtLeast(1L)))
            }
            showMessage("Clip media replaced")
        }
    }

    fun trimClipEdge(clipId: String, trimLeft: Boolean, deltaMs: Long, commitUndo: Boolean) {
        val currentTimeline = _editorState.value.project?.timeline ?: return
        if (!commitUndo && trimUndoSnapshot == null) {
            trimUndoSnapshot = currentTimeline
        }
        if (deltaMs != 0L) {
            commitTimelineMutation(pushUndo = false) { tl ->
                TimelineReducer.trimClipEdge(tl, clipId, trimLeft, deltaMs)
            }
            if (trimLeft) {
                val updatedClip = _editorState.value.activeEditingTimeline?.tracks
                    ?.flatMap { it.clips }
                    ?.firstOrNull { it.id == clipId }
                if (updatedClip?.sourceType == MediaSourceType.DEVICE_VIDEO && !updatedClip.mediaPath.isNullOrBlank()) {
                    compositor.primeVideo(updatedClip.mediaPath, updatedClip.sourceTrimStartMs)
                }
            }
        }
        if (commitUndo) {
            val snap = trimUndoSnapshot
            trimUndoSnapshot = null
            val latest = _editorState.value.project?.timeline
            if (snap != null && latest != null && snap != latest) {
                undoStack.addLast(snap)
                if (undoStack.size > 35) undoStack.removeFirst()
                redoStack.clear()
                _editorState.update {
                    it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
                }
            }
        }
    }

    fun moveTimelineClip(clipId: String, newStartMs: Long, targetDisplayRowIndex: Int) {
        commitTimelineMutation(selectedOverride = clipId) { tl ->
            TimelineReducer.moveClip(tl, clipId, newStartMs, targetDisplayRowIndex)
        }
    }

    fun reorderMainVideoClips(orderedClipIds: List<String>) {
        commitTimelineMutation { tl ->
            TimelineReducer.reorderMainVideoTrackClips(tl, orderedClipIds)
        }
    }

    fun toggleSelectedClipReverse() {
        val clip = ensureSelectedClipUnlocked() ?: return
        val nextReversed = !clip.isReversed
        commitTimelineMutation { tl ->
            TimelineReducer.toggleClipReverse(tl, clip.id)
        }
        showMessage(if (nextReversed) "Clip playback reversed" else "Normal forward playback restored")
    }

    fun updateSelectedClipCrop(updater: (ClipCropConfig) -> ClipCropConfig) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipCrop(tl, clip.id, updater)
        }
    }

    fun updateSelectedClipMask(maskShape: ClipMaskShape) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.updateClipMask(tl, clip.id, maskShape)
        }
        showMessage("Mask: ${maskShape.label}")
    }

    fun updateSelectedClipMaskConfig(updater: (ClipMaskConfig) -> ClipMaskConfig) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipMaskConfig(tl, clip.id, updater)
        }
    }

    fun updateSelectedClipSvgElement(updater: (VideoSvgElementConfig) -> VideoSvgElementConfig) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipSvgElement(tl, clip.id, updater)
        }
    }

    fun addSvgElementClip(kind: String, token: String, title: String, arrowEnd: Boolean = true, dashed: Boolean = false) {
        val playhead = _editorState.value.playheadMs
        val isLine = kind == "LINE"
        val isPortrait = _editorState.value.project?.timeline?.effectiveAspectRatio()?.let { it < 0.9f } == true
        val clip = TimelineClip(
            id = "svg_${UUID.randomUUID().toString().take(8)}",
            title = title,
            sourceType = MediaSourceType.SVG_ELEMENT,
            startMs = playhead,
            durationMs = 4500L,
            sourceDurationMs = 4500L,
            svgElement = VideoSvgElementConfig(
                kind = kind,
                token = token,
                widthFraction = if (isLine) 0.56f else if (isPortrait) 0.42f else 0.24f,
                heightFraction = if (isLine) 0.14f else if (isPortrait) 0.24f else 0.42f,
                colorArgb = when (kind) {
                    "GRAPHIC" -> 0xFFEC4899L
                    "LINE" -> 0xFFFFFFFFL
                    "FRAME" -> 0xFF38BDF8L
                    else -> 0xFF8B5CF6L
                },
                strokeWidthPx = if (isLine) 8f else 6f,
                arrowEnd = arrowEnd,
                dashed = dashed
            )
        )
        commitTimelineMutation { tl ->
            TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, clip)
        }
        selectClip(clip.id)
        showMessage("Added $title element")
    }

    fun updateCanvasBackground(
        applyToAll: Boolean,
        updater: (CanvasBackgroundConfig) -> CanvasBackgroundConfig
    ) {
        val selectedId = _editorState.value.selectedClipId
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateCanvasBackground(tl, selectedId, applyToAll, updater)
        }
    }

    fun toggleSelectedClipLock() {
        val clip = _editorState.value.selectedClip ?: return
        val nextLocked = !clip.isLocked
        commitTimelineMutation { TimelineReducer.toggleClipLock(it, clip.id) }
        showMessage(if (nextLocked) "Clip locked" else "Clip unlocked")
    }

    fun toggleKeyframeAtPlayhead() {
        val st = _editorState.value
        val clip = ensureSelectedClipUnlocked() ?: return
        if (clip.sourceType == MediaSourceType.DEVICE_AUDIO || clip.sourceType == MediaSourceType.DEMO_AUDIO) {
            showMessage("Select a Video, Overlay, or Text clip for keyframes")
            return
        }
        var wasAdded = false
        commitTimelineMutation { tl ->
            val (next, added) = TimelineReducer.toggleKeyframeAtPlayhead(tl, clip.id, st.playheadMs)
            wasAdded = added
            next
        }
        showMessage(if (wasAdded) "Keyframe ◆ added at playhead" else "Keyframe removed")
    }

    fun setActiveKeyframeCurve(curve: EasingCurveType) {
        val st = _editorState.value
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.setKeyframeEasingCurve(tl, clip.id, st.playheadMs, curve)
        }
        showMessage("Easing curve: ${curve.label}")
    }

    fun setBeatsModeOpen(open: Boolean) {
        if (!open) {
            _editorState.update { it.copy(isBeatsModeOpen = false, beatsPlaybackSpeed = 1.0f) }
        } else {
            val st = _editorState.value
            val current = st.selectedClip
            val targetAudio = if (current != null &&
                (current.sourceType == MediaSourceType.DEVICE_AUDIO || current.sourceType == MediaSourceType.DEMO_AUDIO ||
                    current.sourceType == MediaSourceType.DEVICE_VIDEO || current.sourceType == MediaSourceType.DEMO_SCENE)
            ) {
                current
            } else {
                st.project?.timeline?.tracks
                    ?.firstOrNull { it.type == TrackType.AUDIO && it.clips.isNotEmpty() }
                    ?.clips?.firstOrNull()
            }
            if (targetAudio != null && targetAudio.id != st.selectedClipId) {
                selectClip(targetAudio.id)
            }
            _editorState.update { it.copy(isBeatsModeOpen = true) }
        }
    }

    fun setBeatsPlaybackSpeed(speed: Float) {
        _editorState.update { it.copy(beatsPlaybackSpeed = speed.coerceIn(0.5f, 1.0f)) }
    }

    fun stampBeatMarkerAtPlayhead() {
        val st = _editorState.value
        val clipId = st.selectedClipId ?: st.project?.timeline?.tracks
            ?.firstOrNull { it.type == TrackType.AUDIO && it.clips.isNotEmpty() }
            ?.clips?.firstOrNull()?.id ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.addBeatMarker(tl, clipId, st.playheadMs)
        }
    }

    fun removeLastBeatMarker() {
        val st = _editorState.value
        val clipId = st.selectedClipId ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.removeLastBeatMarker(tl, clipId)
        }
    }

    fun clearBeatMarkers() {
        val st = _editorState.value
        val clipId = st.selectedClipId ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.clearBeatMarkers(tl, clipId)
        }
        showMessage("Cleared beat markers")
    }

    fun updateSelectedClipLightEffect(updater: (LightEffectConfig) -> LightEffectConfig) {
        val clipId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipLightEffect(tl, clipId, updater)
        }
    }

    fun setSelectedClipVolume(volume: Float) {
        val clipId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClip(tl, clipId) { it.copy(volume = volume.coerceIn(0f, 2f), isMuted = volume <= 0.005f) }
        }
    }

    fun toggleSelectedClipMute() {
        val clipId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.updateClip(tl, clipId) { it.copy(isMuted = !it.isMuted) }
        }
    }

    fun setSelectedClipSpeed(speed: Float) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipSpeed(tl, clip.id, speed)
        }
    }

    fun setSelectedClipOpacity(opacity: Float) {
        val st = _editorState.value
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.upsertKeyframedOpacity(tl, clip.id, st.playheadMs, opacity)
        }
    }

    fun setSelectedClipBlendMode(blendMode: BlendModeOption) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.updateClipBlendMode(tl, clip.id, blendMode)
        }
        showMessage("Blend mode: ${blendMode.label}")
    }

    fun updateSelectedClipTransform(updater: (ClipTransform) -> ClipTransform) {
        val st = _editorState.value
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.upsertKeyframedTransform(tl, clip.id, st.playheadMs, updater)
        }
    }

    fun updateSelectedClipText(updater: (TextOverlayConfig) -> TextOverlayConfig) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipText(tl, clip.id, updater)
        }
    }

    private fun resolveCaptionLayoutTransform(preset: CaptionTemplatePreset?): ClipTransform {
        val layout = preset?.v1Spec?.layout ?: return ClipTransform()
        val rawX = layout.x - 0.5f
        val rawY = layout.y - 0.5f
        val offsetX = if (layout.safeArea) rawX.coerceIn(-0.38f, 0.38f) else rawX.coerceIn(-0.46f, 0.46f)
        val offsetY = if (layout.safeArea) rawY.coerceIn(-0.40f, 0.38f) else rawY.coerceIn(-0.46f, 0.46f)
        return ClipTransform(offsetX = offsetX, offsetY = offsetY)
    }

    fun applyCaptionTemplate(preset: CaptionTemplatePreset) {
        val st = _editorState.value
        val selected = st.selectedClip
        val layoutTransform = resolveCaptionLayoutTransform(preset)
        if (selected != null && selected.sourceType == MediaSourceType.TEXT_ONLY) {
            val currentText = selected.textConfig?.text ?: "EDIT EVERYTHING"
            commitTimelineMutation { tl ->
                var updated = TimelineReducer.updateClipText(tl, selected.id) {
                    preset.toTextOverlayConfig(currentText).copy(isCaption = true)
                }
                if (preset.v1Spec != null) {
                    updated = TimelineReducer.updateClipTransform(updated, selected.id) {
                        it.copy(offsetX = layoutTransform.offsetX, offsetY = layoutTransform.offsetY)
                    }
                }
                updated
            }
            showMessage("Applied \"${preset.name}\" caption template")
        } else {
            val newId = "txt_${UUID.randomUUID().toString().take(8)}"
            val sampleText = when {
                !preset.sampleText.isNullOrBlank() -> preset.sampleText
                preset.category == "Hinglish Lyric" -> "DIL KI DHADKAN"
                else -> "EDIT EVERYTHING"
            }
            val minDur = preset.v1Spec?.timing?.minDurationMs ?: 300L
            val clipDur = maxOf(3500L, minDur)
            val clip = TimelineClip(
                id = newId,
                title = sampleText,
                sourceType = MediaSourceType.TEXT_ONLY,
                startMs = st.playheadMs,
                durationMs = clipDur,
                sourceDurationMs = clipDur,
                transform = layoutTransform,
                textConfig = preset.toTextOverlayConfig(sampleText).copy(isCaption = true)
            )
            commitTimelineMutation(selectedOverride = newId) { tl ->
                TimelineReducer.addClipToTrack(tl, TrackType.TEXT, clip)
            }
            showMessage("Added \"${preset.name}\" caption at playhead")
        }
    }

    fun toggleSelectedTextIsCaption() {
        val clip = ensureSelectedClipUnlocked() ?: return
        if (clip.sourceType != MediaSourceType.TEXT_ONLY) return
        val currentlyCaption = clip.textConfig?.isEffectiveCaption() == true
        val nextCaption = !currentlyCaption
        commitTimelineMutation { tl ->
            TimelineReducer.updateClipText(tl, clip.id) { cfg ->
                cfg.copy(
                    isCaption = nextCaption,
                    karaokeEnabled = if (nextCaption) cfg.karaokeEnabled else false
                )
            }
        }
        showMessage(if (nextCaption) "Converted to Caption (amber)" else "Converted to Text (orange)")
    }

    fun moveSelectedOverlayLayer(bringForward: Boolean) {
        val clip = ensureSelectedClipUnlocked() ?: return
        val activeTl = _editorState.value.activeEditingTimeline ?: _editorState.value.project?.timeline ?: return
        val ownerTrack = activeTl.tracks.firstOrNull { tr -> tr.type == TrackType.OVERLAY && tr.clips.any { it.id == clip.id } }
            ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.moveOverlayTrackRelative(tl, ownerTrack.id, bringForward)
        }
        showMessage(if (bringForward) "Brought overlay forward" else "Sent overlay backward")
    }

    fun importSubtitleFile(uri: Uri, template: CaptionTemplatePreset?) {
        viewModelScope.launch {
            val rawText = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (rawText.isNullOrBlank()) {
                showMessage("Could not read subtitle file")
                return@launch
            }
            val cues = SubtitleParser.parseSubtitles(rawText)
            if (cues.isEmpty()) {
                showMessage("No valid .SRT / .LRC lines found")
                return@launch
            }
            addCaptionCues(cues, template)
        }
    }

    fun addCaptionCues(cues: List<SubtitleCue>, template: CaptionTemplatePreset?) {
        if (cues.isEmpty()) return
        val basePreset = template ?: captionTemplates.firstOrNull()
        val layoutTransform = resolveCaptionLayoutTransform(basePreset)
        val minDurMs = (basePreset?.v1Spec?.timing?.minDurationMs ?: 500L).coerceIn(150L, 5000L)
        val clips = cues.map { cue ->
            val dur = (cue.endMs - cue.startMs).coerceIn(minDurMs, 20_000L)
            val cfg = (basePreset?.toTextOverlayConfig(cue.text) ?: TextOverlayConfig(text = cue.text))
                .copy(isCaption = true)
            TimelineClip(
                id = "cap_${UUID.randomUUID().toString().take(8)}",
                title = cue.text.replace("\n", " ").take(18),
                sourceType = MediaSourceType.TEXT_ONLY,
                startMs = cue.startMs.coerceAtLeast(0L),
                durationMs = dur,
                sourceDurationMs = dur,
                transform = layoutTransform,
                textConfig = cfg
            )
        }
        commitTimelineMutation(selectedOverride = clips.first().id) { tl ->
            TimelineReducer.addCaptionClipsBatch(tl, clips)
        }
        showMessage("Added ${clips.size} synced caption clip${if (clips.size > 1) "s" else ""}")
    }

    fun addDrawOverlayClip(strokes: List<DrawStroke>, animateReveal: Boolean) {
        if (strokes.isEmpty()) return
        val startAt = _editorState.value.playheadMs
        val newId = "draw_${UUID.randomUUID().toString().take(8)}"
        val drawClip = TimelineClip(
            id = newId,
            title = "Freehand Draw (${strokes.size})",
            sourceType = MediaSourceType.DRAW_OVERLAY,
            startMs = startAt,
            durationMs = 4500L,
            sourceDurationMs = 4500L,
            drawConfig = DrawOverlayConfig(strokes = strokes, animateReveal = animateReveal)
        )
        commitTimelineMutation(selectedOverride = newId) { tl ->
            TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, drawClip)
        }
        showMessage("Added animated Freehand Draw clip")
    }

    fun updateSelectedClipAnimation(updater: (ClipAnimationConfig) -> ClipAnimationConfig) {
        val clipId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipAnimation(tl, clipId, updater)
        }
    }

    fun updateSelectedClipFades(updater: (ClipFadeConfig) -> ClipFadeConfig) {
        val clipId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipFades(tl, clipId, updater)
        }
    }

    fun updateSelectedClipColorGrade(updater: (ColorGradeConfig) -> ColorGradeConfig) {
        val clipId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipColorGrade(tl, clipId, updater)
        }
    }

    fun applyFilterPresetToSelectedClip(preset: FilterPreset) {
        val clipId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.updateClipColorGrade(tl, clipId) { current ->
                preset.grade.copy(
                    backgroundOnlyBlur = current.backgroundOnlyBlur,
                    backgroundBlurStrength = current.backgroundBlurStrength
                )
            }
        }
        showMessage("Filter: ${preset.name}")
    }

    fun nudgeSelectedClipTiming(deltaStartMs: Long, deltaDurationMs: Long = 0L) {
        val clipId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClip(tl, clipId) { clip ->
                clip.copy(
                    startMs = (clip.startMs + deltaStartMs).coerceAtLeast(0L),
                    durationMs = (clip.durationMs + deltaDurationMs).coerceIn(500L, 60_000L)
                )
            }
        }
    }

    fun freezeSelectedClipFrame() {
        val st = _editorState.value
        val clip = st.selectedClip ?: return
        if (clip.sourceType == MediaSourceType.DEVICE_AUDIO || clip.sourceType == MediaSourceType.DEMO_AUDIO) {
            showMessage("Select a video or overlay clip to freeze frame")
            return
        }
        viewModelScope.launch {
            val captured = withContext(Dispatchers.Default) {
                compositor.captureClipRawBitmap(clip, st.playheadMs, 540, 960)
            }
            val savedPath = assetStore.saveBitmapAsPng(captured, directory = "media", prefix = "freeze")
            captured.recycle()
            val (next, freezeId) = TimelineReducer.insertFreezeFrame(
                st.project?.timeline ?: return@launch,
                clip.id,
                st.playheadMs,
                savedPath
            )
            commitTimelineMutation(selectedOverride = freezeId) { next }
            showMessage("Freeze frame inserted (2.5s)")
        }
    }

    fun unlinkAudioFromSelectedClip() {
        val st = _editorState.value
        val clipId = st.selectedClipId ?: return
        val (next, audioId) = TimelineReducer.unlinkAudioFromClip(st.project?.timeline ?: return, clipId)
        if (audioId == null) {
            showMessage("Select a video clip to unlink its audio")
        } else {
            commitTimelineMutation(selectedOverride = audioId) { next }
            showMessage("Audio unlinked to Audio & SFX track")
        }
    }

    // ---- Hybrid Background Remover (Auto ML Kit + Manual Precision) ----

    fun openCutoutForSelectedClip() {
        val st = _editorState.value
        val clip = st.selectedClip ?: return
        if (clip.sourceType == MediaSourceType.TEXT_ONLY ||
            clip.sourceType == MediaSourceType.DEVICE_AUDIO ||
            clip.sourceType == MediaSourceType.DEMO_AUDIO
        ) {
            showMessage("Select a Video or Overlay clip for Background Remover")
            return
        }
        stopPlayback()
        viewModelScope.launch {
            val rawBitmap = withContext(Dispatchers.Default) {
                compositor.captureClipRawBitmap(clip, st.playheadMs, 480, 640)
            }
            _editorState.update {
                it.copy(
                    cutoutWorkState = CutoutWorkState(
                        clipId = clip.id,
                        sourceBitmap = rawBitmap,
                        confidenceData = null,
                        previewMaskBitmap = null,
                        threshold = clip.cutout.maskThreshold,
                        featherPx = clip.cutout.edgeFeatherPx,
                        isProcessing = true
                    )
                )
            }
            val confidence = segmentationEngine.computeConfidenceMask(rawBitmap)
            val maskBmp = withContext(Dispatchers.Default) {
                segmentationEngine.buildMaskBitmap(confidence, clip.cutout.maskThreshold, clip.cutout.edgeFeatherPx)
            }
            _editorState.update { current ->
                current.copy(
                    cutoutWorkState = current.cutoutWorkState?.copy(
                        confidenceData = confidence,
                        previewMaskBitmap = maskBmp,
                        isProcessing = false
                    )
                )
            }
        }
    }

    fun updateAutoCutoutParams(threshold: Float, featherPx: Float) {
        val work = _editorState.value.cutoutWorkState ?: return
        val conf = work.confidenceData ?: return
        _editorState.update {
            it.copy(cutoutWorkState = work.copy(threshold = threshold, featherPx = featherPx))
        }
        viewModelScope.launch(Dispatchers.Default) {
            val updatedMask = segmentationEngine.buildMaskBitmap(conf, threshold, featherPx)
            _editorState.update { current ->
                val active = current.cutoutWorkState ?: return@update current
                current.copy(cutoutWorkState = active.copy(previewMaskBitmap = updatedMask))
            }
        }
    }

    fun applyCutoutMask(maskBitmap: Bitmap, isManualRefined: Boolean) {
        val work = _editorState.value.cutoutWorkState ?: return
        viewModelScope.launch {
            val savedPath = assetStore.saveBitmapAsPng(
                maskBitmap,
                directory = "masks",
                prefix = if (isManualRefined) "manual_mask" else "auto_mask"
            )
            compositor.invalidateMaskCache(savedPath)
            commitTimelineMutation { tl ->
                TimelineReducer.updateClipCutout(tl, work.clipId) { cfg ->
                    cfg.copy(
                        enabled = true,
                        maskThreshold = work.threshold,
                        edgeFeatherPx = work.featherPx,
                        autoMaskPath = if (!isManualRefined) savedPath else cfg.autoMaskPath,
                        manualMaskPath = if (isManualRefined) savedPath else null
                    )
                }
            }
            dismissCutoutWork()
            showMessage(if (isManualRefined) "Manual refined cutout applied!" else "1-tap AI subject cutout applied!")
        }
    }

    fun disableCutoutForSelectedClip() {
        val clipId = _editorState.value.cutoutWorkState?.clipId ?: _editorState.value.selectedClipId ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.updateClipCutout(tl, clipId) { it.copy(enabled = false) }
        }
        dismissCutoutWork()
        showMessage("Background cutout disabled")
    }

    fun dismissCutoutWork() {
        _editorState.update { it.copy(cutoutWorkState = null) }
    }

    // ---- Timeline Zoom, Monetization & Pro AI TTS / AI Avatars ----

    fun setTimelineZoom(pxPerSec: Float) {
        val clamped = pxPerSec.coerceIn(20f, 300f)
        _editorState.update { it.copy(timelinePxPerSec = clamped) }
    }

    fun requestProFeature(gate: ProFeatureGate) {
        // Zero paywalls in Zuvio Cut: immediately unlock and launch the requested studio tool.
        previewProFeatureFreeDemo(gate)
    }

    fun dismissProModal() {
        _editorState.update { it.copy(activeProGate = null) }
    }

    fun simulatePlayBillingUpgrade(planLabel: String) {
        val gate = _editorState.value.activeProGate
        viewModelScope.launch {
            preferencesRepository.setProPreviewUnlocked(true)
            _editorState.update {
                it.copy(
                    activeProGate = null,
                    isAiTtsStudioOpen = gate == ProFeatureGate.AI_TTS,
                    isAiAvatarStudioOpen = gate == ProFeatureGate.AI_AVATARS
                )
            }
            showMessage("Play Billing preview ready ($planLabel) • Pro tools unlocked")
        }
    }

    fun previewProFeatureFreeDemo(gate: ProFeatureGate) {
        _editorState.update {
            it.copy(
                activeProGate = null,
                isAiTtsStudioOpen = gate == ProFeatureGate.AI_TTS,
                isAiAvatarStudioOpen = gate == ProFeatureGate.AI_AVATARS
            )
        }
    }

    fun closeAiTtsStudio() {
        _editorState.update { it.copy(isAiTtsStudioOpen = false) }
    }

    fun closeAiAvatarStudio() {
        _editorState.update { it.copy(isAiAvatarStudioOpen = false) }
    }

    fun generateAiTtsVoiceover(
        script: String,
        preset: TtsVoicePreset,
        pitch: Float,
        rate: Float
    ) {
        if (_editorState.value.isGeneratingAiProAsset) return
        stopPlayback()
        _editorState.update { it.copy(isGeneratingAiProAsset = true) }
        viewModelScope.launch {
            try {
                val synth = ttsEngine.synthesizeVoiceover(script, preset, pitch, rate)
                val startAt = _editorState.value.playheadMs
                val newId = "tts_${UUID.randomUUID().toString().take(8)}"
                val shortLabel = script.trim().take(24).ifBlank { preset.label }
                val audioClip = TimelineClip(
                    id = newId,
                    title = "AI TTS: $shortLabel",
                    sourceType = MediaSourceType.DEVICE_AUDIO,
                    mediaPath = synth.wavFile.absolutePath,
                    startMs = startAt,
                    durationMs = synth.durationMs,
                    sourceDurationMs = synth.durationMs,
                    volume = 1.0f,
                    demoAudioStem = AudioStemRole.VOCALS
                )
                commitTimelineMutation(selectedOverride = newId) { tl ->
                    TimelineReducer.addClipToTrack(tl, TrackType.AUDIO, audioClip)
                }
                preferencesRepository.consumeAiTokens(6)
                _editorState.update {
                    it.copy(
                        isGeneratingAiProAsset = false,
                        isAiTtsStudioOpen = false,
                        playheadMs = startAt + 60L
                    )
                }
                showMessage("Added AI TTS voiceover (${preset.label}) with live waveform!")
            } catch (e: Exception) {
                _editorState.update { it.copy(isGeneratingAiProAsset = false) }
                showMessage("TTS synthesis notice: ${e.message ?: "unable to synthesize"}")
            }
        }
    }

    fun generateAiTalkingAvatar(
        persona: AvatarPersonaStyle,
        script: String,
        bgCutout: Boolean,
        showBadge: Boolean
    ) {
        if (_editorState.value.isGeneratingAiProAsset) return
        stopPlayback()
        _editorState.update { it.copy(isGeneratingAiProAsset = true) }
        viewModelScope.launch {
            try {
                val voicePreset = when (persona) {
                    AvatarPersonaStyle.STUDIO_HOST -> TtsVoicePreset.STUDIO_NARRATOR
                    AvatarPersonaStyle.TECH_CREATOR -> TtsVoicePreset.ENERGETIC_VIRAL
                    AvatarPersonaStyle.ANIME_VTUBER -> TtsVoicePreset.ENERGETIC_VIRAL
                    AvatarPersonaStyle.NEWS_ANCHOR -> TtsVoicePreset.WARM_PODCAST
                }
                val synth = ttsEngine.synthesizeVoiceover(script, voicePreset)
                val startAt = _editorState.value.playheadMs
                val avatarId = "av_${UUID.randomUUID().toString().take(8)}"
                val voiceId = "av_aud_${UUID.randomUUID().toString().take(8)}"

                val avatarClip = TimelineClip(
                    id = avatarId,
                    title = "AI Avatar: ${persona.label}",
                    sourceType = MediaSourceType.AI_AVATAR,
                    startMs = startAt,
                    durationMs = synth.durationMs,
                    sourceDurationMs = synth.durationMs,
                    transform = ClipTransform(scale = 0.62f, offsetX = 0.16f, offsetY = 0.16f),
                    cutout = CutoutConfig(enabled = bgCutout),
                    avatarConfig = AvatarOverlayConfig(
                        persona = persona,
                        script = script.trim(),
                        lipSyncPeaks = synth.peaks.toList(),
                        bgCutoutEnabled = bgCutout,
                        showStudioBadge = showBadge
                    )
                )
                val voiceClip = TimelineClip(
                    id = voiceId,
                    title = "Avatar Voice: ${persona.label}",
                    sourceType = MediaSourceType.DEVICE_AUDIO,
                    mediaPath = synth.wavFile.absolutePath,
                    startMs = startAt,
                    durationMs = synth.durationMs,
                    sourceDurationMs = synth.durationMs,
                    volume = 1.0f,
                    demoAudioStem = AudioStemRole.VOCALS
                )

                commitTimelineMutation(selectedOverride = avatarId) { tl ->
                    val withAvatar = TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, avatarClip)
                    TimelineReducer.addClipToTrack(withAvatar, TrackType.AUDIO, voiceClip)
                }
                preferencesRepository.consumeAiTokens(10)
                _editorState.update {
                    it.copy(
                        isGeneratingAiProAsset = false,
                        isAiAvatarStudioOpen = false,
                        playheadMs = startAt + 100L
                    )
                }
                showMessage("Added lip-sync ${persona.label} overlay + synced voice track!")
            } catch (e: Exception) {
                _editorState.update { it.copy(isGeneratingAiProAsset = false) }
                showMessage("Avatar generation notice: ${e.message ?: "unable to create avatar"}")
            }
        }
    }

    // ---- Watermark-Free MP4 Export (100% Free including 4K UHD, Optical Flow & AI Super-Res) ----

    fun startExport(
        config: ExportSettingsConfig,
        batchSegments: List<TimelineExportSegment>? = null
    ) {
        val project = _editorState.value.project ?: return
        stopPlayback()
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            val initMsg = if (config.audioOnly) {
                "Preparing ${config.audioFormat.label} audio export..."
            } else {
                "Preparing hardware ${config.resolution.label} @ ${config.fps}fps export..."
            }
            _editorState.update { it.copy(exportState = ExportUiState.Exporting(0.01f, initMsg)) }
            try {
                if (batchSegments.isNullOrEmpty()) {
                    val result = videoExporter.exportProject(
                        projectTitle = project.title,
                        timeline = project.timeline,
                        config = config
                    ) { progress, msg ->
                        _editorState.update { it.copy(exportState = ExportUiState.Exporting(progress, msg)) }
                    }
                    preferencesRepository.incrementExportCount()
                    _editorState.update { it.copy(exportState = ExportUiState.Completed(listOf(result))) }
                } else {
                    val results = mutableListOf<ExportResult>()
                    val totalParts = batchSegments.size
                    batchSegments.forEachIndexed { idx, seg ->
                        val res = videoExporter.exportProject(
                            projectTitle = project.title,
                            timeline = project.timeline,
                            config = config,
                            rangeStartMs = seg.startMs,
                            rangeEndMs = seg.endMs,
                            fileNameSuffix = "Part${seg.partNumber}"
                        ) { partProgress, msg ->
                            val overall = ((idx + partProgress) / totalParts).coerceIn(0f, 1f)
                            _editorState.update {
                                it.copy(
                                    exportState = ExportUiState.Exporting(
                                        progress = overall,
                                        statusMessage = "${seg.label} (${idx + 1}/$totalParts) • $msg"
                                    )
                                )
                            }
                        }
                        results.add(res)
                        preferencesRepository.incrementExportCount()
                    }
                    _editorState.update { it.copy(exportState = ExportUiState.Completed(results)) }
                }
            } catch (ce: CancellationException) {
                // Clean user cancel via top-left ✕ button — return quietly to timeline
                _editorState.update { it.copy(exportState = ExportUiState.Idle) }
                throw ce
            } catch (e: Exception) {
                _editorState.update {
                    it.copy(exportState = ExportUiState.Error(e.message ?: "Export failed on this device"))
                }
            }
        }
    }

    // ---- Main Video Track Transitions & Break ('✕') Short-Form Segment Slicing ----

    fun openTransitionPicker(incomingClipId: String, seamTimeMs: Long) {
        stopPlayback()
        _editorState.update {
            it.copy(
                activeTransitionClipId = incomingClipId,
                playheadMs = seamTimeMs.coerceAtLeast(0L),
                is3DPerspectiveModeOpen = false,
                isCamera3DSheetOpen = false,
                isCollagePrintDrawerOpen = false
            )
        }
    }

    fun closeTransitionPicker() {
        if (isAutoPreviewMuted) stopPlayback()
        _editorState.update { it.copy(activeTransitionClipId = null) }
    }

    fun setActiveClipTransition(config: ClipTransitionConfig, autoPreview: Boolean = false) {
        val targetId = _editorState.value.activeTransitionClipId ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.setClipTransition(tl, targetId, config)
        }
        if (!config.isActive) {
            if (isAutoPreviewMuted) stopPlayback()
            val pair = _editorState.value.activeTransitionPair
            if (pair != null) seekTo(pair.second.startMs)
        } else if (autoPreview) {
            previewActiveTransition()
        }
    }

    fun previewActiveTransition() {
        val pair = _editorState.value.activeTransitionPair ?: return
        val (outClip, inClip) = pair
        val transition = inClip.transitionIn ?: return
        if (!transition.isActive) return
        val seamMs = inClip.startMs
        val maxHalf = minOf(outClip.durationMs / 2L, inClip.durationMs / 2L).coerceAtLeast(50L)
        val clampedDur = transition.durationMs.coerceIn(300L, 1760L)
        val halfDur = (clampedDur / 2L).coerceIn(50L, maxHalf)
        val windowStart = (seamMs - halfDur).coerceAtLeast(0L)
        val windowDuration = (halfDur * 2L).coerceIn(300L, 1760L)
        playMutedWindowPreview(startMs = windowStart, durationMs = windowDuration)
    }

    fun applyTransitionToAllCuts(config: ClipTransitionConfig) {
        commitTimelineMutation { tl ->
            TimelineReducer.applyTransitionToAllMainVideoCuts(tl, config)
        }
        val msg = if (config.type == VideoTransitionType.NONE) {
            "Reset all Main Video cuts to hard cuts"
        } else {
            "Applied ${config.type.label} (${String.format(java.util.Locale.US, "%.1fs", config.durationMs / 1000f)}) to all Main Video cuts!"
        }
        showMessage(msg)
    }

    fun addBreakMarkerAtPlayhead() {
        val playhead = _editorState.value.playheadMs
        val pxToleranceMs = (12f / (_editorState.value.timelinePxPerSec / 1000f).coerceAtLeast(0.01f)).toLong()
        val effectiveToleranceMs = maxOf(200L, pxToleranceMs)
        var result: TimelineReducer.BreakActionResult = TimelineReducer.BreakActionResult.NotOnSeam
        var nextPartCount = 1
        commitTimelineMutation { tl ->
            val res = TimelineReducer.toggleOrAddBreakMarkerAtSeam(tl, playhead, effectiveToleranceMs)
            result = res
            when (res) {
                is TimelineReducer.BreakActionResult.Added -> {
                    nextPartCount = res.timeline.computeExportSegments().size
                    res.timeline
                }
                is TimelineReducer.BreakActionResult.Removed -> res.timeline
                TimelineReducer.BreakActionResult.NotOnSeam -> tl
            }
        }
        when (result) {
            is TimelineReducer.BreakActionResult.Added -> {
                showMessage("Break placed between clips — $nextPartCount export parts")
            }
            is TimelineReducer.BreakActionResult.Removed -> {
                showMessage("Break Marker removed")
            }
            TimelineReducer.BreakActionResult.NotOnSeam -> {
                showMessage("Place Break between two clips (split the clip first)")
            }
        }
    }

    fun moveBreakMarker(markerId: String, newTimeMs: Long) {
        commitTimelineMutation { tl ->
            TimelineReducer.moveBreakMarker(tl, markerId, newTimeMs)
        }
    }

    fun deleteBreakMarker(markerId: String) {
        commitTimelineMutation { tl ->
            TimelineReducer.deleteBreakMarker(tl, markerId)
        }
        showMessage("Break Marker removed")
    }

    fun clearAllBreakMarkers() {
        commitTimelineMutation { tl ->
            TimelineReducer.clearAllBreakMarkers(tl)
        }
        showMessage("Cleared all Break Markers")
    }

    // ---- Phase H: Animated Frames, 3D Perspective Wall-Warp, 3D Camera & Z-Depth, Collage FX, Compound Clips ----

    fun set3DPerspectiveModeOpen(open: Boolean) {
        val st = _editorState.value
        val canOpen = open && st.selectedClip?.sourceType == MediaSourceType.TEXT_ONLY
        _editorState.update {
            it.copy(
                is3DPerspectiveModeOpen = canOpen,
                activeTransitionClipId = if (canOpen) null else it.activeTransitionClipId,
                isCamera3DSheetOpen = if (canOpen) false else it.isCamera3DSheetOpen,
                isCollagePrintDrawerOpen = if (canOpen) false else it.isCollagePrintDrawerOpen
            )
        }
    }

    fun setCamera3DSheetOpen(open: Boolean) {
        _editorState.update {
            it.copy(
                isCamera3DSheetOpen = open,
                is3DPerspectiveModeOpen = if (open) false else it.is3DPerspectiveModeOpen,
                isCollagePrintDrawerOpen = if (open) false else it.isCollagePrintDrawerOpen
            )
        }
    }

    fun setCollagePrintDrawerOpen(open: Boolean) {
        _editorState.update {
            it.copy(
                isCollagePrintDrawerOpen = open,
                is3DPerspectiveModeOpen = if (open) false else it.is3DPerspectiveModeOpen,
                isCamera3DSheetOpen = if (open) false else it.isCamera3DSheetOpen
            )
        }
    }

    fun addAnimatedFrameClip(config: AnimatedFrameConfig, wrapSelectedPip: Boolean = false) {
        val st = _editorState.value
        val selected = st.selectedClip
        val canWrapPip = wrapSelectedPip && selected != null && selected.sourceType in setOf(
            MediaSourceType.DEVICE_VIDEO,
            MediaSourceType.DEVICE_IMAGE,
            MediaSourceType.DEMO_SCENE,
            MediaSourceType.FREEZE_IMAGE,
            MediaSourceType.AI_AVATAR,
            MediaSourceType.ANIMATED_STICKER,
            MediaSourceType.COMPOUND_CLIP
        )
        val startAt = if (canWrapPip && selected != null) selected.startMs else st.playheadMs
        val duration = if (canWrapPip && selected != null) selected.durationMs else 4500L
        val frameTransform = if (canWrapPip && selected != null) selected.transform else ClipTransform()
        val newId = "frame_${UUID.randomUUID().toString().take(8)}"
        val frameClip = TimelineClip(
            id = newId,
            title = if (canWrapPip && selected != null) "${config.style.label} · PIP" else config.style.label,
            sourceType = MediaSourceType.ANIMATED_FRAME,
            startMs = startAt,
            durationMs = duration,
            sourceDurationMs = duration,
            transform = frameTransform,
            animatedFrame = config
        )
        commitTimelineMutation(selectedOverride = newId) { tl ->
            TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, frameClip)
        }
        val targetMsg = if (canWrapPip && selected != null) "around \"${selected.title}\"" else "to timeline"
        showMessage("Added \"${config.style.label}\" (${config.shape.label}) $targetMsg!")
    }

    fun addMagnifierClip() {
        val startAt = _editorState.value.playheadMs
        val newId = "mag_${UUID.randomUUID().toString().take(8)}"
        val magClip = TimelineClip(
            id = newId,
            title = "Magnify Loupe",
            sourceType = MediaSourceType.MAGNIFIER,
            startMs = startAt,
            durationMs = 4500L,
            sourceDurationMs = 4500L,
            magnifier = MagnifierConfig(
                zoomFactor = 2.0f,
                lensSizeFraction = 0.30f,
                lensShape = MagnifierLensShape.CIRCLE
            )
        )
        commitTimelineMutation(selectedOverride = newId) { tl ->
            TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, magClip)
        }
        showMessage("Added Magnifier Loupe — drag lens on preview or wrap with an Animated Frame!")
    }

    fun updateSelectedClipMagnifier(updater: (MagnifierConfig) -> MagnifierConfig) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipMagnifier(tl, clip.id, updater)
        }
    }

    fun updateSelectedTextPerspective3D(updater: (Text3DPerspectiveConfig) -> Text3DPerspectiveConfig) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipTextPerspective3D(tl, clip.id, updater)
        }
    }

    fun updateSelectedClipZDepth(zDepth: Float) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipZDepth(tl, clip.id, zDepth)
        }
    }

    fun updateSelectedClipCollagePrint(updater: (CollagePrintConfig) -> CollagePrintConfig) {
        val clip = ensureSelectedClipUnlocked() ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClipCollagePrint(tl, clip.id, updater)
        }
    }

    fun setCamera3DEnabled(enabled: Boolean) {
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.setCamera3DEnabled(tl, enabled)
        }
    }

    fun updateCamera3D(updater: (CameraTrackConfig) -> CameraTrackConfig) {
        val playhead = _editorState.value.playheadMs
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateCamera3D(tl, playhead, updater)
        }
    }

    fun toggleCamera3DKeyframe() {
        val playhead = _editorState.value.playheadMs
        var wasAdded = false
        commitTimelineMutation { tl ->
            val (next, added) = TimelineReducer.toggleCamera3DKeyframe(tl, playhead)
            wasAdded = added
            next
        }
        showMessage(if (wasAdded) "◆ 3D Camera keyframe placed!" else "◇ 3D Camera keyframe removed")
    }

    fun toggleMultiSelectMode() {
        _editorState.update { st ->
            val next = !st.isMultiSelectMode
            st.copy(
                isMultiSelectMode = next,
                multiSelectedClipIds = if (next && st.selectedClipId != null) setOf(st.selectedClipId) else emptySet()
            )
        }
    }

    fun toggleClipInMultiSelect(clipId: String) {
        _editorState.update { st ->
            val nextSet = if (clipId in st.multiSelectedClipIds) {
                st.multiSelectedClipIds - clipId
            } else {
                st.multiSelectedClipIds + clipId
            }
            st.copy(multiSelectedClipIds = nextSet)
        }
    }

    fun groupSelectedIntoCompoundClip() {
        val st = _editorState.value
        val picked = st.multiSelectedClipIds
        if (picked.size < 2) {
            showMessage("Select at least 2 visual clips to create a Compound Clip")
            return
        }
        var createdId: String? = null
        commitTimelineMutation { tl ->
            val (next, compId) = TimelineReducer.createCompoundClip(tl, picked)
            createdId = compId
            next
        }
        if (createdId != null) {
            _editorState.update {
                it.copy(
                    isMultiSelectMode = false,
                    multiSelectedClipIds = emptySet(),
                    selectedClipId = createdId
                )
            }
            showMessage("Grouped ${picked.size} layers into a Compound Clip! Double-tap to edit inside.")
        } else {
            showMessage("Pick at least 2 visual clips (Video, Overlay, or Text)")
        }
    }

    fun ungroupSelectedCompoundClip() {
        val clip = _editorState.value.selectedClip ?: return
        if (clip.sourceType != MediaSourceType.COMPOUND_CLIP) return
        commitTimelineMutation { tl ->
            TimelineReducer.ungroupCompoundClip(tl, clip.id)
        }
        showMessage("Compound Clip ungrouped back to individual layers")
    }

    fun enterCompoundClip(compoundClipId: String) {
        val st = _editorState.value
        val compClip = st.project?.timeline?.tracks?.flatMap { it.clips }
            ?.firstOrNull { it.id == compoundClipId && it.sourceType == MediaSourceType.COMPOUND_CLIP }
            ?: return
        val firstNestedId = compClip.compoundData?.nestedTracks?.flatMap { it.clips }?.firstOrNull()?.id
        stopPlayback()
        _editorState.update {
            it.copy(
                activeCompoundClipId = compoundClipId,
                selectedClipId = firstNestedId,
                playheadMs = 0L,
                isMultiSelectMode = false,
                multiSelectedClipIds = emptySet(),
                is3DPerspectiveModeOpen = false
            )
        }
        showMessage("Editing inside \"${compClip.title}\" — tap Done to return")
    }

    fun exitCompoundClip() {
        val compId = _editorState.value.activeCompoundClipId ?: return
        stopPlayback()
        _editorState.update {
            it.copy(
                activeCompoundClipId = null,
                selectedClipId = compId,
                is3DPerspectiveModeOpen = false
            )
        }
    }

    fun cancelOrDismissExport() {
        exportJob?.cancel()
        exportJob = null
        _editorState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun showMessage(msg: String) {
        _editorState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        _editorState.update { it.copy(snackbarMessage = null) }
    }

    private suspend fun generateAndAttachThumbnail(
        project: VideoProject,
        forceRefresh: Boolean = false
    ): VideoProject {
        if (project.isCustomCover && !forceRefresh) return project
        return withContext(Dispatchers.Default) {
            val hasMainMedia = project.timeline.tracks
                .any { it.type == TrackType.VIDEO && it.clips.isNotEmpty() }
            if (!hasMainMedia) {
                return@withContext if (forceRefresh) {
                    project.copy(thumbnailPath = null, isCustomCover = false)
                } else {
                    project
                }
            }
            val ratio = project.timeline.effectiveAspectRatio()
            val maxEdge = 640
            val (thumbW, thumbH) = if (ratio >= 1f) {
                maxEdge to (maxEdge / ratio).roundToInt().coerceAtLeast(180)
            } else {
                (maxEdge * ratio).roundToInt().coerceAtLeast(180) to maxEdge
            }
            val firstClip = project.timeline.tracks
                .filter { it.type == TrackType.VIDEO }
                .flatMap { it.clips }
                .minByOrNull { it.startMs }
            val captureMs = firstClip?.let {
                (it.startMs + minOf(250L, it.durationMs / 3L)).coerceIn(it.startMs, it.endMs)
            } ?: 0L
            val cleanBmp = compositor.captureCleanCoverBitmap(
                timeline = project.timeline,
                timelineMs = captureMs,
                targetW = thumbW,
                targetH = thumbH
            ) ?: return@withContext project
            val path = assetStore.saveBitmapAsJpeg(
                bitmap = cleanBmp,
                directory = "thumbs",
                prefix = "cover_${project.id.take(6)}",
                quality = 85
            )
            cleanBmp.recycle()
            project.copy(thumbnailPath = path, isCustomCover = false)
        }
    }

    private fun refreshDefaultCoverForCurrentProject() {
        val current = _editorState.value.project ?: return
        if (current.isCustomCover) return
        viewModelScope.launch {
            val refreshed = generateAndAttachThumbnail(current, forceRefresh = false)
            if (refreshed.thumbnailPath == current.thumbnailPath) return@launch
            val latest = _editorState.value.project ?: return@launch
            if (latest.id != current.id || latest.isCustomCover) return@launch
            val updated = latest.copy(thumbnailPath = refreshed.thumbnailPath)
            _editorState.update { it.copy(project = updated) }
            projectRepository.saveProject(updated, touchLastOpened = false)
        }
    }

    fun saveCustomCoverBitmap(bitmap: Bitmap, onSaved: () -> Unit = {}) {
        val current = _editorState.value.project ?: return
        viewModelScope.launch {
            val savedPath = assetStore.saveBitmapAsJpeg(
                bitmap = bitmap,
                directory = "thumbs",
                prefix = "cover_${current.id.take(6)}",
                quality = 85
            )
            val latest = _editorState.value.project ?: return@launch
            if (latest.id != current.id) return@launch
            val updated = latest.copy(
                thumbnailPath = savedPath,
                isCustomCover = true,
                updatedAt = System.currentTimeMillis()
            )
            _editorState.update { it.copy(project = updated) }
            projectRepository.saveProject(updated, touchLastOpened = false)
            showMessage("Cover saved")
            onSaved()
        }
    }

    fun resetProjectCover(onReset: () -> Unit = {}) {
        val current = _editorState.value.project ?: return
        viewModelScope.launch {
            val unlocked = current.copy(isCustomCover = false)
            val refreshed = generateAndAttachThumbnail(unlocked, forceRefresh = true)
            val latest = _editorState.value.project ?: return@launch
            if (latest.id != current.id) return@launch
            val updated = latest.copy(
                thumbnailPath = refreshed.thumbnailPath,
                isCustomCover = false,
                updatedAt = System.currentTimeMillis()
            )
            _editorState.update { it.copy(project = updated) }
            projectRepository.saveProject(updated, touchLastOpened = false)
            showMessage("Cover reset to first frame")
            onReset()
        }
    }

    // ---- Phase C: Remote Assets, Caching, Sounds/Voice & Cloud Video Templates ----

    fun searchGiphyStickers(query: String) {
        val key = apiKeySettings.value.giphyApiKey
        viewModelScope.launch {
            _assetsHubState.update { it.copy(isLoadingStickers = true, stickerError = null) }
            when (val res = remoteAssetRepository.searchGiphyStickers(query, key)) {
                is RemoteLoadResult.Success -> _assetsHubState.update {
                    it.copy(remoteStickers = res.data, isLoadingStickers = false, stickerError = null)
                }
                is RemoteLoadResult.Error -> _assetsHubState.update {
                    it.copy(remoteStickers = emptyList(), isLoadingStickers = false, stickerError = res.message)
                }
            }
        }
    }

    fun searchRemoteOverlays(query: String, provider: String) {
        val keys = apiKeySettings.value
        viewModelScope.launch {
            _assetsHubState.update { it.copy(isLoadingOverlays = true, overlayError = null) }
            val res = if (provider == "pixabay") {
                remoteAssetRepository.searchPixabayOverlays(query, keys.pixabayApiKey)
            } else {
                remoteAssetRepository.searchPexelsOverlays(query, keys.pexelsApiKey)
            }
            when (res) {
                is RemoteLoadResult.Success -> _assetsHubState.update {
                    it.copy(remoteOverlays = res.data, isLoadingOverlays = false, overlayError = null)
                }
                is RemoteLoadResult.Error -> _assetsHubState.update {
                    it.copy(remoteOverlays = emptyList(), isLoadingOverlays = false, overlayError = res.message)
                }
            }
        }
    }

    fun searchRemoteAudio(query: String, provider: String = "audius") {
        val keys = apiKeySettings.value
        viewModelScope.launch {
            _assetsHubState.update { it.copy(isLoadingAudio = true, audioError = null) }
            val res = if (provider == "freesound") {
                remoteAssetRepository.searchFreesoundAudio(query, keys.freesoundApiKey)
            } else {
                remoteAssetRepository.searchAudiusTracks(query)
            }
            when (res) {
                is RemoteLoadResult.Success -> _assetsHubState.update {
                    it.copy(remoteAudio = res.data, isLoadingAudio = false, audioError = null)
                }
                is RemoteLoadResult.Error -> _assetsHubState.update {
                    it.copy(remoteAudio = emptyList(), isLoadingAudio = false, audioError = res.message)
                }
            }
        }
    }

    fun loadCustomCdnManifest(url: String) {
        viewModelScope.launch {
            _assetsHubState.update { it.copy(isLoadingCdn = true, cdnError = null) }
            when (val res = remoteAssetRepository.fetchCustomCdnManifest(url)) {
                is RemoteLoadResult.Success -> {
                    preferencesRepository.saveLastCustomCdnUrl(url)
                    _assetsHubState.update {
                        it.copy(customCdnPack = res.data, isLoadingCdn = false, cdnError = null)
                    }
                    showMessage("Loaded ${res.data.items.size} items from ${res.data.packName}")
                }
                is RemoteLoadResult.Error -> {
                    _assetsHubState.update {
                        it.copy(isLoadingCdn = false, cdnError = res.message)
                    }
                }
            }
        }
    }

    fun addBuiltInSticker(sticker: AnimatedStickerType) {
        val startAt = _editorState.value.playheadMs
        val newId = "stk_${UUID.randomUUID().toString().take(8)}"
        val clip = TimelineClip(
            id = newId,
            title = sticker.label,
            sourceType = MediaSourceType.ANIMATED_STICKER,
            stickerType = sticker,
            startMs = startAt,
            durationMs = 4500L,
            sourceDurationMs = 4500L,
            transform = ClipTransform(scale = 0.85f)
        )
        commitTimelineMutation(selectedOverride = newId) { tl ->
            TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, clip)
        }
        showMessage("Added animated sticker: ${sticker.label}")
    }

    fun addBuiltInMotionOverlay(preset: MotionOverlayPreset, blendMode: BlendModeOption) {
        val startAt = _editorState.value.playheadMs
        val newId = "ovm_${UUID.randomUUID().toString().take(8)}"
        val clip = TimelineClip(
            id = newId,
            title = preset.label,
            sourceType = MediaSourceType.MOTION_OVERLAY,
            motionOverlayPreset = preset,
            blendMode = blendMode,
            opacity = if (blendMode == BlendModeOption.MULTIPLY) 0.65f else 0.85f,
            startMs = startAt,
            durationMs = 6000L,
            sourceDurationMs = 6000L
        )
        commitTimelineMutation(selectedOverride = newId) { tl ->
            TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, clip)
        }
        showMessage("Added ${preset.label} (${blendMode.label} blend)")
    }

    fun insertOrCacheRemoteAsset(item: RemoteAssetItem, preferredBlendMode: BlendModeOption = BlendModeOption.SCREEN) {
        // LUT items apply directly without file download
        if (item.kind == "lut") {
            val preset = FilterPresetCatalog.presets.firstOrNull { it.id == item.filterPresetId }
                ?: FilterPresetCatalog.presets.firstOrNull { it.id == "moody_film" }
            if (preset != null) {
                applyFilterPresetToSelectedClip(preset)
            }
            return
        }

        viewModelScope.launch {
            _assetsHubState.update { it.copy(downloadingAssetIds = it.downloadingAssetIds + item.id) }
            val result = remoteAssetRepository.getOrDownloadAsset(item)
            _assetsHubState.update { it.copy(downloadingAssetIds = it.downloadingAssetIds - item.id) }

            result.onSuccess { cached ->
                insertCachedAsset(cached, preferredBlendMode)
            }.onFailure { err ->
                showMessage("Cache download failed: ${err.message ?: "check connection"}")
            }
        }
    }

    fun insertCachedAsset(cached: CachedAssetEntity, preferredBlendMode: BlendModeOption = BlendModeOption.SCREEN) {
        val startAt = _editorState.value.playheadMs
        val newId = "rem_${UUID.randomUUID().toString().take(8)}"
        when {
            cached.kind == "audio" || cached.mimeType.startsWith("audio/") -> {
                val clip = TimelineClip(
                    id = newId,
                    title = cached.title,
                    sourceType = MediaSourceType.DEVICE_AUDIO,
                    mediaPath = cached.localPath,
                    startMs = startAt,
                    durationMs = 15_000L,
                    sourceDurationMs = 15_000L
                )
                commitTimelineMutation(selectedOverride = newId) { tl ->
                    TimelineReducer.addClipToTrack(tl, TrackType.AUDIO, clip)
                }
                showMessage("Added cached audio: ${cached.title}")
            }
            cached.mimeType.startsWith("video/") -> {
                val clip = TimelineClip(
                    id = newId,
                    title = cached.title,
                    sourceType = MediaSourceType.DEVICE_VIDEO,
                    mediaPath = cached.localPath,
                    blendMode = preferredBlendMode,
                    opacity = 0.85f,
                    startMs = startAt,
                    durationMs = 6000L,
                    sourceDurationMs = 6000L
                )
                commitTimelineMutation(selectedOverride = newId) { tl ->
                    TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, clip)
                }
                showMessage("Added cached overlay (${preferredBlendMode.label}): ${cached.title}")
            }
            cached.kind == "font" || cached.mimeType.startsWith("font/") -> {
                showMessage("Cached font pack \"${cached.title}\" locally ✓")
            }
            else -> {
                val isOverlay = cached.kind == "overlay"
                val clip = TimelineClip(
                    id = newId,
                    title = cached.title,
                    sourceType = MediaSourceType.DEVICE_IMAGE,
                    mediaPath = cached.localPath,
                    blendMode = if (isOverlay) preferredBlendMode else BlendModeOption.NORMAL,
                    transform = if (isOverlay) ClipTransform() else ClipTransform(scale = 0.55f),
                    startMs = startAt,
                    durationMs = 5000L,
                    sourceDurationMs = 5000L
                )
                commitTimelineMutation(selectedOverride = newId) { tl ->
                    TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, clip)
                }
                showMessage("Added cached ${if (isOverlay) "overlay" else "sticker"}: ${cached.title}")
            }
        }
    }

    fun extractAudioFromVideo(uri: Uri) {
        viewModelScope.launch {
            _assetsHubState.update { it.copy(isExtractingAudio = true) }
            val res = VideoAudioExtractor.extractAudioFromVideoUri(getApplication(), uri)
            _assetsHubState.update { it.copy(isExtractingAudio = false) }
            res.onSuccess { extracted ->
                val saved = SavedAudioEntity(
                    id = "ext_${UUID.randomUUID().toString().take(8)}",
                    title = extracted.title,
                    artist = "Extracted from Video",
                    sourceLabel = "Extracted",
                    localPath = extracted.localPath,
                    durationMs = extracted.durationMs,
                    createdAt = System.currentTimeMillis()
                )
                database.savedAudioDao().upsert(saved)
                insertSavedAudio(saved)
            }.onFailure { err ->
                showMessage(err.message ?: "Could not extract audio from this video")
            }
        }
    }

    fun startVoiceRecording() {
        stopPlayback()
        stopAuditionAudio()
        val result = voiceRecorder.startRecording()
        if (result.isFailure) {
            showMessage("Microphone recording unavailable: ${result.exceptionOrNull()?.message ?: "permission required"}")
            return
        }
        _assetsHubState.update { it.copy(isVoiceRecording = true, voiceRecordMs = 0L, voiceAmplitude = 0.12f) }
        voiceTimerJob?.cancel()
        voiceTimerJob = viewModelScope.launch {
            while (isActive && voiceRecorder.isRecording) {
                _assetsHubState.update {
                    it.copy(
                        voiceRecordMs = voiceRecorder.getElapsedMs(),
                        voiceAmplitude = voiceRecorder.getNormalizedAmplitude()
                    )
                }
                delay(80L)
            }
        }
    }

    fun stopAndSaveVoiceRecording() {
        voiceTimerJob?.cancel()
        voiceTimerJob = null
        val recorded = voiceRecorder.stopRecording()
        _assetsHubState.update { it.copy(isVoiceRecording = false, voiceRecordMs = 0L, voiceAmplitude = 0f) }
        if (recorded == null) {
            showMessage("Voice recording was too short")
            return
        }
        viewModelScope.launch {
            val entity = SavedAudioEntity(
                id = "mic_${UUID.randomUUID().toString().take(8)}",
                title = recorded.title,
                artist = userProfile.value.displayName,
                sourceLabel = "Voiceover",
                localPath = recorded.localPath,
                durationMs = recorded.durationMs,
                createdAt = System.currentTimeMillis()
            )
            database.savedAudioDao().upsert(entity)
            insertSavedAudio(entity)
        }
    }

    fun cancelVoiceRecording() {
        voiceTimerJob?.cancel()
        voiceTimerJob = null
        voiceRecorder.cancelRecording()
        _assetsHubState.update { it.copy(isVoiceRecording = false, voiceRecordMs = 0L, voiceAmplitude = 0f) }
    }

    fun insertSavedAudio(audio: SavedAudioEntity) {
        val startAt = _editorState.value.playheadMs
        val newId = "aud_${UUID.randomUUID().toString().take(8)}"
        val clip = TimelineClip(
            id = newId,
            title = audio.title,
            sourceType = MediaSourceType.DEVICE_AUDIO,
            mediaPath = audio.localPath,
            startMs = startAt,
            durationMs = audio.durationMs.coerceIn(1000L, 120_000L),
            sourceDurationMs = audio.durationMs.coerceIn(1000L, 120_000L),
            volume = 1.0f
        )
        commitTimelineMutation(selectedOverride = newId) { tl ->
            TimelineReducer.addClipToTrack(tl, TrackType.AUDIO, clip)
        }
        showMessage("Added \"${audio.title}\" to Audio & SFX track")
    }

    fun deleteSavedAudio(id: String) {
        viewModelScope.launch {
            database.savedAudioDao().deleteById(id)
        }
    }

    fun toggleAuditionAudio(id: String, sourcePathOrUrl: String) {
        stopPlayback()
        auditionPlayer.togglePreview(id, sourcePathOrUrl) { active ->
            _assetsHubState.update { it.copy(auditioningAudioId = active) }
        }
    }

    fun stopAuditionAudio() {
        auditionPlayer.stop()
        _assetsHubState.update { it.copy(auditioningAudioId = null) }
    }

    fun toggleTemplateBookmark(templateId: String) {
        viewModelScope.launch {
            val current = database.templatePrefDao().getById(templateId) ?: TemplatePrefEntity(templateId)
            val next = current.copy(isBookmarked = !current.isBookmarked, updatedAt = System.currentTimeMillis())
            database.templatePrefDao().upsert(next)
            showMessage(if (next.isBookmarked) "Template saved to Bookmarks" else "Removed from Saved")
        }
    }

    fun toggleTemplateBlocked(templateId: String) {
        viewModelScope.launch {
            val current = database.templatePrefDao().getById(templateId) ?: TemplatePrefEntity(templateId)
            val next = current.copy(isBlocked = !current.isBlocked, updatedAt = System.currentTimeMillis())
            database.templatePrefDao().upsert(next)
            if (next.isBlocked && _editorState.value.project?.timeline?.activeTemplateId == templateId) {
                stripActiveTemplateInEditor()
            } else {
                showMessage(if (next.isBlocked) "Template hidden (🚫)" else "Template restored")
            }
        }
    }

    fun applyTemplateInEditor(preset: VideoTemplatePreset) {
        commitTimelineMutation { tl ->
            TimelineReducer.applyVideoTemplate(tl, preset)
        }
        showMessage("Applied template: ${preset.name}")
    }

    fun stripActiveTemplateInEditor() {
        val activeName = _editorState.value.project?.timeline?.activeTemplateName
        commitTimelineMutation { tl ->
            TimelineReducer.stripActiveTemplate(tl)
        }
        showMessage(if (activeName != null) "Removed template \"$activeName\" (🚫)" else "Template stripped from timeline")
    }

    fun createProjectFromTemplate(preset: VideoTemplatePreset, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val timeline = VideoTemplateCatalog.buildStandaloneTimeline(preset)
            val now = System.currentTimeMillis()
            val project = VideoProject(
                id = UUID.randomUUID().toString(),
                title = preset.name,
                status = ProjectStatus.DRAFT,
                aspectRatio = timeline.aspectRatio,
                durationMs = timeline.totalDurationMs,
                thumbnailPath = null,
                updatedAt = now,
                lastOpenedAt = now,
                timeline = timeline
            )
            val withThumb = generateAndAttachThumbnail(project)
            projectRepository.saveProject(withThumb)
            openProject(withThumb.id)
            onCreated(withThumb.id)
        }
    }

    // ---- Zuvio Cut: Photo Mode, Quick Tools, Smart Cloner, Templates, AI Lab, Spaces & JSON Extensions ----

    fun createPhotoProjectFromMedia(uri: Uri, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val imported = assetStore.importUriToLocalStorage(uri, forcedPrefix = "photo")
            val base = projectRepository.createEmptyProject("Photo Edit ${(allProjects.value.size + 1)}")
            val nextTimeline = if (imported != null) {
                val ratio = if (imported.height > 0) imported.width.toFloat() / imported.height else 4f / 5f
                val clip = TimelineClip(
                    id = "photo_${UUID.randomUUID().toString().take(8)}",
                    title = imported.displayName,
                    sourceType = MediaSourceType.DEVICE_IMAGE,
                    mediaPath = imported.localPath,
                    startMs = 0L,
                    durationMs = 5000L,
                    sourceDurationMs = 5000L
                )
                TimelineReducer.addClipToTrack(
                    base.timeline.copy(
                        aspectRatio = AspectRatioPreset.ORIGINAL,
                        originalAspectRatio = clampOriginalAspectRatio(ratio),
                        isPhotoProject = true
                    ),
                    TrackType.VIDEO,
                    clip
                )
            } else {
                base.timeline.copy(aspectRatio = AspectRatioPreset.RATIO_4_5, isPhotoProject = true)
            }
            val project = base.copy(
                aspectRatio = nextTimeline.aspectRatio,
                durationMs = nextTimeline.totalDurationMs,
                timeline = nextTimeline
            )
            val withThumb = generateAndAttachThumbnail(project)
            projectRepository.saveProject(withThumb)
            openProject(withThumb.id)
            onCreated(withThumb.id)
        }
    }

    fun createBlankPhotoProject(
        customTitle: String? = null,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val resolvedTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
                ?: "Photo Canvas ${(allProjects.value.size + 1)}"
            val base = projectRepository.createEmptyProject(resolvedTitle)
            val timeline = base.timeline.copy(aspectRatio = AspectRatioPreset.RATIO_4_5, isPhotoProject = true)
            val project = base.copy(aspectRatio = AspectRatioPreset.RATIO_4_5, timeline = timeline)
            val withThumb = generateAndAttachThumbnail(project)
            projectRepository.saveProject(withThumb)
            openProject(withThumb.id)
            onCreated(withThumb.id)
        }
    }

    fun launchQuickTool(tool: QuickToolAction, onOpenEditor: () -> Unit) {
        viewModelScope.launch {
            val isPhotoTool = tool == QuickToolAction.PHOTO_TOOLS ||
                tool == QuickToolAction.AI_PHOTO_EDITOR ||
                tool == QuickToolAction.COVER_MAKER
            val existing = allProjects.value.firstOrNull {
                if (isPhotoTool) it.timeline.isPhotoProject else true
            }
            if (existing != null) {
                openProject(existing.id)
            } else {
                val proj = if (isPhotoTool) {
                    val base = projectRepository.createEmptyProject("${tool.label} Studio")
                    base.copy(
                        aspectRatio = AspectRatioPreset.RATIO_4_5,
                        timeline = base.timeline.copy(aspectRatio = AspectRatioPreset.RATIO_4_5, isPhotoProject = true)
                    )
                } else {
                    projectRepository.createDemoProject("${tool.label} Edit")
                }
                val withThumb = generateAndAttachThumbnail(proj)
                projectRepository.saveProject(withThumb)
                openProject(withThumb.id)
            }
            _pendingQuickTool.value = tool to ((_pendingQuickTool.value?.second ?: 0) + 1)
            onOpenEditor()
        }
    }

    fun consumePendingQuickTool() {
        _pendingQuickTool.value = null
    }

    // ---- Smart Template Link & Reference Video Cloner ----

    fun openTemplateCloner(prefillUrl: String? = null) {
        clonerJob?.cancel()
        _clonerState.value = TemplateClonerUiState(
            isOpen = true,
            initialUrl = prefillUrl.orEmpty(),
            highlightLocalBackup = false
        )
    }

    fun dismissTemplateCloner() {
        clonerJob?.cancel()
        clonerJob = null
        _clonerState.value = TemplateClonerUiState(isOpen = false)
    }

    fun analyzeTemplateClone(rawUrl: String, referenceVideoUri: Uri?) {
        clonerJob?.cancel()
        clonerJob = viewModelScope.launch {
            _clonerState.update {
                it.copy(
                    isAnalyzing = true,
                    progress = 0.04f,
                    statusText = "Preparing real link & media analyzer...",
                    blueprint = null,
                    errorMessage = null,
                    highlightLocalBackup = false
                )
            }
            try {
                val localVideoPath = if (referenceVideoUri != null) {
                    _clonerState.update { it.copy(progress = 0.10f, statusText = "Importing local reference MP4...") }
                    assetStore.importUriToLocalStorage(referenceVideoUri, forcedPrefix = "ref_clone")?.localPath
                } else null

                if (rawUrl.isBlank() && localVideoPath == null) {
                    _clonerState.update {
                        it.copy(
                            isAnalyzing = false,
                            errorMessage = "Paste a CapCut / Instagram Reels link or upload a local MP4 file below.",
                            highlightLocalBackup = true
                        )
                    }
                    return@launch
                }

                val blueprint = templateClonerEngine.analyzeTemplate(
                    rawUrl = rawUrl,
                    referenceVideoPath = localVideoPath
                ) { prog, msg ->
                    _clonerState.update { it.copy(progress = prog, statusText = msg) }
                }
                val traySlots = blueprint.slots.map { slot ->
                    TemplateSlotSpec(
                        index = slot.index,
                        durationMs = slot.durationMs,
                        hintLabel = slot.transitionDisplayName,
                        cutoutRecommended = slot.cutoutRecommended
                    )
                }
                _clonerState.update {
                    it.copy(
                        isOpen = false,
                        isAnalyzing = false,
                        progress = 1f,
                        statusText = "Blueprint ready",
                        blueprint = blueprint,
                        errorMessage = null,
                        highlightLocalBackup = false
                    )
                }
                // Automatically slide open the CapCut-style bottom Slot Selector Tray right after detecting real cuts!
                _slotTrayRequest.value = SlotTrayRequest.FromClonerBlueprint(
                    blueprint = blueprint,
                    slots = traySlots
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _clonerState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = e.message ?: "Unable to resolve link or analyze video. Try uploading a local MP4 below.",
                        highlightLocalBackup = true
                    )
                }
            }
        }
    }

    fun openSlotTrayFromCloner() {
        val bp = _clonerState.value.blueprint ?: return
        val traySlots = bp.slots.map { slot ->
            TemplateSlotSpec(
                index = slot.index,
                durationMs = slot.durationMs,
                hintLabel = slot.transitionDisplayName,
                cutoutRecommended = slot.cutoutRecommended
            )
        }
        _clonerState.update { it.copy(isOpen = false) }
        _slotTrayRequest.value = SlotTrayRequest.FromClonerBlueprint(bp, traySlots)
    }

    fun openSlotTrayForFeedTemplate(item: FeedTemplateItem) {
        val slots = buildSlotsForFeedTemplate(item)
        _slotTrayRequest.value = SlotTrayRequest.FromFeedTemplate(item, slots)
    }

    private fun buildSlotsForFeedTemplate(item: FeedTemplateItem): List<TemplateSlotSpec> {
        val parsed = if (!item.customTimelineJson.isNullOrBlank()) {
            runCatching { timelineJsonAdapter.fromJson(item.customTimelineJson) }.getOrNull()
        } else null
        val customVideoClips = parsed?.tracks
            ?.firstOrNull { it.type == TrackType.VIDEO }
            ?.clips
            ?.sortedBy { it.startMs }
            .orEmpty()
        if (customVideoClips.isNotEmpty()) {
            return customVideoClips.mapIndexed { idx, clip ->
                TemplateSlotSpec(
                    index = idx + 1,
                    durationMs = clip.durationMs.coerceAtLeast(500L),
                    hintLabel = clip.title.take(14).ifBlank { "Clip ${idx + 1}" }
                )
            }
        }
        val count = item.clipCount.coerceIn(1, 12)
        val perSlotMs = (item.durationMs / count).coerceAtLeast(1200L)
        return List(count) { idx ->
            TemplateSlotSpec(
                index = idx + 1,
                durationMs = perSlotMs,
                hintLabel = when (idx) {
                    0 -> "Intro Hook"
                    count - 1 -> "Outro Shot"
                    else -> "Beat Cut ${idx + 1}"
                }
            )
        }
    }

    fun dismissSlotTray() {
        _slotTrayRequest.value = null
    }

    fun confirmSlotTraySelection(
        slotUris: Map<Int, Uri>,
        includeTemplateAudio: Boolean = true,
        onCreated: () -> Unit
    ) {
        val req = _slotTrayRequest.value ?: return
        _slotTrayRequest.value = null
        viewModelScope.launch {
            val importedMap = mutableMapOf<Int, com.example.data.ImportedMediaResult>()
            slotUris.entries.sortedBy { it.key }.forEach { (idx, uri) ->
                val imported = assetStore.importUriToLocalStorage(uri, forcedPrefix = "slot_${idx + 1}")
                if (imported != null) importedMap[idx] = imported
            }

            when (req) {
                is SlotTrayRequest.FromClonerBlueprint -> {
                    val project = templateClonerEngine.buildProjectFromBlueprintBySlots(
                        blueprint = req.blueprint,
                        slotMedia = importedMap,
                        includeTemplateAudio = includeTemplateAudio
                    )
                    val withThumb = generateAndAttachThumbnail(project)
                    projectRepository.saveProject(withThumb)
                    openProject(withThumb.id)
                    val audioSuffix = if (includeTemplateAudio && !req.blueprint.extractedAudioPath.isNullOrBlank()) {
                        " + original audio"
                    } else ""
                    showMessage("Loaded \"${withThumb.title}\" with ${importedMap.size} clips$audioSuffix!")
                    onCreated()
                }
                is SlotTrayRequest.FromFeedTemplate -> {
                    val baseTimeline = buildBaseTimelineForFeedTemplate(req.template)
                    val hydratedTimeline = hydrateTemplateTimelineWithUserSlots(baseTimeline, req.slots, importedMap)
                    val now = System.currentTimeMillis()
                    val project = VideoProject(
                        id = UUID.randomUUID().toString(),
                        title = req.template.title,
                        status = ProjectStatus.DRAFT,
                        aspectRatio = hydratedTimeline.aspectRatio,
                        durationMs = hydratedTimeline.totalDurationMs,
                        thumbnailPath = importedMap.values.firstOrNull { !it.isVideo }?.localPath,
                        updatedAt = now,
                        lastOpenedAt = now,
                        timeline = hydratedTimeline
                    )
                    val withThumb = generateAndAttachThumbnail(project)
                    projectRepository.saveProject(withThumb)
                    openProject(withThumb.id)
                    showMessage("Applied \"${req.template.title}\" with ${importedMap.size} gallery clips!")
                    onCreated()
                }
            }
        }
    }

    fun previewSlotTrayWithoutMedia(includeTemplateAudio: Boolean = true, onCreated: () -> Unit) {
        val req = _slotTrayRequest.value ?: return
        _slotTrayRequest.value = null
        when (req) {
            is SlotTrayRequest.FromClonerBlueprint -> {
                _clonerState.update { it.copy(blueprint = req.blueprint) }
                previewClonedBlueprintOnly(includeTemplateAudio, onCreated)
            }
            is SlotTrayRequest.FromFeedTemplate -> {
                useFeedTemplate(req.template, onCreated)
            }
        }
    }

    private fun buildBaseTimelineForFeedTemplate(item: FeedTemplateItem): ProjectTimeline {
        val builtIn = item.preset
        if (builtIn != null) return VideoTemplateCatalog.buildStandaloneTimeline(builtIn)
        val parsed = if (!item.customTimelineJson.isNullOrBlank()) {
            runCatching { timelineJsonAdapter.fromJson(item.customTimelineJson) }.getOrNull()
        } else null
        return parsed ?: VideoTemplateCatalog.buildStandaloneTimeline(videoTemplates.first())
    }

    private fun hydrateTemplateTimelineWithUserSlots(
        base: ProjectTimeline,
        slots: List<TemplateSlotSpec>,
        slotMedia: Map<Int, com.example.data.ImportedMediaResult>
    ): ProjectTimeline {
        if (slotMedia.isEmpty()) return base
        val ordered = slotMedia.entries.sortedBy { it.key }.map { it.value }
        val updatedTracks = base.tracks.map { track ->
            if (track.type != TrackType.VIDEO) return@map track
            val existingClips = track.clips.sortedBy { it.startMs }
            if (existingClips.size >= slots.size && existingClips.isNotEmpty()) {
                val replaced = existingClips.mapIndexed { idx, clip ->
                    val picked = slotMedia[idx] ?: ordered[idx % ordered.size]
                    clip.copy(
                        title = picked.displayName,
                        sourceType = if (picked.isVideo) MediaSourceType.DEVICE_VIDEO else MediaSourceType.DEVICE_IMAGE,
                        mediaPath = picked.localPath,
                        demoSceneId = null,
                        sourceDurationMs = picked.durationMs.coerceAtLeast(clip.durationMs)
                    )
                }
                track.copy(clips = replaced)
            } else {
                // Split base single-clip template cleanly into the N selected media slots while preserving grade & animations
                val templateClip = existingClips.firstOrNull()
                var cursorMs = 0L
                val builtClips = slots.mapIndexed { idx, spec ->
                    val picked = slotMedia[idx] ?: ordered[idx % ordered.size]
                    val dur = spec.durationMs.coerceAtLeast(600L)
                    val newClip = (templateClip ?: TimelineClip(
                        id = "tpl_slot_$idx",
                        title = picked.displayName,
                        sourceType = MediaSourceType.DEVICE_IMAGE,
                        startMs = cursorMs,
                        durationMs = dur,
                        sourceDurationMs = dur
                    )).copy(
                        id = "tpl_slot_${idx}_${UUID.randomUUID().toString().take(5)}",
                        title = picked.displayName,
                        sourceType = if (picked.isVideo) MediaSourceType.DEVICE_VIDEO else MediaSourceType.DEVICE_IMAGE,
                        mediaPath = picked.localPath,
                        demoSceneId = null,
                        startMs = cursorMs,
                        durationMs = dur,
                        sourceDurationMs = picked.durationMs.coerceAtLeast(dur),
                        transitionIn = if (idx > 0) ClipTransitionConfig(VideoTransitionType.ZOOM_IN, 360L) else null
                    )
                    cursorMs += dur
                    newClip
                }
                track.copy(clips = builtClips)
            }
        }
        return base.copy(tracks = updatedTracks)
    }

    fun fillClonedTemplateWithClips(uris: List<Uri>, onCreated: () -> Unit) {
        val bp = _clonerState.value.blueprint ?: return
        viewModelScope.launch {
            _clonerState.update { it.copy(isAnalyzing = true, progress = 0.5f, statusText = "Importing your clips into slots...") }
            val importedList = uris.mapNotNull { uri ->
                assetStore.importUriToLocalStorage(uri, forcedPrefix = "slot")
            }
            val project = templateClonerEngine.buildProjectFromBlueprint(bp, importedList)
            val withThumb = generateAndAttachThumbnail(project)
            projectRepository.saveProject(withThumb)
            _clonerState.value = TemplateClonerUiState(isOpen = false)
            openProject(withThumb.id)
            showMessage("Cloned \"${withThumb.title}\" with ${bp.slots.size} synced slots!")
            onCreated()
        }
    }

    fun previewClonedBlueprintOnly(includeTemplateAudio: Boolean = true, onCreated: () -> Unit) {
        val bp = _clonerState.value.blueprint ?: return
        viewModelScope.launch {
            val project = templateClonerEngine.buildProjectFromBlueprint(bp, emptyList(), includeTemplateAudio)
            val withThumb = generateAndAttachThumbnail(project)
            projectRepository.saveProject(withThumb)
            _clonerState.value = TemplateClonerUiState(isOpen = false)
            openProject(withThumb.id)
            showMessage("Opened cloned blueprint — tap any slot to replace with your clip!")
            onCreated()
        }
    }

    // ---- Templates Feed, Collections & JSON Template Import/Export ----

    fun useFeedTemplate(item: FeedTemplateItem, onCreated: () -> Unit) {
        viewModelScope.launch {
            val builtIn = item.preset
            if (builtIn != null) {
                createProjectFromTemplate(builtIn) { onCreated() }
                return@launch
            }
            val parsedTimeline = if (!item.customTimelineJson.isNullOrBlank()) {
                runCatching { timelineJsonAdapter.fromJson(item.customTimelineJson) }.getOrNull()
            } else null

            val timeline = parsedTimeline ?: VideoTemplateCatalog.buildStandaloneTimeline(videoTemplates.first())
            val now = System.currentTimeMillis()
            val project = VideoProject(
                id = UUID.randomUUID().toString(),
                title = item.title,
                status = ProjectStatus.DRAFT,
                aspectRatio = timeline.aspectRatio,
                durationMs = timeline.totalDurationMs,
                thumbnailPath = null,
                updatedAt = now,
                lastOpenedAt = now,
                timeline = timeline
            )
            val withThumb = generateAndAttachThumbnail(project)
            projectRepository.saveProject(withThumb)
            openProject(withThumb.id)
            showMessage("Loaded template \"${item.title}\"")
            onCreated()
        }
    }

    fun toggleLikeTemplate(templateId: String) {
        viewModelScope.launch {
            preferencesRepository.toggleLikeTemplate(templateId)
        }
    }

    fun toggleSaveInCollection(collectionId: String, templateId: String) {
        viewModelScope.launch {
            val added = zuvioLocalRepository.toggleTemplateInCollection(collectionId, templateId)
            showMessage(if (added) "Saved to collection" else "Removed from collection")
        }
    }

    fun createCollection(name: String) {
        viewModelScope.launch {
            val created = zuvioLocalRepository.createCollection(name)
            showMessage("Created collection \"${created.name}\"")
        }
    }

    fun importJsonTemplate(rawJson: String) {
        viewModelScope.launch {
            val result = zuvioLocalRepository.importTemplateFromJson(rawJson, userProfile.value.displayName)
            result.onSuccess { tpl ->
                showMessage("Imported template \"${tpl.title}\" to your feed!")
            }.onFailure { err ->
                showMessage("Import failed: ${err.message ?: "Invalid JSON"}")
            }
        }
    }

    fun exportProjectAsJsonTemplate(project: VideoProject, onExported: (String) -> Unit) {
        viewModelScope.launch {
            val tlJson = withContext(Dispatchers.Default) {
                timelineJsonAdapter.toJson(project.timeline)
            }
            val (tpl, exportedJson) = zuvioLocalRepository.exportProjectAsTemplateJson(
                project = project,
                creatorName = userProfile.value.displayName,
                tags = listOf("#ZuvioCut", "#ShortForm", "#Template"),
                timelineJson = tlJson
            )
            onExported(exportedJson)
            showMessage("Exported \"${tpl.title}\" to Templates feed & JSON!")
        }
    }

    // ---- AI Lab & In-Editor AI Generation (Strict User BYOK Keys + AI JSON + Offline TTS) ----

    fun saveUserAiKeys(config: UserAiKeyConfig) {
        viewModelScope.launch {
            preferencesRepository.saveUserAiKeyConfig(config)
            showMessage("Saved your API key(s) strictly on this device!")
        }
    }

    fun clearUserAiKeys() {
        viewModelScope.launch {
            preferencesRepository.clearUserAiKeyConfig()
            showMessage("Cleared local BYOK API keys")
        }
    }

    fun generateAiAsset(
        mode: GeneratedAssetType,
        prompt: String,
        aspectRatio: AspectRatioPreset,
        language: TtsLanguageOption,
        endpointId: String?
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            _aiLabState.value = AiLabUiState.Error("Enter a prompt before generating.")
            return
        }
        aiGenJob?.cancel()
        val endpoint = endpointId?.let { id -> activeAiEndpoints.value.firstOrNull { it.id == id } }
        val keys = userAiKeys.value
        aiGenJob = viewModelScope.launch {
            _aiLabState.value = AiLabUiState.Loading(
                statusText = when (mode) {
                    GeneratedAssetType.IMAGE -> "Rendering ${aspectRatio.label} image..."
                    GeneratedAssetType.SCRIPT_TEXT -> "Generating creator script..."
                    GeneratedAssetType.VOICE_TTS -> "Synthesizing ${language.label} voiceover..."
                    GeneratedAssetType.VIDEO_CLIP -> "Generating AI motion clip..."
                }
            )
            try {
                val asset = when (mode) {
                    GeneratedAssetType.SCRIPT_TEXT -> zuvioAiEngine.generateScriptOrHooks(
                        prompt = cleanPrompt,
                        aspectRatio = aspectRatio,
                        endpoint = endpoint,
                        byokKeys = keys
                    ) { partial ->
                        _aiLabState.value = AiLabUiState.Streaming(partial)
                    }
                    GeneratedAssetType.IMAGE -> zuvioAiEngine.generateImage(
                        prompt = cleanPrompt,
                        aspectRatio = aspectRatio,
                        endpoint = endpoint,
                        byokKeys = keys
                    )
                    GeneratedAssetType.VOICE_TTS -> zuvioAiEngine.generateVoiceTts(
                        script = cleanPrompt,
                        language = language,
                        aspectRatio = aspectRatio,
                        endpoint = endpoint
                    )
                    GeneratedAssetType.VIDEO_CLIP -> zuvioAiEngine.generateVideoClip(
                        prompt = cleanPrompt,
                        aspectRatio = aspectRatio,
                        endpoint = endpoint,
                        byokKeys = keys
                    )
                }
                zuvioLocalRepository.saveGeneratedAsset(asset)
                preferencesRepository.consumeAiTokens(5)
                _aiLabState.value = AiLabUiState.Success(asset)
                showMessage("Saved ${asset.type.label} to Projects → Generated!")
            } catch (e: Exception) {
                val msg = e.message ?: "AI generation failed. Please check your BYOK key or AI JSON URL."
                _aiLabState.value = AiLabUiState.Error(msg)
                showMessage(msg)
            }
        }
    }

    fun generateAiInEditor(
        mode: GeneratedAssetType,
        prompt: String,
        language: TtsLanguageOption,
        insertToTimeline: Boolean,
        endpointId: String?
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            _aiLabState.value = AiLabUiState.Error("Enter a prompt first.")
            return
        }
        val activeRatio = _editorState.value.project?.timeline?.aspectRatio ?: AspectRatioPreset.RATIO_9_16
        val endpoint = endpointId?.let { id -> activeAiEndpoints.value.firstOrNull { it.id == id } }
        val keys = userAiKeys.value
        aiGenJob?.cancel()
        aiGenJob = viewModelScope.launch {
            _aiLabState.value = AiLabUiState.Loading("Creating ${mode.label}...")
            try {
                val asset = when (mode) {
                    GeneratedAssetType.SCRIPT_TEXT -> zuvioAiEngine.generateScriptOrHooks(
                        prompt = cleanPrompt,
                        aspectRatio = activeRatio,
                        endpoint = endpoint,
                        byokKeys = keys
                    ) { partial -> _aiLabState.value = AiLabUiState.Streaming(partial) }
                    GeneratedAssetType.IMAGE -> zuvioAiEngine.generateImage(cleanPrompt, activeRatio, endpoint, keys)
                    GeneratedAssetType.VOICE_TTS -> zuvioAiEngine.generateVoiceTts(cleanPrompt, language, activeRatio, endpoint)
                    GeneratedAssetType.VIDEO_CLIP -> zuvioAiEngine.generateVideoClip(cleanPrompt, activeRatio, endpoint, keys)
                }
                zuvioLocalRepository.saveGeneratedAsset(asset)
                preferencesRepository.consumeAiTokens(5)
                _aiLabState.value = AiLabUiState.Success(asset)
                if (insertToTimeline && _editorState.value.project != null) {
                    insertGeneratedAssetIntoOpenEditor(asset)
                } else {
                    showMessage("Generated ${asset.type.label} & saved to Projects → Generated")
                }
            } catch (e: Exception) {
                val msg = e.message ?: "AI generation error."
                _aiLabState.value = AiLabUiState.Error(msg)
                showMessage(msg)
            }
        }
    }

    fun addGeneratedAssetToTimeline(asset: GeneratedAssetItem, onOpenEditor: () -> Unit) {
        viewModelScope.launch {
            if (_editorState.value.project == null) {
                val existing = allProjects.value.firstOrNull()
                if (existing != null) {
                    openProject(existing.id)
                } else {
                    val created = projectRepository.createEmptyProject("AI Edit ${(allProjects.value.size + 1)}")
                    projectRepository.saveProject(created)
                    openProject(created.id)
                }
            }
            insertGeneratedAssetIntoOpenEditor(asset)
            onOpenEditor()
        }
    }

    private fun insertGeneratedAssetIntoOpenEditor(asset: GeneratedAssetItem) {
        val startAt = _editorState.value.playheadMs
        val newId = "ai_clip_${UUID.randomUUID().toString().take(8)}"
        when (asset.type) {
            GeneratedAssetType.IMAGE -> {
                val clip = TimelineClip(
                    id = newId,
                    title = asset.title,
                    sourceType = MediaSourceType.DEVICE_IMAGE,
                    mediaPath = asset.localFilePath,
                    startMs = startAt,
                    durationMs = asset.durationMs.coerceIn(2000L, 12_000L),
                    sourceDurationMs = asset.durationMs
                )
                commitTimelineMutation(selectedOverride = newId) { tl ->
                    TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, clip)
                }
                showMessage("Inserted AI Image onto Overlay track!")
            }
            GeneratedAssetType.VIDEO_CLIP -> {
                val isVideoFile = asset.localFilePath?.endsWith(".mp4", ignoreCase = true) == true
                val clip = TimelineClip(
                    id = newId,
                    title = asset.title,
                    sourceType = if (isVideoFile) MediaSourceType.DEVICE_VIDEO else MediaSourceType.DEVICE_IMAGE,
                    mediaPath = asset.localFilePath,
                    startMs = startAt,
                    durationMs = asset.durationMs.coerceIn(2500L, 15_000L),
                    sourceDurationMs = asset.durationMs,
                    animation = ClipAnimationConfig(
                        inStyle = com.example.model.ClipAnimationStyle.ZOOM_POP,
                        inDurationMs = 700L
                    )
                )
                commitTimelineMutation(selectedOverride = newId) { tl ->
                    TimelineReducer.addClipToTrack(tl, TrackType.VIDEO, clip)
                }
                showMessage("Inserted AI Motion Clip onto Main Video track!")
            }
            GeneratedAssetType.VOICE_TTS -> {
                val clip = TimelineClip(
                    id = newId,
                    title = asset.title,
                    sourceType = MediaSourceType.DEVICE_AUDIO,
                    mediaPath = asset.localFilePath,
                    startMs = startAt,
                    durationMs = asset.durationMs.coerceIn(1200L, 60_000L),
                    sourceDurationMs = asset.durationMs,
                    volume = 1.0f,
                    demoAudioStem = AudioStemRole.VOCALS
                )
                commitTimelineMutation(selectedOverride = newId) { tl ->
                    TimelineReducer.addClipToTrack(tl, TrackType.AUDIO, clip)
                }
                showMessage("Inserted AI Voiceover onto Audio track!")
            }
            GeneratedAssetType.SCRIPT_TEXT -> {
                val firstLine = asset.textContent.orEmpty().lines().firstOrNull { it.isNotBlank() }?.take(60) ?: asset.title
                val clip = TimelineClip(
                    id = newId,
                    title = firstLine.take(24),
                    sourceType = MediaSourceType.TEXT_ONLY,
                    startMs = startAt,
                    durationMs = 4500L,
                    sourceDurationMs = 4500L,
                    textConfig = TextOverlayConfig(
                        text = firstLine,
                        fontPreset = TextFontPreset.BEBAS_NEUE,
                        fontSizeSp = 54f,
                        textColorArgb = 0xFFFFFFFFL,
                        strokeColorArgb = 0xFF0A0A0CL,
                        strokeWidthPx = 6f,
                        glowColorArgb = 0xFF22D3EEL,
                        glowRadiusPx = 8f
                    )
                )
                commitTimelineMutation(selectedOverride = newId) { tl ->
                    TimelineReducer.addClipToTrack(tl, TrackType.TEXT, clip)
                }
                showMessage("Inserted AI Hook onto Text track!")
            }
        }
    }

    fun downloadGeneratedAssetToDevice(asset: GeneratedAssetItem) {
        viewModelScope.launch {
            val savedMsg = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val resolver = app.contentResolver
                    val safeName = asset.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "zuvio_ai" }
                    val file = asset.localFilePath?.let { File(it) }
                    when (asset.type) {
                        GeneratedAssetType.IMAGE, GeneratedAssetType.VIDEO_CLIP -> {
                            if (file == null || !file.exists()) return@runCatching "Local asset file not found."
                            val isMp4 = file.extension.equals("mp4", true)
                            val mime = if (isMp4) "video/mp4" else "image/png"
                            val collection = if (isMp4) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                            val relDir = if (isMp4) "${Environment.DIRECTORY_MOVIES}/Zuvio Cut" else "${Environment.DIRECTORY_PICTURES}/Zuvio Cut"
                            val cv = ContentValues().apply {
                                put(MediaStore.MediaColumns.DISPLAY_NAME, "${safeName}_${System.currentTimeMillis()}.${if (isMp4) "mp4" else "png"}")
                                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    put(MediaStore.MediaColumns.RELATIVE_PATH, relDir)
                                }
                            }
                            val uri = resolver.insert(collection, cv) ?: return@runCatching "Could not save to gallery."
                            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                            "Saved to $relDir"
                        }
                        GeneratedAssetType.VOICE_TTS -> {
                            if (file == null || !file.exists()) return@runCatching "Audio file not found."
                            val cv = ContentValues().apply {
                                put(MediaStore.MediaColumns.DISPLAY_NAME, "${safeName}_${System.currentTimeMillis()}.wav")
                                put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Zuvio Cut")
                                }
                            }
                            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv) ?: return@runCatching "Could not save audio."
                            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                            "Saved voiceover to Music/Zuvio Cut"
                        }
                        GeneratedAssetType.SCRIPT_TEXT -> {
                            val txt = asset.textContent.orEmpty()
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                val cv = ContentValues().apply {
                                    put(MediaStore.MediaColumns.DISPLAY_NAME, "${safeName}_${System.currentTimeMillis()}.txt")
                                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Zuvio Cut")
                                }
                                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                                if (uri != null) {
                                    resolver.openOutputStream(uri)?.use { it.write(txt.toByteArray(Charsets.UTF_8)) }
                                    return@runCatching "Saved script to Downloads/Zuvio Cut"
                                }
                            }
                            "Script saved locally"
                        }
                    }
                }.getOrElse { "Save error: ${it.message ?: "Unable to write"}" }
            }
            showMessage(savedMsg)
        }
    }

    // ---- Spaces (Green Screen & Matte Resizable Shapes) ----

    fun addSpaceClipInEditor(space: SpaceLibraryItem) {
        val startAt = _editorState.value.playheadMs
        val newId = "space_${UUID.randomUUID().toString().take(8)}"
        val clip = TimelineClip(
            id = newId,
            title = space.name,
            sourceType = MediaSourceType.SPACE_ELEMENT,
            startMs = startAt,
            durationMs = 4500L,
            sourceDurationMs = 4500L,
            spaceConfig = space.config.copy(label = space.name)
        )
        commitTimelineMutation(selectedOverride = newId) { tl ->
            TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, clip)
        }
        showMessage("Added Space \"${space.name}\" — resize freely in Width/Height sliders!")
    }

    fun addSpaceClipToActiveOrNewProject(space: SpaceLibraryItem, onOpenEditor: () -> Unit) {
        viewModelScope.launch {
            if (_editorState.value.project == null) {
                val existing = allProjects.value.firstOrNull()
                if (existing != null) {
                    openProject(existing.id)
                } else {
                    val created = projectRepository.createEmptyProject("Spaces Edit ${(allProjects.value.size + 1)}")
                    projectRepository.saveProject(created)
                    openProject(created.id)
                }
            }
            addSpaceClipInEditor(space)
            onOpenEditor()
        }
    }

    fun updateSelectedSpaceConfig(transform: (SpaceElementConfig) -> SpaceElementConfig) {
        val selectedId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation { tl ->
            TimelineReducer.updateClip(tl, selectedId) { clip ->
                val current = clip.spaceConfig ?: SpaceElementConfig()
                clip.copy(spaceConfig = transform(current))
            }
        }
    }

    // ---- Multi-Category Effects Hub (Video, Body Cutout, Photo, BYOK AI) ----

    fun applyHubEffect(
        item: MasterEffectItem,
        asTimedRange: Boolean,
        intensity: Float
    ) {
        val state = _editorState.value
        val activeTimeline = state.activeEditingTimeline ?: return
        val applied = item.toAppliedEffectConfig(intensityOverride = intensity)
        val selected = state.selectedClip

        val shouldInsertStrip = asTimedRange ||
            selected == null ||
            selected.sourceType == MediaSourceType.TEXT_ONLY ||
            selected.sourceType == MediaSourceType.DEVICE_AUDIO ||
            selected.sourceType == MediaSourceType.DEMO_AUDIO

        if (shouldInsertStrip && selected?.sourceType != MediaSourceType.EFFECT_ADJUSTMENT) {
            val startAt = state.playheadMs.coerceAtLeast(0L)
            val dur = item.defaultDurationMs.coerceIn(1200L, 12000L)
            val newClipId = "fx_${UUID.randomUUID().toString().take(8)}"
            val fxStripClip = TimelineClip(
                id = newClipId,
                title = "FX: ${item.name}",
                sourceType = MediaSourceType.EFFECT_ADJUSTMENT,
                startMs = startAt,
                durationMs = dur,
                sourceDurationMs = dur,
                appliedEffect = applied
            )
            commitTimelineMutation(selectedOverride = newClipId) { tl ->
                TimelineReducer.addClipToTrack(tl, TrackType.OVERLAY, fxStripClip)
            }
            val cutoutNote = when {
                applied.requiresHuman -> " (Human subject aura)"
                applied.requiresSubjectCutout -> " (On-Device Subject Cutout)"
                else -> ""
            }
            showMessage("Added timed strip \"${item.name}\"$cutoutNote — drag or trim on timeline!")
            playMutedWindowPreview(
                startMs = startAt,
                durationMs = item.defaultDurationMs.coerceIn(300L, 1760L)
            )
        } else {
            val targetClip = selected ?: activeTimeline.tracks
                .firstOrNull { track -> track.type == TrackType.VIDEO }
                ?.clips
                ?.firstOrNull { clip -> state.playheadMs in clip.startMs..clip.endMs }
                ?: return
            val targetId = targetClip.id
            commitTimelineMutation { tl ->
                TimelineReducer.updateClip(tl, targetId) { clip ->
                    clip.copy(
                        title = if (clip.sourceType == MediaSourceType.EFFECT_ADJUSTMENT) "FX: ${item.name}" else clip.title,
                        appliedEffect = applied
                    )
                }
            }
            val cutoutNote = when {
                applied.requiresHuman -> " (Human subject aura)"
                applied.requiresSubjectCutout -> " (On-Device Subject Cutout)"
                else -> ""
            }
            showMessage("Applied \"${item.name}\"$cutoutNote")
            val previewDur = item.defaultDurationMs.coerceIn(300L, 1760L)
            val safeStart = if (state.playheadMs in targetClip.startMs..(targetClip.endMs - 300L).coerceAtLeast(targetClip.startMs)) {
                state.playheadMs
            } else {
                targetClip.startMs
            }
            val clampedClipWindow = minOf(previewDur, (targetClip.endMs - safeStart).coerceAtLeast(300L))
            playMutedWindowPreview(startMs = safeStart, durationMs = clampedClipWindow)
        }
    }

    fun updateSelectedEffectIntensity(intensity: Float) {
        val selectedId = _editorState.value.selectedClipId ?: return
        val clamped = intensity.coerceIn(0.15f, 1.0f)
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClip(tl, selectedId) { clip ->
                val cur = clip.appliedEffect ?: return@updateClip clip
                clip.copy(appliedEffect = cur.copy(intensity = clamped))
            }
        }
    }

    fun updateSelectedEffectDuration(durationMs: Long) {
        val selectedId = _editorState.value.selectedClipId ?: return
        val clamped = durationMs.coerceIn(100L, 6000L)
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClip(tl, selectedId) { clip ->
                val cur = clip.appliedEffect ?: return@updateClip clip
                val updatedFx = cur.copy(durationMs = clamped)
                if (clip.sourceType == MediaSourceType.EFFECT_ADJUSTMENT) {
                    clip.copy(
                        durationMs = clamped,
                        sourceDurationMs = clamped,
                        appliedEffect = updatedFx
                    )
                } else {
                    clip.copy(appliedEffect = updatedFx)
                }
            }
        }
    }

    fun updateSelectedEffectTiming(
        animateMode: com.example.model.AnimatePlacementMode,
        durationMs: Long,
        direction: com.example.model.MotionDirection
    ) {
        val selectedId = _editorState.value.selectedClipId ?: return
        val playheadMs = _editorState.value.playheadMs
        val clamped = durationMs.coerceIn(100L, 60000L)
        commitTimelineMutation(pushUndo = false) { tl ->
            val mainVideoClips = tl.tracks
                .firstOrNull { it.type == TrackType.VIDEO }
                ?.clips
                ?.sortedBy { it.startMs }
                .orEmpty()
            TimelineReducer.updateClip(tl, selectedId) { clip ->
                val cur = clip.appliedEffect ?: return@updateClip clip
                if (animateMode == com.example.model.AnimatePlacementMode.WHOLE_CLIP) {
                    if (clip.sourceType == MediaSourceType.EFFECT_ADJUSTMENT) {
                        val hostClip = mainVideoClips.firstOrNull { playheadMs in it.startMs..it.endMs }
                            ?: mainVideoClips.firstOrNull { clip.startMs in it.startMs..it.endMs }
                        val spanStart = hostClip?.startMs ?: 0L
                        val spanDur = (hostClip?.durationMs ?: tl.totalDurationMs).coerceAtLeast(300L)
                        clip.copy(
                            startMs = spanStart,
                            durationMs = spanDur,
                            sourceDurationMs = spanDur,
                            appliedEffect = cur.copy(
                                animateMode = animateMode,
                                durationMs = spanDur,
                                direction = direction
                            )
                        )
                    } else {
                        val fullDur = clip.durationMs.coerceAtLeast(300L)
                        clip.copy(
                            appliedEffect = cur.copy(
                                animateMode = animateMode,
                                durationMs = fullDur,
                                direction = direction
                            )
                        )
                    }
                } else {
                    val safeDur = clamped.coerceIn(100L, 6000L)
                    val updatedFx = cur.copy(
                        animateMode = animateMode,
                        durationMs = safeDur,
                        direction = direction
                    )
                    if (clip.sourceType == MediaSourceType.EFFECT_ADJUSTMENT) {
                        clip.copy(
                            durationMs = safeDur,
                            sourceDurationMs = safeDur,
                            appliedEffect = updatedFx
                        )
                    } else {
                        clip.copy(appliedEffect = updatedFx)
                    }
                }
            }
        }
    }

    fun updateSelectedEffectParamsJson(paramsJson: String) {
        val selectedId = _editorState.value.selectedClipId ?: return
        commitTimelineMutation(pushUndo = false) { tl ->
            TimelineReducer.updateClip(tl, selectedId) { clip ->
                val cur = clip.appliedEffect ?: return@updateClip clip
                clip.copy(appliedEffect = cur.copy(paramsJson = paramsJson))
            }
        }
    }

    fun clearSelectedClipEffect() {
        val selected = _editorState.value.selectedClip ?: return
        if (selected.sourceType == MediaSourceType.EFFECT_ADJUSTMENT) {
            deleteSelectedClip()
            return
        }
        commitTimelineMutation { tl ->
            TimelineReducer.updateClip(tl, selected.id) { clip ->
                clip.copy(appliedEffect = null)
            }
        }
        showMessage("Cleared clip effect")
    }

    fun runAiHubEffect(item: MasterEffectItem, customPrompt: String) {
        val keys = userAiKeys.value
        val imageEndpoint = activeAiEndpoints.value.firstOrNull { it.kind == com.example.model.ExtensionEndpointKind.IMAGE }
        if (!keys.hasAnyKey && imageEndpoint == null) {
            showMessage("Add your own API key or AI JSON in Profile -> Extensions to run AI Effects.")
            return
        }
        val finalPrompt = customPrompt.trim().ifBlank {
            item.promptTemplate.ifBlank { "Stylize in ${item.name} (${item.category}) aesthetic" }
        }
        generateAiInEditor(
            mode = GeneratedAssetType.IMAGE,
            prompt = finalPrompt,
            language = TtsLanguageOption.ENGLISH,
            insertToTimeline = true,
            endpointId = imageEndpoint?.id
        )
    }

    // ---- JSON Extensions Manager ----

    fun addJsonExtension(customName: String, sourceUrl: String, rawJson: String?) {
        viewModelScope.launch {
            val result = zuvioLocalRepository.addJsonExtension(customName, sourceUrl, rawJson)
            result.onSuccess { ext ->
                showMessage("Installed \"${ext.name}\" • ${ext.buildLoadedSummaryBadge()}")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not install JSON extension")
            }
        }
    }

    fun refreshJsonExtension(extensionId: String) {
        viewModelScope.launch {
            val result = zuvioLocalRepository.refreshJsonExtension(extensionId)
            result.onSuccess { ext ->
                showMessage("Synced \"${ext.name}\" • ${ext.buildLoadedSummaryBadge()}")
            }.onFailure { err ->
                showMessage(err.message ?: "Refresh failed")
            }
        }
    }

    fun toggleJsonExtension(extensionId: String, enabled: Boolean) {
        viewModelScope.launch {
            zuvioLocalRepository.setExtensionEnabled(extensionId, enabled)
            showMessage(if (enabled) "Extension enabled" else "Extension paused")
        }
    }

    fun deleteJsonExtension(extensionId: String) {
        viewModelScope.launch {
            zuvioLocalRepository.deleteJsonExtension(extensionId)
            showMessage("Extension removed")
        }
    }

    override fun onCleared() {
        super.onCleared()
        aiGenJob?.cancel()
        stopPlayback()
        stopAuditionAudio()
        cancelVoiceRecording()
        compositor.setOnVideoFrameReadyListener(null)
        compositor.setOnNoHumanDetectedListener(null)
        com.example.engine.AudioBeatAnalyzer.clear()
        compositor.clearCaches()
        compositor.videoPool.shutdown()
    }
}

