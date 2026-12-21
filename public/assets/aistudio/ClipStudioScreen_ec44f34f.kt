package com.example.ui

import android.content.Intent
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
import com.example.media.VideoPreviewController
import com.example.model.ActiveCamSlot
import com.example.model.ExportState
import com.example.model.StudioMode
import com.example.ui.components.ExportBottomSheet
import com.example.ui.components.FlowGlassCircleButton
import com.example.ui.components.FramingOptionsSheet
import com.example.ui.components.ImportStudioScreen
import com.example.ui.components.PinStreamerCamOverlay
import com.example.ui.components.SplitPreviewCanvas
import com.example.ui.components.StudioControlDock
import com.example.ui.components.TrimTimelineBar
import com.example.ui.theme.FlowBlack
import com.example.ui.theme.FlowTextSecondary
import com.example.ui.theme.FlowWhite
import com.example.viewmodel.ClipStudioViewModel

@Composable
fun ClipStudioScreen(
    viewModel: ClipStudioViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Zero-permission Android Photo Picker for local 16:9 videos
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onVideoSelected(uri)
        }
    }

    // Zero-permission SAF Document Picker for downloaded MP4 clips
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

    // Keep GL split-screen parameters synced at 60fps
    LaunchedEffect(uiState.config) {
        previewController.updateConfig(uiState.config)
    }

    // Keep live volume mute synced
    LaunchedEffect(uiState.isMuted) {
        previewController.setMuted(uiState.isMuted)
    }

    // Sync selected video URI
    LaunchedEffect(uiState.video?.uri) {
        val video = uiState.video
        previewController.setVideoUri(
            uri = video?.uri,
            startMs = uiState.trimStartMs,
            endMs = video?.durationMs ?: Long.MAX_VALUE
        )
    }

    // Sync trim range loop bounds
    LaunchedEffect(uiState.trimStartMs, uiState.trimEndMs) {
        if (uiState.video != null) {
            previewController.updateTrimBounds(uiState.trimStartMs, uiState.trimEndMs)
        }
    }

    // Pause playback when entering Pin Cam or Export
    LaunchedEffect(uiState.mode, uiState.exportState) {
        if (uiState.mode != StudioMode.EDITOR || uiState.exportState !is ExportState.Idle) {
            previewController.setPlaying(false)
        }
    }

    // Lifecycle management for GLSurfaceView & MediaPlayer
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

    val launchGalleryPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val launchFilePicker: () -> Unit = {
        documentPickerLauncher.launch(arrayOf("video/mp4", "video/*"))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FlowBlack)
    ) {
        if (uiState.mode == StudioMode.IMPORT || uiState.video == null) {
            ImportStudioScreen(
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
                    // Adaptive Side-by-Side Workspace for Tablets / Foldables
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
                    // Mobile-First 9:16 Vertical Layout (Canva Structure + Google Flow Styling)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // 1. Top Bar: Circular Menu on left, Centered Title, Circular Export on right
                        FlowEditorTopBar(
                            title = stringResource(R.string.editor_title),
                            subtitle = video.displayName,
                            onOpenMenu = { viewModel.setFramingSheetVisible(true) },
                            onOpenExport = {
                                previewController.setPlaying(false)
                                viewModel.openExportSheet()
                            }
                        )

                        // 2 & 3. Split Preview Cards (Top ~35% Single/Dual Facecam + Bottom ~65% Main Video)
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

                        // 4. Dual-Track Visual Filmstrip Timeline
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

                        // 5. Google Flow Bottom Floating Control Dock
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

        // Full 16:9 "Pin Streamer Cam(s)" & Manual Select Fallback Interactive Overlay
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

        // Frosted-Glass Framing & Clip Options Sheet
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

        // Export 9:16 Video Bottom Sheet (720p / 1080p MP4 with audio)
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

@Composable
private fun FlowEditorTopBar(
    title: String,
    subtitle: String,
    onOpenMenu: () -> Unit,
    onOpenExport: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FlowGlassCircleButton(
            icon = Icons.Outlined.Menu,
            contentDescription = stringResource(R.string.action_menu),
            onClick = onOpenMenu,
            modifier = Modifier.testTag("top_menu_button")
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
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
