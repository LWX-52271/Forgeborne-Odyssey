package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

final class NorthRites {
    private NorthRites() {}

    static void build(XiaBlueprint bp) {
        gate(bp,-30,-207);
        gate(bp,-187,-206);
        shrine(bp,-89);
        shrine(bp,29);
        altar(bp);
        shaft(bp);
    }

    private static void gate(XiaBlueprint bp,int x,int z) {
        HomeRow.ring(bp,x-4,x+4,z-4,z+2,5);
        for (int end : new int[]{z-4,z+2}) {
            HomeRow.tie(bp,x-2,x+2,3,end);
            for (int dx : new int[]{-2,2}) post(bp,x+dx,end,1,2,true);
        }
        fill(bp,x-1,0,z-4,x+1,0,z+2,ROAD);
        for (int dx : new int[]{-3,3}) {
            bp.put(x+dx,1,z,CraftFrame.BASE);
            bp.put(x+dx,2,z,XiaKeys.modProps("grease_torch","lit=true","facing=up"));
        }
    }

    private static void column(XiaBlueprint bp,int x,int z) {
        bp.put(x,3,z,XiaKeys.st("hall_foot"));
        bp.put(x,4,z,XiaKeys.st("hall_post"));
        bp.put(x,5,z,CraftFrame.BEAM);
    }

    private static void shrine(XiaBlueprint bp,int c) {
        fill(bp,c-16,2,-227,c+16,2,-215,PLANK);
        fill(bp,c-2,2,-226,c+2,2,-215,CraftFrame.WOOD);
        fill(bp,c-17,5,-213,c+17,5,-213,CraftFrame.BEAM);
        for (int dx : new int[]{-17,-12,-7,-3,3,7,12,17}) {
            column(bp,c+dx,-213);
            fill(bp,c+dx,3,-214,c+dx,5,-214,DARK_Y);
        }
        for (int dx : new int[]{-12,-7,7,12}) {
            column(bp,c+dx,-225);
            column(bp,c+dx,-217);
            fill(bp,c+dx,5,-227,c+dx,5,-215,CraftFrame.BEAM);
        }
        for (int dx : new int[]{-10,-5,5,10}) {
            bp.put(c+dx,4,-214,XiaKeys.lattice(com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir.SOUTH));
            bp.put(c+dx,5,-214,XiaKeys.lattice(com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir.SOUTH));
        }
        for (int x=c-15;x<=c+15;x+=3) {
            bp.put(x,4,-227,bp.getKey(x,3,-227));
            fill(bp,x-1,3,-227,x+1,3,-227,CraftFrame.WOOD);
        }
        for (int x : new int[]{c-15,c+15}) {
            bp.put(x+(x<c?1:-1),3,-215,bp.getKey(x,3,-215));
            bp.air(x,3,-215);
        }
        for (int dx : new int[]{-2,0,2}) {
            bp.put(c+dx,4,-225,bp.getKey(c+dx,3,-225));
            bp.put(c+dx,3,-225,CraftFrame.BEAM);
        }
        bp.put(c-1,3,-225,CraftFrame.BEAM);
        bp.put(c+1,3,-225,CraftFrame.BEAM);
        HomeRow.completeSeats(bp,c-15,c+15,-226,-216,3,3);
    }

    private static void altar(XiaBlueprint bp) {
        for (int y=1;y<=3;y++) {
            int z=-222-4*y;
            for (int x=-32;x<=-28;x++) bp.put(x,y,z,XiaKeys.stair("rammed_earth_stairs",
                    com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir.NORTH,"bottom"));
            for (int d : new int[]{-1,1}) {
                int x=-30+d*(16-4*y);
                for (int dz : new int[]{-1,1}) bp.put(x,y+1,-238+dz*(16-4*y),CraftFrame.CAP);
            }
        }
        for (int dx : new int[]{-4,4}) {
            fill(bp,-30+dx,0,-225,-30+dx,0,-213,GRAVEL);
            for (int z : new int[]{-224,-215}) {
                bp.put(-30+dx,1,z,CraftFrame.BASE);
                putPot(bp,-30+dx,2,z,"pottery_li");
            }
        }
        // 两侧祭坑外缘留一格土边，走道不切入坑口。
        for (int x : new int[]{-54,-6}) {
            fill(bp,x-1,0,-256,x+1,0,-213,ROAD);
            fill(bp,Math.min(x,-30),0,-214,Math.max(x,-30),0,-214,ROAD);
            fill(bp,Math.min(x,-30),0,-252,Math.max(x,-30),0,-252,ROAD);
            fill(bp,x,0,-238,x==-54 ? -43 : -17,0,-237,GRAVEL);
        }
        for (int x : new int[]{-58,-2}) {
            for (int z : new int[]{-220,-212,-247,-255}) {
                int cx=x==-58 && z<-240 ? -60 : x;
                for (int side : new int[]{-2,2})
                    for (int end : new int[]{-2,2}) bp.put(cx+side,1,z+end,CraftFrame.CAP);
            }
        }
        fill(bp,-89,0,-209,-35,0,-208,ROAD);
        fill(bp,-25,0,-209,29,0,-208,ROAD);
        fill(bp,-36,0,-215,-24,0,-214,ROAD);
        for (int x : new int[]{-36,-24}) fill(bp,x,0,-214,x,0,-209,ROAD);
        for (int c : new int[]{-89,29}) fill(bp,c,0,-211,c,0,-208,ROAD);
    }

    private static void shaft(XiaBlueprint bp) {
        // 南坡顶在南侧，沿负 Z 下行。墓室前梁断开三格供通行。
        for (int x=-190;x<=-184;x++) for (int y=-2;y<=0;y++)
            bp.put(x,y,-234+y,XiaKeys.stair("rammed_earth_stairs",
                    com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir.SOUTH,"bottom"));
        fill(bp,-188,-3,-240,-186,-3,-237,GRAVEL);
        for (int x=-188;x<=-186;x++) {
            bp.air(x,1,-241);
            bp.put(x,-2,-241,XiaKeys.mcProps("oak_stairs","facing=north","half=bottom","shape=straight","waterlogged=false"));
        }
        for (int x : new int[]{-194,-189,-185,-180}) post(bp,x,-241,-1,1,true);
        for (int x : new int[]{-191,-183}) post(bp,x,-247,-1,1,true);
        HomeRow.tie(bp,-194,-180,1,-247);
        HomeRow.tie(bp,-194,-189,1,-241);
        HomeRow.tie(bp,-185,-180,1,-241);
        HomeRow.rail(bp,-194,1,-247,-241);
        HomeRow.rail(bp,-180,1,-247,-241);
        for (int x : new int[]{-201,-173}) fill(bp,x,0,-256,x,0,-234,CraftFrame.BASE);
        for (int x : new int[]{-210,-164}) {
            fill(bp,x-1,0,-260,x+1,0,-216,ROAD);
            fill(bp,Math.min(x,-187),0,-217,Math.max(x,-187),0,-216,ROAD);
        }
        for (int x : new int[]{-219,-155}) for (int z : new int[]{-258,-246,-234,-222}) {
            int dir=x<-187 ? 1 : -1;
            fill(bp,x+3*dir,0,z+4,x+8*dir,0,z+4,GRAVEL);
            for (int dx=-2;dx<=2;dx++) {
                bp.put(x+dx,2,z+4,bp.getKey(x+dx,1,z+4));
                bp.put(x+dx,1,z+4,dx==0 ? CraftFrame.BEAM : CraftFrame.WOOD);
            }
        }
    }
}
