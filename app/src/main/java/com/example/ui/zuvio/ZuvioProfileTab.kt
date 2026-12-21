package com.example.ui.zuvio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AppBackgroundTexture
import com.example.model.JsonExtensionItem
import com.example.model.LocalZuvioBackgroundState
import com.example.model.ProjectStatus
import com.example.model.UserAiKeyConfig
import com.example.model.UserProfile
import com.example.model.VideoProject
import com.example.ui.components.CustomizeBackgroundSheet
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted
import com.example.ui.theme.ZuvioWarningBg
import com.example.ui.theme.ZuvioWarningBorder
import com.example.ui.theme.ZuvioWarningText
import java.io.File

enum class ProfileSubPage {
    MAIN,
    EXTENSIONS,
    RESOURCES,
    HELP_CENTER
}

private const val SAMPLE_EXTENSION_JSON = """{
  "name": "Zuvio Creator Pack",
  "captions": [
    { "id": "cap_crimson", "name": "Crimson Impact", "sample": "WATCH THIS", "color": "#FFFFFF", "stroke": "#0A0A0C", "highlight": "#E11D48" },
    { "id": "cap_cyan", "name": "Cyber Cyan", "sample": "BEAT DROP", "color": "#22D3EE", "stroke": "#0A0A0C", "highlight": "#0891B2" }
  ],
  "effects": [
    { "id": "fx_punch", "name": "Zoom Punch FX", "filter": "cinematic", "animation": "ZOOM_POP" }
  ],
  "spaces": [
    { "id": "sp_ext_hex", "name": "Cyber Green Hex", "shape": "HEXAGON", "matte": "GREEN_SCREEN", "widthScale": 0.62, "heightScale": 0.62 }
  ],
  "aiEndpoints": [
    { "id": "ep_demo_text", "name": "Custom Script Endpoint", "kind": "TEXT", "url": "https://api.example.com/v1/generate", "apiKey": "" }
  ]
}"""

@Composable
fun ZuvioProfileTab(
    initialSubPage: ProfileSubPage,
    profile: UserProfile,
    allProjects: List<VideoProject>,
    uploadedTemplatesCount: Int,
    extensions: List<JsonExtensionItem>,
    userAiKeys: UserAiKeyConfig,
    onSaveUserAiKeys: (UserAiKeyConfig) -> Unit,
    onClearUserAiKeys: () -> Unit,
    onUpdateLocalProfile: (displayName: String, bio: String, badgeId: Int) -> Unit,
    onPickAvatarPhoto: (Uri) -> Unit,
    onAddJsonExtension: (name: String, url: String, rawJson: String?) -> Unit,
    onRefreshExtension: (String) -> Unit,
    onToggleExtension: (String, Boolean) -> Unit,
    onDeleteExtension: (String) -> Unit,
    onImportJsonTemplate: (String) -> Unit,
    onExportProjectToJsonTemplate: (VideoProject, (String) -> Unit) -> Unit,
    onSetBackgroundTexture: (AppBackgroundTexture) -> Unit = {},
    onSetBackgroundGrayscale: (Boolean) -> Unit = {},
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var subPage by remember(initialSubPage) { mutableStateOf(initialSubPage) }
    var showBackgroundSheet by remember { mutableStateOf(false) }

    if (subPage != ProfileSubPage.MAIN) {
        BackHandler { subPage = ProfileSubPage.MAIN }
    }

    val activeTexture = AppBackgroundTexture.fromId(profile.backgroundTextureId)

    when (subPage) {
        ProfileSubPage.MAIN -> ProfileMainView(
            profile = profile,
            allProjects = allProjects,
            uploadedTemplatesCount = uploadedTemplatesCount,
            enabledExtensionsCount = extensions.count { it.isEnabled },
            totalExtensionsCount = extensions.size,
            onUpdateLocalProfile = onUpdateLocalProfile,
            onPickAvatarPhoto = onPickAvatarPhoto,
            onOpenExtensions = { subPage = ProfileSubPage.EXTENSIONS },
            onOpenResources = { subPage = ProfileSubPage.RESOURCES },
            onOpenBackgroundSettings = { showBackgroundSheet = true },
            onOpenHelpCenter = { subPage = ProfileSubPage.HELP_CENTER },
            modifier = modifier
        )

        ProfileSubPage.RESOURCES -> ResourceBoyTemplatesPage(
            onBack = { subPage = ProfileSubPage.MAIN },
            modifier = modifier
        )

        ProfileSubPage.EXTENSIONS -> JsonExtensionsManagerPage(
            extensions = extensions,
            localProjects = allProjects,
            userAiKeys = userAiKeys,
            onSaveUserAiKeys = onSaveUserAiKeys,
            onClearUserAiKeys = onClearUserAiKeys,
            onBack = { subPage = ProfileSubPage.MAIN },
            onAddExtension = onAddJsonExtension,
            onRefreshExtension = onRefreshExtension,
            onToggleExtension = onToggleExtension,
            onDeleteExtension = onDeleteExtension,
            onImportJsonTemplate = onImportJsonTemplate,
            onExportProjectToJsonTemplate = onExportProjectToJsonTemplate,
            onShowToast = onShowToast,
            modifier = modifier
        )

        ProfileSubPage.HELP_CENTER -> ZuvioHelpCenterPage(
            onBack = { subPage = ProfileSubPage.MAIN },
            onShowToast = onShowToast,
            modifier = modifier
        )
    }

    if (showBackgroundSheet) {
        CustomizeBackgroundSheet(
            selectedTexture = activeTexture,
            isGrayscale = profile.backgroundGrayscale,
            isDarkTheme = profile.isDarkTheme,
            onSelectTexture = onSetBackgroundTexture,
            onToggleGrayscale = onSetBackgroundGrayscale,
            onDismiss = { showBackgroundSheet = false }
        )
    }
}

@Composable
private fun ProfileMainView(
    profile: UserProfile,
    allProjects: List<VideoProject>,
    uploadedTemplatesCount: Int,
    enabledExtensionsCount: Int,
    totalExtensionsCount: Int,
    onUpdateLocalProfile: (String, String, Int) -> Unit,
    onPickAvatarPhoto: (Uri) -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenResources: () -> Unit = {},
    onOpenBackgroundSettings: () -> Unit = {},
    onOpenHelpCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditDialog by remember { mutableStateOf(false) }
    val bgState = LocalZuvioBackgroundState.current
    val activeTexture = AppBackgroundTexture.fromId(profile.backgroundTextureId)
    val headerInk = if (bgState.isCustomActive) {
        if (bgState.prefersDarkHeaderText) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    } else {
        ZuvioSilver
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickAvatarPhoto(uri)
    }

    val totalReels = allProjects.size
    val completedReels = allProjects.count { it.status == ProjectStatus.COMPLETED }
    val draftReels = allProjects.count { it.status == ProjectStatus.DRAFT }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(if (bgState.isCustomActive) Color.Transparent else ZuvioObsidian),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Profile",
                style = MaterialTheme.typography.headlineSmall,
                color = headerInk,
                fontWeight = FontWeight.ExtraBold
            )
        }

        // Editable Local Profile Header (Zero Sign-In)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ZuvioCharcoal,
                border = BorderStroke(1.dp, ZuvioBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ZuvioCrimson, ZuvioCyan)))
                            .border(2.dp, ZuvioSilver.copy(alpha = 0.6f), CircleShape)
                            .clickable {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("profile_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile.avatarPhotoPath.isNullOrBlank() && File(profile.avatarPhotoPath).exists()) {
                            AsyncImage(
                                model = File(profile.avatarPhotoPath),
                                contentDescription = "Creator avatar",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.zuvio_cut_logo),
                                contentDescription = "Zuvio Cut default avatar",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(ZuvioObsidian)
                                .border(1.dp, ZuvioBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = "Change avatar", tint = ZuvioCyan, modifier = Modifier.size(12.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ZuvioElevated
                        ) {
                            Text(
                                text = "100% Local Studio • Zero Login",
                                style = MaterialTheme.typography.labelSmall,
                                color = ZuvioCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("profile_edit_name_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit local name", tint = ZuvioSilver)
                    }
                }
            }
        }

        // Creator Stats Grid (4 Cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CreatorStatCard(
                        title = "Total Edited Reels",
                        value = "$totalReels",
                        accent = ZuvioCrimsonBright,
                        modifier = Modifier.weight(1f)
                    )
                    CreatorStatCard(
                        title = "Completed Reels",
                        value = "$completedReels",
                        accent = Color(0xFF4ADE80),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CreatorStatCard(
                        title = "Draft Reels",
                        value = "$draftReels",
                        accent = Color(0xFFFACC15),
                        modifier = Modifier.weight(1f)
                    )
                    CreatorStatCard(
                        title = "Uploaded Templates",
                        value = "$uploadedTemplatesCount",
                        accent = ZuvioCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Extensions & Resources / Templates Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenExtensions)
                        .testTag("profile_extensions_row"),
                    shape = RoundedCornerShape(16.dp),
                    color = ZuvioCharcoal,
                    border = BorderStroke(1.dp, ZuvioBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(ZuvioCyan.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Extension, contentDescription = null, tint = ZuvioCyan, modifier = Modifier.size(20.dp))
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Open Extensions", tint = ZuvioSilverMuted, modifier = Modifier.size(18.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Extensions", style = MaterialTheme.typography.titleSmall, color = ZuvioSilver, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(
                                text = "$enabledExtensionsCount/$totalExtensionsCount packs active",
                                style = MaterialTheme.typography.bodySmall,
                                color = ZuvioSilverMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenResources)
                        .testTag("profile_resources_row"),
                    shape = RoundedCornerShape(16.dp),
                    color = ZuvioCharcoal,
                    border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color(0xFF0EA5E9).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = com.example.ui.components.ResourceBoyCatalog.BlocksPlusIcon,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Open Resources", tint = ZuvioSilverMuted, modifier = Modifier.size(18.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Resources", style = MaterialTheme.typography.titleSmall, color = ZuvioSilver, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(
                                text = "Free Resource Boy assets",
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

        // Background / Customize Texture Setting Row
        item {
            val activeLabel = buildString {
                if (activeTexture == AppBackgroundTexture.DEFAULT) {
                    append(if (profile.isDarkTheme) "Default (Dark Mode)" else "Default (White Mode)")
                } else {
                    append(activeTexture.title)
                }
                if (profile.backgroundGrayscale) append(" • B&W")
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenBackgroundSettings)
                    .testTag("profile_background_row"),
                shape = RoundedCornerShape(16.dp),
                color = ZuvioCharcoal,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (activeTexture != AppBackgroundTexture.DEFAULT) ZuvioCyan.copy(alpha = 0.55f) else ZuvioBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF0ED2DA).copy(alpha = 0.22f),
                                            Color(0xFF5F29C7).copy(alpha = 0.22f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Background",
                                tint = ZuvioCyan,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Background",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZuvioSilver,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = activeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = ZuvioSilverMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open Background Settings",
                        tint = ZuvioSilverMuted
                    )
                }
            }
        }

        // Help Center > Row
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenHelpCenter)
                    .testTag("profile_help_center_row"),
                shape = RoundedCornerShape(16.dp),
                color = ZuvioCharcoal,
                border = BorderStroke(1.dp, ZuvioBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ZuvioCrimson.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = ZuvioCrimsonBright)
                        }
                        Column {
                            Text("Help Center", style = MaterialTheme.typography.titleMedium, color = ZuvioSilver, fontWeight = FontWeight.Bold)
                            Text(
                                text = "FAQs, Break batch export guide & creator links",
                                style = MaterialTheme.typography.bodySmall,
                                color = ZuvioSilverMuted
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Open Help Center", tint = ZuvioSilverMuted)
                }
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(profile.displayName) }
        var bio by remember { mutableStateOf(profile.bio) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = ZuvioCharcoal,
            title = { Text("Edit Local Profile", color = ZuvioSilver) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZuvioCrimson,
                            unfocusedBorderColor = ZuvioBorder,
                            focusedTextColor = ZuvioSilver,
                            unfocusedTextColor = ZuvioSilver
                        )
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Creator Tagline") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZuvioCyan,
                            unfocusedBorderColor = ZuvioBorder,
                            focusedTextColor = ZuvioSilver,
                            unfocusedTextColor = ZuvioSilver
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateLocalProfile(name, bio, profile.avatarBadgeId)
                    showEditDialog = false
                }) {
                    Text("Save", color = ZuvioCrimsonBright, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = ZuvioSilverMuted)
                }
            }
        )
    }
}

@Composable
private fun CreatorStatCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = ZuvioCharcoal,
        border = BorderStroke(1.dp, ZuvioBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = ZuvioSilverMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JsonExtensionsManagerPage(
    extensions: List<JsonExtensionItem>,
    localProjects: List<VideoProject>,
    userAiKeys: UserAiKeyConfig,
    onSaveUserAiKeys: (UserAiKeyConfig) -> Unit,
    onClearUserAiKeys: () -> Unit,
    onBack: () -> Unit,
    onAddExtension: (name: String, url: String, rawJson: String?) -> Unit,
    onRefreshExtension: (String) -> Unit,
    onToggleExtension: (String, Boolean) -> Unit,
    onDeleteExtension: (String) -> Unit,
    onImportJsonTemplate: (String) -> Unit,
    onExportProjectToJsonTemplate: (VideoProject, (String) -> Unit) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddModal by remember { mutableStateOf(false) }
    var showTemplateJsonCard by remember { mutableStateOf(false) }
    var templateJsonPaste by remember { mutableStateOf("") }
    var exportedJsonPreview by remember { mutableStateOf<String?>(null) }

    val bgState = LocalZuvioBackgroundState.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (bgState.isCustomActive) Color.Transparent else ZuvioObsidian)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("extensions_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ZuvioSilver)
                }
                Text(
                    text = "JSON Extensions",
                    style = MaterialTheme.typography.titleLarge,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = { showAddModal = true },
                colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("extensions_add_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Extension", tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mandatory Red Capacity Warning Banner (verbatim)
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ZuvioWarningBg,
                    border = BorderStroke(1.3.dp, ZuvioWarningBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extensions_capacity_warning")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Capacity warning",
                            tint = ZuvioCrimsonBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Notice: Please add and keep active only a limited number of JSON extensions according to your mobile device's RAM/storage capacity. Enabling too many heavy extensions at once may slow down or crash the app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioWarningText
                        )
                    }
                }
            }

            // User API Keys (BYOK) & AI JSON section saved strictly locally on device
            item {
                UserByokAndAiJsonCard(
                    userAiKeys = userAiKeys,
                    activeJsonEndpointsCount = extensions.filter { it.isEnabled }.sumOf { it.aiEndpointsCount },
                    onSaveKeys = onSaveUserAiKeys,
                    onClearKeys = onClearUserAiKeys,
                    onQuickAddAiJsonUrl = { name, url -> onAddExtension(name, url, null) },
                    initiallyExpanded = true,
                    testTagPrefix = "ext_byok"
                )
            }

            // Consolidated JSON Template Blueprint Import / Export (moved from Templates header)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ZuvioCharcoal,
                    border = BorderStroke(1.dp, ZuvioBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("extensions_template_json_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTemplateJsonCard = !showTemplateJsonCard },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.DataObject, contentDescription = null, tint = ZuvioCyan, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = "JSON Template Import & Export",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ZuvioSilver,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Import .json blueprints to Templates or export local projects",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZuvioSilverMuted
                                    )
                                }
                            }
                            Text(
                                text = if (showTemplateJsonCard) "Hide" else "Open",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZuvioCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (showTemplateJsonCard) {
                            if (localProjects.isNotEmpty()) {
                                Text("Export Local Project as JSON Template", style = MaterialTheme.typography.labelMedium, color = ZuvioCyan)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(localProjects.take(8), key = { it.id }) { proj ->
                                        OutlinedButton(
                                            onClick = {
                                                onExportProjectToJsonTemplate(proj) { json ->
                                                    exportedJsonPreview = json
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cb.setPrimaryClip(ClipData.newPlainText("Zuvio Cut JSON Template", json))
                                                    onShowToast("Exported \"${proj.title}\" to feed & copied JSON!")
                                                }
                                            },
                                            border = BorderStroke(1.dp, ZuvioBorder)
                                        ) {
                                            Text(proj.title.take(18), color = ZuvioSilver, maxLines = 1)
                                        }
                                    }
                                }
                            }

                            if (!exportedJsonPreview.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ZuvioObsidian,
                                    border = BorderStroke(1.dp, ZuvioCyan.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = exportedJsonPreview!!.take(220) + "...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZuvioCyan,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = templateJsonPaste,
                                onValueChange = { templateJsonPaste = it },
                                label = { Text("Paste JSON Template Blueprint") },
                                placeholder = { Text("{\"title\":\"My Beat Edit\",\"clipCount\":4,\"tags\":[\"#BeatSync\"]}") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("extensions_template_json_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ZuvioCrimson,
                                    unfocusedBorderColor = ZuvioBorder,
                                    focusedTextColor = ZuvioSilver,
                                    unfocusedTextColor = ZuvioSilver
                                )
                            )

                            Button(
                                onClick = {
                                    onImportJsonTemplate(templateJsonPaste)
                                    templateJsonPaste = ""
                                },
                                enabled = templateJsonPaste.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("extensions_import_template_json_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson)
                            ) {
                                Text("Import JSON Template to Feed", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Aggregate Merged Master JSON Counter Summary Banner
            val enabledPacks = extensions.filter { it.isEnabled }
            if (enabledPacks.isNotEmpty()) {
                item {
                    val totalTr = enabledPacks.sumOf { it.transitionsCount }
                    val totalVfx = enabledPacks.sumOf { it.videoEffectsCount }
                    val totalBfx = enabledPacks.sumOf { it.bodyEffectsCount }
                    val totalPfx = enabledPacks.sumOf { it.photoEffectsCount }
                    val totalAifx = enabledPacks.sumOf { it.aiEffectsCount }
                    val totalCap = enabledPacks.sumOf { it.captionsCount }
                    val totalSp = enabledPacks.sumOf { it.spacesCount }
                    val summaryParts = buildList {
                        if (totalTr > 0) add("$totalTr Transitions")
                        if (totalVfx > 0) add("$totalVfx Video FX")
                        if (totalBfx > 0) add("$totalBfx Body FX")
                        if (totalPfx > 0) add("$totalPfx Photo FX")
                        if (totalAifx > 0) add("$totalAifx AI FX")
                        if (totalCap > 0) add("$totalCap Captions")
                        if (totalSp > 0) add("$totalSp Spaces")
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ZuvioCrimson.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, ZuvioCrimson.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extensions_merged_summary_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Unified Master JSON Router • ${enabledPacks.size} Active Pack${if (enabledPacks.size == 1) "" else "s"} Merged",
                                style = MaterialTheme.typography.labelLarge,
                                color = ZuvioCrimson,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (summaryParts.isEmpty()) "Ready — paste a Master JSON link to populate all drawers." else "${summaryParts.joinToString(" • ")} Loaded",
                                style = MaterialTheme.typography.bodySmall,
                                color = ZuvioSilver,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (extensions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ZuvioCharcoal,
                        border = BorderStroke(1.dp, ZuvioBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Extension, contentDescription = null, tint = ZuvioCyan, modifier = Modifier.size(32.dp))
                            Text("No Master JSON Packs Added", style = MaterialTheme.typography.titleMedium, color = ZuvioSilver, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Paste one Master JSON URL (including Google Drive links, max 2 MB each) to auto-route Transitions, Video FX, Body FX, Photo FX, AI FX, Captions, Spaces, and BYOK AI Endpoints.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ZuvioSilverMuted
                            )
                        }
                    }
                }
            } else {
                items(extensions, key = { it.id }) { ext ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ZuvioCharcoal,
                        border = BorderStroke(1.dp, if (ext.isEnabled) ZuvioCyan.copy(alpha = 0.45f) else ZuvioBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extension_card_${ext.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ext.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ZuvioSilver,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ext.sourceUrl} • ${(ext.sizeBytes / 1024).coerceAtLeast(1)} KB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZuvioSilverMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = ext.isEnabled,
                                    onCheckedChange = { onToggleExtension(ext.id, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = ZuvioCrimson,
                                        uncheckedThumbColor = ZuvioSilverMuted,
                                        uncheckedTrackColor = ZuvioElevated
                                    ),
                                    modifier = Modifier.testTag("extension_toggle_${ext.id}")
                                )
                            }

                            // Per-category summary pill (e.g., "550 Transitions • 25 Video FX • 134 Body FX • 62 Photo FX • 145 Captions Loaded")
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ZuvioElevated,
                                border = BorderStroke(1.dp, ZuvioBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("extension_summary_${ext.id}")
                            ) {
                                Text(
                                    text = ext.buildLoadedSummaryBadge(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ext.isEnabled) ZuvioSilver else ZuvioSilverMuted,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item { ExtensionCountBadge("Transitions", ext.transitionsCount) }
                                item { ExtensionCountBadge("Video FX", ext.videoEffectsCount) }
                                item { ExtensionCountBadge("Body FX", ext.bodyEffectsCount) }
                                item { ExtensionCountBadge("Photo FX", ext.photoEffectsCount) }
                                item { ExtensionCountBadge("AI FX", ext.aiEffectsCount) }
                                item { ExtensionCountBadge("Captions", ext.captionsCount) }
                                item { ExtensionCountBadge("Spaces", ext.spacesCount) }
                                item { ExtensionCountBadge("AI APIs", ext.aiEndpointsCount) }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { onRefreshExtension(ext.id) }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = ZuvioCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Refresh/Sync", color = ZuvioCyan, style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(onClick = { onDeleteExtension(ext.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = ZuvioCrimsonBright, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete", color = ZuvioCrimsonBright, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddModal) {
        var extName by remember { mutableStateOf("") }
        var extUrl by remember { mutableStateOf("") }
        var rawJson by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { showAddModal = false },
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
                Text(
                    text = "Add Master JSON Pack",
                    style = MaterialTheme.typography.titleLarge,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Paste one Master JSON URL (including Google Drive links, auto-converted) to populate Transitions, Video/Body/Photo/AI FX, Captions & Spaces. Max 2 MB per file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuvioSilverMuted
                )
                OutlinedTextField(
                    value = extName,
                    onValueChange = { extName = it },
                    label = { Text("Pack Name (Optional)") },
                    placeholder = { Text("e.g. Zuvio Master Effects Pack") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ext_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZuvioCrimson,
                        unfocusedBorderColor = ZuvioBorder,
                        focusedTextColor = ZuvioSilver,
                        unfocusedTextColor = ZuvioSilver
                    )
                )
                OutlinedTextField(
                    value = extUrl,
                    onValueChange = { extUrl = it },
                    label = { Text("Master JSON or Google Drive URL") },
                    placeholder = { Text("https://drive.google.com/uc?export=download&id=...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ext_url_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZuvioCyan,
                        unfocusedBorderColor = ZuvioBorder,
                        focusedTextColor = ZuvioSilver,
                        unfocusedTextColor = ZuvioSilver
                    )
                )
                OutlinedTextField(
                    value = rawJson,
                    onValueChange = { rawJson = it },
                    label = { Text("Or Paste Raw JSON Directly") },
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ext_raw_json_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZuvioCyan,
                        unfocusedBorderColor = ZuvioBorder,
                        focusedTextColor = ZuvioSilver,
                        unfocusedTextColor = ZuvioSilver
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (extName.isBlank()) extName = "Zuvio Creator Pack"
                            rawJson = SAMPLE_EXTENSION_JSON
                        },
                        border = BorderStroke(1.dp, ZuvioBorder)
                    ) {
                        Text("Load Sample JSON", color = ZuvioCyan)
                    }
                    Button(
                        onClick = {
                            onAddExtension(extName, extUrl, rawJson.ifBlank { null })
                            showAddModal = false
                        },
                        enabled = extUrl.isNotBlank() || rawJson.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ext_submit_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson)
                    ) {
                        Text("Add Extension", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtensionCountBadge(label: String, count: Int) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = ZuvioElevated,
        border = BorderStroke(1.dp, ZuvioBorder)
    ) {
        Text(
            text = "$label: $count",
            style = MaterialTheme.typography.labelSmall,
            color = if (count > 0) ZuvioCyan else ZuvioSilverMuted,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ZuvioHelpCenterPage(
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val faqs = remember {
        listOf(
            "How do JSON Extensions work?" to "Go to Profile → Extensions → + Add, enter a custom name and paste a JSON URL or raw JSON (under 2 MB). Toggle any pack ON or OFF anytime—enabled Captions, Effects, Spaces, and AI Endpoints appear live across AI Lab and the Editor.",
            "How do I batch-export with ✕ Break markers?" to "Inside the timeline editor, tap Break (✕) next to Split to place crimson slice markers dividing a long video into Part 1, Part 2, Part 3, etc. Drag markers to fine-tune timestamps or tap a marker to delete it. When you tap Export, keep Batch Export enabled to render separate MP4 files in one batch.",
            "How does the Smart Template Cloner work?" to "Tap 'Paste Template Link / Clone Edit' from Home or Templates, paste a CapCut or Reel URL and/or choose a 5s–30s reference video. Zuvio Cut scans scene luminance jumps (>35%) and audio beats on-device, then lets you fill every cut slot with your own gallery clips."
        )
    }
    var expandedIndex by remember { mutableStateOf<Int?>(0) }

    val socialLinks = remember {
        listOf(
            Triple("Telegram", "https://t.me/zuviocut_placeholder", Icons.AutoMirrored.Rounded.Send),
            Triple("Instagram", "https://instagram.com/zuviocut_placeholder", Icons.Rounded.CameraAlt),
            Triple("YouTube", "https://youtube.com/@zuviocut_placeholder", Icons.Rounded.PlayCircle),
            Triple("Discord", "https://discord.gg/zuviocut-placeholder", Icons.Rounded.Forum),
            Triple("Email", "mailto:support@zuviocut.example", Icons.Rounded.Email)
        )
    }

    val bgState = LocalZuvioBackgroundState.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (bgState.isCustomActive) Color.Transparent else ZuvioObsidian)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("help_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ZuvioSilver)
            }
            Text(
                text = "Help Center",
                style = MaterialTheme.typography.titleLarge,
                color = ZuvioSilver,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Quick FAQs", style = MaterialTheme.typography.titleMedium, color = ZuvioSilver, fontWeight = FontWeight.Bold)
            }
            items(faqs.indices.toList()) { idx ->
                val (q, a) = faqs[idx]
                val open = expandedIndex == idx
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { expandedIndex = if (open) null else idx },
                    shape = RoundedCornerShape(14.dp),
                    color = ZuvioCharcoal,
                    border = BorderStroke(1.dp, if (open) ZuvioCyan.copy(alpha = 0.5f) else ZuvioBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(q, style = MaterialTheme.typography.titleSmall, color = ZuvioSilver, fontWeight = FontWeight.Bold)
                        if (open) {
                            Text(a, style = MaterialTheme.typography.bodySmall, color = ZuvioSilverMuted)
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Text("Creator Contact & Community", style = MaterialTheme.typography.titleMedium, color = ZuvioSilver, fontWeight = FontWeight.Bold)
                Text(
                    text = "Placeholder creator links ready for your official channels.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuvioSilverMuted
                )
            }

            items(socialLinks) { (label, url, icon) ->
                SocialLinkRow(
                    label = label,
                    url = url,
                    icon = icon,
                    onClick = {
                        val opened = runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            true
                        }.getOrDefault(false)
                        if (!opened) onShowToast("$label link: $url")
                    }
                )
            }
        }
    }
}

@Composable
private fun SocialLinkRow(
    label: String,
    url: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = ZuvioCharcoal,
        border = BorderStroke(1.dp, ZuvioBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = label, tint = ZuvioCrimsonBright, modifier = Modifier.size(20.dp))
                Column {
                    Text(label, style = MaterialTheme.typography.titleSmall, color = ZuvioSilver, fontWeight = FontWeight.SemiBold)
                    Text(url, style = MaterialTheme.typography.labelSmall, color = ZuvioSilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = ZuvioSilverMuted)
        }
    }
}

@Composable
private fun ResourceBoyTemplatesPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val accent = Color(0xFF0EA5E9)

    val bgState = LocalZuvioBackgroundState.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(if (bgState.isCustomActive) Color.Transparent else ZuvioObsidian)
            .testTag("profile_resources_page"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("profile_resources_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Profile", tint = ZuvioSilver)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Resources / Templates",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZuvioSilver,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Free design packs from resourceboy.com",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuvioSilverMuted
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        com.example.ui.components.ResourceBoyCatalog.openExternalUrl(
                            context,
                            com.example.ui.components.ResourceBoyCatalog.HOME_URL
                        )
                    }
                    .testTag("profile_resources_open_home")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = com.example.ui.components.ResourceBoyCatalog.BlocksPlusIcon,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Browse All on Resource Boy",
                            style = MaterialTheme.typography.titleSmall,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Download free packs, then import images/overlays from your gallery.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open resourceboy.com",
                        tint = Color(0xFF38BDF8)
                    )
                }
            }
        }

        items(com.example.ui.components.ResourceBoyCatalog.categories, key = { it.id }) { cat ->
            val catColor = Color(cat.accentHex)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ZuvioCharcoal,
                border = BorderStroke(1.dp, ZuvioBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        com.example.ui.components.ResourceBoyCatalog.openExternalUrl(context, cat.url)
                    }
                    .testTag("profile_resource_cat_${cat.id}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(catColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = com.example.ui.components.ResourceBoyCatalog.BlocksPlusIcon,
                            contentDescription = null,
                            tint = catColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = cat.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open ${cat.label}",
                        tint = ZuvioSilverMuted
                    )
                }
            }
        }
    }
}

