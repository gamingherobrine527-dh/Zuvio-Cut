package com.example.ui.templates

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.TemplatePrefEntity
import com.example.data.VideoTemplateCatalog
import com.example.data.VideoTemplatePreset
import com.example.engine.FrameCompositor
import com.example.ui.components.ShimmerBox
import com.example.ui.dashboard.formatTimecode
import com.example.ui.theme.TimecodeTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Reusable Cloud Video Templates Browser shared by BOTH the Home Dashboard Templates tab
 * and the Editor's Assets Hub sheet.
 */
@Composable
fun VideoTemplatesBrowser(
    templates: List<VideoTemplatePreset>,
    templatePrefs: Map<String, TemplatePrefEntity>,
    compositor: FrameCompositor,
    activeTemplateId: String?,
    activeTemplateName: String?,
    columns: Int,
    onUseTemplate: (VideoTemplatePreset) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleBlock: (String) -> Unit,
    onStripActiveTemplate: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("For You") }
    var previewingTemplate by remember { mutableStateOf<VideoTemplatePreset?>(null) }

    val blockedIds = remember(templatePrefs) {
        templatePrefs.values.filter { it.isBlocked }.map { it.templateId }.toSet()
    }
    val savedIds = remember(templatePrefs) {
        templatePrefs.values.filter { it.isBookmarked }.map { it.templateId }.toSet()
    }

    val filtered = remember(templates, selectedCategory, searchQuery, blockedIds, savedIds) {
        templates.filter { tpl ->
            if (tpl.id in blockedIds) return@filter false
            val matchesCat = when (selectedCategory) {
                "For You" -> true
                "Saved" -> tpl.id in savedIds
                else -> tpl.category.equals(selectedCategory, ignoreCase = true)
            }
            val q = searchQuery.trim()
            val matchesQuery = q.isBlank() ||
                tpl.name.contains(q, ignoreCase = true) ||
                tpl.category.contains(q, ignoreCase = true) ||
                tpl.description.contains(q, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active Template Banner with 🚫 Remove Template action (when inside Editor)
        if (activeTemplateId != null && onStripActiveTemplate != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Active: ${activeTemplateName ?: "Template"}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onStripActiveTemplate,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("strip_active_template_button")
                    ) {
                        Icon(
                            Icons.Rounded.Block,
                            contentDescription = "Remove applied template",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Remove", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Live Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search Reels, Lyrics, Memes, Vlog templates...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .testTag("templates_search_input")
        )

        // Category Pills ("For You", "Lyrics", "Memes", "Intro", "Outro", "New Year", "Vlog", "Saved")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VideoTemplateCatalog.categories.forEach { cat ->
                val isSavedTab = cat == "Saved"
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    leadingIcon = if (isSavedTab) {
                        { Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(15.dp)) }
                    } else null,
                    label = {
                        Text(
                            text = if (isSavedTab && savedIds.isNotEmpty()) "Saved (${savedIds.size})" else cat,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    modifier = Modifier.testTag("template_cat_${cat.lowercase().replace(" ", "_")}")
                )
            }
        }

        // Hidden/Blocked restore helper
        if (blockedIds.isNotEmpty() && filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (selectedCategory == "Saved") "No bookmarked templates yet." else "No templates match this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { blockedIds.forEach { onToggleBlock(it) } }) {
                        Text("Restore ${blockedIds.size} hidden template(s)")
                    }
                }
            }
        } else if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedCategory == "Saved") {
                        "Tap the bookmark icon on any template card to save it here."
                    } else {
                        "No templates found for \"$searchQuery\"."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { tpl ->
                    TemplatePreviewCard(
                        template = tpl,
                        compositor = compositor,
                        isBookmarked = tpl.id in savedIds,
                        isApplied = tpl.id == activeTemplateId,
                        onTapPreview = { previewingTemplate = tpl },
                        onUseTemplate = { onUseTemplate(tpl) },
                        onToggleBookmark = { onToggleBookmark(tpl.id) },
                        onBlockOrRemove = {
                            if (tpl.id == activeTemplateId && onStripActiveTemplate != null) {
                                onStripActiveTemplate()
                            } else {
                                onToggleBlock(tpl.id)
                            }
                        }
                    )
                }
            }
        }
    }

    // Live Animated Template Preview Dialog
    previewingTemplate?.let { tpl ->
        LiveTemplatePreviewDialog(
            template = tpl,
            compositor = compositor,
            isBookmarked = tpl.id in savedIds,
            isApplied = tpl.id == activeTemplateId,
            onToggleBookmark = { onToggleBookmark(tpl.id) },
            onBlockOrRemove = {
                if (tpl.id == activeTemplateId && onStripActiveTemplate != null) {
                    onStripActiveTemplate()
                } else {
                    onToggleBlock(tpl.id)
                }
                previewingTemplate = null
            },
            onUseTemplate = {
                onUseTemplate(tpl)
                previewingTemplate = null
            },
            onDismiss = { previewingTemplate = null }
        )
    }
}

@Composable
private fun TemplatePreviewCard(
    template: VideoTemplatePreset,
    compositor: FrameCompositor,
    isBookmarked: Boolean,
    isApplied: Boolean,
    onTapPreview: () -> Unit,
    onUseTemplate: () -> Unit,
    onToggleBookmark: () -> Unit,
    onBlockOrRemove: () -> Unit
) {
    // Lazy skeleton preview: renders an offscreen thumbnail frame on demand so startup has zero bloat
    var thumbBitmap by remember(template.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(template.id) {
        val rendered = withContext(Dispatchers.Default) {
            val tl = VideoTemplateCatalog.buildStandaloneTimeline(template)
            val bmp = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            compositor.renderFrame(
                canvas = canvas,
                width = 240f,
                height = 320f,
                timeline = tl,
                playheadMs = 1350L
            )
            bmp
        }
        thumbBitmap = rendered
    }

    Surface(
        onClick = onTapPreview,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            width = if (isApplied) 2.dp else 1.dp,
            color = if (isApplied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("template_card_${template.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(template.accentStartArgb), Color(template.accentEndArgb))
                        )
                    )
            ) {
                val bmp = thumbBitmap
                if (bmp == null) {
                    ShimmerBox(modifier = Modifier.fillMaxSize(), cornerRadius = 0.dp)
                } else {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = template.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Top-left Clip Count badge ("1 Clip", "5 Clips")
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                        Text(
                            text = "${template.clipCount} ${if (template.clipCount == 1) "Clip" else "Clips"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Top-right Bookmark + 🚫 Remove/Block buttons
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = onToggleBookmark,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier.size(30.dp).testTag("bookmark_tpl_${template.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "Bookmark template",
                                tint = if (isBookmarked) Color(0xFFFBBF24) else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onBlockOrRemove,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier.size(30.dp).testTag("block_tpl_${template.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = if (isApplied) "Remove applied template" else "Block template",
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                // Center Play indicator
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Preview template", tint = Color.White)
                    }
                }

                // Bottom-right Duration badge
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = formatTimecode(template.durationMs),
                        style = TimecodeTextStyle,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${template.category} • ${template.aspectRatio.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Button(
                    onClick = onUseTemplate,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .testTag("use_tpl_${template.id}")
                ) {
                    Text(
                        text = if (isApplied) "Re-Apply" else "Use Template",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveTemplatePreviewDialog(
    template: VideoTemplatePreset,
    compositor: FrameCompositor,
    isBookmarked: Boolean,
    isApplied: Boolean,
    onToggleBookmark: () -> Unit,
    onBlockOrRemove: () -> Unit,
    onUseTemplate: () -> Unit,
    onDismiss: () -> Unit
) {
    val previewTimeline = remember(template.id) {
        VideoTemplateCatalog.buildStandaloneTimeline(template)
    }
    var playheadMs by remember(template.id) { mutableLongStateOf(0L) }
    var currentFrame by remember(template.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(template.id) {
        val bmp = Bitmap.createBitmap(360, 480, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        while (true) {
            withContext(Dispatchers.Default) {
                compositor.renderFrame(
                    canvas = canvas,
                    width = 360f,
                    height = 480f,
                    timeline = previewTimeline,
                    playheadMs = playheadMs
                )
            }
            currentFrame = bmp.copy(Bitmap.Config.ARGB_8888, false)
            delay(50L)
            playheadMs = (playheadMs + 50L) % previewTimeline.totalDurationMs.coerceAtLeast(1000L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(template.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${template.category} • ${template.clipCount} Clips • ${formatTimecode(template.durationMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0B0B0F)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = currentFrame
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Live template preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ShimmerBox(modifier = Modifier.fillMaxSize(), cornerRadius = 16.dp)
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "${formatTimecode(playheadMs)} / ${formatTimecode(template.durationMs)}",
                            style = TimecodeTextStyle,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = template.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = onBlockOrRemove,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = "Remove or Block", modifier = Modifier.size(18.dp))
                    }
                    Button(
                        onClick = onUseTemplate,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("preview_dialog_use_template")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isApplied) "Re-Apply Template" else "Use Template", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
