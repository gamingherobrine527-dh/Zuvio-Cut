package com.example.model

import com.example.data.VideoTemplatePreset

enum class ZuvioMainTab(val label: String) {
    HOME("Home"),
    TEMPLATES("Templates"),
    AI_LAB("AI Lab"),
    PROJECTS("Projects"),
    PROFILE("Profile")
}

enum class ProjectsSubTab(val label: String) {
    LOCAL("Local"),
    GENERATED("Generated"),
    SPACES("Spaces")
}

enum class QuickToolAction(
    val id: String,
    val label: String,
    val subtitle: String,
    val accentHex: Long
) {
    AUTO_CUT("auto_cut", "AutoCut", "Smart beat trim", 0xFFE11D48L),
    RETOUCH("retouch", "Retouch", "Skin & glow grade", 0xFFF43F5EL),
    AI_GENERATOR("ai_generator", "AI generator", "Create in AI Lab", 0xFF22D3EEL),
    PHOTO_TOOLS("photo_tools", "Photo tools", "Canvas & filters", 0xFF38BDF8L),
    AI_STORY_MAKER("ai_story_maker", "AI story maker", "Script & hooks", 0xFFA855F7L),
    SHOOT_AND_RECORD("shoot_record", "Shoot & record", "Camera or mic", 0xFFEF4444L),
    AUTO_ENHANCE("auto_enhance", "Auto enhance", "1-tap cinema pop", 0xFFF59E0BL),
    COVER_MAKER("cover_maker", "Cover maker", "9:16 reel cover", 0xFFEC4899L),
    AUTO_CAPTIONS("auto_captions", "Auto captions", "Kinetic subtitles", 0xFFFACC15L),
    AI_CLIPPER("ai_clipper", "ClipSplit", "Dual-cam split reel", 0xFF14B8A6L),
    REMOVE_BACKGROUND("remove_bg", "Remove BG", "AI + manual cutout", 0xFF22D3EEL),
    AI_PHOTO_EDITOR("ai_photo_editor", "AI photo editor", "Photo + AI overlay", 0xFF818CF8L),
    SPACE("space", "Space", "Matte & green shapes", 0xFF22C55EL),
    ADJUST_SPEED("adjust_speed", "Adjust speed", "0.25x – 4.0x ramp", 0xFFF97316L),
    MARKETING_TOOLS("marketing_tools", "Marketing tools", "Promo hooks & CTA", 0xFFE11D48L)
}

enum class GeneratedAssetType(val label: String) {
    IMAGE("Image"),
    VOICE_TTS("Voice / TTS"),
    SCRIPT_TEXT("Script / Hooks"),
    VIDEO_CLIP("AI Video Clip")
}

enum class TtsLanguageOption(val label: String, val localeTag: String) {
    ENGLISH("English", "en-US"),
    HINDI("Hindi", "hi-IN"),
    HINGLISH("Roman Hinglish", "en-IN")
}

data class GeneratedAssetItem(
    val id: String,
    val type: GeneratedAssetType,
    val title: String,
    val prompt: String,
    val aspectRatio: AspectRatioPreset,
    val localFilePath: String?,
    val textContent: String?,
    val durationMs: Long,
    val providerName: String,
    val createdAt: Long
)

data class SpaceLibraryItem(
    val id: String,
    val name: String,
    val category: String,
    val config: SpaceElementConfig,
    val sourceExtensionName: String? = null
)

enum class ExtensionEndpointKind(val label: String) {
    IMAGE("Image"),
    TEXT("Text"),
    VOICE_TTS("Voice / TTS"),
    VIDEO("Video")
}

data class ExtensionAiEndpoint(
    val id: String,
    val extensionId: String,
    val extensionName: String,
    val name: String,
    val kind: ExtensionEndpointKind,
    val url: String,
    val method: String = "POST",
    val apiKey: String = "",
    val apiKeyHeader: String = "Authorization",
    val model: String = ""
)

enum class EffectHubTab(val label: String, val key: String) {
    VIDEO("Video", "video"),
    BODY("Body", "body"),
    PHOTO("Photo", "photo"),
    AI("AI Effects", "ai")
}

data class PreviewAnimSpec(
    val kind: String = "zoomPulse",
    val accentColorArgb: Long = 0xFFE11D48L,
    val secondaryColorArgb: Long = 0xFF22D3EEL,
    val intensity: Float = 0.8f
)

data class TransitionParamMeta(
    val label: String = "Intensity",
    val min: Float = 0f,
    val max: Float = 100f,
    val defaultValue: Float = 50f,
    val step: Float = 1f,
    val unit: String = "%"
) {
    val defaultNormalized: Float
        get() = if (max > min) ((defaultValue - min) / (max - min)).coerceIn(0f, 1f) else 0.5f

    fun denormalize(normalized: Float): Float {
        val raw = min + normalized.coerceIn(0f, 1f) * (max - min)
        return if (step > 0f) kotlin.math.round(raw / step) * step else raw
    }

    fun formatValue(normalized: Float): String {
        val v = denormalize(normalized)
        return when {
            unit == "%" -> "${kotlin.math.round(v).toInt()}%"
            step >= 1f && min == kotlin.math.floor(min) -> "${kotlin.math.round(v).toInt()}"
            else -> String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
        }
    }
}

data class MasterTransitionItem(
    val id: String,
    val name: String,
    val category: String = "Trending",
    val baseType: VideoTransitionType = VideoTransitionType.CROSS_DISSOLVE,
    val defaultDurationMs: Long = 500L,
    val previewUrl: String? = null,
    val previewAnim: PreviewAnimSpec = PreviewAnimSpec(),
    val canvasFilter: String = "",
    val keyframes: List<String> = emptyList(),
    val v2Spec: TransitionV2Spec? = null,
    val sourceExtensionName: String? = null,
    val shaderEffectId: String? = null,
    val xfadeShape: String? = null,
    val paramMeta: TransitionParamMeta? = null,
    val variantChipTitle: String? = null,
    val variantOptions: List<String> = emptyList(),
    val defaultVariantIndex: Int = 0
) {
    fun toClipTransitionConfig(
        durationOverrideMs: Long? = null,
        intensityOverride: Float? = null,
        variantIndexOverride: Int? = null
    ): ClipTransitionConfig {
        val resolvedIntensity = (intensityOverride ?: paramMeta?.defaultNormalized ?: 0.5f).coerceIn(0f, 1f)
        val resolvedVariantIdx = if (variantOptions.isNotEmpty()) {
            (variantIndexOverride ?: defaultVariantIndex).coerceIn(0, variantOptions.lastIndex)
        } else 0
        return ClipTransitionConfig(
            type = baseType,
            durationMs = (durationOverrideMs ?: defaultDurationMs).coerceIn(300L, 1760L),
            customId = if (
                sourceExtensionName != null ||
                id.startsWith("tr_") ||
                v2Spec != null ||
                !shaderEffectId.isNullOrBlank() ||
                !xfadeShape.isNullOrBlank()
            ) id else null,
            customName = name,
            customCategory = category,
            customAnimKind = previewAnim.kind,
            customAccentArgb = previewAnim.accentColorArgb,
            canvasFilter = canvasFilter.ifBlank { null },
            v2Spec = v2Spec,
            shaderEffectId = shaderEffectId,
            xfadeShape = xfadeShape,
            intensity = resolvedIntensity,
            paramLabel = paramMeta?.label,
            variantIndex = resolvedVariantIdx,
            variantLabel = variantOptions.getOrNull(resolvedVariantIdx)
        )
    }
}

data class MasterEffectItem(
    val id: String,
    val name: String,
    val hubTab: EffectHubTab,
    val category: String = "Trending",
    val previewUrl: String? = null,
    val previewAnim: PreviewAnimSpec = PreviewAnimSpec(),
    val canvasFilter: String = "",
    val keyframes: List<String> = emptyList(),
    val requiresSubjectCutout: Boolean = false,
    val cutoutLayer: SubjectCutoutLayer = SubjectCutoutLayer.NONE,
    val defaultDurationMs: Long = 3500L,
    val promptTemplate: String = "",
    val sourceExtensionName: String? = null,
    val engine: String = "",
    val fxType: String = "",
    val requiresHuman: Boolean = false,
    val paramsJson: String = ""
) {
    fun toAppliedEffectConfig(
        intensityOverride: Float? = null,
        durationMsOverride: Long? = null
    ): AppliedEffectConfig {
        val needsCutout = requiresSubjectCutout || requiresHuman
        return AppliedEffectConfig(
            effectId = id,
            name = name,
            hubKind = hubTab.key,
            category = category,
            animKind = previewAnim.kind,
            accentColorArgb = previewAnim.accentColorArgb,
            secondaryColorArgb = previewAnim.secondaryColorArgb,
            canvasFilter = canvasFilter,
            intensity = (intensityOverride ?: previewAnim.intensity).coerceIn(0.1f, 1.0f),
            requiresSubjectCutout = needsCutout,
            cutoutLayer = if (needsCutout && cutoutLayer == SubjectCutoutLayer.NONE) {
                SubjectCutoutLayer.OUTLINE_EDGE
            } else cutoutLayer,
            sourceExtensionName = sourceExtensionName,
            engine = engine,
            fxType = fxType,
            durationMs = (durationMsOverride ?: defaultDurationMs).coerceIn(300L, 12000L),
            requiresHuman = requiresHuman,
            paramsJson = paramsJson
        )
    }
}

data class ExtensionCaptionPreset(
    val id: String,
    val name: String,
    val textSample: String,
    val textColorHex: Long,
    val strokeColorHex: Long,
    val highlightColorHex: Long,
    val extensionName: String,
    val language: String = "en",
    val category: String = "Kinetic Hooks",
    val activeWordStyle: ActiveWordStyle = ActiveWordStyle.PILL_BOX,
    val fontPreset: TextFontPreset = TextFontPreset.MONTSERRAT,
    val backgroundColorHex: Long = 0x00000000L,
    val glowColorHex: Long = 0x00000000L,
    val strokeWidthPx: Float = 6f,
    val fontSizeSp: Float = 54f,
    val shadowEnabled: Boolean = true,
    val karaokeEnabled: Boolean = true,
    val fadeInMs: Long = 140L,
    val fadeOutMs: Long = 140L,
    val textAnimStyle: TextAnimationStyle = TextAnimationStyle.KARAOKE_PILL,
    val previewUrl: String? = null,
    val previewAnim: PreviewAnimSpec = PreviewAnimSpec(kind = "captionPop"),
    val v1Spec: CaptionV1Spec? = null
)

data class ExtensionEffectPreset(
    val id: String,
    val name: String,
    val filterPresetId: String,
    val animationStyle: ClipAnimationStyle,
    val extensionName: String
)

data class JsonExtensionItem(
    val id: String,
    val name: String,
    val sourceUrl: String,
    val isEnabled: Boolean,
    val sizeBytes: Int,
    val captionsCount: Int,
    val effectsCount: Int,
    val spacesCount: Int,
    val aiEndpointsCount: Int,
    val lastSyncedAt: Long,
    val transitionsCount: Int = 0,
    val videoEffectsCount: Int = 0,
    val bodyEffectsCount: Int = 0,
    val photoEffectsCount: Int = 0,
    val aiEffectsCount: Int = 0,
    val captions: List<ExtensionCaptionPreset> = emptyList(),
    val effects: List<ExtensionEffectPreset> = emptyList(),
    val transitions: List<MasterTransitionItem> = emptyList(),
    val videoEffects: List<MasterEffectItem> = emptyList(),
    val bodyEffects: List<MasterEffectItem> = emptyList(),
    val photoEffects: List<MasterEffectItem> = emptyList(),
    val aiEffects: List<MasterEffectItem> = emptyList(),
    val spaces: List<SpaceLibraryItem> = emptyList(),
    val aiEndpoints: List<ExtensionAiEndpoint> = emptyList()
) {
    val totalRoutedItems: Int
        get() = transitionsCount + videoEffectsCount + bodyEffectsCount + photoEffectsCount +
            aiEffectsCount + captionsCount + spacesCount + aiEndpointsCount

    fun buildLoadedSummaryBadge(): String {
        val parts = mutableListOf<String>()
        if (transitionsCount > 0) parts += "$transitionsCount Transitions"
        if (videoEffectsCount > 0) parts += "$videoEffectsCount Video FX"
        if (bodyEffectsCount > 0) parts += "$bodyEffectsCount Body FX"
        if (photoEffectsCount > 0) parts += "$photoEffectsCount Photo FX"
        if (aiEffectsCount > 0) parts += "$aiEffectsCount AI FX"
        if (captionsCount > 0) parts += "$captionsCount Captions"
        if (spacesCount > 0) parts += "$spacesCount Spaces"
        if (aiEndpointsCount > 0) parts += "$aiEndpointsCount AI APIs"
        return if (parts.isEmpty()) "0 Items Parsed" else "${parts.joinToString(" • ")} Loaded"
    }
}

data class TemplateCollectionItem(
    val id: String,
    val name: String,
    val templateIds: Set<String>,
    val isSystemDefault: Boolean = false
)

data class FeedTemplateItem(
    val id: String,
    val title: String,
    val creatorHandle: String,
    val creatorName: String,
    val tags: List<String>,
    val durationMs: Long,
    val clipCount: Int,
    val aspectRatio: AspectRatioPreset,
    val baseLikesCount: Int,
    val isUserUploaded: Boolean = false,
    val preset: VideoTemplatePreset? = null,
    val customTimelineJson: String? = null
)

data class ClonedTemplateSlot(
    val index: Int,
    val startMs: Long,
    val durationMs: Long,
    val transitionType: VideoTransitionType,
    val transitionDurationMs: Long,
    val cutoutRecommended: Boolean,
    val beatCaption: String? = null,
    val transitionDisplayName: String = transitionType.label,
    val customAnimKind: String? = null,
    val accentArgb: Long = 0xFF06B6D4L
)

data class ClonedTemplateBlueprint(
    val sourceLabel: String,
    val parsedUrlTitle: String?,
    val referenceVideoPath: String?,
    val totalDurationMs: Long,
    val bpmEstimate: Int,
    val slots: List<ClonedTemplateSlot>,
    val zoomCount: Int,
    val flashCount: Int,
    val shakeCount: Int,
    val cutoutSlotCount: Int,
    val creatorName: String? = null,
    val extractedAudioPath: String? = null,
    val extractedAudioLabel: String? = null,
    val extractedColorGrade: ColorGradeConfig? = null,
    val colorLookLabel: String? = null
) {
    val summaryBadge: String
        get() = buildString {
            append("${slots.size} Cuts")
            val activeTransitions = slots.count { it.transitionType != VideoTransitionType.NONE }
            if (activeTransitions > 0) append(" • $activeTransitions FX Cuts")
            if (!colorLookLabel.isNullOrBlank()) append(" • $colorLookLabel")
            if (!extractedAudioPath.isNullOrBlank()) append(" • Audio Extracted")
        }
}

sealed interface AiLabUiState {
    data object Idle : AiLabUiState
    data class Loading(val statusText: String) : AiLabUiState
    data class Streaming(val partialText: String) : AiLabUiState
    data class Success(val asset: GeneratedAssetItem) : AiLabUiState
    data class Error(val message: String) : AiLabUiState
}

/**
 * Strictly local per-device BYOK AI keys (zero login, zero developer-shared key).
 */
data class UserAiKeyConfig(
    val geminiApiKey: String = "",
    val openAiApiKey: String = "",
    val customBaseUrl: String = "",
    val customModel: String = ""
) {
    val hasGeminiKey: Boolean get() = geminiApiKey.isNotBlank()
    val hasOpenAiKey: Boolean get() = openAiApiKey.isNotBlank()
    val hasAnyKey: Boolean get() = hasGeminiKey || hasOpenAiKey
}

/**
 * Represents one editable media slot inside the CapCut-style bottom Slot Selector Tray.
 */
data class TemplateSlotSpec(
    val index: Int,
    val durationMs: Long,
    val hintLabel: String,
    val cutoutRecommended: Boolean = false
)

sealed interface SlotTrayRequest {
    val title: String
    val subtitle: String
    val totalDurationMs: Long
    val slots: List<TemplateSlotSpec>
    val hasTemplateAudio: Boolean get() = false
    val templateAudioLabel: String? get() = null
    val colorLookLabel: String? get() = null

    data class FromFeedTemplate(
        val template: FeedTemplateItem,
        override val slots: List<TemplateSlotSpec>
    ) : SlotTrayRequest {
        override val title: String get() = template.title
        override val subtitle: String get() = "${template.creatorHandle} • ${template.aspectRatio.label}"
        override val totalDurationMs: Long get() = template.durationMs
    }

    data class FromClonerBlueprint(
        val blueprint: ClonedTemplateBlueprint,
        override val slots: List<TemplateSlotSpec>
    ) : SlotTrayRequest {
        override val title: String get() = blueprint.parsedUrlTitle ?: "Cloned Edit"
        override val subtitle: String get() = buildString {
            if (!blueprint.creatorName.isNullOrBlank()) {
                append(blueprint.creatorName)
                append(" • ")
            }
            append("${blueprint.bpmEstimate} BPM • ${blueprint.summaryBadge}")
        }
        override val totalDurationMs: Long get() = blueprint.totalDurationMs
        override val hasTemplateAudio: Boolean get() = !blueprint.extractedAudioPath.isNullOrBlank()
        override val templateAudioLabel: String? get() = blueprint.extractedAudioLabel
        override val colorLookLabel: String? get() = blueprint.colorLookLabel
    }
}

