"""Generate the 1024x1024 texture atlas for the big oak tree model.

Pure procedural pixel art: ribbed bark swatches, cut-out leaf-cluster cards,
opaque interior leaf tiles, end grain, acorns and grass tufts.  No vanilla
texture is copied.  Run with the bundled runtime python (needs numpy + Pillow).
"""
from __future__ import annotations
import json
import math
import os
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
OUT_DIR = os.path.join(HERE, "bb_projects", "oak_tree")
os.makedirs(OUT_DIR, exist_ok=True)
W = H = 1024


def hex2rgb(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


def smooth_noise(rng, w, h, cell, blur=1.0):
    """Low-res random field upsampled smoothly to (h, w), values ~0..1."""
    cw = max(2, int(round(w / cell)) + 2)
    ch = max(2, int(round(h / cell)) + 2)
    arr = (rng.random((ch, cw)) * 255).astype(np.uint8)
    im = Image.fromarray(arr, "L").resize((w, h), Image.BICUBIC)
    if blur > 0:
        im = im.filter(ImageFilter.GaussianBlur(blur))
    return np.asarray(im, dtype=np.float32) / 255.0


# ---------------------------------------------------------------------------
# bark
# ---------------------------------------------------------------------------
BARK_PALETTES = {
    "greybrown": ["#1d1915", "#2d261f", "#43392e", "#584a3b", "#6c5c4a", "#80705b", "#94836d", "#a89880"],
    "warm": ["#201712", "#32251c", "#49372a", "#5e4936", "#735a42", "#886e51", "#9c8161", "#b09572"],
    "grey": ["#1b1b18", "#2c2b26", "#41403a", "#55534a", "#69665a", "#7d7a6c", "#928e7e", "#a5a190"],
    "dark": ["#16130f", "#241d17", "#382d23", "#4a3b2d", "#5c4938", "#6c5844", "#7c6852", "#8d7860"],
}


def paint_bark(w, h, seed, ridges=None, palette="greybrown", moss=0.0, moss_bias="bottom",
               lichen=0.5, contrast=1.0, cracks=True, knots=0):
    """Vertical-grain bark (w wide, h tall) as float RGB 0..255."""
    rng = np.random.default_rng(seed)
    pal = np.array([hex2rgb(c) for c in BARK_PALETTES[palette]], dtype=np.float32)
    xs = np.arange(w, dtype=np.float32)[None, :]
    ys = np.arange(h, dtype=np.float32)[:, None]
    if ridges is None:
        ridges = max(2, int(round(w / 24.0)))
    ridges = max(2, int(ridges))
    # ridge centres & boundaries; slightly irregular
    centres = (np.arange(ridges) + 0.5) * (w / ridges) + rng.uniform(-0.18, 0.18, ridges) * (w / ridges)
    centres = np.clip(centres, 2, w - 3)
    bounds = [0.0] + [float((centres[i] + centres[i + 1]) / 2) for i in range(ridges - 1)] + [float(w - 1)]
    # wandering fissures (boundaries) with a random walk
    fissures = []
    for b in bounds:
        x = b + rng.uniform(-1.5, 1.5)
        line = np.empty(h, dtype=np.float32)
        for y in range(h):
            x = np.clip(x + rng.normal(0, 0.42), 0, w - 1)
            line[y] = x
        # light smoothing
        line = np.convolve(np.pad(line, 2, mode="edge"), np.ones(5) / 5, mode="valid")
        fissures.append(line[:h])
    fx = np.array(fissures)  # (ridges+1, h)
    dist = np.full((h, w), 1e6, dtype=np.float32)
    for line in fx:
        d = np.abs(xs - line[:, None])
        dist = np.minimum(dist, d)
    # distance to nearest ridge centre
    dcen = np.full((h, w), 1e6, dtype=np.float32)
    for c in centres:
        dcen = np.minimum(dcen, np.abs(xs - c))

    shade = np.zeros((h, w), dtype=np.float32)
    # per-ridge tone + vertical streaks
    rid = np.zeros((w,), dtype=np.int32)
    for x in range(w):
        rid[x] = int(np.argmin(np.abs(centres - x)))
    for r in range(ridges):
        m = rid == r
        row_tone = smooth_noise(rng, 1, h, max(8, h / 9), blur=0.6)[:, 0]
        streak = smooth_noise(rng, 3, h, max(4, h / 22), blur=0.0)[:, 1]
        tone = rng.uniform(-0.055, 0.055) + 0.10 * (row_tone - 0.5) + 0.06 * (streak - 0.5)
        shade[:, m] += tone[:, None]
    # ridge relief: lighter at centre, with a soft bump
    half = (w / ridges) * 0.5
    bump = np.clip(1.0 - dcen / (half * 1.15), 0, 1)
    shade += (bump - 0.45) * 0.20
    # fissures: dark core + soft halo
    shade -= np.exp(-(dist / 1.35) ** 2) * 0.36
    shade -= np.exp(-(dist / 4.2) ** 2) * 0.14
    # streak-wise fine vertical variation
    fine_v = smooth_noise(rng, w, h, 2.2, blur=0.0) - 0.5
    shade += fine_v * 0.10
    # mottled large patches
    mott = smooth_noise(rng, w, h, max(10, min(w, h) / 5), blur=1.2) - 0.5
    shade += mott * 0.12
    # tiny per-pixel grain
    grain = rng.normal(0, 0.018, (h, w)).astype(np.float32)
    shade += grain
    # horizontal hairline checks/cracks
    crack_mask = np.zeros((h, w), dtype=np.float32)
    if cracks:
        n_cracks = max(4, int(w * h / 1500))
        for _ in range(n_cracks):
            cx = rng.integers(2, w - 3)
            cy = rng.integers(1, h - 2)
            ln = rng.integers(2, max(3, min(8, w // 6)))
            for k in range(ln):
                xx = cx + k
                yy = cy + (1 if rng.random() < 0.12 else 0)
                if 0 <= xx < w and 0 <= yy < h:
                    crack_mask[yy, xx] = max(crack_mask[yy, xx], rng.uniform(0.45, 1.0))
        crack_mask = np.asarray(Image.fromarray((crack_mask * 255).astype(np.uint8), "L")
                                .filter(ImageFilter.GaussianBlur(0.45)), dtype=np.float32) / 255.0
        shade -= crack_mask * 0.33
    # knots
    for _ in range(knots):
        kx = rng.integers(w // 5, w - w // 5)
        ky = rng.integers(h // 6, h - h // 6)
        ry = rng.integers(4, 9)
        rx = rng.integers(3, max(4, ry // 2 + 2))
        d = np.sqrt(((xs - kx) / rx) ** 2 + ((ys - ky) / ry) ** 2)
        knot_dark = np.clip((1.2 - d) / 0.22, 0, 1)
        shade -= knot_dark * 0.42
        swirl = np.clip((1.8 - d) / 0.3, 0, 1)
        shade += swirl * 0.08
    # squish contrast
    shade = 0.5 + (shade - 0.5) * contrast
    # map brightness to palette with 8 stops
    v = np.clip(0.5 + shade * 2.15, 0, 1) * (len(pal) - 1)
    i0 = np.floor(v).astype(np.int32)
    i1 = np.minimum(i0 + 1, len(pal) - 1)
    f = (v - i0)[..., None]
    rgb = pal[i0] * (1 - f) + pal[i1] * f
    rgb += rng.normal(0, 2.2, (h, w, 1)).astype(np.float32)

    # ---- lichen ----
    if lichen > 0:
        n_spots = int(round(w * h / 900.0 * lichen))
        for _ in range(n_spots):
            cxp = rng.integers(1, w - 1)
            cyp = rng.integers(1, h - 1)
            radx = rng.uniform(1.4, max(2.0, min(w, 12) * 0.20))
            rady = rng.uniform(1.2, 5.5)
            x0 = max(0, int(cxp - radx * 1.6)); x1 = min(w, int(cxp + radx * 1.6) + 1)
            y0 = max(0, int(cyp - rady * 1.6)); y1 = min(h, int(cyp + rady * 1.6) + 1)
            if x1 <= x0 or y1 <= y0:
                continue
            sub = rgb[y0:y1, x0:x1]
            gx = np.arange(x0, x1)[None, :]; gy = np.arange(y0, y1)[:, None]
            dd = ((gx - cxp) / radx) ** 2 + ((gy - cyp) / rady) ** 2
            jitter = rng.random(dd.shape)
            m = (dd * (0.72 + 0.55 * jitter)) < 1.0
            # pale grey-green, with slightly darker rim pixel
            pale = np.array(hex2rgb(rng.choice(["#a3a991", "#b4b89f", "#969c84", "#c0c3a8", "#a9ad8f"])), dtype=np.float32)
            if rng.random() < 0.16:
                pale = np.array(hex2rgb("#b5a273"), dtype=np.float32)
            base = sub * 0.22 + pale * 0.78
            # keep some bark texture showing through
            tex = (rng.random(dd.shape)[..., None] - 0.5) * 22
            sub[m] = (base + tex)[m]
            rgb[y0:y1, x0:x1] = sub

    # ---- moss ----
    if moss > 0:
        if moss_bias == "bottom":
            g = np.clip((ys / max(1, h - 1) - (1.0 - moss)) / max(0.08, moss), 0, 1) * np.ones((1, w), dtype=np.float32)
        elif moss_bias == "top":
            g = np.clip(((1 - ys / max(1, h - 1)) - (1.0 - moss)) / max(0.08, moss), 0, 1) * np.ones((1, w), dtype=np.float32)
        else:  # all over
            g = np.full((h, w), moss, dtype=np.float32)
        coarse = smooth_noise(rng, w, h, max(7, min(w, h) / 7), blur=1.2)
        med = smooth_noise(rng, w, h, max(3, min(w, h) / 20), blur=0.4)
        score = coarse * 0.62 + med * 0.25 + g * 0.58
        mask = score > (0.69 - 0.16 * g.mean())
        mask &= (fine_v + 0.5) > 0.28
        # fewer moss in deep fissures
        mask &= dist > 1.1
        moss_pal = np.array([hex2rgb(c) for c in
                             ["#2b3a1c", "#374b22", "#465e2a", "#567231", "#688439", "#7d9744", "#90a84f"]], dtype=np.float32)
        lum = np.clip((bump.mean(axis=0, keepdims=True) * 0.5 + fine_v * 0.55 + rng.normal(0, 0.06, (h, w)) + 0.35), 0, 1)
        lum = np.clip(lum * 0.72 + (coarse - 0.5) * 0.45 + 0.10, 0, 0.999)
        mv = lum * (len(moss_pal) - 1)
        mi = mv.astype(np.int32)
        mf = (mv - mi)[..., None]
        mcol = moss_pal[mi] * (1 - mf) + moss_pal[mi + 1] * mf
        mcol += rng.normal(0, 4, (h, w, 1)).astype(np.float32)
        rgb[mask] = mcol[mask]
        # a few pale dry moss/lichen dots on top
        dots = (rng.random((h, w)) > 0.994) & mask
        rgb[dots] = np.array([150, 160, 105], dtype=np.float32)

    return np.clip(rgb, 0, 255)


def bark_final(w, h, seed, horizontal=False, **kw):
    """Return PIL RGB image; if horizontal, grain runs along X (long axis)."""
    if horizontal:
        arr = paint_bark(h, w, seed, **kw)
        arr = np.transpose(arr, (1, 0, 2))
        if kw.get("moss_bias") == "auto_top":
            pass
    else:
        arr = paint_bark(w, h, seed, **kw)
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")


def paint_endgrain(size, seed, tone="tan"):
    rng = np.random.default_rng(seed)
    w = h = size
    xs = np.arange(w)[None, :] - (w - 1) / 2
    ys = np.arange(h)[:, None] - (h - 1) / 2
    if tone == "tan":
        cols = ["#3a2b1c", "#6f5337", "#9b7850", "#b89365", "#d0ad7d", "#e0c290"]
    elif tone == "weathered":
        cols = ["#2e281f", "#574a39", "#7d6c54", "#988668", "#ae9d80", "#c2b294"]
    else:
        cols = ["#2b2a22", "#4f4c3e", "#76715e", "#8f8a73", "#a6a086", "#bab497"]
    pal = np.array([hex2rgb(c) for c in cols], dtype=np.float32)
    cx, cy = rng.uniform(-w * 0.07, w * 0.07), rng.uniform(-h * 0.07, h * 0.07)
    rx, ry = rng.uniform(0.9, 1.1), rng.uniform(0.9, 1.1)
    ang = rng.uniform(0, math.pi)
    xr = xs * math.cos(ang) + ys * math.sin(ang) - cx
    yr = -xs * math.sin(ang) + ys * math.cos(ang) - cy
    rr = np.sqrt((xr / rx) ** 2 + (yr / ry) ** 2)
    # wobbly rings
    wob = np.sin(np.arctan2(yr, xr) * 3 + rng.uniform(0, 6)) * 0.9
    val = 0.52 + 0.28 * np.sin((rr + wob * 0.06) * 1.8 + 0.5) + 0.10 * np.cos(rr * 3.4)
    val += (rng.random((h, w)) - 0.5) * 0.07
    # radial cracks
    for _ in range(rng.integers(2, 5)):
        a = rng.uniform(0, 2 * math.pi)
        r0 = rng.uniform(0.0, 0.25) * w
        r1 = rng.uniform(0.42, 0.60) * w
        for t in np.linspace(r0, r1, 36):
            a2 = a + 0.012 * t
            px = int(round(w / 2 + t * math.cos(a2))); py = int(round(h / 2 + t * math.sin(a2)))
            if 0 <= px < w and 0 <= py < h:
                val[py, px] -= 0.42
                if rng.random() < 0.35 and px + 1 < w:
                    val[py, px + 1] -= 0.22
    # darker toward the rim, then bark-coloured rim
    edge = np.minimum(np.minimum(xs + w / 2, w / 2 - xs), np.minimum(ys + h / 2, h / 2 - ys)) * 2 / w
    v = np.clip(val, 0, 0.999) * (len(pal) - 1)
    i0 = v.astype(np.int32); f = (v - i0)[..., None]
    rgb = pal[i0] * (1 - f) + pal[i0 + 1] * f
    rgb += rng.normal(0, 3, (h, w, 1))
    # rim: irregular dark bark ring
    rim_rng = np.random.default_rng(seed + 91)
    ring = edge < (0.065 + 0.045 * np.sin(np.arctan2(ys, xs) * 5 + 1.2) + 0.02 * (rim_rng.random((h, w)) - 0.5))
    bcol = np.array(hex2rgb(rng.choice(["#3f352a", "#342c24", "#4a3d2f"])), dtype=np.float32)
    rgb[ring] = bcol + rim_rng.normal(0, 5, (int(ring.sum()), 1)).astype(np.float32)
    rgb = np.asarray(Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), "RGB")
                     .filter(ImageFilter.MedianFilter(3)), dtype=np.float32)
    # keep cracks crisp after median
    return Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), "RGB")


# ---------------------------------------------------------------------------
# leaves
# ---------------------------------------------------------------------------
LEAF_PALETTES = {
    "normal": dict(
        dark=["#1d3019", "#243a1d", "#2a4520", "#314f25"],
        mid=["#3a5927", "#42662b", "#4b712f", "#557d35"],
        light=["#658d3c", "#729b44", "#80a94b", "#8eb654"],
        vein=["#31512a", "#4d6f33", "#5f833d"],
    ),
    "sun": dict(
        dark=["#22381c", "#2a4521", "#335225"],
        mid=["#44682c", "#507832", "#5c8739", "#699440"],
        light=["#8bb14d", "#9bbf59", "#acce67", "#bddc77"],
        vein=["#486a2e", "#61893b", "#7a9f48"],
    ),
    "cool": dict(
        dark=["#182b1d", "#1f3524", "#27412c"],
        mid=["#335235", "#3d603d", "#487046", "#527a4d"],
        light=["#608a54", "#719c60", "#82ab6d", "#94ba7e"],
        vein=["#2f4f35", "#436847", "#557d52"],
    ),
    "deep": dict(
        dark=["#142417", "#1a2e1c", "#203822", "#274428"],
        mid=["#2d4f2a", "#355d2f", "#3e6934", "#47753a"],
        light=["#578641", "#649548", "#73a350", "#82b05a"],
        vein=["#274529", "#3b6233", "#4f793d"],
    ),
}


def leaf_polygon(cx, cy, ang, length, width, lobes=3, phase=0.0, n=16):
    ca, sa = math.cos(ang), math.sin(ang)
    upper, lower = [], []
    # profile: pointed base, rounded tip, lobed margins
    for i in range(n + 1):
        t = i / n
        prof = (math.sin(math.pi * (0.03 + 0.94 * t)) ** 0.62)
        lob = 0.70 + 0.30 * math.cos(2 * math.pi * lobes * t + phase)
        taper = 1.0 - 0.16 * t
        hw = max(0.55, width * 0.5 * prof * lob * taper)
        px = cx + (t - 0.5) * length * ca
        py = cy + (t - 0.5) * length * sa * 0.92
        # perpendicular
        upper.append((px - sa * hw, py + ca * hw))
        lower.append((px + sa * hw, py - ca * hw))
    return upper + lower[::-1]


def draw_leaf(dr, rng, pal, cx, cy, ang, length, width, layer, vein_alpha=255):
    col = rng.choice(pal[layer])
    lobes = int(rng.choice([2, 3, 3, 4]))
    phase = rng.uniform(0, 2 * math.pi)
    poly = leaf_polygon(cx, cy, ang, length, width, lobes, phase)
    dr.polygon(poly, fill=col)
    # darker underside rim on the shadow side
    if layer != "dark" and rng.random() < 0.6:
        shade = tuple(max(0, c - 16) for c in hex2rgb(col))
        # a few short notches at the base of lobes
        ca, sa = math.cos(ang), math.sin(ang)
        for s in (-1, 1):
            t = rng.uniform(0.25, 0.7)
            px = cx + (t - 0.5) * length * ca
            py = cy + (t - 0.5) * length * sa * 0.92
            hw = width * 0.33 * s
            p = (px - sa * hw, py + ca * hw)
            dr.line([p, (p[0] + ca * 1.2, p[1] + sa * 1.2)], fill=shade)
    # midrib
    if length >= 9:
        ca, sa = math.cos(ang), math.sin(ang)
        p0 = (cx - 0.42 * length * ca, cy - 0.42 * length * sa * 0.92)
        p1 = (cx + 0.38 * length * ca, cy + 0.38 * length * sa * 0.92)
        vc = hex2rgb(pal["vein"][layer == "light" and 2 or (layer == "dark" and 0 or 1)])
        vc = tuple(int(c * 0.84 + 40) if layer == "light" else int(c * 0.92) for c in vc)
        dr.line([p0, p1], fill=vc + (vein_alpha,))
    # stem
    if layer != "dark":
        ca, sa = math.cos(ang), math.sin(ang)
        p0 = (cx - 0.50 * length * ca, cy - 0.50 * length * sa * 0.92)
        p1 = (cx - 0.60 * length * ca, cy - 0.60 * length * sa * 0.92)
        dr.line([p0, p1], fill=tuple(max(0, c - 30) for c in hex2rgb(pal["mid"][1])) + (255,))


def make_leaf_cutout(seed, kind="normal", density=1.0, light=0.45, size=96):
    rng = np.random.default_rng(seed)
    palname = "normal" if kind == "normal" else ("sun" if kind == "sun" else "cool")
    if kind == "mix":
        palname = "normal"
    pal = LEAF_PALETTES[palname]
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    c = size / 2.0
    # organic silhouette radius
    R0 = size * 0.385
    ph1, ph2, ph3 = rng.uniform(0, 6.28, 3)

    def radius_at(theta):
        return R0 * (1.0 + 0.10 * math.sin(3 * theta + ph1) + 0.07 * math.sin(5 * theta + ph2) + 0.05 * math.sin(7 * theta + ph3))

    def place(count, layer, rmin, rmax, len_rng, wid_rng):
        placed = 0
        tries = 0
        while placed < count and tries < count * 30:
            tries += 1
            th = rng.uniform(0, 2 * math.pi)
            rad = radius_at(th) * rng.uniform(rmin, rmax)
            cx = c + rad * math.cos(th)
            cy = c + rad * math.sin(th) * 0.94
            length = rng.uniform(*len_rng)
            width = rng.uniform(*wid_rng)
            # orient outwards, biased a bit upward for a canopy spray
            ang = th + rng.normal(0, 0.56)
            if rng.random() < 0.30:
                ang = -math.pi / 2 + rng.normal(0, 0.9)
            if math.sin(ang) > 0 and rng.random() < 0.62:
                ang = -ang + rng.normal(0, 0.4)
            # keep inside tile
            ext = length * 0.62 + 2
            ex, ey = cx + ext * math.cos(ang), cy + ext * math.sin(ang) * 0.92
            margin = 1.5
            if not (margin + length * 0.15 < ex < size - margin - length * 0.15 and margin + length * 0.15 < ey < size - margin - length * 0.15):
                continue
            # avoid huge clumps too far outside
            draw_leaf(dr, rng, pal, cx, cy, ang, length, width, layer)
            placed += 1

    # dark under-layer: compact inner mass
    place(int(26 * density), "dark", 0.0, 0.62, (size * 0.105, size * 0.17), (size * 0.050, size * 0.085))
    # mid layer: covers most of the silhouette
    place(int(30 * density), "mid", 0.20, 0.95, (size * 0.095, size * 0.16), (size * 0.046, size * 0.078))
    # sun-lit top layer: biased to the upper/left side, fewer in the shadow half
    def place_light(count):
        placed = 0
        tries = 0
        while placed < count and tries < count * 40:
            tries += 1
            th = rng.uniform(0, 2 * math.pi)
            rad = radius_at(th) * rng.uniform(0.15, 0.96)
            cx = c + rad * math.cos(th)
            cy = c + rad * math.sin(th) * 0.94 - size * 0.015
            # light falls from upper-left: favor upper & left
            lit = 0.5 - 0.35 * (cy - c) / R0 - 0.22 * (cx - c) / R0
            if rng.random() > min(1.0, max(0.10, lit + 0.15)):
                continue
            length = rng.uniform(size * 0.075, size * 0.135)
            width = rng.uniform(size * 0.036, size * 0.064)
            ang = -math.pi / 2 + rng.normal(0, 1.15)
            ext = length * 0.6
            if not (3 + ext * 0.4 < cx + ext * math.cos(ang) < size - 3 - ext * 0.4 and 3 + ext * 0.4 < cy + ext * math.sin(ang) < size - 3 - ext * 0.4):
                continue
            draw_leaf(dr, rng, pal, cx, cy, ang, length, width, "light")
            placed += 1
    place_light(int(32 * light + 10))

    # a couple of yellowing / bronze accent leaves near the edges
    if rng.random() < 0.6 and density > 0.85:
        for _ in range(rng.integers(1, 3)):
            th = rng.uniform(0, 2 * math.pi)
            rad = radius_at(th) * rng.uniform(0.55, 0.9)
            cx = c + rad * math.cos(th); cy = c + rad * math.sin(th)
            ang = th + rng.normal(0, 0.5)
            length = rng.uniform(size * 0.075, size * 0.11)
            col = rng.choice(["#98a148", "#a9a04c", "#b8954a"])
            dr.polygon(leaf_polygon(cx, cy, ang, length, length * 0.44, 3, rng.uniform(0, 6)), fill=col)
            dr.line([(cx - 0.4 * length * math.cos(ang), cy - 0.4 * length * math.sin(ang)),
                     (cx + 0.36 * length * math.cos(ang), cy + 0.36 * length * math.sin(ang))],
                    fill="#7d7f38")
    # tiny holes: erase a few 1-2px gaps inside the mass for a less solid look
    px = np.array(img)
    for _ in range(int(4 * density)):
        hx = int(rng.integers(int(c - R0 * 0.5), int(c + R0 * 0.5)))
        hy = int(rng.integers(int(c - R0 * 0.5), int(c + R0 * 0.5)))
        rr = int(rng.integers(1, 3))
        px[max(0, hy - rr):hy + rr, max(0, hx - rr):hx + rr] = 0
    return Image.fromarray(px, "RGBA")


def make_leaf_core(seed, kind="deep", size=80):
    rng = np.random.default_rng(seed)
    if kind == "deep":
        pal = LEAF_PALETTES["deep"]
        base = ["#101c12", "#132216", "#162719"]
    else:
        pal = LEAF_PALETTES["normal"]
        base = ["#172817", "#1c2f1b", "#21361e"]
    img = Image.new("RGBA", (size, size), "#132116")
    # opaque mottled shadow background tile
    arr = np.zeros((size, size, 3), dtype=np.uint8)
    rngb = np.random.default_rng(seed + 5)
    bc = np.array([hex2rgb(c) for c in base], dtype=np.float32)
    coarse = smooth_noise(rngb, size, size, 9, blur=1.5)
    idx = np.clip(((coarse - 0.3) * 4).astype(int), 0, len(base) - 1)
    arr[:] = bc[idx].astype(np.uint8)
    arr = np.asarray(Image.fromarray(arr, "RGB").filter(ImageFilter.GaussianBlur(0.4)))
    img = Image.fromarray(arr, "RGB").convert("RGBA")
    dr = ImageDraw.Draw(img)
    # dense leaves covering everything
    for layer, count, lr, wr in (("dark", 30, (11, 17), (5, 8)), ("mid", 34, (10, 16), (4.5, 7.5)), ("light", 7, (8, 12), (4, 6))):
        for _ in range(count):
            cx = rng.uniform(4, size - 4)
            cy = rng.uniform(4, size - 4)
            ang = rng.uniform(0, 2 * math.pi)
            length = rng.uniform(*lr); width = rng.uniform(*wr)
            draw_leaf(dr, rng, pal, cx, cy, ang, length, width, layer)
    return img


def make_grass_tile(seed, w=48, h=48):
    rng = np.random.default_rng(seed)
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    dark = ["#263a1c", "#2e4621", "#365027"]
    mid = ["#49692f", "#557837", "#61863d"]
    light = ["#7ea046", "#93b252", "#a8c160"]
    blades = int(rng.integers(10, 17))
    for i in range(blades):
        layer = "dark" if i < blades * 0.35 else ("mid" if i < blades * 0.78 else "light")
        cols = dict(dark=dark, mid=mid, light=light)[layer]
        bx = w * 0.5 + rng.normal(0, w * 0.13)
        lean = rng.normal(0, w * 0.30)
        height = rng.uniform(h * 0.36, h * 0.92)
        bw = rng.uniform(1.8, 3.2)
        col = rng.choice(cols)
        pts = []
        n = 7
        for k in range(n + 1):
            t = k / n
            cx = bx + lean * (t ** 1.7)
            cy = h - 1 - height * t
            hw = bw * (1 - t) ** 0.75 + 0.25
            pts.append((cx - hw, cy))
        for k in range(n, -1, -1):
            t = k / n
            cx = bx + lean * (t ** 1.7)
            cy = h - 1 - height * t
            hw = bw * (1 - t) ** 0.75 + 0.25
            pts.append((cx + hw, cy))
        dr.polygon(pts, fill=col)
        # lit edge
        if layer != "dark":
            tipx = bx + lean; tipy = h - 1 - height
            dr.line([(tipx - 0.6, tipy + 2), (tipx - 1.2, tipy + height * 0.32)], fill=tuple(min(255, c + 20) for c in hex2rgb(col)))
    return img


def make_grain_tile(seed, w=16, h=16):
    rng = np.random.default_rng(seed)
    # horizontal metal-like grain streak variant
    base = np.array([hex2rgb("#5c4a35")], dtype=np.float32)
    arr = np.zeros((h, w, 3), dtype=np.float32)
    for y in range(h):
        tone = rng.normal(0, 16)
        for x in range(w):
            arr[y, x] = base[0] + np.array([tone, tone * 0.8, tone * 0.6]) + rng.normal(0, 5, 3)
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")


def make_acorn_tiles():
    # nut: 16x16 vertical gradient, warm brown with lit left side
    w = h = 16
    arr = np.zeros((h, w, 3), dtype=np.uint8)
    for y in range(h):
        for x in range(w):
            t = y / (h - 1)
            base = np.array(hex2rgb("#7c5a2e")).astype(np.float32)
            if y > h * 0.62:
                base = np.array(hex2rgb("#6a4a24")).astype(np.float32)
            if y > h * 0.86:
                base = np.array(hex2rgb("#553a1c")).astype(np.float32)
            hl = max(0.0, 1 - abs(x - 4.2) / 2.4) * 52
            sh = max(0.0, (x - 9) / 6.0) * -28
            arr[y, x] = np.clip(base + hl + sh + np.random.default_rng(y * 31 + x).normal(0, 3), 0, 255)
    nut = Image.fromarray(arr, "RGB")
    # cap: 16x16 grey-brown scales, darker at bottom rim
    cap = Image.new("RGB", (16, 16), "#6a5b43")
    d = ImageDraw.Draw(cap)
    rng = np.random.default_rng(77)
    for y in range(16):
        for x in range(16):
            if (x + y) % 4 == 0 or (x - y) % 5 == 0:
                c = tuple(max(0, c - rng.integers(8, 24)) for c in hex2rgb("#75654a"))
            else:
                c = tuple(min(255, c + rng.integers(-8, 10)) for c in hex2rgb("#857456"))
            if y > 11:
                c = tuple(max(0, c - 22) for c in c)
            if x <= 2:
                c = tuple(min(255, c + 16) for c in c)
            cap.putpixel((x, y), c)
    return nut, cap


# ---------------------------------------------------------------------------
# atlas assembly
# ---------------------------------------------------------------------------
def build_atlas():
    atlas = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    regions = {}

    def put(name, im, x, y):
        atlas.paste(im.convert("RGBA"), (x, y))
        regions[name] = {"x": x, "y": y, "w": im.width, "h": im.height}

    # ---- cut-out leaf cluster cards: 4 x 3 tiles of 96px ----
    leaf_specs = [
        ("leaf_01", 101, "normal", 1.00, 0.48),
        ("leaf_02", 102, "normal", 1.02, 0.40),
        ("leaf_03", 103, "mix", 0.88, 0.52),
        ("leaf_04", 104, "sun", 1.00, 0.55),
        ("leaf_05", 105, "sun", 0.90, 0.62),
        ("leaf_06", 106, "cool", 1.02, 0.45),
        ("leaf_07", 107, "cool", 0.92, 0.48),
        ("leaf_08", 108, "normal", 0.86, 0.55),
        ("leaf_09", 109, "normal", 1.00, 0.44),
        ("leaf_10", 110, "sun", 0.82, 0.58),
        ("leaf_11", 111, "normal", 0.94, 0.50),
        ("leaf_12", 112, "cool", 0.84, 0.40),
    ]
    for i, (nm, sd, kind, dens, light) in enumerate(leaf_specs):
        im = make_leaf_cutout(sd, kind=kind, density=dens, light=light)
        put(nm, im, (i % 4) * 96, (i // 4) * 96)

    # ---- opaque interior leaf cards: 4 x 2 tiles of 80px ----
    for i in range(8):
        sd = 201 + i
        kind = "deep" if i % 3 != 2 else "normal"
        im = make_leaf_core(sd, kind=kind)
        put("core_%02d" % (i + 1), im, 384 + (i % 4) * 80, (i // 4) * 80)

    # ---- acorn, grass ----
    nut, cap = make_acorn_tiles()
    put("acorn_nut", nut, 736, 0)
    put("acorn_cap", cap, 752, 0)
    for i in range(4):
        put("grass_%02d" % (i + 1), make_grass_tile(301 + i), 736 + i * 56, 24)

    # ---- bark swatches ----
    # vertical: (name, w, h, kwargs for paint_bark)
    v_specs = [
        ("v_base", 84, 52, dict(seed=401, ridges=3, palette="greybrown", lichen=0.35)),
        ("v_base_moss", 84, 52, dict(seed=402, ridges=3, palette="warm", lichen=0.25, moss=0.95, moss_bias="bottom")),
        ("v_knuckle", 76, 76, dict(seed=413, ridges=3, palette="warm", lichen=0.32, knots=1)),
        ("v_knuckle_moss", 76, 76, dict(seed=414, ridges=3, palette="warm", lichen=0.22, moss=0.72, moss_bias="bottom")),
        ("v_trunk", 88, 156, dict(seed=403, ridges=4, palette="greybrown", lichen=0.55, knots=1)),
        ("v_trunk_b", 88, 156, dict(seed=404, ridges=4, palette="grey", lichen=0.7, knots=0)),
        ("v_trunk_moss", 88, 156, dict(seed=405, ridges=4, palette="warm", lichen=0.35, moss=0.46, moss_bias="bottom")),
        ("v_trunk_slim", 68, 150, dict(seed=415, ridges=3, palette="greybrown", lichen=0.45, knots=1)),
        ("v_branch_stout", 36, 84, dict(seed=416, ridges=2, palette="grey", lichen=0.30, contrast=1.08)),
        ("v_rib", 36, 140, dict(seed=406, ridges=2, palette="grey", lichen=0.35, contrast=1.1)),
        ("v_rib_b", 36, 140, dict(seed=407, ridges=3, palette="greybrown", lichen=0.25, contrast=1.05)),
        ("v_rib_moss", 36, 140, dict(seed=408, ridges=2, palette="warm", lichen=0.2, moss=0.62, moss_bias="bottom")),
        ("v_branch", 28, 110, dict(seed=409, ridges=2, palette="greybrown", lichen=0.30, contrast=1.08)),
        ("v_branch_b", 28, 110, dict(seed=410, ridges=2, palette="grey", lichen=0.30, contrast=1.05)),
        ("v_twig", 18, 64, dict(seed=411, ridges=2, palette="greybrown", lichen=0.12, contrast=1.06, cracks=False)),
        ("v_twig_b", 18, 64, dict(seed=412, ridges=2, palette="grey", lichen=0.10, contrast=1.05, cracks=False)),
    ]
    # horizontal: (name, length, thickness)
    h_specs = [
        ("h_limb_big", 156, 52, dict(seed=501, ridges=4, palette="greybrown", lichen=0.50, knots=1)),
        ("h_limb_big_moss", 156, 52, dict(seed=502, ridges=4, palette="greybrown", lichen=0.25, moss=0.34, moss_bias="top")),
        ("h_limb_fat", 116, 58, dict(seed=515, ridges=4, palette="greybrown", lichen=0.45, knots=1)),
        ("h_limb_fat_moss", 116, 58, dict(seed=516, ridges=4, palette="warm", lichen=0.30, moss=0.28, moss_bias="top")),
        ("h_limb_fat_b", 116, 58, dict(seed=517, ridges=4, palette="grey", lichen=0.40, knots=0)),
        ("h_limb_med", 136, 42, dict(seed=503, ridges=3, palette="grey", lichen=0.45, knots=1)),
        ("h_limb_med_b", 136, 42, dict(seed=504, ridges=3, palette="greybrown", lichen=0.40, contrast=1.05)),
        ("h_limb_med_moss", 136, 42, dict(seed=505, ridges=3, palette="greybrown", lichen=0.22, moss=0.30, moss_bias="top")),
        ("h_limb_thin", 108, 26, dict(seed=506, ridges=2, palette="greybrown", lichen=0.28, cracks=False)),
        ("h_limb_thin_b", 108, 26, dict(seed=507, ridges=2, palette="grey", lichen=0.24, cracks=False)),
        ("h_stump", 84, 52, dict(seed=508, ridges=3, palette="warm", lichen=0.30)),
        ("h_stump_moss", 84, 52, dict(seed=509, ridges=3, palette="warm", lichen=0.20, moss=0.42, moss_bias="top")),
        ("h_root", 120, 34, dict(seed=510, ridges=3, palette="dark", lichen=0.28, contrast=1.06)),
        ("h_root_b", 120, 34, dict(seed=511, ridges=3, palette="greybrown", lichen=0.22, contrast=1.04)),
        ("h_root_moss", 120, 34, dict(seed=512, ridges=3, palette="dark", lichen=0.15, moss=0.55, moss_bias="top")),
        ("h_twig", 76, 16, dict(seed=513, ridges=2, palette="greybrown", lichen=0.10, cracks=False)),
        ("h_twig_b", 76, 16, dict(seed=514, ridges=2, palette="grey", lichen=0.10, cracks=False)),
    ]

    items = []
    for nm, w, h, kw in v_specs:
        items.append((nm, w, h, False, kw))
    for nm, l, t, kw in h_specs:
        items.append((nm, l, t, True, kw))

    # shelf pack into y >= 288
    x = 4
    y = 288
    shelf_h = 0
    packed = {}
    for nm, w, h, horiz, kw in sorted(items, key=lambda it: -it[2]):
        if x + w + 4 > W:
            x = 4
            y += shelf_h + 6
            shelf_h = 0
        packed[nm] = (x, y, w, h, horiz, kw)
        x += w + 6
        shelf_h = max(shelf_h, h)
    for nm, (px, py, w, h, horiz, kw) in packed.items():
        if horiz:
            im = bark_final(w, h, horizontal=True, **kw)
        else:
            im = bark_final(w, h, horizontal=False, **kw)
        put(nm, im, px, py)

    # ---- end grain tiles ----
    put("end_tan", paint_endgrain(44, 601, "tan"), 4, 700)
    put("end_weathered", paint_endgrain(44, 602, "weathered"), 54, 700)
    put("end_grey", paint_endgrain(44, 603, "grey"), 104, 700)

    # Save
    atlas_path = os.path.join(OUT_DIR, "oak_tree.png")
    atlas.convert("RGBA").save(atlas_path)
    with open(os.path.join(OUT_DIR, "oak_tree_atlas.json"), "w", encoding="utf-8") as f:
        json.dump({"size": [W, H], "regions": regions}, f, indent=1)
    # preview: checkerboard composite
    bg = Image.new("RGBA", (W, H), (44, 48, 52, 255))
    # checker in top region so transparency is visible
    for yy in range(0, 288, 16):
        for xx in range(0, W, 16):
            if ((xx // 16) + (yy // 16)) % 2 == 0:
                bg.paste((56, 60, 64, 255), (xx, yy, xx + 16, min(288, yy + 16)))
    bg.alpha_composite(atlas)
    bg.convert("RGB").save(os.path.join(OUT_DIR, "oak_tree_atlas_preview.png"))
    # separate leaf contact sheet for close inspection
    sheet = Image.new("RGB", (4 * 192, 3 * 192), (70, 86, 96))
    for i in range(12):
        nm = "leaf_%02d" % (i + 1)
        reg = regions[nm]
        tile = atlas.crop((reg["x"], reg["y"], reg["x"] + reg["w"], reg["y"] + reg["h"])).resize((192, 192), Image.NEAREST)
        sheet.paste(tile, ((i % 4) * 192, (i // 4) * 192), tile)
    sheet.save(os.path.join(OUT_DIR, "oak_tree_leaves_preview.png"))
    print("atlas", atlas_path, "regions", len(regions), "y_end", y + shelf_h)


if __name__ == "__main__":
    build_atlas()
