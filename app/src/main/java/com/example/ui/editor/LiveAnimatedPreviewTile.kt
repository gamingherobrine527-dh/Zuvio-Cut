package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.PreviewAnimSpec
import com.example.model.SubjectCutoutLayer
import com.example.ui.components.PresetSelectionPurple
import com.example.ui.components.SelectedPresetEditOverlay
import com.example.ui.components.PresetSelectionPurple
import com.example.ui.components.SelectedPresetEditOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * CapCut-style compact animated thumbnail preview tile.
 * - If [liveFrameRenderer] is provided and returns real clip frames, plays a smooth off-thread
 *   animated loop directly over the active timeline clip(s) (Clip 1 / Clip 2).
 * - Otherwise if [previewUrl] is provided, displays the remote animated/image preview via Coil.
 * - Otherwise, falls back to a smooth 1.5-second procedural looping Canvas miniature animation.
 */
@Composable
fun LiveAnimatedPreviewTile(
    title: String,
    previewAnim: PreviewAnimSpec,
    previewUrl: String? = null,
    isSelected: Boolean = false,
    isNoneTile: Boolean = false,
    isTransitionPair: Boolean = false,
    requiresSubjectCutout: Boolean = false,
    cutoutLayer: SubjectCutoutLayer = SubjectCutoutLayer.NONE,
    badgeText: String? = null,
    tileWidth: Dp = 80.dp,
    previewHeight: Dp = 64.dp,
    testTag: String = "preview_tile",
    liveFrameKey: Any? = null,
    liveFrameRenderer: (suspend (phase: Float) -> Bitmap?)? = null,
    onEditClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var currentLiveFrame by remember(liveFrameKey, isNoneTile) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(liveFrameKey, isNoneTile, liveFrameRenderer != null) {
        if (isNoneTile || liveFrameRenderer == null) {
            currentLiveFrame = null
            return@LaunchedEffect
        }
        val frameCount = 12
        val phases = FloatArray(frameCount) { idx -> (idx + 0.5f) / frameCount.toFloat() }
        // Render midpoint first for immediate visual response on scroll-in
        val midBmp = withContext(Dispatchers.Default) {
            runCatching { liveFrameRenderer(0.5f) }.getOrNull()
        }
        if (midBmp != null && isActive) {
            currentLiveFrame = midBmp.asImageBitmap()
        } else if (midBmp == null) {
            currentLiveFrame = null
            return@LaunchedEffect
        }

        val loopFrames = arrayOfNulls<ImageBitmap>(frameCount)
        withContext(Dispatchers.Default) {
            for (i in 0 until frameCount) {
                if (!isActive) break
                val bmp = runCatching { liveFrameRenderer(phases[i]) }.getOrNull()
                if (bmp != null) {
                    loopFrames[i] = bmp.asImageBitmap()
                }
            }
        }
        if (!isActive || loopFrames.all { it == null }) return@LaunchedEffect

        var idx = 0
        while (isActive) {
            val frame = loopFrames[idx]
            if (frame != null) {
                currentLiveFrame = frame
            }
            idx = (idx + 1) % frameCount
            delay(115L)
        }
    }

    val useProcedural = !isNoneTile && currentLiveFrame == null && previewUrl.isNullOrBlank()
    val phase = if (useProcedural) {
        val transition = rememberInfiniteTransition(label = "zuvio_tile_loop")
        val animPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tile_phase"
        )
        animPhase
    } else 0f

    val accent = Color(previewAnim.accentColorArgb)
    val secondary = Color(previewAnim.secondaryColorArgb)

    Column(
        modifier = Modifier
            .width(tileWidth)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight),
            shape = RoundedCornerShape(12.dp),
            color = if (isNoneTile) cs.surfaceVariant else Color(0xFF10131C),
            border = BorderStroke(
                width = if (isSelected) 2.2.dp else 1.dp,
                color = if (isSelected) PresetSelectionPurple else cs.outlineVariant.copy(alpha = 0.7f)
            )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val liveBmp = currentLiveFrame
                when {
                    isNoneTile -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = "None",
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    liveBmp != null -> {
                        Image(
                            bitmap = liveBmp,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    !previewUrl.isNullOrBlank() -> {
                        AsyncImage(
                            model = previewUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    else -> {
                        ProceduralMiniPreviewCanvas(
                            phase = phase,
                            animKind = previewAnim.kind,
                            accent = accent,
                            secondary = secondary,
                            isTransitionPair = isTransitionPair,
                            requiresSubjectCutout = requiresSubjectCutout,
                            cutoutLayer = cutoutLayer,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Cutout or Source-Pack micro badge
                val pillLabel = badgeText ?: if (requiresSubjectCutout) "AI Cut" else null
                if (pillLabel != null && !isNoneTile) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xCC0B0E17)
                    ) {
                        Text(
                            text = pillLabel.take(8),
                            color = Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }

                if (isSelected && !isNoneTile && onEditClick != null) {
                    SelectedPresetEditOverlay(
                        onEditClick = onEditClick,
                        testTag = "${testTag}_edit_overlay",
                        contentDescription = "Customize $title"
                    )
                } else if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(PresetSelectionPurple),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = title,
            color = if (isSelected) PresetSelectionPurple else cs.onSurface,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun ProceduralMiniPreviewCanvas(
    phase: Float,
    animKind: String,
    accent: Color,
    secondary: Color,
    isTransitionPair: Boolean,
    requiresSubjectCutout: Boolean,
    cutoutLayer: SubjectCutoutLayer,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val rad = phase * 2f * PI.toFloat()
        val wave = sin(rad)
        val pulse = 0.5f + 0.5f * sin(rad)

        // Base studio gradient backdrop
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF131726),
                    accent.copy(alpha = 0.28f),
                    secondary.copy(alpha = 0.22f)
                )
            )
        )

        if (isTransitionPair) {
            drawTransitionMiniStage(
                w = w,
                h = h,
                phase = phase,
                wave = wave,
                pulse = pulse,
                animKind = animKind,
                accent = accent,
                secondary = secondary
            )
            return@Canvas
        }

        if (requiresSubjectCutout) {
            drawSubjectCutoutMiniStage(
                w = w,
                h = h,
                cx = cx,
                cy = cy,
                wave = wave,
                pulse = pulse,
                animKind = animKind,
                accent = accent,
                secondary = secondary,
                cutoutLayer = cutoutLayer
            )
            return@Canvas
        }

        // Video / Photo / Caption procedural miniature loop
        when (animKind) {
            "zoomPulse" -> {
                val s = 0.92f + 0.24f * pulse
                scale(s, s, Offset(cx, cy)) {
                    drawMiniLandscapeSubject(w, h, accent, secondary)
                }
            }
            "slowZoom" -> {
                val s = 0.95f + 0.20f * phase
                scale(s, s, Offset(cx, cy)) {
                    drawMiniLandscapeSubject(w, h, accent, secondary)
                }
            }
            "shakeLoop" -> {
                val dx = sin(rad * 4f) * w * 0.06f
                val dy = cos(rad * 3f) * h * 0.05f
                translate(dx, dy) {
                    drawMiniLandscapeSubject(w, h, accent, secondary)
                }
            }
            "swingLoop" -> {
                rotate(degrees = wave * 11f, pivot = Offset(cx, cy)) {
                    drawMiniLandscapeSubject(w, h, accent, secondary)
                }
            }
            "flashPulse" -> {
                drawMiniLandscapeSubject(w, h, accent, secondary)
                val flash = (pulse * pulse * pulse).coerceIn(0f, 1f)
                drawRect(color = accent.copy(alpha = flash * 0.72f))
            }
            "neonPulse" -> {
                drawMiniLandscapeSubject(w, h, accent, secondary)
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(accent, secondary)),
                    topLeft = Offset(w * 0.10f, h * 0.12f),
                    size = Size(w * 0.80f, h * 0.76f),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 3.2f + pulse * 3f)
                )
            }
            "blurPulse" -> {
                drawMiniLandscapeSubject(w, h, accent, secondary)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.55f * pulse), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = w * (0.35f + 0.25f * pulse)
                    )
                )
            }
            "glitchJitter" -> {
                val shift = sin(rad * 3f) * w * 0.07f
                translate(-shift, 0f) {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.6f),
                        topLeft = Offset(w * 0.24f, h * 0.22f),
                        size = Size(w * 0.52f, h * 0.56f),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                }
                translate(shift, 0f) {
                    drawRoundRect(
                        color = secondary.copy(alpha = 0.6f),
                        topLeft = Offset(w * 0.24f, h * 0.22f),
                        size = Size(w * 0.52f, h * 0.56f),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                }
                drawMiniLandscapeSubject(w, h, Color.White.copy(alpha = 0.85f), secondary)
                val scanY = ((phase * 1.6f) % 1f) * h
                drawLine(Color.White.copy(alpha = 0.75f), Offset(0f, scanY), Offset(w, scanY), strokeWidth = 2f)
            }
            "cloneSpread" -> {
                val spread = w * (0.06f + 0.14f * pulse)
                translate(-spread, 0f) {
                    drawMiniLandscapeSubject(w, h, accent.copy(alpha = 0.55f), accent.copy(alpha = 0.2f))
                }
                translate(spread, 0f) {
                    drawMiniLandscapeSubject(w, h, secondary.copy(alpha = 0.55f), secondary.copy(alpha = 0.2f))
                }
                drawMiniLandscapeSubject(w, h, Color.White, accent)
            }
            "captionPop" -> {
                val barW = w * 0.28f
                val activeSlot = ((phase * 3f).toInt()) % 3
                for (i in 0 until 3) {
                    val left = w * (0.08f + i * 0.30f)
                    val isActive = i == activeSlot
                    val s = if (isActive) 1.15f else 0.94f
                    scale(s, s, Offset(left + barW * 0.5f, cy)) {
                        drawRoundRect(
                            color = if (isActive) accent else Color.White.copy(alpha = 0.32f),
                            topLeft = Offset(left, cy - h * 0.13f),
                            size = Size(barW, h * 0.26f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
            }
            else -> {
                // shimmerGlow default
                drawMiniLandscapeSubject(w, h, accent, secondary)
                val sweepX = (phase * 1.6f - 0.3f) * w
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.7f), Color.Transparent),
                        start = Offset(sweepX - w * 0.22f, 0f),
                        end = Offset(sweepX + w * 0.22f, h)
                    ),
                    start = Offset(sweepX - w * 0.18f, 0f),
                    end = Offset(sweepX + w * 0.18f, h),
                    strokeWidth = w * 0.24f
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniLandscapeSubject(
    w: Float,
    h: Float,
    accent: Color,
    secondary: Color
) {
    // Stylized mountain + sun frame icon representing video footage
    drawCircle(
        color = accent.copy(alpha = 0.92f),
        radius = h * 0.15f,
        center = Offset(w * 0.30f, h * 0.32f)
    )
    val mountain = Path().apply {
        moveTo(w * 0.12f, h * 0.84f)
        lineTo(w * 0.44f, h * 0.44f)
        lineTo(w * 0.64f, h * 0.68f)
        lineTo(w * 0.78f, h * 0.50f)
        lineTo(w * 0.92f, h * 0.84f)
        close()
    }
    drawPath(
        path = mountain,
        brush = Brush.verticalGradient(listOf(secondary.copy(alpha = 0.9f), accent.copy(alpha = 0.45f)))
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSubjectCutoutMiniStage(
    w: Float,
    h: Float,
    cx: Float,
    cy: Float,
    wave: Float,
    pulse: Float,
    animKind: String,
    accent: Color,
    secondary: Color,
    cutoutLayer: SubjectCutoutLayer
) {
    fun drawPersonSilhouette(offsetX: Float, fillColor: Color, strokeOnly: Boolean = false, strokeW: Float = 3f) {
        val px = cx + offsetX
        val headR = h * 0.145f
        val headY = h * 0.33f
        val bodyPath = Path().apply {
            moveTo(px - w * 0.20f, h * 0.88f)
            quadraticTo(px - w * 0.19f, h * 0.52f, px, h * 0.50f)
            quadraticTo(px + w * 0.19f, h * 0.52f, px + w * 0.20f, h * 0.88f)
            close()
        }
        if (strokeOnly) {
            drawCircle(color = fillColor, radius = headR + strokeW * 0.6f, center = Offset(px, headY), style = Stroke(strokeW))
            drawPath(bodyPath, color = fillColor, style = Stroke(strokeW))
        } else {
            drawCircle(color = fillColor, radius = headR, center = Offset(px, headY))
            drawPath(bodyPath, color = fillColor)
        }
    }

    when (cutoutLayer) {
        SubjectCutoutLayer.BEHIND_SUBJECT -> {
            // Animated aura or clones behind the crisp white silhouette
            val spread = w * (0.09f + 0.13f * pulse)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.46f
                )
            )
            drawPersonSilhouette(-spread, accent.copy(alpha = 0.68f))
            drawPersonSilhouette(spread, secondary.copy(alpha = 0.68f))
            drawPersonSilhouette(0f, Color.White)
        }
        SubjectCutoutLayer.SUBJECT_ONLY -> {
            drawRect(color = Color(0xFF0E1118))
            val s = if (animKind == "zoomPulse") 0.96f + 0.12f * pulse else 1f
            scale(s, s, Offset(cx, cy)) {
                drawPersonSilhouette(0f, accent.copy(alpha = 0.92f))
                drawPersonSilhouette(0f, Color.White.copy(alpha = 0.35f), strokeOnly = true, strokeW = 2f)
            }
            // Sparkle dots on subject
            drawCircle(Color.White.copy(alpha = 0.85f * pulse), radius = 2.6f, center = Offset(cx - w * 0.08f, h * 0.30f))
            drawCircle(secondary.copy(alpha = 0.9f), radius = 2.2f, center = Offset(cx + w * 0.10f, h * 0.60f))
        }
        else -> {
            // OUTLINE_EDGE: Glowing pulsing aura tightly traced around silhouette
            drawPersonSilhouette(0f, Color(0xFF1F2638))
            drawPersonSilhouette(0f, accent.copy(alpha = 0.55f + 0.45f * pulse), strokeOnly = true, strokeW = 5.5f + 2.5f * pulse)
            drawPersonSilhouette(0f, Color.White.copy(alpha = 0.92f), strokeOnly = true, strokeW = 1.8f)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTransitionMiniStage(
    w: Float,
    h: Float,
    phase: Float,
    wave: Float,
    pulse: Float,
    animKind: String,
    accent: Color,
    secondary: Color
) {
    // Two clip cards A -> B animating smoothly across the seam
    val shift = phase * w
    when (animKind) {
        "cardTurn" -> {
            val isSecond = phase >= 0.5f
            val angle = if (!isSecond) phase * 36f else -(1f - phase) * 36f
            val s = 0.82f + 0.18f * abs(phase - 0.5f) * 2f
            scale(s, s, Offset(w * 0.5f, h * 0.5f)) {
                rotate(degrees = angle, pivot = Offset(w * 0.5f, h * 0.5f)) {
                    drawRoundRect(
                        color = if (isSecond) secondary.copy(alpha = 0.92f) else accent.copy(alpha = 0.92f),
                        topLeft = Offset(w * 0.14f, h * 0.14f),
                        size = Size(w * 0.72f, h * 0.72f),
                        cornerRadius = CornerRadius(9f, 9f)
                    )
                }
            }
        }
        "shakeLoop" -> {
            val isSecond = phase >= 0.5f
            val dx = sin(phase * 28f) * w * 0.08f
            val rot = cos(phase * 22f) * 4.5f
            translate(dx, 0f) {
                rotate(degrees = rot, pivot = Offset(w * 0.5f, h * 0.5f)) {
                    drawRoundRect(
                        color = if (isSecond) secondary.copy(alpha = 0.88f) else accent.copy(alpha = 0.88f),
                        topLeft = Offset(w * 0.10f, h * 0.12f),
                        size = Size(w * 0.80f, h * 0.76f),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                }
            }
        }
        "blurPulse" -> {
            val blurPeak = sin(phase * PI.toFloat()).coerceIn(0f, 1f)
            drawRect(accent.copy(alpha = (1f - phase).coerceIn(0.12f, 0.95f)))
            drawRect(secondary.copy(alpha = phase.coerceIn(0.12f, 0.95f)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.52f * blurPeak), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = w * (0.28f + 0.34f * blurPeak)
                )
            )
        }
        "swingLoop" -> {
            val leftX = -shift * 0.9f
            drawRoundRect(accent.copy(alpha = 0.85f), Offset(leftX + w * 0.06f, h * 0.14f), Size(w * 0.88f, h * 0.72f), CornerRadius(8f, 8f))
            drawRoundRect(secondary.copy(alpha = 0.9f), Offset(leftX + w + w * 0.06f, h * 0.14f), Size(w * 0.88f, h * 0.72f), CornerRadius(8f, 8f))
        }
        "glitchJitter" -> {
            val jitter = sin(phase * 24f) * w * 0.08f
            drawRect(accent.copy(alpha = 0.65f), Offset(jitter, 0f), Size(w * 0.5f, h))
            drawRect(secondary.copy(alpha = 0.75f), Offset(w * 0.5f - jitter, 0f), Size(w * 0.5f, h))
            drawLine(Color.White, Offset(w * 0.5f + jitter * 0.5f, 0f), Offset(w * 0.5f - jitter * 0.5f, h), strokeWidth = 3f)
        }
        "flashPulse" -> {
            val isSecond = phase >= 0.5f
            drawRect(if (isSecond) secondary.copy(alpha = 0.72f) else accent.copy(alpha = 0.72f))
            val flashPeak = sin(phase * PI.toFloat()).coerceIn(0f, 1f)
            drawRect(Color.White.copy(alpha = flashPeak * flashPeak * 0.92f))
        }
        "fadeBlack" -> {
            val isSecond = phase >= 0.5f
            val alpha = if (!isSecond) 1f - phase * 2f else (phase - 0.5f) * 2f
            drawRect(Color.Black)
            drawRect((if (isSecond) secondary else accent).copy(alpha = alpha.coerceIn(0f, 0.95f)))
        }
        "fadeWhite" -> {
            val isSecond = phase >= 0.5f
            val alpha = if (!isSecond) 1f - phase * 2f else (phase - 0.5f) * 2f
            drawRect(Color.White.copy(alpha = 0.95f))
            drawRect((if (isSecond) secondary else accent).copy(alpha = alpha.coerceIn(0f, 0.95f)))
        }
        "wipeSlide" -> {
            drawRect(accent.copy(alpha = 0.75f))
            drawRect(secondary.copy(alpha = 0.90f), topLeft = Offset.Zero, size = Size(w * phase, h))
            drawLine(Color.White.copy(alpha = 0.85f), Offset(w * phase, 0f), Offset(w * phase, h), strokeWidth = 2.5f)
        }
        "clockWipe" -> {
            drawRect(accent.copy(alpha = 0.65f))
            drawArc(
                color = secondary.copy(alpha = 0.92f),
                startAngle = -90f,
                sweepAngle = phase * 360f,
                useCenter = true,
                topLeft = Offset(-w * 0.25f, -h * 0.25f),
                size = Size(w * 1.5f, h * 1.5f)
            )
        }
        "irisMask" -> {
            drawRect(accent.copy(alpha = 0.70f))
            drawCircle(
                color = secondary.copy(alpha = 0.94f),
                radius = maxOf(w, h) * 0.75f * phase,
                center = Offset(w * 0.5f, h * 0.5f)
            )
        }
        "diamondMask" -> {
            drawRect(accent.copy(alpha = 0.70f))
            val r = maxOf(w, h) * 0.82f * phase
            val cx = w * 0.5f
            val cy = h * 0.5f
            val path = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r, cy)
                lineTo(cx, cy + r)
                lineTo(cx - r, cy)
                close()
            }
            drawPath(path, color = secondary.copy(alpha = 0.92f))
        }
        "blindsSlats" -> {
            drawRect(accent.copy(alpha = 0.72f))
            val slats = 5
            val slatH = h / slats
            for (i in 0 until slats) {
                drawRect(secondary.copy(alpha = 0.92f), Offset(0f, i * slatH), Size(w, slatH * phase))
            }
        }
        "doorsOpen" -> {
            drawRect(secondary.copy(alpha = 0.88f))
            val half = w * 0.5f * (1f - phase)
            drawRect(accent.copy(alpha = 0.90f), Offset.Zero, Size(half, h))
            drawRect(accent.copy(alpha = 0.90f), Offset(w - half, 0f), Size(half, h))
        }
        "cubeTurn" -> {
            val isSecond = phase >= 0.5f
            val squeeze = if (!isSecond) cos(phase * PI.toFloat()).coerceAtLeast(0.06f) else sin((phase - 0.5f) * PI.toFloat()).coerceAtLeast(0.06f)
            val faceW = w * 0.76f * squeeze
            drawRoundRect(
                color = if (isSecond) secondary.copy(alpha = 0.92f) else accent.copy(alpha = 0.92f),
                topLeft = Offset((w - faceW) * 0.5f, h * 0.14f),
                size = Size(faceW, h * 0.72f),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
        "swirlLoop" -> {
            rotate(degrees = phase * 220f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                val s = 0.55f + 0.45f * pulse
                scale(s, s, Offset(w * 0.5f, h * 0.5f)) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(listOf(accent, secondary, accent)),
                        topLeft = Offset(w * 0.18f, h * 0.18f),
                        size = Size(w * 0.64f, h * 0.64f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
        }
        "rippleWave" -> {
            drawRect(accent.copy(alpha = (1f - phase).coerceIn(0.25f, 0.85f)))
            drawRect(secondary.copy(alpha = phase.coerceIn(0.25f, 0.85f)))
            drawCircle(
                color = Color.White.copy(alpha = 0.55f * (1f - phase)),
                radius = maxOf(w, h) * 0.62f * phase,
                center = Offset(w * 0.5f, h * 0.5f),
                style = Stroke(width = 3f)
            )
        }
        "pixelBlocks" -> {
            val cols = 4
            val rows = 3
            val bw = w / cols
            val bh = h / rows
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val thresh = (r * cols + c).toFloat() / (rows * cols)
                    val col = if (phase > thresh) secondary else accent
                    drawRect(col.copy(alpha = 0.85f), Offset(c * bw + 1f, r * bh + 1f), Size(bw - 2f, bh - 2f))
                }
            }
        }
        "lightLeakSweep" -> {
            drawRect(accent.copy(alpha = (1f - phase).coerceIn(0.2f, 0.9f)))
            drawRect(secondary.copy(alpha = phase.coerceIn(0.2f, 0.9f)))
            val sweepX = (phase * 1.4f - 0.2f) * w
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color(0xFFFFE4A0), Color.Transparent),
                    start = Offset(sweepX - w * 0.28f, 0f),
                    end = Offset(sweepX + w * 0.28f, h)
                ),
                start = Offset(sweepX - w * 0.24f, 0f),
                end = Offset(sweepX + w * 0.24f, h),
                strokeWidth = w * 0.34f
            )
        }
        "zoomPulse" -> {
            val s = 0.85f + 0.45f * phase
            scale(s, s, Offset(w * 0.5f, h * 0.5f)) {
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(accent, secondary)),
                    topLeft = Offset(w * 0.18f, h * 0.18f),
                    size = Size(w * 0.64f, h * 0.64f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        else -> {
            // Smooth cross-dissolve / warm shimmer across the seam
            drawRect(accent.copy(alpha = (1f - phase).coerceIn(0.15f, 0.95f)))
            drawRect(secondary.copy(alpha = phase.coerceIn(0.15f, 0.95f)))
            drawCircle(
                color = Color.White.copy(alpha = 0.45f * abs(wave)),
                radius = h * 0.34f,
                center = Offset(w * phase, h * 0.5f)
            )
        }
    }
}
