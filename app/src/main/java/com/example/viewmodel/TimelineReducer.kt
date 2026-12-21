package com.example.viewmodel

import com.example.data.ImportedMediaResult
import com.example.engine.KeyframeEvaluator
import com.example.model.AspectRatioPreset
import com.example.model.AudioStemRole
import com.example.model.ClipKeyframe
import com.example.model.ClipTransform
import com.example.model.CutoutConfig
import com.example.model.EasingCurveType
import com.example.model.LightEffectConfig
import com.example.model.MediaSourceType
import com.example.model.ProjectTimeline
import com.example.model.TextOverlayConfig
import com.example.model.TimelineClip
import com.example.model.TimelineTrack
import com.example.model.TrackType
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Pure immutable timeline reducer supporting CapCut/VN-style automatic stacked sub-lanes
 * (zero overlapping clips on any row), independent visual Z-order drag-and-drop,
 * automatic cleanup of empty extra sub-lanes, and 4-stem Audio Mixer controls.
 */
object TimelineReducer {

    private fun clipsOverlap(a: TimelineClip, b: TimelineClip): Boolean =
        a.startMs < b.endMs && b.startMs < a.endMs

    fun setAspectRatio(timeline: ProjectTimeline, preset: AspectRatioPreset): ProjectTimeline =
        timeline.copy(aspectRatio = preset)

    fun toggleTrackVisibility(timeline: ProjectTimeline, trackId: String): ProjectTimeline =
        timeline.copy(
            tracks = timeline.tracks.map {
                if (it.id == trackId) it.copy(isVisible = !it.isVisible) else it
            }
        )

    fun toggleTrackMute(timeline: ProjectTimeline, trackId: String): ProjectTimeline =
        timeline.copy(
            tracks = timeline.tracks.map {
                if (it.id == trackId) it.copy(isMuted = !it.isMuted) else it
            }
        )

    fun toggleTrackSolo(timeline: ProjectTimeline, trackId: String): ProjectTimeline =
        timeline.copy(
            tracks = timeline.tracks.map {
                if (it.id == trackId) it.copy(isSolo = !it.isSolo) else it
            }
        )

    fun setTrackVolume(timeline: ProjectTimeline, trackId: String, volume: Float): ProjectTimeline =
        timeline.copy(
            tracks = timeline.tracks.map {
                if (it.id == trackId) it.copy(trackVolume = volume.coerceIn(0f, 2f)) else it
            }
        )

    fun toggleTrackCollapsed(timeline: ProjectTimeline, trackId: String): ProjectTimeline =
        timeline.copy(
            tracks = timeline.tracks.map {
                if (it.id == trackId) it.copy(isCollapsed = !it.isCollapsed) else it
            }
        )

    /**
     * Adjusts layer zOrder by one step among visual tracks (kept for accessibility/shortcuts).
     */
    fun reorderTrack(timeline: ProjectTimeline, trackId: String, bringForward: Boolean): ProjectTimeline {
        val visualTopToBottom = timeline.tracks
            .filter { it.type != TrackType.AUDIO }
            .sortedByDescending { it.zOrder }
        val currentIdx = visualTopToBottom.indexOfFirst { it.id == trackId }
        if (currentIdx == -1) return timeline
        val targetIdx = if (bringForward) currentIdx - 1 else currentIdx + 1
        return moveVisualTrackToDisplayIndex(timeline, trackId, targetIdx)
    }

    /**
     * Moves any visual track / sub-lane directly to [targetDisplayIndex] in top-to-bottom visual order
     * (0 = topmost foreground layer, lastIndex = bottommost backdrop layer) for press-and-hold drag-and-drop.
     */
    fun moveVisualTrackToDisplayIndex(
        timeline: ProjectTimeline,
        trackId: String,
        targetDisplayIndex: Int
    ): ProjectTimeline {
        val targetTrack = timeline.tracks.firstOrNull { it.id == trackId && it.type != TrackType.AUDIO }
            ?: return timeline
        // Keep tier invariants strict: swap relative order strictly within the track's own tier (e.g. Overlay 1 <-> Overlay 2)
        val sameTierTopToBottom = timeline.tracks
            .filter { it.type == targetTrack.type }
            .sortedByDescending { it.zOrder }
            .toMutableList()

        val fromIdx = sameTierTopToBottom.indexOfFirst { it.id == trackId }
        if (fromIdx == -1 || sameTierTopToBottom.size < 2) return timeline
        val clampedTarget = targetDisplayIndex.coerceIn(0, sameTierTopToBottom.lastIndex)
        if (fromIdx == clampedTarget) return timeline

        val moved = sameTierTopToBottom.removeAt(fromIdx)
        sameTierTopToBottom.add(clampedTarget, moved)

        val reorderedOthers = timeline.tracks.filter { it.type != targetTrack.type }
        val combined = reindexVisualZOrdersByTier(reorderedOthers + sameTierTopToBottom)
        return timeline.copy(tracks = normalizeSubLaneLabels(combined))
    }

    /**
     * Moves an Overlay sub-lane up (renders on top of sibling overlays) or down (renders beneath sibling overlays)
     * strictly inside the Overlay tier so it ALWAYS stays above Main Video and below Text/Captions.
     */
    fun moveOverlayTrackRelative(
        timeline: ProjectTimeline,
        trackId: String,
        bringForward: Boolean
    ): ProjectTimeline {
        val overlayTopToBottom = timeline.tracks
            .filter { it.type == TrackType.OVERLAY }
            .sortedByDescending { it.zOrder }
        val idx = overlayTopToBottom.indexOfFirst { it.id == trackId }
        if (idx == -1) return timeline
        val targetIdx = if (bringForward) idx - 1 else idx + 1
        if (targetIdx !in overlayTopToBottom.indices) return timeline
        return moveVisualTrackToDisplayIndex(timeline, trackId, targetIdx)
    }

    /**
     * Guarantees strict canvas render Z-order invariants regardless of UI timeline row layout:
     * - Tier 0 (bottom): Main Video
     * - Tier 1 (middle): Overlay sub-lanes (preserving Overlay A above Overlay B relative order)
     * - Tier 2 (top): Text & Captions sub-lanes
     */
    fun reindexVisualZOrdersByTier(tracks: List<TimelineTrack>): List<TimelineTrack> {
        val videoTier = tracks.filter { it.type == TrackType.VIDEO }.sortedBy { it.zOrder }
        val overlayTier = tracks.filter { it.type == TrackType.OVERLAY }.sortedBy { it.zOrder }
        val textTier = tracks.filter { it.type == TrackType.TEXT }.sortedBy { it.zOrder }
        val audioTracks = tracks.filter { it.type == TrackType.AUDIO }

        var z = 0
        val reindexedVisual = buildList<TimelineTrack> {
            videoTier.forEach { add(it.copy(zOrder = z++)) }
            overlayTier.forEach { add(it.copy(zOrder = z++)) }
            textTier.forEach { add(it.copy(zOrder = z++)) }
        }
        return reindexedVisual + audioTracks
    }

    /**
     * Ensures all 4 studio audio stem lanes (Vocals, Beats, Bass/808s, SFX) exist
     * when opening the expandable Multi-Layer Audio & Beat Mixer.
     */
    fun ensureAudioStemTracks(timeline: ProjectTimeline): ProjectTimeline {
        val existingTracks = timeline.tracks.toMutableList()
        // If there's an un-tagged legacy primary audio track, assign it to BEATS so existing demo beats appear in Beats lane
        val unassignedIdx = existingTracks.indexOfFirst { it.type == TrackType.AUDIO && it.audioStemRole == null }
        val hasBeats = existingTracks.any { it.type == TrackType.AUDIO && it.audioStemRole == AudioStemRole.BEATS }
        if (unassignedIdx >= 0 && !hasBeats) {
            existingTracks[unassignedIdx] = existingTracks[unassignedIdx].copy(
                audioStemRole = AudioStemRole.BEATS,
                name = AudioStemRole.BEATS.shortLabel
            )
        }

        val nextBaseZ = (existingTracks.maxOfOrNull { it.zOrder } ?: 0) + 1
        var zCursor = nextBaseZ
        AudioStemRole.entries.forEach { role ->
            val exists = existingTracks.any { it.type == TrackType.AUDIO && it.audioStemRole == role }
            if (!exists) {
                existingTracks += TimelineTrack(
                    id = "track_audio_${role.name.lowercase()}",
                    type = TrackType.AUDIO,
                    name = role.shortLabel,
                    zOrder = zCursor++,
                    audioStemRole = role,
                    trackVolume = 1.0f
                )
            }
        }
        return timeline.copy(tracks = normalizeSubLaneLabels(existingTracks))
    }

    /**
     * Inserts [clip] into [trackType] with CapCut/VN zero-overlap guarantee:
     * - If an existing lane of [trackType] (matching [preferredTrackId] or [preferredAudioStem] if provided)
     *   has no overlapping clip in `[clip.startMs, clip.endMs)`, places it cleanly on that lane.
     * - Otherwise automatically spawns a new stacked sub-lane (`Text 1`, `Text 2`, `Overlay 1`, `Overlay 2`, etc.)
     *   with its own independent Z-order so overlapping clips NEVER collide on the same row.
     */
    fun addClipToTrack(
        timeline: ProjectTimeline,
        trackType: TrackType,
        clip: TimelineClip,
        preferredTrackId: String? = null,
        preferredAudioStem: AudioStemRole? = null
    ): ProjectTimeline {
        val tracks = timeline.tracks.toMutableList()

        // 1. Check preferred track explicitly first (e.g. inline + on a specific stem or sub-lane)
        val preferredTrack = preferredTrackId?.let { pid ->
            tracks.firstOrNull { it.id == pid && it.type == trackType }
        }
        if (preferredTrack != null && preferredTrack.clips.none { clipsOverlap(it, clip) }) {
            val idx = tracks.indexOfFirst { it.id == preferredTrack.id }
            tracks[idx] = preferredTrack.copy(
                clips = (preferredTrack.clips + clip).sortedBy { it.startMs },
                isCollapsed = false,
                isVisible = true
            )
            return timeline.copy(tracks = normalizeSubLaneLabels(tracks))
        }

        // 2. Check existing candidate lanes of this TrackType (and stem role if Audio) for a free non-overlapping slot
        val candidates = tracks
            .filter { tr ->
                tr.type == trackType &&
                    (preferredAudioStem == null || tr.audioStemRole == preferredAudioStem)
            }
            .sortedByDescending { it.zOrder }

        val freeLane = candidates.firstOrNull { lane -> lane.clips.none { clipsOverlap(it, clip) } }
        if (freeLane != null) {
            val idx = tracks.indexOfFirst { it.id == freeLane.id }
            tracks[idx] = freeLane.copy(
                clips = (freeLane.clips + clip).sortedBy { it.startMs },
                isCollapsed = false,
                isVisible = true
            )
            return timeline.copy(tracks = normalizeSubLaneLabels(tracks))
        }

        // 3. All existing lanes overlap this clip's time range -> Spawn a new stacked sub-lane!
        val newTrackId = "track_${trackType.name.lowercase()}_${UUID.randomUUID().toString().take(6)}"
        if (trackType == TrackType.AUDIO) {
            val stemRole = preferredAudioStem ?: preferredTrack?.audioStemRole
            val nextZ = (tracks.maxOfOrNull { it.zOrder } ?: 0) + 1
            tracks += TimelineTrack(
                id = newTrackId,
                type = TrackType.AUDIO,
                name = stemRole?.shortLabel ?: trackType.defaultTitle,
                zOrder = nextZ,
                audioStemRole = stemRole,
                trackVolume = 1.0f,
                clips = listOf(clip)
            )
            return timeline.copy(tracks = normalizeSubLaneLabels(tracks))
        } else {
            // Visual track: insert directly above the highest sibling of the same TrackType while strictly preserving tier order
            val sameTypeTop = tracks
                .filter { it.type == trackType }
                .maxOfOrNull { it.zOrder } ?: -1
            val newVisualTrack = TimelineTrack(
                id = newTrackId,
                type = trackType,
                name = trackType.defaultTitle,
                zOrder = sameTypeTop + 1,
                isVisible = true,
                clips = listOf(clip)
            )
            // Bump zOrder slightly within the same type when needed so newest sub-lane stays on top of its siblings
            val adjusted = tracks.map { tr ->
                if (tr.type == trackType && tr.zOrder >= newVisualTrack.zOrder) tr.copy(zOrder = tr.zOrder - 1) else tr
            } + newVisualTrack
            val reindexed = reindexVisualZOrdersByTier(adjusted)
            return timeline.copy(tracks = normalizeSubLaneLabels(reindexed))
        }
    }

    /**
     * Inserts a chronologically ordered list of clips (1 -> 2 -> 3) into [trackType] at an exact timeline position:
     * - [insertAtEnd] == true: appends clips 1 -> 2 -> 3 sequentially at the end of the target lane.
     * - [insertAtEnd] == false:
     *   * If [insertAtMs] lies strictly inside an existing clip on the target lane, splits that clip at [insertAtMs],
     *     places clips 1 -> 2 -> 3 sequentially at [insertAtMs], and ripple-shifts the right half plus all following
     *     clips forward cleanly without overwriting anything.
     *   * If [insertAtMs] is at the start, a cut seam, or a middle gap between clips, places clips 1 -> 2 -> 3
     *     sequentially at that slot and ripple-shifts all following clips forward cleanly.
     *   * If [insertAtMs] is at or after the last clip on the lane, appends sequentially at [insertAtMs].
     */
    fun insertOrderedClipsAtPosition(
        timeline: ProjectTimeline,
        trackType: TrackType,
        orderedClips: List<TimelineClip>,
        insertAtMs: Long,
        insertAtEnd: Boolean = false,
        preferredTrackId: String? = null,
        preferredAudioStem: AudioStemRole? = null
    ): Pair<ProjectTimeline, String?> {
        if (orderedClips.isEmpty()) return timeline to null

        val tracks = timeline.tracks.toMutableList()
        val targetIndex = run {
            val byId = preferredTrackId?.let { pid ->
                tracks.indexOfFirst { it.id == pid && it.type == trackType }
            } ?: -1
            if (byId >= 0) byId
            else if (trackType == TrackType.AUDIO && preferredAudioStem != null) {
                tracks.indexOfFirst { it.type == TrackType.AUDIO && it.audioStemRole == preferredAudioStem }
                    .takeIf { it >= 0 }
                    ?: tracks.indexOfFirst { it.type == TrackType.AUDIO }
            } else if (trackType == TrackType.VIDEO) {
                // Primary Main Video Track is the lowest-zOrder VIDEO lane
                tracks.withIndex()
                    .filter { it.value.type == TrackType.VIDEO }
                    .minByOrNull { it.value.zOrder }
                    ?.index ?: -1
            } else {
                tracks.indexOfFirst { it.type == trackType }
            }
        }

        if (targetIndex < 0) {
            var current = timeline
            var cursor = if (insertAtEnd) timeline.totalDurationMs else insertAtMs.coerceAtLeast(0L)
            var firstId: String? = null
            orderedClips.forEach { raw ->
                val placed = raw.copy(startMs = cursor)
                if (firstId == null) firstId = placed.id
                current = addClipToTrack(
                    timeline = current,
                    trackType = trackType,
                    clip = placed,
                    preferredTrackId = preferredTrackId,
                    preferredAudioStem = preferredAudioStem
                )
                cursor += placed.durationMs.coerceAtLeast(100L)
            }
            return current to firstId
        }

        val targetTrack = tracks[targetIndex]
        val sortedClips = targetTrack.clips.sortedBy { it.startMs }
        val totalInsertedMs = orderedClips.sumOf { it.durationMs.coerceAtLeast(100L) }

        if (insertAtEnd || sortedClips.isEmpty()) {
            val baseStart = if (insertAtEnd) {
                sortedClips.maxOfOrNull { it.endMs } ?: 0L
            } else {
                insertAtMs.coerceAtLeast(0L)
            }
            var cursor = baseStart
            val placed = orderedClips.map { raw ->
                val c = raw.copy(startMs = cursor)
                cursor += c.durationMs.coerceAtLeast(100L)
                c
            }
            tracks[targetIndex] = targetTrack.copy(
                clips = (sortedClips + placed).sortedBy { it.startMs },
                isCollapsed = false,
                isVisible = true
            )
            return timeline.copy(tracks = normalizeSubLaneLabels(tracks)) to placed.first().id
        }

        val pos = insertAtMs.coerceAtLeast(0L)
        // Check whether playhead sits strictly inside an existing clip -> Split at playhead & insert!
        val splitTarget = sortedClips.firstOrNull { clip ->
            pos > clip.startMs + 100L && pos < clip.endMs - 100L
        }

        val nextClips: List<TimelineClip>
        val firstInsertedId: String

        if (splitTarget != null) {
            val leftDur = (pos - splitTarget.startMs).coerceAtLeast(100L)
            val rightDur = (splitTarget.endMs - pos).coerceAtLeast(100L)
            val leftClip = splitTarget.copy(durationMs = leftDur)
            val rightClip = splitTarget.copy(
                id = "clip_${UUID.randomUUID().toString().take(8)}",
                title = "${splitTarget.title} (2)",
                startMs = pos + totalInsertedMs,
                durationMs = rightDur,
                sourceTrimStartMs = splitTarget.sourceTrimStartMs + (leftDur * splitTarget.speed).roundToLong(),
                transitionIn = null
            )

            var cursor = pos
            val placed = orderedClips.map { raw ->
                val c = raw.copy(startMs = cursor)
                cursor += c.durationMs.coerceAtLeast(100L)
                c
            }
            firstInsertedId = placed.first().id

            val built = mutableListOf<TimelineClip>()
            sortedClips.forEach { clip ->
                when {
                    clip.id == splitTarget.id -> {
                        built += leftClip
                        built += placed
                        built += rightClip
                    }
                    clip.startMs >= splitTarget.endMs - 5L -> {
                        built += clip.copy(startMs = clip.startMs + totalInsertedMs)
                    }
                    else -> {
                        built += clip
                    }
                }
            }
            nextClips = built.sortedBy { it.startMs }
        } else {
            // Snap cleanly if within 100ms of a clip boundary (cut seam / start / end)
            val snapStart = sortedClips.firstOrNull { abs(it.startMs - pos) <= 100L }?.startMs
            val snapEnd = sortedClips.firstOrNull { abs(it.endMs - pos) <= 100L }?.endMs
            val effectivePos = snapStart ?: snapEnd ?: pos

            var cursor = effectivePos
            val placed = orderedClips.map { raw ->
                val c = raw.copy(startMs = cursor)
                cursor += c.durationMs.coerceAtLeast(100L)
                c
            }
            firstInsertedId = placed.first().id

            val shiftedExisting = sortedClips.map { clip ->
                if (clip.startMs >= effectivePos - 5L) {
                    clip.copy(startMs = clip.startMs + totalInsertedMs)
                } else {
                    clip
                }
            }
            nextClips = (shiftedExisting + placed).sortedBy { it.startMs }
        }

        tracks[targetIndex] = targetTrack.copy(
            clips = nextClips,
            isCollapsed = false,
            isVisible = true
        )
        return timeline.copy(tracks = normalizeSubLaneLabels(tracks)) to firstInsertedId
    }

    /**
     * Cleanly numbers sibling sub-lanes top-to-bottom (`Text 1`, `Text 2`, `Overlay 1`, `Overlay 2`),
     * or uses the clean single group name (`Text`, `Overlay`, `Video`, `Audio`) when only one lane exists.
     */
    fun normalizeSubLaneLabels(tracks: List<TimelineTrack>): List<TimelineTrack> {
        val visualTopToBottom = tracks.filter { it.type != TrackType.AUDIO }.sortedByDescending { it.zOrder }
        val audioTracks = tracks.filter { it.type == TrackType.AUDIO }

        val updatedNames = mutableMapOf<String, String>()
        listOf(TrackType.OVERLAY, TrackType.TEXT, TrackType.VIDEO).forEach { type ->
            val group = visualTopToBottom.filter { it.type == type }
            if (group.size == 1) {
                updatedNames[group.first().id] = type.defaultTitle
            } else {
                group.forEachIndexed { idx, tr ->
                    updatedNames[tr.id] = "${type.defaultTitle} ${idx + 1}"
                }
            }
        }

        // Audio lane naming respects AudioStemRole if present
        val stemGroups = audioTracks.groupBy { it.audioStemRole }
        stemGroups.forEach { (role, list) ->
            if (role != null) {
                if (list.size == 1) {
                    updatedNames[list.first().id] = role.shortLabel
                } else {
                    list.forEachIndexed { idx, tr ->
                        updatedNames[tr.id] = "${role.shortLabel} ${idx + 1}"
                    }
                }
            } else {
                if (list.size == 1) {
                    updatedNames[list.first().id] = TrackType.AUDIO.defaultTitle
                } else {
                    list.forEachIndexed { idx, tr ->
                        updatedNames[tr.id] = "${TrackType.AUDIO.defaultTitle} ${idx + 1}"
                    }
                }
            }
        }

        return tracks.map { tr ->
            updatedNames[tr.id]?.let { newName -> tr.copy(name = newName) } ?: tr
        }
    }

    /**
     * Automatically prunes empty secondary sub-lanes (e.g. `Text 2`, `Overlay 2`) after deleting a clip,
     * while always retaining at least one primary row per core track type and retaining the 4 primary Audio stem lanes
     * when present.
     */
    private fun pruneEmptyExtraSubLanes(tracks: List<TimelineTrack>): List<TimelineTrack> {
        val result = mutableListOf<TimelineTrack>()
        for (type in TrackType.entries) {
            val group = tracks.filter { it.type == type }
            if (group.size <= 1) {
                result += group
            } else if (type == TrackType.AUDIO) {
                // Keep one primary lane per AudioStemRole if present, plus any non-empty lanes; prune duplicate empty lanes
                val seenRoles = mutableSetOf<AudioStemRole?>()
                val kept = group.filter { tr ->
                    if (tr.clips.isNotEmpty()) {
                        seenRoles += tr.audioStemRole
                        true
                    } else if (tr.audioStemRole != null && seenRoles.add(tr.audioStemRole)) {
                        true
                    } else {
                        false
                    }
                }
                result += kept.ifEmpty { listOf(group.first()) }
            } else {
                val nonEmpty = group.filter { it.clips.isNotEmpty() }
                result += nonEmpty.ifEmpty { listOf(group.first()) }
            }
        }

        // Re-index visual track zOrders strictly by tier (Video < Overlay < Text)
        return normalizeSubLaneLabels(reindexVisualZOrdersByTier(result))
    }

    fun updateClip(
        timeline: ProjectTimeline,
        clipId: String,
        transform: (TimelineClip) -> TimelineClip
    ): ProjectTimeline {
        return timeline.copy(
            tracks = timeline.tracks.map { track ->
                track.copy(
                    clips = track.clips.map { clip ->
                        if (clip.id == clipId) transform(clip) else clip
                    }
                )
            }
        )
    }

    fun splitClipAtPlayhead(
        timeline: ProjectTimeline,
        clipId: String,
        playheadMs: Long
    ): Pair<ProjectTimeline, String?> {
        var secondClipId: String? = null
        val updated = timeline.copy(
            tracks = timeline.tracks.map { track ->
                val target = track.clips.firstOrNull { it.id == clipId }
                if (target != null && playheadMs > target.startMs + 250L && playheadMs < target.endMs - 250L) {
                    val leftDur = playheadMs - target.startMs
                    val rightDur = target.endMs - playheadMs
                    val leftClip = target.copy(durationMs = leftDur)
                    val newId = "clip_${UUID.randomUUID().toString().take(8)}"
                    secondClipId = newId
                    val rightClip = target.copy(
                        id = newId,
                        title = "${target.title} (2)",
                        startMs = playheadMs,
                        durationMs = rightDur,
                        sourceTrimStartMs = target.sourceTrimStartMs + (leftDur * target.speed).roundToLong()
                    )
                    track.copy(
                        clips = track.clips.flatMap { c ->
                            if (c.id == clipId) listOf(leftClip, rightClip) else listOf(c)
                        }.sortedBy { it.startMs }
                    )
                } else track
            }
        )
        return updated to secondClipId
    }

    fun deleteClip(timeline: ProjectTimeline, clipId: String): ProjectTimeline {
        val withoutClip = timeline.tracks.map { track ->
            track.copy(clips = track.clips.filterNot { it.id == clipId })
        }
        return timeline.copy(tracks = pruneEmptyExtraSubLanes(withoutClip))
    }

    fun duplicateClip(timeline: ProjectTimeline, clipId: String): Pair<ProjectTimeline, String?> {
        val ownerTrack = timeline.tracks.firstOrNull { tr -> tr.clips.any { it.id == clipId } }
            ?: return timeline to null
        val target = ownerTrack.clips.firstOrNull { it.id == clipId } ?: return timeline to null
        val newId = "clip_${UUID.randomUUID().toString().take(8)}"
        val copy = target.copy(
            id = newId,
            title = "${target.title} Copy",
            startMs = target.endMs
        )
        val updated = addClipToTrack(
            timeline = timeline,
            trackType = ownerTrack.type,
            clip = copy,
            preferredTrackId = ownerTrack.id,
            preferredAudioStem = ownerTrack.audioStemRole
        )
        return updated to newId
    }

    fun replaceClipMedia(
        timeline: ProjectTimeline,
        clipId: String,
        media: ImportedMediaResult
    ): ProjectTimeline {
        return updateClip(timeline, clipId) { clip ->
            val srcType = when {
                media.isVideo -> MediaSourceType.DEVICE_VIDEO
                media.isAudio -> MediaSourceType.DEVICE_AUDIO
                else -> MediaSourceType.DEVICE_IMAGE
            }
            clip.copy(
                title = media.displayName,
                sourceType = srcType,
                mediaPath = media.localPath,
                demoSceneId = null,
                sourceTrimStartMs = 0L,
                sourceDurationMs = media.durationMs,
                isFreezeFrame = false,
                cutout = CutoutConfig()
            )
        }
    }

    fun updateClipSpeed(timeline: ProjectTimeline, clipId: String, newSpeed: Float): ProjectTimeline {
        val clamped = newSpeed.coerceIn(0.25f, 4.0f)
        return updateClip(timeline, clipId) { clip ->
            val baseSpan = (clip.durationMs * clip.speed).coerceAtLeast(500f)
            val nextDuration = (baseSpan / clamped).roundToLong().coerceIn(400L, 60_000L)
            clip.copy(speed = clamped, durationMs = nextDuration)
        }
    }

    fun insertFreezeFrame(
        timeline: ProjectTimeline,
        clipId: String,
        playheadMs: Long,
        freezeImagePath: String
    ): Pair<ProjectTimeline, String?> {
        var freezeId: String? = null
        val updated = timeline.copy(
            tracks = timeline.tracks.map { track ->
                val target = track.clips.firstOrNull { it.id == clipId }
                if (target != null) {
                    val id = "freeze_${UUID.randomUUID().toString().take(8)}"
                    freezeId = id
                    val freezeClip = TimelineClip(
                        id = id,
                        title = "${target.title} Freeze",
                        sourceType = MediaSourceType.FREEZE_IMAGE,
                        mediaPath = freezeImagePath,
                        startMs = playheadMs.coerceAtLeast(target.startMs),
                        durationMs = 2500L,
                        sourceDurationMs = 2500L,
                        opacity = target.opacity,
                        transform = target.transform,
                        isFreezeFrame = true,
                        freezeTimeMs = playheadMs - target.startMs,
                        cutout = target.cutout
                    )
                    val placed = if (playheadMs > target.startMs + 250L && playheadMs < target.endMs - 250L) {
                        val leftDur = playheadMs - target.startMs
                        val rightDur = target.endMs - playheadMs
                        val left = target.copy(durationMs = leftDur)
                        val right = target.copy(
                            id = "clip_${UUID.randomUUID().toString().take(8)}",
                            startMs = playheadMs + freezeClip.durationMs,
                            durationMs = rightDur,
                            sourceTrimStartMs = target.sourceTrimStartMs + (leftDur * target.speed).roundToLong()
                        )
                        track.clips.flatMap { c ->
                            if (c.id == clipId) listOf(left, freezeClip, right) else listOf(c)
                        }
                    } else {
                        track.clips + freezeClip.copy(startMs = target.endMs)
                    }
                    track.copy(clips = placed.sortedBy { it.startMs })
                } else track
            }
        )
        return updated to freezeId
    }

    fun unlinkAudioFromClip(timeline: ProjectTimeline, clipId: String): Pair<ProjectTimeline, String?> {
        val sourceClip = timeline.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
            ?: return timeline to null

        if (sourceClip.sourceType != MediaSourceType.DEVICE_VIDEO && sourceClip.sourceType != MediaSourceType.DEMO_SCENE) {
            return timeline to null
        }

        val mutedTimeline = updateClip(timeline, clipId) { it.copy(isMuted = true) }
        val audioId = "audio_${UUID.randomUUID().toString().take(8)}"
        val linkedAudio = TimelineClip(
            id = audioId,
            title = "${sourceClip.title} (Audio)",
            sourceType = if (sourceClip.sourceType == MediaSourceType.DEVICE_VIDEO) {
                MediaSourceType.DEVICE_AUDIO
            } else {
                MediaSourceType.DEMO_AUDIO
            },
            mediaPath = sourceClip.mediaPath,
            startMs = sourceClip.startMs,
            durationMs = sourceClip.durationMs,
            sourceTrimStartMs = sourceClip.sourceTrimStartMs,
            sourceDurationMs = sourceClip.sourceDurationMs,
            volume = sourceClip.volume,
            speed = sourceClip.speed
        )
        return addClipToTrack(mutedTimeline, TrackType.AUDIO, linkedAudio) to audioId
    }

    fun updateClipTransform(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (ClipTransform) -> ClipTransform
    ): ProjectTimeline = updateClip(timeline, clipId) { it.copy(transform = updater(it.transform)) }

    fun updateClipCutout(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (CutoutConfig) -> CutoutConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { it.copy(cutout = updater(it.cutout)) }

    fun updateClipText(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (TextOverlayConfig) -> TextOverlayConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        val current = clip.textConfig ?: TextOverlayConfig()
        val updated = updater(current)
        clip.copy(
            title = updated.text.replace("\n", " ").take(18).ifBlank { "Text" },
            textConfig = updated
        )
    }

    fun updateClipAnimation(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.ClipAnimationConfig) -> com.example.model.ClipAnimationConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { it.copy(animation = updater(it.animation)) }

    fun updateClipFades(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.ClipFadeConfig) -> com.example.model.ClipFadeConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { it.copy(fades = updater(it.fades)) }

    fun updateClipColorGrade(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.ColorGradeConfig) -> com.example.model.ColorGradeConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { it.copy(colorGrade = updater(it.colorGrade)) }

    fun addCaptionClipsBatch(
        timeline: ProjectTimeline,
        clips: List<TimelineClip>
    ): ProjectTimeline {
        if (clips.isEmpty()) return timeline
        var current = timeline
        for (clip in clips) {
            current = addClipToTrack(current, TrackType.TEXT, clip)
        }
        return current
    }

    fun updateClipBlendMode(
        timeline: ProjectTimeline,
        clipId: String,
        blendMode: com.example.model.BlendModeOption
    ): ProjectTimeline = updateClip(timeline, clipId) { it.copy(blendMode = blendMode) }

    fun applyVideoTemplate(
        timeline: ProjectTimeline,
        preset: com.example.data.VideoTemplatePreset
    ): ProjectTimeline {
        val applied = com.example.data.VideoTemplateCatalog.applyTemplateToTimeline(timeline, preset)
        return applied.copy(tracks = normalizeSubLaneLabels(applied.tracks))
    }

    fun stripActiveTemplate(timeline: ProjectTimeline): ProjectTimeline {
        val stripped = com.example.data.VideoTemplateCatalog.stripTemplateFromTimeline(timeline)
        return stripped.copy(tracks = pruneEmptyExtraSubLanes(stripped.tracks))
    }

    // ---- Keyframe Animation, Easing Curves, Clip Lock, Beats & Sunlight Optics ----

    fun toggleKeyframeAtPlayhead(
        timeline: ProjectTimeline,
        clipId: String,
        playheadMs: Long
    ): Pair<ProjectTimeline, Boolean> {
        var added = false
        val updated = updateClip(timeline, clipId) { clip ->
            val localMs = (playheadMs - clip.startMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
            val existingNear = clip.keyframes.minByOrNull { abs(it.timestampMs - localMs) }
                ?.takeIf { abs(it.timestampMs - localMs) <= KeyframeEvaluator.SNAP_TOLERANCE_MS }

            if (existingNear != null) {
                added = false
                clip.copy(keyframes = clip.keyframes.filterNot { it.timestampMs == existingNear.timestampMs })
            } else {
                added = true
                val evaluated = KeyframeEvaluator.evaluateClipState(clip, playheadMs)
                val inheritedCurve = KeyframeEvaluator.activeCurveAt(clip, playheadMs)
                val newKf = ClipKeyframe(
                    timestampMs = localMs,
                    offsetX = evaluated.offsetX,
                    offsetY = evaluated.offsetY,
                    scale = evaluated.scale,
                    rotationDeg = evaluated.rotationDeg,
                    opacity = evaluated.opacity,
                    easingToNext = inheritedCurve
                )
                clip.copy(keyframes = (clip.keyframes + newKf).sortedBy { it.timestampMs })
            }
        }
        return updated to added
    }

    /**
     * Smart Auto-Keyframe Transform Update:
     * - If the clip has NO keyframes, updates base `clip.transform`.
     * - If the clip HAS keyframes, automatically updates the keyframe near `playheadMs`
     *   or inserts a new keyframe diamond at `playheadMs` so motion animates smoothly!
     */
    fun upsertKeyframedTransform(
        timeline: ProjectTimeline,
        clipId: String,
        playheadMs: Long,
        updater: (ClipTransform) -> ClipTransform
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        if (clip.keyframes.isEmpty()) {
            clip.copy(transform = updater(clip.transform))
        } else {
            val localMs = (playheadMs - clip.startMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
            val evaluated = KeyframeEvaluator.evaluateClipState(clip, playheadMs)
            val currentAsTransform = ClipTransform(
                scale = evaluated.scale,
                rotationDeg = evaluated.rotationDeg,
                flipH = clip.transform.flipH,
                flipV = clip.transform.flipV,
                offsetX = evaluated.offsetX,
                offsetY = evaluated.offsetY
            )
            val mutated = updater(currentAsTransform)
            val existingNear = clip.keyframes.minByOrNull { abs(it.timestampMs - localMs) }
                ?.takeIf { abs(it.timestampMs - localMs) <= KeyframeEvaluator.SNAP_TOLERANCE_MS }
            val nextKeyframes = if (existingNear != null) {
                clip.keyframes.map { kf ->
                    if (kf.timestampMs == existingNear.timestampMs) {
                        kf.copy(
                            offsetX = mutated.offsetX,
                            offsetY = mutated.offsetY,
                            scale = mutated.scale,
                            rotationDeg = mutated.rotationDeg
                        )
                    } else kf
                }
            } else {
                val inheritedCurve = KeyframeEvaluator.activeCurveAt(clip, playheadMs)
                (clip.keyframes + ClipKeyframe(
                    timestampMs = localMs,
                    offsetX = mutated.offsetX,
                    offsetY = mutated.offsetY,
                    scale = mutated.scale,
                    rotationDeg = mutated.rotationDeg,
                    opacity = evaluated.opacity,
                    easingToNext = inheritedCurve
                )).sortedBy { it.timestampMs }
            }
            clip.copy(
                transform = clip.transform.copy(flipH = mutated.flipH, flipV = mutated.flipV),
                keyframes = nextKeyframes
            )
        }
    }

    fun upsertKeyframedOpacity(
        timeline: ProjectTimeline,
        clipId: String,
        playheadMs: Long,
        newOpacity: Float
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        val clamped = newOpacity.coerceIn(0f, 1f)
        if (clip.keyframes.isEmpty()) {
            clip.copy(opacity = clamped)
        } else {
            val localMs = (playheadMs - clip.startMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
            val evaluated = KeyframeEvaluator.evaluateClipState(clip, playheadMs)
            val existingNear = clip.keyframes.minByOrNull { abs(it.timestampMs - localMs) }
                ?.takeIf { abs(it.timestampMs - localMs) <= KeyframeEvaluator.SNAP_TOLERANCE_MS }
            val nextKeyframes = if (existingNear != null) {
                clip.keyframes.map { kf ->
                    if (kf.timestampMs == existingNear.timestampMs) kf.copy(opacity = clamped) else kf
                }
            } else {
                val inheritedCurve = KeyframeEvaluator.activeCurveAt(clip, playheadMs)
                (clip.keyframes + ClipKeyframe(
                    timestampMs = localMs,
                    offsetX = evaluated.offsetX,
                    offsetY = evaluated.offsetY,
                    scale = evaluated.scale,
                    rotationDeg = evaluated.rotationDeg,
                    opacity = clamped,
                    easingToNext = inheritedCurve
                )).sortedBy { it.timestampMs }
            }
            clip.copy(opacity = clamped, keyframes = nextKeyframes)
        }
    }

    fun setKeyframeEasingCurve(
        timeline: ProjectTimeline,
        clipId: String,
        playheadMs: Long,
        curve: EasingCurveType
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        val localMs = (playheadMs - clip.startMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
        if (clip.keyframes.isEmpty()) {
            val base = ClipKeyframe(
                timestampMs = localMs,
                offsetX = clip.transform.offsetX,
                offsetY = clip.transform.offsetY,
                scale = clip.transform.scale,
                rotationDeg = clip.transform.rotationDeg,
                opacity = clip.opacity,
                easingToNext = curve
            )
            clip.copy(keyframes = listOf(base))
        } else {
            val sorted = clip.keyframes.sortedBy { it.timestampMs }
            val targetKf = sorted.lastOrNull { it.timestampMs <= localMs + KeyframeEvaluator.SNAP_TOLERANCE_MS }
                ?: sorted.first()
            clip.copy(
                keyframes = sorted.map { kf ->
                    if (kf.timestampMs == targetKf.timestampMs) kf.copy(easingToNext = curve) else kf
                }
            )
        }
    }

    fun toggleClipLock(timeline: ProjectTimeline, clipId: String): ProjectTimeline =
        updateClip(timeline, clipId) { it.copy(isLocked = !it.isLocked) }

    fun addBeatMarker(timeline: ProjectTimeline, clipId: String, playheadMs: Long): ProjectTimeline =
        updateClip(timeline, clipId) { clip ->
            val localMs = (playheadMs - clip.startMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
            if (clip.beatMarkersMs.any { abs(it - localMs) < 90L }) {
                clip
            } else {
                clip.copy(beatMarkersMs = (clip.beatMarkersMs + localMs).sorted())
            }
        }

    fun removeLastBeatMarker(timeline: ProjectTimeline, clipId: String): ProjectTimeline =
        updateClip(timeline, clipId) { clip ->
            if (clip.beatMarkersMs.isEmpty()) clip
            else clip.copy(beatMarkersMs = clip.beatMarkersMs.dropLast(1))
        }

    fun clearBeatMarkers(timeline: ProjectTimeline, clipId: String): ProjectTimeline =
        updateClip(timeline, clipId) { it.copy(beatMarkersMs = emptyList()) }

    fun updateClipLightEffect(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (LightEffectConfig) -> LightEffectConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { it.copy(lightEffect = updater(it.lightEffect)) }

    // ---- Phase H: 3D Perspective Text, Z-Depth, 3D Camera Track, Collage/Print FX & Compound Clips ----

    fun updateClipTextPerspective3D(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.Text3DPerspectiveConfig) -> com.example.model.Text3DPerspectiveConfig
    ): ProjectTimeline = updateClipText(timeline, clipId) { cfg ->
        cfg.copy(perspective3d = updater(cfg.perspective3d))
    }

    fun updateClipZDepth(
        timeline: ProjectTimeline,
        clipId: String,
        zDepth: Float
    ): ProjectTimeline = updateClip(timeline, clipId) {
        it.copy(transform = it.transform.copy(zDepth = zDepth.coerceIn(-1000f, 1000f)))
    }

    fun updateClipCollagePrint(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.CollagePrintConfig) -> com.example.model.CollagePrintConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { it.copy(collagePrint = updater(it.collagePrint)) }

    fun updateClipAnimatedFrame(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.AnimatedFrameConfig) -> com.example.model.AnimatedFrameConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        val current = clip.animatedFrame ?: com.example.model.AnimatedFrameConfig()
        clip.copy(animatedFrame = updater(current))
    }

    fun updateCamera3D(
        timeline: ProjectTimeline,
        playheadMs: Long,
        updater: (com.example.model.CameraTrackConfig) -> com.example.model.CameraTrackConfig
    ): ProjectTimeline {
        val current = timeline.camera3d
        val next = updater(current)
        if (next.keyframes.isEmpty()) {
            return timeline.copy(camera3d = next)
        }
        // If camera already has keyframes, auto-sync the nearest keyframe or add one at playheadMs
        val near = com.example.engine.Camera3DEvaluator.findKeyframeNear(next, playheadMs)
        val updatedKfs = if (near != null) {
            next.keyframes.map { kf ->
                if (kf.timestampMs == near.timestampMs) {
                    kf.copy(
                        panX = next.panX,
                        panY = next.panY,
                        zoomZ = next.zoomZ,
                        tiltDeg = next.tiltDeg,
                        dofBlur = next.dofBlur
                    )
                } else kf
            }
        } else {
            (next.keyframes + com.example.model.CameraKeyframe(
                timestampMs = playheadMs.coerceAtLeast(0L),
                panX = next.panX,
                panY = next.panY,
                zoomZ = next.zoomZ,
                tiltDeg = next.tiltDeg,
                dofBlur = next.dofBlur
            )).sortedBy { it.timestampMs }
        }
        return timeline.copy(camera3d = next.copy(keyframes = updatedKfs))
    }

    fun toggleCamera3DKeyframe(
        timeline: ProjectTimeline,
        playheadMs: Long
    ): Pair<ProjectTimeline, Boolean> {
        val cam = timeline.camera3d
        val near = com.example.engine.Camera3DEvaluator.findKeyframeNear(cam, playheadMs)
        return if (near != null) {
            timeline.copy(camera3d = cam.copy(keyframes = cam.keyframes.filterNot { it.timestampMs == near.timestampMs })) to false
        } else {
            val eval = com.example.engine.Camera3DEvaluator.evaluateCamera(cam, playheadMs)
            val newKf = com.example.model.CameraKeyframe(
                timestampMs = playheadMs.coerceAtLeast(0L),
                panX = eval.panX,
                panY = eval.panY,
                zoomZ = eval.zoomZ,
                tiltDeg = eval.tiltDeg,
                dofBlur = eval.dofBlur
            )
            timeline.copy(
                camera3d = cam.copy(
                    enabled = true,
                    keyframes = (cam.keyframes + newKf).sortedBy { it.timestampMs }
                )
            ) to true
        }
    }

    fun setCamera3DEnabled(timeline: ProjectTimeline, enabled: Boolean): ProjectTimeline =
        timeline.copy(camera3d = timeline.camera3d.copy(enabled = enabled))

    /**
     * Groups 2+ selected clips across tracks into a single nested Compound Clip (`Pre-Comp`)
     * so they can be trimmed, moved, keyframed, and animated as one unified block.
     */
    fun createCompoundClip(
        timeline: ProjectTimeline,
        clipIds: Set<String>
    ): Pair<ProjectTimeline, String?> {
        if (clipIds.size < 2) return timeline to null
        val matchedPairs = timeline.tracks.flatMap { tr ->
            tr.clips.filter { it.id in clipIds && tr.type != TrackType.AUDIO }.map { tr to it }
        }
        if (matchedPairs.size < 2) return timeline to null

        val minStart = matchedPairs.minOf { it.second.startMs }
        val maxEnd = matchedPairs.maxOf { it.second.endMs }
        val compDur = (maxEnd - minStart).coerceAtLeast(1000L)

        // Build nested tracks with local timestamps relative to minStart
        val nestedTracks = matchedPairs
            .groupBy { it.first.id }
            .values
            .map { group ->
                val srcTrack = group.first().first
                srcTrack.copy(
                    clips = group.map { (_, clip) ->
                        clip.copy(startMs = (clip.startMs - minStart).coerceAtLeast(0L))
                    }.sortedBy { it.startMs }
                )
            }
            .sortedBy { it.zOrder }

        val compoundId = "comp_${UUID.randomUUID().toString().take(8)}"
        val compoundClip = TimelineClip(
            id = compoundId,
            title = "Compound (${matchedPairs.size} layers)",
            sourceType = MediaSourceType.COMPOUND_CLIP,
            startMs = minStart,
            durationMs = compDur,
            sourceDurationMs = compDur,
            compoundData = com.example.model.CompoundClipData(
                nestedTracks = nestedTracks,
                layerCount = matchedPairs.size
            )
        )

        val strippedTracks = timeline.tracks.map { tr ->
            tr.copy(clips = tr.clips.filterNot { it.id in clipIds && tr.type != TrackType.AUDIO })
        }
        val cleaned = timeline.copy(tracks = pruneEmptyExtraSubLanes(strippedTracks))
        val added = addClipToTrack(cleaned, TrackType.OVERLAY, compoundClip)
        return added to compoundId
    }

    /**
     * Ungroups a Compound Clip back onto the main timeline tracks at its current start offset.
     */
    fun ungroupCompoundClip(timeline: ProjectTimeline, compoundClipId: String): ProjectTimeline {
        val compClip = timeline.tracks.flatMap { it.clips }.firstOrNull { it.id == compoundClipId }
            ?: return timeline
        val nested = compClip.compoundData?.nestedTracks ?: return timeline
        var current = deleteClip(timeline, compoundClipId)
        for (tr in nested.sortedBy { it.zOrder }) {
            for (child in tr.clips) {
                val restored = child.copy(startMs = (compClip.startMs + child.startMs).coerceAtLeast(0L))
                current = addClipToTrack(current, tr.type, restored)
            }
        }
        return current
    }

    /**
     * Replaces a compound clip's nested tracks after the user edits inside the Pre-Comp breadcrumb view.
     */
    fun updateCompoundNestedTracks(
        timeline: ProjectTimeline,
        compoundClipId: String,
        updatedNestedTracks: List<TimelineTrack>
    ): ProjectTimeline = updateClip(timeline, compoundClipId) { clip ->
        val count = updatedNestedTracks.sumOf { it.clips.size }
        val nestedDur = updatedNestedTracks.flatMap { it.clips }.maxOfOrNull { it.endMs }
            ?.coerceAtLeast(1000L) ?: clip.durationMs
        clip.copy(
            title = "Compound ($count layers)",
            durationMs = nestedDur,
            sourceDurationMs = nestedDur,
            compoundData = com.example.model.CompoundClipData(
                nestedTracks = updatedNestedTracks,
                layerCount = count
            )
        )
    }

    /**
     * Live trim for VN-style yellow end-cap grip handles:
     * - [trimLeft]: adjusts `startMs`, `sourceTrimStartMs`, and `durationMs` while keeping `endMs` anchored.
     * - [!trimLeft]: adjusts `durationMs` from the right edge (clamped to >= 400ms and source media duration when applicable).
     */
    fun trimClipEdge(
        timeline: ProjectTimeline,
        clipId: String,
        trimLeft: Boolean,
        deltaMs: Long
    ): ProjectTimeline {
        if (deltaMs == 0L) return timeline
        val minDur = 400L
        return updateClip(timeline, clipId) { clip ->
            if (clip.isLocked) return@updateClip clip
            val isBoundedMedia = clip.sourceType == MediaSourceType.DEVICE_VIDEO ||
                clip.sourceType == MediaSourceType.DEVICE_AUDIO
            val maxSourceTimelineDur = if (isBoundedMedia && clip.sourceDurationMs > 0L) {
                ((clip.sourceDurationMs - clip.sourceTrimStartMs).coerceAtLeast(minDur) / clip.speed.coerceAtLeast(0.25f))
                    .roundToLong()
                    .coerceAtLeast(minDur)
            } else {
                120_000L
            }

            if (trimLeft) {
                val maxShiftRight = (clip.durationMs - minDur).coerceAtLeast(0L)
                val maxShiftLeft = if (isBoundedMedia) {
                    minOf(
                        clip.startMs,
                        (clip.sourceTrimStartMs / clip.speed.coerceAtLeast(0.25f)).roundToLong()
                    )
                } else {
                    clip.startMs
                }
                val clampedDelta = deltaMs.coerceIn(-maxShiftLeft, maxShiftRight)
                val nextStart = (clip.startMs + clampedDelta).coerceAtLeast(0L)
                val nextDur = (clip.durationMs - clampedDelta).coerceAtLeast(minDur)
                val nextSourceTrim = (clip.sourceTrimStartMs + (clampedDelta * clip.speed).roundToLong())
                    .coerceIn(0L, (clip.sourceDurationMs - 200L).coerceAtLeast(0L))
                clip.copy(
                    startMs = nextStart,
                    durationMs = nextDur,
                    sourceTrimStartMs = nextSourceTrim
                )
            } else {
                val nextDur = (clip.durationMs + deltaMs).coerceIn(minDur, maxSourceTimelineDur)
                clip.copy(durationMs = nextDur)
            }
        }
    }

    fun toggleClipReverse(timeline: ProjectTimeline, clipId: String): ProjectTimeline =
        updateClip(timeline, clipId) { it.copy(isReversed = !it.isReversed) }

    fun updateClipCrop(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.ClipCropConfig) -> com.example.model.ClipCropConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        val next = updater(clip.crop)
        clip.copy(
            crop = next.copy(
                left = next.left.coerceIn(0f, 0.40f),
                top = next.top.coerceIn(0f, 0.40f),
                right = next.right.coerceIn(0f, 0.40f),
                bottom = next.bottom.coerceIn(0f, 0.40f)
            )
        )
    }

    fun updateClipMask(
        timeline: ProjectTimeline,
        clipId: String,
        maskShape: com.example.model.ClipMaskShape
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        val defaultCfg = when (maskShape) {
            com.example.model.ClipMaskShape.CIRCLE,
            com.example.model.ClipMaskShape.HEART,
            com.example.model.ClipMaskShape.STAR -> com.example.model.ClipMaskConfig(widthFraction = 0.64f, heightFraction = 0.42f)
            com.example.model.ClipMaskShape.FILMSTRIP -> com.example.model.ClipMaskConfig(widthFraction = 0.94f, heightFraction = 0.36f)
            com.example.model.ClipMaskShape.SPLIT_HORIZONTAL -> com.example.model.ClipMaskConfig(widthFraction = 0.98f, heightFraction = 0.62f)
            com.example.model.ClipMaskShape.ROUNDED_RECT -> com.example.model.ClipMaskConfig(widthFraction = 0.72f, heightFraction = 0.50f)
            com.example.model.ClipMaskShape.NONE -> clip.maskConfig
        }
        clip.copy(maskShape = maskShape, maskConfig = defaultCfg)
    }

    fun updateClipMaskConfig(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.ClipMaskConfig) -> com.example.model.ClipMaskConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        clip.copy(maskConfig = updater(clip.maskConfig))
    }

    fun updateClipSvgElement(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.VideoSvgElementConfig) -> com.example.model.VideoSvgElementConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        val cur = clip.svgElement ?: com.example.model.VideoSvgElementConfig()
        clip.copy(svgElement = updater(cur))
    }

    private const val AUTO_BG_FRAME_SCALE = 0.86f

    private fun applyAutoBackgroundFraming(
        clip: TimelineClip,
        bgType: com.example.model.CanvasBackgroundType
    ): TimelineClip {
        val isVisualMedia = clip.sourceType == MediaSourceType.DEVICE_VIDEO ||
            clip.sourceType == MediaSourceType.DEVICE_IMAGE ||
            clip.sourceType == MediaSourceType.FREEZE_IMAGE ||
            clip.sourceType == MediaSourceType.DEMO_SCENE
        if (!isVisualMedia) return clip

        val t = clip.transform
        return if (bgType != com.example.model.CanvasBackgroundType.NONE) {
            if (t.scale >= 0.99f && kotlin.math.abs(t.offsetX) < 0.01f && kotlin.math.abs(t.offsetY) < 0.01f) {
                clip.copy(transform = t.copy(scale = AUTO_BG_FRAME_SCALE))
            } else clip
        } else {
            if (kotlin.math.abs(t.scale - AUTO_BG_FRAME_SCALE) < 0.008f &&
                kotlin.math.abs(t.offsetX) < 0.01f &&
                kotlin.math.abs(t.offsetY) < 0.01f
            ) {
                clip.copy(transform = t.copy(scale = 1.0f))
            } else clip
        }
    }

    fun updateCanvasBackground(
        timeline: ProjectTimeline,
        selectedClipId: String?,
        applyToAll: Boolean,
        updater: (com.example.model.CanvasBackgroundConfig) -> com.example.model.CanvasBackgroundConfig
    ): ProjectTimeline {
        val targetClip = selectedClipId?.let { id ->
            timeline.tracks.flatMap { it.clips }.firstOrNull { it.id == id }
        }
        val baseBg = if (!applyToAll && targetClip != null && targetClip.background.type != com.example.model.CanvasBackgroundType.NONE) {
            targetClip.background
        } else {
            timeline.canvasBackground
        }
        val nextBg = updater(baseBg)
        return if (applyToAll || selectedClipId == null) {
            timeline.copy(
                canvasBackground = nextBg,
                applyBackgroundToAll = applyToAll,
                tracks = timeline.tracks.map { tr ->
                    if (tr.type == TrackType.VIDEO) {
                        tr.copy(clips = tr.clips.map { clip ->
                            applyAutoBackgroundFraming(clip.copy(background = nextBg), nextBg.type)
                        })
                    } else tr
                }
            )
        } else {
            updateClip(timeline.copy(applyBackgroundToAll = false), selectedClipId) { clip ->
                applyAutoBackgroundFraming(clip.copy(background = nextBg), nextBg.type)
            }
        }
    }

    /**
     * Press-and-hold clip drag-and-drop mover:
     * - Updates [clipId] startMs smoothly in time.
     * - Supports vertical lane moves across compatible lanes AND cross-type visual Z-order positioning
     *   (e.g., moving a Text clip above or below an Overlay lane).
     * - Automatically spawns a new sub-lane whenever a drop would collide with an existing clip's
     *   time range, then prunes any redundant empty extra sub-lanes.
     */
    fun moveClip(
        timeline: ProjectTimeline,
        clipId: String,
        newStartMs: Long,
        targetDisplayRowIndex: Int? = null
    ): ProjectTimeline {
        val visualTopToBottom = timeline.tracks
            .filter { it.type != TrackType.AUDIO }
            .sortedByDescending { it.zOrder }
            .toMutableList()
        val audioTracks = timeline.tracks
            .filter { it.type == TrackType.AUDIO }
            .toMutableList()

        val sourceVisualIdx = visualTopToBottom.indexOfFirst { tr -> tr.clips.any { it.id == clipId } }
        val sourceAudioIdx = if (sourceVisualIdx == -1) {
            audioTracks.indexOfFirst { tr -> tr.clips.any { it.id == clipId } }
        } else -1

        if (sourceVisualIdx == -1 && sourceAudioIdx == -1) return timeline

        val isAudio = sourceAudioIdx >= 0
        val sourceTrack = if (isAudio) audioTracks[sourceAudioIdx] else visualTopToBottom[sourceVisualIdx]
        val clip = sourceTrack.clips.firstOrNull { it.id == clipId } ?: return timeline
        if (clip.isLocked) return timeline

        val clampedStart = newStartMs.coerceAtLeast(0L)
        val movedClip = clip.copy(startMs = clampedStart)

        if (isAudio) {
            val remainingClips = sourceTrack.clips.filterNot { it.id == clipId }
            audioTracks[sourceAudioIdx] = sourceTrack.copy(clips = remainingClips)

            val desiredAudioIdx = if (targetDisplayRowIndex != null) {
                (targetDisplayRowIndex - visualTopToBottom.size).coerceIn(0, audioTracks.lastIndex)
            } else {
                sourceAudioIdx
            }
            val destTrack = audioTracks[desiredAudioIdx]
            if (destTrack.clips.none { clipsOverlap(it, movedClip) }) {
                audioTracks[desiredAudioIdx] = destTrack.copy(
                    clips = (destTrack.clips + movedClip).sortedBy { it.startMs },
                    isCollapsed = false
                )
            } else {
                // Occupied slot -> auto-create a new Audio sub-lane directly below target
                val nextZ = (timeline.tracks.maxOfOrNull { it.zOrder } ?: 0) + 1
                val newSubLane = TimelineTrack(
                    id = "track_audio_${UUID.randomUUID().toString().take(6)}",
                    type = TrackType.AUDIO,
                    name = destTrack.audioStemRole?.shortLabel ?: TrackType.AUDIO.defaultTitle,
                    zOrder = nextZ,
                    audioStemRole = destTrack.audioStemRole,
                    trackVolume = 1.0f,
                    clips = listOf(movedClip)
                )
                audioTracks.add((desiredAudioIdx + 1).coerceAtMost(audioTracks.size), newSubLane)
            }

            return timeline.copy(tracks = pruneEmptyExtraSubLanes(visualTopToBottom + audioTracks))
        } else {
            val remainingClips = sourceTrack.clips.filterNot { it.id == clipId }
            visualTopToBottom[sourceVisualIdx] = sourceTrack.copy(clips = remainingClips)

            val desiredVisualIdx = targetDisplayRowIndex?.coerceIn(0, visualTopToBottom.lastIndex) ?: sourceVisualIdx
            val targetTrack = visualTopToBottom[desiredVisualIdx]

            when {
                desiredVisualIdx == sourceVisualIdx -> {
                    val updatedSource = visualTopToBottom[sourceVisualIdx]
                    if (updatedSource.clips.none { clipsOverlap(it, movedClip) }) {
                        visualTopToBottom[sourceVisualIdx] = updatedSource.copy(
                            clips = (updatedSource.clips + movedClip).sortedBy { it.startMs },
                            isCollapsed = false,
                            isVisible = true
                        )
                    } else {
                        // Slid horizontally into an occupied slot on same lane -> auto-create sub-lane above
                        val newSubLane = TimelineTrack(
                            id = "track_${sourceTrack.type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
                            type = sourceTrack.type,
                            name = sourceTrack.type.defaultTitle,
                            zOrder = 0,
                            isVisible = true,
                            clips = listOf(movedClip)
                        )
                        visualTopToBottom.add(sourceVisualIdx, newSubLane)
                    }
                }
                targetTrack.type == sourceTrack.type -> {
                    if (targetTrack.clips.none { clipsOverlap(it, movedClip) }) {
                        visualTopToBottom[desiredVisualIdx] = targetTrack.copy(
                            clips = (targetTrack.clips + movedClip).sortedBy { it.startMs },
                            isCollapsed = false,
                            isVisible = true
                        )
                    } else {
                        // Occupied compatible lane -> auto-create new sub-lane adjacent to target
                        val insertIdx = if (desiredVisualIdx < sourceVisualIdx) desiredVisualIdx else desiredVisualIdx + 1
                        val newSubLane = TimelineTrack(
                            id = "track_${sourceTrack.type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
                            type = sourceTrack.type,
                            name = sourceTrack.type.defaultTitle,
                            zOrder = 0,
                            isVisible = true,
                            clips = listOf(movedClip)
                        )
                        visualTopToBottom.add(insertIdx.coerceIn(0, visualTopToBottom.size), newSubLane)
                    }
                }
                else -> {
                    // Cross-type vertical drag (e.g. moving a Text clip above or below an Overlay lane for Z-order)
                    if (remainingClips.isEmpty()) {
                        // Reuse the now-empty source lane and reposition it cleanly in visual Z-order
                        val movedLane = visualTopToBottom.removeAt(sourceVisualIdx).copy(
                            clips = listOf(movedClip),
                            isCollapsed = false,
                            isVisible = true
                        )
                        val clampedInsert = desiredVisualIdx.coerceIn(0, visualTopToBottom.size)
                        visualTopToBottom.add(clampedInsert, movedLane)
                    } else {
                        // Spawn a dedicated sub-lane of sourceTrack.type at desiredVisualIdx
                        val insertIdx = if (desiredVisualIdx < sourceVisualIdx) desiredVisualIdx else desiredVisualIdx + 1
                        val newSubLane = TimelineTrack(
                            id = "track_${sourceTrack.type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
                            type = sourceTrack.type,
                            name = sourceTrack.type.defaultTitle,
                            zOrder = 0,
                            isVisible = true,
                            clips = listOf(movedClip)
                        )
                        visualTopToBottom.add(insertIdx.coerceIn(0, visualTopToBottom.size), newSubLane)
                    }
                }
            }

            // Re-assign strict tier visual Z-orders (Video < Overlay < Text) before pruning
            return timeline.copy(tracks = pruneEmptyExtraSubLanes(reindexVisualZOrdersByTier(visualTopToBottom + audioTracks)))
        }
    }

    fun updateClipMagnifier(
        timeline: ProjectTimeline,
        clipId: String,
        updater: (com.example.model.MagnifierConfig) -> com.example.model.MagnifierConfig
    ): ProjectTimeline = updateClip(timeline, clipId) { clip ->
        val current = clip.magnifier ?: com.example.model.MagnifierConfig()
        val next = updater(current)
        val clamped = next.copy(
            zoomFactor = next.zoomFactor.coerceIn(1.2f, 4.0f),
            lensSizeFraction = next.lensSizeFraction.coerceIn(0.16f, 0.54f),
            frame = next.frame?.copy(shape = next.lensShape.toFrameShape())
        )
        clip.copy(magnifier = clamped)
    }

    fun setClipTransition(
        timeline: ProjectTimeline,
        incomingClipId: String,
        config: com.example.model.ClipTransitionConfig
    ): ProjectTimeline = updateClip(timeline, incomingClipId) { clip ->
        val next = if (!config.isActive) {
            null
        } else {
            config.copy(durationMs = config.durationMs.coerceIn(300L, 1760L))
        }
        clip.copy(transitionIn = next)
    }

    fun applyTransitionToAllMainVideoCuts(
        timeline: ProjectTimeline,
        config: com.example.model.ClipTransitionConfig
    ): ProjectTimeline {
        val nextTransition = if (!config.isActive) {
            null
        } else {
            config.copy(durationMs = config.durationMs.coerceIn(300L, 1760L))
        }
        return timeline.copy(
            tracks = timeline.tracks.map { track ->
                if (track.type != TrackType.VIDEO) {
                    track
                } else {
                    val sorted = track.clips.sortedBy { it.startMs }
                    val updated = sorted.mapIndexed { idx, clip ->
                        if (idx > 0 && abs(clip.startMs - sorted[idx - 1].endMs) <= 180L) {
                            clip.copy(transitionIn = nextTransition)
                        } else {
                            clip
                        }
                    }
                    track.copy(clips = updated)
                }
            }
        )
    }

    sealed interface BreakActionResult {
        data class Added(val timeline: ProjectTimeline, val marker: com.example.model.BreakMarker) : BreakActionResult
        data class Removed(val timeline: ProjectTimeline, val removedId: String) : BreakActionResult
        data object NotOnSeam : BreakActionResult
    }

    fun toggleOrAddBreakMarkerAtSeam(
        timeline: ProjectTimeline,
        timeMs: Long,
        toleranceMs: Long = 220L
    ): BreakActionResult {
        val seamMs = timeline.findNearestMainTrackSeam(timeMs, toleranceMs)
            ?: return BreakActionResult.NotOnSeam
        val existingOnSeam = timeline.breakMarkers.firstOrNull { abs(it.timeMs - seamMs) <= 100L }
        if (existingOnSeam != null) {
            return BreakActionResult.Removed(
                timeline = timeline.copy(breakMarkers = timeline.breakMarkers.filterNot { it.id == existingOnSeam.id }),
                removedId = existingOnSeam.id
            )
        }
        val marker = com.example.model.BreakMarker(
            id = "brk_${UUID.randomUUID().toString().take(8)}",
            timeMs = seamMs
        )
        val nextMarkers = (timeline.breakMarkers + marker).sortedBy { it.timeMs }
        return BreakActionResult.Added(
            timeline = timeline.copy(breakMarkers = nextMarkers),
            marker = marker
        )
    }

    fun moveBreakMarker(timeline: ProjectTimeline, markerId: String, newTimeMs: Long): ProjectTimeline {
        val seams = timeline.mainTrackSeamTimesMs()
        if (seams.isEmpty()) return timeline
        val snappedSeam = seams.minByOrNull { abs(it - newTimeMs) } ?: return timeline
        val occupiedByOther = timeline.breakMarkers.any {
            it.id != markerId && abs(it.timeMs - snappedSeam) <= 100L
        }
        if (occupiedByOther) return timeline
        val updated = timeline.breakMarkers.map { m ->
            if (m.id == markerId) m.copy(timeMs = snappedSeam) else m
        }.sortedBy { it.timeMs }
        return timeline.copy(breakMarkers = updated)
    }

    fun deleteBreakMarker(timeline: ProjectTimeline, markerId: String): ProjectTimeline =
        timeline.copy(breakMarkers = timeline.breakMarkers.filterNot { it.id == markerId })

    fun clearAllBreakMarkers(timeline: ProjectTimeline): ProjectTimeline =
        timeline.copy(breakMarkers = emptyList())

    /**
     * Reorders clips strictly on the Main Video Track according to [orderedClipIds]
     * and recalculates contiguous startMs timestamps seamlessly so there are zero
     * overlaps or dead gaps between main-track elements.
     */
    fun reorderMainVideoTrackClips(
        timeline: ProjectTimeline,
        orderedClipIds: List<String>
    ): ProjectTimeline {
        if (orderedClipIds.isEmpty()) return timeline
        val mainVideoTrackIdx = timeline.tracks.indexOfFirst { it.type == TrackType.VIDEO }
        if (mainVideoTrackIdx == -1) return timeline
        val mainTrack = timeline.tracks[mainVideoTrackIdx]
        if (mainTrack.clips.size <= 1) return timeline

        val byId = mainTrack.clips.associateBy { it.id }
        val reordered = mutableListOf<TimelineClip>()
        orderedClipIds.forEach { id ->
            byId[id]?.let { reordered.add(it) }
        }
        // Preserve any clips not explicitly listed in their original relative order
        mainTrack.clips.forEach { clip ->
            if (clip.id !in orderedClipIds) reordered.add(clip)
        }

        var cursorMs = 0L
        val repacked = reordered.map { clip ->
            val positioned = clip.copy(startMs = cursorMs)
            cursorMs += clip.durationMs.coerceAtLeast(100L)
            positioned
        }

        val updatedTracks = timeline.tracks.toMutableList().apply {
            this[mainVideoTrackIdx] = mainTrack.copy(clips = repacked)
        }
        // Keep break markers clamped safely to the new total timeline duration
        val maxDur = repacked.sumOf { it.durationMs.coerceAtLeast(100L) }
        val validSeams = buildSet {
            var s = 0L
            repacked.dropLast(1).forEach { c ->
                s += c.durationMs.coerceAtLeast(100L)
                add(s)
            }
        }
        val filteredBreaks = timeline.breakMarkers.filter { marker ->
            marker.timeMs in 0L..maxDur && validSeams.any { abs(it - marker.timeMs) <= 100L }
        }
        return timeline.copy(tracks = updatedTracks, breakMarkers = filteredBreaks)
    }
}
