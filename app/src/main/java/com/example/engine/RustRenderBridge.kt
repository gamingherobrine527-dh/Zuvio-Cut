package com.example.engine

import android.graphics.Bitmap
import com.example.model.BlendModeOption
import com.example.model.ClipTransitionConfig

enum class RenderBackendMode {
    RUST_NATIVE,
    KOTLIN_CANVAS_FALLBACK
}

/**
 * Direct JNI bridge to `rust-engine` (`libzuvio_rust_engine.so`).
 *
 * When the native `.so` is present in `jniLibs/`, transitions and layer blends delegate to
 * Rust (`HybridCompositor`: CPU pixel engine or optional `wgpu-gpu`). When `.so` is absent
 * (e.g., JVM unit tests or pure-Kotlin cloud builds without NDK), [isNativeAvailable] stays
 * `false` so callers transparently use the Kotlin Canvas renderer without crashing.
 */
object RustRenderBridge {

    private const val NATIVE_LIB_NAME = "zuvio_rust_engine"
    private const val MAX_NATIVE_PIXELS = 4096 * 4096

    val isNativeAvailable: Boolean = try {
        System.loadLibrary(NATIVE_LIB_NAME)
        true
    } catch (_: Throwable) {
        false
    }

    val backendMode: RenderBackendMode
        get() = if (isNativeAvailable) RenderBackendMode.RUST_NATIVE else RenderBackendMode.KOTLIN_CANVAS_FALLBACK

    fun activeBackendName(): String {
        if (!isNativeAvailable) return "kotlin-canvas-fallback"
        return runCatching { nativeGetBackendName() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "rust-cpu"
    }

    private class ScratchBuffers(
        var a: IntArray = IntArray(0),
        var b: IntArray = IntArray(0),
        var dst: IntArray = IntArray(0)
    ) {
        fun ensureCapacity(count: Int) {
            if (a.size < count) a = IntArray(count)
            if (b.size < count) b = IntArray(count)
            if (dst.size < count) dst = IntArray(count)
        }
    }

    private val scratchPool = ThreadLocal<ScratchBuffers>()

    private fun acquireScratch(count: Int): ScratchBuffers {
        val buf = scratchPool.get() ?: ScratchBuffers().also { scratchPool.set(it) }
        buf.ensureCapacity(count)
        return buf
    }

    /**
     * Combines [outBmp] -> [inBmp] into [dstBmp] using the Rust `HybridCompositor`.
     * Returns `false` if native library is unavailable or buffers are incompatible,
     * allowing [TransitionShaderRenderer] to fall back to Kotlin Canvas rendering.
     */
    fun combineTransition(
        outBmp: Bitmap,
        inBmp: Bitmap,
        dstBmp: Bitmap,
        config: ClipTransitionConfig,
        rawT: Float
    ): Boolean {
        if (!isNativeAvailable) return false
        val w = outBmp.width
        val h = outBmp.height
        if (w <= 0 || h <= 0) return false
        if (inBmp.width != w || inBmp.height != h || dstBmp.width != w || dstBmp.height != h) return false
        if (outBmp.isRecycled || inBmp.isRecycled || dstBmp.isRecycled) return false
        if (!dstBmp.isMutable) return false
        val countLong = w.toLong() * h.toLong()
        if (countLong <= 0L || countLong > MAX_NATIVE_PIXELS) return false
        val count = countLong.toInt()

        val shaderId = config.shaderEffectId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val xfadeShape = config.xfadeShape?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (shaderId == null && xfadeShape == null) return false

        return runCatching {
            val scratch = acquireScratch(count)
            outBmp.getPixels(scratch.a, 0, w, 0, 0, w, h)
            inBmp.getPixels(scratch.b, 0, w, 0, 0, w, h)
            val ok = nativeCombineTransition(
                width = w,
                height = h,
                outArgb = scratch.a,
                inArgb = scratch.b,
                dstArgb = scratch.dst,
                shaderId = shaderId,
                xfadeShape = xfadeShape,
                progress = rawT.coerceIn(0f, 1f),
                intensity = config.intensity.coerceIn(0f, 1f),
                variantIndex = config.variantIndex
            )
            if (ok) {
                dstBmp.setPixels(scratch.dst, 0, w, 0, 0, w, h)
            }
            ok
        }.getOrDefault(false)
    }

    /**
     * Blends [topBmp] over [baseBmp] into [dstBmp] using Rust `CpuCompositor::blend_pair`.
     * [blendModeCode]: 0 = Normal, 1 = Screen, 2 = Multiply, 3 = Overlay, 4 = Add.
     */
    fun blendLayer(
        baseBmp: Bitmap,
        topBmp: Bitmap,
        dstBmp: Bitmap,
        opacity: Float,
        blendModeCode: Int
    ): Boolean {
        if (!isNativeAvailable) return false
        val w = baseBmp.width
        val h = baseBmp.height
        if (w <= 0 || h <= 0) return false
        if (topBmp.width != w || topBmp.height != h || dstBmp.width != w || dstBmp.height != h) return false
        if (baseBmp.isRecycled || topBmp.isRecycled || dstBmp.isRecycled) return false
        if (!dstBmp.isMutable) return false
        val countLong = w.toLong() * h.toLong()
        if (countLong <= 0L || countLong > MAX_NATIVE_PIXELS) return false
        val count = countLong.toInt()

        return runCatching {
            val scratch = acquireScratch(count)
            baseBmp.getPixels(scratch.a, 0, w, 0, 0, w, h)
            topBmp.getPixels(scratch.b, 0, w, 0, 0, w, h)
            val ok = nativeBlendLayer(
                width = w,
                height = h,
                baseArgb = scratch.a,
                topArgb = scratch.b,
                dstArgb = scratch.dst,
                opacity = opacity.coerceIn(0f, 1f),
                blendMode = blendModeCode
            )
            if (ok) {
                dstBmp.setPixels(scratch.dst, 0, w, 0, 0, w, h)
            }
            ok
        }.getOrDefault(false)
    }

    fun blendModeToNativeCode(mode: BlendModeOption): Int = when (mode) {
        BlendModeOption.NORMAL -> 0
        BlendModeOption.SCREEN -> 1
        BlendModeOption.MULTIPLY -> 2
    }

    @JvmStatic
    private external fun nativeGetBackendName(): String

    @JvmStatic
    private external fun nativeCombineTransition(
        width: Int,
        height: Int,
        outArgb: IntArray,
        inArgb: IntArray,
        dstArgb: IntArray,
        shaderId: String?,
        xfadeShape: String?,
        progress: Float,
        intensity: Float,
        variantIndex: Int
    ): Boolean

    @JvmStatic
    private external fun nativeBlendLayer(
        width: Int,
        height: Int,
        baseArgb: IntArray,
        topArgb: IntArray,
        dstArgb: IntArray,
        opacity: Float,
        blendMode: Int
    ): Boolean
}
