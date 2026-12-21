package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FacecamDetectorService
import com.example.media.VideoExportEngine
import com.example.model.ActiveCamSlot
import com.example.model.AiDetectionState
import com.example.model.CamCornerPreset
import com.example.model.ClipStudioUiState
import com.example.model.DetectedCamCandidate
import com.example.model.DualCamLayout
import com.example.model.DualSelectionMode
import com.example.model.EditorSnapshot
import com.example.model.ExportResolution
import com.example.model.ExportState
import com.example.model.FacecamMode
import com.example.model.NormalizedRect
import com.example.model.SplitScreenConfig
import com.example.model.StudioMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "ClipStudioViewModel"
private const val MIN_TRIM_DURATION_MS = 1000L
private const val MAX_HISTORY_SIZE = 30
private const val MIN_MAIN_ZOOM = 0.40f
private const val MAX_MAIN_ZOOM = 3.00f

class ClipStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val facecamDetector = FacecamDetectorService()
    private val exportEngine = VideoExportEngine()

    private val _uiState = MutableStateFlow(ClipStudioUiState())
    val uiState: StateFlow<ClipStudioUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()

    private var aiDetectionJob: Job? = null
    private var filmstripJob: Job? = null
    private var pinFrameJob: Job? = null
    private var exportJob: Job? = null

    fun onVideoSelected(uri: Uri) {
        aiDetectionJob?.cancel()
        filmstripJob?.cancel()
        pinFrameJob?.cancel()
        exportJob?.cancel()
        undoStack.clear()
        redoStack.clear()

        viewModelScope.launch {
            try {
                val metadata = facecamDetector.probeVideoMetadata(getApplication(), uri)
                val initialConfig = SplitScreenConfig(
                    facecamMode = FacecamMode.SINGLE,
                    facecamRect = NormalizedRect.DEFAULT_TOP_RIGHT,
                    secondaryFacecamRect = NormalizedRect.DEFAULT_CAM_2_TOP_LEFT,
                    dualCamLayout = DualCamLayout.SIDE_BY_SIDE,
                    splitRatio = 0.35f,
                    mainZoom = 1.0f,
                    mainPanX = 0f,
                    mainPanY = 0f,
                    videoAspectRatio = metadata.aspectRatio
                )
                _uiState.update { state ->
                    state.pinFrameBitmap?.recycle()
                    state.filmstripFrames.forEach { if (!it.isRecycled) it.recycle() }
                    ClipStudioUiState(
                        mode = StudioMode.EDITOR,
                        video = metadata,
                        isPlaying = false,
                        isMuted = state.isMuted,
                        currentPositionMs = 0L,
                        trimStartMs = 0L,
                        trimEndMs = metadata.durationMs,
                        config = initialConfig,
                        isManuallyPinned = false,
                        aiState = AiDetectionState.Detecting,
                        filmstripFrames = emptyList(),
                        draftCamRect = initialConfig.facecamRect,
                        draftCam2Rect = initialConfig.secondaryFacecamRect,
                        activeDraftCam = ActiveCamSlot.CAM_1,
                        dualSelectionMode = DualSelectionMode.AUTO,
                        manualFallbackNotice = null,
                        canUndo = false,
                        canRedo = false,
                        showFramingSheet = false,
                        selectedExportResolution = state.selectedExportResolution,
                        exportState = ExportState.Idle
                    )
                }
                loadFilmstripThumbnails(uri, metadata.durationMs)
                runAiFacecamDetection(
                    uri = uri,
                    durationMs = metadata.durationMs,
                    dualMode = false,
                    openManualFallbackIfIncomplete = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load selected video", e)
                _uiState.update {
                    it.copy(
                        aiState = AiDetectionState.Error(
                            e.localizedMessage ?: "Unable to read the selected MP4 clip."
                        )
                    )
                }
            }
        }
    }

    private fun loadFilmstripThumbnails(uri: Uri, durationMs: Long) {
        filmstripJob?.cancel()
        filmstripJob = viewModelScope.launch {
            val frames = facecamDetector.extractFilmstripThumbnails(
                context = getApplication(),
                uri = uri,
                durationMs = durationMs,
                count = 7
            )
            _uiState.update { state ->
                if (state.video?.uri == uri) {
                    state.filmstripFrames.forEach { if (!it.isRecycled) it.recycle() }
                    state.copy(filmstripFrames = frames)
                } else {
                    frames.forEach { if (!it.isRecycled) it.recycle() }
                    state
                }
            }
        }
    }

    fun retryAiDetection() {
        val state = _uiState.value
        val video = state.video ?: return
        val isDual = state.config.facecamMode == FacecamMode.DUAL
        runAiFacecamDetection(
            uri = video.uri,
            durationMs = video.durationMs,
            dualMode = isDual,
            openManualFallbackIfIncomplete = isDual
        )
    }

    private fun runAiFacecamDetection(
        uri: Uri,
        durationMs: Long,
        dualMode: Boolean,
        openManualFallbackIfIncomplete: Boolean
    ) {
        aiDetectionJob?.cancel()
        aiDetectionJob = viewModelScope.launch {
            _uiState.update { it.copy(aiState = AiDetectionState.Detecting) }
            try {
                val targetTimeMs = if (durationMs >= 2200L) 2000L else (durationMs / 2L)
                val frame = facecamDetector.extractFrameAt(
                    context = getApplication(),
                    uri = uri,
                    timeMs = targetTimeMs,
                    maxWidth = 1024
                ) ?: throw IllegalStateException("Could not extract 2s frame for AI scan.")

                val candidates = try {
                    facecamDetector.detectFacecams(frame, dualMode = dualMode)
                } finally {
                    frame.recycle()
                }

                if (candidates.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            aiState = AiDetectionState.Error(
                                "No facecam detected. Select manually."
                            )
                        )
                    }
                    if (dualMode && openManualFallbackIfIncomplete) {
                        triggerDualManualFallback(
                            notice = "Auto-detect didn't find facecams. Tap, drag, or draw Cam 1 & Cam 2 manually.",
                            initialSlot = ActiveCamSlot.CAM_1
                        )
                    }
                    return@launch
                }

                val primary = candidates[0]
                val secondary = candidates.getOrNull(1)

                _uiState.update { state ->
                    val isCurrentlyDual = state.config.facecamMode == FacecamMode.DUAL
                    val slotAspect = state.config.targetCamSlotAspect()
                    val vAspect = state.config.videoAspectRatio

                    if (isCurrentlyDual) {
                        val cam1Fitted = primary.rect.fittedToSlotAspect(slotAspect, vAspect)
                        val cam2Raw = secondary?.rect ?: NormalizedRect.oppositeCornerFallback(cam1Fitted)
                        val cam2Fitted = cam2Raw.fittedToSlotAspect(slotAspect, vAspect)

                        val updatedConfig = state.config.copy(
                            facecamRect = cam1Fitted,
                            secondaryFacecamRect = cam2Fitted
                        )
                        state.copy(
                            config = updatedConfig,
                            draftCamRect = cam1Fitted,
                            draftCam2Rect = cam2Fitted,
                            dualSelectionMode = if (secondary != null) {
                                DualSelectionMode.AUTO
                            } else {
                                DualSelectionMode.MANUAL
                            },
                            manualFallbackNotice = if (secondary != null) null else state.manualFallbackNotice,
                            aiState = AiDetectionState.Success(
                                candidates = candidates,
                                selectedCandidateId = primary.id
                            )
                        )
                    } else {
                        val updatedConfig = if (!state.isManuallyPinned) {
                            state.config.copy(
                                facecamRect = primary.rect,
                                secondaryFacecamRect = secondary?.rect
                                    ?: NormalizedRect.oppositeCornerFallback(primary.rect)
                            )
                        } else {
                            state.config
                        }
                        state.copy(
                            config = updatedConfig,
                            draftCamRect = if (!state.isManuallyPinned) primary.rect else state.draftCamRect,
                            draftCam2Rect = if (!state.isManuallyPinned) {
                                updatedConfig.secondaryFacecamRect
                            } else {
                                state.draftCam2Rect
                            },
                            aiState = AiDetectionState.Success(
                                candidates = candidates,
                                selectedCandidateId = primary.id
                            )
                        )
                    }
                }

                // Automatic fallback into Manual Select when 2 Face-Cams finds fewer than 2 faces
                if (dualMode && openManualFallbackIfIncomplete && secondary == null) {
                    triggerDualManualFallback(
                        notice = "Auto-detect found 1 face (locked to Cam 1). Tap, drag, or draw Cam 2 manually.",
                        initialSlot = ActiveCamSlot.CAM_2
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI facecam detection error", e)
                _uiState.update {
                    it.copy(
                        aiState = AiDetectionState.Error(
                            e.localizedMessage ?: "AI detection failed. Select cams manually."
                        )
                    )
                }
                if (dualMode && openManualFallbackIfIncomplete) {
                    triggerDualManualFallback(
                        notice = "Auto-detect failed. Tap, drag, or draw Cam 1 & Cam 2 manually.",
                        initialSlot = ActiveCamSlot.CAM_1
                    )
                }
            }
        }
    }

    private fun triggerDualManualFallback(
        notice: String,
        initialSlot: ActiveCamSlot
    ) {
        val state = _uiState.value
        if (state.mode == StudioMode.PIN_CAM) {
            _uiState.update {
                it.copy(
                    dualSelectionMode = DualSelectionMode.MANUAL,
                    activeDraftCam = initialSlot,
                    manualFallbackNotice = notice
                )
            }
        } else {
            openPinStreamerCam(
                initialSlot = initialSlot,
                manualSelect = true,
                fallbackNotice = notice
            )
        }
    }

    // ---- Dual Face-Cam Controls ----

    fun setFacecamMode(targetMode: FacecamMode) {
        val currentState = _uiState.value
        if (currentState.config.facecamMode == targetMode) return

        recordUndoCheckpoint()

        val video = currentState.video
        val cachedCandidates = (currentState.aiState as? AiDetectionState.Success)?.candidates.orEmpty()

        if (targetMode == FacecamMode.SINGLE) {
            _uiState.update { state ->
                state.copy(
                    config = state.config.copy(facecamMode = FacecamMode.SINGLE),
                    manualFallbackNotice = null
                )
            }
            return
        }

        // Switching to DUAL (2 Face-Cams) Mode
        val nextConfigBase = currentState.config.copy(facecamMode = FacecamMode.DUAL)
        val slotAspect = nextConfigBase.targetCamSlotAspect()
        val vAspect = nextConfigBase.videoAspectRatio

        val hasTwoCached = cachedCandidates.size >= 2
        val (cam1, cam2) = if (hasTwoCached) {
            val c1 = cachedCandidates[0].rect.fittedToSlotAspect(slotAspect, vAspect)
            val c2 = cachedCandidates[1].rect.fittedToSlotAspect(slotAspect, vAspect)
            c1 to c2
        } else {
            val c1 = nextConfigBase.facecamRect.fittedToSlotAspect(slotAspect, vAspect)
            val c2Raw = if (nextConfigBase.secondaryFacecamRect.iou(c1) > 0.35f) {
                NormalizedRect.oppositeCornerFallback(c1)
            } else {
                nextConfigBase.secondaryFacecamRect
            }
            c1 to c2Raw.fittedToSlotAspect(slotAspect, vAspect)
        }

        _uiState.update { state ->
            state.copy(
                config = nextConfigBase.copy(
                    facecamRect = cam1,
                    secondaryFacecamRect = cam2
                ),
                draftCamRect = cam1,
                draftCam2Rect = cam2,
                dualSelectionMode = if (hasTwoCached) DualSelectionMode.AUTO else state.dualSelectionMode,
                manualFallbackNotice = null
            )
        }

        // If we don't already have 2 distinct AI detections, run Gemini dual-cam auto-detect
        // with automatic Manual Select fallback if <2 faces are found
        if (!hasTwoCached && video != null) {
            runAiFacecamDetection(
                uri = video.uri,
                durationMs = video.durationMs,
                dualMode = true,
                openManualFallbackIfIncomplete = true
            )
        }
    }

    fun toggleDualCamLayout() {
        val current = _uiState.value.config.dualCamLayout
        val next = if (current == DualCamLayout.SIDE_BY_SIDE) {
            DualCamLayout.STACKED
        } else {
            DualCamLayout.SIDE_BY_SIDE
        }
        setDualCamLayout(next)
    }

    fun setDualCamLayout(layout: DualCamLayout) {
        if (_uiState.value.config.dualCamLayout == layout) return
        recordUndoCheckpoint()
        _uiState.update { state ->
            val updatedBase = state.config.copy(dualCamLayout = layout)
            val slotAspect = updatedBase.targetCamSlotAspect()
            val vAspect = updatedBase.videoAspectRatio
            val fittedCam1 = updatedBase.facecamRect.fittedToSlotAspect(slotAspect, vAspect)
            val fittedCam2 = updatedBase.secondaryFacecamRect.fittedToSlotAspect(slotAspect, vAspect)
            val fittedDraft1 = state.draftCamRect.fittedToSlotAspect(slotAspect, vAspect)
            val fittedDraft2 = state.draftCam2Rect.fittedToSlotAspect(slotAspect, vAspect)

            state.copy(
                config = updatedBase.copy(
                    facecamRect = fittedCam1,
                    secondaryFacecamRect = fittedCam2
                ),
                draftCamRect = fittedDraft1,
                draftCam2Rect = fittedDraft2
            )
        }
    }

    fun swapDualCams() {
        val state = _uiState.value
        if (state.config.facecamMode != FacecamMode.DUAL) return
        recordUndoCheckpoint()
        _uiState.update { s ->
            s.copy(
                config = s.config.copy(
                    facecamRect = s.config.secondaryFacecamRect,
                    secondaryFacecamRect = s.config.facecamRect
                ),
                draftCamRect = s.draftCam2Rect,
                draftCam2Rect = s.draftCamRect
            )
        }
    }

    // ---- Undo / Redo History ----

    private fun captureCurrentSnapshot(): EditorSnapshot {
        val s = _uiState.value
        return EditorSnapshot(
            config = s.config,
            trimStartMs = s.trimStartMs,
            trimEndMs = s.trimEndMs,
            isManuallyPinned = s.isManuallyPinned
        )
    }

    fun recordUndoCheckpoint() {
        val snap = captureCurrentSnapshot()
        if (undoStack.lastOrNull() == snap) return
        undoStack.addLast(snap)
        while (undoStack.size > MAX_HISTORY_SIZE) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        syncHistoryFlags()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(captureCurrentSnapshot())
        _uiState.update { state ->
            state.copy(
                config = prev.config,
                draftCamRect = prev.config.facecamRect,
                draftCam2Rect = prev.config.secondaryFacecamRect,
                trimStartMs = prev.trimStartMs,
                trimEndMs = prev.trimEndMs,
                isManuallyPinned = prev.isManuallyPinned,
                currentPositionMs = state.currentPositionMs.coerceIn(prev.trimStartMs, prev.trimEndMs),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(captureCurrentSnapshot())
        _uiState.update { state ->
            state.copy(
                config = next.config,
                draftCamRect = next.config.facecamRect,
                draftCam2Rect = next.config.secondaryFacecamRect,
                trimStartMs = next.trimStartMs,
                trimEndMs = next.trimEndMs,
                isManuallyPinned = next.isManuallyPinned,
                currentPositionMs = state.currentPositionMs.coerceIn(next.trimStartMs, next.trimEndMs),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    private fun syncHistoryFlags() {
        _uiState.update {
            it.copy(
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    // ---- Playback, Volume & Framing Controls ----

    fun onPlaybackStateChanged(isPlaying: Boolean) {
        _uiState.update { it.copy(isPlaying = isPlaying) }
    }

    fun onPositionChanged(positionMs: Long) {
        _uiState.update { it.copy(currentPositionMs = positionMs) }
    }

    fun toggleMute() {
        _uiState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun setFramingSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showFramingSheet = visible) }
    }

    fun updateSplitRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0.25f, 0.45f)
        _uiState.update { it.copy(config = it.config.copy(splitRatio = clamped)) }
    }

    fun updateMainZoom(zoom: Float) {
        val clamped = zoom.coerceIn(MIN_MAIN_ZOOM, MAX_MAIN_ZOOM)
        _uiState.update { it.copy(config = it.config.copy(mainZoom = clamped)) }
    }

    fun transformMainVideo(zoomFactor: Float, deltaNormalizedX: Float, deltaNormalizedY: Float) {
        _uiState.update { state ->
            val sensitivity = 1.8f
            val nextZoom = (state.config.mainZoom * zoomFactor).coerceIn(MIN_MAIN_ZOOM, MAX_MAIN_ZOOM)
            val nextX = (state.config.mainPanX + deltaNormalizedX * sensitivity).coerceIn(-1f, 1f)
            val nextY = (state.config.mainPanY + deltaNormalizedY * sensitivity).coerceIn(-1f, 1f)
            state.copy(
                config = state.config.copy(
                    mainZoom = nextZoom,
                    mainPanX = nextX,
                    mainPanY = nextY
                )
            )
        }
    }

    fun fitMainVideoWidth() {
        recordUndoCheckpoint()
        _uiState.update { state ->
            val botHeightRatio = (1f - state.config.splitRatio).coerceAtLeast(0.45f)
            val botAspect = (9f / 16f) / botHeightRatio
            val videoAspect = state.config.videoAspectRatio.coerceAtLeast(0.5f)
            val fitZoom = (botAspect / videoAspect).coerceIn(MIN_MAIN_ZOOM, 1.0f)
            state.copy(
                config = state.config.copy(
                    mainZoom = fitZoom,
                    mainPanX = 0f,
                    mainPanY = 0f
                )
            )
        }
    }

    fun resetMainFraming() {
        recordUndoCheckpoint()
        _uiState.update { state ->
            state.copy(
                config = state.config.copy(
                    mainZoom = 1.0f,
                    mainPanX = 0f,
                    mainPanY = 0f,
                    splitRatio = 0.35f
                )
            )
        }
    }

    fun updateTrimStart(newStartMs: Long) {
        _uiState.update { state ->
            val duration = state.video?.durationMs ?: return@update state
            val maxStart = (state.trimEndMs - MIN_TRIM_DURATION_MS).coerceAtLeast(0L)
            val clamped = newStartMs.coerceIn(0L, maxStart.coerceAtMost(duration))
            val adjustedPos = state.currentPositionMs.coerceIn(clamped, state.trimEndMs)
            state.copy(
                trimStartMs = clamped,
                currentPositionMs = adjustedPos
            )
        }
    }

    fun updateTrimEnd(newEndMs: Long) {
        _uiState.update { state ->
            val duration = state.video?.durationMs ?: return@update state
            val minEnd = (state.trimStartMs + MIN_TRIM_DURATION_MS).coerceAtMost(duration)
            val clamped = newEndMs.coerceIn(minEnd, duration)
            val adjustedPos = state.currentPositionMs.coerceIn(state.trimStartMs, clamped)
            state.copy(
                trimEndMs = clamped,
                currentPositionMs = adjustedPos
            )
        }
    }

    // ---- Pin Streamer Cam(s) & Manual Select Fallback Mode ----

    fun openPinStreamerCam(
        initialSlot: ActiveCamSlot = ActiveCamSlot.CAM_1,
        manualSelect: Boolean = false,
        fallbackNotice: String? = null
    ) {
        val state = _uiState.value
        val video = state.video ?: return
        val timestampMs = state.currentPositionMs.coerceIn(0L, video.durationMs)
        val isDual = state.config.facecamMode == FacecamMode.DUAL
        val slotAspect = state.config.targetCamSlotAspect()
        val vAspect = state.config.videoAspectRatio

        val initialCam1 = if (isDual) {
            state.config.facecamRect.fittedToSlotAspect(slotAspect, vAspect)
        } else {
            state.config.facecamRect
        }
        val initialCam2 = if (isDual) {
            state.config.secondaryFacecamRect.fittedToSlotAspect(slotAspect, vAspect)
        } else {
            state.config.secondaryFacecamRect
        }

        _uiState.update {
            it.copy(
                mode = StudioMode.PIN_CAM,
                isPlaying = false,
                showFramingSheet = false,
                draftCamRect = initialCam1,
                draftCam2Rect = initialCam2,
                activeDraftCam = initialSlot,
                dualSelectionMode = if (manualSelect) DualSelectionMode.MANUAL else it.dualSelectionMode,
                manualFallbackNotice = fallbackNotice,
                isLoadingPinFrame = true
            )
        }

        pinFrameJob?.cancel()
        pinFrameJob = viewModelScope.launch {
            val bitmap = facecamDetector.extractFrameAt(
                context = getApplication(),
                uri = video.uri,
                timeMs = timestampMs,
                maxWidth = 1280
            )
            _uiState.update { current ->
                current.pinFrameBitmap?.recycle()
                current.copy(
                    pinFrameBitmap = bitmap,
                    isLoadingPinFrame = false
                )
            }
        }
    }

    fun selectActiveDraftCam(slot: ActiveCamSlot) {
        _uiState.update { it.copy(activeDraftCam = slot) }
    }

    fun setDualSelectionMode(mode: DualSelectionMode) {
        val state = _uiState.value
        if (mode == DualSelectionMode.MANUAL) {
            _uiState.update {
                it.copy(
                    dualSelectionMode = DualSelectionMode.MANUAL
                )
            }
            return
        }

        // Switching to AUTO AI mode inside Pin Overlay
        _uiState.update {
            it.copy(
                dualSelectionMode = DualSelectionMode.AUTO,
                manualFallbackNotice = null
            )
        }
        val video = state.video ?: return
        runAiFacecamDetection(
            uri = video.uri,
            durationMs = video.durationMs,
            dualMode = state.config.facecamMode == FacecamMode.DUAL,
            openManualFallbackIfIncomplete = state.config.facecamMode == FacecamMode.DUAL
        )
    }

    fun updateDraftCamRect(slot: ActiveCamSlot, rect: NormalizedRect) {
        _uiState.update { state ->
            val clamped = rect.clamped()
            if (slot == ActiveCamSlot.CAM_1 || state.config.facecamMode == FacecamMode.SINGLE) {
                state.copy(
                    draftCamRect = clamped,
                    activeDraftCam = ActiveCamSlot.CAM_1,
                    dualSelectionMode = DualSelectionMode.MANUAL
                )
            } else {
                state.copy(
                    draftCam2Rect = clamped,
                    activeDraftCam = ActiveCamSlot.CAM_2,
                    dualSelectionMode = DualSelectionMode.MANUAL
                )
            }
        }
    }

    fun updateDraftCamZoom(slot: ActiveCamSlot, zoomLevel: Float) {
        _uiState.update { state ->
            val slotAspect = state.config.targetCamSlotAspect()
            val vAspect = state.config.videoAspectRatio
            if (slot == ActiveCamSlot.CAM_1 || state.config.facecamMode == FacecamMode.SINGLE) {
                state.copy(
                    draftCamRect = state.draftCamRect.withZoomLevel(zoomLevel, slotAspect, vAspect),
                    dualSelectionMode = DualSelectionMode.MANUAL
                )
            } else {
                state.copy(
                    draftCam2Rect = state.draftCam2Rect.withZoomLevel(zoomLevel, slotAspect, vAspect),
                    dualSelectionMode = DualSelectionMode.MANUAL
                )
            }
        }
    }

    fun applyCornerPreset(preset: CamCornerPreset) {
        _uiState.update { state ->
            val rawPreset = NormalizedRect.forPreset(preset)
            val isDual = state.config.facecamMode == FacecamMode.DUAL
            val rect = if (isDual) {
                rawPreset.fittedToSlotAspect(
                    state.config.targetCamSlotAspect(),
                    state.config.videoAspectRatio
                )
            } else {
                rawPreset
            }
            if (!isDual || state.activeDraftCam == ActiveCamSlot.CAM_1) {
                state.copy(
                    draftCamRect = rect,
                    dualSelectionMode = DualSelectionMode.MANUAL
                )
            } else {
                state.copy(
                    draftCam2Rect = rect,
                    dualSelectionMode = DualSelectionMode.MANUAL
                )
            }
        }
    }

    fun selectAiCandidateInPinMode(candidate: DetectedCamCandidate) {
        _uiState.update { state ->
            val isDual = state.config.facecamMode == FacecamMode.DUAL
            val fitted = if (isDual) {
                candidate.rect.fittedToSlotAspect(
                    state.config.targetCamSlotAspect(),
                    state.config.videoAspectRatio
                )
            } else {
                candidate.rect.clamped()
            }
            val updatedAi = when (val ai = state.aiState) {
                is AiDetectionState.Success -> ai.copy(selectedCandidateId = candidate.id)
                else -> ai
            }
            if (!isDual || state.activeDraftCam == ActiveCamSlot.CAM_1) {
                state.copy(
                    draftCamRect = fitted,
                    aiState = updatedAi
                )
            } else {
                state.copy(
                    draftCam2Rect = fitted,
                    aiState = updatedAi
                )
            }
        }
    }

    fun lockPinnedCam() {
        recordUndoCheckpoint()
        _uiState.update { state ->
            state.pinFrameBitmap?.recycle()
            state.copy(
                mode = StudioMode.EDITOR,
                config = state.config.copy(
                    facecamRect = state.draftCamRect.clamped(),
                    secondaryFacecamRect = state.draftCam2Rect.clamped()
                ),
                isManuallyPinned = true,
                manualFallbackNotice = null,
                pinFrameBitmap = null,
                isLoadingPinFrame = false
            )
        }
    }

    fun cancelPinCam() {
        pinFrameJob?.cancel()
        _uiState.update { state ->
            state.pinFrameBitmap?.recycle()
            state.copy(
                mode = StudioMode.EDITOR,
                manualFallbackNotice = null,
                pinFrameBitmap = null,
                isLoadingPinFrame = false
            )
        }
    }

    // ---- Export ----

    fun openExportSheet() {
        _uiState.update { state ->
            state.copy(
                isPlaying = false,
                showFramingSheet = false,
                exportState = ExportState.Configuring(state.selectedExportResolution)
            )
        }
    }

    fun selectExportResolution(resolution: ExportResolution) {
        _uiState.update { state ->
            state.copy(
                selectedExportResolution = resolution,
                exportState = ExportState.Configuring(resolution)
            )
        }
    }

    fun startExport() {
        val state = _uiState.value
        val video = state.video ?: return
        val resolution = state.selectedExportResolution

        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    exportState = ExportState.Exporting(
                        resolution = resolution,
                        progress = 0f,
                        stageLabel = "Initializing hardware encoder…"
                    )
                )
            }
            try {
                val result = exportEngine.exportClip(
                    context = getApplication(),
                    sourceUri = video.uri,
                    config = state.config,
                    trimStartMs = state.trimStartMs,
                    trimEndMs = state.trimEndMs,
                    resolution = resolution,
                    onProgress = { progress, label ->
                        _uiState.update { current ->
                            current.copy(
                                exportState = ExportState.Exporting(
                                    resolution = resolution,
                                    progress = progress,
                                    stageLabel = label
                                )
                            )
                        }
                    }
                )
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Success(
                            outputUri = result.outputUri,
                            displayName = result.displayName,
                            fileSizeBytes = result.fileSizeBytes,
                            resolution = resolution
                        )
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(exportState = ExportState.Idle)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Error(
                            e.localizedMessage ?: "Export failed. Try 720p or another clip."
                        )
                    )
                }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun dismissExportSheet() {
        if (_uiState.value.exportState is ExportState.Exporting) return
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    override fun onCleared() {
        super.onCleared()
        _uiState.value.pinFrameBitmap?.recycle()
        _uiState.value.filmstripFrames.forEach { if (!it.isRecycled) it.recycle() }
    }
}
