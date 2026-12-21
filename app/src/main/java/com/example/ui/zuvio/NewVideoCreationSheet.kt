package com.example.ui.zuvio

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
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
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.model.NewVideoCreationItem
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val CreationBlueAccent = Color(0xFF2563EB)

private enum class CreationTab(val label: String) {
    GALLERY("Gallery"),
    STOCK("Stock Materials")
}

private enum class GalleryFilter(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    PHOTOS("Photos")
}

private fun requiredMediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_IMAGES
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun hasAnyMediaPermission(context: Context): Boolean {
    return requiredMediaPermissions().any { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }
}

private fun formatBriefDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}

private suspend fun queryDeviceMediaStore(
    context: Context,
    filter: GalleryFilter,
    limit: Int = 180
): List<NewVideoCreationItem.GalleryMedia> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val results = mutableListOf<NewVideoCreationItem.GalleryMedia>()
    val collection = MediaStore.Files.getContentUri("external")

    val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Files.FileColumns.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION
    )

    val selection = when (filter) {
        GalleryFilter.ALL -> "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        GalleryFilter.VIDEOS -> "${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        GalleryFilter.PHOTOS -> "${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
    }
    val selectionArgs = when (filter) {
        GalleryFilter.ALL -> arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )
        GalleryFilter.VIDEOS -> arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString())
        GalleryFilter.PHOTOS -> arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString())
    }
    val sortOrder = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"

    runCatching {
        resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val typeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)

            while (cursor.moveToNext() && results.size < limit) {
                val id = cursor.getLong(idCol)
                val mediaType = cursor.getInt(typeCol)
                val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val baseUri = if (isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val contentUri = ContentUris.withAppendedId(baseUri, id)
                val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                val rawDur = if (isVideo && durCol >= 0) cursor.getLong(durCol) else 5000L
                val safeDur = if (isVideo) rawDur.coerceAtLeast(300L) else 5000L
                results.add(
                    NewVideoCreationItem.GalleryMedia(
                        uri = contentUri,
                        isVideo = isVideo,
                        durationMs = safeDur,
                        displayName = name.ifBlank { if (isVideo) "Video" else "Photo" }
                    )
                )
            }
        }
    }
    results
}

/**
 * Sleek in-app New Video creation sheet opened immediately on tapping "New video" / "+ New Project".
 * - NO name prompt dialog (project is silently named Untitled, Untitled 1, Untitled 2, ...).
 * - Tab 1: Choose from Gallery (MediaStore grid with All/Videos/Photos filter pills, 1/2/3 tap-order
 *   badges, compact "Browse Device / Add More" button, and graceful Photo Picker fallback).
 * - Tab 2: Stock Materials (Solid Black, Solid White, plus circular rainbow Custom Color / Hex button
 *   opening Color Palette & Hex Picker with optional Color Stroke / Border frame).
 * - Floating blue circular checkmark (✓) bottom-right skips any confirmation page and opens the editor directly.
 */
@Composable
fun NewVideoCreationSheet(
    onConfirmItems: (List<NewVideoCreationItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(CreationTab.GALLERY) }
    var galleryFilter by remember { mutableStateOf(GalleryFilter.ALL) }
    var permissionChecked by remember { mutableStateOf(hasAnyMediaPermission(context)) }
    var permissionDenied by remember { mutableStateOf(false) }
    var isLoadingMedia by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var isCreating by remember { mutableStateOf(false) }
    var showHexPicker by remember { mutableStateOf(false) }

    val deviceMediaItems = remember { mutableStateListOf<NewVideoCreationItem.GalleryMedia>() }
    val manuallyPickedItems = remember { mutableStateListOf<NewVideoCreationItem.GalleryMedia>() }
    val selectedQueue = remember { mutableStateListOf<NewVideoCreationItem>() }

    // Pre-made stock mattes + any custom Hex mattes created during this session
    val stockCatalog = remember {
        mutableStateListOf(
            NewVideoCreationItem.StockMatte(
                id = "stock_black",
                fillColorArgb = 0xFF000000L,
                displayName = "Solid Black"
            ),
            NewVideoCreationItem.StockMatte(
                id = "stock_white",
                fillColorArgb = 0xFFFFFFFFL,
                displayName = "Solid White"
            )
        )
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        permissionChecked = granted
        permissionDenied = !granted
        if (granted) reloadKey++
    }

    // Zero-permission Android Photo Picker ("Browse Device / Add More" & fallback)
    val browseDevicePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val resolver = context.contentResolver
            uris.forEach { uri ->
                val mime = resolver.getType(uri).orEmpty().lowercase()
                val isVideo = mime.startsWith("video/")
                val item = NewVideoCreationItem.GalleryMedia(
                    uri = uri,
                    isVideo = isVideo,
                    durationMs = 5000L,
                    displayName = if (isVideo) "Video" else "Photo"
                )
                if (manuallyPickedItems.none { it.key == item.key }) {
                    manuallyPickedItems.add(0, item)
                }
                if (selectedQueue.none { it.key == item.key }) {
                    selectedQueue.add(item)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasAnyMediaPermission(context)) {
            mediaPermissionLauncher.launch(requiredMediaPermissions())
        }
    }

    LaunchedEffect(permissionChecked, galleryFilter, reloadKey) {
        if (!permissionChecked) return@LaunchedEffect
        isLoadingMedia = true
        val loaded = queryDeviceMediaStore(context, galleryFilter)
        deviceMediaItems.clear()
        deviceMediaItems.addAll(loaded)
        isLoadingMedia = false
    }

    val combinedGalleryItems = remember(
        galleryFilter,
        manuallyPickedItems.toList(),
        deviceMediaItems.toList()
    ) {
        val filteredManual = manuallyPickedItems.filter { item ->
            when (galleryFilter) {
                GalleryFilter.ALL -> true
                GalleryFilter.VIDEOS -> item.isVideo
                GalleryFilter.PHOTOS -> !item.isVideo
            }
        }
        (filteredManual + deviceMediaItems).distinctBy { it.key }
    }

    fun toggleQueueItem(item: NewVideoCreationItem) {
        val idx = selectedQueue.indexOfFirst { it.key == item.key }
        if (idx >= 0) {
            selectedQueue.removeAt(idx)
        } else {
            selectedQueue.add(item)
        }
    }

    BackHandler(enabled = !isCreating) { onDismiss() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("new_video_creation_sheet"),
        color = ZuvioObsidian
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { if (!isCreating) onDismiss() },
                        modifier = Modifier.testTag("new_video_sheet_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = ZuvioSilver
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "New Video",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ZuvioSilver
                        )
                        Text(
                            text = "Tap items in 1, 2, 3 order",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Compact "Browse Device / Add More" button
                    Surface(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = !isCreating) {
                                browseDevicePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                            .testTag("gallery_browse_device_btn"),
                        shape = RoundedCornerShape(20.dp),
                        color = ZuvioCharcoal,
                        border = BorderStroke(1.dp, ZuvioBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = "Browse device",
                                tint = CreationBlueAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Add More",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ZuvioSilver
                            )
                        }
                    }
                }

                // Primary 2-Tab Bar: Gallery & Stock Materials
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val galleryCount = selectedQueue.count { it is NewVideoCreationItem.GalleryMedia }
                    val stockCount = selectedQueue.count { it is NewVideoCreationItem.StockMatte }

                    CreationTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        val count = if (tab == CreationTab.GALLERY) galleryCount else stockCount
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeTab = tab }
                                .testTag("creation_tab_${tab.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) CreationBlueAccent.copy(alpha = 0.14f) else ZuvioCharcoal,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) CreationBlueAccent else ZuvioBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (tab == CreationTab.GALLERY) {
                                        Icons.Rounded.Collections
                                    } else {
                                        Icons.Rounded.Palette
                                    },
                                    contentDescription = tab.label,
                                    tint = if (selected) CreationBlueAccent else ZuvioSilverMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) CreationBlueAccent else ZuvioSilver
                                )
                                if (count > 0) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(CreationBlueAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$count",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = ZuvioBorder)

                // Tab Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (activeTab) {
                        CreationTab.GALLERY -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // All / Videos / Photos filter pills
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GalleryFilter.entries.forEach { filter ->
                                        val selected = galleryFilter == filter
                                        Surface(
                                            modifier = Modifier
                                                .height(40.dp)
                                                .clip(RoundedCornerShape(20.dp))
                                                .clickable { galleryFilter = filter }
                                                .testTag("gallery_filter_${filter.name.lowercase()}"),
                                            shape = RoundedCornerShape(20.dp),
                                            color = if (selected) CreationBlueAccent else ZuvioCharcoal,
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) CreationBlueAccent else ZuvioBorder
                                            )
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 18.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = filter.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selected) Color.White else ZuvioSilver
                                                )
                                            }
                                        }
                                    }
                                }

                                if (isLoadingMedia && combinedGalleryItems.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = CreationBlueAccent)
                                    }
                                } else if (combinedGalleryItems.isEmpty()) {
                                    // Graceful fallback state when permission denied or MediaStore is empty
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 28.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = ZuvioCharcoal,
                                            border = BorderStroke(1.dp, ZuvioBorder),
                                            modifier = Modifier.size(64.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                                    contentDescription = "Choose media",
                                                    tint = CreationBlueAccent,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(14.dp))
                                        Text(
                                            text = if (permissionDenied) {
                                                "Use Photo Picker or allow gallery access"
                                            } else {
                                                "No media found in this view"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ZuvioSilver
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Pick photos and videos directly from your device, or switch to Stock Materials for solid color mattes.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ZuvioSilverMuted
                                        )
                                        Spacer(Modifier.height(16.dp))
                                        Button(
                                            onClick = {
                                                browseDevicePicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                                )
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = CreationBlueAccent,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("gallery_fallback_photo_picker_btn")
                                        ) {
                                            Text("Open Photo Picker", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(3),
                                        contentPadding = PaddingValues(
                                            start = 12.dp,
                                            end = 12.dp,
                                            bottom = if (selectedQueue.isNotEmpty()) 130.dp else 24.dp
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(combinedGalleryItems, key = { it.key }) { media ->
                                            val orderIdx = selectedQueue.indexOfFirst { it.key == media.key }
                                            val isSelected = orderIdx >= 0
                                            Box(
                                                modifier = Modifier
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(ZuvioElevated)
                                                    .border(
                                                        width = if (isSelected) 2.5.dp else 1.dp,
                                                        color = if (isSelected) CreationBlueAccent else ZuvioBorder,
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable { toggleQueueItem(media) }
                                                    .testTag("gallery_item_tile")
                                            ) {
                                                AsyncImage(
                                                    model = media.uri,
                                                    contentDescription = media.displayName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                if (isSelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(CreationBlueAccent.copy(alpha = 0.16f))
                                                    )
                                                }
                                                // Top-right 1, 2, 3 order badge
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(6.dp)
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) CreationBlueAccent else Color.Black.copy(alpha = 0.42f)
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
                                                            color = Color.White,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                // Bottom-left video duration badge
                                                if (media.isVideo) {
                                                    Row(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomStart)
                                                            .padding(5.dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(Color.Black.copy(alpha = 0.65f))
                                                            .padding(horizontal = 5.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.PlayArrow,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                        Text(
                                                            text = formatBriefDurationMs(media.durationMs),
                                                            color = Color.White,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        CreationTab.STOCK -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Solid & Custom Color Mattes (5.0s each)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ZuvioSilver
                                )
                                Text(
                                    text = "Tap Black, White, or the rainbow circle to pick any Hex shade or bordered matte.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuvioSilverMuted
                                )

                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    contentPadding = PaddingValues(
                                        bottom = if (selectedQueue.isNotEmpty()) 130.dp else 24.dp
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    // Stock Matte cards (Black, White, and user-created custom Hex mattes)
                                    items(stockCatalog, key = { it.key }) { matte ->
                                        val orderIdx = selectedQueue.indexOfFirst { it.key == matte.key }
                                        val isSelected = orderIdx >= 0
                                        val fillColor = Color(matte.fillColorArgb.toInt())
                                        val isLightFill = fillColor.luminance() > 0.6f
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(9f / 14f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(fillColor)
                                                    .then(
                                                        if (matte.hasBorder) {
                                                            Modifier.border(
                                                                width = (2f + matte.borderWidthFraction * 55f).dp,
                                                                color = Color(matte.borderColorArgb.toInt()),
                                                                shape = RoundedCornerShape(14.dp)
                                                            )
                                                        } else {
                                                            Modifier.border(
                                                                width = if (isSelected) 3.dp else 1.dp,
                                                                color = if (isSelected) CreationBlueAccent else ZuvioBorder,
                                                                shape = RoundedCornerShape(14.dp)
                                                            )
                                                        }
                                                    )
                                                    .clickable { toggleQueueItem(matte) }
                                                    .testTag("stock_matte_${matte.id}")
                                            ) {
                                                // Selection badge
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(7.dp)
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) CreationBlueAccent
                                                            else if (isLightFill) Color.Black.copy(alpha = 0.14f)
                                                            else Color.White.copy(alpha = 0.22f)
                                                        )
                                                        .border(
                                                            1.5.dp,
                                                            if (isSelected) Color.White else if (isLightFill) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.8f),
                                                            CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isSelected) {
                                                        Text(
                                                            text = "${orderIdx + 1}",
                                                            color = Color.White,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "5.0s",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isLightFill) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.8f),
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(8.dp)
                                                )
                                            }
                                            Text(
                                                text = matte.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ZuvioSilver,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Circular Rainbow Gradient "Custom Color / Hex Matte" Button
                                    item(key = "custom_hex_rainbow_btn") {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(9f / 14f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(ZuvioCharcoal)
                                                    .border(1.dp, ZuvioBorder, RoundedCornerShape(14.dp))
                                                    .clickable { showHexPicker = true }
                                                    .testTag("stock_custom_hex_btn"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(58.dp)
                                                        .clip(CircleShape)
                                                        .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                                        drawCircle(
                                                            brush = Brush.sweepGradient(
                                                                listOf(
                                                                    Color(0xFFFF0000),
                                                                    Color(0xFFFFFF00),
                                                                    Color(0xFF00FF00),
                                                                    Color(0xFF00FFFF),
                                                                    Color(0xFF0000FF),
                                                                    Color(0xFFFF00FF),
                                                                    Color(0xFFFF0000)
                                                                )
                                                            )
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .clip(CircleShape)
                                                            .background(ZuvioObsidian.copy(alpha = 0.72f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Add,
                                                            contentDescription = "Custom Hex color",
                                                            tint = ZuvioSilver,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "Custom Hex",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ZuvioSilver,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom ordered selection strip (shows unified 1 -> 2 -> 3 order when >= 1 item selected)
            AnimatedVisibility(
                visible = selectedQueue.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ZuvioCharcoal,
                    border = BorderStroke(1.dp, ZuvioBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 86.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(selectedQueue, key = { _, it -> "tray_${it.key}" }) { idx, item ->
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.5.dp, CreationBlueAccent, RoundedCornerShape(8.dp))
                                        .clickable(enabled = !isCreating) { selectedQueue.removeAt(idx) }
                                ) {
                                    when (item) {
                                        is NewVideoCreationItem.GalleryMedia -> {
                                            AsyncImage(
                                                model = item.uri,
                                                contentDescription = item.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        is NewVideoCreationItem.StockMatte -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color(item.fillColorArgb.toInt()))
                                                    .then(
                                                        if (item.hasBorder) {
                                                            Modifier.border(
                                                                3.dp,
                                                                Color(item.borderColorArgb.toInt()),
                                                                RoundedCornerShape(8.dp)
                                                            )
                                                        } else Modifier
                                                    )
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .size(17.dp)
                                            .clip(RoundedCornerShape(bottomEnd = 6.dp))
                                            .background(CreationBlueAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating Blue Circular Checkmark (✓) Confirm Button at bottom-right
            AnimatedVisibility(
                visible = selectedQueue.isNotEmpty(),
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 14.dp)
            ) {
                Surface(
                    onClick = {
                        if (!isCreating && selectedQueue.isNotEmpty()) {
                            isCreating = true
                            onConfirmItems(selectedQueue.toList())
                        }
                    },
                    shape = CircleShape,
                    color = CreationBlueAccent,
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(10.dp, CircleShape)
                        .testTag("creation_confirm_blue_tick")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isCreating) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Create project and open editor",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHexPicker) {
        StockColorHexPickerDialog(
            onConfirm = { fillColorArgb, hasBorder, borderColorArgb, borderWidthFraction, label ->
                val custom = NewVideoCreationItem.StockMatte(
                    fillColorArgb = fillColorArgb,
                    hasBorder = hasBorder,
                    borderColorArgb = borderColorArgb,
                    borderWidthFraction = borderWidthFraction,
                    displayName = label
                )
                stockCatalog.add(custom)
                selectedQueue.add(custom)
                showHexPicker = false
            },
            onDismiss = { showHexPicker = false }
        )
    }
}
