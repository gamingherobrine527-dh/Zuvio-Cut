package com.example.ui.editor.textdrawer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CaptionTemplatePreset
import com.example.data.CustomFontRecord
import com.example.model.TextFontPreset
import com.example.model.TextOverlayConfig
import com.example.ui.components.PresetSelectionPurple
import com.example.ui.components.SelectedPresetEditOverlay
import com.example.ui.editor.RemoteCaptionPreviewGrid

private val TemplateFilterCategories = listOf(
    "Trending",
    "Bold",
    "Build",
    "Viral Reels",
    "Minimal",
    "Neon",
    "Cinematic",
    "Hinglish"
)

private fun CaptionTemplatePreset.matchesCategory(category: String): Boolean {
    if (category == "Trending") return true
    val cat = this.category.lowercase()
    val nm = this.name.lowercase()
    return when (category) {
        "Bold" -> cat.contains("bold") || nm.contains("bold") || nm.contains("pop") || nm.contains("punch")
        "Build" -> cat.contains("build") || cat.contains("collage") || nm.contains("cut") || nm.contains("retro")
        "Viral Reels" -> cat.contains("reel") || cat.contains("viral") || cat.contains("hormozi") || cat.contains("hot")
        "Minimal" -> cat.contains("minimal") || cat.contains("clean") || nm.contains("clean")
        "Neon" -> cat.contains("neon") || cat.contains("glow") || nm.contains("neon") || nm.contains("cyber")
        "Cinematic" -> cat.contains("cinema") || cat.contains("film") || cat.contains("editorial") || nm.contains("retro")
        "Hinglish" -> cat.contains("hinglish") || cat.contains("hindi") || nm.contains("hindi") || nm.contains("desi") || fontPreset.equals(TextFontPreset.NOTO_DEVANAGARI.name, ignoreCase = true)
        else -> true
    }
}

private fun parseTemplateColor(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)

private fun resolveTemplateFontPreset(raw: String): TextFontPreset =
    runCatching { TextFontPreset.valueOf(raw.trim().uppercase()) }
        .getOrDefault(TextFontPreset.BEBAS_NEUE)

@Composable
fun TextTemplatesTab(
    palette: TextDrawerPalette,
    templates: List<CaptionTemplatePreset>,
    bookmarkedIds: Set<String>,
    activeTemplateId: String?,
    onToggleBookmark: (String) -> Unit,
    onApplyTemplate: (CaptionTemplatePreset) -> Unit,
    onResetDefault: () -> Unit,
    onJumpToStyleEditor: () -> Unit,
    onOpenTimingPanel: (() -> Unit)? = null,
    onUpdateTextConfig: (((TextOverlayConfig) -> TextOverlayConfig) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showSavedOnly by remember { mutableStateOf(false) }
    var showCloudLibrary by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf("Trending") }
    var scrimTemplateId by remember { mutableStateOf(activeTemplateId) }

    val filtered = remember(templates, searchQuery, showSavedOnly, selectedCategory, bookmarkedIds) {
        templates.filter { preset ->
            val okSaved = !showSavedOnly || preset.id in bookmarkedIds
            val okQuery = searchQuery.isBlank() ||
                preset.name.contains(searchQuery.trim(), ignoreCase = true) ||
                preset.category.contains(searchQuery.trim(), ignoreCase = true)
            val okCat = searchQuery.isNotBlank() || showSavedOnly || preset.matchesCategory(selectedCategory)
            okSaved && okQuery && okCat
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Sub-header row: Search + Bookmark + Category Filter Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" },
                modifier = Modifier.testTag("templates_search_toggle")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search templates",
                    tint = if (searchOpen) palette.accent else palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { showSavedOnly = !showSavedOnly },
                modifier = Modifier.testTag("templates_saved_toggle")
            ) {
                Icon(
                    imageVector = if (showSavedOnly) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = "Saved templates",
                    tint = if (showSavedOnly) palette.accent else palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TemplateFilterCategories.forEach { cat ->
                    val selected = selectedCategory == cat && !showSavedOnly
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .clickable {
                                showSavedOnly = false
                                selectedCategory = cat
                            },
                        shape = RoundedCornerShape(17.dp),
                        color = if (selected) palette.accent else palette.surfaceBg,
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else palette.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search templates...", color = palette.textMuted, fontSize = 13.sp) },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textMuted)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    focusedContainerColor = palette.surfaceBg,
                    unfocusedContainerColor = palette.surfaceBg
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Source Toggle: Cloud Library (jsDelivr WebP) | Built-in
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { showCloudLibrary = true },
                shape = RoundedCornerShape(10.dp),
                color = if (showCloudLibrary) palette.accentSoft else palette.surfaceBg,
                border = BorderStroke(1.dp, if (showCloudLibrary) palette.accent else palette.border),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("text_drawer_source_cloud_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Cloud Library",
                        fontSize = 12.sp,
                        fontWeight = if (showCloudLibrary) FontWeight.Bold else FontWeight.Medium,
                        color = if (showCloudLibrary) palette.accent else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = { showCloudLibrary = false },
                shape = RoundedCornerShape(10.dp),
                color = if (!showCloudLibrary) palette.accentSoft else palette.surfaceBg,
                border = BorderStroke(1.dp, if (!showCloudLibrary) palette.accent else palette.border),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("text_drawer_source_builtin_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Built-in (${templates.size})",
                        fontSize = 12.sp,
                        fontWeight = if (!showCloudLibrary) FontWeight.Bold else FontWeight.Medium,
                        color = if (!showCloudLibrary) palette.accent else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        if (showCloudLibrary) {
            RemoteCaptionPreviewGrid(
                existingTemplates = templates,
                activeTemplateId = activeTemplateId,
                onApplyPreset = { preset ->
                    scrimTemplateId = preset.id
                    onApplyTemplate(preset)
                },
                onFontLoadedForSelection = { localPath, displayName, cardId ->
                    if (activeTemplateId == cardId || scrimTemplateId == cardId) {
                        onUpdateTextConfig?.invoke { prev ->
                            prev.copy(
                                customFontPath = localPath,
                                customFontName = displayName
                            )
                        }
                    }
                },
                onOpenEditPanel = {
                    if (onOpenTimingPanel != null) onOpenTimingPanel()
                    else onJumpToStyleEditor()
                },
                searchQuery = searchQuery,
                showSavedOnly = showSavedOnly,
                bookmarkedIds = bookmarkedIds,
                onToggleBookmark = onToggleBookmark,
                onResetDefault = {
                    scrimTemplateId = null
                    onResetDefault()
                },
                isDarkSurface = palette.isDark,
                fillAvailableHeight = true,
                modifier = Modifier.weight(1f)
            )
        } else {
        // Template Card Grid starting with "Default" reset card
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Default Reset Card
            item(key = "tpl_default_reset") {
                val selected = activeTemplateId == null && scrimTemplateId == null
                Surface(
                    onClick = {
                        scrimTemplateId = null
                        onResetDefault()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surfaceBg,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) palette.accent else palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .testTag("template_card_default")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Default style",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Default",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            items(filtered, key = { it.id }) { preset ->
                val isScrimActive = scrimTemplateId == preset.id
                val isBookmarked = preset.id in bookmarkedIds
                val previewBg = parseTemplateColor(preset.backgroundColorHex, Color(0xFF1F2937)).let {
                    if (it.alpha < 0.08f) Color(0xFF1F2937) else it
                }
                val previewTextColor = parseTemplateColor(preset.textColorHex, Color.White)
                val previewFont = remember(preset.fontPreset) {
                    fontFamilyForPreset(resolveTemplateFontPreset(preset.fontPreset))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(previewBg)
                        .border(
                            width = if (isScrimActive) 2.2.dp else 1.dp,
                            color = if (isScrimActive) PresetSelectionPurple else palette.border,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            scrimTemplateId = preset.id
                            onApplyTemplate(preset)
                        }
                        .testTag("template_card_${preset.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = preset.name.take(10).uppercase(),
                            fontFamily = previewFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = previewTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = preset.name,
                            fontSize = 9.sp,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Bookmark corner button
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable { onToggleBookmark(preset.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark template",
                            tint = if (isBookmarked) Color(0xFFFACC15) else Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }

                    // Unified translucent black scrim (rgba(0,0,0,0.45)) + Rise sliders-and-arrow edit icon
                    if (isScrimActive) {
                        SelectedPresetEditOverlay(
                            onEditClick = {
                                if (onOpenTimingPanel != null) onOpenTimingPanel()
                                else onJumpToStyleEditor()
                            },
                            testTag = "template_card_${preset.id}_edit_overlay",
                            contentDescription = "Customize template timing and style"
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
fun TextFontsTab(
    palette: TextDrawerPalette,
    config: TextOverlayConfig,
    customFonts: List<CustomFontRecord>,
    onSelectPresetFont: (TextFontPreset) -> Unit,
    onSelectCustomFont: (CustomFontRecord) -> Unit,
    onDeleteCustomFont: (String) -> Unit,
    onLaunchImportFont: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Trending") }
    var showImportInfoDialog by remember { mutableStateOf(false) }

    val filteredBundled = remember(searchQuery, selectedCategory) {
        BundledFontCatalog.filter { entry ->
            val okQuery = searchQuery.isBlank() || entry.displayName.contains(searchQuery.trim(), ignoreCase = true)
            val okCat = searchQuery.isNotBlank() || selectedCategory in entry.categories
            okQuery && okCat
        }
    }
    val filteredCustom = remember(customFonts, searchQuery) {
        customFonts.filter {
            searchQuery.isBlank() || it.displayName.contains(searchQuery.trim(), ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Sub-header row: Search + Rounded (!) Info Icon + Category Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" },
                modifier = Modifier.testTag("fonts_search_toggle")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search fonts",
                    tint = if (searchOpen) palette.accent else palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            // Rounded exclamation (!) info icon right beside Search
            IconButton(
                onClick = { showImportInfoDialog = true },
                modifier = Modifier.testTag("fonts_import_info_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Import custom fonts info",
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FontCategoryPills.forEach { cat ->
                    val selected = selectedCategory == cat
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .clickable { selectedCategory = cat },
                        shape = RoundedCornerShape(17.dp),
                        color = if (selected) palette.accent else palette.surfaceBg,
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else palette.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search fonts...", color = palette.textMuted, fontSize = 13.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    focusedContainerColor = palette.surfaceBg,
                    unfocusedContainerColor = palette.surfaceBg
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Fonts Grid (Custom Imported + Bundled Google Fonts)
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Quick import tile
            item(key = "font_import_tile") {
                Surface(
                    onClick = onLaunchImportFont,
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accentSoft,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .testTag("font_import_quick_tile")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = "Import font",
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Import Font",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                    }
                }
            }

            // User-imported custom fonts
            items(filteredCustom, key = { it.id }) { custom ->
                val selected = config.customFontPath == custom.localPath
                val ff = remember(custom.localPath) { fontFamilyFromCustomPath(custom.localPath) ?: FontFamily.SansSerif }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) palette.accentSoft else palette.surfaceBg)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) palette.accent else palette.border,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectCustomFont(custom) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Aa",
                            fontFamily = ff,
                            fontSize = 18.sp,
                            color = palette.textPrimary
                        )
                        Text(
                            text = custom.displayName,
                            fontSize = 10.sp,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable { onDeleteCustomFont(custom.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove font",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

            // Bundled Google & System fonts
            items(filteredBundled, key = { it.preset.name }) { entry ->
                val selected = config.customFontPath.isNullOrBlank() && config.fontPreset == entry.preset
                val ff = remember(entry.preset) { fontFamilyForPreset(entry.preset) }
                Surface(
                    onClick = { onSelectPresetFont(entry.preset) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) palette.accentSoft else palette.surfaceBg,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) palette.accent else palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .testTag("font_card_${entry.preset.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Aa",
                            fontFamily = ff,
                            fontSize = 19.sp,
                            color = if (selected) palette.accent else palette.textPrimary
                        )
                        Text(
                            text = entry.displayName,
                            fontSize = 10.sp,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // Requested (!) Info Dialog explaining custom .ttf / .otf / .woff / .woff2 import
    if (showImportInfoDialog) {
        AlertDialog(
            onDismissRequest = { showImportInfoDialog = false },
            containerColor = palette.sheetBg,
            title = {
                Text(
                    text = "Custom Font Import",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "You can also import and install your own custom font files (.ttf, .otf, .woff, .woff2) from your device storage into your Fonts library.",
                    color = palette.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showImportInfoDialog = false
                        onLaunchImportFont()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("fonts_import_dialog_btn")
                ) {
                    Spacer(Modifier.width(2.dp))
                    Text("Import Font File")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportInfoDialog = false }) {
                    Text("Close", color = palette.textPrimary)
                }
            }
        )
    }
}
