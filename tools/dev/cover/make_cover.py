"""封面生成器 v2：熔炼炉更新。
用法：python make_cover.py [标题] [输出路径]
"""
import math
import random
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H = 1146, 717
FONT_BOLD = r"C:\Windows\Fonts\msyhbd.ttc"
FONT_REG = r"C:\Windows\Fonts\msyh.ttc"

GROUND_Y = 622
BX0, BX1 = 700, 1030          # 炉体左右
BY0, BY1 = 300, GROUND_Y      # 炉体上下
MX0, MX1 = 802, 952           # 炉口
MY0, MY1 = 498, GROUND_Y


def font(size, bold=True):
    for path in ((FONT_BOLD, FONT_REG) if bold else (FONT_REG, FONT_BOLD)):
        try:
            return ImageFont.truetype(path, size)
        except OSError:
            continue
    return ImageFont.load_default()


def radial_rgb(size, center, inner, outer, power=1.0, scale=6):
    w, h = size
    sw, sh = max(2, w // scale), max(2, h // scale)
    small = Image.new("RGB", (sw, sh))
    px = small.load()
    cx, cy = center[0] / scale, center[1] / scale
    maxr = math.hypot(sw, sh)
    for y in range(sh):
        for x in range(sw):
            t = min(1.0, math.hypot(x - cx, y - cy) / maxr) ** power
            px[x, y] = tuple(int(inner[i] + (outer[i] - inner[i]) * t) for i in range(3))
    return small.resize(size, Image.BICUBIC).filter(ImageFilter.GaussianBlur(scale))


def glow(size, center, radius, color, a_max, power=1.6, scale=6):
    w, h = size
    sw, sh = max(2, w // scale), max(2, h // scale)
    small = Image.new("RGBA", (sw, sh), (0, 0, 0, 0))
    px = small.load()
    cx, cy = center[0] / scale, center[1] / scale
    r = max(1.0, radius / scale)
    for y in range(sh):
        for x in range(sw):
            d = math.hypot(x - cx, y - cy) / r
            if d >= 1.0:
                continue
            px[x, y] = (color[0], color[1], color[2], int(a_max * (1.0 - d) ** power))
    return small.resize(size, Image.BICUBIC).filter(ImageFilter.GaussianBlur(scale))


def bricks(d, x0, x1, y0, y1, rng, base, rows=5):
    row_h = (y1 - y0) / rows
    for r in range(rows):
        ry0 = y0 + r * row_h
        ry1 = ry0 + row_h
        shade = tuple(max(0, int(c - r * 2 + rng.randint(-7, 7))) for c in base)
        offset = (-1) ** r * rng.randint(0, 26)
        x = x0 + offset
        first = True
        while x < x1:
            w = rng.randint(64, 122)
            xa, xb = max(x0, x), min(x + w, x1)
            if xb - xa > 12:
                c = tuple(max(0, min(255, shade[i] + rng.randint(-8, 8))) for i in range(3))
                d.rectangle([xa, ry0 + 1, xb - 2, ry1 - 2], fill=c)
                d.line([xa, ry0 + 2, xb - 2, ry0 + 2], fill=tuple(min(255, v + 13) for v in c))
                d.line([xa, ry1 - 3, xb - 2, ry1 - 3], fill=tuple(max(0, v - 12) for v in c))
            x += w
        _ = first


def ingot(d, x, y, w, h, dark=(150, 74, 30), mid=(196, 108, 46), top=(236, 156, 88)):
    d.polygon([(x, y + h * 0.32), (x + w * 0.11, y), (x + w * 0.89, y), (x + w, y + h * 0.32),
               (x + w * 0.89, y + h), (x + w * 0.11, y + h)], fill=mid)
    d.polygon([(x + w * 0.11, y), (x + w * 0.89, y), (x + w * 0.89, y + h * 0.30),
               (x + w * 0.11, y + h * 0.30)], fill=top)
    d.polygon([(x, y + h * 0.32), (x + w * 0.11, y + h * 0.30), (x + w * 0.11, y + h),
               (x, y + h * 0.32)], fill=dark)
    d.line([(x + w * 0.14, y + h * 0.68), (x + w * 0.86, y + h * 0.68)], fill=(118, 54, 20), width=2)


def make(title, out, subtitle="熔炼炉更新 · v0.1.18"):
    rng = random.Random(2026)

    # ---------- 背景 ----------
    base = radial_rgb((W, H), (880, 610), (30, 17, 10), (3, 2, 2), power=0.85)

    # 地面
    g = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(g).polygon([(0, GROUND_Y + 6), (W, GROUND_Y - 8), (W, H), (0, H)],
                              fill=(20, 15, 11, 255))
    base = Image.alpha_composite(base.convert("RGBA"), g).convert("RGB")

    # 地面被火光打亮的一圈
    base = Image.alpha_composite(base.convert("RGBA"),
                                 glow((W, H), (876, GROUND_Y + 10), 330, (255, 140, 50), 70, 1.7)).convert("RGB")

    # ---------- 烟 ----------
    smoke = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(smoke)
    for i in range(12):
        x = 876 + rng.randint(-18, 18) + int(i * 6.5)
        y = 292 - i * 24
        r = 22 + i * 8
        sd.ellipse([x - r, y - r * 0.68, x + r, y + r * 0.68],
                   fill=(64, 58, 52, max(0, 44 - i * 3)))
    smoke = smoke.filter(ImageFilter.GaussianBlur(11))
    base = Image.alpha_composite(base.convert("RGBA"), smoke).convert("RGB")

    # ---------- 炉体 ----------
    lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    bricks(d, BX0, BX1, BY0, BY1, rng, (46, 39, 33), rows=5)

    # 炉口石框
    d.pieslice([MX0 - 16, MY0 - 16, MX1 + 16, MY1], 180, 360, fill=(30, 24, 19))
    d.rectangle([MX0 - 16, (MY0 + MY1) // 2, MX1 + 16, MY1], fill=(30, 24, 19))

    # 顶部开口
    d.rectangle([820, 286, 946, 306], fill=(26, 21, 17))
    d.rectangle([832, 292, 934, 306], fill=(9, 7, 6))
    base = Image.alpha_composite(base.convert("RGBA"), lay).convert("RGB")

    # ---------- 火光 ----------
    base = Image.alpha_composite(base.convert("RGBA"),
                                 glow((W, H), (876, 600), 560, (255, 128, 44), 52, 1.9)).convert("RGB")
    base = Image.alpha_composite(base.convert("RGBA"),
                                 glow((W, H), (876, 580), 260, (255, 170, 76), 130, 1.8)).convert("RGB")

    # 炉口内腔 + 火舌
    fire = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fire)
    fd.pieslice([MX0, MY0, MX1, MY1], 180, 360, fill=(255, 196, 112, 255))
    fd.rectangle([MX0, (MY0 + MY1) // 2, MX1, MY1], fill=(255, 196, 112, 255))
    fd.ellipse([MX0 + 14, MY0 + 26, MX1 - 14, MY1 - 4], fill=(255, 236, 186, 255))
    for i in range(5):
        cx = MX0 + 22 + i * 27 + rng.randint(-6, 6)
        hgt = rng.randint(30, 62)
        fd.ellipse([cx - 11, MY0 + 34 - hgt, cx + 11, MY0 + 46], fill=(255, 208, 124, 190))
    fire = fire.filter(ImageFilter.GaussianBlur(6))
    base = Image.alpha_composite(base.convert("RGBA"), fire).convert("RGB")

    # 炉壁被烧红的边缘
    hot = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    hd = ImageDraw.Draw(hot)
    hd.arc([MX0 - 16, MY0 - 16, MX1 + 16, MY1], 190, 350, fill=(255, 120, 50, 120), width=5)
    hot = hot.filter(ImageFilter.GaussianBlur(4))
    base = Image.alpha_composite(base.convert("RGBA"), hot).convert("RGB")

    # ---------- 火星 ----------
    sp = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    pd = ImageDraw.Draw(sp)
    for _ in range(72):
        t = rng.random() ** 1.5
        x = 876 + rng.gauss(0, 38 + t * 66)
        y = 596 - t * 280
        r = 1.0 + (1 - t) * 2.1
        col = rng.choice([(255, 224, 150), (255, 180, 88), (255, 138, 48)])
        pd.ellipse([x - r, y - r, x + r, y + r], fill=col + (int(210 * (1 - t * 0.55)),))
    base = Image.alpha_composite(base.convert("RGBA"), sp.filter(ImageFilter.GaussianBlur(0.5))).convert("RGB")

    # ---------- 铜锭 ----------
    ing = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    idr = ImageDraw.Draw(ing)
    idr.ellipse([604, 664, 780, 700], fill=(0, 0, 0, 110))
    ingot(idr, 628, 640, 108, 50)
    ingot(idr, 716, 654, 96, 44)
    base = Image.alpha_composite(base.convert("RGBA"), ing).convert("RGB")

    # ---------- 文字 ----------
    txt = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    td = ImageDraw.Draw(txt)
    big_size = 150 if len(title) <= 4 else 116
    big = font(big_size, True)
    x0, y0 = 66, 106
    td.text((x0, y0), title, font=big, fill=(255, 248, 238, 255),
            stroke_width=10, stroke_fill=(26, 14, 6, 255))

    under = y0 + int(big_size * 1.42)
    td.rectangle([x0 + 2, under, x0 + 96, under + 4], fill=(244, 152, 66, 255))
    td.text((x0 + 2, under + 18), "FORGEBORNE ODYSSEY", font=font(30, True),
            fill=(246, 194, 134, 255), stroke_width=3, stroke_fill=(24, 13, 5, 255))
    td.text((x0 + 2, under + 60), subtitle, font=font(23, False),
            fill=(198, 162, 124, 255), stroke_width=3, stroke_fill=(24, 13, 5, 255))

    base = Image.alpha_composite(base.convert("RGBA"), txt.filter(ImageFilter.GaussianBlur(16))).convert("RGB")
    base = Image.alpha_composite(base.convert("RGBA"), txt).convert("RGB")

    # ---------- 暗角 ----------
    mask = Image.new("L", (W, H), 0)
    md = ImageDraw.Draw(mask)
    md.ellipse([int(-W * 0.12), int(-H * 0.16), int(W * 1.12), int(H * 1.16)], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(110))
    dark = Image.new("RGB", (W, H), (2, 2, 2))
    base = Image.composite(base, dark, mask)

    base.save(out, "PNG")
    print("saved", out)


if __name__ == "__main__":
    t = sys.argv[1] if len(sys.argv) > 1 else "能烧铜了"
    o = sys.argv[2] if len(sys.argv) > 2 else "cover.png"
    make(t, o)
