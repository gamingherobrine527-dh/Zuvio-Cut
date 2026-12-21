package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ActiveCamSlot
import com.example.model.AiDetectionState
import com.example.model.CamCornerPreset
import com.example.model.DetectedCamCandidate
import com.example.model.DualCamLayout
import com.example.model.DualSelectionMode
import com.example.model.FacecamMode
import com.example.model.NormalizedRect
import com.example.ui.theme.FlowBlack
import com.example.ui.theme.FlowGlassBorder
import com.example.ui.theme.FlowGlassBorderStrong
import com.example.ui.theme.FlowGlassFill
import com.example.ui.theme.FlowGlassFillStrong
import com.example.ui.theme.FlowSurface
import com.example.ui.theme.FlowSurfaceHigh
import com.example.ui.theme.FlowTextSecondary
import com.example.ui.theme.FlowWhite
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class CropDragMode {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    DRAW_NEW
}

@Composable
fun PinStreamerCamOverlay(
    frameBitmap: Bitmap?,
    isLoadingFrame: Boolean,
    videoAspectRatio: Float,
    facecamMode: FacecamMode,
    dualCamLayout: DualCamLayout,
    targetSlotAspect: Float,
    draftCam1Rect: NormalizedRect,
    draftCam2Rect: NormalizedRect,
    activeCam: ActiveCamSlot,
    selectionMode: DualSelectionMode,
    manualFallbackNotice: String?,
    aiState: AiDetectionState,
    onSelectFacecamMode: (FacecamMode) -> Unit,
    onSelectDualLayout: (DualCamLayout) -> Unit,
    onSwapDualCams: () -> Unit,
    onSelectActiveCam: (ActiveCamSlot) -> Unit,
    onSelectSelectionMode: (DualSelectionMode) -> Unit,
    onDraftRectChange: (ActiveCamSlot, NormalizedRect) -> Unit,
    onDraftZoomChange: (ActiveCamSlot, Float) -> Unit,
    onApplyPreset: (CamCornerPreset) -> Unit,
    onSelectAiCandidate: (DetectedCamCandidate) -> Unit,
    onLockCam: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCancel)

    val isDualMode = facecamMode == FacecamMode.DUAL
    val aiCandidates = (aiState as? AiDetectionState.Success)?.candidates.orEmpty()
    val selectedCandidateId = (aiState as? AiDetectionState.Success)?.selectedCandidateId

    val safeAspect = videoAspectRatio.coerceIn(0.8f, 2.5f)
    val normLockedAspect = (targetSlotAspect / safeAspect).coerceIn(0.15f, 4.5f)

    val activeRect = if (!isDualMode || activeCam == ActiveCamSlot.CAM_1) draftCam1Rect else draftCam2Rect

    val latestCam1 by rememberUpdatedState(draftCam1Rect)
    val latestCam2 by rememberUpdatedState(draftCam2Rect)
    val latestActiveCam by rememberUpdatedState(activeCam)
    val latestIsDual by rememberUpdatedState(isDualMode)
    val latestNormAspect by rememberUpdatedState(normLockedAspect)
    val latestOnRectChange by rememberUpdatedState(onDraftRectChange)
    val latestOnSelectCam by rememberUpdatedState(onSelectActiveCam)
    val latestCandidates by rememberUpdatedState(aiCandidates)
    val latestOnSelectCandidate by rememberUpdatedState(onSelectAiCandidate)

    var dragMode by remember { mutableStateOf(CropDragMode.NONE) }
    var dragTargetSlot by remember { mutableStateOf(ActiveCamSlot.CAM_1) }
    var anchorPoint by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FlowBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Minimal Google Flow Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (isDualMode) R.string.pin_cams_dual_title else R.string.pin_cam_title
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        color = FlowWhite
                    )
                    Text(
                        text = stringResource(
                            if (isDualMode) R.string.pin_cams_dual_subtitle else R.string.pin_cam_subtitle
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = FlowTextSecondary
                    )
                }
                FlowGlassCircleButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    onClick = onCancel,
                    modifier = Modifier.testTag("pin_cam_close_button")
                )
            }

            // Clear '1 Face-Cam' / '2 Face-Cams' Toggle + 'Auto AI' / 'Manual Select' Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SegmentedGlassPill(
                    firstLabel = stringResource(R.string.mode_one_cam),
                    secondLabel = stringResource(R.string.mode_two_cams),
                    firstSelected = !isDualMode,
                    onSelectFirst = { onSelectFacecamMode(FacecamMode.SINGLE) },
                    onSelectSecond = { onSelectFacecamMode(FacecamMode.DUAL) },
                    firstTag = "pin_mode_single_button",
                    secondTag = "pin_mode_dual_button"
                )

                if (isDualMode) {
                    SegmentedGlassPill(
                        firstLabel = stringResource(R.string.selection_mode_auto),
                        secondLabel = stringResource(R.string.selection_mode_manual),
                        firstSelected = selectionMode == DualSelectionMode.AUTO,
                        onSelectFirst = { onSelectSelectionMode(DualSelectionMode.AUTO) },
                        onSelectSecond = { onSelectSelectionMode(DualSelectionMode.MANUAL) },
                        firstTag = "selection_mode_auto_button",
                        secondTag = "selection_mode_manual_button"
                    )
                }
            }

            // Automatic Fallback / Manual Select Notice Banner
            if (isDualMode && !manualFallbackNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FlowGlassFill,
                    border = BorderStroke(1.dp, FlowGlassBorderStrong),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_fallback_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = FlowWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = manualFallbackNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = FlowWhite
                        )
                    }
                }
            }

            // Full 16:9 Interactive Frame with Single or Dual Aspect-Locked Crop Boxes
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(safeAspect)
                    .testTag("pin_cam_frame_container"),
                shape = RoundedCornerShape(18.dp),
                color = FlowSurface,
                border = BorderStroke(1.dp, FlowGlassBorder)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                    if (frameBitmap != null && !frameBitmap.isRecycled) {
                        val imageBitmap = remember(frameBitmap) { frameBitmap.asImageBitmap() }
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = stringResource(R.string.pin_frame_cd),
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (isLoadingFrame) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = FlowWhite,
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    // Interactive Crop Overlay Canvas (Move, Aspect-Locked Resize, Draw-New-Box, Tap-to-Select)
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { tapOffset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val nx = (tapOffset.x / w).coerceIn(0f, 1f)
                                    val ny = (tapOffset.y / h).coerceIn(0f, 1f)

                                    if (latestIsDual) {
                                        // 1. Tap inside Cam 1 or Cam 2 switches active box
                                        val hitCam1 = latestCam1.contains(nx, ny, padding = 0.01f)
                                        val hitCam2 = latestCam2.contains(nx, ny, padding = 0.01f)
                                        if (hitCam2 && !hitCam1) {
                                            latestOnSelectCam(ActiveCamSlot.CAM_2)
                                            return@detectTapGestures
                                        }
                                        if (hitCam1 && !hitCam2) {
                                            latestOnSelectCam(ActiveCamSlot.CAM_1)
                                            return@detectTapGestures
                                        }
                                    }

                                    // 2. Tap an AI detected face candidate assigns it to active cam
                                    val hitAi = latestCandidates.firstOrNull { c ->
                                        c.rect.contains(nx, ny)
                                    }
                                    if (hitAi != null) {
                                        latestOnSelectCandidate(hitAi)
                                        return@detectTapGestures
                                    }

                                    // 3. Tap empty space centers active cam at tapped spot (Tap-to-Select)
                                    val slot = if (latestIsDual) latestActiveCam else ActiveCamSlot.CAM_1
                                    val cur = if (slot == ActiveCamSlot.CAM_1) latestCam1 else latestCam2
                                    val recentered = cur.translate(nx - cur.centerX, ny - cur.centerY)
                                    latestOnRectChange(slot, recentered)
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val nx = (start.x / w).coerceIn(0f, 1f)
                                        val ny = (start.y / h).coerceIn(0f, 1f)
                                        val handleRadius = 32.dp.toPx()

                                        fun detectCorner(rect: NormalizedRect): CropDragMode? {
                                            val left = rect.xmin * w
                                            val top = rect.ymin * h
                                            val right = rect.xmax * w
                                            val bottom = rect.ymax * h
                                            val dTL = hypot(start.x - left, start.y - top)
                                            val dTR = hypot(start.x - right, start.y - top)
                                            val dBL = hypot(start.x - left, start.y - bottom)
                                            val dBR = hypot(start.x - right, start.y - bottom)
                                            val minCorner = minOf(dTL, dTR, dBL, dBR)
                                            return when {
                                                minCorner <= handleRadius && minCorner == dTL -> CropDragMode.TOP_LEFT
                                                minCorner <= handleRadius && minCorner == dTR -> CropDragMode.TOP_RIGHT
                                                minCorner <= handleRadius && minCorner == dBL -> CropDragMode.BOTTOM_LEFT
                                                minCorner <= handleRadius && minCorner == dBR -> CropDragMode.BOTTOM_RIGHT
                                                else -> null
                                            }
                                        }

                                        val activeSlot = if (latestIsDual) latestActiveCam else ActiveCamSlot.CAM_1
                                        val primaryRect = if (activeSlot == ActiveCamSlot.CAM_1) latestCam1 else latestCam2
                                        val otherSlot = if (activeSlot == ActiveCamSlot.CAM_1) ActiveCamSlot.CAM_2 else ActiveCamSlot.CAM_1
                                        val otherRect = if (otherSlot == ActiveCamSlot.CAM_1) latestCam1 else latestCam2

                                        // Check active box corner handles first
                                        val activeCorner = detectCorner(primaryRect)
                                        if (activeCorner != null) {
                                            dragTargetSlot = activeSlot
                                            dragMode = activeCorner
                                            anchorPoint = when (activeCorner) {
                                                CropDragMode.TOP_LEFT -> Offset(primaryRect.xmax, primaryRect.ymax)
                                                CropDragMode.TOP_RIGHT -> Offset(primaryRect.xmin, primaryRect.ymax)
                                                CropDragMode.BOTTOM_LEFT -> Offset(primaryRect.xmax, primaryRect.ymin)
                                                CropDragMode.BOTTOM_RIGHT -> Offset(primaryRect.xmin, primaryRect.ymin)
                                                else -> Offset(nx, ny)
                                            }
                                            return@detectDragGestures
                                        }

                                        // Check active box body for drag-to-move
                                        if (primaryRect.contains(nx, ny, padding = 0.01f)) {
                                            dragTargetSlot = activeSlot
                                            dragMode = CropDragMode.MOVE
                                            return@detectDragGestures
                                        }

                                        // In Dual mode, check the inactive box's corners or body
                                        if (latestIsDual) {
                                            val otherCorner = detectCorner(otherRect)
                                            if (otherCorner != null) {
                                                latestOnSelectCam(otherSlot)
                                                dragTargetSlot = otherSlot
                                                dragMode = otherCorner
                                                anchorPoint = when (otherCorner) {
                                                    CropDragMode.TOP_LEFT -> Offset(otherRect.xmax, otherRect.ymax)
                                                    CropDragMode.TOP_RIGHT -> Offset(otherRect.xmin, otherRect.ymax)
                                                    CropDragMode.BOTTOM_LEFT -> Offset(otherRect.xmax, otherRect.ymin)
                                                    CropDragMode.BOTTOM_RIGHT -> Offset(otherRect.xmin, otherRect.ymin)
                                                    else -> Offset(nx, ny)
                                                }
                                                return@detectDragGestures
                                            }
                                            if (otherRect.contains(nx, ny, padding = 0.01f)) {
                                                latestOnSelectCam(otherSlot)
                                                dragTargetSlot = otherSlot
                                                dragMode = CropDragMode.MOVE
                                                return@detectDragGestures
                                            }
                                        }

                                        // Click-and-drag on empty frame space draws a fresh bounding box for active cam!
                                        dragTargetSlot = activeSlot
                                        dragMode = CropDragMode.DRAW_NEW
                                        anchorPoint = Offset(nx, ny)
                                    },
                                    onDragEnd = { dragMode = CropDragMode.NONE },
                                    onDragCancel = { dragMode = CropDragMode.NONE },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val dx = dragAmount.x / w
                                        val dy = dragAmount.y / h
                                        val curX = (change.position.x / w).coerceIn(0f, 1f)
                                        val curY = (change.position.y / h).coerceIn(0f, 1f)

                                        val slot = if (latestIsDual) dragTargetSlot else ActiveCamSlot.CAM_1
                                        val cur = if (slot == ActiveCamSlot.CAM_1) latestCam1 else latestCam2
                                        val minSize = NormalizedRect.MIN_SIZE

                                        val updated = when (dragMode) {
                                            CropDragMode.MOVE -> cur.translate(dx, dy)

                                            CropDragMode.DRAW_NEW -> {
                                                if (latestIsDual) {
                                                    NormalizedRect.buildAspectLockedFromAnchor(
                                                        anchorX = anchorPoint.x,
                                                        anchorY = anchorPoint.y,
                                                        dragX = curX,
                                                        dragY = curY,
                                                        normAspect = latestNormAspect
                                                    )
                                                } else {
                                                    val x1 = minOf(anchorPoint.x, curX)
                                                    val y1 = minOf(anchorPoint.y, curY)
                                                    val x2 = maxOf(anchorPoint.x, curX)
                                                    val y2 = maxOf(anchorPoint.y, curY)
                                                    NormalizedRect(y1, x1, y2, x2).clamped()
                                                }
                                            }

                                            CropDragMode.TOP_LEFT,
                                            CropDragMode.TOP_RIGHT,
                                            CropDragMode.BOTTOM_LEFT,
                                            CropDragMode.BOTTOM_RIGHT -> {
                                                if (latestIsDual) {
                                                    // Strictly lock aspect ratio to destination slot in Dual Mode
                                                    NormalizedRect.buildAspectLockedFromAnchor(
                                                        anchorX = anchorPoint.x,
                                                        anchorY = anchorPoint.y,
                                                        dragX = curX,
                                                        dragY = curY,
                                                        normAspect = latestNormAspect
                                                    )
                                                } else {
                                                    when (dragMode) {
                                                        CropDragMode.TOP_LEFT -> cur.copy(
                                                            xmin = (cur.xmin + dx).coerceIn(0f, cur.xmax - minSize),
                                                            ymin = (cur.ymin + dy).coerceIn(0f, cur.ymax - minSize)
                                                        )
                                                        CropDragMode.TOP_RIGHT -> cur.copy(
                                                            xmax = (cur.xmax + dx).coerceIn(cur.xmin + minSize, 1f),
                                                            ymin = (cur.ymin + dy).coerceIn(0f, cur.ymax - minSize)
                                                        )
                                                        CropDragMode.BOTTOM_LEFT -> cur.copy(
                                                            xmin = (cur.xmin + dx).coerceIn(0f, cur.xmax - minSize),
                                                            ymax = (cur.ymax + dy).coerceIn(cur.ymin + minSize, 1f)
                                                        )
                                                        else -> cur.copy(
                                                            xmax = (cur.xmax + dx).coerceIn(cur.xmin + minSize, 1f),
                                                            ymax = (cur.ymax + dy).coerceIn(cur.ymin + minSize, 1f)
                                                        )
                                                    }
                                                }
                                            }

                                            CropDragMode.NONE -> cur
                                        }
                                        latestOnRectChange(slot, updated.clamped())
                                    }
                                )
                            }
                    ) {
                        val w = size.width
                        val h = size.height

                        fun NormalizedRect.toPxRect(): Rect = Rect(
                            left = xmin * w,
                            top = ymin * h,
                            right = xmax * w,
                            bottom = ymax * h
                        )

                        val cam1Px = draftCam1Rect.toPxRect()
                        val cam2Px = draftCam2Rect.toPxRect()

                        // Dark scrim outside the active crop box(es)
                        val cutoutPath = Path().apply {
                            addRect(cam1Px)
                            if (isDualMode) {
                                addRect(cam2Px)
                            }
                        }
                        clipPath(cutoutPath, clipOp = ClipOp.Difference) {
                            drawRect(
                                color = Color.Black.copy(alpha = 0.62f),
                                topLeft = Offset.Zero,
                                size = Size(w, h)
                            )
                        }

                        // Subtle dashed white outlines for AI-detected faces
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                        aiCandidates.forEach { candidate ->
                            val r = candidate.rect.toPxRect()
                            drawRect(
                                color = FlowWhite.copy(alpha = 0.42f),
                                topLeft = Offset(r.left, r.top),
                                size = Size(r.width, r.height),
                                style = Stroke(width = 1.4.dp.toPx(), pathEffect = dashEffect)
                            )
                        }

                        fun drawCropBox(pxRect: Rect, isActive: Boolean) {
                            val boxW = pxRect.width.coerceAtLeast(1f)
                            val boxH = pxRect.height.coerceAtLeast(1f)

                            if (isActive) {
                                // Subtle rule-of-thirds guides
                                val guideColor = FlowWhite.copy(alpha = 0.22f)
                                drawLine(guideColor, Offset(pxRect.left + boxW / 3f, pxRect.top), Offset(pxRect.left + boxW / 3f, pxRect.bottom), 1.dp.toPx())
                                drawLine(guideColor, Offset(pxRect.left + 2f * boxW / 3f, pxRect.top), Offset(pxRect.left + 2f * boxW / 3f, pxRect.bottom), 1.dp.toPx())
                                drawLine(guideColor, Offset(pxRect.left, pxRect.top + boxH / 3f), Offset(pxRect.right, pxRect.top + boxH / 3f), 1.dp.toPx())
                                drawLine(guideColor, Offset(pxRect.left, pxRect.top + 2f * boxH / 3f), Offset(pxRect.right, pxRect.top + 2f * boxH / 3f), 1.dp.toPx())
                            }

                            drawRect(
                                color = if (isActive) FlowWhite else FlowWhite.copy(alpha = 0.58f),
                                topLeft = Offset(pxRect.left, pxRect.top),
                                size = Size(boxW, boxH),
                                style = Stroke(
                                    width = if (isActive) 2.2.dp.toPx() else 1.6.dp.toPx(),
                                    pathEffect = if (isActive) null else PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                                )
                            )

                            val dotRadius = if (isActive) 7.dp.toPx() else 4.5.dp.toPx()
                            val corners = listOf(
                                Offset(pxRect.left, pxRect.top),
                                Offset(pxRect.right, pxRect.top),
                                Offset(pxRect.left, pxRect.bottom),
                                Offset(pxRect.right, pxRect.bottom)
                            )
                            corners.forEach { pt ->
                                drawCircle(FlowBlack, dotRadius + 2.dp.toPx(), pt)
                                drawCircle(
                                    if (isActive) FlowWhite else FlowWhite.copy(alpha = 0.65f),
                                    dotRadius,
                                    pt
                                )
                            }
                        }

                        // Draw inactive box underneath active box so active handles sit on top
                        if (isDualMode) {
                            if (activeCam == ActiveCamSlot.CAM_1) {
                                drawCropBox(cam2Px, isActive = false)
                                drawCropBox(cam1Px, isActive = true)
                            } else {
                                drawCropBox(cam1Px, isActive = false)
                                drawCropBox(cam2Px, isActive = true)
                            }
                        } else {
                            drawCropBox(cam1Px, isActive = true)
                        }
                    }

                    // Floating Cam 1 & Cam 2 Badges directly on the crop boxes in 2 Face-Cams Mode
                    if (isDualMode) {
                        val density = LocalDensity.current
                        val badgeMarginPx = with(density) { 6.dp.toPx() }
                        val maxBadgeW = with(density) { 64.dp.toPx() }
                        val maxBadgeH = with(density) { 26.dp.toPx() }

                        CamBoxFloatingBadge(
                            label = stringResource(R.string.label_cam_1),
                            isActive = activeCam == ActiveCamSlot.CAM_1,
                            offsetX = (draftCam1Rect.xmin * containerWidthPx + badgeMarginPx)
                                .coerceIn(4f, (containerWidthPx - maxBadgeW).coerceAtLeast(4f))
                                .roundToInt(),
                            offsetY = (draftCam1Rect.ymin * containerHeightPx + badgeMarginPx)
                                .coerceIn(4f, (containerHeightPx - maxBadgeH).coerceAtLeast(4f))
                                .roundToInt(),
                            onClick = { onSelectActiveCam(ActiveCamSlot.CAM_1) },
                            tag = "canvas_badge_cam_1"
                        )

                        CamBoxFloatingBadge(
                            label = stringResource(R.string.label_cam_2),
                            isActive = activeCam == ActiveCamSlot.CAM_2,
                            offsetX = (draftCam2Rect.xmin * containerWidthPx + badgeMarginPx)
                                .coerceIn(4f, (containerWidthPx - maxBadgeW).coerceAtLeast(4f))
                                .roundToInt(),
                            offsetY = (draftCam2Rect.ymin * containerHeightPx + badgeMarginPx)
                                .coerceIn(4f, (containerHeightPx - maxBadgeH).coerceAtLeast(4f))
                                .roundToInt(),
                            onClick = { onSelectActiveCam(ActiveCamSlot.CAM_2) },
                            tag = "canvas_badge_cam_2"
                        )
                    }
                }
            }

            // Dual Face-Cam Quick Action Row: Active Cam Selector (Cam 1 / Cam 2), Layout, Swap Cams
            if (isDualMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SegmentedGlassPill(
                        firstLabel = stringResource(R.string.label_cam_1),
                        secondLabel = stringResource(R.string.label_cam_2),
                        firstSelected = activeCam == ActiveCamSlot.CAM_1,
                        onSelectFirst = { onSelectActiveCam(ActiveCamSlot.CAM_1) },
                        onSelectSecond = { onSelectActiveCam(ActiveCamSlot.CAM_2) },
                        firstTag = "select_cam_1_button",
                        secondTag = "select_cam_2_button"
                    )

                    val isStacked = dualCamLayout == DualCamLayout.STACKED
                    Surface(
                        onClick = {
                            onSelectDualLayout(
                                if (isStacked) DualCamLayout.SIDE_BY_SIDE else DualCamLayout.STACKED
                            )
                        },
                        shape = CircleShape,
                        color = FlowGlassFill,
                        border = BorderStroke(1.dp, FlowGlassBorder),
                        modifier = Modifier.testTag("pin_dual_layout_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isStacked) Icons.Outlined.ViewAgenda else Icons.Outlined.ViewColumn,
                                contentDescription = null,
                                tint = FlowWhite,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(
                                    if (isStacked) R.string.layout_stacked else R.string.layout_side_by_side
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = FlowWhite
                            )
                        }
                    }

                    Surface(
                        onClick = onSwapDualCams,
                        shape = CircleShape,
                        color = FlowGlassFill,
                        border = BorderStroke(1.dp, FlowGlassBorder),
                        modifier = Modifier.testTag("pin_swap_cams_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isStacked) Icons.Outlined.SwapVert else Icons.Outlined.SwapHoriz,
                                contentDescription = null,
                                tint = FlowWhite,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_swap_cams),
                                style = MaterialTheme.typography.labelMedium,
                                color = FlowWhite
                            )
                        }
                    }
                }
            }

            // Independent Cam Zoom Slider with Aspect Lock Badge
            if (isDualMode) {
                val activeSlot = activeCam
                val activeCamName = stringResource(
                    if (activeSlot == ActiveCamSlot.CAM_1) R.string.label_cam_1 else R.string.label_cam_2
                )
                val currentCamZoom = activeRect.computeZoomLevel(targetSlotAspect, safeAspect)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = FlowGlassFill,
                    border = BorderStroke(1.dp, FlowGlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                Text(
                                    text = stringResource(R.string.label_cam_zoom_format, activeCamName),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FlowWhite
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = FlowWhite.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, FlowGlassBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CropFree,
                                            contentDescription = null,
                                            tint = FlowTextSecondary,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.badge_aspect_locked),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FlowTextSecondary
                                        )
                                    }
                                }
                            }
                            Text(
                                text = String.format("%.2f×", currentCamZoom),
                                style = MaterialTheme.typography.labelSmall,
                                color = FlowWhite
                            )
                        }

                        Slider(
                            value = currentCamZoom,
                            onValueChange = { z -> onDraftZoomChange(activeSlot, z) },
                            valueRange = NormalizedRect.MIN_CAM_ZOOM..NormalizedRect.MAX_CAM_ZOOM,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("active_cam_zoom_slider"),
                            colors = SliderDefaults.colors(
                                thumbColor = FlowWhite,
                                activeTrackColor = FlowWhite,
                                inactiveTrackColor = FlowSurfaceHigh
                            )
                        )
                    }
                }
            }

            // Normalized Coordinates Readout Pill
            Surface(
                color = FlowGlassFill,
                shape = CircleShape,
                border = BorderStroke(1.dp, FlowGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val labelPrefix = if (isDualMode) {
                        if (activeCam == ActiveCamSlot.CAM_1) "CAM 1" else "CAM 2"
                    } else {
                        "NORMALIZED"
                    }
                    Text(
                        text = "$labelPrefix [ymin, xmin, ymax, xmax]",
                        style = MaterialTheme.typography.labelSmall,
                        color = FlowTextSecondary
                    )
                    Text(
                        text = String.format(
                            "[%.2f, %.2f, %.2f, %.2f]",
                            activeRect.ymin,
                            activeRect.xmin,
                            activeRect.ymax,
                            activeRect.xmax
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = FlowWhite
                    )
                }
            }

            // Quick Corner Presets (Applies to Active Cam)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.pin_cam_presets_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = FlowTextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        CamCornerPreset.TOP_LEFT to stringResource(R.string.preset_top_left),
                        CamCornerPreset.TOP_RIGHT to stringResource(R.string.preset_top_right),
                        CamCornerPreset.BOTTOM_LEFT to stringResource(R.string.preset_bottom_left),
                        CamCornerPreset.BOTTOM_RIGHT to stringResource(R.string.preset_bottom_right),
                        CamCornerPreset.CENTER to stringResource(R.string.preset_center)
                    )
                    presets.forEach { (preset, label) ->
                        val presetRect = NormalizedRect.forPreset(preset)
                        val isSelected =
                            abs(activeRect.centerX - presetRect.centerX) < 0.06f &&
                                abs(activeRect.centerY - presetRect.centerY) < 0.06f

                        Surface(
                            onClick = { onApplyPreset(preset) },
                            shape = CircleShape,
                            color = if (isSelected) FlowWhite else FlowGlassFill,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) FlowWhite else FlowGlassBorder
                            ),
                            modifier = Modifier.testTag("preset_${preset.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) FlowBlack else FlowWhite,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // AI Detected Candidates (Tap assigns to active Cam 1 or Cam 2)
            if (aiCandidates.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.pin_cam_ai_candidates_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = FlowTextSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        aiCandidates.forEach { candidate ->
                            val isSelected = candidate.id == selectedCandidateId
                            Surface(
                                onClick = { onSelectAiCandidate(candidate) },
                                shape = CircleShape,
                                color = if (isSelected) FlowWhite.copy(alpha = 0.16f) else FlowGlassFill,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) FlowGlassBorderStrong else FlowGlassBorder
                                ),
                                modifier = Modifier.testTag("ai_candidate_${candidate.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (candidate.isPrimaryStreamerCam) {
                                            Icons.Outlined.AutoAwesome
                                        } else {
                                            Icons.Outlined.Check
                                        },
                                        contentDescription = null,
                                        tint = FlowWhite,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${candidate.label} (${(candidate.confidence * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = FlowWhite
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Footer Pill Actions: Cancel & Lock Cam(s)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowGlassPillButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pin_cam_cancel_button"),
                    minHeight = 52.dp
                )

                FlowGlassPillButton(
                    text = stringResource(
                        if (isDualMode) R.string.action_lock_cams else R.string.action_lock_cam
                    ),
                    icon = Icons.Outlined.Lock,
                    onClick = onLockCam,
                    emphasized = true,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("lock_cam_button"),
                    minHeight = 52.dp
                )
            }
        }
    }
}

@Composable
private fun CamBoxFloatingBadge(
    label: String,
    isActive: Boolean,
    offsetX: Int,
    offsetY: Int,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isActive) FlowWhite else FlowGlassFillStrong,
        border = BorderStroke(1.dp, if (isActive) FlowWhite else FlowGlassBorder),
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) FlowBlack else FlowWhite,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SegmentedGlassPill(
    firstLabel: String,
    secondLabel: String,
    firstSelected: Boolean,
    onSelectFirst: () -> Unit,
    onSelectSecond: () -> Unit,
    firstTag: String,
    secondTag: String
) {
    Surface(
        shape = CircleShape,
        color = FlowGlassFill,
        border = BorderStroke(1.dp, FlowGlassBorder)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onSelectFirst,
                shape = CircleShape,
                color = if (firstSelected) FlowWhite else Color.Transparent,
                modifier = Modifier.testTag(firstTag)
            ) {
                Text(
                    text = firstLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (firstSelected) FlowBlack else FlowTextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            Surface(
                onClick = onSelectSecond,
                shape = CircleShape,
                color = if (!firstSelected) FlowWhite else Color.Transparent,
                modifier = Modifier.testTag(secondTag)
            ) {
                Text(
                    text = secondLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (!firstSelected) FlowBlack else FlowTextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}
