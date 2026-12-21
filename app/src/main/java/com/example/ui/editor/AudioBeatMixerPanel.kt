package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import com.example.engine.AudioWaveformExtractor
import com.example.model.AudioStemRole
import com.example.model.ProjectTimeline
import com.example.model.TimelineClip
import com.example.model.TimelineTrack
import com.example.model.TrackType
import com.example.ui.dashboard.formatTimecode
import com.example.ui.theme.TimecodeTextStyle
import kotlin.math.roundToInt

@Composable
fun AudioBeatMixerPanel(
    timeline: ProjectTimeline,
    playheadMs: Long,
    isPlaying: Boolean,
    selectedClipId: String?,
    isDarkTheme: Boolean,
    pxPerSecond: Float = TIMELINE_DEFAULT_PX_PER_SEC,
    onZoomChange: (Float) -> Unit = {},
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSelectClip: (String?) -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onTrackVolumeChange: (String, Float) -> Unit,
    onPickAudioFileForStem: (trackId: String, stem: AudioStemRole) -> Unit,
    onAddDemoStemClip: (trackId: String, stem: AudioStemRole) -> Unit,
    onOpenSoundsLibrary: () -> Unit,
    onOpenBeatsMode: () -> Unit,
    onOpenAiTts: () -> Unit = {},
    onBackToVideoTimeline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clampedPxPerSec = pxPerSecond.coerceIn(TIMELINE_MIN_PX_PER_SEC, TIMELINE_MAX_PX_PER_SEC)
    val pxPerSecondDp = clampedPxPerSec.dp
    val totalMs = timeline.totalDurationMs.coerceAtLeast(8000L)
    val totalSec = ((totalMs / 1000f) + 2f).coerceAtLeast(10f)
    val contentWidthDp: Dp = (totalSec * pxPerSecondDp.value).dp
    val density = LocalDensity.current
    val pxPerMs = with(density) { pxPerSecondDp.toPx() / 1000f }
    val horizontalScroll = rememberScrollState()

    val cardBg = if (isDarkTheme) Color(0xFF16161E) else Color.White
    val anySoloActive = timeline.tracks.any { it.type == TrackType.AUDIO && it.isSolo }

    // Order audio stem lanes cleanly: Layer 1 Vocals -> Layer 2 Beats -> Layer 3 Bass/808s -> Layer 4 SFX -> extras
    val orderedAudioTracks = remember(timeline.tracks) {
        val audioOnly = timeline.tracks.filter { it.type == TrackType.AUDIO }
        val roleOrder = AudioStemRole.entries.withIndex().associate { it.value to it.index }
        audioOnly.sortedWith(
            compareBy<TimelineTrack> { roleOrder[it.audioStemRole] ?: 99 }.thenBy { it.zOrder }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .timelinePinchToZoom(
                pxPerSecond = clampedPxPerSec,
                onZoomChange = onZoomChange
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onSelectClip(null) }
            )
            .testTag("audio_beat_mixer_panel")
    ) {
        // Studio Header Bar with Play/Pause, Timecode & "Back to Video Timeline"
        Surface(
            color = cardBg,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("mixer_play_pause")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause audio mix",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Audio & Beat Mixer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${formatTimecode(playheadMs)} / ${formatTimecode(totalMs)} • ${orderedAudioTracks.size} Stem Layers",
                        style = TimecodeTextStyle.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = onOpenAiTts,
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("mixer_ai_tts_pro_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("TTS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFD97706))
                    }
                }

                Surface(
                    onClick = onOpenBeatsMode,
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEF4444).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("mixer_beats_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = "Beats mode", tint = Color(0xFFEF4444), modifier = Modifier.size(14.dp))
                        Text("Beats", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                    }
                }

                Button(
                    onClick = onBackToVideoTimeline,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("back_to_video_timeline_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Back to Video",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Compact - / + Pinch-to-Zoom Control Bar
        TimelineZoomControlStrip(
            pxPerSecond = clampedPxPerSec,
            onZoomChange = onZoomChange
        )

        // Shared Scrubbable 30fps Frame-Accurate Master Audio Ruler
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .horizontalScroll(horizontalScroll)
                .pointerInput(pxPerMs) {
                    detectTapGestures { offset -> onSeek((offset.x / pxPerMs).toLong()) }
                }
                .pointerInput(pxPerMs) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        onSeek((change.position.x / pxPerMs).toLong())
                    }
                }
                .testTag("mixer_scrub_ruler")
        ) {
            Box(modifier = Modifier.width(contentWidthDp).fillMaxHeight()) {
                FrameAccurateTimeRulerCanvas(
                    totalSeconds = totalSec,
                    pxPerSecondDp = clampedPxPerSec,
                    playheadMs = playheadMs
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

        // Scrollable 4-Stem Studio Mixer Deck (Vocals, Beats, Bass/808s, SFX)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            orderedAudioTracks.forEachIndexed { idx, track ->
                val stemRole = track.audioStemRole ?: AudioStemRole.entries[idx % AudioStemRole.entries.size]
                val isEffectivelyAudible = !track.isMuted && (!anySoloActive || track.isSolo)

                AudioStemDeckCard(
                    track = track,
                    stemRole = stemRole,
                    isEffectivelyAudible = isEffectivelyAudible,
                    cardBg = cardBg,
                    contentWidthDp = contentWidthDp,
                    pxPerSecondDp = pxPerSecondDp,
                    playheadMs = playheadMs,
                    selectedClipId = selectedClipId,
                    horizontalScrollState = horizontalScroll,
                    onSelectClip = onSelectClip,
                    onToggleMute = { onToggleTrackMute(track.id) },
                    onToggleSolo = { onToggleTrackSolo(track.id) },
                    onVolumeChange = { vol -> onTrackVolumeChange(track.id, vol) },
                    onPickAudioFile = { onPickAudioFileForStem(track.id, stemRole) },
                    onAddDemoStem = { onAddDemoStemClip(track.id, stemRole) },
                    onOpenSoundsLibrary = onOpenSoundsLibrary
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AudioStemDeckCard(
    track: TimelineTrack,
    stemRole: AudioStemRole,
    isEffectivelyAudible: Boolean,
    cardBg: Color,
    contentWidthDp: Dp,
    pxPerSecondDp: Dp,
    playheadMs: Long,
    selectedClipId: String?,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    onSelectClip: (String?) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPickAudioFile: () -> Unit,
    onAddDemoStem: () -> Unit,
    onOpenSoundsLibrary: () -> Unit
) {
    val accent = Color(stemRole.accentHex)
    var addMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (track.isSolo) 1.6.dp else 1.dp,
            color = if (track.isSolo) accent else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audio_stem_card_${stemRole.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Row 1: Stem Layer Label + Solo (S) + Mute (M) + '+ Add Audio/SFX' Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isEffectivelyAudible) accent else MaterialTheme.colorScheme.outline)
                )

                Text(
                    text = stemRole.layerTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isEffectivelyAudible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Solo (S) Toggle Pill
                Surface(
                    onClick = onToggleSolo,
                    shape = RoundedCornerShape(8.dp),
                    color = if (track.isSolo) Color(0xFFF59E0B) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (track.isSolo) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .size(width = 30.dp, height = 28.dp)
                        .testTag("mixer_solo_${stemRole.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "S",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (track.isSolo) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Mute (M) Toggle Pill
                Surface(
                    onClick = onToggleMute,
                    shape = RoundedCornerShape(8.dp),
                    color = if (track.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (track.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .size(width = 30.dp, height = 28.dp)
                        .testTag("mixer_mute_${stemRole.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "M",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (track.isMuted) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // '+ Add Audio/SFX' Action Pill
                Box {
                    Surface(
                        onClick = { addMenuExpanded = true },
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(28.dp)
                            .testTag("mixer_add_audio_${stemRole.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Add Audio/SFX",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                maxLines = 1
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = addMenuExpanded,
                        onDismissRequest = { addMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Pick Audio File from Device") },
                            leadingIcon = { Icon(Icons.Rounded.AudioFile, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                onPickAudioFile()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Drop Built-In ${stemRole.shortLabel} Loop") },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                onAddDemoStem()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Browse Audius / Voice / Saved") },
                            leadingIcon = { Icon(Icons.Rounded.LibraryMusic, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                addMenuExpanded = false
                                onOpenSoundsLibrary()
                            }
                        )
                    }
                }
            }

            // Row 2: Waveform Timeline Preview Strip (50dp height)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(horizontalScrollState)
                ) {
                    Box(
                        modifier = Modifier
                            .width(contentWidthDp)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectClip(null) }
                            )
                    ) {
                        if (track.clips.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 10.dp)
                                    .clickable { onAddDemoStem() },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = accent.copy(alpha = 0.55f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Empty ${stemRole.shortLabel} lane — tap to drop studio loop or + Add Audio/SFX",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            track.clips.forEach { clip ->
                                val leftDp = (clip.startMs * pxPerSecondDp.value / 1000f).dp
                                val widthDp = ((clip.durationMs * pxPerSecondDp.value / 1000f).coerceAtLeast(64f)).dp
                                val isSelected = clip.id == selectedClipId

                                WaveformClipStrip(
                                    clip = clip,
                                    stemRole = stemRole,
                                    accent = if (isEffectivelyAudible) accent else MaterialTheme.colorScheme.outline,
                                    isSelected = isSelected,
                                    onClick = { onSelectClip(clip.id) },
                                    modifier = Modifier
                                        .offset(x = leftDp)
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .padding(vertical = 4.dp, horizontal = 2.dp)
                                )
                            }
                        }

                        // Playhead needle across waveform
                        val playheadX = (playheadMs * pxPerSecondDp.value / 1000f).dp
                        Box(
                            modifier = Modifier
                                .offset(x = playheadX)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                    }
                }
            }

            // Row 3: 0% – 200% Track Volume Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (track.isMuted || track.trackVolume <= 0.01f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = "Track volume",
                    tint = if (isEffectivelyAudible) accent else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(16.dp)
                )
                Slider(
                    value = if (track.isMuted) 0f else track.trackVolume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(26.dp)
                        .testTag("mixer_volume_${stemRole.name.lowercase()}")
                )
                Text(
                    text = "${((if (track.isMuted) 0f else track.trackVolume) * 100).roundToInt()}%",
                    style = TimecodeTextStyle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(42.dp)
                )
            }
        }
    }
}

@Composable
private fun WaveformClipStrip(
    clip: TimelineClip,
    stemRole: AudioStemRole,
    accent: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var masterPeaks by remember(clip.id, clip.mediaPath, clip.demoAudioStem) {
        mutableStateOf<FloatArray?>(null)
    }
    LaunchedEffect(clip.id, clip.mediaPath, clip.demoAudioStem, clip.durationMs, clip.speed, stemRole) {
        masterPeaks = AudioWaveformExtractor.getWaveformPeaks(clip, stemRole)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = if (isSelected) 0.28f else 0.16f))
            .border(
                width = if (isSelected) 1.8.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else accent.copy(alpha = 0.55f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .testTag("mixer_clip_${clip.id}")
    ) {
        // Real decoded PCM audio amplitude spike graph that expands detail dynamically on zoom!
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 5.dp)
        ) {
            val barWidth = 2.4.dp.toPx()
            val gap = 1.8.dp.toPx()
            val step = barWidth + gap
            val count = (size.width / step).toInt().coerceIn(8, 380)
            val peaks = masterPeaks
            val samples = if (peaks != null) {
                AudioWaveformExtractor.resampleForBarCount(peaks, count)
            } else {
                FloatArray(count) { 0.25f }
            }
            val centerY = size.height * 0.5f
            for (i in samples.indices) {
                val barH = (size.height * samples[i]).coerceAtLeast(3.dp.toPx())
                val x = i * step
                drawRoundRect(
                    color = accent.copy(alpha = 0.85f),
                    topLeft = Offset(x, centerY - barH * 0.5f),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
                )
            }
            // Render stamped crimson red Beat Marker dots directly along the waveform strip
            val dur = clip.durationMs.coerceAtLeast(1L).toFloat()
            val beatY = size.height - 4.dp.toPx()
            clip.beatMarkersMs.forEach { beatMs ->
                val bx = ((beatMs / dur).coerceIn(0.02f, 0.98f)) * size.width
                drawCircle(color = Color(0xFFEF4444), radius = 3.5.dp.toPx(), center = Offset(bx, beatY))
                drawCircle(color = Color.White, radius = 1.2.dp.toPx(), center = Offset(bx, beatY))
            }
        }

        // Clip title badge floating cleanly on top-left of waveform
        Surface(
            shape = RoundedCornerShape(5.dp),
            color = Color.Black.copy(alpha = 0.55f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(3.dp)
        ) {
            Text(
                text = clip.title,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}
