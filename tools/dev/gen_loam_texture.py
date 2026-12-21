"""范料（mold_clay）贴图：泥饼掺砂与灰，16x16。

沿用 tools/dev/gen_m31_textures.py 的纯标准库写法（zlib + struct 直接写 PNG）。
用法：py tools/dev/gen_loam_texture.py
"""

import struct
import zlib

S = 16
OUT = "src/main/resources/assets/forgeborneodyssey/textures/item/mold_clay.png"

# 泥偏灰黄，掺砂后比混合泥坯浅、比沙暗
DARK = (0x64, 0x54, 0x40, 255)
MID = (0x94, 0x80, 0x64, 255)
BODY = (0xBB, 0xA6, 0x85, 255)
LIGHT = (0xD2, 0xBF, 0x9C, 255)
HIGH = (0xE6, 0xD8, 0xB8, 255)
SAND = (0xEA, 0xE2, 0xCE, 255)
ASH = (0x7C, 0x77, 0x70, 255)

EMPTY = (0, 0, 0, 0)


def blank():
    return [[EMPTY for _ in range(S)] for _ in range(S)]


def put(px, x, y, color):
    if 0 <= x < S and 0 <= y < S:
        px[y][x] = color


def write_png(path, px):
    raw = b""
    for row in px:
        raw += b"\x00"
        for r, g, b, a in row:
            raw += bytes((r, g, b, a))

    def chunk(tag, data):
        payload = tag + data
        return struct.pack(">I", len(data)) + payload + struct.pack(">I", zlib.crc32(payload) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", S, S, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def loam():
    px = blank()

    # 一团压实的泥，底下压扁、上面鼓
    for y in range(4, 13):
        dy = (y - 8.2) / 4.2
        half = 5.6 * (1.0 - dy * dy * 0.55)
        for x in range(S):
            dx = (x + 0.5 - 8.0) / half
            if dx * dx + dy * dy <= 1.0:
                if dy < -0.35:
                    color = HIGH
                elif dy < 0.1:
                    color = LIGHT
                elif dy < 0.55:
                    color = BODY
                else:
                    color = MID
                put(px, x, y, color)

    # 左下角压暗，给一点体积
    for x, y in [(4, 11), (5, 11), (4, 10), (5, 12), (6, 11)]:
        put(px, x, y, MID)

    # 砂粒：米白小点嵌在泥里
    for x, y in [(6, 7), (9, 6), (10, 9), (6, 10), (11, 8), (8, 11), (7, 6)]:
        put(px, x, y, SAND)

    # 灰分：两点深灰，别太多，多了像霉
    put(px, 9, 10, ASH)
    put(px, 7, 8, ASH)

    # 轮廓：只描外缘，内部不动
    for y in range(S):
        for x in range(S):
            if px[y][x] == EMPTY:
                continue
            edge = False
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if nx < 0 or ny < 0 or nx >= S or ny >= S or px[ny][nx] == EMPTY:
                    edge = True
                    break
            if edge:
                px[y][x] = DARK

    return px


if __name__ == "__main__":
    write_png(OUT, loam())
    print("wrote", OUT)
