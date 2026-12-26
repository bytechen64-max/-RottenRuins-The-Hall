"""Draw the four optional Forge 1.20.1 GUI atlas sets next to this file."""
from pathlib import Path
from typing import NamedTuple
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent


class Palette(NamedTuple):
    ink: str
    edge: str
    shadow: str
    face: str
    light: str
    well: str
    recess: str
    lip: str
    accent: str
    gem: str
    shine: str


def palette(colors):
    return Palette(*('#' + c for c in colors.split()))


STYLES = {
    'A': palette('273445 66798c 9eacb9 d5dce2 f9fcff 969da4 606d7d eef7ff 36556a 3faab3 adfff6'),
    'B': palette('442a29 875337 be8755 eed3a2 fff2cb b7a18a 856850 ffe8b7 762f38 b94442 ff9870'),
    'C': palette('233e35 547258 96b481 e4e9bf fff9d4 9cb4a1 6d8a79 eff9dc 39705a 6fa94e ddf780'),
    'D': palette('282341 534779 988dc8 d2ccf2 fbf4ff 8989ab 565a7e e7e3ff 443666 9764cc ffc5fd'),
}
GOLD, HONEY, SUN = '#b2773b', '#edb762', '#ffeb9f'


def atlas():
    return Image.new('RGBA', (256, 256))


def rect(d, x, y, w, h, color, cut=0):
    for i in range(h):
        n = max(0, cut - min(i, h-1-i))
        d.line((x+n, y+i, x+w-1-n, y+i), color)


def bevel(d, x, y, w, h, face, light, dark):
    rect(d, x, y, w, h, face)
    d.line((x, y+h-2, x, y, x+w-2, y), light)
    d.line((x+1, y+h-1, x+w-1, y+h-1, x+w-1, y+1), dark)


def gem(d, x, y, p):
    for r, color in [(3, p.ink), (2, p.gem)]:
        d.polygon([(x-r,y), (x,y-r), (x+r,y), (x,y+r)], color)
    d.line((x-1,y,x,y-1), p.shine)
    d.point((x,y+1), p.accent)
    d.point((x,y), p.light)


def star(d, x, y, color, center, r=2):
    d.line((x-r,y,x+r,y), color)
    d.line((x,y-r-1,x,y+r+1), color)
    d.point((x,y), center)


def sprig(d, x, y, sign, p):
    for dx, dy in [(0,0), (3,-2), (6,-3)]:
        u, v = x+dx*sign, y+dy
        d.line((u,v,u+3*sign,v-1), p.accent)
        d.line((u+sign,v-1,u,v-3), p.gem)
        d.point((u+sign,v-2), p.shadow)
        d.line((u+2*sign,v,u+4*sign,v), p.gem)


def frame(d, k, p, w, h):
    rect(d, 0, 0, w, h, p.ink, 3)
    rect(d, 1, 1, w-2, h-2, p.edge, 2)
    rect(d, 1, 1, w-3, h-4, p.light, 2)
    rect(d, 2, 2, w-4, h-5, p.shadow, 2)
    rect(d, 3, 3, w-6, h-7, p.face, 1)
    if k == 'A':
        d.line((4,2,w-5,2), p.light)
        for x in [2,w-5]:
            for y in [2,h-6]:
                rect(d, x, y, 3, 3, p.edge, 1)
                d.point((x+1,y+1), p.light)
    elif k == 'B':
        for x in (1,w-4):
            rect(d, x, 4, 3, h-8, p.edge)
            rect(d, x+1, 4, 1, h-8, p.shadow)
            for y in range(9,h-8,5):
                rect(d, x+1, y, 1, 2, p.light)
        for x,s in ((1,1),(w-2,-1)):
            for y,t in ((1,1),(h-2,-1)):
                for i,c in enumerate((GOLD, HONEY, SUN, GOLD)):
                    d.line((x+s*(i+1),y+t*i,x+s*(8-i),y+t*i), c)
                    d.line((x+s*i,y+t*(i+1),x+s*i,y+t*(8-i)), c)
                d.point((x+2*s,y+2*t), p.ink)
    elif k == 'C':
        for x in (1,w-4):
            rect(d, x, 5, 3, h-10, p.edge)
            for y in range(6,h-7,8):
                d.line((x,y,x+2,y+4,x,y+8), p.shadow)
                d.point((x,y+4), p.gem)
        rect(d, 5, h-4, w-10, 1, p.shadow)
    else:
        for x in (2,w-4):
            rect(d, x, 4, 2, h-8, p.accent)
            for y in (7, h//2, h-8):
                d.line((x,y-2,x,y+2), HONEY)
                d.point((x+1,y), SUN)
        for y in (2,h-4):
            rect(d, 4, y, w-8, 1, p.edge)
            for x in (6,w-7):
                d.line((x-2,y,x+2,y), HONEY)
                d.point((x,y+1), GOLD)


def slot(d, x, y, k, p, hot):
    if k == 'A':
        bevel(d, x, y, 18, 18, p.well, p.recess, p.light)
    elif k == 'B':
        rect(d, x, y, 18, 18, p.face)
        rect(d, x, y, 18, 18, p.lip, 1)
        rect(d, x, y, 17, 17, p.recess, 1)
        rect(d, x+1, y+1, 16, 16, p.well)
    elif k == 'C':
        rect(d, x, y, 18, 18, p.face)
        rect(d, x, y, 18, 18, p.lip, 2)
        rect(d, x, y, 17, 17, p.recess, 3)
        rect(d, x+1, y+1, 16, 16, p.well, 2)
        d.line((x+3,y+1,x+14,y+1), '#8ba38e')
    else:
        bevel(d, x, y, 18, 18, p.well, p.recess, p.lip)
        for dx,dy in ((1,1),(1,16),(16,1),(16,16)):
            d.point((x+dx,y+dy), p.recess)
    if hot:
        d.line((x+6,y-1,x+11,y-1), p.edge)


def background(k, p):
    im = atlas()
    d = ImageDraw.Draw(im)
    frame(d, k, p, 195, 136)
    # Keep the title area clear. Small emblem above the scroll bar.
    if k == 'C':
        sprig(d, 177, 13, 1, p)
        sprig(d, 176, 13, -1, p)
        rect(d, 175, 6, 3, 3, HONEY, 1)
    elif k == 'D':
        for x,y in ((161,9), (171,11), (184,9)):
            star(d, x, y, p.edge, p.light, 2 if x == 184 else 1)
        for pt in ((155,11),(165,12),(175,7),(178,10)):
            d.point(pt, p.edge)
    else:
        for s in (-1,1):
            for i in range(3):
                d.line((180+4*s,8+2*i,180+s*(8-2*i),8+2*i), p.edge)
        gem(d, 180, 10, p)
    if k in 'BD':
        rect(d, 7, 16, 164, 92, p.edge)
        rect(d, 7, 110, 164, 20, p.edge)
    else:
        rect(d, 8, 109, 162, 1, p.shadow)
    for y in (17,35,53,71,89,111):
        for x in range(8,170,18):
            slot(d, x, y, k, p, y == 111)
    bevel(d, 174, 17, 14, 113, p.shadow, p.edge, p.light)
    rect(d, 179, 19, 4, 108, p.recess, 1)
    rect(d, 180, 20, 2, 106, p.edge)
    for y in range(23,127,10):
        d.line((180,y,181,y), p.shadow)
    return im


def tabs(k, p):
    im = atlas()
    d = ImageDraw.Draw(im)
    for active in (0,1):
        tab = Image.new('RGBA', (26,32))
        t = ImageDraw.Draw(tab)
        frame(t, k, p, 26, 36)
        if active:
            rect(t, 5, 4, 16, 2, p.accent)
            rect(t, 9, 4, 8, 1, p.gem if k in 'AC' else HONEY)
        else:
            rect(t, 5, 5, 16, 26, p.shadow)
        for col in range(7):
            im.paste(tab, (26*col, 32*active))
            im.paste(tab.transpose(Image.Transpose.FLIP_TOP_BOTTOM), (26*col, 64+32*active))
    for x in (232,244):
        rect(d, x, 0, 12, 15, p.ink, 1)
        if x == 232:
            bevel(d, x+1, 1, 10, 13, p.face, p.light, p.edge)
            if k == 'D':
                star(d, x+5, 7, p.accent, SUN, 3)
            elif k == 'B':
                gem(d, x+5, 7, p)
            else:
                for y in (4,7,10):
                    d.line((x+3,y,x+8,y), p.accent)
                    d.line((x+3,y+1,x+8,y+1), p.light)
        else:
            bevel(d, x+1, 1, 10, 13, p.shadow, p.well, p.edge)
            rect(d, x+3, 7, 6, 1, p.edge)
    return im


def divider(k, p):
    im = atlas()
    d = ImageDraw.Draw(im)
    rect(d, 0, 0, 162, 18, p.face)
    if k == 'A':
        rect(d, 0, 16, 162, 1, p.shadow)
        rect(d, 0, 17, 162, 1, p.light)
        for x in (4,157):
            gem(d, x, 8, p)
        for x in (10,129):
            rect(d, x, 8, 23, 1, p.shadow)
            rect(d, x, 9, 23, 1, p.light)
    elif k == 'B':
        rect(d, 0, 0, 162, 18, p.edge)
        rect(d, 0, 1, 162, 16, p.ink)
        rect(d, 1, 2, 160, 14, p.accent)
        for y, color in ((1,HONEY), (2,'#b4604e'), (14,'#602633'), (15,GOLD)):
            rect(d, 2, y, 158, 1, color)
        for x,s in ((0,1),(161,-1)):
            for i in range(8):
                d.line((x,1+i,x+(8-i)*s,1+i), GOLD)
                d.line((x,16-i,x+(8-i)*s,16-i), HONEY)
            gem(d, x+s*6, 8, p)
    elif k == 'C':
        rect(d, 0, 0, 162, 1, p.shadow)
        rect(d, 0, 16, 162, 2, p.shadow)
        rect(d, 0, 16, 162, 1, p.light)
        for x,s in ((0,1),(161,-1)):
            d.line((x,12,x+12*s,8,x+32*s,8), p.shadow)
            sprig(d, x+s, 11, s, p)
            sprig(d, x+14*s, 9, s, p)
            d.line((x+14*s,9,x+17*s,12,x+20*s,12), p.gem)
            for u,v in ((2,5),(10,12),(26,8)):
                rect(d, x+u*s-1, v-1, 3, 3, HONEY, 1)
    else:
        rect(d, 0, 0, 162, 18, p.ink)
        rect(d, 1, 1, 160, 16, p.accent, 2)
        for y in (1,15):
            rect(d, 4, y, 154, 1, p.edge)
        for x,s in ((0,1),(161,-1)):
            d.line((x+s,8,x+s*9,1,x+s*33,1), GOLD)
            d.line((x+s,8,x+s*9,15,x+s*33,15), HONEY)
            star(d, x+s*7, 8, SUN, p.light, 2)
            star(d, x+s*19, 6, p.shadow, p.light, 1)
            for u,v in ((13,10),(24,11),(27,5),(32,7)):
                d.point((x+s*u,v), p.shine)
    return im


if __name__ == '__main__':
    for key, colors in STYLES.items():
        folder = OUT / key
        folder.mkdir(exist_ok=True)
        for name, draw in [('tab_items', background), ('tabs', tabs), ('dividers', divider)]:
            img = draw(key, colors)
            assert img.size == (256,256) and img.mode == 'RGBA'
            if name == 'dividers':
                assert img.crop((0,0,162,18)).getchannel('A').getextrema() == (255,255)
            img.save(folder / (name + '.png'))
        print('Generated', folder)
