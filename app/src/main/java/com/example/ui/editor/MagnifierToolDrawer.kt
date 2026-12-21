package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.AnimatedFrameRenderer
import com.example.model.AnimatedFrameConfig
import com.example.model.AnimatedFrameStyle
import com.example.model.MagnifierConfig
import com.example.model.MagnifierLensShape
import com.example.model.TimelineClip
import com.example.ui.icons.StudioIcons
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Inline Magnifier Loupe Inspector with optical Zoom & Lens Size sliders,
 * Circle / Square / Rounded Square lens shapes, and all 7 Animated Lens Frame Decorations
 * with interactive color-variant swatches.
 */
@Composable
fun MagnifierToolDrawer(
    selectedClip: TimelineClip,
    cardBg: Color,
    onUpdateMagnifier: ((MagnifierConfig) -> MagnifierConfig) -> Unit,
    onAddAnotherMagnifier: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mag = selectedClip.magnifier ?: MagnifierConfig()
    val currentFrameStyle = mag.frame?.style
    val currentColorIdx = mag.frame?.colorVariantIndex ?: 0

    var animTimeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(48L)
            animTimeMs += 48L
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("magnifier_tool_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header: Title + Drag hint + Add Another + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = StudioIcons.ZoomIn,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = "Magnifier Loupe · ${String.format(Locale.US, "%.1fx", mag.zoomFactor)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Drag the lens directly on preview to move",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = onAddAnotherMagnifier,
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF38BDF8).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("magnify_add_another")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(StudioIcons.Plus, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                            Text(
                                text = "New",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF38BDF8)
                            )
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(30.dp).testTag("magnify_close_drawer")
                    ) {
                        Icon(StudioIcons.X, contentDescription = "Close magnifier panel", modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Lens Shape Selector (Circle / Square / Rounded Square)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Lens:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MagnifierLensShape.entries.forEach { shape ->
                    val selected = mag.lensShape == shape
                    Surface(
                        onClick = {
                            onUpdateMagnifier { cur ->
                                cur.copy(
                                    lensShape = shape,
                                    frame = cur.frame?.copy(shape = shape.toFrameShape())
                                )
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) Color(0xFF38BDF8).copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) Color(0xFF38BDF8) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("magnify_shape_${shape.name.lowercase()}")
                    ) {
                        Text(
                            text = shape.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color(0xFF38BDF8) else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Compact Dual Sliders: Zoom Magnification (1.2x - 4.0x) & Lens Size (16% - 54%)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Zoom", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = String.format(Locale.US, "%.1fx", mag.zoomFactor),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8)
                        )
                    }
                    Slider(
                        value = mag.zoomFactor,
                        onValueChange = { z -> onUpdateMagnifier { it.copy(zoomFactor = z) } },
                        valueRange = 1.2f..4.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF38BDF8),
                            activeTrackColor = Color(0xFF38BDF8)
                        ),
                        modifier = Modifier.height(28.dp).testTag("magnify_zoom_slider")
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Size", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${(mag.lensSizeFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = mag.lensSizeFraction,
                        onValueChange = { sz -> onUpdateMagnifier { it.copy(lensSizeFraction = sz) } },
                        valueRange = 0.16f..0.54f,
                        modifier = Modifier.height(28.dp).testTag("magnify_size_slider")
                    )
                }
            }

            // Animated Lens Frame Decorations Picker (Clean Glass + All 7 Animated Frames)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Animated Lens Frame",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (currentFrameStyle != null) {
                    // Interactive Color-Variant Swatches for the currently attached Animated Lens Frame
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        currentFrameStyle.variantSwatches.forEachIndexed { idx, hex ->
                            val activeSwatch = idx == currentColorIdx
                            Box(
                                modifier = Modifier
                                    .size(if (activeSwatch) 18.dp else 14.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (activeSwatch) 2.dp else 1.dp,
                                        color = if (activeSwatch) Color.White else Color.White.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateMagnifier { cur ->
                                            cur.copy(
                                                frame = (cur.frame ?: AnimatedFrameConfig(
                                                    style = currentFrameStyle,
                                                    shape = cur.lensShape.toFrameShape()
                                                )).copy(colorVariantIndex = idx)
                                            )
                                        }
                                    }
                                    .testTag("magnify_frame_swatch_$idx")
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Option 0: Clean Glass (No Animated Frame)
                val isNone = currentFrameStyle == null
                Surface(
                    onClick = { onUpdateMagnifier { it.copy(frame = null) } },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isNone) MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        if (isNone) 1.5.dp else 1.dp,
                        if (isNone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .width(66.dp)
                        .testTag("magnify_frame_none")
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(
                                    when (mag.lensShape) {
                                        MagnifierLensShape.CIRCLE -> CircleShape
                                        MagnifierLensShape.SQUARE -> RoundedCornerShape(4.dp)
                                        MagnifierLensShape.ROUNDED_SQUARE -> RoundedCornerShape(11.dp)
                                    }
                                )
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0x5538BDF8), Color(0xFF1E293B))
                                    )
                                )
                                .border(
                                    1.5.dp,
                                    Color.White.copy(alpha = 0.8f),
                                    when (mag.lensShape) {
                                        MagnifierLensShape.CIRCLE -> CircleShape
                                        MagnifierLensShape.SQUARE -> RoundedCornerShape(4.dp)
                                        MagnifierLensShape.ROUNDED_SQUARE -> RoundedCornerShape(11.dp)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = StudioIcons.ZoomIn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Clean",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            fontWeight = if (isNone) FontWeight.Bold else FontWeight.Medium,
                            color = if (isNone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                // All 7 Animated Frame Decorations with live animated mini preview matching the current lens shape!
                AnimatedFrameStyle.entries.forEach { style ->
                    val selected = currentFrameStyle == style
                    val previewColorIdx = if (selected) currentColorIdx else 0
                    Surface(
                        onClick = {
                            onUpdateMagnifier { cur ->
                                cur.copy(
                                    frame = AnimatedFrameConfig(
                                        style = style,
                                        colorVariantIndex = if (cur.frame?.style == style) cur.frame.colorVariantIndex else 0,
                                        shape = cur.lensShape.toFrameShape(),
                                        animationSpeed = 1.0f
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .width(74.dp)
                            .testTag("magnify_frame_${style.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawIntoCanvas { canvas ->
                                        AnimatedFrameRenderer.drawAnimatedFrame(
                                            canvas = canvas.nativeCanvas,
                                            config = AnimatedFrameConfig(
                                                style = style,
                                                colorVariantIndex = previewColorIdx,
                                                shape = mag.lensShape.toFrameShape(),
                                                animationSpeed = 1.0f
                                            ),
                                            width = size.width,
                                            height = size.height,
                                            timeMs = animTimeMs,
                                            insetFraction = 0.18f
                                        )
                                    }
                                }
                            }
                            Text(
                                text = style.label.substringBefore(" &").substringBefore(" Frame"),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
