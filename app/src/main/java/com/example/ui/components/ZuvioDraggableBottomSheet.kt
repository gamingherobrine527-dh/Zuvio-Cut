package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Three snap points for Zuvio Cut's reusable Canva-style draggable bottom sheet:
 * - [CLOSED] (`0%` height): Sheet dismissed smoothly
 * - [HALF] (`45%` height, default): Preview canvas visible with zero dim scrim
 * - [FULL] (`90%` height, expanded): Comfortable scrolling with subtle dim scrim behind sheet
 */
enum class DraggableSheetSnap(val fraction: Float) {
    CLOSED(0f),
    HALF(0.45f),
    FULL(0.90f)
}

private val SheetSpringSpec = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow
)

@Stable
class DraggableSheetState(
    initialSnap: DraggableSheetSnap = DraggableSheetSnap.HALF
) {
    internal val progress = Animatable(0f)

    var targetSnap by mutableStateOf(initialSnap)
        private set

    val currentFraction: Float
        get() = progress.value

    val isExpanded: Boolean
        get() = progress.value > 0.65f || targetSnap == DraggableSheetSnap.FULL

    suspend fun snapTo(snap: DraggableSheetSnap, onClosed: () -> Unit = {}) {
        targetSnap = snap
        progress.animateTo(
            targetValue = snap.fraction,
            animationSpec = SheetSpringSpec
        )
        if (snap == DraggableSheetSnap.CLOSED) {
            onClosed()
        }
    }

    suspend fun dragByFraction(deltaFraction: Float) {
        val next = (progress.value + deltaFraction).coerceIn(0f, 0.94f)
        progress.snapTo(next)
    }

    fun settleAfterDrag(
        scope: CoroutineScope,
        velocityYPxPerSec: Float,
        onClosed: () -> Unit
    ) {
        val fraction = progress.value
        val next = when {
            velocityYPxPerSec < -900f -> DraggableSheetSnap.FULL
            velocityYPxPerSec > 1050f -> if (fraction > 0.56f) DraggableSheetSnap.HALF else DraggableSheetSnap.CLOSED
            fraction >= 0.67f -> DraggableSheetSnap.FULL
            fraction <= 0.23f -> DraggableSheetSnap.CLOSED
            else -> DraggableSheetSnap.HALF
        }
        scope.launch { snapTo(next, onClosed) }
    }

    fun snapToAsync(scope: CoroutineScope, snap: DraggableSheetSnap, onClosed: () -> Unit = {}) {
        scope.launch { snapTo(snap, onClosed) }
    }

    fun collapseToHalfIfExpanded(scope: CoroutineScope) {
        if (isExpanded) {
            scope.launch { snapTo(DraggableSheetSnap.HALF) }
        }
    }

    fun toggleHalfFull(scope: CoroutineScope) {
        val next = if (isExpanded) DraggableSheetSnap.HALF else DraggableSheetSnap.FULL
        scope.launch { snapTo(next) }
    }

    fun dismiss(scope: CoroutineScope, onClosed: () -> Unit) {
        scope.launch { snapTo(DraggableSheetSnap.CLOSED, onClosed) }
    }
}

@Composable
fun rememberDraggableSheetState(
    initialSnap: DraggableSheetSnap = DraggableSheetSnap.HALF
): DraggableSheetState {
    return remember { DraggableSheetState(initialSnap) }
}

/**
 * Reusable Canva-style 3-snap Draggable Bottom Sheet for Zuvio Cut.
 *
 * - Default open height: ~45% (`HALF`) with **no dim scrim** so live previews remain true-color and unobstructed.
 * - Expanded height: ~90% (`FULL`) with a **subtle dim scrim** behind the sheet (tapping scrim collapses to `HALF`).
 * - Top Grabber Pill: **44dp wide × 5dp tall**, rounded-full muted gray inside a generous **32dp touch zone**.
 * - Zero scroll conflict: inner lists/grids scroll smoothly at both heights; pulling down at a list's top edge
 *   seamlessly hands off downward drag to collapse the sheet.
 */
@Composable
fun ZuvioDraggableBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: DraggableSheetState = rememberDraggableSheetState(),
    title: String? = null,
    subtitle: String? = null,
    titleAccent: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    headerLeading: (@Composable () -> Unit)? = null,
    headerActions: (@Composable RowScope.() -> Unit)? = null,
    showHeaderRow: Boolean = true,
    sheetTestTag: String = "draggable_bottom_sheet",
    grabberTestTag: String = "${sheetTestTag}_grabber",
    applyNavigationBarsPadding: Boolean = true,
    content: @Composable ColumnScope.(
        onCollapseIfExpanded: () -> Unit,
        isExpanded: Boolean,
        dismissSheet: () -> Unit
    ) -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    // Slide smoothly up to HALF (or configured initial snap) when mounted
    LaunchedEffect(sheetState) {
        sheetState.snapTo(sheetState.targetSnap)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxHeightDp = maxHeight
        val maxHeightPx = with(density) { maxHeightDp.toPx() }.coerceAtLeast(1f)
        val fraction = sheetState.currentFraction.coerceIn(0f, 0.94f)

        // Confirmed Decision #2: ZERO dim at Half-Screen (<= 0.45f), subtle dim only above Half-Screen -> Full-Screen
        val scrimAlpha = ((fraction - DraggableSheetSnap.HALF.fraction) /
            (DraggableSheetSnap.FULL.fraction - DraggableSheetSnap.HALF.fraction))
            .coerceIn(0f, 1f) * 0.42f

        if (scrimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            sheetState.snapToAsync(scope, DraggableSheetSnap.HALF)
                        }
                    )
                    .testTag("${sheetTestTag}_scrim")
            )
        }

        val currentSheetHeightDp = (maxHeightDp * fraction).coerceAtLeast(0.dp)
        if (currentSheetHeightDp > 0.dp) {
            // Cooperative nested scroll: inner lists scroll freely; downward pull at top collapses sheet cleanly
            val nestedScrollConnection = remember(sheetState, maxHeightPx, scope) {
                var lastYVelocity = 0f
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (source == NestedScrollSource.UserInput && available.y < 0f &&
                            sheetState.currentFraction < DraggableSheetSnap.HALF.fraction - 0.01f
                        ) {
                            // If user was pulling down past HALF and reverses up, grow sheet back first
                            val deltaFraction = -available.y / maxHeightPx
                            scope.launch { sheetState.dragByFraction(deltaFraction) }
                            return Offset(0f, available.y)
                        }
                        return Offset.Zero
                    }

                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        // Inner list already hit its top edge and user continues pulling down
                        if (source == NestedScrollSource.UserInput && available.y > 0f) {
                            val deltaFraction = -available.y / maxHeightPx
                            scope.launch { sheetState.dragByFraction(deltaFraction) }
                            return Offset(0f, available.y)
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        lastYVelocity = available.y
                        val cur = sheetState.currentFraction
                        val nearSnap = cur < 0.02f ||
                            kotlin.math.abs(cur - DraggableSheetSnap.HALF.fraction) < 0.015f ||
                            kotlin.math.abs(cur - DraggableSheetSnap.FULL.fraction) < 0.015f
                        if (!nearSnap) {
                            sheetState.settleAfterDrag(scope, lastYVelocity) { latestOnDismiss() }
                        }
                        return Velocity.Zero
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                color = containerColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(currentSheetHeightDp)
                    .nestedScroll(nestedScrollConnection)
                    .testTag(sheetTestTag)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (applyNavigationBarsPadding) Modifier.navigationBarsPadding() else Modifier)
                ) {
                    // Generous 32dp top drag/tap grabber zone with bold 44×5dp rounded pill
                    var lastDetentSnap by remember { mutableStateOf(sheetState.targetSnap) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .semantics {
                                contentDescription = if (sheetState.isExpanded) {
                                    "Collapse sheet to half screen"
                                } else {
                                    "Expand sheet to full screen"
                                }
                            }
                            .clickable(
                                role = Role.Button,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    sheetState.toggleHalfFull(scope)
                                }
                            )
                            .pointerInput(maxHeightPx) {
                                var accumVelocityPx = 0f
                                var lastDragTimeMs = 0L
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        accumVelocityPx = 0f
                                        lastDragTimeMs = System.currentTimeMillis()
                                        lastDetentSnap = sheetState.targetSnap
                                    },
                                    onDragEnd = {
                                        sheetState.settleAfterDrag(scope, accumVelocityPx) { latestOnDismiss() }
                                    },
                                    onDragCancel = {
                                        sheetState.settleAfterDrag(scope, 0f) { latestOnDismiss() }
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        val now = System.currentTimeMillis()
                                        val dtSec = ((now - lastDragTimeMs).coerceAtLeast(8L)) / 1000f
                                        lastDragTimeMs = now
                                        val instVel = dragAmount / dtSec
                                        accumVelocityPx = accumVelocityPx * 0.45f + instVel * 0.55f

                                        scope.launch {
                                            sheetState.dragByFraction(-dragAmount / maxHeightPx)
                                            val f = sheetState.currentFraction
                                            val detent = when {
                                                f >= 0.67f -> DraggableSheetSnap.FULL
                                                f <= 0.23f -> DraggableSheetSnap.CLOSED
                                                else -> DraggableSheetSnap.HALF
                                            }
                                            if (detent != lastDetentSnap) {
                                                lastDetentSnap = detent
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    }
                                )
                            }
                            .testTag(grabberTestTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
                        )
                    }

                    if (showHeaderRow && (title != null || headerLeading != null || headerActions != null)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (headerLeading != null) {
                                    headerLeading()
                                }
                                if (title != null) {
                                    Column {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = titleAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!subtitle.isNullOrBlank()) {
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (headerActions != null) {
                                    headerActions()
                                }
                                IconButton(
                                    onClick = { sheetState.dismiss(scope) { latestOnDismiss() } },
                                    modifier = Modifier.testTag("${sheetTestTag}_close")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close sheet",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    }

                    // Flexible content region expanding cleanly from HALF (45%) to FULL (90%)
                    val collapseCallback = remember(sheetState, scope) {
                        { sheetState.collapseToHalfIfExpanded(scope) }
                    }
                    val dismissCallback = remember(sheetState, scope) {
                        { sheetState.dismiss(scope) { latestOnDismiss() } }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        content(collapseCallback, sheetState.isExpanded, dismissCallback)
                    }
                }
            }
        }
    }
}
