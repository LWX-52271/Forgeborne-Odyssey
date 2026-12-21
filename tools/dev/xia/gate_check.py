from build import ASSETS,require
import json,numpy as np
from collections import Counter
from compare import compare
from refine_check import check_changes

def legacy_view(new):
    import copy
    projection=copy.copy(new)
    def legacy(key):
        if ':xia_gate' not in key:return key
        prefix=key.split('[')[1].split(',open=')[0]
        if int(key.split('slot=')[1][:-1])>=11:
            return 'forgeborneodyssey:palace_door_top['+prefix.split(',')[0]+',open=false]'
        return 'forgeborneodyssey:wooden_double_door['+prefix+',open=false]'
    projection.palette=list(map(legacy,new.palette))
    return projection

def audit(old,new,stage):
    def cells(bp,fragment):
        ids=[i for i,key in enumerate(bp.palette) if fragment in key]
        return {(int(i+bp.min_x),int(k+bp.min_y),int(j+bp.min_z)) for i,j,k in np.argwhere(np.isin(bp.grid,ids))}
    def key(bp,x,y,z):
        return bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
    actual=cells(new,':xia_gate')
    expected=set()
    counts=Counter()
    for x,y,z in cells(old,':wooden_double_door['):
        k=key(old,x,y,z)
        if 'half=lower' not in k:continue
        facing=k.split('facing=')[1].split(',')[0]
        dx,dz={'north':(1,0),'south':(-1,0),'east':(0,1),'west':(0,-1)}[facing]
        if key(old,x-dx,y,z-dz)==k:continue
        n=1
        while key(old,x+dx*n,y,z+dz*n)==k:n+=1
        h=3 if 'palace_door_top' in key(old,x,y+2,z) else 2
        counts[n,h]+=1
        if stage=='gate1' and h!=3:continue
        base=0 if h==3 else 3 if n==3 else 6
        anchor=key(new,x+n//2*dx,y,z+n//2*dz)
        hinge='left' if 'hinge=left' in anchor else 'right'
        sign=-1 if hinge=='left' else 1
        for i in range(n):
            for row in range(h):
                pos=(x+i*dx,y+row,z+i*dz)
                name='xia_gate' if i==n//2 and row==0 else 'xia_gate_part'
                slot=(11 if row==2 else base)+i
                half='upper' if row else 'lower'
                wanted=f'forgeborneodyssey:{name}[facing={facing},half={half},open=false,hinge={hinge},slot={slot}]'
                require(key(new,*pos)==wanted,(pos,wanted,key(new,*pos)))
                expected.add(pos)
                for d in range(1,n//2+1):
                    require(key(new,pos[0]+sign*dz*d,pos[1],pos[2]-sign*dx*d)=='minecraft:air',('sweep',pos))
    require(counts=={(3,3):14,(3,2):30,(5,2):3} and len(cells(old,':straw_door['))==14,str(counts))
    require(actual==expected and len(expected)==(126 if stage=='gate1' else 336),'gate set')
    # Prove the exact legacy projection of every new block before running the old passage tests.
    projection = legacy_view(new)
    lookup={k:i for i,k in enumerate(old.palette)}
    projection.grid=np.take(np.array([lookup[k] for k in projection.palette],dtype=np.uint16),new.grid)
    projection.palette=old.palette
    require(compare(old,projection,[])==0,'non-gate changes')
    check_changes(old,projection)
    return projection

def models():
    from refine_models import conflicts
    for name,w,h in [('xia_gate',48,48),('xia_house_gate',48,32),('xia_store_gate',80,32)]:
        geo=json.loads((ASSETS/f'geo/{name}.geo.json').read_text())['minecraft:geometry'][0]
        left,right=geo['bones']
        for sign,bone in [(1,left),(-1,right)]:
            require(bone['pivot']==[sign*(w/2-3),0,0] and bone['name']==('left_leaf' if sign==1 else 'right_leaf'),name)
            for c in bone['cubes']:
                x,y,z=c['origin'];dx,dy,dz=c['size']
                require(min(dx,dy,dz)>0 and min(x*sign,(x+dx)*sign)>0 and max(abs(x),abs(x+dx))<=w/2 and 0<=y<y+dy<=h,name)
                for uv in c['uv'].values():
                    require(all(0<=a<a+b<=128 for a,b in zip(uv['uv'],uv['uv_size'])),name)
    for f in (ASSETS/'models/block').glob('xia_gate_*.json'):
        require(not list(conflicts(json.loads(f.read_text()))),f.name)


def repair_checks(old,new,support_repairs=False):
    def key(x,y,z):
        return new.palette[new.grid[x-new.min_x,z-new.min_z,y-new.min_y]]
    allowed={"road_soil","rutted_road_soil","ash_litter","charcoal_ring","cinnabar_layer","well_paving"}
    def name(k):return k.split(":")[-1].split("[")[0]
    ids={k:i for i,k in enumerate(new.palette)}
    lookup=np.array([ids.get(k,-1) for k in old.palette])
    for i,slab in enumerate(new.grid):
        for j,h in zip(*np.where(lookup[old.grid[i]]!=slab)):
            x,y,z=i+old.min_x,h+old.min_y,j+old.min_z
            a,b=name(old.palette[old.grid[i,j,h]]),name(key(x,y,z))
            require(a in allowed and b in {"andesite","rammed_earth","spruce_planks","grass_block"} or
                -117<=x<=-92 and 130<=z<=132 and a in {"grass_block","air","water","oak_planks","dark_timber_beam","wooden_fence"} or
                x in (99,103) and z in (107,145,173) and y==1 and b=="stripped_oak_log" or
                support_repairs and y==1 and "air" in (a,b) and
                (a in {"grass","fern","dandelion","poppy","cornflower"} or b in {"grass","fern","dandelion","poppy","cornflower"}),
                (x,y,z,a,b))
    for i,j,h in np.argwhere(np.isin(new.grid,[i for i,k in enumerate(new.palette) if name(k) in allowed-{"road_soil","rutted_road_soil"}])):
        require(new.grid[i,j,h+1]<=1,("partial support",i,j,h))
    for i,j,h in np.argwhere(np.isin(new.grid,[i for i,k in enumerate(new.palette) if "half=lower" in k and ("gate" in k or "door" in k)])):
        require(name(new.palette[new.grid[i,j,h-1]]) in {"rammed_earth","grass_block","oak_planks","spruce_planks","spruce_log","gravel"},("threshold",i,j,h))
    items=set("pottery_basin storage_pot grass_basket wood_trough drying_rack charcoal_ring bronze_slag_pile pottery_litter straw_mat bronze_jue bronze_ding pottery_dou white_pottery_dou lacquer_tray pottery_li jade_cong".split())
    for i,j,h in np.argwhere(np.isin(new.grid,[i for i,k in enumerate(new.palette) if name(k) in items])):
        require(name(new.palette[new.grid[i,j,h-1]]) not in allowed|{"air","<unset>"},("support",i,j,h))
    for x,z in ((-94,130),(-93,132)):
        require("wooden_fence" in key(x,2,z) and "bridge_post_cap" in key(x,3,z),"landing post")
    for x in range(-116,-95):
        for z in (130,132):
            rail=key(x,2,z)
            require("wooden_fence" in rail and ("east=true" in rail)==(x< -96) and ("west=true" in rail)==(x> -116),rail)
            if (x+116)%4==0:require("bridge_post_cap" in key(x,3,z),"pier")
        require(all(key(x,h,131)=="minecraft:air" for h in (2,3)),"pond route")
