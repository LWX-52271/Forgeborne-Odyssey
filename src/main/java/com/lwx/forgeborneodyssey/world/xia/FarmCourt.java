package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

final class FarmCourt {
    private FarmCourt() {}

    static void build(XiaBlueprint bp) {
        // 渠首与尾池各留一格喉口，南路旧路土改为桥下水道。
        for (int z : new int[]{79,173,174,178}) {
            bp.put(101,-1,z,XiaKeys.CLAY);
            bp.put(101,0,z,XiaKeys.WATER);
        }
        for (int z : new int[]{107,145,173}) {
            int north=z==173 ? z : z-1;
            for (int x=99;x<=103;x++) {
                bp.air(x,2,z);
                bp.put(x,1,z,CraftFrame.WOOD);
            }
            for (int x : new int[]{98,104}) {
                String facing=x==98 ? "east" : "west";
                bp.put(x,1,z,XiaKeys.mcProps("oak_stairs","facing="+facing,"half=bottom","shape=straight","waterlogged=false"));
            }
            for (int x : new int[]{99,103}) {
                bp.put(x,0,north,DARK_Y);
                bp.put(x,0,z+1,DARK_Y);
            }
        }
        drawBay(bp,96,88);
        drawBay(bp,106,122);
        drawBay(bp,96,158);
        thresh(bp);
    }

    private static void drawBay(XiaBlueprint bp,int x,int z) {
        fill(bp,x,0,z-3,x,0,z+3,GRAVEL);
        putPot(bp,x,1,z-2,"storage_pot");
        putPot(bp,x,1,z,"wood_trough");
        putPot(bp,x,1,z+1,"pottery_basin");
        int bank=x==96 ? 99 : 103;
        fill(bp,bank,0,z-1,bank,0,z+1,PLANK);
        for (int d : new int[]{-2,2}) bp.put(bank,1,z+d,XiaKeys.log("oak_log","y"));
    }

    private static void thresh(XiaBlueprint bp) {
        HomeRow.ring(bp,107,121,175,182,4);
        for (int x : new int[]{107,111,115,119,121}) {
            HomeRow.rail(bp,x,4,175,182);
            for (int z : new int[]{175,182}) bp.put(x,1,z,XiaKeys.st("hall_plinth"));
        }
        fill(bp,107,0,175,121,0,182,PLANK);
        fill(bp,107,0,179,121,0,179,CraftFrame.WOOD);
        fill(bp,104,0,176,106,0,181,GRAVEL);
        fill(bp,108,1,176,110,1,176,CraftFrame.WOOD);
        putPot(bp,108,2,176,"storage_pot");
        putPot(bp,109,2,176,"grass_basket");
        putPot(bp,110,2,176,"pottery_dou");
        for (int x : new int[]{113,117,121}) {
            bp.put(x,1,180,PLANK);
            putPot(bp,x,2,180,"storage_pot");
        }
        HomeRow.completeSeats(bp,107,123,176,182,1,1);
    }
}
