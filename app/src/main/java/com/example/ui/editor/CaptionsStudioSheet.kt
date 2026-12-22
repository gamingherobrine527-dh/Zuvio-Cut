package com.example.ui.editor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.data.CaptionTemplateCatalog
import com.example.data.CaptionTemplatePreset
import com.example.data.MasterEffectsStarterCatalog
import com.example.data.SubtitleCue
import com.example.data.SubtitleParser
import com.example.engine.FrameCompositor
import com.example.engine.SpeechCaptionController
import com.example.model.ActiveWordStyle
import com.example.model.AnimatePlacementMode
import com.example.model.ClipAnimationConfig
import com.example.model.ClipTransform
import com.example.model.MotionDirection
import com.example.ui.components.PresetSelectionPurple
import com.example.ui.components.SelectedPresetEditOverlay
import com.example.ui.components.UnifiedTimingPanelDialog
import com.example.model.MediaSourceType
import com.example.model.TextAnimationStyle
import com.example.model.TextFontPreset
import com.example.model.TextOverlayConfig
import com.example.model.TextTextureStyle
import com.example.model.TimelineClip
import com.example.ui.dashboard.formatTimecode
import com.example.ui.theme.TimecodeTextStyle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class CaptionsSubTab(val label: String) {
    TEMPLATES("Templates"),
    SYNC_LYRICS("Sync & Mic"),
    STYLE("Texture & Style")
}

@Composable
fun CaptionsStudioDrawer(
    selectedClip: TimelineClip?,
    playheadMs: Long,
    isPlaying: Boolean,
    compositor: FrameCompositor,
    templates: List<CaptionTemplatePreset>,
    onTogglePlay: () -> Unit,
    onApplyTemplate: (CaptionTemplatePreset) -> Unit,
    onImportSubtitleFile: (android.net.Uri, CaptionTemplatePreset?) -> Unit,
    onCommitCaptionCues: (List<SubtitleCue>, CaptionTemplatePreset?) -> Unit,
    onUpdateText: ((TextOverlayConfig) -> TextOverlayConfig) -> Unit,
    onUpdateTransform: ((ClipTransform) -> ClipTransform) -> Unit,
    onUpdateAnimation: ((ClipAnimationConfig) -> ClipAnimationConfig) -> Unit = {},
    onOpenStyleEditor: (() -> Unit)? = null,
    fillSheetHeight: Boolean = false,
    onItemSelected: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf(CaptionsSubTab.TEMPLATES) }
    var selectedLanguageTab by remember { mutableStateOf("All") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCloudLibrary by remember { mutableStateOf(true) }
    var activePresetForNew by remember(templates) { mutableStateOf(templates.firstOrNull()) }
    var showCaptionTimingDialog by remember { mutableStateOf(false) }

    // Paste Lyrics & Tap-to-Beat state
    var rawLyricsText by remember { mutableStateOf(CaptionTemplateCatalog.sampleHinglishLyrics) }
    var isTapSyncActive by remember { mutableStateOf(false) }
    var tapSyncLineIdx by remember { mutableIntStateOf(0) }
    var tapSyncPendingStartMs by remember { mutableStateOf<Long?>(null) }
    val stampedCues = remember { mutableStateListOf<SubtitleCue>() }

    // SpeechRecognizer controller
    val speechController = remember(context) { SpeechCaptionController(context) }
    val speechState by speechController.state.collectAsState()
    var micPermissionDeniedMsg by remember { mutableStateOf<String?>(null) }

    DisposableEffect(speechController) {
        onDispose { speechController.stopListening() }
    }

    val startSpeechRecognition = {
        micPermissionDeniedMsg = null
        speechController.startListening(languageTag = "en-IN") { recognizedPhrase ->
            val start = playheadMs
            val cue = SubtitleCue(startMs = start, endMs = start + 2600L, text = recognizedPhrase)
            onCommitCaptionCues(listOf(cue), activePresetForNew)
            onItemSelected()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechRecognition()
        } else {
            micPermissionDeniedMsg = "Microphone permission denied. You can still import .SRT/.LRC or use Tap-to-Beat Sync."
        }
    }

    val subtitleFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportSubtitleFile(uri, activePresetForNew)
            onItemSelected()
        }
    }

    val rootScroll = rememberScrollState()
    val useRootScroll = !fillSheetHeight

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (fillSheetHeight) Modifier.fillMaxSize() else Modifier)
            .then(if (useRootScroll) Modifier.verticalScroll(rootScroll) else Modifier)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val innerScrollMod = if (fillSheetHeight) {
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxWidth()
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            CaptionsSubTab.entries.forEachIndexed { idx, tab ->
                val tabLabel = if (tab == CaptionsSubTab.TEMPLATES) "Templates (${templates.size})" else tab.label
                SegmentedButton(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(idx, CaptionsSubTab.entries.size),
                    modifier = Modifier.testTag("captions_subtab_${tab.name.lowercase()}")
                ) {
                    Text(tabLabel, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        when (subTab) {
            CaptionsSubTab.TEMPLATES -> {
                val isDarkUi = MaterialTheme.colorScheme.surface.luminance() < 0.5f

                // Source Switcher: Cloud Library (613 WebP cards via jsDelivr) | Built-in
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cloudLabel = "Cloud Library"
                    val localLabel = "Built-in (${templates.size})"
                    Surface(
                        onClick = { showCloudLibrary = true },
                        shape = RoundedCornerShape(10.dp),
                        color = if (showCloudLibrary) PresetSelectionPurple.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (showCloudLibrary) PresetSelectionPurple
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("captions_source_cloud_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = cloudLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (showCloudLibrary) FontWeight.Bold else FontWeight.Medium,
                                color = if (showCloudLibrary) PresetSelectionPurple
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        onClick = { showCloudLibrary = false },
                        shape = RoundedCornerShape(10.dp),
                        color = if (!showCloudLibrary) PresetSelectionPurple.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (!showCloudLibrary) PresetSelectionPurple
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("captions_source_builtin_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = localLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (!showCloudLibrary) FontWeight.Bold else FontWeight.Medium,
                                color = if (!showCloudLibrary) PresetSelectionPurple
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (showCloudLibrary) {
                    RemoteCaptionPreviewGrid(
                        existingTemplates = templates,
                        activeTemplateId = selectedClip?.textConfig?.templateId,
                        onApplyPreset = { preset ->
                            activePresetForNew = preset
                            onApplyTemplate(preset)
                            onItemSelected()
                        },
                        onFontLoadedForSelection = { localPath, displayName, cardId ->
                            if (selectedClip?.textConfig?.templateId == cardId || activePresetForNew?.id == cardId) {
                                onUpdateText { cfg ->
                                    cfg.copy(
                                        customFontPath = localPath,
                                        customFontName = displayName
                                    )
                                }
                            }
                        },
                        onOpenEditPanel = { showCaptionTimingDialog = true },
                        isDarkSurface = isDarkUi,
                        fillAvailableHeight = fillSheetHeight,
                        modifier = if (fillSheetHeight) Modifier.weight(1f) else Modifier.fillMaxWidth()
                    )
                } else {
                // Live continuous animation clock for authentic animated & textured mini-stage previews
                var previewClockMs by remember { mutableLongStateOf(0L) }
                LaunchedEffect(Unit) {
                    val startWall = System.currentTimeMillis()
                    while (true) {
                        previewClockMs = System.currentTimeMillis() - startWall
                        delay(42L) // smooth ~24fps live preview loop
                    }
                }

                // Language Filter Pills: All | English | हिंदी (Hindi) | Kinetic Hooks
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.example.ui.components.ResourceBoyMoreTile(
                        compactChip = true,
                        testTag = "captions_resource_boy_more"
                    )
                    MasterEffectsStarterCatalog.captionLanguageTabs.forEach { langTab ->
                        val isLangSelected = selectedLanguageTab == langTab
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isLangSelected) Color(0xFFE11D48) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clickable {
                                    selectedLanguageTab = langTab
                                    selectedCategory = "All"
                                }
                                .testTag("caption_lang_${langTab.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                        ) {
                            Text(
                                text = langTab,
                                color = if (isLangSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isLangSelected) FontWeight.Bold else FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                val langFiltered = remember(templates, selectedLanguageTab) {
                    when (selectedLanguageTab) {
                        "All" -> templates
                        "हिंदी (Hindi)" -> templates.filter { it.resolvedLanguageGroup() == "हिंदी (Hindi)" }
                        "Kinetic Hooks" -> templates.filter { it.resolvedLanguageGroup() == "Kinetic Hooks" || it.karaokeEnabled }
                        else -> templates.filter { it.resolvedLanguageGroup() == "English" }
                    }
                }

                val availableCategories = remember(langFiltered) {
                    listOf("All") + langFiltered.map { it.category }.distinct()
                }

                if (availableCategories.size > 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("caption_cat_${cat.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }

                val filtered = remember(langFiltered, selectedCategory) {
                    if (selectedCategory == "All") langFiltered
                    else langFiltered.filter { it.category == selectedCategory }
                }

                // Live Animated & Textured Caption Template Cards on Dark Studio Stage (#121218)
                val renderTemplateCard: @Composable (CaptionTemplatePreset, Modifier) -> Unit = { preset, cardMod ->
                    val isApplied = selectedClip?.textConfig?.templateId == preset.id
                    val sampleText = when {
                        !preset.sampleText.isNullOrBlank() -> preset.sampleText
                        preset.resolvedLanguageGroup() == "हिंदी (Hindi)" -> "दिल से एडिट"
                        preset.category == "Hinglish Lyric" -> "DIL SE"
                        else -> "Aa STYLE"
                    }
                    val previewConfig = remember(preset.id, sampleText) { preset.toTextOverlayConfig(sampleText) }

                    Surface(
                        onClick = {
                            activePresetForNew = preset
                            onApplyTemplate(preset)
                            onItemSelected()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = if (isApplied) 2.2.dp else 1.dp,
                            color = if (isApplied) PresetSelectionPurple else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = cardMod
                            .height(114.dp)
                            .testTag("caption_template_${preset.id}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Live Animated Mini-Stage (#121218 Dark Studio Stage) with generous Devanagari headroom
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(68.dp)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF121218))
                            ) {
                                if (!preset.previewUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = preset.previewUrl,
                                        contentDescription = preset.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(68.dp)
                                    )
                                } else {
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(68.dp)
                                    ) {
                                        val phase = previewClockMs
                                        drawIntoCanvas { composeCanvas ->
                                            compositor.drawCaptionTemplateMiniPreview(
                                                canvas = composeCanvas.nativeCanvas,
                                                width = size.width,
                                                height = size.height,
                                                config = previewConfig,
                                                phaseMs = phase
                                            )
                                        }
                                    }
                                }
                                val capBadge = preset.sourceExtensionName?.take(8)
                                    ?: if (preset.v1Spec != null) "Core v1" else null
                                if (!capBadge.isNullOrBlank()) {
                                    Surface(
                                        modifier = Modifier.align(Alignment.TopStart).padding(3.dp),
                                        shape = RoundedCornerShape(5.dp),
                                        color = Color(0xCC0A0D16)
                                    ) {
                                        Text(
                                            text = capBadge,
                                            color = Color.White,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (isApplied) {
                                    SelectedPresetEditOverlay(
                                        onEditClick = { showCaptionTimingDialog = true },
                                        testTag = "caption_template_${preset.id}_edit_overlay",
                                        contentDescription = "Customize caption timing and style"
                                    )
                                }
                            }

                            // Clean Template Name + ActiveWordStyle / v1 spec subtitle underneath
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    fontWeight = if (isApplied) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isApplied) PresetSelectionPurple else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subLabel = preset.v1Spec?.let { spec ->
                                    "${spec.animation.inType} · ${spec.timing.mode}"
                                } ?: "${previewConfig.textureStyle.label} · ${previewConfig.textAnimStyle.label}"
                                Text(
                                    text = subLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (fillSheetHeight) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 132.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("captions_templates_grid")
                    ) {
                        items(filtered, key = { it.id }) { preset ->
                            renderTemplateCard(preset, Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filtered.forEach { preset ->
                            renderTemplateCard(preset, Modifier.width(132.dp))
                        }
                    }
                }
                }
            }

            CaptionsSubTab.SYNC_LYRICS -> {
                Column(
                    modifier = innerScrollMod,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                // Action Row: Import .SRT/.LRC + Live Auto Captions Mic
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { subtitleFilePicker.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("import_srt_lrc_button")
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Import .SRT / .LRC", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            if (speechState.isListening) {
                                speechController.stopListening()
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    startSpeechRecognition()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (speechState.isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("auto_captions_mic_button")
                    ) {
                        Icon(
                            if (speechState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (speechState.isListening) "Stop Mic" else "Auto Captions",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }

                if (speechState.partialTranscript.isNotBlank() || speechState.statusNote != null || micPermissionDeniedMsg != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = micPermissionDeniedMsg
                                ?: if (speechState.partialTranscript.isNotBlank()) "Live: \"${speechState.partialTranscript}\"" else speechState.statusNote.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Paste Lyrics + Hinglish Sample + Tap-to-Beat Sync
                val lyricLines = remember(rawLyricsText) {
                    rawLyricsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                }

                if (!isTapSyncActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Paste Lyrics / Hinglish Lines", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(
                            onClick = { rawLyricsText = CaptionTemplateCatalog.sampleHinglishLyrics },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hinglish Sample", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    OutlinedTextField(
                        value = rawLyricsText,
                        onValueChange = { rawLyricsText = it },
                        minLines = 3,
                        maxLines = 4,
                        placeholder = { Text("Paste one lyric line per row...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paste_lyrics_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cues = SubtitleParser.parseRawLyrics(rawLyricsText, startAtMs = playheadMs)
                                onCommitCaptionCues(cues, activePresetForNew)
                                onItemSelected()
                            },
                            enabled = lyricLines.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("paste_lyrics_add_button")
                        ) {
                            Text("Auto-Place Lines", style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = {
                                stampedCues.clear()
                                tapSyncLineIdx = 0
                                tapSyncPendingStartMs = null
                                isTapSyncActive = true
                                if (!isPlaying) onTogglePlay()
                            },
                            enabled = lyricLines.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("start_tap_to_beat_button")
                        ) {
                            Icon(Icons.Rounded.MusicNote, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Tap-to-Beat Sync", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    // Active Live Tap-to-Beat Stamping Pad
                    val currentLine = lyricLines.getOrNull(tapSyncLineIdx)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Tap-to-Beat Live Sync", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(formatTimecode(playheadMs), style = TimecodeTextStyle, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                text = currentLine?.let { "Next line (${tapSyncLineIdx + 1}/${lyricLines.size}): \"$it\"" }
                                    ?: "All ${lyricLines.size} lines stamped! Tap Commit below.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val prevStart = tapSyncPendingStartMs
                                        if (prevStart != null && tapSyncLineIdx > 0) {
                                            val prevText = lyricLines[tapSyncLineIdx - 1]
                                            val end = playheadMs.coerceAtLeast(prevStart + 500L)
                                            stampedCues.add(SubtitleCue(prevStart, end, prevText))
                                        }
                                        if (tapSyncLineIdx < lyricLines.size) {
                                            tapSyncPendingStartMs = playheadMs
                                            tapSyncLineIdx++
                                        } else {
                                            tapSyncPendingStartMs = null
                                        }
                                    },
                                    enabled = tapSyncLineIdx <= lyricLines.size && (tapSyncLineIdx < lyricLines.size || tapSyncPendingStartMs != null),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("tap_beat_stamp_button")
                                ) {
                                    Icon(Icons.Rounded.TouchApp, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (tapSyncLineIdx < lyricLines.size) "TAP ON BEAT" else "STAMP END",
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        // Finalize any open line before committing
                                        val openStart = tapSyncPendingStartMs
                                        if (openStart != null && tapSyncLineIdx > 0 && tapSyncLineIdx <= lyricLines.size) {
                                            val prevText = lyricLines[tapSyncLineIdx - 1]
                                            stampedCues.add(
                                                SubtitleCue(openStart, (openStart + 2000L).coerceAtLeast(playheadMs), prevText)
                                            )
                                        }
                                        if (stampedCues.isNotEmpty()) {
                                            onCommitCaptionCues(stampedCues.toList(), activePresetForNew)
                                            onItemSelected()
                                        }
                                        isTapSyncActive = false
                                        if (isPlaying) onTogglePlay()
                                    },
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("tap_beat_commit_button")
                                ) {
                                    Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Commit (${stampedCues.size})")
                                }
                            }
                        }
                    }
                }
                }
            }

            CaptionsSubTab.STYLE -> {
                Column(
                    modifier = innerScrollMod,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                if (selectedClip == null || selectedClip.sourceType != MediaSourceType.TEXT_ONLY) {
                    Text(
                        text = "Select a Text / Caption clip on the timeline (or pick a Template above) to fine-tune fonts, Karaoke pills, glow, position, tilt, and fade-in/out.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val cfg = selectedClip.textConfig ?: TextOverlayConfig()
                    val tr = selectedClip.transform
                    val colorSwatches = listOf(
                        0xFFFFFFFFL, 0xFFFFE600L, 0xFF4A8FD2L, 0xFFE86FA5L, 0xFF14B8A6L, 0xFFF97316L, 0xFFA855F7L, 0xFF0F172AL
                    )

                    OutlinedTextField(
                        value = cfg.text,
                        onValueChange = { txt -> onUpdateText { it.copy(text = txt) } },
                        label = { Text("Caption / Lyrics Text") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("caption_style_text_input")
                    )

                    // 8 Local Google Font Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextFontPreset.entries.forEach { font ->
                            FilterChip(
                                selected = cfg.fontPreset == font,
                                onClick = { onUpdateText { it.copy(fontPreset = font) } },
                                label = { Text(font.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Text Texture Selector (Mix any surface finish with any animation!)
                    Text("Text Texture", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextTextureStyle.entries.forEach { tex ->
                            FilterChip(
                                selected = cfg.textureStyle == tex,
                                onClick = { onUpdateText { it.copy(textureStyle = tex) } },
                                label = { Text(tex.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("text_texture_${tex.name.lowercase()}")
                            )
                        }
                    }

                    // Animation Style + Speed Selector
                    Text("Animation Style & Speed", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextAnimationStyle.entries.forEach { anim ->
                            FilterChip(
                                selected = cfg.textAnimStyle == anim,
                                onClick = {
                                    onUpdateText {
                                        it.copy(
                                            textAnimStyle = anim,
                                            karaokeEnabled = anim == TextAnimationStyle.KARAOKE_PILL
                                        )
                                    }
                                },
                                label = { Text(anim.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("text_anim_${anim.name.lowercase()}")
                            )
                        }
                    }

                    CompactLabeledSlider(
                        label = "Anim Speed",
                        valueText = "${"%.1f".format(cfg.textAnimSpeed)}x",
                        value = cfg.textAnimSpeed,
                        valueRange = 0.5f..2.5f
                    ) { spd ->
                        onUpdateText { it.copy(textAnimSpeed = spd) }
                    }

                    // 10 Active-Word Kinetic Highlight Modes
                    Text("Active Word Style (10 Modes)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ActiveWordStyle.entries.forEach { wordStyle ->
                            FilterChip(
                                selected = cfg.activeWordStyle == wordStyle && cfg.karaokeEnabled,
                                onClick = {
                                    onUpdateText {
                                        it.copy(
                                            karaokeEnabled = true,
                                            textAnimStyle = TextAnimationStyle.KARAOKE_PILL,
                                            activeWordStyle = wordStyle
                                        )
                                    }
                                },
                                label = { Text(wordStyle.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("active_word_style_${wordStyle.key}")
                            )
                        }
                    }

                    // Karaoke Active-Word Pill & Shadow toggles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Karaoke Word Pill", style = MaterialTheme.typography.labelMedium)
                            Switch(
                                checked = cfg.karaokeEnabled,
                                onCheckedChange = { on ->
                                    onUpdateText {
                                        it.copy(
                                            karaokeEnabled = on,
                                            textAnimStyle = if (on) TextAnimationStyle.KARAOKE_PILL
                                            else if (it.textAnimStyle == TextAnimationStyle.KARAOKE_PILL) TextAnimationStyle.NONE
                                            else it.textAnimStyle
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("caption_karaoke_switch")
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Drop Shadow", style = MaterialTheme.typography.labelMedium)
                            Switch(
                                checked = cfg.shadowEnabled,
                                onCheckedChange = { on -> onUpdateText { it.copy(shadowEnabled = on) } }
                            )
                        }
                    }

                    // Color swatches (Text Fill + Karaoke Pill)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(if (cfg.karaokeEnabled) "Pill" else "Color", style = MaterialTheme.typography.labelSmall)
                        colorSwatches.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb.toInt()))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable {
                                        onUpdateText {
                                            if (cfg.karaokeEnabled) it.copy(karaokeHighlightArgb = argb)
                                            else it.copy(textColorArgb = argb)
                                        }
                                    }
                            )
                        }
                    }

                    // Sliders: Size, Letter Spacing, Stroke, Outer Glow, 3D Extrude
                    CompactLabeledSlider("Size", "${cfg.fontSizeSp.roundToInt()}", cfg.fontSizeSp, 24f..110f) { v ->
                        onUpdateText { it.copy(fontSizeSp = v) }
                    }
                    CompactLabeledSlider("Letter Spacing", "${"%.2f".format(cfg.letterSpacingEm)}em", cfg.letterSpacingEm, -0.02f..0.35f) { v ->
                        onUpdateText { it.copy(letterSpacingEm = v) }
                    }
                    CompactLabeledSlider("Stroke Outline", "${cfg.strokeWidthPx.roundToInt()}px", cfg.strokeWidthPx, 0f..16f) { v ->
                        onUpdateText { it.copy(strokeWidthPx = v, strokeColorArgb = if (it.strokeColorArgb == 0L) 0xFF0F172AL else it.strokeColorArgb) }
                    }
                    CompactLabeledSlider("Outer Glow", "${cfg.glowRadiusPx.roundToInt()}px", cfg.glowRadiusPx, 0f..28f) { v ->
                        onUpdateText { it.copy(glowRadiusPx = v, glowColorArgb = if (it.glowColorArgb == 0L) 0xFFEC4899L else it.glowColorArgb) }
                    }
                    CompactLabeledSlider("3D Outline Depth", "${cfg.extrude3dDepthPx.roundToInt()}px", cfg.extrude3dDepthPx, 0f..16f) { v ->
                        onUpdateText { it.copy(extrude3dDepthPx = v, extrude3dColorArgb = if (it.extrude3dColorArgb == 0L) 0xFF4A8FD2L else it.extrude3dColorArgb) }
                    }

                    // Text Fade-In / Fade-Out (0ms..800ms)
                    CompactLabeledSlider("Text Fade-In", "${cfg.fadeInMs}ms", cfg.fadeInMs.toFloat(), 0f..800f) { v ->
                        onUpdateText { it.copy(fadeInMs = v.toLong()) }
                    }
                    CompactLabeledSlider("Text Fade-Out", "${cfg.fadeOutMs}ms", cfg.fadeOutMs.toFloat(), 0f..800f) { v ->
                        onUpdateText { it.copy(fadeOutMs = v.toLong()) }
                    }

                    // X / Y Position & Rotation Tilt
                    CompactLabeledSlider("Pos X", "${(tr.offsetX * 100).roundToInt()}%", tr.offsetX, -0.45f..0.45f) { v ->
                        onUpdateTransform { it.copy(offsetX = v) }
                    }
                    CompactLabeledSlider("Pos Y", "${(tr.offsetY * 100).roundToInt()}%", tr.offsetY, -0.45f..0.45f) { v ->
                        onUpdateTransform { it.copy(offsetY = v) }
                    }
                    CompactLabeledSlider("Rotation Tilt", "${tr.rotationDeg.roundToInt()}°", tr.rotationDeg, -45f..45f) { v ->
                        onUpdateTransform { it.copy(rotationDeg = v) }
                    }
                }
                }
            }
        }
    }

    if (showCaptionTimingDialog) {
        val anim = selectedClip?.animation ?: ClipAnimationConfig()
        val activePresetName = templates.firstOrNull { it.id == selectedClip?.textConfig?.templateId }?.name
            ?: "Caption Timing"
        val currentDurMs = when (anim.animateMode) {
            AnimatePlacementMode.ON_EXIT -> anim.outDurationMs
            else -> anim.inDurationMs
        }
        UnifiedTimingPanelDialog(
            title = activePresetName,
            subtitle = "Caption Timing & Direction",
            animateMode = anim.animateMode,
            durationMs = currentDurMs,
            direction = anim.direction,
            showDirection = true,
            onAnimateModeChange = { nextMode ->
                onUpdateAnimation { it.copy(animateMode = nextMode) }
            },
            onDurationChange = { nextMs ->
                onUpdateAnimation {
                    it.copy(
                        inDurationMs = nextMs,
                        outDurationMs = nextMs,
                        comboDurationMs = nextMs.coerceAtLeast(250L)
                    )
                }
            },
            onDirectionChange = { nextDir ->
                onUpdateAnimation { it.copy(direction = nextDir) }
            },
            onOpenStyleEditor = onOpenStyleEditor?.let { openStyle ->
                {
                    showCaptionTimingDialog = false
                    openStyle()
                }
            },
            onDismiss = { showCaptionTimingDialog = false }
        )
    }
}

@Composable
internal fun CompactLabeledSlider(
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
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(102.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
        )
        Text(
            text = valueText,
            style = TimecodeTextStyle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(52.dp)
        )
    }
}
