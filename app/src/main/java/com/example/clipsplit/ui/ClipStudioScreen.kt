package com.example.clipsplit.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.clipsplit.media.VideoPreviewController
import com.example.clipsplit.model.ActiveCamSlot
import com.example.clipsplit.model.ExportState
import com.example.clipsplit.model.StudioMode
import com.example.clipsplit.ui.components.ExportBottomSheet
import com.example.clipsplit.ui.components.FlowGlassCircleButton
import com.example.clipsplit.ui.components.FramingOptionsSheet
import com.example.clipsplit.ui.components.ImportStudioScreen
import com.example.clipsplit.ui.components.PinStreamerCamOverlay
import com.example.clipsplit.ui.components.SplitPreviewCanvas
import com.example.clipsplit.ui.components.StudioControlDock
import com.example.clipsplit.ui.components.TrimTimelineBar
import com.example.clipsplit.ui.theme.ClipSplitStudioTheme
import com.example.clipsplit.ui.theme.FlowBlack
import com.example.clipsplit.ui.theme.FlowTextSecondary
import com.example.clipsplit.ui.theme.FlowWhite
import com.example.clipsplit.viewmodel.ClipStudioViewModel

@Composable
fun ClipStudioScreen(
    isDarkTheme: Boolean = false,
    onBackToHome: () -> Unit,
    viewModel: ClipStudioViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onVideoSelected(uri)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            viewModel.onVideoSelected(uri)
        }
    }

    val previewController = remember(context) {
        VideoPreviewController(
            context = context.applicationContext,
            onPositionChanged = { pos -> viewModel.onPositionChanged(pos) },
            onPlaybackStateChanged = { playing -> viewModel.onPlaybackStateChanged(playing) }
        )
    }

    LaunchedEffect(uiState.config) {
        previewController.updateConfig(uiState.config)
    }

    LaunchedEffect(uiState.isMuted) {
        previewController.setMuted(uiState.isMuted)
    }

    LaunchedEffect(uiState.video?.uri) {
        val video = uiState.video
        previewController.setVideoUri(
            uri = video?.uri,
            startMs = uiState.trimStartMs,
            endMs = video?.durationMs ?: Long.MAX_VALUE
        )
    }

    LaunchedEffect(uiState.trimStartMs, uiState.trimEndMs) {
        if (uiState.video != null) {
            previewController.updateTrimBounds(uiState.trimStartMs, uiState.trimEndMs)
        }
    }

    LaunchedEffect(uiState.mode, uiState.exportState) {
        if (uiState.mode != StudioMode.EDITOR || uiState.exportState !is ExportState.Idle) {
            previewController.setPlaying(false)
        }
    }

    DisposableEffect(lifecycleOwner, previewController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> previewController.pauseForBackground()
                Lifecycle.Event.ON_RESUME -> previewController.resumeFromBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            previewController.release()
        }
    }

    BackHandler(
        enabled = uiState.mode != StudioMode.PIN_CAM &&
            !uiState.showFramingSheet &&
            uiState.exportState is ExportState.Idle
    ) {
        previewController.setPlaying(false)
        onBackToHome()
    }

    val launchGalleryPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val launchFilePicker: () -> Unit = {
        documentPickerLauncher.launch(arrayOf("video/mp4", "video/*"))
    }

    val exitToHome: () -> Unit = {
        previewController.setPlaying(false)
        onBackToHome()
    }

    ClipSplitStudioTheme(darkTheme = isDarkTheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FlowBlack)
        ) {
            if (uiState.mode == StudioMode.IMPORT || uiState.video == null) {
                ImportStudioScreen(
                    onBackToHome = exitToHome,
                    onPickFromGallery = launchGalleryPicker,
                    onBrowseFiles = launchFilePicker
                )
            } else {
                val video = uiState.video!!

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    val isWideScreen = maxWidth >= 680.dp

                    if (isWideScreen) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                SplitPreviewCanvas(
                                    previewController = previewController,
                                    config = uiState.config,
                                    aiState = uiState.aiState,
                                    isManuallyPinned = uiState.isManuallyPinned,
                                    onTransformStart = viewModel::recordUndoCheckpoint,
                                    onTransformMainVideo = viewModel::transformMainVideo,
                                    onSelectFacecamMode = viewModel::setFacecamMode,
                                    onToggleDualLayout = viewModel::toggleDualCamLayout,
                                    onSwapDualCams = viewModel::swapDualCams,
                                    onTapPinCam = {
                                        previewController.setPlaying(false)
                                        viewModel.openPinStreamerCam()
                                    },
                                    onTapManualSelect = {
                                        previewController.setPlaying(false)
                                        viewModel.openPinStreamerCam(
                                            initialSlot = ActiveCamSlot.CAM_1,
                                            manualSelect = true
                                        )
                                    },
                                    onTapZoomChip = { viewModel.setFramingSheetVisible(true) },
                                    onRetryAi = viewModel::retryAiDetection,
                                    modifier = Modifier.fillMaxHeight()
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                FlowEditorTopBar(
                                    title = stringResource(R.string.editor_title),
                                    subtitle = video.displayName,
                                    onBackToHome = exitToHome,
                                    onOpenMenu = { viewModel.setFramingSheetVisible(true) },
                                    onOpenExport = {
                                        previewController.setPlaying(false)
                                        viewModel.openExportSheet()
                                    }
                                )

                                TrimTimelineBar(
                                    currentPositionMs = uiState.currentPositionMs,
                                    durationMs = video.durationMs,
                                    trimStartMs = uiState.trimStartMs,
                                    trimEndMs = uiState.trimEndMs,
                                    facecamRect = uiState.config.facecamRect,
                                    filmstripFrames = uiState.filmstripFrames,
                                    onTrimDragStart = viewModel::recordUndoCheckpoint,
                                    onSeek = { previewController.seekTo(it) },
                                    onTrimStartChange = viewModel::updateTrimStart,
                                    onTrimEndChange = viewModel::updateTrimEnd,
                                    facecamMode = uiState.config.facecamMode,
                                    secondaryFacecamRect = uiState.config.secondaryFacecamRect
                                )

                                StudioControlDock(
                                    isPlaying = uiState.isPlaying,
                                    isMuted = uiState.isMuted,
                                    canUndo = uiState.canUndo,
                                    canRedo = uiState.canRedo,
                                    onUndo = viewModel::undo,
                                    onRedo = viewModel::redo,
                                    onPinStreamerCam = {
                                        previewController.setPlaying(false)
                                        viewModel.openPinStreamerCam()
                                    },
                                    onTogglePlay = { previewController.setPlaying(!uiState.isPlaying) },
                                    onToggleMute = viewModel::toggleMute,
                                    onExportVideo = {
                                        previewController.setPlaying(false)
                                        viewModel.openExportSheet()
                                    }
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            FlowEditorTopBar(
                                title = stringResource(R.string.editor_title),
                                subtitle = video.displayName,
                                onBackToHome = exitToHome,
                                onOpenMenu = { viewModel.setFramingSheetVisible(true) },
                                onOpenExport = {
                                    previewController.setPlaying(false)
                                    viewModel.openExportSheet()
                                }
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                SplitPreviewCanvas(
                                    previewController = previewController,
                                    config = uiState.config,
                                    aiState = uiState.aiState,
                                    isManuallyPinned = uiState.isManuallyPinned,
                                    onTransformStart = viewModel::recordUndoCheckpoint,
                                    onTransformMainVideo = viewModel::transformMainVideo,
                                    onSelectFacecamMode = viewModel::setFacecamMode,
                                    onToggleDualLayout = viewModel::toggleDualCamLayout,
                                    onSwapDualCams = viewModel::swapDualCams,
                                    onTapPinCam = {
                                        previewController.setPlaying(false)
                                        viewModel.openPinStreamerCam()
                                    },
                                    onTapManualSelect = {
                                        previewController.setPlaying(false)
                                        viewModel.openPinStreamerCam(
                                            initialSlot = ActiveCamSlot.CAM_1,
                                            manualSelect = true
                                        )
                                    },
                                    onTapZoomChip = { viewModel.setFramingSheetVisible(true) },
                                    onRetryAi = viewModel::retryAiDetection,
                                    modifier = Modifier.fillMaxHeight()
                                )
                            }

                            TrimTimelineBar(
                                currentPositionMs = uiState.currentPositionMs,
                                durationMs = video.durationMs,
                                trimStartMs = uiState.trimStartMs,
                                trimEndMs = uiState.trimEndMs,
                                facecamRect = uiState.config.facecamRect,
                                filmstripFrames = uiState.filmstripFrames,
                                onTrimDragStart = viewModel::recordUndoCheckpoint,
                                onSeek = { previewController.seekTo(it) },
                                onTrimStartChange = viewModel::updateTrimStart,
                                onTrimEndChange = viewModel::updateTrimEnd,
                                facecamMode = uiState.config.facecamMode,
                                secondaryFacecamRect = uiState.config.secondaryFacecamRect
                            )

                            StudioControlDock(
                                isPlaying = uiState.isPlaying,
                                isMuted = uiState.isMuted,
                                canUndo = uiState.canUndo,
                                canRedo = uiState.canRedo,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onPinStreamerCam = {
                                    previewController.setPlaying(false)
                                    viewModel.openPinStreamerCam()
                                },
                                onTogglePlay = { previewController.setPlaying(!uiState.isPlaying) },
                                onToggleMute = viewModel::toggleMute,
                                onExportVideo = {
                                    previewController.setPlaying(false)
                                    viewModel.openExportSheet()
                                }
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.mode == StudioMode.PIN_CAM && uiState.video != null,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 })
            ) {
                PinStreamerCamOverlay(
                    frameBitmap = uiState.pinFrameBitmap,
                    isLoadingFrame = uiState.isLoadingPinFrame,
                    videoAspectRatio = uiState.video?.aspectRatio ?: (16f / 9f),
                    facecamMode = uiState.config.facecamMode,
                    dualCamLayout = uiState.config.dualCamLayout,
                    targetSlotAspect = uiState.config.targetCamSlotAspect(),
                    draftCam1Rect = uiState.draftCamRect,
                    draftCam2Rect = uiState.draftCam2Rect,
                    activeCam = uiState.activeDraftCam,
                    selectionMode = uiState.dualSelectionMode,
                    manualFallbackNotice = uiState.manualFallbackNotice,
                    aiState = uiState.aiState,
                    onSelectFacecamMode = viewModel::setFacecamMode,
                    onSelectDualLayout = viewModel::setDualCamLayout,
                    onSwapDualCams = viewModel::swapDualCams,
                    onSelectActiveCam = viewModel::selectActiveDraftCam,
                    onSelectSelectionMode = viewModel::setDualSelectionMode,
                    onDraftRectChange = viewModel::updateDraftCamRect,
                    onDraftZoomChange = viewModel::updateDraftCamZoom,
                    onApplyPreset = viewModel::applyCornerPreset,
                    onSelectAiCandidate = viewModel::selectAiCandidateInPinMode,
                    onLockCam = viewModel::lockPinnedCam,
                    onCancel = viewModel::cancelPinCam
                )
            }

            FramingOptionsSheet(
                visible = uiState.showFramingSheet,
                config = uiState.config,
                aiState = uiState.aiState,
                onSelectFacecamMode = viewModel::setFacecamMode,
                onToggleDualLayout = viewModel::toggleDualCamLayout,
                onSwapDualCams = viewModel::swapDualCams,
                onOpenManualSelect = {
                    previewController.setPlaying(false)
                    viewModel.openPinStreamerCam(
                        initialSlot = ActiveCamSlot.CAM_1,
                        manualSelect = true
                    )
                },
                onSplitRatioChange = viewModel::updateSplitRatio,
                onMainZoomChange = viewModel::updateMainZoom,
                onFitWidth = viewModel::fitMainVideoWidth,
                onSliderDragStart = viewModel::recordUndoCheckpoint,
                onResetFraming = viewModel::resetMainFraming,
                onRetryAiDetect = viewModel::retryAiDetection,
                onImportGallery = launchGalleryPicker,
                onBrowseFiles = launchFilePicker,
                onDismiss = { viewModel.setFramingSheetVisible(false) }
            )

            ExportBottomSheet(
                exportState = uiState.exportState,
                selectedResolution = uiState.selectedExportResolution,
                trimmedDurationMs = uiState.trimmedDurationMs,
                onSelectResolution = viewModel::selectExportResolution,
                onStartExport = viewModel::startExport,
                onCancelExport = viewModel::cancelExport,
                onShareExportedVideo = { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "video/mp4"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, context.getString(R.string.action_share_video))
                    )
                },
                onDismiss = viewModel::dismissExportSheet
            )
        }
    }
}

@Composable
private fun FlowEditorTopBar(
    title: String,
    subtitle: String,
    onBackToHome: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenExport: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowGlassCircleButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back_home),
                onClick = onBackToHome,
                modifier = Modifier.testTag("clipsplit_editor_back_button")
            )
            FlowGlassCircleButton(
                icon = Icons.Outlined.Menu,
                contentDescription = stringResource(R.string.action_menu),
                onClick = onOpenMenu,
                modifier = Modifier.testTag("top_menu_button")
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = FlowWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = FlowTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        FlowGlassCircleButton(
            icon = Icons.Outlined.FileUpload,
            contentDescription = stringResource(R.string.action_export),
            onClick = onOpenExport,
            modifier = Modifier.testTag("top_export_button")
        )
    }
}
