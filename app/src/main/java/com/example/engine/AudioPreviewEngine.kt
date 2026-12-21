package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.PlaybackParams
import com.example.model.AudioStemRole
import com.example.model.MediaSourceType
import com.example.model.ProjectTimeline
import com.example.model.TimelineClip
import com.example.model.TimelineTrack
import com.example.model.TrackType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synchronized multi-stem real-time preview audio engine supporting concurrent stacked device audio/video
 * tracks (via per-clip MediaPlayers) and built-in studio stem synths (Vocals, Beats, Bass/808s, SFX),
 * honoring per-track Solo, Mute, 0%–200% track volume, per-clip volume/mute, speed, and audio fades.
 */
class AudioPreviewEngine(private val scope: CoroutineScope) {

    private var demoSynthJob: Job? = null
    private val mediaPlayers = mutableMapOf<String, MediaPlayer>()

    private data class ActiveDemoVoice(
        val stem: AudioStemRole,
        val proceduralSfx: com.example.model.ProceduralSfxType?,
        val clipStartMs: Long,
        val clipDurationMs: Long,
        val effectiveVolume: Float,
        val speed: Float
    )

    @Volatile
    private var activeDemoVoices: List<ActiveDemoVoice> = emptyList()

    fun syncPlayback(
        isPlaying: Boolean,
        timeline: ProjectTimeline,
        playheadMs: Long
    ) {
        if (!isPlaying) {
            stopAll()
            return
        }

        val anyAudioSolo = timeline.tracks.any { it.type == TrackType.AUDIO && it.isSolo }

        // Gather audible (track, clip) pairs honoring Mute, Solo, and Track Volume (0%..200%)
        val audiblePairs = timeline.tracks
            .filter { track ->
                !track.isMuted &&
                    track.trackVolume > 0.01f &&
                    (!anyAudioSolo || track.type != TrackType.AUDIO || track.isSolo)
            }
            .flatMap { track ->
                track.clips.map { clip -> track to clip }
            }
            .filter { (_, clip) ->
                !clip.isMuted &&
                    clip.volume > 0.01f &&
                    playheadMs in clip.startMs..clip.endMs &&
                    (clip.sourceType == MediaSourceType.DEVICE_AUDIO ||
                        clip.sourceType == MediaSourceType.DEVICE_VIDEO ||
                        clip.sourceType == MediaSourceType.DEMO_AUDIO)
            }

        // 1. Concurrent device audio/video players for stacked sub-lanes
        val activeDevicePairs = audiblePairs.filter { (_, clip) ->
            (clip.sourceType == MediaSourceType.DEVICE_AUDIO || clip.sourceType == MediaSourceType.DEVICE_VIDEO) &&
                !clip.mediaPath.isNullOrBlank()
        }
        val activeDeviceIds = activeDevicePairs.map { it.second.id }.toSet()

        // Release players no longer active
        val toRelease = mediaPlayers.keys.filter { it !in activeDeviceIds }
        toRelease.forEach { id ->
            runCatching {
                mediaPlayers.remove(id)?.apply {
                    stop()
                    release()
                }
            }
        }

        activeDevicePairs.forEach { (track, clip) ->
            startOrUpdateMediaPlayer(track, clip, playheadMs)
        }

        // 2. Multi-stem studio synth voices (Vocals / Beats / Bass 808 / SFX + Feature Tour Procedural SFX)
        val demoVoices = audiblePairs
            .filter { (_, clip) -> clip.sourceType == MediaSourceType.DEMO_AUDIO }
            .map { (track, clip) ->
                val fadeGain = VisualEffectsEngine.computeAudioFadeGain(clip, playheadMs)
                val effVol = (clip.volume * track.trackVolume * fadeGain).coerceIn(0f, 2f)
                ActiveDemoVoice(
                    stem = clip.demoAudioStem ?: track.audioStemRole ?: AudioStemRole.BEATS,
                    proceduralSfx = clip.proceduralSfx,
                    clipStartMs = clip.startMs,
                    clipDurationMs = clip.durationMs.coerceAtLeast(300L),
                    effectiveVolume = effVol,
                    speed = clip.speed.coerceIn(0.25f, 4f)
                )
            }

        activeDemoVoices = demoVoices
        if (demoVoices.isNotEmpty()) {
            ensureDemoMixerRunning(playheadMs)
        } else {
            stopDemoMixer()
        }
    }

    private fun startOrUpdateMediaPlayer(track: TimelineTrack, clip: TimelineClip, playheadMs: Long) {
        val path = clip.mediaPath ?: return
        val fadeGain = VisualEffectsEngine.computeAudioFadeGain(clip, playheadMs)
        val effectiveVol = (clip.volume * track.trackVolume * fadeGain).coerceIn(0f, 1f)
        val existing = mediaPlayers[clip.id]
        if (existing != null) {
            runCatching {
                existing.setVolume(effectiveVol, effectiveVol)
                val params = PlaybackParams().setSpeed(clip.speed.coerceIn(0.25f, 4f))
                existing.playbackParams = params
                if (!existing.isPlaying) existing.start()
            }
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                prepare()
                val seekPos = (clip.sourceTrimStartMs + ((playheadMs - clip.startMs) * clip.speed).toLong())
                    .toInt().coerceIn(0, (duration - 50).coerceAtLeast(0))
                seekTo(seekPos)
                setVolume(effectiveVol, effectiveVol)
                playbackParams = PlaybackParams().setSpeed(clip.speed.coerceIn(0.25f, 4f))
                start()
            }
            mediaPlayers[clip.id] = mp
        }
    }

    private fun ensureDemoMixerRunning(playheadMs: Long) {
        if (demoSynthJob?.isActive == true) return

        demoSynthJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            val chunkSamples = 1024
            val buffer = ShortArray(chunkSamples)
            var sampleCursor = ((playheadMs / 1000.0) * sampleRate).toLong()
            val chordNotes = doubleArrayOf(261.63, 329.63, 392.00, 493.88)
            val bassNotes = doubleArrayOf(65.41, 55.00, 73.42, 49.00)

            try {
                track.play()
                while (isActive) {
                    val voices = activeDemoVoices
                    if (voices.isEmpty()) break
                    for (i in 0 until chunkSamples) {
                        var mixed = 0.0
                        for (v in voices) {
                            val globalSec = sampleCursor.toDouble() / sampleRate
                            val sig = if (v.proceduralSfx != null) {
                                val localSec = (globalSec - v.clipStartMs / 1000.0) * v.speed.toDouble()
                                ProceduralSfxSynthesizer.sampleAt(
                                    sfx = v.proceduralSfx,
                                    localSec = localSec,
                                    durSec = v.clipDurationMs / 1000.0
                                )
                            } else {
                                val t = globalSec * v.speed.toDouble()
                                val beatPhase = t % 0.5
                                val barIdx = ((t / 2.0).toInt()) % 4
                                when (v.stem) {
                                    AudioStemRole.BEATS -> {
                                        val kick = sin(2.0 * PI * (55.0 + 95.0 * exp(-beatPhase * 24.0)) * beatPhase) *
                                            exp(-beatPhase * 11.0) * 0.45
                                        val hatPhase = t % 0.25
                                        val hat = sin(2.0 * PI * 4200.0 * hatPhase) * exp(-hatPhase * 60.0) * 0.12
                                        kick + hat
                                    }
                                    AudioStemRole.BASS_808 -> {
                                        val bFreq = bassNotes[barIdx]
                                        val env = exp(-(t % 1.0) * 2.4)
                                        (sin(2.0 * PI * bFreq * t) + 0.35 * sin(2.0 * PI * bFreq * 2.0 * t)) * env * 0.42
                                    }
                                    AudioStemRole.VOCALS -> {
                                        val melody = chordNotes[(barIdx + ((t * 2).toInt() % 2)) % 4]
                                        val vib = sin(2.0 * PI * 5.2 * t) * 4.0
                                        (sin(2.0 * PI * (melody + vib) * t) + 0.3 * sin(2.0 * PI * (melody * 2.0) * t)) * 0.24
                                    }
                                    AudioStemRole.SFX -> {
                                        val sweepPhase = t % 2.0
                                        val sweepFreq = 320.0 + sweepPhase * 680.0
                                        sin(2.0 * PI * sweepFreq * sweepPhase) * exp(-sweepPhase * 1.8) * 0.28
                                    }
                                }
                            }
                            mixed += sig * v.effectiveVolume.toDouble()
                        }
                        buffer[i] = (mixed * 14000.0).toInt().coerceIn(-32767, 32767).toShort()
                        sampleCursor++
                    }
                    track.write(buffer, 0, chunkSamples)
                }
            } catch (_: Exception) {
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    private fun stopDemoMixer() {
        demoSynthJob?.cancel()
        demoSynthJob = null
        activeDemoVoices = emptyList()
    }

    private fun releaseAllMediaPlayers() {
        mediaPlayers.values.forEach { mp ->
            runCatching {
                mp.stop()
                mp.release()
            }
        }
        mediaPlayers.clear()
    }

    fun stopAll() {
        stopDemoMixer()
        releaseAllMediaPlayers()
    }
}
