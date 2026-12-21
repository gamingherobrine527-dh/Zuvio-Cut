package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.AnimatedFrameRenderer
import com.example.model.AnimatedFrameConfig
import com.example.model.AnimatedFrameShape
import com.example.model.AnimatedFrameStyle
import kotlinx.coroutines.delay

/**
 * Paid "Animated Frame Decorations" Video & PIP Overlay Drawer.
 * Features category tabs, live Circle / Square / Rounded Square / 9:16-16:9 animated preview cards,
 * Heart/Favorite toggle, color-variant dot swatches, Full Stage vs Wrap Selected PIP target fit,
 * PRO / PAID Play Billing badge, and direct Add to Timeline action.
 */
@Composable
fun AnimatedFramesShopContent(
    favoriteFrameIds: Set<String>,
    hasSelectedPipTarget: Boolean = false,
    selectedPipLabel: String? = null,
    onToggleFavorite: (String) -> Unit,
    onAddFrameToTimeline: ((AnimatedFrameConfig, wrapSelectedPip: Boolean) -> Unit)? = null,
    onOpenProUpgrade: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = remember {
        listOf("All", "Creatures", "Dark Fantasy", "Ethereal", "Pop & Editorial", "Favorites")
    }
    var selectedCategory by remember { mutableStateOf("All") }
    var wrapSelectedPip by remember(hasSelectedPipTarget) { mutableStateOf(hasSelectedPipTarget) }
    var previewShape by remember(wrapSelectedPip) {
        mutableStateOf(if (wrapSelectedPip) AnimatedFrameShape.ROUNDED_SQUARE else AnimatedFrameShape.RECT)
    }
    val selectedColorMap = remember {
        mutableStateMapOf<String, Int>().apply {
            AnimatedFrameStyle.entries.forEach { put(it.id, 0) }
        }
    }

    var animTimeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(44L)
            animTimeMs += 44L
        }
    }

    val filteredFrames = remember(selectedCategory, favoriteFrameIds) {
        when (selectedCategory) {
            "All" -> AnimatedFrameStyle.entries
            "Favorites" -> AnimatedFrameStyle.entries.filter { it.id in favoriteFrameIds }
            else -> AnimatedFrameStyle.entries.filter { it.category == selectedCategory }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Shop banner header with Shape Mode Toggle (Circle / Square / 9:16)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF141522),
            border = BorderStroke(1.dp, Color(0xFF2D3150)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Animated Frame Decorations",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Surface(
                        onClick = onOpenProUpgrade,
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFF59E0B),
                        modifier = Modifier.testTag("frames_shop_pro_pill")
                    ) {
                        Text(
                            text = "PRO / PAID",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF18181B),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                // Target Fit Mode: Wrap Full Video Stage vs Wrap Selected PIP Overlay
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Apply to:",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                    Surface(
                        onClick = { wrapSelectedPip = false },
                        shape = RoundedCornerShape(8.dp),
                        color = if (!wrapSelectedPip) Color(0xFF4A8FD2) else Color(0xFF1E2235),
                        modifier = Modifier.testTag("frame_target_stage")
                    ) {
                        Text(
                            text = "Full Video Stage",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!wrapSelectedPip) Color.White else Color(0xFFCBD5E1),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        onClick = { if (hasSelectedPipTarget) wrapSelectedPip = true },
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            wrapSelectedPip && hasSelectedPipTarget -> Color(0xFFE86FA5)
                            hasSelectedPipTarget -> Color(0xFF1E2235)
                            else -> Color(0xFF1E2235).copy(alpha = 0.45f)
                        },
                        modifier = Modifier.testTag("frame_target_pip")
                    ) {
                        Text(
                            text = if (hasSelectedPipTarget) "Wrap PIP (${selectedPipLabel?.take(10) ?: "Overlay"})" else "Wrap Selected PIP",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasSelectedPipTarget) Color.White else Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }

                // Shape Selector pills (Circle, Square, Rounded, 9:16 / 16:9)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Shape:",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                    AnimatedFrameShape.entries.forEach { shape ->
                        val active = previewShape == shape
                        Surface(
                            onClick = { previewShape = shape },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) Color(0xFF4A8FD2) else Color(0xFF1E2235),
                            modifier = Modifier.testTag("frame_shape_${shape.name.lowercase()}")
                        ) {
                            Text(
                                text = shape.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.White else Color(0xFFCBD5E1),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Category filter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = {
                        Text(
                            text = if (cat == "Favorites") "Favorites (${favoriteFrameIds.size})" else cat,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    modifier = Modifier.testTag("frame_cat_${cat.lowercase().replace(" ", "_")}")
                )
            }
        }

        if (filteredFrames.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Tap the Heart icon on any animated frame to bookmark it to your Favorites.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
            ) {
                items(filteredFrames, key = { it.id }) { style ->
                    val variantIdx = (selectedColorMap[style.id] ?: 0)
                        .coerceIn(0, style.variantSwatches.lastIndex)
                    val isFav = style.id in favoriteFrameIds

                    AnimatedFrameShopCard(
                        style = style,
                        variantIdx = variantIdx,
                        previewShape = previewShape,
                        animTimeMs = animTimeMs,
                        isFavorite = isFav,
                        wrapSelectedPip = wrapSelectedPip && hasSelectedPipTarget,
                        onSelectVariant = { selectedColorMap[style.id] = it },
                        onToggleFavorite = { onToggleFavorite(style.id) },
                        onAddToTimeline = {
                            onAddFrameToTimeline?.invoke(
                                AnimatedFrameConfig(
                                    style = style,
                                    colorVariantIndex = variantIdx,
                                    shape = previewShape,
                                    animationSpeed = 1.0f
                                ),
                                wrapSelectedPip && hasSelectedPipTarget
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedFrameShopCard(
    style: AnimatedFrameStyle,
    variantIdx: Int,
    previewShape: AnimatedFrameShape,
    animTimeMs: Long,
    isFavorite: Boolean,
    wrapSelectedPip: Boolean,
    onSelectVariant: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToTimeline: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF141521),
        border = BorderStroke(1.dp, Color(0xFF282B42)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("frame_card_${style.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Live Dark Studio Preview Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.12f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF22253A), Color(0xFF10111A))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Sample video/PIP silhouette inside the frame so users immediately see how Circle/Square/Rounded/Rect wraps
                val innerMod = when (previewShape) {
                    AnimatedFrameShape.CIRCLE -> Modifier.size(64.dp).clip(CircleShape)
                    AnimatedFrameShape.SQUARE -> Modifier.size(64.dp).clip(RoundedCornerShape(4.dp))
                    AnimatedFrameShape.ROUNDED_SQUARE -> Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                    AnimatedFrameShape.RECT -> Modifier.width(56.dp).height(84.dp).clip(RoundedCornerShape(8.dp))
                }
                Box(
                    modifier = innerMod.background(
                        Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Person,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(28.dp)
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        AnimatedFrameRenderer.drawAnimatedFrame(
                            canvas = canvas.nativeCanvas,
                            config = AnimatedFrameConfig(
                                style = style,
                                colorVariantIndex = variantIdx,
                                shape = previewShape,
                                animationSpeed = 1.0f
                            ),
                            width = size.width,
                            height = size.height,
                            timeMs = animTimeMs,
                            insetFraction = if (previewShape == AnimatedFrameShape.RECT) 0.14f else 0.17f
                        )
                    }
                }

                // All animated frames unlocked — no PRO/PAID badge rendered.

                // Heart / Favorite toggle top-right
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(32.dp)
                        .testTag("frame_fav_${style.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite frame",
                        tint = if (isFavorite) Color(0xFFF43F5E) else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Title & Variant name
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = style.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = style.variantNames.getOrElse(variantIdx) { style.category },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Interactive Color-Variant Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                style.variantSwatches.forEachIndexed { idx, hex ->
                    val chosen = idx == variantIdx
                    Box(
                        modifier = Modifier
                            .size(if (chosen) 20.dp else 16.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (chosen) 2.dp else 1.dp,
                                color = if (chosen) Color.White else Color.White.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                            .clickable { onSelectVariant(idx) }
                            .testTag("frame_swatch_${style.id}_$idx")
                    )
                }
            }

            // Primary Action: Drop Animated Frame directly onto Video Timeline (Full Stage or Wrap Selected PIP)
            Button(
                onClick = onAddToTimeline,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (wrapSelectedPip) Color(0xFFE86FA5) else Color(0xFF4A8FD2),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .testTag("frame_try_${style.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (wrapSelectedPip) "Wrap Selected PIP" else "Add to Timeline",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}
