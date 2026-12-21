"""泥土块 / 沙堆贴图生成（16x16，纯 stdlib：zlib + struct）。

生成六张物品贴图：小块泥土、泥土块、大块泥土、小堆沙子、沙子堆、大堆沙子。
运行：py tools/dev/gen_dirt_textures.py
预览：py tools/dev/preview_m31_textures.py dirt_chunk sand_chunk dirt_chunk_large sand_chunk_large
"""
import math
import os
import random
import struct
import zlib

OUT = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey",
                   "textures", "item")
S = 16

# 干土色带：暗轮廓 / 背光 / 中间调 / 受光 / 高光
DIRT = {
    "d": (0x33, 0x24, 0x1A, 255),
    "m": (0x5E, 0x42, 0x30, 255),
    "b": (0x7A, 0x56, 0x38, 255),
    "l": (0x93, 0x69, 0x4A, 255),
    "h": (0xAD, 0x81, 0x60, 255),
}
EMPTY = (0, 0, 0, 0)
LIGHT = (-0.55, -0.84)

# 沙色带：比土亮、比土黄，颗粒更细
SAND = {
    "d": (0x6B, 0x5A, 0x38, 255),
    "m": (0x9C, 0x8A, 0x5C, 255),
    "b": (0xC6, 0xB2, 0x7C, 255),
    "l": (0xDC, 0xC8, 0x94, 255),
    "h": (0xEF, 0xE0, 0xB4, 255),
}

# 红沙色带：氧化铁把颗粒染红，比普通沙暗一股、红一股
SAND_RED = {
    "d": (0x7A, 0x3A, 0x22, 255),
    "m": (0xA8, 0x5B, 0x38, 255),
    "b": (0xC7, 0x7A, 0x4E, 255),
    "l": (0xDB, 0x96, 0x68, 255),
    "h": (0xEF, 0xB4, 0x8C, 255),
}

# 细砂色带：碾过、洗过的石英砂，比沙堆白一度，接近原版石英的浅色
SAND_FINE = {
    "d": (0x7A, 0x66, 0x42, 255),
    "m": (0xB5, 0xA9, 0x8A, 255),
    "b": (0xD3, 0xC4, 0xA2, 255),
    "l": (0xE6, 0xDB, 0xC0, 255),
    "h": (0xF4, 0xEF, 0xDC, 255),
}

# 黄土色带：与 block/loess.png 用同一组，粉砂的淡黄
LOESS = {
    "d": (0x8E, 0x71, 0x46, 255),
    "m": (0xB2, 0x93, 0x5E, 255),
    "b": (0xC6, 0xA9, 0x74, 255),
    "l": (0xD8, 0xBF, 0x8C, 255),
    "h": (0xE6, 0xD2, 0xA6, 255),
}


def blank():
    return [[EMPTY for _ in range(S)] for _ in range(S)]


def put(px, x, y, color):
    if 0 <= x < S and 0 <= y < S:
        px[y][x] = color


def shade(t, pal=DIRT):
    if t > 0.88:
        return pal["h"]
    if t > 0.66:
        return pal["l"]
    if t > 0.40:
        return pal["b"]
    return pal["m"]


def clod(px, cx, cy, rx, ry, seed, pal=DIRT, grain=0.12, bite=0.30):
    """一堆散料：椭圆为底，边缘按固定随机数咬出缺口，别画成光滑的蛋。"""
    rng = random.Random(seed)
    jag = {}
    for y in range(S):
        for x in range(S):
            dx = (x + 0.5 - cx) / rx
            dy = (y + 0.5 - cy) / ry
            r2 = dx * dx + dy * dy
            if r2 > 1.0:
                continue
            # 边缘 25% 的格子随机咬掉，做出土块的不规则轮廓
            if r2 > 0.78 and rng.random() < bite:
                continue
            nz = math.sqrt(max(0.0, 1.0 - r2))
            t = 0.5 + 0.5 * (dx * LIGHT[0] + dy * LIGHT[1]) * 0.9 + nz * 0.25
            # 土粒子的明暗斑：没有这一步就是一块光滑的石头
            t += rng.uniform(-grain, grain)
            put(px, x, y, shade(t, pal))


def speckle(px, seed, count, color):
    """几颗小石子/土粒，让表面不空。"""
    rng = random.Random(seed)
    for _ in range(count):
        x = rng.randrange(2, S - 2)
        y = rng.randrange(2, S - 2)
        if px[y][x] is not EMPTY:
            put(px, x, y, color)


def outline(px, pal=DIRT):
    """外轮廓压一圈暗色，跟原版物品贴图一个习惯。"""
    marks = []
    for y in range(S):
        for x in range(S):
            if px[y][x] is EMPTY:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < S and 0 <= ny < S and px[ny][nx] is EMPTY:
                    marks.append((nx, ny))
    for x, y in marks:
        put(px, x, y, pal["d"])


def write_png(path, px):
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in px)

    def chunk(tag, data):
        c = struct.pack(">I", len(data)) + tag + data
        return c + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", S, S, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as fh:
        fh.write(png)


def tex_chunk_small():
    px = blank()
    clod(px, 8.0, 9.4, 3.4, 3.0, 11)
    speckle(px, 12, 3, DIRT["m"])
    outline(px)
    put(px, 11, 12, DIRT["b"])
    return px


def tex_chunk():
    px = blank()
    clod(px, 8.0, 9.0, 5.0, 4.2, 23)
    speckle(px, 24, 6, DIRT["m"])
    speckle(px, 25, 3, DIRT["h"])
    # 一道土缝
    put(px, 6, 8, DIRT["d"])
    put(px, 7, 9, DIRT["d"])
    outline(px)
    put(px, 3, 13, DIRT["m"])
    put(px, 12, 13, DIRT["b"])
    return px


def tex_chunk_large():
    px = blank()
    clod(px, 8.0, 8.6, 6.6, 5.6, 37)
    speckle(px, 38, 8, DIRT["m"])
    speckle(px, 39, 4, DIRT["h"])
    # 两道土缝，大块才看得见裂
    put(px, 5, 7, DIRT["d"])
    put(px, 6, 8, DIRT["d"])
    put(px, 10, 11, DIRT["d"])
    put(px, 11, 12, DIRT["d"])
    outline(px)
    put(px, 2, 13, DIRT["m"])
    put(px, 13, 14, DIRT["b"])
    return px


def tex_sand_small():
    px = blank()
    # 沙堆：比土块更扁、更散，颗粒更细（grain 更大、咬口更凶）
    clod(px, 8.0, 10.0, 3.8, 2.4, 51, SAND, 0.16, 0.36)
    speckle(px, 52, 5, SAND["h"])
    outline(px, SAND)
    put(px, 11, 13, SAND["b"])
    return px


def tex_sand():
    px = blank()
    clod(px, 8.0, 9.8, 5.4, 3.4, 63, SAND, 0.16, 0.36)
    speckle(px, 64, 9, SAND["h"])
    speckle(px, 65, 4, SAND["m"])
    outline(px, SAND)
    put(px, 3, 13, SAND["b"])
    put(px, 12, 13, SAND["m"])
    return px


def tex_sand_large():
    px = blank()
    clod(px, 8.0, 9.4, 6.8, 4.4, 75, SAND, 0.16, 0.36)
    speckle(px, 76, 12, SAND["h"])
    speckle(px, 77, 5, SAND["m"])
    outline(px, SAND)
    put(px, 2, 13, SAND["b"])
    put(px, 13, 14, SAND["m"])
    put(px, 1, 14, SAND["h"])
    return px


def tex_red_sand_small():
    px = blank()
    clod(px, 8.0, 10.0, 3.8, 2.4, 81, SAND_RED, 0.16, 0.36)
    speckle(px, 82, 5, SAND_RED["h"])
    outline(px, SAND_RED)
    put(px, 11, 13, SAND_RED["b"])
    return px


def tex_red_sand():
    px = blank()
    clod(px, 8.0, 9.8, 5.4, 3.4, 91, SAND_RED, 0.16, 0.36)
    speckle(px, 92, 9, SAND_RED["h"])
    speckle(px, 93, 4, SAND_RED["m"])
    outline(px, SAND_RED)
    put(px, 3, 13, SAND_RED["b"])
    put(px, 12, 13, SAND_RED["m"])
    return px


def tex_red_sand_large():
    px = blank()
    clod(px, 8.0, 9.4, 6.8, 4.4, 101, SAND_RED, 0.16, 0.36)
    speckle(px, 102, 12, SAND_RED["h"])
    speckle(px, 103, 5, SAND_RED["m"])
    outline(px, SAND_RED)
    put(px, 2, 13, SAND_RED["b"])
    put(px, 13, 14, SAND_RED["m"])
    put(px, 1, 14, SAND_RED["h"])
    return px


def tex_loess_small():
    px = blank()
    # 黄土：比沙堆更实、比土块更黄，边缘没那么碎
    clod(px, 8.0, 9.8, 3.5, 2.8, 111, LOESS, 0.14, 0.30)
    speckle(px, 112, 5, LOESS["h"])
    outline(px, LOESS)
    put(px, 11, 13, LOESS["b"])
    return px


def tex_loess():
    px = blank()
    clod(px, 8.0, 9.4, 5.2, 4.0, 121, LOESS, 0.14, 0.30)
    speckle(px, 122, 8, LOESS["h"])
    speckle(px, 123, 3, LOESS["m"])
    outline(px, LOESS)
    put(px, 3, 13, LOESS["b"])
    put(px, 12, 13, LOESS["m"])
    return px


def tex_silt_fines():
    px = blank()
    # 高粉砂：一小撮极细的粉，堆得低平、颗粒细到几乎看不出沙粒
    clod(px, 8.0, 10.2, 5.6, 2.8, 141, LOESS, 0.10, 0.22)
    speckle(px, 142, 10, LOESS["h"])
    speckle(px, 143, 5, LOESS["m"])
    outline(px, LOESS)
    # 顶上一点发白的高光：淘洗澄出来的细料，比原土干净
    for x, y in ((6, 9), (7, 8), (9, 8), (10, 9)):
        put(px, x, y, LOESS["h"])
    put(px, 2, 12, LOESS["b"])
    put(px, 13, 12, LOESS["b"])
    return px


def tex_fine_sand():
    px = blank()
    # 细砂：碾过的沙，堆得比沙堆低、铺得比沙堆宽，看不出大颗粒
    clod(px, 8.0, 10.0, 6.0, 2.6, 151, SAND_FINE, 0.08, 0.16)
    speckle(px, 152, 14, SAND_FINE["h"])
    speckle(px, 153, 6, SAND_FINE["m"])
    outline(px, SAND_FINE)
    # 面上撒开的一层浮砂：碾细之后散得开
    put(px, 3, 11, SAND_FINE["h"])
    put(px, 12, 11, SAND_FINE["h"])
    put(px, 2, 12, SAND_FINE["b"])
    put(px, 13, 12, SAND_FINE["b"])
    return px


def tex_loess_large():
    px = blank()
    clod(px, 8.0, 9.0, 6.6, 5.2, 131, LOESS, 0.14, 0.30)
    speckle(px, 132, 11, LOESS["h"])
    speckle(px, 133, 4, LOESS["m"])
    outline(px, LOESS)
    put(px, 2, 13, LOESS["b"])
    put(px, 13, 14, LOESS["m"])
    put(px, 1, 14, LOESS["h"])
    return px


TEXTURES = {
    "dirt_chunk_small": tex_chunk_small,
    "dirt_chunk": tex_chunk,
    "dirt_chunk_large": tex_chunk_large,
    "sand_chunk_small": tex_sand_small,
    "sand_chunk": tex_sand,
    "sand_chunk_large": tex_sand_large,
    "red_sand_chunk_small": tex_red_sand_small,
    "red_sand_chunk": tex_red_sand,
    "red_sand_chunk_large": tex_red_sand_large,
    "loess_chunk_small": tex_loess_small,
    "loess_chunk": tex_loess,
    "loess_chunk_large": tex_loess_large,
    "silt_fines": tex_silt_fines,
    "fine_sand": tex_fine_sand,
}


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in TEXTURES.items():
        path = os.path.join(OUT, name + ".png")
        write_png(path, fn())
        print("wrote", path)


if __name__ == "__main__":
    main()
