package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;
import static com.lwx.forgeborneodyssey.world.xia.CraftFrame.*;

/** 铸铜坊。西棚熔铸，东侧沙床浇铸，南棚存范。皮囊只作陈设。 */
final class BronzeCourt {
    private BronzeCourt() {}

    static void build(XiaBlueprint bp) {
        CraftFrame.entry(bp,8,92,1);
        fill(bp,8,0,91,15,0,92,ROAD);
        fill(bp,8,0,93,34,0,95,ROAD);
        fill(bp,32,0,80,34,0,106,ROAD);
        fill(bp,13,0,87,34,0,88,ROAD);
        fill(bp,13,0,89,15,0,90,ROAD);
        smelter(bp);
        sandBed(bp);
        mouldStore(bp);
        display(bp);
        stockyard(bp);
    }

    private static void smelter(XiaBlueprint bp) {
        fill(bp,14,0,81,30,0,86,BASE);
        fill(bp,15,0,83,29,0,85,XiaKeys.CLAY);
        // 西南角退柱两格，以挑梁承檐，保留街口直通棚内的双格通道。
        frame(bp,new int[]{18,23,27,31},80,92,5);
        hallColumn(bp,13,80,1,5);
        fill(bp,13,5,80,13,5,92,BEAM);
        for (int z : new int[]{80,92}) fill(bp,13,5,z,18,5,z,BEAM);
        for (int x : new int[]{13,31}) {
            hallColumn(bp,x,85,1,5);
            hallColumn(bp,x,x==13 ? 90 : 89,1,5);
        }
        fill(bp,15,1,81,29,2,81,MUD);
        fill(bp,15,3,81,29,3,81,CAP);
        for (int x : new int[]{17,22,27}) {
            bp.put(x,1,84,XiaKeys.mc("coal_block"));
            putPot(bp,x,2,84,"crucible");
            bp.put(x-1,1,84,XiaKeys.modProps("foundry_hide_bellows","facing=east"));
            bp.put(x,1,83,CAP);
            bp.put(x+1,1,84,CAP);
            putPot(bp,x+1,1,83,"charcoal_ring");
            putPot(bp,x,1,85,"ash_litter");
        }
        for (int x : new int[]{19,20,24,29}) putPot(bp,x,1,82,"storage_pot");
        putPot(bp,15,1,90,"charcoal_ring");
        putPot(bp,30,1,88,"bronze_slag_pile");
        putPot(bp,14,1,86,"ash_litter");
        for (int x : new int[]{18,19,25,28,29}) {
            bp.put(x,1,90,WOOD);
            putPot(bp,x,2,90,x==25 ? "cast_mold" : "pottery_mold");
        }
        for (int x : new int[]{20,24}) mat(bp,x,91);
        hallRoof(bp,"craft_bronze_smelter_shed",12,32,79,93,6);
    }

    private static void sandBed(XiaBlueprint bp) {
        fill(bp,35,0,80,50,0,102,PALE);
        fill(bp,37,0,82,48,0,100,XiaKeys.SAND);
        fill(bp,40,0,88,45,0,93,XiaKeys.CLAY);
        outline(bp,39,46,87,94,1,1,CAP);
        for (int z : new int[]{87,94}) for (int x : new int[]{39,46}) bp.put(x,1,z,BASE);
        // 范底落在黏土表面，西侧开两格进料口。
        bp.air(39,1,90);
        bp.air(39,1,91);
        putPot(bp,41,1,89,"cast_mold");
        putPot(bp,44,1,90,"cast_mold");
        putPot(bp,43,1,92,"pottery_mold");
        putPot(bp,42,1,92,"bronze_slag_pile");
        fill(bp,35,0,90,39,0,91,ROAD);
        fill(bp,36,1,83,36,1,86,XiaKeys.CLAY);
        putPot(bp,36,2,84,"pottery_basin");
        putPot(bp,36,2,85,"storage_pot");
    }

    private static void mouldStore(XiaBlueprint bp) {
        fill(bp,35,0,96,48,0,105,WOOD);
        fill(bp,35,0,100,48,0,101,PLANK);
        frame(bp,new int[]{35,39,44,48},96,105,4);
        for (int z : new int[]{99,103}) {
            fill(bp,37,1,z,46,1,z,BEAM);
            fill(bp,37,1,z+(z==99 ? -1 : 1),46,2,z+(z==99 ? -1 : 1),WOOD);
        }
        for (int x : new int[]{37,39,41,44,46}) {
            putPot(bp,x,2,99,switch(x) {
                case 41 -> "cast_mold";
                case 44 -> "crucible";
                case 46 -> "charcoal_ring";
                default -> "pottery_mold";
            });
        }
        putPot(bp,47,1,102,"bronze_slag_pile");
        putPot(bp,37,2,103,"bronze_slag_pile");
        putPot(bp,45,2,103,"pottery_mold");
        for (int x : new int[]{39,41,43}) putPot(bp,x,2,103,"cast_mold");
        XiaOuterKit.roofPlankGable(bp,"craft_bronze_casting_shed",34,49,95,106,5,true,"spruce_planks",null);
    }

    private static void stockyard(XiaBlueprint bp) {
        // 余料和燃料分垛，中央留三格转运道。
        fill(bp,14,0,98,30,0,105,BASE);
        fill(bp,21,0,96,23,0,106,ROAD);
        for (int x : new int[]{15,19,25,29}) {
            fill(bp,x,1,100,x,1,104,BEAM);
            for (int z : new int[]{100,104}) bp.put(x,2,z,BEAM);
        }
        for (int z=101;z<=103;z++) {
            fill(bp,16,1,z,18,1,z,XiaKeys.mc("coal_block"));
            fill(bp,26,1,z,28,1,z,XiaKeys.log("oak_log","x"));
        }
        fill(bp,26,2,102,28,2,102,XiaKeys.log("spruce_log","x"));
        for (int x=16;x<=18;x++) putPot(bp,x,2,102,"charcoal_ring");
        putPot(bp,19,1,98,"grass_basket");
        putPot(bp,25,1,98,"storage_pot");
    }

    private static void display(XiaBlueprint bp) {
        fill(bp,53,1,79,53,1,85,BEAM);
        fill(bp,54,1,79,54,3,85,WOOD);
        for (int z : new int[]{79,85}) hallColumn(bp,53,z,1,4);
        fill(bp,53,4,79,53,4,85,BEAM);
        for (int z=80;z<=84;z++) putPot(bp,53,2,z,z==82 ? "bronze_ding" : "bronze_jue");
        putPot(bp,51,1,80,"bronze_ding");
        fill(bp,51,1,105,53,1,105,WOOD);
        putPot(bp,52,2,105,"bronze_ding");
        putPot(bp,51,2,105,"bronze_jue");
    }
}
