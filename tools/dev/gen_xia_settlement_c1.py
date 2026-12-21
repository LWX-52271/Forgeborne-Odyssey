"""Xia settlement C1 assets generator (post_base / formwork_earth_wall / pottery_drain_pipe /
wooden_double_door / wattle_daub_wall [half-thick connecting wall panel; the old plain wattle_daub
cube stays untouched for existing worlds and house templates] / thatch_eave).

Pure stdlib (zlib + struct) 16x16 RGBA PNGs plus block models, blockstates, item models
and block loot tables. Deterministic: fixed random seeds.

Model note: every element that is hidden or doubles another is authored with a 0.02 px
stagger so no two elements share a same-direction coplanar face (see
tools/dev/model_coplanar_check.py). Faces that sit inside another element are omitted.

Run:  python tools/dev/gen_xia_settlement_c1.py
"""
import json
import math
import os
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
# 输出根默认是仓库根；C1_OUT 环境变量可把产物先写到别的目录（例如沙箱里只能写 tools/dev 时）。
OUT = Path(os.environ.get("C1_OUT", str(ROOT)))
ASSETS = OUT / "src/main/resources/assets/forgeborneodyssey"
DATA = OUT / "src/main/resources/data/forgeborneodyssey"
MOD = "forgeborneodyssey"
S = 16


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


def shade(c, d):
    return (max(0, min(255, int(round(c[0] + d)))),
            max(0, min(255, int(round(c[1] + d)))),
            max(0, min(255, int(round(c[2] + d)))),
            255)


def _mix(a, b, t):
    return (int(round(a[0] + (b[0] - a[0]) * t)),
            int(round(a[1] + (b[1] - a[1]) * t)),
            int(round(a[2] + (b[2] - a[2]) * t)),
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
# Textures (16x16, opaque RGBA)
# ----------------------------------------------------------------------------
def tex_post_base():
    """Dressed sandstone plinth: speckled warm grey stone, soft mottling, short chisel
    strokes (dark groove + lit lip), ochre soil staining creeping up from the damp foot."""
    rng = random.Random(301)
    base = (150, 141, 122)
    px = [[shade(base, rng.uniform(-7, 7)) for _ in range(S)] for _ in range(S)]
    for cy, cx, r, d in ((2, 3, 2.4, 10), (5, 11, 2.2, -9), (10, 4, 2.6, 8), (12, 12, 2.0, -6), (7, 7, 3.0, 4)):
        for y in range(S):
            for x in range(S):
                dist = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
                if dist < r:
                    px[y][x] = shade(px[y][x], d * (1 - dist / r))
    # chisel strokes: short diagonals climbing to the right
    for (x0, y0, n) in ((2, 5, 3), (9, 3, 2), (12, 6, 3), (4, 10, 3), (10, 11, 2), (2, 13, 3), (11, 14, 2), (6, 7, 2)):
        for i in range(n):
            x, y = x0 + i, y0 - i
            if 0 <= x < S and 0 <= y < S:
                px[y][x] = shade(px[y][x], -24)
            if 0 <= x < S and 0 <= y + 1 < S:
                px[y + 1][x] = shade(px[y + 1][x], 11)
    # dark pits
    for (x, y) in ((5, 2), (8, 8), (13, 3), (1, 9), (7, 12)):
        px[y][x] = shade(px[y][x], -22)
    # speckle
    for _ in range(22):
        x, y = rng.randrange(S), rng.randrange(S)
        px[y][x] = shade(px[y][x], rng.choice((-13, -9, 9, 13)))
    # ochre soil staining at the foot
    for y in range(12, S):
        k = (y - 11) / 5.0
        for x in range(S):
            px[y][x] = _mix(px[y][x], (128, 108, 78), 0.28 * k)
    return px


def tex_post_base_top():
    """Top of the plinth: concentric square tooling rings around the pillar socket;
    the socket floor (uv 5..11) is damp packed earth."""
    rng = random.Random(302)
    base = (152, 143, 124)
    px = []
    for y in range(S):
        row = []
        for x in range(S):
            d = max(abs(x - 7.5), abs(y - 7.5))
            c = shade(base, (7 if int(d) % 2 == 0 else -5) + rng.uniform(-4, 4))
            if abs(x - 7.5) > 5.5 and abs(y - 7.5) > 5.5:
                c = shade(c, 10)
            # radial chisel ticks
            if (x + y) % 9 == 0:
                c = shade(c, -12)
            row.append(c)
        px.append(row)
    for y in range(5, 11):
        for x in range(5, 11):
            t = 1 - max(abs(x - 7.5), abs(y - 7.5)) / 3.5
            px[y][x] = _mix(px[y][x], (96, 80, 60), 0.35 + 0.25 * t)
    for (x, y) in ((3, 8), (12, 8), (8, 3), (8, 12), (2, 2), (13, 13), (2, 13), (13, 2)):
        px[y][x] = shade(px[y][x], -18)
    return px


def tex_formwork_earth_wall():
    """Side of a rammed-earth wall after the formwork came off: four horizontal lifts
    (compacted band + shadow under each edge), three vertical board seams, four tie-rod
    holes with rope marks leading inward, straw flecks and grit."""
    rng = random.Random(311)
    base = (168, 140, 96)
    px = [[shade(base, rng.uniform(-6, 6)) for _ in range(S)] for _ in range(S)]
    for y in range(S):
        tint = (9, 1, -5, -11)[y // 4]
        for x in range(S):
            px[y][x] = shade(px[y][x], tint)
        if y % 4 == 3:
            for x in range(S):
                px[y][x] = shade(px[y][x], 9)
        if y % 4 == 0 and y > 0:
            for x in range(S):
                px[y][x] = shade(px[y][x], -7)
    for sx in (2, 7, 12):
        for y in range(S):
            px[y][sx] = shade(px[y][sx], -24)
            px[y][sx + 1] = shade(px[y][sx + 1], 11)
    for (hx, hy) in ((1, 5), (13, 5), (1, 11), (13, 11)):
        for dx in (0, 1):
            for dy in (0, 1):
                px[hy + dy][hx + dx] = _mix(px[hy + dy][hx + dx], (62, 46, 30), 0.8)
        px[hy + 2][hx + 1] = shade(px[hy + 2][hx + 1], 12)
        dirx = 1 if hx < 8 else -1
        for i in range(1, 4):
            x = hx + (1 if hx < 8 else 0) + dirx * i
            y = hy + (0 if i < 2 else 1)
            if 0 <= x < S and 0 <= y < S:
                px[y][x] = shade(px[y][x], 14)
    for _ in range(14):
        x, y = rng.randrange(S), rng.randrange(S)
        px[y][x] = shade(px[y][x], rng.choice((-16, -12, 12, 16)))
    for (x, y) in ((4, 6), (10, 2), (9, 9), (5, 13), (14, 14), (6, 4)):
        px[y][x] = _mix(px[y][x], (208, 184, 122), 0.7)
    return px


def tex_formwork_earth_wall_top():
    """Top of the wall: board edges pressed along two sides, staggered rammer pits
    (dark dent + lit rim), grit and straw."""
    rng = random.Random(312)
    base = (172, 145, 100)
    px = [[shade(base, rng.uniform(-5, 5)) for _ in range(S)] for _ in range(S)]
    for y in (1, 14):
        for x in range(S):
            px[y][x] = shade(px[y][x], -18)
            nb = 2 if y == 1 else 13
            px[nb][x] = shade(px[nb][x], 10)
    for (cx, cy) in ((3.5, 5.5), (8.0, 4.5), (12.5, 6.0), (5.0, 10.0), (10.5, 10.5)):
        for y in range(S):
            for x in range(S):
                dist = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
                if dist < 1.9:
                    px[y][x] = shade(px[y][x], -16 * (1 - dist / 1.9) - 4)
                elif dist < 2.6 and x > cx and y > cy:
                    px[y][x] = shade(px[y][x], 9)
    for _ in range(12):
        x, y = rng.randrange(S), rng.randrange(S)
        px[y][x] = shade(px[y][x], rng.choice((-14, 12)))
    for (x, y) in ((6, 2), (9, 8), (13, 11), (2, 12), (11, 2)):
        px[y][x] = _mix(px[y][x], (206, 182, 122), 0.65)
    return px


def tex_pottery_drain_pipe():
    """Grey wheel-thrown earthenware pipe (灰陶绳纹水管): warm-grey clay with gentle throw
    rings along the barrel, fine horizontal cord-mark grooves (1 px deep, 3 px pitch, with
    small breaks so they read as pressed cord rather than stripes), soft firing clouds and
    a few grog specks. Replaced the old diagonal 4-px checker that looked like tweed."""
    rng = random.Random(321)
    base = (136, 128, 116)
    px = []
    for y in range(S):
        band = 2.6 * math.sin((y + 0.5) * math.pi / 8.0)
        row = []
        for x in range(S):
            c = shade(base, band + rng.uniform(-4.5, 4.5))
            phase = y % 3
            gap = ((x * 5 + y * 3) % 11 == 0)
            if phase == 0 and not gap:
                c = shade(c, -8)
            elif phase == 1:
                c = shade(c, 3)
            row.append(c)
        px.append(row)
    # soft firing clouds: one smoked patch, one slightly warmer reduced patch
    for (cx, cy, rad, col, amt) in ((4.5, 9.5, 4.2, (104, 98, 90), 0.16),
                                    (11.5, 4.0, 3.4, (158, 136, 108), 0.12)):
        for y in range(S):
            for x in range(S):
                dist = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
                if dist < rad:
                    px[y][x] = _mix(px[y][x], col, amt * (1 - dist / rad))
    # grog / sand specks
    for _ in range(11):
        x, y = rng.randrange(S), rng.randrange(S)
        px[y][x] = _mix(px[y][x], (176, 168, 152) if rng.random() < 0.45 else (92, 86, 78), 0.55)
    # one faint hairline firing crack running along the barrel
    for (x, y) in ((6, 2), (6, 3), (7, 4), (7, 5), (8, 6)):
        px[y][x] = shade(px[y][x], -16)
    return px


def tex_pottery_drain_pipe_bore():
    """Pipe mouth face: same grey clay with faint cord lines, a soft-edged dark bore, a
    chamfered lip catching light, and a thin shadow just outside the lip. The bell face
    samples this whole texture across its 9x9 px end."""
    rng = random.Random(322)
    base = (136, 128, 116)
    px = []
    for y in range(S):
        row = []
        for x in range(S):
            c = shade(base, rng.uniform(-4, 4))
            if y % 3 == 0:
                c = shade(c, -6)
            row.append(c)
        px.append(row)
    hole_r, lip_r = 3.1, 4.4
    for y in range(S):
        for x in range(S):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= hole_r:
                depth = max(0.0, d / hole_r)
                px[y][x] = _mix(px[y][x], (30, 26, 23), 0.9 + 0.1 * depth)
            elif d <= hole_r + 0.9:
                t = (d - hole_r) / 0.9
                px[y][x] = _mix(px[y][x], (48, 42, 37), (1.0 - t) * 0.9)
            elif d <= lip_r:
                t = (d - (hole_r + 0.9)) / (lip_r - hole_r - 0.9)
                px[y][x] = shade(px[y][x], 12 + 8 * (1.0 - t))
            elif d <= lip_r + 0.7:
                t = (d - lip_r) / 0.7
                px[y][x] = shade(px[y][x], -14.0 * (1.0 - t))
    return px


def _door_planks(rng, base, seam_xs):
    px = []
    for y in range(S):
        row = []
        for x in range(S):
            c = shade(base, rng.uniform(-4, 4))
            c = shade(c, (-6, 3, -2, 5)[x // 4])
            row.append(c)
        px.append(row)
    for sx in seam_xs:
        for y in range(S):
            px[y][sx] = shade(px[y][sx], -30)
            if sx - 1 >= 0:
                px[y][sx - 1] = shade(px[y][sx - 1], 8)
    for x0 in range(0, S, 4):
        for k in range(2):
            gx = x0 + 1 + k * 2
            for y in range(S):
                xx = gx + (1 if (y // 3) % 2 == 0 else 0)
                if 0 <= xx < S and xx not in seam_xs:
                    px[y][xx] = shade(px[y][xx], -9 if (y + k) % 5 else -18)
    return px


def tex_wooden_double_door_lower():
    """Lower leaf pair: vertical boards (two per leaf), dark shut seam down the middle,
    a bottom rail with two wooden pegs."""
    rng = random.Random(331)
    px = _door_planks(rng, (116, 86, 56), (3, 8, 12))
    for y in range(12, 15):
        for x in range(S):
            c = shade((124, 98, 64), rng.uniform(-4, 4) + (6 if y == 12 else (-8 if y == 14 else 0)))
            px[y][x] = c
    for y in (11, 15):
        for x in range(S):
            px[y][x] = shade(px[y][x], -20)
    for (x, y) in ((5, 13), (10, 13)):
        px[y][x] = (60, 42, 26, 255)
    return px


def tex_wooden_double_door_upper():
    """Upper leaf pair: same boards, a top rail, and two ring pulls (boss + pale plate +
    shadow ring) sitting by the meeting stiles."""
    rng = random.Random(332)
    px = _door_planks(rng, (116, 86, 56), (3, 8, 12))
    for y in range(1, 4):
        for x in range(S):
            px[y][x] = shade((124, 98, 64), rng.uniform(-4, 4) + (6 if y == 1 else (-8 if y == 3 else 0)))
    for y in (0, 4):
        for x in range(S):
            px[y][x] = shade(px[y][x], -18)
    for cx in (5.0, 11.0):
        for y in range(S):
            for x in range(S):
                dist = ((x - cx) ** 2 + (y - 9.0) ** 2) ** 0.5
                if dist <= 1.0:
                    px[y][x] = (56, 46, 34, 255)
                elif dist <= 1.9:
                    px[y][x] = _mix(px[y][x], (158, 132, 92), 0.8)
                elif dist <= 2.2:
                    px[y][x] = shade(px[y][x], -18)
    return px


def tex_wattle_daub():
    """Straw-tempered mud plaster (overwrites the old plain-cube texture): ochre clay,
    broad trowel sweeps, hairline cracks, pale straw flecks, damp splash line at the foot."""
    rng = random.Random(341)
    base = (182, 150, 98)
    px = [[shade(base, rng.uniform(-6, 6)) for _ in range(S)] for _ in range(S)]
    for (cx, cy, r, d) in ((4, 4, 4.0, 10), (11, 2, 3.0, -8), (8, 9, 4.5, 7), (13, 12, 3.0, -7), (2, 12, 3.2, 6)):
        for y in range(S):
            for x in range(S):
                dist = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
                if dist < r:
                    px[y][x] = shade(px[y][x], d * (1 - dist / r))
    for (x0, y0, dx, dy, n) in ((6, 5, 1, 1, 4), (6, 5, -1, 1, 3), (11, 9, 1, 0, 4), (11, 9, 0, 1, 3), (3, 11, 1, -1, 3)):
        x, y = x0, y0
        for _ in range(n):
            if 0 <= x < S and 0 <= y < S:
                px[y][x] = shade(px[y][x], -26)
                if x + 1 < S:
                    px[y][x + 1] = shade(px[y][x + 1], 6)
            x += dx
            y += dy
    for (x0, y0, dx, dy, n) in ((2, 3, 1, 0, 2), (12, 5, 0, 1, 2), (7, 12, 1, 1, 2), (4, 8, 1, 0, 2), (13, 14, -1, 0, 2), (9, 3, 1, 0, 2)):
        for i in range(n):
            x, y = x0 + dx * i, y0 + dy * i
            if 0 <= x < S and 0 <= y < S:
                px[y][x] = _mix(px[y][x], (226, 204, 138), 0.75)
    for x in range(S):
        px[15][x] = _mix(px[15][x], (120, 100, 66), 0.35)
    return px


def tex_wattle_daub_wood():
    """Old timber of the wattle frame: vertical grain, splits, sun-greyed top."""
    rng = random.Random(342)
    base = (118, 92, 62)
    col_grain = (-8, -4, 0, 5, 8, 4, -2, 2, 9, 4, -3, 1, 6, 3, -5, -9)
    px = [[shade(base, rng.uniform(-4, 4) + col_grain[x] * 0.6) for x in range(S)] for _ in range(S)]
    for (x, y0, y1) in ((3, 2, 9), (7, 5, 14), (11, 1, 7), (13, 9, 15)):
        for y in range(y0, y1):
            px[y][x] = shade(px[y][x], -20)
            if x + 1 < S:
                px[y][x + 1] = shade(px[y][x + 1], 10)
    for y in range(0, 4):
        for x in range(S):
            px[y][x] = _mix(px[y][x], (150, 132, 106), 0.35 * (1 - y / 4))
    return px


def tex_wattle_daub_wattle():
    """Bundle of dark split rods seen end-on: alternating lit / shadowed rods, bindings."""
    rng = random.Random(343)
    px = []
    for y in range(S):
        row = []
        for x in range(S):
            c = shade((88, 64, 38), (-12 if y % 2 == 1 else 6) + rng.uniform(-7, 7))
            if x % 4 == 0:
                c = shade(c, -14)
            row.append(c)
        px.append(row)
    return px


def tex_thatch_eave():
    """Hanging thatch fringe: vertical straw stalks with per-stalk tone shifts, dark gaps,
    darker where it is tucked under the roof mass, sun-bleached toward the hanging ends."""
    rng = random.Random(351)
    base = (186, 158, 86)
    px = []
    for y in range(S):
        row = []
        for x in range(S):
            col_tint = (((x * 7 + 3) % 5) - 2) * 5
            c = shade(base, col_tint + rng.uniform(-6, 6))
            c = shade(c, int(16 * (y / 15.0)) - 8)
            if (x * 5 + y) % 11 == 0:
                c = shade(c, -26)
            row.append(c)
        px.append(row)
    for x in range(S):
        px[2][x] = shade(px[2][x], -18)
        px[3][x] = shade(px[3][x], -10)
    return px


# ----------------------------------------------------------------------------
# Model helpers
# ----------------------------------------------------------------------------
def _m(tex):
    return f"{MOD}:block/{tex}"


def face(uv, tex, cull=None):
    d = {"uv": [round(float(v), 2) for v in uv], "texture": tex}
    if cull:
        d["cullface"] = cull
    return d


FACES = ("north", "south", "west", "east", "up", "down")

# Plain cube display transforms (same as vanilla block/block; see B1 notes).
DISPLAY = {
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375] * 3},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375] * 3},
    "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4] * 3},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [0.4] * 3},
    "ground": {"translation": [0, 3, 0], "scale": [0.25] * 3},
    "gui": {"rotation": [30, 225, 0], "scale": [0.625] * 3},
    "fixed": {"rotation": [0, 0, 0], "scale": [0.5] * 3},
}


def boxel(fr, to, tex="#0", skip=(), per_face=None, cull=None):
    """One element; per_face overrides texture per face name (None omits the face)."""
    if per_face is None:
        per_face = {}
    faces = {}
    for name in FACES:
        if name in skip:
            continue
        t = per_face.get(name, tex)
        if t is None:
            continue
        f = face(planar_uv(name, fr, to), t)
        if cull and name in cull:
            f["cullface"] = name
        faces[name] = f
    return {"from": [round(float(v), 4) for v in fr], "to": [round(float(v), 4) for v in to], "faces": faces}


# ----------------------------------------------------------------------------
# Block models
# ----------------------------------------------------------------------------
def model_post_base():
    side, top = _m("post_base"), _m("post_base_top")
    els = [
        boxel((1, 0, 1), (15, 3.5, 15), "#0"),
        boxel((3, 3.5, 3), (13, 12.5, 13), "#0"),
        boxel((2, 12.5, 2), (14, 16, 5), "#0", per_face={"up": "#1"}),
        boxel((2, 12.5, 11), (14, 16, 14), "#0", per_face={"up": "#1"}),
        boxel((2, 12.5, 5), (5, 16, 11), "#0", per_face={"up": "#1"}),
        boxel((11, 12.5, 5), (14, 16, 11), "#0", per_face={"up": "#1"}),
        boxel((5, 12.5, 5), (11, 13.5, 11), "#0", per_face={"up": "#1"}),
    ]
    return {"textures": {"particle": side, "0": side, "1": top}, "elements": els, "display": DISPLAY}


def model_formwork_earth_wall():
    fr, to = (0, 0, 0), (16, 16, 16)
    faces = {}
    for name in ("north", "south", "west", "east"):
        faces[name] = face(planar_uv(name, fr, to), "#0", cull=name)
    for name in ("up", "down"):
        faces[name] = face(planar_uv(name, fr, to), "#1", cull=name)
    side, top = _m("formwork_earth_wall"), _m("formwork_earth_wall_top")
    return {
        "textures": {"particle": side, "0": side, "1": top},
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": faces}],
        "display": DISPLAY,
    }


# --- pottery drain pipe ------------------------------------------------------
# Octagon-ish tube = 3 interpenetrating boxes, staggered by 0.02 px along the run so
# their end planes never coincide. End faces under a bell are omitted (the bell closes
# the mouth with the bore texture).

def _tube_z(z0, z1, skip=()):
    cross = (((4.5, 4.0), (11.5, 12.0)), ((4.0, 4.5), (12.0, 11.5)), ((4.25, 4.25), (11.75, 11.75)))
    els = []
    for i, ((x1, y1), (x2, y2)) in enumerate(cross):
        els.append(boxel((x1, y1, z0 + 0.02 * (i + 1)), (x2, y2, z1 - 0.02 * (i + 1)), "#0", skip=skip))
    return els


def _tube_x(x0, x1, skip=()):
    cross = (((4.5, 4.0), (11.5, 12.0)), ((4.0, 4.5), (12.0, 11.5)), ((4.25, 4.25), (11.75, 11.75)))
    els = []
    for i, ((z1, y1), (z2, y2)) in enumerate(cross):
        els.append(boxel((x0 + 0.02 * (i + 1), y1, z1), (x1 - 0.02 * (i + 1), y2, z2), "#0", skip=skip))
    return els


def _pipe_model(els):
    pipe, bore = _m("pottery_drain_pipe"), _m("pottery_drain_pipe_bore")
    return {"textures": {"particle": pipe, "0": pipe, "1": bore}, "elements": els, "display": DISPLAY}


def model_pottery_drain_pipe_straight():
    els = _tube_z(0.0, 16.0, skip=("north", "south"))
    els.append(boxel((3.5, 3.5, 0.0), (12.5, 12.5, 1.5), "#0", per_face={"north": "#1"}))
    els.append(boxel((3.5, 3.5, 14.5), (12.5, 12.5, 16.0), "#0", per_face={"south": "#1"}))
    return _pipe_model(els)


def model_pottery_drain_pipe_bend():
    # facing=north: vertical leg runs from the north edge through the corner (ends at
    # z=12); the east stub starts at the leg's east face (x=12) and runs to the east edge.
    els = _tube_z(0.0, 12.0, skip=("north",))
    els += _tube_x(12.0, 16.0, skip=("west", "east"))
    els.append(boxel((3.5, 3.5, 0.0), (12.5, 12.5, 1.5), "#0", per_face={"north": "#1"}))
    els.append(boxel((14.5, 3.5, 3.5), (16.0, 12.5, 12.5), "#0", per_face={"east": "#1"}))
    return _pipe_model(els)


def model_pottery_drain_pipe_tee():
    # facing=north: straight run east-west, one branch leaving for the north edge.
    els = _tube_x(0.0, 16.0, skip=("west", "east"))
    els += _tube_z(0.0, 4.0, skip=("north", "south"))
    els.append(boxel((0.0, 3.5, 3.5), (1.5, 12.5, 12.5), "#0", per_face={"west": "#1"}))
    els.append(boxel((14.5, 3.5, 3.5), (16.0, 12.5, 12.5), "#0", per_face={"east": "#1"}))
    els.append(boxel((3.5, 3.5, 0.0), (12.5, 12.5, 1.5), "#0", per_face={"north": "#1"}))
    return _pipe_model(els)


# --- wooden double door --------------------------------------------------------

def model_door(tex_name, opened):
    t = _m(tex_name)
    if not opened:
        els = [boxel((0, 0, 6), (8, 16, 10), "#0"), boxel((8, 0, 6), (16, 16, 10), "#0")]
    else:
        # left leaf hinged at the west jamb, right leaf at the east jamb; both swing
        # to the SAME side (north half z 0..8, the facing side for the base model),
        # staying inside this block's own cell (no overhang)
        els = [boxel((0, 0, 0), (3, 16, 8), "#0"), boxel((13, 0, 0), (16, 16, 8), "#0")]
    return {"textures": {"particle": t, "0": t}, "elements": els, "display": DISPLAY}


# --- wattle and daub ------------------------------------------------------------

def _wattle_arm(north):
    """North arm (or its south mirror): 6 px daub board, timber cap on top running to the
    outer face, two exposed bundles of wattle rods at the outer end."""
    def b(fr, to, tex):
        if north:
            return boxel(fr, to, tex)
        mfr = (fr[0], fr[1], round(16 - to[2], 4))
        mto = (to[0], to[1], round(16 - fr[2], 4))
        return boxel(mfr, mto, tex)

    return [
        b((4, 0, 0.5), (12, 13.5, 6.5), "#0"),
        b((4, 13.5, 0), (12, 16, 6.5), "#1"),
        b((5, 5.5, 0), (11, 7, 1.2), "#2"),
        b((5, 9, 0), (11, 10.5, 1.2), "#2"),
    ]


def _wattle_textures(particle):
    return {
        "particle": particle,
        "0": _m("wattle_daub_wall"),
        "1": _m("wattle_daub_wall_wood"),
        "2": _m("wattle_daub_wall_wattle"),
    }


def model_wattle_daub_wall_post():
    return {
        "textures": _wattle_textures(_m("wattle_daub_wall_wood")),
        "elements": [boxel((6.5, 0, 6.5), (9.5, 16, 9.5), "#1")],
        "display": DISPLAY,
    }


def model_wattle_daub_wall_side():
    return {"textures": _wattle_textures(_m("wattle_daub_wall")), "elements": _wattle_arm(True), "display": DISPLAY}


def model_wattle_daub_wall_inventory():
    els = [boxel((6.5, 0, 6.5), (9.5, 16, 9.5), "#1")] + _wattle_arm(True) + _wattle_arm(False)
    return {"textures": _wattle_textures(_m("wattle_daub_wall")), "elements": els, "display": DISPLAY}


# --- thatch eave ----------------------------------------------------------------

def model_thatch_eave():
    t = _m("thatch_eave")
    segs = [
        ((0, 9.0, 0.0), (3, 16, 4.5)),
        ((3, 7.5, 0.2), (5, 16, 4.5)),
        ((5, 8.5, 0.0), (9, 16, 4.2)),
        ((9, 10.0, 0.3), (13, 16, 4.5)),
        ((13, 8.0, 0.0), (16, 16, 4.0)),
    ]
    els = [boxel(fr, to, "#0") for fr, to in segs]
    return {"textures": {"particle": t, "0": t}, "elements": els, "display": DISPLAY}


# ----------------------------------------------------------------------------
# Blockstates / item models / loot tables
# ----------------------------------------------------------------------------
FACING_Y = (("north", 0), ("east", 90), ("south", 180), ("west", 270))


def blockstate_single(name):
    return {"variants": {"": {"model": f"{MOD}:block/{name}"}}}


def blockstate_pottery_drain_pipe():
    variants = {}
    for shape, model in (("straight", "pottery_drain_pipe_straight"),
                         ("bend", "pottery_drain_pipe_bend"),
                         ("tee", "pottery_drain_pipe_tee")):
        for facing, y in FACING_Y:
            variants[f"shape={shape},facing={facing}"] = {"model": f"{MOD}:block/{model}", "y": y}
    return {"variants": variants}


def blockstate_wooden_double_door():
    variants = {}
    for half in ("lower", "upper"):
        for open_ in ("false", "true"):
            model = f"{MOD}:block/wooden_double_door_{half}_{'open' if open_ == 'true' else 'closed'}"
            for facing, y in FACING_Y:
                variants[f"facing={facing},half={half},open={open_}"] = {"model": model, "y": y}
    return {"variants": variants}


def blockstate_wattle_daub_wall():
    return {"multipart": [
        {"apply": {"model": f"{MOD}:block/wattle_daub_wall_post"}},
        {"when": {"north": "true"}, "apply": {"model": f"{MOD}:block/wattle_daub_wall_side", "y": 0}},
        {"when": {"east": "true"}, "apply": {"model": f"{MOD}:block/wattle_daub_wall_side", "y": 90}},
        {"when": {"south": "true"}, "apply": {"model": f"{MOD}:block/wattle_daub_wall_side", "y": 180}},
        {"when": {"west": "true"}, "apply": {"model": f"{MOD}:block/wattle_daub_wall_side", "y": 270}},
    ]}


def blockstate_thatch_eave():
    model = f"{MOD}:block/thatch_eave"
    return {"variants": {f"facing={facing}": {"model": model, "y": y} for facing, y in FACING_Y}}


def loot_table(name):
    return {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1,
            "bonus_rolls": 0,
            "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}],
        }],
    }


def dump(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(obj, fh, indent=2, ensure_ascii=False)
        fh.write("\n")


# ----------------------------------------------------------------------------
# Main
# ----------------------------------------------------------------------------
def main():
    tex_dir = ASSETS / "textures/block"
    for name, fn in (
        ("post_base", tex_post_base),
        ("post_base_top", tex_post_base_top),
        ("formwork_earth_wall", tex_formwork_earth_wall),
        ("formwork_earth_wall_top", tex_formwork_earth_wall_top),
        ("pottery_drain_pipe", tex_pottery_drain_pipe),
        ("pottery_drain_pipe_bore", tex_pottery_drain_pipe_bore),
        ("wooden_double_door_lower", tex_wooden_double_door_lower),
        ("wooden_double_door_upper", tex_wooden_double_door_upper),
        ("wattle_daub_wall", tex_wattle_daub),
        ("wattle_daub_wall_wood", tex_wattle_daub_wood),
        ("wattle_daub_wall_wattle", tex_wattle_daub_wattle),
        ("thatch_eave", tex_thatch_eave),
    ):
        write_png(tex_dir / f"{name}.png", fn())
        print("texture", name)

    block_dir = ASSETS / "models/block"
    for name, fn in (
        ("post_base", model_post_base),
        ("formwork_earth_wall", model_formwork_earth_wall),
        ("pottery_drain_pipe_straight", model_pottery_drain_pipe_straight),
        ("pottery_drain_pipe_bend", model_pottery_drain_pipe_bend),
        ("pottery_drain_pipe_tee", model_pottery_drain_pipe_tee),
        ("wooden_double_door_lower_closed", lambda: model_door("wooden_double_door_lower", False)),
        ("wooden_double_door_lower_open", lambda: model_door("wooden_double_door_lower", True)),
        ("wooden_double_door_upper_closed", lambda: model_door("wooden_double_door_upper", False)),
        ("wooden_double_door_upper_open", lambda: model_door("wooden_double_door_upper", True)),
        ("wattle_daub_wall_post", model_wattle_daub_wall_post),
        ("wattle_daub_wall_side", model_wattle_daub_wall_side),
        ("wattle_daub_wall_inventory", model_wattle_daub_wall_inventory),
        ("thatch_eave", model_thatch_eave),
    ):
        model = fn()
        model["gui_light"] = "side"
        dump(block_dir / f"{name}.json", model)
        print("model", name)

    bs_dir = ASSETS / "blockstates"
    for name, fn in (
        ("post_base", lambda: blockstate_single("post_base")),
        ("formwork_earth_wall", lambda: blockstate_single("formwork_earth_wall")),
        ("pottery_drain_pipe", blockstate_pottery_drain_pipe),
        ("wooden_double_door", blockstate_wooden_double_door),
        ("wattle_daub_wall", blockstate_wattle_daub_wall),
        ("thatch_eave", blockstate_thatch_eave),
    ):
        dump(bs_dir / f"{name}.json", fn())
        print("blockstate", name)

    item_dir = ASSETS / "models/item"
    for name, parent in (
        ("post_base", "post_base"),
        ("formwork_earth_wall", "formwork_earth_wall"),
        ("pottery_drain_pipe", "pottery_drain_pipe_straight"),
        ("wooden_double_door", "wooden_double_door_lower_closed"),
        ("wattle_daub_wall", "wattle_daub_wall_inventory"),
        ("thatch_eave", "thatch_eave"),
    ):
        dump(item_dir / f"{name}.json", {"parent": f"{MOD}:block/{parent}"})
        print("item", name)

    loot_dir = DATA / "loot_tables/blocks"
    for name in ("post_base", "formwork_earth_wall", "pottery_drain_pipe", "wattle_daub_wall", "thatch_eave"):
        dump(loot_dir / f"{name}.json", loot_table(name))
        print("loot", name)


if __name__ == "__main__":
    main()
