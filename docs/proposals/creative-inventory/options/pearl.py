"""Fine-detail studies of A. Run beside render.py. No runtime assets are written."""
from PIL import Image, ImageDraw
from render import OUT, atlas, bevel, rect

INK, STEEL, RIM = '#2b3849', '#586e83', '#8fa4b6'
SILVER, PEARL, SNOW = '#b7c6d2', '#dbe2e8', '#fbfeff'
DEEP, SEA, ICE, GLINT = '#245b6b', '#3196a6', '#65deda', '#c7fffa'


def stamp(d, x, y, pattern, direction=1, vertical=1):
    colors = dict(zip('ksrmpwdbih', (INK, STEEL, RIM, SILVER, PEARL, SNOW, DEEP, SEA, ICE, GLINT)))
    for v, line in enumerate(pattern):
        for u, symbol in enumerate(line):
            if symbol != '.':
                d.point((x+u*direction, y+v*vertical), colors[symbol])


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
CLASP = [
    '...ssrrrrrs',
    '..swwwwwwr.',
    '.swrmmrs...',
    'swrwrs.....',
    'swmrs......',
    'swrs.......',
    'rwr........',
    'rws........',
    'rw.........',
    's..........',
]


def casing(d, version):
    for i, color in enumerate((INK, STEEL, RIM, SILVER, PEARL)):
        rect(d, i, i, 195-2*i, 136-2*i, color, max(1,4-i))
    d.line((1,131,1,4,4,1,190,1), SNOW)
    d.line((3,130,3,5,5,3,189,3), '#ebf2f6')
    d.line((4,131,190,131,190,4), '#c6d2dd')
    for x,s in ((0,1),(194,-1)):
        for y,t in ((0,1),(135,-1)):
            if version == 1:
                stamp(d, x+s, y+t, ['..ssrr','.swwr','swrs','sws','rr','r'], s, t)
            else:
                stamp(d, x+s, y+t, CLASP, s, t)
                stamp(d, x+3*s, y+3*t, ['.d.', 'dhd', '.d.'], s, t)
        if version == 3:
            rect(d, x+s*2, 13, 1, 110, DEEP)
            for y in (17,65,115):
                stamp(d, x+s, y, ['.b.','.i.','did','.i.','.b.'], s)
    # Narrow reflections in the horizontal bevel, clear of the label and item grid.
    for x,w in ((18,8),(28,2),(66,29),(98,4),(157,14)):
        rect(d,x,2,w,1,'#e4eff4')
        rect(d,195-x-w,133,w,1,'#bfceda')
    for s in (-1,1):
        if version == 2:
            stamp(d, 180+3*s, 6, ['...rwww','..rwws.','.rmss..','wssww.','srrs..','rs....'], s)
        else:
            stamp(d, 180+3*s, 8, ['.rrrrr','swwws.','sssr..','.rw...'], s)
    stamp(d, 176, 6, JEWEL)


def well(d, x, y, version):
    face = ['#999fa6','#99a2ac','#929ea9'][version-1]
    bevel(d, x, y, 18, 18, face, '#637282', '#f1f6fa')
    # A one-pixel inner shadow keeps the center clear for low-contrast sprites.
    d.line((x+1,y+16,x+1,y+1,x+16,y+1), '#828d99')
    d.line((x+2,y+16,x+16,y+16,x+16,y+2), '#a9b3bc')
    if version != 1:
        for dx,dy in ((0,0),(0,17),(17,0),(17,17)):
            d.point((x+dx,y+dy), SILVER)
        d.point((x+1,y+1), STEEL)
        d.point((x+16,y+16), '#c4ced7')
    if version == 3:
        for i in (2,3,14,15):
            d.point((x+i,y), DEEP)
            d.point((x,y+i), DEEP)


def panel(version):
    im = atlas()
    d = ImageDraw.Draw(im)
    casing(d, version)
    for y,h in ((16,92),(110,20)):
        rect(d,7,y,164,h,STEEL if version == 3 else RIM,1)
    for y in (17,35,53,71,89,111):
        for x in range(8,170,18):
            well(d,x,y,version)
    # Maintain the existing four-pixel break before the hotbar.
    for x,s in ((8,1),(169,-1)):
        d.line((x,109,x+80*s,109), SNOW)
        if version > 1:
            stamp(d, x, 108, ['sbbbbbbssssrrr','wihhhhhwwwwww.'], s)
    if version > 1:
        stamp(d,84,107,['...ssssss...','..sdbiibds..','...sdbbds...','....ssss....'])
    bevel(d,174,17,14,113,'#c4d0da',RIM,SNOW)
    rect(d,178,19,6,109,SNOW,2)
    rect(d,178,19,5,108,STEEL,2)
    rect(d,179,20,3,106,'#91a7b9' if version == 1 else DEEP,1)
    rect(d,180,21,1,104,'#a6b9c9' if version == 1 else SEA)
    for y in range(24,126,12):
        d.point((180,y), SNOW if version == 1 else ICE)
    return im


def divider(version):
    im = atlas()
    d = ImageDraw.Draw(im)
    rect(d,0,0,162,18,PEARL)
    if version == 1:
        rect(d,0,0,162,1,SNOW)
        rect(d,0,14,162,2,'#cdd8e0')
        rect(d,0,16,162,1,RIM)
        rect(d,0,17,162,1,SNOW)
    elif version == 2:
        rect(d,0,0,162,18,SILVER)
        rect(d,0,0,162,17,SNOW,2)
        rect(d,0,1,162,15,'#e4ebf0',2)
        rect(d,0,12,162,3,PEARL)
        rect(d,0,15,162,1,'#c5d1db')
        rect(d,0,17,162,1,RIM)
    else:
        rect(d,0,0,162,18,STEEL)
        rect(d,0,1,162,16,DEEP)
        rect(d,0,2,162,13,'#327587')
        rect(d,0,2,162,1,'#5995a2')
        rect(d,0,16,162,1,ICE)
        rect(d,9,0,144,17,RIM,7)
        rect(d,11,1,140,15,SNOW,6)
        rect(d,12,2,138,13,PEARL,5)
        rect(d,16,14,130,1,SILVER)
    for x,s in ((0,1),(161,-1)):
        if version == 1:
            d.line((x+s*8,8,x+s*32,8),RIM)
            d.line((x+s*8,9,x+s*32,9),SNOW)
            stamp(d,x+s*29,7,['.r.','sbs','.w.'],s)
        elif version == 2:
            stamp(d, x+7*s, 3, [
                '.................rrrrrrr.',
                '............rrrrrwwwwrs..',
                '.......rrrrrwwwwwwmrs....',
                '...rrrrwwwwwwmmrrss......',
                '..rwwwwwmmrrsss..rrrs....',
                '.rwwmmrss...rwwwwwrs.....',
                '..rss...rwwwwwmmrs.......',
                '...rwwwwwmmrrss..........',
                '....rrrss...rwwrs........',
                '.......rwwwwwrs..........',
                '........rrrss............',
            ],s)
        else:
            stamp(d, x+14*s, 5, ['..s.............','...s.......r....','....s.......r...','.....dbbbbbbbdr.','....w.......w...','...w.......w....','..w.............'],s)
        stamp(d,x+1*s,4,JEWEL,s)
    return im


def tabs(version):
    im = atlas()
    for active in (False,True):
        tab = Image.new('RGBA',(26,32))
        t = ImageDraw.Draw(tab)
        for i,color in enumerate((INK, STEEL, SILVER, PEARL if active else SILVER)):
            rect(t,i,i,26-i*2,36,color,4-i)
        t.line((1,30,1,4,4,1,21,1),SNOW)
        for x,s in ((2,1),(23,-1)):
            stamp(t,x,3,['.rrr','rwws','rs..'],s)
        if active:
            rect(t,6,3,14,3,DEEP,1)
            rect(t,7,4,12,1,ICE)
            stamp(t,10,3,['.ssss.','sihhis','.dbbd.','..dd..'])
        for col in range(7):
            im.paste(tab,(col*26,32*active))
            im.paste(tab.transpose(Image.Transpose.FLIP_TOP_BOTTOM),(col*26,64+32*active))
    d = ImageDraw.Draw(im)
    for x in (232,244):
        rect(d,x,0,12,15,INK,1)
        bevel(d,x+1,1,10,13,PEARL if x == 232 else SILVER,SNOW,STEEL)
        if x == 244:
            rect(d,x+3,7,6,1,RIM)
        elif version == 2:
            stamp(d,x+1,3,JEWEL)
        else:
            for y in (4,7,10):
                rect(d,x+3,y,6,1,DEEP)
                rect(d,x+3,y+1,6,1,ICE if version == 3 else SNOW)
    return im


if __name__ == '__main__':
    for version in (1,2,3):
        target = OUT / f'A{version}'
        target.mkdir(exist_ok=True)
        for filename, draw in [('tab_items', panel), ('tabs', tabs), ('dividers', divider)]:
            draw(version).save(target / (filename + '.png'))
