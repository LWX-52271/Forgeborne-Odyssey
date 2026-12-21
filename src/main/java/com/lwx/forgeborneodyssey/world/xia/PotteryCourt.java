package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

/** 西北陶坊。沿东西向运坯道串联泥池、轮棚、阴干架及露天窑群。 */
final class PotteryCourt {
    private static final String WOOD = XiaKeys.mc("spruce_planks");
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String SIDE = XiaKeys.wattle(false,true,false,true);
    private static final String CAP = XiaKeys.slab("rammed_earth_slab","bottom");

    private PotteryCourt() {}

    static void build(XiaBlueprint bp) {
        // 西南部与共井院重合，轮棚改沿原北墙布置，窑场留在东侧。
        fill(bp,-54,0,76,-8,0,85,RAMMED);
        fill(bp,-22,0,86,-8,0,108,RAMMED);
        fill(bp,-22,0,91,-8,0,92,ROAD);
        fill(bp,-54,0,82,-9,0,84,ROAD);
        fill(bp,-22,0,82,-21,0,107,ROAD);
        mat(bp,-42,90);
        for (int x=-44;x<=-28;x+=4) mat(bp,x,103);
        wall(bp);
        clay(bp);
        wheels(bp);
        racks(bp);
        firing(bp);
        store(bp);
    }

    private static void pier(XiaBlueprint bp,int x,int z,boolean post) {
        bp.put(x,1,z,post ? BEAM : XiaKeys.st("formwork_earth_wall"));
        bp.put(x,2,z,post ? BEAM : RAMMED);
        bp.put(x,3,z,CAP);
    }

    private static void wall(XiaBlueprint bp) {
        for (int x=-54;x<=-8;x++) {
            pier(bp,x,76,(x+54)%6==0);
            if (x>=-22) pier(bp,x,108,(x+54)%6==0);
        }
        for (int z=76;z<=108;z++) {
            if (z<88 || z>96) pier(bp,-8,z,(z-76)%8==0);
            if (z<82 || z==85) pier(bp,-54,z,z==76 || z==81);
        }
        for (int z=88;z<=96;z++) bp.put(-8,0,z,ROAD);
        for (int z : new int[]{87,97}) {
            bp.put(-8,1,z,XiaKeys.st("post_base"));
            post(bp,-8,z,2,3,true);
            bp.put(-8,4,z,BEAM);
            bp.put(-9,4,z,BEAM);
        }
        fill(bp,-8,4,88,-8,4,96,WOOD);
        for (int z : new int[]{87,97}) {
            bp.put(-8,3,z,BEAM);
            bp.put(-9,3,z,PLANK_SLAB_TOP);
        }
        fill(bp,-9,4,88,-9,4,96,PLANK_SLAB_TOP);
        fill(bp,-9,5,86,-8,5,98,XiaKeys.st("woven_awning"));
        // 两座展案让开支巷，陶器与案面直接接触。
        for (int z : new int[]{84,98}) {
            int end=z==84 ? 87 : 102;
            fill(bp,-6,1,z,-6,1,end,WOOD);
            putPot(bp,-6,2,z,z==84?"white_pottery_dou":"pottery_li");
            putPot(bp,-6,2,z+2,"pottery_basin");
            putPot(bp,-6,2,end,z==84?"pottery_dou":"storage_pot");
        }
        putPot(bp,-6,1,103,"grass_basket");
    }

    private static void clay(XiaBlueprint bp) {
        fill(bp,-52,0,78,-44,0,82,GRAVEL);
        fill(bp,-51,1,79,-46,1,81,XiaKeys.CLAY);
        fill(bp,-50,0,80,-47,0,80,XiaKeys.CLAY);
        fill(bp,-50,1,80,-47,1,80,XiaKeys.WATER);
        putPot(bp,-52,1,79,"wood_trough");
        putPot(bp,-52,1,81,"wood_trough");
        fill(bp,-51,1,78,-48,1,78,XiaKeys.CLAY);
        putPot(bp,-49,2,78,"pottery_basin");
    }

    private static void frame(XiaBlueprint bp,int[] xs,int n,int s,int y) {
        for (int x : xs) beamZ(bp,x,y,n+1,s-1);
        for (int z : new int[]{n,s}) {
            beamX(bp,xs[0],xs[xs.length-1],y,z);
            for (int x : xs) {
                bp.put(x,1,z,XiaKeys.st("post_base"));
                post(bp,x,z,2,y-1,false);
                bp.put(x,y,z,BEAM);
            }
        }
    }

    private static void mat(XiaBlueprint bp,int x,int z) {
        putMat(bp,x,1,z);
        bp.put(x,1,z+1,XiaKeys.modProps("straw_mat","facing=south","part=head","occupied=false"));
    }

    private static void wheels(XiaBlueprint bp) {
        XiaOuterKit.roofGable(bp,"craft_pottery_wheel_shed",-46,-27,76,82,6,true,null);
        frame(bp,new int[]{-45,-40,-35,-28},77,81,5);
        for (int x=-44;x<=-29;x++) {
            if (x==-40 || x==-35) continue;
            fill(bp,x,1,77,x,2,77,SIDE);
        }
        for (int x : new int[]{-42,-37,-32}) {
            fill(bp,x-1,0,78,x+1,0,79,XiaKeys.CLAY);
            putPot(bp,x,1,79,"pottery_wheel");
            putPot(bp,x+1,1,79,"pottery_basin");
            bp.put(x,1,81,XiaKeys.st("woven_awning"));
        }
        // 案架在轮后。泥料在轮左，盛水盆靠右；每架轮前留出操作位。
        for (int x : new int[]{-42,-37,-32}) {
            fill(bp,x-1,1,78,x+1,1,78,WOOD);
            putPot(bp,x-1,2,78,x==-37 ? "pottery_li" : "pottery_dou");
            putPot(bp,x+1,2,78,x==-32 ? "grass_basket" : "pottery_basin");
            bp.put(x-1,1,79,XiaKeys.CLAY);
        }
        fill(bp,-30,1,78,-29,1,78,WOOD);
        putPot(bp,-30,2,78,"pottery_li");
        putPot(bp,-29,2,78,"pottery_dou");
        putPot(bp,-29,1,80,"storage_pot");
        putPot(bp,-44,1,78,"pottery_litter");
    }

    private static void racks(XiaBlueprint bp) {
        for (int x : new int[]{-26,-20}) {
            bp.put(x,1,78,XiaKeys.st("post_base"));
            post(bp,x,78,2,2,false);
            fill(bp,x,3,78,x,3,80,BEAM);
        }
        fill(bp,-25,3,78,-21,3,78,WOOD);
        fill(bp,-26,4,77,-20,4,81,XiaKeys.st("woven_awning"));
        for (int x=-25;x<=-21;x++) putPot(bp,x,1,78,"drying_rack");
        fill(bp,-26,1,81,-24,1,81,WOOD);
        putPot(bp,-26,2,81,"white_pottery_dou");
        putPot(bp,-24,2,81,"pottery_basin");
    }

    private static void firing(XiaBlueprint bp) {
        fill(bp,-20,0,85,-11,0,89,GRAVEL);
        fill(bp,-20,0,93,-12,0,97,GRAVEL);
        // 窑背短土墙，窑口朝南。门内横路及两排窑顶不架棚。
        for (int z : new int[]{86,93}) for (int x : new int[]{-18,-13}) {
            int stage=(z==93?2:0)+(x==-13?1:0);
            if (z==86) {
                int wall=z-1;
                fill(bp,x-1,1,wall,x+1,2,wall,RAMMED);
                bp.put(x,3,wall,CAP);
                for (int d : new int[]{-1,1}) {
                    bp.put(x+d,1,wall,XiaKeys.CLAY);
                    bp.put(x+d,2,wall,CAP);
                }
            }
            bp.put(x,1,z,XiaKeys.modProps("pit_kiln","facing=south","stage="+(stage%3)));
            putPot(bp,x+1,1,z,"kiln_ash_pile");
            putPot(bp,x,1,z+1,"charcoal_ring");
            putPot(bp,x-1,1,z,stage==3?"ash_litter":"pottery_litter");
        }
        fill(bp,-20,1,85,-20,2,88,RAMMED);
        fill(bp,-20,1,94,-20,2,97,RAMMED);
        for (int z : new int[]{85,88,94,97}) {
            bp.put(-20,1,z,XiaKeys.CLAY);
            bp.put(-20,2,z,CAP);
        }
        for (int z : new int[]{78,79,80}) fill(bp,-18,1,z,-13,1,z,XiaKeys.log("oak_log","x"));
        fill(bp,-17,2,79,-14,2,79,XiaKeys.log("oak_log","x"));
        putPot(bp,-12,1,80,"storage_pot");
        putPot(bp,-11,1,80,"pottery_basin");
        putPot(bp,-10,1,89,"pottery_litter");
        putPot(bp,-11,1,96,"pottery_wheel");
        fill(bp,-20,1,99,-17,1,99,RAMMED);
        putPot(bp,-20,2,99,"storage_pot");
        putPot(bp,-19,2,99,"pottery_dou");
        putPot(bp,-17,2,99,"pottery_basin");
        putPot(bp,-11,1,98,"pottery_li");
        putPot(bp,-10,1,98,"pottery_dou");
    }

    private static void store(XiaBlueprint bp) {
        XiaOuterKit.roofPlankGable(bp,"craft_pottery_storage_shed",-20,-12,101,107,5,true,WOOD,null);
        fill(bp,-20,7,104,-12,7,104,XiaKeys.mcProps("dark_oak_slab","type=bottom","waterlogged=false"));
        frame(bp,new int[]{-19,-13},102,106,4);
        fill(bp,-18,1,106,-14,2,106,SIDE);
        fill(bp,-18,1,103,-16,1,103,PLANK);
        putPot(bp,-18,2,103,"storage_pot");
        putPot(bp,-16,2,103,"pottery_basin");
        putPot(bp,-16,1,105,"grass_basket");
        putPot(bp,-18,1,105,"grass_basket");
    }
}
