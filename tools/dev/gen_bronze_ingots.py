import os, json
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "forgeborneodyssey")

def clamp(v):
    return max(0, min(255, int(v)))

def ingot(top, body, dark, shine, fleck):
    """16x16 的粗铸锭：上亮、下暗、断面留几个铸缩孔。"""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(6, 13):
        for x in range(2, 14):
            # 梯形轮廓：越往下越窄
            half = 6 if y < 9 else 5
            if abs(x - 7.5) > half:
                continue
            t = (y - 6) / 6.0
            c = [body[i] + (dark[i] - body[i]) * t for i in range(3)]
            if y <= 7:
                c = [top[i] + (body[i] - top[i]) * ((y - 6) / 1.0) for i in range(3)]
            px[x, y] = (clamp(c[0]), clamp(c[1]), clamp(c[2]), 255)
    # 高光
    for x in range(4, 9):
        px[x, 7] = (clamp(shine[0]), clamp(shine[1]), clamp(shine[2]), 255)
    # 铸缩孔/夹渣
    for (x, y) in fleck:
        px[x, y] = (clamp(dark[0] * 0.8), clamp(dark[1] * 0.8), clamp(dark[2] * 0.8), 255)
    return img

SPECS = {
    "bronze_ingot": ((228, 176, 88), (186, 134, 58), (120, 82, 30), (250, 214, 140),
                     [(5, 9), (9, 10), (11, 8), (7, 11)]),
    "brittle_bronze_ingot": ((236, 220, 170), (204, 186, 136), (140, 124, 82), (252, 246, 214),
                             [(4, 10), (8, 9), (11, 10), (6, 8), (10, 8)]),
    "leaded_bronze_ingot": ((198, 200, 182), (160, 160, 142), (98, 100, 88), (228, 230, 210),
                            [(6, 9), (10, 10), (12, 9), (8, 11)]),
    "arsenical_copper_ingot": ((206, 178, 150), (168, 136, 108), (104, 76, 56), (232, 208, 186),
                               [(5, 8), (9, 9), (12, 10), (7, 10)]),
}

tex_dir = os.path.join(ASSETS, "textures", "item")
model_dir = os.path.join(ASSETS, "models", "item")
os.makedirs(tex_dir, exist_ok=True)
for name, spec in SPECS.items():
    ingot(*spec).save(os.path.join(tex_dir, name + ".png"))
    with open(os.path.join(model_dir, name + ".json"), "w", encoding="utf-8") as f:
        json.dump({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "forgeborneodyssey:item/" + name}
        }, f, ensure_ascii=False, indent=2)
        f.write("\n")
print("wrote", len(SPECS), "ingots")
