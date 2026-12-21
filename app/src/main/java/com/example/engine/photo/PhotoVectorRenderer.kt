package com.example.engine.photo

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.UnderlineSpan
import androidx.exifinterface.media.ExifInterface
import com.example.model.PhotoBackgroundKind
import com.example.model.PhotoDesignDocument
import com.example.model.PhotoExportFormat
import com.example.model.PhotoFillType
import com.example.model.PhotoTextAlign
import com.example.model.PhotoTextListStyle
import com.example.model.VectorConnectorStyle
import com.example.model.VectorFillConfig
import com.example.model.VectorFrameKind
import com.example.model.VectorLayer
import com.example.model.VectorLayerKind
import com.example.ui.theme.photoNativeTypeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared high-DPI mathematical vector renderer used identically for:
 *  - Live zoomed interactive viewport (25%..400% with zero bitmap pixelation)
 *  - Project cover thumbnails
 *  - Full-resolution PNG (optional transparency) and JPG export
 */
object PhotoVectorRenderer {

    private val bitmapCache = object : androidx.collection.LruCache<String, Bitmap>(24) {}

    fun clearCache() {
        bitmapCache.evictAll()
    }

    fun evictPath(path: String) {
        bitmapCache.remove(path)
    }

    fun loadDecodedBitmap(path: String?, maxEdgePx: Int = 2048): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        val cacheKey = "$path@$maxEdgePx"
        bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return it }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        while (maxSide / sample > maxEdgePx) sample *= 2

        val decoded = runCatching {
            BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        }.getOrNull() ?: return null

        val rotated = applyExifOrientation(path, decoded)
        bitmapCache.put(cacheKey, rotated)
        return rotated
    }

    private fun applyExifOrientation(path: String, src: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return src
        }
        return runCatching {
            val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            if (out != src) src.recycle()
            out
        }.getOrDefault(src)
    }

    fun buildFillShader(fill: VectorFillConfig, rect: RectF): Shader? {
        if (fill.type == PhotoFillType.SOLID) return null
        val stops = fill.gradientStopsArgb
            .map { it.toInt() }
            .let { if (it.size >= 2) it.toIntArray() else intArrayOf(fill.solidColorArgb.toInt(), 0xFF6366F1.toInt()) }
        return when (fill.type) {
            PhotoFillType.LINEAR_GRADIENT -> {
                val rad = fill.gradientAngleDeg * (PI / 180.0)
                val cx = rect.centerX()
                val cy = rect.centerY()
                val len = hypot(rect.width(), rect.height()) / 2f
                val dx = (cos(rad) * len).toFloat()
                val dy = (sin(rad) * len).toFloat()
                LinearGradient(cx - dx, cy - dy, cx + dx, cy + dy, stops, null, Shader.TileMode.CLAMP)
            }
            PhotoFillType.RADIAL_GRADIENT -> {
                val radius = max(rect.width(), rect.height()) * 0.65f
                RadialGradient(rect.centerX(), rect.centerY(), radius.coerceAtLeast(1f), stops, null, Shader.TileMode.CLAMP)
            }
            PhotoFillType.SOLID -> null
        }
    }

    /**
     * Draws the full document onto [canvas] spanning `(0, 0, doc.widthPx, doc.heightPx)`.
     * Caller should pre-scale/translate [canvas] for live zoom & pan so every vector glyph,
     * Bezier curve, and shape renders at native target pixel crispness with ZERO clipping.
     */
    fun drawDocument(
        context: Context,
        canvas: Canvas,
        doc: PhotoDesignDocument,
        transparentBackground: Boolean = doc.background.transparentOnExport,
        maxBitmapEdgePx: Int = 2048
    ) {
        val pageRect = RectF(0f, 0f, doc.widthPx.toFloat(), doc.heightPx.toFloat())
        canvas.save()
        canvas.clipRect(pageRect)

        // 1. Background
        if (!transparentBackground) {
            val bg = doc.background
            val bgBitmap = if (bg.kind == PhotoBackgroundKind.IMAGE) loadDecodedBitmap(bg.imagePath, maxBitmapEdgePx) else null
            if (bgBitmap != null) {
                drawBitmapCenterCrop(canvas, bgBitmap, pageRect)
            } else {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    val shader = buildFillShader(bg.fill, pageRect)
                    if (shader != null) this.shader = shader else color = bg.fill.solidColorArgb.toInt()
                }
                canvas.drawRect(pageRect, bgPaint)
            }
        }

        // 2. Vector Layers bottom-to-top
        doc.layers.forEach { layer ->
            if (!layer.visible) return@forEach
            drawLayer(context, canvas, layer, maxBitmapEdgePx)
        }

        canvas.restore()
    }

    private fun drawLayer(
        context: Context,
        canvas: Canvas,
        layer: VectorLayer,
        maxBitmapEdgePx: Int
    ) {
        val alphaInt = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
        if (alphaInt <= 0) return

        // Connectors & Freehand strokes live directly in document pixel coordinates
        if (layer.kind == VectorLayerKind.LINE_CONNECTOR) {
            canvas.save()
            drawConnectorLayer(canvas, layer, alphaInt)
            canvas.restore()
            return
        }
        if (layer.kind == VectorLayerKind.FREEHAND) {
            canvas.save()
            drawFreehandLayer(canvas, layer, alphaInt)
            canvas.restore()
            return
        }

        canvas.save()
        canvas.translate(layer.centerX, layer.centerY)
        if (layer.rotationDeg != 0f) canvas.rotate(layer.rotationDeg)
        val sx = if (layer.flipH) -1f else 1f
        val sy = if (layer.flipV) -1f else 1f
        if (sx != 1f || sy != 1f) canvas.scale(sx, sy)

        when (layer.kind) {
            VectorLayerKind.SHAPE -> drawShapeLayer(canvas, layer, alphaInt)
            VectorLayerKind.GRAPHIC -> drawGraphicLayer(canvas, layer, alphaInt)
            VectorLayerKind.FRAME -> drawFrameLayer(canvas, layer, alphaInt, maxBitmapEdgePx)
            VectorLayerKind.IMAGE -> drawImageLayer(canvas, layer, alphaInt, maxBitmapEdgePx)
            VectorLayerKind.TEXT -> drawTextLayer(context, canvas, layer, alphaInt)
            VectorLayerKind.LINE_CONNECTOR, VectorLayerKind.FREEHAND -> Unit
        }
        canvas.restore()
    }

    private fun drawShapeLayer(canvas: Canvas, layer: VectorLayer, alphaInt: Int) {
        val path = PhotoVectorPaths.buildShapePath(layer.shapeKind, layer.width, layer.height, layer.cornerRadiusRatio)
        val localRect = RectF(-layer.width / 2f, -layer.height / 2f, layer.width / 2f, layer.height / 2f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            val shader = buildFillShader(layer.fill, localRect)
            if (shader != null) this.shader = shader else color = layer.fill.solidColorArgb.toInt()
            alpha = (alpha * (alphaInt / 255f)).roundToInt()
        }
        canvas.drawPath(path, fillPaint)

        if (layer.strokeWidthPx > 0.2f && ((layer.strokeColorArgb ushr 24) and 0xFF) > 0L) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.strokeWidthPx
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = layer.strokeColorArgb.toInt()
                alpha = (alpha * (alphaInt / 255f)).roundToInt()
            }
            canvas.drawPath(path, strokePaint)
        }
    }

    private fun drawGraphicLayer(canvas: Canvas, layer: VectorLayer, alphaInt: Int) {
        val path = PhotoVectorPaths.buildGraphicPath(layer.graphicKind, layer.width, layer.height)
        val localRect = RectF(-layer.width / 2f, -layer.height / 2f, layer.width / 2f, layer.height / 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            val shader = buildFillShader(layer.fill, localRect)
            if (shader != null) this.shader = shader else color = layer.fill.solidColorArgb.toInt()
            alpha = (alpha * (alphaInt / 255f)).roundToInt()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawFrameLayer(canvas: Canvas, layer: VectorLayer, alphaInt: Int, maxBitmapEdgePx: Int) {
        val hw = layer.width / 2f
        val hh = layer.height / 2f
        val localRect = RectF(-hw, -hh, hw, hh)
        val framePath = PhotoVectorPaths.buildFramePath(layer.frameKind, layer.width, layer.height)

        // Polaroid outer crisp white card backing
        if (layer.frameKind == VectorFrameKind.POLAROID) {
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = android.graphics.Color.WHITE
                alpha = alphaInt
                setShadowLayer(layer.width * 0.03f, 0f, layer.height * 0.015f, 0x33000000)
            }
            val r = min(layer.width, layer.height) * 0.03f
            canvas.drawRoundRect(localRect, r, r, cardPaint)
        }

        val activePath = if (layer.cutoutEnabled && !layer.cutoutImagePath.isNullOrBlank()) {
            layer.cutoutImagePath
        } else {
            layer.imagePath
        }
        val bmp = loadDecodedBitmap(activePath, maxBitmapEdgePx)

        canvas.save()
        canvas.clipPath(framePath)
        if (bmp != null) {
            val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = alphaInt
            }
            drawBitmapCenterCrop(canvas, bmp, localRect, layer.imageZoom, layer.imagePanX, layer.imagePanY, photoPaint)
        } else {
            // Clean sky-and-hill placeholder vector graphic inside empty frame
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFDCE7F7.toInt()
                alpha = alphaInt
            }
            canvas.drawRect(localRect, bgPaint)
            val hillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF7FA66D.toInt()
                alpha = alphaInt
            }
            val hillPath = Path().apply {
                moveTo(-hw, hh)
                lineTo(-hw, hh * 0.25f)
                quadTo(-hw * 0.3f, -hh * 0.1f, hw * 0.15f, hh * 0.32f)
                quadTo(hw * 0.55f, hh * 0.05f, hw, hh * 0.38f)
                lineTo(hw, hh)
                close()
            }
            canvas.drawPath(hillPath, hillPaint)
            val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                alpha = (alphaInt * 0.92f).roundToInt()
            }
            canvas.drawCircle(-hw * 0.28f, -hh * 0.26f, min(hw, hh) * 0.22f, cloudPaint)
            canvas.drawCircle(0f, -hh * 0.30f, min(hw, hh) * 0.26f, cloudPaint)
            canvas.drawCircle(hw * 0.28f, -hh * 0.24f, min(hw, hh) * 0.19f, cloudPaint)
        }
        canvas.restore()

        if (layer.strokeWidthPx > 0.2f && ((layer.strokeColorArgb ushr 24) and 0xFF) > 0L) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.strokeWidthPx
                color = layer.strokeColorArgb.toInt()
                alpha = alphaInt
            }
            canvas.drawPath(framePath, borderPaint)
        }
    }

    private fun drawImageLayer(canvas: Canvas, layer: VectorLayer, alphaInt: Int, maxBitmapEdgePx: Int) {
        val activePath = if (layer.cutoutEnabled && !layer.cutoutImagePath.isNullOrBlank()) {
            layer.cutoutImagePath
        } else {
            layer.imagePath
        }
        val bmp = loadDecodedBitmap(activePath, maxBitmapEdgePx) ?: return
        val localRect = RectF(-layer.width / 2f, -layer.height / 2f, layer.width / 2f, layer.height / 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
        }
        drawBitmapFitOrCrop(canvas, bmp, localRect, paint)
    }

    private fun drawConnectorLayer(canvas: Canvas, layer: VectorLayer, alphaInt: Int) {
        val path = PhotoVectorPaths.buildConnectorPath(
            style = layer.connectorStyle,
            sx = layer.startX,
            sy = layer.startY,
            ex = layer.endX,
            ey = layer.endY,
            cx = layer.controlX,
            cy = layer.controlY
        )
        val strokeColor = layer.fill.solidColorArgb.toInt()
        val strokeW = layer.strokeWidthPx.coerceAtLeast(2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = strokeColor
            alpha = (alpha * (alphaInt / 255f)).roundToInt()
            if (layer.dashed) {
                pathEffect = DashPathEffect(floatArrayOf(strokeW * 2.8f, strokeW * 1.9f), 0f)
            }
        }
        canvas.drawPath(path, paint)

        val headLen = max(14f, strokeW * 3.6f)
        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = strokeColor
            alpha = (alpha * (alphaInt / 255f)).roundToInt()
        }
        if (layer.arrowEnd) {
            val fromX = when (layer.connectorStyle) {
                VectorConnectorStyle.STRAIGHT -> layer.startX
                VectorConnectorStyle.ELBOW -> layer.controlX
                VectorConnectorStyle.CURVED -> layer.controlX
            }
            val fromY = when (layer.connectorStyle) {
                VectorConnectorStyle.STRAIGHT -> layer.startY
                VectorConnectorStyle.ELBOW -> layer.endY
                VectorConnectorStyle.CURVED -> layer.controlY
            }
            drawArrowHead(canvas, fromX, fromY, layer.endX, layer.endY, headLen, headPaint)
        }
        if (layer.arrowStart) {
            val fromX = when (layer.connectorStyle) {
                VectorConnectorStyle.STRAIGHT -> layer.endX
                VectorConnectorStyle.ELBOW -> layer.controlX
                VectorConnectorStyle.CURVED -> layer.controlX
            }
            val fromY = when (layer.connectorStyle) {
                VectorConnectorStyle.STRAIGHT -> layer.endY
                VectorConnectorStyle.ELBOW -> layer.startY
                VectorConnectorStyle.CURVED -> layer.controlY
            }
            drawArrowHead(canvas, fromX, fromY, layer.startX, layer.startY, headLen, headPaint)
        }
    }

    private fun drawArrowHead(
        canvas: Canvas,
        fromX: Float,
        fromY: Float,
        tipX: Float,
        tipY: Float,
        size: Float,
        paint: Paint
    ) {
        val angle = atan2((tipY - fromY).toDouble(), (tipX - fromX).toDouble())
        val spread = 0.48
        val x1 = (tipX - size * cos(angle - spread)).toFloat()
        val y1 = (tipY - size * sin(angle - spread)).toFloat()
        val x2 = (tipX - size * cos(angle + spread)).toFloat()
        val y2 = (tipY - size * sin(angle + spread)).toFloat()
        val p = Path().apply {
            moveTo(tipX, tipY)
            lineTo(x1, y1)
            lineTo(x2, y2)
            close()
        }
        canvas.drawPath(p, paint)
    }

    private fun drawFreehandLayer(canvas: Canvas, layer: VectorLayer, alphaInt: Int) {
        if (layer.freehandPoints.isEmpty()) return
        val path = PhotoVectorPaths.buildSmoothFreehandPath(layer.freehandPoints)
        val strokeColor = layer.fill.solidColorArgb.toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = layer.strokeWidthPx.coerceAtLeast(2f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = strokeColor
            alpha = (alpha * (alphaInt / 255f)).roundToInt()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawTextLayer(context: Context, canvas: Canvas, layer: VectorLayer, alphaInt: Int) {
        val raw = formatDisplayText(layer)
        if (raw.isEmpty()) return

        val widthInt = layer.width.roundToInt().coerceAtLeast(24)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = photoNativeTypeface(context, layer.fontId, layer.bold, layer.italic)
            textSize = layer.fontSizePx.coerceAtLeast(8f)
            letterSpacing = layer.letterSpacingEm
            val shaderRect = RectF(0f, 0f, widthInt.toFloat(), layer.height.coerceAtLeast(layer.fontSizePx))
            val gradShader = buildFillShader(layer.textFill, shaderRect)
            if (gradShader != null) {
                shader = gradShader
            } else {
                color = layer.textFill.solidColorArgb.toInt()
            }
            alpha = (alpha * (alphaInt / 255f)).roundToInt()
        }

        val styled: CharSequence = if (layer.underline) {
            SpannableString(raw).apply {
                setSpan(UnderlineSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        } else {
            raw
        }

        val align = when (layer.textAlign) {
            PhotoTextAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
            PhotoTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            PhotoTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val layout = StaticLayout.Builder
            .obtain(styled, 0, styled.length, tp, widthInt)
            .setAlignment(align)
            .setLineSpacing(0f, layer.lineHeightMult.coerceIn(0.8f, 2.5f))
            .setIncludePad(false)
            .build()

        canvas.save()
        canvas.translate(-widthInt / 2f, -layout.height / 2f)
        layout.draw(canvas)
        canvas.restore()
    }

    fun formatDisplayText(layer: VectorLayer): String {
        val base = if (layer.uppercase) layer.text.uppercase() else layer.text
        return when (layer.listStyle) {
            PhotoTextListStyle.NONE -> base
            PhotoTextListStyle.BULLET -> base.lines().joinToString("\n") { line ->
                if (line.isBlank() || line.startsWith("• ")) line else "• $line"
            }
            PhotoTextListStyle.NUMBERED -> base.lines().mapIndexed { idx, line ->
                if (line.isBlank()) line else "${idx + 1}. $line"
            }.joinToString("\n")
        }
    }

    private fun drawBitmapCenterCrop(
        canvas: Canvas,
        bmp: Bitmap,
        dest: RectF,
        zoom: Float = 1f,
        panX: Float = 0f,
        panY: Float = 0f,
        paint: Paint? = null
    ) {
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = max(dest.width() / bw, dest.height() / bh) * zoom.coerceAtLeast(1f)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = dest.centerX() - drawW / 2f + panX
        val top = dest.centerY() - drawH / 2f + panY
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), paint)
    }

    private fun drawBitmapFitOrCrop(canvas: Canvas, bmp: Bitmap, dest: RectF, paint: Paint) {
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = min(dest.width() / bw, dest.height() / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = dest.centerX() - drawW / 2f
        val top = dest.centerY() - drawH / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), paint)
    }

    fun renderDocumentToBitmap(
        context: Context,
        doc: PhotoDesignDocument,
        targetWidth: Int,
        targetHeight: Int,
        transparentBackground: Boolean
    ): Bitmap {
        val w = targetWidth.coerceIn(64, 4096)
        val h = targetHeight.coerceIn(64, 4096)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val scaleX = w.toFloat() / doc.widthPx.toFloat().coerceAtLeast(1f)
        val scaleY = h.toFloat() / doc.heightPx.toFloat().coerceAtLeast(1f)
        canvas.save()
        canvas.scale(scaleX, scaleY)
        drawDocument(
            context = context,
            canvas = canvas,
            doc = doc,
            transparentBackground = transparentBackground,
            maxBitmapEdgePx = max(w, h).coerceIn(1024, 3072)
        )
        canvas.restore()
        return bmp
    }

    suspend fun saveThumbnail(context: Context, projectId: String, doc: PhotoDesignDocument): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val maxEdge = 540f
                val scale = min(maxEdge / doc.widthPx.coerceAtLeast(1), maxEdge / doc.heightPx.coerceAtLeast(1)).coerceAtMost(1f)
                val tw = (doc.widthPx * scale).roundToInt().coerceAtLeast(120)
                val th = (doc.heightPx * scale).roundToInt().coerceAtLeast(120)
                val bmp = renderDocumentToBitmap(context, doc, tw, th, transparentBackground = false)
                val dir = File(context.filesDir, "photo_thumbs").apply { mkdirs() }
                val outFile = File(dir, "${projectId}_cover.jpg")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                bmp.recycle()
                outFile.absolutePath
            }.getOrNull()
        }

    suspend fun exportToGallery(
        context: Context,
        title: String,
        doc: PhotoDesignDocument,
        format: PhotoExportFormat,
        transparentBg: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = title.replace(Regex("[^a-zA-Z0-9_\\- ]"), "").trim().ifBlank { "ZuvioDesign" }
            val fileName = "${safeName}_${System.currentTimeMillis()}.${format.extension}"
            val mimeType = if (format == PhotoExportFormat.PNG) "image/png" else "image/jpeg"

            // Preserve full resolution up to 3600px safe memory ceiling
            val maxEdge = max(doc.widthPx, doc.heightPx)
            val downscale = if (maxEdge > 3600) 3600f / maxEdge else 1f
            val outW = (doc.widthPx * downscale).roundToInt().coerceAtLeast(64)
            val outH = (doc.heightPx * downscale).roundToInt().coerceAtLeast(64)

            val bmp = renderDocumentToBitmap(
                context = context,
                doc = doc,
                targetWidth = outW,
                targetHeight = outH,
                transparentBackground = format == PhotoExportFormat.PNG && transparentBg
            )

            val compressFmt = if (format == PhotoExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val quality = if (format == PhotoExportFormat.PNG) 100 else 95

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ZuvioCut")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Unable to create export file in Pictures/ZuvioCut")
                resolver.openOutputStream(uri)?.use { stream ->
                    bmp.compress(compressFmt, quality, stream)
                } ?: error("Unable to write exported image")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                bmp.recycle()
                "Saved ${format.label} (${outW}×${outH}) to Pictures/ZuvioCut"
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "ZuvioCut").apply { mkdirs() }
                val file = File(dir, fileName)
                FileOutputStream(file).use { stream ->
                    bmp.compress(compressFmt, quality, stream)
                }
                bmp.recycle()
                "Saved ${format.label} (${outW}×${outH})"
            }
        }
    }
}
