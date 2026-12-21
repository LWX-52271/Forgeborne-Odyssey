# -*- coding: utf-8 -*-
"""夏朝熔炼炉（二里头式草拌泥竖筒炉）—— 一体生成「整张画好的贴图」+ Blockbench 建模参数。

用法（工程根目录）：
    python tools/dev/gen_furnace_model.py

产物：
    src/main/resources/assets/forgeborneodyssey/textures/block/smelting_furnace.png   256x128，整张画满
    tools/dev/_tmp/furnace_bb_groups.json   add_groups 参数
    tools/dev/_tmp/furnace_bb_cubes.json    add_cubes 参数（每面 UV 已按贴图布局算好）

贴图思路：左上角是一张「整圈展开图」——横轴是按角度展开的弧长、纵轴就是模型高度，
4 像素 = 1 单位。盘泥的横纹、烟熏、草筋、裂缝画在同一张连续画布上，炉子转一圈就是这幅画
转一圈，不是一格格小色块拼出来的。内壁、口沿、炉底、火、木炭、矿料、坩埚、皮囊等各占
一块，UV 直接指过去。
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey")
TEX_OUT = os.path.join(ASSETS, "textures", "block", "smelting_furnace.png")
TMP = os.path.join(ROOT, "tools", "dev", "_tmp")

TEX_W, TEX_H = 256, 128
SCALE = 4.0          # 每单位多少像素（贴图精度）
R_NOM = 5.7          # 展开图弧长换算用的名义半径
WRAP_U0 = 72.0       # 正面（-Z）在展开图上的横坐标
WRAP_V1 = 48.0       # y=0 对应的纵坐标（展开图底边）

# 贴图分区 (x0, y0, x1, y1)
R_WRAP = (0, 0, 144, 48)
R_INNER = (144, 0, 192, 32)
R_TOP = (192, 0, 240, 16)
R_SOOT = (240, 0, 256, 16)
R_ASH = (0, 48, 40, 72)
R_FIRE = (40, 48, 80, 72)
R_CHAR = (80, 48, 112, 72)
R_ORE = (112, 48, 144, 72)
R_FLUX = (144, 48, 176, 72)
R_PRILL = (176, 48, 208, 72)
R_TUYERE = (208, 48, 240, 72)
R_CRUCIBLE = (0, 72, 40, 112)
R_LEATHER = (40, 72, 80, 112)
R_WOOD = (80, 72, 112, 112)
R_METAL = (112, 72, 136, 112)
R_WORN = (136, 72, 176, 96)


# ---------------------------------------------------------------- 工具
def _clamp(v):
    return 0 if v < 0 else (255 if v > 255 else int(v))


def _mix(a, b, t):
    t = 0.0 if t < 0 else (1.0 if t > 1 else t)
    return tuple(_clamp(a[i] + (b[i] - a[i]) * t) for i in range(3))


def _hash(x, y, s=0):
    n = (x * 374761393 + y * 668265263 + s * 1442695041) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


class Noise:
    def __init__(self, seed):
        self.s = seed

    def at(self, x, y):
        s = self.s
        v = math.sin(x * 0.9 + s * 1.7) * math.cos(y * 1.3 - s * 0.6)
        v += 0.5 * math.sin((x * 2.3 + y * 1.9) + s)
        v += 0.35 * math.cos(x * 5.1 - y * 4.3 + s * 2.1)
        return v / 1.85


# ---------------------------------------------------------------- 贴图
CLAY = (146, 88, 50)        # 草拌泥（偏红棕）
CLAY_L = (198, 142, 92)
CLAY_D = (92, 54, 32)
SOOT = (54, 44, 38)
STRAW = (214, 192, 150)
SAND = (128, 96, 68)


def paint_wrap(img, rnd):
    """外壁展开图：整幅连续的一层皮——一条条盘上去的泥，接缝压实、表面拍打、草筋、烟熏。"""
    x0, y0, x1, y1 = R_WRAP
    w, h = x1 - x0, y1 - y0
    n1, n2 = Noise(3), Noise(9)
    px = img.load()

    # 每一圈泥的颜色略有不同（手工捣的泥不会一模一样）
    band_tint = [rnd.uniform(-0.06, 0.06) for _ in range(8)]

    for yy in range(h):
        y_unit = (WRAP_V1 - yy) / SCALE
        y_band = y_unit + 1.0
        band = int(y_band // 2.0)
        tt = (y_band % 2.0) / 2.0                  # 0..1 在这一圈泥里的位置
        # 泥条的圆鼓剖面：中间鼓、两头压扁，靠光从上面来定明暗
        prof = math.sin(math.pi * tt) ** 0.65
        for xx in range(w):
            # 泥条不是机器压的，一圈圈走得有点歪
            wob = 0.035 * math.sin(xx * 0.19 + band * 1.7) + 0.022 * math.sin(xx * 0.07 - band)
            t = tt + wob
            slow = n1.at(xx * 0.16, y_unit * 0.45)        # 大块色差（火烧不匀）
            mid = n2.at(xx * 0.55, y_unit * 1.2) * 0.5    # 中等斑驳
            base_t = 0.16 + 0.70 * prof + slow * 0.16 + mid * 0.10
            base_t += band_tint[band % len(band_tint)]
            # 拍打出来的小凹坑：低频噪声再随机化一点，别铺成格子
            cell = n2.at(xx * 1.9 + 3.0, y_unit * 2.6 + 1.0)
            if cell < -0.42:
                base_t -= 0.10
            col = _mix(CLAY_D, CLAY_L, max(0.0, min(1.0, base_t)))
            # 颗粒（很轻，避免碎石感）
            g = (_hash(xx, yy, 7) - 0.5) * 7
            col = tuple(_clamp(c + g) for c in col)
            # 接缝：压出的一道暗线，上面紧挨一线被挤出来的亮边
            if t < 0.055 or t > 0.965:
                col = _mix(col, (74, 48, 32), 0.62)
            elif t < 0.115:
                col = _mix(col, (206, 170, 126), 0.17)
            elif t > 0.905:
                col = _mix(col, (92, 60, 40), 0.20)
            # 烟熏：越靠底越黑，正面（火口一侧）更重
            fron = max(0.0, 1.0 - abs(xx - WRAP_U0) / 48.0)
            smoke = max(0.0, (4.2 - y_unit) / 4.2) ** 1.45 * (0.35 + 0.65 * fron)
            smoke = max(smoke, max(0.0, (1.5 - y_unit) / 1.5) * 0.85)
            if smoke > 0.02:
                col = _mix(col, SOOT, min(0.88, smoke * 0.9))
            if y_unit > 10.8:      # 口部被反复蹭过，发白
                col = _mix(col, (192, 178, 152), (y_unit - 10.8) / 2.0 * 0.5)
            px[x0 + xx, y0 + yy] = col + (255,)

    # 草筋：细长浅色划痕，方向大体顺着泥条
    for _ in range(430):
        vx, vy = rnd.randrange(w), rnd.randrange(h)
        y_unit = (WRAP_V1 - vy) / SCALE
        if y_unit < 0.4:
            continue
        ln = rnd.choice((2, 3, 3, 4, 5, 6))
        dy = 1 if rnd.random() < 0.18 else 0
        for k in range(ln):
            xx, yy = vx + k, vy + (k * dy)
            if 0 <= xx < w and 0 <= yy < h:
                c = px[x0 + xx, y0 + yy]
                px[x0 + xx, y0 + yy] = _mix(c[:3], STRAW, rnd.uniform(0.16, 0.34)) + (255,)

    # 手指抺过的竖向拖痕：把一盘盘泥在竖向上拉出一道道，不至于看起来像木板
    for _ in range(150):
        vx = rnd.randrange(w)
        vy = rnd.randrange(h)
        ln = rnd.choice((3, 4, 5, 6, 8))
        for k in range(ln):
            if 0 <= vy + k < h:
                c = px[x0 + vx, y0 + vy + k]
                t2 = rnd.uniform(-0.10, 0.12)
                px[x0 + vx, y0 + vy + k] = _mix(c[:3], CLAY_L if t2 > 0 else CLAY_D, abs(t2)) + (255,)

    # 草茎戳出来的洞 / 孔
    for _ in range(120):
        vx, vy = rnd.randrange(w), rnd.randrange(h)
        c = px[x0 + vx, y0 + vy]
        px[x0 + vx, y0 + vy] = _mix(c[:3], (86, 58, 40), rnd.uniform(0.3, 0.55)) + (255,)

    # 竖向裂缝：少量，短，断断续续
    for _ in range(6):
        vx, vy = rnd.randrange(4, w - 4), rnd.randrange(2, h - 14)
        for _ in range(rnd.randrange(6, 16)):
            if 0 <= vx < w and 0 <= vy < h:
                c = px[x0 + vx, y0 + vy]
                px[x0 + vx, y0 + vy] = _mix(c[:3], (68, 46, 32), 0.6) + (255,)
            vx += rnd.choice((-1, 0, 0, 0, 0, 1))
            vy += 1 if rnd.random() < 0.55 else 0

    # 掉泥/补泥的几块补丁
    for _ in range(4):
        vx, vy = rnd.randrange(w), rnd.randrange(h - 14)
        pw, ph = rnd.randrange(7, 16), rnd.randrange(5, 10)
        for yy2 in range(ph):
            for xx2 in range(pw):
                if vx + xx2 < w and vy + yy2 < h:
                    c = px[x0 + vx + xx2, y0 + vy + yy2]
                    edge = xx2 in (0, pw - 1) or yy2 in (0, ph - 1)
                    px[x0 + vx + xx2, y0 + vy + yy2] = _mix(
                        c[:3], CLAY_D if edge else CLAY_L, 0.42 if edge else 0.16) + (255,)

    # 火口周围的一圈烧灼（贴着地面的地方最黑，边上带点暗红）
    for yy in range(h):
        y_unit = (WRAP_V1 - yy) / SCALE
        if y_unit > 4.4:
            continue
        for xx in range(w):
            du = abs(xx - WRAP_U0)
            if du > 17:
                continue
            k = (1.0 - du / 17.0) * (1.0 - y_unit / 4.4)
            k = max(0.0, k) ** 1.3
            if k <= 0.02:
                continue
            c = px[x0 + xx, y0 + yy]
            px[x0 + xx, y0 + yy] = _mix(c[:3], (36, 30, 26), k * 0.9) + (255,)
            if 0.6 < y_unit < 3.4 and rnd.random() < 0.05:
                c = px[x0 + xx, y0 + yy]
                px[x0 + xx, y0 + yy] = _mix(c[:3], (176, 86, 40), 0.28) + (255,)


def paint_fill(img, rnd, rect, c0, c1, grain=0.5, seed=1, edge=None, dots=None, dither=16):
    x0, y0, x1, y1 = rect
    n = Noise(seed)
    px = img.load()
    w, h = x1 - x0, y1 - y0
    for yy in range(h):
        for xx in range(w):
            v = n.at(xx * 0.8, yy * 0.8)
            col = _mix(c0, c1, 0.5 + v * grain)
            g = (_hash(xx, yy, seed) - 0.5) * dither
            col = tuple(_clamp(c + g) for c in col)
            px[x0 + xx, y0 + yy] = col + (255,)
    if edge:
        for xx in range(w):
            c = px[x0 + xx, y0]
            px[x0 + xx, y0] = _mix(c[:3], edge, 0.5) + (255,)
            c = px[x0 + xx, y1 - 1]
            px[x0 + xx, y1 - 1] = _mix(c[:3], edge, 0.35) + (255,)
    if dots:
        for _ in range(dots[0]):
            vx, vy = rnd.randrange(w), rnd.randrange(h)
            c = px[x0 + vx, y0 + vy]
            px[x0 + vx, y0 + vy] = _mix(c[:3], dots[1], rnd.uniform(0.25, 0.7)) + (255,)


def paint_texture(path):
    rnd = random.Random(20261124)
    img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))

    paint_wrap(img, rnd)

    # 炉膛内壁：熏黑的泥，带灰白挂痕
    paint_fill(img, rnd, R_INNER, (44, 36, 32), (74, 62, 54), 0.55, 21, dither=10)
    x0, y0, x1, y1 = R_INNER
    px = img.load()
    for _ in range(120):
        vx, vy = rnd.randrange(x1 - x0), rnd.randrange(y1 - y0)
        c = px[x0 + vx, y0 + vy]
        px[x0 + vx, y0 + vy] = _mix(c[:3], (128, 116, 104), rnd.uniform(0.2, 0.55)) + (255,)

    # 口沿顶面：压实的泥，磨损发白
    paint_fill(img, rnd, R_TOP, (152, 122, 88), (200, 178, 146), 0.6, 5, dither=14, edge=(206, 196, 172))
    paint_fill(img, rnd, R_SOOT, (28, 24, 22), (52, 46, 42), 0.6, 141, dither=8)

    # 炉底灰床
    paint_fill(img, rnd, R_ASH, (88, 84, 78), (146, 140, 130), 0.6, 31, dither=18)
    x0, y0, x1, y1 = R_ASH
    px = img.load()
    for _ in range(220):
        vx, vy = rnd.randrange(x1 - x0), rnd.randrange(y1 - y0)
        c = px[x0 + vx, y0 + vy]
        if rnd.random() < 0.45:
            px[x0 + vx, y0 + vy] = _mix(c[:3], (36, 32, 30), rnd.uniform(0.5, 0.85)) + (255,)
        else:
            px[x0 + vx, y0 + vy] = _mix(c[:3], (186, 180, 170), rnd.uniform(0.35, 0.6)) + (255,)

    # 火：亮黄到橙红的竖向渐变 + 炭核
    x0, y0, x1, y1 = R_FIRE
    px = img.load()
    n = Noise(41)
    for yy in range(y1 - y0):
        for xx in range(x1 - x0):
            v = n.at(xx * 1.2, yy * 1.2)
            t = (yy / (y1 - y0)) ** 0.8 * 0.85 + v * 0.15
            col = _mix((252, 238, 176), (188, 66, 18), t)
            px[x0 + xx, y0 + yy] = col + (255,)
    for _ in range(26):
        vx, vy = rnd.randrange(x1 - x0), rnd.randrange(y1 - y0)
        for ddx in range(-1, 2):
            for ddy in range(-1, 2):
                if 0 <= vx + ddx < x1 - x0 and 0 <= vy + ddy < y1 - y0:
                    c = px[x0 + vx + ddx, y0 + vy + ddy]
                    px[x0 + vx + ddx, y0 + vy + ddy] = _mix(c[:3], (66, 30, 18), 0.32) + (255,)

    paint_fill(img, rnd, R_CHAR, (32, 28, 26), (66, 58, 52), 0.6, 81, edge=(18, 16, 14), dither=22)

    # 铜矿料：石头 + 孔雀石绿/赤铜矿红
    paint_fill(img, rnd, R_ORE, (96, 90, 84), (134, 128, 120), 0.55, 51, dither=20)
    x0, y0, x1, y1 = R_ORE
    px = img.load()
    for _ in range(70):
        vx, vy = rnd.randrange(x1 - x0), rnd.randrange(y1 - y0)
        col = rnd.choice([(56, 134, 92), (42, 112, 76), (88, 160, 116), (150, 74, 48), (176, 100, 62)])
        for ddx, ddy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            if 0 <= vx + ddx < x1 - x0 and 0 <= vy + ddy < y1 - y0:
                px[x0 + vx + ddx, y0 + vy + ddy] = col + (255,)

    paint_fill(img, rnd, R_FLUX, (192, 188, 176), (238, 236, 228), 0.5, 61, dither=14)
    x0, y0, x1, y1 = R_FLUX
    px = img.load()
    for _ in range(40):
        vx, vy = rnd.randrange(x1 - x0), rnd.randrange(y1 - y0)
        for ddx, ddy in ((0, 0), (0, 1)):
            if 0 <= vx + ddx < x1 - x0 and 0 <= vy + ddy < y1 - y0:
                px[x0 + vx + ddx, y0 + vy + ddy] = (170, 166, 156) + (255,)

    paint_fill(img, rnd, R_PRILL, (146, 84, 42), (206, 138, 72), 0.55, 71, dither=16)
    x0, y0, x1, y1 = R_PRILL
    px = img.load()
    for _ in range(36):
        vx, vy = rnd.randrange(x1 - x0), rnd.randrange(y1 - y0)
        for ddx, ddy in ((0, 0), (1, 0)):
            if 0 <= vx + ddx < x1 - x0 and 0 <= vy + ddy < y1 - y0:
                px[x0 + vx + ddx, y0 + vy + ddy] = (236, 182, 104) + (255,)

    paint_fill(img, rnd, R_TUYERE, (146, 136, 122), (184, 174, 158), 0.45, 131, edge=(118, 108, 96), dither=12, dots=(160, (48, 40, 34)))

    # 陶坩埚：泥条盘出来的陶胎
    paint_fill(img, rnd, R_CRUCIBLE, (146, 128, 108), (190, 174, 152), 0.5, 91, edge=(104, 88, 72), dither=16)
    x0, y0, x1, y1 = R_CRUCIBLE
    px = img.load()
    for band in range(1, 5):
        vy = y0 + band * 9
        for xx in range(x1 - x0):
            wob = int(round(math.sin(xx * 0.3 + band) * 0.8))
            c = px[x0 + xx, min(y1 - 1, vy + wob)]
            px[x0 + xx, min(y1 - 1, vy + wob)] = _mix(c[:3], (110, 92, 74), 0.45) + (255,)

    # 皮囊：鞣过的皮 + 缝线
    paint_fill(img, rnd, R_LEATHER, (96, 64, 42), (134, 96, 64), 0.55, 101, edge=(64, 42, 26), dither=18)
    x0, y0, x1, y1 = R_LEATHER
    px = img.load()
    for xx in range(x0 + 3, x1 - 3):
        for yy in (y0 + 6, y0 + 16, y0 + 26):
            if (xx - x0) % 3:
                px[xx, yy] = (184, 152, 112) + (255,)
    paint_fill(img, rnd, R_WOOD, (92, 68, 44), (132, 102, 68), 0.6, 111, edge=(60, 42, 26), dither=20)
    paint_fill(img, rnd, R_METAL, (120, 88, 56), (178, 140, 90), 0.5, 121, dither=14)
    paint_fill(img, rnd, R_WORN, (168, 146, 114), (206, 188, 158), 0.5, 151, dither=12)

    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    return img


# ---------------------------------------------------------------- 模型
class Model:
    def __init__(self):
        self.groups = []
        self.cubes = []

    def group(self, name, parent=None, origin=(0, 0, 0)):
        g = {"name": name, "origin": list(origin)}
        if parent:
            g["parent"] = parent
        self.groups.append(g)

    def cube(self, name, parent, frm, to, faces, rotation=None, inflate=0.0):
        c = {"name": name, "parent": parent,
             "from": [round(v, 4) for v in frm],
             "to": [round(v, 4) for v in to],
             "origin": [0, 0, 0], "autouv": 0,
             "box_uv": False, "faces": faces}
        if rotation:
            c["rotation"] = [round(v, 3) for v in rotation]
        if inflate:
            c["inflate"] = round(inflate, 4)
        self.cubes.append(c)


def uv(x0, y0, x1, y1):
    return [round(x0, 2), round(y0, 2), round(x1, 2), round(y1, 2)]


def clamp_uv(r, rect):
    x0, y0, x1, y1 = rect
    return uv(min(max(r[0], x0), x1 - 1), min(max(r[1], y0), y1 - 1),
              min(max(r[2], x0 + 1), x1), min(max(r[3], y0 + 1), y1))


def rect_uv(rnd, rect, w_units, h_units, jitter=True, scale=SCALE):
    x0, y0, x1, y1 = rect
    w = min(x1 - x0 - 1, max(1.5, scale * w_units))
    h = min(y1 - y0 - 1, max(1.5, scale * h_units))
    u = x0 + (rnd.uniform(0, (x1 - x0) - w) if jitter else 1)
    v = y0 + (rnd.uniform(0, (y1 - y0) - h) if jitter else 1)
    return uv(u, v, u + w, v + h)


def plain_faces(rnd, rect, frm, to, top_rect=None):
    fx, fy, fz = frm
    tx, ty, tz = to
    h = ty - fy
    faces = {}
    for face, w in (("north", tx - fx), ("south", tx - fx), ("east", tz - fz), ("west", tz - fz)):
        faces[face] = {"uv": rect_uv(rnd, rect, w, h)}
    faces["up"] = {"uv": rect_uv(rnd, top_rect or rect, tx - fx, tz - fz)}
    faces["down"] = {"uv": rect_uv(rnd, rect, tx - fx, tz - fz)}
    return faces


def slab(theta, apothem, thick, length, y0, y1):
    """八边形的一堵墙：先按「正面（-Z）那一堵」摆好，再绕中心轴转 theta。"""
    return ((-length / 2.0, y0, -apothem - thick / 2.0),
            (length / 2.0, y1, -apothem + thick / 2.0),
            [0.0, math.degrees(theta), 0.0])


def slab_faces(rnd, theta, apothem, thick, length, y0, y1, inner_dark=True):
    # 外侧面（局部 north）在展开图上的位置：横坐标按角度、纵坐标按高度
    th = (theta + math.pi) % (2 * math.pi) - math.pi
    u_c = WRAP_U0 + SCALE * apothem * th
    half = SCALE * length * 0.5
    v0 = WRAP_V1 - SCALE * y1
    v1 = WRAP_V1 - SCALE * y0
    outer = uv(u_c - half, v0, u_c + half, v1)
    # 端面：极窄的一条，取展开图相邻的一段，保证接缝处颜色连续
    end_w = SCALE * thick * 0.5
    left = uv(u_c - half - end_w, v0, u_c - half, v1)
    right = uv(u_c + half, v0, u_c + half + end_w, v1)
    faces = {
        "north": {"uv": clamp_uv(outer, R_WRAP)},
        "east": {"uv": clamp_uv(right, R_WRAP)},
        "west": {"uv": clamp_uv(left, R_WRAP)},
        "south": {"uv": rect_uv(rnd, R_INNER, length, y1 - y0) if inner_dark else {"uv": clamp_uv(outer, R_WRAP)}},
        # 暴露出来的那一小段顶面：接着展开图的同一条泥走，不然口口都是白边
        "up": {"uv": clamp_uv(uv(u_c - half, v0, u_c + half, v0 + 2.5), R_WRAP)},
        "down": {"uv": rect_uv(rnd, R_INNER, length, thick)},
    }
    return faces


def ring(m, bone, apothem, thick, y0, y1, rnd, skip=(), pads=True, name_prefix=None):
    """一圈八边形墙。skip 里的方位（0=正面/-Z，1=右前…）整段省掉。"""
    R = apothem / math.cos(math.pi / 8)
    side = 2 * R * math.sin(math.pi / 8)
    L = side + min(0.16, thick * 0.12)
    pfx = name_prefix or bone
    for k in range(8):
        if k in skip:
            continue
        th = math.radians(45 * k)
        frm, to, rot = slab(th, apothem, thick, L, y0, y1)
        m.cube("%s_%d" % (pfx, k), bone, frm, to,
               slab_faces(rnd, th, apothem, thick, L, y0, y1), rotation=rot)
    if pads:
        for j in range(3):
            th = math.radians(45 * j * 2 + rnd.uniform(10, 35))
            w = rnd.uniform(1.1, 1.9)
            hh = rnd.uniform(0.28, 0.55)
            yy = rnd.uniform(y0 + 0.35, max(y0 + 0.4, y1 - 0.55))
            frm, to, rot = slab(th, apothem - thick * 0.35, 0.55, w, yy, yy + hh)
            m.cube("%s_pad%d" % (pfx, j), bone, frm, to,
                   slab_faces(rnd, th, apothem - thick * 0.35, 0.55, w, yy, yy + hh,
                              inner_dark=False), rotation=rot)


def build(rnd):
    m = Model()
    m.group("body")
    m.group("base", "body")
    for i in range(6):
        m.group("mud_%d" % i, "body")
    m.group("hearth", "body")
    m.group("tuyere", "body")
    m.group("fire", "body")
    for i in range(1, 5):
        m.group("charcoal_%d" % i, "body")
    for i in range(1, 3):
        m.group("ore_floor_%d" % i, "body")
    m.group("crucible", "body")
    for i in range(1, 5):
        m.group("ore_pot_%d" % i, "body")
    for i in range(1, 3):
        m.group("flux_%d" % i, "body")
    for i in range(1, 5):
        m.group("prill_%d" % i, "body")
    for i in range(1, 4):
        m.group("matte_%d" % i, "body")
    m.group("bellows_board", "body")
    m.group("bellows_bag", "body")

    # ---- 底座：更宽的一圈泥台 + 几摊挤出来的泥浆
    ring(m, "base", 6.35, 2.5, -0.02, 0.58, rnd, pads=False, name_prefix="base")
    for i, (cx, cz, r) in enumerate(((4.2, 3.0, 0.85), (-4.4, -2.2, 0.75), (0.8, -4.9, 0.7))):
        frm = (cx - r, 0.0, cz - r)
        to = (cx + r, 0.28, cz + r)
        m.cube("base_smear_%d" % i, "base", frm, to, plain_faces(rnd, R_WRAP, frm, to))

    # ---- 六圈盘泥：下粗上细，最后两圈微微外张，顶上接喇叭口
    rings = [
        (0.02, 2.12, 5.95, 1.55, 2),
        (1.95, 4.05, 5.90, 1.52, 2),
        (3.90, 6.02, 5.84, 1.48, 2),
        (5.88, 8.02, 5.79, 1.46, 2),
        (7.90, 9.98, 5.82, 1.48, 2),
        (9.86, 11.40, 5.92, 1.55, 1),
    ]
    for i, (y0, y1, ap, t, npad) in enumerate(rings):
        if i == 0:
            # 火口：正面整段省掉，换成左右两段短墙，中间留 2.6 宽的口子
            R = ap / math.cos(math.pi / 8)
            side = 2 * R * math.sin(math.pi / 8)
            L = side + 0.16
            gap = 1.30
            for s in (-1, 1):
                x0 = s * gap
                x1 = s * (L / 2)
                frm = (min(x0, x1), y0, -ap - t / 2)
                to = (max(x0, x1), y1, -ap + t / 2)
                m.cube("mud_0_mouth%d" % (0 if s < 0 else 1), "mud_0", frm, to,
                       slab_faces(rnd, 0.0, ap, t, abs(x1 - x0), y0, y1))
            ring(m, "mud_0", ap, t, y0, y1, rnd, skip=(0,), pads=False, name_prefix="mud_0_w")
        elif i == 1:
            R = ap / math.cos(math.pi / 8)
            side = 2 * R * math.sin(math.pi / 8)
            L = side + 0.16
            gap = 1.36
            for s in (-1, 1):
                x0, x1 = s * gap, s * (L / 2)
                frm = (min(x0, x1), y0, -ap - t / 2)
                to = (max(x0, x1), 2.52, -ap + t / 2)
                m.cube("mud_1_mouth%d" % (0 if s < 0 else 1), "mud_1", frm, to,
                       slab_faces(rnd, 0.0, ap, t, abs(x1 - x0), y0, 2.52))
            # 火口上沿（一道压出来的泥梁）
            frm = (-gap - 0.35, 2.46, -ap - t / 2)
            to = (gap + 0.35, y1, -ap + t / 2)
            m.cube("mud_1_lintel", "mud_1", frm, to, slab_faces(rnd, 0.0, ap, t, 2 * gap + 0.7, 2.46, y1))
            ring(m, "mud_1", ap, t, 2.46, y1, rnd, skip=(0,), pads=False, name_prefix="mud_1_w")
            ring(m, "mud_1", ap, t, y0, 2.46, rnd, skip=(0,), pads=False, name_prefix="mud_1_l")
        else:
            ring(m, "mud_%d" % i, ap, t, y0, y1, rnd, pads=(npad > 0), name_prefix="mud_%d_w" % i)
            if npad > 1:
                # 两圈各加一块翘起的泥条搭头
                for j in range(1):
                    th = math.radians(45 * rnd.randrange(8) + rnd.uniform(-12, 12))
                    w = rnd.uniform(1.6, 2.4)
                    yy = y0 + (y1 - y0) * rnd.uniform(0.15, 0.6)
                    frm, to, rot = slab(th, ap - t * 0.2, 0.5, w, yy, yy + 0.6)
                    m.cube("mud_%d_lip%d" % (i, j), "mud_%d" % i, frm, to,
                           slab_faces(rnd, th, ap - t * 0.2, 0.5, w, yy, yy + 0.6, inner_dark=False),
                           rotation=rot)

    # ---- 喇叭口，挂在 mud_5 上（跟着它一起长出来）
    ring(m, "mud_5", 6.16, 1.58, 11.38, 12.12, rnd, pads=False, name_prefix="mud_5_lip")

    # ---- 炉膛底 + 灰床
    m.cube("hearth_floor", "hearth", (-3.95, 0.02, -3.95), (3.95, 0.52, 3.95),
           plain_faces(rnd, R_ASH, (-3.95, 0.02, -3.95), (3.95, 0.52, 3.95)))
    for i, (cx, cz) in enumerate(((-1.6, 1.2), (1.5, -1.4), (0.2, 2.1))):
        frm = (cx - 0.9, 0.52, cz - 0.9)
        to = (cx + 0.9, rnd.uniform(0.82, 1.02), cz + 0.9)
        m.cube("hearth_mound_%d" % i, "hearth", frm, to, plain_faces(rnd, R_ASH, frm, to))

    # ---- 风嘴：西侧伸出来的一截陶管，管口是黑洞
    frm = (-6.30, 4.55, -0.95)
    to = (-5.10, 5.95, 0.95)
    m.cube("tuyere_collar", "tuyere", frm, to, plain_faces(rnd, R_WRAP, frm, to))
    frm = (-7.05, 4.80, -0.65)
    to = (-6.15, 5.70, 0.65)
    faces = plain_faces(rnd, R_WRAP, frm, to)
    faces["west"] = {"uv": rect_uv(rnd, R_SOOT, 1.2, 0.9)}
    m.cube("tuyere_tube", "tuyere", frm, to, faces)

    # ---- 火口两边的护泥
    for sx in (-1, 1):
        frm = (sx * 1.30 - (0.40 if sx > 0 else 0.0), 0.04, -6.30)
        to = (sx * 1.30 + (0.40 if sx < 0 else 0.0), 2.60, -5.35)
        frm, to = (min(frm[0], to[0]), frm[1], frm[2]), (max(frm[0], to[0]), to[1], to[2])
        m.cube("mouth_jamb_%d" % (0 if sx < 0 else 1), "mud_1", frm, to,
               plain_faces(rnd, R_WRAP, frm, to))

    # ---- 火床（LIT 才画）
    for i, (cx, cz, w) in enumerate(((-1.2, 0.6, 1.5), (1.3, -0.4, 1.3), (0.1, 1.4, 1.1), (-0.6, -1.5, 1.0))):
        frm = (cx - w * 0.5, 0.5, cz - w * 0.5)
        to = (cx + w * 0.5, rnd.uniform(1.9, 2.6), cz + w * 0.5)
        m.cube("fire_%d" % i, "fire", frm, to, plain_faces(rnd, R_FIRE, frm, to, top_rect=R_FIRE))

    # ---- 炉膛里的木炭
    for i, (cx, cz, w, hh) in enumerate(((1.6, 1.4, 1.1, 0.8), (-1.9, -1.5, 1.0, 0.9),
                                         (0.4, -2.0, 0.9, 0.7), (-1.2, 1.8, 1.0, 0.8))):
        frm = (cx - w * 0.5, 0.52, cz - w * 0.5)
        to = (cx + w * 0.5, 0.52 + hh, cz + w * 0.5)
        m.cube("charcoal_%d_0" % (i + 1), "charcoal_%d" % (i + 1), frm, to,
               plain_faces(rnd, R_CHAR, frm, to))

    # ---- 炉底铺的矿料
    for i, (cx, cz) in enumerate(((-1.9, 1.4), (1.7, -1.6))):
        frm = (cx - 1.1, 0.52, cz - 1.1)
        to = (cx + 1.1, 0.92, cz + 1.1)
        m.cube("ore_floor_%d_0" % (i + 1), "ore_floor_%d" % (i + 1), frm, to,
               plain_faces(rnd, R_ORE, frm, to))

    # ---- 坩埚：坐在炉口里，口沿略高出喇叭口
    pot_ap, pot_t = 2.25, 0.80
    y0, y1 = 9.60, 12.05
    m.cube("crucible_floor", "crucible", (-pot_ap, y0, -pot_ap), (pot_ap, y0 + 0.5, pot_ap),
           plain_faces(rnd, R_CRUCIBLE, (-pot_ap, y0, -pot_ap), (pot_ap, y0 + 0.5, pot_ap)))
    ring(m, "crucible", pot_ap, pot_t, y0 + 0.45, y1, rnd, pads=False, name_prefix="crucible_wall")
    ring(m, "crucible", pot_ap + 0.32, pot_t + 0.2, y1 - 0.32, y1 + 0.10, rnd, pads=False,
         name_prefix="crucible_lip")

    # ---- 坩埚里的料
    for i, (cx, cz, w) in enumerate(((-1.0, -0.8, 1.0), (0.9, -0.6, 1.0), (-0.4, 1.0, 0.9), (1.05, 1.0, 0.8))):
        frm = (cx - w * 0.5, 10.15, cz - w * 0.5)
        to = (cx + w * 0.5, 10.75, cz + w * 0.5)
        m.cube("ore_pot_%d_0" % (i + 1), "ore_pot_%d" % (i + 1), frm, to,
               plain_faces(rnd, R_ORE, frm, to))
    for i, (cx, cz, w) in enumerate(((-0.7, 0.4, 0.8), (0.6, 0.85, 0.7))):
        frm = (cx - w * 0.5, 10.78, cz - w * 0.5)
        to = (cx + w * 0.5, 11.18, cz + w * 0.5)
        m.cube("flux_%d_0" % (i + 1), "flux_%d" % (i + 1), frm, to,
               plain_faces(rnd, R_FLUX, frm, to))
    for i, (cx, cz, w) in enumerate(((-0.8, -0.2, 0.45), (0.5, 0.3, 0.5), (0.1, -0.9, 0.4), (0.9, -0.5, 0.35))):
        frm = (cx - w * 0.5, 10.60, cz - w * 0.5)
        to = (cx + w * 0.5, 10.60 + w * 0.75, cz + w * 0.5)
        m.cube("prill_%d_0" % (i + 1), "prill_%d" % (i + 1), frm, to,
               plain_faces(rnd, R_PRILL, frm, to))
    for i, (cx, cz, w) in enumerate(((-0.3, 0.6, 1.2), (0.4, -0.5, 1.0), (-1.0, -0.9, 0.8))):
        frm = (cx - w * 0.5, 10.56, cz - w * 0.5)
        to = (cx + w * 0.5, 11.00, cz + w * 0.5)
        m.cube("matte_%d_0" % (i + 1), "matte_%d" % (i + 1), frm, to,
               plain_faces(rnd, R_PRILL, frm, to))

    # ---- 皮囊（西侧地上，鼓风机）
    for i, (frm, to) in enumerate((
            ((-7.95, 0.0, -2.00), (-6.70, 0.35, 2.00)),
            ((-7.90, 0.35, -1.85), (-6.75, 1.55, -1.20)),
            ((-7.90, 0.35, 1.20), (-6.75, 1.55, 1.85)),
            ((-7.85, 1.55, -1.90), (-6.80, 2.35, 1.90)))):
        m.cube("bellows_board_%d" % i, "bellows_board", frm, to, plain_faces(rnd, R_WOOD, frm, to))
    for i, (frm, to) in enumerate((
            ((-7.85, 2.30, -1.55), (-6.85, 3.55, 1.55)),
            ((-7.75, 2.10, -1.30), (-6.95, 2.45, 1.30)),
            ((-7.70, 3.45, -1.15), (-7.00, 3.85, 1.15)),
            ((-6.95, 2.55, -0.55), (-6.55, 3.30, 0.55)))):
        m.cube("bellows_bag_%d" % i, "bellows_bag", frm, to, plain_faces(rnd, R_LEATHER, frm, to))

    return m


def main():
    print("painting texture ...")
    paint_texture(TEX_OUT)
    rnd = random.Random(4242)
    m = build(rnd)
    os.makedirs(TMP, exist_ok=True)
    with open(os.path.join(TMP, "furnace_bb_groups.json"), "w", encoding="utf-8") as f:
        json.dump({"groups": m.groups}, f, ensure_ascii=False, indent=1)
    with open(os.path.join(TMP, "furnace_bb_cubes.json"), "w", encoding="utf-8") as f:
        json.dump({"cubes": m.cubes}, f, ensure_ascii=False)
    print("groups", len(m.groups), "cubes", len(m.cubes))
    print("texture ->", TEX_OUT)


if __name__ == "__main__":
    main()
