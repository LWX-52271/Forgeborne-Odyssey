"""生成熔融金属流体贴图与陶制锭模贴图。

用法：python tools/dev/gen_molten_textures.py
输出：
  assets/forgeborneodyssey/textures/block/molten_{copper,tin,lead,bronze}_{still,flow}.png
  assets/forgeborneodyssey/textures/block/ceramic_ingot_mold{,_inner,_filled}.png
  assets/forgeborneodyssey/textures/item/greenware_ingot_mold.png
全部 16x16，最近邻可放大。
"""
import os
import random

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BLOCK = os.path.join(ROOT, "src/main/resources/assets/forgeborneodyssey/textures/block")
ITEM = os.path.join(ROOT, "src/main/resources/assets/forgeborneodyssey/textures/item")

S = 16

# 每种熔融金属：深、暗、中、亮、高光
METALS = {
    "molten_copper": ["#6B2A0C", "#9C4213", "#C25C1C", "#E8873A", "#FBC07A"],
    "molten_tin": ["#6E7276", "#9CA0A4", "#C4C8CC", "#E2E6EA", "#FFFFFF"],
    "molten_lead": ["#363A44", "#4E545F", "#666D79", "#8B94A2", "#B6BFCC"],
    "molten_bronze": ["#6A4210", "#94601A", "#B87F25", "#DFA540", "#F6D488"],
}


def hex_rgb(value):
    value = value.lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def molten_still(palette, seed):
    """静态：几道横向的亮暗波纹，像一汪没过动静的金属。"""
    rnd = random.Random(seed)
    dark, dim, mid, light, glow = [hex_rgb(c) for c in palette]
    img = Image.new("RGBA", (S, S))
    px = img.load()
    for y in range(S):
        # 一条缓慢起伏的波，决定这一行整体偏亮还是偏暗
        wave = (y * 3 + seed) % 16
        for x in range(S):
            band = (x + y // 3) % 8
            if band == 0:
                col = light
            elif band == 1:
                col = mid
            elif band in (5, 6):
                col = dim
            else:
                col = mid if wave % 4 else light
            if rnd.random() < 0.12:
                col = light if rnd.random() < 0.5 else dim
            px[x, y] = col
    return img


def molten_flow(palette, seed):
    """流动：斜向的亮条纹，看起来在朝右下淌。"""
    rnd = random.Random(seed + 77)
    dark, dim, mid, light, glow = [hex_rgb(c) for c in palette]
    img = Image.new("RGBA", (S, S))
    px = img.load()
    for y in range(S):
        for x in range(S):
            d = (x + y * 2) % 10
            if d < 2:
                col = glow
            elif d < 4:
                col = light
            elif d < 8:
                col = mid
            else:
                col = dim
            if rnd.random() < 0.15:
                col = light if rnd.random() < 0.45 else dark
            px[x, y] = col
    return img


def ceramic_body(palette, seed, inner=False):
    """陶体：红陶底色 + 颗粒。inner=True 是模腔内部，压暗一档。"""
    rnd = random.Random(seed)
    dark, dim, mid, light = [hex_rgb(c) for c in palette]
    img = Image.new("RGBA", (S, S))
    px = img.load()
    for y in range(S):
        for x in range(S):
            r = rnd.random()
            if inner:
                col = dark if r < 0.55 else dim
            else:
                col = mid if r < 0.55 else (light if r < 0.8 else dim)
            if rnd.random() < 0.06:
                col = dark if not inner else dim
            px[x, y] = col
    return img


def filled_surface(palette, seed):
    """模腔里凝着的一层金属：中心亮、边上暗。"""
    rnd = random.Random(seed)
    dark, dim, mid, light, glow = [hex_rgb(c) for c in palette]
    img = Image.new("RGBA", (S, S))
    px = img.load()
    cx = cy = (S - 1) / 2
    for y in range(S):
        for x in range(S):
            dist = max(abs(x - cx), abs(y - cy)) / (S / 2)
            col = glow if dist < 0.25 else light if dist < 0.5 else mid if dist < 0.75 else dim
            if rnd.random() < 0.1:
                col = light if dist < 0.6 else dark
            px[x, y] = col
    return img


def greenware_mold_icon():
    """生坯锭模的物品图：一只浅浅的方盘，四边略高，未烧的土褐色。"""
    outline = hex_rgb("#3C2C1F")
    dark = hex_rgb("#684432")
    mid = hex_rgb("#8B6755")
    light = hex_rgb("#C58D76")
    hi = hex_rgb("#DBA67D")
    img = Image.new("RGBA", (S, S))
    px = img.load()

    # 盘口：从 y=5 到 y=11 的平行四边形
    for y in range(5, 12):
        shift = 0 if y < 8 else 0
        for x in range(2, 14):
            px[x, y + shift - (0 if y < 8 else 0)] = mid
    # 上沿高光
    for x in range(3, 13):
        px[x, 4] = hi
        px[x, 5] = light
    # 左右两侧厚度
    for y in range(6, 12):
        px[2, y] = dark
        px[13, y] = dark
        px[3, y] = mid
    # 盘底
    for y in range(9, 13):
        for x in range(4, 13):
            px[x, y] = dark
    for x in range(4, 13):
        px[x, 13] = outline
    # 外轮廓描一遍，免得糊成一片
    for x in range(2, 14):
        px[x, 3] = outline
        px[x, 14] = outline
    for y in range(3, 15):
        px[1, y] = outline
        px[14, y] = outline
    return img


def save(img, directory, name):
    os.makedirs(directory, exist_ok=True)
    path = os.path.join(directory, name + ".png")
    img.save(path)
    print("wrote", path)


def main():
    for seed, (name, palette) in enumerate(METALS.items()):
        save(molten_still(palette, seed), BLOCK, name + "_still")
        save(molten_flow(palette, seed), BLOCK, name + "_flow")

    ceramic = ["#743A00", "#904C06", "#B25A0E", "#D0741B"]
    save(ceramic_body(ceramic, 1), BLOCK, "ceramic_ingot_mold")
    save(ceramic_body(ceramic, 2, inner=True), BLOCK, "ceramic_ingot_mold_inner")
    save(filled_surface(METALS["molten_bronze"], 3), BLOCK, "ceramic_ingot_mold_filled")
    save(greenware_mold_icon(), ITEM, "greenware_ingot_mold")


if __name__ == "__main__":
    main()
