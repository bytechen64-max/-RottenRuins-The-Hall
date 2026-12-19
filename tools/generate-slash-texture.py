"""Rasterize original pixel-art trails in blade coordinates. Requires Pillow."""
from math import atan2, cos, exp, hypot, pi, radians, sin
from pathlib import Path
from random import Random

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/assets/rotten_ruins/textures/effect"
DOCS = ROOT / "docs/slash-trails"

# Shadow, body, reflected light, facet, cutting edge, detached sparks
SOUL = ("372072", "4641bb", "008dba", "13e6da", "cffff5", "ba93ff")
COPPER = ("852044", "d04329", "ff8728", "ffcd59", "fffce5", "ffdd81")
SILVER = ("353961", "6880ad", "9cc2e0", "cbeaff", "f9ffff", "e2efff")


def ink(hex_color, opacity):
    return (*bytes.fromhex(hex_color), max(0, min(255, round(opacity * 255))))


def arc(u, v, palette):
    """u runs from tail to tip. v runs from the hilt toward the cutting edge."""
    if not 0 < u < 1 or not 0 <= v <= 1:
        return (0, 0, 0, 0)
    shadow, body, middle, bright, hot, fleck = palette
    taper = sin(pi * u) ** 0.62 * (0.61 + 0.72 * u)
    fade = min(1, 18*u, 32*(1-u))
    blade = 0.87 + 0.022 * sin(4*u) - 0.11 * (1-u)**5
    d = blade - v
    edge = 0.009 + 0.044 * taper

    # Thin continuous cutting edge, flanked by a broken hairline.
    if abs(d) < edge * 0.56:
        return ink(hot, fade)
    if -edge < d < edge*1.7:
        return ink(bright, 0.97*fade)
    if d < 0:
        if abs(d+0.085+0.025*sin(8*u)) < 0.011 and sin(17*u) < 0.19:
            return ink(fleck, 0.84*fade)
        return ink(bright, 0.44*fade*exp(-155*d*d))
    if d < 0.092*taper + 0.022:
        return ink(middle, 0.94*fade)

    # Long, pointed splinters peel off the blade toward the old end of the swing.
    for start, length, depth, width, color in (
            (0.044, 0.32, 0.35, 0.026, middle), (0.154, 0.23, 0.42, 0.046, bright),
            (0.204, 0.31, 0.58, 0.022, fleck), (0.327, 0.39, 0.32, 0.022, hot),
            (0.425, 0.30, 0.67, 0.039, body), (0.501, 0.32, 0.56, 0.031, bright),
            (0.565, 0.36, 0.68, 0.020, fleck), (0.706, 0.25, 0.39, 0.035, hot)):
        a = (u-start)/length
        if 0 < a < 1:
            dist = abs(d - (0.073 + (depth-0.073)*(1-a)**1.45))
            if dist < width * (sin(pi*a)**0.65):
                return ink(color, 0.42+0.56*sin(pi*a))
    # Each wake peels away along a different curve, with negative space between strokes.
    k = d / max(taper, 0.001)
    ridge = u + 0.27*k
    if k < 0.15 + 0.05*sin(35*ridge):
        return ink(bright if sin(31*ridge) > 0.58 else middle, 0.80*fade)
    if abs(k - (0.24 + 0.072*sin(11*u+1))) < 0.035 + 0.025*cos(17*u):
        return ink(bright, 0.88*fade)
    if abs(k - (0.39 + 0.15*cos(9*u))) < 0.025 and sin(19*u) > -0.3:
        return ink(fleck, 0.90*fade)
    if abs(k - (0.62 + 0.095*sin(10*u))) < 0.024 and cos(21*u) > -0.04:
        return ink(middle, 0.82*fade)
    # Asymmetric, saw-toothed cuts run back into the fan.
    tooth = (8*ridge + 0.18*sin(39*ridge)) % 1
    depth = 0.26 + 0.17*sin(25*ridge) + 0.38*tooth**2
    if k < depth:
        if k > depth - 0.046:
            return ink(fleck if tooth > 0.76 else body, 0.71*fade)
        return ink(body if k < 0.32 else shadow, (0.74-0.48*k)*fade)
    if k < 0.68 and tooth > 0.34:
        return ink(shadow, fade * 0.22*(1-k))
    return (0, 0, 0, 0)


def star(draw, x, y, radius, palette):
    for dx in range(-radius, radius+1):
        for dy in range(-radius, radius+1):
            d = abs(dx)+abs(dy)+abs(dx*dy)
            if d <= radius:
                draw.point((x+dx, y+dy), ink("ffffff" if d < 3 else palette[4], 1-0.20*d/radius))


def make_slash(palette, fan=False):
    w, h = (256, 144) if fan else (128, 32)
    sprite = Image.new("RGBA", (w, h))
    for y in range(h):
        for x in range(w):
            if fan:
                # Concept sprite: pivot (128,136), radii 65..125, ±64°.
                dx, dy = x+0.5-128, 136-y-0.5
                u, v = 0.5 + atan2(dx, dy)/radians(128), (hypot(dx, dy)-65)/60
            else:
                u, v = (x+0.5)/w, (y+0.5)/h
            sprite.putpixel((x,y), arc(u, v, palette))

    def point(u, v):
        if fan:
            a, r = radians(128)*(u-0.5), 65+60*v
            return round(128+r*sin(a)), round(136-r*cos(a))
        return round(w*u), round(h*v)

    draw = ImageDraw.Draw(sprite)
    rng = Random(139)
    for _ in range(76 if fan else 23):
        u, v = rng.uniform(0.075, 0.96), rng.uniform(0.06, 0.68)
        x, y = point(u, v)
        if sprite.getpixel((x,y))[3] > 128:
            continue
        tip = point(u+rng.uniform(0.002, 0.024), v+rng.uniform(0.006, 0.044))
        draw.line([(x, y), tip], ink(rng.choice(palette[2:]), rng.uniform(0.46, 0.95)))
    if fan:
        for u, v, r in [(0.16,0.65,2),(0.35,0.36,3),(0.56,0.87,5),
                        (0.68,0.16,2),(0.82,0.64,3),(0.91,0.86,3)]:
            star(draw, *point(u,v), r, palette)
    return sprite


def make_spark():
    sprite = Image.new("RGBA", (15, 15))
    for y in range(15):
        for x in range(15):
            a, b = abs(x-7), abs(y-7)
            light = 0.54*exp(-(a*a+b*b)/10) + 1.3*max(0, 1-(a+b+1.8*a*b)/7)
            sprite.putpixel((x,y), ink("ffffff", light))
    return sprite


def generate():
    OUT.mkdir(parents=True, exist_ok=True)
    DOCS.mkdir(parents=True, exist_ok=True)
    images = {"slash_crescent": make_slash(SILVER),
              "true_copper_slash_crescent": make_slash(COPPER),
              "slash_spark": make_spark()}
    for name, image in images.items():
        image.save(OUT / (name + ".png"))
    images["withered_fan"] = make_slash(SOUL, True)
    images["withered_fan"].save(DOCS / "withered_fan.png")
    sheet = Image.new("RGB", (1088, 868), "#0b1020")
    draw = ImageDraw.Draw(sheet)
    for name, y, zoom in [("withered_fan", 36, 4), ("true_copper_slash_crescent", 500, 6),
                          ("slash_crescent", 722, 4), ("slash_spark", 726, 8)]:
        x = 850 if name == "slash_spark" else 32
        image = images[name]
        label = f"{name}.png    {image.width} x {image.height}"
        if name == "withered_fan":
            label += "    /    concept sprite"
        draw.text((x,y-22), label, fill="#a2c6dd")
        scaled = image.resize((image.width*zoom,image.height*zoom), Image.Resampling.NEAREST)
        sheet.paste(scaled,(x,y),scaled)
    sheet.save(DOCS / "pixel-guide.png")


if __name__ == "__main__":
    generate()
