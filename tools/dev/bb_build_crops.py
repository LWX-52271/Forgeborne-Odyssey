#!/usr/bin/env python3
"""Rebuild the B2 crop models as Blockbench-authored cross planes.

For every crop x age:
  1. sprite texture: textures/block/<crop>_stage_<age>.png (from gen_xia_crop_sprites.py)
  2. Blockbench (bridge 127.0.0.1:8787): new java_block project -> import texture ->
     two zero-thickness planes rotated +45/-45 around Y -> save .bbmodel -> export raw JSON
  3. post-process the raw export into models/block/<crop>_stage_<age>.json
     (texture -> forgeborneodyssey:block/<crop>_stage_<age>, ambientocclusion off, shade off)

Usage:  py -X utf8 tools/dev/bb_build_crops.py [crop ...]
Needs Blockbench running with the bridge plugin (tools/dev/bb.py ping).
"""
import json
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/forgeborneodyssey"
TEX = ASSETS / "textures/block"
MODELS = ASSETS / "models/block"
EXPORT = ROOT / "tools/dev/_tmp/crops_export"
BBMODEL = ROOT / "tools/dev/bb_projects/crops"
BASE = "http://127.0.0.1:8787"
MOD = "forgeborneodyssey"
CROPS = ["millet", "broomcorn_millet", "rice", "soybean"]
_seq = [0]


def call(action, params=None, timeout=180):
    _seq[0] += 1
    body = json.dumps({"id": "cr%d" % _seq[0], "action": action, "params": params or {}}).encode()
    req = urllib.request.Request(BASE + "/command", data=body, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        data = json.loads(r.read().decode("utf-8"))
    if not data.get("ok"):
        raise SystemExit("%s failed: %s" % (action, data.get("error")))
    return data.get("result")


def build_one(crop, age):
    name = f"{crop}_stage_{age}"
    tex_path = TEX / f"{name}.png"
    if not tex_path.exists():
        raise SystemExit(f"missing sprite {tex_path}; run gen_xia_crop_sprites.py first")
    call("new_project", {"format": "java_block", "name": name, "texture_width": 16, "texture_height": 16})
    call("import_texture", {"path": tex_path.as_posix(), "name": name})
    # import_texture names the texture after the file, ".png" included
    tex_name = f"{name}.png"
    call("add_plane", {"from": [0, 0, 8], "facing": "z", "width": 16, "height": 16, "texture": tex_name,
                       "rotation": [0, 45, 0], "origin": [8, 8, 8], "name": "plane_a"})
    call("add_plane", {"from": [0, 0, 8], "facing": "z", "width": 16, "height": 16, "texture": tex_name,
                       "rotation": [0, -45, 0], "origin": [8, 8, 8], "name": "plane_b"})
    BBMODEL.mkdir(parents=True, exist_ok=True)
    EXPORT.mkdir(parents=True, exist_ok=True)
    call("save_project", {"path": (BBMODEL / f"{name}.bbmodel").as_posix()})
    raw_path = EXPORT / f"{name}.json"
    call("export_project", {"path": raw_path.as_posix()})
    raw = json.loads(raw_path.read_text(encoding="utf-8"))
    write_model(raw, name)


def write_model(raw, name):
    """Turn the Blockbench java_block export into a clean Minecraft cross-plane model."""
    elements = []
    for el in raw.get("elements", []):
        rotation = el.get("rotation", {"origin": [8, 8, 8], "axis": "y", "angle": 0})
        faces = {}
        for fname in ("north", "south"):
            faces[fname] = {"uv": [0, 0, 16, 16], "texture": "#crop"}
        # the planes are zero thickness: keep only the two faces that actually face the viewer
        elements.append({
            "from": [0, 0, 8],
            "to": [16, 16, 8],
            "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": rotation.get("angle", 0),
                         "rescale": True},
            "shade": False,
            "faces": faces,
        })
    if len(elements) != 2:
        raise SystemExit(f"{name}: expected 2 planes from Blockbench, got {len(elements)}")
    model = {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": {
            "particle": f"{MOD}:block/{name}",
            "crop": f"{MOD}:block/{name}",
        },
        "elements": elements,
    }
    out = MODELS / f"{name}.json"
    out.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def main():
    crops = sys.argv[1:] or CROPS
    for crop in crops:
        for age in range(8):
            build_one(crop, age)
        print(f"bb models {crop}_stage_0..7")


if __name__ == "__main__":
    main()
