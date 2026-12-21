#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""地形骨架离线预览（开发用，不进 jar）。

把 TECH_SPEC_TERRAIN.md §4 的高程模型在离线复刻，用于在没进游戏前校准参数表：

    E(x,z) = E_base(c) + 造山 + 山前 + 裂谷 + 火山 + 洋弧 + 细节噪声

GeoNoise / GeoTectonics（warp、大陆度 c、板块边界 b、构造域分类）的移植与
geo_section_preview.py **严格一致**（同一份 mix64 / 值噪声 / 阈值），所以图上看到的
海陆位置就是游戏里矿/地层会认定的位置（忽略 vanilla 地形本身）。

用法：
    py tools/dev/terrain_preview.py                     # 3 个种子，1024² @ 8 格/像素
    py tools/dev/terrain_preview.py --stats             # 只打印统计，不渲染（调参用）
    py tools/dev/terrain_preview.py --seed 8675309 --size 512 --scale 16
    py tools/dev/terrain_preview.py --size 2048 --scale 4

输出到 _terrain_preview/（已 gitignore）：
    <seed>_terrain.png  高程阴影 + 海岸线 + 河网
    <seed>_domain.png   构造域（与 GeoTectonics.computeDomain 同值）
    <seed>_slope.png    坡度（度）

注意：P0 只验证「骨架 + 参数表」，不含侵蚀(P2)、生物群系、水循环。
"""

import argparse
import os

import numpy as np
from PIL import Image

MASK = (1 << 64) - 1
C1 = 0x9E3779B97F4A7C15
C2 = 0xC6A4A7935BD1E995
U1 = np.uint64(C1)
U2 = np.uint64(C2)

SEA_LEVEL = 63

# ──────────────────────────────────────────────────────────────
# 参数表（与 docs/TECH_SPEC_TERRAIN.md §11 对齐；调参就改这里）
# ──────────────────────────────────────────────────────────────

P = dict(
    base_knots=[
        (-1.00, 12.0), (-0.80, 15.0), (-0.60, 19.0), (-0.45, 26.0),
        (-0.32, 34.0), (-0.22, 41.0), (-0.14, 46.0), (-0.06, 50.0),
        (0.02, 53.5), (0.09, 56.5), (0.14, 59.5), (0.20, 63.0),
        (0.25, 66.0), (0.30, 69.0), (0.38, 73.0), (0.47, 79.0),
        (0.57, 86.0), (0.70, 94.0), (0.85, 100.0), (1.00, 106.0),
    ],
    craton_mix=0.45, craton_scale=0.00035, craton_gain=1.7,
    orogen_max=75.0, orogen_start=0.55, orogen_full=0.95, orogen_exp=1.4,
    ridge_amp=10.0, ridge_scale=166.0,
    foreland_amp=12.0, foreland_start=0.28, foreland_end=0.55,
    rift_depth=22.0, rift_rim=12.0, rift_width=0.06, rift_rim_width=0.03,
    volcano_cell=320.0, volcano_rmin=120.0, volcano_rmax=200.0,
    volcano_hmin=40.0, volcano_hmax=85.0, volcano_crater=10.0,
    arc_oceanic=40.0,
    detail_amp={"OROGENIC_BELT": 12.0, "VOLCANIC_ARC": 10.0, "CONTINENTAL_RIFT": 6.0,
                "PLATFORM": 5.0, "SHIELD": 4.0, "PASSIVE_MARGIN": 5.0,
                "OCEANIC_BASIN": 4.0},
    clamp_lo=-60.0, soft_knee=150.0, soft_span=45.0,
)

DOMAINS = ["SHIELD", "PLATFORM", "OROGENIC_BELT", "CONTINENTAL_RIFT",
           "PASSIVE_MARGIN", "VOLCANIC_ARC", "OCEANIC_BASIN"]
DOM_CODE = {d: i for i, d in enumerate(DOMAINS)}

VOLCANO_PROB = {"VOLCANIC_ARC": 0.10, "OROGENIC_BELT": 0.06, "SHIELD": 0.0005,
                "PLATFORM": 0.001, "CONTINENTAL_RIFT": 0.03,
                "PASSIVE_MARGIN": 0.002, "OCEANIC_BASIN": 0.008}

DOMAIN_COLOR = np.array([
    (0.55, 0.35, 0.62),  # SHIELD
    (0.40, 0.55, 0.75),  # PLATFORM
    (0.85, 0.32, 0.24),  # OROGENIC_BELT
    (0.95, 0.75, 0.25),  # CONTINENTAL_RIFT
    (0.32, 0.72, 0.60),  # PASSIVE_MARGIN
    (0.95, 0.55, 0.35),  # VOLCANIC_ARC
    (0.16, 0.33, 0.58),  # OCEANIC_BASIN
])


# ──────────────────────────────────────────────────────────────
# GeoNoise 向量化移植（与 geo_section_preview.py 同构）
# ──────────────────────────────────────────────────────────────

def _u64(v):
    return np.asarray(v, dtype=np.uint64)


def mix64(x):
    x = (x ^ (x >> _u64(30))) * _u64(0xBF58476D1CE4E5B9)
    x = (x ^ (x >> _u64(27))) * _u64(0x94D049BB133111EB)
    return x ^ (x >> _u64(31))


def hash_unit(ix, iz, seed):
    h = mix64(ix.astype(np.int64).view(np.uint64) * U1
              + iz.astype(np.int64).view(np.uint64) * U2
              + _u64(seed & MASK))
    return ((h & _u64(0xFFFFFFFF)).astype(np.float64) / 2147483647.0) - 1.0


def perlin(x, z, seed):
    """值噪声 + smoothstep 插值，逐位对齐 GeoNoise.perlinNoise。"""
    fx0 = np.floor(x)
    fz0 = np.floor(z)
    ix = fx0.astype(np.int64)
    iz = fz0.astype(np.int64)
    fx = x - fx0
    fz = z - fz0
    fx = fx * fx * (3.0 - 2.0 * fx)
    fz = fz * fz * (3.0 - 2.0 * fz)
    v00 = hash_unit(ix, iz, seed)
    v10 = hash_unit(ix + 1, iz, seed)
    v01 = hash_unit(ix, iz + 1, seed)
    v11 = hash_unit(ix + 1, iz + 1, seed)
    return (v00 * (1.0 - fx) + v10 * fx) * (1.0 - fz) \
        + (v01 * (1.0 - fx) + v11 * fx) * fz


def smoothstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0.0, 1.0)
    return t * t * (3.0 - 2.0 * t)


def soft_cap(E, knee, span, lo):
    """软上限：超过 knee 的高程逐渐压平到 knee+span，避免硬裁出平顶。"""
    over = E - knee
    return np.clip(np.where(over > 0.0, knee + span * np.tanh(over / span), E), lo, knee + span)


def ridged(x, z, scale, seed):
    return 1.0 - np.abs(perlin(x / scale, z / scale, seed))


def _py_mix64(x):
    x &= MASK
    x = ((x ^ (x >> 30)) * 0xBF58476D1CE4E5B9) & MASK
    x = ((x ^ (x >> 27)) * 0x94D049BB133111EB) & MASK
    return (x ^ (x >> 31)) & MASK


# ──────────────────────────────────────────────────────────────
# 场（GeoTectonics 移植）
# ──────────────────────────────────────────────────────────────

def continentality(x, z, seed):
    base = (perlin(x * 0.001, z * 0.001, seed) * 0.6
            + perlin(x * 0.003, z * 0.003, seed + 111) * 0.3
            + perlin(x * 0.007, z * 0.007, seed + 222) * 0.1)
    w = P["craton_mix"]
    if w > 0.0:
        # 实验项（对应文档 Q2）：叠加更低频的克拉通尺度，让大陆成块而不是碎岛
        crat = perlin(x * P["craton_scale"], z * P["craton_scale"], seed + 555) * P["craton_gain"]
        base = (1.0 - w) * base + w * crat
    return base


def plate_boundary(x, z, seed):
    a = perlin(x * 0.0005, z * 0.0005, seed + 333)
    b = perlin(x * 0.0005, z * 0.0005 + 1000, seed + 444)
    return np.abs(a - b)


def warp(x, z, seed):
    wx = (perlin(x * 0.021, z * 0.021, seed + 0xB0B1) * 18.0
          + perlin(x * 0.083, z * 0.083, seed + 0xB0B2) * 6.0)
    wz = (perlin(x * 0.021, z * 0.021, seed + 0xB0B3) * 18.0
          + perlin(x * 0.083, z * 0.083, seed + 0xB0B4) * 6.0)
    return wx, wz


def classify(xw, zw, seed):
    """与 GeoTectonics.computeDomain 逐条对齐，输入是 warp 后的连续坐标。"""
    conti = continentality(xw, zw, seed)
    b = plate_boundary(xw, zw, seed)
    shield = perlin(np.floor(xw) * 0.00025, np.floor(zw) * 0.00025, seed + 777) > 0.0
    conti2 = continentality(xw, zw, seed + 999)

    dom = np.full(xw.shape, DOM_CODE["OCEANIC_BASIN"], dtype=np.int8)
    dom = np.where(conti > -0.10, DOM_CODE["VOLCANIC_ARC"], dom)
    land = conti > 0.30
    dom = np.where(land, DOM_CODE["PASSIVE_MARGIN"], dom)
    dom = np.where(land & (b > 0.30) & (conti2 > 0.5), DOM_CODE["CONTINENTAL_RIFT"], dom)
    dom = np.where(conti > 0.65, np.where(shield, DOM_CODE["SHIELD"], DOM_CODE["PLATFORM"]), dom)
    dom = np.where(b > 0.55, DOM_CODE["OROGENIC_BELT"], dom)
    return dom, conti, b


def volcano_field(X, Z, dom, scale, seed, gate=None):
    """320 格点阵播散火山锥；锥体按局部窗口累加。"""
    out = np.zeros_like(X, dtype=np.float64)
    cell = P["volcano_cell"]
    ci0 = int(np.floor(X.min() / cell)) - 1
    ci1 = int(np.floor(X.max() / cell)) + 1
    cj0 = int(np.floor(Z.min() / cell)) - 1
    cj1 = int(np.floor(Z.max() / cell)) + 1
    hgt, wid = X.shape

    for cj in range(cj0, cj1 + 1):
        for ci in range(ci0, ci1 + 1):
            h = _py_mix64(ci * C1 + cj * C2 + seed + 0x5EED)
            r1 = (h & 0xFFFF) / 65535.0
            r2 = ((h >> 16) & 0xFFFF) / 65535.0
            r3 = ((h >> 32) & 0xFF) / 255.0
            cx = ci * cell + cell * (0.15 + 0.7 * r1)
            cz = cj * cell + cell * (0.15 + 0.7 * r2)
            px = int(round(cx / scale))
            pz = int(round(cz / scale))
            if not (0 <= pz < hgt and 0 <= px < wid):
                continue
            prob = VOLCANO_PROB[DOMAINS[dom[pz, px]]]
            if gate is not None:
                # 熔岩/火山多沿板块边界：远离边界的格点概率大幅下降
                prob *= 0.15 + 0.85 * gate[pz, px]
            if r3 > prob:
                continue
            R = P["volcano_rmin"] + (P["volcano_rmax"] - P["volcano_rmin"]) * ((h >> 40) & 0xFF) / 255.0
            H = P["volcano_hmin"] + (P["volcano_hmax"] - P["volcano_hmin"]) * ((h >> 48) & 0xFF) / 255.0
            rad_px = int(np.ceil(R / scale)) + 2
            x0 = max(0, px - rad_px)
            x1 = min(wid, px + rad_px + 1)
            z0 = max(0, pz - rad_px)
            z1 = min(hgt, pz + rad_px + 1)
            d = np.hypot(X[z0:z1, x0:x1] - cx, Z[z0:z1, x0:x1] - cz)
            cone = np.where(d < R, H * np.maximum(0.0, 1.0 - (d / R) ** 1.8), 0.0)
            cone = cone - P["volcano_crater"] * (d < 0.15 * R)
            out[z0:z1, x0:x1] += cone
    return out


# ──────────────────────────────────────────────────────────────
# 高程模型
# ──────────────────────────────────────────────────────────────

def build_height(size, scale, seed):
    X, Z = np.meshgrid(np.arange(size, dtype=np.float64) * scale,
                       np.arange(size, dtype=np.float64) * scale)

    wx, wz = warp(X, Z, seed)
    dom, conti, b = classify(X + wx, Z + wz, seed)

    knots = np.array(P["base_knots"])
    E = np.interp(conti, knots[:, 0], knots[:, 1])

    # 造山 / 山前 / 洋弧
    land = smoothstep(0.04, 0.25, conti)
    ocean = 1.0 - smoothstep(-0.15, 0.02, conti)
    u = smoothstep(P["orogen_start"], P["orogen_full"], b)
    seg = 0.5 + 0.5 * (0.6 * perlin(X / 420.0, Z / 420.0, seed + 7)
                       + 0.4 * perlin(X / 160.0, Z / 160.0, seed + 17))

    E = E + P["orogen_max"] * u ** P["orogen_exp"] * (0.55 + 0.45 * seg) * land
    E = E + P["arc_oceanic"] * u ** 1.2 * ocean
    rn = ridged(X, Z, P["ridge_scale"], seed + 11)
    E = E + P["ridge_amp"] * u * (2.0 * rn - 1.0) * land
    fore = smoothstep(P["foreland_start"], P["foreland_end"], b) * (1.0 - u) * land
    E = E + P["foreland_amp"] * fore * (0.5 + 0.5 * seg)

    # 裂谷：谷轴 + 两侧肩（用 |n3| 的等值带，走向自然弯曲）
    n3 = perlin(X * 0.0005, Z * 0.0005, seed + 3333)
    band = np.maximum(0.0, 1.0 - np.abs(n3) / P["rift_width"])
    rim = np.exp(-(((np.abs(n3) - 0.085) / P["rift_rim_width"]) ** 2))
    in_cont = smoothstep(0.30, 0.45, conti)
    E = E + (-P["rift_depth"] * band ** 1.5 + P["rift_rim"] * rim) * in_cont

    # 火山（只在地表还有余量的地方长锥；高原上自然收敛）
    cone = volcano_field(X, Z, dom, scale, seed, gate=u)
    head = P["soft_knee"] + P["soft_span"] - 15.0 - E
    E = E + cone * np.clip(head / 60.0, 0.0, 1.0)

    # 细节噪声（按域幅度）
    d1 = perlin(X / 180.0, Z / 180.0, seed + 21)
    d2 = perlin(X / 60.0, Z / 60.0, seed + 22)
    d3 = perlin(X / 380.0, Z / 380.0, seed + 23)
    amp = np.zeros_like(E)
    for d, a in P["detail_amp"].items():
        amp = np.where(dom == DOM_CODE[d], a, amp)
    detail = amp * (0.50 * d1 + 0.15 * d2 + 0.35 * d3)

    E_macro = soft_cap(E, P["soft_knee"], P["soft_span"], P["clamp_lo"])  # 无细节：算水系用
    E = soft_cap(E + detail, P["soft_knee"], P["soft_span"], P["clamp_lo"])
    return E, E_macro, dom, conti, b


# ──────────────────────────────────────────────────────────────
# 水系（D8 汇流；预览里示意河网位置）
# ──────────────────────────────────────────────────────────────

def _box1d(a, r, axis):
    a = np.moveaxis(a, axis, 0)
    pad = np.concatenate([np.repeat(a[:1], r, 0), a, np.repeat(a[-1:], r, 0)], 0)
    c = np.cumsum(pad, axis=0)
    out = (c[2 * r:] - c[:-2 * r]) / (2 * r + 1)
    return np.moveaxis(out, 0, axis)


def river_mask(E, stride):
    sub = E[::stride, ::stride].astype(np.float64)
    # 强平滑：P0 用"大尺度地形"代替填洼，河网才连成干流（P2 做真填洼）
    hh = _box1d(_box1d(sub, 6, 1), 6, 0)
    n0, n1 = sub.shape
    pad = np.pad(hh, 1, mode="edge")
    stack = np.stack([pad[0:n0, 1:n1 + 1], pad[0:n0, 2:n1 + 2], pad[1:n1 + 1, 2:n1 + 2],
                      pad[2:n1 + 2, 2:n1 + 2], pad[2:n1 + 2, 1:n1 + 1],
                      pad[2:n1 + 2, 0:n1], pad[1:n1 + 1, 0:n1],
                      pad[0:n0, 0:n1]], axis=0)
    idx = np.argmin(stack, axis=0)
    hmin = np.min(stack, axis=0)
    offs = np.array([(-1, 0), (-1, 1), (0, 1), (1, 1), (1, 0), (1, -1), (0, -1), (-1, -1)])
    dz = offs[idx, 0]
    dx = offs[idx, 1]
    rows = np.clip(np.arange(n0)[:, None] + dz, 0, n0 - 1)
    cols = np.clip(np.arange(n1)[None, :] + dx, 0, n1 - 1)
    recv = rows * n1 + cols
    flat = np.arange(n0 * n1).reshape(n0, n1)
    recv = np.where(hmin < hh, recv, flat).ravel()  # 洼地自指
    acc = np.ones(n0 * n1, dtype=np.float64)
    for i in np.argsort(-hh.ravel(), kind="stable"):
        r = recv[i]
        if r != i:
            acc[r] += acc[i]
    acc = acc.reshape(n0, n1)
    thr = 900.0 * (8.0 / stride / 8.0) ** 2  # 每个 cell 的面积随 stride 变；统一到 8 格分辨率
    stream = (acc > thr) & (sub > SEA_LEVEL + 0.5)
    # 加粗一格：对角线走向的 D8 河网在图上才不会断成点
    dil = np.zeros_like(stream)
    dil[:-1, :] |= stream[1:, :]
    dil[1:, :] |= stream[:-1, :]
    dil[:, :-1] |= stream[:, 1:]
    dil[:, 1:] |= stream[:, :-1]
    stream = stream | dil
    stream = np.repeat(np.repeat(stream, stride, axis=0), stride, axis=1)
    return stream[:E.shape[0], :E.shape[1]]


# ──────────────────────────────────────────────────────────────
# 渲染
# ──────────────────────────────────────────────────────────────

def shade(E, scale):
    gz, gx = np.gradient(E, scale)
    nyl = np.sqrt(gx * gx + gz * gz + 1.0)
    lx, ly, lz = 0.42, 0.78, 0.46  # 西北偏上打光
    lam = (-gx * lx + ly - gz * lz) / (nyl * np.sqrt(lx * lx + ly * ly + lz * lz))
    return np.clip(0.35 + 0.75 * lam, 0.10, 1.35)


def terrain_rgb(E, scale):
    h = E
    rgb = np.zeros(h.shape + (3,), dtype=np.float64)

    water = h <= SEA_LEVEL
    depth = np.clip((SEA_LEVEL - h) / 45.0, 0.0, 1.0)
    shallow = np.array([0.24, 0.46, 0.70])
    deep = np.array([0.05, 0.13, 0.30])
    for c in range(3):
        rgb[..., c] = np.where(water, shallow[c] * (1 - depth) + deep[c] * depth, 0.0)

    ramp_y = np.array([63, 65.5, 70, 80, 95, 115, 140, 165, 200], dtype=np.float64)
    ramp_c = np.array([[0.87, 0.83, 0.66],
                       [0.84, 0.80, 0.62],
                       [0.50, 0.66, 0.36],
                       [0.42, 0.59, 0.31],
                       [0.52, 0.58, 0.33],
                       [0.60, 0.52, 0.39],
                       [0.66, 0.65, 0.63],
                       [0.90, 0.90, 0.91],
                       [1.00, 1.00, 1.00]])
    hh = np.clip(h, 63, 200)
    for c in range(3):
        rgb[..., c] = np.where(water, rgb[..., c], np.interp(hh, ramp_y, ramp_c[:, c]))

    rgb = np.clip(rgb * shade(E, scale)[..., None], 0.0, 1.0)

    edge = np.zeros_like(water)
    edge[1:, :] |= water[1:, :] & ~water[:-1, :]
    edge[:-1, :] |= water[:-1, :] & ~water[1:, :]
    edge[:, 1:] |= water[:, 1:] & ~water[:, :-1]
    edge[:, :-1] |= water[:, :-1] & ~water[:, 1:]
    rgb[edge] = np.array([0.95, 0.93, 0.80])
    return rgb


def slope_rgb(E, scale):
    gz, gx = np.gradient(E, scale)
    deg = np.degrees(np.arctan(np.hypot(gx, gz)))
    t = np.clip(deg / 45.0, 0.0, 1.0)[..., None]
    lo = np.array([0.10, 0.12, 0.16])
    mid = np.array([0.85, 0.62, 0.25])
    hi = np.array([0.92, 0.22, 0.18])
    rgb = np.where(t < 0.5, lo + (mid - lo) * (t / 0.5), mid + (hi - mid) * ((t - 0.5) / 0.5))
    return np.clip(rgb, 0, 1)


def save(path, arr):
    Image.fromarray((np.clip(arr, 0, 1) * 255).astype(np.uint8)).save(path)


# ──────────────────────────────────────────────────────────────
# 统计
# ──────────────────────────────────────────────────────────────

def report(seed, E, dom, conti, b):
    sea = float(np.mean(E <= SEA_LEVEL))
    print(f"\n=== seed {seed} ===")
    print(f"海平面以下: {sea*100:5.1f}%   陆地: {(1-sea)*100:5.1f}%")
    print(f"高程: 均值 {E.mean():6.1f}  P50 {np.percentile(E, 50):6.1f}  "
          f"P95 {np.percentile(E, 95):6.1f}  最大 {E.max():6.1f}")
    lnd = E[E > SEA_LEVEL]
    print(f"陆地高程: P50 {np.percentile(lnd, 50):6.1f}  P95 {np.percentile(lnd, 95):6.1f}")
    print(f"面积 >100: {np.mean(E > 100)*100:5.1f}%   >130: {np.mean(E > 130)*100:5.1f}%")
    print(f"c: 均值 {conti.mean():+.3f}  P5 {np.percentile(conti, 5):+.3f}  "
          f"P95 {np.percentile(conti, 95):+.3f}")
    print(f"b: 均值 {b.mean():.3f}  P50 {np.percentile(b, 50):.3f}  "
          f"P95 {np.percentile(b, 95):.3f}")
    print("域占比: " + "  ".join(f"{d}={np.mean(dom == DOM_CODE[d])*100:.1f}%" for d in DOMAINS))


# ──────────────────────────────────────────────────────────────
# 主流程
# ──────────────────────────────────────────────────────────────

def run(seed, size, scale, out_dir):
    E, E_macro, dom, conti, b = build_height(size, scale, seed)
    report(seed, E, dom, conti, b)
    if out_dir is None:
        return

    os.makedirs(out_dir, exist_ok=True)
    terr = terrain_rgb(E, scale)
    stride = max(1, int(round(8 / scale)))
    terr[river_mask(E_macro, stride)] = np.array([0.33, 0.62, 0.90])
    save(os.path.join(out_dir, f"{seed}_terrain.png"), terr)
    save(os.path.join(out_dir, f"{seed}_domain.png"), DOMAIN_COLOR[dom])
    save(os.path.join(out_dir, f"{seed}_slope.png"), slope_rgb(E, scale))
    print(f"写出 {out_dir}\\{seed}_*.png")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--seed", type=int, default=None)
    ap.add_argument("--size", type=int, default=1024)
    ap.add_argument("--scale", type=int, default=8)
    ap.add_argument("--stats", action="store_true")
    ap.add_argument("--out", type=str, default=None)
    args = ap.parse_args()

    here = os.path.dirname(os.path.abspath(__file__))
    out_dir = args.out or os.path.normpath(os.path.join(here, "..", "..", "_terrain_preview"))
    if args.stats:
        out_dir = None

    seeds = [args.seed] if args.seed is not None else [8675309, 12345, 20261031]
    for s in seeds:
        run(s, args.size, args.scale, out_dir)


if __name__ == "__main__":
    main()
