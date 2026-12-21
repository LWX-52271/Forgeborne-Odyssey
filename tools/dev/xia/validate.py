"""Checks shared by preview and packaging. Fail before invoking Gradle."""
import json
import re
from contextlib import redirect_stdout

import regression
from build import ASSETS, DEV, JAVA, PY, require, run


def temple(bp):
    def get(x, y, z):
        return bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
    for x in (6, 38):
        for z in (-134, -120, -106):
            for i in range(x-2,x+3):
                for j in range(z-1,z+2):
                    require(get(i,0,j) == "minecraft:air", f"pit covered at {i},0,{j}")
                    require(get(i,-2,j) != "minecraft:air", f"pit floor missing {i},-2,{j}")
            require(any(get(i,-1,z) != "minecraft:air" for i in range(x-2,x+3)),
                    f"no offerings at {x},{z}")
    for z,y in [(-80,1),(-149,6)]:
        for x in (21,22,23):
            for dy,part in enumerate(("lower","upper")):
                key=get(x,y+dy,z)
                require(":wooden_double_door[" in key and "half="+part in key, f"door {x},{y+dy},{z}")

    def expect(x,y,z,name):
        actual = get(x,y,z).split(":")[-1].split("[")[0]
        require(actual == name, f"{x},{y},{z}: {actual}, expected {name}")

    for x in range(21,24):
        for z in range(-161,-79):
            h = 6 if z <= -157 else min(5,max(0,-138-z))
            if -143 <= z <= -139 or z == -157:
                expect(x,h,z,"rammed_earth_stairs")
                require("facing=north" in get(x,h,z), f"stair facing {x},{h},{z}")
            else:
                require(get(x,h,z) != "minecraft:air", f"missing floor {x},{h},{z}")
            for y in (h+1,h+2):
                expect(x,y,z,"wooden_double_door" if z in (-80,-149) else "air")
    for x in (-6,-5,49,50):
        for z in range(-140,-91):
            for y in (1,2):
                expect(x,y,z,"air")
    for x in (4,10,16,20,24,28,34,40):
        require(get(x,5,-146) != "minecraft:air", f"unsupported porch {x}")
        for y,part in enumerate(("foot","post","post","post","capital","beam"),6):
            expect(x,y,-146,"hall_"+part)
    expect(22,8,-165,"bronze_ding")
    for s in (-1,1):
        for dx,y,z,name in [(6,8,-165,"white_pottery_dou"),(8,8,-165,"jade_cong"),
                             (2,7,-162,"bronze_jue"),(4,7,-161,"lacquer_tray")]:
            expect(22+s*dx,y,z,name)
    for x,items in [(6,("bronze_ding","white_pottery_dou","pottery_dou")),
                    (38,("lacquer_tray","storage_pot","white_pottery_dou"))]:
        for z,item in zip((-134,-120,-106),items):
            expect(x-1 if item=="white_pottery_dou" and x==6 else x,-1,z,item)
            for i in (x-3,x+3):
                expect(i,2,z-2,"hall_capital")
                expect(i,3,z-2,"grease_torch")
    for x,starts in [(-8,range(-133,-96,8)),(52,range(-133,-96,8)),
                     (8,range(-164,-157,3)),(36,range(-164,-157,3))]:
        y = 1 if x in (-8,52) else 6
        for z in starts:
            for dz,part in enumerate(("foot","head")):
                expect(x,y,z+dz,"straw_mat")
                state = get(x,y,z+dz)
                require("part="+part in state and "facing=south" in state, f"mat {x},{y},{z+dz}")
    print("PASS: temple axis, stairs, galleries, porch, altar, six pits and 16 paired mats")


def banquet(bp):
    def expect(x, y, z, block, *props):
        key = bp.palette[bp.grid[x-bp.min_x, z-bp.min_z, y-bp.min_y]]
        require(key.split(":")[-1].split("[")[0] == block and all(v in key for v in props),
                f"banquet {x},{y},{z}: {key}, expected {block} {props}")

    def passage(x, z, h, door=None):
        for dy, half in enumerate(("lower", "upper"), 1):
            if door:
                expect(x, h+dy, z, "wooden_double_door", "half="+half, "facing="+door)
            else:
                expect(x, h+dy, z, "air")

    def mat(x, y, z):
        for dz, part in enumerate(("foot", "head")):
            expect(x, y, z+dz, "straw_mat", "part="+part, "facing=south")

    for x in range(21, 24):
        for z in range(-47, 42):
            h = 6 if z <= -46 else 5 if z <= -42 else min(4, max(0, -19-z))
            if -23 <= z <= -20 or z in (-42, -46):
                expect(x, h, z, "rammed_earth_stairs", "facing=north", "half=bottom")
            passage(x, z, h, "south" if z in (-32, 40) else None)
    for z in range(15, 18):
        for x in range(25, 60):
            passage(x, z, 0, "east" if x == 55 else None)
    for x in (-6, -5, 49, 50):
        for z in range(-14, 33):
            passage(x, z, 0)
    for x in (2, 8, 14, 20, 24, 30, 36, 42):
        for y, part in enumerate(("foot","post","post","post","capital","beam"), 5):
            expect(x, y, -29, "hall_"+part)
    for side in (-1, 1):
        for z in (-44, -41, -38):
            for i in (-1, 0, 1):
                mat(22+13*side+i, 5, z)
            expect(22+11*side, 5, z, "hall_table")
        for z in range(-47, -34):
            for dx in (9, 10):
                passage(22+dx*side, z, 4)
        for dx, y, z in [(12,7,-26), (6,8,-43), (12,3,27)]:
            expect(22+dx*side, y-1, z, "hall_capital")
            expect(22+dx*side, y, z, "grease_torch", "lit=true")
        expect(22+10*side, 3, 27, "bronze_ding")
        expect(22+4*side, 7, -47, "bronze_jue")
        expect(22+2*side, 7, -48, "white_pottery_dou")
        expect(22+6*side, 6, -45, "lacquer_tray")
    for z in range(-10, 23, 8):
        mat(-7, 1, z+4)
        expect(-8, 1, z, "storage_pot")
        expect(-8, 1, z+1, "fire_pit_block", "lit=false")
        expect(-8, 1, z+2, "pottery_li")
    for z in (-11, -5, 2, 9, 21):
        for dz, name in enumerate(("bronze_jue", "lacquer_tray", "white_pottery_dou"), -1):
            expect(52, 1, z+dz, "hall_beam")
            expect(52, 2, z+dz, name)
    expect(22, 7, -48, "bronze_ding")
    expect(22, 7, -50, "hall_royal_mat")
    for y, name in enumerate(("water","well_casing","well_casing","well_casing","air","air","air","court_well_axle"), -3):
        expect(44, y, -15, name)
    print("PASS: banquet gates, stairs, aisles, 23 paired mats, dais, kitchen, vessels, lamps and well")


def noble(bp):
    def state(x,y,z):
        return bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]

    def expect(x,y,z,name,*props):
        k = state(x,y,z)
        require(k.split(":")[-1].split("[")[0] == name and all(p in k for p in props),
                f"noble {x},{y},{z}: {k}, expected {name} {props}")

    def passage(x,y,z,door=None):
        for dy,half in enumerate(("lower","upper")):
            if door:
                expect(x,y+dy,z,door,"half="+half,"facing=south")
            else:
                expect(x,y+dy,z,"air")

    def mat(x,y,z,dx=0):
        direction = "facing="+{-1:"west",0:"south",1:"east"}[dx]
        expect(x,y,z,"straw_mat",direction,"part=foot")
        expect(x+dx,y,z+(dx==0),"straw_mat",direction,"part=head")

    for z in (-125,-75):
        expect(110,-1,z,"settlement_core")
    for idx,(start,north,south,width) in enumerate([(-176,6,18,17),(-131,5,17,18),(-86,5,18,23),(-41,5,17,17)]):
        n,front,gate = start+north,start+south,start+39
        for x in range(110,113):
            for z in range(n+7,gate+1):
                if z==front+3:
                    expect(x,1,z,"rammed_earth_stairs","facing=north")
                passage(x,2 if z<=front+3 else 1,z,"wooden_double_door" if z in (gate,front) else None)
        mat(114,1,gate-3)
        for side in (-1,1):
            expect(111+5*side,2,gate-1,"hall_capital")
            expect(111+5*side,3,gate-1,"grease_torch","lit=true")
            for d in ([2,7,12,17,width] if idx==2 else [2,7,12,width]):
                x = 111+side*d
                expect(x,1,front+2,"hall_plinth")
                expect(x,2,front+2,"hall_foot")
                expect(x,5 if idx==0 else 6,front+2,"hall_capital")
            for z in (n,front+1):
                base = 8 if idx==0 else 9
                expect(111+side*width,base,z,"thatch_block")
                expect(111+side*width,base+1,z,"thatch_hip_cap")
            for z in (n+3,n+6,n+9):
                mat(111+side*(width-2),2,z)
            for z in range(n+5,n+8):
                passage(111+side*(width-5),2,z)
            if idx==0:
                cx=111+19*side
                passage(cx,1,start+33,"straw_door")
                for x in (cx-4,cx+4):
                    for dz in (27,29,31):
                        mat(x,1,start+dz)
            if idx==1:
                cx=111+21*side
                passage(cx,1,start+35,"straw_door")
                for dz in range(25,34,2):
                    mat(cx,1,start+dz,side)
                for dz in range(24,35):
                    passage(cx-side,1,start+dz)
            if idx==2 or (idx==3 and side<0):
                x,z=111+20*side,start+(30 if idx==2 else 29)
                mat(x,1,z)
                expect(x+2,1,z,"storage_pot")
                for dx in (-3,3):
                    for dz in (-3,3):
                        expect(x+dx,1,z+dz,"hall_foot")
        expect(111,3,n+4,"bronze_ding")
        expect(110,3,n+4,"jade_cong")
        expect(112,3,n+4,"white_pottery_dou")
    expect(130,0,-12,"water")
    for x in range(113,125):
        passage(x,1,-12)
    for z in (-14,-10):
        expect(124,1,z,"hall_beam")
        expect(124,2,z,"grease_torch","lit=true")
    print("PASS: four noble compounds, gates, porches, rooms, 53 paired mats, pond, pavilions and both cores")


def official(bp):
    def expect(x,y,z,block,*properties):
        key = bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(key.split(":")[-1].split("[")[0] == block and all(p in key for p in properties),
                f"official {x},{y},{z}: {key}, expected {block} {properties}")

    def passage(x,y,z,door=None):
        for dy,half in enumerate(("lower","upper")):
            if door:
                expect(x,y+dy,z,door,"half="+half,"facing=south")
            else:
                expect(x,y+dy,z,"air")

    def mat(x,y,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,y,z+dz,"straw_mat","part="+part,"facing=south")

    for start,front,span,top in [(-176,-158,26,7),(-131,-114,21,6),(-86,-70,22,6)]:
        n = start+5
        for x in range(-192,-187):
            passage(x,1,start+39,"wooden_double_door")
            for z in range(front+4,start+39):
                passage(x,1,z)
        for x in range(-191,-188):
            expect(x,1,front+3,"rammed_earth_stairs","facing=north","half=bottom")
            for z in range(n+5,front+4):
                passage(x,2,z,"wooden_double_door" if z==front else None)
        for side in (-1,1):
            edge = -190+side*span
            for z in (min(n,front-12),front+1):
                expect(edge,top+2,z,"thatch_block")
                expect(edge,top+3,z,"thatch_hip_cap")
            for x in (edge,-190+side*2):
                expect(x,2,front+2,"hall_foot")
                expect(x,top-1,front+2,"hall_capital")
                expect(x,top,front+2,"hall_beam")
            for z in range(n+3,front-2,3):
                mat(edge-2*side,2,z)
            for z in range(n+5,n+8):
                passage(edge-5*side,2,z)
            for dx,z in ((5,front+3),(10,start+38)):
                expect(-190+side*dx,2,z,"hall_capital")
                expect(-190+side*dx,3,z,"grease_torch","lit=true")
        for i,part in enumerate(("lacquer_tray","bronze_jue","jade_cong","bronze_ding",
                                 "white_pottery_dou","bronze_jue","cinnabar_layer")):
            expect(-193+i,3,n+4,part)
    for side in (-1,1):
        cx = -190+side*26
        mat(cx+6*side,1,-143)
        for x in range(cx-1,cx+2):
            for y in (1,2,3):
                z = -139-y
                expect(x,y,z,"rammed_earth_stairs","facing=north","half=bottom")
                passage(x,y+1,z)
            for z in range(-148,-142):
                passage(x,4,z,"wooden_double_door" if z==-144 else None)
        for x in (cx-3,cx,cx+3):
            for z in (-150,-147,-144):
                expect(x,1,z,"hall_foot")
                expect(x,2,z,"hall_post")
        for z in range(-149,-145):
            expect(cx-2,4,z,"storage_pot")
            expect(cx+2,4,z,"grass_basket")
        desk = -190+side*25
        for x in range(desk-8,desk+9,4):
            mat(x,1,-105)
            expect(x,1,-103,"hall_table")
        for z in range(-102,-95):
            passage(desk,1,z,"straw_door" if z==-98 else None)
    for z in (-139,-97,-96):
        for x in range(-216 if z==-139 else -215,-163 if z==-139 else -164):
            passage(x,1,z)
    for x in range(-225,-166):
        for z in (-56,-55):
            passage(x,1,z)
    mat(-208,1,-58)
    for x,name in [(-222,"carpentry_stump"),(-217,"wood_trough"),(-212,"quern")]:
        expect(x,1,-58,name)
    for y,name in enumerate(("water","well_casing","well_casing","well_casing","air","air","air","court_well_axle"),-3):
        expect(-164,y,-58,name)
    for x,name in enumerate(("lacquer_tray","bronze_ding","jade_cong"),-162):
        expect(x,1,-63,"hall_beam")
        expect(x,2,-63,name)
    print("PASS: official halls, gates, granary stairs, offices, shed, well, ritual rack and 29 paired mats")


def check(work, seed, bp, path, stats, cfg):
    for key, wanted in cfg["expected"].items():
        require(stats[key] == wanted, f"{key}: {stats[key]}, expected {wanted}")
    run(work/f"hall-{seed}.log", [*PY, DEV/"xia_hall_check.py",path])
    with (work/f"routes-{seed}.log").open("w", encoding="utf8") as f, redirect_stdout(f):
        regression.run(bp,cfg.get("palace",False),cfg.get("tall",False))
        if cfg.get("lamps"):
            lights(bp)
        if cfg.get("temple"):
            temple(bp)
        if cfg.get("banquet"):
            banquet(bp)
        if cfg.get("noble"):
            noble(bp)
        if cfg.get("official"):
            official(bp)
        if cfg.get('market'):
            market(bp)
        if cfg.get('garden'):
            garden(bp)
        if cfg.get('pottery'):
            pottery(bp)
        if cfg.get('bronze'):
            bronze(bp)
        if cfg.get('stone'):
            stone(bp)
        if cfg.get('textile'):
            textile(bp)
        if cfg.get('homes'):
            homes(bp)
        if cfg.get('courts'):
            courts(bp)
        if cfg.get('terrace'):
            terrace(bp)
        if cfg.get('farm'):
            farm(bp,cfg.get("repairs",False))
        if cfg.get('rites'):
            rites(bp)
        if cfg.get('lanes'):
            lanes(bp, cfg.get('wells', False), cfg.get('paired',False))
        if cfg.get('dwellings'):
            dwellings(bp)
        if cfg.get('cityplan'):
            cityplan(bp)


def block_files(blocks):
    """For palace components with a directional, single-box shape."""
    names = ["court_well_axle","palace_coffer","palace_headrest","foundry_hide_bellows","bone_blank_tray","ramie_reel","reed_shutter",*blocks]
    registry=(JAVA/"core/registration/ModBlocks.java").read_text("utf8")
    for name in set(names):
        match=re.search(r'BLOCKS.register\("'+re.escape(name)+r'",(.*?);',registry,re.S)
        require(match and match[1].count("Block.box(")==1 and "Shapes." not in match[1],
                f"check registration and single box: {name}")
        states=json.loads((ASSETS/f"blockstates/{name}.json").read_text("utf8"))["variants"]
        for turn,direction in enumerate(("north","east","south","west")):
            variant=states["facing="+direction]
            require(variant.get("y",0)==turn*90,f"{name}: rotation {direction}")
            model=variant["model"].split(":")[1]
            data=json.loads((ASSETS/f"models/{model}.json").read_text("utf8"))
            for texture in data["textures"].values():
                require((ASSETS/("textures/"+texture.split(":")[1]+".png")).is_file(),texture)
            for element in data["elements"]:
                require(all(a<b for a,b in zip(element["from"],element["to"])),model)
                for face in element["faces"].values():
                    require(face["texture"].lstrip("#") in data["textures"],model)
        for lang in ("en_us","zh_cn"):
            labels=json.loads((ASSETS/f"lang/{lang}.json").read_text("utf8"))
            require(labels.get("block.forgeborneodyssey."+name),f"{name}: {lang}")


def market(bp):
    def expect(x,y,z,block,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==block and all(p in k for p in props),
                f"market {x},{y},{z}: {k}, expected {block} {props}")

    def clear(x,z):
        for y in (1,2):
            expect(x,y,z,"air")

    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","part="+part,"facing=south")
            expect(x,2,z+dz,"air")

    for x in range(-232,-141):
        for z in (-32,44) if x<=-148 else ():
            clear(x,z)
        for z in range(-2,3):
            clear(x,z)
            expect(x,0,z,"road_soil")
    for z in range(-32,45):
        for x in (-232,-148,-227,-154,*range(-208,-205),*range(-174,-171),*range(-192,-187)):
            clear(x,z)
        for x in range(-192,-187):
            expect(x,0,z,"road_soil")
    for z in (-20,20,33):
        for x in range(-231,-148):
            clear(x,z)
    for x,sign,widths,items in [
        (-218,1,[6,5,7,5,6],["pottery_li","bronze_ding","pottery_basin","stone_mortar","grass_basket"]),
        (-163,-1,[5,7,5,6,5],["quern","white_pottery_dou","loom","lacquer_tray","pottery_basin"])]:
        for z,w,item in zip((-27,-14,13,27,39),widths,items):
            expect(x-2*sign,1,z-2,item)
            for dx in range(-w,w+1):
                if dx!=sign*(w-1):
                    clear(x+dx,z)
            for d in (-1,1):
                mat(x+2*d,z+1)
                for px in (x-w,x,x+w):
                    expect(px,1,z+d*3,"post_base")
                    expect(px,2,z+d*3,"timber_pillar","axis=y")
                    expect(px,5 if w>5 else 4,z+d*3,"hall_beam")
                    if w==5:
                        expect(px,7,z,"dark_oak_slab","type=bottom")
                for i in range(w-2,w+1):
                    clear(x+sign*i,z+d*2)
    for x in (-210,-176):
        mat(x,-4)
    for x,z in ((-212,-5),(-178,-5),(-202,6),(-179,6)):
        for dx in range(-3,4):
            for dz in range(-2,3):
                expect(x+dx,4,z+dz,"woven_awning")
    for y,name in enumerate(("water","well_casing","well_casing","well_casing","air","air","air","court_well_axle"),-3):
        expect(-182,y,39,name)
    for d in (-2,2):
        for i in range(-2,3):
            clear(-182+d,39+i)
            clear(-182+i,39+d)
            expect(-182+d,0,39+i,"gravel")
            expect(-182+i,0,39+d,"gravel")
    for x,z,tool in ((-200,-29,"pottery_basin"),(-181,-24,"stone_mortar"),(-202,15,"storage_pot"),(-180,16,"loom")):
        expect(x+3,1,z+1,tool)
        for dx in range(-2,3):
            clear(x+dx,z)
            expect(x+dx,3,z,"woven_awning")
    expect(-177,1,38,"wood_trough")
    print("PASS: market streets, ten shops, 22 paired mats, four canopies and well")

def garden(bp):
    def expect(x,y,z,block,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==block and all(p in k for p in props),
                f"garden {x},{y},{z}: {k}, expected {block} {props}")

    def clear(x,z,y=1):
        for h in (y,y+1):
            expect(x,h,z,"air")

    # A square of four road blocks must fit around the whole circuit.
    road=set()
    for x in range(85,124):
        for z in range(16,53):
            key=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,-bp.min_y]]
            if key.endswith(":road_soil"):
                clear(x,z)
                road.add((x,z))
    free={(x,z) for x,z in road if {(x+1,z),(x,z+1),(x+1,z+1)}<=road}
    for start,targets,z0,z1 in [((85,25),[(99,20),(122,17)],16,26),
                                ((85,45),[(99,50),(122,45)],44,52),
                                ((85,25),[(85,45)],24,46)]:
        seen=set()
        todo=[start]
        while todo:
            x,z=todo.pop()
            if (x,z) in seen or (x,z) not in free or not z0<=z<=z1:
                continue
            seen.add((x,z))
            todo.extend(((x-1,z),(x+1,z),(x,z-1),(x,z+1)))
        require(set(targets)<=seen,f"garden path interrupted: {set(targets)-seen}")
    for x,z in ((95,19),(105,46),(119,30),(119,42)):
        expect(x,1,z,"hall_foot")
        expect(x,2,z,"hall_capital")
        expect(x,3,z,"grease_torch","lit=true")
    for z in range(59):
        for x in range(124,131):
            clear(x,z)
    for x in range(99,102):
        for z in range(19,53):
            if z in (23,24,48,49):
                expect(x,0,z,"rammed_earth")
            if z in (23,49):
                expect(x,1,z,"oak_stairs","half=bottom","facing="+("south" if z==23 else "north"))
            elif 24<=z<=48:
                expect(x,1,z,"oak_planks")
            else:
                expect(x,0,z,"road_soil")
                clear(x,z)
            clear(x,z,2)
    for x in (98,102):
        for z in range(24,49):
            expect(x,2,z,"wooden_fence","east=false","west=false")
            if (z-24)%4==0:
                for y in (-1,0):
                    expect(x,y,z,"oak_log","axis=y")
    for x in (99,100,101):
        for z in range(29,44):
            expect(x,0,z,"water")
    for x,z in ((91,30),(92,30),(93,31),(90,37),(91,38),(105,42),(107,43),(108,43),(109,41)):
        expect(x,0,z,"water")
    for x,z,wx,wz,h in ((88,30,89,30,2),(93,26,93,27,1),(106,45,106,44,2),(111,43,110,43,1)):
        expect(wx,0,wz,"water")
        expect(x,0,z,"grass_block")
        for y in range(1,h+1):
            expect(x,y,z,"sugar_cane")
    for x in (117,118):
        for z in [*range(18,34),*range(39,46)]:
            clear(x,z)
    for x in range(114,124):
        clear(x,35 if x>=117 else 36)
    clear(117,36)
    for z in (35,36,37):
        expect(113,1,z,"oak_stairs","facing=west")
        for x in range(110,114):
            clear(x,z,2)
    for x,z in ((115,34),(115,38),(118,36)):
        for d,p in enumerate(("foot","head")):
            expect(x,1,z+d,"straw_mat","part="+p,"facing=south")
            clear(x,z+d,2)
    for z,item in ((34,"white_pottery_dou"),(38,"lacquer_tray")):
        expect(116,1,z,"hall_beam")
        expect(116,2,z,item)
    for x in (114,116,120,122):
        for z in (32,40):
            for y,k in enumerate(("hall_foot","hall_post","hall_post","hall_capital","hall_beam"),1):
                expect(x,y,z,k)
    print("PASS: garden through routes, bridge stairs, piers, shallows, deck, pavilion frame, three mats and tables")


def pottery(bp):
    def expect(x,y,z,block,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==block and all(p in k for p in props),
                f"pottery {x},{y},{z}: {k}, expected {block} {props}")

    def clear(x,z):
        for y in (1,2):
            expect(x,y,z,"air")

    def mat(x,z):
        for d,p in enumerate(("foot","head")):
            expect(x,1,z+d,"straw_mat","part="+p,"facing=south")
            expect(x,2,z+d,"air")

    for z in range(88,97):
        for x in range(-9,-2):
            clear(x,z)
    for z in (91,92):
        for x in range(-22,3):
            clear(x,z)
    for x in range(-54,-8):
        for z in range(82,85):
            clear(x,z)
    for z in range(81,108):
        for x in (-22,-21):
            clear(x,z)
    for x,y,z in ((-52,2,98),(-32,1,98),(-42,1,111)):
        for dx in (-1,0,1):
            expect(x+dx,y,z,"wooden_double_door","half=lower")
            expect(x+dx,y+1,z,"wooden_double_door","half=upper")
            clear(x+dx,z+2)
    expect(-42,0,104,"well_casing")
    # Remove every fragment of the workshop wall but retain the three household
    # fixtures that occupied its lower course. Verify a continuous path behind them.
    fixtures={(-51,108):"grass_basket",(-34,108):"stone_mortar",(-54,105):"storage_pot"}
    for x,z in [*((x,108) for x in range(-54,-23)),*((-54,z) for z in range(100,108))]:
        expect(x,1,z,fixtures.get((x,z),"air"))
        expect(x,2,z,"air")
        expect(x,3,z,"air")
    for x in range(-55,-23):
        clear(x,109)
    for z in range(100,110):
        clear(-55,z)
    expect(-12,1,80,"storage_pot")
    expect(-11,1,80,"pottery_basin")
    for x in range(-50,-46):
        expect(x,1,80,"water")
        expect(x,0,80,"clay")
        for z in (79,81):
            expect(x,1,z,"clay")
    for x in (-42,-37,-32):
        expect(x,1,78,"spruce_planks")
        expect(x-1,1,79,"clay")
        expect(x-1,2,78,"pottery_li" if x==-37 else "pottery_dou")
        expect(x,1,79,"pottery_wheel","wood=oak")
        expect(x+1,1,79,"pottery_basin")
        clear(x,80)
        expect(x,1,81,"woven_awning")
    mat(-42,90)
    for x in range(-44,-27,4):
        mat(x,103)
    for x in range(-25,-20):
        expect(x,1,78,"drying_rack")
        expect(x,4,78,"woven_awning")
        clear(x,79)
        clear(x,80)
    for x,z,stage in ((-18,86,0),(-13,86,1),(-18,93,2),(-13,93,0)):
        expect(x,1,z,"pit_kiln","facing=south","stage="+str(stage))
        expect(x+1,1,z,"kiln_ash_pile")
        expect(x,1,z+1,"charcoal_ring")
        clear(x,z+2)
        for y in range(2,12):
            expect(x,y,z,"air")
    for x in (-45,-40,-35,-28):
        for z in (77,81):
            expect(x,1,z,"post_base")
            expect(x,4,z,"timber_pillar")
            expect(x,5,z,"hall_beam")
    for x in range(-20,-11):
        expect(x,7,104,"dark_oak_slab","type=bottom")
        clear(x,104)
    for z,item in ((84,"white_pottery_dou"),(86,"pottery_basin"),(87,"pottery_dou"),
                   (98,"pottery_li"),(100,"pottery_basin"),(102,"storage_pot")):
        expect(-6,1,z,"spruce_planks")
        expect(-6,2,z,item)
    expect(-11,1,96,"pottery_wheel")
    print("PASS: clay pool, four wheels, six surviving paired mats and H10, drying, kilns, clear hauling lanes and street tables")


def preserved_positions(old,new,stage=None):
    import numpy as np
    def positions(bp):
        ids=[i for i,k in enumerate(bp.palette) if
             (":straw_mat[" in k and "part=foot" in k) or ":settlement_core" in k or ":village_core" in k or
             ("door[" in k and "half=lower" in k)]
        result={}
        for x,z,y in np.argwhere(np.isin(bp.grid,ids)):
            result[(int(x+bp.min_x),int(y+bp.min_y),int(z+bp.min_z))]=bp.palette[bp.grid[x,z,y]]
        return result
    before,after=positions(old),positions(new)
    if stage=="palace1":
        for x in range(-69,-66):
            key=before.pop((x,1,-136))
            require(":wooden_double_door[" in key and "facing=south" in key and (x,1,-140) not in before, key)
            before[x,1,-140]=key
    if stage=="cityfinal1":
        for x,y,z,dx in [(-80,6,47,1),(-58,6,47,-1),(-80,6,53,1),(-58,6,53,-1),(-45,1,107,-1),(-52,1,157,1),(-40,1,157,1)]:
            prev=before[x,y,z]
            require(prev=="forgeborneodyssey:straw_mat[facing=south,part=foot,occupied=false]",prev)
            before[x,y,z]=prev.replace("south","east" if dx==1 else "west")
            for b,expected in [(old,"minecraft:air"),(new,before[x,y,z].replace("part=foot","part=head"))]:
                require(b.palette[b.grid[x+dx-b.min_x,z-b.min_z,y-b.min_y]]==expected,expected)
    if before!=after:
        raise ValueError(f"bed, door or core changed: {list(before.items() ^ after.items())[:3]}")


def bronze(bp):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"bronze {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    for x in range(8,35):
        for z in range(93,96): clear(x,z)
    for x in (32,33,34):
        for z in range(80,107): clear(x,z)
    for x in range(35,42):
        for z in (90,91): clear(x,z)
    for x in (17,22,27):
        expect(x,1,84,"coal_block")
        expect(x,2,84,"crucible")
        expect(x-1,1,84,"foundry_hide_bellows","facing=east")
        clear(x-1,85)
    for x in (20,24): mat(x,91)
    for x,z,item in [(41,89,"cast_mold"),(44,90,"cast_mold"),(43,92,"pottery_mold"),(42,92,"bronze_slag_pile")]:
        expect(x,0,z,"clay")
        expect(x,1,z,item)
    for x in range(35,49):
        for z in (100,101): clear(x,z)
    for z in range(80,85): expect(53,2,z,"bronze_ding" if z==82 else "bronze_jue")
    for x,item in [(37,"pottery_mold"),(41,"cast_mold"),(44,"crucible")]: expect(x,2,99,item)
    for x in range(21,24):
        for z in range(96,107): clear(x,z)
    expect(17,1,102,"coal_block")
    expect(27,2,102,"spruce_log","axis=x")
    for x in range(8,16):
        for z in (91,92): clear(x,z)
    print("PASS: foundry hearths, bellows, sand bed, mould store, display, mats and routes")


def stone(bp):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"stone {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    for x,z in ((-25,133),(-19,133),(-34,148),(-24,148)): mat(x,z)
    for x in range(-53,-11):
        for z in (139,140,141): clear(x,z)
    for x in (-33,-32,-31):
        for z in range(121,143): clear(x,z)
    for x in range(-18,-7):
        for z in (133,134):
            clear(x,z)
    for x in range(-49,-33):
        for z in (128,129): clear(x,z)
    for x in range(-28,-11):
        for z in (131,132): clear(x,z)
    for x in (-25,-22,-18):
        expect(x,1,127,"carpentry_stump")
        expect(x,2,124,"bone_blank_tray","facing=south")
    for x in (-24,-21): expect(x,1,130,"wood_trough")
    for x,item in ((-45,"stone_mortar"),(-42,"quern"),(-39,"grindstone")): expect(x,1,133,item)
    for x in range(-44,-13,5):
        expect(x,1,143,"stone")
        expect(x,2,143,"grindstone")
    for x in range(-53,-45):
        for z in (146,147,148): clear(x,z)
    for x in range(-45,-30):
        for z in (146,147): clear(x,z)
    for x in range(-33,-8): clear(x,145)
    expect(-27,1,147,"birch_log")
    for x in (-28,-23,-17,-12):
        for z in (123,138):
            for y,part in enumerate(("foot","post","post","capital","beam"),1):
                expect(x,y,z,"hall_"+part)
    print("PASS: both stone and bone sheds, tool access, grinding pedestals, birch, four mats and timber lane")


def textile(bp):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"textile {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    for x in range(16,29,3):
        mat(x,126)
        expect(x,1,128,'loom','wood=oak','facing=south')
        expect(x+1,1,128,'ramie_reel','facing=south')
    for x in (37,41,45,49): expect(x,1,136,'hide_frame','stage=0')
    for x in (38,42,46,49): expect(x,1,141,'tannery_vat')
    for x in range(15,28,4): mat(x,143)
    for x in range(8,34): clear(x,134)
    for z in range(121,151): clear(32,z)
    for x in range(34,52): clear(x,138)
    for x in (13,18,24,30):
        for z in (122,135): expect(x,1,z,'hall_foot')
    for x in (34,39,44,51):
        for z in (133,146): expect(x,1,z,'hall_foot')


def homes(bp):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"homes {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    def seats(x0,x1,z0,z1,y0,y1,count):
        found=0
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                for y in range(y0,y1+1):
                    key=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
                    if ":straw_mat[" in key and "part=foot" in key:
                        expect(x,y,z+1,'straw_mat','part=head','facing=south')
                        found+=1
        require(found==count,f"seats {x0}: {found} != {count}")
    seats(-228,-155,70,81,0,1,22)
    for x in (-224,-223,-222):
        for y in (0,1,2): expect(x,y,79,"air")
    for x in (-176,-175,-174):
        for z in range(78,82): clear(x,z)
    for x in (-206,-201,-193,-188): expect(x,1,79,"hall_plinth")
    for x in (-162,-159): expect(x,1,74,"pottery_wheel")
    for x in (-165,-164,-162,-159,-157,-155): expect(x,2,80,"pottery_li")
    clear(-160,80)
    for x in (-165,-161,-157,-155):
        for z in (71,81): expect(x,3,z,"spruce_log")


def courts(bp):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"courts {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    def seats(x0,x1,z0,z1,y0,y1,count):
        found=0
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                for y in range(y0,y1+1):
                    key=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
                    if ":straw_mat[" in key and "part=foot" in key:
                        expect(x,y,z+1,'straw_mat','part=head','facing=south')
                        found+=1
        require(found==count,f"seats {x0}: {found} != {count}")
    seats(-231,-205,89,110,1,1,10)
    seats(-201,-165,89,112,1,1,26)
    seats(-94,-80,121,131,1,2,7)
    for z in range(100,112): clear(-218,z)
    for z in range(99,112): clear(-193,z)
    for z in range(96,108): clear(-172,z)
    for x in (-175,-171,-167,-165):
        expect(x,1,96,"dark_timber_beam","axis=y")
        expect(x,3,96,"spruce_log")
    for x in range(-99,-94):
        for y in (2,3): expect(x,y,131,"air")
    expect(-92,1,131,'oak_stairs','facing=west')
    expect(-95,2,132,'pottery_basin')
    for x in range(-92,-84): clear(x,133)


def terrace(bp):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"terrace {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    def seats(x0,x1,z0,z1,y0,y1,count):
        found=0
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                for y in range(y0,y1+1):
                    key=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
                    if ":straw_mat[" in key and "part=foot" in key:
                        expect(x,y,z+1,'straw_mat','part=head','facing=south')
                        found+=1
        require(found==count,f"seats {x0}: {found} != {count}")
    seats(-230,-202,120,134,1,1,15)
    mat(-171,128)
    seats(-131,-101,89,111,1,1,19)
    seats(-59,-25,89,106,1,2,14)
    expect(-45,1,107,"straw_mat","part=foot")
    clear(-45,108)
    for x in (-183,-182,-181):
        for y in (1,2,3):
            expect(x,y,137-y,"rammed_earth_stairs","facing=north","half=bottom")
            for dy in (1,2): expect(x,y+dy,137-y,"air")
        for z in range(125,133):
            for y in (4,5): expect(x,y,z,"air")
    for z in range(131,144): clear(-216,z)
    for y,name in enumerate(("water","well_casing","well_casing","well_casing","air","air","air","court_well_axle"),-3):
        expect(-42,y,104,name)
    for z in (103,105): expect(-42,4,z,"air")


def farm(bp,repairs=False):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"farm {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    for z in range(76,181): expect(101,0,z,"water")
    for z in (107,145,173):
        for x in range(99,104):
            if repairs and x in (99,103):
                expect(x,1,z,"stripped_oak_log","axis=z")
            else:
                expect(x,1,z,"spruce_planks")
            for y in (2,3): expect(x,y,z,"air")
        for x,d in ((98,"east"),(104,"west")):
            expect(x,1,z,"oak_stairs","facing="+d)
            expect(x,2,z,"air")
    for x,z in ((96,88),(106,122),(96,158)):
        expect(x,1,z,"wood_trough")
        for dz in range(-3,4):
            for lane in ((97,98) if x==96 else (104,105)): clear(lane,z+dz)
    for x,z in ((113,176),(118,182),(123,178)): mat(x,z)
    for x in range(108,121): clear(x,179)
    for x in (113,117,121): expect(x,2,180,"storage_pot")
    expect(70,-1,105,"village_core")


def rites(bp):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"rites {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    def seats(x0,x1,z0,z1,y0,y1,count):
        found=0
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                for y in range(y0,y1+1):
                    key=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
                    if ":straw_mat[" in key and "part=foot" in key:
                        expect(x,y,z+1,'straw_mat','part=head','facing=south')
                        found+=1
        require(found==count,f"seats {x0}: {found} != {count}")
    for x in (-89,29):
        seats(x-15,x+15,-226,-216,3,3,12)
        for dx in (-17,-12,-7,-3,3,7,12,17):
            expect(x+dx,3,-213,"hall_foot")
            expect(x+dx,4,-213,"hall_post")
        for dx in range(-2,3):
            for y in (1,2):
                expect(x+dx,y,-210-y,"rammed_earth_stairs","facing=north")
        for z in range(-220,-214):
            for y in (3,4): expect(x,y,z,"air")
        expect(x,4,-225,"bronze_ding")
    for c,zc in ((-30,-207),(-187,-206)):
        for z in range(zc-3,zc+2):
            for x in range(c-1,c+2): clear(x,z)
    for y in (1,2,3):
        for x in range(-32,-27): expect(x,y,-222-4*y,"rammed_earth_stairs","facing=north")
    for x in range(-190,-183):
        for y in (-2,-1,0): expect(x,y,-234+y,"rammed_earth_stairs","facing=south")
    for x in range(-188,-185):
        expect(x,-2,-241,"oak_stairs","facing=north")
        for y in (-1,0,1): expect(x,y,-241,"air")
    expect(-187,-1,-244,"bronze_ding")
    expect(-30,4,-241,"bronze_ding")
    for x in (-219,-155):
        for z in (-258,-246,-234,-222):
            expect(x,5,z,"dark_timber_beam")
            for dx in (-2,2): expect(x+dx,2,z+4,"pottery_li")
    for x in (-194,-191,-183,-180): expect(x,1,-247,"spruce_log")
    for x in (-54,-6):
        for z in range(-256,-212): clear(x,z)


def lanes(bp, relocated=False, paired=False):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"lanes {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    import numpy as np
    for x,z in [[-143,-203],[-133,-193],[69,-203],[79,-193],[-143,59],[-133,69],[69,59],[-73,69],[-63,69]]:
        expect(x,1,z,"hall_plinth")
        expect(x,4,z,"grease_torch","lit=true")
    moved = relocated
    if relocated:
        for x,z in ((-201,112),(-106,168),(-88,103),(-42,104),(-75,28),(-56,-144),(-164,-58),(-182,39),(44,-15)):
            expect(x,-3,z,"water")
            for y in (-2,-1,0): expect(x,y,z,"well_casing")
            for y in (1,2,3): expect(x,y,z,"air")
        for x in range(-202,-199):
            for z in range(111,114):
                if (x,z)!=(-201,112): expect(x,1,z,"dark_timber_beam" if x!=-201 and z!=112 else "well_paving")
        expect(-204,1,112,"dark_timber_beam")
        for ax in range(-210,-196): clear(ax,116)
        print("PASS: all nine well shafts, wall corner and relocated apron")
    for x,z in ((-201,112) if moved else (-204,112),(-106,168),(-88,103)):
        expect(x,4,z,"court_well_axle","facing=east")
        if x == -201: mat(-201,114)
        else: mat(x+3,z+2)
    for x in range(-238,144):
        for z in (64,-198): clear(x,z)
    for x,lo,hi in ((-138,-201,185),(74,-201,61),(-68,61,185)):
        for z in range(lo,hi+1): clear(x,z)
    for x in range(-57,-23): clear(x,156)
    for x in range(-55,-27,3):
        mat(x,158)
        expect(x,1,154,"drying_rack")
    # Count actual pairs. Keep the seven inherited conflicts visible until their layout is decided.
    missing=set()
    for kind,part in (("straw_mat","part=foot"),("door","half=lower")):
        ids=[i for i,k in enumerate(bp.palette) if kind+"[" in k and part in k]
        for i,j,k in np.argwhere(np.isin(bp.grid,ids)):
            x,y,z=int(i+bp.min_x),int(k+bp.min_y),int(j+bp.min_z)
            key=bp.palette[bp.grid[i,j,k]]
            if kind=="door":
                expect(x,y+1,z,key.split(":")[-1].split("[")[0],"half=upper")
                continue
            d=next(d for d in ("north","east","south","west") if "facing="+d in key)
            dx,dz={"north":(0,-1),"south":(0,1),"east":(1,0),"west":(-1,0)}[d]
            head=bp.palette[bp.grid[i+dx,j+dz,k]]
            if ":straw_mat[" not in head or "part=head" not in head or "facing="+d not in head:
                missing.add((x,y,z))
    if paired:
        require(not missing, f"Incomplete seats: {missing}")
        ids=[i for i,k in enumerate(bp.palette) if ":straw_mat[" in k]
        require(np.isin(bp.grid,ids).sum()==710,"expected exactly 710 mat halves")
        print("PASS: five avenue axes, all doors, 355 complete mats")
        return
    require(missing=={(-80,6,47),(-58,6,47),(-80,6,53),(-58,6,53),(-45,1,107),(-52,1,157),(-40,1,157)},f"review unresolved mats: {missing}")
    print("PASS: five avenue axes and door pairs. 348 complete mats, 7 known incomplete mats",sorted(missing))


def dwellings(bp):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"dwellings {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    for w,e,n,s,y in [(-228,-218,70,79,0),(-207,-187,70,77,1),(-182,-168,70,77,1),(-228,-208,89,99,1),(-201,-185,89,98,1),(-90,-80,121,131,1),(-228,-202,120,130,1),(-187,-177,123,133,4),(-129,-111,89,99,1),(-59,-45,89,98,2),(-39,-25,89,98,1)]:
        c=(w+e)//2
        expect(w,max(2,y+1),n+2,'reed_shutter','facing=west')
        expect(e,max(2,y+1),n+2,'reed_shutter','facing=east')
        expect(c+(2 if c==-85 else 3),max(2,y+1),s,'reed_shutter','facing=south')
        for x in (w,e):
            for z in (n,s):
                for level in (y,y+1):
                    key=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,level-bp.min_y]]
                    require('stripped_' in key and 'axis=y' in key,f"open corner at {x},{level},{z}")
    for x,z in [(-165,71),(-231,103),(-212,103),(-179,89),(-196,126),(-108,103),(-152,160)]:
        expect(x,4,z,'oak_slab','type=bottom')
    for x in (-231,-205):
        for y in range(5,9): expect(x,y,102,"air")


def cityplan(bp):
    def expect(x,y,z,name,*props):
        k=bp.palette[bp.grid[x-bp.min_x,z-bp.min_z,y-bp.min_y]]
        require(k.split(":")[-1].split("[")[0]==name and all(prop in k for prop in props),
                f"cityplan {x},{y},{z}: {k}, expected {name} {props}")
    def clear(x,z):
        for y in (1,2): expect(x,y,z,"air")
    def mat(x,z):
        for dz,part in enumerate(("foot","head")):
            expect(x,1,z+dz,"straw_mat","facing=south","part="+part)
    from collections import deque
    import numpy as np
    for x,z in ((-216,-189),(-173,-190),(-214,50),(-171,50),(70,181)):
        expect(x,1,z,"spruce_planks")
    for x,z in ((-105,76),(-153,98),(93,-190),(129,-186)): expect(x,1,z,"wood_trough")
    for x,z in ((-218,-192),(-176,-192),(100,-193),(-216,48),(-173,48),(-161,92),(-107,70),(68,176)):
        expect(x,1,z,"hall_foot")
        expect(x,2,z,"hall_post")
    # Actual two-block clear routes over paved ground, no diagonals, water or grass shortcuts.
    ids=[i for i,k in enumerate(bp.palette) if k.split(':')[-1].split('[')[0] in
         ('road_soil','rutted_road_soil','rammed_earth','gravel','oak_planks','spruce_planks','surface_cobblestone_block')]
    a=bp.palette.index("minecraft:air")
    g=bp.grid
    walk=np.isin(g[:,:,-bp.min_y],ids) & (g[:,:,1-bp.min_y]==a) & (g[:,:,2-bp.min_y]==a)
    seen=set()
    queue=deque([(-138,64)])
    while queue:
        x,z=queue.popleft()
        if (x,z) in seen or not walk[x-bp.min_x,z-bp.min_z]: continue
        seen.add((x,z))
        queue.extend(((x-1,z),(x+1,z),(x,z-1),(x,z+1)))
    targets=[(-246,-198),(147,-198),(-246,190),(147,190),(-68,64),(-190,0),(-30,-203),(-187,-203),
             (-210,-185),(-167,-185),(111,-185),(-208,53),(-169,53),(-156,100),(-99,74),(78,179),
             (-190,-136),(-190,-91),(-190,-46),(111,-136),(111,-91),(111,-46),(111,-1),
             (127,53),(137,145),(0,113),(-138,147),(-190,59)]
    require(not set(targets)-seen,f"disconnected paved approaches: {sorted(set(targets)-seen)}")
    print(f"PASS: {len(targets)} paved destinations connected to west avenue")
    for x,z in ((-215,-191),(-173,-191),(103,-192),(71,183)): expect(x,2,z,"reed_shutter")


def lights(bp):
    import numpy as np
    def points(fragment):
        ids=[i for i,k in enumerate(bp.palette) if fragment in k]
        return np.argwhere(np.isin(bp.grid,ids))
    lamps=points(":hanging_oil_lamp[")
    bases=points(":grease_torch[lit=true")
    beds=points("part=foot")
    for i,j,h in lamps:
        above=bp.palette[bp.grid[i,j,h+1]]
        require(any(k in above for k in (":hall_beam","_planks",":thatch_block","_log[")),above)
        for y in (h-1,h-2): require(bp.palette[bp.grid[i,j,y]]=="minecraft:air","low hanging lamp")
    def near(sources):
        return sum(int(abs(sources-p).sum(axis=1).min()<=10) for p in beds)
    before=near(bases)
    after=near(np.vstack((bases,lamps)))
    require(after>before and len(beds)==355,"bed light coverage")
    print(f"PASS: {len(lamps)} lamps with headroom; beds within 10 blocks of a source {before} -> {after} / 355 (distance only)")
