# -*- coding: utf-8 -*-
"""Draw a top-down block-grid plan of the Xia settlement (5-house canonical example).
Output: docs/settlement_layout_plan.png
Run with the bundled python (needs Pillow)."""
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "docs", "settlement_layout_plan.png")

S = 30
HALF = 23
N = 2 * HALF + 1
MAP = N * S
MARGIN_L = 140
GAP_R = 150
TOP = 140
BOTTOM = 84
LEGEND_W = 660
W = MARGIN_L + MAP + GAP_R + LEGEND_W + 40
H = TOP + MAP + BOTTOM

img = Image.new("RGB", (W, H), "#f3eee2")
d = ImageDraw.Draw(img, "RGBA")

F = "C:/Windows/Fonts/msyh.ttc"
FB = "C:/Windows/Fonts/msyhbd.ttc"
if not os.path.exists(FB):
    FB = F


def font(sz, bold=False):
    return ImageFont.truetype(FB if bold else F, sz)


f_title = font(36, True)
f_sub = font(18)
f_house = font(21, True)
f_house_sub = font(14)
f_prop = font(16, True)
f_small = font(14)
f_leg = font(17)
f_leg_b = font(21, True)
f_note = font(16)


def X(dx):
    return MARGIN_L + (dx + HALF) * S


def Z(dz):
    return TOP + (dz + HALF) * S


def rectc(x0, z0, x1, z1, fill=None, outline=None, width=1, radius=0):
    """Fill block cells inclusive x0..x1, z0..z1."""
    box = [X(x0), Z(z0), X(x1 + 1), Z(z1 + 1)]
    if radius:
        d.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=width)
    else:
        d.rectangle(box, fill=fill, outline=outline, width=width)


def cell(dx, dz, fill=None, outline=None, width=1, radius=0):
    rectc(dx, dz, dx, dz, fill, outline, width, radius)


def text_at(dx_cellcenter, dz_cellcenter, text, fnt, fill="#222222", anchor="mm"):
    """dx_cellcenter is in cell-center units: cell index + 0.5 -> block center."""
    d.text((X(dx_cellcenter), Z(dz_cellcenter)), text, font=fnt, fill=fill, anchor=anchor, align="center")


# ---------------------------------------------------------------- background
rectc(-HALF, -HALF, HALF, HALF, "#8fae74")            # meadow outside
rectc(-21, -21, 21, 21, "#b4cf97")                    # flattened grass terrace
# subtle 5-block guide grid on the terrace (very faint)
for g in range(-20, 21, 5):
    d.line([X(-21), Z(g), X(22), Z(g)], fill=(0, 0, 0, 16), width=1)
    d.line([X(g), Z(-21), X(g), Z(22)], fill=(0, 0, 0, 16), width=1)

# ---------------------------------------------------------------- plaza
for dx in range(-6, 7):
    for dz in range(-6, 7):
        if dx * dx + dz * dz <= 36:
            cell(dx, dz, "#d9b57b")
d.ellipse([X(0.5) - 6.5 * S, Z(0.5) - 6.5 * S, X(0.5) + 6.5 * S, Z(0.5) + 6.5 * S],
          outline="#bd9455", width=2)

# ---------------------------------------------------------------- well (big 4x4, mouth 2x2)
for dx in range(-2, 2):
    for dz in range(-2, 2):
        if dx in (-1, 0) and dz in (-1, 0):
            continue
        cell(dx, dz, "#8f887b", outline="#6e6a60")
rectc(-1, -1, 0, 0, "#31414d", outline="#5c3f26", width=3)
d.text((X(0.0), Z(0.0)), "井", font=font(19, True), fill="#e8eef2", anchor="mm")

# ---------------------------------------------------------------- yard floor
rectc(-4, 7, 4, 18, "#a9855a", outline="#7a5c39", width=2)


# ---------------------------------------------------------------- roads / houses data
def in_plaza(dx, dz):
    return dx * dx + dz * dz <= 36


for dx in range(-21, 22):
    for dz in (-1, 0, 1):
        if not in_plaza(dx, dz):
            cell(dx, dz, "#bf9258")

houses = [
    dict(name="方形浅穴屋", sub="窄 · 第5栋", x0=-4, x1=4, z0=-16, z1=-8, door=(0, -8), facing=(0, 1), roof="#d2aa5c"),
    dict(name="双室带厅", sub="12×9", x0=-18, x1=-7, z0=-16, z1=-8, door=(-12, -8), facing=(0, 1), roof="#c9a050"),
    dict(name="圆单室", sub="11×11", x0=7, x1=17, z0=-17, z1=-7, door=(12, -7), facing=(0, 1), roof="#d5ae63"),
    dict(name="带厅长屋", sub="11×12", x0=7, x1=17, z0=6, z1=17, door=(12, 6), facing=(0, -1), roof="#c79b49"),
    dict(name="廊屋", sub="13×11", x0=-18, x1=-6, z0=7, z1=17, door=(-12, 7), facing=(0, -1), roof="#d0a856"),
]


def in_house(dx, dz):
    for h in houses:
        if h["x0"] <= dx <= h["x1"] and h["z0"] <= dz <= h["z1"]:
            return True
    return False


# door aprons (coarse dirt, outside house, not on the rammed plaza)
for h in houses:
    dx0, dz0 = h["door"]
    fx, fz = h["facing"]
    for dstep in (1, 2):
        for lat in (-1, 0, 1):
            px = dx0 + fx * dstep + abs(fz) * lat
            pz = dz0 + fz * dstep + abs(fx) * lat
            if in_house(px, pz) or in_plaza(px, pz):
                continue
            cell(px, pz, "#b8976a")

# door lanes to the main road
for h in houses:
    dx0, dz0 = h["door"]
    fx, fz = h["facing"]
    sx, sz = dx0 + fx * 3, dz0 + fz * 3
    if fz != 0:
        step = 1 if sz < 0 else -1 if sz > 0 else 0
        cur = sz
        while True:
            for lx in range(sx - 1, sx + 2):
                if not in_plaza(lx, cur) and not in_house(lx, cur):
                    cell(lx, cur, "#bf9258")
            if cur == 0:
                break
            cur += step
    else:
        step = 1 if sx < 0 else -1 if sx > 0 else 0
        cur = sx
        while True:
            for lz in range(sz - 1, sz + 2):
                if not in_plaza(cur, lz) and not in_house(cur, lz):
                    cell(cur, lz, "#bf9258")
            if cur == 0:
                break
            cur += step

# ---------------------------------------------------------------- walls (east/west gates)
WALL_FILL = "#c79d5c"
WALL_EDGE = "#7a5a33"
for dz in range(-21, 22):
    if abs(dz) <= 2:
        continue
    cell(-21, dz, WALL_FILL, outline=WALL_EDGE)
    cell(21, dz, WALL_FILL, outline=WALL_EDGE)
for dx in range(-21, 22):
    cell(dx, -21, WALL_FILL, outline=WALL_EDGE)
    cell(dx, 21, WALL_FILL, outline=WALL_EDGE)
# 5-wide threshold at the two gates
for dz in range(-2, 3):
    cell(-21, dz, "#bf9258")
    cell(21, dz, "#bf9258")

# ---------------------------------------------------------------- houses
for h in houses:
    d.rounded_rectangle([X(h["x0"]), Z(h["z0"]), X(h["x1"] + 1), Z(h["z1"] + 1)], radius=8,
                        fill=h["roof"], outline="#6a4d2c", width=3)
    # thatch ridge lines
    for line_z in range(h["z0"] + 1, h["z1"], 1):
        pass
    for t in range(1, 6):
        yy = Z(h["z0"]) + (Z(h["z1"] + 1) - Z(h["z0"])) * t / 6.0
        d.line([X(h["x0"]) + 8, yy, X(h["x1"] + 1) - 8, yy], fill=(90, 62, 26, 46), width=2)
    cx_ = (h["x0"] + h["x1"] + 1) / 2.0
    cz_ = (h["z0"] + h["z1"] + 1) / 2.0
    name_y = cz_ - 0.28
    sub_y = cz_ + 0.42
    d.text((X(cx_), Z(name_y)), h["name"], font=f_house, fill="#35240f", anchor="mm")
    d.text((X(cx_), Z(sub_y)), h["sub"], font=f_house_sub, fill="#4d381f", anchor="mm")
    # door arrow on the front edge
    dx0, dz0 = h["door"]
    fx, fz = h["facing"]
    ccx, ccz = X(dx0 + 0.5), Z(dz0 + 0.5)
    bx, bz = ccx + fx * S * 0.55, ccz + fz * S * 0.55
    tx, tz = ccx + fx * S * 1.28, ccz + fz * S * 1.28
    px_, pz_ = -fz, fx  # perpendicular
    d.polygon([(bx + px_ * 8, bz + pz_ * 8), (bx - px_ * 8, bz - pz_ * 8), (tx, tz)],
              fill="#4e3218", outline="#2b1a0b")

# ---------------------------------------------------------------- gatehouses
def gatehouse(sign):
    dmin, dmax = (20, 21) if sign > 0 else (-21, -20)
    # awning +1 overhang, translucent so the road below stays readable
    for dx in range(dmin - 1, dmax + 2):
        for dz in range(-5, 6):
            cell(dx, dz, (214, 166, 84, 105))
    d.rectangle([X(dmin - 1), Z(-5), X(dmax + 2), Z(6)], outline="#8a6a3a", width=2)
    for dx in range(dmin, dmax + 1):
        for dz in range(-4, 5):
            cell(dx, dz, (196, 150, 66, 120))
    for dx in (dmin, dmax):
        for dz in (-3, 3):
            x0, y0 = X(dx) + 4, Z(dz) + 4
            d.rounded_rectangle([x0, y0, x0 + S - 8, y0 + S - 8], radius=5,
                                fill="#5b3c22", outline="#2f1f10", width=2)


gatehouse(-1)
gatehouse(1)

# ---------------------------------------------------------------- yard props
props = [
    ("木", (3, 7), "#7c5330", "#ffffff"),
    ("木", (4, 7), "#7c5330", "#ffffff"),
    ("架", (-3, 8), "#b58b4d", "#2e2110"),
    ("架", (3, 8), "#b58b4d", "#2e2110"),
    ("罐", (-4, 9), "#b5643c", "#ffffff"),
    ("罐", (-3, 9), "#b5643c", "#ffffff"),
    ("筐", (3, 9), "#c9a54d", "#3a2a12"),
    ("筐", (4, 9), "#c9a54d", "#3a2a12"),
    ("轮", (-3, 10), "#9b6a4a", "#ffffff"),
    ("轮", (1, 10), "#9b6a4a", "#ffffff"),
    ("臼", (-3, 12), "#7f7f7a", "#ffffff"),
    ("臼", (0, 12), "#7f7f7a", "#ffffff"),
    ("织", (3, 12), "#8f6b3a", "#ffffff"),
    ("磨", (-3, 13), "#8c8c8c", "#ffffff"),
    ("墩", (0, 13), "#7c5330", "#ffffff"),
    ("罐", (3, 13), "#b5643c", "#ffffff"),
    ("罐", (-4, 14), "#b5643c", "#ffffff"),
    ("窑", (-3, 14), "#b04a2f", "#ffffff"),
    ("窑", (1, 14), "#b04a2f", "#ffffff"),
    ("筐", (3, 14), "#c9a54d", "#3a2a12"),
    ("灰", (4, 14), "#8e8e8e", "#ffffff"),
]
for ch, (dx, dz), col, txt in props:
    x0, y0 = X(dx) + 3, Z(dz) + 3
    d.rounded_rectangle([x0, y0, x0 + S - 6, y0 + S - 6], radius=5, fill=col, outline="#4a3a26", width=1)
    d.text((x0 + (S - 6) / 2, y0 + (S - 6) / 2), ch, font=f_prop, fill=txt, anchor="mm")

# litter dots: ash (grey) / pottery (orange)
for dx, dz in [(-2, 14), (1, 13), (4, 12)]:
    px_, py_ = X(dx + 0.5), Z(dz + 0.5)
    d.ellipse([px_ - 6, py_ - 6, px_ + 6, py_ + 6], fill="#8a8a8a", outline="#4e4e4e", width=1)
for dx, dz in [(-1, 13), (0, 14), (4, 11)]:
    px_, py_ = X(dx + 0.5), Z(dz + 0.5)
    d.ellipse([px_ - 6, py_ - 6, px_ + 6, py_ + 6], fill="#c46a3a", outline="#7a3e1e", width=1)

# storage pits: 4x4 footprint each, center cell carries the oak fence
for (px0, px1, cxcell, czcell, label_x) in [(-4, -1, -3, 16, -2.0), (1, 4, 2, 16, 3.0)]:
    rectc(px0, 15, px1, 18, "#6a4d34", outline="#46321f", width=2)
    # fence square at the centre cell
    fx0, fy0 = X(cxcell) + 9, Z(czcell) + 9
    d.rectangle([fx0, fy0, fx0 + 12, fy0 + 12], fill="#8a5a35", outline="#2f1e10", width=1)
    d.text((X(label_x), Z(17.35)), "窖穴", font=font(15, True), fill="#f0e4cf", anchor="mm")

# ---------------------------------------------------------------- labels on the map margins
# compass
d.text((X(24) - 70, 55), "北", font=font(24, True), fill="#3a2c1c", anchor="mm")
d.line([X(24) - 70, 82, X(24) - 70, 104], fill="#3a2c1c", width=3)
d.polygon([(X(24) - 79, 94), (X(24) - 61, 94), (X(24) - 70, 74)], fill="#3a2c1c")
# gate labels
d.text((X(24) + 22, Z(0.5)), "东门楼", font=font(20, True), fill="#4a3520", anchor="lm")
d.text((X(-23) - 22, Z(0.5)), "西门楼", font=font(20, True), fill="#4a3520", anchor="rm")
# coordinate labels
for g in (-21, -12, -6, 0, 6, 12, 21):
    d.text((X(g + 0.5), Z(24) + 14), str(g), font=f_small, fill="#6a5a45", anchor="mm")
    d.text((X(-23) - 10, Z(g + 0.5)), str(g), font=f_small, fill="#6a5a45", anchor="rm")
d.text((X(0.5), Z(24) + 42), "相对聚落中心的方块坐标（x / z），1 格 = 1 方块", font=f_small, fill="#6a5a45", anchor="mm")

# ---------------------------------------------------------------- title
d.text((56, 24), "夏朝聚落 · 俯视布局草图", font=f_title, fill="#2f2415")
d.text((58, 82), "示例：5 栋房 · 东西各一门 · 第五栋在北 · 工坊院在南侧      1 格 = 1 方块（俯视，不表达高度）",
       font=f_sub, fill="#5a4a35")

# ---------------------------------------------------------------- legend panel
lx = MARGIN_L + MAP + GAP_R
ly = TOP


def swatch(x, y, fill, outline=None, w=S - 8, h=20, radius=3):
    d.rounded_rectangle([x, y, x + w, y + h], radius=radius, fill=fill, outline=outline, width=1 if outline else 0)


d.text((lx, ly), "图例", font=font(25, True), fill="#2f2415")
yy = ly + 46
rows = [
    (WALL_FILL, WALL_EDGE, "围墙：夯土墙 2 格 + 顶盖薄板（高 3，沿 ±21 一圈）"),
    ((214, 166, 84, 150), "#8a6a3a", "门楼：4 根木柱 + 茅草横梁（高 4）+ 顶棚（高 5，向外挑 1）"),
    ("#d9b57b", "#bd9455", "圆形夯土广场（半径 6 格，圆内不铺土路）"),
    ("#31414d", "#5c3f26", "井：位于广场中心；3 栋小聚落用 1×1 小井（本图是 4×4 大井）"),
    ("#bf9258", None, "土路：主路 3 格宽贯穿两门；每栋房门坪外接 3 格宽入户巷"),
    ("#b8976a", None, "门坪：每栋房门前 3×2 粗土（整平到房子地面层）"),
    ("#c9a050", "#6a4d2c", "房屋：7 种模板随机不重复；门一律朝主路（深色箭头）"),
    ("#a9855a", "#7a5c39", "工坊院地面：9×12 粗土面（局部坐标 s=7–18，t=±4）"),
]
for fill, outline, label in rows:
    swatch(lx, yy + 2, fill, outline)
    d.text((lx + 30, yy), label, font=f_leg, fill="#3a2e1e")
    yy += 34

yy += 14
d.text((lx, yy), "工坊院物件（图上的单字方块）", font=f_leg_b, fill="#2f2415")
yy += 38
leg_props = [
    ("架", "#b58b4d", "晾架 ×2"), ("罐", "#b5643c", "储罐 ×4"), ("筐", "#c9a54d", "草筐 ×3"),
    ("轮", "#9b6a4a", "陶轮 ×2"), ("臼", "#7f7f7a", "石臼 ×2"), ("织", "#8f6b3a", "织机 ×1"),
    ("磨", "#8c8c8c", "磨盘 ×1"), ("墩", "#7c5330", "木工墩 ×1"), ("窑", "#b04a2f", "陶窑 ×2"),
    ("灰", "#8e8e8e", "灰堆 ×1"), ("木", "#7c5330", "原木柴堆 ×2"), ("窖", "#6a4d34", "窖穴 ×2"),
]
for i, (ch, col, label) in enumerate(leg_props):
    col_i = i % 2
    row_i = i // 2
    x0 = lx + col_i * 315
    y0 = yy + row_i * 34
    txt_col = "#3a2a12" if ch == "筐" else "#ffffff"
    d.rounded_rectangle([x0, y0, x0 + 24, y0 + 24], radius=4, fill=col, outline="#4a3a26", width=1)
    d.text((x0 + 12, y0 + 12), ch, font=font(14, True), fill=txt_col, anchor="mm")
    d.text((x0 + 32, y0 + 12), label, font=f_leg, fill="#3a2e1e", anchor="lm")
yy += 6 * 34 + 6
d.ellipse([lx + 2, yy + 6, lx + 16, yy + 20], fill="#8a8a8a", outline="#4e4e4e")
d.text((lx + 30, yy), "灰烬撒地", font=f_leg, fill="#3a2e1e")
d.ellipse([lx + 170, yy + 6, lx + 184, yy + 20], fill="#c46a3a", outline="#7a3e1e")
d.text((lx + 198, yy), "陶片撒地", font=f_leg, fill="#3a2e1e")

yy += 48
d.text((lx, yy), "规则与随机性", font=f_leg_b, fill="#2f2415")
yy += 38
notes = [
    "· 本图是 5 栋房、东西门、第五栋在北的示例；实际生成随机。",
    "· 门楼方向二选一：东西门（本图）或南北门（整图整体旋转 90°）。",
    "· 3 栋：四象限随机取 3 栋，用小井，无轴线房；4 栋：四象限各 1 栋。",
    "· 5 栋：窄模板（9 格宽：方形浅穴屋 / 高台屋）轴线房 1 栋，工坊院在其对侧。",
    "· 轴线房的入户路若落进广场圆内就不铺，门坪直接接广场边。",
    "· 占地校验：真实旋转包围盒须在 ±19 内，且离广场圆心 ≥7。",
    "· 整平：±21 台地只接受自然地面，取高度中位数为 baseY；坡差 >3 或夹水放弃。",
    "· 房屋、草席、火塘沿用现有模板；新增的只有组织层（墙/门/广场/路/工坊）。",
    "· 聚落核心扫描半径 16 → 24，外圈住户不漏算；村民 AI 与认领半径不变。",
]
for line in notes:
    d.text((lx, yy), line, font=f_note, fill="#3a2e1e")
    yy += 26

d.text((56, H - 44), "聚落生成草案 · 仅用于确认布局，最终以游戏内效果为准", font=font(15), fill="#8a7a62")

img.save(OUT)
print("saved", OUT)
