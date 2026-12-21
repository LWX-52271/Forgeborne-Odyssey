"""Phase 7 沉积矿产贴图（16x16，手绘像素风）。"""
import random
from PIL import Image, ImageDraw

OUT = "src/main/resources/assets/forgeborneodyssey/textures/block"

def coal(rng):
    im = Image.new("RGB", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            v = 34 + rng.randint(-6, 6)
            # 亮煤条带
            if (y + (x // 5)) % 5 == 0:
                v += 22
            if (y + (x // 7)) % 7 == 0:
                v += 10
            px[x, y] = (v, v, v + 2)
    d = ImageDraw.Draw(im)
    for _ in range(10):  # 贝壳状断口高光
        x, y = rng.randrange(15), rng.randrange(15)
        d.point((x, y), fill=(96, 98, 102))
    return im

def rock_salt(rng):
    im = Image.new("RGB", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            base = 232 + rng.randint(-8, 8)
            px[x, y] = (base, base - 4, base - 4)
    # 立方解理：2px 晶粒，少量棱线
    for gy in range(0, 16, 4):
        for gx in range(0, 16, 4):
            t = rng.randint(-6, 4)
            for y in range(gy, gy + 4):
                for x in range(gx, gx + 4):
                    r, g, b = px[x, y]
                    px[x, y] = (max(0, r + t), max(0, g + t), max(0, b + t))
    d = ImageDraw.Draw(im)
    for i in range(0, 16, 4):
        d.line([(i, 0), (i, 15)], fill=(214, 205, 205))
        d.line([(0, i), (15, i)], fill=(214, 205, 205))
    return im

def gypsum(rng):
    im = Image.new("RGB", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            v = 228 + rng.randint(-10, 10)
            px[x, y] = (v, v - 6, v - 18)
    # 纤维状纹理：竖向细条
    d = ImageDraw.Draw(im)
    for x in range(0, 16, 3):
        d.line([(x, rng.randrange(3)), (x + rng.randint(-1, 1), 15 - rng.randrange(3))],
               fill=(214, 206, 188))
    return im

def oil_shale(rng):
    im = Image.new("RGB", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            v = 56 + rng.randint(-6, 6)
            if (y + (x // 6)) % 4 == 0:
                v += 12
            px[x, y] = (v + 4, v, v - 6)
    return im

if __name__ == "__main__":
    rng = random.Random(20261026)
    for name, fn in (("coal_seam", coal), ("rock_salt_block", rock_salt),
                     ("gypsum_block", gypsum), ("oil_shale_block", oil_shale)):
        fn(rng).save(f"{OUT}/{name}.png")
        print("saved", name)
