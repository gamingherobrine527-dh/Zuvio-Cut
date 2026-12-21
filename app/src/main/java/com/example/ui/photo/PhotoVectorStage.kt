package com.example.ui.photo

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.engine.photo.PhotoVectorPaths
import com.example.engine.photo.PhotoVectorRenderer
import com.example.model.PhotoDesignDocument
import com.example.model.PhotoToolMode
import com.example.model.VectorLayer
import com.example.model.VectorLayerKind
import com.example.model.VectorPoint
import com.example.viewmodel.EyedropperTarget
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val CanvaPurple = Color(0xFF8B5CF6)
private val SnapMagenta = Color(0xFFEC4899)

@Composable
fun PhotoVectorStage(
    document: PhotoDesignDocument,
    selectedLayerId: String?,
    backgroundSelected: Boolean,
    toolMode: PhotoToolMode,
    penColorArgb: Long,
    penStrokePx: Float,
    eyedropperTarget: EyedropperTarget,
    viewportZoom: Float,
    onViewportZoomChange: (Float) -> Unit,
    onSelectLayer: (String?) -> Unit,
    onSelectBackground: () -> Unit,
    onDoubleTapText: (String) -> Unit,
    onUpdateLayerLive: (String, (VectorLayer) -> VectorLayer) -> Unit,
    onCommitGesture: (PhotoDesignDocument) -> Unit,
    onAddFreehandStroke: (List<VectorPoint>) -> Unit,
    onEyedropperPicked: (Long) -> Unit,
    onDuplicateSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onBringForward: () -> Unit,
    onSendBackward: () -> Unit,
    onToggleLock: () -> Unit,
    onFlipH: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var snapCenterX by remember { mutableStateOf(false) }
    var snapCenterY by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val activePenPoints = remember { mutableStateListOf<VectorPoint>() }

    val latestDoc by rememberUpdatedState(document)
    val latestZoom by rememberUpdatedState(viewportZoom)
    val latestSelectedId by rememberUpdatedState(selectedLayerId)
    val latestToolMode by rememberUpdatedState(toolMode)
    val latestEyedropper by rememberUpdatedState(eyedropperTarget)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val vw = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val vh = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val padPx = with(density) { 28.dp.toPx() }
        val fitScale = min(
            (vw - padPx * 2f) / document.widthPx.toFloat().coerceAtLeast(1f),
            (vh - padPx * 2f) / document.heightPx.toFloat().coerceAtLeast(1f)
        ).coerceAtLeast(0.05f)
        val totalScale = fitScale * viewportZoom.coerceIn(0.25f, 4f)
        val pageLeft = vw / 2f - (document.widthPx * totalScale) / 2f + panX
        val pageTop = vh / 2f - (document.heightPx * totalScale) / 2f + panY

        fun screenToDoc(offset: Offset): VectorPoint = VectorPoint(
            x = (offset.x - pageLeft) / totalScale,
            y = (offset.y - pageTop) / totalScale
        )

        fun docToScreen(dx: Float, dy: Float): Offset = Offset(
            x = pageLeft + dx * totalScale,
            y = pageTop + dy * totalScale
        )

        fun hitTestLayer(docPt: VectorPoint): VectorLayer? {
            return latestDoc.layers.asReversed().firstOrNull { layer ->
                if (!layer.visible) return@firstOrNull false
                if (layer.kind == VectorLayerKind.LINE_CONNECTOR) {
                    val d1 = distToSegment(docPt.x, docPt.y, layer.startX, layer.startY, layer.endX, layer.endY)
                    val d2 = distToSegment(docPt.x, docPt.y, layer.startX, layer.startY, layer.controlX, layer.controlY)
                    val d3 = distToSegment(docPt.x, docPt.y, layer.controlX, layer.controlY, layer.endX, layer.endY)
                    return@firstOrNull min(d1, min(d2, d3)) <= maxOf(34f, layer.strokeWidthPx * 2.6f)
                }
                if (layer.kind == VectorLayerKind.FREEHAND) {
                    return@firstOrNull layer.freehandPoints.any {
                        hypot(it.x - docPt.x, it.y - docPt.y) <= maxOf(34f, layer.strokeWidthPx * 2.5f)
                    }
                }
                val dx = docPt.x - layer.centerX
                val dy = docPt.y - layer.centerY
                val rad = -layer.rotationDeg * (PI / 180.0)
                val lx = (dx * cos(rad) - dy * sin(rad)).toFloat()
                val ly = (dx * sin(rad) + dy * cos(rad)).toFloat()
                abs(lx) <= layer.width / 2f + 16f && abs(ly) <= layer.height / 2f + 16f
            }
        }

        // Main Vector Stage Canvas (renders mathematically crisp at ANY zoom 25%..400%!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(totalScale, pageLeft, pageTop, toolMode, eyedropperTarget) {
                    if (eyedropperTarget != EyedropperTarget.NONE) {
                        detectTapGestures { tap ->
                            val dp = screenToDoc(tap)
                            val bmp = PhotoVectorRenderer.renderDocumentToBitmap(
                                context = context,
                                doc = latestDoc,
                                targetWidth = 480,
                                targetHeight = (480f * latestDoc.heightPx / latestDoc.widthPx.coerceAtLeast(1)).roundToInt().coerceIn(120, 960),
                                transparentBackground = false
                            )
                            val px = ((dp.x / latestDoc.widthPx) * bmp.width).roundToInt().coerceIn(0, bmp.width - 1)
                            val py = ((dp.y / latestDoc.heightPx) * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
                            val argb = bmp.getPixel(px, py).toLong() and 0xFFFFFFFFL
                            bmp.recycle()
                            onEyedropperPicked(argb)
                        }
                    } else if (toolMode == PhotoToolMode.FREEHAND_PEN) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activePenPoints.clear()
                                activePenPoints.add(screenToDoc(start))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val pt = screenToDoc(change.position)
                                val last = activePenPoints.lastOrNull()
                                if (last == null || hypot(pt.x - last.x, pt.y - last.y) >= 2.5f) {
                                    activePenPoints.add(pt)
                                }
                            },
                            onDragEnd = {
                                if (activePenPoints.size >= 2) {
                                    onAddFreehandStroke(activePenPoints.toList())
                                }
                                activePenPoints.clear()
                            },
                            onDragCancel = {
                                activePenPoints.clear()
                            }
                        )
                    } else {
                        detectTapGestures(
                            onTap = { tap ->
                                val dp = screenToDoc(tap)
                                val hit = hitTestLayer(dp)
                                if (hit != null) {
                                    onSelectLayer(hit.id)
                                } else if (dp.x in 0f..latestDoc.widthPx.toFloat() && dp.y in 0f..latestDoc.heightPx.toFloat()) {
                                    onSelectBackground()
                                } else {
                                    onSelectLayer(null)
                                }
                            },
                            onDoubleTap = { tap ->
                                val dp = screenToDoc(tap)
                                val hit = hitTestLayer(dp)
                                if (hit != null && hit.kind == VectorLayerKind.TEXT && !hit.locked) {
                                    onSelectLayer(hit.id)
                                    onDoubleTapText(hit.id)
                                }
                            }
                        )
                    }
                }
                .pointerInput(toolMode, eyedropperTarget) {
                    if (toolMode != PhotoToolMode.FREEHAND_PEN && eyedropperTarget == EyedropperTarget.NONE) {
                        // Two-finger pinch-to-zoom (25%..400%) & pan
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } >= 2) {
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    if (zoom != 1f || pan != Offset.Zero) {
                                        onViewportZoomChange((latestZoom * zoom).coerceIn(0.25f, 4f))
                                        panX += pan.x
                                        panY += pan.y
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pageW = document.widthPx * totalScale
                val pageH = document.heightPx * totalScale

                // Soft artboard elevation shadow
                drawRect(
                    color = Color.Black.copy(alpha = 0.24f),
                    topLeft = Offset(pageLeft + 4.dp.toPx(), pageTop + 6.dp.toPx()),
                    size = Size(pageW, pageH)
                )

                // Checkerboard backing when transparent export is previewed
                if (document.background.transparentOnExport) {
                    val cell = 14.dp.toPx()
                    val cols = (pageW / cell).toInt() + 1
                    val rows = (pageH / cell).toInt() + 1
                    for (r in 0..rows) {
                        for (c in 0..cols) {
                            val x = pageLeft + c * cell
                            val y = pageTop + r * cell
                            val w = min(cell, pageLeft + pageW - x)
                            val h = min(cell, pageTop + pageH - y)
                            if (w > 0 && h > 0) {
                                drawRect(
                                    color = if ((r + c) % 2 == 0) Color(0xFFFFFFFF) else Color(0xFFDCDFE5),
                                    topLeft = Offset(x, y),
                                    size = Size(w, h)
                                )
                            }
                        }
                    }
                }

                // True mathematical vector document render directly into zoomed canvas coordinates!
                drawIntoCanvas { composeCanvas ->
                    val nc = composeCanvas.nativeCanvas
                    nc.save()
                    nc.translate(pageLeft, pageTop)
                    nc.scale(totalScale, totalScale)
                    PhotoVectorRenderer.drawDocument(
                        context = context,
                        canvas = nc,
                        doc = document,
                        transparentBackground = document.background.transparentOnExport,
                        maxBitmapEdgePx = if (viewportZoom > 1.5f) 2560 else 1600
                    )

                    // Live smooth Bezier preview stroke while drawing with Freehand Pen
                    if (activePenPoints.size >= 2) {
                        val path = PhotoVectorPaths.buildSmoothFreehandPath(activePenPoints)
                        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            style = android.graphics.Paint.Style.STROKE
                            strokeWidth = penStrokePx
                            strokeCap = android.graphics.Paint.Cap.ROUND
                            strokeJoin = android.graphics.Paint.Join.ROUND
                            color = penColorArgb.toInt()
                        }
                        nc.drawPath(path, p)
                    }
                    nc.restore()
                }

                // Selected background purple border
                if (backgroundSelected) {
                    drawRect(
                        color = CanvaPurple,
                        topLeft = Offset(pageLeft, pageTop),
                        size = Size(pageW, pageH),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                // Magnetic center snap guides
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                if (snapCenterX) {
                    val cx = pageLeft + pageW / 2f
                    drawLine(SnapMagenta, Offset(cx, pageTop), Offset(cx, pageTop + pageH), strokeWidth = 1.6.dp.toPx(), pathEffect = dash)
                }
                if (snapCenterY) {
                    val cy = pageTop + pageH / 2f
                    drawLine(SnapMagenta, Offset(pageLeft, cy), Offset(pageLeft + pageW, cy), strokeWidth = 1.6.dp.toPx(), pathEffect = dash)
                }
            }

            // Canva-style On-Canvas Selection Overlay (purple box, 4 corners, 4 edge bars, floating top pill, bottom Rotate + Move handles)
            val selected = selectedLayerId?.let { id -> document.layers.firstOrNull { it.id == id } }
            if (selected != null && selected.visible && toolMode == PhotoToolMode.SELECT && eyedropperTarget == EyedropperTarget.NONE) {
                if (selected.kind == VectorLayerKind.LINE_CONNECTOR) {
                    ConnectorSelectionHandles(
                        layer = selected,
                        docToScreen = ::docToScreen,
                        totalScale = totalScale,
                        latestDoc = latestDoc,
                        onUpdateLayerLive = onUpdateLayerLive,
                        onCommitGesture = onCommitGesture,
                        onDuplicate = onDuplicateSelected,
                        onDelete = onDeleteSelected
                    )
                } else {
                    val screenCenter = docToScreen(selected.centerX, selected.centerY)
                    val boxW = (selected.width * totalScale).coerceAtLeast(36f)
                    val boxH = (selected.height * totalScale).coerceAtLeast(36f)
                    val beforeSnap by remember(selected.id) { mutableStateOf(document) }
                    var gestureSnapshot by remember { mutableStateOf<PhotoDesignDocument?>(null) }

                    // Invisible body drag region for direct moving on the element
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (screenCenter.x - boxW / 2f).roundToInt(),
                                    (screenCenter.y - boxH / 2f).roundToInt()
                                )
                            }
                            .size(
                                width = with(density) { boxW.toDp() },
                                height = with(density) { boxH.toDp() }
                            )
                            .pointerInput(selected.id, selected.locked, totalScale) {
                                if (!selected.locked) {
                                    detectDragGestures(
                                        onDragStart = { gestureSnapshot = latestDoc },
                                        onDragEnd = {
                                            snapCenterX = false
                                            snapCenterY = false
                                            gestureSnapshot?.let(onCommitGesture)
                                            gestureSnapshot = null
                                        },
                                        onDragCancel = {
                                            snapCenterX = false
                                            snapCenterY = false
                                            gestureSnapshot = null
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val dxDoc = dragAmount.x / totalScale
                                            val dyDoc = dragAmount.y / totalScale
                                            onUpdateLayerLive(selected.id) { l ->
                                                var nx = l.centerX + dxDoc
                                                var ny = l.centerY + dyDoc
                                                val docCx = latestDoc.widthPx / 2f
                                                val docCy = latestDoc.heightPx / 2f
                                                val thresh = 14f / totalScale
                                                val hitX = abs(nx - docCx) < thresh
                                                val hitY = abs(ny - docCy) < thresh
                                                if (hitX && !snapCenterX) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (hitY && !snapCenterY) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                snapCenterX = hitX
                                                snapCenterY = hitY
                                                if (hitX) nx = docCx
                                                if (hitY) ny = docCy
                                                l.copy(centerX = nx, centerY = ny)
                                            }
                                        }
                                    )
                                }
                            }
                    )

                    // Crisp Purple Bounding Box Outline
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val corners = listOf(
                            Offset(-boxW / 2f, -boxH / 2f),
                            Offset(boxW / 2f, -boxH / 2f),
                            Offset(boxW / 2f, boxH / 2f),
                            Offset(-boxW / 2f, boxH / 2f)
                        ).map { c -> rotatePoint(c, selected.rotationDeg) + screenCenter }
                        for (i in 0..3) {
                            drawLine(CanvaPurple, corners[i], corners[(i + 1) % 4], strokeWidth = 1.8.dp.toPx())
                        }
                    }

                    // 4 Corner Scale Handles
                    val cornerDefs = listOf(
                        Pair(-1f, -1f), Pair(1f, -1f), Pair(1f, 1f), Pair(-1f, 1f)
                    )
                    cornerDefs.forEach { (sx, sy) ->
                        val handlePos = rotatePoint(Offset(sx * boxW / 2f, sy * boxH / 2f), selected.rotationDeg) + screenCenter
                        SelectionDotHandle(
                            center = handlePos,
                            sizeDp = 16.dp,
                            onDragStart = { gestureSnapshot = latestDoc },
                            onDragEnd = {
                                gestureSnapshot?.let(onCommitGesture)
                                gestureSnapshot = null
                            },
                            onDrag = { delta ->
                                val dLocal = rotatePoint(delta, -selected.rotationDeg)
                                val dw = (dLocal.x * sx) / totalScale
                                val dh = (dLocal.y * sy) / totalScale
                                onUpdateLayerLive(selected.id) { l ->
                                    val newW = (l.width + dw * 2f).coerceAtLeast(36f)
                                    val scaleFactor = newW / l.width.coerceAtLeast(1f)
                                    val newH = if (l.kind == VectorLayerKind.TEXT) {
                                        (l.height + dh * 2f).coerceAtLeast(36f)
                                    } else {
                                        (l.height * scaleFactor).coerceAtLeast(36f)
                                    }
                                    if (l.kind == VectorLayerKind.TEXT) {
                                        l.copy(
                                            width = newW,
                                            height = newH,
                                            fontSizePx = (l.fontSizePx * scaleFactor).coerceIn(12f, 240f)
                                        )
                                    } else {
                                        l.copy(width = newW, height = newH)
                                    }
                                }
                            }
                        )
                    }

                    // Side Width / Height Resize Handles (Strict Scope: ALL 4 ONLY for SVG Elements; Left/Right width-wrap for Text; NONE for Gallery Photos/Images)
                    val sideDefs = when (selected.kind) {
                        VectorLayerKind.SHAPE,
                        VectorLayerKind.GRAPHIC,
                        VectorLayerKind.FRAME -> listOf(
                            Triple(0f, -1f, false),
                            Triple(0f, 1f, false),
                            Triple(-1f, 0f, true),
                            Triple(1f, 0f, true)
                        )
                        VectorLayerKind.TEXT -> listOf(
                            Triple(-1f, 0f, true),
                            Triple(1f, 0f, true)
                        )
                        else -> emptyList()
                    }
                    sideDefs.forEach { (sx, sy, isHorizontal) ->
                        val handlePos = rotatePoint(Offset(sx * boxW / 2f, sy * boxH / 2f), selected.rotationDeg) + screenCenter
                        SelectionBarHandle(
                            center = handlePos,
                            isVerticalBar = isHorizontal,
                            onDragStart = { gestureSnapshot = latestDoc },
                            onDragEnd = {
                                gestureSnapshot?.let(onCommitGesture)
                                gestureSnapshot = null
                            },
                            onDrag = { delta ->
                                val dLocal = rotatePoint(delta, -selected.rotationDeg)
                                onUpdateLayerLive(selected.id) { l ->
                                    if (isHorizontal) {
                                        val nextW = (l.width + (dLocal.x * sx * 2f) / totalScale).coerceAtLeast(36f)
                                        l.copy(width = nextW)
                                    } else {
                                        val nextH = (l.height + (dLocal.y * sy * 2f) / totalScale).coerceAtLeast(30f)
                                        l.copy(height = nextH)
                                    }
                                }
                            }
                        )
                    }

                    // Floating Top Pill: Duplicate | Delete | More...
                    val pillY = (screenCenter.y - boxH / 2f - with(density) { 52.dp.toPx() }).coerceIn(12f, vh - 120f)
                    val pillX = (screenCenter.x - with(density) { 78.dp.toPx() }).coerceIn(8f, vw - with(density) { 164.dp.toPx() })
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .offset { IntOffset(pillX.roundToInt(), pillY.roundToInt()) }
                            .zIndex(20f)
                            .testTag("photo_selection_top_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            IconButton(
                                onClick = onDuplicateSelected,
                                modifier = Modifier.testTag("photo_action_duplicate")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate layer", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = onDeleteSelected,
                                modifier = Modifier.testTag("photo_action_delete")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete layer", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                            }
                            Box {
                                IconButton(
                                    onClick = { showMoreMenu = true },
                                    modifier = Modifier.testTag("photo_action_more")
                                ) {
                                    Icon(Icons.Rounded.MoreHoriz, contentDescription = "More layer options", modifier = Modifier.size(19.dp))
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Bring Forward") },
                                        leadingIcon = { Icon(Icons.Rounded.KeyboardArrowUp, null) },
                                        onClick = { showMoreMenu = false; onBringForward() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Send Backward") },
                                        leadingIcon = { Icon(Icons.Rounded.KeyboardArrowDown, null) },
                                        onClick = { showMoreMenu = false; onSendBackward() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Flip Horizontal") },
                                        leadingIcon = { Icon(Icons.Rounded.Flip, null) },
                                        onClick = { showMoreMenu = false; onFlipH() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (selected.locked) "Unlock Layer" else "Lock Layer") },
                                        leadingIcon = { Icon(if (selected.locked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null) },
                                        onClick = { showMoreMenu = false; onToggleLock() }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Circular Rotate (↻) and Move (✛) Handles right beneath the element
                    val bottomY = (screenCenter.y + boxH / 2f + with(density) { 26.dp.toPx() }).coerceIn(60f, vh - 56f)
                    val rotateCenter = Offset(screenCenter.x - with(density) { 26.dp.toPx() }, bottomY)
                    val moveCenter = Offset(screenCenter.x + with(density) { 26.dp.toPx() }, bottomY)

                    CircularControlHandle(
                        center = rotateCenter,
                        icon = Icons.Rounded.RotateRight,
                        contentDescription = "Rotate element",
                        onDragStart = { gestureSnapshot = latestDoc },
                        onDragEnd = {
                            gestureSnapshot?.let(onCommitGesture)
                            gestureSnapshot = null
                        },
                        onDrag = { pointerScreen ->
                            val angle = Math.toDegrees(
                                atan2((pointerScreen.y - screenCenter.y).toDouble(), (pointerScreen.x - screenCenter.x).toDouble())
                            ).toFloat() - 90f
                            val snapped = if (abs(angle % 45f) < 4f) (angle / 45f).roundToInt() * 45f else angle
                            onUpdateLayerLive(selected.id) { l -> l.copy(rotationDeg = snapped) }
                        }
                    )

                    CircularMoveHandle(
                        center = moveCenter,
                        onDragStart = { gestureSnapshot = latestDoc },
                        onDragEnd = {
                            snapCenterX = false
                            snapCenterY = false
                            gestureSnapshot?.let(onCommitGesture)
                            gestureSnapshot = null
                        },
                        onDragDelta = { dragAmount ->
                            val dxDoc = dragAmount.x / totalScale
                            val dyDoc = dragAmount.y / totalScale
                            onUpdateLayerLive(selected.id) { l ->
                                var nx = l.centerX + dxDoc
                                var ny = l.centerY + dyDoc
                                val thresh = 14f / totalScale
                                snapCenterX = abs(nx - latestDoc.widthPx / 2f) < thresh
                                snapCenterY = abs(ny - latestDoc.heightPx / 2f) < thresh
                                if (snapCenterX) nx = latestDoc.widthPx / 2f
                                if (snapCenterY) ny = latestDoc.heightPx / 2f
                                l.copy(centerX = nx, centerY = ny)
                            }
                        }
                    )
                }
            }

            // Floating Zoom % Reset Chip in top-right when zoomed
            if (abs(viewportZoom - 1f) > 0.04f || abs(panX) > 8f || abs(panY) > 8f) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    onClick = {
                        onViewportZoomChange(1f)
                        panX = 0f
                        panY = 0f
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "${(viewportZoom * 100).roundToInt()}% · Fit",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Eyedropper mode banner
            if (eyedropperTarget != EyedropperTarget.NONE) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CanvaPurple,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                ) {
                    Text(
                        text = "Eyedropper Active · Tap canvas to pick color",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectorSelectionHandles(
    layer: VectorLayer,
    docToScreen: (Float, Float) -> Offset,
    totalScale: Float,
    latestDoc: PhotoDesignDocument,
    onUpdateLayerLive: (String, (VectorLayer) -> VectorLayer) -> Unit,
    onCommitGesture: (PhotoDesignDocument) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val startS = docToScreen(layer.startX, layer.startY)
    val endS = docToScreen(layer.endX, layer.endY)
    val midS = docToScreen(layer.controlX, layer.controlY)
    var snapshot by remember { mutableStateOf<PhotoDesignDocument?>(null) }

    // Top Floating Pill above midpoint
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .offset { IntOffset((midS.x - 48f).roundToInt(), (midS.y - 120f).roundToInt().coerceAtLeast(16)) }
            .zIndex(20f)
    ) {
        Row {
            IconButton(onClick = onDuplicate) {
                Icon(Icons.Rounded.ContentCopy, "Duplicate connector", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, "Delete connector", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
            }
        }
    }

    SelectionDotHandle(
        center = startS,
        sizeDp = 18.dp,
        fillColor = Color.White,
        onDragStart = { snapshot = latestDoc },
        onDragEnd = { snapshot?.let(onCommitGesture); snapshot = null },
        onDrag = { d ->
            onUpdateLayerLive(layer.id) { l ->
                l.copy(startX = l.startX + d.x / totalScale, startY = l.startY + d.y / totalScale)
            }
        }
    )
    SelectionDotHandle(
        center = midS,
        sizeDp = 18.dp,
        fillColor = CanvaPurple,
        onDragStart = { snapshot = latestDoc },
        onDragEnd = { snapshot?.let(onCommitGesture); snapshot = null },
        onDrag = { d ->
            onUpdateLayerLive(layer.id) { l ->
                l.copy(controlX = l.controlX + d.x / totalScale, controlY = l.controlY + d.y / totalScale)
            }
        }
    )
    SelectionDotHandle(
        center = endS,
        sizeDp = 18.dp,
        fillColor = Color.White,
        onDragStart = { snapshot = latestDoc },
        onDragEnd = { snapshot?.let(onCommitGesture); snapshot = null },
        onDrag = { d ->
            onUpdateLayerLive(layer.id) { l ->
                l.copy(endX = l.endX + d.x / totalScale, endY = l.endY + d.y / totalScale)
            }
        }
    )
}

@Composable
private fun SelectionDotHandle(
    center: Offset,
    sizeDp: androidx.compose.ui.unit.Dp,
    fillColor: Color = Color.White,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDrag: (Offset) -> Unit
) {
    val density = LocalDensity.current
    val hitPx = with(density) { 40.dp.toPx() }
    val latestOnDrag by rememberUpdatedState(onDrag)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset((center.x - hitPx / 2f).roundToInt(), (center.y - hitPx / 2f).roundToInt()) }
            .size(40.dp)
            .zIndex(15f)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onDrag = { ch, drag ->
                        ch.consume()
                        latestOnDrag(drag)
                    }
                )
            }
    ) {
        Surface(
            shape = CircleShape,
            color = fillColor,
            border = BorderStroke(2.dp, if (fillColor == CanvaPurple) Color.White else CanvaPurple),
            shadowElevation = 3.dp,
            modifier = Modifier.size(sizeDp)
        ) {}
    }
}

@Composable
private fun SelectionBarHandle(
    center: Offset,
    isVerticalBar: Boolean,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDrag: (Offset) -> Unit
) {
    val density = LocalDensity.current
    val hitPx = with(density) { 36.dp.toPx() }
    val latestOnDrag by rememberUpdatedState(onDrag)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset((center.x - hitPx / 2f).roundToInt(), (center.y - hitPx / 2f).roundToInt()) }
            .size(36.dp)
            .zIndex(14f)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onDrag = { ch, drag ->
                        ch.consume()
                        latestOnDrag(drag)
                    }
                )
            }
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            border = BorderStroke(1.6.dp, CanvaPurple),
            shadowElevation = 2.dp,
            modifier = if (isVerticalBar) Modifier.size(width = 7.dp, height = 22.dp) else Modifier.size(width = 22.dp, height = 7.dp)
        ) {}
    }
}

@Composable
private fun CircularControlHandle(
    center: Offset,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDrag: (Offset) -> Unit
) {
    val density = LocalDensity.current
    val hitPx = with(density) { 44.dp.toPx() }
    val latestOnDrag by rememberUpdatedState(onDrag)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset((center.x - hitPx / 2f).roundToInt(), (center.y - hitPx / 2f).roundToInt()) }
            .size(44.dp)
            .zIndex(16f)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onDrag = { ch, _ ->
                        ch.consume()
                        latestOnDrag(center + ch.position - Offset(hitPx / 2f, hitPx / 2f))
                    }
                )
            }
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(1.2.dp, CanvaPurple.copy(alpha = 0.55f)),
            shadowElevation = 4.dp,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = contentDescription, tint = Color(0xFF1F2937), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun CircularMoveHandle(
    center: Offset,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDragDelta: (Offset) -> Unit
) {
    val density = LocalDensity.current
    val hitPx = with(density) { 44.dp.toPx() }
    val latestOnDrag by rememberUpdatedState(onDragDelta)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset((center.x - hitPx / 2f).roundToInt(), (center.y - hitPx / 2f).roundToInt()) }
            .size(44.dp)
            .zIndex(16f)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onDrag = { ch, drag ->
                        ch.consume()
                        latestOnDrag(drag)
                    }
                )
            }
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(1.2.dp, CanvaPurple.copy(alpha = 0.55f)),
            shadowElevation = 4.dp,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.OpenWith, contentDescription = "Move element", tint = Color(0xFF1F2937), modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun rotatePoint(p: Offset, deg: Float): Offset {
    if (deg == 0f) return p
    val r = deg * (PI / 180.0)
    val c = cos(r).toFloat()
    val s = sin(r).toFloat()
    return Offset(p.x * c - p.y * s, p.x * s + p.y * c)
}

private fun distToSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    val lenSq = dx * dx + dy * dy
    if (lenSq < 1e-4f) return hypot(px - x1, py - y1)
    val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
    return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
}
