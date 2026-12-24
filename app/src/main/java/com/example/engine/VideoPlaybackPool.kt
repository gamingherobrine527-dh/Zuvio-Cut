package com.example.engine

import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.SystemClock
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Lock-free monotonic playback clock read directly inside Compose Canvas draw passes on every vsync.
 * Eliminates 60Hz full-screen Compose tree recompositions during active playback while keeping
 * UI clock / scrubber updates throttled cleanly to ~18 Hz.
 */
class LivePlaybackClock {
    private val playing = AtomicBoolean(false)
    private val anchorPlayheadMs = AtomicLong(0L)
    private val anchorWallNanos = AtomicLong(0L)
    private val maxDurationMs = AtomicLong(10_000L)
    private val playbackRate = AtomicReference(1.0f)

    fun start(startMs: Long, totalDurationMs: Long, rate: Float = 1.0f) {
        anchorPlayheadMs.set(startMs.coerceAtLeast(0L))
        anchorWallNanos.set(SystemClock.elapsedRealtimeNanos())
        maxDurationMs.set(totalDurationMs.coerceAtLeast(100L))
        playbackRate.set(rate.coerceIn(0.25f, 4.0f))
        playing.set(true)
    }

    fun updateRate(newRate: Float, totalDurationMs: Long) {
        val clampedRate = newRate.coerceIn(0.25f, 4.0f)
        maxDurationMs.set(totalDurationMs.coerceAtLeast(100L))
        if (playing.get() && abs(playbackRate.get() - clampedRate) > 0.001f) {
            val nowMs = computePlayingMs()
            anchorPlayheadMs.set(nowMs)
            anchorWallNanos.set(SystemClock.elapsedRealtimeNanos())
        }
        playbackRate.set(clampedRate)
    }

    fun seek(targetMs: Long, totalDurationMs: Long) {
        maxDurationMs.set(totalDurationMs.coerceAtLeast(100L))
        anchorPlayheadMs.set(targetMs.coerceIn(0L, totalDurationMs.coerceAtLeast(100L)))
        anchorWallNanos.set(SystemClock.elapsedRealtimeNanos())
    }

    fun stop(finalMs: Long? = null) {
        if (finalMs != null) {
            anchorPlayheadMs.set(finalMs.coerceAtLeast(0L))
        }
        playing.set(false)
    }

    fun isPlaying(): Boolean = playing.get()

    fun currentTimeMs(fallbackPausedMs: Long): Long {
        return if (playing.get()) computePlayingMs() else fallbackPausedMs
    }

    private fun computePlayingMs(): Long {
        val elapsedNanos = (SystemClock.elapsedRealtimeNanos() - anchorWallNanos.get()).coerceAtLeast(0L)
        val rate = playbackRate.get().toDouble()
        val deltaMs = ((elapsedNanos / 1_000_000.0) * rate).toLong().coerceAtLeast(0L)
        val total = maxDurationMs.get().coerceAtLeast(100L)
        return (anchorPlayheadMs.get() + deltaMs).coerceIn(0L, total)
    }
}

/**
 * Zero-Stutter Native Hardware Video Decoder Pool:
 *
 * - During Active Playback (`isPlaying == true`):
 *   Starts each active clip's hardware MediaCodec decoder ONCE at clip entry, streams frames
 *   continuously at native decoder speed paced to the monotonic playhead & `clip.speed` (NEVER
 *   seeking on every animation frame!), and writes into reusable pre-allocated double-buffered
 *   Bitmaps so there is ZERO per-frame GC allocation churn and ZERO UI-thread blocking.
 * - During Paused / Scrubbing / Clip Boundary:
 *   Performs exact-frame async seek via persistent MediaMetadataRetriever (`OPTION_CLOSEST`) and
 *   notifies `onPausedFrameReady` so the paused Canvas refreshes immediately.
 */
class VideoPlaybackPool(
    private val onPausedFrameReady: () -> Unit
) {
    private val poolScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private data class DecodedFrame(
        val timeMs: Long,
        val bitmap: Bitmap
    )

    private inner class ClipDecoderSession(val path: String) {
        private val retrieverLock = Any()
        private var retriever: MediaMetadataRetriever? = null
        private var videoRotationDeg: Int = 0
        private var videoDurationMs: Long = 0L

        val latestFrame = AtomicReference<DecodedFrame?>(null)
        private val desiredTimeMs = AtomicLong(0L)
        private val playbackSpeed = AtomicReference(1.0f)
        private val isPlayingFlag = AtomicBoolean(false)
        private val isReversedFlag = AtomicBoolean(false)
        private val releasedFlag = AtomicBoolean(false)

        private var playbackWorkerJob: Job? = null
        private var seekWorkerJob: Job? = null

        // Double-buffered reusable frame storage for active playback (eliminates per-frame GC churn!)
        private var doubleBufA: Bitmap? = null
        private var doubleBufB: Bitmap? = null
        private var useBufA: Boolean = true
        private var scratchPixels: IntArray? = null

        private val pausedSeekCache = object : LruCache<Long, Bitmap>(16) {}

        fun getOrOpenRetrieverLocked(): MediaMetadataRetriever? {
            if (releasedFlag.get()) return null
            retriever?.let { return it }
            val file = File(path)
            if (!file.exists() || file.length() <= 0L) return null
            return runCatching {
                MediaMetadataRetriever().apply {
                    setDataSource(path)
                    videoRotationDeg = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0
                    videoDurationMs = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                }
            }.getOrNull()?.also { retriever = it }
        }

        fun getImmediateBitmap(
            targetMs: Long,
            isPlaying: Boolean,
            isReversed: Boolean,
            speed: Float
        ): Bitmap? {
            desiredTimeMs.set(targetMs.coerceAtLeast(0L))
            playbackSpeed.set(speed.coerceIn(0.25f, 4.0f))
            isReversedFlag.set(isReversed)
            val wasPlaying = isPlayingFlag.getAndSet(isPlaying)

            if (isPlaying) {
                // Start hardware sequential stream ONCE when playback begins (never seek per frame!)
                if (!wasPlaying || playbackWorkerJob?.isActive != true) {
                    seekWorkerJob?.cancel()
                    seekWorkerJob = null
                    startPlaybackWorker()
                }
                val current = latestFrame.get()?.bitmap
                return if (current != null && !current.isRecycled) current else null
            } else {
                if (wasPlaying) {
                    playbackWorkerJob?.cancel()
                    playbackWorkerJob = null
                }
                val bucket = (targetMs / 33L) * 33L
                synchronized(pausedSeekCache) {
                    pausedSeekCache.get(bucket)?.let { if (!it.isRecycled) return it }
                }
                val current = latestFrame.get()
                if (current == null || abs(current.timeMs - targetMs) > 28L) {
                    scheduleExactSeek(targetMs)
                }
                val bmp = current?.bitmap
                return if (bmp != null && !bmp.isRecycled) bmp else null
            }
        }

        fun primeFrame(targetMs: Long) {
            desiredTimeMs.set(targetMs.coerceAtLeast(0L))
            scheduleExactSeek(targetMs)
        }

        fun decodeExactBlocking(targetMs: Long, maxSide: Int = 960): Bitmap? {
            val safeMs = targetMs.coerceAtLeast(0L)
            val bucket = (safeMs / 33L) * 33L
            synchronized(pausedSeekCache) {
                pausedSeekCache.get(bucket)?.let { if (!it.isRecycled) return it }
            }
            val bmp = decodeRetrieverExact(safeMs, maxSide)
            if (bmp != null) {
                storePausedFrame(safeMs, bmp, notifyUi = false)
            }
            return bmp
        }

        private fun scheduleExactSeek(targetMs: Long) {
            if (releasedFlag.get()) return
            seekWorkerJob?.cancel()
            seekWorkerJob = poolScope.launch {
                val safeMs = targetMs.coerceAtLeast(0L)
                val bmp = decodeRetrieverExact(safeMs, maxSide = 720)
                if (bmp != null && !releasedFlag.get() && !isPlayingFlag.get()) {
                    storePausedFrame(safeMs, bmp, notifyUi = true)
                }
            }
        }

        private fun startPlaybackWorker() {
            if (releasedFlag.get()) return
            playbackWorkerJob?.cancel()
            playbackWorkerJob = poolScope.launch {
                if (isReversedFlag.get()) {
                    runRetrieverPlaybackLoop()
                    return@launch
                }
                val codecSuccess = runMediaCodecPlaybackLoop()
                if (!codecSuccess && isActive && isPlayingFlag.get() && !releasedFlag.get()) {
                    runRetrieverPlaybackLoop()
                }
            }
        }

        /**
         * Continuous sequential hardware MediaCodec stream:
         * - Seeks ONLY at initial clip entry or on explicit large discontinuity (>750ms jump / loop).
         * - Respects clip.speed naturally via desiredTimeMs pacing.
         * - Zero per-frame Bitmap or IntArray allocation (writes into alternating double-buffer).
         * - Does NOT call onPausedFrameReady() on every frame so Compose does not recompose 60x/s.
         */
        private suspend fun runMediaCodecPlaybackLoop(): Boolean {
            val file = File(path)
            if (!file.exists() || file.length() <= 0L) return false

            var extractor: MediaExtractor? = null
            var codec: MediaCodec? = null
            return try {
                extractor = MediaExtractor().apply { setDataSource(path) }
                var videoTrackIdx = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("video/")) {
                        videoTrackIdx = i
                        format = fmt
                        break
                    }
                }
                if (videoTrackIdx < 0 || format == null) return false
                extractor.selectTrack(videoTrackIdx)

                val mime = format.getString(MediaFormat.KEY_MIME) ?: return false
                val rotation = if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                    format.getInteger(MediaFormat.KEY_ROTATION)
                } else {
                    synchronized(retrieverLock) {
                        getOrOpenRetrieverLocked()
                        videoRotationDeg
                    }
                }

                format.setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
                )

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, null, null, 0)
                codec.start()

                val initialTargetUs = desiredTimeMs.get().coerceAtLeast(0L) * 1000L
                if (initialTargetUs > 0L) {
                    extractor.seekTo(initialTargetUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                }

                val bufferInfo = MediaCodec.BufferInfo()
                var lastRenderedPtsMs = -1L
                var sawAnyImage = false
                var inputDone = false

                while (poolScope.isActive && isPlayingFlag.get() && !releasedFlag.get() && !isReversedFlag.get()) {
                    val targetMs = desiredTimeMs.get().coerceAtLeast(0L)
                    val speed = playbackSpeed.get()

                    // Only re-seek on genuine discontinuity (backward jump, loop restart, or large >900ms skip)
                    val forwardSkipLimit = (900L * speed.coerceAtLeast(1f)).toLong()
                    if (lastRenderedPtsMs >= 0L && (targetMs < lastRenderedPtsMs - 220L || targetMs > lastRenderedPtsMs + forwardSkipLimit)) {
                        codec.flush()
                        extractor.seekTo(targetMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                        inputDone = false
                        lastRenderedPtsMs = -1L
                    }

                    // Natural PTS pacing: if decoded stream is ahead of live playhead, sleep precisely
                    if (lastRenderedPtsMs >= 0L && lastRenderedPtsMs > targetMs + 14L) {
                        val waitMs = ((lastRenderedPtsMs - targetMs) / speed.coerceAtLeast(0.5f))
                            .toLong()
                            .coerceIn(4L, 28L)
                        delay(waitMs)
                        continue
                    }

                    // Feed compressed packets continuously without blocking
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(4_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                                extractor.advance()
                            }
                        }
                    }

                    // Drain decoded video frame at native cadence
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 8_000L)
                    if (outIdx >= 0) {
                        val ptsMs = bufferInfo.presentationTimeUs / 1000L
                        val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0

                        // Drop stale frames fast without YUV conversion if catching up from initial keyframe seek
                        val shouldConvert = ptsMs >= targetMs - 55L || !sawAnyImage || isEos
                        if (shouldConvert && bufferInfo.size > 0) {
                            val img = runCatching { codec.getOutputImage(outIdx) }.getOrNull()
                            if (img != null) {
                                sawAnyImage = true
                                val bmp = yuvImageIntoDoubleBuffer(img, rotation, maxSide = 640)
                                runCatching { img.close() }
                                if (bmp != null) {
                                    lastRenderedPtsMs = ptsMs
                                    latestFrame.set(DecodedFrame(ptsMs, bmp))
                                }
                            } else if (!sawAnyImage) {
                                codec.releaseOutputBuffer(outIdx, false)
                                return false
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)

                        if (isEos) {
                            delay(24L)
                            val refreshedTarget = desiredTimeMs.get().coerceAtLeast(0L)
                            codec.flush()
                            extractor.seekTo(refreshedTarget * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                            inputDone = false
                            lastRenderedPtsMs = -1L
                        }
                    } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        delay(4L)
                    }
                }
                true
            } catch (_: Throwable) {
                false
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor?.release() }
            }
        }

        /**
         * Fast zero-GC YUV_420_888 -> ARGB_8888 writer into alternating double-buffered Bitmaps.
         */
        private fun yuvImageIntoDoubleBuffer(image: Image, rotationDeg: Int, maxSide: Int): Bitmap? {
            return try {
                val crop = image.cropRect
                val srcW = crop.width().coerceAtLeast(2)
                val srcH = crop.height().coerceAtLeast(2)
                val planes = image.planes
                if (planes.size < 3) return null

                val step = max(1, (max(srcW, srcH) / maxSide.toFloat()).toInt().coerceAtLeast(1))
                val rawW = (srcW / step).coerceAtLeast(2)
                val rawH = (srcH / step).coerceAtLeast(2)

                val rotated90or270 = (rotationDeg == 90 || rotationDeg == 270)
                val outW = if (rotated90or270) rawH else rawW
                val outH = if (rotated90or270) rawW else rawH

                val needed = outW * outH
                val pixels = scratchPixels?.takeIf { it.size == needed }
                    ?: IntArray(needed).also { scratchPixels = it }

                val yBuf = planes[0].buffer
                val uBuf = planes[1].buffer
                val vBuf = planes[2].buffer
                val yRowStride = planes[0].rowStride
                val yPixStride = planes[0].pixelStride
                val uRowStride = planes[1].rowStride
                val uPixStride = planes[1].pixelStride
                val vRowStride = planes[2].rowStride
                val vPixStride = planes[2].pixelStride

                for (oy in 0 until rawH) {
                    val sy = crop.top + oy * step
                    val yRowOffset = sy * yRowStride
                    val uvY = sy shr 1
                    val uRowOffset = uvY * uRowStride
                    val vRowOffset = uvY * vRowStride

                    for (ox in 0 until rawW) {
                        val sx = crop.left + ox * step
                        val yIndex = yRowOffset + sx * yPixStride
                        val uvX = sx shr 1
                        val uIndex = uRowOffset + uvX * uPixStride
                        val vIndex = vRowOffset + uvX * vPixStride

                        val y = (yBuf.get(yIndex).toInt() and 0xFF) - 16
                        val u = (uBuf.get(uIndex).toInt() and 0xFF) - 128
                        val v = (vBuf.get(vIndex).toInt() and 0xFF) - 128

                        val yVal = if (y < 0) 0 else y * 1192
                        var r = (yVal + 1634 * v) shr 10
                        var g = (yVal - 833 * v - 400 * u) shr 10
                        var b = (yVal + 2066 * u) shr 10

                        if (r < 0) r = 0 else if (r > 255) r = 255
                        if (g < 0) g = 0 else if (g > 255) g = 255
                        if (b < 0) b = 0 else if (b > 255) b = 255

                        val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                        val dstIdx = when (rotationDeg) {
                            90 -> ox * outW + (outW - 1 - oy)
                            180 -> (outH - 1 - oy) * outW + (outW - 1 - ox)
                            270 -> (outH - 1 - ox) * outW + oy
                            else -> oy * outW + ox
                        }
                        pixels[dstIdx] = argb
                    }
                }

                // Write into alternating double-buffer Bitmap (never mutating the front Bitmap currently being drawn!)
                val targetBmp = if (useBufA) {
                    val cur = doubleBufA
                    if (cur != null && !cur.isRecycled && cur.width == outW && cur.height == outH) cur
                    else {
                        cur?.recycle()
                        Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).also { doubleBufA = it }
                    }
                } else {
                    val cur = doubleBufB
                    if (cur != null && !cur.isRecycled && cur.width == outW && cur.height == outH) cur
                    else {
                        cur?.recycle()
                        Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).also { doubleBufB = it }
                    }
                }
                useBufA = !useBufA
                targetBmp.setPixels(pixels, 0, outW, 0, 0, outW, outH)
                targetBmp
            } catch (_: Throwable) {
                null
            }
        }

        private suspend fun runRetrieverPlaybackLoop() {
            var lastDecodedMs = -1L
            while (poolScope.isActive && isPlayingFlag.get() && !releasedFlag.get()) {
                val targetMs = desiredTimeMs.get().coerceAtLeast(0L)
                if (abs(targetMs - lastDecodedMs) >= 28L) {
                    val bmp = decodeRetrieverExact(targetMs, maxSide = 540)
                    if (bmp != null) {
                        lastDecodedMs = targetMs
                        latestFrame.set(DecodedFrame(targetMs, bmp))
                    }
                }
                delay(24L)
            }
        }

        private fun decodeRetrieverExact(timeMs: Long, maxSide: Int): Bitmap? {
            return synchronized(retrieverLock) {
                val r = getOrOpenRetrieverLocked() ?: return@synchronized null
                val clampedMs = if (videoDurationMs > 0L) {
                    timeMs.coerceIn(0L, (videoDurationMs - 16L).coerceAtLeast(0L))
                } else {
                    timeMs.coerceAtLeast(0L)
                }
                val timeUs = clampedMs * 1000L
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        r.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST,
                            maxSide,
                            maxSide
                        ) ?: r.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            maxSide,
                            maxSide
                        )
                    } else {
                        val raw = r.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                            ?: r.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: r.getFrameAtTime(0L)
                        raw?.let { frame ->
                            val longest = max(frame.width, frame.height)
                            if (longest > maxSide) {
                                val ratio = maxSide.toFloat() / longest.toFloat()
                                Bitmap.createScaledBitmap(
                                    frame,
                                    (frame.width * ratio).roundToInt().coerceAtLeast(16),
                                    (frame.height * ratio).roundToInt().coerceAtLeast(16),
                                    true
                                ).also { if (it !== frame) frame.recycle() }
                            } else frame
                        }
                    }
                } catch (_: Throwable) {
                    null
                }
            }
        }

        private fun storePausedFrame(timeMs: Long, bmp: Bitmap, notifyUi: Boolean) {
            latestFrame.set(DecodedFrame(timeMs, bmp))
            val bucket = (timeMs / 33L) * 33L
            synchronized(pausedSeekCache) {
                pausedSeekCache.put(bucket, bmp)
            }
            if (notifyUi) {
                onPausedFrameReady()
            }
        }

        fun pause() {
            isPlayingFlag.set(false)
            playbackWorkerJob?.cancel()
            playbackWorkerJob = null
        }

        fun release() {
            releasedFlag.set(true)
            isPlayingFlag.set(false)
            playbackWorkerJob?.cancel()
            seekWorkerJob?.cancel()
            synchronized(retrieverLock) {
                runCatching { retriever?.release() }
                retriever = null
            }
            synchronized(pausedSeekCache) {
                pausedSeekCache.evictAll()
            }
            latestFrame.set(null)
            runCatching { doubleBufA?.recycle() }
            runCatching { doubleBufB?.recycle() }
            doubleBufA = null
            doubleBufB = null
            scratchPixels = null
        }
    }

    private val sessions = ConcurrentHashMap<String, ClipDecoderSession>()
    private val exportDecoders = ConcurrentHashMap<String, SequentialExportDecoder>()

    @Volatile
    private var exportMaxSidePx: Int = 1080

    private inner class SequentialExportDecoder(
        val path: String,
        private val maxSide: Int
    ) {
        private var extractor: MediaExtractor? = null
        private var codec: MediaCodec? = null
        private var rotationDeg: Int = 0
        private var inputDone: Boolean = false
        private var codecFailed: Boolean = false
        private var lastDecodedPtsMs: Long = -1L
        private var lastBitmap: Bitmap? = null
        private val bufferInfo = MediaCodec.BufferInfo()
        private var reusableYBytes = ByteArray(0)
        private var reusableUBytes = ByteArray(0)
        private var reusableVBytes = ByteArray(0)
        private var reusablePixels = IntArray(0)
        private var reusableBaseBitmap: Bitmap? = null
        private var reusableRotatedBitmap: Bitmap? = null
        private var reusableRotateCanvas: android.graphics.Canvas? = null
        private val reusableRotateMatrix = Matrix()
        private val reusablePaint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)

        @Synchronized
        fun getFrameAt(targetMs: Long): Bitmap? {
            val safeMs = targetMs.coerceAtLeast(0L)
            val cached = lastBitmap
            if (cached != null && !cached.isRecycled && lastDecodedPtsMs >= 0L && abs(safeMs - lastDecodedPtsMs) <= 14L) {
                return cached
            }
            if (codecFailed) return null

            if (codec == null) {
                if (!openCodec(safeMs)) {
                    codecFailed = true
                    release()
                    return null
                }
            }

            if (lastDecodedPtsMs >= 0L && (safeMs < lastDecodedPtsMs - 40L || safeMs > lastDecodedPtsMs + 2200L)) {
                runCatching {
                    codec?.flush()
                    extractor?.seekTo(safeMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                    inputDone = false
                    lastDecodedPtsMs = -1L
                }.onFailure {
                    codecFailed = true
                    release()
                    return null
                }
            }

            val activeCodec = codec ?: return null
            val activeExtractor = extractor ?: return null
            var safetyIterations = 0
            var sawAnyImage = lastBitmap != null

            while (safetyIterations++ < 180) {
                if (!inputDone) {
                    val inIdx = activeCodec.dequeueInputBuffer(4_000L)
                    if (inIdx >= 0) {
                        val inBuf = activeCodec.getInputBuffer(inIdx)
                        val sampleSize = if (inBuf != null) activeExtractor.readSampleData(inBuf, 0) else -1
                        if (sampleSize < 0) {
                            activeCodec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val ptsUs = activeExtractor.sampleTime.coerceAtLeast(0L)
                            activeCodec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                            activeExtractor.advance()
                        }
                    }
                }

                val outIdx = activeCodec.dequeueOutputBuffer(bufferInfo, 8_000L)
                if (outIdx >= 0) {
                    val ptsMs = bufferInfo.presentationTimeUs / 1000L
                    val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    val reachedTarget = ptsMs >= safeMs - 14L || isEos

                    if (reachedTarget && bufferInfo.size > 0) {
                        val img = runCatching { activeCodec.getOutputImage(outIdx) }.getOrNull()
                        if (img != null) {
                            sawAnyImage = true
                            val bmp = convertYuvToReusableBitmap(img, rotationDeg, maxSide)
                            runCatching { img.close() }
                            activeCodec.releaseOutputBuffer(outIdx, false)
                            if (bmp != null) {
                                lastDecodedPtsMs = ptsMs
                                lastBitmap = bmp
                                return bmp
                            }
                        } else {
                            activeCodec.releaseOutputBuffer(outIdx, false)
                            if (!sawAnyImage) {
                                codecFailed = true
                                release()
                                return null
                            }
                            return lastBitmap
                        }
                    } else {
                        activeCodec.releaseOutputBuffer(outIdx, false)
                    }

                    if (isEos) {
                        return lastBitmap
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    if (safetyIterations > 24) break
                }
            }
            return lastBitmap
        }

        private fun convertYuvToReusableBitmap(image: Image, rotationDeg: Int, maxSide: Int): Bitmap? {
            return try {
                val crop = image.cropRect
                val srcW = crop.width().coerceAtLeast(2)
                val srcH = crop.height().coerceAtLeast(2)
                val planes = image.planes
                if (planes.size < 3) return null

                val step = max(1, (max(srcW, srcH) / maxSide.toFloat()).toInt().coerceAtLeast(1))
                val outW = (srcW / step).coerceAtLeast(2)
                val outH = (srcH / step).coerceAtLeast(2)

                val yPlane = planes[0]
                val uPlane = planes[1]
                val vPlane = planes[2]
                val yBuf = yPlane.buffer
                val uBuf = uPlane.buffer
                val vBuf = vPlane.buffer

                // Bulk copy each plane into a reusable ByteArray to avoid millions of JNI buffer.get(idx) calls
                val yLen = yBuf.remaining()
                val uLen = uBuf.remaining()
                val vLen = vBuf.remaining()
                if (reusableYBytes.size < yLen) reusableYBytes = ByteArray(yLen)
                if (reusableUBytes.size < uLen) reusableUBytes = ByteArray(uLen)
                if (reusableVBytes.size < vLen) reusableVBytes = ByteArray(vLen)
                yBuf.get(reusableYBytes, 0, yLen)
                uBuf.get(reusableUBytes, 0, uLen)
                vBuf.get(reusableVBytes, 0, vLen)

                val yArr = reusableYBytes
                val uArr = reusableUBytes
                val vArr = reusableVBytes
                val yRowStride = yPlane.rowStride
                val yPixStride = yPlane.pixelStride
                val uRowStride = uPlane.rowStride
                val uPixStride = uPlane.pixelStride
                val vRowStride = vPlane.rowStride
                val vPixStride = vPlane.pixelStride

                val pixelCount = outW * outH
                if (reusablePixels.size < pixelCount) {
                    reusablePixels = IntArray(pixelCount)
                }
                val pixels = reusablePixels

                val cropLeft = crop.left
                val cropTop = crop.top
                val yMaxIdx = yLen - 1
                val uMaxIdx = uLen - 1
                val vMaxIdx = vLen - 1

                var outIdx = 0
                for (oy in 0 until outH) {
                    val sy = cropTop + oy * step
                    val yRowOffset = sy * yRowStride
                    val uvY = sy shr 1
                    val uRowOffset = uvY * uRowStride
                    val vRowOffset = uvY * vRowStride

                    if (step == 1 && yPixStride == 1 && uPixStride == 2 && vPixStride == 2) {
                        // Fast path for standard NV12/NV21 semi-planar hardware decoder output
                        var yIndex = yRowOffset + cropLeft
                        var uvIndexBase = cropLeft shr 1
                        var sx = cropLeft
                        var uIndex = uRowOffset + (uvIndexBase shl 1)
                        var vIndex = vRowOffset + (uvIndexBase shl 1)
                        for (ox in 0 until outW) {
                            val yRaw = if (yIndex <= yMaxIdx) yArr[yIndex].toInt() and 0xFF else 16
                            val uRaw = if (uIndex <= uMaxIdx) uArr[uIndex].toInt() and 0xFF else 128
                            val vRaw = if (vIndex <= vMaxIdx) vArr[vIndex].toInt() and 0xFF else 128
                            val y = yRaw - 16
                            val u = uRaw - 128
                            val v = vRaw - 128
                            val yVal = if (y < 0) 0 else y * 1192
                            var r = (yVal + 1634 * v) shr 10
                            var g = (yVal - 833 * v - 400 * u) shr 10
                            var b = (yVal + 2066 * u) shr 10
                            if (r < 0) r = 0 else if (r > 255) r = 255
                            if (g < 0) g = 0 else if (g > 255) g = 255
                            if (b < 0) b = 0 else if (b > 255) b = 255
                            pixels[outIdx++] = -0x1000000 or (r shl 16) or (g shl 8) or b
                            yIndex++
                            if ((sx and 1) == 1) {
                                uIndex += 2
                                vIndex += 2
                            }
                            sx++
                        }
                    } else {
                        for (ox in 0 until outW) {
                            val sx = cropLeft + ox * step
                            val yIndex = (yRowOffset + sx * yPixStride).coerceIn(0, yMaxIdx)
                            val uvX = sx shr 1
                            val uIndex = (uRowOffset + uvX * uPixStride).coerceIn(0, uMaxIdx)
                            val vIndex = (vRowOffset + uvX * vPixStride).coerceIn(0, vMaxIdx)

                            val y = (yArr[yIndex].toInt() and 0xFF) - 16
                            val u = (uArr[uIndex].toInt() and 0xFF) - 128
                            val v = (vArr[vIndex].toInt() and 0xFF) - 128

                            val yVal = if (y < 0) 0 else y * 1192
                            var r = (yVal + 1634 * v) shr 10
                            var g = (yVal - 833 * v - 400 * u) shr 10
                            var b = (yVal + 2066 * u) shr 10

                            if (r < 0) r = 0 else if (r > 255) r = 255
                            if (g < 0) g = 0 else if (g > 255) g = 255
                            if (b < 0) b = 0 else if (b > 255) b = 255

                            pixels[outIdx++] = -0x1000000 or (r shl 16) or (g shl 8) or b
                        }
                    }
                }

                var baseBmp = reusableBaseBitmap
                if (baseBmp == null || baseBmp.isRecycled || baseBmp.width != outW || baseBmp.height != outH) {
                    baseBmp?.recycle()
                    baseBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    reusableBaseBitmap = baseBmp
                }
                baseBmp.setPixels(pixels, 0, outW, 0, 0, outW, outH)

                val normRot = ((rotationDeg % 360) + 360) % 360
                if (normRot != 0) {
                    val swap = normRot == 90 || normRot == 270
                    val rotW = if (swap) outH else outW
                    val rotH = if (swap) outW else outH
                    var rotBmp = reusableRotatedBitmap
                    if (rotBmp == null || rotBmp.isRecycled || rotBmp.width != rotW || rotBmp.height != rotH) {
                        rotBmp?.recycle()
                        rotBmp = Bitmap.createBitmap(rotW, rotH, Bitmap.Config.ARGB_8888)
                        reusableRotatedBitmap = rotBmp
                        reusableRotateCanvas = android.graphics.Canvas(rotBmp)
                    }
                    val rotCanvas = reusableRotateCanvas ?: android.graphics.Canvas(rotBmp).also { reusableRotateCanvas = it }
                    reusableRotateMatrix.reset()
                    reusableRotateMatrix.postTranslate(-outW * 0.5f, -outH * 0.5f)
                    reusableRotateMatrix.postRotate(normRot.toFloat())
                    reusableRotateMatrix.postTranslate(rotW * 0.5f, rotH * 0.5f)
                    rotCanvas.drawBitmap(baseBmp, reusableRotateMatrix, reusablePaint)
                    rotBmp
                } else {
                    baseBmp
                }
            } catch (_: Throwable) {
                null
            }
        }

        private fun openCodec(initialSeekMs: Long): Boolean {
            val file = File(path)
            if (!file.exists() || file.length() <= 0L) return false
            return runCatching {
                val ext = MediaExtractor().apply { setDataSource(path) }
                var videoTrack = -1
                var fmt: MediaFormat? = null
                for (i in 0 until ext.trackCount) {
                    val f = ext.getTrackFormat(i)
                    if (f.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("video/")) {
                        videoTrack = i
                        fmt = f
                        break
                    }
                }
                if (videoTrack < 0 || fmt == null) {
                    ext.release()
                    return false
                }
                ext.selectTrack(videoTrack)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: run {
                    ext.release()
                    return false
                }
                rotationDeg = if (fmt.containsKey(MediaFormat.KEY_ROTATION)) {
                    fmt.getInteger(MediaFormat.KEY_ROTATION)
                } else {
                    0
                }
                fmt.setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
                )
                val dec = MediaCodec.createDecoderByType(mime)
                dec.configure(fmt, null, null, 0)
                dec.start()
                if (initialSeekMs > 0L) {
                    ext.seekTo(initialSeekMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                }
                extractor = ext
                codec = dec
                inputDone = false
                lastDecodedPtsMs = -1L
                true
            }.getOrDefault(false)
        }

        @Synchronized
        fun release() {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor?.release() }
            codec = null
            extractor = null
            lastBitmap = null
            reusableRotateCanvas = null
            reusableBaseBitmap?.let { if (!it.isRecycled) it.recycle() }
            reusableRotatedBitmap?.let { if (!it.isRecycled) it.recycle() }
            reusableBaseBitmap = null
            reusableRotatedBitmap = null
            reusableYBytes = ByteArray(0)
            reusableUBytes = ByteArray(0)
            reusableVBytes = ByteArray(0)
            reusablePixels = IntArray(0)
            lastDecodedPtsMs = -1L
        }
    }

    fun beginExportSession(maxSidePx: Int = 1080) {
        endExportSession()
        exportMaxSidePx = maxSidePx.coerceIn(256, 1920)
    }

    fun endExportSession() {
        exportDecoders.values.forEach { it.release() }
        exportDecoders.clear()
    }

    fun getPreviewFrame(
        path: String,
        localTimeMs: Long,
        isPlaying: Boolean,
        isReversed: Boolean,
        speed: Float = 1.0f
    ): Bitmap? {
        val session = sessions.computeIfAbsent(path) { ClipDecoderSession(it) }
        return session.getImmediateBitmap(localTimeMs, isPlaying, isReversed, speed)
    }

    fun getExportFrameBlocking(path: String, localTimeMs: Long): Bitmap? {
        val sequential = exportDecoders.computeIfAbsent(path) {
            SequentialExportDecoder(it, exportMaxSidePx)
        }
        sequential.getFrameAt(localTimeMs)?.let { return it }
        val session = sessions.computeIfAbsent(path) { ClipDecoderSession(it) }
        return session.decodeExactBlocking(localTimeMs, maxSide = exportMaxSidePx)
    }

    fun primeVideo(path: String, localTimeMs: Long = 0L) {
        val session = sessions.computeIfAbsent(path) { ClipDecoderSession(it) }
        session.primeFrame(localTimeMs)
    }

    fun pauseAll() {
        sessions.values.forEach { it.pause() }
    }

    fun invalidatePath(path: String?) {
        if (path == null) return
        sessions.remove(path)?.release()
        exportDecoders.remove(path)?.release()
    }

    fun retainOnlyPaths(activePaths: Set<String>) {
        val stale = sessions.keys.filter { it !in activePaths }
        stale.forEach { path -> sessions.remove(path)?.release() }
    }

    fun releaseAll() {
        endExportSession()
        sessions.values.forEach { it.release() }
        sessions.clear()
    }

    fun shutdown() {
        releaseAll()
        poolScope.cancel()
    }
}

