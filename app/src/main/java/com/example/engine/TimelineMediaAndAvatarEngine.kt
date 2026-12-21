package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.LruCache
import com.example.model.AudioStemRole
import com.example.model.AvatarOverlayConfig
import com.example.model.AvatarPersonaStyle
import com.example.model.MediaSourceType
import com.example.model.TimelineClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Asynchronous LRU-cached filmstrip thumbnail extractor for Main Video & Overlay timeline clips.
 * Extracts zoom-matched frame thumbnails via Android MediaMetadataRetriever (for real videos),
 * BitmapFactory (for photos), or FrameCompositor (for demo scenes & talking avatars).
 */
class FilmstripFrameCache(
    private val compositor: FrameCompositor
) {
    private val cache = object : LruCache<String, Bitmap>(160) {}

    suspend fun getFilmstripFrames(
        clip: TimelineClip,
        frameCount: Int,
        thumbW: Int = 72,
        thumbH: Int = 52
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val count = frameCount.coerceIn(1, 36)
        val durationMs = clip.durationMs.coerceAtLeast(300L)
        val stepMs = durationMs.toDouble() / count.toDouble()
        val result = ArrayList<Bitmap>(count)

        when (clip.sourceType) {
            MediaSourceType.DEVICE_VIDEO -> {
                val path = clip.mediaPath
                if (path.isNullOrBlank()) return@withContext emptyList()
                var retriever: MediaMetadataRetriever? = null
                try {
                    for (i in 0 until count) {
                        val localMs = (clip.sourceTrimStartMs + ((i + 0.5) * stepMs * clip.speed).toLong())
                            .coerceAtLeast(0L)
                        // Quantize to 120ms buckets for high cache hit rate during pinch-to-zoom
                        val bucketMs = (localMs / 120L) * 120L
                        val key = "v_${path.hashCode()}_$bucketMs"
                        val cached = synchronized(cache) { cache.get(key) }
                        if (cached != null && !cached.isRecycled) {
                            result.add(cached)
                        } else {
                            if (retriever == null) {
                                retriever = MediaMetadataRetriever().apply { setDataSource(path) }
                            }
                            val frame = runCatching {
                                retriever?.getScaledFrameAtTime(
                                    bucketMs * 1000L,
                                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                                    thumbW,
                                    thumbH
                                ) ?: retriever?.getFrameAtTime(
                                    bucketMs * 1000L,
                                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                                )?.let { raw ->
                                    Bitmap.createScaledBitmap(raw, thumbW, thumbH, true).also {
                                        if (it !== raw) raw.recycle()
                                    }
                                }
                            }.getOrNull()
                            if (frame != null) {
                                synchronized(cache) { cache.put(key, frame) }
                                result.add(frame)
                            }
                        }
                    }
                } finally {
                    runCatching { retriever?.release() }
                }
            }
            MediaSourceType.DEVICE_IMAGE, MediaSourceType.FREEZE_IMAGE -> {
                val path = clip.mediaPath ?: return@withContext emptyList()
                val key = "img_${path.hashCode()}_${thumbW}x$thumbH"
                val single = synchronized(cache) { cache.get(key) } ?: run {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(path, opts)
                    val sample = max(1, min(opts.outWidth / thumbW.coerceAtLeast(1), opts.outHeight / thumbH.coerceAtLeast(1)))
                    val decoded = runCatching {
                        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                    }.getOrNull()
                    val scaled = decoded?.let { bmp ->
                        Bitmap.createScaledBitmap(bmp, thumbW, thumbH, true).also {
                            if (it !== bmp) bmp.recycle()
                        }
                    }
                    if (scaled != null) synchronized(cache) { cache.put(key, scaled) }
                    scaled
                }
                if (single != null) {
                    repeat(count) { result.add(single) }
                }
            }
            MediaSourceType.DEMO_SCENE,
            MediaSourceType.AI_AVATAR,
            MediaSourceType.MOTION_OVERLAY,
            MediaSourceType.ANIMATED_FRAME,
            MediaSourceType.MAGNIFIER,
            MediaSourceType.COMPOUND_CLIP -> {
                for (i in 0 until count) {
                    val playheadMs = clip.startMs + ((i + 0.5) * stepMs).toLong()
                    val bucketMs = ((playheadMs - clip.startMs) / 250L) * 250L
                    val key = "proc_${clip.id}_${clip.demoSceneId}_${clip.avatarConfig?.persona}_${clip.animatedFrame?.style}_${clip.magnifier?.lensShape}_${clip.magnifier?.frame?.style}_$bucketMs"
                    val cached = synchronized(cache) { cache.get(key) }
                    if (cached != null && !cached.isRecycled) {
                        result.add(cached)
                    } else {
                        val bmp = compositor.captureFilterBaseSquare(
                            clip = clip,
                            playheadMs = clip.startMs + bucketMs,
                            sizePx = thumbW
                        )
                        synchronized(cache) { cache.put(key, bmp) }
                        result.add(bmp)
                    }
                }
            }
            else -> Unit
        }
        result
    }
}

/**
 * Decodes real PCM audio amplitude spike waveforms for all Audio clips:
 * - Fast direct PCM parsing for WAV files (recorded voiceovers & Android TTS WAV clips)
 * - MediaExtractor + MediaCodec PCM decoding for MP3 / AAC / M4A / OGG / MP4 files
 * - True synth envelope sampling for built-in Vocals / Beats / Bass 808 / SFX studio stems
 */
object AudioWaveformExtractor {
    private val peakCache = object : LruCache<String, FloatArray>(80) {}
    private const val MASTER_BINS = 320

    suspend fun getWaveformPeaks(
        clip: TimelineClip,
        fallbackStem: AudioStemRole? = null
    ): FloatArray = withContext(Dispatchers.Default) {
        val key = when {
            !clip.mediaPath.isNullOrBlank() -> "file_${clip.mediaPath}_${clip.sourceTrimStartMs}_${clip.durationMs}"
            clip.proceduralSfx != null -> "sfx_${clip.proceduralSfx.name}_${clip.durationMs}"
            else -> "demo_${clip.demoAudioStem ?: fallbackStem ?: AudioStemRole.BEATS}_${clip.durationMs}_${clip.speed}"
        }
        synchronized(peakCache) { peakCache.get(key) }?.let { return@withContext it }

        val peaks = when {
            !clip.mediaPath.isNullOrBlank() -> {
                val f = File(clip.mediaPath)
                if (f.exists() && f.length() > 44) {
                    decodeWavPeaks(f, MASTER_BINS)
                        ?: decodeMediaCodecPeaks(f.absolutePath, MASTER_BINS)
                        ?: synthesizeDemoStemPeaks(clip.demoAudioStem ?: fallbackStem ?: AudioStemRole.VOCALS, clip.durationMs, clip.speed, MASTER_BINS)
                } else {
                    synthesizeDemoStemPeaks(clip.demoAudioStem ?: fallbackStem ?: AudioStemRole.BEATS, clip.durationMs, clip.speed, MASTER_BINS)
                }
            }
            clip.proceduralSfx != null -> {
                ProceduralSfxSynthesizer.generateWaveformPeaks(clip.proceduralSfx, clip.durationMs, MASTER_BINS)
            }
            else -> {
                synthesizeDemoStemPeaks(
                    stem = clip.demoAudioStem ?: fallbackStem ?: AudioStemRole.BEATS,
                    durationMs = clip.durationMs,
                    speed = clip.speed,
                    bins = MASTER_BINS
                )
            }
        }
        synchronized(peakCache) { peakCache.put(key, peaks) }
        peaks
    }

    /**
     * Downsamples or upsamples the high-resolution master waveform envelope to match the
     * exact visual bar count for the current timeline zoom level (20dp/s .. 300dp/s).
     */
    fun resampleForBarCount(master: FloatArray, barCount: Int): FloatArray {
        val target = barCount.coerceIn(12, 420)
        if (master.isEmpty()) return FloatArray(target) { 0.25f }
        if (master.size == target) return master
        val out = FloatArray(target)
        val ratio = master.size.toFloat() / target.toFloat()
        for (i in 0 until target) {
            val start = (i * ratio).toInt().coerceIn(0, master.lastIndex)
            val end = ((i + 1) * ratio).toInt().coerceIn(start + 1, master.size)
            var peak = 0f
            for (j in start until end) {
                if (master[j] > peak) peak = master[j]
            }
            out[i] = peak.coerceIn(0.06f, 1f)
        }
        return out
    }

    fun decodeWavPeaksSync(file: File, bins: Int = MASTER_BINS): FloatArray? = decodeWavPeaks(file, bins)

    private fun decodeWavPeaks(file: File, bins: Int): FloatArray? = runCatching {
        val bytes = file.readBytes()
        if (bytes.size < 48) return null
        // Verify RIFF / WAVE magic
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
            bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) return null

        // Locate "data" chunk
        var offset = 12
        var dataStart = 44
        var dataLen = bytes.size - 44
        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (chunkId == "data") {
                dataStart = offset + 8
                dataLen = min(chunkSize.coerceAtLeast(0), bytes.size - dataStart)
                break
            }
            offset += 8 + max(0, chunkSize)
        }
        val sampleCount = dataLen / 2
        if (sampleCount < 32) return null

        val peaks = FloatArray(bins)
        val samplesPerBin = max(1, sampleCount / bins)
        var globalMax = 1f
        for (b in 0 until bins) {
            val startSample = b * samplesPerBin
            val endSample = min(sampleCount, startSample + samplesPerBin)
            var sumSq = 0.0
            var localPeak = 0f
            val stride = max(1, (endSample - startSample) / 48)
            var count = 0
            var s = startSample
            while (s < endSample) {
                val byteIdx = dataStart + s * 2
                if (byteIdx + 1 < bytes.size) {
                    val lo = bytes[byteIdx].toInt() and 0xFF
                    val hi = bytes[byteIdx + 1].toInt()
                    val sample = ((hi shl 8) or lo).toShort().toFloat() / 32768f
                    val a = abs(sample)
                    if (a > localPeak) localPeak = a
                    sumSq += sample * sample
                    count++
                }
                s += stride
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            val v = (localPeak * 0.65f + rms * 0.55f)
            peaks[b] = v
            if (v > globalMax) globalMax = v
        }
        val norm = if (globalMax > 0.02f) 1f / globalMax else 1f
        for (i in peaks.indices) {
            peaks[i] = (peaks[i] * norm).coerceIn(0.06f, 1f)
        }
        peaks
    }.getOrNull()

    private fun decodeMediaCodecPeaks(path: String, bins: Int): FloatArray? = runCatching {
        val extractor = MediaExtractor()
        extractor.setDataSource(path)
        var audioTrack = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                audioTrack = i
                format = f
                break
            }
        }
        if (audioTrack < 0 || format == null) {
            extractor.release()
            return null
        }
        extractor.selectTrack(audioTrack)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: run {
            extractor.release()
            return null
        }
        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
            format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(500_000L)
        } else 10_000_000L

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val peaks = FloatArray(bins)
        val info = MediaCodec.BufferInfo()
        var sawInputEos = false
        var sawOutputEos = false
        var iterations = 0
        // Decode up to 2400 buffers (fast cap so large files never stall)
        try {
            while (!sawOutputEos && iterations < 2400) {
                iterations++
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(4000L)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(buf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 4000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 1) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        var localPeak = 0f
                        val stride = max(1, shortBuf.remaining() / 32)
                        var idx = 0
                        while (idx < shortBuf.remaining()) {
                            val a = abs(shortBuf.get(idx).toFloat() / 32768f)
                            if (a > localPeak) localPeak = a
                            idx += stride
                        }
                        val bin = ((info.presentationTimeUs.toDouble() / durationUs.toDouble()) * bins)
                            .toInt().coerceIn(0, bins - 1)
                        if (localPeak > peaks[bin]) peaks[bin] = localPeak
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true
                    }
                }
            }
        } finally {
            runCatching { codec.stop(); codec.release() }
            runCatching { extractor.release() }
        }

        val maxVal = peaks.maxOrNull() ?: 0f
        if (maxVal < 0.01f) return null
        // Fill sparse bins smoothly & normalize
        for (i in peaks.indices) {
            if (peaks[i] < 0.02f && i > 0) peaks[i] = peaks[i - 1] * 0.72f
            peaks[i] = (peaks[i] / maxVal).coerceIn(0.08f, 1f)
        }
        peaks
    }.getOrNull()

    private fun synthesizeDemoStemPeaks(
        stem: AudioStemRole,
        durationMs: Long,
        speed: Float,
        bins: Int
    ): FloatArray {
        val peaks = FloatArray(bins)
        val durSec = (durationMs / 1000.0).coerceAtLeast(1.0)
        for (i in 0 until bins) {
            val t = (i.toDouble() / bins.toDouble()) * durSec * speed.toDouble()
            val beatPhase = t % 0.5
            val hatPhase = t % 0.25
            val raw = when (stem) {
                AudioStemRole.BEATS -> {
                    val kick = exp(-beatPhase * 11.0) * 0.92
                    val hat = exp(-hatPhase * 34.0) * 0.42
                    max(kick, hat) + abs(sin(t * 22.0)) * 0.08
                }
                AudioStemRole.BASS_808 -> {
                    val env = exp(-(t % 1.0) * 2.2)
                    (0.28 + 0.68 * env) * (0.8 + 0.2 * abs(sin(t * 9.0)))
                }
                AudioStemRole.VOCALS -> {
                    val phrase = abs(sin(t * 2.7)) * 0.65 + abs(sin(t * 8.4)) * 0.30
                    val breath = if ((t % 2.4) > 2.05) 0.14 else 1.0
                    phrase * breath
                }
                AudioStemRole.SFX -> {
                    val sweep = t % 2.0
                    exp(-sweep * 1.65) * (0.45 + 0.55 * abs(sin(sweep * 15.0)))
                }
            }
            peaks[i] = raw.toFloat().coerceIn(0.08f, 1f)
        }
        return peaks
    }
}

enum class TtsVoicePreset(
    val label: String,
    val subtitle: String,
    val pitch: Float,
    val rate: Float
) {
    STUDIO_NARRATOR("Studio Narrator", "Balanced & crisp", 1.0f, 1.0f),
    ENERGETIC_VIRAL("Viral Creator", "Fast & upbeat", 1.16f, 1.18f),
    WARM_PODCAST("Warm Podcast", "Calm & clear", 0.92f, 0.94f),
    DEEP_TRAILER("Deep Trailer", "Cinematic bass", 0.76f, 0.88f)
}

data class TtsSynthesisResult(
    val wavFile: File,
    val durationMs: Long,
    val peaks: FloatArray,
    val usedNativeTts: Boolean
)

/**
 * Synthesizes real playable WAV voiceovers using Android's native on-device TextToSpeech engine,
 * extracting exact duration and real PCM waveform/lip-sync peaks immediately.
 */
class OnDeviceTtsEngine(private val context: Context) {

    suspend fun synthesizeVoiceover(
        script: String,
        preset: TtsVoicePreset,
        pitchOverride: Float? = null,
        rateOverride: Float? = null
    ): TtsSynthesisResult = withContext(Dispatchers.IO) {
        val cleanScript = script.trim().ifBlank { "Welcome to Zuvio Cut!" }
        val outDir = File(context.cacheDir, "tts_voiceovers").apply { if (!exists()) mkdirs() }
        val wavFile = File(outDir, "tts_${UUID.randomUUID().toString().take(8)}.wav")

        val pitch = (pitchOverride ?: preset.pitch).coerceIn(0.6f, 1.6f)
        val rate = (rateOverride ?: preset.rate).coerceIn(0.6f, 1.8f)

        val nativeOk = trySynthesizeWithAndroidTts(cleanScript, wavFile, pitch, rate)
        val finalFile = if (nativeOk && wavFile.exists() && wavFile.length() > 1024) {
            wavFile
        } else {
            // Reliable speech-cadence formant WAV fallback when device/emulator has no TTS voice data
            writeFallbackSpeechCadenceWav(cleanScript, wavFile, pitch, rate)
            wavFile
        }

        val durationMs = measureAudioDurationMs(finalFile).coerceIn(1800L, 45_000L)
        val peaks = AudioWaveformExtractor.decodeWavPeaksSync(finalFile, 120)
            ?: FloatArray(120) { i -> (0.25f + 0.65f * abs(sin(i * 0.45))).toFloat() }

        TtsSynthesisResult(
            wavFile = finalFile,
            durationMs = durationMs,
            peaks = peaks,
            usedNativeTts = nativeOk
        )
    }

    private suspend fun trySynthesizeWithAndroidTts(
        text: String,
        outFile: File,
        pitch: Float,
        rate: Float
    ): Boolean {
        val result = withTimeoutOrNull(9000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                var ttsRef: TextToSpeech? = null
                val utteranceId = "ee_tts_${System.nanoTime()}"
                ttsRef = TextToSpeech(context.applicationContext) { status ->
                    if (status != TextToSpeech.SUCCESS) {
                        runCatching { ttsRef?.shutdown() }
                        if (cont.isActive) cont.resume(false)
                        return@TextToSpeech
                    }
                    val engine = ttsRef ?: run {
                        if (cont.isActive) cont.resume(false)
                        return@TextToSpeech
                    }
                    runCatching {
                        engine.language = Locale.US
                        engine.setPitch(pitch)
                        engine.setSpeechRate(rate)
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) = Unit
                            override fun onDone(id: String?) {
                                runCatching { engine.shutdown() }
                                if (cont.isActive) cont.resume(true)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(id: String?) {
                                runCatching { engine.shutdown() }
                                if (cont.isActive) cont.resume(false)
                            }
                            override fun onError(id: String?, errorCode: Int) {
                                runCatching { engine.shutdown() }
                                if (cont.isActive) cont.resume(false)
                            }
                        })
                        val params = Bundle().apply {
                            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                        }
                        val code = engine.synthesizeToFile(text, params, outFile, utteranceId)
                        if (code != TextToSpeech.SUCCESS) {
                            runCatching { engine.shutdown() }
                            if (cont.isActive) cont.resume(false)
                        }
                    }.onFailure {
                        runCatching { engine.shutdown() }
                        if (cont.isActive) cont.resume(false)
                    }
                }
                cont.invokeOnCancellation {
                    runCatching { ttsRef?.stop(); ttsRef?.shutdown() }
                }
            }
        }
        return result == true
    }

    private fun writeFallbackSpeechCadenceWav(
        script: String,
        outFile: File,
        pitch: Float,
        rate: Float
    ) {
        val sampleRate = 22050
        val words = script.split(Regex("\\s+")).filter { it.isNotBlank() }.ifEmpty { listOf("Hello", "world") }
        val durSec = ((words.size * 0.42) / rate).coerceIn(2.0, 14.0)
        val totalSamples = (durSec * sampleRate).roundToInt()
        val pcm = ByteArray(totalSamples * 2)
        val baseFreq = 165.0 * pitch

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val syllableIdx = (t * 4.2 * rate).toInt()
            val sylPhase = (t * 4.2 * rate) % 1.0
            val wordPause = if ((syllableIdx % 5) == 4 && sylPhase > 0.65) 0.08 else 1.0
            val env = sin(PI * sylPhase.coerceIn(0.0, 1.0)) * wordPause
            val f0 = baseFreq * (1.0 + 0.14 * sin(t * 3.1 + (syllableIdx % 4)))
            val sample = (
                0.55 * sin(2.0 * PI * f0 * t) +
                    0.28 * sin(2.0 * PI * f0 * 2.0 * t) +
                    0.14 * sin(2.0 * PI * f0 * 3.0 * t)
                ) * env * 0.58
            val s16 = (sample * 32767.0).roundToInt().coerceIn(-32767, 32767)
            pcm[i * 2] = (s16 and 0xFF).toByte()
            pcm[i * 2 + 1] = ((s16 shr 8) and 0xFF).toByte()
        }

        FileOutputStream(outFile).use { fos ->
            val dataLen = pcm.size
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataLen)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1) // PCM
                putShort(1) // Mono
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2)
                putShort(16)
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataLen)
            }
            fos.write(header.array())
            fos.write(pcm)
        }
    }

    private fun measureAudioDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3500L
        } catch (_: Exception) {
            3500L
        } finally {
            runCatching { retriever.release() }
        }
    }
}

/**
 * Renders animated lip-synced AI Talking Avatar overlays onto Canvas for both live preview & MP4 export.
 */
object TalkingAvatarRenderer {

    fun drawTalkingAvatar(
        canvas: Canvas,
        config: AvatarOverlayConfig,
        width: Float,
        height: Float,
        clipElapsedMs: Long,
        clipDurationMs: Long
    ) {
        val persona = config.persona
        val progress = (clipElapsedMs.toFloat() / clipDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        val tSec = clipElapsedMs / 1000f

        // Compute lip-sync mouth openness (0f..1f) from real decoded TTS peaks
        val mouthOpen = if (config.lipSyncPeaks.isNotEmpty()) {
            val idx = (progress * (config.lipSyncPeaks.size - 1)).roundToInt()
                .coerceIn(0, config.lipSyncPeaks.lastIndex)
            val prev = config.lipSyncPeaks[(idx - 1).coerceAtLeast(0)]
            val curr = config.lipSyncPeaks[idx]
            val next = config.lipSyncPeaks[(idx + 1).coerceAtMost(config.lipSyncPeaks.lastIndex)]
            ((prev + curr * 2f + next) / 4f).coerceIn(0f, 1f)
        } else {
            (abs(sin(tSec * 11f)) * 0.7f + abs(sin(tSec * 4.3f)) * 0.3f).coerceIn(0f, 1f)
        }

        val cx = width * 0.5f
        val cy = height * 0.54f
        val unit = min(width, height)

        // Subtle living breathing sway + talking head nod
        val nodY = sin(tSec * 2.4f) * unit * 0.008f - mouthOpen * unit * 0.006f
        val tiltDeg = sin(tSec * 1.5f) * 2.4f + (mouthOpen - 0.35f) * 2.2f

        val accentColor = persona.accentHex.toInt()
        val skinColor = persona.skinHex.toInt()
        val hairColor = persona.hairHex.toInt()
        val outfitColor = persona.outfitHex.toInt()

        // Optional studio circular backdrop when BG Cutout is disabled
        if (!config.bgCutoutEnabled) {
            val bgRadius = unit * 0.42f
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy - unit * 0.04f, bgRadius,
                    intArrayOf(
                        Color.argb(235, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                        Color.rgb(18, 20, 32)
                    ),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, bgRadius, bgPaint)
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = unit * 0.012f
                color = Color.argb(210, 255, 255, 255)
            }
            canvas.drawCircle(cx, cy, bgRadius, ringPaint)
        }

        canvas.save()
        canvas.translate(0f, nodY)

        // Subtle studio rim glow behind avatar silhouette
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy - unit * 0.05f, unit * 0.34f,
                intArrayOf(
                    Color.argb(90, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy - unit * 0.04f, unit * 0.34f, rimPaint)

        // Shoulders & Outfit
        val torsoPath = Path().apply {
            moveTo(cx - unit * 0.28f, cy + unit * 0.36f)
            quadTo(cx - unit * 0.25f, cy + unit * 0.14f, cx - unit * 0.07f, cy + unit * 0.11f)
            lineTo(cx + unit * 0.07f, cy + unit * 0.11f)
            quadTo(cx + unit * 0.25f, cy + unit * 0.14f, cx + unit * 0.28f, cy + unit * 0.36f)
            close()
        }
        val outfitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, cy + unit * 0.10f, cx, cy + unit * 0.36f,
                outfitColor, darken(outfitColor, 0.72f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(torsoPath, outfitPaint)

        // Collar / Lapel highlight
        val collarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 248, 250, 252)
        }
        val collarPath = Path().apply {
            moveTo(cx - unit * 0.07f, cy + unit * 0.11f)
            lineTo(cx, cy + unit * 0.22f)
            lineTo(cx + unit * 0.07f, cy + unit * 0.11f)
            close()
        }
        canvas.drawPath(collarPath, collarPaint)

        // Neck
        val neckPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darken(skinColor, 0.90f) }
        canvas.drawRoundRect(
            RectF(cx - unit * 0.052f, cy + unit * 0.02f, cx + unit * 0.052f, cy + unit * 0.14f),
            unit * 0.02f, unit * 0.02f, neckPaint
        )

        // Head group with subtle conversational tilt
        canvas.save()
        canvas.rotate(tiltDeg, cx, cy + unit * 0.02f)

        val headCx = cx
        val headCy = cy - unit * 0.09f
        val headRx = unit * 0.135f
        val headRy = unit * 0.165f

        // Back hair volume
        val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hairColor }
        canvas.drawOval(
            RectF(headCx - headRx * 1.12f, headCy - headRy * 1.08f, headCx + headRx * 1.12f, headCy + headRy * 0.85f),
            hairPaint
        )

        // Ears
        val skinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = skinColor }
        canvas.drawCircle(headCx - headRx * 0.96f, headCy + headRy * 0.05f, unit * 0.028f, skinPaint)
        canvas.drawCircle(headCx + headRx * 0.96f, headCy + headRy * 0.05f, unit * 0.028f, skinPaint)

        // Face oval
        canvas.drawOval(
            RectF(headCx - headRx, headCy - headRy * 0.92f, headCx + headRx, headCy + headRy),
            skinPaint
        )

        // Front hair sweep
        val frontHair = Path().apply {
            moveTo(headCx - headRx * 1.04f, headCy - headRy * 0.15f)
            quadTo(headCx - headRx * 0.88f, headCy - headRy * 1.16f, headCx + headRx * 0.08f, headCy - headRy * 1.06f)
            quadTo(headCx + headRx * 1.08f, headCy - headRy * 0.98f, headCx + headRx * 1.04f, headCy - headRy * 0.12f)
            quadTo(headCx + headRx * 0.45f, headCy - headRy * 0.56f, headCx - headRx * 0.15f, headCy - headRy * 0.46f)
            quadTo(headCx - headRx * 0.65f, headCy - headRy * 0.40f, headCx - headRx * 1.04f, headCy - headRy * 0.15f)
            close()
        }
        canvas.drawPath(frontHair, hairPaint)

        // Subtle rosy cheek warmth
        val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (persona == AvatarPersonaStyle.ANIME_VTUBER) 85 else 42, 244, 114, 182)
        }
        canvas.drawOval(
            RectF(headCx - headRx * 0.72f, headCy + headRy * 0.10f, headCx - headRx * 0.30f, headCy + headRy * 0.28f),
            blushPaint
        )
        canvas.drawOval(
            RectF(headCx + headRx * 0.30f, headCy + headRy * 0.10f, headCx + headRx * 0.72f, headCy + headRy * 0.28f),
            blushPaint
        )

        // Expressive Eyes with natural periodic blink every ~3.4s
        val blinkCycle = tSec % 3.4f
        val isBlinking = blinkCycle > 3.24f
        val eyeY = headCy - headRy * 0.04f
        val eyeDx = headRx * 0.42f
        val eyeR = if (persona == AvatarPersonaStyle.ANIME_VTUBER) unit * 0.024f else unit * 0.019f

        val eyeDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 26, 38)
            style = Paint.Style.FILL
            strokeWidth = unit * 0.010f
            strokeCap = Paint.Cap.ROUND
        }
        val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

        for (dir in listOf(-1f, 1f)) {
            val ex = headCx + dir * eyeDx
            if (isBlinking) {
                canvas.drawLine(ex - eyeR, eyeY, ex + eyeR, eyeY, eyeDarkPaint)
            } else {
                canvas.drawCircle(ex, eyeY, eyeR, eyeDarkPaint)
                canvas.drawCircle(ex - eyeR * 0.32f, eyeY - eyeR * 0.32f, eyeR * 0.34f, highlightPaint)
            }
            // Eyebrows lift slightly when speaking loudly
            val browLift = mouthOpen * unit * 0.012f
            val browPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hairColor
                strokeWidth = unit * 0.011f
                strokeCap = Paint.Cap.ROUND
                style = Paint.Style.STROKE
            }
            canvas.drawLine(
                ex - eyeR * 1.15f, eyeY - eyeR * 1.65f - browLift,
                ex + eyeR * 1.15f, eyeY - eyeR * 1.85f - browLift,
                browPaint
            )
        }

        // Tech Creator stylish studio glasses
        if (persona == AvatarPersonaStyle.TECH_CREATOR) {
            val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.STROKE
                strokeWidth = unit * 0.009f
            }
            val gw = eyeR * 2.1f
            val gh = eyeR * 1.55f
            canvas.drawRoundRect(
                RectF(headCx - eyeDx - gw, eyeY - gh, headCx - eyeDx + gw, eyeY + gh),
                unit * 0.014f, unit * 0.014f, glassPaint
            )
            canvas.drawRoundRect(
                RectF(headCx + eyeDx - gw, eyeY - gh, headCx + eyeDx + gw, eyeY + gh),
                unit * 0.014f, unit * 0.014f, glassPaint
            )
            canvas.drawLine(headCx - eyeDx + gw, eyeY, headCx + eyeDx - gw, eyeY, glassPaint)
        }

        // Real-time Audio-Driven Lip-Sync Mouth
        val mouthY = headCy + headRy * 0.44f
        val mouthW = headRx * (0.28f + mouthOpen * 0.24f)
        val mouthH = headRy * (0.04f + mouthOpen * 0.23f)
        val mouthInsidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(122, 32, 48) }
        val lipStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(176, 62, 78)
            style = Paint.Style.STROKE
            strokeWidth = unit * 0.009f
            strokeCap = Paint.Cap.ROUND
        }

        if (mouthOpen < 0.14f) {
            val smilePath = Path().apply {
                moveTo(headCx - mouthW, mouthY)
                quadTo(headCx, mouthY + unit * 0.022f, headCx + mouthW, mouthY)
            }
            canvas.drawPath(smilePath, lipStrokePaint)
        } else {
            val mouthRect = RectF(headCx - mouthW, mouthY - mouthH * 0.45f, headCx + mouthW, mouthY + mouthH)
            canvas.drawOval(mouthRect, mouthInsidePaint)
            // Upper teeth flash on wide vowel syllables
            if (mouthOpen > 0.38f) {
                val teethPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawRoundRect(
                    RectF(headCx - mouthW * 0.65f, mouthRect.top + unit * 0.004f, headCx + mouthW * 0.65f, mouthRect.top + mouthH * 0.42f),
                    unit * 0.008f, unit * 0.008f, teethPaint
                )
            }
            canvas.drawOval(mouthRect, lipStrokePaint)
        }

        canvas.restore() // head tilt
        canvas.restore() // breathing nod

        // Compact lower-third talking voice meter pill
        if (config.showStudioBadge) {
            val pillW = unit * 0.44f
            val pillH = unit * 0.068f
            val pillRect = RectF(cx - pillW / 2f, cy + unit * 0.34f, cx + pillW / 2f, cy + unit * 0.34f + pillH)
            val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 16, 18, 28) }
            val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.STROKE
                strokeWidth = unit * 0.005f
            }
            canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBg)
            canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBorder)

            // Live EQ bars inside badge driven by mouthOpen
            val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                strokeWidth = unit * 0.008f
                strokeCap = Paint.Cap.ROUND
            }
            val eqStartX = pillRect.left + unit * 0.036f
            val eqMidY = pillRect.centerY()
            for (b in 0 until 4) {
                val barH = pillH * (0.14f + mouthOpen * (0.36f + 0.18f * abs(sin(tSec * 12f + b * 1.4f))))
                val bx = eqStartX + b * unit * 0.016f
                canvas.drawLine(bx, eqMidY - barH, bx, eqMidY + barH, eqPaint)
            }

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = pillH * 0.44f
                isFakeBoldText = true
            }
            canvas.drawText(
                persona.label,
                eqStartX + unit * 0.072f,
                eqMidY + labelPaint.textSize * 0.35f,
                labelPaint
            )
        }
    }

    private fun darken(color: Int, factor: Float): Int {
        return Color.argb(
            Color.alpha(color),
            (Color.red(color) * factor).roundToInt().coerceIn(0, 255),
            (Color.green(color) * factor).roundToInt().coerceIn(0, 255),
            (Color.blue(color) * factor).roundToInt().coerceIn(0, 255)
        )
    }
}
