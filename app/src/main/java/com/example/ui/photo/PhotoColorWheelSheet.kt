package com.example.ui.photo

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.photo.PhotoStyleCatalog
import com.example.model.PhotoFillType
import com.example.model.VectorFillConfig
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val AccentViolet = Color(0xFF8B5CF6)

/**
 * Reusable Canva-style Color & Gradient Panel with:
 * - Solid Color tab: Rainbow Color Wheel (+), Eyedropper, Colors in this design, Default Solid Colors grid
 * - Gradients tab: Linear & Radial multi-stop presets + angle slider + custom stop color editing
 */
@Composable
fun PhotoColorAndGradientPanel(
    currentFill: VectorFillConfig,
    designColors: List<Long>,
    allowGradients: Boolean = true,
    onFillChange: (VectorFillConfig) -> Unit,
    onStartEyedropper: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTab by remember { mutableIntStateOf(if (currentFill.type == PhotoFillType.SOLID) 0 else 1) }
    var showColorWheel by remember { mutableStateOf(false) }
    var editingStopIndex by remember { mutableIntStateOf(-1) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (allowGradients) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubTabPill("Solid Color", selected = activeSubTab == 0, Modifier.weight(1f)) {
                    activeSubTab = 0
                }
                SubTabPill("Gradients", selected = activeSubTab == 1, Modifier.weight(1f)) {
                    activeSubTab = 1
                }
            }
        }

        if (activeSubTab == 0 || !allowGradients) {
            // Action row: Color Wheel (+) + Eyedropper + Hex preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, if (showColorWheel) AccentViolet else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable {
                            editingStopIndex = -1
                            showColorWheel = !showColorWheel
                        }
                        .testTag("photo_color_wheel_btn")
                ) {
                    Box(
                        modifier = Modifier.background(
                            Brush.sweepGradient(
                                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                            )
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, "Custom color wheel", tint = Color(0xFF111827), modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onStartEyedropper,
                        modifier = Modifier.testTag("photo_eyedropper_btn")
                    ) {
                        Icon(Icons.Rounded.Colorize, contentDescription = "Eyedropper pick color")
                    }
                }

                if (designColors.isNotEmpty()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Colors in this design",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(designColors) { argb ->
                                ColorSwatchCircle(
                                    argb = argb,
                                    selected = currentFill.type == PhotoFillType.SOLID && currentFill.solidColorArgb == argb,
                                    sizeDp = 30.dp,
                                    onClick = { onFillChange(VectorFillConfig(PhotoFillType.SOLID, argb)) }
                                )
                            }
                        }
                    }
                }
            }

            if (showColorWheel) {
                HsvColorWheelPicker(
                    initialArgb = if (editingStopIndex >= 0) {
                        currentFill.gradientStopsArgb.getOrElse(editingStopIndex) { currentFill.solidColorArgb }
                    } else {
                        currentFill.solidColorArgb
                    },
                    onColorChanged = { argb ->
                        if (editingStopIndex >= 0 && currentFill.type != PhotoFillType.SOLID) {
                            val updatedStops = currentFill.gradientStopsArgb.toMutableList()
                            if (editingStopIndex in updatedStops.indices) {
                                updatedStops[editingStopIndex] = argb
                                onFillChange(currentFill.copy(gradientStopsArgb = updatedStops))
                            }
                        } else {
                            onFillChange(VectorFillConfig(PhotoFillType.SOLID, argb))
                        }
                    }
                )
            }

            Text(
                text = "Default Solid Colors",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 6.dp)
            ) {
                items(PhotoStyleCatalog.defaultSolidColors) { argb ->
                    ColorSwatchCircle(
                        argb = argb,
                        selected = currentFill.type == PhotoFillType.SOLID && currentFill.solidColorArgb == argb,
                        sizeDp = 36.dp,
                        onClick = { onFillChange(VectorFillConfig(PhotoFillType.SOLID, argb)) }
                    )
                }
            }
        } else {
            // Gradients Tab
            val isRadial = currentFill.type == PhotoFillType.RADIAL_GRADIENT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SubTabPill("Linear", selected = !isRadial, Modifier.weight(1f)) {
                    val stops = currentFill.gradientStopsArgb.takeIf { it.size >= 2 } ?: listOf(0xFF6366F1L, 0xFFEC4899L)
                    onFillChange(currentFill.copy(type = PhotoFillType.LINEAR_GRADIENT, gradientStopsArgb = stops))
                }
                SubTabPill("Radial", selected = isRadial, Modifier.weight(1f)) {
                    val stops = currentFill.gradientStopsArgb.takeIf { it.size >= 2 } ?: listOf(0xFF6366F1L, 0xFFEC4899L)
                    onFillChange(currentFill.copy(type = PhotoFillType.RADIAL_GRADIENT, gradientStopsArgb = stops))
                }
            }

            if (!isRadial && currentFill.type == PhotoFillType.LINEAR_GRADIENT) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Angle ${currentFill.gradientAngleDeg.roundToInt()}°",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(68.dp)
                    )
                    Slider(
                        value = currentFill.gradientAngleDeg,
                        onValueChange = { onFillChange(currentFill.copy(gradientAngleDeg = it)) },
                        valueRange = 0f..360f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Custom Stop Color Pills
            val stops = currentFill.gradientStopsArgb.takeIf { it.size >= 2 } ?: listOf(0xFF6366F1L, 0xFFEC4899L)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Stops:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                stops.forEachIndexed { idx, argb ->
                    ColorSwatchCircle(
                        argb = argb,
                        selected = showColorWheel && editingStopIndex == idx,
                        sizeDp = 32.dp,
                        onClick = {
                            editingStopIndex = idx
                            showColorWheel = true
                        }
                    )
                }
            }

            if (showColorWheel && editingStopIndex in stops.indices) {
                HsvColorWheelPicker(
                    initialArgb = stops[editingStopIndex],
                    onColorChanged = { argb ->
                        val nextStops = stops.toMutableList()
                        nextStops[editingStopIndex] = argb
                        val t = if (currentFill.type == PhotoFillType.SOLID) PhotoFillType.LINEAR_GRADIENT else currentFill.type
                        onFillChange(currentFill.copy(type = t, gradientStopsArgb = nextStops))
                    }
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(PhotoStyleCatalog.gradientPresets) { preset ->
                    val brush = if (preset.type == PhotoFillType.LINEAR_GRADIENT) {
                        Brush.linearGradient(preset.stops.map { Color(it) })
                    } else {
                        Brush.radialGradient(preset.stops.map { Color(it) })
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                editingStopIndex = -1
                                showColorWheel = false
                                onFillChange(PhotoStyleCatalog.toFillConfig(preset))
                            }
                    ) {
                        Box(
                            modifier = Modifier.background(brush),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color.White,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HsvColorWheelPicker(
    initialArgb: Long,
    onColorChanged: (Long) -> Unit
) {
    val hsv = remember {
        FloatArray(3).also { AndroidColor.colorToHSV(initialArgb.toInt(), it) }
    }
    var hue by remember(initialArgb) { mutableFloatStateOf(hsv[0]) }
    var sat by remember(initialArgb) { mutableFloatStateOf(hsv[1]) }
    var value by remember(initialArgb) { mutableFloatStateOf(hsv[2]) }
    var hexInput by remember(initialArgb) { mutableStateOf(String.format("%06X", (initialArgb and 0xFFFFFFL).toInt())) }

    fun emit(h: Float, s: Float, v: Float) {
        hue = h; sat = s; value = v
        val argb = AndroidColor.HSVToColor(floatArrayOf(h, s, v)).toLong() and 0xFFFFFFFFL
        hexInput = String.format("%06X", (argb and 0xFFFFFFL).toInt())
        onColorChanged(argb)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(112.dp)
                .pointerInput(value) {
                    fun pickAt(pt: Offset) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val radius = min(cx, cy)
                        val dx = pt.x - cx
                        val dy = pt.y - cy
                        val angle = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 360.0) % 360.0
                        val s = (hypot(dx, dy) / radius).coerceIn(0f, 1f)
                        emit(angle.toFloat(), s, value)
                    }
                    detectTapGestures { pickAt(it) }
                }
                .pointerInput(value) {
                    detectDragGestures { ch, _ ->
                        ch.consume()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val radius = min(cx, cy)
                        val dx = ch.position.x - cx
                        val dy = ch.position.y - cy
                        val angle = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 360.0) % 360.0
                        val s = (hypot(dx, dy) / radius).coerceIn(0f, 1f)
                        emit(angle.toFloat(), s, value)
                    }
                }
        ) {
            val r = min(size.width, size.height) / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
                    center = c
                ),
                radius = r,
                center = c
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(Color.White, Color.Transparent), center = c, radius = r),
                radius = r,
                center = c
            )
            val rad = hue * (PI / 180.0)
            val indicator = Offset(c.x + (cos(rad) * sat * r).toFloat(), c.y + (sin(rad) * sat * r).toFloat())
            drawCircle(Color.White, radius = 8.dp.toPx(), center = indicator)
            drawCircle(Color.Black, radius = 8.dp.toPx(), center = indicator, style = Stroke(2.dp.toPx()))
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Brightness", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = value,
                onValueChange = { emit(hue, sat, it) },
                valueRange = 0.05f..1f
            )
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val cleaned = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                    hexInput = cleaned
                    if (cleaned.length == 6) {
                        val parsed = (0xFF000000L or cleaned.toLong(16))
                        val newHsv = FloatArray(3)
                        AndroidColor.colorToHSV(parsed.toInt(), newHsv)
                        hue = newHsv[0]; sat = newHsv[1]; value = newHsv[2]
                        onColorChanged(parsed)
                    }
                },
                prefix = { Text("#") },
                singleLine = true,
                label = { Text("Hex") },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun ColorSwatchCircle(
    argb: Long,
    selected: Boolean,
    sizeDp: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) AccentViolet else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    )
}

@Composable
internal fun SubTabPill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) AccentViolet else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
