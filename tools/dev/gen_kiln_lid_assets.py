"""生成窑顶盖的「砖塞窑门」模型 + blockstate。

造型逻辑：窑顶盖上挖一个方洞当窑门口，门口里塞一块**耐火砖**当门——
  brick=1（关）：砖块正好填满方洞，洞口封死；
  brick=0（开）：砖拿走，从上往下能直接看进窑里，也方便夹针伸进去夹坯。
砖是物品（forgeborneodyssey:fired_brick），开时收进背包、关时放回，不占用方块状态存储。

用法：python tools/dev/gen_kiln_lid_assets.py
"""
import copy
import json
import os

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
BLOCK_MODELS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey", "models", "block")
ITEM_MODELS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey", "models", "item")
BLOCKSTATES = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey", "blockstates")
BLOCK_TEXTURES = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey", "textures", "block")

# 盖面石纹（窑体那张）+ 单独画一张砖塞贴图（耐火砖，插在洞里才分得出来）
STONE_TEX = "forgeborneodyssey:block/shuxueshengyanyao"
PLUG_TEX = "forgeborneodyssey:block/kiln_brick_plug"
PLUG_PNG = "kiln_brick_plug.png"

# 三种排烟孔状态 → 对应基础模型
BASE_MODELS = {
    "open": "kiln_lid_open",
    "half": "kiln_lid_half",
    "closed": "kiln_lid_closed",
}

# 窑门口：盖面上挖掉的方洞（x 6..10 / z 2..5，只挖盖面那一层 y 6..8）
NOTCH_X = (6, 10)
NOTCH_Z = (2, 5)
DECK_Y = (6, 8)

# 塞在洞里的那块砖：严丝合缝填满方洞（只靠贴图区分它是砖）
BRICK_BOX = ([6, 6, 2], [10, 8, 5])
PLUG_ORIGIN = [8, 8, 3.5]


FACES = ("north", "east", "south", "west", "up", "down")


def plain_element(box_from, box_to, faces=None):
    """带 uv 的元素：没传 faces 时用整张贴图的默认 uv"""
    if faces is None:
        faces = {face: {"texture": "#0", "uv": [0, 0, 16, 16]} for face in FACES}
    return {
        "from": list(box_from),
        "to": list(box_to),
        "faces": copy.deepcopy(faces),
    }


def project_uv(box_from, box_to):
    """平面投影 uv：和原版模型一致，uv 直接用方块坐标（1 px = 1 格），
    所有面只采贴图里自己那块区域，跨元素连续、不会把整张贴图压到每个面上。"""
    x0, y0, z0 = box_from
    x1, y1, z1 = box_to
    v_top, v_bottom = 16.0 - y1, 16.0 - y0
    return {
        "up": [x0, z0, x1, z1],
        "down": [x0, z0, x1, z1],
        "north": [16.0 - x1, v_top, 16.0 - x0, v_bottom],
        "south": [x0, v_top, x1, v_bottom],
        "east": [z0, v_top, z1, v_bottom],
        "west": [16.0 - z1, v_top, 16.0 - z0, v_bottom],
    }


def faces_with_uv(element, box_from, box_to):
    """沿用原元素用的贴图，但 uv 换成子盒自己的投影 uv（1 px = 1 格）"""
    uv = project_uv(box_from, box_to)
    return {name: {"texture": face.get("texture", "#0"), "uv": uv[name]}
            for name, face in element.get("faces", {}).items()}


def clip_against_notch(element):
    """把和窑门口重叠的盖面元素切成门口四周的几块，返回若干元素"""
    x0, y0, z0 = element["from"]
    x1, y1, z1 = element["to"]

    # 只处理盖面那一层、且没有非零旋转的元素；其余原样保留
    rotation = element.get("rotation")
    if rotation and rotation.get("angle"):
        return [element]
    if y1 <= DECK_Y[0] or y0 >= DECK_Y[1]:
        return [element]

    nx0, nx1 = NOTCH_X
    nz0, nz1 = NOTCH_Z
    ox0, ox1 = max(x0, nx0), min(x1, nx1)
    oz0, oz1 = max(z0, nz0), min(z1, nz1)
    if ox0 >= ox1 or oz0 >= oz1:
        return [element]

    pieces = [
        ([x0, y0, z0], [ox0, y1, z1]),          # 门框左侧
        ([ox1, y0, z0], [x1, y1, z1]),          # 门框右侧
        ([ox0, y0, z0], [ox1, y1, oz0]),        # 门框前侧
        ([ox0, y0, oz1], [ox1, y1, z1]),        # 门框后侧
    ]
    out = []
    for p_from, p_to in pieces:
        if p_from[0] < p_to[0] and p_from[1] < p_to[1] and p_from[2] < p_to[2]:
            out.append(plain_element(p_from, p_to, faces_with_uv(element, p_from, p_to)))
    return out


def build_model(base_name, brick):
    path = os.path.join(BLOCK_MODELS, base_name + ".json")
    with open(path, encoding="utf-8") as f:
        model = json.load(f)

    elements = []
    for element in model["elements"]:
        elements.extend(clip_against_notch(element))
    if brick:
        # 砖也用投影 uv（1 px = 1 格），单面不压缩整张贴图
        uv = project_uv(*brick)
        elements.append(plain_element(*brick, faces={name: {"texture": "#brick", "uv": uv[name]}
                                                     for name in FACES}))

    return {
        "textures": {"0": STONE_TEX, "brick": PLUG_TEX, "particle": STONE_TEX},
        "elements": elements,
    }


def write_bbmodel(model, name, path, brick_box):
    """额外导出一份 Blockbench 工程（.bbmodel），方便在 Blockbench 里直接改形状。

    砖块命名为 plug_brick，改完在 Blockbench 里
    「File → Export → Java Block/Item Model」就能得到可直接用的原版 JSON。
    """
    import uuid

    elements = []
    # 最后一个元素就是砖块（build_model 里 append 在末尾），下面单独命名为
    # plug_brick，这里跳过以免出现两层重合的立方体
    for index, element in enumerate(model["elements"][:-1]):
        uv = project_uv(element["from"], element["to"])
        cube = {
            "name": "element_%02d" % index,
            "from": element["from"],
            "to": element["to"],
            "autouv": 0,
            "color": 0,
            "origin": [0, 0, 0],
            "faces": {face: {"uv": uv[face], "texture": 0}
                      for face in ("north", "east", "south", "west", "up", "down")},
            "type": "cube",
            "uuid": str(uuid.uuid4()),
        }
        if element.get("rotation"):
            cube["rotation"] = element["rotation"]
        elements.append(cube)

    box_from, box_to = brick_box
    brick_uv = project_uv(box_from, box_to)
    elements.append({
        "name": "plug_brick",
        "from": list(box_from),
        "to": list(box_to),
        "autouv": 0,
        "color": 5,
        "origin": PLUG_ORIGIN,
        "faces": {face: {"uv": brick_uv[face], "texture": 1}
                  for face in ("north", "east", "south", "west", "up", "down")},
        "type": "cube",
        "uuid": str(uuid.uuid4()),
    })

    bbmodel = {
        "meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
        "name": name,
        "model_identifier": "",
        "resolution": {"width": 16, "height": 16},
        "elements": elements,
        "outliner": [cube["uuid"] for cube in elements],
        "textures": [{
            "path": "",
            "name": "shuxueshengyanyao.png",
            "folder": "block",
            "namespace": "forgeborneodyssey",
            "id": "0",
            "particle": True,
            "mode": "bitmap",
            "saved": False,
            "source": data_url("shuxueshengyanyao.png"),
            "uuid": str(uuid.uuid4()),
        }, {
            "path": "",
            "name": PLUG_PNG,
            "folder": "block",
            "namespace": "forgeborneodyssey",
            "id": "1",
            "particle": False,
            "mode": "bitmap",
            "saved": False,
            "source": data_url(PLUG_PNG),
            "uuid": str(uuid.uuid4()),
        }],
    }
    with open(path, "w", encoding="utf-8") as f:
        json.dump(bbmodel, f, ensure_ascii=False, indent=2)
    print("wrote", path)


def data_url(png_name):
    """把贴图弄成 base64 data URL：写进 .bbmodel 的 source 字段，
    否则重新打开工程时 Blockbench 找不到图片，整个模型显示成一片白"""
    import base64

    with open(os.path.join(BLOCK_TEXTURES, png_name), "rb") as f:
        return "data:image/png;base64," + base64.b64encode(f.read()).decode("ascii")


def write_plug_texture():
    """画 16x16 耐火砖贴图：整张做成均匀的土红麻面。

    砖的 uv 是投影的，实际只会采样其中 4x3 / 3x2 的一小块，
    所以不能画边框、高光行这类固定位置的元素（截一半很难看），
    要保证任意位置裁一小块都像碎陶/红砖。
    """
    import random

    from PIL import Image, ImageDraw

    rng = random.Random(20261117)
    img = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(img)
    for y in range(16):
        for x in range(16):
            # 两个方向略不同的暗斑，避开明显的大块明暗
            noise = rng.choice((-10, -6, -3, 0, 0, 0, 3, 5, 8))
            base = (172 + noise, 88 + noise, 58 + noise // 2)
            d.point((x, y), fill=base + (255,))
    # 少量更深的颗粒（烧结焦斑），分布均匀，裁任意小块都碰得到一两个
    for pos in ((2, 3), (7, 1), (12, 5), (4, 9), (10, 11), (14, 14), (1, 13), (6, 6), (9, 8)):
        d.point(pos, fill=(138, 66, 42, 255))
    # 几粒更亮的（石英/未烧透），避开右边和底边太密的地方
    for pos in ((3, 2), (8, 4), (13, 8), (5, 12), (11, 2)):
        d.point(pos, fill=(192, 106, 72, 255))
    out = os.path.join(BLOCK_TEXTURES, PLUG_PNG)
    img.save(out)
    img.resize((16 * 8, 16 * 8), Image.NEAREST).save(os.path.join(ROOT, "tools", "dev", "_plug_preview.png"))
    print("wrote", out)


def write_item_model():
    """物品形态（手持/物品栏）：不带 display 的话就会是一整块顶到镜头的巨无霸"""
    model = {
        "parent": "forgeborneodyssey:block/kiln_lid_brick_out_open",
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
            "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.35, 0.35, 0.35]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.35, 0.35, 0.35]},
        },
    }
    out = os.path.join(ITEM_MODELS, "kiln_lid.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False, indent=2)
    print("wrote", out)


def main():
    write_plug_texture()
    written = {}
    for key, base in BASE_MODELS.items():
        for tag, brick in (("in", BRICK_BOX), ("out", None)):
            name = "kiln_lid_brick_" + tag + "_" + key
            out = os.path.join(BLOCK_MODELS, name + ".json")
            with open(out, "w", encoding="utf-8") as f:
                json.dump(build_model(base, brick), f, ensure_ascii=False, indent="\t")
            written[(tag, key)] = name
            print("wrote", out)

    variants = {}
    for facing, rot in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for hole, key in ((0, "open"), (1, "half"), (2, "closed")):
            for brick in (0, 1):
                name = written[("in" if brick else "out", key)]
                entry = {"model": "forgeborneodyssey:block/" + name}
                if rot:
                    entry["y"] = rot
                variants[f"facing={facing},brick={brick},smoke_hole={hole}"] = entry

    out = os.path.join(BLOCKSTATES, "kiln_lid.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump({"variants": variants}, f, ensure_ascii=False, indent=2)
    print("wrote", out, len(variants), "variants")

    # 顺手导出一份 Blockbench 工程（用 smoke_hole 全开那版，能看见中间的气孔）
    bbmodel = os.path.join(ROOT, "tools", "dev", "kiln_lid.bbmodel")
    write_bbmodel(build_model(BASE_MODELS["open"], BRICK_BOX), "kiln_lid", bbmodel, BRICK_BOX)

    # 物品形态的 display（缩放/旋转），手持和物品栏都看这份
    write_item_model()

    # 旧的两扇门 / 一体式掀板模型已经不用了，顺手清掉
    for key in BASE_MODELS:
        for stale_name in ("kiln_lid_door_shut_" + key, "kiln_lid_door_open_" + key,
                           "kiln_lid_hatch_" + key):
            stale = os.path.join(BLOCK_MODELS, stale_name + ".json")
            if os.path.exists(stale):
                os.remove(stale)
                print("removed", stale)


if __name__ == "__main__":
    main()
