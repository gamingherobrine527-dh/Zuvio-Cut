package com.example.data

import android.content.Context
import android.graphics.Color
import com.example.model.EffectHubTab
import com.example.model.MasterEffectItem
import com.example.model.PreviewAnimSpec
import com.example.model.SubjectCutoutLayer
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToLong

/**
 * Built-in local registry for the bundled "Zuvio Cut Ultimate Master Pack" (140 video effects)
 * stored at `assets/zuvio_master_video_effects.json`.
 *
 * Strictly separate from user-imported Extensions. Deduplicates by `id` and normalized `name`,
 * giving priority to the JSON master pack entries over overlapping legacy built-ins.
 */
object BundledVideoEffectsRegistry {

    const val ASSET_FILE_NAME = "zuvio_master_video_effects.json"

    @Volatile
    private var cachedPackEffects: List<MasterEffectItem>? = null

    fun normalizeName(name: String): String =
        name.trim().lowercase().replace(Regex("\\s+"), " ")

    fun loadMasterPackEffects(context: Context): List<MasterEffectItem> {
        cachedPackEffects?.let { return it }
        return synchronized(this) {
            cachedPackEffects?.let { return@synchronized it }
            val loaded = runCatching {
                val raw = context.assets.open(ASSET_FILE_NAME).bufferedReader().use { it.readText() }
                parseMasterPackJson(raw)
            }.getOrDefault(emptyList())
            cachedPackEffects = loaded
            loaded
        }
    }

    /**
     * Merges the 140 bundled master-pack video effects with Zuvio Cut's legacy built-ins.
     * Any legacy effect whose `id` or normalized `name` collides with a master-pack entry
     * (e.g. "Diamond Zoom", "Halo Blur") is cleanly replaced by the JSON definition.
     */
    fun mergedBuiltInVideoEffects(
        context: Context,
        legacyBuiltIns: List<MasterEffectItem> = MasterEffectsStarterCatalog.builtInVideoEffects
    ): List<MasterEffectItem> {
        val pack = loadMasterPackEffects(context)
        return mergeDeduplicated(masterPack = pack, legacyBuiltIns = legacyBuiltIns)
    }

    internal fun mergeDeduplicated(
        masterPack: List<MasterEffectItem>,
        legacyBuiltIns: List<MasterEffectItem>
    ): List<MasterEffectItem> {
        val seenIds = HashSet<String>()
        val seenNames = HashSet<String>()
        val result = ArrayList<MasterEffectItem>(masterPack.size + legacyBuiltIns.size)

        // Master pack entries take priority and replace any overlapping legacy entries.
        for (item in masterPack) {
            val idKey = item.id.trim().lowercase()
            val nameKey = normalizeName(item.name)
            if (idKey.isEmpty() || nameKey.isEmpty()) continue
            if (idKey in seenIds || nameKey in seenNames) continue
            seenIds.add(idKey)
            seenNames.add(nameKey)
            result.add(item)
        }

        // Preserve non-overlapping legacy built-in video effects cleanly.
        for (legacy in legacyBuiltIns) {
            val idKey = legacy.id.trim().lowercase()
            val nameKey = normalizeName(legacy.name)
            if (idKey.isEmpty() || nameKey.isEmpty()) continue
            if (idKey in seenIds || nameKey in seenNames) continue
            seenIds.add(idKey)
            seenNames.add(nameKey)
            result.add(legacy)
        }

        return result
    }

    internal fun parseMasterPackJson(rawJson: String): List<MasterEffectItem> {
        val root = JSONObject(rawJson)
        val array = root.optJSONArray("videoEffects") ?: return emptyList()
        val seenIds = HashSet<String>()
        val seenNames = HashSet<String>()
        val items = ArrayList<MasterEffectItem>(array.length())

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            val name = obj.optString("name", "").trim()
            if (id.isEmpty() || name.isEmpty()) continue

            val idKey = id.lowercase()
            val nameKey = normalizeName(name)
            if (idKey in seenIds || nameKey in seenNames) continue
            seenIds.add(idKey)
            seenNames.add(nameKey)

            val category = obj.optString("category", "Video Effects").trim().ifEmpty { "Video Effects" }
            val engine = obj.optString("engine", "canvas2d").trim().ifEmpty { "canvas2d" }
            val fxType = obj.optString("type", "").trim()
            val durationSec = obj.optDouble("duration", 1.8).coerceIn(0.3, 12.0)
            val durationMs = (durationSec * 1000.0).roundToLong()
            val requiresHuman = obj.optBoolean("requiresHuman", false) ||
                engine.equals("body-segmentation", ignoreCase = true)
            val paramsObj = obj.optJSONObject("params")
            val paramsJson = paramsObj?.toString().orEmpty()

            val (accent, secondary) = derivePalette(category, engine, fxType, paramsObj)
            val animKind = deriveAnimKind(engine, fxType)
            val intensity = deriveInitialIntensity(paramsObj)
            val canvasFilter = deriveCanvasFilter(fxType, paramsObj)

            items.add(
                MasterEffectItem(
                    id = id,
                    name = name,
                    hubTab = EffectHubTab.VIDEO,
                    category = category,
                    previewAnim = PreviewAnimSpec(
                        kind = animKind,
                        accentColorArgb = accent,
                        secondaryColorArgb = secondary,
                        intensity = intensity
                    ),
                    canvasFilter = canvasFilter,
                    requiresSubjectCutout = requiresHuman,
                    cutoutLayer = if (requiresHuman) SubjectCutoutLayer.OUTLINE_EDGE else SubjectCutoutLayer.NONE,
                    defaultDurationMs = durationMs,
                    engine = engine,
                    fxType = fxType,
                    requiresHuman = requiresHuman,
                    paramsJson = paramsJson
                )
            )
        }
        return items
    }

    private fun derivePalette(
        category: String,
        engine: String,
        fxType: String,
        params: JSONObject?
    ): Pair<Long, Long> {
        // Prefer explicit hex colors defined in JSON params
        val explicitColor = parseHexColorOrNull(params?.optString("color"))
            ?: parseHexColorOrNull(params?.optString("outlineColor"))
            ?: parseHexColorOrNull(params?.optString("glowColor"))
            ?: parseHexColorOrNull(params?.optString("strokeColor"))
            ?: parseHexColorOrNull(params?.optString("warmTint"))
            ?: parseHexColorOrNull(params?.optString("frostTint"))
        val colorsArr: JSONArray? = params?.optJSONArray("colors")
        val arrFirst = parseHexColorOrNull(colorsArr?.optString(0))
        val arrSecond = parseHexColorOrNull(colorsArr?.optString(1))

        val (catPrimary, catSecondary) = when {
            category.equals("Comics", ignoreCase = true) -> 0xFF3B82F6L to 0xFFFACC15L
            category.equals("Texture", ignoreCase = true) -> 0xFFD97706L to 0xFF92400EL
            category.equals("Screen", ignoreCase = true) -> 0xFF06B6D4L to 0xFF6366F1L
            engine == "body-segmentation" -> 0xFFFACC15L to 0xFFE11D48L
            engine == "overlay-particles" -> 0xFFF472B6L to 0xFFA78BFAL
            engine == "shader-filter" -> 0xFF22D3EEL to 0xFFA855F7L
            engine == "blend-overlay" -> 0xFFFB923CL to 0xFFF43F5EL
            engine == "ui-overlay" -> 0xFF38BDF8L to 0xFF818CF8L
            fxType.contains("flash") -> 0xFFFFFFFFL to 0xFF94A3B8L
            else -> 0xFFE11D48L to 0xFFF472B6L
        }

        val p = arrFirst ?: explicitColor ?: catPrimary
        val s = arrSecond ?: catSecondary
        return p to s
    }

    private fun deriveAnimKind(engine: String, fxType: String): String = when {
        engine == "body-segmentation" -> "neonPulse"
        fxType.contains("blur") || fxType.contains("focus") || fxType.contains("veil") -> "blurPulse"
        fxType.contains("shake") || fxType.contains("jitter") || fxType.contains("wobble") -> "shakeLoop"
        fxType.contains("swing") || fxType.contains("rock") || fxType.contains("pendulum") -> "swingLoop"
        fxType.contains("flash") || fxType.contains("flicker") || fxType.contains("blink") -> "flashPulse"
        fxType.contains("glitch") || fxType.contains("rgb") || fxType.contains("scan") || fxType.contains("crt") -> "glitchJitter"
        fxType.contains("zoom") || fxType.contains("tunnel") || fxType.contains("stretch") -> "zoomPulse"
        else -> "shimmerGlow"
    }

    private fun deriveInitialIntensity(params: JSONObject?): Float {
        if (params == null) return 0.80f
        val explicit = when {
            params.has("intensity") -> params.optDouble("intensity", 0.80)
            params.has("opacity") -> params.optDouble("opacity", 0.80)
            params.has("strength") -> params.optDouble("strength", 0.80)
            else -> 0.82
        }
        return explicit.toFloat().coerceIn(0.25f, 1.0f)
    }

    private fun deriveCanvasFilter(fxType: String, params: JSONObject?): String {
        val sepia = params?.optDouble("sepia", 0.0) ?: 0.0
        val gray = params?.optDouble("grayscale", 0.0) ?: 0.0
        val contrast = params?.optDouble("contrast", 1.0) ?: 1.0
        val sat = params?.optDouble("saturation", 1.0) ?: 1.0
        val sb = StringBuilder()
        if (gray > 0.05) sb.append("grayscale($gray) ")
        if (sepia > 0.05) sb.append("sepia($sepia) ")
        if (contrast != 1.0) sb.append("contrast($contrast) ")
        if (sat != 1.0) sb.append("saturate($sat) ")
        if (fxType == "sharpen" && contrast == 1.0) sb.append("contrast(1.18) saturate(1.12)")
        return sb.toString().trim()
    }

    private fun parseHexColorOrNull(raw: String?): Long? {
        if (raw.isNullOrBlank() || !raw.startsWith("#")) return null
        return runCatching {
            val c = Color.parseColor(raw.trim())
            (c.toLong() and 0xFFFFFFFFL)
        }.getOrNull()
    }

    /**
     * Resolves a clip effect's category bucket for the 5 strict Video Effects drawer tabs.
     * Legacy built-ins (Trending/Retro/Blur/Light/Shake/Glitch) are cleanly grouped under "Video Effects".
     */
    fun matchesVideoCategoryTab(effectCategory: String, selectedTab: String): Boolean {
        if (selectedTab.equals("All", ignoreCase = true)) return true
        if (effectCategory.equals(selectedTab, ignoreCase = true)) return true
        if (selectedTab.equals("Video Effects", ignoreCase = true)) {
            return !effectCategory.equals("Comics", ignoreCase = true) &&
                !effectCategory.equals("Texture", ignoreCase = true) &&
                !effectCategory.equals("Screen", ignoreCase = true)
        }
        return false
    }
}
