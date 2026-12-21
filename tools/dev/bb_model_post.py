"""Turn the raw Blockbench java_block export into a Minecraft block model.

- keeps the geometry authored in Blockbench
- maps the two placeholder textures onto vanilla block textures
- drops uv/rotation noise (Minecraft derives face uv from the element bounds)
- adds the usual parent + display block so the block item is held like vanilla

Usage:
  python tools/dev/bb_model_post.py <raw_export.json> <out_model.json>
"""
import json
import sys

DISPLAY = {
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4, 0.4, 0.4]},
    "ground": {"translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "gui": {"rotation": [30, 225, 0], "scale": [0.625, 0.625, 0.625]},
}

TEXTURE_MAP = {
    "planks": "minecraft:block/oak_planks",
    "cloth": "minecraft:block/white_wool",
}


def compact(value):
    return json.dumps(value, ensure_ascii=False, separators=(", ", ": "))


def format_model(model):
    """Same json but with element from/to/faces kept on one line (readable diffs)."""
    out = ["{"]
    out.append('  "parent": %s,' % compact(model["parent"]))
    out.append('  "textures": {')
    tex_items = list(model["textures"].items())
    for i, (k, v) in enumerate(tex_items):
        comma = "," if i + 1 < len(tex_items) else ""
        out.append('    %s: %s%s' % (compact(k), compact(v), comma))
    out.append("  },")
    out.append('  "elements": [')
    for i, el in enumerate(model["elements"]):
        comma = "," if i + 1 < len(model["elements"]) else ""
        faces = ", ".join('%s: %s' % (compact(k), compact(v)) for k, v in el["faces"].items())
        out.append('    {"from": %s, "to": %s, "faces": {%s}}%s' % (compact(el["from"]), compact(el["to"]), faces, comma))
    out.append("  ],")
    out.append('  "display": {')
    disp = list(model["display"].items())
    for i, (k, v) in enumerate(disp):
        comma = "," if i + 1 < len(disp) else ""
        out.append('    %s: %s%s' % (compact(k), compact(v), comma))
    out.append("  }")
    out.append("}")
    return "\n".join(out) + "\n"


def main():
    if len(sys.argv) < 3:
        raise SystemExit(__doc__)
    raw = json.load(open(sys.argv[1], encoding="utf-8"))
    tex = raw.get("textures", {})

    textures = {}
    for key, value in tex.items():
        if key == "particle":
            continue
        textures[key] = TEXTURE_MAP.get(value, value)
    textures["particle"] = TEXTURE_MAP.get(tex.get("particle", "planks"), "minecraft:block/oak_planks")

    elements = []
    for el in raw.get("elements", []):
        faces = {}
        for direction, face in el.get("faces", {}).items():
            faces[direction] = {"texture": face.get("texture", "#0")}
        elements.append({"from": el["from"], "to": el["to"], "faces": faces})

    model = {"parent": "minecraft:block/block", "textures": textures, "elements": elements, "display": DISPLAY}
    with open(sys.argv[2], "w", encoding="utf-8", newline="\n") as f:
        f.write(format_model(model))
    print("wrote %s: %d elements, textures %s" % (sys.argv[2], len(elements), json.dumps(textures)))


if __name__ == "__main__":
    main()
