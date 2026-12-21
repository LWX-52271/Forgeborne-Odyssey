"""Ore textures v3 - per-mineral habit (real mineral appearance first).

Each texture is built from the habit the mineral actually shows:
  galena        cubic cleavage (straight parting lines through a silver mass)
  magnetite     octahedra (black diamonds) crowded together
  azurite       prismatic azure crystals on a base
  malachite     botryoidal concentric bands, irregular
  bornite       copper mass with peacock tarnish patches
  covellite     indigo plates with brass/violet iridescence
  chalcopyrite  brass-yellow metal with faint iridescence
  torbernite    bright green micaceous flakes
  molybdenite   lead-grey greasy plates
  native copper branching dendrite
  chrysocolla   turquoise crust with black dendrites
  tenorite      earthy black soot
  sphalerite    resinous honey-brown mass with dark rim
  coal          black vitreous horizontal bands

16x16 RGBA.  Usage:
    python gen_ore_textures_v3.py
    python gen_ore_textures_v3.py --install
"""
import math
import os
import random
import shutil
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W = 16
ROOT = os.path.dirname(os.path.abspath(__file__))
TEX = os.path.join(ROOT, "src/main/resources/assets/forgeborneodyssey/textures/block")
PREVIEW = os.path.join(ROOT, "_geo_preview")

LIGHT = np.array([-0.62, -0.78, 0.55], dtype=np.float32)
LIGHT /= np.linalg.norm(LIGHT)


# ----------------------------------------------------------------- helpers
def col(c):
    return np.array(c, dtype=np.float32)


def mix(a, b, t):
    a, b = np.asarray(a, np.float32), np.asarray(b, np.float32)
    return a * (1.0 - t) + b * t


def vnoise(rng, cells, size=W):
    gw = max(2, int(cells))
    g = np.array([[rng.random() for _ in range(gw + 2)] for _ in range(gw + 2)], np.float32)
    ys = np.linspace(0, gw - 1, size, endpoint=False)
    xs = np.linspace(0, gw - 1, size, endpoint=False)
    out = np.zeros((size, size), np.float32)
    for i, fy in enumerate(ys):
        y0 = int(fy)
        ty = fy - y0
        ty = ty * ty * (3 - 2 * ty)
        for j, fx in enumerate(xs):
            x0 = int(fx)
            tx = fx - x0
            tx = tx * tx * (3 - 2 * tx)
            top = g[y0][x0] * (1 - tx) + g[y0][x0 + 1] * tx
            bot = g[y0 + 1][x0] * (1 - tx) + g[y0 + 1][x0 + 1] * tx
            out[i, j] = top * (1 - ty) + bot * ty
    return out


def fbm(rng, cells, octaves=3):
    total = np.zeros((W, W), np.float32)
    amp, norm, c = 1.0, 0.0, cells
    for _ in range(octaves):
        total += vnoise(rng, c) * amp
        norm += amp
        amp *= 0.5
        c *= 2.1
    return total / norm


def shade(albedo, topo, strength=0.9):
    gy, gx = np.gradient(topo)
    nx = -gx * strength * 10.0
    ny = -gy * strength * 10.0
    nz = np.ones_like(nx)
    n = np.sqrt(nx * nx + ny * ny + nz * nz)
    lam = (nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2]) / n
    f = 0.62 + 0.5 * np.clip(lam, 0.0, 1.6)
    return np.clip(albedo * f[..., None], 0, 255)


def canvas(tint=(120, 116, 110), contrast=0.55):
    h = 0.6 * vnoise(random, 3.2) + 0.3 * vnoise(random, 7.0) + 0.1 * vnoise(random, 14.0)
    h = (h - h.mean()) * contrast
    base = np.array(tint, np.float32)
    img = base[None, None, :] * (0.9 + 0.22 * h[..., None])
    return img, h * 0.25


def new_mask():
    m = Image.new("L", (W, W), 0)
    return m, ImageDraw.Draw(m)


def outline(mask, width=1):
    er = mask.filter(ImageFilter.MinFilter(3))
    return np.asarray(mask, np.float32) - np.asarray(er, np.float32)


def blit(img, topo, mask, color, outline_col=None, topo_val=0.3):
    m = np.asarray(mask, np.float32) / 255.0
    _MASK[:] = np.maximum(_MASK, m)
    img = img * (1 - m[..., None]) + col(color)[None, None, :] * m[..., None]
    topo = topo * (1 - m) + topo_val * m
    if outline_col is not None:
        e = np.clip(outline(mask), 0, 1) * 0.55
        img = img * (1 - e[..., None]) + col(outline_col)[None, None, :] * e[..., None]
    return img, topo


def blob(dr, cx, cy, r, rng, lobes=6):
    """Angular shard: a jittered polygon, not a circle."""
    pts = []
    n = max(4, lobes)
    for k in range(n):
        a = k * 2 * math.pi / n + rng.uniform(-0.18, 0.18)
        rr = r * rng.uniform(0.62, 1.12)
        pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr))
    dr.polygon(pts, fill=255)


def fracture(img, mask, rng, lines=2):
    """Cut the ore body with straight fracture planes: dark seam + lit lip."""
    for _ in range(lines):
        cx, cy = rng.uniform(2, 14), rng.uniform(2, 14)
        a = rng.uniform(0, math.pi)
        dx, dy = math.cos(a), math.sin(a)
        for y in range(W):
            for x in range(W):
                d = (x - cx) * -dy + (y - cy) * dx  # signed distance to line
                if mask[y, x] > 0.5 and abs(d) < 0.75:
                    img[y, x] = mix(img[y, x], (28, 26, 26), 0.55)
                elif mask[y, x] > 0.5 and 0.75 <= d < 1.8:
                    img[y, x] = mix(img[y, x], (235, 235, 230), 0.18)
                elif mask[y, x] > 0.5 and -1.8 < d <= -0.75:
                    img[y, x] = mix(img[y, x], (10, 10, 10), 0.25)
    return img


def line_mask(pts):
    m, dr = new_mask()
    dr.line(pts, fill=255, width=1)
    return m


# ----------------------------------------------------------------- habits
def silver_cleavage(rng, main, light, dark):
    """Galena: a couple of silver cubes showing perfect cubic cleavage."""
    img, topo = canvas((116, 114, 112), 0.5)
    for _ in range(rng.randint(2, 3)):
        cx, cy = rng.randint(2, 11), rng.randint(2, 11)
        sz = rng.randint(3, 5)
        m, dr = new_mask()
        dr.rectangle([cx, cy, cx + sz - 1, cy + sz - 1], fill=255)
        img, topo = blit(img, topo, m, mix(main, dark, 0.25), dark, 0.5)
        # top + left faces catch the light, bottom + right fall into shadow
        for x in range(cx, cx + sz):
            img[cy, x] = mix(img[cy, x], light, 0.85)
        for y in range(cy, cy + sz):
            img[y, cx] = mix(img[y, cx], mix(light, main, 0.4), 0.7)
        for x in range(cx, cx + sz):
            img[cy + sz - 1, x] = mix(img[cy + sz - 1, x], dark, 0.55)
        for y in range(cy, cy + sz):
            img[y, cx + sz - 1] = mix(img[y, cx + sz - 1], dark, 0.45)
        img[cy + 1, cx + sz - 1] = mix(img[cy + 1, cx + sz - 1], light, 0.9)
    return shade(img, topo)



def octahedra(rng, main, light, dark, count=4):
    """Magnetite: crowded black octahedra with one bright facet each."""
    img, topo = canvas((118, 116, 112), 0.5)
    for _ in range(count):
        cx, cy = rng.randint(3, 12), rng.randint(3, 12)
        s = rng.randint(2, 3)
        m, dr = new_mask()
        dr.polygon([(cx, cy - s), (cx + s, cy), (cx, cy + s), (cx - s, cy)], fill=255)
        img, topo = blit(img, topo, m, main, dark, 0.6)
        # upper-left facet catches the light
        m2, dr2 = new_mask()
        dr2.polygon([(cx, cy - s), (cx, cy), (cx - s, cy)], fill=255)
        img[m2 == 255] = mix(img[m2 == 255], light, 0.75)
        # glint
        img[cy - s + 1, cx] = mix(main, (255, 255, 255), 0.5)
    return shade(img, topo)


def prisms(rng, mid, dark, light, count=3):
    """Small prismatic crystal clusters (azurite / chalcanthite / scheelite)."""
    img, topo = canvas((116, 114, 110), 0.5)
    bases = [(rng.randint(4, 11), rng.randint(6, 11)) for _ in range(count)]
    for bx, by in bases:
        h = rng.randint(3, 5)
        for dx in (-1, 0, 1):
            x = bx + dx
            top = by - h + (abs(dx))
            m, dr = new_mask()
            dr.line([(x, top), (x, by)], fill=255, width=1)
            dr.line([(x, top), (x, top + 1)], fill=255, width=1)
            img, topo = blit(img, topo, m, mid, dark, 0.6)
            # needle: light on the left edge, dark on the right
            for y in range(max(0, top), min(W, by + 1)):
                img[y, x] = mix(img[y, x], light if dx <= 0 else dark, 0.75)
            if 0 <= top < W:
                img[max(0, top)][x] = mix(light, (255, 255, 255), 0.35)
        # small base mass tying the prisms together
        m, dr = new_mask()
        blob(dr, bx, by, 1.6, rng, 5)
        img, topo = blit(img, topo, m, mix(mid, dark, 0.35), dark, 0.4)
    return shade(img, topo)



def botryoidal(rng, dark, mid, light, rings=3):
    """Malachite / sphalerite: botryoidal masses, dark seams, silky crests."""
    img, topo = canvas((114, 112, 106), 0.5)
    for _ in range(rng.randint(2, 3)):
        cx, cy = rng.uniform(4, 12), rng.uniform(4, 12)
        r0 = rng.uniform(2.9, 4.0)
        for k in range(2):
            r = r0 - k * 1.1
            if r < 1.2:
                continue
            m, dr = new_mask()
            blob(dr, cx, cy, r, rng, 6)
            tone = mix(dark, mid, 0.55 + 0.35 * k)
            if k == 0:
                tone = mix(tone, light, 0.2)
            img, topo = blit(img, topo, m, tone, dark, 0.35 + 0.15 * k)
        # dark seams between successive growth bands
        for k in range(2):
            r = r0 - k * 1.1 - 0.55
            if r < 0.9:
                continue
            for a in np.linspace(0, 2 * math.pi, 26):
                x = int(round(cx + math.cos(a) * r))
                y = int(round(cy + math.sin(a) * r))
                if 0 <= x < W and 0 <= y < W:
                    img[y, x] = mix(img[y, x], dark, 0.8)
        # silky crest along the upper-left
        for a in np.linspace(-2.6, -0.4, 6):
            x = int(round(cx + math.cos(a) * (r0 - 0.2)))
            y = int(round(cy + math.sin(a) * (r0 - 0.2)))
            if 0 <= x < W and 0 <= y < W:
                img[y, x] = mix(img[y, x], light, 0.85)
    return shade(img, topo)



def metal_irid(rng, main, light, dark, irid):
    """Metal masses with faceted highlight; tarnish only inside the metal."""
    img, topo = canvas((118, 114, 110), 0.5)
    mask_total = np.zeros((W, W), np.float32)
    for _ in range(rng.randint(2, 3)):
        cx, cy = rng.uniform(4.5, 11.5), rng.uniform(4.5, 11.5)
        r = rng.uniform(2.2, 3.2)
        m, dr = new_mask()
        blob(dr, cx, cy, r, rng, 6)
        mask_total = np.maximum(mask_total, np.asarray(m, np.float32) / 255.0)
        img, topo = blit(img, topo, m, mix(main, dark, 0.12), dark, 0.5)
        # upper-left facet
        for yy in range(W):
            for xx in range(W):
                if m.getpixel((xx, yy)) and (xx - cx) + (yy - cy) < -0.6:
                    img[yy, xx] = mix(img[yy, xx], light, 0.4)
    n = vnoise(rng, 5.0)
    for y in range(W):
        for x in range(W):
            if mask_total[y, x] < 0.9:
                continue
            v = n[y, x]
            if v > 0.76:
                img[y, x] = mix(img[y, x], irid[0], 0.75)
            elif v > 0.68 and len(irid) > 1:
                img[y, x] = mix(img[y, x], irid[1], 0.6)
    return shade(img, topo)



def mica_books(rng, mid, dark, light, count=4):
    """Torbernite: square micaceous books with a bright top edge."""
    img, topo = canvas((116, 114, 108), 0.5)
    for _ in range(count):
        cx, cy = rng.randint(3, 11), rng.randint(3, 11)
        sz = rng.randint(2, 3)
        m, dr = new_mask()
        dr.rectangle([cx, cy, cx + sz, cy + sz], fill=255)
        img, topo = blit(img, topo, m, mix(mid, dark, 0.25), dark, 0.55)
        # top face lighter, bottom darker (a stack of sheets)
        for x in range(cx, cx + sz + 1):
            img[cy, x] = mix(img[cy, x], mix(light, (255, 255, 255), 0.25), 0.9)
            if cy + sz < W:
                img[cy + sz, x] = mix(img[cy + sz, x], dark, 0.6)
        for y in range(cy, cy + sz + 1):
            img[y, cx] = mix(img[y, cx], light, 0.45)
        if cy + 1 < W and cx + 1 < W:
            img[cy + 1, cx + 1] = mix(img[cy + 1, cx + 1], (235, 255, 235), 0.5)
    return shade(img, topo)



def crust(rng, mid, dark, light, dendrites=2, dendrite_col=(20, 18, 16), threshold=0.52):
    """Chrysocolla / tenorite / cuprovanadite: earthy crust."""
    img, topo = canvas((116, 114, 110), 0.5)
    h = fbm(rng, 4.0, 3)
    m = np.zeros((W, W), np.float32)
    for y in range(W):
        for x in range(W):
            t = h[y, x]
            if t < threshold:
                continue
            c = mix(dark, mid, (t - threshold) / (0.85 - threshold))
            if t > 0.75:
                c = mix(c, light, (t - 0.75) / 0.25 * 0.7)
            img[y, x] = c
            topo[y, x] = 0.2 + t * 0.35
            m[y, x] = 1
    for _ in range(dendrites):
        x, y = rng.randrange(W), rng.randrange(W)
        a = rng.uniform(0, 6.28)
        for _ in range(rng.randint(6, 10)):
            a += rng.uniform(-0.7, 0.7)
            x2, y2 = int(round(x + math.cos(a))), int(round(y + math.sin(a)))
            if 0 <= x2 < W and 0 <= y2 < W:
                img[y2, x2] = mix(img[y2, x2], dendrite_col, 0.7)
                m[y2, x2] = 1
            x, y = x2, y2
    return shade(img, topo)


def copper_dendrite(rng, main, light, color):
    """Native copper: branching bright metal."""
    img, topo = canvas((118, 114, 108), 0.5)
    for _ in range(2):
        x, y = rng.uniform(3, 12), rng.uniform(3, 12)
        a = rng.uniform(0, 6.28)
        for step in range(rng.randint(10, 15)):
            a += rng.uniform(-0.55, 0.55)
            nx, ny = x + math.cos(a) * 1.0, y + math.sin(a) * 1.0
            xi, yi = int(round(nx)), int(round(ny))
            if not (0 <= xi < W and 0 <= yi < W):
                break
            img[yi, xi] = mix(main, light, step / 15.0)
            if yi + 1 < W and rng.random() < 0.5:
                img[yi + 1, xi] = mix(img[yi + 1, xi], color, 0.6)
            topo[yi, xi] = 0.45
            x, y = nx, ny
            if rng.random() < 0.28:
                bx, by, ba = x, y, a + rng.choice([-1.1, 1.1])
                for _ in range(rng.randint(2, 4)):
                    bx += math.cos(ba)
                    by += math.sin(ba)
                    xi2, yi2 = int(round(bx)), int(round(by))
                    if 0 <= xi2 < W and 0 <= yi2 < W:
                        img[yi2, xi2] = mix(main, light, 0.5)
                        topo[yi2, xi2] = 0.4
    return shade(img, topo)


def vitreous_bands(rng, dark, mid, light):
    """Coal: layered black bands with glassy sheen on the laminae."""
    img = np.zeros((W, W, 3), np.float32)
    topo = np.zeros((W, W), np.float32)
    y = 0
    i = 0
    while y < W:
        hgt = rng.randint(2, 4)
        tone = mix(dark, mid, 0.75 if i % 2 == 0 else 0.25)
        tone = mix(tone, (26, 26, 30), rng.uniform(0.0, 0.3))
        y1 = min(W, y + hgt)
        for yy in range(y, y1):
            img[yy] = tone
        img[y] = mix(tone, (6, 6, 8), 0.85)          # seam
        if y + 1 < y1:
            xs = rng.randint(0, 4)
            xe = min(W, xs + rng.randint(6, 11))
            for x in range(xs, xe):
                img[y + 1, x] = mix(img[y + 1, x], light, rng.uniform(0.35, 0.7))
        y = y1
        i += 1
    return img


def mixed_copper(rng):
    """Mixed copper ore: green malachite + blue azurite + copper patches."""
    img, topo = canvas((116, 112, 106), 0.5)
    specs = [((60, 168, 100), (24, 100, 60)), ((48, 96, 196), (18, 44, 116)), ((186, 100, 56), (120, 54, 28))]
    for i, (m_c, d_c) in enumerate(specs):
        for _ in range(rng.randint(1, 2)):
            cx, cy = rng.randint(3, 12), rng.randint(3, 12)
            m, dr = new_mask()
            blob(dr, cx, cy, rng.uniform(1.6, 2.6), rng, 5)
            img, topo = blit(img, topo, m, m_c, d_c, 0.4)
    return shade(img, topo)


# ----------------------------------------------------------------- palette
SPEC = {
    "chalcopyrite_ore":  ("irid", dict(main=(204, 166, 64), light=(246, 214, 122), dark=(110, 80, 24),
                                       irid=[(70, 150, 140), (120, 96, 168)])),
    "bornite_ore":       ("irid", dict(main=(174, 86, 50), light=(226, 142, 96), dark=(92, 40, 26),
                                       irid=[(104, 66, 152), (52, 110, 156), (98, 156, 118)])),
    "covellite_ore":     ("irid", dict(main=(52, 62, 126), light=(118, 138, 206), dark=(22, 28, 64),
                                       irid=[(148, 108, 188), (198, 158, 88)])),
    "chalcocite_ore":    ("octa", dict(main=(66, 68, 74), light=(150, 154, 162), dark=(18, 18, 22), count=4)),
    "cubanite_ore":      ("octa", dict(main=(168, 130, 60), light=(222, 186, 104), dark=(92, 64, 22), count=4)),
    "tetrahedrite_ore":  ("octa", dict(main=(58, 60, 66), light=(136, 140, 148), dark=(16, 16, 20), count=4)),
    "tennantite_ore":    ("octa", dict(main=(52, 56, 66), light=(124, 130, 142), dark=(14, 16, 20), count=4)),
    "magnetite_ore":     ("octa", dict(main=(46, 48, 54), light=(118, 122, 132), dark=(10, 10, 14), count=4)),
    "galena_ore":        ("silver", dict(main=(190, 196, 206), light=(242, 246, 252), dark=(92, 98, 112))),
    "sphalerite_ore":    ("botry", dict(mid=(156, 114, 54), dark=(52, 32, 12), light=(214, 176, 104), rings=3)),
    "azurite_ore":       ("prism", dict(mid=(44, 92, 196), dark=(16, 38, 108), light=(126, 172, 246), count=3)),
    "chalcanthite_ore":  ("prism", dict(mid=(66, 140, 222), dark=(24, 60, 132), light=(160, 212, 250), count=4)),
    "scheelite_ore":     ("prism", dict(mid=(232, 226, 206), dark=(148, 140, 116), light=(252, 250, 242), count=3)),
    "malachite_ore":     ("botry", dict(mid=(52, 158, 94), dark=(20, 92, 52), light=(124, 216, 150), rings=3)),
    "torbernite_ore":    ("mica", dict(mid=(74, 202, 116), dark=(22, 112, 62), light=(180, 250, 202), count=4)),
    "molybdenite_ore":   ("plates", dict(mid=(152, 156, 164), dark=(72, 76, 86), light=(216, 220, 228), count=5)),
    "chrysocolla_ore":   ("botry", dict(mid=(72, 186, 190), dark=(26, 108, 124), light=(152, 234, 234), rings=2)),
    "tenorite_ore":      ("soot", dict()),
    "cuprovanadite_ore": ("crust", dict(mid=(168, 150, 52), dark=(100, 80, 22), light=(232, 198, 100), dendrites=1, threshold=0.58)),
    "native_copper_ore": ("dendrite", dict(main=(192, 98, 54), light=(246, 172, 122), color=(146, 58, 30))),
    "cuprite_ore":       ("octa", dict(main=(126, 40, 38), light=(206, 92, 74), dark=(58, 10, 12), count=4)),
    "brochantite_ore":   ("mica", dict(mid=(46, 164, 112), dark=(18, 96, 62), light=(132, 230, 172), count=5)),
    "massive_skarn_ore": ("mixed_skarn", {}),
    "coal_seam":         ("coal", dict(dark=(12, 12, 14), mid=(52, 52, 58), light=(150, 150, 160))),
}


def plates(rng, mid, dark, light, count=5):
    """Molybdenite: greasy lead-grey plates."""
    img, topo = canvas((116, 114, 110), 0.5)
    for _ in range(count):
        cx, cy = rng.randint(3, 11), rng.randint(3, 11)
        w, h = rng.randint(3, 4), rng.randint(2, 3)
        m, dr = new_mask()
        dr.polygon([(cx, cy), (cx + w, cy + 1), (cx + w - 1, cy + h), (cx - 1, cy + h - 1)], fill=255)
        img, topo = blit(img, topo, m, mid, dark, 0.5)
        for x in range(cx, min(W, cx + w)):
            img[cy, x] = mix(img[cy, x], light, 0.55)
    return shade(img, topo)


def soot(rng):
    """Tenorite: black sooty patches on rock, dull metallic glints."""
    img, topo = canvas((116, 114, 110), 0.5)
    for _ in range(rng.randint(3, 4)):
        cx, cy = rng.uniform(3.5, 12), rng.uniform(3.5, 12)
        m, dr = new_mask()
        blob(dr, cx, cy, rng.uniform(1.8, 2.8), rng, 6)
        img, topo = blit(img, topo, m, (42, 40, 40), (18, 16, 16), 0.35)
        # dull glints
        for _ in range(2):
            gx = int(cx + rng.uniform(-1.2, 1.2))
            gy = int(cy + rng.uniform(-1.2, 1.2))
            if 0 <= gx < W and 0 <= gy < W and m.getpixel((gx, gy)):
                img[gy, gx] = mix(img[gy, gx], (96, 92, 88), 0.8)
    return shade(img, topo)



_MASK = np.zeros((W, W), np.float32)


def grainify(arr, amp=5.0):
    rng = np.random.default_rng(int(arr.sum()) & 0xFFFF)
    noise = rng.normal(0.0, amp, (W, W, 1))
    return np.clip(arr + noise, 0, 255)


def _render(name, seed):
    global random
    random = random_module.Random(seed)
    _MASK.fill(0.0)
    kind, p = SPEC[name]
    if kind == "silver":
        return grainify(silver_cleavage(random, p["main"], p["light"], p["dark"]))
    if kind == "octa":
        return grainify(octahedra(random, p["main"], p["light"], p["dark"], p["count"]))
    if kind == "prism":
        return grainify(prisms(random, p["mid"], p["dark"], p["light"], p["count"]))
    if kind == "botry":
        return grainify(botryoidal(random, p["dark"], p["mid"], p["light"], p["rings"]))
    if kind == "irid":
        return grainify(metal_irid(random, p["main"], p["light"], p["dark"], p["irid"]))
    if kind == "mica":
        return grainify(mica_books(random, p["mid"], p["dark"], p["light"], p["count"]))
    if kind == "plates":
        return grainify(plates(random, p["mid"], p["dark"], p["light"], p["count"]))
    if kind == "soot":
        return soot(random)
    if kind == "crust":
        return crust(random, p["mid"], p["dark"], p["light"], p["dendrites"], p.get("threshold", 0.52))
    if kind == "dendrite":
        return copper_dendrite(random, p["main"], p["light"], p["color"])
    if kind == "coal":
        return vitreous_bands(random, p["dark"], p["mid"], p["light"])
    if kind == "mixed_skarn":
        img2, topo2 = canvas((106, 114, 102), 0.5)
        for c, d in [((158, 92, 66), (84, 42, 30)), ((96, 138, 74), (44, 74, 34)), ((60, 62, 66), (24, 24, 28))]:
            for _ in range(2):
                m, dr = new_mask()
                blob(dr, random.randint(3, 12), random.randint(3, 12), random.uniform(1.6, 2.8), random, 5)
                img2, topo2 = blit(img2, topo2, m, c, d, 0.4)
        return shade(img2, topo2)
    raise ValueError(kind)


def render(name, seed):
    arr = _render(name, seed)
    frng = random_module.Random(seed * 31 + 7)
    return fracture(np.asarray(arr, np.float32), _MASK, frng, 1)


import random as random_module


def build_sheet(images, path, scale=8, cols=8):
    rows = (len(images) + cols - 1) // cols
    cw, ch = W * scale + 10, W * scale + 24
    sheet = Image.new("RGB", (cols * cw, rows * ch), (28, 28, 30))
    d = ImageDraw.Draw(sheet)
    for i, (n, im) in enumerate(images):
        big = im.resize((W * scale, W * scale), Image.NEAREST)
        x, y = (i % cols) * cw + 5, (i // cols) * ch + 4
        sheet.paste(big, (x, y), big)
        d.text((x, y + W * scale + 3), n, fill=(226, 226, 226))
    sheet.save(path)


def main(argv):
    install = "--install" in argv
    names = sorted(SPEC)
    out = []
    for i, n in enumerate(names):
        arr = render(n, 20261026 + i * 977)
        out.append((n, Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB").convert("RGBA")))
    os.makedirs(PREVIEW, exist_ok=True)
    build_sheet(out, os.path.join(PREVIEW, "ore_sheet_v3.png"))
    print("rendered", len(out), "-> _geo_preview/ore_sheet_v3.png")
    if install:
        backup = os.path.join(PREVIEW, "backup_ore")
        os.makedirs(backup, exist_ok=True)
        for n, im in out:
            src = os.path.join(TEX, n + ".png")
            if os.path.exists(src):
                shutil.copy2(src, os.path.join(backup, n + ".png"))
            im.save(src)
        print("installed", len(out))


if __name__ == "__main__":
    main(sys.argv[1:])
