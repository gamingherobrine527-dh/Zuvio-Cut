package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.CreatorFxCatalog
import com.example.model.AppliedEffectConfig
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure 2D Android Canvas renderer for Zuvio Cut's 5 built-in Creator FX Tools:
 *  - Matchcut    : Frame-stepped newspaper/magazine cutout highlight boxes + paper grain
 *  - Tonekit     : Real-time luminance-to-halftone rotated comic dot shading
 *  - Gridfx      : Dynamic UV-grid mosaic tile distortion with borders & tinting
 *  - TriggerWave : Beat-synced audio-reactive visuals (Pulse / Zoom / Flash / Wave)
 *  - Retroman    : Vintage analog CRT scanlines, RGB split, animated grain & warm fade
 *
 * Deterministic across timestamps so live preview and MP4 export render identically.
 */
object CreatorFxRenderer {

    fun canRender(effect: AppliedEffectConfig): Boolean =
        effect.engine.equals(CreatorFxCatalog.ENGINE_ID, ignoreCase = true)

    fun render(
        canvas: Canvas,
        sourceFrame: Bitmap,
        dst: RectF,
        width: Float,
        height: Float,
        effect: AppliedEffectConfig,
        colorMatrix: ColorMatrix?,
        timeMs: Long,
        intensity: Float,
        audioBeatEnergy: Float = -1f
    ) {
        val safeTimeMs = timeMs.coerceAtLeast(0L)
        val tSec = safeTimeMs / 1000f
        val params = CreatorFxCatalog.parseParams(effect.paramsJson)
        val fallbackBeat = AudioBeatAnalyzer.evaluateDefault120Bpm(safeTimeMs)
        val beatEnergy = if (audioBeatEnergy >= 0f) audioBeatEnergy.coerceIn(0f, 1f) else fallbackBeat

        when (effect.fxType.lowercase()) {
            CreatorFxCatalog.FX_MATCHCUT -> renderMatchcut(canvas, sourceFrame, dst, width, height, params, colorMatrix, tSec, intensity)
            CreatorFxCatalog.FX_TONEKIT -> renderTonekit(canvas, sourceFrame, dst, width, height, params, colorMatrix, intensity)
            CreatorFxCatalog.FX_GRIDFX -> renderGridfx(canvas, sourceFrame, dst, width, height, params, colorMatrix, tSec, intensity)
            CreatorFxCatalog.FX_TRIGGERWAVE -> renderTriggerWave(canvas, sourceFrame, dst, width, height, params, colorMatrix, tSec, beatEnergy, intensity)
            CreatorFxCatalog.FX_RETROMAN -> renderRetroman(canvas, sourceFrame, dst, width, height, params, colorMatrix, tSec, intensity)
            else -> canvas.drawBitmap(sourceFrame, null, dst, basePaint(colorMatrix))
        }
    }

    private fun basePaint(cm: ColorMatrix?): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (cm != null) colorFilter = ColorMatrixColorFilter(cm)
        }

    private fun parseHex(raw: String?, fallback: Int): Int {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { Color.parseColor(raw.trim()) }.getOrDefault(fallback)
    }

    private fun hash(n: Int): Float {
        val x = sin(n * 127.1 + 311.7) * 43758.5453123
        return (x - floor(x)).toFloat()
    }

    // -------------------------------------------------------------------------
    // 1. MATCHCUT — Newspaper / Magazine Cutout Match-Cut
    // -------------------------------------------------------------------------
    private fun renderMatchcut(
        canvas: Canvas,
        source: Bitmap,
        dst: RectF,
        w: Float,
        h: Float,
        params: JSONObject,
        cm: ColorMatrix?,
        tSec: Float,
        globalIntensity: Float
    ) {
        val text = params.optString("text", "CUT!").trim().ifEmpty { "CUT!" }
        val highlightColor = parseHex(params.optString("highlightColor"), 0xFFFACC15.toInt())
        val stepFps = params.optDouble("stepFps", 8.0).toFloat().coerceIn(2f, 24f)
        val opacity = (params.optDouble("opacity", 0.92).toFloat().coerceIn(0.15f, 1.0f) *
            globalIntensity.coerceIn(0.3f, 1.0f)).coerceIn(0.15f, 1.0f)

        val stepIndex = floor(tSec * stepFps).toInt()
        val jitterX = (hash(stepIndex * 13 + 1) - 0.5f) * w * 0.055f
        val jitterY = (hash(stepIndex * 17 + 3) - 0.5f) * h * 0.045f
        val angleDeg = (hash(stepIndex * 23 + 7) - 0.5f) * 7.5f
        val microScale = 1.015f + hash(stepIndex * 29 + 11) * 0.045f

        // Base frame with subtle paper-stepped zoom & vintage contrast feel
        val paperCm = ColorMatrix().apply {
            setSaturation(0.72f)
            val c = 1.08f
            val t = (-0.5f * c + 0.5f) * 255f
            postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t + 6f,
                        0f, c, 0f, 0f, t + 4f,
                        0f, 0f, c, 0f, t - 4f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            if (cm != null) postConcat(cm)
        }
        canvas.save()
        canvas.scale(microScale, microScale, w * 0.5f, h * 0.5f)
        canvas.drawBitmap(source, null, dst, basePaint(paperCm))
        canvas.restore()

        // Subtle newsprint wash & halftone background grain
        canvas.drawColor(Color.argb((opacity * 46f).roundToInt(), 245, 238, 220))
        val grainPaint = Paint().apply {
            color = Color.argb((opacity * 48f).roundToInt(), 28, 24, 20)
        }
        val dotCount = 110
        val dotR = max(1.0f, min(w, h) * 0.004f)
        for (i in 0 until dotCount) {
            val gx = hash(stepIndex * 97 + i * 3) * w
            val gy = hash(stepIndex * 131 + i * 5 + 19) * h
            canvas.drawCircle(gx, gy, dotR, grainPaint)
        }

        // Newspaper lines background behind cutout word
        val lineYOffsets = floatArrayOf(-0.22f, -0.14f, 0.14f, 0.22f)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((opacity * 125f).roundToInt(), 248, 245, 236)
        }
        val inkLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((opacity * 75f).roundToInt(), 20, 20, 20)
        }

        val cx = w * 0.5f + jitterX
        val cy = h * 0.5f + jitterY
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)

        val textSize = min(w * 0.16f, h * 0.17f).coerceIn(18f, 160f)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((opacity * 255f).roundToInt(), 18, 18, 18)
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.06f
        }
        val maxTextW = w * 0.78f
        val measuredW = textPaint.measureText(text)
        if (measuredW > maxTextW && measuredW > 0f) {
            textPaint.textSize = textSize * (maxTextW / measuredW)
        }

        val fm = textPaint.fontMetrics
        val boxW = max(textPaint.measureText(text) + textPaint.textSize * 0.65f, w * 0.28f)
        val boxH = (fm.descent - fm.ascent) + textPaint.textSize * 0.42f

        // Faint surrounding torn newspaper strips
        val stripVariant = stepIndex % 3
        val stripW = boxW * (0.72f + stripVariant * 0.12f)
        for ((idx, frac) in lineYOffsets.withIndex()) {
            if ((idx + stepIndex) % 2 == 0) {
                val sy = frac * h * 0.9f
                val sw = stripW * (0.65f + hash(stepIndex * 19 + idx) * 0.4f)
                val sx = (hash(stepIndex * 37 + idx) - 0.5f) * w * 0.14f
                val rStrip = RectF(sx - sw * 0.5f, sy - boxH * 0.16f, sx + sw * 0.5f, sy + boxH * 0.16f)
                canvas.drawRect(rStrip, linePaint)
                canvas.drawRect(
                    rStrip.left + 8f,
                    rStrip.centerY() - 2f,
                    rStrip.right - 12f,
                    rStrip.centerY() + 2f,
                    inkLinePaint
                )
            }
        }

        // Torn-edge paper cutout box shadow
        val paperPath = buildTornPaperPath(boxW, boxH, seed = stepIndex * 11 + 5, jag = max(3f, min(w, h) * 0.012f))
        canvas.save()
        canvas.translate(max(3f, w * 0.01f), max(4f, h * 0.01f))
        canvas.drawPath(
            paperPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((opacity * 150f).roundToInt(), 12, 12, 14)
            }
        )
        canvas.restore()

        // Main white newspaper clipping base
        canvas.drawPath(
            paperPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((opacity * 246f).roundToInt(), 250, 246, 236)
            }
        )

        // Bright cutout highlighter marker bar across text
        val hlRect = RectF(
            -boxW * 0.44f,
            -boxH * 0.34f,
            boxW * 0.44f,
            boxH * 0.34f
        )
        val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((opacity * 235f).roundToInt(), Color.red(highlightColor), Color.green(highlightColor), Color.blue(highlightColor))
        }
        canvas.save()
        canvas.rotate((hash(stepIndex * 41) - 0.5f) * 2.2f)
        canvas.drawRoundRect(hlRect, 4f, 4f, hlPaint)
        canvas.restore()

        // Ink border
        canvas.drawPath(
            paperPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1.5f, min(w, h) * 0.005f)
                color = Color.argb((opacity * 210f).roundToInt(), 20, 18, 16)
            }
        )

        // Crisp cutout headline text
        val baselineY = -(fm.ascent + fm.descent) * 0.5f
        canvas.drawText(text, 0f, baselineY, textPaint)
        canvas.restore()
    }

    private fun buildTornPaperPath(boxW: Float, boxH: Float, seed: Int, jag: Float): Path {
        val hw = boxW * 0.5f
        val hh = boxH * 0.5f
        val path = Path()
        val stepsX = 10
        val stepsY = 4
        path.moveTo(-hw, -hh)
        for (i in 1..stepsX) {
            val x = -hw + (boxW * i / stepsX)
            val dy = (hash(seed + i * 7) - 0.5f) * jag
            path.lineTo(x, -hh + dy)
        }
        for (i in 1..stepsY) {
            val y = -hh + (boxH * i / stepsY)
            val dx = (hash(seed + 100 + i * 7) - 0.5f) * jag
            path.lineTo(hw + dx, y)
        }
        for (i in stepsX - 1 downTo 0) {
            val x = -hw + (boxW * i / stepsX)
            val dy = (hash(seed + 200 + i * 7) - 0.5f) * jag
            path.lineTo(x, hh + dy)
        }
        for (i in stepsY - 1 downTo 0) {
            val y = -hh + (boxH * i / stepsY)
            val dx = (hash(seed + 300 + i * 7) - 0.5f) * jag
            path.lineTo(-hw + dx, y)
        }
        path.close()
        return path
    }

    // -------------------------------------------------------------------------
    // 2. TONEKIT — Real-Time Luminance-to-Halftone Comic Dot Shading
    // -------------------------------------------------------------------------
    private fun renderTonekit(
        canvas: Canvas,
        source: Bitmap,
        dst: RectF,
        w: Float,
        h: Float,
        params: JSONObject,
        cm: ColorMatrix?,
        globalIntensity: Float
    ) {
        val dotSize = params.optDouble("dotSize", 10.0).toFloat().coerceIn(4f, 28f)
        val contrast = params.optDouble("contrast", 1.25).toFloat().coerceIn(0.5f, 2.4f)
        val dotAngleDeg = params.optDouble("dotAngle", 25.0).toFloat().coerceIn(-90f, 90f)
        val blendOpacity = (params.optDouble("blendOpacity", 0.85).toFloat().coerceIn(0.15f, 1.0f) *
            globalIntensity.coerceIn(0.25f, 1.0f)).coerceIn(0.15f, 1.0f)

        // Base frame underneath halftone overlay
        canvas.drawBitmap(source, null, dst, basePaint(cm))

        // Downscale source into a compact sampling buffer for fast per-dot luminance lookup
        val sampleW = max(16, min(96, (w / max(3f, dotSize)).roundToInt() * 2))
        val sampleH = max(16, min(96, (h / max(3f, dotSize)).roundToInt() * 2))
        val tiny = Bitmap.createScaledBitmap(source, sampleW, sampleH, true)
        val pixels = IntArray(sampleW * sampleH)
        tiny.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
        tiny.recycle()

        // Scale dot spacing sensibly to canvas dimensions so preview & 1080p export match visually
        val scaleFactor = min(w, h) / 360f
        val step = max(5f, dotSize * scaleFactor)
        val maxR = step * 0.52f

        // Comic paper glaze layered under halftone ink dots
        val paperAlpha = (blendOpacity * 165f).roundToInt().coerceIn(20, 210)
        canvas.drawColor(Color.argb(paperAlpha, 248, 242, 232))

        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((blendOpacity * 240f).roundToInt().coerceIn(40, 255), 24, 18, 38)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((blendOpacity * 115f).roundToInt().coerceIn(20, 140), 139, 92, 246)
        }

        val cx = w * 0.5f
        val cy = h * 0.5f
        val rad = dotAngleDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val diag = hypot(w.toDouble(), h.toDouble()).toFloat() * 0.55f

        var gx = -diag
        while (gx <= diag) {
            var gy = -diag
            while (gy <= diag) {
                // Rotate grid coordinate into canvas space
                val px = cx + gx * cosA - gy * sinA
                val py = cy + gx * sinA + gy * cosA
                if (px >= -step && px <= w + step && py >= -step && py <= h + step) {
                    val sx = ((px / w) * (sampleW - 1)).roundToInt().coerceIn(0, sampleW - 1)
                    val sy = ((py / h) * (sampleH - 1)).roundToInt().coerceIn(0, sampleH - 1)
                    val col = pixels[sy * sampleW + sx]
                    val luma = (0.299f * Color.red(col) + 0.587f * Color.green(col) + 0.114f * Color.blue(col)) / 255f
                    val contrasted = (((luma - 0.5f) * contrast) + 0.5f).coerceIn(0f, 1f)
                    val darkness = 1f - contrasted
                    val r = maxR * sqrt(darkness)
                    if (r > 0.65f) {
                        if (darkness > 0.35f) {
                            canvas.drawCircle(px + 1.0f * scaleFactor, py + 0.8f * scaleFactor, r * 0.92f, accentPaint)
                        }
                        canvas.drawCircle(px, py, r, inkPaint)
                    }
                }
                gy += step
            }
            gx += step
        }
    }

    // -------------------------------------------------------------------------
    // 3. GRIDFX — Dynamic Grid / Mosaic Tile Distortion
    // -------------------------------------------------------------------------
    private fun renderGridfx(
        canvas: Canvas,
        source: Bitmap,
        dst: RectF,
        w: Float,
        h: Float,
        params: JSONObject,
        cm: ColorMatrix?,
        tSec: Float,
        globalIntensity: Float
    ) {
        val gridCount = params.optInt("gridCount", 5).coerceIn(2, 16)
        val borderWidthRaw = params.optDouble("borderWidth", 2.0).toFloat().coerceIn(0f, 10f)
        val distortion = (params.optDouble("distortion", 0.35).toFloat().coerceIn(0f, 1.0f) *
            globalIntensity.coerceIn(0.25f, 1.0f)).coerceIn(0f, 1.0f)
        val tintColor = parseHex(params.optString("tintColor"), 0xFF06B6D4.toInt())

        val cellW = w / gridCount
        val cellH = h / gridCount
        val srcCellW = source.width.toFloat() / gridCount
        val srcCellH = source.height.toFloat() / gridCount

        val p = basePaint(cm)
        val tintPaint = Paint().apply {
            color = tintColor
        }
        val borderScale = min(w, h) / 360f
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = borderWidthRaw * borderScale
            color = Color.argb(215, Color.red(tintColor), Color.green(tintColor), Color.blue(tintColor))
        }

        val srcRect = Rect()
        val dstRect = RectF()
        val baseRect = RectF()

        for (row in 0 until gridCount) {
            for (col in 0 until gridCount) {
                val left = col * cellW
                val top = row * cellH
                val right = left + cellW
                val bottom = top + cellH
                baseRect.set(left, top, right, bottom)

                val wave = sin(tSec * 2.8f + row * 0.9f + col * 0.7f)
                val shiftMag = distortion * 0.24f
                val zoom = 1.0f + distortion * 0.35f * (0.5f + 0.5f * cos(tSec * 2.2f + row * 1.1f - col * 0.8f))

                val sCenterX = (col + 0.5f) * srcCellW + wave * srcCellW * shiftMag
                val sCenterY = (row + 0.5f) * srcCellH + cos(tSec * 2.3f + col * 1.2f) * srcCellH * shiftMag
                val halfSW = (srcCellW * 0.5f) / zoom
                val halfSH = (srcCellH * 0.5f) / zoom

                val sLeft = (sCenterX - halfSW).roundToInt().coerceIn(0, source.width - 1)
                val sTop = (sCenterY - halfSH).roundToInt().coerceIn(0, source.height - 1)
                val sRight = (sCenterX + halfSW).roundToInt().coerceIn(sLeft + 1, source.width)
                val sBottom = (sCenterY + halfSH).roundToInt().coerceIn(sTop + 1, source.height)
                srcRect.set(sLeft, sTop, sRight, sBottom)

                val dOffsetX = wave * cellW * 0.04f * distortion
                val dOffsetY = sin(tSec * 2.4f + col * 0.8f + row * 0.5f) * cellH * 0.04f * distortion
                dstRect.set(left + dOffsetX, top + dOffsetY, right + dOffsetX, bottom + dOffsetY)

                canvas.save()
                canvas.clipRect(baseRect)
                canvas.drawBitmap(source, srcRect, dstRect, p)

                // Checkerboard subtle color tint wash synced with wave
                val cellHash = hash(row * 31 + col * 17)
                if ((row + col) % 2 == 0 || cellHash > 0.62f) {
                    val washAlpha = ((18f + 46f * abs(wave)) * (0.35f + 0.65f * distortion)).roundToInt().coerceIn(0, 95)
                    tintPaint.alpha = washAlpha
                    canvas.drawRect(baseRect, tintPaint)
                }
                canvas.restore()

                if (borderWidthRaw > 0.1f) {
                    canvas.drawRect(baseRect, borderPaint)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. TRIGGERWAVE — Beat-Synced Audio-Reactive Visuals
    // -------------------------------------------------------------------------
    private fun renderTriggerWave(
        canvas: Canvas,
        source: Bitmap,
        dst: RectF,
        w: Float,
        h: Float,
        params: JSONObject,
        cm: ColorMatrix?,
        tSec: Float,
        rawBeatEnergy: Float,
        globalIntensity: Float
    ) {
        val mode = params.optString("mode", "pulse").lowercase()
        val sensitivity = params.optDouble("sensitivity", 0.65).toFloat().coerceIn(0.2f, 1.0f)
        val localIntensity = params.optDouble("intensity", globalIntensity.toDouble()).toFloat().coerceIn(0.15f, 1.0f)

        // Apply sensitivity gain curve so louder peaks punch sharply
        val gain = 0.7f + sensitivity * 1.15f
        val energy = ((rawBeatEnergy * gain).pow(1.2f)).coerceIn(0f, 1f)
        val punch = energy * localIntensity
        val emerald = 0xFF10B981.toInt()
        val brightMint = 0xFF34D399.toInt()
        val cx = w * 0.5f
        val cy = h * 0.5f

        when (mode) {
            "zoom" -> {
                val scale = 1.0f + punch * 0.22f
                canvas.save()
                canvas.scale(scale, scale, cx, cy)
                canvas.drawBitmap(source, null, dst, basePaint(cm))
                canvas.restore()

                // Crisp emerald vignette bloom on strong beats
                val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, max(w, h) * 0.72f,
                        intArrayOf(
                            Color.TRANSPARENT,
                            Color.argb((punch * 145f).roundToInt(), Color.red(emerald), Color.green(emerald), Color.blue(emerald))
                        ),
                        floatArrayOf(0.50f, 1.0f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(dst, vigPaint)
            }

            "flash" -> {
                canvas.drawBitmap(source, null, dst, basePaint(cm))
                val flashAlpha = (punch * 175f).roundToInt().coerceIn(0, 200)
                if (flashAlpha > 2) {
                    canvas.drawRect(
                        dst,
                        Paint().apply {
                            color = Color.argb(flashAlpha, 220, 255, 240)
                            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                        }
                    )
                }
                val glowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(4f, min(w, h) * 0.02f) * (0.4f + punch)
                    color = Color.argb((punch * 210f).roundToInt(), Color.red(brightMint), Color.green(brightMint), Color.blue(brightMint))
                }
                canvas.drawRect(dst, glowStroke)
            }

            "wave" -> {
                // Horizontal slice ripple displacement driven by audio beat energy
                val slices = 22
                val sliceH = h / slices
                val srcSliceH = source.height.toFloat() / slices
                val p = basePaint(cm)
                val maxShift = w * 0.065f * punch
                val srcRect = Rect()
                val dstRect = RectF()
                for (i in 0 until slices) {
                    val phase = i * 0.55f + tSec * 9.5f
                    val dx = sin(phase) * maxShift
                    val sTop = (i * srcSliceH).roundToInt().coerceIn(0, source.height - 1)
                    val sBottom = ((i + 1) * srcSliceH).roundToInt().coerceIn(sTop + 1, source.height)
                    srcRect.set(0, sTop, source.width, sBottom)
                    dstRect.set(dx - maxShift * 0.25f, i * sliceH, w + dx + maxShift * 0.25f, (i + 1) * sliceH + 1f)
                    canvas.drawBitmap(source, srcRect, dstRect, p)
                }
                // Live emerald audio-reactive wave line across lower third
                drawBeatWaveOverlay(canvas, w, h, punch, tSec, brightMint)
            }

            else -> { // "pulse"
                val subtleZoom = 1.0f + punch * 0.08f
                canvas.save()
                canvas.scale(subtleZoom, subtleZoom, cx, cy)
                canvas.drawBitmap(source, null, dst, basePaint(cm))
                canvas.restore()

                // Expanding concentric emerald rings
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(2.5f, min(w, h) * 0.012f)
                }
                val baseRadius = min(w, h) * 0.16f
                for (rIdx in 0..2) {
                    val spread = ((tSec * 1.4f + rIdx * 0.33f) % 1f)
                    val radius = baseRadius + spread * max(w, h) * 0.52f
                    val alpha = ((1f - spread) * punch * 225f).roundToInt().coerceIn(0, 235)
                    ringPaint.color = Color.argb(alpha, Color.red(emerald), Color.green(emerald), Color.blue(emerald))
                    canvas.drawCircle(cx, cy, radius, ringPaint)
                }

                // Bottom micro equalizer bars pulsing directly to energy
                drawBeatWaveOverlay(canvas, w, h, punch, tSec, emerald)
            }
        }
    }

    private fun drawBeatWaveOverlay(
        canvas: Canvas,
        w: Float,
        h: Float,
        punch: Float,
        tSec: Float,
        accentColor: Int
    ) {
        val bars = 18
        val totalW = w * 0.72f
        val startX = (w - totalW) * 0.5f
        val barSpacing = totalW / bars
        val barW = max(2.5f, barSpacing * 0.52f)
        val baseY = h * 0.89f
        val maxBarH = h * 0.14f

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((120f + punch * 135f).roundToInt().coerceIn(80, 255), Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        for (i in 0 until bars) {
            val env = 0.25f + 0.75f * abs(sin(tSec * 7.5f + i * 0.65f))
            val bh = max(4f, maxBarH * punch * env)
            val bx = startX + i * barSpacing + (barSpacing - barW) * 0.5f
            canvas.drawRoundRect(
                RectF(bx, baseY - bh * 0.5f, bx + barW, baseY + bh * 0.5f),
                barW * 0.5f,
                barW * 0.5f,
                barPaint
            )
        }
    }

    // -------------------------------------------------------------------------
    // 5. RETROMAN — Vintage Analog CRT & Film Look
    // -------------------------------------------------------------------------
    private fun renderRetroman(
        canvas: Canvas,
        source: Bitmap,
        dst: RectF,
        w: Float,
        h: Float,
        params: JSONObject,
        cm: ColorMatrix?,
        tSec: Float,
        globalIntensity: Float
    ) {
        val scanlineStrength = (params.optDouble("scanlineStrength", 0.55).toFloat().coerceIn(0f, 1.0f) *
            globalIntensity.coerceIn(0.25f, 1.0f)).coerceIn(0f, 1.0f)
        val rgbSplit = params.optDouble("rgbSplit", 5.0).toFloat().coerceIn(0f, 18f) *
            globalIntensity.coerceIn(0.25f, 1.0f)
        val grainAmount = (params.optDouble("grainAmount", 0.42).toFloat().coerceIn(0f, 1.0f) *
            globalIntensity.coerceIn(0.25f, 1.0f)).coerceIn(0f, 1.0f)
        val warmthFade = (params.optDouble("warmthFade", 0.48).toFloat().coerceIn(0f, 1.0f) *
            globalIntensity.coerceIn(0.25f, 1.0f)).coerceIn(0f, 1.0f)

        // Warm retro faded base film color matrix
        val retroCm = ColorMatrix().apply {
            val sat = 1f - 0.25f * warmthFade
            setSaturation(sat)
            val c = 1f - 0.14f * warmthFade
            val lift = 22f * warmthFade
            val warmR = 14f * warmthFade
            val coolB = -10f * warmthFade
            postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, lift + warmR,
                        0f, c, 0f, 0f, lift + 4f * warmthFade,
                        0f, 0f, c, 0f, lift + coolB,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            if (cm != null) postConcat(cm)
        }
        canvas.drawBitmap(source, null, dst, basePaint(retroCm))

        // RGB chromatic aberration split passes
        val splitPx = rgbSplit * (min(w, h) / 360f)
        if (splitPx > 0.35f) {
            val jitter = sin(tSec * 14f) * splitPx * 0.22f
            val rPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(Color.rgb(255, 70, 90), PorterDuff.Mode.MULTIPLY)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                alpha = (95f * (rgbSplit / 12f).coerceIn(0.2f, 1f)).roundToInt().coerceIn(0, 130)
            }
            val bPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(Color.rgb(65, 220, 255), PorterDuff.Mode.MULTIPLY)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                alpha = (90f * (rgbSplit / 12f).coerceIn(0.2f, 1f)).roundToInt().coerceIn(0, 125)
            }
            canvas.save()
            canvas.translate(-splitPx + jitter, 0f)
            canvas.drawBitmap(source, null, dst, rPaint)
            canvas.restore()

            canvas.save()
            canvas.translate(splitPx - jitter, 0f)
            canvas.drawBitmap(source, null, dst, bPaint)
            canvas.restore()
        }

        // Warm film wash overlay
        if (warmthFade > 0.02f) {
            canvas.drawColor(Color.argb((warmthFade * 42f).roundToInt(), 251, 146, 60))
        }

        // CRT horizontal scanlines
        if (scanlineStrength > 0.02f) {
            val lineStep = max(3f, min(w, h) * 0.011f)
            val linePaint = Paint().apply {
                color = Color.argb((scanlineStrength * 120f).roundToInt().coerceIn(0, 145), 10, 8, 14)
                strokeWidth = max(1f, lineStep * 0.42f)
            }
            val scrollY = (tSec * 22f) % lineStep
            var y = scrollY
            while (y < h) {
                canvas.drawLine(0f, y, w, y, linePaint)
                y += lineStep
            }
            // Faint rolling CRT phosphor refresh bar
            val barY = ((tSec * 0.28f) % 1.2f - 0.1f) * h
            val barH = h * 0.08f
            val sheen = Paint().apply {
                color = Color.argb((scanlineStrength * 26f).roundToInt(), 255, 240, 230)
            }
            canvas.drawRect(0f, barY, w, barY + barH, sheen)
        }

        // Animated analog film noise grain
        if (grainAmount > 0.02f) {
            val frameSeed = floor(tSec * 24f).toInt()
            val dotCount = (180 * grainAmount).roundToInt().coerceIn(16, 220)
            val r = max(0.9f, min(w, h) * 0.0035f)
            val lightGrain = Paint().apply {
                color = Color.argb((grainAmount * 110f).roundToInt(), 255, 248, 235)
            }
            val darkGrain = Paint().apply {
                color = Color.argb((grainAmount * 95f).roundToInt(), 18, 12, 16)
            }
            for (i in 0 until dotCount) {
                val gx = hash(frameSeed * 71 + i * 13) * w
                val gy = hash(frameSeed * 109 + i * 7 + 5) * h
                canvas.drawRect(gx, gy, gx + r * 1.4f, gy + r, if (i % 2 == 0) lightGrain else darkGrain)
            }
        }

        // Subtle CRT corner vignette
        val vigAlpha = (95f + warmthFade * 85f).roundToInt().coerceIn(40, 195)
        val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.5f, max(w, h) * 0.72f,
                intArrayOf(Color.TRANSPARENT, Color.argb(vigAlpha, 12, 6, 12)),
                floatArrayOf(0.52f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(dst, vigPaint)
    }
}
