package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

/** 西市。两列常设铺面向内街，十字街旁另设可拆的编席棚。 */
final class WestMarket {
    private static final int[] BOTH = {-1, 1};
    private static final String SCREEN = XiaKeys.wattle(true, false, true, false);
    private static final String CANE = XiaKeys.st("woven_awning");
    private static final String BOARD = XiaKeys.mc("spruce_planks");

    private static final String JOINT = XiaKeys.st("hall_beam");
    private static final String RIDGE = XiaKeys.mcProps("dark_oak_slab","type=bottom","waterlogged=false");

    private WestMarket() {}

    static void build(XiaBlueprint bp) {
        // 次街接入横街，后巷用于卸货。井前与两列铺面之间留横路。
        for (int x : new int[]{-207,-173}) fill(bp,x-1,0,-31,x+1,0,43,ROAD);
        for (int z : new int[]{-20,20,33}) fill(bp,-231,0,z,-149,0,z,ROAD);
        for (int x : new int[]{-227,-154}) fill(bp,x,0,-31,x,0,43,ROAD);

        shop(bp,-218,-27,6,true, "storage_pot","pottery_li","pottery_basin","pottery_dou");
        shop(bp,-163,-27,5,false,"grass_basket","quern","stone_mortar","storage_pot");
        shop(bp,-218,-14,5,false,"bronze_jue","bronze_ding","lacquer_tray","bronze_jue");
        shop(bp,-163,-14,7,true, "lacquer_tray","white_pottery_dou","pottery_dou","grass_basket");
        shop(bp,-218,13,7,true, "pottery_li","pottery_basin","pottery_dou","storage_pot");
        shop(bp,-163,13,5,false,"grass_basket","loom","drying_rack","grass_basket");
        shop(bp,-218,27,5,false,"quern","stone_mortar","grass_basket","storage_pot");
        shop(bp,-163,27,6,true, "pottery_dou","lacquer_tray","white_pottery_dou","storage_pot");
        shop(bp,-218,39,6,true, "storage_pot","grass_basket","pottery_basin","pottery_li");
        shop(bp,-163,39,5,false,"wood_trough","pottery_basin","storage_pot","grass_basket");

        // 北侧保留两领临街席，南侧则是试用、分装的低案。
        booth(bp,-212,-5,"bronze_jue","lacquer_tray");
        booth(bp,-178,-5,"white_pottery_dou","grass_basket");
        booth(bp,-202,6,"pottery_li","pottery_dou");
        booth(bp,-179,6,"grass_basket","pottery_basin");
        shade(bp,-200,-25,71);
        shade(bp,-181,-16,73);
        shade(bp,-229,7,75);
        shade(bp,-152,19,77);
        shade(bp,-202,26,79);
        shade(bp,-180,28,81);

        // 大宗货物在内街分装，磨盘与晾架分别靠近谷铺和织铺。
        yard(bp,-200,-29,"storage_pot","grass_basket","pottery_basin");
        yard(bp,-181,-24,"grass_basket","storage_pot","stone_mortar");
        yard(bp,-202,15,"pottery_basin","pottery_li","storage_pot");
        yard(bp,-180,16,"grass_basket","drying_rack","loom_n");
        fill(bp,-204,0,36,-197,0,41,XiaKeys.COARSE_DIRT);
        for (int dz : new int[]{36,40}) {
            fill(bp,-204,1,dz,-200,1,dz,DARK_X);
            fill(bp,-204,1,dz+1,-200,1,dz+1,DARK_X);
            fill(bp,-203,2,dz,-201,2,dz,DARK_X);
        }
        putPot(bp,-197,1,37,"wood_trough");
        putPot(bp,-197,1,39,"grass_basket");

        XiaOuterKit.well(bp,-182,39);
        for (int dx : BOTH) for (int dz : BOTH) bp.put(-182+dx,4,39+dz,JOINT);
        bp.put(-182,4,39,XiaKeys.modProps("court_well_axle","facing=east"));
        for (int d : BOTH) {
            fill(bp,-184,0,39+d*2,-180,0,39+d*2,GRAVEL);
            fill(bp,-182+d*2,0,38,-182+d*2,0,40,GRAVEL);
        }
        fill(bp,-187,0,39,-185,0,39,ROAD);
        putPot(bp,-177,1,38,"wood_trough");
        putPot(bp,-177,1,40,"pottery_basin");
        putPot(bp,-176,1,40,"storage_pot");
    }

    private static void support(XiaBlueprint bp, int x, int z, int beam) {
        bp.put(x,1,z,XiaKeys.st("post_base"));
        post(bp,x,z,2,beam-1,false);
    }

    private static void mat(XiaBlueprint bp,int x,int z) {
        putMat(bp,x,1,z);
        bp.put(x,1,z+1,XiaKeys.modProps("straw_mat","facing=south","part=head","occupied=false"));
    }

    private static void shop(XiaBlueprint bp,int x,int z,int half,boolean straw,
                             String sample,String work,String goods,String reserve) {
        int face = x < -190 ? 1 : -1;
        int front = x+face*half, back = x-face*half;
        int beam = straw ? 5 : 4;
        String label = "market_"+x+"_"+z;
        if (straw) XiaOuterKit.roofGable(bp,label,x-half-1,x+half+1,z-4,z+4,beam+1,true,null);
        else XiaOuterKit.roofPlankGable(bp,label,x-half-1,x+half+1,z-4,z+4,beam+1,true,BOARD,null);
        // 木棚脊板落在坡顶，四个角及中柱用通高梁头承接半宽横木。
        if (!straw) fill(bp,x-half-1,beam+3,z,x+half+1,beam+3,z,RIDGE);
        for (int side : BOTH) {
            int end = z+side*3;
            beamX(bp,x-half,x+half,beam,end);
            for (int px : new int[]{front,x,back}) {
                support(bp,px,end,beam);
                bp.put(px,beam,end,JOINT);
                beamZ(bp,px,beam,z-2,z+2);
            }
            mat(bp,x+side*2,z+1);
            // 后墙留一格高通风口，端部挡风，中央开口直通卸货巷。
            int wall = z+side*2;
            fill(bp,back,1,wall,back,beam-2,wall,SCREEN);
            fill(bp,back+face,1,end,x-face,2,end,XiaKeys.wattle(false,true,false,true));
        }
        fill(bp,x-3,0,z+1,x+3,0,z+2,PLANK);
        fill(bp,front,0,z-2,x+face*4,0,z+2,ROAD);
        // 柜台两端都能绕行。大铺用折角案，短棚只设一字案。
        int c = front-face;
        fill(bp,c,1,z-1,c,1,z+1,straw ? BOARD : PLANK);
        if (half > 5) fill(bp,c-face,1,z-1,c-2*face,1,z-1,BOARD);
        putPot(bp,c,2,z-1,sample);
        putPot(bp,c,2,z+1,goods);
        putPot(bp,x-face*2,1,z-2,work);
        putPot(bp,back+face,1,z+2,reserve);
        putPot(bp,back+face,1,z-2,straw ? "storage_pot" : "grass_basket");
        if (half > 5) putPot(bp,c-2*face,2,z-1,reserve);
        if (straw) {
            for (int side : BOTH) {
                int end = z+3*side;
                fill(bp,front,4,end,front+2*face,4,end,JOINT);
            }
            fill(bp,front+face,4,z-2,front+2*face,4,z+2,CANE);
        }
    }

    private static void booth(XiaBlueprint bp,int x,int z,String a,String b) {
        int edge = z < 0 ? -1 : 1;
        for (int side : BOTH) {
            for (int dz : BOTH) support(bp,x+side*3,z+dz*2,3);
            beamZ(bp,x+side*3,3,z-2,z+2);
            beamX(bp,x-2,x+2,3,z+side*2);
        }
        for (int dx : BOTH) for (int dz = -2; dz <= 2; dz += 2)
            bp.put(x+dx*3,3,z+dz,JOINT);
        fill(bp,x-2,3,z,x+2,3,z,JOINT);
        fill(bp,x-3,4,z-2,x+3,4,z+2,CANE);
        fill(bp,x-2,1,z+edge,x+1,1,z+edge,PLANK);
        putPot(bp,x-2,2,z+edge,a);
        putPot(bp,x+1,2,z+edge,b);
        if (z < 0) mat(bp,x+2,z+1);
        else putPot(bp,x+2,1,z,"storage_pot");
    }

    private static void yard(XiaBlueprint bp,int x,int z,String a,String b,String tool) {
        fill(bp,x-4,0,z-1,x+4,0,z+1,XiaKeys.COARSE_DIRT);
        fill(bp,x-3,0,z-2,x+2,0,z+2,ROAD);
        fill(bp,x-3,1,z-1,x+3,1,z-1,BOARD);
        for (int dx : BOTH) {
            support(bp,x+dx*3,z-1,3);
            bp.put(x+dx*3,3,z-1,JOINT);
            fill(bp,x+dx*3,3,z,x+dx*3,3,z+1,JOINT);
        }
        fill(bp,x-2,3,z-1,x+2,3,z-1,JOINT);
        fill(bp,x-2,3,z,x+2,3,z+1,CANE);
        putPot(bp,x-2,2,z-1,a);
        putPot(bp,x+1,2,z-1,b);
        putPot(bp,x+3,1,z+1,tool);
        putPot(bp,x-3,1,z,a);
    }

    private static void shade(XiaBlueprint bp,int x,int z,int salt) {
        for (int dx=-3; dx<=3; dx++) for (int dz=-2; dz<=2; dz++) {
            if (Math.abs(dx)+Math.abs(dz)>3 || ROAD.equals(bp.getKey(x+dx,0,z+dz))) continue;
            bp.put(x+dx,0,z+dz,XiaCapitalLayout.rnd(dx,dz,salt)<.65 ? XiaKeys.GRASS : XiaKeys.COARSE_DIRT);
        }
        fill(bp,x-1,0,z,x+1,0,z,XiaKeys.GRASS);
        fill(bp,x,0,z-1,x,0,z+1,XiaKeys.GRASS);
        tree(bp,x,z,salt);
        fill(bp,x-1,1,z+2,x+1,1,z+2,PLANK_SLAB_BOTTOM);
    }
}

