import sys, json
sys.path.insert(0, "D:/tmp")
import render_pose as rp
from PIL import Image

g = json.load(open("D:/mod/1.20.1/forgeborneodyssey/src/main/resources/assets/forgeborneodyssey/geo/xia_villager_chief.geo.json", encoding="utf-8"))["minecraft:geometry"][0]
rp.bones = {b["name"]: b for b in g["bones"]}
rp.parent = {b["name"]: b.get("parent") for b in g["bones"]}

def pose(name, u, l, h, uy=0.0, hy=0.0):
    rp.anims["test."+name] = {"bones": {
        "arm_upper_right": {"rotation": {"0.0": {"post": {"vector": [u, uy, 0]}}}},
        "arm_lower_right": {"rotation": {"0.0": {"post": {"vector": [l, 0, 0]}}}},
        "hand_right":      {"rotation": {"0.0": {"post": {"vector": [h, hy, 0]}}}},
    }}

poses = [
    ("rest",     0,   0,   0),
    ("u-45",   -45,   0,   0),
    ("u+45",    45,   0,   0),
    ("u-90",   -90,   0,   0),
    ("u+90",    90,   0,   0),
    ("u-90 l-40 h0",   -90, -40,   0),
    ("u-90 l-40 h-70", -90, -40, -70),
    ("u-90 l-40 h+70", -90, -40,  70),
    ("u-90 l-40 h-120",-90, -40,-120),
]
imgs = []
for nm,u,l,h in poses:
    pose(nm,u,l,h)
    imgs.append(rp.render("test."+nm, 0.0, size=260, scale=7.5))
W = sum(i.width for i in imgs); H = max(i.height for i in imgs)
sheet = Image.new("RGB", (W, H), (16,17,20))
x = 0
for i in imgs:
    sheet.paste(i, (x, 0)); x += i.width
sheet.save("D:/tmp/arm_sweep.png")
print("ok", sheet.size, [p[0] for p in poses])
