package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.TalkingAvatarRenderer
import com.example.engine.TtsVoicePreset
import com.example.model.AvatarOverlayConfig
import com.example.model.AvatarPersonaStyle
import com.example.model.ProFeatureGate
import kotlinx.coroutines.delay

/**
 * Kept as a no-op stub so any legacy callers never render PRO badges.
 */
@Composable
fun ProBadgeChip(modifier: Modifier = Modifier) {
    // All tools and presets in Zuvio Cut are unlocked and free — no PRO badge rendered.
}

/**
 * Clean "Edit Everything Pro" Google Play Billing-ready upgrade modal with a working "Preview Free Demo" path.
 */
@Composable
fun EditEverythingProModal(
    requestedFeature: ProFeatureGate,
    onPreviewFreeDemo: (ProFeatureGate) -> Unit,
    onSimulatePlayBillingSubscribe: (planLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    var yearlySelected by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .testTag("edit_everything_pro_modal"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFFF59E0B), Color(0xFFEC4899))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Zuvio Cut Studio",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Google Play Billing Ready",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("pro_modal_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Pro modal")
                    }
                }

                // Highlighted Pro Feature Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF59E0B).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when (requestedFeature) {
                                ProFeatureGate.AI_TTS -> Icons.Rounded.RecordVoiceOver
                                ProFeatureGate.AI_AVATARS -> Icons.Rounded.FaceRetouchingNatural
                                ProFeatureGate.ANIMATED_FRAMES -> Icons.Rounded.AutoAwesome
                            },
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = requestedFeature.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = requestedFeature.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Pro Perks List (AI TTS + AI Avatars + Paid Animated Frame Decorations)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProFeatureLine("AI TTS Voiceover — unlimited studio voices & pacing")
                    ProFeatureLine("AI Talking Avatars — animated lip-sync presenters & auto cutout")
                    ProFeatureLine("Animated Frame Decorations — Creature ears, Angel wings, Will-o'-the-Wisp & more")
                }

                // Explicit Free Forever Promise Banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF10B981).copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.40f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = Color(0xFF059669),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "4K UHD Export, Optical Flow, Super Resolution, BG Cutout, Auto Captions & all Filters stay 100% FREE forever.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Play Billing Plan Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlanOptionCard(
                        title = "Monthly",
                        price = "$4.99 / mo",
                        subtitle = "Cancel anytime",
                        selected = !yearlySelected,
                        onClick = { yearlySelected = false },
                        modifier = Modifier.weight(1f)
                    )
                    PlanOptionCard(
                        title = "Yearly",
                        price = "$39.99 / yr",
                        subtitle = "Save 33%",
                        selected = yearlySelected,
                        onClick = { yearlySelected = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Primary Play Billing CTA
                Button(
                    onClick = {
                        onSimulatePlayBillingSubscribe(if (yearlySelected) "Yearly Pro ($39.99/yr)" else "Monthly Pro ($4.99/mo)")
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pro_subscribe_btn")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (yearlySelected) "Upgrade with Google Play • $39.99/yr" else "Upgrade with Google Play • $4.99/mo",
                        fontWeight = FontWeight.Bold
                    )
                }

                // Working Preview Free Demo CTA
                OutlinedButton(
                    onClick = { onPreviewFreeDemo(requestedFeature) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pro_preview_free_demo_btn")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Preview Free Demo (${requestedFeature.title})",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ProFeatureLine(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = Color(0xFFF59E0B),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PlanOptionCard(
    title: String,
    price: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(price, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Working AI TTS Studio (uses native Android TextToSpeech.synthesizeToFile to create a real
 * playable WAV voiceover clip with real decoded PCM waveform spikes on the Audio timeline).
 */
@Composable
fun AiTtsStudioModal(
    isGenerating: Boolean,
    onGenerateTts: (script: String, preset: TtsVoicePreset, pitch: Float, rate: Float) -> Unit,
    onDismiss: () -> Unit
) {
    var script by remember { mutableStateOf("Wait until you see this edit! Created right inside Zuvio Cut.") }
    var selectedPreset by remember { mutableStateOf(TtsVoicePreset.STUDIO_NARRATOR) }
    var pitch by remember { mutableFloatStateOf(selectedPreset.pitch) }
    var rate by remember { mutableFloatStateOf(selectedPreset.rate) }

    val quickScripts = listOf(
        "Wait until you see this edit!",
        "Top 3 viral editing tricks you need today.",
        "Follow for more behind the scenes!"
    )

    Dialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .testTag("ai_tts_studio_modal"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("AI TTS Voiceover", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    IconButton(onClick = { if (!isGenerating) onDismiss() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close AI TTS")
                    }
                }

                Text(
                    text = "Free Demo uses on-device Android speech synthesis to create a real playable WAV audio track with live waveform spikes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = script,
                    onValueChange = { script = it },
                    label = { Text("Voiceover Script") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_tts_script_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickScripts.forEachIndexed { idx, sample ->
                        FilterChip(
                            selected = script == sample,
                            onClick = { script = sample },
                            label = { Text("Hook ${idx + 1}", fontSize = 11.sp) }
                        )
                    }
                }

                Text("Voice Style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TtsVoicePreset.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { preset ->
                                val active = selectedPreset == preset
                                Surface(
                                    onClick = {
                                        selectedPreset = preset
                                        pitch = preset.pitch
                                        rate = preset.rate
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        if (active) 1.5.dp else 1.dp,
                                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(preset.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text(preset.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pitch: ${String.format("%.2f", pitch)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.7f..1.45f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Speed: ${String.format("%.2f", rate)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.7f..1.5f)
                    }
                }

                Button(
                    onClick = { onGenerateTts(script, selectedPreset, pitch, rate) },
                    enabled = !isGenerating && script.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ai_tts_generate_btn")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Synthesizing WAV & Waveform...")
                    } else {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Voiceover to Audio Track", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Working AI Talking Avatar Studio (Free Demo creates an animated lip-synced presenter overlay clip
 * on the Overlay track + paired TTS voiceover audio track, rendered live & exported to MP4).
 */
@Composable
fun AiAvatarStudioModal(
    isGenerating: Boolean,
    onGenerateAvatar: (persona: AvatarPersonaStyle, script: String, bgCutout: Boolean, showBadge: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedPersona by remember { mutableStateOf(AvatarPersonaStyle.STUDIO_HOST) }
    var script by remember { mutableStateOf("Hey everyone! Check out this quick cinematic edit.") }
    var bgCutout by remember { mutableStateOf(true) }
    var showBadge by remember { mutableStateOf(true) }

    var previewClockMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(40L)
            previewClockMs = (previewClockMs + 40L) % 4000L
        }
    }

    Dialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp)
                .testTag("ai_avatar_studio_modal"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.FaceRetouchingNatural, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("AI Talking Avatars", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    IconButton(onClick = { if (!isGenerating) onDismiss() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close AI Avatars")
                    }
                }

                // Live Animated Lip-Sync Preview Stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF121218)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawIntoCanvas { canvas ->
                            TalkingAvatarRenderer.drawTalkingAvatar(
                                canvas = canvas.nativeCanvas,
                                config = AvatarOverlayConfig(
                                    persona = selectedPersona,
                                    script = script,
                                    bgCutoutEnabled = bgCutout,
                                    showStudioBadge = showBadge
                                ),
                                width = size.width,
                                height = size.height,
                                clipElapsedMs = previewClockMs,
                                clipDurationMs = 4000L
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = if (bgCutout) "Live Lip-Sync • Transparent Cutout" else "Live Lip-Sync • Studio Circle",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Text("Presenter Persona", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AvatarPersonaStyle.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { persona ->
                                val active = selectedPersona == persona
                                Surface(
                                    onClick = { selectedPersona = persona },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) Color(persona.accentHex).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        if (active) 1.6.dp else 1.dp,
                                        if (active) Color(persona.accentHex) else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(Color(persona.accentHex))
                                        )
                                        Column {
                                            Text(persona.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                            Text(persona.subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = script,
                    onValueChange = { script = it },
                    label = { Text("Avatar Dialogue Script") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_avatar_script_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto BG Cutout", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text("Float talking presenter transparently over video", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = bgCutout, onCheckedChange = { bgCutout = it })
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live Voice EQ Badge", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text("Show animated audio badge below avatar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = showBadge, onCheckedChange = { showBadge = it })
                }

                Button(
                    onClick = { onGenerateAvatar(selectedPersona, script, bgCutout, showBadge) },
                    enabled = !isGenerating && script.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ai_avatar_generate_btn")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Building Lip-Sync Avatar & Voice...")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Lip-Sync Avatar to Timeline", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
