//! RGBA8 pixel frame buffer, edge-clamped samplers, and Android ARGB<->RGBA conversion.

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Frame {
    pub width: u32,
    pub height: u32,
    /// Tightly packed RGBA8 (`[r, g, b, a]` per pixel, row-major).
    pub pixels: Vec<u8>,
}

impl Frame {
    pub fn black(width: u32, height: u32) -> Self {
        let len = (width as usize) * (height as usize) * 4;
        let mut pixels = vec![0u8; len];
        for px in pixels.chunks_exact_mut(4) {
            px[3] = 255;
        }
        Self {
            width,
            height,
            pixels,
        }
    }

    pub fn from_rgba(width: u32, height: u32, pixels: Vec<u8>) -> Option<Self> {
        let expected = (width as usize).checked_mul(height as usize)?.checked_mul(4)?;
        if pixels.len() != expected {
            return None;
        }
        Some(Self {
            width,
            height,
            pixels,
        })
    }

    /// Converts Android `Bitmap.getPixels` ARGB_8888 `i32` array into a Rust RGBA8 `Frame`.
    pub fn from_android_argb(width: u32, height: u32, argb: &[i32]) -> Option<Self> {
        let count = (width as usize).checked_mul(height as usize)?;
        if argb.len() != count {
            return None;
        }
        let mut pixels = Vec::with_capacity(count * 4);
        for &c in argb {
            let u = c as u32;
            pixels.push(((u >> 16) & 0xFF) as u8); // R
            pixels.push(((u >> 8) & 0xFF) as u8);  // G
            pixels.push((u & 0xFF) as u8);         // B
            pixels.push(((u >> 24) & 0xFF) as u8); // A
        }
        Some(Self {
            width,
            height,
            pixels,
        })
    }

    /// Writes this RGBA8 `Frame` into an Android `Bitmap.setPixels` ARGB_8888 `i32` slice.
    pub fn write_android_argb(&self, out_argb: &mut [i32]) -> bool {
        let count = (self.width as usize) * (self.height as usize);
        if out_argb.len() != count || self.pixels.len() != count * 4 {
            return false;
        }
        for (dst, px) in out_argb.iter_mut().zip(self.pixels.chunks_exact(4)) {
            let r = px[0] as u32;
            let g = px[1] as u32;
            let b = px[2] as u32;
            let a = px[3] as u32;
            *dst = ((a << 24) | (r << 16) | (g << 8) | b) as i32;
        }
        true
    }

    #[inline]
    pub fn fill(&mut self, rgba: [u8; 4]) {
        for px in self.pixels.chunks_exact_mut(4) {
            px.copy_from_slice(&rgba);
        }
    }

    #[inline]
    pub fn pixel(&self, x: u32, y: u32) -> Option<[u8; 4]> {
        if x >= self.width || y >= self.height {
            return None;
        }
        let idx = ((y as usize) * (self.width as usize) + (x as usize)) * 4;
        Some([
            self.pixels[idx],
            self.pixels[idx + 1],
            self.pixels[idx + 2],
            self.pixels[idx + 3],
        ])
    }

    #[inline]
    pub fn set_pixel(&mut self, x: u32, y: u32, rgba: [u8; 4]) {
        if x < self.width && y < self.height {
            let idx = ((y as usize) * (self.width as usize) + (x as usize)) * 4;
            self.pixels[idx..idx + 4].copy_from_slice(&rgba);
        }
    }
}

/// Nearest clamped sampling at normalized `(u, v)` in `0.0..=1.0`.
#[inline]
pub fn sample_clamped(frame: &Frame, u: f32, v: f32) -> [f32; 4] {
    if frame.width == 0 || frame.height == 0 {
        return [0.0, 0.0, 0.0, 1.0];
    }
    let x = ((u * frame.width as f32).floor().max(0.0) as u32).min(frame.width - 1);
    let y = ((v * frame.height as f32).floor().max(0.0) as u32).min(frame.height - 1);
    let [r, g, b, a] = frame.pixel(x, y).unwrap_or([0, 0, 0, 255]);
    [
        f32::from(r) / 255.0,
        f32::from(g) / 255.0,
        f32::from(b) / 255.0,
        f32::from(a) / 255.0,
    ]
}

/// Bilinear clamped sampling for smooth geometric warps (swirl, ripple, wave, spin).
#[inline]
pub fn sample_bilinear(frame: &Frame, u: f32, v: f32) -> [f32; 4] {
    if frame.width == 0 || frame.height == 0 {
        return [0.0, 0.0, 0.0, 1.0];
    }
    let fx = (u.clamp(0.0, 1.0) * (frame.width as f32 - 1.0)).max(0.0);
    let fy = (v.clamp(0.0, 1.0) * (frame.height as f32 - 1.0)).max(0.0);
    let x0 = (fx.floor() as u32).min(frame.width - 1);
    let y0 = (fy.floor() as u32).min(frame.height - 1);
    let x1 = (x0 + 1).min(frame.width - 1);
    let y1 = (y0 + 1).min(frame.height - 1);
    let tx = fx - x0 as f32;
    let ty = fy - y0 as f32;

    let p00 = frame.pixel(x0, y0).unwrap_or([0, 0, 0, 255]);
    let p10 = frame.pixel(x1, y0).unwrap_or([0, 0, 0, 255]);
    let p01 = frame.pixel(x0, y1).unwrap_or([0, 0, 0, 255]);
    let p11 = frame.pixel(x1, y1).unwrap_or([0, 0, 0, 255]);

    let mut out = [0f32; 4];
    for c in 0..4 {
        let top = f32::from(p00[c]) * (1.0 - tx) + f32::from(p10[c]) * tx;
        let bot = f32::from(p01[c]) * (1.0 - tx) + f32::from(p11[c]) * tx;
        out[c] = (top * (1.0 - ty) + bot * ty) / 255.0;
    }
    out
}

#[inline]
pub fn mix_rgba(a: [f32; 4], b: [f32; 4], t: f32) -> [f32; 4] {
    let t = t.clamp(0.0, 1.0);
    [
        a[0] + (b[0] - a[0]) * t,
        a[1] + (b[1] - a[1]) * t,
        a[2] + (b[2] - a[2]) * t,
        a[3] + (b[3] - a[3]) * t,
    ]
}

#[inline]
pub fn to_bytes(rgba: [f32; 4]) -> [u8; 4] {
    [
        (rgba[0].clamp(0.0, 1.0) * 255.0).round() as u8,
        (rgba[1].clamp(0.0, 1.0) * 255.0).round() as u8,
        (rgba[2].clamp(0.0, 1.0) * 255.0).round() as u8,
        (rgba[3].clamp(0.0, 1.0) * 255.0).round() as u8,
    ]
}

pub fn mix_frames(from: &Frame, to: &Frame, t: f32) -> Frame {
    let t = t.clamp(0.0, 1.0);
    let mut out = Frame::black(from.width, from.height);
    for ((dst, a), b) in out
        .pixels
        .chunks_exact_mut(4)
        .zip(from.pixels.chunks_exact(4))
        .zip(to.pixels.chunks_exact(4))
    {
        for c in 0..4 {
            let av = f32::from(a[c]);
            let bv = f32::from(b[c]);
            dst[c] = (av + (bv - av) * t).clamp(0.0, 255.0).round() as u8;
        }
    }
    out
}
