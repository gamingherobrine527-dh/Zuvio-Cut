package com.example.media

import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import com.example.model.DualCamLayout
import com.example.model.FacecamMode
import com.example.model.SplitScreenConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Shared OpenGL ES 2.0 renderer powering both the live 9:16 preview and hardware MP4 export.
 *
 * Top Section (~35%–40%):
 * - Single Face-Cam Mode: Centered 1:1 square facecam over a heavily blurred full-width facecam backdrop.
 * - Dual Face-Cams Mode (Side-by-Side): 50/50 Left (Cam 1) / Right (Cam 2) with crisp vertical divider
 *   and aspect-locked cover sampling so faces never stretch.
 * - Dual Face-Cams Mode (Stacked): 50/50 Top (Cam 1) / Bottom (Cam 2) full-width strips with crisp
 *   horizontal divider and aspect-locked cover sampling.
 *
 * Bottom Section (~60%–65%):
 * - Two-layer Main Video stack: synchronized full-bleed 24px Gaussian-blurred video (0.75 brightness)
 *   behind zoomed (0.40x–3.00x) and clamped-panned sharp main video.
 */
class SplitScreenGlRenderer {

    private var programId = 0
    private var textureId = 0

    private var aPositionLoc = -1
    private var aScreenPosLoc = -1
    private var uSTMatrixLoc = -1
    private var uCamRectLoc = -1
    private var uCam2RectLoc = -1
    private var uFacecamModeLoc = -1
    private var uDualLayoutLoc = -1
    private var uSplitRatioLoc = -1
    private var uOutputSizeLoc = -1
    private var uVideoAspectLoc = -1
    private var uMainZoomLoc = -1
    private var uMainPanLoc = -1
    private var uPreviewCardModeLoc = -1

    private val stMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    // Interleaved: (ndcX, ndcY, screenX [0..1], screenY [0=top..1=bottom])
    private val quadVertices: FloatBuffer = ByteBuffer.allocateDirect(4 * 4 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(
                floatArrayOf(
                    -1f, -1f, 0f, 1f, // Bottom-left
                    1f, -1f, 1f, 1f,  // Bottom-right
                    -1f, 1f, 0f, 0f,  // Top-left
                    1f, 1f, 1f, 0f    // Top-right
                )
            )
            position(0)
        }

    fun initialize(): Int {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)

        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vertexShader)
        GLES20.glAttachShader(programId, fragmentShader)
        GLES20.glLinkProgram(programId)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(programId, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] != GLES20.GL_TRUE) {
            val log = GLES20.glGetProgramInfoLog(programId)
            GLES20.glDeleteProgram(programId)
            throw RuntimeException("GL program link failed: $log")
        }

        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)

        aPositionLoc = GLES20.glGetAttribLocation(programId, "aPosition")
        aScreenPosLoc = GLES20.glGetAttribLocation(programId, "aScreenPos")
        uSTMatrixLoc = GLES20.glGetUniformLocation(programId, "uSTMatrix")
        uCamRectLoc = GLES20.glGetUniformLocation(programId, "uCamRect")
        uCam2RectLoc = GLES20.glGetUniformLocation(programId, "uCam2Rect")
        uFacecamModeLoc = GLES20.glGetUniformLocation(programId, "uFacecamMode")
        uDualLayoutLoc = GLES20.glGetUniformLocation(programId, "uDualLayout")
        uSplitRatioLoc = GLES20.glGetUniformLocation(programId, "uSplitRatio")
        uOutputSizeLoc = GLES20.glGetUniformLocation(programId, "uOutputSize")
        uVideoAspectLoc = GLES20.glGetUniformLocation(programId, "uVideoAspect")
        uMainZoomLoc = GLES20.glGetUniformLocation(programId, "uMainZoom")
        uMainPanLoc = GLES20.glGetUniformLocation(programId, "uMainPan")
        uPreviewCardModeLoc = GLES20.glGetUniformLocation(programId, "uPreviewCardMode")

        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]

        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE
        )

        return textureId
    }

    fun drawFrame(
        outputWidth: Int,
        outputHeight: Int,
        transformMatrix: FloatArray,
        config: SplitScreenConfig,
        previewCardMode: Boolean = false
    ) {
        if (programId == 0 || textureId == 0 || outputWidth <= 0 || outputHeight <= 0) return

        System.arraycopy(transformMatrix, 0, stMatrix, 0, 16)

        GLES20.glViewport(0, 0, outputWidth, outputHeight)
        GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(programId)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)

        GLES20.glUniformMatrix4fv(uSTMatrixLoc, 1, false, stMatrix, 0)

        val rect1 = config.facecamRect.clamped()
        val rect2 = config.secondaryFacecamRect.clamped()
        GLES20.glUniform4f(uCamRectLoc, rect1.xmin, rect1.ymin, rect1.xmax, rect1.ymax)
        GLES20.glUniform4f(uCam2RectLoc, rect2.xmin, rect2.ymin, rect2.xmax, rect2.ymax)
        GLES20.glUniform1f(
            uFacecamModeLoc,
            if (config.facecamMode == FacecamMode.DUAL) 1.0f else 0.0f
        )
        GLES20.glUniform1f(
            uDualLayoutLoc,
            if (config.dualCamLayout == DualCamLayout.STACKED) 1.0f else 0.0f
        )
        GLES20.glUniform1f(uSplitRatioLoc, config.splitRatio.coerceIn(0.25f, 0.45f))
        GLES20.glUniform2f(uOutputSizeLoc, outputWidth.toFloat(), outputHeight.toFloat())
        GLES20.glUniform1f(uVideoAspectLoc, config.videoAspectRatio.coerceAtLeast(0.5f))
        GLES20.glUniform1f(uMainZoomLoc, config.mainZoom.coerceIn(0.40f, 3.0f))
        GLES20.glUniform2f(
            uMainPanLoc,
            config.mainPanX.coerceIn(-1f, 1f),
            config.mainPanY.coerceIn(-1f, 1f)
        )
        GLES20.glUniform1f(uPreviewCardModeLoc, if (previewCardMode) 1.0f else 0.0f)

        val strideBytes = 4 * 4
        quadVertices.position(0)
        GLES20.glEnableVertexAttribArray(aPositionLoc)
        GLES20.glVertexAttribPointer(aPositionLoc, 2, GLES20.GL_FLOAT, false, strideBytes, quadVertices)

        quadVertices.position(2)
        GLES20.glEnableVertexAttribArray(aScreenPosLoc)
        GLES20.glVertexAttribPointer(aScreenPosLoc, 2, GLES20.GL_FLOAT, false, strideBytes, quadVertices)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(aPositionLoc)
        GLES20.glDisableVertexAttribArray(aScreenPosLoc)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
    }

    fun release() {
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
            textureId = 0
        }
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
            programId = 0
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("GL shader compile error: $log")
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            attribute vec2 aScreenPos;
            varying vec2 vScreenPos;
            void main() {
                gl_Position = vec4(aPosition, 0.0, 1.0);
                vScreenPos = aScreenPos;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision highp float;

            varying vec2 vScreenPos;
            uniform samplerExternalOES sTexture;
            uniform mat4 uSTMatrix;

            // (xmin, ymin, xmax, ymax) in top-left image-normalized space [0..1]
            uniform vec4 uCamRect;
            uniform vec4 uCam2Rect;
            uniform float uFacecamMode;
            uniform float uDualLayout;
            uniform float uSplitRatio;
            uniform vec2 uOutputSize;
            uniform float uVideoAspect;
            uniform float uMainZoom;
            uniform vec2 uMainPan;
            uniform float uPreviewCardMode;

            vec4 sampleVideo(vec2 imgUv) {
                vec2 clamped = clamp(imgUv, vec2(0.001), vec2(0.999));
                vec2 glUv = vec2(clamped.x, 1.0 - clamped.y);
                vec2 transformed = (uSTMatrix * vec4(glUv, 0.0, 1.0)).xy;
                return texture2D(sTexture, transformed);
            }

            // Cover-fit sample of a normalized cam rect into a slot with aspect [slotAspect]
            // so faces never stretch or squish even if split ratio or layout changes.
            vec4 sampleAspectLockedCam(vec2 localUv, vec4 camRect, float slotAspect) {
                vec2 camMin = camRect.xy;
                vec2 camMax = camRect.zw;
                vec2 camSpan = max(camMax - camMin, vec2(0.02));
                vec2 camCenter = (camMin + camMax) * 0.5;
                float camPixelAspect = (camSpan.x * uVideoAspect) / camSpan.y;
                vec2 cropSpan = camSpan;
                if (camPixelAspect > slotAspect) {
                    cropSpan.x = camSpan.x * (slotAspect / max(camPixelAspect, 0.001));
                } else {
                    cropSpan.y = camSpan.y * (camPixelAspect / max(slotAspect, 0.001));
                }
                vec2 imgUv = camCenter + (localUv - vec2(0.5)) * cropSpan;
                return sampleVideo(imgUv);
            }

            // Heavy 25-tap Gaussian blur strictly clamped within the pinned facecam bounds
            vec4 sampleBlurredCam(vec2 baseImgUv, vec2 camMin, vec2 camMax) {
                vec2 camSize = max(camMax - camMin, vec2(0.02));
                vec2 stepUv = camSize * 0.06;

                vec4 acc = vec4(0.0);
                float totalWeight = 0.0;

                for (int ix = -2; ix <= 2; ix++) {
                    float fx = float(ix);
                    float wx = exp(-(fx * fx) * 0.25);
                    for (int iy = -2; iy <= 2; iy++) {
                        float fy = float(iy);
                        float wy = exp(-(fy * fy) * 0.25);
                        float w = wx * wy;
                        vec2 samplePos = clamp(baseImgUv + vec2(fx, fy) * stepUv, camMin, camMax);
                        acc += sampleVideo(samplePos) * w;
                        totalWeight += w;
                    }
                }
                return acc / totalWeight;
            }

            // Heavy ~24px Gaussian blur for the synchronized bottom Main Video background layer
            vec4 sampleBlurredMain(vec2 baseImgUv, vec2 stepUv) {
                vec4 acc = vec4(0.0);
                float totalWeight = 0.0;

                for (int ix = -2; ix <= 2; ix++) {
                    float fx = float(ix);
                    float wx = exp(-(fx * fx) * 0.28);
                    for (int iy = -2; iy <= 2; iy++) {
                        float fy = float(iy);
                        float wy = exp(-(fy * fy) * 0.28);
                        float w = wx * wy;
                        vec2 samplePos = clamp(
                            baseImgUv + vec2(fx, fy) * stepUv,
                            vec2(0.001),
                            vec2(0.999)
                        );
                        acc += sampleVideo(samplePos) * w;
                        totalWeight += w;
                    }
                }
                return acc / totalWeight;
            }

            // Signed distance function for a rounded rectangle in pixel coordinates
            float roundedRectSdf(vec2 p, vec2 rectMin, vec2 rectMax, float radius) {
                vec2 center = (rectMin + rectMax) * 0.5;
                vec2 halfSize = (rectMax - rectMin) * 0.5 - vec2(radius);
                vec2 d = abs(p - center) - halfSize;
                return length(max(d, vec2(0.0))) + min(max(d.x, d.y), 0.0) - radius;
            }

            void main() {
                float outX = vScreenPos.x;
                vec2 px = vScreenPos * uOutputSize;

                float cardGapPx = (uPreviewCardMode > 0.5) ? (uOutputSize.y * 0.014) : 0.0;
                float halfGap = cardGapPx * 0.5;
                float splitPx = uSplitRatio * uOutputSize.y;
                float cornerRadius = min(uOutputSize.x * 0.048, 34.0);

                // In preview card mode, render pure #000000 gap between top and bottom cards
                if (uPreviewCardMode > 0.5 && abs(px.y - splitPx) < halfGap) {
                    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                    return;
                }

                vec4 finalColor;
                float cardSdf = -10.0;

                if (px.y < splitPx) {
                    float topCardHeightPx = max(splitPx - halfGap, 1.0);
                    float localY = clamp(px.y / topCardHeightPx, 0.0, 1.0);

                    if (uPreviewCardMode > 0.5) {
                        cardSdf = roundedRectSdf(
                            px,
                            vec2(0.5, 0.5),
                            vec2(uOutputSize.x - 0.5, topCardHeightPx - 0.5),
                            cornerRadius
                        );
                    }

                    if (uFacecamMode < 0.5) {
                        // SINGLE FACE-CAM MODE: Centered 1:1 square facecam + full-width heavily blurred backdrop
                        vec2 camMin = vec2(uCamRect.x, uCamRect.y);
                        vec2 camMax = vec2(uCamRect.z, uCamRect.w);
                        vec2 camSpan = max(camMax - camMin, vec2(0.02));

                        float topBandAspect = uOutputSize.x / topCardHeightPx;
                        float squareWidthX = min(1.0 / max(topBandAspect, 0.1), 1.0);
                        float sqLeft = 0.5 - 0.5 * squareWidthX;
                        float sqRight = 0.5 + 0.5 * squareWidthX;

                        if (outX >= sqLeft && outX <= sqRight) {
                            float lx = (outX - sqLeft) / max(squareWidthX, 0.0001);
                            finalColor = sampleAspectLockedCam(vec2(lx, localY), uCamRect, 1.0);
                        } else {
                            vec2 stretchedUv = camMin + vec2(outX, localY) * camSpan;
                            vec4 blurred = sampleBlurredCam(stretchedUv, camMin, camMax);

                            float edgeDist = min(abs(outX - sqLeft), abs(outX - sqRight));
                            float shadow = mix(0.58, 0.82, smoothstep(0.0, 0.045, edgeDist));
                            finalColor = vec4(blurred.rgb * shadow, 1.0);
                        }
                    } else {
                        // DUAL FACE-CAMS MODE (2 Streamers)
                        float dividerHalfPx = max(1.25, uOutputSize.x * 0.0024);

                        if (uDualLayout < 0.5) {
                            // SIDE-BY-SIDE: 50/50 Horizontal Split (Left: Cam 1, Right: Cam 2)
                            float midX = uOutputSize.x * 0.5;
                            float distDiv = abs(px.x - midX);
                            if (distDiv <= dividerHalfPx) {
                                // Clean monochrome divider line (crisp dark core with subtle frosted center sheen)
                                float sheen = 1.0 - smoothstep(0.0, dividerHalfPx, distDiv);
                                finalColor = vec4(vec3(0.18 * sheen + 0.04), 1.0);
                            } else if (px.x < midX) {
                                float slotW = max(midX - dividerHalfPx, 1.0);
                                float slotAspect = slotW / topCardHeightPx;
                                float lx = clamp(px.x / slotW, 0.0, 1.0);
                                finalColor = sampleAspectLockedCam(vec2(lx, localY), uCamRect, slotAspect);
                            } else {
                                float rightStart = midX + dividerHalfPx;
                                float slotW = max(uOutputSize.x - rightStart, 1.0);
                                float slotAspect = slotW / topCardHeightPx;
                                float lx = clamp((px.x - rightStart) / slotW, 0.0, 1.0);
                                finalColor = sampleAspectLockedCam(vec2(lx, localY), uCam2Rect, slotAspect);
                            }
                        } else {
                            // STACKED: 50/50 Vertical Split (Top: Cam 1, Bottom: Cam 2), full-width aspect-locked
                            float midY = topCardHeightPx * 0.5;
                            float distDiv = abs(px.y - midY);
                            if (distDiv <= dividerHalfPx) {
                                float sheen = 1.0 - smoothstep(0.0, dividerHalfPx, distDiv);
                                finalColor = vec4(vec3(0.18 * sheen + 0.04), 1.0);
                            } else if (px.y < midY) {
                                float slotH = max(midY - dividerHalfPx, 1.0);
                                float slotAspect = uOutputSize.x / slotH;
                                float ly = clamp(px.y / slotH, 0.0, 1.0);
                                finalColor = sampleAspectLockedCam(vec2(outX, ly), uCamRect, slotAspect);
                            } else {
                                float botStart = midY + dividerHalfPx;
                                float slotH = max(topCardHeightPx - botStart, 1.0);
                                float slotAspect = uOutputSize.x / slotH;
                                float ly = clamp((px.y - botStart) / slotH, 0.0, 1.0);
                                finalColor = sampleAspectLockedCam(vec2(outX, ly), uCam2Rect, slotAspect);
                            }
                        }
                    }
                } else {
                    // BOTTOM CARD: Two-layer Main Video stack (UNCHANGED)
                    // Layer 1 (Background): Scaled to cover 100% + ~24px Gaussian blur + 0.75 dim
                    // Layer 2 (Foreground): Sharp main video scaled by 0.40x..3.00x + clamped pan
                    float botTopPx = splitPx + halfGap;
                    float botHeightPx = max(uOutputSize.y - botTopPx, 1.0);
                    float lx = outX;
                    float ly = clamp((px.y - botTopPx) / botHeightPx, 0.0, 1.0);

                    if (uPreviewCardMode > 0.5) {
                        cardSdf = roundedRectSdf(
                            px,
                            vec2(0.5, botTopPx + 0.5),
                            vec2(uOutputSize.x - 0.5, uOutputSize.y - 0.5),
                            cornerRadius
                        );
                    }

                    float botAspect = uOutputSize.x / botHeightPx;

                    // Cover-mode dimensions of the video relative to the bottom container
                    float baseCoverW = 1.0;
                    float baseCoverH = 1.0;
                    if (uVideoAspect > botAspect) {
                        baseCoverW = uVideoAspect / botAspect;
                    } else {
                        baseCoverH = botAspect / uVideoAspect;
                    }

                    float fgW = baseCoverW * uMainZoom;
                    float fgH = baseCoverH * uMainZoom;

                    // Keep sharp foreground clamped cleanly inside bottom card bounds when < 1.0
                    // and avoid exposing gaps when zoomed in >= 1.0
                    float maxShiftX = abs(fgW - 1.0) * 0.5;
                    float maxShiftY = abs(fgH - 1.0) * 0.5;

                    float fgCenterX = 0.5 + uMainPan.x * maxShiftX;
                    float fgCenterY = 0.5 + uMainPan.y * maxShiftY;

                    float fgLeft = fgCenterX - fgW * 0.5;
                    float fgTop = fgCenterY - fgH * 0.5;

                    float fgU = (lx - fgLeft) / max(fgW, 0.0001);
                    float fgV = (ly - fgTop) / max(fgH, 0.0001);

                    if (fgU >= 0.0 && fgU <= 1.0 && fgV >= 0.0 && fgV <= 1.0) {
                        // Foreground Layer: crisp sharp video
                        finalColor = sampleVideo(vec2(fgU, fgV));
                    } else {
                        // Background Layer: synchronized full-bleed cover video with 24px blur & 0.75 brightness
                        vec2 bgUv = vec2(
                            0.5 + (lx - 0.5) / baseCoverW,
                            0.5 + (ly - 0.5) / baseCoverH
                        );
                        // Scale 24px visual radius (12px per tap across [-2..2]) relative to output resolution
                        float blurRadiusPx = 24.0 * (uOutputSize.x / 720.0);
                        float tapStepPx = blurRadiusPx * 0.5;
                        vec2 blurStepUv = vec2(
                            tapStepPx / max(uOutputSize.x * baseCoverW, 1.0),
                            tapStepPx / max(botHeightPx * baseCoverH, 1.0)
                        );
                        vec4 blurredBg = sampleBlurredMain(bgUv, blurStepUv);

                        // Subtle drop shadow near the edges of the sharp foreground video
                        float distX = max(fgLeft - lx, lx - (fgLeft + fgW));
                        float distY = max(fgTop - ly, ly - (fgTop + fgH));
                        float edgeDist = max(distX, distY);
                        float edgeShadow = mix(0.62, 0.75, smoothstep(0.0, 0.035, edgeDist));

                        finalColor = vec4(blurredBg.rgb * edgeShadow, 1.0);
                    }
                }

                if (uPreviewCardMode > 0.5) {
                    // Pure black outside rounded card + subtle 1.5px frosted white/15 border
                    float outsideMask = smoothstep(-0.75, 0.75, cardSdf);
                    float borderBand = (1.0 - smoothstep(0.0, 1.8, abs(cardSdf + 0.75))) * (1.0 - outsideMask);
                    vec3 bordered = mix(finalColor.rgb, vec3(1.0), borderBand * 0.16);
                    vec3 masked = mix(bordered, vec3(0.0), outsideMask);
                    gl_FragColor = vec4(masked, 1.0);
                } else {
                    gl_FragColor = finalColor;
                }
            }
        """
    }
}
