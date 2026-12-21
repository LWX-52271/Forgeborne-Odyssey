package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

final class CityPlan {
    private CityPlan() {}

    static void build(XiaBlueprint bp) {
        roads(bp);
        receiving(bp);
        guests(bp);
        market(bp);
        commons(bp);
        grain(bp);
        verges(bp);
    }

    // 外环承担辎重车，北郊两个仪门仍直接接旧北街。横巷沿各院真实南门走。
    private static void roads(XiaBlueprint bp) {
        ns(bp,-246,-198,190);
        ns(bp,147,-198,190);
        ew(bp,-246,-237,-198);
        ew(bp,142,147,-198);
        ew(bp,-246,147,190);
        for (int z : new int[]{-134,-89,-41}) ew(bp,-246,-138,z);
        for (int z : new int[]{-134,-89,2}) ew(bp,74,147,z);
        for (int z : new int[]{-136,-91,-46}) {
            ns(bp,-190,z,z==-46 ? -41 : z+2);
            ns(bp,111,z,z+2);
        }
        ns(bp,111,-1,2);
        // 第三宅门前绕开 X106 的老树，仍留完整的东西通道。
        ew(bp,74,103,-44);
        ew(bp,102,110,-43);
        ew(bp,110,147,-44);
        ew(bp,-246,-232,0);
        for (int z : new int[]{64,83,115,147}) ew(bp,-246,-234,z);
        ew(bp,139,147,64);
        for (int z : new int[]{70,107,145,173}) ew(bp,138,147,z);
        for (int x : new int[]{-138,-68,137}) ns(bp,x,185,190);
        ns(bp,0,155,190);
        ns(bp,-190,-46,-32);
        ns(bp,-190,45,64);
        ns(bp,127,56,64);
        for (int x : new int[]{-190,111}) ns(bp,x,-198,-192);
        // 北排及晒场原来只接横巷，利用建筑间的空地穿到南大街。
        ns(bp,-112,64,88);
        ns(bp,-153,64,84);
        ns(bp,-143,83,115);
        ew(bp,-162,-138,83);
        ew(bp,-162,-138,115);
        ew(bp,-162,-138,147);
        ns(bp,-153,116,133);
        ew(bp,-153,-138,133);
    }

    private static void ew(XiaBlueprint bp,int a,int b,int z) {
        for (int x=a;x<=b;x++) for (int d=-1;d<=1;d++) surface(bp,x,z+d,d,RUT_EW);
    }

    private static void ns(XiaBlueprint bp,int x,int a,int b) {
        for (int z=a;z<=b;z++) for (int d=-1;d<=1;d++) surface(bp,x+d,z,d,RUT_NS);
    }

    private static void surface(XiaBlueprint bp,int x,int z,int d,String rut) {
        String ground=bp.getKey(x,0,z);
        if (!(ground.equals(XiaKeys.GRASS) || ground.equals(RAMMED) || ground.equals(ROAD)
                || ground.equals(XiaKeys.DIRT) || ground.equals(XiaKeys.COARSE_DIRT) || ground.equals(GRAVEL))) return;
        for (int y=1;y<=2;y++) {
            String k=bp.getKey(x,y,z);
            if (k.contains("_leaves[") || k.equals(XiaKeys.SHORT_GRASS) || k.equals(XiaKeys.FERN)
                    || k.equals(XiaKeys.DANDELION) || k.equals(XiaKeys.POPPY) || k.equals(XiaKeys.CORNFLOWER))
                bp.air(x,y,z);
            else if (!XiaKeys.AIR.equals(k)) return;
        }
        if (ground.equals(ROAD)) return;
        // Keep all three cells at road height. Wheel tracks run down the centre only.
        bp.put(x,0,z,d == 0 && ground.equals(XiaKeys.GRASS) ? rut : ROAD);
    }

    // 两列库棚背靠官署。西道卸粮，东道点验器物，中央留车场。
    private static void receiving(XiaBlueprint bp) {
        ew(bp,-246,-138,-180);
        ns(bp,-228,-198,-180);
        ns(bp,-151,-198,-180);
        fill(bp,-200,0,-192,-188,0,-183,RAMMED);
        fill(bp,-198,0,-191,-192,0,-184,GRAVEL);
        ns(bp,-190,-192,-180);
        frame(bp,"customs_grain",-218,-202,-192,-183,5,false);
        frame(bp,"customs_goods",-176,-158,-192,-183,5,false);
        ns(bp,-210,-183,-180);
        ns(bp,-167,-183,-180);
        for (int x : new int[]{-216,-211,-206}) {
            fill(bp,x,1,-190,x+2,1,-188,CraftFrame.WOOD);
            for (int i=0;i<3;i++) {
                putPot(bp,x+i,2,-190,"storage_pot");
                putPot(bp,x+i,2,-189,"grass_basket");
            }
        }
        fill(bp,-174,1,-190,-160,1,-190,CraftFrame.WOOD);
        for (int x=-173;x<=-161;x+=3) putPot(bp,x,2,-190,"storage_pot");
        for (int x : new int[]{-173,-162}) {
            fill(bp,x,1,-186,x+1,1,-186,PLANK);
            putPot(bp,x,2,-186,"pottery_dou");
            putPot(bp,x+1,2,-186,"pottery_basin");
        }
        // 粮袋避开北风，西北两面挡雨。东棚留出靠车的一面。
        screen(bp,-217,-203,-191,4);
        screen(bp,-175,-159,-191,4);
        fill(bp,-217,1,-190,-217,3,-186,MUD);
        fill(bp,-217,4,-190,-217,4,-186,CraftFrame.BEAM);
        fill(bp,-199,1,-192,-193,1,-192,XiaKeys.fence(false,true,false,true));
        for (int z : new int[]{-191,-188,-185}) putPot(bp,-200,1,z,"wood_trough");
    }

    private static void screen(XiaBlueprint bp,int w,int e,int z,int h) {
        fill(bp,w,1,z,e,1,z,CraftFrame.WOOD);
        for (int x=w;x<=e;x++) {
            int bay=(x-w)%5;
            fill(bp,x,2,z,x,h,z,bay==0 || x==e ? XiaKeys.log("spruce_log","y") : MUD);
            if (bay==2 || bay==3) bp.put(x,2,z,XiaKeys.modProps("reed_shutter","facing=south"));
        }
    }

    private static void guests(XiaBlueprint bp) {
        ew(bp,74,147,-180);
        ns(bp,87,-198,-180);
        ns(bp,136,-198,-180);
        frame(bp,"east_guest",100,122,-193,-183,6,true);
        screen(bp,101,121,-192,5);
        for (int x : new int[]{101,121}) {
            fill(bp,x,1,-191,x,1,-186,CraftFrame.WOOD);
            fill(bp,x,2,-191,x,3,-188,PALE);
            fill(bp,x,4,-191,x,4,-188,CraftFrame.BEAM);
        }
        for (int x : new int[]{107,115}) {
            bp.put(x,1,-184,CraftFrame.BASE);
            bp.put(x,2,-184,XiaKeys.modProps("grease_torch","lit=true","facing=up"));
        }
        fill(bp,102,1,-191,120,1,-191,CraftFrame.WOOD);
        for (int x : new int[]{103,109,113,119}) putPot(bp,x,2,-191,"white_pottery_dou");
        for (int x : new int[]{104,115}) {
            fill(bp,x,1,-188,x+3,1,-188,PLANK_SLAB_BOTTOM);
            fill(bp,x,1,-186,x+3,1,-186,PLANK_SLAB_BOTTOM);
        }
        ns(bp,111,-183,-178);
        for (int x : new int[]{93,129}) {
            fill(bp,x-2,0,-191,x+2,0,-184,GRAVEL);
            for (int z : new int[]{-190,-186}) putPot(bp,x,1,z,"wood_trough");
        }
    }

    private static void market(XiaBlueprint bp) {
        // 南市在原有树群间分成两臂，中央宽街直对里居。
        frame(bp,"market_weigh",-216,-200,48,56,5,true);
        frame(bp,"market_baskets",-173,-165,48,57,4,false);
        ew(bp,-232,-148,59);
        ns(bp,-207,45,64);
        ns(bp,-181,45,64);
        for (int x : new int[]{-214,-205,-171}) {
            fill(bp,x,1,50,x+3,1,50,CraftFrame.WOOD);
            putPot(bp,x,2,50,"grass_basket");
            putPot(bp,x+1,2,50,"pottery_basin");
            putPot(bp,x+3,2,50,"storage_pot");
        }
        for (int x : new int[]{-215,-202,-172}) {
            fill(bp,x,1,52,x+2,1,52,PLANK);
            putPot(bp,x,2,52,"pottery_dou");
            putPot(bp,x+2,2,52,"grass_basket");
        }
        for (int x : new int[]{-212,-203,-170}) putPot(bp,x,1,54,"stone_mortar");
        fill(bp,-197,0,51,-193,0,57,GRAVEL);
        fill(bp,-196,1,52,-196,1,55,XiaKeys.log("oak_log","z"));
    }

    private static void commons(XiaBlueprint bp) {
        // 牲畜院以东做饲草与套具间，池北接临水里居的洗晒院。
        frame(bp,"west_foraging",-161,-151,92,104,5,false);
        for (int z : new int[]{94,98,102}) {
            fill(bp,-159,1,z,-158,1,z,XiaKeys.log("oak_log","x"));
            putPot(bp,-154,1,z,"grass_basket");
            putPot(bp,-153,1,z,"wood_trough");
        }
        fill(bp,-160,1,93,-160,2,103,CraftFrame.WOOD);
        for (int z : new int[]{94,98,102}) {
            bp.put(-160,3,z,XiaKeys.log("oak_log","y"));
            bp.put(-160,4,z,XiaKeys.log("oak_log","y"));
        }
        HomeRow.rail(bp,-160,5,93,103);
        ns(bp,-156,83,92);
        ns(bp,-156,104,115);
        frame(bp,"north_laundry",-107,-91,70,79,4,true);
        fill(bp,-105,0,74,-93,0,77,GRAVEL);
        for (int x : new int[]{-105,-102,-96,-93}) {
            putPot(bp,x,1,72,"drying_rack");
            putPot(bp,x,1,76,"wood_trough");
            putPot(bp,x+1,1,76,"pottery_basin");
        }
        for (int x : new int[]{-106,-95}) {
            fill(bp,x,1,78,x+3,1,78,CraftFrame.WOOD);
            bp.put(x+1,2,78,XiaKeys.mc("white_carpet"));
            bp.put(x+2,2,78,XiaKeys.mc("white_carpet"));
            putPot(bp,x+3,2,78,"grass_basket");
        }
        ns(bp,-99,64,70);
        ns(bp,-99,79,83);
        ew(bp,-112,-99,81);
    }

    private static void grain(XiaBlueprint bp) {
        frame(bp,"field_receiving",68,88,176,184,5,false);
        screen(bp,69,75,183,4);
        screen(bp,81,87,183,4);
        ns(bp,78,173,176);
        ns(bp,78,184,190);
        for (int x : new int[]{70,74,80,84}) {
            fill(bp,x,1,181,x+2,1,182,CraftFrame.WOOD);
            putPot(bp,x,2,181,"storage_pot");
            putPot(bp,x+1,2,182,"grass_basket");
            putPot(bp,x+2,2,181,"grass_basket");
        }
        for (int x : new int[]{71,83}) putPot(bp,x,1,178,"quern");
        ew(bp,63,95,186);
        ns(bp,64,173,186);
    }

    private static void frame(XiaBlueprint bp,String name,int w,int e,int n,int s,int top,boolean thatch) {
        for (int x=w;x<=e;x++) for (int z=n;z<=s;z++) {
            for (int y=1;y<=top;y++) {
                String k=bp.getKey(x,y,z);
                if (k.equals(XiaKeys.SHORT_GRASS) || k.equals(XiaKeys.FERN) || k.contains("_leaves[")
                        || k.equals(XiaKeys.POPPY) || k.equals(XiaKeys.DANDELION) || k.equals(XiaKeys.CORNFLOWER))
                    bp.air(x,y,z);
            }
        }
        fill(bp,w,0,n,e,0,s,PLANK);
        int c=(w+e)/2;
        int[] posts=e-w<12 ? new int[]{w,e} : new int[]{w,c-3,c+3,e};
        CraftFrame.frame(bp,posts,n,s,top);
        if (thatch) hallRoof(bp,name,w-1,e+1,n-1,s+1,top+1);
        else XiaOuterKit.roofPlankGable(bp,name,w-1,e+1,n-1,s+1,top+1,e-w>=s-n,"spruce_planks",null);
    }

    private static void verges(XiaBlueprint bp) {
        // 以树列标出城郊道路，宅门前的横道不种树。
        for (int z : new int[]{-167,-153,-110,-70,-52,-18,17,42,80,121,152,169}) {
            XiaArchKit.tree(bp,143,z,701+z);
            XiaArchKit.tree(bp,-241,z-3,721+z);
        }
        for (int[] point : new int[][]{{-232,-186},{-148,-189},{81,-189},{97,-194},{125,-194},{140,-188},
                {-230,55},{-152,48}}) {
            XiaArchKit.tree(bp,point[0],point[1],719);
        }
        for (int x : new int[]{-225,-199,-178,-146,-120,-87,-56,-24,21,47,82,101,126})
            XiaArchKit.tree(bp,x,195,800+x);
    }
}
