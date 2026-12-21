package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.editor.EditorScreen
import com.example.ui.photo.PhotoEditorScreen
import com.example.ui.theme.ZuvioCutTheme
import com.example.ui.zuvio.ZuvioMainShell
import com.example.viewmodel.EditEverythingViewModel
import com.example.viewmodel.PhotoEditorViewModel

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_EDITOR = "editor"
private const val ROUTE_PHOTO_EDITOR = "photo_editor"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: EditEverythingViewModel = viewModel()
            val photoViewModel: PhotoEditorViewModel = viewModel()
            val profile by viewModel.userProfile.collectAsStateWithLifecycle()
            val apiKeySettings by viewModel.apiKeySettings.collectAsStateWithLifecycle()
            val userAiKeys by viewModel.userAiKeys.collectAsStateWithLifecycle()
            val cachedAssets by viewModel.cachedAssets.collectAsStateWithLifecycle()
            val savedAudioList by viewModel.savedAudioList.collectAsStateWithLifecycle()
            val templatePrefs by viewModel.templatePrefs.collectAsStateWithLifecycle()
            val assetsHubState by viewModel.assetsHubState.collectAsStateWithLifecycle()
            val allProjects by viewModel.allProjects.collectAsStateWithLifecycle()
            val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
            val editorState by viewModel.editorState.collectAsStateWithLifecycle()
            val feedTemplates by viewModel.feedTemplates.collectAsStateWithLifecycle()
            val likedTemplateIds by viewModel.likedTemplateIds.collectAsStateWithLifecycle()
            val savedCollections by viewModel.savedCollections.collectAsStateWithLifecycle()
            val generatedAssets by viewModel.generatedAssets.collectAsStateWithLifecycle()
            val spacesLibrary by viewModel.spacesLibrary.collectAsStateWithLifecycle()
            val jsonExtensions by viewModel.jsonExtensions.collectAsStateWithLifecycle()
            val activeAiEndpoints by viewModel.activeAiEndpoints.collectAsStateWithLifecycle()
            val aiLabState by viewModel.aiLabState.collectAsStateWithLifecycle()
            val clonerState by viewModel.clonerState.collectAsStateWithLifecycle()
            val slotTrayRequest by viewModel.slotTrayRequest.collectAsStateWithLifecycle()
            val pendingQuickTool by viewModel.pendingQuickTool.collectAsStateWithLifecycle()
            val mergedTransitions by viewModel.mergedTransitions.collectAsStateWithLifecycle()
            val mergedVideoEffects by viewModel.mergedVideoEffects.collectAsStateWithLifecycle()
            val mergedBodyEffects by viewModel.mergedBodyEffects.collectAsStateWithLifecycle()
            val mergedPhotoEffects by viewModel.mergedPhotoEffects.collectAsStateWithLifecycle()
            val mergedAiEffects by viewModel.mergedAiEffects.collectAsStateWithLifecycle()
            val mergedCaptionTemplates by viewModel.mergedCaptionTemplates.collectAsStateWithLifecycle()

            LaunchedEffect(profile.isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (profile.isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (profile.isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            ZuvioCutTheme(darkTheme = profile.isDarkTheme) {
                val navController = rememberNavController()

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD
                ) {
                    composable(ROUTE_DASHBOARD) {
                        ZuvioMainShell(
                            profile = profile,
                            allProjects = allProjects,
                            selectedFilter = selectedFilter,
                            feedTemplates = feedTemplates,
                            likedTemplateIds = likedTemplateIds,
                            collections = savedCollections,
                            generatedAssets = generatedAssets,
                            spacesLibrary = spacesLibrary,
                            jsonExtensions = jsonExtensions,
                            activeAiEndpoints = activeAiEndpoints,
                            userAiKeys = userAiKeys,
                            aiLabState = aiLabState,
                            clonerOpen = clonerState.isOpen,
                            clonerInitialUrl = clonerState.initialUrl,
                            clonerAnalyzing = clonerState.isAnalyzing,
                            clonerProgress = clonerState.progress,
                            clonerStatus = clonerState.statusText,
                            clonerBlueprint = clonerState.blueprint,
                            clonerError = clonerState.errorMessage,
                            clonerHighlightLocalBackup = clonerState.highlightLocalBackup,
                            slotTrayRequest = slotTrayRequest,
                            snackbarMessage = editorState.snackbarMessage,
                            onClearMessage = viewModel::clearMessage,
                            onShowToast = viewModel::showToast,
                            onToggleTheme = viewModel::toggleTheme,
                            onNewVideoCreationItems = { items ->
                                viewModel.createProjectFromCreationItems(items) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onNewVideoPicked = { uris, title ->
                                viewModel.createProjectFromMediaList(uris, isPhotoProject = false, customTitle = title) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onNewVideoBlank = { title ->
                                viewModel.createNewProject(useDemoContent = false, customTitle = title) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onEditPhotoPicked = { uris, title ->
                                viewModel.createProjectFromMediaList(uris, isPhotoProject = true, customTitle = title) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onEditPhotoBlank = { title ->
                                viewModel.createBlankPhotoProject(customTitle = title) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onCreatePhotoPreset = { preset, customW, customH, title ->
                                photoViewModel.createBlankProject(
                                    preset = preset,
                                    customWidthPx = customW,
                                    customHeightPx = customH,
                                    customTitle = title
                                ) {
                                    navController.navigate(ROUTE_PHOTO_EDITOR)
                                }
                            },
                            onCreatePhotoFromGallery = { uri, title ->
                                photoViewModel.createProjectFromGalleryPhoto(uri, title) {
                                    navController.navigate(ROUTE_PHOTO_EDITOR)
                                }
                            },
                            onOpenTemplateCloner = viewModel::openTemplateCloner,
                            onDismissTemplateCloner = viewModel::dismissTemplateCloner,
                            onAnalyzeTemplateClone = viewModel::analyzeTemplateClone,
                            onOpenSlotTrayFromCloner = viewModel::openSlotTrayFromCloner,
                            onPreviewClonedBlueprintOnly = {
                                viewModel.previewClonedBlueprintOnly(includeTemplateAudio = true) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onConfirmSlotTray = { slotUris, includeTemplateAudio ->
                                viewModel.confirmSlotTraySelection(slotUris, includeTemplateAudio) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onPreviewSlotTrayWithoutMedia = { includeTemplateAudio ->
                                viewModel.previewSlotTrayWithoutMedia(includeTemplateAudio) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onDismissSlotTray = viewModel::dismissSlotTray,
                            onQuickToolClick = { tool ->
                                viewModel.launchQuickTool(tool) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onOpenProject = { id ->
                                val clicked = allProjects.firstOrNull { it.id == id }
                                if (clicked?.timeline?.isPhotoProject == true) {
                                    photoViewModel.openProject(id)
                                    navController.navigate(ROUTE_PHOTO_EDITOR)
                                } else {
                                    viewModel.openProject(id)
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onFilterSelected = viewModel::setFilter,
                            onRenameProject = viewModel::renameProject,
                            onToggleProjectStatus = viewModel::toggleProjectStatus,
                            onDuplicateProject = viewModel::duplicateProject,
                            onDeleteProject = viewModel::deleteProject,
                            onUseFeedTemplate = { item ->
                                // CapCut-style bottom Slot Selector Tray opens immediately on "Use template"
                                viewModel.openSlotTrayForFeedTemplate(item)
                            },
                            onToggleLikeTemplate = viewModel::toggleLikeTemplate,
                            onToggleSaveInCollection = viewModel::toggleSaveInCollection,
                            onCreateCollection = viewModel::createCollection,
                            onImportJsonTemplate = viewModel::importJsonTemplate,
                            onExportProjectToJsonTemplate = viewModel::exportProjectAsJsonTemplate,
                            onAiGenerate = viewModel::generateAiAsset,
                            onSaveUserAiKeys = viewModel::saveUserAiKeys,
                            onClearUserAiKeys = viewModel::clearUserAiKeys,
                            onAddGeneratedToTimeline = { asset ->
                                viewModel.addGeneratedAssetToTimeline(asset) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onDownloadGenerated = viewModel::downloadGeneratedAssetToDevice,
                            onAddSpaceToEditor = { space ->
                                viewModel.addSpaceClipToActiveOrNewProject(space) {
                                    navController.navigate(ROUTE_EDITOR)
                                }
                            },
                            onUpdateLocalProfile = viewModel::updateProfile,
                            onPickAvatarPhoto = viewModel::setAvatarPhoto,
                            onAddJsonExtension = viewModel::addJsonExtension,
                            onRefreshExtension = viewModel::refreshJsonExtension,
                            onToggleExtension = viewModel::toggleJsonExtension,
                            onDeleteExtension = viewModel::deleteJsonExtension,
                            onSetBackgroundTexture = viewModel::setBackgroundTexture,
                            onSetBackgroundGrayscale = viewModel::setBackgroundGrayscale
                        )
                    }

                    composable(ROUTE_EDITOR) {
                        EditorScreen(
                            state = editorState,
                            assetsHubState = assetsHubState,
                            apiKeySettings = apiKeySettings,
                            cachedAssets = cachedAssets,
                            savedAudioList = savedAudioList,
                            videoTemplates = viewModel.videoTemplates,
                            templatePrefs = templatePrefs,
                            userProfile = profile,
                            isDarkTheme = profile.isDarkTheme,
                            compositor = viewModel.compositor,
                            segmentationEngine = viewModel.segmentationEngine,
                            captionTemplates = mergedCaptionTemplates,
                            onBackToHome = {
                                viewModel.closeEditorAndSave()
                                navController.popBackStack()
                            },
                            onToggleTheme = viewModel::toggleTheme,
                            onRenameTitle = viewModel::updateActiveProjectTitle,
                            onSetAspectRatio = viewModel::setAspectRatio,
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo,
                            onTogglePlay = viewModel::togglePlayback,
                            onPausePlayback = viewModel::stopPlayback,
                            onSeek = viewModel::seekTo,
                            onToggleFullscreen = viewModel::toggleFullscreenPreview,
                            onToggleBeforeAfter = viewModel::toggleBeforeAfter,
                            onSplitChange = viewModel::setBeforeAfterSplit,
                            onSelectClip = viewModel::selectClip,
                            onToggleTrackVisibility = viewModel::toggleTrackVisibility,
                            onToggleTrackMute = viewModel::toggleTrackMute,
                            onToggleTrackSolo = viewModel::toggleTrackSolo,
                            onSetTrackVolume = viewModel::setTrackVolume,
                            onMoveVisualTrackToIndex = viewModel::moveVisualTrackToIndex,
                            onSetAudioMixerExpanded = viewModel::setAudioMixerExpanded,
                            onAddImportedMedia = viewModel::addImportedMediaClip,
                            onAddOrderedMediaClips = viewModel::addOrderedMediaClipsAtPosition,
                            onAddDemoClip = viewModel::addDemoClip,
                            onSplitClip = viewModel::splitSelectedClip,
                            onDeleteClip = viewModel::deleteSelectedClip,
                            onDuplicateClip = viewModel::duplicateSelectedClip,
                            onReplaceClipMedia = viewModel::replaceSelectedClipMedia,
                            onToggleKeyframe = viewModel::toggleKeyframeAtPlayhead,
                            onSelectEasingCurve = viewModel::setActiveKeyframeCurve,
                            onToggleClipLock = viewModel::toggleSelectedClipLock,
                            onSetBeatsModeOpen = viewModel::setBeatsModeOpen,
                            onSetBeatsPlaybackSpeed = viewModel::setBeatsPlaybackSpeed,
                            onStampBeatMarker = viewModel::stampBeatMarkerAtPlayhead,
                            onRemoveLastBeatMarker = viewModel::removeLastBeatMarker,
                            onClearBeatMarkers = viewModel::clearBeatMarkers,
                            onVolumeChange = viewModel::setSelectedClipVolume,
                            onToggleClipMute = viewModel::toggleSelectedClipMute,
                            onSpeedChange = viewModel::setSelectedClipSpeed,
                            onToggleReverse = viewModel::toggleSelectedClipReverse,
                            onOpacityChange = viewModel::setSelectedClipOpacity,
                            onBlendModeChange = viewModel::setSelectedClipBlendMode,
                            onCropChange = viewModel::updateSelectedClipCrop,
                            onMaskChange = viewModel::updateSelectedClipMask,
                            onUpdateMaskConfig = viewModel::updateSelectedClipMaskConfig,
                            onAddSvgElement = viewModel::addSvgElementClip,
                            onUpdateSvgElement = viewModel::updateSelectedClipSvgElement,
                            onTransformChange = viewModel::updateSelectedClipTransform,
                            onUpdateCanvasBackground = viewModel::updateCanvasBackground,
                            onTrimClipEdge = viewModel::trimClipEdge,
                            onMoveClip = viewModel::moveTimelineClip,
                            onReorderMainVideoClips = viewModel::reorderMainVideoClips,
                            onFreezeFrame = viewModel::freezeSelectedClipFrame,
                            onUnlinkAudio = viewModel::unlinkAudioFromSelectedClip,
                            onTextChange = viewModel::updateSelectedClipText,
                            onApplyCaptionTemplate = viewModel::applyCaptionTemplate,
                            onImportSubtitleFile = viewModel::importSubtitleFile,
                            onCommitCaptionCues = viewModel::addCaptionCues,
                            onAddDrawOverlayClip = viewModel::addDrawOverlayClip,
                            onUpdateAnimation = viewModel::updateSelectedClipAnimation,
                            onUpdateLightEffect = viewModel::updateSelectedClipLightEffect,
                            onUpdateFades = viewModel::updateSelectedClipFades,
                            onApplyFilterPreset = viewModel::applyFilterPresetToSelectedClip,
                            onUpdateColorGrade = viewModel::updateSelectedClipColorGrade,
                            onNudgeTiming = viewModel::nudgeSelectedClipTiming,
                            onOpenBgRemover = viewModel::openCutoutForSelectedClip,
                            onUpdateAutoCutout = viewModel::updateAutoCutoutParams,
                            onApplyCutoutMask = viewModel::applyCutoutMask,
                            onDisableCutout = viewModel::disableCutoutForSelectedClip,
                            onDismissCutout = viewModel::dismissCutoutWork,
                            onSearchGiphy = viewModel::searchGiphyStickers,
                            onSearchOverlays = viewModel::searchRemoteOverlays,
                            onSearchRemoteAudio = viewModel::searchRemoteAudio,
                            onLoadCustomCdn = viewModel::loadCustomCdnManifest,
                            onAddBuiltInSticker = viewModel::addBuiltInSticker,
                            onAddBuiltInOverlay = viewModel::addBuiltInMotionOverlay,
                            onInsertRemoteAsset = viewModel::insertOrCacheRemoteAsset,
                            onInsertCachedAsset = viewModel::insertCachedAsset,
                            onExtractAudioFromVideo = viewModel::extractAudioFromVideo,
                            onStartVoiceRecord = viewModel::startVoiceRecording,
                            onStopVoiceRecord = viewModel::stopAndSaveVoiceRecording,
                            onCancelVoiceRecord = viewModel::cancelVoiceRecording,
                            onInsertSavedAudio = viewModel::insertSavedAudio,
                            onDeleteSavedAudio = viewModel::deleteSavedAudio,
                            onToggleAudition = viewModel::toggleAuditionAudio,
                            onStopAudition = viewModel::stopAuditionAudio,
                            onApplyVideoTemplate = viewModel::applyTemplateInEditor,
                            onToggleTemplateBookmark = viewModel::toggleTemplateBookmark,
                            onToggleTemplateBlock = viewModel::toggleTemplateBlocked,
                            onStripActiveTemplate = viewModel::stripActiveTemplateInEditor,
                            onSaveApiKeys = viewModel::saveApiKeySettings,
                            onTimelineZoomChange = viewModel::setTimelineZoom,
                            onRequestProFeature = viewModel::requestProFeature,
                            onDismissProModal = viewModel::dismissProModal,
                            onPreviewProFreeDemo = viewModel::previewProFeatureFreeDemo,
                            onSimulatePlayBillingSubscribe = viewModel::simulatePlayBillingUpgrade,
                            onCloseAiTtsStudio = viewModel::closeAiTtsStudio,
                            onGenerateAiTts = viewModel::generateAiTtsVoiceover,
                            onCloseAiAvatarStudio = viewModel::closeAiAvatarStudio,
                            onGenerateAiAvatar = viewModel::generateAiTalkingAvatar,
                            onStartExport = viewModel::startExport,
                            onCancelOrDismissExport = viewModel::cancelOrDismissExport,
                            onToggleFavoriteFrame = viewModel::toggleFavoriteFrame,
                            onAddAnimatedFrame = viewModel::addAnimatedFrameClip,
                            onAddMagnifier = viewModel::addMagnifierClip,
                            onUpdateMagnifier = viewModel::updateSelectedClipMagnifier,
                            onOpenTransitionPicker = viewModel::openTransitionPicker,
                            onCloseTransitionPicker = viewModel::closeTransitionPicker,
                            onSelectTransition = viewModel::setActiveClipTransition,
                            onPreviewTransition = viewModel::previewActiveTransition,
                            onApplyTransitionToAllCuts = viewModel::applyTransitionToAllCuts,
                            onAddBreakMarker = viewModel::addBreakMarkerAtPlayhead,
                            onMoveBreakMarker = viewModel::moveBreakMarker,
                            onDeleteBreakMarker = viewModel::deleteBreakMarker,
                            onClearAllBreakMarkers = viewModel::clearAllBreakMarkers,
                            onSet3DPerspectiveOpen = viewModel::set3DPerspectiveModeOpen,
                            onUpdateTextPerspective3D = viewModel::updateSelectedTextPerspective3D,
                            onSetCamera3DSheetOpen = viewModel::setCamera3DSheetOpen,
                            onSetCamera3DEnabled = viewModel::setCamera3DEnabled,
                            onUpdateCamera3D = viewModel::updateCamera3D,
                            onToggleCamera3DKeyframe = viewModel::toggleCamera3DKeyframe,
                            onUpdateClipZDepth = viewModel::updateSelectedClipZDepth,
                            onSetCollagePrintDrawerOpen = viewModel::setCollagePrintDrawerOpen,
                            onUpdateCollagePrint = viewModel::updateSelectedClipCollagePrint,
                            onToggleMultiSelectMode = viewModel::toggleMultiSelectMode,
                            onToggleClipMultiSelect = viewModel::toggleClipInMultiSelect,
                            onGroupCompoundClip = viewModel::groupSelectedIntoCompoundClip,
                            onUngroupCompoundClip = viewModel::ungroupSelectedCompoundClip,
                            onEnterCompoundClip = viewModel::enterCompoundClip,
                            onExitCompoundClip = viewModel::exitCompoundClip,
                            aiLabState = aiLabState,
                            activeAiEndpoints = activeAiEndpoints,
                            spacesLibrary = spacesLibrary,
                            pendingQuickTool = pendingQuickTool,
                            onConsumeQuickTool = viewModel::consumePendingQuickTool,
                            onGenerateAiInEditor = viewModel::generateAiInEditor,
                            onAddSpaceClip = viewModel::addSpaceClipInEditor,
                            onUpdateSpaceConfig = viewModel::updateSelectedSpaceConfig,
                            mergedTransitions = mergedTransitions,
                            videoEffects = mergedVideoEffects,
                            bodyEffects = mergedBodyEffects,
                            photoEffects = mergedPhotoEffects,
                            aiEffects = mergedAiEffects,
                            userAiKeys = userAiKeys,
                            onApplyHubEffect = viewModel::applyHubEffect,
                            onUpdateEffectIntensity = viewModel::updateSelectedEffectIntensity,
                            onUpdateEffectDuration = viewModel::updateSelectedEffectDuration,
                            onUpdateEffectTiming = viewModel::updateSelectedEffectTiming,
                            onUpdateEffectParamsJson = viewModel::updateSelectedEffectParamsJson,
                            onClearClipEffect = viewModel::clearSelectedClipEffect,
                            onRunAiHubEffect = viewModel::runAiHubEffect,
                            onOpenByokSettings = {
                                viewModel.closeEditorAndSave()
                                navController.popBackStack()
                            },
                            onSaveCustomCover = viewModel::saveCustomCoverBitmap,
                            onResetCover = viewModel::resetProjectCover,
                            onToggleTextIsCaption = viewModel::toggleSelectedTextIsCaption,
                            onMoveOverlayLayer = viewModel::moveSelectedOverlayLayer,
                            onClearMessage = viewModel::clearMessage
                        )
                    }

                    composable(ROUTE_PHOTO_EDITOR) {
                        PhotoEditorScreen(
                            viewModel = photoViewModel,
                            onBackToDashboard = {
                                navController.popBackStack()
                            }
                        )
                    }
                }
            }
        }
    }
}
