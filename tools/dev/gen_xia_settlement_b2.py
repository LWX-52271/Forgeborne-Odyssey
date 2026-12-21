"""Xia settlement B2 assets generator: millet / broomcorn millet / rice / soybean crops.

Generates (pure stdlib: zlib + struct):
  textures/block/<crop>_leaf|_ripe|_grain.png     (4 crops x 3, 16x16 opaque)
  textures/item/<seed|grain>.png                  (8 items, 16x16 transparent)
  models/block/<crop>_stage_0..7.json             (4 crops x 8 ages, cuboid elements)
  models/item/<id>.json                           (8 items, item/generated)
  blockstates/<crop>_crop.json                    (8 variants per crop)

All model faces use planar 1:1 UV projection (same rule as B1: 1 uv unit == 1 px).
Run:  python tools/dev/gen_xia_settlement_b2.py
"""
import json
import math
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/forgeborneodyssey"
MOD = "forgeborneodyssey"
S = 16
FACES = ("north", "east", "south", "west", "up", "down")


# ----------------------------------------------------------------------------
# PNG helpers
# ----------------------------------------------------------------------------
def write_png(path, px):
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = b"".join(b"\x00" + b"".join(bytes(c) for c in row) for row in px)

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", S, S, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    path.write_bytes(png)


def _scale(c, f):
    return (max(0, min(255, int(round(c[0] * f)))),
            max(0, min(255, int(round(c[1] * f)))),
            max(0, min(255, int(round(c[2] * f)))),
            255)


def _mix(a, b, t):
    return (max(0, min(255, int(round(a[0] + (b[0] - a[0]) * t)))),
            max(0, min(255, int(round(a[1] + (b[1] - a[1]) * t)))),
            max(0, min(255, int(round(a[2] + (b[2] - a[2]) * t)))),
            255)


def planar_uv(face_name, fr, to):
    """Plane projection: 1 model unit = 1 texture px, each face samples only its own patch."""
    x1, y1, z1 = fr
    x2, y2, z2 = to
    if face_name == "north":
        return [16 - x2, 16 - y2, 16 - x1, 16 - y1]
    if face_name == "south":
        return [x1, 16 - y2, x2, 16 - y1]
    if face_name in ("west", "east"):
        return [z1, 16 - y2, z2, 16 - y1]
    return [x1, z1, x2, z2]  # up / down


# ----------------------------------------------------------------------------
# Textures
# ----------------------------------------------------------------------------
CROPS = {
    "millet": {
        "leaf": (96, 132, 56), "leaf_dark": (62, 92, 38), "leaf_light": (132, 162, 76),
        "ripe": (166, 158, 78), "ripe_dark": (120, 112, 52), "ripe_light": (196, 186, 104),
        "grain": (216, 178, 84), "grain_dark": (156, 118, 48), "grain_light": (244, 212, 124),
    },
    "broomcorn_millet": {
        "leaf": (92, 126, 60), "leaf_dark": (60, 88, 42), "leaf_light": (124, 156, 80),
        "ripe": (170, 152, 82), "ripe_dark": (124, 108, 54), "ripe_light": (198, 182, 108),
        "grain": (198, 156, 88), "grain_dark": (142, 102, 48), "grain_light": (232, 194, 120),
    },
    "rice": {
        "leaf": (86, 128, 62), "leaf_dark": (54, 92, 40), "leaf_light": (122, 160, 84),
        "ripe": (166, 156, 76), "ripe_dark": (118, 108, 52), "ripe_light": (198, 186, 100),
        "grain": (222, 186, 96), "grain_dark": (166, 126, 54), "grain_light": (250, 224, 144),
    },
    "soybean": {
        "leaf": (98, 142, 64), "leaf_dark": (62, 98, 42), "leaf_light": (134, 174, 82),
        "ripe": (176, 160, 80), "ripe_dark": (126, 112, 52), "ripe_light": (204, 188, 106),
        "grain": (166, 136, 78), "grain_dark": (112, 86, 44), "grain_light": (204, 174, 108),
    },
}


def tex_blade(col, seed, horizontal_vein=True):
    """Leaf/stem surface: organic noise with darker parallel veins. Opaque."""
    rng = random.Random(seed)
    base, dark, light = col
    px = []
    for y in range(S):
        row = []
        for x in range(S):
            n = rng.uniform(-1.0, 1.0)
            c = _scale(base, 1.0 + n * 0.10)
            if n < -0.55:
                c = _mix(c, dark, 0.30)
            if n > 0.65:
                c = _mix(c, light, 0.26)
            if horizontal_vein and (y % 4 == 1):
                c = _mix(c, dark, 0.22)
            if not horizontal_vein and (x % 4 == 1):
                c = _mix(c, dark, 0.18)
            row.append(c)
        px.append(row)
    return px


def tex_grain(base, dark, light, seed):
    """Ripening ear / pod surface: dense round seed bumps."""
    rng = random.Random(seed)
    px = []
    for y in range(S):
        row = []
        for x in range(S):
            bump = 1.0 if ((x * 3 + y * 5 + seed) % 4 == 0) else 0.0
            dip = 1.0 if ((x * 5 + y * 3 + seed) % 4 == 2) else 0.0
            c = _mix(base, light, 0.45 if bump else 0.0)
            c = _mix(c, dark, 0.35 if dip else 0.0)
            c = _scale(c, 1.0 + rng.uniform(-0.05, 0.05))
            row.append(c)
        px.append(row)
    return px


def make_block_textures():
    for name, c in CROPS.items():
        write_png(ASSETS / f"textures/block/{name}_leaf.png",
                  tex_blade((c["leaf"], c["leaf_dark"], c["leaf_light"]), 100 + len(name)))
        write_png(ASSETS / f"textures/block/{name}_ripe.png",
                  tex_blade((c["ripe"], c["ripe_dark"], c["ripe_light"]), 200 + len(name)))
        write_png(ASSETS / f"textures/block/{name}_grain.png",
                  tex_grain(c["grain"], c["grain_dark"], c["grain_light"], 300 + len(name)))


# ----------------------------------------------------------------------------
# Item textures (16x16, transparent background)
# ----------------------------------------------------------------------------
def blank():
    return [[(0, 0, 0, 0) for _ in range(S)] for _ in range(S)]


def setpx(px, x, y, c):
    if 0 <= x < S and 0 <= y < S:
        px[int(y)][int(x)] = c


def ellipse(px, cx, cy, rx, ry, fill, outline=None, hi=None, angle=0.0):
    a = math.radians(angle)
    ca, sa = math.cos(a), math.sin(a)
    for y in range(S):
        for x in range(S):
            dx, dy = x - cx, y - cy
            u = dx * ca + dy * sa
            v = -dx * sa + dy * ca
            d = (u / rx) ** 2 + (v / ry) ** 2
            if d > 1.0:
                continue
            c = fill
            if outline is not None and d > 0.55:
                c = outline
            if hi is not None and d <= 0.35 and u <= 0 and v <= 0:
                c = hi
            px[y][x] = (c[0], c[1], c[2], 255)


def item_colors(crop, kind):
    c = CROPS[crop]
    if kind == "grain":
        return c["grain"], c["grain_dark"], c["grain_light"]
    return c["grain"], c["grain_dark"], c["grain_light"]


def tex_seed_item(crop, seed):
    px = blank()
    fill, outline, hi = item_colors(crop, "seed")
    if crop == "soybean":
        pts = [(5, 5, 2.9, 2.6, -20), (10.5, 6, 2.9, 2.6, 15), (7.5, 11, 2.9, 2.6, 5)]
        for cx, cy, rx, ry, ang in pts:
            ellipse(px, cx, cy, rx, ry, fill, outline, hi, ang)
        # hilum: dark short scar
        for dx, dy in ((0, 0), (0, 1), (1, 1)):
            setpx(px, 5 + dx, 5 + dy, (96, 78, 42, 255))
        return px
    if crop == "rice":
        pts = [(4, 5, 2.4, 1.15, -38), (10, 4, 2.4, 1.15, 28), (5, 11, 2.4, 1.15, 28), (11, 10.5, 2.4, 1.15, -28)]
        for cx, cy, rx, ry, ang in pts:
            ellipse(px, cx, cy, rx, ry, fill, outline, hi, ang)
        return px
    rng = random.Random(seed)
    base_pts = [(4, 5), (8.5, 4.5), (11.5, 7), (5.5, 9.5), (9.5, 10.5), (12, 12), (4, 12.5)]
    for cx, cy in base_pts:
        jx = rng.uniform(-0.5, 0.5)
        jy = rng.uniform(-0.5, 0.5)
        r = 1.55 if crop == "millet" else 1.4
        ellipse(px, cx + jx, cy + jy, r, r * 0.92, fill, outline, hi, 0)
    return px


def tex_grain_item(crop, seed):
    px = blank()
    fill, outline, hi = item_colors(crop, "grain")
    if crop == "soybean":
        pts = [(5, 5.5, 3.2, 2.9, -18), (10.5, 6.5, 3.2, 2.9, 12), (7.6, 11.2, 3.2, 2.9, 4)]
        for cx, cy, rx, ry, ang in pts:
            ellipse(px, cx, cy, rx, ry, fill, outline, hi, ang)
        setpx(px, 5, 5, (108, 86, 46, 255))
        setpx(px, 5, 6, (108, 86, 46, 255))
        setpx(px, 6, 5, (108, 86, 46, 255))
        return px
    if crop == "paddy":
        pts = [(4, 5, 2.7, 1.25, -32), (9.5, 4, 2.7, 1.25, 26), (5.5, 10.5, 2.7, 1.25, 22), (10.5, 11, 2.7, 1.25, -24)]
        for cx, cy, rx, ry, ang in pts:
            ellipse(px, cx, cy, rx, ry, fill, outline, hi, ang)
        # awns on two grains
        for x, y in ((12, 2), (13, 1), (1, 12), (0, 13)):
            setpx(px, x, y, (226, 196, 110, 255))
        return px
    rng = random.Random(seed)
    pts = [(4, 5), (8, 4.5), (11, 6), (5.5, 9), (9.5, 9.5), (12, 11.5), (5, 12), (9, 12.5)]
    for cx, cy in pts:
        jx = rng.uniform(-0.4, 0.4)
        jy = rng.uniform(-0.4, 0.4)
        r = 1.6 if crop == "millet" else 1.45
        ellipse(px, cx + jx, cy + jy, r, r * 0.9, fill, outline, hi, 0)
    return px


def write_item_assets():
    items = {
        "millet_seeds": ("millet", "seed"),
        "millet_grain": ("millet", "grain"),
        "broomcorn_millet_seeds": ("broomcorn_millet", "seed"),
        "broomcorn_millet_grain": ("broomcorn_millet", "grain"),
        "rice_seeds": ("rice", "seed"),
        "paddy": ("rice", "grain"),
        "soybean_seeds": ("soybean", "seed"),
        "soybean": ("soybean", "grain"),
    }
    for i, (item_id, (crop, kind)) in enumerate(items.items()):
        px = tex_seed_item(crop, 30 + i) if kind == "seed" else tex_grain_item(crop, 60 + i)
        write_png(ASSETS / f"textures/item/{item_id}.png", px)
        model = {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"{MOD}:item/{item_id}"},
        }
        dump(ASSETS / f"models/item/{item_id}.json", model)


# ----------------------------------------------------------------------------
# Block models
# ----------------------------------------------------------------------------
class Model:
    def __init__(self, leaf_tex, grain_tex):
        self.textures = {
            "particle": f"{MOD}:block/{leaf_tex}",
            "leaf": f"{MOD}:block/{leaf_tex}",
            "grain": f"{MOD}:block/{grain_tex}",
        }
        self.elements = []

    def box(self, x1, y1, z1, x2, y2, z2, tex="#leaf"):
        x1, x2 = sorted((max(0.0, min(16.0, float(x1))), max(0.0, min(16.0, float(x2)))))
        y1, y2 = sorted((max(0.0, min(16.0, float(y1))), max(0.0, min(16.0, float(y2)))))
        z1, z2 = sorted((max(0.0, min(16.0, float(z1))), max(0.0, min(16.0, float(z2)))))
        fr = [round(x1, 4), round(y1, 4), round(z1, 4)]
        to = [round(x2, 4), round(y2, 4), round(z2, 4)]
        if any(to[i] - fr[i] < 0.01 for i in range(3)):
            return
        faces = {}
        for f in FACES:
            faces[f] = {"texture": tex, "uv": [round(v, 4) for v in planar_uv(f, fr, to)]}
        self.elements.append({"from": fr, "to": to, "faces": faces})

    def json(self):
        return {
            "parent": "minecraft:block/block",
            "ambientocclusion": False,
            "textures": self.textures,
            "elements": self.elements,
        }


SECTIONS = {
    "MILLET": [2.0, 3.6, 5.2, 7.0, 9.0, 11.4, 13.6, 15.0],
    "BROOMCORN_MILLET": [2.2, 4.0, 5.8, 7.6, 9.4, 11.6, 13.8, 15.0],
    "RICE": [2.0, 3.8, 5.6, 7.2, 9.2, 11.0, 12.8, 14.0],
    "SOYBEAN": [2.2, 4.2, 6.2, 8.0, 9.6, 11.4, 12.8, 13.6],
}

DIRS4 = ("+x", "-x", "+z", "-z")


def blade(m, cx, cz, y, length, width, direction, tex="#leaf", thick=0.55, droop=0.0):
    """Flat horizontal leaf blade with optional drooping tip."""
    half = width / 2.0
    x1 = x2 = cx
    z1 = z2 = cz
    if direction == "+x":
        x1, x2 = cx, cx + length
    elif direction == "-x":
        x1, x2 = cx - length, cx
    elif direction == "+z":
        z1, z2 = cz, cz + length
    else:
        z1, z2 = cz - length, cz
    m.box(x1, y, z1 - half, x2, y + thick, z2 + half, tex)
    if droop > 0.0 and length > 1.5:
        tip_lo = y - droop
        tip_hi = y + thick
        if direction == "+x":
            m.box(x2 - min(1.2, length * 0.4), tip_lo, z1 - half, x2, tip_hi, z2 + half, tex)
        elif direction == "-x":
            m.box(x1, tip_lo, z1 - half, x1 + min(1.2, length * 0.4), tip_hi, z2 + half, tex)
        elif direction == "+z":
            m.box(x1 - half, tip_lo, z2 - min(1.2, length * 0.4), x2 + half, tip_hi, z2, tex)
        else:
            m.box(x1 - half, tip_lo, z1, x2 + half, tip_hi, z1 + min(1.2, length * 0.4), tex)


def stem(m, cx, cz, height, width, tex="#leaf"):
    half = width / 2.0
    m.box(cx - half, 0.0, cz - half, cx + half, height, cz + half, tex)


def seg_box(m, p1, p2, half, tex="#leaf"):
    """Box between two points expanded by half thickness (used for arching heads/pods)."""
    x1, y1, z1 = p1
    x2, y2, z2 = p2
    m.box(min(x1, x2) - half, min(y1, y2) - half, min(z1, z2) - half,
          max(x1, x2) + half, max(y1, y2) + half, max(z1, z2) + half, tex)


def droop_head(m, base, axis, sign, n, step_out, step_y, t0, t1, tex):
    """Ear drooping along one horizontal axis: rises then bends over and hangs down."""
    p = list(base)
    for k in range(n):
        q = [p[0], p[1] + step_y[k], p[2]]
        if axis == "x":
            q[0] += sign * step_out[k]
        else:
            q[2] += sign * step_out[k]
        t = t0 + (t1 - t0) * (k / max(1, n - 1))
        seg_box(m, p, q, t / 2.0, tex)
        p = q


MILLET_OUT = [0.45, 0.70, 0.85, 0.90, 0.80, 0.70, 0.55]
MILLET_Y = [0.95, 0.85, 0.50, 0.00, -0.55, -1.00, -1.30]


def build_millet(age):
    h = SECTIONS["MILLET"][age]
    ripe = age >= 6
    m = Model("millet_ripe" if ripe else "millet_leaf", "millet_grain")
    has_head = age >= 4
    main_top = h * 0.80 if has_head else h
    stem_off = [(0.0, 0.0, 1.0)]
    if age >= 1:
        stem_off.append((-1.8, 0.6, 0.78))
    if age >= 2:
        stem_off += [(-2.2, 0.9, 0.84), (1.8, -1.6, 0.76)]
    if age >= 5:
        stem_off += [(1.0, 2.3, 0.68), (-1.4, -2.1, 0.64)]
    leaf_len = [2.4, 3.0, 3.6, 4.2, 4.8, 5.4, 5.8, 6.0][age]
    leaf_w = 1.0 + 0.08 * age
    droop = 0.0 if age < 2 else 0.35 + 0.65 * min(1.0, (age - 2) / 4.0)
    n_leaves = 2 if age <= 1 else (3 if age <= 4 else 4)
    for si, (ox, oz, fh) in enumerate(stem_off):
        top = main_top * fh
        w = 0.9 if si == 0 else 0.8
        stem(m, 8.0 + ox, 8.0 + oz, top, w)
        for i in range(n_leaves):
            fy = (i + 0.65) / (n_leaves + 0.5)
            y = max(0.6, top * fy)
            d = DIRS4[(si * 2 + i) % 4]
            ln = leaf_len * (1.0 if si == 0 else 0.8)
            blade(m, 8.0 + ox, 8.0 + oz, y, ln, leaf_w, d, "#leaf", 0.55, droop)
    if has_head:
        # main drooping cylindrical ear; older stages get a second ear on the tallest tiller
        axis = "x"
        sign = 1
        if age == 4:
            n, t0, t1 = 2, 0.7, 0.6
        elif age == 5:
            n, t0, t1 = 3, 1.3, 1.1
        elif age == 6:
            n, t0, t1 = 6, 2.3, 1.7
        else:
            n, t0, t1 = 7, 2.8, 1.8
        head_tex = "#grain" if age >= 6 else "#leaf"
        droop_head(m, (8.0, main_top, 8.0), axis, sign, n, MILLET_OUT, MILLET_Y, t0, t1, head_tex)
        if age >= 6:
            droop_head(m, (8.0 - 2.2, main_top * 0.84, 8.0 + 0.9), "x", -1, n - 1,
                       MILLET_OUT, MILLET_Y, t0 * 0.8, t1 * 0.8, head_tex)
    return m


BROOM_DIRS = [(1, 0), (-1, 0), (0, 1), (0, -1), (0.72, 0.72), (-0.72, -0.72), (0.72, -0.72), (-0.72, 0.72)]
BROOM_Y = [0.75, -0.15, -0.75]


def build_broomcorn(age):
    h = SECTIONS["BROOMCORN_MILLET"][age]
    ripe = age >= 6
    m = Model("broomcorn_millet_ripe" if ripe else "broomcorn_millet_leaf", "broomcorn_millet_grain")
    has_head = age >= 5
    main_top = h * 0.80 if has_head else h
    stem_off = [(0.0, 0.0, 1.0)]
    if age >= 1:
        stem_off.append((-1.9, 0.7, 0.80))
    if age >= 2:
        stem_off.append((1.9, -1.5, 0.76))
    if age >= 4:
        stem_off += [(0.8, 2.2, 0.68), (-1.2, -2.2, 0.64)]
    leaf_len = [2.6, 3.2, 4.0, 4.6, 5.2, 5.6, 6.0, 6.2][age]
    leaf_w = 1.4 + 0.10 * age
    droop = 0.0 if age < 2 else 0.4 + 0.6 * min(1.0, (age - 2) / 4.0)
    n_leaves = 2 if age <= 1 else (3 if age <= 3 else 4)
    for si, (ox, oz, fh) in enumerate(stem_off):
        top = main_top * fh
        w = 0.95 if si == 0 else 0.82
        stem(m, 8.0 + ox, 8.0 + oz, top, w)
        for i in range(n_leaves):
            fy = (i + 0.65) / (n_leaves + 0.5)
            y = max(0.6, top * fy)
            d = DIRS4[(si * 2 + i + 1) % 4]
            ln = leaf_len * (1.0 if si == 0 else 0.8)
            blade(m, 8.0 + ox, 8.0 + oz, y, ln, leaf_w, d, "#leaf", 0.55, droop)
    if has_head:
        head_tex = "#grain" if age >= 6 else "#leaf"
        base = (8.0, main_top, 8.0)
        if age == 5:
            dirs, n, t0, t1, steps = BROOM_DIRS[:4], 2, 0.95, 0.8, (0.95, 0.85)
        elif age == 6:
            dirs, n, t0, t1, steps = BROOM_DIRS[:6], 3, 1.2, 0.95, (0.95, 0.9, 0.8)
        else:
            dirs, n, t0, t1, steps = BROOM_DIRS[:7], 3, 1.4, 1.05, (1.0, 0.95, 0.85)
        for bx, bz in dirs:
            p = list(base)
            for k in range(n):
                q = [p[0] + bx * steps[k], p[1] + BROOM_Y[k], p[2] + bz * steps[k]]
                t = t0 + (t1 - t0) * (k / max(1, n - 1))
                seg_box(m, p, q, t / 2.0, head_tex)
                p = q
        # upright central spike
        p = list(base)
        for k in range(2):
            q = [p[0], p[1] + 0.8, p[2]]
            seg_box(m, p, q, (t0 * 0.9) / 2.0, head_tex)
            p = q
    return m


RICE_OUT = [0.55, 0.80, 0.90, 0.85, 0.70, 0.55]
RICE_Y = [0.90, 0.85, 0.55, 0.05, -0.55, -1.05]
RICE_OFFSETS = [(0.0, 0.0), (-2.4, 1.2), (2.2, -1.4), (-1.4, -2.2), (2.4, 1.8)]
RICE_FACTORS = [1.0, 0.90, 0.84, 0.78, 0.70]


def build_rice(age):
    h = SECTIONS["RICE"][age]
    ripe = age >= 6
    m = Model("rice_ripe" if ripe else "rice_leaf", "rice_grain")
    n_tillers = [1, 2, 3, 3, 4, 4, 5, 5][age]
    has_head = age >= 4
    leaf_len = [2.6, 3.2, 3.8, 4.4, 5.0, 5.6, 6.0, 6.2][age]
    leaf_w = 0.8
    droop = 0.0 if age < 2 else 0.3 + 0.7 * min(1.0, (age - 2) / 4.0)
    n_leaves = 2 if age <= 1 else (3 if age <= 4 else 4)
    head_tex = "#grain" if age >= 6 else "#leaf"
    n_heads = [0, 0, 0, 0, 1, 2, 3, 4][age]
    for ti in range(n_tillers):
        ox, oz = RICE_OFFSETS[ti]
        fh = RICE_FACTORS[ti]
        top = h * 0.86 * fh if has_head else h * fh
        stem(m, 8.0 + ox, 8.0 + oz, top, 0.8)
        for i in range(n_leaves):
            fy = (i + 0.6) / (n_leaves + 0.5)
            y = max(0.6, top * fy)
            d = DIRS4[(ti + i * 2) % 4]
            blade(m, 8.0 + ox, 8.0 + oz, y, leaf_len * (1.0 if ti == 0 else 0.82), leaf_w, d,
                  "#leaf", 0.45, droop)
        if ti < n_heads:
            if age == 4:
                n, t0, t1 = 2, 0.85, 0.7
            elif age == 5:
                n, t0, t1 = 3, 1.15, 0.95
            elif age == 6:
                n, t0, t1 = 5, 1.5, 1.1
            else:
                n, t0, t1 = 6, 1.85, 1.25
            axis = "x" if ti % 2 == 0 else "z"
            sign = 1 if ti in (0, 3) else -1
            droop_head(m, (8.0 + ox, top, 8.0 + oz), axis, sign, n, RICE_OUT, RICE_Y,
                       t0 * (0.8 + 0.2 * fh), t1 * (0.8 + 0.2 * fh), head_tex)
    return m


def build_soybean(age):
    h = SECTIONS["SOYBEAN"][age]
    ripe = age >= 6
    m = Model("soybean_ripe" if ripe else "soybean_leaf", "soybean_grain")
    stem_h = h * 0.92
    stem(m, 8.0, 8.0, stem_h, 1.1)
    leaf_len = [1.8, 2.4, 2.8, 3.2, 3.6, 3.8, 4.0, 4.0][age]
    leaf_w = 1.2 + 0.05 * age
    leaf_t = 0.55

    def cluster(cx, cy, cz, size, phase):
        # trifoliate: three flat leaflets (+x, -x, alternating +z/-z)
        blade(m, cx, cz, cy, size, leaf_w, "+x", "#leaf", leaf_t, 0.25)
        blade(m, cx, cz, cy + 0.15, size * 0.9, leaf_w, "-x", "#leaf", leaf_t, 0.25)
        blade(m, cx, cz, cy + 0.3, size * 0.85, leaf_w, "+z" if phase % 2 == 0 else "-z",
              "#leaf", leaf_t, 0.25)

    # stem nodes
    if age == 0:
        cluster(8.0, 1.4, 8.0, 1.4, 0)
        blade(m, 8.0, 8.0, 0.9, 1.3, 1.2, "+z", "#leaf", leaf_t)
    elif age == 1:
        for i, fy in enumerate((0.45, 0.8)):
            cluster(8.0, stem_h * fy, 8.0, leaf_len, i)
    else:
        node_fracs = (0.42, 0.66, 0.88)
        for i, fy in enumerate(node_fracs):
            cluster(8.0, stem_h * fy, 8.0, leaf_len * (0.95 if i == 2 else 1.0), i)

    # side branches as stair-step segments
    def branch(bx, by, bz, dx, dz, steps, rise, width):
        p = (bx, by, bz)
        for k in range(steps):
            q = (p[0] + dx * 1.0, p[1] + rise, p[2] + dz * 1.0)
            seg_box(m, p, q, width / 2.0, "#leaf")
            p = q
        return p

    if age >= 2:
        bdirs = [(1, 0, 0.45), (-1, 0, 0.60)]
        if age >= 4:
            bdirs += [(0, 1, 0.52), (0, -1, 0.70)]
        steps = 2 if age < 6 else 3
        for bi, (dx, dz, fy) in enumerate(bdirs):
            tip = branch(8.0, stem_h * fy, 8.0, dx, dz, steps, 0.55, 0.8)
            cluster(tip[0], tip[1], tip[2], leaf_len * 0.75, bi + 1)

    # pods hanging from the stem nodes and branch tips (age >= 5)
    if age >= 5:
        pod_len = [1.6, 2.2, 2.6][min(2, age - 5)]
        pod_tex = "#grain" if age >= 6 else "#leaf"
        pod_nodes = [(8.0 + 1.15, stem_h * 0.50, 8.0), (8.0 - 1.15, stem_h * 0.72, 8.0),
                     (8.0 + 1.15, stem_h * 0.84, 8.0)]
        if age >= 6:
            pod_nodes += [(8.0, stem_h * 0.60, 8.0 + 1.15), (8.0, stem_h * 0.78, 8.0 - 1.15)]
        if age >= 7:
            pod_nodes += [(8.0 + 2.0, stem_h * 0.46, 8.0), (8.0 - 2.0, stem_h * 0.62, 8.0)]
        for i, (px, py, pz) in enumerate(pod_nodes):
            top = min(py, stem_h - 0.2)
            # main pod body + bulge
            m.box(px - 0.42, top - pod_len, pz - 0.33, px + 0.42, top, pz + 0.33, pod_tex)
            m.box(px - 0.58, top - pod_len * 0.8, pz - 0.48, px + 0.58, top - pod_len * 0.2, pz + 0.48, pod_tex)
    return m


BUILDERS = {
    "millet": build_millet,
    "broomcorn_millet": build_broomcorn,
    "rice": build_rice,
    "soybean": build_soybean,
}

BLOCK_IDS = {
    "millet": "millet_crop",
    "broomcorn_millet": "broomcorn_millet_crop",
    "rice": "rice_crop",
    "soybean": "soybean_crop",
}


def dump(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def make_models():
    # 2026-12-16: 作物模型已改为 Blockbench 交叉平面 + 透明贴图（tools/dev/gen_xia_crop_sprites.py + bb_build_crops.py）。
    # 旧的长方体模型生成器保留作参考，但不再覆盖现役模型。
    sample = ASSETS / "models/block/millet_stage_0.json"
    if sample.exists() and '"crop"' in sample.read_text(encoding="utf-8"):
        print("crop models are Blockbench-authoritative (bb_build_crops.py); skip box model generation")
        return
    for crop, builder in BUILDERS.items():
        for age in range(8):
            model = builder(age).json()
            dump(ASSETS / f"models/block/{crop}_stage_{age}.json", model)
            print(f"model {crop}_stage_{age} elements={len(model['elements'])}")
        variants = {f"age={age}": {"model": f"{MOD}:block/{crop}_stage_{age}"} for age in range(8)}
        block_id = BLOCK_IDS[crop]
        dump(ASSETS / f"blockstates/{block_id}.json", {"variants": variants})
        print(f"blockstate {block_id}")


def main():
    make_block_textures()
    print("textures block done (12)")
    write_item_assets()
    print("items done (8)")
    make_models()


if __name__ == "__main__":
    main()
