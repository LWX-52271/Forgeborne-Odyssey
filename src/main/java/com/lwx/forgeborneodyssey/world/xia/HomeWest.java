package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

final class HomeWest {
    private HomeWest() {}

    static void build(XiaBlueprint bp) {
        clan(bp);
        granary(bp);
        harvest(bp);
        well(bp);
    }

    private static void clan(XiaBlueprint bp) {
        HomeRow.ring(bp,-228,-202,120,130,5);
        HomeRow.tie(bp,-217,-213,3,130);
        fill(bp,-228,0,131,-202,0,132,PLANK);
        fill(bp,-216,0,121,-214,0,130,CraftFrame.WOOD);
        for (int x : new int[]{-227,-221,-209,-203}) {
            bp.put(x,1,132,XiaKeys.st("hall_plinth"));
            HomeRow.rail(bp,x,5,120,132);
        }
        HomeRow.tie(bp,-228,-202,5,132);
        for (int x : new int[]{-223,-207}) {
            fill(bp,x-2,0,124,x+2,0,126,GRAVEL);
            fill(bp,x-1,1,123,x,1,123,PLANK);
            putPot(bp,x-1,2,123,"pottery_dou");
            putPot(bp,x,2,123,"white_pottery_dou");
        }
        bp.air(-203,1,135);
        putPot(bp,-204,1,135,"grass_basket");
        bp.air(-216,1,133);
        putPot(bp,-219,1,133,"pottery_basin");
        fill(bp,-217,0,133,-216,0,143,ROAD);
        HomeRow.completeSeats(bp,-230,-202,120,134,1,1);
    }

    private static void granary(XiaBlueprint bp) {
        // 原楼梯三层同列。台板向南每降一级延一格，梯下实填。
        for (int x=-183;x<=-181;x++) for (int y=1;y<=3;y++) {
            int z=137-y;
            if (y>1) fill(bp,x,1,z,x,y-1,z,RAMMED);
            bp.put(x,y,z,stairs("rammed_earth_stairs",com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir.NORTH,"bottom","straight"));
        }
        HomeRow.ring(bp,-187,-177,123,133,7);
        HomeRow.tie(bp,-184,-180,6,133);
        for (int x : new int[]{-187,-182,-177}) for (int z : new int[]{123,128,133})
            bp.put(x,1,z,XiaKeys.st("hall_plinth"));
        for (int x : new int[]{-186,-179}) {
            fill(bp,x,4,124,x+1,4,130,CraftFrame.WOOD);
            for (int z=124;z<=130;z+=2) {
                putPot(bp,x,5,z,"storage_pot");
                putPot(bp,x+1,5,z,z==128 ? "pottery_basin" : "grass_basket");
            }
        }
        fill(bp,-184,4,124,-181,4,124,PLANK);
        putPot(bp,-184,5,124,"stone_mortar");
        putPot(bp,-181,5,124,"grass_basket");
        HomeRow.ring(bp,-196,-189,126,134,3);
        fill(bp,-196,0,126,-189,0,134,PLANK);
        HomeRow.completeSeats(bp,-171,-171,128,128,1,1);
    }

    private static void harvest(XiaBlueprint bp) {
        HomeRow.ring(bp,-129,-111,89,99,4);
        HomeRow.tie(bp,-122,-118,3,99);
        HomeRow.tie(bp,-128,-112,4,101);
        for (int x : new int[]{-128,-124,-116,-112}) {
            post(bp,x,101,1,3,true);
            bp.put(x,1,101,XiaKeys.st("hall_plinth"));
            HomeRow.rail(bp,x,4,89,101);
        }
        fill(bp,-129,0,100,-111,0,101,PLANK);
        fill(bp,-121,0,90,-119,0,99,PLANK);
        HomeRow.ring(bp,-108,-101,103,112,3);
        fill(bp,-108,0,103,-101,0,112,CraftFrame.WOOD);
        fill(bp,-107,1,104,-102,1,104,PLANK);
        for (int x=-107;x<=-102;x++) putPot(bp,x,2,104,x%2==0 ? "storage_pot" : "grass_basket");
        for (int x : new int[]{-130,-127,-124,-121,-118})
            fill(bp,x,0,105,x,0,109,PLANK);
        HomeRow.completeSeats(bp,-131,-101,89,111,1,1);
    }

    private static void well(XiaBlueprint bp) {
        for (int x : new int[]{-52,-32}) {
            int y=x==-52 ? 2 : 1;
            HomeRow.ring(bp,x-7,x+7,89,98,y+3);
            HomeRow.tie(bp,x-2,x+2,y+2,98);
            fill(bp,x-1,y-1,90,x+1,y-1,97,PLANK);
            fill(bp,x-5,y-1,93,x-3,y-1,94,GRAVEL);
            fill(bp,x-2,y,90,x+2,y,90,CraftFrame.WOOD);
            putPot(bp,x-1,y+1,90,"white_pottery_dou");
            putPot(bp,x+2,y+1,90,"storage_pot");
        }
        for (int x : new int[]{-43,-41}) HomeRow.rail(bp,x,4,103,105);
        for (int z : new int[]{103,105}) bp.air(-42,4,z);
        bp.put(-42,4,104,XiaKeys.modProps("court_well_axle","facing=east"));
        fill(bp,-48,0,101,-36,0,102,ROAD);
        fill(bp,-48,0,106,-36,0,106,ROAD);
        // Z108 为陶坊保留横巷，不能把 Z107 的单席延伸进横巷。
        HomeRow.completeSeats(bp,-59,-25,89,106,1,2);
    }
}
