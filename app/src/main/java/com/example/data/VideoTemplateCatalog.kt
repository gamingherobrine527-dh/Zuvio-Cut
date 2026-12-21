package com.example.data

import android.content.Context
import android.graphics.Color as AndroidColor
import com.example.R
import com.example.model.AnimatedStickerType
import com.example.model.AspectRatioPreset
import com.example.model.BlendModeOption
import com.example.model.ClipAnimationConfig
import com.example.model.ClipAnimationStyle
import com.example.model.ClipFadeConfig
import com.example.model.ClipTransform
import com.example.model.ColorGradeConfig
import com.example.model.DemoSceneId
import com.example.model.MediaSourceType
import com.example.model.MotionOverlayPreset
import com.example.model.ProjectTimeline
import com.example.model.TextFontPreset
import com.example.model.TextOverlayConfig
import com.example.model.TimelineClip
import com.example.model.TimelineTrack
import com.example.model.TrackType
import org.json.JSONArray
import java.util.UUID

data class VideoTemplatePreset(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val durationMs: Long,
    val clipCount: Int,
    val aspectRatio: AspectRatioPreset,
    val accentStartArgb: Long,
    val accentEndArgb: Long,
    val demoSceneId: DemoSceneId,
    val filterPresetId: String,
    val inAnim: ClipAnimationStyle,
    val comboAnim: ClipAnimationStyle,
    val overlayPreset: MotionOverlayPreset?,
    val overlayBlend: BlendModeOption,
    val stickerType: AnimatedStickerType?,
    val captionLines: List<String>,
    val karaoke: Boolean = false
)

object VideoTemplateCatalog {
    val categories = listOf(
        "For You",
        "Lyrics",
        "Memes",
        "Intro",
        "Outro",
        "New Year",
        "Vlog",
        "Saved"
    )

    @Volatile
    private var cached: List<VideoTemplatePreset>? = null

    fun load(context: Context): List<VideoTemplatePreset> {
        cached?.let { return it }
        val json = runCatching {
            context.resources.openRawResource(R.raw.video_templates)
                .bufferedReader().use { it.readText() }
        }.getOrDefault("[]")

        val list = mutableListOf<VideoTemplatePreset>()
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val captionsArr = obj.optJSONArray("captionLines") ?: JSONArray()
                val captions = buildList {
                    for (c in 0 until captionsArr.length()) {
                        val line = captionsArr.optString(c)
                        if (line.isNotBlank()) add(line)
                    }
                }
                list.add(
                    VideoTemplatePreset(
                        id = obj.optString("id", "tpl_$i"),
                        name = obj.optString("name", "Template ${i + 1}"),
                        category = obj.optString("category", "For You"),
                        description = obj.optString("description", ""),
                        durationMs = obj.optLong("durationMs", 8000L),
                        clipCount = obj.optInt("clipCount", 1).coerceIn(1, 8),
                        aspectRatio = runCatching {
                            AspectRatioPreset.valueOf(obj.optString("aspectRatio", "RATIO_9_16"))
                        }.getOrDefault(AspectRatioPreset.RATIO_9_16),
                        accentStartArgb = parseHex(obj.optString("accentStartHex", "#4A8FD2"), 0xFF4A8FD2L),
                        accentEndArgb = parseHex(obj.optString("accentEndHex", "#E86FA5"), 0xFFE86FA5L),
                        demoSceneId = runCatching {
                            DemoSceneId.valueOf(obj.optString("demoSceneId", "SUNSET_PORTRAIT"))
                        }.getOrDefault(DemoSceneId.SUNSET_PORTRAIT),
                        filterPresetId = obj.optString("filterPresetId", "original"),
                        inAnim = runCatching {
                            ClipAnimationStyle.valueOf(obj.optString("inAnim", "ZOOM_POP"))
                        }.getOrDefault(ClipAnimationStyle.ZOOM_POP),
                        comboAnim = runCatching {
                            ClipAnimationStyle.valueOf(obj.optString("comboAnim", "NONE"))
                        }.getOrDefault(ClipAnimationStyle.NONE),
                        overlayPreset = obj.optString("overlayPreset").takeIf { it.isNotBlank() }?.let {
                            runCatching { MotionOverlayPreset.valueOf(it) }.getOrNull()
                        },
                        overlayBlend = runCatching {
                            BlendModeOption.valueOf(obj.optString("overlayBlend", "SCREEN"))
                        }.getOrDefault(BlendModeOption.SCREEN),
                        stickerType = obj.optString("stickerType").takeIf { it.isNotBlank() }?.let {
                            runCatching { AnimatedStickerType.valueOf(it) }.getOrNull()
                        },
                        captionLines = captions,
                        karaoke = obj.optBoolean("karaoke", false)
                    )
                )
            }
        }
        cached = list
        return list
    }

    /**
     * Builds a standalone multi-track timeline for live animated template previews and
     * for starting a brand-new project directly from the Dashboard Templates tab.
     */
    fun buildStandaloneTimeline(preset: VideoTemplatePreset): ProjectTimeline {
        val base = ProjectTimeline(
            aspectRatio = preset.aspectRatio,
            tracks = listOf(
                TimelineTrack(id = "track_video", type = TrackType.VIDEO, name = "Main Video", zOrder = 0),
                TimelineTrack(id = "track_text", type = TrackType.TEXT, name = "Text & Lyrics", zOrder = 1),
                TimelineTrack(id = "track_overlay", type = TrackType.OVERLAY, name = "Cutout / Overlays", zOrder = 2),
                TimelineTrack(id = "track_audio", type = TrackType.AUDIO, name = "Audio & SFX", zOrder = 3)
            )
        )
        return applyTemplateToTimeline(base, preset, replaceExistingTemplate = true)
    }

    /**
     * Populates the multi-track timeline with clips tagged by `appliedTemplateId = preset.id`.
     * Preserves any user-imported footage on the Main Video track while styling it with the
     * template's color grade & animations, or inserts multi-clip demo slots if Main Video is empty.
     */
    fun applyTemplateToTimeline(
        existing: ProjectTimeline,
        preset: VideoTemplatePreset,
        replaceExistingTemplate: Boolean = true
    ): ProjectTimeline {
        var working = if (replaceExistingTemplate && existing.activeTemplateId != null) {
            stripTemplateFromTimeline(existing)
        } else existing

        val grade: ColorGradeConfig = FilterPresetCatalog.presets
            .firstOrNull { it.id == preset.filterPresetId }?.grade
            ?: ColorGradeConfig()

        val animCfg = ClipAnimationConfig(
            inStyle = preset.inAnim,
            inDurationMs = 550L,
            outStyle = ClipAnimationStyle.FADE,
            outDurationMs = 450L,
            comboStyle = preset.comboAnim,
            comboDurationMs = 1100L
        )

        val videoTrack = working.tracks.firstOrNull { it.type == TrackType.VIDEO }
        val hasUserVideoClips = videoTrack?.clips?.any { it.appliedTemplateId == null } == true

        val clipSpan = (preset.durationMs / preset.clipCount.coerceAtLeast(1)).coerceAtLeast(1500L)
        val sceneCycle = listOf(
            preset.demoSceneId,
            DemoSceneId.NEON_WAVE,
            DemoSceneId.DREAMY_PASTEL,
            DemoSceneId.SUNSET_PORTRAIT
        )

        val updatedTracks = working.tracks.map { track ->
            when (track.type) {
                TrackType.VIDEO -> {
                    if (hasUserVideoClips) {
                        // Preserve user's own clips and enhance them with template grade & animation
                        track.copy(
                            clips = track.clips.map { c ->
                                c.copy(colorGrade = grade, animation = animCfg)
                            }
                        )
                    } else {
                        val generated = (0 until preset.clipCount).map { idx ->
                            val scene = sceneCycle[idx % sceneCycle.size]
                            TimelineClip(
                                id = "tpl_v_${UUID.randomUUID().toString().take(6)}",
                                title = "${preset.name} • Clip ${idx + 1}",
                                sourceType = MediaSourceType.DEMO_SCENE,
                                demoSceneId = scene,
                                startMs = idx * clipSpan,
                                durationMs = clipSpan,
                                sourceDurationMs = clipSpan,
                                appliedTemplateId = preset.id,
                                animation = animCfg,
                                fades = ClipFadeConfig(videoFadeInMs = 350L, videoFadeOutMs = 350L),
                                colorGrade = grade
                            )
                        }
                        track.copy(clips = generated, isVisible = true, isCollapsed = false)
                    }
                }

                TrackType.TEXT -> {
                    val lines = preset.captionLines.ifEmpty { listOf(preset.name.uppercase()) }
                    val lineSpan = (preset.durationMs / lines.size).coerceAtLeast(1400L)
                    val newCaptions = lines.mapIndexed { idx, line ->
                        TimelineClip(
                            id = "tpl_t_${UUID.randomUUID().toString().take(6)}",
                            title = line.take(18),
                            sourceType = MediaSourceType.TEXT_ONLY,
                            startMs = idx * lineSpan + 150L,
                            durationMs = (lineSpan - 200L).coerceAtLeast(1000L),
                            sourceDurationMs = lineSpan,
                            appliedTemplateId = preset.id,
                            transform = ClipTransform(offsetY = if (preset.category == "Memes") -0.26f else 0.08f),
                            animation = ClipAnimationConfig(
                                inStyle = if (preset.category == "Memes") ClipAnimationStyle.ZOOM_POP else ClipAnimationStyle.SLIDE_UP,
                                inDurationMs = 380L
                            ),
                            textConfig = TextOverlayConfig(
                                text = line,
                                fontPreset = when (preset.category) {
                                    "Lyrics" -> TextFontPreset.MONTSERRAT
                                    "Intro", "Outro" -> TextFontPreset.SYNE
                                    "Memes" -> TextFontPreset.ANTON
                                    else -> TextFontPreset.BEBAS_NEUE
                                },
                                fontSizeSp = if (preset.karaoke) 44f else 56f,
                                textColorArgb = 0xFFFFFFFFL,
                                strokeColorArgb = 0xFF0F172AL,
                                strokeWidthPx = 6f,
                                glowColorArgb = preset.accentEndArgb,
                                glowRadiusPx = if (preset.category == "Lyrics") 14f else 6f,
                                extrude3dDepthPx = if (preset.category == "Memes" || preset.id.contains("3d")) 6f else 0f,
                                extrude3dColorArgb = 0xFF0F172AL,
                                karaokeEnabled = preset.karaoke,
                                karaokeHighlightArgb = preset.accentEndArgb,
                                karaokeTextArgb = 0xFFFFFFFFL,
                                fadeInMs = 200L,
                                fadeOutMs = 200L
                            )
                        )
                    }
                    track.copy(
                        clips = (track.clips + newCaptions).sortedBy { it.startMs },
                        isVisible = true,
                        isCollapsed = false
                    )
                }

                TrackType.OVERLAY -> {
                    val extras = mutableListOf<TimelineClip>()
                    preset.overlayPreset?.let { ov ->
                        extras.add(
                            TimelineClip(
                                id = "tpl_ov_${UUID.randomUUID().toString().take(6)}",
                                title = ov.label,
                                sourceType = MediaSourceType.MOTION_OVERLAY,
                                motionOverlayPreset = ov,
                                blendMode = preset.overlayBlend,
                                opacity = if (preset.overlayBlend == BlendModeOption.MULTIPLY) 0.55f else 0.78f,
                                startMs = 0L,
                                durationMs = preset.durationMs,
                                sourceDurationMs = preset.durationMs,
                                appliedTemplateId = preset.id
                            )
                        )
                    }
                    preset.stickerType?.let { st ->
                        extras.add(
                            TimelineClip(
                                id = "tpl_st_${UUID.randomUUID().toString().take(6)}",
                                title = st.label,
                                sourceType = MediaSourceType.ANIMATED_STICKER,
                                stickerType = st,
                                startMs = 400L,
                                durationMs = (preset.durationMs - 600L).coerceAtLeast(2500L),
                                sourceDurationMs = preset.durationMs,
                                transform = ClipTransform(scale = 0.75f, offsetX = 0.24f, offsetY = -0.28f),
                                appliedTemplateId = preset.id
                            )
                        )
                    }
                    track.copy(
                        clips = (track.clips + extras).sortedBy { it.startMs },
                        isVisible = true,
                        isCollapsed = false
                    )
                }

                TrackType.AUDIO -> {
                    val hasAudio = track.clips.isNotEmpty()
                    if (hasAudio) track
                    else track.copy(
                        clips = listOf(
                            TimelineClip(
                                id = "tpl_aud_${UUID.randomUUID().toString().take(6)}",
                                title = "${preset.name} Beat",
                                sourceType = MediaSourceType.DEMO_AUDIO,
                                startMs = 0L,
                                durationMs = preset.durationMs,
                                sourceDurationMs = preset.durationMs,
                                volume = 0.9f,
                                fades = ClipFadeConfig(audioFadeInMs = 400L, audioFadeOutMs = 600L),
                                appliedTemplateId = preset.id
                            )
                        )
                    )
                }
            }
        }

        return working.copy(
            aspectRatio = preset.aspectRatio,
            tracks = updatedTracks,
            activeTemplateId = preset.id,
            activeTemplateName = preset.name
        )
    }

    /**
     * Cleanly strips all clips added by the active template (`appliedTemplateId != null`)
     * without deleting the user's own imported footage.
     */
    fun stripTemplateFromTimeline(timeline: ProjectTimeline): ProjectTimeline {
        val activeId = timeline.activeTemplateId
        val cleanedTracks = timeline.tracks.map { track ->
            track.copy(
                clips = track.clips.filterNot { clip ->
                    clip.appliedTemplateId != null && (activeId == null || clip.appliedTemplateId == activeId)
                }
            )
        }
        return timeline.copy(
            tracks = cleanedTracks,
            activeTemplateId = null,
            activeTemplateName = null
        )
    }

    private fun parseHex(hex: String, fallback: Long): Long =
        runCatching { AndroidColor.parseColor(hex).toLong() and 0xFFFFFFFFL }.getOrDefault(fallback)
}
