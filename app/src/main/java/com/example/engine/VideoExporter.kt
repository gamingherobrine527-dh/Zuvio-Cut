package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.MediaSourceType
import com.example.model.ProjectTimeline
import com.example.model.TimelineClip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ExportResolution(val label: String, val shortEdgePx: Int, val badge: String) {
    P_144("144p", 144, "Low Data"),
    P_360("360p", 360, "Saver"),
    P_540("540p", 540, "Compact"),
    P_720("720p", 720, "HD"),
    P_1080("1080p", 1080, "Full HD"),
    P_1440("1440p", 1440, "2K QHD")
}

enum class AudioExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val approxKbps: Int
) {
    M4A_AAC("M4A (AAC)", "m4a", "audio/mp4", 192),
    WAV_PCM("WAV (Lossless)", "wav", "audio/wav", 706)
}

data class ExportSettingsConfig(
    val isAutoMode: Boolean = true,
    val resolution: ExportResolution = ExportResolution.P_1080,
    val fps: Int = 30,
    val bitrateMbps: Float = 13.0f,
    val audioOnly: Boolean = false,
    val audioFormat: AudioExportFormat = AudioExportFormat.M4A_AAC
) {
    val summarySubtitle: String
        get() = if (audioOnly) {
            "Audio Only • ${audioFormat.label}"
        } else {
            "${resolution.label} / ${fps}fps"
        }

    fun estimatedFileSizeBytes(durationMs: Long): Long {
        val sec = (durationMs / 1000.0).coerceAtLeast(0.5)
        return if (audioOnly) {
            ((sec * audioFormat.approxKbps * 1000.0) / 8.0).toLong().coerceAtLeast(8_192L)
        } else {
            val videoBps = bitrateMbps.coerceIn(1.0f, 100.0f) * 1_000_000.0
            val audioBps = 192_000.0
            ((sec * (videoBps + audioBps)) / 8.0).toLong().coerceAtLeast(32_768L)
        }
    }

    companion object {
        val SUPPORTED_FPS = listOf(24, 25, 30, 50, 60)

        fun recommendedBitrateMbps(res: ExportResolution, fps: Int): Float {
            val base = when (res) {
                ExportResolution.P_144 -> 1.0f
                ExportResolution.P_360 -> 2.5f
                ExportResolution.P_540 -> 5.0f
                ExportResolution.P_720 -> 8.0f
                ExportResolution.P_1080 -> 13.0f
                ExportResolution.P_1440 -> 24.0f
            }
            val fpsBoost = if (fps >= 50) 1.35f else 1.0f
            return ((base * fpsBoost) * 10f).roundToInt() / 10f
        }

        fun formatFileSize(bytes: Long): String {
            val kb = bytes / 1024.0
            return if (kb < 1024.0) {
                String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
            } else {
                val mb = kb / 1024.0
                if (mb < 100.0) String.format(Locale.US, "%.1f MB", mb)
                else String.format(Locale.US, "%.0f MB", mb)
            }
        }
    }
}

data class ExportResult(
    val cacheFile: File,
    val galleryUri: Uri?,
    val fileName: String,
    val durationMs: Long,
    val mimeType: String = "video/mp4",
    val isAudioOnly: Boolean = false
)

class VideoExporter(
    private val context: Context,
    private val compositor: FrameCompositor
) {

    /**
     * Hardware-accelerated export pipeline:
     * - Video mode: Sequential hardware MediaCodec video decoding + Hardware Surface H.264 encoding
     *   + mixed AAC audio muxed into MP4 with strict constant-frame-rate microsecond timestamps
     *   (`frameIndex * (1_000_000L / targetFps)`) so exported videos play at exact 1.0x speed.
     * - Audio-Only mode: Mixes all active timeline audio tracks (device audio, video audio, procedural/demo)
     *   and exports cleanly as M4A (AAC) or WAV (16-bit 44.1kHz PCM).
     */
    suspend fun exportProject(
        projectTitle: String,
        timeline: ProjectTimeline,
        config: ExportSettingsConfig,
        rangeStartMs: Long = 0L,
        rangeEndMs: Long? = null,
        fileNameSuffix: String? = null,
        onProgress: (Float, String) -> Unit
    ): ExportResult {
        return if (config.audioOnly) {
            exportAudioOnly(
                projectTitle = projectTitle,
                timeline = timeline,
                audioFormat = config.audioFormat,
                rangeStartMs = rangeStartMs,
                rangeEndMs = rangeEndMs,
                fileNameSuffix = fileNameSuffix,
                onProgress = onProgress
            )
        } else {
            exportToMp4(
                projectTitle = projectTitle,
                timeline = timeline,
                resolution = config.resolution,
                fps = config.fps,
                bitrateMbps = config.bitrateMbps,
                rangeStartMs = rangeStartMs,
                rangeEndMs = rangeEndMs,
                fileNameSuffix = fileNameSuffix,
                onProgress = onProgress
            )
        }
    }

    suspend fun exportToMp4(
        projectTitle: String,
        timeline: ProjectTimeline,
        resolution: ExportResolution = ExportResolution.P_1080,
        fps: Int = 30,
        bitrateMbps: Float = ExportSettingsConfig.recommendedBitrateMbps(resolution, fps),
        rangeStartMs: Long = 0L,
        rangeEndMs: Long? = null,
        fileNameSuffix: String? = null,
        onProgress: (Float, String) -> Unit
    ): ExportResult = withContext(Dispatchers.Default) {
        val targetFps = fps.coerceIn(24, 60)
        val frameDurationUs = 1_000_000L / targetFps
        val ratio = timeline.effectiveAspectRatio()
        val (rawW, rawH) = if (ratio >= 1f) {
            val h = resolution.shortEdgePx
            val w = (h * ratio).roundToInt()
            w to h
        } else {
            val w = resolution.shortEdgePx
            val h = (w / ratio).roundToInt()
            w to h
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val videoCaps = runCatching {
            encoder.codecInfo.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).videoCapabilities
        }.getOrNull()
        val maxW = (videoCaps?.supportedWidths?.upper ?: 1920).coerceAtMost(3840)
        val maxH = (videoCaps?.supportedHeights?.upper ?: 1920).coerceAtMost(3840)

        var scaleDown = 1f
        if (rawW > maxW) scaleDown = minOf(scaleDown, maxW.toFloat() / rawW)
        if (rawH > maxH) scaleDown = minOf(scaleDown, maxH.toFloat() / rawH)

        // H.264 encoders require macroblock-aligned even dimensions
        val width = (((rawW * scaleDown).roundToInt() / 16) * 16).coerceIn(144, maxW)
        val height = (((rawH * scaleDown).roundToInt() / 16) * 16).coerceIn(144, maxH)

        val safeTitle = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "ZuvioCut" }
        val fileName = if (!fileNameSuffix.isNullOrBlank()) {
            "${safeTitle}_${fileNameSuffix}.mp4"
        } else {
            "${safeTitle}_${System.currentTimeMillis() % 100000}.mp4"
        }
        val exportDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val outputFile = File(exportDir, fileName)
        if (outputFile.exists()) outputFile.delete()

        val safeStartMs = rangeStartMs.coerceAtLeast(0L)
        val safeEndMs = (rangeEndMs ?: timeline.totalDurationMs).coerceAtLeast(safeStartMs + 250L)
        val totalDurationMs = (safeEndMs - safeStartMs).coerceIn(250L, 180_000L)
        val totalFrames = ((totalDurationMs / 1000.0) * targetFps).roundToInt().coerceAtLeast(1)

        val effectiveBitrate = (bitrateMbps.coerceIn(1.0f, 100.0f) * 1_000_000f).roundToInt()
            .coerceAtMost(videoCaps?.bitrateRange?.upper ?: 60_000_000)

        onProgress(0.02f, "Initializing hardware H.264 (${width}×${height} • ${targetFps}fps)...")

        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, effectiveBitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, targetFps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var encodedVideoFrameIndex = 0L

        val sampleRate = 44_100
        val pendingAudioChunks = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
        var audioOutputFormat: MediaFormat? = null

        // Open single-pass sequential hardware export decoder pool capped to export dimensions
        compositor.videoPool.beginExportSession(maxSidePx = max(width, height).coerceIn(256, 1920))

        val bufferInfo = MediaCodec.BufferInfo()
        var completedNormally = false

        try {
            coroutineContext.ensureActive()

            // Mix all active timeline audio (imported video/audio + procedural/demo) into AAC chunks first
            if (hasAnyExportableAudio(timeline)) {
                onProgress(0.04f, "Mixing synced timeline audio...")
                val mixedPcm = mixTimelineToMonoPcm(
                    timeline = timeline,
                    startOffsetMs = safeStartMs,
                    durationMs = totalDurationMs,
                    sampleRate = sampleRate
                )
                coroutineContext.ensureActive()
                if (mixedPcm != null) {
                    val encoded = encodePcmToAacChunks(
                        pcmSamples = mixedPcm,
                        sampleRate = sampleRate,
                        bitrateBps = 192_000
                    )
                    audioOutputFormat = encoded.first
                    pendingAudioChunks.addAll(encoded.second)
                }
            }

            encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            fun startMuxerIfReady(videoFmt: MediaFormat) {
                if (videoTrackIndex == -1) {
                    videoTrackIndex = muxer.addTrack(videoFmt)
                }
                if (audioTrackIndex == -1 && audioOutputFormat != null && !muxerStarted) {
                    audioTrackIndex = muxer.addTrack(audioOutputFormat!!)
                }
                if (!muxerStarted && videoTrackIndex >= 0) {
                    muxer.start()
                    muxerStarted = true
                }
            }

            for (frameIdx in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val timeMs = safeStartMs + ((frameIdx * 1000L) / targetFps)
                val canvas: Canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    runCatching { inputSurface.lockHardwareCanvas() }.getOrElse { inputSurface.lockCanvas(null) }
                } else {
                    inputSurface.lockCanvas(null)
                }
                try {
                    compositor.renderFrame(
                        canvas = canvas,
                        width = width.toFloat(),
                        height = height.toFloat(),
                        timeline = timeline,
                        playheadMs = timeMs,
                        beforeAfterSplitRatio = null,
                        isPlaying = false,
                        isExport = true
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                // Drain hardware H.264 packets stamping strict constant-frame-rate microsecond timestamps!
                drainVideoEncoder(
                    encoder = encoder,
                    bufferInfo = bufferInfo,
                    endOfStream = false,
                    onFormatChanged = { fmt -> startMuxerIfReady(fmt) },
                    onWriteSample = { buf, info ->
                        if (muxerStarted && videoTrackIndex >= 0) {
                            val cfrPtsUs = encodedVideoFrameIndex * frameDurationUs
                            val cfrInfo = MediaCodec.BufferInfo().apply {
                                set(info.offset, info.size, cfrPtsUs, info.flags)
                            }
                            muxer.writeSampleData(videoTrackIndex, buf, cfrInfo)
                            encodedVideoFrameIndex++
                        }
                    }
                )

                val pct = 0.08f + (frameIdx.toFloat() / totalFrames) * 0.84f
                if (frameIdx % 3 == 0 || frameIdx == totalFrames - 1) {
                    onProgress(pct, "Encoding ${frameIdx + 1} / $totalFrames frames (${targetFps}fps)...")
                }
            }

            coroutineContext.ensureActive()
            encoder.signalEndOfInputStream()
            drainVideoEncoder(
                encoder = encoder,
                bufferInfo = bufferInfo,
                endOfStream = true,
                onFormatChanged = { fmt -> startMuxerIfReady(fmt) },
                onWriteSample = { buf, info ->
                    if (muxerStarted && videoTrackIndex >= 0) {
                        val cfrPtsUs = encodedVideoFrameIndex * frameDurationUs
                        val cfrInfo = MediaCodec.BufferInfo().apply {
                            set(info.offset, info.size, cfrPtsUs, info.flags)
                        }
                        muxer.writeSampleData(videoTrackIndex, buf, cfrInfo)
                        encodedVideoFrameIndex++
                    }
                }
            )

            // Write muxed AAC audio packets aligned cleanly with CFR video
            if (muxerStarted && audioTrackIndex >= 0 && pendingAudioChunks.isNotEmpty()) {
                onProgress(0.94f, "Muxing synced AAC audio track...")
                for ((bytes, info) in pendingAudioChunks) {
                    coroutineContext.ensureActive()
                    muxer.writeSampleData(audioTrackIndex, ByteBuffer.wrap(bytes), info)
                }
            }
            completedNormally = true
        } catch (ce: CancellationException) {
            runCatching { outputFile.delete() }
            throw ce
        } finally {
            compositor.videoPool.endExportSession()
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
            if (!completedNormally) {
                runCatching { outputFile.delete() }
            }
        }

        onProgress(0.97f, "Saving MP4 to device Gallery...")
        val galleryUri = saveVideoToMediaStoreGallery(outputFile, fileName)
        onProgress(1.0f, "Export complete!")

        ExportResult(
            cacheFile = outputFile,
            galleryUri = galleryUri,
            fileName = fileName,
            durationMs = totalDurationMs,
            mimeType = "video/mp4",
            isAudioOnly = false
        )
    }

    /**
     * Exports only the mixed timeline audio track as M4A (AAC) or lossless WAV (16-bit 44.1kHz PCM).
     */
    suspend fun exportAudioOnly(
        projectTitle: String,
        timeline: ProjectTimeline,
        audioFormat: AudioExportFormat,
        rangeStartMs: Long = 0L,
        rangeEndMs: Long? = null,
        fileNameSuffix: String? = null,
        onProgress: (Float, String) -> Unit
    ): ExportResult = withContext(Dispatchers.Default) {
        val safeStartMs = rangeStartMs.coerceAtLeast(0L)
        val safeEndMs = (rangeEndMs ?: timeline.totalDurationMs).coerceAtLeast(safeStartMs + 250L)
        val totalDurationMs = (safeEndMs - safeStartMs).coerceIn(250L, 180_000L)
        val sampleRate = 44_100

        val safeTitle = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "ZuvioCut" }
        val ext = audioFormat.extension
        val fileName = if (!fileNameSuffix.isNullOrBlank()) {
            "${safeTitle}_${fileNameSuffix}_Audio.$ext"
        } else {
            "${safeTitle}_Audio_${System.currentTimeMillis() % 100000}.$ext"
        }
        val exportDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val outputFile = File(exportDir, fileName)
        if (outputFile.exists()) outputFile.delete()

        var completedNormally = false
        try {
            onProgress(0.10f, "Mixing timeline audio tracks...")
            val mixedPcm = mixTimelineToMonoPcm(
                timeline = timeline,
                startOffsetMs = safeStartMs,
                durationMs = totalDurationMs,
                sampleRate = sampleRate
            ) ?: ShortArray(((totalDurationMs / 1000.0) * sampleRate).toInt().coerceAtLeast(1024))

            coroutineContext.ensureActive()

            when (audioFormat) {
                AudioExportFormat.WAV_PCM -> {
                    onProgress(0.55f, "Writing lossless WAV audio...")
                    writeWavFile(outputFile, mixedPcm, sampleRate)
                }
                AudioExportFormat.M4A_AAC -> {
                    onProgress(0.45f, "Encoding M4A (AAC 192kbps) audio...")
                    val (fmt, chunks) = encodePcmToAacChunks(mixedPcm, sampleRate, bitrateBps = 192_000)
                    coroutineContext.ensureActive()
                    if (fmt == null || chunks.isEmpty()) {
                        error("AAC audio encoder unavailable on this device. Try WAV format.")
                    }
                    onProgress(0.82f, "Muxing M4A audio container...")
                    val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                    var started = false
                    try {
                        val trackIdx = muxer.addTrack(fmt)
                        muxer.start()
                        started = true
                        for ((bytes, info) in chunks) {
                            coroutineContext.ensureActive()
                            muxer.writeSampleData(trackIdx, ByteBuffer.wrap(bytes), info)
                        }
                    } finally {
                        if (started) runCatching { muxer.stop() }
                        runCatching { muxer.release() }
                    }
                }
            }
            completedNormally = true
        } catch (ce: CancellationException) {
            runCatching { outputFile.delete() }
            throw ce
        } finally {
            if (!completedNormally) runCatching { outputFile.delete() }
        }

        onProgress(0.95f, "Saving ${audioFormat.label} to Music / Zuvio Cut...")
        val galleryUri = saveAudioToMediaStore(outputFile, fileName, audioFormat.mimeType)
        onProgress(1.0f, "Audio export complete!")

        ExportResult(
            cacheFile = outputFile,
            galleryUri = galleryUri,
            fileName = fileName,
            durationMs = totalDurationMs,
            mimeType = audioFormat.mimeType,
            isAudioOnly = true
        )
    }

    private fun hasAnyExportableAudio(timeline: ProjectTimeline): Boolean {
        return timeline.tracks.any { track ->
            !track.isMuted && track.trackVolume > 0.01f && track.clips.any { c ->
                !c.isMuted && c.volume > 0.01f && (
                    c.sourceType == MediaSourceType.DEMO_AUDIO ||
                        c.sourceType == MediaSourceType.DEVICE_AUDIO ||
                        (c.sourceType == MediaSourceType.DEVICE_VIDEO && !c.mediaPath.isNullOrBlank())
                    )
            }
        }
    }

    /**
     * Mixes all active unmuted timeline audio sources (device audio, video audio tracks, and procedural/demo audio)
     * into a clean 16-bit 44.1kHz mono PCM array for AAC muxing or WAV export.
     */
    private suspend fun mixTimelineToMonoPcm(
        timeline: ProjectTimeline,
        startOffsetMs: Long,
        durationMs: Long,
        sampleRate: Int
    ): ShortArray? = withContext(Dispatchers.Default) {
        val totalSamples = ((durationMs / 1000.0) * sampleRate).toInt().coerceAtLeast(1024)
        val mixBuffer = FloatArray(totalSamples)
        val soloActive = timeline.tracks.any { it.isSolo }

        val activeClipEntries = timeline.tracks
            .filter { track ->
                !track.isMuted && track.trackVolume > 0.01f && (!soloActive || track.isSolo)
            }
            .flatMap { track ->
                track.clips.filter { c ->
                    !c.isMuted && c.volume > 0.01f &&
                        c.endMs > startOffsetMs && c.startMs < (startOffsetMs + durationMs) &&
                        (c.sourceType == MediaSourceType.DEMO_AUDIO ||
                            c.sourceType == MediaSourceType.DEVICE_AUDIO ||
                            (c.sourceType == MediaSourceType.DEVICE_VIDEO && !c.mediaPath.isNullOrBlank()))
                }.map { clip -> clip to track.trackVolume }
            }

        if (activeClipEntries.isEmpty()) return@withContext null

        val chordNotes = doubleArrayOf(261.63, 329.63, 392.00, 493.88)

        // 1. Mix procedural & demo audio clips
        val demoEntries = activeClipEntries.filter { it.first.sourceType == MediaSourceType.DEMO_AUDIO }
        if (demoEntries.isNotEmpty()) {
            for (i in 0 until totalSamples) {
                if (i % 4096 == 0) coroutineContext.ensureActive()
                val currentMs = startOffsetMs + (i * 1000L) / sampleRate
                var acc = 0.0
                for ((clip, trackVol) in demoEntries) {
                    if (currentMs !in clip.startMs..clip.endMs) continue
                    val fadeGain = VisualEffectsEngine.computeAudioFadeGain(clip, currentMs)
                    val gain = (clip.volume * trackVol * fadeGain).toDouble()
                    val sfx = clip.proceduralSfx
                    if (sfx != null) {
                        val localSec = ((currentMs - clip.startMs) / 1000.0) * clip.speed
                        val durSec = (clip.durationMs / 1000.0).coerceAtLeast(0.1)
                        acc += ProceduralSfxSynthesizer.sampleAt(sfx, localSec, durSec) * gain
                    } else {
                        val t = (currentMs / 1000.0) * clip.speed
                        val beatPhase = t % 0.5
                        val barIdx = ((t / 2.0).toInt()) % 4
                        val kick = sin(2.0 * PI * (55.0 + 95.0 * exp(-beatPhase * 24.0)) * beatPhase) *
                            exp(-beatPhase * 11.0) * 0.45
                        val chordFreq = chordNotes[barIdx]
                        val pad = (sin(2.0 * PI * chordFreq * t) + 0.5 * sin(2.0 * PI * chordFreq * 1.5 * t)) * 0.14
                        acc += (kick + pad) * gain
                    }
                }
                mixBuffer[i] += acc.toFloat()
            }
        }

        // 2. Decode & mix real imported audio/video clips via MediaExtractor + MediaCodec
        val mediaEntries = activeClipEntries.filter {
            (it.first.sourceType == MediaSourceType.DEVICE_AUDIO || it.first.sourceType == MediaSourceType.DEVICE_VIDEO) &&
                !it.first.mediaPath.isNullOrBlank()
        }
        val decodedCache = HashMap<String, Pair<ShortArray, Int>>()
        for ((clip, trackVol) in mediaEntries) {
            coroutineContext.ensureActive()
            val path = clip.mediaPath ?: continue
            val decoded = decodedCache.getOrPut(path) {
                decodeFileAudioToMonoPcm(path, maxDurationMs = 180_000L) ?: (ShortArray(0) to sampleRate)
            }
            val srcPcm = decoded.first
            val srcRate = decoded.second
            if (srcPcm.isEmpty() || srcRate <= 0) continue

            val clipWindowStartMs = max(clip.startMs, startOffsetMs)
            val clipWindowEndMs = minOf(clip.endMs, startOffsetMs + durationMs)
            val startIdx = (((clipWindowStartMs - startOffsetMs) * sampleRate) / 1000L).toInt().coerceIn(0, totalSamples)
            val endIdx = (((clipWindowEndMs - startOffsetMs) * sampleRate) / 1000L).toInt().coerceIn(startIdx, totalSamples)

            val rateScale = (srcRate.toDouble() / sampleRate.toDouble()) * clip.speed.coerceIn(0.25f, 4.0f)
            val trimOffsetSamples = (clip.sourceTrimStartMs * srcRate) / 1000.0

            for (i in startIdx until endIdx) {
                val currentMs = startOffsetMs + (i * 1000L) / sampleRate
                val elapsedSamples = i - (((clip.startMs - startOffsetMs) * sampleRate) / 1000L)
                val srcPos = (trimOffsetSamples + elapsedSamples * rateScale).toInt()
                if (srcPos in srcPcm.indices) {
                    val fadeGain = VisualEffectsEngine.computeAudioFadeGain(clip, currentMs)
                    val sampleNorm = srcPcm[srcPos] / 32768f
                    mixBuffer[i] += sampleNorm * clip.volume * trackVol * fadeGain
                }
            }
        }

        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val clamped = mixBuffer[i].coerceIn(-1f, 1f)
            out[i] = (clamped * 31000f).toInt().coerceIn(-32767, 32767).toShort()
        }
        out
    }

    private fun decodeFileAudioToMonoPcm(path: String, maxDurationMs: Long): Pair<ShortArray, Int>? {
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return null
        var extractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        return try {
            extractor = MediaExtractor().apply { setDataSource(path) }
            var audioTrackIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")) {
                    audioTrackIdx = i
                    format = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || format == null) return null
            extractor.selectTrack(audioTrackIdx)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val srcSampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44_100
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1) else 1
            val maxSamples = ((maxDurationMs / 1000.0) * srcSampleRate).toInt().coerceAtMost(8_000_000)

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val chunks = ArrayList<ShortArray>()
            var totalRead = 0
            var inputDone = false
            var outputDone = false
            val info = MediaCodec.BufferInfo()

            while (!outputDone && totalRead < maxSamples) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        val size = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        if (size < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, size, extractor.sampleTime.coerceAtLeast(0L), 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = decoder.dequeueOutputBuffer(info, 5_000L)
                if (outIdx >= 0) {
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortCount = info.size / 2
                        val monoCount = shortCount / channels
                        val mono = ShortArray(monoCount)
                        val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        for (m in 0 until monoCount) {
                            var sum = 0
                            for (ch in 0 until channels) {
                                sum += sb.get(m * channels + ch).toInt()
                            }
                            mono[m] = (sum / channels).coerceIn(-32767, 32767).toShort()
                        }
                        chunks.add(mono)
                        totalRead += monoCount
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    break
                }
            }

            val merged = ShortArray(totalRead)
            var cursor = 0
            for (c in chunks) {
                val toCopy = c.size.coerceAtMost(totalRead - cursor)
                if (toCopy > 0) {
                    System.arraycopy(c, 0, merged, cursor, toCopy)
                    cursor += toCopy
                }
            }
            merged to srcSampleRate
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor?.release() }
        }
    }

    private suspend fun encodePcmToAacChunks(
        pcmSamples: ShortArray,
        sampleRate: Int,
        bitrateBps: Int
    ): Pair<MediaFormat?, List<Pair<ByteArray, MediaCodec.BufferInfo>>> = withContext(Dispatchers.Default) {
        val af = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        val audioEncoder = runCatching {
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(af, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
        }.getOrNull() ?: return@withContext (null to emptyList())

        val chunks = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
        var outFormat: MediaFormat? = null
        val outInfo = MediaCodec.BufferInfo()
        val samplesPerChunk = 1024
        var sampleIdx = 0
        var inputDone = false
        var outputDone = false

        try {
            while (!outputDone) {
                coroutineContext.ensureActive()
                if (!inputDone) {
                    val inIdx = audioEncoder.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = audioEncoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val remaining = pcmSamples.size - sampleIdx
                            if (remaining <= 0) {
                                audioEncoder.queueInputBuffer(
                                    inIdx, 0, 0,
                                    (sampleIdx * 1_000_000L) / sampleRate,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val count = remaining.coerceAtMost(samplesPerChunk).coerceAtMost(inBuf.capacity() / 2)
                                val ptsUs = (sampleIdx * 1_000_000L) / sampleRate
                                for (i in 0 until count) {
                                    val s = pcmSamples[sampleIdx + i].toInt()
                                    inBuf.put((s and 0xFF).toByte())
                                    inBuf.put(((s shr 8) and 0xFF).toByte())
                                }
                                audioEncoder.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                                sampleIdx += count
                            }
                        }
                    }
                }

                var drainTries = 0
                while (drainTries++ < 16) {
                    val outIdx = audioEncoder.dequeueOutputBuffer(outInfo, 3_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outFormat = audioEncoder.outputFormat
                        outIdx >= 0 -> {
                            val outBuf = audioEncoder.getOutputBuffer(outIdx)
                            if (outBuf != null && (outInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && outInfo.size > 0) {
                                val copy = ByteArray(outInfo.size)
                                outBuf.position(outInfo.offset)
                                outBuf.get(copy)
                                val infoCopy = MediaCodec.BufferInfo().apply {
                                    set(0, outInfo.size, outInfo.presentationTimeUs, outInfo.flags)
                                }
                                chunks.add(copy to infoCopy)
                            }
                            audioEncoder.releaseOutputBuffer(outIdx, false)
                            if ((outInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                                break
                            }
                        }
                    }
                }
            }
        } finally {
            runCatching { audioEncoder.stop() }
            runCatching { audioEncoder.release() }
        }
        outFormat to chunks
    }

    private fun writeWavFile(outputFile: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat = PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        BufferedOutputStream(FileOutputStream(outputFile)).use { out ->
            out.write(header.array())
            val buf = ByteArray(4096)
            var idx = 0
            while (idx < pcm.size) {
                var b = 0
                while (idx < pcm.size && b < buf.size - 1) {
                    val s = pcm[idx++].toInt()
                    buf[b++] = (s and 0xFF).toByte()
                    buf[b++] = ((s shr 8) and 0xFF).toByte()
                }
                out.write(buf, 0, b)
            }
            out.flush()
        }
    }

    private fun drainVideoEncoder(
        encoder: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onFormatChanged: (MediaFormat) -> Unit,
        onWriteSample: (ByteBuffer, MediaCodec.BufferInfo) -> Unit
    ) {
        val timeoutUs = if (endOfStream) 10_000L else 1_500L
        var attempts = 0
        while (attempts < 40) {
            val outIndex = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                    attempts++
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    onFormatChanged(encoder.outputFormat)
                }
                outIndex >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outIndex)
                    if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        onWriteSample(encodedData, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun saveVideoToMediaStoreGallery(sourceFile: File, fileName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Zuvio Cut")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input -> input.copyTo(out) }
            }
            val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            uri
        }.getOrNull()
    }

    private fun saveAudioToMediaStore(sourceFile: File, fileName: String, mimeType: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Zuvio Cut")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input -> input.copyTo(out) }
            }
            val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            uri
        }.getOrNull()
    }
}
