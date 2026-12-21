package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared Resource Boy category links and crisp Lucide-style **3 small cubes + `+`** icon
 * reused across Effects, Text Styles, Elements, Backgrounds, and Profile → Resources / Templates.
 */
object ResourceBoyCatalog {

    const val HOME_URL = "https://resourceboy.com"

    data class ResourceCategory(
        val id: String,
        val label: String,
        val subtitle: String,
        val url: String,
        val accentHex: Long
    )

    val categories: List<ResourceCategory> = listOf(
        ResourceCategory(
            id = "text_effects",
            label = "Text Effects",
            subtitle = "3D, chrome, retro & comic headline styles",
            url = "https://resourceboy.com/text-effects/",
            accentHex = 0xFFF59E0BL
        ),
        ResourceCategory(
            id = "textures",
            label = "Textures",
            subtitle = "Paper grain, grit, film & grunge overlays",
            url = "https://resourceboy.com/textures/",
            accentHex = 0xFFD97706L
        ),
        ResourceCategory(
            id = "gradients",
            label = "Gradients",
            subtitle = "Smooth mesh, neon & holographic palettes",
            url = "https://resourceboy.com/gradients/",
            accentHex = 0xFF8B5CF6L
        ),
        ResourceCategory(
            id = "mockups",
            label = "Mockups",
            subtitle = "Phone screens, posters & editorial frames",
            url = "https://resourceboy.com/mockups/",
            accentHex = 0xFF06B6D4L
        ),
        ResourceCategory(
            id = "brushes",
            label = "Brushes",
            subtitle = "Ink, splatter, smoke & calligraphy strokes",
            url = "https://resourceboy.com/brushes/",
            accentHex = 0xFFEC4899L
        ),
        ResourceCategory(
            id = "flyers",
            label = "Flyers",
            subtitle = "Event posters, club drops & bold templates",
            url = "https://resourceboy.com/flyers/",
            accentHex = 0xFFF43F5EL
        ),
        ResourceCategory(
            id = "patterns",
            label = "Patterns",
            subtitle = "Halftones, geometric tiles & seamless prints",
            url = "https://resourceboy.com/patterns/",
            accentHex = 0xFF10B981L
        )
    )

    /**
     * Crisp 24dp Lucide-style **3 small cubes + `+`** (`Blocks` / `Plus`) vector icon.
     */
    val BlocksPlusIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "BlocksPlus",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            val stroke = SolidColor(Color.Black)
            fun addCube(x: Float, y: Float, s: Float) {
                path(
                    stroke = stroke,
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                ) {
                    moveTo(x + 1.2f, y)
                    lineTo(x + s - 1.2f, y)
                    lineTo(x + s, y + 1.2f)
                    lineTo(x + s, y + s - 1.2f)
                    lineTo(x + s - 1.2f, y + s)
                    lineTo(x + 1.2f, y + s)
                    lineTo(x, y + s - 1.2f)
                    lineTo(x, y + 1.2f)
                    close()
                }
            }
            // 3 small cubes (top-left, bottom-left, bottom-right)
            addCube(3f, 3f, 7f)
            addCube(3f, 14f, 7f)
            addCube(14f, 14f, 7f)
            // Plus sign in top-right quadrant
            path(
                stroke = stroke,
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(17.5f, 3.2f)
                lineTo(17.5f, 9.8f)
                moveTo(14.2f, 6.5f)
                lineTo(20.8f, 6.5f)
            }
        }.build()
    }

    /**
     * Soft rounded exclamation icon (`AlertCircle`-style) for upcoming features.
     */
    val AlertCircleIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "LucideAlertCircle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            val stroke = SolidColor(Color.Black)
            path(
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(22f, 12f)
                arcTo(10f, 10f, 0f, true, true, 2f, 12f)
                arcTo(10f, 10f, 0f, true, true, 22f, 12f)
                close()
            }
            path(
                stroke = stroke,
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 8f)
                lineTo(12f, 12.6f)
            }
            path(
                fill = stroke,
                stroke = stroke,
                strokeLineWidth = 0.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12.8f, 16.2f)
                arcTo(0.8f, 0.8f, 0f, true, true, 11.2f, 16.2f)
                arcTo(0.8f, 0.8f, 0f, true, true, 12.8f, 16.2f)
                close()
            }
        }.build()
    }

    fun openExternalUrl(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Could not open browser. Visit $url", Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * Compact **"More"** tile featuring the **3-small-cubes + `+`** icon.
 * Tapping opens [ResourceBoyQuickSheet] pointing users to free packs on resourceboy.com.
 */
@Composable
fun ResourceBoyMoreTile(
    testTag: String = "resource_boy_more_tile",
    compactChip: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showSheet by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val accent = Color(0xFF0EA5E9)

    if (compactChip) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clickable { showSheet = true }
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = ResourceBoyCatalog.BlocksPlusIcon,
                    contentDescription = "More free assets on Resource Boy",
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "More",
                    color = accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = cs.surfaceVariant.copy(alpha = 0.8f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            modifier = modifier
                .width(74.dp)
                .minimumInteractiveComponentSize()
                .clickable { showSheet = true }
                .testTag(testTag)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ResourceBoyCatalog.BlocksPlusIcon,
                        contentDescription = "More free assets on Resource Boy",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "More",
                    color = cs.onSurface,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showSheet) {
        ResourceBoyQuickSheet(onDismiss = { showSheet = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ResourceBoyQuickSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val accent = Color(0xFF0EA5E9)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surface,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ResourceBoyCatalog.BlocksPlusIcon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "More Free Assets • Resource Boy",
                        color = cs.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Download packs & import directly from your gallery",
                        color = cs.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ResourceBoyCatalog.categories.forEach { cat ->
                    val catColor = Color(cat.accentHex)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = catColor.copy(alpha = 0.13f),
                        border = BorderStroke(1.dp, catColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                ResourceBoyCatalog.openExternalUrl(context, cat.url)
                                onDismiss()
                            }
                            .testTag("resource_boy_chip_${cat.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = cat.label,
                                color = cs.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open ${cat.label} on Resource Boy",
                                tint = catColor,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = {
                    ResourceBoyCatalog.openExternalUrl(context, ResourceBoyCatalog.HOME_URL)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(vertical = 13.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resource_boy_open_home_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "Open resourceboy.com",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
