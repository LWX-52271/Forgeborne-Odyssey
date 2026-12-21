"""Build the vertical loom model in Blockbench (blockbench_mcp bridge) and export the java_block JSON.

Usage:
  python tools/dev/bb_build_loom.py

Outputs:
  tools/dev/tmp/loom_export.json   raw java_block export from Blockbench
  tools/dev/tmp/loom_bb.png        viewport screenshot (isometric)
"""
import base64
import json
import os
import sys
import urllib.request

BASE = "http://127.0.0.1:8787"
SEQ = [0]
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
TMP = os.path.join(ROOT, "tools", "dev", "tmp")


def call(action, params=None, timeout=180):
    SEQ[0] += 1
    body = json.dumps({"id": "l%d" % SEQ[0], "action": action, "params": params or {}}).encode()
    req = urllib.request.Request(BASE + "/command", data=body, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        data = json.loads(r.read().decode("utf-8"))
    if not data.get("ok"):
        raise SystemExit("%s failed: %s" % (action, data.get("error")))
    return data.get("result")


def faces(tex):
    return {d: {"texture": tex} for d in ("north", "east", "south", "west", "up", "down")}


# 竖式踞织机：两根立柱 + 顶梁（卷经轴）+ 底梁（卷布轴）+ 两端摇柄 + 竖直织面
CUBES = [
    {"name": "post_left", "from": [1, 0, 5], "to": [3, 16, 7], "faces": faces("planks")},
    {"name": "post_right", "from": [13, 0, 5], "to": [15, 16, 7], "faces": faces("planks")},
    {"name": "warp_beam", "from": [3, 14, 4], "to": [13, 16, 8], "faces": faces("planks")},
    {"name": "cloth_beam", "from": [3, 2, 4], "to": [13, 4, 8], "faces": faces("planks")},
    {"name": "crank_left", "from": [0, 2.5, 5.5], "to": [1, 3.5, 6.5], "faces": faces("planks")},
    {"name": "crank_right", "from": [15, 2.5, 5.5], "to": [16, 3.5, 6.5], "faces": faces("planks")},
    # 综杆：横在两柱之间、织面之前，交代“上下分经”
    {"name": "heddle_rod", "from": [1.2, 9, 4.6], "to": [14.8, 9.8, 5.6], "faces": faces("planks")},
    {"name": "cloth", "from": [3, 4, 6], "to": [13, 14, 7], "faces": faces("cloth")},
]


def main():
    os.makedirs(TMP, exist_ok=True)
    print(call("new_project", {"format": "java_block", "name": "loom", "texture_width": 16, "texture_height": 16}))
    print(call("create_texture", {"name": "planks", "width": 16, "height": 16, "fill": [166, 128, 74, 255], "particle": True}))
    print(call("create_texture", {"name": "cloth", "width": 16, "height": 16, "fill": [226, 220, 198, 255]}))
    res = call("add_cubes", {"cubes": CUBES})
    print("cubes:", res.get("created"))
    out = os.path.join(TMP, "loom_export.json")
    print(call("export_project", {"path": out.replace("\\", "/")}))
    print(call("list_outliner"))
    shot = call("screenshot", {"view": "isometric_right_front", "width": 640, "height": 640})
    b64 = shot.get("base64") or shot.get("data_url", "").split(",")[-1]
    png = os.path.join(TMP, "loom_bb.png")
    with open(png, "wb") as f:
        f.write(base64.b64decode(b64))
    print("screenshot:", png, os.path.getsize(png), "bytes")


if __name__ == "__main__":
    main()
