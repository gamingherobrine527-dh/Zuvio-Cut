package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FlowBlack
import com.example.ui.theme.FlowTextPrimary
import com.example.ui.theme.FlowTextSecondary

/**
 * Pure-black Google Flow inspired empty state for importing a local 16:9 MP4 video.
 */
@Composable
fun ImportStudioScreen(
    onPickFromGallery: () -> Unit,
    onBrowseFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FlowBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Minimal Google Flow Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowGlassCircleButton(
                    icon = Icons.Outlined.Menu,
                    contentDescription = stringResource(R.string.action_browse_files),
                    onClick = onBrowseFiles,
                    modifier = Modifier.testTag("empty_menu_button")
                )

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = FlowTextPrimary
                )

                FlowGlassCircleButton(
                    icon = Icons.Outlined.FolderOpen,
                    contentDescription = stringResource(R.string.action_browse_files),
                    onClick = onBrowseFiles,
                    modifier = Modifier.testTag("browse_files_top_button")
                )
            }

            // Centered Minimal Google Flow Empty Copy + Frosted Pill "Upload" Button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = FlowTextSecondary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.empty_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = FlowTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowGlassPillButton(
                    text = stringResource(R.string.action_upload),
                    icon = Icons.Outlined.FileUpload,
                    onClick = onPickFromGallery,
                    modifier = Modifier.testTag("import_video_button")
                )
            }

            // Bottom Floating Google Flow Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowGlassCircleButton(
                    icon = Icons.Outlined.FolderOpen,
                    contentDescription = stringResource(R.string.action_browse_files),
                    onClick = onBrowseFiles,
                    size = 54.dp,
                    iconSize = 22.dp,
                    modifier = Modifier.testTag("browse_files_button")
                )

                FlowGlassPillButton(
                    text = stringResource(R.string.action_gallery),
                    icon = Icons.Outlined.AutoAwesome,
                    onClick = onPickFromGallery,
                    minHeight = 54.dp,
                    modifier = Modifier.testTag("empty_gallery_pill_button")
                )

                FlowGlassCircleButton(
                    icon = Icons.Outlined.VideoLibrary,
                    contentDescription = stringResource(R.string.action_upload),
                    onClick = onPickFromGallery,
                    size = 54.dp,
                    iconSize = 22.dp,
                    modifier = Modifier.testTag("empty_upload_circle_button")
                )
            }
        }
    }
}
