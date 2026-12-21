package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class RefineBrushMode {
    ERASE,
    REPAIR,
    MAGIC_EDGE
}

data class ConfidenceMaskData(
    val width: Int,
    val height: Int,
    val confidences: FloatArray
)

data class HumanMaskResult(
    val mask: ConfidenceMaskData?,
    val humanDetected: Boolean
)

class SegmentationEngine {

    private val segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        Segmentation.getClient(options)
    }

    /**
     * Strict human/person-only segmentation for effects marked `"requiresHuman": true`
     * (e.g. Vibrant Star Power). Does NOT fall back to color-matte extraction so non-human
     * scenes report `humanDetected = false` accurately.
     */
    suspend fun computeHumanOnlyMask(source: Bitmap): HumanMaskResult = withContext(Dispatchers.Default) {
        val scaled = scaleForSegmentation(source, maxDim = 512)
        val mlConfidence = runCatching { runMlKitSegmentation(scaled) }.getOrNull()
        if (mlConfidence == null) {
            return@withContext HumanMaskResult(mask = null, humanDetected = false)
        }
        val strongCount = mlConfidence.confidences.count { it > 0.55f }
        val fgFraction = strongCount.toFloat() / mlConfidence.confidences.size.coerceAtLeast(1)
        val detected = fgFraction in 0.03f..0.96f
        HumanMaskResult(
            mask = if (detected) mlConfidence else null,
            humanDetected = detected
        )
    }

    /**
     * Runs on-device ML Kit Selfie Segmentation to extract raw [0f..1f] foreground confidence
     * values per pixel. If the bitmap is an illustrated sticker or graphic where selfie detection
     * finds <2% foreground, smoothly falls back to edge-connected background color matte extraction
     * so both photos/videos and illustrated stickers cut out cleanly.
     */
    suspend fun computeConfidenceMask(source: Bitmap): ConfidenceMaskData = withContext(Dispatchers.Default) {
        val scaled = scaleForSegmentation(source, maxDim = 512)
        val mlConfidence = runCatching { runMlKitSegmentation(scaled) }.getOrNull()

        if (mlConfidence != null) {
            val fgFraction = mlConfidence.confidences.count { it > 0.45f }.toFloat() /
                mlConfidence.confidences.size.coerceAtLeast(1)
            if (fgFraction in 0.03f..0.96f) {
                return@withContext mlConfidence
            }
        }
        // Smart graphic/character corner-key fallback for flat illustrations & stickers
        computeColorMatteConfidence(scaled)
    }

    private suspend fun runMlKitSegmentation(bitmap: Bitmap): ConfidenceMaskData =
        suspendCancellableCoroutine { cont ->
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            segmenter.process(inputImage)
                .addOnSuccessListener { mask ->
                    val w = mask.width
                    val h = mask.height
                    val buffer = mask.buffer
                    buffer.rewind()
                    val floats = FloatArray(w * h)
                    for (i in floats.indices) {
                        floats[i] = buffer.float.coerceIn(0f, 1f)
                    }
                    if (cont.isActive) {
                        cont.resume(ConfidenceMaskData(w, h, floats))
                    }
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resumeWithException(e)
                }
        }

    private fun computeColorMatteConfidence(bitmap: Bitmap): ConfidenceMaskData {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // Sample 4 corners to estimate backdrop color
        val corners = listOf(
            pixels[0],
            pixels[w - 1],
            pixels[(h - 1) * w],
            pixels[h * w - 1]
        )
        val bgR = corners.map { Color.red(it) }.average()
        val bgG = corners.map { Color.green(it) }.average()
        val bgB = corners.map { Color.blue(it) }.average()

        val conf = FloatArray(w * h)
        for (i in pixels.indices) {
            val px = pixels[i]
            val a = Color.alpha(px)
            if (a < 20) {
                conf[i] = 0f
            } else {
                val dr = Color.red(px) - bgR
                val dg = Color.green(px) - bgG
                val db = Color.blue(px) - bgB
                val dist = sqrt(dr * dr + dg * dg + db * db).toFloat()
                // Normalize distance into smooth [0..1] foreground confidence
                conf[i] = ((dist - 14f) / 68f).coerceIn(0f, 1f)
            }
        }
        return ConfidenceMaskData(w, h, conf)
    }

    /**
     * Converts raw per-pixel confidences into an ARGB_8888 alpha mask bitmap applying
     * threshold and separable box-blur edge feathering.
     */
    fun buildMaskBitmap(
        data: ConfidenceMaskData,
        threshold: Float,
        edgeFeatherPx: Float
    ): Bitmap {
        val w = data.width
        val h = data.height
        val rawAlpha = FloatArray(w * h)
        val softness = (edgeFeatherPx / 24f).coerceIn(0.02f, 0.45f) * 0.35f + 0.02f
        val low = (threshold - softness).coerceIn(0f, 1f)
        val high = (threshold + softness).coerceIn(low + 0.01f, 1f)

        for (i in rawAlpha.indices) {
            val c = data.confidences[i]
            rawAlpha[i] = when {
                c <= low -> 0f
                c >= high -> 1f
                else -> (c - low) / (high - low)
            }
        }

        val radius = edgeFeatherPx.roundToInt().coerceIn(0, 14)
        val blurred = if (radius > 0) boxBlurAlpha(rawAlpha, w, h, radius) else rawAlpha

        val pixels = IntArray(w * h)
        for (i in pixels.indices) {
            val a = (blurred[i] * 255f).roundToInt().coerceIn(0, 255)
            pixels[i] = Color.argb(a, 255, 255, 255)
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    private fun boxBlurAlpha(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val temp = FloatArray(w * h)
        val dst = FloatArray(w * h)
        val kernelSize = (radius * 2 + 1).toFloat()

        // Horizontal pass
        for (y in 0 until h) {
            val rowOffset = y * w
            var sum = 0f
            for (k in -radius..radius) {
                sum += src[rowOffset + k.coerceIn(0, w - 1)]
            }
            for (x in 0 until w) {
                temp[rowOffset + x] = sum / kernelSize
                val removeIdx = (x - radius).coerceIn(0, w - 1)
                val addIdx = (x + radius + 1).coerceIn(0, w - 1)
                sum += src[rowOffset + addIdx] - src[rowOffset + removeIdx]
            }
        }

        // Vertical pass
        for (x in 0 until w) {
            var sum = 0f
            for (k in -radius..radius) {
                sum += temp[k.coerceIn(0, h - 1) * w + x]
            }
            for (y in 0 until h) {
                dst[y * w + x] = sum / kernelSize
                val removeIdx = (y - radius).coerceIn(0, h - 1)
                val addIdx = (y + radius + 1).coerceIn(0, h - 1)
                sum += temp[addIdx * w + x] - temp[removeIdx * w + x]
            }
        }
        return dst
    }

    /**
     * Paints a manual erase, repair, or color-similarity magic edge-aware brush dab directly
     * onto [maskBitmap] in mask coordinates.
     */
    fun applyBrushDab(
        maskBitmap: Bitmap,
        sourceBitmap: Bitmap?,
        cx: Float,
        cy: Float,
        radiusPx: Float,
        hardness: Float, // 0.1f..1.0f
        mode: RefineBrushMode
    ) {
        val r = radiusPx.coerceAtLeast(2f)
        if (mode != RefineBrushMode.MAGIC_EDGE || sourceBitmap == null) {
            val canvas = Canvas(maskBitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val innerStop = hardness.coerceIn(0.05f, 0.98f)
            paint.shader = RadialGradient(
                cx,
                cy,
                r,
                intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT),
                floatArrayOf(0f, innerStop, 1f),
                Shader.TileMode.CLAMP
            )
            paint.xfermode = if (mode == RefineBrushMode.ERASE) {
                PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            } else {
                PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
            }
            canvas.drawCircle(cx, cy, r, paint)
            return
        }

        // Magic Edge-Aware Brush: samples color at center (cx, cy) and erases pixels with similar color
        val mw = maskBitmap.width
        val mh = maskBitmap.height
        val sw = sourceBitmap.width
        val sh = sourceBitmap.height

        val sampleX = ((cx / mw) * sw).roundToInt().coerceIn(0, sw - 1)
        val sampleY = ((cy / mh) * sh).roundToInt().coerceIn(0, sh - 1)
        val seedColor = sourceBitmap.getPixel(sampleX, sampleY)
        val seedR = Color.red(seedColor)
        val seedG = Color.green(seedColor)
        val seedB = Color.blue(seedColor)

        val minX = max(0, (cx - r).toInt())
        val maxX = min(mw - 1, (cx + r).toInt())
        val minY = max(0, (cy - r).toInt())
        val maxY = min(mh - 1, (cy + r).toInt())
        val bw = maxX - minX + 1
        val bh = maxY - minY + 1
        if (bw <= 0 || bh <= 0) return

        val maskPatch = IntArray(bw * bh)
        maskBitmap.getPixels(maskPatch, 0, bw, minX, minY, bw, bh)

        val tolerance = 48f + (1f - hardness) * 65f // softer hardness = wider color tolerance

        for (py in 0 until bh) {
            val y = minY + py
            val sy = ((y.toFloat() / mh) * sh).roundToInt().coerceIn(0, sh - 1)
            for (px in 0 until bw) {
                val x = minX + px
                val dist = hypot(x - cx, y - cy)
                if (dist > r) continue

                val sx = ((x.toFloat() / mw) * sw).roundToInt().coerceIn(0, sw - 1)
                val srcPx = sourceBitmap.getPixel(sx, sy)
                val dr = (Color.red(srcPx) - seedR).toFloat()
                val dg = (Color.green(srcPx) - seedG).toFloat()
                val db = (Color.blue(srcPx) - seedB).toFloat()
                val colorDist = sqrt(dr * dr + dg * dg + db * db)

                if (colorDist < tolerance) {
                    val spatialWeight = (1f - (dist / r)).coerceIn(0f, 1f)
                    val colorWeight = (1f - (colorDist / tolerance)).coerceIn(0f, 1f)
                    val eraseStrength = (spatialWeight * colorWeight * 1.4f).coerceIn(0f, 1f)

                    val idx = py * bw + px
                    val curAlpha = Color.alpha(maskPatch[idx])
                    val nextAlpha = (curAlpha * (1f - eraseStrength)).roundToInt().coerceIn(0, 255)
                    maskPatch[idx] = Color.argb(nextAlpha, 255, 255, 255)
                }
            }
        }
        maskBitmap.setPixels(maskPatch, 0, bw, minX, minY, bw, bh)
    }

    fun applyMaskToBitmap(source: Bitmap, mask: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, 0f, 0f, paint)
        val scaledMask = if (mask.width != source.width || mask.height != source.height) {
            Bitmap.createScaledBitmap(mask, source.width, source.height, true)
        } else {
            mask
        }
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        canvas.drawBitmap(scaledMask, 0f, 0f, paint)
        if (scaledMask !== mask) scaledMask.recycle()
        return out
    }

    private fun scaleForSegmentation(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = max(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).roundToInt().coerceAtLeast(16),
            (src.height * ratio).roundToInt().coerceAtLeast(16),
            true
        )
    }
}
