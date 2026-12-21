"""Paint the chunky xia villager atlas (pass 2): bigger readable 交领 V, ochre bixi, friendly face.
Usage: python paint128b.py <atlas.json> <out.png>
"""
import json
import sys
from PIL import Image

atlas_path, out_path = sys.argv[1], sys.argv[2]
SIZE = int(sys.argv[4]) if len(sys.argv) > 4 else 128
faces = json.load(open(atlas_path, encoding="utf8"))["faces"]

PAL = {
    "linen": (203, 184, 148),      # undyed hemp/ramie robe
    "linen_lt": (216, 202, 172),
    "linen_dk": (167, 145, 112),
    "ochre": (129, 97, 74),         # 赭石-dyed bixi apron (desaturated)
    "ochre_dk": (104, 75, 57),
    "trim": (74, 60, 44),          # collar / hem dark trim
    "trim_lt": (99, 81, 59),
    "scarf": (86, 70, 51),         # cloth head wrap
    "scarf_lt": (108, 89, 65),
    "skin": (176, 122, 82),
    "skin_dk": (140, 92, 60),
    "skin_lt": (197, 141, 99),
    "hair": (38, 30, 24),
    "eye": (26, 20, 16),
    "white": (240, 233, 216),
    "straw": (170, 141, 82),
    "straw_dk": (139, 112, 63),
    "leather": (104, 76, 47),
    "leather_lt": (126, 94, 59),
    "bone": (222, 211, 184),
    "jade": (79, 147, 132),       # turquoise inlay, Erlitou hallmark
    "jade_dk": (56, 112, 101),
}

DIRF = {"up": 1.07, "down": 0.84, "north": 1.0, "south": 0.96, "east": 0.93, "west": 0.9}

MAT = {
    "head_mesh": "skin", "nose": "skin",
    "forearm_left": "skin", "forearm_right": "skin",
    "hand_left_mesh": "skin", "hand_right_mesh": "skin",
    "shin_left": "skin", "shin_right": "skin",
    "foot_left_mesh": "skin", "foot_right_mesh": "skin",
    "torso": "linen", "sleeve_left": "linen", "sleeve_right": "linen",
    "skirt": "linen",
    "thigh_left": "linen", "thigh_right": "linen", "apron": "ochre",
    "belt": "trim", "collar": "linen",
    "hood_cap": "scarf", "hood_back": "scarf", "bun": "scarf", "hairpin": "bone",
    "sole_left": "straw", "sole_right": "straw",
    "pouch": "leather", "pouch_flap": "leather_lt", "pendant": "jade",
}

# ---- per-variant overrides: paint_var.py <atlas.json> <out.png> '<json>'
OV = json.loads(sys.argv[3]) if len(sys.argv) > 3 else {}
PAL.update(OV.get("pal", {}))
MAT.update(OV.get("mat", {}))
FLAGS = OV.get("flags", {})

img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
px = img.load()


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (255,)


def fill(x, y, w, h, col):
    for j in range(h):
        for i in range(w):
            if 0 <= x + i < SIZE and 0 <= y + j < SIZE:
                px[x + i, y + j] = col


def _h(x, y, salt=0):
    h = (x * 73856093) ^ (y * 19349663) ^ (salt * 83492791)
    h = (h ^ (h >> 13)) * 1274126177
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


CLOTH = {"linen", "linen_lt", "linen_dk", "ochre", "ochre_dk", "trim", "trim_lt", "scarf", "scarf_lt"}


def _mul(col, f):
    return tuple(max(0, min(255, int(v * f))) for v in col[:3]) + (255,)





GRAIN_MAT = {"head_mesh": "skin", "arm_upper_left": "cloth", "forearm_left": "skin", "hand_left_mesh": "skin"}


def _grain(mat, i, j, w, h, x, y):
    n = (_h(x, y) - 0.5) * 0.055
    hue = (_h(x, y, 7) - 0.5)                 # warm / cool jitter
    if mat in ("linen", "linen_lt", "linen_dk", "ochre", "ochre_dk", "trim", "trim_lt", "scarf", "scarf_lt"):
        n *= 0.70
        # 2px weave cells: reads as coarse cloth instead of random speckle
        n += 0.019 if (((i >> 1) + (j >> 1)) & 1) else -0.019
        if (j & 1) == 1:
            n -= 0.007
        # soft vertical fold shading
        n -= 0.040 * (j / max(1, h - 1))
        hue *= 0.5
    elif mat == "skin":
        n *= 0.72
        if _h(x, y, 11) > 0.94:
            n -= 0.03                            # pores / freckles
    elif mat == "hair":
        n *= 0.9
        n += 0.020 if (i % 3) == 1 else (-0.014 if (i % 3) == 2 else 0.0)
        if (i % 4) == 3:
            n -= 0.018
    elif mat in ("straw", "straw_dk", "straw_lt"):
        n *= 1.2
        n += 0.028 if ((i + j) % 3) == 0 else -0.012
        if (i % 4) == 2:
            n -= 0.02
    elif mat in ("leather", "leather_lt", "zurong"):
        n *= 1.1
        n += 0.018 if (j % 3) == 1 else 0.0
    elif mat == "jade":
        n *= 0.7
    return n, hue


def fill_pat(x, y, w, h, col, mat):
    """base fill with per-pixel grain: cloth = weave + fold shading, skin = mottle, hair = strands."""
    for j in range(h):
        for i in range(w):
            if not (0 <= x + i < SIZE and 0 <= y + j < SIZE):
                continue
            n, hue = _grain(mat, i, j, w, h, x + i, y + j)
            r = max(0, min(255, int(col[0] * (1.0 + n) + hue * 3)))
            g = max(0, min(255, int(col[1] * (1.0 + n))))
            b = max(0, min(255, int(col[2] * (1.0 + n) - hue * 3)))
            px[x + i, y + j] = (r, g, b, 255)


def put(x, y, col):
    if 0 <= x < SIZE and 0 <= y < SIZE:
        px[x, y] = col


for f in faces:
    cube, d = f["cube"], f["dir"]
    x, y, w, h = f["x"], f["y"], f["rw"], f["rh"]
    mat = MAT.get(cube, "linen")
    base = shade(PAL[mat], DIRF.get(d, 1.0))
    fill_pat(x, y, w, h, base, mat)
    if mat in CLOTH:
        for j in range(h):                                  # soft vertical shading, cloth only
            px[x, y + j] = _mul(px[x, y + j], 0.95)
            px[x + w - 1, y + j] = _mul(px[x + w - 1, y + j], 0.95)
        for i in range(w):
            px[x + i, y + h - 1] = _mul(px[x + i, y + h - 1], 0.96)

    # ---------- head ----------
    if cube == "head_mesh" and d == "north":
        fill(x, y, w, 2, shade(PAL["scarf"], 0.98))                 # wrap band over forehead
        fill(x, y + 1, w, 1, shade(PAL["scarf_lt"], 0.72))          # band shadow
        if h >= 10:
            for ex in (x + 3, x + w - 5):                           # eyes 2x2
                fill(ex, y + 5, 2, 2, shade(PAL["eye"], 1.0))
                put(ex + 1, y + 5, shade(PAL["white"], 1.0))        # catchlight, inner-top
            fill(x + 2, y + 3, 3, 1, shade(PAL["hair"], 1.0))       # brows 1px, gapped
            fill(x + w - 5, y + 3, 3, 1, shade(PAL["hair"], 1.0))
            if FLAGS.get("feminine"):
                fill(x + 2, y + 3, 2, 1, shade(PAL["hair"], 1.0))   # narrower brows
                fill(x + w - 4, y + 3, 2, 1, shade(PAL["hair"], 1.0))
                fill(x + 1, y + h - 1, w - 2, 1, shade(PAL["skin_lt"], 1.02))  # no stubble
                put(x + 2, y + 8, shade(PAL["skin_lt"], 0.94))     # cheek tint
                put(x + w - 3, y + 8, shade(PAL["skin_lt"], 0.94))
            if FLAGS.get("child"):
                fill(x + 2, y + 3, 2, 1, shade(PAL["hair"], 0.96))   # softer, shorter brows
                fill(x + w - 4, y + 3, 2, 1, shade(PAL["hair"], 0.96))
                put(x + 2, y + 8, shade(PAL["skin_lt"], 1.02))      # round cheeks
                put(x + w - 3, y + 8, shade(PAL["skin_lt"], 1.02))
            fill(x + w // 2 - 1, y + 9, 2 if (FLAGS.get("feminine") or FLAGS.get("child")) else 3, 1, shade(PAL["skin_dk"], 0.9))   # mouth
            fill(x, y + h - 1, w, 1, shade(PAL["skin_dk"], 0.9))    # jaw shadow
            fill(x, y + 7, 1, 2, shade(PAL["skin_dk"], 0.95))       # temple shading
            fill(x + w - 1, y + 7, 1, 2, shade(PAL["skin_dk"], 0.95))
            if FLAGS.get("wrinkles"):
                for wx in (x + 2, x + w - 3):                        # crow's feet
                    put(wx, y + 7, shade(PAL["skin_dk"], 0.86))
                fill(x + 1, y + 2, w - 2, 1, shade(PAL["skin_dk"], 0.92))       # forehead line
    elif cube == "head_mesh" and d in ("east", "west"):
        fill(x, y, w, 2, shade(PAL["scarf"], 0.96))
        fill(x, y + h - 2, w, 2, shade(PAL["skin_dk"], 0.97))
    elif cube == "nose" and d == "north":
        fill(x, y + h - 1, w, 1, shade(PAL["skin_dk"], 0.88))
    elif cube.startswith("beard"):
        fill(x, y, w, h, shade(PAL["hair"], 0.95))
        for i in range(w):                                  # strands
            t = 0.86 + 0.16 * ((i * 5 % 7) / 6.0)
            fill(x + i, y + 1, 1, max(1, h - 2), shade(PAL["hair"], t))
        fill(x, y, w, 1, shade(PAL["skin_dk"], 0.78))       # roots under the chin
        if cube == "beard" and FLAGS.get("moustache"):
            fill(x + 1, y + 1, w - 2, 1, shade(PAL["hair"], 0.8))
        if cube == "beard_tip":
            fill(x, y + h - 2, w, 2, shade(PAL["hair"], 0.82))
        fill(x, y + h - 1, w, 1, shade(PAL["hair"], 0.7))
    elif cube == "hair_tail":
        for i in range(1, w, 2):
            fill(x + i, y, 1, h, shade(PAL["hair"], 0.9))
        fill(x, y + h - 2, w, 2, shade(PAL["hair"], 0.78))
        fill(x, y, w, 1, shade(PAL["hair"], 1.06))
    elif cube == "hood_cap" and d == "north":
        fill(x, y + h - 1, w, 1, shade(PAL["scarf_lt"], 0.95))      # folded edge
    elif cube == "hood_cap" and d == "up":
        fill(x, y, w, h, shade(PAL["scarf_lt"], 1.03))
    elif cube == "hood_back" and d == "south":
        for i in range(1, w, 4):
            fill(x + i, y + 1, 1, h - 2, shade(PAL["scarf"], 0.85))
    elif cube == "bun" and d == "up":
        fill(x, y, w, h, shade(PAL["scarf_lt"], 1.05))

    # ---------- torso ----------
    elif cube == "torso" and d == "north":
        # 交领右衽: shallow asymmetric V, left panel laps over the right
        for k in range(0, 4):                                        # under lapel (+X shoulder -> centre)
            put(x + 2 + k, y + 3 + k, shade(PAL["trim"], 1.0))
            put(x + 3 + k, y + 3 + k, shade(PAL["trim"], 0.9))
        for k in range(0, 4):                                        # over lapel (-X shoulder -> centre)
            put(x + w - 4 - k, y + 3 + k, shade(PAL["trim_lt"], 1.0))
            put(x + w - 3 - k, y + 3 + k, shade(PAL["trim_lt"], 0.9))
        put(x + w // 2, y + 6, shade(PAL["trim_lt"], 1.0))           # crossing tip, 1px to the model-left
        put(x + w // 2 + 1, y + 7, shade(PAL["trim"], 1.0))
        fill(x + w // 2, y + 7, 1, h - 9, shade(PAL["linen_dk"], 0.95))  # closure seam down to the belt
        fill(x, y + h - 2, w, 2, shade(PAL["linen_dk"], 0.94))       # waist shadow
        fill(x, y + 2, w, 1, shade(PAL["linen_dk"], 0.97))           # under-collar shadow
    elif cube == "torso" and d == "south":
        fill(x + w // 2, y + 1, 1, h - 3, shade(PAL["linen_dk"], 0.95))
        fill(x, y + h - 2, w, 2, shade(PAL["linen_dk"], 0.94))
    elif cube == "collar":
        if d == "north":
            fill(x, y, w, 2, shade(PAL["trim"], 1.0))               # collar band
            fill(x, y + 2, w, 1, shade(PAL["linen_lt"], 1.0))
        if d in ("east", "west", "south"):
            fill(x, y, w, 1, shade(PAL["trim"], 0.97))
    elif cube == "belt" and d == "north":
        fill(x, y + 2, w, 1, shade(PAL["trim_lt"], 1.0))            # woven stripe
        fill(x + w // 2 - 1, y + 4, 2, 2, shade(PAL["linen"], 0.98))  # tied linen knot
        fill(x + w // 2 - 1, y + 6, 1, 2, shade(PAL["linen"], 0.9))
    elif cube == "belt" and d in ("east", "west"):
        fill(x, y + 2, w, 1, shade(PAL["trim_lt"], 0.96))

    # ---------- skirt ----------
    elif cube == "skirt" and d in ("north", "south", "east", "west"):
        for i in range(3, w, 5):                                    # pleat shadows
            fill(x + i, y + 1, 1, h - 4, shade(PAL["linen_dk"], 0.95))
        fill(x, y + h - 2, w, 2, shade(PAL["trim"], 1.0))           # hem band
        fill(x, y + h - 3, w, 1, shade(PAL["trim_lt"], 1.0))
        fill(x, y, w, 1, shade(PAL["linen_dk"], 0.9))                # shadow under belt
    elif cube == "apron" and d == "north":
        if FLAGS.get("apron_linen"):
            fill(x, y, w, h, shade(PAL["linen_lt"], 1.0))
            fill(x, y + h - 3, w, 3, shade(PAL["ochre"], 0.98))
            fill(x, y + h - 1, w, 1, shade(PAL["ochre_dk"], 1.0))
            for i in range(2, w, 4):
                fill(x + i, y + 2, 1, h - 6, shade(PAL["linen_dk"], 0.96))
        else:
            fill(x, y, w, 1, shade(PAL["ochre_dk"], 1.0))
            fill(x, y + h - 1, w, 1, shade(PAL["ochre_dk"], 1.0))
            fill(x, y + h - 3, w, 1, shade(PAL["ochre"], 1.04))
            if FLAGS.get("clay_smear"):
                for sx_, sy_, sw_ in ((x + 2, y + 2, 3), (x + w - 6, y + h - 6, 4), (x + 3, y + 5, 2)):
                    fill(sx_, sy_, min(sw_, w - 2), 1, shade(PAL["clay"], 0.92))

    # ---------- limbs ----------
    elif cube.startswith("shin_") and d in ("north", "south", "east", "west"):
        for j in range(2, h, 3):
            fill(x, y + j, w, 1, shade(PAL["skin_dk"], 0.8))         # leg wraps
    elif cube in ("foot_left_mesh", "foot_right_mesh") and d == "north":
        fill(x, y + 3, w, 2, shade(PAL["straw"], 1.0))              # sandal strap
        fill(x, y + h - 1, w, 1, shade(PAL["skin_dk"], 0.92))
    elif cube in ("foot_left_mesh", "foot_right_mesh") and d == "up":
        fill(x, y, w, 2, shade(PAL["straw"], 1.02))
        fill(x, y + 2, w, h - 2, shade(PAL["skin"], 1.0))
    elif cube.startswith("sole_"):
        for j in range(0, h, 2):
            for i in range(0, w, 2):
                put(x + i, y + j, shade(PAL["straw_dk"], 1.0))
                put(x + i + 1, y + j + 1, shade(PAL["straw_dk"], 0.93))
    elif cube.startswith("sleeve_") and d in ("north", "south", "east", "west"):
        fill(x, y + h - 2, w, 2, shade(PAL["linen_dk"], 1.0))       # rolled cuff
        if d in ("east", "west") and cube == "sleeve_right":
            fill(x + 1, y + 4, 3, 3, shade(PAL["linen_lt"], 1.0))   # patch
            fill(x + 1, y + 4, 3, 1, shade(PAL["linen_dk"], 0.9))
    elif cube.startswith("hand_") and d in ("north", "south"):
        fill(x, y + h - 1, w, 1, shade(PAL["skin_dk"], 0.96))       # knuckle shadow
    elif cube == "pouch" and d in ("north", "south", "east", "west"):
        fill(x, y + 1, w, 1, shade(PAL["leather_lt"], 1.0))
        for j in range(3, h, 3):
            put(x + 1, y + j, shade(PAL["trim"], 0.95))
            put(x + w - 2, y + j, shade(PAL["trim"], 0.95))
    elif cube == "pouch_flap" and d in ("north", "south", "east", "west"):
        fill(x, y + h - 1, w, 1, shade(PAL["leather"], 1.0))

    elif cube == "pendant" and d == "north":
        fill(x, y, w, 1, shade(PAL["jade_dk"], 1.0))
        fill(x, y + h - 1, w, 1, shade(PAL["jade_dk"], 1.0))
        fill(x, y, 1, h, shade(PAL["jade_dk"], 1.0))
        fill(x + w - 1, y, 1, h, shade(PAL["jade_dk"], 1.0))
        put(x + 1, y + 1, shade(PAL["jade"], 1.12))

    # ---------- 族长 props ----------
    elif cube == "crown":
        if d in ("north", "south", "east", "west"):
            fill(x, y + h - 2, w, 1, shade(PAL["jade"], 0.98))       # jade circlet
            fill(x, y + h - 1, w, 1, shade(PAL["jade_dk"], 1.0))
            for i in range(1, max(2, w - 1), 3):
                fill(x + i, y + 1, 1, max(1, h - 3), shade(PAL["trim_lt"], 1.06))  # ribs
        if d == "up":
            fill(x, y, w, h, shade(PAL["trim"], 1.0))
            for i in range(1, max(2, w - 1), 3):
                fill(x + i, y, 1, h, shade(PAL["trim_lt"], 1.05))
            fill(x + w // 2 - 1, y + h // 2 - 1, 2, 2, shade(PAL["jade"], 1.05))
    elif cube == "crest":
        if d == "north":
            fill(x + 1, y + 1, max(1, w - 2), max(1, h - 3), shade(PAL["jade"], 1.1))
            fill(x, y + h - 1, w, 1, shade(PAL["jade_dk"], 1.0))
        else:
            fill(x, y + h - 1, w, 1, shade(PAL["jade_dk"], 1.0))
    elif cube == "staff":
        if d in ("north", "south"):
            for j in range(2, h - 2, 7):
                fill(x, y + j, w, 1, shade(PAL["leather_lt"], 1.0))
            fill(x, y + h // 2, w, 2, shade(PAL["trim"], 1.0))       # grip wrap
    elif cube == "staff_head":
        fill(x, y, w, 1, shade(PAL["trim"], 1.0))
        fill(x, y + h - 1, w, 1, shade(PAL["trim"], 1.0))
        if d in ("north", "south", "east", "west"):
            fill(x + 1, y + 1, max(1, w - 2), max(1, h - 2), shade(PAL["jade"], 1.02))

    # ---------- 武士 props ----------
    elif cube == "vest":
        if d == "north":
            fill(x, y, w, 2, shade(PAL["leather_lt"], 1.0))          # collar plate
            for k in range(3):                                       # V neckline
                put(x + w // 2 - 2 - k, y + 2 + k, shade(PAL["trim"], 1.0))
                put(x + w // 2 + 1 + k, y + 2 + k, shade(PAL["trim"], 1.0))
            fill(x, y + h - 2, w, 2, shade(PAL["trim"], 1.0))        # waist rim
            for j in range(4, h - 3, 4):
                put(x + 1, y + j, shade(PAL["bone"], 1.0))           # side studs
                put(x + w - 2, y + j, shade(PAL["bone"], 1.0))
        elif d == "south":
            fill(x, y, w, 2, shade(PAL["leather_lt"], 1.0))
            fill(x, y + h - 2, w, 2, shade(PAL["trim"], 1.0))
        else:
            fill(x, y + h - 2, w, 2, shade(PAL["trim"], 1.0))
    elif cube.startswith("pad_"):
        fill(x, y + h - 1, w, 1, shade(PAL["trim"], 1.0))            # lower rim
        if d == "up":
            fill(x + 1, y + 1, max(1, w - 2), max(1, h - 2), shade(PAL["leather_lt"], 1.04))
            put(x + 1, y + 1, shade(PAL["bone"], 1.0))
            put(x + w - 2, y + h - 2, shade(PAL["bone"], 1.0))
    elif cube == "spear":
        if d in ("north", "south"):
            for j in range(3, h - 3, 8):
                fill(x, y + j, w, 1, shade(PAL["trim"], 1.0))       # binding
            fill(x, y + h // 2 - 1, w, 3, shade(PAL["leather_lt"], 1.0))
    elif cube == "spear_tip":
        fill(x, y, 1, h, shade(PAL["bone"], 0.9))
        fill(x + w - 1, y, 1, h, shade(PAL["bone"], 0.86))
        if d in ("north", "south"):
            fill(x + 1, y + 1, max(1, w - 2), 1, shade(PAL["bone"], 1.06))
            fill(x + w // 2, y, max(1, w // 2), 2, shade(PAL["bone"], 0.96))
    elif cube == "shield":
        if d in ("north", "south"):
            fill(x, y, 1, h, shade(PAL["bone"], 0.95))              # rim
            fill(x + w - 1, y, 1, h, shade(PAL["bone"], 0.9))
            fill(x + 1, y, w - 2, 1, shade(PAL["bone"], 0.95))
            fill(x + 1, y + h - 1, w - 2, 1, shade(PAL["bone"], 0.9))
            fill(x + w // 2 - 1, y + h // 2 - 1, 3, 3, shade(PAL["jade"], 1.05))  # boss
            put(x + w // 2, y + h // 2, shade(PAL["jade"], 1.16))

img.save(out_path)
print("wrote", out_path)
