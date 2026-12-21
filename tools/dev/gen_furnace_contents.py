# -*- coding: utf-8 -*-
"""生成熔炼炉「炉内可见内容」的贴图与模型：木炭堆、炉膛里的铜焙砂、坩埚里的焙砂与熔剂。

模型都是叠加件（multipart overlay），只画内容物本身，不带炉体。
"""
import json
import os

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


def noise(img, amount, seed):
    px = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            n = (rnd(x * 73 + y * 911 + seed) % (amount * 2 + 1)) - amount
            r, g, b, a = px[x, y]
            px[x, y] = (clamp(r + n), clamp(g + n), clamp(b + n), a)


def concentrate():
    """铜焙砂：氧化焙烧后的深灰绿砂粒，夹孔雀石绿的铜锈点。"""
    img = Image.new("RGBA", (16, 16), (86, 84, 74, 255))
    px = img.load()
    for i in range(70):
        x = rnd(i * 13 + 1) % 16
        y = rnd(i * 29 + 7) % 16
        v = 60 + (rnd(i * 7 + 3) % 60)
        g = v * 0.96
        b = v * 0.82
        px[x, y] = (clamp(v), clamp(g), clamp(b), 255)
    for i in range(12):
        x = rnd(i * 41 + 5) % 16
        y = rnd(i * 17 + 11) % 16
        px[x, y] = (clamp(84 + rnd(i) % 40), clamp(126 + rnd(i * 3) % 46), clamp(96 + rnd(i * 5) % 40), 255)
    noise(img, 8, 41)
    img.save(os.path.join(TEX, "smelting_furnace_concentrate.png"))


def flux():
    """熔剂：生石灰/河砂，偏白偏黄的粗砂。"""
    img = Image.new("RGBA", (16, 16), (198, 190, 172, 255))
    px = img.load()
    for i in range(90):
        x = rnd(i * 19 + 2) % 16
        y = rnd(i * 31 + 9) % 16
        v = 176 + (rnd(i * 5 + 1) % 58)
        px[x, y] = (clamp(v), clamp(v - 4), clamp(v - 16), 255)
    for i in range(6):
        x = rnd(i * 53 + 3) % 16
        y = rnd(i * 23 + 13) % 16
        px[x, y] = (clamp(150), clamp(146), clamp(134), 255)
    noise(img, 6, 77)
    img.save(os.path.join(TEX, "smelting_furnace_flux.png"))


def charcoal():
    """木炭块：黑灰带棱，边缘有灰白焦痕。"""
    img = Image.new("RGBA", (16, 16), (28, 26, 24, 255))
    px = img.load()
    for i in range(60):
        x = rnd(i * 11 + 4) % 16
        y = rnd(i * 37 + 6) % 16
        v = 20 + (rnd(i * 3 + 2) % 40)
        px[x, y] = (clamp(v), clamp(v - 1), clamp(v - 3), 255)
    for i in range(22):
        x = rnd(i * 61 + 8) % 16
        y = rnd(i * 43 + 12) % 16
        v = 74 + (rnd(i * 9) % 46)
        px[x, y] = (clamp(v), clamp(v - 3), clamp(v - 6), 255)
    noise(img, 5, 13)
    img.save(os.path.join(TEX, "smelting_furnace_charcoal.png"))


def box(f, t, tex, faces=None):
    faces = faces or ["north", "south", "east", "west", "up", "down"]
    return {
        "from": [round(v, 2) for v in f],
        "to": [round(v, 2) for v in t],
        "faces": {k: {"texture": "#" + tex} for k in faces},
    }


def model(name, elements, textures):
    data = {"textures": textures, "elements": elements}
    with open(os.path.join(MODELS, name + ".json"), "w", encoding="utf-8") as fh:
        json.dump(data, fh, ensure_ascii=False, indent=2)
        fh.write("\n")


def charcoal_pile(level):
    """炉膛前的木炭堆：level 越大块数越多。"""
    spots = [
        (6.0, 4.0, 1.7), (8.6, 5.6, 1.6), (6.4, 7.2, 1.5),
        (9.2, 3.8, 1.4), (7.6, 6.4, 1.3), (5.6, 6.0, 1.2),
        (9.6, 7.0, 1.2), (7.0, 3.6, 1.1),
    ]
    n = [0, 3, 5, 7, 8][level]
    els = []
    for i in range(n):
        x, z, s = spots[i]
        h = 1.0 + (rnd(i * 17 + 3) % 12) / 10.0
        els.append(box((x, 3.0, z), (x + s, 3.0 + h, z + s), "charcoal"))
    model("smelting_furnace_charcoal_%d" % level, els,
          {"charcoal": "forgeborneodyssey:block/smelting_furnace_charcoal",
           "particle": "forgeborneodyssey:block/smelting_furnace_charcoal"})


def ore_heap(prefix, level, y0, xr, zr, top):
    """焙砂堆：level 1-4 逐级变高、变宽。"""
    k = (level - 1) / 3.0
    h = 0.45 + 0.55 * k
    w = 1.2 + 1.0 * k
    x0, x1, z0, z1 = xr[0], xr[1], zr[0], zr[1]
    cx, cz = (x0 + x1) / 2.0, (z0 + z1) / 2.0
    els = [
        box((x0 + 0.4, y0, z0 + 0.4), (x1 - 0.4, y0 + h * top, z1 - 0.4), "concentrate"),
        box((cx - w / 2, y0, cz - w / 2), (cx + w / 2, y0 + h * top * 1.35, cz + w / 2), "concentrate"),
    ]
    model(prefix + "_%d" % level, els,
          {"concentrate": "forgeborneodyssey:block/smelting_furnace_concentrate",
           "particle": "forgeborneodyssey:block/smelting_furnace_concentrate"})


def flux_heap(level, y0, xr, zr):
    """熔剂：不是铺满一层，而是几撮白灰撒在焙砂堆上（能看见底下的铜焙砂）。"""
    spots = [(6.7, 14.45, 6.7), (8.3, 14.55, 7.1), (7.4, 14.6, 8.4), (9.0, 14.4, 8.7)]
    n = [0, 2, 4][level]
    els = []
    for i in range(n):
        x, y, z = spots[i]
        s_ = 1.1 + (rnd(i * 23 + 5) % 5) / 10.0
        els.append(box((x, y, z), (x + s_, y + 0.22, z + s_), "flux"))
    model("smelting_furnace_flux_pot_%d" % level, els,
          {"flux": "forgeborneodyssey:block/smelting_furnace_flux",
           "particle": "forgeborneodyssey:block/smelting_furnace_flux"})


def blockstate():
    path = os.path.join(ASSETS, "blockstates", "smelting_furnace.json")
    data = json.load(open(path, encoding="utf-8"))
    parts = [p for p in data["multipart"]
             if p.get("when", {}).get("charcoal") is None
             and p.get("when", {}).get("ore") is None
             and p.get("when", {}).get("flux") is None]
    for lv in range(1, 5):
        parts.append({"when": {"charcoal": str(lv)},
                      "apply": {"model": "forgeborneodyssey:block/smelting_furnace_charcoal_%d" % lv}})
    for lv in range(1, 5):
        parts.append({"when": {"ore": str(lv), "crucible": "true"},
                      "apply": {"model": "forgeborneodyssey:block/smelting_furnace_ore_pot_%d" % lv}})
    for lv in range(1, 3):
        parts.append({"when": {"ore": str(lv), "crucible": "false"},
                      "apply": {"model": "forgeborneodyssey:block/smelting_furnace_ore_floor_%d" % lv}})
    for lv in range(1, 3):
        parts.append({"when": {"flux": str(lv), "crucible": "true"},
                      "apply": {"model": "forgeborneodyssey:block/smelting_furnace_flux_pot_%d" % lv}})
    data["multipart"] = parts
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(data, fh, ensure_ascii=False, indent=2)
        fh.write("\n")


if __name__ == "__main__":
    concentrate()
    flux()
    charcoal()
    for lv in range(1, 5):
        charcoal_pile(lv)
        ore_heap("smelting_furnace_ore_pot", lv, 13.1, (6.4, 9.6), (6.4, 9.6), 1.02)
    for lv in range(1, 3):
        ore_heap("smelting_furnace_ore_floor", lv, 3.0, (6.6, 9.4), (3.8, 6.4), 1.1)
        flux_heap(lv, 14.42, (6.6, 9.4), (6.6, 9.4))
    blockstate()
    print("done")
