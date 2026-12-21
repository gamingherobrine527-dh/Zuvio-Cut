package com.example.engine

import android.util.LruCache
import com.example.model.TimelineClip
import com.example.model.TimelineTrack
import com.example.model.TrackType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.Collections
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Deterministic audio-peak beat analyzer for **TriggerWave**.
 *
 * Uses the project's existing [AudioWaveformExtractor] PCM peak arrays so live playback,
 * manual scrubbing, and offline MP4 export all trigger identical beat pulses on the exact
 * same frame. Falls back gracefully to a smooth 120 BPM preview pulse when no Audio Track
 * clip overlaps the playhead.
 */
object AudioBeatAnalyzer {

    data class BeatSample(
        val energy: Float,
        val isAudioSynced: Boolean
    )

    private val peakCache = object : LruCache<String, FloatArray>(40) {}
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun clear() {
        synchronized(peakCache) { peakCache.evictAll() }
        inFlightKeys.clear()
    }

    /**
     * Smooth 120 BPM preview pulse (500ms beat period) with punchy kick-like attack & decay.
     */
    fun evaluateDefault120Bpm(playheadMs: Long): Float {
        val beatPhase = ((playheadMs.coerceAtLeast(0L) % 500L) / 500.0)
        val env = exp(-beatPhase * 5.2).toFloat()
        return env.coerceIn(0f, 1f)
    }

    fun hasAnyAudioClip(tracks: List<TimelineTrack>): Boolean =
        tracks.any { it.type == TrackType.AUDIO && it.isVisible && it.clips.isNotEmpty() }

    /**
     * Evaluates instantaneous normalized beat energy [0f..1f] across all unmuted Audio Track clips
     * overlapping [playheadMs].
     */
    fun sampleBeatEnergy(
        tracks: List<TimelineTrack>,
        playheadMs: Long,
        isExport: Boolean,
        onPeaksReady: (() -> Unit)? = null
    ): BeatSample {
        val activeAudioClips = tracks
            .asSequence()
            .filter { it.type == TrackType.AUDIO && it.isVisible }
            .flatMap { it.clips.asSequence() }
            .filter { !it.isMuted && playheadMs >= it.startMs && playheadMs < it.endMs }
            .toList()

        if (activeAudioClips.isEmpty()) {
            return BeatSample(
                energy = evaluateDefault120Bpm(playheadMs),
                isAudioSynced = false
            )
        }

        var maxTransient = 0f
        var anyLoaded = false

        for (clip in activeAudioClips) {
            val peaks = resolvePeaks(clip, isExport, onPeaksReady) ?: continue
            if (peaks.isEmpty()) continue
            anyLoaded = true

            val dur = clip.durationMs.coerceAtLeast(1L).toFloat()
            val rel = ((playheadMs - clip.startMs).coerceIn(0L, clip.durationMs)).toFloat() / dur
            val idx = (rel * peaks.lastIndex).roundToInt().coerceIn(0, peaks.lastIndex)

            val current = peaks[idx]
            // Compute short local average around current sample so drum hits / peaks stand out
            var sum = 0f
            var count = 0
            val winStart = (idx - 6).coerceAtLeast(0)
            val winEnd = (idx + 2).coerceAtMost(peaks.lastIndex)
            for (i in winStart..winEnd) {
                sum += peaks[i]
                count++
            }
            val avg = if (count > 0) sum / count else current
            val onsetBoost = ((current - avg * 0.72f) * 2.2f).coerceAtLeast(0f)
            val combined = (current * 0.65f + onsetBoost * 0.85f).pow(1.05f).coerceIn(0f, 1f)
            if (combined > maxTransient) maxTransient = combined
        }

        return if (anyLoaded) {
            BeatSample(energy = max(0.06f, maxTransient).coerceIn(0f, 1f), isAudioSynced = true)
        } else {
            // Transient fallback only while the background PCM decode completes for the first frame
            BeatSample(energy = evaluateDefault120Bpm(playheadMs), isAudioSynced = false)
        }
    }

    private fun clipCacheKey(clip: TimelineClip): String =
        "${clip.id}_${clip.mediaPath.orEmpty()}_${clip.sourceTrimStartMs}_${clip.durationMs}_${clip.proceduralSfx?.name.orEmpty()}_${clip.demoAudioStem?.name.orEmpty()}"

    private fun resolvePeaks(
        clip: TimelineClip,
        isExport: Boolean,
        onPeaksReady: (() -> Unit)?
    ): FloatArray? {
        val key = clipCacheKey(clip)
        synchronized(peakCache) { peakCache.get(key) }?.let { return it }

        if (isExport) {
            return runCatching {
                runBlocking { AudioWaveformExtractor.getWaveformPeaks(clip) }.also { arr ->
                    synchronized(peakCache) { peakCache.put(key, arr) }
                }
            }.getOrNull()
        }

        if (inFlightKeys.add(key)) {
            scope.launch {
                try {
                    val arr = AudioWaveformExtractor.getWaveformPeaks(clip)
                    synchronized(peakCache) { peakCache.put(key, arr) }
                    onPeaksReady?.invoke()
                } catch (_: Throwable) {
                    // Ignore transient failure
                } finally {
                    inFlightKeys.remove(key)
                }
            }
        }
        return null
    }
}
