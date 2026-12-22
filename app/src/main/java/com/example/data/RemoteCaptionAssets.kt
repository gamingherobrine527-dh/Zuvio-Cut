package com.example.data

import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.model.ActiveWordStyle
import com.example.model.TextAnimationStyle
import com.example.model.TextFontPreset
import com.example.model.TextTextureStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

const val ASSET_BASE_URL = "https://cdn.jsdelivr.net/gh/gamingherobrine527-dh/Zuvio-Cut@main/"

enum class RemoteCaptionCategory(val label: String, val badge: String) {
    ENGLISH("English", "EN"),
    HINDI("Hindi", "HI"),
    ANIMATED_SHOW("Animated / Show", "LIVE")
}

data class RemoteCaptionCard(
    val id: String,
    val rawKey: String,
    val displayName: String,
    val relativePath: String,
    val fullUrl: String,
    val category: RemoteCaptionCategory,
    val recommendedFontFile: String
)

data class RemoteFontEntry(
    val file: String,
    val displayName: String,
    val relativePath: String,
    val fullUrl: String
)

sealed class FontLoadState {
    data object Idle : FontLoadState()
    data object Downloading : FontLoadState()
    data class Ready(val localPath: String, val displayName: String) : FontLoadState()
    data class Error(val message: String) : FontLoadState()
}

private data class RemoteCaptionIndex(
    val fonts: List<RemoteFontEntry>,
    val englishCards: List<RemoteCaptionCard>,
    val hindiCards: List<RemoteCaptionCard>,
    val animatedShowCards: List<RemoteCaptionCard>
)

object RemoteCaptionCatalog {
    private const val INDEX_ASSET_NAME = "remote_caption_index.json"

    @Volatile
    private var cachedIndex: RemoteCaptionIndex? = null

    private fun fallbackFonts(): List<RemoteFontEntry> = listOf(
        "ACPoppins-Black.ttf" to "Poppins Black",
        "ACPoppins-ExtraBold.ttf" to "Poppins ExtraBold",
        "ACPoppins-Bold.ttf" to "Poppins Bold",
        "ACPoppins-BoldItalic.ttf" to "Poppins Bold Italic",
        "ACPoppins-Medium.ttf" to "Poppins Medium",
        "ACPoppins-Regular.ttf" to "Poppins Regular"
    ).map { (file, label) ->
        RemoteFontEntry(
            file = file,
            displayName = label,
            relativePath = "fonts/$file",
            fullUrl = "${ASSET_BASE_URL}fonts/$file"
        )
    }

    private fun ensureLoaded(context: Context): RemoteCaptionIndex {
        cachedIndex?.let { return it }
        synchronized(this) {
            cachedIndex?.let { return it }
            val loaded = runCatching {
                val jsonText = context.applicationContext.assets
                    .open(INDEX_ASSET_NAME)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                val root = JSONObject(jsonText)

                val fonts = mutableListOf<RemoteFontEntry>()
                val fontsArr = root.optJSONArray("fonts")
                if (fontsArr != null) {
                    for (i in 0 until fontsArr.length()) {
                        val obj = fontsArr.optJSONObject(i) ?: continue
                        val file = obj.optString("file").trim()
                        val rel = obj.optString("path").trim().trimStart('/')
                        if (!file.lowercase().endsWith(".ttf") || rel.isBlank()) continue
                        val rawName = obj.optString("name").trim()
                        fonts += RemoteFontEntry(
                            file = file,
                            displayName = prettifyFontName(rawName.ifBlank { file.removeSuffix(".ttf") }),
                            relativePath = rel,
                            fullUrl = "$ASSET_BASE_URL$rel"
                        )
                    }
                }

                fun parseCards(arr: JSONArray?, category: RemoteCaptionCategory): List<RemoteCaptionCard> {
                    if (arr == null) return emptyList()
                    val list = ArrayList<RemoteCaptionCard>(arr.length())
                    for (i in 0 until arr.length()) {
                        val rel = arr.optString(i).trim().trimStart('/')
                        if (!rel.lowercase().endsWith(".webp")) continue
                        val fileName = rel.substringAfterLast('/')
                        val stem = fileName.removeSuffix(".webp").removeSuffix(".WEBP")
                        list += RemoteCaptionCard(
                            id = "${category.badge.lowercase()}_$stem",
                            rawKey = stem,
                            displayName = prettifyCardTitle(stem),
                            relativePath = rel,
                            fullUrl = "$ASSET_BASE_URL$rel",
                            category = category,
                            recommendedFontFile = recommendedFontForStem(stem)
                        )
                    }
                    return list
                }

                RemoteCaptionIndex(
                    fonts = fonts.ifEmpty { fallbackFonts() },
                    englishCards = parseCards(root.optJSONArray("en"), RemoteCaptionCategory.ENGLISH),
                    hindiCards = parseCards(root.optJSONArray("hi"), RemoteCaptionCategory.HINDI),
                    animatedShowCards = parseCards(root.optJSONArray("show"), RemoteCaptionCategory.ANIMATED_SHOW)
                )
            }.getOrElse {
                RemoteCaptionIndex(
                    fonts = fallbackFonts(),
                    englishCards = emptyList(),
                    hindiCards = emptyList(),
                    animatedShowCards = emptyList()
                )
            }
            cachedIndex = loaded
            return loaded
        }
    }

    fun getFallbackFonts(context: Context): List<RemoteFontEntry> = ensureLoaded(context).fonts

    fun getCards(context: Context, category: RemoteCaptionCategory): List<RemoteCaptionCard> {
        val index = ensureLoaded(context)
        return when (category) {
            RemoteCaptionCategory.ENGLISH -> index.englishCards
            RemoteCaptionCategory.HINDI -> index.hindiCards
            RemoteCaptionCategory.ANIMATED_SHOW -> index.animatedShowCards
        }
    }

    fun getCount(context: Context, category: RemoteCaptionCategory): Int = getCards(context, category).size

    fun prettifyCardTitle(stem: String): String {
        val cleaned = stem
            .removePrefix("cs-")
            .replace(Regex("[-_]+"), " ")
            .trim()
        if (cleaned.isBlank()) return stem
        return cleaned.split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { token ->
                val num = token.toIntOrNull()
                when {
                    num != null -> num.toString().padStart(2, '0')
                    token.length <= 2 && token.all { it.isLetter() } -> token.uppercase()
                    else -> token.replaceFirstChar { it.uppercaseChar() }
                }
            }
    }

    fun prettifyFontName(raw: String): String {
        return raw
            .removeSuffix(".ttf")
            .removePrefix("AC")
            .replace(Regex("[-_]+"), " ")
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .trim()
            .ifBlank { raw }
    }

    private fun recommendedFontForStem(stem: String): String {
        val s = stem.lowercase()
        return when {
            s.contains("bd-") || s.contains("dhamaka") || s.contains("pop") || s.contains("stomp") || s.contains("hook") ->
                "ACPoppins-Black.ttf"
            s.contains("edi-") || s.contains("tabloid") || s.contains("block") || s.contains("ult-") || s.contains("v50-") ->
                "ACPoppins-ExtraBold.ttf"
            s.contains("sig-") || s.contains("emo-") || s.contains("trend-") ->
                "ACPoppins-BoldItalic.ttf"
            s.contains("type-") || s.contains("lit-") || s.contains("kagaz") || s.contains("saaf") ->
                "ACPoppins-Medium.ttf"
            s.contains("estate-") || s.contains("midnight") ->
                "ACPoppins-Regular.ttf"
            else -> "ACPoppins-Bold.ttf"
        }
    }

    private fun normalizeId(value: String): String =
        value.lowercase()
            .removePrefix("cs-")
            .removePrefix("en_")
            .removePrefix("hi_")
            .removePrefix("live_")
            .replace(Regex("[^a-z0-9]+"), "")

    fun resolvePresetForCard(
        card: RemoteCaptionCard,
        existingTemplates: List<CaptionTemplatePreset>,
        cachedFontPath: String?,
        cachedFontName: String?
    ): CaptionTemplatePreset {
        val normRaw = normalizeId(card.rawKey)
        val normCardId = normalizeId(card.id)
        val exactMatch = existingTemplates.firstOrNull { preset ->
            val normPreset = normalizeId(preset.id)
            normPreset == normRaw || normPreset == normCardId || normalizeId(preset.name) == normRaw
        }
        if (exactMatch != null) {
            return exactMatch.copy(
                id = card.id,
                previewUrl = card.fullUrl,
                language = if (card.category == RemoteCaptionCategory.HINDI) "hi" else exactMatch.language,
                customFontPath = cachedFontPath ?: exactMatch.customFontPath,
                customFontName = cachedFontName ?: exactMatch.customFontName
            )
        }
        return buildSmartFallbackPreset(card, cachedFontPath, cachedFontName)
    }

    private fun buildSmartFallbackPreset(
        card: RemoteCaptionCard,
        cachedFontPath: String?,
        cachedFontName: String?
    ): CaptionTemplatePreset {
        val s = card.rawKey.lowercase()
        val isHindi = card.category == RemoteCaptionCategory.HINDI
        val isShow = card.category == RemoteCaptionCategory.ANIMATED_SHOW
        val baseSample = if (isHindi) "दिल से एडिट" else "ZUVIO STYLE"

        var textHex = "#FFFFFF"
        var strokeHex = "#0F172A"
        var strokePx = 6f
        var bgHex = "#00000000"
        var glowHex = "#00000000"
        var glowPx = 0f
        var extrudePx = 0f
        var extrudeHex = "#00000000"
        var karaoke = true
        var highlightHex = "#FFE600"
        var karaokeTextHex = "#0F172A"
        var fontPreset = if (isHindi) TextFontPreset.NOTO_DEVANAGARI else TextFontPreset.MONTSERRAT
        var texture = TextTextureStyle.SOLID
        var anim = TextAnimationStyle.KARAOKE_PILL
        var wordStyle = ActiveWordStyle.PILL_BOX
        var letterSpacing = if (isHindi) 0f else 0.02f
        var fontSizeSp = 48f

        when {
            s.contains("lum-") -> {
                textHex = "#FFFFFF"
                glowHex = "#38BDF8"
                glowPx = 16f
                highlightHex = "#0EA5E9"
                karaokeTextHex = "#FFFFFF"
                texture = TextTextureStyle.HOLOGRAPHIC_GLASS
                anim = if (isShow) TextAnimationStyle.WAVE_RIPPLE else TextAnimationStyle.KARAOKE_PILL
                wordStyle = ActiveWordStyle.NEON_GLOW
            }
            s.contains("fx-") -> {
                textHex = "#FDE047"
                strokeHex = "#111827"
                strokePx = 8f
                glowHex = "#F43F5E"
                glowPx = 14f
                highlightHex = "#F43F5E"
                karaokeTextHex = "#FFFFFF"
                anim = TextAnimationStyle.GLITCH_FLICKER
                wordStyle = ActiveWordStyle.NEON_GLOW
                texture = TextTextureStyle.GLITTER_SPARKLE
            }
            s.contains("emo-") -> {
                textHex = "#FFFFFF"
                strokeHex = "#000000"
                strokePx = 9f
                highlightHex = "#A855F7"
                karaokeTextHex = "#FFFFFF"
                anim = TextAnimationStyle.ELASTIC_BOUNCE
                wordStyle = ActiveWordStyle.SCALE_POP
                fontSizeSp = 52f
            }
            s.contains("pop-") || s.contains("dhamaka") || s.contains("stomp") || s.contains("uchaal") -> {
                textHex = "#FFFFFF"
                strokeHex = "#09090B"
                strokePx = 10f
                extrudePx = 5f
                extrudeHex = "#E11D48"
                highlightHex = "#FFE600"
                karaokeTextHex = "#09090B"
                anim = TextAnimationStyle.SPRING_POP_IN
                wordStyle = ActiveWordStyle.SCALE_POP
                texture = TextTextureStyle.MATTE_COMIC_INK
                fontSizeSp = 54f
            }
            s.contains("highlighter") || s.contains("kagaz") || s.contains("raat") -> {
                textHex = "#111827"
                strokeHex = "#00000000"
                strokePx = 0f
                bgHex = if (s.contains("raat")) "#CC09090B" else "#FDE047"
                if (s.contains("raat")) textHex = "#FFFFFF"
                highlightHex = "#22C55E"
                karaokeTextHex = "#09090B"
                texture = TextTextureStyle.RETRO_PAPER_GRAIN
                anim = TextAnimationStyle.SLIDE_UP_BLUR
                wordStyle = ActiveWordStyle.TORN_PAPER
            }
            s.contains("type-") -> {
                textHex = "#FFFFFF"
                strokeHex = "#0F172A"
                strokePx = 4f
                bgHex = "#7A0F172A"
                highlightHex = "#14B8A6"
                karaokeTextHex = "#FFFFFF"
                if (!isHindi) fontPreset = TextFontPreset.JETBRAINS_MONO
                anim = TextAnimationStyle.TYPEWRITER_CURSOR
                wordStyle = ActiveWordStyle.PILL_BOX
                letterSpacing = if (isHindi) 0f else 0.04f
            }
            s.contains("edi-") || s.contains("tabloid") || s.contains("block") -> {
                textHex = "#FFFFFF"
                strokeHex = "#18181B"
                strokePx = 7f
                highlightHex = "#F97316"
                karaokeTextHex = "#FFFFFF"
                if (!isHindi) fontPreset = TextFontPreset.BEBAS_NEUE
                texture = TextTextureStyle.BRUSHED_CHROME
                anim = TextAnimationStyle.SLIDE_UP_BLUR
                wordStyle = ActiveWordStyle.COLOR_POP
                fontSizeSp = 52f
            }
            s.contains("done-002-green") -> {
                textHex = "#FFFFFF"; highlightHex = "#22C55E"; karaokeTextHex = "#052E16"; glowHex = "#22C55E"; glowPx = 10f
            }
            s.contains("done-002-pink") -> {
                textHex = "#FFFFFF"; highlightHex = "#EC4899"; karaokeTextHex = "#FFFFFF"; glowHex = "#EC4899"; glowPx = 10f
            }
            s.contains("done-002-violet") -> {
                textHex = "#FFFFFF"; highlightHex = "#8B5CF6"; karaokeTextHex = "#FFFFFF"; glowHex = "#8B5CF6"; glowPx = 12f
            }
            s.contains("lit-") -> {
                textHex = "#FFF7ED"
                strokeHex = "#431407"
                strokePx = 6f
                glowHex = "#FB923C"
                glowPx = 12f
                highlightHex = "#FBBF24"
                karaokeTextHex = "#18181B"
                texture = TextTextureStyle.LIQUID_GOLD_FOIL
                anim = TextAnimationStyle.WAVE_RIPPLE
                wordStyle = ActiveWordStyle.COLOR_POP
            }
            s.contains("ult-") || s.contains("v50-") || s.contains("mx-") -> {
                val hue = (s.hashCode().and(0x7fffffff) % 5)
                val accent = listOf("#8B5CF6", "#06B6D4", "#F43F5E", "#F59E0B", "#10B981")[hue]
                textHex = "#FFFFFF"
                strokeHex = "#09090B"
                strokePx = 8f
                highlightHex = accent
                karaokeTextHex = "#FFFFFF"
                anim = if (isShow || hue % 2 == 0) TextAnimationStyle.SPRING_POP_IN else TextAnimationStyle.KARAOKE_PILL
                wordStyle = if (hue % 2 == 0) ActiveWordStyle.SCALE_POP else ActiveWordStyle.PILL_BOX
            }
            s.contains("estate-") || s.contains("midnight") || s.contains("saaf") -> {
                textHex = "#F8FAFC"
                strokeHex = "#0F172A"
                strokePx = 3f
                bgHex = "#660F172A"
                highlightHex = "#E2E8F0"
                karaokeTextHex = "#0F172A"
                karaoke = false
                anim = TextAnimationStyle.SLIDE_UP_BLUR
                fontSizeSp = 44f
            }
            else -> {
                textHex = "#FFFFFF"
                strokeHex = "#0F172A"
                strokePx = 7f
                highlightHex = "#8B5CF6"
                karaokeTextHex = "#FFFFFF"
                anim = if (isShow) TextAnimationStyle.WAVE_RIPPLE else TextAnimationStyle.KARAOKE_PILL
            }
        }

        return CaptionTemplatePreset(
            id = card.id,
            name = card.displayName,
            category = when (card.category) {
                RemoteCaptionCategory.ENGLISH -> "English"
                RemoteCaptionCategory.HINDI -> "हिंदी (Hindi)"
                RemoteCaptionCategory.ANIMATED_SHOW -> "Animated / Show"
            },
            fontPreset = fontPreset.name,
            fontSizeSp = fontSizeSp,
            textColorHex = textHex,
            strokeColorHex = strokeHex,
            strokeWidthPx = strokePx,
            backgroundColorHex = bgHex,
            glowColorHex = glowHex,
            glowRadiusPx = glowPx,
            extrude3dDepthPx = extrudePx,
            extrude3dColorHex = extrudeHex,
            letterSpacingEm = letterSpacing,
            shadowEnabled = true,
            karaokeEnabled = karaoke,
            karaokeHighlightHex = highlightHex,
            karaokeTextHex = karaokeTextHex,
            fadeInMs = 200L,
            fadeOutMs = 180L,
            textureStyle = texture.name,
            textAnimStyle = anim.name,
            textAnimSpeed = 1.0f,
            language = if (isHindi) "hi" else "en",
            activeWordStyle = wordStyle.name,
            previewUrl = card.fullUrl,
            sampleText = baseSample,
            sourceExtensionName = card.category.badge,
            customFontPath = cachedFontPath,
            customFontName = cachedFontName
        )
    }
}

object RemoteFontManager {
    private const val FONT_CACHE_DIR = "remote_caption_fonts"
    private const val MANIFEST_CACHE_FILE = "fonts_manifest.json"
    private const val MIN_VALID_FONT_BYTES = 1024L

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val manifestMutex = Mutex()
    private val fontDownloadMutex = Mutex()

    @Volatile
    private var manifestFetchedThisSession = false

    private val _fonts = MutableStateFlow<List<RemoteFontEntry>>(emptyList())
    val fonts: StateFlow<List<RemoteFontEntry>> = _fonts.asStateFlow()

    private val _fontStates = MutableStateFlow<Map<String, FontLoadState>>(emptyMap())
    val fontStates: StateFlow<Map<String, FontLoadState>> = _fontStates.asStateFlow()

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, FONT_CACHE_DIR).apply { if (!exists()) mkdirs() }

    private fun localFileFor(context: Context, fontFile: String): File {
        val safeName = fontFile.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(cacheDir(context), safeName)
    }

    fun getCachedFontPath(context: Context, fontFile: String): String? {
        if (!fontFile.lowercase().endsWith(".ttf")) return null
        val file = localFileFor(context, fontFile)
        return if (file.exists() && file.length() >= MIN_VALID_FONT_BYTES) file.absolutePath else null
    }

    fun resolveDisplayName(context: Context, fontFile: String): String {
        val fromManifest = _fonts.value.firstOrNull { it.file.equals(fontFile, ignoreCase = true) }
        if (fromManifest != null) return fromManifest.displayName
        val fromIndex = RemoteCaptionCatalog.getFallbackFonts(context)
            .firstOrNull { it.file.equals(fontFile, ignoreCase = true) }
        if (fromIndex != null) return fromIndex.displayName
        return RemoteCaptionCatalog.prettifyFontName(fontFile)
    }

    suspend fun ensureManifestLoaded(context: Context): List<RemoteFontEntry> = withContext(Dispatchers.IO) {
        if (_fonts.value.isNotEmpty() && manifestFetchedThisSession) return@withContext _fonts.value
        manifestMutex.withLock {
            if (_fonts.value.isNotEmpty() && manifestFetchedThisSession) return@withLock _fonts.value

            val fallback = RemoteCaptionCatalog.getFallbackFonts(context)
            val manifestFile = File(cacheDir(context), MANIFEST_CACHE_FILE)

            // Seed immediately from cached manifest or embedded fallback so UI never stalls
            if (_fonts.value.isEmpty()) {
                val cached = if (manifestFile.exists() && manifestFile.length() > 4L) {
                    runCatching { parseFontsManifest(manifestFile.readText(Charsets.UTF_8)) }.getOrNull()
                } else null
                _fonts.value = cached?.takeIf { it.isNotEmpty() } ?: fallback
            }

            // Refresh from jsDelivr fonts/fonts.json once per session
            val fetchedText = runCatching {
                val req = Request.Builder()
                    .url("${ASSET_BASE_URL}fonts/fonts.json")
                    .header("Accept", "application/json")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.string()
                }
            }.getOrNull()

            if (!fetchedText.isNullOrBlank()) {
                val parsed = runCatching { parseFontsManifest(fetchedText) }.getOrNull()
                if (!parsed.isNullOrEmpty()) {
                    runCatching { manifestFile.writeText(fetchedText, Charsets.UTF_8) }
                    _fonts.value = parsed
                }
            }
            manifestFetchedThisSession = true
            _fonts.value.ifEmpty { fallback }
        }
    }

    /**
     * Parses fonts/fonts.json supporting array-of-objects, array-of-strings,
     * object with "fonts" array, or object mapping filename -> display name.
     * Strictly keeps only .ttf entries and ignores .otf or missing references.
     */
    private fun parseFontsManifest(rawJson: String): List<RemoteFontEntry> {
        val trimmed = rawJson.trim().removePrefix("\uFEFF")
        val results = LinkedHashMap<String, RemoteFontEntry>()

        fun addEntry(rawPathOrFile: String, rawLabel: String?) {
            val clean = rawPathOrFile.trim().trimStart('/')
            if (!clean.lowercase().endsWith(".ttf")) return // Ignore .otf and non-.ttf files
            val file = clean.substringAfterLast('/')
            if (file.isBlank()) return
            val relPath = if (clean.startsWith("fonts/")) clean else "fonts/$file"
            val label = rawLabel?.trim()?.takeIf { it.isNotBlank() }
                ?: RemoteCaptionCatalog.prettifyFontName(file)
            results[file.lowercase()] = RemoteFontEntry(
                file = file,
                displayName = label,
                relativePath = relPath,
                fullUrl = "$ASSET_BASE_URL$relPath"
            )
        }

        when {
            trimmed.startsWith("[") -> {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    when (val item = arr.opt(i)) {
                        is String -> addEntry(item, null)
                        is JSONObject -> {
                            val file = item.optString("file").ifBlank { item.optString("path") }
                            val name = item.optString("displayName")
                                .ifBlank { item.optString("name") }
                                .ifBlank { item.optString("label") }
                            addEntry(file, name)
                        }
                    }
                }
            }
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                val nested = obj.optJSONArray("fonts")
                if (nested != null) {
                    for (i in 0 until nested.length()) {
                        when (val item = nested.opt(i)) {
                            is String -> addEntry(item, null)
                            is JSONObject -> {
                                val file = item.optString("file").ifBlank { item.optString("path") }
                                val name = item.optString("displayName")
                                    .ifBlank { item.optString("name") }
                                    .ifBlank { item.optString("label") }
                                addEntry(file, name)
                            }
                        }
                    }
                } else {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        when (val v = obj.opt(key)) {
                            is String -> addEntry(key, v)
                            is JSONObject -> {
                                val file = v.optString("file").ifBlank { key }
                                val name = v.optString("displayName")
                                    .ifBlank { v.optString("name") }
                                    .ifBlank { v.optString("family") }
                                addEntry(file, name)
                            }
                        }
                    }
                }
            }
        }
        return results.values.toList()
    }

    suspend fun ensureFontCached(context: Context, fontFile: String): Result<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            if (!fontFile.lowercase().endsWith(".ttf")) {
                return@withContext Result.failure(IllegalArgumentException("Unsupported font format (only .ttf supported)"))
            }
            val displayName = resolveDisplayName(context, fontFile)
            getCachedFontPath(context, fontFile)?.let { path ->
                _fontStates.update { it + (fontFile to FontLoadState.Ready(path, displayName)) }
                return@withContext Result.success(path to displayName)
            }

            fontDownloadMutex.withLock {
                // Double-check after lock acquisition
                getCachedFontPath(context, fontFile)?.let { path ->
                    _fontStates.update { it + (fontFile to FontLoadState.Ready(path, displayName)) }
                    return@withLock Result.success(path to displayName)
                }

                _fontStates.update { it + (fontFile to FontLoadState.Downloading) }
                val targetFile = localFileFor(context, fontFile)
                val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
                val entry = _fonts.value.firstOrNull { it.file.equals(fontFile, ignoreCase = true) }
                    ?: RemoteCaptionCatalog.getFallbackFonts(context)
                        .firstOrNull { it.file.equals(fontFile, ignoreCase = true) }
                val url = entry?.fullUrl ?: "${ASSET_BASE_URL}fonts/${fontFile.substringAfterLast('/')}"

                runCatching {
                    val req = Request.Builder().url(url).build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("HTTP ${resp.code} loading $fontFile")
                        }
                        val body = resp.body ?: throw IllegalStateException("Empty body for $fontFile")
                        val contentType = body.contentType()?.toString().orEmpty().lowercase()
                        if (contentType.contains("text/html")) {
                            throw IllegalStateException("Font file not found on CDN: $fontFile")
                        }
                        body.byteStream().use { input ->
                            tempFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                    }
                    if (!tempFile.exists() || tempFile.length() < MIN_VALID_FONT_BYTES) {
                        tempFile.delete()
                        throw IllegalStateException("Downloaded font too small: $fontFile")
                    }
                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }
                    val path = targetFile.absolutePath
                    _fontStates.update { it + (fontFile to FontLoadState.Ready(path, displayName)) }
                    path to displayName
                }.onFailure { err ->
                    tempFile.delete()
                    _fontStates.update {
                        it + (fontFile to FontLoadState.Error(err.message ?: "Font download failed"))
                    }
                }
            }
        }
}

object RemoteCaptionImageLoader {
    private const val DISK_CACHE_DIR = "remote_caption_webp_cache"
    private const val DISK_CACHE_MAX_BYTES = 100L * 1024L * 1024L

    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        instance?.let { return it }
        synchronized(this) {
            instance?.let { return it }
            val appCtx = context.applicationContext
            val loader = ImageLoader.Builder(appCtx)
                .components {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(ImageDecoderDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                .memoryCache {
                    MemoryCache.Builder(appCtx)
                        .maxSizePercent(0.20)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(appCtx.cacheDir, DISK_CACHE_DIR))
                        .maxSizeBytes(DISK_CACHE_MAX_BYTES)
                        .build()
                }
                .respectCacheHeaders(false)
                .crossfade(true)
                .build()
            instance = loader
            return loader
        }
    }
}
