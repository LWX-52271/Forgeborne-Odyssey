# -*- coding: utf-8 -*-
"""生成熔炼炉（M2）的多段式模型与贴图，风格对齐焦油窑/竖穴升焰窑。"""
import json
import os
import math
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
ROOT = ASSETS
TEX = os.path.join(ROOT, "textures", "block")
MDL = os.path.join(ROOT, "models", "block")
BS = os.path.join(ROOT, "blockstates")

rng_seed = 7


def rnd(i):
    # 简易确定性噪声
    x = (i * 1103515245 + 12345) & 0x7FFFFFFF
    return (x >> 8) & 0xFF


def clamp(v):
    return max(0, min(255, int(v)))


def noise(img, amount, seed):
    px = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            n = (rnd(seed + x * 31 + y * 977) % (amount * 2 + 1)) - amount
            px[x, y] = (clamp(r + n), clamp(g + n), clamp(b + n), a)
    return img


def mud_body():
    img = Image.new("RGBA", (16, 16), (152, 112, 84, 255))
    d = ImageDraw.Draw(img)
    for row in range(4):
        y0 = row * 4
        # 砖缝
        d.line([(0, y0), (15, y0)], fill=(120, 86, 62, 255))
        d.line([(0, y0 + 3), (15, y0 + 3)], fill=(168, 128, 98, 255))
        off = 0 if row % 2 == 0 else 4
        for x in range(-1, 5):
            xx = x * 8 + off
            d.line([(xx, y0 + 1), (xx, y0 + 2)], fill=(118, 84, 60, 255))
    noise(img, 7, 3)
    # 下部熏黑
    px = img.load()
    for y in range(16):
        for x in range(16):
            if y >= 11:
                f = (y - 10) / 6.0
                r, g, b, a = px[x, y]
                px[x, y] = (clamp(r * (1 - 0.45 * f)), clamp(g * (1 - 0.45 * f)), clamp(b * (1 - 0.4 * f)), a)
    # 裂纹
    d.line([(3, 5), (4, 8), (3, 10)], fill=(96, 68, 48, 255))
    d.line([(12, 2), (11, 5)], fill=(96, 68, 48, 255))
    img.save(os.path.join(TEX, "smelting_furnace_mud.png"))


def ash_base():
    img = Image.new("RGBA", (16, 16), (104, 96, 90, 255))
    d = ImageDraw.Draw(img)
    for i in range(28):
        x = rnd(i * 3) % 16
        y = rnd(i * 7 + 5) % 16
        v = 70 + (rnd(i * 11) % 50)
        d.point((x, y), fill=(v, v - 6, v - 10, 255))
    noise(img, 9, 41)
    img.save(os.path.join(TEX, "smelting_furnace_ash.png"))


def soot():
    img = Image.new("RGBA", (16, 16), (34, 27, 23, 255))
    noise(img, 10, 91)
    d = ImageDraw.Draw(img)
    for i in range(10):
        d.point((rnd(i * 13) % 16, rnd(i * 17) % 16), fill=(48, 40, 34, 255))
    img.save(os.path.join(TEX, "smelting_furnace_soot.png"))


GLOW = [
    ((96, 26, 12), (168, 55, 18)),
    ((150, 46, 12), (232, 100, 22)),
    ((196, 88, 20), (252, 168, 44)),
    ((236, 156, 56), (255, 246, 196)),
]


def glow(i):
    lo, hi = GLOW[i]
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            # 中间亮，四周暗；越靠下越亮
            cx = abs(x - 7.5) / 8.0
            cy = y / 15.0
            t = (1.0 - cx * 0.75) * (0.35 + 0.65 * cy)
            t = max(0.0, min(1.0, t))
            if y < 3:
                t *= 0.55 + y * 0.15
            n = (rnd(x * 41 + y * 731 + i * 97) % 21) - 10
            r = lo[0] + (hi[0] - lo[0]) * t + n
            g = lo[1] + (hi[1] - lo[1]) * t + n
            b = lo[2] + (hi[2] - lo[2]) * t + n
            px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
    img.save(os.path.join(TEX, "smelting_furnace_glow_%d.png" % i))


FRAMES = 6
FLAME_COLORS = [
    ((92, 22, 6), (240, 150, 40)),
    ((132, 34, 8), (255, 186, 72)),
    ((180, 66, 14), (255, 226, 130)),
    ((224, 128, 44), (255, 250, 214)),
]



def flame_frame(i, frame):
    """一帧火焰：宽底、锯齿顶、亮黄核心 + 橙红外缘，参考原版 fire_0 的块状结构。"""
    edge, core = FLAME_COLORS[i]
    hot = (255, 246, 196)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    ph = frame * 1.15
    # 每一列的火高（底部贴地），中间最高，两侧渐低，再叠噪声做锯齿
    heights = {}
    for x in range(1, 15):
        base = 13.6 - abs(x - 7.5) * 1.25
        wob = math.sin(ph + x * 1.3) * 1.4 + math.sin(ph * 2.1 + x * 0.6) * 0.8
        n = (rnd(x * 131 + frame * 617 + i * 37) % 5) - 2
        heights[x] = max(2.0, base + wob + n * 0.6)
    for x in range(1, 15):
        hh = heights[x]
        top = int(round(16 - min(15, hh)))
        for y in range(max(0, top), 16):
            t = (15 - y) / max(1.0, hh)          # 0=底部 1=火尖
            side = abs(x - 7.5) / 7.5            # 越靠边越暗
            k = max(0.0, 1.0 - side * 0.85) * (1.0 - t * 0.55)
            n2 = (rnd(x * 17 + y * 313 + frame * 977 + i * 53) % 15) - 7
            r = edge[0] + (core[0] - edge[0]) * k + n2
            g = edge[1] + (core[1] - edge[1]) * k + n2
            b = edge[2] + (core[2] - edge[2]) * k + n2
            if k > 0.62 and t < 0.55:
                r, g, b = hot
            a = 255
            if t > 0.82:
                a = 150 if (rnd(x * 7 + y * 19 + frame) % 3) else 255
            px[x, y] = (clamp(r), clamp(g), clamp(b), a)
    return img


def flame(i):
    """竖直排列 6 帧，配合 .mcmeta 做闪烁动画。"""
    strip = Image.new("RGBA", (16, 16 * FRAMES), (0, 0, 0, 0))
    for f in range(FRAMES):
        strip.paste(flame_frame(i, f), (0, f * 16))
    strip.save(os.path.join(TEX, "smelting_furnace_flame_%d.png" % i))
    meta = {"animation": {"frametime": 2, "interpolate": False,
                          "frames": [0, 1, 2, 3, 4, 5, 4, 3, 2, 1]}}
    with open(os.path.join(TEX, "smelting_furnace_flame_%d.png.mcmeta" % i), "w", encoding="utf-8") as f:
        json.dump(meta, f, indent=2)


def bowl():
    img = Image.new("RGBA", (16, 16), (116, 112, 106, 255))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 2], fill=(136, 132, 126, 255))
    d.rectangle([0, 3, 15, 15], fill=(104, 100, 94, 255))
    d.rectangle([3, 5, 12, 14], fill=(58, 54, 50, 255))
    d.rectangle([4, 6, 11, 13], fill=(70, 64, 58, 255))
    d.point((2, 8), fill=(140, 136, 128, 255))
    d.point((13, 11), fill=(96, 92, 86, 255))
    noise(img, 5, 17)
    img.save(os.path.join(TEX, "smelting_furnace_bowl.png"))


# ---------------------------------------------------------------- 模型

def face_uv(face, frm, to, off=(0, 0)):
    dx = to[0] - frm[0]
    dy = to[1] - frm[1]
    dz = to[2] - frm[2]
    if face in ("north", "south"):
        w, h = dx, dy
    elif face in ("east", "west"):
        w, h = dz, dy
    else:
        w, h = dx, dz
    return [off[0], off[1], off[0] + w, off[1] + h]


def box(frm, to, tex, faces=("north", "east", "south", "west", "up", "down"), uv=None, cull=None):
    """uv=None 时按面的真实尺寸做 1:1 UV（16px 贴图不拉伸）；给 uv 则整张铺满（用于火苗/火光这类画好的精灵）。"""
    el = {"from": list(frm), "to": list(to), "faces": {}}
    for f in faces:
        face = {"texture": "#" + tex}
        face["uv"] = list(uv) if uv is not None else face_uv(f, frm, to)
        if cull:
            face["cullface"] = cull
        el["faces"][f] = face
    return el


def sprite(frm, to, tex, faces):
    """整张铺满的平面（画好的火焰/光晕）。"""
    return box(frm, to, tex, faces=faces, uv=(0, 0, 16, 16))


def body_elements():
    els = []
    # 炉基
    els.append(box((0, 0, 0), (16, 2, 16), "ash"))
    # 炉身四壁（正面留炉口：宽 6、高 5）
    els.append(box((0, 2, 0), (5, 12, 3), "mud"))       # 正-左
    els.append(box((11, 2, 0), (16, 12, 3), "mud"))     # 正-右
    els.append(box((5, 7, 0), (11, 12, 3), "mud"))      # 炉口上沿
    els.append(box((0, 2, 13), (16, 12, 16), "mud"))    # 后壁
    els.append(box((0, 2, 3), (3, 12, 13), "mud"))      # 左壁
    # 右壁：在 y6–8、z6–10 处真开一个鼓风孔（分成四段，避免与墙面共面闪烁）
    els.append(box((13, 2, 3), (16, 6, 13), "mud"))     # 右壁-下
    els.append(box((13, 8, 3), (16, 12, 13), "mud"))    # 右壁-上
    els.append(box((13, 6, 3), (16, 8, 6), "mud"))      # 鼓风孔-前
    els.append(box((13, 6, 10), (16, 8, 13), "mud"))    # 鼓风孔-后
    # 炉口下沿的台
    els.append(box((5, 2, 0), (11, 3, 3), "mud"))

    # 炉膛：中间留 6×6×7 的火膛，其余用熏黑的土填实（这样从上面看是个实心炉子，不是一个空盆）
    els.append(box((3, 2, 3), (13, 3, 13), "soot"))     # 膛底
    els.append(box((3, 3, 3), (5, 10, 13), "soot"))     # 左填料
    els.append(box((11, 3, 3), (13, 10, 13), "soot"))   # 右填料
    els.append(box((5, 3, 11), (11, 10, 13), "soot"))   # 后填料
    # 火膛上方的封顶（中间留 6×6 的烟口）
    els.append(box((3, 10, 3), (13, 12, 5), "soot"))
    els.append(box((3, 10, 11), (13, 12, 13), "soot"))
    els.append(box((3, 10, 5), (5, 12, 11), "soot"))
    els.append(box((11, 10, 5), (13, 12, 11), "soot"))

    # 顶沿（中间留 6×6 的炉口）
    els.append(box((0, 12, 0), (16, 14, 5), "mud"))
    els.append(box((0, 12, 11), (16, 14, 16), "mud"))
    els.append(box((0, 12, 5), (5, 14, 11), "mud"))
    els.append(box((11, 12, 5), (16, 14, 11), "mud"))
    # 鼓风孔是通的：孔内看到的深色面来自 x=13 的炉衬填料，这里不再补方块
    return els


def lit_elements(heat):
    els = body_elements()
    # 膛底的火光（从上往下看是炭火）
    els.append(sprite((5.1, 3.02, 5.1), (10.9, 3.05, 10.9), "glow%d" % heat, ("up",)))
    # 从炉口往里看到的火
    els.append(sprite((5.1, 3.1, 10.4), (10.9, 8.2, 10.5), "glow%d" % heat, ("north",)))
    if heat >= 1:
        segs = {1: 2, 2: 3, 3: 4}[heat]
        tex = "flame%d" % heat
        # 火柱由一格一格的板子叠起来（贴图 1:1，不拉伸），每格错开一点位置
        for k in range(segs):
            y0 = 3.3 + k
            y1 = y0 + 1.0
            dx = 0.12 * math.sin(k * 1.7 + heat)
            dz = 0.12 * math.cos(k * 1.3 + heat)
            els.append(sprite((7.2 + dx, y0, 8.0 + dz), (8.2 + dx, y1, 8.0 + dz), tex, ("north", "south")))
            els.append(sprite((7.7 + dz, y0, 7.5 + dx), (7.7 + dz, y1, 8.5 + dx), tex, ("east", "west")))
        # 两侧的矮火，一格高，位置错开
        for (bx, bz, faces) in ((6.0, 6.8, ("north", "south")), (8.7, 6.4, ("east", "west")),
                                (6.4, 9.0, ("north", "south")), (9.0, 8.9, ("east", "west"))):
            els.append(sprite((bx, 3.3, bz), (bx + 1.0, 4.3, bz + 1.0), tex, faces))
        # 火焰是自发光贴图：element 级 shade=false，避免朝向不同被方向性明暗压暗
        for el in els:
            if any(f.get("texture") == "#" + tex for f in el["faces"].values()):
                el["shade"] = False
    return els


def crucible_elements():
    els = []
    els.append(box((5.2, 12, 5.2), (10.8, 13, 10.8), "bowl"))       # 底
    els.append(box((5.2, 13, 5.2), (10.8, 15, 6.2), "bowl"))        # 前壁
    els.append(box((5.2, 13, 9.8), (10.8, 15, 10.8), "bowl"))       # 后壁
    els.append(box((5.2, 13, 6.2), (6.2, 15, 9.8), "bowl"))         # 左壁
    els.append(box((9.8, 13, 6.2), (10.8, 15, 9.8), "bowl"))        # 右壁
    els.append(box((6.3, 12.9, 6.3), (9.7, 12.95, 9.7), "soot", faces=("up",)))
    return els


SCRIPT_MTIME = os.path.getmtime(os.path.abspath(__file__))


def write_json(path, obj):
    """写真 JSON。若目标文件比本脚本还新（说明被手改过），默认跳过，除非 FORCE=1。"""
    if (os.path.exists(path) and os.path.getmtime(path) > SCRIPT_MTIME
            and os.environ.get("FORCE") != "1"):
        print("skip hand-edited:", os.path.basename(path))
        return
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def write_model(name, elements, cutout=True):
    textures = {
        "mud": "forgeborneodyssey:block/smelting_furnace_mud",
        "ash": "forgeborneodyssey:block/smelting_furnace_ash",
        "soot": "forgeborneodyssey:block/smelting_furnace_soot",
        "bowl": "forgeborneodyssey:block/smelting_furnace_bowl",
        "particle": "forgeborneodyssey:block/smelting_furnace_mud",
    }
    for i in range(4):
        textures["glow%d" % i] = "forgeborneodyssey:block/smelting_furnace_glow_%d" % i
        textures["flame%d" % i] = "forgeborneodyssey:block/smelting_furnace_flame_%d" % i
    model = {
        "format_version": "1.9.0",
        "credit": "generated by gen_furnace_visuals.py",
        "textures": textures,
        "elements": elements,
        "ambientocclusion": False,
    }
    if cutout:
        model["render_type"] = "minecraft:cutout"
    write_json(os.path.join(MDL, name + ".json"), model)


def blockstate():
    parts = [{"when": {"lit": "false"}, "apply": {"model": "forgeborneodyssey:block/smelting_furnace"}}]
    for h in range(4):
        parts.append({"when": {"lit": "true", "heat": str(h)},
                      "apply": {"model": "forgeborneodyssey:block/smelting_furnace_lit%d" % h}})
    parts.append({"when": {"crucible": "true"},
                  "apply": {"model": "forgeborneodyssey:block/smelting_furnace_crucible"}})
    # 炉内物料叠加件（炭堆 / 坩埚里的焙砂 / 地上的焙砂 / 熔剂），与 gen_furnace_contents.py 保持一致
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
    # 坩埚里的铜粒（手写模型，见 tools/dev/gen_furnace_prills.py 未启用，模型已直接放在 models/block）
    for lv in range(1, 3):
        parts.append({"when": {"prill": str(lv), "crucible": "true"},
                      "apply": {"model": "forgeborneodyssey:block/smelting_furnace_prills_%d" % lv}})
    # 炉子能定向放置：每个部件按 facing 复制四份并加 y 旋转（北 0 / 东 90 / 南 180 / 西 270）
    facing_y = {"north": 0, "east": 90, "south": 180, "west": 270}
    expanded = []
    for part in parts:
        for facing, deg in facing_y.items():
            when = dict(part["when"])
            when["facing"] = facing
            apply = dict(part["apply"])
            if deg:
                apply["y"] = deg
            expanded.append({"when": when, "apply": apply})

    write_json(os.path.join(BS, "smelting_furnace.json"), {"multipart": expanded})
        f.write(chr(10))



def main():
    mud_body()
    ash_base()
    soot()
    bowl()
    for i in range(4):
        glow(i)
        flame(i)

    write_model("smelting_furnace", body_elements(), cutout=False)
    for h in range(4):
        write_model("smelting_furnace_lit%d" % h, lit_elements(h))
    write_model("smelting_furnace_crucible", crucible_elements())
    blockstate()
    print("done")


main()
