"""用 Blockbench 桥把草编篮方块模型拼出来，导到 models/block/grass_basket.json。

几何：16 网格，占地 x/z 3..13，高 10。
  底板 1 厚 + 四壁 1 厚（y1..9）+ 篮口绞绳圈（y9..10，外扩 0.5）
  + 每面 3 根外凸竖草茎（0.4）+ 每面 2 道横向箍带（0.3）。
共 29 个立方体（底板1+四壁4+篮口4+竖草茎8+箍带4）。

贴图：grass_basket_side / grass_basket_rim / grass_basket_bottom（16x16）。
UV 一律按面尺寸取 [0,0,w,h]（宽度取整、至少 1），避免 0.4 厚的面被拉成一条色带。

用法：py tools/dev/build_basket_model.py
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bb  # noqa: E402

TEX = "src/main/resources/assets/forgeborneodyssey/textures/block/grass_basket_%s.png"
OUT = "src/main/resources/assets/forgeborneodyssey/models/block/grass_basket.json"

SIDE, RIM, BOTTOM = "grass_basket_side.png", "grass_basket_rim.png", "grass_basket_bottom.png"


def face_uv(frm, to):
    dx, dy, dz = [to[i] - frm[i] for i in range(3)]
    def u(w, h):
        return [0, 0, min(16, max(1, round(w))), min(16, max(1, round(h)))]
    return {
        "north": u(dx, dy), "south": u(dx, dy),
        "east": u(dz, dy), "west": u(dz, dy),
        "up": u(dx, dz), "down": u(dx, dz),
    }


def cubes():
    out = []

    def add(name, frm, to, tex, faces_tex=None):
        out.append((name, frm, to, tex, faces_tex or {}))

    # 底板
    add("base", [3, 0, 3], [13, 1, 13], BOTTOM, {"up": BOTTOM, "down": BOTTOM})

    # 四壁
    add("wall_west", [3, 1, 3], [4, 9, 13], SIDE)
    add("wall_east", [12, 1, 3], [13, 9, 13], SIDE)
    add("wall_north", [4, 1, 3], [12, 9, 4], SIDE)
    add("wall_south", [4, 1, 12], [12, 9, 13], SIDE)

    # 篮口绞绳圈：顶面用 rim 贴图
    rim = {"up": RIM, "down": RIM}
    add("rim_west", [2.5, 8.8, 2.5], [4.5, 10, 13.5], SIDE, rim)
    add("rim_east", [11.5, 8.8, 2.5], [13.5, 10, 13.5], SIDE, rim)
    add("rim_north", [4.5, 8.8, 2.5], [11.5, 10, 4.5], SIDE, rim)
    add("rim_south", [4.5, 8.8, 11.5], [11.5, 10, 13.5], SIDE, rim)

    # 每面 3 根外凸竖草茎
    for i, z in enumerate((5, 10)):
        add("rib_west_%d" % i, [2.6, 1, z], [3.05, 9.2, z + 1], SIDE)
        add("rib_east_%d" % i, [12.95, 1, z], [13.4, 9.2, z + 1], SIDE)
    for i, x in enumerate((5, 10)):
        add("rib_north_%d" % i, [x, 1, 2.6], [x + 1, 9.2, 3.05], SIDE)
        add("rib_south_%d" % i, [x, 1, 12.95], [x + 1, 9.2, 13.4], SIDE)

    # 每面 2 道横向箍带
    for i, (y0, y1) in enumerate(((5.4, 6.2),)):
        add("band_west_%d" % i, [2.75, y0, 4.6], [3.0, y1, 11.4], SIDE)
        add("band_east_%d" % i, [13.0, y0, 4.6], [13.25, y1, 11.4], SIDE)
        add("band_north_%d" % i, [4.6, y0, 2.75], [11.4, y1, 3.0], SIDE)
        add("band_south_%d" % i, [4.6, y0, 13.0], [11.4, y1, 13.25], SIDE)

    return out


def main():
    try:
        bb.call("close_project", {})
    except SystemExit:
        pass
    bb.call("new_project", {"format": "java_block", "name": "grass_basket",
                            "texture_width": 16, "texture_height": 16})
    for name, key in ((SIDE, "side"), (RIM, "rim"), (BOTTOM, "bottom")):
        bb.call("import_texture", {"path": os.path.abspath(TEX % key).replace("\\", "/"),
                                   "name": name})

    for name, frm, to, tex, over in cubes():
        uvs = face_uv(frm, to)
        faces = {}
        for d, uv in uvs.items():
            faces[d] = {"uv": uv, "texture": over.get(d, tex)}
        bb.call("add_cube", {"name": name, "from": frm, "to": to, "faces": faces})

    print("check_model:", json.dumps(bb.call("check_model", {}), ensure_ascii=False)[:800])

    path = os.path.abspath(OUT).replace("\\", "/")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    print("export:", json.dumps(bb.call("export_project", {"path": path}), ensure_ascii=False)[:400])
    postprocess(path)
    print("cubes:", len(cubes()))


DISPLAY = {
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 45, 0], "scale": [0.4, 0.4, 0.4]},
    "ground": {"translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "gui": {"rotation": [30, -135, 0], "scale": [0.625, 0.625, 0.625]},
    "fixed": {"scale": [0.5, 0.5, 0.5]},
}


def postprocess(path):
    """把 Blockbench 导出的模型改成 1.20.1 能用的方块模型：
    texture 键换成带命名空间的具名键、去掉 angle=0 的空旋转与 name 字段、
    format_version 降到 1.12.0、补 gui display。"""
    data = json.load(open(path, encoding="utf-8"))
    keys = {"#0": "#side", "#1": "#rim", "#2": "#bottom"}
    data["textures"] = {
        "particle": "forgeborneodyssey:block/grass_basket_side",
        "side": "forgeborneodyssey:block/grass_basket_side",
        "rim": "forgeborneodyssey:block/grass_basket_rim",
        "bottom": "forgeborneodyssey:block/grass_basket_bottom",
    }
    data["format_version"] = "1.12.0"
    data["display"] = DISPLAY
    data.pop("credit", None)
    for element in data["elements"]:
        element.pop("name", None)
        rot = element.get("rotation")
        if rot and rot.get("angle") == 0:
            element.pop("rotation", None)
        for face in element["faces"].values():
            face["texture"] = keys.get(face["texture"], face["texture"])
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


if __name__ == "__main__":
    main()
