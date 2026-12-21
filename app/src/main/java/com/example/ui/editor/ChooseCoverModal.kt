package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.FrameCompositor
import com.example.model.ProjectTimeline
import com.example.model.TrackType
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private enum class CoverTab { VIDEO_FRAME, GALLERY }

/**
 * Full-screen VN-style "Choose Cover" modal with:
 * - Top bar: Close (X), Reset, Save
 * - Large center preview matching project's active canvas aspect ratio
 * - Tab 1: Video Frame (horizontal draggable filmstrip spanning Main Video Track clips, clean raw frame only)
 * - Tab 2: Gallery (Android zero-permission Photo Picker + Pan/Zoom/90° Rotation crop preview + Replace)
 */
@Composable
fun ChooseCoverModal(
    timeline: ProjectTimeline,
    initialThumbnailPath: String?,
    compositor: FrameCompositor,
    onSaveCover: (Bitmap) -> Unit,
    onResetCover: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val effectiveRatio = timeline.effectiveAspectRatio()

    val mainVideoClips = remember(timeline) {
        timeline.tracks
            .filter { it.type == TrackType.VIDEO }
            .flatMap { it.clips }
            .sortedBy { it.startMs }
    }
    val mainStartMs = remember(mainVideoClips) { mainVideoClips.firstOrNull()?.startMs ?: 0L }
    val mainEndMs = remember(mainVideoClips) {
        mainVideoClips.maxOfOrNull { it.endMs } ?: timeline.totalDurationMs.coerceAtLeast(1000L)
    }
    val mainSpanMs = (mainEndMs - mainStartMs).coerceAtLeast(1L)

    var activeTab by remember { mutableStateOf(CoverTab.VIDEO_FRAME) }
    var scrubMs by remember {
        mutableLongStateOf(
            mainVideoClips.firstOrNull()?.let {
                (it.startMs + minOf(250L, it.durationMs / 3L)).coerceIn(it.startMs, it.endMs)
            } ?: 0L
        )
    }
    var filmstripFrames by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var rawPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isScrubLoading by remember { mutableStateOf(false) }

    // Gallery crop state
    var galleryBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var galleryZoom by remember { mutableFloatStateOf(1f) }
    var galleryOffsetX by remember { mutableFloatStateOf(0f) }
    var galleryOffsetY by remember { mutableFloatStateOf(0f) }
    var galleryRotationDeg by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }

    // Compute exact saved cover size matching the project's effective canvas ratio
    val (targetSaveW, targetSaveH) = remember(effectiveRatio) {
        val maxEdge = 720
        if (effectiveRatio >= 1f) {
            maxEdge to (maxEdge / effectiveRatio).roundToInt().coerceAtLeast(180)
        } else {
            (maxEdge * effectiveRatio).roundToInt().coerceAtLeast(180) to maxEdge
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) { decodeOrientedUriBitmap(context, uri, 1280) }
                if (decoded != null) {
                    galleryBitmap = decoded
                    galleryZoom = 1f
                    galleryOffsetX = 0f
                    galleryOffsetY = 0f
                    galleryRotationDeg = 0
                    activeTab = CoverTab.GALLERY
                }
            }
        }
    }

    // Build 10 evenly-spaced clean filmstrip frames spanning all Main Video Track clips
    LaunchedEffect(mainVideoClips, mainStartMs, mainEndMs) {
        if (mainVideoClips.isEmpty()) {
            filmstripFrames = emptyList()
            return@LaunchedEffect
        }
        val frames = withContext(Dispatchers.IO) {
            val count = 10
            val stripH = 112
            val stripW = (stripH * effectiveRatio).roundToInt().coerceIn(56, 160)
            (0 until count).mapNotNull { idx ->
                val frac = if (count <= 1) 0f else idx.toFloat() / (count - 1)
                val ts = mainStartMs + (mainSpanMs * frac).roundToLong()
                compositor.captureCleanCoverBitmap(timeline, ts, stripW, stripH)
            }
        }
        filmstripFrames = frames
    }

    // Live raw main-track preview whenever scrubber timestamp changes (debounced lightly via LaunchedEffect cancellation)
    LaunchedEffect(scrubMs, mainVideoClips) {
        if (mainVideoClips.isEmpty()) {
            rawPreviewBitmap = null
            return@LaunchedEffect
        }
        isScrubLoading = true
        val bmp = withContext(Dispatchers.IO) {
            compositor.captureCleanCoverBitmap(timeline, scrubMs, targetSaveW, targetSaveH)
        }
        rawPreviewBitmap = bmp
        isScrubLoading = false
    }

    // Seed initial preview from saved thumbnail only if no main video clips exist yet
    LaunchedEffect(initialThumbnailPath, mainVideoClips.isEmpty()) {
        if (mainVideoClips.isEmpty() && !initialThumbnailPath.isNullOrBlank()) {
            rawPreviewBitmap = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(initialThumbnailPath) }.getOrNull()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ZuvioObsidian)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Bar: Cancel (X), Reset, Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("choose_cover_cancel_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel",
                        tint = ZuvioSilver
                    )
                }

                Text(
                    text = "Choose Cover",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = {
                            onResetCover()
                            scrubMs = mainVideoClips.firstOrNull()?.let {
                                (it.startMs + minOf(250L, it.durationMs / 3L)).coerceIn(it.startMs, it.endMs)
                            } ?: 0L
                            galleryBitmap = null
                            activeTab = CoverTab.VIDEO_FRAME
                        },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("choose_cover_reset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset cover",
                            tint = ZuvioSilverMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", color = ZuvioSilverMuted, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            isSaving = true
                            scope.launch {
                                val finalBmp = withContext(Dispatchers.Default) {
                                    when (activeTab) {
                                        CoverTab.VIDEO_FRAME -> {
                                            rawPreviewBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                                                ?: compositor.captureCleanCoverBitmap(timeline, scrubMs, targetSaveW, targetSaveH)
                                        }
                                        CoverTab.GALLERY -> {
                                            galleryBitmap?.let { src ->
                                                renderCroppedGalleryBitmap(
                                                    source = src,
                                                    targetW = targetSaveW,
                                                    targetH = targetSaveH,
                                                    zoom = galleryZoom,
                                                    offsetXNorm = galleryOffsetX,
                                                    offsetYNorm = galleryOffsetY,
                                                    rotationDeg = galleryRotationDeg
                                                )
                                            }
                                        }
                                    }
                                }
                                isSaving = false
                                if (finalBmp != null) {
                                    onSaveCover(finalBmp)
                                }
                            }
                        },
                        enabled = !isSaving && (
                            (activeTab == CoverTab.VIDEO_FRAME && rawPreviewBitmap != null) ||
                                (activeTab == CoverTab.GALLERY && galleryBitmap != null)
                            ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZuvioCrimson,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("choose_cover_save_btn")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text("Save", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Large Center Preview Stage (matches project's active canvas ratio)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 1f
                val frameModifier = if (effectiveRatio > containerRatio) {
                    Modifier.fillMaxWidth().aspectRatio(effectiveRatio)
                } else {
                    Modifier.fillMaxHeight().aspectRatio(effectiveRatio)
                }

                Box(
                    modifier = frameModifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0E1017))
                        .border(1.5.dp, ZuvioBorder, RoundedCornerShape(16.dp))
                        .then(
                            if (activeTab == CoverTab.GALLERY && galleryBitmap != null) {
                                Modifier.pointerInput(galleryRotationDeg) {
                                    detectTransformGestures { _, pan, zoomChange, _ ->
                                        val nextZoom = (galleryZoom * zoomChange).coerceIn(1f, 5f)
                                        galleryZoom = nextZoom
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val maxPan = (nextZoom - 1f) * 0.65f
                                        galleryOffsetX = (galleryOffsetX + pan.x / w).coerceIn(-maxPan, maxPan)
                                        galleryOffsetY = (galleryOffsetY + pan.y / h).coerceIn(-maxPan, maxPan)
                                    }
                                }
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when (activeTab) {
                        CoverTab.VIDEO_FRAME -> {
                            val bmp = rawPreviewBitmap
                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Raw video frame cover preview",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Movie,
                                        contentDescription = null,
                                        tint = ZuvioSilverMuted,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "Add a clip to choose a frame",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZuvioSilverMuted
                                    )
                                }
                            }
                            if (isScrubLoading) {
                                CircularProgressIndicator(
                                    color = ZuvioCyan,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                        .size(18.dp)
                                )
                            }
                        }

                        CoverTab.GALLERY -> {
                            val bmp = galleryBitmap
                            if (bmp != null && !bmp.isRecycled) {
                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    val boxW = with(LocalDensity.current) { maxWidth.toPx() }
                                    val boxH = with(LocalDensity.current) { maxHeight.toPx() }
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Gallery cover crop preview",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                scaleX = galleryZoom
                                                scaleY = galleryZoom
                                                rotationZ = galleryRotationDeg.toFloat()
                                                translationX = galleryOffsetX * boxW
                                                translationY = galleryOffsetY * boxH
                                            },
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .clickable {
                                            galleryPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = "Pick image from gallery",
                                        tint = ZuvioCyan,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = "Tap to pick a cover photo",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ZuvioSilver
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Control Panel: Mode Tabs + Filmstrip Scrubber OR Gallery Controls
            Surface(
                color = ZuvioCharcoal,
                border = BorderStroke(1.dp, ZuvioBorder),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Two-Tab Switcher: Video Frame | Gallery
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ZuvioElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                CoverTab.VIDEO_FRAME to "Video Frame",
                                CoverTab.GALLERY to "Gallery"
                            ).forEach { (tab, label) ->
                                val selected = activeTab == tab
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            activeTab = tab
                                            if (tab == CoverTab.GALLERY && galleryBitmap == null) {
                                                galleryPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                        }
                                        .testTag("cover_tab_${tab.name.lowercase()}"),
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) ZuvioCrimson else Color.Transparent
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) Color.White else ZuvioSilverMuted,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when (activeTab) {
                        CoverTab.VIDEO_FRAME -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Drag to choose cover",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuvioSilverMuted
                                )
                                Text(
                                    text = "Raw frame (no overlays)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ZuvioCyan
                                )
                            }

                            // Horizontal draggable filmstrip scrubber
                            val scrubFraction = ((scrubMs - mainStartMs).toFloat() / mainSpanMs.toFloat())
                                .coerceIn(0f, 1f)
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ZuvioObsidian)
                                    .border(1.dp, ZuvioBorder, RoundedCornerShape(10.dp))
                                    .pointerInput(mainStartMs, mainSpanMs) {
                                        detectHorizontalDragGestures { change, _ ->
                                            change.consume()
                                            val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f))
                                                .coerceIn(0f, 1f)
                                            scrubMs = mainStartMs + (mainSpanMs * frac).roundToLong()
                                        }
                                    }
                                    .testTag("cover_filmstrip_scrubber")
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (filmstripFrames.isNotEmpty()) {
                                        filmstripFrames.forEach { frame ->
                                            Image(
                                                bitmap = frame.asImageBitmap(),
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                    }
                                }

                                // Crisp vertical frame marker indicator
                                val stripWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                                val indicatorHalfPx = with(LocalDensity.current) { 3.dp.toPx() }
                                val markerX = ((stripWidthPx - indicatorHalfPx * 2f) * scrubFraction).roundToInt()
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(markerX, 0) }
                                        .width(6.dp)
                                        .fillMaxHeight()
                                        .background(Color.White, RoundedCornerShape(3.dp))
                                        .border(1.dp, ZuvioCrimson, RoundedCornerShape(3.dp))
                                )
                            }
                        }

                        CoverTab.GALLERY -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        galleryRotationDeg = (galleryRotationDeg + 90) % 360
                                    },
                                    enabled = galleryBitmap != null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("cover_gallery_rotate_btn"),
                                    border = BorderStroke(1.dp, ZuvioBorder),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                                        contentDescription = "Rotate 90 degrees",
                                        tint = ZuvioSilver,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Rotate", color = ZuvioSilver)
                                }

                                OutlinedButton(
                                    onClick = {
                                        galleryPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("cover_gallery_replace_btn"),
                                    border = BorderStroke(1.dp, ZuvioCyan.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = "Replace photo",
                                        tint = ZuvioCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (galleryBitmap == null) "Pick Photo" else "Replace",
                                        color = ZuvioCyan
                                    )
                                }
                            }
                            Text(
                                text = "Pinch to zoom and drag to frame your cover inside the preview.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ZuvioSilverMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun decodeOrientedUriBitmap(
    context: android.content.Context,
    uri: Uri,
    maxSide: Int
): Bitmap? = runCatching {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    val largest = max(bounds.outWidth, bounds.outHeight)
    while (largest / sample > maxSide) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        ?: return null
    val orientation = runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val matrix = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
        }
    }
    if (!matrix.isIdentity) {
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
            if (it !== raw) raw.recycle()
        }
    } else {
        raw
    }
}.getOrNull()

private fun renderCroppedGalleryBitmap(
    source: Bitmap,
    targetW: Int,
    targetH: Int,
    zoom: Float,
    offsetXNorm: Float,
    offsetYNorm: Float,
    rotationDeg: Int
): Bitmap {
    val out = Bitmap.createBitmap(targetW.coerceAtLeast(48), targetH.coerceAtLeast(48), Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    canvas.drawColor(AndroidColor.rgb(16, 18, 26))

    val bw = source.width.toFloat().coerceAtLeast(1f)
    val bh = source.height.toFloat().coerceAtLeast(1f)
    val baseScale = max(targetW / bw, targetH / bh)
    val matrix = Matrix().apply {
        postTranslate(-bw * 0.5f, -bh * 0.5f)
        postScale(baseScale * zoom, baseScale * zoom)
        postRotate(rotationDeg.toFloat())
        postTranslate(
            targetW * 0.5f + offsetXNorm * targetW,
            targetH * 0.5f + offsetYNorm * targetH
        )
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(source, matrix, paint)
    return out
}
