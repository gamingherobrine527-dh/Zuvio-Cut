package com.example.ui.editor

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.CaptionTemplatePreset
import com.example.data.FontLoadState
import com.example.data.RemoteCaptionCard
import com.example.data.RemoteCaptionCatalog
import com.example.data.RemoteCaptionCategory
import com.example.data.RemoteCaptionImageLoader
import com.example.data.RemoteFontManager
import com.example.ui.components.PresetSelectionPurple
import com.example.ui.components.SelectedPresetEditOverlay
import kotlinx.coroutines.launch

@Composable
fun RemoteCaptionPreviewGrid(
    existingTemplates: List<CaptionTemplatePreset>,
    activeTemplateId: String?,
    onApplyPreset: (CaptionTemplatePreset) -> Unit,
    onFontLoadedForSelection: (localPath: String, displayName: String, cardId: String) -> Unit,
    onOpenEditPanel: () -> Unit,
    searchQuery: String = "",
    showSavedOnly: Boolean = false,
    bookmarkedIds: Set<String> = emptySet(),
    onToggleBookmark: ((String) -> Unit)? = null,
    onResetDefault: (() -> Unit)? = null,
    isDarkSurface: Boolean = false,
    fillAvailableHeight: Boolean = true,
    fixedGridHeightDp: Int = 320,
    leadingHeaderContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageLoader = remember(context) { RemoteCaptionImageLoader.get(context) }
    val fontStates by RemoteFontManager.fontStates.collectAsState()
    val remoteFonts by RemoteFontManager.fonts.collectAsState()

    var selectedCategory by remember { mutableStateOf(RemoteCaptionCategory.ENGLISH) }
    var lastRequestedCardId by remember { mutableStateOf<String?>(null) }

    // Fetch fonts/fonts.json once on open to map clean display names (ignores .otf)
    LaunchedEffect(Unit) {
        RemoteFontManager.ensureManifestLoaded(context)
    }

    val allEnglish = remember(context) { RemoteCaptionCatalog.getCards(context, RemoteCaptionCategory.ENGLISH) }
    val allHindi = remember(context) { RemoteCaptionCatalog.getCards(context, RemoteCaptionCategory.HINDI) }
    val allShow = remember(context) { RemoteCaptionCatalog.getCards(context, RemoteCaptionCategory.ANIMATED_SHOW) }

    val cardsForCategory = when (selectedCategory) {
        RemoteCaptionCategory.ENGLISH -> allEnglish
        RemoteCaptionCategory.HINDI -> allHindi
        RemoteCaptionCategory.ANIMATED_SHOW -> allShow
    }

    val filteredCards = remember(cardsForCategory, allEnglish, allHindi, allShow, searchQuery, showSavedOnly, bookmarkedIds) {
        val base = if (showSavedOnly) {
            (allEnglish + allHindi + allShow).filter { it.id in bookmarkedIds }
        } else {
            cardsForCategory
        }
        val q = searchQuery.trim()
        if (q.isBlank()) base
        else base.filter {
            it.displayName.contains(q, ignoreCase = true) ||
                it.rawKey.contains(q, ignoreCase = true)
        }
    }

    val englishGridState = rememberLazyGridState()
    val hindiGridState = rememberLazyGridState()
    val showGridState = rememberLazyGridState()
    val savedGridState = rememberLazyGridState()
    val activeGridState = when {
        showSavedOnly -> savedGridState
        selectedCategory == RemoteCaptionCategory.ENGLISH -> englishGridState
        selectedCategory == RemoteCaptionCategory.HINDI -> hindiGridState
        else -> showGridState
    }

    // Shared shimmer animation across visible loading tiles
    val shimmerTransition = rememberInfiniteTransition(label = "webp_skeleton_shimmer")
    val shimmerOffset by shimmerTransition.animateFloat(
        initialValue = -400f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val shimmerBase = if (isDarkSurface) Color(0xFF1F2330) else Color(0xFFE5E7EB)
    val shimmerHighlight = if (isDarkSurface) Color(0xFF31374A) else Color(0xFFF3F4F6)
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(shimmerBase, shimmerHighlight, shimmerBase),
        start = Offset(shimmerOffset, 0f),
        end = Offset(shimmerOffset + 320f, 180f)
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Categorized Remote Tabs: English | Hindi | Animated / Show
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteCaptionCategory.entries.forEach { cat ->
                val count = when (cat) {
                    RemoteCaptionCategory.ENGLISH -> allEnglish.size
                    RemoteCaptionCategory.HINDI -> allHindi.size
                    RemoteCaptionCategory.ANIMATED_SHOW -> allShow.size
                }
                val isSelected = !showSavedOnly && selectedCategory == cat
                Surface(
                    onClick = { selectedCategory = cat },
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) PresetSelectionPurple else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (isSelected) null else BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("remote_caption_tab_${cat.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (cat == RemoteCaptionCategory.ANIMATED_SHOW) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else PresetSelectionPurple,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = count.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) Color.White.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSelected) Color.White.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        if (leadingHeaderContent != null) {
            leadingHeaderContent()
        }

        // Subtle font manifest status line when fonts are actively loading
        val activeFontDownloads = fontStates.values.count { it is FontLoadState.Downloading }
        if (activeFontDownloads > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.6.dp,
                    color = PresetSelectionPurple
                )
                Text(
                    text = "Loading caption font on demand...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val gridHeightMod = if (fillAvailableHeight) {
            Modifier.weight(1f)
        } else {
            Modifier.height(fixedGridHeightDp.dp)
        }

        if (filteredCards.isEmpty()) {
            Box(
                modifier = gridHeightMod
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = if (showSavedOnly) "No bookmarked remote caption cards yet."
                        else "No caption cards match \"$searchQuery\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = activeGridState,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = gridHeightMod
                    .fillMaxWidth()
                    .testTag("remote_captions_webp_grid")
            ) {
                if (onResetDefault != null && !showSavedOnly && searchQuery.isBlank()) {
                    item(key = "remote_cap_default_reset") {
                        val isDefault = activeTemplateId == null
                        Surface(
                            onClick = onResetDefault,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isDefault) 2.2.dp else 1.dp,
                                color = if (isDefault) PresetSelectionPurple else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .testTag("remote_caption_default_reset")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset to default caption style",
                                    tint = if (isDefault) PresetSelectionPurple else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Default Style",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDefault) PresetSelectionPurple else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                items(filteredCards, key = { it.id }) { card ->
                    val isSelected = activeTemplateId == card.id
                    val isBookmarked = card.id in bookmarkedIds
                    val fontState = fontStates[card.recommendedFontFile]
                    val isThisFontLoading = fontState is FontLoadState.Downloading && lastRequestedCardId == card.id
                    val resolvedFontLabel = remember(card.recommendedFontFile, remoteFonts) {
                        RemoteFontManager.resolveDisplayName(context, card.recommendedFontFile)
                    }

                    RemoteCaptionWebpCard(
                        card = card,
                        fontLabel = resolvedFontLabel,
                        isSelected = isSelected,
                        isBookmarked = isBookmarked,
                        isFontDownloading = isThisFontLoading,
                        showBookmarkButton = onToggleBookmark != null,
                        shimmerBrush = shimmerBrush,
                        imageLoader = imageLoader,
                        onSelect = {
                            lastRequestedCardId = card.id
                            val cachedPath = RemoteFontManager.getCachedFontPath(context, card.recommendedFontFile)
                            val cachedName = RemoteFontManager.resolveDisplayName(context, card.recommendedFontFile)
                            val preset = RemoteCaptionCatalog.resolvePresetForCard(
                                card = card,
                                existingTemplates = existingTemplates,
                                cachedFontPath = cachedPath,
                                cachedFontName = if (cachedPath != null) cachedName else null
                            )
                            onApplyPreset(preset)

                            // Load .ttf font dynamically on demand if not yet cached
                            if (cachedPath == null) {
                                scope.launch {
                                    RemoteFontManager.ensureFontCached(context, card.recommendedFontFile)
                                        .onSuccess { (path, displayName) ->
                                            if (lastRequestedCardId == card.id) {
                                                onFontLoadedForSelection(path, displayName, card.id)
                                            }
                                        }
                                }
                            }
                        },
                        onEditClick = onOpenEditPanel,
                        onToggleBookmark = { onToggleBookmark?.invoke(card.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoteCaptionWebpCard(
    card: RemoteCaptionCard,
    fontLabel: String,
    isSelected: Boolean,
    isBookmarked: Boolean,
    isFontDownloading: Boolean,
    showBookmarkButton: Boolean,
    shimmerBrush: Brush,
    imageLoader: coil.ImageLoader,
    onSelect: () -> Unit,
    onEditClick: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val context = LocalContext.current
    var retryNonce by remember(card.id) { mutableIntStateOf(0) }

    val imageRequest = remember(card.fullUrl, retryNonce) {
        ImageRequest.Builder(context)
            .data(card.fullUrl)
            .memoryCacheKey("${card.fullUrl}#$retryNonce")
            .diskCacheKey(card.fullUrl)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isSelected) 2.2.dp else 1.dp,
            color = if (isSelected) PresetSelectionPurple else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .testTag("remote_caption_card_${card.id}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Dark studio mini-stage so bright/neon WebP captions read crisply in Light & Dark Mode
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .padding(start = 4.dp, end = 4.dp, top = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF121218))
            ) {
                SubcomposeAsyncImage(
                    model = imageRequest,
                    imageLoader = imageLoader,
                    contentDescription = card.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    loading = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(shimmerBrush)
                        )
                    },
                    error = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { retryNonce++ }
                                .testTag("remote_caption_retry_${card.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudOff,
                                    contentDescription = "Retry loading preview",
                                    tint = Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Tap to retry",
                                    fontSize = 9.sp,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                )

                // Category Badge (EN / HI / LIVE)
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = if (card.category == RemoteCaptionCategory.ANIMATED_SHOW) {
                        PresetSelectionPurple.copy(alpha = 0.90f)
                    } else {
                        Color(0xB80A0D16)
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                ) {
                    Text(
                        text = card.category.badge,
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }

                // On-demand font download spinner badge
                if (isFontDownloading) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC0A0D16),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(4.dp)
                                .size(12.dp),
                            strokeWidth = 1.8.dp,
                            color = Color.White
                        )
                    }
                }

                // Optional Bookmark toggle button (used in Text Edit Drawer)
                if (showBookmarkButton && !isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f))
                            .clickable(onClick = onToggleBookmark)
                            .testTag("remote_caption_bookmark_${card.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark caption card",
                            tint = if (isBookmarked) Color(0xFFFACC15) else Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                // Active-selection translucent black scrim (rgba(0,0,0,0.45)) + Rise edit/sliders icon
                if (isSelected) {
                    SelectedPresetEditOverlay(
                        onEditClick = onEditClick,
                        testTag = "remote_caption_card_${card.id}_edit_overlay",
                        contentDescription = "Customize caption timing and style"
                    )
                }
            }

            // Friendly title + mapped font display name from fonts.json
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = card.displayName,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) PresetSelectionPurple else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = fontLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
