package com.example.data

import com.example.model.EffectHubTab
import com.example.model.MasterEffectItem
import com.example.model.MasterTransitionItem
import com.example.model.PreviewAnimSpec
import com.example.model.SubjectCutoutLayer
import com.example.model.TransitionKeyframeV2
import com.example.model.TransitionParamMeta
import com.example.model.TransitionV2Spec
import com.example.model.VideoTransitionType

/**
 * Curated offline built-in starter packs for Zuvio Cut's Effects Hub and Transitions Drawer.
 * All enabled Master JSON packs from Profile -> Extensions are merged on top of these starters.
 */
object MasterEffectsStarterCatalog {

    val transitionCategories: List<String> = listOf(
        "All", "Fade", "Zoom", "Flash", "Motion", "Glitch", "Wipe", "Mask", "3D", "Spin", "Distort", "Light", "Camera", "Glow"
    )

    val videoEffectCategories: List<String> = listOf(
        "All", "Video Effects", "Comics", "Texture", "Screen"
    )

    val bodyEffectCategories: List<String> = listOf(
        "All", "Trending", "Superpowers", "Portrait", "Dark", "Funny faces", "Background", "Selfie"
    )

    val photoEffectCategories: List<String> = listOf(
        "All", "Trending", "AI painting", "AI Photo", "Particle",
        "Expressions", "Motion", "Split", "Portrait", "Face swap", "Scene swap"
    )

    val aiEffectCategories: List<String> = listOf(
        "All", "AnyVid Agent", "ColorPop Hair", "Magic HairStyle", "New-age Arts"
    )

    val captionLanguageTabs: List<String> = listOf(
        "All", "English", "हिंदी (Hindi)", "Kinetic Hooks"
    )

    val builtInTransitions: List<MasterTransitionItem> = listOf(
        // Zuvio Quality Transitions v2 (zuvio.transitions.v2.quality) — 16 Motion-Design Keyframed Transitions
        MasterTransitionItem(
            id = "zuvio.tr.v2.deep_fade",
            name = "Deep Fade",
            category = "Fade",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 800L,
            previewAnim = PreviewAnimSpec("fadePulse", 0xFF38BDF8L, 0xFF818CF8L, 0.85f),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.4,0,0.2,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.bloom_fade",
            name = "Bloom Fade",
            category = "Fade",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 700L,
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFF97316L, 0xFFFACC15L, 0.88f),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.4,0,0.2,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, brightness = 1.0f, scale = 1.0f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.85f, brightness = 1.15f, scale = 1.02f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, brightness = 1.05f, scale = 1.04f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, brightness = 1.05f, scale = 0.98f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.7f, brightness = 1.1f, scale = 0.99f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, brightness = 1.0f, scale = 1.0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.snap_zoom",
            name = "Snap Zoom",
            category = "Zoom",
            baseType = VideoTransitionType.ZOOM_IN,
            defaultDurationMs = 450L,
            previewAnim = PreviewAnimSpec("zoomPulse", 0xFFE11D48L, 0xFFFB7185L, 0.90f),
            shaderEffectId = "zoom",
            xfadeShape = "zoomin",
            variantChipTitle = "Direction",
            variantOptions = listOf("In", "Out"),
            defaultVariantIndex = 0,
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.16,1,0.3,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, scale = 1.0f, contrast = 1.0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, scale = 1.25f, contrast = 1.08f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, scale = 1.25f, contrast = 1.08f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, scale = 1.0f, contrast = 1.0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.pull_out",
            name = "Slow Pull Out",
            category = "Zoom",
            baseType = VideoTransitionType.ZOOM_OUT,
            defaultDurationMs = 850L,
            previewAnim = PreviewAnimSpec("slowZoom", 0xFF8B5CF6L, 0xFF22D3EEL, 0.85f),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.25,0.1,0.25,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, scale = 1.0f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.55f, scale = 0.92f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, scale = 0.85f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, scale = 1.15f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.55f, scale = 1.08f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, scale = 1.0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.hard_flash",
            name = "Hard Flash",
            category = "Flash",
            baseType = VideoTransitionType.WHITE_FLASH,
            defaultDurationMs = 350L,
            previewAnim = PreviewAnimSpec("flashPulse", 0xFFF8FAFC, 0xFFFACC15L, 0.92f),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "linear",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, brightness = 1.0f),
                    TransitionKeyframeV2(t = 0.4f, opacity = 0.9f, brightness = 2.2f),
                    TransitionKeyframeV2(t = 0.6f, opacity = 0.2f, brightness = 2.2f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, brightness = 1.2f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, brightness = 1.2f),
                    TransitionKeyframeV2(t = 0.4f, opacity = 0.2f, brightness = 2.2f),
                    TransitionKeyframeV2(t = 0.6f, opacity = 0.9f, brightness = 2.2f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, brightness = 1.0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.warm_flash",
            name = "Warm Flash",
            category = "Flash",
            baseType = VideoTransitionType.WHITE_FLASH,
            defaultDurationMs = 400L,
            previewAnim = PreviewAnimSpec("flashPulse", 0xFFF97316L, 0xFFFACC15L, 0.90f),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "linear",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, brightness = 1.0f, saturate = 1.0f, hueRotate = 0f),
                    TransitionKeyframeV2(t = 0.45f, opacity = 0.85f, brightness = 1.7f, saturate = 1.3f, hueRotate = 25f),
                    TransitionKeyframeV2(t = 0.55f, opacity = 0.2f, brightness = 1.7f, saturate = 1.3f, hueRotate = 25f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, brightness = 1.1f, saturate = 1.0f, hueRotate = 0f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, brightness = 1.1f, saturate = 1.0f, hueRotate = 0f),
                    TransitionKeyframeV2(t = 0.45f, opacity = 0.2f, brightness = 1.7f, saturate = 1.3f, hueRotate = 25f),
                    TransitionKeyframeV2(t = 0.55f, opacity = 0.85f, brightness = 1.7f, saturate = 1.3f, hueRotate = 25f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, brightness = 1.0f, saturate = 1.0f, hueRotate = 0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.slide_push",
            name = "Slide Push",
            category = "Motion",
            baseType = VideoTransitionType.SLIDE_LEFT,
            defaultDurationMs = 500L,
            previewAnim = PreviewAnimSpec("swingLoop", 0xFF0EA5E9L, 0xFF6366F1L, 0.86f),
            shaderEffectId = "push",
            xfadeShape = "slideleft",
            variantChipTitle = "Direction",
            variantOptions = listOf("Left", "Right", "Up", "Down"),
            defaultVariantIndex = 0,
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.65,0,0.35,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, translateX = 0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, translateX = -200f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, translateX = 200f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, translateX = 0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.whip_pan",
            name = "Whip Pan",
            category = "Motion",
            baseType = VideoTransitionType.WHIP_BLUR,
            defaultDurationMs = 450L,
            previewAnim = PreviewAnimSpec("blurPulse", 0xFF38BDF8L, 0xFF818CF8L, 0.90f),
            shaderEffectId = "whip_pan",
            xfadeShape = "slideleft",
            paramMeta = TransitionParamMeta("Speed", 20f, 100f, 80f, 1f, "%"),
            variantChipTitle = "Direction",
            variantOptions = listOf("Left", "Right"),
            defaultVariantIndex = 0,
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.55,0,0.45,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, translateX = 0f, blurPx = 0f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.7f, translateX = -100f, blurPx = 14f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, translateX = -200f, blurPx = 8f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, translateX = 200f, blurPx = 8f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.7f, translateX = 100f, blurPx = 14f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, translateX = 0f, blurPx = 0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.bounce_drop",
            name = "Bounce Drop",
            category = "Motion",
            baseType = VideoTransitionType.ZOOM_IN,
            defaultDurationMs = 550L,
            previewAnim = PreviewAnimSpec("shakeLoop", 0xFFEF4444L, 0xFFF59E0BL, 0.90f),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.34,1.56,0.64,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, translateY = 0f, scale = 1.0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, translateY = 30f, scale = 0.95f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, translateY = -40f, scale = 1.05f),
                    TransitionKeyframeV2(t = 0.7f, opacity = 1.0f, translateY = 4f, scale = 1.0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, translateY = 0f, scale = 1.0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.rgb_split",
            name = "RGB Split",
            category = "Glitch",
            baseType = VideoTransitionType.WHIP_BLUR,
            defaultDurationMs = 400L,
            previewAnim = PreviewAnimSpec("glitchJitter", 0xFF06B6D4L, 0xFFE11D48L, 0.92f),
            shaderEffectId = "rgb_split",
            paramMeta = TransitionParamMeta("Spread", 0f, 100f, 60f, 1f, "%"),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "linear",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, translateX = 0f, saturate = 1.0f, hueRotate = 0f),
                    TransitionKeyframeV2(t = 0.3f, opacity = 0.9f, translateX = 10f, saturate = 1.6f, hueRotate = 30f),
                    TransitionKeyframeV2(t = 0.6f, opacity = 0.3f, translateX = -12f, saturate = 1.4f, hueRotate = -25f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, translateX = 0f, saturate = 1.0f, hueRotate = 0f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, translateX = 0f, saturate = 1.0f, hueRotate = 0f),
                    TransitionKeyframeV2(t = 0.4f, opacity = 0.7f, translateX = 12f, saturate = 1.5f, hueRotate = -20f),
                    TransitionKeyframeV2(t = 0.7f, opacity = 1.0f, translateX = -6f, saturate = 1.2f, hueRotate = 10f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, translateX = 0f, saturate = 1.0f, hueRotate = 0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.signal_drop",
            name = "Signal Drop",
            category = "Glitch",
            baseType = VideoTransitionType.WHIP_BLUR,
            defaultDurationMs = 420L,
            previewAnim = PreviewAnimSpec("glitchJitter", 0xFFA855F7L, 0xFF22D3EEL, 0.90f),
            shaderEffectId = "glitch",
            paramMeta = TransitionParamMeta("Amount", 0f, 100f, 70f, 1f, "%"),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "linear",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, translateX = 0f, contrast = 1.0f, brightness = 1.0f),
                    TransitionKeyframeV2(t = 0.25f, opacity = 1.0f, translateX = -20f, contrast = 1.35f, brightness = 0.85f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.6f, translateX = 20f, contrast = 1.4f, brightness = 1.4f),
                    TransitionKeyframeV2(t = 0.75f, opacity = 0.25f, translateX = -8f, contrast = 1.2f, brightness = 1.0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, translateX = 0f, contrast = 1.0f, brightness = 1.0f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, translateX = 0f, contrast = 1.0f, brightness = 1.0f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.6f, translateX = 20f, contrast = 1.35f, brightness = 0.9f),
                    TransitionKeyframeV2(t = 0.75f, opacity = 0.9f, translateX = -6f, contrast = 1.15f, brightness = 1.0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, translateX = 0f, contrast = 1.0f, brightness = 1.0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.clean_wipe",
            name = "Clean Wipe",
            category = "Wipe",
            baseType = VideoTransitionType.SLIDE_LEFT,
            defaultDurationMs = 500L,
            previewAnim = PreviewAnimSpec("wipeSlide", 0xFF14B8A6L, 0xFF38BDF8L, 0.84f),
            shaderEffectId = "linear_wipe",
            xfadeShape = "smoothleft",
            paramMeta = TransitionParamMeta("Softness", 0f, 100f, 20f, 1f, "%"),
            variantChipTitle = "Direction",
            variantOptions = listOf("Left to Right", "Right to Left", "Top to Bottom", "Bottom to Top"),
            defaultVariantIndex = 0,
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.65,0,0.35,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, translateX = 0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, translateX = -100f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, translateX = 100f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, translateX = 0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.blur_wipe",
            name = "Blur Wipe",
            category = "Wipe",
            baseType = VideoTransitionType.WHIP_BLUR,
            defaultDurationMs = 600L,
            previewAnim = PreviewAnimSpec("blurPulse", 0xFF0EA5E9L, 0xFF818CF8L, 0.85f),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.4,0,0.2,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, translateX = 0f, blurPx = 0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, translateX = -60f, blurPx = 12f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, translateX = 60f, blurPx = 12f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, translateX = 0f, blurPx = 0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.card_flip",
            name = "Card Flip",
            category = "3D",
            baseType = VideoTransitionType.ZOOM_OUT,
            defaultDurationMs = 550L,
            previewAnim = PreviewAnimSpec("cardTurn", 0xFF8B5CF6L, 0xFFEC4899L, 0.88f),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.4,0,0.2,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, scale = 1.0f, rotateDeg = 0f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.35f, scale = 0.86f, rotateDeg = 16f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, scale = 0.86f, rotateDeg = 16f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, scale = 0.86f, rotateDeg = -16f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.35f, scale = 0.86f, rotateDeg = -16f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, scale = 1.0f, rotateDeg = 0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.spin_in",
            name = "Spin In",
            category = "3D",
            baseType = VideoTransitionType.ZOOM_IN,
            defaultDurationMs = 600L,
            previewAnim = PreviewAnimSpec("swirlLoop", 0xFF06B6D4L, 0xFF8B5CF6L, 0.90f),
            shaderEffectId = "spin",
            paramMeta = TransitionParamMeta("Turns", 0.5f, 2.0f, 1.0f, 0.25f, "x"),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.34,1.2,0.64,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, scale = 1.0f, rotateDeg = 0f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, scale = 1.4f, rotateDeg = 90f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, scale = 0.6f, rotateDeg = -90f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, scale = 1.0f, rotateDeg = 0f)
                )
            )
        ),
        MasterTransitionItem(
            id = "zuvio.tr.v2.neon_pulse",
            name = "Neon Pulse",
            category = "Glow",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 600L,
            previewAnim = PreviewAnimSpec("neonPulse", 0xFFA855F7L, 0xFF22D3EEL, 0.90f),
            v2Spec = TransitionV2Spec(
                schemaVersion = 2,
                easing = "cubic-bezier(0.4,0,0.2,1)",
                blend = "normal",
                outgoing = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 1.0f, brightness = 1.0f, saturate = 1.0f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.85f, brightness = 1.4f, saturate = 1.5f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 0.0f, brightness = 1.2f, saturate = 1.3f)
                ),
                incoming = listOf(
                    TransitionKeyframeV2(t = 0.0f, opacity = 0.0f, brightness = 1.2f, saturate = 1.3f),
                    TransitionKeyframeV2(t = 0.5f, opacity = 0.85f, brightness = 1.3f, saturate = 1.3f),
                    TransitionKeyframeV2(t = 1.0f, opacity = 1.0f, brightness = 1.0f, saturate = 1.0f)
                )
            )
        ),

        // Converted Shader & xfade Transitions (deduplicated against starters above)
        MasterTransitionItem(
            id = "tr_fade_black",
            name = "Fade Black",
            category = "Fade",
            baseType = VideoTransitionType.BLACK_DIP,
            defaultDurationMs = 650L,
            previewAnim = PreviewAnimSpec("fadeBlack", 0xFF1E293BL, 0xFF64748BL, 0.82f),
            shaderEffectId = "fade_black",
            xfadeShape = "fadeblack",
            paramMeta = TransitionParamMeta("Hold", 0f, 100f, 10f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_fade_white",
            name = "Fade White",
            category = "Fade",
            baseType = VideoTransitionType.WHITE_FLASH,
            defaultDurationMs = 600L,
            previewAnim = PreviewAnimSpec("fadeWhite", 0xFFF8FAFCL, 0xFFCBD5E1L, 0.82f),
            shaderEffectId = "fade_white",
            xfadeShape = "fadewhite",
            paramMeta = TransitionParamMeta("Hold", 0f, 100f, 10f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_blur_dissolve",
            name = "Blur Dissolve",
            category = "Fade",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 650L,
            previewAnim = PreviewAnimSpec("blurPulse", 0xFF60A5FAL, 0xFFA78BFAL, 0.86f),
            shaderEffectId = "blur_dissolve",
            xfadeShape = "dissolve",
            paramMeta = TransitionParamMeta("Strength", 0f, 100f, 60f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_soft_mix",
            name = "Soft Mix",
            category = "Fade",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 700L,
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFFBBF24L, 0xFF38BDF8L, 0.80f),
            shaderEffectId = "soft_mix",
            xfadeShape = "dissolve",
            paramMeta = TransitionParamMeta("Spread", 0f, 100f, 30f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_flash_zoom",
            name = "Flash Zoom",
            category = "Zoom",
            baseType = VideoTransitionType.ZOOM_IN,
            defaultDurationMs = 500L,
            previewAnim = PreviewAnimSpec("flashPulse", 0xFFF43F5EL, 0xFFFFFFFFL, 0.90f),
            shaderEffectId = "flash_zoom",
            xfadeShape = "zoomin",
            paramMeta = TransitionParamMeta("Flash", 0f, 100f, 70f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_pull_in",
            name = "Pull In",
            category = "Zoom",
            baseType = VideoTransitionType.ZOOM_IN,
            defaultDurationMs = 550L,
            previewAnim = PreviewAnimSpec("zoomPulse", 0xFF3B82F6L, 0xFF1E293BL, 0.84f),
            shaderEffectId = "pull_in",
            xfadeShape = "circlecrop",
            paramMeta = TransitionParamMeta("Dim behind", 0f, 100f, 40f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_zoom_blur",
            name = "Zoom Blur",
            category = "Zoom",
            baseType = VideoTransitionType.ZOOM_IN,
            defaultDurationMs = 500L,
            previewAnim = PreviewAnimSpec("zoomPulse", 0xFF06B6D4L, 0xFF6366F1L, 0.90f),
            shaderEffectId = "zoom_blur",
            xfadeShape = "zoomin",
            paramMeta = TransitionParamMeta("Strength", 0f, 100f, 70f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_slide",
            name = "Slide",
            category = "Motion",
            baseType = VideoTransitionType.SLIDE_LEFT,
            defaultDurationMs = 500L,
            previewAnim = PreviewAnimSpec("swingLoop", 0xFF22D3EEL, 0xFF0EA5E9L, 0.86f),
            shaderEffectId = "slide",
            xfadeShape = "coverleft",
            variantChipTitle = "Direction",
            variantOptions = listOf("Left", "Right", "Up", "Down"),
            defaultVariantIndex = 0
        ),
        MasterTransitionItem(
            id = "tr_split",
            name = "Split",
            category = "Motion",
            baseType = VideoTransitionType.SLIDE_LEFT,
            defaultDurationMs = 550L,
            previewAnim = PreviewAnimSpec("doorsOpen", 0xFF14B8A6L, 0xFF818CF8L, 0.84f),
            shaderEffectId = "split",
            xfadeShape = "horzopen",
            paramMeta = TransitionParamMeta("Shade", 0f, 100f, 30f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_squeeze",
            name = "Squeeze",
            category = "Motion",
            baseType = VideoTransitionType.SLIDE_LEFT,
            defaultDurationMs = 500L,
            previewAnim = PreviewAnimSpec("doorsOpen", 0xFFEC4899L, 0xFF6366F1L, 0.86f),
            shaderEffectId = "squeeze",
            xfadeShape = "vertopen",
            paramMeta = TransitionParamMeta("Shadow", 0f, 100f, 40f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_glitch_warp",
            name = "Glitch Warp",
            category = "Glitch",
            baseType = VideoTransitionType.WHIP_BLUR,
            defaultDurationMs = 450L,
            previewAnim = PreviewAnimSpec("glitchJitter", 0xFF22D3EEL, 0xFFEC4899L, 0.90f),
            shaderEffectId = "glitch_warp",
            xfadeShape = "pixelize",
            paramMeta = TransitionParamMeta("Amount", 0f, 100f, 75f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_clock_wipe",
            name = "Clock Wipe",
            category = "Wipe",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 650L,
            previewAnim = PreviewAnimSpec("clockWipe", 0xFF38BDF8L, 0xFF818CF8L, 0.85f),
            shaderEffectId = "clock_wipe",
            xfadeShape = "radial"
        ),
        MasterTransitionItem(
            id = "tr_blinds",
            name = "Blinds",
            category = "Wipe",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 600L,
            previewAnim = PreviewAnimSpec("blindsSlats", 0xFF0EA5E9L, 0xFF14B8A6L, 0.85f),
            shaderEffectId = "blinds",
            paramMeta = TransitionParamMeta("Slats", 4f, 20f, 10f, 1f, "")
        ),
        MasterTransitionItem(
            id = "tr_doors",
            name = "Doors",
            category = "Wipe",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 600L,
            previewAnim = PreviewAnimSpec("doorsOpen", 0xFF6366F1L, 0xFF06B6D4L, 0.86f),
            shaderEffectId = "doors",
            xfadeShape = "vertopen",
            paramMeta = TransitionParamMeta("Shadow", 0f, 100f, 50f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_shape_wipe",
            name = "Shape Wipe",
            category = "Mask",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 650L,
            previewAnim = PreviewAnimSpec("irisMask", 0xFFE11D48L, 0xFFF472B6L, 0.88f),
            shaderEffectId = "shape_wipe",
            xfadeShape = "circleopen",
            paramMeta = TransitionParamMeta("Softness", 0f, 100f, 15f, 1f, "%"),
            variantChipTitle = "Shape",
            variantOptions = listOf("Circle", "Heart", "Star"),
            defaultVariantIndex = 0
        ),
        MasterTransitionItem(
            id = "tr_diamond",
            name = "Diamond",
            category = "Mask",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 600L,
            previewAnim = PreviewAnimSpec("diamondMask", 0xFF22D3EEL, 0xFFA855F7L, 0.86f),
            shaderEffectId = "diamond",
            xfadeShape = "diagtl",
            paramMeta = TransitionParamMeta("Softness", 0f, 100f, 10f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_box_wipe",
            name = "Box Wipe",
            category = "Mask",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 550L,
            previewAnim = PreviewAnimSpec("irisMask", 0xFF38BDF8L, 0xFF10B981L, 0.84f),
            shaderEffectId = "box_wipe",
            xfadeShape = "rectcrop",
            paramMeta = TransitionParamMeta("Softness", 0f, 100f, 10f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_cube",
            name = "Cube",
            category = "3D",
            baseType = VideoTransitionType.SLIDE_LEFT,
            defaultDurationMs = 650L,
            previewAnim = PreviewAnimSpec("cubeTurn", 0xFF8B5CF6L, 0xFF06B6D4L, 0.90f),
            shaderEffectId = "cube"
        ),
        MasterTransitionItem(
            id = "tr_roll",
            name = "Roll",
            category = "Spin",
            baseType = VideoTransitionType.ZOOM_IN,
            defaultDurationMs = 550L,
            previewAnim = PreviewAnimSpec("swirlLoop", 0xFFF59E0BL, 0xFFE11D48L, 0.88f),
            shaderEffectId = "roll",
            xfadeShape = "radial",
            paramMeta = TransitionParamMeta("Turn", 0f, 100f, 50f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_swirl",
            name = "Swirl",
            category = "Spin",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 650L,
            previewAnim = PreviewAnimSpec("swirlLoop", 0xFFA855F7L, 0xFF06B6D4L, 0.90f),
            shaderEffectId = "swirl",
            paramMeta = TransitionParamMeta("Twist", 0f, 100f, 70f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_ripple",
            name = "Ripple",
            category = "Distort",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 650L,
            previewAnim = PreviewAnimSpec("rippleWave", 0xFF0EA5E9L, 0xFF22D3EEL, 0.86f),
            shaderEffectId = "ripple",
            xfadeShape = "dissolve",
            paramMeta = TransitionParamMeta("Strength", 0f, 100f, 50f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_wave",
            name = "Wave",
            category = "Distort",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 600L,
            previewAnim = PreviewAnimSpec("rippleWave", 0xFF14B8A6L, 0xFF6366F1L, 0.86f),
            shaderEffectId = "wave",
            xfadeShape = "fade",
            paramMeta = TransitionParamMeta("Strength", 0f, 100f, 50f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_pixelize",
            name = "Pixelize",
            category = "Distort",
            baseType = VideoTransitionType.CROSS_DISSOLVE,
            defaultDurationMs = 550L,
            previewAnim = PreviewAnimSpec("pixelBlocks", 0xFF06B6D4L, 0xFF10B981L, 0.88f),
            shaderEffectId = "pixelize",
            xfadeShape = "pixelize",
            paramMeta = TransitionParamMeta("Block Size", 0f, 100f, 60f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_light_leak",
            name = "Light Leak",
            category = "Light",
            baseType = VideoTransitionType.WHITE_FLASH,
            defaultDurationMs = 700L,
            previewAnim = PreviewAnimSpec("lightLeakSweep", 0xFFF97316L, 0xFFFDE047L, 0.90f),
            shaderEffectId = "light_leak",
            xfadeShape = "fadewhite",
            paramMeta = TransitionParamMeta("Warmth", 0f, 100f, 70f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_light_leak_flash",
            name = "Light Leak Flash",
            category = "Light",
            baseType = VideoTransitionType.WHITE_FLASH,
            defaultDurationMs = 550L,
            previewAnim = PreviewAnimSpec("lightLeakSweep", 0xFFFBBF24L, 0xFFFFFFFFL, 0.92f),
            shaderEffectId = "light_leak_flash",
            xfadeShape = "fadewhite",
            paramMeta = TransitionParamMeta("Strength", 0f, 100f, 80f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_film_burn",
            name = "Film Burn",
            category = "Light",
            baseType = VideoTransitionType.WHITE_FLASH,
            defaultDurationMs = 650L,
            previewAnim = PreviewAnimSpec("lightLeakSweep", 0xFFEA580CL, 0xFFFACC15L, 0.90f),
            shaderEffectId = "film_burn",
            xfadeShape = "fadewhite",
            paramMeta = TransitionParamMeta("Heat", 0f, 100f, 70f, 1f, "%")
        ),
        MasterTransitionItem(
            id = "tr_camera_shake",
            name = "Camera Shake",
            category = "Camera",
            baseType = VideoTransitionType.WHIP_BLUR,
            defaultDurationMs = 500L,
            previewAnim = PreviewAnimSpec("shakeLoop", 0xFFEF4444L, 0xFFF59E0BL, 0.90f),
            shaderEffectId = "camera_shake",
            xfadeShape = "fade",
            paramMeta = TransitionParamMeta("Strength", 0f, 100f, 50f, 1f, "%")
        )
    )

    val builtInVideoEffects: List<MasterEffectItem> = listOf(
        // Trending
        MasterEffectItem(
            id = "vfx_halo_blur",
            name = "Halo Blur",
            hubTab = EffectHubTab.VIDEO,
            category = "Trending",
            previewAnim = PreviewAnimSpec("blurPulse", 0xFF38BDF8L, 0xFF818CF8L, 0.78f),
            canvasFilter = "contrast(1.08) brightness(1.04)"
        ),
        MasterEffectItem(
            id = "vfx_diamond_zoom",
            name = "Diamond Zoom",
            hubTab = EffectHubTab.VIDEO,
            category = "Trending",
            previewAnim = PreviewAnimSpec("zoomPulse", 0xFFE11D48L, 0xFFFACC15L, 0.82f)
        ),
        MasterEffectItem(
            id = "vfx_chromatic_beat",
            name = "Beat Chromatic",
            hubTab = EffectHubTab.VIDEO,
            category = "Trending",
            previewAnim = PreviewAnimSpec("glitchJitter", 0xFF22D3EEL, 0xFFE11D48L, 0.85f)
        ),
        // Retro
        MasterEffectItem(
            id = "vfx_vhs_1998",
            name = "1998 VHS Tape",
            hubTab = EffectHubTab.VIDEO,
            category = "Retro",
            previewAnim = PreviewAnimSpec("glitchJitter", 0xFFF59E0BL, 0xFF38BDF8L, 0.76f),
            canvasFilter = "sepia(0.28) contrast(1.14) saturate(1.18)"
        ),
        MasterEffectItem(
            id = "vfx_super8_film",
            name = "Super 8 Warm",
            hubTab = EffectHubTab.VIDEO,
            category = "Retro",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFD97706L, 0xFF92400EL, 0.72f),
            canvasFilter = "sepia(0.35) contrast(1.10) brightness(0.96)"
        ),
        // Blur
        MasterEffectItem(
            id = "vfx_dreamy_soft",
            name = "Soft Dream",
            hubTab = EffectHubTab.VIDEO,
            category = "Blur",
            previewAnim = PreviewAnimSpec("blurPulse", 0xFFF472B6L, 0xFFA855F7L, 0.75f),
            canvasFilter = "brightness(1.08) saturate(1.15)"
        ),
        MasterEffectItem(
            id = "vfx_radial_motion",
            name = "Radial Speed",
            hubTab = EffectHubTab.VIDEO,
            category = "Blur",
            previewAnim = PreviewAnimSpec("zoomPulse", 0xFF0EA5E9L, 0xFF22D3EEL, 0.82f)
        ),
        // Light
        MasterEffectItem(
            id = "vfx_prism_leak",
            name = "Prism Flare",
            hubTab = EffectHubTab.VIDEO,
            category = "Light",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFFACC15L, 0xFFF43F5EL, 0.84f),
            canvasFilter = "brightness(1.06) saturate(1.22)"
        ),
        MasterEffectItem(
            id = "vfx_strobe_flash",
            name = "Strobe Flash",
            hubTab = EffectHubTab.VIDEO,
            category = "Light",
            previewAnim = PreviewAnimSpec("flashPulse", 0xFFFFFFFFL, 0xFF38BDF8L, 0.82f)
        ),
        // Shake
        MasterEffectItem(
            id = "vfx_camera_shake",
            name = "Camera Shake",
            hubTab = EffectHubTab.VIDEO,
            category = "Shake",
            previewAnim = PreviewAnimSpec("shakeLoop", 0xFFEF4444L, 0xFFF97316L, 0.86f)
        ),
        MasterEffectItem(
            id = "vfx_pendulum_swing",
            name = "Pendulum Swing",
            hubTab = EffectHubTab.VIDEO,
            category = "Shake",
            previewAnim = PreviewAnimSpec("swingLoop", 0xFF8B5CF6L, 0xFFEC4899L, 0.76f)
        ),
        // Glitch
        MasterEffectItem(
            id = "vfx_rgb_glitch",
            name = "RGB Glitch",
            hubTab = EffectHubTab.VIDEO,
            category = "Glitch",
            previewAnim = PreviewAnimSpec("glitchJitter", 0xFF06B6D4L, 0xFFE11D48L, 0.90f)
        ),
        MasterEffectItem(
            id = "vfx_neon_scan",
            name = "Neon Scanline",
            hubTab = EffectHubTab.VIDEO,
            category = "Glitch",
            previewAnim = PreviewAnimSpec("neonPulse", 0xFFA855F7L, 0xFF22D3EEL, 0.84f)
        )
    )

    val builtInBodyEffects: List<MasterEffectItem> = listOf(
        // Trending
        MasterEffectItem(
            id = "bfx_neon_aura",
            name = "Neon Aura",
            hubTab = EffectHubTab.BODY,
            category = "Trending",
            previewAnim = PreviewAnimSpec("neonPulse", 0xFF22D3EEL, 0xFFE11D48L, 0.88f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.OUTLINE_EDGE
        ),
        MasterEffectItem(
            id = "bfx_clone_jutsu",
            name = "Clone Jutsu",
            hubTab = EffectHubTab.BODY,
            category = "Trending",
            previewAnim = PreviewAnimSpec("cloneSpread", 0xFF38BDF8L, 0xFFA855F7L, 0.86f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.BEHIND_SUBJECT
        ),
        MasterEffectItem(
            id = "bfx_rainbow_contour",
            name = "Rainbow Edge",
            hubTab = EffectHubTab.BODY,
            category = "Trending",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFEC4899L, 0xFFFACC15L, 0.88f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.OUTLINE_EDGE
        ),
        // Superpowers
        MasterEffectItem(
            id = "bfx_lightning_contour",
            name = "Lightning Surge",
            hubTab = EffectHubTab.BODY,
            category = "Superpowers",
            previewAnim = PreviewAnimSpec("flashPulse", 0xFF38BDF8L, 0xFFFACC15L, 0.92f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.OUTLINE_EDGE
        ),
        MasterEffectItem(
            id = "bfx_phantom_clone",
            name = "Phantom Clone",
            hubTab = EffectHubTab.BODY,
            category = "Superpowers",
            previewAnim = PreviewAnimSpec("cloneSpread", 0xFFE11D48L, 0xFF22D3EEL, 0.90f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.BEHIND_SUBJECT
        ),
        // Portrait
        MasterEffectItem(
            id = "bfx_color_pop_subject",
            name = "Color Pop Hero",
            hubTab = EffectHubTab.BODY,
            category = "Portrait",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFE11D48L, 0xFFF59E0BL, 0.84f),
            canvasFilter = "saturate(1.45) contrast(1.12)",
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.SUBJECT_ONLY
        ),
        MasterEffectItem(
            id = "bfx_rim_glow",
            name = "Studio Rim Glow",
            hubTab = EffectHubTab.BODY,
            category = "Portrait",
            previewAnim = PreviewAnimSpec("neonPulse", 0xFFFACC15L, 0xFFF97316L, 0.80f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.OUTLINE_EDGE
        ),
        // Dark
        MasterEffectItem(
            id = "bfx_crimson_shadow",
            name = "Crimson Shadow",
            hubTab = EffectHubTab.BODY,
            category = "Dark",
            previewAnim = PreviewAnimSpec("neonPulse", 0xFFDC2626L, 0xFF1E1B4BL, 0.90f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.OUTLINE_EDGE
        ),
        MasterEffectItem(
            id = "bfx_dark_phantom",
            name = "Void Echo",
            hubTab = EffectHubTab.BODY,
            category = "Dark",
            previewAnim = PreviewAnimSpec("cloneSpread", 0xFF6366F1L, 0xFF0F172AL, 0.85f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.BEHIND_SUBJECT
        ),
        // Funny faces
        MasterEffectItem(
            id = "bfx_comic_pop",
            name = "Comic Pop Aura",
            hubTab = EffectHubTab.BODY,
            category = "Funny faces",
            previewAnim = PreviewAnimSpec("shakeLoop", 0xFFFACC15L, 0xFFEC4899L, 0.82f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.SUBJECT_ONLY
        ),
        // Background
        MasterEffectItem(
            id = "bfx_starfield_back",
            name = "Galaxy Behind",
            hubTab = EffectHubTab.BODY,
            category = "Background",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFF8B5CF6L, 0xFF22D3EEL, 0.86f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.BEHIND_SUBJECT
        ),
        // Selfie
        MasterEffectItem(
            id = "bfx_soft_halo",
            name = "Selfie Sparkle",
            hubTab = EffectHubTab.BODY,
            category = "Selfie",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFF472B6L, 0xFFFFFFFFL, 0.78f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.SUBJECT_ONLY
        )
    )

    val builtInPhotoEffects: List<MasterEffectItem> = listOf(
        // Trending
        MasterEffectItem(
            id = "pfx_3d_zoom_pro",
            name = "3D Zoom Pro",
            hubTab = EffectHubTab.PHOTO,
            category = "Trending",
            previewAnim = PreviewAnimSpec("zoomPulse", 0xFFE11D48L, 0xFF38BDF8L, 0.88f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.BEHIND_SUBJECT
        ),
        MasterEffectItem(
            id = "pfx_slow_ken_burns",
            name = "Cinema Slow Zoom",
            hubTab = EffectHubTab.PHOTO,
            category = "Trending",
            previewAnim = PreviewAnimSpec("slowZoom", 0xFF22D3EEL, 0xFF6366F1L, 0.75f)
        ),
        // AI painting
        MasterEffectItem(
            id = "pfx_oil_canvas",
            name = "Oil Canvas",
            hubTab = EffectHubTab.PHOTO,
            category = "AI painting",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFF59E0BL, 0xFFEC4899L, 0.82f),
            canvasFilter = "saturate(1.45) contrast(1.20)"
        ),
        // AI Photo
        MasterEffectItem(
            id = "pfx_cyber_portrait",
            name = "Cyber Portrait",
            hubTab = EffectHubTab.PHOTO,
            category = "AI Photo",
            previewAnim = PreviewAnimSpec("neonPulse", 0xFF06B6D4L, 0xFFA855F7L, 0.86f),
            canvasFilter = "contrast(1.18) saturate(1.30)",
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.OUTLINE_EDGE
        ),
        // Particle
        MasterEffectItem(
            id = "pfx_gold_stardust",
            name = "Gold Stardust",
            hubTab = EffectHubTab.PHOTO,
            category = "Particle",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFFACC15L, 0xFFF97316L, 0.85f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.BEHIND_SUBJECT
        ),
        // Expressions
        MasterEffectItem(
            id = "pfx_bounce_pop",
            name = "Expression Pop",
            hubTab = EffectHubTab.PHOTO,
            category = "Expressions",
            previewAnim = PreviewAnimSpec("zoomPulse", 0xFFEC4899L, 0xFFFACC15L, 0.80f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.SUBJECT_ONLY
        ),
        // Motion
        MasterEffectItem(
            id = "pfx_swing_3d",
            name = "3D Pendulum",
            hubTab = EffectHubTab.PHOTO,
            category = "Motion",
            previewAnim = PreviewAnimSpec("swingLoop", 0xFF38BDF8L, 0xFF818CF8L, 0.84f)
        ),
        // Split
        MasterEffectItem(
            id = "pfx_triptych_split",
            name = "Tri-Clone Split",
            hubTab = EffectHubTab.PHOTO,
            category = "Split",
            previewAnim = PreviewAnimSpec("cloneSpread", 0xFFE11D48L, 0xFF22D3EEL, 0.86f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.BEHIND_SUBJECT
        ),
        // Portrait
        MasterEffectItem(
            id = "pfx_studio_bokeh",
            name = "Portrait Halo",
            hubTab = EffectHubTab.PHOTO,
            category = "Portrait",
            previewAnim = PreviewAnimSpec("blurPulse", 0xFFF472B6L, 0xFFFB7185L, 0.82f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.OUTLINE_EDGE
        ),
        // Face swap
        MasterEffectItem(
            id = "pfx_neon_visor",
            name = "Editorial Glow",
            hubTab = EffectHubTab.PHOTO,
            category = "Face swap",
            previewAnim = PreviewAnimSpec("neonPulse", 0xFF22D3EEL, 0xFF14B8A6L, 0.80f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.SUBJECT_ONLY
        ),
        // Scene swap
        MasterEffectItem(
            id = "pfx_sunset_backdrop",
            name = "Sunset Backdrop",
            hubTab = EffectHubTab.PHOTO,
            category = "Scene swap",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFFF6B35L, 0xFFEC4899L, 0.88f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.BEHIND_SUBJECT
        )
    )

    val builtInAiEffects: List<MasterEffectItem> = listOf(
        MasterEffectItem(
            id = "aifx_anyvid_cinematic",
            name = "Cinema Restyle",
            hubTab = EffectHubTab.AI,
            category = "AnyVid Agent",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFE11D48L, 0xFF22D3EEL, 0.88f),
            promptTemplate = "Transform this frame into ultra-cinematic anamorphic neon street photography with dramatic rim lighting and crisp film grain"
        ),
        MasterEffectItem(
            id = "aifx_anyvid_anime",
            name = "Anime Director",
            hubTab = EffectHubTab.AI,
            category = "AnyVid Agent",
            previewAnim = PreviewAnimSpec("zoomPulse", 0xFFA855F7L, 0xFFEC4899L, 0.86f),
            promptTemplate = "Reimagine this scene as a high-budget modern Japanese anime movie still with vibrant lighting and clean cel shading"
        ),
        MasterEffectItem(
            id = "aifx_colorpop_crimson",
            name = "Crimson Hair Pop",
            hubTab = EffectHubTab.AI,
            category = "ColorPop Hair",
            previewAnim = PreviewAnimSpec("neonPulse", 0xFFE11D48L, 0xFFF43F5EL, 0.85f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.SUBJECT_ONLY,
            promptTemplate = "Keep face and outfit identical while transforming hair color to vivid glossy crimson-rose studio highlights"
        ),
        MasterEffectItem(
            id = "aifx_colorpop_electric",
            name = "Electric Cyan Hair",
            hubTab = EffectHubTab.AI,
            category = "ColorPop Hair",
            previewAnim = PreviewAnimSpec("neonPulse", 0xFF06B6D4L, 0xFF38BDF8L, 0.85f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.SUBJECT_ONLY,
            promptTemplate = "Transform the portrait hair color into luminous electric cyan and silver ombré with natural studio shine"
        ),
        MasterEffectItem(
            id = "aifx_magic_hairstyle",
            name = "Editorial Waves",
            hubTab = EffectHubTab.AI,
            category = "Magic HairStyle",
            previewAnim = PreviewAnimSpec("shimmerGlow", 0xFFF59E0BL, 0xFFEC4899L, 0.82f),
            requiresSubjectCutout = true,
            cutoutLayer = SubjectCutoutLayer.SUBJECT_ONLY,
            promptTemplate = "Style the subject with voluminous editorial studio waves, soft golden rim light, and magazine cover polish"
        ),
        MasterEffectItem(
            id = "aifx_newage_cyber",
            name = "Liquid Chrome Art",
            hubTab = EffectHubTab.AI,
            category = "New-age Arts",
            previewAnim = PreviewAnimSpec("glitchJitter", 0xFF22D3EEL, 0xFF8B5CF6L, 0.90f),
            promptTemplate = "Create a futuristic liquid chrome and iridescent glass fine-art reinterpretation with sharp specular highlights"
        ),
        MasterEffectItem(
            id = "aifx_newage_clay",
            name = "3D Vinyl Sculpt",
            hubTab = EffectHubTab.AI,
            category = "New-age Arts",
            previewAnim = PreviewAnimSpec("swingLoop", 0xFFFB7185L, 0xFFFACC15L, 0.84f),
            promptTemplate = "Stylize as a charming 3D matte vinyl designer collectible figurine with soft studio key lighting"
        )
    )
}
