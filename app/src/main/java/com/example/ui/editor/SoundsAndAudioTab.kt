package com.example.ui.editor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.CachedAssetEntity
import com.example.data.RemoteAssetItem
import com.example.data.SavedAudioEntity
import com.example.model.ApiKeySettings
import com.example.ui.components.CachedCheckBadge
import com.example.ui.components.SkeletonAudioRow
import com.example.ui.dashboard.formatTimecode
import com.example.ui.theme.TimecodeTextStyle
import com.example.viewmodel.AssetsHubUiState

import androidx.compose.material.icons.rounded.RecordVoiceOver

@Composable
fun SoundsAndAudioTab(
    hubState: AssetsHubUiState,
    apiKeys: ApiKeySettings,
    cachedAssets: List<CachedAssetEntity>,
    savedAudioList: List<SavedAudioEntity>,
    onSearchRemoteAudio: (String, String) -> Unit,
    onInsertRemoteAudio: (RemoteAssetItem) -> Unit,
    onExtractAudioFromVideo: (android.net.Uri) -> Unit,
    onStartVoiceRecord: () -> Unit,
    onStopVoiceRecord: () -> Unit,
    onCancelVoiceRecord: () -> Unit,
    onInsertSavedAudio: (SavedAudioEntity) -> Unit,
    onDeleteSavedAudio: (String) -> Unit,
    onToggleAudition: (String, String) -> Unit,
    onOpenApiKeySettings: () -> Unit,
    onExpandAudioMixer: (() -> Unit)? = null,
    onOpenAiTts: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // 0: Sounds & Music (Audius + Freesound), 1: Extract from Video, 2: Voice Record, 3: My Saved Audio
    var subTab by remember { mutableIntStateOf(0) }
    val cachedIds = remember(cachedAssets) { cachedAssets.map { it.assetId }.toSet() }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (onExpandAudioMixer != null) {
            Surface(
                onClick = onExpandAudioMixer,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("audio_tab_expand_mixer_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Multi-Layer Audio & Beat Mixer",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Stack Vocals, Beats, Bass/808s & SFX with 0–200% sliders",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Expand Audio Mixer",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (onOpenAiTts != null) {
            var showAiTtsNotice by remember { mutableStateOf(false) }
            val softRed = Color(0xFFF87171).copy(alpha = 0.78f)
            Surface(
                onClick = { showAiTtsNotice = true },
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF87171).copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.30f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("audio_tab_ai_tts_notice_btn")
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
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = Color(0xFFEF4444).copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "AI TTS Voiceover",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                                        .clickable { showAiTtsNotice = true }
                                        .testTag("audio_tab_ai_tts_alert_icon"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = com.example.ui.components.ResourceBoyCatalog.AlertCircleIcon,
                                        contentDescription = "Feature status info",
                                        tint = softRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Text-to-Speech studio narrator • Coming soon",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = com.example.ui.components.ResourceBoyCatalog.AlertCircleIcon,
                        contentDescription = "AI TTS Voiceover under build",
                        tint = softRed,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (showAiTtsNotice) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showAiTtsNotice = false },
                    icon = {
                        Icon(
                            imageVector = com.example.ui.components.ResourceBoyCatalog.AlertCircleIcon,
                            contentDescription = null,
                            tint = Color(0xFFEF4444).copy(alpha = 0.78f),
                            modifier = Modifier.size(26.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "AI TTS Voiceover",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            text = "This feature is currently under build / in production and will be available in an upcoming update."
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { showAiTtsNotice = false }
                        ) {
                            Text("Got it")
                        }
                    }
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                0 to "Music",
                1 to "Extract",
                2 to "Voice",
                3 to "Saved (${savedAudioList.size})"
            ).forEach { (idx, label) ->
                FilterChip(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    modifier = Modifier.weight(1f).testTag("audio_subtab_$idx")
                )
            }
        }

        when (subTab) {
            0 -> RemoteMusicSearchSection(
                hubState = hubState,
                apiKeys = apiKeys,
                cachedIds = cachedIds,
                onSearchRemoteAudio = onSearchRemoteAudio,
                onInsertRemoteAudio = onInsertRemoteAudio,
                onToggleAudition = onToggleAudition,
                onOpenApiKeySettings = onOpenApiKeySettings
            )

            1 -> ExtractFromVideoSection(
                isExtracting = hubState.isExtractingAudio,
                onExtractAudioFromVideo = onExtractAudioFromVideo
            )

            2 -> VoiceRecordSection(
                isRecording = hubState.isVoiceRecording,
                elapsedMs = hubState.voiceRecordMs,
                amplitude = hubState.voiceAmplitude,
                onStartRecording = onStartVoiceRecord,
                onStopAndSave = onStopVoiceRecord,
                onCancel = onCancelVoiceRecord
            )

            3 -> SavedAudioLibrarySection(
                savedAudioList = savedAudioList,
                auditioningId = hubState.auditioningAudioId,
                onToggleAudition = onToggleAudition,
                onInsertSavedAudio = onInsertSavedAudio,
                onDeleteSavedAudio = onDeleteSavedAudio
            )
        }
    }
}

@Composable
private fun RemoteMusicSearchSection(
    hubState: AssetsHubUiState,
    apiKeys: ApiKeySettings,
    cachedIds: Set<String>,
    onSearchRemoteAudio: (String, String) -> Unit,
    onInsertRemoteAudio: (RemoteAssetItem) -> Unit,
    onToggleAudition: (String, String) -> Unit,
    onOpenApiKeySettings: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("audius") }

    // Auto-fetch free Audius trending tracks when opened
    LaunchedEffect(provider) {
        if (provider == "audius" && hubState.remoteAudio.isEmpty() && !hubState.isLoadingAudio) {
            onSearchRemoteAudio("", "audius")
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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (provider == "audius") "Search free Audius beats & songs..." else "Search Freesound SFX...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("audio_search_input")
            )
            Button(
                onClick = { onSearchRemoteAudio(query, provider) },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(52.dp).testTag("audio_search_submit")
            ) {
                Text("Go", fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = provider == "audius",
                onClick = {
                    provider = "audius"
                    onSearchRemoteAudio(query, "audius")
                },
                label = { Text("Audius (Free, No Key)") }
            )
            FilterChip(
                selected = provider == "freesound",
                onClick = {
                    provider = "freesound"
                    onSearchRemoteAudio(query, "freesound")
                },
                label = { Text("Freesound SFX") }
            )
        }

        if (provider == "freesound" && apiKeys.freesoundApiKey.isBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Add a Freesound API key in Settings to search SFX, or switch to free Audius.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = onOpenApiKeySettings) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Keys", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        } else if (hubState.audioError != null) {
            Text(
                text = hubState.audioError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (hubState.isLoadingAudio) {
                items(5) { SkeletonAudioRow() }
            } else {
                items(hubState.remoteAudio, key = { it.id }) { track ->
                    val isCached = track.id in cachedIds
                    val isDownloading = track.id in hubState.downloadingAssetIds
                    val isAuditioning = hubState.auditioningAudioId == track.id

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = { onToggleAudition(track.id, track.downloadUrl) },
                                shape = CircleShape,
                                color = if (isAuditioning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isAuditioning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = "Preview track",
                                        tint = if (isAuditioning) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isCached) CachedCheckBadge()
                                }
                                Text(
                                    text = "${track.subtitle} • ${formatTimecode(track.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                onClick = { onInsertRemoteAudio(track) },
                                enabled = !isDownloading,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                } else {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(if (isCached) "Use" else "Add", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractFromVideoSection(
    isExtracting: Boolean,
    onExtractAudioFromVideo: (android.net.Uri) -> Unit
) {
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onExtractAudioFromVideo(uri)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = "Extract Audio from Any Video",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Pick an MP4 or MOV clip from your device to demux its audio track locally, save it in My Saved Audio, and drop it straight onto your timeline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
                enabled = !isExtracting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("extract_audio_pick_video_btn")
            ) {
                if (isExtracting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("Extracting audio track...")
                } else {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pick Video (MP4 / MOV)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VoiceRecordSection(
    isRecording: Boolean,
    elapsedMs: Long,
    amplitude: Float,
    onStartRecording: () -> Unit,
    onStopAndSave: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var permissionDenied by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            onStartRecording()
        } else {
            permissionDenied = true
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isRecording) "Recording Voiceover..." else "Studio Voice Recorder",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            // Live amplitude meter bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0..15) {
                    val wave = if (isRecording) {
                        val factor = ((i * 7 + (elapsedMs / 80L).toInt()) % 5) / 4f
                        (0.22f + amplitude * (0.45f + 0.55f * factor)).coerceIn(0.18f, 1f)
                    } else 0.18f
                    Box(
                        modifier = Modifier
                            .width(7.dp)
                            .height((40 * wave).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isRecording) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }

            Text(
                text = formatTimecode(elapsedMs),
                style = TimecodeTextStyle.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize),
                color = if (isRecording) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
            )

            if (permissionDenied) {
                Text(
                    text = "Microphone permission is needed to record voiceovers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isRecording) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text("Discard")
                    }
                    Button(
                        onClick = onStopAndSave,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1.4f).height(50.dp).testTag("voice_record_stop_btn")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Stop & Add to Timeline", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) onStartRecording()
                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("voice_record_start_btn")
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tap to Record Voiceover", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedAudioLibrarySection(
    savedAudioList: List<SavedAudioEntity>,
    auditioningId: String?,
    onToggleAudition: (String, String) -> Unit,
    onInsertSavedAudio: (SavedAudioEntity) -> Unit,
    onDeleteSavedAudio: (String) -> Unit
) {
    if (savedAudioList.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
                Text("No saved audio yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Record a voiceover, extract audio from a video, or add a track from Audius to build your offline sound library.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(savedAudioList, key = { it.id }) { item ->
                val isPlaying = auditioningId == item.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { onToggleAudition(item.id, item.localPath) },
                            shape = CircleShape,
                            color = if (isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play saved audio",
                                    tint = if (isPlaying) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${item.sourceLabel} • ${formatTimecode(item.durationMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteSavedAudio(item.id) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete saved audio", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = { onInsertSavedAudio(item) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Use", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
