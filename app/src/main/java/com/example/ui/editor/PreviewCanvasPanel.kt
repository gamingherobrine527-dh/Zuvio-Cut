package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Rect as AndroidRect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import android.graphics.RectF
import com.example.R
import com.example.engine.FrameCompositor
import com.example.engine.Text3DPerspectiveRenderer
import com.example.model.ClipMaskConfig
import com.example.model.ClipMaskShape
import com.example.model.ClipTransform
import com.example.model.MediaSourceType
import com.example.model.ProjectTimeline
import com.example.model.Text3DPerspectiveConfig
import com.example.model.TimelineClip
import com.example.model.TrackType
import com.example.model.VideoSvgElementConfig
import com.example.ui.dashboard.formatTimecode
import com.example.ui.theme.BrandSakuraLight
import com.example.ui.theme.BrandSkyLight
import com.example.ui.theme.TimecodeTextStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val CENTER_SNAP_THRESHOLD = 0.032f

@Composable
fun PreviewCanvasPanel(
    timeline: ProjectTimeline,
    compositor: FrameCompositor,
    playheadMs: Long,
    renderTick: Int,
    isPlaying: Boolean,
    isFullscreen: Boolean,
    isBeforeAfterEnabled: Boolean,
    beforeAfterSplit: Float,
    selectedClip: TimelineClip? = null,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleBeforeAfter: () -> Unit,
    onSplitChange: (Float) -> Unit,
    onSelectClip: ((String?) -> Unit)? = null,
    onTransformSelectedClip: (((ClipTransform) -> ClipTransform) -> Unit)? = null,
    onDeleteSelectedClip: (() -> Unit)? = null,
    onQuickEditText: ((String) -> Unit)? = null,
    onOpenFullTextEditor: (() -> Unit)? = null,
    is3DPerspectiveMode: Boolean = false,
    onUpdateTextPerspective3D: (((Text3DPerspectiveConfig) -> Text3DPerspectiveConfig) -> Unit)? = null,
    isMaskEditMode: Boolean = false,
    onUpdateMaskConfig: (((ClipMaskConfig) -> ClipMaskConfig) -> Unit)? = null,
    onUpdateSvgElement: (((VideoSvgElementConfig) -> VideoSvgElementConfig) -> Unit)? = null,
    showLegacyTransportBar: Boolean = true,
    modifier: Modifier = Modifier
) {
    val totalMs = timeline.totalDurationMs.coerceAtLeast(1000L)
    val effectiveRatio = timeline.effectiveAspectRatio()

    var showQuickEditDialog by remember { mutableStateOf(false) }
    var snappedCenterX by remember { mutableStateOf(false) }
    var snappedCenterY by remember { mutableStateOf(false) }
    var isManipulatingOnCanvas by remember { mutableStateOf(false) }
    var liveFramePulse by remember { mutableIntStateOf(0) }

    // Continuous native display-frame sync (Android Compose equivalent of requestAnimationFrame)
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) {
                withFrameNanos {
                    liveFramePulse++
                }
            }
        }
    }

    // Determine if the selected clip is an interactive text/overlay/sticker visible at current playhead
    val selectedTrackType = remember(timeline, selectedClip?.id) {
        selectedClip?.let { clip ->
            timeline.tracks.firstOrNull { track -> track.clips.any { it.id == clip.id } }?.type
        }
    }
    val canShowSelectionBox = !isBeforeAfterEnabled &&
        !isFullscreen &&
        selectedClip != null &&
        playheadMs in selectedClip.startMs..selectedClip.endMs &&
        selectedTrackType != TrackType.AUDIO &&
        selectedClip.sourceType != MediaSourceType.DEVICE_AUDIO &&
        selectedClip.sourceType != MediaSourceType.DEMO_AUDIO &&
        (selectedTrackType == TrackType.TEXT ||
            selectedTrackType == TrackType.OVERLAY ||
            selectedClip.sourceType == MediaSourceType.TEXT_ONLY ||
            selectedClip.sourceType == MediaSourceType.ANIMATED_STICKER ||
            selectedClip.sourceType == MediaSourceType.ANIMATED_FRAME ||
            selectedClip.sourceType == MediaSourceType.MAGNIFIER ||
            selectedClip.sourceType == MediaSourceType.COMPOUND_CLIP ||
            selectedClip.sourceType == MediaSourceType.DRAW_OVERLAY ||
            selectedClip.sourceType == MediaSourceType.SVG_ELEMENT)

    val show3DWarpPins = canShowSelectionBox &&
        is3DPerspectiveMode &&
        selectedClip?.sourceType == MediaSourceType.TEXT_ONLY &&
        onUpdateTextPerspective3D != null

    val showMask8Handles = !isBeforeAfterEnabled &&
        !isFullscreen &&
        selectedClip != null &&
        playheadMs in selectedClip.startMs..selectedClip.endMs &&
        isMaskEditMode &&
        selectedClip.maskShape != ClipMaskShape.NONE &&
        onUpdateMaskConfig != null

    val showSvg8Handles = canShowSelectionBox &&
        !show3DWarpPins &&
        !showMask8Handles &&
        selectedClip?.sourceType == MediaSourceType.SVG_ELEMENT &&
        onUpdateSvgElement != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Real-time composited Canvas frame stage with crisp outer framing
        // Tapping empty margins beside the 9:16 stage immediately deselects the active clip!
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { onSelectClip?.invoke(null) }
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("preview_stage_margins"),
            contentAlignment = Alignment.Center
        ) {
            val availW = maxWidth
            val availH = maxHeight
            val containerRatio = if (availH.value > 0f) availW.value / availH.value else 1f
            val canvasModifier = if (effectiveRatio > containerRatio) {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(effectiveRatio)
            } else {
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(effectiveRatio)
            }

            BoxWithConstraints(
                modifier = canvasModifier
                    .shadow(elevation = 6.dp, shape = RoundedCornerShape(14.dp), clip = false)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0B0D14))
                    .border(
                        width = 1.5.dp,
                        color = if (canShowSelectionBox && isManipulatingOnCanvas) {
                            BrandSkyLight
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                    .pointerInput(isBeforeAfterEnabled, beforeAfterSplit) {
                        if (isBeforeAfterEnabled) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val ratio = (change.position.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                                onSplitChange(ratio)
                            }
                        }
                    }
                    .testTag("preview_canvas")
            ) {
                val density = LocalDensity.current
                val frameWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val frameHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                val selectionBounds = remember(
                    canShowSelectionBox,
                    selectedClip,
                    frameWidthPx,
                    frameHeightPx,
                    playheadMs,
                    renderTick
                ) {
                    if (canShowSelectionBox && selectedClip != null) {
                        compositor.measureClipCanvasBounds(selectedClip, frameWidthPx, frameHeightPx, playheadMs)
                    } else null
                }

                // Latest references for responsive pointer handlers
                val latestSelectedClip by rememberUpdatedState(selectedClip)
                val latestBounds by rememberUpdatedState(selectionBounds)
                val latestTransformCallback by rememberUpdatedState(onTransformSelectedClip)
                val latestSelectCallback by rememberUpdatedState(onSelectClip)
                val latestTimeline by rememberUpdatedState(timeline)
                val latestPlayhead by rememberUpdatedState(playheadMs)
                val latestPerspectiveCallback by rememberUpdatedState(onUpdateTextPerspective3D)
                val latestMaskCallback by rememberUpdatedState(onUpdateMaskConfig)
                val latestSvgCallback by rememberUpdatedState(onUpdateSvgElement)

                // Reusable adaptive 720p proxy render buffer during active playback (full native res when paused)
                val proxyHolder = remember {
                    object {
                        var bitmap: Bitmap? = null
                        var canvas: AndroidCanvas? = null
                        val blitPaint = AndroidPaint(AndroidPaint.FILTER_BITMAP_FLAG)
                        val dstRect = AndroidRect()
                    }
                }
                DisposableEffect(Unit) {
                    onDispose {
                        proxyHolder.bitmap?.recycle()
                        proxyHolder.bitmap = null
                        proxyHolder.canvas = null
                    }
                }

                // 1. Live Compositor Render Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(isBeforeAfterEnabled, isFullscreen, frameWidthPx, frameHeightPx) {
                            if (isBeforeAfterEnabled || isFullscreen) return@pointerInput

                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                val downPos = firstDown.position
                                val bounds = latestBounds
                                val clip = latestSelectedClip

                                // Check if user touched inside the selected clip's rotated bounding box
                                val hitSelected = if (bounds != null && clip != null) {
                                    isPointInsideRotatedBounds(downPos, bounds, padPx = with(density) { 18.dp.toPx() })
                                } else false

                                var rawOffsetX = clip?.transform?.offsetX ?: 0f
                                var rawOffsetY = clip?.transform?.offsetY ?: 0f
                                var totalDragDist = 0f
                                var didTransform = false

                                if (hitSelected && clip != null && latestTransformCallback != null) {
                                    isManipulatingOnCanvas = true
                                }

                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    val pan = event.calculatePan()
                                    val zoom = event.calculateZoom()
                                    val rot = event.calculateRotation()
                                    totalDragDist += hypot(pan.x, pan.y)

                                    val activeCallback = latestTransformCallback
                                    if (activeCallback != null && (hitSelected || pressedCount >= 2) && latestSelectedClip != null) {
                                        if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                                            didTransform = true
                                            isManipulatingOnCanvas = true
                                            rawOffsetX = (rawOffsetX + pan.x / frameWidthPx).coerceIn(-0.48f, 0.48f)
                                            rawOffsetY = (rawOffsetY + pan.y / frameHeightPx).coerceIn(-0.48f, 0.48f)

                                            val snapX = abs(rawOffsetX) <= CENTER_SNAP_THRESHOLD
                                            val snapY = abs(rawOffsetY) <= CENTER_SNAP_THRESHOLD
                                            snappedCenterX = snapX
                                            snappedCenterY = snapY

                                            val finalX = if (snapX) 0f else rawOffsetX
                                            val finalY = if (snapY) 0f else rawOffsetY

                                            activeCallback { t ->
                                                val nextScale = (t.scale * zoom).coerceIn(0.25f, 2.8f)
                                                val nextRot = normalizeAngle(t.rotationDeg + rot)
                                                t.copy(
                                                    offsetX = finalX,
                                                    offsetY = finalY,
                                                    scale = nextScale,
                                                    rotationDeg = nextRot
                                                )
                                            }
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })

                                isManipulatingOnCanvas = false
                                snappedCenterX = false
                                snappedCenterY = false

                                // Quick tap on canvas: select tapped text/overlay layer, or deselect if tapping empty background!
                                if (!didTransform && totalDragDist < 12f) {
                                    val hitLayer = findTopmostLayerAtPoint(
                                        point = downPos,
                                        timeline = latestTimeline,
                                        compositor = compositor,
                                        width = frameWidthPx,
                                        height = frameHeightPx,
                                        playheadMs = latestPlayhead
                                    )
                                    if (hitLayer != null) {
                                        if (hitLayer.id != latestSelectedClip?.id) {
                                            latestSelectCallback?.invoke(hitLayer.id)
                                        }
                                    } else {
                                        latestSelectCallback?.invoke(null)
                                    }
                                }
                            }
                        }
                ) {
                    @Suppress("UNUSED_VARIABLE")
                    val tick = renderTick + liveFramePulse
                    val drawPlayheadMs = compositor.playbackClock.currentTimeMs(playheadMs)
                    drawIntoCanvas { canvas ->
                        val nativeCanvas = canvas.nativeCanvas
                        val canvasW = size.width.roundToInt().coerceAtLeast(1)
                        val canvasH = size.height.roundToInt().coerceAtLeast(1)
                        val shortEdge = minOf(canvasW, canvasH)
                        val useAdaptiveProxy = isPlaying && shortEdge > 480

                        if (useAdaptiveProxy) {
                            // Cap live playback render buffer at adaptive <=720p proxy for smooth 1.0x playback
                            val capShort = 540f
                            val scale = (capShort / shortEdge.toFloat()).coerceIn(0.35f, 1.0f)
                            val proxyW = (canvasW * scale).roundToInt().coerceIn(160, 720)
                            val proxyH = (canvasH * scale).roundToInt().coerceIn(160, 960)
                            val cur = proxyHolder.bitmap
                            if (cur == null || cur.isRecycled || cur.width != proxyW || cur.height != proxyH) {
                                cur?.recycle()
                                val fresh = Bitmap.createBitmap(proxyW, proxyH, Bitmap.Config.ARGB_8888)
                                proxyHolder.bitmap = fresh
                                proxyHolder.canvas = AndroidCanvas(fresh)
                            }
                            val pBmp = proxyHolder.bitmap
                            val pCanvas = proxyHolder.canvas
                            if (pBmp != null && pCanvas != null) {
                                compositor.renderFrame(
                                    canvas = pCanvas,
                                    width = proxyW.toFloat(),
                                    height = proxyH.toFloat(),
                                    timeline = timeline,
                                    playheadMs = drawPlayheadMs,
                                    beforeAfterSplitRatio = if (isBeforeAfterEnabled) beforeAfterSplit else null,
                                    isPlaying = true,
                                    isExport = false
                                )
                                proxyHolder.dstRect.set(0, 0, canvasW, canvasH)
                                nativeCanvas.drawBitmap(pBmp, null, proxyHolder.dstRect, proxyHolder.blitPaint)
                            }
                        } else {
                            // Full native resolution when paused / scrubbing / editing
                            compositor.renderFrame(
                                canvas = nativeCanvas,
                                width = size.width,
                                height = size.height,
                                timeline = timeline,
                                playheadMs = drawPlayheadMs,
                                beforeAfterSplitRatio = if (isBeforeAfterEnabled) beforeAfterSplit else null,
                                isPlaying = isPlaying,
                                isExport = false
                            )
                        }
                    }

                    // 2. Magnetic Center Snap Guide Lines (Sky Blue)
                    if (isManipulatingOnCanvas) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        if (snappedCenterX) {
                            drawLine(
                                color = BrandSkyLight,
                                start = Offset(size.width * 0.5f, 0f),
                                end = Offset(size.width * 0.5f, size.height),
                                strokeWidth = 2.dp.toPx(),
                                pathEffect = dash
                            )
                        }
                        if (snappedCenterY) {
                            drawLine(
                                color = BrandSkyLight,
                                start = Offset(0f, size.height * 0.5f),
                                end = Offset(size.width, size.height * 0.5f),
                                strokeWidth = 2.dp.toPx(),
                                pathEffect = dash
                            )
                        }
                    }

                    // 3. Selection Bounding Box OR 4-Corner 3D Perspective Warp Wireframe Quad OR Purple Mask 8-Handle Outline
                    if (showMask8Handles && selectedClip != null) {
                        val mc = selectedClip.maskConfig
                        val t = selectedClip.transform
                        val clipCx = size.width * (0.5f + t.offsetX)
                        val clipCy = size.height * (0.5f + t.offsetY)
                        val localDx = size.width * (mc.centerX - 0.5f) * t.scale
                        val localDy = size.height * (mc.centerY - 0.5f) * t.scale
                        val tRad = Math.toRadians(t.rotationDeg.toDouble())
                        val mCx = clipCx + (localDx * cos(tRad) - localDy * sin(tRad)).toFloat()
                        val mCy = clipCy + (localDx * sin(tRad) + localDy * cos(tRad)).toFloat()
                        val mHw = (size.width * mc.widthFraction * 0.5f * t.scale).coerceAtLeast(18f)
                        val mHh = (size.height * mc.heightFraction * 0.5f * t.scale).coerceAtLeast(18f)
                        val totalRot = t.rotationDeg + mc.rotationDeg
                        rotate(degrees = totalRot, pivot = Offset(mCx, mCy)) {
                            val topLeft = Offset(mCx - mHw, mCy - mHh)
                            val boxSize = androidx.compose.ui.geometry.Size(mHw * 2f, mHh * 2f)
                            drawRect(
                                color = Color.Black.copy(alpha = 0.40f),
                                topLeft = topLeft,
                                size = boxSize,
                                style = Stroke(width = 3.2.dp.toPx())
                            )
                            drawRect(
                                color = Color(0xFF8B5CF6),
                                topLeft = topLeft,
                                size = boxSize,
                                style = Stroke(
                                    width = 1.9.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                                )
                            )
                        }
                    } else if (selectionBounds != null) {
                        if (show3DWarpPins && selectedClip != null) {
                            val pCfg = selectedClip.textConfig?.perspective3d ?: Text3DPerspectiveConfig()
                            val box = RectF(
                                selectionBounds.centerX - selectionBounds.halfWidth,
                                selectionBounds.centerY - selectionBounds.halfHeight,
                                selectionBounds.centerX + selectionBounds.halfWidth,
                                selectionBounds.centerY + selectionBounds.halfHeight
                            )
                            val quad = Text3DPerspectiveRenderer.computeProjectedQuad(box, pCfg)
                            val quadPath = androidx.compose.ui.graphics.Path().apply {
                                moveTo(quad.tl.x, quad.tl.y)
                                lineTo(quad.tr.x, quad.tr.y)
                                lineTo(quad.br.x, quad.br.y)
                                lineTo(quad.bl.x, quad.bl.y)
                                close()
                            }
                            drawPath(
                                path = quadPath,
                                color = Color.Black.copy(alpha = 0.45f),
                                style = Stroke(width = 3.5.dp.toPx())
                            )
                            drawPath(
                                path = quadPath,
                                color = Color(0xFF38BDF8),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            // Center perspective crosshairs
                            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                            drawLine(
                                color = Color(0xFF38BDF8).copy(alpha = 0.55f),
                                start = Offset((quad.tl.x + quad.tr.x) * 0.5f, (quad.tl.y + quad.tr.y) * 0.5f),
                                end = Offset((quad.bl.x + quad.br.x) * 0.5f, (quad.bl.y + quad.br.y) * 0.5f),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = dash
                            )
                            drawLine(
                                color = Color(0xFF38BDF8).copy(alpha = 0.55f),
                                start = Offset((quad.tl.x + quad.bl.x) * 0.5f, (quad.tl.y + quad.bl.y) * 0.5f),
                                end = Offset((quad.tr.x + quad.br.x) * 0.5f, (quad.tr.y + quad.br.y) * 0.5f),
                                strokeWidth = 1.2.dp.toPx(),
                                pathEffect = dash
                            )
                            // Two-Wall Corner Fold vertical Center Hinge Line
                            if (pCfg.cornerFoldEnabled) {
                                val h = pCfg.cornerFoldHinge.coerceIn(0.12f, 0.88f)
                                val topHinge = Offset(
                                    quad.tl.x + (quad.tr.x - quad.tl.x) * h,
                                    quad.tl.y + (quad.tr.y - quad.tl.y) * h
                                )
                                val botHinge = Offset(
                                    quad.bl.x + (quad.br.x - quad.bl.x) * h,
                                    quad.bl.y + (quad.br.y - quad.bl.y) * h
                                )
                                drawLine(
                                    color = Color(0xFFF59E0B),
                                    start = topHinge,
                                    end = botHinge,
                                    strokeWidth = 2.6.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f), 0f)
                                )
                            }
                        } else {
                            val strokePx = 1.8.dp.toPx()
                            val boxAccent = if (showSvg8Handles) Color(0xFF8B5CF6) else BrandSkyLight
                            rotate(
                                degrees = selectionBounds.rotationDeg,
                                pivot = Offset(selectionBounds.centerX, selectionBounds.centerY)
                            ) {
                                val topLeft = Offset(
                                    selectionBounds.centerX - selectionBounds.halfWidth,
                                    selectionBounds.centerY - selectionBounds.halfHeight
                                )
                                val boxSize = androidx.compose.ui.geometry.Size(
                                    selectionBounds.halfWidth * 2f,
                                    selectionBounds.halfHeight * 2f
                                )
                                // Subtle outer contrast halo so border pops on both light and dark video frames
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.35f),
                                    topLeft = topLeft,
                                    size = boxSize,
                                    style = Stroke(width = strokePx + 1.5.dp.toPx())
                                )
                                drawRect(
                                    color = boxAccent,
                                    topLeft = topLeft,
                                    size = boxSize,
                                    style = Stroke(width = strokePx)
                                )
                            }
                        }
                    }
                }

                // 4. Interactive Handles: Mask 8-Handle Box, SVG Element 8-Handle Box, 3D Warp Pins, OR Standard Box Handles
                if (showMask8Handles && selectedClip != null) {
                    val mc = selectedClip.maskConfig
                    val t = selectedClip.transform
                    val clipCx = frameWidthPx * (0.5f + t.offsetX)
                    val clipCy = frameHeightPx * (0.5f + t.offsetY)
                    val localDx = frameWidthPx * (mc.centerX - 0.5f) * t.scale
                    val localDy = frameHeightPx * (mc.centerY - 0.5f) * t.scale
                    val tRad = Math.toRadians(t.rotationDeg.toDouble())
                    val mCx = clipCx + (localDx * cos(tRad) - localDy * sin(tRad)).toFloat()
                    val mCy = clipCy + (localDx * sin(tRad) + localDy * cos(tRad)).toFloat()
                    val mHw = (frameWidthPx * mc.widthFraction * 0.5f * t.scale).coerceAtLeast(18f)
                    val mHh = (frameHeightPx * mc.heightFraction * 0.5f * t.scale).coerceAtLeast(18f)
                    val totalRot = t.rotationDeg + mc.rotationDeg
                    val safeScale = t.scale.coerceAtLeast(0.1f)

                    EightHandleBoundingBoxOverlay(
                        centerX = mCx,
                        centerY = mCy,
                        halfWidth = mHw,
                        halfHeight = mHh,
                        rotationDeg = totalRot,
                        frameWidthPx = frameWidthPx,
                        frameHeightPx = frameHeightPx,
                        enableBodyMove = true,
                        onBodyDrag = { dragDelta ->
                            val rRad = Math.toRadians(-t.rotationDeg.toDouble())
                            val ldx = (dragDelta.x * cos(rRad) - dragDelta.y * sin(rRad)).toFloat()
                            val ldy = (dragDelta.x * sin(rRad) + dragDelta.y * cos(rRad)).toFloat()
                            latestMaskCallback?.invoke { cur ->
                                cur.copy(
                                    centerX = (cur.centerX + ldx / (frameWidthPx * safeScale)).coerceIn(0.05f, 0.95f),
                                    centerY = (cur.centerY + ldy / (frameHeightPx * safeScale)).coerceIn(0.05f, 0.95f)
                                )
                            }
                        },
                        onCornerDrag = { sx, sy, delta ->
                            val rRad = Math.toRadians(-totalRot.toDouble())
                            val dLocalX = (delta.x * cos(rRad) - delta.y * sin(rRad)).toFloat()
                            val dLocalY = (delta.x * sin(rRad) + delta.y * cos(rRad)).toFloat()
                            val dw = (dLocalX * sx * 2f) / (frameWidthPx * safeScale)
                            val dh = (dLocalY * sy * 2f) / (frameHeightPx * safeScale)
                            latestMaskCallback?.invoke { cur ->
                                val deltaRatio = if (abs(dw) >= abs(dh)) dw / cur.widthFraction.coerceAtLeast(0.08f) else dh / cur.heightFraction.coerceAtLeast(0.08f)
                                val factor = (1f + deltaRatio).coerceIn(0.75f, 1.35f)
                                val nextW = (cur.widthFraction * factor).coerceIn(0.08f, 1.8f)
                                val nextH = (cur.heightFraction * factor).coerceIn(0.08f, 1.8f)
                                cur.copy(widthFraction = nextW, heightFraction = nextH)
                            }
                        },
                        onSideDrag = { sx, sy, isHorizontal, delta ->
                            val rRad = Math.toRadians(-totalRot.toDouble())
                            val dLocalX = (delta.x * cos(rRad) - delta.y * sin(rRad)).toFloat()
                            val dLocalY = (delta.x * sin(rRad) + delta.y * cos(rRad)).toFloat()
                            latestMaskCallback?.invoke { cur ->
                                if (isHorizontal) {
                                    val dw = (dLocalX * sx * 2f) / (frameWidthPx * safeScale)
                                    cur.copy(widthFraction = (cur.widthFraction + dw).coerceIn(0.08f, 1.8f))
                                } else {
                                    val dh = (dLocalY * sy * 2f) / (frameHeightPx * safeScale)
                                    cur.copy(heightFraction = (cur.heightFraction + dh).coerceIn(0.08f, 1.8f))
                                }
                            }
                        },
                        onRotateDrag = { pointerX, pointerY ->
                            val angle = atan2(pointerY - mCy, pointerX - mCx) * (180f / PI.toFloat()) - 90f
                            val snapped = if (abs(angle % 45f) < 4f) (angle / 45f).roundToInt() * 45f else angle
                            latestMaskCallback?.invoke { cur -> cur.copy(rotationDeg = normalizeAngle(snapped - t.rotationDeg)) }
                        },
                        onManipulatingChange = { isManipulatingOnCanvas = it },
                        testTagPrefix = "mask_handle"
                    )
                } else if (selectionBounds != null && selectedClip != null && showSvg8Handles) {
                    val safeScale = selectedClip.transform.scale.coerceAtLeast(0.1f)
                    val svgRot = selectionBounds.rotationDeg
                    EightHandleBoundingBoxOverlay(
                        centerX = selectionBounds.centerX,
                        centerY = selectionBounds.centerY,
                        halfWidth = selectionBounds.halfWidth,
                        halfHeight = selectionBounds.halfHeight,
                        rotationDeg = svgRot,
                        frameWidthPx = frameWidthPx,
                        frameHeightPx = frameHeightPx,
                        enableBodyMove = false,
                        onBodyDrag = {},
                        onCornerDrag = { sx, sy, delta ->
                            val rRad = Math.toRadians(-svgRot.toDouble())
                            val dLocalX = (delta.x * cos(rRad) - delta.y * sin(rRad)).toFloat()
                            val dLocalY = (delta.x * sin(rRad) + delta.y * cos(rRad)).toFloat()
                            val dw = (dLocalX * sx * 2f) / (frameWidthPx * safeScale)
                            val dh = (dLocalY * sy * 2f) / (frameHeightPx * safeScale)
                            latestSvgCallback?.invoke { cur ->
                                val ratio = if (abs(dw) >= abs(dh)) dw / cur.widthFraction.coerceAtLeast(0.08f) else dh / cur.heightFraction.coerceAtLeast(0.08f)
                                val factor = (1f + ratio).coerceIn(0.75f, 1.35f)
                                cur.copy(
                                    widthFraction = (cur.widthFraction * factor).coerceIn(0.08f, 1.5f),
                                    heightFraction = (cur.heightFraction * factor).coerceIn(0.08f, 1.5f)
                                )
                            }
                        },
                        onSideDrag = { sx, sy, isHorizontal, delta ->
                            val rRad = Math.toRadians(-svgRot.toDouble())
                            val dLocalX = (delta.x * cos(rRad) - delta.y * sin(rRad)).toFloat()
                            val dLocalY = (delta.x * sin(rRad) + delta.y * cos(rRad)).toFloat()
                            latestSvgCallback?.invoke { cur ->
                                if (isHorizontal) {
                                    val dw = (dLocalX * sx * 2f) / (frameWidthPx * safeScale)
                                    cur.copy(widthFraction = (cur.widthFraction + dw).coerceIn(0.08f, 1.5f))
                                } else {
                                    val dh = (dLocalY * sy * 2f) / (frameHeightPx * safeScale)
                                    cur.copy(heightFraction = (cur.heightFraction + dh).coerceIn(0.06f, 1.5f))
                                }
                            }
                        },
                        onRotateDrag = { pointerX, pointerY ->
                            val angle = atan2(pointerY - selectionBounds.centerY, pointerX - selectionBounds.centerX) * (180f / PI.toFloat()) - 90f
                            val snapped = if (abs(angle % 45f) < 4f) (angle / 45f).roundToInt() * 45f else angle
                            latestTransformCallback?.invoke { it.copy(rotationDeg = normalizeAngle(snapped)) }
                        },
                        onManipulatingChange = { isManipulatingOnCanvas = it },
                        testTagPrefix = "svg_handle",
                        onDeleteClick = { onDeleteSelectedClip?.invoke() }
                    )
                } else if (selectionBounds != null && selectedClip != null && show3DWarpPins) {
                    val pCfg = selectedClip.textConfig?.perspective3d ?: Text3DPerspectiveConfig()
                    val boxW = (selectionBounds.halfWidth * 2f).coerceAtLeast(36f)
                    val boxH = (selectionBounds.halfHeight * 2f).coerceAtLeast(24f)
                    val box = RectF(
                        selectionBounds.centerX - selectionBounds.halfWidth,
                        selectionBounds.centerY - selectionBounds.halfHeight,
                        selectionBounds.centerX + selectionBounds.halfWidth,
                        selectionBounds.centerY + selectionBounds.halfHeight
                    )
                    val quad = Text3DPerspectiveRenderer.computeProjectedQuad(box, pCfg)
                    val pinSizeDp = 26.dp
                    val pinHalfPx = with(density) { (pinSizeDp / 2).toPx() }

                    @Composable
                    fun PerspectiveCornerPin(
                        label: String,
                        ptX: Float,
                        ptY: Float,
                        testTag: String,
                        onDeltaNorm: (Float, Float) -> Unit
                    ) {
                        val clampedX = ptX.coerceIn(12f, frameWidthPx - 12f)
                        val clampedY = ptY.coerceIn(12f, frameHeightPx - 12f)
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (clampedX - pinHalfPx).roundToInt(),
                                        (clampedY - pinHalfPx).roundToInt()
                                    )
                                }
                                .size(pinSizeDp)
                                .shadow(4.dp, CircleShape)
                                .clip(CircleShape)
                                .background(Color(0xFF0EA5E9))
                                .border(2.dp, Color.White, CircleShape)
                                .pointerInput(selectedClip.id, label, boxW, boxH) {
                                    detectDragGestures(
                                        onDragStart = { isManipulatingOnCanvas = true },
                                        onDragEnd = { isManipulatingOnCanvas = false },
                                        onDragCancel = { isManipulatingOnCanvas = false }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        onDeltaNorm(dragAmount.x / boxW, dragAmount.y / boxH)
                                    }
                                }
                                .testTag(testTag),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = androidx.compose.ui.unit.TextUnit(8.5f, androidx.compose.ui.unit.TextUnitType.Sp)),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }

                    PerspectiveCornerPin("TL", quad.tl.x, quad.tl.y, "warp_pin_tl") { dx, dy ->
                        latestPerspectiveCallback?.invoke {
                            it.copy(
                                enabled = true,
                                customPinMode = true,
                                pinTlX = (it.pinTlX + dx).coerceIn(-0.65f, 0.65f),
                                pinTlY = (it.pinTlY + dy).coerceIn(-0.65f, 0.65f)
                            )
                        }
                    }
                    PerspectiveCornerPin("TR", quad.tr.x, quad.tr.y, "warp_pin_tr") { dx, dy ->
                        latestPerspectiveCallback?.invoke {
                            it.copy(
                                enabled = true,
                                customPinMode = true,
                                pinTrX = (it.pinTrX + dx).coerceIn(-0.65f, 0.65f),
                                pinTrY = (it.pinTrY + dy).coerceIn(-0.65f, 0.65f)
                            )
                        }
                    }
                    PerspectiveCornerPin("BL", quad.bl.x, quad.bl.y, "warp_pin_bl") { dx, dy ->
                        latestPerspectiveCallback?.invoke {
                            it.copy(
                                enabled = true,
                                customPinMode = true,
                                pinBlX = (it.pinBlX + dx).coerceIn(-0.65f, 0.65f),
                                pinBlY = (it.pinBlY + dy).coerceIn(-0.65f, 0.65f)
                            )
                        }
                    }
                    PerspectiveCornerPin("BR", quad.br.x, quad.br.y, "warp_pin_br") { dx, dy ->
                        latestPerspectiveCallback?.invoke {
                            it.copy(
                                enabled = true,
                                customPinMode = true,
                                pinBrX = (it.pinBrX + dx).coerceIn(-0.65f, 0.65f),
                                pinBrY = (it.pinBrY + dy).coerceIn(-0.65f, 0.65f)
                            )
                        }
                    }

                    // Draggable Two-Wall Corner Fold Hinge Handle on Canvas
                    if (pCfg.cornerFoldEnabled) {
                        val h = pCfg.cornerFoldHinge.coerceIn(0.12f, 0.88f)
                        val midTopX = quad.tl.x + (quad.tr.x - quad.tl.x) * h
                        val midTopY = quad.tl.y + (quad.tr.y - quad.tl.y) * h
                        val midBotX = quad.bl.x + (quad.br.x - quad.bl.x) * h
                        val midBotY = quad.bl.y + (quad.br.y - quad.bl.y) * h
                        val hingeCx = ((midTopX + midBotX) * 0.5f).coerceIn(14f, frameWidthPx - 14f)
                        val hingeCy = ((midTopY + midBotY) * 0.5f).coerceIn(14f, frameHeightPx - 14f)
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (hingeCx - pinHalfPx).roundToInt(),
                                        (hingeCy - pinHalfPx).roundToInt()
                                    )
                                }
                                .size(26.dp)
                                .shadow(4.dp, CircleShape)
                                .clip(CircleShape)
                                .background(Color(0xFFF59E0B))
                                .border(2.dp, Color.White, CircleShape)
                                .pointerInput(selectedClip.id, boxW) {
                                    detectHorizontalDragGestures { change, dragAmount ->
                                        change.consume()
                                        latestPerspectiveCallback?.invoke {
                                            it.copy(
                                                enabled = true,
                                                cornerFoldHinge = (it.cornerFoldHinge + dragAmount / boxW).coerceIn(0.12f, 0.88f)
                                            )
                                        }
                                    }
                                }
                                .testTag("warp_corner_hinge_handle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Drag corner fold hinge",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                } else if (selectionBounds != null && selectedClip != null) {
                    val rad = Math.toRadians(selectionBounds.rotationDeg.toDouble())
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()
                    val hw = selectionBounds.halfWidth
                    val hh = selectionBounds.halfHeight

                    fun cornerOffset(localX: Float, localY: Float): Offset = Offset(
                        x = (selectionBounds.centerX + localX * cosA - localY * sinA).coerceIn(14f, frameWidthPx - 14f),
                        y = (selectionBounds.centerY + localX * sinA + localY * cosA).coerceIn(14f, frameHeightPx - 14f)
                    )

                    val badgeSizeDp = 26.dp
                    val badgeHalfPx = with(density) { (badgeSizeDp / 2).toPx() }

                    val topLeftPt = cornerOffset(-hw, -hh)
                    val topRightPt = cornerOffset(hw, -hh)
                    val bottomLeftPt = cornerOffset(-hw, hh)
                    val bottomRightPt = cornerOffset(hw, hh)

                    // Top-Left Badge: Delete (×)
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (topLeftPt.x - badgeHalfPx).roundToInt(),
                                    (topLeftPt.y - badgeHalfPx).roundToInt()
                                )
                            }
                            .size(badgeSizeDp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B))
                            .border(1.5.dp, Color.White, CircleShape)
                            .clickable { onDeleteSelectedClip?.invoke() }
                            .testTag("canvas_badge_delete"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Delete selected layer",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    // Top-Right Badge: Edit Text (✎) for text clips, or Reset Transform for overlays
                    val isTextClip = selectedClip.sourceType == MediaSourceType.TEXT_ONLY
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (topRightPt.x - badgeHalfPx).roundToInt(),
                                    (topRightPt.y - badgeHalfPx).roundToInt()
                                )
                            }
                            .size(badgeSizeDp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(BrandSkyLight)
                            .border(1.5.dp, Color.White, CircleShape)
                            .clickable {
                                if (isTextClip) {
                                    if (onOpenFullTextEditor != null) {
                                        onOpenFullTextEditor()
                                    } else {
                                        showQuickEditDialog = true
                                    }
                                } else {
                                    onTransformSelectedClip?.invoke { ClipTransform() }
                                }
                            }
                            .testTag(if (isTextClip) "canvas_badge_edit_text" else "canvas_badge_reset_transform"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isTextClip) Icons.Rounded.Edit else Icons.Rounded.Refresh,
                            contentDescription = if (isTextClip) "Edit text" else "Reset transform",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    // Bottom-Left Handle: Rotate (↻)
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (bottomLeftPt.x - badgeHalfPx).roundToInt(),
                                    (bottomLeftPt.y - badgeHalfPx).roundToInt()
                                )
                            }
                            .size(badgeSizeDp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(BrandSakuraLight)
                            .border(1.5.dp, Color.White, CircleShape)
                            .pointerInput(selectedClip.id, frameWidthPx, frameHeightPx) {
                                var startAngle = 0f
                                var initialRot = 0f
                                var currentTouchX = 0f
                                var currentTouchY = 0f
                                detectDragGestures(
                                    onDragStart = { localOffset ->
                                        val b = latestBounds ?: return@detectDragGestures
                                        val bl = Offset(
                                            b.centerX - b.halfWidth * cos(Math.toRadians(b.rotationDeg.toDouble())).toFloat() - b.halfHeight * sin(Math.toRadians(b.rotationDeg.toDouble())).toFloat(),
                                            b.centerY - b.halfWidth * sin(Math.toRadians(b.rotationDeg.toDouble())).toFloat() + b.halfHeight * cos(Math.toRadians(b.rotationDeg.toDouble())).toFloat()
                                        )
                                        currentTouchX = bl.x - badgeHalfPx + localOffset.x
                                        currentTouchY = bl.y - badgeHalfPx + localOffset.y
                                        startAngle = atan2(currentTouchY - b.centerY, currentTouchX - b.centerX) * (180f / PI.toFloat())
                                        initialRot = latestSelectedClip?.transform?.rotationDeg ?: 0f
                                        isManipulatingOnCanvas = true
                                    },
                                    onDragEnd = { isManipulatingOnCanvas = false },
                                    onDragCancel = { isManipulatingOnCanvas = false }
                                ) { change, dragAmount ->
                                    change.consume()
                                    val b = latestBounds ?: return@detectDragGestures
                                    currentTouchX += dragAmount.x
                                    currentTouchY += dragAmount.y
                                    val angleNow = atan2(currentTouchY - b.centerY, currentTouchX - b.centerX) * (180f / PI.toFloat())
                                    var nextDeg = normalizeAngle(initialRot + (angleNow - startAngle))
                                    // Gentle magnetic snap at 0°, ±90°, ±180°
                                    listOf(-180f, -90f, 0f, 90f, 180f).forEach { target ->
                                        if (abs(nextDeg - target) < 4.5f) nextDeg = target
                                    }
                                    latestTransformCallback?.invoke { it.copy(rotationDeg = nextDeg) }
                                }
                            }
                            .testTag("canvas_handle_rotate"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RotateRight,
                            contentDescription = "Drag to rotate layer",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    // Bottom-Right Handle: Resize / Scale (⤢)
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (bottomRightPt.x - badgeHalfPx).roundToInt(),
                                    (bottomRightPt.y - badgeHalfPx).roundToInt()
                                )
                            }
                            .size(badgeSizeDp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.8.dp, BrandSkyLight, CircleShape)
                            .pointerInput(selectedClip.id, frameWidthPx, frameHeightPx) {
                                var startDist = 1f
                                var initialScale = 1f
                                var currentTouchX = 0f
                                var currentTouchY = 0f
                                detectDragGestures(
                                    onDragStart = { localOffset ->
                                        val b = latestBounds ?: return@detectDragGestures
                                        val br = Offset(
                                            b.centerX + b.halfWidth * cos(Math.toRadians(b.rotationDeg.toDouble())).toFloat() - b.halfHeight * sin(Math.toRadians(b.rotationDeg.toDouble())).toFloat(),
                                            b.centerY + b.halfWidth * sin(Math.toRadians(b.rotationDeg.toDouble())).toFloat() + b.halfHeight * cos(Math.toRadians(b.rotationDeg.toDouble())).toFloat()
                                        )
                                        currentTouchX = br.x - badgeHalfPx + localOffset.x
                                        currentTouchY = br.y - badgeHalfPx + localOffset.y
                                        startDist = hypot(currentTouchX - b.centerX, currentTouchY - b.centerY).coerceAtLeast(18f)
                                        initialScale = latestSelectedClip?.transform?.scale ?: 1f
                                        isManipulatingOnCanvas = true
                                    },
                                    onDragEnd = { isManipulatingOnCanvas = false },
                                    onDragCancel = { isManipulatingOnCanvas = false }
                                ) { change, dragAmount ->
                                    change.consume()
                                    val b = latestBounds ?: return@detectDragGestures
                                    currentTouchX += dragAmount.x
                                    currentTouchY += dragAmount.y
                                    val distNow = hypot(currentTouchX - b.centerX, currentTouchY - b.centerY).coerceAtLeast(12f)
                                    val nextScale = (initialScale * (distNow / startDist)).coerceIn(0.25f, 2.8f)
                                    latestTransformCallback?.invoke { it.copy(scale = nextScale) }
                                }
                            }
                            .testTag("canvas_handle_resize"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Drag to resize layer",
                            tint = BrandSkyLight,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // 5. Before / After Split UI
                if (isBeforeAfterEnabled) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "BEFORE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "AFTER",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }

                    val handleOffsetX = ((frameWidthPx * beforeAfterSplit) - with(density) { 18.dp.toPx() }).roundToInt()
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset { IntOffset(handleOffsetX, 0) }
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .testTag("before_after_slider_handle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Drag to compare Before and After",
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Legacy Transport Controls Bar (only shown in fullscreen; main editor uses VnTransportBar directly above timeline)
        if (showLegacyTransportBar) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("preview_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = "${formatTimecode(playheadMs)} / ${formatTimecode(totalMs)}",
                    style = TimecodeTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("preview_timecode")
                )

                Slider(
                    value = playheadMs.toFloat().coerceIn(0f, totalMs.toFloat()),
                    onValueChange = { onSeek(it.toLong()) },
                    valueRange = 0f..totalMs.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                )

                // Before / After Comparison Toggle
                Surface(
                    onClick = onToggleBeforeAfter,
                    shape = RoundedCornerShape(8.dp),
                    color = if (isBeforeAfterEnabled) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("before_after_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Compare,
                            contentDescription = stringResource(R.string.cd_before_after),
                            tint = if (isBeforeAfterEnabled) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "B/A",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isBeforeAfterEnabled) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("preview_fullscreen_toggle")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = stringResource(R.string.cd_fullscreen),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        }
    }

    // Quick Inline Text Editor Dialog launched from the bounding box ✎ badge
    if (showQuickEditDialog && selectedClip?.textConfig != null) {
        var draftText by remember(selectedClip.id, selectedClip.textConfig.text) {
            mutableStateOf(selectedClip.textConfig.text)
        }
        AlertDialog(
            onDismissRequest = { showQuickEditDialog = false },
            title = { Text("Edit Text Layer") },
            text = {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    label = { Text("Caption / Title Text") },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("canvas_quick_edit_text_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onQuickEditText?.invoke(draftText.ifBlank { "TEXT" })
                        showQuickEditDialog = false
                    },
                    modifier = Modifier.testTag("canvas_quick_edit_text_save")
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickEditDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun isPointInsideRotatedBounds(
    point: Offset,
    bounds: FrameCompositor.CanvasSelectionBounds,
    padPx: Float = 0f
): Boolean {
    val dx = point.x - bounds.centerX
    val dy = point.y - bounds.centerY
    val rad = Math.toRadians(-bounds.rotationDeg.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val localX = dx * cosA - dy * sinA
    val localY = dx * sinA + dy * cosA
    return abs(localX) <= (bounds.halfWidth + padPx) && abs(localY) <= (bounds.halfHeight + padPx)
}

private fun findTopmostLayerAtPoint(
    point: Offset,
    timeline: ProjectTimeline,
    compositor: FrameCompositor,
    width: Float,
    height: Float,
    playheadMs: Long
): TimelineClip? {
    val candidates = timeline.tracks
        .filter { it.isVisible && (it.type == TrackType.TEXT || it.type == TrackType.OVERLAY) }
        .sortedByDescending { it.zOrder }
    for (track in candidates) {
        val active = track.clips.filter { playheadMs in it.startMs..it.endMs }.reversed()
        for (clip in active) {
            val b = compositor.measureClipCanvasBounds(clip, width, height, playheadMs)
            if (isPointInsideRotatedBounds(point, b, padPx = 12f)) {
                return clip
            }
        }
    }
    return null
}

private fun normalizeAngle(deg: Float): Float {
    var d = deg % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
}

/**
 * Reusable Canva-style 8-Handle Interactive Bounding Box used STRICTLY for:
 * 1. Video Shape Masks (Circle→Oval, Square, Cinema, Heart, Star, Split)
 * 2. Crisp Vector SVG Elements (Shapes, Lines/Arrows, Graphics, Frames)
 *
 * - 4 Corner circular white dots with purple border: proportional uniform scaling.
 * - 4 Mid-Side sleek pill bars: independent Width (Left/Right) or Height (Top/Bottom) stretching ONLY.
 * - Bottom Rotate handle: smooth rotation with 45° magnetic snap.
 */
@Composable
private fun EightHandleBoundingBoxOverlay(
    centerX: Float,
    centerY: Float,
    halfWidth: Float,
    halfHeight: Float,
    rotationDeg: Float,
    frameWidthPx: Float,
    frameHeightPx: Float,
    enableBodyMove: Boolean,
    onBodyDrag: (Offset) -> Unit,
    onCornerDrag: (Float, Float, Offset) -> Unit,
    onSideDrag: (Float, Float, Boolean, Offset) -> Unit,
    onRotateDrag: (Float, Float) -> Unit,
    onManipulatingChange: (Boolean) -> Unit,
    testTagPrefix: String,
    onDeleteClick: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val purple = Color(0xFF8B5CF6)
    val rad = Math.toRadians(rotationDeg.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()

    val latestBodyDrag by rememberUpdatedState(onBodyDrag)
    val latestCornerDrag by rememberUpdatedState(onCornerDrag)
    val latestSideDrag by rememberUpdatedState(onSideDrag)
    val latestRotateDrag by rememberUpdatedState(onRotateDrag)
    val latestManip by rememberUpdatedState(onManipulatingChange)

    fun ptOnBox(lx: Float, ly: Float): Offset = Offset(
        x = (centerX + lx * cosA - ly * sinA).coerceIn(10f, frameWidthPx - 10f),
        y = (centerY + lx * sinA + ly * cosA).coerceIn(10f, frameHeightPx - 10f)
    )

    // Optional body drag region to reposition mask center directly on canvas
    if (enableBodyMove) {
        val bodyHitW = (halfWidth * 1.4f).coerceAtLeast(with(density) { 48.dp.toPx() })
        val bodyHitH = (halfHeight * 1.4f).coerceAtLeast(with(density) { 48.dp.toPx() })
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (centerX - bodyHitW * 0.5f).roundToInt(),
                        (centerY - bodyHitH * 0.5f).roundToInt()
                    )
                }
                .size(
                    width = with(density) { bodyHitW.toDp() },
                    height = with(density) { bodyHitH.toDp() }
                )
                .pointerInput(testTagPrefix) {
                    detectDragGestures(
                        onDragStart = { latestManip(true) },
                        onDragEnd = { latestManip(false) },
                        onDragCancel = { latestManip(false) }
                    ) { change, dragAmount ->
                        change.consume()
                        latestBodyDrag(dragAmount)
                    }
                }
                .testTag("${testTagPrefix}_body_move")
        )
    }

    // Optional top-left Delete button for SVG Element overlays
    if (onDeleteClick != null) {
        val tl = ptOnBox(-halfWidth, -halfHeight)
        val badgeHalf = with(density) { 13.dp.toPx() }
        val delPos = Offset(
            (tl.x - with(density) { 20.dp.toPx() }).coerceIn(14f, frameWidthPx - 14f),
            (tl.y - with(density) { 20.dp.toPx() }).coerceIn(14f, frameHeightPx - 14f)
        )
        Box(
            modifier = Modifier
                .offset { IntOffset((delPos.x - badgeHalf).roundToInt(), (delPos.y - badgeHalf).roundToInt()) }
                .size(26.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF1E293B))
                .border(1.5.dp, Color.White, CircleShape)
                .clickable(onClick = onDeleteClick)
                .testTag("${testTagPrefix}_delete"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Delete element", tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }

    // 4 Corner Handles (Proportional Uniform Scaling)
    val corners = listOf(
        Triple(-1f, -1f, "tl"),
        Triple(1f, -1f, "tr"),
        Triple(1f, 1f, "br"),
        Triple(-1f, 1f, "bl")
    )
    val hitPx = with(density) { 36.dp.toPx() }
    corners.forEach { (sx, sy, id) ->
        val pos = ptOnBox(sx * halfWidth, sy * halfHeight)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset((pos.x - hitPx * 0.5f).roundToInt(), (pos.y - hitPx * 0.5f).roundToInt()) }
                .size(36.dp)
                .pointerInput(testTagPrefix, id) {
                    detectDragGestures(
                        onDragStart = { latestManip(true) },
                        onDragEnd = { latestManip(false) },
                        onDragCancel = { latestManip(false) }
                    ) { change, dragAmount ->
                        change.consume()
                        latestCornerDrag(sx, sy, dragAmount)
                    }
                }
                .testTag("${testTagPrefix}_corner_$id")
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                border = androidx.compose.foundation.BorderStroke(2.dp, purple),
                shadowElevation = 3.dp,
                modifier = Modifier.size(15.dp)
            ) {}
        }
    }

    // 4 Mid-Side Edge Handles (Independent Width OR Height Stretching!)
    val sides = listOf(
        listOf(0f, -1f, false, "top"),
        listOf(0f, 1f, false, "bottom"),
        listOf(-1f, 0f, true, "left"),
        listOf(1f, 0f, true, "right")
    )
    sides.forEach { entry ->
        val sx = entry[0] as Float
        val sy = entry[1] as Float
        val isHorizontal = entry[2] as Boolean
        val id = entry[3] as String
        val pos = ptOnBox(sx * halfWidth, sy * halfHeight)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset((pos.x - hitPx * 0.5f).roundToInt(), (pos.y - hitPx * 0.5f).roundToInt()) }
                .size(36.dp)
                .pointerInput(testTagPrefix, id) {
                    detectDragGestures(
                        onDragStart = { latestManip(true) },
                        onDragEnd = { latestManip(false) },
                        onDragCancel = { latestManip(false) }
                    ) { change, dragAmount ->
                        change.consume()
                        latestSideDrag(sx, sy, isHorizontal, dragAmount)
                    }
                }
                .testTag("${testTagPrefix}_side_$id")
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White,
                border = androidx.compose.foundation.BorderStroke(1.8.dp, purple),
                shadowElevation = 3.dp,
                modifier = if (isHorizontal) {
                    Modifier.size(width = 7.dp, height = 22.dp)
                } else {
                    Modifier.size(width = 22.dp, height = 7.dp)
                }
            ) {}
        }
    }

    // Bottom Circular Rotate Handle
    val rotOffsetDist = halfHeight + with(density) { 28.dp.toPx() }
    val rotPos = ptOnBox(0f, rotOffsetDist)
    val rotHitPx = with(density) { 38.dp.toPx() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset((rotPos.x - rotHitPx * 0.5f).roundToInt(), (rotPos.y - rotHitPx * 0.5f).roundToInt()) }
            .size(38.dp)
            .pointerInput(testTagPrefix) {
                var pointerX = 0f
                var pointerY = 0f
                detectDragGestures(
                    onDragStart = { local ->
                        pointerX = rotPos.x - rotHitPx * 0.5f + local.x
                        pointerY = rotPos.y - rotHitPx * 0.5f + local.y
                        latestManip(true)
                    },
                    onDragEnd = { latestManip(false) },
                    onDragCancel = { latestManip(false) }
                ) { change, dragAmount ->
                    change.consume()
                    pointerX += dragAmount.x
                    pointerY += dragAmount.y
                    latestRotateDrag(pointerX, pointerY)
                }
            }
            .testTag("${testTagPrefix}_rotate")
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White,
            border = androidx.compose.foundation.BorderStroke(1.5.dp, purple),
            shadowElevation = 4.dp,
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate", tint = Color(0xFF1F2937), modifier = Modifier.size(16.dp))
            }
        }
    }
}
