/*
From Uiverse.io by kencode7 - https://uiverse.io/kencode7/perfect-puma-86
MIT License, Copyright (c) kencode7 (Kenneth Nwobi)
*/

/*
From Uiverse.io by adilsarfraz02 - https://uiverse.io/adilsarfraz02/sweet-termite-95
MIT License, Copyright (c) adilsarfraz02 (ADil Sarfraz)
*/

/*
From Uiverse.io by SelfMadeSystem - https://uiverse.io/SelfMadeSystem/smart-termite-74
MIT License, Copyright (c) SelfMadeSystem (SelfMadeSystem)
*/

/*
From Uiverse.io by artvelog - https://uiverse.io/artvelog/splendid-quail-83
MIT License, Copyright (c) artvelog (Artvelog)
*/

/*
From Uiverse.io by sinful_9361 - https://uiverse.io/sinful_9361/proud-kangaroo-29
MIT License, Copyright (c) jaykdoe, sinful_9361 (sinful)
*/

package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.example.model.AppBackgroundTexture
import com.example.model.applyTextureGrayscale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen non-intrusive background texture layer mounted behind the app Scaffold.
 * Every texture supports clean Normal <-> Black & White rendering strictly on this layer
 * so foreground cards, icons, buttons, and text are never desaturated.
 */
@Composable
fun ZuvioBackgroundLayer(
    texture: AppBackgroundTexture,
    isGrayscale: Boolean,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    asciiInteractionState: GradientAsciiInteractionState? = null
) {
    if (texture == AppBackgroundTexture.DEFAULT) return

    Box(modifier = modifier.fillMaxSize()) {
        when (texture) {
            AppBackgroundTexture.DEFAULT -> Unit
            AppBackgroundTexture.CYAN_GRID -> CyanPurpleGridTexture(
                isGrayscale = isGrayscale,
                isPreview = false
            )
            AppBackgroundTexture.POLKA_GRID -> PolkaDotGridTexture(
                isGrayscale = isGrayscale,
                isPreview = false
            )
            AppBackgroundTexture.RGB_MATRIX -> RgbDotMatrixTexture(
                isGrayscale = isGrayscale,
                isPreview = false
            )
            AppBackgroundTexture.NOTEBOOK -> NotebookPaperTexture(
                isGrayscale = isGrayscale,
                isPreview = false
            )
            AppBackgroundTexture.STARRY_NIGHT -> StarryNightParallaxTexture(
                isGrayscale = isGrayscale,
                isPreview = false
            )
            AppBackgroundTexture.GRADIENT_ASCII -> GradientAsciiBackdrop(
                isDarkTheme = isDarkTheme,
                isGrayscale = isGrayscale,
                isPreview = false,
                interactionState = asciiInteractionState
            )
        }
    }
}

/**
 * Compact live mini-preview rendered inside each card in Customize Background.
 */
@Composable
fun ZuvioBackgroundTexturePreview(
    texture: AppBackgroundTexture,
    isGrayscale: Boolean,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        when (texture) {
            AppBackgroundTexture.DEFAULT -> {
                if (isDarkTheme) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF14161F), Color(0xFF21232B), Color(0xFF0A0A0C))
                                )
                            )
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9), Color(0xFFE0E0E0))
                                )
                            )
                    )
                }
            }
            AppBackgroundTexture.CYAN_GRID -> CyanPurpleGridTexture(
                isGrayscale = isGrayscale,
                isPreview = true
            )
            AppBackgroundTexture.POLKA_GRID -> PolkaDotGridTexture(
                isGrayscale = isGrayscale,
                isPreview = true
            )
            AppBackgroundTexture.RGB_MATRIX -> RgbDotMatrixTexture(
                isGrayscale = isGrayscale,
                isPreview = true
            )
            AppBackgroundTexture.NOTEBOOK -> NotebookPaperTexture(
                isGrayscale = isGrayscale,
                isPreview = true
            )
            AppBackgroundTexture.STARRY_NIGHT -> StarryNightParallaxTexture(
                isGrayscale = isGrayscale,
                isPreview = true
            )
            AppBackgroundTexture.GRADIENT_ASCII -> GradientAsciiBackdrop(
                isDarkTheme = isDarkTheme,
                isGrayscale = isGrayscale,
                isPreview = true
            )
        }
    }
}

/**
 * Texture 1: Cyan-to-Purple Vertical Grid (adapted from `kencode7/perfect-puma-86`).
 */
@Composable
private fun CyanPurpleGridTexture(
    isGrayscale: Boolean,
    isPreview: Boolean,
    modifier: Modifier = Modifier
) {
    val cyan = Color(0xFF0ED2DA).applyTextureGrayscale(isGrayscale)
    val purple = Color(0xFF5F29C7).applyTextureGrayscale(isGrayscale)
    val lineColor = Color(0xFFCCCCCC).applyTextureGrayscale(isGrayscale)

    Canvas(modifier = modifier.fillMaxSize()) {
        // Base horizontal gradient: #0ed2da -> #5f29c7
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(cyan, purple)
            )
        )
        // Top vertical white wash fading cleanly from 0%..40% solid white to 100% transparent
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White,
                    0.40f to Color.White,
                    1.0f to Color.White.copy(alpha = 0f)
                )
            )
        )
        // Vertical 1px grid lines every 50dp (scaled in preview), masked down to 0% alpha at 70% height
        val spacing = if (isPreview) 16.dp.toPx() else 50.dp.toPx()
        val lineStroke = if (isPreview) 0.8.dp.toPx() else 1.dp.toPx()
        val fadeBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to lineColor.copy(alpha = 1f),
                0.70f to lineColor.copy(alpha = 0f),
                1.0f to Color.Transparent
            )
        )
        var x = spacing
        while (x < size.width) {
            drawLine(
                brush = fadeBrush,
                start = Offset(x, 0f),
                end = Offset(x, size.height * 0.72f),
                strokeWidth = lineStroke
            )
            x += spacing
        }
    }
}

/**
 * Texture 2: Polka Dot Grid (adapted from `adilsarfraz02/sweet-termite-95`).
 */
@Composable
private fun PolkaDotGridTexture(
    isGrayscale: Boolean,
    isPreview: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = Color(0xFFE5E5F7).applyTextureGrayscale(isGrayscale)
    val dot = Color(0xFF000000).applyTextureGrayscale(isGrayscale)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = bg)
        val step = if (isPreview) 12.dp.toPx() else 30.dp.toPx()
        val radius = if (isPreview) 1.dp.toPx() else 1.35.dp.toPx()
        var y = step * 0.5f
        while (y < size.height + step) {
            var x = step * 0.5f
            while (x < size.width + step) {
                drawCircle(color = dot, radius = radius, center = Offset(x, y))
                x += step
            }
            y += step
        }
    }
}

/**
 * Texture 3: Animated RGB Dot Matrix (adapted from `SelfMadeSystem/smart-termite-74`).
 * When [isGrayscale] is true, every hue-rotated glow renders cleanly in smooth monochrome.
 */
@Composable
private fun RgbDotMatrixTexture(
    isGrayscale: Boolean,
    isPreview: Boolean,
    modifier: Modifier = Modifier
) {
    val driftPhase: Float
    val hueDeg: Float
    if (isPreview) {
        driftPhase = 0.22f
        hueDeg = 28f
    } else {
        val transition = rememberInfiniteTransition(label = "bg_tex_rgb_matrix")
        val animDrift by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 40_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bg_tex_wee"
        )
        val animHue by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bg_tex_filt"
        )
        driftPhase = animDrift
        hueDeg = animHue
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Deep black canvas base
        drawRect(color = Color.Black)

        // Drifting radial RGBY glows with continuous hue rotation
        val angle = driftPhase * (2f * PI.toFloat())
        val glowColors = listOf(
            Color.hsl((0f + hueDeg) % 360f, 1f, 0.50f),
            Color.hsl((60f + hueDeg) % 360f, 1f, 0.50f),
            Color.hsl((120f + hueDeg) % 360f, 1f, 0.50f),
            Color.hsl((240f + hueDeg) % 360f, 1f, 0.54f)
        ).map { it.applyTextureGrayscale(isGrayscale) }

        val centers = listOf(
            Offset(w * (0.28f + 0.34f * sin(angle * 2f)), h * (0.30f + 0.28f * cos(angle * 3f))),
            Offset(w * (0.72f + 0.28f * cos(angle * 2f + 1.1f)), h * (0.42f + 0.32f * sin(angle * 2f))),
            Offset(w * (0.38f + 0.36f * sin(angle * 3f + 2.4f)), h * (0.72f + 0.24f * cos(angle * 2f))),
            Offset(w * (0.64f + 0.30f * cos(angle * 3f + 0.7f)), h * (0.24f + 0.34f * sin(angle * 3f)))
        )

        val glowRadius = maxOf(w, h) * 0.72f
        glowColors.forEachIndexed { idx, c ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.copy(alpha = 0.92f), Color.Transparent),
                    center = centers[idx],
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = centers[idx]
            )
        }

        // Staggered hexagonal dot-matrix black mask overlay (12px x 20.78px scaled proportionally)
        val cellX = if (isPreview) 8.dp.toPx() else 12.dp.toPx()
        val cellY = cellX * 1.7320508f
        val holeRadius = if (isPreview) 1.35.dp.toPx() else 1.85.dp.toPx()

        val maskPath = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
            var row = -1
            while (row * (cellY * 0.5f) < h + cellY) {
                val y = row * (cellY * 0.5f)
                val xShift = if (row % 2 != 0) cellX * 0.5f else 0f
                var x = -cellX + xShift
                while (x < w + cellX) {
                    addOval(
                        androidx.compose.ui.geometry.Rect(
                            left = x - holeRadius,
                            top = y - holeRadius,
                            right = x + holeRadius,
                            bottom = y + holeRadius
                        )
                    )
                    x += cellX
                }
                row++
            }
        }
        drawPath(path = maskPath, color = Color.Black.copy(alpha = 0.96f))
    }
}

/**
 * Texture 4: Notebook Paper Lines (adapted from `artvelog/splendid-quail-83`).
 */
@Composable
private fun NotebookPaperTexture(
    isGrayscale: Boolean,
    isPreview: Boolean,
    modifier: Modifier = Modifier
) {
    val paperBg = Color(0xFFF1F1F1).applyTextureGrayscale(isGrayscale)
    val marginPink = Color(0xFFFFB4B8).applyTextureGrayscale(isGrayscale)
    val ruleGray = Color(0xFFE1E1E1).applyTextureGrayscale(isGrayscale)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = paperBg)

        // Horizontal ruled lines every 30dp (scaled in mini-preview)
        val rowStep = if (isPreview) 10.dp.toPx() else 30.dp.toPx()
        val ruleWidth = if (isPreview) 0.9.dp.toPx() else 1.5.dp.toPx()
        var y = rowStep
        while (y < size.height) {
            drawLine(
                color = ruleGray,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = ruleWidth
            )
            y += rowStep
        }

        // Vertical margin line at 50dp (2dp wide)
        val marginX = if (isPreview) 18.dp.toPx() else 50.dp.toPx()
        val marginWidth = if (isPreview) 1.5.dp.toPx() else 2.2.dp.toPx()
        drawLine(
            color = marginPink,
            start = Offset(marginX, 0f),
            end = Offset(marginX, size.height),
            strokeWidth = marginWidth,
            cap = StrokeCap.Butt
        )
    }
}

/**
 * Texture 5: Starry Night Parallax (adapted from `sinful_9361/proud-kangaroo-29`).
 * 3 deterministic starfield layers moving continuously upward with seamless wrap.
 */
@Composable
private fun StarryNightParallaxTexture(
    isGrayscale: Boolean,
    isPreview: Boolean,
    modifier: Modifier = Modifier
) {
    val p1: Float
    val p2: Float
    val p3: Float
    if (isPreview) {
        p1 = 0f
        p2 = 0f
        p3 = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "bg_tex_stars_parallax")
        val a1 by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(50_000, easing = LinearEasing)),
            label = "stars_layer_1"
        )
        val a2 by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(100_000, easing = LinearEasing)),
            label = "stars_layer_2"
        )
        val a3 by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(150_000, easing = LinearEasing)),
            label = "stars_layer_3"
        )
        p1 = a1
        p2 = a2
        p3 = a3
    }

    val farStars = remember { generateDeterministicStars(count = 160, seedOffset = 17) }
    val midStars = remember { generateDeterministicStars(count = 72, seedOffset = 109) }
    val nearStars = remember { generateDeterministicStars(count = 32, seedOffset = 313) }

    val zenithColor = Color(0xFF090A0F).applyTextureGrayscale(isGrayscale)
    val horizonColor = Color(0xFF321B35).applyTextureGrayscale(isGrayscale)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Deep night-sky radial gradient centered at bottom (#321b35 -> #090a0f)
        drawRect(color = zenithColor)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(horizonColor, zenithColor),
                center = Offset(w * 0.5f, h * 1.02f),
                radius = maxOf(w, h) * 1.05f
            )
        )

        clipRect {
            val scale = if (isPreview) 0.55f else 1f
            drawStarLayer(farStars, progress = p1, radiusPx = 0.8.dp.toPx() * scale, alpha = 0.72f)
            drawStarLayer(midStars, progress = p2, radiusPx = 1.35.dp.toPx() * scale, alpha = 0.86f)
            drawStarLayer(nearStars, progress = p3, radiusPx = 1.95.dp.toPx() * scale, alpha = 0.96f)
        }
    }
}

private data class NormalizedStar(val x: Float, val y: Float, val alphaMul: Float)

private fun generateDeterministicStars(count: Int, seedOffset: Int): List<NormalizedStar> {
    var s = seedOffset * 1103515245 + 12345
    fun nextFloat(): Float {
        s = s * 1103515245 + 12345
        val bits = (s ushr 8) and 0xFFFFFF
        return bits / 16777216f
    }
    return List(count) {
        NormalizedStar(
            x = nextFloat(),
            y = nextFloat(),
            alphaMul = 0.55f + nextFloat() * 0.45f
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStarLayer(
    stars: List<NormalizedStar>,
    progress: Float,
    radiusPx: Float,
    alpha: Float
) {
    val w = size.width
    val h = size.height
    for (star in stars) {
        var ny = (star.y - progress) % 1f
        if (ny < 0f) ny += 1f
        drawCircle(
            color = Color.White.copy(alpha = (alpha * star.alphaMul).coerceIn(0f, 1f)),
            radius = radiusPx,
            center = Offset(star.x * w, ny * h)
        )
    }
}
