package com.example.ui.editor

import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.dashboard.formatTimecode
import com.example.ui.theme.TimecodeTextStyle
import kotlin.math.abs
import kotlin.math.roundToInt

const val TIMELINE_MIN_PX_PER_SEC = 20f
const val TIMELINE_DEFAULT_PX_PER_SEC = 56f
const val TIMELINE_MAX_PX_PER_SEC = 300f

/**
 * Two-finger pinch-to-zoom modifier that ONLY activates when 2+ pointers are down,
 * leaving single-finger horizontal scroll, scrub, tap, and long-press drag completely conflict-free.
 */
fun Modifier.timelinePinchToZoom(
    pxPerSecond: Float,
    onZoomChange: (Float) -> Unit
): Modifier = composed {
    val latestZoom = rememberUpdatedState(pxPerSecond)
    val latestCallback = rememberUpdatedState(onZoomChange)
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var currentScale = latestZoom.value
            do {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val pressed = event.changes.count { it.pressed }
                if (pressed >= 2) {
                    val zoomDelta = event.calculateZoom()
                    if (zoomDelta.isFinite() && abs(zoomDelta - 1f) > 0.004f) {
                        currentScale = (currentScale * zoomDelta)
                            .coerceIn(TIMELINE_MIN_PX_PER_SEC, TIMELINE_MAX_PX_PER_SEC)
                        latestCallback.value(currentScale)
                        event.changes.forEach { it.consume() }
                    }
                } else {
                    currentScale = latestZoom.value
                }
            } while (event.changes.any { it.pressed })
        }
    }
}

/**
 * Compact `- / +` timeline zoom slider strip with 30fps frame-precision indicator.
 */
@Composable
fun TimelineZoomControlStrip(
    pxPerSecond: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val isFrameMode = pxPerSecond >= 110f
    val zoomMultiplier = pxPerSecond / TIMELINE_DEFAULT_PX_PER_SEC

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Mode / Reset Badge
        Surface(
            onClick = { onZoomChange(TIMELINE_DEFAULT_PX_PER_SEC) },
            shape = RoundedCornerShape(6.dp),
            color = if (isFrameMode) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            },
            border = BorderStroke(
                0.75.dp,
                if (isFrameMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.testTag("timeline_zoom_reset_btn")
        ) {
            Text(
                text = if (isFrameMode) "30fps ${String.format("%.1f", zoomMultiplier)}x" else "${String.format("%.1f", zoomMultiplier)}x",
                style = TimecodeTextStyle.copy(fontSize = 9.5.sp),
                fontWeight = FontWeight.Bold,
                color = if (isFrameMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Quick Zoom Out '-'
        Surface(
            onClick = { onZoomChange((pxPerSecond - 28f).coerceIn(TIMELINE_MIN_PX_PER_SEC, TIMELINE_MAX_PX_PER_SEC)) },
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .size(20.dp)
                .testTag("timeline_zoom_out_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Zoom out timeline",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Slider(
            value = pxPerSecond.coerceIn(TIMELINE_MIN_PX_PER_SEC, TIMELINE_MAX_PX_PER_SEC),
            onValueChange = { onZoomChange(it.coerceIn(TIMELINE_MIN_PX_PER_SEC, TIMELINE_MAX_PX_PER_SEC)) },
            valueRange = TIMELINE_MIN_PX_PER_SEC..TIMELINE_MAX_PX_PER_SEC,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .weight(1f)
                .height(22.dp)
                .testTag("timeline_zoom_slider")
        )

        // Quick Zoom In '+'
        Surface(
            onClick = { onZoomChange((pxPerSecond + 36f).coerceIn(TIMELINE_MIN_PX_PER_SEC, TIMELINE_MAX_PX_PER_SEC)) },
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .size(20.dp)
                .testTag("timeline_zoom_in_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Zoom in timeline",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Text(
            text = "${pxPerSecond.roundToInt()}px/s",
            style = TimecodeTextStyle.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(38.dp)
        )
    }
}

/**
 * High-performance Canvas timecode ruler that smoothly adapts to pinch-to-zoom scale:
 * - Macro (<38dp/s): 2s labels (00:00, 00:02)
 * - Standard (38..109dp/s): 1s labels (00:00, 00:01) + 0.5s ticks
 * - Frame Precision (110..219dp/s): 1s labels + 30fps sub-second frame labels (10f, 20f)
 * - Ultra Frame Zoom (>=220dp/s): 1s labels + 5f, 10f, 15f, 20f, 25f + single-frame notches
 */
@Composable
fun FrameAccurateTimeRulerCanvas(
    totalSeconds: Float,
    pxPerSecondDp: Float,
    playheadMs: Long,
    modifier: Modifier = Modifier,
    startPaddingDp: Dp = 0.dp,
    showWalkingPlayhead: Boolean = true
) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val frameLabelColor = MaterialTheme.colorScheme.primary
    val tickColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    val playheadColor = MaterialTheme.colorScheme.secondary

    val majorPaint = remember(labelColor) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = labelColor.toArgb()
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
        }
    }
    val framePaint = remember(frameLabelColor) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = frameLabelColor.toArgb()
            typeface = Typeface.MONOSPACE
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val pxPerSec = pxPerSecondDp.dp.toPx()
        val originX = startPaddingDp.toPx()
        val maxSec = totalSeconds.toInt().coerceAtLeast(1)
        majorPaint.textSize = 9.sp.toPx()
        framePaint.textSize = 8.2.sp.toPx()

        val majorStepSec = if (pxPerSecondDp < 36f) 2 else 1
        val show10f = pxPerSecondDp >= 110f
        val show5f = pxPerSecondDp >= 210f
        val showSingleFrameTicks = pxPerSecondDp >= 230f

        for (s in 0..maxSec) {
            val secX = originX + s * pxPerSec
            val isMajorLabel = (s % majorStepSec == 0)

            // Major second tick
            drawLine(
                color = tickColor,
                start = Offset(secX, size.height - if (isMajorLabel) 9.dp.toPx() else 5.dp.toPx()),
                end = Offset(secX, size.height),
                strokeWidth = if (isMajorLabel) 1.3.dp.toPx() else 0.9.dp.toPx()
            )
            if (isMajorLabel) {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        formatTimecode(s * 1000L),
                        secX + 2.dp.toPx(),
                        11.dp.toPx(),
                        majorPaint
                    )
                }
            }

            if (s < maxSec) {
                if (show10f) {
                    // 30fps sub-second frame markers: 10f, 20f (and 5f, 15f, 25f at high zoom)
                    val frameStep = if (show5f) 5 else 10
                    var f = frameStep
                    while (f < 30) {
                        val fx = secX + (f / 30f) * pxPerSec
                        drawLine(
                            color = frameLabelColor.copy(alpha = 0.65f),
                            start = Offset(fx, size.height - 7.dp.toPx()),
                            end = Offset(fx, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText(
                                "${f}f",
                                fx + 1.5.dp.toPx(),
                                11.dp.toPx(),
                                framePaint
                            )
                        }
                        f += frameStep
                    }
                    if (showSingleFrameTicks) {
                        for (sf in 1 until 30) {
                            if (sf % 5 == 0) continue
                            val sfx = secX + (sf / 30f) * pxPerSec
                            drawLine(
                                color = tickColor.copy(alpha = 0.35f),
                                start = Offset(sfx, size.height - 3.5.dp.toPx()),
                                end = Offset(sfx, size.height),
                                strokeWidth = 0.7.dp.toPx()
                            )
                        }
                    }
                } else if (pxPerSecondDp >= 38f) {
                    // Half-second minor notch
                    val halfX = secX + pxPerSec * 0.5f
                    drawLine(
                        color = tickColor.copy(alpha = 0.45f),
                        start = Offset(halfX, size.height - 4.5.dp.toPx()),
                        end = Offset(halfX, size.height),
                        strokeWidth = 0.9.dp.toPx()
                    )
                }
            }
        }

        if (showWalkingPlayhead) {
            // Crisp straight vertical playhead line
            val playheadX = originX + (playheadMs / 1000f) * pxPerSec
            drawLine(
                color = playheadColor,
                start = Offset(playheadX, 0f),
                end = Offset(playheadX, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}
