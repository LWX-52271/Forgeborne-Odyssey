package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.CraftFrame.*;
import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

final class TextileCourt {
    private TextileCourt() {}

    static void build(XiaBlueprint bp) {
        entry(bp,8,135,1);
        fill(bp,8,0,133,33,0,134,ROAD);
        fill(bp,31,0,121,33,0,150,ROAD);
        fill(bp,10,0,137,33,0,139,ROAD);
        fill(bp,34,0,126,42,0,128,GRAVEL);
        fill(bp,34,0,124,50,0,124,ROAD);
        fill(bp,14,0,142,28,0,145,PLANK);
        fill(bp,14,0,146,28,0,146,WOOD);
        for (int start : new int[]{15,23}) {
            fill(bp,start,1,148,start+4,1,148,BEAM);
            for (int x=start;x<=start+4;x++) {
                bp.put(x,2,148,x==start+3 ? XiaKeys.modProps("ramie_reel","facing=north") :
                    XiaKeys.mc(x==start ? "brown_carpet" : "white_carpet"));
            }
        }
        // 1. 织造敞棚：五架织机（木=oak），每机前一张坐席，旁置绕线架与陶罐
        fill(bp,13,0,122,30,0,135,WOOD);
        fill(bp,13,0,129,30,0,131,PLANK);
        fill(bp,13,0,133,30,0,134,PLANK);
        fill(bp,14,1,122,29,1,122,BASE);
        fill(bp,14,2,122,29,2,122,BEAM);
        frame(bp,new int[]{13,18,24,30},122,135,5);
        for (int x = 16; x <= 28; x += 3) {
            fill(bp,x,0,125,x,0,128,PLANK);
            bp.put(x+1,1,128,XiaKeys.modProps("ramie_reel","facing=south"));
            putPot(bp, x, 1, 128, "loom");
            mat(bp, x, 126);
            putPot(bp, x + 1, 1, 132, (x % 2 == 0) ? "grass_basket" : "storage_pot");
        }
        putPot(bp, 14, 1, 124, "storage_pot");
        putPot(bp, 14, 1, 133, "pottery_basin");
        putPot(bp, 29, 1, 124, "drying_rack");
        putPot(bp, 29, 1, 133, "grass_basket");
        // 2. 漂染晾晒场（棚外东侧）：一排晾架与盛水陶盆
        for (int x = 34; x <= 49; x += 5) {
            putPot(bp, x, 1, 123, "drying_rack");
            putPot(bp, x + 1, 1, 123, "drying_rack");
        }
        putPot(bp, 35, 1, 127, "pottery_basin");
        putPot(bp, 37, 1, 127, "pottery_basin");
        putPot(bp, 39, 1, 127, "wood_trough");
        putPot(bp, 41, 1, 127, "wood_trough");
        putPot(bp, 34, 1, 130, "storage_pot");
        putPot(bp, 35, 1, 130, "storage_pot");
        putPot(bp, 52, 1, 121, "drying_rack");
        putPot(bp, 53, 1, 121, "drying_rack");
        putPot(bp, 52, 1, 126, "drying_rack");
        putPot(bp, 53, 1, 126, "drying_rack");
        // 3. 制革院：半开敞硝皮棚，绷皮架、鞣皮缸、木槽、石灰/灰烬
        fill(bp,34,0,133,51,0,146,GRAVEL);
        fill(bp,34,0,138,51,0,139,ROAD);
        fill(bp,35,0,135,50,0,136,WOOD);
        fill(bp,36,0,141,50,0,141,BASE);
        fill(bp,35,1,146,50,1,146,BASE);
        fill(bp,35,2,146,50,2,146,WOOD);
        frame(bp,new int[]{34,39,44,51},133,146,5);
        putPot(bp, 37, 1, 136, "hide_frame");
        putPot(bp, 41, 1, 136, "hide_frame");
        putPot(bp, 45, 1, 136, "hide_frame");
        putPot(bp, 49, 1, 136, "hide_frame");
        putPot(bp, 38, 1, 141, "tannery_vat");
        putPot(bp, 42, 1, 141, "tannery_vat");
        putPot(bp, 46, 1, 141, "tannery_vat");
        putPot(bp, 49, 1, 141, "tannery_vat");
        putPot(bp, 36, 1, 144, "wood_trough");
        putPot(bp, 40, 1, 144, "pottery_basin");
        putPot(bp, 44, 1, 144, "pottery_basin");
        putPot(bp, 50, 1, 133, "storage_pot");
        putPot(bp, 51, 1, 144, "ash_litter");
        putPot(bp, 35, 1, 139, "pottery_litter");
        putPot(bp, 47, 1, 133, "drying_rack");
        // 4. 成品苎麻布/皮革内院：草席、晾晒架与陶器
        for (int x = 15; x <= 27; x += 4) mat(bp, x, 143);
        putPot(bp, 14, 1, 145, "drying_rack");
        putPot(bp, 18, 1, 145, "drying_rack");
        putPot(bp, 24, 1, 145, "drying_rack");
        putPot(bp, 28, 1, 145, "pottery_basin");
        putPot(bp, 16, 1, 149, "storage_pot");
        putPot(bp, 18, 1, 149, "storage_pot");
        putPot(bp, 26, 1, 149, "grass_basket");
        putPot(bp, 11, 1, 130, "storage_pot");
        putPot(bp, 11, 1, 140, "grass_basket");

        hallRoof(bp,"craft_textile_loom_shed",12,31,121,136,6);
        XiaOuterKit.roofPlankGable(bp,"craft_leather_tannery_shed",33,52,132,147,6,true,"spruce_planks",null);
    }
}
