package com.example.ui.photo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ShapeLine
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.model.PhotoDesignDocument
import com.example.model.PhotoExportFormat
import com.example.model.VectorLayer
import com.example.model.VectorLayerKind
import kotlin.math.abs

private val LayerAccent = Color(0xFF8B5CF6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoLayersSheet(
    document: PhotoDesignDocument,
    selectedLayerId: String?,
    multiSelectedIds: Set<String>,
    onSelectLayer: (String) -> Unit,
    onSelectBackground: () -> Unit,
    onToggleMultiSelect: (String) -> Unit,
    onClearMultiSelect: () -> Unit,
    onDeleteMultiSelected: () -> Unit,
    onToggleVisibilityMultiSelected: () -> Unit,
    onReorderTopDown: (fromTopIndex: Int, toTopIndex: Int) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(0) } // 0=All, 1=Overlapping
    var isSelectMode by remember { mutableStateOf(multiSelectedIds.isNotEmpty()) }

    val topDownAll = remember(document.layers) { document.layers.reversed() }
    val selectedLayer = remember(selectedLayerId, document.layers) {
        document.layers.firstOrNull { it.id == selectedLayerId }
    }
    val overlapping = remember(topDownAll, selectedLayer) {
        if (selectedLayer == null) {
            topDownAll.filter { a -> topDownAll.any { b -> b.id != a.id && layersOverlap(a, b) } }
        } else {
            topDownAll.filter { it.id == selectedLayer.id || layersOverlap(it, selectedLayer) }
        }
    }
    val displayed = if (activeTab == 0) topDownAll else overlapping

    val density = LocalDensity.current
    val rowPitchPx = with(density) { 64.dp.toPx() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOriginIdx by remember { mutableIntStateOf(-1) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Layers, null, tint = LayerAccent)
                    Text("Layers", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelectMode) LayerAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (isSelectMode) LayerAccent else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                isSelectMode = !isSelectMode
                                if (!isSelectMode) onClearMultiSelect()
                            }
                            .testTag("photo_layers_select_btn")
                    ) {
                        Text(
                            text = if (isSelectMode && multiSelectedIds.isNotEmpty()) "Select (${multiSelectedIds.size})" else "Select",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelectMode) LayerAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, "Close layers")
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubTabPill("All (${topDownAll.size + 1})", selected = activeTab == 0, Modifier.weight(1f)) { activeTab = 0 }
                SubTabPill("Overlapping (${overlapping.size})", selected = activeTab == 1, Modifier.weight(1f)) { activeTab = 1 }
            }

            if (isSelectMode && multiSelectedIds.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${multiSelectedIds.size} selected", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row {
                        IconButton(onClick = onToggleVisibilityMultiSelected) {
                            Icon(Icons.Rounded.Visibility, "Toggle selected visibility")
                        }
                        IconButton(onClick = onDeleteMultiSelected) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete selected layers", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(displayed, key = { _, l -> l.id }) { idx, layer ->
                    val isDragging = draggingId == layer.id
                    val isSelected = layer.id == selectedLayerId
                    val isChecked = layer.id in multiSelectedIds
                    val fullTopIndex = topDownAll.indexOfFirst { it.id == layer.id }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) LayerAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            width = if (isSelected || isDragging) 1.6.dp else 1.dp,
                            color = if (isSelected || isDragging) LayerAccent else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shadowElevation = if (isDragging) 8.dp else 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragAccumY else 0f
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (isSelectMode) onToggleMultiSelect(layer.id) else onSelectLayer(layer.id)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Drag handle ⋮⋮
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .pointerInput(layer.id, fullTopIndex, activeTab) {
                                        if (activeTab == 0 && fullTopIndex >= 0) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    draggingId = layer.id
                                                    dragOriginIdx = fullTopIndex
                                                    dragAccumY = 0f
                                                },
                                                onDragEnd = {
                                                    val steps = (dragAccumY / rowPitchPx).toInt()
                                                    val target = (dragOriginIdx + steps).coerceIn(0, (topDownAll.size - 1).coerceAtLeast(0))
                                                    if (target != dragOriginIdx) onReorderTopDown(dragOriginIdx, target)
                                                    draggingId = null
                                                    dragAccumY = 0f
                                                },
                                                onDragCancel = {
                                                    draggingId = null
                                                    dragAccumY = 0f
                                                },
                                                onDrag = { ch, drag ->
                                                    ch.consume()
                                                    dragAccumY += drag.y
                                                }
                                            )
                                        }
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragIndicator,
                                    contentDescription = "Drag to reorder layer",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (isSelectMode) {
                                Icon(
                                    imageVector = if (isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (isChecked) LayerAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val kindIcon = when (layer.kind) {
                                VectorLayerKind.TEXT -> Icons.Rounded.TextFields
                                VectorLayerKind.IMAGE, VectorLayerKind.FRAME -> Icons.Rounded.Image
                                else -> Icons.Rounded.ShapeLine
                            }
                            Icon(kindIcon, null, modifier = Modifier.size(20.dp), tint = LayerAccent)

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (layer.kind == VectorLayerKind.TEXT) layer.text.replace("\n", " ").ifBlank { layer.name } else layer.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = layer.kind.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(onClick = { onToggleLock(layer.id) }) {
                                Icon(
                                    imageVector = if (layer.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = "Toggle lock",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { onToggleVisibility(layer.id) }) {
                                Icon(
                                    imageVector = if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = "Toggle visibility",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Pinned Background Layer Card at Bottom
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectBackground()
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Wallpaper, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Background", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (document.background.transparentOnExport) "Transparent PNG" else "${document.widthPx} × ${document.heightPx} px",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("Pinned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun layersOverlap(a: VectorLayer, b: VectorLayer): Boolean {
    val ax1 = a.centerX - a.width / 2f; val ax2 = a.centerX + a.width / 2f
    val ay1 = a.centerY - a.height / 2f; val ay2 = a.centerY + a.height / 2f
    val bx1 = b.centerX - b.width / 2f; val bx2 = b.centerX + b.width / 2f
    val by1 = b.centerY - b.height / 2f; val by2 = b.centerY + b.height / 2f
    return abs((ax1 + ax2) - (bx1 + bx2)) < (a.width + b.width) &&
        abs((ay1 + ay2) - (by1 + by2)) < (a.height + b.height)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoExportSheet(
    document: PhotoDesignDocument,
    isExporting: Boolean,
    onExport: (PhotoExportFormat, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var format by remember { mutableStateOf(PhotoExportFormat.PNG) }
    var transparentBg by remember { mutableStateOf(document.background.transparentOnExport) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Export Photo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                text = "High-resolution vector render · ${document.widthPx} × ${document.heightPx} px",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SubTabPill("PNG (Lossless)", selected = format == PhotoExportFormat.PNG, Modifier.weight(1f)) {
                    format = PhotoExportFormat.PNG
                }
                SubTabPill("JPG (Compact)", selected = format == PhotoExportFormat.JPG, Modifier.weight(1f)) {
                    format = PhotoExportFormat.JPG
                }
            }

            if (format == PhotoExportFormat.PNG) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Transparent background", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Remove page fill for logos & cutouts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = transparentBg, onCheckedChange = { transparentBg = it })
                }
            }

            Button(
                onClick = { onExport(format, format == PhotoExportFormat.PNG && transparentBg) },
                enabled = !isExporting,
                colors = ButtonDefaults.buttonColors(containerColor = LayerAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("photo_export_save_btn")
            ) {
                if (isExporting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Rendering crisp ${format.label}...", color = Color.White, fontWeight = FontWeight.Bold)
                } else {
                    Text("Save ${format.label} to Gallery", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
