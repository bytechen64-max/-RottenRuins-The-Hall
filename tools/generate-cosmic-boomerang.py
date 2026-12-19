"""Draw the 16px cosmic boomerang and its red-channel starfield mask."""
from pathlib import Path

from PIL import Image


ITEMS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/rotten_ruins/textures/item"
PALETTE = {
    ".": "#00000000", "k": "#0b1032", "n": "#232169", "b": "#354bd2",
    "c": "#38baff", "i": "#9bf4ff", "w": "#f4ffff", "g": "#f59745",
    "y": "#ffe294", "s": "#071c64", "m": "#0953bf", "a": "#218fe9",
}

# Fold the upper blade along the jewel's diagonal to make its opposite wing.
WING = [
    ".....kkkkkk.....",
    "....kiwwicbkk...",
    "...kwiasmamsik..",
    "...kcymsswssciik",
    "....igysmsmnkkic",
    ".....wygask...kn",
    "......gsnk.....k",
    ".......k........",
]


def draw():
    base = Image.new("RGBA", (16, 16))
    mask = Image.new("RGB", base.size)
    for y in range(16):
        for x in range(16):
            row, col = sorted((x, y))
            key = WING[row][col] if row < len(WING) else "."
            base.putpixel((x, y), tuple(bytes.fromhex(PALETTE[key][1:])))
            if key in "sma":
                mask.putpixel((x, y), (255, 255, 255))
    base.save(ITEMS / "cosmic_boomerang.png")
    mask.save(ITEMS / "cosmic_boomerang_mask.png")


if __name__ == "__main__":
    draw()
