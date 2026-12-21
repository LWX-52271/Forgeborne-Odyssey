"""把 M3.1 六张物品贴图放大拼成一张预览图，放在 build/preview_m31.png（不进版本库）。

运行：py tools/dev/preview_m31_textures.py
"""
import os
import struct
import sys
import zlib

SRC = os.path.join("src", "main", "resources", "assets", "forgeborneodyssey",
                   "textures", "item")
NAMES = ["bronze_blank", "bronze_scrap", "bronze_chisel",
         "bronze_knife", "bronze_arrowhead", "bronze_awl"]
SCALE = 8
PAD = 4
BG = (0x1E, 0x1B, 0x18, 255)


def read_png(path):
    with open(path, "rb") as fh:
        data = fh.read()
    pos = 8
    width = height = 0
    idat = b""
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        tag = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        if tag == b"IHDR":
            width, height = struct.unpack(">II", body[:8])
        elif tag == b"IDAT":
            idat += body
        pos += 12 + length
    raw = zlib.decompress(idat)
    stride = width * 4
    rows = []
    prev = bytearray(stride)
    p = 0
    for _ in range(height):
        filt = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if filt == 1:
            for i in range(4, stride):
                line[i] = (line[i] + line[i - 4]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                left = line[i - 4] if i >= 4 else 0
                line[i] = (line[i] + ((left + prev[i]) >> 1)) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - 4] if i >= 4 else 0
                b = prev[i]
                c = prev[i - 4] if i >= 4 else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pred = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pred) & 0xFF
        rows.append([tuple(line[i * 4:i * 4 + 4]) for i in range(width)])
        prev = line
    return rows


def write_png(path, px):
    h = len(px)
    w = len(px[0])
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in px)

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as fh:
        fh.write(png)


def main():
    # 不带参数就是 M3.1 那六张；带名字就拼指定的（如 greenware_core mold_core）
    names = sys.argv[1:] or NAMES
    tiles = [read_png(os.path.join(SRC, n + ".png")) for n in names]
    cell = 16 * SCALE
    width = len(tiles) * (cell + PAD) + PAD
    height = cell + PAD * 2
    sheet = [[BG for _ in range(width)] for _ in range(height)]
    for idx, tile in enumerate(tiles):
        ox = PAD + idx * (cell + PAD)
        for y in range(16):
            for x in range(16):
                r, g, b, a = tile[y][x]
                if a == 0:
                    continue
                for sy in range(SCALE):
                    for sx in range(SCALE):
                        yy = PAD + y * SCALE + sy
                        xx = ox + x * SCALE + sx
                        if a == 255:
                            sheet[yy][xx] = (r, g, b, 255)
                        else:
                            base = sheet[yy][xx]
                            k = a / 255.0
                            sheet[yy][xx] = (int(r * k + base[0] * (1 - k)),
                                             int(g * k + base[1] * (1 - k)),
                                             int(b * k + base[2] * (1 - k)),
                                             255)
    os.makedirs("build", exist_ok=True)
    out = os.path.join("build", "preview_m31.png" if names is NAMES else "preview_extra.png")
    write_png(out, sheet)
    print("wrote", out)


if __name__ == "__main__":
    main()
