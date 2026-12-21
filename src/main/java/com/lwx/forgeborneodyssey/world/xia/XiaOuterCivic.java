package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/**
 * 第二轮外城重构：贵族宅邸、官署、西市与东园。沿用旧都邑宏观方位，但逐院重做平面与营造细节：
 * 东侧四所贵族宅邸（59x40）各不相同；西侧三所官署（89x40）分别为官仓院、文书/宾客院、工正礼器院；
 * 西市分设茅棚、木棚与席棚；东园水榭、板桥、花木与池岸重做。
 */
public final class XiaOuterCivic {
    private XiaOuterCivic() {}

    private static final String RAMMED = XiaOuterKit.RAMMED;
    private static final String MUD = XiaOuterKit.MUD;
    private static final String PALE = XiaOuterKit.PALE;
    private static final String WATTLE = XiaKeys.st("wattle_daub_wall");
    private static final String FORMWORK = XiaKeys.st("formwork_earth_wall");
    private static final String ROAD = XiaKeys.st("road_soil");
    private static final String SHORT_GRASS = XiaKeys.SHORT_GRASS;

    public static void build(XiaBlueprint bp) {
        buildNobleDistrict(bp);
        buildOfficialDistrict(bp);
        buildMarket(bp);
        buildPark(bp);
    }

    // ================================================================== noble compounds

    public static void buildNobleDistrict(XiaBlueprint bp) {
        int[] zs = {-176, -131, -86, -41};
        for (int i = 0; i < zs.length; i++) {
            nobleCompound(bp, i, 82, 140, zs[i], zs[i] + 39);
        }
    }

    private static void nobleCompound(XiaBlueprint bp, int index, int x0, int x1, int z0, int z1) {
        String[] infills = {"pale_daub_wall", "mud_wall", "wattle_daub_wall", "pale_daub_wall"};
        int cx = (x0+x1)/2;
        NobleHouse.boundary(bp, x0, x1, z0, z1, infills[index]);
        XiaOuterKit.courtyardFloor(bp, x0 + 1, x1 - 1, z0 + 1, z1 - 1, RAMMED);
        // 中轴甬道：只铺三格宽，两侧保留夯土庭院，形成清晰的院/路对比
        for (int z = z0 + 1; z <= z1; z++) {
            for (int x = cx - 1; x <= cx + 1; x++) bp.put(x, 0, z, ROAD);
        }
        switch (index) {
            case 0 -> nobleForeHallRearRooms(bp, x0, x1, z0, z1, cx);
            case 1 -> nobleQuadrangle(bp, x0, x1, z0, z1, cx);
            case 2 -> nobleOfficialHall(bp, x0, x1, z0, z1, cx);
            default -> nobleGardenEstate(bp, x0, x1, z0, z1, cx);
        }
        NobleHouse.gate(bp, cx, z1);
    }

    /** 型一：单堂 + 两侧小室，保留早期贵族“前堂后室”的简朴格局。 */
    private static void nobleForeHallRearRooms(XiaBlueprint bp, int x0, int x1, int z0, int z1, int cx) {
        NobleHouse.hall(bp, 0, cx, z0+6, z0+18, 17, "pale_daub_wall");
        // 两厢小室：分列前院东西，木板瓦顶（oak / dark_oak）
        int wz0 = z0 + 25, wz1 = z0 + 33;
        int wx0 = x0 + 4, wx1 = x0 + 16;
        XiaOuterKit.roomWalls(bp, wx0, wx1, wz0, wz1, 4, 4, "pale_daub_wall", 1, true);
        dressRoom(bp, wx0, wx1, wz0, wz1, 1, 302);
        NobleHouse.wing(bp, wx0, wx1, wz0, wz1);
        XiaOuterKit.roofPlankGable(bp, "noble_0_west_chamber", wx0 - 1, wx1 + 1, wz0 - 1, wz1 + 1, 5, true, "oak_planks", MUD);

        int ex0 = x1 - 16, ex1 = x1 - 4;
        XiaOuterKit.roomWalls(bp, ex0, ex1, wz0, wz1, 4, 4, "wattle_daub_wall", 1, true);
        dressRoom(bp, ex0, ex1, wz0, wz1, 1, 303);
        NobleHouse.wing(bp, ex0, ex1, wz0, wz1);
        XiaOuterKit.roofPlankGable(bp, "noble_0_east_chamber", ex0 - 1, ex1 + 1, wz0 - 1, wz1 + 1, 5, true, "spruce_planks", MUD);

        XiaArchKit.fill(bp, 92, 0, wz1+1, 130, 0, wz1+1, ROAD);
        // 小室与围墙之间的小菜畦：用草径连接门与甬道
        for (int z = wz0 + 1; z <= wz1; z++) {
            bp.put(wx1 + 1, 0, z, ROAD);
            bp.put(ex0 - 1, 0, z, ROAD);
        }
        XiaOuterKit.cropBed(bp, x0 + 4, x0 + 14, z0 + 36, z0 + 38, "millet_crop", 5);
        XiaOuterKit.cropBed(bp, x1 - 14, x1 - 4, z0 + 36, z0 + 38, "soybean_crop", 4);
    }

    /** 型二：四合院式——正堂 + 东西厢房，木板瓦屋面脊向与中轴垂直。 */
    private static void nobleQuadrangle(XiaBlueprint bp, int x0, int x1, int z0, int z1, int cx) {
        NobleHouse.hall(bp, 1, cx, z0+5, z0+17, 18, "mud_wall");
        // 西厢：青瓦感木板顶（spruce），进深长、面阔窄，脊南北向
        int wz0 = z0 + 21, wz1 = z0 + 35;
        int wx0 = x0 + 5, wx1 = x0 + 11;
        XiaOuterKit.roomWalls(bp, wx0, wx1, wz0, wz1, 4, 3, WATTLE, 1, true);
        dressRoom(bp, wx0, wx1, wz0, wz1, 1, 312);
        NobleHouse.wing(bp, wx0, wx1, wz0, wz1);
        XiaOuterKit.roofPlankGable(bp, "noble_1_west_wing", wx0 - 1, wx1 + 1, wz0 - 1, wz1 + 1, 5, false, "spruce_planks", MUD);

        // 东厢：同类面阔但换材，脊南北向
        int ex0 = x1 - 11, ex1 = x1 - 5;
        XiaOuterKit.roomWalls(bp, ex0, ex1, wz0, wz1, 4, 3, "pale_daub_wall", 1, true);
        dressRoom(bp, ex0, ex1, wz0, wz1, 1, 313);
        NobleHouse.wing(bp, ex0, ex1, wz0, wz1);
        XiaOuterKit.roofPlankGable(bp, "noble_1_east_wing", ex0 - 1, ex1 + 1, wz0 - 1, wz1 + 1, 5, false, "birch_planks", MUD);

        XiaArchKit.fill(bp, 90, 0, wz1+1, 132, 0, wz1+1, ROAD);
        // 厢房前石板/土路：连接中轴
        for (int x = wx1 + 1; x < cx - 1; x++) bp.put(x, 0, z0 + 30, ROAD);
        for (int x = cx + 2; x < ex0; x++) bp.put(x, 0, z0 + 30, ROAD);
        // 院心小花坛（保留草地并加密植）
        plantedBed(bp, cx - 8, cx - 3, z0 + 24, z0 + 26);
        plantedBed(bp, cx + 3, cx + 8, z0 + 24, z0 + 26);
    }

    /** 型三：官署式大面阔正堂 + 前檐柱廊。 */
    private static void nobleOfficialHall(XiaBlueprint bp, int x0, int x1, int z0, int z1, int cx) {
        NobleHouse.hall(bp, 2, cx, z0+5, z0+18, 23, "mud_wall");
        // 庭院东西两侧各一处敞轩，供门客/属吏候见
        NobleHouse.pavilion(bp, "noble_2_west_pavilion", 91, z0+30);
        NobleHouse.pavilion(bp, "noble_2_east_pavilion", 131, z0+30);
    }

    /** 型四：大宅 + 西苑亭 + 东池园，池、亭、树、花俱全。 */
    private static void nobleGardenEstate(XiaBlueprint bp, int x0, int x1, int z0, int z1, int cx) {
        NobleHouse.hall(bp, 3, cx, z0+5, z0+17, 17, "pale_daub_wall");
        // 西苑：一座敞轩
        NobleHouse.pavilion(bp, "noble_3_west_pavilion", 91, z0+29);
        // 东苑：铺草地，中部挖小池，四周栽树
        int gx0 = x1 - 19, gx1 = x1 - 3, gz0 = z0 + 21, gz1 = z0 + 37;
        XiaOuterKit.surfaceFill(bp, gx0, gx1, gz0, gz1, XiaKeys.GRASS);
        XiaOuterKit.pond(bp, x1 - 10, z0 + 29, 5, 4);
        XiaOuterKit.flowerPatch(bp, gx0, gx1, gz0, gz1, 333);
        int[][] trees = {{gx0 + 1, gz0 + 1}, {gx1 - 1, gz0 + 1}, {gx0 + 1, gz1 - 1}, {gx1 - 1, gz1 - 1}};
        int ti = 0;
        for (int[] t : trees) XiaArchKit.tree(bp, t[0], t[1], 334 + ti++);
        // 西岸亲水木台，不动池水。横径衔接西轩与中轴。
        XiaArchKit.fill(bp, 96, 0, z0+29, 121, 0, z0+29, ROAD);
        XiaArchKit.fill(bp, 122, 0, z0+27, 124, 0, z0+31, XiaArchKit.PLANK);
        XiaArchKit.fill(bp, 121, 1, z0+29, 124, 1, z0+29, XiaKeys.AIR);
        for (int dz : new int[]{27, 31}) {
            XiaArchKit.fill(bp, 122, 1, z0+dz, 124, 1, z0+dz, XiaKeys.st("hall_beam"));
            bp.put(124, 2, z0+dz, XiaKeys.modProps("grease_torch", "lit=true", "facing=up"));
        }
        for (int dz : new int[]{28, 30}) XiaArchKit.fill(bp, 122, 1, z0+dz, 124, 1, z0+dz, XiaKeys.AIR);
        XiaArchKit.putPot(bp, x0 + 7, 1, z0 + 33, "storage_pot");
        XiaArchKit.putPot(bp, x0 + 11, 1, z0 + 25, "pottery_basin");
    }

    // ================================================================== official compounds

    private static void buildOfficialDistrict(XiaBlueprint bp) {
        int[] zs = {-176, -131, -86};
        for (int i = 0; i < zs.length; i++) {
            officialCompound(bp, i, -234, -146, zs[i], zs[i] + 39);
        }
    }

    private static void officialCompound(XiaBlueprint bp, int index, int x0, int x1, int z0, int z1) {
        String[] infills = {"mud_wall", "pale_daub_wall", "wattle_daub_wall"};
        int cx = (x0+x1)/2;
        OfficialCourt.enclosure(bp, x0, x1, z0, z1, infills[index]);
        XiaOuterKit.courtyardFloor(bp, x0 + 1, x1 - 1, z0 + 1, z1 - 1, RAMMED);
        for (int z = z0 + 1; z <= z1; z++) {
            for (int x = cx - 2; x <= cx + 2; x++) bp.put(x, 0, z, ROAD);
        }
        switch (index) {
            case 0 -> officialGranaryOffices(bp, x0, x1, z0, z1, cx);
            case 1 -> officialChancellery(bp, x0, x1, z0, z1, cx);
            default -> officialWorksAndRites(bp, x0, x1, z0, z1, cx);
        }
    }

    /** 官署一：正堂办公 + 前院两座干栏式官仓。 */
    private static void officialGranaryOffices(XiaBlueprint bp, int x0, int x1, int z0, int z1, int cx) {
        OfficialCourt.hall(bp, 0, cx, z0+5, z0+18, 26, "mud_wall");
        // 两座干栏仓：底柱架空、木板台面、仓身木骨泥墙、四坡草顶
        int gcx1 = cx - 26, gcx2 = cx + 26, gcz = z0 + 29;
        XiaArchKit.fill(bp, gcx1-1, 0, gcz+8, gcx2+1, 0, gcz+8, ROAD);
        OfficialCourt.granary(bp, gcx1, gcz, true);
        OfficialCourt.granary(bp, gcx2, gcz, false);
        // 仓前量具、谷篮、席与晾晒架
        XiaArchKit.putPot(bp, gcx1 - 7, 1, gcz + 2, "storage_pot");
        XiaArchKit.putPot(bp, gcx1 - 7, 1, gcz, "grass_basket");
        XiaArchKit.putPot(bp, gcx1 + 7, 1, gcz + 3, "storage_pot");
        XiaArchKit.putPot(bp, gcx2 - 7, 1, gcz + 3, "storage_pot");
        XiaArchKit.putPot(bp, gcx2 + 7, 1, gcz + 2, "grass_basket");
        XiaArchKit.putPot(bp, gcx2 + 7, 1, gcz, "drying_rack");
        XiaArchKit.putPot(bp, cx - 8, 1, z0 + 23, "drying_rack");
        XiaArchKit.putPot(bp, cx + 8, 1, z0 + 23, "drying_rack");
        OfficialCourt.mat(bp, gcx1 - 6, 1, gcz + 4);
        OfficialCourt.mat(bp, gcx2 + 6, 1, gcz + 4);
        XiaOuterKit.cropBed(bp, gcx1 + 5, gcx1 + 8, gcz + 5, gcz + 7, "soybean_crop", 5);
    }

    /** 官署二：中堂决策，东西文书厢房；院心以铺地、花坛与陶器分景。 */
    private static void officialChancellery(XiaBlueprint bp, int x0, int x1, int z0, int z1, int cx) {
        OfficialCourt.hall(bp, 1, cx, z0+5, z0+17, 21, "pale_daub_wall");
        int wz0 = z0 + 24, wz1 = z0 + 33;
        int wx0 = x0 + 8, wx1 = x0 + 30;
        int ex0 = x1 - 30, ex1 = x1 - 8;
        OfficialCourt.office(bp, wx0, wx1, wz0, wz1, true);
        OfficialCourt.office(bp, ex0, ex1, wz0, wz1, false);
        // 保留两厢侧路，南端绕至草门，避开花坛。
        for (int x : new int[]{wx1+1,ex0-1}) XiaArchKit.fill(bp, x, 0, z0+28, x, 0, wz1+1, ROAD);
        XiaArchKit.fill(bp, wx1+1, 0, z0+28, ex0-1, 0, z0+28, ROAD);
        XiaArchKit.fill(bp, (wx0+wx1)/2, 0, wz1+1, (ex0+ex1)/2, 0, wz1+2, ROAD);
        plantedBed(bp, cx - 8, cx - 3, z0 + 36, z0 + 38);
        plantedBed(bp, cx + 3, cx + 8, z0 + 36, z0 + 38);
        XiaArchKit.putPot(bp, cx - 5, 1, z0 + 22, "storage_pot");
        XiaArchKit.putPot(bp, cx + 5, 1, z0 + 22, "lacquer_tray");
    }

    /** 官署三：工正/礼官院，前院一座敞开大料棚 + 水井 + 器物陈放。 */
    private static void officialWorksAndRites(XiaBlueprint bp, int x0, int x1, int z0, int z1, int cx) {
        OfficialCourt.hall(bp, 2, cx, z0+5, z0+16, 22, WATTLE);
        // 西侧大料棚：列柱敞棚，木板瓦两坡
        int sx0 = x0 + 8, sx1 = x0 + 31, sz0 = z0 + 23, sz1 = z0 + 35;
        OfficialCourt.shed(bp, sx0, sx1, sz0, sz1);
        XiaArchKit.fill(bp, sx1+1, 0, sz0+7, x1-21, 0, sz0+8, ROAD);
        XiaArchKit.putPot(bp, sx0 + 4, 1, sz0 + 5, "carpentry_stump");
        XiaArchKit.putPot(bp, sx0 + 9, 1, sz0 + 5, "wood_trough");
        XiaArchKit.putPot(bp, sx0 + 14, 1, sz0 + 5, "quern");
        XiaArchKit.putPot(bp, sx0 + 4, 1, sz1 - 2, "storage_pot");
        XiaArchKit.putPot(bp, sx0 + 8, 1, sz1 - 2, "storage_pot");
        XiaArchKit.putPot(bp, sx0 + 12, 1, sz1 - 2, "pottery_basin");
        XiaArchKit.putPot(bp, sx0 + 16, 1, sz1 - 2, "bronze_jue");
        OfficialCourt.mat(bp, sx0 + 18, 1, sz0 + 5);
        // 东侧：水井、石磨、礼器架
        OfficialCourt.wellAndRack(bp, x1 - 18, z0 + 28);
        XiaArchKit.putPot(bp, x1 - 24, 1, z0 + 24, "stone_mortar");
        XiaArchKit.putPot(bp, x1 - 24, 1, z0 + 26, "drying_rack");
        XiaArchKit.putPot(bp, x1 - 12, 1, z0 + 24, "storage_pot");
        XiaArchKit.putPot(bp, x1 - 12, 1, z0 + 34, "pottery_basin");
        // 东侧小花圃与陶罐
        plantedBed(bp, x1 - 25, x1 - 21, z0 + 34, z0 + 37);
        XiaArchKit.putPot(bp, x1 - 21, 1, z0 + 20, "storage_pot");
    }

    // ================================================================== west market

    private static void buildMarket(XiaBlueprint bp) {
        XiaOuterKit.surfaceFill(bp, -232, -148, -32, 44, RAMMED);
        for (int z = -2; z <= 2; z++) XiaBuildUtil.fill(bp, -232, 0, z, -148, 0, z, ROAD);
        for (int x = -192; x <= -188; x++) XiaBuildUtil.fill(bp, x, 0, -32, x, 0, 44, ROAD);
        // 周边环道（土路）
        for (int x = -232; x <= -148; x++) {
            bp.put(x, 0, -32, ROAD);
            bp.put(x, 0, 44, ROAD);
        }
        for (int z = -32; z <= 44; z++) {
            bp.put(-232, 0, z, ROAD);
            bp.put(-148, 0, z, ROAD);
        }
        WestMarket.build(bp);
    }

    // ================================================================== east noble park

    private static void buildPark(XiaBlueprint bp) {
        // 南北主径与通向西岸的横径
        for (int z = 0; z <= 58; z++) {
            for (int x = 124; x <= 130; x++) {
                bp.put(x, 0, z, (x == 124 || x == 130) ? RAMMED : ROAD);
            }
        }
        for (int z = 35; z <= 37; z++) {
            for (int x = 112; x <= 124; x++) bp.put(x, 0, z, ROAD);
        }
        EastGarden.build(bp);
        // 草地/花木：先花后树，树会覆盖花
        XiaOuterKit.flowerPatch(bp, 82, 123, 0, 58, 371);
        XiaOuterKit.flowerPatch(bp, 131, 136, 0, 58, 372);
        int[][] trees = {{86, 7}, {136, 7}, {98, 10}, {114, 8}, {136, 20}, {86, 20}, {86, 55},
                {118, 55}, {136, 55}, {120, 50}, {120, 22}, {95, 55}, {106, 5}, {133, 12},
                {83, 30}, {134, 46}, {108, 52}, {92, 22}};
        int i = 0;
        for (int[] t : trees) XiaArchKit.tree(bp, t[0], t[1], 380 + i++);
    }

    // ================================================================== shared helpers

    private static void dressRoom(XiaBlueprint bp, int x0, int x1, int z0, int z1, int floorY, int salt) {
        int cx = (x0 + x1) / 2;
        for (int z = z0 + 2; z <= z1 - 2; z += 2) {
            if (x1 - x0 >= 8) {
                XiaArchKit.putMat(bp, x0 + 2, floorY, z);
                XiaArchKit.putMat(bp, x1 - 2, floorY, z);
            } else {
                XiaArchKit.putMat(bp, cx, floorY, z);
            }
        }
        XiaArchKit.putPot(bp, x0 + 1, floorY, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x1 - 1, floorY, z0 + 1, switch (Math.floorMod(salt, 3)) {
            case 0 -> "pottery_li";
            case 1 -> "pottery_dou";
            default -> "white_pottery_dou";
        });
        XiaArchKit.putPot(bp, cx, floorY, z0 + 1, switch (Math.floorMod(salt, 3)) {
            case 0 -> "drying_rack";
            case 1 -> "loom_placeholder";
            default -> "pottery_wheel";
        });
        if (z1 - z0 >= 8) {
            XiaArchKit.putPot(bp, cx, floorY, z0 + 2, ((salt & 1) == 0) ? "charcoal_ring" : "ash_litter");
            XiaArchKit.putPot(bp, x1 - 1, floorY, z1 - 1, "pottery_basin");
        }
    }

    /** 方整抬升的种植床：草面 + 矮夯土围边 + 适量野花。 */
    private static void plantedBed(XiaBlueprint bp, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                bp.put(x, 0, z, XiaKeys.GRASS);
                if (edge) {
                    bp.put(x, 1, z, XiaKeys.slab("rammed_earth_slab", "bottom"));
                } else {
                    double r = XiaCapitalLayout.rnd(x, z, 88);
                    if (r > 0.78) bp.put(x, 1, z, SHORT_GRASS);
                    else if (r > 0.70) bp.put(x, 1, z, XiaKeys.DANDELION);
                    else if (r > 0.64) bp.put(x, 1, z, XiaKeys.CORNFLOWER);
                }
            }
        }
    }
}
