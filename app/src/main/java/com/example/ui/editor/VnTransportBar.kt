package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TrackType
import com.example.model.ProjectTimeline
import com.example.ui.icons.StudioIcons
import kotlin.math.abs

/**
 * Formats milliseconds into VN-style monospace tabular centiseconds timecode (`0:00.00`).
 */
fun formatVnTimecode(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    val centis = (safe % 1000L) / 10L
    return "%d:%02d.%02d".format(minutes, seconds, centis)
}

/**
 * Jumps strictly to the end/boundary of the current single clip on the Main Video Track
 * (video, photo, or solid matte), never skipping straight to the end of the whole video.
 */
fun findNextClipSeamMs(timeline: ProjectTimeline, playheadMs: Long): Long {
    val total = timeline.totalDurationMs.coerceAtLeast(0L)
    val mainClips = timeline.tracks
        .firstOrNull { it.type == TrackType.VIDEO }
        ?.clips
        ?.sortedBy { it.startMs }
        .orEmpty()
    if (mainClips.isEmpty()) return total

    // Collect distinct clip boundaries (both start and end seams) so gaps and clips both work
    val activeClip = mainClips.firstOrNull { playheadMs >= it.startMs - 50L && playheadMs < it.endMs - 50L }
    if (activeClip != null) {
        return activeClip.endMs.coerceIn(0L, total)
    }

    // If parked in a gap or at a seam, advance to the next clip's start (if gap) or end
    val nextClip = mainClips.firstOrNull { it.startMs > playheadMs + 50L }
    if (nextClip != null) {
        return if (abs(nextClip.startMs - playheadMs) > 200L) {
            nextClip.startMs.coerceIn(0L, total)
        } else {
            nextClip.endMs.coerceIn(0L, total)
        }
    }

    return mainClips.last().endMs.coerceIn(0L, total)
}

/**
 * Jumps to the start of the current clip on the Main Video Track, or to the previous clip's
 * start if the playhead is already within 0.15s (150ms) of the current clip's beginning.
 */
fun findPreviousClipSeamMs(timeline: ProjectTimeline, playheadMs: Long): Long {
    val mainClips = timeline.tracks
        .firstOrNull { it.type == TrackType.VIDEO }
        ?.clips
        ?.sortedBy { it.startMs }
        .orEmpty()
    if (mainClips.isEmpty()) return 0L

    val activeIndex = mainClips.indexOfLast { playheadMs >= it.startMs && playheadMs <= it.endMs + 40L }
    if (activeIndex >= 0) {
        val current = mainClips[activeIndex]
        val deltaFromStart = playheadMs - current.startMs
        return if (deltaFromStart > 150L) {
            current.startMs.coerceAtLeast(0L)
        } else if (activeIndex > 0) {
            mainClips[activeIndex - 1].startMs.coerceAtLeast(0L)
        } else {
            0L
        }
    }

    // Parked in a gap between clips: jump to the preceding clip's start
    val prev = mainClips.lastOrNull { it.startMs < playheadMs - 150L }
    return prev?.startMs?.coerceAtLeast(0L) ?: 0L
}

/**
 * Clean VN-style transport bar centered directly above the timeline and straight-line playhead:
 * - Left: Current / Total timecode (`0:00.00 / 4:33.06`) in tabular monospace numerals
 * - Center: `|◀` (Previous Seam), `▶`/`❚❚` (Play/Pause aligned straight above playhead), `▶|` (Next Seam)
 * - Right: Quick Settings/Sliders icon, Undo (`↩`), and Redo (`↪`)
 */
@Composable
fun VnTransportBar(
    timeline: ProjectTimeline,
    playheadMs: Long,
    isPlaying: Boolean,
    isDarkTheme: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isBeforeAfterEnabled: Boolean,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleBeforeAfter: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var settingsMenuOpen by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val fgColor = cs.onSurface
    val mutedColor = cs.onSurfaceVariant
    val timecodeStyle = remember {
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum"
        )
    }

    val totalMs = timeline.totalDurationMs.coerceAtLeast(0L)
    val barBg = if (isDarkTheme) Color(0xFF0E0E14) else cs.surface

    Surface(
        color = barBg,
        border = BorderStroke(0.5.dp, cs.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("vn_transport_bar")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
        ) {
            // LEFT: Tabular monospace current / total timecode
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatVnTimecode(playheadMs),
                    style = timecodeStyle,
                    color = fgColor,
                    maxLines = 1,
                    modifier = Modifier.testTag("preview_timecode")
                )
                Text(
                    text = " / ${formatVnTimecode(totalMs)}",
                    style = timecodeStyle,
                    color = mutedColor,
                    maxLines = 1
                )
            }

            // CENTER: |◀  ▶/❚❚  ▶| aligned directly above the straight vertical playhead line
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { onSeek(findPreviousClipSeamMs(timeline, playheadMs)) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("transport_prev_clip")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous clip start",
                        tint = fgColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("preview_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = fgColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    // Tiny downward hairline tick visually anchoring the centered Play icon to the playhead
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .width(2.dp)
                            .height(4.dp)
                            .background(if (isDarkTheme) Color.White else cs.onSurface)
                    )
                }

                IconButton(
                    onClick = { onSeek(findNextClipSeamMs(timeline, playheadMs)) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("transport_next_clip")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next clip seam",
                        tint = fgColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // RIGHT: Quick Settings/Sliders, Undo (↩), Redo (↪)
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Box {
                    IconButton(
                        onClick = { settingsMenuOpen = true },
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("transport_quick_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Preview quick settings",
                            tint = if (isBeforeAfterEnabled) cs.primary else fgColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = settingsMenuOpen,
                        onDismissRequest = { settingsMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Before / After Split") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Compare, contentDescription = null)
                            },
                            trailingIcon = if (isBeforeAfterEnabled) {
                                { Icon(Icons.Rounded.Check, contentDescription = "Active", tint = cs.primary) }
                            } else null,
                            onClick = {
                                settingsMenuOpen = false
                                onToggleBeforeAfter()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Fullscreen Preview") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Fullscreen, contentDescription = null)
                            },
                            onClick = {
                                settingsMenuOpen = false
                                onToggleFullscreen()
                            }
                        )
                    }
                }

                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("transport_undo_button")
                ) {
                    Icon(
                        imageVector = StudioIcons.Undo2,
                        contentDescription = "Undo",
                        tint = if (canUndo) fgColor else mutedColor.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("transport_redo_button")
                ) {
                    Icon(
                        imageVector = StudioIcons.Redo2,
                        contentDescription = "Redo",
                        tint = if (canRedo) fgColor else mutedColor.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
