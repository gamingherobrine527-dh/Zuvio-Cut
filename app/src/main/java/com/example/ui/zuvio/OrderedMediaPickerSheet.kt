package com.example.ui.zuvio

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted

private val OrderedBlueAccent = Color(0xFF2563EB)

/**
 * Full-screen zero-permission Staged Ordered Media Selector.
 *
 * - Receives multiple photos/videos picked via Android Photo Picker (zero storage permissions).
 * - Tracks exact chronological 1, 2, 3 tap order:
 *     * Tapping an unselected item assigns the next sequential number (1, 2, 3...).
 *     * Tapping a numbered item deselects it and automatically re-numbers remaining items.
 * - Anchors a floating small blue circular checkmark (✓) button on the bottom-right whenever >= 1 item is selected.
 * - Tapping the floating blue checkmark (✓) immediately closes the picker and returns items in exact 1 -> 2 -> 3 order.
 */
@Composable
fun OrderedMediaPickerOverlay(
    title: String,
    subtitle: String,
    initialUris: List<Uri>,
    imagesOnly: Boolean,
    onConfirmOrderedUris: (List<Uri>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val stagedUris = remember(initialUris) {
        mutableStateListOf<Uri>().apply { addAll(initialUris.distinct()) }
    }
    // Pre-select in exact tapped order so 1, 2, 3 badges appear immediately and can be tapped to toggle/re-order!
    val selectedOrder = remember(initialUris) {
        mutableStateListOf<Uri>().apply { addAll(initialUris.distinct()) }
    }

    val addMoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { picked ->
        if (picked.isNotEmpty()) {
            picked.forEach { uri ->
                if (uri !in stagedUris) {
                    stagedUris.add(uri)
                }
                if (uri !in selectedOrder) {
                    selectedOrder.add(uri)
                }
            }
        }
    }

    BackHandler { onDismiss() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ordered_media_picker_overlay"),
        color = ZuvioObsidian,
        contentColor = ZuvioSilver
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ordered_picker_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel media selection",
                            tint = ZuvioSilver
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = ZuvioSilverMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val req = PickVisualMediaRequest(
                                    if (imagesOnly) ActivityResultContracts.PickVisualMedia.ImageOnly
                                    else ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                )
                                addMoreLauncher.launch(req)
                            }
                            .testTag("ordered_picker_add_more"),
                        shape = RoundedCornerShape(10.dp),
                        color = ZuvioElevated,
                        border = BorderStroke(1.dp, ZuvioBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Add more media",
                                tint = OrderedBlueAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelSmall,
                                color = ZuvioSilver,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Helpful 1 -> 2 -> 3 Order Control Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedOrder.isEmpty()) {
                            "Tap items in 1, 2, 3 order to select"
                        } else {
                            "${selectedOrder.size} selected in 1 → ${selectedOrder.size} order • Tap to toggle"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = OrderedBlueAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (selectedOrder.isNotEmpty()) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZuvioCrimson,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedOrder.clear() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("ordered_picker_clear")
                        )
                    } else if (stagedUris.isNotEmpty()) {
                        Text(
                            text = "Select All",
                            style = MaterialTheme.typography.labelMedium,
                            color = OrderedBlueAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedOrder.addAll(stagedUris) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                HorizontalDivider(color = ZuvioBorder)

                if (stagedUris.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Collections,
                                contentDescription = null,
                                tint = ZuvioSilverMuted,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Pick multiple videos or photos to sequence in 1, 2, 3 order",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZuvioSilverMuted
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("ordered_picker_grid")
                    ) {
                        items(stagedUris, key = { it.toString() }) { uri ->
                            val orderIdx = selectedOrder.indexOf(uri)
                            val isSelected = orderIdx >= 0
                            val mime = remember(uri) {
                                runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
                            }
                            val isVideo = mime.startsWith("video/")

                            Box(
                                modifier = Modifier
                                    .aspectRatio(0.85f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ZuvioCharcoal)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) OrderedBlueAccent else ZuvioBorder,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        if (isSelected) {
                                            selectedOrder.remove(uri)
                                        } else {
                                            selectedOrder.add(uri)
                                        }
                                    }
                                    .testTag("ordered_picker_item_${stagedUris.indexOf(uri)}")
                            ) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = if (isSelected) "Selected #${orderIdx + 1}" else "Media item",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )

                                // Subtle dark scrim so badges stay crisp over light or dark photos
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color.Black.copy(alpha = if (isSelected) 0.25f else 0.12f),
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.45f)
                                                )
                                            )
                                        )
                                )

                                // Top-Right Chronological 1, 2, 3 Number Badge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) OrderedBlueAccent else Color.Black.copy(alpha = 0.45f)
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            color = Color.White,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Text(
                                            text = "${orderIdx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }

                                // Bottom-Left Media Type Pill (Video / Photo)
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (isVideo) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayCircleOutline,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isVideo) "Video" else "Photo",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Small Blue Circular Checkmark (✓) Button anchored Bottom-Right when >= 1 item selected
            AnimatedVisibility(
                visible = selectedOrder.isNotEmpty(),
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 22.dp)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Surface(
                        onClick = {
                            if (selectedOrder.isNotEmpty()) {
                                onConfirmOrderedUris(selectedOrder.toList())
                            }
                        },
                        shape = CircleShape,
                        color = OrderedBlueAccent,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("ordered_picker_confirm_tick")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Import ${selectedOrder.size} selected items in order",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    // Crisp count pill on top-right of the floating blue tick
                    Surface(
                        shape = CircleShape,
                        color = ZuvioCrimson,
                        border = BorderStroke(1.5.dp, Color.White),
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${selectedOrder.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}
