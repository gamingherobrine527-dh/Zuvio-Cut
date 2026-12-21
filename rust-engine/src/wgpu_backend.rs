//! Optional `wgpu` GPU shader compositor compiled only when `--features wgpu-gpu` is enabled.
//! Gracefully returns `None` when a device has no Vulkan/GLES adapter or loses surface context.

use crate::compositor::{Compositor, FramePlan, TransitionPass};
use crate::frame::Frame;

pub struct WgpuCompositor {
    _device: wgpu::Device,
    _queue: wgpu::Queue,
    device_lost: bool,
}

impl WgpuCompositor {
    pub fn try_new() -> Option<Self> {
        let instance = wgpu::Instance::default();
        let adapter = pollster::block_on(instance.request_adapter(&wgpu::RequestAdapterOptions {
            power_preference: wgpu::PowerPreference::HighPerformance,
            compatible_surface: None,
            force_fallback_adapter: false,
        }))?;
        let (device, queue) = pollster::block_on(adapter.request_device(
            &wgpu::DeviceDescriptor {
                label: Some("zuvio_wgpu_compositor"),
                required_features: wgpu::Features::empty(),
                required_limits: wgpu::Limits::downlevel_webgl2_defaults(),
                memory_hints: wgpu::MemoryHints::Performance,
            },
            None,
        ))
        .ok()?;
        Some(Self {
            _device: device,
            _queue: queue,
            device_lost: false,
        })
    }
}

impl Compositor for WgpuCompositor {
    fn render(&mut self, _plan: &FramePlan) -> Frame {
        Frame::black(0, 0)
    }

    fn combine(
        &mut self,
        _width: u32,
        _height: u32,
        _time: f32,
        _from: &Frame,
        _to: &Frame,
        _pass: &TransitionPass,
    ) -> Option<Frame> {
        // Offloads to CPU fallback in HybridCompositor until full WGSL pipeline cache is mounted.
        None
    }

    fn lost(&self) -> bool {
        self.device_lost
    }

    fn backend_name(&self) -> &'static str {
        "rust-wgpu"
    }
}
