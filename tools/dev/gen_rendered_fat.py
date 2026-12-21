# -*- coding: utf-8 -*-
"""生成 16x16 的「脂油」物品贴图（rendered_fat.png）。

思路：生脂是一坨淡奶油色的软块；脂油熬过之后凝成一块硬脂方糕，
用等轴测的斜切方糕（顶面带光泽、两个侧面偏黄/偏暗）把两者在 16px 上区分开。
纯像素绘制，不做抗锯齿，与项目其它物品贴图风格一致。

用法：python tools/dev/gen_rendered_fat.py
输出：src/main/resources/assets/forgeborneodyssey/textures/item/rendered_fat.png
"""
import os

from PIL import Image

W = H = 16

# ---- 颜色 ---------------------------------------------------------------
TOP = (0xEF, 0xDD, 0xAE)        # 顶面：凝脂
TOP_SHEEN = (0xFA, 0xEE, 0xCB)  # 顶面高光
TOP_CREASE = (0xE3, 0xCE, 0xA1)  # 顶面与侧面交界的折痕
LEFT = (0xE2, 0xCD, 0x9D)       # 前左面
LEFT_DARK = (0xD0, 0xB7, 0x84)  # 前左面底部阴影
RIGHT = (0xC0, 0xA7, 0x74)      # 前右面
RIGHT_DARK = (0xAE, 0x94, 0x62)
RIM = (0xA9, 0x8F, 0x5C)        # 轮廓（深棕黄，不用黑）

# 等轴测方糕：顶面菱形 + 两个侧面，厚度 4px
T = (8, 1)
R = (14, 5)
B = (8, 9)
L = (2, 5)
L2 = (2, 9)
B2 = (8, 13)
R2 = (14, 9)


def in_polygon(px, py, poly):
    """射线法判断像素中心 (px+0.5, py+0.5) 是否在多边形内。"""
    x, y = px + 0.5, py + 0.5
    inside = False
    n = len(poly)
    for i in range(n):
        x1, y1 = poly[i]
        x2, y2 = poly[(i + 1) % n]
        if (y1 > y) != (y2 > y):
            xin = x1 + (y - y1) * (x2 - x1) / (y2 - y1)
            if x < xin:
                inside = not inside
    return inside


def mask_of(poly):
    return {(x, y) for y in range(H) for x in range(W) if in_polygon(x, y, poly)}


top = mask_of([T, R, B, L])
left = mask_of([L, B, B2, L2])
right = mask_of([B, R, R2, B2])
body = top | left | right

img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
px = img.load()

for (x, y) in left:
    px[x, y] = LEFT + (255,)
for (x, y) in right:
    px[x, y] = RIGHT + (255,)
for (x, y) in top:
    px[x, y] = TOP + (255,)


def neighbors4(x, y):
    return [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]


def erode(region, steps):
    cur = set(region)
    for _ in range(steps):
        cur = {p for p in cur if all(q in region for q in neighbors4(*p))}
    return cur


# 顶面高光：向内收 3px 的内菱形，只比整面亮一档（油脂的油光，不要烧成白块）
sheen = erode(top, 3)
for (x, y) in sheen:
    px[x, y] = TOP_SHEEN + (255,)

# 侧面下缘加深，做出体积感
for (x, y) in left:
    if (x, y + 2) not in left:
        px[x, y] = LEFT_DARK + (255,)
for (x, y) in right:
    if (x, y + 2) not in right:
        px[x, y] = RIGHT_DARK + (255,)

# 顶面与侧面的折痕
for (x, y) in top:
    if (x, y + 1) in left or (x, y + 1) in right:
        px[x, y] = TOP_CREASE + (255,)

# 轮廓：只压最下缘一圈（项目里其它物品贴图不描黑边，只靠明暗立体积）
for (x, y) in body:
    if (x, y + 1) not in body:
        px[x, y] = RIM + (255,)

out = os.path.join(
    os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))),
    "src", "main", "resources", "assets", "forgeborneodyssey", "textures", "item",
    "rendered_fat.png",
)
img.save(out)
print("written", out)
