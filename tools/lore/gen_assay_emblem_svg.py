#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""格物院 · 五号徽记「六分」的矢量版（SVG）。

几何与栅格版（emblem_5_*.png）逐点一致，只是改成可缩放的矢量描述：
外盘 r=700，六边形外接圆 r=570，内圆 r=386，六向刻度 386→552，中心 r=88。

输出两份：
  emblem_5_inv.svg  反白（黑盘白纹）——本次指定的版本
  emblem_5_ink.svg  墨线（透明底深色纹）

只依赖标准库。
"""

from __future__ import annotations

import math
import os

OUT = os.path.join("docs", "世界观", "images", "标识")

INK = "#14161A"
PAPER = "#EDE7DA"

CX = CY = 800.0

PLATE_R = 700.0     # 外盘半径
HEX_R = 570.0       # 六边形外接圆
INNER_R = 386.0     # 内圆
TICK_OUT = 552.0    # 刻度外端
CORE_R = 88.0       # 中心实心圆

W_HEX = 34.0        # 六边形线宽
W_RING = 26.0       # 内圆线宽
W_TICK = 30.0       # 刻度线宽


def hex_points(r: float) -> str:
    """顶点朝上的正六边形；返回 SVG points 字符串。"""
    pts = []
    for k in range(6):
        a = -math.pi / 2 + k * math.tau / 6
        pts.append(f"{CX + math.cos(a) * r:.2f},{CY + math.sin(a) * r:.2f}")
    return " ".join(pts)


def ticks() -> str:
    out = []
    for k in range(6):
        a = -math.pi / 2 + k * math.tau / 6
        x1, y1 = CX + math.cos(a) * INNER_R, CY + math.sin(a) * INNER_R
        x2, y2 = CX + math.cos(a) * TICK_OUT, CY + math.sin(a) * TICK_OUT
        out.append(f'      <line x1="{x1:.2f}" y1="{y1:.2f}" x2="{x2:.2f}" y2="{y2:.2f}" '
                   f'stroke-width="{W_TICK:g}"/>')
    return "\n".join(out)


def svg(inverse: bool) -> str:
    plate = INK if inverse else "none"
    mark = PAPER if inverse else INK
    title = "格物院 · 六分" + ("（反白）" if inverse else "（墨线）")
    desc = ("正六边形 + 内切圆 + 六向刻度 + 中心实点；六重旋转对称。"
            "外盘为实心圆，纹样仅用单色。")
    return f"""<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg"
     viewBox="0 0 1600 1600" width="1600" height="1600"
     shape-rendering="geometricPrecision">
  <title>{title}</title>
  <desc>{desc}</desc>

  <!-- 外盘 -->
  <circle cx="{CX:g}" cy="{CY:g}" r="{PLATE_R:g}" fill="{plate}"/>

  <!-- 纹样：六边形 / 内圆 / 六向刻度 -->
  <g fill="none" stroke="{mark}" stroke-linejoin="round" stroke-linecap="butt">
      <polygon points="{hex_points(HEX_R)}" stroke-width="{W_HEX:g}"/>
      <circle cx="{CX:g}" cy="{CY:g}" r="{INNER_R:g}" stroke-width="{W_RING:g}"/>
{ticks()}
  </g>

  <!-- 中心实点 -->
  <circle cx="{CX:g}" cy="{CY:g}" r="{CORE_R:g}" fill="{mark}"/>
</svg>
"""


def main() -> None:
    os.makedirs(OUT, exist_ok=True)
    for inverse, name in ((True, "emblem_5_inv.svg"), (False, "emblem_5_ink.svg")):
        path = os.path.join(OUT, name)
        with open(path, "w", encoding="utf-8", newline="\n") as fh:
            fh.write(svg(inverse))
        print(path, os.path.getsize(path), "bytes")
    print("hex:", hex_points(HEX_R))


if __name__ == "__main__":
    main()
