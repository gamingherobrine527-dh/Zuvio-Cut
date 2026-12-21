package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.MasterEffectsStarterCatalog
import com.example.engine.FrameCompositor
import com.example.engine.RenderBackendMode
import com.example.engine.RustRenderBridge
import com.example.engine.TransitionShaderRenderer
import com.example.model.BlendModeOption
import com.example.model.ClipTransitionConfig
import com.example.model.VideoTransitionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TransitionShaderRendererTest {

    private fun solidBitmap(color: Int, size: Int = 32): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            eraseColor(color)
        }

    @Test
    fun `builtInTransitions contains no duplicate ids or case-insensitive names`() {
        val list = MasterEffectsStarterCatalog.builtInTransitions
        val ids = list.map { it.id }
        val names = list.map { it.name.trim().lowercase() }
        assertEquals("Duplicate transition IDs found", ids.distinct().size, ids.size)
        assertEquals("Duplicate transition names found", names.distinct().size, names.size)
        assertTrue("Expected at least 35 deduplicated transitions", list.size >= 35)
        list.forEach { item ->
            val cfg = item.toClipTransitionConfig()
            assertTrue("${item.name} config should be active", cfg.isActive)
        }
    }

    @Test
    fun `every built-in shader transition renders cleanly across start mid and end`() {
        val outBmp = solidBitmap(Color.RED)
        val inBmp = solidBitmap(Color.BLUE)
        val dst = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dst)

        val shaderItems = MasterEffectsStarterCatalog.builtInTransitions
            .filter { !it.shaderEffectId.isNullOrBlank() }

        for (item in shaderItems) {
            val variants = if (item.variantOptions.isEmpty()) listOf(0) else item.variantOptions.indices.toList()
            for (vIdx in variants) {
                for (t in listOf(0.0f, 0.5f, 1.0f)) {
                    val cfg = item.toClipTransitionConfig(
                        intensityOverride = 0.7f,
                        variantIndexOverride = vIdx
                    )
                    val handled = TransitionShaderRenderer.render(
                        canvas = canvas,
                        outBmp = outBmp,
                        inBmp = inBmp,
                        width = 32f,
                        height = 32f,
                        config = cfg,
                        rawT = t
                    )
                    assertTrue("${item.name} (variant $vIdx) should be handled by TransitionShaderRenderer", handled)
                }
            }
        }
        outBmp.recycle()
        inBmp.recycle()
        dst.recycle()
    }

    @Test
    fun `every transitions rs xfade fallback shape is supported from start to end`() {
        val shapes = listOf(
            "fade", "dissolve", "fadegrays", "fadefast", "fadeslow", "distance", "hblur",
            "fadeblack", "fadewhite", "radial", "circleopen", "circleclose", "circlecrop",
            "rectcrop", "wipeleft", "wiperight", "wipeup", "wipedown",
            "wipetl", "diagtl", "wipetr", "diagtr", "wipebl", "diagbl", "wipebr", "diagbr",
            "smoothleft", "smoothright", "smoothup", "smoothdown",
            "horzopen", "horzclose", "vertopen", "vertclose",
            "slideleft", "slideright", "slideup", "slidedown",
            "coverleft", "coverright", "coverup", "coverdown",
            "revealleft", "revealright", "revealup", "revealdown",
            "zoomin", "pixelize"
        )
        val outBmp = solidBitmap(Color.RED)
        val inBmp = solidBitmap(Color.BLUE)
        val dst = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dst)

        for (shape in shapes) {
            val cfg = ClipTransitionConfig(
                type = VideoTransitionType.CROSS_DISSOLVE,
                durationMs = 500L,
                xfadeShape = shape,
                intensity = 0.5f
            )
            val handledStart = TransitionShaderRenderer.render(canvas, outBmp, inBmp, 32f, 32f, cfg, 0f)
            val handledMid = TransitionShaderRenderer.render(canvas, outBmp, inBmp, 32f, 32f, cfg, 0.5f)
            val handledEnd = TransitionShaderRenderer.render(canvas, outBmp, inBmp, 32f, 32f, cfg, 1f)
            assertTrue("Shape $shape start failed", handledStart)
            assertTrue("Shape $shape mid failed", handledMid)
            assertTrue("Shape $shape end failed", handledEnd)
        }
        outBmp.recycle()
        inBmp.recycle()
        dst.recycle()
    }

    @Test
    fun `rust render bridge gracefully falls back to kotlin canvas when native so is absent`() {
        assertFalse(RustRenderBridge.isNativeAvailable)
        assertEquals(RenderBackendMode.KOTLIN_CANVAS_FALLBACK, RustRenderBridge.backendMode)
        assertEquals("kotlin-canvas-fallback", RustRenderBridge.activeBackendName())

        val outBmp = solidBitmap(Color.RED, size = 16)
        val inBmp = solidBitmap(Color.BLUE, size = 16)
        val dstBmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val cfg = ClipTransitionConfig(
            type = VideoTransitionType.CROSS_DISSOLVE,
            durationMs = 500L,
            shaderEffectId = "dissolve",
            intensity = 0.6f
        )

        assertFalse(RustRenderBridge.combineTransition(outBmp, inBmp, dstBmp, cfg, 0.5f))
        assertFalse(
            RustRenderBridge.blendLayer(
                baseBmp = outBmp,
                topBmp = inBmp,
                dstBmp = dstBmp,
                opacity = 0.5f,
                blendModeCode = RustRenderBridge.blendModeToNativeCode(BlendModeOption.SCREEN)
            )
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val compositor = FrameCompositor(context)
        assertEquals("kotlin-canvas-fallback", compositor.activeRenderBackendName)
        val blended = compositor.blendBitmapsWithRustOrFallback(
            baseBmp = outBmp,
            topBmp = inBmp,
            opacity = 0.5f,
            blendMode = BlendModeOption.NORMAL
        )
        assertEquals(16, blended.width)
        assertEquals(16, blended.height)

        blended.recycle()
        outBmp.recycle()
        inBmp.recycle()
        dstBmp.recycle()
    }

    @Test
    fun `live clip thumbnail renderers and 300ms to 1760ms transition duration bounds work cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val compositor = FrameCompositor(context)

        val clipA = com.example.model.TimelineClip(
            id = "clip_a",
            title = "Clip 1",
            sourceType = com.example.model.MediaSourceType.DEMO_SCENE,
            demoSceneId = com.example.model.DemoSceneId.NEON_WAVE,
            startMs = 0L,
            durationMs = 3000L
        )
        val clipB = com.example.model.TimelineClip(
            id = "clip_b",
            title = "Clip 2",
            sourceType = com.example.model.MediaSourceType.DEMO_SCENE,
            demoSceneId = com.example.model.DemoSceneId.SUNSET_PORTRAIT,
            startMs = 3000L,
            durationMs = 3000L
        )

        val thumbA = compositor.captureClipThumbnailFrame(clipA, 2800L, width = 96, height = 72)
        val thumbB = compositor.captureClipThumbnailFrame(clipB, 3200L, width = 96, height = 72)
        assertEquals(96, thumbA.width)
        assertEquals(72, thumbA.height)

        val sampleTransition = MasterEffectsStarterCatalog.builtInTransitions.first()
        val minBounded = sampleTransition.toClipTransitionConfig(durationOverrideMs = 50L)
        val maxBounded = sampleTransition.toClipTransitionConfig(durationOverrideMs = 3500L)
        assertEquals(300L, minBounded.durationMs)
        assertEquals(1760L, maxBounded.durationMs)

        val timeline = com.example.model.ProjectTimeline(
            tracks = listOf(
                com.example.model.TimelineTrack(
                    id = "v1",
                    type = com.example.model.TrackType.VIDEO,
                    name = "Main Video",
                    zOrder = 0,
                    clips = listOf(clipA, clipB)
                )
            )
        )
        val reducedMin = com.example.viewmodel.TimelineReducer.setClipTransition(
            timeline,
            clipB.id,
            minBounded.copy(durationMs = 120L)
        )
        val reducedMax = com.example.viewmodel.TimelineReducer.setClipTransition(
            timeline,
            clipB.id,
            maxBounded.copy(durationMs = 2400L)
        )
        assertEquals(300L, reducedMin.tracks.first().clips[1].transitionIn?.durationMs)
        assertEquals(1760L, reducedMax.tracks.first().clips[1].transitionIn?.durationMs)

        val trThumb = compositor.renderTransitionThumbnailFrame(thumbA, thumbB, minBounded, rawT = 0.5f)
        assertEquals(96, trThumb.width)
        assertEquals(72, trThumb.height)

        val sampleEffect = MasterEffectsStarterCatalog.builtInVideoEffects.first()
        val fxThumb = compositor.renderEffectThumbnailFrame(
            baseFrame = thumbA,
            effect = sampleEffect.toAppliedEffectConfig(),
            cacheKey = "thumb_test_${clipA.id}",
            phase = 0.5f
        )
        assertEquals(96, fxThumb.width)
        assertEquals(72, fxThumb.height)

        thumbA.recycle()
        thumbB.recycle()
        trThumb.recycle()
        fxThumb.recycle()
    }
}
