package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.data.CachedAssetEntity
import com.example.data.RemoteAssetItem
import com.example.model.AnimatedFrameConfig
import com.example.model.AnimatedStickerType
import com.example.model.ApiKeySettings
import com.example.model.BlendModeOption
import com.example.model.MotionOverlayPreset
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import com.example.ui.components.AnimatedFramesShopContent
import com.example.ui.components.CachedCheckBadge
import com.example.ui.components.ProBadgeChip
import com.example.ui.components.ShimmerBox
import com.example.ui.components.SkeletonAssetCard
import com.example.viewmodel.AssetsHubUiState

@Composable
fun AssetsAndStickersTab(
    hubState: AssetsHubUiState,
    apiKeys: ApiKeySettings,
    cachedAssets: List<CachedAssetEntity>,
    columns: Int,
    onSearchGiphy: (String) -> Unit,
    onSearchOverlays: (String, String) -> Unit,
    onLoadCustomCdn: (String) -> Unit,
    onAddBuiltInSticker: (AnimatedStickerType) -> Unit,
    onAddBuiltInOverlay: (MotionOverlayPreset, BlendModeOption) -> Unit,
    onInsertRemoteAsset: (RemoteAssetItem, BlendModeOption) -> Unit,
    onInsertCachedAsset: (CachedAssetEntity, BlendModeOption) -> Unit,
    onOpenApiKeySettings: () -> Unit,
    initialSubTab: Int = 0,
    onOpenAiAvatars: (() -> Unit)? = null,
    favoriteFrameIds: Set<String> = emptySet(),
    hasSelectedPipTarget: Boolean = false,
    selectedPipLabel: String? = null,
    onToggleFavoriteFrame: (String) -> Unit = {},
    onAddAnimatedFrame: ((AnimatedFrameConfig, Boolean) -> Unit)? = null,
    onOpenProUpgradeForFrames: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // 0: Stickers & GIPHY, 1: Motion Overlays, 2: Animated Frames Shop, 3: Custom CDN
    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 3)) }
    val cachedMap = remember(cachedAssets) { cachedAssets.associateBy { it.assetId } }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            listOf("Stickers", "Overlays", "Frames", "CDN").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 4),
                    modifier = Modifier.testTag("assets_subtab_$idx")
                ) {
                    Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (subTab == 1 && onOpenAiAvatars != null) {
            Surface(
                onClick = onOpenAiAvatars,
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF59E0B).copy(alpha = 0.11f),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("overlay_tab_ai_avatars_pro_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FaceRetouchingNatural,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "AI Avatars (Talking Presenter)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Animated lip-sync overlay + voice • Free Demo ready",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Open AI Talking Avatars",
                        tint = Color(0xFFD97706),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        when (subTab) {
            0 -> StickersAndGiphySection(
                hubState = hubState,
                apiKeys = apiKeys,
                cachedAssets = cachedAssets,
                cachedMap = cachedMap,
                columns = columns,
                onSearchGiphy = onSearchGiphy,
                onAddBuiltInSticker = onAddBuiltInSticker,
                onInsertRemoteAsset = { onInsertRemoteAsset(it, BlendModeOption.NORMAL) },
                onInsertCachedAsset = { onInsertCachedAsset(it, BlendModeOption.NORMAL) },
                onOpenApiKeySettings = onOpenApiKeySettings
            )

            1 -> MotionOverlaysSection(
                hubState = hubState,
                apiKeys = apiKeys,
                cachedMap = cachedMap,
                columns = columns,
                onSearchOverlays = onSearchOverlays,
                onAddBuiltInOverlay = onAddBuiltInOverlay,
                onInsertRemoteAsset = onInsertRemoteAsset,
                onOpenApiKeySettings = onOpenApiKeySettings
            )

            2 -> AnimatedFramesShopContent(
                favoriteFrameIds = favoriteFrameIds,
                hasSelectedPipTarget = hasSelectedPipTarget,
                selectedPipLabel = selectedPipLabel,
                onToggleFavorite = onToggleFavoriteFrame,
                onAddFrameToTimeline = onAddAnimatedFrame,
                onOpenProUpgrade = onOpenProUpgradeForFrames,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
            )

            3 -> CustomCdnManifestSection(
                hubState = hubState,
                initialUrl = apiKeys.lastCustomCdnUrl,
                cachedMap = cachedMap,
                columns = columns,
                onLoadCustomCdn = onLoadCustomCdn,
                onInsertRemoteAsset = { item ->
                    val blend = runCatching { BlendModeOption.valueOf(item.defaultBlend) }
                        .getOrDefault(BlendModeOption.SCREEN)
                    onInsertRemoteAsset(item, blend)
                }
            )
        }
    }
}

@Composable
private fun StickersAndGiphySection(
    hubState: AssetsHubUiState,
    apiKeys: ApiKeySettings,
    cachedAssets: List<CachedAssetEntity>,
    cachedMap: Map<String, CachedAssetEntity>,
    columns: Int,
    onSearchGiphy: (String) -> Unit,
    onAddBuiltInSticker: (AnimatedStickerType) -> Unit,
    onInsertRemoteAsset: (RemoteAssetItem) -> Unit,
    onInsertCachedAsset: (CachedAssetEntity) -> Unit,
    onOpenApiKeySettings: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("Hot") }
    val categories = listOf("Saved", "Hot", "Emoji", "Arrows", "Audio Waveforms")

    LaunchedEffect(apiKeys.giphyApiKey) {
        if (apiKeys.giphyApiKey.isNotBlank() && hubState.remoteStickers.isEmpty()) {
            onSearchGiphy("")
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search stickers or GIPHY...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("stickers_search_input")
            )
            Button(
                onClick = { onSearchGiphy(query) },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier.height(52.dp).testTag("stickers_giphy_search_btn")
            ) {
                Text("GIPHY", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        // Category pills ("Saved", "Hot", "Emoji", "Arrows", "Audio Waveforms")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(cat, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("sticker_cat_${cat.lowercase().replace(" ", "_")}")
                )
            }
        }

        if (apiKeys.giphyApiKey.isBlank()) {
            ApiKeyBanner(
                message = "Built-in animated stickers ready! Add an optional GIPHY API key for live GIPHY search.",
                onConfigure = onOpenApiKeySettings
            )
        } else if (hubState.stickerError != null) {
            Text(
                text = hubState.stickerError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns.coerceAtLeast(2)),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (selectedCat == "Saved") {
                val savedStickers = cachedAssets.filter { it.kind == "sticker" || it.kind == "cdn_item" }
                if (savedStickers.isEmpty()) {
                    item {
                        EmptyCacheHint("Tap any remote GIPHY or CDN sticker to cache it offline here.")
                    }
                } else {
                    items(savedStickers, key = { it.assetId }) { cached ->
                        RemoteAssetCard(
                            title = cached.title,
                            subtitle = cached.source.uppercase(),
                            thumbnailUrl = cached.thumbnailUrl ?: cached.localPath,
                            isCached = true,
                            isDownloading = false,
                            onClick = { onInsertCachedAsset(cached) }
                        )
                    }
                }
            } else {
                // Built-in animated Canvas stickers filtered by category & query
                val builtIn = AnimatedStickerType.entries.filter { st ->
                    val catMatch = st.category.equals(selectedCat, ignoreCase = true)
                    val qMatch = query.isBlank() ||
                        st.label.contains(query, ignoreCase = true) ||
                        st.category.contains(query, ignoreCase = true)
                    catMatch && qMatch
                }
                items(builtIn, key = { it.name }) { sticker ->
                    BuiltInStickerCard(
                        sticker = sticker,
                        onClick = { onAddBuiltInSticker(sticker) }
                    )
                }

                // Shimmer skeleton cards while fetching GIPHY
                if (hubState.isLoadingStickers) {
                    items(4) { SkeletonAssetCard(aspectRatio = 1f) }
                } else {
                    items(hubState.remoteStickers, key = { it.id }) { item ->
                        RemoteAssetCard(
                            title = item.title,
                            subtitle = "GIPHY",
                            thumbnailUrl = item.thumbnailUrl,
                            isCached = cachedMap.containsKey(item.id),
                            isDownloading = item.id in hubState.downloadingAssetIds,
                            onClick = { onInsertRemoteAsset(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MotionOverlaysSection(
    hubState: AssetsHubUiState,
    apiKeys: ApiKeySettings,
    cachedMap: Map<String, CachedAssetEntity>,
    columns: Int,
    onSearchOverlays: (String, String) -> Unit,
    onAddBuiltInOverlay: (MotionOverlayPreset, BlendModeOption) -> Unit,
    onInsertRemoteAsset: (RemoteAssetItem, BlendModeOption) -> Unit,
    onOpenApiKeySettings: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedBlend by remember { mutableStateOf(BlendModeOption.SCREEN) }
    var provider by remember { mutableStateOf("pexels") }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Insert Blend Mode Selector (Screen / Multiply / Normal — also editable anytime in Clip Inspector!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text("Blend:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            BlendModeOption.entries.forEach { mode ->
                FilterChip(
                    selected = selectedBlend == mode,
                    onClick = { selectedBlend = mode },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("overlay_insert_blend_${mode.name.lowercase()}")
                )
            }
        }

        // Pexels / Pixabay search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search light leaks, bokeh, particles...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("overlays_search_input")
            )
            Button(
                onClick = { onSearchOverlays(query, provider) },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(52.dp).testTag("overlays_remote_search_btn")
            ) {
                Text(if (provider == "pexels") "Pexels" else "Pixabay", style = MaterialTheme.typography.labelMedium)
            }
        }

        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = provider == "pexels",
                onClick = { provider = "pexels" },
                label = { Text("Pexels API") }
            )
            FilterChip(
                selected = provider == "pixabay",
                onClick = { provider = "pixabay" },
                label = { Text("Pixabay API") }
            )
        }

        if ((provider == "pexels" && apiKeys.pexelsApiKey.isBlank()) ||
            (provider == "pixabay" && apiKeys.pixabayApiKey.isBlank())
        ) {
            ApiKeyBanner(
                message = "Built-in Motion Overlays work offline! Add a Pexels or Pixabay key for stock overlays.",
                onConfigure = onOpenApiKeySettings
            )
        } else if (hubState.overlayError != null) {
            Text(
                text = hubState.overlayError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns.coerceAtLeast(2)),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            val builtIns = MotionOverlayPreset.entries.filter {
                query.isBlank() || it.label.contains(query, ignoreCase = true) || it.subtitle.contains(query, ignoreCase = true)
            }
            items(builtIns, key = { it.name }) { preset ->
                BuiltInMotionOverlayCard(
                    preset = preset,
                    activeBlend = selectedBlend,
                    onClick = { onAddBuiltInOverlay(preset, selectedBlend) }
                )
            }

            if (hubState.isLoadingOverlays) {
                items(4) { SkeletonAssetCard(aspectRatio = 1.25f) }
            } else {
                items(hubState.remoteOverlays, key = { it.id }) { item ->
                    RemoteAssetCard(
                        title = item.title,
                        subtitle = "${item.source.uppercase()} • ${selectedBlend.label}",
                        thumbnailUrl = item.thumbnailUrl,
                        isCached = cachedMap.containsKey(item.id),
                        isDownloading = item.id in hubState.downloadingAssetIds,
                        onClick = { onInsertRemoteAsset(item, selectedBlend) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomCdnManifestSection(
    hubState: AssetsHubUiState,
    initialUrl: String,
    cachedMap: Map<String, CachedAssetEntity>,
    columns: Int,
    onLoadCustomCdn: (String) -> Unit,
    onInsertRemoteAsset: (RemoteAssetItem) -> Unit
) {
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Custom CDN Manifest (GitHub / jsDelivr / Cloudflare R2)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Paste any HTTPS manifest.json URL to lazy-load custom LUTs, Hindi fonts, VFX overlays, or meme sticker packs and cache tapped files on device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://cdn.jsdelivr.net/gh/.../manifest.json") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("custom_cdn_url_input")
                )
                Button(
                    onClick = { onLoadCustomCdn(urlInput) },
                    enabled = !hubState.isLoadingCdn && urlInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("custom_cdn_load_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (hubState.isLoadingCdn) "Fetching manifest..." else "Load CDN Manifest")
                }
                if (hubState.cdnError != null) {
                    Text(
                        text = hubState.cdnError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (hubState.isLoadingCdn) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns.coerceAtLeast(2)),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(4) { SkeletonAssetCard() }
            }
        } else {
            val pack = hubState.customCdnPack
            if (pack != null) {
                Text(
                    text = "${pack.packName} (${pack.items.size} items)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns.coerceAtLeast(2)),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(pack.items, key = { it.id }) { item ->
                        RemoteAssetCard(
                            title = item.title,
                            subtitle = item.kind.uppercase(),
                            thumbnailUrl = item.thumbnailUrl,
                            isCached = cachedMap.containsKey(item.id),
                            isDownloading = item.id in hubState.downloadingAssetIds,
                            onClick = { onInsertRemoteAsset(item) }
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Expected JSON format:\n{ \"name\": \"My Pack\", \"items\": [ { \"id\": \"1\", \"title\": \"Neon Spark\", \"type\": \"sticker|overlay|audio|lut|font\", \"url\": \"https://...\" } ] }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BuiltInStickerCard(
    sticker: AnimatedStickerType,
    onClick: () -> Unit
) {
    val accent = Color(sticker.accentHex)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().testTag("builtin_sticker_${sticker.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.08f)))),
                contentAlignment = Alignment.Center
            ) {
                val icon = when (sticker.category) {
                    "Hot" -> Icons.Rounded.TrendingUp
                    "Audio Waveforms" -> Icons.Rounded.GraphicEq
                    "Arrows" -> Icons.Rounded.AutoAwesome
                    else -> Icons.Rounded.EmojiEmotions
                }
                Icon(icon, contentDescription = sticker.label, tint = accent, modifier = Modifier.size(32.dp))
                CachedCheckBadge(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
            }
            Text(
                text = sticker.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Animated • ${sticker.category}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BuiltInMotionOverlayCard(
    preset: MotionOverlayPreset,
    activeBlend: BlendModeOption,
    onClick: () -> Unit
) {
    val accent = Color(preset.accentHex)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("builtin_overlay_${preset.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0F172A), accent.copy(alpha = 0.85f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                CachedCheckBadge(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                ) {
                    Text(
                        text = activeBlend.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Text(preset.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(preset.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun RemoteAssetCard(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    isCached: Boolean,
    isDownloading: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(
            width = if (isCached) 1.5.dp else 1.dp,
            color = if (isCached) Color(0xFF10B981) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (!thumbnailUrl.isNullOrBlank()) {
                    SubcomposeAsyncImage(
                        model = thumbnailUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        loading = { ShimmerBox(modifier = Modifier.fillMaxSize(), cornerRadius = 10.dp) },
                        error = {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }

                if (isDownloading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp, color = Color.White)
                    }
                } else if (isCached) {
                    CachedCheckBadge(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun ApiKeyBanner(
    message: String,
    onConfigure: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onConfigure,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Keys", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun EmptyCacheHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp)
    )
}
