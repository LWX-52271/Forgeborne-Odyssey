"""Audit the No.1 hall in an exported XIABP1 blueprint and isolate it for close-up renders."""
import argparse
import json
import struct
import re
from pathlib import Path
import numpy as np

parser = argparse.ArgumentParser()
parser.add_argument("dump", type=Path)
parser.add_argument("--crop", type=Path)
parser.add_argument("--baseline", action="store_true")
parser.add_argument("--compare", type=Path, help="Previous same-seed dump; assert changes stay inside the hall")
args = parser.parse_args()
with args.dump.open("rb") as f:
    magic = f.read(8)
    assert magic == b"XIABP1\0\0"
    x0,y0,z0,sx,sy,sz,n = struct.unpack("<7i", f.read(28))
    palette = [f.read(int.from_bytes(f.read(4),"little")).decode() for _ in range(n)]
    cells = np.fromfile(f,dtype="<u2").reshape(sx,sz,sy)

def block(x,y,z):
    return palette[cells[x-x0-68,z-z0-95,y-y0]].split(":")[-1].split("[")[0]

def expect(x,y,z,name):
    actual = block(x,y,z)
    if actual != name:
        raise ValueError(f"{x-68},{y},{z-95} expected {name}, got {actual}")

def audit():
    root = Path(__file__).resolve().parents[2]/"src/main/resources/assets/forgeborneodyssey"
    models = {}
    for key in palette:
        if not key.startswith("forgeborneodyssey:hall_"):
            continue
        name,_,state = key.split(":")[1].partition("[")
        variants = json.loads((root/"blockstates"/(name+".json")).read_text())["variants"]
        model = variants[state.rstrip("]") or "facing=north"]["model"].split(":")[1]
        data = json.loads((root/"models"/(model+".json")).read_text())
        for texture in data["textures"].values():
            assert (root/"textures"/(texture.split(":")[1]+".png")).is_file(), texture
        models[name] = data["elements"]
    registry = Path("src/main/java/com/lwx/forgeborneodyssey/core/registration/ModBlocks.java").read_text("utf8")
    section = registry.split("// BEGIN hall parts")[1].split("// END hall parts")[0]
    entries = re.findall(r'BLOCKS.register\("(hall_\w+)",(.*?);', section, re.S)
    assert {name for name,_ in entries} == models.keys()
    for name,body in entries:
        assert body.count("Block.box(")==1 and 'Shapes.' not in body, name
    expect(0,11,-10,"hall_seal")
    assert sum(block(x,y,-10)=="hall_seal" for x in range(-7,8) for y in range(9,14))==1
    # Check actual model contacts, including within the stepped base and capital.
    for a,b in zip(("foot","post","post","capital"),("post","post","capital","beam")):
        assert any(lo["to"][1]==16 and hi["from"][1]==0 and
                   all(min(lo["to"][i],hi["to"][i])>max(lo["from"][i],hi["from"][i]) for i in [0,2])
                   for lo in models["hall_"+a] for hi in models["hall_"+b]), (a,b)
    posts = [(x,20,14) for x in (-22,-16,-10,-4,4,10,16,22)]
    for side in [-1,1]:
        posts.extend((x,side*12,19) for x in (-16,-10,-4,4,10,16))
        posts.extend((side*16,z,19) for z in (-6,0,6))
    for x,z,top in posts:
        expect(x,8,z,"hall_foot")
        for y in range(9,top-1):
            expect(x,y,z,"hall_post")
        expect(x,top-1,z,"hall_capital")
        expect(x,top,z,"hall_beam")
    for z in range(-3,23):
        for x in range(-2,3):
            for y in range(8,12):
                expect(x,y,z,"air")
    for y in range(12,24):
        for z in range(-8,9):
            for x in range(-3,4):
                expect(x,y,z,"air")
    for side in [-1,1]:
        for y in range(21,24):
            expect(2,y,12*side,"hall_light")
    for w,d,base,limit in [(27,23,15,10),(20,16,25,16)]:
        for x in range(-w,w+1):
            for z in range(-d,d+1):
                r = min(w-abs(x),d-abs(z))
                if r>limit:
                    continue
                expect(x,base+r//2,z,"thatch_block" if r else "hall_eave")
                if r%2:
                    expect(x,base+r//2+1,z,"hall_thatch")
    print(f"PASS: {len(posts)} freestanding columns, {len(models)} models, axis, clerestory, void and two roofs")

if not args.baseline:
    audit()
if args.crop:
    view = cells[-115-x0:-20-x0,-132-z0:-19-z0,:]
    ids = np.unique(view)
    ids = sorted(set([0,1,*ids.tolist()]))
    lookup = np.zeros(n,dtype="<u2")
    lookup[ids] = np.arange(len(ids))
    with args.crop.open("wb") as f:
        f.write(magic+struct.pack("<7i",-115,y0,-132,view.shape[0],sy,view.shape[1],len(ids)))
        for i in ids:
            k=palette[i].encode()
            f.write(struct.pack("<i",len(k))+k)
        lookup[view].tofile(f)



if args.compare:
    with args.compare.open('rb') as f:
        assert f.read(8)==magic
        info=struct.unpack('<7i',f.read(28))
        assert info[:6]==(x0,y0,z0,sx,sy,sz)
        old=[f.read(int.from_bytes(f.read(4),'little')).decode() for _ in range(info[6])]
        lookup=np.array([palette.index(k) if k in palette else -1 for k in old])
        changed=0
        for x in range(sx):
            previous=np.fromfile(f,dtype='<u2',count=sz*sy).reshape(sz,sy)
            dz,dy=np.where(lookup[previous] != cells[x])
            for j,k in zip(dz,dy):
                xx,yy,zz=x+x0+68,k+y0,j+z0+95
                terrace=abs(xx)<=41 and -31<=zz<=46 and 1<=yy<=8
                screen=abs(xx)<=7 and zz==-10 and 9<=yy<=13
                assert terrace or screen,(xx,yy,zz)
            changed+=len(dz)
        print(f'PASS: {changed} changed cells, all within terrace and screen bounds')
