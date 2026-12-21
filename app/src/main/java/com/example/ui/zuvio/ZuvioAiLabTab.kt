package com.example.ui.zuvio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AiLabUiState
import com.example.model.AspectRatioPreset
import com.example.model.ExtensionAiEndpoint
import com.example.model.ExtensionEndpointKind
import com.example.model.GeneratedAssetItem
import com.example.model.GeneratedAssetType
import com.example.model.TtsLanguageOption
import com.example.model.UserAiKeyConfig
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted
import com.example.ui.theme.ZuvioWarningBg
import com.example.ui.theme.ZuvioWarningText
import java.io.File

@Composable
fun ZuvioAiLabTab(
    aiState: AiLabUiState,
    recentAssets: List<GeneratedAssetItem>,
    activeAiEndpoints: List<ExtensionAiEndpoint>,
    userAiKeys: UserAiKeyConfig,
    onSaveUserAiKeys: (UserAiKeyConfig) -> Unit,
    onClearUserAiKeys: () -> Unit,
    onQuickAddAiJsonUrl: (name: String, url: String) -> Unit,
    onGenerate: (
        mode: GeneratedAssetType,
        prompt: String,
        aspectRatio: AspectRatioPreset,
        language: TtsLanguageOption,
        endpointId: String?
    ) -> Unit,
    onAddAssetToTimeline: (GeneratedAssetItem) -> Unit,
    onDownloadAsset: (GeneratedAssetItem) -> Unit,
    onOpenExtensionsManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf(GeneratedAssetType.SCRIPT_TEXT) }
    var prompt by remember { mutableStateOf("") }
    var aspectRatio by remember { mutableStateOf(AspectRatioPreset.RATIO_9_16) }
    var ttsLanguage by remember { mutableStateOf(TtsLanguageOption.ENGLISH) }
    var selectedEndpointId by remember { mutableStateOf<String?>(null) }

    val matchingEndpoints = remember(activeAiEndpoints, selectedMode) {
        val kind = when (selectedMode) {
            GeneratedAssetType.IMAGE -> ExtensionEndpointKind.IMAGE
            GeneratedAssetType.VOICE_TTS -> ExtensionEndpointKind.VOICE_TTS
            GeneratedAssetType.SCRIPT_TEXT -> ExtensionEndpointKind.TEXT
            GeneratedAssetType.VIDEO_CLIP -> ExtensionEndpointKind.VIDEO
        }
        activeAiEndpoints.filter { it.kind == kind }
    }
    val effectiveEndpoint = matchingEndpoints.firstOrNull { it.id == selectedEndpointId }

    val ratios = remember {
        listOf(
            AspectRatioPreset.RATIO_9_16,
            AspectRatioPreset.RATIO_16_9,
            AspectRatioPreset.RATIO_1_1,
            AspectRatioPreset.RATIO_4_5
        )
    }

    val bgState = com.example.model.LocalZuvioBackgroundState.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(if (bgState.isCustomActive) Color.Transparent else ZuvioObsidian),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI Lab",
                            tint = ZuvioCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "AI Lab",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenExtensionsManager),
                        shape = RoundedCornerShape(10.dp),
                        color = ZuvioCharcoal,
                        border = BorderStroke(1.dp, ZuvioCyan.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.Extension, contentDescription = null, tint = ZuvioCyan, modifier = Modifier.size(15.dp))
                            Text(
                                text = "${activeAiEndpoints.size} JSON AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = ZuvioCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = "What are we creating today?",
                    style = MaterialTheme.typography.titleLarge,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Zero login & no developer key — use your own local BYOK API key(s), AI JSON extensions, or offline on-device TTS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuvioSilverMuted
                )
            }
        }

        // User API Keys (BYOK) & AI JSON section saved strictly locally on device
        item {
            UserByokAndAiJsonCard(
                userAiKeys = userAiKeys,
                activeJsonEndpointsCount = activeAiEndpoints.size,
                onSaveKeys = onSaveUserAiKeys,
                onClearKeys = onClearUserAiKeys,
                onQuickAddAiJsonUrl = onQuickAddAiJsonUrl,
                initiallyExpanded = false,
                testTagPrefix = "ailab_byok"
            )
        }

        // Quick-Action Mode Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GeneratedAssetType.entries) { mode ->
                    val active = selectedMode == mode
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedMode = mode
                                selectedEndpointId = null
                            }
                            .testTag("ai_mode_${mode.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) ZuvioCrimson else ZuvioCharcoal,
                        border = BorderStroke(1.dp, if (active) ZuvioCrimsonBright else ZuvioBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when (mode) {
                                    GeneratedAssetType.IMAGE -> Icons.Rounded.Image
                                    GeneratedAssetType.VOICE_TTS -> Icons.Rounded.RecordVoiceOver
                                    GeneratedAssetType.SCRIPT_TEXT -> Icons.Rounded.Description
                                    GeneratedAssetType.VIDEO_CLIP -> Icons.Rounded.Movie
                                },
                                contentDescription = mode.label,
                                tint = if (active) Color.White else ZuvioCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when (mode) {
                                    GeneratedAssetType.IMAGE -> "Generate Image"
                                    GeneratedAssetType.VOICE_TTS -> "Voice / TTS"
                                    GeneratedAssetType.SCRIPT_TEXT -> "Script / Hooks"
                                    GeneratedAssetType.VIDEO_CLIP -> "AI Video Clip"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.White else ZuvioSilver,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Composer Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ZuvioCharcoal,
                border = BorderStroke(1.dp, ZuvioBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Provider Selector Row (Built-in vs Active JSON Extensions)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            val builtInActive = effectiveEndpoint == null
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedEndpointId = null },
                                shape = RoundedCornerShape(10.dp),
                                color = if (builtInActive) ZuvioCyan.copy(alpha = 0.18f) else ZuvioElevated,
                                border = BorderStroke(1.dp, if (builtInActive) ZuvioCyan else ZuvioBorder)
                            ) {
                                Text(
                                    text = if (selectedMode == GeneratedAssetType.VOICE_TTS) {
                                        "Offline On-Device TTS"
                                    } else if (userAiKeys.hasGeminiKey) {
                                        "Your Gemini Key (BYOK)"
                                    } else if (userAiKeys.hasOpenAiKey) {
                                        "Your OpenAI Key (BYOK)"
                                    } else {
                                        "BYOK Key (Configure Above)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (builtInActive) ZuvioCyan else ZuvioSilverMuted,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        items(matchingEndpoints, key = { it.id }) { ep ->
                            val epActive = effectiveEndpoint?.id == ep.id
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedEndpointId = ep.id },
                                shape = RoundedCornerShape(10.dp),
                                color = if (epActive) ZuvioCrimson.copy(alpha = 0.2f) else ZuvioElevated,
                                border = BorderStroke(1.dp, if (epActive) ZuvioCrimson else ZuvioBorder)
                            ) {
                                Text(
                                    text = "JSON: ${ep.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (epActive) ZuvioCrimsonBright else ZuvioSilver,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = {
                            Text(
                                when (selectedMode) {
                                    GeneratedAssetType.IMAGE -> "Describe the visual or overlay to generate..."
                                    GeneratedAssetType.VOICE_TTS -> "Type voiceover script (English, Hindi, Hinglish)..."
                                    GeneratedAssetType.SCRIPT_TEXT -> "Topic for viral hooks, captions, or reel script..."
                                    GeneratedAssetType.VIDEO_CLIP -> "Describe the cinematic motion scene..."
                                }
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_lab_prompt_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZuvioCrimson,
                            unfocusedBorderColor = ZuvioBorder,
                            focusedTextColor = ZuvioSilver,
                            unfocusedTextColor = ZuvioSilver
                        )
                    )

                    // Aspect Ratio Pills (9:16, 16:9, 1:1, 4:5) or TTS Language Pills
                    if (selectedMode == GeneratedAssetType.VOICE_TTS) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Voice:", style = MaterialTheme.typography.labelSmall, color = ZuvioSilverMuted)
                            TtsLanguageOption.entries.forEach { lang ->
                                val active = ttsLanguage == lang
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { ttsLanguage = lang },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) ZuvioCyan.copy(alpha = 0.2f) else ZuvioElevated,
                                    border = BorderStroke(1.dp, if (active) ZuvioCyan else ZuvioBorder)
                                ) {
                                    Text(
                                        text = lang.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) ZuvioCyan else ZuvioSilver,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Ratio:", style = MaterialTheme.typography.labelSmall, color = ZuvioSilverMuted)
                            ratios.forEach { r ->
                                val active = aspectRatio == r
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { aspectRatio = r },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) ZuvioCyan.copy(alpha = 0.2f) else ZuvioElevated,
                                    border = BorderStroke(1.dp, if (active) ZuvioCyan else ZuvioBorder)
                                ) {
                                    Text(
                                        text = r.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) ZuvioCyan else ZuvioSilver,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onGenerate(selectedMode, prompt, aspectRatio, ttsLanguage, effectiveEndpoint?.id)
                        },
                        enabled = prompt.isNotBlank() && aiState !is AiLabUiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_lab_generate_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (aiState is AiLabUiState.Loading) "Creating..." else "Generate ${selectedMode.label}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Live Output / Loading / Streaming / Error Card
        if (aiState !is AiLabUiState.Idle) {
            item {
                when (aiState) {
                    is AiLabUiState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ZuvioCharcoal,
                            border = BorderStroke(1.dp, ZuvioCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = ZuvioCyan
                                )
                                Column {
                                    Text(aiState.statusText, style = MaterialTheme.typography.titleSmall, color = ZuvioSilver, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (selectedMode == GeneratedAssetType.IMAGE || selectedMode == GeneratedAssetType.VIDEO_CLIP) {
                                            "Image synthesis typically takes 20–60s."
                                        } else {
                                            "Streaming live from AI engine..."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZuvioSilverMuted
                                    )
                                }
                            }
                        }
                    }
                    is AiLabUiState.Streaming -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ZuvioCharcoal,
                            border = BorderStroke(1.dp, ZuvioCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Streaming Script...", style = MaterialTheme.typography.labelSmall, color = ZuvioCyan, fontWeight = FontWeight.Bold)
                                Text(aiState.partialText, style = MaterialTheme.typography.bodyMedium, color = ZuvioSilver)
                            }
                        }
                    }
                    is AiLabUiState.Success -> {
                        GeneratedAssetCard(
                            asset = aiState.asset,
                            highlighted = true,
                            onAddToTimeline = { onAddAssetToTimeline(aiState.asset) },
                            onDownload = { onDownloadAsset(aiState.asset) }
                        )
                    }
                    is AiLabUiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ZuvioWarningBg,
                            border = BorderStroke(1.dp, ZuvioCrimsonBright),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = ZuvioWarningText,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }

        // Gallery of Recent AI Creations
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent AI Creations",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${recentAssets.size} saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = ZuvioSilverMuted
                )
            }
        }

        if (recentAssets.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ZuvioCharcoal,
                    border = BorderStroke(1.dp, ZuvioBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ZuvioSilverMuted, modifier = Modifier.size(28.dp))
                        Text("No AI creations yet", style = MaterialTheme.typography.titleSmall, color = ZuvioSilver)
                        Text(
                            "Generate a hook script, image, voiceover, or motion clip above — saved automatically to Projects → Generated.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted
                        )
                    }
                }
            }
        } else {
            items(recentAssets, key = { it.id }) { asset ->
                GeneratedAssetCard(
                    asset = asset,
                    highlighted = false,
                    onAddToTimeline = { onAddAssetToTimeline(asset) },
                    onDownload = { onDownloadAsset(asset) }
                )
            }
        }
    }
}

@Composable
fun GeneratedAssetCard(
    asset: GeneratedAssetItem,
    highlighted: Boolean,
    onAddToTimeline: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ZuvioCharcoal,
        border = BorderStroke(
            width = if (highlighted) 1.3.dp else 1.dp,
            brush = if (highlighted) Brush.horizontalGradient(listOf(ZuvioCrimson, ZuvioCyan))
            else Brush.horizontalGradient(listOf(ZuvioBorder, ZuvioBorder))
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ZuvioCyan.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = asset.type.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = ZuvioCyan,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = asset.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = ZuvioSilver,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = asset.providerName,
                    style = MaterialTheme.typography.labelSmall,
                    color = ZuvioSilverMuted,
                    maxLines = 1
                )
            }

            if ((asset.type == GeneratedAssetType.IMAGE || asset.type == GeneratedAssetType.VIDEO_CLIP) &&
                !asset.localFilePath.isNullOrBlank() &&
                File(asset.localFilePath).exists()
            ) {
                AsyncImage(
                    model = File(asset.localFilePath),
                    contentDescription = asset.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ZuvioObsidian),
                    contentScale = ContentScale.Crop
                )
            }

            if (!asset.textContent.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ZuvioObsidian,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = asset.textContent,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuvioSilver,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddToTimeline,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson)
                ) {
                    Icon(Icons.Rounded.AddToQueue, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add to Timeline", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onDownload,
                    modifier = Modifier.height(44.dp),
                    border = BorderStroke(1.dp, ZuvioBorder)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = "Download", tint = ZuvioCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Download", color = ZuvioSilver, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
