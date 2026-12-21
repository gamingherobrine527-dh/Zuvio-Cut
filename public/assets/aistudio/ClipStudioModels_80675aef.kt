package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Normalized bounding box in image space where (0, 0) is top-left and (1, 1) is bottom-right.
 */
data class NormalizedRect(
    val ymin: Float,
    val xmin: Float,
    val ymax: Float,
    val xmax: Float
) {
    val width: Float get() = (xmax - xmin).coerceAtLeast(MIN_SIZE)
    val height: Float get() = (ymax - ymin).coerceAtLeast(MIN_SIZE)
    val centerX: Float get() = (xmin + xmax) * 0.5f
    val centerY: Float get() = (ymin + ymax) * 0.5f

    fun clamped(): NormalizedRect {
        val x1 = xmin.coerceIn(0f, 1f - MIN_SIZE)
        val y1 = ymin.coerceIn(0f, 1f - MIN_SIZE)
        val x2 = xmax.coerceIn(x1 + MIN_SIZE, 1f)
        val y2 = ymax.coerceIn(y1 + MIN_SIZE, 1f)
        return NormalizedRect(ymin = y1, xmin = x1, ymax = y2, xmax = x2)
    }

    fun translate(dx: Float, dy: Float): NormalizedRect {
        val w = width.coerceAtMost(1f)
        val h = height.coerceAtMost(1f)
        val newXmin = (xmin + dx).coerceIn(0f, 1f - w)
        val newYmin = (ymin + dy).coerceIn(0f, 1f - h)
        return NormalizedRect(
            ymin = newYmin,
            xmin = newXmin,
            ymax = (newYmin + h).coerceAtMost(1f),
            xmax = (newXmin + w).coerceAtMost(1f)
        )
    }

    fun contains(nx: Float, ny: Float, padding: Float = 0f): Boolean {
        return nx in (xmin - padding)..(xmax + padding) &&
            ny in (ymin - padding)..(ymax + padding)
    }

    /**
     * Adjusts this box around its center to strictly match [targetSlotAspect] in pixel space
     * given the source video's [videoAspectRatio] (width / height).
     */
    fun fittedToSlotAspect(
        targetSlotAspect: Float,
        videoAspectRatio: Float
    ): NormalizedRect {
        val safeVideoAspect = videoAspectRatio.coerceAtLeast(0.5f)
        val normAspect = (targetSlotAspect / safeVideoAspect).coerceIn(0.15f, 4.5f)
        val area = (width * height).coerceIn(MIN_SIZE * MIN_SIZE, 0.85f)
        var targetH = sqrt(area / normAspect)
        var targetW = targetH * normAspect
        return buildAspectLockedAround(centerX, centerY, targetW, targetH, normAspect)
    }

    /**
     * Returns an intuitive zoom factor (1.0x = widest crop, 4.0x = tightest face crop)
     * based on the box's current size relative to the maximum possible box at [normAspect].
     */
    fun computeZoomLevel(targetSlotAspect: Float, videoAspectRatio: Float): Float {
        val safeVideoAspect = videoAspectRatio.coerceAtLeast(0.5f)
        val normAspect = (targetSlotAspect / safeVideoAspect).coerceIn(0.15f, 4.5f)
        val maxH = min(1f, 1f / normAspect)
        val minH = max(MIN_SIZE, MIN_SIZE / normAspect).coerceAtMost(maxH)
        val curH = height.coerceIn(minH, maxH)
        val rawZoom = (maxH * 0.72f) / curH.coerceAtLeast(0.01f)
        return rawZoom.coerceIn(MIN_CAM_ZOOM, MAX_CAM_ZOOM)
    }

    /**
     * Scales this crop box around its center to match [zoomLevel] (1.0x..4.0x) while strictly
     * maintaining [targetSlotAspect] so faces are never stretched or squished.
     */
    fun withZoomLevel(
        zoomLevel: Float,
        targetSlotAspect: Float,
        videoAspectRatio: Float
    ): NormalizedRect {
        val safeVideoAspect = videoAspectRatio.coerceAtLeast(0.5f)
        val normAspect = (targetSlotAspect / safeVideoAspect).coerceIn(0.15f, 4.5f)
        val clampedZoom = zoomLevel.coerceIn(MIN_CAM_ZOOM, MAX_CAM_ZOOM)
        val maxH = min(1f, 1f / normAspect)
        val targetH = (maxH * 0.72f) / clampedZoom
        val targetW = targetH * normAspect
        return buildAspectLockedAround(centerX, centerY, targetW, targetH, normAspect)
    }

    /**
     * Computes Intersection-over-Union with another rect for deduplicating AI facecam detections.
     */
    fun iou(other: NormalizedRect): Float {
        val ix1 = max(xmin, other.xmin)
        val iy1 = max(ymin, other.ymin)
        val ix2 = min(xmax, other.xmax)
        val iy2 = min(ymax, other.ymax)
        val iw = (ix2 - ix1).coerceAtLeast(0f)
        val ih = (iy2 - iy1).coerceAtLeast(0f)
        val inter = iw * ih
        if (inter <= 0f) return 0f
        val union = (width * height) + (other.width * other.height) - inter
        return if (union > 0f) inter / union else 0f
    }

    companion object {
        const val MIN_SIZE = 0.08f
        const val MIN_CAM_ZOOM = 1.0f
        const val MAX_CAM_ZOOM = 4.0f

        val DEFAULT_TOP_RIGHT = NormalizedRect(
            ymin = 0.04f,
            xmin = 0.72f,
            ymax = 0.36f,
            xmax = 0.97f
        )

        val DEFAULT_CAM_2_TOP_LEFT = NormalizedRect(
            ymin = 0.04f,
            xmin = 0.03f,
            ymax = 0.36f,
            xmax = 0.28f
        )

        fun forPreset(preset: CamCornerPreset): NormalizedRect = when (preset) {
            CamCornerPreset.TOP_LEFT -> NormalizedRect(0.04f, 0.03f, 0.36f, 0.28f)
            CamCornerPreset.TOP_RIGHT -> NormalizedRect(0.04f, 0.72f, 0.36f, 0.97f)
            CamCornerPreset.BOTTOM_LEFT -> NormalizedRect(0.64f, 0.03f, 0.96f, 0.28f)
            CamCornerPreset.BOTTOM_RIGHT -> NormalizedRect(0.64f, 0.72f, 0.96f, 0.97f)
            CamCornerPreset.CENTER -> NormalizedRect(0.32f, 0.36f, 0.68f, 0.64f)
        }

        /**
         * Returns a clean opposite-corner fallback preset so Cam 2 never spawns on top of Cam 1.
         */
        fun oppositeCornerFallback(primary: NormalizedRect): NormalizedRect {
            val isRight = primary.centerX >= 0.5f
            val isBottom = primary.centerY >= 0.5f
            return when {
                isRight && !isBottom -> forPreset(CamCornerPreset.TOP_LEFT)
                !isRight && !isBottom -> forPreset(CamCornerPreset.TOP_RIGHT)
                isRight && isBottom -> forPreset(CamCornerPreset.BOTTOM_LEFT)
                else -> forPreset(CamCornerPreset.BOTTOM_RIGHT)
            }
        }

        /**
         * Builds an aspect-locked rect centered at (cx, cy) with desired (w, h), clamped inside [0, 1].
         */
        fun buildAspectLockedAround(
            cx: Float,
            cy: Float,
            desiredW: Float,
            desiredH: Float,
            normAspect: Float
        ): NormalizedRect {
            val safeAspect = normAspect.coerceIn(0.15f, 4.5f)
            val maxH = min(1f, 1f / safeAspect)
            val minH = max(MIN_SIZE, MIN_SIZE / safeAspect).coerceAtMost(maxH)
            val h = desiredH.coerceIn(minH, maxH)
            val w = (h * safeAspect).coerceIn(MIN_SIZE, 1f)
            val finalH = (w / safeAspect).coerceIn(MIN_SIZE, 1f)

            val x1 = (cx - w * 0.5f).coerceIn(0f, 1f - w)
            val y1 = (cy - finalH * 0.5f).coerceIn(0f, 1f - finalH)
            return NormalizedRect(
                ymin = y1,
                xmin = x1,
                ymax = (y1 + finalH).coerceAtMost(1f),
                xmax = (x1 + w).coerceAtMost(1f)
            )
        }

        /**
         * Builds an aspect-locked rect anchored at (anchorX, anchorY) stretching toward (dragX, dragY).
         * Used for both corner resizing and click-and-drag drawing of new manual crop boxes.
         */
        fun buildAspectLockedFromAnchor(
            anchorX: Float,
            anchorY: Float,
            dragX: Float,
            dragY: Float,
            normAspect: Float
        ): NormalizedRect {
            val safeAspect = normAspect.coerceIn(0.15f, 4.5f)
            val dirX = if (dragX >= anchorX) 1f else -1f
            val dirY = if (dragY >= anchorY) 1f else -1f

            val availW = if (dirX > 0f) (1f - anchorX) else anchorX
            val availH = if (dirY > 0f) (1f - anchorY) else anchorY

            val rawW = abs(dragX - anchorX)
            val rawH = abs(dragY - anchorY)

            // Fit to the dominant drag axis while locking normAspect = w / h
            var h = max(rawH, rawW / safeAspect)
            val maxH = min(availH, availW / safeAspect).coerceAtLeast(0.01f)
            val minH = max(MIN_SIZE, MIN_SIZE / safeAspect).coerceAtMost(maxH)
            h = h.coerceIn(minH, maxH)
            val w = (h * safeAspect).coerceIn(MIN_SIZE.coerceAtMost(availW), availW.coerceAtLeast(0.01f))
            val finalH = (w / safeAspect).coerceIn(MIN_SIZE.coerceAtMost(availH), availH.coerceAtLeast(0.01f))

            val x1 = if (dirX > 0f) anchorX else (anchorX - w)
            val y1 = if (dirY > 0f) anchorY else (anchorY - finalH)

            return NormalizedRect(
                ymin = y1.coerceIn(0f, 1f - MIN_SIZE),
                xmin = x1.coerceIn(0f, 1f - MIN_SIZE),
                ymax = (y1 + finalH).coerceIn(MIN_SIZE, 1f),
                xmax = (x1 + w).coerceIn(MIN_SIZE, 1f)
            )
        }
    }
}

enum class CamCornerPreset {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    CENTER
}

enum class FacecamMode {
    SINGLE,
    DUAL
}

enum class DualCamLayout {
    SIDE_BY_SIDE,
    STACKED
}

enum class ActiveCamSlot {
    CAM_1,
    CAM_2
}

enum class DualSelectionMode {
    AUTO,
    MANUAL
}

data class DetectedCamCandidate(
    val id: String,
    val label: String,
    val rect: NormalizedRect,
    val isPrimaryStreamerCam: Boolean,
    val confidence: Float
)

data class SplitScreenConfig(
    val facecamMode: FacecamMode = FacecamMode.SINGLE,
    val facecamRect: NormalizedRect = NormalizedRect.DEFAULT_TOP_RIGHT,
    val secondaryFacecamRect: NormalizedRect = NormalizedRect.DEFAULT_CAM_2_TOP_LEFT,
    val dualCamLayout: DualCamLayout = DualCamLayout.SIDE_BY_SIDE,
    val splitRatio: Float = 0.35f,
    val mainZoom: Float = 1.0f,
    val mainPanX: Float = 0f,
    val mainPanY: Float = 0f,
    val videoAspectRatio: Float = 16f / 9f
) {
    /**
     * Destination pixel aspect ratio (width / height) of each facecam slot in the 9:16 top section.
     */
    fun targetCamSlotAspect(): Float {
        val outAspect = 9f / 16f
        val topBandAspect = outAspect / splitRatio.coerceIn(0.25f, 0.45f)
        return when (facecamMode) {
            FacecamMode.SINGLE -> 1.0f
            FacecamMode.DUAL -> when (dualCamLayout) {
                DualCamLayout.SIDE_BY_SIDE -> topBandAspect * 0.5f
                DualCamLayout.STACKED -> topBandAspect * 2.0f
            }
        }
    }
}

data class EditorSnapshot(
    val config: SplitScreenConfig,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val isManuallyPinned: Boolean
)

data class VideoMetadata(
    val uri: Uri,
    val displayName: String,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val durationMs: Long
) {
    val uprightWidth: Int
        get() = if (rotationDegrees == 90 || rotationDegrees == 270) height else width

    val uprightHeight: Int
        get() = if (rotationDegrees == 90 || rotationDegrees == 270) width else height

    val aspectRatio: Float
        get() = if (uprightHeight > 0) uprightWidth.toFloat() / uprightHeight.toFloat() else 16f / 9f
}

enum class ExportResolution(
    val width: Int,
    val height: Int,
    val bitrateBps: Int,
    val fps: Int = 30
) {
    FHD_1080P(width = 1080, height = 1920, bitrateBps = 12_000_000),
    HD_720P(width = 720, height = 1280, bitrateBps = 6_000_000)
}

sealed interface AiDetectionState {
    data object Idle : AiDetectionState
    data object Detecting : AiDetectionState
    data class Success(
        val candidates: List<DetectedCamCandidate>,
        val selectedCandidateId: String?
    ) : AiDetectionState
    data class Error(val message: String) : AiDetectionState
}

sealed interface ExportState {
    data object Idle : ExportState
    data class Configuring(val resolution: ExportResolution) : ExportState
    data class Exporting(
        val resolution: ExportResolution,
        val progress: Float,
        val stageLabel: String
    ) : ExportState
    data class Success(
        val outputUri: Uri,
        val displayName: String,
        val fileSizeBytes: Long,
        val resolution: ExportResolution
    ) : ExportState
    data class Error(val message: String) : ExportState
}

enum class StudioMode {
    IMPORT,
    EDITOR,
    PIN_CAM
}

data class ClipStudioUiState(
    val mode: StudioMode = StudioMode.IMPORT,
    val video: VideoMetadata? = null,
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val currentPositionMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val config: SplitScreenConfig = SplitScreenConfig(),
    val isManuallyPinned: Boolean = false,
    val aiState: AiDetectionState = AiDetectionState.Idle,
    val filmstripFrames: List<Bitmap> = emptyList(),
    val pinFrameBitmap: Bitmap? = null,
    val isLoadingPinFrame: Boolean = false,
    val draftCamRect: NormalizedRect = NormalizedRect.DEFAULT_TOP_RIGHT,
    val draftCam2Rect: NormalizedRect = NormalizedRect.DEFAULT_CAM_2_TOP_LEFT,
    val activeDraftCam: ActiveCamSlot = ActiveCamSlot.CAM_1,
    val dualSelectionMode: DualSelectionMode = DualSelectionMode.AUTO,
    val manualFallbackNotice: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val showFramingSheet: Boolean = false,
    val selectedExportResolution: ExportResolution = ExportResolution.FHD_1080P,
    val exportState: ExportState = ExportState.Idle
) {
    val trimmedDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)
}

fun formatTimecode(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (clamped % 1000L) / 100L
    return String.format("%02d:%02d.%d", minutes, seconds, tenths)
}

fun formatShortTime(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format("%02d:%02d", minutes, seconds)
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format("%.1f MB", mb)
}
