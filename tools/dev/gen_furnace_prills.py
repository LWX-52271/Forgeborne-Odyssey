# -*- coding: utf-8 -*-
"""坩埚里的铜粒：贴图 + 两级叠加模型（prill=1/2）。"""
import json, os
from PIL import Image

def _repo_root(start):
    p = os.path.dirname(os.path.abspath(start))
    while p and not os.path.isdir(os.path.join(p, "src", "main")):
        parent = os.path.dirname(p)
        if parent == p:
            break
        p = parent
    return p

ROOT = _repo_root(__file__)
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey")
TEX = os.path.join(ASSETS, "textures", "block")
MODELS = os.path.join(ASSETS, "models", "block")


def rnd(n):
    x = (n * 2654435761) & 0xFFFFFFFF
    x ^= x >> 13
    x = (x * 1274126177) & 0xFFFFFFFF
    return (x ^ (x >> 16)) & 0x7FFFFFFF


def clamp(v):
    return max(0, min(255, int(v)))


def texture():
    """铜粒：暗底上几颗偏红的铜珠，带一点高光。"""
    img = Image.new("RGBA", (16, 16), (52, 44, 38, 255))
    px = img.load()
    beads = [
        (2, 3, 2.2), (6, 2, 1.7), (10, 4, 2.0), (13, 2, 1.5),
        (1, 7, 1.8), (5, 6, 2.3), (9, 8, 1.9), (13, 6, 2.1),
        (3, 11, 2.0), (7, 11, 2.4), (11, 12, 1.8), (14, 10, 1.6),
        (0, 13, 1.5), (5, 14, 1.7), (9, 14, 1.6),
    ]
    for i in range(16):
        for j in range(16):
            px[i, j] = (clamp(46 + rnd(i * 31 + j * 17) % 14),
                        clamp(40 + rnd(i * 13 + j * 29) % 12),
                        clamp(34 + rnd(i * 7 + j * 41) % 10), 255)
    for bx, by, br in beads:
        for i in range(16):
            for j in range(16):
                d = ((i - bx - 0.5) ** 2 + (j - by - 0.5) ** 2) ** 0.5
                if d <= br:
                    k = 1.0 - d / (br + 0.35)
                    r = 120 + 120 * k
                    g = 62 + 78 * k
                    b = 30 + 34 * k
                    if d < br * 0.45:
                        r += 40; g += 42; b += 26
                    px[i, j] = (clamp(r), clamp(g), clamp(b), 255)
    img.save(os.path.join(TEX, "smelting_furnace_prills.png"))


def box(f, t, tex):
    return {"from": [round(v, 2) for v in f], "to": [round(v, 2) for v in t],
            "faces": {k: {"texture": "#" + tex} for k in ["north", "south", "east", "west", "up", "down"]}}


def model(name, elements):
    data = {"textures": {"prill": "forgeborneodyssey:block/smelting_furnace_prills",
                         "particle": "forgeborneodyssey:block/smelting_furnace_prills"},
            "elements": elements}
    with open(os.path.join(MODELS, name + ".json"), "w", encoding="utf-8") as fh:
        json.dump(data, fh, ensure_ascii=False, indent=2)
        fh.write("\n")


def prills(level):
    """坩埚底的铜粒：每颗做一个小方块，堆在埚底。"""
    spots = [(6.2, 13.15, 6.4), (7.3, 13.15, 6.1), (8.4, 13.15, 6.6), (6.7, 13.15, 7.7),
             (7.9, 13.15, 7.9), (9.0, 13.15, 7.4), (6.9, 13.55, 6.9), (8.1, 13.55, 7.0)]
    n = [0, 4, 8][level]
    els = []
    for i in range(n):
        x, y, z = spots[i]
        s = 0.75 + (rnd(i * 29 + 7) % 4) / 20.0
        els.append(box((x, y, z), (x + s, y + 0.4, z + s), "prill"))
    model("smelting_furnace_prills_%d" % level, els)


if __name__ == "__main__":
    texture()
    prills(1)
    prills(2)
    print("done")
