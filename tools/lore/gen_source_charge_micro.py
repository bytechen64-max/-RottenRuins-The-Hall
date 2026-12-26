#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""源荷微观结构：渲染图 + 示意图。

只依赖 numpy / Pillow。输出到 docs/世界观/images/。

两张图的定位：
  1. 源荷微观渲染.png —— 像一台仪器拍下来的视场（暗场、带扫描线与暗角）
  2. 源荷微观示意图.png —— 设定集里用来讲解的线稿（五个参数、衰减、相消、结晶、频谱）

图上的内容是「设定推演」，不是游戏内已实现的渲染。
"""

from __future__ import annotations

import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from sem_render import render_sem

OUT_DIR = os.path.join("docs", "世界观", "images")
FONT_BOLD = "C:/Windows/Fonts/msyhbd.ttc"
FONT_REG = "C:/Windows/Fonts/msyh.ttc"
FONT_MONO = "C:/Windows/Fonts/consola.ttf"

# ── 调色板 ──────────────────────────────────────────────────────────────
GOLD = (231, 196, 106)
GOLD_HI = (255, 228, 154)
GOLD_DIM = (153, 201, 167 // 3)
INK = (232, 220, 192)
DIM = (146, 158, 172)
FAINT = (74, 82, 96)
BG = (9, 14, 20)
PANEL = (13, 19, 26)
PANEL_LINE = (52, 60, 72)

SPACE_DARK = (2, 4, 10)
SPACE = (7, 16, 29)
MIST = (42, 27, 77)
CYAN = (111, 216, 192)

# 七系：与 core/magic/model/MagicType 的 rgb() 一致
SCHOOLS = [
    ("虚空", 0.0, 1.0, (0x5A, 0x4F, 0xCF), True),
    ("神秘", 0.0, 1.0, (0xE0, 0x7B, 0xFF), False),
    ("死亡", 2.0, 3.0, (0x9C, 0x5B, 0xD1), False),
    ("自然", 3.0, 4.0, (0x86, 0xD4, 0x5C), False),
    ("水", 5.0, 6.0, (0x4C, 0xB8, 0xE8), False),
    ("火", 7.0, 8.0, (0xFF, 0x6B, 0x3D), False),
    ("光", 9.0, 10.0, (0xFF, 0xD7, 0x5E), False),
]


def fnt(path: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(path, size)



# =======================================================================
# 1. 微观渲染图：扫描电镜风格的实现已独立到 sem_render.py
#    旧版星空视场已删除；要调渲染参数请改 sem_render.py
# =======================================================================

# ═══════════════════════════════════════════════════════════════════════
# 2. 微观示意图
# ═══════════════════════════════════════════════════════════════════════
def draw_arrow(d: ImageDraw.ImageDraw, p, q, color, width=2, head=9) -> None:
    d.line([p, q], fill=color, width=width)
    ang = math.atan2(q[1] - p[1], q[0] - p[0])
    for s in (-1, 1):
        d.line([q, (q[0] - math.cos(ang + s * 0.42) * head, q[1] - math.sin(ang + s * 0.42) * head)],
               fill=color, width=width)


def dashed(d: ImageDraw.ImageDraw, p, q, color, width=1, dash=9, gap=7) -> None:
    x0, y0 = p
    x1, y1 = q
    total = math.hypot(x1 - x0, y1 - y0)
    if total <= 0:
        return
    ux, uy = (x1 - x0) / total, (y1 - y0) / total
    t = 0.0
    while t < total:
        e = min(t + dash, total)
        d.line([(x0 + ux * t, y0 + uy * t), (x0 + ux * e, y0 + uy * e)], fill=color, width=width)
        t = e + gap


def schematic() -> str:
    W, H = 2400, 1520
    img = Image.new("RGB", (W, H), BG)
    d = ImageDraw.Draw(img, "RGBA")

    f_h1 = fnt(FONT_BOLD, 46)
    f_h2 = fnt(FONT_BOLD, 26)
    f_body = fnt(FONT_REG, 21)
    f_small = fnt(FONT_REG, 18)
    f_mono = fnt(FONT_MONO, 19)
    f_tiny = fnt(FONT_REG, 16)

    # 背景细网格
    for gx in range(0, W, 40):
        d.line([(gx, 0), (gx, H)], fill=(255, 255, 255, 5))
    for gy in range(0, H, 40):
        d.line([(0, gy), (W, gy)], fill=(255, 255, 255, 5))

    def panel(x0, y0, x1, y1, num, title, sub=""):
        d.rounded_rectangle([x0, y0, x1, y1], radius=16, fill=PANEL + (255,), outline=PANEL_LINE + (255,), width=2)
        d.rounded_rectangle([x0, y0, x0 + 6, y1], radius=3, fill=GOLD + (110,))
        d.text((x0 + 30, y0 + 22), num, font=f_mono, fill=GOLD_HI + (235,))
        d.text((x0 + 78, y0 + 18), title, font=f_h2, fill=INK + (255,))
        if sub:
            d.text((x0 + 78, y0 + 52), sub, font=f_small, fill=DIM + (220,))

    # ── 标题 ──
    d.text((92, 60), "源荷 · 微观结构", font=f_h1, fill=GOLD_HI + (255,))
    d.text((94, 118), "SOURCE CHARGE — MICROSTRUCTURE", font=f_mono, fill=(178, 166, 142, 220))
    d.line([(92, 156), (W - 92, 156)], fill=GOLD + (90,), width=1)

    # ══════════════ A：单颗荷粒 ══════════════
    ax0, ay0, ax1, ay1 = 92, 196, 1180, 700
    panel(ax0, ay0, ax1, ay1, "A", "一颗荷粒", "五参数：量 · 频 fc · 相 φ · 宽 B · 增 G")

    px, py, pr = 520, 468, 132
    # 带宽环
    d.ellipse([px - pr - 26, py - pr - 26, px + pr + 26, py + pr + 26], outline=(150, 140, 120, 60), width=1)
    d.arc([px - pr - 16, py - pr - 16, px + pr + 16, py + pr + 16], 132, 408, fill=CYAN + (220,), width=7)
    # 主体
    d.ellipse([px - pr, py - pr, px + pr, py + pr], fill=(20, 28, 38, 255), outline=GOLD + (200,), width=2)
    # 内部正弦（频率）
    pts = []
    for i in range(241):
        t = i / 240.0
        x = px - pr * 0.82 + t * pr * 1.64
        y = py + math.sin(t * math.tau * 2.5) * 26 * (0.45 + 0.55 * math.sin(math.pi * t))
        pts.append((x, y))
    d.line(pts, fill=GOLD_HI + (235,), width=3)
    # 增益：内部密点
    rng = np.random.default_rng(7)
    for _ in range(120):
        a = rng.random() * math.tau
        r = pr * 0.86 * math.sqrt(rng.random())
        d.ellipse([px + math.cos(a) * r - 1.5, py + math.sin(a) * r - 1.5,
                   px + math.cos(a) * r + 1.5, py + math.sin(a) * r + 1.5], fill=(255, 240, 210, 70))
    # 相位箭头
    d.arc([px - pr * 0.55, py - pr * 0.55, px + pr * 0.55, py + pr * 0.55], -60, 40, fill=(255, 140, 120, 235), width=3)
    draw_arrow(d, (px + pr * 0.5, py - pr * 0.42), (px + pr * 0.72, py - pr * 0.30), (255, 140, 120, 235), 2, 8)
    d.text((px + pr * 0.60, py - pr * 0.78), "φ +", font=f_mono, fill=(255, 150, 130, 240))

    def label(text: str, anchor, box, color=INK):
        ax, ay = anchor
        bx, by = box
        d.line([(ax, ay), (bx, by)], fill=(150, 160, 176, 170), width=1)
        d.ellipse([ax - 3, ay - 3, ax + 3, ay + 3], fill=GOLD_HI + (230,))
        d.text((bx, by - 12), text, font=f_body, fill=color + (235,), anchor="la")

    label("量：这颗粒子携带多少荷", (px - pr * 0.62, py - pr * 0.66), (ax0 + 620, ay0 + 96))
    label("频 fc：振动快慢，决定流派", (px + pr * 0.30, py + pr * 0.30), (ax0 + 620, ay0 + 158))
    label("宽 B：相干长度（弧长）", (px - pr - 16, py - 30), (ax0 + 620, ay0 + 220))
    label("增 G：单位体积的粒子密度", (px + pr * 0.70, py + pr * 0.66), (ax0 + 620, ay0 + 282))
    label("相 φ：与场的相位关系", (px + pr * 0.64, py - pr * 0.62), (ax0 + 620, ay0 + 344))

    # ══════════════ B：相消 ══════════════
    bx0, by0, bx1, by1 = 1216, 196, 2308, 470
    panel(bx0, by0, bx1, by1, "B", "相消", "同相位的荷会被反相荷吞掉 —— 虚空必须反相")

    def wave(x0, x1, y, amp, cycles, color, width=3, phase=0.0, dash=False):
        pts = []
        for i in range(201):
            t = i / 200.0
            xx = x0 + (x1 - x0) * t
            yy = y + math.sin(t * math.tau * cycles + phase) * amp
            pts.append((xx, yy))
        if dash:
            for i in range(0, len(pts) - 1, 2):
                d.line([pts[i], pts[i + 1]], fill=color, width=width)
        else:
            d.line(pts, fill=color, width=width)

    wx0, wx1 = bx0 + 70, bx0 + 560
    base = by0 + 104
    wave(wx0, wx1, base, 26, 2.5, GOLD_HI + (235,), width=3)
    wave(wx0, wx1, base, 26, 2.5, (255, 120, 150, 235), width=3, phase=math.pi, dash=True)
    d.text((wx1 + 14, base - 34), "+φ", font=f_body, fill=GOLD_HI + (235,))
    d.text((wx1 + 14, base + 6), "−φ", font=f_body, fill=(255, 130, 158, 235))

    sum_y = by0 + 196
    d.line([(wx0, sum_y), (wx1, sum_y)], fill=(170, 178, 194, 220), width=2)
    d.text((wx0 - 2, sum_y + 10), "和", font=f_body, fill=(170, 178, 194, 235))
    d.text((wx1 + 14, sum_y - 12), "= 0", font=f_body, fill=(176, 184, 198, 240))
    draw_arrow(d, (wx1 + 62, sum_y), (wx1 + 108, sum_y), (150, 140, 240, 220), 2, 8)
    d.text((wx1 + 116, sum_y - 12), "虚空", font=f_body, fill=(150, 140, 240, 240))

    # ══════════════ C：介质与衰减 ══════════════
    cy0, cy1 = 502, 820
    panel(bx0, cy0, bx1, cy1, "C", "介质与衰减", "源导线：每 4 格降 1 档，15 → 1")
    bar_x0, bar_y = bx0 + 70, cy0 + 150
    for k in range(15):
        strength = 1.0 - k / 15.0
        col = tuple(int(c * (0.25 + 0.75 * strength)) for c in CYAN)
        x = bar_x0 + k * 36
        d.rounded_rectangle([x, bar_y, x + 26, bar_y + 54], radius=4,
                            fill=col + (60 + int(170 * strength),), outline=(120, 200, 210, 90), width=1)
        d.text((x + 8, bar_y + 62), str(15 - k), font=f_tiny, fill=(150, 165, 180, 220))
    for k in range(0, 4):
        gx = bar_x0 + k * 4 * 36
        d.line([(gx, bar_y - 16), (gx, bar_y - 4)], fill=GOLD + (200,), width=2)
        d.text((gx - 8, bar_y - 44), f"{k * 4}格", font=f_tiny, fill=(200, 190, 170, 220))
    d.text((bx0 + 70, cy0 + 240), "每 4 格 −1 档；多个高势桩取最近者；网络每秒校验一次", font=f_small, fill=DIM + (230,))

    # ══════════════ D：装瓶与结晶 ══════════════
    dx0, dy0, dx1, dy1 = 92, 862, 1180, 1240
    panel(dx0, dy0, dx1, dy1, "D", "装瓶与结晶", "8 个同系瓶 + 1 块源荷板 → 该系魔法板材")
    # 八瓶
    gcx, gcy = dx0 + 330, dy0 + 208
    for k in range(8):
        a = k * math.tau / 8 - math.pi / 2
        bx = gcx + math.cos(a) * 112
        by = gcy + math.sin(a) * 92
        d.rounded_rectangle([bx - 13, by - 20, bx + 13, by + 20], radius=5,
                            outline=(190, 205, 220, 220), fill=(60, 90, 120, 110), width=2)
        d.rounded_rectangle([bx - 6, by - 30, bx + 6, by - 20], radius=2, fill=(190, 205, 220, 150))
        col = SCHOOLS[k % 7][3]
        d.ellipse([bx - 5, by + 2, bx + 5, by + 12], fill=col + (220,))
    d.rounded_rectangle([gcx - 32, gcy - 26, gcx + 32, gcy + 26], radius=6,
                        outline=GOLD_HI + (235,), fill=(60, 54, 40, 160), width=2)
    d.text((gcx - 26, gcy - 12), "源荷板", font=f_tiny, fill=GOLD_HI + (240,))
    d.text((gcx - 118, gcy + 150), "相位锁定后固化为「形」", font=f_small, fill=(206, 198, 180, 230))

    d.text((dx0 + 620, dy0 + 96), "为什么是 8：", font=f_body, fill=GOLD + (240,))
    for i, line in enumerate([
        "单颗粒子只能存，不能定形；",
        "八颗粒子相位锁定，才够结晶出",
        "一块稳定的板材。",
        "",
        "板材提供的是已结晶的荷结构，",
        "法术配方里其余材料只负责定形。",
    ]):
        d.text((dx0 + 620, dy0 + 136 + i * 32), line, font=f_small, fill=(212, 206, 190, 232))

    # ══════════════ E：频谱 ══════════════
    ex0, ey0, ex1, ey1 = 1216, 862, 2308, 1240
    panel(ex0, ey0, ex1, ey1, "E", "频谱", "0–10 上的七个窗口；虚空占 0–1 且要求反相")
    sx0, sx1 = ex0 + 70, ex1 - 70
    syc = ey0 + 178
    d.line([(sx0, syc), (sx1, syc)], fill=(110, 120, 136, 180), width=2)
    for k in range(11):
        x = sx0 + (sx1 - sx0) * k / 10.0
        d.line([(x, syc - 6), (x, syc + 6)], fill=(140, 150, 166, 200), width=1)
        d.text((x - 6, syc + 16), str(k), font=f_tiny, fill=(150, 160, 176, 220))
    for i, (name, lo, hi, col, anti) in enumerate(SCHOOLS):
        x0 = sx0 + (sx1 - sx0) * lo / 10.0
        x1 = sx0 + (sx1 - sx0) * hi / 10.0
        off = -34 if i % 2 == 0 else 34
        yb = syc + off
        d.rounded_rectangle([x0, yb - 13, x1, yb + 13], radius=6, fill=col + (70,), outline=col + (245,), width=2)
        d.text(((x0 + x1) / 2, yb - 8), name, font=f_small, fill=(240, 238, 232, 245), anchor="ma")
        if anti:
            d.text(((x0 + x1) / 2, yb - 30), "反相", font=f_tiny, fill=(255, 150, 170, 240), anchor="ma")
    d.text((sx0, ey0 + 272), "神秘与虚空同处 0–1：一个近静（宽而静），一个反相（势阱）。", font=f_small, fill=DIM + (230,))

    # ── 页脚 ──
    d.line([(92, H - 118), (W - 92, H - 118)], fill=GOLD + (70,), width=1)
    d.text((92, H - 100), "设定推演：源荷 = 势场的量子化激发；剂量无关，可滤波、可整流、可结晶。", font=f_small, fill=(168, 162, 148, 220))
    d.text((92, H - 70), "图示为设定稿，非游戏内已实现的渲染。参数与窗口取自 source-machines.md 与 MagicType。", font=f_tiny, fill=(126, 124, 118, 210))
    d.text((W - 260, H - 100), "RRS · 源荷", font=f_small, fill=(150, 142, 126, 200))

    path = os.path.join(OUT_DIR, "源荷微观示意图.png")
    img.save(path, optimize=True)
    return path


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    p1 = render_sem(OUT_DIR)
    p2 = schematic()
    for p in (p1, p2):
        im = Image.open(p)
        print(f"{p}  {im.size[0]}x{im.size[1]}  {os.path.getsize(p) // 1024} KB")


if __name__ == "__main__":
    main()
