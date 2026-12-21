package com.example.clipsplit.ui.components

import android.opengl.GLSurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.clipsplit.media.VideoPreviewController
import com.example.clipsplit.model.AiDetectionState
import com.example.clipsplit.model.DualCamLayout
import com.example.clipsplit.model.FacecamMode
import com.example.clipsplit.model.SplitScreenConfig
import com.example.clipsplit.ui.theme.FlowBlack
import com.example.clipsplit.ui.theme.FlowError
import com.example.clipsplit.ui.theme.FlowGlassBorder
import com.example.clipsplit.ui.theme.FlowGlassFillStrong
import com.example.clipsplit.ui.theme.FlowTextSecondary
import com.example.clipsplit.ui.theme.FlowWhite
import kotlinx.coroutines.delay

@Composable
fun SplitPreviewCanvas(
    previewController: VideoPreviewController,
    config: SplitScreenConfig,
    aiState: AiDetectionState,
    isManuallyPinned: Boolean,
    onTransformStart: () -> Unit,
    onTransformMainVideo: (zoomFactor: Float, dx: Float, dy: Float) -> Unit,
    onSelectFacecamMode: (FacecamMode) -> Unit,
    onToggleDualLayout: () -> Unit,
    onSwapDualCams: () -> Unit,
    onTapPinCam: () -> Unit,
    onTapManualSelect: () -> Unit,
    onTapZoomChip: () -> Unit,
    onRetryAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isGesturingBottom by remember { mutableStateOf(false) }
    var gesturePulseKey by remember { mutableStateOf(0) }

    LaunchedEffect(gesturePulseKey) {
        if (gesturePulseKey > 0) {
            isGesturingBottom = true
            delay(900L)
            isGesturingBottom = false
        }
    }

    val latestOnTransformStart by rememberUpdatedState(onTransformStart)
    val latestOnTransform by rememberUpdatedState(onTransformMainVideo)
    val isDualMode = config.facecamMode == FacecamMode.DUAL

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(9f / 16f)
            .testTag("split_preview_canvas")
    ) {
        val totalWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val totalHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val splitRatio = config.splitRatio.coerceIn(0.25f, 0.45f)

        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).also { glView ->
                    previewController.attachSurfaceView(glView)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(splitRatio)
                    .align(Alignment.TopCenter)
                    .clickable(onClick = onTapPinCam)
                    .padding(8.dp)
                    .testTag("top_cam_tap_zone")
            ) {
                FacecamModeGlassToggle(
                    selectedMode = config.facecamMode,
                    onSelectMode = onSelectFacecamMode,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .testTag("facecam_mode_toggle")
                )

                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    AiStatusGlassChip(
                        aiState = aiState,
                        isDualMode = isDualMode,
                        isManuallyPinned = isManuallyPinned,
                        onTapPin = onTapPinCam,
                        onRetryAi = onRetryAi
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.BottomStart),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isDualMode) {
                        FlowFloatingOverlayChip(
                            text = stringResource(R.string.chip_pin_cam),
                            icon = Icons.Outlined.PersonOutline,
                            onClick = onTapPinCam,
                            modifier = Modifier.testTag("overlay_pin_cam_chip")
                        )
                    } else {
                        FlowFloatingOverlayChip(
                            text = stringResource(R.string.chip_manual_select),
                            icon = Icons.Outlined.CropFree,
                            onClick = onTapManualSelect,
                            modifier = Modifier.testTag("overlay_manual_select_chip")
                        )

                        val isStacked = config.dualCamLayout == DualCamLayout.STACKED
                        FlowFloatingOverlayChip(
                            text = stringResource(
                                if (isStacked) R.string.layout_stacked else R.string.layout_side_by_side
                            ),
                            icon = if (isStacked) Icons.Outlined.ViewAgenda else Icons.Outlined.ViewColumn,
                            onClick = onToggleDualLayout,
                            modifier = Modifier.testTag("dual_layout_toggle_chip")
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isDualMode,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                    val isStacked = config.dualCamLayout == DualCamLayout.STACKED
                    FlowFloatingOverlayChip(
                        text = stringResource(R.string.action_swap_short),
                        icon = if (isStacked) Icons.Outlined.SwapVert else Icons.Outlined.SwapHoriz,
                        onClick = onSwapDualCams,
                        modifier = Modifier.testTag("swap_cams_chip")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight((1f - splitRatio).coerceAtLeast(0.45f))
                    .align(Alignment.BottomCenter)
                    .pointerInput(totalWidthPx, totalHeightPx, splitRatio) {
                        var checkpointed = false
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (!checkpointed) {
                                latestOnTransformStart()
                                checkpointed = true
                            }
                            val dx = pan.x / totalWidthPx
                            val dy = pan.y / (totalHeightPx * (1f - splitRatio))
                            latestOnTransform(zoom, dx, dy)
                            gesturePulseKey++
                        }
                    }
                    .padding(10.dp)
                    .testTag("bottom_video_pan_zone")
            ) {
                FlowFloatingOverlayChip(
                    text = stringResource(R.string.chip_main_video),
                    icon = Icons.Outlined.SmartDisplay,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .testTag("overlay_main_video_chip")
                )

                val zoomLabel = if (kotlin.math.abs(config.mainZoom - 1.0f) > 0.02f) {
                    String.format("%.2f×", config.mainZoom)
                } else {
                    stringResource(R.string.chip_zoom)
                }
                FlowFloatingOverlayChip(
                    text = zoomLabel,
                    icon = Icons.Outlined.Search,
                    onClick = onTapZoomChip,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("overlay_zoom_chip")
                )

                AnimatedVisibility(
                    visible = isGesturingBottom,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                ) {
                    FlowFloatingOverlayChip(
                        text = String.format(
                            "%.2f×  •  PAN %.0f%%, %.0f%%",
                            config.mainZoom,
                            config.mainPanX * 100f,
                            config.mainPanY * 100f
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun FacecamModeGlassToggle(
    selectedMode: FacecamMode,
    onSelectMode: (FacecamMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = FlowGlassFillStrong,
        border = BorderStroke(1.dp, FlowGlassBorder)
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val singleSelected = selectedMode == FacecamMode.SINGLE
            Surface(
                onClick = { onSelectMode(FacecamMode.SINGLE) },
                shape = CircleShape,
                color = if (singleSelected) FlowWhite else Color.Transparent,
                modifier = Modifier.testTag("mode_single_cam_button")
            ) {
                Text(
                    text = stringResource(R.string.mode_one_cam_short),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (singleSelected) FlowBlack else FlowTextSecondary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }

            val dualSelected = selectedMode == FacecamMode.DUAL
            Surface(
                onClick = { onSelectMode(FacecamMode.DUAL) },
                shape = CircleShape,
                color = if (dualSelected) FlowWhite else Color.Transparent,
                modifier = Modifier.testTag("mode_dual_cam_button")
            ) {
                Text(
                    text = stringResource(R.string.mode_two_cams_short),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dualSelected) FlowBlack else FlowTextSecondary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun AiStatusGlassChip(
    aiState: AiDetectionState,
    isDualMode: Boolean,
    isManuallyPinned: Boolean,
    onTapPin: () -> Unit,
    onRetryAi: () -> Unit
) {
    when {
        aiState is AiDetectionState.Detecting -> {
            Surface(
                shape = CircleShape,
                color = FlowGlassFillStrong,
                border = BorderStroke(1.dp, FlowGlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.6.dp,
                        color = FlowWhite
                    )
                    Text(
                        text = stringResource(
                            if (isDualMode) R.string.status_ai_detecting_dual else R.string.status_ai_detecting
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = FlowWhite
                    )
                }
            }
        }

        isManuallyPinned -> {
            FlowFloatingOverlayChip(
                text = stringResource(R.string.status_manual_locked),
                icon = Icons.Outlined.CenterFocusWeak,
                onClick = onTapPin
            )
        }

        aiState is AiDetectionState.Success -> {
            FlowFloatingOverlayChip(
                text = stringResource(
                    if (isDualMode) R.string.status_ai_locked_dual else R.string.status_ai_locked
                ),
                icon = Icons.Outlined.AutoAwesome,
                onClick = onTapPin
            )
        }

        aiState is AiDetectionState.Error -> {
            FlowFloatingOverlayChip(
                text = stringResource(R.string.status_ai_retry),
                icon = Icons.Outlined.Refresh,
                onClick = onRetryAi,
                accentBorder = FlowError.copy(alpha = 0.55f)
            )
        }
    }
}
