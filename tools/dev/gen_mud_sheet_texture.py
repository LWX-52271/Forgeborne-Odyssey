"""湿泥片贴图：高粉砂掺羼和料摊开的一片泥，边缘毛糙、表面带湿光。

纯标准库（zlib + struct）直接写 16x16 RGBA PNG，不依赖 Pillow。
用法：py tools/dev/gen_mud_sheet_texture.py
"""

import random
import struct
import zlib
from pathlib import Path

S = 16
OUT = Path("src/main/resources/assets/forgeborneodyssey/textures/item/wet_mud_sheet.png")
OUT_BLANK = Path("src/main/resources/assets/forgeborneodyssey/textures/item/mold_blank.png")
OUT_WRAPPED = Path("src/main/resources/assets/forgeborneodyssey/textures/item/wrapped_mold.png")
OUT_FIRED = Path("src/main/resources/assets/forgeborneodyssey/textures/item/fired_mold.png")
OUT_JOINED = Path("src/main/resources/assets/forgeborneodyssey/textures/item/joined_mold.png")
OUT_DAUB = Path("src/main/resources/assets/forgeborneodyssey/textures/item/daub.png")

EMPTY = (0, 0, 0, 0)

# 湿泥色带：比干范料深一股、灰一股，湿的时候发暗
MUD = {
    "d": (0x4A, 0x3C, 0x2C, 255),
    "m": (0x6E, 0x5A, 0x42, 255),
    "b": (0x8A, 0x73, 0x54, 255),
    "l": (0xA2, 0x8A, 0x68, 255),
    "h": (0xBC, 0xA4, 0x80, 255),
}


def blank():
    return [[EMPTY for _ in range(S)] for _ in range(S)]


def put(px, x, y, color):
    if 0 <= x < S and 0 <= y < S:
        px[y][x] = color


def sheet(px):
    """一片摊开的泥：四边形本体，边缘按固定随机数咬出毛边。"""
    rng = random.Random(20261116)
    for y in range(3, 14):
        for x in range(1, 15):
            # 四角削掉一格，别画成正方板
            corner = (x < 3 or x > 12) and (y < 5 or y > 11)
            if corner:
                continue
            # 边缘只偶尔咬一口，免得看着像土块
            if (x in (1, 14) or y in (3, 13)) and rng.random() < 0.18:
                continue
            if y == 3:
                tone = "h"          # 上沿受光
            elif y >= 12:
                tone = "m"          # 底边薄，略浅
            else:
                tone = rng.choices(["b", "b", "l", "m"], k=1)[0]
            put(px, x, y, MUD[tone])


def wet_shine(px):
    """湿光：两三处横向亮斑，让人一眼看出不是干土。"""
    for x, y in ((5, 6), (6, 6), (7, 6), (9, 8), (10, 8), (4, 9)):
        if px[y][x] != EMPTY:
            put(px, x, y, MUD["h"])


def press_marks(px):
    """指压痕：几道短凹，调泥时按出来的。"""
    for x, y in ((6, 9), (7, 10), (10, 6)):
        if px[y][x] != EMPTY:
            put(px, x, y, MUD["d"])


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
        put(px, x, y, MUD["d"])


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


# 生坯色带：比范料浅、偏暖，跟烧成陶模的橙区分开
GREENWARE = {
    "d": (0x36, 0x26, 0x1A, 255),
    "m": (0x8B, 0x63, 0x48, 255),
    "b": (0xAD, 0x83, 0x60, 255),
    "l": (0xCC, 0x96, 0x74, 255),
    "h": (0xD4, 0xAE, 0x98, 255),
}


# 陶范色带：烧硬之后的红陶，比泥坯亮、比青铜暗
FIRED = {
    "d": (0x39, 0x22, 0x18, 255),
    "m": (0x9A, 0x4E, 0x33, 255),
    "b": (0xC2, 0x6A, 0x44, 255),
    "l": (0xDC, 0x8C, 0x62, 255),
    "h": (0xF0, 0xAE, 0x86, 255),
}

def blank_sheet(px):
    """外范生坯：比湿泥片更大更方，翻模翻出来的一整片，边上带按出来的弧。"""
    rng = random.Random(20261117)
    for y in range(2, 14):
        for x in range(1, 15):
            corner = (x < 3 or x > 12) and (y < 4 or y > 11)
            if corner:
                continue
            if (x in (1, 14) or y in (2, 13)) and rng.random() < 0.15:
                continue
            if y == 2:
                tone = "h"
            elif y >= 12:
                tone = "m"
            else:
                tone = rng.choices(["b", "b", "l", "m"], k=1)[0]
            put(px, x, y, GREENWARE[tone])


def blank_relief(px):
    """翻模留下的凸起：中间一道纵向脊、两侧各一道浅弧，让人看出是从模上按下来的。"""
    for y in range(4, 11):
        if px[y][8] != EMPTY:
            put(px, 8, y, GREENWARE["h"])
    for y in range(5, 10):
        for x in (5, 11):
            if px[y][x] != EMPTY:
                put(px, x, y, GREENWARE["l"])


def wrapped_mold(px):
    """裹泥陶模：里面是烧硬的陶模，外面包着一层湿泥——四边露出一圈陶色，才看得出是模被包住了。"""
    rng = random.Random(20261118)
    # 里层：陶模的板，四边会露出来
    for y in range(3, 13):
        for x in range(1, 15):
            if (x in (1, 14) or y in (3, 12)):
                put(px, x, y, GREENWARE["m"])
            else:
                put(px, x, y, GREENWARE["b"])
    for x in range(2, 14):
        put(px, x, 3, GREENWARE["l"])

    # 外层：湿泥壳，比陶模小一圈，四边留出陶色
    for y in range(4, 12):
        for x in range(2, 14):
            if (x in (2, 13) or y in (4, 11)) and rng.random() < 0.22:
                continue
            if y == 4:
                tone = "l"
            elif y >= 10:
                tone = "m"
            else:
                tone = rng.choices(["b", "b", "l", "m"], k=1)[0]
            put(px, x, y, MUD[tone])
    # 泥片搭接的缝：左上往右下斜着一道，两头捏合的地方压暗
    for i in range(6):
        x = 4 + i
        y = 5 + i
        if px[y][x] != EMPTY:
            put(px, x, y, MUD["d"])
    # 湿泥反光
    put(px, 5, 5, MUD["h"])
    put(px, 10, 8, MUD["l"])


def fired_mold(px, second_half=False):
    """陶范：烧硬的一片外范。中线一侧是型腔的凹面，边沿留着榫卯的齿与槽。

    两片只在边沿的榫（凸）与卯（凹）上不同，对着看就能分出哪半插哪半。
    """
    rng = random.Random(20261119)
    for y in range(2, 14):
        for x in range(1, 15):
            corner = (x < 3 or x > 12) and (y < 4 or y > 11)
            if corner:
                continue
            if (x in (1, 14) or y in (2, 13)) and rng.random() < 0.10:
                continue
            if y == 2:
                tone = "h"
            elif y >= 12:
                tone = "m"
            else:
                tone = rng.choices(["b", "b", "l", "m"], k=1)[0]
            put(px, x, y, FIRED[tone])

    # 型腔那一半：中线偏向一侧凹下去，凹面是圆底的，不是一块黑板
    for y in range(3, 13):
        for x in range(2, 8):
            cx, cy = x + 0.5, y + 0.5
            dx = (cx - 5.0) / 2.6
            dy = (cy - 8.0) / 4.4
            if dx * dx + dy * dy > 1.0:
                continue
            if px[y][x] == EMPTY:
                continue
            # 凹进去的地方只比范面暗一档：浅坑靠明暗差拉开，画黑了就成了个洞
            edge = dx * dx + dy * dy > 0.55
            put(px, x, y, FIRED["m"] if edge else FIRED["b"])
    # 坑底靠中线的一侧留一道高光，凹下去才有厚度
    for y in range(4, 12):
        if px[y][7] == FIRED["b"]:
            put(px, 7, y, FIRED["l"])
    # 中线：两片合范时的接缝，亮一道
    for y in range(3, 13):
        if px[y][8] != EMPTY:
            put(px, 8, y, FIRED["h"])

    # 边沿的榫卯齿：第一片是凸榫（亮块），第二片是凹卯（暗口）
    for y in (5, 8, 11):
        if second_half:
            if px[y][9] != EMPTY:
                put(px, 9, y, FIRED["d"])
            if px[y][10] != EMPTY:
                put(px, 10, y, FIRED["m"])
        else:
            if px[y][9] != EMPTY:
                put(px, 9, y, FIRED["h"])
            if px[y][10] != EMPTY:
                put(px, 10, y, FIRED["h"])


def joined_mold(px):
    """合范：两片合上的整副。左右各一半型腔，中间一道合缝线把两半分开。"""
    rng = random.Random(20261121)
    for y in range(2, 14):
        for x in range(1, 15):
            corner = (x < 3 or x > 12) and (y < 4 or y > 11)
            if corner:
                continue
            if (x in (1, 14) or y in (2, 13)) and rng.random() < 0.10:
                continue
            if y == 2:
                tone = "h"
            elif y >= 12:
                tone = "m"
            else:
                tone = rng.choices(["b", "b", "l", "m"], k=1)[0]
            put(px, x, y, FIRED[tone])

    # 型腔：两片各挖一半，合起来才是完整的一圈
    for y in range(3, 13):
        for x in range(2, 13):
            cx, cy = x + 0.5, y + 0.5
            dx = (cx - 7.5) / 4.4
            dy = (cy - 8.0) / 3.4
            if dx * dx + dy * dy > 1.0:
                continue
            if px[y][x] == EMPTY:
                continue
            edge = dx * dx + dy * dy > 0.55
            put(px, x, y, FIRED["m"] if edge else FIRED["b"])
    for y in range(4, 12):
        if px[y][5] == FIRED["b"]:
            put(px, 5, y, FIRED["l"])

    # 合缝：正中间一道，比范面暗一格，两半拼在一起的感觉全靠它
    for y in range(3, 13):
        if px[y][7] != EMPTY:
            put(px, 7, y, FIRED["d"])
    # 边沿的榫齿：合缝两侧各三个，一凸一凹
    for y in (5, 8, 11):
        if px[y][6] != EMPTY:
            put(px, 6, y, FIRED["h"])
        if px[y][8] != EMPTY:
            put(px, 8, y, FIRED["m"])


def daub(px):
    """草拌泥：一团湿泥，里面掺着草筋——亮黄短条从泥里露出来。"""
    rng = random.Random(20261120)
    for y in range(4, 13):
        for x in range(2, 14):
            corner = (x < 4 or x > 11) and (y < 6 or y > 10)
            if corner and rng.random() < 0.65:
                continue
            if (x in (2, 13) or y in (4, 12)) and rng.random() < 0.25:
                continue
            if y <= 5:
                tone = "l"
            elif y >= 11:
                tone = "m"
            else:
                tone = rng.choices(["b", "b", "m", "l"], k=1)[0]
            put(px, x, y, MUD[tone])
    # 草筋：几根短草梗，斜插在泥里，露在外面的只一小截
    straw = (0xD9, 0xC2, 0x7A, 255)
    straw_dark = (0xA8, 0x8E, 0x4E, 255)
    for x, y, dx in ((4, 6, 1), (6, 9, 1), (9, 6, -1), (5, 11, 1), (10, 9, 1), (11, 6, -1)):
        put(px, x, y, straw)
        put(px, x + dx, y + 1, straw)
        put(px, x + dx, y + 2, straw_dark)


def main():
    px = blank()
    sheet(px)
    wet_shine(px)
    press_marks(px)
    outline(px)
    write_png(OUT, px)
    print("wrote", OUT)

    px2 = blank()
    blank_sheet(px2)
    blank_relief(px2)
    outline(px2)
    write_png(OUT_BLANK, px2)
    print("wrote", OUT_BLANK)

    px3 = blank()
    wrapped_mold(px3)
    outline(px3)
    write_png(OUT_WRAPPED, px3)
    print("wrote", OUT_WRAPPED)

    px4 = blank()
    fired_mold(px4)
    outline(px4)
    write_png(OUT_FIRED, px4)
    print("wrote", OUT_FIRED)

    px5 = blank()
    joined_mold(px5)
    outline(px5)
    write_png(OUT_JOINED, px5)
    print("wrote", OUT_JOINED)

    px6 = blank()
    daub(px6)
    outline(px6)
    write_png(OUT_DAUB, px6)
    print("wrote", OUT_DAUB)


if __name__ == "__main__":
    main()
