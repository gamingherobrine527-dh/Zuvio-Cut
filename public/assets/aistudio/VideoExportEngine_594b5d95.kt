package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.Matrix
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import androidx.core.content.FileProvider
import com.example.model.ExportResolution
import com.example.model.SplitScreenConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "VideoExportEngine"
private const val EGL_RECORDABLE_ANDROID = 0x3142
private const val CODEC_TIMEOUT_US = 10_000L

data class ExportResult(
    val outputUri: Uri,
    val displayName: String,
    val fileSizeBytes: Long
)

/**
 * Hardware-accelerated 9:16 MP4 exporter combining MediaExtractor, MediaCodec decoder/encoder,
 * offscreen EGL14 + SplitScreenGlRenderer (exact preview parity), and audio passthrough into MediaMuxer.
 */
class VideoExportEngine {

    suspend fun exportClip(
        context: Context,
        sourceUri: Uri,
        config: SplitScreenConfig,
        trimStartMs: Long,
        trimEndMs: Long,
        resolution: ExportResolution,
        onProgress: (Float, String) -> Unit
    ): ExportResult = withContext(Dispatchers.Default) {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val displayName = "ClipSplit_${resolution.height}p_$timestamp.mp4"
        val tempFile = File(exportsDir, displayName)

        try {
            onProgress(0.02f, "Preparing hardware encoder…")
            transcodeVideoAndMuxAudio(
                context = context,
                sourceUri = sourceUri,
                outputFile = tempFile,
                config = config,
                trimStartUs = trimStartMs.coerceAtLeast(0L) * 1000L,
                trimEndUs = trimEndMs.coerceAtLeast(trimStartMs + 500L) * 1000L,
                resolution = resolution,
                onProgress = onProgress
            )

            currentCoroutineContext().ensureActive()
            onProgress(0.95f, "Saving to gallery…")
            val finalUri = publishToGalleryOrShareableUri(context, tempFile, displayName)
            val fileSize = tempFile.length()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tempFile.delete()
            }
            onProgress(1.0f, "Export complete!")
            ExportResult(
                outputUri = finalUri,
                displayName = displayName,
                fileSizeBytes = fileSize
            )
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            Log.e(TAG, "Export failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Failed to export 9:16 MP4 video.")
        }
    }

    private suspend fun transcodeVideoAndMuxAudio(
        context: Context,
        sourceUri: Uri,
        outputFile: File,
        config: SplitScreenConfig,
        trimStartUs: Long,
        trimEndUs: Long,
        resolution: ExportResolution,
        onProgress: (Float, String) -> Unit
    ) {
        val videoExtractor = MediaExtractor()
        var audioExtractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        var encoderInputSurface: Surface? = null
        var decoderOutputSurface: Surface? = null
        var surfaceTexture: SurfaceTexture? = null
        var glRenderer: SplitScreenGlRenderer? = null
        var frameThread: HandlerThread? = null

        try {
            videoExtractor.setDataSource(context, sourceUri, null)

            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var videoInputFormat: MediaFormat? = null
            var audioInputFormat: MediaFormat? = null

            for (i in 0 until videoExtractor.trackCount) {
                val format = videoExtractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (videoTrackIndex < 0 && mime.startsWith("video/")) {
                    videoTrackIndex = i
                    videoInputFormat = format
                } else if (audioTrackIndex < 0 && mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioInputFormat = format
                }
            }

            if (videoTrackIndex < 0 || videoInputFormat == null) {
                throw IllegalStateException("No supported video track found in selected clip.")
            }

            val videoMime = videoInputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Missing video MIME type.")
            val durationUs = (trimEndUs - trimStartUs).coerceAtLeast(500_000L)

            // 1. Configure H.264 video encoder
            val encoderFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                resolution.width,
                resolution.height
            ).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, resolution.bitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, resolution.fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(encoderFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoderInputSurface = encoder.createInputSurface()
            encoder.start()

            // 2. Setup EGL14 offscreen context bound to encoder's input Surface
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                throw IllegalStateException("Unable to open EGL display.")
            }
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                throw IllegalStateException("Unable to initialize EGL14.")
            }

            val attribList = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL_RECORDABLE_ANDROID, 1,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0) ||
                configs[0] == null
            ) {
                throw IllegalStateException("Unable to find recordable RGB8888 EGLConfig.")
            }

            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(
                eglDisplay,
                configs[0],
                EGL14.EGL_NO_CONTEXT,
                contextAttribs,
                0
            )
            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay,
                configs[0],
                encoderInputSurface,
                surfaceAttribs,
                0
            )
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                throw IllegalStateException("eglMakeCurrent failed for export encoder surface.")
            }

            // 3. Initialize shared SplitScreenGlRenderer + SurfaceTexture on dedicated callback thread
            val renderer = SplitScreenGlRenderer()
            val textureId = renderer.initialize()
            glRenderer = renderer

            val frameSyncLock = Object()
            var frameAvailable = false

            val thread = HandlerThread("ClipSplitExportFrameThread").apply { start() }
            frameThread = thread
            val frameHandler = Handler(thread.looper)

            val st = SurfaceTexture(textureId).apply {
                setOnFrameAvailableListener({
                    synchronized(frameSyncLock) {
                        frameAvailable = true
                        frameSyncLock.notifyAll()
                    }
                }, frameHandler)
            }
            surfaceTexture = st
            decoderOutputSurface = Surface(st)

            // 4. Configure video decoder
            videoExtractor.selectTrack(videoTrackIndex)
            videoExtractor.seekTo(trimStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            decoder = MediaCodec.createDecoderByType(videoMime)
            decoder.configure(videoInputFormat, decoderOutputSurface, null, 0)
            decoder.start()

            // 5. Prepare muxer
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var muxerVideoTrack = -1
            var muxerAudioTrack = -1

            // Keep track of whether audio should be copied after video finishes
            val hasAudio = audioTrackIndex >= 0 && audioInputFormat != null

            val decoderBufferInfo = MediaCodec.BufferInfo()
            val encoderBufferInfo = MediaCodec.BufferInfo()
            val stMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

            var inputDone = false
            var decoderDone = false
            var encoderDone = false
            var lastRenderedPtsUs = -1L

            onProgress(0.06f, "Rendering 9:16 split-screen frames…")

            while (!encoderDone) {
                currentCoroutineContext().ensureActive()

                // Feed video decoder
                if (!inputDone) {
                    val inputIndex = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val inputBuffer = decoder.getInputBuffer(inputIndex)
                        val sampleSize = if (inputBuffer != null) {
                            videoExtractor.readSampleData(inputBuffer, 0)
                        } else -1

                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val sampleTimeUs = videoExtractor.sampleTime
                            decoder.queueInputBuffer(inputIndex, 0, sampleSize, sampleTimeUs, 0)
                            videoExtractor.advance()
                            // Allow slight buffer past trimEndUs for B-frame reordering
                            if (sampleTimeUs > trimEndUs + 300_000L) {
                                inputDone = true
                                val eosIdx = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                                if (eosIdx >= 0) {
                                    decoder.queueInputBuffer(
                                        eosIdx,
                                        0,
                                        0,
                                        0L,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                }
                            }
                        }
                    }
                }

                // Drain decoder -> render via OpenGL -> push to encoder
                var decoderOutputAvailable = !decoderDone
                while (decoderOutputAvailable) {
                    val outIndex = decoder.dequeueOutputBuffer(decoderBufferInfo, CODEC_TIMEOUT_US)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            decoderOutputAvailable = false
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            // Handled automatically by SurfaceTexture
                        }
                        outIndex >= 0 -> {
                            val isEos =
                                (decoderBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            val ptsUs = decoderBufferInfo.presentationTimeUs
                            val shouldRender =
                                decoderBufferInfo.size > 0 &&
                                    ptsUs in trimStartUs..trimEndUs &&
                                    ptsUs > lastRenderedPtsUs

                            if (shouldRender) {
                                synchronized(frameSyncLock) { frameAvailable = false }
                            }
                            decoder.releaseOutputBuffer(outIndex, shouldRender)

                            if (shouldRender) {
                                val received = synchronized(frameSyncLock) {
                                    val deadline = System.currentTimeMillis() + 2500L
                                    while (!frameAvailable) {
                                        val remaining = deadline - System.currentTimeMillis()
                                        if (remaining <= 0L) break
                                        frameSyncLock.wait(remaining)
                                    }
                                    frameAvailable
                                }
                                if (received) {
                                    st.updateTexImage()
                                    st.getTransformMatrix(stMatrix)
                                    renderer.drawFrame(
                                        outputWidth = resolution.width,
                                        outputHeight = resolution.height,
                                        transformMatrix = stMatrix,
                                        config = config
                                    )
                                    val outputPtsUs = (ptsUs - trimStartUs).coerceAtLeast(0L)
                                    EGLExt.eglPresentationTimeANDROID(
                                        eglDisplay,
                                        eglSurface,
                                        outputPtsUs * 1000L
                                    )
                                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                                    lastRenderedPtsUs = ptsUs

                                    val videoFraction =
                                        (outputPtsUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
                                    onProgress(
                                        0.06f + videoFraction * 0.78f,
                                        "Encoding ${resolution.height}p video (${(videoFraction * 100).toInt()}%)…"
                                    )
                                }
                            }

                            if (isEos || ptsUs > trimEndUs) {
                                decoderDone = true
                                decoderOutputAvailable = false
                                encoder.signalEndOfInputStream()
                            }
                        }
                    }

                    // Drain encoder buffers regularly so codec queues never stall
                    val drainedEos = drainEncoder(
                        encoder = encoder,
                        bufferInfo = encoderBufferInfo,
                        muxer = muxer,
                        muxerStarted = muxerStarted,
                        muxerVideoTrack = muxerVideoTrack,
                        onFormatChanged = { videoFormat ->
                            muxerVideoTrack = muxer.addTrack(videoFormat)
                            if (hasAudio && audioInputFormat != null) {
                                muxerAudioTrack = try {
                                    muxer.addTrack(audioInputFormat)
                                } catch (e: Exception) {
                                    Log.w(TAG, "Audio track incompatible with MP4 muxer, skipping audio", e)
                                    -1
                                }
                            }
                            muxer.start()
                            muxerStarted = true
                            muxerVideoTrack
                        }
                    )
                    if (drainedEos) {
                        encoderDone = true
                        break
                    }
                }

                // Final drain check after decoder signals EOS
                if (decoderDone && !encoderDone) {
                    val drainedEos = drainEncoder(
                        encoder = encoder,
                        bufferInfo = encoderBufferInfo,
                        muxer = muxer,
                        muxerStarted = muxerStarted,
                        muxerVideoTrack = muxerVideoTrack,
                        onFormatChanged = { videoFormat ->
                            muxerVideoTrack = muxer.addTrack(videoFormat)
                            if (hasAudio && audioInputFormat != null) {
                                muxerAudioTrack = try {
                                    muxer.addTrack(audioInputFormat)
                                } catch (e: Exception) {
                                    Log.w(TAG, "Audio track incompatible with MP4 muxer, skipping audio", e)
                                    -1
                                }
                            }
                            muxer.start()
                            muxerStarted = true
                            muxerVideoTrack
                        }
                    )
                    if (drainedEos) {
                        encoderDone = true
                    }
                }
            }

            // 6. Copy original audio samples within [trimStartUs, trimEndUs]
            if (muxerStarted && muxerAudioTrack >= 0) {
                currentCoroutineContext().ensureActive()
                onProgress(0.86f, "Muxing synchronized audio…")
                audioExtractor = MediaExtractor().apply {
                    setDataSource(context, sourceUri, null)
                    selectTrack(audioTrackIndex)
                    seekTo(trimStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }

                val maxInputSize = audioInputFormat?.let { fmt ->
                    if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                    } else 256 * 1024
                } ?: (256 * 1024)

                val audioBuf = ByteBuffer.allocate(maxInputSize.coerceAtLeast(128 * 1024))
                val audioInfo = MediaCodec.BufferInfo()
                var lastAudioPtsUs = -1L

                while (true) {
                    currentCoroutineContext().ensureActive()
                    audioBuf.clear()
                    val sampleSize = audioExtractor.readSampleData(audioBuf, 0)
                    if (sampleSize < 0) break

                    val sampleTimeUs = audioExtractor.sampleTime
                    if (sampleTimeUs > trimEndUs) break

                    if (sampleTimeUs >= trimStartUs) {
                        val rebasedPts = (sampleTimeUs - trimStartUs).coerceAtLeast(0L)
                        if (rebasedPts > lastAudioPtsUs) {
                            audioInfo.offset = 0
                            audioInfo.size = sampleSize
                            audioInfo.presentationTimeUs = rebasedPts
                            audioInfo.flags = extractorFlagsToBufferFlags(audioExtractor.sampleFlags)
                            muxer.writeSampleData(muxerAudioTrack, audioBuf, audioInfo)
                            lastAudioPtsUs = rebasedPts
                        }
                    }
                    audioExtractor.advance()
                }
            }
        } finally {
            try {
                videoExtractor.release()
            } catch (_: Exception) {
            }
            try {
                audioExtractor?.release()
            } catch (_: Exception) {
            }
            try {
                decoder?.stop()
                decoder?.release()
            } catch (_: Exception) {
            }
            try {
                encoder?.stop()
                encoder?.release()
            } catch (_: Exception) {
            }
            try {
                if (muxerStarted) {
                    muxer?.stop()
                }
                muxer?.release()
            } catch (_: Exception) {
            }
            try {
                glRenderer?.release()
            } catch (_: Exception) {
            }
            try {
                decoderOutputSurface?.release()
            } catch (_: Exception) {
            }
            try {
                surfaceTexture?.release()
            } catch (_: Exception) {
            }
            try {
                frameThread?.quitSafely()
            } catch (_: Exception) {
            }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, eglSurface)
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                }
                EGL14.eglTerminate(eglDisplay)
            }
            try {
                encoderInputSurface?.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        muxerStarted: Boolean,
        muxerVideoTrack: Int,
        onFormatChanged: (MediaFormat) -> Int
    ): Boolean {
        var started = muxerStarted
        var videoTrack = muxerVideoTrack
        while (true) {
            val outIndex = encoder.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> return false
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!started) {
                        videoTrack = onFormatChanged(encoder.outputFormat)
                        started = true
                    }
                }
                outIndex >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outIndex)
                    val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0

                    if (!isConfig && bufferInfo.size > 0 && encodedData != null && started && videoTrack >= 0) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(videoTrack, encodedData, bufferInfo)
                    }

                    encoder.releaseOutputBuffer(outIndex, false)
                    if (isEos) return true
                }
            }
        }
    }

    private fun extractorFlagsToBufferFlags(sampleFlags: Int): Int {
        var flags = 0
        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
            flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        }
        return flags
    }

    private fun publishToGalleryOrShareableUri(
        context: Context,
        tempFile: File,
        displayName: String
    ): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/ClipSplit"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore gallery entry.")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(tempFile).use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Could not open MediaStore output stream.")

                val readyValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(uri, readyValues, null, null)
                return uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            return FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
        }
    }
}
