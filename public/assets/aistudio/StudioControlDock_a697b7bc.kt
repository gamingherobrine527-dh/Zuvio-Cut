package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FlowGlassBorderStrong
import com.example.ui.theme.FlowGlassFillStrong
import com.example.ui.theme.FlowWhite

/**
 * Bottom Floating Control Dock modeled on Google Flow's bottom bar:
 * Centered frosted-glass pill for Play/Pause, flanked by circular dark frosted-glass
 * buttons for Undo, Redo, Pin Streamer Cam, Volume, and Export.
 */
@Composable
fun StudioControlDock(
    isPlaying: Boolean,
    isMuted: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPinStreamerCam: () -> Unit,
    onTogglePlay: () -> Unit,
    onToggleMute: () -> Unit,
    onExportVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FlowGlassCircleButton(
            icon = Icons.AutoMirrored.Outlined.Undo,
            contentDescription = stringResource(R.string.action_undo),
            onClick = onUndo,
            enabled = canUndo,
            size = 48.dp,
            iconSize = 20.dp,
            modifier = Modifier.testTag("undo_button")
        )

        FlowGlassCircleButton(
            icon = Icons.AutoMirrored.Outlined.Redo,
            contentDescription = stringResource(R.string.action_redo),
            onClick = onRedo,
            enabled = canRedo,
            size = 48.dp,
            iconSize = 20.dp,
            modifier = Modifier.testTag("redo_button")
        )

        FlowGlassCircleButton(
            icon = Icons.Outlined.CenterFocusWeak,
            contentDescription = stringResource(R.string.action_pin_streamer_cam),
            onClick = onPinStreamerCam,
            size = 48.dp,
            iconSize = 20.dp,
            modifier = Modifier.testTag("pin_streamer_cam_button")
        )

        // Centered Google Flow Frosted-Glass Play/Pause Pill
        Surface(
            onClick = onTogglePlay,
            modifier = Modifier
                .defaultMinSize(minWidth = 96.dp, minHeight = 52.dp)
                .testTag("play_pause_button"),
            shape = CircleShape,
            color = FlowGlassFillStrong,
            border = BorderStroke(1.dp, FlowGlassBorderStrong)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) {
                        stringResource(R.string.action_pause)
                    } else {
                        stringResource(R.string.action_play)
                    },
                    tint = FlowWhite,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (isPlaying) {
                        stringResource(R.string.action_pause)
                    } else {
                        stringResource(R.string.action_play)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = FlowWhite
                )
            }
        }

        FlowGlassCircleButton(
            icon = if (isMuted) {
                Icons.AutoMirrored.Outlined.VolumeOff
            } else {
                Icons.AutoMirrored.Outlined.VolumeUp
            },
            contentDescription = if (isMuted) {
                stringResource(R.string.action_unmute)
            } else {
                stringResource(R.string.action_mute)
            },
            onClick = onToggleMute,
            isActive = isMuted,
            size = 48.dp,
            iconSize = 20.dp,
            modifier = Modifier.testTag("volume_toggle_button")
        )

        FlowGlassCircleButton(
            icon = Icons.Outlined.FileUpload,
            contentDescription = stringResource(R.string.action_export),
            onClick = onExportVideo,
            size = 48.dp,
            iconSize = 20.dp,
            modifier = Modifier.testTag("export_video_button")
        )
    }
}
