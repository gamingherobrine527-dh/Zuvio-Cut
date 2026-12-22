package com.example.ui.editor.textdrawer

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CaptionTemplatePreset
import com.example.data.FontImportResult
import com.example.data.TextStudioLocalStore
import com.example.model.AnimatePlacementMode
import com.example.model.ClipAnimationConfig
import com.example.model.TextBackgroundMode
import com.example.model.TextFontPreset
import com.example.model.TextOverlayConfig
import com.example.ui.components.UnifiedTimingPanelDialog
import com.example.ui.zuvio.StockColorHexPickerDialog
import kotlinx.coroutines.launch

enum class TextDrawerMainTab(val label: String) {
    TEMPLATES("Templates"),
    FONTS("Fonts"),
    STYLES("Styles"),
    EFFECTS("Effects"),
    ANIMATIONS("Animations")
}

private const val SNAP_HALF = 0.45f
private const val SNAP_EXPANDED = 0.85f
private const val DISMISS_THRESHOLD = 0.25f

private enum class ColorWheelTarget {
    NONE,
    BRAND_ADD,
    TEXT,
    STROKE,
    GLOW,
    BACKGROUND,
    SHADOW
}

/**
 * CapCut-style Draggable Bottom Drawer for editing Text and Caption clips.
 * Fully synchronized with Light Mode (#FFFFFF / #F8FAFC / #0F172A / #E2E8F0)
 * and Dark Mode (#18181B / #27272A / #FFFFFF / #3F3F46).
 */
@Composable
fun DraggableTextEditDrawer(
    clipId: String,
    config: TextOverlayConfig,
    animationConfig: ClipAnimationConfig,
    templates: List<CaptionTemplatePreset>,
    onUpdateTextConfig: ((TextOverlayConfig) -> TextOverlayConfig) -> Unit,
    onApplyTemplate: (CaptionTemplatePreset) -> Unit,
    onUpdateAnimation: ((ClipAnimationConfig) -> ClipAnimationConfig) -> Unit,
    onDismiss: () -> Unit,
    initialTab: TextDrawerMainTab = TextDrawerMainTab.STYLES,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val palette = rememberTextDrawerPalette()
    val store = remember(context) { TextStudioLocalStore(context) }

    var customFonts by remember { mutableStateOf(store.loadCustomFonts()) }
    var brandColors by remember { mutableStateOf(store.loadBrandColors()) }
    var bookmarkedTemplateIds by remember { mutableStateOf(store.loadBookmarkedTemplateIds()) }

    var activeMainTab by remember { mutableStateOf(initialTab) }
    var activeStyleSubTab by remember { mutableStateOf(TextStyleSubTab.TEXT) }
    var draftText by remember(clipId) { mutableStateOf(config.text) }
    var isExpandedMultiline by remember { mutableStateOf(false) }
    var colorWheelTarget by remember { mutableStateOf(ColorWheelTarget.NONE) }
    var showTemplateTimingDialog by remember { mutableStateOf(false) }

    val heightFraction = remember { Animatable(SNAP_HALF) }

    LaunchedEffect(config.text) {
        if (config.text != draftText && draftText.isBlank()) {
            draftText = config.text
        }
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                when (val result = store.importFontFromUri(uri)) {
                    is FontImportResult.Success -> {
                        customFonts = store.loadCustomFonts()
                        onUpdateTextConfig {
                            it.copy(
                                customFontPath = result.record.localPath,
                                customFontName = result.record.displayName
                            )
                        }
                        Toast.makeText(
                            context,
                            "Imported font: ${result.record.displayName}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    is FontImportResult.Failure -> {
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    fun snapTo(target: Float) {
        scope.launch {
            isExpandedMultiline = target >= 0.72f
            heightFraction.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    BackHandler { onDismiss() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("draggable_text_edit_drawer_root")
    ) {
        val totalHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val drawerHeightDp = maxHeight * heightFraction.value.coerceIn(0.20f, 0.92f)

        // Subtle scrim behind sheet so preview stays visible & tappable to close
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (palette.isDark) 0.28f else 0.14f))
                .clickable(onClick = onDismiss)
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(drawerHeightDp)
                .shadow(16.dp, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .testTag("draggable_text_edit_drawer_sheet"),
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = palette.sheetBg,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // 1. Top Text-Editing Bar: Rounded Live Input + Expand (⤢) + Confirm (✓)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 8.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { next ->
                            draftText = next
                            onUpdateTextConfig { it.copy(text = next.ifBlank { " " }) }
                        },
                        placeholder = {
                            Text(
                                text = "Enter text or caption...",
                                color = palette.textMuted,
                                fontSize = 14.sp
                            )
                        },
                        singleLine = !isExpandedMultiline,
                        maxLines = if (isExpandedMultiline) 4 else 1,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedContainerColor = palette.surfaceBg,
                            unfocusedContainerColor = palette.surfaceBg,
                            cursorColor = palette.accent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("text_drawer_live_input")
                    )

                    IconButton(
                        onClick = {
                            val nextExpanded = !isExpandedMultiline
                            snapTo(if (nextExpanded) SNAP_EXPANDED else SNAP_HALF)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("text_drawer_expand_btn")
                    ) {
                        Icon(
                            imageVector = if (isExpandedMultiline) {
                                Icons.Rounded.CloseFullscreen
                            } else {
                                Icons.Rounded.OpenInFull
                            },
                            contentDescription = if (isExpandedMultiline) "Collapse editor" else "Expand editor",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Surface(
                        onClick = {
                            val trimmed = draftText.ifBlank { config.text }
                            onUpdateTextConfig { it.copy(text = trimmed) }
                            onDismiss()
                        },
                        shape = CircleShape,
                        color = palette.accent,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("text_drawer_confirm_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Apply and close",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // 2. Bold Top Drag Handle (44dp x 5dp) directly beneath the text input bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .pointerInput(totalHeightPx) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    val curr = heightFraction.value
                                    when {
                                        curr < DISMISS_THRESHOLD -> onDismiss()
                                        curr > 0.64f -> snapTo(SNAP_EXPANDED)
                                        else -> snapTo(SNAP_HALF)
                                    }
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val next = (heightFraction.value - dragAmount / totalHeightPx)
                                        .coerceIn(0.18f, 0.90f)
                                    scope.launch { heightFraction.snapTo(next) }
                                }
                            )
                        }
                        .testTag("text_drawer_drag_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.grabber)
                    )
                }

                // 3. Main Horizontal Tab Strip: Templates | Fonts | Styles | Effects | Animations
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextDrawerMainTab.entries.forEach { tab ->
                        val selected = activeMainTab == tab
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { activeMainTab = tab }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("text_drawer_tab_${tab.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = tab.label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.accent else palette.textMuted,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (selected) palette.accent else Color.Transparent)
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.border)
                Spacer(Modifier.height(8.dp))

                // 4. Tab Content Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (activeMainTab) {
                        TextDrawerMainTab.TEMPLATES -> {
                            TextTemplatesTab(
                                palette = palette,
                                templates = templates,
                                bookmarkedIds = bookmarkedTemplateIds,
                                activeTemplateId = config.templateId,
                                onToggleBookmark = { id ->
                                    bookmarkedTemplateIds = store.toggleBookmarkedTemplate(id)
                                },
                                onApplyTemplate = onApplyTemplate,
                                onResetDefault = {
                                    onUpdateTextConfig { prev ->
                                        prev.copy(
                                            templateId = null,
                                            fontPreset = TextFontPreset.BEBAS_NEUE,
                                            customFontPath = null,
                                            customFontName = null,
                                            textColorArgb = 0xFFFFFFFFL,
                                            textOpacity = 1f,
                                            strokeColorArgb = 0xFF0F172AL,
                                            strokeWidthPx = 6f,
                                            strokeOpacity = 1f,
                                            glowRadiusPx = 0f,
                                            glowColorArgb = 0x00000000L,
                                            backgroundColorArgb = 0x00000000L,
                                            bgMode = TextBackgroundMode.NONE,
                                            shadowEnabled = true,
                                            shadowOpacity = 0.68f,
                                            curveAmount = 0f
                                        )
                                    }
                                },
                                onJumpToStyleEditor = {
                                    activeMainTab = TextDrawerMainTab.STYLES
                                },
                                onOpenTimingPanel = {
                                    showTemplateTimingDialog = true
                                },
                                onUpdateTextConfig = onUpdateTextConfig
                            )
                        }

                        TextDrawerMainTab.FONTS -> {
                            TextFontsTab(
                                palette = palette,
                                config = config,
                                customFonts = customFonts,
                                onSelectPresetFont = { preset ->
                                    onUpdateTextConfig {
                                        it.copy(
                                            fontPreset = preset,
                                            customFontPath = null,
                                            customFontName = null
                                        )
                                    }
                                },
                                onSelectCustomFont = { rec ->
                                    onUpdateTextConfig {
                                        it.copy(
                                            customFontPath = rec.localPath,
                                            customFontName = rec.displayName
                                        )
                                    }
                                },
                                onDeleteCustomFont = { id ->
                                    val removed = customFonts.firstOrNull { it.id == id }
                                    customFonts = store.deleteCustomFont(id)
                                    if (removed != null && config.customFontPath == removed.localPath) {
                                        onUpdateTextConfig {
                                            it.copy(customFontPath = null, customFontName = null)
                                        }
                                    }
                                },
                                onLaunchImportFont = {
                                    fontPickerLauncher.launch(
                                        arrayOf(
                                            "font/*",
                                            "application/x-font-ttf",
                                            "application/x-font-otf",
                                            "application/octet-stream"
                                        )
                                    )
                                }
                            )
                        }

                        TextDrawerMainTab.STYLES -> {
                            TextStylesTab(
                                palette = palette,
                                config = config,
                                activeSubTab = activeStyleSubTab,
                                brandColors = brandColors,
                                onSelectSubTab = { activeStyleSubTab = it },
                                onUpdateConfig = onUpdateTextConfig,
                                onOpenColorWheelForSubTab = { sub ->
                                    colorWheelTarget = when (sub) {
                                        TextStyleSubTab.TEXT -> ColorWheelTarget.TEXT
                                        TextStyleSubTab.STROKE -> ColorWheelTarget.STROKE
                                        TextStyleSubTab.GLOW -> ColorWheelTarget.GLOW
                                        TextStyleSubTab.BACKGROUND -> ColorWheelTarget.BACKGROUND
                                        TextStyleSubTab.SHADOW -> ColorWheelTarget.SHADOW
                                        else -> ColorWheelTarget.TEXT
                                    }
                                },
                                onOpenAddBrandColor = { colorWheelTarget = ColorWheelTarget.BRAND_ADD },
                                onRemoveBrandColor = { argb ->
                                    brandColors = store.removeBrandColor(argb)
                                },
                                onRequestEyedropper = { sub ->
                                    Toast.makeText(
                                        context,
                                        "Opening precise color picker for ${sub.label}.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    colorWheelTarget = when (sub) {
                                        TextStyleSubTab.STROKE -> ColorWheelTarget.STROKE
                                        TextStyleSubTab.GLOW -> ColorWheelTarget.GLOW
                                        TextStyleSubTab.BACKGROUND -> ColorWheelTarget.BACKGROUND
                                        TextStyleSubTab.SHADOW -> ColorWheelTarget.SHADOW
                                        else -> ColorWheelTarget.TEXT
                                    }
                                }
                            )
                        }

                        TextDrawerMainTab.EFFECTS -> {
                            TextEffectsEmptyTab(palette = palette)
                        }

                        TextDrawerMainTab.ANIMATIONS -> {
                            TextAnimationsReuseTab(
                                palette = palette,
                                animationConfig = animationConfig,
                                onUpdateAnimation = onUpdateAnimation
                            )
                        }
                    }
                }
            }
        }
    }

    // Reuse existing Rainbow Color Wheel & Hex Picker Dialog for Styles & Brand Colors
    if (colorWheelTarget != ColorWheelTarget.NONE) {
        val seedColor = when (colorWheelTarget) {
            ColorWheelTarget.TEXT, ColorWheelTarget.BRAND_ADD -> config.textColorArgb
            ColorWheelTarget.STROKE -> if (config.strokeWidthPx > 0f) config.strokeColorArgb else 0xFF000000L
            ColorWheelTarget.GLOW -> if ((config.glowColorArgb ushr 24) > 0L) config.glowColorArgb else 0xFF22D3EEL
            ColorWheelTarget.BACKGROUND -> if ((config.backgroundColorArgb ushr 24) > 0L) config.backgroundColorArgb else 0xFF000000L
            ColorWheelTarget.SHADOW -> config.shadowColorArgb
            ColorWheelTarget.NONE -> 0xFFE11D48L
        }
        StockColorHexPickerDialog(
            initialColorArgb = seedColor,
            onConfirm = { pickedArgb, _, _, _, _ ->
                when (colorWheelTarget) {
                    ColorWheelTarget.BRAND_ADD -> {
                        brandColors = store.addBrandColor(pickedArgb)
                        onUpdateTextConfig { it.copy(textColorArgb = pickedArgb) }
                    }
                    ColorWheelTarget.TEXT -> onUpdateTextConfig { it.copy(textColorArgb = pickedArgb) }
                    ColorWheelTarget.STROKE -> onUpdateTextConfig {
                        it.copy(
                            strokeColorArgb = pickedArgb,
                            strokeWidthPx = if (it.strokeWidthPx < 1f) 6f else it.strokeWidthPx
                        )
                    }
                    ColorWheelTarget.GLOW -> onUpdateTextConfig {
                        it.copy(
                            glowColorArgb = pickedArgb,
                            glowRadiusPx = if (it.glowRadiusPx < 2f) 18f else it.glowRadiusPx
                        )
                    }
                    ColorWheelTarget.BACKGROUND -> onUpdateTextConfig {
                        it.copy(
                            backgroundColorArgb = pickedArgb,
                            bgMode = if (it.bgMode == TextBackgroundMode.NONE) TextBackgroundMode.ROUNDED_BOX else it.bgMode
                        )
                    }
                    ColorWheelTarget.SHADOW -> onUpdateTextConfig {
                        it.copy(shadowEnabled = true, shadowColorArgb = pickedArgb)
                    }
                    ColorWheelTarget.NONE -> Unit
                }
                colorWheelTarget = ColorWheelTarget.NONE
            },
            onDismiss = { colorWheelTarget = ColorWheelTarget.NONE }
        )
    }

    if (showTemplateTimingDialog) {
        val activePresetName = templates.firstOrNull { it.id == config.templateId }?.name
            ?: "Caption Timing"
        val currentDurMs = when (animationConfig.animateMode) {
            AnimatePlacementMode.ON_EXIT -> animationConfig.outDurationMs
            else -> animationConfig.inDurationMs
        }
        UnifiedTimingPanelDialog(
            title = activePresetName,
            subtitle = "Caption Timing & Direction",
            animateMode = animationConfig.animateMode,
            durationMs = currentDurMs,
            direction = animationConfig.direction,
            showDirection = true,
            onAnimateModeChange = { nextMode ->
                onUpdateAnimation { it.copy(animateMode = nextMode) }
            },
            onDurationChange = { nextMs ->
                onUpdateAnimation {
                    it.copy(
                        inDurationMs = nextMs,
                        outDurationMs = nextMs,
                        comboDurationMs = nextMs.coerceAtLeast(250L)
                    )
                }
            },
            onDirectionChange = { nextDir ->
                onUpdateAnimation { it.copy(direction = nextDir) }
            },
            onOpenStyleEditor = {
                showTemplateTimingDialog = false
                activeMainTab = TextDrawerMainTab.STYLES
            },
            onDismiss = { showTemplateTimingDialog = false }
        )
    }
}
