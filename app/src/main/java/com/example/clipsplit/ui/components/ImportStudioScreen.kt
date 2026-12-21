package com.example.clipsplit.ui.components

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderOpen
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
import com.example.clipsplit.ui.theme.FlowBlack
import com.example.clipsplit.ui.theme.FlowTextPrimary
import com.example.clipsplit.ui.theme.FlowTextSecondary

/**
 * Pure-black studio empty state for importing a local 16:9 MP4 video, with top-left Back to Home.
 */
@Composable
fun ImportStudioScreen(
    onBackToHome: () -> Unit,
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
            // Minimal Top Bar with Crisp Back Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowGlassCircleButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back_home),
                    onClick = onBackToHome,
                    modifier = Modifier.testTag("clipsplit_back_button")
                )

                Text(
                    text = stringResource(R.string.clipsplit_title),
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

            // Centered Empty Copy + Frosted Pill "Upload" Button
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

            // Bottom Floating Studio Dock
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
