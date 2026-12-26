"""Generate the A1 satin silver creative inventory. Requires Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw

GUI = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/rotten_ruins/textures/gui'
OUT = GUI / 'creative_inventory'
INK, STEEL, RIM = '#2b3849', '#586e83', '#8fa4b6'
SILVER, PEARL, SNOW = '#b7c6d2', '#dbe2e8', '#fbfeff'
DEEP, SEA, ICE, GLINT = '#245b6b', '#3196a6', '#65deda', '#c7fffa'
COLORS = dict(zip('ksrmpwdbih', (INK, STEEL, RIM, SILVER, PEARL, SNOW, DEEP, SEA, ICE, GLINT)))
JEWEL = [
    '....s....',
    '...dhd...',
    '..dhwid..',
    '.dhwhibd.',
    'shiihibdk',
    '.dbiibdk.',
    '..dbbdk..',
    '...kdk...',
    '....k....',
]


def stamp(d, x, y, pattern, direction=1, vertical=1):
    for v, line in enumerate(pattern):
        for u, symbol in enumerate(line):
            if symbol != '.':
                d.point((x + u*direction, y + v*vertical), COLORS[symbol])


def rect(d, x, y, w, h, color, cut=0):
    for i in range(h):
        n = max(0, cut - min(i, h-1-i))
        d.line((x+n, y+i, x+w-1-n, y+i), color)


def bevel(d, x, y, w, h, face, light, dark):
    rect(d, x, y, w, h, face)
    d.line((x, y+h-2, x, y, x+w-2, y), light)
    d.line((x+1, y+h-1, x+w-1, y+h-1, x+w-1, y+1), dark)


def casing(d):
    for i, color in enumerate((INK, STEEL, RIM, SILVER, PEARL)):
        rect(d, i, i, 195-2*i, 136-2*i, color, max(1, 4-i))
    d.line((1, 131, 1, 4, 4, 1, 190, 1), SNOW)
    d.line((3, 130, 3, 5, 5, 3, 189, 3), '#ebf2f6')
    d.line((4, 131, 190, 131, 190, 4), '#c6d2dd')
    for x, s in ((0, 1), (194, -1)):
        for y, t in ((0, 1), (135, -1)):
            stamp(d, x+s, y+t, ['..ssrr', '.swwr', 'swrs', 'sws', 'rr', 'r'], s, t)
    for x, w in ((18, 8), (28, 2), (66, 29), (98, 4), (157, 14)):
        rect(d, x, 2, w, 1, '#e4eff4')
        rect(d, 195-x-w, 133, w, 1, '#bfceda')
    for s in (-1, 1):
        stamp(d, 180+3*s, 8, ['.rrrrr', 'swwws.', 'sssr..', '.rw...'], s)
    stamp(d, 176, 6, JEWEL)


def background():
    im = Image.new('RGBA', (256, 256))
    d = ImageDraw.Draw(im)
    casing(d)
    for y, h in ((16, 92), (110, 20)):
        rect(d, 7, y, 164, h, RIM, 1)
    # Nine columns, five storage rows and the player hotbar.
    for y in (17, 35, 53, 71, 89, 111):
        for x in range(8, 170, 18):
            bevel(d, x, y, 18, 18, '#999fa6', '#637282', '#f1f6fa')
            d.line((x+1, y+16, x+1, y+1, x+16, y+1), '#828d99')
            d.line((x+2, y+16, x+16, y+16, x+16, y+2), '#a9b3bc')
    d.line((8, 109, 169, 109), SNOW)
    bevel(d, 174, 17, 14, 113, '#c4d0da', RIM, SNOW)
    rect(d, 178, 19, 6, 109, SNOW, 2)
    rect(d, 178, 19, 5, 108, STEEL, 2)
    rect(d, 179, 20, 3, 106, '#91a7b9', 1)
    rect(d, 180, 21, 1, 104, '#a6b9c9')
    for y in range(24, 126, 12):
        d.point((180, y), SNOW)
    return im


def dividers():
    im = Image.new('RGBA', (256, 256))
    d = ImageDraw.Draw(im)
    rect(d, 0, 0, 162, 18, PEARL)
    rect(d, 0, 0, 162, 1, SNOW)
    rect(d, 0, 14, 162, 2, '#cdd8e0')
    rect(d, 0, 16, 162, 1, RIM)
    rect(d, 0, 17, 162, 1, SNOW)
    for x, s in ((0, 1), (161, -1)):
        d.line((x+s*8, 8, x+s*32, 8), RIM)
        d.line((x+s*8, 9, x+s*32, 9), SNOW)
        stamp(d, x+s*29, 7, ['.r.', 'sbs', '.w.'], s)
        stamp(d, x+s, 4, JEWEL, s)
    return im


def tabs():
    im = Image.new('RGBA', (256, 256))
    for active in (False, True):
        tab = Image.new('RGBA', (26, 32))
        t = ImageDraw.Draw(tab)
        for i, color in enumerate((INK, STEEL, SILVER, PEARL if active else SILVER)):
            rect(t, i, i, 26-i*2, 36, color, 4-i)
        t.line((1, 30, 1, 4, 4, 1, 21, 1), SNOW)
        for x, s in ((2, 1), (23, -1)):
            stamp(t, x, 3, ['.rrr', 'rwws', 'rs..'], s)
        if active:
            rect(t, 6, 3, 14, 3, DEEP, 1)
            rect(t, 7, 4, 12, 1, ICE)
            stamp(t, 10, 3, ['.ssss.', 'sihhis', '.dbbd.', '..dd..'])
        bottom = tab.transpose(Image.Transpose.FLIP_TOP_BOTTOM)
        for col in range(7):
            im.paste(tab, (col*26, 32*active))
            im.paste(bottom, (col*26, 64+32*active))
    d = ImageDraw.Draw(im)
    for x in (232, 244):
        rect(d, x, 0, 12, 15, INK, 1)
        bevel(d, x+1, 1, 10, 13, PEARL if x == 232 else SILVER, SNOW, STEEL)
        if x == 244:
            rect(d, x+3, 7, 6, 1, RIM)
        else:
            for y in (4, 7, 10):
                rect(d, x+3, y, 6, 1, DEEP)
                rect(d, x+3, y+1, 6, 1, SNOW)
    return im


if __name__ == '__main__':
    OUT.mkdir(parents=True, exist_ok=True)
    buttons = tabs()
    background().save(OUT / 'tab_items.png')
    buttons.save(OUT / 'tabs.png')
    dividers().save(OUT / 'dividers.png')
