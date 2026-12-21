import sys, json, itertools
sys.path.insert(0, "D:/tmp")
import render_pose as rp
g = json.load(open("D:/mod/1.20.1/forgeborneodyssey/src/main/resources/assets/forgeborneodyssey/geo/xia_villager_chief.geo.json", encoding="utf-8"))["minecraft:geometry"][0]
rp.bones = {b["name"]: b for b in g["bones"]}
rp.parent = {b["name"]: b.get("parent") for b in g["bones"]}

def pose(u,l,h):
    return {"arm_upper_right":{"rotation":{"0.0":{"post":{"vector":[u,0,0]}}}},
            "arm_lower_right":{"rotation":{"0.0":{"post":{"vector":[l,0,0]}}}},
            "hand_right":{"rotation":{"0.0":{"post":{"vector":[h,0,0]}}}}}
rp.anims["p"]={"bones":pose(0,0,0)}
def pos(u,l,h):
    rp.anims["p"]={"bones":pose(u,l,h)}
    P=rp.sample("p",0.0)
    hd=rp.xform(P,"hand_right",(-6.12,27.25,-2.33))
    bt=rp.xform(P,"hand_right",(-6.12,3.6,-2.33))
    return hd[1],hd[2],bt[1],bt[2]

targets = {
 "windup": (33, 5, 11, -6),   # head y,z ; butt y,z
 "impact": (17, -15, 25, 3),
 "follow": (11, -13, 30, 0),
}
grid = [(u,l,h) for u in range(-130,71,10) for l in range(-130,1,10) for h in list(range(-180,181,10))]
for name,(hy,hz,by,bz) in targets.items():
    best=[]
    for (u,l,h) in grid:
        # constrain wrist to something plausible
        if abs(h)>150 or l>0: continue
        ry,rz,ay,az = pos(u,l,h)
        err = (ry-hy)**2 + (rz-hz)**2 + (ay-by)**2 + (az-bz)**2
        best.append((err,u,l,h,ry,rz,ay,az))
    best.sort()
    print("==",name, "target head(%d,%d) butt(%d,%d)"%(hy,hz,by,bz))
    for e,u,l,h,ry,rz,ay,az in best[:6]:
        print("   u=%4d l=%4d h=%4d  head(%5.1f,%5.1f) butt(%5.1f,%5.1f) err=%.0f"%(u,l,h,ry,rz,ay,az,e))
