package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import com.example.model.CameraKeyframe
import com.example.model.CameraTrackConfig
import com.example.model.EasingCurveType
import com.example.model.ProceduralSfxType
import com.example.model.Text3DPerspectiveConfig
import com.example.model.WallBlendMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class EvaluatedCameraState(
    val enabled: Boolean,
    val panX: Float,
    val panY: Float,
    val zoomZ: Float,
    val tiltDeg: Float,
    val dofBlur: Float
)

data class Layer3DProjection(
    val translateX: Float,
    val translateY: Float,
    val scale: Float,
    val rotationDeg: Float,
    val dofBlurStrength: Float
)

/**
 * Evaluates the keyframeable 3D Virtual Camera track and computes true multi-plane Z-Depth parallax projection.
 */
object Camera3DEvaluator {

    fun evaluateCamera(config: CameraTrackConfig, playheadMs: Long): EvaluatedCameraState {
        if (!config.enabled) {
            return EvaluatedCameraState(false, 0f, 0f, 0f, 0f, 0f)
        }
        if (config.keyframes.isEmpty()) {
            return EvaluatedCameraState(
                enabled = true,
                panX = config.panX,
                panY = config.panY,
                zoomZ = config.zoomZ,
                tiltDeg = config.tiltDeg,
                dofBlur = config.dofBlur
            )
        }
        val sorted = config.keyframes.sortedBy { it.timestampMs }
        val first = sorted.first()
        if (playheadMs <= first.timestampMs || sorted.size == 1) {
            return EvaluatedCameraState(true, first.panX, first.panY, first.zoomZ, first.tiltDeg, first.dofBlur)
        }
        val last = sorted.last()
        if (playheadMs >= last.timestampMs) {
            return EvaluatedCameraState(true, last.panX, last.panY, last.zoomZ, last.tiltDeg, last.dofBlur)
        }

        var prev = first
        var next = last
        for (i in 0 until sorted.lastIndex) {
            if (playheadMs >= sorted[i].timestampMs && playheadMs <= sorted[i + 1].timestampMs) {
                prev = sorted[i]
                next = sorted[i + 1]
                break
            }
        }
        val span = (next.timestampMs - prev.timestampMs).coerceAtLeast(1L).toFloat()
        val rawT = ((playheadMs - prev.timestampMs) / span).coerceIn(0f, 1f)
        val e = KeyframeEvaluator.evaluateEasing(prev.easingToNext, rawT)
        fun lerp(a: Float, b: Float) = a + (b - a) * e
        return EvaluatedCameraState(
            enabled = true,
            panX = lerp(prev.panX, next.panX),
            panY = lerp(prev.panY, next.panY),
            zoomZ = lerp(prev.zoomZ, next.zoomZ),
            tiltDeg = lerp(prev.tiltDeg, next.tiltDeg),
            dofBlur = lerp(prev.dofBlur, next.dofBlur).coerceIn(0f, 1f)
        )
    }

    fun projectLayer(
        zDepth: Float,
        camera: EvaluatedCameraState,
        width: Float,
        height: Float
    ): Layer3DProjection {
        val focal = 1200f
        val effectiveZ = if (camera.enabled) (zDepth + camera.zoomZ) else zDepth
        val denom = (focal - effectiveZ).coerceIn(360f, 2600f)
        val scale = (focal / denom).coerceIn(0.45f, 2.8f)

        val tx = if (camera.enabled) -camera.panX * width * scale else 0f
        val ty = if (camera.enabled) -camera.panY * height * scale else 0f
        val rot = if (camera.enabled) camera.tiltDeg * (0.65f + 0.35f * scale) else 0f
        val dof = if (camera.enabled && camera.dofBlur > 0.03f) {
            ((abs(effectiveZ) / 700f).coerceIn(0f, 1f) * camera.dofBlur * 0.65f)
        } else 0f

        return Layer3DProjection(
            translateX = tx,
            translateY = ty,
            scale = scale,
            rotationDeg = rot,
            dofBlurStrength = dof
        )
    }

    fun findKeyframeNear(config: CameraTrackConfig, playheadMs: Long): CameraKeyframe? {
        return config.keyframes.minByOrNull { abs(it.timestampMs - playheadMs) }
            ?.takeIf { abs(it.timestampMs - playheadMs) <= KeyframeEvaluator.SNAP_TOLERANCE_MS }
    }
}

/**
 * True 3D Perspective Homography (4-corner vanishing-point warp), Two-Wall Corner Fold split,
 * 3D Extrusion depth, and realistic Wall Paint / Surface Blend renderer for native Android Canvas.
 */
object Text3DPerspectiveRenderer {

    data class ProjectedQuad(
        val tl: PointF,
        val tr: PointF,
        val br: PointF,
        val bl: PointF
    ) {
        fun toFloatArray(): FloatArray = floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y)
    }

    /**
     * Computes exact destination 4-corner coordinates for a text bounding box [box] using either
     * custom dragged pins or Euler 3D X-Tilt / Y-Turn / Z-Spin + Perspective Distance projection.
     */
    fun computeProjectedQuad(
        box: RectF,
        cfg: Text3DPerspectiveConfig
    ): ProjectedQuad {
        val w = box.width().coerceAtLeast(8f)
        val h = box.height().coerceAtLeast(8f)
        val cx = box.centerX()
        val cy = box.centerY()

        // Project 4 box corners through a 3D pinhole camera from Euler angles
        val radX = Math.toRadians(cfg.tiltXDeg.coerceIn(-75f, 75f).toDouble())
        val radY = Math.toRadians(cfg.turnYDeg.coerceIn(-75f, 75f).toDouble())
        val radZ = Math.toRadians(cfg.spinZDeg.coerceIn(-180f, 180f).toDouble())
        val focal = max(w, h) * (0.95f + cfg.perspectiveDistance.coerceIn(0.15f, 1.0f) * 2.4f)

        val cosX = cos(radX).toFloat(); val sinX = sin(radX).toFloat()
        val cosY = cos(radY).toFloat(); val sinY = sin(radY).toFloat()
        val cosZ = cos(radZ).toFloat(); val sinZ = sin(radZ).toFloat()

        fun projectPoint(localX: Float, localY: Float, pinDx: Float, pinDy: Float): PointF {
            // 1. Z spin
            val x1 = localX * cosZ - localY * sinZ
            val y1 = localX * sinZ + localY * cosZ
            // 2. X tilt
            val y2 = y1 * cosX
            val z2 = y1 * sinX
            // 3. Y turn
            val x3 = x1 * cosY + z2 * sinY
            val z3 = -x1 * sinY + z2 * cosY

            val persp = focal / (focal - z3).coerceAtLeast(focal * 0.25f)
            return PointF(
                cx + x3 * persp + pinDx * w,
                cy + y2 * persp + pinDy * h
            )
        }

        val hw = w * 0.5f
        val hh = h * 0.5f
        return ProjectedQuad(
            tl = projectPoint(-hw, -hh, cfg.pinTlX, cfg.pinTlY),
            tr = projectPoint(hw, -hh, cfg.pinTrX, cfg.pinTrY),
            br = projectPoint(hw, hh, cfg.pinBrX, cfg.pinBrY),
            bl = projectPoint(-hw, hh, cfg.pinBlX, cfg.pinBlY)
        )
    }

    /**
     * Composites a pre-rendered text bitmap [srcBmp] occupying [textBox] inside a [width]x[height] canvas
     * using projective homography (`Matrix.setPolyToPoly`), optional 2-wall Corner Fold split,
     * 3D extrusion depth, and Wall-Paint surface blending.
     */
    fun drawWarpedTextBitmap(
        canvas: Canvas,
        srcBmp: Bitmap,
        textBox: RectF,
        cfg: Text3DPerspectiveConfig
    ) {
        val bw = srcBmp.width.toFloat().coerceAtLeast(1f)
        val bh = srcBmp.height.toFloat().coerceAtLeast(1f)
        val quad = computeProjectedQuad(textBox, cfg)

        val blendMode = when (cfg.surfaceBlendMode) {
            WallBlendMode.SOLID_DECAL -> null
            WallBlendMode.WALL_PAINT_MULTIPLY -> PorterDuff.Mode.MULTIPLY
            WallBlendMode.STONE_BRICK_OVERLAY -> PorterDuff.Mode.OVERLAY
            WallBlendMode.SOFT_LIGHT -> PorterDuff.Mode.SCREEN
        }
        val blendAmount = if (blendMode != null) cfg.surfaceBlendStrength.coerceIn(0f, 1f) else 0f

        fun renderWithPaint(drawOp: (Paint) -> Unit) {
            if (blendMode != null && blendAmount > 0.02f) {
                // Base solid pass fades out as surfaceBlendStrength increases
                val solidAlpha = ((1f - blendAmount * 0.78f) * 255f).roundToInt().coerceIn(0, 255)
                if (solidAlpha > 8) {
                    val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = solidAlpha
                    }
                    drawOp(solidPaint)
                }
                // Surface-blended wall paint pass lets underlying brick/grain & shadows show through
                val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (blendAmount * 245f).roundToInt().coerceIn(10, 255)
                    xfermode = PorterDuffXfermode(blendMode)
                }
                drawOp(wallPaint)
            } else {
                drawOp(Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }
        }

        if (cfg.cornerFoldEnabled) {
            drawCornerFoldSplit(canvas, srcBmp, textBox, quad, cfg, ::renderWithPaint)
            return
        }

        val srcPts = floatArrayOf(0f, 0f, bw, 0f, bw, bh, 0f, bh)
        val dstPts = quad.toFloatArray()
        val matrix = Matrix()
        if (!matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)) {
            canvas.drawBitmap(srcBmp, null, textBox, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            return
        }

        // Optional 3D Perspective Extrusion Depth slices
        val extrudeSteps = cfg.extrusionDepth.roundToInt().coerceIn(0, 28)
        if (extrudeSteps > 0) {
            val extrudePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = android.graphics.PorterDuffColorFilter(Color.argb(200, 14, 16, 26), PorterDuff.Mode.SRC_IN)
                alpha = 185
            }
            val dirX = if (cfg.turnYDeg >= 0f) -0.95f else 0.95f
            val dirY = if (cfg.tiltXDeg >= 0f) 1.05f else -0.85f
            val sliceMatrix = Matrix()
            for (step in extrudeSteps downTo 1) {
                sliceMatrix.set(matrix)
                sliceMatrix.postTranslate(dirX * step * 0.95f, dirY * step * 0.95f)
                canvas.drawBitmap(srcBmp, sliceMatrix, extrudePaint)
            }
        }

        renderWithPaint { paint ->
            canvas.drawBitmap(srcBmp, matrix, paint)
        }
    }

    /**
     * Splits the rendered text along a draggable vertical Center Hinge (`0%..100%`) and folds the
     * left & right wall planes independently at `cornerFoldAngleDeg` (-60°..+60°).
     */
    private fun drawCornerFoldSplit(
        canvas: Canvas,
        srcBmp: Bitmap,
        textBox: RectF,
        baseQuad: ProjectedQuad,
        cfg: Text3DPerspectiveConfig,
        renderWithPaint: ((Paint) -> Unit) -> Unit
    ) {
        val hinge = cfg.cornerFoldHinge.coerceIn(0.08f, 0.92f)
        val bw = srcBmp.width
        val bh = srcBmp.height
        val splitPx = (bw * hinge).roundToInt().coerceIn(2, bw - 2)

        fun lerpPt(a: PointF, b: PointF, f: Float) = PointF(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
        val topHinge = lerpPt(baseQuad.tl, baseQuad.tr, hinge)
        val botHinge = lerpPt(baseQuad.bl, baseQuad.br, hinge)

        // Apply fold foreshortening + vertical corner pinch away from the hinge seam
        val foldNorm = (cfg.cornerFoldAngleDeg.coerceIn(-60f, 60f) / 60f)
        val absFold = abs(foldNorm)
        val compress = 1f - absFold * 0.28f
        val ySkew = textBox.height() * 0.19f * foldNorm

        // Left wall plane (TL -> TopHinge -> BotHinge -> BL)
        val leftTl = PointF(
            topHinge.x + (baseQuad.tl.x - topHinge.x) * compress,
            baseQuad.tl.y + ySkew
        )
        val leftBl = PointF(
            botHinge.x + (baseQuad.bl.x - botHinge.x) * compress,
            baseQuad.bl.y - ySkew
        )
        // Right wall plane (TopHinge -> TR -> BR -> BotHinge)
        val rightTr = PointF(
            topHinge.x + (baseQuad.tr.x - topHinge.x) * compress,
            baseQuad.tr.y + ySkew
        )
        val rightBr = PointF(
            botHinge.x + (baseQuad.br.x - botHinge.x) * compress,
            baseQuad.br.y - ySkew
        )

        val leftBmp = Bitmap.createBitmap(srcBmp, 0, 0, splitPx, bh)
        val rightBmp = Bitmap.createBitmap(srcBmp, splitPx, 0, bw - splitPx, bh)

        val leftMat = Matrix().apply {
            setPolyToPoly(
                floatArrayOf(0f, 0f, leftBmp.width.toFloat(), 0f, leftBmp.width.toFloat(), bh.toFloat(), 0f, bh.toFloat()),
                0,
                floatArrayOf(leftTl.x, leftTl.y, topHinge.x, topHinge.y, botHinge.x, botHinge.y, leftBl.x, leftBl.y),
                0,
                4
            )
        }
        val rightMat = Matrix().apply {
            setPolyToPoly(
                floatArrayOf(0f, 0f, rightBmp.width.toFloat(), 0f, rightBmp.width.toFloat(), bh.toFloat(), 0f, bh.toFloat()),
                0,
                floatArrayOf(topHinge.x, topHinge.y, rightTr.x, rightTr.y, rightBr.x, rightBr.y, botHinge.x, botHinge.y),
                0,
                4
            )
        }

        renderWithPaint { paint ->
            canvas.drawBitmap(leftBmp, leftMat, paint)
            canvas.drawBitmap(rightBmp, rightMat, paint)
        }

        // Subtle ambient occlusion crease along the 90° interior corner hinge
        val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((absFold * 95f).roundToInt().coerceIn(0, 110), 10, 10, 18)
            strokeWidth = max(2.5f, textBox.width() * 0.012f)
        }
        canvas.drawLine(topHinge.x, topHinge.y, botHinge.x, botHinge.y, creasePaint)

        leftBmp.recycle()
        rightBmp.recycle()
    }
}

/**
 * Pure mathematical 16-bit PCM synthesizer for the 12-second Feature Tour SFX & Lo-Fi Groove.
 * Shared across live AudioTrack playback, timeline waveform spike rendering, and MP4 export muxing.
 */
object ProceduralSfxSynthesizer {

    /**
     * Evaluates a normalized mono sample in [-1.0, 1.0] at [localSec] within a clip of duration [durSec].
     */
    fun sampleAt(sfx: ProceduralSfxType, localSec: Double, durSec: Double): Double {
        if (localSec < 0.0 || localSec > durSec) return 0.0
        val norm = (localSec / durSec.coerceAtLeast(0.1)).coerceIn(0.0, 1.0)
        return when (sfx) {
            ProceduralSfxType.WHOOSH_POP -> {
                // Smooth filtered wind whoosh sweep (0..0.7s) followed by snappy resonant pop (0.72s)
                val whooshEnv = sin(PI * (localSec / 0.72).coerceIn(0.0, 1.0))
                val sweepFreq = 220.0 + (localSec / 0.72).coerceIn(0.0, 1.0) * 1150.0
                val whoosh = (sin(2.0 * PI * sweepFreq * localSec) * 0.35 +
                    sin(2.0 * PI * (sweepFreq * 1.47) * localSec) * 0.22 +
                    pseudoNoise(localSec * 12000.0) * 0.25) * whooshEnv * 0.45
                val popT = localSec - 0.72
                val pop = if (popT >= 0.0 && popT < 0.28) {
                    val popFreq = 540.0 * exp(-popT * 18.0) + 120.0
                    sin(2.0 * PI * popFreq * popT) * exp(-popT * 22.0) * 0.85
                } else 0.0
                (whoosh + pop).coerceIn(-1.0, 1.0)
            }

            ProceduralSfxType.BASS_RISER -> {
                // Rising tension synth sweep (0..1.5s) -> sub-bass 808 impact drop (1.5s..2.6s)
                val dropPoint = durSec * 0.56
                if (localSec < dropPoint) {
                    val p = localSec / dropPoint
                    val freq = 75.0 + p * p * 520.0
                    val pulse = 0.65 + 0.35 * sin(2.0 * PI * (4.0 + p * 14.0) * localSec)
                    (sin(2.0 * PI * freq * localSec) * 0.55 + sin(2.0 * PI * freq * 2.0 * localSec) * 0.25) * p * pulse * 0.65
                } else {
                    val dt = localSec - dropPoint
                    val subFreq = 48.0 + 115.0 * exp(-dt * 12.0)
                    val hit = sin(2.0 * PI * subFreq * dt) * exp(-dt * 2.6) * 0.90
                    val crack = pseudoNoise(dt * 16000.0) * exp(-dt * 28.0) * 0.35
                    (hit + crack).coerceIn(-1.0, 1.0)
                }
            }

            ProceduralSfxType.SHUTTER_GLITCH -> {
                // Crisp mechanical camera shutter click (0..0.18s) + digital VHS stutter glitch burst (0.28..1.2s)
                val shutter = if (localSec < 0.16) {
                    val click1 = pseudoNoise(localSec * 22050.0) * exp(-localSec * 55.0) * 0.85
                    val click2 = if (localSec > 0.065) {
                        pseudoNoise((localSec - 0.065) * 22050.0) * exp(-(localSec - 0.065) * 65.0) * 0.72
                    } else 0.0
                    click1 + click2
                } else 0.0
                val glitch = if (localSec in 0.25..1.35) {
                    val gt = localSec - 0.25
                    val gate = if (((gt * 18.0).toInt() % 3) != 2) 1.0 else 0.15
                    val carrier = sin(2.0 * PI * (420.0 + ((gt * 12.0).toInt() % 5) * 190.0) * gt)
                    val bitCrush = (carrier * 4.0).roundToInt() / 4.0
                    bitCrush * gate * exp(-gt * 2.2) * 0.52
                } else 0.0
                (shutter + glitch).coerceIn(-1.0, 1.0)
            }

            ProceduralSfxType.SPARKLE_CHIME -> {
                // Shimmering pentatonic crystal arpeggio chime
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51, 1567.98)
                var acc = 0.0
                for (n in notes.indices) {
                    val start = n * 0.14
                    val nt = localSec - start
                    if (nt >= 0.0) {
                        val env = exp(-nt * 3.1)
                        val shimmer = 1.0 + 0.12 * sin(2.0 * PI * 9.0 * nt)
                        acc += (sin(2.0 * PI * notes[n] * nt) * 0.65 + sin(2.0 * PI * notes[n] * 2.0 * nt) * 0.25) * env * shimmer
                    }
                }
                (acc * 0.34 * (1.0 - norm * 0.2)).coerceIn(-1.0, 1.0)
            }

            ProceduralSfxType.LOFI_GROOVE -> {
                // Warm lo-fi studio backing beat (kick + crisp hat + gentle Rhodes chord pad)
                val beatPhase = localSec % 0.5
                val hatPhase = localSec % 0.25
                val kick = sin(2.0 * PI * (54.0 + 88.0 * exp(-beatPhase * 24.0)) * beatPhase) * exp(-beatPhase * 12.0) * 0.42
                val hat = pseudoNoise(localSec * 18000.0) * exp(-hatPhase * 62.0) * 0.08
                val bar = ((localSec / 3.0).toInt()) % 4
                val roots = doubleArrayOf(220.0, 196.0, 174.61, 164.81)
                val r = roots[bar]
                val pad = (sin(2.0 * PI * r * localSec) +
                    0.7 * sin(2.0 * PI * (r * 1.25) * localSec) +
                    0.5 * sin(2.0 * PI * (r * 1.5) * localSec)) * 0.09
                (kick + hat + pad).coerceIn(-1.0, 1.0)
            }
        }
    }

    fun generateWaveformPeaks(sfx: ProceduralSfxType, durationMs: Long, bins: Int): FloatArray {
        val durSec = (durationMs / 1000.0).coerceAtLeast(0.4)
        val out = FloatArray(bins)
        var maxPeak = 0.05f
        for (b in 0 until bins) {
            val startT = (b.toDouble() / bins) * durSec
            val endT = ((b + 1).toDouble() / bins) * durSec
            var localMax = 0.0
            val subSteps = 10
            for (s in 0 until subSteps) {
                val t = startT + (endT - startT) * (s.toDouble() / subSteps)
                val a = abs(sampleAt(sfx, t, durSec))
                if (a > localMax) localMax = a
            }
            out[b] = localMax.toFloat()
            if (out[b] > maxPeak) maxPeak = out[b]
        }
        val norm = 1f / maxPeak
        for (i in out.indices) {
            out[i] = (out[i] * norm).coerceIn(0.06f, 1f)
        }
        return out
    }

    private fun pseudoNoise(x: Double): Double {
        val s = sin(x * 12.9898 + 78.233) * 43758.5453
        return (s - kotlin.math.floor(s)) * 2.0 - 1.0
    }
}
