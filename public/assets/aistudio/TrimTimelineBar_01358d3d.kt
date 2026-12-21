package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FacecamMode
import com.example.model.NormalizedRect
import com.example.model.formatShortTime
import com.example.model.formatTimecode
import com.example.ui.theme.FlowBlack
import com.example.ui.theme.FlowGlassBorder
import com.example.ui.theme.FlowGlassBorderSubtle
import com.example.ui.theme.FlowGlassFill
import com.example.ui.theme.FlowSurface
import com.example.ui.theme.FlowSurfaceElevated
import com.example.ui.theme.FlowTextSecondary
import com.example.ui.theme.FlowWhite
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class TimelineDragTarget {
    NONE,
    TRIM_START,
    TRIM_END,
    PLAYHEAD
}

/**
 * Dual-Track Visual Filmstrip Timeline matching the Canva layout (Track 1: Facecam / Dual Cams,
 * Track 2: Main Video) styled in Google Flow pure dark monochrome frosted glass.
 */
@Composable
fun TrimTimelineBar(
    currentPositionMs: Long,
    durationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    facecamRect: NormalizedRect,
    filmstripFrames: List<Bitmap>,
    onTrimDragStart: () -> Unit,
    onSeek: (Long) -> Unit,
    onTrimStartChange: (Long) -> Unit,
    onTrimEndChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    facecamMode: FacecamMode = FacecamMode.SINGLE,
    secondaryFacecamRect: NormalizedRect = NormalizedRect.DEFAULT_CAM_2_TOP_LEFT
) {
    val safeDuration = durationMs.coerceAtLeast(1000L)
    val latestDuration by rememberUpdatedState(safeDuration)
    val latestTrimStart by rememberUpdatedState(trimStartMs)
    val latestTrimEnd by rememberUpdatedState(trimEndMs)
    val latestOnTrimDragStart by rememberUpdatedState(onTrimDragStart)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnTrimStart by rememberUpdatedState(onTrimStartChange)
    val latestOnTrimEnd by rememberUpdatedState(onTrimEndChange)

    val imageBitmaps = remember(filmstripFrames) {
        filmstripFrames.filter { !it.isRecycled }.map { it.asImageBitmap() }
    }

    var activeTarget by remember { mutableStateOf(TimelineDragTarget.NONE) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("trim_timeline_scrubber"),
        shape = RoundedCornerShape(18.dp),
        color = FlowSurface,
        border = BorderStroke(1.dp, FlowGlassBorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Compact Timeline Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        contentDescription = null,
                        tint = FlowWhite,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.timeline_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = FlowWhite
                    )
                }

                Text(
                    text = "${formatTimecode(currentPositionMs)} / ${formatTimecode(safeDuration)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = FlowTextSecondary
                )
            }

            // Ruler Labels Row (aligned above the filmstrip column)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(38.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val steps = 4
                    for (i in 0..steps) {
                        val ms = (safeDuration * i) / steps
                        Text(
                            text = formatShortTime(ms),
                            style = MaterialTheme.typography.labelSmall,
                            color = FlowTextSecondary
                        )
                    }
                }
            }

            // Dual-Track Visual Filmstrips + Scrubbing / Trim Overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Track Badges (Circular frosted icons matching Google Flow style)
                Column(
                    modifier = Modifier
                        .width(38.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    TrackIconBadge(
                        icon = Icons.Outlined.Videocam,
                        contentDescription = stringResource(R.string.track_facecam_cd)
                    )
                    TrackIconBadge(
                        icon = Icons.Outlined.Movie,
                        contentDescription = stringResource(R.string.track_main_cd)
                    )
                }

                // Interactive Dual-Filmstrip & Playhead Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val frac = (offset.x / w).coerceIn(0f, 1f)
                                    val targetMs = (frac * latestDuration).toLong()
                                        .coerceIn(latestTrimStart, latestTrimEnd)
                                    latestOnSeek(targetMs)
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val startX = (latestTrimStart.toFloat() / latestDuration) * w
                                        val endX = (latestTrimEnd.toFloat() / latestDuration) * w
                                        val hitRadius = 22.dp.toPx()

                                        val distStart = abs(startOffset.x - startX)
                                        val distEnd = abs(startOffset.x - endX)

                                        activeTarget = when {
                                            distStart <= hitRadius && distStart <= distEnd -> {
                                                latestOnTrimDragStart()
                                                TimelineDragTarget.TRIM_START
                                            }
                                            distEnd <= hitRadius -> {
                                                latestOnTrimDragStart()
                                                TimelineDragTarget.TRIM_END
                                            }
                                            else -> {
                                                val frac = (startOffset.x / w).coerceIn(0f, 1f)
                                                val targetMs = (frac * latestDuration).toLong()
                                                    .coerceIn(latestTrimStart, latestTrimEnd)
                                                latestOnSeek(targetMs)
                                                TimelineDragTarget.PLAYHEAD
                                            }
                                        }
                                    },
                                    onDragEnd = { activeTarget = TimelineDragTarget.NONE },
                                    onDragCancel = { activeTarget = TimelineDragTarget.NONE },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val frac = (change.position.x / w).coerceIn(0f, 1f)
                                        val targetMs = (frac * latestDuration).toLong()

                                        when (activeTarget) {
                                            TimelineDragTarget.TRIM_START -> {
                                                latestOnTrimStart(targetMs)
                                                latestOnSeek(targetMs)
                                            }
                                            TimelineDragTarget.TRIM_END -> {
                                                latestOnTrimEnd(targetMs)
                                                latestOnSeek(targetMs)
                                            }
                                            TimelineDragTarget.PLAYHEAD -> {
                                                latestOnSeek(targetMs.coerceIn(latestTrimStart, latestTrimEnd))
                                            }
                                            TimelineDragTarget.NONE -> Unit
                                        }
                                    }
                                )
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val trackGap = 6.dp.toPx()
                        val trackH = (h - trackGap) / 2f
                        val trackCorner = CornerRadius(8.dp.toPx(), 8.dp.toPx())

                        // Track 1 background (Facecam)
                        drawRoundRect(
                            color = FlowSurfaceElevated,
                            topLeft = Offset(0f, 0f),
                            size = Size(w, trackH),
                            cornerRadius = trackCorner
                        )

                        // Track 2 background (Main Video)
                        drawRoundRect(
                            color = FlowSurfaceElevated,
                            topLeft = Offset(0f, trackH + trackGap),
                            size = Size(w, trackH),
                            cornerRadius = trackCorner
                        )

                        // Draw visual filmstrip thumbnails across both tracks
                        if (imageBitmaps.isNotEmpty()) {
                            val tileCount = imageBitmaps.size
                            val tileW = (w / tileCount).roundToInt().coerceAtLeast(1)
                            val track1HInt = trackH.roundToInt().coerceAtLeast(1)
                            val track2YInt = (trackH + trackGap).roundToInt()
                            val cam = facecamRect.clamped()
                            val cam2 = secondaryFacecamRect.clamped()

                            imageBitmaps.forEachIndexed { idx, img ->
                                val dstX = (idx * w / tileCount).roundToInt()
                                val dstW = if (idx == tileCount - 1) {
                                    (w.roundToInt() - dstX).coerceAtLeast(1)
                                } else {
                                    tileW
                                }

                                // Track 1: Facecam-cropped filmstrip frame (Single or Dual 50/50 split)
                                val srcCamX = (cam.xmin * img.width).roundToInt().coerceIn(0, img.width - 1)
                                val srcCamY = (cam.ymin * img.height).roundToInt().coerceIn(0, img.height - 1)
                                val srcCamW = ((cam.xmax - cam.xmin) * img.width).roundToInt()
                                    .coerceIn(1, img.width - srcCamX)
                                val srcCamH = ((cam.ymax - cam.ymin) * img.height).roundToInt()
                                    .coerceIn(1, img.height - srcCamY)

                                if (facecamMode == FacecamMode.DUAL && dstW >= 4) {
                                    val halfW = dstW / 2
                                    val srcCam2X = (cam2.xmin * img.width).roundToInt().coerceIn(0, img.width - 1)
                                    val srcCam2Y = (cam2.ymin * img.height).roundToInt().coerceIn(0, img.height - 1)
                                    val srcCam2W = ((cam2.xmax - cam2.xmin) * img.width).roundToInt()
                                        .coerceIn(1, img.width - srcCam2X)
                                    val srcCam2H = ((cam2.ymax - cam2.ymin) * img.height).roundToInt()
                                        .coerceIn(1, img.height - srcCam2Y)

                                    drawImage(
                                        image = img,
                                        srcOffset = IntOffset(srcCamX, srcCamY),
                                        srcSize = IntSize(srcCamW, srcCamH),
                                        dstOffset = IntOffset(dstX, 0),
                                        dstSize = IntSize(halfW.coerceAtLeast(1), track1HInt)
                                    )
                                    drawImage(
                                        image = img,
                                        srcOffset = IntOffset(srcCam2X, srcCam2Y),
                                        srcSize = IntSize(srcCam2W, srcCam2H),
                                        dstOffset = IntOffset(dstX + halfW, 0),
                                        dstSize = IntSize((dstW - halfW).coerceAtLeast(1), track1HInt)
                                    )
                                } else {
                                    drawImage(
                                        image = img,
                                        srcOffset = IntOffset(srcCamX, srcCamY),
                                        srcSize = IntSize(srcCamW, srcCamH),
                                        dstOffset = IntOffset(dstX, 0),
                                        dstSize = IntSize(dstW, track1HInt)
                                    )
                                }

                                // Track 2: Full main-video filmstrip frame
                                drawImage(
                                    image = img,
                                    srcOffset = IntOffset.Zero,
                                    srcSize = IntSize(img.width, img.height),
                                    dstOffset = IntOffset(dstX, track2YInt),
                                    dstSize = IntSize(dstW, track1HInt)
                                )

                                // Subtle dark hairline divider between filmstrip tiles
                                if (idx > 0) {
                                    drawLine(
                                        color = FlowBlack.copy(alpha = 0.55f),
                                        start = Offset(dstX.toFloat(), 0f),
                                        end = Offset(dstX.toFloat(), h),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }
                            }
                        }

                        // Subtle trim dimming outside [trimStartMs, trimEndMs]
                        val startFrac = (trimStartMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                        val endFrac = (trimEndMs.toFloat() / safeDuration).coerceIn(startFrac, 1f)
                        val startX = startFrac * w
                        val endX = endFrac * w

                        if (startX > 1f) {
                            drawRect(
                                color = FlowBlack.copy(alpha = 0.68f),
                                topLeft = Offset.Zero,
                                size = Size(startX, h)
                            )
                        }
                        if (endX < w - 1f) {
                            drawRect(
                                color = FlowBlack.copy(alpha = 0.68f),
                                topLeft = Offset(endX, 0f),
                                size = Size(w - endX, h)
                            )
                        }

                        // Clean monochrome frosted trim brackets
                        val handleW = 5.dp.toPx()
                        drawRoundRect(
                            color = FlowWhite.copy(alpha = 0.85f),
                            topLeft = Offset((startX - handleW / 2f).coerceAtLeast(0f), 0f),
                            size = Size(handleW, h),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                        drawRoundRect(
                            color = FlowWhite.copy(alpha = 0.85f),
                            topLeft = Offset((endX - handleW / 2f).coerceAtMost(w - handleW), 0f),
                            size = Size(handleW, h),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )

                        // Crisp white vertical playhead scrubber with circular caps
                        val playFrac = (currentPositionMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                        val playX = (playFrac * w).coerceIn(2.dp.toPx(), w - 2.dp.toPx())

                        drawLine(
                            color = FlowWhite,
                            start = Offset(playX, 0f),
                            end = Offset(playX, h),
                            strokeWidth = 2.dp.toPx()
                        )
                        drawCircle(
                            color = FlowWhite,
                            radius = 4.dp.toPx(),
                            center = Offset(playX, 3.dp.toPx())
                        )
                        drawCircle(
                            color = FlowWhite,
                            radius = 4.dp.toPx(),
                            center = Offset(playX, h - 3.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackIconBadge(
    icon: ImageVector,
    contentDescription: String
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(FlowGlassFill),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, FlowGlassBorder)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = FlowWhite,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
