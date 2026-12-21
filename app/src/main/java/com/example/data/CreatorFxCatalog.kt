package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.model.AppliedEffectConfig
import com.example.model.EffectHubTab
import com.example.model.MasterEffectItem
import com.example.model.PreviewAnimSpec
import com.example.model.SubjectCutoutLayer
import org.json.JSONObject

/**
 * Metadata and built-in definitions for Zuvio Cut's 5 Creator FX Tools:
 * Matchcut, Tonekit, Gridfx, TriggerWave, and Retroman.
 *
 * Pure offline procedural tools using engine = "creator-fx" — zero external APIs,
 * zero heavy media assets, zero PRO paywalls.
 */
object CreatorFxCatalog {

    const val ENGINE_ID = "creator-fx"

    const val FX_MATCHCUT = "matchcut"
    const val FX_TONEKIT = "tonekit"
    const val FX_GRIDFX = "gridfx"
    const val FX_TRIGGERWAVE = "triggerwave"
    const val FX_RETROMAN = "retroman"

    data class CreatorFxSpec(
        val id: String,
        val name: String,
        val subtitle: String,
        val fxType: String,
        val accentHex: Long,
        val secondaryHex: Long,
        val defaultDurationMs: Long,
        val defaultParamsJson: String
    ) {
        fun toMasterEffectItem(hubTab: EffectHubTab = EffectHubTab.VIDEO): MasterEffectItem =
            MasterEffectItem(
                id = id,
                name = name,
                hubTab = hubTab,
                category = "Creator FX",
                previewAnim = PreviewAnimSpec(
                    kind = when (fxType) {
                        FX_TRIGGERWAVE -> "zoomPulse"
                        FX_RETROMAN -> "glitchJitter"
                        FX_TONEKIT -> "shimmerGlow"
                        FX_GRIDFX -> "flashPulse"
                        else -> "shakeLoop"
                    },
                    accentColorArgb = accentHex,
                    secondaryColorArgb = secondaryHex,
                    intensity = 0.85f
                ),
                requiresSubjectCutout = false,
                cutoutLayer = SubjectCutoutLayer.NONE,
                defaultDurationMs = defaultDurationMs,
                engine = ENGINE_ID,
                fxType = fxType,
                requiresHuman = false,
                paramsJson = defaultParamsJson
            )
    }

    val tools: List<CreatorFxSpec> = listOf(
        CreatorFxSpec(
            id = "creator_fx_matchcut",
            name = "Matchcut",
            subtitle = "Cutout Word Flash",
            fxType = FX_MATCHCUT,
            accentHex = 0xFFF59E0BL, // Amber
            secondaryHex = 0xFFFACC15L, // Yellow
            defaultDurationMs = 2400L,
            defaultParamsJson = """{"text":"CUT!","highlightColor":"#FACC15","stepFps":8,"opacity":0.92}"""
        ),
        CreatorFxSpec(
            id = "creator_fx_tonekit",
            name = "Tonekit",
            subtitle = "Comic Dots",
            fxType = FX_TONEKIT,
            accentHex = 0xFF8B5CF6L, // Violet
            secondaryHex = 0xFFC084FCL, // Soft Purple
            defaultDurationMs = 2400L,
            defaultParamsJson = """{"dotSize":10,"contrast":1.25,"dotAngle":25,"blendOpacity":0.85}"""
        ),
        CreatorFxSpec(
            id = "creator_fx_gridfx",
            name = "Gridfx",
            subtitle = "Mosaic Distort",
            fxType = FX_GRIDFX,
            accentHex = 0xFF06B6D4L, // Cyan
            secondaryHex = 0xFF38BDF8L, // Sky
            defaultDurationMs = 2200L,
            defaultParamsJson = """{"gridCount":5,"borderWidth":2.0,"distortion":0.35,"tintColor":"#06B6D4"}"""
        ),
        CreatorFxSpec(
            id = "creator_fx_triggerwave",
            name = "TriggerWave",
            subtitle = "Beat Reactive",
            fxType = FX_TRIGGERWAVE,
            accentHex = 0xFF10B981L, // Emerald
            secondaryHex = 0xFF34D399L, // Bright Green
            defaultDurationMs = 3000L,
            defaultParamsJson = """{"mode":"pulse","sensitivity":0.65,"intensity":0.82}"""
        ),
        CreatorFxSpec(
            id = "creator_fx_retroman",
            name = "Retroman",
            subtitle = "CRT & Film",
            fxType = FX_RETROMAN,
            accentHex = 0xFFF43F5EL, // Rose
            secondaryHex = 0xFFFB923CL, // Orange
            defaultDurationMs = 2600L,
            defaultParamsJson = """{"scanlineStrength":0.55,"rgbSplit":5.0,"grainAmount":0.42,"warmthFade":0.48}"""
        )
    )

    val matchcutSwatches: List<Pair<String, Color>> = listOf(
        "#FACC15" to Color(0xFFFACC15),
        "#FEF08A" to Color(0xFFFEF08A),
        "#FB923C" to Color(0xFFFB923C),
        "#F43F5E" to Color(0xFFF43F5E),
        "#38BDF8" to Color(0xFF38BDF8),
        "#FFFFFF" to Color(0xFFFFFFFF)
    )

    val gridfxSwatches: List<Pair<String, Color>> = listOf(
        "#06B6D4" to Color(0xFF06B6D4),
        "#38BDF8" to Color(0xFF38BDF8),
        "#8B5CF6" to Color(0xFF8B5CF6),
        "#EC4899" to Color(0xFFEC4899),
        "#10B981" to Color(0xFF10B981),
        "#FACC15" to Color(0xFFFACC15)
    )

    val triggerWaveModes: List<Pair<String, String>> = listOf(
        "pulse" to "Pulse",
        "zoom" to "Zoom",
        "flash" to "Flash",
        "wave" to "Wave"
    )

    fun isCreatorFx(effect: AppliedEffectConfig?): Boolean =
        effect != null && effect.engine.equals(ENGINE_ID, ignoreCase = true)

    fun specForEffect(effect: AppliedEffectConfig?): CreatorFxSpec? {
        if (!isCreatorFx(effect)) return null
        val fxType = effect?.fxType?.lowercase().orEmpty()
        return tools.firstOrNull { it.fxType == fxType }
    }

    fun parseParams(raw: String?): JSONObject {
        if (raw.isNullOrBlank()) return JSONObject()
        return runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
    }

    fun patchString(raw: String, key: String, value: String): String {
        val obj = parseParams(raw)
        obj.put(key, value)
        return obj.toString()
    }

    fun patchFloat(raw: String, key: String, value: Float): String {
        val obj = parseParams(raw)
        obj.put(key, value.toDouble())
        return obj.toString()
    }

    fun patchInt(raw: String, key: String, value: Int): String {
        val obj = parseParams(raw)
        obj.put(key, value)
        return obj.toString()
    }
}
