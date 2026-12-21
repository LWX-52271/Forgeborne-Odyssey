package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

/** 东园。榭中保留三席，西出临水，南北两路接原桥轴。 */
final class EastGarden {
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String FLOOR = XiaKeys.mc("spruce_planks");
    private static final String EDGE = XiaKeys.st("hall_plinth");
    private static final int[] BOTH = {-1,1};

    private EastGarden() {}

    static void build(XiaBlueprint bp) {
        XiaOuterKit.pond(bp,100,36,13,9);
        paths(bp);
        shore(bp);
        bridge(bp);
        pavilion(bp);
    }

    private static void paths(XiaBlueprint bp) {
        // 绕开北侧树群和南岸老树，在桥头各收为三格。
        int north=25, south=45;
        for (int x=86; x<=123; x++) {
            int n = x<92 ? 25 : x<95 ? 24 : x<97 ? 22 : x<105 ? 20 : x<111 ? 19 : 17;
            int s = x<90 ? 45 : x<94 ? 48 : x<104 ? 51 : x<111 ? 49 : x<117 ? 47 : 45;
            // 相邻路段按两列搭接，拐弯时也能并行。
            fill(bp,x-1,0,Math.min(n,north)-1,x,0,Math.max(n,north)+1,ROAD);
            fill(bp,x-1,0,Math.min(s,south)-1,x,0,Math.max(s,south)+1,ROAD);
            north=n;
            south=s;
        }
        fill(bp,85,0,24,86,0,46,ROAD);
        fill(bp,99,0,19,101,0,24,ROAD);
        fill(bp,99,0,48,101,0,52,ROAD);
        fill(bp,117,0,18,118,0,31,ROAD);
        fill(bp,117,0,41,118,0,46,ROAD);
        for (int z : new int[]{18,46}) {
            fill(bp,111,0,z,121,0,z,ROAD);
        }
        // 林下留短凳，零星草丛避开游路及原树干。
        fill(bp,105,1,22,108,1,22,PLANK_SLAB_BOTTOM);
        fill(bp,89,1,42,91,1,42,PLANK_SLAB_BOTTOM);
        for (int x=87; x<=121; x++) for (int z=16; z<=51; z++) {
            if (!XiaKeys.GRASS.equals(bp.getKey(x,0,z)) || bp.getId(x,1,z)!=XiaBlueprint.AIR) continue;
            if (z>=25 && z<=47 && (x<=114 || (z>=30 && z<=42))) continue;
            int k=XiaCapitalLayout.randInt(x,z,837,23);
            if (k<3) bp.put(x,1,z,k==0 ? XiaKeys.FERN : XiaKeys.SHORT_GRASS);
            if (k==3) bp.put(x,1,z,XiaKeys.DANDELION);
        }
        // 植丛围合两处歇脚地，避开环路的转折和桥头。
        for (int[] c : new int[][]{{89,19},{99,15},{111,23},{114,51},{94,44},{104,24}}) {
            for (int dx=-2;dx<=2;dx++) for (int dz=-1;dz<=1;dz++) {
                int x=c[0]+dx, z=c[1]+dz;
                if (!XiaKeys.GRASS.equals(bp.getKey(x,0,z)) || Math.abs(dx)+Math.abs(dz)>2) continue;
                int k=XiaCapitalLayout.randInt(x,z,521,5);
                bp.put(x,1,z,dx==0 && dz==0 ? XiaKeys.leaves("oak_leaves") :
                        k==0 ? XiaKeys.DANDELION : k==1 ? XiaKeys.CORNFLOWER : XiaKeys.FERN);
            }
        }
        for (int[] p : new int[][]{{95,19},{105,46},{119,30},{119,42}}) {
            int x=p[0], z=p[1];
            bp.put(x,1,z,XiaKeys.st("hall_foot"));
            bp.put(x,2,z,XiaKeys.st("hall_capital"));
            bp.put(x,3,z,XiaKeys.modProps("grease_torch","lit=true","facing=up"));
        }
        // 东径外的候坐处，原水罐靠在长凳北头。
        fill(bp,131,0,34,134,0,38,RAMMED);
        fill(bp,133,1,35,133,1,37,PLANK_SLAB_BOTTOM);
        putPot(bp,132,1,34,"storage_pot");
        for (int z : new int[]{34,38}) bp.put(134,1,z,XiaKeys.leaves("oak_leaves"));
    }

    private static void shore(XiaBlueprint bp) {
        // 两处浅湾，黏土封底。木桥与榭前保留开阔水面。
        for (int[] c : new int[][]{{93,30,4,3},{107,42,4,3},{89,37,2,3}}) {
            for (int dx=-c[2]; dx<=c[2]; dx++) for (int dz=-c[3]; dz<=c[3]; dz++) {
                int x=c[0]+dx, z=c[1]+dz;
                if (dx*dx*9+dz*dz*c[2]*c[2]>9*c[2]*c[2] || XiaKeys.WATER.equals(bp.getKey(x,0,z))) continue;
                bp.put(x,-1,z,XiaKeys.CLAY);
                bp.put(x,0,z,XiaKeys.WATER);
            }
        }
        for (int x=87; x<=113; x++) for (int z=26; z<=46; z++) {
            String ground=bp.getKey(x,0,z);
            if (ROAD.equals(ground) || XiaKeys.WATER.equals(ground)) continue;
            boolean wet=false;
            for (int d : BOTH) wet |= XiaKeys.WATER.equals(bp.getKey(x+d,0,z)) ||
                    XiaKeys.WATER.equals(bp.getKey(x,0,z+d));
            if (!wet) continue;
            int k=XiaCapitalLayout.randInt(x,z,613,9);
            bp.put(x,0,z,k<3 ? XiaKeys.CLAY : k<5 ? GRAVEL : XiaKeys.GRASS);
            if (k>=5) bp.put(x,1,z,k==5 ? XiaKeys.FERN : k==6 ? XiaKeys.leaves("oak_leaves") : XiaKeys.SHORT_GRASS);
        }
        for (int[] p : new int[][]{{88,30,2},{93,26,1},{106,45,2},{111,43,1}}) {
            bp.put(p[0],0,p[1],XiaKeys.GRASS);
            fill(bp,p[0],1,p[1],p[0],p[2],p[1],XiaKeys.mcProps("sugar_cane","age=0"));
        }
    }

    private static String step(XiaDir dir) {
        return XiaKeys.mcProps("oak_stairs","facing="+dir.key(),"half=bottom","shape=straight","waterlogged=false");
    }

    private static void bridge(XiaBlueprint bp) {
        // 夯土桥台承接踏步和首尾横木，游路止于踏步外沿。
        fill(bp,99,0,23,101,0,24,RAMMED);
        fill(bp,99,0,48,101,0,49,RAMMED);
        fill(bp,99,1,24,101,1,48,PLANK);
        fill(bp,99,1,23,101,1,23,step(XiaDir.SOUTH));
        fill(bp,99,1,49,101,1,49,step(XiaDir.NORTH));
        for (int x : new int[]{98,102}) {
            fill(bp,x,1,24,x,1,48,FLOOR);
            for (int z=24; z<=48; z++) {
                bp.put(x,2,z,XiaKeys.fence(z>24,false,z<48,false));
                if ((z-24)%4==0) {
                    fill(bp,x,-1,z,x,0,z,XiaKeys.log("oak_log","y"));
                    bp.put(x,1,z,BEAM);
                }
            }
        }
    }

    private static void pavilion(XiaBlueprint bp) {
        fill(bp,113,0,31,123,0,41,EDGE);
        fill(bp,114,0,32,122,0,40,FLOOR);
        fill(bp,110,1,33,113,1,39,PLANK);
        fill(bp,113,1,35,113,1,37,step(XiaDir.WEST));
        fill(bp,114,0,35,122,0,35,PLANK);
        fill(bp,114,0,37,122,0,37,PLANK);
        outline(bp,114,122,32,40,5,5,BEAM);
        for (int d : BOTH) {
            int z=36+d*4;
            for (int x : new int[]{114,116,120,122}) hallColumn(bp,x,z,1,5);
            for (int x : new int[]{114,122}) hallColumn(bp,x,36+d*2,1,5);
            for (int x : new int[]{116,120}) fill(bp,x,5,33,x,5,39,BEAM);
            for (int x : new int[]{115,121}) {
                bp.put(x,1,z,BEAM);
                bp.put(x,2,z,XiaKeys.modProps("hall_panel","facing="+(d<0?"south":"north")));
            }
            int rail=36+d*3;
            fill(bp,110,-1,rail,110,1,rail,XiaKeys.log("oak_log","y"));
            fill(bp,113,-1,rail,113,1,rail,XiaKeys.log("oak_log","y"));
            for (int x=110;x<=113;x++) bp.put(x,2,rail,XiaKeys.fence(false,x<113,false,x>110));
            int seat=d<0 ? 34 : 38;
            mat(bp,115,seat);
            fill(bp,116,1,seat,117,1,seat,BEAM);
            putPot(bp,116,2,seat,d<0 ? "white_pottery_dou" : "lacquer_tray");
            putPot(bp,121,1,seat,d<0 ? "storage_pot" : "pottery_basin");
        }
        mat(bp,118,36);
        hallRoof(bp,"noble_park_water_pavilion",113,123,30,42,6);
    }

    private static void mat(XiaBlueprint bp,int x,int z) {
        putMat(bp,x,1,z);
        bp.put(x,1,z+1,XiaKeys.modProps("straw_mat","facing=south","part=head","occupied=false"));
    }
}
