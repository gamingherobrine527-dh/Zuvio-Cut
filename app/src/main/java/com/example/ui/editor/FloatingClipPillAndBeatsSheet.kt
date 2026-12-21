package com.example.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.KeyframeEvaluator
import com.example.model.EasingCurveType
import com.example.model.MediaSourceType
import com.example.model.TimelineClip
import com.example.ui.dashboard.formatTimecode
import com.example.ui.theme.TimecodeTextStyle
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

/**
 * Compact Floating Action Pill docked directly above the timeline ruler whenever a clip is selected.
 * Provides single-tap access to Replace, Keyframe (◇/◆), Curve selector, Beats Mode, Lock, Duplicate, and Delete.
 */
@Composable
fun DockedFloatingClipActionPill(
    selectedClip: TimelineClip?,
    playheadMs: Long,
    isDarkTheme: Boolean,
    onReplace: () -> Unit,
    onToggleKeyframe: () -> Unit,
    onSelectEasingCurve: (EasingCurveType) -> Unit,
    onOpenBeatsMode: () -> Unit,
    onToggleLock: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onQuickEditText: (() -> Unit)? = null,
    onOpenFontAndColor: (() -> Unit)? = null,
    onOpen3DPerspective: (() -> Unit)? = null,
    is3DPerspectiveOpen: Boolean = false,
    onOpenAnimate: (() -> Unit)? = null,
    onEditCompoundInside: (() -> Unit)? = null,
    onUngroupCompound: (() -> Unit)? = null,
    onToggleTextIsCaption: (() -> Unit)? = null,
    isOverlayClip: Boolean = false,
    showOverlayLayerControls: Boolean = false,
    onMoveOverlayLayer: ((bringForward: Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var isCurveStripOpen by remember(selectedClip?.id) { mutableStateOf(false) }

    AnimatedVisibility(
        visible = selectedClip != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        val clip = selectedClip ?: return@AnimatedVisibility
        val isAudioClip = clip.sourceType == MediaSourceType.DEVICE_AUDIO ||
            clip.sourceType == MediaSourceType.DEMO_AUDIO
        val isVisualKeyframeable = !isAudioClip
        val hasKfHere = remember(clip.keyframes, playheadMs) {
            KeyframeEvaluator.findKeyframeNear(clip, playheadMs) != null
        }
        val activeCurve = remember(clip.keyframes, playheadMs) {
            KeyframeEvaluator.activeCurveAt(clip, playheadMs)
        }
        val pillSurfaceColor = if (isDarkTheme) Color(0xFF171822) else Color.White

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = pillSurfaceColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("floating_clip_action_pill")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val isTextClip = clip.sourceType == MediaSourceType.TEXT_ONLY
                    val isCompoundClip = clip.sourceType == MediaSourceType.COMPOUND_CLIP

                    if (isTextClip) {
                        if (onQuickEditText != null) {
                            FloatingPillChip(
                                label = "Edit",
                                icon = com.example.ui.icons.StudioIcons.EditPen,
                                isActive = false,
                                accentColor = MaterialTheme.colorScheme.primary,
                                onClick = onQuickEditText,
                                testTag = "pill_text_edit"
                            )
                        }
                        if (onOpenFontAndColor != null) {
                            FloatingPillChip(
                                label = "Font & Color",
                                icon = com.example.ui.icons.StudioIcons.Palette,
                                isActive = false,
                                accentColor = Color(0xFFEC4899),
                                onClick = onOpenFontAndColor,
                                testTag = "pill_text_font_color"
                            )
                        }
                        if (onOpen3DPerspective != null) {
                            val has3D = clip.textConfig?.perspective3d?.enabled == true
                            FloatingPillChip(
                                label = "3D",
                                icon = com.example.ui.icons.StudioIcons.Box3D,
                                isActive = is3DPerspectiveOpen || has3D,
                                accentColor = Color(0xFF0EA5E9),
                                onClick = onOpen3DPerspective,
                                testTag = "pill_text_3d"
                            )
                        }
                        if (onOpenAnimate != null) {
                            FloatingPillChip(
                                label = "Animate",
                                icon = com.example.ui.icons.StudioIcons.Sparkles,
                                isActive = false,
                                accentColor = Color(0xFF8B5CF6),
                                onClick = onOpenAnimate,
                                testTag = "pill_text_animate"
                            )
                        }
                        if (onToggleTextIsCaption != null) {
                            val isCaption = clip.textConfig?.isEffectiveCaption() == true
                            FloatingPillChip(
                                label = if (isCaption) "Caption" else "Text",
                                icon = if (isCaption) Icons.Rounded.ClosedCaption else Icons.Rounded.TextFields,
                                isActive = true,
                                accentColor = if (isCaption) Color(0xFFE59A00) else Color(0xFFEA6A00),
                                onClick = onToggleTextIsCaption,
                                testTag = "pill_text_caption_toggle"
                            )
                        }
                    } else if (isCompoundClip) {
                        if (onEditCompoundInside != null) {
                            FloatingPillChip(
                                label = "Edit Inside",
                                icon = com.example.ui.icons.StudioIcons.FolderComp,
                                isActive = true,
                                accentColor = Color(0xFF0EA5E9),
                                onClick = onEditCompoundInside,
                                testTag = "pill_compound_edit_inside"
                            )
                        }
                        if (onUngroupCompound != null) {
                            FloatingPillChip(
                                label = "Ungroup",
                                icon = com.example.ui.icons.StudioIcons.Layers,
                                isActive = false,
                                accentColor = Color(0xFFF59E0B),
                                onClick = onUngroupCompound,
                                testTag = "pill_compound_ungroup"
                            )
                        }
                    } else {
                        FloatingPillChip(
                            label = "Replace",
                            icon = com.example.ui.icons.StudioIcons.RefreshCw,
                            isActive = false,
                            accentColor = MaterialTheme.colorScheme.primary,
                            onClick = onReplace,
                            testTag = "pill_replace"
                        )
                        if (isOverlayClip && showOverlayLayerControls && onMoveOverlayLayer != null) {
                            FloatingPillChip(
                                label = "Front",
                                icon = Icons.Rounded.ArrowUpward,
                                isActive = false,
                                accentColor = Color(0xFF38BDF8),
                                onClick = { onMoveOverlayLayer(true) },
                                testTag = "pill_overlay_bring_forward"
                            )
                            FloatingPillChip(
                                label = "Back",
                                icon = Icons.Rounded.ArrowDownward,
                                isActive = false,
                                accentColor = Color(0xFF94A3B8),
                                onClick = { onMoveOverlayLayer(false) },
                                testTag = "pill_overlay_send_backward"
                            )
                        }
                    }

                    if (isVisualKeyframeable) {
                        val kfLabel = when {
                            hasKfHere -> "◆ Remove"
                            clip.keyframes.isNotEmpty() -> "◇ KF (${clip.keyframes.size})"
                            else -> "◇ Keyframe"
                        }
                        FloatingPillChip(
                            label = kfLabel,
                            icon = null,
                            isActive = hasKfHere || clip.keyframes.isNotEmpty(),
                            accentColor = Color(0xFFF59E0B),
                            onClick = onToggleKeyframe,
                            testTag = "pill_keyframe"
                        )

                        FloatingPillChip(
                            label = "Curve · ${activeCurve.shortLabel}",
                            icon = com.example.ui.icons.StudioIcons.CurveWave,
                            isActive = isCurveStripOpen,
                            accentColor = MaterialTheme.colorScheme.primary,
                            onClick = { isCurveStripOpen = !isCurveStripOpen },
                            testTag = "pill_curve"
                        )
                    }

                    if (isAudioClip || clip.sourceType == MediaSourceType.DEVICE_VIDEO || clip.sourceType == MediaSourceType.DEMO_SCENE) {
                        val beatsLabel = if (clip.beatMarkersMs.isNotEmpty()) {
                            "Beats (${clip.beatMarkersMs.size})"
                        } else "Beats"
                        FloatingPillChip(
                            label = beatsLabel,
                            icon = com.example.ui.icons.StudioIcons.Flag,
                            isActive = clip.beatMarkersMs.isNotEmpty(),
                            accentColor = Color(0xFFEF4444),
                            onClick = onOpenBeatsMode,
                            testTag = "pill_beats"
                        )
                    }

                    FloatingPillChip(
                        label = if (clip.isLocked) "Locked" else "Lock",
                        icon = if (clip.isLocked) com.example.ui.icons.StudioIcons.Lock else com.example.ui.icons.StudioIcons.Unlock,
                        isActive = clip.isLocked,
                        accentColor = Color(0xFFF59E0B),
                        onClick = onToggleLock,
                        testTag = "pill_lock"
                    )

                    FloatingPillChip(
                        label = "Duplicate",
                        icon = com.example.ui.icons.StudioIcons.Copy,
                        isActive = false,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = onDuplicate,
                        testTag = "pill_duplicate"
                    )

                    FloatingPillChip(
                        label = "Delete",
                        icon = com.example.ui.icons.StudioIcons.Trash2,
                        isActive = false,
                        accentColor = MaterialTheme.colorScheme.error,
                        onClick = onDelete,
                        testTag = "pill_delete"
                    )
                }
            }

            // Visual 5-Curve Easing Selector Strip (Linear, Ease In, Ease Out, Ease In-Out, Smooth Bounce)
            AnimatedVisibility(
                visible = isVisualKeyframeable && isCurveStripOpen,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = pillSurfaceColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("keyframe_curve_selector")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EasingCurveType.entries.forEach { curve ->
                            val selected = activeCurve == curve
                            Surface(
                                onClick = { onSelectEasingCurve(curve) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .width(78.dp)
                                    .height(52.dp)
                                    .testTag("easing_curve_${curve.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    EasingCurveMiniGraph(
                                        curve = curve,
                                        strokeColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(26.dp)
                                    )
                                    Text(
                                        text = curve.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
    }
}

@Composable
private fun FloatingPillChip(
    label: String,
    icon: ImageVector?,
    isActive: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isActive) accentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isActive) 1.2.dp else 1.dp,
            color = if (isActive) accentColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
        ),
        modifier = Modifier
            .height(32.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EasingCurveMiniGraph(
    curve: EasingCurveType,
    strokeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.padding(horizontal = 6.dp, vertical = 3.dp)) {
        val w = size.width
        val h = size.height
        val path = Path()
        val steps = 28
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val v = KeyframeEvaluator.evaluateEasing(curve, t).coerceIn(0f, 1.18f)
            val x = t * w
            val y = h - (v / 1.18f) * h
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Dedicated Beats Marker Studio Modal with Waveform preview, 0.5x / 1x playback speed toggle,
 * and a tactile Red Flag tapper that places visible beat dots on the audio bar.
 */
@Composable
fun BeatsMarkerStudioModal(
    clip: TimelineClip,
    playheadMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    isDarkTheme: Boolean,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onStampBeat: () -> Unit,
    onRemoveLastBeat: () -> Unit,
    onClearAllBeats: () -> Unit,
    onDismiss: () -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF151620) else Color.White
    val redAccent = Color(0xFFEF4444)
    val seed = remember(clip.id) { abs(clip.id.hashCode()) }
    var flagPulse by remember { mutableStateOf(false) }
    val flagScale by animateFloatAsState(
        targetValue = if (flagPulse) 0.90f else 1.0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 700f),
        label = "beat_flag_scale"
    )
    LaunchedEffect(flagPulse) {
        if (flagPulse) {
            delay(95L)
            flagPulse = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cardBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .testTag("beats_marker_studio_modal")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = null, tint = redAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Beats Marker Studio",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${clip.title} • ${clip.beatMarkersMs.size} beat dots placed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp).testTag("beats_studio_done")
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Interactive Scrubbable Waveform + Red Beat Dots & Flag Pins
                val localProgress = ((playheadMs - clip.startMs).toFloat() / clip.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF121218),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .pointerInput(clip.startMs, clip.durationMs) {
                            detectTapGestures { offset ->
                                val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                onSeek(clip.startMs + (ratio * clip.durationMs).toLong())
                            }
                        }
                        .pointerInput(clip.startMs, clip.durationMs) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val ratio = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                onSeek(clip.startMs + (ratio * clip.durationMs).toLong())
                            }
                        }
                        .testTag("beats_waveform_canvas")
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        val barW = 3.5.dp.toPx()
                        val gap = 3.dp.toPx()
                        val step = barW + gap
                        val count = (size.width / step).toInt().coerceAtLeast(12)
                        val centerY = size.height * 0.48f

                        for (i in 0 until count) {
                            val norm = i.toFloat() / count
                            val phase = (i * 0.58f) + (seed % 31) * 0.25f
                            val amp = (0.24f + 0.76f * abs(sin(phase) * sin(phase * 0.41f + 0.6f))).coerceIn(0.16f, 1f)
                            val barH = size.height * 0.72f * amp
                            val x = i * step
                            val played = norm <= localProgress
                            drawRoundRect(
                                color = if (played) Color(0xFF4A8FD2) else Color(0xFF475569),
                                topLeft = Offset(x, centerY - barH * 0.5f),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
                            )
                        }

                        // Draw stamped crimson Beat Marker pins + dots
                        val dur = clip.durationMs.coerceAtLeast(1L).toFloat()
                        clip.beatMarkersMs.forEach { beatLocalMs ->
                            val bx = ((beatLocalMs / dur).coerceIn(0f, 1f)) * size.width
                            drawLine(
                                color = redAccent.copy(alpha = 0.65f),
                                start = Offset(bx, 0f),
                                end = Offset(bx, size.height),
                                strokeWidth = 1.5.dp.toPx()
                            )
                            drawCircle(
                                color = redAccent,
                                radius = 5.dp.toPx(),
                                center = Offset(bx, size.height - 5.dp.toPx())
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 2.dp.toPx(),
                                center = Offset(bx, size.height - 5.dp.toPx())
                            )
                        }

                        // Playhead needle
                        val px = localProgress * size.width
                        drawLine(
                            color = Color.White,
                            start = Offset(px, 0f),
                            end = Offset(px, size.height),
                            strokeWidth = 2.2.dp.toPx()
                        )
                    }
                }

                // Controls Row: Play/Pause + Timecode + 0.5x / 1x Speed Toggle + Undo/Clear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onTogglePlay,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp).testTag("beats_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play or pause beats preview",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Text(
                            text = formatTimecode((playheadMs - clip.startMs).coerceAtLeast(0L)),
                            style = TimecodeTextStyle,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // 0.5x / 1x Speed Selector Pills
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(0.5f to "0.5x", 1.0f to "1x").forEach { (spd, label) ->
                            val isSelected = abs(playbackSpeed - spd) < 0.05f
                            Surface(
                                onClick = { onSetPlaybackSpeed(spd) },
                                shape = RoundedCornerShape(7.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .height(30.dp)
                                    .testTag("beats_speed_${label.replace(".", "_")}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Big Tactile Red Flag Button + Undo / Clear Beat Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRemoveLastBeat,
                        enabled = clip.beatMarkersMs.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(52.dp).testTag("beats_undo_last")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Remove last beat", modifier = Modifier.size(18.dp))
                    }

                    Button(
                        onClick = {
                            flagPulse = true
                            onStampBeat()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = redAccent),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .scale(flagScale)
                            .testTag("beats_tap_red_flag")
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "TAP TO MARK BEAT",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    OutlinedButton(
                        onClick = onClearAllBeats,
                        enabled = clip.beatMarkersMs.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(52.dp).testTag("beats_clear_all")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear all beats", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
