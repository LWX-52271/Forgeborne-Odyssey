import sys, json, copy
sys.path.insert(0, "D:/tmp")
import render_pose as rp
from PIL import Image, ImageDraw
g = json.load(open("D:/mod/1.20.1/forgeborneodyssey/src/main/resources/assets/forgeborneodyssey/geo/xia_villager_chief.geo.json", encoding="utf-8"))["minecraft:geometry"][0]
rp.bones = {b["name"]: b for b in g["bones"]}
rp.parent = {b["name"]: b.get("parent") for b in g["bones"]}
# render_pose 在 import 时已读入磁盘上的 animation json（现已换成 Blockbench 导出版）
def render(P, view="side", size=300, scale=9.0, name=None):
    img = Image.new("RGB", (size, int(size*1.3)), (22,23,27)); d = ImageDraw.Draw(img)
    quads=[]
    for bname, bone in rp.bones.items():
        for c in bone.get("cubes", []):
            ox, oy, oz = c["origin"]; sx, sy, sz = c["size"]
            for n, idx, light in rp.FACES:
                pts=[]
                for (fx,fy,fz) in idx:
                    w=rp.xform(P, bname, (ox+(sx if fx else 0), oy+(sy if fy else 0), oz+(sz if fz else 0)))
                    pts.append(w)
                if view=="side": depth=sum(p[0] for p in pts)/4.0
                else: depth=-sum(p[2] for p in pts)/4.0
                quads.append((depth, pts, light))
    quads.sort(key=lambda q: -q[0])
    cx, cy = size/2.0, size*1.05
    for depth, pts, light in quads:
        if view=="side": scr=[(cx + (-p[2])*scale, cy - p[1]*scale) for p in pts]
        else: scr=[(cx + (p[0])*scale, cy - p[1]*scale) for p in pts]
        col=(150,160,170); c=tuple(min(255,int(v*light)) for v in col)
        d.polygon(scr, fill=c)
    return img
times=[0.0,0.25,0.3333,0.375,0.4167,0.5417,0.75]
for view,outn in (("side","D:/tmp/strike_final_side.png"),("front","D:/tmp/strike_final_front.png")):
    imgs=[render(rp.sample("animation.xia_villager.strike", t), view) for t in times]
    W=sum(i.width for i in imgs); H=max(i.height for i in imgs)
    sheet=Image.new("RGB",(W,H),(16,17,20)); x=0
    for i in imgs: sheet.paste(i,(x,0)); x+=i.width
    sheet.save(outn); print(outn, sheet.size)
