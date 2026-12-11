#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""血肉庭园（rotten_ruins:heall）世界生成 · 鸟瞰预览渲染器。

不启动 Minecraft、不读存档：按源码规则在 CPU 上重建密度场后出图。

  core/worldgen/SurrealTerrain.java      区域混合、旋转盒体、折返厚层、球形减法
  datagen/gen/FleshDimensionData.java    shaped 地形骨架、海平面、维度高度、群系气候表
  datagen/gen/HallNoiseData.java         噪声八度与幅度（terrain/detail/continents/regions/cells）
  datagen/gen/HallBiomeData.java         雾 / 天空 / 水 / 草色
  assets/rotten_ruins/textures/block/*   王庭方块实际贴图取色

噪声是等价近似实现（相同首八度、幅度、波长与归一化），不是游戏种子采样：
地貌结构可信，岛屿位置不对应任何真实存档。

输出（默认 docs/preview/）：birdview.png / regionmap.png / section.png / overview.png
"""

from __future__ import annotations

import argparse
import math
import os
import time

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

# ── 与 Java 侧一致性常量 ───────────────────────────────────────────────
HEIGHT = 768            # SurrealTerrain.HEIGHT
SEA_LEVEL = 96          # FleshDimensionData.SEA_LEVEL
SHATTERED_END = -0.35   # SurrealTerrain.SHATTERED_END
FOLDED_END = -0.05
PIERCED_END = 0.25
OCEAN_BOUNDARY = 0.05

BIOME_LABEL = {
    "flesh_marrow": "血肉庭园",
    "hall_ocean": "王庭海洋",
    "shattered_lands": "破碎之地",
    "folded_fields": "折叠原野",
    "pierced_continent": "穿孔大陆",
}


def _u(a) -> np.ndarray:
    """→ uint64 位型视图（Java long 等价）。"""
    a = np.asarray(a)
    if a.dtype == np.uint64:
        return a
    return a.astype(np.int64).view(np.uint64)


def bits(d) -> np.ndarray:
    """Double.doubleToLongBits 等价。"""
    return _u(np.ascontiguousarray(d, dtype=np.float64).view(np.int64))


# ── 梯度噪声 ──────────────────────────────────────────────────────────
class GradNoise2D:
    def __init__(self, seed: int) -> None:
        rng = np.random.default_rng(seed)
        perm = rng.permutation(256).astype(np.int64)
        self.perm = np.concatenate([perm, perm, perm])
        ang = rng.random(256) * (2.0 * math.pi)
        self.gx = np.cos(ang)
        self.gz = np.sin(ang)

    def sample(self, x, z) -> np.ndarray:
        x = np.asarray(x, dtype=np.float64)
        z = np.asarray(z, dtype=np.float64)
        xi = np.floor(x).astype(np.int64)
        zi = np.floor(z).astype(np.int64)
        xf = x - xi
        zf = z - zi
        xi &= 255
        zi &= 255
        p = self.perm
        n00 = p[p[xi] + zi]
        n10 = p[p[xi + 1] + zi]
        n01 = p[p[xi] + zi + 1]
        n11 = p[p[xi + 1] + zi + 1]
        gx, gz = self.gx, self.gz
        a = gx[n00] * xf + gz[n00] * zf
        b = gx[n10] * (xf - 1.0) + gz[n10] * zf
        c = gx[n01] * xf + gz[n01] * (zf - 1.0)
        d = gx[n11] * (xf - 1.0) + gz[n11] * (zf - 1.0)
        sx = xf * xf * xf * (xf * (xf * 6.0 - 15.0) + 10.0)
        sz = zf * zf * zf * (zf * (zf * 6.0 - 15.0) + 10.0)
        top = a + (b - a) * sx
        bot = c + (d - c) * sx
        return (top + (bot - top) * sz) * 1.42


class OctaveNoise:
    """firstOctave + 幅度表 → 与 NormalNoise 同构的多八度场。"""

    def __init__(self, seed: int, first_octave: int, amplitudes, sigma: float) -> None:
        self.base = GradNoise2D(seed)
        self.first = int(first_octave)
        self.amps = list(amplitudes)
        self.offsets = [(17.3 * (i + 1), -9.1 * (i + 1) * (i + 2)) for i in range(len(self.amps))]
        px = np.linspace(-40000.0, 40000.0, 3000)
        pz = np.linspace(-31000.0, 51000.0, 3000)
        raw = self._raw(px, pz)
        measured = float(np.std(raw)) or 1.0
        self.scale = sigma / measured

    def _raw(self, x, z) -> np.ndarray:
        total = 0.0
        for i, amp in enumerate(self.amps):
            f = float(2.0 ** (self.first + i))
            ox, oz = self.offsets[i]
            total = total + amp * self.base.sample(x * f + ox, z * f + oz)
        return total

    def sample(self, x, z) -> np.ndarray:
        return self._raw(np.asarray(x, dtype=np.float64), np.asarray(z, dtype=np.float64)) * self.scale


# ── Java 位移哈希 ─────────────────────────────────────────────────────
def jhash(x, y, z, seed) -> np.ndarray:
    h = (_u(seed) ^ _u(x) * np.uint64(341873128712)
         ^ _u(y) * np.uint64(132897987541) ^ _u(z) * np.uint64(42317861))
    h = (h ^ (h >> np.uint64(30))) * np.uint64(0xBF58476D1CE4E5B9)
    h = (h ^ (h >> np.uint64(27))) * np.uint64(0x94D049BB133111EB)
    return h ^ (h >> np.uint64(31))


def jrand(h, channel: int) -> np.ndarray:
    v = jhash(np.int64(channel), np.int64(0), np.int64(0), h)
    return (v >> np.uint64(11)).astype(np.float64) * (2.0 ** -53)


def smoothstep(t):
    t = np.clip(t, 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def seg_dist(u, v, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    t = np.clip(((u - ax) * dx + (v - ay) * dy) / (dx * dx + dy * dy), 0.0, 1.0)
    return np.hypot(u - ax - t * dx, v - ay - t * dy)


FOLD_SEGMENTS = (
    (0.0, 150.0, 240.0, 150.0),
    (240.0, 150.0, 360.0, 500.0),
    (360.0, 500.0, 300.0, 570.0),
    (300.0, 570.0, 500.0, 570.0),
    (500.0, 570.0, 620.0, 150.0),
    (620.0, 150.0, 800.0, 150.0),
)


class ShatteredBoxes:
    """192 格网格 · 每格三层静态旋转立方体。"""

    def __init__(self, cells: OctaveNoise, gx0: int, gx1: int, gz0: int, gz1: int) -> None:
        gxs = np.arange(gx0, gx1 + 1, dtype=np.int64)
        gzs = np.arange(gz0, gz1 + 1, dtype=np.int64)
        GX, GZ = np.meshgrid(gxs, gzs, indexing="ij")
        salt = bits(cells.sample(GX * 192.0 + 96.0, GZ * 192.0 + 96.0))
        shp = (gxs.size, gzs.size, 3)
        self.gx0, self.gz0 = gx0, gz0
        self.px = np.zeros(shp); self.pz = np.zeros(shp); self.py = np.zeros(shp)
        self.half = np.zeros(shp); self.yaw = np.zeros(shp)
        self.tilt = np.zeros(shp); self.roll = np.zeros(shp)
        for layer in range(3):
            h = jhash(GX, np.int64(layer), GZ, salt)
            self.px[:, :, layer] = GX * 192.0 + 96.0 + jrand(h, 1) * 96.0 - 48.0
            self.pz[:, :, layer] = GZ * 192.0 + 96.0 + jrand(h, 2) * 96.0 - 48.0
            self.py[:, :, layer] = 208.0 + layer * 168.0 + jrand(h, 3) * 64.0 - 32.0
            self.half[:, :, layer] = 40.0 + jrand(h, 4) * 34.0
            self.yaw[:, :, layer] = jrand(h, 5) * (2.0 * math.pi)
            self.tilt[:, :, layer] = 0.25 + jrand(h, 6) * 0.65
            self.roll[:, :, layer] = (jrand(h, 7) - 0.5) * 0.8
        self.cosy, self.siny = np.cos(self.yaw), np.sin(self.yaw)
        self.cost, self.sint = np.cos(self.tilt), np.sin(self.tilt)
        self.cosr, self.sinr = np.cos(self.roll), np.sin(self.roll)

    def eval(self, x, y, z: float, out: np.ndarray) -> None:
        cx = np.floor_divide(np.asarray(x, dtype=np.int64), 192)
        cz = int(math.floor(z / 192.0))
        Xb = np.asarray(x, dtype=np.float64)[:, None, None]
        Yb = np.asarray(y, dtype=np.float64)[None, None, :]
        acc = np.full(out.shape, -1e9)
        for dx in (-1, 0, 1):
            ix = np.clip(cx + dx - self.gx0, 0, self.px.shape[0] - 1)
            for dz in (-1, 0, 1):
                iz = np.clip(cz + dz - self.gz0, 0, self.px.shape[1] - 1)
                a = Xb - self.px[ix, iz][:, :, None]
                b = Yb - self.py[ix, iz][:, :, None]
                c = z - self.pz[ix, iz][:, :, None]
                u = self.cosy[ix, iz][:, :, None] * a + self.siny[ix, iz][:, :, None] * c
                v = -self.siny[ix, iz][:, :, None] * a + self.cosy[ix, iz][:, :, None] * c
                w = self.cost[ix, iz][:, :, None] * b + self.sint[ix, iz][:, :, None] * v
                q = -self.sint[ix, iz][:, :, None] * b + self.cost[ix, iz][:, :, None] * v
                lx = self.cosr[ix, iz][:, :, None] * u + self.sinr[ix, iz][:, :, None] * w
                ly = -self.sinr[ix, iz][:, :, None] * u + self.cosr[ix, iz][:, :, None] * w
                hh = self.half[ix, iz][:, :, None]
                d = np.minimum(hh - np.abs(lx), np.minimum(hh - np.abs(ly), hh - np.abs(q))) / 16.0
                d = np.where(np.abs(b) <= 130.0, d, -1e9)
                np.maximum(acc, d.max(axis=1), out=acc)
        np.maximum(out, acc, out=out)


class PiercedSpheres:
    """256 格网格 · 两层球洞。"""

    def __init__(self, cells: OctaveNoise, gx0: int, gx1: int, gz0: int, gz1: int) -> None:
        gxs = np.arange(gx0, gx1 + 1, dtype=np.int64)
        gzs = np.arange(gz0, gz1 + 1, dtype=np.int64)
        GX, GZ = np.meshgrid(gxs, gzs, indexing="ij")
        salt = bits(cells.sample(GX * 256.0 + 128.0, GZ * 256.0 + 128.0))
        shp = (gxs.size, gzs.size, 2)
        self.gx0, self.gz0 = gx0, gz0
        self.px = np.zeros(shp); self.pz = np.zeros(shp)
        self.py = np.zeros(shp); self.r = np.zeros(shp)
        for layer in range(2):
            h = jhash(GX, np.int64(layer), GZ, salt)
            self.px[:, :, layer] = GX * 256.0 + 128.0 + jrand(h, 1) * 64.0 - 32.0
            self.pz[:, :, layer] = GZ * 256.0 + 128.0 + jrand(h, 2) * 64.0 - 32.0
            self.py[:, :, layer] = 136.0 + layer * 148.0 + jrand(h, 3) * 48.0 - 24.0
            self.r[:, :, layer] = 82.0 + jrand(h, 4) * 34.0

    def eval(self, x, y, z: float, out: np.ndarray) -> None:
        cx = np.floor_divide(np.asarray(x, dtype=np.int64), 256)
        cz = int(math.floor(z / 256.0))
        Xb = np.asarray(x, dtype=np.float64)[:, None, None]
        Yb = np.asarray(y, dtype=np.float64)[None, None, :]
        acc = np.full(out.shape, 1e9)
        for dx in (-1, 0, 1):
            ix = np.clip(cx + dx - self.gx0, 0, self.px.shape[0] - 1)
            for dz in (-1, 0, 1):
                iz = np.clip(cz + dz - self.gz0, 0, self.px.shape[1] - 1)
                a = Xb - self.px[ix, iz][:, :, None]
                b = Yb - self.py[ix, iz][:, :, None]
                c = z - self.pz[ix, iz][:, :, None]
                d = (np.sqrt(a * a + b * b + c * c) - self.r[ix, iz][:, :, None]) / 16.0
                np.minimum(acc, d.min(axis=1), out=acc)
        np.minimum(out, acc, out=out)


# 径向大陆分布（core/worldgen/RadialFalloff 的镜像常量）
RADIAL_INNER = 1500.0
RADIAL_OUTER = 5600.0
RADIAL_CENTER_BOOST = 0.22
RADIAL_OCEAN = -0.55


def radial_blend(x, z):
    r = np.hypot(np.asarray(x, np.float64), np.asarray(z, np.float64))
    return smoothstep((r - RADIAL_INNER) / (RADIAL_OUTER - RADIAL_INNER))


def radial_continent(cont, x, z):
    """RadialFalloff.continent 的等价实现。"""
    t = radial_blend(x, z)
    a = cont + RADIAL_CENTER_BOOST * (1.0 - t)
    return a + (RADIAL_OCEAN - a) * t


class Terrain:
    """SurrealTerrain.density 的向量化重建。"""

    def __init__(self, seed: int = 0x5EED40A7) -> None:
        self.regions = OctaveNoise(seed + 11, -11, [1.0], 0.30)
        self.continents = OctaveNoise(seed + 23, -9, [1.0, 0.5], 0.30)
        self.cells = OctaveNoise(seed + 37, -4, [1.0], 0.55)
        self.terrain = OctaveNoise(seed + 53, -5, [1.0, 0.5, 0.25], 0.55)
        self.detail = OctaveNoise(seed + 71, -3, [1.0, 0.5], 0.45)

    def column(self, x, z) -> dict:
        x = np.asarray(x, dtype=np.float64)
        z = np.asarray(z, dtype=np.float64)
        cont = radial_continent(self.continents.sample(x, z), x, z)
        land_blend = np.clip((cont + 0.1) * 4.0, 0.0, 1.0)
        return {
            "region": self.regions.sample(x, z),
            "continent": cont,
            "land": smoothstep((cont - OCEAN_BOUNDARY) / 0.13),
            "base": ((80.0 * 40.0 / 384.0) * (land_blend - 1.0)
                     + (1.0 + 3.0 * land_blend) * self.terrain.sample(x, z)
                     + 0.8 * self.detail.sample(x, z)),
        }

    @staticmethod
    def _coast(y):
        t = np.clip((np.asarray(y, dtype=np.float64) + 64.0) / 384.0, 0.0, 1.0)
        return 20.0 - 40.0 * t

    def slab(self, xs, ys, z, boxes, spheres) -> np.ndarray:
        """(nx, ny) 密度；正值为岩体。"""
        xs = np.asarray(xs, dtype=np.float64)
        ys = np.asarray(ys, dtype=np.float64)
        col = self.column(xs, z)
        region = col["region"]
        land = col["land"]
        original = self._coast(ys)[None, :] + col["base"][:, None]
        value = original.copy()

        def sel(lo, hi):
            return np.nonzero((region >= lo) & (region < hi))[0]

        def fill(idx, fn):
            if idx.size:
                piece = value[idx]
                fn(xs[idx], ys, z, piece)
                value[idx] = piece

        def sh(ix, iy, zz, out):
            base = np.maximum(out, (80.0 - iy) / 16.0)
            boxes.eval(ix, iy, zz, base)
            out[...] = base

        def fo(ix, iy, zz, out):
            Xb = ix[:, None]
            Yb = iy[None, :]
            axis = Xb * 0.82 + zz * 0.57 + 48.0 * np.sin(zz / 410.0)
            u = np.broadcast_to(axis - 800.0 * np.floor(axis / 800.0), (ix.size, iy.size))
            v = Yb - self.cells.sample(Xb, zz) * 6.0
            dist = np.full((ix.size, iy.size), 1e9)
            for seg in FOLD_SEGMENTS:
                dist = np.minimum(dist, seg_dist(u, v, *seg))
            out[...] = np.maximum((128.0 - Yb) / 16.0, (30.0 - dist) / 16.0)

        def pi(ix, iy, zz, out):
            Xb = ix[:, None]
            Yb = iy[None, :]
            res = np.broadcast_to((340.0 + 35.0 * np.sin(Xb / 430.0) + 30.0 * np.sin(zz / 370.0)
                                   + self.cells.sample(Xb, zz) * 16.0 - Yb) / 16.0,
                                  (ix.size, iy.size)).copy()
            spheres.eval(ix, iy, zz, res)
            out[...] = res

        fill(sel(-9.0, SHATTERED_END - 0.05), sh)
        fill(sel(SHATTERED_END + 0.05, FOLDED_END - 0.05), fo)
        fill(sel(FOLDED_END + 0.05, PIERCED_END - 0.05), pi)

        for lo, hi, fa, fb, pivot in (
            (SHATTERED_END - 0.05, SHATTERED_END + 0.05, sh, fo, SHATTERED_END),
            (FOLDED_END - 0.05, FOLDED_END + 0.05, fo, pi, FOLDED_END),
            (PIERCED_END - 0.05, PIERCED_END + 0.05, pi, None, PIERCED_END),
        ):
            i = sel(lo, hi)
            if not i.size:
                continue
            a = np.empty((i.size, ys.size))
            fa(xs[i], ys, z, a)
            t = smoothstep((region[i] - pivot + 0.05) / 0.10)[:, None]
            if fb is None:
                value[i] = a + (original[i] - a) * t
            else:
                b = np.empty_like(a)
                fb(xs[i], ys, z, b)
                value[i] = a + (b - a) * t

        value = np.maximum(value, (8.0 - ys)[None, :] / 16.0)
        value = np.minimum(value, (720.0 - ys)[None, :] / 16.0)
        return (original + (value - original) * land[:, None]).astype(np.float32)

    def volume(self, xs, ys, zs, verbose=False):
        nx, ny, nz = xs.size, ys.size, zs.size
        boxes = ShatteredBoxes(self.cells, int(math.floor(xs[0] / 192)) - 2,
                               int(math.floor(xs[-1] / 192)) + 2,
                               int(math.floor(zs[0] / 192)) - 2,
                               int(math.floor(zs[-1] / 192)) + 2)
        spheres = PiercedSpheres(self.cells, int(math.floor(xs[0] / 256)) - 2,
                                 int(math.floor(xs[-1] / 256)) + 2,
                                 int(math.floor(zs[0] / 256)) - 2,
                                 int(math.floor(zs[-1] / 256)) + 2)
        vol = np.empty((nx, ny, nz), np.float32)
        t0 = time.time()
        for k, z in enumerate(zs):
            vol[:, :, k] = self.slab(xs, ys, float(z), boxes, spheres)
            if verbose and k and k % max(1, nz // 8) == 0:
                print(f"    slab {k}/{nz}  {time.time() - t0:5.1f}s", flush=True)
        return vol


# ── 调色板 ────────────────────────────────────────────────────────────
def tex_avg(path: str) -> np.ndarray:
    arr = np.asarray(Image.open(path).convert("RGBA"), dtype=np.float64) / 255.0
    a = arr[..., 3:4]
    return (arr[..., :3] * a).sum((0, 1)) / max(a.sum(), 1e-6)


def palette(root: str) -> dict:
    tex = os.path.join(root, "src", "main", "resources", "assets", "rotten_ruins", "textures", "block")

    def t(name):
        return tex_avg(os.path.join(tex, name))

    return {
        "grass": t("hall_grass_block_top.png") * (np.array([0x8A, 0x9A, 0x8A]) / 255.0),
        "leaves": t("hall_leaves.png") * (np.array([0x7A, 0x8A, 0x7A]) / 255.0),
        "dirt": t("hall_dirt.png"),
        "stone": t("hall_stone.png"),
        "sand": t("hall_ash_sand.png"),
        "water": np.array([0x88, 0x90, 0x98]) / 255.0,
        "fog": np.array([0xE0, 0xE4, 0xEC]) / 255.0,
        "sky": np.array([0xD8, 0xDC, 0xE8]) / 255.0,
    }


# ── 三维鸟瞰 ──────────────────────────────────────────────────────────
def render_birdview(terrain, cx, cz, W, H, half, step, dt, pal,
                    cam_h=2450.0, cam_dist=1.80, cam_target_y=430.0, cam_fov=24.0):
    xs = np.arange(cx - half, cx + half + step, step)
    zs = np.arange(cz - half, cz + half + step, step)
    ys = np.arange(0.0, HEIGHT + step, step)
    print(f"  volume {xs.size}x{ys.size}x{zs.size} = {xs.size * ys.size * zs.size / 1e6:.1f}M", flush=True)
    vol = terrain.volume(xs, ys, zs, verbose=True)
    nx, ny, nz = vol.shape
    x0, z0 = float(xs[0]), float(zs[0])
    lo = np.array([xs[0], 0.0, zs[0]], np.float64)
    hi = np.array([xs[-1], HEIGHT, zs[-1]], np.float64)

    def sampler(p):
        gx = np.clip((p[:, 0] - x0) / step, 0.0, nx - 1.001)
        gy = np.clip(p[:, 1] / step, 0.0, ny - 1.001)
        gz = np.clip((p[:, 2] - z0) / step, 0.0, nz - 1.001)
        i0 = gx.astype(np.int32); j0 = gy.astype(np.int32); k0 = gz.astype(np.int32)
        fx = (gx - i0); fy = (gy - j0); fz = (gz - k0)
        i1 = np.minimum(i0 + 1, nx - 1); j1 = np.minimum(j0 + 1, ny - 1); k1 = np.minimum(k0 + 1, nz - 1)
        c00 = vol[i0, j0, k0] * (1 - fx) + vol[i1, j0, k0] * fx
        c01 = vol[i0, j0, k1] * (1 - fx) + vol[i1, j0, k1] * fx
        c10 = vol[i0, j1, k0] * (1 - fx) + vol[i1, j1, k0] * fx
        c11 = vol[i0, j1, k1] * (1 - fx) + vol[i1, j1, k1] * fx
        return (c00 * (1 - fz) + c01 * fz) * (1 - fy) + (c10 * (1 - fz) + c11 * fz) * fy

    Rw, Rh = W, H
    eye = np.array([cx, cam_h, cz + half * cam_dist], np.float64)
    target = np.array([cx, cam_target_y, cz], np.float64)
    fwd = target - eye
    fwd /= np.linalg.norm(fwd)
    right = np.cross(fwd, np.array([0.0, 1.0, 0.0])); right /= np.linalg.norm(right)
    upv = np.cross(right, fwd)
    fovy = math.radians(cam_fov)
    aspect = Rw / Rh
    cols, rows = np.meshgrid(np.arange(Rw, dtype=np.float64), np.arange(Rh, dtype=np.float64), indexing="xy")
    uu = (2.0 * (cols + 0.5) / Rw - 1.0) * math.tan(fovy / 2.0) * aspect
    vv = (1.0 - 2.0 * (rows + 0.5) / Rh) * math.tan(fovy / 2.0)
    dirs = (fwd[None, None, :] + uu[..., None] * right[None, None, :]
            + vv[..., None] * upv[None, None, :]).reshape(-1, 3)
    dirs /= np.linalg.norm(dirs, axis=1, keepdims=True)

    with np.errstate(divide="ignore", invalid="ignore"):
        inv = 1.0 / np.where(np.abs(dirs) < 1e-9, 1e-9, dirs)
    t1v = (lo[None, :] - eye[None, :]) * inv
    t2v = (hi[None, :] - eye[None, :]) * inv
    t_enter = np.max(np.minimum(t1v, t2v), axis=1)
    t_exit = np.min(np.maximum(t1v, t2v), axis=1)

    N = dirs.shape[0]
    hit_t = np.full(N, np.inf)
    hit_p = np.zeros((N, 3))
    keep0 = (t_exit > np.maximum(t_enter, 1.0)) & (t_exit > 0)
    idx = np.nonzero(keep0)[0]
    d = dirs[idx]
    tt = np.maximum(t_enter[idx], 1.0)
    texit = t_exit[idx]
    prev = sampler(eye[None, :] + d * tt[:, None])
    early = prev > 0
    if early.any():
        hit_t[idx[early]] = tt[early]
        hit_p[idx[early]] = eye[None, :] + d[early] * tt[early][:, None]
    idx, d, tt, texit = idx[~early], d[~early], tt[~early], texit[~early]

    steps, t0 = 0, time.time()
    print(f"  marching {idx.size} rays (dt={dt}, box {2 * half:.0f} blocks) …", flush=True)
    while idx.size and steps < 4000:
        steps += 1
        tt = tt + dt
        cur = sampler(eye[None, :] + d * tt[:, None])
        crossed = cur > 0
        if crossed.any():
            lo_t = (tt[crossed] - dt)[:, None]
            hi_t = tt[crossed][:, None]
            dc = d[crossed]
            for _ in range(7):
                mid = 0.5 * (lo_t + hi_t)
                inside = (sampler(eye[None, :] + dc * mid) > 0)[:, None]
                hi_t = np.where(inside, mid, hi_t)
                lo_t = np.where(inside, lo_t, mid)
            th = 0.5 * (lo_t + hi_t)[:, 0]
            hit_t[idx[crossed]] = th
            hit_p[idx[crossed]] = eye[None, :] + dc * th[:, None]
        keep = (~crossed) & (tt < texit)
        idx, d, tt, texit = idx[keep], d[keep], tt[keep], texit[keep]
        if steps % 50 == 0:
            print(f"    step {steps:3d}  active {idx.size:7d}  {time.time() - t0:5.1f}s", flush=True)

    solid = np.isfinite(hit_t)
    color = np.zeros((N, 3))
    hstep = step * 0.75
    if solid.any():
        p = hit_p[solid]
        ex = np.array([hstep, 0.0, 0.0]); ey = np.array([0.0, hstep, 0.0]); ez = np.array([0.0, 0.0, hstep])
        g = np.stack([sampler(p + ex) - sampler(p - ex),
                      sampler(p + ey) - sampler(p - ey),
                      sampler(p + ez) - sampler(p - ez)], axis=1)
        nrm = -g / np.maximum(np.linalg.norm(g, axis=1, keepdims=True), 1e-6)
        light = np.array([-0.34, 0.86, -0.38]); light /= np.linalg.norm(light)
        diff = np.clip(nrm @ light, 0.0, 1.0)
        shade = 0.26 + 0.92 * diff
        up = np.clip(nrm[:, 1], 0.0, 1.0) ** 1.4
        py = p[:, 1]
        under = (py < SEA_LEVEL - 1)[:, None]
        top_c = np.where(under, pal["sand"][None, :] * 0.98, pal["grass"][None, :])
        side_c = np.where(under, pal["sand"][None, :] * 0.70,
                          pal["stone"][None, :] * 0.55 + pal["dirt"][None, :] * 0.45)
        base = side_c * (1 - up[:, None]) + top_c * up[:, None]
        alt = np.clip((py - 220.0) / 420.0, 0.0, 1.0)[:, None]
        base = base * (1 - 0.10 * alt) + np.array([0.86, 0.88, 0.94])[None, :] * (0.10 * alt)
        col = base * shade[:, None]
        fogf = 1.0 - np.exp(-(hit_t[solid] / 6200.0) ** 1.75)
        # 体素盒边缘淡出，隐藏采样边界切面
        edge = np.minimum(np.minimum(p[:, 0] - lo[0], hi[0] - p[:, 0]),
                          np.minimum(p[:, 2] - lo[2], hi[2] - p[:, 2]))
        e = np.clip(1.0 - edge / 520.0, 0.0, 1.0) ** 1.6
        fogf = 1.0 - (1.0 - fogf) * (1.0 - 0.86 * e)
        color[solid] = col * (1 - fogf[:, None]) + pal["fog"][None, :] * fogf[:, None]

    dy = dirs[:, 1]
    tsky = np.clip(dy * 1.6 + 0.55, 0.0, 1.0)[:, None]
    sky = pal["fog"][None, :] * (1 - tsky) + pal["sky"][None, :] * tsky
    out = np.where(solid[:, None], color, sky)

    with np.errstate(divide="ignore", invalid="ignore"):
        tw = (SEA_LEVEL - eye[1]) / np.where(np.abs(dirs[:, 1]) > 1e-6, dirs[:, 1], 1.0)
    probe = eye[None, :] + dirs * tw[:, None]
    probe[:, 1] = SEA_LEVEL - 1.0
    wet = (np.abs(dirs[:, 1]) > 1e-6) & (tw > 1.0) & (tw < hit_t) & (sampler(probe) <= 0)
    if wet.any():
        grazing = np.clip(1.0 - np.abs(dirs[wet, 1]), 0.0, 1.0)[:, None]
        wc = pal["water"][None, :] * (0.92 + 0.35 * grazing)
        a = 0.40 + 0.45 * grazing
        out[wet] = out[wet] * (1 - a) + wc * a

    rgb = np.clip(out.reshape(Rh, Rw, 3), 0, 1)
    lum = rgb @ np.array([0.299, 0.587, 0.114])
    rgb = np.clip(lum[..., None] + (rgb - lum[..., None]) * 1.22, 0, 1)
    img = np.clip(np.power(rgb, 0.96), 0, 1)
    im = Image.fromarray((img * 255).astype(np.uint8))
    dist = float(np.linalg.norm(target - eye))
    bpp = 2.0 * math.tan(fovy / 2.0) * dist * aspect / W
    return im, {"blocks_per_px": bpp, "half": half, "dist": dist, "cam_h": cam_h,
                 "pitch": math.degrees(math.atan2(cam_h - cam_target_y, half * cam_dist))}


# ── 俯视图 ────────────────────────────────────────────────────────────
def render_region_map(terrain, cx, cz, W, span, ystep, pal, Wc=360, view_xy=None):
    """高度场用粗网格扫描（Wc），配色 / 标注按最终分辨率渲染。"""
    xc = np.linspace(cx - span / 2, cx + span / 2, Wc)
    zc = np.linspace(cz - span / 2, cz + span / 2, Wc)
    ys = np.arange(0.0, HEIGHT + ystep, ystep)
    boxes = ShatteredBoxes(terrain.cells, int(math.floor(xc[0] / 192)) - 2,
                           int(math.floor(xc[-1] / 192)) + 2,
                           int(math.floor(zc[0] / 192)) - 2, int(math.floor(zc[-1] / 192)) + 2)
    spheres = PiercedSpheres(terrain.cells, int(math.floor(xc[0] / 256)) - 2,
                             int(math.floor(xc[-1] / 256)) + 2,
                             int(math.floor(zc[0] / 256)) - 2, int(math.floor(zc[-1] / 256)) + 2)
    print(f"  height scan {Wc}x{Wc} over {span:.0f} blocks ({span / Wc:.1f} 格/像素), {ys.size} y-levels …",
          flush=True)
    topc = np.full((Wc, Wc), -1.0, np.float32)      # [zi, xi]
    t0 = time.time()
    for k in range(ys.size - 1, -1, -1):
        y = float(ys[k])
        for zi in range(Wc):
            need = topc[zi] < 0
            if not need.any():
                continue
            row = terrain.slab(xc, np.array([y]), float(zc[zi]), boxes, spheres)[:, 0]
            topc[zi][need & (row > 0)] = y
        if k % 6 == 0:
            print(f"    y={y:5.0f}  {time.time() - t0:5.1f}s", flush=True)
    topc[topc < 0] = -64.0
    top = np.asarray(Image.fromarray(topc, mode="F").resize((W, W), Image.BICUBIC))

    xs = np.linspace(cx - span / 2, cx + span / 2, W)
    zs = np.linspace(cz - span / 2, cz + span / 2, W)
    region = terrain.regions.sample(xs[None, :], zs[:, None])
    band = np.digitize(region, [SHATTERED_END, FOLDED_END, PIERCED_END])
    cont = radial_continent(terrain.continents.sample(xs[None, :], zs[:, None]),
                            xs[None, :], zs[:, None])
    ocean = cont <= OCEAN_BOUNDARY

    tint = np.array([
        [0.44, 0.56, 0.70],   # 破碎之地（冷灰蓝）
        [0.88, 0.83, 0.71],   # 折叠原野（骨白）
        [0.62, 0.66, 0.49],   # 穿孔大陆（橄榄）
        [0.41, 0.60, 0.39],   # 血肉庭园（草绿）
    ])
    base = tint[band]

    dz, dx = np.gradient(top, span / W)
    slope = np.clip(np.abs(dx) * 0.35 + np.abs(dz) * 0.35, 0, 1)
    shade = 0.86 + 0.30 * np.clip(-dx * 0.45 - dz * 0.65 + 0.30, 0.0, 1.2)
    relief = np.clip((top - 60.0) / 520.0, 0, 1)
    rgb = base * (0.86 + 0.24 * relief[..., None]) * shade[..., None]
    rgb = rgb * (1 - 0.10 * slope[..., None])

    depth = np.clip((SEA_LEVEL - top) / 70.0, 0.0, 1.0)
    wat = pal["water"][None, None, :] * (0.94 - 0.20 * depth[..., None]) + \
        np.array([0.94, 0.96, 0.99])[None, None, :] * (0.20 * depth[..., None])
    rgb = np.where(ocean[..., None], wat, rgb)

    im = Image.fromarray((np.clip(rgb, 0, 1) * 255).astype(np.uint8))
    d = ImageDraw.Draw(im)
    # 区域边界：只在陆地上画，海面下没有群系边界
    bnd = np.zeros((W, W), bool)
    bnd[:, 1:] |= band[:, 1:] != band[:, :-1]
    bnd[1:, :] |= band[1:, :] != band[:-1, :]
    yy, xx = np.nonzero(bnd & ~ocean)
    for y_, x_ in zip(yy, xx):
        im.putpixel((int(x_), int(y_)), (66, 72, 82))

    # 群系名标注：取“同类邻居最多”的位置，并保持互相不重叠
    k = max(4, int(0.11 * W))
    idx_lo = np.clip(np.arange(W) - k, 0, W)
    idx_hi = np.clip(np.arange(W) + k, 0, W)
    placed = []
    for b, name in enumerate(("破碎之地", "折叠原野", "穿孔大陆", "血肉庭园")):
        m = (band == b) & ~ocean
        if not m.any():
            continue
        ii = np.zeros((W + 1, W + 1), np.int64)
        ii[1:, 1:] = np.cumsum(np.cumsum(m.astype(np.int64), 0), 1)
        c = (ii[np.ix_(idx_hi, idx_hi)] - ii[np.ix_(idx_lo, idx_hi)]
             - ii[np.ix_(idx_hi, idx_lo)] + ii[np.ix_(idx_lo, idx_lo)])
        c[~m] = -1
        rad = int(0.17 * W)
        px = py = 0
        for _ in range(14):
            py, px = np.unravel_index(int(np.argmax(c)), c.shape)
            if c[py, px] < 0:
                break
            if all((px - qx) ** 2 + (py - qy) ** 2 > rad * rad for qx, qy in placed):
                break
            c[max(0, py - rad):py + rad, max(0, px - rad):px + rad] = -1
        if c[py, px] < 0:
            continue
        placed.append((int(px), int(py)))
        d.text((int(px), int(py)), name, font=font(26, True), fill=(24, 28, 34), anchor="mm",
               stroke_width=5, stroke_fill=(252, 252, 252))
    # 视点与剖面线
    view = view_xy if view_xy is not None else (cx, cz)
    vx = (view[0] - (cx - span / 2)) / span * W
    vy = (view[1] - (cz - span / 2)) / span * W
    d.ellipse([vx - 10, vy - 10, vx + 10, vy + 10], outline=(226, 62, 62), width=3)
    d.line([max(6.0, vx - W * 0.42), vy, min(W - 6.0, vx + W * 0.42), vy], fill=(226, 62, 62), width=2)
    d.text((max(10.0, vx - W * 0.42), vy - 28), "① 鸟瞰视点 / ③ 剖面线", font=font(21, True),
           fill=(226, 62, 62), stroke_width=4, stroke_fill=(255, 255, 255))
    # 内圈 / 外圈参考环（以世界原点 (0,0) 为圆心）
    ox = (0.0 - (cx - span / 2)) / span * W
    oy = (0.0 - (cz - span / 2)) / span * W
    for radius in (RADIAL_INNER, RADIAL_OUTER):
        rr = radius / span * W
        d.ellipse([ox - rr, oy - rr, ox + rr, oy + rr], outline=(255, 255, 255), width=2)
        d.text((ox + rr * 0.70, oy - rr * 0.72), f"{radius:.0f}",
               font=font(18, True), fill=(250, 250, 252), stroke_width=3,
               stroke_fill=(24, 28, 34))
    # 比例尺 1000 格
    bar = 1000.0 / (span / W)
    bx0 = W - 40 - bar
    d.line([bx0, W - 34, bx0 + bar, W - 34], fill=(250, 250, 252), width=3)
    d.text((bx0 + bar / 2, W - 62), "1000 格", font=font(19, True), fill=(20, 24, 30), anchor="mm",
           stroke_width=4, stroke_fill=(252, 252, 252))
    return im, top, span


def land_ratio_curve(terrain, rmax=9000.0, samples=900000, bins=90):
    """按半径统计「陆地（大陆值 > 0.05）」占比，用于验证径向衰减。"""
    rng = np.random.default_rng(7)
    r = rmax * np.sqrt(rng.random(samples))
    a = rng.random(samples) * (2.0 * math.pi)
    x = r * np.cos(a)
    z = r * np.sin(a)
    cont = radial_continent(terrain.continents.sample(x, z), x, z)
    land = (cont > OCEAN_BOUNDARY).astype(np.float64)
    edges = np.linspace(0.0, rmax, bins + 1)
    idx = np.clip(np.digitize(r, edges) - 1, 0, bins - 1)
    counts = np.bincount(idx, minlength=bins).astype(np.float64)
    hits = np.bincount(idx, weights=land, minlength=bins)
    frac = np.where(counts > 0, hits / np.maximum(counts, 1.0), 0.0)
    centres = 0.5 * (edges[1:] + edges[:-1])
    smooth_frac = np.convolve(np.pad(frac, 1, mode='edge'), np.ones(3) / 3.0, mode='valid')
    return centres, smooth_frac


# ── 垂直剖面 ──────────────────────────────────────────────────────────
def render_section(terrain, cx, cz, z, W, H, span, pal):
    xs = np.linspace(cx - span / 2, cx + span / 2, W)
    ys = np.linspace(HEIGHT, 0.0, H)
    boxes = ShatteredBoxes(terrain.cells, int(math.floor(xs[0] / 192)) - 2,
                           int(math.floor(xs[-1] / 192)) + 2,
                           int(math.floor(z / 192)) - 2, int(math.floor(z / 192)) + 2)
    spheres = PiercedSpheres(terrain.cells, int(math.floor(xs[0] / 256)) - 2,
                             int(math.floor(xs[-1] / 256)) + 2,
                             int(math.floor(z / 256)) - 2, int(math.floor(z / 256)) + 2)
    dens = terrain.slab(xs, ys, z, boxes, spheres).T      # (H, W)，行 = y（从高到低）
    solid = dens > 0

    vert = np.linspace(0.0, 1.0, H)[:, None, None]
    air = pal["sky"] * 0.58 + pal["fog"] * 0.42
    img = air[None, None, :] * (1 - 0.12 * vert) + pal["fog"][None, None, :] * (0.12 * vert)
    img = np.broadcast_to(img, (H, W, 3)).copy()

    depth = np.clip(np.arange(H) / H, 0, 1)[:, None, None]
    strata = 0.93 + 0.07 * np.sin(ys[:, None, None] * 0.55)
    body = pal["stone"][None, None, :] * (0.90 + 0.75 * depth) * strata
    # 表层：最上一格草方块，其下一格泥土
    toprow = np.zeros((H, W), bool)
    toprow[1:] = solid[1:] & ~solid[:-1]
    under = np.zeros((H, W), bool)
    under[2:] = solid[2:] & ~solid[1:-1]
    body = np.where(under[:, :, None], pal["dirt"][None, None, :] * 0.85, body)
    body = np.where(toprow[:, :, None], pal["grass"][None, None, :] * 1.05, body)
    body = np.where(solid[:, :, None], body, img)

    water = (~solid) & (ys[:, None] <= SEA_LEVEL)
    body = np.where(water[:, :, None], pal["water"][None, None, :] * 0.92, body)
    return Image.fromarray((np.clip(body, 0, 1) * 255).astype(np.uint8))


# ── 海报 ──────────────────────────────────────────────────────────────
def font(size: int, bold: bool = False):
    path = "C:/Windows/Fonts/msyhbd.ttc" if bold else "C:/Windows/Fonts/msyh.ttc"
    try:
        return ImageFont.truetype(path, size)
    except Exception:
        return ImageFont.load_default()


def compose(bird, rmap, sect, info, curve, out_path):
    W, H = 2480, 1730
    t = np.linspace(0, 1, H)[:, None, None]
    grad = np.broadcast_to(np.array([24, 25, 30]) * (1 - t) + np.array([13, 14, 17]) * t, (H, W, 3))
    canvas = Image.fromarray(grad.astype(np.uint8))
    d = ImageDraw.Draw(canvas)

    d.text((60, 40), "腐朽之疫：王庭 · 血肉庭园维度", font=font(46, True), fill=(238, 240, 245))
    d.text((60, 104), "世界生成 · 径向分布预览", font=font(46, True), fill=(142, 150, 165))
    d.text((64, 174),
           "rotten_ruins:heall   ·   Y 0–767   海平面 96   5 群系   ·   "
           "大陆值按半径重映射（RadialFalloff）：中心加密 → 外延稀疏 → 外圈连续外海",
           font=font(21), fill=(126, 134, 148))

    # ── ① 鸟瞰
    bx, by, bw, bh = 60, 218, 1560, 900
    canvas.paste(bird, (bx, by))
    d.rectangle([bx, by, bx + bw - 1, by + bh - 1], outline=(60, 64, 72), width=2)
    d.rectangle([bx, by, bx + bw - 1, by + 46], fill=(15, 16, 19))
    d.text((bx + 18, by + 11), "① 鸟瞰：破碎之地   192 格网格 / 每格三层旋转立方体（边长 80–148）",
           font=font(22, True), fill=(228, 232, 240))
    bar = int(round(500.0 / info["blocks_per_px"]))
    d.line([bx + bw - 40 - bar, by + bh - 44, bx + bw - 40, by + bh - 44], fill=(236, 240, 246), width=3)
    d.line([bx + bw - 40 - bar, by + bh - 50, bx + bw - 40 - bar, by + bh - 38], fill=(236, 240, 246), width=3)
    d.line([bx + bw - 40, by + bh - 50, bx + bw - 40, by + bh - 38], fill=(236, 240, 246), width=3)
    d.text((bx + bw - 40 - bar, by + bh - 74), "500 格", font=font(18), fill=(236, 240, 246))
    vis_w = info["blocks_per_px"] * 1560
    vis_h = info["blocks_per_px"] * 900
    d.rectangle([bx + 16, by + bh - 60, bx + 16 + 560, by + bh - 18], fill=(12, 13, 16))
    d.text((bx + 30, by + bh - 54),
           f"视野约 {vis_w:,.0f} × {vis_h:,.0f} 格　相机 Y={info['cam_h']:.0f}　"
           f"俯角约 {info['pitch']:.0f}°",
           font=font(19), fill=(206, 212, 222))

    # ── ② 群系分区
    mx, my, mw = 1650, 218, 770
    canvas.paste(rmap, (mx, my))
    d.rectangle([mx, my, mx + mw - 1, my + mw - 1], outline=(60, 64, 72), width=2)
    d.rectangle([mx, my, mx + mw - 1, my + 46], fill=(15, 16, 19))
    d.text((mx + 18, my + 11), "② 群系与径向衰减   约 11000×11000 格（俯视）",
           font=font(22, True), fill=(228, 232, 240))

    # ── ③ 剖面
    sx, sy, sw, sh = 60, 1140, 1560, 300
    canvas.paste(sect, (sx, sy))
    d.rectangle([sx, sy, sx + sw - 1, sy + sh - 1], outline=(60, 64, 72), width=2)
    d.rectangle([sx, sy, sx + sw - 1, sy + 40], fill=(15, 16, 19))
    d.text((sx + 18, sy + 8), "③ 垂直剖面（x–y 切片，与 ① 同一点位、同一密度场）",
           font=font(20, True), fill=(228, 232, 240))

    def ypx(v):
        return sy + (1.0 - v / float(HEIGHT)) * (sh - 1)

    for v, label in ((720.0, "Y 720 · 以上强制留空"), (544.0, "Y 544 · 第三层岛心"),
                     (376.0, "Y 376 · 第二层岛心"), (208.0, "Y 208 · 第一层岛心"),
                     (SEA_LEVEL, "Y 96 · 海平面")):
        yy = int(round(ypx(v)))
        col = (255, 255, 255) if v == SEA_LEVEL else (140, 146, 158)
        d.line([sx + 1, yy, sx + sw - 2, yy], fill=col, width=1)
        f = font(15)
        tw = d.textlength(label, font=f)
        d.rectangle([sx + 10, yy - 10, sx + 24 + tw, yy + 10], fill=(12, 13, 16))
        d.text((sx + 16, yy - 9), label, font=f, fill=(214, 220, 230))

    # ── 陆地基率曲线
    cx0, cy0, cw, ch = 1650, 1012, 770, 176
    d.rectangle([cx0, cy0, cx0 + cw - 1, cy0 + ch - 1], fill=(15, 16, 19), outline=(60, 64, 72))
    d.text((cx0 + 16, cy0 + 10), "陆地占比随半径衰减（按环平均，本图种子）",
           font=font(19, True), fill=(228, 232, 240))
    px0, py0, px1, py1 = cx0 + 62, cy0 + 52, cx0 + cw - 22, cy0 + ch - 34
    radii, frac = curve
    rmax = float(radii[-1])
    for f in (0.0, 0.25, 0.5, 0.75, 1.0):
        yy = py1 - f * (py1 - py0)
        d.line([px0, yy, px1, yy], fill=(44, 48, 56), width=1)
        d.text((px0 - 12, yy - 8), f"{int(f * 100)}%", font=font(14), fill=(128, 136, 150), anchor="ra")
    for radius, tag in ((RADIAL_INNER, "内圈 1500"), (RADIAL_OUTER, "外圈 5600")):
        xx = px0 + radius / rmax * (px1 - px0)
        d.line([xx, py0, xx, py1], fill=(120, 128, 142), width=1)
        d.text((xx, py0 - 16), tag, font=font(14), fill=(158, 166, 180), anchor="ma")
    keep = radii >= 120.0
    pts = [(px0 + r / rmax * (px1 - px0), py1 - f * (py1 - py0)) for r, f in zip(radii[keep], frac[keep])]
    d.line(pts, fill=(232, 198, 120), width=3)
    d.text((px1, py1 + 8), "半径 →", font=font(14), fill=(128, 136, 150), anchor="ra")
    d.text((px0, py1 + 8), "0", font=font(14), fill=(128, 136, 150))

    # ── 规则
    x2, y2 = 1650, 1206
    d.text((x2, y2), "生成规则（源码要点）", font=font(23, True), fill=(228, 232, 240))
    notes = [
        "大陆值 = 原噪声 + 中心加成，再按半径混向常量外海 −0.55",
        "内圈 ≤1500 全加成；1500–5600 平滑过渡；≥5600 方差归零",
        "群系与地貌共用同一个重映射节点，海岸线与浮岛同步外稀",
        "破碎之地 192 格网格 × 3 层，岛心 Y≈208 / 376 / 544",
        "折叠原野 800 格一组折面，厚 30 的斜切层可折返悬挑",
        "穿孔大陆 Y≈340 被两层半径 82–116 球洞切穿",
    ]
    for i, txt in enumerate(notes):
        d.text((x2, y2 + 38 + i * 30), "· " + txt, font=font(16), fill=(146, 154, 168))

    # ── 图例
    ly = 1478
    d.text((60, ly), "群系与地貌", font=font(26, True), fill=(228, 232, 240))
    items = [
        ("破碎之地  shattered_lands", "区域值 < -0.35", (0.55, 0.64, 0.73)),
        ("折叠原野  folded_fields", "-0.35 ~ -0.05", (0.84, 0.80, 0.72)),
        ("穿孔大陆  pierced_continent", "-0.05 ~ 0.25", (0.66, 0.69, 0.58)),
        ("血肉庭园  flesh_marrow", "> 0.25（原庭院地貌）", (0.47, 0.60, 0.42)),
        ("王庭海洋  hall_ocean", "大陆值 ≤ 0.05", (0.53, 0.56, 0.60)),
    ]
    for i, (name, cond, rgb) in enumerate(items):
        x = 60 + i * 470
        d.rectangle([x, ly + 54, x + 28, ly + 82],
                    fill=tuple(int(c * 255) for c in rgb), outline=(96, 100, 108))
        d.text((x + 38, ly + 46), name, font=font(20, True), fill=(216, 220, 228))
        d.text((x + 38, ly + 74), cond, font=font(17), fill=(134, 142, 156))

    d.line([60, 1586, W - 60, 1586], fill=(46, 50, 58), width=1)
    d.text((60, 1604),
           "噪声为等价近似实现（相同首八度 / 幅度 / 波长 / 归一化）：地貌结构可信，岛屿位置不对应真实种子；"
           "方块取色来自 assets/rotten_ruins/textures/block 实际贴图与群系 grassColor(0x8A9A8A)。",
           font=font(18), fill=(118, 124, 136))
    d.text((60, 1638),
           "渲染 tools/preview/surreal_overview.py · 纯规则重建，不启动客户端、不读存档 · 全部为静态计算，未做游戏内实机验证",
           font=font(18), fill=(118, 124, 136))
    canvas.save(out_path)


# ── 入口 ──────────────────────────────────────────────────────────────
def pick_center(terrain, band: int = 0, span: float = 9000.0, max_radius: float = 1600.0):
    """在中心密集区里找一块“区域值贴近目标群系、且是陆地”的点位。"""
    axis = np.arange(-span / 2, span / 2, 24.0)
    GX, GZ = np.meshgrid(axis, axis, indexing="ij")
    reg = terrain.regions.sample(GX, GZ)
    cont = radial_continent(terrain.continents.sample(GX, GZ), GX, GZ)
    want = [-0.62, -0.22, 0.10, 0.55][band]
    inside = np.hypot(GX, GZ) <= max_radius
    score = np.where(inside & (cont > 0.30), np.abs(reg - want), 1e6)
    i, j = np.unravel_index(np.argmin(score), score.shape)
    return float(GX[i, j]), float(GZ[i, j])


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    ap.add_argument("--out", default="docs/preview")
    ap.add_argument("--quality", default="final", choices=["draft", "final"])
    ap.add_argument("--seed", type=int, default=0x5EED40A7)
    ap.add_argument("--bird-only", action="store_true", help="只渲染 ① 以便快速调整机位")
    ap.add_argument("--cam-h", type=float, default=2450.0)
    ap.add_argument("--cam-dist", type=float, default=1.80)
    ap.add_argument("--cam-fov", type=float, default=24.0)
    args = ap.parse_args()

    out = os.path.join(args.root, args.out)
    os.makedirs(out, exist_ok=True)
    pal = palette(args.root)
    terrain = Terrain(args.seed)

    if args.quality == "draft":
        bw, bh, fw, fh = 780, 450, 1560, 900
        half, step, dt = 1600.0, 12.0, 10.0
        mw, span, ystep, wc = 770, 11000.0, 96.0, 240
    else:
        bw, bh, fw, fh = 1200, 692, 1560, 900
        half, step, dt = 1600.0, 8.0, 8.0
        mw, span, ystep, wc = 770, 11000.0, 24.0, 440

    cx, cz = pick_center(terrain, 0)
    print(f"center = ({cx:.0f}, {cz:.0f})  r={math.hypot(cx, cz):.0f}", flush=True)

    print("[1/3] birdview …", flush=True)
    bird, info = render_birdview(terrain, cx, cz, bw, bh, half, step, dt, pal,
                                 cam_h=args.cam_h, cam_dist=args.cam_dist, cam_fov=args.cam_fov)
    info["blocks_per_px"] *= bw / fw
    bird = bird.filter(ImageFilter.GaussianBlur(0.5)).resize((fw, fh), Image.LANCZOS)
    bird.save(os.path.join(out, "birdview.png"))
    if args.bird_only:
        print("done →", out, flush=True)
        return

    print("[2/3] region map …", flush=True)
    rmap, _, _ = render_region_map(terrain, 0.0, 0.0, mw, span, ystep, pal, Wc=wc, view_xy=(cx, cz))
    rmap.save(os.path.join(out, "regionmap.png"))

    print("[3/3] section …", flush=True)
    sect = render_section(terrain, cx, cz, cz, 1560, 300, half * 2.0, pal)
    sect.save(os.path.join(out, "section.png"))

    curve = land_ratio_curve(terrain)
    print("  land ratio:", ", ".join(f"{r:.0f}:{f*100:.0f}%" for r, f in zip(curve[0][::8], curve[1][::8])),
          flush=True)
    compose(bird, rmap, sect, info, curve, os.path.join(out, "overview.png"))
    print("done →", out, flush=True)


if __name__ == "__main__":
    main()
