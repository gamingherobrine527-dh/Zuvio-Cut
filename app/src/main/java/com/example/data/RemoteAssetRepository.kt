package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class RemoteAssetItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val kind: String,          // "sticker", "overlay", "audio", "lut", "font"
    val category: String,
    val source: String,        // "giphy", "pexels", "pixabay", "audius", "freesound", "cdn"
    val downloadUrl: String,
    val thumbnailUrl: String? = null,
    val durationMs: Long = 5000L,
    val mimeType: String = "image/png",
    val defaultBlend: String = "SCREEN",
    val filterPresetId: String? = null
)

data class CustomCdnPack(
    val packName: String,
    val manifestUrl: String,
    val items: List<RemoteAssetItem>
)

sealed interface RemoteLoadResult<out T> {
    data class Success<T>(val data: T) : RemoteLoadResult<T>
    data class Error(val message: String) : RemoteLoadResult<Nothing>
}

class RemoteAssetRepository(
    private val context: Context,
    private val cachedAssetDao: CachedAssetDao,
    private val savedAudioDao: SavedAudioDao
) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cacheDir: File
        get() = File(context.filesDir, "cached_assets").apply { if (!exists()) mkdirs() }

    private fun enc(value: String): String = URLEncoder.encode(value.trim(), "UTF-8")

    // ---- 1. Free, No-Key Audius Music Search & Trending ----

    suspend fun searchAudiusTracks(query: String): RemoteLoadResult<List<RemoteAssetItem>> =
        withContext(Dispatchers.IO) {
            val hosts = listOf("https://discoveryprovider.audius.co", "https://api.audius.co")
            val trimmed = query.trim()
            var lastError = "Could not reach Audius right now."

            for (host in hosts) {
                val url = if (trimmed.isBlank()) {
                    "$host/v1/tracks/trending?app_name=EditEverything&limit=18"
                } else {
                    "$host/v1/tracks/search?query=${enc(trimmed)}&app_name=EditEverything&limit=18"
                }
                val result = runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .header("Accept", "application/json")
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        val body = resp.body?.string().orEmpty()
                        val root = JSONObject(body)
                        val arr = root.optJSONArray("data") ?: JSONArray()
                        val items = mutableListOf<RemoteAssetItem>()
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val trackId = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                            val title = obj.optString("title", "Audius Track")
                            val artist = obj.optJSONObject("user")?.optString("name") ?: "Audius Artist"
                            val durSec = obj.optLong("duration", 30L).coerceIn(5L, 600L)
                            val artwork = obj.optJSONObject("artwork")?.let { art ->
                                art.optString("150x150").takeIf { it.isNotBlank() }
                                    ?: art.optString("480x480").takeIf { it.isNotBlank() }
                            }
                            val streamUrl = "$host/v1/tracks/$trackId/stream?app_name=EditEverything"
                            items.add(
                                RemoteAssetItem(
                                    id = "audius_$trackId",
                                    title = title,
                                    subtitle = artist,
                                    kind = "audio",
                                    category = obj.optString("genre", "Music").ifBlank { "Music" },
                                    source = "audius",
                                    downloadUrl = streamUrl,
                                    thumbnailUrl = artwork,
                                    durationMs = durSec * 1000L,
                                    mimeType = "audio/mpeg"
                                )
                            )
                        }
                        items
                    }
                }
                if (result.isSuccess) {
                    return@withContext RemoteLoadResult.Success(result.getOrDefault(emptyList()))
                } else {
                    lastError = result.exceptionOrNull()?.message ?: lastError
                }
            }
            RemoteLoadResult.Error("Audius search unavailable ($lastError). Check your connection.")
        }

    // ---- 2. Optional GIPHY Stickers API ----

    suspend fun searchGiphyStickers(query: String, apiKey: String): RemoteLoadResult<List<RemoteAssetItem>> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            if (key.isBlank()) {
                return@withContext RemoteLoadResult.Error("Add a GIPHY API key in Settings to browse live GIPHY stickers.")
            }
            val q = query.trim()
            val url = if (q.isBlank()) {
                "https://api.giphy.com/v1/stickers/trending?api_key=${enc(key)}&limit=18&rating=g"
            } else {
                "https://api.giphy.com/v1/stickers/search?api_key=${enc(key)}&q=${enc(q)}&limit=18&rating=g"
            }
            runCatching {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("GIPHY returned HTTP ${resp.code}")
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: JSONArray()
                    val items = mutableListOf<RemoteAssetItem>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val gid = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val title = obj.optString("title", "GIPHY Sticker").ifBlank { "GIPHY Sticker" }
                        val images = obj.optJSONObject("images") ?: continue
                        val preview = images.optJSONObject("fixed_width_small")?.optString("url")
                            ?.takeIf { it.isNotBlank() }
                            ?: images.optJSONObject("fixed_width")?.optString("url")
                        val stillOrWebp = images.optJSONObject("fixed_width_still")?.optString("url")
                            ?.takeIf { it.isNotBlank() }
                            ?: images.optJSONObject("downsized_still")?.optString("url")
                            ?.takeIf { it.isNotBlank() }
                            ?: preview
                            ?: continue
                        items.add(
                            RemoteAssetItem(
                                id = "giphy_$gid",
                                title = title.take(36),
                                subtitle = "GIPHY Sticker",
                                kind = "sticker",
                                category = if (q.isBlank()) "Hot" else q,
                                source = "giphy",
                                downloadUrl = stillOrWebp,
                                thumbnailUrl = preview ?: stillOrWebp,
                                durationMs = 4500L,
                                mimeType = "image/png"
                            )
                        )
                    }
                    RemoteLoadResult.Success(items)
                }
            }.getOrElse {
                RemoteLoadResult.Error("GIPHY search failed: ${it.message ?: "network error"}")
            }
        }

    // ---- 3. Optional Pexels Motion Overlays & Backgrounds ----

    suspend fun searchPexelsOverlays(query: String, apiKey: String): RemoteLoadResult<List<RemoteAssetItem>> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            if (key.isBlank()) {
                return@withContext RemoteLoadResult.Error("Add a Pexels API key in Settings to search Pexels stock overlays.")
            }
            val q = query.trim().ifBlank { "light leak abstract bokeh" }
            val url = "https://api.pexels.com/videos/search?query=${enc(q)}&per_page=14"
            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", key)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Pexels returned HTTP ${resp.code}")
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("videos") ?: JSONArray()
                    val items = mutableListOf<RemoteAssetItem>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val vid = obj.optLong("id")
                        val durSec = obj.optLong("duration", 6L).coerceIn(2L, 30L)
                        val thumb = obj.optString("image").takeIf { it.isNotBlank() }
                        val files = obj.optJSONArray("video_files") ?: continue
                        var chosenUrl: String? = null
                        for (fIdx in 0 until files.length()) {
                            val vf = files.optJSONObject(fIdx) ?: continue
                            val link = vf.optString("link")
                            val w = vf.optInt("width", 1920)
                            if (link.isNotBlank() && (chosenUrl == null || w in 480..1280)) {
                                chosenUrl = link
                            }
                        }
                        if (chosenUrl != null) {
                            val author = obj.optJSONObject("user")?.optString("name") ?: "Pexels"
                            items.add(
                                RemoteAssetItem(
                                    id = "pexels_$vid",
                                    title = "$q #$vid".replaceFirstChar { it.uppercase() }.take(30),
                                    subtitle = "Pexels • $author",
                                    kind = "overlay",
                                    category = "Motion",
                                    source = "pexels",
                                    downloadUrl = chosenUrl,
                                    thumbnailUrl = thumb,
                                    durationMs = durSec * 1000L,
                                    mimeType = "video/mp4",
                                    defaultBlend = "SCREEN"
                                )
                            )
                        }
                    }
                    RemoteLoadResult.Success(items)
                }
            }.getOrElse {
                RemoteLoadResult.Error("Pexels search failed: ${it.message ?: "network error"}")
            }
        }

    // ---- 4. Optional Pixabay Overlays & Audio ----

    suspend fun searchPixabayOverlays(query: String, apiKey: String): RemoteLoadResult<List<RemoteAssetItem>> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            if (key.isBlank()) {
                return@withContext RemoteLoadResult.Error("Add a Pixabay API key in Settings to browse Pixabay overlays.")
            }
            val q = query.trim().ifBlank { "bokeh particle abstract" }
            val url = "https://pixabay.com/api/videos/?key=${enc(key)}&q=${enc(q)}&per_page=14"
            runCatching {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Pixabay returned HTTP ${resp.code}")
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("hits") ?: JSONArray()
                    val items = mutableListOf<RemoteAssetItem>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val pid = obj.optLong("id")
                        val tags = obj.optString("tags", "Pixabay Overlay")
                        val durSec = obj.optLong("duration", 6L).coerceIn(2L, 30L)
                        val videos = obj.optJSONObject("videos") ?: continue
                        val small = videos.optJSONObject("small") ?: videos.optJSONObject("medium") ?: continue
                        val videoUrl = small.optString("url").takeIf { it.isNotBlank() } ?: continue
                        val thumb = small.optString("thumbnail").takeIf { it.isNotBlank() }
                        items.add(
                            RemoteAssetItem(
                                id = "pixabay_vid_$pid",
                                title = tags.substringBefore(",").trim().replaceFirstChar { it.uppercase() }.ifBlank { "Pixabay Motion" },
                                subtitle = "Pixabay • ${durSec}s",
                                kind = "overlay",
                                category = "Motion",
                                source = "pixabay",
                                downloadUrl = videoUrl,
                                thumbnailUrl = thumb,
                                durationMs = durSec * 1000L,
                                mimeType = "video/mp4",
                                defaultBlend = "SCREEN"
                            )
                        )
                    }
                    RemoteLoadResult.Success(items)
                }
            }.getOrElse {
                RemoteLoadResult.Error("Pixabay search failed: ${it.message ?: "network error"}")
            }
        }

    // ---- 5. Optional Freesound Audio Search ----

    suspend fun searchFreesoundAudio(query: String, apiKey: String): RemoteLoadResult<List<RemoteAssetItem>> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            if (key.isBlank()) {
                return@withContext RemoteLoadResult.Error("Add a Freesound API key in Settings to search Freesound SFX.")
            }
            val q = query.trim().ifBlank { "whoosh riser beat" }
            val url = "https://freesound.org/apiv2/search/text/?query=${enc(q)}&fields=id,name,username,duration,previews&page_size=16&token=${enc(key)}"
            runCatching {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Freesound returned HTTP ${resp.code}")
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: JSONArray()
                    val items = mutableListOf<RemoteAssetItem>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val fid = obj.optLong("id")
                        val name = obj.optString("name", "SFX #$fid")
                        val user = obj.optString("username", "Freesound")
                        val durMs = (obj.optDouble("duration", 3.0) * 1000.0).toLong().coerceIn(500L, 120_000L)
                        val previews = obj.optJSONObject("previews")
                        val mp3 = previews?.optString("preview-hq-mp3")?.takeIf { it.isNotBlank() }
                            ?: previews?.optString("preview-lq-mp3")?.takeIf { it.isNotBlank() }
                            ?: continue
                        items.add(
                            RemoteAssetItem(
                                id = "freesound_$fid",
                                title = name.take(36),
                                subtitle = "Freesound • $user",
                                kind = "audio",
                                category = "SFX",
                                source = "freesound",
                                downloadUrl = mp3,
                                durationMs = durMs,
                                mimeType = "audio/mpeg"
                            )
                        )
                    }
                    RemoteLoadResult.Success(items)
                }
            }.getOrElse {
                RemoteLoadResult.Error("Freesound search failed: ${it.message ?: "network error"}")
            }
        }

    // ---- 6. Custom CDN manifest.json Loader (GitHub / jsDelivr / Cloudflare R2) ----

    suspend fun fetchCustomCdnManifest(manifestUrl: String): RemoteLoadResult<CustomCdnPack> =
        withContext(Dispatchers.IO) {
            val trimmed = manifestUrl.trim()
            if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
                return@withContext RemoteLoadResult.Error("Enter a valid https:// URL pointing to a manifest.json file.")
            }
            runCatching {
                val req = Request.Builder().url(trimmed).header("Accept", "application/json").build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Manifest fetch HTTP ${resp.code}")
                    val raw = resp.body?.string().orEmpty()
                    val items = mutableListOf<RemoteAssetItem>()
                    var packName = "Custom CDN Pack"

                    if (raw.trimStart().startsWith("[")) {
                        parseManifestItemsArray(JSONArray(raw), items)
                    } else {
                        val root = JSONObject(raw)
                        packName = root.optString("name", root.optString("title", "Custom CDN Pack"))
                            .ifBlank { "Custom CDN Pack" }
                        val arr = root.optJSONArray("items")
                            ?: root.optJSONArray("assets")
                            ?: root.optJSONArray("packs")
                            ?: JSONArray()
                        parseManifestItemsArray(arr, items)
                    }
                    if (items.isEmpty()) {
                        error("No valid asset entries found in manifest.json")
                    }
                    RemoteLoadResult.Success(CustomCdnPack(packName, trimmed, items))
                }
            }.getOrElse {
                RemoteLoadResult.Error("CDN load failed: ${it.message ?: "invalid manifest JSON"}")
            }
        }

    private fun parseManifestItemsArray(arr: JSONArray, out: MutableList<RemoteAssetItem>) {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val url = obj.optString("url", obj.optString("src")).trim()
            val type = obj.optString("type", obj.optString("kind", "sticker")).lowercase()
            if (url.isBlank() && type != "lut") continue
            val id = obj.optString("id", "cdn_${i}_${url.hashCode()}")
            val title = obj.optString("title", obj.optString("name", "CDN Item ${i + 1}"))
            val thumb = obj.optString("thumbnailUrl", obj.optString("thumbnail", obj.optString("preview")))
                .takeIf { it.isNotBlank() }
            val mime = when {
                type == "audio" || url.endsWith(".mp3", true) || url.endsWith(".m4a", true) -> "audio/mpeg"
                url.endsWith(".mp4", true) || url.endsWith(".mov", true) -> "video/mp4"
                type == "font" || url.endsWith(".ttf", true) || url.endsWith(".otf", true) -> "font/ttf"
                else -> "image/png"
            }
            out.add(
                RemoteAssetItem(
                    id = "cdn_$id",
                    title = title,
                    subtitle = obj.optString("category", type.uppercase()),
                    kind = type,
                    category = obj.optString("category", "Custom CDN"),
                    source = "cdn",
                    downloadUrl = url,
                    thumbnailUrl = thumb ?: if (mime.startsWith("image/")) url else null,
                    durationMs = obj.optLong("durationMs", 5000L).coerceIn(1000L, 60_000L),
                    mimeType = mime,
                    defaultBlend = obj.optString("blendMode", "SCREEN").uppercase(),
                    filterPresetId = obj.optString("filterPresetId").takeIf { it.isNotBlank() }
                )
            )
        }
    }

    // ---- 7. Zero-Bloat On-Demand Caching (Download once -> Local Room Index) ----

    suspend fun getOrDownloadAsset(item: RemoteAssetItem): Result<CachedAssetEntity> =
        withContext(Dispatchers.IO) {
            // 1. Check local cache first so clicked files NEVER re-download!
            val existing = cachedAssetDao.getById(item.id)
            if (existing != null && File(existing.localPath).exists() && File(existing.localPath).length() > 0L) {
                return@withContext Result.success(existing)
            }

            // 2. Download once into app-private cached_assets directory
            runCatching {
                val ext = when {
                    item.mimeType.startsWith("audio/") -> "mp3"
                    item.mimeType.startsWith("video/") -> "mp4"
                    item.mimeType.startsWith("font/") -> "ttf"
                    item.downloadUrl.endsWith(".gif", true) -> "gif"
                    item.downloadUrl.endsWith(".jpg", true) || item.downloadUrl.endsWith(".jpeg", true) -> "jpg"
                    else -> "png"
                }
                val safeName = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
                val outFile = File(cacheDir, "${safeName}.$ext")

                val req = Request.Builder().url(item.downloadUrl).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                    val stream = resp.body?.byteStream() ?: error("Empty download body")
                    FileOutputStream(outFile).use { fos ->
                        stream.copyTo(fos)
                    }
                }
                if (!outFile.exists() || outFile.length() == 0L) {
                    error("Downloaded file was empty")
                }

                val entity = CachedAssetEntity(
                    assetId = item.id,
                    title = item.title,
                    kind = item.kind,
                    category = item.category,
                    source = item.source,
                    remoteUrl = item.downloadUrl,
                    thumbnailUrl = item.thumbnailUrl,
                    localPath = outFile.absolutePath,
                    mimeType = item.mimeType,
                    cachedAt = System.currentTimeMillis()
                )
                cachedAssetDao.upsert(entity)

                // If audio, also surface automatically inside "My Saved Audio"
                if (item.kind == "audio" || item.mimeType.startsWith("audio/")) {
                    val detectedDur = probeDurationMs(outFile.absolutePath) ?: item.durationMs
                    savedAudioDao.upsert(
                        SavedAudioEntity(
                            id = item.id,
                            title = item.title,
                            artist = item.subtitle,
                            sourceLabel = item.source.replaceFirstChar { it.uppercase() },
                            localPath = outFile.absolutePath,
                            durationMs = detectedDur,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                }
                entity
            }
        }

    private fun probeDurationMs(path: String): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
