"""把 tools/gui/emblem_gewuyuan.svg 的几何烘成 GUI 贴图。

SVG 里没有渐变、没有滤镜，只有圆 / 六边形 / 直线，所以这里直接按坐标重画，
不引第三方 SVG 渲染器。绘制时按 4× 超采样再 LANCZOS 缩小，得到带抗锯齿的小图。

用法（仓库根目录）：
    python tools/gui/gen_emblem.py [尺寸] [输出路径]
默认烘 44px 到 assets/rotten_ruins/textures/gui/index_query/emblem_gewuyuan.png，
也就是界面里 1:1 贴出的尺寸。改大小时记得同步 IndexQueryScreen.EMBLEM_SIZE。
"""
from PIL import Image, ImageDraw
import math
import os
import sys

SIZE_FINAL = int(sys.argv[1]) if len(sys.argv) > 1 else 44
OUT = sys.argv[2] if len(sys.argv) > 2 else (
    "src/main/resources/assets/rotten_ruins/textures/gui/index_query/emblem_gewuyuan.png")

SUPERSAMPLE = 4
SIZE = SIZE_FINAL * SUPERSAMPLE
K = SIZE / 1600.0           # viewBox 1600 → 画布
CX = CY = SIZE / 2.0

DISC = (0x14, 0x16, 0x1A, 0xFF)   # 外盘 #14161A
INK = (0xED, 0xE7, 0xDA, 0xFF)    # 纹样 #EDE7DA

img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
draw = ImageDraw.Draw(img)

# 外盘：实心圆 r=700
r_disc = 700 * K
draw.ellipse([CX - r_disc, CY - r_disc, CX + r_disc, CY + r_disc], fill=DISC)

# 正六边形：外接圆半径 570，从正上方开始顺时针，描边 34
hexagon = [(CX + math.cos(math.radians(-90 + i * 60)) * 570 * K,
            CY + math.sin(math.radians(-90 + i * 60)) * 570 * K) for i in range(6)]
hexagon.append(hexagon[0])
draw.line(hexagon, fill=INK, width=round(34 * K), joint="curve")

# 内切圆：r=386，描边 26
r_inner = 386 * K
draw.ellipse([CX - r_inner, CY - r_inner, CX + r_inner, CY + r_inner],
             outline=INK, width=round(26 * K))

# 六向刻度：r 400 → 550，描边 30
for i in range(6):
    a = math.radians(-90 + i * 60)
    draw.line([(CX + math.cos(a) * 400 * K, CY + math.sin(a) * 400 * K),
               (CX + math.cos(a) * 550 * K, CY + math.sin(a) * 550 * K)],
              fill=INK, width=round(30 * K))

# 中心实点：r=88
r_dot = 88 * K
draw.ellipse([CX - r_dot, CY - r_dot, CX + r_dot, CY + r_dot], fill=INK)

img = img.resize((SIZE_FINAL, SIZE_FINAL), Image.LANCZOS)
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print("saved", OUT, img.size)
