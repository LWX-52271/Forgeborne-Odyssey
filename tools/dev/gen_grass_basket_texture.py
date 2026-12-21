"""草编篮方块贴图生成器。

输出（16x16，全部 RGBA）：
  textures/block/grass_basket_side.png    侧壁：横向草茎上下交错编织
  textures/block/grass_basket_rim.png     篮口：三股草绳绞成的边圈
  textures/block/grass_basket_bottom.png  篮底：四方格平纹

配色取自干草绳：亮 #E2D2A0 / 主 #D0BD85 / 中 #B09B60 / 暗 #8A7544 / 缝 #5C4C28
同一套色在三个文件里复用，避免拼在一起色温不一致。

用法：py tools/dev/gen_grass_basket_texture.py
"""
import os
import random

from PIL import Image

W = H = 16
OUT = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey",
                   "textures", "block")

HILIGHT = (226, 210, 160)
LIGHT = (208, 189, 133)
MID = (176, 155, 96)
DARK = (138, 117, 68)
SEAM = (92, 76, 40)


def jitter(color, rng, amount=7):
    d = rng.randint(-amount, amount)
    return tuple(max(0, min(255, c + d)) for c in color)


def side():
    """横向草茎，每 2px 一层，相邻层错位 2px，模拟一上一下的编织。"""
    img = Image.new("RGBA", (W, H))
    px = img.load()
    rng = random.Random(20261125)
    for y in range(H):
        row = y // 2
        local_y = y % 2
        for x in range(W):
            strand = (x + (row % 2) * 2) // 4
            over = strand % 2 == 0
            if over:
                color = HILIGHT if local_y == 0 else LIGHT
            else:
                color = DARK if local_y == 0 else MID
            px[x, y] = jitter(color, rng, 3) + (255,)
    return img


def rim():
    """三股绞绳：整张都是斜向绞纹，篮口一圈直接铺满。"""
    img = Image.new("RGBA", (W, H))
    px = img.load()
    rng = random.Random(77)
    for y in range(H):
        for x in range(W):
            # 三股绞绳：沿对角线循环的宽 3px 绳股，股间压一道暗缝
            twist = (x + y) % 6
            if twist == 0:
                color = SEAM
            elif twist <= 2:
                color = HILIGHT if twist == 1 else LIGHT
            elif twist <= 4:
                color = MID
            else:
                color = DARK
            px[x, y] = jitter(color, rng, 3) + (255,)
    return img


def bottom():
    """平纹：4x4 方格交错，缝里压暗。"""
    img = Image.new("RGBA", (W, H))
    px = img.load()
    rng = random.Random(9001)
    for y in range(H):
        for x in range(W):
            cx, cy = x // 4, y // 4
            if x % 4 == 3 or y % 4 == 3:
                color = SEAM
            elif (cx + cy) % 2 == 0:
                color = HILIGHT if (x % 4 == 0 and y % 4 == 0) else LIGHT
            else:
                color = DARK if (x % 4 == 0 or y % 4 == 0) else MID
            px[x, y] = jitter(color, rng, 6) + (255,)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (("grass_basket_side", side),
                     ("grass_basket_rim", rim),
                     ("grass_basket_bottom", bottom)):
        path = os.path.join(OUT, name + ".png")
        fn().save(path)
        print("wrote", path)


if __name__ == "__main__":
    main()
