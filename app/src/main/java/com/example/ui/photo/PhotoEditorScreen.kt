package com.example.ui.photo

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.PhotoDockTab
import com.example.model.PhotoFillType
import com.example.model.VectorFillConfig
import com.example.model.VectorLayerKind
import com.example.ui.components.ZuvioDraggableBottomSheet
import com.example.ui.editor.HybridBackgroundRemoverModal
import com.example.viewmodel.EyedropperTarget
import com.example.viewmodel.PhotoEditorViewModel

private val PhotoStudioAccent = Color(0xFF8B5CF6)

/**
 * Dedicated Canva-style Vector Photo & Thumbnail Editor screen.
 * - Zero video timeline shown.
 * - Follows Zuvio Cut Dark/Light theme toggle.
 * - Primary bottom dock tabs ONLY: Styles, Elements, Text, Gallery, Tools, Background, Layers.
 */
@Composable
fun PhotoEditorScreen(
    viewModel: PhotoEditorViewModel,
    onBackToDashboard: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var viewportZoom by remember { mutableFloatStateOf(1f) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showBackgroundColorSheet by remember { mutableStateOf(false) }

    val galleryElementPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.importForegroundPhoto(uri)
    }

    val backgroundReplacePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.replaceBackgroundFromGallery(uri)
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    BackHandler {
        when {
            state.eyedropperTarget != EyedropperTarget.NONE -> viewModel.startEyedropper(EyedropperTarget.NONE)
            state.activeDockTab != null -> viewModel.setActiveDockTab(null)
            state.selectedLayerId != null || state.backgroundSelected -> viewModel.clearSelection()
            else -> {
                viewModel.saveNow(updateThumbnail = true) { onBackToDashboard() }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.saveNow(updateThumbnail = true) { onBackToDashboard() } },
                        modifier = Modifier.testTag("photo_editor_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to home")
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showRenameDialog = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${state.document.widthPx} × ${state.document.heightPx} px",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = viewModel::undo,
                        enabled = state.canUndo,
                        modifier = Modifier.testTag("photo_undo_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        onClick = viewModel::redo,
                        enabled = state.canRedo,
                        modifier = Modifier.testTag("photo_redo_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                    }

                    Button(
                        onClick = { viewModel.setExportSheetOpen(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = PhotoStudioAccent),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .padding(end = 4.dp)
                            .testTag("photo_export_btn")
                    ) {
                        Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
            ) {
                val selected = state.selectedLayer
                val designColors = remember(state.document) { viewModel.collectDesignColors() }

                // Expandable Dock Panels
                when (state.activeDockTab) {
                    PhotoDockTab.STYLES -> {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PhotoStylesSheet(
                            activePaletteId = state.document.activePaletteId,
                            activeFontSetId = state.document.activeFontSetId,
                            onApplyPalette = { viewModel.applyPalette(it) },
                            onShuffleStyle = viewModel::shuffleCurrentStyle,
                            onApplyFontSet = viewModel::applyFontSet
                        )
                    }
                    PhotoDockTab.ELEMENTS -> {
                        // Rendered inside the main content Box as a 3-snap ZuvioDraggableBottomSheet
                    }
                    PhotoDockTab.TEXT -> {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PhotoTextInsertSheet(
                            onAddTextRole = viewModel::addTextLayer,
                            onAddFontCombo = viewModel::addFontCombination
                        )
                    }
                    PhotoDockTab.TOOLS -> {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FloatingToolsSubBar(
                            toolMode = state.toolMode,
                            penColorArgb = state.penColorArgb,
                            penStrokePx = state.penStrokePx,
                            connectorStyle = state.connectorStyle,
                            onSelectToolMode = viewModel::setToolMode,
                            onSetPenStyle = viewModel::setPenStyle,
                            onStartPenEyedropper = { viewModel.startEyedropper(EyedropperTarget.FREEHAND_PEN) },
                            onQuickAddShape = viewModel::addShapeLayer,
                            onQuickAddConnector = { st, arrow ->
                                viewModel.setConnectorStyle(st)
                                viewModel.addConnectorLayer(st, arrowEnd = arrow)
                            },
                            onClose = { viewModel.setActiveDockTab(null) }
                        )
                    }
                    PhotoDockTab.BACKGROUND -> {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SubTabPill("Replace Photo", selected = false, Modifier.weight(1f)) {
                                    backgroundReplacePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                SubTabPill("White Page", selected = false, Modifier.weight(1f)) {
                                    viewModel.setBackgroundFill(VectorFillConfig(PhotoFillType.SOLID, 0xFFFFFFFFL))
                                }
                            }
                            PhotoColorAndGradientPanel(
                                currentFill = state.document.background.fill,
                                designColors = designColors,
                                allowGradients = true,
                                onFillChange = viewModel::setBackgroundFill,
                                onStartEyedropper = { viewModel.startEyedropper(EyedropperTarget.BACKGROUND) }
                            )
                        }
                    }
                    else -> {
                        // Contextual Bars when element or background is tapped
                        if (selected != null && selected.kind == VectorLayerKind.TEXT) {
                            TextLayerContextBar(
                                layer = selected,
                                designColors = designColors,
                                onEditText = { viewModel.openTextEditor(selected.id) },
                                onOpenStyles = { viewModel.setActiveDockTab(PhotoDockTab.STYLES) },
                                onUpdateLayer = viewModel::updateSelectedLayer,
                                onStartTextEyedropper = { viewModel.startEyedropper(EyedropperTarget.SELECTED_TEXT) },
                                onClose = viewModel::clearSelection
                            )
                        } else if (selected != null) {
                            ElementLayerContextBar(
                                layer = selected,
                                designColors = designColors,
                                onUpdateLayer = viewModel::updateSelectedLayer,
                                onStartFillEyedropper = { viewModel.startEyedropper(EyedropperTarget.SELECTED_FILL) },
                                onOpenRemoveBg = viewModel::openCutoutForSelectedLayer,
                                onReplaceImage = {
                                    galleryElementPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onOpenLayers = { viewModel.setActiveDockTab(PhotoDockTab.LAYERS) },
                                onClose = viewModel::clearSelection
                            )
                        } else if (state.backgroundSelected) {
                            if (showBackgroundColorSheet) {
                                PhotoColorAndGradientPanel(
                                    currentFill = state.document.background.fill,
                                    designColors = designColors,
                                    allowGradients = true,
                                    onFillChange = viewModel::setBackgroundFill,
                                    onStartEyedropper = { viewModel.startEyedropper(EyedropperTarget.BACKGROUND) }
                                )
                            }
                            BackgroundContextBar(
                                onReplace = {
                                    backgroundReplacePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onOpenStyles = { viewModel.setActiveDockTab(PhotoDockTab.STYLES) },
                                onOpenColor = { showBackgroundColorSheet = !showBackgroundColorSheet },
                                onOpenLayers = { viewModel.setActiveDockTab(PhotoDockTab.LAYERS) },
                                onClose = {
                                    showBackgroundColorSheet = false
                                    viewModel.clearSelection()
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Exact 7 Primary Bottom Dock Tabs (No TypeWarp, Apps, Translate, or Templates!)
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("photo_editor_primary_dock"),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tabs = listOf(
                        Triple(PhotoDockTab.STYLES, "Styles", Icons.Rounded.Style),
                        Triple(PhotoDockTab.ELEMENTS, "Elements", Icons.Rounded.Category),
                        Triple(PhotoDockTab.TEXT, "Text", Icons.Rounded.TextFields),
                        Triple(PhotoDockTab.GALLERY, "Gallery", Icons.Rounded.PhotoLibrary),
                        Triple(PhotoDockTab.TOOLS, "Tools", Icons.Rounded.Build),
                        Triple(PhotoDockTab.BACKGROUND, "Background", Icons.Rounded.Wallpaper),
                        Triple(PhotoDockTab.LAYERS, "Layers", Icons.Rounded.Layers)
                    )
                    items(tabs) { (tab, label, icon) ->
                        val active = state.activeDockTab == tab
                        PhotoDockButton(
                            label = label,
                            icon = icon,
                            active = active,
                            onClick = {
                                showBackgroundColorSheet = false
                                if (tab == PhotoDockTab.GALLERY) {
                                    galleryElementPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                } else {
                                    viewModel.setActiveDockTab(tab)
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PhotoVectorStage(
                document = state.document,
                selectedLayerId = state.selectedLayerId,
                backgroundSelected = state.backgroundSelected,
                toolMode = state.toolMode,
                penColorArgb = state.penColorArgb,
                penStrokePx = state.penStrokePx,
                eyedropperTarget = state.eyedropperTarget,
                viewportZoom = viewportZoom,
                onViewportZoomChange = { viewportZoom = it },
                onSelectLayer = {
                    showBackgroundColorSheet = false
                    viewModel.selectLayer(it)
                },
                onSelectBackground = {
                    viewModel.selectBackground()
                },
                onDoubleTapText = { id -> viewModel.openTextEditor(id) },
                onUpdateLayerLive = viewModel::updateLayerLive,
                onCommitGesture = viewModel::pushUndoSnapshot,
                onAddFreehandStroke = viewModel::addFreehandStroke,
                onEyedropperPicked = viewModel::applyEyedropperColor,
                onDuplicateSelected = { state.selectedLayerId?.let(viewModel::duplicateLayer) },
                onDeleteSelected = { state.selectedLayerId?.let(viewModel::deleteLayer) },
                onBringForward = { state.selectedLayerId?.let(viewModel::bringLayerForward) },
                onSendBackward = { state.selectedLayerId?.let(viewModel::sendLayerBackward) },
                onToggleLock = { state.selectedLayerId?.let(viewModel::toggleLayerLock) },
                onFlipH = { viewModel.updateSelectedLayer { it.copy(flipH = !it.flipH) } },
                modifier = Modifier.fillMaxSize()
            )

            if (state.activeDockTab == PhotoDockTab.ELEMENTS) {
                ZuvioDraggableBottomSheet(
                    onDismiss = { viewModel.setActiveDockTab(null) },
                    title = "Elements",
                    subtitle = "Shapes, Lines, Graphics & Frames",
                    titleAccent = PhotoStudioAccent,
                    sheetTestTag = "photo_elements_draggable_sheet",
                    applyNavigationBarsPadding = false
                ) { onCollapseIfExpanded, _, _ ->
                    PhotoElementsSheet(
                        recentlyUsedIds = state.document.recentlyUsedElementIds,
                        onAddShape = viewModel::addShapeLayer,
                        onAddGraphic = viewModel::addGraphicLayer,
                        onAddFrame = viewModel::addFrameLayer,
                        onAddConnector = viewModel::addConnectorLayer,
                        fillSheetHeight = true,
                        onItemSelected = onCollapseIfExpanded
                    )
                }
            }
        }
    }

    // Layers Drawer Sheet
    if (state.activeDockTab == PhotoDockTab.LAYERS) {
        PhotoLayersSheet(
            document = state.document,
            selectedLayerId = state.selectedLayerId,
            multiSelectedIds = state.multiSelectedIds,
            onSelectLayer = {
                viewModel.selectLayer(it)
                viewModel.setActiveDockTab(null)
            },
            onSelectBackground = { viewModel.selectBackground() },
            onToggleMultiSelect = viewModel::toggleMultiSelectLayer,
            onClearMultiSelect = viewModel::clearMultiSelection,
            onDeleteMultiSelected = viewModel::deleteMultiSelectedLayers,
            onToggleVisibilityMultiSelected = viewModel::hideShowMultiSelectedLayers,
            onReorderTopDown = viewModel::reorderLayerTopDown,
            onToggleVisibility = viewModel::toggleLayerVisibility,
            onToggleLock = viewModel::toggleLayerLock,
            onDismiss = { viewModel.setActiveDockTab(null) }
        )
    }

    // Export Sheet
    if (state.isExportSheetOpen) {
        PhotoExportSheet(
            document = state.document,
            isExporting = state.isExporting,
            onExport = viewModel::exportDesign,
            onDismiss = { viewModel.setExportSheetOpen(false) }
        )
    }

    // Inline Text Editing Dialog
    state.editingTextLayerId?.let { layerId ->
        val layer = state.document.layers.firstOrNull { it.id == layerId }
        if (layer != null) {
            var draft by remember(layerId) { mutableStateOf(layer.text) }
            AlertDialog(
                onDismissRequest = { viewModel.openTextEditor(null) },
                title = { Text("Edit Text", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("photo_text_edit_input")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.selectLayer(layerId)
                            viewModel.updateSelectedLayer {
                                it.copy(text = draft, name = draft.replace("\n", " ").take(22).ifBlank { it.name })
                            }
                            viewModel.openTextEditor(null)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PhotoStudioAccent)
                    ) {
                        Text("Apply", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.openTextEditor(null) }) { Text("Cancel") }
                }
            )
        }
    }

    // Rename Project Dialog
    if (showRenameDialog) {
        var draft by remember(state.title) { mutableStateOf(state.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Design", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateTitle(draft)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PhotoStudioAccent)
                ) {
                    Text("Save", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Reuse Zuvio Cut's existing HybridBackgroundRemoverModal (Auto + Manual Cutout)!
    state.cutoutWorkState?.let { cutout ->
        HybridBackgroundRemoverModal(
            workState = cutout,
            segmentationEngine = viewModel.segmentationEngine,
            onUpdateAutoParams = viewModel::updateAutoCutoutParams,
            onApplyMask = viewModel::applyCutoutMask,
            onDisableCutout = viewModel::disableCutoutForSelectedLayer,
            onDismiss = viewModel::dismissCutout
        )
    }
}

@Composable
private fun PhotoDockButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    val fg = if (active) PhotoStudioAccent else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) PhotoStudioAccent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag("photo_dock_${label.lowercase()}")
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}
