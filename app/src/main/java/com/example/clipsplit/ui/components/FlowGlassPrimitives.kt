package com.example.clipsplit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.clipsplit.ui.theme.FlowGlassBorder
import com.example.clipsplit.ui.theme.FlowGlassBorderStrong
import com.example.clipsplit.ui.theme.FlowBlack
import com.example.clipsplit.ui.theme.FlowGlassFill
import com.example.clipsplit.ui.theme.FlowGlassFillStrong
import com.example.clipsplit.ui.theme.FlowTextSecondary
import com.example.clipsplit.ui.theme.FlowWhite

/**
 * Circular dark frosted-glass icon button.
 */
@Composable
fun FlowGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isActive: Boolean = false,
    size: Dp = 48.dp,
    iconSize: Dp = 20.dp
) {
    val safeSize = if (size < 48.dp) 48.dp else size
    val containerColor = when {
        isActive -> FlowWhite.copy(alpha = 0.16f)
        else -> FlowGlassFill
    }
    val borderColor = when {
        !enabled -> FlowGlassBorder.copy(alpha = 0.08f)
        isActive -> FlowGlassBorderStrong
        else -> FlowGlassBorder
    }
    val iconTint = when {
        !enabled -> FlowTextSecondary.copy(alpha = 0.38f)
        else -> FlowWhite
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(safeSize),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Pill-shaped frosted-glass primary/secondary button.
 */
@Composable
fun FlowGlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    minHeight: Dp = 48.dp
) {
    val bgColor = if (emphasized) FlowWhite else FlowGlassFillStrong
    val contentColor = if (emphasized) FlowBlack else FlowWhite
    val borderColor = if (emphasized) Color.Transparent else FlowGlassBorder

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = minHeight.coerceAtLeast(48.dp)),
        shape = CircleShape,
        color = if (enabled) bgColor else FlowGlassFill.copy(alpha = 0.4f),
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) contentColor else FlowTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) contentColor else FlowTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tiny frosted-glass floating overlay chip (Facecam, Pin Cam, Main video, Zoom).
 */
@Composable
fun FlowFloatingOverlayChip(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    accentBorder: Color = FlowGlassBorder
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = FlowWhite,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = FlowWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = CircleShape,
            color = FlowGlassFillStrong,
            border = BorderStroke(1.dp, accentBorder)
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = CircleShape,
            color = FlowGlassFillStrong,
            border = BorderStroke(1.dp, accentBorder)
        ) {
            content()
        }
    }
}
