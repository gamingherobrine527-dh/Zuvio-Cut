package com.example.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class CustomFontRecord(
    val id: String,
    val displayName: String,
    val localPath: String,
    val extension: String
)

sealed interface FontImportResult {
    data class Success(val record: CustomFontRecord) : FontImportResult
    data class Failure(val message: String) : FontImportResult
}

/**
 * Local offline storage backing Zuvio Cut's Text & Caption Edit Drawer:
 * - User-imported custom font files (.ttf / .otf / .woff / .woff2) copied to filesDir/fonts
 * - User-editable Brand Colors palette (add & remove hex colors)
 * - Bookmarked Template preset IDs
 */
class TextStudioLocalStore(private val context: Context) {

    private val prefs = context.getSharedPreferences("zuvio_text_studio_prefs", Context.MODE_PRIVATE)
    private val fontsDir: File
        get() = File(context.filesDir, "fonts").apply { if (!exists()) mkdirs() }

    companion object {
        private const val KEY_CUSTOM_FONTS = "custom_fonts_json"
        private const val KEY_BRAND_COLORS = "brand_colors_json"
        private const val KEY_BOOKMARKED_TEMPLATES = "bookmarked_templates_json"

        val DEFAULT_BRAND_COLORS: List<Long> = listOf(
            0xFFE11D48L, // Zuvio Crimson
            0xFF2563EBL, // Studio Blue
            0xFFFACc15L, // Viral Yellow
            0xFF10B981L, // Emerald
            0xFF0F172AL, // Ink Slate
            0xFFFFFFFFL  // Crisp White
        )
    }

    fun loadCustomFonts(): List<CustomFontRecord> {
        val raw = prefs.getString(KEY_CUSTOM_FONTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val path = o.optString("localPath")
                    if (path.isNotBlank() && File(path).exists()) {
                        add(
                            CustomFontRecord(
                                id = o.optString("id"),
                                displayName = o.optString("displayName", "Custom Font"),
                                localPath = path,
                                extension = o.optString("extension", "ttf")
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCustomFonts(list: List<CustomFontRecord>) {
        val arr = JSONArray()
        list.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("displayName", rec.displayName)
                    put("localPath", rec.localPath)
                    put("extension", rec.extension)
                }
            )
        }
        prefs.edit().putString(KEY_CUSTOM_FONTS, arr.toString()).apply()
    }

    suspend fun importFontFromUri(uri: Uri): FontImportResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var fileName = ""
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) fileName = c.getString(0).orEmpty()
            }
        }
        if (fileName.isBlank()) {
            fileName = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
        }
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext !in setOf("ttf", "otf", "woff", "woff2")) {
            return@withContext FontImportResult.Failure(
                "Please choose a .ttf, .otf, .woff, or .woff2 font file."
            )
        }
        val cleanName = fileName
            .substringBeforeLast('.')
            .replace(Regex("[_-]+"), " ")
            .trim()
            .ifBlank { "Custom Font" }

        val target = File(fontsDir, "font_${UUID.randomUUID().toString().take(8)}.$ext")
        val copied = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { out -> input.copyTo(out) }
                true
            } ?: false
        }.getOrDefault(false)

        if (!copied || !target.exists() || target.length() <= 0L) {
            runCatching { target.delete() }
            return@withContext FontImportResult.Failure("Unable to read selected font file.")
        }

        // Android's native Typeface engine decodes .ttf and .otf natively; validate cleanly
        val typefaceCheck = runCatching { Typeface.createFromFile(target) }.getOrNull()
        if (typefaceCheck == null || (ext in setOf("woff", "woff2") && typefaceCheck == Typeface.DEFAULT)) {
            runCatching { target.delete() }
            return@withContext FontImportResult.Failure(
                if (ext in setOf("woff", "woff2")) {
                    "This device's font engine cannot render .$ext directly — please import a .ttf or .otf file."
                } else {
                    "This font file appears invalid or corrupted."
                }
            )
        }

        val record = CustomFontRecord(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            displayName = cleanName,
            localPath = target.absolutePath,
            extension = ext
        )
        val updated = listOf(record) + loadCustomFonts()
        saveCustomFonts(updated)
        FontImportResult.Success(record)
    }

    fun deleteCustomFont(id: String): List<CustomFontRecord> {
        val current = loadCustomFonts()
        val removed = current.firstOrNull { it.id == id }
        removed?.let { runCatching { File(it.localPath).delete() } }
        val next = current.filterNot { it.id == id }
        saveCustomFonts(next)
        return next
    }

    fun loadBrandColors(): List<Long> {
        val raw = prefs.getString(KEY_BRAND_COLORS, null) ?: return DEFAULT_BRAND_COLORS
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    add(arr.optLong(i))
                }
            }.ifEmpty { DEFAULT_BRAND_COLORS }
        }.getOrDefault(DEFAULT_BRAND_COLORS)
    }

    fun addBrandColor(argb: Long): List<Long> {
        val normalized = (argb and 0xFFFFFFFFL)
        val current = loadBrandColors().toMutableList()
        current.removeAll { (it and 0xFFFFFFL) == (normalized and 0xFFFFFFL) }
        current.add(0, normalized)
        val trimmed = current.take(24)
        saveBrandColors(trimmed)
        return trimmed
    }

    fun removeBrandColor(argb: Long): List<Long> {
        val current = loadBrandColors().filterNot { (it and 0xFFFFFFL) == (argb and 0xFFFFFFL) }
        saveBrandColors(current)
        return current
    }

    private fun saveBrandColors(list: List<Long>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs.edit().putString(KEY_BRAND_COLORS, arr.toString()).apply()
    }

    fun loadBookmarkedTemplateIds(): Set<String> {
        val raw = prefs.getString(KEY_BOOKMARKED_TEMPLATES, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank()) add(id)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun toggleBookmarkedTemplate(id: String): Set<String> {
        val current = loadBookmarkedTemplateIds().toMutableSet()
        if (!current.add(id)) current.remove(id)
        val arr = JSONArray()
        current.forEach { arr.put(it) }
        prefs.edit().putString(KEY_BOOKMARKED_TEMPLATES, arr.toString()).apply()
        return current
    }
}
