package com.example.media

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import com.example.model.SplitScreenConfig
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

private const val TAG = "VideoPreviewController"

/**
 * Drives a hardware-decoded MediaPlayer directly into an OpenGL ES 2.0 GLSurfaceView
 * using the shared SplitScreenGlRenderer.
 */
class VideoPreviewController(
    private val context: Context,
    private val onPositionChanged: (Long) -> Unit,
    private val onPlaybackStateChanged: (Boolean) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val configRef = AtomicReference(SplitScreenConfig())
    private val frameAvailable = AtomicBoolean(false)

    private var glSurfaceView: GLSurfaceView? = null
    private var mediaPlayer: MediaPlayer? = null
    private var surfaceTexture: SurfaceTexture? = null
    private var decoderSurface: Surface? = null
    private var glRenderer: SplitScreenGlRenderer? = null

    private var currentUri: Uri? = null
    private var isPrepared = false
    private var desiredPlaying = false
    private var isMuted = false
    private var trimStartMs = 0L
    private var trimEndMs = Long.MAX_VALUE
    private var pendingSeekMs: Long? = null

    private val stMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private var viewportWidth = 0
    private var viewportHeight = 0

    private val progressPoller = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            if (mp != null && isPrepared) {
                try {
                    val pos = mp.currentPosition.toLong()
                    if (mp.isPlaying) {
                        if (pos >= trimEndMs && trimEndMs > trimStartMs) {
                            seekInternal(trimStartMs)
                            onPositionChanged(trimStartMs)
                        } else {
                            onPositionChanged(pos)
                        }
                        mainHandler.postDelayed(this, 50L)
                        return
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    fun attachSurfaceView(view: GLSurfaceView) {
        if (glSurfaceView === view) return
        glSurfaceView = view
        view.setEGLContextClientVersion(2)
        view.setRenderer(object : GLSurfaceView.Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                val renderer = SplitScreenGlRenderer()
                val texId = renderer.initialize()
                glRenderer = renderer

                val st = SurfaceTexture(texId).apply {
                    setOnFrameAvailableListener {
                        frameAvailable.set(true)
                        glSurfaceView?.requestRender()
                    }
                }
                surfaceTexture = st
                decoderSurface = Surface(st)

                mainHandler.post {
                    currentUri?.let { preparePlayer(it) }
                }
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                viewportWidth = width
                viewportHeight = height
                view.requestRender()
            }

            override fun onDrawFrame(gl: GL10?) {
                val st = surfaceTexture
                if (st != null && frameAvailable.compareAndSet(true, false)) {
                    try {
                        st.updateTexImage()
                        st.getTransformMatrix(stMatrix)
                    } catch (e: Exception) {
                        Log.w(TAG, "updateTexImage skipped", e)
                    }
                }
                glRenderer?.drawFrame(
                    outputWidth = viewportWidth,
                    outputHeight = viewportHeight,
                    transformMatrix = stMatrix,
                    config = configRef.get(),
                    previewCardMode = true
                )
            }
        })
        view.renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
    }

    fun updateConfig(config: SplitScreenConfig) {
        configRef.set(config)
        glSurfaceView?.requestRender()
    }

    fun updateTrimBounds(startMs: Long, endMs: Long) {
        trimStartMs = startMs.coerceAtLeast(0L)
        trimEndMs = endMs.coerceAtLeast(trimStartMs + 500L)
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            try {
                val pos = mp.currentPosition.toLong()
                if (pos < trimStartMs || pos > trimEndMs) {
                    seekInternal(trimStartMs)
                    onPositionChanged(trimStartMs)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun setVideoUri(uri: Uri?, startMs: Long = 0L, endMs: Long = Long.MAX_VALUE) {
        trimStartMs = startMs.coerceAtLeast(0L)
        trimEndMs = endMs
        if (uri == currentUri && mediaPlayer != null) return
        currentUri = uri
        if (uri == null) {
            releasePlayer()
            return
        }
        if (decoderSurface != null) {
            preparePlayer(uri)
        }
    }

    fun setPlaying(play: Boolean) {
        desiredPlaying = play
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        try {
            if (play) {
                val pos = mp.currentPosition.toLong()
                if (pos < trimStartMs || pos >= trimEndMs - 100L) {
                    seekInternal(trimStartMs)
                }
                if (!mp.isPlaying) {
                    mp.start()
                }
                startPolling()
                onPlaybackStateChanged(true)
            } else {
                if (mp.isPlaying) {
                    mp.pause()
                }
                stopPolling()
                onPlaybackStateChanged(false)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to toggle playback", e)
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        val vol = if (muted) 0f else 1f
        try {
            mediaPlayer?.setVolume(vol, vol)
        } catch (_: Exception) {
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(trimStartMs, trimEndMs)
        pendingSeekMs = clamped
        if (isPrepared) {
            seekInternal(clamped)
            onPositionChanged(clamped)
        }
    }

    fun pauseForBackground() {
        setPlaying(false)
        glSurfaceView?.onPause()
    }

    fun resumeFromBackground() {
        glSurfaceView?.onResume()
        glSurfaceView?.requestRender()
    }

    fun release() {
        stopPolling()
        releasePlayer()
        val view = glSurfaceView
        view?.queueEvent {
            glRenderer?.release()
            glRenderer = null
            decoderSurface?.release()
            decoderSurface = null
            surfaceTexture?.release()
            surfaceTexture = null
        }
        glSurfaceView = null
    }

    private fun preparePlayer(uri: Uri) {
        releasePlayer()
        val surface = decoderSurface ?: return
        try {
            val mp = MediaPlayer().apply {
                setDataSource(context, uri)
                setSurface(surface)
                isLooping = false
                setOnPreparedListener { player ->
                    isPrepared = true
                    val vol = if (isMuted) 0f else 1f
                    player.setVolume(vol, vol)
                    val targetSeek = pendingSeekMs ?: trimStartMs
                    pendingSeekMs = null
                    seekInternal(targetSeek)
                    onPositionChanged(targetSeek)
                    if (desiredPlaying) {
                        player.start()
                        startPolling()
                        onPlaybackStateChanged(true)
                    } else {
                        // Brief start/pause nudge ensures first frame renders into SurfaceTexture
                        glSurfaceView?.requestRender()
                        onPlaybackStateChanged(false)
                    }
                }
                setOnSeekCompleteListener {
                    glSurfaceView?.requestRender()
                }
                setOnCompletionListener {
                    if (desiredPlaying) {
                        seekInternal(trimStartMs)
                        start()
                        onPositionChanged(trimStartMs)
                    } else {
                        stopPolling()
                        onPlaybackStateChanged(false)
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error: what=$what extra=$extra")
                    stopPolling()
                    onPlaybackStateChanged(false)
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare MediaPlayer for $uri", e)
        }
    }

    private fun seekInternal(targetMs: Long) {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                mp.seekTo(targetMs, MediaPlayer.SEEK_CLOSEST)
            } else {
                mp.seekTo(targetMs.toInt())
            }
        } catch (e: Exception) {
            Log.w(TAG, "Seek failed", e)
        }
    }

    private fun startPolling() {
        mainHandler.removeCallbacks(progressPoller)
        mainHandler.post(progressPoller)
    }

    private fun stopPolling() {
        mainHandler.removeCallbacks(progressPoller)
    }

    private fun releasePlayer() {
        isPrepared = false
        stopPolling()
        mediaPlayer?.let { mp ->
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: Exception) {
            }
            try {
                mp.release()
            } catch (_: Exception) {
            }
        }
        mediaPlayer = null
    }
}
