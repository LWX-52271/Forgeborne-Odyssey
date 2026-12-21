import sys
sys.path.insert(0, "D:/tmp")
import render_pose as rp
from PIL import Image
times = [0.0, 0.25, 0.3333, 0.375, 0.4167, 0.5417, 0.75]
imgs = [rp.render("animation.xia_villager.strike", t, size=300, scale=9.5, zoom=1.0) for t in times]
W = sum(i.width for i in imgs); H = max(i.height for i in imgs)
sheet = Image.new("RGB", (W, H), (16,17,20))
x = 0
for i in imgs:
    sheet.paste(i, (x, 0)); x += i.width
sheet.save("D:/tmp/strike_poses.png")
print("ok", sheet.size)
