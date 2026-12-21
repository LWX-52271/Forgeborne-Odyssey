# -*- coding: utf-8 -*-
"""Generate the "real terrain" world preset + noise settings.

Source of truth: tools/dev/vanilla_overworld.json (a copy of
data/minecraft/worldgen/noise_settings/overworld.json from 1.20.1).

What it emits (all under src/main/resources/data/forgeborneodyssey/worldgen):
  noise_settings/real_terrain.json        vanilla overworld, router patched to our chain
  density_function/uplift/offset.json     mix(vanilla offset, landform offset, land weight)
  density_function/uplift/depth.json      vanilla gradient + our offset
  density_function/uplift/sloped_cheese.json  vanilla, depth -> ours
  density_function/uplift/factor.json     vanilla factor * relief(province)
  density_function/uplift/erosion.json    mix(vanilla erosion, target(province), land weight)
  noise/uplift_province.json              firstOctave -10, amplitudes 1.0/0.5, xz_scale 0.25 (~4 km)
  world_preset/real_terrain.json          three dimensions, overworld uses our settings
  ../dimension_type/real_terrain.json     world height 768 (-64..703), vanilla overworld otherwise

Offset units: +1.0 of the `offset` density function == +128 blocks of terrain
(depth = 1.5 - 3*(y+64)/384 + offset, zero crossing at y = 128 + 128*offset).
"""
import datetime
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, "tools", "dev", "vanilla_overworld.json")
OUT = os.path.join(ROOT, "src", "main", "resources", "data")

NS = "forgeborneodyssey"

# 世界高度：1.20.1 由 dimension_type 决定（height 必须是 16 的倍数）。
# 原版主世界 height=384（-64..319），山顶最高 320 —— 这就是“高度上限”。
# 抬到 768（-64..703）给抬升曲线留出空间，代价是每区块 section 从 24 个变 48 个。
WORLD_MIN_Y = -64
WORLD_HEIGHT = 768
WORLD_TOP_EXCLUSIVE = WORLD_MIN_Y + WORLD_HEIGHT  # 704，可放置最高 y=703
DIM_TYPE = f"{NS}:real_terrain"
OUR_OFFSET = f"{NS}:uplift/offset"
OUR_DEPTH = f"{NS}:uplift/depth"
OUR_SLOPED = f"{NS}:uplift/sloped_cheese"
OUR_EROSION = f"{NS}:uplift/erosion"
OUR_CONTINENTS = f"{NS}:uplift/continents"
OUR_FACTOR = f"{NS}:uplift/factor"
OUR_JAGGEDNESS = f"{NS}:uplift/jaggedness"
VAN_OFFSET = "minecraft:overworld/offset"
VAN_EROSION = "minecraft:overworld/erosion"
VAN_CONTINENTS = "minecraft:overworld/continents"
VAN_FACTOR = "minecraft:overworld/factor"
VAN_JAGGEDNESS = "minecraft:overworld/jaggedness"
VAN_DIR = os.path.join(ROOT, "tools", "dev", "vanilla_worldgen")

# 原版 continents 的 shifted_noise 是 xz_scale 0.25（一块大陆约 2000-4000 格）。
# 减小 xz_scale = 横向放大：0.10 约把大陆放大到 2.5 倍，内陆（平原）面积随之变大。
CONTINENTS_SCALE = 0.10
VAN_DEPTH = "minecraft:overworld/depth"
VAN_SLOPED = "minecraft:overworld/sloped_cheese"

# offset 单位与海拔的换算：1.0 offset = 128 格（见 DEGREE）。
OFFSET_TO_BLOCKS = 128.0

assert WORLD_HEIGHT % 16 == 0, "dimension_type height must be a multiple of 16"
assert WORLD_MIN_Y + WORLD_HEIGHT <= 2032, "min_y + height must stay within the world limit"

# altitude the vanilla terrain would have at this offset: y = 128 + 128*offset.
# Splines read this instead of raw offset so the numbers mean "metres".
DEGREE = {
    "type": "minecraft:add",
    "argument1": {"type": "minecraft:mul", "argument1": VAN_OFFSET, "argument2": OFFSET_TO_BLOCKS},
    "argument2": OFFSET_TO_BLOCKS,
}

# ---------------------------------------------------------------------------
# 五大地形（平原 / 丘陵 / 盆地 / 山地 / 高原）
# ---------------------------------------------------------------------------
# 不再“在原生地形上加一个抬升量”，而是直接改写陆地的 offset ——
# 也就是直接规定每块陆地该有多高。理由：叠加式抬升永远带着原版海拔的起伏
# （平原也会在 63-80 之间来回滚），做不出真正平坦的平原和高原；而改写 offset
# 可以用一个梯级样条把某一整片区域钉死在同一海拔上。
#
# 地形省份 = 一条专用低频噪声（4 km 尺度）。海洋/海岸仍走原版 offset，
# 由 land weight（continents 样条）在 -0.19..0.12 之间平滑过渡，
# 所以海岸线、海底、滩涂保持原版手感。
PROVINCE = {
    "type": "minecraft:noise",
    "noise": f"{NS}:uplift_province",
    "xz_scale": 0.25,  # 波长约 4 km：一个省份跨小半张地图
    "y_scale": 0.0,
}

# ── 岱崮（崮）───────────────────────────────────────────────────────────────
# “上硬下软、顶平身陡麓缓”的方山：在高原面（430 米）上长出孤立的平顶山。
# 掩膜用一段很窄的过渡（噪声值 0.22→0.32，约 8–12 格）→ 侧壁接近垂直；
# 顶面直接取绝对海拔（DAIGU_TOP），所以同一座崮的顶部是水平的。
DAIGU = {"type": "minecraft:noise", "noise": f"{NS}:uplift_daigu", "xz_scale": 0.09, "y_scale": 0.0}
DAIGU_LEVEL = {"type": "minecraft:noise", "noise": f"{NS}:uplift_daigu_level", "xz_scale": 0.012, "y_scale": 0.0}

DAIGU_MASK = {
    "type": "minecraft:spline",
    "spline": {
        "coordinate": DAIGU,
        "points": [
            {"location": -1.0, "value": 0.0, "derivative": 0.0},
            {"location": 0.12, "value": 0.0, "derivative": 0.0},
            {"location": 0.22, "value": 0.03, "derivative": 0.0},
            {"location": 0.28, "value": 0.55, "derivative": 0.0},
            {"location": 0.32, "value": 1.0, "derivative": 0.0},
            {"location": 1.0, "value": 1.0, "derivative": 0.0},
        ],
    },
}

# 只在高原省份上长崮：山地/丘陵上做的是山脊，不是崮。
def daigu_region():
    return {
        "type": "minecraft:spline",
        "spline": {
            "coordinate": PROVINCE_COORD,
        "points": [
            {"location": -1.0, "value": 0.0, "derivative": 0.0},
            {"location": 0.70, "value": 0.0, "derivative": 0.0},
            {"location": 0.76, "value": 1.0, "derivative": 0.0},
            {"location": 1.0, "value": 1.0, "derivative": 0.0},
        ],
    },
}
# 崮顶的绝对海拔（offset 单位）：几级台阶，对应 499 / 518 / 538 / 557 米。
# 高原面抬到 480 后，崮顶要比它高出 20-80 格，才看得出“台子”。
DAIGU_TOP = {
    "type": "minecraft:spline",
    "spline": {
        "coordinate": DAIGU_LEVEL,
        "points": [
            {"location": -1.0, "value": 2.90, "derivative": 0.0},
            {"location": -0.34, "value": 2.90, "derivative": 0.0},
            {"location": -0.30, "value": 3.05, "derivative": 0.0},
            {"location": -0.04, "value": 3.05, "derivative": 0.0},
            {"location": 0.00, "value": 3.20, "derivative": 0.0},
            {"location": 0.30, "value": 3.20, "derivative": 0.0},
            {"location": 0.34, "value": 3.35, "derivative": 0.0},
            {"location": 1.0, "value": 3.35, "derivative": 0.0},
        ],
    },
}


def one_minus(node):
    return {
        "type": "minecraft:add",
        "argument1": 1.0,
        "argument2": {"type": "minecraft:mul", "argument1": node, "argument2": -1.0},
    }


def daigu_mask():
    return {
        "type": "minecraft:mul",
        "argument1": {"type": "minecraft:mul", "argument1": DAIGU_MASK, "argument2": daigu_region()},
        "argument2": spline(LAND_WEIGHT),
    }


# 省份噪声的实际分布集中在 ±0.4 以内（两个八度的和），直接拿它当坐标会让
# “平原”那一档吃掉 67% 的世界（probe 实测）。先用一条增益样条把它拉满到
# -1..1，再在增益后的轴上切五档，每档才都拿得到足够面积。
PROVINCE_COORD = {
    "type": "minecraft:spline",
    "spline": {
        "coordinate": PROVINCE,
        "points": [
            {"location": -1.0, "value": -1.0, "derivative": 0.0},
            {"location": -0.45, "value": -0.95, "derivative": 0.0},
            {"location": -0.20, "value": -0.55, "derivative": 0.0},
            {"location": -0.05, "value": -0.15, "derivative": 0.0},
            {"location": 0.10, "value": 0.30, "derivative": 0.0},
            {"location": 0.28, "value": 0.70, "derivative": 0.0},
            {"location": 0.45, "value": 1.0, "derivative": 0.0},
            {"location": 1.0, "value": 1.0, "derivative": 0.0},
        ],
    },
}

# 绝对海拔（格）。offset 单位 = (Y - 128)/128。
PLAIN_Y = 70.0  # 平原：贴着海平面，轻微起伏
HILLS_Y = 155.0  # 丘陵：相对高度 85（<150，地理学上仍是丘陵）
BASIN_Y = 50.0  # 盆地：低于海平面 → 盆底积水成湖，四周由 BASIN_RIM 抬起成环
MOUNT_Y = 340.0  # 低山：相对高度 270（150-350），山麓开始有折点
MESO_Y = 600.0  # 中山：相对高度 530（350-1000），峰群 500-690，雪线以上
PLATEAU_Y = 480.0  # 高原：平顶面，岱崮的基座；抬到 480 才和中山拉开层次
PEAK_MAX_Y = 690.0  # 峰顶硬上限：世界顶 704，留 14 格给雪顶/树，超了直接削平


def _off(y):
    return (y - 128.0) / OFFSET_TO_BLOCKS


# 省份噪声 → 陆地 offset。梯级之间留 0.08-0.12 的过渡带（约 300-500 格），
# 高原/山地与盆地的落差就是山前带的坡度（200-300 格 / 300-400 格 ≈ 30-40°）。
LAND_OFFSET = {
    "coordinate": PROVINCE_COORD,
    "points": [
        {"location": -1.0, "value": _off(BASIN_Y)},
        {"location": -0.75, "value": _off(BASIN_Y)},
        {"location": -0.62, "value": _off(PLAIN_Y)},
        {"location": -0.25, "value": _off(PLAIN_Y)},
        {"location": -0.12, "value": _off(HILLS_Y)},
        {"location": 0.14, "value": _off(HILLS_Y)},
        {"location": 0.34, "value": _off(MOUNT_Y)},
        {"location": 0.44, "value": _off(MOUNT_Y)},
        {"location": 0.50, "value": _off(MESO_Y)},
        {"location": 0.68, "value": _off(MESO_Y)},
        {"location": 0.74, "value": _off(PLATEAU_Y)},
        {"location": 1.0, "value": _off(PLATEAU_Y)},
    ],
}

# 陆地权重：0 = 完全原版（海/海岸），1 = 完全按省份海拔。
LAND_WEIGHT = {
    "coordinate": OUR_CONTINENTS,
    "points": [
        {"location": -0.30, "value": 0.0},
        {"location": -0.16, "value": 0.0},
        {"location": -0.09, "value": 0.45},
        {"location": -0.03, "value": 0.90},
        {"location": 0.02, "value": 1.0},
        {"location": 1.0, "value": 1.0},
    ],
}

# factor（起伏强度）乘数：平原/高原压平，山地放大，丘陵原样。
RELIEF = {
    "coordinate": PROVINCE_COORD,
    "points": [
        {"location": -1.0, "value": 0.40},
        {"location": -0.75, "value": 0.40},
        {"location": -0.62, "value": 0.30},
        {"location": -0.25, "value": 0.30},
        {"location": -0.12, "value": 1.0},
        {"location": 0.14, "value": 1.0},
        {"location": 0.34, "value": 1.5},
        {"location": 0.44, "value": 1.5},
        {"location": 0.50, "value": 1.75},
        {"location": 0.68, "value": 1.75},
        {"location": 0.74, "value": 0.50},
        {"location": 1.0, "value": 0.50},
    ],
}

# 群系用的 erosion 目标值：越低越“山地”。让 /locate biome 与实际地表一致。
EROSION_TARGET = {
    "coordinate": PROVINCE_COORD,
    "points": [
        {"location": -1.0, "value": 0.90},
        {"location": -0.75, "value": 0.90},
        {"location": -0.62, "value": 0.55},
        {"location": -0.25, "value": 0.55},
        {"location": -0.12, "value": 0.15},
        {"location": 0.14, "value": 0.15},
        {"location": 0.34, "value": -0.50},
        {"location": 0.44, "value": -0.50},
        {"location": 0.50, "value": -0.65},
        {"location": 0.68, "value": -0.65},
        {"location": 0.74, "value": 0.30},
        {"location": 1.0, "value": 0.30},
    ],
}

# 山顶“变粗”：原版的 minecraft:jagged 噪声（1500 格尺度）把山做成尖脊，
# 抬升后就是一根根针。按海拔把它衰减掉，山顶就从尖锥变成穹状/块状山体，
# 崖顶有足够的宽度，岱崮的平顶才落得下。
JAG_SCALE = {
    "coordinate": DEGREE,
    "points": [
        {"location": 0.0, "value": 1.0},
        {"location": 110.0, "value": 0.95},
        {"location": 140.0, "value": 0.90},
        {"location": 165.0, "value": 0.80},
        {"location": 190.0, "value": 0.68},
        {"location": 320.0, "value": 0.60},
    ],
}

# 山地/高原内部的起伏（ridged 细节）。梯级样条把整片山地钉在同一海拔上，
# 山顶会“跟平原一样平”；这一层中尺度噪声给高海拔区补回 ±10-15 格的
# 山脊与洼地，又不至于退回尖锥。
RELIEF_MASK = {
    "coordinate": DEGREE,
    "points": [
        {"location": 0.0, "value": 0.0},
        {"location": 140.0, "value": 0.0},
        {"location": 180.0, "value": 0.45},
        {"location": 230.0, "value": 0.85},
        {"location": 280.0, "value": 1.0},
        {"location": 704.0, "value": 1.0},
    ],
}

# 原版 base_3d_noise 是三维噪声（随 y 变），在山地大 offset 下它会把密度
# 推成负值，切出悬空岛、倒挂岩墙、石头尖塔。这里按海拔把它减衰：
# 低地保持原样（保留原版洞穴与起伏感），越高越弱，高山区只剩“自己的”山形。
BASE_DAMP = {
    "coordinate": DEGREE,
    "points": [
        {"location": 0.0, "value": 1.0},
        {"location": 110.0, "value": 1.0},
        {"location": 170.0, "value": 0.62},
        {"location": 240.0, "value": 0.42},
        {"location": 340.0, "value": 0.30},
        {"location": 704.0, "value": 0.25},
    ],
}

# 关键：山地/高原内部的起伏必须直接加在 offset 域，而不是只加到 sloped_cheese 的
# 密度上。省份梯级在整片山地内是常数 → 零交叉恒定 → 山顶是一块绝对平面。
# 这里按省份乘一层中尺度噪声（波长约 600 格），offset 0.30 ≈ ±38 格。
TERRAIN_AMP = {
    "coordinate": PROVINCE_COORD,
    "points": [
        {"location": -1.0, "value": 0.04},
        {"location": -0.75, "value": 0.04},
        {"location": -0.62, "value": 0.05},
        {"location": -0.25, "value": 0.05},
        {"location": -0.12, "value": 0.45},
        {"location": 0.14, "value": 0.45},
        {"location": 0.34, "value": 0.85},
        {"location": 0.44, "value": 0.85},
        {"location": 0.50, "value": 1.05},
        {"location": 0.68, "value": 1.05},
        {"location": 0.74, "value": 0.40},
        {"location": 1.0, "value": 0.40},
    ],
}

RELIEF_NOISE_AMPLITUDE = 0.22

# 盆缘：真实盆地不是“一块低地”，而是被环状山地/丘陵圈起来的碗。
# 在盆地向平原过渡的那一窄条（province ≈ -0.80 .. -0.62）抬高 offset，
# 形成一圈山脊，盆底才是真正封闭的汇水区。
BASIN_RIM = {
    "coordinate": PROVINCE_COORD,
    "points": [
        {"location": -1.0, "value": 0.0},
        {"location": -0.90, "value": 0.0},
        {"location": -0.84, "value": 0.15},
        {"location": -0.76, "value": 0.50},
        {"location": -0.70, "value": 0.55},
        {"location": -0.64, "value": 0.20},
        {"location": -0.58, "value": 0.0},
        {"location": -0.25, "value": 0.0},
    ],
}


def basin_rim_term():
    return {
        "type": "minecraft:mul",
        "argument1": spline(BASIN_RIM),
        "argument2": spline(LAND_WEIGHT),
    }


# 山脊：只用一层平滑噪声永远出不了“脊”——山地会是一坨圆包。
# 做法是把噪声折叠成 1-2|n|（零交叉处成脊，|n| 越大越低），得到连成线的锐脊。
# 幅度按省份给：平原/盆地不要，丘陵轻微，山地最强，高原给一点边缘。
RIDGE_AMP = {
    "coordinate": PROVINCE_COORD,
    "points": [
        {"location": -1.0, "value": 0.0},
        {"location": -0.75, "value": 0.0},
        {"location": -0.62, "value": 0.0},
        {"location": -0.25, "value": 0.0},
        {"location": -0.12, "value": 0.18},
        {"location": 0.14, "value": 0.18},
        {"location": 0.34, "value": 0.45},
        {"location": 0.44, "value": 0.45},
        {"location": 0.50, "value": 0.72},
        {"location": 0.68, "value": 0.72},
        {"location": 0.74, "value": 0.20},
        {"location": 1.0, "value": 0.20},
    ],
}

# 细节起伏：上面几层噪声的波长都在 600 格以上，山体表面是一条条平滑的等值线，
# 落到 1 格 = 1 米的方块世界里就变成一圈圈"等高线台阶"（用户说的"一层层台阶"）。
# 叠一层约 40 格波长的细噪声把等值线打毛，台阶才像天然岩面而不是地形图。
FINE_AMP = {
    "coordinate": PROVINCE_COORD,
    "points": [
        {"location": -1.0, "value": 0.006},
        {"location": -0.75, "value": 0.006},
        {"location": -0.62, "value": 0.008},
        {"location": -0.25, "value": 0.008},
        {"location": -0.12, "value": 0.014},
        {"location": 0.14, "value": 0.014},
        {"location": 0.34, "value": 0.022},
        {"location": 0.44, "value": 0.022},
        {"location": 0.50, "value": 0.030},
        {"location": 0.68, "value": 0.030},
        {"location": 0.74, "value": 0.014},
        {"location": 1.0, "value": 0.014},
    ],
}


def fine_term():
    return {
        "type": "minecraft:mul",
        "argument1": {
            "type": "minecraft:noise",
            "noise": f"{NS}:uplift_fine",
            "xz_scale": 0.4,
            "y_scale": 0.0,
        },
        "argument2": {
            "type": "minecraft:mul",
            "argument1": spline(FINE_AMP),
            "argument2": spline(LAND_WEIGHT),
        },
    }


# 高海拔降温：温度参数随海拔下降，山顶群系才会从森林转成针叶/雪原。
TEMPERATURE_PER_OFFSET = -0.06


def spline(points):
    # 1.20.1 SplinePoint.codec requires "derivative" on every point.
    return {
        "type": "minecraft:spline",
        "spline": dict(points, points=[dict(p, derivative=0.0) for p in points["points"]]),
    }


def load_vanilla(name):
    with open(os.path.join(VAN_DIR, name + ".json"), encoding="utf-8") as fh:
        return json.load(fh)


def deep_patch(node, mapping):
    if isinstance(node, dict):
        return {k: deep_patch(v, mapping) for k, v in node.items()}
    if isinstance(node, list):
        return [deep_patch(v, mapping) for v in node]
    if isinstance(node, str) and node in mapping:
        return mapping[node]
    return node


def set_shifted_noise_scale(node, scale):
    """Only the mainland-size noise is rescaled; shifts keep their own frequency."""
    if isinstance(node, dict):
        if node.get("type") == "minecraft:shifted_noise":
            node = dict(node, xz_scale=scale)
        return {k: set_shifted_noise_scale(v, scale) for k, v in node.items()}
    if isinstance(node, list):
        return [set_shifted_noise_scale(v, scale) for v in node]
    return node


def continents_fn():
    # 大陆变大：内陆地多 → 平原/森林才有足够的地方铺开。
    return set_shifted_noise_scale(load_vanilla("continents"), CONTINENTS_SCALE)


def factor_fn():
    # 地形粗糙度也要跟着用同一套“大陆”，否则群系与地表形状又会脱钩；
    # 再乘一层按省份给的起伏系数：平原/高原压平，山地放大。
    return {
        "type": "minecraft:mul",
        "argument1": deep_patch(load_vanilla("factor"), {VAN_CONTINENTS: OUR_CONTINENTS}),
        "argument2": spline(RELIEF),
    }


def jaggedness_fn():
    return deep_patch(load_vanilla("jaggedness"), {VAN_CONTINENTS: OUR_CONTINENTS})


def one_minus_w():
    # 1 - landWeight，写成 add(1, mul(w, -1))：1.20.1 没有 minecraft:sub。
    return {
        "type": "minecraft:add",
        "argument1": 1.0,
        "argument2": {"type": "minecraft:mul", "argument1": spline(LAND_WEIGHT), "argument2": -1.0},
    }


def erosion_fn():
    # 群系由 noise_router 的 erosion 决定。陆地部分换成按省份给的“目标侵蚀度”：
    # 平原 0.55（平坦/森林）、丘陵 0.2、盆地 0.4、山地 -0.55（峰峦/雪峰）、
    # 高原 -0.2 —— /locate biome 报的群系就和脚下地表对得上了。
    return {
        "type": "minecraft:add",
        "argument1": {"type": "minecraft:mul", "argument1": VAN_EROSION, "argument2": one_minus_w()},
        "argument2": {"type": "minecraft:mul", "argument1": spline(EROSION_TARGET), "argument2": spline(LAND_WEIGHT)},
    }


def ridge_term():
    """山脊项：ridged = 1 - 2|noise|，乘省份幅度与陆地权重。"""
    folded = {
        "type": "minecraft:add",
        "argument1": {
            "type": "minecraft:mul",
            "argument1": {
                "type": "minecraft:abs",
                "argument": {
                    "type": "minecraft:noise",
                    "noise": f"{NS}:uplift_ridge",
                    "xz_scale": 0.45,
                    "y_scale": 0.0,
                },
            },
            "argument2": -2.0,
        },
        "argument2": 1.0,
    }
    return {
        "type": "minecraft:mul",
        "argument1": folded,
        "argument2": {
            "type": "minecraft:mul",
            "argument1": spline(RIDGE_AMP),
            "argument2": spline(LAND_WEIGHT),
        },
    }


def offset_fn():
    # 陆地直接指定海拔（省份梯级），海洋/海岸保留原版 offset，两者按陆地权重平滑混合；
    # 再叠一层按省份给幅度的中尺度地形噪声，让山地/高原内部有山脊、鞍部、谷地，
    # 而不是一块被梯级钉死的平板。
    base = {
        "type": "minecraft:add",
        "argument1": {"type": "minecraft:mul", "argument1": VAN_OFFSET, "argument2": one_minus_w()},
        "argument2": {"type": "minecraft:mul", "argument1": spline(LAND_OFFSET), "argument2": spline(LAND_WEIGHT)},
    }
    terrain = {
        "type": "minecraft:mul",
        "argument1": {
            "type": "minecraft:noise",
            "noise": f"{NS}:uplift_terrain",
            "xz_scale": 1.1,
            "y_scale": 0.0,
        },
        "argument2": {
            "type": "minecraft:mul",
            "argument1": spline(TERRAIN_AMP),
            "argument2": spline(LAND_WEIGHT),
        },
    }
    chain = {"type": "minecraft:add", "argument1": {"type": "minecraft:add", "argument1": {"type": "minecraft:add", "argument1": {"type": "minecraft:add", "argument1": base, "argument2": terrain}, "argument2": fine_term()}, "argument2": basin_rim_term()}, "argument2": ridge_term()}
    # 岱崮：在高原面上把崮体拉成平顶。mask=1 的地方顶面 = DAIGU_TOP（水平），
    # mask 从 0 到 1 的过渡带（约 10 格）就是接近垂直的侧壁。
    mask = daigu_mask()
    shaped = {
        "type": "minecraft:add",
        "argument1": {"type": "minecraft:mul", "argument1": chain, "argument2": one_minus(mask)},
        "argument2": {"type": "minecraft:mul", "argument1": DAIGU_TOP, "argument2": mask},
    }
    # 峰顶硬上限：中山 600 ± 起伏 ± 山脊最坏情况能冲到 800+，超过世界顶（704）
    # 会被削成一块平顶。先在天花板下面削，至少不会出现“贴着世界顶的大平盘”。
    return {
        "type": "minecraft:min",
        "argument1": shaped,
        "argument2": _off(PEAK_MAX_Y),
    }


def depth_fn():
    # 斜率必须保持 3/384 每格，零交叉才仍是 y = 128 + 128*offset；
    # 但 to_y 必须跟着新的世界高度延长，否则 320 以上梯度被夹平，
    # 那里永远没有地形（这就是原版 320 上限的实际形态）。
    span = WORLD_TOP_EXCLUSIVE - WORLD_MIN_Y
    return {
        "type": "minecraft:add",
        "argument1": {
            "type": "minecraft:y_clamped_gradient",
            "from_value": 1.5,
            "from_y": WORLD_MIN_Y,
            "to_value": 1.5 - 3.0 * span / 384.0,
            "to_y": WORLD_TOP_EXCLUSIVE,
        },
        "argument2": OUR_OFFSET,
    }


def sloped_cheese_fn():
    cheese = {
        "type": "minecraft:add",
        "argument1": {
            "type": "minecraft:mul",
            "argument1": 4.0,
            "argument2": {
                "type": "minecraft:quarter_negative",
                "argument": {
                    "type": "minecraft:mul",
                    "argument1": {
                        "type": "minecraft:add",
                        "argument1": OUR_DEPTH,
                        "argument2": {
                            "type": "minecraft:mul",
                            "argument1": OUR_JAGGEDNESS,
                            "argument2": {
                                "type": "minecraft:mul",
                                "argument1": {
                                    "type": "minecraft:half_negative",
                                    "argument": {
                                        "type": "minecraft:noise",
                                        "noise": "minecraft:jagged",
                                        "xz_scale": 1500.0,
                                        "y_scale": 0.0,
                                    },
                                },
                                "argument2": spline(JAG_SCALE),
                            },
                        },
                    },
                    "argument2": OUR_FACTOR,
                },
            },
        },
        "argument2": {
            "type": "minecraft:mul",
            "argument1": "minecraft:overworld/base_3d_noise",
            "argument2": spline(BASE_DAMP),
        },
    }
    # 高海拔区额外叠一层中尺度起伏（见 RELIEF_MASK），低处为 0，不影响平原。
    return {
        "type": "minecraft:add",
        "argument1": cheese,
        "argument2": {
            "type": "minecraft:mul",
            "argument1": {
                "type": "minecraft:noise",
                "noise": f"{NS}:uplift_relief",
                "xz_scale": 0.55,
                "y_scale": 0.0,
            },
            "argument2": {
                "type": "minecraft:mul",
                "argument1": spline(RELIEF_MASK),
                "argument2": RELIEF_NOISE_AMPLITUDE,
            },
        },
    }


def replace_refs(node):
    if isinstance(node, dict):
        return {k: replace_refs(v) for k, v in node.items()}
    if isinstance(node, list):
        return [replace_refs(v) for v in node]
    if isinstance(node, str):
        if node == VAN_SLOPED:
            return OUR_SLOPED
        if node == VAN_DEPTH:
            return OUR_DEPTH
        if node == VAN_EROSION:
            # 只改 noise_router 的 erosion：地形仍用原版 erosion 算 factor/jaggedness，
            # 变的是“群系怎么认这块地方”。
            return OUR_EROSION
        if node == VAN_CONTINENTS:
            return OUR_CONTINENTS
    return node


def temperature_shift():
    # 海拔越高越冷：offset 0（平原）不降温，山地带 -0.1，高原 -0.2 左右。
    return spline({
        "coordinate": OUR_OFFSET,
        "points": [
            {"location": 0.0, "value": 0.0},
            {"location": 0.6, "value": -0.15},
            {"location": 1.2, "value": -0.55},
            {"location": 2.0, "value": -0.95},
            {"location": 3.0, "value": -1.10},
        ],
    })


def temperature_cap():
    """海拔温度上限：越高，温度的天花板越低。

    只做加法（shift）是不够的：热带的原生温度可以到 0.8，加 -0.6 依旧暖，
    400 米高原上照样长丛林。这里用 min(原温度+偏移, 上限) 封顶：
    约 330 米以上任何纬度都进不了沙漠/丛林，450 米以上全部进寒带。
    """
    return spline({
        "coordinate": OUR_OFFSET,
        "points": [
            {"location": 0.0, "value": 1.0},
            {"location": 0.5, "value": 0.85},
            {"location": 1.0, "value": 0.45},
            {"location": 1.6, "value": -0.05},
            {"location": 2.2, "value": -0.35},
            {"location": 3.0, "value": -0.55},
        ],
    })


def rescale_height_refs(node):
    """把原版写死的“世界顶部渐隐”高度搬到 768 世界。

    原版 overworld 的 final_density / initial_density 里各有一条
    y_clamped_gradient：240 → 256，值 1 → 0。它把 y>256 的密度整体压成负值，
    于是无论 offset 抬多高，方块最多只能长到 ~256 —— 这就是“山顶永远 252 格”。
    按.world 顶部重算：顶部往下 80 格开始收，往下 64 格收完。
    """
    fade_start = WORLD_TOP_EXCLUSIVE - 80
    fade_end = WORLD_TOP_EXCLUSIVE - 64
    if isinstance(node, dict):
        if (node.get("type") == "minecraft:y_clamped_gradient"
                and node.get("from_y") == 240 and node.get("to_y") == 256):
            node = dict(node, from_y=fade_start, to_y=fade_end)
        return {k: rescale_height_refs(v) for k, v in node.items()}
    if isinstance(node, list):
        return [rescale_height_refs(v) for v in node]
    return node


def strip_cave_entrances(node):
    """拆掉原版“洞口 + 石柱 + 意面洞”这一整套洞穴分支。

    vanilla 的 final_density 深处有一个 range_choice：

        range_choice(input=sloped_cheese, min_inclusive=-1e6,
                     when_in_range = min(sloped_cheese, 5 * caves/entrances),
                     when_out_of_range = max(..., caves/pillars))

    它的输入几乎总是 >= -1e6，所以实际生效的是 when_in_range 那一支：
    用 entrances 噪声把 sloped_cheese 压成负值，在接近地表处掏出洞口、
    并把 spaghetti/pillars 串起来。只删顶层 min 里的 noodle 是不够的 ——
    这个 range_choice 才是“地下还有巨大洞穴”的真凶。

    直接把这个 range_choice 换成它的输入（我们的 sloped_cheese），
    地形实心密度不变，洞穴入口整条链路消失。
    """
    if isinstance(node, dict):
        if node.get("type") == "minecraft:range_choice":
            src = node.get("input")
            if isinstance(src, str) and "sloped_cheese" in src:
                return src
        return {k: strip_cave_entrances(v) for k, v in node.items()}
    if isinstance(node, list):
        return [strip_cave_entrances(v) for v in node]
    return node


def strip_cave_density(node):
    """关掉原版噪声洞穴：final_density 顶层是 min(压缩后的 cheese, caves/noodle)。

    拆掉 caves 那一支后，密度只剩“实心地表”的部分，剖面上不再有噪声洞穴。
    雕挖式隧道（carver）不在这里，由 NoVanillaCarversMixin 处理。
    """
    if isinstance(node, dict) and node.get("type") == "minecraft:min":
        a1, a2 = node.get("argument1"), node.get("argument2")
        if isinstance(a2, str) and "/caves/" in a2:
            return a1
        if isinstance(a1, str) and "/caves/" in a1:
            return a2
    return node


"""
DEM 样片嵌入（m03220）：把 2 km 岱崮高度图羽化地嵌进普通「真实地形」世界。

中心的 half_size 方块内完全用 DEM 密度，外圈 feather 方块内 smoothstep 回省份地形，
两套密度的零交叉点连续过渡，所以不会出现接缝墙。改坐标/尺寸只要改这里。
"""
DEM_PATCH = {
    "enabled": True,
    "heightmap": f"{NS}:daigu_2km",
    "scale": 0.0625,
    "center_x": 0.0,
    "center_z": 0.0,
    "half_size": 1024.0,
    "feather": 1400.0,
}


def dem_blend(base_node, patch_node=None):
    """把一段密度包进 DEM 样片（DEM_PATCH.enabled=false 时原样返回）。"""
    if not DEM_PATCH["enabled"]:
        return base_node
    if patch_node is None:
        patch_node = {
            "type": "forgeborneodyssey:dem_height",
            "heightmap": DEM_PATCH["heightmap"],
            "scale": DEM_PATCH["scale"],
        }
    return {
        "type": "forgeborneodyssey:dem_blend",
        "base": base_node,
        "patch": patch_node,
        "center_x": DEM_PATCH["center_x"],
        "center_z": DEM_PATCH["center_z"],
        "half_size": DEM_PATCH["half_size"],
        "feather": DEM_PATCH["feather"],
    }


def noise_settings():
    with open(SRC, encoding="utf-8-sig") as fh:
        ns = json.load(fh)
    # noise_settings 自带的噪声网格范围必须跟 dimension_type 对齐。
    # 原版是 min_y=-64 / height=384：抄过来不改的话，地形生成只覆盖 -64..319，
    # 山再怎么抬也长不到 320 以上 —— 这就是“山顶永远 200 多格”的真正上限。
    ns["noise"] = dict(ns.get("noise") or {}, min_y=WORLD_MIN_Y, height=WORLD_HEIGHT)
    router = rescale_height_refs(replace_refs(ns["noise_router"]))
    router["temperature"] = {
        "type": "minecraft:min",
        "argument1": {
            "type": "minecraft:add",
            "argument1": router["temperature"],
            "argument2": temperature_shift(),
        },
        "argument2": temperature_cap(),
    }
    router["final_density"] = dem_blend(strip_cave_entrances(strip_cave_density(router["final_density"])))
    router["initial_density_without_jaggedness"] = dem_blend(strip_cave_entrances(
        router["initial_density_without_jaggedness"]))
    # 群系用的 depth 也要跟 DEM 地表一致：否则省份说“这里是 600 米山体”，
    # 而 DEM 实际只有 390 米，表层 depth 会落在 1.1 附近，直接把深暗群系（幽匿块）拉到地表。
    router["depth"] = dem_blend(router["depth"], {
        "type": "forgeborneodyssey:dem_height",
        "heightmap": DEM_PATCH["heightmap"],
        "scale": 1.0 / 128.0,
    })
    ns["noise_router"] = router
    return ns


def world_preset():
    return {
        "dimensions": {
            "minecraft:overworld": {
                "type": DIM_TYPE,
                "generator": {
                    "type": "minecraft:noise",
                    "biome_source": {
                        "type": "minecraft:multi_noise",
                        "preset": "minecraft:overworld",
                    },
                    "settings": f"{NS}:real_terrain",
                },
            },
            "minecraft:the_end": {
                "type": "minecraft:the_end",
                "generator": {
                    "type": "minecraft:noise",
                    "biome_source": {"type": "minecraft:the_end"},
                    "settings": "minecraft:end",
                },
            },
            "minecraft:the_nether": {
                "type": "minecraft:the_nether",
                "generator": {
                    "type": "minecraft:noise",
                    "biome_source": {
                        "type": "minecraft:multi_noise",
                        "preset": "minecraft:nether",
                    },
                    "settings": "minecraft:nether",
                },
            },
        }
    }


def dimension_type():
    # Vanilla overworld dimension type, only the vertical extent is changed.
    return {
        "ambient_light": 0.0,
        "bed_works": True,
        "coordinate_scale": 1.0,
        "effects": f"{NS}:real_terrain",
        "has_ceiling": False,
        "has_raids": True,
        "has_skylight": True,
        "height": WORLD_HEIGHT,
        "infiniburn": "#minecraft:infiniburn_overworld",
        "logical_height": WORLD_HEIGHT,
        "min_y": WORLD_MIN_Y,
        "monster_spawn_block_light_limit": 0,
        "monster_spawn_light_level": {
            "type": "minecraft:uniform",
            "value": {"max_inclusive": 7, "min_inclusive": 0},
        },
        "natural": True,
        "piglin_safe": False,
        "respawn_anchor_works": False,
        "ultrawarm": False,
    }


def write(rel, doc):
    path = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(doc, fh, ensure_ascii=False, indent=2)
        fh.write("\n")
    print("wrote", os.path.relpath(path, ROOT))


def main():
    base = os.path.join(NS, "worldgen")
    write(os.path.join(base, "noise_settings", "real_terrain.json"), noise_settings())
    write(os.path.join(base, "density_function", "uplift", "erosion.json"), erosion_fn())
    write(os.path.join(base, "density_function", "uplift", "continents.json"), continents_fn())
    write(os.path.join(base, "density_function", "uplift", "factor.json"), factor_fn())
    write(os.path.join(base, "density_function", "uplift", "jaggedness.json"), jaggedness_fn())
    write(os.path.join(base, "density_function", "uplift", "offset.json"), offset_fn())
    # Java 侧（GeoStrataReplacer）要按这两张函数判断“这一列是不是崮”：
    # mask 决定崮体范围，level 给出这一列所属崮顶的绝对海拔。
    write(os.path.join(base, "density_function", "uplift", "daigu_mask.json"), daigu_mask())
    write(os.path.join(base, "density_function", "uplift", "daigu_level.json"), DAIGU_TOP)
    write(os.path.join(base, "density_function", "uplift", "depth.json"), depth_fn())
    write(os.path.join(base, "density_function", "uplift", "sloped_cheese.json"), sloped_cheese_fn())
    write(os.path.join(base, "noise", "uplift_province.json"), {"firstOctave": -10, "amplitudes": [1.0, 0.5]})
    write(os.path.join(base, "noise", "uplift_relief.json"), {"firstOctave": -8, "amplitudes": [1.0, 0.5]})
    write(os.path.join(base, "noise", "uplift_terrain.json"), {"firstOctave": -8, "amplitudes": [1.0, 0.5]})
    write(os.path.join(base, "noise", "uplift_fine.json"), {"firstOctave": -4, "amplitudes": [1.0, 0.5]})
    write(os.path.join(base, "noise", "uplift_ridge.json"), {"firstOctave": -6, "amplitudes": [1.0, 0.5]})
    write(os.path.join(base, "noise", "uplift_daigu.json"), {"firstOctave": -4, "amplitudes": [1.0, 0.5]})
    write(os.path.join(base, "noise", "uplift_daigu_level.json"), {"firstOctave": -6, "amplitudes": [1.0, 0.5]})
    write(os.path.join(base, "world_preset", "real_terrain.json"), world_preset())
    write(os.path.join(NS, "dimension_type", "real_terrain.json"), dimension_type())
    # The create-world "World Type" list only shows presets in this tag
    # (see vanilla tags/worldgen/world_preset/normal.json). Tags merge, so
    # vanilla values stay in place.
    write(
        os.path.join("minecraft", "tags", "worldgen", "world_preset", "normal.json"),
        {"replace": False, "values": [f"{NS}:real_terrain"]},
    )
    write_build_stamp()
    validate_density_functions(os.path.join(OUT, base, "density_function"))


def validate_density_functions(root):
    """生成后自检：density_function 的每个节点都必须是带 type 的对象。

    1.20.1 的 codec 先读 "type"，缺了就是启动时 Failed to parse → 注册表加载失败。
    这类错误代价是整个游戏进不去，所以在生成阶段就报错，不要等用户打包试。
    """
    bad = []

    def ok_shorthand(node):
        # 1.20.1 的 spline 是可以不带 type 的：靠 coordinate+points 识别；
        # points 里的单点则是 location/value/derivative 三元组。
        if "coordinate" in node and "points" in node:
            return True
        return set(node) <= {"location", "value", "derivative"}

    def walk(node, path):
        if isinstance(node, dict):
            if "type" not in node and not ok_shorthand(node):
                bad.append((path, "缺少 type: " + json.dumps(node, ensure_ascii=False)[:120]))
            for value in node.values():
                walk(value, path)
        elif isinstance(node, list):
            for value in node:
                walk(value, path)

    count = 0
    for dirpath, _dirnames, filenames in os.walk(root):
        for name in filenames:
            if not name.endswith(".json"):
                continue
            full = os.path.join(dirpath, name)
            with open(full, encoding="utf-8") as fh:
                data = json.load(fh)
            walk(data, os.path.relpath(full, root).replace("\\", "/"))
            count += 1
    if bad:
        for path, why in bad:
            print(f"[density_function 自检失败] {path}: {why}")
        raise SystemExit(1)
    print(f"density_function 自检通过（{count} 个文件）")


def write_build_stamp():
    amps = [TERRAIN_AMP["points"][i]["value"] for i in (3, 5, 1, 7, 9)]
    stamp = (f"v20 {datetime.datetime.now():%Y-%m-%d %H:%M} | "
             f"平原{PLAIN_Y:.0f}/丘陵{HILLS_Y:.0f}/盆地{BASIN_Y:.0f}/"
             f"低山{MOUNT_Y:.0f}/中山{MESO_Y:.0f}/高原{PLATEAU_Y:.0f} | "
             + (f"DEM样片@{DEM_PATCH['center_x']:.0f},{DEM_PATCH['center_z']:.0f} 半径{DEM_PATCH['half_size']:.0f}+羽化{DEM_PATCH['feather']:.0f}"
                if DEM_PATCH["enabled"] else "无DEM样片") + " | amp " + "/".join(f"{a:.2f}" for a in amps))
    path = os.path.join(os.path.dirname(OUT), "forgeborneodyssey_terrain_build.txt")
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        fh.write(stamp + "\n")
    print("wrote", os.path.relpath(path, ROOT))


if __name__ == "__main__":
    main()
