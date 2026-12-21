"""把一个 block 模型粗略画成等轴测示意图，用来肉眼看造型对不对。

只处理无旋转（或旋转角为 0）的立方体元素：按 y 从低到高、再做简单前后排序绘制，
门板/新增元素用蓝色系以便一眼分辨。不是精确渲染，只求"形状对不对"。

用法：python tools/dev/preview_block_model.py <模型名或路径> [输出png] [--highlight 起始索引]
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
BLOCK_MODELS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey", "models", "block")

SCALE = 10
COS30 = math.cos(math.radians(30))
SIN30 = math.sin(math.radians(30))


def project(x, y, z):
    return ((x - z) * COS30 * SCALE, (x + z) * SIN30 * SCALE - y * SCALE)


def shade(color, factor):
    return tuple(min(255, int(c * factor)) for c in color)


def load_with_parent(name, path):
    """沿 parent 链向上找 elements：变体模型（如 loom_spruce）只覆盖贴图，几何在父模型里。"""
    with open(path, encoding="utf-8") as f:
        model = json.load(f)
    merged = dict(model)
    merged.setdefault("textures", {})
    seen = {os.path.abspath(path)}
    parent = model.get("parent")
    while parent and not merged.get("elements"):
        ns, _, rel = parent.partition(":")
        if not rel:
            ns, rel = "minecraft", ns
        if ns != "forgeborneodyssey":
            break
        parent_path = os.path.join(BLOCK_MODELS, rel.split("/")[-1] + ".json")
        if not os.path.exists(parent_path) or os.path.abspath(parent_path) in seen:
            break
        seen.add(os.path.abspath(parent_path))
        with open(parent_path, encoding="utf-8") as f:
            parent_model = json.load(f)
        for key, value in parent_model.get("textures", {}).items():
            merged["textures"].setdefault(key, value)
        if not merged.get("elements") and parent_model.get("elements"):
            merged["elements"] = parent_model["elements"]
        parent = parent_model.get("parent")
    return merged


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    name = args[0]
    path = name if name.endswith(".json") else os.path.join(BLOCK_MODELS, name + ".json")
    out = args[1] if len(args) > 1 else path.replace(".json", "_preview.png")

    model = load_with_parent(name, path)

    boxes = []
    for index, element in enumerate(model.get("elements", [])):
        x0, y0, z0 = element["from"]
        x1, y1, z1 = element["to"]
        boxes.append((index, x0, y0, z0, x1, y1, z1))

    xs = [v for b in boxes for v in (project(b[1], b[2], b[3])[0], project(b[4], b[5], b[6])[0])]
    ys = [v for b in boxes for v in (project(b[1], b[2], b[3])[1], project(b[4], b[5], b[6])[1])]
    pad = 20
    w, h = int(max(xs) - min(xs)) + pad * 2, int(max(ys) - min(ys)) + pad * 2
    img = Image.new("RGBA", (w, h), (24, 24, 28, 255))
    draw = ImageDraw.Draw(img)
    ox, oy = pad - min(xs), pad - min(ys)

    def pt(x, y, z):
        px, py = project(x, y, z)
        return (px + ox, py + oy)

    for box in sorted(boxes, key=lambda b: (b[2], b[1] + b[3])):
        index, x0, y0, z0, x1, y1, z1 = box
        # 最后两个元素是门扇，用蓝色系标出来
        base = (96, 120, 190) if index >= len(boxes) - 2 else (150, 118, 84)
        up = [pt(x0, y1, z0), pt(x1, y1, z0), pt(x1, y1, z1), pt(x0, y1, z1)]
        south = [pt(x0, y0, z1), pt(x1, y0, z1), pt(ox0 := x1, y1, z1), pt(x0, y1, z1)]
        east = [pt(x1, y0, z0), pt(x1, y0, z1), pt(x1, y1, z1), pt(x1, y1, z0)]
        draw.polygon(east, fill=shade(base, 0.62))
        draw.polygon(south, fill=shade(base, 0.80))
        draw.polygon(up, fill=shade(base, 1.0))

    os.makedirs(os.path.dirname(out) or ".", exist_ok=True)
    img.save(out)
    print("wrote", out)


if __name__ == "__main__":
    main()
