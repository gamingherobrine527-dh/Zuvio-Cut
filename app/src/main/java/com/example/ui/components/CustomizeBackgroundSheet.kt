package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppBackgroundTexture
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted

/**
 * Profile -> Background customization drawer displaying:
 * 1. Normal <-> Black & White segmented toggle (applies grayscale strictly to the background layer)
 * 2. Dynamic Default card reflecting current Light/White or Dark theme
 * 3. Live mini-preview title cards for all 6 custom background textures
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeBackgroundSheet(
    selectedTexture: AppBackgroundTexture,
    isGrayscale: Boolean,
    isDarkTheme: Boolean,
    onSelectTexture: (AppBackgroundTexture) -> Unit,
    onToggleGrayscale: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allTextures = AppBackgroundTexture.entries

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZuvioCharcoal,
        contentColor = ZuvioSilver,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp)
                .testTag("customize_background_sheet")
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ZuvioCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Customize Background",
                            tint = ZuvioCyan,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Customize Background",
                            style = MaterialTheme.typography.titleMedium,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Applies behind all tabs • UI stays crisp",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("bg_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = ZuvioSilverMuted
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Color Mode Segmented Toggle: Normal <-> Black & White
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ZuvioElevated,
                border = BorderStroke(1.dp, ZuvioBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BackgroundColorModeSegment(
                        label = "Normal",
                        selected = !isGrayscale,
                        isDarkTheme = isDarkTheme,
                        onClick = { onToggleGrayscale(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bg_mode_normal")
                    )
                    BackgroundColorModeSegment(
                        label = "Black & White",
                        selected = isGrayscale,
                        isDarkTheme = isDarkTheme,
                        onClick = { onToggleGrayscale(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bg_mode_bw")
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Scrollable Grid: Slot 1 (Dynamic Default Full-Width) + Slots 2..7 (2-Column Cards)
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = allTextures,
                    key = { it.id },
                    span = { item ->
                        if (item == AppBackgroundTexture.DEFAULT) GridItemSpan(2)
                        else GridItemSpan(1)
                    }
                ) { texture ->
                    val isDefault = texture == AppBackgroundTexture.DEFAULT
                    val displayTitle = if (isDefault) {
                        if (isDarkTheme) "Default (Dark Mode)" else "Default (White Mode)"
                    } else {
                        texture.title
                    }
                    val displaySubtitle = if (isDefault) {
                        "Removes custom texture overlay and restores standard theme"
                    } else {
                        texture.subtitle
                    }
                    BackgroundTextureOptionCard(
                        texture = texture,
                        title = displayTitle,
                        subtitle = displaySubtitle,
                        selected = texture == selectedTexture,
                        isGrayscale = isGrayscale,
                        isDarkTheme = isDarkTheme,
                        isFullWidth = isDefault,
                        onClick = { onSelectTexture(texture) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BackgroundColorModeSegment(
    label: String,
    selected: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            selected && isDarkTheme -> ZuvioCrimson
            selected -> Color(0xFF0F172A)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 180),
        label = "bg_mode_segment_bg"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            selected -> Color.White
            else -> ZuvioSilverMuted
        },
        animationSpec = tween(durationMillis = 180),
        label = "bg_mode_segment_fg"
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun BackgroundTextureOptionCard(
    texture: AppBackgroundTexture,
    title: String,
    subtitle: String,
    selected: Boolean,
    isGrayscale: Boolean,
    isDarkTheme: Boolean,
    isFullWidth: Boolean,
    onClick: () -> Unit
) {
    val accent = if (isDarkTheme) ZuvioCyan else ZuvioCrimson
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("bg_option_${texture.id}"),
        shape = RoundedCornerShape(16.dp),
        color = ZuvioElevated,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else ZuvioBorder
        )
    ) {
        if (isFullWidth) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(86.dp)
                        .height(58.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .border(1.dp, ZuvioBorder, RoundedCornerShape(11.dp))
                ) {
                    ZuvioBackgroundTexturePreview(
                        texture = texture,
                        isGrayscale = isGrayscale,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (selected) {
                        SelectedCheckBadge(
                            accent = accent,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = ZuvioSilver,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuvioSilverMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .border(1.dp, ZuvioBorder.copy(alpha = 0.7f), RoundedCornerShape(11.dp))
                ) {
                    ZuvioBackgroundTexturePreview(
                        texture = texture,
                        isGrayscale = isGrayscale,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (selected) {
                        SelectedCheckBadge(
                            accent = accent,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                        )
                    }
                    if (isGrayscale) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.62f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(5.dp)
                        ) {
                            Text(
                                text = "B&W",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.padding(horizontal = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = ZuvioSilver,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = texture.attribution.ifBlank { subtitle },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = ZuvioSilverMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedCheckBadge(
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(accent)
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = "Selected",
            tint = Color.White,
            modifier = Modifier.size(13.dp)
        )
    }
}
