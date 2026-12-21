# `zuvio_rust_engine` — Hybrid Rust NDK Compositor & Transition Engine

This Cargo crate provides the native rendering backend for **Zuvio Cut** while keeping all Jetpack Compose UI, ViewModels, media export plumbing, and catalogs in Kotlin.

## Architecture

- **`src/frame.rs`** — `Frame` (RGBA8) and Android `ARGB_8888` `IntArray` conversion (`from_android_argb`, `write_android_argb`), bilinear sampling, and pixel blending helpers.
- **`src/compositor.rs`** — `Compositor` trait (`render`, `combine`, `deliver_hdr`, `lost`, `backend_name`), `CpuCompositor` (`Normal`, `Screen`, `Multiply`, `Overlay`, `Add`), and `HybridCompositor`.
- **`src/transitions.rs`** — Native Rust implementations of all converted WGSL `shader_id` transitions (`all_transitions.txt`) plus all `xfade` fallback shapes (`transitions.rs`).
- **`src/wgpu_backend.rs`** — Optional GPU path enabled via `--features wgpu-gpu` with automatic `CpuCompositor` fallback.
- **`src/jni_bridge.rs`** — Direct JNI functions bound to `com.example.engine.RustRenderBridge`:
  - `nativeGetBackendName`
  - `nativeCombineTransition`
  - `nativeBlendLayer`

## Running Host Unit Tests

Run without Android JNI linkage on any host with Rust installed:

```bash
cd rust-engine
cargo test --no-default-features
```

## Building Android `.so` Libraries

When `libzuvio_rust_engine.so` is compiled into `app/src/main/jniLibs/<abi>/`, `RustRenderBridge` loads it automatically at runtime; otherwise `TransitionShaderRenderer` and `FrameCompositor` fall back seamlessly to the Kotlin Canvas implementation.

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk
./rust-engine/build-android.sh
# Optional GPU feature:
./rust-engine/build-android.sh wgpu-gpu
```
