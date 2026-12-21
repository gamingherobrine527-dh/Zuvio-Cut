package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AiLabUiState
import com.example.model.AspectRatioPreset
import com.example.model.ExtensionAiEndpoint
import com.example.model.ExtensionEndpointKind
import com.example.model.GeneratedAssetType
import com.example.model.MediaSourceType
import com.example.model.SpaceElementConfig
import com.example.model.SpaceLibraryItem
import com.example.model.SpaceMatteMode
import com.example.model.TimelineClip
import com.example.model.TtsLanguageOption
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted
import com.example.ui.zuvio.SpaceShapeThumbnailCanvas
import kotlin.math.roundToInt

@Composable
fun EditorAiToolBarDrawer(
    aiState: AiLabUiState,
    aspectRatio: AspectRatioPreset,
    activeAiEndpoints: List<ExtensionAiEndpoint>,
    onGenerateAndInsert: (
        mode: GeneratedAssetType,
        prompt: String,
        language: TtsLanguageOption,
        insertAsOverlay: Boolean,
        endpointId: String?
    ) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(GeneratedAssetType.SCRIPT_TEXT) }
    var prompt by remember { mutableStateOf("") }
    var ttsLanguage by remember { mutableStateOf(TtsLanguageOption.ENGLISH) }
    var insertAsOverlay by remember { mutableStateOf(true) }
    var selectedEndpointId by remember { mutableStateOf<String?>(null) }

    val matchingEndpoints = remember(activeAiEndpoints, mode) {
        val kind = when (mode) {
            GeneratedAssetType.IMAGE -> ExtensionEndpointKind.IMAGE
            GeneratedAssetType.VOICE_TTS -> ExtensionEndpointKind.VOICE_TTS
            GeneratedAssetType.SCRIPT_TEXT -> ExtensionEndpointKind.TEXT
            GeneratedAssetType.VIDEO_CLIP -> ExtensionEndpointKind.VIDEO
        }
        activeAiEndpoints.filter { it.kind == kind }
    }
    val effectiveEndpoint = matchingEndpoints.firstOrNull { it.id == selectedEndpointId }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ZuvioCyan, modifier = Modifier.size(18.dp))
                Text(
                    text = "AI Tool Bar (${aspectRatio.label})",
                    style = MaterialTheme.typography.titleSmall,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close AI bar", tint = ZuvioSilverMuted, modifier = Modifier.size(18.dp))
            }
        }

        // Mode Tabs (Image, Script/Text, Voice/TTS, Video)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GeneratedAssetType.entries) { m ->
                val active = mode == m
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            mode = m
                            selectedEndpointId = null
                        }
                        .testTag("editor_ai_mode_${m.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) ZuvioCrimson else ZuvioElevated,
                    border = BorderStroke(1.dp, if (active) ZuvioCrimsonBright else ZuvioBorder)
                ) {
                    Text(
                        text = m.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) Color.White else ZuvioSilver,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Provider Selector (Built-in vs Linked JSON Endpoints)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                val builtIn = effectiveEndpoint == null
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedEndpointId = null },
                    shape = RoundedCornerShape(8.dp),
                    color = if (builtIn) ZuvioCyan.copy(alpha = 0.2f) else ZuvioObsidian,
                    border = BorderStroke(1.dp, if (builtIn) ZuvioCyan else ZuvioBorder)
                ) {
                    Text(
                        text = if (mode == GeneratedAssetType.VOICE_TTS) "Offline TTS" else "Your BYOK Key",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (builtIn) ZuvioCyan else ZuvioSilverMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            items(matchingEndpoints, key = { it.id }) { ep ->
                val active = effectiveEndpoint?.id == ep.id
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedEndpointId = ep.id },
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) ZuvioCrimson.copy(alpha = 0.22f) else ZuvioObsidian,
                    border = BorderStroke(1.dp, if (active) ZuvioCrimson else ZuvioBorder)
                ) {
                    Text(
                        text = "JSON: ${ep.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) ZuvioCrimsonBright else ZuvioSilver,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (mode == GeneratedAssetType.VOICE_TTS) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        } else if (mode == GeneratedAssetType.IMAGE) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(true to "Insert as Overlay", false to "Insert on Main Video").forEach { (isOv, lbl) ->
                    val active = insertAsOverlay == isOv
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { insertAsOverlay = isOv },
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) ZuvioCyan.copy(alpha = 0.2f) else ZuvioElevated,
                        border = BorderStroke(1.dp, if (active) ZuvioCyan else ZuvioBorder)
                    ) {
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) ZuvioCyan else ZuvioSilver,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = {
                    Text(
                        when (mode) {
                            GeneratedAssetType.IMAGE -> "Prompt for AI image..."
                            GeneratedAssetType.VOICE_TTS -> "Type voiceover line..."
                            GeneratedAssetType.SCRIPT_TEXT -> "Hook / caption topic..."
                            GeneratedAssetType.VIDEO_CLIP -> "Motion scene prompt..."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("editor_ai_prompt_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ZuvioCyan,
                    unfocusedBorderColor = ZuvioBorder,
                    focusedTextColor = ZuvioSilver,
                    unfocusedTextColor = ZuvioSilver
                )
            )
            Button(
                onClick = {
                    onGenerateAndInsert(mode, prompt, ttsLanguage, insertAsOverlay, effectiveEndpoint?.id)
                    prompt = ""
                },
                enabled = prompt.isNotBlank() && aiState !is AiLabUiState.Loading,
                modifier = Modifier
                    .height(50.dp)
                    .testTag("editor_ai_generate_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson)
            ) {
                if (aiState is AiLabUiState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Add", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (aiState is AiLabUiState.Loading) {
            Text(aiState.statusText, style = MaterialTheme.typography.labelSmall, color = ZuvioCyan)
        } else if (aiState is AiLabUiState.Error) {
            Text(aiState.message, style = MaterialTheme.typography.labelSmall, color = ZuvioCrimsonBright)
        }
    }
}

@Composable
fun EditorSpacesDrawer(
    selectedClip: TimelineClip?,
    spacesLibrary: List<SpaceLibraryItem>,
    onAddSpaceClip: (SpaceLibraryItem) -> Unit,
    onUpdateSpaceConfig: ((SpaceElementConfig) -> SpaceElementConfig) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSpace = selectedClip?.takeIf { it.sourceType == MediaSourceType.SPACE_ELEMENT }?.spaceConfig

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (activeSpace != null) "Space Inspector • ${activeSpace.label}" else "Spaces • Matte & Green Screen Shapes",
                style = MaterialTheme.typography.titleSmall,
                color = ZuvioSilver,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close Spaces", tint = ZuvioSilverMuted, modifier = Modifier.size(18.dp))
            }
        }

        // Quick-add horizontal picker of all starter + JSON Extension Space shapes
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(spacesLibrary, key = { it.id }) { space ->
                Surface(
                    modifier = Modifier
                        .width(74.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onAddSpaceClip(space) }
                        .testTag("editor_add_space_${space.id}"),
                    shape = RoundedCornerShape(10.dp),
                    color = ZuvioElevated,
                    border = BorderStroke(1.dp, ZuvioBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ZuvioObsidian)
                        ) {
                            SpaceShapeThumbnailCanvas(
                                config = space.config,
                                modifier = Modifier.fillMaxWidth().height(44.dp).padding(4.dp)
                            )
                        }
                        Text(
                            text = space.config.shapeKind.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = ZuvioSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (activeSpace != null) {
            // Matte Mode Pills (Green Screen #00FF00, Black Matte, White Matte)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SpaceMatteMode.entries.forEach { matte ->
                    val selected = activeSpace.matteMode == matte
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onUpdateSpaceConfig { it.copy(matteMode = matte) } },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) ZuvioCrimson else ZuvioElevated,
                        border = BorderStroke(1.dp, if (selected) ZuvioCrimson else ZuvioBorder)
                    ) {
                        Text(
                            text = matte.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) Color.White else ZuvioSilverMuted,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Independent Width & Height Resizers (freeform aspect ratio!)
            SpaceSliderRow(
                label = "Width",
                valueText = "${(activeSpace.widthScale * 100).roundToInt()}%",
                value = activeSpace.widthScale,
                valueRange = 0.15f..1.40f,
                onValueChange = { v -> onUpdateSpaceConfig { it.copy(widthScale = v) } }
            )
            SpaceSliderRow(
                label = "Height",
                valueText = "${(activeSpace.heightScale * 100).roundToInt()}%",
                value = activeSpace.heightScale,
                valueRange = 0.12f..1.40f,
                onValueChange = { v -> onUpdateSpaceConfig { it.copy(heightScale = v) } }
            )
            SpaceSliderRow(
                label = "Corner",
                valueText = "${(activeSpace.cornerRadiusFraction * 100).roundToInt()}%",
                value = activeSpace.cornerRadiusFraction,
                valueRange = 0f..0.48f,
                onValueChange = { v -> onUpdateSpaceConfig { it.copy(cornerRadiusFraction = v) } }
            )
            SpaceSliderRow(
                label = "Border",
                valueText = "${activeSpace.borderWidthPx.roundToInt()}px",
                value = activeSpace.borderWidthPx,
                valueRange = 0f..16f,
                onValueChange = { v -> onUpdateSpaceConfig { it.copy(borderWidthPx = v) } }
            )
        } else {
            Text(
                text = "Tap any shape above to drop it onto the canvas, then drag, rotate, or freely resize its width and height.",
                style = MaterialTheme.typography.bodySmall,
                color = ZuvioSilverMuted
            )
        }
    }
}

@Composable
private fun SpaceSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ZuvioSilverMuted, modifier = Modifier.width(46.dp))
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f).height(28.dp),
            colors = SliderDefaults.colors(
                thumbColor = ZuvioCyan,
                activeTrackColor = ZuvioCrimson,
                inactiveTrackColor = ZuvioElevated
            )
        )
        Text(valueText, style = MaterialTheme.typography.labelSmall, color = ZuvioSilver, modifier = Modifier.width(38.dp))
    }
}
