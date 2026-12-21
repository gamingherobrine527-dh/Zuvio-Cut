package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.RefineBrushMode
import com.example.engine.SegmentationEngine
import com.example.ui.theme.TimecodeTextStyle
import com.example.viewmodel.CutoutWorkState
import kotlin.math.roundToInt

private enum class CutoutBackdrop(val label: String) {
    CHECKERBOARD("Checker"),
    DARK("Dark"),
    LIGHT("Light")
}

private enum class RemoverTab {
    AUTO_AI,
    MANUAL_REFINE
}

@Composable
fun HybridBackgroundRemoverModal(
    workState: CutoutWorkState,
    segmentationEngine: SegmentationEngine,
    onUpdateAutoParams: (Float, Float) -> Unit,
    onApplyMask: (Bitmap, Boolean) -> Unit,
    onDisableCutout: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(RemoverTab.AUTO_AI) }
    var backdrop by remember { mutableStateOf(CutoutBackdrop.CHECKERBOARD) }

    // Manual Refine state
    var brushMode by remember { mutableStateOf(RefineBrushMode.ERASE) }
    var brushSizePx by remember { mutableFloatStateOf(28f) }
    var brushHardness by remember { mutableFloatStateOf(0.75f) }
    var cursorOffsetDp by remember { mutableFloatStateOf(46f) }

    // Mutable working mask bitmap + undo/redo stack for Manual Refine
    var manualMask by remember(workState.clipId) { mutableStateOf<Bitmap?>(null) }
    val manualUndo = remember(workState.clipId) { mutableStateListOf<Bitmap>() }
    val manualRedo = remember(workState.clipId) { mutableStateListOf<Bitmap>() }
    var maskRevision by remember { mutableIntStateOf(0) }
    var activePointerPos by remember { mutableStateOf<Offset?>(null) }

    // Seed manual mask from auto AI mask when first computed
    LaunchedEffect(workState.previewMaskBitmap) {
        val autoMask = workState.previewMaskBitmap
        if (autoMask != null && manualMask == null) {
            manualMask = autoMask.copy(Bitmap.Config.ARGB_8888, true)
            maskRevision++
        }
    }

    val displayedMask = if (activeTab == RemoverTab.AUTO_AI) {
        workState.previewMaskBitmap
    } else {
        manualMask ?: workState.previewMaskBitmap
    }

    val compositedPreview = remember(workState.sourceBitmap, displayedMask, maskRevision) {
        if (displayedMask != null) {
            segmentationEngine.applyMaskToBitmap(workState.sourceBitmap, displayedMask)
        } else {
            workState.sourceBitmap
        }
    }

    val density = LocalDensity.current
    val cursorOffsetPx = with(density) { cursorOffsetDp.dp.toPx() }
    val srcAspect = (workState.sourceBitmap.width.toFloat() / workState.sourceBitmap.height.coerceAtLeast(1)).coerceIn(0.45f, 2.0f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Hybrid Background Remover",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_bg_remover_modal")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close background remover")
                    }
                }

                // Mode Switcher: Auto AI Cutout vs Manual Refine / Eraser
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = activeTab == RemoverTab.AUTO_AI,
                        onClick = { activeTab = RemoverTab.AUTO_AI },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("bg_tab_auto_ai")
                    ) {
                        Text("1-Tap AI Cutout")
                    }
                    SegmentedButton(
                        selected = activeTab == RemoverTab.MANUAL_REFINE,
                        onClick = {
                            if (manualMask == null && workState.previewMaskBitmap != null) {
                                manualMask = workState.previewMaskBitmap.copy(Bitmap.Config.ARGB_8888, true)
                                maskRevision++
                            }
                            activeTab = RemoverTab.MANUAL_REFINE
                        },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("bg_tab_manual_refine")
                    ) {
                        Text("Manual Refine / Eraser")
                    }
                }

                // Backdrop Preview Toggles (Checkerboard / Dark / Light) + Manual Undo/Redo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CutoutBackdrop.entries.forEach { bg ->
                            FilterChip(
                                selected = backdrop == bg,
                                onClick = { backdrop = bg },
                                label = { Text(bg.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("bg_backdrop_${bg.name.lowercase()}")
                            )
                        }
                    }

                    if (activeTab == RemoverTab.MANUAL_REFINE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = {
                                    if (manualUndo.isNotEmpty()) {
                                        manualMask?.let { manualRedo.add(it.copy(Bitmap.Config.ARGB_8888, true)) }
                                        manualMask = manualUndo.removeAt(manualUndo.lastIndex)
                                        maskRevision++
                                    }
                                },
                                enabled = manualUndo.isNotEmpty(),
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("manual_mask_undo")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo brush stroke")
                            }
                            IconButton(
                                onClick = {
                                    if (manualRedo.isNotEmpty()) {
                                        manualMask?.let { manualUndo.add(it.copy(Bitmap.Config.ARGB_8888, true)) }
                                        manualMask = manualRedo.removeAt(manualRedo.lastIndex)
                                        maskRevision++
                                    }
                                },
                                enabled = manualRedo.isNotEmpty(),
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("manual_mask_redo")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo brush stroke")
                            }
                        }
                    }
                }

                // Interactive Cutout / Painting Canvas
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 1f
                    val canvasMod = if (srcAspect > containerRatio) {
                        Modifier.fillMaxWidth().aspectRatio(srcAspect)
                    } else {
                        Modifier.fillMaxHeight().aspectRatio(srcAspect)
                    }

                    Box(
                        modifier = canvasMod
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .pointerInput(activeTab, brushMode, brushSizePx, brushHardness, cursorOffsetPx) {
                                if (activeTab != RemoverTab.MANUAL_REFINE) return@pointerInput
                                detectTapGestures { pos ->
                                    val mask = ensureMutableMask(manualMask, workState.sourceBitmap).also {
                                        if (manualMask == null) manualMask = it
                                    }
                                    manualUndo.add(mask.copy(Bitmap.Config.ARGB_8888, true))
                                    if (manualUndo.size > 20) manualUndo.removeAt(0)
                                    manualRedo.clear()

                                    val targetY = (pos.y - cursorOffsetPx).coerceIn(0f, size.height.toFloat())
                                    val mx = (pos.x / size.width.toFloat()) * mask.width
                                    val my = (targetY / size.height.toFloat()) * mask.height
                                    val scaledRadius = (brushSizePx / size.width.toFloat()) * mask.width
                                    segmentationEngine.applyBrushDab(
                                        maskBitmap = mask,
                                        sourceBitmap = workState.sourceBitmap,
                                        cx = mx,
                                        cy = my,
                                        radiusPx = scaledRadius,
                                        hardness = brushHardness,
                                        mode = brushMode
                                    )
                                    maskRevision++
                                }
                            }
                            .pointerInput(activeTab, brushMode, brushSizePx, brushHardness, cursorOffsetPx) {
                                if (activeTab != RemoverTab.MANUAL_REFINE) return@pointerInput
                                detectDragGestures(
                                    onDragStart = { startPos ->
                                        val mask = ensureMutableMask(manualMask, workState.sourceBitmap).also {
                                            if (manualMask == null) manualMask = it
                                        }
                                        manualUndo.add(mask.copy(Bitmap.Config.ARGB_8888, true))
                                        if (manualUndo.size > 20) manualUndo.removeAt(0)
                                        manualRedo.clear()
                                        activePointerPos = startPos
                                    },
                                    onDragEnd = { activePointerPos = null },
                                    onDragCancel = { activePointerPos = null },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val pos = change.position
                                        activePointerPos = pos
                                        val mask = manualMask ?: return@detectDragGestures
                                        val targetY = (pos.y - cursorOffsetPx).coerceIn(0f, size.height.toFloat())
                                        val mx = (pos.x / size.width.toFloat()) * mask.width
                                        val my = (targetY / size.height.toFloat()) * mask.height
                                        val scaledRadius = (brushSizePx / size.width.toFloat()) * mask.width
                                        segmentationEngine.applyBrushDab(
                                            maskBitmap = mask,
                                            sourceBitmap = workState.sourceBitmap,
                                            cx = mx,
                                            cy = my,
                                            radiusPx = scaledRadius,
                                            hardness = brushHardness,
                                            mode = brushMode
                                        )
                                        maskRevision++
                                    }
                                )
                            }
                            .testTag("bg_remover_canvas")
                    ) {
                        val previewImg = remember(compositedPreview) { compositedPreview.asImageBitmap() }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // 1. Backdrop (Checkerboard, Dark, or Light)
                            when (backdrop) {
                                CutoutBackdrop.DARK -> drawRect(Color(0xFF0E1016))
                                CutoutBackdrop.LIGHT -> drawRect(Color(0xFFF8FAFC))
                                CutoutBackdrop.CHECKERBOARD -> {
                                    val tile = 22f
                                    val cols = (size.width / tile).toInt() + 1
                                    val rows = (size.height / tile).toInt() + 1
                                    for (r in 0 until rows) {
                                        for (c in 0 until cols) {
                                            val isEven = (r + c) % 2 == 0
                                            drawRect(
                                                color = if (isEven) Color(0xFFE2E8F0) else Color(0xFFFFFFFF),
                                                topLeft = Offset(c * tile, r * tile),
                                                size = Size(tile, tile)
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. Masked Subject Image
                            drawImage(
                                image = previewImg,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                            )

                            // 3. Fingertip + Offset Target Reticle when painting in Manual Refine
                            val ptr = activePointerPos
                            if (activeTab == RemoverTab.MANUAL_REFINE && ptr != null) {
                                val target = Offset(ptr.x, (ptr.y - cursorOffsetPx).coerceIn(0f, size.height))
                                if (cursorOffsetPx > 6f) {
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.85f),
                                        start = ptr,
                                        end = target,
                                        strokeWidth = 2.5f
                                    )
                                    drawCircle(
                                        color = Color(0xFF4A8FD2),
                                        radius = 6f,
                                        center = ptr
                                    )
                                }
                                val ringColor = when (brushMode) {
                                    RefineBrushMode.ERASE -> Color(0xFFEF4444)
                                    RefineBrushMode.REPAIR -> Color(0xFF22C55E)
                                    RefineBrushMode.MAGIC_EDGE -> Color(0xFFF59E0B)
                                }
                                drawCircle(
                                    color = ringColor,
                                    radius = brushSizePx,
                                    center = target,
                                    style = Stroke(width = 3f)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 3.5f,
                                    center = target
                                )
                            }
                        }

                        if (workState.isProcessing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = Color.White)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Running on-device AI segmentation...", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Bottom Controls Panel (Auto AI Sliders vs Manual Refine Brushes)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (activeTab == RemoverTab.AUTO_AI) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Mask Threshold", style = MaterialTheme.typography.labelLarge)
                            Text("${(workState.threshold * 100).roundToInt()}%", style = TimecodeTextStyle)
                        }
                        Slider(
                            value = workState.threshold,
                            onValueChange = { onUpdateAutoParams(it, workState.featherPx) },
                            valueRange = 0.05f..0.95f,
                            modifier = Modifier.testTag("cutout_threshold_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Edge Feather", style = MaterialTheme.typography.labelLarge)
                            Text("${workState.featherPx.roundToInt()} px", style = TimecodeTextStyle)
                        }
                        Slider(
                            value = workState.featherPx,
                            onValueChange = { onUpdateAutoParams(workState.threshold, it) },
                            valueRange = 0f..20f,
                            modifier = Modifier.testTag("cutout_feather_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = onDisableCutout,
                                modifier = Modifier.testTag("cutout_disable_button")
                            ) {
                                Text("Remove Cutout")
                            }
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(
                                onClick = {
                                    workState.previewMaskBitmap?.let {
                                        manualMask = it.copy(Bitmap.Config.ARGB_8888, true)
                                        maskRevision++
                                    }
                                    activeTab = RemoverTab.MANUAL_REFINE
                                },
                                modifier = Modifier.testTag("cutout_open_manual_refine")
                            ) {
                                Text("Manual Refine")
                            }
                            Button(
                                onClick = {
                                    workState.previewMaskBitmap?.let { onApplyMask(it, false) }
                                },
                                enabled = workState.previewMaskBitmap != null,
                                modifier = Modifier.testTag("cutout_apply_auto_button")
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Apply AI")
                            }
                        }
                    } else {
                        // Manual Refine / Eraser Brushes
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = brushMode == RefineBrushMode.ERASE,
                                onClick = { brushMode = RefineBrushMode.ERASE },
                                leadingIcon = { Icon(Icons.Rounded.CleaningServices, null, Modifier.size(16.dp)) },
                                label = { Text("Eraser") },
                                modifier = Modifier.weight(1f).testTag("brush_mode_erase")
                            )
                            FilterChip(
                                selected = brushMode == RefineBrushMode.REPAIR,
                                onClick = { brushMode = RefineBrushMode.REPAIR },
                                leadingIcon = { Icon(Icons.Rounded.Healing, null, Modifier.size(16.dp)) },
                                label = { Text("Repair") },
                                modifier = Modifier.weight(1f).testTag("brush_mode_repair")
                            )
                            FilterChip(
                                selected = brushMode == RefineBrushMode.MAGIC_EDGE,
                                onClick = { brushMode = RefineBrushMode.MAGIC_EDGE },
                                leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(16.dp)) },
                                label = { Text("Magic Edge") },
                                modifier = Modifier.weight(1f).testTag("brush_mode_magic")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Size (${brushSizePx.roundToInt()}px)", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = brushSizePx,
                                    onValueChange = { brushSizePx = it },
                                    valueRange = 8f..72f,
                                    modifier = Modifier.testTag("brush_size_slider")
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Hardness (${(brushHardness * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = brushHardness,
                                    onValueChange = { brushHardness = it },
                                    valueRange = 0.1f..1f,
                                    modifier = Modifier.testTag("brush_hardness_slider")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Cursor Offset (${cursorOffsetDp.roundToInt()}dp)", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = cursorOffsetDp,
                                onValueChange = { cursorOffsetDp = it },
                                valueRange = 0f..110f,
                                modifier = Modifier.weight(1f).testTag("brush_cursor_offset_slider")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onDismiss) { Text("Cancel") }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val finalMask = manualMask ?: workState.previewMaskBitmap
                                    if (finalMask != null) onApplyMask(finalMask, true)
                                },
                                modifier = Modifier.testTag("cutout_apply_manual_button")
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Apply Refined Mask")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun ensureMutableMask(existing: Bitmap?, source: Bitmap): Bitmap {
    if (existing != null) return existing
    return Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).apply {
        AndroidCanvas(this).drawColor(AndroidColor.WHITE)
    }
}
