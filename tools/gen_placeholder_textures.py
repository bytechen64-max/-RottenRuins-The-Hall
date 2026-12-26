# -*- coding: utf-8 -*-
"""生成两套盔甲层 / 物品图标 / 三本学识书的占位贴图。

UV 安全策略：
  原版 diamond_layer_* 与 netherite_layer_* 的 alpha 覆盖并不相同
  （layer_1: 632 / 699 / 并集 713；layer_2: 280 / 272 / 并集 280），
  所以 alpha 取两者的**并集**，避免任何部位渲染缺失。
"""
import sys, zipfile, io
from pathlib import Path
import numpy as np
from PIL import Image

sys.stdout.reconfigure(encoding='utf-8')
ROOT = Path('.')
JAR = next(Path('build/fg_cache/mcp/1.20.1-20230612.114412/joined').rglob('downloadClient/client.jar'))
TEX = ROOT / 'src/main/resources/assets/rotten_ruins/textures'
PREVIEW = ROOT / 'build/preview'
PREVIEW.mkdir(parents=True, exist_ok=True)

PALETTE = {
    'dreamlike':    ((58, 44, 104),  (226, 214, 252)),
    'crude_living': ((74, 24, 28),   (226, 140, 122)),
    'knowledge_mortal':   ((46, 112, 60),  (245, 224, 90)),
    'knowledge_infernal': ((130, 20, 20),  (255, 110, 80)),
    'knowledge_end':      ((52, 16, 64),   (196, 140, 255)),
}

def load(rel):
    with zipfile.ZipFile(JAR) as z:
        return np.array(Image.open(io.BytesIO(z.read('assets/minecraft/textures/' + rel))).convert('RGBA'))

def luminance(a):
    return a[:, :, :3] @ np.array([0.299, 0.587, 0.114], np.float32)

def build(sources, dark, light, grid=None):
    """sources: 原版 RGBA 数组列表，alpha 取并集，亮度优先靠前的源。"""
    masks = [s[:, :, 3] > 8 for s in sources]
    union = np.logical_or.reduce(masks)
    lums = [np.where(m, luminance(s), np.nan) for s, m in zip(sources, masks)]
    stacked = np.stack(lums)
    # 逐个像素取第一个非 nan 的亮度
    lum = np.full(union.shape, np.nan, np.float32)
    for layer in stacked:
        lum = np.where(np.isnan(lum), layer, lum)
    vals = lum[union]
    lo, hi = float(np.nanmin(vals)), float(np.nanmax(vals))
    t = (lum - lo) / max(1e-6, hi - lo)
    t = np.where(np.isnan(t), 0.5, t)
    t = 0.18 + 0.82 * t
    d = np.array(dark, np.float32)
    l = np.array(light, np.float32)
    rgb = d[None, None, :] + (l - d)[None, None, :] * t[:, :, None]
    if grid:
        h, w = union.shape
        lines = np.zeros((h, w), bool)
        lines[::grid, :] = True
        lines[:, ::grid] = True
        rgb[lines & union] *= 0.70
    out = np.zeros((*union.shape, 4), np.uint8)
    out[:, :, :3] = np.clip(rgb, 0, 255).astype(np.uint8)
    out[:, :, 3] = np.where(union, 255, 0).astype(np.uint8)
    return Image.fromarray(out, 'RGBA')

made = []
for mat in ('dreamlike', 'crude_living'):
    for layer in (1, 2):
        srcs = [load(f'models/armor/diamond_layer_{layer}.png'),
                load(f'models/armor/netherite_layer_{layer}.png')]
        img = build(srcs, *PALETTE[mat], grid=8)
        dst = TEX / f'models/armor/{mat}_layer_{layer}.png'
        img.save(dst)
        made.append((dst, img))
        print(f'wrote {dst.as_posix()}  ({img.width}x{img.height})')

# 物品图标：用各自的对应原版
icons = [(('diamond', m), m, p) for m in ('dreamlike',) for p in ('helmet', 'chestplate', 'leggings', 'boots')]
icons += [(('netherite', m), m, p) for m in ('crude_living',) for p in ('helmet', 'chestplate', 'leggings', 'boots')]
for (vsrc, mat), _, piece in icons:
    srcs = [load(f'item/{vsrc}_{piece}.png'),
            load(f'item/{"netherite" if vsrc == "diamond" else "diamond"}_{piece}.png')]
    img = build(srcs, *PALETTE[mat])
    dst = TEX / f'item/{mat}_{piece}.png'
    img.save(dst)
    made.append((dst, img))
    print(f'wrote {dst.as_posix()}  ({img.width}x{img.height})')

for name, vsrc in [('knowledge_mortal', 'book'),
                   ('knowledge_infernal', 'enchanted_book'),
                   ('knowledge_end', 'knowledge_book')]:
    img = build([load(f'item/{vsrc}.png')], *PALETTE[name])
    dst = TEX / f'item/{name}.png'
    img.save(dst)
    made.append((dst, img))
    print(f'wrote {dst.as_posix()}  ({img.width}x{img.height})')

# ——— 预览：8x 放大 + 棋盘底 ———
SCALE = 8
PAD = 14
tiles = [(p.name, im.resize((im.width * SCALE, im.height * SCALE), Image.NEAREST)) for p, im in made]
cols = 4
rows = (len(tiles) + cols - 1) // cols
cw = max(t.width for _, t in tiles) + PAD
ch = max(t.height for _, t in tiles) + PAD
sheet = Image.new('RGBA', (cols * cw + PAD, rows * ch + PAD), (26, 26, 30, 255))
for i, (_, t) in enumerate(tiles):
    cx = PAD + (i % cols) * cw
    cy = PAD + (i // cols) * ch
    cell = Image.new('RGBA', (t.width, t.height), (0, 0, 0, 0))
    for y in range(0, t.height, 16):
        for x in range(0, t.width, 16):
            shade = 62 if (x // 16 + y // 16) % 2 == 0 else 46
            cell.paste((shade, shade, shade, 255), (x, y, min(x + 16, t.width), min(y + 16, t.height)))
    cell.alpha_composite(t)
    sheet.alpha_composite(cell, (cx, cy))
sheet.convert('RGB').save(PREVIEW / 'placeholder-preview.png')
print(f'\npreview -> build/preview/placeholder-preview.png ({sheet.width}x{sheet.height})')
