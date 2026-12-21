# -*- coding: utf-8 -*-
"""把 tools/dev/build_fire_pit_model.py 生成的火塘模型推给 Blockbench，
逐态出图并做 BB 自带 check_model 校验。

前置：Blockbench 已启动且 MCP 桥在 127.0.0.1:8787（py tools/dev/bb.py ping）。
用法：py tools/dev/bb_fire_pit.py
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import bb  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey")
MODEL_DIR = os.path.join(ASSETS, "models", "block")
TEX_DIR = os.path.join(ASSETS, "textures", "block")
VANILLA = os.path.join(HERE, "_tmp", "vanilla", "assets", "minecraft", "textures", "block")
OUT_DIR = os.path.join(HERE, "_tmp")

TEX_FILES = {
    "#stone": os.path.join(TEX_DIR, "fire_pit_stone.png"),
    "#stonedark": os.path.join(TEX_DIR, "fire_pit_stone_sooted.png"),
    "#ash": os.path.join(TEX_DIR, "fire_pit_ash.png"),
    "#char": os.path.join(TEX_DIR, "fire_pit_charred_log.png"),
    "#fire": os.path.join(VANILLA, "campfire_fire.png"),
}


def crop(path, margin=18):
    """把截图裁到模型外接框，留一圈边。"""
    from PIL import Image, ImageChops
    img = Image.open(path).convert("RGB")
    w, h = img.size
    # 只保留中间画面，去掉顶部标题条与底部说明条
    inner = img.crop((0, 34, w, h - 56))
    bg = Image.new("RGB", inner.size, inner.getpixel((4, 4)))
    diff = ImageChops.difference(inner, bg).convert("L")
    box = diff.point(lambda v: 255 if v > 18 else 0).getbbox()
    if not box:
        return
    x0, y0, x1, y1 = box
    x0 = max(0, x0 - margin)
    y0 = max(0, y0 - margin)
    x1 = min(inner.width, x1 + margin)
    y1 = min(inner.height, y1 + margin)
    inner.crop((x0, y0, x1, y1)).save(path)


def tex_name(path):
    return os.path.basename(path)


def build_one(kind, shot_views):
    with open(os.path.join(MODEL_DIR, f"fire_pit_{kind}.json"), encoding="utf-8") as fp:
        model = json.load(fp)

    try:
        bb.call("close_project", {}, timeout=20)
    except BaseException:
        pass
    bb.call("new_project", {
        "format": "java_block",
        "name": f"fire_pit_{kind}",
        "texture_width": 16,
        "texture_height": 16,
    })
    for tex, path in TEX_FILES.items():
        bb.call("import_texture", {"path": path, "name": tex_name(path)})

    for i, el in enumerate(model["elements"]):
        faces = {}
        for face_name, face in el["faces"].items():
            src = TEX_FILES.get(face["texture"])
            if src is None:
                continue
            faces[face_name] = {"uv": face["uv"], "texture": tex_name(src)}
        frm, to = list(el["from"]), list(el["to"])
        bb.call("add_cube", {
            "name": f"e{i}",
            "from": frm,
            "to": to,
            "faces": faces,
        })
        rot = el.get("rotation")
        if rot:
            bb.call("edit_element", {
                "name": f"e{i}",
                "rotation": [0, rot["angle"], 0],
                "origin": rot["origin"],
            })

    chk = bb.call("check_model", {})
    issues = chk.get("issues") or chk.get("result") or chk
    print(f"[{kind}] check_model:", json.dumps(issues, ensure_ascii=False)[:400])

    for view in shot_views:
        out = os.path.join(OUT_DIR, f"bb_fire_pit_{kind}_{view}.png")
        shot = bb.call("screenshot", {"view": view, "width": 900, "height": 760}, timeout=60)
        data = shot.get("base64") or shot.get("image") or shot.get("png") or shot.get("data")
        if not data:
            print("  no image for", view, list(shot)[:8])
            continue
        import base64
        raw = base64.b64decode(data.split(",")[-1])
        with open(out, "wb") as fp:
            fp.write(raw)
        crop(out)
        print("  wrote", out)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    for kind in ("empty", "unlit", "lit"):
        build_one(kind, ["isometric_right_front"])
    bb.call("save_project", {"path": os.path.join(HERE, "fire_pit.bbmodel")}, timeout=30)


if __name__ == "__main__":
    main()
