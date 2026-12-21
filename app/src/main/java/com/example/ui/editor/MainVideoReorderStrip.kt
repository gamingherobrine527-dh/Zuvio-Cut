package com.example.ui.editor

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.engine.FrameCompositor
import com.example.model.TimelineClip
import com.example.ui.theme.ZuvioCrimson
import kotlin.math.roundToInt

private fun formatReorderDuration(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val hundredths = (safe % 1000L) / 10L
    return "%d:%02d.%02d".format(mins, secs, hundredths)
}

/**
 * VN / CapCut-style theme-aware "Drag to reorder" mode for Main Video Track elements.
 *
 * - Strictly respects Zuvio Cut's active Light / Dark theme (never forces a black background).
 * - Collapses all main-track video/photo clips into compact rounded-square thumbnail tiles
 *   with duration badges (e.g., 1:33.80 / 0:05.00).
 * - Renders subtle empty dashed drop-slot placeholders between/beside tiles while dragging.
 * - Immediately commits the new order, recalculates contiguous timestamps, and exits on release.
 */
@Composable
fun MainVideoReorderStrip(
    clips: List<TimelineClip>,
    initialActiveClipId: String?,
    compositor: FrameCompositor,
    onCommitOrder: (List<String>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val tileSizeDp = 68.dp
    val tileGapDp = 12.dp
    val tilePitchPx = with(density) { (tileSizeDp + tileGapDp).toPx() }

    val orderedClips = remember(clips) {
        mutableStateListOf<TimelineClip>().apply { addAll(clips.sortedBy { it.startMs }) }
    }
    var draggingClipId by remember { mutableStateOf(initialActiveClipId) }
    var draggingIndex by remember {
        mutableIntStateOf(orderedClips.indexOfFirst { it.id == initialActiveClipId }.coerceAtLeast(0))
    }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var isCurrentlyDragging by remember { mutableStateOf(false) }

    val surfaceBg = MaterialTheme.colorScheme.surface
    val slotOutlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryTextColor = MaterialTheme.colorScheme.onSurface
    val accentColor = ZuvioCrimson

    BackHandler { onCancel() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("main_video_reorder_mode"),
        color = surfaceBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Subtle top row showing clip count & optional Done button (in case user released without dragging yet)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${orderedClips.size} clips on main track",
                    style = MaterialTheme.typography.labelMedium,
                    color = labelColor
                )
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onCommitOrder(orderedClips.map { it.id })
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("reorder_mode_done_btn")
                )
            }

            // Compact horizontal row of rounded-square thumbnail tiles with dashed drop-slot placeholders
            val rowScroll = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rowScroll, enabled = !isCurrentlyDragging)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(tileGapDp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                orderedClips.forEachIndexed { idx, clip ->
                    val isLifted = draggingClipId == clip.id && isCurrentlyDragging
                    val isHighlighted = draggingClipId == clip.id
                    val scale by animateFloatAsState(
                        targetValue = if (isLifted) 1.09f else 1f,
                        animationSpec = spring(stiffness = 500f, dampingRatio = 0.72f),
                        label = "reorder_tile_scale"
                    )

                    // Subtle empty dashed slot placeholder beside lifted item
                    Box(
                        modifier = Modifier
                            .size(tileSizeDp)
                            .zIndex(if (isLifted) 20f else 1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLifted) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRoundRect(
                                    color = slotOutlineColor,
                                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                    style = Stroke(
                                        width = 1.6.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                    )
                                )
                            }
                        }

                        var thumbBitmap by remember(clip.id, clip.mediaPath, clip.demoSceneId) {
                            mutableStateOf<Bitmap?>(null)
                        }
                        LaunchedEffect(clip.id, clip.mediaPath, clip.demoSceneId) {
                            val frames = compositor.filmstripCache.getFilmstripFrames(
                                clip = clip,
                                frameCount = 1,
                                thumbW = 144,
                                thumbH = 144
                            )
                            thumbBitmap = frames.firstOrNull()
                        }

                        Box(
                            modifier = Modifier
                                .offset {
                                    if (isLifted) IntOffset(dragOffsetX.roundToInt(), (-6).dp.roundToPx())
                                    else IntOffset.Zero
                                }
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .size(tileSizeDp)
                                .then(
                                    if (isLifted) {
                                        Modifier.shadow(12.dp, RoundedCornerShape(12.dp))
                                    } else Modifier
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    width = if (isHighlighted) 2.5.dp else 1.dp,
                                    color = if (isHighlighted) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .pointerInput(clip.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            draggingClipId = clip.id
                                            draggingIndex = orderedClips.indexOfFirst { it.id == clip.id }.coerceAtLeast(0)
                                            dragOffsetX = 0f
                                            isCurrentlyDragging = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetX += dragAmount.x
                                            val currentIdx = orderedClips.indexOfFirst { it.id == clip.id }
                                            if (currentIdx >= 0) {
                                                val shiftSlots = (dragOffsetX / tilePitchPx).roundToInt()
                                                if (shiftSlots != 0) {
                                                    val targetIdx = (currentIdx + shiftSlots)
                                                        .coerceIn(0, orderedClips.lastIndex)
                                                    if (targetIdx != currentIdx) {
                                                        val moved = orderedClips.removeAt(currentIdx)
                                                        orderedClips.add(targetIdx, moved)
                                                        draggingIndex = targetIdx
                                                        dragOffsetX -= (targetIdx - currentIdx) * tilePitchPx
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            isCurrentlyDragging = false
                                            dragOffsetX = 0f
                                            onCommitOrder(orderedClips.map { it.id })
                                        },
                                        onDragCancel = {
                                            isCurrentlyDragging = false
                                            dragOffsetX = 0f
                                        }
                                    )
                                }
                                .testTag("reorder_clip_tile_$idx")
                        ) {
                            val bmp = thumbBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = clip.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = primaryTextColor.copy(alpha = 0.7f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Order pill top-left
                            Surface(
                                color = Color.Black.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(bottomEnd = 6.dp),
                                modifier = Modifier.align(Alignment.TopStart)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }

                            // Duration badge bottom-center
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 4.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = formatReorderDuration(clip.durationMs),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Centered "Drag to reorder" caption matching the active Light / Dark theme
            Text(
                text = "Drag to reorder",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = labelColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drag_to_reorder_label")
            )
        }
    }
}
