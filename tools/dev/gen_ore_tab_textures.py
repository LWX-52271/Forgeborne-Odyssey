"""重绘「矿石碎块颗粒」创造页里的 56 件物品贴图（原矿碎块 / 颗粒 / 岩石碎片）。

画风约束（对齐原版 item/generated）：
  - 16x16 RGBA，透明底；
  - 1px 描边 = 本色压暗、带矿物色相，不用纯黑；
  - 1px 内倒角：左上受光、右下背光；
  - 原矿碎块 = 不规则棱角块，矿物本体为底、右下角带一条脉石；
  - 颗粒 = 松散矿砂堆，颗粒 1–2px，色调比原矿更亮（精矿）；
  - 岩石碎片 = 扁平尖角石片，一条硬棱把受光面与断面分开。

用法：
    python gen_ore_tab_textures.py             # 渲染到 tools/dev/_tmp/new_ore
    python gen_ore_tab_textures.py --install   # 覆盖到 assets/.../textures/item
"""
import hashlib
import os
import shutil
import sys

import numpy as np
from PIL import Image, ImageDraw

W = 16
H = 16
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
TEX = os.path.join(ROOT, "src/main/resources/assets/forgeborneodyssey/textures/item")
OUT = os.path.join(HERE, "_tmp/new_ore")

# ---------------------------------------------------------------- palettes
# base / light / dark / accent(晶体高光) / host: rock=右下角带脉石
RAW = {}


def _raw(name, base, light, dark, accent, host="rock", extra=None):
    RAW[name] = dict(base=base, light=light, dark=dark, accent=accent, host=host, extra=extra or {})


_raw("raw_chalcopyrite", "#B8892B", "#E8BE52", "#5E3F0C", "#FCE49A")
_raw("raw_bornite", "#8E4A2A", "#C87A4E", "#43200F", "#3E6E9C", extra={"tarnish": "#6B3A78"})
_raw("raw_chalcocite", "#4C525C", "#848C98", "#262A30", "#B0B8C6", host=None)
_raw("raw_covellite", "#33408E", "#6870B8", "#171C4A", "#9A70D2", host=None)
_raw("raw_cubanite", "#8C5A2A", "#BE8446", "#42290F", "#E4B26A")
_raw("raw_tetrahedrite", "#3E4634", "#6A735A", "#1B2016", "#9AA482", host=None)
_raw("raw_tennantite", "#55555A", "#828288", "#2A2A2E", "#B4B4BC", host=None)
_raw("raw_galena", "#939AA6", "#C8D0DE", "#464B55", "#F2F8FF", host=None)
_raw("raw_sphalerite", "#7C5A20", "#B48E3E", "#3A270A", "#E8CA78", host=None)
_raw("raw_molybdenite", "#6E737E", "#A6ACB8", "#353941", "#D2D8E4", host=None)
_raw("raw_cuprovanadite", "#5E5E4A", "#888870", "#2E2E1E", "#8AC872", host=None)

_raw("raw_malachite", "#1F8A5A", "#5EC894", "#0A4830", "#BAF0CC", host=None,
     extra={"bands": "#3FB07C"})
_raw("raw_azurite", "#1E4FA8", "#4686E0", "#0C2A62", "#A6CCFA", host=None)
_raw("raw_cuprite", "#A03A2A", "#D8744E", "#571A10", "#F6AA88", host=None)
_raw("raw_tenorite", "#2E2E36", "#52525E", "#131318", "#767684", host=None)
_raw("raw_chalcanthite", "#1A62C8", "#4E9EEE", "#0A3478", "#AEDCFF", host=None)
_raw("raw_brochantite", "#147A4E", "#46B87E", "#06422A", "#98E6B8", host=None)
_raw("raw_chrysocolla", "#2FA8A0", "#72E0D8", "#13605C", "#CCFAF4", host=None)
_raw("raw_torbernite", "#3FA83F", "#84E084", "#1C5C1C", "#E2FFAC", host=None)
_raw("raw_magnetite", "#1E1E26", "#4E5262", "#0B0B10", "#949AB2", host=None)
_raw("raw_scheelite", "#D2C096", "#F4E8C6", "#86764F", "#FFFAE6", host=None)
_raw("raw_cassiterite", "#3E2C1A", "#7A5630", "#1E140C", "#B88C52", host=None)
_raw("raw_cassiterite_sand", "#4A3A26", "#7E6844", "#241B10", "#D8C49A", host=None)
_raw("raw_mixed_copper", "#6E6658", "#928A76", "#3E3A32", "#2E9A68",
     extra={"second": "#A65032", "second_light": "#CC8054"})
_raw("raw_native_copper", "#C05A2A", "#EE9460", "#6A2812", "#FFCA96", host=None,
     extra={"patina": "#3E6E5A"})

RUBBLE = {
    "shale_rubble": dict(base="#44484A", light="#6E7476", dark="#1F2324", accent="#8A9092", detail="lamina"),
    "sandstone_rubble": dict(base="#C8A870", light="#ECD2A2", dark="#84683E", accent="#F8E4B8", detail="lamina"),
    "limestone_rubble": dict(base="#D8D2C0", light="#F6F2E6", dark="#98907A", accent="#FFFFFF", detail="speck"),
    "quartzite_rubble": dict(base="#E4E4E4", light="#FFFFFF", dark="#7A7A7A", accent="#C8D0D8", detail="speck"),
    "gabbro_rubble": dict(base="#3E423E", light="#6A706A", dark="#1D211D", accent="#8E948E", detail="speck"),
    "quartz_vein_rubble": dict(base="#787C82", light="#A8ACB2", dark="#3E4248", accent="#FFFFFF", detail="vein"),
    "sericitized_rubble": dict(base="#9AA894", light="#C8D4C0", dark="#5C6858", accent="#E8F0E2", detail="speck"),
    "chlorite_rubble": dict(base="#3A5A44", light="#729272", dark="#182B1E", accent="#A2C296", detail="speck"),
}

GRAINS = [k[4:] + "_grain" for k in RAW
          if k not in ("raw_cassiterite_sand", "raw_cassiterite")]

CHUNK_MASKS = [
    """
    ................
    ......#####.....
    ....#######.....
    ...#########....
    ..###########...
    .############...
    .#############..
    .#############..
    .##############.
    .#############..
    ..############..
    ..###########...
    ...#########....
    ....#######.....
    .....#####......
    ................
    """,
    """
    ................
    ....######......
    ...########.....
    ..##########....
    .############...
    .############.#.
    ##############..
    #############...
    ##############..
    .#############..
    .############...
    ..##########....
    ...########.....
    ....######......
    .....####.......
    ................
    """,
    """
    ................
    .....####.......
    ....######......
    ...########.....
    ..##########....
    ..###########...
    .############...
    .############...
    .#############..
    .#############..
    .############...
    .###########....
    ..##########....
    ..####.####.....
    ...##...##......
    ................
    """,
    """
    ................
    ................
    ....########....
    ..############..
    .##############.
    .##############.
    ################
    ################
    .###############
    .##############.
    ..############..
    ...##########...
    ....########....
    ......####......
    ................
    ................
    """,
    """
    ................
    ...#####........
    ..#######.......
    .#########......
    .#########......
    ###########.....
    #############...
    .############...
    .#############..
    ..############..
    ..###########...
    ...#########....
    ...#########....
    ....###.###.....
    .....#...#......
    ................
    """,
]

RUBBLE_MASKS = [
    """
    ................
    ................
    ....#####.......
    ..########......
    .##########.....
    ###########.#...
    ############....
    ############....
    .###########....
    ..#########.....
    ...#######......
    ....#####.......
    ................
    ................
    ................
    ................
    """,
    """
    ................
    .........###....
    ........####....
    .......#####....
    ......######....
    .....######.....
    ....######......
    ....#####.......
    ...#####........
    ...####.........
    ..####..........
    ..###...........
    ................
    ................
    ................
    ................
    """,
    """
    ................
    ................
    ................
    ...#####........
    .########.......
    ##########......
    ############....
    #############...
    .############...
    ..##########....
    ...########.....
    ....#####.......
    ................
    ................
    ................
    ................
    """,
    """
    ................
    .....###........
    ...######.......
    ..########......
    .##########.....
    .###########....
    #############...
    #############...
    .############...
    ..###########...
    ..####.####.....
    ...##....##.....
    ................
    ................
    ................
    ................
    """,
]

GRAIN_MASKS = [
    """
    ................
    ................
    ................
    ......####......
    ....########....
    ...##########...
    ..############..
    .##############.
    .##############.
    .##############.
    ..############..
    ...##########...
    ....########....
    ......####......
    ................
    ................
    """,
    """
    ................
    ................
    .....#####......
    ...#########....
    ..###########...
    .#############..
    .#############..
    ##############..
    ##############..
    .#############..
    .#############..
    ..###########...
    ...#########....
    .....#####......
    ................
    ................
    """,
    """
    ................
    ................
    ......####......
    ....########....
    ...##########...
    ..###########...
    .############...
    .############...
    .#############..
    .#############..
    ..############..
    ...##########...
    ....########....
    .....####.......
    ................
    ................
    """,
]


def rgb(s):
    s = s.lstrip("#")
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], np.float32)


def mix(a, b, t):
    a, b = np.asarray(a, np.float32), np.asarray(b, np.float32)
    return a * (1.0 - t) + b * t


def shade(c, f):
    return np.clip(np.asarray(c, np.float32) * f, 0, 255)


# ---------------------------------------------------------------- geometry
def neigh(m, dx, dy):
    out = np.zeros_like(m)
    h, w = m.shape
    xs0, xs1 = max(0, -dx), w - max(0, dx)
    ys0, ys1 = max(0, -dy), h - max(0, dy)
    out[ys0:ys1, xs0:xs1] = m[ys0 + dy:ys1 + dy, xs0 + dx:xs1 + dx]
    return out


def erode(m, n=1):
    out = m
    for _ in range(n):
        out = out & neigh(out, 0, 1) & neigh(out, 0, -1) & neigh(out, 1, 0) & neigh(out, -1, 0)
    return out


def mask_from_ascii(art):
    rows = [r.strip() for r in art.splitlines() if r.strip()]
    assert len(rows) == W and all(len(r) == H for r in rows), (len(rows), [len(r) for r in rows])
    return np.array([[ch == "#" for ch in row] for row in rows], bool)


def poly_mask(pts):
    img = Image.new("L", (W, W), 0)
    ImageDraw.Draw(img).polygon([(float(x), float(y)) for x, y in pts], fill=255)
    return np.asarray(img) > 127


class Canvas:
    def __init__(self):
        self.rgb = np.zeros((W, W, 3), np.float32)
        self.a = np.zeros((W, W), bool)

    def put(self, mask, color):
        self.rgb[mask] = color
        self.a |= mask

    def save(self, path):
        rgba = np.zeros((W, W, 4), np.uint8)
        rgba[..., :3] = np.clip(self.rgb, 0, 255).astype(np.uint8)
        rgba[..., 3] = np.where(self.a, 255, 0).astype(np.uint8)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        Image.fromarray(rgba, "RGBA").save(path)


def rng_for(name):
    h = hashlib.sha256(name.encode("utf-8")).digest()
    return np.random.default_rng(int.from_bytes(h[:8], "little"))


def bevel(cv, mask, base, light, dark, outline):
    inner = erode(mask)
    cv.put(mask & ~inner, outline)
    cv.put(inner, base)
    below, right = neigh(inner, 0, 1), neigh(inner, 1, 0)
    above, left = neigh(inner, 0, -1), neigh(inner, -1, 0)
    rimd = inner & (~below | ~right)
    riml = inner & (~above | ~left)
    cv.put(rimd, dark)
    cv.put(riml, light)
    return inner, rimd, riml


def grow_blob(safe, rng, size):
    ys, xs = np.where(safe)
    if len(ys) == 0:
        return np.zeros((W, W), bool)
    i = rng.integers(len(ys))
    x, y = int(xs[i]), int(ys[i])
    blob = np.zeros((W, W), bool)
    for _ in range(size):
        if 0 <= x < W and 0 <= y < H and safe[y, x]:
            blob[y, x] = True
        x += int(rng.choice([-1, 0, 1]))
        y += int(rng.choice([-1, 0, 1]))
    return blob


def blob_detail(cv, blob, col, dark_col, light_col):
    cv.put(blob, col)
    edge = blob & ~neigh(blob, 1, 1)
    cv.put(edge, dark_col)
    top = blob & ~neigh(blob, -1, -1) & ~neigh(blob, 0, -1)
    cv.put(top, light_col)


# ---------------------------------------------------------------- families
ROCK = np.array([92, 86, 74], np.float32)


def bottom_band(inner, depth):
    """每列从底部往上数 depth 像素的带子，以及带子上沿那一行。"""
    band = np.zeros((W, W), bool)
    edge = np.zeros((W, W), bool)
    for x in range(W):
        col = np.where(inner[:, x])[0]
        if len(col) == 0:
            continue
        ymax = int(col.max())
        y0 = max(0, ymax - depth + 1)
        band[y0:ymax + 1, x] = inner[y0:ymax + 1, x]
        if y0 - 1 >= 0:
            edge[y0 - 1, x] = inner[y0 - 1, x]
    return band, edge


def raw_chunk(name, pal, rng):
    cv = Canvas()
    mask = mask_from_ascii(CHUNK_MASKS[int(rng.integers(len(CHUNK_MASKS)))])
    if rng.random() < 0.5:
        mask = mask[:, ::-1]
    # 随机粘一块 2–3px 碎屑，破解椭圆轮廓
    for _ in range(int(rng.integers(1, 3))):
        side = int(rng.integers(3))
        ys3, xs3 = np.where(mask)
        if side == 0:
            x, y = int(rng.choice(xs3)), int(ys3.min())
            chip = [(x, y - 1), (x + 1, y - 1)]
            if rng.random() < 0.4:
                chip.append((x, y - 2))
        elif side == 1:
            x, y = int(xs3.min()), int(rng.choice(ys3))
            chip = [(x - 1, y), (x - 1, y + 1)]
            if rng.random() < 0.4:
                chip.append((x - 2, y + 1))
        else:
            x, y = int(xs3.max()), int(rng.choice(ys3))
            chip = [(x + 1, y), (x + 1, y - 1)]
            if rng.random() < 0.4:
                chip.append((x + 2, y - 1))
        for cx, cy in chip:
            if not (0 <= cx < W and 0 <= cy < H):
                continue
            touch = (mask[cy - 1, cx] if cy > 0 else False) or (mask[cy + 1, cx] if cy < H - 1 else False) \
                or (mask[cy, cx - 1] if cx > 0 else False) or (mask[cy, cx + 1] if cx < W - 1 else False)
            if touch:
                mask[cy, cx] = True
    base = rgb(pal["base"])
    light = rgb(pal["light"])
    dark = rgb(pal["dark"])
    accent = rgb(pal["accent"])
    outline = mix(shade(base, 0.30), (16, 14, 12), 0.45)
    inner = erode(mask)
    cv.put(mask & ~inner, outline)
    # 两块大平面：一条斜棱把受光面与背光面分开
    ys, xs = np.mgrid[0:W, 0:W]
    slope = float(rng.choice([-0.55, -0.4, 0.4, 0.55]))
    off = float(rng.uniform(4.0, 7.5))
    line = ys - (slope * (xs - 7.5) + off + 7.5)
    upper = inner & (line < 0)
    lower = inner & (line >= 0)
    cv.put(lower, base)
    cv.put(upper, mix(base, light, 0.34))
    cv.put(upper & ~neigh(lower, 0, 1), mix(base, light, 0.72))
    # 底部厚度
    band, edge = bottom_band(inner, 2)
    cv.put(band, mix(base, dark, 0.42))
    cv.put(edge, mix(base, light, 0.5))
    # 第二条短棱线，把受光面再切成两块
    y0 = int(rng.integers(4, 8))
    x0 = int(rng.integers(4, 8))
    m = np.zeros((W, W), bool)
    for t in range(int(rng.integers(3, 6))):
        xx, yy = x0 + t, y0 + (t // 2)
        if 0 <= xx < W and 0 <= yy < H and inner[yy, xx]:
            m[yy, xx] = True
    cv.put(m, mix(base, dark, 0.35))
    cv.put(neigh(m, 0, -1) & inner, mix(base, light, 0.5))
    # 右下角背光
    cv.put(inner & (xs + ys >= 22) & ~band, mix(base, dark, 0.22))
    safe = erode(inner, 1)
    # 脉石：底边一小片，别把整块染灰
    if pal["host"] == "rock":
        blob = grow_blob(safe & band, rng, 3)
        cv.put(blob, ROCK)
        cv.put(blob & ~neigh(blob, 1, 1), shade(ROCK, 0.72))
    # 晶体斑与高光
    for _ in range(int(rng.integers(2, 4))):
        blob = grow_blob(safe, rng, int(rng.integers(2, 4)))
        blob_detail(cv, blob, mix(base, accent, 0.45), mix(base, dark, 0.5), accent)
    glint = grow_blob(safe, rng, 1)
    cv.put(glint, accent)
    # 黑色小凹坑
    for _ in range(int(rng.integers(1, 3))):
        blob = grow_blob(safe, rng, 1)
        cv.put(blob, mix(base, dark, 0.75))
    if "tarnish" in pal["extra"]:
        t = rgb(pal["extra"]["tarnish"])
        for _ in range(2):
            blob = grow_blob(safe, rng, int(rng.integers(2, 5)))
            cv.put(blob, t)
    if "second" in pal["extra"]:
        second = rgb(pal["extra"]["second"])
        second_l = rgb(pal["extra"]["second_light"])
        blob = grow_blob(safe, rng, int(rng.integers(3, 6)))
        blob_detail(cv, blob, second, mix(second, dark, 0.4), second_l)
    if "patina" in pal["extra"]:
        p = rgb(pal["extra"]["patina"])
        blob = grow_blob(safe, rng, int(rng.integers(2, 5)))
        cv.put(blob, p)
    if "bands" in pal["extra"]:
        band = rgb(pal["extra"]["bands"])
        cv.put(inner & (((xs * 2 + ys * 3) % 7) == 0), band)
    return cv


def grain(name, pal, rng):
    cv = Canvas()
    base = rgb(pal["base"])
    light = rgb(pal["light"])
    dark = rgb(pal["dark"])
    accent = rgb(pal["accent"])
    # 精矿比原矿亮一档
    base = mix(base, light, 0.24)
    light = mix(light, accent, 0.28)
    edge = mix(shade(base, 0.42), (20, 18, 16), 0.40)
    lum = float(0.299 * base[0] + 0.587 * base[1] + 0.114 * base[2])
    if lum < 70:
        edge = mix(base, light, 0.30)
    tones = [base, mix(base, light, 0.28), mix(base, dark, 0.16)]

    def nugget(cx, cy):
        # 3x3 小矿粒：切角方块、右下暗边、左上高光
        m = np.zeros((W, W), bool)
        for dy in range(3):
            for dx in range(3):
                if (dx in (0, 2)) and (dy in (0, 2)):
                    continue
                x, y = cx + dx, cy + dy
                if 0 <= x < W and 0 <= y < H:
                    m[y, x] = True
        t = tones[int(rng.integers(len(tones)))]
        cv.put(m, t)
        rim = m & ~(neigh(m, 1, 0) & neigh(m, 0, 1))
        cv.put(rim, edge)
        top = m & ~neigh(m, 0, -1)
        cv.put(top & ~rim, mix(light, t, 0.2))
        hi = m & ~neigh(m, -1, -1) & ~neigh(m, -1, 0) & ~neigh(m, 0, -1)
        cv.put(hi, mix(light, t, 0.75))

    LAYOUTS = [
        [(3, 11), (7, 11), (11, 10), (5, 8), (9, 8), (7, 5), (12, 12)],
        [(2, 10), (6, 11), (10, 10), (4, 7), (8, 7), (12, 9), (6, 4)],
        [(4, 11), (8, 11), (12, 10), (6, 8), (10, 8), (8, 5), (3, 8)],
    ]
    spots = list(LAYOUTS[int(rng.integers(len(LAYOUTS)))])
    spots = [(x + int(rng.integers(-1, 2)), y + int(rng.integers(-1, 2))) for x, y in spots]
    for cx, cy in sorted(spots, key=lambda p: p[1]):
        nugget(cx, cy)
    if True:
        union = cv.a
        ring = np.zeros((W, W), bool)
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                ring |= neigh(union, dx, dy)
        ring &= ~union
        cv.put(ring, edge)
    for _ in range(2):
        x, y = int(rng.integers(3, 13)), int(rng.integers(5, 12))
        if cv.a[y, x]:
            m = np.zeros((W, W), bool)
            m[y, x] = True
            cv.put(m, accent)
    if rng.random() < 0.5:
        cv.rgb = cv.rgb[:, ::-1]
        cv.a = cv.a[:, ::-1]
    return cv


def sand_mound(name, pal, rng):
    cv = Canvas()
    base = rgb(pal["base"])
    light = rgb(pal["light"])
    dark = rgb(pal["dark"])
    accent = rgb(pal["accent"])
    mound = [(1.6, 14.2), (2.2, 10.6), (4.2, 7.4), (7.6, 5.8), (10.8, 7.2),
             (13.2, 9.8), (14.0, 14.2)]
    mask = poly_mask(mound)
    outline = mix(shade(base, 0.40), (30, 26, 20), 0.35)
    inner, rimd, riml = bevel(cv, mask, base, light, dark, outline)
    ys, xs = np.mgrid[0:W, 0:W]
    cv.put(inner & (xs + ys >= 20) & ~rimd & ~riml, mix(base, dark, 0.26))
    for gy in range(7, 15):
        for gx in range(2, 15):
            if not inner[gy, gx] or rng.random() < 0.55:
                continue
            m = np.zeros((W, W), bool)
            m[gy, gx] = True
            cv.put(m, mix(base, light, 0.5) if rng.random() < 0.6 else mix(base, dark, 0.22))
    for _ in range(3):
        m = np.zeros((W, W), bool)
        x, y = int(rng.integers(3, 13)), int(rng.integers(8, 13))
        if inner[y, x]:
            m[y, x] = True
            cv.put(m, accent)
    return cv


def rubble(name, pal, rng):
    cv = Canvas()
    mask = mask_from_ascii(RUBBLE_MASKS[int(rng.integers(len(RUBBLE_MASKS)))])
    if rng.random() < 0.5:
        mask = mask[:, ::-1]
    base = rgb(pal["base"])
    light = rgb(pal["light"])
    dark = rgb(pal["dark"])
    accent = rgb(pal["accent"])
    outline = mix(shade(base, 0.30), (16, 14, 12), 0.45)
    # 底边随机啃掉几格，做出破口
    ys0 = np.where(mask.any(axis=1))[0]
    ybot = int(ys0.max())
    for x in range(W):
        if mask[ybot, x] and rng.random() < 0.35:
            mask[ybot, x] = False
            if rng.random() < 0.5 and ybot - 1 >= 0:
                mask[ybot - 1, x] = False
    inner = erode(mask)
    cv.put(mask & ~inner, outline)
    cv.put(inner, base)
    # 一条斜棱把碎片分成受光面 / 背光面（跟原矿碎块同一套光）
    ys, xs = np.mgrid[0:W, 0:W]
    yy, xx = np.where(inner)
    ymid = float(yy.min()) + 0.42 * float(yy.max() - yy.min())
    slope = float(rng.choice([0.30, -0.30, 0.45, -0.45]))
    line = ys - (slope * (xs - 7.5) + ymid)
    upper = inner & (line < 0)
    lower = inner & (line >= 0)
    lum = float(0.299 * base[0] + 0.587 * base[1] + 0.114 * base[2])
    k_low = 0.30 if lum > 170 else 0.14
    cv.put(lower, mix(base, dark, k_low))
    cv.put(upper, mix(base, light, 0.22 if lum > 170 else 0.30))
    cv.put(upper & ~neigh(lower, 0, 1), mix(base, light, 0.68))
    # 断面：底边 2px 厚
    band, edge = bottom_band(inner, 2)
    cv.put(band, mix(base, dark, 0.48))
    cv.put(edge, mix(base, light, 0.5))
    detail = pal["detail"]
    safe = inner & ~band & ~edge
    if detail == "lamina":
        for yy in (5, 8, 11):
            m = np.zeros((W, W), bool)
            m[yy, :] = True
            m &= safe
            if m.any():
                cv.put(m, mix(base, light, 0.4))
    elif detail == "speck":
        for _ in range(9):
            m = np.zeros((W, W), bool)
            x, y = int(rng.integers(4, 13)), int(rng.integers(3, 10))
            if safe[y, x]:
                m[y, x] = True
                cv.put(m, accent if rng.random() < 0.45 else mix(base, dark, 0.55))
    elif detail == "glint":
        for _ in range(3):
            m = np.zeros((W, W), bool)
            x, y = int(rng.integers(5, 12)), int(rng.integers(3, 9))
            if safe[y, x]:
                m[y, x] = True
                cv.put(m, accent)
    elif detail == "vein":
        m = np.zeros((W, W), bool)
        for t in range(5):
            x = 4 + t
            y = 11 - int(round(t * 1.2))
            if 0 <= x < W and 0 <= y < H and safe[y, x]:
                m[y, x] = True
        cv.put(m, accent)
    return cv


def components(mask):
    seen = np.zeros_like(mask)
    comps = []
    for y0 in range(H):
        for x0 in range(W):
            if not mask[y0, x0] or seen[y0, x0]:
                continue
            stack = [(y0, x0)]
            seen[y0, x0] = True
            cells = []
            while stack:
                y, x = stack.pop()
                cells.append((y, x))
                for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    ny, nx = y + dy, x + dx
                    if 0 <= ny < H and 0 <= nx < W and mask[ny, nx] and not seen[ny, nx]:
                        seen[ny, nx] = True
                        stack.append((ny, nx))
            comps.append(cells)
    return comps


def flood_outside(mask):
    out = np.zeros_like(mask)
    stack = []
    for y in range(H):
        for x in (0, W - 1):
            if not mask[y, x] and not out[y, x]:
                out[y, x] = True
                stack.append((y, x))
    for x in range(W):
        for y in (0, H - 1):
            if not mask[y, x] and not out[y, x]:
                out[y, x] = True
                stack.append((y, x))
    while stack:
        y, x = stack.pop()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < H and 0 <= nx < W and not mask[ny, nx] and not out[ny, nx]:
                out[ny, nx] = True
                stack.append((ny, nx))
    return out


def finalize(cv):
    """描边收尾：去孤立碎屑、填内部空洞、保证四周留 1px 透明边。"""
    comps = components(cv.a)
    if comps:
        main = max(comps, key=len)
        keep = np.zeros((W, W), bool)
        for y, x in main:
            keep[y, x] = True
        cv.a &= keep
    # 空洞（非外部、非实体）用邻近平均色填
    holes = ~cv.a & ~flood_outside(cv.a)
    for _ in range(20):
        if not holes.any():
            break
        y, x = np.argwhere(holes)[0]
        cols, n = np.zeros(3, np.float32), 0
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < H and 0 <= nx < W and cv.a[ny, nx]:
                cols += cv.rgb[ny, nx]
                n += 1
        if n:
            cv.rgb[y, x] = cols / n
        cv.a[y, x] = True
        holes = ~cv.a & ~flood_outside(cv.a)
    # 内收 1px
    for _ in range(3):
        if not (cv.a[0].any() or cv.a[H - 1].any() or cv.a[:, 0].any() or cv.a[:, W - 1].any()):
            break
        dy = 1 if cv.a[0].any() else (-1 if cv.a[H - 1].any() else 0)
        dx = 1 if cv.a[:, 0].any() else (-1 if cv.a[:, W - 1].any() else 0)
        rgb2 = np.zeros_like(cv.rgb)
        a2 = np.zeros_like(cv.a)
        sy = slice(max(0, -dy), H - max(0, dy))
        dy2 = slice(max(0, dy), H - max(0, -dy))
        sx = slice(max(0, -dx), W - max(0, dx))
        dx2 = slice(max(0, dx), W - max(0, -dx))
        rgb2[dy2, dx2] = cv.rgb[sy, sx]
        a2[dy2, dx2] = cv.a[sy, sx]
        cv.rgb, cv.a = rgb2, a2
    # 内收后仍顶边就裁掉那一像素
    cv.a[0, :] = cv.a[H - 1, :] = False
    cv.a[:, 0] = cv.a[:, W - 1] = False
    return cv


def build_all():
    out = {}
    for name, pal in RAW.items():
        if name == "raw_cassiterite_sand":
            out[name] = sand_mound(name, pal, rng_for(name))
        else:
            out[name] = raw_chunk(name, pal, rng_for(name))
    for g in GRAINS:
        key = "raw_" + g[:-6]
        out[g] = grain(g, RAW[key], rng_for(g))
    for name, pal in RUBBLE.items():
        out[name] = rubble(name, pal, rng_for(name))
    for cv in out.values():
        finalize(cv)
    return out


def sheet(sprites, path, cell=80, cols=14):
    rows = (len(sprites) + cols - 1) // cols
    pad, lbl = 8, 12
    wimg = cols * (cell + pad) + pad
    himg = rows * (cell + pad + lbl) + pad
    img = Image.new("RGBA", (wimg, himg), (34, 34, 38, 255))
    dr = ImageDraw.Draw(img)
    for i, (name, cv) in enumerate(sprites.items()):
        r, c = divmod(i, cols)
        x0, y0 = pad + c * (cell + pad), pad + r * (cell + pad + lbl)
        chk = Image.new("RGBA", (cell, cell), (108, 108, 108, 255))
        img.alpha_composite(chk, (x0, y0))
        rgba = np.zeros((W, W, 4), np.uint8)
        rgba[..., :3] = np.clip(cv.rgb, 0, 255).astype(np.uint8)
        rgba[..., 3] = np.where(cv.a, 255, 0).astype(np.uint8)
        im = Image.fromarray(rgba, "RGBA").resize((cell, cell), Image.NEAREST)
        img.alpha_composite(im, (x0, y0))
        dr.text((x0, y0 + cell + 1),
                name.replace("raw_", "").replace("_grain", "·g").replace("_rubble", "·r"),
                fill=(226, 226, 226, 255))
    img.save(path)
    return path


def sheet_2x(sprites, path, cols=14, cell=32):
    """按游戏内 GUI 实际尺寸（2x）拼一张总览。"""
    rows = (len(sprites) + cols - 1) // cols
    img = Image.new("RGBA", (cols * (cell + 4) + 4, rows * (cell + 4) + 4), (139, 139, 139, 255))
    for i, (name, cv) in enumerate(sprites.items()):
        r, c = divmod(i, cols)
        rgba = np.zeros((W, W, 4), np.uint8)
        rgba[..., :3] = np.clip(cv.rgb, 0, 255).astype(np.uint8)
        rgba[..., 3] = np.where(cv.a, 255, 0).astype(np.uint8)
        im = Image.fromarray(rgba, "RGBA").resize((cell, cell), Image.NEAREST)
        img.alpha_composite(im, (4 + c * (cell + 4), 4 + r * (cell + 4)))
    img.resize((img.width * 3, img.height * 3), Image.NEAREST).save(path)
    return path


def zoom_sheet(sprites, path, names, cols=7, cell=128):
    rows = (len(names) + cols - 1) // cols
    img = Image.new("RGBA", (cols * (cell + 8) + 8, rows * (cell + 22) + 8), (60, 60, 64, 255))
    dr = ImageDraw.Draw(img)
    for i, n in enumerate(names):
        if n not in sprites:
            continue
        cv = sprites[n]
        r, c = divmod(i, cols)
        rgba = np.zeros((W, W, 4), np.uint8)
        rgba[..., :3] = np.clip(cv.rgb, 0, 255).astype(np.uint8)
        rgba[..., 3] = np.where(cv.a, 255, 0).astype(np.uint8)
        im = Image.fromarray(rgba, "RGBA").resize((cell, cell), Image.NEAREST)
        x, y = 8 + c * (cell + 8), 8 + r * (cell + 22)
        img.alpha_composite(im, (x, y))
        dr.text((x, y + cell + 2), n.replace("raw_", ""), fill=(235, 235, 235, 255))
    img.save(path)
    return path


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    for f in os.listdir(OUT):
        if f.endswith(".png"):
            os.remove(os.path.join(OUT, f))
    sprites = build_all()
    for name, cv in sprites.items():
        cv.save(os.path.join(OUT, name + ".png"))
    sheet(sprites, os.path.join(HERE, "_tmp/ore_tab_new_sheet.png"))
    sheet_2x(sprites, os.path.join(HERE, "_tmp/ore_tab_2x.png"))
    zoom_sheet(sprites, os.path.join(HERE, "_tmp/raw_zoom.png"),
               [n for n in RAW if n != "raw_cassiterite_sand"][:14])
    zoom_sheet(sprites, os.path.join(HERE, "_tmp/grain_rubble_zoom.png"),
               GRAINS[:5] + list(RUBBLE))
    print("rendered", len(sprites), "->", OUT)
    if "--install" in sys.argv:
        for name in sprites:
            shutil.copyfile(os.path.join(OUT, name + ".png"), os.path.join(TEX, name + ".png"))
        print("installed", len(sprites))
