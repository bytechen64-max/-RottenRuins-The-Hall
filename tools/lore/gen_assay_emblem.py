#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""格物院 · 中心对称徽记（六案）。

参照的是这一类符号：基金会、辐射三叶、生物危害——圆形、粗轮廓、
三/四/六/八重旋转对称、没有文字、缩到 32 px 仍可辨。

每个方案出两张：ink（墨色描线，透明底）与 inverse（黑盘白纹）。
另出一张对照表（含 56/28 px 缩略检验）。

只依赖 Pillow。
"""

from __future__ import annotations

import math
import os

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

OUT = os.path.join("docs", "世界观", "images", "标识")
S = 2
SZ = 1600
P = SZ * S
C = P // 2

INK = (20, 22, 26, 255)
PAPER = (237, 231, 218, 255)
RED = (139, 30, 45, 255)

F_SONG = "C:/Windows/Fonts/simsun.ttc"
F_SANS = "C:/Windows/Fonts/msyh.ttc"
F_MONO = "C:/Windows/Fonts/consola.ttf"


def font(path: str, size: int):
    return ImageFont.truetype(path, size)


def canvas(color=(0, 0, 0, 0)):
    return Image.new("RGBA", (P, P), color)


def done(img):
    return img.resize((SZ, SZ), Image.LANCZOS)


def disc(d, r, fill, cx=800, cy=800):
    d.ellipse([(cx - r) * S, (cy - r) * S, (cx + r) * S, (cy + r) * S], fill=fill)


def ring(d, r, w, fill, cx=800, cy=800):
    d.ellipse([(cx - r) * S, (cy - r) * S, (cx + r) * S, (cy + r) * S],
              outline=fill, width=int(w * S))


def bar(d, x0, y0, x1, y1, w, fill):
    d.line([(x0 * S, y0 * S), (x1 * S, y1 * S)], fill=fill, width=int(w * S))


def sq(d, cx, cy, half, w, fill):
    d.rectangle([(cx - half) * S, (cy - half) * S, (cx + half) * S, (cy + half) * S],
                outline=fill, width=int(w * S))


def polysq(d, cx, cy, half, ang, w, fill):
    """旋转的正方形轮廓。"""
    pts = []
    for k in range(4):
        a = ang + k * math.pi / 2 + math.pi / 4
        pts.append(((cx + math.cos(a) * half * 1.41421) * S,
                    (cy + math.sin(a) * half * 1.41421) * S))
    d.line(pts + [pts[0]], fill=fill, width=int(w * S), joint="curve")


# ══════════════════════════════════════════════════════════════════════
# 1 三向格：三条臂 + 方形套环
# ══════════════════════════════════════════════════════════════════════
def emblem_1(d, col):
    disc(d, 96, col)
    for k in range(3):
        a = -math.pi / 2 + k * math.tau / 3
        bar(d, 800 + math.cos(a) * 70, 800 + math.sin(a) * 70,
            800 + math.cos(a) * 330, 800 + math.sin(a) * 330, 64, col)
        polysq(d, 800 + math.cos(a) * 452, 800 + math.sin(a) * 452, 132, a, 58, col)
    ring(d, 596, 26, col)


# ══════════════════════════════════════════════════════════════════════
# 2 准星
# ══════════════════════════════════════════════════════════════════════
def emblem_2(d, col):
    ring(d, 540, 84, col)
    ring(d, 392, 30, col)
    for k in range(4):
        a = k * math.pi / 2
        bar(d, 800 + math.cos(a) * 392, 800 + math.sin(a) * 392,
            800 + math.cos(a) * 540, 800 + math.sin(a) * 540, 62, col)
    d.rectangle([(800 - 92) * S, (800 - 92) * S, (800 + 92) * S, (800 + 92) * S], fill=col)
    ring(d, 196, 24, col)


# ══════════════════════════════════════════════════════════════════════
# 3 接地三足
# ══════════════════════════════════════════════════════════════════════
def emblem_3(d, col):
    disc(d, 104, col)
    for k in range(3):
        a = -math.pi / 2 + k * math.tau / 3
        ex, ey = 800 + math.cos(a) * 430, 800 + math.sin(a) * 430
        bar(d, 800 + math.cos(a) * 90, 800 + math.sin(a) * 90, ex, ey, 70, col)
        # 足底横杆
        pa = a + math.pi / 2
        bar(d, ex - math.cos(pa) * 120, ey - math.sin(pa) * 120,
            ex + math.cos(pa) * 120, ey + math.sin(pa) * 120, 46, col)
    ring(d, 600, 26, col)


# ══════════════════════════════════════════════════════════════════════
# 4 缺格八环
# ══════════════════════════════════════════════════════════════════════
def emblem_4(d, col):
    for k in range(8):
        a = -math.pi / 2 + k * math.tau / 8
        r = 372 + (70 if k == 0 else 0)
        cx, cy = 800 + math.cos(a) * r, 800 + math.sin(a) * r
        if k == 0:
            d.rectangle([(cx - 96) * S, (cy - 96) * S, (cx + 96) * S, (cy + 96) * S], fill=col)
        else:
            polysq(d, cx, cy, 96, a, 30, col)
    sq(d, 800, 800, 78, 26, col)


# ══════════════════════════════════════════════════════════════════════
# 5 六分
# ══════════════════════════════════════════════════════════════════════
def emblem_5(d, col):
    hexp = []
    for k in range(6):
        a = -math.pi / 2 + k * math.tau / 6
        hexp.append((800 + math.cos(a) * 570, 800 + math.sin(a) * 570))
    d.line([(x * S, y * S) for x, y in hexp] + [(hexp[0][0] * S, hexp[0][1] * S)],
           fill=col, width=int(34 * S), joint="curve")
    ring(d, 386, 26, col)
    for k in range(6):
        a = -math.pi / 2 + k * math.tau / 6
        bar(d, 800 + math.cos(a) * 386, 800 + math.sin(a) * 386,
            800 + math.cos(a) * 552, 800 + math.sin(a) * 552, 30, col)
    disc(d, 88, col)


# ══════════════════════════════════════════════════════════════════════
# 6 回字
# ══════════════════════════════════════════════════════════════════════
def emblem_6(d, col):
    for half, w in ((566, 40), (404, 30), (248, 24)):
        sq(d, 800, 800, half, w, col)
    for k in range(4):
        a = math.pi / 4 + k * math.pi / 2
        bar(d, 800 + math.cos(a) * 300, 800 + math.sin(a) * 300,
            800 + math.cos(a) * 512, 800 + math.sin(a) * 512, 38, col)
    disc(d, 72, col)


EMBLEMS = {
    "1": ("三向格", emblem_1),
    "2": ("准星", emblem_2),
    "3": ("接地三足", emblem_3),
    "4": ("缺格八环", emblem_4),
    "5": ("六分", emblem_5),
    "6": ("回字", emblem_6),
}


def render(fn, inverse: bool) -> Image.Image:
    if not inverse:
        img = canvas()
        fn(ImageDraw.Draw(img), INK)
        return done(img)
    img = canvas()
    d = ImageDraw.Draw(img)
    disc(d, 700, INK)
    fn(d, PAPER)
    return done(img)


def sheet(items: dict[str, tuple[Image.Image, Image.Image]]) -> Image.Image:
    W, H = 2400, 1980
    img = Image.new("RGB", (W, H), PAPER)
    d = ImageDraw.Draw(img, "RGBA")

    for gx in range(0, W, 40):
        d.line([(gx, 0), (gx, H)], fill=(0, 0, 0, 9))
    for gy in range(0, H, 40):
        d.line([(0, gy), (W, gy)], fill=(0, 0, 0, 9))

    d.text((110, 92), "格物院 · 徽记", font=font(F_SONG, 64), fill=(24, 26, 30))
    d.text((112, 176), "THE COLLEGE OF THINGS  —  CENTRALLY SYMMETRIC MARKS",
           font=font(F_MONO, 22), fill=(70, 74, 80))
    d.line([(110, 224), (W - 110, 224)], fill=(20, 22, 26, 90), width=2)

    tw, th = 700, 660
    for i, (key, (name, ink, neg)) in enumerate(items.items()):
        col, row = i % 3, i // 3
        x = 110 + col * (tw + 40)
        y = 268 + row * (th + 24)

        d.rounded_rectangle([x, y, x + tw, y + th], radius=4, fill=(250, 246, 238, 255),
                            outline=(20, 22, 26, 55), width=2)
        big = ink.resize((400, 400), Image.LANCZOS)
        img.paste(big, (x + 60, y + 40), big)
        small = neg.resize((180, 180), Image.LANCZOS)
        img.paste(small, (x + 470, y + 250), small)
        d.text((x + 470, y + 440), "反白", font=font(F_SANS, 20), fill=(110, 112, 116))

        d.text((x + 40, y + 470), key, font=font(F_MONO, 34), fill=(20, 22, 26))
        d.text((x + 86, y + 466), name, font=font(F_SANS, 34), fill=(20, 22, 26))

        # 小尺寸检验
        for j, (sz, label) in enumerate(((56, "56"), (28, "28"), (16, "16"))):
            t = ink.resize((sz, sz), Image.LANCZOS)
            img.paste(t, (x + 40 + j * 86, y + 540), t)
        d.text((x + 300, y + 552), "尺寸检验", font=font(F_SANS, 20), fill=(110, 112, 116))

    d.line([(110, H - 200), (W - 110, H - 200)], fill=(20, 22, 26, 70), width=1)
    d.text((110, H - 176), "院训：先测，再信。　凡不可接地的，皆不可信。",
           font=font(F_SONG, 30), fill=(24, 26, 30))
    d.text((110, H - 118), "六案均为旋转对称：3 / 4 / 6 / 8 重；无文字、无渐层，仅黑白两值。",
           font=font(F_SANS, 22), fill=(84, 86, 90))
    d.text((W - 300, H - 118), "RRS", font=font(F_MONO, 22), fill=(84, 86, 90))
    d.text((W - 232, H - 120), "格-000", font=font(F_SANS, 22), fill=(84, 86, 90))

    noise = Image.effect_noise((W, H), 10).convert("L").filter(ImageFilter.GaussianBlur(1))
    img = ImageChops.multiply(img, Image.merge("RGB", (noise, noise, noise)).point(lambda v: 205 + v // 4))
    return img


def main() -> None:
    os.makedirs(OUT, exist_ok=True)
    items = {}
    for key, (name, fn) in EMBLEMS.items():
        ink = render(fn, False)
        neg = render(fn, True)
        ink.save(os.path.join(OUT, f"emblem_{key}_ink.png"), optimize=True)
        neg.save(os.path.join(OUT, f"emblem_{key}_inv.png"), optimize=True)
        small = ink.resize((64, 64), Image.LANCZOS)
        small.save(os.path.join(OUT, f"emblem_{key}_64.png"), optimize=True)
        items[key] = (name, ink, neg)
        print(f"emblem_{key}  {name}")

    sh = sheet(items)
    p = os.path.join(OUT, "emblem_sheet.png")
    sh.save(p, optimize=True)
    print(p, sh.size)


if __name__ == "__main__":
    main()
