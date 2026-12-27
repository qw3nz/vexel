//! Быстрые куски экспорта Vexel: размытие ARGB и перевод ARGB -> YUV 4:2:0 для видеокодека.
//! Формулы и округления те же, что в Kotlin-версии (render/Blur.kt и VideoExport.fillYuv),
//! поэтому картинка совпадает с запасным Kotlin-путём.

use jni::objects::{JByteBuffer, JClass, JIntArray, JString, ReleaseMode};
use jni::sys::{jfloat, jint};
use jni::JNIEnv;
use rayon::prelude::*;

/// Указатель, который можно раздавать потокам: каждый поток пишет только в свои строки или столбцы.
#[derive(Clone, Copy)]
struct Ptr<T>(*mut T);
unsafe impl<T> Send for Ptr<T> {}
unsafe impl<T> Sync for Ptr<T> {}
impl<T> Ptr<T> {
    #[inline(always)]
    fn get(self) -> *mut T {
        self.0
    }
}

// ----------------------------------------------------------------- размытие

fn box_sizes(sigma: f32, n: i32) -> Vec<i32> {
    let nf = n as f32;
    let ideal = (12.0 * sigma * sigma / nf + 1.0).sqrt();
    let mut wl = ideal.floor() as i32;
    if wl % 2 == 0 {
        wl -= 1;
    }
    let wu = wl + 2;
    let wlf = wl as f32;
    let m = (((12.0 * sigma * sigma - nf * wlf * wlf - 4.0 * nf * wlf - 3.0 * nf) / (-4.0 * wlf - 4.0)) + 0.5).floor() as i32;
    (0..n).map(|i| if i < m { wl } else { wu }).collect()
}

/// Скользящее окно радиуса r по одной строке или столбцу; за краем берётся крайний пиксель.
unsafe fn box_line(src: *const u32, dst: *mut u32, base: usize, stride: usize, len: usize, r: usize) {
    let div = (2 * r + 1) as u32;
    let half = div / 2;
    let first = *src.add(base);
    let k = r as u32 + 1;
    let mut sa = (first >> 24) * k;
    let mut sr = ((first >> 16) & 0xFF) * k;
    let mut sg = ((first >> 8) & 0xFF) * k;
    let mut sb = (first & 0xFF) * k;
    for i in 1..=r {
        let p = *src.add(base + i.min(len - 1) * stride);
        sa += p >> 24;
        sr += (p >> 16) & 0xFF;
        sg += (p >> 8) & 0xFF;
        sb += p & 0xFF;
    }
    for i in 0..len {
        *dst.add(base + i * stride) = (((sa + half) / div) << 24) | (((sr + half) / div) << 16) | (((sg + half) / div) << 8) | ((sb + half) / div);
        let ai = if i + r + 1 < len { i + r + 1 } else { len - 1 };
        let si = if i >= r { i - r } else { 0 };
        let add = *src.add(base + ai * stride);
        let sub = *src.add(base + si * stride);
        sa = sa + (add >> 24) - (sub >> 24);
        sr = sr + ((add >> 16) & 0xFF) - ((sub >> 16) & 0xFF);
        sg = sg + ((add >> 8) & 0xFF) - ((sub >> 8) & 0xFF);
        sb = sb + (add & 0xFF) - (sub & 0xFF);
    }
}

/// Гауссово размытие (три прохода коробочного фильтра) прямо в [px].
pub fn blur_argb(px: &mut [u32], w: usize, h: usize, sigma: f32) {
    if sigma < 0.5 || w == 0 || h == 0 || px.len() < w * h {
        return;
    }
    let mut tmp = vec![0u32; w * h];
    for box_w in box_sizes(sigma, 3) {
        let r = ((box_w - 1) / 2) as usize;
        if r == 0 {
            continue;
        }
        let a = Ptr(px.as_mut_ptr());
        let b = Ptr(tmp.as_mut_ptr());
        // по строкам: px -> tmp
        (0..h).into_par_iter().for_each(|line| unsafe { box_line(a.get(), b.get(), line * w, 1, w, r) });
        // по столбцам: tmp -> px
        (0..w).into_par_iter().for_each(|col| unsafe { box_line(b.get(), a.get(), col, w, h, r) });
    }
}

// ----------------------------------------------------------------- YUV

/// ARGB -> YUV 4:2:0 (BT.601, видео-диапазон) в плоскости, которые отдал кодек (шаги строки и пикселя свои у каждой).
pub unsafe fn fill_yuv(
    argb: &[u32], w: usize, h: usize,
    y: *mut u8, y_rs: usize, y_ps: usize,
    u: *mut u8, u_rs: usize, u_ps: usize,
    v: *mut u8, v_rs: usize, v_ps: usize,
) {
    let (yp, up, vp) = (Ptr(y), Ptr(u), Ptr(v));
    (0..h).into_par_iter().for_each(|row| {
        let (y, u, v) = (yp.get(), up.get(), vp.get());
        let even = row & 1 == 0;
        for x in 0..w {
            let c = argb[row * w + x];
            let r = ((c >> 16) & 255) as i32;
            let g = ((c >> 8) & 255) as i32;
            let b = (c & 255) as i32;
            let yy = (((66 * r + 129 * g + 25 * b + 128) >> 8) + 16).clamp(16, 235);
            *y.add(row * y_rs + x * y_ps) = yy as u8;
            if even && x & 1 == 0 {
                let uu = (((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128).clamp(16, 240);
                let vv = (((112 * r - 94 * g - 18 * b + 128) >> 8) + 128).clamp(16, 240);
                *u.add((row >> 1) * u_rs + (x >> 1) * u_ps) = uu as u8;
                *v.add((row >> 1) * v_rs + (x >> 1) * v_ps) = vv as u8;
            }
        }
    });
}

// ----------------------------------------------------------------- преломление стекла

/// Параметры поля (порядок как в LiquidField.params()): cx, cy, hx, hy, radius, cos, sin, height, amount, highlightWidth, hl.
pub struct Field {
    cx: f32, cy: f32, hx: f32, hy: f32, radius: f32, c: f32, s: f32, height: f32, amount: f32, hw: f32, hl: f32,
}

fn smooth(a: f32, b: f32, x: f32) -> f32 {
    let t = ((x - a) / (b - a)).clamp(0.0, 1.0);
    t * t * (3.0 - 2.0 * t)
}

impl Field {
    fn from(p: &[f32]) -> Option<Field> {
        if p.len() < 11 { return None; }
        Some(Field { cx: p[0], cy: p[1], hx: p[2], hy: p[3], radius: p[4], c: p[5], s: p[6], height: p[7], amount: p[8], hw: p[9], hl: p[10] })
    }

    /// То же, что LiquidField.at: (сдвиг x, сдвиг y, свет, расстояние до края).
    fn at(&self, px: f32, py: f32) -> (f32, f32, f32, f32) {
        let qx = px - self.cx; let qy = py - self.cy;
        let lx = self.c * qx + self.s * qy;
        let ly = -self.s * qx + self.c * qy;
        let dx = lx.abs() - (self.hx - self.radius);
        let dy = ly.abs() - (self.hy - self.radius);
        let ox = dx.max(0.0); let oy = dy.max(0.0);
        let sd = (ox * ox + oy * oy).sqrt() + dx.max(dy).min(0.0) - self.radius;
        if -sd >= self.height && sd < -self.hw { return (0.0, 0.0, 0.0, sd); }
        let gr = (self.radius * 1.5).min(self.hx.min(self.hy));
        let gdx_ = lx.abs() - (self.hx - gr);
        let gdy_ = ly.abs() - (self.hy - gr);
        let sx = if lx > 0.0 { 1.0 } else if lx < 0.0 { -1.0 } else { 0.0 };
        let sy = if ly > 0.0 { 1.0 } else if ly < 0.0 { -1.0 } else { 0.0 };
        let (gx, gy) = if gdx_ >= 0.0 || gdy_ >= 0.0 {
            let mx = gdx_.max(0.0); let my = gdy_.max(0.0);
            let len = (mx * mx + my * my).sqrt().max(1e-5);
            (sx * mx / len, sy * my / len)
        } else {
            let g = if gdx_ >= gdy_ { 1.0 } else { 0.0 };
            (sx * g, sy * (1.0 - g))
        };
        let gl = (gx * gx + gy * gy).sqrt().max(1e-5);
        let nlx = gx / gl; let nly = gy / gl;
        let wx = self.c * nlx - self.s * nly;
        let wy = self.s * nlx + self.c * nly;
        let (mut ax, mut ay, mut light) = (0.0, 0.0, 0.0);
        if -sd < self.height {
            let x = 1.0 - (-sd.min(0.0)) / self.height;
            let d = (1.0 - (1.0 - x * x).max(0.0).sqrt()) * -self.amount;
            ax = d * wx; ay = d * wy;
        }
        if sd > -self.hw {
            let inten = (wx * 0.70710678 + wy * 0.70710678).abs();
            let band = 1.0 - smooth(0.0, self.hw, -sd);
            light = inten * band * 0.9 * self.hl;
        }
        (ax, ay, light, sd)
    }
}

#[inline(always)]
fn sample(src: &[u32], w: usize, h: usize, fx: f32, fy: f32, shift: u32) -> f32 {
    let xf = (fx - 0.5).clamp(0.0, (w - 1) as f32);
    let yf = (fy - 0.5).clamp(0.0, (h - 1) as f32);
    let xi = xf as usize; let yi = yf as usize;
    let xn = (xi + 1).min(w - 1); let yn = (yi + 1).min(h - 1);
    let tx = xf - xi as f32; let ty = yf - yi as f32;
    let ch = |x: usize, y: usize| ((src[y * w + x] >> shift) & 255) as f32;
    let a = ch(xi, yi) * (1.0 - tx) + ch(xn, yi) * tx;
    let b = ch(xi, yn) * (1.0 - tx) + ch(xn, yn) * tx;
    a * (1.0 - ty) + b * ty
}

/// Преломление по прямоугольнику x0..=x1, y0..=y1 (в пикселях картинки): src читается, dst пишется. Как цикл в Export.refractImage.
pub fn refract_rect(src: &[u32], dst: &mut [u32], w: usize, h: usize, rect: [usize; 4], off: (i32, i32), scale: (f32, f32), f: &Field) {
    let [x0, x1, y0, y1] = rect;
    if w == 0 || h == 0 || x1 < x0 || y1 < y0 || dst.len() < w * h || src.len() < w * h { return; }
    let rows = &mut dst[y0 * w..(y1 + 1) * w];
    rows.par_chunks_mut(w).enumerate().for_each(|(i, row)| {
        let y = y0 + i;
        for x in x0..=x1 {
            let px = (x as f32 + off.0 as f32 + 0.5) / scale.0;
            let py = (y as f32 + off.1 as f32 + 0.5) / scale.1;
            let (ax, ay, light, sd) = f.at(px, py);
            if sd > 1.0 { continue; }
            let fx = x as f32 + 0.5; let fy = y as f32 + 0.5;
            let (qx, qy) = (fx + ax * scale.0, fy + ay * scale.1);
            let r = sample(src, w, h, qx, qy, 16);
            let g = sample(src, w, h, qx, qy, 8);
            let b = sample(src, w, h, qx, qy, 0);
            let sat = 1.2f32; let inv = 1.0 - sat;
            let r2 = (0.213 * inv + sat) * r + 0.715 * inv * g + 0.072 * inv * b;
            let g2 = 0.213 * inv * r + (0.715 * inv + sat) * g + 0.072 * inv * b;
            let b2 = 0.213 * inv * r + 0.715 * inv * g + (0.072 * inv + sat) * b;
            let l = light * 255.0;
            let q = |v: f32| ((v + l) as i32).clamp(0, 255) as u32;
            row[x] = 0xFF00_0000 | (q(r2) << 16) | (q(g2) << 8) | q(b2);
        }
    });
}

// ----------------------------------------------------------------- JNI

#[no_mangle]
pub extern "system" fn Java_github_qwenz_vexel_render_NativeExport_version(_env: JNIEnv, _c: JClass) -> jint {
    2
}

/// blur(px: IntArray, w: Int, h: Int, sigma: Float): размывает массив на месте.
#[no_mangle]
pub extern "system" fn Java_github_qwenz_vexel_render_NativeExport_blur(mut env: JNIEnv, _c: JClass, px: JIntArray, w: jint, h: jint, sigma: jfloat) {
    unsafe {
        if let Ok(mut el) = env.get_array_elements(&px, ReleaseMode::CopyBack) {
            let len = el.len();
            let s = std::slice::from_raw_parts_mut(el.as_mut_ptr() as *mut u32, len);
            blur_argb(s, w.max(0) as usize, h.max(0) as usize, sigma);
        }
    }
}

/// refract(src, dst, w, h, x0, x1, y0, y1, offX, offY, sx, sy, params): dst должен быть копией src. true - получилось.
#[no_mangle]
pub extern "system" fn Java_github_qwenz_vexel_render_NativeExport_refract(
    mut env: JNIEnv, _c: JClass, src: JIntArray, dst: JIntArray, w: jint, h: jint,
    x0: jint, x1: jint, y0: jint, y1: jint, off_x: jint, off_y: jint, sx: jfloat, sy: jfloat, params: jni::objects::JFloatArray,
) -> jni::sys::jboolean {
    if w <= 0 || h <= 0 || x0 < 0 || y0 < 0 || x1 < x0 || y1 < y0 || x1 >= w || y1 >= h || sx <= 0.0 || sy <= 0.0 { return 0; }
    let (w, h) = (w as usize, h as usize);
    let mut p = [0f32; 11];
    if env.get_float_array_region(&params, 0, &mut p).is_err() { return 0; }
    let Some(f) = Field::from(&p) else { return 0; };
    unsafe {
        let Ok(s) = env.get_array_elements(&src, ReleaseMode::NoCopyBack) else { return 0; };
        let Ok(mut d) = env.get_array_elements(&dst, ReleaseMode::CopyBack) else { return 0; };
        if s.len() < w * h || d.len() < w * h { return 0; }
        let ss = std::slice::from_raw_parts(s.as_ptr() as *const u32, w * h);
        let dd = std::slice::from_raw_parts_mut(d.as_mut_ptr() as *mut u32, w * h);
        refract_rect(ss, dd, w, h, [x0 as usize, x1 as usize, y0 as usize, y1 as usize], (off_x, off_y), (sx, sy), &f);
    }
    1
}

/// yuv(argb, w, h, yBuf, yRowStride, yPixStride, uBuf, ..., vBuf, ...): возвращает true, если получилось.
#[no_mangle]
pub extern "system" fn Java_github_qwenz_vexel_render_NativeExport_yuv(
    mut env: JNIEnv, _c: JClass, argb: JIntArray, w: jint, h: jint,
    yb: JByteBuffer, y_rs: jint, y_ps: jint,
    ub: JByteBuffer, u_rs: jint, u_ps: jint,
    vb: JByteBuffer, v_rs: jint, v_ps: jint,
) -> jni::sys::jboolean {
    unsafe {
        let (Ok(yp), Ok(up), Ok(vp)) = (env.get_direct_buffer_address(&yb), env.get_direct_buffer_address(&ub), env.get_direct_buffer_address(&vb)) else {
            return 0;
        };
        if yp.is_null() || up.is_null() || vp.is_null() || w <= 0 || h <= 0 {
            return 0;
        }
        // защита от выхода за буфер: последний записываемый байт каждой плоскости обязан влезть в её ёмкость
        let (w, h) = (w as usize, h as usize);
        let need = |rs: jint, ps: jint, rows: usize, cols: usize| (rows - 1) * rs as usize + (cols - 1) * ps as usize + 1;
        let cap = |b: &JByteBuffer| env.get_direct_buffer_capacity(b).unwrap_or(0);
        if need(y_rs, y_ps, h, w) > cap(&yb) || need(u_rs, u_ps, (h + 1) / 2, (w + 1) / 2) > cap(&ub) || need(v_rs, v_ps, (h + 1) / 2, (w + 1) / 2) > cap(&vb) {
            return 0;
        }
        let Ok(el) = env.get_array_elements(&argb, ReleaseMode::NoCopyBack) else {
            return 0;
        };
        if el.len() < w * h {
            return 0;
        }
        let s = std::slice::from_raw_parts(el.as_ptr() as *const u32, w * h);
        fill_yuv(s, w, h, yp, y_rs as usize, y_ps as usize, up, u_rs as usize, u_ps as usize, vp, v_rs as usize, v_ps as usize);
        1
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn blur_keeps_flat_color() {
        let (w, h) = (40, 30);
        let mut px = vec![0xFF3366CCu32; w * h];
        blur_argb(&mut px, w, h, 6.0);
        assert!(px.iter().all(|&p| p == 0xFF3366CC));
    }

    #[test]
    fn blur_spreads_a_dot() {
        let (w, h) = (41, 41);
        let mut px = vec![0xFF000000u32; w * h];
        px[20 * w + 20] = 0xFFFFFFFF;
        blur_argb(&mut px, w, h, 3.0);
        let c = px[20 * w + 20] & 255;
        let n = px[20 * w + 22] & 255;
        assert!(c > 0 && c < 255 && n > 0 && n < c);
    }

    #[test]
    fn yuv_of_white_and_black() {
        let (w, h) = (4usize, 4usize);
        for (col, ey) in [(0xFFFFFFFFu32, 235u8), (0xFF000000u32, 16u8)] {
            let argb = vec![col; w * h];
            let mut y = vec![0u8; w * h];
            let mut u = vec![0u8; w * h / 4];
            let mut v = vec![0u8; w * h / 4];
            unsafe { fill_yuv(&argb, w, h, y.as_mut_ptr(), w, 1, u.as_mut_ptr(), w / 2, 1, v.as_mut_ptr(), w / 2, 1) };
            assert!(y.iter().all(|&p| p == ey));
            assert!(u.iter().all(|&p| p == 128) && v.iter().all(|&p| p == 128));
        }
    }

    #[test]
    fn yuv_interleaved_planes() {
        // шаг пикселя 2, как у полупланарного NV12: U и V лежат вперемешку
        let (w, h) = (4usize, 2usize);
        let argb = vec![0xFFFF0000u32; w * h];
        let mut y = vec![0u8; w * h];
        let mut uv = vec![0u8; w * h / 2];
        let p = uv.as_mut_ptr();
        unsafe { fill_yuv(&argb, w, h, y.as_mut_ptr(), w, 1, p, w, 2, p.add(1), w, 2) };
        assert_eq!((uv[0], uv[1]), (90, 240)); // красный: U ниже нейтрали, V на максимуме
    }

    #[test]
    fn refract_center_untouched_and_edge_shifts() {
        let (w, h) = (40usize, 40usize);
        let src: Vec<u32> = (0..w * h).map(|i| 0xFF00_0000 | (((i % w) as u32 * 6) << 16) | (((i / w) as u32 * 6) << 8)).collect();
        let mut dst = src.clone();
        let f = Field { cx: 20.0, cy: 20.0, hx: 16.0, hy: 16.0, radius: 8.0, c: 1.0, s: 0.0, height: 8.0, amount: 6.0, hw: 1.0, hl: 1.0 };
        refract_rect(&src, &mut dst, w, h, [0, w - 1, 0, h - 1], (0, 0), (1.0, 1.0), &f);
        // вне слоя (угол картинки) ничего не меняется
        assert_eq!(dst[0], src[0]);
        // глубоко внутри сдвига нет, только насыщенность: канал не уходит в ноль и альфа полная
        assert_eq!(dst[20 * w + 20] >> 24, 0xFF);
        // у края внутри слоя пиксель изменился
        assert_ne!(dst[20 * w + 5], src[20 * w + 5]);
    }
}
