import sys, json
sys.path.insert(0, "D:/tmp")
import render_pose as rp
from PIL import Image, ImageDraw

g = json.load(open("D:/mod/1.20.1/forgeborneodyssey/src/main/resources/assets/forgeborneodyssey/geo/xia_villager_chief.geo.json", encoding="utf-8"))["minecraft:geometry"][0]
rp.bones = {b["name"]: b for b in g["bones"]}
rp.parent = {b["name"]: b.get("parent") for b in g["bones"]}

def render_side(bones_map, P, size=300, scale=9.0, flip=False):
    img = Image.new("RGB", (size, int(size*1.3)), (22,23,27))
    d = ImageDraw.Draw(img)
    quads=[]
    for bname, bone in bones_map.items():
        for c in bone.get("cubes", []):
            ox, oy, oz = c["origin"]; sx, sy, sz = c["size"]
            for n, corner_idx, light in rp.FACES:
                pts=[]
                for (fx,fy,fz) in corner_idx:
                    x=ox+(sx if fx else 0); y=oy+(sy if fy else 0); z=oz+(sz if fz else 0)
                    w=rp.xform(P, bname, (x,y,z)); pts.append(w)
                depth=sum(p[0] for p in pts)/4.0
                quads.append((depth, pts, light, n))
    quads.sort(key=lambda q: -q[0] if not flip else q[0])
    cx, cy = size/2.0, size*1.2
    for depth, pts, light, n in quads:
        # side view: screen x = z : negative z (front) to the LEFT * (-1)
        scr=[(cx + (-p[2])*scale, cy - p[1]*scale) for p in pts]
        col=(150,160,170)
        c=tuple(min(255,int(v*light)) for v in col)
        d.polygon(scr, fill=c)
    return img

def mk(u,l,h, ul=None, ll=None, hl=None):
    def v(x): return {"rotation":{"0.0":{"post":{"vector":[x,0,0]}}}}
    b={"arm_upper_right":v(u),"arm_lower_right":v(l),"hand_right":v(h)}
    if ul is not None: b["arm_upper_left"]=v(ul)
    if ll is not None: b["arm_lower_left"]=v(ll)
    if hl is not None: b["hand_left"]=v(hl)
    return {"bones":b}

cands = {
 "rest":      mk(0,0,0),
 "windup":    mk(60,-130,40),
 "windup_b":  mk(70,-120,30),
 "impact":    mk(-80,-110,-60),
 "impact_b":  mk(-90,-100,-50),
 "follow":    mk(-90,-60,-60),
 "recover":   mk(-40,-40,-30),
}
imgs=[]
for nm,pose in cands.items():
    rp.anims["t."+nm]=pose
    P=rp.sample("t."+nm,0.0)
    imgs.append(render_side(rp.bones,P))
W=sum(i.width for i in imgs); H=max(i.height for i in imgs)
sheet=Image.new("RGB",(W,H),(16,17,20)); x=0
for i in imgs: sheet.paste(i,(x,0)); x+=i.width
sheet.save("D:/tmp/staff_side.png")
print("ok",sheet.size,list(cands))
