"""夏朝都邑精细复原：11 件装饰方块的贴图 / 模型 / blockstate / item model / 掉落表 / 语言键生成器。

方块（全部无朝向静态装饰，无配方）：
  bronze_jue / bronze_ding / white_pottery_dou / crucible / pottery_mold /
  bronze_slag_pile / turquoise_raw_pile / turquoise_blank_pile / jade_cong /
  lacquer_tray / cinnabar_layer

产出：
  src/main/resources/assets/forgeborneodyssey/textures/block/*.png   16x16 RGBA 像素画贴图
  src/main/resources/assets/forgeborneodyssey/models/block/<id>.json
  src/main/resources/assets/forgeborneodyssey/models/item/<id>.json   parent -> 同名 block 模型
  src/main/resources/assets/forgeborneodyssey/blockstates/<id>.json
  src/main/resources/data/forgeborneodyssey/loot_tables/blocks/<id>.json
  src/main/resources/assets/forgeborneodyssey/lang/{zh_cn,en_us}.json  追加 block./item. 键

用法：
  py -X utf8 tools/dev/gen_xia_capital_relics.py

约定：
  - 每个元素六个面都写 texture；模型顶层写 textures.particle。
  - 仅用 Minecraft 原生允许的元素旋转角 0 / +-22.5 / +-45。
  - 贴图默认由 MC 自动 UV（按元素世界坐标投影）；需要整张图案铺满的面显式给 uv [0,0,16,16]。
  - 所有元素盒的 from/to 在 0..16 内，且无同向共面重叠（tools/dev/model_coplanar_check.py 通过）。
  - 脚本幂等：重复运行覆盖同样的文件；语言文件只插入缺失的键，不动其它键/行。
"""
from __future__ import annotations

import json
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/forgeborneodyssey"
DATA = ROOT / "src/main/resources/data/forgeborneodyssey"
LANG = ASSETS / "lang"
TEX = ASSETS / "textures/block"
MOD = "forgeborneodyssey"

FACE_ORDER = ("down", "up", "north", "south", "west", "east")
ALLOWED_ANGLES = {-45, -22.5, 0, 22.5, 45}

# 中文名 / 英文名
NAMES = {
    "bronze_jue": ("青铜爵", "Bronze Jue"),
    "bronze_ding": ("青铜鼎", "Bronze Ding"),
    "white_pottery_dou": ("白陶豆", "White Pottery Dou"),
    "crucible": ("陶坩埚", "Crucible"),
    "pottery_mold": ("陶范", "Pottery Mold"),
    "bronze_slag_pile": ("炼铜渣堆", "Bronze Slag Pile"),
    "turquoise_raw_pile": ("绿松石料堆", "Turquoise Raw Pile"),
    "turquoise_blank_pile": ("绿松石嵌片堆", "Turquoise Inlay Pile"),
    "jade_cong": ("玉琮", "Jade Cong"),
    "lacquer_tray": ("朱漆木盘", "Lacquered Tray"),
    "cinnabar_layer": ("朱砂层", "Cinnabar Layer"),
}


# ============================================================================
# 贴图工具
# ============================================================================
def clamp(v):
    return max(0, min(255, int(round(v))))


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t)


def shade(c, d):
    return (c[0] + d, c[1] + d, c[2] + d)


def put(px, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        px[x, y] = (clamp(c[0]), clamp(c[1]), clamp(c[2]), 255)


def noise_field(seed, cell=4.0):
    """16x16 平滑值噪声，返回 [y][x] in 0..1。"""
    rnd = random.Random(seed)
    n = int(16 / cell) + 3
    grid = [[rnd.random() for _ in range(n + 1)] for _ in range(n + 1)]
    out = [[0.0] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            fx, fy = x / cell, y / cell
            ix, iy = int(fx), int(fy)
            tx, ty = fx - ix, fy - iy
            tx = tx * tx * (3 - 2 * tx)
            ty = ty * ty * (3 - 2 * ty)
            a = grid[iy][ix]
            b = grid[iy][ix + 1]
            c = grid[iy + 1][ix]
            d = grid[iy + 1][ix + 1]
            out[y][x] = (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty
    return out


def save_tex(name, fn, seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    fn(px, rnd)
    TEX.mkdir(parents=True, exist_ok=True)
    img.save(TEX / f"{name}.png")


# ---------------------------------------------------------------- 青铜
def _bronze_fn(seed, base, patina, patina_dark, shine, dark, verd=0.52, bands=(5, 11)):
    def fn(px, rnd):
        n_lo = noise_field(seed * 13 + 1, 4.0)
        n_hi = noise_field(seed * 13 + 2, 2.0)
        thr = 0.96 - verd * 0.85
        for y in range(16):
            for x in range(16):
                v = 0.58 * n_lo[y][x] + 0.42 * n_hi[y][x]
                t = v + rnd.uniform(-0.10, 0.10)
                if t > thr:
                    k = min(1.0, (t - thr) / 0.16)
                    c = mix(patina_dark, patina, 0.25 + 0.75 * k)
                    if rnd.random() < 0.18:
                        c = mix(c, patina_dark, 0.60)
                    if rnd.random() < 0.07:
                        c = mix(c, shine, 0.55)
                else:
                    k = max(0.0, min(1.0, t / max(0.05, thr)))
                    c = mix(dark, base, 0.15 + 0.85 * k)
                    if rnd.random() < 0.12:
                        c = mix(c, shine, 0.55)
                    if rnd.random() < 0.10:
                        c = mix(c, dark, 0.55)
                d = rnd.randint(-8, 8)
                if y in bands:
                    d -= 9
                    c = mix(c, dark, 0.15)
                elif y - 1 in bands:
                    d += 5
                put(px, x, y, shade(c, d))
    return fn


def _bronze_inner_fn(seed, base, green, brown, glint):
    def fn(px, rnd):
        n_lo = noise_field(seed * 11 + 1, 3.5)
        n_hi = noise_field(seed * 11 + 2, 1.7)
        for y in range(16):
            for x in range(16):
                v = 0.6 * n_lo[y][x] + 0.4 * n_hi[y][x] + rnd.uniform(-0.08, 0.08)
                if v > 0.52:
                    c = mix(base, green, min(1.0, (v - 0.52) / 0.25))
                else:
                    c = mix(base, brown, max(0.0, (0.52 - v) / 0.3))
                if rnd.random() < 0.05:
                    c = mix(c, glint, 0.6)
                elif rnd.random() < 0.10:
                    c = mix(c, (18, 20, 18), 0.5)
                put(px, x, y, shade(c, rnd.randint(-5, 5)))
    return fn


# ---------------------------------------------------------------- 白陶
def _white_pottery_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 7 + 1, 3.0)
        n_hi = noise_field(seed * 7 + 2, 1.6)
        base = (228, 219, 199)
        warm = (204, 190, 164)
        cool = (202, 198, 184)
        hi = (247, 242, 229)
        speck = (176, 162, 138)
        for y in range(16):
            band = 0.0
            if y in (3, 9):
                band = -0.35
            elif y in (4, 10):
                band = 0.22
            for x in range(16):
                v = 0.55 * n_lo[y][x] + 0.45 * n_hi[y][x]
                c = mix(cool, base, min(1.0, 0.2 + v * 1.3))
                if band < 0:
                    c = mix(c, warm, -band)
                elif band > 0:
                    c = mix(c, hi, band * 0.8)
                r = rnd.random()
                if r < 0.05:
                    c = speck
                elif r < 0.11:
                    c = mix(c, hi, 0.8)
                else:
                    c = shade(c, rnd.randint(-6, 6))
                put(px, x, y, c)
    return fn


def _white_inner_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 5 + 1, 3.0)
        n_hi = noise_field(seed * 5 + 2, 1.5)
        base = (150, 138, 118)
        dark = (112, 100, 84)
        light = (184, 172, 148)
        for y in range(16):
            for x in range(16):
                v = 0.55 * n_lo[y][x] + 0.45 * n_hi[y][x]
                c = mix(dark, base, min(1.0, 0.15 + v * 1.5))
                if rnd.random() < 0.08:
                    c = mix(c, light, 0.7)
                if x in (0, 15) or y in (0, 15):
                    c = mix(c, dark, 0.35)
                put(px, x, y, shade(c, rnd.randint(-5, 5)))
    return fn


# ---------------------------------------------------------------- 坩埚
def _crucible_clay_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 3 + 1, 4.0)
        n_hi = noise_field(seed * 3 + 2, 1.5)
        base = (140, 98, 74)
        grey = (116, 104, 92)
        light = (184, 152, 118)
        dark = (82, 60, 48)
        soot = (56, 46, 42)
        for y in range(16):
            for x in range(16):
                v = 0.55 * n_lo[y][x] + 0.45 * n_hi[y][x]
                c = mix(grey, base, max(0.0, min(1.0, (v - 0.22) * 1.9)))
                r = rnd.random()
                if r < 0.16:
                    c = mix(c, light, 0.70)
                elif r < 0.30:
                    c = mix(c, dark, 0.60)
                if rnd.random() < 0.06:
                    c = mix(c, soot, 0.70)
                d = rnd.randint(-8, 8)
                if y >= 13:
                    d -= 10
                    c = mix(c, soot, 0.22)
                if y % 5 == 2 and rnd.random() < 0.55:
                    d += 6
                put(px, x, y, shade(c, d))
    return fn


def _crucible_inner_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 3 + 5, 3.4)
        n_hi = noise_field(seed * 3 + 6, 1.6)
        base = (56, 44, 38)
        soot = (28, 24, 22)
        slag_g = (60, 104, 92)
        slag_b = (44, 72, 86)
        rust = (116, 66, 38)
        for y in range(16):
            for x in range(16):
                v = 0.62 * n_lo[y][x] + 0.38 * n_hi[y][x] + rnd.uniform(-0.06, 0.06)
                if v > 0.58:
                    c = mix(base, slag_g, min(1.0, (v - 0.58) / 0.20))
                elif v < 0.36:
                    c = mix(soot, base, max(0.0, v / 0.36))
                else:
                    c = mix(base, soot, 0.25)
                r = rnd.random()
                if r < 0.06:
                    c = mix(c, rust, 0.65)
                elif r < 0.11:
                    c = mix(c, slag_b, 0.65)
                elif r < 0.16:
                    c = mix(c, (92, 132, 118), 0.55)
                put(px, x, y, shade(c, rnd.randint(-5, 5)))
    return fn


def _crucible_slag_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 3 + 9, 3.0)
        n_hi = noise_field(seed * 3 + 10, 1.4)
        base = (44, 38, 34)
        dark = (22, 20, 18)
        green = (66, 108, 92)
        teal = (96, 142, 126)
        rust = (136, 70, 38)
        brown = (88, 58, 40)
        for y in range(16):
            for x in range(16):
                v = 0.55 * n_lo[y][x] + 0.45 * n_hi[y][x] + rnd.uniform(-0.08, 0.08)
                if v > 0.60:
                    c = mix(green, teal, min(1.0, (v - 0.60) / 0.22))
                elif v < 0.40:
                    c = mix(dark, brown, max(0.0, (v - 0.2) / 0.2))
                else:
                    c = mix(base, green, (v - 0.40) / 0.20 * 0.55)
                r = rnd.random()
                if r < 0.05:
                    c = mix(c, (152, 172, 152), 0.70)
                elif r < 0.12:
                    c = mix(c, rust, 0.70)
                elif r < 0.19:
                    c = mix(c, dark, 0.70)
                put(px, x, y, shade(c, rnd.randint(-5, 5)))
    return fn


# ---------------------------------------------------------------- 陶范
def _pottery_mold_clay_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 5 + 11, 3.8)
        n_hi = noise_field(seed * 5 + 12, 1.8)
        base = (128, 100, 86)
        grey = (106, 100, 94)
        light = (164, 140, 120)
        dark = (80, 62, 54)
        for y in range(16):
            for x in range(16):
                v = 0.55 * n_lo[y][x] + 0.45 * n_hi[y][x]
                c = mix(grey, base, max(0.0, min(1.0, (v - 0.22) * 1.9)))
                r = rnd.random()
                if r < 0.14:
                    c = mix(c, light, 0.65)
                elif r < 0.26:
                    c = mix(c, dark, 0.55)
                d = rnd.randint(-7, 7)
                if y % 4 == 2:
                    d -= 6
                put(px, x, y, shade(c, d))
    return fn


def _pottery_mold_cavity_fn():
    """陶范腔面：阴刻凹腔 + 中央凸起的简化青铜铍/圭形范芯（对称、素面横槽）。"""

    def fn(px, rnd):
        n1 = noise_field(211, 3.5)
        cav = (88, 70, 62)
        cav_d = (64, 51, 45)
        cav_l = (106, 86, 74)
        edge_shadow = (50, 38, 34)
        body = (144, 116, 98)
        body_hi = (182, 156, 128)
        body_d = (108, 84, 70)
        groove = (60, 44, 38)
        for y in range(16):
            for x in range(16):
                v = n1[y][x]
                c = mix(cav_d, cav, 0.35 + 0.65 * v)
                if rnd.random() < 0.15:
                    c = mix(c, cav_l, 0.60)
                put(px, x, y, shade(c, rnd.randint(-6, 6)))
        # 凹腔边沿阴影（贴图内缩一点，避开被凸棱盖住的边缘）
        for y in range(16):
            for x in range(16):
                if x in (2, 13) or y in (1, 14):
                    put(px, x, y, shade(mix(cav_d, edge_shadow, 0.55), rnd.randint(-5, 5)))
        # 范芯凸起轮廓（上尖下窄的长叶形）
        half = {2: 0.7, 3: 1.7, 4: 2.6, 5: 3.1, 6: 3.3, 7: 3.3, 8: 3.1, 9: 2.5,
                10: 1.9, 11: 1.4, 12: 0.9, 13: 0.6}
        for y, hw in half.items():
            for x in range(16):
                dx = abs(x - 7.5)
                if dx <= hw:
                    if dx > hw - 1.0:
                        c = groove
                    elif y in (4, 9):
                        c = mix(body_d, groove, 0.55)          # 横向束槽
                    elif dx < 0.6:
                        c = body_hi if x == 7 else mix(body_hi, body, 0.55)   # 中央脊
                    else:
                        c = body if (x + y) % 2 == 0 else mix(body, body_d, 0.28)
                    if rnd.random() < 0.12:
                        c = mix(c, body_hi, 0.50)
                    put(px, x, y, shade(c, rnd.randint(-5, 5)))
        for y in (3, 11):
            put(px, 7, y, groove)
            put(px, 8, y, groove)
    return fn


# ---------------------------------------------------------------- 渣堆 / 绿松石
def _bronze_slag_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 9 + 1, 3.2)
        n_hi = noise_field(seed * 9 + 2, 1.5)
        base = (38, 44, 38)
        green = (48, 88, 72)
        tealg = (88, 136, 116)
        rust = (100, 60, 38)
        brown = (64, 46, 34)
        dark = (16, 18, 16)
        glint = (158, 186, 164)
        for y in range(16):
            for x in range(16):
                v = 0.55 * n_lo[y][x] + 0.45 * n_hi[y][x] + rnd.uniform(-0.08, 0.08)
                if v > 0.63:
                    c = mix(green, tealg, min(1.0, (v - 0.63) / 0.22))
                elif v < 0.37:
                    c = mix(dark, brown, max(0.0, v / 0.37))
                else:
                    c = mix(base, green, (v - 0.37) / 0.26 * 0.60)
                r = rnd.random()
                if r < 0.05:
                    c = mix(c, glint, 0.78)
                elif r < 0.12:
                    c = mix(c, rust, 0.60)
                elif r < 0.20:
                    c = dark
                put(px, x, y, shade(c, rnd.randint(-7, 7)))
    return fn


def _turquoise_raw_fn(seed):
    veins = [(2, 2), (3, 3), (4, 3), (5, 4), (5, 5), (11, 1), (12, 2), (13, 2), (13, 3),
             (12, 8), (11, 9), (10, 9), (9, 10), (4, 11), (5, 12), (6, 12), (7, 13),
             (1, 8), (2, 9), (14, 12), (13, 13), (8, 5), (8, 6), (3, 14), (10, 14)]

    def fn(px, rnd):
        n_lo = noise_field(seed * 9 + 21, 3.2)
        n_hi = noise_field(seed * 9 + 22, 1.5)
        base = (62, 146, 134)
        light = (108, 190, 170)
        deep = (40, 108, 118)
        pale = (180, 224, 208)
        vein = (52, 54, 46)
        vein2 = (32, 36, 36)
        brown = (116, 100, 72)
        for y in range(16):
            for x in range(16):
                v = 0.55 * n_lo[y][x] + 0.45 * n_hi[y][x] + rnd.uniform(-0.09, 0.09)
                if v > 0.56:
                    c = mix(base, light, min(1.0, (v - 0.56) / 0.20))
                elif v < 0.40:
                    c = mix(deep, base, max(0.0, (v - 0.18) / 0.22))
                else:
                    c = mix(deep, base, 0.55 + (v - 0.40) * 1.2)
                r = rnd.random()
                if r < 0.07:
                    c = mix(c, pale, 0.72)
                elif r < 0.13:
                    c = mix(c, deep, 0.55)
                elif r < 0.17:
                    c = mix(c, brown, 0.55)
                if (x, y) in veins:
                    c = vein if rnd.random() < 0.6 else vein2
                put(px, x, y, shade(c, rnd.randint(-6, 6)))
    return fn


def _turquoise_blank_fn(seed):
    """磨制好的嵌片正面：浅蓝绿抛光小方片，四周倒角、左上受光、右下压暗。"""

    def fn(px, rnd):
        base = (116, 198, 182)
        hi = (178, 232, 216)
        mid = (142, 214, 198)
        deep = (72, 150, 142)
        dark = (48, 112, 108)
        white = (230, 248, 240)
        for y in range(16):
            for x in range(16):
                e = min(x, y, 15 - x, 15 - y)
                if e == 0:
                    if x == 15 and y == 15:
                        c = dark
                    elif x == 0 or y == 0:
                        c = mix(base, hi, 0.40)
                    else:
                        c = mix(deep, dark, 0.45)
                elif e == 1:
                    if x == 1 or y == 1:
                        c = mix(hi, base, 0.15)
                    else:
                        c = deep
                else:
                    g = (x + y) / 30.0  # 0 左上 -> 1 右下
                    c = mix(hi, base, 0.20 + 0.55 * g)
                    c = mix(c, mid, 0.35)
                    if e == 2 and (x == 2 or y == 2):
                        c = mix(c, hi, 0.55)
                c = shade(c, rnd.randint(-5, 5))
                put(px, x, y, c)
        put(px, 4, 4, white)
        put(px, 5, 4, mix(white, hi, 0.45))
        put(px, 4, 5, mix(white, hi, 0.55))
        put(px, 6, 3, mix(hi, white, 0.55))
        put(px, 10, 10, mix(base, white, 0.75))
        put(px, 11, 10, mix(base, white, 0.55))
    return fn


# ---------------------------------------------------------------- 玉琮
def _jade_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 3 + 31, 4.0)
        n_hi = noise_field(seed * 3 + 32, 2.0)
        base = (136, 158, 114)
        blue = (110, 132, 120)
        pale = (180, 198, 152)
        deep = (96, 120, 102)
        for y in range(16):
            for x in range(16):
                v = 0.60 * n_lo[y][x] + 0.40 * n_hi[y][x]
                c = mix(blue, base, max(0.0, min(1.0, (v - 0.18) * 1.8)))
                if y in (3, 4, 10, 11) and rnd.random() < 0.5:
                    c = mix(c, pale, 0.25)
                r = rnd.random()
                if r < 0.07:
                    c = mix(c, pale, 0.70)
                elif r < 0.14:
                    c = mix(c, deep, 0.60)
                put(px, x, y, shade(c, rnd.randint(-6, 6)))
    return fn


def _jade_hole_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 3 + 41, 3.0)
        n_hi = noise_field(seed * 3 + 42, 1.5)
        dark = (24, 34, 32)
        base = (36, 50, 46)
        light = (54, 72, 64)
        for y in range(16):
            for x in range(16):
                v = 0.6 * n_lo[y][x] + 0.4 * n_hi[y][x]
                c = mix(dark, base, min(1.0, 0.2 + v * 1.3))
                if rnd.random() < 0.08:
                    c = mix(c, light, 0.6)
                put(px, x, y, shade(c, rnd.randint(-4, 4)))
    return fn


def _jade_ridge_fn(seed):
    """玉琮四角简化兽面 + 横棱：左右对称的眉、眼、鼻脊与上下横棱。"""

    def fn(px, rnd):
        n_lo = noise_field(seed * 3 + 51, 3.5)
        n_hi = noise_field(seed * 3 + 52, 1.7)
        base = (130, 152, 110)
        blue = (106, 128, 116)
        pale = (180, 196, 150)
        groove = (56, 80, 70)
        hi = (206, 220, 182)
        pupil = (38, 58, 52)
        for y in range(16):
            for x in range(16):
                v = 0.55 * n_lo[y][x] + 0.45 * n_hi[y][x]
                c = mix(blue, base, max(0.0, min(1.0, (v - 0.2) * 1.7)))
                if rnd.random() < 0.08:
                    c = mix(c, pale, 0.6)
                put(px, x, y, shade(c, rnd.randint(-6, 6)))

        def line(y, x0, x1, col):
            for x in range(x0, x1 + 1):
                if 0 <= y < 16:
                    put(px, x, y, shade(col, rnd.randint(-4, 4)))

        # 上下横棱
        line(1, 0, 15, groove)
        line(2, 0, 15, hi)
        line(13, 0, 15, mix(hi, pale, 0.35))
        line(14, 0, 15, groove)
        # 眉棱
        line(4, 2, 13, hi)
        line(5, 2, 13, groove)
        # 双眼
        for ex in (3, 10):
            for yy in (7, 8):
                for xx in range(ex, ex + 3):
                    put(px, xx, yy, shade(mix(hi, pale, 0.4), rnd.randint(-3, 3)))
            put(px, ex + 1, 8, pupil)
        # 鼻梁中脊
        for yy in range(6, 11):
            put(px, 7, yy, hi)
            put(px, 8, yy, mix(hi, base, 0.35))
        put(px, 7, 11, groove)
        put(px, 8, 11, groove)
        # 两侧颊棱
        for yy in range(7, 10):
            put(px, 0, yy, groove)
            put(px, 15, yy, groove)
            put(px, 1, yy, mix(hi, base, 0.25))
            put(px, 14, yy, mix(hi, base, 0.25))
        # 口部横棱
        line(11, 4, 11, mix(hi, base, 0.30))
        line(12, 4, 11, groove)
    return fn


# ---------------------------------------------------------------- 漆器
def _lacquer_black_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 7 + 61, 3.5)
        k = (26, 22, 22)
        kd = (13, 11, 11)
        k2 = (48, 40, 38)
        warm = (44, 32, 26)
        for y in range(16):
            for x in range(16):
                v = n_lo[y][x]
                c = mix(kd, k, 0.30 + 0.70 * v)
                r = rnd.random()
                if r < 0.10:
                    c = mix(c, k2, 0.65)
                elif r < 0.15:
                    c = mix(c, warm, 0.55)
                put(px, x, y, shade(c, rnd.randint(-3, 3)))
    return fn


def _lacquer_red_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 7 + 71, 3.5)
        n_hi = noise_field(seed * 7 + 72, 1.8)
        base = (172, 46, 32)
        hi = (214, 82, 52)
        dark = (118, 28, 22)
        deep = (88, 20, 18)
        orange = (226, 108, 62)
        for y in range(16):
            for x in range(16):
                v = 0.55 * n_lo[y][x] + 0.45 * n_hi[y][x]
                c = mix(dark, base, max(0.0, min(1.0, 0.25 + v * 1.25)))
                r = rnd.random()
                if y in (2, 9) and r < 0.55:
                    c = mix(c, hi, 0.55)
                elif r < 0.07:
                    c = mix(c, orange, 0.60)
                elif r < 0.15:
                    c = mix(c, deep, 0.60)
                if y == 15:
                    c = mix(c, deep, 0.45)
                put(px, x, y, shade(c, rnd.randint(-6, 6)))
    return fn


def _lacquer_rim_fn(seed):
    """盘沿外壁/顶面：上半朱漆、下半黑漆带，黑带里一排朱红简化云雷卷纹。"""

    def fn(px, rnd):
        red = (170, 46, 32)
        red_hi = (212, 80, 50)
        red_d = (118, 28, 22)
        k = (24, 20, 20)
        k2 = (40, 32, 32)
        kd = (12, 10, 12)
        for y in range(16):
            for x in range(16):
                if y <= 5:
                    c = red
                    if y == 1:
                        c = mix(red, red_hi, 0.55)
                    elif y == 5:
                        c = mix(red, red_d, 0.50)
                    c = shade(c, rnd.randint(-8, 8))
                else:
                    c = mix(kd, k, 0.35 + 0.5 * rnd.random())
                    if rnd.random() < 0.10:
                        c = mix(c, k2, 0.60)
                    c = shade(c, rnd.randint(-4, 4))
                put(px, x, y, c)
        tile = ["CCCC", "C..C", "C.CC", "C..C", "CCCC"]
        for x0 in (0, 5, 10):
            for dy, row in enumerate(tile):
                for dx, ch in enumerate(row):
                    if ch == "C":
                        yy = 9 + dy
                        xx = x0 + dx
                        col = mix(red, red_hi, 0.35 if (dx + dy) % 2 == 0 else 0.0)
                        put(px, xx, yy, shade(col, rnd.randint(-6, 6)))
    return fn


def _lacquer_floor_fn(seed):
    """盘内底：黑漆地 + 朱红方框 + 四角卷云钩 + 中心小方花 + 四边红点。"""

    def fn(px, rnd):
        n1 = noise_field(seed * 7 + 81, 4.0)
        k = (26, 22, 22)
        k2 = (44, 36, 34)
        kd = (12, 10, 10)
        red = (166, 44, 30)
        red_hi = (204, 66, 42)
        red_mid = (174, 48, 32)
        red_d = (116, 28, 22)
        for y in range(16):
            for x in range(16):
                v = n1[y][x]
                c = mix(kd, k, 0.30 + 0.70 * v)
                if rnd.random() < 0.10:
                    c = mix(c, k2, 0.65)
                c = shade(c, rnd.randint(-4, 4))
                in_ring = 2 <= x <= 13 and 2 <= y <= 13 and (x in (2, 3, 12, 13) or y in (2, 3, 12, 13))
                if in_ring:
                    outer = x in (2, 13) or y in (2, 13)
                    if outer:
                        c = mix(red_d, red, 0.55)
                    elif x == 3 or y == 3:
                        c = mix(red, red_hi, 0.35)
                    else:
                        c = red
                    c = shade(c, rnd.randint(-6, 6))
                put(px, x, y, c)

        def dot(x, y, col):
            put(px, x, y, shade(col, rnd.randint(-5, 5)))

        curl = [(0, 0), (1, 0), (2, 0), (0, 1), (1, 1), (0, 2), (1, 2), (2, 2)]
        ox, oy = 4, 4
        for dx, dy in curl:
            col = red_hi if (dx, dy) == (1, 1) else red_mid
            for mx, my in ((ox + dx, oy + dy), (15 - (ox + dx), oy + dy),
                           (ox + dx, 15 - (oy + dy)), (15 - (ox + dx), 15 - (oy + dy))):
                dot(mx, my, col)
        for (x, y), col in zip([(7, 7), (8, 7), (7, 8), (8, 8)], [red_hi, red_mid, red_mid, red_d]):
            dot(x, y, col)
        for x, y in [(7, 5), (8, 5), (7, 10), (8, 10), (5, 7), (5, 8), (10, 7), (10, 8)]:
            dot(x, y, red_mid)
    return fn


# ---------------------------------------------------------------- 朱砂
def _cinnabar_fn(seed):
    def fn(px, rnd):
        n_lo = noise_field(seed * 3 + 91, 3.2)
        n_hi = noise_field(seed * 3 + 92, 1.5)
        base = (150, 34, 28)
        bright = (200, 62, 40)
        orange = (222, 94, 50)
        dark = (94, 22, 20)
        deep = (62, 14, 14)
        for y in range(16):
            for x in range(16):
                v = 0.5 * n_lo[y][x] + 0.5 * n_hi[y][x] + rnd.uniform(-0.16, 0.16)
                c = mix(dark, base, max(0.0, min(1.0, 0.15 + v * 1.5)))
                r = rnd.random()
                if r < 0.11:
                    c = mix(c, bright, 0.85)
                elif r < 0.16:
                    c = mix(c, orange, 0.75)
                elif r < 0.27:
                    c = mix(c, deep, 0.70)
                elif r < 0.35:
                    c = mix(c, bright, 0.55)
                put(px, x, y, shade(c, rnd.randint(-6, 6)))
    return fn


def gen_textures():
    save_tex("bronze_jue",
             _bronze_fn(1, base=(126, 104, 64), patina=(72, 132, 108), patina_dark=(42, 88, 84),
                        shine=(188, 172, 118), dark=(62, 50, 38), verd=0.52, bands=(5, 11)), 101)
    save_tex("bronze_jue_inner",
             _bronze_inner_fn(2, base=(36, 44, 38), green=(50, 78, 64), brown=(60, 48, 36),
                              glint=(96, 120, 100)), 102)

    save_tex("bronze_ding",
             _bronze_fn(3, base=(116, 78, 50), patina=(74, 118, 96), patina_dark=(46, 82, 74),
                        shine=(160, 128, 82), dark=(62, 42, 30), verd=0.46, bands=(4, 10)), 103)
    save_tex("bronze_ding_inner",
             _bronze_inner_fn(4, base=(36, 34, 30), green=(52, 74, 60), brown=(66, 48, 34),
                              glint=(104, 112, 90)), 104)

    save_tex("white_pottery_dou", _white_pottery_fn(5), 105)
    save_tex("white_pottery_dou_inner", _white_inner_fn(6), 106)

    save_tex("crucible", _crucible_clay_fn(7), 107)
    save_tex("crucible_inner", _crucible_inner_fn(8), 108)
    save_tex("crucible_slag", _crucible_slag_fn(9), 109)

    save_tex("pottery_mold", _pottery_mold_clay_fn(10), 110)
    save_tex("pottery_mold_cavity", _pottery_mold_cavity_fn(), 111)

    save_tex("bronze_slag_pile", _bronze_slag_fn(11), 112)
    save_tex("turquoise_raw_pile", _turquoise_raw_fn(12), 113)
    save_tex("turquoise_blank_pile", _turquoise_blank_fn(13), 114)

    save_tex("jade_cong", _jade_fn(14), 115)
    save_tex("jade_cong_hole", _jade_hole_fn(15), 116)
    save_tex("jade_cong_ridge", _jade_ridge_fn(16), 117)

    save_tex("lacquer_tray_black", _lacquer_black_fn(17), 118)
    save_tex("lacquer_tray_red", _lacquer_red_fn(18), 119)
    save_tex("lacquer_tray_rim", _lacquer_rim_fn(19), 120)
    save_tex("lacquer_tray_floor", _lacquer_floor_fn(20), 121)

    save_tex("cinnabar_layer", _cinnabar_fn(21), 122)


# ============================================================================
# 模型工具
# ============================================================================
def r2(v):
    return round(float(v) + 0.0, 3)


def box(frm, to, tex, faces=None, name=None, uv_full=False, uv_map=None):
    """元素盒：默认六面同一贴图 `tex`；faces 可逐面覆盖贴图键；uv_full 给未指定 uv 的面铺满 [0,0,16,16]。"""
    out = {"from": [r2(v) for v in frm], "to": [r2(v) for v in to]}
    faces_json = {}
    for d in FACE_ORDER:
        t = tex if faces is None else faces.get(d, tex)
        entry = {"texture": t}
        uv = None
        if uv_map and d in uv_map:
            uv = uv_map[d]
        elif uv_full:
            uv = [0.0, 0.0, 16.0, 16.0]
        if uv is not None:
            entry["uv"] = [r2(v) for v in uv]
        faces_json[d] = entry
    out["faces"] = faces_json
    if name:
        out["name"] = name
    return out


def rot_y(el, angle, center_xz):
    el["rotation"] = {"origin": [r2(center_xz[0]), 0.0, r2(center_xz[1])], "axis": "y", "angle": angle}
    return el


def _display(factor=1.0):
    s = lambda v: round(v * factor, 4)
    return {
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [s(0.375)] * 3},
        "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [s(0.375)] * 3},
        "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [s(0.4)] * 3},
        "firstperson_lefthand": {"rotation": [0, -135, 0], "scale": [s(0.4)] * 3},
        "ground": {"translation": [0, 3, 0], "scale": [s(0.25)] * 3},
        "gui": {"rotation": [30, -135, 0], "scale": [s(0.625)] * 3},
        "fixed": {"rotation": [0, 180, 0], "scale": [s(0.5)] * 3},
    }


def write_json(path, obj, indent=2):
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, ensure_ascii=False, indent=indent)
        f.write("\n")


EMITTED = {}


def emit(block_id, tex, elements, display_factor=1.0):
    """写 block 模型 / blockstate / item 模型 / 掉落表。tex: {键: 贴图文件名(不含命名空间)}，必须含 particle。"""
    textures = {}
    for k, v in tex.items():
        textures[k] = f"{MOD}:block/{v}"
    model = {"textures": textures, "elements": elements, "display": _display(display_factor)}
    write_json(ASSETS / "models/block" / f"{block_id}.json", model)
    write_json(ASSETS / "blockstates" / f"{block_id}.json",
               {"variants": {"": {"model": f"{MOD}:block/{block_id}"}}})
    write_json(ASSETS / "models/item" / f"{block_id}.json",
               {"parent": f"{MOD}:block/{block_id}"})
    loot = {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1,
            "entries": [{"type": "minecraft:item", "name": f"{MOD}:{block_id}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}],
        }],
    }
    write_json(DATA / "loot_tables/blocks" / f"{block_id}.json", loot)
    EMITTED[block_id] = {"elements": len(elements), "textures": textures}


# ============================================================================
# 1. bronze_jue 乳钉纹青铜爵
# ============================================================================
def model_bronze_jue():
    tex = {"particle": "bronze_jue", "bronze": "bronze_jue", "inner": "bronze_jue_inner"}
    E = []

    def add(el, name):
        el["name"] = name
        E.append(el)

    # ---- 三只细长外撇足（前左 A / 前右 B / 后 C），每足三节，向下渐细并外移
    add(box([4.35, 0.0, 4.7], [5.45, 1.4, 5.8], "#bronze"), "leg_a_foot")
    add(box([4.6, 1.4, 5.05], [6.0, 2.7, 6.45], "#bronze"), "leg_a_mid")
    add(box([4.9, 2.7, 5.3], [6.6, 4.0, 7.0], "#bronze"), "leg_a_upper")
    add(box([10.55, 0.0, 4.7], [11.65, 1.4, 5.8], "#bronze"), "leg_b_foot")
    add(box([10.0, 1.4, 5.05], [11.4, 2.7, 6.45], "#bronze"), "leg_b_mid")
    add(box([9.4, 2.7, 5.3], [11.1, 4.0, 7.0], "#bronze"), "leg_b_upper")
    add(box([7.45, 0.0, 10.65], [8.55, 1.4, 11.75], "#bronze"), "leg_c_foot")
    add(box([7.28, 1.4, 9.98], [8.72, 2.7, 11.42], "#bronze"), "leg_c_mid")
    add(box([7.1, 2.7, 9.2], [8.9, 4.0, 11.0], "#bronze"), "leg_c_upper")

    # ---- 器腹：下收、鼓腹、束腰、口沿外侈
    add(box([5.5, 4.0, 5.9], [10.5, 5.5, 10.9], "#bronze"), "belly_low")
    add(box([4.9, 5.5, 5.1], [11.1, 7.1, 11.5], "#bronze"), "belly_mid")
    add(box([5.4, 7.1, 5.7], [10.6, 7.9, 11.0], "#bronze"), "waist")
    add(box([4.9, 7.9, 4.9], [11.1, 8.9, 11.9], "#bronze"), "rim_band")

    # ---- 口沿四周 + 内腔暗面
    add(box([4.9, 8.9, 4.9], [5.7, 9.8, 11.9], "#bronze"), "rim_w")
    add(box([10.3, 8.9, 4.9], [11.1, 9.8, 11.9], "#bronze"), "rim_e")
    add(box([5.7, 8.9, 4.9], [10.3, 9.8, 5.7], "#bronze"), "rim_n")
    add(box([5.7, 8.9, 11.1], [10.3, 9.8, 11.9], "#bronze"), "rim_s")
    add(box([5.7, 8.95, 5.7], [10.3, 9.15, 11.1], "#inner"), "mouth")

    # ---- 流（前，北）与尾（后，南）：自口沿向外挑出、渐尖
    add(box([6.2, 8.6, 3.6], [9.8, 9.5, 4.9], "#bronze"), "spout_base")
    add(box([6.9, 9.0, 2.9], [9.1, 9.9, 3.6], "#bronze"), "spout_tip")
    add(box([6.5, 8.6, 11.9], [9.5, 9.4, 12.6], "#bronze"), "tail_base")
    add(box([7.2, 9.0, 12.6], [8.8, 9.8, 13.1], "#bronze"), "tail_tip")

    # ---- 口沿上一对菌状柱
    add(box([5.05, 9.8, 5.0], [5.55, 10.5, 5.5], "#bronze"), "post_w_stem")
    add(box([4.8, 10.5, 4.75], [5.8, 11.0, 5.75], "#bronze"), "post_w_cap")
    add(box([10.45, 9.8, 5.0], [10.95, 10.5, 5.5], "#bronze"), "post_e_stem")
    add(box([10.2, 10.5, 4.75], [11.2, 11.0, 5.75], "#bronze"), "post_e_cap")

    # ---- 腰侧鋬（东侧环形把手）
    add(box([11.1, 7.9, 7.2], [12.4, 8.5, 8.6], "#bronze"), "handle_top")
    add(box([11.95, 5.9, 7.2], [12.4, 7.9, 8.6], "#bronze"), "handle_outer")
    add(box([10.7, 5.9, 7.2], [11.95, 6.4, 8.6], "#bronze"), "handle_lower")

    emit("bronze_jue", tex, E, display_factor=1.0)


# ============================================================================
# 2. bronze_ding 青铜圆鼎
# ============================================================================
def model_bronze_ding():
    tex = {"particle": "bronze_ding", "bronze": "bronze_ding", "inner": "bronze_ding_inner"}
    E = []

    def add(el, name):
        el["name"] = name
        E.append(el)

    # ---- 三只柱足（西北 / 东北 / 正南），每足三节
    add(box([3.95, 0.0, 5.05], [5.15, 1.2, 6.25], "#bronze"), "leg_nw_foot")
    add(box([4.2, 1.2, 5.3], [5.7, 2.5, 6.8], "#bronze"), "leg_nw_mid")
    add(box([4.5, 2.5, 5.6], [6.3, 3.8, 7.4], "#bronze"), "leg_nw_upper")
    add(box([10.85, 0.0, 5.05], [12.05, 1.2, 6.25], "#bronze"), "leg_ne_foot")
    add(box([10.3, 1.2, 5.3], [11.8, 2.5, 6.8], "#bronze"), "leg_ne_mid")
    add(box([9.7, 2.5, 5.6], [11.5, 3.8, 7.4], "#bronze"), "leg_ne_upper")
    add(box([7.4, 0.0, 10.05], [8.6, 1.2, 11.25], "#bronze"), "leg_s_foot")
    add(box([7.25, 1.2, 9.6], [8.75, 2.5, 11.1], "#bronze"), "leg_s_mid")
    add(box([7.1, 2.5, 9.1], [8.9, 3.8, 10.9], "#bronze"), "leg_s_upper")

    # ---- 鼓腹：下收 -> 鼓出 -> 最宽 -> 收肩 -> 颈
    add(box([5.2, 3.8, 5.2], [10.8, 5.3, 10.8], "#bronze"), "belly_low")
    add(box([4.2, 5.3, 4.2], [11.8, 7.2, 11.8], "#bronze"), "belly_mid")
    add(box([3.7, 7.2, 3.7], [12.3, 8.6, 12.3], "#bronze"), "belly_high")
    add(box([4.4, 8.6, 4.4], [11.6, 9.5, 11.6], "#bronze"), "shoulder")
    add(box([5.2, 9.5, 5.2], [10.8, 10.0, 10.8], "#bronze"), "neck")

    # ---- 口沿与内底
    add(box([4.9, 10.0, 4.9], [5.8, 11.0, 11.1], "#bronze"), "rim_w")
    add(box([10.2, 10.0, 4.9], [11.1, 11.0, 11.1], "#bronze"), "rim_e")
    add(box([5.8, 10.0, 4.9], [10.2, 11.0, 5.8], "#bronze"), "rim_n")
    add(box([5.8, 10.0, 10.2], [10.2, 11.0, 11.1], "#bronze"), "rim_s")
    add(box([5.8, 10.05, 5.8], [10.2, 10.3, 10.2], "#inner"), "mouth")

    # ---- 口沿上一对立耳（西、东各一，环孔朝南北）
    for side, x0, x1 in (("w", 5.05, 5.6), ("e", 10.4, 10.95)):
        add(box([x0, 11.0, 6.9], [x1, 11.9, 7.5], "#bronze"), f"ear_{side}_n")
        add(box([x0, 11.0, 8.5], [x1, 11.9, 9.1], "#bronze"), f"ear_{side}_s")
        add(box([x0, 11.9, 6.9], [x1, 12.3, 9.1], "#bronze"), f"ear_{side}_top")

    emit("bronze_ding", tex, E, display_factor=1.05)


# ============================================================================
# 3. white_pottery_dou 白陶豆
# ============================================================================
def model_white_pottery_dou():
    tex = {"particle": "white_pottery_dou", "white": "white_pottery_dou", "inner": "white_pottery_dou_inner"}
    E = []

    def add(el, name):
        el["name"] = name
        E.append(el)

    add(box([3.6, 0.0, 3.6], [12.4, 1.1, 12.4], "#white"), "foot_ring")
    add(box([4.3, 1.1, 4.3], [11.7, 2.3, 11.7], "#white"), "foot_low")
    add(box([5.2, 2.3, 5.2], [10.8, 3.5, 10.8], "#white"), "foot_mid")
    add(box([6.1, 3.5, 6.1], [9.9, 5.0, 9.9], "#white"), "foot_neck")
    add(box([6.8, 5.0, 6.8], [9.2, 7.0, 9.2], "#white"), "stem")
    add(box([6.45, 5.8, 6.45], [9.55, 6.4, 9.55], "#white"), "stem_ring")
    add(box([6.0, 7.0, 6.0], [10.0, 7.6, 10.0], "#white"), "bowl_base")
    add(box([4.2, 7.6, 4.2], [11.8, 8.7, 11.8], "#white"), "bowl_low")
    add(box([2.9, 8.7, 2.9], [13.1, 10.0, 13.1], "#white"), "bowl_up")
    add(box([2.6, 10.0, 2.6], [13.4, 11.0, 3.9], "#white"), "rim_n")
    add(box([2.6, 10.0, 12.1], [13.4, 11.0, 13.4], "#white"), "rim_s")
    add(box([2.6, 10.0, 3.9], [3.9, 11.0, 12.1], "#white"), "rim_w")
    add(box([12.1, 10.0, 3.9], [13.4, 11.0, 12.1], "#white"), "rim_e")
    add(box([3.9, 10.02, 3.9], [12.1, 10.2, 12.1], "#inner"), "mouth")

    emit("white_pottery_dou", tex, E, display_factor=1.2)


# ============================================================================
# 4. crucible 陶坩埚
# ============================================================================
def model_crucible():
    tex = {"particle": "crucible", "clay": "crucible", "inner": "crucible_inner", "slag": "crucible_slag"}
    E = []

    def add(el, name):
        el["name"] = name
        E.append(el)

    add(box([3.9, 0.0, 3.9], [12.1, 1.0, 12.1], "#clay"), "base")
    # 直筒厚壁：每面墙外壁用陶土贴图，朝向内腔的一面用烟熏/铜渣内壁贴图
    add(box([3.6, 1.0, 3.6], [12.4, 7.6, 5.0], "#clay", faces={"south": "#inner"}), "wall_n")
    add(box([3.6, 1.0, 11.0], [12.4, 7.6, 12.4], "#clay", faces={"north": "#inner"}), "wall_s")
    add(box([3.6, 1.0, 5.0], [5.0, 7.6, 11.0], "#clay", faces={"east": "#inner"}), "wall_w")
    add(box([11.0, 1.0, 5.0], [12.4, 7.6, 11.0], "#clay", faces={"west": "#inner"}), "wall_e")
    add(box([5.0, 1.02, 5.0], [11.0, 1.35, 11.0], "#inner", faces={"up": "#slag"}), "inner_floor")
    # 大敞口：外侈的厚沿
    add(box([3.0, 7.6, 3.0], [13.0, 9.0, 4.6], "#clay", faces={"south": "#inner"}), "rim_n")
    add(box([3.0, 7.6, 11.4], [13.0, 9.0, 13.0], "#clay", faces={"north": "#inner"}), "rim_s")
    add(box([3.0, 7.6, 4.6], [4.6, 9.0, 11.4], "#clay", faces={"east": "#inner"}), "rim_w")
    add(box([11.4, 7.6, 4.6], [13.0, 9.0, 11.4], "#clay", faces={"west": "#inner"}), "rim_e")

    emit("crucible", tex, E, display_factor=1.1)


# ============================================================================
# 5. pottery_mold 陶范（成对合范平放）
# ============================================================================
def model_pottery_mold():
    tex = {"particle": "pottery_mold", "clay": "pottery_mold", "cavity": "pottery_mold_cavity"}
    E = []

    def add(el, name):
        el["name"] = name
        E.append(el)

    RIM = 0.65
    for tag, x0 in (("w", 1.4), ("e", 8.6)):
        x1 = x0 + 6.0
        add(box([x0, 0.0, 2.0], [x1, 1.5, 14.0], "#clay",
                faces={"up": "#cavity"}, uv_map={"up": [0.0, 0.0, 16.0, 16.0]}), f"mold_{tag}_base")
        add(box([x0, 1.5, 2.0], [x1, 2.0, 2.0 + RIM], "#clay"), f"mold_{tag}_rim_n")
        add(box([x0, 1.5, 14.0 - RIM], [x1, 2.0, 14.0], "#clay"), f"mold_{tag}_rim_s")
        add(box([x0, 1.5, 2.0 + RIM], [x0 + RIM, 2.0, 14.0 - RIM], "#clay"), f"mold_{tag}_rim_w")
        add(box([x1 - RIM, 1.5, 2.0 + RIM], [x1, 2.0, 14.0 - RIM], "#clay"), f"mold_{tag}_rim_e")

    emit("pottery_mold", tex, E, display_factor=1.35)


# ============================================================================
# 散点堆工具
# ============================================================================
def scatter_chunks(specs, box_fn):
    """specs: [(x0, z0, x1, z1, h, angle), ...]；绕自身底面中心在 Y 轴旋转。"""
    out = []
    for i, (x0, z0, x1, z1, h, angle) in enumerate(specs):
        el = box_fn(x0, z0, x1, z1, 0.0, h)
        if angle:
            rot_y(el, angle, ((x0 + x1) / 2.0, (z0 + z1) / 2.0))
        out.append(el)
    return out


# ============================================================================
# 6. bronze_slag_pile 铜渣堆
# ============================================================================
def model_bronze_slag_pile():
    tex = {"particle": "bronze_slag_pile", "slag": "bronze_slag_pile"}
    E = []

    def chunk(x0, z0, x1, z1, y0, y1):
        return box([x0, y0, z0], [x1, y1, z1], "#slag")

    # (x0, z0, x1, z1, h, angle)  —— 平面投影两两不重叠
    specs = [
        (0.8, 1.2, 3.6, 4.0, 2.4, 22.5),
        (4.4, 0.6, 7.0, 3.0, 2.7, 0),
        (7.8, 1.0, 10.2, 3.6, 2.2, -22.5),
        (11.0, 0.8, 14.8, 3.8, 2.8, 45),
        (0.4, 4.8, 2.6, 7.4, 1.8, -22.5),
        (3.8, 3.9, 6.6, 6.6, 2.9, 0),
        (7.2, 4.2, 9.4, 7.0, 3.0, 22.5),
        (10.2, 4.6, 12.6, 6.8, 2.1, -45),
        (13.4, 4.6, 15.6, 7.6, 2.0, 22.5),
        (0.8, 8.2, 3.4, 10.8, 2.6, 0),
        (4.0, 7.6, 6.8, 10.4, 2.0, 45),
        (7.6, 7.6, 10.6, 10.0, 2.7, 0),
        (11.2, 7.6, 13.6, 9.8, 1.8, 22.5),
        (14.0, 8.0, 15.8, 10.4, 1.4, 0),
        (1.0, 11.4, 3.8, 14.6, 2.2, 45),
        (4.6, 11.0, 7.2, 13.6, 1.6, -22.5),
        (8.0, 10.6, 10.8, 14.2, 2.4, 0),
        (11.6, 10.6, 14.4, 14.4, 2.0, -22.5),
    ]
    E.extend(scatter_chunks(specs, chunk))
    # 缝隙里的小渣粒
    chips = [
        (7.0, 0.1, 7.8, 0.9, 0.8, 0),
        (12.6, 6.8, 13.4, 7.6, 1.0, 0),
        (5.0, 10.45, 6.4, 11.0, 0.8, 0),
        (3.4, 8.2, 4.0, 9.6, 0.9, 0),
        (0.0, 7.5, 0.4, 8.0, 0.7, 0),
        (12.8, 14.4, 14.6, 15.0, 0.8, 0),
        (15.4, 0.2, 16.0, 1.0, 0.9, 0),
        (2.6, 4.8, 3.2, 5.9, 0.9, 0),
    ]
    E.extend(scatter_chunks(chips, chunk))
    # 大块渣顶上的次生瘤状凸起（略高于母块顶面，不与母块共面）
    caps = [
        (4.9, 1.1, 6.3, 2.4, 2.7, 2.95),
        (4.2, 4.3, 5.9, 6.0, 2.9, 3.0),
        (1.2, 8.7, 2.8, 10.2, 2.6, 2.9),
        (8.1, 8.0, 9.8, 9.5, 2.7, 2.95),
        (8.6, 11.4, 10.2, 13.2, 2.4, 2.7),
    ]
    for x0, z0, x1, z1, y0, y1 in caps:
        E.append(chunk(x0, z0, x1, z1, y0, y1))

    emit("bronze_slag_pile", tex, E, display_factor=1.45)


# ============================================================================
# 7. turquoise_raw_pile 绿松石料堆
# ============================================================================
def model_turquoise_raw_pile():
    tex = {"particle": "turquoise_raw_pile", "raw": "turquoise_raw_pile"}
    E = []

    def chunk(x0, z0, x1, z1, y0, y1):
        return box([x0, y0, z0], [x1, y1, z1], "#raw")

    specs = [
        (1.0, 1.0, 3.2, 3.4, 2.2, 22.5),
        (4.0, 0.6, 6.8, 2.8, 2.8, -22.5),
        (7.6, 0.8, 9.4, 3.2, 1.9, 0),
        (10.2, 0.6, 13.8, 3.4, 2.6, 45),
        (0.4, 4.2, 2.8, 6.8, 1.6, -22.5),
        (3.6, 3.4, 6.2, 6.4, 3.0, 0),
        (7.2, 3.8, 9.8, 6.2, 2.4, 22.5),
        (10.6, 4.0, 14.4, 6.6, 2.9, 0),
        (0.8, 7.6, 3.0, 9.8, 2.5, 22.5),
        (3.8, 7.0, 6.6, 9.4, 1.8, -45),
        (7.4, 6.8, 10.0, 9.6, 2.7, 0),
        (10.8, 7.2, 13.0, 9.4, 2.0, 22.5),
        (13.8, 7.0, 15.6, 9.8, 1.5, -22.5),
        (1.2, 10.4, 4.2, 13.6, 2.3, 0),
        (5.0, 10.0, 7.4, 12.8, 1.7, 22.5),
        (8.2, 10.2, 11.2, 13.4, 2.9, -22.5),
        (11.8, 10.0, 14.0, 12.6, 2.1, 0),
        (12.4, 13.2, 14.8, 15.0, 1.3, 0),
        (1.4, 14.0, 4.4, 15.6, 1.4, 0),
        (6.8, 0.1, 7.6, 0.9, 0.8, 0),
        (9.4, 3.2, 10.2, 3.8, 0.9, 0),
        (14.4, 3.5, 15.6, 3.95, 1.1, 0),
        (0.0, 7.8, 0.4, 8.6, 0.7, 0),
        (7.4, 10.0, 8.2, 11.4, 1.0, 0),
    ]
    E.extend(scatter_chunks(specs, chunk))
    caps = [
        (7.9, 1.2, 9.1,2.4, 1.9, 2.25),
        (7.8, 7.1, 9.6, 8.6, 2.7, 2.95),
        (1.7, 10.9, 3.6, 12.7, 2.3, 2.55),
        (12.2, 10.5, 13.6, 11.9, 2.1, 2.3),
    ]
    for x0, z0, x1, z1, y0, y1 in caps:
        E.append(chunk(x0, z0, x1, z1, y0, y1))

    emit("turquoise_raw_pile", tex, E, display_factor=1.45)


# ============================================================================
# 8. turquoise_blank_pile 绿松石嵌片堆
# ============================================================================
def model_turquoise_blank_pile():
    tex = {"particle": "turquoise_blank_pile", "tile": "turquoise_blank_pile"}
    E = []

    def cell_center(i, j):
        return 2.45 + i * 3.7, 2.55 + j * 3.7

    # (kind, half_x, half_z, y0, y1)：kind = tile(方片) / tube(小管粒) / rod_x / rod_z
    layout = {
        (0, 0): [("tile", 0.95, 0.95, 0.0, 0.75)],
        (1, 0): [("tube", 0.45, 0.45, 0.0, 1.80)],
        (2, 0): [("tile", 0.95, 0.95, 0.0, 0.80), ("tile", 0.62, 0.62, 0.80, 1.50)],
        (3, 0): [("rod_x", 1.05, 0.45, 0.0, 0.80)],
        (0, 1): [("rod_z", 0.45, 1.05, 0.0, 0.80)],
        (1, 1): [("tile", 0.95, 0.95, 0.0, 0.70), ("tile", 0.68, 0.68, 0.70, 1.40),
                 ("tube", 0.40, 0.40, 1.40, 2.00)],
        (2, 1): [],
        (3, 1): [("tile", 0.88, 0.88, 0.0, 0.85)],
        (0, 2): [("tile", 0.95, 0.95, 0.0, 0.75), ("tile", 0.60, 0.60, 0.75, 1.45)],
        (1, 2): [("tube", 0.45, 0.45, 0.0, 1.65)],
        (2, 2): [("rod_x", 1.00, 0.42, 0.0, 0.78)],
        (3, 2): [("tile", 0.72, 0.72, 0.0, 0.70)],
        (0, 3): [("tile", 0.92, 0.92, 0.0, 0.80)],
        (1, 3): [],
        (2, 3): [("tile", 0.95, 0.95, 0.0, 0.70), ("tile", 0.66, 0.66, 0.70, 1.42)],
        (3, 3): [("tube", 0.45, 0.45, 0.0, 1.90)],
    }
    for (i, j), pieces in layout.items():
        cx, cz = cell_center(i, j)
        for k, (kind, hx, hz, y0, y1) in enumerate(pieces):
            el = box([cx - hx, y0, cz - hz], [cx + hx, y1, cz + hz], "#tile", uv_full=True,
                     name=f"inlay_{i}_{j}_{k}_{kind}")
            E.append(el)

    emit("turquoise_blank_pile", tex, E, display_factor=1.45)


# ============================================================================
# 9. jade_cong 玉琮
# ============================================================================
def model_jade_cong():
    tex = {"particle": "jade_cong", "jade": "jade_cong", "hole": "jade_cong_hole", "ridge": "jade_cong_ridge"}
    E = []

    def add(el, name):
        el["name"] = name
        E.append(el)

    # ---- 中段方柱（外方 5..11，内孔 6.6..9.4）
    add(box([5.0, 1.0, 5.0], [11.0, 7.0, 6.6], "#jade", faces={"south": "#hole"}), "body_n")
    add(box([5.0, 1.0, 9.4], [11.0, 7.0, 11.0], "#jade", faces={"north": "#hole"}), "body_s")
    add(box([5.0, 1.0, 6.6], [6.6, 7.0, 9.4], "#jade", faces={"east": "#hole"}), "body_w")
    add(box([9.4, 1.0, 6.6], [11.0, 7.0, 9.4], "#jade", faces={"west": "#hole"}), "body_e")

    # ---- 上下射（方圆盘口，外方 4.5..11.5，孔径同内孔）
    add(box([4.5, 0.0, 4.5], [11.5, 1.0, 6.6], "#jade", faces={"south": "#hole"}), "collar_bottom_n")
    add(box([4.5, 0.0, 9.4], [11.5, 1.0, 11.5], "#jade", faces={"north": "#hole"}), "collar_bottom_s")
    add(box([4.5, 0.0, 6.6], [6.6, 1.0, 9.4], "#jade", faces={"east": "#hole"}), "collar_bottom_w")
    add(box([9.4, 0.0, 6.6], [11.5, 1.0, 9.4], "#jade", faces={"west": "#hole"}), "collar_bottom_e")
    add(box([4.5, 7.0, 4.5], [11.5, 8.0, 6.6], "#jade", faces={"south": "#hole"}), "collar_top_n")
    add(box([4.5, 7.0, 9.4], [11.5, 8.0, 11.5], "#jade", faces={"north": "#hole"}), "collar_top_s")
    add(box([4.5, 7.0, 6.6], [6.6, 8.0, 9.4], "#jade", faces={"east": "#hole"}), "collar_top_w")
    add(box([9.4, 7.0, 6.6], [11.5, 8.0, 9.4], "#jade", faces={"west": "#hole"}), "collar_top_e")

    # ---- 四角填角：把方孔收成近圆的八角孔（上下贯通）
    add(box([6.6, 0.0, 6.6], [7.3, 8.0, 7.3], "#hole"), "hole_corner_nw")
    add(box([8.7, 0.0, 6.6], [9.4, 8.0, 7.3], "#hole"), "hole_corner_ne")
    add(box([6.6, 0.0, 8.7], [7.3, 8.0, 9.4], "#hole"), "hole_corner_sw")
    add(box([8.7, 0.0, 8.7], [9.4, 8.0, 9.4], "#hole"), "hole_corner_se")

    # ---- 四角浮雕（三道：上下横棱夹中央兽面），略凸出方柱外壁
    corners = {
        "nw": (4.75, 4.75, 6.1, 6.1),
        "ne": (9.9, 4.75, 11.25, 6.1),
        "sw": (4.75, 9.9, 6.1, 11.25),
        "se": (9.9, 9.9, 11.25, 11.25),
    }
    bands = [(1.7, 2.35), (3.65, 4.35), (5.65, 6.3)]
    for bi, (y0, y1) in enumerate(bands):
        for cname, (x0, z0, x1, z1) in corners.items():
            add(box([x0, y0, z0], [x1, y1, z1], "#ridge", uv_full=True), f"corner_{cname}_band{bi}")

    emit("jade_cong", tex, E, display_factor=1.15)


# ============================================================================
# 10. lacquer_tray 朱漆木盘
# ============================================================================
def model_lacquer_tray():
    tex = {"particle": "lacquer_tray_rim", "black": "lacquer_tray_black", "red": "lacquer_tray_red",
           "rim": "lacquer_tray_rim", "floor": "lacquer_tray_floor"}
    E = []

    def add(el, name):
        el["name"] = name
        E.append(el)

    add(box([2.3, 0.0, 2.3], [13.7, 0.8, 13.7], "#black"), "base")
    add(box([2.0, 0.8, 2.0], [14.0, 1.4, 14.0], "#black",
            faces={"up": "#floor"}, uv_map={"up": [0.0, 0.0, 16.0, 16.0]}), "floor")
    rim_full = {"up": "#rim"}
    add(box([2.0, 1.4, 2.0], [14.0, 3.0, 2.9], "#red",
            faces={"north": "#rim", "up": "#rim"}, uv_map={"north": [0.0, 0.0, 16.0, 16.0], "up": [0.0, 0.0, 16.0, 16.0]}),
        "rim_n")
    add(box([2.0, 1.4, 13.1], [14.0, 3.0, 14.0], "#red",
            faces={"south": "#rim", "up": "#rim"}, uv_map={"south": [0.0, 0.0, 16.0, 16.0], "up": [0.0, 0.0, 16.0, 16.0]}),
        "rim_s")
    add(box([2.0, 1.4, 2.9], [2.9, 3.0, 13.1], "#red",
            faces={"west": "#rim", "up": "#rim"}, uv_map={"west": [0.0, 0.0, 16.0, 16.0], "up": [0.0, 0.0, 16.0, 16.0]}),
        "rim_w")
    add(box([13.1, 1.4, 2.9], [14.0, 3.0, 13.1], "#red",
            faces={"east": "#rim", "up": "#rim"}, uv_map={"east": [0.0, 0.0, 16.0, 16.0], "up": [0.0, 0.0, 16.0, 16.0]}),
        "rim_e")

    emit("lacquer_tray", tex, E, display_factor=1.3)


# ============================================================================
# 11. cinnabar_layer 朱砂层
# ============================================================================
def model_cinnabar_layer():
    tex = {"particle": "cinnabar_layer", "cinnabar": "cinnabar_layer"}
    E = []

    def add(el, name):
        el["name"] = name
        E.append(el)

    add(box([0.8, 0.0, 0.8], [15.2, 0.78, 15.2], "#cinnabar"), "cinnabar_bed")
    granules = [
        (2.0, 2.4, 4.2, 4.0), (6.4, 1.6, 8.0, 3.4), (10.2, 2.8, 12.6, 4.6),
        (3.6, 6.8, 5.4, 8.8), (8.2, 6.0, 10.8, 8.2), (11.8, 6.6, 13.4, 8.4),
        (1.6, 10.4, 3.8, 12.6), (5.8, 10.0, 8.4, 12.2), (10.0, 10.6, 12.2, 12.8),
        (12.8, 12.4, 14.6, 14.2),
    ]
    for i, (x0, z0, x1, z1) in enumerate(granules):
        add(box([x0, 0.78, z0], [x1, 1.0, z1], "#cinnabar"), f"granule_{i + 1}")
    crumbs = [
        (0.1, 2.0, 0.8, 5.0, 0.42), (0.2, 9.0, 0.8, 12.4, 0.36),
        (15.2, 3.4, 15.9, 6.2, 0.42), (15.2, 10.0, 15.8, 13.2, 0.34),
        (3.0, 0.1, 6.2, 0.8, 0.42), (9.4, 0.14, 12.0, 0.8, 0.36),
        (2.4, 15.2, 5.8, 15.85, 0.38), (8.6, 15.2, 12.6, 15.9, 0.42),
    ]
    for i, (x0, z0, x1, z1, h) in enumerate(crumbs):
        add(box([x0, 0.0, z0], [x1, h, z1], "#cinnabar"), f"edge_crumb_{i + 1}")

    emit("cinnabar_layer", tex, E, display_factor=1.45)


# ============================================================================
# 语言文件：只插入缺失的键，保留原有全部条目与行尾风格
# ============================================================================
def update_lang():
    for fn, idx in (("zh_cn.json", 0), ("en_us.json", 1)):
        path = LANG / fn
        raw = path.read_bytes().decode("utf-8")
        data = json.loads(raw)
        eol = "\r\n" if "\r\n" in raw else "\n"
        lines = raw.split(eol)
        anchor = None
        for i, ln in enumerate(lines):
            if ln.lstrip().startswith('"jade.forgeborneodyssey.variant"'):
                anchor = i
        if anchor is None:
            raise RuntimeError(f"{fn}: anchor line jade.forgeborneodyssey.variant not found")
        insert = []
        for bid, names in NAMES.items():
            for prefix in ("block", "item"):
                key = f"{prefix}.forgeborneodyssey.{bid}"
                if key in data:
                    continue
                insert.append(f'  "{key}": {json.dumps(names[idx], ensure_ascii=False)},')
        if insert:
            lines[anchor:anchor] = insert
            new_raw = eol.join(lines)
            new_data = json.loads(new_raw)
            for k, v in data.items():
                if new_data.get(k) != v:
                    raise RuntimeError(f"{fn}: existing key changed: {k}")
            for k, v in new_data.items():
                if k not in data:
                    expected_prefix = ("block.", "item.")
                    if not k.startswith(expected_prefix):
                        raise RuntimeError(f"{fn}: unexpected inserted key: {k}")
            path.write_bytes(new_raw.encode("utf-8"))
        print(f"lang {fn}: +{len(insert)} keys (total {len(data) + len(insert)})")


# ============================================================================
# 生成后自检
# ============================================================================
def self_check():
    ok = True
    for bid in NAMES:
        files = [
            ASSETS / "blockstates" / f"{bid}.json",
            ASSETS / "models/block" / f"{bid}.json",
            ASSETS / "models/item" / f"{bid}.json",
            DATA / "loot_tables/blocks" / f"{bid}.json",
        ]
        for p in files:
            if not p.exists():
                print("MISSING", p)
                ok = False
        model = json.loads((ASSETS / "models/block" / f"{bid}.json").read_text(encoding="utf-8"))
        texs = model.get("textures", {})
        if "particle" not in texs:
            print("NO PARTICLE", bid)
            ok = False
        for k, ref in texs.items():
            assert ref.startswith(MOD + ":block/"), (bid, k, ref)
            name = ref.split("/", 1)[1]
            p = TEX / f"{name}.png"
            if not p.exists():
                print("MISSING TEXTURE", bid, ref)
                ok = False
                continue
            with Image.open(p) as im:
                if im.size != (16, 16) or im.mode != "RGBA":
                    print("BAD PNG", p, im.size, im.mode)
                    ok = False
        els = model.get("elements", [])
        if not els:
            print("NO ELEMENTS", bid)
            ok = False
        for i, el in enumerate(els):
            f, t = el["from"], el["to"]
            for a in range(3):
                if not (0.0 <= f[a] < t[a] <= 16.0):
                    print("BAD BOX", bid, i, f, t)
                    ok = False
            for d in FACE_ORDER:
                face = el["faces"].get(d)
                if not face or "texture" not in face:
                    print("MISSING FACE", bid, i, d)
                    ok = False
                elif face["texture"].startswith("#") and face["texture"][1:] not in texs:
                    print("BAD FACE REF", bid, i, d, face["texture"])
                    ok = False
            rot = el.get("rotation")
            if rot is not None:
                if float(rot["angle"]) not in ALLOWED_ANGLES:
                    print("BAD ROT", bid, i, rot)
                    ok = False
                if rot.get("axis") not in ("x", "y", "z"):
                    print("BAD AXIS", bid, i, rot)
                    ok = False
        # item model / blockstate / loot table 内容
        item = json.loads((ASSETS / "models/item" / f"{bid}.json").read_text(encoding="utf-8"))
        bs = json.loads((ASSETS / "blockstates" / f"{bid}.json").read_text(encoding="utf-8"))
        loot = json.loads((DATA / "loot_tables/blocks" / f"{bid}.json").read_text(encoding="utf-8"))
        if item.get("parent") != f"{MOD}:block/{bid}":
            print("BAD ITEM PARENT", bid, item)
            ok = False
        if bs.get("variants", {}).get("", {}).get("model") != f"{MOD}:block/{bid}":
            print("BAD BLOCKSTATE", bid, bs)
            ok = False
        if loot["pools"][0]["entries"][0]["name"] != f"{MOD}:{bid}":
            print("BAD LOOT", bid)
            ok = False
    for fn in ("zh_cn.json", "en_us.json"):
        data = json.loads((LANG / fn).read_text(encoding="utf-8"))
        for bid, names in NAMES.items():
            for prefix in ("block", "item"):
                k = f"{prefix}.forgeborneodyssey.{bid}"
                if k not in data:
                    print("MISSING LANG KEY", fn, k)
                    ok = False
                elif data[k] != names[0 if fn == "zh_cn.json" else 1]:
                    print("WRONG LANG VALUE", fn, k, data[k])
                    ok = False
    return ok


def main():
    gen_textures()
    model_bronze_jue()
    model_bronze_ding()
    model_white_pottery_dou()
    model_crucible()
    model_pottery_mold()
    model_bronze_slag_pile()
    model_turquoise_raw_pile()
    model_turquoise_blank_pile()
    model_jade_cong()
    model_lacquer_tray()
    model_cinnabar_layer()
    update_lang()
    for bid, info in EMITTED.items():
        print(f"{bid}: elements={info['elements']} textures={sorted(set(info['textures'].values()))}")
    ok = self_check()
    print("self_check:", "OK" if ok else "FAILED")
    if not ok:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
