"""Draw the 64px inventory icon for the Collapsar Prism Badge.

The worn rainbow halo runs live from the Beta3 COLLAPSAR shader
(collapsar_badge_halo.fsh). This script only draws the dark-silver badge with
its faceted, iridescent crystal core.
"""

from pathlib import Path

import numpy as np
from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / "src/main/resources/assets/rotten_ruins/textures/item/collapsar_badge.png"

SIZE = 64
SS = 8
N = SIZE * SS
STAR_RADIUS = 29.2
CRYSTAL_RADIUS = 14.3
BEZEL_RADIUS = 17.3


def smoothstep(lo, hi, x):
    t = np.clip((x - lo) / (hi - lo), 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def mix(a, b, t):
    return a * (1.0 - t[..., None]) + b * t[..., None]


def rgb(r, g, b):
    return np.array([r, g, b], dtype=np.float32)


def triangle_sdf(x, y, radius, start_deg):
    vertices = []
    for step in range(3):
        angle = np.deg2rad(start_deg + step * 120.0)
        vertices.append((radius * np.cos(angle), radius * np.sin(angle)))
    planes = []
    for index in range(3):
        ax, ay = vertices[index]
        bx, by = vertices[(index + 1) % 3]
        ex, ey = bx - ax, by - ay
        cross = ex * (y - ay) - ey * (x - ax)
        planes.append(-cross / np.hypot(ex, ey))
    return np.maximum.reduce(planes)


pixel_x = (np.arange(N, dtype=np.float32) + 0.5) / SS
pixel_y = (np.arange(N, dtype=np.float32) + 0.5) / SS
x, y = np.meshgrid(pixel_x - 32.0, 32.0 - pixel_y)

# Filled six-point star = union of an upright and an inverted triangle.
sd = np.minimum(
    triangle_sdf(x, y, STAR_RADIUS, 90.0),
    triangle_sdf(x, y, STAR_RADIUS, 270.0),
)
depth = -sd
inside = sd < 0.0

# ── Gunmetal star: a dark brushed plate, bright outer bevel, engraved inner lip ──
lx, ly = -0.55, 0.83
tone = np.clip(0.50 + 0.37 * (x * lx + y * ly) / STAR_RADIUS, 0.0, 1.0)
metal = mix(rgb(0.045, 0.055, 0.078), rgb(0.19, 0.22, 0.29), smoothstep(0.12, 0.68, tone))
metal = mix(metal, rgb(0.40, 0.45, 0.55), smoothstep(0.64, 1.0, tone) * 0.48)
brush = 1.0 + 0.035 * np.sin((x * 0.78 + y * 0.44) * 2.7) + 0.018 * np.sin((x * 0.31 - y * 0.82) * 4.1)
metal *= brush[..., None]

gx = np.gradient(sd, axis=1)
gy = -np.gradient(sd, axis=0)
gnorm = np.maximum(np.hypot(gx, gy), 1.0e-6)
ndotl = (gx * lx + gy * ly) / gnorm
bevel = smoothstep(0.15, 0.9, ndotl * 0.5 + 0.5)
rim_mask = 1.0 - smoothstep(0.9, 3.35, depth)
rim_colour = mix(rgb(0.09, 0.11, 0.16), rgb(0.78, 0.83, 0.92), bevel)
metal = mix(metal, rim_colour, rim_mask * 0.9)

# A recessed contour follows the star silhouette inside the rim.
groove = np.exp(-((depth - 5.25) / 0.78) ** 2)
metal *= (1.0 - 0.48 * groove)[..., None]
inner_lip = np.exp(-((depth - 6.25) / 0.62) ** 2)
metal += rgb(0.22, 0.25, 0.32) * (inner_lip * (0.25 + 0.75 * bevel))[..., None]
metal *= (1.0 - 0.10 * smoothstep(6.4, 8.0, depth))[..., None]

# Faint chromatic bounce from the gem onto the surrounding silver.
radius = np.hypot(x, y)
theta = np.arctan2(y, x) / (2.0 * np.pi) % 1.0
bounce = np.exp(-((radius - (BEZEL_RADIUS + 1.4)) / 4.8) ** 2) * (radius >= BEZEL_RADIUS)
hue6 = (theta * 6.0) % 6.0
rainbow = np.stack(
    [
        np.clip(np.abs(hue6 - 3.0) - 1.0, 0.0, 1.0),
        np.clip(2.0 - np.abs(hue6 - 2.0), 0.0, 1.0),
        np.clip(2.0 - np.abs(hue6 - 4.0), 0.0, 1.0),
    ],
    axis=-1,
)
rainbow = 0.25 + 0.75 * rainbow
metal = metal * (1.0 - 0.15 * bounce[..., None]) + rainbow * (0.17 * bounce)[..., None]

# Dark silhouette line keeps the badge readable on both light and dark GUIs.
outline = 1.0 - smoothstep(0.25, 1.05, depth)
metal = mix(metal, rgb(0.018, 0.022, 0.034), outline * 0.9)

# ── Round gunmetal bezel around the crystal ──
ring_t = np.clip((radius - CRYSTAL_RADIUS) / (BEZEL_RADIUS - CRYSTAL_RADIUS), 0.0, 1.0)
radial_light = (x * lx + y * ly) / np.maximum(radius, 1.0e-6)
ring_tone = smoothstep(0.10, 0.92, 0.52 + 0.46 * radial_light)
ring = mix(rgb(0.04, 0.05, 0.075), rgb(0.56, 0.62, 0.72), ring_tone)
boundary_dark = np.exp(-((radius - BEZEL_RADIUS) / 0.8) ** 2) + np.exp(-((radius - CRYSTAL_RADIUS) / 0.72) ** 2)
ring = mix(ring, rgb(0.025, 0.028, 0.044), np.clip(boundary_dark, 0.0, 1.0) * 0.88)
ring_lip = np.exp(-((ring_t - 0.42) / 0.13) ** 2) * ring_tone
ring += rgb(0.17, 0.19, 0.24) * ring_lip[..., None]

# ── Iridescent crystal: six triangular cut facets, a light core, and a hard glint ──
angle_from_top = (90.0 - np.rad2deg(np.arctan2(y, x))) % 360.0
facet = np.floor(angle_from_top / 60.0).astype(np.int32)
within = angle_from_top - facet * 60.0
q = within / 60.0
delta = np.deg2rad(within - 30.0)
edge_radius = (CRYSTAL_RADIUS * np.cos(np.deg2rad(30.0))) / np.cos(delta)
r_rel = radius / edge_radius
alpha = inside & (r_rel <= 1.0)

facet_a = [
    rgb(0.24, 0.91, 1.00),  # upper-right: cyan
    rgb(1.00, 0.76, 0.28),  # right:      amber
    rgb(1.00, 0.79, 0.36),  # lower-right amber -> violet
    rgb(0.64, 0.43, 1.00),  # lower-left: violet -> blue
    rgb(0.14, 0.84, 1.00),  # left:       cyan -> mint
    rgb(0.54, 1.00, 0.70),  # upper-left: mint -> orchid
]
facet_b = [
    rgb(1.00, 0.35, 0.82),  # pink
    rgb(1.00, 0.38, 0.55),  # coral
    rgb(0.48, 0.42, 1.00),  # violet
    rgb(0.19, 0.63, 1.00),  # blue
    rgb(0.48, 1.00, 0.60),  # green
    rgb(1.00, 0.46, 0.93),  # orchid
]
facet_gain = np.array([1.05, 1.00, 0.91, 0.83, 0.94, 1.08], dtype=np.float32)

a = np.asarray(facet_a, dtype=np.float32)[facet]
b = np.asarray(facet_b, dtype=np.float32)[facet]
gem = mix(a, b, smoothstep(0.06, 0.94, q))
gem *= facet_gain[facet][..., None]

# Each cut catches the light on one side and falls into a deeper hue at its edge.
light_side = 0.90 + 0.22 * (1.0 - q)
gem *= light_side[..., None]
outer_shade = smoothstep(0.58, 1.0, r_rel)
gem = mix(gem, gem * 0.48 + rgb(0.02, 0.015, 0.08), outer_shade * 0.72)
ridge = np.exp(-(np.minimum(q, 1.0 - q) / 0.038) ** 2)
gem *= (1.0 - 0.23 * ridge)[..., None]
gem = np.clip(gem, 0.0, 1.0)

# Light pooling at the heart of the gem.
heart = np.exp(-(radius / 6.2) ** 2)
gem = mix(gem, rgb(1.0, 0.965, 1.0), np.clip(heart * 0.84, 0.0, 1.0))
tiny_heart = np.exp(-(radius / 2.4) ** 2)
gem = mix(gem, rgb(1.0, 1.0, 1.0), np.clip(tiny_heart * 0.8, 0.0, 1.0))

# Two small specular reflections on the upper-left table.
glint = np.exp(-(((x + 4.3) / 2.15) ** 2 + ((y - 4.8) / 2.55) ** 2))
gem = mix(gem, rgb(1.0, 1.0, 1.0), np.clip(glint * 0.94, 0.0, 1.0))
sparkle = np.exp(-(((x - 3.1) / 0.95) ** 2 + ((y - 3.6) / 1.25) ** 2))
gem = mix(gem, rgb(1.0, 0.98, 1.0), np.clip(sparkle * 0.65, 0.0, 1.0))

edge_dark = smoothstep(0.88, 1.0, r_rel)
gem = mix(gem, rgb(0.055, 0.035, 0.12), edge_dark * 0.82)

colour = metal.copy()
ring_mask = smoothstep(CRYSTAL_RADIUS - 0.9, CRYSTAL_RADIUS + 0.35, radius) * (1.0 - smoothstep(BEZEL_RADIUS - 0.35, BEZEL_RADIUS + 0.55, radius))
colour = mix(colour, ring, np.clip(ring_mask, 0.0, 1.0))
colour = mix(colour, gem, alpha.astype(np.float32))

rgba = np.zeros((N, N, 4), dtype=np.uint8)
rgba[..., :3] = np.round(np.clip(colour, 0.0, 1.0) * 255.0).astype(np.uint8)
rgba[..., 3] = np.where(inside, 255, 0)

image = Image.fromarray(rgba, "RGBA").resize((SIZE, SIZE), Image.Resampling.BOX)
DEST.parent.mkdir(parents=True, exist_ok=True)
image.save(DEST, optimize=True)
print(f"wrote {DEST} ({DEST.stat().st_size} bytes)")
