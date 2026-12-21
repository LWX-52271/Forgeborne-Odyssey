import sys, json
sys.path.insert(0, "D:/tmp")
import render_pose as rp
g = json.load(open("D:/mod/1.20.1/forgeborneodyssey/src/main/resources/assets/forgeborneodyssey/geo/xia_villager_chief.geo.json", encoding="utf-8"))["minecraft:geometry"][0]
rp.bones = {b["name"]: b for b in g["bones"]}
rp.parent = {b["name"]: b.get("parent") for b in g["bones"]}

def pose(u,l,h):
    return {"arm_upper_right":{"rotation":{"0.0":{"post":{"vector":[u,0,0]}}}},
            "arm_lower_right":{"rotation":{"0.0":{"post":{"vector":[l,0,0]}}}},
            "hand_right":{"rotation":{"0.0":{"post":{"vector":[h,0,0]}}}}}

def report(label,u,l,h):
    rp.anims["p"]={"bones":pose(u,l,h)}
    P=rp.sample("p",0.0)
    hd=rp.xform(P,"hand_right",(-6.12,27.25,-2.33))
    bt=rp.xform(P,"hand_right",(-6.12,3.6,-2.33))
    hs=rp.xform(P,"hand_right",(-6.12,11.8,-2.33))
    print(f"{label:28s} head(y={hd[1]:6.1f}, z={hd[2]:6.1f}) butt(y={bt[1]:6.1f}, z={bt[2]:6.1f}) hand(y={hs[1]:6.1f}, z={hs[2]:6.1f})")

report("rest",0,0,0)
report("u+90",90,0,0)
report("u-90",-90,0,0)
report("u-90 l-40",-90,-40,0)
report("u-90 l-40 h-70",-90,-40,-70)
report("u-90 l-40 h+70",-90,-40,70)
report("u-90 l-40 h-120",-90,-40,-120)
report("u-150 l-30 h0",-150,-30,0)
report("u-150 l-30 h+60",-150,-30,60)
report("u-150 l-30 h-60",-150,-30,-60)
report("u+112 l-74 h0",112,-74,0)
report("u+60 l-60 h0",60,-60,0)
report("u+60 l-60 h+60",60,-60,60)
