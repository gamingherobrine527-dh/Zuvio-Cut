//! Direct Android JNI entry points exposing `HybridCompositor` to
//! `com.example.engine.RustRenderBridge` using zero-codegen ARGB `IntArray` buffers.

use jni::objects::{JClass, JIntArray, JString};
use jni::sys::{jboolean, jfloat, jint, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

use crate::compositor::{BlendMode, Compositor, CpuCompositor, HybridCompositor, TransitionPass};
use crate::frame::Frame;

fn opt_jstring(env: &mut JNIEnv, s: JString) -> Option<String> {
    if s.is_null() {
        return None;
    }
    env.get_string(&s).ok().map(|js| js.into())
}

#[no_mangle]
pub extern "system" fn Java_com_example_engine_RustRenderBridge_nativeGetBackendName(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let comp = HybridCompositor::new();
    let name = comp.backend_name();
    env.new_string(name)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_example_engine_RustRenderBridge_nativeCombineTransition(
    mut env: JNIEnv,
    _class: JClass,
    width: jint,
    height: jint,
    out_argb: JIntArray,
    in_argb: JIntArray,
    dst_argb: JIntArray,
    shader_id: JString,
    xfade_shape: JString,
    progress: jfloat,
    intensity: jfloat,
    variant_index: jint,
) -> jboolean {
    if width <= 0 || height <= 0 {
        return JNI_FALSE;
    }
    let w = width as u32;
    let h = height as u32;
    let count = match (w as usize).checked_mul(h as usize) {
        Some(c) if c > 0 => c,
        _ => return JNI_FALSE,
    };

    let mut out_buf = vec![0i32; count];
    let mut in_buf = vec![0i32; count];
    if env.get_int_array_region(&out_argb, 0, &mut out_buf).is_err()
        || env.get_int_array_region(&in_argb, 0, &mut in_buf).is_err()
    {
        return JNI_FALSE;
    }

    let Some(from) = Frame::from_android_argb(w, h, &out_buf) else {
        return JNI_FALSE;
    };
    let Some(to) = Frame::from_android_argb(w, h, &in_buf) else {
        return JNI_FALSE;
    };

    let pass = TransitionPass {
        shader_id: opt_jstring(&mut env, shader_id),
        xfade: opt_jstring(&mut env, xfade_shape),
        progress,
        intensity,
        variant_index,
    };

    let mut comp = HybridCompositor::new();
    let Some(result) = comp.combine(w, h, progress, &from, &to, &pass) else {
        return JNI_FALSE;
    };
    if comp.lost() {
        return JNI_FALSE;
    }

    let mut dst_buf = vec![0i32; count];
    if !result.write_android_argb(&mut dst_buf) {
        return JNI_FALSE;
    }
    if env.set_int_array_region(&dst_argb, 0, &dst_buf).is_err() {
        return JNI_FALSE;
    }
    JNI_TRUE
}

#[no_mangle]
pub extern "system" fn Java_com_example_engine_RustRenderBridge_nativeBlendLayer(
    env: JNIEnv,
    _class: JClass,
    width: jint,
    height: jint,
    base_argb: JIntArray,
    top_argb: JIntArray,
    dst_argb: JIntArray,
    opacity: jfloat,
    blend_mode: jint,
) -> jboolean {
    if width <= 0 || height <= 0 {
        return JNI_FALSE;
    }
    let w = width as u32;
    let h = height as u32;
    let count = match (w as usize).checked_mul(h as usize) {
        Some(c) if c > 0 => c,
        _ => return JNI_FALSE,
    };

    let mut base_buf = vec![0i32; count];
    let mut top_buf = vec![0i32; count];
    if env.get_int_array_region(&base_argb, 0, &mut base_buf).is_err()
        || env.get_int_array_region(&top_argb, 0, &mut top_buf).is_err()
    {
        return JNI_FALSE;
    }

    let Some(base) = Frame::from_android_argb(w, h, &base_buf) else {
        return JNI_FALSE;
    };
    let Some(top) = Frame::from_android_argb(w, h, &top_buf) else {
        return JNI_FALSE;
    };

    let Some(result) = CpuCompositor::blend_pair(&base, &top, opacity, BlendMode::from_i32(blend_mode)) else {
        return JNI_FALSE;
    };
    let mut dst_buf = vec![0i32; count];
    if !result.write_android_argb(&mut dst_buf) {
        return JNI_FALSE;
    }
    if env.set_int_array_region(&dst_argb, 0, &dst_buf).is_err() {
        return JNI_FALSE;
    }
    JNI_TRUE
}
