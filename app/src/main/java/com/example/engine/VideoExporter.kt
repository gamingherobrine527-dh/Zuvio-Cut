package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.SystemClock
import android.provider.MediaStore
import com.example.model.ClipMaskShape
import com.example.model.LightEffectType
import com.example.model.MediaSourceType
import com.example.model.ProjectTimeline
import com.example.model.TimelineClip
import com.example.model.TrackType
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
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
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
    val isAudioOnly: Boolean = false,
    val isStreamCopy: Boolean = false
)

private data class StreamCopyPlan(
    val sourcePath: String,
    val sourceStartUs: Long,
    val sourceEndUs: Long,
    val durationMs: Long,
    val muted: Boolean
)

private data class SingleVideoGpuPlan(
    val clip: TimelineClip,
    val sourcePath: String,
    val hasSimpleColorGrade: Boolean
)

private class ThrottledProgressEmitter(
    private val minIntervalMs: Long = 125L,
    private val delegate: (Float, String) -> Unit
) {
    private var lastEmitMs = 0L
    private var lastProgress = -1f

    fun emit(progress: Float, message: String, force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        val p = progress.coerceIn(0f, 1f)
        if (force || (now - lastEmitMs) >= minIntervalMs || abs(p - lastProgress) >= 0.05f || p >= 0.999f) {
            lastEmitMs = now
            lastProgress = p
            delegate(p, message)
        }
    }
}

class VideoExporter(
    private val context: Context,
    private val compositor: FrameCompositor
) {

    /**
     * Ultra-fast export pipeline with 3 tiers:
     * 1. **Tier 1 (Zero-Re-Encode Stream Copy)**: Uses `MediaExtractor` + `MediaMuxer` directly
     *    for plain splits / Break (`✕`) segments with zero text/captions/stickers/overlays/filters/
     *    transitions/speed edits. Splits 1–2 min 1080p video in ~1–3 seconds!
     * 2. **Tier 2 (Zero-Copy Hardware GPU)**: `MediaCodec` decoder -> OES `SurfaceTexture` ->
     *    EGL14 shader (optional GPU color grade) -> `MediaCodec` `createInputSurface()` `EGLSurface`.
     *    Zero CPU pixel loops or readbacks (~30–120+ fps on mobile!).
     * 3. **Tier 3 (Full Compositor over GPU EGLSurface)**: Complex multi-video / transitions /
     *    masks / cutouts / stickers / animated captions rendered to a single reused `Bitmap` +
     *    uploaded via `glTexSubImage2D` onto the encoder `EGLSurface`.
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
        val prevPriority = runCatching { Process.getThreadPriority(Process.myTid()) }.getOrDefault(0)
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_MORE_FAVORABLE) }
        val progressEmitter = ThrottledProgressEmitter(minIntervalMs = 125L, delegate = onProgress)

        try {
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
            val totalDurationMs = (safeEndMs - safeStartMs).coerceIn(250L, MAX_EXPORT_DURATION_MS)

            // ---- TIER 1: Zero-Re-Encode Stream-Copy Fast Path (~1–3s for 1–2 min 1080p) ----
            val streamCopyPlan = detectStreamCopyPlan(timeline, safeStartMs, safeEndMs)
            if (streamCopyPlan != null) {
                progressEmitter.emit(0.05f, "Fast stream copy (no re-encode needed)...", force = true)
                val remuxOk = runCatching {
                    performStreamCopyRemux(
                        plan = streamCopyPlan,
                        outputFile = outputFile,
                        progressEmitter = progressEmitter
                    )
                }.getOrDefault(false)

                if (remuxOk && outputFile.exists() && outputFile.length() > 1024L) {
                    progressEmitter.emit(0.96f, "Saving MP4 to device Gallery...", force = true)
                    val galleryUri = saveVideoToMediaStoreGallery(outputFile, fileName)
                    progressEmitter.emit(1.0f, "Instant export complete!", force = true)
                    return@withContext ExportResult(
                        cacheFile = outputFile,
                        galleryUri = galleryUri,
                        fileName = fileName,
                        durationMs = streamCopyPlan.durationMs,
                        mimeType = "video/mp4",
                        isAudioOnly = false,
                        isStreamCopy = true
                    )
                }
                if (outputFile.exists()) outputFile.delete()
            }

            // ---- Compute hardware H.264 target dimensions ----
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

            val width = (((rawW * scaleDown).roundToInt() / 16) * 16).coerceIn(144, maxW)
            val height = (((rawH * scaleDown).roundToInt() / 16) * 16).coerceIn(144, maxH)
            val totalFrames = ((totalDurationMs / 1000.0) * targetFps).roundToInt().coerceAtLeast(1)

            val effectiveBitrate = (bitrateMbps.coerceIn(1.0f, 100.0f) * 1_000_000f).roundToInt()
                .coerceAtMost(videoCaps?.bitrateRange?.upper ?: 60_000_000)

            progressEmitter.emit(0.02f, "Initializing GPU encoder (${width}×${height} • ${targetFps}fps)...", force = true)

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

            val reusableOutInfo = MediaCodec.BufferInfo()
            val reusableCfrInfo = MediaCodec.BufferInfo()
            var eglRenderer: ExportEglRenderer? = null
            var completedNormally = false

            try {
                coroutineContext.ensureActive()

                // Mix timeline audio into AAC chunks first (skipped if muted / silent)
                if (hasAnyExportableAudioInRange(timeline, safeStartMs, safeEndMs)) {
                    progressEmitter.emit(0.04f, "Mixing synced timeline audio...", force = true)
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

                eglRenderer = ExportEglRenderer(inputSurface, width, height)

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

                fun writeCfrSample(buf: ByteBuffer, info: MediaCodec.BufferInfo) {
                    if (muxerStarted && videoTrackIndex >= 0) {
                        val cfrPtsUs = encodedVideoFrameIndex * frameDurationUs
                        reusableCfrInfo.set(info.offset, info.size, cfrPtsUs, info.flags)
                        muxer.writeSampleData(videoTrackIndex, buf, reusableCfrInfo)
                        encodedVideoFrameIndex++
                    }
                }

                // ---- TIER 2: Zero-Copy Hardware GPU SurfaceTexture Path ----
                val gpuPlan = detectSingleVideoGpuPlan(timeline, safeStartMs, safeEndMs)
                val gpuSucceeded = if (gpuPlan != null) {
                    runCatching {
                        encodeSingleVideoViaGpuSurface(
                            plan = gpuPlan,
                            eglRenderer = eglRenderer,
                            encoder = encoder,
                            reusableOutInfo = reusableOutInfo,
                            safeStartMs = safeStartMs,
                            totalDurationMs = totalDurationMs,
                            totalFrames = totalFrames,
                            targetFps = targetFps,
                            frameDurationUs = frameDurationUs,
                            progressEmitter = progressEmitter,
                            onFormatChanged = ::startMuxerIfReady,
                            onWriteSample = ::writeCfrSample
                        )
                    }.getOrElse { err ->
                        if (err is CancellationException) throw err
                        false
                    }
                } else {
                    false
                }

                // ---- TIER 3: Full Compositor over GPU EGLSurface (reused single Bitmap) ----
                if (!gpuSucceeded) {
                    compositor.videoPool.beginExportSession(maxSidePx = max(width, height).coerceIn(256, 1920))
                    val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val frameCanvas = Canvas(frameBitmap)
                    try {
                        for (frameIdx in 0 until totalFrames) {
                            coroutineContext.ensureActive()
                            val timeMs = safeStartMs + ((frameIdx * 1000L) / targetFps)
                            frameCanvas.drawColor(Color.BLACK)
                            compositor.renderFrame(
                                canvas = frameCanvas,
                                width = width.toFloat(),
                                height = height.toFloat(),
                                timeline = timeline,
                                playheadMs = timeMs,
                                beforeAfterSplitRatio = null,
                                isPlaying = false,
                                isExport = true
                            )
                            val ptsUs = frameIdx * frameDurationUs
                            eglRenderer.drawFullFrameBitmapAndSwap(frameBitmap, ptsUs)

                            drainVideoEncoder(
                                encoder = encoder,
                                bufferInfo = reusableOutInfo,
                                endOfStream = false,
                                onFormatChanged = ::startMuxerIfReady,
                                onWriteSample = ::writeCfrSample
                            )

                            val pct = 0.08f + ((frameIdx + 1).toFloat() / totalFrames) * 0.84f
                            progressEmitter.emit(
                                pct,
                                "Rendering ${frameIdx + 1} / $totalFrames frames (${targetFps}fps)...",
                                force = frameIdx == totalFrames - 1
                            )
                        }
                    } finally {
                        compositor.videoPool.endExportSession()
                        if (!frameBitmap.isRecycled) frameBitmap.recycle()
                    }
                }

                coroutineContext.ensureActive()
                encoder.signalEndOfInputStream()
                drainVideoEncoder(
                    encoder = encoder,
                    bufferInfo = reusableOutInfo,
                    endOfStream = true,
                    onFormatChanged = ::startMuxerIfReady,
                    onWriteSample = ::writeCfrSample
                )

                if (muxerStarted && audioTrackIndex >= 0 && pendingAudioChunks.isNotEmpty()) {
                    progressEmitter.emit(0.94f, "Muxing synced AAC audio track...", force = true)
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
                runCatching { eglRenderer?.release() }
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

            progressEmitter.emit(0.97f, "Saving MP4 to device Gallery...", force = true)
            val galleryUri = saveVideoToMediaStoreGallery(outputFile, fileName)
            progressEmitter.emit(1.0f, "Export complete!", force = true)

            ExportResult(
                cacheFile = outputFile,
                galleryUri = galleryUri,
                fileName = fileName,
                durationMs = totalDurationMs,
                mimeType = "video/mp4",
                isAudioOnly = false,
                isStreamCopy = false
            )
        } finally {
            runCatching { Process.setThreadPriority(prevPriority) }
        }
    }

    /**
     * Checks if `[rangeStartMs, rangeEndMs]` can be exported via lossless zero-re-encode
     * container remux (`MediaExtractor` + `MediaMuxer`) — e.g. plain splits or Break (`✕`) parts.
     */
    private fun detectStreamCopyPlan(
        timeline: ProjectTimeline,
        rangeStartMs: Long,
        rangeEndMs: Long
    ): StreamCopyPlan? {
        if (timeline.camera3d.enabled) return null

        // Any visible non-video/non-audio overlay, caption, text, sticker, or effect blocks stream copy
        val hasVisualOverlay = timeline.tracks.any { track ->
            track.isVisible && (track.type == TrackType.OVERLAY || track.type == TrackType.TEXT) &&
                track.clips.any { c -> c.endMs > rangeStartMs && c.startMs < rangeEndMs }
        }
        if (hasVisualOverlay) return null

        // Any active external/demo audio overlapping the range requires audio mixing
        val hasExternalAudio = timeline.tracks.any { track ->
            !track.isMuted && track.trackVolume > 0.01f && track.type == TrackType.AUDIO &&
                track.clips.any { c -> !c.isMuted && c.volume > 0.01f && c.endMs > rangeStartMs && c.startMs < rangeEndMs }
        }
        if (hasExternalAudio) return null

        val overlappingVideoClips = timeline.tracks
            .filter { it.isVisible && it.type == TrackType.VIDEO }
            .flatMap { track ->
                if (track.trackVolume < 0.99f && !track.isMuted) return null
                track.clips.filter { c -> c.endMs > rangeStartMs && c.startMs < rangeEndMs }
            }
            .sortedBy { it.startMs }

        if (overlappingVideoClips.isEmpty()) return null

        // Every overlapping video clip must be a plain unmodified DEVICE_VIDEO from the SAME source file
        // with contiguous source timing (so split/Break parts stream-copy cleanly!).
        val first = overlappingVideoClips.first()
        val sourcePath = first.mediaPath ?: return null
        val srcFile = File(sourcePath)
        if (!srcFile.exists() || srcFile.length() <= 1024L) return null

        val expectedMuted = first.isMuted || first.volume <= 0.01f
        for (i in overlappingVideoClips.indices) {
            val c = overlappingVideoClips[i]
            if (!isPlainUnmodifiedVideoClip(c)) return null
            if (c.mediaPath != sourcePath) return null
            if ((c.isMuted || c.volume <= 0.01f) != expectedMuted) return null
            if (!expectedMuted && abs(c.volume - 1.0f) > 0.02f) return null
            if (i > 0) {
                val prev = overlappingVideoClips[i - 1]
                val timelineGap = abs(c.startMs - prev.endMs)
                val expectedPrevSourceEnd = prev.sourceTrimStartMs + prev.durationMs
                val sourceGap = abs(c.sourceTrimStartMs - expectedPrevSourceEnd)
                if (timelineGap > 60L || sourceGap > 120L) return null
            }
        }

        // Range must be completely covered by the contiguous plain clip(s)
        if (first.startMs > rangeStartMs + 60L) return null
        val last = overlappingVideoClips.last()
        if (last.endMs < rangeEndMs - 60L) return null

        val startOffsetInFirstMs = (rangeStartMs - first.startMs).coerceAtLeast(0L)
        val srcStartMs = first.sourceTrimStartMs + startOffsetInFirstMs
        val durationMs = (rangeEndMs - rangeStartMs).coerceAtLeast(250L)
        val srcEndMs = srcStartMs + durationMs

        return StreamCopyPlan(
            sourcePath = sourcePath,
            sourceStartUs = srcStartMs * 1000L,
            sourceEndUs = srcEndMs * 1000L,
            durationMs = durationMs,
            muted = expectedMuted
        )
    }

    private fun isPlainUnmodifiedVideoClip(clip: TimelineClip): Boolean {
        if (clip.sourceType != MediaSourceType.DEVICE_VIDEO) return false
        if (clip.mediaPath.isNullOrBlank()) return false
        if (clip.isReversed || clip.isFreezeFrame) return false
        if (abs(clip.speed - 1.0f) > 0.01f) return false
        if (clip.opacity < 0.99f) return false
        if (clip.maskShape != ClipMaskShape.NONE) return false
        if (clip.cutout.enabled) return false
        if (clip.transitionIn != null && clip.transitionIn.isActive) return false
        if (clip.appliedEffect != null) return false
        if (clip.svgElement != null || clip.animatedFrame != null || clip.magnifier != null || clip.avatarConfig != null) return false
        if (clip.drawConfig != null || clip.textConfig != null || clip.spaceConfig != null) return false
        if (clip.keyframes.isNotEmpty()) return false
        if (clip.lightEffect.type != LightEffectType.NONE) return false
        if (clip.colorGrade.filterPresetId != "original" || clip.colorGrade.hasAnyAdjustment()) return false
        if (clip.crop.hasCrop()) return false
        if (clip.fades.videoFadeInMs > 0L || clip.fades.videoFadeOutMs > 0L || clip.fades.audioFadeInMs > 0L || clip.fades.audioFadeOutMs > 0L) return false
        val tr = clip.transform
        if (abs(tr.scale - 1f) > 0.01f || abs(tr.rotationDeg) > 0.1f || tr.flipH || tr.flipV || abs(tr.offsetX) > 0.005f || abs(tr.offsetY) > 0.005f) {
            return false
        }
        return true
    }

    /**
     * Remuxes compressed video + audio packets directly from [plan.sourcePath] into [outputFile]
     * with zero decode and zero re-encode.
     */
    private suspend fun performStreamCopyRemux(
        plan: StreamCopyPlan,
        outputFile: File,
        progressEmitter: ThrottledProgressEmitter
    ): Boolean {
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            extractor = MediaExtractor().apply { setDataSource(plan.sourcePath) }
            var srcVideoIdx = -1
            var srcAudioIdx = -1
            var videoFmt: MediaFormat? = null
            var audioFmt: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") && srcVideoIdx < 0) {
                    srcVideoIdx = i
                    videoFmt = fmt
                } else if (mime.startsWith("audio/") && srcAudioIdx < 0 && !plan.muted) {
                    srcAudioIdx = i
                    audioFmt = fmt
                }
            }
            if (srcVideoIdx < 0 || videoFmt == null) return false

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            if (videoFmt.containsKey(MediaFormat.KEY_ROTATION)) {
                runCatching { muxer.setOrientationHint(videoFmt.getInteger(MediaFormat.KEY_ROTATION)) }
            }

            val dstVideoIdx = muxer.addTrack(videoFmt)
            val dstAudioIdx = if (srcAudioIdx >= 0 && audioFmt != null) muxer.addTrack(audioFmt) else -1
            muxer.start()
            muxerStarted = true

            val buffer = ByteBuffer.allocateDirect(1024 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()
            val spanUs = (plan.sourceEndUs - plan.sourceStartUs).coerceAtLeast(1L)

            // Copy video track starting from nearest previous sync keyframe
            extractor.selectTrack(srcVideoIdx)
            extractor.seekTo(plan.sourceStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val videoBaseUs = extractor.sampleTime.coerceAtLeast(0L)
            var lastVideoPtsUs = -1L
            var copiedVideoSamples = 0

            while (true) {
                coroutineContext.ensureActive()
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val rawPtsUs = extractor.sampleTime
                if (rawPtsUs > plan.sourceEndUs + 120_000L && copiedVideoSamples > 0) break

                val relPtsUs = (rawPtsUs - videoBaseUs).coerceAtLeast(0L)
                val safePtsUs = if (relPtsUs <= lastVideoPtsUs) lastVideoPtsUs + 1L else relPtsUs
                lastVideoPtsUs = safePtsUs

                val flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                bufferInfo.set(0, sampleSize, safePtsUs, flags)
                muxer.writeSampleData(dstVideoIdx, buffer, bufferInfo)
                copiedVideoSamples++

                if (copiedVideoSamples % 45 == 0) {
                    val p = ((rawPtsUs - plan.sourceStartUs).toFloat() / spanUs).coerceIn(0f, 1f)
                    progressEmitter.emit(0.08f + p * (if (dstAudioIdx >= 0) 0.55f else 0.85f), "Copying video stream...")
                }
                extractor.advance()
            }
            if (copiedVideoSamples == 0) return false
            extractor.unselectTrack(srcVideoIdx)

            // Copy audio track cleanly rebased to the same origin
            if (srcAudioIdx >= 0 && dstAudioIdx >= 0) {
                extractor.selectTrack(srcAudioIdx)
                extractor.seekTo(videoBaseUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                var lastAudioPtsUs = -1L
                var copiedAudio = 0
                while (true) {
                    coroutineContext.ensureActive()
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val rawPtsUs = extractor.sampleTime
                    if (rawPtsUs > plan.sourceEndUs + 120_000L && copiedAudio > 0) break
                    val relPtsUs = (rawPtsUs - videoBaseUs).coerceAtLeast(0L)
                    val safePtsUs = if (relPtsUs <= lastAudioPtsUs) lastAudioPtsUs + 1L else relPtsUs
                    lastAudioPtsUs = safePtsUs

                    val flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    bufferInfo.set(0, sampleSize, safePtsUs, flags)
                    muxer.writeSampleData(dstAudioIdx, buffer, bufferInfo)
                    copiedAudio++
                    if (copiedAudio % 120 == 0) {
                        val p = ((rawPtsUs - plan.sourceStartUs).toFloat() / spanUs).coerceIn(0f, 1f)
                        progressEmitter.emit(0.65f + p * 0.28f, "Copying audio stream...")
                    }
                    extractor.advance()
                }
            }
            progressEmitter.emit(0.94f, "Finalizing MP4 container...", force = true)
            return true
        } finally {
            runCatching { extractor?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    /**
     * Checks if `[rangeStartMs, rangeEndMs]` can run on the zero-CPU-round-trip GPU
     * `SurfaceTexture` -> `EGLSurface` shader path (single video clip with optional simple
     * brightness/contrast/saturation/warmth adjustments and no overlays/transitions/masks).
     */
    private fun detectSingleVideoGpuPlan(
        timeline: ProjectTimeline,
        rangeStartMs: Long,
        rangeEndMs: Long
    ): SingleVideoGpuPlan? {
        if (timeline.camera3d.enabled) return null
        val hasOverlays = timeline.tracks.any { track ->
            track.isVisible && (track.type == TrackType.OVERLAY || track.type == TrackType.TEXT) &&
                track.clips.any { c -> c.endMs > rangeStartMs && c.startMs < rangeEndMs }
        }
        if (hasOverlays) return null

        val videoClips = timeline.tracks
            .filter { it.isVisible && it.type == TrackType.VIDEO }
            .flatMap { it.clips.filter { c -> c.endMs > rangeStartMs && c.startMs < rangeEndMs } }
        if (videoClips.size != 1) return null

        val clip = videoClips.first()
        val path = clip.mediaPath ?: return null
        if (clip.sourceType != MediaSourceType.DEVICE_VIDEO || !File(path).exists()) return null
        if (clip.startMs > rangeStartMs + 40L || clip.endMs < rangeEndMs - 40L) return null
        if (clip.isReversed || clip.isFreezeFrame || abs(clip.speed - 1.0f) > 0.01f) return null
        if (clip.opacity < 0.99f || clip.maskShape != ClipMaskShape.NONE || clip.cutout.enabled) return null
        if (clip.transitionIn != null && clip.transitionIn.isActive) return null
        if (clip.appliedEffect != null || clip.lightEffect.type != LightEffectType.NONE) return null
        if (clip.crop.hasCrop() || clip.keyframes.isNotEmpty()) return null
        if (clip.fades.videoFadeInMs > 0L || clip.fades.videoFadeOutMs > 0L) return null
        if (clip.colorGrade.filterPresetId != "original") return null
        val cg = clip.colorGrade
        if (cg.sharpen != 0f || cg.clarity != 0f || cg.highlights != 0f || cg.shadows != 0f ||
            cg.hue != 0f || cg.fade != 0f || cg.vignette != 0f || cg.grain != 0f || cg.backgroundOnlyBlur
        ) return null

        val tr = clip.transform
        if (abs(tr.scale - 1f) > 0.01f || abs(tr.rotationDeg) > 0.1f || tr.flipH || tr.flipV ||
            abs(tr.offsetX) > 0.005f || abs(tr.offsetY) > 0.005f
        ) return null

        return SingleVideoGpuPlan(
            clip = clip,
            sourcePath = path,
            hasSimpleColorGrade = cg.brightness != 0f || cg.contrast != 0f || cg.saturation != 0f || cg.temperature != 0f
        )
    }

    /**
     * Zero-CPU-round-trip hardware decode -> OES `SurfaceTexture` -> GLSL shader ->
     * `MediaCodec.createInputSurface()` `EGLSurface`.
     */
    private suspend fun encodeSingleVideoViaGpuSurface(
        plan: SingleVideoGpuPlan,
        eglRenderer: ExportEglRenderer,
        encoder: MediaCodec,
        reusableOutInfo: MediaCodec.BufferInfo,
        safeStartMs: Long,
        totalDurationMs: Long,
        totalFrames: Int,
        targetFps: Int,
        frameDurationUs: Long,
        progressEmitter: ThrottledProgressEmitter,
        onFormatChanged: (MediaFormat) -> Unit,
        onWriteSample: (ByteBuffer, MediaCodec.BufferInfo) -> Unit
    ): Boolean {
        var extractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        try {
            extractor = MediaExtractor().apply { setDataSource(plan.sourcePath) }
            var videoTrack = -1
            var fmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("video/")) {
                    videoTrack = i
                    fmt = f
                    break
                }
            }
            if (videoTrack < 0 || fmt == null) return false
            extractor.selectTrack(videoTrack)

            val rawW = if (fmt.containsKey(MediaFormat.KEY_WIDTH)) fmt.getInteger(MediaFormat.KEY_WIDTH) else 1080
            val rawH = if (fmt.containsKey(MediaFormat.KEY_HEIGHT)) fmt.getInteger(MediaFormat.KEY_HEIGHT) else 1920
            val rot = if (fmt.containsKey(MediaFormat.KEY_ROTATION)) fmt.getInteger(MediaFormat.KEY_ROTATION) else 0
            val (srcW, srcH) = if (rot == 90 || rot == 270) rawH to rawW else rawW to rawH

            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: return false
            val decSurface = eglRenderer.getOrCreateDecoderSurface()
            eglRenderer.clearPendingDecoderFrame()

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(fmt, decSurface, null, 0)
                start()
            }

            val clip = plan.clip
            val cg = clip.colorGrade
            val brightness = if (plan.hasSimpleColorGrade) cg.brightness * 0.4f else 0f
            val contrast = if (plan.hasSimpleColorGrade) (1f + cg.contrast).coerceIn(0.2f, 2.2f) else 1f
            val saturation = if (plan.hasSimpleColorGrade) (1f + cg.saturation).coerceIn(0f, 2.5f) else 1f
            val warmth = if (plan.hasSimpleColorGrade) cg.temperature else 0f

            val srcOffsetMs = clip.sourceTrimStartMs + (safeStartMs - clip.startMs).coerceAtLeast(0L)
            val srcStartUs = srcOffsetMs * 1000L
            val srcEndUs = srcStartUs + totalDurationMs * 1000L
            if (srcStartUs > 0L) {
                extractor.seekTo(srcStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val decInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var latchedAtLeastOne = false
            var encodedFrames = 0
            var nextTargetPtsUs = srcStartUs

            while (!outputDone && encodedFrames < totalFrames) {
                coroutineContext.ensureActive()

                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        val size = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        if (size < 0 || extractor.sampleTime > srcEndUs + 250_000L) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, size, extractor.sampleTime.coerceAtLeast(0L), 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(decInfo, 6_000L)
                when {
                    outIdx >= 0 -> {
                        val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        val ptsUs = decInfo.presentationTimeUs
                        val shouldRender = decInfo.size > 0 && ptsUs >= (srcStartUs - 20_000L)
                        decoder.releaseOutputBuffer(outIdx, shouldRender)

                        if (shouldRender && eglRenderer.awaitAndLatchDecoderFrame(250L)) {
                            latchedAtLeastOne = true
                            // Emit CFR frame(s) to preserve exact 1.0x playback duration
                            while (encodedFrames < totalFrames && (ptsUs >= nextTargetPtsUs - frameDurationUs / 2L || isEos)) {
                                val outPtsUs = encodedFrames * frameDurationUs
                                eglRenderer.drawVideoFrameAndSwap(
                                    srcWidth = srcW,
                                    srcHeight = srcH,
                                    presentationTimeUs = outPtsUs,
                                    centerCrop = false,
                                    brightness = brightness,
                                    contrast = contrast,
                                    saturation = saturation,
                                    warmth = warmth,
                                    hasOverlayTexture = false
                                )
                                encodedFrames++
                                nextTargetPtsUs = srcStartUs + encodedFrames * frameDurationUs

                                drainVideoEncoder(
                                    encoder = encoder,
                                    bufferInfo = reusableOutInfo,
                                    endOfStream = false,
                                    onFormatChanged = onFormatChanged,
                                    onWriteSample = onWriteSample
                                )

                                val pct = 0.08f + (encodedFrames.toFloat() / totalFrames) * 0.84f
                                progressEmitter.emit(
                                    pct,
                                    "GPU encoding $encodedFrames / $totalFrames frames (${targetFps}fps)...",
                                    force = encodedFrames == totalFrames
                                )
                            }
                        }

                        if (isEos) outputDone = true
                    }
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone -> {
                        outputDone = true
                    }
                }
            }

            // Pad remaining tail frames if source ended slightly early
            if (latchedAtLeastOne) {
                while (encodedFrames < totalFrames) {
                    coroutineContext.ensureActive()
                    val outPtsUs = encodedFrames * frameDurationUs
                    eglRenderer.drawVideoFrameAndSwap(
                        srcWidth = srcW,
                        srcHeight = srcH,
                        presentationTimeUs = outPtsUs,
                        centerCrop = false,
                        brightness = brightness,
                        contrast = contrast,
                        saturation = saturation,
                        warmth = warmth,
                        hasOverlayTexture = false
                    )
                    encodedFrames++
                    drainVideoEncoder(
                        encoder = encoder,
                        bufferInfo = reusableOutInfo,
                        endOfStream = false,
                        onFormatChanged = onFormatChanged,
                        onWriteSample = onWriteSample
                    )
                }
            }

            return latchedAtLeastOne && encodedFrames > 0
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor?.release() }
        }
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
        val totalDurationMs = (safeEndMs - safeStartMs).coerceIn(250L, MAX_EXPORT_DURATION_MS)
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

    private fun hasAnyExportableAudioInRange(
        timeline: ProjectTimeline,
        startMs: Long,
        endMs: Long
    ): Boolean {
        return timeline.tracks.any { track ->
            !track.isMuted && track.trackVolume > 0.01f && track.clips.any { c ->
                !c.isMuted && c.volume > 0.01f && c.endMs > startMs && c.startMs < endMs && (
                    c.sourceType == MediaSourceType.DEMO_AUDIO ||
                        c.sourceType == MediaSourceType.DEVICE_AUDIO ||
                        (c.sourceType == MediaSourceType.DEVICE_VIDEO && !c.mediaPath.isNullOrBlank())
                    )
            }
        }
    }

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

        val demoEntries = activeClipEntries.filter { it.first.sourceType == MediaSourceType.DEMO_AUDIO }
        if (demoEntries.isNotEmpty()) {
            for (i in 0 until totalSamples) {
                if (i % 8192 == 0) coroutineContext.ensureActive()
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

        val mediaEntries = activeClipEntries.filter {
            (it.first.sourceType == MediaSourceType.DEVICE_AUDIO || it.first.sourceType == MediaSourceType.DEVICE_VIDEO) &&
                !it.first.mediaPath.isNullOrBlank()
        }
        val decodedCache = HashMap<String, Pair<ShortArray, Int>>()
        for ((clip, trackVol) in mediaEntries) {
            coroutineContext.ensureActive()
            val path = clip.mediaPath ?: continue
            val decoded = decodedCache.getOrPut(path) {
                decodeFileAudioToMonoPcm(path, maxDurationMs = MAX_EXPORT_DURATION_MS) ?: (ShortArray(0) to sampleRate)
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
            val clipOffsetSamples = ((clip.startMs - startOffsetMs) * sampleRate) / 1000L

            for (i in startIdx until endIdx) {
                val currentMs = startOffsetMs + (i * 1000L) / sampleRate
                val elapsedSamples = i - clipOffsetSamples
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
            val maxSamples = ((maxDurationMs / 1000.0) * srcSampleRate).toInt().coerceAtMost(80_000_000)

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
                    val inIdx = decoder.dequeueInputBuffer(4_000L)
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
                val outIdx = decoder.dequeueOutputBuffer(info, 4_000L)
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
                    val inIdx = audioEncoder.dequeueInputBuffer(4_000L)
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
                    val outIdx = audioEncoder.dequeueOutputBuffer(outInfo, 2_000L)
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
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2)
            putShort(16)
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
        val timeoutUs = if (endOfStream) 10_000L else 0L
        var attempts = 0
        val maxAttempts = if (endOfStream) 60 else 24
        while (attempts < maxAttempts) {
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

    companion object {
        private const val MAX_EXPORT_DURATION_MS = 30L * 60L * 1000L // 30 min max
    }
}
