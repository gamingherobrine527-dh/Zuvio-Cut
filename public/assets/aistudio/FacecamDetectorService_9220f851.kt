package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.model.DetectedCamCandidate
import com.example.model.NormalizedRect
import com.example.model.VideoMetadata
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.roundToInt

private const val TAG = "FacecamDetectorService"

class FacecamDetectorService {

    private val facecamSchema = Schema.obj(
        properties = mapOf(
            "detections" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(
                            description = "Short descriptive label such as 'Streamer Webcam Overlay' or 'Reaction Video Face'"
                        ),
                        "ymin" to Schema.double(
                            description = "Normalized top edge coordinate from 0.0 (top) to 1.0 (bottom)"
                        ),
                        "xmin" to Schema.double(
                            description = "Normalized left edge coordinate from 0.0 (left) to 1.0 (right)"
                        ),
                        "ymax" to Schema.double(
                            description = "Normalized bottom edge coordinate from 0.0 (top) to 1.0 (bottom)"
                        ),
                        "xmax" to Schema.double(
                            description = "Normalized right edge coordinate from 0.0 (left) to 1.0 (right)"
                        ),
                        "isPrimaryStreamerCam" to Schema.boolean(
                            description = "True for the single most likely main streamer webcam overlay box, false for other visible faces"
                        ),
                        "confidence" to Schema.double(
                            description = "Detection confidence between 0.0 and 1.0"
                        )
                    )
                ),
                description = "All visible webcam overlays and human faces detected in the 16:9 video frame"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = facecamSchema
                temperature = 0.1f
            }
        )
    }

    suspend fun probeVideoMetadata(context: Context, uri: Uri): VideoMetadata =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 1920
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 1080
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val displayName = resolveDisplayName(context, uri)

                VideoMetadata(
                    uri = uri,
                    displayName = displayName,
                    width = width,
                    height = height,
                    rotationDegrees = rotation,
                    durationMs = durationMs.coerceAtLeast(1000L)
                )
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

    suspend fun extractFrameAt(
        context: Context,
        uri: Uri,
        timeMs: Long,
        maxWidth: Int = 1024
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val timeUs = timeMs.coerceAtLeast(0L) * 1000L
            val rawFrame = retriever.getFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST
            ) ?: retriever.getFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: retriever.getFrameAtTime(0L)

            rawFrame?.let { frame ->
                if (frame.width > maxWidth && maxWidth > 0) {
                    val scale = maxWidth.toFloat() / frame.width.toFloat()
                    val targetHeight = (frame.height * scale).roundToInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(frame, maxWidth, targetHeight, true)
                    if (scaled !== frame) {
                        frame.recycle()
                    }
                    scaled
                } else {
                    frame
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract video frame at ${timeMs}ms", e)
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun extractFilmstripThumbnails(
        context: Context,
        uri: Uri,
        durationMs: Long,
        count: Int = 7
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(context, uri)
            val safeDuration = durationMs.coerceAtLeast(1000L)
            val safeCount = count.coerceIn(3, 10)
            for (i in 0 until safeCount) {
                val fraction = if (safeCount == 1) 0.5f else i.toFloat() / (safeCount - 1).toFloat()
                val timeUs = (safeDuration * fraction * 1000f).toLong().coerceAtLeast(0L)
                val raw = retriever.getFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: continue
                val targetW = 240
                val scale = targetW.toFloat() / raw.width.coerceAtLeast(1).toFloat()
                val targetH = (raw.height * scale).roundToInt().coerceAtLeast(1)
                val thumb = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                if (thumb !== raw) {
                    raw.recycle()
                }
                frames.add(thumb)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Filmstrip extraction partially failed", e)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
        frames
    }

    suspend fun detectFacecams(
        frameBitmap: Bitmap,
        dualMode: Boolean = false
    ): List<DetectedCamCandidate> =
        withContext(Dispatchers.IO) {
            try {
                val dualHint = if (dualMode) {
                    """
                    IMPORTANT (2 Face-Cams Mode): This clip may feature TWO streamers or co-hosts.
                    Carefully look across the ENTIRE frame for BOTH webcam boxes (for example: opposite corners, stacked vertically on the right or left edge, or side-by-side).
                    Return separate, non-overlapping bounding boxes for each distinct webcam/face so both Cam 1 and Cam 2 can be locked automatically.
                    """.trimIndent()
                } else {
                    ""
                }

                val promptText = """
                    Analyze this 16:9 video frame from a gaming, podcast, or reaction livestream clip.
                    Detect ALL visible webcam overlays (picture-in-picture streamer cameras) and any other visible human faces.
                    For each detection, return exact normalized bounding box coordinates [ymin, xmin, ymax, xmax] where:
                    - ymin and ymax are normalized vertically from 0.0 (top edge) to 1.0 (bottom edge)
                    - xmin and xmax are normalized horizontally from 0.0 (left edge) to 1.0 (right edge)
                    If there is a picture-in-picture webcam box (often in a corner or overlaid on gameplay/reaction content), tightly bound the full webcam overlay box and mark isPrimaryStreamerCam = true for the single main streamer's webcam.
                    If multiple faces or webcams appear (such as two co-streamers or a streamer reacting to another person's video), return every distinct visible face/webcam box so the user can assign them, marking the primary streamer's overlay as isPrimaryStreamerCam = true.
                    $dualHint
                    If no human face or webcam overlay is visible, return an empty detections array.
                """.trimIndent()

                val response = withTimeout(60_000L) {
                    model.generateContent(
                        content {
                            image(frameBitmap)
                            text(promptText)
                        }
                    )
                }

                val jsonString = response.text
                    ?: throw IllegalStateException("Gemini returned an empty response.")

                parseDetections(jsonString)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Facecam AI detection timed out", e)
                throw IllegalStateException("AI facecam scan timed out after 60 seconds. Tap Retry or select manually.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Facecam AI detection failed", e)
                throw IllegalStateException(
                    e.localizedMessage ?: "Gemini facecam detection failed. You can still select manually."
                )
            }
        }

    private fun parseDetections(jsonString: String): List<DetectedCamCandidate> {
        val root = JSONObject(jsonString)
        val array = root.optJSONArray("detections") ?: return emptyList()
        val parsed = mutableListOf<DetectedCamCandidate>()

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            var ymin = item.optDouble("ymin", 0.0).toFloat()
            var xmin = item.optDouble("xmin", 0.0).toFloat()
            var ymax = item.optDouble("ymax", 0.0).toFloat()
            var xmax = item.optDouble("xmax", 0.0).toFloat()

            // Handle defensive 0..1000 coordinate fallback if returned outside 0..1
            val maxCoord = maxOf(ymin, xmin, ymax, xmax)
            if (maxCoord > 1.5f) {
                ymin /= 1000f
                xmin /= 1000f
                ymax /= 1000f
                xmax /= 1000f
            }

            if (ymax <= ymin || xmax <= xmin) continue

            val rect = NormalizedRect(
                ymin = ymin,
                xmin = xmin,
                ymax = ymax,
                xmax = xmax
            ).clamped()

            val label = item.optString("label", "Detected Cam ${i + 1}").ifBlank {
                "Detected Cam ${i + 1}"
            }
            val isPrimary = item.optBoolean("isPrimaryStreamerCam", false)
            val confidence = item.optDouble("confidence", 0.75).toFloat().coerceIn(0f, 1f)

            parsed.add(
                DetectedCamCandidate(
                    id = "cam_$i",
                    label = label,
                    rect = rect,
                    isPrimaryStreamerCam = isPrimary,
                    confidence = confidence
                )
            )
        }

        val sorted = parsed.sortedWith(
            compareByDescending<DetectedCamCandidate> { it.isPrimaryStreamerCam }
                .thenByDescending { it.confidence }
        )

        // Spatial deduplication so Cam 1 and Cam 2 never receive overlapping duplicates
        val distinct = mutableListOf<DetectedCamCandidate>()
        for (candidate in sorted) {
            val overlapsExisting = distinct.any { existing -> existing.rect.iou(candidate.rect) > 0.50f }
            if (!overlapsExisting) {
                distinct.add(candidate)
            }
        }
        return distinct
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Streamer Clip.mp4"
        } catch (_: Exception) {
            "Streamer Clip.mp4"
        }
    }
}
