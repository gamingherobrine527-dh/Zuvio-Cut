package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.applyTextureGrayscale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared pointer/wave impulse state observed non-destructively at the root shell so
 * foreground buttons, lists, and cards stay 100% interactive while GradientASCII responds
 * to finger movement and taps behind the UI.
 */
@Stable
class GradientAsciiInteractionState {
    var pointerNormalized by mutableStateOf<Offset?>(null)
    var pointerEnergy by mutableFloatStateOf(0f)
    var waveOriginNormalized by mutableStateOf<Offset?>(null)
    var waveProgress by mutableFloatStateOf(1f)
    var waveTimeStartSec by mutableFloatStateOf(0f)
    var currentTimeSec by mutableFloatStateOf(0f)

    fun onPointerMove(normalizedX: Float, normalizedY: Float) {
        pointerNormalized = Offset(normalizedX.coerceIn(0f, 1f), normalizedY.coerceIn(0f, 1f))
        pointerEnergy = 1f
    }

    fun onPointerUp() {
        pointerEnergy = (pointerEnergy * 0.7f).coerceAtLeast(0f)
    }

    fun triggerClickWave(normalizedX: Float, normalizedY: Float) {
        waveOriginNormalized = Offset(normalizedX.coerceIn(0f, 1f), normalizedY.coerceIn(0f, 1f))
        waveTimeStartSec = currentTimeSec
        waveProgress = 0f
    }
}

private val DefaultAsciiColors = listOf(
    Color(0xFF1E3FD8),
    Color(0xFFF6F8FF),
    Color(0xFFA5D8FF),
    Color(0xFF38BDF8)
)

private const val DEFAULT_ASCII_CHARS = " =+xX0S8#@"

/**
 * Native Compose interactive horizon gradient + ASCII glyph matrix texture.
 * Syncs with the active Light/Dark theme, supports Normal <-> Black & White grayscale,
 * flowing horizon field, soft halo bloom, film grain, flicker, hover scramble trail,
 * and expanding click wave ripple.
 */
@Composable
fun GradientAsciiBackdrop(
    isDarkTheme: Boolean,
    isGrayscale: Boolean,
    modifier: Modifier = Modifier,
    isPreview: Boolean = false,
    interactionState: GradientAsciiInteractionState? = null,
    cellSize: Dp = if (isPreview) 9.dp else 18.dp,
    density: Float = 0.8f,
    glyphOpacity: Float = 0.85f,
    glow: Float = 0.2f,
    flicker: Float = 0.2f,
    softness: Float = 0.5f,
    flow: Float = 0.5f,
    speed: Float = 1f,
    gradientOpacity: Float = 0.9f,
    grain: Float = 0.08f,
    scrambleRadius: Float = 0.1f,
    characters: String = DEFAULT_ASCII_CHARS,
    colors: List<Color> = DefaultAsciiColors
) {
    var timeSec by remember { mutableFloatStateOf(0f) }

    if (!isPreview) {
        LaunchedEffect(speed) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    if (lastNanos != 0L) {
                        val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                        timeSec += dt * speed
                        if (interactionState != null) {
                            interactionState.currentTimeSec = timeSec
                            if (interactionState.pointerEnergy > 0f) {
                                interactionState.pointerEnergy =
                                    (interactionState.pointerEnergy - dt * 1.6f).coerceAtLeast(0f)
                            }
                            if (interactionState.waveOriginNormalized != null && interactionState.waveProgress < 1f) {
                                interactionState.waveProgress =
                                    ((timeSec - interactionState.waveTimeStartSec) / 1.15f).coerceIn(0f, 1f)
                            }
                        }
                    }
                    lastNanos = nanos
                }
            }
        }
    }

    val glyphPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
    }

    val grainPoints = remember {
        Array(120) { i ->
            val fx = hash2d(i * 1.13f, 7.71f)
            val fy = hash2d(i * 2.41f, 3.19f)
            val fa = hash2d(i * 5.07f, 11.3f)
            Triple(fx, fy, fa)
        }
    }

    val cDeep = (if (isDarkTheme) colors[0] else colors[2]).applyTextureGrayscale(isGrayscale)
    val cMid = (if (isDarkTheme) colors[3] else colors[1]).applyTextureGrayscale(isGrayscale)
    val cGlow = (if (isDarkTheme) colors[2] else colors[3]).applyTextureGrayscale(isGrayscale)
    val cPeak = (if (isDarkTheme) colors[1] else colors[0]).applyTextureGrayscale(isGrayscale)
    val bgTop = (if (isDarkTheme) Color(0xFF040714) else Color(0xFFF6F8FF)).applyTextureGrayscale(isGrayscale)
    val bgBottom = (if (isDarkTheme) Color(0xFF0B1438) else Color(0xFFE0ECFF)).applyTextureGrayscale(isGrayscale)
    val glyphBaseColor = (if (isDarkTheme) Color(0xFFE8F1FF) else Color(0xFF1E3FD8)).applyTextureGrayscale(isGrayscale)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val t = timeSec
        val cellPx = cellSize.toPx().coerceAtLeast(6f)
        val cols = (w / cellPx).toInt().coerceIn(8, if (isPreview) 22 else 48)
        val rows = (h / cellPx).toInt().coerceIn(8, if (isPreview) 18 else 72)
        val stepX = w / cols
        val stepY = h / rows

        // 1. FIELD pass: base vertical sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(bgTop, cDeep.copy(alpha = 0.25f * gradientOpacity), bgBottom)
            )
        )

        // Flowing horizon wave crest
        val waveShiftX = sin(t * 0.45f * flow) * w * 0.14f
        val horizonCenterY = h * (0.62f + sin(t * 0.35f) * 0.03f)

        // 2. HALO & BLUR pass: soft layered horizon glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    cMid.copy(alpha = (0.55f + glow * 0.4f) * gradientOpacity),
                    cGlow.copy(alpha = 0.32f * gradientOpacity),
                    cDeep.copy(alpha = 0.18f * gradientOpacity),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f + waveShiftX, horizonCenterY),
                radius = maxOf(w, h) * (0.72f + softness * 0.25f)
            ),
            radius = maxOf(w, h) * (0.72f + softness * 0.25f),
            center = Offset(w * 0.5f + waveShiftX, horizonCenterY)
        )

        // Lower indigo horizon band
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.46f to cGlow.copy(alpha = 0.18f * gradientOpacity),
                    0.66f to cPeak.copy(alpha = (if (isDarkTheme) 0.42f else 0.22f) * gradientOpacity),
                    1.0f to cDeep.copy(alpha = (if (isDarkTheme) 0.72f else 0.38f) * gradientOpacity)
                )
            )
        )

        // 3. COMPOSITE pass: ASCII glyph matrix + pointer scramble + click wave ripple
        val charCount = characters.length
        glyphPaint.textSize = stepY * 0.76f
        val fontMetrics = glyphPaint.fontMetrics
        val baselineOffset = -(fontMetrics.ascent + fontMetrics.descent) / 2f

        val ptr = interactionState?.pointerNormalized
        val ptrEnergy = interactionState?.pointerEnergy ?: 0f
        val waveOrigin = interactionState?.waveOriginNormalized
        val waveProg = interactionState?.waveProgress ?: 1f

        val native = drawContext.canvas.nativeCanvas
        for (r in 0 until rows) {
            val ny = (r + 0.5f) / rows
            val cy = (r + 0.5f) * stepY
            for (c in 0 until cols) {
                val nx = (c + 0.5f) / cols
                val cx = (c + 0.5f) * stepX

                // Density culling
                val seed = hash2d(c.toFloat() * 1.7f, r.toFloat() * 2.3f)
                if (seed > density) continue

                // Horizon wave field intensity
                val horizonDist = ny - (0.58f + sin(nx * 5.2f + t * 0.85f * flow) * 0.065f +
                    cos(nx * 2.7f - t * 0.55f * flow) * 0.045f)
                val band = exp(-(horizonDist * horizonDist) / (0.045f + softness * 0.08f))
                val lowerFill = ((ny - 0.54f) * 1.6f).coerceIn(0f, 1f) * 0.55f
                var energy = (band + lowerFill).coerceIn(0f, 1f)

                // Subtle luminance flicker
                if (flicker > 0f) {
                    val flk = sin(t * (3.5f + seed * 5.5f) + seed * 24f)
                    energy = (energy + flk * flicker * 0.14f).coerceIn(0f, 1f)
                }

                // Interactive pointer scramble
                var scrambleBoost = 0f
                if (ptr != null && ptrEnergy > 0.01f) {
                    val dist = hypot(nx - ptr.x, ny - ptr.y)
                    if (dist < scrambleRadius * 1.8f) {
                        val influence = (1f - dist / (scrambleRadius * 1.8f)) * ptrEnergy
                        scrambleBoost = influence
                        energy = (energy + influence * 0.55f).coerceIn(0f, 1f)
                    }
                }

                // Click expanding wave ring
                if (waveOrigin != null && waveProg < 1f) {
                    val d = hypot(nx - waveOrigin.x, ny - waveOrigin.y)
                    val ringRadius = waveProg * 0.95f
                    val ringDelta = abs(d - ringRadius)
                    if (ringDelta < 0.09f) {
                        val waveStrength = (1f - ringDelta / 0.09f) * (1f - waveProg)
                        scrambleBoost = maxOf(scrambleBoost, waveStrength)
                        energy = (energy + waveStrength * 0.65f).coerceIn(0f, 1f)
                    }
                }

                if (energy < 0.10f) continue

                val baseIdx = floor(energy * (charCount - 1)).toInt()
                val scrambleOffset = if (scrambleBoost > 0.08f) {
                    ((sin(t * 28f + c * 3.1f + r * 5.7f) + 1f) * 0.5f * charCount).toInt()
                } else {
                    0
                }
                val ch = characters[(baseIdx + scrambleOffset) % charCount]
                if (ch == ' ') continue

                val alpha = (energy * glyphOpacity * (if (isDarkTheme) 0.92f else 0.72f)).coerceIn(0f, 1f)
                val tinted = if (scrambleBoost > 0.25f) {
                    cGlow.copy(alpha = alpha)
                } else {
                    glyphBaseColor.copy(alpha = alpha)
                }
                glyphPaint.color = tinted.toArgb()
                native.drawText(ch.toString(), cx, cy + baselineOffset, glyphPaint)
            }
        }

        // 4. Subtle film grain overlay
        if (grain > 0.005f && !isPreview) {
            val grainColor = Color.White.copy(alpha = (grain * 0.65f).coerceIn(0f, 0.2f))
                .applyTextureGrayscale(isGrayscale)
            val jitter = (t * 17f) % 1f
            for ((gx, gy, ga) in grainPoints) {
                val px = ((gx + jitter) % 1f) * w
                val py = ((gy + jitter * 0.61f) % 1f) * h
                drawCircle(
                    color = grainColor.copy(alpha = grainColor.alpha * ga),
                    radius = 1.1.dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }
    }
}

private fun hash2d(x: Float, y: Float): Float {
    val s = sin(x * 127.1f + y * 311.7f) * 43758.5453123f
    return s - floor(s)
}
