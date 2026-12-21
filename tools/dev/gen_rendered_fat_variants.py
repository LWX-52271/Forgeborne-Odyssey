# -*- coding: utf-8 -*-
"""脂油贴图候选稿：生成 3 联对比图（现有动物脂肪 | 方案1 等轴测脂糕 | 方案2 油光软块）。

只写 tools/dev/tmp/fat_variants.png，不动游戏资源；
选定方案后再用 gen_rendered_fat.py 正式输出 16px 贴图。

用法：python tools/dev/gen_rendered_fat_variants.py
"""
import os

from PIL import Image, ImageDraw

W = H = 16
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

# ---------------- 方案1：等轴测脂糕（已在游戏资源里） ----------------
v1 = Image.open(os.path.join(ROOT, "src", "main", "resources", "assets",
                             "forgeborneodyssey", "textures", "item", "rendered_fat.png")).convert("RGBA")

# ---------------- 方案2：油光软块 ----------------
BASE = (0xF3, 0xE4, 0xB4)
HI = (0xFF, 0xF9, 0xE0)
MID = (0xEB, 0xD8, 0xA0)
SH = (0xD5, 0xBC, 0x84)
RIM = (0xB9, 0xA0, 0x6C)

ROWS = {
    3: (6, 9), 4: (5, 10), 5: (4, 11), 6: (4, 12), 7: (3, 12),
    8: (3, 13), 9: (3, 13), 10: (4, 12), 11: (4, 12), 12: (5, 11), 13: (7, 10),
}

v2 = Image.new("RGBA", (W, H), (0, 0, 0, 0))
px = v2.load()
cells = set()
for y, (a, b) in ROWS.items():
    for x in range(a, b + 1):
        cells.add((x, y))

for (x, y) in cells:
    d = (x - 8) + (y - 8)          # 左上为负
    if d <= -5:
        c = HI
    elif d <= -2:
        c = BASE
    elif d <= 2:
        c = MID
    else:
        c = SH
    px[x, y] = c + (255,)

# 顶部一点高光反光
for p in [(7, 4), (8, 4), (6, 5)]:
    if p in cells:
        px[p] = (0xFF, 0xF7, 0xDB, 255)

# 底部两道折痕，做出软塌感
for (x, y) in [(6, 11), (7, 11), (9, 12), (8, 12)]:
    if (x, y) in cells:
        px[x, y] = SH + (255,)

for (x, y) in cells:
    n4 = [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]
    if any(q not in cells for q in n4):
        px[x, y] = RIM + (255,)

# ---------------- 三联图 ----------------
existing = Image.open(os.path.join(ROOT, "src", "main", "resources", "assets",
                                   "forgeborneodyssey", "textures", "item", "animal_fat.png")).convert("RGBA")

SCALE, PAD = 8, 8
sheet = Image.new("RGBA", (3 * W * SCALE + 4 * PAD, H * SCALE + 2 * PAD), (0x2B, 0x2B, 0x2B, 255))
for i, im in enumerate([existing, v1, v2]):
    x = PAD + i * (W * SCALE + PAD)
    sheet.alpha_composite(im.resize((W * SCALE, H * SCALE), Image.NEAREST), (x, PAD))

out = os.path.join(ROOT, "tools", "dev", "tmp", "fat_variants.png")
os.makedirs(os.path.dirname(out), exist_ok=True)
sheet.save(out)
print("written", out)
