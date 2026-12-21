"""Offline survival checks for every block type used in the capital."""
from collections import Counter
import numpy as np
from build import require


WILD = {"grass", "fern", "dandelion", "poppy", "cornflower"}
SOIL = {"grass_block", "dirt", "coarse_dirt", "podzol", "rooted_dirt", "moss_block", "mud", "farmland"}
CROPS = {"millet_crop", "broomcorn_millet_crop", "soybean_crop", "rice_crop"}
DOORS = {"xia_gate", "xia_gate_part", "straw_door", "wooden_double_door"}
LEAVES = {"oak_leaves", "birch_leaves", "azalea_leaves"}
FALLING = {"sand", "gravel"}
CARPETS = {"brown_carpet", "white_carpet"}

# Verified full support shapes from the registered blocks. Partial supports are
# handled explicitly below according to the dependent block's own predicate.
FULL = set("""grass_block dirt coarse_dirt stone andesite clay sand gravel coal_block
    oak_planks spruce_planks birch_planks dark_oak_planks oak_log spruce_log birch_log
    oak_wood stripped_oak_log stripped_spruce_log rammed_earth hall_foot hall_beam
    hall_capital hall_coping hall_plinth pale_daub_wall mud_wall""".split())
SLABS = {"oak_slab", "spruce_slab", "dark_oak_slab", "cobblestone_slab", "rammed_earth_slab"}
STAIRS = {"oak_stairs", "spruce_stairs", "rammed_earth_stairs"}
ROAD = {"road_soil", "rutted_road_soil"}

# These remaining registered types have no placement-survival or falling
# predicate. Their visual support is covered by the existing model/structure QA.
STATIC = set("""air water ash_litter bone_blank_tray bridge_post_cap bronze_ding bronze_jue
    bronze_slag_pile carpentry_stump cast_mold charcoal_ring cinnabar_layer court_well_axle
    crucible dark_timber_beam drying_rack fire_pit_block formwork_earth_wall foundry_hide_bellows
    grass_basket grindstone hall_border hall_door_leaf hall_eave hall_light hall_lintel
    hall_panel hall_post hall_royal_mat hall_seal hall_seat hall_table hall_thatch
    hall_wings hanging_oil_lamp hide_frame jade_cong kiln_ash_pile lacquer_tray loom
    palace_coffer palace_headrest pit_kiln post_base pottery_basin pottery_dou pottery_li
    pottery_litter pottery_mold pottery_wheel quern ramie_reel reed_shutter settlement_core
    stone_mortar storage_pot tannery_vat thatch_block thatch_eave thatch_eave_corner
    thatch_hip_cap thatch_hip_cap_upper thatch_ridge_cap thatch_roof thatch_roof_ridge
    thatch_roof_upper timber_lattice timber_pillar turquoise_blank_pile turquoise_raw_pile
    village_core wattle_daub wattle_daub_wall well_casing well_paving white_pottery_dou
    wood_trough wooden_fence woven_awning""".split())


def name(key):
    return key.split("[",1)[0].split(":")[-1]


def full_top(key):
    block=name(key)
    return (block in FULL or block in SLABS and ("type=top" in key or "type=double" in key)
            or block in STAIRS and "half=top" in key)


def center_top(key):
    return full_top(key) or name(key) in {"dark_timber_beam", "timber_pillar"} and "axis=y" in key


def audit(bp):
    palette=bp.palette
    names=[name(k) for k in palette]
    counts=np.bincount(bp.grid.ravel(),minlength=len(palette))
    active={names[i] for i,n in enumerate(counts) if n}
    checked=WILD|CROPS|DOORS|LEAVES|FALLING|CARPETS|{"field_ridge","grease_torch","straw_mat","sugar_cane","farmland"}
    require(active <= checked|FULL|SLABS|STAIRS|ROAD|STATIC, f"unreviewed survival types: {sorted(active-(checked|FULL|SLABS|STAIRS|ROAD|STATIC))}")
    totals=Counter()
    grid=bp.grid

    def key(x,z,y):
        if 0<=x<bp.size_x and 0<=z<bp.size_z and 0<=y<bp.size_y:
            return palette[grid[x,z,y]]
        return "minecraft:air"

    for x,z,y in np.argwhere(np.isin(grid,[i for i,k in enumerate(names) if k in checked])):
        state=key(x,z,y)
        block=name(state)
        base=key(x,z,y-1)
        below=name(base)
        totals[block]+=1
        if block in WILD:
            valid=below in SOIL
        elif block in CROPS:
            valid=below=="farmland"
        elif block=="field_ridge":
            valid=below=="farmland" or full_top(base)
        elif block=="straw_mat":
            valid=full_top(base) or below in ROAD
        elif block in DOORS:
            valid="half=upper" in state or full_top(base) or below in ROAD
        elif block=="grease_torch":
            offsets={"north":(0,1),"south":(0,-1),"east":(-1,0),"west":(1,0)}
            facing=state.split("facing=",1)[1].split(",")[0].rstrip("]")
            if facing in ("up","down"):
                valid=center_top(base)
            else:
                dx,dz=offsets[facing]
                valid=name(key(x+dx,z+dz,y)) in FULL
        elif block in FALLING:
            # Vanilla FallingBlock.isFree checks air, fire, liquid and
            # replaceable blocks. The buried cores are non-replaceable.
            valid=below not in WILD|{"air","water","<unset>"}
        elif block in LEAVES:
            valid="persistent=true" in state
        elif block in CARPETS:
            valid=below not in {"air","<unset>"}
        elif block=="sugar_cane":
            valid=below=="sugar_cane" or (below in SOIL|{"sand"} and any(
                name(key(x+dx,z+dz,y-1))=="water" for dx,dz in ((-1,0),(1,0),(0,-1),(0,1))))
        else:
            # All planned farmland is occupied by non-solid ridge/crop states.
            # Forge's crop survival and moisture logic are independent.
            valid=name(key(x,z,y+1)) in CROPS|{"field_ridge"}
        require(valid, f"unsupported {state} at ({x+bp.min_x},{y+bp.min_y},{z+bp.min_z}), below={base}")
    return dict(totals)


def plant_moves(old,new):
    """Only move unsupported wild plants into nearby originally empty grass tiles."""
    removed=Counter()
    added=Counter()
    origins={}
    destinations=[]
    for x,z,y in np.argwhere(np.isin(old.grid,[i for i,k in enumerate(old.palette) if name(k) in WILD])):
        before=old.palette[old.grid[x,z,y]]
        after=new.palette[new.grid[x,z,y]]
        if before==after:
            continue
        require(name(after)=="air" and name(old.palette[old.grid[x,z,y-1]]) not in SOIL,
                f"unnecessary plant removal {(x,z,y)}")
        removed[before]+=1
        origins.setdefault(before,[]).append((x,z,y))
    for x,z,y in np.argwhere(np.isin(new.grid,[i for i,k in enumerate(new.palette) if name(k) in WILD])):
        before=old.palette[old.grid[x,z,y]]
        after=new.palette[new.grid[x,z,y]]
        if before==after:
            continue
        require(name(before)=="air" and name(new.palette[new.grid[x,z,y-1]])=="grass_block",
                f"invalid plant destination {(x,z,y)}")
        added[after]+=1
        destinations.append((after,x,z,y))
    require(removed==added, f"plant counts changed: {removed} -> {added}")
    for plant,x,z,y in destinations:
        candidates=origins[plant]
        nearest=min(candidates,key=lambda p: abs(p[0]-x)+abs(p[1]-z)+abs(p[2]-y))
        require(nearest[2]==y and abs(nearest[0]-x)+abs(nearest[1]-z)<=4,"plant moved too far")
        candidates.remove(nearest)
    return sum(removed.values())
