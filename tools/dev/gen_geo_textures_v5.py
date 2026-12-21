"""v3: relief-lit procedural rock textures (closer to AI-generated quality).

Pipeline per rock:
  1. albedo  - multi-octave fBm + domain warp + rock-specific structures
               (Voronoi mineral grains, bedding, foliation, clasts, veins)
  2. height  - same field family, used to compute surface normals
  3. light   - directional Lambert relief + ambient occlusion in cracks,
               oriented specular streaks for micaceous rocks
  4. finalize- LANCZOS to 16 px + mild contrast

Samples mode draws a 6-rock sheet; --all renders every rock to preview dir;
--install writes into the mod assets.
"""
import os
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageEnhance

ROOT = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(ROOT, 'src/main/resources/assets/forgeborneodyssey/textures/block/geology')
PREV = os.path.join(ROOT, '_geo_preview')
os.makedirs(PREV, exist_ok=True)
N = 32
OUT = 16  # deliverable texture size (render stays at N)
SCALE = 9
LIGHT = np.array([-0.55, -0.75, 0.75], np.float32)  # upper-left light


# ------------------------------------------------------------------ fields
def vnoise(cells, rng, n=N):
    g = rng.random((max(2, cells), max(2, cells)))
    img = Image.fromarray((g * 255).astype(np.uint8), 'L').resize((n, n), Image.BICUBIC)
    return np.asarray(img, np.float32) / 255.0


def fbm(rng, base=3, octaves=4, persistence=0.55):
    t, amp, norm, cells = np.zeros((N, N), np.float32), 1.0, 0.0, base
    for _ in range(octaves):
        t += amp * vnoise(cells, rng)
        norm += amp
        amp *= persistence
        cells *= 2
    return t / norm


def warp(field, rng, amount=0.25, cells=3):
    dx = (fbm(rng, cells, 2) - 0.5) * 2 * amount
    dy = (fbm(rng, cells, 2) - 0.5) * 2 * amount
    yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
    xs = np.clip(xx + dx * N, 0, N - 1).astype(np.int32)
    ys = np.clip(yy + dy * N, 0, N - 1).astype(np.int32)
    return field[ys, xs]


def lerp(a, b, t):
    return a * (1 - t) + b * t


def col(c):
    return np.asarray(c, np.float32)


def albedo_from(color, delta_field, amp):
    return np.clip(col(color)[None, None, :] + delta_field[..., None] * amp, 0, 255)


def normalize(v):
    n = np.linalg.norm(v, axis=-1, keepdims=True)
    return v / np.maximum(n, 1e-6)


def relief(albedo, height, strength=1.0, light=LIGHT, ambient=0.72):
    gy, gx = np.gradient(height * strength)
    n = normalize(np.stack([-gx * 6.0, -gy * 6.0, np.ones_like(gx)], -1))
    diff = np.clip((n * light[None, None, :]).sum(-1), 0, 1)
    return np.clip(albedo * (ambient + (1.0 - ambient) * 2.0 * diff)[..., None], 0, 255)


def voronoi(rng, sites=9, jitter=0.9, aspect=1.0):
    """Jittered-site Voronoi: returns (cell_id, edge_mask, cell_center_dist)."""
    pts = np.stack([rng.random(sites) * N, rng.random(sites) * N], -1)
    pts[:, 0] *= aspect
    yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
    d = np.sqrt(((xx[..., None] - pts[:, 0]) ** 2) + (yy[..., None] - pts[:, 1]) ** 2)
    order = np.argsort(d, axis=-1)
    d1 = np.take_along_axis(d, order[..., :1], -1)[..., 0]
    d2 = np.take_along_axis(d, order[..., 1:2], -1)[..., 0]
    cell = order[..., 0]
    edge = np.clip(1.0 - (d2 - d1) / 2.2, 0, 1)
    return cell, edge, d1


def streak(rng, angle_deg, freq=10.0, warp_amt=0.6):
    yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
    a = np.deg2rad(angle_deg)
    t = (yy * np.cos(a) + xx * np.sin(a)) / N
    wob = (fbm(rng, 2, 2) - 0.5) * warp_amt
    return np.sin(2 * np.pi * freq * t + wob * 6.0)


def lat_noise(rng, size=64):
    return rng.random((size, size))


def samp_lat(lat, xs, ys):
    """Bilinear sample of a periodic random lattice; xs, ys are in lattice units."""
    n = lat.shape[0]
    x0 = np.floor(xs).astype(int); y0 = np.floor(ys).astype(int)
    fx = xs - x0; fy = ys - y0
    fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy)
    x0 %= n; y0 %= n; x1 = (x0 + 1) % n; y1 = (y0 + 1) % n
    return (lat[y0, x0] * (1 - fx) * (1 - fy) + lat[y0, x1] * fx * (1 - fy)
            + lat[y1, x0] * (1 - fx) * fy + lat[y1, x1] * fx * fy)


def aniso_fbm(rng, angle, freq, ratio=0.18, octaves=3, lat=None):
    """Foliar field: fbm stretched along the foliation direction (irregular bands)."""
    lat = lat if lat is not None else lat_noise(rng)
    gy, gx = np.mgrid[0:N, 0:N].astype(np.float32)
    x = gx / N * 2 - 1
    y = gy / N * 2 - 1
    a = np.deg2rad(angle)
    u = x * np.sin(a) + y * np.cos(a)   # varies across the layering
    v = x * np.cos(a) - y * np.sin(a)   # runs along it
    out = np.zeros((N, N), np.float32)
    amp, f = 1.0, freq
    for _ in range(octaves):
        out += amp * samp_lat(lat, (u * f + 50) % 64, (v * f * ratio + 50) % 64)
        amp *= 0.55; f *= 2.1
    return (out / 1.8525 - 0.5) * 2


# ------------------------------------------------------------------ rock builders
def build_clastic(rng, base, pal, clast_r=(7, 14), clast_n=18, matrix_amp=14):
    h = fbm(rng, 5, 4)
    alb = albedo_from(base, warp(h, rng, 0.05), matrix_amp)
    cell, edge, _ = voronoi(rng, sites=clast_n, jitter=1.0, aspect=1.0)
    # clasts as voronoi cells, random palette per cell
    rng_pal = rng.integers(0, len(pal), clast_n)
    clast_alb = np.stack([np.asarray(pal[i], np.float32) for i in rng_pal])[cell]
    m = np.clip((0.35 - edge) * 4.0, 0, 1)[..., None]  # interior of cells
    alb = alb * (1 - m) + clast_alb * m
    topo = (1.0 - np.clip(edge * 1.4, 0, 1)) * 0.6 + h * 0.4
    dev = np.clip(edge, 0, 1)
    cracks = dev ** 3
    alb = alb * (1 - cracks[..., None] * 0.45)
    return alb, topo


def build_grainy(rng, bases, grain_n=30, joint=0.12, grain_amp=18):
    cell, edge, _ = voronoi(rng, sites=grain_n, jitter=1.0)
    rng_pal = rng.integers(0, len(bases), grain_n)
    palette = np.stack([np.asarray(bases[i], np.float32) for i in rng_pal])[cell]
    h = fbm(rng, 6, 3)
    palette = palette * (0.88 + 0.24 * h[..., None])
    # grain emboss + dark joint cracks
    topo = 0.55 * (1 - edge) + 0.45 * h
    alb = palette * (1 - edge[..., None] * joint)
    return alb, topo


def build_banded(rng, base, band_color, freq, angle, amp, fold=0.5):
    h = fbm(rng, 3, 4)
    s = streak(rng, angle, freq, warp_amt=fold)
    b = s * 0.5 + 0.5
    alb = albedo_from(base, h, 12)
    alb = alb * (1 - b[..., None] * 0.55) + col(band_color)[None, None, :] * (b[..., None] * 0.55)
    topo = b * 0.7 + h * 0.3
    return alb, topo


def build_laminated(rng, base, freq, angle, amp, grain_amp=10):
    h = fbm(rng, 5, 4)
    s = streak(rng, angle, freq, warp_amt=0.5)
    alb = albedo_from(base, h, grain_amp)
    alb = alb + s[..., None] * amp
    topo = s * 0.25 + h * 0.75
    return alb, topo


def build_veined(rng, base, vein_color, vein_freq=9.0, vein_amp=0.55):
    h = fbm(rng, 3, 4)
    n = fbm(rng, 2, 3)
    v = np.clip(1.0 - np.abs(np.sin((n - 0.5) * vein_freq)) * 1.6, 0, 1) ** 3
    alb = albedo_from(base, h, 10)
    alb = alb * (1 - v[..., None] * vein_amp) + col(vein_color)[None, None, :] * (v[..., None] * vein_amp)
    topo = h * 0.8 + v * 0.2
    return alb, topo


def build_foliated(rng, base, freq, angle, amp, glint_color=None, glint=0.0):
    h = fbm(rng, 3, 4)
    s = aniso_fbm(rng, angle, freq, ratio=0.14, octaves=3)
    lens = np.clip((fbm(rng, 4, 3) - 0.45) * 3.0, 0, 1)  # breaks band continuity
    alb = albedo_from(base, h, 14) + s[..., None] * amp
    alb = alb * (1 - lens[..., None] * 0.12) + lens[..., None] * np.asarray(glint_color or base)[None, None, :] * 0.12
    topo = s * 0.45 + h * 0.55 + lens * 0.2
    if glint:
        g = np.clip(aniso_fbm(rng, angle, freq * 2.0, ratio=0.10, octaves=2), 0.35, 1.0) - 0.35
        g = g * np.clip(fbm(rng, 5, 3) * 1.6, 0, 1)
        alb = alb * (1 - g[..., None] * glint) + col(glint_color)[None, None, :] * (g[..., None] * glint)
    return alb, topo


# ------------------------------------------------------------------ registry
def g_granodiorite(rng):
    return build_grainy(rng, [(188, 184, 174), (150, 146, 138), (214, 210, 200), (132, 128, 122)], 34)


def g_gabbro(rng):
    return build_grainy(rng, [(64, 68, 64), (86, 92, 86), (44, 46, 44), (104, 108, 100)], 30, joint=0.16)


def g_peridotite(rng):
    return build_grainy(rng, [(58, 70, 56), (84, 116, 76), (40, 46, 40), (104, 128, 92)], 34, joint=0.14)


def g_granulite(rng):
    return build_grainy(rng, [(176, 160, 138), (198, 184, 162), (146, 132, 114), (208, 196, 176)], 40, joint=0.10)


def _cross_bedded(rng, base, freq, amp, grain, cross=0.35):
    h = fbm(rng, 5, 4)
    s = streak(rng, 0, freq, warp_amt=0.85)
    patch = np.clip((fbm(rng, 2, 3) - 0.30) * 2.2, 0, 1)
    alb = albedo_from(base, h, grain)
    alb = alb + (s * patch)[..., None] * amp
    # oblique cross-bed sets: short diagonal laminae inside a few lenses
    c = streak(rng, 16, freq * 2.4, warp_amt=0.5)
    lens = np.clip((fbm(rng, 4, 2) - 0.62) * 5.0, 0, 1)
    alb = alb + (c * lens)[..., None] * (amp * cross)
    topo = h * 0.8 + s * 0.2
    return alb, topo


def g_sandstone(rng):
    return _cross_bedded(rng, (200, 180, 146), 1.6, 5, 11)


def g_siltstone(rng):
    return _cross_bedded(rng, (178, 164, 138), 2.6, 3.5, 10, cross=0.25)


def g_shale(rng):
    return build_laminated(rng, (82, 84, 84), 3.5, 6, 10, 8)


def g_mudstone(rng):
    return build_laminated(rng, (126, 120, 108), 2.5, 0, 4, 8)


def g_claystone(rng):
    return build_laminated(rng, (156, 152, 144), 2.0, 0, 3, 7)


def g_chalk(rng):
    alb, topo = build_laminated(rng, (230, 227, 218), 2.5, 0, 1.2, 6)
    return alb, topo


def g_limestone(rng):
    alb, topo = build_veined(rng, (180, 178, 168), (150, 148, 138), 6.0, 0.25)
    return alb, topo


def g_dolomite(rng):
    return build_grainy(rng, [(190, 178, 156), (206, 194, 174), (170, 158, 138), (212, 202, 184)], 44, joint=0.08)


def g_marble(rng):
    alb, topo = build_veined(rng, (222, 220, 212), (152, 150, 144), 6.0, 0.55)
    alb = alb + ((fbm(rng, 6, 3) - 0.5) * 14)[..., None]
    return alb, topo


def g_quartzite(rng):
    alb, topo = build_grainy(rng, [(224, 222, 216), (208, 206, 200), (234, 232, 226), (198, 196, 190)],
                            grain_n=13, joint=0.05, grain_amp=12)
    alb = alb + aniso_fbm(rng, 6, 2.0, ratio=0.2, octaves=2)[..., None] * 5
    return alb, topo


def g_chert(rng):
    alb, topo = build_veined(rng, (94, 98, 102), (126, 130, 132), 5.0, 0.22)
    return alb, topo + (fbm(rng, 4, 2) - 0.5) * 0.3


def g_conglomerate(rng):
    return build_clastic(rng, (120, 112, 100),
                         [(150, 140, 126), (98, 92, 86), (170, 160, 144), (132, 124, 114)],
                         clast_n=12, clast_r=(4, 8))


def g_boulder_conglomerate(rng):
    return build_clastic(rng, (108, 98, 88),
                         [(140, 128, 112), (84, 78, 72), (160, 148, 130), (118, 108, 98)],
                         clast_n=5, clast_r=(6, 10))


def g_fault_breccia(rng):
    return build_clastic(rng, (104, 96, 88),
                         [(140, 130, 118), (82, 78, 72), (162, 150, 134), (116, 108, 98)],
                         clast_n=10, clast_r=(5, 10))


def g_cataclasite(rng):
    return build_clastic(rng, (110, 108, 104),
                         [(134, 130, 122), (90, 88, 84), (120, 116, 110)],
                         clast_n=12, clast_r=(4, 8))


def g_slate(rng):
    return build_foliated(rng, (74, 80, 90), 4.5, 3, 6, glint_color=(118, 126, 138), glint=0.10)


def g_phyllite(rng):
    return build_foliated(rng, (114, 120, 108), 3.5, 5, 8, glint_color=(170, 178, 160), glint=0.30)


def g_schist(rng):
    return build_foliated(rng, (144, 144, 140), 4.0, 6, 9, glint_color=(198, 198, 192), glint=0.32)


def g_mylonite(rng):
    return build_foliated(rng, (124, 124, 120), 5.0, 8, 9, glint_color=(178, 178, 174), glint=0.22)


def g_gneiss(rng):
    alb, topo = _gneiss_bands(rng)
    # feldspathic augen (eyes)
    for _ in range(6):
        cx, cy = rng.integers(4, N - 4), rng.integers(4, N - 4)
        r = rng.integers(2, 4)
        yy, xx = np.mgrid[0:N, 0:N]
        m = np.exp(-((xx - cx) ** 2 + (yy - cy) ** 2) / (2 * r * r))
        alb = alb * (1 - m[..., None] * 0.5) + np.asarray([226, 218, 204], np.float32) * (m[..., None] * 0.5)
    return alb, topo


def _gneiss_bands(rng):
    h = fbm(rng, 3, 4)
    b = aniso_fbm(rng, 10, 2.0, ratio=0.12, octaves=4)
    alb = albedo_from((156, 152, 144), h, 14)
    light = np.clip(b, 0, 1)
    dark = np.clip(-b, 0, 1)
    alb = alb * (1 - light[..., None] * 0.60) + col((218, 212, 198))[None, None, :] * (light[..., None] * 0.60)
    alb = alb * (1 - dark[..., None] * 0.62) + col((86, 82, 80))[None, None, :] * (dark[..., None] * 0.62)
    topo = b * 0.6 + h * 0.4
    return alb, topo


def g_amphibolite(rng):
    alb, topo = build_foliated(rng, (64, 72, 58), 4.5, 30, 5, glint_color=(104, 116, 84), glint=0.18)
    # hornblende needles at render resolution
    pil = to_pil(alb)
    d = ImageDraw.Draw(pil)
    for _ in range(70):
        x, y = rng.integers(0, N), rng.integers(0, N)
        ln = rng.integers(2, 5)
        a = rng.random() * np.pi
        c = (96, 110, 78) if rng.random() < 0.5 else (34, 38, 30)
        d.line([int(x), int(y), int(x + np.cos(a) * ln), int(y + np.sin(a) * ln)], fill=c, width=1)
    alb = np.asarray(pil, np.float32)
    return alb, topo


def g_hornfels(rng):
    alb, topo = build_grainy(rng, [(92, 84, 76), (78, 72, 66), (104, 96, 86), (70, 64, 58)], grain_n=16, joint=0.06)
    alb = alb + (fbm(rng, 4, 2) - 0.5)[..., None] * 6
    return alb, topo


def _hornfels_old(rng):
    alb, topo = build_laminated(rng, (78, 74, 68), 3.0, 0, 2, 6)
    cell, edge, _ = voronoi(rng, sites=15, jitter=1.0)
    alb = alb * (1 - edge[..., None] * 0.12)
    return alb, topo + (1 - edge) * 0.2


def g_spotted_slate(rng):
    alb, topo = build_laminated(rng, (92, 96, 102), 4.0, 8, 5, 6)
    cell, edge, _ = voronoi(rng, sites=6, jitter=1.0)
    spot = np.clip(1.0 - edge * 1.5, 0, 1) ** 2
    alb = alb * (1 - spot[..., None] * 0.55) + col((62, 62, 66))[None, None, :] * (spot[..., None] * 0.55)
    return alb, topo + spot * 0.15


def g_rhyolite(rng):
    h = fbm(rng, 5, 4)
    flow = streak(rng, 3, 3.0, warp_amt=1.4) * 0.5 + aniso_fbm(rng, 5, 4.0, ratio=0.22, octaves=2) * 0.5
    patch = np.clip((fbm(rng, 3, 3) - 0.35) * 1.8, 0, 1)
    alb = albedo_from((186, 166, 156), h, 10) + (flow * patch)[..., None] * 5.0
    sp = np.clip((fbm(rng, 7, 2) - 0.60) * 5.0, 0, 1)
    alb = alb * (1 - sp[..., None] * 0.30) + col((206, 184, 174))[None, None, :] * (sp[..., None] * 0.30)
    dark = np.clip((fbm(rng, 8, 2) - 0.68) * 6.0, 0, 1)
    alb = alb * (1 - dark[..., None] * 0.22) + col((120, 102, 96))[None, None, :] * (dark[..., None] * 0.22)
    return alb, h * 0.7 + flow * 0.3


BUILDERS = {
    'conglomerate': g_conglomerate, 'boulder_conglomerate': g_boulder_conglomerate,
    'sandstone': g_sandstone, 'siltstone': g_siltstone, 'shale': g_shale,
    'mudstone': g_mudstone, 'claystone': g_claystone, 'chalk': g_chalk,
    'chert': g_chert, 'limestone': g_limestone, 'dolomite': g_dolomite,
    'marble': g_marble, 'quartzite': g_quartzite, 'slate': g_slate,
    'phyllite': g_phyllite, 'schist': g_schist, 'gneiss': g_gneiss,
    'amphibolite': g_amphibolite, 'granulite': g_granulite, 'hornfels': g_hornfels,
    'spotted_slate': g_spotted_slate, 'gabbro': g_gabbro,
    'granodiorite': g_granodiorite, 'rhyolite': g_rhyolite,
    'peridotite': g_peridotite, 'fault_breccia': g_fault_breccia,
    'cataclasite': g_cataclasite, 'mylonite': g_mylonite,
}

SAMPLES = ['granodiorite', 'gabbro', 'sandstone', 'gneiss', 'marble', 'conglomerate']


def seed_for(name):
    return sum(ord(c) * (i + 7) for i, c in enumerate(name))


def to_pil(img):
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB')


def finalize(albedo, topo, strength=1.0):
    lit = relief(albedo, topo, strength)
    # render at 32 px, deliver at OUT px (LANCZOS keeps the grain):
    pil = to_pil(lit).resize((OUT, OUT), Image.LANCZOS)
    pil = ImageEnhance.Contrast(pil).enhance(1.04)
    return pil.convert('RGBA')


def render(name):
    rng = np.random.default_rng(seed_for(name))
    alb, topo = BUILDERS[name](rng)
    return finalize(alb, topo)


def sheet(names, path):
    cols = len(names)
    cw, ch = OUT * SCALE + 12, OUT * SCALE + 24
    im = Image.new('RGB', (cols * cw, ch), (30, 30, 32))
    d = ImageDraw.Draw(im)
    for i, n in enumerate(names):
        p = Image.open(os.path.join(PREV, 'v3_' + n + '.png')).convert('RGB')
        im.paste(p.resize((OUT * SCALE, OUT * SCALE), Image.NEAREST), (i * cw + 6, 4))
        d.text((i * cw + 6, OUT * SCALE + 6), n, fill=(228, 228, 228))
    im.save(path)


def main():
    mode = sys.argv[1] if len(sys.argv) > 1 else 'samples'
    if mode == 'samples':
        for n in SAMPLES:
            render(n).save(os.path.join(PREV, 'v3_' + n + '.png'))
        sheet(SAMPLES, os.path.join(PREV, 'v3_samples.png'))
        print('samples ->', os.path.join(PREV, 'v3_samples.png'))
    else:
        for n in BUILDERS:
            render(n).save(os.path.join(PREV, 'v3_' + n + '.png'))
            if mode == 'install':
                render(n).save(os.path.join(ASSETS, n + '.png'))
        sheet(list(BUILDERS), os.path.join(PREV, 'v3_sheet.png'))
        print('rendered', len(BUILDERS))


if __name__ == '__main__':
    main()
