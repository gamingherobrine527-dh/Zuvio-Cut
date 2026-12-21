package com.example.data

import android.content.Context
import android.graphics.Color as AndroidColor
import com.example.model.ActiveWordStyle
import com.example.model.AspectRatioPreset
import com.example.model.ClipAnimationStyle
import com.example.model.EffectHubTab
import com.example.model.ExtensionAiEndpoint
import com.example.model.ExtensionCaptionPreset
import com.example.model.ExtensionEffectPreset
import com.example.model.ExtensionEndpointKind
import com.example.model.FeedTemplateItem
import com.example.model.GeneratedAssetItem
import com.example.model.GeneratedAssetType
import com.example.model.JsonExtensionItem
import com.example.model.MasterEffectItem
import com.example.model.MasterTransitionItem
import com.example.model.PreviewAnimSpec
import com.example.model.SpaceElementConfig
import com.example.model.SpaceLibraryItem
import com.example.model.SpaceMatteMode
import com.example.model.SpaceShapeKind
import com.example.model.SubjectCutoutLayer
import com.example.model.CaptionAnimSpecV1
import com.example.model.CaptionBackgroundV1
import com.example.model.CaptionLayoutV1
import com.example.model.CaptionShadowV1
import com.example.model.CaptionTimingV1
import com.example.model.CaptionV1Spec
import com.example.model.TemplateCollectionItem
import com.example.model.TextAnimationStyle
import com.example.model.TextFontPreset
import com.example.model.TransitionKeyframeV2
import com.example.model.TransitionV2Spec
import com.example.model.VideoProject
import com.example.model.VideoTransitionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

const val MAX_JSON_EXTENSION_BYTES = 2 * 1024 * 1024 // 2 MB strict safety limit
const val DEFAULT_COLLECTION_ALL_SAVED_ID = "collection_all_saved"

object StarterSpacesCatalog {
    val builtInSpaces: List<SpaceLibraryItem> = listOf(
        SpaceLibraryItem(
            id = "space_green_rect",
            name = "Green Screen Rect",
            category = "Green Screen",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.RECTANGLE,
                matteMode = SpaceMatteMode.GREEN_SCREEN,
                widthScale = 0.68f,
                heightScale = 0.38f,
                cornerRadiusFraction = 0.08f,
                label = "Green Screen Rect"
            )
        ),
        SpaceLibraryItem(
            id = "space_green_square",
            name = "Green Screen Square",
            category = "Green Screen",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.SQUARE,
                matteMode = SpaceMatteMode.GREEN_SCREEN,
                widthScale = 0.56f,
                heightScale = 0.56f,
                cornerRadiusFraction = 0.06f,
                label = "Green Screen Square"
            )
        ),
        SpaceLibraryItem(
            id = "space_green_circle",
            name = "Green Screen Circle",
            category = "Green Screen",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.CIRCLE,
                matteMode = SpaceMatteMode.GREEN_SCREEN,
                widthScale = 0.52f,
                heightScale = 0.52f,
                label = "Green Screen Circle"
            )
        ),
        SpaceLibraryItem(
            id = "space_green_triangle",
            name = "Green Screen Triangle",
            category = "Green Screen",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.TRIANGLE,
                matteMode = SpaceMatteMode.GREEN_SCREEN,
                widthScale = 0.58f,
                heightScale = 0.50f,
                label = "Green Screen Triangle"
            )
        ),
        SpaceLibraryItem(
            id = "space_split_h",
            name = "Horizontal Split Frame",
            category = "Split Frames",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.SPLIT_HORIZONTAL,
                matteMode = SpaceMatteMode.GREEN_SCREEN,
                widthScale = 0.92f,
                heightScale = 0.44f,
                borderWidthPx = 4f,
                borderColorArgb = 0xFFFFFFFFL,
                label = "Horizontal Split Frame"
            )
        ),
        SpaceLibraryItem(
            id = "space_split_v",
            name = "Vertical Split Frame",
            category = "Split Frames",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.SPLIT_VERTICAL,
                matteMode = SpaceMatteMode.GREEN_SCREEN,
                widthScale = 0.46f,
                heightScale = 0.88f,
                borderWidthPx = 4f,
                borderColorArgb = 0xFFFFFFFFL,
                label = "Vertical Split Frame"
            )
        ),
        SpaceLibraryItem(
            id = "space_black_rect",
            name = "Cinema Matte Bar",
            category = "Black Matte",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.RECTANGLE,
                matteMode = SpaceMatteMode.BLACK_MATTE,
                widthScale = 0.96f,
                heightScale = 0.24f,
                cornerRadiusFraction = 0.0f,
                label = "Cinema Matte Bar"
            )
        ),
        SpaceLibraryItem(
            id = "space_black_arch",
            name = "Black Matte Arch",
            category = "Black Matte",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.ARCH,
                matteMode = SpaceMatteMode.BLACK_MATTE,
                widthScale = 0.62f,
                heightScale = 0.66f,
                borderWidthPx = 3f,
                borderColorArgb = 0xFFE2E8F0L,
                label = "Black Matte Arch"
            )
        ),
        SpaceLibraryItem(
            id = "space_white_diamond",
            name = "White Matte Diamond",
            category = "White Matte",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.DIAMOND,
                matteMode = SpaceMatteMode.WHITE_MATTE,
                widthScale = 0.56f,
                heightScale = 0.56f,
                label = "White Matte Diamond"
            )
        ),
        SpaceLibraryItem(
            id = "space_white_film",
            name = "White Film Frame",
            category = "White Matte",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.FILM_STRIP,
                matteMode = SpaceMatteMode.WHITE_MATTE,
                widthScale = 0.78f,
                heightScale = 0.52f,
                borderWidthPx = 4f,
                borderColorArgb = 0xFFE11D48L,
                label = "White Film Frame"
            )
        ),
        SpaceLibraryItem(
            id = "space_green_hex",
            name = "Green Screen Hexagon",
            category = "Green Screen",
            config = SpaceElementConfig(
                shapeKind = SpaceShapeKind.HEXAGON,
                matteMode = SpaceMatteMode.GREEN_SCREEN,
                widthScale = 0.56f,
                heightScale = 0.56f,
                label = "Green Screen Hexagon"
            )
        )
    )
}

class ZuvioLocalRepository(
    private val context: Context,
    private val generatedAssetDao: GeneratedAssetDao,
    private val jsonExtensionDao: JsonExtensionDao,
    private val customTemplateDao: CustomTemplateDao,
    private val savedCollectionDao: SavedCollectionDao
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    val generatedAssets: Flow<List<GeneratedAssetItem>> = generatedAssetDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val jsonExtensions: Flow<List<JsonExtensionItem>> = jsonExtensionDao.observeAll().map { list ->
        list.map { entity -> parseExtensionEntity(entity) }
    }

    val customTemplates: Flow<List<FeedTemplateItem>> = customTemplateDao.observeAll().map { list ->
        list.map { it.toFeedTemplate() }
    }

    val savedCollections: Flow<List<TemplateCollectionItem>> = savedCollectionDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun ensureDefaultCollections() = withContext(Dispatchers.IO) {
        val existing = savedCollectionDao.observeAll().first()
        if (existing.none { it.id == DEFAULT_COLLECTION_ALL_SAVED_ID }) {
            savedCollectionDao.upsert(
                SavedCollectionEntity(
                    id = DEFAULT_COLLECTION_ALL_SAVED_ID,
                    name = "All Saved",
                    templateIdsCsv = "",
                    isSystemDefault = true,
                    createdAt = 1L
                )
            )
        }
        if (existing.size <= 1) {
            listOf("Beat Sync", "Lyrics", "3D Text").forEachIndexed { idx, label ->
                savedCollectionDao.upsert(
                    SavedCollectionEntity(
                        id = "collection_starter_${idx + 1}",
                        name = label,
                        templateIdsCsv = "",
                        isSystemDefault = false,
                        createdAt = System.currentTimeMillis() + idx
                    )
                )
            }
        }
    }

    suspend fun saveGeneratedAsset(item: GeneratedAssetItem) = withContext(Dispatchers.IO) {
        generatedAssetDao.upsert(
            GeneratedAssetEntity(
                id = item.id,
                type = item.type.name,
                title = item.title,
                prompt = item.prompt,
                aspectRatio = item.aspectRatio.name,
                localFilePath = item.localFilePath,
                textContent = item.textContent,
                durationMs = item.durationMs,
                providerName = item.providerName,
                createdAt = item.createdAt
            )
        )
    }

    suspend fun deleteGeneratedAsset(id: String) = withContext(Dispatchers.IO) {
        generatedAssetDao.deleteById(id)
    }

    suspend fun addJsonExtension(
        customName: String,
        sourceUrlOrBlank: String,
        rawJsonInput: String?
    ): Result<JsonExtensionItem> = withContext(Dispatchers.IO) {
        val cleanName = customName.trim().ifBlank { "Master Pack" }
        val normalizedUrl = normalizeExtensionUrl(sourceUrlOrBlank.trim())

        val payloadJson: String = if (!rawJsonInput.isNullOrBlank()) {
            rawJsonInput.trim()
        } else if (normalizedUrl.startsWith("http://") || normalizedUrl.startsWith("https://")) {
            val fetched = fetchJsonWithLimit(normalizedUrl)
            if (fetched.isFailure) {
                return@withContext Result.failure(fetched.exceptionOrNull() ?: IllegalStateException("Failed to fetch JSON URL"))
            }
            fetched.getOrThrow()
        } else {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid https:// Master JSON URL or paste raw JSON."))
        }

        val byteSize = payloadJson.toByteArray(Charsets.UTF_8).size
        if (byteSize > MAX_JSON_EXTENSION_BYTES) {
            return@withContext Result.failure(
                IllegalArgumentException("Extension JSON exceeds the 2 MB safety limit (${byteSize / 1024} KB).")
            )
        }

        val validated = runCatching { JSONObject(payloadJson) }
        if (validated.isFailure) {
            return@withContext Result.failure(IllegalArgumentException("Invalid JSON format. Expected a JSON object { ... }."))
        }

        val rootObj = validated.getOrNull()
        val packMetaObj = rootObj?.optJSONObject("packMeta")
        val resolvedName = if (customName.isBlank()) {
            packMetaObj?.optString("packName", "")?.trim().orEmpty()
                .ifBlank {
                    packMetaObj?.optString("packId", "")?.trim().orEmpty()
                        .takeIf { it.isNotBlank() }
                        ?.split('.', '_', '-')
                        ?.filter { it.isNotBlank() }
                        ?.joinToString(" ") { part ->
                            if (part.matches(Regex("v\\d+", RegexOption.IGNORE_CASE))) part.lowercase()
                            else part.replaceFirstChar { it.uppercaseChar() }
                        }.orEmpty()
                }
                .ifBlank { rootObj?.optString("name", "")?.trim().orEmpty() }
                .ifBlank { cleanName }
        } else cleanName

        val entity = JsonExtensionEntity(
            id = "ext_${UUID.randomUUID().toString().take(8)}",
            name = resolvedName,
            sourceUrl = normalizedUrl.ifBlank { "Local JSON Paste" },
            rawJson = payloadJson,
            isEnabled = true, // Default ON per spec
            sizeBytes = byteSize,
            lastSyncedAt = System.currentTimeMillis()
        )
        jsonExtensionDao.upsert(entity)
        Result.success(parseExtensionEntity(entity))
    }

    suspend fun refreshJsonExtension(extensionId: String): Result<JsonExtensionItem> = withContext(Dispatchers.IO) {
        val existing = jsonExtensionDao.getById(extensionId)
            ?: return@withContext Result.failure(IllegalStateException("Extension not found."))
        if (!existing.sourceUrl.startsWith("http://") && !existing.sourceUrl.startsWith("https://")) {
            return@withContext Result.success(parseExtensionEntity(existing))
        }
        val fetched = fetchJsonWithLimit(existing.sourceUrl)
        if (fetched.isFailure) {
            return@withContext Result.failure(fetched.exceptionOrNull() ?: IllegalStateException("Sync failed"))
        }
        val raw = fetched.getOrThrow()
        val byteSize = raw.toByteArray(Charsets.UTF_8).size
        if (byteSize > MAX_JSON_EXTENSION_BYTES) {
            return@withContext Result.failure(IllegalArgumentException("Remote JSON exceeds 2 MB limit."))
        }
        runCatching { JSONObject(raw) }.onFailure {
            return@withContext Result.failure(IllegalArgumentException("Synced response is not valid JSON."))
        }
        val updated = existing.copy(
            rawJson = raw,
            sizeBytes = byteSize,
            lastSyncedAt = System.currentTimeMillis()
        )
        jsonExtensionDao.upsert(updated)
        Result.success(parseExtensionEntity(updated))
    }

    suspend fun setExtensionEnabled(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        jsonExtensionDao.setEnabled(id, enabled)
    }

    suspend fun deleteJsonExtension(id: String) = withContext(Dispatchers.IO) {
        jsonExtensionDao.deleteById(id)
    }

    /**
     * Automatically removes legacy bloated transition extension packs (e.g. 188-item duplicate packs)
     * that clog the transition picker, while preserving compact custom user packs.
     */
    suspend fun purgeBloatedTransitionPacks(maxTransitionsThreshold: Int = 80): Int = withContext(Dispatchers.IO) {
        val allEntities = jsonExtensionDao.observeAll().first()
        var deleted = 0
        allEntities.forEach { entity ->
            val rawTransitionsCount = runCatching {
                JSONObject(entity.rawJson).optJSONArray("transitions")?.length() ?: 0
            }.getOrDefault(0)
            if (rawTransitionsCount >= maxTransitionsThreshold) {
                jsonExtensionDao.deleteById(entity.id)
                deleted++
            }
        }
        deleted
    }

    suspend fun createCollection(name: String): TemplateCollectionItem = withContext(Dispatchers.IO) {
        val clean = name.trim().ifBlank { "My Collection" }
        val entity = SavedCollectionEntity(
            id = "col_${UUID.randomUUID().toString().take(8)}",
            name = clean,
            templateIdsCsv = "",
            isSystemDefault = false,
            createdAt = System.currentTimeMillis()
        )
        savedCollectionDao.upsert(entity)
        entity.toDomain()
    }

    suspend fun toggleTemplateInCollection(collectionId: String, templateId: String): Boolean =
        withContext(Dispatchers.IO) {
            val entity = savedCollectionDao.getById(collectionId) ?: return@withContext false
            val current = entity.templateIdsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
            val added = if (templateId in current) {
                current.remove(templateId)
                false
            } else {
                current.add(templateId)
                true
            }
            savedCollectionDao.upsert(entity.copy(templateIdsCsv = current.joinToString(",")))
            if (added && collectionId != DEFAULT_COLLECTION_ALL_SAVED_ID) {
                // Also ensure saved inside "All Saved"
                val allSaved = savedCollectionDao.getById(DEFAULT_COLLECTION_ALL_SAVED_ID)
                if (allSaved != null) {
                    val allIds = allSaved.templateIdsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
                    if (allIds.add(templateId)) {
                        savedCollectionDao.upsert(allSaved.copy(templateIdsCsv = allIds.joinToString(",")))
                    }
                }
            }
            added
        }

    suspend fun exportProjectAsTemplateJson(
        project: VideoProject,
        creatorName: String,
        tags: List<String>,
        timelineJson: String
    ): Pair<FeedTemplateItem, String> = withContext(Dispatchers.IO) {
        val cleanHandle = "@" + creatorName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "zuviocreator" }
        val clipCount = project.timeline.tracks
            .firstOrNull { it.type == com.example.model.TrackType.VIDEO }
            ?.clips?.size?.coerceAtLeast(1) ?: 1
        val normalizedTags = tags.map { if (it.startsWith("#")) it else "#$it" }
            .ifEmpty { listOf("#ZuvioCut", "#ShortForm", "#Template") }

        val templateId = "user_tpl_${UUID.randomUUID().toString().take(8)}"
        val entity = CustomTemplateEntity(
            id = templateId,
            title = project.title,
            creatorHandle = cleanHandle,
            creatorName = creatorName,
            tagsCsv = normalizedTags.joinToString(","),
            durationMs = project.durationMs,
            clipCount = clipCount,
            aspectRatio = project.aspectRatio.name,
            timelineJson = timelineJson,
            createdAt = System.currentTimeMillis()
        )
        customTemplateDao.upsert(entity)

        val exportObj = JSONObject().apply {
            put("schema", "zuvio_cut_template_v1")
            put("id", templateId)
            put("title", entity.title)
            put("creatorHandle", entity.creatorHandle)
            put("creatorName", entity.creatorName)
            put("tags", JSONArray(normalizedTags))
            put("durationMs", entity.durationMs)
            put("clipCount", entity.clipCount)
            put("aspectRatio", entity.aspectRatio)
            put("timeline", JSONObject(timelineJson))
        }
        entity.toFeedTemplate() to exportObj.toString(2)
    }

    suspend fun importTemplateFromJson(rawJson: String, fallbackCreatorName: String): Result<FeedTemplateItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val obj = JSONObject(rawJson.trim())
                val title = obj.optString("title", obj.optString("name", "Imported JSON Template")).ifBlank { "Imported Template" }
                val creatorName = obj.optString("creatorName", fallbackCreatorName).ifBlank { fallbackCreatorName }
                val handle = obj.optString("creatorHandle", "@" + creatorName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "zuvio" })
                val tagsArr = obj.optJSONArray("tags")
                val tags = buildList {
                    if (tagsArr != null) {
                        for (i in 0 until tagsArr.length()) {
                            val t = tagsArr.optString(i).trim()
                            if (t.isNotBlank()) add(if (t.startsWith("#")) t else "#$t")
                        }
                    }
                }.ifEmpty { listOf("#Imported", "#ZuvioCut") }
                val durationMs = obj.optLong("durationMs", 8000L).coerceIn(2000L, 180_000L)
                val clipCount = obj.optInt("clipCount", 3).coerceIn(1, 20)
                val ratio = obj.optString("aspectRatio", AspectRatioPreset.RATIO_9_16.name)
                val timelineObj = obj.optJSONObject("timeline")
                val timelineJson = timelineObj?.toString() ?: ""

                val entity = CustomTemplateEntity(
                    id = "imp_tpl_${UUID.randomUUID().toString().take(8)}",
                    title = title,
                    creatorHandle = handle,
                    creatorName = creatorName,
                    tagsCsv = tags.joinToString(","),
                    durationMs = durationMs,
                    clipCount = clipCount,
                    aspectRatio = ratio,
                    timelineJson = timelineJson,
                    createdAt = System.currentTimeMillis()
                )
                customTemplateDao.upsert(entity)
                entity.toFeedTemplate()
            }
        }

    fun normalizeExtensionUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        // Convert Google Drive sharing URLs into direct download links automatically
        val fileIdMatch = Regex("""drive\.google\.com/file/d/([a-zA-Z0-9_-]+)""").find(trimmed)
            ?: Regex("""drive\.google\.com/(?:open|uc)\?.*[?&]?id=([a-zA-Z0-9_-]+)""").find(trimmed)
        if (fileIdMatch != null) {
            val id = fileIdMatch.groupValues[1]
            return "https://drive.google.com/uc?export=download&id=$id"
        }
        return trimmed
    }

    private fun fetchJsonWithLimit(url: String): Result<String> {
        return runCatching {
            val targetUrl = normalizeExtensionUrl(url)
            val request = Request.Builder()
                .url(targetUrl)
                .header("Accept", "application/json, text/plain, */*")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code} fetching extension JSON.")
                }
                val body = response.body ?: throw IllegalStateException("Empty response body.")
                val contentLength = body.contentLength()
                if (contentLength > MAX_JSON_EXTENSION_BYTES) {
                    throw IllegalArgumentException("Remote JSON file exceeds the 2 MB safety limit.")
                }
                val bytes = body.byteStream().use { input ->
                    val buf = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val read = input.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_JSON_EXTENSION_BYTES) {
                            throw IllegalArgumentException("Remote JSON stream exceeded the 2 MB safety limit.")
                        }
                        buf.write(chunk, 0, read)
                    }
                    buf.toByteArray()
                }
                String(bytes, Charsets.UTF_8)
            }
        }
    }

    private fun parseExtensionEntity(entity: JsonExtensionEntity): JsonExtensionItem {
        val captions = mutableListOf<ExtensionCaptionPreset>()
        val legacyEffects = mutableListOf<ExtensionEffectPreset>()
        val transitions = mutableListOf<MasterTransitionItem>()
        val videoEffects = mutableListOf<MasterEffectItem>()
        val bodyEffects = mutableListOf<MasterEffectItem>()
        val photoEffects = mutableListOf<MasterEffectItem>()
        val aiEffects = mutableListOf<MasterEffectItem>()
        val spaces = mutableListOf<SpaceLibraryItem>()
        val endpoints = mutableListOf<ExtensionAiEndpoint>()

        runCatching {
            val root = JSONObject(entity.rawJson)

            // 1. Parse Transitions (v1 & Schema v2 dual-layer keyframed packs) -> Main Video Track "+" Connector
            val packSchemaVersion = root.optJSONObject("packMeta")?.optInt("schemaVersion", 1) ?: 1
            val transitionsArr = root.optJSONArray("transitions")
            if (transitionsArr != null) {
                val seenIds = HashSet<String>()
                val seenNames = HashSet<String>()
                for (i in 0 until transitionsArr.length()) {
                    val o = transitionsArr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "Transition ${i + 1}").ifBlank { "Transition ${i + 1}" }
                    val itemId = o.optString("id", "${entity.id}_tr_$i").ifBlank { "${entity.id}_tr_$i" }
                    val normalizedNameKey = name.trim().lowercase()
                    if (!seenIds.add(itemId) || !seenNames.add(normalizedNameKey)) continue

                    val rawCategory = o.optString("category", "Trending").trim().ifBlank { "Trending" }
                    val itemSchemaVersion = o.optInt("schemaVersion", packSchemaVersion)
                    val v2Spec = parseTransitionV2Spec(o, itemSchemaVersion)
                    val (defaultAccent, defaultSecondary) = inferTransitionPreviewColors(name, rawCategory)
                    val previewAnim = parsePreviewAnim(
                        o = o,
                        defaultKind = inferTransitionAnimKind(name, rawCategory),
                        defaultAccent = defaultAccent,
                        defaultSecondary = defaultSecondary
                    )
                    val baseType = parseVideoTransitionType(
                        o.optString("baseType", o.optString("type", "")),
                        previewAnim.kind,
                        rawCategory
                    )
                    val parsedDurationMs = when {
                        o.has("durationSec") -> (o.optDouble("durationSec", 0.5) * 1000.0).toLong()
                        o.has("durationMs") -> o.optLong("durationMs", 500L)
                        else -> o.optLong("duration", 500L)
                    }.coerceIn(300L, 1760L)
                    val shaderEffectId = o.optString("shaderEffectId", o.optString("shaderId", "")).trim().ifBlank { null }
                    val xfadeShape = o.optString("xfade", o.optString("xfadeShape", "")).trim().ifBlank { null }
                    val paramMeta = parseTransitionParamMeta(o)
                    val (variantTitle, variantOptions, defaultVariantIdx) = parseTransitionVariants(o)
                    transitions.add(
                        MasterTransitionItem(
                            id = itemId,
                            name = name,
                            category = normalizeTransitionCategory(rawCategory, isV2 = v2Spec != null || shaderEffectId != null || xfadeShape != null),
                            baseType = baseType,
                            defaultDurationMs = parsedDurationMs,
                            previewUrl = o.optString("previewUrl", "").trim().ifBlank { null },
                            previewAnim = previewAnim,
                            canvasFilter = o.optString("canvasFilter", o.optString("filter", "")).trim(),
                            keyframes = parseStringList(o.optJSONArray("keyframes")),
                            v2Spec = v2Spec,
                            sourceExtensionName = entity.name,
                            shaderEffectId = shaderEffectId,
                            xfadeShape = xfadeShape,
                            paramMeta = paramMeta,
                            variantChipTitle = variantTitle,
                            variantOptions = variantOptions,
                            defaultVariantIndex = defaultVariantIdx
                        )
                    )
                }
            }

            // 2. Parse Video Effects -> Effects Hub: Video Effects
            val videoEffectsArr = root.optJSONArray("videoEffects")
            if (videoEffectsArr != null) {
                parseMasterEffectsArray(
                    arr = videoEffectsArr,
                    hubTab = EffectHubTab.VIDEO,
                    extensionId = entity.id,
                    extensionName = entity.name,
                    defaultCategory = "Trending",
                    defaultCutout = false,
                    out = videoEffects
                )
            }

            // Legacy "effects" array: route into both legacy list & Video Effects so nothing is lost
            val effectsArr = root.optJSONArray("effects")
            if (effectsArr != null) {
                for (i in 0 until effectsArr.length()) {
                    val o = effectsArr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "${entity.id}_fx_$i").ifBlank { "${entity.id}_fx_$i" }
                    val name = o.optString("name", "Effect ${i + 1}").ifBlank { "Effect ${i + 1}" }
                    val animStyle = runCatching {
                        ClipAnimationStyle.valueOf(o.optString("animation", "ZOOM_POP").uppercase())
                    }.getOrDefault(ClipAnimationStyle.ZOOM_POP)
                    legacyEffects.add(
                        ExtensionEffectPreset(
                            id = id,
                            name = name,
                            filterPresetId = o.optString("filter", "cinematic"),
                            animationStyle = animStyle,
                            extensionName = entity.name
                        )
                    )
                    if (videoEffectsArr == null) {
                        videoEffects.add(
                            MasterEffectItem(
                                id = id,
                                name = name,
                                hubTab = EffectHubTab.VIDEO,
                                category = o.optString("category", "Trending").ifBlank { "Trending" },
                                previewUrl = o.optString("previewUrl", "").trim().ifBlank { null },
                                previewAnim = parsePreviewAnim(o, "zoomPulse", 0xFFE11D48L, 0xFF22D3EEL),
                                canvasFilter = o.optString("canvasFilter", o.optString("filter", "")).trim(),
                                sourceExtensionName = entity.name
                            )
                        )
                    }
                }
            }

            // 3. Parse Body Effects -> Effects Hub: Body Effects (subject-cutout aware)
            val bodyEffectsArr = root.optJSONArray("bodyEffects")
            if (bodyEffectsArr != null) {
                parseMasterEffectsArray(
                    arr = bodyEffectsArr,
                    hubTab = EffectHubTab.BODY,
                    extensionId = entity.id,
                    extensionName = entity.name,
                    defaultCategory = "Trending",
                    defaultCutout = true,
                    out = bodyEffects
                )
            }

            // 4. Parse Photo Effects -> Effects Hub: Photo Effects
            val photoEffectsArr = root.optJSONArray("photoEffects")
            if (photoEffectsArr != null) {
                parseMasterEffectsArray(
                    arr = photoEffectsArr,
                    hubTab = EffectHubTab.PHOTO,
                    extensionId = entity.id,
                    extensionName = entity.name,
                    defaultCategory = "Trending",
                    defaultCutout = false,
                    out = photoEffects
                )
            }

            // 5. Parse AI Effects -> Effects Hub: AI Effects (BYOK prompt-driven)
            val aiEffectsArr = root.optJSONArray("aiEffects")
            if (aiEffectsArr != null) {
                parseMasterEffectsArray(
                    arr = aiEffectsArr,
                    hubTab = EffectHubTab.AI,
                    extensionId = entity.id,
                    extensionName = entity.name,
                    defaultCategory = "AnyVid Agent",
                    defaultCutout = false,
                    out = aiEffects
                )
            }

            // 6. Parse Captions (flat legacy & Zuvio Captions Schema v1) -> Captions Hub
            val captionsArr = root.optJSONArray("captions")
            if (captionsArr != null) {
                for (i in 0 until captionsArr.length()) {
                    val o = captionsArr.optJSONObject(i) ?: continue
                    val styleObj = o.optJSONObject("style")
                    val layoutObj = o.optJSONObject("layout")
                    val animObj = o.optJSONObject("animation")
                    val timingObj = o.optJSONObject("timing")
                    val isSchemaV1 = styleObj != null || layoutObj != null || animObj != null || timingObj != null

                    val capName = o.optString("name", "Caption ${i + 1}").ifBlank { "Caption ${i + 1}" }
                    val sample = o.optString("sample", o.optString("text", o.optString("previewText", "")))
                        .trim()
                        .ifBlank {
                            if (isSchemaV1) capName.uppercase() else "ZUVIO CUT"
                        }
                    val rawLang = o.optString("language", o.optString("lang", "")).trim()
                    val isDevanagari = sample.any { it in '\u0900'..'\u097F' } ||
                        rawLang.equals("hi", ignoreCase = true) ||
                        rawLang.contains("hindi", ignoreCase = true) ||
                        rawLang.contains("devanagari", ignoreCase = true)
                    val resolvedLang = if (rawLang.isNotBlank()) rawLang else if (isDevanagari) "hi" else "en"

                    if (isSchemaV1) {
                        val rawFont = styleObj?.optString("fontFamily", o.optString("fontPreset", "Inter"))?.trim().orEmpty()
                        val fontPreset = parseFontPreset(rawFont, isDevanagari)
                        val fontWeight = styleObj?.optInt("fontWeight", 700) ?: 700
                        val fontSizePx = styleObj?.optDouble("fontSizePx", 48.0)?.toFloat()?.coerceIn(18f, 120f) ?: 48f
                        val textColor = parseColorHex(styleObj?.optString("color", "#FFFFFF").orEmpty(), 0xFFFFFFFFL)

                        val strokeObj = styleObj?.optJSONObject("stroke")
                        val strokeColor = if (strokeObj != null) {
                            parseColorHex(strokeObj.optString("color", "#000000"), 0xFF000000L)
                        } else 0x00000000L
                        val strokeWidth = if (strokeObj != null) {
                            strokeObj.optDouble("widthPx", 6.0).toFloat().coerceIn(0f, 18f)
                        } else 0f

                        val shadowObj = styleObj?.optJSONObject("shadow")
                        val shadowSpec = if (shadowObj != null) {
                            CaptionShadowV1(
                                colorArgb = parseColorHex(shadowObj.optString("color", "rgba(0,0,0,0.6)"), 0x99000000L),
                                blurPx = shadowObj.optDouble("blurPx", 8.0).toFloat().coerceIn(0f, 32f),
                                offsetX = shadowObj.optDouble("offsetX", 0.0).toFloat(),
                                offsetY = shadowObj.optDouble("offsetY", 3.0).toFloat()
                            )
                        } else null

                        val bgObj = styleObj?.optJSONObject("background")
                        val bgSpec = if (bgObj != null) {
                            CaptionBackgroundV1(
                                colorArgb = parseColorHex(bgObj.optString("color", "#FFFFFF"), 0xFFFFFFFFL),
                                paddingPx = bgObj.optDouble("paddingPx", 14.0).toFloat().coerceIn(2f, 48f),
                                cornerRadiusPx = bgObj.optDouble("cornerRadiusPx", 10.0).toFloat().coerceIn(0f, 48f)
                            )
                        } else null

                        val maxWidthRatio = styleObj?.optDouble("maxWidthRatio", 0.8)?.toFloat()?.coerceIn(0.35f, 0.96f) ?: 0.8f
                        val align = styleObj?.optString("align", "center")?.trim()?.lowercase().orEmpty().ifBlank { "center" }

                        val layoutSpec = CaptionLayoutV1(
                            anchor = layoutObj?.optString("anchor", "bottom-center")?.trim().orEmpty().ifBlank { "bottom-center" },
                            x = layoutObj?.optDouble("x", 0.5)?.toFloat()?.coerceIn(0.05f, 0.95f) ?: 0.5f,
                            y = layoutObj?.optDouble("y", 0.85)?.toFloat()?.coerceIn(0.08f, 0.94f) ?: 0.85f,
                            safeArea = layoutObj?.optBoolean("safeArea", true) ?: true
                        )

                        val inObj = animObj?.optJSONObject("in")
                        val outObj = animObj?.optJSONObject("out")
                        val inType = inObj?.optString("type", "pop")?.trim().orEmpty().ifBlank { "pop" }
                        val inDurationMs = inObj?.optLong("durationMs", 180L)?.coerceIn(0L, 1500L) ?: 180L
                        val inEasing = inObj?.optString("easing", "ease-out")?.trim().orEmpty().ifBlank { "ease-out" }
                        val outType = outObj?.optString("type", "fade")?.trim().orEmpty().ifBlank { "fade" }
                        val outDurationMs = outObj?.optLong("durationMs", 120L)?.coerceIn(0L, 1500L) ?: 120L
                        val outEasing = outObj?.optString("easing", "ease-in")?.trim().orEmpty().ifBlank { "ease-in" }

                        val animSpec = CaptionAnimSpecV1(
                            inType = inType,
                            inDurationMs = inDurationMs,
                            inEasing = inEasing,
                            outType = outType,
                            outDurationMs = outDurationMs,
                            outEasing = outEasing
                        )

                        val timingSpec = CaptionTimingV1(
                            mode = timingObj?.optString("mode", "word")?.trim()?.lowercase().orEmpty().ifBlank { "word" },
                            minDurationMs = timingObj?.optLong("minDurationMs", 300L)?.coerceIn(100L, 5000L) ?: 300L,
                            maxCharsPerLine = timingObj?.optInt("maxCharsPerLine", 32)?.coerceIn(10, 64) ?: 32
                        )

                        val isWordHighlight = inType.equals("wordHighlight", ignoreCase = true) ||
                            inType.equals("karaoke", ignoreCase = true)
                        val highlightColor = parseColorHex(
                            styleObj?.optString("highlightColor", o.optString("highlightColor", "#E11D48")).orEmpty(),
                            0xFFE11D48L // Brand Crimson default per confirmed design
                        )
                        val activeStyle = if (isWordHighlight) {
                            ActiveWordStyle.SCALE_POP
                        } else {
                            ActiveWordStyle.PILL_BOX
                        }
                        val mappedAnimStyle = when (inType.lowercase()) {
                            "wordhighlight", "karaoke" -> TextAnimationStyle.KARAOKE_PILL
                            "pop", "scalein", "scale_in" -> TextAnimationStyle.SPRING_POP_IN
                            "slideup", "slide_up" -> TextAnimationStyle.SLIDE_UP_BLUR
                            else -> TextAnimationStyle.SPRING_POP_IN
                        }
                        val v1Spec = CaptionV1Spec(
                            schemaVersion = root.optJSONObject("packMeta")?.optInt("schemaVersion", 1) ?: 1,
                            fontWeight = fontWeight,
                            maxWidthRatio = maxWidthRatio,
                            align = align,
                            shadow = shadowSpec,
                            backgroundBox = bgSpec,
                            layout = layoutSpec,
                            animation = animSpec,
                            timing = timingSpec
                        )
                        val defaultCategory = when {
                            isDevanagari -> "हिंदी (Hindi)"
                            isWordHighlight -> "Karaoke Highlight"
                            else -> "Trending Reels"
                        }
                        captions.add(
                            ExtensionCaptionPreset(
                                id = o.optString("id", "${entity.id}_cap_$i").ifBlank { "${entity.id}_cap_$i" },
                                name = capName,
                                textSample = sample,
                                textColorHex = textColor,
                                strokeColorHex = strokeColor,
                                highlightColorHex = highlightColor,
                                extensionName = entity.name,
                                language = resolvedLang,
                                category = o.optString("category", defaultCategory).ifBlank { defaultCategory },
                                activeWordStyle = activeStyle,
                                fontPreset = fontPreset,
                                backgroundColorHex = bgSpec?.colorArgb ?: 0x00000000L,
                                glowColorHex = 0x00000000L,
                                strokeWidthPx = strokeWidth,
                                fontSizeSp = fontSizePx,
                                shadowEnabled = shadowSpec != null,
                                karaokeEnabled = isWordHighlight,
                                fadeInMs = inDurationMs,
                                fadeOutMs = outDurationMs,
                                textAnimStyle = mappedAnimStyle,
                                previewUrl = o.optString("previewUrl", "").trim().ifBlank { null },
                                previewAnim = parsePreviewAnim(o, "captionPop", highlightColor, textColor),
                                v1Spec = v1Spec
                            )
                        )
                    } else {
                        val rawFont = o.optString("fontPreset", o.optString("font", "")).trim()
                        val fontPreset = parseFontPreset(rawFont, isDevanagari)
                        val activeStyle = ActiveWordStyle.fromKey(
                            o.optString("activeWordStyle", o.optString("wordStyle", o.optString("style", "pill_box")))
                        )
                        val textColor = parseColorHex(
                            o.optString("textColor", o.optString("color", "#FFFFFF")),
                            0xFFFFFFFFL
                        )
                        val strokeColor = parseColorHex(
                            o.optString("strokeColor", o.optString("stroke", "#0A0A0C")),
                            0xFF0A0A0CL
                        )
                        val highlightColor = parseColorHex(
                            o.optString("highlightColor", o.optString("highlight", o.optString("accentColor", "#E11D48"))),
                            0xFFE11D48L
                        )
                        val bgColor = parseColorHex(
                            o.optString("backgroundColor", o.optString("background", "")),
                            0x00000000L
                        )
                        val glowColor = parseColorHex(
                            o.optString("glowColor", o.optString("glow", "")),
                            0x00000000L
                        )
                        captions.add(
                            ExtensionCaptionPreset(
                                id = o.optString("id", "${entity.id}_cap_$i").ifBlank { "${entity.id}_cap_$i" },
                                name = capName,
                                textSample = sample,
                                textColorHex = textColor,
                                strokeColorHex = strokeColor,
                                highlightColorHex = highlightColor,
                                extensionName = entity.name,
                                language = resolvedLang,
                                category = o.optString("category", if (isDevanagari) "हिंदी (Hindi)" else "Kinetic Hooks")
                                    .ifBlank { if (isDevanagari) "हिंदी (Hindi)" else "Kinetic Hooks" },
                                activeWordStyle = activeStyle,
                                fontPreset = fontPreset,
                                backgroundColorHex = bgColor,
                                glowColorHex = glowColor,
                                strokeWidthPx = o.optDouble("strokeWidth", 6.0).toFloat().coerceIn(0f, 16f),
                                previewUrl = o.optString("previewUrl", "").trim().ifBlank { null },
                                previewAnim = parsePreviewAnim(o, "captionPop", highlightColor, textColor)
                            )
                        )
                    }
                }
            }

            // 7. Parse Spaces (Green Screen / Matte Overlay Shapes) -> Projects -> Spaces & Overlay
            val spacesArr = root.optJSONArray("spaces") ?: root.optJSONArray("visualElements")
            if (spacesArr != null) {
                for (i in 0 until spacesArr.length()) {
                    val o = spacesArr.optJSONObject(i) ?: continue
                    val shape = runCatching {
                        SpaceShapeKind.valueOf(o.optString("shape", "RECTANGLE").uppercase())
                    }.getOrDefault(SpaceShapeKind.RECTANGLE)
                    val matte = runCatching {
                        SpaceMatteMode.valueOf(o.optString("matte", "GREEN_SCREEN").uppercase())
                    }.getOrDefault(SpaceMatteMode.GREEN_SCREEN)
                    val label = o.optString("name", "${shape.label} (${entity.name})")
                    spaces.add(
                        SpaceLibraryItem(
                            id = o.optString("id", "${entity.id}_sp_$i"),
                            name = label,
                            category = o.optString("category", entity.name),
                            config = SpaceElementConfig(
                                shapeKind = shape,
                                matteMode = matte,
                                widthScale = o.optDouble("widthScale", 0.60).toFloat().coerceIn(0.15f, 1.4f),
                                heightScale = o.optDouble("heightScale", 0.42).toFloat().coerceIn(0.15f, 1.4f),
                                cornerRadiusFraction = o.optDouble("cornerRadius", 0.08).toFloat().coerceIn(0f, 0.5f),
                                borderWidthPx = o.optDouble("borderWidth", 0.0).toFloat().coerceIn(0f, 20f),
                                label = label
                            ),
                            sourceExtensionName = entity.name
                        )
                    )
                }
            }

            // 8. Parse AI Endpoints (supports array "aiEndpoints" or map "ai": { "image": {...}, "text": {...}, "voice": {...}, "video": {...} })
            val aiArr = root.optJSONArray("aiEndpoints")
            if (aiArr != null) {
                for (i in 0 until aiArr.length()) {
                    val o = aiArr.optJSONObject(i) ?: continue
                    val url = o.optString("url", "").trim()
                    if (url.isBlank()) continue
                    val kind = parseEndpointKind(o.optString("kind", o.optString("type", "TEXT")))
                    endpoints.add(
                        ExtensionAiEndpoint(
                            id = o.optString("id", "${entity.id}_ai_$i"),
                            extensionId = entity.id,
                            extensionName = entity.name,
                            name = o.optString("name", "${entity.name} ${kind.label}"),
                            kind = kind,
                            url = url,
                            method = o.optString("method", "POST").uppercase(),
                            apiKey = o.optString("apiKey", o.optString("key", "")),
                            apiKeyHeader = o.optString("apiKeyHeader", "Authorization"),
                            model = o.optString("model", "")
                        )
                    )
                }
            }
            val aiMap = root.optJSONObject("ai")
            if (aiMap != null) {
                listOf(
                    "image" to ExtensionEndpointKind.IMAGE,
                    "text" to ExtensionEndpointKind.TEXT,
                    "voice" to ExtensionEndpointKind.VOICE_TTS,
                    "tts" to ExtensionEndpointKind.VOICE_TTS,
                    "video" to ExtensionEndpointKind.VIDEO
                ).forEach { (key, kind) ->
                    val o = aiMap.optJSONObject(key)
                    if (o != null) {
                        val url = o.optString("url", "").trim()
                        if (url.isNotBlank()) {
                            endpoints.add(
                                ExtensionAiEndpoint(
                                    id = "${entity.id}_ai_$key",
                                    extensionId = entity.id,
                                    extensionName = entity.name,
                                    name = o.optString("name", "${entity.name} ${kind.label}"),
                                    kind = kind,
                                    url = url,
                                    method = o.optString("method", "POST").uppercase(),
                                    apiKey = o.optString("apiKey", o.optString("key", "")),
                                    apiKeyHeader = o.optString("apiKeyHeader", "Authorization"),
                                    model = o.optString("model", "")
                                )
                            )
                        }
                    }
                }
            }
        }

        return JsonExtensionItem(
            id = entity.id,
            name = entity.name,
            sourceUrl = entity.sourceUrl,
            isEnabled = entity.isEnabled,
            sizeBytes = entity.sizeBytes,
            captionsCount = captions.size,
            effectsCount = legacyEffects.size + videoEffects.size + bodyEffects.size + photoEffects.size + aiEffects.size,
            spacesCount = spaces.size,
            aiEndpointsCount = endpoints.size,
            lastSyncedAt = entity.lastSyncedAt,
            transitionsCount = transitions.size,
            videoEffectsCount = videoEffects.size,
            bodyEffectsCount = bodyEffects.size,
            photoEffectsCount = photoEffects.size,
            aiEffectsCount = aiEffects.size,
            captions = captions,
            effects = legacyEffects,
            transitions = transitions,
            videoEffects = videoEffects,
            bodyEffects = bodyEffects,
            photoEffects = photoEffects,
            aiEffects = aiEffects,
            spaces = spaces,
            aiEndpoints = endpoints
        )
    }

    private fun parseMasterEffectsArray(
        arr: JSONArray,
        hubTab: EffectHubTab,
        extensionId: String,
        extensionName: String,
        defaultCategory: String,
        defaultCutout: Boolean,
        out: MutableList<MasterEffectItem>
    ) {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name", "${hubTab.label} FX ${i + 1}").ifBlank { "${hubTab.label} FX ${i + 1}" }
            val category = o.optString("category", defaultCategory).trim().ifBlank { defaultCategory }
            val rawCutoutLayer = o.optString("cutoutLayer", o.optString("layerMode", "")).trim()
            val parsedCutoutLayer = SubjectCutoutLayer.fromKey(rawCutoutLayer)
            val requiresCutout = if (o.has("requiresSubjectCutout")) {
                o.optBoolean("requiresSubjectCutout", defaultCutout)
            } else {
                defaultCutout || parsedCutoutLayer != SubjectCutoutLayer.NONE
            }
            val effectiveLayer = when {
                parsedCutoutLayer != SubjectCutoutLayer.NONE -> parsedCutoutLayer
                requiresCutout -> inferCutoutLayerFromName(name, category)
                else -> SubjectCutoutLayer.NONE
            }
            val defaultAnimKind = when {
                effectiveLayer == SubjectCutoutLayer.BEHIND_SUBJECT -> "cloneSpread"
                effectiveLayer == SubjectCutoutLayer.OUTLINE_EDGE -> "neonPulse"
                category.contains("shake", ignoreCase = true) -> "shakeLoop"
                category.contains("glitch", ignoreCase = true) -> "glitchJitter"
                category.contains("blur", ignoreCase = true) -> "blurPulse"
                category.contains("light", ignoreCase = true) -> "shimmerGlow"
                hubTab == EffectHubTab.PHOTO -> "zoomPulse"
                else -> "shimmerGlow"
            }
            val previewAnim = parsePreviewAnim(o, defaultAnimKind, 0xFFE11D48L, 0xFF22D3EEL)
            out.add(
                MasterEffectItem(
                    id = o.optString("id", "${extensionId}_${hubTab.key}_$i").ifBlank { "${extensionId}_${hubTab.key}_$i" },
                    name = name,
                    hubTab = hubTab,
                    category = category,
                    previewUrl = o.optString("previewUrl", "").trim().ifBlank { null },
                    previewAnim = previewAnim,
                    canvasFilter = o.optString("canvasFilter", o.optString("filter", "")).trim(),
                    keyframes = parseStringList(o.optJSONArray("keyframes")),
                    requiresSubjectCutout = requiresCutout,
                    cutoutLayer = effectiveLayer,
                    defaultDurationMs = o.optLong("durationMs", 3500L).coerceIn(800L, 15000L),
                    promptTemplate = o.optString("promptTemplate", o.optString("prompt", "")).trim(),
                    sourceExtensionName = extensionName
                )
            )
        }
    }

    private fun parsePreviewAnim(
        o: JSONObject,
        defaultKind: String,
        defaultAccent: Long,
        defaultSecondary: Long
    ): PreviewAnimSpec {
        val pa = o.optJSONObject("previewAnim")
        val kind = pa?.optString("kind", pa.optString("type", pa.optString("animation", "")))
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: o.optString("animKind", "").trim().takeIf { it.isNotBlank() }
            ?: defaultKind
        val accentStr = pa?.optString("accentColor", pa.optString("color", ""))
            ?.takeIf { it.isNotBlank() }
            ?: o.optString("accentColor", "")
        val secStr = pa?.optString("secondaryColor", "")
            ?.takeIf { it.isNotBlank() }
            ?: o.optString("secondaryColor", "")
        val intensity = pa?.optDouble("intensity", o.optDouble("intensity", 0.82))?.toFloat()?.coerceIn(0.15f, 1.0f) ?: 0.82f
        return PreviewAnimSpec(
            kind = kind,
            accentColorArgb = parseColorHex(accentStr, defaultAccent),
            secondaryColorArgb = parseColorHex(secStr, defaultSecondary),
            intensity = intensity
        )
    }

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotBlank()) add(item)
            }
        }
    }

    private fun inferCutoutLayerFromName(name: String, category: String): SubjectCutoutLayer {
        val lower = "$name $category".lowercase()
        return when {
            lower.contains("clone") || lower.contains("behind") || lower.contains("background") ||
                lower.contains("scene") || lower.contains("galaxy") || lower.contains("particle") ->
                SubjectCutoutLayer.BEHIND_SUBJECT
            lower.contains("face") || lower.contains("eye") || lower.contains("hair") ||
                lower.contains("selfie") || lower.contains("subject") || lower.contains("color pop") ->
                SubjectCutoutLayer.SUBJECT_ONLY
            else -> SubjectCutoutLayer.OUTLINE_EDGE
        }
    }

    private fun parseTransitionV2Spec(o: JSONObject, schemaVersion: Int): TransitionV2Spec? {
        val layersObj = o.optJSONObject("layers") ?: return null
        val outArr = layersObj.optJSONObject("outgoing")?.optJSONArray("keyframes")
        val inArr = layersObj.optJSONObject("incoming")?.optJSONArray("keyframes")
        val outgoing = parseTransitionV2Keyframes(outArr)
        val incoming = parseTransitionV2Keyframes(inArr)
        if (outgoing.isEmpty() && incoming.isEmpty()) return null
        val easing = o.optString("easing", "cubic-bezier(0.2,0,0,1)").trim().ifBlank { "cubic-bezier(0.2,0,0,1)" }
        val blend = o.optJSONObject("render")?.optString("blend", "normal")?.trim()?.ifBlank { "normal" } ?: "normal"
        return TransitionV2Spec(
            schemaVersion = maxOf(schemaVersion, 2),
            easing = easing,
            blend = blend,
            outgoing = outgoing,
            incoming = incoming
        )
    }

    private fun parseTransitionV2Keyframes(arr: JSONArray?): List<TransitionKeyframeV2> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val kf = arr.optJSONObject(i) ?: continue
                add(
                    TransitionKeyframeV2(
                        t = kf.optDouble("t", 0.0).toFloat().coerceIn(0f, 1f),
                        opacity = kf.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
                        scale = kf.optDouble("scale", 1.0).toFloat().coerceIn(0.05f, 4f),
                        rotateDeg = kf.optDouble("rotateDeg", 0.0).toFloat(),
                        translateX = kf.optDouble("translateX", 0.0).toFloat(),
                        translateY = kf.optDouble("translateY", 0.0).toFloat(),
                        blurPx = kf.optDouble("blurPx", 0.0).toFloat().coerceAtLeast(0f),
                        brightness = kf.optDouble("brightness", 1.0).toFloat().coerceIn(0f, 4f),
                        contrast = kf.optDouble("contrast", 1.0).toFloat().coerceIn(0f, 4f),
                        saturate = kf.optDouble("saturate", 1.0).toFloat().coerceIn(0f, 4f),
                        hueRotate = kf.optDouble("hueRotate", 0.0).toFloat()
                    )
                )
            }
        }.sortedBy { it.t }
    }

    private fun inferTransitionPreviewColors(name: String, category: String): Pair<Long, Long> {
        val lower = "$name $category".lowercase()
        return when {
            lower.contains("glitch") || lower.contains("signal") -> 0xFF06B6D4L to 0xFFE11D48L
            lower.contains("flash") || lower.contains("white") -> 0xFFF8FAFC to 0xFFFACC15L
            lower.contains("warm") || lower.contains("shimmer") || lower.contains("glow") -> 0xFFF97316L to 0xFFFACC15L
            lower.contains("zoom") || lower.contains("punch") -> 0xFFE11D48L to 0xFFFB7185L
            lower.contains("rattle") || lower.contains("shake") -> 0xFFEF4444L to 0xFFF59E0BL
            lower.contains("swipe") || lower.contains("slide") || lower.contains("wipe") -> 0xFF0EA5E9L to 0xFF6366F1L
            lower.contains("card") || lower.contains("turn") || lower.contains("flip") -> 0xFF8B5CF6L to 0xFFEC4899L
            lower.contains("blur") || lower.contains("fade") -> 0xFF38BDF8L to 0xFF818CF8L
            else -> 0xFF06B6D4L to 0xFFE11D48L
        }
    }

    private fun inferTransitionAnimKind(name: String, category: String): String {
        val lower = "$name $category".lowercase()
        return when {
            lower.contains("glitch") || lower.contains("rgb") || lower.contains("static") || lower.contains("signal") -> "glitchJitter"
            lower.contains("flash") || lower.contains("burn") || lower.contains("strobe") -> "flashPulse"
            lower.contains("shake") || lower.contains("quake") || lower.contains("rattle") -> "shakeLoop"
            lower.contains("blur") || lower.contains("whip") -> "blurPulse"
            lower.contains("card") || lower.contains("turn") || lower.contains("flip") -> "cardTurn"
            lower.contains("swipe") || lower.contains("slide") || lower.contains("wipe") || lower.contains("swing") || lower.contains("3d") -> "swingLoop"
            lower.contains("neon") || lower.contains("glow") || lower.contains("shimmer") -> "shimmerGlow"
            lower.contains("zoom") || lower.contains("pull") || lower.contains("punch") -> "zoomPulse"
            else -> "shimmerGlow"
        }
    }

    private fun parseTransitionParamMeta(o: JSONObject): com.example.model.TransitionParamMeta? {
        val paramsArr = o.optJSONArray("params") ?: return null
        for (i in 0 until paramsArr.length()) {
            val p = paramsArr.optJSONObject(i) ?: continue
            val type = p.optString("type", "").lowercase()
            if (type == "enum") continue
            return com.example.model.TransitionParamMeta(
                label = p.optString("label", "Intensity").ifBlank { "Intensity" },
                min = p.optDouble("min", 0.0).toFloat(),
                max = p.optDouble("max", 100.0).toFloat(),
                defaultValue = p.optDouble("default", 50.0).toFloat(),
                step = p.optDouble("step", 1.0).toFloat().coerceAtLeast(0.01f),
                unit = p.optString("unit", "%")
            )
        }
        return null
    }

    private fun parseTransitionVariants(o: JSONObject): Triple<String?, List<String>, Int> {
        val paramsArr = o.optJSONArray("params") ?: return Triple(null, emptyList(), 0)
        for (i in 0 until paramsArr.length()) {
            val p = paramsArr.optJSONObject(i) ?: continue
            if (p.optString("type", "").lowercase() == "enum") {
                val labels = parseStringList(p.optJSONArray("labels"))
                if (labels.isNotEmpty()) {
                    val title = p.optString("label", "Mode").ifBlank { "Mode" }
                    val defIdx = p.optInt("default", 0).coerceIn(0, labels.lastIndex)
                    return Triple(title, labels, defIdx)
                }
            }
        }
        return Triple(null, emptyList(), 0)
    }

    private fun normalizeTransitionCategory(raw: String, isV2: Boolean = false): String {
        val clean = raw.trim()
        val lower = clean.lowercase()
        if (isV2 && clean.isNotBlank()) {
            return when (lower) {
                "fade", "basic", "dissolve" -> "Fade"
                "zoom" -> "Zoom"
                "glow" -> "Glow"
                "flash" -> "Flash"
                "motion", "slide" -> "Motion"
                "glitch" -> "Glitch"
                "wipe" -> "Wipe"
                "mask" -> "Mask"
                "3d" -> "3D"
                "spin" -> "Spin"
                "distort", "distortion" -> "Distort"
                "light" -> "Light"
                "camera" -> "Camera"
                else -> clean.replaceFirstChar { it.uppercaseChar() }
            }
        }
        return when {
            lower.contains("glitch") -> "Glitch"
            lower.contains("distort") || lower.contains("warp") || lower.contains("ripple") || lower.contains("wave") -> "Distort"
            lower.contains("camera") || lower.contains("shake") -> "Camera"
            lower.contains("mask") || lower.contains("heart") || lower.contains("star") || lower.contains("diamond") -> "Mask"
            lower.contains("spin") || lower.contains("roll") || lower.contains("swirl") -> "Spin"
            lower.contains("3d") || lower.contains("cube") -> "3D"
            lower.contains("light") || lower.contains("burn") || lower.contains("leak") -> "Light"
            lower.contains("wipe") || lower.contains("blind") || lower.contains("door") -> "Wipe"
            lower.contains("slide") || lower.contains("push") || lower.contains("motion") -> "Motion"
            lower.contains("zoom") -> "Zoom"
            lower.contains("flash") -> "Flash"
            lower.contains("fade") || lower.contains("basic") || lower.contains("dissolve") -> "Fade"
            else -> "Fade"
        }
    }

    private fun parseVideoTransitionType(raw: String, animKind: String, category: String): VideoTransitionType {
        val upper = raw.trim().uppercase().replace("-", "_").replace(" ", "_")
        runCatching { return VideoTransitionType.valueOf(upper) }
        val hint = "$upper $animKind $category".lowercase()
        return when {
            hint.contains("white") || hint.contains("flash") -> VideoTransitionType.WHITE_FLASH
            hint.contains("black") || hint.contains("dip") -> VideoTransitionType.BLACK_DIP
            hint.contains("slide_left") || hint.contains("push_l") -> VideoTransitionType.SLIDE_LEFT
            hint.contains("slide_right") || hint.contains("push_r") -> VideoTransitionType.SLIDE_RIGHT
            hint.contains("zoom_out") || hint.contains("pull_out") -> VideoTransitionType.ZOOM_OUT
            hint.contains("zoom") || hint.contains("pull") -> VideoTransitionType.ZOOM_IN
            hint.contains("whip") || hint.contains("blur") || hint.contains("glitch") || hint.contains("shake") -> VideoTransitionType.WHIP_BLUR
            hint.contains("fade") -> VideoTransitionType.FADE_IN_OUT
            else -> VideoTransitionType.CROSS_DISSOLVE
        }
    }

    private fun parseFontPreset(raw: String, isDevanagari: Boolean): TextFontPreset {
        if (isDevanagari) return TextFontPreset.NOTO_DEVANAGARI
        val clean = raw.lowercase()
        return when {
            clean.contains("devanagari") || clean.contains("noto") || clean.contains("hindi") -> TextFontPreset.NOTO_DEVANAGARI
            clean.contains("inter") -> TextFontPreset.INTER
            clean.contains("bebas") -> TextFontPreset.BEBAS_NEUE
            clean.contains("anton") -> TextFontPreset.ANTON
            clean.contains("poppins") -> TextFontPreset.POPPINS
            clean.contains("syne") -> TextFontPreset.SYNE
            clean.contains("outfit") -> TextFontPreset.OUTFIT_BOLD
            clean.contains("playfair") || clean.contains("serif") -> TextFontPreset.PLAYFAIR_DISPLAY
            clean.contains("mono") || clean.contains("jetbrains") -> TextFontPreset.JETBRAINS_MONO
            else -> TextFontPreset.MONTSERRAT
        }
    }

    private fun parseEndpointKind(raw: String): ExtensionEndpointKind = when (raw.trim().uppercase()) {
        "IMAGE", "IMG", "PHOTO" -> ExtensionEndpointKind.IMAGE
        "VOICE", "TTS", "AUDIO", "VOICE_TTS" -> ExtensionEndpointKind.VOICE_TTS
        "VIDEO", "VID", "CLIP" -> ExtensionEndpointKind.VIDEO
        else -> ExtensionEndpointKind.TEXT
    }

    private fun parseColorHex(hex: String, fallback: Long): Long {
        val clean = hex.trim()
        if (clean.isBlank()) return fallback
        // Support CSS rgba(r, g, b, a) and rgb(r, g, b) notation (e.g., "rgba(0,0,0,0.6)")
        if (clean.startsWith("rgb", ignoreCase = true)) {
            val parts = clean.substringAfter("(").substringBefore(")").split(",").mapNotNull { it.trim().toFloatOrNull() }
            if (parts.size >= 3) {
                val r = parts[0].toInt().coerceIn(0, 255)
                val g = parts[1].toInt().coerceIn(0, 255)
                val b = parts[2].toInt().coerceIn(0, 255)
                val a = if (parts.size >= 4) {
                    val rawA = parts[3]
                    (if (rawA <= 1f) (rawA * 255f).toInt() else rawA.toInt()).coerceIn(0, 255)
                } else 255
                return AndroidColor.argb(a, r, g, b).toLong() and 0xFFFFFFFFL
            }
        }
        return runCatching { AndroidColor.parseColor(clean).toLong() and 0xFFFFFFFFL }.getOrDefault(fallback)
    }

    private fun GeneratedAssetEntity.toDomain(): GeneratedAssetItem = GeneratedAssetItem(
        id = id,
        type = runCatching { GeneratedAssetType.valueOf(type) }.getOrDefault(GeneratedAssetType.SCRIPT_TEXT),
        title = title,
        prompt = prompt,
        aspectRatio = runCatching { AspectRatioPreset.valueOf(aspectRatio) }.getOrDefault(AspectRatioPreset.RATIO_9_16),
        localFilePath = localFilePath,
        textContent = textContent,
        durationMs = durationMs,
        providerName = providerName,
        createdAt = createdAt
    )

    private fun CustomTemplateEntity.toFeedTemplate(): FeedTemplateItem = FeedTemplateItem(
        id = id,
        title = title,
        creatorHandle = creatorHandle,
        creatorName = creatorName,
        tags = tagsCsv.split(",").filter { it.isNotBlank() },
        durationMs = durationMs,
        clipCount = clipCount,
        aspectRatio = runCatching { AspectRatioPreset.valueOf(aspectRatio) }.getOrDefault(AspectRatioPreset.RATIO_9_16),
        baseLikesCount = 1,
        isUserUploaded = true,
        preset = null,
        customTimelineJson = timelineJson
    )

    private fun SavedCollectionEntity.toDomain(): TemplateCollectionItem = TemplateCollectionItem(
        id = id,
        name = name,
        templateIds = templateIdsCsv.split(",").filter { it.isNotBlank() }.toSet(),
        isSystemDefault = isSystemDefault
    )
}
