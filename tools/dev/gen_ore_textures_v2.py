"""Ore textures v2 - one renderer per real mineral habit.

Each of the 24 ores + coal seam gets the appearance its mineral actually has:
metallic cubic cleavage (galena), iridescent tarnish (bornite/covellite),
botryoidal green bands (malachite), azure crystal clusters (azurite),
micaceous green flakes (torbernite), greasy lead-grey flakes (molybdenite),
dendritic native copper, earthy black crust (tenorite), resinous sphalerite...

16x16, RGBA.  Usage:
    python gen_ore_textures_v2.py            # render + preview sheet
    python gen_ore_textures_v2.py --install  # also overwrite textures/block/
"""
import math
import os
import random
import shutil
import sys

import numpy as np
from PIL import Image, ImageDraw

W = 16
ROOT = os.path.dirname(os.path.abspath(__file__))
TEX = os.path.join(ROOT, "src/main/resources/assets/forgeborneodyssey/textures/block")
PREVIEW = os.path.join(ROOT, "_geo_preview")
LIGHT = np.array([-0.62, -0.78, 0.55], dtype=np.float32)
LIGHT = LIGHT / np.linalg.norm(LIGHT)


# ------------------------------------------------------------------ noise / util
def vnoise(rng, cells, size=W):
    gw = max(2, int(cells))
    grid = [[rng.random() for _ in range(gw + 2)] for _ in range(gw + 2)]
    out = np.zeros((size, size), dtype=np.float32)
    for y in range(size):
        fy = (y / size) * (gw - 1)
        y0 = int(fy)
        ty = fy - y0
        ty = ty * ty * (3 - 2 * ty)
        for x in range(size):
            fx = (x / size) * (gw - 1)
            x0 = int(fx)
            tx = fx - x0
            tx = tx * tx * (3 - 2 * tx)
            a = grid[y0][x0]
            b = grid[y0][x0 + 1]
            c = grid[y0 + 1][x0]
            d = grid[y0 + 1][x0 + 1]
            top = a + (b - a) * tx
            bot = c + (d - c) * tx
            out[y, x] = top + (bot - top) * ty
    return out


def fbm(rng, cells, octaves=3, size=W):
    total = np.zeros((size, size), dtype=np.float32)
    amp = 1.0
    norm = 0.0
    c = cells
    for _ in range(octaves):
        total += vnoise(rng, c, size) * amp
        norm += amp
        amp *= 0.5
        c *= 2.1
    return total / norm


def shade(albedo, topo, strength=1.0):
    """Lambert relief on a topo height field."""
    gy, gx = np.gradient(topo)
    nx = -gx * strength * 10.0
    ny = -gy * strength * 10.0
    nz = np.ones_like(nx)
    norm = np.sqrt(nx * nx + ny * ny + nz * nz)
    lam = (nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2]) / norm
    lam = np.clip(lam, 0.0, 1.6)
    factor = 0.55 + 0.55 * lam
    return np.clip(albedo * factor[..., None], 0, 255)


def stone(rng, tint=(120, 116, 110), contrast=1.0):
    h = 0.55 * fbm(rng, 3.0, 3) + 0.30 * fbm(rng, 6.0, 2) + 0.15 * fbm(rng, 12.0, 1)
    h = (h - h.mean()) * contrast
    base = np.array(tint, dtype=np.float32)
    img = base[None, None, :] * (0.82 + 0.42 * h[..., None])
    # a few dark specks + hairline crack
    for _ in range(rng.randint(2, 4)):
        x, y = rng.randrange(W), rng.randrange(W)
        img[y, x] *= 0.72
    topo = h * 0.35
    return img, topo


def blend(img, x, y, col, a=1.0):
    if 0 <= x < W and 0 <= y < W and a > 0:
        c = np.array(col, dtype=np.float32)
        img[y, x] = img[y, x] * (1 - a) + c * a


def mix(a, b, t):
    a = np.array(a, np.float32)
    b = np.array(b, np.float32)
    return a * (1 - t) + b * t


def up(c, k):
    return tuple(int(min(255, max(0, v * k))) for v in c)


# ------------------------------------------------------------------ ore habits
def grains(rng, main, light, dark, n=7, coverage=0.72, facet=1.0):
    """Crystalline grains: nearest-seed Voronoi with facet shading."""
    seeds = [(rng.uniform(0, W), rng.uniform(0, W), rng.random()) for _ in range(n)]
    alb = np.zeros((W, W, 3), np.float32)
    topo = np.zeros((W, W), np.float32)
    mask = np.zeros((W, W), np.float32)
    for y in range(W):
        for x in range(W):
            ds = sorted(((math.hypot(x + .5 - sx, y + .5 - sy), i) for i, (sx, sy, _) in enumerate(seeds)))
            d0, i0 = ds[0]
            d1 = ds[1][0]
            if d0 > 2.4:  # outside the grain mass -> matrix
                continue
            cov = coverage if (i0 % 5) != 0 else coverage * 0.45
            if d0 > cov * 3.6:
                continue
            sx, sy, tone = seeds[i0]
            t = 0.5 + 0.5 * math.sin(tone * 6.28)
            base = mix(dark, main, 0.35 + 0.5 * t)
            edge = max(0.0, 1.0 - (d1 - d0) / 1.6)
            if edge > 0.35 and (x < sx):
                base = mix(base, light, 0.7 * facet)
            elif edge > 0.35:
                base = mix(base, dark, 0.5)
            alb[y, x] = base
            topo[y, x] = 0.35 * (1.0 - d0 / (cov * 2.2)) + (0.25 if x < sx else 0.0)
            mask[y, x] = 1.0
    return alb, topo, mask


def tarnish(rng):
    """Metallic base with thin-film iridescence (bornite / covellite / chalcopyrite)."""
    pass


def bands(rng, dark, mid, light, freq=3.2, coverage=0.8):
    """Concentric botryoidal bands (malachite)."""
    cx, cy = rng.uniform(3, 13), rng.uniform(3, 13)
    warp = fbm(rng, 4.0, 2)
    alb = np.zeros((W, W, 3), np.float32)
    topo = np.zeros((W, W), np.float32)
    mask = np.zeros((W, W), np.float32)
    for y in range(W):
        for x in range(W):
            r = math.hypot(x - cx, y - cy) + warp[y, x] * 2.2
            if r > 9.0:
                continue
            t = 0.5 + 0.5 * math.sin(r * freq)
            base = mix(dark, mid, t)
            if t > 0.72:
                base = mix(base, light, (t - 0.72) / 0.28)
            alb[y, x] = base
            topo[y, x] = 0.35 * t + 0.25 * math.sin(r * 1.1)
            mask[y, x] = 1.0
    return alb, topo, mask


def fibers(rng, dark, mid, light, n=7):
    """Radiating silky fibers (brochantite)."""
    cx, cy = rng.uniform(5, 11), rng.uniform(5, 11)
    alb = np.zeros((W, W, 3), np.float32)
    topo = np.zeros((W, W), np.float32)
    mask = np.zeros((W, W), np.float32)
    for y in range(W):
        for x in range(W):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            if r > 8.4:
                continue
            ang = math.atan2(dy, dx)
            f = (ang + math.pi) / (2 * math.pi) * n
            idx = int(f) % n
            t = (f - int(f))
            base = mix(dark, mid, 0.3 + 0.7 * (idx / max(1, n - 1)))
            base = mix(base, light, 0.35 * (1 - t))
            alb[y, x] = base
            topo[y, x] = 0.3 if (idx % 2) else 0.0
            mask[y, x] = 1.0
    return alb, topo, mask


def crystals(rng, dark, mid, light, count=4, size=(2, 3)):
    """Prismatic crystal clusters with facets (azurite / chalcanthite)."""
    alb = np.zeros((W, W, 3), np.float32)
    topo = np.zeros((W, W), np.float32)
    mask = np.zeros((W, W), np.float32)
    placed = []
    tries = 0
    while len(placed) < count and tries < 60:
        tries += 1
        cx, cy = rng.randint(3, 12), rng.randint(3, 12)
        if any(abs(cx - px) + abs(cy - py) < 5 for px, py in placed):
            continue
        placed.append((cx, cy))
        h = rng.randint(size[0], size[1])
        wdt = max(1, h // 2)
        for k in range(h):
            y = cy + k
            half = max(0, (wdt * (h - k)) // h)
            for dx in range(-half, half + 1):
                x = cx + dx
                if not (0 <= x < W and 0 <= y < W):
                    continue
                # facet: left column light, right dark, core mid
                if dx < 0:
                    col = mix(mid, light, 0.65)
                elif dx > 0:
                    col = mix(mid, dark, 0.45)
                else:
                    col = mix(mid, light, 0.25)
                # translucent core
                if k >= h - 2:
                    col = mix(col, dark, 0.35)
                alb[y, x] = col
                topo[y, x] = 0.5 - k * 0.06
                mask[y, x] = 1.0
        # bright tip pixel
        ty = cy
        alb[ty, cx] = mix(light, (255, 255, 255), 0.35)
    return alb, topo, mask


def earthy(rng, dark, mid, light, dendrite_color=(22, 20, 18)):
    """Earthy crust with black dendrites (chrysocolla / tenorite)."""
    h = fbm(rng, 5.0, 3)
    alb = np.zeros((W, W, 3), np.float32)
    topo = np.zeros((W, W), np.float32)
    mask = np.zeros((W, W), np.float32)
    for y in range(W):
        for x in range(W):
            t = h[y, x]
            if t < 0.42:
                continue
            base = mix(dark, mid, (t - 0.42) / 0.4)
            if t > 0.72:
                base = mix(base, light, (t - 0.72) / 0.28 * 0.8)
            alb[y, x] = base
            topo[y, x] = t * 0.4
            mask[y, x] = 1.0
    # dendrites
    for _ in range(3):
        x, y = rng.randrange(W), rng.randrange(W)
        ang = rng.uniform(0, 6.28)
        for _ in range(rng.randint(5, 9)):
            ang += rng.uniform(-0.9, 0.9)
            x2 = int(round(x + math.cos(ang)))
            y2 = int(round(y + math.sin(ang)))
            if 0 <= x2 < W and 0 <= y2 < W:
                alb[y2, x2] = mix(alb[y2, x2], dendrite_color, 0.75)
                mask[y2, x2] = 1.0
            x, y = x2, y2
    return alb, topo, mask


def flakes(rng, dark, mid, light, count=6):
    """Stacked thin plates (torbernite / molybdenite)."""
    alb = np.zeros((W, W, 3), np.float32)
    topo = np.zeros((W, W), np.float32)
    mask = np.zeros((W, W), np.float32)
    for _ in range(count):
        cx, cy = rng.randint(2, 13), rng.randint(2, 13)
        w = rng.randint(3, 5)
        h = rng.randint(2, 4)
        for dy in range(h):
            for dx in range(w):
                x = cx + dx - (dy // 2)
                y = cy + dy
                if not (0 <= x < W and 0 <= y < W):
                    continue
                edge = (dy == 0) or (dy == h - 1)
                col = mix(mid, dark, 0.25) if edge else mid
                if dy == 0 and dx < w:
                    col = mix(col, light, 0.6)
                alb[y, x] = col
                topo[y, x] = 0.6 - dy * 0.12
                mask[y, x] = 1.0
    return alb, topo, mask


def dendrite(rng, main, light, color):
    """Branching native metal (native copper)."""
    alb = np.zeros((W, W, 3), np.float32)
    topo = np.zeros((W, W), np.float32)
    mask = np.zeros((W, W), np.float32)
    for _ in range(2):
        x, y = rng.uniform(3, 12), rng.uniform(3, 12)
        ang = rng.uniform(0, 6.28)
        for step in range(rng.randint(9, 14)):
            ang += rng.uniform(-0.6, 0.6)
            x += math.cos(ang) * 0.9
            y += math.sin(ang) * 0.9
            xi, yi = int(round(x)), int(round(y))
            if not (0 <= xi < W and 0 <= yi < W):
                break
            t = step / 13.0
            alb[yi, xi] = mix(light, main, t)
            topo[yi, xi] = 0.5 - 0.25 * t
            mask[yi, xi] = 1.0
            if rng.random() < 0.3:
                bx, by = xi, yi
                bang = ang + rng.choice([-1.2, 1.2])
                for _ in range(rng.randint(2, 4)):
                    bx += math.cos(bang) * 0.9
                    by += math.sin(bang) * 0.9
                    xi2, yi2 = int(round(bx)), int(round(by))
                    if 0 <= xi2 < W and 0 <= yi2 < W:
                        alb[yi2, xi2] = mix(main, light, 0.4)
                        mask[yi2, xi2] = 1.0
                        topo[yi2, xi2] = 0.4
    return alb, topo, mask


def compose(rng, ore, tint=(120, 116, 110), relief=1.0):
    mat, mtopo = stone(rng, tint)
    alb, topo, mask = ore
    m = mask[..., None]
    albedo = mat * (1 - m) + alb * m
    height = mtopo * (1 - mask) + topo * mask
    return shade(albedo, height, relief)


# ------------------------------------------------------------------ palette
# name: (habit, tint of host rock, params)
SPEC = {
    "chalcopyrite_ore":   ("tarnish", (118, 114, 108), dict(main=(206, 168, 66), light=(246, 216, 128), dark=(116, 86, 26),
                                                         irid=[(70, 150, 140), (120, 90, 170)])),
    "bornite_ore":        ("tarnish", (116, 112, 108), dict(main=(176, 88, 52), light=(226, 140, 96), dark=(96, 44, 30),
                                                         irid=[(104, 66, 150), (54, 110, 154), (96, 156, 118)])),
    "chalcocite_ore":     ("grains",  (118, 116, 112), dict(main=(84, 86, 92), light=(148, 152, 160), dark=(32, 32, 38), n=8)),
    "covellite_ore":      ("tarnish", (114, 112, 110), dict(main=(52, 64, 128), light=(120, 140, 210), dark=(24, 30, 66),
                                                         irid=[(150, 110, 190), (200, 160, 90)])),
    "cubanite_ore":       ("grains",  (118, 114, 106), dict(main=(170, 132, 62), light=(222, 186, 104), dark=(96, 68, 24), n=7)),
    "malachite_ore":      ("bands",   (116, 114, 108), dict(mid=(52, 158, 94), dark=(22, 96, 56), light=(120, 214, 148))),
    "azurite_ore":        ("crystals", (116, 114, 110), dict(mid=(44, 92, 196), dark=(18, 40, 112), light=(126, 172, 246), count=4, size=(2, 4))),
    "cuprite_ore":        ("grains",  (116, 112, 108), dict(main=(150, 52, 46), light=(220, 106, 86), dark=(78, 18, 20), n=8)),
    "tenorite_ore":       ("earthy",  (116, 114, 110), dict(mid=(48, 44, 42), dark=(24, 22, 22), light=(96, 90, 84))),
    "chalcanthite_ore":   ("crystals", (118, 116, 112), dict(mid=(64, 138, 222), dark=(26, 62, 132), light=(158, 210, 250), count=5, size=(2, 3))),
    "brochantite_ore":    ("fibers",  (116, 114, 108), dict(mid=(46, 164, 112), dark=(20, 100, 66), light=(126, 226, 168))),
    "mixed_copper_ore":   ("tarnish", (118, 114, 108), dict(main=(150, 96, 60), light=(214, 150, 100), dark=(84, 46, 26),
                                                         irid=[(52, 150, 96), (46, 92, 186)])),
    "native_copper_ore":  ("dendrite", (118, 114, 108), dict(main=(192, 98, 54), light=(244, 168, 118), color=(150, 62, 32))),
    "tetrahedrite_ore":   ("grains",  (118, 116, 112), dict(main=(70, 72, 78), light=(136, 140, 148), dark=(26, 26, 30), n=9)),
    "tennantite_ore":     ("grains",  (118, 116, 114), dict(main=(62, 66, 76), light=(124, 130, 142), dark=(22, 24, 30), n=9)),
    "torbernite_ore":     ("flakes",  (118, 114, 108), dict(mid=(74, 202, 116), light=(170, 244, 196), dark=(24, 116, 66), count=6)),
    "cuprovanadite_ore":  ("earthy",  (120, 116, 106), dict(mid=(168, 150, 52), dark=(104, 82, 24), light=(232, 196, 96))),
    "chrysocolla_ore":    ("earthy",  (116, 114, 110), dict(mid=(66, 180, 186), dark=(30, 110, 122), light=(140, 226, 226))),
    "galena_ore":         ("grains",  (118, 116, 114), dict(main=(188, 194, 204), light=(240, 244, 250), dark=(96, 102, 116), n=8)),
    "sphalerite_ore":     ("grains",  (116, 112, 106), dict(main=(146, 106, 52), light=(206, 168, 96), dark=(62, 40, 18), n=7)),
    "magnetite_ore":      ("grains",  (118, 116, 114), dict(main=(52, 54, 60), light=(120, 124, 134), dark=(16, 16, 20), n=9)),
    "molybdenite_ore":    ("flakes",  (118, 116, 112), dict(mid=(152, 156, 164), light=(214, 218, 226), dark=(74, 78, 88), count=6)),
    "scheelite_ore":      ("crystals", (118, 116, 112), dict(mid=(232, 226, 206), dark=(150, 142, 118), light=(252, 250, 240), count=4, size=(2, 3))),
    "massive_skarn_ore":  ("grains",  (108, 116, 104), dict(main=(158, 92, 66), light=(212, 148, 110), dark=(84, 42, 30), n=10)),
    "coal_seam":          ("bands",   (34, 34, 36), dict(mid=(30, 30, 32), dark=(10, 10, 12), light=(86, 86, 92), freq=2.2)),
}


def render(name, seed):
    rng = random.Random(seed)
    kind, tint, p = SPEC[name]
    if kind == "grains":
        ore = grains(rng, p["main"], p["light"], p["dark"], n=p["n"])
    elif kind == "bands":
        ore = bands(rng, p["dark"], p["mid"], p["light"], freq=p.get("freq", 3.2))
    elif kind == "fibers":
        ore = fibers(rng, p["dark"], p["mid"], p["light"])
    elif kind == "crystals":
        ore = crystals(rng, p["dark"], p["mid"], p["light"], count=p["count"], size=p["size"])
    elif kind == "earthy":
        ore = earthy(rng, p["dark"], p["mid"], p["light"])
    elif kind == "flakes":
        ore = flakes(rng, p["dark"], p["mid"], p["light"], count=p["count"])
    elif kind == "dendrite":
        ore = dendrite(rng, p["main"], p["light"], p["color"])
    elif kind == "tarnish":
        ore = grains(rng, p["main"], p["light"], p["dark"], n=8, coverage=0.8, facet=0.8)
        # iridescent patches over the metal
        hue = vnoise(rng, 3.0)
        for y in range(W):
            for x in range(W):
                if ore[2][y, x] < 0.5:
                    continue
                v = hue[y, x]
                if v > 0.72:
                    ore[0][y, x] = mix(ore[0][y, x], p["irid"][0], 0.75)
                elif v > 0.58:
                    ore[0][y, x] = mix(ore[0][y, x], p["irid"][1 % len(p["irid"])], 0.65)
    else:
        raise ValueError(kind)
    return compose(rng, ore, tint)


def build_sheet(images, path, scale=8, cols=8):
    rows = (len(images) + cols - 1) // cols
    cw, ch = W * scale + 10, W * scale + 24
    sheet = Image.new("RGB", (cols * cw, rows * ch), (28, 28, 30))
    d = ImageDraw.Draw(sheet)
    for i, (n, im) in enumerate(images):
        big = im.convert("RGBA").resize((W * scale, W * scale), Image.NEAREST)
        x = (i % cols) * cw + 5
        y = (i // cols) * ch + 4
        sheet.paste(big, (x, y), big)
        d.text((x, y + W * scale + 3), n, fill=(226, 226, 226))
    sheet.save(path)
    return sheet


def main(argv):
    install = "--install" in argv
    names = sorted(SPEC)
    out = []
    for i, n in enumerate(names):
        arr = render(n, 20261026 + i * 977)
        im = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB").convert("RGBA")
        out.append((n, im))
    os.makedirs(PREVIEW, exist_ok=True)
    build_sheet(out, os.path.join(PREVIEW, "ore_sheet_v2.png"))
    print("rendered", len(out), "-> _geo_preview/ore_sheet_v2.png")
    if install:
        backup = os.path.join(PREVIEW, "backup_ore")
        os.makedirs(backup, exist_ok=True)
        for n, im in out:
            src = os.path.join(TEX, n + ".png")
            if os.path.exists(src):
                shutil.copy2(src, os.path.join(backup, n + ".png"))
            im.save(src)
        print("installed", len(out), "->", TEX)


if __name__ == "__main__":
    main(sys.argv[1:])
