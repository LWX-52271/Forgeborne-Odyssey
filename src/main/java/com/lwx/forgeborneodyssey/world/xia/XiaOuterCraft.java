package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/**
 * 东南手工业作坊区（x -56..58, z 72..155）。四个围院按工序布局，每一坊都是“原料—加工—成品—废料”完整的生产现场：
 * 陶器院（练泥/快轮/晾坯/升焰窑）、铸铜院（熔炉/鼓风/浇铸/石范/磨光）、石骨器院（石料/碾磨/骨角/木作）、
 * 纺织制革院（麻纺织布/漂染晾晒/硝制皮革）。院内物件均为实物方块，不加浮空占位物。
 */
public final class XiaOuterCraft {
    private XiaOuterCraft() {}

    private static final String RAMMED = XiaOuterKit.RAMMED;
    private static final String PALE = XiaOuterKit.PALE;
    private static final String FORM = XiaKeys.st("formwork_earth_wall");
    private static final String ROAD = XiaKeys.st("road_soil");
    private static final String WATTLE = XiaKeys.st("wattle_daub_wall");

    public static void build(XiaBlueprint bp) {
        // 主街、横街与四条入坊支巷
        for (int z = 72; z <= 154; z++) {
            for (int x = -2; x <= 2; x++) bp.put(x, 0, z, (Math.abs(x) == 2) ? RAMMED : ROAD);
        }
        XiaBuildUtil.fill(bp, -55, 0, 112, 57, 0, 114, ROAD);
        XiaBuildUtil.fill(bp, -55, 0, 111, 57, 0, 111, RAMMED);
        XiaBuildUtil.fill(bp, -55, 0, 115, 57, 0, 115, RAMMED);
        for (int z = 90; z <= 94; z++) bp.put(-1, 0, z, ROAD);
        for (int x = -8; x <= -3; x++) bp.put(x, 0, 91 + (x & 1), ROAD);
        for (int x = 3; x <= 8; x++) bp.put(x, 0, 91 + (x & 1), ROAD);
        for (int x = -8; x <= -3; x++) bp.put(x, 0, 133 + (x & 1), ROAD);
        for (int x = 3; x <= 8; x++) bp.put(x, 0, 133 + (x & 1), ROAD);
        buildPottery(bp);
        buildBronze(bp);
        buildStoneAndBone(bp);
        buildTextileAndLeather(bp);
    }

    private static void yard(XiaBlueprint bp, int x0, int x1, int z0, int z1, String ground, int openSide, int ga, int gb) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                if (!edge) {
                    bp.put(x, 0, z, ground);
                    continue;
                }
                boolean gap;
                if (openSide == 1) gap = x == x1 && z >= ga && z <= gb;
                else if (openSide == 3) gap = x == x0 && z >= ga && z <= gb;
                else if (openSide == 0) gap = z == z0 && x >= ga && x <= gb;
                else gap = z == z1 && x >= ga && x <= gb;
                if (gap) {
                    bp.put(x, 0, z, ROAD);
                    bp.air(x, 1, z);
                    bp.air(x, 2, z);
                } else {
                    bp.put(x, 1, z, FORM);
                    bp.put(x, 2, z, RAMMED);
                    bp.put(x, 0, z, RAMMED);
                }
            }
        }
    }

    // ================================================================== pottery

    private static void buildPottery(XiaBlueprint bp) {
        PotteryCourt.build(bp);
    }

    // ================================================================== bronze

    private static void buildBronze(XiaBlueprint bp) {
        yard(bp, 8, 55, 76, 108, RAMMED, 3, 88, 96);
        BronzeCourt.build(bp);
        // 3. 铜料与绿松石：西墙根一排陶罐与成堆原料
        for (int z = 76 + 2; z <= 106; z += 5) {
            if (z >= 87 && z <= 97) continue;
            XiaArchKit.putPot(bp, 10, 1, z, "storage_pot");
            if (z + 1 <= 106) XiaArchKit.putPot(bp, 10, 1, z + 1, (z % 2 == 0) ? "pottery_basin" : "grass_basket");
        }
        bp.put(31, 1, 78, XiaKeys.st("turquoise_raw_pile"));
        bp.put(32, 1, 78, XiaKeys.st("turquoise_raw_pile"));
        bp.put(33, 1, 78, XiaKeys.st("turquoise_blank_pile"));
        bp.put(31, 1, 79, XiaKeys.st("turquoise_blank_pile"));
        bp.put(34, 1, 78, XiaKeys.st("turquoise_raw_pile"));
        // 烟熏地面与炭屑
        XiaArchKit.putPot(bp, 20, 1, 80, "ash_litter");
        XiaArchKit.putPot(bp, 25, 1, 80, "ash_litter");
        XiaArchKit.putPot(bp, 39, 1, 86, "charcoal_ring");
        XiaArchKit.putPot(bp, 47, 1, 88, "charcoal_ring");
    }

    // ================================================================== stone & bone

    private static void buildStoneAndBone(XiaBlueprint bp) {
        yard(bp, -54, -8, 119, 152, RAMMED, 1, 131, 139);
        StoneCourt.build(bp);
        XiaArchKit.putPot(bp, -45, 1, 133, "stone_mortar");
        XiaArchKit.putPot(bp, -42, 1, 133, "quern");
        XiaArchKit.putPot(bp, -39, 1, 133, "grindstone");
        XiaArchKit.putPot(bp, -44, 1, 135, "grass_basket");
        XiaArchKit.putPot(bp, -40, 1, 135, "grass_basket");
        XiaArchKit.putPot(bp, -36, 1, 125, "stone_mortar");
        XiaArchKit.putPot(bp, -36, 1, 131, "storage_pot");
        XiaArchKit.putPot(bp, -36, 1, 132, "pottery_basin");
        XiaArchKit.putPot(bp, -48, 1, 135, "pottery_litter");
        XiaArchKit.putPot(bp, -25, 1, 127, "carpentry_stump");
        XiaArchKit.putPot(bp, -22, 1, 127, "carpentry_stump");
        XiaArchKit.putPot(bp, -18, 1, 127, "carpentry_stump");
        XiaArchKit.putPot(bp, -24, 1, 130, "wood_trough");
        XiaArchKit.putPot(bp, -21, 1, 130, "wood_trough");
        XiaArchKit.putPot(bp, -16, 1, 130, "grindstone");
        XiaArchKit.putPot(bp, -23, 1, 134, "stone_mortar");
        XiaArchKit.putPot(bp, -20, 1, 134, "quern");
        XiaArchKit.putPot(bp, -14, 1, 127, "storage_pot");
        XiaArchKit.putPot(bp, -14, 1, 128, "grass_basket");
        XiaArchKit.putPot(bp, -14, 1, 136, "pottery_basin");
        XiaArchKit.putPot(bp, -27, 1, 136, "drying_rack");
        XiaArchKit.putPot(bp, -15, 1, 135, "drying_rack");
        XiaArchKit.putPot(bp, -46, 1, 150, "storage_pot");
        XiaArchKit.putPot(bp, -44, 1, 150, "storage_pot");
        XiaArchKit.putPot(bp, -40, 1, 150, "drying_rack");
        XiaArchKit.putPot(bp, -36, 1, 150, "drying_rack");
        XiaArchKit.putPot(bp, -30, 1, 150, "pottery_litter");
        XiaArchKit.putPot(bp, -28, 1, 150, "ash_litter");
        XiaArchKit.putPot(bp, -40, 1, 149, "stone_mortar");
        XiaArchKit.putPot(bp, -36, 1, 149, "grass_basket");
        // 入口陶罐、骨料篮
        XiaArchKit.putPot(bp, -10, 1, 130, "storage_pot");
        XiaArchKit.putPot(bp, -10, 1, 140, "grass_basket");
        XiaArchKit.putPot(bp, -10, 1, 141, "pottery_basin");
        StoneCourt.roofs(bp);
    }

    // ================================================================== textile & leather

    private static void buildTextileAndLeather(XiaBlueprint bp) {
        yard(bp, 8, 55, 119, 152, RAMMED, 3, 131, 139);
        TextileCourt.build(bp);
    }
}
