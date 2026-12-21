"""Xia settlement B1 assets generator (wooden_fence / pen_gate / wood_trough / field_ridge /
road_soil / rutted_road_soil).

Pure stdlib (zlib + struct) 16x16 RGBA PNGs plus block models, blockstates, item models
and block loot tables. Deterministic: fixed random seeds.

Run:  python tools/dev/gen_xia_settlement_b1.py
"""
import json
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/forgeborneodyssey"
DATA = ROOT / "src/main/resources/data/forgeborneodyssey"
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


def _scale(c, f):
    return (max(0, min(255, int(round(c[0] * f)))),
            max(0, min(255, int(round(c[1] * f)))),
            max(0, min(255, int(round(c[2] * f)))),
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
def tex_wood_fence():
    """Weathered upright post: vertical grain, sun-bleached top, damp dark foot, splits and one knot.
    The post side faces sample x 5.5..10.5 / y 0..14, so the detail lives in columns 5..10."""
    rng = random.Random(91)
    base = (122, 92, 58)
    col_grain = (-8, -5, -2, 3, 6, 9, 5, -1, 2, 7, 10, 4, -4, -1, 3, -3)
    row_tint = (26, 22, 16, 13, 10, 7, 4, 2, 0, -1, -3, -5, -8, -10, -13, -16)
    px = [[shade(base, row_tint[y] + col_grain[x] + rng.uniform(-3.5, 3.5)) for x in range(S)] for y in range(S)]
    # sun-bleached silver sheen along the lit edges
    for y in range(2, 10):
        px[y][5] = _mix(px[y][5], (178, 152, 116), 0.45)
    for y in range(3, 7):
        px[y][10] = _mix(px[y][10], (170, 142, 104), 0.35)
    # long vertical splits (dark line + lighter neighbour for depth)
    for x, y0, y1 in ((6, 4, 9), (9, 8, 14), (7, 11, 15), (10, 5, 8)):
        for y in range(y0, y1):
            px[y][x] = shade(px[y][x], -26)
            if x + 1 < S:
                px[y][x + 1] = shade(px[y][x + 1], 12)
    # knot: dark centre with a paler swirl ring
    for dx, dy in ((-1, -1), (0, -1), (1, -1), (-1, 0), (1, 2), (0, 2), (1, 2), (2, 0), (2, 1)):
        x, y = 8 + dx, 8 + dy
        if 0 <= x < S and 0 <= y < S:
            px[y][x] = shade(base, -2 + rng.uniform(-3, 3))
    for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
        px[8 + dy][8 + dx] = (62, 43, 26, 255) if (dx + dy) % 2 == 0 else (74, 52, 31, 255)
    # damp foot: cooler, darker, slightly mossy at the very bottom
    for y in range(12, S):
        k = (y - 11) / 5.0
        for x in range(S):
            px[y][x] = _mix(px[y][x], (84, 82, 58), 0.22 * k)
    for x in (6, 8, 11):
        px[15][x] = _mix(px[15][x], (92, 104, 62), 0.35)
    return px


def tex_wood_fence_rail():
    """Weather-beaten rail: horizontal grain, bleached top edge, dark shaded underside."""
    rng = random.Random(97)
    base = (131, 99, 62)
    row_tint = (18, 15, 10, 7, 5, 8, 4, 2, 0, 3, -1, -6, -16, -10, -3, 4)
    px = [[shade(base, row_tint[y] + rng.uniform(-3, 3)) for x in range(S)] for y in range(S)]
    streaks = (
        (5, 0, 5, -12), (5, 11, 16, -9),
        (8, 1, 6, 11), (8, 12, 16, 9),
        (9, 0, 4, -11), (9, 10, 15, -8),
        (10, 3, 8, 10), (10, 13, 16, 8),
        (6, 9, 14, 7), (7, 0, 3, -7), (11, 5, 12, 6),
    )
    for y, x0, x1, d in streaks:
        for x in range(x0, min(S, x1)):
            px[y][x] = shade(px[y][x], d)
    for x, y in ((2, 6), (13, 9), (4, 10)):
        px[y][x] = shade(px[y][x], -24)
        if x + 1 < S:
            px[y][x + 1] = shade(px[y][x + 1], -14)
    return px


def tex_pen_gate():
    """Gate leaf: four vertical boards with bleached ends, two nailed horizontal rails.
    The face uses texture rows 2..15 (16 wide x 14 high), so the art is drawn there."""
    rng = random.Random(113)
    base = (118, 88, 54)
    boards = ((0, 3, 3), (4, 7, -4), (8, 11, 5), (12, 15, -2))  # x0, x1 inclusive, tone
    px = [[shade(base, rng.uniform(-3, 3)) for _ in range(S)] for _ in range(S)]
    for x0, x1, tone in boards:
        for y in range(S):
            if y <= 1:
                row = 24
            elif y <= 4:
                row = 15
            elif y <= 9:
                row = 4
            elif y <= 12:
                row = -2
            else:
                row = -11
            for x in range(x0, x1 + 1):
                d = tone + row
                if x == x0:
                    d += 6
                if x == x1:
                    d -= 5
                px[y][x] = shade(base, d + rng.uniform(-3.5, 3.5))
            if x1 + 1 < S:
                px[y][x1 + 1] = shade((54, 38, 23), rng.uniform(-4, 4))
    # vertical grain streaks inside the boards
    for x, y0, y1, d in ((1, 7, 13, -9), (5, 3, 8, 8), (6, 9, 14, -8), (9, 3, 7, -7),
                         (10, 8, 12, 7), (13, 3, 8, 7), (14, 9, 14, -8)):
        for y in range(y0, y1 + 1):
            px[y][x] = shade(px[y][x], d)
    # two horizontal rails across the boards, with cast shadow underneath and peg heads
    for ry in (4, 11):
        for x in range(S):
            px[ry][x] = shade((146, 114, 74), 6 + rng.uniform(-3, 3))
            px[ry + 1][x] = shade((112, 84, 52), rng.uniform(-4, 4))
            px[ry + 2][x] = _scale(px[ry + 2][x], 0.66)
        for nx in (1, 5, 9, 13):
            px[ry][nx] = (48, 33, 20, 255)
            px[ry + 1][nx] = (66, 47, 28, 255)
    return px


def tex_field_ridge():
    """Turned-up clods of field soil."""
    rng = random.Random(37)
    base = (118, 88, 56)
    px = [[shade(base, rng.uniform(-9, 9)) for _ in range(16)] for _ in range(16)]
    for _ in range(9):
        cx = rng.randint(0, 15)
        cy = rng.randint(0, 13)
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            x = (cx + dx) % 16
            y = cy + dy
            px[y][x] = shade((138, 106, 70), rng.uniform(-8, 8))
        sy = cy + 2
        if sy < 16:
            for dx in (0, 1):
                x = (cx + dx) % 16
                px[sy][x] = shade((92, 66, 42), rng.uniform(-6, 6))
    for _ in range(7):
        x = rng.randint(0, 15)
        y = rng.randint(0, 15)
        px[y][x] = shade((152, 130, 98), rng.uniform(-8, 8))
    return px


def _road_soil(rng, base, pebbles=12, patches=4):
    px = [[shade(base, rng.uniform(-8, 8)) for _ in range(16)] for _ in range(16)]
    for _ in range(patches):
        cx = rng.randint(0, 15)
        cy = rng.randint(0, 15)
        r = rng.choice((1.6, 2.0, 2.4))
        tone = rng.choice((-12, 10, -8))
        for y in range(16):
            for x in range(16):
                dx = min(abs(x - cx), 16 - abs(x - cx))
                dy = min(abs(y - cy), 16 - abs(y - cy))
                d = (dx * dx + dy * dy) ** 0.5
                if d <= r:
                    px[y][x] = shade(px[y][x], tone * (1.0 - d / (r + 0.5)))
    for _ in range(pebbles):
        x = rng.randint(0, 15)
        y = rng.randint(0, 15)
        c = rng.choice(((176, 154, 116), (128, 110, 84)))
        px[y][x] = shade(c, rng.uniform(-6, 6))
        if rng.random() < 0.35 and x + 1 < 16:
            px[y][x + 1] = shade(c, rng.uniform(-10, 4))
    for _ in range(2):
        cx = rng.randint(1, 13)
        cy = rng.randint(1, 13)
        x, y = cx, cy
        ln = rng.randint(3, 5)
        dx = rng.choice((1, -1))
        for _i in range(ln):
            if 0 <= x < 16 and 0 <= y < 16:
                px[y][x] = shade((116, 96, 68), rng.uniform(-4, 4))
            x += dx
            y += rng.choice((0, 1))
    return px


def tex_road_soil():
    """Compacted earthen road surface."""
    return _road_soil(random.Random(41), (156, 132, 96))


def tex_road_soil_rut():
    """Road surface carrying two worn wheel ruts along X. Texture row v maps to model z, so the
    dark rut floors are painted at rows 4..7 and 9..12 — exactly under the two recessed strips
    of the rutted_road_soil model; the shoulders (0..4, 7..9, 12..16) stay ordinary soil."""
    rng = random.Random(43)
    px = _road_soil(random.Random(41), (160, 136, 100), pebbles=10, patches=3)
    for z1, z2 in ((4, 7), (9, 12)):
        for z in range(z1, z2):
            depth = z - z1                       # 0 = inner edge in light, 2 = outer edge
            for x in range(16):
                d = -20 - 5 * depth + rng.uniform(-5, 5)
                base = (104, 80, 52)
                px[z][x] = shade(base, d + rng.uniform(-4, 4))
        # raised lips catch the light, the opposite lip sits in shadow
        for x in range(16):
            px[z1 - 1][x] = _mix(px[z1 - 1][x], (184, 160, 120), 0.35)
            px[z2][x] = _mix(px[z2][x], (96, 74, 48), 0.35)
    return px


def tex_wood_trough():
    """Outer face of the trough: horizontal board grain, bleached worn top edge, damp underside.
    The long outer walls sample texture rows 6..12 / columns 1..15; the legs sample rows 12..16."""
    rng = random.Random(131)
    base = (120, 90, 55)
    row_tint = (14, 12, 10, 8, 6, 4, 12, 7, 4, 1, -2, 2, -10, -5, -10, -14)
    px = [[shade(base, row_tint[y] + rng.uniform(-3, 3)) for _ in range(S)] for y in range(S)]
    streaks = (
        (7, 0, 6, 10), (7, 10, 16, 8),
        (8, 2, 7, -10), (8, 12, 15, -8),
        (9, 0, 5, -9), (9, 8, 13, 9),
        (10, 1, 6, 9), (10, 10, 16, -11),
        (11, 4, 12, -8), (6, 6, 12, 7),
    )
    for y, x0, x1, d in streaks:
        for x in range(x0, x1):
            px[y][x] = shade(px[y][x], d)
    # a split running along the board
    for x in range(3, 10):
        px[9][x] = shade(px[9][x], -22)
    # two wooden pegs holding the side boards
    for x in (3, 12):
        px[8][x] = (60, 42, 26, 255)
        px[9][x] = (78, 56, 34, 255)
    # damp, slightly mossy underside and legs
    for y in range(13, S):
        k = (y - 12) / 4.0
        for x in range(S):
            px[y][x] = _mix(px[y][x], (82, 86, 60), 0.2 * k)
    return px


def tex_wood_trough_inner():
    """Scooped-out interior: darker gouged wood with adze marks (used by the cavity faces)."""
    rng = random.Random(137)
    base = (84, 62, 39)
    row_tint = (10, 8, 8, 9, 12, 11, 6, 4, 1, -2, -5, -7, -10, -12, -14, -14)
    px = [[shade(base, row_tint[y] + rng.uniform(-3.5, 3.5)) for _ in range(S)] for y in range(S)]
    gouges = ((2, 6, 5), (8, 7, 6), (1, 9, 4), (7, 10, 5), (11, 6, 4), (4, 11, 4), (12, 9, 3))
    for x0, y, ln in gouges:
        for i in range(ln):
            x = x0 + i
            if x >= S:
                break
            dy = abs(i - (ln - 1) / 2.0)
            yy = y + int(round(dy * 0.35))
            px[yy][x] = shade(px[yy][x], -16)
            if yy - 1 >= 0:
                px[yy - 1][x] = shade(px[yy - 1][x], 14)
    for y, x0, x1, d in ((5, 0, 8, 8), (8, 5, 15, -7), (12, 0, 16, -6)):
        for x in range(x0, x1):
            px[y][x] = shade(px[y][x], d)
    return px


def tex_wood_trough_rim():
    """Pale fresh-cut rim of the trough walls: end-grain arcs (used by the rim top faces)."""
    rng = random.Random(139)
    base = (166, 134, 92)
    px = []
    for y in range(S):
        line = []
        for x in range(S):
            r = ((x - 7.5) ** 2 + (y - 16.0) ** 2) ** 0.5
            ring = 7.0 if int(r) % 3 == 0 else (2.5 if int(r) % 3 == 1 else -2.0)
            line.append(shade(base, ring + rng.uniform(-3.5, 3.5)))
        px.append(line)
    return px


# ----------------------------------------------------------------------------
# Model helpers
# ----------------------------------------------------------------------------
def _m(tex):
    return f"{MOD}:block/{tex}"


def face(uv, tex, cull=None):
    d = {"uv": list(uv), "texture": tex}
    if cull:
        d["cullface"] = cull
    return d


# 与原版 block/block 完全一致的物品展示设置（用户 2026-12-16 指出此前 1.15 倍偏大）。
DISPLAY = {
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375] * 3},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375] * 3},
    "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4] * 3},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [0.4] * 3},
    "ground": {"translation": [0, 3, 0], "scale": [0.25] * 3},
    "gui": {"rotation": [30, 225, 0], "scale": [0.625] * 3},
    "fixed": {"rotation": [0, 0, 0], "scale": [0.5] * 3},
}

# 原版 fence_inventory 在 block/block 基础上只改 gui/fixed 的旋转（数值不变）。
FENCE_DISPLAY = {
    **{k: dict(v) for k, v in DISPLAY.items()},
    "gui": {"rotation": [30, 135, 0], "scale": [0.625] * 3},
    "fixed": {"rotation": [0, 90, 0], "scale": [0.5] * 3},
}


def model_wooden_fence_post():
    t = _m("wooden_fence")
    fr, to = (5.5, 0, 5.5), (10.5, 14, 10.5)
    faces = {name: face(planar_uv(name, fr, to), "#0") for name in
             ("north", "south", "west", "east", "up", "down")}
    faces["down"]["cullface"] = "down"
    return {
        "textures": {"particle": t, "0": t},
        "elements": [{"from": list(fr), "to": list(to), "faces": faces}],
        "display": DISPLAY,
    }


def _fence_arm(box, north_cull=None, south_cull=None):
    """Rail arm: end caps + up/down take the vertical-grain post texture (grain runs along the
    arm's length on top), the two long sides take the horizontal-grain rail texture."""
    fr, to = box[:3], box[3:]
    faces = {name: face(planar_uv(name, fr, to), "#0") for name in ("north", "south", "up", "down")}
    for name in ("west", "east"):
        faces[name] = face(planar_uv(name, fr, to), "#1")
    if north_cull:
        faces["north"]["cullface"] = north_cull
    if south_cull:
        faces["south"]["cullface"] = south_cull
    return {"from": list(fr), "to": list(to), "faces": faces}


def model_wooden_fence_side():
    """North arm: box from post centre to the north edge (z=0)."""
    t = _m("wooden_fence")
    rail = _m("wooden_fence_rail")
    arm = _fence_arm((6.5, 4.4, 0, 9.5, 11.6, 5.6), north_cull="north")
    return {"textures": {"particle": t, "0": t, "1": rail}, "elements": [arm], "display": DISPLAY}


def model_wooden_fence_inventory():
    t = _m("wooden_fence")
    rail = _m("wooden_fence_rail")
    post = model_wooden_fence_post()["elements"][0]
    post["faces"]["down"].pop("cullface", None)
    north_arm = _fence_arm((6.5, 4.4, 0, 9.5, 11.6, 5.6))
    south_arm = _fence_arm((6.5, 4.4, 10.4, 9.5, 11.6, 16.0))
    return {"textures": {"particle": t, "0": t, "1": rail},
            "elements": [post, north_arm, south_arm], "display": FENCE_DISPLAY}


def _pen_gate_post(fr, to):
    """Hinge post: 2x3 px section, 14 px tall, wood grain sampled from the middle of
    wooden_fence (the bleached split/knot columns) so the post reads as a weathered stake."""
    x1, y1, z1 = fr
    x2, y2, z2 = to
    w, d = x2 - x1, z2 - z1
    h = y2 - y1
    u0, u1 = 8.0 - w / 2.0, 8.0 + w / 2.0       # grain window centred on the texture's column 8
    faces = {
        "north": face([u0, 16 - h, u1, 16], "#post"),
        "south": face([u0, 16 - h, u1, 16], "#post"),
        "west": face([8.0 - d / 2.0, 16 - h, 8.0 + d / 2.0, 16], "#post"),
        "east": face([8.0 - d / 2.0, 16 - h, 8.0 + d / 2.0, 16], "#post"),
        "up": face([u0, 8.0 - d / 2.0, u1, 8.0 + d / 2.0], "#post"),
        "down": face([u0, 8.0 - d / 2.0, u1, 8.0 + d / 2.0], "#post"),
    }
    return {"from": list(fr), "to": list(to), "faces": faces}


def _pen_gate_leaf(fr, to):
    """Door leaf: a 2 px thick board panel, every face plane-projected on the pen_gate texture."""
    faces = {name: face(planar_uv(name, fr, to), "#0") for name in
             ("north", "south", "west", "east", "up", "down")}
    return {"from": list(fr), "to": list(to), "faces": faces}


def _pen_gate_static():
    """The two hinge posts standing on the fence line (z 6.5..9.5), shared by both states."""
    return [_pen_gate_post((0, 0, 6.5), (2, 14, 9.5)),
            _pen_gate_post((14, 0, 6.5), (16, 14, 9.5))]


def _pen_gate_common():
    return {"particle": _m("pen_gate"), "0": _m("pen_gate"), "post": _m("wooden_fence")}


def model_pen_gate():
    """Closed (facing=north): two leaves hung between the hinge posts, meeting at x=8.
    Leaves are 2 px thick (z 7..9, centred on the fence line) and run y 1..13."""
    elements = _pen_gate_static() + [
        _pen_gate_leaf((2, 1, 7), (8, 13, 9)),    # west leaf
        _pen_gate_leaf((8, 1, 7), (14, 13, 9)),   # east leaf
    ]
    return {"textures": _pen_gate_common(), "elements": elements, "display": DISPLAY}


def model_pen_gate_open():
    """Open (facing=north): each leaf is a rigid 90 degree swing about its own side hinge.
    West leaf rotates about the vertical axis (x=0.75, z=8.25): closed (2..8, 7..9) becomes
    (0..2, 9.5..15.5); the east leaf mirrors it about x=8 -> (14..16, 9.5..15.5).
    Both swing toward +Z (south), i.e. toward the side the player faces from when placing a
    north-facing gate, exactly like a vanilla fence gate. The passage x 2..14 stays clear."""
    elements = _pen_gate_static() + [
        _pen_gate_leaf((0, 1, 9.5), (2, 13, 15.5)),    # west leaf, swung open
        _pen_gate_leaf((14, 1, 9.5), (16, 13, 15.5)),  # east leaf, swung open
    ]
    return {"textures": _pen_gate_common(), "elements": elements, "display": DISPLAY}


def _el(fr, to, tex="#0", skip=(), cull=None):
    """Box with plane-projected UVs (1 unit = 1 px) on every face; skip faces not drawn."""
    faces = {}
    for name in ("north", "south", "west", "east", "up", "down"):
        if name in skip:
            continue
        faces[name] = face(planar_uv(name, fr, to), tex,
                           (cull or {}).get(name) if isinstance(cull, dict) else (name if cull == name else None))
    return {"from": list(fr), "to": list(to), "faces": faces}


def model_field_ridge_straight():
    """Straight ridge running along Z, centred on X=4.5..11.5, height 7."""
    t = _m("field_ridge")
    el = _el((4.5, 0, 0), (11.5, 7, 16), cull={"north": "north", "south": "south", "down": "down"})
    return {"textures": {"particle": t, "0": t}, "elements": [el], "display": DISPLAY}


def model_field_ridge_corner():
    """L corner for facing=north: north arm + centre + east arm, height 7."""
    t = _m("field_ridge")
    north_arm = _el((4.5, 0, 0), (11.5, 7, 4.5), skip=("south",),
                    cull={"north": "north", "down": "down"})
    centre = _el((4.5, 0, 4.5), (11.5, 7, 11.5), skip=("north", "east"),
                 cull={"down": "down"})
    east_arm = _el((11.5, 0, 4.5), (16, 7, 11.5), skip=("west",),
                   cull={"east": "east", "down": "down"})
    return {"textures": {"particle": t, "0": t},
            "elements": [north_arm, centre, east_arm], "display": DISPLAY}


def model_road_soil():
    t = _m("road_soil")
    el = _el((0, 0, 0), (16, 15, 16),
             cull={"down": "down", "north": "north", "south": "south",
                   "west": "west", "east": "east"})
    return {"textures": {"particle": t, "0": t}, "elements": [el], "display": DISPLAY}


def model_rutted_road_soil():
    """Ruts run along X. The top surface is cut into five strips along Z:
    shoulder y=15, groove floor y=14 at z=4..7, ridge y=15 at z=7..9, groove floor y=14 at
    z=9..12. Top faces sample their own texture rows (v==z), so the two dark rut bands
    painted at rows 4..7 / 9..12 of road_soil_rut land exactly under the grooves."""
    t = _m("road_soil_rut")
    strips = [(0, 4, 15), (4, 7, 14), (7, 9, 15), (9, 12, 14), (12, 16, 15)]
    elements = []
    for z1, z2, top in strips:
        cull = {"down": "down"}
        if z1 == 0:
            cull["north"] = "north"
        if z2 == 16:
            cull["south"] = "south"
        elements.append(_el((0, 0, z1), (16, top, z2), cull=cull))
    return {"textures": {"particle": t, "0": t}, "elements": elements, "display": DISPLAY}


def model_wood_trough():
    """Hollowed trough along X: board walls on two short legs.
    Every face is plane-projected (1 unit = 1 px) and picks its own texture:
    outer boards "#outer", scooped interior "#inner", pale cut rim "#rim"."""
    t_outer = _m("wood_trough")
    t_inner = _m("wood_trough_inner")
    t_rim = _m("wood_trough_rim")

    def el(fr, to, overrides=None):
        faces = {name: face(planar_uv(name, fr, to), "#outer") for name in
                 ("north", "south", "west", "east", "up", "down")}
        for k, v in (overrides or {}).items():
            if v is None:
                faces.pop(k, None)
            else:
                faces[k] = v
        return {"from": list(fr), "to": list(to), "faces": faces}

    def retex(face_name, fr, to, tex):
        return face(planar_uv(face_name, fr, to), tex)

    # Stacked, never overlapping: legs 0..4, bottom board 4..6.5, walls 6.5..10.
    B = ((1, 4, 4), (15, 6.5, 12))        # bottom board
    N = ((1, 6.5, 4), (15, 10, 5.5))      # north wall
    S_ = ((1, 6.5, 10.5), (15, 10, 12))   # south wall
    W = ((1, 6.5, 5.5), (2.5, 10, 10.5))  # west end wall
    E = ((13.5, 6.5, 5.5), (15, 10, 10.5))  # east end wall
    elements = [
        # legs: up faces sit against the board underside -> omitted
        el((2, 0, 5), (4, 4, 11), overrides={"up": None}),
        el((12, 0, 5), (14, 4, 11), overrides={"up": None}),
        # bottom board: top is the scooped interior floor, sides/underside are outer wood
        el(*B, overrides={"up": retex("up", *B, "#inner")}),
        # walls: down faces rest on the board top -> omitted; the face turned into the trough
        # is interior wood, the top strip is the pale cut rim
        el(*N, overrides={"south": retex("south", *N, "#inner"),
                          "up": retex("up", *N, "#rim"), "down": None}),
        el(*S_, overrides={"north": retex("north", *S_, "#inner"),
                           "up": retex("up", *S_, "#rim"), "down": None}),
        el(*W, overrides={"east": retex("east", *W, "#inner"),
                          "north": None, "south": None,
                          "up": retex("up", *W, "#rim"), "down": None}),
        el(*E, overrides={"west": retex("west", *E, "#inner"),
                          "north": None, "south": None,
                          "up": retex("up", *E, "#rim"), "down": None}),
    ]
    return {"textures": {"particle": t_outer, "outer": t_outer, "inner": t_inner, "rim": t_rim},
            "elements": elements, "display": DISPLAY}


# ----------------------------------------------------------------------------
# Blockstates / item models / loot tables
# ----------------------------------------------------------------------------
def blockstate_wooden_fence():
    m = f"{MOD}:block/wooden_fence_"
    return {"multipart": [
        {"apply": {"model": f"{MOD}:block/wooden_fence_post"}},
        {"when": {"north": "true"}, "apply": {"model": f"{MOD}:block/wooden_fence_side", "y": 0}},
        {"when": {"east": "true"}, "apply": {"model": f"{MOD}:block/wooden_fence_side", "y": 90}},
        {"when": {"south": "true"}, "apply": {"model": f"{MOD}:block/wooden_fence_side", "y": 180}},
        {"when": {"west": "true"}, "apply": {"model": f"{MOD}:block/wooden_fence_side", "y": 270}},
    ]}


FACING_Y = (("north", 0), ("east", 90), ("south", 180), ("west", 270))


def blockstate_pen_gate():
    closed = f"{MOD}:block/pen_gate"
    opened = f"{MOD}:block/pen_gate_open"
    variants = {}
    for facing, y in FACING_Y:
        # open reuses the SAME y rotation as closed: the swing lives in the open model itself
        # (hinged leaves), not in spinning the whole block 90 degrees about its centre.
        variants[f"facing={facing},open=false"] = {"model": closed, "y": y}
        variants[f"facing={facing},open=true"] = {"model": opened, "y": y}
    return {"variants": variants}


def blockstate_field_ridge():
    variants = {}
    for shape in ("straight", "corner"):
        model = f"{MOD}:block/field_ridge_{shape}"
        for facing, y in FACING_Y:
            variants[f"shape={shape},facing={facing}"] = {"model": model, "y": y}
    return {"variants": variants}


def blockstate_road_soil():
    return {"variants": {"": {"model": f"{MOD}:block/road_soil"}}}


def blockstate_rutted_road_soil():
    model = f"{MOD}:block/rutted_road_soil"
    return {"variants": {"axis=x": {"model": model}, "axis=z": {"model": model, "y": 90}}}


def blockstate_wood_trough():
    model = f"{MOD}:block/wood_trough"
    # Model runs along X: facing=east -> y=0, south -> 90, west -> 180, north -> 270
    variants = {}
    for facing, y in (("east", 0), ("south", 90), ("west", 180), ("north", 270)):
        variants[f"facing={facing}"] = {"model": model, "y": y}
    return {"variants": variants}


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
        ("wooden_fence", tex_wood_fence),
        ("wooden_fence_rail", tex_wood_fence_rail),
        ("pen_gate", tex_pen_gate),
        ("field_ridge", tex_field_ridge),
        ("road_soil", tex_road_soil),
        ("road_soil_rut", tex_road_soil_rut),
        ("wood_trough", tex_wood_trough),
        ("wood_trough_inner", tex_wood_trough_inner),
        ("wood_trough_rim", tex_wood_trough_rim),
    ):
        write_png(tex_dir / f"{name}.png", fn())
        print("texture", name)

    block_dir = ASSETS / "models/block"
    for name, fn in (
        ("wooden_fence_post", model_wooden_fence_post),
        ("wooden_fence_side", model_wooden_fence_side),
        ("wooden_fence_inventory", model_wooden_fence_inventory),
        ("pen_gate", model_pen_gate),
        ("pen_gate_open", model_pen_gate_open),
        ("field_ridge_straight", model_field_ridge_straight),
        ("field_ridge_corner", model_field_ridge_corner),
        ("road_soil", model_road_soil),
        ("rutted_road_soil", model_rutted_road_soil),
        ("wood_trough", model_wood_trough),
    ):
        model = fn()
        model["gui_light"] = "side"
        dump(block_dir / f"{name}.json", model)
        print("model", name)

    bs_dir = ASSETS / "blockstates"
    for name, fn in (
        ("wooden_fence", blockstate_wooden_fence),
        ("pen_gate", blockstate_pen_gate),
        ("field_ridge", blockstate_field_ridge),
        ("road_soil", blockstate_road_soil),
        ("rutted_road_soil", blockstate_rutted_road_soil),
        ("wood_trough", blockstate_wood_trough),
    ):
        dump(bs_dir / f"{name}.json", fn())
        print("blockstate", name)

    item_dir = ASSETS / "models/item"
    for name, parent in (
        ("wooden_fence", "wooden_fence_inventory"),
        ("pen_gate", "pen_gate"),
        ("wood_trough", "wood_trough"),
        ("field_ridge", "field_ridge_straight"),
        ("road_soil", "road_soil"),
        ("rutted_road_soil", "rutted_road_soil"),
    ):
        dump(item_dir / f"{name}.json", {"parent": f"{MOD}:block/{parent}"})
        print("item", name)

    loot_dir = DATA / "loot_tables/blocks"
    for name in ("wooden_fence", "pen_gate", "wood_trough", "field_ridge", "road_soil", "rutted_road_soil"):
        dump(loot_dir / f"{name}.json", loot_table(name))
        print("loot", name)


if __name__ == "__main__":
    main()
