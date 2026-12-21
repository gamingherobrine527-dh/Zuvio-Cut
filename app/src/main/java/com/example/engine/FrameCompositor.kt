package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.AnimatedStickerType
import com.example.model.AspectRatioPreset
import com.example.model.BlendModeOption
import com.example.model.DemoSceneId
import com.example.model.MediaSourceType
import com.example.model.MotionOverlayPreset
import com.example.model.ProjectTimeline
import com.example.model.TextFontPreset
import com.example.model.TextOverlayConfig
import com.example.model.TimelineClip
import com.example.model.TrackType
import com.example.model.TransitionKeyframeV2
import com.example.model.TransitionV2Spec
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class FrameCompositor(private val context: Context) {

    private val imageCache = LruCache<String, Bitmap>(24)
    private val maskCache = LruCache<String, Bitmap>(16)

    @Volatile
    private var onVideoFrameReadyListener: (() -> Unit)? = null

    @Volatile
    private var onNoHumanDetectedListener: ((String) -> Unit)? = null

    val playbackClock: LivePlaybackClock = LivePlaybackClock()

    val videoPool: VideoPlaybackPool = VideoPlaybackPool {
        onVideoFrameReadyListener?.invoke()
    }

    fun setOnVideoFrameReadyListener(listener: (() -> Unit)?) {
        onVideoFrameReadyListener = listener
    }

    fun setOnNoHumanDetectedListener(listener: ((String) -> Unit)?) {
        onNoHumanDetectedListener = listener
    }

    private val mascotBitmap: Bitmap? by lazy {
        runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.edit_everything_logo)
        }.getOrNull()
    }

    private val mascotCutoutBitmap: Bitmap? by lazy {
        mascotBitmap?.let { src ->
            val w = src.width
            val h = src.height
            val pixels = IntArray(w * h)
            src.getPixels(pixels, 0, w, 0, 0, w, h)
            for (i in pixels.indices) {
                val c = pixels[i]
                if (Color.red(c) > 242 && Color.green(c) > 236 && Color.blue(c) > 240) {
                    pixels[i] = Color.TRANSPARENT
                }
            }
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, w, 0, 0, w, h)
            }
        }
    }

    private val subjectCutoutRenderer: SubjectCutoutEffectRenderer = SubjectCutoutEffectRenderer(
        onMaskReady = { onVideoFrameReadyListener?.invoke() },
        onNoHumanDetected = { message -> onNoHumanDetectedListener?.invoke(message) }
    )

    private val customTypefaceCache = HashMap<String, Typeface>()

    private val typefaces: Map<TextFontPreset, Typeface> by lazy {
        mapOf(
            TextFontPreset.SYSTEM to Typeface.DEFAULT_BOLD,
            TextFontPreset.INTER to (ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.DEFAULT_BOLD),
            TextFontPreset.MONTSERRAT to (ResourcesCompat.getFont(context, R.font.montserrat) ?: Typeface.DEFAULT_BOLD),
            TextFontPreset.BEBAS_NEUE to (ResourcesCompat.getFont(context, R.font.bebas_neue) ?: Typeface.DEFAULT_BOLD),
            TextFontPreset.ANTON to (ResourcesCompat.getFont(context, R.font.anton) ?: Typeface.DEFAULT_BOLD),
            TextFontPreset.POPPINS to (ResourcesCompat.getFont(context, R.font.poppins) ?: Typeface.DEFAULT_BOLD),
            TextFontPreset.OSWALD to (ResourcesCompat.getFont(context, R.font.oswald) ?: Typeface.DEFAULT_BOLD),
            TextFontPreset.SYNE to (ResourcesCompat.getFont(context, R.font.syne) ?: Typeface.DEFAULT_BOLD),
            TextFontPreset.OUTFIT_BOLD to (ResourcesCompat.getFont(context, R.font.outfit) ?: Typeface.DEFAULT_BOLD),
            TextFontPreset.PLAYFAIR_DISPLAY to (ResourcesCompat.getFont(context, R.font.playfair_display) ?: Typeface.SERIF),
            TextFontPreset.GREAT_VIBES to (ResourcesCompat.getFont(context, R.font.great_vibes) ?: Typeface.SERIF),
            TextFontPreset.PACIFICO to (ResourcesCompat.getFont(context, R.font.pacifico) ?: Typeface.SERIF),
            TextFontPreset.BALOO_2 to (ResourcesCompat.getFont(context, R.font.baloo_2) ?: Typeface.DEFAULT_BOLD),
            TextFontPreset.JETBRAINS_MONO to (ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE),
            TextFontPreset.NOTO_DEVANAGARI to (ResourcesCompat.getFont(context, R.font.noto_sans_devanagari) ?: Typeface.DEFAULT_BOLD)
        )
    }

    private fun resolveTextTypeface(config: TextOverlayConfig): Typeface {
        val customPath = config.customFontPath
        if (!customPath.isNullOrBlank()) {
            customTypefaceCache[customPath]?.let { return it }
            val loaded = runCatching {
                val f = File(customPath)
                if (f.exists() && f.length() > 0L) Typeface.createFromFile(f) else null
            }.getOrNull()
            if (loaded != null) {
                customTypefaceCache[customPath] = loaded
                return loaded
            }
        }
        return typefaces[config.fontPreset] ?: Typeface.DEFAULT_BOLD
    }

    val filmstripCache: FilmstripFrameCache by lazy { FilmstripFrameCache(this) }

    fun invalidateMaskCache(path: String?) {
        if (path != null) maskCache.remove(path)
    }

    fun invalidateMediaPath(path: String?) {
        if (path != null) {
            imageCache.remove(path)
            videoPool.invalidatePath(path)
        }
    }

    fun primeVideo(path: String?, localTimeMs: Long = 0L) {
        if (!path.isNullOrBlank()) {
            videoPool.primeVideo(path, localTimeMs)
        }
    }

    private var magnifierBuffer: Bitmap? = null
    private var effectSnapshotBuffer: Bitmap? = null
    private var transitionOutBuffer: Bitmap? = null
    private var transitionInBuffer: Bitmap? = null

    fun clearCaches() {
        imageCache.evictAll()
        videoPool.releaseAll()
        maskCache.evictAll()
        subjectCutoutRenderer.clear()
        magnifierBuffer?.recycle()
        magnifierBuffer = null
        effectSnapshotBuffer?.recycle()
        effectSnapshotBuffer = null
        transitionOutBuffer?.recycle()
        transitionOutBuffer = null
        transitionInBuffer?.recycle()
        transitionInBuffer = null
    }

    val activeRenderBackendName: String
        get() = RustRenderBridge.activeBackendName()

    /**
     * Blends [topBmp] over [baseBmp] using the Rust `CpuCompositor` / `HybridCompositor` when
     * `libzuvio_rust_engine.so` is packaged, falling back cleanly to Android Canvas PorterDuff.
     */
    fun blendBitmapsWithRustOrFallback(
        baseBmp: Bitmap,
        topBmp: Bitmap,
        opacity: Float = 1f,
        blendMode: BlendModeOption = BlendModeOption.NORMAL
    ): Bitmap {
        val w = baseBmp.width.coerceAtLeast(1)
        val h = baseBmp.height.coerceAtLeast(1)
        val dst = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val alphaClamped = opacity.coerceIn(0f, 1f)
        if (RustRenderBridge.isNativeAvailable &&
            RustRenderBridge.blendLayer(
                baseBmp = baseBmp,
                topBmp = topBmp,
                dstBmp = dst,
                opacity = alphaClamped,
                blendModeCode = RustRenderBridge.blendModeToNativeCode(blendMode)
            )
        ) {
            return dst
        }
        val c = Canvas(dst)
        c.drawBitmap(baseBmp, 0f, 0f, null)
        if (alphaClamped > 0.001f) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (alphaClamped * 255f).roundToInt().coerceIn(0, 255)
                when (blendMode) {
                    BlendModeOption.SCREEN -> xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                    BlendModeOption.MULTIPLY -> xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                    BlendModeOption.NORMAL -> Unit
                }
            }
            c.drawBitmap(topBmp, 0f, 0f, paint)
        }
        return dst
    }

    fun captureClipRawBitmap(clip: TimelineClip, playheadMs: Long, width: Int = 540, height: Int = 960): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawClipContent(canvas, clip, playheadMs, width.toFloat(), height.toFloat(), applyCutout = false, isPlaying = false, isExport = true)
        return bmp
    }

    /**
     * Captures a fast square thumbnail of the active visual clip at [playheadMs]
     * for CapCut-style live video-frame Filter squares.
     */
    fun captureFilterBaseSquare(
        clip: TimelineClip,
        playheadMs: Long,
        sizePx: Int = 160
    ): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(20, 22, 30))
        drawClipContent(canvas, clip, playheadMs, sizePx.toFloat(), sizePx.toFloat(), applyCutout = false, isPlaying = false, isExport = true)
        return bmp
    }

    /**
     * Applies any [ColorGradeConfig] (color matrix + vignette + grain) onto a captured
     * base square frame so Filter cards display live graded video thumbnails.
     */
    fun applyGradeToSquareThumbnail(
        baseSquare: Bitmap,
        grade: com.example.model.ColorGradeConfig
    ): Bitmap {
        val w = baseSquare.width
        val h = baseSquare.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (grade.hasAnyAdjustment()) {
                colorFilter = ColorMatrixColorFilter(VisualEffectsEngine.buildColorMatrix(grade))
            }
        }
        canvas.drawBitmap(baseSquare, 0f, 0f, paint)
        if (grade.vignette > 0.02f || grade.grain > 0.02f) {
            VisualEffectsEngine.drawPostGradingOverlays(
                canvas = canvas,
                width = w.toFloat(),
                height = h.toFloat(),
                grade = grade,
                vhsGlitchStrength = 0f,
                timeMs = 1000L
            )
        }
        return out
    }

    /**
     * Captures a compact frame of [clip] at [playheadMs] for live Effects & Transitions picker thumbnails.
     */
    fun captureClipThumbnailFrame(
        clip: TimelineClip,
        playheadMs: Long,
        width: Int = 96,
        height: Int = 72
    ): Bitmap {
        val safeW = width.coerceIn(32, 240)
        val safeH = height.coerceIn(32, 240)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(18, 20, 28))
        drawClipContent(
            canvas = canvas,
            clip = clip,
            playheadMs = playheadMs,
            width = safeW.toFloat(),
            height = safeH.toFloat(),
            applyCutout = false,
            isPlaying = false,
            isExport = true
        )
        return bmp
    }

    /**
     * Renders a single animated transition thumbnail frame blending [outBmp] -> [inBmp] at [rawT].
     */
    fun renderTransitionThumbnailFrame(
        outBmp: Bitmap,
        inBmp: Bitmap,
        config: com.example.model.ClipTransitionConfig,
        rawT: Float
    ): Bitmap {
        val w = outBmp.width.coerceAtLeast(2)
        val h = outBmp.height.coerceAtLeast(2)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val progress = rawT.coerceIn(0f, 1f)
        val easedT = progress * progress * (3f - 2f * progress)
        val wf = w.toFloat()
        val hf = h.toFloat()

        val handledByShaderOrXfade = TransitionShaderRenderer.render(
            canvas = canvas,
            outBmp = outBmp,
            inBmp = inBmp,
            width = wf,
            height = hf,
            config = config,
            rawT = progress
        )
        val v2Spec = config.v2Spec
        when {
            handledByShaderOrXfade -> Unit
            v2Spec != null && (v2Spec.outgoing.isNotEmpty() || v2Spec.incoming.isNotEmpty()) -> {
                compositeV2KeyframedTransition(
                    canvas = canvas,
                    outBmp = outBmp,
                    inBmp = inBmp,
                    width = wf,
                    height = hf,
                    spec = v2Spec,
                    rawT = progress,
                    intensity = config.intensity
                )
            }
            else -> {
                compositeTransitionFrames(
                    canvas = canvas,
                    outBmp = outBmp,
                    inBmp = inBmp,
                    width = wf,
                    height = hf,
                    type = config.type,
                    rawT = progress,
                    easedT = easedT
                )
                subjectCutoutRenderer.drawTransitionCustomOverlay(
                    canvas = canvas,
                    width = wf,
                    height = hf,
                    animKind = config.customAnimKind,
                    accentArgb = config.customAccentArgb,
                    rawT = progress
                )
            }
        }
        return out
    }

    /**
     * Renders a single animated effect thumbnail frame over [baseFrame] using [SubjectCutoutEffectRenderer].
     */
    fun renderEffectThumbnailFrame(
        baseFrame: Bitmap,
        effect: com.example.model.AppliedEffectConfig,
        cacheKey: String,
        phase: Float
    ): Bitmap {
        val w = baseFrame.width.coerceAtLeast(2)
        val h = baseFrame.height.coerceAtLeast(2)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        subjectCutoutRenderer.renderEffectOverFrame(
            canvas = canvas,
            sourceFrame = baseFrame,
            width = w.toFloat(),
            height = h.toFloat(),
            effect = effect,
            cacheKey = cacheKey,
            timeMs = (phase.coerceIn(0f, 1f) * 1500f).toLong(),
            isExport = true,
            notifyIfNoHuman = false
        )
        return out
    }

    /**
     * Renders an authentic animated & textured Caption Template preview onto a #121218 mini-stage
     * using the exact same bundled fonts, shaders, and animation curves as the main canvas.
     */
    fun drawCaptionTemplateMiniPreview(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: TextOverlayConfig,
        phaseMs: Long
    ) {
        val tf = typefaces[config.fontPreset] ?: Typeface.DEFAULT_BOLD
        val sampleConfig = config.copy(fontSizeSp = (config.fontSizeSp * 1.45f).coerceIn(58f, 96f))
        val layout = computeAutoFitTextLayout(sampleConfig, width, height)
        TextTextureAndAnimPainter.drawStyledText(
            canvas = canvas,
            config = sampleConfig,
            typeface = tf,
            lines = layout.lines,
            textSizePx = layout.textSizePx,
            lineHeight = layout.lineHeight,
            maxLineWidth = layout.maxLineWidth,
            totalHeight = layout.totalHeight,
            width = width,
            height = height,
            clipElapsedMs = phaseMs,
            clipDurationMs = 2400L,
            isLoopingPreview = true
        )
    }

    @Volatile
    private var currentFrameHasBackground: Boolean = false

    @Volatile
    private var currentFrameFitContain: Boolean = false

    fun renderFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeline: ProjectTimeline,
        playheadMs: Long,
        beforeAfterSplitRatio: Float? = null,
        isPlaying: Boolean = false,
        isExport: Boolean = false
    ) {
        currentFrameHasBackground = resolveActiveBackground(timeline, playheadMs) != null
        currentFrameFitContain = timeline.aspectRatio == AspectRatioPreset.ORIGINAL
        // Layer 0 (Bottom-Most): Clear stage & always paint Canvas Background FIRST before any media
        canvas.drawColor(Color.rgb(16, 18, 26))

        if (beforeAfterSplitRatio != null) {
            val splitX = width * beforeAfterSplitRatio.coerceIn(0f, 1f)
            canvas.save()
            canvas.clipRect(0f, 0f, splitX, height)
            drawCanvasBackground(canvas, width, height, timeline, playheadMs, isPlaying, isExport)
            val baseVideoTrack = timeline.tracks.firstOrNull { it.type == TrackType.VIDEO }
            val rawClip = baseVideoTrack?.clips?.firstOrNull { playheadMs in it.startMs..it.endMs }
            if (rawClip != null) {
                drawClipContent(canvas, rawClip, playheadMs, width, height, applyCutout = false, isPlaying = isPlaying, isExport = isExport)
            }
            canvas.restore()

            canvas.save()
            canvas.clipRect(splitX, 0f, width, height)
            renderFullStageWithOptionalMagnifier(canvas, width, height, timeline, playheadMs, isPlaying, isExport)
            canvas.restore()

            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeWidth = max(3f, width * 0.004f)
                setShadowLayer(8f, 0f, 0f, Color.argb(180, 0, 0, 0))
            }
            canvas.drawLine(splitX, 0f, splitX, height, dividerPaint)
        } else {
            renderFullStageWithOptionalMagnifier(canvas, width, height, timeline, playheadMs, isPlaying, isExport)
        }
    }

    /**
     * Renders ONLY the raw Main Video Track frame at [timelineMs] onto [canvas] with NO text layers,
     * stickers, captions, draw overlays, frames, magnifiers, or adjustment effects.
     * Used for VN-style Cover thumbnails and the Choose Cover filmstrip scrubber.
     */
    fun renderCleanMainTrackFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeline: ProjectTimeline,
        timelineMs: Long
    ): Boolean {
        canvas.drawColor(Color.rgb(16, 18, 26))
        val mainClips = timeline.tracks
            .filter { it.type == TrackType.VIDEO }
            .flatMap { it.clips }
            .sortedBy { it.startMs }
        if (mainClips.isEmpty()) return false

        val clip = mainClips.firstOrNull { timelineMs in it.startMs..it.endMs }
            ?: mainClips.lastOrNull { timelineMs >= it.startMs }
            ?: mainClips.first()

        val fitContain = timeline.aspectRatio == AspectRatioPreset.ORIGINAL
        val forwardElapsed = if (clip.isFreezeFrame) {
            clip.freezeTimeMs
        } else {
            clip.sourceTrimStartMs + ((timelineMs - clip.startMs).coerceAtLeast(0L) * clip.speed).toLong()
        }.coerceAtLeast(0L)
        val localElapsed = if (clip.isReversed && !clip.isFreezeFrame) {
            val span = clip.sourceDurationMs.coerceAtLeast(clip.durationMs).coerceAtLeast(1L)
            (span - forwardElapsed).coerceIn(0L, span)
        } else {
            forwardElapsed
        }

        return when (clip.sourceType) {
            MediaSourceType.DEVICE_IMAGE, MediaSourceType.FREEZE_IMAGE -> {
                val bmp = clip.mediaPath?.let { getCachedImage(it) } ?: return false
                if (fitContain) drawBitmapFitContain(canvas, bmp, width, height)
                else drawBitmapCenterCrop(canvas, bmp, width, height)
                true
            }
            MediaSourceType.DEVICE_VIDEO -> {
                val path = clip.mediaPath ?: return false
                val bmp = videoPool.getExportFrameBlocking(path, localElapsed)
                    ?: readRawVideoFrameFallback(path, localElapsed)
                    ?: return false
                if (fitContain) drawBitmapFitContain(canvas, bmp, width, height)
                else drawBitmapCenterCrop(canvas, bmp, width, height)
                true
            }
            MediaSourceType.DEMO_SCENE -> {
                drawDemoScene(
                    canvas = canvas,
                    scene = clip.demoSceneId ?: DemoSceneId.SUNSET_PORTRAIT,
                    timeMs = localElapsed,
                    width = width,
                    height = height,
                    cutoutEnabled = false
                )
                true
            }
            else -> false
        }
    }

    /**
     * Extracts a clean raw Bitmap for a single Main Video Track clip at [timelineMs], strictly
     * without overlays/text/stickers. Always returns a newly allocated ARGB_8888 Bitmap matching [targetW]x[targetH].
     */
    fun captureCleanCoverBitmap(
        timeline: ProjectTimeline,
        timelineMs: Long,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        val safeW = targetW.coerceIn(48, 1280)
        val safeH = targetH.coerceIn(48, 1280)
        val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val drawn = renderCleanMainTrackFrame(canvas, safeW.toFloat(), safeH.toFloat(), timeline, timelineMs)
        return if (drawn) bmp else {
            bmp.recycle()
            null
        }
    }

    private fun readRawVideoFrameFallback(path: String, timeMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.getFrameAtTime(timeMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun renderFullStageWithOptionalMagnifier(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeline: ProjectTimeline,
        playheadMs: Long,
        isPlaying: Boolean,
        isExport: Boolean
    ) {
        val needsBackingBuffer = timeline.tracks.any { tr ->
            tr.isVisible && tr.type != TrackType.AUDIO && tr.clips.any { clip ->
                (playheadMs >= clip.startMs && playheadMs <= clip.endMs) && (
                    clip.sourceType == MediaSourceType.MAGNIFIER ||
                        clip.sourceType == MediaSourceType.EFFECT_ADJUSTMENT ||
                        clip.appliedEffect != null
                    )
            }
        }
        if (!needsBackingBuffer) {
            drawCanvasBackground(canvas, width, height, timeline, playheadMs, isPlaying, isExport)
            renderMultiLayerStack(canvas, width, height, timeline, playheadMs, isPlaying, isExport)
            return
        }

        val maxDim = if (isExport) 1920f else 1080f
        val scale = min(1f, maxDim / max(width, height).coerceAtLeast(1f))
        val bufW = (width * scale).roundToInt().coerceAtLeast(2)
        val bufH = (height * scale).roundToInt().coerceAtLeast(2)

        val existing = magnifierBuffer
        val buffer = if (existing != null && !existing.isRecycled && existing.width == bufW && existing.height == bufH) {
            existing
        } else {
            existing?.recycle()
            Bitmap.createBitmap(bufW, bufH, Bitmap.Config.ARGB_8888).also { magnifierBuffer = it }
        }

        val offCanvas = Canvas(buffer)
        offCanvas.drawColor(Color.rgb(16, 18, 26))
        drawCanvasBackground(offCanvas, bufW.toFloat(), bufH.toFloat(), timeline, playheadMs, isPlaying, isExport)
        val cameraState = Camera3DEvaluator.evaluateCamera(timeline.camera3d, playheadMs)
        renderTrackList(
            canvas = offCanvas,
            width = bufW.toFloat(),
            height = bufH.toFloat(),
            tracks = timeline.tracks,
            playheadMs = playheadMs,
            cameraState = cameraState,
            isPlaying = isPlaying,
            isExport = isExport,
            backingBitmap = buffer
        )

        val blitPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(buffer, null, RectF(0f, 0f, width, height), blitPaint)
    }

    /**
     * Resolves the active canvas background for the given playhead.
     * Returns null when the effective background is NONE.
     */
    private fun resolveActiveBackground(
        timeline: ProjectTimeline,
        playheadMs: Long
    ): com.example.model.CanvasBackgroundConfig? {
        val activeVideoClip = timeline.tracks
            .filter { it.isVisible && it.type == TrackType.VIDEO }
            .flatMap { it.clips }
            .firstOrNull { playheadMs in it.startMs..it.endMs }

        val bg = if (!timeline.applyBackgroundToAll &&
            activeVideoClip != null &&
            activeVideoClip.background.type != com.example.model.CanvasBackgroundType.NONE
        ) {
            activeVideoClip.background
        } else {
            timeline.canvasBackground
        }
        return if (bg.type == com.example.model.CanvasBackgroundType.NONE) null else bg
    }

    /**
     * Display-time scale multiplier that auto-insets full-bleed media when a canvas
     * background is active. Display-time only — never mutates the stored transform.
     * Returns 1f if the user has manually changed the clip's transform.
     */
    private fun computeAutoInsetFactor(clip: TimelineClip, backgroundIsActive: Boolean): Float {
        if (!backgroundIsActive) return 1f
        val isFullBleedMedia = clip.sourceType == MediaSourceType.DEVICE_IMAGE ||
            clip.sourceType == MediaSourceType.FREEZE_IMAGE ||
            clip.sourceType == MediaSourceType.DEVICE_VIDEO ||
            clip.sourceType == MediaSourceType.DEMO_SCENE
        if (!isFullBleedMedia) return 1f
        val t = clip.transform
        if (kotlin.math.abs(t.scale - 1f) > 0.005f) return 1f
        if (kotlin.math.abs(t.offsetX) > 0.005f) return 1f
        if (kotlin.math.abs(t.offsetY) > 0.005f) return 1f
        if (kotlin.math.abs(t.rotationDeg) > 0.5f) return 1f
        return 0.86f
    }

    private fun drawCanvasBackground(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeline: ProjectTimeline,
        playheadMs: Long,
        isPlaying: Boolean,
        isExport: Boolean
    ) {
        val activeVideoClip = timeline.tracks
            .filter { it.isVisible && it.type == TrackType.VIDEO }
            .flatMap { it.clips }
            .firstOrNull { playheadMs in it.startMs..it.endMs }

        val bg = resolveActiveBackground(timeline, playheadMs) ?: return

        when (bg.type) {
            com.example.model.CanvasBackgroundType.NONE -> Unit
            com.example.model.CanvasBackgroundType.COLOR -> {
                canvas.drawColor(bg.solidColorHex.toInt())
            }
            com.example.model.CanvasBackgroundType.GRADIENT -> {
                val preset = bg.gradientPreset
                val rad = Math.toRadians(preset.angleDeg.toDouble())
                val dx = (cos(rad) * width * 0.6f).toFloat()
                val dy = (sin(rad) * height * 0.6f).toFloat()
                val cx = width * 0.5f
                val cy = height * 0.5f
                val cols = preset.colors.map { it.toInt() }.toIntArray()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        cx - dx, cy - dy, cx + dx, cy + dy,
                        cols, null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, paint)
            }
            com.example.model.CanvasBackgroundType.BLUR -> {
                val sourceClip = activeVideoClip ?: timeline.tracks
                    .filter { it.isVisible && it.type != TrackType.AUDIO }
                    .flatMap { it.clips }
                    .firstOrNull { playheadMs in it.startMs..it.endMs }
                if (sourceClip != null) {
                    val zoom = bg.blurPreset.zoomScale
                    canvas.save()
                    canvas.scale(zoom, zoom, width * 0.5f, height * 0.5f)
                    val prevFit = currentFrameFitContain
                    currentFrameFitContain = false
                    try {
                        drawBlurredClip(
                            canvas = canvas,
                            clip = sourceClip,
                            playheadMs = playheadMs,
                            width = width,
                            height = height,
                            strength = bg.blurPreset.strength,
                            isPlaying = isPlaying,
                            isExport = isExport
                        )
                    } finally {
                        currentFrameFitContain = prevFit
                    }
                    canvas.restore()
                }
            }
        }
    }

    private fun renderMultiLayerStack(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeline: ProjectTimeline,
        playheadMs: Long,
        isPlaying: Boolean,
        isExport: Boolean
    ) {
        val cameraState = Camera3DEvaluator.evaluateCamera(timeline.camera3d, playheadMs)
        renderTrackList(
            canvas = canvas,
            width = width,
            height = height,
            tracks = timeline.tracks,
            playheadMs = playheadMs,
            cameraState = cameraState,
            isPlaying = isPlaying,
            isExport = isExport
        )
    }

    private fun renderTrackList(
        canvas: Canvas,
        width: Float,
        height: Float,
        tracks: List<com.example.model.TimelineTrack>,
        playheadMs: Long,
        cameraState: EvaluatedCameraState,
        isPlaying: Boolean,
        isExport: Boolean,
        backingBitmap: Bitmap? = null
    ) {
        val visualTracks = tracks
            .filter { it.isVisible && it.type != TrackType.AUDIO }
            .sortedWith(
                compareBy<com.example.model.TimelineTrack>(
                    {
                        when (it.type) {
                            TrackType.VIDEO -> 0
                            TrackType.OVERLAY -> 1
                            TrackType.TEXT -> 2
                            TrackType.AUDIO -> 3
                        }
                    },
                    { it.zOrder }
                )
            )

        val overlayRequestsBgBlur = visualTracks
            .filter { it.type == TrackType.OVERLAY }
            .flatMap { it.clips }
            .firstOrNull { playheadMs in it.startMs..it.endMs && it.colorGrade.backgroundOnlyBlur }

        for (track in visualTracks) {
            val forceBgBlurStrength = if (track.type == TrackType.VIDEO && overlayRequestsBgBlur != null) {
                overlayRequestsBgBlur.colorGrade.backgroundBlurStrength
            } else null

            // Main Video Track ONLY: check if playhead lies inside an active seam transition window
            if (track.type == TrackType.VIDEO && track.clips.size >= 2) {
                val handledTransition = tryRenderMainVideoSeamTransition(
                    canvas = canvas,
                    width = width,
                    height = height,
                    clips = track.clips,
                    playheadMs = playheadMs,
                    externalBgBlurStrength = forceBgBlurStrength,
                    cameraState = cameraState,
                    isPlaying = isPlaying,
                    isExport = isExport
                )
                if (handledTransition) continue
            }

            val activeClips = track.clips.filter { playheadMs >= it.startMs && playheadMs <= it.endMs }
            for (clip in activeClips) {
                if (clip.sourceType == MediaSourceType.MAGNIFIER && backingBitmap != null) {
                    renderOpticalMagnifierClip(
                        canvas = canvas,
                        backingBitmap = backingBitmap,
                        clip = clip,
                        playheadMs = playheadMs,
                        width = width,
                        height = height,
                        cameraState = cameraState
                    )
                    continue
                }
                if (clip.sourceType == MediaSourceType.EFFECT_ADJUSTMENT) {
                    val fx = clip.appliedEffect
                    if (fx != null && backingBitmap != null) {
                        val snap = copyBackingSnapshot(backingBitmap)
                        val bucketMs = if (isExport) playheadMs else (playheadMs / 250L) * 250L
                        val beatEnergy = if (fx.engine.equals("creator-fx", ignoreCase = true) && fx.fxType.equals("triggerwave", ignoreCase = true)) {
                            AudioBeatAnalyzer.sampleBeatEnergy(
                                tracks = tracks,
                                playheadMs = playheadMs,
                                isExport = isExport,
                                onPeaksReady = { onVideoFrameReadyListener?.invoke() }
                            ).energy
                        } else -1f
                        subjectCutoutRenderer.renderEffectOverFrame(
                            canvas = canvas,
                            sourceFrame = snap,
                            width = width,
                            height = height,
                            effect = fx,
                            cacheKey = "${clip.id}_${fx.effectId}_$bucketMs",
                            timeMs = playheadMs - clip.startMs,
                            isExport = isExport,
                            audioBeatEnergy = beatEnergy
                        )
                    }
                    continue
                }
                renderTransformedClip(
                    canvas = canvas,
                    clip = clip,
                    playheadMs = playheadMs,
                    width = width,
                    height = height,
                    externalBgBlurStrength = forceBgBlurStrength,
                    cameraState = cameraState,
                    isPlaying = isPlaying,
                    isExport = isExport
                )
                val clipEffect = clip.appliedEffect
                if (clipEffect != null && backingBitmap != null) {
                    val snap = copyBackingSnapshot(backingBitmap)
                    val bucketMs = if (isExport) playheadMs else (playheadMs / 250L) * 250L
                    val beatEnergy = if (clipEffect.engine.equals("creator-fx", ignoreCase = true) && clipEffect.fxType.equals("triggerwave", ignoreCase = true)) {
                        AudioBeatAnalyzer.sampleBeatEnergy(
                            tracks = tracks,
                            playheadMs = playheadMs,
                            isExport = isExport,
                            onPeaksReady = { onVideoFrameReadyListener?.invoke() }
                        ).energy
                    } else -1f
                    subjectCutoutRenderer.renderEffectOverFrame(
                        canvas = canvas,
                        sourceFrame = snap,
                        width = width,
                        height = height,
                        effect = clipEffect,
                        cacheKey = "${clip.id}_${clipEffect.effectId}_$bucketMs",
                        timeMs = playheadMs - clip.startMs,
                        isExport = isExport,
                        audioBeatEnergy = beatEnergy
                    )
                }
            }
        }
    }

    private fun copyBackingSnapshot(backing: Bitmap): Bitmap {
        val existing = effectSnapshotBuffer
        val snap = if (existing != null && !existing.isRecycled &&
            existing.width == backing.width && existing.height == backing.height
        ) {
            existing
        } else {
            existing?.recycle()
            Bitmap.createBitmap(backing.width, backing.height, Bitmap.Config.ARGB_8888).also {
                effectSnapshotBuffer = it
            }
        }
        val c = Canvas(snap)
        c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        c.drawBitmap(backing, 0f, 0f, null)
        return snap
    }

    private fun acquireTransitionBuffer(isOutgoing: Boolean, bufW: Int, bufH: Int): Bitmap {
        val current = if (isOutgoing) transitionOutBuffer else transitionInBuffer
        val bmp = if (current != null && !current.isRecycled && current.width == bufW && current.height == bufH) {
            current
        } else {
            current?.recycle()
            Bitmap.createBitmap(bufW, bufH, Bitmap.Config.ARGB_8888).also {
                if (isOutgoing) transitionOutBuffer = it else transitionInBuffer = it
            }
        }
        bmp.eraseColor(Color.TRANSPARENT)
        return bmp
    }

    /**
     * Real-time Main Video Track seam transition renderer (non-destructive: blends symmetrically
     * across [seamMs - halfDur .. seamMs + halfDur] while keeping all tracks in exact sync).
     */
    private fun tryRenderMainVideoSeamTransition(
        canvas: Canvas,
        width: Float,
        height: Float,
        clips: List<TimelineClip>,
        playheadMs: Long,
        externalBgBlurStrength: Float?,
        cameraState: EvaluatedCameraState,
        isPlaying: Boolean,
        isExport: Boolean
    ): Boolean {
        val sorted = clips.sortedBy { it.startMs }
        for (i in 1 until sorted.size) {
            val outClip = sorted[i - 1]
            val inClip = sorted[i]
            val transition = inClip.transitionIn ?: continue
            if (!transition.isActive) continue
            if (kotlin.math.abs(inClip.startMs - outClip.endMs) > 180L) continue

            val seamMs = inClip.startMs
            val maxHalf = min(outClip.durationMs / 2L, inClip.durationMs / 2L).coerceAtLeast(50L)
            val halfDur = (transition.durationMs / 2L).coerceIn(50L, maxHalf)
            val windowStart = seamMs - halfDur
            val windowEnd = seamMs + halfDur
            if (playheadMs !in windowStart..windowEnd) continue

            val rawT = ((playheadMs - windowStart).toFloat() / (windowEnd - windowStart).coerceAtLeast(1L)).coerceIn(0f, 1f)
            val easedT = rawT * rawT * (3f - 2f * rawT)

            val maxDim = if (isExport) 1080f else 720f
            val scale = min(1f, maxDim / max(width, height).coerceAtLeast(1f))
            val bufW = (width * scale).roundToInt().coerceAtLeast(2)
            val bufH = (height * scale).roundToInt().coerceAtLeast(2)

            val outBmp = acquireTransitionBuffer(isOutgoing = true, bufW = bufW, bufH = bufH)
            val inBmp = acquireTransitionBuffer(isOutgoing = false, bufW = bufW, bufH = bufH)

            val outTimeMs = playheadMs.coerceIn(outClip.startMs, (outClip.endMs - 1L).coerceAtLeast(outClip.startMs))
            val inTimeMs = playheadMs.coerceIn(inClip.startMs, (inClip.endMs - 1L).coerceAtLeast(inClip.startMs))

            renderTransformedClip(
                canvas = Canvas(outBmp),
                clip = outClip,
                playheadMs = outTimeMs,
                width = bufW.toFloat(),
                height = bufH.toFloat(),
                externalBgBlurStrength = externalBgBlurStrength,
                cameraState = cameraState,
                isPlaying = isPlaying,
                isExport = isExport
            )
            renderTransformedClip(
                canvas = Canvas(inBmp),
                clip = inClip,
                playheadMs = inTimeMs,
                width = bufW.toFloat(),
                height = bufH.toFloat(),
                externalBgBlurStrength = externalBgBlurStrength,
                cameraState = cameraState,
                isPlaying = isPlaying,
                isExport = isExport
            )

            val handledByShaderOrXfade = TransitionShaderRenderer.render(
                canvas = canvas,
                outBmp = outBmp,
                inBmp = inBmp,
                width = width,
                height = height,
                config = transition,
                rawT = rawT
            )
            val v2Spec = transition.v2Spec
            when {
                handledByShaderOrXfade -> Unit
                v2Spec != null && (v2Spec.outgoing.isNotEmpty() || v2Spec.incoming.isNotEmpty()) -> {
                    compositeV2KeyframedTransition(
                        canvas = canvas,
                        outBmp = outBmp,
                        inBmp = inBmp,
                        width = width,
                        height = height,
                        spec = v2Spec,
                        rawT = rawT,
                        intensity = transition.intensity
                    )
                }
                else -> {
                    compositeTransitionFrames(
                        canvas = canvas,
                        outBmp = outBmp,
                        inBmp = inBmp,
                        width = width,
                        height = height,
                        type = transition.type,
                        rawT = rawT,
                        easedT = easedT
                    )
                    subjectCutoutRenderer.drawTransitionCustomOverlay(
                        canvas = canvas,
                        width = width,
                        height = height,
                        animKind = transition.customAnimKind,
                        accentArgb = transition.customAccentArgb,
                        rawT = rawT
                    )
                }
            }
            return true
        }
        return false
    }

    /**
     * Evaluates and composites Zuvio Transitions Schema v2 dual-layer keyframed transitions
     * (`outgoing` + `incoming`) with exact `cubic-bezier(...)`/`linear` easing, spatial transforms,
     * blur, brightness/contrast/saturation/hue-rotate color matrices, and blend modes for both
     * real-time preview and hardware MP4 export.
     */
    private fun compositeV2KeyframedTransition(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        spec: TransitionV2Spec,
        rawT: Float,
        intensity: Float = 0.5f
    ) {
        val easedT = evaluateTransitionEasing(spec.easing, rawT)
        val rawOut = sampleV2Keyframe(spec.outgoing, easedT, defaultOpacity = 1f - easedT)
        val rawIn = sampleV2Keyframe(spec.incoming, easedT, defaultOpacity = easedT)
        val mult = (0.35f + intensity.coerceIn(0f, 1f) * 1.30f) // 0.5f -> 1.0x exact default
        fun scaleIntensity(kf: TransitionKeyframeV2): TransitionKeyframeV2 =
            if (kotlin.math.abs(mult - 1f) < 0.02f) kf else kf.copy(
                scale = (1f + (kf.scale - 1f) * mult).coerceIn(0.08f, 3.8f),
                rotateDeg = kf.rotateDeg * mult,
                translateX = kf.translateX * mult,
                translateY = kf.translateY * mult,
                blurPx = (kf.blurPx * mult).coerceAtLeast(0f),
                brightness = (1f + (kf.brightness - 1f) * mult).coerceIn(0.08f, 3.8f),
                contrast = (1f + (kf.contrast - 1f) * mult).coerceIn(0.08f, 3.8f),
                saturate = (1f + (kf.saturate - 1f) * mult).coerceIn(0f, 3.8f),
                hueRotate = kf.hueRotate * mult
            )
        val outKf = scaleIntensity(rawOut)
        val inKf = scaleIntensity(rawIn)

        drawV2TransitionLayer(
            canvas = canvas,
            sourceBmp = outBmp,
            width = width,
            height = height,
            kf = outKf,
            blendName = "normal"
        )
        drawV2TransitionLayer(
            canvas = canvas,
            sourceBmp = inBmp,
            width = width,
            height = height,
            kf = inKf,
            blendName = spec.blend
        )
    }

    private fun drawV2TransitionLayer(
        canvas: Canvas,
        sourceBmp: Bitmap,
        width: Float,
        height: Float,
        kf: TransitionKeyframeV2,
        blendName: String
    ) {
        val alphaInt = (kf.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
        if (alphaInt <= 1) return

        val dst = RectF(0f, 0f, width, height)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
        }

        val cm = buildV2ColorMatrix(kf)
        if (cm != null) {
            paint.colorFilter = ColorMatrixColorFilter(cm)
        }

        when (blendName.lowercase()) {
            "screen" -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            "multiply" -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            "overlay" -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            "add", "lighter" -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }

        val blurredBmp = if (kf.blurPx > 0.25f) {
            VisualEffectsEngine.blurBitmapFast(sourceBmp, (kf.blurPx / 10f).coerceIn(0.14f, 1f))
        } else null
        val drawBmp = blurredBmp ?: sourceBmp

        val cx = width * 0.5f
        val cy = height * 0.5f
        val tx = (kf.translateX / 200f) * width
        val ty = (kf.translateY / 200f) * height

        canvas.save()
        if (tx != 0f || ty != 0f) {
            canvas.translate(tx, ty)
        }
        if (kf.rotateDeg != 0f) {
            canvas.rotate(kf.rotateDeg, cx, cy)
        }
        if (kf.scale != 1f) {
            canvas.scale(kf.scale, kf.scale, cx, cy)
        }
        canvas.drawBitmap(drawBmp, null, dst, paint)
        canvas.restore()

        if (blurredBmp != null && blurredBmp !== sourceBmp && !blurredBmp.isRecycled) {
            blurredBmp.recycle()
        }
    }

    private fun buildV2ColorMatrix(kf: TransitionKeyframeV2): ColorMatrix? {
        val hasSat = kotlin.math.abs(kf.saturate - 1f) > 0.01f
        val hasHue = kotlin.math.abs(kf.hueRotate) > 0.25f
        val hasContrast = kotlin.math.abs(kf.contrast - 1f) > 0.01f
        val hasBrightness = kotlin.math.abs(kf.brightness - 1f) > 0.01f
        if (!hasSat && !hasHue && !hasContrast && !hasBrightness) return null

        val combined = ColorMatrix()
        if (hasSat) {
            val satM = ColorMatrix().apply { setSaturation(kf.saturate.coerceIn(0f, 3.5f)) }
            combined.postConcat(satM)
        }
        if (hasHue) {
            val rad = kf.hueRotate * PI.toFloat() / 180f
            val cosV = cos(rad)
            val sinV = sin(rad)
            val lumR = 0.213f
            val lumG = 0.715f
            val lumB = 0.072f
            val hueM = ColorMatrix(
                floatArrayOf(
                    lumR + cosV * (1f - lumR) + sinV * (-lumR),
                    lumG + cosV * (-lumG) + sinV * (-lumG),
                    lumB + cosV * (-lumB) + sinV * (1f - lumB), 0f, 0f,

                    lumR + cosV * (-lumR) + sinV * 0.143f,
                    lumG + cosV * (1f - lumG) + sinV * 0.140f,
                    lumB + cosV * (-lumB) + sinV * (-0.283f), 0f, 0f,

                    lumR + cosV * (-lumR) + sinV * (-(1f - lumR)),
                    lumG + cosV * (-lumG) + sinV * lumG,
                    lumB + cosV * (1f - lumB) + sinV * lumB, 0f, 0f,

                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(hueM)
        }
        if (hasContrast) {
            val c = kf.contrast.coerceIn(0.1f, 3.5f)
            val t = 128f * (1f - c)
            val conM = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(conM)
        }
        if (hasBrightness) {
            val b = kf.brightness.coerceIn(0f, 3.5f)
            // Extra gentle highlight lift when brightness > 1.25 (e.g., White Flash Cut 1.85)
            val flashLift = ((b - 1.25f).coerceAtLeast(0f) * 95f).coerceIn(0f, 165f)
            val briM = ColorMatrix(
                floatArrayOf(
                    b, 0f, 0f, 0f, flashLift,
                    0f, b, 0f, 0f, flashLift,
                    0f, 0f, b, 0f, flashLift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.postConcat(briM)
        }
        return combined
    }

    private fun sampleV2Keyframe(
        keyframes: List<TransitionKeyframeV2>,
        t: Float,
        defaultOpacity: Float
    ): TransitionKeyframeV2 {
        if (keyframes.isEmpty()) return TransitionKeyframeV2(t = t.coerceIn(0f, 1f), opacity = defaultOpacity.coerceIn(0f, 1f))
        if (keyframes.size == 1) return keyframes.first()

        val (a, b, f) = when {
            t <= keyframes.first().t -> {
                val first = keyframes[0]
                val second = keyframes[1]
                val span = (second.t - first.t).coerceAtLeast(0.0001f)
                Triple(first, second, ((t - first.t) / span).coerceIn(-0.6f, 0f))
            }
            t >= keyframes.last().t -> {
                val prev = keyframes[keyframes.lastIndex - 1]
                val last = keyframes[keyframes.lastIndex]
                val span = (last.t - prev.t).coerceAtLeast(0.0001f)
                Triple(prev, last, ((t - prev.t) / span).coerceIn(1f, 1.8f))
            }
            else -> {
                var idx = 0
                while (idx < keyframes.lastIndex - 1 && keyframes[idx + 1].t < t) {
                    idx++
                }
                val start = keyframes[idx]
                val end = keyframes[idx + 1]
                val span = (end.t - start.t).coerceAtLeast(0.0001f)
                Triple(start, end, ((t - start.t) / span).coerceIn(0f, 1f))
            }
        }

        val clampedF = f.coerceIn(0f, 1f)
        fun lerpGeom(v0: Float, v1: Float): Float = v0 + (v1 - v0) * f
        fun lerpClamped(v0: Float, v1: Float): Float = v0 + (v1 - v0) * clampedF

        return TransitionKeyframeV2(
            t = t,
            opacity = lerpClamped(a.opacity, b.opacity).coerceIn(0f, 1f),
            scale = lerpGeom(a.scale, b.scale).coerceIn(0.05f, 4f),
            rotateDeg = lerpGeom(a.rotateDeg, b.rotateDeg),
            translateX = lerpGeom(a.translateX, b.translateX),
            translateY = lerpGeom(a.translateY, b.translateY),
            blurPx = lerpClamped(a.blurPx, b.blurPx).coerceAtLeast(0f),
            brightness = lerpClamped(a.brightness, b.brightness).coerceIn(0.05f, 4f),
            contrast = lerpClamped(a.contrast, b.contrast).coerceIn(0.05f, 4f),
            saturate = lerpClamped(a.saturate, b.saturate).coerceIn(0f, 4f),
            hueRotate = lerpClamped(a.hueRotate, b.hueRotate)
        )
    }

    private fun evaluateTransitionEasing(easing: String, rawT: Float): Float {
        val x = rawT.coerceIn(0f, 1f)
        val clean = easing.trim().lowercase()
        return when {
            clean == "linear" -> x
            clean == "ease" -> solveCubicBezierY(0.25f, 0.1f, 0.25f, 1.0f, x)
            clean == "ease-in" -> solveCubicBezierY(0.42f, 0f, 1f, 1f, x)
            clean == "ease-out" -> solveCubicBezierY(0f, 0f, 0.58f, 1f, x)
            clean == "ease-in-out" -> solveCubicBezierY(0.42f, 0f, 0.58f, 1f, x)
            clean.startsWith("cubic-bezier(") -> {
                val nums = clean.substringAfter("cubic-bezier(").substringBefore(")")
                    .split(",")
                    .mapNotNull { it.trim().toFloatOrNull() }
                if (nums.size == 4) {
                    solveCubicBezierY(nums[0], nums[1], nums[2], nums[3], x)
                } else {
                    x * x * (3f - 2f * x)
                }
            }
            else -> x * x * (3f - 2f * x)
        }
    }

    private fun solveCubicBezierY(x1: Float, y1: Float, x2: Float, y2: Float, targetX: Float): Float {
        if (targetX <= 0f) return 0f
        if (targetX >= 1f) return 1f
        var lo = 0f
        var hi = 1f
        var u = targetX
        repeat(12) {
            u = (lo + hi) * 0.5f
            val inv = 1f - u
            val bx = 3f * inv * inv * u * x1 + 3f * inv * u * u * x2 + u * u * u
            if (bx < targetX) lo = u else hi = u
        }
        val inv = 1f - u
        return (3f * inv * inv * u * y1 + 3f * inv * u * u * y2 + u * u * u).coerceIn(-0.6f, 1.8f)
    }

    private fun compositeTransitionFrames(
        canvas: Canvas,
        outBmp: Bitmap,
        inBmp: Bitmap,
        width: Float,
        height: Float,
        type: com.example.model.VideoTransitionType,
        rawT: Float,
        easedT: Float
    ) {
        val dst = RectF(0f, 0f, width, height)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        when (type) {
            com.example.model.VideoTransitionType.NONE -> {
                canvas.drawBitmap(if (rawT < 0.5f) outBmp else inBmp, null, dst, paint)
            }

            com.example.model.VideoTransitionType.CROSS_DISSOLVE -> {
                paint.alpha = 255
                canvas.drawBitmap(outBmp, null, dst, paint)
                paint.alpha = (easedT * 255f).roundToInt().coerceIn(0, 255)
                canvas.drawBitmap(inBmp, null, dst, paint)
            }

            com.example.model.VideoTransitionType.FADE_IN_OUT -> {
                val outAlpha = (1f - easedT).coerceIn(0f, 1f)
                val inAlpha = easedT.coerceIn(0f, 1f)
                paint.alpha = (outAlpha * outAlpha * 255f).roundToInt().coerceIn(0, 255)
                canvas.drawBitmap(outBmp, null, dst, paint)
                paint.alpha = (inAlpha * inAlpha * 255f).roundToInt().coerceIn(0, 255)
                canvas.drawBitmap(inBmp, null, dst, paint)
            }

            com.example.model.VideoTransitionType.BLACK_DIP -> {
                val blackPaint = Paint().apply { color = Color.BLACK }
                canvas.drawRect(dst, blackPaint)
                if (rawT < 0.5f) {
                    val outAlpha = (1f - rawT * 2f).coerceIn(0f, 1f)
                    paint.alpha = (outAlpha * 255f).roundToInt()
                    canvas.drawBitmap(outBmp, null, dst, paint)
                } else {
                    val inAlpha = ((rawT - 0.5f) * 2f).coerceIn(0f, 1f)
                    paint.alpha = (inAlpha * 255f).roundToInt()
                    canvas.drawBitmap(inBmp, null, dst, paint)
                }
            }

            com.example.model.VideoTransitionType.WHITE_FLASH -> {
                paint.alpha = 255
                canvas.drawBitmap(if (rawT < 0.5f) outBmp else inBmp, null, dst, paint)
                val flashPeak = kotlin.math.sin(rawT * kotlin.math.PI).toFloat().coerceIn(0f, 1f)
                val flashAlpha = (flashPeak * flashPeak * 255f).roundToInt().coerceIn(0, 255)
                val whitePaint = Paint().apply {
                    color = Color.argb(flashAlpha, 255, 255, 255)
                }
                canvas.drawRect(dst, whitePaint)
            }

            com.example.model.VideoTransitionType.SLIDE_LEFT -> {
                val shift = easedT * width
                canvas.save()
                canvas.translate(-shift, 0f)
                canvas.drawBitmap(outBmp, null, dst, paint)
                canvas.restore()

                canvas.save()
                canvas.translate(width - shift, 0f)
                canvas.drawBitmap(inBmp, null, dst, paint)
                canvas.restore()
            }

            com.example.model.VideoTransitionType.SLIDE_RIGHT -> {
                val shift = easedT * width
                canvas.save()
                canvas.translate(shift, 0f)
                canvas.drawBitmap(outBmp, null, dst, paint)
                canvas.restore()

                canvas.save()
                canvas.translate(shift - width, 0f)
                canvas.drawBitmap(inBmp, null, dst, paint)
                canvas.restore()
            }

            com.example.model.VideoTransitionType.ZOOM_IN -> {
                val cx = width * 0.5f
                val cy = height * 0.5f
                val outScale = 1f + easedT * 0.48f
                canvas.save()
                canvas.scale(outScale, outScale, cx, cy)
                paint.alpha = ((1f - easedT) * 255f).roundToInt().coerceIn(0, 255)
                canvas.drawBitmap(outBmp, null, dst, paint)
                canvas.restore()

                val inScale = 0.76f + easedT * 0.24f
                canvas.save()
                canvas.scale(inScale, inScale, cx, cy)
                paint.alpha = (easedT * 255f).roundToInt().coerceIn(0, 255)
                canvas.drawBitmap(inBmp, null, dst, paint)
                canvas.restore()
            }

            com.example.model.VideoTransitionType.ZOOM_OUT -> {
                val cx = width * 0.5f
                val cy = height * 0.5f
                val outScale = 1f - easedT * 0.28f
                canvas.save()
                canvas.scale(outScale, outScale, cx, cy)
                paint.alpha = ((1f - easedT) * 255f).roundToInt().coerceIn(0, 255)
                canvas.drawBitmap(outBmp, null, dst, paint)
                canvas.restore()

                val inScale = 1.45f - easedT * 0.45f
                canvas.save()
                canvas.scale(inScale, inScale, cx, cy)
                paint.alpha = (easedT * 255f).roundToInt().coerceIn(0, 255)
                canvas.drawBitmap(inBmp, null, dst, paint)
                canvas.restore()
            }

            com.example.model.VideoTransitionType.WHIP_BLUR -> {
                val shift = easedT * width
                val blurPeak = kotlin.math.sin(rawT * kotlin.math.PI).toFloat().coerceIn(0f, 1f)
                val smearPx = width * 0.085f * blurPeak
                val tapOffsets = floatArrayOf(-1f, -0.5f, 0f, 0.5f, 1f)
                val tapAlphas = floatArrayOf(0.14f, 0.22f, 0.34f, 0.22f, 0.14f)

                for (tIdx in tapOffsets.indices) {
                    val smearOffset = tapOffsets[tIdx] * smearPx
                    paint.alpha = (tapAlphas[tIdx] * 255f).roundToInt().coerceIn(0, 255)
                    canvas.save()
                    canvas.translate(-shift + smearOffset, 0f)
                    canvas.drawBitmap(outBmp, null, dst, paint)
                    canvas.restore()

                    canvas.save()
                    canvas.translate((width - shift) + smearOffset, 0f)
                    canvas.drawBitmap(inBmp, null, dst, paint)
                    canvas.restore()
                }
            }
        }
    }

    private fun renderOpticalMagnifierClip(
        canvas: Canvas,
        backingBitmap: Bitmap,
        clip: TimelineClip,
        playheadMs: Long,
        width: Float,
        height: Float,
        cameraState: EvaluatedCameraState
    ) {
        val mag = clip.magnifier ?: com.example.model.MagnifierConfig()
        val evaluated = KeyframeEvaluator.evaluateClipState(clip, playheadMs)
        val motion = VisualEffectsEngine.computeClipMotion(clip, playheadMs, width, height)
        val combinedAlpha = (evaluated.opacity * motion.alpha).coerceIn(0f, 1f)
        if (combinedAlpha <= 0.01f) return

        val camProj = Camera3DEvaluator.projectLayer(clip.transform.zDepth, cameraState, width, height)
        val cx = width * 0.5f + evaluated.offsetX * width + motion.translateX + camProj.translateX
        val cy = height * 0.5f + evaluated.offsetY * height + motion.translateY + camProj.translateY
        val lensSide = (min(width, height) * mag.lensSizeFraction * evaluated.scale * camProj.scale)
            .coerceIn(min(width, height) * 0.12f, min(width, height) * 0.85f)
        val half = lensSide * 0.5f
        val lensRect = RectF(cx - half, cy - half, cx + half, cy + half)

        val zoom = mag.zoomFactor.coerceIn(1.2f, 4.0f)
        val sampleHalf = half / zoom
        val srcLeft = (cx - sampleHalf).coerceIn(0f, (backingBitmap.width - 2f).coerceAtLeast(0f))
        val srcTop = (cy - sampleHalf).coerceIn(0f, (backingBitmap.height - 2f).coerceAtLeast(0f))
        val srcRight = (cx + sampleHalf).coerceIn(srcLeft + 1f, backingBitmap.width.toFloat())
        val srcBottom = (cy + sampleHalf).coerceIn(srcTop + 1f, backingBitmap.height.toFloat())
        val srcRect = android.graphics.Rect(
            srcLeft.roundToInt(),
            srcTop.roundToInt(),
            srcRight.roundToInt().coerceAtLeast(srcLeft.roundToInt() + 1),
            srcBottom.roundToInt().coerceAtLeast(srcTop.roundToInt() + 1)
        )

        // Snapshot underlying sample region so drawing on backingBitmap doesn't self-overwrite
        val sampleBmp = runCatching {
            Bitmap.createBitmap(
                backingBitmap,
                srcRect.left.coerceIn(0, backingBitmap.width - 1),
                srcRect.top.coerceIn(0, backingBitmap.height - 1),
                srcRect.width().coerceIn(1, backingBitmap.width - srcRect.left.coerceIn(0, backingBitmap.width - 1)),
                srcRect.height().coerceIn(1, backingBitmap.height - srcRect.top.coerceIn(0, backingBitmap.height - 1))
            )
        }.getOrNull() ?: return

        val cornerR = when (mag.lensShape) {
            com.example.model.MagnifierLensShape.CIRCLE -> half
            com.example.model.MagnifierLensShape.SQUARE -> lensSide * 0.04f
            com.example.model.MagnifierLensShape.ROUNDED_SQUARE -> lensSide * 0.22f
        }
        val lensPath = Path().apply {
            when (mag.lensShape) {
                com.example.model.MagnifierLensShape.CIRCLE -> addOval(lensRect, Path.Direction.CW)
                com.example.model.MagnifierLensShape.SQUARE,
                com.example.model.MagnifierLensShape.ROUNDED_SQUARE -> addRoundRect(lensRect, cornerR, cornerR, Path.Direction.CW)
            }
        }

        val layerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (combinedAlpha * 255f).roundToInt()
        }
        val saveLayer = canvas.saveLayer(RectF(0f, 0f, width, height), layerPaint)
        canvas.save()
        canvas.rotate(evaluated.rotationDeg + motion.rotationDeg + camProj.rotationDeg, cx, cy)

        // Soft ambient optical drop shadow behind the lens
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 0, 0, 0)
            style = Paint.Style.FILL
            setShadowLayer(lensSide * 0.08f, 0f, lensSide * 0.03f, Color.argb(150, 0, 0, 0))
        }
        canvas.drawPath(lensPath, shadowPaint)

        // Clip and draw magnified optical pixels
        val clipSave = canvas.save()
        canvas.clipPath(lensPath)
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(sampleBmp, null, lensRect, bmpPaint)

        // Subtle optical glass specular highlight
        if (mag.showGlassHighlight) {
            val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    lensRect.left + lensSide * 0.28f,
                    lensRect.top + lensSide * 0.22f,
                    lensSide * 0.72f,
                    intArrayOf(
                        Color.argb(72, 255, 255, 255),
                        Color.argb(16, 186, 230, 253),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(lensRect, sheen)
        }
        canvas.restoreToCount(clipSave)
        sampleBmp.recycle()

        // Crisp optical glass rim (always subtle; animated frame draws cleanly around it if attached)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2.5f, lensSide * 0.022f)
            color = if (mag.frame != null) Color.argb(190, 255, 255, 255) else mag.borderColorHex.toInt()
        }
        canvas.drawPath(lensPath, rimPaint)

        // Wrap Magnifier lens in the selected Animated Frame Decoration (adapts to Circle, Square, Rounded Square!)
        mag.frame?.let { frameCfg ->
            val clipElapsed = (playheadMs - clip.startMs).coerceAtLeast(0L)
            AnimatedFrameRenderer.drawAnimatedFrameInBounds(
                canvas = canvas,
                config = frameCfg.copy(shape = mag.lensShape.toFrameShape()),
                bounds = lensRect,
                timeMs = clipElapsed
            )
        }

        canvas.restore()
        canvas.restoreToCount(saveLayer)
    }

    private fun renderTransformedClip(
        canvas: Canvas,
        clip: TimelineClip,
        playheadMs: Long,
        width: Float,
        height: Float,
        externalBgBlurStrength: Float?,
        cameraState: EvaluatedCameraState = EvaluatedCameraState(false, 0f, 0f, 0f, 0f, 0f),
        isPlaying: Boolean = false,
        isExport: Boolean = false
    ) {
        val evaluated = KeyframeEvaluator.evaluateClipState(clip, playheadMs)
        val motion = VisualEffectsEngine.computeClipMotion(clip, playheadMs, width, height)
        val combinedAlpha = (evaluated.opacity * motion.alpha).coerceIn(0f, 1f)
        val alphaInt = (combinedAlpha * 255f).roundToInt()
        if (alphaInt <= 0) return

        val grade = clip.colorGrade
        val needsColorFilter = grade.hasAnyAdjustment() &&
            clip.sourceType != MediaSourceType.TEXT_ONLY &&
            clip.sourceType != MediaSourceType.DRAW_OVERLAY

        val layerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
            if (needsColorFilter) {
                colorFilter = ColorMatrixColorFilter(VisualEffectsEngine.buildColorMatrix(grade))
            }
            when (clip.blendMode) {
                BlendModeOption.SCREEN -> xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                BlendModeOption.MULTIPLY -> xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                BlendModeOption.NORMAL -> Unit
            }
        }

        val camProj = Camera3DEvaluator.projectLayer(clip.transform.zDepth, cameraState, width, height)
        val layerBounds = RectF(0f, 0f, width, height)
        val saveCount = canvas.saveLayer(layerBounds, layerPaint)
        val cx = width * 0.5f + evaluated.offsetX * width + motion.translateX + camProj.translateX
        val cy = height * 0.5f + evaluated.offsetY * height + motion.translateY + camProj.translateY

        canvas.translate(cx, cy)
        canvas.rotate(evaluated.rotationDeg + motion.rotationDeg + camProj.rotationDeg)
        val autoInset = computeAutoInsetFactor(clip, currentFrameHasBackground)
        canvas.scale(
            evaluated.scale * motion.scaleX * camProj.scale * autoInset * if (evaluated.flipH) -1f else 1f,
            evaluated.scale * motion.scaleY * camProj.scale * autoInset * if (evaluated.flipV) -1f else 1f
        )
        canvas.translate(-width * 0.5f, -height * 0.5f)

        // Optional Clip Crop Inset
        val cropSave = if (clip.crop.hasCrop()) {
            canvas.save().also {
                canvas.clipRect(
                    width * clip.crop.left,
                    height * clip.crop.top,
                    width * (1f - clip.crop.right),
                    height * (1f - clip.crop.bottom)
                )
            }
        } else -1

        // Optional Geometric Clip Mask Shape (Circle/Oval, Square/Cube, Split, Cinema, Heart, Star) with custom 8-handle bounds + feather/invert
        val clipMaskCfg = clip.maskConfig
        val clipGeoMaskPath = buildClipMaskPath(clip.maskShape, width, height, clipMaskCfg)
        val useAdvancedClipMask = clipGeoMaskPath != null && (clipMaskCfg.featherPx > 0.5f || clipMaskCfg.invert)
        val clipGeoMaskSave = if (clipGeoMaskPath != null && !useAdvancedClipMask) {
            canvas.save().also { canvas.clipPath(clipGeoMaskPath) }
        } else if (useAdvancedClipMask) {
            canvas.saveLayer(0f, 0f, width, height, null)
        } else -1

        // Optional Collage Shape Mask (Torn Paper / Pixel-Heart / Ornate Gold Frame)
        val collageMaskShape = clip.collagePrint.maskShape
        val maskClipPath = CollagePrintAndMaskRenderer.buildMaskPath(collageMaskShape, width, height)
        val maskClipSave = if (maskClipPath != null) {
            canvas.save().also { canvas.clipPath(maskClipPath) }
        } else -1

        val selfBgOnlyBlur = grade.backgroundOnlyBlur &&
            clip.sourceType != MediaSourceType.TEXT_ONLY &&
            clip.sourceType != MediaSourceType.DRAW_OVERLAY
        val effectiveExternalBlur = externalBgBlurStrength ?: camProj.dofBlurStrength.takeIf {
            it > 0.06f && clip.sourceType != MediaSourceType.TEXT_ONLY && clip.sourceType != MediaSourceType.ANIMATED_FRAME
        }

        if (effectiveExternalBlur != null) {
            drawBlurredClip(canvas, clip, playheadMs, width, height, effectiveExternalBlur, isPlaying, isExport)
        } else if (selfBgOnlyBlur && clip.cutout.enabled) {
            drawBlurredClip(canvas, clip, playheadMs, width, height, grade.backgroundBlurStrength, isPlaying, isExport)
            drawClipContent(canvas, clip, playheadMs, width, height, applyCutout = true, isPlaying = isPlaying, isExport = isExport)
        } else if (selfBgOnlyBlur) {
            drawBlurredClip(canvas, clip, playheadMs, width, height, grade.backgroundBlurStrength, isPlaying, isExport)
        } else {
            drawClipContent(canvas, clip, playheadMs, width, height, applyCutout = true, isPlaying = isPlaying, isExport = isExport)
        }

        if (grade.vignette > 0.02f || grade.grain > 0.02f || motion.vhsGlitchStrength > 0.05f) {
            VisualEffectsEngine.drawPostGradingOverlays(
                canvas = canvas,
                width = width,
                height = height,
                grade = grade,
                vhsGlitchStrength = motion.vhsGlitchStrength,
                timeMs = playheadMs
            )
        }

        // Per-clip Collage & Print texture overlay (Ben-Day Halftone, Sunburst, Candy-Stripe, 16mm Film)
        if (clip.collagePrint.effect != com.example.model.CollagePrintEffectType.NONE) {
            CollagePrintAndMaskRenderer.drawCollagePrintOverlay(
                canvas = canvas,
                config = clip.collagePrint,
                width = width,
                height = height,
                timeMs = playheadMs
            )
        }

        // Per-clip "Light & Sunlight" real-time atmospheric optics (Screen/Overlay blended)
        if (clip.lightEffect.type != com.example.model.LightEffectType.NONE) {
            SunlightAndOpticsRenderer.drawLightEffect(
                canvas = canvas,
                config = clip.lightEffect,
                width = width,
                height = height,
                timeMs = playheadMs
            )
        }

        if (maskClipSave >= 0) {
            canvas.restoreToCount(maskClipSave)
            CollagePrintAndMaskRenderer.drawMaskPostBorder(canvas, collageMaskShape, width, height)
        }
        if (clipGeoMaskSave >= 0) {
            if (useAdvancedClipMask && clipGeoMaskPath != null) {
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.BLACK
                    style = Paint.Style.FILL
                    xfermode = PorterDuffXfermode(
                        if (clipMaskCfg.invert) PorterDuff.Mode.DST_OUT else PorterDuff.Mode.DST_IN
                    )
                    if (clipMaskCfg.featherPx > 0.5f) {
                        maskFilter = android.graphics.BlurMaskFilter(
                            clipMaskCfg.featherPx.coerceIn(1f, 96f),
                            android.graphics.BlurMaskFilter.Blur.NORMAL
                        )
                    }
                }
                canvas.drawPath(clipGeoMaskPath, maskPaint)
            }
            canvas.restoreToCount(clipGeoMaskSave)
        }
        if (cropSave >= 0) {
            canvas.restoreToCount(cropSave)
        }

        canvas.restoreToCount(saveCount)
    }

    private fun buildClipMaskPath(
        shape: com.example.model.ClipMaskShape,
        w: Float,
        h: Float,
        cfg: com.example.model.ClipMaskConfig = com.example.model.ClipMaskConfig()
    ): Path? {
        if (shape == com.example.model.ClipMaskShape.NONE) return null
        val path = Path()
        val rx = (w * cfg.widthFraction * 0.5f).coerceIn(w * 0.04f, w * 0.95f)
        val ry = (h * cfg.heightFraction * 0.5f).coerceIn(h * 0.04f, h * 0.95f)
        when (shape) {
            com.example.model.ClipMaskShape.CIRCLE -> {
                // Independent rx & ry allows reshaping Circle smoothly into Oval / Ellipse!
                path.addOval(RectF(-rx, -ry, rx, ry), Path.Direction.CW)
            }
            com.example.model.ClipMaskShape.ROUNDED_RECT -> {
                val r = min(rx, ry) * 0.22f
                path.addRoundRect(RectF(-rx, -ry, rx, ry), r, r, Path.Direction.CW)
            }
            com.example.model.ClipMaskShape.SPLIT_HORIZONTAL -> {
                path.addRect(-rx, -ry, rx, ry, Path.Direction.CW)
            }
            com.example.model.ClipMaskShape.FILMSTRIP -> {
                val r = min(rx, ry) * 0.08f
                path.addRoundRect(RectF(-rx, -ry, rx, ry), r, r, Path.Direction.CW)
            }
            com.example.model.ClipMaskShape.HEART -> {
                path.moveTo(0f, ry * 0.88f)
                path.cubicTo(-rx * 0.98f, ry * 0.24f, -rx * 1.05f, -ry * 0.88f, 0f, -ry * 0.34f)
                path.cubicTo(rx * 1.05f, -ry * 0.88f, rx * 0.98f, ry * 0.24f, 0f, ry * 0.88f)
                path.close()
            }
            com.example.model.ClipMaskShape.STAR -> {
                val innerRatio = 0.44f
                for (i in 0 until 10) {
                    val angle = Math.toRadians(-90.0 + i * 36.0)
                    val mult = if (i % 2 == 0) 1f else innerRatio
                    val px = (cos(angle) * rx * mult).toFloat()
                    val py = (sin(angle) * ry * mult).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            com.example.model.ClipMaskShape.NONE -> return null
        }
        val m = android.graphics.Matrix().apply {
            postRotate(cfg.rotationDeg)
            postTranslate(w * cfg.centerX, h * cfg.centerY)
        }
        path.transform(m)
        return path
    }

    private fun drawBlurredClip(
        canvas: Canvas,
        clip: TimelineClip,
        playheadMs: Long,
        width: Float,
        height: Float,
        strength: Float,
        isPlaying: Boolean = false,
        isExport: Boolean = false
    ) {
        val sampleW = min(320, width.roundToInt().coerceAtLeast(64))
        val sampleH = ((sampleW / width.coerceAtLeast(1f)) * height).roundToInt().coerceAtLeast(64)
        val raw = Bitmap.createBitmap(sampleW, sampleH, Bitmap.Config.ARGB_8888)
        val rawCanvas = Canvas(raw)
        drawClipContent(rawCanvas, clip, playheadMs, sampleW.toFloat(), sampleH.toFloat(), applyCutout = false, isPlaying = isPlaying, isExport = isExport)
        val blurred = VisualEffectsEngine.blurBitmapFast(raw, strength)
        canvas.drawBitmap(blurred, null, RectF(0f, 0f, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
        if (blurred !== raw) blurred.recycle()
        raw.recycle()
    }

    private fun drawClipContent(
        canvas: Canvas,
        clip: TimelineClip,
        playheadMs: Long,
        width: Float,
        height: Float,
        applyCutout: Boolean,
        isPlaying: Boolean = false,
        isExport: Boolean = false
    ) {
        val forwardElapsed = if (clip.isFreezeFrame) {
            clip.freezeTimeMs
        } else {
            clip.sourceTrimStartMs + ((playheadMs - clip.startMs) * clip.speed).toLong()
        }.coerceAtLeast(0L)

        val localElapsed = if (clip.isReversed && !clip.isFreezeFrame) {
            val span = clip.sourceDurationMs.coerceAtLeast(clip.durationMs).coerceAtLeast(1L)
            (span - forwardElapsed).coerceIn(0L, span)
        } else {
            forwardElapsed
        }

        val maskPath = if (applyCutout && clip.cutout.enabled) {
            clip.cutout.manualMaskPath ?: clip.cutout.autoMaskPath
        } else null

        val needsMaskLayer = maskPath != null
        val maskSave = if (needsMaskLayer) {
            canvas.saveLayer(RectF(0f, 0f, width, height), null)
        } else -1

        when (clip.sourceType) {
            MediaSourceType.DEMO_SCENE -> {
                drawDemoScene(
                    canvas = canvas,
                    scene = clip.demoSceneId ?: DemoSceneId.SUNSET_PORTRAIT,
                    timeMs = localElapsed,
                    width = width,
                    height = height,
                    cutoutEnabled = applyCutout && clip.cutout.enabled
                )
            }
            MediaSourceType.DEVICE_IMAGE, MediaSourceType.FREEZE_IMAGE -> {
                clip.mediaPath?.let { path ->
                    getCachedImage(path)?.let { bmp ->
                        if (currentFrameFitContain) {
                            drawBitmapFitContain(canvas, bmp, width, height)
                        } else {
                            drawBitmapCenterCrop(canvas, bmp, width, height)
                        }
                    }
                }
            }
            MediaSourceType.DEVICE_VIDEO -> {
                clip.mediaPath?.let { path ->
                    val frameBmp = if (isExport) {
                        videoPool.getExportFrameBlocking(path, localElapsed)
                    } else {
                        videoPool.getPreviewFrame(path, localElapsed, isPlaying, clip.isReversed, clip.speed)
                    }
                    frameBmp?.let { bmp ->
                        if (currentFrameFitContain) {
                            drawBitmapFitContain(canvas, bmp, width, height)
                        } else {
                            drawBitmapCenterCrop(canvas, bmp, width, height)
                        }
                    }
                }
            }
            MediaSourceType.TEXT_ONLY -> {
                clip.textConfig?.let { cfg ->
                    val clipElapsed = (playheadMs - clip.startMs).coerceAtLeast(0L)
                    drawTextOverlay(canvas, cfg, width, height, clipElapsed, clip.durationMs.coerceAtLeast(1L))
                }
            }
            MediaSourceType.DRAW_OVERLAY -> {
                clip.drawConfig?.let { drawCfg ->
                    val clipElapsed = (playheadMs - clip.startMs).coerceAtLeast(0L)
                    val progress = (clipElapsed.toFloat() / clip.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    VisualEffectsEngine.drawFreehandStrokes(canvas, drawCfg, width, height, progress)
                }
            }
            MediaSourceType.ANIMATED_STICKER -> {
                val st = clip.stickerType ?: AnimatedStickerType.SPARKLE_STAR
                drawAnimatedSticker(canvas, st, localElapsed, width, height)
            }
            MediaSourceType.MOTION_OVERLAY -> {
                val preset = clip.motionOverlayPreset ?: MotionOverlayPreset.LIGHT_LEAK_WARM
                drawMotionOverlay(canvas, preset, localElapsed, width, height)
            }
            MediaSourceType.AI_AVATAR -> {
                val avatarCfg = clip.avatarConfig ?: com.example.model.AvatarOverlayConfig()
                val clipElapsed = (playheadMs - clip.startMs).coerceAtLeast(0L)
                TalkingAvatarRenderer.drawTalkingAvatar(
                    canvas = canvas,
                    config = avatarCfg.copy(bgCutoutEnabled = if (applyCutout) (avatarCfg.bgCutoutEnabled || clip.cutout.enabled) else false),
                    width = width,
                    height = height,
                    clipElapsedMs = clipElapsed,
                    clipDurationMs = clip.durationMs.coerceAtLeast(1L)
                )
            }
            MediaSourceType.ANIMATED_FRAME -> {
                val frameCfg = clip.animatedFrame ?: com.example.model.AnimatedFrameConfig()
                val clipElapsed = (playheadMs - clip.startMs).coerceAtLeast(0L)
                AnimatedFrameRenderer.drawAnimatedFrame(
                    canvas = canvas,
                    config = frameCfg,
                    width = width,
                    height = height,
                    timeMs = clipElapsed,
                    insetFraction = 0.06f
                )
            }
            MediaSourceType.COMPOUND_CLIP -> {
                val nestedTracks = clip.compoundData?.nestedTracks.orEmpty()
                if (nestedTracks.isNotEmpty()) {
                    val localCompTime = ((playheadMs - clip.startMs) * clip.speed).toLong().coerceAtLeast(0L)
                    renderTrackList(
                        canvas = canvas,
                        width = width,
                        height = height,
                        tracks = nestedTracks,
                        playheadMs = localCompTime,
                        cameraState = EvaluatedCameraState(false, 0f, 0f, 0f, 0f, 0f),
                        isPlaying = isPlaying,
                        isExport = isExport
                    )
                }
            }
            MediaSourceType.MAGNIFIER -> {
                val mag = clip.magnifier ?: com.example.model.MagnifierConfig()
                val clipElapsed = (playheadMs - clip.startMs).coerceAtLeast(0L)
                val side = min(width, height) * 0.68f
                val rect = RectF((width - side) * 0.5f, (height - side) * 0.5f, (width + side) * 0.5f, (height + side) * 0.5f)
                val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.centerX(), rect.centerY(), side * 0.6f,
                        intArrayOf(Color.argb(190, 56, 189, 248), Color.argb(120, 30, 41, 59)),
                        null, Shader.TileMode.CLAMP
                    )
                }
                val r = when (mag.lensShape) {
                    com.example.model.MagnifierLensShape.CIRCLE -> side * 0.5f
                    com.example.model.MagnifierLensShape.SQUARE -> side * 0.05f
                    com.example.model.MagnifierLensShape.ROUNDED_SQUARE -> side * 0.22f
                }
                canvas.drawRoundRect(rect, r, r, glassPaint)
                val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(2f, side * 0.04f)
                    color = Color.WHITE
                }
                canvas.drawRoundRect(rect, r, r, rim)
                mag.frame?.let { frameCfg ->
                    AnimatedFrameRenderer.drawAnimatedFrameInBounds(
                        canvas = canvas,
                        config = frameCfg.copy(shape = mag.lensShape.toFrameShape()),
                        bounds = rect,
                        timeMs = clipElapsed
                    )
                }
            }
            MediaSourceType.SPACE_ELEMENT -> {
                val cfg = clip.spaceConfig ?: com.example.model.SpaceElementConfig()
                drawSpaceElement(canvas, cfg, width, height)
            }
            MediaSourceType.SVG_ELEMENT -> {
                val cfg = clip.svgElement ?: com.example.model.VideoSvgElementConfig()
                drawSvgElementClip(canvas, cfg, width, height)
            }
            else -> Unit
        }

        if (needsMaskLayer && maskPath != null) {
            getCachedMask(maskPath)?.let { maskBmp ->
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                }
                canvas.drawBitmap(maskBmp, null, RectF(0f, 0f, width, height), maskPaint)
            }
            canvas.restoreToCount(maskSave)
        }
    }

    private fun drawDemoScene(
        canvas: Canvas,
        scene: DemoSceneId,
        timeMs: Long,
        width: Float,
        height: Float,
        cutoutEnabled: Boolean
    ) {
        if (FeatureTourSceneRenderer.drawFeatureTourScene(canvas, scene, timeMs, width, height)) {
            return
        }
        val tSec = timeMs / 1000f
        when (scene) {
            DemoSceneId.SUNSET_PORTRAIT -> {
                val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, width * 0.25f, height,
                        intArrayOf(
                            Color.rgb(55, 118, 198),
                            Color.rgb(130, 178, 232),
                            Color.rgb(249, 174, 206),
                            Color.rgb(255, 224, 194)
                        ),
                        floatArrayOf(0f, 0.35f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, skyPaint)

                val sunX = width * (0.5f + 0.08f * sin(tSec * 0.7f))
                val sunY = height * (0.34f + 0.03f * cos(tSec * 0.5f))
                val sunRadius = min(width, height) * 0.32f
                val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        sunX, sunY, sunRadius,
                        intArrayOf(Color.argb(235, 255, 250, 232), Color.argb(120, 255, 196, 224), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(sunX, sunY, sunRadius, sunPaint)

                val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(125, 255, 255, 255)
                }
                for (i in 0..3) {
                    val drift = ((tSec * (18f + i * 7f) + i * 160f) % (width + 260f)) - 130f
                    val cy = height * (0.18f + i * 0.14f)
                    canvas.drawOval(RectF(drift - 90f, cy - 28f, drift + 110f, cy + 28f), cloudPaint)
                    canvas.drawOval(RectF(drift - 40f, cy - 42f, drift + 70f, cy + 20f), cloudPaint)
                }

                val hillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(44, 74, 128)
                }
                val hillPath = Path().apply {
                    moveTo(0f, height)
                    lineTo(0f, height * 0.76f)
                    quadTo(width * 0.3f, height * 0.68f, width * 0.6f, height * 0.77f)
                    quadTo(width * 0.85f, height * 0.83f, width, height * 0.73f)
                    lineTo(width, height)
                    close()
                }
                canvas.drawPath(hillPath, hillPaint)
            }

            DemoSceneId.STUDIO_MASCOT -> {
                if (!cutoutEnabled) {
                    canvas.drawRect(0f, 0f, width, height, Paint().apply { color = Color.rgb(255, 245, 250) })
                }
                val bobY = sin(tSec * 2.4f) * (height * 0.016f)
                val targetBmp = if (cutoutEnabled) mascotCutoutBitmap else mascotBitmap
                if (targetBmp != null) {
                    val size = min(width, height) * 0.76f
                    val left = (width - size) * 0.5f
                    val top = (height - size) * 0.52f + bobY
                    canvas.drawBitmap(targetBmp, null, RectF(left, top, left + size, top + size), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                }
            }

            DemoSceneId.NEON_WAVE -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, width, height,
                        intArrayOf(Color.rgb(15, 19, 36), Color.rgb(34, 24, 62), Color.rgb(18, 42, 68)),
                        null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, bgPaint)

                val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(4f, width * 0.008f)
                }
                val colors = intArrayOf(
                    Color.argb(180, 118, 181, 242),
                    Color.argb(180, 249, 162, 202),
                    Color.argb(150, 20, 184, 166)
                )
                for (wIdx in 0..2) {
                    wavePaint.color = colors[wIdx]
                    val path = Path()
                    val baseY = height * (0.35f + wIdx * 0.16f)
                    val amp = height * (0.045f + wIdx * 0.012f)
                    for (step in 0..40) {
                        val x = (step / 40f) * width
                        val angle = (step / 40f) * 2.0 * PI + tSec * (2.2 + wIdx * 0.6)
                        val y = baseY + (sin(angle) * amp).toFloat()
                        if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    canvas.drawPath(path, wavePaint)
                }
            }

            DemoSceneId.DREAMY_PASTEL -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, height,
                        intArrayOf(Color.rgb(227, 240, 252), Color.rgb(255, 232, 243), Color.rgb(248, 250, 252)),
                        null, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width, height, bgPaint)
                val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0..6) {
                    val ox = width * ((0.15f + i * 0.13f + 0.06f * sin(tSec + i)).coerceIn(0.05f, 0.95f))
                    val oy = height * ((0.18f + (i % 4) * 0.22f + 0.05f * cos(tSec * 0.8f + i)).coerceIn(0.05f, 0.95f))
                    orbPaint.color = if (i % 2 == 0) Color.argb(75, 74, 143, 210) else Color.argb(80, 238, 127, 176)
                    canvas.drawCircle(ox, oy, min(width, height) * (0.07f + (i % 3) * 0.03f), orbPaint)
                }
            }

            else -> Unit
        }
    }

    data class CanvasSelectionBounds(
        val centerX: Float,
        val centerY: Float,
        val halfWidth: Float,
        val halfHeight: Float,
        val rotationDeg: Float
    )

    private data class AutoFitTextLayout(
        val lines: List<String>,
        val textSizePx: Float,
        val lineHeight: Float,
        val maxLineWidth: Float,
        val totalHeight: Float
    )

    private fun computeAutoFitTextLayout(
        config: TextOverlayConfig,
        width: Float,
        height: Float
    ): AutoFitTextLayout {
        val rawParagraphs = config.text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("TEXT") }
        val isDevanagari = config.fontPreset == TextFontPreset.NOTO_DEVANAGARI ||
            rawParagraphs.any { para -> para.any { it in '\u0900'..'\u097F' } }
        val lineHeightMult = if (isDevanagari) 1.38f else 1.16f
        val scaleFactor = min(width, height) / 360f
        var textSizePx = (config.fontSizeSp * scaleFactor).coerceIn(16f, width * 0.34f)
        val v1 = config.v1Spec
        val tfBase = typefaces[if (isDevanagari) TextFontPreset.NOTO_DEVANAGARI else config.fontPreset] ?: Typeface.DEFAULT_BOLD
        val tf = if (v1 != null && v1.fontWeight >= 700 && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            Typeface.create(tfBase, v1.fontWeight.coerceIn(100, 1000), false)
        } else tfBase
        val widthRatio = (v1?.maxWidthRatio ?: 0.86f).coerceIn(0.42f, 0.94f)
        val boxPadH = (v1?.backgroundBox?.paddingPx ?: 0f) * 2f
        val extraHorizontalPad = (config.strokeWidthPx * 2f + boxPadH + if (config.karaokeEnabled) 22f else 10f) * scaleFactor
        val maxSafeWidth = (width * widthRatio - extraHorizontalPad).coerceAtLeast(width * 0.42f)
        val maxSafeHeight = height * 0.78f
        val maxCharsLimit = v1?.timing?.maxCharsPerLine?.coerceIn(10, 80)

        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            isFakeBoldText = v1 != null && v1.fontWeight >= 700
            letterSpacing = if (isDevanagari) 0f else config.letterSpacingEm
        }

        fun wrapLinesAt(sizePx: Float): List<String> {
            measurePaint.textSize = sizePx
            val result = mutableListOf<String>()
            for (para in rawParagraphs) {
                val fitsChars = maxCharsLimit == null || para.length <= maxCharsLimit
                if (fitsChars && measurePaint.measureText(para) <= maxSafeWidth) {
                    result += para
                    continue
                }
                val words = para.split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (words.isEmpty()) continue
                var current = words.first()
                for (i in 1 until words.size) {
                    val candidate = "$current ${words[i]}"
                    val candidateFitsChars = maxCharsLimit == null || candidate.length <= maxCharsLimit
                    if (candidateFitsChars && measurePaint.measureText(candidate) <= maxSafeWidth) {
                        current = candidate
                    } else {
                        result += current
                        current = words[i]
                    }
                }
                result += current
            }
            return result.ifEmpty { listOf("TEXT") }
        }

        var wrapped = wrapLinesAt(textSizePx)
        measurePaint.textSize = textSizePx
        var widest = wrapped.maxOfOrNull { measurePaint.measureText(it) } ?: 1f

        // If any single word or wrapped line still exceeds safe width, shrink font smoothly to fit inside 9:16
        if (widest > maxSafeWidth) {
            val shrinkRatio = (maxSafeWidth / widest).coerceIn(0.28f, 1f)
            textSizePx = (textSizePx * shrinkRatio).coerceAtLeast(12f * scaleFactor)
            wrapped = wrapLinesAt(textSizePx)
            measurePaint.textSize = textSizePx
            widest = wrapped.maxOfOrNull { measurePaint.measureText(it) } ?: 1f
        }

        // Clamp total vertical height if many wrapped lines occur (with extra Devanagari matra headroom)
        var lineHeight = textSizePx * lineHeightMult
        var totalHeight = lineHeight * wrapped.size + if (isDevanagari) textSizePx * 0.18f else 0f
        if (totalHeight > maxSafeHeight && totalHeight > 1f) {
            val vShrink = (maxSafeHeight / totalHeight).coerceIn(0.35f, 1f)
            textSizePx = (textSizePx * vShrink).coerceAtLeast(11f * scaleFactor)
            wrapped = wrapLinesAt(textSizePx)
            measurePaint.textSize = textSizePx
            widest = wrapped.maxOfOrNull { measurePaint.measureText(it) } ?: 1f
            lineHeight = textSizePx * lineHeightMult
            totalHeight = lineHeight * wrapped.size + if (isDevanagari) textSizePx * 0.18f else 0f
        }

        return AutoFitTextLayout(
            lines = wrapped,
            textSizePx = textSizePx,
            lineHeight = lineHeight,
            maxLineWidth = widest,
            totalHeight = totalHeight
        )
    }

    /**
     * Computes exact visual bounds of a clip in canvas pixel coordinates so the interactive
     * CapCut-style selection bounding box aligns accurately with the rendered text, sticker, or overlay.
     */
    fun measureClipCanvasBounds(
        clip: TimelineClip,
        width: Float,
        height: Float,
        playheadMs: Long
    ): CanvasSelectionBounds {
        val evaluated = KeyframeEvaluator.evaluateClipState(clip, playheadMs)
        val motion = VisualEffectsEngine.computeClipMotion(clip, playheadMs, width, height)
        val scaleFactor = min(width, height) / 360f

        val (baseHalfW, baseHalfH) = when (clip.sourceType) {
            MediaSourceType.TEXT_ONLY -> {
                val cfg = clip.textConfig
                if (cfg != null) {
                    val layout = computeAutoFitTextLayout(cfg, width, height)
                    val padH = (20f + cfg.strokeWidthPx) * scaleFactor
                    val padV = (14f + cfg.strokeWidthPx * 0.5f) * scaleFactor
                    val hw = (layout.maxLineWidth * 0.5f + padH).coerceAtLeast(width * 0.16f)
                    val hh = (layout.totalHeight * 0.5f + padV).coerceAtLeast(height * 0.045f)
                    hw to hh
                } else {
                    (width * 0.30f) to (height * 0.07f)
                }
            }
            MediaSourceType.ANIMATED_STICKER -> {
                val unit = min(width, height) * 0.24f
                val hw = when (clip.stickerType) {
                    AnimatedStickerType.AUDIO_WAVEFORM, AnimatedStickerType.EQ_BARS, AnimatedStickerType.VIRAL_BADGE -> unit * 1.12f
                    else -> unit * 0.85f
                }
                val hh = when (clip.stickerType) {
                    AnimatedStickerType.VIRAL_BADGE -> unit * 0.54f
                    else -> unit * 0.82f
                }
                hw to hh
            }
            MediaSourceType.DRAW_OVERLAY -> {
                val pts = clip.drawConfig?.strokes?.flatMap { it.points }.orEmpty()
                if (pts.isNotEmpty()) {
                    val minX = pts.minOf { it.x } * width
                    val maxX = pts.maxOf { it.x } * width
                    val minY = pts.minOf { it.y } * height
                    val maxY = pts.maxOf { it.y } * height
                    val hw = max(maxX - width * 0.5f, width * 0.5f - minX).coerceIn(width * 0.18f, width * 0.48f)
                    val hh = max(maxY - height * 0.5f, height * 0.5f - minY).coerceIn(height * 0.12f, height * 0.46f)
                    hw to hh
                } else {
                    (width * 0.34f) to (height * 0.24f)
                }
            }
            MediaSourceType.DEMO_SCENE -> {
                if (clip.demoSceneId == DemoSceneId.STUDIO_MASCOT) {
                    val s = min(width, height) * 0.38f
                    s to s
                } else {
                    (width * 0.44f) to (height * 0.42f)
                }
            }
            MediaSourceType.MAGNIFIER -> {
                val mag = clip.magnifier ?: com.example.model.MagnifierConfig()
                val half = min(width, height) * mag.lensSizeFraction * 0.54f
                half to half
            }
            MediaSourceType.SPACE_ELEMENT -> {
                val sp = clip.spaceConfig ?: com.example.model.SpaceElementConfig()
                (width * sp.widthScale * 0.5f) to (height * sp.heightScale * 0.5f)
            }
            MediaSourceType.SVG_ELEMENT -> {
                val svg = clip.svgElement ?: com.example.model.VideoSvgElementConfig()
                (width * svg.widthFraction * 0.5f) to (height * svg.heightFraction * 0.5f)
            }
            else -> (width * 0.42f) to (height * 0.38f)
        }

        val cx = width * 0.5f + evaluated.offsetX * width + motion.translateX
        val cy = height * 0.5f + evaluated.offsetY * height + motion.translateY
        val effScaleX = (evaluated.scale * motion.scaleX).coerceAtLeast(0.15f)
        val effScaleY = (evaluated.scale * motion.scaleY).coerceAtLeast(0.15f)

        return CanvasSelectionBounds(
            centerX = cx,
            centerY = cy,
            halfWidth = (baseHalfW * effScaleX).coerceIn(width * 0.10f, width * 0.48f),
            halfHeight = (baseHalfH * effScaleY).coerceIn(height * 0.04f, height * 0.47f),
            rotationDeg = evaluated.rotationDeg + motion.rotationDeg
        )
    }

    private fun drawSvgElementClip(
        canvas: Canvas,
        cfg: com.example.model.VideoSvgElementConfig,
        width: Float,
        height: Float
    ) {
        val boxW = (width * cfg.widthFraction).coerceIn(20f, width * 2.2f)
        val boxH = (height * cfg.heightFraction).coerceIn(20f, height * 2.2f)
        canvas.save()
        canvas.translate(width * 0.5f, height * 0.5f)
        when (cfg.kind) {
            "LINE" -> {
                val style = runCatching { com.example.model.VectorConnectorStyle.valueOf(cfg.token) }
                    .getOrDefault(com.example.model.VectorConnectorStyle.STRAIGHT)
                val sx = -boxW * 0.48f
                val ex = boxW * 0.48f
                val sy = 0f
                val ey = 0f
                val cx = 0f
                val cy = if (style == com.example.model.VectorConnectorStyle.CURVED) -boxH * 0.42f else 0f
                val p = com.example.engine.photo.PhotoVectorPaths.buildConnectorPath(style, sx, sy, ex, ey, cx, cy)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = cfg.strokeWidthPx.coerceAtLeast(3f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = cfg.colorArgb.toInt()
                    if (cfg.dashed) pathEffect = android.graphics.DashPathEffect(floatArrayOf(strokeWidth * 2.5f, strokeWidth * 1.8f), 0f)
                }
                canvas.drawPath(p, paint)
                if (cfg.arrowEnd) {
                    val head = max(14f, cfg.strokeWidthPx * 3.2f)
                    val ap = Path().apply {
                        moveTo(ex, ey)
                        lineTo(ex - head, ey - head * 0.55f)
                        lineTo(ex - head, ey + head * 0.55f)
                        close()
                    }
                    canvas.drawPath(ap, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cfg.colorArgb.toInt() })
                }
            }
            "GRAPHIC" -> {
                val gKind = runCatching { com.example.model.VectorGraphicKind.valueOf(cfg.token) }
                    .getOrDefault(com.example.model.VectorGraphicKind.SPARKLE)
                val p = com.example.engine.photo.PhotoVectorPaths.buildGraphicPath(gKind, boxW, boxH)
                canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cfg.colorArgb.toInt() })
            }
            "FRAME" -> {
                val fKind = runCatching { com.example.model.VectorFrameKind.valueOf(cfg.token) }
                    .getOrDefault(com.example.model.VectorFrameKind.CIRCLE)
                val p = com.example.engine.photo.PhotoVectorPaths.buildFramePath(fKind, boxW, boxH)
                canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = cfg.strokeWidthPx.coerceAtLeast(4f)
                    color = cfg.colorArgb.toInt()
                })
            }
            else -> {
                val sKind = runCatching { com.example.model.VectorShapeKind.valueOf(cfg.token) }
                    .getOrDefault(com.example.model.VectorShapeKind.STAR)
                val p = com.example.engine.photo.PhotoVectorPaths.buildShapePath(sKind, boxW, boxH)
                canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cfg.colorArgb.toInt() })
                if (cfg.strokeWidthPx > 0.5f && ((cfg.strokeColorArgb ushr 24) and 0xFF) > 0L) {
                    canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = cfg.strokeWidthPx
                        color = cfg.strokeColorArgb.toInt()
                    })
                }
            }
        }
        canvas.restore()
    }

    private fun drawSpaceElement(
        canvas: Canvas,
        config: com.example.model.SpaceElementConfig,
        width: Float,
        height: Float
    ) {
        val boxW = (width * config.widthScale).coerceIn(width * 0.12f, width * 1.45f)
        val boxH = (height * config.heightScale).coerceIn(height * 0.10f, height * 1.45f)
        val left = (width - boxW) * 0.5f
        val top = (height - boxH) * 0.5f
        val right = left + boxW
        val bottom = top + boxH
        val rect = RectF(left, top, right, bottom)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val minSide = min(boxW, boxH)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = config.matteMode.fillArgb.toInt()
        }
        val path = Path()
        when (config.shapeKind) {
            com.example.model.SpaceShapeKind.RECTANGLE,
            com.example.model.SpaceShapeKind.SQUARE -> {
                val r = minSide * config.cornerRadiusFraction.coerceIn(0f, 0.5f)
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            com.example.model.SpaceShapeKind.CIRCLE -> {
                path.addOval(rect, Path.Direction.CW)
            }
            com.example.model.SpaceShapeKind.TRIANGLE -> {
                path.moveTo(cx, top)
                path.lineTo(right, bottom)
                path.lineTo(left, bottom)
                path.close()
            }
            com.example.model.SpaceShapeKind.DIAMOND -> {
                path.moveTo(cx, top)
                path.lineTo(right, cy)
                path.lineTo(cx, bottom)
                path.lineTo(left, cy)
                path.close()
            }
            com.example.model.SpaceShapeKind.HEXAGON -> {
                val rx = boxW * 0.5f
                val ry = boxH * 0.5f
                for (i in 0 until 6) {
                    val rad = Math.toRadians((60.0 * i) - 30.0)
                    val px = cx + (rx * kotlin.math.cos(rad)).toFloat()
                    val py = cy + (ry * kotlin.math.sin(rad)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            com.example.model.SpaceShapeKind.ARCH -> {
                val archRadius = boxW * 0.5f
                path.moveTo(left, bottom)
                path.lineTo(left, top + archRadius.coerceAtMost(boxH * 0.65f))
                path.arcTo(
                    RectF(left, top, right, top + (archRadius * 2f).coerceAtMost(boxH * 1.2f)),
                    180f,
                    180f,
                    false
                )
                path.lineTo(right, bottom)
                path.close()
            }
            com.example.model.SpaceShapeKind.SPLIT_HORIZONTAL -> {
                val gap = boxH * 0.06f
                val halfH = (boxH - gap) * 0.5f
                val r = minSide * 0.04f
                path.addRoundRect(RectF(left, top, right, top + halfH), r, r, Path.Direction.CW)
                path.addRoundRect(RectF(left, top + halfH + gap, right, bottom), r, r, Path.Direction.CW)
            }
            com.example.model.SpaceShapeKind.SPLIT_VERTICAL -> {
                val gap = boxW * 0.06f
                val halfW = (boxW - gap) * 0.5f
                val r = minSide * 0.04f
                path.addRoundRect(RectF(left, top, left + halfW, bottom), r, r, Path.Direction.CW)
                path.addRoundRect(RectF(left + halfW + gap, top, right, bottom), r, r, Path.Direction.CW)
            }
            com.example.model.SpaceShapeKind.FILM_STRIP -> {
                val r = minSide * 0.04f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
        }

        canvas.drawPath(path, fillPaint)

        // Film strip sprockets if FILM_STRIP
        if (config.shapeKind == com.example.model.SpaceShapeKind.FILM_STRIP) {
            val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (config.matteMode == com.example.model.SpaceMatteMode.BLACK_MATTE) Color.WHITE else Color.BLACK
                alpha = 185
            }
            val holeW = boxW * 0.06f
            val holeH = boxH * 0.055f
            val count = 7
            val stepX = (boxW - holeW * 2f) / (count - 1).coerceAtLeast(1)
            for (i in 0 until count) {
                val hx = left + holeW + i * stepX - holeW * 0.5f
                canvas.drawRoundRect(RectF(hx, top + holeH * 0.5f, hx + holeW, top + holeH * 1.5f), 4f, 4f, holePaint)
                canvas.drawRoundRect(RectF(hx, bottom - holeH * 1.5f, hx + holeW, bottom - holeH * 0.5f), 4f, 4f, holePaint)
            }
        }

        if (config.borderWidthPx > 0.5f) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = config.borderWidthPx * (min(width, height) / 720f).coerceAtLeast(0.75f)
                color = config.borderColorArgb.toInt()
            }
            canvas.drawPath(path, strokePaint)
        }
    }

    /**
     * Renders styled captions with automatic 9:16 safe-boundary word-wrapping and font clamping,
     * Fade-In/Fade-Out (0–800ms), Letter Spacing, 3D Extrude, Neon Outer Glow, Stroke Outline,
     * Drop Shadow, and animated Karaoke Active-Word Pill Boxes.
     */
    private fun drawTextOverlay(
        canvas: Canvas,
        config: TextOverlayConfig,
        width: Float,
        height: Float,
        clipElapsedMs: Long,
        clipDurationMs: Long
    ) {
        val layout = computeAutoFitTextLayout(config, width, height)
        val tf = resolveTextTypeface(config)
        val p3d = config.perspective3d
        val usePerspectiveOrWallBlend = p3d.enabled ||
            (p3d.surfaceBlendMode != com.example.model.WallBlendMode.SOLID_DECAL && p3d.surfaceBlendStrength > 0.02f)

        if (!usePerspectiveOrWallBlend) {
            TextTextureAndAnimPainter.drawStyledText(
                canvas = canvas,
                config = config,
                typeface = tf,
                lines = layout.lines,
                textSizePx = layout.textSizePx,
                lineHeight = layout.lineHeight,
                maxLineWidth = layout.maxLineWidth,
                totalHeight = layout.totalHeight,
                width = width,
                height = height,
                clipElapsedMs = clipElapsedMs,
                clipDurationMs = clipDurationMs,
                isLoopingPreview = false
            )
            return
        }

        // Render text into an offscreen bitmap tightly framing the text box, then project with
        // Matrix.setPolyToPoly 4-corner homography / Corner Fold / Wall-Paint Surface Blend!
        val scaleFactor = min(width, height) / 360f
        val padH = (24f + config.strokeWidthPx + config.glowRadiusPx) * scaleFactor
        val padV = (18f + config.strokeWidthPx + config.glowRadiusPx) * scaleFactor
        val boxW = (layout.maxLineWidth + padH * 2f).coerceIn(width * 0.22f, width * 0.96f)
        val boxH = (layout.totalHeight + padV * 2f).coerceIn(height * 0.08f, height * 0.88f)
        val textBox = RectF(
            width * 0.5f - boxW * 0.5f,
            height * 0.5f - boxH * 0.5f,
            width * 0.5f + boxW * 0.5f,
            height * 0.5f + boxH * 0.5f
        )

        val bmpW = boxW.roundToInt().coerceIn(32, 1080)
        val bmpH = boxH.roundToInt().coerceIn(32, 1080)
        val offscreen = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val offCanvas = Canvas(offscreen)
        offCanvas.save()
        offCanvas.scale(bmpW / boxW, bmpH / boxH)
        offCanvas.translate(-textBox.left, -textBox.top)
        TextTextureAndAnimPainter.drawStyledText(
            canvas = offCanvas,
            config = config,
            typeface = tf,
            lines = layout.lines,
            textSizePx = layout.textSizePx,
            lineHeight = layout.lineHeight,
            maxLineWidth = layout.maxLineWidth,
            totalHeight = layout.totalHeight,
            width = width,
            height = height,
            clipElapsedMs = clipElapsedMs,
            clipDurationMs = clipDurationMs,
            isLoopingPreview = false
        )
        offCanvas.restore()

        Text3DPerspectiveRenderer.drawWarpedTextBitmap(
            canvas = canvas,
            srcBmp = offscreen,
            textBox = textBox,
            cfg = p3d
        )
        offscreen.recycle()
    }

    /**
     * Built-in animated procedural Canvas stickers (Hot, Emoji, Arrows, Audio Waveforms)
     * that animate smoothly at 30fps in both Live Preview and MP4 Export with zero APK bloat.
     */
    private fun drawAnimatedSticker(
        canvas: Canvas,
        sticker: AnimatedStickerType,
        timeMs: Long,
        width: Float,
        height: Float
    ) {
        val t = timeMs / 1000f
        val unit = min(width, height) * 0.24f
        val cx = width * 0.5f
        val cy = height * 0.5f
        val pulse = 1f + 0.08f * sin(t * 5.2f)

        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(pulse, pulse)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (sticker) {
            AnimatedStickerType.FIRE_HOT -> {
                paint.shader = RadialGradient(
                    0f, 0f, unit * 0.9f,
                    intArrayOf(Color.rgb(255, 240, 120), Color.rgb(255, 107, 53), Color.argb(0, 239, 68, 68)),
                    floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, unit * 0.9f, paint)
                paint.shader = null
                val flame = Path().apply {
                    moveTo(0f, -unit * 0.72f + sin(t * 11f) * unit * 0.06f)
                    quadTo(unit * 0.55f, -unit * 0.1f, unit * 0.36f, unit * 0.45f)
                    quadTo(0f, unit * 0.68f, -unit * 0.36f, unit * 0.45f)
                    quadTo(-unit * 0.55f, -unit * 0.1f, 0f, -unit * 0.72f + sin(t * 11f) * unit * 0.06f)
                    close()
                }
                paint.color = Color.rgb(255, 92, 40)
                canvas.drawPath(flame, paint)
                paint.color = Color.rgb(255, 224, 92)
                canvas.save()
                canvas.scale(0.55f, 0.55f)
                canvas.translate(0f, unit * 0.22f)
                canvas.drawPath(flame, paint)
                canvas.restore()
            }

            AnimatedStickerType.VIRAL_BADGE -> {
                val rect = RectF(-unit * 0.95f, -unit * 0.42f, unit * 0.95f, unit * 0.42f)
                paint.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    Color.rgb(74, 143, 210), Color.rgb(232, 111, 165), Shader.TileMode.CLAMP
                )
                canvas.drawRoundRect(rect, unit * 0.4f, unit * 0.4f, paint)
                paint.shader = null
                paint.color = Color.WHITE
                paint.textAlign = Paint.Align.CENTER
                paint.typeface = typefaces[TextFontPreset.ANTON] ?: Typeface.DEFAULT_BOLD
                paint.textSize = unit * 0.42f
                canvas.drawText("100% VIRAL", 0f, unit * 0.15f, paint)
            }

            AnimatedStickerType.CROWN_GLOW -> {
                paint.color = Color.rgb(250, 204, 21)
                paint.setShadowLayer(unit * 0.22f, 0f, 0f, Color.argb(190, 250, 204, 21))
                val crown = Path().apply {
                    moveTo(-unit * 0.65f, unit * 0.38f)
                    lineTo(-unit * 0.75f, -unit * 0.32f)
                    lineTo(-unit * 0.28f, unit * 0.04f)
                    lineTo(0f, -unit * 0.52f)
                    lineTo(unit * 0.28f, unit * 0.04f)
                    lineTo(unit * 0.75f, -unit * 0.32f)
                    lineTo(unit * 0.65f, unit * 0.38f)
                    close()
                }
                canvas.drawPath(crown, paint)
                paint.color = Color.rgb(236, 72, 153)
                canvas.drawCircle(0f, -unit * 0.56f, unit * 0.09f, paint)
            }

            AnimatedStickerType.HEART_POP -> {
                paint.color = Color.rgb(236, 72, 153)
                paint.setShadowLayer(unit * 0.18f, 0f, unit * 0.06f, Color.argb(140, 236, 72, 153))
                val heart = Path().apply {
                    moveTo(0f, unit * 0.58f)
                    cubicTo(-unit * 0.9f, unit * 0.05f, -unit * 0.75f, -unit * 0.72f, 0f, -unit * 0.24f)
                    cubicTo(unit * 0.75f, -unit * 0.72f, unit * 0.9f, unit * 0.05f, 0f, unit * 0.58f)
                    close()
                }
                canvas.drawPath(heart, paint)
                paint.color = Color.argb(170, 255, 255, 255)
                canvas.drawCircle(-unit * 0.26f, -unit * 0.22f, unit * 0.1f, paint)
            }

            AnimatedStickerType.LAUGH_BURST -> {
                paint.color = Color.rgb(251, 191, 36)
                canvas.drawCircle(0f, 0f, unit * 0.66f, paint)
                paint.color = Color.rgb(15, 23, 42)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 0.09f
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(-unit * 0.34f, -unit * 0.18f, -unit * 0.12f, -unit * 0.08f, paint)
                canvas.drawLine(unit * 0.34f, -unit * 0.18f, unit * 0.12f, -unit * 0.08f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawArc(RectF(-unit * 0.36f, -unit * 0.02f, unit * 0.36f, unit * 0.44f), 0f, 180f, true, paint)
                paint.color = Color.rgb(56, 189, 248)
                canvas.drawCircle(-unit * 0.56f, unit * 0.1f + sin(t * 7f) * unit * 0.08f, unit * 0.13f, paint)
                canvas.drawCircle(unit * 0.56f, unit * 0.1f + cos(t * 7f) * unit * 0.08f, unit * 0.13f, paint)
            }

            AnimatedStickerType.SPARKLE_STAR -> {
                val offsets = listOf(
                    Triple(0f, 0f, 1.0f),
                    Triple(-unit * 0.62f, -unit * 0.42f, 0.52f),
                    Triple(unit * 0.58f, unit * 0.42f, 0.46f)
                )
                offsets.forEachIndexed { idx, (ox, oy, sc) ->
                    val tw = sc * (0.85f + 0.25f * sin(t * 6f + idx * 2.1f))
                    canvas.save()
                    canvas.translate(ox, oy)
                    canvas.rotate(sin(t * 2f + idx) * 18f)
                    canvas.scale(tw, tw)
                    paint.color = if (idx == 0) Color.rgb(255, 245, 160) else Color.rgb(125, 211, 252)
                    val star = Path().apply {
                        moveTo(0f, -unit * 0.62f)
                        quadTo(unit * 0.1f, -unit * 0.1f, unit * 0.62f, 0f)
                        quadTo(unit * 0.1f, unit * 0.1f, 0f, unit * 0.62f)
                        quadTo(-unit * 0.1f, unit * 0.1f, -unit * 0.62f, 0f)
                        quadTo(-unit * 0.1f, -unit * 0.1f, 0f, -unit * 0.62f)
                        close()
                    }
                    canvas.drawPath(star, paint)
                    canvas.restore()
                }
            }

            AnimatedStickerType.ARROW_BOUNCE -> {
                val slide = sin(t * 6f) * unit * 0.16f
                canvas.translate(slide, 0f)
                paint.color = Color.rgb(56, 189, 248)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 0.16f
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                paint.setShadowLayer(unit * 0.18f, 0f, 0f, Color.rgb(56, 189, 248))
                val p = Path().apply {
                    moveTo(-unit * 0.72f, 0f)
                    lineTo(unit * 0.52f, 0f)
                    moveTo(unit * 0.12f, -unit * 0.38f)
                    lineTo(unit * 0.58f, 0f)
                    lineTo(unit * 0.12f, unit * 0.38f)
                }
                canvas.drawPath(p, paint)
            }

            AnimatedStickerType.ARROW_CURVED -> {
                paint.color = Color.rgb(192, 132, 252)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 0.14f
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
                paint.setShadowLayer(unit * 0.16f, 0f, 0f, Color.rgb(168, 85, 247))
                val p = Path().apply {
                    moveTo(-unit * 0.65f, -unit * 0.45f)
                    quadTo(unit * 0.25f, -unit * 0.55f, unit * 0.35f, unit * 0.42f)
                    moveTo(unit * 0.04f, unit * 0.22f)
                    lineTo(unit * 0.35f, unit * 0.48f)
                    lineTo(unit * 0.62f, unit * 0.16f)
                }
                canvas.drawPath(p, paint)
            }

            AnimatedStickerType.AUDIO_WAVEFORM -> {
                val barCount = 13
                val totalW = unit * 2.1f
                val step = totalW / barCount
                paint.style = Paint.Style.FILL
                for (i in 0 until barCount) {
                    val norm = kotlin.math.abs(sin(t * 7.5f + i * 0.75f))
                    val barH = unit * (0.22f + 0.78f * norm)
                    val bx = -totalW * 0.5f + i * step + step * 0.15f
                    paint.color = if (i % 2 == 0) Color.rgb(20, 184, 166) else Color.rgb(74, 143, 210)
                    canvas.drawRoundRect(
                        RectF(bx, -barH * 0.5f, bx + step * 0.68f, barH * 0.5f),
                        step * 0.35f, step * 0.35f, paint
                    )
                }
            }

            AnimatedStickerType.EQ_BARS -> {
                val barCount = 9
                val totalW = unit * 1.9f
                val step = totalW / barCount
                paint.style = Paint.Style.FILL
                for (i in 0 until barCount) {
                    val norm = 0.25f + 0.75f * kotlin.math.abs(cos(t * 9.0f + i * 0.9f))
                    val barH = unit * 1.15f * norm
                    val bx = -totalW * 0.5f + i * step + step * 0.14f
                    paint.shader = LinearGradient(
                        0f, unit * 0.5f, 0f, unit * 0.5f - barH,
                        Color.rgb(74, 143, 210), Color.rgb(232, 111, 165), Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(
                        RectF(bx, unit * 0.55f - barH, bx + step * 0.72f, unit * 0.55f),
                        step * 0.3f, step * 0.3f, paint
                    )
                }
            }
        }
        canvas.restore()
    }

    /**
     * Procedural Motion Overlays designed for Screen (light leaks, bokeh, film dust, VHS, neon rays)
     * and Multiply (matte paper texture, moody shadow vignette) blending.
     */
    private fun drawMotionOverlay(
        canvas: Canvas,
        preset: MotionOverlayPreset,
        timeMs: Long,
        width: Float,
        height: Float
    ) {
        val t = timeMs / 1000f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (preset) {
            MotionOverlayPreset.LIGHT_LEAK_WARM -> {
                val lx = width * (0.18f + 0.65f * (0.5f + 0.5f * sin(t * 1.1f)))
                val ly = height * (0.25f + 0.35f * (0.5f + 0.5f * cos(t * 0.8f)))
                paint.shader = RadialGradient(
                    lx, ly, max(width, height) * 0.65f,
                    intArrayOf(
                        Color.argb(230, 255, 168, 76),
                        Color.argb(145, 244, 114, 182),
                        Color.argb(0, 0, 0, 0)
                    ),
                    floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width, height, paint)
            }

            MotionOverlayPreset.BOKEH_DREAM -> {
                for (i in 0..11) {
                    val ox = ((i * 0.17f + t * (0.04f + (i % 3) * 0.02f)) % 1.15f - 0.07f) * width
                    val oy = ((i * 0.23f - t * (0.03f + (i % 4) * 0.015f) + 2f) % 1.15f - 0.07f) * height
                    val r = min(width, height) * (0.05f + (i % 4) * 0.032f)
                    val col = when (i % 3) {
                        0 -> Color.argb(165, 249, 168, 212)
                        1 -> Color.argb(150, 147, 197, 253)
                        else -> Color.argb(140, 253, 230, 138)
                    }
                    paint.shader = RadialGradient(ox, oy, r, intArrayOf(col, Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
                    canvas.drawCircle(ox, oy, r, paint)
                }
            }

            MotionOverlayPreset.FILM_DUST_RETRO -> {
                val frame = (timeMs / 90L).toInt()
                paint.color = Color.argb(160, 245, 242, 235)
                paint.strokeWidth = max(1.5f, width * 0.0025f)
                for (i in 0..24) {
                    val seed = (frame * 7919 + i * 104729) and 0x7FFFFFFF
                    val dx = (seed % 1000) / 1000f * width
                    val dy = ((seed / 1000) % 1000) / 1000f * height
                    canvas.drawCircle(dx, dy, 1.5f + (seed % 3), paint)
                }
                val scratchX = ((frame * 37) % 100) / 100f * width
                paint.color = Color.argb(95, 255, 255, 255)
                canvas.drawLine(scratchX, 0f, scratchX + 2f, height, paint)
            }

            MotionOverlayPreset.VHS_SCANLINES -> {
                paint.color = Color.argb(72, 180, 235, 255)
                val step = max(6f, height * 0.012f)
                var y = (t * 32f) % step
                while (y < height) {
                    canvas.drawRect(0f, y, width, y + step * 0.32f, paint)
                    y += step
                }
                val bandY = ((t * 0.35f) % 1f) * height
                paint.color = Color.argb(95, 56, 189, 248)
                canvas.drawRect(0f, bandY, width, bandY + height * 0.045f, paint)
            }

            MotionOverlayPreset.NEON_CYBER_GRID -> {
                paint.shader = LinearGradient(
                    0f, 0f, width, height,
                    intArrayOf(
                        Color.argb(175, 56, 189, 248),
                        Color.argb(40, 168, 85, 247),
                        Color.argb(175, 236, 72, 153)
                    ),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
                val shift = (t * 85f) % (width * 0.35f)
                for (i in -2..5) {
                    val x = i * width * 0.25f + shift
                    val p = Path().apply {
                        moveTo(x, 0f)
                        lineTo(x + width * 0.09f, 0f)
                        lineTo(x - width * 0.22f, height)
                        lineTo(x - width * 0.31f, height)
                        close()
                    }
                    canvas.drawPath(p, paint)
                }
            }

            MotionOverlayPreset.INK_PAPER_MULTIPLY -> {
                paint.shader = LinearGradient(
                    0f, 0f, width, height,
                    intArrayOf(Color.rgb(228, 222, 210), Color.rgb(208, 198, 185), Color.rgb(235, 228, 218)),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width, height, paint)
                paint.shader = null
                paint.color = Color.argb(65, 95, 82, 70)
                val band = max(8f, height * 0.025f)
                for (i in 0..16) {
                    val ry = (i * 0.062f * height + sin(t + i) * 6f)
                    canvas.drawRect(0f, ry, width, ry + band * 0.22f, paint)
                }
            }

            MotionOverlayPreset.VINTAGE_FRAME_MULTIPLY -> {
                paint.shader = RadialGradient(
                    width * 0.5f, height * 0.5f, max(width, height) * 0.68f,
                    intArrayOf(Color.WHITE, Color.rgb(220, 215, 208), Color.rgb(72, 65, 60)),
                    floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width, height, paint)
            }
        }
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, bmp: Bitmap, targetW: Float, targetH: Float) {
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = max(targetW / bw, targetH / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = (targetW - drawW) * 0.5f
        val top = (targetH - drawH) * 0.5f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawBitmapFitContain(canvas: Canvas, bmp: Bitmap, targetW: Float, targetH: Float) {
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = min(targetW / bw, targetH / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = (targetW - drawW) * 0.5f
        val top = (targetH - drawH) * 0.5f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun getCachedImage(path: String): Bitmap? {
        imageCache.get(path)?.let { return it }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        val maxSide = max(opts.outWidth, opts.outHeight)
        var sample = 1
        while (maxSide / sample > 1280) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = runCatching { BitmapFactory.decodeFile(path, decodeOpts) }.getOrNull() ?: return null
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    postRotate(90f)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    postRotate(270f)
                    postScale(-1f, 1f)
                }
            }
        }
        val finalBmp = if (!matrix.isIdentity) {
            runCatching {
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                    if (it !== raw) raw.recycle()
                }
            }.getOrDefault(raw)
        } else {
            raw
        }
        imageCache.put(path, finalBmp)
        return finalBmp
    }

    private fun getCachedMask(path: String): Bitmap? {
        maskCache.get(path)?.let { return it }
        return runCatching { BitmapFactory.decodeFile(path) }.getOrNull()?.also {
            maskCache.put(path, it)
        }
    }
}
