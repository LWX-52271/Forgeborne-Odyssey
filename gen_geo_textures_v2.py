"""Redraw the 28 geology rock textures (16x16) with one consistent procedural style.

v3 tuning notes: frequencies are chosen for a 16 px footprint (no high-freq
aliasing), features blend into a shared base colour instead of overlaying
saturated specks, and the downscaled result gets a mild contrast pass only.
"""
import os
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageEnhance

ROOT = os.path.dirname(os.path.abspath(__file__))
OUT_ASSETS = os.path.join(ROOT, 'src/main/resources/assets/forgeborneodyssey/textures/block/geology')
PREVIEW_DIR = os.path.join(ROOT, '_geo_preview')
os.makedirs(PREVIEW_DIR, exist_ok=True)

N = 128
SCALE = 6


def value_noise(shape, cells, rng):
    h, w = shape
    grid = rng.random((max(2, cells), max(2, cells)))
    img = Image.fromarray((grid * 255).astype(np.uint8), 'L')
    return np.asarray(img.resize((w, h), Image.BICUBIC), dtype=np.float32) / 255.0


def fbm(shape, rng, base_cells=3, octaves=3, persistence=0.5):
    total = np.zeros(shape, dtype=np.float32)
    amp, norm, cells = 1.0, 0.0, base_cells
    for _ in range(octaves):
        total += amp * value_noise(shape, cells, rng)
        norm += amp
        amp *= persistence
        cells *= 2
    return total / norm


def to_pil(img):
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB')


def blur(img, r):
    return np.asarray(to_pil(img).filter(ImageFilter.GaussianBlur(r)), dtype=np.float32)


def base_image(color, rng, amp=8.0, cells=3):
    d = (fbm((N, N), rng, cells, 3) - 0.5) * 2 * amp
    return np.clip(np.asarray(color, np.float32)[None, None, :] + d[..., None], 0, 255)


def bands(shape, rng, freq, angle_deg=0.0, wobble=0.8, warp=2.0):
    h, w = shape
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    a = np.deg2rad(angle_deg)
    t = (yy * np.cos(a) + xx * np.sin(a)) / w
    return np.sin(2 * np.pi * freq * t + wobble * fbm(shape, rng, 2, 2) * warp)


def blend(img, mask, color, strength):
    m = np.clip(mask, 0, 1)[..., None]
    c = np.asarray(color, np.float32)[None, None, :]
    return img * (1 - m * strength) + c * (m * strength)


def add_laminae(img, rng, freq, amp, angle_deg=0.0, wobble=0.8, warp=2.0):
    return img + bands((N, N), rng, freq, angle_deg, wobble, warp)[..., None] * amp


def specks(img, rng, count, color, radius=1, spread=8):
    out = img.copy()
    base = np.asarray(color, np.float32)
    for _ in range(count):
        x, y = int(rng.integers(0, N)), int(rng.integers(0, N))
        r = max(1, int(radius + rng.random() * radius))
        c = np.clip(base + rng.integers(-spread, spread + 1), 0, 255)
        out[max(0, y - r):y + r, max(0, x - r):x + r] = c
    return out


def glints(img, rng, count, color, strength=0.18):
    out = img.copy()
    c = np.asarray(color, np.float32)
    for _ in range(count):
        x, y = int(rng.integers(0, N)), int(rng.integers(0, N))
        r = int(rng.integers(1, 3))
        out[max(0, y - r):y + r, max(0, x - r):x + r] = (
            out[max(0, y - r):y + r, max(0, x - r):x + r] * (1 - strength) + c * strength)
    return out


def clasts(rng, base, colors, count, rmin, rmax, matrix_amp=8, sharp=0.8, angular=False):
    img = base_image(base, rng, amp=matrix_amp, cells=4)
    pil = to_pil(img)
    d = ImageDraw.Draw(pil)
    for _ in range(count):
        x, y = rng.integers(-8, N + 8), rng.integers(-8, N + 8)
        rx, ry = rng.integers(rmin, rmax + 1), rng.integers(rmin, rmax + 1)
        col = colors[rng.integers(0, len(colors))]
        col = tuple(int(np.clip(c + rng.integers(-8, 9), 0, 255)) for c in col)
        if angular:
            d.polygon([(x + rng.integers(-rx, rx), y + rng.integers(-ry, ry)) for _ in range(5)], fill=col)
        else:
            d.ellipse([x - rx, y - ry, x + rx, y + ry], fill=col)
    return blur(np.asarray(pil, np.float32), sharp)


# ------------------------------------------------------------------ rocks
def g_conglomerate(rng):
    return clasts(rng, (118, 108, 96),
                  [(146, 136, 122), (94, 88, 82), (166, 156, 140), (128, 120, 110)],
                  count=20, rmin=7, rmax=14)


def g_boulder_conglomerate(rng):
    img = clasts(rng, (104, 94, 84),
                 [(138, 126, 110), (82, 76, 70), (158, 146, 128), (116, 106, 96)],
                 count=8, rmin=14, rmax=26, sharp=1.0)
    pil = to_pil(img)
    d = ImageDraw.Draw(pil)
    for _ in range(3):
        pts = [(int(rng.integers(0, N)), int(rng.integers(0, N))) for _ in range(3)]
        d.line(pts, fill=(66, 60, 54), width=2)
    return blur(np.asarray(pil, np.float32), 0.8)


def g_sandstone(rng):
    img = base_image((198, 180, 148), rng, amp=8, cells=5)
    img = add_laminae(img, rng, 2.5, 3.0, wobble=0.6, warp=2.2)
    img = add_laminae(img, rng, 7.0, 1.5, wobble=0.4, warp=1.0)
    return glints(img, rng, 120, (222, 208, 182), 0.15)


def g_siltstone(rng):
    img = base_image((176, 162, 138), rng, amp=7, cells=5)
    return add_laminae(img, rng, 4.0, 5, wobble=0.4, warp=1.6)


def g_shale(rng):
    img = base_image((86, 86, 84), rng, amp=8, cells=4)
    img = add_laminae(img, rng, 5.0, 9, angle_deg=6, wobble=0.3, warp=1.2)
    return blend(img, np.clip(bands((N, N), rng, 5.0, 6, 0.3, 1.2), 0, 1), (128, 126, 120), 0.18)


def g_mudstone(rng):
    img = base_image((124, 118, 108), rng, amp=7, cells=4)
    return add_laminae(img, rng, 2.5, 4, wobble=0.5, warp=2.0)


def g_claystone(rng):
    img = base_image((154, 150, 142), rng, amp=6, cells=3)
    return add_laminae(img, rng, 2.0, 3, wobble=0.6, warp=2.5)


def g_chalk(rng):
    img = base_image((228, 225, 216), rng, amp=6, cells=5)
    img = add_laminae(img, rng, 2.0, 2, wobble=0.5, warp=2.0)
    return specks(img, rng, 90, (222, 218, 208), radius=1, spread=6)


def g_chert(rng):
    img = base_image((92, 96, 100), rng, amp=8, cells=3)
    n = fbm((N, N), rng, 2, 2)
    arcs = np.abs(np.sin((n - 0.5) * 9.0))
    s = np.clip(1.0 - arcs * 1.8, 0, 1)
    return blend(img, s, (124, 128, 130), 0.22)


def g_limestone(rng):
    img = base_image((178, 176, 166), rng, amp=7, cells=5)
    img = add_laminae(img, rng, 3.0, 3, wobble=0.5, warp=2.0)
    img = specks(img, rng, 110, (204, 200, 188), radius=1, spread=10)
    return specks(img, rng, 26, (146, 144, 134), radius=1, spread=8)


def g_dolomite(rng):
    img = base_image((188, 176, 156), rng, amp=7, cells=6)
    img = specks(img, rng, 180, (204, 192, 170), radius=1, spread=8)
    return specks(img, rng, 60, (166, 154, 136), radius=1, spread=8)


def g_marble(rng):
    img = base_image((226, 224, 216), rng, amp=6, cells=3)
    n = fbm((N, N), rng, 2, 3)
    ridges = np.abs(np.sin((n - 0.5) * 14.0))
    v = np.clip(1.0 - ridges * 2.0, 0, 1)
    return blend(img, v, (168, 166, 160), 0.35)


def g_quartzite(rng):
    img = base_image((180, 180, 178), rng, amp=7, cells=4)
    img = blend(img, np.clip(bands((N, N), rng, 4.0, 0, 0.8, 2.0) * 0.5 + 0.5, 0.45, 1.0) - 0.45, (206, 206, 202), 0.25)
    return glints(img, rng, 90, (212, 212, 208), 0.2)


def g_slate(rng):
    img = base_image((72, 78, 88), rng, amp=7, cells=4)
    img = add_laminae(img, rng, 5.0, 8, angle_deg=8, wobble=0.25, warp=1.0)
    return blend(img, np.clip(bands((N, N), rng, 9.0, 8, 0.2, 1.0), 0, 1), (116, 124, 134), 0.16)


def g_phyllite(rng):
    img = base_image((116, 122, 110), rng, amp=7, cells=4)
    img = add_laminae(img, rng, 3.5, 5, angle_deg=16, wobble=0.8, warp=2.0)
    return blend(img, np.clip(bands((N, N), rng, 6.0, 16, 0.7, 1.6) * 0.5 + 0.5, 0.5, 1.0) - 0.5,
                 (168, 176, 158), 0.35)


def g_schist(rng):
    img = base_image((146, 146, 142), rng, amp=8, cells=4)
    img = add_laminae(img, rng, 4.0, 6, angle_deg=14, wobble=0.8, warp=2.2)
    img = glints(img, rng, 120, (196, 196, 190), 0.22)
    return blend(img, np.clip(bands((N, N), rng, 7.0, 14, 0.7, 1.8) * 0.5 + 0.5, 0.5, 1.0) - 0.5,
                 (198, 198, 192), 0.22)


def g_gneiss(rng):
    img = base_image((164, 160, 152), rng, amp=7, cells=3)
    b = bands((N, N), rng, 2.2, 4, 1.6, 2.4)
    img = blend(img, np.clip(b, 0, 1), (204, 198, 186), 0.34)
    return blend(img, np.clip(-b, 0, 1), (94, 90, 88), 0.40)


def g_amphibolite(rng):
    img = base_image((64, 72, 58), rng, amp=8, cells=4)
    pil = to_pil(img)
    d = ImageDraw.Draw(pil)
    for _ in range(90):
        x, y = int(rng.integers(0, N)), int(rng.integers(0, N))
        ln = int(rng.integers(3, 8))
        ang = float(rng.random() * np.pi)
        col = (104, 118, 84) if rng.random() < 0.5 else (36, 40, 32)
        d.line([x, y, int(x + np.cos(ang) * ln), int(y + np.sin(ang) * ln)], fill=col, width=1)
    return blur(np.asarray(pil, np.float32), 0.5)


def g_granulite(rng):
    img = base_image((168, 154, 136), rng, amp=9, cells=4)
    img = specks(img, rng, 180, (200, 190, 172), radius=1, spread=10)
    return specks(img, rng, 80, (138, 126, 110), radius=1, spread=8)


def g_hornfels(rng):
    img = base_image((78, 74, 68), rng, amp=6, cells=6)
    img = specks(img, rng, 120, (108, 102, 92), radius=1, spread=8)
    return add_laminae(img, rng, 2.0, 2, wobble=0.8, warp=2.0)


def g_spotted_slate(rng):
    img = base_image((92, 96, 102), rng, amp=7, cells=5)
    img = add_laminae(img, rng, 4.0, 4, angle_deg=8, wobble=0.4, warp=1.6)
    pil = to_pil(img)
    d = ImageDraw.Draw(pil)
    for _ in range(40):
        x, y = int(rng.integers(0, N)), int(rng.integers(0, N))
        r = int(rng.integers(2, 4))
        d.ellipse([x - r, y - r, x + r, y + r], fill=(66, 66, 70))
    return blur(np.asarray(pil, np.float32), 0.7)


def g_gabbro(rng):
    img = base_image((62, 66, 64), rng, amp=7, cells=5)
    img = specks(img, rng, 200, (110, 116, 112), radius=1, spread=12)
    return specks(img, rng, 110, (38, 40, 40), radius=1, spread=8)


def g_granodiorite(rng):
    img = base_image((170, 168, 162), rng, amp=8, cells=5)
    img = specks(img, rng, 220, (204, 200, 190), radius=1, spread=10)
    img = specks(img, rng, 130, (56, 56, 58), radius=1, spread=8)
    return specks(img, rng, 60, (128, 120, 112), radius=1, spread=8)


def g_rhyolite(rng):
    img = base_image((188, 166, 154), rng, amp=7, cells=4)
    img = add_laminae(img, rng, 3.0, 5, wobble=1.0, warp=2.8)
    return glints(img, rng, 70, (214, 200, 190), 0.2)


def g_peridotite(rng):
    img = base_image((58, 68, 56), rng, amp=7, cells=5)
    img = specks(img, rng, 160, (82, 118, 78), radius=1, spread=14)
    return specks(img, rng, 80, (36, 40, 36), radius=1, spread=8)


def g_fault_breccia(rng):
    img = clasts(rng, (104, 96, 88),
                 [(138, 128, 116), (80, 76, 70), (160, 148, 132), (114, 106, 96)],
                 count=34, rmin=3, rmax=8, sharp=0.8, angular=True)
    return add_laminae(img, rng, 4.0, 4, angle_deg=28, wobble=0.6, warp=1.5)


def g_cataclasite(rng):
    img = base_image((108, 106, 102), rng, amp=5, cells=6)
    img = clasts(rng, (108, 106, 102),
                 [(132, 128, 120), (88, 86, 82), (118, 114, 108)],
                 count=50, rmin=2, rmax=4, sharp=0.6, angular=True)
    return add_laminae(img, rng, 6.0, 4, angle_deg=24, wobble=0.4, warp=1.2)


def g_mylonite(rng):
    img = base_image((126, 126, 122), rng, amp=6, cells=5)
    img = add_laminae(img, rng, 6.0, 8, angle_deg=20, wobble=0.3, warp=1.0)
    return blend(img, np.clip(bands((N, N), rng, 6.0, 20, 0.3, 1.0) * 0.5 + 0.5, 0.5, 1.0) - 0.5,
                 (176, 176, 172), 0.28)


GENERATORS = {
    'conglomerate': g_conglomerate,
    'boulder_conglomerate': g_boulder_conglomerate,
    'sandstone': g_sandstone,
    'siltstone': g_siltstone,
    'shale': g_shale,
    'mudstone': g_mudstone,
    'claystone': g_claystone,
    'chalk': g_chalk,
    'chert': g_chert,
    'limestone': g_limestone,
    'dolomite': g_dolomite,
    'marble': g_marble,
    'quartzite': g_quartzite,
    'slate': g_slate,
    'phyllite': g_phyllite,
    'schist': g_schist,
    'gneiss': g_gneiss,
    'amphibolite': g_amphibolite,
    'granulite': g_granulite,
    'hornfels': g_hornfels,
    'spotted_slate': g_spotted_slate,
    'gabbro': g_gabbro,
    'granodiorite': g_granodiorite,
    'rhyolite': g_rhyolite,
    'peridotite': g_peridotite,
    'fault_breccia': g_fault_breccia,
    'cataclasite': g_cataclasite,
    'mylonite': g_mylonite,
}


# ------------------------------------------------------------ 16 px finishing
def grain16(pil, rng, dark, light, dark_col=None, light_col=None, spread=6):
    """Add 1 px mineral grains at final 16 px resolution for crystalline rocks."""
    img = np.asarray(pil.convert('RGB'), np.float32)
    base = img.mean((0, 1))
    dc = np.asarray(dark_col if dark_col else base * 0.80, np.float32)
    lc = np.asarray(light_col if light_col else base * 1.16, np.float32)
    for _ in range(dark):
        x, y = int(rng.integers(0, 16)), int(rng.integers(0, 16))
        img[y, x] = np.clip(dc + rng.integers(-spread, spread + 1), 0, 255)
    for _ in range(light):
        x, y = int(rng.integers(0, 16)), int(rng.integers(0, 16))
        img[y, x] = np.clip(lc + rng.integers(-spread, spread + 1), 0, 255)
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB')


def dashes16(pil, rng, count, col, spread=10, length=2):
    img = np.asarray(pil.convert('RGB'), np.float32)
    for _ in range(count):
        x, y = int(rng.integers(0, 16)), int(rng.integers(0, 16))
        c = np.clip(np.asarray(col, np.float32) + rng.integers(-spread, spread + 1), 0, 255)
        for k in range(length):
            yy, xx = (y + k) % 16, (x + (k // 2)) % 16
            img[yy, xx] = c
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB')


GRAIN = {
    'granodiorite': (18, 14),
    'gabbro': (16, 12),
    'granulite': (16, 10),
    'dolomite': (8, 8),
    'limestone': (6, 4),
    'peridotite': (12, 10),
    'hornfels': (10, 6),
    'cataclasite': (8, 5),
    'conglomerate': (6, 4),
    'marble': (3, 3),
    'slate': (0, 0),
    'fault_breccia': (8, 5),
    'rhyolite': (4, 3),
    'chert': (4, 3),
}


def seed_for(name):
    return sum(ord(c) * (i + 7) for i, c in enumerate(name))


def finalize(img):
    pil = to_pil(img).resize((16, 16), Image.LANCZOS)
    pil = ImageEnhance.Contrast(pil).enhance(1.06)
    return pil.convert('RGBA')


def make_sheet(names, outfile):
    cols = 7
    rows = (len(names) + cols - 1) // cols
    cw, ch = 16 * SCALE + 10, 16 * SCALE + 20
    sheet = Image.new('RGB', (cols * cw, rows * ch), (30, 30, 32))
    draw = ImageDraw.Draw(sheet)
    for i, name in enumerate(names):
        img = Image.open(os.path.join(PREVIEW_DIR, name + '.png')).convert('RGB')
        big = img.resize((16 * SCALE, 16 * SCALE), Image.NEAREST)
        x = (i % cols) * cw + 5
        y = (i // cols) * ch + 4
        sheet.paste(big, (x, y))
        draw.text((x, y + 16 * SCALE + 2), name, fill=(225, 225, 225))
    sheet.save(outfile)
    print('sheet:', outfile)


def main():
    install = '--install' in sys.argv
    for name, fn in GENERATORS.items():
        rng = np.random.default_rng(seed_for(name))
        img = finalize(fn(rng))
        g = GRAIN.get(name)
        if g and (g[0] or g[1]):
            img = grain16(img, rng, g[0], g[1])
        if name == 'amphibolite':
            img = dashes16(img, rng, 14, (110, 124, 90), spread=14, length=2)
        img = img.convert('RGBA')
        img.save(os.path.join(PREVIEW_DIR, name + '.png'))
        if install:
            img.save(os.path.join(OUT_ASSETS, name + '.png'))
    make_sheet(list(GENERATORS), os.path.join(PREVIEW_DIR, 'geo_preview_sheet_v2.png'))
    print(('installed %d -> ' % len(GENERATORS)) + OUT_ASSETS if install else 'preview only')


if __name__ == '__main__':
    main()
