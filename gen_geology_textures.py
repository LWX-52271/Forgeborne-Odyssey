"""Generate missing geology rock textures (16x16) and assemble the canonical
textures/block/geology set for Phase 1-2 rocks.

Rocks with an existing dedicated texture are copied verbatim; the 9 rocks that
have no artwork yet are generated procedurally (soft noise + rock-specific
patterns) and downscaled to 16x16 to match the existing soft style.
"""
import os
import shutil
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

SRC = 'src/main/resources/assets/forgeborneodyssey/textures/block'
OUT = os.environ.get('GEO_OUT', '_geo_preview/geology')
os.makedirs(OUT, exist_ok=True)

# rock -> existing source texture (copied as-is)
EXISTING = {
    'conglomerate': 'conglomerate_block',
    'sandstone': 'sandstone_block',
    'siltstone': 'siltstone_block',
    'shale': 'shale_block',
    'mudstone': 'mudstone_block',
    'limestone': 'limestone_block',
    'dolomite': 'dolomite_block',
    'quartzite': 'quartzite_block',
    'marble': 'marble_block',
    'slate': 'slate_block',
    'gabbro': 'gabbro',
    'granodiorite': 'granodiorite',
    'peridotite': 'peridotite',
    'rhyolite': 'rhyolite',
    'fault_breccia': 'fault_breccia',
    'cataclasite': 'cataclasite',
    'mylonite': 'mylonite',
}

N = 64  # generation resolution, downscaled to 16


def value_noise(shape, cells, rng):
    """Smooth value noise: random grid at `cells` resolution, bicubic upsample."""
    h, w = shape
    gh, gw = max(2, cells), max(2, cells)
    grid = rng.random((gh, gw))
    img = Image.fromarray((grid * 255).astype(np.uint8), mode='L')
    img = img.resize((w, h), Image.BICUBIC)
    return np.asarray(img, dtype=np.float32) / 255.0


def fbm(shape, rng, base_cells=3, octaves=3, persistence=0.5):
    total = np.zeros(shape, dtype=np.float32)
    amp = 1.0
    norm = 0.0
    cells = base_cells
    for _ in range(octaves):
        total += amp * value_noise(shape, cells, rng)
        norm += amp
        amp *= persistence
        cells *= 2
    return total / norm


def shade(base, delta):
    base = np.asarray(base, dtype=np.float32)
    return np.clip(base[None, None, :] + delta[..., None], 0, 255)


def bands(shape, rng, freq, angle=0.0, wobble=1.0):
    """Horizontal (or rotated) sedimentary laminae in [-1, 1]."""
    h, w = shape
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    t = (xx * np.cos(angle) + yy * np.sin(angle)) / w
    phase = 2 * np.pi * freq * t + wobble * fbm(shape, rng, 2, 2) * 3.0
    return np.sin(phase)


def speckle(shape, rng, count, radius=0.6, color=None, canvas=None, alpha_img=None):
    """Draw small dots; used for crystal specks / fossil flecks."""
    h, w = shape
    img = canvas if canvas is not None else Image.new('RGB', (w, h))
    draw = ImageDraw.Draw(img)
    for _ in range(count):
        x, y = rng.integers(0, w), rng.integers(0, h)
        r = max(1, int(radius + rng.random() * radius))
        col = color if color else tuple(int(v) for v in rng.integers(0, 255, 3))
        if rng.random() < 0.5:
            col = tuple(int(min(255, c + rng.integers(10, 40))) for c in col)
        else:
            col = tuple(int(max(0, c - rng.integers(10, 40))) for c in col)
        draw.ellipse([x - r, y - r, x + r, y + r], fill=col)
    return img


def clast_texture(shape, rng, base, clast_colors, count, rmin, rmax, matrix_amp=10):
    h, w = shape
    matrix = shade(base, (fbm(shape, rng, 4, 3) - 0.5) * 2 * matrix_amp)
    img = Image.fromarray(matrix.astype(np.uint8), 'RGB')
    draw = ImageDraw.Draw(img)
    for _ in range(count):
        x, y = rng.integers(-4, w + 4), rng.integers(-4, h + 4)
        rx, ry = rng.integers(rmin, rmax + 1), rng.integers(rmin, rmax + 1)
        col = clast_colors[rng.integers(0, len(clast_colors))]
        col = tuple(int(np.clip(c + rng.integers(-12, 13), 0, 255)) for c in col)
        draw.ellipse([x - rx, y - ry, x + rx, y + ry], fill=col)
    img = img.filter(ImageFilter.GaussianBlur(1.2))
    return np.asarray(img, dtype=np.float32)


def vein_texture(shape, rng, base, vein_color, amp=8):
    h, w = shape
    n = fbm(shape, rng, 3, 3)
    ridges = np.abs(np.sin((n - 0.5) * 14.0))
    v = np.clip(1.0 - ridges * 2.2, 0, 1)  # thin bright curves
    delta = (fbm(shape, rng, 5, 3) - 0.5) * 2 * amp
    img = shade(base, delta)
    vc = np.asarray(vein_color, dtype=np.float32)
    img = img * (1 - v[..., None] * 0.55) + vc[None, None, :] * (v[..., None] * 0.55)
    return img


def finalize(img, seed_name):
    """Downscale to 16x16, keep alpha opaque."""
    img = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB')
    img = img.resize((16, 16), Image.LANCZOS)
    img = img.convert('RGBA')
    return img


def gen_boulder_conglomerate(rng):
    shape = (N, N)
    return clast_texture(shape, rng, (112, 94, 80),
                         [(160, 140, 118), (88, 76, 68), (180, 160, 138), (128, 108, 92)],
                         count=7, rmin=9, rmax=14)


def gen_claystone(rng):
    shape = (N, N)
    delta = (fbm(shape, rng, 3, 3) - 0.5) * 2 * 14
    img = shade((168, 164, 156), delta)
    # faint horizontal bedding
    b = bands(shape, rng, 2.0, wobble=0.6)
    img += b[..., None] * 6.0
    return img


def gen_chert(rng):
    shape = (N, N)
    n = fbm(shape, rng, 3, 3)
    delta = (n - 0.5) * 2 * 12
    img = shade((94, 98, 101), delta)
    # broad conchoidal sheen
    sheen = np.clip((fbm(shape, rng, 2, 2) - 0.35) * 2.2, 0, 1)
    img = img * (1 - sheen[..., None] * 0.18) + np.asarray((132, 136, 138))[None, None, :] * (sheen[..., None] * 0.18)
    return img


def gen_chalk(rng):
    shape = (N, N)
    delta = (fbm(shape, rng, 4, 3) - 0.5) * 2 * 10
    img = shade((231, 228, 220), delta)
    # faint powdery bedding + tiny carbonate flecks
    img += bands(shape, rng, 1.8, wobble=0.5)[..., None] * 3.0
    for _ in range(60):
        x, y = int(rng.integers(0, N)), int(rng.integers(0, N))
        img[y, x] += 8 if rng.random() < 0.5 else -10
    return img


def gen_phyllite(rng):
    shape = (N, N)
    delta = (fbm(shape, rng, 4, 3) - 0.5) * 2 * 14
    img = shade((116, 121, 107), delta)
    b = bands(shape, rng, 2.2, angle=np.deg2rad(20), wobble=1.0)
    img += b[..., None] * 6.0
    sheen = np.clip(bands(shape, rng, 7.0, angle=np.deg2rad(28), wobble=0.7), 0.55, 1.0) - 0.55
    img += sheen[..., None] * np.asarray((172, 178, 158))[None, None, :] * 0.9
    return img


def gen_schist(rng):
    shape = (N, N)
    delta = (fbm(shape, rng, 4, 3) - 0.5) * 2 * 16
    img = shade((148, 148, 145), delta)
    b = bands(shape, rng, 3.0, angle=np.deg2rad(18), wobble=1.2)
    img += b[..., None] * 8.0
    # mica glints
    for _ in range(48):
        x, y = rng.integers(0, N), rng.integers(0, N)
        if rng.random() < 0.55:
            img[max(0, y - 1):y + 1, max(0, x - 1):x + 1] += 26
    return img


def gen_gneiss(rng):
    shape = (N, N)
    delta = (fbm(shape, rng, 3, 3) - 0.5) * 2 * 12
    img = shade((164, 160, 156), delta)
    b = bands(shape, rng, 1.6, angle=np.deg2rad(4), wobble=2.4)
    light = np.clip(b, 0, 1)
    dark = np.clip(-b, 0, 1)
    img = img * (1 - light[..., None] * 0.35) + np.asarray((202, 198, 190))[None, None, :] * (light[..., None] * 0.35)
    img = img * (1 - dark[..., None] * 0.40) + np.asarray((96, 92, 90))[None, None, :] * (dark[..., None] * 0.40)
    return img


def gen_amphibolite(rng):
    shape = (N, N)
    delta = (fbm(shape, rng, 4, 3) - 0.5) * 2 * 18
    img = shade((64, 71, 57), delta)
    pil = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB')
    draw = ImageDraw.Draw(pil)
    # hornblende needles (short bright/dark dashes)
    for _ in range(90):
        x, y = int(rng.integers(0, N)), int(rng.integers(0, N))
        length = int(rng.integers(2, 6))
        ang = float(rng.random() * np.pi)
        col = (116, 132, 96) if rng.random() < 0.5 else (30, 34, 28)
        draw.line([x, y, int(x + np.cos(ang) * length), int(y + np.sin(ang) * length)],
                  fill=col, width=1)
    pil = pil.filter(ImageFilter.GaussianBlur(0.5))
    return np.asarray(pil, dtype=np.float32)


def gen_granulite(rng):
    shape = (N, N)
    delta = (fbm(shape, rng, 3, 3) - 0.5) * 2 * 18
    img = shade((162, 148, 132), delta)
    # granular feldspar/quartz specks
    specks = np.zeros((N, N), dtype=np.float32)
    for _ in range(220):
        x, y = rng.integers(0, N), rng.integers(0, N)
        specks[y, x] = 1.0
    specks_img = Image.fromarray((specks * 255).astype(np.uint8), 'L').filter(ImageFilter.GaussianBlur(0.6))
    s = np.asarray(specks_img, dtype=np.float32) / 255.0
    img = img * (1 - s[..., None] * 0.32) + np.asarray((206, 196, 178))[None, None, :] * (s[..., None] * 0.32)
    return img


GENERATORS = {
    'boulder_conglomerate': gen_boulder_conglomerate,
    'claystone': gen_claystone,
    'chert': gen_chert,
    'chalk': gen_chalk,
    'phyllite': gen_phyllite,
    'schist': gen_schist,
    'gneiss': gen_gneiss,
    'amphibolite': gen_amphibolite,
    'granulite': gen_granulite,
}


def make_preview(rocks):
    """Contact sheet (6x scaled, labelled) for visual review."""
    scale = 6
    cell_w, cell_h = 16 * scale + 10, 16 * scale + 20
    cols = 6
    rows = (len(rocks) + cols - 1) // cols
    sheet = Image.new('RGB', (cols * cell_w, rows * cell_h), (32, 32, 34))
    draw = ImageDraw.Draw(sheet)
    for i, rock in enumerate(rocks):
        img = Image.open(os.path.join(OUT, rock + '.png')).convert('RGB')
        img = img.resize((16 * scale, 16 * scale), Image.NEAREST)
        x = (i % cols) * cell_w + 5
        y = (i // cols) * cell_h + 4
        sheet.paste(img, (x, y))
        draw.text((x, y + 16 * scale + 2), rock[:22], fill=(220, 220, 220))
    sheet.save(os.path.join(OUT, '..', 'geo_preview_sheet.png'))


def main():
    # 1. Copy existing artwork under canonical names
    for rock, src in EXISTING.items():
        dst = os.path.join(OUT, rock + '.png')
        shutil.copyfile(os.path.join(SRC, src + '.png'), dst)

    # 2. Generate the missing ones deterministically (seed from name)
    for rock, fn in GENERATORS.items():
        rng = np.random.default_rng(sum(ord(c) * (i + 7) for i, c in enumerate(rock)))
        img = finalize(fn(rng), rock)
        img.save(os.path.join(OUT, rock + '.png'))

    rocks = sorted(list(EXISTING) + list(GENERATORS))
    make_preview(rocks)

    print('geology textures:', len(os.listdir(OUT)))
    print(rocks)


if __name__ == '__main__':
    main()
