package com.example.ui.editor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.engine.AudioExportFormat
import com.example.engine.ExportResolution
import com.example.engine.ExportResult
import com.example.engine.ExportSettingsConfig
import com.example.engine.FrameCompositor
import com.example.model.ProjectTimeline
import com.example.model.TimelineExportSegment
import com.example.ui.dashboard.formatTimecode
import com.example.ui.icons.StudioIcons
import com.example.ui.theme.TimecodeTextStyle
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted
import com.example.viewmodel.ExportUiState
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Full-Screen Pro Export Settings screen replacing the basic 3-button popup.
 * Supports:
 * - Top-left X close / cancel button returning immediately to active timeline
 * - Live project thumbnail preview + Auto | Manual segmented pill + live summary
 * - Export Audio Only toggle with M4A (AAC) | WAV format pill
 * - Stepped Resolution (144p..1440p), FPS (24..60), and Bitrate (1.0..100.0 Mbps) sliders with tick marks
 * - Inline Break Marker Batch Export checklist when Breaks exist
 * - Live Estimated File Size & full-width hardware-accelerated Export CTA
 */
@Composable
fun ExportVideoModal(
    projectTitle: String,
    timeline: ProjectTimeline,
    compositor: FrameCompositor,
    playheadMs: Long,
    aspectRatioLabel: String,
    durationMs: Long,
    exportSegments: List<TimelineExportSegment>,
    exportState: ExportUiState,
    onStartExport: (ExportSettingsConfig, List<TimelineExportSegment>?) -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hasBreakSegments = exportSegments.size > 1

    var isAutoMode by remember { mutableStateOf(true) }
    var resIndex by remember { mutableIntStateOf(ExportResolution.entries.indexOf(ExportResolution.P_1080)) }
    var fpsIndex by remember { mutableIntStateOf(ExportSettingsConfig.SUPPORTED_FPS.indexOf(30)) }
    var bitrateMbps by remember {
        mutableFloatStateOf(ExportSettingsConfig.recommendedBitrateMbps(ExportResolution.P_1080, 30))
    }
    var audioOnly by remember { mutableStateOf(false) }
    var audioFormat by remember { mutableStateOf(AudioExportFormat.M4A_AAC) }

    // Default Batch Export ON whenever 1+ Break Markers divide the timeline
    var batchExportEnabled by remember(hasBreakSegments) { mutableStateOf(hasBreakSegments) }
    var checkedPartNumbers by remember(exportSegments) {
        mutableStateOf(exportSegments.map { it.partNumber }.toSet())
    }
    val selectedSegments = remember(exportSegments, checkedPartNumbers) {
        exportSegments.filter { it.partNumber in checkedPartNumbers }
    }

    val currentResolution = ExportResolution.entries[resIndex.coerceIn(0, ExportResolution.entries.lastIndex)]
    val currentFps = ExportSettingsConfig.SUPPORTED_FPS[fpsIndex.coerceIn(0, ExportSettingsConfig.SUPPORTED_FPS.lastIndex)]
    val effectiveBitrate = if (isAutoMode) {
        ExportSettingsConfig.recommendedBitrateMbps(currentResolution, currentFps)
    } else {
        bitrateMbps.coerceIn(1.0f, 100.0f)
    }

    val currentConfig = ExportSettingsConfig(
        isAutoMode = isAutoMode,
        resolution = currentResolution,
        fps = currentFps,
        bitrateMbps = effectiveBitrate,
        audioOnly = audioOnly,
        audioFormat = audioFormat
    )

    // Render crisp live frame thumbnail snapshot once for the Export preview hero
    val previewThumbnail = remember(timeline, playheadMs) {
        runCatching {
            val ratio = timeline.effectiveAspectRatio()
            val thumbH = 360
            val thumbW = (thumbH * ratio).roundToInt().coerceIn(180, 540)
            val bmp = Bitmap.createBitmap(thumbW, thumbH, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            compositor.renderFrame(
                canvas = canvas,
                width = thumbW.toFloat(),
                height = thumbH.toFloat(),
                timeline = timeline,
                playheadMs = playheadMs,
                beforeAfterSplitRatio = null,
                isPlaying = false,
                isExport = false
            )
            bmp
        }.getOrNull()
    }
    DisposableEffect(previewThumbnail) {
        onDispose { previewThumbnail?.recycle() }
    }

    val effectiveDurationMs = if (hasBreakSegments && batchExportEnabled) {
        selectedSegments.sumOf { it.durationMs }.coerceAtLeast(250L)
    } else {
        durationMs.coerceAtLeast(250L)
    }
    val estimatedSizeLabel = remember(currentConfig, effectiveDurationMs) {
        ExportSettingsConfig.formatFileSize(currentConfig.estimatedFileSizeBytes(effectiveDurationMs))
    }

    fun startExportNow() {
        val segmentsToExport = if (hasBreakSegments && batchExportEnabled) {
            selectedSegments.ifEmpty { return }
        } else {
            null
        }
        onStartExport(currentConfig, segmentsToExport)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Always start export regardless of notification permission decision
        startExportNow()
    }

    fun handleCloseOrCancel() {
        // Minimize/dismiss back to timeline; active export keeps running in background.
        // Only the explicit 'Cancel Export' button cancels the background export service.
        onDismiss()
    }

    fun launchExport() {
        if (hasBreakSegments && batchExportEnabled && selectedSegments.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        startExportNow()
    }

    BackHandler {
        handleCloseOrCancel()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("export_settings_fullscreen"),
        color = ZuvioObsidian,
        contentColor = ZuvioSilver
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top App Bar with Top-Left '✕' Close / Cancel Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = ::handleCloseOrCancel,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("export_close_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(ZuvioCharcoal)
                            .border(1.dp, ZuvioBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (exportState is ExportUiState.Exporting) "Minimize export" else "Close export settings",
                            tint = ZuvioSilver,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when (exportState) {
                            is ExportUiState.Idle -> "Export"
                            is ExportUiState.Exporting -> "Exporting..."
                            is ExportUiState.Completed -> "Export Ready"
                            is ExportUiState.Error -> "Export Notice"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = ZuvioSilver,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = projectTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = ZuvioSilverMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Right spacer balancing the top-left close button
                Spacer(Modifier.size(48.dp))
            }

            HorizontalDivider(color = ZuvioBorder)

            // Main scrollable body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Centered Video Thumbnail Preview Hero
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val thumbRatio = timeline.effectiveAspectRatio()
                    Box(
                        modifier = Modifier
                            .height(168.dp)
                            .aspectRatio(thumbRatio)
                            .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0E1017))
                            .border(1.2.dp, ZuvioBorder, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewThumbnail != null && !previewThumbnail.isRecycled) {
                            Image(
                                bitmap = previewThumbnail.asImageBitmap(),
                                contentDescription = "Export frame preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                        if (audioOnly) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = "Audio only",
                                        tint = ZuvioCyan,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = audioFormat.extension.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                        // Bottom duration + ratio pill
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = "$aspectRatioLabel • ${formatTimecode(durationMs)}",
                                style = TimecodeTextStyle.copy(fontSize = 10.sp),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                when (exportState) {
                    is ExportUiState.Idle -> {
                        // Export Setting Header + Auto | Manual Segmented Pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Export Setting",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ZuvioSilver,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = currentConfig.summarySubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuvioCrimson,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("export_live_summary")
                                )
                            }

                            // Auto | Manual Segmented Pill
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ZuvioElevated,
                                border = BorderStroke(1.dp, ZuvioBorder)
                            ) {
                                Row(modifier = Modifier.padding(3.dp)) {
                                    listOf(true to "Auto", false to "Manual").forEach { (autoVal, label) ->
                                        val selected = isAutoMode == autoVal
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .clickable {
                                                    isAutoMode = autoVal
                                                    if (autoVal) {
                                                        resIndex = ExportResolution.entries.indexOf(ExportResolution.P_1080)
                                                        fpsIndex = ExportSettingsConfig.SUPPORTED_FPS.indexOf(30)
                                                        bitrateMbps = ExportSettingsConfig.recommendedBitrateMbps(
                                                            ExportResolution.P_1080,
                                                            30
                                                        )
                                                    }
                                                }
                                                .testTag("export_mode_${label.lowercase()}"),
                                            shape = RoundedCornerShape(9.dp),
                                            color = if (selected) ZuvioCrimson else Color.Transparent
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) Color.White else ZuvioSilverMuted,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Export Audio Only Toggle Row + Inline M4A/WAV Format Selector
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ZuvioCharcoal,
                            border = BorderStroke(1.dp, if (audioOnly) ZuvioCrimson else ZuvioBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(ZuvioCrimson.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Audiotrack,
                                                contentDescription = null,
                                                tint = ZuvioCrimson,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "Export Audio Only",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = ZuvioSilver,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (audioOnly) "Mixed timeline audio • ${audioFormat.label}" else "Extract audio track without video",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ZuvioSilverMuted
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = audioOnly,
                                        onCheckedChange = { audioOnly = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = ZuvioCrimson
                                        ),
                                        modifier = Modifier.testTag("export_audio_only_toggle")
                                    )
                                }

                                AnimatedVisibility(
                                    visible = audioOnly,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AudioExportFormat.entries.forEach { fmt ->
                                            val active = audioFormat == fmt
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(42.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { audioFormat = fmt }
                                                    .testTag("export_audio_fmt_${fmt.extension}"),
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (active) ZuvioCrimson else ZuvioElevated,
                                                border = BorderStroke(1.dp, if (active) ZuvioCrimson else ZuvioBorder)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = fmt.label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (active) Color.White else ZuvioSilver,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Video Parameter Sliders (Collapsed when Export Audio Only is ON)
                        AnimatedVisibility(
                            visible = !audioOnly,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ZuvioCharcoal,
                                border = BorderStroke(1.dp, ZuvioBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    // 1. Resolution Slider (144p, 360p, 540p, 720p, 1080p, 1440p)
                                    SteppedExportSliderSection(
                                        title = "Resolution",
                                        badgeValue = currentResolution.label,
                                        valueIndex = resIndex,
                                        ticks = ExportResolution.entries.map { it.label },
                                        onIndexChanged = { nextIdx ->
                                            resIndex = nextIdx
                                            isAutoMode = false
                                            val r = ExportResolution.entries[nextIdx]
                                            bitrateMbps = ExportSettingsConfig.recommendedBitrateMbps(r, currentFps)
                                        },
                                        testTag = "export_resolution_slider"
                                    )

                                    HorizontalDivider(color = ZuvioBorder)

                                    // 2. FPS Slider (24, 25, 30, 50, 60)
                                    SteppedExportSliderSection(
                                        title = "FPS",
                                        badgeValue = "${currentFps}fps",
                                        valueIndex = fpsIndex,
                                        ticks = ExportSettingsConfig.SUPPORTED_FPS.map { it.toString() },
                                        onIndexChanged = { nextIdx ->
                                            fpsIndex = nextIdx
                                            isAutoMode = false
                                            val f = ExportSettingsConfig.SUPPORTED_FPS[nextIdx]
                                            bitrateMbps = ExportSettingsConfig.recommendedBitrateMbps(currentResolution, f)
                                        },
                                        testTag = "export_fps_slider"
                                    )

                                    HorizontalDivider(color = ZuvioBorder)

                                    // 3. Average Bitrate (Mbps) Continuous Slider (1.0 .. 100.0 Mbps)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Average Bitrate (Mbps)",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = ZuvioSilver,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = if (isAutoMode) "Recommended for ${currentResolution.label} / ${currentFps}fps" else "Manual bitrate override",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ZuvioSilverMuted
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = ZuvioCrimson.copy(alpha = 0.14f),
                                                border = BorderStroke(1.dp, ZuvioCrimson.copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = String.format(Locale.US, "%.1f", effectiveBitrate),
                                                    style = TimecodeTextStyle.copy(fontSize = 13.sp),
                                                    color = ZuvioCrimson,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                        .testTag("export_bitrate_badge")
                                                )
                                            }
                                        }

                                        Slider(
                                            value = effectiveBitrate,
                                            onValueChange = { v ->
                                                isAutoMode = false
                                                bitrateMbps = ((v * 10f).roundToInt() / 10f).coerceIn(1.0f, 100.0f)
                                            },
                                            valueRange = 1.0f..100.0f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = ZuvioCrimson,
                                                activeTrackColor = ZuvioCrimson,
                                                inactiveTrackColor = ZuvioElevated
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("export_bitrate_slider")
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            listOf("1.0", "25", "50", "75", "100").forEach { mark ->
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(1.5.dp)
                                                            .height(5.dp)
                                                            .background(ZuvioBorder)
                                                    )
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = mark,
                                                        style = TimecodeTextStyle.copy(fontSize = 10.sp),
                                                        color = ZuvioSilverMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Inline Break Marker Batch Parts Selector (when Break Markers exist on timeline)
                        if (hasBreakSegments) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ZuvioCharcoal,
                                border = BorderStroke(
                                    1.dp,
                                    if (batchExportEnabled) ZuvioCrimson else ZuvioBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_batch_parts_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = StudioIcons.BreakSlice,
                                                contentDescription = null,
                                                tint = ZuvioCrimson,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Batch Export All Parts (${exportSegments.size} Clips)",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ZuvioSilver
                                                )
                                                Text(
                                                    text = if (batchExportEnabled) {
                                                        "Exports separate Part 1, Part 2... files"
                                                    } else {
                                                        "Off — exporting 1 combined file"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ZuvioSilverMuted
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = batchExportEnabled,
                                            onCheckedChange = { batchExportEnabled = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = ZuvioCrimson
                                            ),
                                            modifier = Modifier.testTag("export_batch_mode_toggle")
                                        )
                                    }

                                    if (batchExportEnabled) {
                                        HorizontalDivider(color = ZuvioBorder)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Select Parts (${selectedSegments.size}/${exportSegments.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ZuvioCrimson
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Text(
                                                    text = "All",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ZuvioCyan,
                                                    modifier = Modifier
                                                        .clickable {
                                                            checkedPartNumbers = exportSegments.map { it.partNumber }.toSet()
                                                        }
                                                        .testTag("export_parts_select_all")
                                                )
                                                Text(
                                                    text = "None",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ZuvioSilverMuted,
                                                    modifier = Modifier
                                                        .clickable { checkedPartNumbers = emptySet() }
                                                        .testTag("export_parts_select_none")
                                                )
                                            }
                                        }

                                        exportSegments.forEach { seg ->
                                            val checked = seg.partNumber in checkedPartNumbers
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        checkedPartNumbers = if (checked) {
                                                            checkedPartNumbers - seg.partNumber
                                                        } else {
                                                            checkedPartNumbers + seg.partNumber
                                                        }
                                                    }
                                                    .padding(vertical = 3.dp)
                                                    .testTag("export_part_checkbox_${seg.partNumber}"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = { isChecked ->
                                                        checkedPartNumbers = if (isChecked) {
                                                            checkedPartNumbers + seg.partNumber
                                                        } else {
                                                            checkedPartNumbers - seg.partNumber
                                                        }
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = ZuvioCrimson),
                                                    modifier = Modifier.size(28.dp)
                                                )
                                                Text(
                                                    text = seg.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ZuvioSilver
                                                )
                                                Text(
                                                    text = "${formatTimecode(seg.startMs)} – ${formatTimecode(seg.endMs)}",
                                                    style = TimecodeTextStyle.copy(fontSize = 10.sp),
                                                    color = ZuvioSilverMuted,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = String.format(Locale.US, "%.1fs", seg.durationMs / 1000f),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ZuvioCrimson
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is ExportUiState.Exporting -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = ZuvioCharcoal,
                            border = BorderStroke(1.dp, ZuvioBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "${(exportState.progress * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = ZuvioCrimson,
                                    fontWeight = FontWeight.Black
                                )
                                LinearProgressIndicator(
                                    progress = { exportState.progress.coerceIn(0f, 1f) },
                                    color = ZuvioCrimson,
                                    trackColor = ZuvioElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .testTag("export_progress_bar")
                                )
                                Text(
                                    text = exportState.statusMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ZuvioSilver,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Continues in background • ${currentConfig.summarySubtitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ZuvioSilverMuted
                                )
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = onCancelExport,
                                    border = BorderStroke(1.2.dp, ZuvioCrimson),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("export_cancel_render_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = ZuvioCrimson,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Cancel Export",
                                        color = ZuvioCrimson,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    is ExportUiState.Completed -> {
                        val results = exportState.results
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = ZuvioCharcoal,
                            border = BorderStroke(1.dp, ZuvioBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = ZuvioCyan,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (results.size > 1) {
                                                "Exported ${results.size} Separate Files"
                                            } else {
                                                results.first().fileName
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ZuvioSilver,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val isAudio = results.firstOrNull()?.isAudioOnly == true
                                        val isStreamCopy = results.any { it.isStreamCopy }
                                        Text(
                                            text = when {
                                                isAudio -> "Saved to Music / Zuvio Cut • Ready to share."
                                                isStreamCopy && results.all { it.isStreamCopy } -> "Instant stream copy • Saved to Movies / Zuvio Cut."
                                                else -> "Saved watermark-free MP4 to Movies / Zuvio Cut."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ZuvioSilverMuted
                                        )
                                    }
                                }

                                if (results.size > 1) {
                                    results.forEach { res ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = ZuvioElevated,
                                            border = BorderStroke(1.dp, ZuvioBorder),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = res.fileName,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = ZuvioSilver,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = formatTimecode(res.durationMs),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ZuvioSilverMuted
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { shareExportedMedia(context, listOf(res)) },
                                                    modifier = Modifier.size(38.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Share,
                                                        contentDescription = "Share ${res.fileName}",
                                                        tint = ZuvioCrimson,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = { shareExportedMedia(context, results) },
                                    border = BorderStroke(1.dp, ZuvioBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("export_share_video_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = ZuvioSilver, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (results.size > 1) "Share All ${results.size} Files" else "Share / Save Copy",
                                        color = ZuvioSilver,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    is ExportUiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ZuvioCharcoal,
                            border = BorderStroke(1.dp, ZuvioCrimsonBright),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = ZuvioCrimsonBright)
                                Text(exportState.message, style = MaterialTheme.typography.bodyMedium, color = ZuvioSilver)
                            }
                        }
                    }
                }
            }

            // Bottom Sticky Footer: Live Estimated File Size + Full-Width Export CTA
            Surface(
                color = ZuvioCharcoal,
                border = BorderStroke(1.dp, ZuvioBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (exportState is ExportUiState.Idle) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Estimated File Size",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZuvioSilverMuted,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = estimatedSizeLabel,
                                style = TimecodeTextStyle.copy(fontSize = 14.sp),
                                color = ZuvioSilver,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.testTag("export_estimated_size")
                            )
                        }

                        val canStart = !hasBreakSegments || !batchExportEnabled || selectedSegments.isNotEmpty()
                        Button(
                            onClick = ::launchExport,
                            enabled = canStart,
                            colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("confirm_start_export")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    hasBreakSegments && batchExportEnabled -> "Export ${selectedSegments.size} Parts"
                                    audioOnly -> "Export ${audioFormat.extension.uppercase()} Audio"
                                    else -> "Export"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else if (exportState is ExportUiState.Completed) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("export_done_button")
                        ) {
                            Text("Back to Timeline", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    } else if (exportState is ExportUiState.Error) {
                        Button(
                            onClick = ::launchExport,
                            colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("Retry Export", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SteppedExportSliderSection(
    title: String,
    badgeValue: String,
    valueIndex: Int,
    ticks: List<String>,
    onIndexChanged: (Int) -> Unit,
    testTag: String
) {
    val maxIdx = (ticks.size - 1).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = ZuvioSilver,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ZuvioElevated,
                border = BorderStroke(1.dp, ZuvioBorder)
            ) {
                Text(
                    text = badgeValue,
                    style = TimecodeTextStyle.copy(fontSize = 12.sp),
                    color = ZuvioCrimson,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Slider(
            value = valueIndex.coerceIn(0, maxIdx).toFloat(),
            onValueChange = { raw ->
                val snapped = raw.roundToInt().coerceIn(0, maxIdx)
                if (snapped != valueIndex) onIndexChanged(snapped)
            },
            valueRange = 0f..maxIdx.toFloat(),
            steps = (ticks.size - 2).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = ZuvioCrimson,
                activeTrackColor = ZuvioCrimson,
                inactiveTrackColor = ZuvioElevated,
                activeTickColor = Color.White.copy(alpha = 0.7f),
                inactiveTickColor = ZuvioSilverMuted.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )

        // Tick marks & crisp labels directly beneath each stop
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ticks.forEachIndexed { idx, label ->
                val active = idx == valueIndex
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onIndexChanged(idx) }
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .height(5.dp)
                            .background(if (active) ZuvioCrimson else ZuvioBorder)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = TimecodeTextStyle.copy(fontSize = 10.sp),
                        color = if (active) ZuvioCrimson else ZuvioSilverMuted,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

private fun shareExportedMedia(context: Context, results: List<ExportResult>) {
    val uris = ArrayList<Uri>()
    results.forEach { res ->
        val u = res.galleryUri ?: runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                res.cacheFile
            )
        }.getOrNull()
        if (u != null) uris.add(u)
    }
    if (uris.isEmpty()) return

    val mime = if (results.all { it.isAudioOnly }) results.first().mimeType else "video/mp4"
    val shareIntent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mime
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share Exported Media"))
}
