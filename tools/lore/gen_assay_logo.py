#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""格物院 · 标识方案（程序绘制）。

六个方案，全部按同一套几何语言绘制：细线、方格、准星、量具。
输出：docs/世界观/images/标识/*.png（透明底），另出一张方案对照表。

只依赖 Pillow。
"""

from __future__ import annotations

import math
import os
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

OUT = os.path.join("docs", "世界观", "images", "标识")
S = 2           # 超采样倍数
SZ = 1600       # 成品边长
P = SZ * S      # 绘制边长
C = P // 2

INK = (20, 22, 26, 255)
INK_SOFT = (20, 22, 26, 110)
RED = (139, 30, 45, 255)
PAPER = (237, 231, 218, 255)

F_SONG = "C:/Windows/Fonts/simsun.ttc"
F_KAI = "C:/Windows/Fonts/simkai.ttf"
F_SANS = "C:/Windows/Fonts/msyh.ttc"
F_MONO = "C:/Windows/Fonts/consola.ttf"
F_SERIF = "C:/Windows/Fonts/georgia.ttf"


def font(path: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(path, size)


def canvas() -> Image.Image:
    return Image.new("RGBA", (P, P), (0, 0, 0, 0))


def done(img: Image.Image) -> Image.Image:
    return img.resize((SZ, SZ), Image.LANCZOS)


def ln(d, p, q, w=5, fill=INK) -> None:
    d.line([(p[0] * S, p[1] * S), (q[0] * S, q[1] * S)], fill=fill, width=int(w * S))


def dashed(d, p, q, w=3, dash=16, gap=12, fill=INK) -> None:
    x0, y0 = p[0] * S, p[1] * S
    x1, y1 = q[0] * S, q[1] * S
    total = math.hypot(x1 - x0, y1 - y0)
    if total <= 0:
        return
    ux, uy = (x1 - x0) / total, (y1 - y0) / total
    t = 0.0
    while t < total:
        e = min(t + dash * S, total)
        d.line([(x0 + ux * t, y0 + uy * t), (x0 + ux * e, y0 + uy * e)],
               fill=fill, width=int(w * S))
        t = e + gap * S


def rect(d, x0, y0, x1, y1, w=5, fill=INK) -> None:
    d.rectangle([x0 * S, y0 * S, x1 * S, y1 * S], outline=fill, width=int(w * S))


# ══════════════════════════════════════════════════════════════════════
# A　方格与标本
# ══════════════════════════════════════════════════════════════════════
def logo_a() -> Image.Image:
    img = canvas()
    d = ImageDraw.Draw(img)
    cell = 320
    x0, y0 = 800 - cell * 1.5, 800 - cell * 1.5 - 30

    # 九格里少一格（格-000）
    for r in range(3):
        for c in range(3):
            if (r, c) == (0, 2):
                continue
            rect(d, x0 + c * cell, y0 + r * cell, x0 + (c + 1) * cell, y0 + (r + 1) * cell, 6)

    # 缺的那格：虚框
    dashed(d, (x0 + 2 * cell + 18, y0 + 18), (x0 + 3 * cell - 18, y0 + 18), 3, 12, 10, INK_SOFT)
    dashed(d, (x0 + 2 * cell + 18, y0 + cell - 18), (x0 + 3 * cell - 18, y0 + cell - 18), 3, 12, 10, INK_SOFT)

    # 中央标本：圆 + 准星
    cx, cy = 800, y0 + cell * 1.5
    r = 88
    d.ellipse([(cx - r) * S, (cy - r) * S, (cx + r) * S, (cy + r) * S],
              outline=INK, width=int(6 * S))
    ln(d, (cx - r * 1.7, cy), (cx + r * 1.7, cy), 3)
    ln(d, (cx, cy - r * 1.7), (cx, cy + r * 1.7), 3)
    d.ellipse([(cx - 7) * S, (cy - 7) * S, (cx + 7) * S, (cy + 7) * S], fill=INK)
    return done(img)


# ══════════════════════════════════════════════════════════════════════
# B　卡尺
# ══════════════════════════════════════════════════════════════════════
def logo_b() -> Image.Image:
    img = canvas()
    d = ImageDraw.Draw(img)
    beam_y, beam_h = 900, 26
    x0, x1 = 360, 1240

    # 主尺
    d.rectangle([x0 * S, beam_y * S, x1 * S, (beam_y + beam_h) * S], outline=INK, width=int(5 * S))
    # 主尺刻度
    for i in range(0, 23):
        x = x0 + i * 40
        if x > x1:
            break
        long = i % 5 == 0
        ln(d, (x, beam_y), (x, beam_y - (34 if long else 18)), 3 if long else 2)
    # 固定爪
    d.rectangle([x0 * S, 560 * S, (x0 + 34) * S, 1000 * S], fill=INK)
    d.rectangle([(x0 - 46) * S, 540 * S, (x0 + 34) * S, 576 * S], fill=INK)
    # 游标爪
    vx = 780
    d.rectangle([vx * S, 560 * S, (vx + 34) * S, 1000 * S], fill=INK)
    d.rectangle([(vx - 46) * S, 540 * S, (vx + 34) * S, 576 * S], fill=INK)
    # 游标细分
    for i in range(11):
        x = vx + i * 22
        ln(d, (x, beam_y + beam_h), (x, beam_y + beam_h + (26 if i % 5 == 0 else 14)), 2)
    # 被测物
    rect(d, x0 + 34, 640, vx, 1000, 5)
    for k in range(8):
        yy = 656 + k * 44
        ln(d, (x0 + 34, yy), (vx, yy - 26), 2, INK_SOFT)

    # 投影线（测量动作）
    dashed(d, (x0 + 34, 600), (x0 + 34, 520), 3, 10, 8)
    dashed(d, (vx, 600), (vx, 520), 3, 10, 8)
    # 尺寸线
    ln(d, (x0 + 34, 520), (vx, 520), 3)
    for px, sgn in ((x0 + 34, 1), (vx, -1)):
        d.polygon([(px * S, 520 * S), ((px + 18 * sgn) * S, 510 * S), ((px + 18 * sgn) * S, 530 * S)],
                  fill=INK)
    return done(img)


# ══════════════════════════════════════════════════════════════════════
# C　目镜
# ══════════════════════════════════════════════════════════════════════
def logo_c() -> Image.Image:
    img = canvas()
    d = ImageDraw.Draw(img)
    R = 400
    d.ellipse([(800 - R) * S, (800 - R) * S, (800 + R) * S, (800 + R) * S],
              outline=INK, width=int(6 * S))
    # 内虚圈
    for k in range(48):
        a0 = k * math.tau / 48
        a1 = a0 + math.tau / 96
        d.arc([(800 - R + 26) * S, (800 - R + 26) * S, (800 + R - 26) * S, (800 + R - 26) * S],
              math.degrees(a0), math.degrees(a1), fill=INK_SOFT, width=int(4 * S))
    # 刻度环
    for k in range(60):
        a = k * math.tau / 60
        long = k % 5 == 0
        r0, r1 = R + 10, R + (40 if long else 24)
        ln(d, (800 + math.cos(a) * r0, 800 + math.sin(a) * r0),
           (800 + math.cos(a) * r1, 800 + math.sin(a) * r1), 4 if long else 2)
    # 准星
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        ln(d, (800 + dx * 74, 800 + dy * 74), (800 + dx * 352, 800 + dy * 352), 3)
    # 中央小方
    rect(d, 800 - 52, 800 - 52, 800 + 52, 800 + 52, 4)
    # 角标
    m, L = 150, 70
    for x, y, sx, sy in ((m, m, 1, 1), (SZ - m, m, -1, 1), (m, SZ - m, 1, -1), (SZ - m, SZ - m, -1, -1)):
        ln(d, (x, y), (x + L * sx, y), 4)
        ln(d, (x, y), (x, y + L * sy), 4)
    return done(img)


# ══════════════════════════════════════════════════════════════════════
# D　印章
# ══════════════════════════════════════════════════════════════════════
def logo_d() -> Image.Image:
    layer = Image.new("RGBA", (P, P), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = 650, 400, 950, 1200
    rect(d, x0, y0, x1, y1, 16, RED)

    f = font(F_KAI, 150 * S)
    for i, ch in enumerate("格物院"):
        d.text((800 * S, (y0 + 150 + i * 230) * S), ch, font=f, fill=RED, anchor="mm")

    # 做旧：边缘打点 + 内部细噪
    rng = random.Random(7)
    holes = Image.new("L", (P, P), 255)
    hd = ImageDraw.Draw(holes)
    for _ in range(260):
        ex = rng.randint(x0, x1)
        ey = rng.choice([rng.randint(y0, y0 + 14), rng.randint(y1 - 14, y1)])
        hd.ellipse([ex * S, ey * S, (ex + 3) * S, (ey + 3) * S], fill=rng.randint(150, 226))
    for _ in range(160):
        ex = rng.choice([rng.randint(x0, x0 + 14), rng.randint(x1 - 14, x1)])
        ey = rng.randint(y0, y1)
        hd.ellipse([ex * S, ey * S, (ex + 3) * S, (ey + 3) * S], fill=rng.randint(150, 226))
    holes = holes.filter(ImageFilter.GaussianBlur(2 * S))
    layer.putalpha(ImageChops.multiply(layer.getchannel("A"), holes))
    return done(layer)


# ══════════════════════════════════════════════════════════════════════
# E　接地
# ══════════════════════════════════════════════════════════════════════
def logo_e() -> Image.Image:
    img = canvas()
    d = ImageDraw.Draw(img)
    # 支架
    ln(d, (620, 420), (980, 420), 8)
    d.polygon([(800 * S, 420 * S), (770 * S, 372 * S), (830 * S, 372 * S)], fill=INK)
    # 垂线
    ln(d, (800, 420), (800, 980), 4)
    # 铅锤
    d.polygon([(716 * S, 958 * S), (884 * S, 958 * S), (846 * S, 1136 * S),
               (754 * S, 1136 * S)], outline=INK, width=int(7 * S))
    ln(d, (800, 958), (800, 1136), 3)
    # 地面
    ln(d, (400, 1210), (1200, 1210), 8)
    for k in range(11):
        x = 420 + k * 76
        ln(d, (x, 1210), (x, 1210 - (26 if k % 2 == 0 else 14)), 3)
    # 地面下的接地斜线
    for k in range(20):
        x = 420 + k * 40
        ln(d, (x, 1210), (x - 26, 1210 + 26), 3, INK_SOFT)
    # 地面下的虚线（接地）
    dashed(d, (800, 1236), (800, 1370), 4, 14, 12, INK_SOFT)
    # 外框
    dashed(d, (300, 300), (1300, 300), 3, 10, 10, INK_SOFT)
    dashed(d, (300, 1340), (1300, 1340), 3, 10, 10, INK_SOFT)
    dashed(d, (300, 300), (300, 1340), 3, 10, 10, INK_SOFT)
    dashed(d, (1300, 300), (1300, 1340), 3, 10, 10, INK_SOFT)
    return done(img)


# ══════════════════════════════════════════════════════════════════════
# F　缺格
# ══════════════════════════════════════════════════════════════════════
def logo_f() -> Image.Image:
    img = canvas()
    d = ImageDraw.Draw(img)
    cell, gap = 150, 26
    total = cell * 4 + gap * 3
    x0 = 800 - total // 2
    y0 = 800 - total // 2
    for r in range(4):
        for c in range(4):
            cx0 = x0 + c * (cell + gap)
            cy0 = y0 + r * (cell + gap)
            if (r, c) == (2, 2):
                f = font(F_SANS, 90 * S)
                d.text(((cx0 + cell / 2) * S, (cy0 + cell / 2) * S), "×", font=f,
                       fill=INK, anchor="mm")
                continue
            if (r, c) == (1, 1):
                d.rectangle([cx0 * S, cy0 * S, (cx0 + cell) * S, (cy0 + cell) * S], fill=INK)
                continue
            rect(d, cx0, cy0, cx0 + cell, cy0 + cell, 4)
    return done(img)


# ══════════════════════════════════════════════════════════════════════
# 方案对照表
# ══════════════════════════════════════════════════════════════════════
def sheet(logos: dict[str, Image.Image]) -> Image.Image:
    W, H = 2400, 1930
    img = Image.new("RGB", (W, H), PAPER)
    d = ImageDraw.Draw(img, "RGBA")

    for gx in range(0, W, 40):
        d.line([(gx, 0), (gx, H)], fill=(0, 0, 0, 10))
    for gy in range(0, H, 40):
        d.line([(0, gy), (W, gy)], fill=(0, 0, 0, 10))

    d.text((110, 96), "格物院 · 标识方案", font=font(F_SONG, 62), fill=(24, 26, 30))
    d.text((112, 176), "THE COLLEGE OF THINGS  —  SIX MARKS", font=font(F_MONO, 24),
           fill=(70, 74, 80))
    d.line([(110, 224), (W - 110, 224)], fill=(20, 22, 26, 90), width=2)

    notes = {
        "A": ("方格与标本", "九格里少一格：标本在中央，000 不在场。"),
        "B": ("卡尺", "量具本身：两爪之间的东西就是研究对象。"),
        "C": ("目镜", "仪器视野：刻度、准星、四角取景框。"),
        "D": ("印章", "衙门的一侧：公文、封条、可盖章。"),
        "E": ("接地", "院训的图形化：垂线与地面，接地才可信。"),
        "F": ("缺格", "最抽象的一版：一个网格，缺一格，其余照旧。"),
    }

    tw, th = 700, 620
    for i, (key, logo) in enumerate(logos.items()):
        col, row = i % 3, i // 3
        x = 110 + col * (tw + 40)
        y = 280 + row * (th + 30)

        d.rounded_rectangle([x, y, x + tw, y + th], radius=6, fill=(250, 246, 238, 255),
                            outline=(20, 22, 26, 60), width=2)
        thumb = logo.resize((440, 440), Image.LANCZOS)
        img.paste(thumb, (x + 130, y + 34), thumb)

        name, note = notes[key]
        d.text((x + 34, y + 500), key, font=font(F_MONO, 34), fill=(20, 22, 26))
        d.text((x + 82, y + 496), name, font=font(F_SANS, 32), fill=(20, 22, 26))
        d.text((x + 34, y + 546), note, font=font(F_SANS, 21), fill=(84, 86, 90))

    # 缩略检验：小尺寸还认得出吗
    d.text((110, H - 336), "缩略检验　56 px / 28 px", font=font(F_SANS, 22), fill=(84, 86, 90))
    for i, (key, logo) in enumerate(logos.items()):
        bx = 110 + i * 190
        small = logo.resize((56, 56), Image.LANCZOS)
        img.paste(small, (bx, H - 296), small)
        tiny = logo.resize((28, 28), Image.LANCZOS)
        img.paste(tiny, (bx + 78, H - 282), tiny)
        d.text((bx + 116, H - 288), key, font=font(F_MONO, 22), fill=(84, 86, 90))

    d.line([(110, H - 176), (W - 110, H - 176)], fill=(20, 22, 26, 70), width=1)
    d.text((110, H - 154), "院训：先测，再信。", font=font(F_SONG, 30), fill=(24, 26, 30))
    d.text((110, H - 106), "凡不可接地的，皆不可信。", font=font(F_SANS, 22), fill=(84, 86, 90))
    d.text((W - 460, H - 106), "RRS", font=font(F_MONO, 22), fill=(84, 86, 90))
    d.text((W - 390, H - 108), "格-000", font=font(F_SANS, 22), fill=(84, 86, 90))

    # 纸纹
    noise = Image.effect_noise((W, H), 12).convert("L").filter(ImageFilter.GaussianBlur(1))
    img = ImageChops.multiply(img, Image.merge("RGB", (noise, noise, noise)).point(lambda v: 200 + v // 4))
    return img


def main() -> None:
    os.makedirs(OUT, exist_ok=True)
    logos = {
        "A": logo_a(),
        "B": logo_b(),
        "C": logo_c(),
        "D": logo_d(),
        "E": logo_e(),
        "F": logo_f(),
    }
    names = {
        "A": "assay_a_grid.png",
        "B": "assay_b_caliper.png",
        "C": "assay_c_reticle.png",
        "D": "assay_d_seal.png",
        "E": "assay_e_plumb.png",
        "F": "assay_f_missing.png",
    }
    for k, im in logos.items():
        p = os.path.join(OUT, names[k])
        im.save(p, optimize=True)
        small = im.resize((64, 64), Image.LANCZOS)
        small.save(os.path.join(OUT, names[k].replace(".png", "_64.png")), optimize=True)
        print(p, im.size)

    sh = sheet(logos)
    p = os.path.join(OUT, "assay_sheet.png")
    sh.save(p, optimize=True)
    print(p, sh.size)


if __name__ == "__main__":
    main()
