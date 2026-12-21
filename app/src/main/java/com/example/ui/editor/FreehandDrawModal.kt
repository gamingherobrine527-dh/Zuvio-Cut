package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.FrameCompositor
import com.example.engine.VisualEffectsEngine
import com.example.model.DrawOverlayConfig
import com.example.model.DrawPenStyle
import com.example.model.DrawPoint
import com.example.model.DrawStroke
import com.example.model.ProjectTimeline
import kotlin.math.roundToInt

@Composable
fun FreehandDrawModal(
    timeline: ProjectTimeline,
    playheadMs: Long,
    compositor: FrameCompositor,
    onCommitDrawing: (List<DrawStroke>, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var penStyle by remember { mutableStateOf(DrawPenStyle.NEON_GLOW) }
    var colorArgb by remember { mutableLongStateOf(0xFFEC4899L) }
    var strokeWidthPx by remember { mutableFloatStateOf(14f) }
    var opacity by remember { mutableFloatStateOf(1.0f) }
    var animateReveal by remember { mutableStateOf(true) }

    val completedStrokes = remember { mutableStateListOf<DrawStroke>() }
    val activePoints = remember { mutableStateListOf<DrawPoint>() }
    var strokeRevision by remember { mutableIntStateOf(0) }

    val colorSwatches = listOf(
        0xFFFFFFFFL, 0xFFFFE600L, 0xFF4A8FD2L, 0xFFEC4899L,
        0xFF22D3EEL, 0xFFA855F7L, 0xFF10B981L, 0xFFF97316L, 0xFF0F172AL
    )
    val effectiveRatio = timeline.effectiveAspectRatio()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Brush, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Freehand Draw Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (completedStrokes.isNotEmpty()) {
                                    completedStrokes.removeAt(completedStrokes.lastIndex)
                                    strokeRevision++
                                }
                            },
                            enabled = completedStrokes.isNotEmpty(),
                            modifier = Modifier.testTag("draw_undo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo stroke")
                        }
                        IconButton(
                            onClick = {
                                completedStrokes.clear()
                                strokeRevision++
                            },
                            enabled = completedStrokes.isNotEmpty(),
                            modifier = Modifier.testTag("draw_clear_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear all strokes")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close draw modal")
                        }
                    }
                }

                // Live Frame + Interactive Vector Drawing Surface
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 1f
                    val canvasMod = if (effectiveRatio > containerRatio) {
                        Modifier.fillMaxWidth().aspectRatio(effectiveRatio)
                    } else {
                        Modifier.fillMaxHeight().aspectRatio(effectiveRatio)
                    }

                    Box(
                        modifier = canvasMod
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .pointerInput(penStyle, colorArgb, strokeWidthPx, opacity) {
                                detectDragGestures(
                                    onDragStart = { pos ->
                                        activePoints.clear()
                                        val nx = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        val ny = (pos.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        activePoints.add(DrawPoint(nx, ny))
                                        strokeRevision++
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val nx = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        val ny = (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        activePoints.add(DrawPoint(nx, ny))
                                        strokeRevision++
                                    },
                                    onDragEnd = {
                                        if (activePoints.size >= 2) {
                                            completedStrokes.add(
                                                DrawStroke(
                                                    points = activePoints.toList(),
                                                    penStyle = penStyle,
                                                    colorArgb = colorArgb,
                                                    strokeWidthPx = strokeWidthPx,
                                                    opacity = opacity
                                                )
                                            )
                                        }
                                        activePoints.clear()
                                        strokeRevision++
                                    },
                                    onDragCancel = {
                                        activePoints.clear()
                                        strokeRevision++
                                    }
                                )
                            }
                            .testTag("freehand_draw_canvas")
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            @Suppress("UNUSED_VARIABLE")
                            val rev = strokeRevision
                            drawIntoCanvas { canvas ->
                                // 1. Current timeline frame backdrop
                                compositor.renderFrame(
                                    canvas = canvas.nativeCanvas,
                                    width = size.width,
                                    height = size.height,
                                    timeline = timeline,
                                    playheadMs = playheadMs,
                                    beforeAfterSplitRatio = null
                                )
                                // 2. Live strokes preview
                                val allStrokes = if (activePoints.size >= 2) {
                                    completedStrokes + DrawStroke(
                                        points = activePoints.toList(),
                                        penStyle = penStyle,
                                        colorArgb = colorArgb,
                                        strokeWidthPx = strokeWidthPx,
                                        opacity = opacity
                                    )
                                } else completedStrokes.toList()

                                VisualEffectsEngine.drawFreehandStrokes(
                                    canvas = canvas.nativeCanvas,
                                    config = DrawOverlayConfig(strokes = allStrokes, animateReveal = false),
                                    width = size.width,
                                    height = size.height,
                                    revealProgress = 1f
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Pen Style Selector (Basic, Airbrush, Neon Glow, Dashed)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DrawPenStyle.entries.forEach { pen ->
                        FilterChip(
                            selected = penStyle == pen,
                            onClick = { penStyle = pen },
                            label = { Text(pen.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("draw_pen_${pen.name.lowercase()}")
                        )
                    }
                }

                // Color Picker Swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    colorSwatches.forEach { swatch ->
                        val picked = colorArgb == swatch
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.toInt()))
                                .border(
                                    width = if (picked) 3.dp else 1.dp,
                                    color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { colorArgb = swatch }
                        )
                    }
                }

                // Brush Size & Opacity Sliders
                CompactLabeledSlider("Pen Size", "${strokeWidthPx.roundToInt()}px", strokeWidthPx, 4f..42f) {
                    strokeWidthPx = it
                }
                CompactLabeledSlider("Opacity", "${(opacity * 100).roundToInt()}%", opacity, 0.15f..1f) {
                    opacity = it
                }

                // Animated Stroke Reveal + Confirm
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(
                            checked = animateReveal,
                            onCheckedChange = { animateReveal = it },
                            modifier = Modifier.testTag("draw_animate_reveal_switch")
                        )
                        Text("Animated Stroke Reveal", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onDismiss) { Text("Cancel") }
                        Button(
                            onClick = {
                                onCommitDrawing(completedStrokes.toList(), animateReveal)
                                onDismiss()
                            },
                            enabled = completedStrokes.isNotEmpty(),
                            modifier = Modifier.testTag("draw_commit_button")
                        ) {
                            Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Clip")
                        }
                    }
                }
            }
        }
    }
}
