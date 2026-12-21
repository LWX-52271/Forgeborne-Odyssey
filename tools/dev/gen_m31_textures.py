"""M3.1 范铸贴图生成（16x16，纯 stdlib：zlib + struct）。

生成 6 张物品贴图：青铜毛坯、回炉料、凿、刀、镞、锥。
运行：python tools/dev/gen_m31_textures.py
"""
import math
import os
import struct
import zlib

OUT = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey",
                   "textures", "item")
S = 16

# 青铜色带：暗轮廓 / 背光 / 中间调 / 受光 / 高光
BRONZE = {
    "d": (0x3E, 0x26, 0x12, 255),
    "m": (0x8A, 0x54, 0x23, 255),
    "b": (0xB8, 0x73, 0x33, 255),
    "l": (0xD2, 0x9A, 0x5B, 255),
    "h": (0xEF, 0xC4, 0x89, 255),
}
WOOD = (0x6B, 0x4A, 0x2A, 255)
WOOD_L = (0x8E, 0x65, 0x3C, 255)
WOOD_D = (0x4A, 0x31, 0x1B, 255)
EMPTY = (0, 0, 0, 0)

LIGHT = (-0.55, -0.84)


def blank():
    return [[EMPTY for _ in range(S)] for _ in range(S)]


def put(px, x, y, color):
    if 0 <= x < S and 0 <= y < S:
        px[y][x] = color


def shade(t):
    """按光照方向给一个受光度 t∈[0,1] 上色（t 大 = 更亮）。"""
    if t > 0.86:
        return BRONZE["h"]
    if t > 0.62:
        return BRONZE["l"]
    if t > 0.36:
        return BRONZE["b"]
    return BRONZE["m"]


def ellipse(px, cx, cy, rx, ry, light=LIGHT):
    for y in range(S):
        for x in range(S):
            dx = (x + 0.5 - cx) / rx
            dy = (y + 0.5 - cy) / ry
            r2 = dx * dx + dy * dy
            if r2 <= 1.0:
                # 球面法线 → 受光度
                nz = math.sqrt(max(0.0, 1.0 - r2))
                t = 0.5 + 0.5 * (dx * light[0] + dy * light[1]) * 0.9 + nz * 0.25
                px[y][x] = shade(t)


def band(px, x0, y0, x1, y1, width, color_fn):
    """沿线段画一条带，width 是半宽；color_fn(t) 由横向偏移决定明暗。"""
    steps = int(max(abs(x1 - x0), abs(y1 - y0)) * 3) + 1
    for i in range(steps + 1):
        t = i / steps
        cx = x0 + (x1 - x0) * t
        cy = y0 + (y1 - y0) * t
        for oy in range(-int(width) - 1, int(width) + 2):
            for ox in range(-int(width) - 1, int(width) + 2):
                if ox * ox + oy * oy > width * width + 0.4:
                    continue
                nx, ny = ox / max(width, 0.001), oy / max(width, 0.001)
                put(px, int(cx) + ox, int(cy) + oy, color_fn(-(nx * 0.6 + ny * 0.8)))


def tapered(px, x0, y0, x1, y1, w0, w1, color_fn):
    """沿线段画一条从 w0 收到 w1 的渐细带（用于刀刃、锥尖）。"""
    length = math.hypot(x1 - x0, y1 - y0) or 1.0
    steps = int(length * 4) + 1
    nx, ny = -(y1 - y0) / length, (x1 - x0) / length
    for i in range(steps + 1):
        t = i / steps
        cx = x0 + (x1 - x0) * t
        cy = y0 + (y1 - y0) * t
        w = w0 + (w1 - w0) * t
        span = int(w) + 1
        for o in range(-span, span + 1):
            if abs(o) > w:
                continue
            put(px, int(cx + nx * o), int(cy + ny * o), color_fn(o / max(w, 0.001)))


def point_in_tri(px, py, a, b, c):
    def cross(p, q, r):
        return (q[0] - p[0]) * (r[1] - p[1]) - (q[1] - p[1]) * (r[0] - p[0])
    d1 = cross(a, b, (px, py))
    d2 = cross(b, c, (px, py))
    d3 = cross(c, a, (px, py))
    neg = d1 < 0 or d2 < 0 or d3 < 0
    pos = d1 > 0 or d2 > 0 or d3 > 0
    return not (neg and pos)


def dist_to_line(px, py, a, b):
    vx, vy = b[0] - a[0], b[1] - a[1]
    wx, wy = px - a[0], py - a[1]
    length = math.hypot(vx, vy) or 1.0
    return abs(vx * wy - vy * wx) / length


def outline(px, color=BRONZE["d"]):
    """给不透明像素外面补一圈暗轮廓。"""
    src = [row[:] for row in px]
    for y in range(S):
        for x in range(S):
            if src[y][x][3] != 0:
                continue
            for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + ox, y + oy
                if 0 <= nx < S and 0 <= ny < S and src[ny][nx][3] != 0:
                    px[y][x] = color
                    break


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


# ---------------------------------------------------------------- 六张图

def tex_blank():
    px = blank()
    ellipse(px, 8.0, 8.8, 5.6, 4.6)
    # 浇口：范口留下的一截小柱
    for y in range(2, 6):
        for x in range(10, 13):
            put(px, x, y, BRONZE["l"] if x < 11 else BRONZE["m"])
    for x in range(10, 13):
        put(px, x, 2, BRONZE["h"])
    outline(px)
    return px


def tex_scrap():
    px = blank()
    ellipse(px, 6.2, 9.2, 3.4, 2.8)
    ellipse(px, 10.4, 10.2, 3.0, 2.6)
    ellipse(px, 8.6, 6.0, 2.6, 2.2)
    # 缺口：浇不足的地方是豁的
    for y in range(4, 6):
        for x in range(11, 13):
            put(px, x, y, EMPTY)
    for y in range(9, 11):
        for x in range(3, 5):
            put(px, x, y, EMPTY)
    outline(px)
    return px


def tex_chisel():
    px = blank()
    # 整体斜放（跟原版工具一个手感）：柄在左下，刃在中上一字排开
    band(px, 4.4, 13.4, 8.2, 9.6, 1.4, lambda t: WOOD_D if t < 0 else WOOD)
    band(px, 4.9, 13.0, 8.5, 9.8, 0.4, lambda t: WOOD_L)
    # 铜条从柄里伸出来
    band(px, 8.0, 9.8, 11.0, 4.6, 1.8, lambda t: shade(0.80))
    band(px, 8.4, 9.4, 11.2, 4.9, 0.4, lambda t: shade(0.95))
    # 一字刃：垂直于铜条的一道横口，下沿压暗一道当斜面
    band(px, 9.6, 3.4, 12.8, 6.2, 1.2, lambda t: shade(1.0))
    band(px, 9.9, 4.4, 12.6, 6.8, 0.6, lambda t: shade(0.62))
    outline(px)
    return px


def tex_knife():
    px = blank()
    # 刀身：从柄根往右上斜出，中段最宽，尖收细
    tapered(px, 8.4, 9.0, 11.2, 6.0, 2.2, 2.5, lambda s: shade(0.88 - s * 0.34))
    tapered(px, 11.2, 6.0, 13.4, 2.4, 2.5, 0.4, lambda s: shade(0.92 - s * 0.34))
    # 刃口压亮（靠外的一侧）
    band(px, 11.8, 7.0, 13.6, 3.0, 0.4, lambda t: BRONZE["h"])
    # 柄：往左下，短而粗，带木纹高光
    band(px, 8.2, 9.6, 5.0, 12.8, 1.1, lambda t: WOOD_D if t < 0 else WOOD)
    band(px, 8.2, 9.2, 5.2, 12.4, 0.35, lambda t: WOOD_L)
    outline(px)
    return px


def tex_arrowhead():
    px = blank()
    # 镞身：带双肩的等腰三角，尖端朝上
    widths = [1, 2, 3, 4, 5, 7, 9, 9, 5]
    for i, w in enumerate(widths):
        y = 2 + i
        x0 = 8 - w // 2
        for x in range(x0, x0 + w):
            t = 0.86 - abs(x - 7.5) * 0.07 - i * 0.02
            put(px, x, y, shade(t))
    # 双肩下的倒刺
    put(px, 3, 9, BRONZE["m"])
    put(px, 11, 9, BRONZE["m"])
    # 铤：细茎插在箭杆里
    for y in range(10, 14):
        put(px, 7, y, BRONZE["m"])
        put(px, 8, y, BRONZE["d"] if y > 11 else BRONZE["m"])
    outline(px)
    return px


def tex_awl():
    px = blank()
    # 木柄
    band(px, 3.5, 12.5, 5.5, 10.5, 1.5, lambda t: WOOD)
    # 锥身：细长，越往前越尖
    band(px, 5.5, 10.8, 11.0, 4.6, 1.0, lambda t: shade(0.45 + t * 0.55))
    for i, (x, y) in enumerate(((12, 3), (12, 4), (13, 3))):
        put(px, x, y, BRONZE["h"] if i == 0 else BRONZE["l"])
    outline(px)
    return px


def tex_axe():
    px = blank()
    # 木柄：从左下斜到右上，长而直（斧比刀重，柄得这么长）
    band(px, 3.8, 14.0, 9.4, 7.0, 0.95, lambda t: WOOD_D if t < 0 else WOOD)
    band(px, 4.3, 13.6, 9.5, 7.4, 0.3, lambda t: WOOD_L)
    # 銎口：柄穿进斧头的这一截，压暗一圈，看出是“装上去的”不是长在一起的
    band(px, 8.4, 8.8, 10.0, 6.8, 1.7, lambda t: BRONZE["m"])
    # 斧身：从銎口往外张开成扇面（不收尖——尖的就成刀了）
    tapered(px, 9.0, 8.0, 11.8, 4.6, 2.4, 4.0, lambda s: shade(0.90 - s * 0.26))
    # 斧刃：垂直于柄的一道宽刃口，斧头就是靠它跟刀区分开的
    band(px, 10.6, 2.2, 14.0, 5.8, 1.0, lambda t: shade(1.0))
    band(px, 11.3, 2.5, 14.1, 5.9, 0.35, lambda t: BRONZE["h"])
    # 銎口内侧压一道暗，别让柄看着是直接插进木头里的
    band(px, 8.8, 8.4, 9.9, 7.0, 0.4, lambda t: BRONZE["d"])
    outline(px)
    return px


TEXTURES = {
    "bronze_blank": tex_blank,
    "bronze_scrap": tex_scrap,
    "bronze_chisel": tex_chisel,
    "bronze_knife": tex_knife,
    "bronze_arrowhead": tex_arrowhead,
    "bronze_awl": tex_awl,
    "bronze_axe": tex_axe,
}


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in TEXTURES.items():
        px = fn()
        assert len(px) == S and all(len(r) == S for r in px), name
        path = os.path.join(OUT, name + ".png")
        write_png(path, px)
        print("wrote", path)


if __name__ == "__main__":
    main()
