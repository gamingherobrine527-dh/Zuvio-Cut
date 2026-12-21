package com.example.ui.zuvio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FeedTemplateItem
import com.example.model.TemplateCollectionItem
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioDarkBorder
import com.example.ui.theme.ZuvioDarkCharcoal
import com.example.ui.theme.ZuvioDarkCyan
import com.example.ui.theme.ZuvioDarkObsidian
import com.example.ui.theme.ZuvioDarkSilver
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZuvioTemplatesTab(
    templates: List<FeedTemplateItem>,
    likedTemplateIds: Set<String>,
    collections: List<TemplateCollectionItem>,
    onUseTemplate: (FeedTemplateItem) -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSaveInCollection: (collectionId: String, templateId: String) -> Unit,
    onCreateCollection: (String) -> Unit,
    onOpenTemplateCloner: (prefillUrl: String?) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeCreatorShowcase by remember { mutableStateOf<String?>(null) }
    var saveSheetTemplate by remember { mutableStateOf<FeedTemplateItem?>(null) }
    var moreSheetTemplate by remember { mutableStateOf<FeedTemplateItem?>(null) }

    val filtered = remember(templates, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) templates
        else templates.filter { item ->
            item.title.lowercase().contains(q) ||
                item.creatorHandle.lowercase().contains(q) ||
                item.creatorName.lowercase().contains(q) ||
                item.tags.any { it.lowercase().contains(q) }
        }
    }

    val bgState = com.example.model.LocalZuvioBackgroundState.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (bgState.isCustomActive) Color.Transparent else ZuvioObsidian)
    ) {
        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No matching templates",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Try another keyword, #tag, @creator, or import a JSON template.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuvioSilverMuted
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { searchQuery = "" },
                    colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson)
                ) {
                    Text("Reset Search", color = Color.White)
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { filtered.size })
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = filtered[page]
                val isLiked = item.id in likedTemplateIds
                val isSaved = collections.any { item.id in it.templateIds }

                val reelPrefillUrl = "https://zuviocut.app/template/${item.id}?title=${Uri.encode(item.title)}&clips=${item.clipCount}"
                TemplateFeedFullCard(
                    item = item,
                    isLiked = isLiked,
                    likeCount = item.baseLikesCount + if (isLiked) 1 else 0,
                    isSaved = isSaved,
                    onTagClick = { tag -> searchQuery = tag },
                    onUseTemplate = { onUseTemplate(item) },
                    onCloneReel = { onOpenTemplateCloner(reelPrefillUrl) },
                    onOpenCreator = { activeCreatorShowcase = item.creatorHandle },
                    onToggleLike = { onToggleLike(item.id) },
                    onOpenSaveSheet = { saveSheetTemplate = item },
                    onOpenMoreSheet = { moreSheetTemplate = item }
                )
            }
        }

        // Clean Top Overlay Search Bar + Quick Tag Pills (No JSON icon in top-right)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(ZuvioObsidian.copy(alpha = 0.90f), Color.Transparent)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ZuvioCharcoal.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, ZuvioBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search templates",
                        tint = ZuvioSilverMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Search keyword, #tag, @creator...",
                                style = MaterialTheme.typography.bodySmall,
                                color = ZuvioSilverMuted
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("templates_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = ZuvioSilver,
                            unfocusedTextColor = ZuvioSilver
                        )
                    )
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = ZuvioSilverMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(listOf("#BeatSync", "#Lyrics", "#Vlog", "#3DText", "#Cinematic")) { quickTag ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { searchQuery = if (searchQuery == quickTag) "" else quickTag },
                        shape = RoundedCornerShape(20.dp),
                        color = if (searchQuery.equals(quickTag, true)) ZuvioCyan.copy(alpha = 0.22f) else ZuvioCharcoal.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, if (searchQuery.equals(quickTag, true)) ZuvioCyan else ZuvioBorder)
                    ) {
                        Text(
                            text = quickTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (searchQuery.equals(quickTag, true)) ZuvioCyan else ZuvioSilver,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }

    // 1. Creator Showcase Drawer
    activeCreatorShowcase?.let { handle ->
        val creatorTemplates = remember(templates, handle) {
            templates.filter { it.creatorHandle.equals(handle, ignoreCase = true) }
        }
        ModalBottomSheet(
            onDismissRequest = { activeCreatorShowcase = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ZuvioCharcoal,
            contentColor = ZuvioSilver
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ZuvioCrimson, ZuvioCyan))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = handle.removePrefix("@").take(2).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column {
                        Text(
                            text = creatorTemplates.firstOrNull()?.creatorName ?: handle,
                            style = MaterialTheme.typography.titleMedium,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$handle • ${creatorTemplates.size} local templates",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted
                        )
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(260.dp)
                ) {
                    items(creatorTemplates, key = { it.id }) { tpl ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    activeCreatorShowcase = null
                                    onUseTemplate(tpl)
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = ZuvioElevated,
                            border = BorderStroke(1.dp, ZuvioBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.title, style = MaterialTheme.typography.titleSmall, color = ZuvioSilver, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${formatDurationBrief(tpl.durationMs)} • ${tpl.clipCount} Clips • ${tpl.tags.joinToString(" ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZuvioSilverMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("Use", style = MaterialTheme.typography.labelMedium, color = ZuvioCrimsonBright, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // 2. Instagram-Style Save to Collection Bottom Sheet
    saveSheetTemplate?.let { tpl ->
        var newCollectionName by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { saveSheetTemplate = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ZuvioCharcoal,
            contentColor = ZuvioSilver
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Save to Collection",
                    style = MaterialTheme.typography.titleLarge,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Organize \"${tpl.title}\" in All Saved or custom collections",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuvioSilverMuted
                )

                collections.forEach { col ->
                    val savedInCol = tpl.id in col.templateIds
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleSaveInCollection(col.id, tpl.id) }
                            .testTag("collection_row_${col.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (savedInCol) ZuvioCrimson.copy(alpha = 0.16f) else ZuvioElevated,
                        border = BorderStroke(1.dp, if (savedInCol) ZuvioCrimson else ZuvioBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(col.name, style = MaterialTheme.typography.titleSmall, color = ZuvioSilver, fontWeight = FontWeight.SemiBold)
                                Text("${col.templateIds.size} saved", style = MaterialTheme.typography.bodySmall, color = ZuvioSilverMuted)
                            }
                            Icon(
                                imageVector = if (savedInCol) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (savedInCol) "Saved" else "Save here",
                                tint = if (savedInCol) ZuvioCrimsonBright else ZuvioSilverMuted
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newCollectionName,
                        onValueChange = { newCollectionName = it },
                        placeholder = { Text("New collection (e.g. Beat Sync)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZuvioCyan,
                            unfocusedBorderColor = ZuvioBorder,
                            focusedTextColor = ZuvioSilver,
                            unfocusedTextColor = ZuvioSilver
                        )
                    )
                    Button(
                        onClick = {
                            if (newCollectionName.isNotBlank()) {
                                onCreateCollection(newCollectionName.trim())
                                newCollectionName = ""
                            }
                        },
                        enabled = newCollectionName.isNotBlank(),
                        modifier = Modifier.height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ZuvioCyan)
                    ) {
                        Text("Create", color = ZuvioObsidian, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // 3. Three-Dots Share Sheet (Copy Link + Native Share)
    moreSheetTemplate?.let { tpl ->
        val shareLink = "https://zuviocut.app/template/${tpl.id}?title=${Uri.encode(tpl.title)}&clips=${tpl.clipCount}"
        ModalBottomSheet(
            onDismissRequest = { moreSheetTemplate = null },
            containerColor = ZuvioCharcoal,
            contentColor = ZuvioSilver
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Share \"${tpl.title}\"",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Zuvio Cut Template Link", shareLink))
                            onShowToast("Template link copied to clipboard")
                            moreSheetTemplate = null
                        }
                        .testTag("template_copy_link_action"),
                    shape = RoundedCornerShape(12.dp),
                    color = ZuvioElevated,
                    border = BorderStroke(1.dp, ZuvioBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Link", tint = ZuvioCyan)
                        Column {
                            Text("Copy Link", style = MaterialTheme.typography.titleSmall, color = ZuvioSilver, fontWeight = FontWeight.Bold)
                            Text(shareLink, style = MaterialTheme.typography.bodySmall, color = ZuvioSilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Zuvio Cut Template: ${tpl.title}")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Try this Zuvio Cut template: ${tpl.title} (${formatDurationBrief(tpl.durationMs)} • ${tpl.clipCount} Clips)\n$shareLink"
                                )
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Zuvio Cut Template"))
                            moreSheetTemplate = null
                        }
                        .testTag("template_native_share_action"),
                    shape = RoundedCornerShape(12.dp),
                    color = ZuvioElevated,
                    border = BorderStroke(1.dp, ZuvioBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share to apps", tint = ZuvioCrimsonBright)
                        Column {
                            Text("Share to WhatsApp, Instagram, Telegram...", style = MaterialTheme.typography.titleSmall, color = ZuvioSilver, fontWeight = FontWeight.Bold)
                            Text("Opens native Android share sheet", style = MaterialTheme.typography.bodySmall, color = ZuvioSilverMuted)
                        }
                    }
                }
            }
        }
    }

}

@Composable
private fun TemplateFeedFullCard(
    item: FeedTemplateItem,
    isLiked: Boolean,
    likeCount: Int,
    isSaved: Boolean,
    onTagClick: (String) -> Unit,
    onUseTemplate: () -> Unit,
    onCloneReel: () -> Unit,
    onOpenCreator: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenSaveSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit
) {
    val startColor = Color(item.preset?.accentStartArgb ?: 0xFFE11D48L)
    val endColor = Color(item.preset?.accentEndArgb ?: 0xFF0E7490L)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        startColor.copy(alpha = 0.55f),
                        ZuvioObsidian,
                        endColor.copy(alpha = 0.45f),
                        ZuvioObsidian
                    )
                )
            )
    ) {
        // Sleek, high-contrast "Clone" pill button centered cleanly at the top-middle of the active reel
        Surface(
            onClick = onCloneReel,
            shape = RoundedCornerShape(24.dp),
            color = Color(0xCC0F172A),
            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.34f)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 116.dp)
                .height(48.dp)
                .testTag("template_reel_clone_pill_${item.id}")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(ZuvioCrimson),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Clone this template or paste link",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = "Clone",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp
                )
            }
        }

        // Center kinetic reel preview stage
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ZuvioDarkObsidian.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, ZuvioDarkSilver.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ZuvioDarkCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = "${item.aspectRatio.label} • ${formatDurationBrief(item.durationMs)} • ${item.clipCount} Clips",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZuvioDarkSilver,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Text(
                text = item.preset?.captionLines?.firstOrNull() ?: item.title.uppercase(),
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )

            if (!item.preset?.description.isNullOrBlank()) {
                Text(
                    text = item.preset!!.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZuvioDarkSilver.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Bottom gradient scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, ZuvioDarkObsidian.copy(alpha = 0.94f))
                    )
                )
        )

        // Bottom-Left Metadata + Bold "Use template" button
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 84.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.creatorHandle,
                    style = MaterialTheme.typography.labelLarge,
                    color = ZuvioDarkCyan,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onOpenCreator)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ZuvioDarkCharcoal.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, ZuvioDarkBorder)
                ) {
                    Text(
                        text = "${formatDurationBrief(item.durationMs)} • ${item.clipCount} Clips",
                        style = MaterialTheme.typography.labelSmall,
                        color = ZuvioDarkSilver,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(item.tags) { tag ->
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelMedium,
                        color = ZuvioDarkSilver.copy(alpha = 0.9f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ZuvioDarkCharcoal.copy(alpha = 0.72f))
                            .clickable { onTagClick(tag) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Button(
                onClick = onUseTemplate,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("use_template_${item.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson),
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                Text(
                    text = "Use template",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Right-Side Vertical Action Stack (Creator Avatar, Like, Save, More •••)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Creator Profile Avatar
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(ZuvioCrimson, ZuvioDarkCyan)))
                    .border(2.dp, Color.White, CircleShape)
                    .clickable(onClick = onOpenCreator)
                    .testTag("template_creator_avatar_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.creatorHandle.removePrefix("@").take(2).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // 2. Like Heart
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable(onClick = onToggleLike)
                    .testTag("template_like_${item.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(ZuvioDarkCharcoal.copy(alpha = 0.8f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like template",
                        tint = if (isLiked) ZuvioCrimsonBright else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "$likeCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            // 3. Save Bookmark -> Collection Sheet
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable(onClick = onOpenSaveSheet)
                    .testTag("template_save_${item.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(ZuvioDarkCharcoal.copy(alpha = 0.8f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Save template to collection",
                        tint = if (isSaved) ZuvioDarkCyan else Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (isSaved) "Saved" else "Save",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }

            // 4. Three-Dots More Menu (Copy Link & Native Share)
            IconButton(
                onClick = onOpenMoreSheet,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("template_more_${item.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ZuvioDarkCharcoal.copy(alpha = 0.8f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More share options",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
