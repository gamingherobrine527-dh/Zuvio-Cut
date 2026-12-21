package com.example.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.ZuvioDraggableBottomSheet
import com.example.data.CachedAssetEntity
import com.example.data.RemoteAssetItem
import com.example.data.SavedAudioEntity
import com.example.data.TemplatePrefEntity
import com.example.data.VideoTemplatePreset
import com.example.engine.FrameCompositor
import com.example.model.AnimatedFrameConfig
import com.example.model.AnimatedStickerType
import com.example.model.ApiKeySettings
import com.example.model.BlendModeOption
import com.example.model.MotionOverlayPreset
import com.example.ui.templates.VideoTemplatesBrowser
import com.example.viewmodel.AssetsHubUiState

@Composable
fun AssetsAudioTemplatesModal(
    hubState: AssetsHubUiState,
    apiKeys: ApiKeySettings,
    cachedAssets: List<CachedAssetEntity>,
    savedAudioList: List<SavedAudioEntity>,
    videoTemplates: List<VideoTemplatePreset>,
    templatePrefs: Map<String, TemplatePrefEntity>,
    activeTemplateId: String?,
    activeTemplateName: String?,
    compositor: FrameCompositor,
    onSearchGiphy: (String) -> Unit,
    onSearchOverlays: (String, String) -> Unit,
    onSearchRemoteAudio: (String, String) -> Unit,
    onLoadCustomCdn: (String) -> Unit,
    onAddBuiltInSticker: (AnimatedStickerType) -> Unit,
    onAddBuiltInOverlay: (MotionOverlayPreset, BlendModeOption) -> Unit,
    onInsertRemoteAsset: (RemoteAssetItem, BlendModeOption) -> Unit,
    onInsertCachedAsset: (CachedAssetEntity, BlendModeOption) -> Unit,
    onExtractAudioFromVideo: (android.net.Uri) -> Unit,
    onStartVoiceRecord: () -> Unit,
    onStopVoiceRecord: () -> Unit,
    onCancelVoiceRecord: () -> Unit,
    onInsertSavedAudio: (SavedAudioEntity) -> Unit,
    onDeleteSavedAudio: (String) -> Unit,
    onToggleAudition: (String, String) -> Unit,
    onStopAudition: () -> Unit,
    onUseTemplate: (VideoTemplatePreset) -> Unit,
    onToggleTemplateBookmark: (String) -> Unit,
    onToggleTemplateBlock: (String) -> Unit,
    onStripActiveTemplate: () -> Unit,
    onSaveApiKeys: (String, String, String, String) -> Unit,
    initialTopTab: Int = 0,
    initialAssetsSubTab: Int = 0,
    onExpandAudioMixer: (() -> Unit)? = null,
    onOpenAiTts: (() -> Unit)? = null,
    onOpenAiAvatars: (() -> Unit)? = null,
    favoriteFrameIds: Set<String> = emptySet(),
    hasSelectedPipTarget: Boolean = false,
    selectedPipLabel: String? = null,
    onToggleFavoriteFrame: (String) -> Unit = {},
    onAddAnimatedFrame: ((AnimatedFrameConfig, Boolean) -> Unit)? = null,
    onOpenProUpgradeForFrames: () -> Unit = {},
    applyNavigationBarsPadding: Boolean = false,
    onDismiss: () -> Unit
) {
    var topTab by remember(initialTopTab) { mutableIntStateOf(initialTopTab.coerceIn(0, 2)) } // 0: Assets & Stickers, 1: Sounds & Audio, 2: Templates
    var showApiKeysDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            onStopAudition()
            if (hubState.isVoiceRecording) onCancelVoiceRecord()
        }
    }

    ZuvioDraggableBottomSheet(
        onDismiss = onDismiss,
        title = "Assets, Audio & Templates",
        subtitle = "Zero-bloat lazy loading • Cached locally (${cachedAssets.size})",
        titleAccent = MaterialTheme.colorScheme.onSurface,
        sheetTestTag = "assets_audio_draggable_sheet",
        applyNavigationBarsPadding = applyNavigationBarsPadding,
        headerActions = {
            IconButton(
                onClick = { showApiKeysDialog = true },
                modifier = Modifier.testTag("assets_hub_api_keys_btn")
            ) {
                Icon(
                    Icons.Rounded.Key,
                    contentDescription = "Optional API Keys Settings",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) { onCollapseIfExpanded, _, dismissSheet ->
        // 3 Top-Level Hub Tabs
        TabRow(selectedTabIndex = topTab) {
            Tab(
                selected = topTab == 0,
                onClick = { topTab = 0 },
                text = { Text("Assets", maxLines = 1) },
                icon = { Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("hub_tab_assets")
            )
            Tab(
                selected = topTab == 1,
                onClick = { topTab = 1 },
                text = { Text("Audio", maxLines = 1) },
                icon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("hub_tab_audio")
            )
            Tab(
                selected = topTab == 2,
                onClick = { topTab = 2 },
                text = { Text("Templates", maxLines = 1) },
                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("hub_tab_templates")
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val columns = if (maxWidth >= 600.dp) 3 else 2

            when (topTab) {
                0 -> AssetsAndStickersTab(
                    hubState = hubState,
                    apiKeys = apiKeys,
                    cachedAssets = cachedAssets,
                    columns = columns,
                    onSearchGiphy = onSearchGiphy,
                    onSearchOverlays = onSearchOverlays,
                    onLoadCustomCdn = onLoadCustomCdn,
                    onAddBuiltInSticker = { sticker ->
                        onAddBuiltInSticker(sticker)
                        onCollapseIfExpanded()
                    },
                    onAddBuiltInOverlay = { overlay, blend ->
                        onAddBuiltInOverlay(overlay, blend)
                        onCollapseIfExpanded()
                    },
                    onInsertRemoteAsset = { item, blend ->
                        onInsertRemoteAsset(item, blend)
                        onCollapseIfExpanded()
                    },
                    onInsertCachedAsset = { cached, blend ->
                        onInsertCachedAsset(cached, blend)
                        onCollapseIfExpanded()
                    },
                    onOpenApiKeySettings = { showApiKeysDialog = true },
                    initialSubTab = initialAssetsSubTab,
                    onOpenAiAvatars = onOpenAiAvatars?.let { openAv ->
                        {
                            dismissSheet()
                            openAv()
                        }
                    },
                    favoriteFrameIds = favoriteFrameIds,
                    hasSelectedPipTarget = hasSelectedPipTarget,
                    selectedPipLabel = selectedPipLabel,
                    onToggleFavoriteFrame = onToggleFavoriteFrame,
                    onAddAnimatedFrame = onAddAnimatedFrame?.let { addFrame ->
                        { cfg, wrapPip ->
                            addFrame(cfg, wrapPip)
                            onCollapseIfExpanded()
                        }
                    },
                    onOpenProUpgradeForFrames = {
                        dismissSheet()
                        onOpenProUpgradeForFrames()
                    }
                )

                1 -> SoundsAndAudioTab(
                    hubState = hubState,
                    apiKeys = apiKeys,
                    cachedAssets = cachedAssets,
                    savedAudioList = savedAudioList,
                    onSearchRemoteAudio = onSearchRemoteAudio,
                    onInsertRemoteAudio = { item ->
                        onInsertRemoteAsset(item, BlendModeOption.NORMAL)
                        onCollapseIfExpanded()
                    },
                    onExtractAudioFromVideo = { uri ->
                        onExtractAudioFromVideo(uri)
                        onCollapseIfExpanded()
                    },
                    onStartVoiceRecord = onStartVoiceRecord,
                    onStopVoiceRecord = onStopVoiceRecord,
                    onCancelVoiceRecord = onCancelVoiceRecord,
                    onInsertSavedAudio = { saved ->
                        onInsertSavedAudio(saved)
                        onCollapseIfExpanded()
                    },
                    onDeleteSavedAudio = onDeleteSavedAudio,
                    onToggleAudition = onToggleAudition,
                    onOpenApiKeySettings = { showApiKeysDialog = true },
                    onExpandAudioMixer = onExpandAudioMixer?.let { expand ->
                        {
                            dismissSheet()
                            expand()
                        }
                    },
                    onOpenAiTts = onOpenAiTts?.let { openTts ->
                        {
                            dismissSheet()
                            openTts()
                        }
                    }
                )

                2 -> VideoTemplatesBrowser(
                    templates = videoTemplates,
                    templatePrefs = templatePrefs,
                    compositor = compositor,
                    activeTemplateId = activeTemplateId,
                    activeTemplateName = activeTemplateName,
                    columns = columns,
                    onUseTemplate = { tpl ->
                        onUseTemplate(tpl)
                        dismissSheet()
                    },
                    onToggleBookmark = onToggleTemplateBookmark,
                    onToggleBlock = onToggleTemplateBlock,
                    onStripActiveTemplate = onStripActiveTemplate
                )
            }
        }
    }

    if (showApiKeysDialog) {
        ApiKeysSettingsDialog(
            apiKeys = apiKeys,
            onSave = { giphy, pexels, pixabay, freesound ->
                onSaveApiKeys(giphy, pexels, pixabay, freesound)
                showApiKeysDialog = false
            },
            onDismiss = { showApiKeysDialog = false }
        )
    }
}

@Composable
fun ApiKeysSettingsDialog(
    apiKeys: ApiKeySettings,
    onSave: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var giphy by remember(apiKeys.giphyApiKey) { mutableStateOf(apiKeys.giphyApiKey) }
    var pexels by remember(apiKeys.pexelsApiKey) { mutableStateOf(apiKeys.pexelsApiKey) }
    var pixabay by remember(apiKeys.pixabayApiKey) { mutableStateOf(apiKeys.pixabayApiKey) }
    var freesound by remember(apiKeys.freesoundApiKey) { mutableStateOf(apiKeys.freesoundApiKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Optional Remote API Keys") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Free Audius music and built-in packs work with zero keys. Optionally enter your own keys below to unlock live GIPHY, Pexels, Pixabay, and Freesound search (saved locally on device).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = giphy,
                    onValueChange = { giphy = it },
                    label = { Text("GIPHY API Key (Stickers)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("api_key_giphy_input")
                )
                OutlinedTextField(
                    value = pexels,
                    onValueChange = { pexels = it },
                    label = { Text("Pexels API Key (Motion Overlays)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("api_key_pexels_input")
                )
                OutlinedTextField(
                    value = pixabay,
                    onValueChange = { pixabay = it },
                    label = { Text("Pixabay API Key (Overlays)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("api_key_pixabay_input")
                )
                OutlinedTextField(
                    value = freesound,
                    onValueChange = { freesound = it },
                    label = { Text("Freesound API Key (SFX)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("api_key_freesound_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(giphy, pexels, pixabay, freesound) },
                modifier = Modifier.testTag("save_api_keys_btn")
            ) {
                Text("Save Keys")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
