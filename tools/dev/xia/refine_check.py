import numpy as np
from build import require
def check_changes(old,new):
    ids={k:i for i,k in enumerate(new.palette)}
    lookup=np.array([ids.get(k,-1) for k in old.palette])
    for i,slab in enumerate(new.grid):
        for j,h in zip(*np.where(lookup[old.grid[i]]!=slab)):
            x,y,z=i+old.min_x,h+old.min_y,j+old.min_z
            a,b=[p.palette[p.grid[i,j,h]].split(":")[-1].split("[")[0] for p in (old,new)]
            ok=(a=="thatch_eave" and b=="thatch_eave" or
                {a,b}=={"air","hanging_oil_lamp"} or
                a=="thatch_block" and b in ("air","hanging_oil_lamp") and 3<=y<=10 or
                b=="hall_beam" and a=="air" and y==13 and -83<=x<=-53 and -106<=z<=-84 or
                b=="palace_door_top" and a in ("air","hall_light","hall_lintel") and -130<=x<=68 and -190<=z<=52 or
                -69<=x<=-67 and z in (-116,-115) and b=="rammed_earth_stairs" and y==z+122 or
                y==0 and z in (-148,-145) and -95<=x<=-41 and "road_soil" in (a,b) or
                y==1 and b=="soybean_crop" and a=="air" or
                x in (98,102) and 24<=z<=48 and y in (1,3) and b in ("stripped_spruce_log","bridge_post_cap") or
                z in (107,145,173) and y==0 and ((x in (99,103) and a==b=="dark_timber_beam") or (x in (100,102) and b=="water")) or
                99<=x<=103 and y<=3 and z in (106,108,144,146,172,174))
            require(ok,f"unexpected change {x,y,z,a,b}")
    def key(x,y,z):
        return new.palette[new.grid[x-new.min_x,z-new.min_z,y-new.min_y]]
    def points(fragment):
        indices=np.argwhere(np.isin(new.grid,[i for i,k in enumerate(new.palette) if fragment in k]))
        return {(i+new.min_x,h+new.min_y,j+new.min_z) for i,j,h in indices}
    doors=points(":wooden_double_door[")
    crowns=points(":palace_door_top[")
    require(len(crowns)==42 and crowns=={(x,y+2,z) for x,y,z in doors if -130<=x<=68 and -190<=z<=52
                and "half=lower" in key(x,y,z)},"palace doors")
    for x,y,z in crowns:
        require(key(x,y,z)==key(x,y-1,z).replace("wooden_double_door","palace_door_top").replace(",half=upper",""),"crown facing")
    for x in range(-69,-66):
        for z in (-116,-115):
            y=z+122
            require("rammed_earth_stairs[facing=south" in key(x,y,z) and all(key(x,y+d,z)=="minecraft:air" for d in (1,2)),"upper north steps")
    for sign in (-1,1):
        for z in (-147,-146,-145):
            for d in range(4,28):
                require(key(-68+sign*d,0,z).endswith(":road_soil"),"wing road")
        for x in (-78,-72,-64,-58):
            require("hanging_oil_lamp" in key(x,12,-95+sign*11),"inner lamps")
        for z in (-101,-95,-89):
            require("hanging_oil_lamp" in key(-68+15*sign,12,z),"lateral lamps")
    for z in (107,145,173):
        for dz in (-1,1):
            for x in range(99,104):
                rail=key(x,2,z+dz)
                require("wooden_fence" in rail and ("east=true" in rail)==(x<103) and ("west=true" in rail)==(x>99),"bridge rail")
        for x in range(100,103):
            for dz in (-1,0,1):
                require(":water[" in key(x,0,z+dz),"bridge channel")
    for x,y,z in points("minecraft:farmland["):
        if y==0 and (66<=x<=136 and 72<=z<=172 or abs(x)<=52 and 165<=z<=183):
            require(any(t in key(x,1,z) for t in ("_crop[","field_ridge[")),f"open planting cell {x,z}")
            require(all("_log[" not in key(x,h,z) for h in range(1,7)),"trunk in farmland")
