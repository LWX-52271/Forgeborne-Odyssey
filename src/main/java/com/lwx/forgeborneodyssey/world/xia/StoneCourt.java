package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.CraftFrame.*;
import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

/** 西南石骨坊。保留南侧住宅后写横巷、桦树与原有席脚。 */
final class StoneCourt {
    private StoneCourt() {}

    static void build(XiaBlueprint bp) {
        entry(bp,-8,135,-1);
        fill(bp,-33,0,121,-31,0,145,ROAD);
        fill(bp,-53,0,139,-11,0,141,ROAD);
        fill(bp,-11,0,133,-9,0,139,ROAD);
        fill(bp,-11,0,133,-8,0,134,ROAD);
        stone(bp);
        bone(bp);
        stock(bp);
    }

    private static void stone(XiaBlueprint bp) {
        fill(bp,-50,0,123,-35,0,136,BASE);
        fill(bp,-49,0,124,-36,0,126,GRAVEL);
        fill(bp,-49,0,128,-34,0,129,ROAD);
        frame(bp,new int[]{-50,-46,-40,-35},123,136,5);
        for (int x : new int[]{-50,-35}) {
            hallColumn(bp,x,127,1,5);
            hallColumn(bp,x,133,1,5);
        }
        fill(bp,-49,1,125,-45,1,125,XiaKeys.STONE);
        fill(bp,-48,2,125,-47,2,125,XiaKeys.mc("andesite"));
        for (int x : new int[]{-48,-46}) bp.put(x,1,126,XiaKeys.STONE);
        fill(bp,-49,1,130,-48,1,131,XiaKeys.STONE);
        fill(bp,-38,1,125,-37,1,125,XiaKeys.STONE);
        fill(bp,-44,1,124,-40,1,124,BEAM);
        for (int x : new int[]{-44,-42,-40}) putPot(bp,x,2,124,"grass_basket");
        for (int x : new int[]{-45,-42,-39}) {
            fill(bp,x-1,0,133,x+1,0,133,WOOD);
            bp.put(x,0,133,XiaKeys.STONE);
        }
        bp.put(-47,0,135,XiaKeys.COARSE_DIRT);
    }

    private static void bone(XiaBlueprint bp) {
        fill(bp,-28,0,123,-12,0,138,WOOD);
        fill(bp,-28,0,128,-12,0,129,PLANK);
        fill(bp,-28,0,131,-12,0,132,PLANK);
        fill(bp,-18,0,133,-12,0,134,PLANK);
        for (int x : new int[]{-28,-12}) {
            hallColumn(bp,x,126,1,5);
            hallColumn(bp,x,130,1,5);
            hallColumn(bp,x,136,1,5);
        }
        fill(bp,-26,1,124,-15,1,124,BEAM);
        fill(bp,-26,2,123,-15,2,123,WOOD);
        fill(bp,-26,1,123,-15,1,123,BASE);
        frame(bp,new int[]{-28,-23,-17,-12},123,138,5);
        for (int x : new int[]{-25,-22,-18}) {
            bp.put(x,2,124,XiaKeys.modProps("bone_blank_tray","facing=south"));
            putPot(bp,x+1,2,124,"grass_basket");
            bp.put(x,0,127,XiaKeys.log("oak_log","y"));
        }
        for (int x : new int[]{-25,-19}) mat(bp,x,133);
    }

    private static void stock(XiaBlueprint bp) {
        for (int z : new int[]{142,149}) {
            for (int x : new int[]{-52,-48}) fill(bp,x,1,z,x,2,z,BEAM);
            for (int dz=0;dz<=2;dz++) fill(bp,-51,1,z+dz,-49,1,z+dz,XiaKeys.log("oak_log","x"));
            fill(bp,-51,2,z+1,-49,2,z+1,XiaKeys.log("spruce_log","x"));
        }
        // 旧石坯案用下半砖支承整格磨石，换为实心石墩。
        for (int x=-44; x<=-14; x+=5) {
            bp.put(x,1,143,XiaKeys.STONE);
            bp.put(x+1,1,143,XiaKeys.mc("andesite"));
            bp.put(x,1,144,XiaKeys.STONE);
            putPot(bp,x,2,143,"grindstone");
            putPot(bp,x+2,1,144,x%2==0 ? "grass_basket" : "pottery_basin");
        }
        mat(bp,-24,148);
        mat(bp,-34,148);
    }

    // 住宅果树后写。只修剪伸进南场绕行道的低枝，保留树干和上层树冠。
    static void trimLane(XiaBlueprint bp) {
        for (int x=-29;x<=-25;x++) {
            if (XiaKeys.leaves("birch_leaves").equals(bp.getKey(x,2,145))) bp.air(x,2,145);
        }
    }

    static void roofs(XiaBlueprint bp) {
        XiaOuterKit.roofPlankGable(bp,"craft_stone_tool_shed",-51,-34,122,137,6,true,"spruce_planks",null);
        hallRoof(bp,"craft_bone_wood_shed",-29,-11,122,139,6);
    }
}
