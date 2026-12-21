package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiDetectionState
import com.example.model.DualCamLayout
import com.example.model.FacecamMode
import com.example.model.SplitScreenConfig
import com.example.ui.theme.FlowBlack
import com.example.ui.theme.FlowGlassBorder
import com.example.ui.theme.FlowGlassBorderSubtle
import com.example.ui.theme.FlowGlassFill
import com.example.ui.theme.FlowSurface
import com.example.ui.theme.FlowSurfaceHigh
import com.example.ui.theme.FlowTextSecondary
import com.example.ui.theme.FlowWhite
import kotlin.math.roundToInt

/**
 * Minimal Google Flow dark frosted-glass bottom sheet for Face-Cam mode (1 or 2 Cams),
 * Dual Cam layout & swap, precision Split Ratio (25%-45%), Zoom slider (0.40x-3.00x),
 * Fit Width, Reset Framing, AI Auto-Detect, and switching source clips.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FramingOptionsSheet(
    visible: Boolean,
    config: SplitScreenConfig,
    aiState: AiDetectionState,
    onSelectFacecamMode: (FacecamMode) -> Unit,
    onToggleDualLayout: () -> Unit,
    onSwapDualCams: () -> Unit,
    onOpenManualSelect: () -> Unit,
    onSplitRatioChange: (Float) -> Unit,
    onMainZoomChange: (Float) -> Unit,
    onFitWidth: () -> Unit,
    onSliderDragStart: () -> Unit,
    onResetFraming: () -> Unit,
    onRetryAiDetect: () -> Unit,
    onImportGallery: () -> Unit,
    onBrowseFiles: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val splitPercent = (config.splitRatio * 100f).roundToInt()
    val isDualMode = config.facecamMode == FacecamMode.DUAL
    var splitCheckpointed by remember { mutableStateOf(false) }
    var zoomCheckpointed by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Text(
                text = stringResource(R.string.studio_options_title),
                style = MaterialTheme.typography.headlineSmall,
                color = FlowWhite
            )

            // Face-Cam Mode Row: 1 Face-Cam vs 2 Face-Cams + Dual Layout / Swap / Manual Select
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_cam_mode),
                        style = MaterialTheme.typography.titleSmall,
                        color = FlowWhite
                    )
                    Surface(
                        shape = CircleShape,
                        color = FlowGlassFill,
                        border = BorderStroke(1.dp, FlowGlassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Surface(
                                onClick = { onSelectFacecamMode(FacecamMode.SINGLE) },
                                shape = CircleShape,
                                color = if (!isDualMode) FlowWhite else Color.Transparent,
                                modifier = Modifier.testTag("sheet_mode_one_cam")
                            ) {
                                Text(
                                    text = stringResource(R.string.mode_one_cam),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!isDualMode) FlowBlack else FlowTextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                onClick = { onSelectFacecamMode(FacecamMode.DUAL) },
                                shape = CircleShape,
                                color = if (isDualMode) FlowWhite else Color.Transparent,
                                modifier = Modifier.testTag("sheet_mode_two_cams")
                            ) {
                                Text(
                                    text = stringResource(R.string.mode_two_cams),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDualMode) FlowBlack else FlowTextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                if (isDualMode) {
                    val isStacked = config.dualCamLayout == DualCamLayout.STACKED
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onToggleDualLayout,
                            shape = CircleShape,
                            color = FlowGlassFill,
                            border = BorderStroke(1.dp, FlowGlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_dual_layout_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isStacked) Icons.Outlined.ViewAgenda else Icons.Outlined.ViewColumn,
                                    contentDescription = null,
                                    tint = FlowWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (isStacked) R.string.layout_stacked else R.string.layout_side_by_side
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FlowWhite
                                )
                            }
                        }

                        Surface(
                            onClick = onSwapDualCams,
                            shape = CircleShape,
                            color = FlowGlassFill,
                            border = BorderStroke(1.dp, FlowGlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_swap_cams_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isStacked) Icons.Outlined.SwapVert else Icons.Outlined.SwapHoriz,
                                    contentDescription = null,
                                    tint = FlowWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_swap_cams),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FlowWhite
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                onDismiss()
                                onOpenManualSelect()
                            },
                            shape = CircleShape,
                            color = FlowGlassFill,
                            border = BorderStroke(1.dp, FlowGlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_manual_select_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CropFree,
                                    contentDescription = null,
                                    tint = FlowWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.chip_manual_select),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FlowWhite
                                )
                            }
                        }
                    }
                }
            }

            // Split Ratio Slider (25% - 45%)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_split_ratio),
                        style = MaterialTheme.typography.titleSmall,
                        color = FlowWhite
                    )
                    Surface(
                        shape = CircleShape,
                        color = FlowGlassFill,
                        border = BorderStroke(1.dp, FlowGlassBorder)
                    ) {
                        Text(
                            text = "$splitPercent% / ${100 - splitPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = FlowWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Slider(
                    value = config.splitRatio,
                    onValueChange = { value ->
                        if (!splitCheckpointed) {
                            onSliderDragStart()
                            splitCheckpointed = true
                        }
                        onSplitRatioChange(value)
                    },
                    onValueChangeFinished = { splitCheckpointed = false },
                    valueRange = 0.25f..0.45f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("split_ratio_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = FlowWhite,
                        activeTrackColor = FlowWhite,
                        inactiveTrackColor = FlowSurfaceHigh
                    )
                )
            }

            // Main Video Zoom Slider (0.40x - 3.00x) + one-tap Fit Width chip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_main_zoom),
                        style = MaterialTheme.typography.titleSmall,
                        color = FlowWhite
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onFitWidth,
                            shape = CircleShape,
                            color = FlowGlassFill,
                            border = BorderStroke(1.dp, FlowGlassBorder),
                            modifier = Modifier.testTag("fit_width_chip")
                        ) {
                            Text(
                                text = stringResource(R.string.action_fit_width),
                                style = MaterialTheme.typography.labelSmall,
                                color = FlowWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = FlowGlassFill,
                            border = BorderStroke(1.dp, FlowGlassBorder)
                        ) {
                            Text(
                                text = String.format("%.2f×", config.mainZoom),
                                style = MaterialTheme.typography.labelSmall,
                                color = FlowWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Slider(
                    value = config.mainZoom,
                    onValueChange = { value ->
                        if (!zoomCheckpointed) {
                            onSliderDragStart()
                            zoomCheckpointed = true
                        }
                        onMainZoomChange(value)
                    },
                    onValueChangeFinished = { zoomCheckpointed = false },
                    valueRange = 0.40f..3.0f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("main_zoom_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = FlowWhite,
                        activeTrackColor = FlowWhite,
                        inactiveTrackColor = FlowSurfaceHigh
                    )
                )
            }

            // Reset & AI Auto-Detect pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowGlassPillButton(
                    text = stringResource(R.string.action_reset_framing),
                    icon = Icons.Outlined.RestartAlt,
                    onClick = onResetFraming,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reset_framing_button")
                )

                FlowGlassPillButton(
                    text = stringResource(
                        if (isDualMode) R.string.action_ai_redetect_dual else R.string.action_ai_redetect
                    ),
                    icon = Icons.Outlined.AutoAwesome,
                    enabled = aiState !is AiDetectionState.Detecting,
                    onClick = {
                        onDismiss()
                        onRetryAiDetect()
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("ai_redetect_button")
                )
            }

            HorizontalDivider(color = FlowGlassBorderSubtle)

            // Replace Clip Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowGlassPillButton(
                    text = stringResource(R.string.action_import_gallery),
                    icon = Icons.Outlined.VideoLibrary,
                    onClick = {
                        onDismiss()
                        onImportGallery()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_import_gallery_button")
                )

                FlowGlassPillButton(
                    text = stringResource(R.string.action_browse_mp4),
                    icon = Icons.Outlined.FolderOpen,
                    onClick = {
                        onDismiss()
                        onBrowseFiles()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_browse_files_button")
                )
            }
        }
    }
}
