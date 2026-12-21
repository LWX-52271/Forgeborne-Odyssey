# -*- coding: utf-8 -*-
"""生成火塘（fire pit）专用贴图：石圈 / 灰坑 / 烧黑木柴，并输出 8 倍预览。

用法: py tools/dev/gen_fire_pit_textures.py
输出: src/main/resources/assets/forgeborneodyssey/textures/block/
        fire_pit_stone.png   野外卵石（灰褐、粗糙面）
        fire_pit_ash.png     灰坑（灰白细灰 + 炭点）
        fire_pit_charred_log.png  烧黑的柴（炭黑木纹）
      tools/dev/_tmp/fire_pit_tex_preview.png （三张并排 8 倍）
"""
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
TEX_DIR = os.path.join(ROOT, "src", "main", "resources", "assets",
                       "forgeborneodyssey", "textures", "block")
OUT_DIR = os.path.join(HERE, "_tmp")

N = 16

# 石料：偏暖的灰
STONE_D = (74, 69, 61)
STONE_M = (102, 96, 86)
STONE_L = (128, 121, 108)
STONE_H = (152, 145, 131)

# 草木灰：冷灰
ASH_D = (84, 81, 75)
ASH_M = (120, 117, 109)
ASH_L = (158, 154, 144)
ASH_H = (186, 182, 172)
ASH_CHAR = (50, 46, 41)

# 烧黑的柴
LOG_D = (34, 29, 25)
LOG_M = (52, 45, 38)
LOG_L = (72, 63, 53)


def clamp(v):
    return max(0, min(255, int(round(v))))


def jitter(color, amount, rng):
    return tuple(clamp(c + rng.uniform(-amount, amount)) for c in color)


def _voronoi_stone(rng, palette, seeds, seam):
    """把 16x16 划分成几块不规则石面：每块一个色调，块与块之间压一道暗缝。"""
    img = Image.new("RGBA", (N, N))
    px = img.load()
    tones = [jitter(rng.choice(palette), 7, rng) for _ in range(seeds)]
    pts = [(rng.uniform(0, N), rng.uniform(0, N)) for _ in range(seeds)]
    for y in range(N):
        for x in range(N):
            d = []
            for i, (sx, sy) in enumerate(pts):
                dx = min(abs(x + 0.5 - sx), N - abs(x + 0.5 - sx))
                dy = min(abs(y + 0.5 - sy), N - abs(y + 0.5 - sy))
                d.append((dx * dx + dy * dy, i))
            d.sort()
            if len(d) > 1 and d[1][0] - d[0][0] < 2.6:
                px[x, y] = jitter(seam, 4, rng) + (255,)
            else:
                px[x, y] = jitter(tones[d[0][1]], 5, rng) + (255,)
    return img


def stone_texture(rng):
    return _voronoi_stone(rng, (STONE_M, STONE_L, STONE_H, STONE_M), 6,
                          (64, 58, 50))


def sooted_stone_texture(rng):
    tones = ((78, 71, 61), (60, 55, 47), (95, 86, 74), (48, 44, 38))
    return _voronoi_stone(rng, tones, 6, (32, 29, 25))


def ash_texture(rng):
    img = Image.new("RGBA", (N, N))
    px = img.load()
    for y in range(N):
        for x in range(N):
            px[x, y] = jitter(rng.choice((ASH_M, ASH_L, ASH_M)), 7, rng) + (255,)
    # 细灰里的亮斑
    for _ in range(26):
        x, y = rng.randrange(N), rng.randrange(N)
        px[x, y] = jitter(ASH_H, 6, rng) + (255,)
    # 炭点与炭块
    for _ in range(22):
        x, y = rng.randrange(N), rng.randrange(N)
        px[x, y] = jitter(ASH_D, 6, rng) + (255,)
    for _ in range(5):
        x = rng.randrange(0, N - 1)
        y = rng.randrange(0, N - 1)
        for yy in range(y, y + 2):
            for xx in range(x, x + 2):
                px[xx, yy] = jitter(ASH_CHAR, 5, rng) + (255,)
    return img


def charred_log_texture(rng):
    img = Image.new("RGBA", (N, N))
    px = img.load()
    # 横向木纹：一行一条纹路，明暗相间
    for y in range(N):
        row_base = rng.choice((LOG_D, LOG_M, LOG_M, LOG_L))
        for x in range(N):
            c = jitter(row_base, 6, rng)
            # 纵向断纹：每隔几列压深一点，像炭化的裂口
            if (x * 5 + y * 3) % 11 == 0:
                c = jitter(LOG_D, 4, rng)
            px[x, y] = c + (255,)
    # 几道顺纹高光
    for _ in range(4):
        y = rng.randrange(N)
        x0 = rng.randrange(0, N - 4)
        for x in range(x0, min(N, x0 + rng.randrange(3, 7))):
            px[x, y] = jitter(LOG_L, 5, rng) + (255,)
    return img


def main():
    os.makedirs(TEX_DIR, exist_ok=True)
    os.makedirs(OUT_DIR, exist_ok=True)
    rng = random.Random(20261125)

    stone = stone_texture(rng)
    ash = ash_texture(rng)
    char = charred_log_texture(rng)

    sooted = sooted_stone_texture(rng)

    outputs = {
        "fire_pit_stone.png": stone,
        "fire_pit_stone_sooted.png": sooted,
        "fire_pit_ash.png": ash,
        "fire_pit_charred_log.png": char,
    }
    for name, img in outputs.items():
        path = os.path.join(TEX_DIR, name)
        img.save(path)
        print("wrote", path)

    scale = 8
    sheet = Image.new("RGBA", (N * 4 * scale + 24, N * scale), (24, 24, 24, 255))
    for i, img in enumerate((stone, sooted, ash, char)):
        big = img.resize((N * scale, N * scale), Image.NEAREST)
        sheet.alpha_composite(big, (i * (N * scale + 8), 0))
    preview = os.path.join(OUT_DIR, "fire_pit_tex_preview.png")
    sheet.save(preview)
    print("wrote", preview)


if __name__ == "__main__":
    main()
