package com.example.clipsplit.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.clipsplit.model.ExportResolution
import com.example.clipsplit.model.ExportState
import com.example.clipsplit.model.formatFileSize
import com.example.clipsplit.model.formatTimecode
import com.example.clipsplit.ui.theme.FlowError
import com.example.clipsplit.ui.theme.FlowGlassBorder
import com.example.clipsplit.ui.theme.FlowGlassBorderStrong
import com.example.clipsplit.ui.theme.FlowGlassFill
import com.example.clipsplit.ui.theme.FlowSurface
import com.example.clipsplit.ui.theme.FlowSurfaceHigh
import com.example.clipsplit.ui.theme.FlowTextSecondary
import com.example.clipsplit.ui.theme.FlowWhite
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBottomSheet(
    exportState: ExportState,
    selectedResolution: ExportResolution,
    trimmedDurationMs: Long,
    onSelectResolution: (ExportResolution) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onShareExportedVideo: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    if (exportState is ExportState.Idle) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = {
            if (exportState !is ExportState.Exporting) {
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = FlowSurface,
        contentColor = FlowWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (exportState) {
                is ExportState.Configuring -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.export_sheet_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = FlowWhite
                        )
                        Text(
                            text = stringResource(R.string.export_sheet_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = FlowTextSecondary
                        )
                    }

                    Surface(
                        color = FlowGlassFill,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, FlowGlassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "CLIP DURATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = FlowTextSecondary
                            )
                            Text(
                                text = "${formatTimecode(trimmedDurationMs)} • H.264 + AAC",
                                style = MaterialTheme.typography.labelSmall,
                                color = FlowWhite
                            )
                        }
                    }

                    ResolutionOptionPillCard(
                        title = stringResource(R.string.export_res_1080_title),
                        subtitle = stringResource(R.string.export_res_1080_desc),
                        icon = Icons.Outlined.HighQuality,
                        isSelected = selectedResolution == ExportResolution.FHD_1080P,
                        testTag = "export_option_1080p",
                        onClick = { onSelectResolution(ExportResolution.FHD_1080P) }
                    )

                    ResolutionOptionPillCard(
                        title = stringResource(R.string.export_res_720_title),
                        subtitle = stringResource(R.string.export_res_720_desc),
                        icon = Icons.Outlined.Speed,
                        isSelected = selectedResolution == ExportResolution.HD_720P,
                        testTag = "export_option_720p",
                        onClick = { onSelectResolution(ExportResolution.HD_720P) }
                    )

                    FlowGlassPillButton(
                        text = stringResource(R.string.action_start_export),
                        icon = Icons.Outlined.FileUpload,
                        onClick = onStartExport,
                        emphasized = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_export_button"),
                        minHeight = 52.dp
                    )
                }

                is ExportState.Exporting -> {
                    val percent = (exportState.progress * 100f).roundToInt().coerceIn(0, 100)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rendering ${exportState.resolution.width}×${exportState.resolution.height}",
                            style = MaterialTheme.typography.titleLarge,
                            color = FlowWhite
                        )
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.titleLarge,
                            color = FlowWhite
                        )
                    }

                    LinearProgressIndicator(
                        progress = { exportState.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = FlowWhite,
                        trackColor = FlowSurfaceHigh,
                        strokeCap = StrokeCap.Round
                    )

                    Text(
                        text = exportState.stageLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = FlowTextSecondary
                    )

                    FlowGlassPillButton(
                        text = stringResource(R.string.action_cancel_export),
                        onClick = onCancelExport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cancel_export_button"),
                        minHeight = 48.dp
                    )
                }

                is ExportState.Success -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = FlowWhite,
                            modifier = Modifier.size(30.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.export_complete_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = FlowWhite
                            )
                            Text(
                                text = "${stringResource(R.string.export_saved_gallery)} • ${
                                    formatFileSize(exportState.fileSizeBytes)
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = FlowTextSecondary
                            )
                        }
                    }

                    Surface(
                        color = FlowGlassFill,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, FlowGlassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = exportState.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = FlowWhite,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FlowGlassPillButton(
                            text = stringResource(R.string.action_done),
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_done_button"),
                            minHeight = 50.dp
                        )

                        FlowGlassPillButton(
                            text = stringResource(R.string.action_share_video),
                            icon = Icons.Outlined.Share,
                            onClick = { onShareExportedVideo(exportState.outputUri) },
                            emphasized = true,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("share_exported_video_button"),
                            minHeight = 50.dp
                        )
                    }
                }

                is ExportState.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = FlowError,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = stringResource(R.string.export_failed_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = FlowWhite
                        )
                    }

                    Text(
                        text = exportState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = FlowTextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FlowGlassPillButton(
                            text = stringResource(R.string.action_cancel),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            minHeight = 48.dp
                        )
                        FlowGlassPillButton(
                            text = stringResource(R.string.action_try_again),
                            onClick = onStartExport,
                            emphasized = true,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("retry_export_button"),
                            minHeight = 48.dp
                        )
                    }
                }

                ExportState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun ResolutionOptionPillCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) FlowWhite.copy(alpha = 0.12f) else FlowGlassFill,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) FlowGlassBorderStrong else FlowGlassBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) FlowWhite else FlowTextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = FlowWhite
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = FlowTextSecondary
                )
            }
            Icon(
                imageVector = if (isSelected) {
                    Icons.Outlined.RadioButtonChecked
                } else {
                    Icons.Outlined.RadioButtonUnchecked
                },
                contentDescription = null,
                tint = if (isSelected) FlowWhite else FlowTextSecondary
            )
        }
    }
}
