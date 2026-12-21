package com.example.ui.zuvio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.GeneratedAssetItem
import com.example.model.ProjectFilter
import com.example.model.ProjectStatus
import com.example.model.ProjectsSubTab
import com.example.model.SpaceElementConfig
import com.example.model.SpaceLibraryItem
import com.example.model.SpaceMatteMode
import com.example.model.SpaceShapeKind
import com.example.model.VideoProject
import com.example.ui.theme.LocalZuvioColors
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun ZuvioProjectsTab(
    initialSubTab: ProjectsSubTab,
    projects: List<VideoProject>,
    selectedFilter: ProjectFilter,
    generatedAssets: List<GeneratedAssetItem>,
    spacesLibrary: List<SpaceLibraryItem>,
    onFilterSelected: (ProjectFilter) -> Unit,
    onCreateNewProject: (String?) -> Unit,
    onOpenNewVideoSheet: (() -> Unit)? = null,
    onOpenProject: (String) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onToggleProjectStatus: (String) -> Unit,
    onDuplicateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onAddGeneratedToTimeline: (GeneratedAssetItem) -> Unit,
    onDownloadGenerated: (GeneratedAssetItem) -> Unit,
    onAddSpaceToEditor: (SpaceLibraryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }
    var searchQuery by remember { mutableStateOf("") }
    var sortByNewest by remember { mutableStateOf(true) }
    var renameTarget by remember { mutableStateOf<VideoProject?>(null) }
    var showCreateNameDialog by remember { mutableStateOf(false) }

    val filteredLocalProjects = remember(projects, selectedFilter, searchQuery, sortByNewest) {
        val base = projects.filter { proj ->
            val filterMatch = when (selectedFilter) {
                ProjectFilter.ALL -> true
                ProjectFilter.VIDEO -> !proj.timeline.isPhotoProject
                ProjectFilter.PHOTO -> proj.timeline.isPhotoProject
                ProjectFilter.DRAFTS -> proj.status == ProjectStatus.DRAFT
                ProjectFilter.COMPLETED -> proj.status == ProjectStatus.COMPLETED
            }
            val queryMatch = searchQuery.isBlank() || proj.title.contains(searchQuery.trim(), ignoreCase = true)
            filterMatch && queryMatch
        }
        if (sortByNewest) base.sortedByDescending { it.lastOpenedAt } else base.sortedBy { it.title.lowercase() }
    }

    val bgState = com.example.model.LocalZuvioBackgroundState.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (bgState.isCustomActive) Color.Transparent else ZuvioObsidian)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header + 3-Tab Segmented Switcher (Local, Generated, Spaces)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Projects",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.ExtraBold
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ZuvioCharcoal,
                    border = BorderStroke(1.dp, ZuvioBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ProjectsSubTab.entries.forEach { tab ->
                            val selected = activeSubTab == tab
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { activeSubTab = tab }
                                    .testTag("projects_subtab_${tab.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) ZuvioCrimson else Color.Transparent
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = when (tab) {
                                            ProjectsSubTab.LOCAL -> "Local (${projects.size})"
                                            ProjectsSubTab.GENERATED -> "Generated (${generatedAssets.size})"
                                            ProjectsSubTab.SPACES -> "Spaces (${spacesLibrary.size})"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else ZuvioSilverMuted,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (activeSubTab) {
                ProjectsSubTab.LOCAL -> {
                    // Search + Sort + Filter Pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search local edits...", style = MaterialTheme.typography.bodySmall) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ZuvioSilverMuted, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZuvioCyan,
                                unfocusedBorderColor = ZuvioBorder,
                                focusedTextColor = ZuvioSilver,
                                unfocusedTextColor = ZuvioSilver
                            )
                        )
                        Surface(
                            modifier = Modifier
                                .height(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { sortByNewest = !sortByNewest },
                            shape = RoundedCornerShape(12.dp),
                            color = ZuvioCharcoal,
                            border = BorderStroke(1.dp, ZuvioBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Sort, contentDescription = "Sort", tint = ZuvioCyan, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (sortByNewest) "Recent" else "A–Z",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ZuvioSilver
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ProjectFilter.entries) { filter ->
                            val selected = selectedFilter == filter
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onFilterSelected(filter) }
                                    .testTag("projects_filter_${filter.name.lowercase()}"),
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) ZuvioCyan.copy(alpha = 0.2f) else ZuvioCharcoal,
                                border = BorderStroke(1.dp, if (selected) ZuvioCyan else ZuvioBorder)
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) ZuvioCyan else ZuvioSilverMuted,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (filteredLocalProjects.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = ZuvioSilverMuted, modifier = Modifier.size(36.dp))
                                Text("No local projects here", style = MaterialTheme.typography.titleSmall, color = ZuvioSilver)
                                Text(
                                    "Tap + Create to start a video or photo project stored 100% locally on your device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuvioSilverMuted
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredLocalProjects, key = { it.id }) { proj ->
                                LocalProjectRowCard(
                                    project = proj,
                                    onOpen = { onOpenProject(proj.id) },
                                    onRename = { renameTarget = proj },
                                    onToggleStatus = { onToggleProjectStatus(proj.id) },
                                    onDuplicate = { onDuplicateProject(proj.id) },
                                    onDelete = { onDeleteProject(proj.id) }
                                )
                            }
                        }
                    }
                }

                ProjectsSubTab.GENERATED -> {
                    if (generatedAssets.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("No AI assets generated yet", style = MaterialTheme.typography.titleSmall, color = ZuvioSilver)
                                Text(
                                    "Images, TTS voiceovers, scripts, and AI clips created in AI Lab or inside the editor appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuvioSilverMuted
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(generatedAssets, key = { it.id }) { asset ->
                                GeneratedAssetCard(
                                    asset = asset,
                                    highlighted = false,
                                    onAddToTimeline = { onAddGeneratedToTimeline(asset) },
                                    onDownload = { onDownloadGenerated(asset) }
                                )
                            }
                        }
                    }
                }

                ProjectsSubTab.SPACES -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = "Green-Screen (#00FF00) & Black/White Matte Overlay Shapes — freely resizable & rotatable on the canvas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZuvioSilverMuted
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            items(spacesLibrary, key = { it.id }) { space ->
                                SpaceLibraryCard(
                                    item = space,
                                    onClick = { onAddSpaceToEditor(space) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating "+ Create" Button on Local tab
        if (activeSubTab == ProjectsSubTab.LOCAL) {
            ExtendedFloatingActionButton(
                onClick = {
                    val launcher = onOpenNewVideoSheet
                    if (launcher != null) launcher() else onCreateNewProject(null)
                },
                containerColor = ZuvioCrimson,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("projects_create_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create project")
                Spacer(Modifier.width(6.dp))
                Text("Create", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showCreateNameDialog) {
        NameProjectDialog(
            confirmLabel = "Create",
            onConfirm = { enteredName ->
                showCreateNameDialog = false
                onCreateNewProject(enteredName.takeIf { it.isNotBlank() })
            },
            onDismiss = { showCreateNameDialog = false }
        )
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = ZuvioCharcoal,
            title = { Text("Rename Project", color = ZuvioSilver) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZuvioCrimson,
                        unfocusedBorderColor = ZuvioBorder,
                        focusedTextColor = ZuvioSilver,
                        unfocusedTextColor = ZuvioSilver
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameProject(target.id, text)
                    renameTarget = null
                }) {
                    Text("Save", color = ZuvioCrimsonBright, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = ZuvioSilverMuted)
                }
            }
        )
    }
}

@Composable
private fun LocalProjectRowCard(
    project: VideoProject,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onToggleStatus: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isCompleted = project.status == ProjectStatus.COMPLETED

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("project_row_${project.id}"),
        shape = RoundedCornerShape(16.dp),
        color = ZuvioCharcoal,
        border = BorderStroke(1.dp, ZuvioBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProjectCoverThumbnail(
                thumbnailPath = project.thumbnailPath,
                fallbackLabel = if (project.timeline.isPhotoProject) "IMG" else project.aspectRatio.label,
                isPhotoProject = project.timeline.isPhotoProject,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .size(56.dp)
                    .border(1.dp, ZuvioBorder, RoundedCornerShape(12.dp))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val palette = LocalZuvioColors.current
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isCompleted) palette.statusCompletedBg else palette.statusDraftBg
                    ) {
                        Text(
                            text = project.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCompleted) palette.statusCompletedFg else palette.statusDraftFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${formatDurationBrief(project.durationMs)} • ${formatRelativeTime(project.lastOpenedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuvioSilverMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Project options", tint = ZuvioSilverMuted)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = ZuvioElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename", color = ZuvioSilver) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = ZuvioSilverMuted) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isCompleted) "Mark Draft" else "Mark Completed", color = ZuvioSilver) },
                        leadingIcon = { Icon(Icons.Rounded.CheckCircle, null, tint = ZuvioCyan) },
                        onClick = { menuExpanded = false; onToggleStatus() }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate", color = ZuvioSilver) },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = ZuvioSilverMuted) },
                        onClick = { menuExpanded = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = ZuvioCrimsonBright) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = ZuvioCrimsonBright) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
fun SpaceLibraryCard(
    item: SpaceLibraryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("space_card_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        color = ZuvioCharcoal,
        border = BorderStroke(1.dp, ZuvioBorder)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1A1B24)),
                contentAlignment = Alignment.Center
            ) {
                SpaceShapeThumbnailCanvas(
                    config = item.config,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                )
            }
            Column {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = ZuvioSilver,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val greenLabelColor = if (LocalZuvioColors.current.isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
                Text(
                    text = item.sourceExtensionName ?: item.config.matteMode.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.config.matteMode == SpaceMatteMode.GREEN_SCREEN) greenLabelColor else ZuvioCyan
                )
            }
        }
    }
}

@Composable
fun SpaceShapeThumbnailCanvas(
    config: SpaceElementConfig,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        // Subtle checkerboard grid backdrop
        val step = 12.dp.toPx()
        val cols = (size.width / step).toInt() + 1
        val rows = (size.height / step).toInt() + 1
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if ((r + c) % 2 == 0) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.05f),
                        topLeft = Offset(c * step, r * step),
                        size = Size(step, step)
                    )
                }
            }
        }

        val w = (size.width * config.widthScale.coerceIn(0.35f, 0.92f))
        val h = (size.height * config.heightScale.coerceIn(0.35f, 0.92f))
        val left = (size.width - w) * 0.5f
        val top = (size.height - h) * 0.5f
        val right = left + w
        val bottom = top + h
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val fill = Color(config.matteMode.fillArgb)
        val stroke = Color(config.borderColorArgb)

        when (config.shapeKind) {
            SpaceShapeKind.RECTANGLE, SpaceShapeKind.SQUARE, SpaceShapeKind.FILM_STRIP -> {
                val r = min(w, h) * config.cornerRadiusFraction.coerceIn(0f, 0.35f)
                drawRoundRect(color = fill, topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(r, r))
                if (config.borderWidthPx > 0.5f) {
                    drawRoundRect(color = stroke, topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(r, r), style = Stroke(width = 2.dp.toPx()))
                }
            }
            SpaceShapeKind.CIRCLE -> {
                drawOval(color = fill, topLeft = Offset(left, top), size = Size(w, h))
            }
            SpaceShapeKind.TRIANGLE -> {
                val p = Path().apply {
                    moveTo(cx, top); lineTo(right, bottom); lineTo(left, bottom); close()
                }
                drawPath(p, color = fill)
            }
            SpaceShapeKind.DIAMOND -> {
                val p = Path().apply {
                    moveTo(cx, top); lineTo(right, cy); lineTo(cx, bottom); lineTo(left, cy); close()
                }
                drawPath(p, color = fill)
            }
            SpaceShapeKind.HEXAGON -> {
                val p = Path()
                for (i in 0 until 6) {
                    val rad = Math.toRadians(60.0 * i - 30.0)
                    val px = cx + (w * 0.5f * cos(rad)).toFloat()
                    val py = cy + (h * 0.5f * sin(rad)).toFloat()
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                p.close()
                drawPath(p, color = fill)
            }
            SpaceShapeKind.ARCH -> {
                val p = Path().apply {
                    moveTo(left, bottom)
                    lineTo(left, cy)
                    cubicTo(left, top, right, top, right, cy)
                    lineTo(right, bottom)
                    close()
                }
                drawPath(p, color = fill)
            }
            SpaceShapeKind.SPLIT_HORIZONTAL -> {
                val gap = h * 0.1f
                val hh = (h - gap) * 0.5f
                drawRoundRect(fill, Offset(left, top), Size(w, hh), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                drawRoundRect(fill, Offset(left, top + hh + gap), Size(w, hh), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
            }
            SpaceShapeKind.SPLIT_VERTICAL -> {
                val gap = w * 0.1f
                val ww = (w - gap) * 0.5f
                drawRoundRect(fill, Offset(left, top), Size(ww, h), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                drawRoundRect(fill, Offset(left + ww + gap, top), Size(ww, h), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
            }
        }
    }
}
