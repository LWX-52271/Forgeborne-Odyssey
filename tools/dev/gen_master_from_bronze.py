# 拿模组里现成的青铜器贴图当形状，按亮度换成陶土色，出母模的五个变体。
# 只换颜色，不改像素形状 —— 手持时的轮廓跟青铜成器一致，一眼能对上。
import io
import os
import struct
import zlib

SRC = "src/main/resources/assets/forgeborneodyssey/textures/item"
FORMS = ("chisel", "knife", "arrowhead", "awl", "axe")

# 陶土色带，跟 gen_b1_textures.py 的 CLAY 一致
CLAY = {
    "d": (0x33, 0x25, 0x18),
    "m": (0x8A, 0x64, 0x42),
    "b": (0xB0, 0x82, 0x55),
    "l": (0xCB, 0x9E, 0x6E),
    "h": (0xE3, 0xC0, 0x94),
}

# 烧成陶模之后的色带：偏红的硬陶，亮部提亮、暗部压得深一点
FIRED = {
    "d": (0x39, 0x22, 0x18),
    "m": (0x9A, 0x4E, 0x33),
    "b": (0xC2, 0x6A, 0x44),
    "l": (0xDC, 0x8C, 0x62),
    "h": (0xF0, 0xAE, 0x86),
}


def read_png(path):
    data = io.open(path, "rb").read()
    pos = 8
    width = height = 0
    idat = b""
    while pos < len(data):
        length = struct.unpack(">I", data[pos:pos + 4])[0]
        kind = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        if kind == b"IHDR":
            width, height, depth, color = struct.unpack(">IIBB", body[:10])
            if depth != 8 or color != 6:
                return None
        elif kind == b"IDAT":
            idat += body
        pos += 12 + length
    raw = zlib.decompress(idat)
    stride = width * 4
    px = [[(0, 0, 0, 0)] * width for _ in range(height)]
    prev = bytearray(stride)
    idx = 0
    for y in range(height):
        filt = raw[idx]
        idx += 1
        line = bytearray(raw[idx:idx + stride])
        idx += stride
        for i in range(stride):
            a = line[i - 4] if i >= 4 else 0
            b = prev[i]
            c = prev[i - 4] if i >= 4 else 0
            if filt == 1:
                line[i] = (line[i] + a) & 0xFF
            elif filt == 2:
                line[i] = (line[i] + b) & 0xFF
            elif filt == 3:
                line[i] = (line[i] + (a + b) // 2) & 0xFF
            elif filt == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        for x in range(width):
            px[y][x] = (line[x * 4], line[x * 4 + 1], line[x * 4 + 2], line[x * 4 + 3])
        prev = line
    return width, height, px


def write_png(path, width, height, px):
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            raw.extend(px[y][x])
    def chunk(kind, body):
        return (struct.pack(">I", len(body)) + kind + body
                + struct.pack(">I", zlib.crc32(kind + body) & 0xFFFFFFFF))
    out = (b"\x89PNG\r\n\x1a\n"
           + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
           + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
           + chunk(b"IEND", b""))
    io.open(path, "wb").write(out)


STOPS = [(0.16, CLAY["d"]), (0.43, CLAY["m"]), (0.55, CLAY["b"]),
         (0.67, CLAY["l"]), (0.79, CLAY["h"])]
FIRED_STOPS = [(0.14, FIRED["d"]), (0.42, FIRED["m"]), (0.54, FIRED["b"]),
               (0.66, FIRED["l"]), (0.78, FIRED["h"])]


def tone(r, g, b, stops):
    """保留原图的明暗层次，只把色相换成陶土：按亮度在五道色标之间插值。"""
    lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    if lum <= stops[0][0]:
        return stops[0][1]
    if lum >= stops[-1][0]:
        return stops[-1][1]
    for i in range(len(stops) - 1):
        p0, c0 = stops[i]
        p1, c1 = stops[i + 1]
        if p0 <= lum <= p1:
            t = (lum - p0) / (p1 - p0)
            return tuple(int(round(c0[j] + (c1[j] - c0[j]) * t)) for j in range(3))
    return stops[2][1]


for form in FORMS:
    src = os.path.join(SRC, "bronze_%s.png" % form)
    res = read_png(src)
    if res is None:
        print("skip (not RGBA8):", src)
        continue
    w, h, px = res
    for suffix, stops in (("", STOPS), ("_fired", FIRED_STOPS)):
        out = [[(0, 0, 0, 0)] * w for _ in range(h)]
        for y in range(h):
            for x in range(w):
                r, g, b, a = px[y][x]
                if a == 0:
                    continue
                cr, cg, cb = tone(r, g, b, stops)
                out[y][x] = (cr, cg, cb, a)
        dst = os.path.join(SRC, "mold_master%s_%s.png" % (suffix, form))
        write_png(dst, w, h, out)
        print("wrote", dst)
