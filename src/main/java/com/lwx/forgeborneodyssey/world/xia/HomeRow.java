package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

final class HomeRow {
    private HomeRow() {}

    static void build(XiaBlueprint bp) {
        pit(bp);
        veranda(bp);
        shop(bp);
        completeSeats(bp,-228,-155,70,81,0,1);
    }

    // 只配已经登记的席脚。先处理器物冲突，避免吞掉原有陈设。
    static void completeSeats(XiaBlueprint bp,int west,int east,int north,int south,int low,int high) {
        for (int x=west;x<=east;x++) for (int z=north;z<=south;z++) for (int y=low;y<=high;y++) {
            String k=bp.getKey(x,y,z);
            if (!k.contains(":straw_mat[") || !k.contains("part=foot") || !k.contains("facing=south")) continue;
            if (XiaKeys.AIR.equals(bp.getKey(x,y,z+1)))
                bp.put(x,y,z+1,XiaKeys.modProps("straw_mat","facing=south","part=head","occupied=false"));
        }
    }

    static void tie(XiaBlueprint bp,int a,int b,int y,int z) {
        fill(bp,a,y,z,b,y,z,XiaKeys.log("spruce_log","x"));
    }

    static void rail(XiaBlueprint bp,int x,int y,int a,int b) {
        fill(bp,x,y,a,x,y,b,XiaKeys.log("spruce_log","z"));
    }

    static void ring(XiaBlueprint bp,int a,int b,int n,int s,int y) {
        rail(bp,a,y,n,s);
        rail(bp,b,y,n,s);
        tie(bp,a,b,y,n);
        tie(bp,a,b,y,s);
    }

    private static void pit(XiaBlueprint bp) {
        bp.air(-226,0,77);
        putPot(bp,-227,0,77,"drying_rack");
        // 门楣抬一格，穴口踏步上方留出净高。西东窗间用原木拉结。
        airBox(bp,-224,2,79,-222,2,79);
        for (int x : new int[]{-228,-225,-221,-218}) post(bp,x,79,0,3,true);
        for (int x : new int[]{-228,-218}) {
            post(bp,x,70,0,3,true);
            rail(bp,x,3,70,79);
        }
        for (int z : new int[]{70,74,79}) tie(bp,-228,-218,3,z);
        fill(bp,-224,-1,73,-222,-1,75,GRAVEL);
        fill(bp,-224,-1,76,-222,-1,79,ROAD);
        fill(bp,-224,0,81,-222,0,82,ROAD);
        fill(bp,-216,0,72,-215,0,78,PLANK);
        bp.put(-216,1,72,XiaKeys.STONE);
        bp.put(-216,2,72,bp.getKey(-215,1,72));
        bp.air(-215,1,72);
    }

    private static void veranda(XiaBlueprint bp) {
        bp.air(-205,1,75);
        putPot(bp,-206,1,75,"drying_rack");
        fill(bp,-207,0,78,-187,0,79,PLANK);
        fill(bp,-198,0,71,-196,0,77,PLANK);
        for (int x : new int[]{-201,-193}) fill(bp,x-1,0,74,x+1,0,75,GRAVEL);
        for (int x : new int[]{-206,-201,-193,-188}) {
            post(bp,x,79,1,3,true);
            bp.put(x,1,79,XiaKeys.st("hall_plinth"));
            rail(bp,x,4,77,79);
        }
        tie(bp,-207,-187,4,79);
        ring(bp,-207,-187,70,77,4);
        tie(bp,-199,-195,3,77);
        for (int x : new int[]{-201,-193}) rail(bp,x,4,70,77);
        bp.put(-195,1,73,XiaKeys.modProps("ramie_reel","facing=south"));
        fill(bp,-199,1,71,-196,1,71,PLANK);
        putPot(bp,-198,2,71,"pottery_li");
        putPot(bp,-196,2,71,"grass_basket");
    }

    private static void shop(XiaBlueprint bp) {
        fill(bp,-176,0,78,-174,0,81,ROAD);
        airBox(bp,-176,1,79,-174,1,80);
        ring(bp,-182,-168,70,77,4);
        post(bp,-173,77,1,2,true);
        tie(bp,-177,-173,3,77);
        bp.put(-178,1,74,XiaKeys.modProps("ramie_reel","facing=south"));
        fill(bp,-177,1,71,-173,1,71,PLANK);
        for (int x : new int[]{-176,-174}) putPot(bp,x,2,71,"white_pottery_dou");
        fill(bp,-165,0,71,-155,0,81,PLANK);
        fill(bp,-163,0,73,-158,0,75,GRAVEL);
        // 单坡棚东侧低檐下贯通檐梁。展案分段，让开两张席和正中入口。
        for (int z : new int[]{71,81}) tie(bp,-165,-156,3,z);
        for (int x : new int[]{-165,-161,-157}) rail(bp,x,3,71,81);
        rail(bp,-155,3,71,81);
        for (int x=-165;x<=-155;x+=2) {
            if (x==-163) continue;
            int dst=x==-161 ? -162 : x;
            bp.put(dst,2,80,bp.getKey(x,1,80));
            if (x==dst) bp.put(x,1,80,PLANK);
            else {
                bp.air(x,1,80);
                bp.put(dst,1,80,PLANK);
            }
        }
        bp.put(-164,1,80,PLANK);
        putPot(bp,-164,2,80,"pottery_li");
        for (int x : new int[]{-158,-156}) bp.put(x,1,80,PLANK);
        fill(bp,-164,1,72,-157,1,72,CraftFrame.WOOD);
        putPot(bp,-164,2,72,"grass_basket");
        putPot(bp,-160,2,72,"pottery_basin");
        putPot(bp,-158,2,72,"storage_pot");
    }
}
