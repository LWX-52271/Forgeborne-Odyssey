# -*- coding: utf-8 -*-
"""生成焙烧堆的物料叠加模型与贴图（M1 收尾）。

焙烧堆本体（roasting_pile / _hot / _done）由手工维护，本脚本只负责：
  * textures/block/roasting_pile_ore.png        生矿（深灰绿带金属亮点）
  * models/block/roasting_pile_ore_raw_1..4     生矿堆，按份数四级
  * models/block/roasting_pile_ore_roasted_1..4 焙砂堆（复用熔炼炉 concentrate 贴图）
  * blockstates/roasting_pile.json              改成 multipart（本体 + 物料叠加）
"""
import json
import math
import os

from PIL import Image, ImageDraw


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
MDL = os.path.join(ASSETS, "models", "block")
BS = os.path.join(ASSETS, "blockstates")


def rnd(i):
    x = (i * 1103515245 + 12345) & 0x7FFFFFFF
    return (x >> 8) & 0xFF


def clamp(v):
    return max(0, min(255, int(v)))


def noise(img, amount, seed):
    px = img.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            n = (rnd(seed + x * 31 + y * 977) % (amount * 2 + 1)) - amount
            px[x, y] = (clamp(r + n), clamp(g + n), clamp(b + n), a)
    return img


def ore_texture():
    """生矿碎块：暗灰褐底，夹铜黄与青灰的矿点。"""
    img = Image.new("RGBA", (16, 16), (92, 86, 78, 255))
    px = img.load()
    for y in range(16):
        for x in range(16):
            v = (rnd(x * 71 + y * 331) % 30) - 12
            px[x, y] = (clamp(96 + v), clamp(90 + v), clamp(80 + v), 255)
    noise(img, 13, 23)
    d = ImageDraw.Draw(img)
    for i in range(22):
        x = rnd(i * 53 + 3) % 16
        y = rnd(i * 91 + 7) % 16
        r = i % 4
        if r == 0:
            d.point((x, y), fill=(196, 156, 66, 255))
            if x + 1 < 16:
                d.point((x + 1, y), fill=(150, 116, 44, 255))
        elif r == 1:
            d.point((x, y), fill=(150, 128, 78, 255))
        elif r == 2:
            d.point((x, y), fill=(72, 66, 58, 255))
        else:
            d.point((x, y), fill=(132, 120, 96, 255))
    img.save(os.path.join(TEX, "roasting_pile_ore.png"))


def roasted_texture():
    """焙砂：烧结过的灰褐色碎块，夹砖红与暗黑的氧化色。"""
    img = Image.new("RGBA", (16, 16), (118, 106, 96, 255))
    px = img.load()
    for y in range(16):
        for x in range(16):
            v = (rnd(x * 59 + y * 271) % 34) - 16
            px[x, y] = (clamp(122 + v), clamp(108 + v), clamp(96 + v), 255)
    noise(img, 14, 71)
    d = ImageDraw.Draw(img)
    for i in range(20):
        x = rnd(i * 47 + 9) % 16
        y = rnd(i * 83 + 13) % 16
        r = i % 5
        if r == 0:
            d.point((x, y), fill=(146, 82, 58, 255))
        elif r == 1:
            d.point((x, y), fill=(66, 58, 52, 255))
        elif r == 2:
            d.point((x, y), fill=(160, 148, 130, 255))
        else:
            d.point((x, y), fill=(96, 86, 74, 255))
    img.save(os.path.join(TEX, "roasting_pile_roasted.png"))


def face_uv(f, t, face):
    dx = t[0] - f[0]
    dy = t[1] - f[1]
    dz = t[2] - f[2]
    if face in ("north", "south"):
        return [0, 0, dx, dy]
    if face in ("east", "west"):
        return [0, 0, dz, dy]
    return [0, 0, dx, dz]


def box(f, t, tex):
    faces = {}
    for face in ("north", "south", "east", "west", "up", "down"):
        uv = face_uv(f, t, face)
        if uv[2] <= 0 or uv[3] <= 0:
            continue
        faces[face] = {"uv": [round(v, 3) for v in uv], "texture": tex}
    return {"from": [round(v, 3) for v in f], "to": [round(v, 3) for v in t], "faces": faces}


def heap(level, texture_key):
    """在土堆顶上撒一堆矿石碎块：份数越多越大越密，但始终是一块块碎料，不是一整坨。"""
    els = []
    lumps = [0, 6, 11, 16, 22][level]
    radius = [0.0, 2.6, 3.0, 3.4, 3.7][level]
    for i in range(lumps):
        ang = (i * 2.399963)  # 黄金角散布，看起来不规整
        dist = radius * (0.35 + 0.65 * ((i * 37 % 11) / 10.0))
        cx = 8.0 + math.cos(ang) * dist
        cz = 8.0 + math.sin(ang) * dist
        w = 1.3 + (rnd(i * 13 + 3) % 8) / 10.0
        h = 0.55 + (rnd(i * 29 + 7) % 7) / 10.0 + (0.35 if i % 3 == 0 else 0.0)
        # 外圈的小块贴在堆坡上，中心的一层压一层
        y0 = 7.7 + (0.0 if dist > radius * 0.8 else 0.35 * ((i % 4) / 3.0))
        els.append(box((cx - w / 2, y0, cz - w / 2), (cx + w / 2, y0 + h, cz + w / 2), texture_key))
        # 中间叠一层，堆出厚度
        if dist < radius * 0.55 and i % 4 == 0:
            s2 = w * 0.75
            els.append(box((cx - s2 / 2, y0 + h, cz - s2 / 2),
                           (cx + s2 / 2, y0 + h + 0.7, cz + s2 / 2), texture_key))
        # 少量碎屑
        if i % 2 == 0:
            d = 0.5
            els.append(box((cx + w / 2 - 0.2, y0, cz - d / 2),
                           (cx + w / 2 + 0.5, y0 + 0.4, cz + d / 2), texture_key))
    return els


def dump_model(name, elements, textures):
    data = {"textures": textures, "elements": elements}
    path = os.path.join(MDL, name + ".json")
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(data, fh, indent="\t")
        fh.write("\n")


def blockstate():
    base = [
        ({"done": "false", "lit": "false"}, "roasting_pile"),
        ({"done": "false", "lit": "true"}, "roasting_pile_hot"),
        ({"done": "true"}, "roasting_pile_done"),
    ]
    parts = []
    for when, model in base:
        parts.append({"when": when, "apply": {"model": "forgeborneodyssey:block/" + model}})
    for lv in range(1, 5):
        parts.append({"when": {"ore": str(lv), "done": "false"},
                      "apply": {"model": "forgeborneodyssey:block/roasting_pile_ore_raw_%d" % lv}})
    for lv in range(1, 5):
        parts.append({"when": {"ore": str(lv), "done": "true"},
                      "apply": {"model": "forgeborneodyssey:block/roasting_pile_ore_roasted_%d" % lv}})
    with open(os.path.join(BS, "roasting_pile.json"), "w", encoding="utf-8") as fh:
        json.dump({"multipart": parts}, fh, indent=2)
        fh.write("\n")


def main():
    ore_texture()

    roasted_texture()

    raw_tex = {"ore": "forgeborneodyssey:block/roasting_pile_ore"}
    roasted_tex = {"ore": "forgeborneodyssey:block/roasting_pile_roasted"}
    for lv in range(1, 5):
        dump_model("roasting_pile_ore_raw_%d" % lv, heap(lv, "#ore"), raw_tex)
        dump_model("roasting_pile_ore_roasted_%d" % lv, heap(lv, "#ore"), roasted_tex)

    blockstate()
    print("done")


if __name__ == "__main__":
    main()
