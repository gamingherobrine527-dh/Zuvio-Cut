//! Native Rust implementations of all converted WGSL transition shaders
//! (`all_transitions.txt`) and `transitions.rs` CPU `xfade` fallback shapes.

use std::f32::consts::{FRAC_1_SQRT_2, PI, TAU};

use crate::compositor::TransitionPass;
use crate::frame::{mix_frames, mix_rgba, sample_bilinear, sample_clamped, to_bytes, Frame};

pub fn combine_pass(from: &Frame, to: &Frame, pass: &TransitionPass) -> Option<Frame> {
    if from.width == 0 || from.height == 0 || to.width != from.width || to.height != from.height {
        return None;
    }
    let p = pass.progress.clamp(0.0, 1.0);
    let intensity = pass.intensity.clamp(0.0, 1.0);

    if let Some(shader_id) = pass.shader_id.as_deref().map(str::trim).filter(|s| !s.is_empty()) {
        if let Some(out) = combine_shader(from, to, shader_id, p, intensity, pass.variant_index) {
            return Some(out);
        }
    }
    if let Some(xfade) = pass.xfade.as_deref().map(str::trim).filter(|s| !s.is_empty()) {
        return combine_xfade(from, to, xfade, p, intensity);
    }
    None
}

fn render_uv<F>(from: &Frame, to: &Frame, at: F) -> Frame
where
    F: Fn(f32, f32) -> [f32; 4],
{
    let (w, h) = (from.width, from.height);
    let mut out = Frame::black(w, h);
    let wf = w as f32;
    let hf = h as f32;
    for y in 0..h {
        let v = (y as f32 + 0.5) / hf;
        for x in 0..w {
            let u = (x as f32 + 0.5) / wf;
            out.set_pixel(x, y, to_bytes(at(u, v)));
        }
    }
    let _ = to;
    out
}

#[inline]
fn smoothstep(edge0: f32, edge1: f32, x: f32) -> f32 {
    if edge1 <= edge0 {
        return if x >= edge1 { 1.0 } else { 0.0 };
    }
    let t = ((x - edge0) / (edge1 - edge0)).clamp(0.0, 1.0);
    t * t * (3.0 - 2.0 * t)
}

#[inline]
fn edge(progress: f32, reach: f32, soft: f32) -> f32 {
    progress * (reach + 2.0 * soft) - soft
}

#[inline]
fn fract(v: f32) -> f32 {
    v - v.floor()
}

#[inline]
fn hash_slice(a: f32, b: f32) -> f32 {
    fract((a * 12.9898 + b * 78.233).sin() * 43758.545)
}

#[inline]
fn luma(rgb: [f32; 4]) -> f32 {
    0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]
}

fn direction_vec(variant_index: i32) -> (f32, f32) {
    match variant_index {
        0 => (1.0, 0.0),  // Left
        1 => (-1.0, 0.0), // Right
        2 => (0.0, 1.0),  // Up
        _ => (0.0, -1.0), // Down
    }
}

fn combine_shader(
    from: &Frame,
    to: &Frame,
    shader_id: &str,
    p: f32,
    intensity: f32,
    variant_index: i32,
) -> Option<Frame> {
    let s = smoothstep(0.0, 1.0, p);
    let aspect = from.width as f32 / (from.height as f32).max(1.0);
    let inv_w = 1.0 / (from.width as f32).max(1.0);
    let inv_h = 1.0 / (from.height as f32).max(1.0);

    Some(match shader_id.to_ascii_lowercase().as_str() {
        "dissolve" => mix_frames(from, to, p),

        "fade_black" => {
            let hold = intensity * 0.5;
            render_uv(from, to, |u, v| {
                if p < 0.5 {
                    let c = sample_clamped(from, u, v);
                    let m = smoothstep(0.0, (0.5 - hold * 0.5).max(0.01), p);
                    [c[0] * (1.0 - m), c[1] * (1.0 - m), c[2] * (1.0 - m), c[3]]
                } else {
                    let c = sample_clamped(to, u, v);
                    let m = smoothstep((0.5 + hold * 0.5).min(0.99), 1.0, p);
                    [c[0] * m, c[1] * m, c[2] * m, c[3]]
                }
            })
        }

        "fade_white" => {
            let hold = intensity * 0.5;
            render_uv(from, to, |u, v| {
                if p < 0.5 {
                    let c = sample_clamped(from, u, v);
                    let m = smoothstep(0.0, (0.5 - hold * 0.5).max(0.01), p);
                    mix_rgba(c, [1.0, 1.0, 1.0, c[3]], m)
                } else {
                    let c = sample_clamped(to, u, v);
                    let m = smoothstep((0.5 + hold * 0.5).min(0.99), 1.0, p);
                    mix_rgba([1.0, 1.0, 1.0, c[3]], c, m)
                }
            })
        }

        "blur_dissolve" => {
            let k = 1.0 - (p * 2.0 - 1.0).abs();
            let rad = k * (1.0 + intensity * 10.0);
            render_uv(from, to, |u, v| {
                let mut a_sum = [0f32; 4];
                let mut b_sum = [0f32; 4];
                for oy in -1..=1 {
                    for ox in -1..=1 {
                        let su = (u + ox as f32 * rad * inv_w).clamp(0.0, 1.0);
                        let sv = (v + oy as f32 * rad * inv_h).clamp(0.0, 1.0);
                        let a = sample_clamped(from, su, sv);
                        let b = sample_clamped(to, su, sv);
                        for c in 0..4 {
                            a_sum[c] += a[c];
                            b_sum[c] += b[c];
                        }
                    }
                }
                for c in 0..4 {
                    a_sum[c] /= 9.0;
                    b_sum[c] /= 9.0;
                }
                mix_rgba(a_sum, b_sum, p)
            })
        }

        "soft_mix" => {
            let w = (intensity * 0.6).max(0.02);
            render_uv(from, to, |u, v| {
                let a = sample_clamped(from, u, v);
                let b = sample_clamped(to, u, v);
                let k = 1.0 - luma(a).clamp(0.0, 1.0);
                let m = smoothstep(k, k + w, p * (1.0 + w));
                mix_rgba(a, b, m)
            })
        }

        "zoom" => {
            let zoom_in = variant_index == 0;
            render_uv(from, to, |u, v| {
                let (out_s, in_s) = if zoom_in {
                    (1.0 + s * 1.6, 1.6 - s * 0.6)
                } else {
                    ((1.0 - s * 0.6).max(0.15), 0.4 + s * 0.6)
                };
                let fu = (u - 0.5) / out_s + 0.5;
                let fv = (v - 0.5) / out_s + 0.5;
                let tu = (u - 0.5) / in_s + 0.5;
                let tv = (v - 0.5) / in_s + 0.5;
                mix_rgba(sample_bilinear(from, fu, fv), sample_bilinear(to, tu, tv), s)
            })
        }

        "flash_zoom" => {
            let late = p >= 0.5;
            let z = if !late { 1.0 + p * (0.5 + intensity * 0.9) } else { 1.0 + (1.0 - p) * (0.5 + intensity * 0.9) };
            let flash = (1.0 - (p - 0.5).abs() * 2.0).max(0.0).powi(3) * intensity;
            render_uv(from, to, |u, v| {
                let su = (u - 0.5) / z + 0.5;
                let sv = (v - 0.5) / z + 0.5;
                let pic = if late { sample_bilinear(to, su, sv) } else { sample_bilinear(from, su, sv) };
                mix_rgba(pic, [1.0, 1.0, 1.0, pic[3]], flash)
            })
        }

        "pull_in" => {
            let scale = 0.15 + 0.85 * s;
            let dim = 1.0 - intensity * 0.7 * s;
            render_uv(from, to, |u, v| {
                let qu = (u - 0.5) / scale + 0.5;
                let qv = (v - 0.5) / scale + 0.5;
                if (0.0..=1.0).contains(&qu) && (0.0..=1.0).contains(&qv) {
                    sample_bilinear(to, qu, qv)
                } else {
                    let a = sample_clamped(from, u, v);
                    [a[0] * dim, a[1] * dim, a[2] * dim, a[3]]
                }
            })
        }

        "zoom_blur" => {
            let k = (p * PI).sin().clamp(0.0, 1.0);
            let zoom = 1.0 + k * (0.2 + intensity * 0.45);
            let blur = k * (0.015 + intensity * 0.055);
            render_uv(from, to, |u, v| {
                let du = u - 0.5;
                let dv = v - 0.5;
                let mut sum = [0f32; 4];
                for i in 0..5 {
                    let sc = 1.0 + i as f32 * blur;
                    let su = 0.5 + (du / zoom) * sc;
                    let sv = 0.5 + (dv / zoom) * sc;
                    let mixed = mix_rgba(sample_bilinear(from, su, sv), sample_bilinear(to, su, sv), p);
                    for c in 0..4 {
                        sum[c] += mixed[c];
                    }
                }
                [sum[0] / 5.0, sum[1] / 5.0, sum[2] / 5.0, sum[3] / 5.0]
            })
        }

        "push" => {
            let (dx, dy) = direction_vec(variant_index);
            render_uv(from, to, |u, v| {
                let tu = u - dx * (1.0 - s);
                let tv = v - dy * (1.0 - s);
                if (0.0..=1.0).contains(&tu) && (0.0..=1.0).contains(&tv) {
                    sample_clamped(to, tu, tv)
                } else {
                    sample_clamped(from, u + dx * s, v + dy * s)
                }
            })
        }

        "slide" => {
            let (dx, dy) = direction_vec(variant_index);
            render_uv(from, to, |u, v| {
                let tu = u - dx * (1.0 - s);
                let tv = v - dy * (1.0 - s);
                if (0.0..=1.0).contains(&tu) && (0.0..=1.0).contains(&tv) {
                    sample_clamped(to, tu, tv)
                } else {
                    sample_clamped(from, u, v)
                }
            })
        }

        "whip_pan" => {
            let dir = if variant_index == 1 { -1.0 } else { 1.0 };
            let spread = (0.02 + intensity * 0.095) * (p * PI).sin();
            render_uv(from, to, |u, v| {
                let mut sum = [0f32; 4];
                for i in 0..7 {
                    let off = (i as f32 / 6.0 - 0.5) * spread;
                    let x = if dir > 0.0 { u + s + off } else { (1.0 - u) + s + off };
                    let sample = if x < 1.0 {
                        let fu = if dir > 0.0 { x } else { 1.0 - x };
                        sample_clamped(from, fu.clamp(0.0, 1.0), v)
                    } else {
                        let tu = if dir > 0.0 { x - 1.0 } else { 1.0 - (x - 1.0) };
                        sample_clamped(to, tu.clamp(0.0, 1.0), v)
                    };
                    for c in 0..4 {
                        sum[c] += sample[c];
                    }
                }
                [sum[0] / 7.0, sum[1] / 7.0, sum[2] / 7.0, sum[3] / 7.0]
            })
        }

        "split" => {
            let shift = s * 0.5;
            render_uv(from, to, |u, v| {
                let top = v < 0.5;
                let sy = if top { v + shift } else { v - shift };
                let covered = if top { sy < 0.5 } else { sy >= 0.5 };
                if covered {
                    sample_clamped(from, u, sy.clamp(0.0, 1.0))
                } else {
                    let gap = (v - 0.5).abs() / shift.max(1e-4);
                    let shade = 1.0 - intensity * 0.7 * (1.0 - gap.clamp(0.0, 1.0)) * (1.0 - s);
                    let b = sample_clamped(to, u, v);
                    [b[0] * shade, b[1] * shade, b[2] * shade, b[3]]
                }
            })
        }

        "squeeze" => {
            let w_frac = 1.0 - s;
            let shade = 1.0 - intensity * 0.6 * w_frac;
            render_uv(from, to, |u, v| {
                let dx = u - 0.5;
                if dx.abs() < w_frac * 0.5 {
                    sample_clamped(from, 0.5 + dx / w_frac.max(1e-4), v)
                } else {
                    let b = sample_clamped(to, u, v);
                    [b[0] * shade, b[1] * shade, b[2] * shade, b[3]]
                }
            })
        }

        "rgb_split" => {
            let k = (1.0 - (p * 2.0 - 1.0).abs()) * (0.006 + intensity * 0.042);
            render_uv(from, to, |u, v| {
                let a = [
                    sample_clamped(from, u + k, v)[0],
                    sample_clamped(from, u, v)[1],
                    sample_clamped(from, u - k, v)[2],
                    sample_clamped(from, u, v)[3],
                ];
                let b = [
                    sample_clamped(to, u - k, v)[0],
                    sample_clamped(to, u, v)[1],
                    sample_clamped(to, u + k, v)[2],
                    sample_clamped(to, u, v)[3],
                ];
                mix_rgba(a, b, s)
            })
        }

        "glitch" => {
            let k = (1.0 - (p * 2.0 - 1.0).abs()) * intensity;
            let tick = (p * 40.0).floor();
            render_uv(from, to, |u, v| {
                let slice = (v * 24.0).floor();
                let jitter = (hash_slice(slice, tick) - 0.5) * k * 0.14;
                let ux = (u + jitter).clamp(0.0, 1.0);
                let a = [
                    sample_clamped(from, (ux + k * 0.012).clamp(0.0, 1.0), v)[0],
                    sample_clamped(from, ux, v)[1],
                    sample_clamped(from, (ux - k * 0.012).clamp(0.0, 1.0), v)[2],
                    sample_clamped(from, ux, v)[3],
                ];
                let b = sample_clamped(to, (u - jitter).clamp(0.0, 1.0), v);
                mix_rgba(a, b, s)
            })
        }

        "glitch_warp" => {
            let k = (p * PI).sin() * intensity;
            let tick = (p * 15.0).floor();
            render_uv(from, to, |u, v| {
                let slice = (v * 20.0).floor();
                let disp = (hash_slice(slice, tick) - 0.5) * k * 0.085;
                let r = mix_rgba(sample_clamped(from, u + disp * 1.5, v), sample_clamped(to, u + disp * 1.5, v), p)[0];
                let g = mix_rgba(sample_clamped(from, u + disp, v), sample_clamped(to, u + disp, v), p)[1];
                let b = mix_rgba(sample_clamped(from, u - disp, v), sample_clamped(to, u - disp, v), p)[2];
                let a = mix_rgba(sample_clamped(from, u, v), sample_clamped(to, u, v), p)[3];
                [r, g, b, a]
            })
        }

        "linear_wipe" => {
            let soft = (intensity * 0.30).max(0.004);
            let at = edge(s, 1.0, soft);
            render_uv(from, to, |u, v| {
                let coord = match variant_index {
                    1 => 1.0 - u,
                    2 => v,
                    3 => 1.0 - v,
                    _ => u,
                };
                let m = smoothstep(at - soft, at + soft, coord);
                mix_rgba(sample_clamped(to, u, v), sample_clamped(from, u, v), m)
            })
        }

        "clock_wipe" => render_uv(from, to, |u, v| {
            if s >= 1.0 {
                return sample_clamped(to, u, v);
            }
            let cx = (u - 0.5) * aspect;
            let cy = v - 0.5;
            let mut angle = cx.atan2(-cy);
            if angle < 0.0 {
                angle += TAU;
            }
            if angle < s * TAU {
                sample_clamped(to, u, v)
            } else {
                sample_clamped(from, u, v)
            }
        }),

        "blinds" => {
            let slats = (4.0 + (intensity * 16.0).round()).clamp(4.0, 20.0);
            let soft = 0.03;
            let at = edge(s, 1.0, soft);
            render_uv(from, to, |u, v| {
                let slat = fract(v * slats);
                let m = smoothstep(at - soft, at + soft, slat);
                mix_rgba(sample_clamped(to, u, v), sample_clamped(from, u, v), m)
            })
        }

        "doors" => {
            let d = s * 0.5;
            render_uv(from, to, |u, v| {
                let left = u < 0.5;
                let src = if left { u + d } else { u - d };
                if (left && src < 0.5) || (!left && src > 0.5) {
                    sample_clamped(from, src, v)
                } else {
                    let edge_dist = (0.5 + d - u).min(u - (0.5 - d)).max(0.0);
                    let shade = 1.0 - intensity * 0.5 * (-edge_dist * 20.0).exp();
                    let c = sample_clamped(to, u, v);
                    [c[0] * shade, c[1] * shade, c[2] * shade, c[3]]
                }
            })
        }

        "shape_wipe" | "diamond" | "box_wipe" => {
            let shape = if shader_id == "diamond" {
                3
            } else if shader_id == "box_wipe" {
                4
            } else {
                variant_index
            };
            let soft = (intensity * 0.14).max(0.02);
            let reach = (aspect * aspect + 1.0).sqrt();
            render_uv(from, to, |u, v| {
                let qx = (u - 0.5) * aspect;
                let qy = 0.5 - v;
                let d = match shape {
                    1 => {
                        // Heart
                        let sz = (s * 3.4).max(1e-4);
                        let hx = qx / sz * 1.3;
                        let hy = (0.55 - v) / sz * 1.3;
                        let r = hx * hx + hy * hy - 1.0;
                        let f = r * r * r - hx * hx * hy * hy * hy;
                        let m = smoothstep(-soft * 2.0, soft * 2.0, f);
                        return mix_rgba(sample_clamped(to, u, v), sample_clamped(from, u, v), m);
                    }
                    2 => {
                        // 5-point Star
                        let sz = (s * 3.0).max(1e-4);
                        let a = qy.atan2(qx) + s * 0.6;
                        let lobe = fract(a / (TAU / 5.0));
                        let edge_r = sz * (0.45 + 0.55 * (1.0 - (lobe * 2.0 - 1.0).abs()));
                        let m = smoothstep(-soft, soft, (qx * qx + qy * qy).sqrt() - edge_r);
                        return mix_rgba(sample_clamped(to, u, v), sample_clamped(from, u, v), m);
                    }
                    3 => qx.abs() + (v - 0.5).abs() - s * (0.5 * aspect + 0.6),
                    4 => (u - 0.5).abs().max((v - 0.5).abs()) * 2.0 - edge(s, 1.05, soft),
                    _ => {
                        // Circle
                        let dist = (qx * qx + qy * qy).sqrt() / (0.5 * reach);
                        dist - edge(s, 1.15, soft)
                    }
                };
                let m = smoothstep(-soft, soft, d);
                mix_rgba(sample_clamped(to, u, v), sample_clamped(from, u, v), m)
            })
        }

        "cube" => render_uv(from, to, |u, v| {
            let gap = [0.03, 0.03, 0.03, 1.0];
            if s < 0.5 {
                let t = s * 2.0;
                let squeeze = (t * PI * 0.5).cos().max(0.001);
                let cx = (u - 0.5) / squeeze + 0.5;
                if !(0.0..=1.0).contains(&cx) {
                    return gap;
                }
                let c = sample_clamped(from, cx, v);
                let shade = (1.0 - 0.65 * t).powf(2.4);
                [c[0] * shade, c[1] * shade, c[2] * shade, c[3]]
            } else {
                let t = (s - 0.5) * 2.0;
                let squeeze = (t * PI * 0.5).sin().max(0.001);
                let cx = (u - 0.5) / squeeze + 0.5;
                if !(0.0..=1.0).contains(&cx) {
                    return gap;
                }
                let c = sample_clamped(to, cx, v);
                let shade = (0.35 + 0.65 * t).powf(2.4);
                [c[0] * shade, c[1] * shade, c[2] * shade, c[3]]
            }
        }),

        "spin" => {
            let turns = 0.5 + intensity * 1.5;
            let full = turns * TAU;
            let ang = s * full;
            render_uv(from, to, |u, v| {
                let spin_pt = |angle: f32, sc: f32| -> (f32, f32) {
                    let cx = (u - 0.5) * aspect;
                    let cy = v - 0.5;
                    let (sa, ca) = angle.sin_cos();
                    let rx = (cx * ca - cy * sa) / sc.max(0.001);
                    let ry = (cx * sa + cy * ca) / sc.max(0.001);
                    (rx / aspect + 0.5, ry + 0.5)
                };
                let (au, av) = spin_pt(ang, (1.0 - s * 0.9).max(0.05));
                let (bu, bv) = spin_pt(ang - full, (0.1 + s * 0.9).max(0.05));
                let a = if (0.0..=1.0).contains(&au) && (0.0..=1.0).contains(&av) {
                    sample_bilinear(from, au, av)
                } else {
                    [0.0, 0.0, 0.0, 1.0]
                };
                let b = if (0.0..=1.0).contains(&bu) && (0.0..=1.0).contains(&bv) {
                    sample_bilinear(to, bu, bv)
                } else {
                    [0.0, 0.0, 0.0, 1.0]
                };
                mix_rgba(a, b, s)
            })
        }

        "roll" => {
            let late = s >= 0.5;
            let a = (if late { s - 1.0 } else { s }) * PI * (0.5 + intensity);
            let zoom = 1.0 + 0.8 * (PI * s).sin();
            let (sa, ca) = (-a).sin_cos();
            render_uv(from, to, |u, v| {
                let cx = (u - 0.5) * aspect;
                let cy = v - 0.5;
                let qu = (cx * ca - cy * sa) / (zoom * aspect) + 0.5;
                let qv = (cx * sa + cy * ca) / zoom + 0.5;
                if late {
                    sample_bilinear(to, qu, qv)
                } else {
                    sample_bilinear(from, qu, qv)
                }
            })
        }

        "swirl" => {
            let k = (s * PI).sin() * (0.4 + intensity * 3.8);
            render_uv(from, to, |u, v| {
                let swirl_pt = |amt: f32| -> (f32, f32) {
                    let cx = (u - 0.5) * aspect;
                    let cy = v - 0.5;
                    let d = (cx * cx + cy * cy).sqrt();
                    let a = amt * (1.0 - smoothstep(0.0, 0.7, d));
                    let (sa, ca) = a.sin_cos();
                    ((cx * ca - cy * sa) / aspect + 0.5, (cx * sa + cy * ca) + 0.5)
                };
                let (au, av) = swirl_pt(k);
                let (bu, bv) = swirl_pt(-k);
                mix_rgba(sample_bilinear(from, au, av), sample_bilinear(to, bu, bv), s)
            })
        }

        "ripple" => {
            let swell = 4.0 * p * (1.0 - p);
            let amp = intensity * 0.02 * swell;
            let mix_t = smoothstep(0.3, 0.7, p);
            render_uv(from, to, |u, v| {
                let dx = (u - 0.5) * aspect;
                let dy = v - 0.5;
                let r = (dx * dx + dy * dy).sqrt();
                let bend = (r * 40.0 - p * 25.0).sin() * amp;
                let (ax, ay) = if r > 1e-4 { (dx / r, dy / r) } else { (0.0, 0.0) };
                let su = (u + ax / aspect * bend).clamp(0.0, 1.0);
                let sv = (v + ay * bend).clamp(0.0, 1.0);
                mix_rgba(sample_bilinear(from, su, sv), sample_bilinear(to, su, sv), mix_t)
            })
        }

        "wave" => {
            let bump = (PI * p).sin();
            let amp = intensity * 0.06 * bump;
            let mix_t = smoothstep(0.3, 0.7, p);
            render_uv(from, to, |u, v| {
                let su = (u + (v * 24.0 + p * 12.0).sin() * amp).clamp(0.0, 1.0);
                mix_rgba(sample_bilinear(from, su, v), sample_bilinear(to, su, v), mix_t)
            })
        }

        "pixelize" => combine_xfade(from, to, "pixelize", p, intensity)?,

        "camera_shake" => {
            let swell = 4.0 * p * (1.0 - p);
            let jx = (p * 41.0).sin() * 0.04 * intensity * swell;
            let jy = (p * 33.0).cos() * 0.04 * intensity * swell;
            let mix_t = smoothstep(0.35, 0.65, p);
            render_uv(from, to, |u, v| {
                let mut f_sum = [0f32; 4];
                let mut t_sum = [0f32; 4];
                for i in 0..5 {
                    let f = i as f32 / 4.0 - 0.5;
                    let su = (u + jx * f).clamp(0.0, 1.0);
                    let sv = (v + jy * f).clamp(0.0, 1.0);
                    let a = sample_clamped(from, su, sv);
                    let b = sample_clamped(to, su, sv);
                    for c in 0..4 {
                        f_sum[c] += a[c];
                        t_sum[c] += b[c];
                    }
                }
                for c in 0..4 {
                    f_sum[c] /= 5.0;
                    t_sum[c] /= 5.0;
                }
                mix_rgba(f_sum, t_sum, mix_t)
            })
        }

        "light_leak" => render_uv(from, to, |u, v| {
            let base = mix_rgba(sample_clamped(from, u, v), sample_clamped(to, u, v), s);
            let sweep = u + v * 0.3 - (s * 2.2 - 0.6);
            let core = (-sweep * sweep * 22.0).exp() * 1.4;
            let halo = (-sweep * sweep * 6.0).exp() * 0.6;
            let lr = (1.0 * core * 1.3 + 1.0 * halo) * intensity;
            let lg = (0.95 * core * 1.3 + 0.8 * halo) * intensity;
            let lb = (0.85 * core * 1.3 + 0.5 * halo) * intensity;
            [
                (base[0] + lr).min(base[0].max(1.0)),
                (base[1] + lg).min(base[1].max(1.0)),
                (base[2] + lb).min(base[2].max(1.0)),
                base[3],
            ]
        }),

        "light_leak_flash" => render_uv(from, to, |u, v| {
            let base = mix_rgba(sample_clamped(from, u, v), sample_clamped(to, u, v), p);
            let flash_curve = 1.0 - (p * 2.0 - 1.0).abs();
            let leak_pos = u * 0.7 + v * 0.3;
            let leak = (-(leak_pos - p).powi(2) * 12.0).exp();
            let burn = (flash_curve * 0.8 + leak * 0.5) * intensity;
            [
                (base[0] + 1.0 * burn).min(base[0].max(1.0)),
                (base[1] + 0.85 * burn).min(base[1].max(1.0)),
                (base[2] + 0.6 * burn).min(base[2].max(1.0)),
                base[3],
            ]
        }),

        "film_burn" => render_uv(from, to, |u, v| {
            let base = mix_rgba(sample_clamped(from, u, v), sample_clamped(to, u, v), p);
            let burn = smoothstep(0.0, 0.5, p) * (1.0 - smoothstep(0.5, 1.0, p)) * 4.0 * intensity;
            [
                (base[0] + 1.0 * burn).min(base[0].max(1.0)),
                (base[1] + 0.85 * burn).min(base[1].max(1.0)),
                (base[2] + 0.6 * burn).min(base[2].max(1.0)),
                base[3],
            ]
        }),

        _ => return None,
    })
}

/// CPU implementation of every standard FFmpeg `xfade` shape matching `transitions.rs`.
pub fn combine_xfade(from: &Frame, to: &Frame, xfade: &str, p: f32, intensity: f32) -> Option<Frame> {
    if from.width == 0 || from.height == 0 || to.width != from.width || to.height != from.height {
        return None;
    }
    let p = p.clamp(0.0, 1.0);
    let s = smoothstep(0.0, 1.0, p);
    let (w, h) = (from.width, from.height);

    Some(match xfade {
        "fade" | "dissolve" | "fadegrays" | "fadefast" | "fadeslow" | "distance" | "hblur" => {
            mix_frames(from, to, p)
        }
        "fadeblack" => {
            let black = Frame::black(w, h);
            let base = if p < 0.5 { from } else { to };
            let dark = if p < 0.5 { 2.0 * p } else { 2.0 - 2.0 * p };
            mix_frames(base, &black, dark)
        }
        "fadewhite" => {
            let mut out = mix_frames(from, to, p);
            let flash = (1.0 - (2.0 * p - 1.0).abs()) * 0.6;
            let warm = [1.0f32, 0.85, 0.6];
            for px in out.pixels.chunks_exact_mut(4) {
                for (ch, tint) in px.iter_mut().take(3).zip(warm) {
                    let lit = f32::from(*ch) / 255.0 + tint * flash;
                    *ch = (lit.clamp(0.0, 1.0) * 255.0).round() as u8;
                }
            }
            out
        }
        "radial" => render_uv(from, to, |u, v| {
            let (cx, cy) = (u - 0.5, v - 0.5);
            let mut angle = cx.atan2(-cy);
            if angle < 0.0 {
                angle += TAU;
            }
            if angle < s * TAU {
                sample_clamped(to, u, v)
            } else {
                sample_clamped(from, u, v)
            }
        }),
        "circleopen" | "circleclose" | "circlecrop" => {
            let closing = xfade != "circleopen";
            render_uv(from, to, |u, v| {
                let d = ((u - 0.5).powi(2) + (v - 0.5).powi(2)).sqrt() / FRAC_1_SQRT_2;
                let radius = edge(if closing { 1.0 - s } else { s }, 1.15, 0.05);
                let m = smoothstep(radius - 0.05, radius + 0.05, d);
                if closing {
                    mix_rgba(sample_clamped(from, u, v), sample_clamped(to, u, v), m)
                } else {
                    mix_rgba(sample_clamped(to, u, v), sample_clamped(from, u, v), m)
                }
            })
        }
        "rectcrop" => render_uv(from, to, |u, v| {
            let d = (u - 0.5).abs().max((v - 0.5).abs()) * 2.0;
            let radius = edge(1.0 - s, 1.05, 0.03);
            let m = smoothstep(radius - 0.03, radius + 0.03, d);
            mix_rgba(sample_clamped(from, u, v), sample_clamped(to, u, v), m)
        }),
        "wipeleft" | "wiperight" | "wipeup" | "wipedown" | "wipetl" | "diagtl" | "wipetr"
        | "diagtr" | "wipebl" | "diagbl" | "wipebr" | "diagbr" | "smoothleft" | "smoothright"
        | "smoothup" | "smoothdown" => {
            let soft = if xfade.starts_with("smooth") { 0.15 } else { 0.004 };
            let at = edge(s, 1.0, soft);
            render_uv(from, to, |u, v| {
                let coord = match xfade {
                    "wipeleft" | "smoothleft" => 1.0 - u,
                    "wiperight" | "smoothright" => u,
                    "wipeup" | "smoothup" => 1.0 - v,
                    "wipedown" | "smoothdown" => v,
                    "wipetl" | "diagtl" => (u + v) * 0.5,
                    "wipetr" | "diagtr" => (1.0 - u + v) * 0.5,
                    "wipebl" | "diagbl" => (u + 1.0 - v) * 0.5,
                    _ => (2.0 - u - v) * 0.5,
                };
                let m = smoothstep(at - soft, at + soft, coord);
                mix_rgba(sample_clamped(to, u, v), sample_clamped(from, u, v), m)
            })
        }
        "horzopen" | "horzclose" | "vertopen" | "vertclose" => {
            let closing = xfade.ends_with("close");
            let axis_x = xfade.starts_with("vert");
            let at = edge(if closing { 1.0 - s } else { s }, 1.0, 0.02);
            render_uv(from, to, |u, v| {
                let d = if axis_x { (u - 0.5).abs() * 2.0 } else { (v - 0.5).abs() * 2.0 };
                let m = smoothstep(at - 0.02, at + 0.02, d);
                if closing {
                    mix_rgba(sample_clamped(from, u, v), sample_clamped(to, u, v), m)
                } else {
                    mix_rgba(sample_clamped(to, u, v), sample_clamped(from, u, v), m)
                }
            })
        }
        "slideleft" | "slideright" | "slideup" | "slidedown" | "coverleft" | "coverright"
        | "coverup" | "coverdown" | "revealleft" | "revealright" | "revealup" | "revealdown" => {
            let (dx, dy) = match xfade {
                s if s.ends_with("left") => (-1.0, 0.0),
                s if s.ends_with("right") => (1.0, 0.0),
                s if s.ends_with("up") => (0.0, -1.0),
                _ => (0.0, 1.0),
            };
            let mode = if xfade.starts_with("slide") {
                0
            } else if xfade.starts_with("cover") {
                1
            } else {
                2
            };
            render_uv(from, to, |u, v| {
                let (tu, tv) = (u + dx * (1.0 - s), v + dy * (1.0 - s));
                let (fu, fv) = (u - dx * s, v - dy * s);
                let arrived = (0.0..=1.0).contains(&tu) && (0.0..=1.0).contains(&tv);
                match mode {
                    0 => {
                        if arrived {
                            sample_clamped(to, tu, tv)
                        } else {
                            sample_clamped(from, fu, fv)
                        }
                    }
                    1 => {
                        if arrived {
                            sample_clamped(to, tu, tv)
                        } else {
                            sample_clamped(from, u, v)
                        }
                    }
                    _ => {
                        if (0.0..=1.0).contains(&fu) && (0.0..=1.0).contains(&fv) {
                            sample_clamped(from, fu, fv)
                        } else {
                            sample_clamped(to, u, v)
                        }
                    }
                }
            })
        }
        "zoomin" => render_uv(from, to, |u, v| {
            let (fu, fv) = ((u - 0.5) / (1.0 + s * 1.6) + 0.5, (v - 0.5) / (1.0 + s * 1.6) + 0.5);
            let (tu, tv) = ((u - 0.5) / (1.6 - s * 0.6) + 0.5, (v - 0.5) / (1.6 - s * 0.6) + 0.5);
            mix_rgba(sample_clamped(from, fu, fv), sample_clamped(to, tu, tv), s)
        }),
        "pixelize" => {
            let k = (p * PI).sin();
            let factor = 0.02 + intensity.max(0.45) * 0.05;
            let block = (1.0 + k * factor * (w.min(h) as f32)).floor().max(1.0) as u32;
            render_uv(from, to, |u, v| {
                let x = ((u * w as f32) as u32 / block * block) as f32 + 0.5;
                let y = ((v * h as f32) as u32 / block * block) as f32 + 0.5;
                let (bu, bv) = (x / w as f32, y / h as f32);
                mix_rgba(sample_clamped(from, bu, bv), sample_clamped(to, bu, bv), p)
            })
        }
        _ => return None,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    const RED: [u8; 4] = [255, 0, 0, 255];
    const BLUE: [u8; 4] = [0, 0, 255, 255];

    fn solid(rgba: [u8; 4]) -> Frame {
        let mut f = Frame::black(16, 16);
        f.fill(rgba);
        f
    }

    #[test]
    fn all_xfade_shapes_start_from_and_end_at_to() {
        let shapes = [
            "fade", "fadeblack", "fadewhite", "radial", "circleopen", "circleclose", "rectcrop",
            "wipeleft", "wiperight", "wipeup", "wipedown", "wipetl", "diagbr", "smoothleft",
            "horzopen", "horzclose", "vertopen", "vertclose", "slideleft", "slideright",
            "slideup", "slidedown", "coverleft", "revealright", "zoomin", "pixelize",
        ];
        let a = solid(RED);
        let b = solid(BLUE);
        for name in shapes {
            let start = combine_xfade(&a, &b, name, 0.0, 0.5).expect(name);
            let end = combine_xfade(&a, &b, name, 1.0, 0.5).expect(name);
            assert_eq!(start.pixel(4, 4), Some(RED), "{name} at 0");
            assert_eq!(end.pixel(4, 4), Some(BLUE), "{name} at 1");
        }
    }

    #[test]
    fn all_shader_ids_execute_cleanly() {
        let ids = [
            "dissolve", "fade_black", "fade_white", "blur_dissolve", "soft_mix", "zoom",
            "flash_zoom", "pull_in", "zoom_blur", "push", "slide", "whip_pan", "split",
            "squeeze", "rgb_split", "glitch", "glitch_warp", "linear_wipe", "clock_wipe",
            "blinds", "doors", "shape_wipe", "diamond", "box_wipe", "cube", "spin", "roll",
            "swirl", "ripple", "wave", "pixelize", "camera_shake", "light_leak",
            "light_leak_flash", "film_burn",
        ];
        let a = solid(RED);
        let b = solid(BLUE);
        for id in ids {
            let pass0 = TransitionPass {
                shader_id: Some(id.to_string()),
                xfade: None,
                progress: 0.0,
                intensity: 0.7,
                variant_index: 0,
            };
            let pass_mid = TransitionPass {
                progress: 0.5,
                ..pass0.clone()
            };
            let pass1 = TransitionPass {
                progress: 1.0,
                ..pass0.clone()
            };
            assert!(combine_pass(&a, &b, &pass0).is_some(), "{id} at 0");
            assert!(combine_pass(&a, &b, &pass_mid).is_some(), "{id} at 0.5");
            assert!(combine_pass(&a, &b, &pass1).is_some(), "{id} at 1");
        }
    }
}
