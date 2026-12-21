package com.example.ui.zuvio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.SlotTrayRequest
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted

/**
 * CapCut-style bottom Slot Selector Tray.
 * Opens whenever the user taps "Use template" in Templates OR after the Smart Template Cloner
 * detects cuts. Tapping ANY slot opens the device's local gallery (videos and images) via Android
 * Photo Picker to assign a video or photo to that exact slot.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateSlotSelectorSheet(
    request: SlotTrayRequest,
    onConfirmSlots: (Map<Int, Uri>, includeTemplateAudio: Boolean) -> Unit,
    onPreviewWithoutMedia: (includeTemplateAudio: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val slotAssignments = remember(request) { mutableStateMapOf<Int, Uri>() }
    var focusedSlotIndex by remember(request) { mutableIntStateOf(0) }
    var includeTemplateAudio by remember(request) { mutableStateOf(request.hasTemplateAudio) }

    // Single-slot gallery picker (video/* and image/*) triggered on tapping ANY slot tile
    val singleSlotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val idx = focusedSlotIndex.coerceIn(0, (request.slots.size - 1).coerceAtLeast(0))
            slotAssignments[idx] = uri
            // Auto-advance highlight to the next unfilled slot just like CapCut
            val nextEmpty = request.slots.indices.firstOrNull { !slotAssignments.containsKey(it) }
            if (nextEmpty != null) {
                focusedSlotIndex = nextEmpty
            }
        }
    }

    // Batch multi-select gallery picker (video/* and image/*) to fill remaining slots quickly
    val multiSlotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = request.slots.size.coerceIn(2, 24))
    ) { uris ->
        if (uris.isNotEmpty()) {
            val unfilled = request.slots.indices.filter { !slotAssignments.containsKey(it) }
            val targets = if (unfilled.isNotEmpty()) unfilled else request.slots.indices.toList()
            uris.forEachIndexed { i, uri ->
                if (i < targets.size) {
                    slotAssignments[targets[i]] = uri
                }
            }
            val nextEmpty = request.slots.indices.firstOrNull { !slotAssignments.containsKey(it) }
            if (nextEmpty != null) focusedSlotIndex = nextEmpty
        }
    }

    val filledCount = slotAssignments.size
    val totalSlots = request.slots.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ZuvioCharcoal,
        contentColor = ZuvioSilver
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Select $totalSlots Clips",
                            style = MaterialTheme.typography.titleLarge,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (filledCount == totalSlots) ZuvioCyan.copy(alpha = 0.2f) else ZuvioElevated,
                            border = BorderStroke(1.dp, if (filledCount == totalSlots) ZuvioCyan else ZuvioBorder)
                        ) {
                            Text(
                                text = "$filledCount / $totalSlots",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (filledCount == totalSlots) ZuvioCyan else ZuvioSilver,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "${request.title} • ${request.subtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuvioSilverMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("slot_tray_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close slot tray", tint = ZuvioSilverMuted)
                }
            }

            // Helpful instruction strip + Multi-select shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap any slot below to pick a video or photo",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZuvioCyan,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            multiSlotPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                        .testTag("slot_tray_batch_pick"),
                    shape = RoundedCornerShape(10.dp),
                    color = ZuvioElevated,
                    border = BorderStroke(1.dp, ZuvioBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Collections, contentDescription = null, tint = ZuvioSilver, modifier = Modifier.size(15.dp))
                        Text("Batch Pick", style = MaterialTheme.typography.labelSmall, color = ZuvioSilver, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // CapCut-style Horizontal Slot Strip
            LazyRow(
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slot_tray_strip")
            ) {
                itemsIndexed(request.slots) { index, slot ->
                    val assignedUri = slotAssignments[index]
                    val isFocused = focusedSlotIndex == index
                    val borderColor = when {
                        isFocused -> ZuvioCrimsonBright
                        assignedUri != null -> ZuvioCyan
                        else -> ZuvioBorder
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.width(92.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 92.dp, height = 114.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (assignedUri != null) ZuvioObsidian
                                    else ZuvioElevated
                                )
                                .border(
                                    width = if (isFocused) 2.dp else 1.2.dp,
                                    color = borderColor,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    focusedSlotIndex = index
                                    singleSlotPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                                .testTag("slot_tray_item_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (assignedUri != null) {
                                AsyncImage(
                                    model = assignedUri,
                                    contentDescription = "Slot ${slot.index} media",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                            )
                                        )
                                )
                                // Clear slot button
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .clickable {
                                            slotAssignments.remove(index)
                                            focusedSlotIndex = index
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove clip", tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                                // Filled check badge
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = ZuvioCyan,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(5.dp)
                                        .size(18.dp)
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = "Pick media for slot ${slot.index}",
                                        tint = if (isFocused) ZuvioCrimsonBright else ZuvioSilverMuted,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Text(
                                        text = "Slot ${slot.index}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ZuvioSilver,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (slot.cutoutRecommended) {
                                        Text(
                                            text = "Cutout",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ZuvioCrimsonBright
                                        )
                                    }
                                }
                            }

                            // Duration Pill pinned to bottom of slot card (CapCut signature look)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.76f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 6.dp)
                            ) {
                                Text(
                                    text = "${"%.1f".format(slot.durationMs / 1000f)}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = slot.hintLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ZuvioSilverMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Extracted Color Look & Original Audio Track Toggle Row
            if (request.hasTemplateAudio || !request.colorLookLabel.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZuvioElevated,
                    border = BorderStroke(1.dp, ZuvioBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!request.colorLookLabel.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = ZuvioCyan, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Auto Color Look: ${request.colorLookLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ZuvioSilver,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (request.hasTemplateAudio) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = if (includeTemplateAudio) ZuvioCrimsonBright else ZuvioSilverMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Include Template Audio",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ZuvioSilver,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = request.templateAudioLabel ?: "Original template song attached to Audio Track",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ZuvioSilverMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Switch(
                                    checked = includeTemplateAudio,
                                    onCheckedChange = { includeTemplateAudio = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = ZuvioCrimson,
                                        uncheckedThumbColor = ZuvioSilverMuted,
                                        uncheckedTrackColor = ZuvioObsidian
                                    ),
                                    modifier = Modifier.testTag("slot_tray_include_audio_switch")
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onPreviewWithoutMedia(includeTemplateAudio) },
                    border = BorderStroke(1.dp, ZuvioBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("slot_tray_preview_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ZuvioSilver, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Preview", color = ZuvioSilver)
                }

                Button(
                    onClick = {
                        if (filledCount == 0) {
                            singleSlotPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        } else {
                            onConfirmSlots(slotAssignments.toMap(), includeTemplateAudio)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("slot_tray_next_button")
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (filledCount == 0) {
                            "Pick Clip for Slot ${focusedSlotIndex + 1}"
                        } else {
                            "Next • Open in Editor ($filledCount/$totalSlots)"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
