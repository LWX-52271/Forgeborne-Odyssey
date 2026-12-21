#!/usr/bin/env python3
"""B2 crop sprites (16x16 RGBA) for the Blockbench-built cross-plane crop models.

Replaces the old opaque box-swatch models: each crop gets 8 stage sprites
(<crop>_stage_<age>.png) drawn with transparent background so the cross planes
read as real plants (leaves, stems, ears/panicles/pods).

Usage:  py -X utf8 tools/dev/gen_xia_crop_sprites.py
Output: src/main/resources/assets/forgeborneodyssey/textures/block/<crop>_stage_<age>.png
"""
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
TEX = ROOT / "src/main/resources/assets/forgeborneodyssey/textures/block"
S = 16

# (dark, mid, light) — taken from the B2 palette in gen_xia_settlement_b2.py
PAL = {
    "millet": {
        "leaf": ((62, 92, 38), (96, 132, 56), (132, 162, 76)),
        "ripe": ((120, 112, 52), (166, 158, 78), (196, 186, 104)),
        "grain": ((156, 118, 48), (216, 178, 84), (244, 212, 124)),
        "stem": ((70, 96, 40), (104, 134, 58), (140, 164, 82)),
    },
    "broomcorn_millet": {
        "leaf": ((60, 88, 42), (92, 126, 60), (124, 156, 80)),
        "ripe": ((124, 108, 54), (170, 152, 82), (198, 182, 108)),
        "grain": ((142, 102, 48), (198, 156, 88), (232, 194, 120)),
        "stem": ((66, 92, 44), (98, 130, 62), (132, 158, 88)),
    },
    "rice": {
        "leaf": ((54, 92, 40), (86, 128, 62), (122, 160, 84)),
        "ripe": ((118, 108, 52), (166, 156, 76), (198, 186, 100)),
        "grain": ((166, 126, 54), (222, 186, 96), (250, 224, 144)),
        "stem": ((62, 100, 44), (96, 136, 66), (130, 166, 92)),
    },
    "soybean": {
        "leaf": ((62, 98, 42), (98, 142, 64), (134, 174, 82)),
        "ripe": ((126, 112, 52), (176, 160, 80), (204, 188, 106)),
        "grain": ((112, 86, 44), (166, 136, 78), (204, 174, 108)),
        "stem": ((70, 98, 46), (104, 138, 66), (138, 168, 88)),
    },
}

HEIGHT = {
    "millet": [2.6, 3.8, 5.2, 6.8, 8.8, 11.0, 13.0, 14.6],
    "broomcorn_millet": [2.6, 4.0, 5.6, 7.4, 9.2, 11.4, 13.4, 14.8],
    "rice": [2.2, 3.8, 5.4, 7.0, 9.0, 11.0, 12.8, 14.2],
    "soybean": [2.4, 4.2, 6.0, 8.0, 9.8, 11.6, 13.0, 14.0],
}


def blank():
    return [[None for _ in range(S)] for _ in range(S)]


def put(img, x, y, col):
    xi, yi = int(round(x)), int(round(y))
    if 0 <= xi < S and 0 <= yi < S:
        img[yi][xi] = col


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def tone(pal, t):
    """dark(t=0) -> mid(t=0.5) -> light(t=1)."""
    if t < 0.5:
        return mix(pal[0], pal[1], t * 2.0)
    return mix(pal[1], pal[2], (t - 0.5) * 2.0)


def line(img, x0, y0, x1, y1, col):
    x0, y0, x1, y1 = int(round(x0)), int(round(y0)), int(round(x1)), int(round(y1))
    dx, dy = abs(x1 - x0), -abs(y1 - y0)
    sx = 1 if x0 < x1 else -1
    sy = 1 if y0 < y1 else -1
    err = dx + dy
    while True:
        put(img, x0, y0, col)
        if x0 == x1 and y0 == y1:
            break
        e2 = 2 * err
        if e2 >= dy:
            err += dy
            x0 += sx
        if e2 <= dx:
            err += dx
            y0 += sy


def bez(img, p0, p1, p2, pal, thick=1, t0=0.0, t1=1.0, steps=36, grain=False):
    """Quadratic bezier. colour runs dark->light from base to tip; grain speckles the ear."""
    prev = None
    for i in range(steps + 1):
        t = i / steps
        if t < t0 or t > t1:
            continue
        u = 1.0 - t
        x = u * u * p0[0] + 2 * u * t * p1[0] + t * t * p2[0]
        y = u * u * p0[1] + 2 * u * t * p1[1] + t * t * p2[1]
        if prev is not None and (abs(x - prev[0]) + abs(y - prev[1]) > 1.5):
            # fill the gap along the curve so thin blades stay continuous
            n = int(max(abs(x - prev[0]), abs(y - prev[1])))
            for k in range(1, n):
                fx = prev[0] + (x - prev[0]) * k / n
                fy = prev[1] + (y - prev[1]) * k / n
                c = pal[1]
                for t2 in range(thick):
                    put(img, fx + t2, fy, c)
                if thick >= 2:
                    put(img, fx, fy + 1, pal[0])
        c = tone(pal, t)
        if grain:
            c = pal[2] if (i % 3 == 0) else (pal[0] if (i % 3 == 1) else pal[1])
        put(img, x, y, c)
        for k in range(1, thick):
            put(img, x + k, y, tone(pal, max(0.0, t - 0.06 * k)))
        if thick >= 2:
            put(img, x, y + 1, tone(pal, max(0.0, t - 0.18)))
        prev = (x, y)


def blade(img, bx, by, dx, height, bend, pal, thick=1, droop=0.0):
    """One grass/tiller leaf: rises from (bx,by), bends sideways by dx, tip droops by droop px."""
    tipx = bx + dx
    tipy = by - height + droop
    ctrlx = bx + dx * 0.30 + bend
    ctrly = by - height * 0.72
    bez(img, (bx, by), (ctrlx, ctrly), (tipx, tipy), pal, thick=thick)


def panicle(img, sx, sy, side, length, pal, beads=True):
    """Drooping grain panicle: goes up a little, then arcs out and hangs down."""
    p0 = (sx, sy)
    p1 = (sx + side * length * 0.55, sy - length * 0.45)
    p2 = (sx + side * length, sy + length * 0.30)
    bez(img, p0, p1, p2, pal, thick=1)
    if beads:
        # little grain bumps along the hanging part
        for k in range(3):
            t = 0.55 + 0.16 * k
            u = 1 - t
            x = u * u * p0[0] + 2 * u * t * p1[0] + t * t * p2[0]
            y = u * u * p0[1] + 2 * u * t * p1[1] + t * t * p2[1]
            put(img, round(x) + (1 if side > 0 else -1), round(y) + (k % 2), pal[2])
            put(img, round(x), round(y) + 1, pal[0])


def ear(img, sx, sy, side, length, thick, pal):
    """Thick cylindrical ear (millet): bows out and hangs over."""
    p0 = (sx, sy)
    p1 = (sx + side * length * 0.55, sy - length * 0.55)
    p2 = (sx + side * length, sy + length * 0.35)
    bez(img, p0, p1, p2, pal, thick=thick, grain=True)


# ---------------------------------------------------------------- rice
def draw_rice(age):
    img = blank()
    P = PAL["rice"]
    h = HEIGHT["rice"][age]
    leaf = P["ripe"] if age >= 6 else P["leaf"]
    grain = P["grain"]
    rng = random.Random(1310 + age)
    # tillers: (base x offset, height factor)
    tillers = [(-0.6, 1.0), (0.7, 0.86), (-1.4, 0.72), (1.5, 0.66), (-0.2, 0.55)]
    nt = [1, 2, 2, 3, 3, 4, 4, 5][age]
    for ti in range(nt):
        ox, fh = tillers[ti]
        bx = 8.0 + ox
        th = h * fh
        # 1-2 slender arching leaves per tiller
        nleaf = 2 if age >= 2 else 1
        for li in range(nleaf):
            side = -1 if ((ti + li) % 2 == 0) else 1
            dx = side * (2.2 + 0.55 * th * 0.28) * (1.0 + 0.1 * li)
            bend = side * 0.6
            blade(img, bx + side * 0.4 * li, 15, dx, th * (0.92 if li == 0 else 0.72),
                  bend, leaf, thick=1, droop=1.4 + 0.35 * age if li == 0 else 0.6)
        # stem
        if age >= 2:
            line(img, bx, 15, bx, 15 - th * 0.78, tone(P["stem"], 0.55))
    # panicles: appear from age 4
    heads = [0, 0, 0, 0, 1, 2, 3, 4][age]
    hp = grain if age >= 6 else P["leaf"]
    for k in range(heads):
        ox, fh = tillers[k % len(tillers)]
        bx = 8.0 + ox
        sy = 15 - h * fh * 0.82
        side = 1 if k % 2 == 0 else -1
        length = 3.0 + 0.55 * k + (0.6 if age >= 6 else 0.0)
        panicle(img, bx, sy, side, length, hp)
    return img


# ---------------------------------------------------------------- millet
def draw_millet(age):
    img = blank()
    P = PAL["millet"]
    h = HEIGHT["millet"][age]
    leaf = P["ripe"] if age >= 6 else P["leaf"]
    rng = random.Random(2200 + age)
    nt = [1, 2, 2, 3, 3, 4, 4, 5][age]
    tillers = [(-0.4, 1.0), (0.8, 0.85), (-1.3, 0.74), (1.5, 0.66), (-0.1, 0.56)]
    for ti in range(nt):
        ox, fh = tillers[ti]
        bx = 8.0 + ox
        th = h * fh
        # upright narrow leaves, arching at the tip
        for li in range(2 if age >= 3 else 1):
            side = -1 if ((ti + li) % 2 == 0) else 1
            dx = side * (1.9 + 0.45 * li + 0.25 * th * 0.22)
            blade(img, bx, 15, dx, th * (0.9 if li == 0 else 0.7), side * 0.5, leaf,
                  thick=1, droop=0.9 + 0.25 * age)
        if age >= 2:
            line(img, bx, 15, bx, 15 - th * 0.80, tone(P["stem"], 0.6))
    # ears (foxtail): thick drooping cylinders from age 4
    heads = [0, 0, 0, 0, 1, 2, 2, 3][age]
    for k in range(heads):
        ox, fh = tillers[k % 2]
        bx = 8.0 + ox
        sy = 15 - h * fh * 0.82
        side = 1 if k % 2 == 0 else -1
        pal = P["grain"] if age >= 6 else P["leaf"]
        length = 2.6 + 0.7 * (age - 4) + 0.6 * k
        ear(img, bx, sy, side, length, 2, pal)
    return img


# ---------------------------------------------------------------- broomcorn millet
def draw_broomcorn(age):
    img = blank()
    P = PAL["broomcorn_millet"]
    h = HEIGHT["broomcorn_millet"][age]
    leaf = P["ripe"] if age >= 6 else P["leaf"]
    rng = random.Random(3300 + age)
    nt = [1, 2, 2, 3, 3, 4, 4, 5][age]
    tillers = [(-0.3, 1.0), (0.9, 0.84), (-1.4, 0.72), (1.6, 0.64), (0.0, 0.54)]
    for ti in range(nt):
        ox, fh = tillers[ti]
        bx = 8.0 + ox
        th = h * fh
        for li in range(2 if age >= 2 else 1):
            side = -1 if ((ti + li) % 2 == 0) else 1
            dx = side * (2.3 + 0.5 * li + 0.3 * th * 0.24)
            blade(img, bx, 15, dx, th * (0.92 if li == 0 else 0.68), side * 0.7, leaf,
                  thick=2 if age >= 3 else 1, droop=1.0 + 0.3 * age)
        if age >= 2:
            line(img, bx, 15, bx, 15 - th * 0.84, tone(P["stem"], 0.6))
    # loose broom-like panicle: fan of short branchlets from the stem top
    if age >= 5:
        heads = [0, 0, 0, 0, 0, 3, 5, 6][age]
        pal = P["grain"] if age >= 6 else P["leaf"]
        tips = [(-2.6, -0.4), (2.6, -0.4), (-1.3, -1.4), (1.3, -1.4), (-3.4, 1.6), (3.4, 1.6), (0.0, -2.2)]
        ox, fh = tillers[0]
        bx = 8.0 + ox
        sy = 15 - h * fh * 0.86
        for k in range(heads):
            ddx, ddy = tips[k]
            p1 = (bx + ddx * 0.45, sy + ddy * 0.65)
            p2 = (bx + ddx, sy + ddy + (1.4 if k < 4 else 0.0))
            bez(img, (bx, sy), p1, p2, pal, thick=1, grain=(age >= 6))
        # central upright spike
        line(img, bx, sy, bx, sy - 2.6, pal[1])
        put(img, bx, sy - 3.2, pal[2])
    return img


# ---------------------------------------------------------------- soybean
def oval(img, cx, cy, w, h, pal, up_light=True):
    """Small filled leaf blob centred at (cx,cy) with size w x h."""
    cx0 = int(round(cx - (w - 1) / 2.0))
    cy0 = int(round(cy - (h - 1) / 2.0))
    for iy in range(h):
        for ix in range(w):
            # cut the corners for a leaf-like oval
            if w >= 3 and h >= 2 and ((ix == 0 or ix == w - 1) and (iy == 0 or iy == h - 1)):
                continue
            t = 0.55 + 0.35 * (1.0 - iy / max(1, h - 1)) if up_light else 0.5
            if ix == 0 or ix == w - 1:
                t -= 0.25
            put(img, cx0 + ix, cy0 + iy, tone(pal, t))


def draw_soybean(age):
    img = blank()
    P = PAL["soybean"]
    h = HEIGHT["soybean"][age]
    leaf = P["ripe"] if age >= 6 else P["leaf"]
    grain = P["grain"]
    rng = random.Random(4400 + age)
    stem_pal = P["stem"]
    bx = 8.0
    stem_top = 15 - h * 0.92
    # central stem
    line(img, bx, 15, bx, stem_top, tone(stem_pal, 0.55))
    # leaflet pairs along the stem; trifoliate look: left, right, and a small centre leaflet
    nodes = [2, 3, 4, 4, 5, 5, 6, 6][age]
    for i in range(nodes):
        fy = 0.22 + 0.70 * (i / max(1, nodes - 1)) if nodes > 1 else 0.7
        cy = 15 - h * fy
        grow = min(1.0, 0.45 + 0.10 * age)
        w = int(round(2.0 + 1.6 * grow))  # 3..4 wide
        hh = 2 if age < 4 else 3
        side = -1 if i % 2 == 0 else 1
        off = 1.6 + 1.5 * grow
        oval(img, bx + side * off, cy, w, hh, leaf)
        # petiole
        line(img, bx, cy, bx + side * (off - 1), cy - 0.4, tone(stem_pal, 0.4))
        if age >= 3:
            oval(img, bx - side * off * 0.8, cy - 0.4, w - 1, hh, leaf)
        if age >= 5:
            oval(img, bx, cy - 1.6, w - 1, hh, leaf)
    if age == 0:
        oval(img, bx - 1.6, 12.4, 2, 1, leaf)
        oval(img, bx + 1.6, 12.4, 2, 1, leaf)
    if age == 1:
        oval(img, bx - 2.0, 11.4, 3, 2, leaf)
        oval(img, bx + 2.0, 11.4, 3, 2, leaf)
    # pods hanging from stem nodes (age >= 5)
    if age >= 5:
        npods = [0, 0, 0, 0, 0, 2, 4, 5][age]
        pod_pal = grain if age >= 6 else P["leaf"]
        for k in range(npods):
            fy = 0.30 + 0.55 * (k / max(1, npods - 1)) if npods > 1 else 0.5
            py = 15 - h * fy
            side = 1 if k % 2 == 0 else -1
            px = bx + side * (1.7 + 0.2 * (k // 2))
            plen = 3 if age >= 6 else 2
            for j in range(plen):
                put(img, px, py + j, tone(pod_pal, 0.75 if j % 2 == 0 else 0.35))
            put(img, px + 1, py + 1, tone(pod_pal, 0.5))
    return img


DRAW = {
    "millet": draw_millet,
    "broomcorn_millet": draw_broomcorn,
    "rice": draw_rice,
    "soybean": draw_soybean,
}


def main():
    for crop, fn in DRAW.items():
        for age in range(8):
            img = fn(age)
            out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
            for y in range(S):
                for x in range(S):
                    c = img[y][x]
                    if c is not None:
                        out.putpixel((x, y), (c[0], c[1], c[2], 255))
            path = TEX / f"{crop}_stage_{age}.png"
            path.parent.mkdir(parents=True, exist_ok=True)
            out.save(path)
        print(f"textures {crop}_stage_0..7")


if __name__ == "__main__":
    main()
