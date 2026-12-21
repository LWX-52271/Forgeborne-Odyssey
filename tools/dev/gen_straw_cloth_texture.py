"""织草布贴图：一匹织机上织出来的草布，平摊着，经纬交替、四边带毛边。

跟 gen_mud_sheet_texture.py 一样，纯标准库（zlib + struct）直接写 16x16 RGBA PNG，
不依赖 Pillow。用法：py tools/dev/gen_straw_cloth_texture.py
"""

import random
import struct
import zlib
from pathlib import Path

S = 16
OUT = Path("src/main/resources/assets/forgeborneodyssey/textures/item/straw_cloth.png")

EMPTY = (0, 0, 0, 0)

# 草布色带：比草茎纤维（偏绿黄）退一层、偏土黄，才像晒过的草布
CLOTH = {
    "d": (0x5E, 0x4C, 0x26, 255),
    "m": (0x96, 0x7E, 0x42, 255),
    "b": (0xB4, 0x9A, 0x54, 255),
    "l": (0xC8, 0xB2, 0x6C, 255),
    "h": (0xDE, 0xCA, 0x8A, 255),
}


def blank():
    return [[EMPTY for _ in range(S)] for _ in range(S)]


def put(px, x, y, color):
    if 0 <= x < S and 0 <= y < S:
        px[y][x] = color


def cloth_body(px):
    """布身：一块略方的布，左右两边随手撕过，毛边缺一格。"""
    rng = random.Random(20261129)
    for y in range(2, 14):
        for x in range(2, 14):
            # 角上缺一块，别画成方板
            if (x < 4 and y < 4) or (x > 11 and y > 11):
                if rng.random() < 0.35:
                    continue
            # 左右两边的毛边：偶尔缺一格
            if x in (2, 13) and rng.random() < 0.35:
                continue
            if y in (2, 13):
                tone = "l" if y == 2 else "m"
            else:
                tone = "b"
            put(px, x, y, CLOTH[tone])


def weave(px):
    """经纬：两格一组的棋盘，横纱压竖纱的地方亮、被压的地方暗，一眼看出是织的。

    明暗只拉一档：拉太开会成华夫饼格子，布面上经纬是“起伏”而不是“棋盘”。
    """
    for by in range(2, 14, 2):
        for bx in range(2, 14, 2):
            over = ((bx // 2) + (by // 2)) % 2 == 0
            for dy in range(2):
                for dx in range(2):
                    x, y = bx + dx, by + dy
                    if px[y][x] == EMPTY:
                        continue
                    if over:
                        put(px, x, y, CLOTH["l"] if dy == 0 else CLOTH["b"])
                    else:
                        put(px, x, y, CLOTH["b"] if dy == 0 else CLOTH["m"])


def selvedge(px):
    """织边：右边一竖条经线收得密，颜色一致，看得出布是从机上剪下来的。"""
    for y in range(3, 13):
        if px[y][12] != EMPTY:
            put(px, 12, y, CLOTH["l"] if y % 2 else CLOTH["b"])
        if px[y][13] != EMPTY:
            put(px, 13, y, CLOTH["m"])


def crease(px):
    """折痕：布中间一道斜的暗线（不靠光的那面），让平摊的布有软度，不是一块板。"""
    for i in range(7):
        x, y = 4 + i, 5 + i
        if px[y][x] != EMPTY:
            put(px, x, y, CLOTH["m"])
    for i in range(5):
        x, y = 5 + i, 6 + i
        if px[y][x] != EMPTY:
            put(px, x, y, CLOTH["b"])


def outline(px):
    """外轮廓压一圈暗色，跟原版物品贴图一个习惯。"""
    add = []
    for y in range(S):
        for x in range(S):
            if px[y][x] != EMPTY:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < S and 0 <= ny < S and px[ny][nx] != EMPTY:
                    add.append((x, y))
                    break
    for x, y in add:
        put(px, x, y, CLOTH["d"])


def write_png(path, px):
    raw = b""
    for row in px:
        raw += b"\x00"
        for r, g, b, a in row:
            raw += bytes((r, g, b, a))

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", S, S, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def main():
    px = blank()
    cloth_body(px)
    weave(px)
    selvedge(px)
    crease(px)
    outline(px)
    write_png(OUT, px)
    print("wrote", OUT)


if __name__ == "__main__":
    main()
