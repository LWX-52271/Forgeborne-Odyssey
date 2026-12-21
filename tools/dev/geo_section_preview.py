#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""地质剖面 / 平面预览器（开发用，不进 jar）。

把 GeoStrataReplacer / GeoTectonics / GeoStructure / GeoNoise / CachedColumn 的
岩性数学**逐行移植**成 Python，在没编译、没进游戏的情况下检查「不同岩石的交界面」
长什么样。

用法：
    py tools/dev/geo_section_preview.py            # 竖直剖面 before/after 对比
    py tools/dev/geo_section_preview.py --zoom     # 竖直剖面 64 格宽放大
    py tools/dev/geo_section_preview.py --plan     # 水平切片（看竖直交界最直观）

输出到 _geo_preview/（已 gitignore）。

before = 改动前的算法；after = 本次改动后的算法。
本次改动只影响竖直交界的走向与形状（倾角偏移、走向连续性、省区/构造域边界抖动、
次岩性斑块），**不动层厚**，所以 after 的层界高度与 before 一致。

只模拟地层——跳过风化剖面（soil/regolith）、地表沉积、矿床、断层、侵入体。
surfaceY 取常数，图里每一处起伏都来自地质逻辑本身。
"""

import math
import os
import sys

from PIL import Image

MASK = (1 << 64) - 1
C1 = 0x9E3779B97F4A7C15
C2 = 0xC6A4A7935BD1E995

# 与 GeoTectonics 保持一致的常量
BOUNDARY_WARP_MAJOR = 18.0
BOUNDARY_WARP_MINOR = 6.0
PROVINCE_SCALE = 256


# ──────────────────────────────────────────────────────────────
# GeoNoise 移植
# ──────────────────────────────────────────────────────────────

def _lshr(x, n):
    return (x & MASK) >> n


def mix64(x):
    x &= MASK
    x = ((x ^ _lshr(x, 30)) * 0xBF58476D1CE4E5B9) & MASK
    x = ((x ^ _lshr(x, 27)) * 0x94D049BB133111EB) & MASK
    x = (x ^ _lshr(x, 31)) & MASK
    return x


def _to_signed(v):
    return v - (1 << 64) if v >= (1 << 63) else v


def seed_hash_long(x, z, seed):
    return _to_signed(mix64(x * C1 + z * C2 + seed))


def _hash_unit(ix, iz, seed):
    h = mix64(ix * C1 + iz * C2 + seed)
    return (h & 0xFFFFFFFF) / float(0x7FFFFFFF) - 1.0


def perlin(x, z, seed):
    """值噪声 + smoothstep 插值（与 Java 版同构，不是真梯度噪声）。"""
    ix = math.floor(x)
    iz = math.floor(z)
    fx = x - ix
    fz = z - iz
    fx = fx * fx * (3.0 - 2.0 * fx)
    fz = fz * fz * (3.0 - 2.0 * fz)
    v00 = _hash_unit(ix, iz, seed)
    v10 = _hash_unit(ix + 1, iz, seed)
    v01 = _hash_unit(ix, iz + 1, seed)
    v11 = _hash_unit(ix + 1, iz + 1, seed)
    return (v00 * (1 - fx) + v10 * fx) * (1 - fz) + (v01 * (1 - fx) + v11 * fx) * fz


def seed_hash(x, z, seed, scale):
    ix = math.floor(x / scale)
    iz = math.floor(z / scale)
    h = mix64(ix * C1 + iz * C2 + seed)
    return (h & 0xFFFFFFFF) / float(0x7FFFFFFF) - 1.0


def continentality(x, z, seed):
    return (perlin(x * 0.001, z * 0.001, seed) * 0.6
            + perlin(x * 0.003, z * 0.003, seed + 111) * 0.3
            + perlin(x * 0.007, z * 0.007, seed + 222) * 0.1)


def plate_boundary(x, z, seed):
    a = perlin(x * 0.0005, z * 0.0005, seed + 333)
    b = perlin(x * 0.0005, z * 0.0005 + 1000, seed + 444)
    return abs(a - b)


# ──────────────────────────────────────────────────────────────
# 接触线横向抖动（本次新增）
# ──────────────────────────────────────────────────────────────

def warp_x(x, z, seed):
    return (perlin(x * 0.021, z * 0.021, seed + 0xB0B1) * BOUNDARY_WARP_MAJOR
            + perlin(x * 0.083, z * 0.083, seed + 0xB0B2) * BOUNDARY_WARP_MINOR)


def warp_z(x, z, seed):
    return (perlin(x * 0.021, z * 0.021, seed + 0xB0B3) * BOUNDARY_WARP_MAJOR
            + perlin(x * 0.083, z * 0.083, seed + 0xB0B4) * BOUNDARY_WARP_MINOR)


# ──────────────────────────────────────────────────────────────
# GeoTectonics 移植
# ──────────────────────────────────────────────────────────────

def is_shield(x, z, seed):
    # 对齐 GeoTectonics.isShield：低频噪声等值线，不再是 4096 格网格哈希
    return perlin(x * 0.00025, z * 0.00025, seed + 777) > 0.0


def compute_domain(x, z, seed, after=False):
    if after:
        wx = x + warp_x(x, z, seed)
        wz = z + warp_z(x, z, seed)
    else:
        wx, wz = x, z
    conti = continentality(wx, wz, seed)
    boundary = plate_boundary(wx, wz, seed)
    if boundary > 0.55:
        return "OROGENIC_BELT"
    if conti > 0.30:
        if conti > 0.65:
            return "SHIELD" if is_shield(math.floor(wx), math.floor(wz), seed) else "PLATFORM"
        return "CONTINENTAL_RIFT" if (boundary > 0.30 and continentality(wx, wz, seed + 999) > 0.5) else "PASSIVE_MARGIN"
    if conti > -0.10:
        return "VOLCANIC_ARC"
    return "OCEANIC_BASIN"


def province_seed(x, z, seed, after=False):
    if after:
        px = math.floor((x + warp_x(x, z, seed)) / PROVINCE_SCALE)
        pz = math.floor((z + warp_z(x, z, seed)) / PROVINCE_SCALE)
    else:
        px = math.floor(x / PROVINCE_SCALE)
        pz = math.floor(z / PROVINCE_SCALE)
    return seed_hash_long(px, pz, seed + 42)


def domain_boundary_decay(x, z, seed, domain):
    b = plate_boundary(x, z, seed)
    if domain == "OROGENIC_BELT":
        return min(1.0, b / 0.55)
    if domain == "SHIELD":
        return min(1.0, (1.0 - b) / 0.70)
    if domain == "VOLCANIC_ARC":
        return min(1.0, b / 0.40)
    if domain == "OCEANIC_BASIN":
        return max(0.0, (0.10 - b) / 0.10)
    return 1.0


def dip_for(domain, var):
    v = abs(var)
    return {
        "SHIELD": 2 + v * 4,
        "PLATFORM": 0.8 + v * 2.2,
        "OROGENIC_BELT": 22 + v * 20,
        "CONTINENTAL_RIFT": 10 + v * 12,
        "PASSIVE_MARGIN": 3 + v * 5,
        "VOLCANIC_ARC": 15 + v * 15,
        "OCEANIC_BASIN": 0.0,
    }[domain]


DOMAIN_ORDER = ["SHIELD", "PLATFORM", "OROGENIC_BELT", "CONTINENTAL_RIFT",
                "PASSIVE_MARGIN", "VOLCANIC_ARC", "OCEANIC_BASIN"]


def domain_strike(domain, seed):
    """对齐 GeoTectonics.domainStrike：每个构造域一个固定走向。"""
    h = seed_hash_long(DOMAIN_ORDER.index(domain), 7, seed + 0x7A11)
    return (_to_signed(h) & 0xFFFF) / 65535.0 * math.pi


def compute_style(x, z, seed, domain, after=False):
    var = perlin(x * 0.01, z * 0.01, seed + 5555)
    if after:
        strike_fixed = domain_strike(domain, seed)
    if domain == "SHIELD":
        strike = strike_fixed if after else seed_hash(x // 300, z // 300, seed + 6666, 1) * math.pi
        st = (5 + var * 5, 300, 80, 15, strike, True, 15 + abs(var) * 20, 8 + abs(var) * 4)
    elif domain == "PLATFORM":
        strike = strike_fixed if after else seed_hash(x // 400, z // 400, seed + 6666, 1) * math.pi
        st = (1.5 + var * 2, 400, 100, 20, strike, False, 0, 0)
    elif domain == "OROGENIC_BELT":
        strike = strike_fixed if after else perlin(x * 0.002, z * 0.002, seed + 7777) * math.pi
        st = (20 + abs(var) * 20, 200, 60, 12, strike, True,
              10 + abs(var) * 10, 10 + abs(var) * 10)
    elif domain == "CONTINENTAL_RIFT":
        strike = strike_fixed if after else perlin(x * 0.003, z * 0.003, seed + 8888) * math.pi
        st = (8 + abs(var) * 7, 250, 70, 15, strike, False, 0, 0)
    elif domain == "PASSIVE_MARGIN":
        strike = strike_fixed if after else perlin(x * 0.004, z * 0.004, seed + 9999) * math.pi
        st = (3 + abs(var) * 5, 350, 90, 18, strike, False, 0, 0)
    elif domain == "VOLCANIC_ARC":
        strike = strike_fixed if after else perlin(x * 0.002, z * 0.002, seed + 7777) * math.pi
        st = (10 + abs(var) * 10, 200, 55, 12, strike, True,
              8 + abs(var) * 8, 6 + abs(var) * 6)
    else:  # OCEANIC_BASIN
        st = (0 + abs(var) * 2, 500, 120, 25, 0.0, False, 0, 0)
    fold_amp, wl1, wl2, wl3, strike, has_unc, unc_depth, sub_fold = st
    return dict(fold_amp=fold_amp, wl1=wl1, wl2=wl2, wl3=wl3, strike=strike,
                has_unc=has_unc, unc_depth=unc_depth, sub_fold=sub_fold,
                dip=dip_for(domain, var), dip_az=strike + math.pi / 2, dip_panel=256.0)


def fold_offset(x, z, style, seed, domain, after=True):
    decay = domain_boundary_decay(x, z, seed, domain)
    if decay <= 0:
        return 0.0
    cos_a = math.cos(style["strike"])
    sin_a = math.sin(style["strike"])
    phase = perlin(x * (0.004 if after else 0.03), z * (0.004 if after else 0.03), seed + 1111) * math.pi
    base_x = x * cos_a + z * sin_a
    base = base_x + phase * style["wl1"] / (2 * math.pi)
    off = style["fold_amp"] * 0.6 * math.sin(2 * math.pi * base / style["wl1"])
    if after:
        # 二、三阶假频相位改用连续噪声：不再每 5/10 格重掷 → 没有台阶
        mid_phase = perlin(x * 0.037, z * 0.037, seed + 2222) * math.pi
        fine_phase = perlin(x * 0.089, z * 0.089, seed + 3333) * math.pi
    else:
        mid_phase = seed_hash(int(base / 10), 0, seed + 2222, 1) * math.pi
        fine_phase = seed_hash(int(base / 5), 1, seed + 3333, 1) * math.pi
    mid = base_x + mid_phase * style["wl2"] / (2 * math.pi)
    off += style["fold_amp"] * 0.3 * math.sin(2 * math.pi * mid / style["wl2"])
    fine = base_x + fine_phase * style["wl3"] / (2 * math.pi)
    off += style["fold_amp"] * 0.1 * math.sin(2 * math.pi * fine / style["wl3"])
    return off * decay


def dip_offset(x, z, style, seed, domain, after=False):
    """before: 三角波（实际是锯齿，面板中线处整体错断一次）；after: 正弦，处处连续。"""
    if style["dip"] <= 0.05:
        return 0.0
    decay = domain_boundary_decay(x, z, seed, domain)
    if decay <= 0:
        return 0.0
    az = style["dip_az"]
    u = x * math.sin(az) + z * math.cos(az)
    panel = max(64.0, style["dip_panel"])
    if after:
        # 走向固定后，面板边界靠低频弯曲场扭动
        u += perlin(x * 0.0035, z * 0.0035, seed + 0x9E11) * 0.45 * panel
    slope = math.tan(math.radians(style["dip"]))
    if after:
        amp = min(slope * panel / (2 * math.pi), 4 + style["dip"] * 0.6)
        return amp * math.sin(2 * math.pi * u / panel) * decay
    frac = u / panel - math.floor(u / panel + 0.5)
    raw = slope * frac * panel * 0.5
    cap = 4 + style["dip"] * 0.6
    return max(-cap, min(cap, raw)) * decay


# ──────────────────────────────────────────────────────────────
# 地层柱数据（StratigraphicColumns 移植）
# (name, primary, secondary, prob, thickness)
# ──────────────────────────────────────────────────────────────

# (name, primary, secondary, prob, thickness, variation)
PLATFORM_NORTH_CHINA = [
    ("quaternary_loess", "SANDSTONE", "SILTSTONE", 0.2, 2, 0.3),
    ("permian_sandstone", "SANDSTONE", "SHALE", 0.3, 11, 0.3),
    ("carboniferous_coal", "SHALE", "SANDSTONE", 0.2, 15, 0.3),
    ("ordovician_lst", "LIMESTONE", "DOLOMITE", 0.1, 38, 0.4),
    ("cambrian_shale", "SHALE", "LIMESTONE", 0.1, 28, 0.3),
    ("sinian_quartzite", "QUARTZITE", "SANDSTONE", 0.1, 19, 0.2),
    ("basement_gneiss", "GNEISS", None, 0.0, 999, 0.0),
]
PLATFORM_SOUTH_CHINA = [
    ("quaternary_cover", "SANDSTONE", None, 0.0, 1, 0.2),
    ("triassic_lst", "LIMESTONE", "DOLOMITE", 0.1, 49, 0.5),
    ("permian_coal_lst", "SHALE", "LIMESTONE", 0.2, 16, 0.3),
    ("devonian_lst", "LIMESTONE", "SHALE", 0.1, 29, 0.3),
    ("silurian_shale", "SHALE", "SILTSTONE", 0.2, 16, 0.3),
    ("cambrian_basement", "SLATE", "PHYLLITE", 0.1, 999, 0.0),
]
OROGENIC_A = [
    ("colluvium", "CONGLOMERATE", None, 0.0, 1, 0.5),
    ("slate_phyllite_zone", "SLATE", "PHYLLITE", 0.3, 29, 0.3),
    ("schist_zone", "SCHIST", "QUARTZITE", 0.1, 37, 0.3),
    ("gneiss_zone", "GNEISS", "AMPHIBOLITE", 0.1, 44, 0.2),
    ("granulite_basement", "GRANULITE", None, 0.0, 999, 0.0),
]
OROGENIC_B = [
    ("molasse_conglom", "CONGLOMERATE", "SANDSTONE", 0.2, 15, 0.4),
    ("molasse_sandstone", "SANDSTONE", "SHALE", 0.2, 23, 0.3),
    ("flysch_shale", "SHALE", "SILTSTONE", 0.3, 45, 0.3),
    ("meta_carbonate", "MARBLE", "SCHIST", 0.1, 30, 0.3),
    ("basement_gneiss", "GNEISS", "GRANITE", 0.1, 999, 0.0),
]
RIFT_CONTINENTAL = [
    ("lacustrine_silt", "SILTSTONE", "SHALE", 0.3, 20, 0.3),
    ("rift_basalt_upper", "BASALT", "TUFF", 0.1, 25, 0.4),
    ("rift_conglomerate", "CONGLOMERATE", "SANDSTONE", 0.2, 30, 0.3),
    ("rift_basalt_lower", "BASALT", None, 0.0, 37, 0.3),
    ("pre_rift_basement", "GRANITE", "GNEISS", 0.1, 999, 0.0),
]
PASSIVE_MARGIN_CARBONATE = [
    ("shelf_sand", "SANDSTONE", None, 0.0, 5, 0.3),
    ("platform_lst", "LIMESTONE", "DOLOMITE", 0.1, 82, 0.5),
    ("basal_sandstone", "SANDSTONE", "CONGLOMERATE", 0.1, 25, 0.3),
    ("rift_basement", "GNEISS", "GRANITE", 0.1, 999, 0.0),
]
SHIELD_ARCHEAN = [
    ("shield_regolith", "SANDSTONE", "SILTSTONE", 0.2, 2, 0.3),
    ("greenstone_basalt", "BASALT", "AMPHIBOLITE", 0.2, 18, 0.3),
    ("banded_chert", "CHERT", "QUARTZITE", 0.2, 25, 0.3),
    ("tonalite_gneiss", "GNEISS", "GRANITE", 0.2, 999, 0.0),
]
OCEANIC_CRUST = [
    ("pillow_basalt", "BASALT", None, 0.0, 21, 0.2),
    ("sheeted_dike_gabbro", "GABBRO", "BASALT", 0.25, 42, 0.2),
    ("mantle_peridotite", "PERIDOTITE", None, 0.0, 999, 0.0),
]

OPTIONS = {
    "PLATFORM": [PLATFORM_NORTH_CHINA, PLATFORM_SOUTH_CHINA],
    "SHIELD": [SHIELD_ARCHEAN],
    "OROGENIC_BELT": [OROGENIC_A, OROGENIC_B],
    "CONTINENTAL_RIFT": [RIFT_CONTINENTAL],
    "PASSIVE_MARGIN": [PASSIVE_MARGIN_CARBONATE],
    "VOLCANIC_ARC": [OROGENIC_A],
    "OCEANIC_BASIN": [OCEANIC_CRUST],
}

COLOR = {
    "BOULDER_CONGLOMERATE": (108, 92, 78),
    "CONGLOMERATE": (122, 104, 86),
    "SANDSTONE": (214, 198, 150),
    "SILTSTONE": (196, 178, 138),
    "SHALE": (86, 88, 92),
    "MUDSTONE": (132, 124, 116),
    "CLAYSTONE": (168, 160, 150),
    "LIMESTONE": (198, 198, 190),
    "DOLOMITE": (222, 216, 200),
    "CHERT": (150, 150, 150),
    "CHALK": (238, 238, 232),
    "GRANITE": (190, 148, 136),
    "GRANODIORITE": (176, 170, 162),
    "DIORITE": (188, 188, 188),
    "GABBRO": (58, 62, 64),
    "PERIDOTITE": (78, 108, 62),
    "BASALT": (48, 50, 54),
    "ANDESITE": (140, 140, 138),
    "RHYOLITE": (206, 176, 176),
    "TUFF": (128, 126, 118),
    "SLATE": (78, 88, 100),
    "PHYLLITE": (104, 124, 106),
    "SCHIST": (146, 146, 148),
    "MARBLE": (232, 230, 224),
    "QUARTZITE": (206, 204, 200),
    "GNEISS": (168, 162, 156),
    "AMPHIBOLITE": (44, 50, 46),
    "GRANULITE": (176, 162, 140),
    "FAULT_BRECCIA": (120, 118, 112),
    "CATACLASITE": (104, 102, 98),
    "MYLONITE": (150, 148, 142),
    "HORNFELS": (40, 40, 42),
    "SPOTTED_SLATE": (110, 110, 104),
}


# ──────────────────────────────────────────────────────────────
# CachedColumn 移植
# ──────────────────────────────────────────────────────────────

FLOOR_DEPTH = 134  # surfaceY(=70) - minBuildHeight(-64)，层界深度的上限


def blend_columns(a, b, w):
    """按层序索引混合两套柱：层厚线性插值，岩性取权重大的一侧（对齐 GeoTectonics.blend）。"""
    n = max(len(a), len(b))
    out = []
    for i in range(n):
        ua = a[i] if i < len(a) else None
        ub = b[i] if i < len(b) else None
        pick = ua if ub is None else (ub if ua is None else (ua if w < 0.5 else ub))
        if ua is None:
            th = ub[4]
        elif ub is None:
            th = ua[4]
        else:
            th = ua[4] + (ub[4] - ua[4]) * w
        out.append((pick[0], pick[1], pick[2], pick[3], th, pick[5]))
    return out


def select_column(x, z, seed, domain, after=False):
    opts = OPTIONS[domain]
    if not after:
        return opts[abs(province_seed(x, z, seed, after)) % len(opts)]
    if len(opts) == 1:
        return opts[0]
    t = perlin(x * 0.0016, z * 0.0016, seed + 0x5EED)
    w = max(0.0, min(1.0, 0.5 + t * 1.7))
    if w < 0.03:
        return opts[0]
    if w > 0.97:
        return opts[1]
    return blend_columns(opts[0], opts[1], w)


def actual_thickness(x, z, unit, index, seed):
    """对齐 CachedColumn.actualThickness：80 格尺度噪声让层厚起伏。"""
    base = unit[4]
    var = unit[5]
    if var <= 0 or base >= 900:
        return base
    n = perlin(x * 0.012, z * 0.012, seed + 31 * (index + 1))
    factor = max(0.35, min(1.9, 1 + n * var * 2))
    return max(1.0, base * factor)


def build_column(x, z, seed, domain, after=False):
    column = select_column(x, z, seed, domain, after)
    if after:
        facies_seed = province_seed(x, z, seed, True)
    else:
        facies_seed = seed_hash_long(x, z, seed + 314159)

    rocks = []
    for i, u in enumerate(column):
        if after:
            # 每层各自的噪声（对齐 CachedColumn：faciesSeed + 911 + i*7919）
            facies = perlin(x * 0.07, z * 0.07, facies_seed + 911 + i * 7919)
        else:
            facies = perlin(x * 0.15, z * 0.15, facies_seed + 911)
        rock = u[1]
        if u[2] is not None and u[3] > 0 and facies > (1.0 - u[3] * 2.0):
            rock = u[2]
        rocks.append(rock)

    limits = []
    acc = 0.0
    for i, u in enumerate(column):
        acc += actual_thickness(x, z, u, i, seed) if after else int(u[4])
        limits.append(int(min(acc, FLOOR_DEPTH)))
    return dict(rocks=rocks, limits=limits, domain=domain)


def find_unit_index(limits, depth):
    for i, lim in enumerate(limits):
        if depth < lim:
            return i
    return len(limits) - 1


def column_at(x, z, seed, after):
    domain = compute_domain(x, z, seed, after)
    style = compute_style(x, z, seed, domain, after)
    return style, build_column(x, z, seed, domain, after), domain


def render_section(x0, z, width, height, surface_y, seed, after, px=1):
    img = Image.new("RGB", (width * px, height * px))
    pix = img.load()
    last = None
    col = None
    for i in range(width):
        x = x0 + i
        style, col, domain = column_at(x, z, seed, after)
        fold = fold_offset(x, z, style, seed, domain, after)
        dip = dip_offset(x, z, style, seed, domain, after)
        if after:
            shift = int(fold + dip)
        else:
            shift = max(int(fold), 0) + int(dip)
        for j in range(height):
            y = surface_y + 8 - j
            depth = surface_y - y
            if depth < 0:
                color = (120, 170, 230)
            else:
                d = max(0, depth + shift)
                color = COLOR[col["rocks"][find_unit_index(col["limits"], d)]]
            for a in range(px):
                for b in range(px):
                    pix[i * px + a, j * px + b] = color
    return img


_COL_CACHE = {}


def column_cached(x, z, seed, after):
    key = (x, z, after)
    hit = _COL_CACHE.get(key)
    if hit is None:
        hit = column_at(x, z, seed, after)
        _COL_CACHE[key] = hit
    return hit


def render_plan(x0, z0, w, h, depth, seed, after):
    """水平切片：竖直交界在这里表现为平面上的分界线，是不是直线一眼看得出。"""
    img = Image.new("RGB", (w, h))
    pix = img.load()
    for i in range(w):
        x = x0 + i
        for j in range(h):
            z = z0 + j
            style, col, domain = column_cached(x, z, seed, after)
            fold = fold_offset(x, z, style, seed, domain, after)
            dip = dip_offset(x, z, style, seed, domain, after)
            shift = int(fold + dip) if after else max(int(fold), 0) + int(dip)
            d = max(0, depth + shift)
            pix[i, j] = COLOR[col["rocks"][find_unit_index(col["limits"], d)]]
    return img


def label(img, text):
    from PIL import ImageDraw
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 10 + 7 * len(text), 14], fill=(0, 0, 0))
    d.text((4, 2), text, fill=(255, 255, 255))
    return img


def stack(panels, gap=6):
    w = max(p.size[0] for p in panels)
    h = sum(p.size[1] for p in panels) + gap * (len(panels) - 1)
    out = Image.new("RGB", (w, h), (255, 255, 255))
    y = 0
    for p in panels:
        out.paste(p, (0, y))
        y += p.size[1] + gap
    return out


def main():
    seed = 8675309
    here = os.path.dirname(os.path.abspath(__file__))
    out_dir = os.path.normpath(os.path.join(here, "..", "..", "_geo_preview"))
    os.makedirs(out_dir, exist_ok=True)

    if "--plan" in sys.argv or "--strip" in sys.argv:
        strip = "--strip" in sys.argv
        if strip:
            x0, z0, w, h, depths = 0, 3900, 768, 192, (45, 130)
        else:
            x0, z0, w, h, depths = 1200, 3900, 160, 160, (45, 130)
        rows = []
        for depth in depths:
            panels = []
            for after in (False, True):
                img = render_plan(x0, z0, w, h, depth, seed, after)
                panels.append(label(img, "%s  depth %d  (%dx%d top view)" % (
                    "AFTER" if after else "BEFORE", depth, w, h)))
            rows.append(stack(panels))
        out = stack(rows)
        name = "strip_compare.png" if strip else "plan_compare.png"
        path = os.path.join(out_dir, name)
        out.save(path)
        print(path)
        return

    surface_y = 70
    if "--zoom" in sys.argv:
        x0, width, height, px = 1200, 64, 110, 5
        name = "section_zoom.png"
    else:
        x0, width, height, px = 1200, 640, 150, 2
        name = "section_compare.png"

    before = label(render_section(x0, 4000, width, height, surface_y, seed, False, px),
                   "BEFORE  %d blocks" % width)
    after = label(render_section(x0, 4000, width, height, surface_y, seed, True, px),
                  "AFTER  %d blocks" % width)
    out = stack([before, after], gap=8)
    path = os.path.join(out_dir, name)
    out.save(path)
    print(path)


if __name__ == "__main__":
    main()
