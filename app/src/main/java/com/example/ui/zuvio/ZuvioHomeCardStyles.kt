/*
From Uiverse.io by adamgiebl - https://uiverse.io/adamgiebl/strong-zebra-87
MIT License, Copyright (c) adamgiebl (Adam Giebl)
*/

/*
From Uiverse.io by SteveBloX - https://uiverse.io/SteveBloX/purple-panther-21
MIT License, Copyright (c) SteveBloX (SteveBloX)
*/

package com.example.ui.zuvio

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Color theme variants for [ZuvioGlossyHeroCard] (adapted from SteveBloX/purple-panther-21).
 */
enum class ZuvioGlossyCardVariant {
    RED,
    BLUE
}

/**
 * Home screen backdrop tones matched to the neumorphic Quick Tools tiles so opposing
 * light and dark extrusion shadows read crisply in both Light Mode and Dark Mode.
 */
object ZuvioHomeCardTokens {
    val LightBackdrop = Color(0xFFE0E0E0)
    val LightNeumorphicSurface = Color(0xFFE0E0E0)
    val LightNeumorphicShadowDark = Color(0xFFBEBEBE)
    val LightNeumorphicShadowLight = Color(0xFFFFFFFF)

    val DarkBackdrop = Color(0xFF21232B)
    val DarkNeumorphicSurface = Color(0xFF21232B)
    val DarkNeumorphicShadowDark = Color(0xFF121318)
    val DarkNeumorphicShadowLight = Color(0xFF2E313D)

    val LightHeroTextPrimary = Color(0xFF0F172A)
    val LightHeroTextSecondary = Color(0xFF334155)
    val DarkHeroTextPrimary = Color(0xFFFFFFFF)
    val DarkHeroTextSecondary = Color(0xFFD6DCE8)

    val RedAccent = Color(0xFFEF4444)
    val RedAccentDeep = Color(0xFFDC2626)
    val BlueGlow = Color(0xFF9DB1FF)
    val BluePressBorder = Color(0xFF2563EB)
    val BlueAccentDeep = Color(0xFF1D4ED8)
}

fun zuvioHomeBackdropColor(isDarkTheme: Boolean): Color =
    if (isDarkTheme) ZuvioHomeCardTokens.DarkBackdrop else ZuvioHomeCardTokens.LightBackdrop

/**
 * Soft extruded 3D neumorphic card used exclusively by the Home screen Quick Tools tiles.
 * Adapted proportionally from Uiverse.io `adamgiebl/strong-zebra-87`.
 */
@Composable
fun ZuvioNeumorphicToolCard(
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.96f
            isHovered -> 1.015f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 180),
        label = "zuvio_neu_scale"
    )
    val shadowDepth by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.42f
            isHovered -> 1.15f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 180),
        label = "zuvio_neu_shadow_depth"
    )

    val baseSurface = if (isDarkTheme) {
        ZuvioHomeCardTokens.DarkNeumorphicSurface
    } else {
        ZuvioHomeCardTokens.LightNeumorphicSurface
    }
    val shadowDark = if (isDarkTheme) {
        ZuvioHomeCardTokens.DarkNeumorphicShadowDark
    } else {
        ZuvioHomeCardTokens.LightNeumorphicShadowDark
    }
    val shadowLight = if (isDarkTheme) {
        ZuvioHomeCardTokens.DarkNeumorphicShadowLight
    } else {
        ZuvioHomeCardTokens.LightNeumorphicShadowLight
    }

    val bgState = com.example.model.LocalZuvioBackgroundState.current
    val suppressWhiteHalo = bgState.isCustomActive && !bgState.prefersDarkHeaderText

    val shape = RoundedCornerShape(cornerRadius)
    val darkPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val lightPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val rect = remember { RectF() }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                val offsetPx = 5.5.dp.toPx() * shadowDepth
                val blurPx = (11.dp.toPx() * shadowDepth).coerceAtLeast(1f)

                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas

                    // Bottom-right soft dark extrusion shadow
                    darkPaint.color = shadowDark.copy(
                        alpha = when {
                            suppressWhiteHalo -> 0.55f
                            isDarkTheme -> 0.92f
                            else -> 0.96f
                        }
                    ).toArgb()
                    darkPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                    rect.set(
                        offsetPx,
                        offsetPx,
                        size.width + offsetPx,
                        size.height + offsetPx
                    )
                    native.drawRoundRect(rect, radiusPx, radiusPx, darkPaint)

                    // Top-left opposing soft light highlight shadow
                    if (!suppressWhiteHalo) {
                        lightPaint.color = shadowLight.copy(
                            alpha = when {
                                bgState.isCustomActive -> 0.52f
                                isDarkTheme -> 0.85f
                                else -> 0.98f
                            }
                        ).toArgb()
                        lightPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                        rect.set(
                            -offsetPx,
                            -offsetPx,
                            size.width - offsetPx,
                            size.height - offsetPx
                        )
                        native.drawRoundRect(rect, radiusPx, radiusPx, lightPaint)
                    }
                }
            }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = if (isPressed) {
                        listOf(
                            shadowDark.copy(alpha = if (isDarkTheme) 0.25f else 0.12f),
                            baseSurface
                        )
                    } else {
                        listOf(
                            if (isDarkTheme) Color(0xFF252832) else Color(0xFFE7E7E7),
                            baseSurface,
                            if (isDarkTheme) Color(0xFF1D1F27) else Color(0xFFDADADA)
                        )
                    },
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .drawWithContent {
                drawContent()
                val strokeColor = if (isDarkTheme) {
                    Color.White.copy(alpha = if (isPressed) 0.04f else 0.07f)
                } else {
                    Color.White.copy(alpha = if (isPressed) 0.22f else 0.45f)
                }
                val r = cornerRadius.toPx()
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                    size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(
                    bounded = true,
                    color = if (isDarkTheme) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.1f)
                ),
                role = Role.Button,
                onClick = onClick
            ),
        content = content
    )
}

/**
 * Glossy 3D glassmorphic hero card used exclusively by the two top Home screen cards
 * (`New video` in [ZuvioGlossyCardVariant.RED] and `Edit photo` in [ZuvioGlossyCardVariant.BLUE]).
 * Adapted proportionally from Uiverse.io `SteveBloX/purple-panther-21`.
 */
@Composable
fun ZuvioGlossyHeroCard(
    variant: ZuvioGlossyCardVariant,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 300),
        label = "zuvio_glossy_scale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = when (variant) {
            ZuvioGlossyCardVariant.RED -> if (isPressed || isHovered) 0.55f else 0.25f
            ZuvioGlossyCardVariant.BLUE -> if (isPressed || isHovered) 0.50f else 0.20f
        },
        animationSpec = tween(durationMillis = 300),
        label = "zuvio_glossy_outer_glow"
    )

    val outerGlowColor = when (variant) {
        ZuvioGlossyCardVariant.RED -> ZuvioHomeCardTokens.RedAccent
        ZuvioGlossyCardVariant.BLUE -> ZuvioHomeCardTokens.BlueGlow
    }
    val innerGlowColor = when (variant) {
        ZuvioGlossyCardVariant.RED -> ZuvioHomeCardTokens.RedAccent.copy(alpha = if (isDarkTheme) 0.45f else 0.60f)
        ZuvioGlossyCardVariant.BLUE -> ZuvioHomeCardTokens.BlueGlow.copy(alpha = if (isDarkTheme) 0.45f else 0.60f)
    }
    val activeBorderColor = when (variant) {
        ZuvioGlossyCardVariant.RED -> ZuvioHomeCardTokens.RedAccent
        ZuvioGlossyCardVariant.BLUE -> ZuvioHomeCardTokens.BluePressBorder
    }
    val animatedBorderColor by animateColorAsState(
        targetValue = when {
            isPressed -> activeBorderColor
            isHovered -> activeBorderColor.copy(alpha = 0.55f)
            isDarkTheme -> outerGlowColor.copy(alpha = 0.30f)
            else -> Color.White.copy(alpha = 0.78f)
        },
        animationSpec = tween(durationMillis = 240),
        label = "zuvio_glossy_border"
    )

    // Translucent glass fill simulating backdrop-filter: blur(7px) in Light & Dark Mode
    val glassBrush = remember(variant, isDarkTheme) {
        when (variant) {
            ZuvioGlossyCardVariant.RED -> if (isDarkTheme) {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xD6421922),
                        Color(0xCC2C131A),
                        Color(0xD9581C24)
                    )
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xD9FFF6F6),
                        Color(0xB8FEECEB),
                        Color(0xC7FECACA)
                    )
                )
            }
            ZuvioGlossyCardVariant.BLUE -> if (isDarkTheme) {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xD61F2640),
                        Color(0xCC171B2E),
                        Color(0xD928335A)
                    )
                )
            } else {
                // Preserves original rgba(255, 255, 255, 0.5) luminous glass look
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xB8FFFFFF),
                        Color(0x80FFFFFF),
                        Color(0x99EBF0FF)
                    )
                )
            }
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val outerShadowPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val shadowRect = remember { RectF() }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                val dropY = 14.dp.toPx()
                val blurPx = (if (isPressed || isHovered) 26.dp else 20.dp).toPx()

                drawIntoCanvas { canvas ->
                    outerShadowPaint.color = outerGlowColor.copy(alpha = glowAlpha).toArgb()
                    outerShadowPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                    shadowRect.set(
                        2.dp.toPx(),
                        dropY * 0.45f,
                        size.width - 2.dp.toPx(),
                        size.height + dropY * 0.72f
                    )
                    canvas.nativeCanvas.drawRoundRect(
                        shadowRect,
                        radiusPx,
                        radiusPx,
                        outerShadowPaint
                    )
                }
            }
            .clip(shape)
            .background(glassBrush)
            .drawWithContent {
                val w = size.width
                val h = size.height

                // Bottom-right inner colored glow (inset -10px -10px 20px 0)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(innerGlowColor, Color.Transparent),
                        center = Offset(w * 0.96f, h * 1.02f),
                        radius = maxOf(w, h) * 0.92f
                    )
                )

                // Top glossy white highlight rim (inset 0px 10px 20px 0 rgb(255, 255, 255))
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDarkTheme) 0.24f else 0.88f),
                            Color.White.copy(alpha = if (isDarkTheme) 0.05f else 0.22f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.42f
                    )
                )

                // Subtle diagonal specular gloss streak across upper-left glass
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDarkTheme) 0.12f else 0.36f),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w * 0.65f, h * 0.55f)
                    )
                )

                drawContent()
            }
            .border(width = 1.dp, color = animatedBorderColor, shape = shape)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(
                    bounded = true,
                    color = outerGlowColor.copy(alpha = 0.24f)
                ),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}
