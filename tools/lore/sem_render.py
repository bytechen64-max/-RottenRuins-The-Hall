#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""源荷显微视场 —— 扫描电镜（SEM）风格的黑白图。

思路：不画"发光粒子"，而是先造一张**高度场**（砂基底 + 荷粒小球 + 团簇），
再做形貌着色，最后叠显微摄影该有的东西：浅景深、颗粒噪声、扫描线、
充电效应、上下两条数据带与标尺。

只依赖 numpy / Pillow。
"""

from __future__ import annotations

import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

FONT_MONO = "C:/Windows/Fonts/consola.ttf"
FONT_SANS = "C:/Windows/Fonts/msyh.ttc"


# ──────────────────────────────────────────────────────────────────────
# 基础工具
# ──────────────────────────────────────────────────────────────────────
def _blur(arr: np.ndarray, radius: float) -> np.ndarray:
    if radius <= 0:
        return arr
    im = Image.fromarray((np.clip(arr, 0, 1) * 255).astype(np.uint8))
    return np.asarray(im.filter(ImageFilter.GaussianBlur(radius)), np.float32) / 255.0


def _value_noise(rng, w: int, h: int, cells: tuple[int, int], blur: float) -> np.ndarray:
    small = rng.random((max(2, cells[1]), max(2, cells[0]))).astype(np.float32)
    img = Image.fromarray((small * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)
    if blur > 0:
        img = img.filter(ImageFilter.GaussianBlur(blur))
    return np.asarray(img, np.float32) / 255.0


def _fbm(rng, w: int, h: int, octaves: int = 5, base: int = 5, falloff: float = 0.55) -> np.ndarray:
    total = np.zeros((h, w), np.float32)
    amp, norm = 1.0, 0.0
    for i in range(octaves):
        c = base * (2 ** i)
        total += amp * _value_noise(rng, w, h, (c, max(2, int(c * h / w))), max(1.0, 3.0 / (i + 1)))
        norm += amp
        amp *= falloff
    return total / norm


def _stamp(height: np.ndarray, cx: float, cy: float, r: float, amp: float, floor: float = 0.26) -> None:
    """在高度场上压一颗圆球（取 max：天然形成遮挡和接触阴影）。"""
    h, w = height.shape
    x0, x1 = max(0, int(cx - r) - 1), min(w, int(cx + r) + 2)
    y0, y1 = max(0, int(cy - r) - 1), min(h, int(cy + r) + 2)
    if x0 >= x1 or y0 >= y1:
        return
    yy, xx = np.mgrid[y0:y1, x0:x1]
    d2 = ((xx - cx) ** 2 + (yy - cy) ** 2) / (r * r)
    m = d2 < 1.0
    prof = np.sqrt(np.clip(1.0 - d2, 0.0, 1.0)) ** 0.8
    bump = floor + amp * prof
    sub = height[y0:y1, x0:x1]
    sub[m] = np.maximum(sub[m], bump[m])


# ──────────────────────────────────────────────────────────────────────
# 主渲染
# ──────────────────────────────────────────────────────────────────────
def render_sem(out_dir: str, name: str = "源荷微观渲染.png") -> str:
    W, H = 2048, 1536
    rng = np.random.default_rng(20261207)
    TOP_BAND, BOTTOM_BAND = 96, 104

    # ── 高度场：砂基底 ──
    height = 0.26 + 0.14 * _fbm(rng, W, H, 6, 4) + 0.06 * _fbm(rng, W, H, 3, 36, 0.7)
    height += rng.normal(0, 0.004, (H, W)).astype(np.float32)

    # ── 中央团簇：一颗大的 + 一圈中的 ──
    cx, cy = W * 0.48, H * 0.52
    _stamp(height, cx, cy, 205, 1.02)
    for k in range(6):
        a = k * 2 * np.pi / 6 + 0.42
        rr = 268 + rng.integers(-22, 26)
        _stamp(height, cx + np.cos(a) * rr, cy + np.sin(a) * rr * 0.9,
               58 + rng.integers(0, 30), 0.74)

    # ── 螺旋上的荷粒 ──
    for arm in range(3):
        for i in range(26):
            t = i / 25.0
            ang = arm * (2 * np.pi / 3) + t * 3.3 + rng.normal(0, 0.07)
            rad = 92 * np.exp(1.25 * t) + rng.normal(0, 10)
            px = cx + np.cos(ang) * rad
            py = cy + np.sin(ang) * rad * 0.88
            r = 14 + rng.random() * 22
            _stamp(height, px, py, r, 0.40 + rng.random() * 0.34)
            if rng.random() < 0.5:
                _stamp(height, px + rng.normal(0, r * 1.8), py + rng.normal(0, r * 1.8),
                       r * 0.42, 0.32)

    # ── 右侧一处小团簇，破对称 ──
    ox, oy = W * 0.83, H * 0.34
    _stamp(height, ox, oy, 78, 0.9)
    for k in range(4):
        a = k * 2 * np.pi / 4 + 0.9
        _stamp(height, ox + np.cos(a) * 108, oy + np.sin(a) * 96, 26 + rng.integers(0, 14), 0.6)

    # ── 碎屑 ──
    for _ in range(220):
        _stamp(height, rng.random() * W, rng.random() * H, 3.0 + rng.random() * 7.0,
               0.14 + rng.random() * 0.22)

    # ── 形貌着色 ──
    gy, gx = np.gradient(height)
    k = 21.0
    nx, ny, nz = -gx * k, -gy * k, np.ones_like(height)
    inv = 1.0 / np.sqrt(nx * nx + ny * ny + nz * nz)
    nx, ny, nz = nx * inv, ny * inv, nz * inv

    light = np.array([-0.46, -0.54, 0.70], np.float32)
    light /= np.linalg.norm(light)
    half = light + np.array([0, 0, 1], np.float32)
    half /= np.linalg.norm(half)

    diff = np.clip(nx * light[0] + ny * light[1] + nz * light[2], 0.0, 1.0)
    spec = np.clip(nx * half[0] + ny * half[1] + nz * half[2], 0.0, 1.0) ** 40.0

    occ = 1.0 - np.clip((_blur(height, 18.0) - height) * 3.4, 0.0, 0.78)
    shade = (0.035 + 0.74 * diff) * occ + 0.95 * spec

    # 二次电子像的轮廓亮线
    edge = np.clip(np.abs(gx) + np.abs(gy), 0.0, 1.0)
    shade += 0.85 * _blur(edge, 1.0) * (0.35 + 0.65 * diff)

    img = np.clip(shade, 0.0, 1.0) ** 1.08
    img = np.clip((img - 0.035) * 1.16, 0.0, 1.0)

    # ── 浅景深：只有中间一条带是实的 ──
    yy = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    xx = np.linspace(0.0, 1.0, W, dtype=np.float32)[None, :]
    focus = np.exp(-((yy - 0.53) ** 2) / (2 * 0.062 ** 2)) * (1.0 - 0.22 * np.abs(xx - 0.5))
    focus = np.clip(focus * 1.02, 0.0, 1.0)

    soft = _blur(img, 2.2) * 0.42 + _blur(img, 7.5) * 0.34 + _blur(img, 20.0) * 0.24
    img = img * focus + soft * (1.0 - focus)

    # 整体再蒙一层柔化，保住"糊"的观感
    img = img * 0.68 + _blur(img, 2.6) * 0.32

    # ── 显微摄影的脏东西 ──
    img = np.clip(img, 0.0, 1.0)
    bright = np.clip(img - 0.80, 0.0, 1.0)
    img = np.clip(img + _blur(bright, 9.0) * 0.70, 0.0, 1.0)  # 高光溢出

    scan = np.ones((H, 1), np.float32)
    scan[::2] = 0.962
    scan[1::6] = 0.988
    img *= scan

    img += rng.normal(0, 0.019, (H, W)).astype(np.float32)

    vig = np.clip(1.06 - 0.42 * ((xx - 0.5) ** 2 * 1.5 + (yy - 0.5) ** 2 * 1.1), 0.0, 1.0) ** 1.2
    img *= vig

    # 偶发坏点 / 充电亮点
    for _ in range(30):
        px, py = int(rng.random() * W), int(rng.random() * H)
        img[max(0, py - 1):py + 2, max(0, px - 1):px + 2] = 0.0
    for _ in range(11):
        px, py = int(rng.random() * W), int(rng.random() * H)
        img[py, px] = 1.0

    gray = (np.clip(img, 0.0, 1.0) * 255).astype(np.uint8)
    out = Image.fromarray(gray, "L").convert("RGB")

    # ── 上下数据带 ──
    d = ImageDraw.Draw(out, "RGBA")
    d.rectangle([0, 0, W, TOP_BAND], fill=(0, 0, 0, 255))
    d.rectangle([0, H - BOTTOM_BAND, W, H], fill=(0, 0, 0, 255))
    d.line([(0, TOP_BAND), (W, TOP_BAND)], fill=(190, 190, 190, 90), width=1)
    d.line([(0, H - BOTTOM_BAND), (W, H - BOTTOM_BAND)], fill=(190, 190, 190, 90), width=1)

    f_mono = ImageFont.truetype(FONT_MONO, 24)
    f_mono_s = ImageFont.truetype(FONT_MONO, 18)
    f_sans = ImageFont.truetype(FONT_SANS, 22)
    f_sans_s = ImageFont.truetype(FONT_SANS, 18)

    d.text((44, 18), "RRS-SEM  /  源荷 · 显微视场", font=f_sans, fill=(240, 240, 240, 235))
    d.text((44, 50), "SECONDARY ELECTRON IMAGE", font=f_mono_s, fill=(172, 172, 172, 205))

    d.text((W - 470, 20), "荷粒计数 78", font=f_sans_s, fill=(232, 232, 232, 225))
    d.text((W - 470, 50), "12.05  22:26  MAG 10 000", font=f_mono_s, fill=(168, 168, 168, 195))

    d.text((44, H - BOTTOM_BAND + 24), "5.00kV    WD 8.2mm    ×10 000    SE",
           font=f_mono, fill=(240, 240, 240, 240))
    d.text((44, H - BOTTOM_BAND + 62), "介质：源荷砂    fc 5.50  B 4.50  G 4.50  φ +",
           font=f_sans_s, fill=(198, 198, 198, 225))

    bar_w = 300
    bx = W - bar_w - 56
    by = H - BOTTOM_BAND + 40
    d.line([(bx, by), (bx + bar_w, by)], fill=(244, 244, 244, 245), width=3)
    for kk in range(4):
        tx = bx + bar_w * kk / 3
        d.line([(tx, by - 8), (tx, by + 8)], fill=(244, 244, 244, 235), width=2)
    d.text((bx - 4, by - 32), "0", font=f_mono_s, fill=(230, 230, 230, 225))
    d.text((bx + bar_w - 34, by - 32), "20 格", font=f_sans_s, fill=(230, 230, 230, 225))
    d.text((bx, by + 16), "视场 3.2 × 2.4 格", font=f_sans_s, fill=(190, 190, 190, 215))

    # 取景角标（只画在图像区）
    m, ln = 34, 44
    for (x0, y0, sx, sy) in ((m, TOP_BAND + m, 1, 1), (W - m, TOP_BAND + m, -1, 1),
                             (m, H - BOTTOM_BAND - m, 1, -1), (W - m, H - BOTTOM_BAND - m, -1, -1)):
        d.line([(x0, y0), (x0 + ln * sx, y0)], fill=(228, 228, 228, 120), width=2)
        d.line([(x0, y0), (x0, y0 + ln * sy)], fill=(228, 228, 228, 120), width=2)

    os.makedirs(out_dir, exist_ok=True)
    path = os.path.join(out_dir, name)
    out.save(path, optimize=True, compress_level=9)
    return path


if __name__ == "__main__":
    print(render_sem(os.path.join("docs", "世界观", "images")))
