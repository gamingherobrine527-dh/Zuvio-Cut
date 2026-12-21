package com.example.ui.photo

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.photo.PhotoFontCombinationPreset
import com.example.engine.photo.PhotoFontSet
import com.example.engine.photo.PhotoStyleCatalog
import com.example.engine.photo.PhotoStylePalette
import com.example.engine.photo.PhotoVectorPaths
import com.example.model.PhotoTextRole
import com.example.model.VectorConnectorStyle
import com.example.model.VectorFrameKind
import com.example.model.VectorGraphicKind
import com.example.model.VectorShapeKind
import com.example.ui.theme.photoFontFamily

private val StudioPurple = Color(0xFF8B5CF6)

@Composable
fun PhotoStylesSheet(
    activePaletteId: String?,
    activeFontSetId: String?,
    onApplyPalette: (PhotoStylePalette) -> Unit,
    onShuffleStyle: () -> Unit,
    onApplyFontSet: (PhotoFontSet) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 350.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Styles & Palettes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StudioPurple.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, StudioPurple.copy(alpha = 0.6f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onShuffleStyle)
                    .testTag("photo_style_shuffle_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Shuffle, "Shuffle colors", tint = StudioPurple, modifier = Modifier.size(16.dp))
                    Text("Shuffle", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = StudioPurple)
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("Color Palettes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(PhotoStyleCatalog.palettes.chunked(2)) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { palette ->
                        val selected = palette.id == activePaletteId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) StudioPurple else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onApplyPalette(palette) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    palette.colors.forEach { c ->
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(Color(c))
                                        )
                                    }
                                }
                                Text(palette.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text("Font Sets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(PhotoStyleCatalog.fontSets) { set ->
                val selected = set.id == activeFontSetId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) StudioPurple else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onApplyFontSet(set) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = set.name,
                                fontFamily = photoFontFamily(set.headingFontId),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = set.subtitle,
                                fontFamily = photoFontFamily(set.bodyFontId),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("Apply", style = MaterialTheme.typography.labelMedium, color = StudioPurple, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoElementsSheet(
    recentlyUsedIds: List<String>,
    onAddShape: (VectorShapeKind) -> Unit,
    onAddGraphic: (VectorGraphicKind) -> Unit,
    onAddFrame: (VectorFrameKind) -> Unit,
    onAddConnector: (VectorConnectorStyle, Boolean, Boolean) -> Unit,
    fillSheetHeight: Boolean = false,
    onItemSelected: () -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    var activeCategory by remember { mutableIntStateOf(0) } // 0=Shapes, 1=Lines, 2=Graphics, 3=Frames
    val categories = listOf("Shapes", "Lines", "Graphics", "Frames")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillSheetHeight) Modifier.fillMaxSize() else Modifier.heightIn(max = 360.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search crisp vector elements...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            com.example.ui.components.ResourceBoyMoreTile(
                compactChip = true,
                testTag = "elements_resource_boy_more"
            )
        }

        if (recentlyUsedIds.isNotEmpty() && query.isBlank()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recentlyUsedIds) { token ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                when {
                                    token.startsWith("shape:") -> runCatching { VectorShapeKind.valueOf(token.removePrefix("shape:")) }.getOrNull()?.let { onAddShape(it); onItemSelected() }
                                    token.startsWith("graphic:") -> runCatching { VectorGraphicKind.valueOf(token.removePrefix("graphic:")) }.getOrNull()?.let { onAddGraphic(it); onItemSelected() }
                                    token.startsWith("frame:") -> runCatching { VectorFrameKind.valueOf(token.removePrefix("frame:")) }.getOrNull()?.let { onAddFrame(it); onItemSelected() }
                                    token.startsWith("line:") -> {
                                        val parts = token.split(":")
                                        val style = runCatching { VectorConnectorStyle.valueOf(parts.getOrNull(1).orEmpty()) }.getOrNull() ?: VectorConnectorStyle.STRAIGHT
                                        onAddConnector(style, parts.getOrNull(2)?.toBoolean() ?: true, parts.getOrNull(3)?.toBoolean() ?: false)
                                        onItemSelected()
                                    }
                                }
                            }
                    ) {
                        val label = token.substringAfter(":").substringBefore(":").lowercase().replace('_', ' ')
                            .replaceFirstChar { it.uppercase() }
                        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEachIndexed { idx, label ->
                SubTabPill(label, selected = activeCategory == idx, Modifier.weight(1f)) { activeCategory = idx }
            }
        }

        val q = query.trim().lowercase()
        val gridMod = if (fillSheetHeight) Modifier.weight(1f).fillMaxWidth() else Modifier.height(190.dp)
        when (activeCategory) {
            0 -> {
                val shapes = VectorShapeKind.entries.filter { q.isBlank() || it.label.lowercase().contains(q) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = gridMod.testTag("elements_shapes_grid")
                ) {
                    items(shapes) { kind ->
                        VectorPreviewTile(label = kind.label, onClick = { onAddShape(kind); onItemSelected() }) {
                            val p = PhotoVectorPaths.buildShapePath(kind, size.width * 0.68f, size.height * 0.68f)
                            drawIntoCanvas { c ->
                                val nc = c.nativeCanvas
                                nc.save()
                                nc.translate(size.width / 2f, size.height / 2f)
                                nc.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8B5CF6.toInt() })
                                nc.restore()
                            }
                        }
                    }
                }
            }
            1 -> {
                val lines = listOf(
                    Triple("Line", VectorConnectorStyle.STRAIGHT, Pair(false, false)),
                    Triple("Arrow", VectorConnectorStyle.STRAIGHT, Pair(true, false)),
                    Triple("Dashed", VectorConnectorStyle.STRAIGHT, Pair(true, true)),
                    Triple("Elbow", VectorConnectorStyle.ELBOW, Pair(true, false)),
                    Triple("Curved", VectorConnectorStyle.CURVED, Pair(true, false)),
                    Triple("Arc Dash", VectorConnectorStyle.CURVED, Pair(false, true))
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = (if (fillSheetHeight) Modifier.weight(1f).fillMaxWidth() else Modifier.height(180.dp)).testTag("elements_lines_grid")
                ) {
                    items(lines) { (label, style, flags) ->
                        VectorPreviewTile(label = label, onClick = { onAddConnector(style, flags.first, flags.second); onItemSelected() }) {
                            val path = PhotoVectorPaths.buildConnectorPath(
                                style = style,
                                sx = size.width * 0.16f, sy = size.height * 0.65f,
                                ex = size.width * 0.84f, ey = size.height * 0.35f,
                                cx = size.width * 0.50f, cy = if (style == VectorConnectorStyle.CURVED) size.height * 0.12f else size.height * 0.5f
                            )
                            drawIntoCanvas { c ->
                                c.nativeCanvas.drawPath(
                                    path,
                                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        this.style = Paint.Style.STROKE
                                        strokeWidth = 6f
                                        strokeCap = Paint.Cap.ROUND
                                        color = 0xFF6366F1.toInt()
                                        if (flags.second) pathEffect = android.graphics.DashPathEffect(floatArrayOf(12f, 8f), 0f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            2 -> {
                val graphics = VectorGraphicKind.entries.filter { q.isBlank() || it.label.lowercase().contains(q) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = gridMod.testTag("elements_graphics_grid")
                ) {
                    items(graphics) { kind ->
                        VectorPreviewTile(label = kind.label, onClick = { onAddGraphic(kind); onItemSelected() }) {
                            val p = PhotoVectorPaths.buildGraphicPath(kind, size.width * 0.66f, size.height * 0.66f)
                            drawIntoCanvas { c ->
                                val nc = c.nativeCanvas
                                nc.save()
                                nc.translate(size.width / 2f, size.height / 2f)
                                nc.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEC4899.toInt() })
                                nc.restore()
                            }
                        }
                    }
                }
            }
            3 -> {
                val frames = VectorFrameKind.entries.filter { q.isBlank() || it.label.lowercase().contains(q) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = gridMod.testTag("elements_frames_grid")
                ) {
                    items(frames) { kind ->
                        VectorPreviewTile(label = kind.label, onClick = { onAddFrame(kind); onItemSelected() }) {
                            val p = PhotoVectorPaths.buildFramePath(kind, size.width * 0.68f, size.height * 0.68f)
                            drawIntoCanvas { c ->
                                val nc = c.nativeCanvas
                                nc.save()
                                nc.translate(size.width / 2f, size.height / 2f)
                                nc.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFBFDBFE.toInt() })
                                nc.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    this.style = Paint.Style.STROKE
                                    strokeWidth = 3f
                                    color = 0xFF2563EB.toInt()
                                })
                                nc.restore()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VectorPreviewTile(
    label: String,
    onClick: () -> Unit,
    drawContent: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .height(74.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Canvas(modifier = Modifier.size(40.dp)) { drawContent() }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PhotoTextInsertSheet(
    onAddTextRole: (PhotoTextRole) -> Unit,
    onAddFontCombo: (PhotoFontCombinationPreset) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = { onAddTextRole(PhotoTextRole.BOX) },
            colors = ButtonDefaults.buttonColors(containerColor = StudioPurple),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("photo_add_text_box_btn")
        ) {
            Text("Add a text box", color = Color.White, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = { onAddTextRole(PhotoTextRole.HEADING) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("photo_add_heading_btn")
        ) {
            Text("Add a heading", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        OutlinedButton(
            onClick = { onAddTextRole(PhotoTextRole.SUBHEADING) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("photo_add_subheading_btn")
        ) {
            Text("Add a subheading", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
            onClick = { onAddTextRole(PhotoTextRole.BODY) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("photo_add_body_btn")
        ) {
            Text("Add a little bit of body text", fontSize = 13.sp)
        }

        Spacer(Modifier.height(2.dp))
        Text("Font Combinations", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PhotoStyleCatalog.fontCombinations) { combo ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(154.dp)
                        .height(74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAddFontCombo(combo) }
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = combo.label,
                            fontFamily = photoFontFamily(combo.headingFontId),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(combo.headingColor),
                            maxLines = 1
                        )
                        Text(
                            text = "Paired subtitle",
                            fontFamily = photoFontFamily(combo.subFontId),
                            fontSize = 11.sp,
                            color = Color(combo.subColor),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
