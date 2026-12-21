package com.example.ui.photo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.photo.PhotoStyleCatalog
import com.example.model.PhotoFillType
import com.example.model.PhotoTextAlign
import com.example.model.PhotoTextListStyle
import com.example.model.PhotoToolMode
import com.example.model.VectorConnectorStyle
import com.example.model.VectorFillConfig
import com.example.model.VectorLayer
import com.example.model.VectorLayerKind
import com.example.model.VectorShapeKind
import com.example.ui.theme.photoFontFamily
import kotlin.math.roundToInt

private val DockViolet = Color(0xFF8B5CF6)

enum class TextContextPanel { NONE, FONT, SIZE, COLOR, FORMAT, ADVANCED }

@Composable
fun FloatingToolsSubBar(
    toolMode: PhotoToolMode,
    penColorArgb: Long,
    penStrokePx: Float,
    connectorStyle: VectorConnectorStyle,
    onSelectToolMode: (PhotoToolMode) -> Unit,
    onSetPenStyle: (Long?, Float?) -> Unit,
    onStartPenEyedropper: () -> Unit,
    onQuickAddShape: (VectorShapeKind) -> Unit,
    onQuickAddConnector: (VectorConnectorStyle, Boolean) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolChip("Select", Icons.Rounded.NearMe, toolMode == PhotoToolMode.SELECT, Modifier.weight(1f)) {
                onSelectToolMode(PhotoToolMode.SELECT)
            }
            ToolChip("Pen", Icons.Rounded.Brush, toolMode == PhotoToolMode.FREEHAND_PEN, Modifier.weight(1f)) {
                onSelectToolMode(PhotoToolMode.FREEHAND_PEN)
            }
            ToolChip("Shapes", Icons.Rounded.Category, toolMode == PhotoToolMode.QUICK_SHAPE, Modifier.weight(1f)) {
                onSelectToolMode(PhotoToolMode.QUICK_SHAPE)
            }
            ToolChip("Lines", Icons.Rounded.Timeline, toolMode == PhotoToolMode.CONNECTOR, Modifier.weight(1f)) {
                onSelectToolMode(PhotoToolMode.CONNECTOR)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, "Close tools")
            }
        }

        when (toolMode) {
            PhotoToolMode.FREEHAND_PEN -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(PhotoStyleCatalog.defaultSolidColors.take(12)) { c ->
                            ColorSwatchCircle(
                                argb = c,
                                selected = penColorArgb == c,
                                sizeDp = 28.dp,
                                onClick = { onSetPenStyle(c, null) }
                            )
                        }
                    }
                    Text("${penStrokePx.roundToInt()}px", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = penStrokePx,
                    onValueChange = { onSetPenStyle(null, it) },
                    valueRange = 2f..36f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            PhotoToolMode.QUICK_SHAPE -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VectorShapeKind.entries) { kind ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onQuickAddShape(kind) }
                        ) {
                            Text(kind.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
            }
            PhotoToolMode.CONNECTOR -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VectorConnectorStyle.entries.forEach { st ->
                        SubTabPill(st.label, selected = connectorStyle == st, Modifier.weight(1f)) {
                            onQuickAddConnector(st, true)
                        }
                    }
                }
            }
            PhotoToolMode.SELECT -> {
                Text(
                    text = "Tap any element to move, scale, rotate, or double-tap text to edit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun BackgroundContextBar(
    onReplace: () -> Unit,
    onOpenStyles: () -> Unit,
    onOpenColor: () -> Unit,
    onOpenLayers: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ContextMiniAction("Replace", Icons.Rounded.Wallpaper, onReplace, "bg_ctx_replace")
                ContextMiniAction("Styles", Icons.Rounded.Style, onOpenStyles, "bg_ctx_styles")
                ContextMiniAction("Color", Icons.Rounded.Palette, onOpenColor, "bg_ctx_color")
                ContextMiniAction("Layers", Icons.Rounded.Layers, onOpenLayers, "bg_ctx_layers")
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, "Deselect background")
                }
            }
        }
    }
}

@Composable
fun TextLayerContextBar(
    layer: VectorLayer,
    designColors: List<Long>,
    onEditText: () -> Unit,
    onOpenStyles: () -> Unit,
    onUpdateLayer: ((VectorLayer) -> VectorLayer) -> Unit,
    onStartTextEyedropper: () -> Unit,
    onClose: () -> Unit
) {
    var panel by remember(layer.id) { mutableStateOf(TextContextPanel.NONE) }

    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (panel) {
                TextContextPanel.FONT -> {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(PhotoStyleCatalog.allFonts) { f ->
                            val selected = layer.fontId == f.id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) DockViolet.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) DockViolet else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onUpdateLayer { it.copy(fontId = f.id) } }
                            ) {
                                Text(
                                    text = f.label,
                                    fontFamily = photoFontFamily(f.id),
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
                TextContextPanel.SIZE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Size", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = layer.fontSizePx,
                            onValueChange = { sz -> onUpdateLayer { it.copy(fontSizePx = sz) } },
                            valueRange = 14f..220f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${layer.fontSizePx.roundToInt()} px", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                TextContextPanel.COLOR -> {
                    Box(modifier = Modifier.heightIn(max = 280.dp)) {
                        PhotoColorAndGradientPanel(
                            currentFill = layer.textFill,
                            designColors = designColors,
                            allowGradients = true,
                            onFillChange = { next -> onUpdateLayer { it.copy(textFill = next) } },
                            onStartEyedropper = onStartTextEyedropper
                        )
                    }
                }
                TextContextPanel.FORMAT -> {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item { FormatToggleBtn(Icons.Rounded.FormatBold, "Bold", layer.bold) { onUpdateLayer { it.copy(bold = !it.bold) } } }
                        item { FormatToggleBtn(Icons.Rounded.FormatItalic, "Italic", layer.italic) { onUpdateLayer { it.copy(italic = !it.italic) } } }
                        item { FormatToggleBtn(Icons.Rounded.FormatUnderlined, "Underline", layer.underline) { onUpdateLayer { it.copy(underline = !it.underline) } } }
                        item { FormatToggleBtn(Icons.AutoMirrored.Rounded.FormatAlignLeft, "Left", layer.textAlign == PhotoTextAlign.LEFT) { onUpdateLayer { it.copy(textAlign = PhotoTextAlign.LEFT) } } }
                        item { FormatToggleBtn(Icons.Rounded.FormatAlignCenter, "Center", layer.textAlign == PhotoTextAlign.CENTER) { onUpdateLayer { it.copy(textAlign = PhotoTextAlign.CENTER) } } }
                        item { FormatToggleBtn(Icons.AutoMirrored.Rounded.FormatAlignRight, "Right", layer.textAlign == PhotoTextAlign.RIGHT) { onUpdateLayer { it.copy(textAlign = PhotoTextAlign.RIGHT) } } }
                        item {
                            FormatToggleBtn(Icons.AutoMirrored.Rounded.FormatListBulleted, "Bullet List", layer.listStyle == PhotoTextListStyle.BULLET) {
                                onUpdateLayer { it.copy(listStyle = if (it.listStyle == PhotoTextListStyle.BULLET) PhotoTextListStyle.NONE else PhotoTextListStyle.BULLET) }
                            }
                        }
                        item {
                            FormatToggleBtn(Icons.Rounded.FormatListNumbered, "Numbered List", layer.listStyle == PhotoTextListStyle.NUMBERED) {
                                onUpdateLayer { it.copy(listStyle = if (it.listStyle == PhotoTextListStyle.NUMBERED) PhotoTextListStyle.NONE else PhotoTextListStyle.NUMBERED) }
                            }
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (layer.uppercase) DockViolet else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onUpdateLayer { it.copy(uppercase = !it.uppercase) } }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                    Text("aA", fontWeight = FontWeight.Bold, color = if (layer.uppercase) Color.White else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
                TextContextPanel.ADVANCED -> {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Letter Spacing", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(96.dp))
                            Slider(
                                value = layer.letterSpacingEm,
                                onValueChange = { v -> onUpdateLayer { it.copy(letterSpacingEm = v) } },
                                valueRange = -0.1f..0.45f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Line Height", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(96.dp))
                            Slider(
                                value = layer.lineHeightMult,
                                onValueChange = { v -> onUpdateLayer { it.copy(lineHeightMult = v) } },
                                valueRange = 0.8f..2.2f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                TextContextPanel.NONE -> Unit
            }

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item { ContextMiniAction("Edit", Icons.Rounded.Edit, onEditText, "txt_ctx_edit") }
                item { ContextMiniAction("Font", Icons.Rounded.FontDownload, { panel = toggle(panel, TextContextPanel.FONT) }, "txt_ctx_font", selected = panel == TextContextPanel.FONT) }
                item { ContextMiniAction("Styles", Icons.Rounded.Style, onOpenStyles, "txt_ctx_styles") }
                item { ContextMiniAction("Size", Icons.Rounded.FormatSize, { panel = toggle(panel, TextContextPanel.SIZE) }, "txt_ctx_size", selected = panel == TextContextPanel.SIZE) }
                item { ContextMiniAction("Color", Icons.Rounded.FormatColorText, { panel = toggle(panel, TextContextPanel.COLOR) }, "txt_ctx_color", selected = panel == TextContextPanel.COLOR) }
                item { ContextMiniAction("Format", Icons.Rounded.FormatBold, { panel = toggle(panel, TextContextPanel.FORMAT) }, "txt_ctx_format", selected = panel == TextContextPanel.FORMAT) }
                item { ContextMiniAction("Advanced", Icons.Rounded.Tune, { panel = toggle(panel, TextContextPanel.ADVANCED) }, "txt_ctx_adv", selected = panel == TextContextPanel.ADVANCED) }
                item {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, "Done editing text")
                    }
                }
            }
        }
    }
}

@Composable
fun ElementLayerContextBar(
    layer: VectorLayer,
    designColors: List<Long>,
    onUpdateLayer: ((VectorLayer) -> VectorLayer) -> Unit,
    onStartFillEyedropper: () -> Unit,
    onOpenRemoveBg: () -> Unit,
    onReplaceImage: () -> Unit,
    onOpenLayers: () -> Unit,
    onClose: () -> Unit
) {
    var openPanel by remember(layer.id) { mutableStateOf("") }
    val isMedia = layer.kind == VectorLayerKind.IMAGE || layer.kind == VectorLayerKind.FRAME

    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (openPanel == "color" && !isMedia) {
                Box(modifier = Modifier.heightIn(max = 280.dp)) {
                    PhotoColorAndGradientPanel(
                        currentFill = layer.fill,
                        designColors = designColors,
                        allowGradients = layer.kind == VectorLayerKind.SHAPE || layer.kind == VectorLayerKind.GRAPHIC,
                        onFillChange = { next -> onUpdateLayer { it.copy(fill = next) } },
                        onStartEyedropper = onStartFillEyedropper
                    )
                }
            } else if (openPanel == "opacity") {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Opacity", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = layer.opacity,
                        onValueChange = { o -> onUpdateLayer { it.copy(opacity = o) } },
                        valueRange = 0.05f..1f,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(layer.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isMedia) {
                    ContextMiniAction("Replace", Icons.Rounded.Image, onReplaceImage, "el_ctx_replace")
                    if (!layer.imagePath.isNullOrBlank()) {
                        ContextMiniAction("Remove BG", Icons.Rounded.AutoFixHigh, onOpenRemoveBg, "el_ctx_remove_bg", selected = layer.cutoutEnabled)
                    }
                } else {
                    ContextMiniAction("Color", Icons.Rounded.Palette, { openPanel = if (openPanel == "color") "" else "color" }, "el_ctx_color", selected = openPanel == "color")
                }
                if (layer.kind == VectorLayerKind.LINE_CONNECTOR) {
                    ContextMiniAction(
                        label = if (layer.arrowEnd) "Arrow ✓" else "Arrow",
                        icon = Icons.Rounded.Timeline,
                        onClick = { onUpdateLayer { it.copy(arrowEnd = !it.arrowEnd) } },
                        tag = "el_ctx_arrow",
                        selected = layer.arrowEnd
                    )
                }
                ContextMiniAction("Opacity", Icons.Rounded.Opacity, { openPanel = if (openPanel == "opacity") "" else "opacity" }, "el_ctx_opacity", selected = openPanel == "opacity")
                ContextMiniAction("Layers", Icons.Rounded.Layers, onOpenLayers, "el_ctx_layers")
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, "Deselect element")
                }
            }
        }
    }
}

private fun toggle(current: TextContextPanel, target: TextContextPanel): TextContextPanel =
    if (current == target) TextContextPanel.NONE else target

@Composable
private fun ToolChip(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) DockViolet else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ContextMiniAction(label: String, icon: ImageVector, onClick: () -> Unit, tag: String, selected: Boolean = false) {
    val fg = if (selected) DockViolet else MaterialTheme.colorScheme.onSurface
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = fg, maxLines = 1)
    }
}

@Composable
private fun FormatToggleBtn(icon: ImageVector, desc: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) DockViolet else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = if (active) Color.White else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
    }
}
