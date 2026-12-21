package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

final class HomeCourt {
    private HomeCourt() {}

    static void build(XiaBlueprint bp) {
        porch(bp,-228,-208,89,99);
        porch(bp,-201,-185,89,98);
        for (int x : new int[]{-223,-213}) {
            fill(bp,x-1,0,92,x+1,0,93,GRAVEL);
            fill(bp,x-1,1,90,x+1,1,90,PLANK);
            for (int dx=-1;dx<=1;dx++) {
                String item=switch(dx) {
                    case -1 -> "pottery_dou";
                    case 0 -> "storage_pot";
                    default -> "white_pottery_dou";
                };
                putPot(bp,x+dx,2,90,item);
            }
        }
        bp.put(-226,1,97,XiaKeys.modProps("ramie_reel","facing=south"));
        for (int west : new int[]{-231,-212}) {
            HomeRow.ring(bp,west,west+7,102,109,3);
            HomeRow.rail(bp,west+4,3,102,109);
            fill(bp,west,0,102,west+7,0,109,west==-231 ? CraftFrame.WOOD : PLANK);
            fill(bp,west+1,1,103,west+6,1,103,PLANK);
            putPot(bp,west+1,2,103,"grass_basket");
            putPot(bp,west+4,2,103,west==-231 ? "storage_pot" : "pottery_li");
        }
        HomeRow.tie(bp,-220,-216,3,112);
        HomeRow.completeSeats(bp,-231,-205,89,110,1,1);
        cattle(bp);
        pier(bp);
    }

    private static void porch(XiaBlueprint bp,int a,int b,int n,int s) {
        int c=(a+b)/2;
        HomeRow.ring(bp,a,b,n,s,4);
        HomeRow.tie(bp,c-2,c+2,3,s);
        fill(bp,a,0,s+1,b,0,s+2,PLANK);
        fill(bp,c-1,0,n+1,c+1,0,s,CraftFrame.WOOD);
        for (int x : new int[]{a+1,c-4,c+4,b-1}) {
            post(bp,x,s+2,1,3,true);
            bp.put(x,1,s+2,XiaKeys.st("hall_plinth"));
            HomeRow.rail(bp,x,4,n,s+2);
        }
        HomeRow.tie(bp,a,b,4,s+2);
    }

    private static void cattle(XiaBlueprint bp) {
        fill(bp,-197,0,93,-194,0,94,GRAVEL);
        fill(bp,-200,1,90,-186,1,90,CraftFrame.WOOD);
        for (int x=-199;x<=-187;x+=2) putPot(bp,x,2,90,"grass_basket");
        // 南檐支点向院内移一格，让席头完整，横梁连接原檐口。
        HomeRow.ring(bp,-179,-165,89,95,3);
        for (int x : new int[]{-175,-171,-167,-165}) {
            airBox(bp,x,1,95,x,2,95);
            post(bp,x,96,1,2,true);
            HomeRow.rail(bp,x,3,89,96);
        }
        fill(bp,-179,0,89,-165,0,95,CraftFrame.WOOD);
        fill(bp,-178,0,91,-166,0,92,PLANK);
        fill(bp,-173,0,97,-171,0,107,ROAD);
        fill(bp,-178,0,104,-176,0,106,GRAVEL);
        fill(bp,-168,0,104,-166,0,106,GRAVEL);
        HomeRow.completeSeats(bp,-201,-165,89,112,1,1);
    }

    private static void pier(XiaBlueprint bp) {
        HomeRow.ring(bp,-90,-80,121,131,4);
        HomeRow.tie(bp,-86,-84,3,131);
        fill(bp,-87,0,125,-86,0,127,GRAVEL);
        fill(bp,-85,0,123,-85,0,131,PLANK);
        fill(bp,-92,0,132,-84,0,133,ROAD);
        bp.put(-92,1,131,XiaKeys.mcProps("oak_stairs","facing=west","half=bottom","shape=straight","waterlogged=false"));
        bp.put(-93,2,132,bp.getKey(-94,2,132));
        bp.air(-94,2,132);
        bp.air(-96,2,131);
        putPot(bp,-95,2,132,"pottery_basin");
        fill(bp,-93,0,134,-92,0,136,PLANK);
        putPot(bp,-93,1,136,"drying_rack");
        HomeRow.completeSeats(bp,-94,-80,121,131,1,2);
    }
}
