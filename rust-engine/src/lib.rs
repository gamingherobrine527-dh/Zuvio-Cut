//! Zuvio Cut native Rust rendering engine crate (`zuvio_rust_engine`).
//!
//! - `frame`: RGBA8 pixel buffers, clamped samplers, and Android ARGB conversion
//! - `compositor`: `Compositor` trait, `CpuCompositor`, and `HybridCompositor`
//! - `transitions`: All converted WGSL transition shaders + `transitions.rs` `xfade` fallbacks
//! - `wgpu_backend`: Optional `--features wgpu-gpu` shader compositor
//! - `jni_bridge`: Direct Android JNI entry points (`--features android-jni`, enabled by default)

pub mod compositor;
pub mod frame;
pub mod transitions;

#[cfg(feature = "wgpu-gpu")]
pub mod wgpu_backend;

#[cfg(feature = "android-jni")]
pub mod jni_bridge;

pub use compositor::{BlendMode, Compositor, CpuCompositor, FramePlan, HybridCompositor, LayerSpec, TransitionPass};
pub use frame::Frame;
