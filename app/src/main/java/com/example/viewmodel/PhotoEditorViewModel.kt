package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.MediaAssetStore
import com.example.data.ProjectRepository
import com.example.engine.SegmentationEngine
import com.example.engine.photo.PhotoFontCombinationPreset
import com.example.engine.photo.PhotoFontSet
import com.example.engine.photo.PhotoStyleCatalog
import com.example.engine.photo.PhotoStylePalette
import com.example.engine.photo.PhotoVectorRenderer
import com.example.model.AspectRatioPreset
import com.example.model.PhotoBackgroundConfig
import com.example.model.PhotoBackgroundKind
import com.example.model.PhotoCanvasPreset
import com.example.model.PhotoDesignDocument
import com.example.model.PhotoDockTab
import com.example.model.PhotoExportFormat
import com.example.model.PhotoFillType
import com.example.model.PhotoTextRole
import com.example.model.PhotoToolMode
import com.example.model.ProjectStatus
import com.example.model.ProjectTimeline
import com.example.model.VectorConnectorStyle
import com.example.model.VectorFillConfig
import com.example.model.VectorFrameKind
import com.example.model.VectorGraphicKind
import com.example.model.VectorLayer
import com.example.model.VectorLayerKind
import com.example.model.VectorPoint
import com.example.model.VectorShapeKind
import com.example.model.VideoProject
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class EyedropperTarget {
    NONE,
    BACKGROUND,
    SELECTED_FILL,
    SELECTED_TEXT,
    FREEHAND_PEN
}

data class PhotoEditorUiState(
    val projectId: String? = null,
    val title: String = "Untitled Photo",
    val document: PhotoDesignDocument = PhotoDesignDocument(),
    val selectedLayerId: String? = null,
    val backgroundSelected: Boolean = false,
    val multiSelectedIds: Set<String> = emptySet(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val activeDockTab: PhotoDockTab? = null,
    val toolMode: PhotoToolMode = PhotoToolMode.SELECT,
    val penColorArgb: Long = 0xFF111827L,
    val penStrokePx: Float = 8f,
    val connectorStyle: VectorConnectorStyle = VectorConnectorStyle.CURVED,
    val eyedropperTarget: EyedropperTarget = EyedropperTarget.NONE,
    val isExportSheetOpen: Boolean = false,
    val isExporting: Boolean = false,
    val editingTextLayerId: String? = null,
    val cutoutWorkState: CutoutWorkState? = null,
    val snackbarMessage: String? = null,
    val shuffleOffset: Int = 0
) {
    val selectedLayer: VectorLayer?
        get() = selectedLayerId?.let { id -> document.layers.firstOrNull { it.id == id } }
}

class PhotoEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository(
        AppDatabase.getInstance(application).projectDao(),
        MediaAssetStore(application)
    )
    val segmentationEngine = SegmentationEngine()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val docAdapter = moshi.adapter(PhotoDesignDocument::class.java)

    private val _uiState = MutableStateFlow(PhotoEditorUiState())
    val uiState: StateFlow<PhotoEditorUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<PhotoDesignDocument>()
    private val redoStack = ArrayDeque<PhotoDesignDocument>()
    private var autoSaveJob: Job? = null
    private var activeProject: VideoProject? = null

    fun createBlankProject(
        preset: PhotoCanvasPreset?,
        customWidthPx: Int = 1080,
        customHeightPx: Int = 1080,
        customTitle: String? = null,
        onReady: (String) -> Unit
    ) {
        val w = (preset?.widthPx ?: customWidthPx).coerceIn(200, 4096)
        val h = (preset?.heightPx ?: customHeightPx).coerceIn(200, 4096)
        val label = preset?.label ?: "Custom ($w×$h)"
        val title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: label
        val doc = PhotoDesignDocument(
            widthPx = w,
            heightPx = h,
            presetLabel = label,
            background = PhotoBackgroundConfig(
                kind = PhotoBackgroundKind.COLOR,
                fill = VectorFillConfig(PhotoFillType.SOLID, 0xFFFFFFFFL)
            )
        )
        persistNewProject(title, doc, onReady)
    }

    fun createProjectFromGalleryPhoto(
        uri: Uri,
        customTitle: String? = null,
        onReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            val copied = repository.assetStore.importUriToLocalStorage(uri, "photo")
            if (copied == null) {
                showMessage("Could not load selected photo")
                return@launch
            }
            val dims = repository.assetStore.readImageDimensions(copied.localPath)
            val rawW = (dims?.first ?: 1080).coerceAtLeast(1)
            val rawH = (dims?.second ?: 1080).coerceAtLeast(1)
            // Auto-size canvas cleanly to photo natural aspect ratio (capped nicely for crisp speed)
            val maxEdge = 2048f
            val scale = min(maxEdge / max(rawW, rawH).toFloat(), 1f)
            val canvasW = (rawW * scale).roundToInt().coerceIn(320, 2048)
            val canvasH = (rawH * scale).roundToInt().coerceIn(320, 2048)
            val title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: "Photo Design"
            val doc = PhotoDesignDocument(
                widthPx = canvasW,
                heightPx = canvasH,
                presetLabel = "Photo (${canvasW}×${canvasH})",
                background = PhotoBackgroundConfig(
                    kind = PhotoBackgroundKind.IMAGE,
                    fill = VectorFillConfig(PhotoFillType.SOLID, 0xFFFFFFFFL),
                    imagePath = copied.localPath
                )
            )
            persistNewProject(title, doc, onReady)
        }
    }

    private fun persistNewProject(title: String, doc: PhotoDesignDocument, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = "photo_${UUID.randomUUID().toString().take(8)}"
            val docJson = docAdapter.toJson(doc)
            val timeline = ProjectTimeline(
                aspectRatio = closestAspectPreset(doc.widthPx, doc.heightPx),
                originalAspectRatio = doc.widthPx.toFloat() / doc.heightPx.toFloat().coerceAtLeast(1f),
                isPhotoProject = true,
                photoDocumentJson = docJson
            )
            val thumbPath = PhotoVectorRenderer.saveThumbnail(getApplication(), id, doc)
            val project = VideoProject(
                id = id,
                title = title,
                status = ProjectStatus.DRAFT,
                aspectRatio = timeline.aspectRatio,
                durationMs = 0L,
                thumbnailPath = thumbPath,
                updatedAt = now,
                lastOpenedAt = now,
                isCustomCover = false,
                timeline = timeline
            )
            repository.saveProject(project, touchLastOpened = true)
            activeProject = project
            resetHistory()
            _uiState.value = PhotoEditorUiState(
                projectId = id,
                title = title,
                document = doc
            )
            onReady(id)
        }
    }

    fun openProject(projectId: String) {
        viewModelScope.launch {
            val proj = repository.getProject(projectId) ?: return@launch
            repository.markProjectOpened(projectId)
            val doc = decodeOrSeedDocument(proj)
            activeProject = proj
            resetHistory()
            _uiState.value = PhotoEditorUiState(
                projectId = proj.id,
                title = proj.title,
                document = doc
            )
        }
    }

    private fun decodeOrSeedDocument(proj: VideoProject): PhotoDesignDocument {
        val rawJson = proj.timeline.photoDocumentJson
        if (!rawJson.isNullOrBlank()) {
            runCatching { docAdapter.fromJson(rawJson) }.getOrNull()?.let { return it }
        }
        // Graceful fallback for legacy timeline-based photo projects
        val firstImage = proj.timeline.tracks
            .flatMap { it.clips }
            .firstOrNull { !it.mediaPath.isNullOrBlank() }
        val ratio = proj.timeline.effectiveAspectRatio().coerceIn(0.4f, 2.5f)
        val (w, h) = if (ratio >= 1f) {
            1280 to (1280f / ratio).roundToInt().coerceIn(400, 2048)
        } else {
            (1080f * ratio).roundToInt().coerceIn(400, 2048) to 1350
        }
        return PhotoDesignDocument(
            widthPx = w,
            heightPx = h,
            presetLabel = "${w}×${h}",
            background = if (firstImage?.mediaPath != null) {
                PhotoBackgroundConfig(
                    kind = PhotoBackgroundKind.IMAGE,
                    imagePath = firstImage.mediaPath
                )
            } else {
                PhotoBackgroundConfig()
            }
        )
    }

    private fun resetHistory() {
        undoStack.clear()
        redoStack.clear()
    }

    private fun commitDocument(recordUndo: Boolean = true, transform: (PhotoDesignDocument) -> PhotoDesignDocument) {
        val current = _uiState.value.document
        val next = transform(current)
        if (next == current) return
        if (recordUndo) {
            undoStack.addLast(current)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        _uiState.update {
            it.copy(
                document = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleAutoSave()
    }

    fun updateLayerLive(layerId: String, transform: (VectorLayer) -> VectorLayer) {
        _uiState.update { st ->
            st.copy(
                document = st.document.copy(
                    layers = st.document.layers.map { if (it.id == layerId) transform(it) else it }
                )
            )
        }
    }

    fun pushUndoSnapshot(beforeGesture: PhotoDesignDocument) {
        if (beforeGesture == _uiState.value.document) return
        undoStack.addLast(beforeGesture)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty()) }
        scheduleAutoSave()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.document)
        _uiState.update {
            it.copy(
                document = prev,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                selectedLayerId = it.selectedLayerId?.takeIf { id -> prev.layers.any { l -> l.id == id } }
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.document)
        _uiState.update {
            it.copy(
                document = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleAutoSave()
    }

    fun updateTitle(newTitle: String) {
        val clean = newTitle.trim().ifBlank { "Untitled Photo" }
        _uiState.update { it.copy(title = clean) }
        scheduleAutoSave()
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(450L)
            saveNow(updateThumbnail = true)
        }
    }

    fun saveNow(updateThumbnail: Boolean = true, onDone: (() -> Unit)? = null) {
        val state = _uiState.value
        val base = activeProject ?: return
        val doc = state.document
        viewModelScope.launch {
            val thumbPath = if (updateThumbnail) {
                PhotoVectorRenderer.saveThumbnail(getApplication(), base.id, doc) ?: base.thumbnailPath
            } else {
                base.thumbnailPath
            }
            val updatedTimeline = base.timeline.copy(
                aspectRatio = closestAspectPreset(doc.widthPx, doc.heightPx),
                originalAspectRatio = doc.widthPx.toFloat() / doc.heightPx.toFloat().coerceAtLeast(1f),
                isPhotoProject = true,
                photoDocumentJson = docAdapter.toJson(doc)
            )
            val updated = base.copy(
                title = state.title,
                aspectRatio = updatedTimeline.aspectRatio,
                thumbnailPath = thumbPath,
                timeline = updatedTimeline
            )
            activeProject = updated
            repository.saveProject(updated, touchLastOpened = true)
            onDone?.invoke()
        }
    }

    // ---- Selection & Dock ----
    fun selectLayer(layerId: String?) {
        _uiState.update {
            it.copy(
                selectedLayerId = layerId,
                backgroundSelected = false,
                toolMode = if (layerId != null && it.toolMode != PhotoToolMode.SELECT) PhotoToolMode.SELECT else it.toolMode
            )
        }
    }

    fun selectBackground() {
        _uiState.update {
            it.copy(
                selectedLayerId = null,
                backgroundSelected = true,
                toolMode = PhotoToolMode.SELECT
            )
        }
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                selectedLayerId = null,
                backgroundSelected = false
            )
        }
    }

    fun setActiveDockTab(tab: PhotoDockTab?) {
        _uiState.update { st ->
            st.copy(
                activeDockTab = if (st.activeDockTab == tab) null else tab,
                toolMode = if (tab == PhotoDockTab.TOOLS) st.toolMode else PhotoToolMode.SELECT
            )
        }
    }

    fun setToolMode(mode: PhotoToolMode) {
        _uiState.update {
            it.copy(
                toolMode = mode,
                selectedLayerId = if (mode == PhotoToolMode.FREEHAND_PEN) null else it.selectedLayerId,
                backgroundSelected = false
            )
        }
    }

    fun setPenStyle(colorArgb: Long? = null, strokePx: Float? = null) {
        _uiState.update {
            it.copy(
                penColorArgb = colorArgb ?: it.penColorArgb,
                penStrokePx = (strokePx ?: it.penStrokePx).coerceIn(2f, 48f)
            )
        }
    }

    fun setConnectorStyle(style: VectorConnectorStyle) {
        _uiState.update { it.copy(connectorStyle = style) }
    }

    fun openTextEditor(layerId: String?) {
        _uiState.update { it.copy(editingTextLayerId = layerId) }
    }

    fun setExportSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isExportSheetOpen = open) }
    }

    fun startEyedropper(target: EyedropperTarget) {
        _uiState.update { it.copy(eyedropperTarget = target) }
        if (target != EyedropperTarget.NONE) {
            showMessage("Tap anywhere on the canvas to pick a color")
        }
    }

    fun applyEyedropperColor(argb: Long) {
        val target = _uiState.value.eyedropperTarget
        when (target) {
            EyedropperTarget.BACKGROUND -> setBackgroundFill(VectorFillConfig(PhotoFillType.SOLID, argb))
            EyedropperTarget.SELECTED_FILL -> _uiState.value.selectedLayerId?.let { id ->
                commitDocument { doc ->
                    doc.copy(layers = doc.layers.map {
                        if (it.id == id) it.copy(fill = VectorFillConfig(PhotoFillType.SOLID, argb)) else it
                    })
                }
            }
            EyedropperTarget.SELECTED_TEXT -> _uiState.value.selectedLayerId?.let { id ->
                commitDocument { doc ->
                    doc.copy(layers = doc.layers.map {
                        if (it.id == id) it.copy(textFill = VectorFillConfig(PhotoFillType.SOLID, argb)) else it
                    })
                }
            }
            EyedropperTarget.FREEHAND_PEN -> setPenStyle(colorArgb = argb)
            EyedropperTarget.NONE -> Unit
        }
        _uiState.update { it.copy(eyedropperTarget = EyedropperTarget.NONE) }
        showMessage("Picked color #${String.format("%06X", (argb and 0xFFFFFFL).toInt())}")
    }

    // ---- Add Elements ----
    fun addTextLayer(role: PhotoTextRole) {
        val doc = _uiState.value.document
        val fontSet = PhotoStyleCatalog.fontSets.firstOrNull { it.id == doc.activeFontSetId }
        val palette = PhotoStyleCatalog.palettes.firstOrNull { it.id == doc.activePaletteId }
        val fontId = fontSet?.let { PhotoStyleCatalog.fontForRole(it, role) } ?: when (role) {
            PhotoTextRole.HEADING -> "playfair_display"
            PhotoTextRole.SUBHEADING -> "hanken_grotesk"
            PhotoTextRole.BODY, PhotoTextRole.BOX -> "inter"
        }
        val colorArgb = when {
            palette != null && role == PhotoTextRole.HEADING -> palette.colors[1]
            palette != null && role == PhotoTextRole.SUBHEADING -> palette.colors[2]
            palette != null -> palette.colors[3]
            isDarkColor(doc.background.fill.solidColorArgb) && doc.background.kind == PhotoBackgroundKind.COLOR -> 0xFFF8FAFCL
            else -> 0xFF111827L
        }
        val baseDim = min(doc.widthPx, doc.heightPx).toFloat()
        val fontSizePx = (baseDim * role.defaultSizeFactor).coerceIn(18f, 180f)
        val layer = VectorLayer(
            kind = VectorLayerKind.TEXT,
            name = role.defaultText.take(22),
            centerX = doc.widthPx / 2f,
            centerY = doc.heightPx / 2f,
            width = doc.widthPx * 0.78f,
            height = fontSizePx * 2.2f,
            textRole = role,
            text = role.defaultText,
            fontId = fontId,
            fontSizePx = fontSizePx,
            textFill = VectorFillConfig(PhotoFillType.SOLID, colorArgb),
            bold = role.defaultBold
        )
        commitDocument { d -> d.copy(layers = d.layers + layer) }
        _uiState.update { it.copy(selectedLayerId = layer.id, backgroundSelected = false, activeDockTab = null) }
    }

    fun addFontCombination(combo: PhotoFontCombinationPreset) {
        val doc = _uiState.value.document
        val baseDim = min(doc.widthPx, doc.heightPx).toFloat()
        val hSize = (baseDim * 0.072f).coerceIn(28f, 180f)
        val sSize = (baseDim * 0.036f).coerceIn(18f, 96f)
        val heading = VectorLayer(
            kind = VectorLayerKind.TEXT,
            name = "Heading",
            centerX = doc.widthPx / 2f,
            centerY = doc.heightPx * 0.44f,
            width = doc.widthPx * 0.82f,
            height = hSize * 1.9f,
            textRole = PhotoTextRole.HEADING,
            text = combo.headingText,
            fontId = combo.headingFontId,
            fontSizePx = hSize,
            textFill = VectorFillConfig(PhotoFillType.SOLID, combo.headingColor),
            bold = true,
            uppercase = combo.uppercaseHeading
        )
        val sub = VectorLayer(
            kind = VectorLayerKind.TEXT,
            name = "Subheading",
            centerX = doc.widthPx / 2f,
            centerY = doc.heightPx * 0.56f,
            width = doc.widthPx * 0.76f,
            height = sSize * 1.8f,
            textRole = PhotoTextRole.SUBHEADING,
            text = combo.subText,
            fontId = combo.subFontId,
            fontSizePx = sSize,
            textFill = VectorFillConfig(PhotoFillType.SOLID, combo.subColor),
            bold = false
        )
        commitDocument { d -> d.copy(layers = d.layers + heading + sub) }
        _uiState.update { it.copy(selectedLayerId = heading.id, backgroundSelected = false, activeDockTab = null) }
    }

    fun addShapeLayer(kind: VectorShapeKind) {
        val doc = _uiState.value.document
        val size = min(doc.widthPx, doc.heightPx) * 0.34f
        val accent = PhotoStyleCatalog.palettes.firstOrNull { it.id == doc.activePaletteId }?.colors?.getOrNull(4) ?: 0xFF8B5CF6L
        val layer = VectorLayer(
            kind = VectorLayerKind.SHAPE,
            name = kind.label,
            centerX = doc.widthPx / 2f,
            centerY = doc.heightPx / 2f,
            width = if (kind == VectorShapeKind.PILL) size * 1.45f else size,
            height = if (kind == VectorShapeKind.PILL) size * 0.58f else size,
            shapeKind = kind,
            fill = VectorFillConfig(PhotoFillType.SOLID, accent)
        )
        recordRecentAndAdd("shape:${kind.name}", layer)
    }

    fun addGraphicLayer(kind: VectorGraphicKind) {
        val doc = _uiState.value.document
        val size = min(doc.widthPx, doc.heightPx) * 0.24f
        val accent = PhotoStyleCatalog.palettes.firstOrNull { it.id == doc.activePaletteId }?.colors?.getOrNull(2) ?: 0xFFEC4899L
        val layer = VectorLayer(
            kind = VectorLayerKind.GRAPHIC,
            name = kind.label,
            centerX = doc.widthPx / 2f,
            centerY = doc.heightPx / 2f,
            width = size,
            height = size,
            graphicKind = kind,
            fill = VectorFillConfig(PhotoFillType.SOLID, accent)
        )
        recordRecentAndAdd("graphic:${kind.name}", layer)
    }

    fun addFrameLayer(kind: VectorFrameKind) {
        val doc = _uiState.value.document
        val size = min(doc.widthPx, doc.heightPx) * 0.44f
        val layer = VectorLayer(
            kind = VectorLayerKind.FRAME,
            name = "${kind.label} Frame",
            centerX = doc.widthPx / 2f,
            centerY = doc.heightPx / 2f,
            width = if (kind == VectorFrameKind.POLAROID) size * 0.88f else size,
            height = if (kind == VectorFrameKind.POLAROID) size * 1.08f else size,
            frameKind = kind
        )
        recordRecentAndAdd("frame:${kind.name}", layer)
    }

    fun addConnectorLayer(style: VectorConnectorStyle, arrowEnd: Boolean = true, dashed: Boolean = false) {
        val doc = _uiState.value.document
        val sx = doc.widthPx * 0.24f
        val sy = doc.heightPx * 0.54f
        val ex = doc.widthPx * 0.76f
        val ey = doc.heightPx * 0.46f
        val cx = (sx + ex) / 2f
        val cy = if (style == VectorConnectorStyle.CURVED) (sy + ey) / 2f - min(doc.widthPx, doc.heightPx) * 0.16f else (sy + ey) / 2f
        val strokeW = (min(doc.widthPx, doc.heightPx) * 0.008f).coerceIn(4f, 18f)
        val layer = VectorLayer(
            kind = VectorLayerKind.LINE_CONNECTOR,
            name = "${style.label} Line",
            centerX = cx,
            centerY = cy,
            width = abs(ex - sx).coerceAtLeast(40f),
            height = abs(ey - sy).coerceAtLeast(40f),
            connectorStyle = style,
            startX = sx,
            startY = sy,
            endX = ex,
            endY = ey,
            controlX = cx,
            controlY = cy,
            fill = VectorFillConfig(PhotoFillType.SOLID, 0xFF111827L),
            strokeWidthPx = strokeW,
            arrowEnd = arrowEnd,
            dashed = dashed
        )
        recordRecentAndAdd("line:${style.name}:$arrowEnd:$dashed", layer)
    }

    fun addFreehandStroke(points: List<VectorPoint>) {
        if (points.size < 2) return
        val minX = points.minOf { it.x }
        val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }
        val st = _uiState.value
        val layer = VectorLayer(
            kind = VectorLayerKind.FREEHAND,
            name = "Vector Stroke",
            centerX = (minX + maxX) / 2f,
            centerY = (minY + maxY) / 2f,
            width = (maxX - minX).coerceAtLeast(24f),
            height = (maxY - minY).coerceAtLeast(24f),
            fill = VectorFillConfig(PhotoFillType.SOLID, st.penColorArgb),
            strokeWidthPx = st.penStrokePx,
            freehandPoints = points
        )
        commitDocument { d -> d.copy(layers = d.layers + layer) }
    }

    private fun recordRecentAndAdd(token: String, layer: VectorLayer) {
        commitDocument { d ->
            val updatedRecent = (listOf(token) + d.recentlyUsedElementIds.filterNot { it == token }).take(10)
            d.copy(layers = d.layers + layer, recentlyUsedElementIds = updatedRecent)
        }
        _uiState.update { it.copy(selectedLayerId = layer.id, backgroundSelected = false, activeDockTab = null, toolMode = PhotoToolMode.SELECT) }
    }

    // ---- Gallery Import / Background Replace ----
    fun importForegroundPhoto(uri: Uri) {
        viewModelScope.launch {
            val copied = repository.assetStore.importUriToLocalStorage(uri, "photo") ?: run {
                showMessage("Could not import image")
                return@launch
            }
            val selected = _uiState.value.selectedLayer
            // If user selected a Frame layer, slot photo directly into that SVG frame!
            if (selected != null && selected.kind == VectorLayerKind.FRAME) {
                commitDocument { d ->
                    d.copy(layers = d.layers.map {
                        if (it.id == selected.id) {
                            it.copy(imagePath = copied.localPath, cutoutImagePath = null, cutoutEnabled = false, imageZoom = 1f, imagePanX = 0f, imagePanY = 0f)
                        } else it
                    })
                }
                showMessage("Photo placed inside ${selected.frameKind.label} frame")
                return@launch
            }

            val dims = repository.assetStore.readImageDimensions(copied.localPath)
            val iw = (dims?.first ?: 800).toFloat().coerceAtLeast(1f)
            val ih = (dims?.second ?: 800).toFloat().coerceAtLeast(1f)
            val doc = _uiState.value.document
            val maxW = doc.widthPx * 0.62f
            val maxH = doc.heightPx * 0.62f
            val scale = min(maxW / iw, maxH / ih)
            val layer = VectorLayer(
                kind = VectorLayerKind.IMAGE,
                name = "Photo Layer",
                centerX = doc.widthPx / 2f,
                centerY = doc.heightPx / 2f,
                width = iw * scale,
                height = ih * scale,
                imagePath = copied.localPath
            )
            commitDocument { d -> d.copy(layers = d.layers + layer) }
            _uiState.update { it.copy(selectedLayerId = layer.id, backgroundSelected = false, activeDockTab = null) }
        }
    }

    fun replaceBackgroundFromGallery(uri: Uri) {
        viewModelScope.launch {
            val copied = repository.assetStore.importUriToLocalStorage(uri, "photo") ?: run {
                showMessage("Could not load background photo")
                return@launch
            }
            commitDocument { d ->
                d.copy(
                    background = d.background.copy(
                        kind = PhotoBackgroundKind.IMAGE,
                        imagePath = copied.localPath,
                        transparentOnExport = false
                    )
                )
            }
            showMessage("Background photo updated")
        }
    }

    fun setBackgroundFill(fill: VectorFillConfig) {
        commitDocument { d ->
            d.copy(
                background = d.background.copy(
                    kind = PhotoBackgroundKind.COLOR,
                    fill = fill,
                    imagePath = null,
                    transparentOnExport = false
                )
            )
        }
    }

    fun setTransparentExport(enabled: Boolean) {
        commitDocument { d ->
            d.copy(background = d.background.copy(transparentOnExport = enabled))
        }
    }

    // ---- Styles (Palettes + 1-Tap Shuffle + Font Sets) ----
    fun applyPalette(palette: PhotoStylePalette, shuffle: Boolean = false) {
        val nextOffset = if (shuffle) (_uiState.value.shuffleOffset + 1) % palette.colors.size else 0
        val cols = palette.colors.indices.map { i -> palette.colors[(i + nextOffset) % palette.colors.size] }
        commitDocument { d ->
            val updatedLayers = d.layers.map { l ->
                when (l.kind) {
                    VectorLayerKind.TEXT -> {
                        val slotColor = when (l.textRole) {
                            PhotoTextRole.HEADING -> cols[1]
                            PhotoTextRole.SUBHEADING -> cols[2]
                            PhotoTextRole.BODY, PhotoTextRole.BOX -> cols[3]
                        }
                        l.copy(textFill = VectorFillConfig(PhotoFillType.SOLID, slotColor))
                    }
                    VectorLayerKind.SHAPE, VectorLayerKind.GRAPHIC -> {
                        l.copy(fill = VectorFillConfig(PhotoFillType.SOLID, cols[4]))
                    }
                    VectorLayerKind.LINE_CONNECTOR -> {
                        l.copy(fill = VectorFillConfig(PhotoFillType.SOLID, cols[2]))
                    }
                    else -> l
                }
            }
            d.copy(
                background = d.background.copy(
                    kind = if (d.background.kind == PhotoBackgroundKind.IMAGE && !shuffle) PhotoBackgroundKind.IMAGE else PhotoBackgroundKind.COLOR,
                    fill = VectorFillConfig(PhotoFillType.SOLID, cols[0]),
                    transparentOnExport = false
                ),
                layers = updatedLayers,
                activePaletteId = palette.id
            )
        }
        _uiState.update { it.copy(shuffleOffset = nextOffset) }
    }

    fun shuffleCurrentStyle() {
        val doc = _uiState.value.document
        val currentPalette = PhotoStyleCatalog.palettes.firstOrNull { it.id == doc.activePaletteId }
            ?: PhotoStyleCatalog.palettes.first()
        applyPalette(currentPalette, shuffle = true)
    }

    fun applyFontSet(fontSet: PhotoFontSet) {
        commitDocument { d ->
            val updated = d.layers.map { l ->
                if (l.kind == VectorLayerKind.TEXT) {
                    l.copy(fontId = PhotoStyleCatalog.fontForRole(fontSet, l.textRole))
                } else l
            }
            d.copy(layers = updated, activeFontSetId = fontSet.id)
        }
        showMessage("Applied ${fontSet.name}")
    }

    // ---- Layer Actions & Z-Order ----
    fun updateSelectedLayer(transform: (VectorLayer) -> VectorLayer) {
        val id = _uiState.value.selectedLayerId ?: return
        commitDocument { d ->
            d.copy(layers = d.layers.map { if (it.id == id) transform(it) else it })
        }
    }

    fun duplicateLayer(layerId: String) {
        val src = _uiState.value.document.layers.firstOrNull { it.id == layerId } ?: return
        val copy = src.copy(
            id = "lyr_${UUID.randomUUID().toString().take(8)}",
            name = "${src.name} Copy",
            centerX = src.centerX + 36f,
            centerY = src.centerY + 36f,
            startX = src.startX + 36f,
            startY = src.startY + 36f,
            endX = src.endX + 36f,
            endY = src.endY + 36f,
            controlX = src.controlX + 36f,
            controlY = src.controlY + 36f,
            freehandPoints = src.freehandPoints.map { VectorPoint(it.x + 36f, it.y + 36f) }
        )
        commitDocument { d -> d.copy(layers = d.layers + copy) }
        _uiState.update { it.copy(selectedLayerId = copy.id) }
    }

    fun deleteLayer(layerId: String) {
        commitDocument { d -> d.copy(layers = d.layers.filterNot { it.id == layerId }) }
        _uiState.update {
            it.copy(
                selectedLayerId = if (it.selectedLayerId == layerId) null else it.selectedLayerId,
                multiSelectedIds = it.multiSelectedIds - layerId
            )
        }
    }

    fun bringLayerForward(layerId: String) {
        commitDocument { d ->
            val list = d.layers.toMutableList()
            val idx = list.indexOfFirst { it.id == layerId }
            if (idx in 0 until list.lastIndex) {
                val item = list.removeAt(idx)
                list.add(idx + 1, item)
            }
            d.copy(layers = list)
        }
    }

    fun sendLayerBackward(layerId: String) {
        commitDocument { d ->
            val list = d.layers.toMutableList()
            val idx = list.indexOfFirst { it.id == layerId }
            if (idx > 0) {
                val item = list.removeAt(idx)
                list.add(idx - 1, item)
            }
            d.copy(layers = list)
        }
    }

    /**
     * Drag-to-reorder from Layers sheet (indices in top-to-bottom visual list).
     */
    fun reorderLayerTopDown(fromTopIndex: Int, toTopIndex: Int) {
        commitDocument { d ->
            val topDown = d.layers.reversed().toMutableList()
            if (fromTopIndex !in topDown.indices || toTopIndex !in topDown.indices) return@commitDocument d
            val item = topDown.removeAt(fromTopIndex)
            topDown.add(toTopIndex, item)
            d.copy(layers = topDown.reversed())
        }
    }

    fun toggleLayerVisibility(layerId: String) {
        commitDocument { d ->
            d.copy(layers = d.layers.map { if (it.id == layerId) it.copy(visible = !it.visible) else it })
        }
    }

    fun toggleLayerLock(layerId: String) {
        commitDocument { d ->
            d.copy(layers = d.layers.map { if (it.id == layerId) it.copy(locked = !it.locked) else it })
        }
    }

    fun toggleMultiSelectLayer(layerId: String) {
        _uiState.update { st ->
            val next = if (layerId in st.multiSelectedIds) st.multiSelectedIds - layerId else st.multiSelectedIds + layerId
            st.copy(multiSelectedIds = next)
        }
    }

    fun clearMultiSelection() {
        _uiState.update { it.copy(multiSelectedIds = emptySet()) }
    }

    fun deleteMultiSelectedLayers() {
        val ids = _uiState.value.multiSelectedIds
        if (ids.isEmpty()) return
        commitDocument { d -> d.copy(layers = d.layers.filterNot { it.id in ids }) }
        _uiState.update {
            it.copy(
                multiSelectedIds = emptySet(),
                selectedLayerId = it.selectedLayerId?.takeIf { sid -> sid !in ids }
            )
        }
    }

    fun hideShowMultiSelectedLayers() {
        val ids = _uiState.value.multiSelectedIds
        if (ids.isEmpty()) return
        val anyVisible = _uiState.value.document.layers.any { it.id in ids && it.visible }
        commitDocument { d ->
            d.copy(layers = d.layers.map { if (it.id in ids) it.copy(visible = !anyVisible) else it })
        }
    }

    // ---- Reuse Existing Remove BG (Auto + Manual Cutout) ----
    fun openCutoutForSelectedLayer() {
        val layer = _uiState.value.selectedLayer ?: return
        val path = layer.imagePath ?: return
        viewModelScope.launch {
            val rawBitmap = withContext(Dispatchers.IO) {
                PhotoVectorRenderer.loadDecodedBitmap(path, maxEdgePx = 1024)
            } ?: run {
                showMessage("Could not read image for cutout")
                return@launch
            }
            _uiState.update {
                it.copy(
                    cutoutWorkState = CutoutWorkState(
                        clipId = layer.id,
                        sourceBitmap = rawBitmap,
                        confidenceData = null,
                        previewMaskBitmap = null,
                        isProcessing = true
                    )
                )
            }
            val confidence = segmentationEngine.computeConfidenceMask(rawBitmap)
            val mask = segmentationEngine.buildMaskBitmap(confidence, 0.50f, 4f)
            _uiState.update { st ->
                val cur = st.cutoutWorkState ?: return@update st
                st.copy(
                    cutoutWorkState = cur.copy(
                        confidenceData = confidence,
                        previewMaskBitmap = mask,
                        isProcessing = false
                    )
                )
            }
        }
    }

    fun updateAutoCutoutParams(threshold: Float, featherPx: Float) {
        val cur = _uiState.value.cutoutWorkState ?: return
        val conf = cur.confidenceData ?: return
        viewModelScope.launch {
            val updated = segmentationEngine.buildMaskBitmap(conf, threshold, featherPx)
            _uiState.update { st ->
                st.copy(
                    cutoutWorkState = st.cutoutWorkState?.copy(
                        threshold = threshold,
                        featherPx = featherPx,
                        previewMaskBitmap = updated
                    )
                )
            }
        }
    }

    fun applyCutoutMask(maskBitmap: Bitmap, isManual: Boolean) {
        val cur = _uiState.value.cutoutWorkState ?: return
        viewModelScope.launch {
            val cutoutPath = withContext(Dispatchers.IO) {
                val masked = segmentationEngine.applyMaskToBitmap(cur.sourceBitmap, maskBitmap)
                val dir = File(getApplication<Application>().filesDir, "photo_cutouts").apply { mkdirs() }
                val file = File(dir, "${cur.clipId}_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { out ->
                    masked.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                masked.recycle()
                PhotoVectorRenderer.evictPath(file.absolutePath)
                file.absolutePath
            }
            commitDocument { d ->
                d.copy(layers = d.layers.map {
                    if (it.id == cur.clipId) it.copy(cutoutImagePath = cutoutPath, cutoutEnabled = true) else it
                })
            }
            _uiState.update { it.copy(cutoutWorkState = null) }
            showMessage(if (isManual) "Manual cutout applied" else "Background removed")
        }
    }

    fun disableCutoutForSelectedLayer() {
        val layerId = _uiState.value.cutoutWorkState?.clipId ?: _uiState.value.selectedLayerId ?: return
        commitDocument { d ->
            d.copy(layers = d.layers.map { if (it.id == layerId) it.copy(cutoutEnabled = false) else it })
        }
        _uiState.update { it.copy(cutoutWorkState = null) }
        showMessage("Restored original photo")
    }

    fun dismissCutout() {
        _uiState.update { it.copy(cutoutWorkState = null) }
    }

    // ---- Export PNG / JPG ----
    fun exportDesign(format: PhotoExportFormat, transparentBg: Boolean) {
        val state = _uiState.value
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val res = PhotoVectorRenderer.exportToGallery(
                context = getApplication(),
                title = state.title,
                doc = state.document,
                format = format,
                transparentBg = transparentBg
            )
            _uiState.update {
                it.copy(
                    isExporting = false,
                    isExportSheetOpen = false,
                    snackbarMessage = res.getOrElse { err -> err.message ?: "Export failed" }
                )
            }
        }
    }

    fun collectDesignColors(): List<Long> {
        val doc = _uiState.value.document
        return buildList {
            if (doc.background.kind == PhotoBackgroundKind.COLOR) {
                add(doc.background.fill.solidColorArgb)
                addAll(doc.background.fill.gradientStopsArgb)
            }
            doc.layers.forEach { l ->
                when (l.kind) {
                    VectorLayerKind.TEXT -> {
                        add(l.textFill.solidColorArgb)
                        if (l.textFill.type != PhotoFillType.SOLID) addAll(l.textFill.gradientStopsArgb)
                    }
                    VectorLayerKind.SHAPE, VectorLayerKind.GRAPHIC, VectorLayerKind.LINE_CONNECTOR, VectorLayerKind.FREEHAND -> {
                        add(l.fill.solidColorArgb)
                        if (l.fill.type != PhotoFillType.SOLID) addAll(l.fill.gradientStopsArgb)
                    }
                    else -> Unit
                }
            }
        }.distinct().take(12)
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun closestAspectPreset(w: Int, h: Int): AspectRatioPreset {
        val r = w.toFloat() / h.toFloat().coerceAtLeast(1f)
        return listOf(
            AspectRatioPreset.RATIO_9_16,
            AspectRatioPreset.RATIO_4_5,
            AspectRatioPreset.RATIO_1_1,
            AspectRatioPreset.RATIO_4_3,
            AspectRatioPreset.RATIO_16_9
        ).minByOrNull { abs(it.ratio - r) } ?: AspectRatioPreset.RATIO_1_1
    }

    private fun isDarkColor(argb: Long): Boolean {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return (0.299f * r + 0.587f * g + 0.114f * b) < 0.45f
    }
}
