package com.example.ui.zuvio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Shared in-memory thumbnail cache keyed by absolute file path + lastModified timestamp,
 * ensuring instant scrolling on Home/Projects and immediate refresh when a custom cover is saved.
 */
object ProjectThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(48) {}

    fun getOrLoad(path: String, maxSide: Int = 320): Bitmap? {
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return null
        val key = "${path}_${file.lastModified()}_$maxSide"
        cache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / sample > maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(path, opts) }.getOrNull()?.also {
            cache.put(key, it)
        }
    }
}

@Composable
fun ProjectCoverThumbnail(
    thumbnailPath: String?,
    fallbackLabel: String,
    isPhotoProject: Boolean,
    shape: Shape = RoundedCornerShape(12.dp),
    modifier: Modifier = Modifier
) {
    val loadedBitmap by produceState<Bitmap?>(initialValue = null, key1 = thumbnailPath) {
        value = if (!thumbnailPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                ProjectThumbnailCache.getOrLoad(thumbnailPath)
            }
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(ZuvioElevated),
        contentAlignment = Alignment.Center
    ) {
        val bmp = loadedBitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Project cover thumbnail",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isPhotoProject) {
                    ZuvioCyan.copy(alpha = 0.16f)
                } else {
                    ZuvioCrimson.copy(alpha = 0.18f)
                }
            ) {
                Text(
                    text = fallbackLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPhotoProject) ZuvioCyan else ZuvioCrimsonBright,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun NameProjectDialog(
    title: String = "Name Your Project",
    subtitle: String = "Duplicate names are allowed — every project gets its own unique ID.",
    confirmLabel: String = "Continue",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZuvioCharcoal,
        title = {
            Text(
                text = title,
                color = ZuvioSilver,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuvioSilverMuted
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    placeholder = {
                        Text(
                            text = "Enter project name...",
                            color = ZuvioSilverMuted
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onConfirm(nameInput.trim()) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("name_project_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZuvioCyan,
                        unfocusedBorderColor = ZuvioBorder,
                        focusedTextColor = ZuvioSilver,
                        unfocusedTextColor = ZuvioSilver,
                        cursorColor = ZuvioCyan
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput.trim()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZuvioCrimson,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("name_project_confirm_btn")
            ) {
                Text(text = confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("name_project_cancel_btn")
            ) {
                Text(text = "Cancel", color = ZuvioSilverMuted)
            }
        }
    )
}
