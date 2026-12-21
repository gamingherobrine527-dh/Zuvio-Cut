package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AnimatePlacementMode
import com.example.model.MotionDirection
import kotlin.math.roundToInt

/**
 * Shared brand constants for the unified selected-card edit overlay & timing panel.
 */
val PresetSelectionPurple: Color = Color(0xFF8B5CF6)
val PresetSelectionPurpleSoft: Color = Color(0x248B5CF6)
val PresetScrimBlack: Color = Color.Black.copy(alpha = 0.45f)

private const val SPEED_SLOW_MS = 1200L
private const val SPEED_MEDIUM_MS = 500L
private const val SPEED_FAST_MS = 250L

@Immutable
data class TimingPanelPalette(
    val sheetBg: Color,
    val surfaceBg: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val border: Color,
    val accent: Color,
    val accentSoft: Color,
    val isDark: Boolean
)

@Composable
fun rememberTimingPanelPalette(): TimingPanelPalette {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (isDark) {
        TimingPanelPalette(
            sheetBg = Color(0xFF18181B),
            surfaceBg = Color(0xFF27272A),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFFA1A1AA),
            border = Color(0xFF3F3F46),
            accent = PresetSelectionPurple,
            accentSoft = PresetSelectionPurpleSoft,
            isDark = true
        )
    } else {
        TimingPanelPalette(
            sheetBg = Color(0xFFFFFFFF),
            surfaceBg = Color(0xFFF8FAFC),
            textPrimary = Color(0xFF0F172A),
            textMuted = Color(0xFF64748B),
            border = Color(0xFFE2E8F0),
            accent = PresetSelectionPurple,
            accentSoft = PresetSelectionPurpleSoft,
            isDark = false
        )
    }
}

/**
 * Rise-reference edit/sliders icon: clean horizontal slider lines paired with an upward arrow.
 */
@Composable
fun RiseSlidersEditIcon(
    tint: Color = Color.White,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = (size.minDimension * 0.10f).coerceAtLeast(1.6f)

        // Left/bottom 3 horizontal sliders
        val y1 = h * 0.28f
        val y2 = h * 0.52f
        val y3 = h * 0.76f

        val lineLeft = w * 0.10f
        val lineRight = w * 0.62f

        drawLine(tint, Offset(lineLeft, y1), Offset(lineRight, y1), stroke, StrokeCap.Round)
        drawLine(tint, Offset(lineLeft, y2), Offset(lineRight, y2), stroke, StrokeCap.Round)
        drawLine(tint, Offset(lineLeft, y3), Offset(lineRight, y3), stroke, StrokeCap.Round)

        // Slider knobs
        drawCircle(tint, radius = stroke * 1.15f, center = Offset(w * 0.28f, y1))
        drawCircle(tint, radius = stroke * 1.15f, center = Offset(w * 0.48f, y2))
        drawCircle(tint, radius = stroke * 1.15f, center = Offset(w * 0.30f, y3))

        // Upward arrow on right side matching Rise reference
        val ax = w * 0.80f
        val arrowTop = h * 0.20f
        val arrowBot = h * 0.78f
        val head = w * 0.13f

        drawLine(tint, Offset(ax, arrowBot), Offset(ax, arrowTop), stroke, StrokeCap.Round)
        val headPath = Path().apply {
            moveTo(ax - head, arrowTop + head)
            lineTo(ax, arrowTop)
            lineTo(ax + head, arrowTop + head)
        }
        drawPath(
            path = headPath,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Translucent rgba(0,0,0,0.45) overlay placed on top of any selected Caption, Effect,
 * or Transition card with the centered Rise-style edit/sliders + upward arrow icon.
 */
@Composable
fun SelectedPresetEditOverlay(
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "selected_card_edit_overlay",
    contentDescription: String = "Customize timing and settings"
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PresetScrimBlack)
            .clickable(onClick = onEditClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.20f))
                .border(1.2.dp, Color.White.copy(alpha = 0.78f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            RiseSlidersEditIcon(
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

private fun formatSecondsBadge(durationMs: Long): String {
    val sec = (durationMs.coerceIn(100L, 3000L) / 1000f)
    return if (durationMs == 250L) "0.25s"
    else "${"%.1f".format(sec)}s"
}

/**
 * Unified Animate / Speed Presets / Custom Duration (0.1s..3.0s) / Direction panel.
 * Supports both Light Mode and Dark Mode with #8B5CF6 purple accents and zero PRO/crown icons.
 */
@Composable
fun UnifiedTimingSpeedDirectionPanel(
    title: String,
    subtitle: String,
    animateMode: AnimatePlacementMode,
    durationMs: Long,
    direction: MotionDirection,
    showDirection: Boolean = true,
    onAnimateModeChange: (AnimatePlacementMode) -> Unit,
    onDurationChange: (Long) -> Unit,
    onDirectionChange: (MotionDirection) -> Unit,
    onOpenStyleEditor: (() -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberTimingPanelPalette()
    val isKnownPreset = durationMs == SPEED_SLOW_MS || durationMs == SPEED_MEDIUM_MS || durationMs == SPEED_FAST_MS
    var customMode by remember { mutableStateOf(!isKnownPreset) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("unified_timing_panel"),
        shape = RoundedCornerShape(20.dp),
        color = palette.sheetBg,
        border = BorderStroke(1.dp, palette.border),
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("timing_panel_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close timing panel",
                        tint = palette.textPrimary
                    )
                }
            }

            // 1. Animate (4-Option Placement Selector: Both | On enter | On exit | Whole clip)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Animate",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                AnimatePlacementMode.entries.chunked(2).forEach { rowModes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowModes.forEach { mode ->
                            val active = animateMode == mode
                            Surface(
                                onClick = { onAnimateModeChange(mode) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) palette.accentSoft else palette.surfaceBg,
                                border = BorderStroke(
                                    width = if (active) 1.8.dp else 1.dp,
                                    color = if (active) palette.accent else palette.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("timing_animate_${mode.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) palette.accent else palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Speed Presets Mode <-> Custom Duration Slider Mode
            AnimatedContent(
                targetState = customMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "speed_duration_swap"
            ) { isCustom ->
                if (!isCustom) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Speed",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            TextButton(
                                onClick = { customMode = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("timing_switch_to_custom_btn")
                            ) {
                                Text(
                                    text = "Custom",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val presets = listOf(
                                Triple("Slow", SPEED_SLOW_MS, "1.2s"),
                                Triple("Medium", SPEED_MEDIUM_MS, "0.5s"),
                                Triple("Fast", SPEED_FAST_MS, "0.25s")
                            )
                            presets.forEach { (label, ms, secText) ->
                                val active = durationMs == ms
                                Surface(
                                    onClick = { onDurationChange(ms) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) palette.accentSoft else palette.surfaceBg,
                                    border = BorderStroke(
                                        width = if (active) 1.8.dp else 1.dp,
                                        color = if (active) palette.accent else palette.border
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("timing_speed_${label.lowercase()}")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 13.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            color = if (active) palette.accent else palette.textPrimary
                                        )
                                        Text(
                                            text = secText,
                                            fontSize = 10.sp,
                                            color = if (active) palette.accent else palette.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Duration",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            TextButton(
                                onClick = { customMode = false },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("timing_switch_to_presets_btn")
                            ) {
                                Text(
                                    text = "Presets",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.surfaceBg,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.width(64.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = formatSecondsBadge(durationMs),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary,
                                        modifier = Modifier.testTag("timing_duration_badge")
                                    )
                                }
                            }
                            Slider(
                                value = (durationMs.coerceIn(100L, 3000L) / 1000f),
                                onValueChange = { rawSec ->
                                    val snappedTenths = (rawSec * 10f).roundToInt().coerceIn(1, 30)
                                    onDurationChange(snappedTenths * 100L)
                                },
                                valueRange = 0.1f..3.0f,
                                steps = 28,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accent,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("timing_duration_slider")
                            )
                        }
                    }
                }
            }

            // 3. Direction (2-Button Square Toggle Row: ↑ | ↓)
            if (showDirection) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Direction",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MotionDirection.entries.forEach { dir ->
                            val active = direction == dir
                            Surface(
                                onClick = { onDirectionChange(dir) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) palette.accentSoft else palette.surfaceBg,
                                border = BorderStroke(
                                    width = if (active) 1.8.dp else 1.dp,
                                    color = if (active) palette.accent else palette.border
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("timing_direction_${dir.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = dir.symbol,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (active) palette.accent else palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Optional Caption "Customize Style" shortcut button
            if (onOpenStyleEditor != null) {
                Button(
                    onClick = onOpenStyleEditor,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("timing_panel_open_style_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Style",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Dialog wrapper hosting [UnifiedTimingSpeedDirectionPanel] cleanly over Captions, Effects, or Transitions sheets.
 */
@Composable
fun UnifiedTimingPanelDialog(
    title: String,
    subtitle: String,
    animateMode: AnimatePlacementMode,
    durationMs: Long,
    direction: MotionDirection,
    showDirection: Boolean = true,
    onAnimateModeChange: (AnimatePlacementMode) -> Unit,
    onDurationChange: (Long) -> Unit,
    onDirectionChange: (MotionDirection) -> Unit,
    onOpenStyleEditor: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            UnifiedTimingSpeedDirectionPanel(
                title = title,
                subtitle = subtitle,
                animateMode = animateMode,
                durationMs = durationMs,
                direction = direction,
                showDirection = showDirection,
                onAnimateModeChange = onAnimateModeChange,
                onDurationChange = onDurationChange,
                onDirectionChange = onDirectionChange,
                onOpenStyleEditor = onOpenStyleEditor,
                onClose = onDismiss
            )
        }
    }
}
