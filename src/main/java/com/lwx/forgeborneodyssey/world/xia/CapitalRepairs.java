package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

final class CapitalRepairs {
    private CapitalRepairs() {}

    static void apply(XiaBlueprint bp) {
        pondBridge(bp);
        for (int z : new int[]{107,145,173}) {
            for (int x : new int[]{99,103}) bp.put(x,1,z,XiaKeys.log("stripped_oak_log","z"));
        }
        // Classify once per palette entry. Only replace buried partial surfaces.
        int[] bases = new int[bp.palette().size()];
        for (int i=0; i<bases.length; i++) {
            String key = bp.palette().get(i);
            int end = key.indexOf('[');
            bases[i] = switch (end < 0 ? key : key.substring(0,end)) {
                case "forgeborneodyssey:road_soil", "forgeborneodyssey:rutted_road_soil" -> 1;
                case "forgeborneodyssey:well_paving", "forgeborneodyssey:ash_litter",
                     "forgeborneodyssey:charcoal_ring", "forgeborneodyssey:cinnabar_layer" -> 2;
                default -> 0;
            };
        }
        for (int x=bp.minX(); x<=bp.maxX(); x++) for (int z=bp.minZ(); z<=bp.maxZ(); z++)
            for (int y=-2; y<=0; y++) {
                int kind = bases[bp.getId(x,y,z)];
                if (kind == 0 || bp.getId(x,y+1,z)<=XiaBlueprint.AIR) continue;
                String above = bp.getKey(x,y+1,z);
                if (kind==2) {
                    bp.put(x,y,z,"minecraft:andesite");
                    continue;
                }
                int end = above.indexOf('[');
                switch (end<0 ? above : above.substring(0,end)) {
                    case "forgeborneodyssey:xia_gate", "forgeborneodyssey:xia_gate_part",
                         "forgeborneodyssey:straw_door" -> bp.put(x,y,z,"minecraft:spruce_planks");
                    case "forgeborneodyssey:pottery_basin", "forgeborneodyssey:storage_pot",
                         "forgeborneodyssey:grass_basket", "forgeborneodyssey:wood_trough",
                         "forgeborneodyssey:drying_rack", "forgeborneodyssey:charcoal_ring",
                         "forgeborneodyssey:bronze_slag_pile", "forgeborneodyssey:pottery_litter",
                         "forgeborneodyssey:straw_mat" -> bp.put(x,y,z,XiaKeys.st("rammed_earth"));
                }
            }
        relocateUnsupportedPlants(bp);
    }

    /** The road and pond passes may overwrite the soil beneath previously planted wildflowers. */
    private static void relocateUnsupportedPlants(XiaBlueprint bp) {
        for (int x=bp.minX(); x<=bp.maxX(); x++) {
            for (int z=bp.minZ(); z<=bp.maxZ(); z++) {
                String plant=bp.getKey(x,1,z);
                if (!isWildPlant(plant) || isPlantSoil(bp.getKey(x,0,z))) continue;
                bp.air(x,1,z);
                relocatePlant(bp,plant,x,z);
            }
        }
    }

    private static boolean isWildPlant(String key) {
        return XiaKeys.SHORT_GRASS.equals(key) || XiaKeys.FERN.equals(key)
                || XiaKeys.DANDELION.equals(key) || "minecraft:poppy".equals(key)
                || "minecraft:cornflower".equals(key);
    }

    private static boolean isPlantSoil(String key) {
        return XiaKeys.GRASS.equals(key) || XiaKeys.DIRT.equals(key)
                || XiaKeys.COARSE_DIRT.equals(key) || XiaKeys.PODZOL.equals(key)
                || key != null && key.startsWith("minecraft:farmland[");
    }

    private static void relocatePlant(XiaBlueprint bp, String plant, int x, int z) {
        // Keep planting beds clear and choose the nearest vacant grass tile.
        for (int distance=1; distance<=4; distance++) {
            for (int dx=-distance; dx<=distance; dx++) {
                for (int dz=-distance; dz<=distance; dz++) {
                    if (Math.abs(dx)+Math.abs(dz)!=distance) continue;
                    if (XiaKeys.GRASS.equals(bp.getKey(x+dx,0,z+dz))
                            && bp.getId(x+dx,1,z+dz)==XiaBlueprint.AIR) {
                        bp.put(x+dx,1,z+dz,plant);
                        return;
                    }
                }
            }
        }
    }

    private static void pondBridge(XiaBlueprint bp) {
        // Keep the east landing and its fishing mats and basin clear of the rails.
        for (int z : new int[]{130,132}) {
            for (int x=-116; x<=-96; x++) {
                boolean pier = (x+116)%4==0;
                if (pier) {
                    for (int y=bp.getKey(x,-1,z).equals(XiaKeys.WATER) ? -1 : 0; y<=1; y++) bp.put(x,y,z,XiaKeys.log("stripped_spruce_log","y"));
                    bp.put(x,3,z,XiaKeys.modProps("bridge_post_cap","facing=north"));
                } else {
                    bp.put(x,1,z,XiaKeys.log("stripped_oak_log","x"));
                    if (bp.getKey(x,0,z).contains(":dark_timber_beam")) bp.put(x,0,z,XiaKeys.WATER);
                }
                bp.put(x,2,z,XiaKeys.fence(false,x< -96,false,x> -116));
            }
        }
        for (int x=-116; x<=-96; x+=4) bp.put(x,1,131,XiaKeys.log("stripped_oak_log","z"));
        bp.put(-94,3,130,XiaKeys.modProps("bridge_post_cap","facing=north"));
        bp.put(-93,3,132,XiaKeys.modProps("bridge_post_cap","facing=north"));
        for (int x : new int[]{-117,-92}) {
            bp.put(x,0,131,XiaKeys.st("rammed_earth"));
            bp.put(x,1,131,XiaKeys.mcProps("oak_stairs", x==-117 ? "facing=east" : "facing=west",
                    "half=bottom","shape=straight","waterlogged=false"));
        }
    }
}
