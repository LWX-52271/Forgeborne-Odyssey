import sys, json
sys.path.insert(0, "D:/tmp")
import render_pose as rp
from PIL import Image

# --- swap geo to chief (has staff) ---
g = json.load(open("D:/mod/1.20.1/forgeborneodyssey/src/main/resources/assets/forgeborneodyssey/geo/xia_villager_chief.geo.json", encoding="utf-8"))["minecraft:geometry"][0]
rp.bones = {b["name"]: b for b in g["bones"]}
rp.parent = {b["name"]: b.get("parent") for b in g["bones"]}

# --- pose sampler from our strike clip at given times ---
times = [0.0, 0.25, 0.3333, 0.375, 0.4167, 0.5417, 0.75]
imgs = [rp.render("animation.xia_villager.strike", t, size=300, scale=8.5, zoom=1.0) for t in times]
W = sum(i.width for i in imgs); H = max(i.height for i in imgs)
sheet = Image.new("RGB", (W, H), (16,17,20))
x = 0
for i in imgs:
    sheet.paste(i, (x, 0)); x += i.width
sheet.save("D:/tmp/chief_strike_poses.png")
print("ok", sheet.size)
