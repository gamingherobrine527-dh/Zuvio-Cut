package com.example.ui.zuvio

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted

private val QuickMatteSwatches = listOf(
    0xFFE11D48L, // Crimson
    0xFF2563EBL, // Blue
    0xFF10B981L, // Emerald
    0xFFFACC15L, // Amber/Gold
    0xFF8B5CF6L, // Violet
    0xFF111827L, // Deep Slate
    0xFF06B6D4L, // Cyan
    0xFFF97316L  // Orange
)

private val QuickBorderSwatches = listOf(
    0xFFFFFFFFL,
    0xFF000000L,
    0xFFE11D48L,
    0xFFFACC15L,
    0xFF2563EBL,
    0xFF10B981L
)

private fun parseHexColorOrNull(raw: String): Long? {
    val clean = raw.trim().removePrefix("#").uppercase()
    val expanded = when (clean.length) {
        3 -> "${clean[0]}${clean[0]}${clean[1]}${clean[1]}${clean[2]}${clean[2]}"
        6 -> clean
        else -> return null
    }
    return runCatching {
        0xFF000000L or expanded.toLong(16)
    }.getOrNull()
}

private fun formatHexRgb(argb: Long): String {
    val rgb = argb and 0xFFFFFFL
    return "#%06X".format(rgb)
}

/**
 * Interactive Color Palette & Hex Picker dialog used by Stock Materials.
 * - Visual HSV Saturation/Value box + Hue rainbow bar
 * - Direct #RRGGBB / #RGB Hex input with live validation
 * - Solid Matte vs Solid Matte + Color Stroke / Border frame option
 */
@Composable
fun StockColorHexPickerDialog(
    initialColorArgb: Long = 0xFFE11D48L,
    onConfirm: (
        fillColorArgb: Long,
        hasBorder: Boolean,
        borderColorArgb: Long,
        borderWidthFraction: Float,
        label: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val initialHsv = remember(initialColorArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColorArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexText by remember { mutableStateOf(formatHexRgb(initialColorArgb)) }
    var hexError by remember { mutableStateOf(false) }

    var hasBorder by remember { mutableStateOf(false) }
    var borderColorArgb by remember { mutableLongStateOf(0xFFFFFFFFL) }
    var borderWidthFraction by remember { mutableFloatStateOf(0.04f) }

    val activeColorArgb = remember(hue, sat, value) {
        (android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL)
    }
    val activeColor = Color(activeColorArgb.toInt())

    fun applyArgb(argb: Long) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb.toInt(), hsv)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        hexText = formatHexRgb(argb)
        hexError = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(22.dp),
            color = ZuvioCharcoal,
            border = BorderStroke(1.dp, ZuvioBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Custom Color Matte",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ZuvioSilver
                        )
                        Text(
                            text = "Pick a shade or enter a Hex code",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("hex_picker_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close color picker",
                            tint = ZuvioSilver
                        )
                    }
                }

                // Saturation/Value Gradient Palette
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, ZuvioBorder, RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                sat = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                value = (1f - (offset.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                                hexText = formatHexRgb(
                                    android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL
                                )
                                hexError = false
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                sat = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                value = (1f - (change.position.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                                hexText = formatHexRgb(
                                    android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL
                                )
                                hexError = false
                            }
                        }
                ) {
                    val pureHueColor = remember(hue) {
                        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                    }
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                        )
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(
                            color = Color.White,
                            radius = 10.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.45f),
                            radius = 11.5.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }

                // Rainbow Hue Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .border(1.dp, ZuvioBorder, RoundedCornerShape(17.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                hue = ((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)) * 360f
                                hexText = formatHexRgb(
                                    android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL
                                )
                                hexError = false
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                hue = ((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)) * 360f
                                hexText = formatHexRgb(
                                    android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0xFFFFFFFFL
                                )
                                hexError = false
                            }
                        }
                ) {
                    val rainbow = remember {
                        listOf(
                            Color(0xFFFF0000),
                            Color(0xFFFFFF00),
                            Color(0xFF00FF00),
                            Color(0xFF00FFFF),
                            Color(0xFF0000FF),
                            Color(0xFFFF00FF),
                            Color(0xFFFF0000)
                        )
                    }
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(brush = Brush.horizontalGradient(rainbow))
                        val tx = (hue / 360f).coerceIn(0f, 1f) * size.width
                        drawCircle(
                            color = Color.White,
                            radius = 11.dp.toPx(),
                            center = Offset(tx, size.height * 0.5f),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.45f),
                            radius = 12.5.dp.toPx(),
                            center = Offset(tx, size.height * 0.5f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }

                // Live Preview + Hex Input Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 9:16 mini matte preview
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .aspectRatio(9f / 16f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(activeColor)
                            .then(
                                if (hasBorder) {
                                    Modifier.border(
                                        width = (1.5f + borderWidthFraction * 36f).dp,
                                        color = Color(borderColorArgb.toInt()),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                } else {
                                    Modifier.border(1.dp, ZuvioBorder, RoundedCornerShape(8.dp))
                                }
                            )
                    )

                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { input ->
                            val filtered = input.take(7)
                            hexText = filtered
                            val parsed = parseHexColorOrNull(filtered)
                            if (parsed != null) {
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(parsed.toInt(), hsv)
                                hue = hsv[0]
                                sat = hsv[1]
                                value = hsv[2]
                                hexError = false
                            } else {
                                hexError = filtered.removePrefix("#").isNotEmpty()
                            }
                        },
                        label = { Text("Hex Code") },
                        placeholder = { Text("#E11D48") },
                        isError = hexError,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = ZuvioSilver,
                            unfocusedTextColor = ZuvioSilver,
                            focusedBorderColor = Color(0xFF2563EB),
                            unfocusedBorderColor = ZuvioBorder,
                            focusedLabelColor = Color(0xFF2563EB),
                            unfocusedLabelColor = ZuvioSilverMuted
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hex_color_input")
                    )
                }

                // Quick Swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QuickMatteSwatches.forEach { swatchArgb ->
                        val selected = (activeColorArgb and 0xFFFFFFL) == (swatchArgb and 0xFFFFFFL)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(swatchArgb.toInt()))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color(0xFF2563EB) else ZuvioBorder,
                                    shape = CircleShape
                                )
                                .clickable { applyArgb(swatchArgb) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = if (Color(swatchArgb.toInt()).luminance() > 0.55f) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Matte Mode Toggle: Solid Matte vs Solid Matte + Border Frame
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { hasBorder = false }
                            .testTag("matte_mode_solid"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (!hasBorder) Color(0xFF2563EB).copy(alpha = 0.16f) else ZuvioElevated,
                        border = BorderStroke(1.dp, if (!hasBorder) Color(0xFF2563EB) else ZuvioBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Solid Matte",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (!hasBorder) Color(0xFF2563EB) else ZuvioSilver
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { hasBorder = true }
                            .testTag("matte_mode_border"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasBorder) Color(0xFF2563EB).copy(alpha = 0.16f) else ZuvioElevated,
                        border = BorderStroke(1.dp, if (hasBorder) Color(0xFF2563EB) else ZuvioBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "With Border",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasBorder) Color(0xFF2563EB) else ZuvioSilver
                            )
                        }
                    }
                }

                if (hasBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Border Color & Thickness",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZuvioSilverMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuickBorderSwatches.forEach { bArgb ->
                                val selected = borderColorArgb == bArgb
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(bArgb.toInt()))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) Color(0xFF2563EB) else ZuvioBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { borderColorArgb = bArgb }
                                )
                            }
                        }
                        Slider(
                            value = borderWidthFraction,
                            onValueChange = { borderWidthFraction = it },
                            valueRange = 0.015f..0.10f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF2563EB),
                                activeTrackColor = Color(0xFF2563EB),
                                inactiveTrackColor = ZuvioBorder
                            )
                        )
                    }
                }

                // Confirm Button
                Button(
                    onClick = {
                        val hex = formatHexRgb(activeColorArgb)
                        val label = if (hasBorder) "$hex Border" else "$hex Matte"
                        onConfirm(
                            activeColorArgb,
                            hasBorder,
                            borderColorArgb,
                            borderWidthFraction,
                            label
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2563EB),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("hex_picker_confirm_btn")
                ) {
                    Text(
                        text = if (hasBorder) "Add Bordered Matte" else "Add Solid Matte",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
