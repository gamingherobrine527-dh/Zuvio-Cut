package com.example.ui.zuvio

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ClonedTemplateBlueprint
import com.example.model.LocalZuvioBackgroundState
import com.example.model.PhotoCanvasPreset
import com.example.model.QuickToolAction
import com.example.model.VideoProject
import com.example.ui.photo.CanvasSizePickerSheet
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted

@Composable
fun ZuvioHomeTab(
    recentProjects: List<VideoProject>,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenNewVideoSheet: () -> Unit = {},
    onNewVideoPicked: (List<Uri>, String?) -> Unit,
    onNewVideoBlank: (String?) -> Unit,
    onEditPhotoPicked: (List<Uri>, String?) -> Unit,
    onEditPhotoBlank: (String?) -> Unit,
    onCreatePhotoPreset: (PhotoCanvasPreset?, Int, Int, String?) -> Unit = { _, _, _, _ -> },
    onCreatePhotoFromGallery: (Uri, String?) -> Unit = { _, _ -> },
    onOpenTemplateCloner: () -> Unit,
    onQuickToolClick: (QuickToolAction) -> Unit,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var stagedPickerUris by remember { mutableStateOf<List<Uri>?>(null) }
    var stagedPickerIsPhoto by remember { mutableStateOf(false) }
    var pendingCreateTarget by remember { mutableStateOf<String?>(null) }
    var pendingProjectTitle by remember { mutableStateOf<String?>(null) }
    var showCanvasSizeSheet by remember { mutableStateOf(false) }
    var pendingPhotoProjectTitle by remember { mutableStateOf<String?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            stagedPickerIsPhoto = false
            stagedPickerUris = uris
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            stagedPickerIsPhoto = true
            stagedPickerUris = uris
        }
    }

    val photoEditorStartPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showCanvasSizeSheet = false
            val title = pendingPhotoProjectTitle
            pendingPhotoProjectTitle = null
            onCreatePhotoFromGallery(uri, title)
        }
    }

    val quickTools = remember { QuickToolAction.entries.toList() }
    val sortedRecentProjects = remember(recentProjects) {
        recentProjects.sortedByDescending { it.lastOpenedAt }
    }

    val bgState = LocalZuvioBackgroundState.current
    val homeBackdrop = if (bgState.isCustomActive) Color.Transparent else zuvioHomeBackdropColor(isDarkTheme)
    val homeHeaderInk = if (bgState.isCustomActive) {
        if (bgState.prefersDarkHeaderText) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    } else {
        ZuvioSilver
    }
    val homeMutedText = if (bgState.isCustomActive) {
        if (bgState.prefersDarkHeaderText) Color(0xFF334155) else Color(0xFFE2E8F0)
    } else {
        if (isDarkTheme) ZuvioSilverMuted else Color(0xFF475569)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(homeBackdrop),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header: Zuvio Cut Emblem & Title + 1-Tap Sun/Moon Sliding Pill Theme Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.zuvio_cut_logo),
                        contentDescription = "Zuvio Cut logo",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, ZuvioBorder, RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Zuvio ",
                                style = MaterialTheme.typography.titleLarge,
                                color = homeHeaderInk,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Cut",
                                style = MaterialTheme.typography.titleLarge,
                                color = ZuvioCrimson,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = "ZERO-LOGIN CREATOR STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = homeMutedText,
                            letterSpacing = 0.9.sp
                        )
                    }
                }

                ZuvioThemePillSwitch(
                    isDarkTheme = isDarkTheme,
                    onToggle = onToggleTheme
                )
            }
        }

        // Hero Action Cards: Glossy 3D Glassmorphic (Red "New video" + Blue "Edit photo")
        item {
            val heroTitleColor = if (isDarkTheme) {
                ZuvioHomeCardTokens.DarkHeroTextPrimary
            } else {
                ZuvioHomeCardTokens.LightHeroTextPrimary
            }
            val heroSubtitleColor = if (isDarkTheme) {
                ZuvioHomeCardTokens.DarkHeroTextSecondary
            } else {
                ZuvioHomeCardTokens.LightHeroTextSecondary
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero 1: New Video (RED Glossy 3D Glass)
                ZuvioGlossyHeroCard(
                    variant = ZuvioGlossyCardVariant.RED,
                    isDarkTheme = isDarkTheme,
                    onClick = { onOpenNewVideoSheet() },
                    modifier = Modifier
                        .weight(1f)
                        .height(132.dp)
                        .testTag("hero_new_video")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isDarkTheme) Color.White.copy(alpha = 0.14f)
                                        else ZuvioHomeCardTokens.RedAccent.copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MovieCreation,
                                    contentDescription = "New video",
                                    tint = if (isDarkTheme) Color(0xFFFCA5A5) else ZuvioHomeCardTokens.RedAccentDeep,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "Blank +",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color.White.copy(alpha = 0.94f) else Color(0xFFB91C1C),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isDarkTheme) Color.Black.copy(alpha = 0.30f)
                                        else ZuvioHomeCardTokens.RedAccent.copy(alpha = 0.14f)
                                    )
                                    .clickable { onNewVideoBlank(null) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "New video",
                                style = MaterialTheme.typography.titleMedium,
                                color = heroTitleColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Multi-track timeline",
                                style = MaterialTheme.typography.bodySmall,
                                color = heroSubtitleColor
                            )
                        }
                    }
                }

                // Hero 2: Edit Photo (BLUE Glossy 3D Glass)
                ZuvioGlossyHeroCard(
                    variant = ZuvioGlossyCardVariant.BLUE,
                    isDarkTheme = isDarkTheme,
                    onClick = { pendingCreateTarget = "edit_photo_canvas" },
                    modifier = Modifier
                        .weight(1f)
                        .height(132.dp)
                        .testTag("hero_edit_photo")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isDarkTheme) ZuvioHomeCardTokens.BlueGlow.copy(alpha = 0.18f)
                                        else ZuvioHomeCardTokens.BluePressBorder.copy(alpha = 0.12f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = "Edit photo",
                                    tint = if (isDarkTheme) ZuvioHomeCardTokens.BlueGlow else ZuvioHomeCardTokens.BlueAccentDeep,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "Canvas +",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color(0xFFDBEAFE) else ZuvioHomeCardTokens.BlueAccentDeep,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isDarkTheme) Color.Black.copy(alpha = 0.30f)
                                        else ZuvioHomeCardTokens.BluePressBorder.copy(alpha = 0.12f)
                                    )
                                    .clickable { pendingCreateTarget = "edit_photo_canvas" }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Edit photo",
                                style = MaterialTheme.typography.titleMedium,
                                color = heroTitleColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Vector studio & layers",
                                style = MaterialTheme.typography.bodySmall,
                                color = heroSubtitleColor
                            )
                        }
                    }
                }
            }
        }

        // Quick Tools 3-Column Shortcut Grid (15 Tools)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick Tools",
                    style = MaterialTheme.typography.titleMedium,
                    color = homeHeaderInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "15 Studio Shortcuts",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bgState.isCustomActive && !bgState.prefersDarkHeaderText) Color(0xFF22D3EE) else ZuvioCyan
                )
            }
        }

        items(quickTools.chunked(3)) { rowTools ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowTools.forEach { tool ->
                    QuickToolTile(
                        tool = tool,
                        isDarkTheme = isDarkTheme,
                        onClick = { onQuickToolClick(tool) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(3 - rowTools.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Highlighted "Analyze Reference Video" Card (placed cleanly below Quick Tools)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenTemplateCloner() }
                    .testTag("home_clone_template_card"),
                shape = RoundedCornerShape(16.dp),
                color = ZuvioCharcoal,
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.horizontalGradient(listOf(ZuvioCrimson, ZuvioCyan))
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    ZuvioCrimson.copy(alpha = 0.16f),
                                    ZuvioCharcoal,
                                    ZuvioCyan.copy(alpha = 0.14f)
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(listOf(ZuvioCrimson, ZuvioCyan))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = "Paste template link",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Analyze Reference Video",
                            style = MaterialTheme.typography.titleSmall,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Scan a local MP4 for cuts, transitions, color look & audio",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted,
                            maxLines = 2
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ZuvioCrimson
                    ) {
                        Text(
                            text = "Import",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Recent Projects Horizontal Carousel (sorted strictly by lastOpenedAt DESC, thumbnail-free)
        if (sortedRecentProjects.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Projects",
                        style = MaterialTheme.typography.titleMedium,
                        color = homeHeaderInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Last opened",
                        style = MaterialTheme.typography.labelSmall,
                        color = homeMutedText
                    )
                }
            }
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sortedRecentProjects.take(12), key = { it.id }) { project ->
                        Surface(
                            modifier = Modifier
                                .width(172.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenProject(project.id) }
                                .testTag("home_recent_${project.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = ZuvioCharcoal,
                            border = BorderStroke(1.dp, ZuvioBorder)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    ProjectCoverThumbnail(
                                        thumbnailPath = project.thumbnailPath,
                                        fallbackLabel = if (project.timeline.isPhotoProject) "PHOTO" else project.aspectRatio.label,
                                        isPhotoProject = project.timeline.isPhotoProject,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.58f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Open project",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = project.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ZuvioSilver,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${formatDurationBrief(project.durationMs)} • ${formatRelativeTime(project.lastOpenedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuvioSilverMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 1, 2, 3 Ordered Multi-Media Selection Overlay with Floating Blue Checkmark (✓)
    val pendingUris = stagedPickerUris
    if (pendingUris != null) {
        OrderedMediaPickerOverlay(
            title = if (stagedPickerIsPhoto) "Select Photos (1, 2, 3 Order)" else "Select Videos & Photos",
            subtitle = "Tap items in exact 1, 2, 3 order, then tap the blue ✓ button",
            initialUris = pendingUris,
            imagesOnly = stagedPickerIsPhoto,
            onConfirmOrderedUris = { ordered ->
                val title = pendingProjectTitle
                stagedPickerUris = null
                pendingProjectTitle = null
                if (stagedPickerIsPhoto) {
                    onEditPhotoPicked(ordered, title)
                } else {
                    onNewVideoPicked(ordered, title)
                }
            },
            onDismiss = {
                stagedPickerUris = null
                pendingProjectTitle = null
            }
        )
    }

    // "Name Your Project" Prompt shown BEFORE opening the media picker or blank editor
    pendingCreateTarget?.let { target ->
        NameProjectDialog(
            onConfirm = { enteredName ->
                val resolved = enteredName.takeIf { it.isNotBlank() }
                pendingCreateTarget = null
                when (target) {
                    "new_video_pick" -> {
                        pendingProjectTitle = resolved
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    }
                    "edit_photo_pick" -> {
                        pendingProjectTitle = resolved
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    "new_video_blank" -> onNewVideoBlank(resolved)
                    "edit_photo_blank" -> onEditPhotoBlank(resolved)
                    "edit_photo_canvas" -> {
                        pendingPhotoProjectTitle = resolved
                        showCanvasSizeSheet = true
                    }
                }
            },
            onDismiss = {
                pendingCreateTarget = null
                pendingProjectTitle = null
            }
        )
    }

    if (showCanvasSizeSheet) {
        CanvasSizePickerSheet(
            onSelectPreset = { preset ->
                showCanvasSizeSheet = false
                val title = pendingPhotoProjectTitle
                pendingPhotoProjectTitle = null
                onCreatePhotoPreset(preset, preset.widthPx, preset.heightPx, title)
            },
            onSelectCustomSize = { w, h ->
                showCanvasSizeSheet = false
                val title = pendingPhotoProjectTitle
                pendingPhotoProjectTitle = null
                onCreatePhotoPreset(null, w, h, title)
            },
            onStartFromGallery = {
                photoEditorStartPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = {
                showCanvasSizeSheet = false
                pendingPhotoProjectTitle = null
            }
        )
    }
}

@Composable
private fun ZuvioThemePillSwitch(
    isDarkTheme: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (isDarkTheme) 30.dp else 3.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "theme_pill_thumb_offset"
    )
    val trackBg by animateColorAsState(
        targetValue = if (isDarkTheme) ZuvioElevated else ZuvioElevated,
        label = "theme_pill_track_bg"
    )
    val thumbBg by animateColorAsState(
        targetValue = if (isDarkTheme) ZuvioCrimson else Color.White,
        label = "theme_pill_thumb_bg"
    )

    // 48dp accessible vertical touch target wrapping the compact sliding pill
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                onClickLabel = if (isDarkTheme) "Switch to White Mode" else "Switch to Dark Mode",
                onClick = onToggle
            )
            .padding(horizontal = 2.dp)
            .testTag("home_theme_toggle"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(62.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(trackBg)
                .border(1.dp, ZuvioBorder, RoundedCornerShape(17.dp)),
            contentAlignment = Alignment.CenterStart
        ) {
            // Sliding circular thumb
            Surface(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(28.dp),
                shape = CircleShape,
                color = thumbBg,
                shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                border = if (isDarkTheme) null else BorderStroke(0.8.dp, ZuvioBorder)
            ) {}

            // Fixed Sun (left) and Moon (right) icons aligned with the two thumb positions
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LightMode,
                    contentDescription = if (!isDarkTheme) "White Mode active" else "Switch to White Mode",
                    tint = if (!isDarkTheme) ZuvioCrimson else ZuvioSilverMuted,
                    modifier = Modifier.size(16.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.DarkMode,
                    contentDescription = if (isDarkTheme) "Dark Mode active" else "Switch to Dark Mode",
                    tint = if (isDarkTheme) Color.White else ZuvioSilverMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickToolTile(
    tool: QuickToolAction,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(tool.accentHex)
    ZuvioNeumorphicToolCard(
        isDarkTheme = isDarkTheme,
        onClick = onClick,
        modifier = modifier
            .height(88.dp)
            .testTag("quick_tool_${tool.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = if (isDarkTheme) 0.18f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = quickToolIcon(tool),
                    contentDescription = tool.label,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = tool.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF0F172A),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun quickToolIcon(tool: QuickToolAction): ImageVector = when (tool) {
    QuickToolAction.AUTO_CUT -> Icons.Rounded.ContentCut
    QuickToolAction.RETOUCH -> Icons.Rounded.FaceRetouchingNatural
    QuickToolAction.AI_GENERATOR -> Icons.Rounded.AutoAwesome
    QuickToolAction.PHOTO_TOOLS -> Icons.Rounded.PhotoFilter
    QuickToolAction.AI_STORY_MAKER -> Icons.Rounded.AutoFixHigh
    QuickToolAction.SHOOT_AND_RECORD -> Icons.Rounded.Videocam
    QuickToolAction.AUTO_ENHANCE -> Icons.Rounded.Style
    QuickToolAction.COVER_MAKER -> Icons.Rounded.Image
    QuickToolAction.AUTO_CAPTIONS -> Icons.Rounded.ClosedCaption
    QuickToolAction.AI_CLIPPER -> Icons.Rounded.VerticalSplit
    QuickToolAction.REMOVE_BACKGROUND -> Icons.Rounded.Layers
    QuickToolAction.AI_PHOTO_EDITOR -> Icons.Rounded.PhotoCamera
    QuickToolAction.SPACE -> Icons.Rounded.GridView
    QuickToolAction.ADJUST_SPEED -> Icons.Rounded.Speed
    QuickToolAction.MARKETING_TOOLS -> Icons.Rounded.Campaign
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartTemplateClonerSheet(
    initialUrl: String,
    isAnalyzing: Boolean,
    progress: Float,
    statusText: String,
    blueprint: ClonedTemplateBlueprint?,
    errorMessage: String?,
    highlightLocalBackup: Boolean,
    onAnalyze: (url: String, refVideoUri: Uri?) -> Unit,
    onOpenSlotSelectorTray: () -> Unit,
    onOpenBlueprintPreviewOnly: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRefVideoUri by remember { mutableStateOf<Uri?>(null) }

    val refVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedRefVideoUri = uri
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ZuvioCharcoal,
        contentColor = ZuvioSilver
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reference Video Import",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZuvioSilver,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Analyze a local MP4 you own — cuts, transitions, color look & audio on-device",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuvioSilverMuted
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("cloner_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ZuvioSilverMuted)
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZuvioCrimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ZuvioCrimson.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloner_error_banner")
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuvioCrimsonBright,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Local Reference Video (MP4) Picker Card
            val pickerBorderColor = if (selectedRefVideoUri != null) ZuvioCyan else ZuvioBorder
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        refVideoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                    .testTag("cloner_pick_ref_video"),
                shape = RoundedCornerShape(12.dp),
                color = ZuvioElevated,
                border = BorderStroke(
                    width = 1.dp,
                    color = pickerBorderColor
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = "Select Reference Video (MP4)",
                        tint = if (selectedRefVideoUri != null) ZuvioCyan else ZuvioSilverMuted
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedRefVideoUri != null) {
                                "Reference Video Selected"
                            } else {
                                "Select Reference Video (MP4)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Scans 3–20+ cuts, real transitions, color look & original song on-device",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted
                        )
                    }
                }
            }

            if (isAnalyzing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ZuvioCyan
                        )
                        Text(
                            text = statusText.ifBlank { "Resolving & scanning template..." },
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioCyan
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = ZuvioCrimson,
                        trackColor = ZuvioElevated
                    )
                }
            }

            Button(
                onClick = { onAnalyze("", selectedRefVideoUri) },
                enabled = !isAnalyzing && selectedRefVideoUri != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cloner_analyze_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson)
            ) {
                Text(
                    text = if (isAnalyzing) "Analyzing Cuts, FX & Audio..." else "Analyze Reference Video",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            if (blueprint != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ZuvioObsidian,
                    border = BorderStroke(1.dp, ZuvioCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = blueprint.parsedUrlTitle ?: "Extracted Blueprint",
                                style = MaterialTheme.typography.titleSmall,
                                color = ZuvioSilver,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${blueprint.bpmEstimate} BPM",
                                style = MaterialTheme.typography.labelSmall,
                                color = ZuvioCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = blueprint.summaryBadge,
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioCyan
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(blueprint.slots) { slot ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onOpenSlotSelectorTray),
                                    shape = RoundedCornerShape(10.dp),
                                    color = ZuvioElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (slot.cutoutRecommended) ZuvioCrimson else ZuvioBorder
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        Text(
                                            text = "Slot ${slot.index} • ${"%.1f".format(slot.durationMs / 1000f)}s",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ZuvioSilver,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = buildString {
                                                append(slot.transitionDisplayName)
                                                if (slot.cutoutRecommended) append(" • Cutout")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ZuvioSilverMuted
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenSlotSelectorTray,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cloner_fill_clips_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson)
                            ) {
                                Text(
                                    text = "Pick Clips in Slot Tray (${blueprint.slots.size})",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenBlueprintPreviewOnly,
                                modifier = Modifier.height(48.dp),
                                border = BorderStroke(1.dp, ZuvioBorder)
                            ) {
                                Text("Preview", color = ZuvioSilver)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun formatDurationBrief(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(1L)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%02d:%02d".format(mins, secs)
}

internal fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diffMs = (nowMs - timestampMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        minutes < 1L -> "Just now"
        minutes < 60L -> "${minutes}m ago"
        hours < 24L -> "${hours}h ago"
        days < 30L -> "${days}d ago"
        days < 365L -> "${days / 30L}mo ago"
        else -> "${days / 365L}y ago"
    }
}
