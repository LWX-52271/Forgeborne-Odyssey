import sys, json, copy
sys.path.insert(0, "D:/tmp")
import render_pose as rp
from PIL import Image, ImageDraw

g = json.load(open("D:/mod/1.20.1/forgeborneodyssey/src/main/resources/assets/forgeborneodyssey/geo/xia_villager_chief.geo.json", encoding="utf-8"))["minecraft:geometry"][0]
rp.bones = {b["name"]: b for b in g["bones"]}
rp.parent = {b["name"]: b.get("parent") for b in g["bones"]}

base = rp.anims["animation.xia_villager.strike"]
def K(v, mode="catmullrom"): return {"post":{"vector":v}, "lerp_mode":mode}
def setchain(clip, bone, chan, frames):
    clip["bones"][bone][chan] = {str(t): K(v) for t,v in frames}

# planned: t -> (u, l, h) ; S = u+l+h
keys = [("0.0",(0,-10,-10)), ("0.25",(-150,-35,145)), ("0.3333",(-110,-25,165)),
        ("0.375",(-60,-20,195)), ("0.4167",(-60,-20,195)), ("0.5417",(-45,-20,205)), ("0.75",(0,-10,-10))]
def rot(v, dx=0.0, dz=0.0): return [v[0], dx, dz]

clip = copy.deepcopy(base)
setchain(clip, "arm_upper_right", "rotation", [(t, [u,0,-8]) for t,(u,l,h) in keys])
setchain(clip, "arm_upper_left",  "rotation", [(t, [-u,0, 8]) for t,(u,l,h) in keys])
setchain(clip, "arm_lower_right", "rotation", [(t, [l,0,0]) for t,(u,l,h) in keys])
setchain(clip, "arm_lower_left",  "rotation", [(t, [l,0,0]) for t,(u,l,h) in keys])
setchain(clip, "hand_right", "rotation", [(t, [h,0,0]) for t,(u,l,h) in keys])
setchain(clip, "hand_left",  "rotation", [(t, [h,0,0]) for t,(u,l,h) in keys])
rp.anims["test.strike"] = clip

def render_side(P, size=300, scale=9.0):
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
                depth=sum(p[0] for p in pts)/4.0
                quads.append((depth, pts, light))
    quads.sort(key=lambda q: -q[0])
    cx, cy = size/2.0, size*1.05
    for depth, pts, light in quads:
        scr=[(cx + (-p[2])*scale, cy - p[1]*scale) for p in pts]
        col=(150,160,170); c=tuple(min(255,int(v*light)) for v in col)
        d.polygon(scr, fill=c)
    return img

times = [0.0, 0.25, 0.3333, 0.375, 0.4167, 0.5417, 0.75]
imgs=[render_side(rp.sample("test.strike", t)) for t in times]
W=sum(i.width for i in imgs); H=max(i.height for i in imgs)
sheet=Image.new("RGB",(W,H),(16,17,20)); x=0
for i in imgs: sheet.paste(i,(x,0)); x+=i.width
sheet.save("D:/tmp/strike_new_side.png")

# print staff head/butt per key
for t,(u,l,h) in keys:
    P=rp.sample("test.strike", float(t))
    hd=rp.xform(P,"hand_right",(-6.12,27.25,-2.33)); bt=rp.xform(P,"hand_right",(-6.12,3.6,-2.33)); hs=rp.xform(P,"hand_right",(-6.12,11.8,-2.33))
    print("t=%s u=%4d l=%4d h=%4d S=%4d  head(%5.1f,%5.1f) butt(%5.1f,%5.1f) hand(%5.1f,%5.1f)"%(t,u,l,h,u+l+h,hd[1],hd[2],bt[1],bt[2],hs[1],hs[2]))
print("ok", sheet.size)
