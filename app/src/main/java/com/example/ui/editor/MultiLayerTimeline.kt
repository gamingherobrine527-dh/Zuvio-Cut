package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.engine.AudioWaveformExtractor
import com.example.engine.FrameCompositor
import com.example.model.AudioStemRole
import com.example.model.MediaSourceType
import com.example.model.ProjectTimeline
import com.example.model.TimelineClip
import com.example.model.TimelineTrack
import com.example.model.TrackType
import com.example.ui.dashboard.formatTimecode
import com.example.ui.icons.StudioIcons
import com.example.ui.theme.TimecodeTextStyle
import com.example.ui.theme.TrackAudioColor
import com.example.ui.theme.TrackOverlayColor
import com.example.ui.theme.TrackTextColor
import com.example.ui.theme.TrackVideoColor
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong

// Unified pinned left gutter width so Ruler, Cover+Video, Overlay, Audio, Text & Indicator lines align pixel-for-pixel
private val TRACK_HEADER_WIDTH = 76.dp
private val TRACK_ROW_HEIGHT = 44.dp
private val TRACK_ROW_GAP = 5.dp
private val INDICATOR_ROW_HEIGHT = 10.dp
private val TIMELINE_SIDE_PADDING = 6.dp
private val TIMELINE_HEADER_GAP = 5.dp
private val VN_TRIM_YELLOW = Color(0xFFFACC15)

private val TEXT_ORANGE_FILL = Color(0xFFEA6A00)
private val CAPTION_AMBER_FILL = Color(0xFFE59A00)
private val AUDIO_CYAN_LINE = Color(0xFF06B6D4)
private val OVERLAY_LINE_DARK = Color(0xFFE2E8F0)
private val OVERLAY_LINE_LIGHT = Color(0xFF64748B)

private enum class TimelineFocusCategory {
    OVERVIEW,
    VIDEO,
    AUDIO,
    OVERLAY,
    TEXT_CAPTIONS
}

private data class ClipDragSession(
    val clip: TimelineClip,
    val sourceTrackId: String,
    val sourceRowIndex: Int,
    val sourceTier: TrackType,
    val isAudioClip: Boolean,
    val accent: Color,
    val originStartMs: Long,
    val previewStartMs: Long,
    val targetRowIndex: Int,
    val deltaYPx: Float,
    val snapGuideMs: Long?,
    val willCreateSubLane: Boolean
)

@Composable
fun MultiLayerTimeline(
    timeline: ProjectTimeline,
    playheadMs: Long,
    selectedClipId: String?,
    compositor: FrameCompositor,
    isPlaying: Boolean = false,
    onPausePlayback: () -> Unit = {},
    pxPerSecond: Float = TIMELINE_DEFAULT_PX_PER_SEC,
    onZoomChange: (Float) -> Unit = {},
    onSeek: (Long) -> Unit,
    onSelectClip: (String?) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onMoveVisualTrackToIndex: (String, Int) -> Unit,
    onInlineAddClip: (trackType: TrackType, trackId: String?, startMsOverride: Long?, insertAtEnd: Boolean) -> Unit,
    onExpandAudioMixer: () -> Unit,
    onTrimClipEdge: (clipId: String, trimLeft: Boolean, deltaMs: Long, commitUndo: Boolean) -> Unit = { _, _, _, _ -> },
    onMoveClip: (clipId: String, newStartMs: Long, targetDisplayRowIndex: Int) -> Unit = { _, _, _ -> },
    onReorderMainVideoClips: (orderedClipIds: List<String>) -> Unit = {},
    isMultiSelectMode: Boolean = false,
    multiSelectedClipIds: Set<String> = emptySet(),
    activeCompoundClipTitle: String? = null,
    onToggleMultiSelectMode: () -> Unit = {},
    onToggleClipMultiSelect: (String) -> Unit = {},
    onGroupCompoundClip: () -> Unit = {},
    onEnterCompoundClip: (String) -> Unit = {},
    onExitCompoundClip: () -> Unit = {},
    onOpenCamera3DSheet: () -> Unit = {},
    activeTransitionClipId: String? = null,
    onOpenTransitionPicker: (incomingClipId: String, seamTimeMs: Long) -> Unit = { _, _ -> },
    onAddBreakMarker: () -> Unit = {},
    onMoveBreakMarker: (markerId: String, newTimeMs: Long) -> Unit = { _, _ -> },
    onDeleteBreakMarker: (markerId: String) -> Unit = {},
    onClearAllBreakMarkers: () -> Unit = {},
    coverThumbnailPath: String? = null,
    onOpenCoverPicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val clampedPxPerSec = pxPerSecond.coerceIn(TIMELINE_MIN_PX_PER_SEC, TIMELINE_MAX_PX_PER_SEC)
    val pxPerSecondDp = clampedPxPerSec.dp
    val totalSec = ((timeline.totalDurationMs / 1000f) + 2.5f).coerceAtLeast(10f)
    val contentWidthDp: Dp = (totalSec * pxPerSecondDp.value).dp
    val density = LocalDensity.current
    val pxPerMs = with(density) { pxPerSecondDp.toPx() / 1000f }
    val rowPitchPx = with(density) { (TRACK_ROW_HEIGHT + TRACK_ROW_GAP).toPx() }
    val snapThresholdPx = with(density) { 12.dp.toPx() }
    val horizontalScroll = rememberScrollState()
    val verticalScroll = rememberScrollState()

    // Canonical order used by TimelineReducer.moveClip(targetDisplayRowIndex)
    val canonicalVisualTracks = remember(timeline.tracks) {
        timeline.tracks.filter { it.type != TrackType.AUDIO }.sortedByDescending { it.zOrder }
    }
    val canonicalAudioTracks = remember(timeline.tracks) {
        timeline.tracks.filter { it.type == TrackType.AUDIO }
    }
    val canonicalAllTracks = remember(canonicalVisualTracks, canonicalAudioTracks) {
        canonicalVisualTracks + canonicalAudioTracks
    }

    // Separate track categories for CapCut-style overview & contextual focus ordering
    val videoTracks = remember(timeline.tracks) {
        timeline.tracks.filter { it.type == TrackType.VIDEO }.sortedByDescending { it.zOrder }
    }
    val allOverlayTracks = remember(timeline.tracks) {
        timeline.tracks.filter { it.type == TrackType.OVERLAY }.sortedByDescending { it.zOrder }
    }
    val overlayTracks = remember(allOverlayTracks) {
        val populated = allOverlayTracks.filter { it.clips.isNotEmpty() }
        if (populated.isNotEmpty()) populated else allOverlayTracks.take(1)
    }
    val audioTracks = remember(canonicalAudioTracks) {
        val populated = canonicalAudioTracks.filter { it.clips.isNotEmpty() }
        if (populated.isNotEmpty()) populated else canonicalAudioTracks.take(1)
    }
    val allTextTracks = remember(timeline.tracks) {
        timeline.tracks.filter { it.type == TrackType.TEXT }.sortedByDescending { it.zOrder }
    }
    val textTracks = remember(allTextTracks) {
        val populated = allTextTracks.filter { it.clips.isNotEmpty() }
        if (populated.isNotEmpty()) populated else allTextTracks.take(1)
    }

    val allOverlayClips = remember(allOverlayTracks) { allOverlayTracks.flatMap { it.clips } }
    val allAudioClips = remember(canonicalAudioTracks) { canonicalAudioTracks.flatMap { it.clips } }
    val allTextClips = remember(allTextTracks) { allTextTracks.flatMap { it.clips } }

    // Determine active contextual focus category from selectedClipId
    val focusCategory = remember(selectedClipId, isMultiSelectMode, timeline.tracks) {
        if (selectedClipId == null || isMultiSelectMode) {
            TimelineFocusCategory.OVERVIEW
        } else {
            val ownerTrack = timeline.tracks.firstOrNull { tr -> tr.clips.any { it.id == selectedClipId } }
            when (ownerTrack?.type) {
                TrackType.VIDEO -> TimelineFocusCategory.VIDEO
                TrackType.AUDIO -> TimelineFocusCategory.AUDIO
                TrackType.OVERLAY -> TimelineFocusCategory.OVERLAY
                TrackType.TEXT -> TimelineFocusCategory.TEXT_CAPTIONS
                null -> TimelineFocusCategory.OVERVIEW
            }
        }
    }

    // Track drag-and-drop state (same-tier reordering only: Overlay <-> Overlay, Text <-> Text)
    var draggingTrackId by remember { mutableStateOf<String?>(null) }
    var draggingTrackTier by remember { mutableStateOf<TrackType?>(null) }
    var dragOriginIndex by remember { mutableIntStateOf(-1) }
    var dragTargetIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetYPx by remember { mutableFloatStateOf(0f) }

    // Clip drag-and-drop state
    var activeClipDrag by remember { mutableStateOf<ClipDragSession?>(null) }
    var reorderActiveClipId by remember { mutableStateOf<String?>(null) }
    val isAnyClipDragging = activeClipDrag != null || reorderActiveClipId != null

    // Draggable Break ('✕') cross-mark timestamp adjustment state
    var draggingBreakId by remember { mutableStateOf<String?>(null) }
    var draggingBreakPreviewMs by remember { mutableStateOf(0L) }
    val isDraggingBreak = draggingBreakId != null
    val lockTimelineScroll = isAnyClipDragging || isDraggingBreak

    // Scroll synchronization arbitrator state
    var isUserScrubbing by remember { mutableStateOf(false) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var lastZoomPxPerSec by remember { mutableFloatStateOf(clampedPxPerSec) }

    val latestOverlayTracks by rememberUpdatedState(overlayTracks)
    val latestTextTracks by rememberUpdatedState(textTracks)
    val latestAudioTracks by rememberUpdatedState(audioTracks)
    val latestCanonicalAllTracks by rememberUpdatedState(canonicalAllTracks)
    val latestPlayheadMs by rememberUpdatedState(playheadMs)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnPausePlayback by rememberUpdatedState(onPausePlayback)
    val latestTotalDurationMs by rememberUpdatedState(timeline.totalDurationMs)
    val latestPxPerMs by rememberUpdatedState(pxPerMs)
    val latestMoveCallback by rememberUpdatedState(onMoveVisualTrackToIndex)
    val latestMoveClipCallback by rememberUpdatedState(onMoveClip)
    val mainTrackSeams = remember(timeline.tracks) { timeline.mainTrackSeamTimesMs() }
    val latestMainTrackSeams by rememberUpdatedState(mainTrackSeams)
    val latestBreakMarkers by rememberUpdatedState(timeline.breakMarkers)
    val latestMoveBreakCallback by rememberUpdatedState(onMoveBreakMarker)
    val latestDeleteBreakCallback by rememberUpdatedState(onDeleteBreakMarker)
    val haptics = LocalHapticFeedback.current

    // Detect active user horizontal drag on the timeline to immediately pause auto-scroll
    LaunchedEffect(horizontalScroll) {
        horizontalScroll.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isUserScrubbing = true
                    if (latestIsPlaying) {
                        latestOnPausePlayback()
                    }
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    isUserScrubbing = false
                }
            }
        }
    }

    // Keep live viewport width for hybrid left-to-center playhead scroll calculation
    var latestHalfViewportPx by remember { mutableFloatStateOf(0f) }

    // Bidirectional scrubbing: manual scroll updates playhead live when scrolled past 0
    LaunchedEffect(horizontalScroll) {
        snapshotFlow {
            Triple(horizontalScroll.value, horizontalScroll.isScrollInProgress, isProgrammaticScroll)
        }
            .distinctUntilChanged()
            .collect { (scrollPx, scrolling, programmatic) ->
                if (scrolling && !programmatic && !latestIsPlaying) {
                    val safePxPerMs = latestPxPerMs.coerceAtLeast(0.001f)
                    if (scrollPx > 0) {
                        val targetMs = ((scrollPx + latestHalfViewportPx) / safePxPerMs)
                            .roundToLong()
                            .coerceIn(0L, latestTotalDurationMs)
                        if (abs(targetMs - latestPlayheadMs) >= 10L) {
                            latestOnSeek(targetMs)
                        }
                    } else if (latestPlayheadMs * safePxPerMs > latestHalfViewportPx) {
                        val targetMs = (latestHalfViewportPx / safePxPerMs)
                            .roundToLong()
                            .coerceIn(0L, latestTotalDurationMs)
                        if (abs(targetMs - latestPlayheadMs) >= 10L) {
                            latestOnSeek(targetMs)
                        }
                    }
                }
            }
    }

    // Hybrid auto-scroll: 00:00.0 flush left → playhead glides to center → locks at 50% while timeline scrolls
    LaunchedEffect(playheadMs, clampedPxPerSec, isPlaying, horizontalScroll.maxValue, latestHalfViewportPx) {
        val zoomChanged = abs(clampedPxPerSec - lastZoomPxPerSec) > 0.01f
        lastZoomPxPerSec = clampedPxPerSec
        val targetScrollPx = (playheadMs * pxPerMs - latestHalfViewportPx)
            .roundToInt()
            .coerceIn(0, horizontalScroll.maxValue)
        if (zoomChanged) {
            isProgrammaticScroll = true
            try {
                horizontalScroll.scrollTo(targetScrollPx)
            } finally {
                isProgrammaticScroll = false
            }
        } else if (isPlaying && !isUserScrubbing) {
            isProgrammaticScroll = true
            try {
                horizontalScroll.scrollTo(targetScrollPx)
            } finally {
                isProgrammaticScroll = false
            }
        } else if (!isPlaying && !horizontalScroll.isScrollInProgress && !isUserScrubbing) {
            if (abs(horizontalScroll.value - targetScrollPx) > 2) {
                isProgrammaticScroll = true
                try {
                    horizontalScroll.scrollTo(targetScrollPx)
                } finally {
                    isProgrammaticScroll = false
                }
            }
        }
    }

    fun selectNearestClip(clips: List<TimelineClip>) {
        if (clips.isEmpty()) return
        val underPlayhead = clips.firstOrNull { playheadMs in it.startMs..it.endMs }
        val chosen = underPlayhead ?: clips.minByOrNull { abs(it.startMs - playheadMs) }
        if (chosen != null) onSelectClip(chosen.id)
    }

    fun startClipDrag(clip: TimelineClip, track: TimelineTrack, tierRowIndex: Int, isAudio: Boolean, accent: Color) {
        if (isPlaying) onPausePlayback()
        onSelectClip(clip.id)
        activeClipDrag = ClipDragSession(
            clip = clip,
            sourceTrackId = track.id,
            sourceRowIndex = tierRowIndex,
            sourceTier = track.type,
            isAudioClip = isAudio,
            accent = accent,
            originStartMs = clip.startMs,
            previewStartMs = clip.startMs,
            targetRowIndex = tierRowIndex,
            deltaYPx = 0f,
            snapGuideMs = null,
            willCreateSubLane = false
        )
    }

    fun updateClipDrag(totalDragXPx: Float, totalDragYPx: Float) {
        val session = activeClipDrag ?: return
        val safePxPerMs = pxPerMs.coerceAtLeast(0.01f)
        val rawStartMs = (session.originStartMs + (totalDragXPx / safePxPerMs).roundToLong()).coerceAtLeast(0L)
        val dur = session.clip.durationMs
        val snapThresholdMs = (snapThresholdPx / safePxPerMs).roundToLong().coerceIn(70L, 280L)

        val anchors = buildList<Long> {
            add(0L)
            add(latestPlayheadMs)
            latestCanonicalAllTracks.forEach { tr ->
                tr.clips.forEach { other ->
                    if (other.id != session.clip.id) {
                        add(other.startMs)
                        add(other.endMs)
                    }
                }
            }
        }

        var snappedStart = rawStartMs
        var bestDist = snapThresholdMs + 1L
        var snapGuide: Long? = null

        for (anchor in anchors) {
            val dStart = abs(rawStartMs - anchor)
            if (dStart <= snapThresholdMs && dStart < bestDist) {
                bestDist = dStart
                snappedStart = anchor
                snapGuide = anchor
            }
            val dEnd = abs((rawStartMs + dur) - anchor)
            if (dEnd <= snapThresholdMs && dEnd < bestDist) {
                bestDist = dEnd
                snappedStart = (anchor - dur).coerceAtLeast(0L)
                snapGuide = anchor
            }
        }

        val tierTracks = when (session.sourceTier) {
            TrackType.VIDEO -> videoTracks
            TrackType.OVERLAY -> latestOverlayTracks
            TrackType.TEXT -> latestTextTracks
            TrackType.AUDIO -> latestAudioTracks
        }
        val deltaRows = (totalDragYPx / rowPitchPx).roundToInt()
        val targetTierIdx = (session.sourceRowIndex + deltaRows).coerceIn(0, (tierTracks.lastIndex).coerceAtLeast(0))
        val targetTrack = tierTracks.getOrNull(targetTierIdx)
        val snappedEnd = snappedStart + dur
        val overlapsTarget = targetTrack?.clips?.any { other ->
            other.id != session.clip.id && snappedStart < other.endMs && other.startMs < snappedEnd
        } ?: false

        activeClipDrag = session.copy(
            previewStartMs = snappedStart,
            targetRowIndex = targetTierIdx,
            deltaYPx = totalDragYPx,
            snapGuideMs = snapGuide,
            willCreateSubLane = overlapsTarget
        )
    }

    fun finishClipDrag(commit: Boolean) {
        val session = activeClipDrag
        activeClipDrag = null
        if (commit && session != null) {
            val movedInTime = session.previewStartMs != session.originStartMs
            val movedInLane = session.targetRowIndex != session.sourceRowIndex
            if (movedInTime || movedInLane) {
                val tierTracks = when (session.sourceTier) {
                    TrackType.VIDEO -> videoTracks
                    TrackType.OVERLAY -> latestOverlayTracks
                    TrackType.TEXT -> latestTextTracks
                    TrackType.AUDIO -> latestAudioTracks
                }
                val destTrack = tierTracks.getOrNull(session.targetRowIndex)
                val canonicalIdx = if (destTrack != null) {
                    latestCanonicalAllTracks.indexOfFirst { it.id == destTrack.id }.coerceAtLeast(0)
                } else {
                    latestCanonicalAllTracks.indexOfFirst { it.id == session.sourceTrackId }.coerceAtLeast(0)
                }
                latestMoveClipCallback(session.clip.id, session.previewStartMs, canonicalIdx)
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier
            .fillMaxWidth()
            .timelinePinchToZoom(
                pxPerSecond = clampedPxPerSec,
                onZoomChange = onZoomChange
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Nested Compound Clip Breadcrumb Bar
            if (activeCompoundClipTitle != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(Color(0xFF0EA5E9).copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderZip,
                            contentDescription = null,
                            tint = Color(0xFF0EA5E9),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Main Timeline  ›  $activeCompoundClipTitle",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = onExitCompoundClip,
                        shape = RoundedCornerShape(7.dp),
                        color = Color(0xFF0EA5E9),
                        modifier = Modifier.height(22.dp).testTag("compound_breadcrumb_back")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Return to Main Timeline",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Compact - / + Pinch-to-Zoom Control Bar + Multi-Select / Group / Break / 3D Cam / + Media
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TimelineZoomControlStrip(
                    pxPerSecond = clampedPxPerSec,
                    onZoomChange = onZoomChange,
                    modifier = Modifier.weight(1f)
                )

                if (activeCompoundClipTitle == null) {
                    Surface(
                        onClick = onToggleMultiSelectMode,
                        shape = RoundedCornerShape(6.dp),
                        color = if (isMultiSelectMode) Color(0xFF0EA5E9).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            0.75.dp,
                            if (isMultiSelectMode) Color(0xFF0EA5E9) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .height(21.dp)
                            .testTag("timeline_multiselect_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = if (isMultiSelectMode) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = "Toggle multi-select clips",
                                tint = if (isMultiSelectMode) Color(0xFF0EA5E9) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isMultiSelectMode) "Select (${multiSelectedClipIds.size})" else "Select",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (isMultiSelectMode) Color(0xFF0EA5E9) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isMultiSelectMode && multiSelectedClipIds.size >= 2) {
                        Surface(
                            onClick = onGroupCompoundClip,
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF0EA5E9),
                            modifier = Modifier
                                .height(21.dp)
                                .testTag("timeline_group_compound_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderZip,
                                    contentDescription = "Group into Compound Clip",
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "Group",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    val breakCount = timeline.breakMarkers.size
                    val breakRose = Color(0xFFF43F5E)
                    val breakToleranceMs = maxOf(
                        200L,
                        (12f / (clampedPxPerSec / 1000f).coerceAtLeast(0.01f)).roundToLong()
                    )
                    val nearSeamMs = timeline.findNearestMainTrackSeam(playheadMs, breakToleranceMs)
                    val isOnValidBreakSeam = nearSeamMs != null
                    val hasBreakOnPlayheadSeam = nearSeamMs != null &&
                        timeline.breakMarkers.any { abs(it.timeMs - nearSeamMs) <= 100L }
                    val highlightBreakBtn = hasBreakOnPlayheadSeam || (breakCount > 0 && isOnValidBreakSeam)
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAddBreakMarker()
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = if (highlightBreakBtn) breakRose.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            0.75.dp,
                            if (highlightBreakBtn) breakRose else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .height(21.dp)
                            .alpha(if (isOnValidBreakSeam) 1f else 0.45f)
                            .testTag("timeline_break_marker_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = StudioIcons.BreakSlice,
                                contentDescription = if (hasBreakOnPlayheadSeam) {
                                    "Remove Break Marker at Seam"
                                } else {
                                    "Add Break Export Slice Marker at Seam"
                                },
                                tint = if (highlightBreakBtn) breakRose else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = if (breakCount > 0) "Break ($breakCount)" else "Break",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (highlightBreakBtn) breakRose else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (breakCount > 0) {
                        Surface(
                            onClick = onClearAllBreakMarkers,
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, breakRose.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .height(21.dp)
                                .testTag("timeline_clear_breaks_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Clear All",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = breakRose
                                )
                            }
                        }
                    }

                    val camActive = timeline.camera3d.enabled || timeline.camera3d.keyframes.isNotEmpty()
                    Surface(
                        onClick = onOpenCamera3DSheet,
                        shape = RoundedCornerShape(6.dp),
                        color = if (camActive) Color(0xFF8B5CF6).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            0.75.dp,
                            if (camActive) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .height(21.dp)
                            .testTag("timeline_3d_cam_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (timeline.camera3d.keyframes.isNotEmpty()) {
                                    "3D Cam (${timeline.camera3d.keyframes.size})"
                                } else "3D Cam",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (camActive) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = { onInlineAddClip(TrackType.VIDEO, null, playheadMs, false) },
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF2563EB).copy(alpha = 0.14f),
                        border = BorderStroke(0.75.dp, Color(0xFF2563EB).copy(alpha = 0.65f)),
                        modifier = Modifier
                            .height(21.dp)
                            .testTag("timeline_insert_media_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = StudioIcons.Plus,
                                contentDescription = "Add media at playhead",
                                tint = Color(0xFF2563EB),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Media",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2563EB)
                            )
                        }
                    }
                }
            }

            val hasBreaks = activeCompoundClipTitle == null && timeline.breakMarkers.isNotEmpty()
            val exportSegments = remember(timeline.breakMarkers, timeline.totalDurationMs, draggingBreakId, draggingBreakPreviewMs) {
                if (!hasBreaks) emptyList()
                else {
                    val liveMarkers = timeline.breakMarkers.map { m ->
                        if (m.id == draggingBreakId) m.copy(timeMs = draggingBreakPreviewMs) else m
                    }
                    timeline.copy(breakMarkers = liveMarkers).computeExportSegments()
                }
            }

            // Unified Viewport Container wrapping Ruler + Tracks + Single Fixed 50% Center Playhead!
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        // Instant pause-to-edit when user touches the timeline strip area during playback
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (latestIsPlaying) {
                                latestOnPausePlayback()
                            }
                        }
                    }
            ) {
                val stripViewportWidthDp = (maxWidth - TIMELINE_SIDE_PADDING - TRACK_HEADER_WIDTH - TIMELINE_HEADER_GAP - TIMELINE_SIDE_PADDING)
                    .coerceAtLeast(120.dp)
                val halfViewportDp = stripViewportWidthDp / 2f
                val halfViewportPx = with(density) { halfViewportDp.toPx() }
                SideEffect { latestHalfViewportPx = halfViewportPx }
                // ZERO dead leading space before 00:00.0; keep trailing half-viewport padding so end reaches center
                val totalTrackContentWidthDp = contentWidthDp + halfViewportDp
                val leftStripOffsetPx = with(density) { (TIMELINE_SIDE_PADDING + TRACK_HEADER_WIDTH + TIMELINE_HEADER_GAP).toPx() }
                val stripViewportWidthPx = with(density) { stripViewportWidthDp.toPx() }
                val rulerHeightDp = if (hasBreaks) 34.dp else 26.dp

                val showCameraRow = activeCompoundClipTitle == null &&
                    (timeline.camera3d.enabled || timeline.camera3d.keyframes.isNotEmpty())
                val topTrackOffsetPx = with(density) {
                    (rulerHeightDp + 1.dp + 5.dp + if (showCameraRow) (26.dp + TRACK_ROW_GAP) else 0.dp).toPx()
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // 1. Frame-Accurate Time Ruler with half-viewport padding (walking playhead hidden!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rulerHeightDp)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = TIMELINE_SIDE_PADDING),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TIMELINE_HEADER_GAP)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(TRACK_HEADER_WIDTH)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (focusCategory != TimelineFocusCategory.OVERVIEW && draggingBreakId == null && draggingTrackId == null) {
                                Surface(
                                    onClick = { onSelectClip(null) },
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .height(20.dp)
                                        .testTag("timeline_focus_back_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Back to timeline overview",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = when (focusCategory) {
                                                TimelineFocusCategory.VIDEO -> "VIDEO"
                                                TimelineFocusCategory.AUDIO -> "AUDIO"
                                                TimelineFocusCategory.OVERLAY -> "OVERLAY"
                                                TimelineFocusCategory.TEXT_CAPTIONS -> "TEXT"
                                                TimelineFocusCategory.OVERVIEW -> "LAYERS"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = when {
                                        draggingBreakId != null -> "SLICE ${formatTimecode(draggingBreakPreviewMs)}"
                                        draggingTrackId != null -> "DROP LAYER"
                                        hasBreaks -> "${exportSegments.size} PARTS"
                                        else -> formatTimecode(playheadMs)
                                    },
                                    style = TimecodeTextStyle.copy(fontSize = 9.5.sp, letterSpacing = 0.2.sp),
                                    color = when {
                                        draggingBreakId != null || hasBreaks -> Color(0xFFF43F5E)
                                        draggingTrackId != null -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }
                        }

                        // Scrubbable Time Ruler aligned to the exact stripViewportWidthDp
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .horizontalScroll(horizontalScroll, enabled = !lockTimelineScroll)
                                .pointerInput(pxPerMs) {
                                    detectTapGestures { offset ->
                                        val tappedMs = (offset.x / pxPerMs.coerceAtLeast(0.001f))
                                            .roundToLong()
                                            .coerceIn(0L, latestTotalDurationMs)
                                        onSeek(tappedMs)
                                    }
                                }
                                .testTag("timeline_scrub_ruler")
                        ) {
                            Box(modifier = Modifier.width(totalTrackContentWidthDp).fillMaxHeight()) {
                                FrameAccurateTimeRulerCanvas(
                                    totalSeconds = totalSec,
                                    pxPerSecondDp = clampedPxPerSec,
                                    playheadMs = playheadMs,
                                    startPaddingDp = 0.dp,
                                    showWalkingPlayhead = false
                                )

                                // Numbered Part 1 / Part 2 / Part 3 Segment Chips along top ruler strip
                                if (hasBreaks) {
                                    exportSegments.forEach { seg ->
                                        val segLeftDp = (seg.startMs * pxPerSecondDp.value / 1000f).dp
                                        val segWidthDp = ((seg.durationMs * pxPerSecondDp.value / 1000f).coerceAtLeast(36f)).dp
                                        Box(
                                            modifier = Modifier
                                                .offset(x = segLeftDp + 4.dp)
                                                .width((segWidthDp - 8.dp).coerceAtLeast(28.dp))
                                                .align(Alignment.TopStart)
                                                .padding(top = 1.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFFF43F5E).copy(alpha = 0.14f),
                                                border = BorderStroke(0.6.dp, Color(0xFFF43F5E).copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = seg.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFFF43F5E),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                                )
                                            }
                                        }
                                    }

                                    val totalTimelineMs = timeline.totalDurationMs
                                    timeline.breakMarkers.forEach { marker ->
                                        val isThisDragging = draggingBreakId == marker.id
                                        val displayMs = if (isThisDragging) draggingBreakPreviewMs else marker.timeMs
                                        val markerXDp = (displayMs * pxPerSecondDp.value / 1000f).dp
                                        val latestMarker by rememberUpdatedState(marker)

                                        Box(
                                            modifier = Modifier
                                                .offset(x = markerXDp - 11.dp)
                                                .align(Alignment.BottomStart)
                                                .size(width = 22.dp, height = 22.dp)
                                                .zIndex(if (isThisDragging) 30f else 20f)
                                                .pointerInput(marker.id, pxPerMs, totalTimelineMs) {
                                                    awaitEachGesture {
                                                        val down = awaitFirstDown(requireUnconsumed = false)
                                                        down.consume()
                                                        var accDx = 0f
                                                        var moved = false
                                                        val touchSlop = viewConfiguration.touchSlop
                                                        val originMs = latestMarker.timeMs
                                                        val safePxPerMs = pxPerMs.coerceAtLeast(0.01f)

                                                        while (true) {
                                                            val ev = awaitPointerEvent()
                                                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                            if (!ch.pressed) {
                                                                ch.consume()
                                                                if (moved) {
                                                                    val committed = draggingBreakPreviewMs
                                                                    draggingBreakId = null
                                                                    if (committed != originMs) {
                                                                        latestMoveBreakCallback(latestMarker.id, committed)
                                                                    }
                                                                } else {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    latestDeleteBreakCallback(latestMarker.id)
                                                                }
                                                                break
                                                            }
                                                            val delta = ch.positionChange()
                                                            accDx += delta.x
                                                            if (!moved && abs(accDx) > touchSlop) {
                                                                moved = true
                                                                draggingBreakId = latestMarker.id
                                                                draggingBreakPreviewMs = originMs
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            }
                                                            if (moved) {
                                                                ch.consume()
                                                                val rawMs = originMs + (accDx / safePxPerMs).roundToLong()
                                                                val availableSeams = latestMainTrackSeams.filter { seam ->
                                                                    latestBreakMarkers.none { other ->
                                                                        other.id != latestMarker.id && abs(other.timeMs - seam) <= 100L
                                                                    }
                                                                }
                                                                val snappedSeam = availableSeams.minByOrNull { abs(it - rawMs) } ?: originMs
                                                                if (snappedSeam != draggingBreakPreviewMs) {
                                                                    draggingBreakPreviewMs = snappedSeam
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .testTag("break_marker_handle_${marker.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isThisDragging) Color(0xFFE11D48) else Color(0xFFF43F5E),
                                                border = BorderStroke(
                                                    width = if (isThisDragging) 1.8.dp else 1.2.dp,
                                                    color = Color.White
                                                ),
                                                shadowElevation = if (isThisDragging) 6.dp else 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = StudioIcons.X,
                                                        contentDescription = "Break marker at ${formatTimecode(displayMs)} (tap to remove, drag to move)",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                    // 2. Vertically Scrollable Multi-Track Area (Overview Order OR Contextual Focus Layout)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectClip(null) }
                            )
                            .testTag("timeline_blank_deselect_area")
                    ) {
                        val mainVideoClipsForReorder = remember(videoTracks) {
                            videoTracks.firstOrNull()?.clips?.sortedBy { it.startMs }.orEmpty()
                        }
                        if (reorderActiveClipId != null && mainVideoClipsForReorder.size >= 2) {
                            MainVideoReorderStrip(
                                clips = mainVideoClipsForReorder,
                                initialActiveClipId = reorderActiveClipId,
                                compositor = compositor,
                                onCommitOrder = { orderedIds ->
                                    reorderActiveClipId = null
                                    onReorderMainVideoClips(orderedIds)
                                },
                                onCancel = { reorderActiveClipId = null }
                            )
                        } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(verticalScroll, enabled = !isAnyClipDragging)
                                .padding(horizontal = TIMELINE_SIDE_PADDING, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(TRACK_ROW_GAP)
                        ) {
                            if (showCameraRow) {
                                Camera3DKeyframeTimelineRow(
                                    camera3d = timeline.camera3d,
                                    contentWidthDp = totalTrackContentWidthDp,
                                    startPaddingDp = 0.dp,
                                    pxPerSecondDp = pxPerSecondDp,
                                    horizontalScrollState = horizontalScroll,
                                    lockScroll = lockTimelineScroll,
                                    onClick = onOpenCamera3DSheet
                                )
                            }

                            @Composable
                            fun renderTrackGroup(
                                tracks: List<TimelineTrack>,
                                tier: TrackType,
                                allowHeaderReorder: Boolean
                            ) {
                                val isAudioTier = tier == TrackType.AUDIO
                                tracks.forEachIndexed { tierIdx, track ->
                                    val isDraggingThis = draggingTrackId == track.id
                                    val isSameTierDrag = draggingTrackId != null && draggingTrackTier == tier
                                    val isDropTargetAbove = isSameTierDrag &&
                                        !isDraggingThis &&
                                        dragTargetIndex == tierIdx &&
                                        dragOriginIndex > tierIdx
                                    val isDropTargetBelow = isSameTierDrag &&
                                        !isDraggingThis &&
                                        dragTargetIndex == tierIdx &&
                                        dragOriginIndex < tierIdx

                                    val isClipHoverTarget = activeClipDrag != null &&
                                        activeClipDrag!!.sourceTier == tier &&
                                        activeClipDrag!!.targetRowIndex == tierIdx
                                    val showSubLaneCueAbove = isClipHoverTarget &&
                                        activeClipDrag!!.willCreateSubLane &&
                                        activeClipDrag!!.targetRowIndex <= activeClipDrag!!.sourceRowIndex
                                    val showSubLaneCueBelow = isClipHoverTarget &&
                                        activeClipDrag!!.willCreateSubLane &&
                                        activeClipDrag!!.targetRowIndex > activeClipDrag!!.sourceRowIndex

                                    val headerDragMod = if (allowHeaderReorder && tracks.size > 1) {
                                        Modifier.pointerInput(track.id, tier, rowPitchPx) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    val list = when (tier) {
                                                        TrackType.OVERLAY -> latestOverlayTracks
                                                        TrackType.TEXT -> latestTextTracks
                                                        else -> emptyList()
                                                    }
                                                    val startIdx = list.indexOfFirst { it.id == track.id }
                                                    if (startIdx >= 0) {
                                                        draggingTrackId = track.id
                                                        draggingTrackTier = tier
                                                        dragOriginIndex = startIdx
                                                        dragTargetIndex = startIdx
                                                        dragOffsetYPx = 0f
                                                    }
                                                },
                                                onDragEnd = {
                                                    val activeId = draggingTrackId
                                                    val target = dragTargetIndex
                                                    val origin = dragOriginIndex
                                                    draggingTrackId = null
                                                    draggingTrackTier = null
                                                    dragOffsetYPx = 0f
                                                    dragOriginIndex = -1
                                                    dragTargetIndex = -1
                                                    if (activeId != null && target >= 0 && target != origin) {
                                                        latestMoveCallback(activeId, target)
                                                    }
                                                },
                                                onDragCancel = {
                                                    draggingTrackId = null
                                                    draggingTrackTier = null
                                                    dragOffsetYPx = 0f
                                                    dragOriginIndex = -1
                                                    dragTargetIndex = -1
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetYPx += dragAmount.y
                                                    val list = when (tier) {
                                                        TrackType.OVERLAY -> latestOverlayTracks
                                                        TrackType.TEXT -> latestTextTracks
                                                        else -> emptyList()
                                                    }
                                                    val deltaSlots = (dragOffsetYPx / rowPitchPx).roundToInt()
                                                    val maxIdx = (list.lastIndex).coerceAtLeast(0)
                                                    dragTargetIndex = (dragOriginIndex + deltaSlots).coerceIn(0, maxIdx)
                                                }
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .zIndex(if (isDraggingThis) 10f else 0f)
                                    ) {
                                        if (isDropTargetAbove || showSubLaneCueAbove) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 3.dp)
                                                    .height(3.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(if (showSubLaneCueAbove) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary)
                                            )
                                        }

                                        CompactSubLaneRow(
                                            track = track,
                                            compositor = compositor,
                                            coverThumbnailPath = if (track.type == TrackType.VIDEO) coverThumbnailPath else null,
                                            onOpenCoverPicker = onOpenCoverPicker,
                                            contentWidthDp = totalTrackContentWidthDp,
                                            startPaddingDp = 0.dp,
                                            pxPerSecondDp = pxPerSecondDp,
                                            pxPerMs = pxPerMs,
                                            selectedClipId = selectedClipId,
                                            draggingClipId = activeClipDrag?.clip?.id,
                                            isAnyClipDragging = lockTimelineScroll,
                                            isClipDropHighlighted = isClipHoverTarget && !activeClipDrag!!.willCreateSubLane,
                                            horizontalScrollState = horizontalScroll,
                                            isDragging = isDraggingThis,
                                            dragTranslationY = if (isDraggingThis) dragOffsetYPx else 0f,
                                            showAudioExpandBtn = isAudioTier && tierIdx == 0,
                                            showCategoryIcon = tierIdx == 0,
                                            subLaneOrdinal = tierIdx + 1,
                                            isMultiSelectMode = isMultiSelectMode && !isAudioTier,
                                            multiSelectedClipIds = if (isAudioTier) emptySet() else multiSelectedClipIds,
                                            activeTransitionClipId = activeTransitionClipId,
                                            onOpenTransitionPicker = onOpenTransitionPicker,
                                            onSelectClip = { clipId ->
                                                if (isMultiSelectMode && !isAudioTier) onToggleClipMultiSelect(clipId)
                                                else onSelectClip(clipId)
                                            },
                                            onDoubleTapClip = { clip ->
                                                if (!isMultiSelectMode && clip.sourceType == MediaSourceType.COMPOUND_CLIP) {
                                                    onEnterCompoundClip(clip.id)
                                                }
                                            },
                                            onDeselectClip = { onSelectClip(null) },
                                            onToggleVisibility = { onToggleVisibility(track.id) },
                                            onToggleMute = { onToggleMute(track.id) },
                                            onInlineHeaderAdd = { onInlineAddClip(track.type, track.id, playheadMs, false) },
                                            onInlineGapAdd = { gapMs -> onInlineAddClip(track.type, track.id, gapMs, false) },
                                            onInlineLaneEndAdd = { endMs -> onInlineAddClip(track.type, track.id, endMs, true) },
                                            onExpandAudioMixer = onExpandAudioMixer,
                                            onTrimClipEdge = onTrimClipEdge,
                                            onClipDragStart = { clip, accent ->
                                                startClipDrag(clip, track, tierIdx, isAudio = isAudioTier, accent = accent)
                                            },
                                            onClipDragMove = { dx, dy -> updateClipDrag(dx, dy) },
                                            onClipDragEnd = { commit -> finishClipDrag(commit) },
                                            onLongPressMainVideoReorder = if (tier == TrackType.VIDEO && track.clips.size >= 2) {
                                                { clip ->
                                                    if (isPlaying) onPausePlayback()
                                                    onSelectClip(clip.id)
                                                    reorderActiveClipId = clip.id
                                                }
                                            } else null,
                                            dragHeaderModifier = headerDragMod
                                        )

                                        if (isDropTargetBelow || showSubLaneCueBelow) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 3.dp)
                                                    .height(3.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(if (showSubLaneCueBelow) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                    }
                                }
                            }

                            @Composable
                            fun renderCollapsedTextIndicator() {
                                if (allTextClips.isNotEmpty()) {
                                    CollapsedTrackIndicatorRow(
                                        clips = allTextClips,
                                        contentWidthDp = totalTrackContentWidthDp,
                                        startPaddingDp = 0.dp,
                                        pxPerSecondDp = pxPerSecondDp,
                                        horizontalScrollState = horizontalScroll,
                                        lockScroll = lockTimelineScroll,
                                        isDarkSurface = isDarkSurface,
                                        tier = TrackType.TEXT,
                                        testTag = "collapsed_indicator_text",
                                        onTap = { selectNearestClip(allTextClips) }
                                    )
                                }
                            }

                            @Composable
                            fun renderCollapsedOverlayIndicator() {
                                if (allOverlayClips.isNotEmpty()) {
                                    CollapsedTrackIndicatorRow(
                                        clips = allOverlayClips,
                                        contentWidthDp = totalTrackContentWidthDp,
                                        startPaddingDp = 0.dp,
                                        pxPerSecondDp = pxPerSecondDp,
                                        horizontalScrollState = horizontalScroll,
                                        lockScroll = lockTimelineScroll,
                                        isDarkSurface = isDarkSurface,
                                        tier = TrackType.OVERLAY,
                                        testTag = "collapsed_indicator_overlay",
                                        onTap = { selectNearestClip(allOverlayClips) }
                                    )
                                }
                            }

                            @Composable
                            fun renderCollapsedAudioIndicator() {
                                if (allAudioClips.isNotEmpty()) {
                                    CollapsedTrackIndicatorRow(
                                        clips = allAudioClips,
                                        contentWidthDp = totalTrackContentWidthDp,
                                        startPaddingDp = 0.dp,
                                        pxPerSecondDp = pxPerSecondDp,
                                        horizontalScrollState = horizontalScroll,
                                        lockScroll = lockTimelineScroll,
                                        isDarkSurface = isDarkSurface,
                                        tier = TrackType.AUDIO,
                                        testTag = "collapsed_indicator_audio",
                                        onTap = { selectNearestClip(allAudioClips) }
                                    )
                                }
                            }

                            // Exact Top-to-Bottom Ordering: Single Icon Badge + Compact Grouped Overview Rows
                            when (focusCategory) {
                                TimelineFocusCategory.OVERVIEW -> {
                                    // Nothing selected: Video normal, Overlay/Audio/Text each collapsed into ONE stacked compact row
                                    renderTrackGroup(videoTracks, TrackType.VIDEO, allowHeaderReorder = false)
                                    if (overlayTracks.isNotEmpty()) {
                                        GroupedOverviewTrackRow(
                                            tier = TrackType.OVERLAY,
                                            clips = allOverlayClips,
                                            contentWidthDp = totalTrackContentWidthDp,
                                            pxPerSecondDp = pxPerSecondDp,
                                            horizontalScrollState = horizontalScroll,
                                            lockScroll = lockTimelineScroll,
                                            isDarkSurface = isDarkSurface,
                                            onAddClick = { onInlineAddClip(TrackType.OVERLAY, overlayTracks.first().id, playheadMs, false) },
                                            onTapRow = { selectNearestClip(allOverlayClips) }
                                        )
                                    }
                                    if (audioTracks.isNotEmpty()) {
                                        GroupedOverviewTrackRow(
                                            tier = TrackType.AUDIO,
                                            clips = allAudioClips,
                                            contentWidthDp = totalTrackContentWidthDp,
                                            pxPerSecondDp = pxPerSecondDp,
                                            horizontalScrollState = horizontalScroll,
                                            lockScroll = lockTimelineScroll,
                                            isDarkSurface = isDarkSurface,
                                            onAddClick = { onInlineAddClip(TrackType.AUDIO, audioTracks.first().id, playheadMs, false) },
                                            onTapRow = { selectNearestClip(allAudioClips) }
                                        )
                                    }
                                    if (textTracks.isNotEmpty()) {
                                        GroupedOverviewTrackRow(
                                            tier = TrackType.TEXT,
                                            clips = allTextClips,
                                            contentWidthDp = totalTrackContentWidthDp,
                                            pxPerSecondDp = pxPerSecondDp,
                                            horizontalScrollState = horizontalScroll,
                                            lockScroll = lockTimelineScroll,
                                            isDarkSurface = isDarkSurface,
                                            onAddClick = { onInlineAddClip(TrackType.TEXT, textTracks.first().id, playheadMs, false) },
                                            onTapRow = { selectNearestClip(allTextClips) }
                                        )
                                    }
                                }

                                TimelineFocusCategory.VIDEO -> {
                                    // Text/Captions (collapsed) + Overlay (collapsed) ABOVE -> Main Video -> Audio (collapsed + beat dots) BELOW
                                    renderCollapsedTextIndicator()
                                    renderCollapsedOverlayIndicator()
                                    renderTrackGroup(videoTracks, TrackType.VIDEO, allowHeaderReorder = false)
                                    renderCollapsedAudioIndicator()
                                }

                                TimelineFocusCategory.AUDIO -> {
                                    // Text/Captions (collapsed) + Overlay (collapsed) ABOVE -> Main Video -> Audio(s) EXPANDED BELOW
                                    renderCollapsedTextIndicator()
                                    renderCollapsedOverlayIndicator()
                                    renderTrackGroup(videoTracks, TrackType.VIDEO, allowHeaderReorder = false)
                                    renderTrackGroup(audioTracks, TrackType.AUDIO, allowHeaderReorder = false)
                                }

                                TimelineFocusCategory.OVERLAY -> {
                                    // Text/Captions (collapsed) ABOVE -> Main Video -> Audio (collapsed + beat dots) -> Overlay(s) EXPANDED BELOW
                                    renderCollapsedTextIndicator()
                                    renderTrackGroup(videoTracks, TrackType.VIDEO, allowHeaderReorder = false)
                                    renderCollapsedAudioIndicator()
                                    renderTrackGroup(overlayTracks, TrackType.OVERLAY, allowHeaderReorder = true)
                                }

                                TimelineFocusCategory.TEXT_CAPTIONS -> {
                                    // Overlay (collapsed) ABOVE -> Main Video -> Audio (collapsed + beat dots) -> Text/Captions EXPANDED BELOW
                                    renderCollapsedOverlayIndicator()
                                    renderTrackGroup(videoTracks, TrackType.VIDEO, allowHeaderReorder = false)
                                    renderCollapsedAudioIndicator()
                                    renderTrackGroup(textTracks, TrackType.TEXT, allowHeaderReorder = true)
                                }
                            }

                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { onSelectClip(null) }
                                    )
                            )
                        }
                        }
                    }
                }

                // 3. Vertical Dashed Crimson Slice Lines across ALL tracks for every '✕' Break Marker
                if (hasBreaks && reorderActiveClipId == null) {
                    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(25f)
                    ) {
                        val stripClipLeft = leftStripOffsetPx
                        timeline.breakMarkers.forEach { marker ->
                            val ms = if (draggingBreakId == marker.id) draggingBreakPreviewMs else marker.timeMs
                            val x = leftStripOffsetPx + ms * pxPerMs - horizontalScroll.value
                            if (x >= stripClipLeft && x <= size.width) {
                                drawLine(
                                    color = Color(0xFFF43F5E),
                                    start = Offset(x, rulerHeightDp.toPx()),
                                    end = Offset(x, size.height),
                                    strokeWidth = if (draggingBreakId == marker.id) 2.6.dp.toPx() else 1.8.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                            }
                        }
                    }
                }

                // 4. STRAIGHT VERTICAL PLAYHEAD LINE: crisp straight line dropping straight down from centered Play button
                if (reorderActiveClipId == null) {
                val playheadColor = if (isDarkSurface) Color.White else Color(0xFF0F172A)
                val haloColor = if (isDarkSurface) Color.Black.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.72f)
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(35f)
                ) {
                    val rawX = leftStripOffsetPx + playheadMs * pxPerMs - horizontalScroll.value
                    val cx = rawX.coerceIn(leftStripOffsetPx, leftStripOffsetPx + stripViewportWidthPx)
                    // Subtle outer contrast hairline for legibility over video frames & bright clips
                    drawLine(
                        color = haloColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 3.2.dp.toPx()
                    )
                    // Crisp straight vertical playhead line across all tracks
                    drawLine(
                        color = playheadColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 1.8.dp.toPx()
                    )
                }
                }

                // 5. Floating Lifted Clip Ghost + Magnetic Snap Line + Live Timecode Badge during drag
                activeClipDrag?.let { drag ->
                    drag.snapGuideMs?.let { snapMs ->
                        val snapX = (leftStripOffsetPx + snapMs * pxPerMs - horizontalScroll.value).roundToInt()
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(snapX, 0) }
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Color(0xFF38BDF8))
                                .zIndex(40f)
                        )
                    }

                    val ghostX = (leftStripOffsetPx + drag.previewStartMs * pxPerMs - horizontalScroll.value).roundToInt()
                    val ghostY = (topTrackOffsetPx + drag.sourceRowIndex * rowPitchPx - verticalScroll.value + drag.deltaYPx).roundToInt()
                    val ghostWidthDp = ((drag.clip.durationMs * pxPerSecondDp.value / 1000f).coerceAtLeast(58f)).dp

                    Column(
                        modifier = Modifier
                            .offset { IntOffset(ghostX, (ghostY - 22).coerceAtLeast(0)) }
                            .zIndex(50f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xEE111827),
                            border = BorderStroke(1.dp, if (drag.snapGuideMs != null) Color(0xFF38BDF8) else VN_TRIM_YELLOW),
                            shadowElevation = 6.dp
                        ) {
                            Text(
                                text = buildString {
                                    append(formatTimecode(drag.previewStartMs))
                                    if (drag.snapGuideMs != null) append(" · SNAP")
                                    if (drag.willCreateSubLane) append(" · + New Lane")
                                },
                                style = TimecodeTextStyle.copy(fontSize = 9.5.sp),
                                color = if (drag.snapGuideMs != null) Color(0xFF7DD3FC) else VN_TRIM_YELLOW,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = drag.accent.copy(alpha = 0.88f),
                            border = BorderStroke(2.dp, VN_TRIM_YELLOW),
                            modifier = Modifier
                                .width(ghostWidthDp)
                                .height(TRACK_ROW_HEIGHT - 6.dp)
                                .graphicsLayer {
                                    scaleX = 1.03f
                                    scaleY = 1.06f
                                    shadowElevation = 18f
                                }
                                .shadow(
                                    elevation = 12.dp,
                                    shape = RoundedCornerShape(8.dp),
                                    ambientColor = VN_TRIM_YELLOW,
                                    spotColor = VN_TRIM_YELLOW
                                )
                                .testTag("dragging_clip_ghost")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = StudioIcons.Move,
                                    contentDescription = null,
                                    tint = Color(0xFF111827),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = drag.clip.textConfig?.text?.replace("\n", " ") ?: drag.clip.title,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF111827),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Ultra-thin (2.5dp-3dp) CapCut-style color-coded indicator line representing collapsed categories:
 * - Overlays: light gray / frosted white
 * - Text / Captions: deep orange (regular text) / warm golden amber (captions)
 * - Audio: cyan/teal span with crisp tiny white beat dots at exact beat marker timestamps
 */
@Composable
private fun CollapsedTrackIndicatorRow(
    clips: List<TimelineClip>,
    contentWidthDp: Dp,
    startPaddingDp: Dp,
    pxPerSecondDp: Dp,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    lockScroll: Boolean,
    isDarkSurface: Boolean,
    tier: TrackType,
    testTag: String,
    onTap: () -> Unit
) {
    val labelChar = when (tier) {
        TrackType.TEXT -> "T"
        TrackType.OVERLAY -> "OV"
        TrackType.AUDIO -> "♪"
        TrackType.VIDEO -> "V"
    }
    val headerTint = when (tier) {
        TrackType.TEXT -> TEXT_ORANGE_FILL
        TrackType.OVERLAY -> if (isDarkSurface) OVERLAY_LINE_DARK else OVERLAY_LINE_LIGHT
        TrackType.AUDIO -> AUDIO_CYAN_LINE
        TrackType.VIDEO -> TrackVideoColor
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(INDICATOR_ROW_HEIGHT)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap
            )
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TIMELINE_HEADER_GAP)
    ) {
        Box(
            modifier = Modifier
                .width(TRACK_HEADER_WIDTH)
                .fillMaxHeight(),
            contentAlignment = Alignment.CenterEnd
        ) {
            Text(
                text = labelChar,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, lineHeight = 8.sp),
                fontWeight = FontWeight.ExtraBold,
                color = headerTint.copy(alpha = 0.85f),
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(horizontalScrollState, enabled = !lockScroll)
        ) {
            Canvas(
                modifier = Modifier
                    .width(contentWidthDp)
                    .fillMaxHeight()
            ) {
                val originX = startPaddingDp.toPx()
                val pxPerMs = pxPerSecondDp.toPx() / 1000f
                val lineHeight = 3.dp.toPx()
                val topY = (size.height - lineHeight) * 0.5f
                val centerY = size.height * 0.5f
                val radius = CornerRadius(lineHeight * 0.5f, lineHeight * 0.5f)

                clips.forEach { clip ->
                    val x = originX + clip.startMs * pxPerMs
                    val w = (clip.durationMs * pxPerMs).coerceAtLeast(6.dp.toPx())
                    val color = when (tier) {
                        TrackType.TEXT -> if (clip.textConfig?.isEffectiveCaption() == true) CAPTION_AMBER_FILL else TEXT_ORANGE_FILL
                        TrackType.OVERLAY -> if (isDarkSurface) OVERLAY_LINE_DARK else OVERLAY_LINE_LIGHT
                        TrackType.AUDIO -> AUDIO_CYAN_LINE
                        TrackType.VIDEO -> TrackVideoColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, topY),
                        size = Size(w, lineHeight),
                        cornerRadius = radius
                    )
                    if (tier == TrackType.AUDIO && clip.beatMarkersMs.isNotEmpty()) {
                        val beatDotR = 1.6.dp.toPx()
                        clip.beatMarkersMs.forEach { beatMs ->
                            val bx = originX + (clip.startMs + beatMs) * pxPerMs
                            drawCircle(
                                color = Color.White,
                                radius = beatDotR,
                                center = Offset(bx, centerY)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSubLaneRow(
    track: TimelineTrack,
    compositor: FrameCompositor,
    coverThumbnailPath: String? = null,
    onOpenCoverPicker: () -> Unit = {},
    contentWidthDp: Dp,
    startPaddingDp: Dp,
    pxPerSecondDp: Dp,
    pxPerMs: Float,
    selectedClipId: String?,
    draggingClipId: String?,
    isAnyClipDragging: Boolean,
    isClipDropHighlighted: Boolean,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    isDragging: Boolean,
    dragTranslationY: Float,
    showAudioExpandBtn: Boolean,
    showCategoryIcon: Boolean = true,
    subLaneOrdinal: Int = 1,
    isMultiSelectMode: Boolean,
    multiSelectedClipIds: Set<String>,
    activeTransitionClipId: String?,
    onOpenTransitionPicker: (incomingClipId: String, seamTimeMs: Long) -> Unit,
    onSelectClip: (String) -> Unit,
    onDoubleTapClip: (TimelineClip) -> Unit,
    onDeselectClip: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleMute: () -> Unit,
    onInlineHeaderAdd: () -> Unit,
    onInlineGapAdd: (Long) -> Unit,
    onInlineLaneEndAdd: (Long) -> Unit,
    onExpandAudioMixer: () -> Unit,
    onTrimClipEdge: (clipId: String, trimLeft: Boolean, deltaMs: Long, commitUndo: Boolean) -> Unit,
    onClipDragStart: (TimelineClip, Color) -> Unit,
    onClipDragMove: (Float, Float) -> Unit,
    onClipDragEnd: (Boolean) -> Unit,
    onLongPressMainVideoReorder: ((TimelineClip) -> Unit)? = null,
    dragHeaderModifier: Modifier
) {
    val accent = when (track.type) {
        TrackType.VIDEO -> TrackVideoColor
        TrackType.OVERLAY -> TrackOverlayColor
        TrackType.TEXT -> TEXT_ORANGE_FILL
        TrackType.AUDIO -> track.audioStemRole?.let { Color(it.accentHex) } ?: AUDIO_CYAN_LINE
    }
    val trackIcon = when (track.type) {
        TrackType.VIDEO -> StudioIcons.Film
        TrackType.OVERLAY -> StudioIcons.Layers
        TrackType.TEXT -> StudioIcons.Type
        TrackType.AUDIO -> StudioIcons.Music
    }
    val accessibilityLabel = track.name.ifBlank { track.type.defaultTitle }
    val primaryColor = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TRACK_ROW_HEIGHT)
            .graphicsLayer {
                translationY = dragTranslationY
                scaleX = if (isDragging) 1.02f else 1f
                scaleY = if (isDragging) 1.04f else 1f
                shadowElevation = if (isDragging) 12f else 0f
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TIMELINE_HEADER_GAP)
    ) {
        // Unified Pinned Left Header (exactly TRACK_HEADER_WIDTH = 76.dp on EVERY row!)
        if (track.type == TrackType.VIDEO) {
            Row(
                modifier = Modifier
                    .width(TRACK_HEADER_WIDTH)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Compact vertical Mute / Eye utility strip (26dp)
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(28.dp)
                        .fillMaxHeight()
                        .testTag("track_header_${track.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onToggleMute)
                                .testTag("mute_track_${track.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (track.isMuted) StudioIcons.VolumeX else StudioIcons.Volume2,
                                contentDescription = "Toggle $accessibilityLabel mute",
                                tint = if (track.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onToggleVisibility)
                                .testTag("visibility_track_${track.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (track.isVisible) StudioIcons.Eye else StudioIcons.EyeOff,
                                contentDescription = "Toggle $accessibilityLabel visibility",
                                tint = if (track.isVisible) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }

                // VN-Style 44x44dp "Cover" Thumbnail Square pinned cleanly inside the left header!
                Surface(
                    onClick = onOpenCoverPicker,
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF0E1017),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("timeline_cover_button")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        com.example.ui.zuvio.ProjectCoverThumbnail(
                            thumbnailPath = coverThumbnailPath,
                            fallbackLabel = "IMG",
                            isPhotoProject = false,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.58f))
                                .padding(vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Cover",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    lineHeight = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Choose cover thumbnail",
                                tint = Color.White,
                                modifier = Modifier.size(8.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isDragging) {
                    primaryColor.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                },
                border = BorderStroke(
                    width = if (isDragging) 1.5.dp else 1.dp,
                    color = if (isDragging) primaryColor else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .width(TRACK_HEADER_WIDTH)
                    .fillMaxHeight()
                    .then(dragHeaderModifier)
                    .testTag("track_header_${track.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 5.dp, vertical = 3.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showCategoryIcon) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = trackIcon,
                                    contentDescription = accessibilityLabel,
                                    tint = accent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        } else {
                            // Subtle lane indicator without repeating the category icon badge
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$subLaneOrdinal",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 9.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = accent.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Surface(
                            onClick = onInlineHeaderAdd,
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .size(20.dp)
                                .testTag("add_clip_${track.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = StudioIcons.Plus,
                                    contentDescription = "Add to $accessibilityLabel",
                                    tint = accent,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (track.type != TrackType.AUDIO) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(onClick = onToggleVisibility)
                                    .testTag("visibility_track_${track.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (track.isVisible) StudioIcons.Eye else StudioIcons.EyeOff,
                                    contentDescription = "Toggle $accessibilityLabel visibility",
                                    tint = if (track.isVisible) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                    modifier = Modifier.size(12.5.dp)
                                )
                            }
                        }

                        if (track.type != TrackType.TEXT) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(onClick = onToggleMute)
                                    .testTag("mute_track_${track.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (track.isMuted) StudioIcons.VolumeX else StudioIcons.Volume2,
                                    contentDescription = "Toggle $accessibilityLabel mute",
                                    tint = if (track.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.5.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = StudioIcons.GripVertical,
                                contentDescription = "Hold and drag $accessibilityLabel layer order",
                                tint = if (isDragging) primaryColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                modifier = Modifier.size(12.dp)
                            )
                        }

                        if (showAudioExpandBtn) {
                            Surface(
                                onClick = onExpandAudioMixer,
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .size(18.dp)
                                    .testTag("audio_header_expand_mixer")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = StudioIcons.Maximize2,
                                        contentDescription = "Expand Multi-Layer Audio and Beat Mixer",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(10.5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right Compact Track Strip aligned to exact same stripViewportWidthDp
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = when {
                !track.isVisible -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                isClipDropHighlighted -> Color(0xFF38BDF8).copy(alpha = 0.14f)
                isDragging -> primaryColor.copy(alpha = 0.10f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.80f)
            },
            border = BorderStroke(
                width = if (isDragging || isClipDropHighlighted) 1.5.dp else 1.dp,
                color = when {
                    isClipDropHighlighted -> Color(0xFF38BDF8)
                    isDragging -> primaryColor
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                }
            ),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(horizontalScrollState, enabled = !isAnyClipDragging)
            ) {
                Box(
                    modifier = Modifier
                        .width(contentWidthDp)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDeselectClip
                        )
                ) {
                    if (track.clips.isEmpty()) {
                        Surface(
                            onClick = { onInlineLaneEndAdd(0L) },
                            color = accent.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .offset(x = startPaddingDp)
                                .align(Alignment.CenterStart)
                                .height(26.dp)
                                .testTag("lane_empty_add_${track.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(StudioIcons.Plus, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                                Icon(trackIcon, contentDescription = "Add to $accessibilityLabel", tint = accent, modifier = Modifier.size(13.dp))
                            }
                        }
                    } else {
                        track.clips.forEach { clip ->
                            val leftDp = startPaddingDp + (clip.startMs * pxPerSecondDp.value / 1000f).dp
                            val widthDp = ((clip.durationMs * pxPerSecondDp.value / 1000f).coerceAtLeast(52f)).dp
                            val isSelected = clip.id == selectedClipId
                            val isMultiPicked = clip.id in multiSelectedClipIds
                            val isThisClipDragging = clip.id == draggingClipId

                            CompactClipPill(
                                clip = clip,
                                trackStemRole = track.audioStemRole,
                                compositor = compositor,
                                widthDp = widthDp,
                                pxPerMs = pxPerMs,
                                accent = accent,
                                isSelected = isSelected,
                                isBeingDragged = isThisClipDragging,
                                isMultiSelectMode = isMultiSelectMode,
                                isMultiPicked = isMultiPicked,
                                isMutedByTrack = track.isMuted,
                                onClick = { onSelectClip(clip.id) },
                                onDoubleClick = { onDoubleTapClip(clip) },
                                onTrimEdge = { trimLeft, deltaMs, commitUndo ->
                                    onTrimClipEdge(clip.id, trimLeft, deltaMs, commitUndo)
                                },
                                onDragStart = {
                                    val pillAccent = if (clip.sourceType == MediaSourceType.TEXT_ONLY) {
                                        if (clip.textConfig?.isEffectiveCaption() == true) CAPTION_AMBER_FILL else TEXT_ORANGE_FILL
                                    } else accent
                                    onClipDragStart(clip, pillAccent)
                                },
                                onDragMove = onClipDragMove,
                                onDragEnd = onClipDragEnd,
                                onLongPressReorder = if (onLongPressMainVideoReorder != null) {
                                    { onLongPressMainVideoReorder(clip) }
                                } else null,
                                modifier = Modifier
                                    .offset(x = leftDp)
                                    .width(widthDp)
                                    .fillMaxHeight()
                                    .padding(vertical = 3.dp, horizontal = 1.5.dp)
                            )
                        }

                        // MAIN VIDEO TRACK: Crisp ~2.5dp visual cut seam gap + clickable transition connector between adjacent clips
                        if (track.type == TrackType.VIDEO && track.clips.size >= 2) {
                            val sortedVideoClips = remember(track.clips) { track.clips.sortedBy { it.startMs } }
                            val cutGapBg = MaterialTheme.colorScheme.surfaceContainerLowest
                            for (i in 1 until sortedVideoClips.size) {
                                val prevClip = sortedVideoClips[i - 1]
                                val nextClip = sortedVideoClips[i]
                                if (abs(nextClip.startMs - prevClip.endMs) <= 180L) {
                                    val seamMs = nextClip.startMs
                                    val seamXDp = startPaddingDp + (seamMs * pxPerSecondDp.value / 1000f).dp
                                    val hasTransition = nextClip.transitionIn?.isActive == true
                                    val isEditingSeam = activeTransitionClipId == nextClip.id

                                    // Subtle visual cut gap divider line (~3dp) separating adjacent video, photo, or solid matte clips
                                    Box(
                                        modifier = Modifier
                                            .offset(x = (seamXDp - 1.5.dp).coerceAtLeast(0.dp))
                                            .width(3.dp)
                                            .fillMaxHeight()
                                            .padding(vertical = 3.dp)
                                            .background(cutGapBg)
                                            .zIndex(12f)
                                    )

                                    Surface(
                                        onClick = { onOpenTransitionPicker(nextClip.id, seamMs) },
                                        shape = RoundedCornerShape(6.dp),
                                        color = when {
                                            hasTransition -> Color(0xFF06B6D4)
                                            isEditingSeam -> Color(0xFF0EA5E9)
                                            else -> Color(0xFFF8FAFC)
                                        },
                                        border = BorderStroke(
                                            width = if (isEditingSeam) 2.dp else 1.2.dp,
                                            color = when {
                                                isEditingSeam -> Color(0xFFFACC15)
                                                hasTransition -> Color.White
                                                else -> Color(0xFF1E293B)
                                            }
                                        ),
                                        shadowElevation = if (hasTransition || isEditingSeam) 5.dp else 3.dp,
                                        modifier = Modifier
                                            .offset(x = (seamXDp - 11.dp).coerceAtLeast(0.dp))
                                            .align(Alignment.CenterStart)
                                            .size(22.dp)
                                            .zIndex(18f)
                                            .testTag("video_transition_seam_${nextClip.id}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (hasTransition) StudioIcons.TransitionCut else StudioIcons.Plus,
                                                contentDescription = if (hasTransition) {
                                                    "Edit ${nextClip.transitionIn?.type?.label} transition"
                                                } else {
                                                    "Add transition between ${prevClip.title} and ${nextClip.title}"
                                                },
                                                tint = if (hasTransition || isEditingSeam) Color.White else Color(0xFF0F172A),
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Middle gap '+' insertion badge
                        if (track.clips.size >= 2) {
                            val sortedLaneClips = remember(track.clips) { track.clips.sortedBy { it.startMs } }
                            for (i in 1 until sortedLaneClips.size) {
                                val prevClip = sortedLaneClips[i - 1]
                                val nextClip = sortedLaneClips[i]
                                val gapMs = nextClip.startMs - prevClip.endMs
                                if (gapMs > 220L) {
                                    val midMs = prevClip.endMs + (gapMs / 2L)
                                    val midXDp = startPaddingDp + (midMs * pxPerSecondDp.value / 1000f).dp
                                    Surface(
                                        onClick = { onInlineGapAdd(prevClip.endMs) },
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF2563EB).copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .offset(x = (midXDp - 11.dp).coerceAtLeast(0.dp))
                                            .align(Alignment.CenterStart)
                                            .size(22.dp)
                                            .zIndex(16f)
                                            .testTag("lane_gap_add_${track.id}_$i")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = StudioIcons.Plus,
                                                contentDescription = "Insert media in middle gap of $accessibilityLabel",
                                                tint = Color(0xFF2563EB),
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Inline '+' button at lane end
                        val lastEndMs = track.clips.maxOfOrNull { it.endMs } ?: 0L
                        val plusX = startPaddingDp + (lastEndMs * pxPerSecondDp.value / 1000f).dp + 6.dp
                        Box(
                            modifier = Modifier
                                .offset(x = plusX)
                                .align(Alignment.CenterStart)
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
                                .clickable { onInlineLaneEndAdd(lastEndMs) }
                                .testTag("lane_end_add_${track.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = StudioIcons.Plus,
                                contentDescription = "Append clip to $accessibilityLabel",
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactClipPill(
    clip: TimelineClip,
    trackStemRole: AudioStemRole?,
    compositor: FrameCompositor,
    widthDp: Dp,
    pxPerMs: Float,
    accent: Color,
    isSelected: Boolean,
    isBeingDragged: Boolean,
    isMultiSelectMode: Boolean,
    isMultiPicked: Boolean,
    isMutedByTrack: Boolean,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
    onTrimEdge: (trimLeft: Boolean, deltaMs: Long, commitUndo: Boolean) -> Unit,
    onDragStart: () -> Unit,
    onDragMove: (Float, Float) -> Unit,
    onDragEnd: (Boolean) -> Unit,
    onLongPressReorder: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isCompound = clip.sourceType == MediaSourceType.COMPOUND_CLIP
    val isTextClip = clip.sourceType == MediaSourceType.TEXT_ONLY
    val isCaptionClip = isTextClip && (clip.textConfig?.isEffectiveCaption() == true)
    val isFilmstripClip = clip.sourceType == MediaSourceType.DEVICE_VIDEO ||
        clip.sourceType == MediaSourceType.DEVICE_IMAGE ||
        clip.sourceType == MediaSourceType.FREEZE_IMAGE ||
        clip.sourceType == MediaSourceType.DEMO_SCENE ||
        clip.sourceType == MediaSourceType.AI_AVATAR ||
        clip.sourceType == MediaSourceType.MOTION_OVERLAY ||
        clip.sourceType == MediaSourceType.ANIMATED_FRAME ||
        clip.sourceType == MediaSourceType.MAGNIFIER ||
        clip.sourceType == MediaSourceType.COMPOUND_CLIP
    val isAudioClip = clip.sourceType == MediaSourceType.DEVICE_AUDIO ||
        clip.sourceType == MediaSourceType.DEMO_AUDIO

    val targetThumbCount = remember(widthDp, isFilmstripClip) {
        if (!isFilmstripClip) 0 else (widthDp.value / 36f).roundToInt().coerceIn(2, 28)
    }
    var filmstripFrames by remember(clip.id, clip.mediaPath, clip.demoSceneId, clip.avatarConfig?.persona, clip.animatedFrame?.style, clip.magnifier?.lensShape, clip.magnifier?.frame?.style) {
        mutableStateOf<List<Bitmap>>(emptyList())
    }
    LaunchedEffect(clip.id, clip.mediaPath, clip.demoSceneId, clip.avatarConfig?.persona, clip.animatedFrame?.style, clip.magnifier?.lensShape, clip.magnifier?.frame?.style, targetThumbCount) {
        if (isFilmstripClip && targetThumbCount > 0) {
            filmstripFrames = compositor.filmstripCache.getFilmstripFrames(
                clip = clip,
                frameCount = targetThumbCount,
                thumbW = 64,
                thumbH = 44
            )
        }
    }

    var audioPeaks by remember(clip.id, clip.mediaPath, clip.demoAudioStem, clip.proceduralSfx) {
        mutableStateOf<FloatArray?>(null)
    }
    LaunchedEffect(clip.id, clip.mediaPath, clip.demoAudioStem, clip.proceduralSfx, clip.durationMs, clip.speed, isAudioClip) {
        if (isAudioClip) {
            audioPeaks = AudioWaveformExtractor.getWaveformPeaks(clip, trackStemRole)
        }
    }

    val isEffectStrip = clip.sourceType == MediaSourceType.EFFECT_ADJUSTMENT
    val effectiveAccent = when {
        isCompound -> Color(0xFF0EA5E9)
        isEffectStrip -> Color(0xFF9333EA)
        isCaptionClip -> CAPTION_AMBER_FILL
        isTextClip -> TEXT_ORANGE_FILL
        else -> accent
    }
    val bgColor = when {
        isMultiPicked -> Color(0xFF0EA5E9).copy(alpha = 0.36f)
        isCaptionClip && isSelected -> CAPTION_AMBER_FILL
        isCaptionClip -> CAPTION_AMBER_FILL.copy(alpha = 0.88f)
        isTextClip && isSelected -> TEXT_ORANGE_FILL
        isTextClip -> TEXT_ORANGE_FILL.copy(alpha = 0.86f)
        isEffectStrip && isSelected -> Color(0xFF9333EA).copy(alpha = 0.52f)
        isEffectStrip -> Color(0xFF9333EA).copy(alpha = 0.32f)
        isSelected -> effectiveAccent.copy(alpha = 0.34f)
        else -> effectiveAccent.copy(alpha = 0.18f)
    }
    val borderColor = when {
        isMultiPicked -> Color(0xFF38BDF8)
        isSelected -> VN_TRIM_YELLOW
        isCaptionClip -> Color(0xFFFDE68A).copy(alpha = 0.8f)
        isTextClip -> Color(0xFFFDBA74).copy(alpha = 0.75f)
        else -> effectiveAccent.copy(alpha = 0.58f)
    }

    val showVnHandles = isSelected && !isMultiSelectMode && !isBeingDragged
    val latestTrimCallback by rememberUpdatedState(onTrimEdge)
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnDoubleClick by rememberUpdatedState(onDoubleClick)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragMove by rememberUpdatedState(onDragMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnLongPressReorder by rememberUpdatedState(onLongPressReorder)
    val latestIsSelected by rememberUpdatedState(isSelected)
    val latestIsMultiSelect by rememberUpdatedState(isMultiSelectMode)
    val latestIsLocked by rememberUpdatedState(clip.isLocked)
    val haptic = LocalHapticFeedback.current
    var lastTapMs by remember(clip.id) { mutableStateOf(0L) }

    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = if (isBeingDragged) 0.24f else 1f
            }
            .then(
                if (showVnHandles) {
                    Modifier.shadow(
                        elevation = 5.dp,
                        shape = RoundedCornerShape(8.dp),
                        ambientColor = VN_TRIM_YELLOW.copy(alpha = 0.65f),
                        spotColor = VN_TRIM_YELLOW.copy(alpha = 0.75f)
                    )
                } else Modifier
            )
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(
                width = if (isSelected || isMultiPicked) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .pointerInput(clip.id) {
                val slopPx = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val downId = down.id
                    val downPos = down.position
                    var enteredDrag = false
                    var liftedBeforeDrag = false
                    var abortedToScroll = false
                    var totalDx = 0f
                    var totalDy = 0f

                    if (latestIsMultiSelect || latestIsLocked) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val ch = event.changes.firstOrNull { it.id == downId } ?: break
                            if (!ch.pressed) {
                                val dist = hypot(ch.position.x - downPos.x, ch.position.y - downPos.y)
                                if (dist < slopPx) {
                                    ch.consume()
                                    val now = System.currentTimeMillis()
                                    if (now - lastTapMs < 300L) {
                                        lastTapMs = 0L
                                        latestOnDoubleClick()
                                    } else {
                                        lastTapMs = now
                                        latestOnClick()
                                    }
                                }
                                break
                            }
                        }
                        return@awaitEachGesture
                    }

                    val holdMs = if (latestOnLongPressReorder != null) 1050L else 200L
                    withTimeoutOrNull(holdMs) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val ch = event.changes.firstOrNull { it.id == downId } ?: break
                            if (!ch.pressed) {
                                liftedBeforeDrag = true
                                val dist = hypot(ch.position.x - downPos.x, ch.position.y - downPos.y)
                                if (dist < slopPx) {
                                    ch.consume()
                                    val now = System.currentTimeMillis()
                                    if (now - lastTapMs < 300L) {
                                        lastTapMs = 0L
                                        latestOnDoubleClick()
                                    } else {
                                        lastTapMs = now
                                        latestOnClick()
                                    }
                                }
                                break
                            }
                            val moveDist = hypot(ch.position.x - downPos.x, ch.position.y - downPos.y)
                            if (moveDist > slopPx) {
                                if (latestIsSelected && latestOnLongPressReorder == null) {
                                    enteredDrag = true
                                    totalDx = ch.position.x - downPos.x
                                    totalDy = ch.position.y - downPos.y
                                    ch.consume()
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestOnDragStart()
                                    latestOnDragMove(totalDx, totalDy)
                                } else {
                                    abortedToScroll = true
                                }
                                break
                            }
                        }
                    }

                    if (liftedBeforeDrag || abortedToScroll) return@awaitEachGesture

                    val reorderTrigger = latestOnLongPressReorder
                    if (reorderTrigger != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        reorderTrigger()
                        return@awaitEachGesture
                    }

                    if (!enteredDrag) {
                        enteredDrag = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestOnDragStart()
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val ch = event.changes.firstOrNull { it.id == downId }
                            if (ch == null || !ch.pressed) {
                                latestOnDragEnd(true)
                                break
                            }
                            val delta = ch.positionChange()
                            if (delta != Offset.Zero) {
                                ch.consume()
                                totalDx += delta.x
                                totalDy += delta.y
                                latestOnDragMove(totalDx, totalDy)
                            }
                        }
                    } catch (_: Throwable) {
                        latestOnDragEnd(false)
                    }
                }
            }
            .testTag("timeline_clip_${clip.id}")
    ) {
        if (isFilmstripClip && filmstripFrames.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxSize()) {
                filmstripFrames.forEach { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.58f),
                                Color.Black.copy(alpha = 0.15f),
                                Color.Black.copy(alpha = 0.42f)
                            )
                        )
                    )
            )
        }

        if (isAudioClip && audioPeaks != null) {
            val master = audioPeaks!!
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (showVnHandles) 20.dp else 3.dp, vertical = 4.dp)
            ) {
                val barW = 2.dp.toPx()
                val gap = 1.6.dp.toPx()
                val step = barW + gap
                val count = (size.width / step).toInt().coerceIn(8, 360)
                val samples = AudioWaveformExtractor.resampleForBarCount(master, count)
                val midY = size.height * 0.52f
                val maxH = size.height * 0.88f
                val waveColor = if (clip.isMuted || isMutedByTrack) {
                    Color.Gray.copy(alpha = 0.45f)
                } else {
                    effectiveAccent.copy(alpha = 0.88f)
                }
                for (i in samples.indices) {
                    val h = (samples[i] * maxH).coerceAtLeast(2.5.dp.toPx())
                    drawRoundRect(
                        color = waveColor,
                        topLeft = Offset(i * step, midY - h * 0.5f),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                    )
                }
            }
        }

        // Effect placement span line indicator inside independent draggable Effect bars
        if (isEffectStrip) {
            val fxMode = clip.appliedEffect?.animateMode ?: com.example.model.AnimatePlacementMode.BOTH
            val spanLineColor = Color(0xFFD8B4FE)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                val y = size.height / 2f
                when (fxMode) {
                    com.example.model.AnimatePlacementMode.WHOLE_CLIP -> {
                        drawLine(
                            color = spanLineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 2.4.dp.toPx()
                        )
                    }
                    com.example.model.AnimatePlacementMode.ON_ENTER -> {
                        drawLine(
                            color = spanLineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width * 0.42f, y),
                            strokeWidth = 2.4.dp.toPx()
                        )
                    }
                    com.example.model.AnimatePlacementMode.ON_EXIT -> {
                        drawLine(
                            color = spanLineColor,
                            start = Offset(size.width * 0.58f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 2.4.dp.toPx()
                        )
                    }
                    com.example.model.AnimatePlacementMode.BOTH -> {
                        drawLine(
                            color = spanLineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width * 0.28f, y),
                            strokeWidth = 2.4.dp.toPx()
                        )
                        drawLine(
                            color = spanLineColor,
                            start = Offset(size.width * 0.72f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 2.4.dp.toPx()
                        )
                    }
                }
            }
        }

        val labelColor = when {
            isCaptionClip -> Color(0xFF111827)
            isTextClip -> Color.White
            isFilmstripClip && filmstripFrames.isNotEmpty() -> Color.White
            else -> MaterialTheme.colorScheme.onSurface
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (showVnHandles) 22.dp else 6.dp),
            verticalAlignment = if (isAudioClip) Alignment.Top else Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isMultiSelectMode) {
                Icon(
                    imageVector = if (isMultiPicked) Icons.Rounded.CheckCircle else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = if (isMultiPicked) "Selected for compound" else "Not selected",
                    tint = if (isMultiPicked) Color(0xFF38BDF8) else labelColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(13.dp)
                )
            } else if (isCompound) {
                Icon(
                    imageVector = StudioIcons.FolderComp,
                    contentDescription = "Compound clip — double-tap to edit",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(12.dp)
                )
            } else if (isCaptionClip) {
                // Crisp CC Caption Badge on left side of golden amber Caption pill!
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF111827))
                        .padding(horizontal = 3.5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "CC",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 7.5.sp,
                            lineHeight = 8.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.3.sp
                        ),
                        color = CAPTION_AMBER_FILL
                    )
                }
            }

            Text(
                text = clip.textConfig?.text?.replace("\n", " ") ?: clip.title,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = if (isSelected || isMultiPicked || isTextClip) FontWeight.Bold else FontWeight.SemiBold,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = if (isAudioClip) 1.dp else 0.dp)
                    .weight(1f, fill = false)
            )
            if (clip.isReversed) {
                Icon(
                    imageVector = StudioIcons.RotateCcw,
                    contentDescription = "Reversed",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(11.dp)
                )
            }
            if (clip.isLocked) {
                Icon(
                    imageVector = StudioIcons.Lock,
                    contentDescription = "Locked",
                    tint = VN_TRIM_YELLOW,
                    modifier = Modifier.size(11.dp)
                )
            }
            if (clip.cutout.enabled) {
                Icon(
                    imageVector = StudioIcons.UserCutout,
                    contentDescription = "Cutout active",
                    tint = if (isFilmstripClip && filmstripFrames.isNotEmpty()) Color.White else accent,
                    modifier = Modifier.size(12.dp)
                )
            }
            if (clip.isMuted || isMutedByTrack) {
                Icon(
                    imageVector = StudioIcons.VolumeX,
                    contentDescription = "Muted",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(11.dp)
                )
            }
        }

        if (showVnHandles) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(18.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp))
                    .background(VN_TRIM_YELLOW)
                    .pointerInput(clip.id, pxPerMs) {
                        var accumPx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { accumPx = 0f },
                            onDragEnd = { latestTrimCallback(true, 0L, true) },
                            onDragCancel = { latestTrimCallback(true, 0L, true) }
                        ) { change, dragAmount ->
                            change.consume()
                            accumPx += dragAmount
                            val deltaMs = (accumPx / pxPerMs.coerceAtLeast(0.01f)).roundToLong()
                            if (abs(deltaMs) >= 35L) {
                                accumPx = 0f
                                latestTrimCallback(true, deltaMs, false)
                            }
                        }
                    }
                    .testTag("clip_trim_left_${clip.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = StudioIcons.ChevronLeft,
                    contentDescription = "Drag to trim clip start",
                    tint = Color(0xFF111827),
                    modifier = Modifier.size(13.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(18.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 7.dp, bottomEnd = 7.dp))
                    .background(VN_TRIM_YELLOW)
                    .pointerInput(clip.id, pxPerMs) {
                        var accumPx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { accumPx = 0f },
                            onDragEnd = { latestTrimCallback(false, 0L, true) },
                            onDragCancel = { latestTrimCallback(false, 0L, true) }
                        ) { change, dragAmount ->
                            change.consume()
                            accumPx += dragAmount
                            val deltaMs = (accumPx / pxPerMs.coerceAtLeast(0.01f)).roundToLong()
                            if (abs(deltaMs) >= 35L) {
                                accumPx = 0f
                                latestTrimCallback(false, deltaMs, false)
                            }
                        }
                    }
                    .testTag("clip_trim_right_${clip.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = StudioIcons.ChevronRight,
                    contentDescription = "Drag to trim clip end",
                    tint = Color(0xFF111827),
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        if (clip.keyframes.isNotEmpty() || clip.beatMarkersMs.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dur = clip.durationMs.coerceAtLeast(1L).toFloat()
                val kfRadius = 4.2.dp.toPx()
                val kfY = size.height - 6.dp.toPx()
                clip.keyframes.forEach { kf ->
                    val frac = (kf.timestampMs / dur).coerceIn(0.03f, 0.97f)
                    val cx = frac * size.width
                    val diamond = Path().apply {
                        moveTo(cx, kfY - kfRadius)
                        lineTo(cx + kfRadius, kfY)
                        lineTo(cx, kfY + kfRadius)
                        lineTo(cx - kfRadius, kfY)
                        close()
                    }
                    drawPath(diamond, color = Color(0xFFF59E0B))
                    drawCircle(color = Color.White, radius = 1.4.dp.toPx(), center = Offset(cx, kfY))
                }

                val beatY = size.height - 4.5.dp.toPx()
                val beatR = 3.2.dp.toPx()
                clip.beatMarkersMs.forEach { beatMs ->
                    val frac = (beatMs / dur).coerceIn(0.02f, 0.98f)
                    val bx = frac * size.width
                    drawCircle(color = Color(0xFFEF4444), radius = beatR, center = Offset(bx, beatY))
                    drawCircle(color = Color.White, radius = 1.1.dp.toPx(), center = Offset(bx, beatY))
                }
            }
        }
    }
}

@Composable
private fun Camera3DKeyframeTimelineRow(
    camera3d: com.example.model.CameraTrackConfig,
    contentWidthDp: Dp,
    startPaddingDp: Dp,
    pxPerSecondDp: Dp,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    lockScroll: Boolean,
    onClick: () -> Unit
) {
    val camColor = Color(0xFF8B5CF6)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TIMELINE_HEADER_GAP)
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(7.dp),
            color = camColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, camColor.copy(alpha = 0.55f)),
            modifier = Modifier
                .width(TRACK_HEADER_WIDTH)
                .fillMaxHeight()
                .testTag("timeline_camera3d_header")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(StudioIcons.VideoCam, contentDescription = "3D Camera", tint = camColor, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "3D",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = camColor,
                    maxLines = 1
                )
            }
        }

        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(7.dp),
            color = camColor.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, camColor.copy(alpha = 0.35f)),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("timeline_camera3d_strip")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(horizontalScrollState, enabled = !lockScroll)
            ) {
                Canvas(
                    modifier = Modifier
                        .width(contentWidthDp)
                        .fillMaxHeight()
                ) {
                    val originX = startPaddingDp.toPx()
                    val pxPerSec = pxPerSecondDp.toPx()
                    val cy = size.height * 0.5f
                    drawLine(
                        color = camColor.copy(alpha = 0.3f),
                        start = Offset(originX, cy),
                        end = Offset(size.width - originX, cy),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    val r = 4.6.dp.toPx()
                    camera3d.keyframes.forEach { kf ->
                        val cx = originX + (kf.timestampMs / 1000f) * pxPerSec
                        val d = Path().apply {
                            moveTo(cx, cy - r)
                            lineTo(cx + r, cy)
                            lineTo(cx, cy + r)
                            lineTo(cx - r, cy)
                            close()
                        }
                        drawPath(d, color = Color(0xFFF59E0B))
                        drawCircle(Color.White, radius = 1.6.dp.toPx(), center = Offset(cx, cy))
                    }
                }
            }
        }
    }
}

/**
 * Compact single-row grouped lane shown in the unselected OVERVIEW state for Overlay, Audio,
 * and Text/Captions. Displays **strictly ONE** category icon badge in the left gutter and
 * visually stacks/overlays multiple clips from that category inside a single compact lane.
 * Tapping anywhere on the row selects the nearest clip and expands that category's sub-lanes.
 */
@Composable
private fun GroupedOverviewTrackRow(
    tier: TrackType,
    clips: List<TimelineClip>,
    contentWidthDp: Dp,
    pxPerSecondDp: Dp,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    lockScroll: Boolean,
    isDarkSurface: Boolean,
    onAddClick: () -> Unit,
    onTapRow: () -> Unit
) {
    val accent = when (tier) {
        TrackType.OVERLAY -> TrackOverlayColor
        TrackType.AUDIO -> AUDIO_CYAN_LINE
        TrackType.TEXT -> TEXT_ORANGE_FILL
        TrackType.VIDEO -> TrackVideoColor
    }
    val icon = when (tier) {
        TrackType.OVERLAY -> StudioIcons.Layers
        TrackType.AUDIO -> StudioIcons.Music
        TrackType.TEXT -> StudioIcons.Type
        TrackType.VIDEO -> StudioIcons.Film
    }
    val categoryLabel = when (tier) {
        TrackType.OVERLAY -> "Overlay"
        TrackType.AUDIO -> "Audio"
        TrackType.TEXT -> "Text"
        TrackType.VIDEO -> "Video"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .testTag("grouped_overview_row_${tier.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TIMELINE_HEADER_GAP)
    ) {
        // Single category icon badge in the pinned left gutter (zero repeated icons!)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .width(TRACK_HEADER_WIDTH)
                .fillMaxHeight()
                .clickable(onClick = onTapRow)
                .testTag("grouped_header_${tier.name.lowercase()}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = categoryLabel,
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Surface(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(20.dp)
                        .testTag("grouped_add_${tier.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = StudioIcons.Plus,
                            contentDescription = "Add $categoryLabel",
                            tint = accent,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        // Single compact lane stacking all clips of this category visually at exact timestamps
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f))
                .clickable(onClick = onTapRow)
                .horizontalScroll(horizontalScrollState, enabled = !lockScroll)
        ) {
            if (clips.isEmpty()) {
                Box(
                    modifier = Modifier
                        .width(contentWidthDp)
                        .fillMaxHeight()
                        .padding(start = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "+ Add $categoryLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        maxLines = 1
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .width(contentWidthDp)
                        .fillMaxHeight()
                ) {
                    val sortedClips = remember(clips) { clips.sortedBy { it.startMs } }
                    val overlapCount = sortedClips.size
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val pxPerMs = pxPerSecondDp.toPx() / 1000f
                        val padV = 3.dp.toPx()
                        val laneH = (size.height - padV * 2f).coerceAtLeast(10f)
                        val r = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                        sortedClips.forEachIndexed { idx, clip ->
                            val x = clip.startMs * pxPerMs
                            val w = (clip.durationMs * pxPerMs).coerceAtLeast(10.dp.toPx())
                            val isOverlappingPrev = idx > 0 && clip.startMs < sortedClips[idx - 1].endMs
                            val alpha = if (isOverlappingPrev) 0.72f else 0.90f
                            val fillColor = when (tier) {
                                TrackType.TEXT -> if (clip.textConfig?.isEffectiveCaption() == true) CAPTION_AMBER_FILL else TEXT_ORANGE_FILL
                                TrackType.OVERLAY -> if (isDarkSurface) TrackOverlayColor.copy(alpha = 0.85f) else TrackOverlayColor
                                TrackType.AUDIO -> AUDIO_CYAN_LINE
                                TrackType.VIDEO -> TrackVideoColor
                            }.copy(alpha = alpha)

                            val stackInset = if (isOverlappingPrev) 3.dp.toPx() else 0f
                            drawRoundRect(
                                color = fillColor,
                                topLeft = Offset(x, padV + stackInset * 0.5f),
                                size = Size(w, (laneH - stackInset).coerceAtLeast(8f)),
                                cornerRadius = r
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.25f),
                                topLeft = Offset(x, padV + stackInset * 0.5f),
                                size = Size(w, (laneH - stackInset).coerceAtLeast(8f)),
                                cornerRadius = r,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                            )

                            // Compact audio waveform silhouette + beat marker dots inside single stacked lane
                            if (tier == TrackType.AUDIO) {
                                val cy = size.height * 0.5f
                                val step = 4.dp.toPx()
                                var bx = x + 3.dp.toPx()
                                var bi = 0
                                while (bx < x + w - 3.dp.toPx()) {
                                    val barH = laneH * (0.20f + 0.42f * kotlin.math.abs(kotlin.math.sin((bi * 0.85 + idx * 1.4)).toFloat()))
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.78f),
                                        start = Offset(bx, cy - barH * 0.5f),
                                        end = Offset(bx, cy + barH * 0.5f),
                                        strokeWidth = 1.5.dp.toPx()
                                    )
                                    bx += step
                                    bi++
                                }
                                if (clip.beatMarkersMs.isNotEmpty()) {
                                    clip.beatMarkersMs.forEach { beatMs ->
                                        val bmx = (clip.startMs + beatMs) * pxPerMs
                                        drawCircle(Color.White, radius = 1.8.dp.toPx(), center = Offset(bmx, padV + 3.dp.toPx()))
                                    }
                                }
                            }
                        }
                    }

                    // Micro text labels over Text/Caption & Overlay pills when space permits
                    if (tier != TrackType.AUDIO) {
                        sortedClips.forEach { clip ->
                            val wDp = (clip.durationMs * pxPerSecondDp.value / 1000f).dp
                            if (wDp >= 42.dp) {
                                val leftDp = (clip.startMs * pxPerSecondDp.value / 1000f).dp
                                val label = when (tier) {
                                    TrackType.TEXT -> clip.textConfig?.text?.ifBlank { clip.title } ?: clip.title
                                    else -> clip.title
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .offset(x = leftDp + 6.dp)
                                        .width((wDp - 12.dp).coerceAtLeast(24.dp))
                                )
                            }
                        }
                    }

                    // Subtle stacked count chip when 2+ clips live in this category
                    if (overlapCount >= 2) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                        ) {
                            Text(
                                text = "$overlapCount",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 9.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
