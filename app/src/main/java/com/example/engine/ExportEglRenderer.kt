package com.example.engine

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Zero-CPU-round-trip EGL14 + OpenGL ES 2.0 renderer attached directly to
 * `MediaCodec.createInputSurface()`.
 *
 * Supports:
 * 1. Hardware OES video texture rendering (`samplerExternalOES`) with GPU aspect-fit/crop,
 *    rotation/transform matrix, and basic GPU color grading (brightness/contrast/saturation/warmth).
 * 2. Optional alpha-blended `GL_TEXTURE_2D` overlay layer (single reusable texture updated via
 *    `glTexSubImage2D` only when overlay content changes) for captions/text/stickers.
 * 3. Direct full-frame `GL_TEXTURE_2D` blit fallback for complex multi-track/transition frames.
 */
class ExportEglRenderer(
    private val outputSurface: Surface,
    private val outputWidth: Int,
    private val outputHeight: Int
) {
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    // Full-screen quad vertices (x, y, u, v)
    private val quadVertices: FloatBuffer = ByteBuffer
        .allocateDirect(4 * 4 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(
                floatArrayOf(
                    -1f, -1f, 0f, 0f,
                     1f, -1f, 1f, 0f,
                    -1f,  1f, 0f, 1f,
                     1f,  1f, 1f, 1f
                )
            )
            position(0)
        }

    // OES video shader
    private var oesProgram = 0
    private var oesPosLoc = -1
    private var oesTexLoc = -1
    private var oesMvpLoc = -1
    private var oesStMatrixLoc = -1
    private var oesBrightnessLoc = -1
    private var oesContrastLoc = -1
    private var oesSaturationLoc = -1
    private var oesWarmthLoc = -1

    // 2D RGBA overlay / full-frame shader
    private var tex2dProgram = 0
    private var tex2dPosLoc = -1
    private var tex2dTexLoc = -1
    private var tex2dMvpLoc = -1

    private var videoTextureId = 0
    private var overlayTextureId = 0
    private var overlayTexWidth = 0
    private var overlayTexHeight = 0

    private var surfaceTexture: SurfaceTexture? = null
    private var decoderSurface: Surface? = null
    private var frameThread: HandlerThread? = null
    private var frameHandler: Handler? = null
    private val frameAvailableLock = Object()
    private val frameAvailable = AtomicBoolean(false)

    private val stMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val flipYMatrix = FloatArray(16).apply {
        Matrix.setIdentityM(this, 0)
        // Android Bitmap origin is top-left while GL texture V=0 is bottom-left.
        Matrix.scaleM(this, 0, 1f, -1f, 1f)
    }

    init {
        initEgl()
        initGlPrograms()
        Matrix.setIdentityM(stMatrix, 0)
        Matrix.setIdentityM(mvpMatrix, 0)
    }

    private fun initEgl() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(eglDisplay != EGL14.EGL_NO_DISPLAY) { "Unable to get EGL14 display" }
        val version = IntArray(2)
        check(EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) { "Unable to initialize EGL14" }

        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL_RECORDABLE_ANDROID, 1,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        check(EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, configs.size, numConfigs, 0)) {
            "Unable to choose EGLConfig for MediaCodec Surface"
        }
        val config = configs[0] ?: error("No suitable EGLConfig found")

        val contextAttribs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
            EGL14.EGL_NONE
        )
        eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
        check(eglContext != EGL14.EGL_NO_CONTEXT) { "Failed to create EGL context" }

        val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, outputSurface, surfaceAttribs, 0)
        check(eglSurface != EGL14.EGL_NO_SURFACE) { "Failed to create EGL window surface" }

        check(EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            "eglMakeCurrent failed"
        }
        GLES20.glViewport(0, 0, outputWidth, outputHeight)
    }

    private fun initGlPrograms() {
        oesProgram = buildProgram(VERTEX_SHADER, OES_FRAGMENT_SHADER)
        oesPosLoc = GLES20.glGetAttribLocation(oesProgram, "aPosition")
        oesTexLoc = GLES20.glGetAttribLocation(oesProgram, "aTexCoord")
        oesMvpLoc = GLES20.glGetUniformLocation(oesProgram, "uMvpMatrix")
        oesStMatrixLoc = GLES20.glGetUniformLocation(oesProgram, "uStMatrix")
        oesBrightnessLoc = GLES20.glGetUniformLocation(oesProgram, "uBrightness")
        oesContrastLoc = GLES20.glGetUniformLocation(oesProgram, "uContrast")
        oesSaturationLoc = GLES20.glGetUniformLocation(oesProgram, "uSaturation")
        oesWarmthLoc = GLES20.glGetUniformLocation(oesProgram, "uWarmth")

        tex2dProgram = buildProgram(VERTEX_SHADER_2D, TEX2D_FRAGMENT_SHADER)
        tex2dPosLoc = GLES20.glGetAttribLocation(tex2dProgram, "aPosition")
        tex2dTexLoc = GLES20.glGetAttribLocation(tex2dProgram, "aTexCoord")
        tex2dMvpLoc = GLES20.glGetUniformLocation(tex2dProgram, "uMvpMatrix")

        val ids = IntArray(2)
        GLES20.glGenTextures(2, ids, 0)
        videoTextureId = ids[0]
        overlayTextureId = ids[1]

        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTextureId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTextureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    }

    /**
     * Lazily creates a dedicated [SurfaceTexture] + [Surface] for a hardware `MediaCodec` video
     * decoder. Frames arrive on a separate `HandlerThread` so `awaitNextDecoderFrame()` never deadlocks.
     */
    fun getOrCreateDecoderSurface(): Surface {
        decoderSurface?.let { return it }
        val thread = HandlerThread("ZuvioExportFrameListener").apply { start() }
        val handler = Handler(thread.looper)
        val st = SurfaceTexture(videoTextureId).apply {
            setOnFrameAvailableListener({
                synchronized(frameAvailableLock) {
                    frameAvailable.set(true)
                    frameAvailableLock.notifyAll()
                }
            }, handler)
        }
        val surf = Surface(st)
        frameThread = thread
        frameHandler = handler
        surfaceTexture = st
        decoderSurface = surf
        return surf
    }

    fun clearPendingDecoderFrame() {
        synchronized(frameAvailableLock) {
            frameAvailable.set(false)
        }
    }

    /**
     * Waits up to [timeoutMs] for the hardware decoder to publish a new frame to the OES texture,
     * then latches it via `updateTexImage()`.
     */
    fun awaitAndLatchDecoderFrame(timeoutMs: Long = 250L): Boolean {
        val st = surfaceTexture ?: return false
        val deadlineNs = System.nanoTime() + timeoutMs * 1_000_000L
        synchronized(frameAvailableLock) {
            while (!frameAvailable.get()) {
                val remainNs = deadlineNs - System.nanoTime()
                if (remainNs <= 0L) return false
                try {
                    val waitMs = (remainNs / 1_000_000L).coerceAtLeast(1L)
                    frameAvailableLock.wait(waitMs)
                } catch (_: InterruptedException) {
                    return false
                }
            }
            frameAvailable.set(false)
        }
        st.updateTexImage()
        st.getTransformMatrix(stMatrix)
        return true
    }

    /**
     * Uploads [overlayBitmap] into the reusable `GL_TEXTURE_2D` texture.
     * Uses `texSubImage2D` after the first allocation to eliminate GPU texture reallocation overhead.
     */
    fun uploadBitmapToOverlayTexture(bitmap: Bitmap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTextureId)
        if (overlayTexWidth != bitmap.width || overlayTexHeight != bitmap.height) {
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            overlayTexWidth = bitmap.width
            overlayTexHeight = bitmap.height
        } else {
            GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bitmap)
        }
    }

    /**
     * Draws the currently latched hardware OES video frame directly to the encoder `EGLSurface`
     * with optional aspect fit/crop scaling, color grading, and alpha-blended RGBA overlay texture.
     */
    fun drawVideoFrameAndSwap(
        srcWidth: Int,
        srcHeight: Int,
        presentationTimeUs: Long,
        centerCrop: Boolean = false,
        brightness: Float = 0f,
        contrast: Float = 1f,
        saturation: Float = 1f,
        warmth: Float = 0f,
        hasOverlayTexture: Boolean = false
    ) {
        makeCurrentIfNeeded()
        GLES20.glViewport(0, 0, outputWidth, outputHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_BLEND)

        // Compute aspect-preserving MVP matrix
        Matrix.setIdentityM(mvpMatrix, 0)
        if (srcWidth > 0 && srcHeight > 0) {
            val srcAspect = srcWidth.toFloat() / srcHeight.toFloat()
            val dstAspect = outputWidth.toFloat() / outputHeight.toFloat()
            var sx = 1f
            var sy = 1f
            if (centerCrop) {
                if (srcAspect > dstAspect) sx = srcAspect / dstAspect else sy = dstAspect / srcAspect
            } else {
                if (srcAspect > dstAspect) sy = dstAspect / srcAspect else sx = srcAspect / dstAspect
            }
            Matrix.scaleM(mvpMatrix, 0, sx, sy, 1f)
        }

        GLES20.glUseProgram(oesProgram)
        quadVertices.position(0)
        GLES20.glVertexAttribPointer(oesPosLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)
        GLES20.glEnableVertexAttribArray(oesPosLoc)
        quadVertices.position(2)
        GLES20.glVertexAttribPointer(oesTexLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)
        GLES20.glEnableVertexAttribArray(oesTexLoc)

        GLES20.glUniformMatrix4fv(oesMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(oesStMatrixLoc, 1, false, stMatrix, 0)
        GLES20.glUniform1f(oesBrightnessLoc, brightness)
        GLES20.glUniform1f(oesContrastLoc, contrast)
        GLES20.glUniform1f(oesSaturationLoc, saturation)
        GLES20.glUniform1f(oesWarmthLoc, warmth)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTextureId)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        if (hasOverlayTexture && overlayTexWidth > 0 && overlayTexHeight > 0) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            drawTex2dQuad()
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, presentationTimeUs * 1000L)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    /**
     * Blits a full-frame reusable RGBA `Bitmap` onto the encoder `EGLSurface` (used for complex
     * multi-layer / transition / mask frames without falling back to slow `lockCanvas`).
     */
    fun drawFullFrameBitmapAndSwap(bitmap: Bitmap, presentationTimeUs: Long) {
        makeCurrentIfNeeded()
        uploadBitmapToOverlayTexture(bitmap)
        GLES20.glViewport(0, 0, outputWidth, outputHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_BLEND)
        drawTex2dQuad()
        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, presentationTimeUs * 1000L)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun drawTex2dQuad() {
        GLES20.glUseProgram(tex2dProgram)
        quadVertices.position(0)
        GLES20.glVertexAttribPointer(tex2dPosLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)
        GLES20.glEnableVertexAttribArray(tex2dPosLoc)
        quadVertices.position(2)
        GLES20.glVertexAttribPointer(tex2dTexLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)
        GLES20.glEnableVertexAttribArray(tex2dTexLoc)
        GLES20.glUniformMatrix4fv(tex2dMvpLoc, 1, false, flipYMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTextureId)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun makeCurrentIfNeeded() {
        if (EGL14.eglGetCurrentContext() != eglContext || EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW) != eglSurface) {
            EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        }
    }

    private fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            error("GL program link failed: $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("GL shader compile failed: $log")
        }
        return shader
    }

    fun release() {
        runCatching { decoderSurface?.release() }
        decoderSurface = null
        runCatching { surfaceTexture?.release() }
        surfaceTexture = null
        runCatching { frameThread?.quitSafely() }
        frameThread = null
        frameHandler = null

        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            runCatching {
                EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                if (videoTextureId != 0 || overlayTextureId != 0) {
                    GLES20.glDeleteTextures(2, intArrayOf(videoTextureId, overlayTextureId), 0)
                }
                if (oesProgram != 0) GLES20.glDeleteProgram(oesProgram)
                if (tex2dProgram != 0) GLES20.glDeleteProgram(tex2dProgram)
            }
            runCatching {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            }
            if (eglSurface != EGL14.EGL_NO_SURFACE) runCatching { EGL14.eglDestroySurface(eglDisplay, eglSurface) }
            if (eglContext != EGL14.EGL_NO_CONTEXT) runCatching { EGL14.eglDestroyContext(eglDisplay, eglContext) }
            runCatching { EGL14.eglReleaseThread() }
            runCatching { EGL14.eglTerminate(eglDisplay) }
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
        videoTextureId = 0
        overlayTextureId = 0
        oesProgram = 0
        tex2dProgram = 0
    }

    companion object {
        private const val EGL_RECORDABLE_ANDROID = 0x3142

        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uStMatrix;
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vTexCoord = (uStMatrix * aTexCoord).xy;
            }
        """

        private const val OES_FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES sTexture;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uWarmth;
            void main() {
                vec4 c = texture2D(sTexture, vTexCoord);
                vec3 rgb = c.rgb + vec3(uBrightness);
                rgb = (rgb - 0.5) * uContrast + 0.5;
                float luma = dot(rgb, vec3(0.299, 0.587, 0.114));
                rgb = mix(vec3(luma), rgb, uSaturation);
                rgb.r += uWarmth * 0.08;
                rgb.b -= uWarmth * 0.08;
                gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), 1.0);
            }
        """

        private const val VERTEX_SHADER_2D = """
            uniform mat4 uMvpMatrix;
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vTexCoord = aTexCoord.xy;
            }
        """

        private const val TEX2D_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D sTexture;
            void main() {
                gl_FragColor = texture2D(sTexture, vTexCoord);
            }
        """
    }
}
