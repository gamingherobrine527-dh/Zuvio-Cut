package com.example.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.UUID

data class ExtractedAudioResult(
    val title: String,
    val localPath: String,
    val durationMs: Long
)

/**
 * Local native Android microphone voice recorder writing AAC .m4a files to app-private storage.
 */
class VoiceRecorderController(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    val isRecording: Boolean get() = recorder != null

    fun startRecording(): Result<File> {
        stopAndReleaseInternal(deleteFile = true)
        val dir = File(context.filesDir, "media").apply { if (!exists()) mkdirs() }
        val file = File(dir, "voice_${UUID.randomUUID().toString().take(8)}.m4a")
        return runCatching {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            currentFile = file
            startedAtMs = System.currentTimeMillis()
            file
        }.onFailure {
            stopAndReleaseInternal(deleteFile = true)
        }
    }

    fun getNormalizedAmplitude(): Float {
        val rec = recorder ?: return 0f
        return runCatching {
            (rec.maxAmplitude / 18000f).coerceIn(0.05f, 1f)
        }.getOrDefault(0.1f)
    }

    fun getElapsedMs(): Long =
        if (recorder != null) (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L) else 0L

    fun stopRecording(): ExtractedAudioResult? {
        val file = currentFile ?: return null
        val elapsed = getElapsedMs().coerceAtLeast(1000L)
        val ok = runCatching {
            recorder?.stop()
            true
        }.getOrDefault(false)
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        currentFile = null

        if (!ok || !file.exists() || file.length() == 0L) {
            runCatching { file.delete() }
            return null
        }

        val durationMs = probeDuration(file.absolutePath) ?: elapsed
        return ExtractedAudioResult(
            title = "Voiceover ${formatShortStamp()}",
            localPath = file.absolutePath,
            durationMs = durationMs.coerceAtLeast(800L)
        )
    }

    fun cancelRecording() {
        stopAndReleaseInternal(deleteFile = true)
    }

    private fun stopAndReleaseInternal(deleteFile: Boolean) {
        runCatching { recorder?.stop() }
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        if (deleteFile) {
            runCatching { currentFile?.delete() }
        }
        currentFile = null
    }

    private fun probeDuration(path: String): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun formatShortStamp(): String {
        val secs = (System.currentTimeMillis() / 1000L) % 1000L
        return "#$secs"
    }
}

/**
 * Extracts the audio track from any user-picked MP4/MOV video locally using MediaExtractor + MediaMuxer
 * without uploading anything to a server.
 */
object VideoAudioExtractor {
    suspend fun extractAudioFromVideoUri(
        context: Context,
        videoUri: Uri
    ): Result<ExtractedAudioResult> = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "media").apply { if (!exists()) mkdirs() }
        val tempVideo = File(dir, "extract_src_${UUID.randomUUID().toString().take(8)}.mp4")
        val outAudio = File(dir, "extracted_audio_${UUID.randomUUID().toString().take(8)}.m4a")

        runCatching {
            context.contentResolver.openInputStream(videoUri)?.use { input ->
                FileOutputStream(tempVideo).use { output -> input.copyTo(output) }
            } ?: error("Could not read selected video")

            val extractor = MediaExtractor()
            var muxer: MediaMuxer? = null
            try {
                extractor.setDataSource(tempVideo.absolutePath)
                var audioTrackIndex = -1
                var audioFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        audioFormat = fmt
                        break
                    }
                }
                if (audioTrackIndex == -1 || audioFormat == null) {
                    error("This video has no audio track to extract.")
                }

                val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                    audioFormat.getLong(MediaFormat.KEY_DURATION)
                } else 6_000_000L

                val muxResult = runCatching {
                    extractor.selectTrack(audioTrackIndex)
                    muxer = MediaMuxer(outAudio.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                    val dstTrack = muxer!!.addTrack(audioFormat)
                    muxer!!.start()

                    val buffer = ByteBuffer.allocate(256 * 1024)
                    val info = MediaCodec.BufferInfo()
                    while (true) {
                        info.offset = 0
                        info.size = extractor.readSampleData(buffer, 0)
                        if (info.size < 0) break
                        info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                        info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else 0
                        muxer!!.writeSampleData(dstTrack, buffer, info)
                        extractor.advance()
                    }
                    muxer!!.stop()
                    true
                }.getOrDefault(false)

                val finalPath: String
                if (muxResult && outAudio.exists() && outAudio.length() > 1024L) {
                    tempVideo.delete()
                    finalPath = outAudio.absolutePath
                } else {
                    // Fallback: keep local file directly playable by MediaPlayer as DEVICE_AUDIO
                    runCatching { outAudio.delete() }
                    finalPath = tempVideo.absolutePath
                }

                ExtractedAudioResult(
                    title = "Extracted Audio ${UUID.randomUUID().toString().take(4).uppercase()}",
                    localPath = finalPath,
                    durationMs = (durationUs / 1000L).coerceAtLeast(1500L)
                )
            } finally {
                runCatching { extractor.release() }
                runCatching { muxer?.release() }
            }
        }
    }
}

/**
 * Lightweight preview player for auditioning remote Audius / Freesound streams or local saved audio
 * directly inside the Sounds & Audio drawer.
 */
class AudioAuditionPlayer {
    private var mediaPlayer: MediaPlayer? = null
    var activeId: String? = null
        private set

    fun togglePreview(id: String, sourcePathOrUrl: String, onStateChanged: (String?) -> Unit) {
        if (activeId == id) {
            stop()
            onStateChanged(null)
            return
        }
        stop()
        activeId = id
        onStateChanged(id)
        try {
            val mp = MediaPlayer().apply {
                setDataSource(sourcePathOrUrl)
                setOnPreparedListener { start() }
                setOnCompletionListener {
                    activeId = null
                    onStateChanged(null)
                }
                setOnErrorListener { _, _, _ ->
                    activeId = null
                    onStateChanged(null)
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            activeId = null
            onStateChanged(null)
        }
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.reset()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        activeId = null
    }
}
