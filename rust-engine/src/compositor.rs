//! Blending a plan's layers into one frame, modeled after `compositor.rs`.
//!
//! Provides the [`Compositor`] trait, [`CpuCompositor`] (zero-driver RGBA pixel
//! engine), and [`HybridCompositor`] (dispatches to optional `wgpu-gpu` when
//! compiled & available, falling back to `CpuCompositor` seamlessly).

use crate::frame::{sample_bilinear, to_bytes, Frame};

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum BlendMode {
    Normal = 0,
    Screen = 1,
    Multiply = 2,
    Overlay = 3,
    Add = 4,
}

impl BlendMode {
    pub fn from_i32(code: i32) -> Self {
        match code {
            1 => BlendMode::Screen,
            2 => BlendMode::Multiply,
            3 => BlendMode::Overlay,
            4 => BlendMode::Add,
            _ => BlendMode::Normal,
        }
    }
}

#[derive(Clone, Debug)]
pub struct LayerSpec<'a> {
    pub frame: &'a Frame,
    pub opacity: f32,
    pub offset_x: f32,
    pub offset_y: f32,
    pub scale: f32,
    pub rotation_deg: f32,
    pub blend_mode: BlendMode,
}

#[derive(Clone, Debug)]
pub struct FramePlan<'a> {
    pub width: u32,
    pub height: u32,
    pub background_rgba: [u8; 4],
    pub layers: Vec<LayerSpec<'a>>,
}

#[derive(Clone, Debug)]
pub struct TransitionPass {
    pub shader_id: Option<String>,
    pub xfade: Option<String>,
    pub progress: f32,
    pub intensity: f32,
    pub variant_index: i32,
}

/// Draws a plan into a frame and blends two finished frames across a cut.
pub trait Compositor {
    /// Draws `plan`'s layers bottom-most first over an opaque background.
    fn render(&mut self, plan: &FramePlan) -> Frame;

    /// Combines two finished frames with a transition: `from` -> `to` at `pass.progress`.
    fn combine(
        &mut self,
        _width: u32,
        _height: u32,
        _time: f32,
        _from: &Frame,
        _to: &Frame,
        _pass: &TransitionPass,
    ) -> Option<Frame> {
        None
    }

    fn deliver_hdr(&mut self, _on: bool) {}

    fn lost(&self) -> bool {
        false
    }

    fn backend_name(&self) -> &'static str {
        "rust-cpu"
    }
}

#[derive(Default)]
pub struct CpuCompositor {
    hdr_enabled: bool,
}

impl CpuCompositor {
    pub fn new() -> Self {
        Self { hdr_enabled: false }
    }

    pub fn blend_pair(base: &Frame, top: &Frame, opacity: f32, mode: BlendMode) -> Option<Frame> {
        if base.width == 0 || base.height == 0 || base.width != top.width || base.height != top.height {
            return None;
        }
        let alpha = opacity.clamp(0.0, 1.0);
        let mut out = base.clone();
        if alpha <= 0.001 {
            return Some(out);
        }
        for (dst, src) in out.pixels.chunks_exact_mut(4).zip(top.pixels.chunks_exact(4)) {
            let sa = (f32::from(src[3]) / 255.0) * alpha;
            if sa <= 0.001 {
                continue;
            }
            let dr = f32::from(dst[0]) / 255.0;
            let dg = f32::from(dst[1]) / 255.0;
            let db = f32::from(dst[2]) / 255.0;
            let sr = f32::from(src[0]) / 255.0;
            let sg = f32::from(src[1]) / 255.0;
            let sb = f32::from(src[2]) / 255.0;

            let (br, bg, bb) = match mode {
                BlendMode::Normal => (sr, sg, sb),
                BlendMode::Screen => (
                    1.0 - (1.0 - dr) * (1.0 - sr),
                    1.0 - (1.0 - dg) * (1.0 - sg),
                    1.0 - (1.0 - db) * (1.0 - sb),
                ),
                BlendMode::Multiply => (dr * sr, dg * sg, db * sb),
                BlendMode::Overlay => (
                    overlay_channel(dr, sr),
                    overlay_channel(dg, sg),
                    overlay_channel(db, sb),
                ),
                BlendMode::Add => (
                    (dr + sr).min(1.0),
                    (dg + sg).min(1.0),
                    (db + sb).min(1.0),
                ),
            };

            let out_r = dr * (1.0 - sa) + br * sa;
            let out_g = dg * (1.0 - sa) + bg * sa;
            let out_b = db * (1.0 - sa) + bb * sa;
            dst[0] = (out_r.clamp(0.0, 1.0) * 255.0).round() as u8;
            dst[1] = (out_g.clamp(0.0, 1.0) * 255.0).round() as u8;
            dst[2] = (out_b.clamp(0.0, 1.0) * 255.0).round() as u8;
            dst[3] = 255;
        }
        Some(out)
    }
}

#[inline]
fn overlay_channel(d: f32, s: f32) -> f32 {
    if d < 0.5 {
        2.0 * d * s
    } else {
        1.0 - 2.0 * (1.0 - d) * (1.0 - s)
    }
}

impl Compositor for CpuCompositor {
    fn render(&mut self, plan: &FramePlan) -> Frame {
        let mut out = Frame::black(plan.width, plan.height);
        out.fill([
            plan.background_rgba[0],
            plan.background_rgba[1],
            plan.background_rgba[2],
            255,
        ]);
        if plan.width == 0 || plan.height == 0 {
            return out;
        }
        let w_f = plan.width as f32;
        let h_f = plan.height as f32;

        for layer in &plan.layers {
            let opacity = layer.opacity.clamp(0.0, 1.0);
            if opacity <= 0.001 || layer.frame.width == 0 || layer.frame.height == 0 {
                continue;
            }
            let scale = layer.scale.max(0.01);
            let rad = -layer.rotation_deg.to_radians();
            let cos_a = rad.cos();
            let sin_a = rad.sin();
            let cx = 0.5 + layer.offset_x;
            let cy = 0.5 + layer.offset_y;

            for y in 0..plan.height {
                let v = (y as f32 + 0.5) / h_f;
                for x in 0..plan.width {
                    let u = (x as f32 + 0.5) / w_f;
                    let dx = (u - cx) * w_f;
                    let dy = (v - cy) * h_f;
                    let rx = (dx * cos_a - dy * sin_a) / (scale * w_f) + 0.5;
                    let ry = (dx * sin_a + dy * cos_a) / (scale * h_f) + 0.5;
                    if !(0.0..=1.0).contains(&rx) || !(0.0..=1.0).contains(&ry) {
                        continue;
                    }
                    let src = sample_bilinear(layer.frame, rx, ry);
                    let sa = (src[3] * opacity).clamp(0.0, 1.0);
                    if sa <= 0.001 {
                        continue;
                    }
                    let dst = out.pixel(x, y).unwrap_or([0, 0, 0, 255]);
                    let dr = f32::from(dst[0]) / 255.0;
                    let dg = f32::from(dst[1]) / 255.0;
                    let db = f32::from(dst[2]) / 255.0;
                    let (br, bg, bb) = match layer.blend_mode {
                        BlendMode::Normal => (src[0], src[1], src[2]),
                        BlendMode::Screen => (
                            1.0 - (1.0 - dr) * (1.0 - src[0]),
                            1.0 - (1.0 - dg) * (1.0 - src[1]),
                            1.0 - (1.0 - db) * (1.0 - src[2]),
                        ),
                        BlendMode::Multiply => (dr * src[0], dg * src[1], db * src[2]),
                        BlendMode::Overlay => (
                            overlay_channel(dr, src[0]),
                            overlay_channel(dg, src[1]),
                            overlay_channel(db, src[2]),
                        ),
                        BlendMode::Add => (
                            (dr + src[0]).min(1.0),
                            (dg + src[1]).min(1.0),
                            (db + src[2]).min(1.0),
                        ),
                    };
                    out.set_pixel(
                        x,
                        y,
                        to_bytes([
                            dr * (1.0 - sa) + br * sa,
                            dg * (1.0 - sa) + bg * sa,
                            db * (1.0 - sa) + bb * sa,
                            1.0,
                        ]),
                    );
                }
            }
        }
        out
    }

    fn combine(
        &mut self,
        _width: u32,
        _height: u32,
        _time: f32,
        from: &Frame,
        to: &Frame,
        pass: &TransitionPass,
    ) -> Option<Frame> {
        crate::transitions::combine_pass(from, to, pass)
    }

    fn deliver_hdr(&mut self, on: bool) {
        self.hdr_enabled = on;
    }
}

/// Hybrid compositor choosing `wgpu` when compiled with `--features wgpu-gpu` and
/// a GPU adapter is present, otherwise delegating seamlessly to `CpuCompositor`.
pub struct HybridCompositor {
    cpu: CpuCompositor,
    #[cfg(feature = "wgpu-gpu")]
    gpu: Option<crate::wgpu_backend::WgpuCompositor>,
}

impl HybridCompositor {
    pub fn new() -> Self {
        Self {
            cpu: CpuCompositor::new(),
            #[cfg(feature = "wgpu-gpu")]
            gpu: crate::wgpu_backend::WgpuCompositor::try_new(),
        }
    }
}

impl Default for HybridCompositor {
    fn default() -> Self {
        Self::new()
    }
}

impl Compositor for HybridCompositor {
    fn render(&mut self, plan: &FramePlan) -> Frame {
        self.cpu.render(plan)
    }

    fn combine(
        &mut self,
        width: u32,
        height: u32,
        time: f32,
        from: &Frame,
        to: &Frame,
        pass: &TransitionPass,
    ) -> Option<Frame> {
        #[cfg(feature = "wgpu-gpu")]
        if let Some(gpu) = self.gpu.as_mut().filter(|g| !g.lost()) {
            if let Some(frame) = gpu.combine(width, height, time, from, to, pass) {
                return Some(frame);
            }
        }
        self.cpu.combine(width, height, time, from, to, pass)
    }

    fn lost(&self) -> bool {
        #[cfg(feature = "wgpu-gpu")]
        if let Some(gpu) = self.gpu.as_ref() {
            return gpu.lost();
        }
        false
    }

    fn backend_name(&self) -> &'static str {
        #[cfg(feature = "wgpu-gpu")]
        if self.gpu.as_ref().is_some_and(|g| !g.lost()) {
            return "rust-wgpu";
        }
        "rust-cpu"
    }
}
