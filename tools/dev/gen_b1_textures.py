"""母模贴图（16x16，纯 stdlib：zlib + struct）。

一张母模 + 五张变体（型腔不同，靠 CustomModelData 切）：
  mold_master            空母模——还没刻型腔，一块光板
  mold_master_<form>     刻好型腔的母模

运行：py tools/dev/gen_b1_textures.py
"""
import os
import struct
import zlib

OUT = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey",
                   "textures", "item")
S = 16

# 母模是烧硬的陶：比红陶范暗一点、偏土黄，跟铜和生土都分得开
CLAY = {
    "d": (0x33, 0x25, 0x18, 255),
    "m": (0x8A, 0x64, 0x42, 255),
    "b": (0xB0, 0x82, 0x55, 255),
    "l": (0xCB, 0x9E, 0x6E, 255),
    "h": (0xE3, 0xC0, 0x94, 255),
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


def groove(px, palette, form):
    """板面上凹下去的那道型腔：器形不同，凹出来的形就不同。"""
    cells = SHAPES.get(form, SHAPES["chisel"])
    for x, y in cells:
        put(px, x, y, palette["m"])
    for x, y in cells:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = x + dx, y + dy
            if (nx, ny) not in cells and 0 <= nx < S and 0 <= ny < S:
                if px[ny][nx] == palette["b"]:
                    put(px, nx, ny, palette["d"])


# 五种器形在板面上凹出来的形（x, y），都挤在 4..12 × 6..12 这一块
SHAPES = {
    "chisel": [(7, 9), (8, 9), (7, 10), (8, 10), (7, 11), (8, 11),
               (5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (10, 7)],
    "knife": [(10, 7), (11, 7), (9, 8), (10, 8), (8, 9), (9, 9),
              (7, 10), (8, 10), (6, 11), (7, 11)],
    "arrowhead": [(8, 6), (7, 7), (8, 7), (9, 7), (7, 8), (8, 8), (9, 8),
                  (8, 9), (8, 10), (8, 11)],
    "awl": [(9, 6), (9, 7), (9, 8), (9, 9), (9, 10), (9, 11),
            (8, 12), (9, 12), (10, 12)],
    "axe": [(4, 7), (5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (10, 7), (11, 7),
            (4, 8), (5, 8), (6, 8), (7, 8), (8, 8), (9, 8), (10, 8), (11, 8),
            (5, 9), (6, 9), (7, 9), (8, 9), (9, 9), (10, 9),
            (8, 10), (8, 11), (8, 12)],
}


def dilate(cells, times=1):
    """把一组像素往外胖一圈：母模要比成器胖，因为范是包着它翻的。"""
    out = set(cells)
    for _ in range(times):
        grown = set(out)
        for x, y in out:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                grown.add((x + dx, y + dy))
        out = grown
    return out


def clay_shade(t):
    """0 亮 1 暗，从 CLAY 色带里挑一档。"""
    keys = ("h", "l", "b", "m", "d")
    return CLAY[keys[int(max(0.0, min(0.999, t)) * 5)]]


# 每种器物的母模轮廓：照着成器的大形画，比成器胖一点（范是包着它翻的）
def thick_line(x0, y0, x1, y1, r0, r1=None):
    """一条粗细从 r0 过渡到 r1 的线，返回它磨过的格子。"""
    if r1 is None:
        r1 = r0
    cells = set()
    steps = max(1, int(max(abs(x1 - x0), abs(y1 - y0)) * 6))
    for i in range(steps + 1):
        t = i / steps
        cx = x0 + (x1 - x0) * t
        cy = y0 + (y1 - y0) * t
        r = r0 + (r1 - r0) * t
        rr = int(r) + 1
        for dx in range(-rr, rr + 1):
            for dy in range(-rr, rr + 1):
                if dx * dx + dy * dy <= r * r:
                    cells.add((int(round(cx)) + dx, int(round(cy)) + dy))
    return cells


def thick_ring(cx, cy, r, w=0.7):
    """一个空心环，用来当环首（二里头的刀、锥都是环首）。"""
    cells = set()
    span = int(r + w) + 2
    for dx in range(-span, span + 1):
        for dy in range(-span, span + 1):
            d = (dx * dx + dy * dy) ** 0.5
            if abs(d - r) <= w:
                cells.add((int(round(cx)) + dx, int(round(cy)) + dy))
    return cells


def rect(x0, y0, x1, y1):
    return {(x, y) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)}


def rect(x0, y0, x1, y1):
    return {(x, y) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)}


MASTER_SHAPES = {
    # 凿：上宽下狭的方銎口，细直身，底端一层单面斜刃
    "chisel": (rect(5, 3, 10, 3) | rect(6, 4, 9, 4)
               | rect(7, 5, 8, 10)
               | rect(6, 11, 9, 11) | rect(7, 12, 8, 12)),
    # 刀：环首，短柄，刀尖朝左上，刀背在右
    "knife": (thick_ring(7.0, 13.0, 1.4, 0.65)
              | rect(7, 10, 8, 12)
              | rect(7, 8, 8, 9)
              | rect(6, 6, 8, 7)
              | rect(6, 4, 7, 5)),
    # 镞：锐锋，两翼张开，翼端收削，下有铤
    "arrowhead": (rect(7, 2, 8, 2) | rect(6, 3, 9, 4) | rect(5, 5, 10, 5)
                  | rect(6, 6, 9, 6) | rect(7, 7, 8, 8) | rect(8, 9, 8, 12)),
    # 锥：环首，一根细长的尖针，越往上越细
    "awl": (thick_ring(7.0, 13.0, 1.4, 0.65)
            | rect(7, 9, 8, 12)
            | rect(8, 6, 8, 8)
            | rect(8, 4, 8, 5)),
    # 斧：上缘一道宽刃，往下收成梯形斧身，两侧各突一个尖齿，再接细柄
    "axe": (rect(4, 3, 11, 3) | rect(5, 4, 10, 4) | rect(6, 5, 9, 6)
            | rect(5, 7, 5, 7) | rect(10, 7, 10, 7)
            | rect(7, 7, 8, 12)),
}


def master(form=None):
    """母模。没动刀的是一块泥板；雕出型腔的，整块就是一尊陶土的器物。

    母模比成器胖一圈（范是包着它翻的），所以形状按器形向外胖两格。
    """
    px = blank()

    if form is None:
        # 空模：一块没下刀的泥板，四个角削一格，看着是手压出来的
        for y in range(3, 14):
            for x in range(2, 14):
                if (x <= 2 or x >= 13) and (y <= 3 or y >= 13):
                    continue
                put(px, x, y, CLAY["b"])
        for x in range(3, 13):
            put(px, x, 3, CLAY["l"])
            put(px, x, 4, CLAY["h"])
            put(px, x, 13, CLAY["m"])
        for y in range(4, 13):
            put(px, 3, y, CLAY["l"])
            put(px, 13, y, CLAY["m"])
        # 板面正中一道浅刻痕：泥还软，还没下刀
        for x in range(7, 10):
            put(px, x, 8, CLAY["m"])
        put(px, 11, 10, CLAY["d"])
        put(px, 11, 11, CLAY["d"])
        outline(px, CLAY["d"])
        return px

    # 有型腔的：整尊就是一个陶土的器物，不是一块板
    cells = {(x, y) for x, y in MASTER_SHAPES.get(form, MASTER_SHAPES["chisel"])
             if 1 <= x <= 14 and 1 <= y <= 14}

    # 左亮右暗：每一行最左一格受光，最右一格背光，中间本色——细长物件也能看出体积
    for y in range(S):
        row = sorted(x for x in range(S) if (x, y) in cells)
        if not row:
            continue
        for x in row:
            if x == row[0]:
                put(px, x, y, CLAY["l"])
            elif x == row[-1]:
                put(px, x, y, CLAY["m"])
            else:
                put(px, x, y, CLAY["b"])

    # 顶端与底端：上白下暗，视觉上能立起来
    ys = [y for _, y in cells]
    y0, y1 = min(ys), max(ys)
    for x, y in cells:
        if y == y0:
            put(px, x, y, CLAY["h"])
        elif y == y1:
            put(px, x, y, CLAY["d"] if px[y][x] != CLAY["l"] else CLAY["m"])

    # 表面两道浅抹痕：泥坯捏出来的手感，不是一块光板
    marks = sorted(cells)[::9][:4]
    for x, y in marks:
        if px[y][x] == CLAY["b"]:
            put(px, x, y, CLAY["m"])

    outline(px, CLAY["d"])
    return px


def main():
    os.makedirs(OUT, exist_ok=True)
    # 空母模：一块没下刀的泥板。刻好型腔的五个变体不在这里画，
    # 交给 gen_master_from_bronze.py：拿青铜成器的贴图按亮度换成陶土色，
    # 这样母模的轮廓跟成品一模一样，不会出现「模与器对不上」的误读。
    write_png(os.path.join(OUT, "mold_master.png"), master())
    print("wrote mold_master.png")


if __name__ == "__main__":
    main()
