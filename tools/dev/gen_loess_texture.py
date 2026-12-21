# -*- coding: utf-8 -*-
"""黄土方块贴图：淡黄粉砂，细密颗粒 + 几道竖直节理 + 少量孔洞。

纯 stdlib 写 PNG（zlib + struct），与项目里其它 gen_*.py 同一套路。
"""
import io
import random
import struct
import zlib

SIZE = 16
OUT = "src/main/resources/assets/forgeborneodyssey/textures/block/loess.png"

# 黄土色：比沙子更橙黄、比泥土更淡
PAL = {
    "d": (0x8E, 0x71, 0x46),
    "m": (0xB2, 0x93, 0x5E),
    "b": (0xC6, 0xA9, 0x74),
    "l": (0xD8, 0xBF, 0x8C),
    "h": (0xE6, 0xD2, 0xA6),
}


def write_png(path, px):
    raw = bytearray()
    for y in range(SIZE):
        raw.append(0)
        for x in range(SIZE):
            raw.extend(px[y][x])

    def chunk(kind, body):
        return (struct.pack(">I", len(body)) + kind + body
                + struct.pack(">I", zlib.crc32(kind + body) & 0xFFFFFFFF))

    data = (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
            + chunk(b"IEND", b""))
    io.open(path, "wb").write(data)


def main():
    rng = random.Random(20261115)
    px = [[PAL["b"] + (255,) for _ in range(SIZE)] for _ in range(SIZE)]

    # 1) 底色：两三种黄互相压，做成不均匀的粉砂面
    for y in range(SIZE):
        for x in range(SIZE):
            r = rng.random()
            if r < 0.10:
                px[y][x] = PAL["l"] + (255,)
            elif r > 0.90:
                px[y][x] = PAL["m"] + (255,)

    # 2) 竖直节理：黄土最认得的特征——断续的单像素浅纹，不能画成一排砖缝
    for x0 in (2, 6, 11, 14):
        y = rng.randint(0, 4)
        while y < SIZE:
            step = rng.randint(4, 7)
            for yy in range(y, min(SIZE, y + step)):
                xx = x0 + (1 if rng.random() < 0.2 else 0)
                if 0 <= xx < SIZE:
                    px[yy][xx] = PAL["m"] + (255,)
            y += step + rng.randint(2, 5)

    # 3) 孔洞：粉砂多孔，零星点几个暗点
    for _ in range(7):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        px[y][x] = PAL["d"] + (255,)

    # 4) 亮粒：石英粉的反光点，几粒就够
    for _ in range(6):
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        if px[y][x] != PAL["d"] + (255,):
            px[y][x] = PAL["h"] + (255,)

    write_png(OUT, px)
    print("wrote", OUT)


main()
