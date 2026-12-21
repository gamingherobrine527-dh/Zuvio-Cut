package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.model.AnimatedFrameConfig
import com.example.model.AnimatedFrameShape
import com.example.model.AnimatedFrameStyle
import com.example.model.AspectRatioPreset
import com.example.model.AudioStemRole
import com.example.model.CameraKeyframe
import com.example.model.CameraTrackConfig
import com.example.model.ClipKeyframe
import com.example.model.ClipTransform
import com.example.model.CollagePrintConfig
import com.example.model.CollagePrintEffectType
import com.example.model.CutoutConfig
import com.example.model.DemoSceneId
import com.example.model.EasingCurveType
import com.example.model.MediaSourceType
import com.example.model.ProceduralSfxType
import com.example.model.ProjectStatus
import com.example.model.ProjectTimeline
import com.example.model.Text3DPerspectiveConfig
import com.example.model.TextAnimationStyle
import com.example.model.TextFontPreset
import com.example.model.TextOverlayConfig
import com.example.model.TextTextureStyle
import com.example.model.TimelineClip
import com.example.model.TimelineTrack
import com.example.model.TrackType
import com.example.model.VideoProject
import com.example.model.WallBlendMode
import kotlinx.coroutines.flow.first
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportedMediaResult(
    val localPath: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val isVideo: Boolean,
    val isAudio: Boolean,
    val displayName: String
)

class MediaAssetStore(private val context: Context) {
    private val mediaDir: File
        get() = File(context.filesDir, "media").apply { if (!exists()) mkdirs() }

    private val maskDir: File
        get() = File(context.filesDir, "masks").apply { if (!exists()) mkdirs() }

    private val thumbDir: File
        get() = File(context.filesDir, "thumbs").apply { if (!exists()) mkdirs() }

    suspend fun importUriToLocalStorage(
        uri: Uri,
        forcedPrefix: String = "asset"
    ): ImportedMediaResult? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri).orEmpty().lowercase()

        // Query original filename when available for friendly clip titles & extension fallback
        var queriedName: String? = null
        runCatching {
            resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) queriedName = c.getString(0)
            }
        }
        val lowerName = (queriedName ?: uri.lastPathSegment.orEmpty()).lowercase()
        val extFromName = lowerName.substringAfterLast('.', "")

        var isVideo = rawMime.startsWith("video/") || extFromName in setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v")
        var isAudio = !isVideo && (rawMime.startsWith("audio/") || extFromName in setOf("mp3", "m4a", "wav", "aac", "ogg", "flac"))

        val initialExt = when {
            isVideo -> extFromName.takeIf { it in setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v") } ?: "mp4"
            isAudio -> extFromName.takeIf { it in setOf("mp3", "m4a", "wav", "aac", "ogg", "flac") } ?: "m4a"
            rawMime.contains("png") || extFromName == "png" -> "png"
            rawMime.contains("webp") || extFromName == "webp" -> "webp"
            else -> "jpg"
        }
        val tempFile = File(mediaDir, "${forcedPrefix}_${UUID.randomUUID().toString().take(8)}.$initialExt")
        runCatching {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: return@withContext null

            if (!tempFile.exists() || tempFile.length() <= 0L) {
                runCatching { tempFile.delete() }
                return@withContext null
            }

            // Probe container tracks via MediaExtractor when MIME/extension was ambiguous
            var extractorDurationMs = 0L
            var hasVideoTrack = false
            var hasAudioTrack = false
            val extractor = android.media.MediaExtractor()
            try {
                extractor.setDataSource(tempFile.absolutePath)
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val trackMime = fmt.getString(android.media.MediaFormat.KEY_MIME).orEmpty()
                    if (trackMime.startsWith("video/")) hasVideoTrack = true
                    if (trackMime.startsWith("audio/")) hasAudioTrack = true
                    if (fmt.containsKey(android.media.MediaFormat.KEY_DURATION)) {
                        val durMs = fmt.getLong(android.media.MediaFormat.KEY_DURATION) / 1000L
                        if (durMs > extractorDurationMs) extractorDurationMs = durMs
                    }
                }
            } catch (_: Exception) {
                // Non-container image files fail MediaExtractor — expected for JPG/PNG/WebP
            } finally {
                runCatching { extractor.release() }
            }

            if (hasVideoTrack) {
                isVideo = true
                isAudio = false
            } else if (!isVideo && hasAudioTrack) {
                isAudio = true
            }

            // Ensure video/audio files end with a playable extension if originally saved as .jpg
            val outFile = if (isVideo && initialExt == "jpg") {
                val renamed = File(mediaDir, "${tempFile.nameWithoutExtension}.mp4")
                if (tempFile.renameTo(renamed)) renamed else tempFile
            } else if (isAudio && initialExt == "jpg") {
                val renamed = File(mediaDir, "${tempFile.nameWithoutExtension}.m4a")
                if (tempFile.renameTo(renamed)) renamed else tempFile
            } else {
                tempFile
            }

            var durationMs = when {
                extractorDurationMs >= 400L -> extractorDurationMs
                isVideo || isAudio -> 6000L
                else -> 5000L
            }
            var width = 1080
            var height = 1920
            if (isVideo || isAudio) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(outFile.absolutePath)
                    val metaDur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()
                    if (metaDur != null && metaDur >= 400L) {
                        durationMs = metaDur
                    }
                    if (isVideo) {
                        val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                            ?.toIntOrNull() ?: 1080
                        val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                            ?.toIntOrNull() ?: 1920
                        val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                            ?.toIntOrNull() ?: 0
                        if (rot == 90 || rot == 270) {
                            width = h
                            height = w
                        } else {
                            width = w
                            height = h
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    runCatching { retriever.release() }
                }
            } else {
                readImageDimensions(outFile.absolutePath)?.let { (imgW, imgH) ->
                    width = imgW
                    height = imgH
                }
            }

            val cleanTitle = queriedName
                ?.substringBeforeLast('.')
                ?.trim()
                ?.take(22)
                ?.takeIf { it.isNotBlank() }
                ?: when {
                    isVideo -> "Video Clip"
                    isAudio -> "Audio Track"
                    else -> "Image Clip"
                }

            ImportedMediaResult(
                localPath = outFile.absolutePath,
                durationMs = durationMs.coerceAtLeast(500L),
                width = width,
                height = height,
                isVideo = isVideo,
                isAudio = isAudio,
                displayName = cleanTitle
            )
        }.getOrNull()
    }

    suspend fun saveBitmapAsPng(bitmap: Bitmap, directory: String = "masks", prefix: String = "mask"): String =
        withContext(Dispatchers.IO) {
            val targetDir = when (directory) {
                "thumbs" -> thumbDir
                "media" -> mediaDir
                else -> maskDir
            }
            val file = File(targetDir, "${prefix}_${UUID.randomUUID().toString().take(8)}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            file.absolutePath
        }

    suspend fun saveBitmapAsJpeg(
        bitmap: Bitmap,
        directory: String = "thumbs",
        prefix: String = "cover",
        quality: Int = 85
    ): String = withContext(Dispatchers.IO) {
        val targetDir = when (directory) {
            "thumbs" -> thumbDir
            "media" -> mediaDir
            else -> maskDir
        }
        val file = File(targetDir, "${prefix}_${UUID.randomUUID().toString().take(8)}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 98), out)
        }
        file.absolutePath
    }

    /**
     * Generates a crisp local PNG matte image (solid fill with optional inner color stroke/border)
     * so stock and custom Hex mattes behave identically across timeline thumbnails, live preview,
     * transitions, effects, and final MP4 export.
     */
    suspend fun createSolidMatteImage(
        fillColorArgb: Long,
        hasBorder: Boolean = false,
        borderColorArgb: Long = 0xFFFFFFFFL,
        borderWidthFraction: Float = 0.03f,
        widthPx: Int = 1080,
        heightPx: Int = 1920,
        displayName: String = "Color Matte",
        durationMs: Long = 5000L
    ): ImportedMediaResult = withContext(Dispatchers.IO) {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(fillColorArgb.toInt())
        if (hasBorder) {
            val strokePx = (minOf(widthPx, heightPx) * borderWidthFraction.coerceIn(0.008f, 0.14f))
            val half = strokePx * 0.5f
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = strokePx
                color = borderColorArgb.toInt()
            }
            canvas.drawRect(half, half, widthPx - half, heightPx - half, paint)
        }
        val path = saveBitmapAsPng(bmp, directory = "media", prefix = "matte")
        bmp.recycle()
        ImportedMediaResult(
            localPath = path,
            isVideo = false,
            isAudio = false,
            durationMs = durationMs.coerceAtLeast(1000L),
            width = widthPx,
            height = heightPx,
            displayName = displayName
        )
    }

    fun readImageDimensions(path: String): Pair<Int, Int>? {
        val file = File(path)
        if (!file.exists()) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var w = opts.outWidth
        var h = opts.outHeight
        if (w <= 0 || h <= 0) return null
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        if (orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE
        ) {
            val tmp = w
            w = h
            h = tmp
        }
        return w to h
    }

    fun readVideoDimensions(path: String): Pair<Int, Int>? {
        val file = File(path)
        if (!file.exists()) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                ?: return null
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                ?: return null
            if (w <= 0 || h <= 0) return null
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) h to w else w to h
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun probeMediaAspectRatio(path: String, isVideo: Boolean): Float? {
        val dims = if (isVideo) readVideoDimensions(path) else readImageDimensions(path)
        return dims?.let { (w, h) ->
            if (h > 0) w.toFloat() / h.toFloat() else null
        }
    }
}

class ProjectRepository(
    private val projectDao: ProjectDao,
    val assetStore: MediaAssetStore
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val timelineAdapter = moshi.adapter(ProjectTimeline::class.java)

    val projects: Flow<List<VideoProject>> = projectDao.observeAllProjects().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun ensureStarterProjectIfEmpty() = withContext(Dispatchers.IO) {
        val existingList = projectDao.observeAllProjects().first()
        if (existingList.isEmpty()) {
            val demo = createDemoProject("Feature Tour: Zuvio Cut")
            saveProject(demo)
        } else {
            // Auto-refresh legacy demo sample into the Zuvio Cut 12s Feature Tour
            val legacyDemo = existingList.firstOrNull {
                it.title.equals("Text Behind Character Demo", ignoreCase = true) ||
                    it.title.equals("Text Behind Character", ignoreCase = true) ||
                    it.title.equals("Feature Tour: Edit Everything", ignoreCase = true)
            }
            if (legacyDemo != null) {
                val upgraded = createDemoProject("Feature Tour: Zuvio Cut").copy(id = legacyDemo.id)
                saveProject(upgraded)
            }
        }
    }

    suspend fun getProject(id: String): VideoProject? = withContext(Dispatchers.IO) {
        projectDao.getProjectById(id)?.toDomain()
    }

    /**
     * Silently assigns the lowest unused sequential draft name:
     * "Untitled", "Untitled 1", "Untitled 2", ...
     * Never collides even after older drafts are deleted or renamed.
     */
    suspend fun getNextUntitledTitle(): String = withContext(Dispatchers.IO) {
        val existingTitles = projectDao.observeAllProjects().first().map { it.title }
        computeNextUntitledTitle(existingTitles)
    }

    fun computeNextUntitledTitle(existingTitles: Collection<String>): String {
        val normalized = existingTitles.map { it.trim().lowercase() }.toSet()
        if ("untitled" !in normalized) return "Untitled"
        var index = 1
        while ("untitled $index" in normalized) {
            index++
        }
        return "Untitled $index"
    }

    suspend fun saveProject(project: VideoProject, touchLastOpened: Boolean = true) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val updated = project.copy(
            durationMs = project.timeline.totalDurationMs,
            aspectRatio = project.timeline.aspectRatio,
            updatedAt = now,
            lastOpenedAt = if (touchLastOpened) now else project.lastOpenedAt.takeIf { it > 0L } ?: now
        )
        projectDao.upsertProject(updated.toEntity())
    }

    suspend fun markProjectOpened(id: String) = withContext(Dispatchers.IO) {
        val existing = projectDao.getProjectById(id) ?: return@withContext
        projectDao.upsertProject(existing.copy(lastOpenedAt = System.currentTimeMillis()))
    }

    suspend fun renameProject(id: String, newTitle: String) = withContext(Dispatchers.IO) {
        val existing = projectDao.getProjectById(id) ?: return@withContext
        projectDao.upsertProject(
            existing.copy(
                title = newTitle.trim().ifBlank { "Untitled Project" },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleProjectStatus(id: String) = withContext(Dispatchers.IO) {
        val existing = projectDao.getProjectById(id) ?: return@withContext
        val next = if (existing.status == ProjectStatus.COMPLETED.name) {
            ProjectStatus.DRAFT.name
        } else {
            ProjectStatus.COMPLETED.name
        }
        projectDao.upsertProject(existing.copy(status = next, updatedAt = System.currentTimeMillis()))
    }

    suspend fun duplicateProject(id: String): VideoProject? = withContext(Dispatchers.IO) {
        val existing = projectDao.getProjectById(id)?.toDomain() ?: return@withContext null
        val now = System.currentTimeMillis()
        val copy = existing.copy(
            id = UUID.randomUUID().toString(),
            title = "${existing.title} (Copy)",
            status = ProjectStatus.DRAFT,
            updatedAt = now,
            lastOpenedAt = now
        )
        projectDao.upsertProject(copy.toEntity())
        copy
    }

    suspend fun deleteProject(id: String) = withContext(Dispatchers.IO) {
        projectDao.deleteProjectById(id)
    }

    fun createEmptyProject(title: String = "Untitled Edit"): VideoProject {
        val tracks = listOf(
            TimelineTrack(id = "track_video", type = TrackType.VIDEO, name = "Video", zOrder = 0),
            TimelineTrack(id = "track_text", type = TrackType.TEXT, name = "Text", zOrder = 1),
            TimelineTrack(id = "track_overlay", type = TrackType.OVERLAY, name = "Overlay", zOrder = 2),
            TimelineTrack(id = "track_audio", type = TrackType.AUDIO, name = "Audio", zOrder = 3)
        )
        val timeline = ProjectTimeline(aspectRatio = AspectRatioPreset.RATIO_9_16, tracks = tracks)
        val now = System.currentTimeMillis()
        return VideoProject(
            id = UUID.randomUUID().toString(),
            title = title,
            status = ProjectStatus.DRAFT,
            aspectRatio = timeline.aspectRatio,
            durationMs = timeline.totalDurationMs,
            thumbnailPath = null,
            updatedAt = now,
            lastOpenedAt = now,
            timeline = timeline
        )
    }

    fun createDemoProject(title: String = "Feature Tour: Zuvio Cut"): VideoProject {
        // 12-Second Interactive Feature Tour across 4 Editable Showcase Scenes:
        // Scene 1 (00:00–00:03): Multi-Layer & Text Behind Subject + Whoosh/Pop SFX
        // Scene 2 (00:03–00:06): Keyframes & 3D Camera Z-Dolly Zoom + Bass Riser SFX
        // Scene 3 (00:06–00:09): 3D Wall Perspective Warp + Halftone FX + Shutter/Glitch SFX
        // Scene 4 (00:09–00:12): Animated Frame Decoration & 4K Export Ready + Sparkle Chime SFX
        val videoTrack = TimelineTrack(
            id = "track_video",
            type = TrackType.VIDEO,
            name = "Video",
            zOrder = 0,
            clips = listOf(
                TimelineClip(
                    id = "clip_ft_v1",
                    title = "Scene 1 • Multi-Layer",
                    sourceType = MediaSourceType.DEMO_SCENE,
                    demoSceneId = DemoSceneId.FEATURE_TOUR_S1_STUDIO,
                    startMs = 0L,
                    durationMs = 3000L,
                    sourceDurationMs = 3000L,
                    transform = ClipTransform(zDepth = -260f)
                ),
                TimelineClip(
                    id = "clip_ft_v2",
                    title = "Scene 2 • 3D Depth Stage",
                    sourceType = MediaSourceType.DEMO_SCENE,
                    demoSceneId = DemoSceneId.FEATURE_TOUR_S2_DEPTH,
                    startMs = 3000L,
                    durationMs = 3000L,
                    sourceDurationMs = 3000L,
                    transform = ClipTransform(zDepth = -340f)
                ),
                TimelineClip(
                    id = "clip_ft_v3",
                    title = "Scene 3 • Brick Wall",
                    sourceType = MediaSourceType.DEMO_SCENE,
                    demoSceneId = DemoSceneId.FEATURE_TOUR_S3_WALL,
                    startMs = 6000L,
                    durationMs = 3000L,
                    sourceDurationMs = 3000L,
                    transform = ClipTransform(zDepth = -180f),
                    collagePrint = CollagePrintConfig(
                        effect = CollagePrintEffectType.BEN_DAY_HALFTONE,
                        intensity = 0.65f,
                        speed = 1.0f
                    )
                ),
                TimelineClip(
                    id = "clip_ft_v4",
                    title = "Scene 4 • 4K Showcase",
                    sourceType = MediaSourceType.DEMO_SCENE,
                    demoSceneId = DemoSceneId.FEATURE_TOUR_S4_FINALE,
                    startMs = 9000L,
                    durationMs = 3000L,
                    sourceDurationMs = 3000L,
                    transform = ClipTransform(zDepth = -120f)
                )
            )
        )

        val textTrack = TimelineTrack(
            id = "track_text",
            type = TrackType.TEXT,
            name = "Text",
            zOrder = 1, // Deliberately BELOW Overlay (zOrder 2) so Scene 1 text sits behind the subject!
            clips = listOf(
                TimelineClip(
                    id = "clip_ft_t1",
                    title = "TEXT BEHIND SUBJECT",
                    sourceType = MediaSourceType.TEXT_ONLY,
                    startMs = 150L,
                    durationMs = 2750L,
                    sourceDurationMs = 2750L,
                    transform = ClipTransform(offsetY = -0.11f, zDepth = -40f),
                    textConfig = TextOverlayConfig(
                        text = "TEXT BEHIND\nSUBJECT",
                        fontPreset = TextFontPreset.BEBAS_NEUE,
                        fontSizeSp = 82f,
                        textColorArgb = 0xFFFFFFFFL,
                        strokeColorArgb = 0xFF0F172AL,
                        strokeWidthPx = 8f,
                        textureStyle = TextTextureStyle.HOLOGRAPHIC_GLASS,
                        textAnimStyle = TextAnimationStyle.SPRING_POP_IN,
                        extrude3dDepthPx = 7f,
                        extrude3dColorArgb = 0xFF1E3A8AL
                    )
                ),
                TimelineClip(
                    id = "clip_ft_t2",
                    title = "KEYFRAME & 3D CAMERA",
                    sourceType = MediaSourceType.TEXT_ONLY,
                    startMs = 3100L,
                    durationMs = 2800L,
                    sourceDurationMs = 2800L,
                    transform = ClipTransform(offsetY = -0.18f, zDepth = 220f),
                    keyframes = listOf(
                        ClipKeyframe(
                            timestampMs = 0L,
                            offsetX = -0.16f,
                            offsetY = -0.22f,
                            scale = 0.78f,
                            rotationDeg = -6f,
                            opacity = 0.35f,
                            easingToNext = EasingCurveType.SMOOTH_BOUNCE
                        ),
                        ClipKeyframe(
                            timestampMs = 1100L,
                            offsetX = 0f,
                            offsetY = -0.16f,
                            scale = 1.06f,
                            rotationDeg = 0f,
                            opacity = 1f,
                            easingToNext = EasingCurveType.EASE_IN_OUT
                        ),
                        ClipKeyframe(
                            timestampMs = 2600L,
                            offsetX = 0.08f,
                            offsetY = -0.12f,
                            scale = 0.96f,
                            rotationDeg = 3f,
                            opacity = 1f
                        )
                    ),
                    textConfig = TextOverlayConfig(
                        text = "KEYFRAME MOTION\n& 3D CAMERA",
                        fontPreset = TextFontPreset.MONTSERRAT,
                        fontSizeSp = 54f,
                        textColorArgb = 0xFFFDE047L,
                        strokeColorArgb = 0xFF0F172AL,
                        strokeWidthPx = 7f,
                        glowColorArgb = 0xFF38BDF8L,
                        glowRadiusPx = 10f,
                        textureStyle = TextTextureStyle.LIQUID_GOLD_FOIL,
                        textAnimStyle = TextAnimationStyle.ELASTIC_BOUNCE
                    )
                ),
                TimelineClip(
                    id = "clip_ft_t3",
                    title = "3D PERSPECTIVE WARP",
                    sourceType = MediaSourceType.TEXT_ONLY,
                    startMs = 6100L,
                    durationMs = 2800L,
                    sourceDurationMs = 2800L,
                    transform = ClipTransform(offsetY = -0.02f, zDepth = 80f),
                    textConfig = TextOverlayConfig(
                        text = "3D PERSPECTIVE\nWARP",
                        fontPreset = TextFontPreset.ANTON,
                        fontSizeSp = 66f,
                        textColorArgb = 0xFFFFF7EDL,
                        strokeColorArgb = 0xFF1C1917L,
                        strokeWidthPx = 6f,
                        textureStyle = TextTextureStyle.DISTRESSED_GRUNGE,
                        textAnimStyle = TextAnimationStyle.NONE,
                        perspective3d = Text3DPerspectiveConfig(
                            enabled = true,
                            tiltXDeg = 10f,
                            turnYDeg = -28f,
                            spinZDeg = -4f,
                            perspectiveDistance = 0.58f,
                            extrusionDepth = 9f,
                            cornerFoldEnabled = false,
                            surfaceBlendMode = WallBlendMode.STONE_BRICK_OVERLAY,
                            surfaceBlendStrength = 0.34f
                        )
                    )
                ),
                TimelineClip(
                    id = "clip_ft_t4",
                    title = "NO WATERMARK • 4K READY",
                    sourceType = MediaSourceType.TEXT_ONLY,
                    startMs = 9150L,
                    durationMs = 2750L,
                    sourceDurationMs = 2750L,
                    transform = ClipTransform(offsetY = 0.16f, zDepth = 160f),
                    textConfig = TextOverlayConfig(
                        text = "NO WATERMARK\n4K READY",
                        fontPreset = TextFontPreset.SYNE,
                        fontSizeSp = 54f,
                        textColorArgb = 0xFFFFFFFFL,
                        strokeColorArgb = 0xFF1E1B4BL,
                        strokeWidthPx = 7f,
                        glowColorArgb = 0xFFF472B6L,
                        glowRadiusPx = 14f,
                        textureStyle = TextTextureStyle.GLITTER_SPARKLE,
                        textAnimStyle = TextAnimationStyle.SPRING_POP_IN
                    )
                )
            )
        )

        val overlayTrack = TimelineTrack(
            id = "track_overlay",
            type = TrackType.OVERLAY,
            name = "Overlay",
            zOrder = 2,
            clips = listOf(
                TimelineClip(
                    id = "clip_ft_o1",
                    title = "Foreground Subject Cutout",
                    sourceType = MediaSourceType.DEMO_SCENE,
                    demoSceneId = DemoSceneId.STUDIO_MASCOT,
                    startMs = 0L,
                    durationMs = 3000L,
                    sourceDurationMs = 3000L,
                    transform = ClipTransform(scale = 0.90f, offsetY = 0.14f, zDepth = 240f),
                    cutout = CutoutConfig(enabled = true, maskThreshold = 0.5f, edgeFeatherPx = 4f)
                ),
                TimelineClip(
                    id = "clip_ft_o2",
                    title = "Parallax Floating Badge",
                    sourceType = MediaSourceType.ANIMATED_STICKER,
                    stickerType = com.example.model.AnimatedStickerType.SPARKLE_STAR,
                    startMs = 3100L,
                    durationMs = 2800L,
                    sourceDurationMs = 2800L,
                    transform = ClipTransform(scale = 0.95f, offsetX = 0.24f, offsetY = 0.16f, zDepth = 380f),
                    keyframes = listOf(
                        ClipKeyframe(timestampMs = 0L, offsetX = 0.28f, offsetY = 0.24f, scale = 0.7f, easingToNext = EasingCurveType.EASE_IN_OUT),
                        ClipKeyframe(timestampMs = 1400L, offsetX = -0.22f, offsetY = 0.14f, scale = 1.15f, easingToNext = EasingCurveType.SMOOTH_BOUNCE),
                        ClipKeyframe(timestampMs = 2700L, offsetX = 0.18f, offsetY = 0.18f, scale = 0.95f)
                    )
                ),
                TimelineClip(
                    id = "clip_ft_o4",
                    title = "Rainbow Pearls Frame",
                    sourceType = MediaSourceType.ANIMATED_FRAME,
                    startMs = 9000L,
                    durationMs = 3000L,
                    sourceDurationMs = 3000L,
                    transform = ClipTransform(scale = 1.0f, zDepth = 320f),
                    animatedFrame = AnimatedFrameConfig(
                        style = AnimatedFrameStyle.RAINBOW_PEARLS,
                        colorVariantIndex = 0,
                        shape = AnimatedFrameShape.RECT,
                        animationSpeed = 1.1f
                    )
                )
            )
        )

        val audioBeatsTrack = TimelineTrack(
            id = "track_audio_beats",
            type = TrackType.AUDIO,
            name = "Beats",
            zOrder = 3,
            audioStemRole = AudioStemRole.BEATS,
            trackVolume = 0.75f,
            clips = listOf(
                TimelineClip(
                    id = "clip_ft_a_groove",
                    title = "Lo-Fi Studio Groove",
                    sourceType = MediaSourceType.DEMO_AUDIO,
                    demoAudioStem = AudioStemRole.BEATS,
                    proceduralSfx = ProceduralSfxType.LOFI_GROOVE,
                    startMs = 0L,
                    durationMs = 12000L,
                    sourceDurationMs = 12000L,
                    volume = 0.85f
                )
            )
        )

        val audioSfxTrack = TimelineTrack(
            id = "track_audio_sfx",
            type = TrackType.AUDIO,
            name = "SFX",
            zOrder = 4,
            audioStemRole = AudioStemRole.SFX,
            trackVolume = 1.0f,
            clips = listOf(
                TimelineClip(
                    id = "clip_ft_sfx1",
                    title = "Whoosh + Pop",
                    sourceType = MediaSourceType.DEMO_AUDIO,
                    demoAudioStem = AudioStemRole.SFX,
                    proceduralSfx = ProceduralSfxType.WHOOSH_POP,
                    startMs = 120L,
                    durationMs = 1400L,
                    sourceDurationMs = 1400L,
                    volume = 1.0f
                ),
                TimelineClip(
                    id = "clip_ft_sfx2",
                    title = "Bass Drop / Riser",
                    sourceType = MediaSourceType.DEMO_AUDIO,
                    demoAudioStem = AudioStemRole.SFX,
                    proceduralSfx = ProceduralSfxType.BASS_RISER,
                    startMs = 3000L,
                    durationMs = 2600L,
                    sourceDurationMs = 2600L,
                    volume = 1.0f
                ),
                TimelineClip(
                    id = "clip_ft_sfx3",
                    title = "Shutter / Glitch",
                    sourceType = MediaSourceType.DEMO_AUDIO,
                    demoAudioStem = AudioStemRole.SFX,
                    proceduralSfx = ProceduralSfxType.SHUTTER_GLITCH,
                    startMs = 6050L,
                    durationMs = 1800L,
                    sourceDurationMs = 1800L,
                    volume = 1.0f
                ),
                TimelineClip(
                    id = "clip_ft_sfx4",
                    title = "Sparkle Chime",
                    sourceType = MediaSourceType.DEMO_AUDIO,
                    demoAudioStem = AudioStemRole.SFX,
                    proceduralSfx = ProceduralSfxType.SPARKLE_CHIME,
                    startMs = 9050L,
                    durationMs = 2400L,
                    sourceDurationMs = 2400L,
                    volume = 1.0f
                )
            )
        )

        val camera3d = CameraTrackConfig(
            enabled = true,
            keyframes = listOf(
                CameraKeyframe(timestampMs = 0L, panX = 0f, panY = 0f, zoomZ = 0f, tiltDeg = 0f, dofBlur = 0f, easingToNext = EasingCurveType.EASE_IN_OUT),
                CameraKeyframe(timestampMs = 3000L, panX = -0.04f, panY = 0.02f, zoomZ = -40f, tiltDeg = -2.5f, dofBlur = 0.1f, easingToNext = EasingCurveType.EASE_IN_OUT),
                CameraKeyframe(timestampMs = 4600L, panX = 0.08f, panY = -0.04f, zoomZ = 210f, tiltDeg = 4.0f, dofBlur = 0.25f, easingToNext = EasingCurveType.SMOOTH_BOUNCE),
                CameraKeyframe(timestampMs = 6000L, panX = 0f, panY = 0f, zoomZ = 0f, tiltDeg = 0f, dofBlur = 0f, easingToNext = EasingCurveType.EASE_IN_OUT),
                CameraKeyframe(timestampMs = 12000L, panX = 0f, panY = 0f, zoomZ = 35f, tiltDeg = 0f, dofBlur = 0f)
            )
        )

        val timeline = ProjectTimeline(
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            tracks = listOf(videoTrack, textTrack, overlayTrack, audioBeatsTrack, audioSfxTrack),
            camera3d = camera3d
        )
        val now = System.currentTimeMillis()
        return VideoProject(
            id = UUID.randomUUID().toString(),
            title = title,
            status = ProjectStatus.DRAFT,
            aspectRatio = timeline.aspectRatio,
            durationMs = timeline.totalDurationMs,
            thumbnailPath = null,
            updatedAt = now,
            lastOpenedAt = now,
            timeline = timeline
        )
    }

    private fun ProjectEntity.toDomain(): VideoProject {
        val parsedTimeline = runCatching { timelineAdapter.fromJson(timelineJson) }.getOrNull()
            ?: createEmptyProject(title).timeline
        return VideoProject(
            id = id,
            title = title,
            status = runCatching { ProjectStatus.valueOf(status) }.getOrDefault(ProjectStatus.DRAFT),
            aspectRatio = runCatching { AspectRatioPreset.valueOf(aspectRatio) }
                .getOrDefault(AspectRatioPreset.RATIO_9_16),
            durationMs = durationMs,
            thumbnailPath = thumbnailPath,
            updatedAt = updatedAt,
            lastOpenedAt = if (lastOpenedAt > 0L) lastOpenedAt else updatedAt,
            isCustomCover = isCustomCover,
            timeline = parsedTimeline
        )
    }

    private fun VideoProject.toEntity(): ProjectEntity {
        return ProjectEntity(
            id = id,
            title = title,
            status = status.name,
            aspectRatio = aspectRatio.name,
            durationMs = durationMs,
            thumbnailPath = thumbnailPath,
            updatedAt = updatedAt,
            lastOpenedAt = if (lastOpenedAt > 0L) lastOpenedAt else updatedAt,
            isCustomCover = isCustomCover,
            timelineJson = timelineAdapter.toJson(timeline)
        )
    }
}
