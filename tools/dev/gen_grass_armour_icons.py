# -*- coding: utf-8 -*-
"""草甲三件的物品图标（16x16 手绘风）。

以前这三件走 Blockbench 的 3D 物品模型（caobianmao / caobianyi / caobianku 三张 UV 图册），
背包里看到的是缩小的立体块面。这里改成平面手绘风图标：先按 ASCII 草图定剪影与明暗，
再做四步后期——逐像素暖色噪声、边缘压暗、左上边缘提亮作受光、斜向草编纹理叠加，
所以看上去是「画出来的一顶草帽/一件草衣/一条草裤」，不是一块填色的矩形。

用法（本机 python 不在 PATH，用 py）：
    py tools/dev/gen_grass_armour_icons.py

产物：
    src/main/resources/assets/forgeborneodyssey/textures/item/grass_helmet.png
    src/main/resources/assets/forgeborneodyssey/textures/item/grass_chestplate.png
    src/main/resources/assets/forgeborneodyssey/textures/item/grass_leggings.png
    tools/dev/tmp/grass_armour_icons_preview.png   (x10 放大预览，不进仓库)
"""

import os
import struct
import zlib

SIZE = 16
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ITEM_DIR = os.path.join(ROOT, "src", "main", "resources",
                        "assets", "forgeborneodyssey", "textures", "item")
TMP_DIR = os.path.join(ROOT, "tools", "dev", "tmp")

# 稻草色阶：1 最暗（背光/缝隙），4 最亮（受光面）
STRAW = {
    "1": (0x6b, 0x50, 0x22),
    "2": (0x93, 0x71, 0x2d),
    "3": (0xb8, 0x93, 0x41),
    "4": (0xd9, 0xb9, 0x64),
}
RIM = (0xf2, 0xdf, 0xa0)      # 左上受光的亮边
ROPE = (0x86, 0x63, 0x2c)     # 草绳（腰带、系带）

# ---------------------------------------------------------------- ASCII 草图
# 每行写左半边 8 格，右半边自动镜像——剪影一定对称，只让明暗左右不同（光从左上来）。
#  '.' 透明   '1'~'4' 稻草色阶（1 最暗）   'r' 草绳
HELMET = [
    "........",
    ".......1",
    "......14",
    ".....144",
    ".....134",
    "....1334",
    "....1333",
    "...13333",
    "...13333",
    ".1133334",
    ".1222222",
    "..111111",
    "........",
    "........",
    "........",
    "........",
]

CHESTPLATE = [
    "........",
    "....111.",
    "...14444",
    "..144344",
    ".1444444",
    ".1443344",
    ".1444444",
    ".1443344",
    ".1443444",
    ".1443333",
    "..144333",
    "..111111",
    "........",
    "........",
    "........",
    "........",
]

LEGGINGS = [
    "........",
    "..111111",
    ".1444444",
    ".1rrrrrr",
    ".1444444",
    ".1444444",
    "..14444.",
    "..14444.",
    "..14444.",
    "..14444.",
    "..14434.",
    "..13334.",
    "..12234.",
    "...1111.",
    "........",
    "........",
]

ICONS = [
    ("grass_helmet", HELMET),
    ("grass_chestplate", CHESTPLATE),
    ("grass_leggings", LEGGINGS),
]


def noise(x, y, salt):
    """确定性伪随机 0..1，保证每次生成结果一致（图标不该随运行变化）。"""
    n = (x * 7919 + y * 104729 + salt * 1543 + 11) & 0x7FFFFFFF
    n ^= n >> 7
    n = (n * 2654435761) & 0x7FFFFFFF
    return (n % 10000) / 10000.0


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def scale(c, f):
    return tuple(max(0, min(255, int(round(v * f)))) for v in c)


def build(rows, name):
    grid = [[None] * SIZE for _ in range(SIZE)]
    for y, half in enumerate(rows):
        assert len(half) == 8, "%s 第 %d 行左半边不是 8 格：%r" % (name, y, half)
        row = half + half[::-1]
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            base = ROPE if ch == "r" else STRAW[ch]
            grid[y][x] = (base, ch)

    out = [[(0, 0, 0, 0)] * SIZE for _ in range(SIZE)]

    for y in range(SIZE):
        for x in range(SIZE):
            cell = grid[y][x]
            if cell is None:
                continue
            base, ch = cell
            color = base

            # 1) 逐像素暖色噪声：同一色阶里也有明暗起伏，避免塑料感的平涂
            f = 1.0 + (noise(x, y, 1) - 0.5) * 0.10
            color = scale(color, f)

            # 2) 草编斜纹：隔 4 格一对“暗筋 / 亮筋”，整幅形成斜向编织的节奏
            if ch != "r":
                d = (x - y) % 4
                if d == 0 and ch in "34":
                    color = mix(color, STRAW["2"], 0.34)
                elif d == 2 and ch in "34":
                    color = mix(color, RIM, 0.22)

            # 3) 边缘压暗：贴着透明的像素收一道暗边，代替生硬的黑描边
            nbrs = ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1))
            if any(not (0 <= nx < SIZE and 0 <= ny < SIZE) or grid[ny][nx] is None
                   for nx, ny in nbrs):
                color = scale(color, 0.74)

            # 4) 左上受光：上边或左上边贴着透明的像素提亮，拉出体积
            up = grid[y - 1][x] if y > 0 else None
            ul = grid[y - 1][x - 1] if (y > 0 and x > 0) else None
            if up is None or ul is None:
                color = mix(color, RIM, 0.55)

            out[y][x] = (color[0], color[1], color[2], 255)

    return out


def write_png(path, pixels):
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for px in row:
            raw.extend(px)

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as fh:
        fh.write(png)


def main():
    os.makedirs(TMP_DIR, exist_ok=True)
    written = []
    for name, rows in ICONS:
        pixels = build(rows, name)
        path = os.path.join(ITEM_DIR, name + ".png")
        write_png(path, pixels)
        written.append((name, os.path.getsize(path)))
        print("wrote %s (%d bytes)" % (os.path.relpath(path, ROOT), os.path.getsize(path)))

    # 预览：三张并排 x10
    try:
        from PIL import Image
        sheet = Image.new("RGBA", (SIZE * 3 * 10 + 20, SIZE * 10), (28, 28, 32, 255))
        for i, (name, _rows) in enumerate(ICONS):
            im = Image.open(os.path.join(ITEM_DIR, name + ".png")).convert("RGBA")
            im = im.resize((SIZE * 10, SIZE * 10), Image.NEAREST)
            sheet.paste(im, (i * (SIZE * 10 + 10), 0), im)
        preview = os.path.join(TMP_DIR, "grass_armour_icons_preview.png")
        sheet.save(preview)
        print("preview %s" % os.path.relpath(preview, ROOT))
    except ImportError:
        print("PIL 不可用，跳过预览")

    for name, size in written:
        if size > 2000:
            print("注意：%s 体积 %d 字节，可能噪声过重" % (name, size))


if __name__ == "__main__":
    main()
