"""M3.2 合范工艺贴图生成（16x16，纯 stdlib：zlib + struct）。

生成 2 张物品贴图：陶芯生坯（greenware_core）、陶芯（mold_core）。
运行：py tools/dev/gen_m32_textures.py
"""
import math
import os
import struct
import zlib

OUT = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey",
                   "textures", "item")
S = 16

# 未烧的泥胎：偏粉的陶土色
GREENWARE = {
    "d": (0x36, 0x26, 0x1A, 255),
    "m": (0x8B, 0x63, 0x48, 255),
    "b": (0xAD, 0x83, 0x60, 255),
    "l": (0xCC, 0x96, 0x74, 255),
    "h": (0xD4, 0xAE, 0x98, 255),
}
# 烧成的红陶：比生坯更红更亮
RED = {
    "d": (0x31, 0x2D, 0x22, 255),
    "m": (0xD6, 0x8C, 0x5B, 255),
    "b": (0xE5, 0x87, 0x54, 255),
    "l": (0xE5, 0xA5, 0x77, 255),
    "h": (0xF5, 0x99, 0x5A, 255),
}
EMPTY = (0, 0, 0, 0)


def blank():
    return [[EMPTY for _ in range(S)] for _ in range(S)]


def put(px, x, y, color):
    if 0 <= x < S and 0 <= y < S:
        px[y][x] = color


def write_png(path, px):
    raw = b"".join(b"\x00" + b"".join(bytes(c) for c in row) for row in px)

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", S, S, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as fh:
        fh.write(png)


def outline(px, color):
    """给所有不透明像素的外沿描一圈暗边。"""
    add = []
    for y in range(S):
        for x in range(S):
            if px[y][x] == EMPTY:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < S and 0 <= ny < S and px[ny][nx] == EMPTY:
                    add.append((nx, ny))
    for x, y in add:
        put(px, x, y, color)


def bar(px, x0, y0, x1, y1, half, pal):
    """沿一条斜线铺一根圆棒，带侧向明暗（光从左上来）。"""
    dx, dy = x1 - x0, y1 - y0
    l2 = dx * dx + dy * dy
    nl = math.hypot(dx, dy) or 1.0
    nx, ny = -dy / nl, dx / nl
    for y in range(S):
        for x in range(S):
            cx, cy = x + 0.5, y + 0.5
            t = max(0.0, min(1.0, ((cx - x0) * dx + (cy - y0) * dy) / l2))
            qx, qy = x0 + t * dx, y0 + t * dy
            dist = math.hypot(cx - qx, cy - qy)
            if dist > half:
                continue
            side = ((cx - qx) * nx + (cy - qy) * ny) / half
            if side < -0.45:
                color = pal["h"]
            elif side < -0.05:
                color = pal["l"]
            elif side < 0.45:
                color = pal["b"]
            else:
                color = pal["m"]
            put(px, x, y, color)


def core(palette, cracked):
    """一根陶芯，斜放：底端在左下、捏出来的圆头在右上，跟原版工具一个手感。

    芯是掉在型腔里撑内腔的，就是一根细棒，不能画粗，粗了像柱子。
    """
    px = blank()
    bar(px, 4.2, 13.2, 9.4, 4.6, 1.05, palette)
    # 圆头：比棒身鼓出一圈，表示手里捏出来的那一头
    for y in range(S):
        for x in range(S):
            cx, cy = x + 0.5, y + 0.5
            dx = (cx - 9.8) / 1.75
            dy = (cy - 3.9) / 1.75
            if dx * dx + dy * dy <= 1.0:
                put(px, x, y, palette["h"] if dx < 0.2 else palette["l"])
    # 底端收尖：切掉最末一格，看着像从模里拔断的斜口
    put(px, 3, 13, EMPTY)
    put(px, 4, 14, palette["b"])
    put(px, 3, 14, EMPTY)
    # 一道浅指痕（横过棒身一点，不画满）
    put(px, 6, 9, palette["b"])
    if cracked:
        # 烧过的芯带一道裂纹：只裂一处，裂多了像断成两截
        put(px, 7, 7, palette["d"])
        put(px, 6, 8, palette["d"])
    outline(px, palette["d"])
    return px


def main():
    os.makedirs(OUT, exist_ok=True)
    tiles = [
        ("greenware_core", core(GREENWARE, False)),
        ("mold_core", core(RED, True)),
    ]
    for name, px in tiles:
        write_png(os.path.join(OUT, name + ".png"), px)
        print("wrote", name + ".png")


if __name__ == "__main__":
    main()
