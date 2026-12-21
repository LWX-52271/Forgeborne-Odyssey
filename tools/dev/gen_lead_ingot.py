# -*- coding: utf-8 -*-
"""粗铅锭贴图（16px）：铅灰偏蓝、表面 dull，带一点浮渣。"""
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
TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey", "textures", "item")
MODELS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey", "models", "item")


def rnd(i):
    x = (i * 1103515245 + 12345) & 0x7FFFFFFF
    return (x >> 8) & 0xFF


def main():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    top = (134, 140, 150, 255)
    top_hi = (166, 172, 182, 255)
    side = (92, 98, 110, 255)
    side_dark = (70, 76, 88, 255)
    dross = (112, 116, 112, 255)

    # 俯视的梯形锭面（上窄下宽）
    d.polygon([(4, 5), (12, 5), (13, 8), (3, 8)], fill=top)
    # 厚度侧面
    d.polygon([(3, 8), (13, 8), (12, 10), (4, 10)], fill=side)
    d.line([(4, 10), (12, 10)], fill=side_dark)
    # 高光
    d.line([(5, 6), (11, 6)], fill=top_hi)
    d.point((5, 9), fill=top_hi)
    # 浮渣与杂质
    for i in range(9):
        x = 4 + rnd(i * 37 + 5) % 9
        y = 6 + rnd(i * 53 + 11) % 3
        d.point((x, y), fill=dross)
    d.point((6, 7), fill=(150, 152, 148, 255))
    d.point((10, 7), fill=(150, 152, 148, 255))

    img.save(os.path.join(TEX, "crude_lead_ingot.png"))

    model = '''{
  "parent": "minecraft:item/generated",
  "textures": {
    "layer0": "forgeborneodyssey:item/crude_lead_ingot"
  }
}
'''
    with open(os.path.join(MODELS, "crude_lead_ingot.json"), "w", encoding="utf-8") as fh:
        fh.write(model)
    print("done")


if __name__ == "__main__":
    main()
