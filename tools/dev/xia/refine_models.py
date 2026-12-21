from itertools import combinations
from pathlib import Path
from zipfile import ZipFile
import json
from build import ROOT,require
def conflicts(j):
 for e,f in combinations(j.get('elements',[]),2):
  if 'rotation' in e or 'rotation' in f:continue
  overlap=[min(e['to'][k],f['to'][k])-max(e['from'][k],f['from'][k]) for k in range(3)]
  if min(overlap)<=0:continue
  for k,faces in enumerate([['west','east'],['down','up'],['north','south']]):
   for side,d in zip(['from','to'],faces):
    if e[side][k]==f[side][k] and d in e['faces'] and d in f['faces']:yield e,f,k,side,d

def check_models(cfg):
    from xia_capital_render import _find_client_jar
    path=_find_client_jar(None)
    with ZipFile(path) as jar:
        display=json.loads(jar.read("assets/minecraft/models/block/block.json"))["display"]
    def load(n):
        return json.loads((ROOT/"src/main/resources/assets/forgeborneodyssey"/(n+".json")).read_text("utf-8-sig"))
    for f in cfg["extra_resources"]:
        j=json.loads((ROOT/"src/main/resources"/f).read_text("utf-8-sig"))
        if "/models/item/" in f: require(j.get("display")==display,f)
        if "/models/block/" in f:
            require(not list(conflicts(j)),f"overlapping faces {f}")
            for e in j.get("elements",[]):
                require(e["faces"] and all(a<=b for a,b in zip(e["from"],e["to"])),f)
    for n in ("grease_torch_standing_lit","grease_torch_wall_lit","hanging_oil_lamp"):
        blocks=load("models/block/"+n)["elements"]
        flames=[e for e in blocks if any(f["texture"]=="#fire" for f in e["faces"].values())]
        require(sorted(e["rotation"]["angle"] for e in flames)==[-45,45],n)
        require(all(f.get("uv")!=[0,0,16,16] for e in blocks if e not in flames for f in e["faces"].values()),n)
    for n in ("wooden_double_door","palace_door_top"):
        v=load("blockstates/"+n)["variants"]
        for d in ["north","east","south","west"]:
            for h in ["left","right"]:
                for opened in ["true","false"]:
                    for half in (["upper","lower"] if n=="wooden_double_door" else ["top"]):
                        state=dict(facing=d,hinge=h,open=opened,half=half)
                        models=[m for k,m in v.items() if all(state[a]==b for a,b in (t.split("=") for t in k.split(",")))]
                        require(len(models)==1 and load("models/"+models[0]["model"].split(":")[1])["elements"],n)
    for d,angle in zip(["north","east","south","west"],[180,270,0,90]):
        require(load("blockstates/thatch_eave_corner")["variants"]["facing="+d]["y"]==angle,d)
