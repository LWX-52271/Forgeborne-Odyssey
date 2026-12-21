"""Generate the 16x16 straw-mat (草席) block texture.

Weave pattern: herringbone.  Each band of 4 rows weaves in the opposite
direction, so the paired ribs form a zig-zag instead of straight diagonals --
that is what makes a woven mat read as woven rather than as a plank.

Usage (python is not on PATH on this machine):
    py tools/dev/gen_straw_mat_texture.py
"""

import os
import struct
import zlib

SIZE = 16

# 粗细四档：1 收边最暗、4 最亮
STRAW = {
    "1": (0x6B, 0x50, 0x22),
    "2": (0x93, 0x71, 0x2D),
    "3": (0xB8, 0x93, 0x41),
    "4": (0xD9, 0xB9, 0x64),
}
RIM = (0xF2, 0xDF, 0xA0)

OUT = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey",
                   "textures", "block", "straw_mat.png")
PREVIEW = os.path.join("tools", "dev", "tmp", "straw_mat_preview.png")


def mix(a, b, t):
    return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))


def scale(c, f):
    return tuple(max(0, min(255, int(round(v * f)))) for v in c)


def noise(x, y, seed):
    n = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def build_pixels():
    img = []
    for y in range(SIZE):
        row = []
        for x in range(SIZE):
            # 左右镜像：席子是织出来的，两侧收边必须一样宽
            sx = x if x < SIZE // 2 else SIZE - 1 - x

            on_border = x == 0 or y == 0 or x == SIZE - 1 or y == SIZE - 1
            if on_border:
                # 收边：两股草绳绕一圈，比席面暗一档才看得出是「边」
                color = mix(STRAW["1"], STRAW["2"], 0.25 if (x + y) % 2 == 0 else 0.0)
            else:
                # 人字纹：每 4 行换一次织向；一条斜股 4 像素从暗到亮，
                # 股与股之间靠 4→1 的亮度断崖分开，看起来就是一根根草
                band = y // 4
                u = x if band % 2 == 0 else (SIZE - 1 - x)
                d = (u + y) % 4
                rib = (mix(STRAW["1"], STRAW["2"], 0.40), STRAW["2"], STRAW["3"],
                       mix(STRAW["4"], RIM, 0.30))[d]
                color = rib

            # 纸面噪声
            color = scale(color, 1.0 + (noise(x, y, 7) - 0.5) * 0.07)

            # 贴着外框的内侧压暗一格，席子才有厚度
            if not on_border and (x in (1, SIZE - 2) or y in (1, SIZE - 2)):
                color = mix(color, STRAW["1"], 0.30)

            row.append(color + (255,))
        img.append(row)
    return img


def write_png(path, pixels):
    raw = b""
    for row in pixels:
        raw += b"\x00" + b"".join(struct.pack("BBB", *p[:3]) for p in row)

    def chunk(tag, data):
        body = tag + data
        return (struct.pack(">I", len(data)) + body
                + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF))

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 2, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")

    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as fh:
        fh.write(png)
    return len(png)


def preview(path, scale_factor=12):
    try:
        from PIL import Image
    except ImportError:
        print("preview skipped: Pillow not installed")
        return
    os.makedirs(os.path.dirname(PREVIEW), exist_ok=True)
    with Image.open(path) as im:
        im.resize((SIZE * scale_factor, SIZE * scale_factor), Image.NEAREST).save(PREVIEW)
    print("preview " + PREVIEW)


def main():
    pixels = build_pixels()
    size = write_png(OUT, pixels)
    print("wrote %s (%d bytes)" % (OUT, size))
    preview(OUT)


if __name__ == "__main__":
    main()
