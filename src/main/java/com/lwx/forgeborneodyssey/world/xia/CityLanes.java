package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

final class CityLanes {
    private CityLanes() {}

    static void build(XiaBlueprint bp) {
        // 路口内侧不立柱。东南为田间路，保留路面。
        for (int cx : new int[]{-138,74}) for (int cz : new int[]{-198,64}) {
            marker(bp,cx-5,cz-5);
            if (cx==-138 || cz==-198) marker(bp,cx+5,cz+5);
        }
        marker(bp,-73,69);
        marker(bp,-63,69);
        for (int[] center : new int[][]{{-201,112},{-106,168},{-88,103}}) {
            int x=center[0],z=center[1];
            for (int side : new int[]{-1,1}) {
                HomeRow.rail(bp,x+side,4,z-1,z+1);
                bp.air(x,4,z+side);
            }
            bp.put(x,4,z,XiaKeys.modProps("court_well_axle","facing=east"));
            if (x == -201) HomeRow.completeSeats(bp,-201,-201,114,114,1,1);
            else HomeRow.completeSeats(bp,x+3,x+3,z+2,z+2,1,1);
        }
        HomeRow.completeSeats(bp,-147,-147,165,165,1,1);
        HomeRow.completeSeats(bp,-107,-107,4,6,1,1);
        HomeRow.completeSeats(bp,-31,-31,8,8,1,1);
        for (int x : new int[]{-80,-58}) HomeRow.completeSeats(bp,x,x,50,50,6,6);
        bp.put(-106,0,168,XiaKeys.st("well_casing"));
        dryingGround(bp);
    }

    private static void marker(XiaBlueprint bp,int x,int z) {
        bp.put(x,0,z,GRAVEL);
        XiaOuterKit.lampPost(bp,x,z,0,3);
        bp.put(x,1,z,CraftFrame.BASE);
        bp.put(x,3,z,CraftFrame.BEAM);
    }

    private static void dryingGround(XiaBlueprint bp) {
        fill(bp,-57,0,155,-24,0,156,ROAD);
        for (int x=-55;x<=-27;x+=3) {
            fill(bp,x-1,0,153,x+1,0,154,PLANK);
            fill(bp,x,0,158,x,0,159,CraftFrame.WOOD);
        }
        for (int x : new int[]{-56,-44,-32}) {
            fill(bp,x,1,153,x+2,1,153,CraftFrame.WOOD);
            putPot(bp,x,2,153,"grass_basket");
            putPot(bp,x+2,2,153,x==-44 ? "pottery_basin" : "storage_pot");
        }
        fill(bp,-46,0,160,-44,0,161,GRAVEL);
        putPot(bp,-44,1,160,"grass_basket");
        HomeRow.completeSeats(bp,-55,-28,158,160,1,1);
    }
}
