#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""地貌离线预览器（开发用，不进 jar）。

把 `docs/TECH_SPEC_LANDFORMS.md` 里的三个地貌算法（崖壁/方山、阶地/冲积扇、喀斯特）
复刻成 numpy，跑在「合成地形 + 合成岩性柱」上，用来在没编译、没进游戏之前回答三个问题：

    1. mask 尺度对不对（台地是不是 800 格左右一片、会不会糊成一整块）；
    2. 算法形态对不对（台缘是不是垂直崖、阶地是不是 4–7 格一级）；
    3. 参数会不会过火（下切 48 格会不会把山切穿、喀斯特洼地会不会连成海）。

用法：
    py tools/dev/landform_preview.py                     # 默认种子，出 before/after/masks/section
    py tools/dev/landform_preview.py --seed 12345 --size 768 --scale 8
    py tools/dev/landform_preview.py --stats             # 只看数字

输出到 `_landform_preview/`（已 gitignore）。

注意：这里的地形与岩性柱是**合成**的（真实地形在 MC 里由 vanilla 噪声给出，
真实岩性柱由 `CachedColumn` 给出）。合成柱按真实 `RockClass` 的硬度表搭，
所以"硬盖层保护软岩"的比例是可信的；但绝对高度分布不代表游戏内分布。
"""

import argparse
import math
import os
import sys

import numpy as np
from PIL import Image

MASK64 = (1 << 64) - 1
C1 = 0x9E3779B97F4A7C15
C2 = 0xC6A4A7935BD1E995

SEA_LEVEL = 63

# ── RockClass 硬度（RockClass.java:74），只抄预览用得到的 ──
HARDNESS = {
    "CLAYSTONE": 0.8, "SHALE": 0.8, "CHALK": 0.8,
    "SANDSTONE": 1.2, "SILTSTONE": 1.2, "MUDSTONE": 1.2, "TUFF": 1.2,
    "LIMESTONE": 2.0, "CONGLOMERATE": 2.0, "MARBLE": 2.0, "CATACLASITE": 2.0,
    "DOLOMITE": 3.0, "CHERT": 3.0, "GRANITE": 3.0, "GRANODIORITE": 3.0,
    "DIORITE": 3.0, "BASALT": 3.0, "ANDESITE": 3.0, "RHYOLITE": 3.0,
    "SLATE": 3.0, "PHYLLITE": 3.0, "SCHIST": 3.0, "MYLONITE": 3.0,
    "GABBRO": 4.0, "PERIDOTITE": 4.0, "QUARTZITE": 4.0, "GNEISS": 4.0,
    "AMPHIBOLITE": 4.0, "GRANULITE": 4.0, "HORNFELS": 4.0,
}
HARD_MIN = 3.0  # RockHardness.HARD
CARBONATES = {"LIMESTONE", "DOLOMITE", "CHALK", "MARBLE"}

# 岩性柱原型：与真实地层柱同构（软岩打底、硬盖层压顶、碳酸盐台地）
ARCHETYPES = {
    "mesa": [("SANDSTONE", 24, 0.40), ("SHALE", 16, 0.35), ("BASALT", 12, 0.25),
             ("SANDSTONE", 30, 0.30), ("SHALE", 26, 0.30), ("DOLOMITE", 18, 0.20)],
    "karst": [("LIMESTONE", 46, 0.30), ("SHALE", 12, 0.25), ("DOLOMITE", 44, 0.25)],
    "plain": [("MUDSTONE", 20, 0.30), ("SANDSTONE", 26, 0.30), ("QUARTZITE", 14, 0.20),
              ("SILTSTONE", 30, 0.30), ("GRANITE", 18, 0.20)],
}

COLOR = {
    "BOULDER_CONGLOMERATE": (108, 92, 78), "CONGLOMERATE": (122, 104, 86),
    "SANDSTONE": (214, 198, 150), "SILTSTONE": (196, 178, 138),
    "SHALE": (86, 88, 92), "MUDSTONE": (132, 124, 116), "CLAYSTONE": (168, 160, 150),
    "LIMESTONE": (198, 198, 190), "DOLOMITE": (222, 216, 200),
    "CHERT": (150, 150, 150), "CHALK": (238, 238, 232),
    "GRANITE": (190, 148, 136), "GRANODIORITE": (176, 170, 162), "DIORITE": (188, 188, 188),
    "GABBRO": (58, 62, 64), "PERIDOTITE": (78, 108, 62),
    "BASALT": (48, 50, 54), "ANDESITE": (140, 140, 138), "RHYOLITE": (206, 176, 176),
    "TUFF": (128, 126, 118), "SLATE": (78, 88, 100), "PHYLLITE": (104, 124, 106),
    "SCHIST": (146, 146, 148), "MARBLE": (232, 230, 224), "QUARTZITE": (206, 204, 200),
    "GNEISS": (168, 162, 156), "AMPHIBOLITE": (44, 50, 46), "GRANULITE": (176, 162, 140),
    "CATACLASITE": (104, 102, 98), "MYLONITE": (150, 148, 142), "HORNFELS": (40, 40, 42),
}

P = {
    # 地形合成（不是地表模型，只是给地貌算法一个像样的载体）
    "h_base": 60.0, "h_cont": 30.0, "h_hill": 12.0, "h_detail": 4.0,
    # mask 尺度（TECH_SPEC_LANDFORMS §三）
    "mesa_scale": 0.0012, "terrace_scale": 0.0018, "karst_scale": 0.0015, "fan_scale": 0.0024,
    "mask_start": 0.15, "mask_full": 0.55, "min_weight": 0.25,
    # 方山
    "mesa_max_cut": 48, "mesa_scan": 40, "mesa_flat_extra": (0, 4),
    # 阶地
    "terrace_slope_max": 1.5,
    "terrace_base": SEA_LEVEL + 2, "terrace_step": (4.0, 7.0), "terrace_soft": 0.35,
    # 喀斯特
    "karst_sink_scale": 0.006, "karst_tower_scale": 0.004,
    "karst_sink": (1.0, 7.0), "karst_tower_start": 0.62, "karst_tower_full": 0.80,
    "karst_tower_amp": (2.0, 6.0),
}


# ──────────────────────────────────────────────────────────────
# 噪声（与 GeoNoise 同构：值噪声 + smoothstep，numpy 向量化）
# ──────────────────────────────────────────────────────────────

def _mix64(x):
    x = x.astype(np.uint64, copy=False)
    x = (x ^ (x >> np.uint64(30))) * np.uint64(0xBF58476D1CE4E5B9)
    x = (x ^ (x >> np.uint64(27))) * np.uint64(0x94D049BB133111EB)
    x = x ^ (x >> np.uint64(31))
    return x


def _hash_unit(ix, iz, seed):
    h = _mix64(ix.astype(np.uint64) * np.uint64(C1) ^ iz.astype(np.uint64) * np.uint64(C2)
               ^ np.uint64(seed & MASK64))
    return (h & np.uint64(0xFFFFFFFF)).astype(np.float64) / float(0x7FFFFFFF) - 1.0


def _smooth(t):
    return t * t * (3.0 - 2.0 * t)


def perlin(x, z, seed, scale=1.0):
    fx = np.asarray(x, dtype=np.float64) * scale
    fz = np.asarray(z, dtype=np.float64) * scale
    ix = np.floor(fx).astype(np.int64)
    iz = np.floor(fz).astype(np.int64)
    tx = _smooth(fx - ix)
    tz = _smooth(fz - iz)
    v00 = _hash_unit(ix, iz, seed)
    v10 = _hash_unit(ix + 1, iz, seed)
    v01 = _hash_unit(ix, iz + 1, seed)
    v11 = _hash_unit(ix + 1, iz + 1, seed)
    return (v00 * (1 - tx) + v10 * tx) * (1 - tz) + (v01 * (1 - tx) + v11 * tx) * tz


def smoothstep(a, b, v):
    t = np.clip((v - a) / (b - a), 0.0, 1.0)
    return _smooth(t)


def ridged(x, z, seed, scale):
    return 1.0 - np.abs(perlin(x, z, seed, scale))


def fbm(x, z, seed, scale, octaves):
    out = np.zeros_like(x, dtype=np.float64)
    amp, sc = 1.0, scale
    norm = 0.0
    for _ in range(octaves):
        out += amp * perlin(x, z, seed, sc)
        norm += amp
        amp *= 0.5
        sc *= 2.0
    return out / norm


# ──────────────────────────────────────────────────────────────
# 合成地形与岩性柱
# ──────────────────────────────────────────────────────────────

def build_terrain(x, z, seed):
    cont = fbm(x, z, seed + 11, 0.0016, 2)
    mid = fbm(x, z, seed + 77, 0.004, 2)
    hills = fbm(x, z, seed + 22, 0.008, 3)
    detail = fbm(x, z, seed + 33, 0.03, 2)
    mountain = smoothstep(0.15, 0.75, fbm(x, z, seed + 44, 0.0011, 2))
    h = (P["h_base"] + P["h_cont"] * cont + 16.0 * mid + P["h_hill"] * hills
         + P["h_detail"] * detail
         + 60.0 * mountain * smoothstep(-0.05, 0.65, fbm(x, z, seed + 55, 0.003, 2)) ** 1.3)
    return h


def _arch_cap(x, z, seed, arch):
    """返回该原型柱：第一个硬层的顶（深度，格）与顶层是否碳酸盐。"""
    depth = np.zeros(x.shape)
    first = np.full(x.shape, 1e9)
    found = np.zeros(x.shape, dtype=bool)
    carbonate = None
    for i, (rock, base, var) in enumerate(arch):
        jitter = perlin(x, z, seed + 101 + i, 0.012)
        thick = np.maximum(1.0, base * np.clip(1.0 + 0.9 * var * jitter, 0.4, 1.9))
        top = depth
        depth = top + thick
        if i == 0:
            carbonate = np.full(x.shape, rock in CARBONATES, dtype=bool)
        if HARDNESS.get(rock, 2.0) >= HARD_MIN:
            first = np.where(found, first, top)
            found = np.ones(x.shape, dtype=bool)
    if carbonate is None:
        carbonate = np.zeros(x.shape, dtype=bool)
    return np.where(found, first, 80.0), carbonate


def build_column_fields(x, z, seed):
    """按区域选一套原型柱，返回 cap（到第一个硬层的深度）与 carbonate（顶层岩性）。"""
    prov = fbm(x, z, seed + 66, 0.0013, 1)
    is_karst = prov > 0.18
    is_mesa = (~is_karst) & (fbm(x, z, seed + 67, 0.0011, 1) > -0.10)

    cap_m, car_m = _arch_cap(x, z, seed, ARCHETYPES["mesa"])
    cap_k, car_k = _arch_cap(x, z, seed, ARCHETYPES["karst"])
    cap_p, car_p = _arch_cap(x, z, seed, ARCHETYPES["plain"])

    cap = np.where(is_karst, cap_k, np.where(is_mesa, cap_m, cap_p))
    car = np.where(is_karst, car_k, np.where(is_mesa, car_m, car_p))
    return dict(cap=cap, carbonate=car)


# ──────────────────────────────────────────────────────────────
# 三种地貌
# ──────────────────────────────────────────────────────────────

def masks(x, z, seed):
    m = smoothstep(P["mask_start"], P["mask_full"], perlin(x, z, seed + 201, P["mesa_scale"]))
    t = smoothstep(P["mask_start"], P["mask_full"], perlin(x, z, seed + 202, P["terrace_scale"]))
    k = smoothstep(P["mask_start"], P["mask_full"], perlin(x, z, seed + 203, P["karst_scale"]))
    return m, t, k


def slope_of(h, scale):
    """相邻列的落差（格/列），与 Java 的 columnSlope 同义。"""
    gy, gx = np.gradient(h, scale)
    return np.maximum(np.abs(gx), np.abs(gy))


def local_relief(h, scale, window_blocks=32):
    """本地相对高度：本列 - 方圆 window 格的均值（格）。"""
    k = max(1, int(window_blocks / scale))
    pad = np.pad(h, k, mode="edge")
    cs = np.cumsum(np.cumsum(pad, axis=0), axis=1)
    cs = np.pad(cs, ((1, 0), (1, 0)))
    win = 2 * k + 1
    s = cs[win:, win:] - cs[:-win, win:] - cs[win:, :-win] + cs[:-win, :-win]
    mean = s / (win * win)
    return h - mean


def apply_landforms(h, x, z, seed, scale, fields):
    m, t, k = masks(x, z, seed)
    slope = slope_of(h, scale)

    # ── 方山：区域剥蚀到硬盖层，盖层保护下的残余 → 平顶方山 + 环形陡崖 ──
    # 关键：剥蚀的是**四周**，残余（core）保留在盖层高度上，这样才有"桌山立在低地之上"的形态；
    # 如果只把 mask 核心往下切，得到的是盆地不是方山。
    cap = np.minimum(fields["cap"], P["mesa_scan"])
    relief = np.clip(cap, 0, P["mesa_max_cut"])
    region = smoothstep(0.10, 0.45, m)                       # 发生剥蚀的区域
    envelope = smoothstep(0.20, 0.50, m)                        # 只在 mask 强区释放 core 保护，消除环形空洞
    core = smoothstep(0.35, 0.65, perlin(x, z, seed + 501, 0.006)) * envelope  # 残余（受盖层保护）
    cut = relief * region * (1.0 - core)
    cut = np.where((h - cut) < SEA_LEVEL + 2, np.maximum(0.0, h - SEA_LEVEL - 2), cut)
    mesa_h = h - cut
    # 剥到底的列做一点点"平顶抖动"，避免形成绝对平面
    flat = (cut >= relief - 1.0) & (relief > 3.0)
    extra = np.random.default_rng(int(seed) & 0xFFFF).uniform(
        P["mesa_flat_extra"][0], P["mesa_flat_extra"][1], h.shape)
    mesa_h = np.where(flat, mesa_h - extra, mesa_h)
    rel = local_relief(h, scale, 32)

    # ── 阶地：缓坡河谷里把高度量化成台阶 ──
    terr_ok = ((slope <= P["terrace_slope_max"]) & (rel < 8.0)
               & (h > SEA_LEVEL + 1) & (h < 120) & (t > P["min_weight"]))
    step = P["terrace_step"][0] + (P["terrace_step"][1] - P["terrace_step"][0]) * (
        0.5 + 0.5 * perlin(x, z, seed + 301, 0.004))
    base = P["terrace_base"]
    kk = np.floor((h - base) / step)
    terr_h = base + kk * step + P["terrace_soft"] * step * t
    terr_h = np.where(terr_ok, terr_h, h)

    # ── 喀斯特：溶蚀洼地 + 残丘 ──
    kar_ok = fields["carbonate"] & (k > P["min_weight"]) & (h > SEA_LEVEL + 1)
    sink_n = perlin(x, z, seed + 401, P["karst_sink_scale"])
    sink = P["karst_sink"][0] + (P["karst_sink"][1] - P["karst_sink"][0]) * \
        smoothstep(0.45, 0.85, sink_n)
    tower_n = perlin(x, z, seed + 402, P["karst_tower_scale"])
    tower = smoothstep(P["karst_tower_start"], P["karst_tower_full"], tower_n)
    tower_amp = P["karst_tower_amp"][0] + (P["karst_tower_amp"][1] - P["karst_tower_amp"][0]) * \
        (0.5 + 0.5 * perlin(x, z, seed + 403, 0.01))
    kar_h = h - sink + tower_amp * tower
    kar_h = np.where(kar_ok, kar_h, h)

    # 互斥：权重最大者生效（方山 > 喀斯特 > 阶地）
    w_m = np.where((m > P["min_weight"]) & (cut > 1.5), m, 0.0)
    w_k = np.where(kar_ok, k, 0.0)
    w_t = np.where(terr_ok, t, 0.0)
    out = h.copy()
    out = np.where(w_t > 0, terr_h, out)
    out = np.where(w_k >= w_t, kar_h, out)
    out = np.where(w_m > 0, mesa_h, out)

    kind = np.where(w_m > 0, 1, np.where(w_k > 0, 3, np.where(w_t > 0, 2, 0)))
    return out, kind, (w_m, w_t, w_k)


# ──────────────────────────────────────────────────────────────
# 渲染
# ──────────────────────────────────────────────────────────────

def shade(h, scale):
    gy, gx = np.gradient(h, scale)
    nx = -gx
    ny = np.ones_like(h)
    nz = -gy
    norm = np.sqrt(nx * nx + ny * ny + nz * nz)
    lx, ly, lz = -0.55, 0.72, -0.42
    lam = np.clip((nx * lx + ny * ly + nz * lz) / norm, 0.0, 1.0)
    return 0.45 + 0.55 * lam


def height_color(h):
    img = np.zeros(h.shape + (3,), dtype=np.float64)
    land = h >= SEA_LEVEL
    d = np.clip((h - SEA_LEVEL) / 80.0, 0.0, 1.0)
    r = np.where(d < 0.5, 96 + d * 2 * 44, 140 + (d - 0.5) * 2 * 60)
    g = np.where(d < 0.35, 138 - d * 2 * 20, np.where(d < 0.7, 128 - (d - 0.35) * 2 * 30, 98 - (d - 0.7) * 2 * 18))
    b = np.where(d < 0.5, 74, 74 - (d - 0.5) * 2 * 30)
    img[..., 0] = np.where(land, r, 40)
    img[..., 1] = np.where(land, g, 90)
    img[..., 2] = np.where(land, b, 150)
    return img


KIND_TINT = {1: np.array([200, 60, 40]), 2: np.array([230, 200, 60]), 3: np.array([150, 90, 200])}


def render(h, scale, path, kind=None):
    sh = shade(h, scale)
    rgb = height_color(h) * sh[..., None]
    if kind is not None:
        for k, tint in KIND_TINT.items():
            sel = (kind == k)[..., None]
            rgb = np.where(sel, rgb * 0.62 + tint * 0.38, rgb)
    rgb = np.clip(rgb, 0, 255)
    Image.fromarray(rgb.astype(np.uint8)).save(path)


def render_kind(kind, path):
    rgb = np.full(kind.shape + (3,), (32, 38, 44), dtype=np.uint8)
    for k, tint in KIND_TINT.items():
        rgb[kind == k] = tint.astype(np.uint8)
    Image.fromarray(rgb).save(path)


def render_section(x0, z_row, w, seed, scale, fields, before, after, path):
    """一条东西向剖面对比：上 before / 下 after。横轴=列，纵轴=世界高度。"""
    y_lo, y_hi = 30, 190
    hgt, scale_px = (y_hi - y_lo), 2
    img = np.full((hgt * 2 + 16, w * scale_px, 3), 245, dtype=np.uint8)
    world_y = y_hi - np.arange(hgt) * (y_hi - y_lo) / max(1, hgt - 1)
    for panel, harr in enumerate((before, after)):
        y_off = panel * (hgt + 16)
        for i in range(w):
            h = harr[z_row, i]
            for yy in range(hgt):
                wy = world_y[yy]
                if wy > h:
                    col = (245, 245, 245)
                elif wy < SEA_LEVEL:
                    col = (52, 106, 176)
                else:
                    t = np.clip((h - wy) / 40.0, 0, 1)
                    col = (int(150 - 50 * t), int(140 - 45 * t), int(126 - 40 * t))
                img[y_off + yy, i * scale_px:(i + 1) * scale_px] = col
            # 海平面线
            sy = int((y_hi - SEA_LEVEL) / (y_hi - y_lo) * (hgt - 1))
            img[y_off + sy, i * scale_px:(i + 1) * scale_px] = (90, 150, 220)
    Image.fromarray(img).save(path)


def report(h0, h1, kind, masks_out):
    total = h0.size
    land = h0 >= SEA_LEVEL
    changed = np.abs(h1 - h0) >= 1
    cliff = np.abs(h1 - h0) >= 15
    print(f"影像: {h0.shape[1]}x{h0.shape[0]}")
    print(f"陆地占比: {100.0 * land.mean():.1f}%   改动的陆地: {100.0 * (changed & land).sum() / max(1, land.sum()):.1f}%")
    print(f"方山覆盖: {100.0 * (kind == 1).mean():.1f}%   阶地: {100.0 * (kind == 2).mean():.1f}%   "
          f"喀斯特: {100.0 * (kind == 3).mean():.1f}%")
    cut = h0 - h1
    print(f"下切: 均值 {cut[cut > 0].mean() if (cut > 0).any() else 0:.1f}  "
          f"P95 {np.percentile(cut[cut > 0], 95) if (cut > 0).any() else 0:.1f}  最大 {cut.max():.0f}")
    print(f"抬升: 均值 {(h1 - h0)[(h1 - h0) > 0].mean() if (h1 > h0).any() else 0:.1f}  "
          f"最大 {(h1 - h0).max():.0f}")
    print(f"陡坎(单格落差≥15): {100.0 * cliff.mean():.2f}%  高程 P5/P50/P95: "
          f"{np.percentile(h1, 5):.0f}/{np.percentile(h1, 50):.0f}/{np.percentile(h1, 95):.0f}")


def run_grid(n, scale, seed, offset=(0, 0)):
    xs = (np.arange(n) * scale + offset[0])[None, :].repeat(n, axis=0).astype(np.float64)
    zs = (np.arange(n) * scale + offset[1])[:, None].repeat(n, axis=1).astype(np.float64)
    h0 = build_terrain(xs, zs, seed)
    fields = build_column_fields(xs, zs, seed)
    h1, kind, weights = apply_landforms(h0, xs, zs, seed, scale, fields)
    return h0, h1, kind, weights


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--seed", type=int, default=8675309)
    ap.add_argument("--size", type=int, default=768)
    ap.add_argument("--scale", type=int, default=8, help="每像素几格")
    ap.add_argument("--stats", action="store_true")
    ap.add_argument("--zoom", action="store_true", help="额外渲染一块 4 倍细节的方山放大图")
    ap.add_argument("--out", default="_landform_preview")
    args = ap.parse_args()

    n = args.size
    h0, h1, kind, weights = run_grid(n, args.scale, args.seed)

    report(h0, h1, kind, weights)
    if args.stats:
        return

    os.makedirs(args.out, exist_ok=True)
    render(h0, args.scale, os.path.join(args.out, f"{args.seed}_before.png"))
    render(h1, args.scale, os.path.join(args.out, f"{args.seed}_after.png"), kind)
    render_kind(kind, os.path.join(args.out, f"{args.seed}_kind.png"))
    render_section(0, n // 2, n, args.seed, args.scale, None, h0, h1,
                   os.path.join(args.out, f"{args.seed}_section.png"))

    # 放大一块方山：4 倍细节（每像素 2 格），用来看崖壁到底有多陡
    if args.zoom:
        idx = np.unravel_index(np.argmax(np.where(kind == 1, weights[2], 0.0)), kind.shape)
        cx, cz = int(idx[1]), int(idx[0])
        half = 64
        x0 = max(0, cx - half) * args.scale
        z0 = max(0, cz - half) * args.scale
        hz0, hz1, kz, _ = run_grid(128, 2, args.seed, (x0, z0))
        render(hz0, 2, os.path.join(args.out, f"{args.seed}_zoom_before.png"))
        render(hz1, 2, os.path.join(args.out, f"{args.seed}_zoom_after.png"), kz)
    print(f"写出 {os.path.abspath(args.out)}")


if __name__ == "__main__":
    main()