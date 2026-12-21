package com.example.ui.zuvio

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.clipsplit.ui.ClipStudioScreen
import com.example.model.AiLabUiState
import com.example.model.AppBackgroundTexture
import com.example.model.LocalZuvioBackgroundState
import com.example.model.ZuvioBackgroundUiState
import com.example.ui.components.GradientAsciiInteractionState
import com.example.ui.components.ZuvioBackgroundLayer
import com.example.model.AspectRatioPreset
import com.example.model.ClonedTemplateBlueprint
import com.example.model.ExtensionAiEndpoint
import com.example.model.FeedTemplateItem
import com.example.model.GeneratedAssetItem
import com.example.model.GeneratedAssetType
import com.example.model.JsonExtensionItem
import com.example.model.ProjectFilter
import com.example.model.ProjectsSubTab
import com.example.model.QuickToolAction
import com.example.model.SlotTrayRequest
import com.example.model.SpaceLibraryItem
import com.example.model.TemplateCollectionItem
import com.example.model.TtsLanguageOption
import com.example.model.UserAiKeyConfig
import com.example.model.UserProfile
import com.example.model.VideoProject
import com.example.model.ZuvioMainTab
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
fun ZuvioMainShell(
    profile: UserProfile,
    allProjects: List<VideoProject>,
    selectedFilter: ProjectFilter,
    feedTemplates: List<FeedTemplateItem>,
    likedTemplateIds: Set<String>,
    collections: List<TemplateCollectionItem>,
    generatedAssets: List<GeneratedAssetItem>,
    spacesLibrary: List<SpaceLibraryItem>,
    jsonExtensions: List<JsonExtensionItem>,
    activeAiEndpoints: List<ExtensionAiEndpoint>,
    userAiKeys: UserAiKeyConfig,
    aiLabState: AiLabUiState,
    clonerOpen: Boolean,
    clonerInitialUrl: String,
    clonerAnalyzing: Boolean,
    clonerProgress: Float,
    clonerStatus: String,
    clonerBlueprint: ClonedTemplateBlueprint?,
    clonerError: String?,
    clonerHighlightLocalBackup: Boolean,
    slotTrayRequest: SlotTrayRequest?,
    snackbarMessage: String?,
    onClearMessage: () -> Unit,
    onShowToast: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onNewVideoCreationItems: (List<com.example.model.NewVideoCreationItem>) -> Unit = {},
    onNewVideoPicked: (List<Uri>, String?) -> Unit,
    onNewVideoBlank: (String?) -> Unit,
    onEditPhotoPicked: (List<Uri>, String?) -> Unit,
    onEditPhotoBlank: (String?) -> Unit,
    onCreatePhotoPreset: (com.example.model.PhotoCanvasPreset?, Int, Int, String?) -> Unit = { _, _, _, _ -> },
    onCreatePhotoFromGallery: (Uri, String?) -> Unit = { _, _ -> },
    onOpenTemplateCloner: (prefillUrl: String?) -> Unit,
    onDismissTemplateCloner: () -> Unit,
    onAnalyzeTemplateClone: (String, Uri?) -> Unit,
    onOpenSlotTrayFromCloner: () -> Unit,
    onPreviewClonedBlueprintOnly: () -> Unit,
    onConfirmSlotTray: (Map<Int, Uri>, Boolean) -> Unit,
    onPreviewSlotTrayWithoutMedia: (Boolean) -> Unit,
    onDismissSlotTray: () -> Unit,
    onQuickToolClick: (QuickToolAction) -> Unit,
    onOpenProject: (String) -> Unit,
    onFilterSelected: (ProjectFilter) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onToggleProjectStatus: (String) -> Unit,
    onDuplicateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onUseFeedTemplate: (FeedTemplateItem) -> Unit,
    onToggleLikeTemplate: (String) -> Unit,
    onToggleSaveInCollection: (String, String) -> Unit,
    onCreateCollection: (String) -> Unit,
    onImportJsonTemplate: (String) -> Unit,
    onExportProjectToJsonTemplate: (VideoProject, (String) -> Unit) -> Unit,
    onAiGenerate: (GeneratedAssetType, String, AspectRatioPreset, TtsLanguageOption, String?) -> Unit,
    onSaveUserAiKeys: (UserAiKeyConfig) -> Unit,
    onClearUserAiKeys: () -> Unit,
    onAddGeneratedToTimeline: (GeneratedAssetItem) -> Unit,
    onDownloadGenerated: (GeneratedAssetItem) -> Unit,
    onAddSpaceToEditor: (SpaceLibraryItem) -> Unit,
    onUpdateLocalProfile: (String, String, Int) -> Unit,
    onPickAvatarPhoto: (Uri) -> Unit,
    onAddJsonExtension: (String, String, String?) -> Unit,
    onRefreshExtension: (String) -> Unit,
    onToggleExtension: (String, Boolean) -> Unit,
    onDeleteExtension: (String) -> Unit,
    onSetBackgroundTexture: (AppBackgroundTexture) -> Unit = {},
    onSetBackgroundGrayscale: (Boolean) -> Unit = {}
) {
    var activeTab by remember { mutableStateOf(ZuvioMainTab.HOME) }
    var projectsInitialSubTab by remember { mutableStateOf(ProjectsSubTab.LOCAL) }
    var profileInitialSubPage by remember { mutableStateOf(ProfileSubPage.MAIN) }
    var showClipSplitStudio by remember { mutableStateOf(false) }
    var showNewVideoSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage)
            onClearMessage()
        }
    }

    if (activeTab != ZuvioMainTab.HOME && !showClipSplitStudio) {
        BackHandler {
            activeTab = ZuvioMainTab.HOME
        }
    }

    if (showClipSplitStudio) {
        ClipStudioScreen(
            isDarkTheme = profile.isDarkTheme,
            onBackToHome = { showClipSplitStudio = false }
        )
    } else {
    val activeTexture = AppBackgroundTexture.fromId(profile.backgroundTextureId)
    val isCustomBackground = activeTexture != AppBackgroundTexture.DEFAULT
    val backgroundUiState = remember(activeTexture, profile.backgroundGrayscale, profile.isDarkTheme) {
        ZuvioBackgroundUiState(
            texture = activeTexture,
            isGrayscale = profile.backgroundGrayscale,
            isCustomActive = activeTexture != AppBackgroundTexture.DEFAULT,
            prefersDarkHeaderText = activeTexture.prefersDarkText(profile.isDarkTheme)
        )
    }
    val asciiInteractionState = remember { GradientAsciiInteractionState() }

    CompositionLocalProvider(LocalZuvioBackgroundState provides backgroundUiState) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (activeTexture == AppBackgroundTexture.GRADIENT_ASCII) {
                    Modifier.pointerInput(asciiInteractionState) {
                        awaitPointerEventScope {
                            while (true) {
                                // Observe initial pass without consuming so foreground UI stays 100% clickable
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull() ?: continue
                                val w = size.width.coerceAtLeast(1)
                                val h = size.height.coerceAtLeast(1)
                                val nx = change.position.x / w
                                val ny = change.position.y / h
                                if (change.changedToDownIgnoreConsumed()) {
                                    asciiInteractionState.triggerClickWave(nx, ny)
                                    asciiInteractionState.onPointerMove(nx, ny)
                                } else if (change.pressed) {
                                    asciiInteractionState.onPointerMove(nx, ny)
                                } else {
                                    asciiInteractionState.onPointerUp()
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // Fixed full-screen non-intrusive background texture layer behind the entire app UI
        if (isCustomBackground) {
            ZuvioBackgroundLayer(
                texture = activeTexture,
                isGrayscale = profile.backgroundGrayscale,
                isDarkTheme = profile.isDarkTheme,
                asciiInteractionState = asciiInteractionState,
                modifier = Modifier.fillMaxSize()
            )
        }

    Scaffold(
        containerColor = if (isCustomBackground) Color.Transparent else ZuvioObsidian,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            ZuvioFiveTabBottomBar(
                activeTab = activeTab,
                onSelectTab = { tab ->
                    if (tab == ZuvioMainTab.PROJECTS) projectsInitialSubTab = ProjectsSubTab.LOCAL
                    if (tab == ZuvioMainTab.PROFILE) profileInitialSubPage = ProfileSubPage.MAIN
                    activeTab = tab
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            when (activeTab) {
                ZuvioMainTab.HOME -> ZuvioHomeTab(
                    recentProjects = allProjects,
                    isDarkTheme = profile.isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onOpenNewVideoSheet = { showNewVideoSheet = true },
                    onNewVideoPicked = onNewVideoPicked,
                    onNewVideoBlank = onNewVideoBlank,
                    onEditPhotoPicked = onEditPhotoPicked,
                    onEditPhotoBlank = onEditPhotoBlank,
                    onCreatePhotoPreset = onCreatePhotoPreset,
                    onCreatePhotoFromGallery = onCreatePhotoFromGallery,
                    onOpenTemplateCloner = { onOpenTemplateCloner(null) },
                    onQuickToolClick = { tool ->
                        when (tool) {
                            QuickToolAction.AI_GENERATOR,
                            QuickToolAction.AI_STORY_MAKER -> {
                                activeTab = ZuvioMainTab.AI_LAB
                            }
                            QuickToolAction.SPACE -> {
                                projectsInitialSubTab = ProjectsSubTab.SPACES
                                activeTab = ZuvioMainTab.PROJECTS
                            }
                            QuickToolAction.AI_CLIPPER -> {
                                showClipSplitStudio = true
                            }
                            else -> onQuickToolClick(tool)
                        }
                    },
                    onOpenProject = onOpenProject
                )

                ZuvioMainTab.TEMPLATES -> ZuvioTemplatesTab(
                    templates = feedTemplates,
                    likedTemplateIds = likedTemplateIds,
                    collections = collections,
                    onUseTemplate = onUseFeedTemplate,
                    onToggleLike = onToggleLikeTemplate,
                    onToggleSaveInCollection = onToggleSaveInCollection,
                    onCreateCollection = onCreateCollection,
                    onOpenTemplateCloner = onOpenTemplateCloner,
                    onShowToast = onShowToast
                )

                ZuvioMainTab.AI_LAB -> ZuvioAiLabTab(
                    aiState = aiLabState,
                    recentAssets = generatedAssets,
                    activeAiEndpoints = activeAiEndpoints,
                    userAiKeys = userAiKeys,
                    onSaveUserAiKeys = onSaveUserAiKeys,
                    onClearUserAiKeys = onClearUserAiKeys,
                    onQuickAddAiJsonUrl = { name, url -> onAddJsonExtension(name, url, null) },
                    onGenerate = onAiGenerate,
                    onAddAssetToTimeline = onAddGeneratedToTimeline,
                    onDownloadAsset = onDownloadGenerated,
                    onOpenExtensionsManager = {
                        profileInitialSubPage = ProfileSubPage.EXTENSIONS
                        activeTab = ZuvioMainTab.PROFILE
                    }
                )

                ZuvioMainTab.PROJECTS -> ZuvioProjectsTab(
                    initialSubTab = projectsInitialSubTab,
                    projects = allProjects,
                    selectedFilter = selectedFilter,
                    generatedAssets = generatedAssets,
                    spacesLibrary = spacesLibrary,
                    onFilterSelected = onFilterSelected,
                    onCreateNewProject = onNewVideoBlank,
                    onOpenNewVideoSheet = { showNewVideoSheet = true },
                    onOpenProject = onOpenProject,
                    onRenameProject = onRenameProject,
                    onToggleProjectStatus = onToggleProjectStatus,
                    onDuplicateProject = onDuplicateProject,
                    onDeleteProject = onDeleteProject,
                    onAddGeneratedToTimeline = onAddGeneratedToTimeline,
                    onDownloadGenerated = onDownloadGenerated,
                    onAddSpaceToEditor = onAddSpaceToEditor
                )

                ZuvioMainTab.PROFILE -> ZuvioProfileTab(
                    initialSubPage = profileInitialSubPage,
                    profile = profile,
                    allProjects = allProjects,
                    uploadedTemplatesCount = feedTemplates.count { it.isUserUploaded },
                    extensions = jsonExtensions,
                    userAiKeys = userAiKeys,
                    onSaveUserAiKeys = onSaveUserAiKeys,
                    onClearUserAiKeys = onClearUserAiKeys,
                    onUpdateLocalProfile = onUpdateLocalProfile,
                    onPickAvatarPhoto = onPickAvatarPhoto,
                    onAddJsonExtension = onAddJsonExtension,
                    onRefreshExtension = onRefreshExtension,
                    onToggleExtension = onToggleExtension,
                    onDeleteExtension = onDeleteExtension,
                    onImportJsonTemplate = onImportJsonTemplate,
                    onExportProjectToJsonTemplate = onExportProjectToJsonTemplate,
                    onSetBackgroundTexture = onSetBackgroundTexture,
                    onSetBackgroundGrayscale = onSetBackgroundGrayscale,
                    onShowToast = onShowToast
                )
            }
        }
    }
    }
    }

    if (clonerOpen) {
        SmartTemplateClonerSheet(
            initialUrl = clonerInitialUrl,
            isAnalyzing = clonerAnalyzing,
            progress = clonerProgress,
            statusText = clonerStatus,
            blueprint = clonerBlueprint,
            errorMessage = clonerError,
            highlightLocalBackup = clonerHighlightLocalBackup,
            onAnalyze = onAnalyzeTemplateClone,
            onOpenSlotSelectorTray = onOpenSlotTrayFromCloner,
            onOpenBlueprintPreviewOnly = onPreviewClonedBlueprintOnly,
            onDismiss = onDismissTemplateCloner
        )
    }

    if (slotTrayRequest != null) {
        TemplateSlotSelectorSheet(
            request = slotTrayRequest,
            onConfirmSlots = onConfirmSlotTray,
            onPreviewWithoutMedia = onPreviewSlotTrayWithoutMedia,
            onDismiss = onDismissSlotTray
        )
    }

    if (showNewVideoSheet) {
        NewVideoCreationSheet(
            onConfirmItems = { items ->
                showNewVideoSheet = false
                onNewVideoCreationItems(items)
            },
            onDismiss = { showNewVideoSheet = false }
        )
    }
    }
}

@Composable
private fun ZuvioFiveTabBottomBar(
    activeTab: ZuvioMainTab,
    onSelectTab: (ZuvioMainTab) -> Unit
) {
    Surface(
        color = ZuvioCharcoal,
        border = BorderStroke(1.dp, ZuvioBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZuvioMainTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val icon = when (tab) {
                    ZuvioMainTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                    ZuvioMainTab.TEMPLATES -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
                    ZuvioMainTab.AI_LAB -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
                    ZuvioMainTab.PROJECTS -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
                    ZuvioMainTab.PROFILE -> if (selected) Icons.Rounded.AccountCircle else Icons.Outlined.AccountCircle
                }
                val tint = when {
                    selected && tab == ZuvioMainTab.AI_LAB -> ZuvioCyan
                    selected -> ZuvioCrimsonBright
                    else -> ZuvioSilverMuted
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) }
                        .testTag("bottom_tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) tint.copy(alpha = 0.14f) else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
