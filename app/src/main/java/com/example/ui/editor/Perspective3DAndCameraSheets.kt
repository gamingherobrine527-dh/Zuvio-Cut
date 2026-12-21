package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.Camera3DEvaluator
import com.example.model.CameraTrackConfig
import com.example.model.CollageMaskShape
import com.example.model.CollagePrintConfig
import com.example.model.CollagePrintEffectType
import com.example.model.Text3DPerspectiveConfig
import com.example.model.TimelineClip
import com.example.model.WallBlendMode
import kotlin.math.roundToInt

/**
 * Dedicated 3D Perspective Wall-Warp, Two-Wall Corner Fold & Wall-Paint Surface Blend Panel.
 * While open, PreviewCanvasPanel automatically switches the selected text box to 4 draggable corner pins!
 */
@Composable
fun Text3DPerspectiveDrawer(
    clip: TimelineClip,
    onUpdatePerspective: ((Text3DPerspectiveConfig) -> Text3DPerspectiveConfig) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = clip.textConfig?.perspective3d ?: Text3DPerspectiveConfig()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp)
            .testTag("text_3d_perspective_drawer")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewInAr,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "3D Perspective & Wall Warp",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Drag the 4 glowing corner pins on the canvas",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Switch(
                        checked = cfg.enabled,
                        onCheckedChange = { on -> onUpdatePerspective { it.copy(enabled = on) } },
                        modifier = Modifier.testTag("text_3d_enable_switch")
                    )
                    Button(
                        onClick = onDone,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("text_3d_done_btn")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Done", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1-Tap Wall Vanishing & Perspective Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WallPresetChip("Left Wall") {
                        onUpdatePerspective {
                            Text3DPerspectiveConfig(
                                enabled = true,
                                tiltXDeg = 4f,
                                turnYDeg = -34f,
                                spinZDeg = -2f,
                                perspectiveDistance = 0.42f,
                                extrusionDepth = 6f,
                                pinTlY = -0.05f,
                                pinTrY = 0.06f,
                                pinBlY = 0.05f,
                                pinBrY = -0.06f,
                                surfaceBlendMode = WallBlendMode.STONE_BRICK_OVERLAY,
                                surfaceBlendStrength = 0.36f
                            )
                        }
                    }
                    WallPresetChip("Right Wall") {
                        onUpdatePerspective {
                            Text3DPerspectiveConfig(
                                enabled = true,
                                tiltXDeg = 4f,
                                turnYDeg = 34f,
                                spinZDeg = 2f,
                                perspectiveDistance = 0.42f,
                                extrusionDepth = 6f,
                                pinTlY = 0.06f,
                                pinTrY = -0.05f,
                                pinBlY = -0.06f,
                                pinBrY = 0.05f,
                                surfaceBlendMode = WallBlendMode.STONE_BRICK_OVERLAY,
                                surfaceBlendStrength = 0.36f
                            )
                        }
                    }
                    WallPresetChip("Floor / Street") {
                        onUpdatePerspective {
                            Text3DPerspectiveConfig(
                                enabled = true,
                                tiltXDeg = 52f,
                                turnYDeg = 0f,
                                spinZDeg = 0f,
                                perspectiveDistance = 0.36f,
                                extrusionDepth = 4f,
                                pinTlX = 0.09f,
                                pinTrX = -0.09f,
                                pinBlX = -0.09f,
                                pinBrX = 0.09f,
                                surfaceBlendMode = WallBlendMode.WALL_PAINT_MULTIPLY,
                                surfaceBlendStrength = 0.40f
                            )
                        }
                    }
                    WallPresetChip("2-Wall Corner Fold") {
                        onUpdatePerspective {
                            Text3DPerspectiveConfig(
                                enabled = true,
                                tiltXDeg = 2f,
                                turnYDeg = 0f,
                                perspectiveDistance = 0.48f,
                                extrusionDepth = 5f,
                                cornerFoldEnabled = true,
                                cornerFoldHinge = 0.50f,
                                cornerFoldAngleDeg = 34f,
                                surfaceBlendMode = WallBlendMode.WALL_PAINT_MULTIPLY,
                                surfaceBlendStrength = 0.44f
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onUpdatePerspective { Text3DPerspectiveConfig(enabled = false) } },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("text_3d_reset_flat")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Flat", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // 3D Euler Tilt / Turn / Spin / Perspective / Extrusion Sliders
                Compact3DSliderRow(
                    label = "X-Tilt (Pitch)",
                    valueText = "${cfg.tiltXDeg.roundToInt()}°",
                    value = cfg.tiltXDeg,
                    valueRange = -75f..75f,
                    onValueChange = { v -> onUpdatePerspective { it.copy(enabled = true, tiltXDeg = v) } },
                    testTag = "slider_3d_tilt_x"
                )
                Compact3DSliderRow(
                    label = "Y-Turn (Yaw)",
                    valueText = "${cfg.turnYDeg.roundToInt()}°",
                    value = cfg.turnYDeg,
                    valueRange = -75f..75f,
                    onValueChange = { v -> onUpdatePerspective { it.copy(enabled = true, turnYDeg = v) } },
                    testTag = "slider_3d_turn_y"
                )
                Compact3DSliderRow(
                    label = "Z-Spin",
                    valueText = "${cfg.spinZDeg.roundToInt()}°",
                    value = cfg.spinZDeg,
                    valueRange = -180f..180f,
                    onValueChange = { v -> onUpdatePerspective { it.copy(enabled = true, spinZDeg = v) } },
                    testTag = "slider_3d_spin_z"
                )
                Compact3DSliderRow(
                    label = "Perspective Dist",
                    valueText = "${(cfg.perspectiveDistance * 100f).roundToInt()}%",
                    value = cfg.perspectiveDistance,
                    valueRange = 0.15f..1.0f,
                    onValueChange = { v -> onUpdatePerspective { it.copy(enabled = true, perspectiveDistance = v) } },
                    testTag = "slider_3d_persp_dist"
                )
                Compact3DSliderRow(
                    label = "3D Extrusion Depth",
                    valueText = "${cfg.extrusionDepth.roundToInt()} px",
                    value = cfg.extrusionDepth,
                    valueRange = 0f..24f,
                    onValueChange = { v -> onUpdatePerspective { it.copy(enabled = true, extrusionDepth = v) } },
                    testTag = "slider_3d_extrusion"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Two-Wall "Corner Fold" Split Section
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (cfg.cornerFoldEnabled) Color(0xFFF59E0B).copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Two-Wall Corner Fold Split",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Bend text realistically around a 90° room or building corner",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = cfg.cornerFoldEnabled,
                                onCheckedChange = { on ->
                                    onUpdatePerspective {
                                        it.copy(
                                            enabled = true,
                                            cornerFoldEnabled = on,
                                            cornerFoldAngleDeg = if (on && it.cornerFoldAngleDeg == 0f) 32f else it.cornerFoldAngleDeg
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("switch_corner_fold")
                            )
                        }
                        if (cfg.cornerFoldEnabled) {
                            Compact3DSliderRow(
                                label = "Center Hinge Line",
                                valueText = "${(cfg.cornerFoldHinge * 100f).roundToInt()}%",
                                value = cfg.cornerFoldHinge,
                                valueRange = 0.12f..0.88f,
                                onValueChange = { v -> onUpdatePerspective { it.copy(enabled = true, cornerFoldHinge = v) } },
                                testTag = "slider_corner_hinge"
                            )
                            Compact3DSliderRow(
                                label = "Fold Angle",
                                valueText = "${cfg.cornerFoldAngleDeg.roundToInt()}°",
                                value = cfg.cornerFoldAngleDeg,
                                valueRange = -60f..60f,
                                onValueChange = { v -> onUpdatePerspective { it.copy(enabled = true, cornerFoldAngleDeg = v) } },
                                testTag = "slider_corner_angle"
                            )
                        }
                    }
                }

                // Wall Paint / Surface Blend Section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Wall Paint / Surface Blend",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WallBlendMode.entries.forEach { mode ->
                            FilterChip(
                                selected = cfg.surfaceBlendMode == mode,
                                onClick = {
                                    onUpdatePerspective {
                                        it.copy(
                                            enabled = true,
                                            surfaceBlendMode = mode,
                                            surfaceBlendStrength = if (mode != WallBlendMode.SOLID_DECAL && it.surfaceBlendStrength < 0.1f) {
                                                0.45f
                                            } else it.surfaceBlendStrength
                                        )
                                    }
                                },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("wall_blend_${mode.name.lowercase()}")
                            )
                        }
                    }
                    if (cfg.surfaceBlendMode != WallBlendMode.SOLID_DECAL) {
                        Compact3DSliderRow(
                            label = "Surface Texture Blend",
                            valueText = "${(cfg.surfaceBlendStrength * 100f).roundToInt()}%",
                            value = cfg.surfaceBlendStrength,
                            valueRange = 0f..1f,
                            onValueChange = { v -> onUpdatePerspective { it.copy(enabled = true, surfaceBlendStrength = v) } },
                            testTag = "slider_wall_blend_strength"
                        )
                    }
                }
            }
        }
    }
}

/**
 * Desktop-Grade 3D Z-Depth Layering & Keyframeable 3D Virtual Camera Sheet.
 */
@Composable
fun Camera3DAndDepthSheet(
    cameraConfig: CameraTrackConfig,
    selectedClip: TimelineClip?,
    playheadMs: Long,
    onSetCameraEnabled: (Boolean) -> Unit,
    onUpdateCamera: ((CameraTrackConfig) -> CameraTrackConfig) -> Unit,
    onToggleCameraKeyframe: () -> Unit,
    onUpdateClipZDepth: (Float) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val evalCam = Camera3DEvaluator.evaluateCamera(cameraConfig, playheadMs)
    val hasKfNear = Camera3DEvaluator.findKeyframeNear(cameraConfig, playheadMs) != null

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 330.dp)
            .testTag("camera_3d_depth_sheet")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color(0xFF0EA5E9),
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "3D Camera & Z-Depth Space",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Multi-plane parallax + Depth-of-Field • Free",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Switch(
                        checked = cameraConfig.enabled,
                        onCheckedChange = onSetCameraEnabled,
                        modifier = Modifier.testTag("camera_3d_enable_switch")
                    )
                    IconButton(onClick = onDone, modifier = Modifier.size(34.dp).testTag("camera_3d_close_btn")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close 3D Camera panel")
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Selected Clip Z-Depth Control (-1000 Far Background to +1000 Close Foreground)
                if (selectedClip != null) {
                    val zVal = selectedClip.transform.zDepth
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Layer Z-Depth: ${selectedClip.title}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${zVal.roundToInt()} Z",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = zVal.coerceIn(-1000f, 1000f),
                                onValueChange = onUpdateClipZDepth,
                                valueRange = -1000f..1000f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .testTag("slider_clip_z_depth")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    -500f to "Far BG",
                                    -180f to "Mid-Back",
                                    0f to "Zero",
                                    260f to "Close FG",
                                    520f to "Pop Out"
                                ).forEach { (presetZ, label) ->
                                    Surface(
                                        onClick = { onUpdateClipZDepth(presetZ) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.height(26.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Camera Keyframe Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onToggleCameraKeyframe,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("camera_3d_keyframe_btn")
                    ) {
                        Icon(Icons.Rounded.Diamond, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (hasKfNear) "◆ Remove Camera Keyframe" else "◇ Add Camera Keyframe (${cameraConfig.keyframes.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateCamera {
                                it.copy(
                                    panX = 0f,
                                    panY = 0f,
                                    zoomZ = 0f,
                                    tiltDeg = 0f,
                                    dofBlur = 0f
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("camera_3d_reset_btn")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset Camera", modifier = Modifier.size(16.dp))
                    }
                }

                // 3D Virtual Camera Sliders
                Compact3DSliderRow(
                    label = "Camera Pan X",
                    valueText = "${(evalCam.panX * 100f).roundToInt()}%",
                    value = evalCam.panX,
                    valueRange = -0.6f..0.6f,
                    onValueChange = { v -> onUpdateCamera { it.copy(enabled = true, panX = v) } },
                    testTag = "slider_cam_pan_x"
                )
                Compact3DSliderRow(
                    label = "Camera Pan Y",
                    valueText = "${(evalCam.panY * 100f).roundToInt()}%",
                    value = evalCam.panY,
                    valueRange = -0.6f..0.6f,
                    onValueChange = { v -> onUpdateCamera { it.copy(enabled = true, panY = v) } },
                    testTag = "slider_cam_pan_y"
                )
                Compact3DSliderRow(
                    label = "Zoom (Z-Dolly)",
                    valueText = "${evalCam.zoomZ.roundToInt()}",
                    value = evalCam.zoomZ,
                    valueRange = -450f..450f,
                    onValueChange = { v -> onUpdateCamera { it.copy(enabled = true, zoomZ = v) } },
                    testTag = "slider_cam_zoom_z"
                )
                Compact3DSliderRow(
                    label = "Camera Swing / Tilt",
                    valueText = "${evalCam.tiltDeg.roundToInt()}°",
                    value = evalCam.tiltDeg,
                    valueRange = -35f..35f,
                    onValueChange = { v -> onUpdateCamera { it.copy(enabled = true, tiltDeg = v) } },
                    testTag = "slider_cam_tilt"
                )
                Compact3DSliderRow(
                    label = "Depth-of-Field Blur",
                    valueText = "${(evalCam.dofBlur * 100f).roundToInt()}%",
                    value = evalCam.dofBlur,
                    valueRange = 0f..1f,
                    onValueChange = { v -> onUpdateCamera { it.copy(enabled = true, dofBlur = v) } },
                    testTag = "slider_cam_dof"
                )
            }
        }
    }
}

/**
 * Effects -> Collage & Print Motion Graphics Drawer:
 * Ben-Day Halftone Dots, Rotating Sunburst Rays, Vintage Candy-Stripe, 16mm Film Scratches & Dust,
 * plus Torn Paper, Pixel-Heart, and Ornate Gold Clip Masks.
 */
@Composable
fun CollageAndPrintDrawer(
    selectedClip: TimelineClip?,
    onUpdateCollagePrint: ((CollagePrintConfig) -> CollagePrintConfig) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = selectedClip?.collagePrint ?: CollagePrintConfig()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 310.dp)
            .testTag("collage_print_drawer")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterVintage,
                        contentDescription = null,
                        tint = Color(0xFFEC4899),
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Collage, Print & Cutout Masks",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = selectedClip?.title?.let { "Applying to: $it" } ?: "Select any video, overlay, or text clip",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDone, modifier = Modifier.size(34.dp).testTag("collage_drawer_close")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Collage and Print drawer")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (selectedClip == null) {
                Text(
                    text = "Tap any clip on the timeline to apply Ben-Day Halftone, Sunburst Rays, 16mm Film Dust, or Torn Paper / Pixel-Heart masks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Print & Film Motion Effects Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFEC4899), modifier = Modifier.size(16.dp))
                        Text("Print & Retro Film Overlays", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CollagePrintEffectType.entries.forEach { fx ->
                            val selected = cfg.effect == fx
                            Surface(
                                onClick = {
                                    onUpdateCollagePrint {
                                        it.copy(
                                            effect = fx,
                                            intensity = if (fx != CollagePrintEffectType.NONE && it.intensity < 0.15f) 0.55f else it.intensity
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.testTag("collage_fx_${fx.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = fx.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = fx.subtitle,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (cfg.effect != CollagePrintEffectType.NONE) {
                        Compact3DSliderRow(
                            label = "Effect Intensity",
                            valueText = "${(cfg.intensity * 100f).roundToInt()}%",
                            value = cfg.intensity,
                            valueRange = 0.05f..1.0f,
                            onValueChange = { v -> onUpdateCollagePrint { it.copy(intensity = v) } },
                            testTag = "slider_collage_intensity"
                        )
                        Compact3DSliderRow(
                            label = "Animation Speed",
                            valueText = "${String.format("%.1f", cfg.speed)}x",
                            value = cfg.speed,
                            valueRange = 0.2f..3.0f,
                            onValueChange = { v -> onUpdateCollagePrint { it.copy(speed = v) } },
                            testTag = "slider_collage_speed"
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Clip Shape Cutout Masks Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                        Text("Clip Cutout Shape Masks", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CollageMaskShape.entries.forEach { mask ->
                            FilterChip(
                                selected = cfg.maskShape == mask,
                                onClick = { onUpdateCollagePrint { it.copy(maskShape = mask) } },
                                leadingIcon = {
                                    Icon(Icons.Rounded.CropFree, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(mask.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("collage_mask_${mask.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallPresetChip(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = Modifier
            .height(34.dp)
            .testTag("wall_preset_${label.lowercase().replace(" ", "_").replace("/", "_")}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun Compact3DSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .testTag(testTag)
        )
    }
}
