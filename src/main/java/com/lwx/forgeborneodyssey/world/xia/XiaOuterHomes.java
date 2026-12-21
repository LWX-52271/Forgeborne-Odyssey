package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/**
 * 南部里居与农作区。居住单元不再复制粘贴：十组形态、结构、院落用途各不相同的住房——
 * 半地穴式茅屋、带前廊长屋、前店后坊匠户、双开间院墙宅、畜栏农家、临水人家、氏族长屋、
 * 干栏仓楼、带晒场农舍、共井联排两户。外围配社区池桥、水井、果园菜圃、打谷场、渠网水田。
 */
public final class XiaOuterHomes {
    private XiaOuterHomes() {}

    private static final String RAMMED = XiaOuterKit.RAMMED;
    private static final String PALE = XiaOuterKit.PALE;
    private static final String MUD = XiaOuterKit.MUD;
    private static final String WATTLE = XiaKeys.st("wattle_daub_wall");
    private static final String FORMWORK = XiaKeys.st("formwork_earth_wall");
    private static final String ROAD = XiaKeys.st("road_soil");
    private static final String GRASS = XiaKeys.GRASS;
    private static final String FARMLAND = XiaKeys.mc("farmland[moisture=7]");
    private static final String RIDGE = XiaKeys.modProps("field_ridge", "shape=straight", "facing=east");

    public static void build(XiaBlueprint bp, int layoutSalt) {
        buildResidentialLanes(bp);
        buildPondGarden(bp);
        buildWellSquares(bp);
        // H1 半地穴茅屋
        pitHouse(bp, "home_01_pithouse", -228, -218, 70, 79);
        clutterEast(bp, -211, 73, 101);
        // H2 带前廊木骨泥墙长屋
        verandaLongHouse(bp, "home_02_veranda_longhouse", -207, -187, 70, 77, 4, 5, "pale_daub_wall", 102);
        // H3 陶工/织工前店后坊
        artisanShopHouse(bp, "home_03_artisan_shop", -182, -168, 70, 77);
        // H4 双开间院墙宅
        courtyardBinomialHouse(bp, 103);
        // H5 畜栏农家院
        livestockFarmhouse(bp, 104);
        // H6 临水人家
        watersideHouse(bp, 105);
        // H7 氏族长屋
        clanLonghouse(bp, 106);
        // H8 干栏仓楼
        stiltGranaryHouse(bp, 107);
        // H9 带晒场农舍
        threshingFarmhouse(bp, 108);
        // H10 共井联排两户
        sharedWellTerrace(bp, 109);
        // 里社果园、菜圃、公共晒场（不与住房重叠）
        communityGardens(bp);
        buildFarmland(bp, layoutSalt);
    }

    // ================================================================== lanes and floors

    private static void buildResidentialLanes(XiaBlueprint bp) {
        int[] bands = {82, 114, 146};
        for (int z : bands) {
            for (int zz = z; zz <= z + 2; zz++) {
                for (int x = -234; x <= -10; x++) {
                    bp.put(x, 0, zz, ROAD);
                }
            }
        }
        // 几条南北向入户小径
        for (int z = 68; z <= 148; z++) {
            bp.put(-184 + 0, 0, z, ROAD); // H2/H5 西侧连接带
            bp.put(-176, 0, z, ROAD);
            bp.put(-163, 0, z, ROAD);
        }
        for (int z = 68; z <= 184; z++) {
            bp.put(-141, 0, z, ROAD);
            bp.put(-140, 0, z, ROAD);
        }
    }

    private static void pondGarden(XiaBlueprint bp) {
        // 社区池沼 + 东西木桥（水面 y0，桥面 y1），四周自然草地、花木与苇草
        XiaOuterKit.pond(bp, -105, 131, 10, 6);
        XiaOuterKit.bridgeEW(bp, -116, -93, 130, 132);
        int[][] trees = {{-130, 122}, {-132, 140}, {-121, 142}, {-100, 120}, {-127, 118},
                {-84, 145}, {-76, 139}, {-130, 128}, {-122, 120}};
        int ti = 0;
        for (int[] t : trees) {
            bp.put(t[0], 0, t[1], GRASS);
            XiaArchKit.tree(bp, t[0], t[1], 610 + ti++);
        }
        for (int x = -132; x <= -76; x++) {
            for (int z = 117; z <= 145; z++) {
                if (!GRASS.equals(bp.getKey(x, 0, z)) || bp.getKey(x, 1, z) != null) continue;
                if (XiaCapitalLayout.randInt(x, z, 611, 23) == 0) bp.put(x, 1, z, XiaKeys.SHORT_GRASS);
                else if (XiaCapitalLayout.randInt(x, z, 612, 67) == 0) bp.put(x, 1, z, XiaKeys.FERN);
                else if (XiaCapitalLayout.randInt(x, z, 613, 173) == 0) bp.put(x, 1, z, XiaKeys.DANDELION);
            }
        }
    }

    private static void buildPondGarden(XiaBlueprint bp) {
        pondGarden(bp);
    }

    private static void buildWellSquares(XiaBlueprint bp) {
        wellSquare(bp, -88, 103, 110);
        wellSquare(bp, -106, 168, 111);
        wellSquare(bp, -204, 112, 112); // H4/H5 巷口公共井
    }

    private static void wellSquare(XiaBlueprint bp, int cx, int cz, int salt) {
        // 井周小广场：夯土坪 + 井台 + 木桶/陶盆/草席
        for (int x = cx - 4; x <= cx + 4; x++) {
            for (int z = cz - 3; z <= cz + 3; z++) {
                if (x >= cx - 1 && x <= cx + 1 && z >= cz - 1 && z <= cz + 1) continue;
                bp.put(x, 0, z, ROAD);
            }
        }
        // The H4 wall turns at (-204,112). Keep the existing shared mat east of the well.
        if (cx == -204 && cz == 112) {
            XiaOuterKit.well(bp, -201, 112);
            XiaArchKit.putPot(bp, -199, 1, 112, "pottery_basin");
            XiaArchKit.putPot(bp, -199, 1, 113, "wood_trough");
            XiaArchKit.putMat(bp, -201, 1, 114);
            XiaArchKit.putPot(bp, -199, 1, 111, "storage_pot");
            return;
        }
        XiaOuterKit.well(bp, cx, cz);
        XiaArchKit.putPot(bp, cx + 2, 1, cz, "pottery_basin");
        XiaArchKit.putPot(bp, cx - 2, 1, cz + 1, "wood_trough");
        XiaArchKit.putMat(bp, cx + 3, 1, cz + 2);
        XiaArchKit.putPot(bp, cx - 3, 1, cz - 2, "storage_pot");
    }

    // ================================================================== H1 pit house

    private static void pitHouse(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1) {
        int cx = (x0 + x1) / 2;
        String wattle = XiaKeys.wattle(true, true, true, true);
        // 下挖：室内地面在 y=-1（夯土），墙脚从 y0 起，地面上留出 1 格深的穴口
        XiaBuildUtil.fill(bp, x0 + 1, -1, z0 + 1, x1 - 1, -1, z1 - 1, RAMMED);
        XiaArchKit.airBox(bp, x0 + 1, 0, z0 + 1, x1 - 1, 12, z1 - 1);
        for (int y = 0; y <= 3; y++) {
            String key = (y == 0) ? FORMWORK : wattle;
            for (int x = x0; x <= x1; x++) {
                bp.put(x, y, z0, key);
                bp.put(x, y, z1, key);
            }
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                bp.put(x0, y, z, key);
                bp.put(x1, y, z, key);
            }
        }
        // 南向 3 格门道（y0..1 两格高），外接一级坡道踏步
        for (int x = cx - 1; x <= cx + 1; x++) {
            bp.air(x, 0, z1);
            bp.air(x, 1, z1);
            bp.put(x, 0, z1 + 1, XiaArchKit.stairs("rammed_earth_stairs", XiaDir.SOUTH, "bottom", "straight"));
        }
        // 东西侧壁木格窗
        bp.put(x0, 1, z0 + 3, XiaKeys.lattice(XiaDir.WEST));
        bp.put(x0, 1, z1 - 3, XiaKeys.lattice(XiaDir.WEST));
        bp.put(x1, 1, z0 + 3, XiaKeys.lattice(XiaDir.EAST));
        bp.put(x1, 1, z1 - 3, XiaKeys.lattice(XiaDir.EAST));
        // 草顶四面坡（卵石/泥墙之上，直接压在墙顶）
        XiaOuterKit.roofGableHip(bp, label + "_roof", x0 - 2, x1 + 2, z0 - 2, z1 + 2, 4, true, MUD, true);
        // 室内：低穴中草席卧铺、火塘（带灰烬）、陶罐与谷篮
        int fy = 0;
        for (int z = z0 + 2; z <= z1 - 3; z += 2) {
            XiaArchKit.putMat(bp, x0 + 2, fy, z);
            XiaArchKit.putMat(bp, x1 - 2, fy, z);
        }
        XiaArchKit.putPot(bp, cx, fy, z0 + 4, "charcoal_ring");
        XiaArchKit.putPot(bp, cx + 1, fy, z0 + 4, "pottery_basin");
        XiaArchKit.putPot(bp, x0 + 2, fy, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x0 + 3, fy, z0 + 1, "pottery_li");
        XiaArchKit.putPot(bp, x1 - 2, fy, z0 + 1, "white_pottery_dou");
        XiaArchKit.putPot(bp, x1 - 3, fy, z0 + 1, "grass_basket");
        XiaArchKit.putPot(bp, x0 + 2, fy, z1 - 2, "drying_rack");
        XiaArchKit.putPot(bp, x1 - 2, fy, z1 - 3, "pottery_dou");
        // 室外东侧小操作区：石磨、陶罐、晾架、草席
        bp.put(x1 + 2, 1, z0 + 2, GRASS);
        XiaArchKit.putPot(bp, x1 + 3, 1, z0 + 2, "quern");
        XiaArchKit.putPot(bp, x1 + 3, 1, z0 + 4, "storage_pot");
        XiaArchKit.putPot(bp, x1 + 3, 1, z0 + 5, "grass_basket");
        XiaArchKit.putPot(bp, x1 + 3, 1, z0 + 7, "drying_rack");
        XiaArchKit.putMat(bp, x1 + 2, 1, z0 + 7);
        // 屋后小菜畦
        XiaOuterKit.cropBed(bp, -228, -213, 68, 68, "millet_crop", 6);
    }

    private static void clutterEast(XiaBlueprint bp, int x, int z, int salt) {
        XiaArchKit.putPot(bp, x, 1, z, "storage_pot");
        XiaArchKit.putPot(bp, x + 1, 1, z, "grass_basket");
        XiaArchKit.putPot(bp, x + 2, 1, z + 2, "drying_rack");
        XiaArchKit.putMat(bp, x + 3, 1, z + 1);
        XiaArchKit.putPot(bp, x + 3, 1, z + 4, "pottery_basin");
    }

    // ================================================================== H2 veranda longhouse

    private static void verandaLongHouse(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1,
                                         int wallH, int bay, String infill, int salt) {
        int cx = (x0 + x1) / 2;
        XiaOuterKit.courtyardFloor(bp, x0, x1, z0, z1, RAMMED);
        XiaOuterKit.courtyardFloor(bp, x0, x1, z1 + 1, z1 + 2, RAMMED);
        XiaOuterKit.roomWalls(bp, x0, x1, z0, z1, wallH, bay, infill, 3, true);
        // 屋面南坡加长两格，柱子落在台明外沿承檐
        XiaOuterKit.roofGableHip(bp, label + "_roof", x0 - 2, x1 + 2, z0 - 2, z1 + 3, 1 + wallH, true, MUD, true);
        for (int x = x0 + 1; x <= x1 - 1; x += 5) {
            if (Math.abs(x - cx) <= 2) continue;
            XiaArchKit.post(bp, x, z1 + 2, 1, wallH, true);
            bp.put(x, wallH, z1 + 2, XiaKeys.darkBeamY());
        }
        // 廊下：草席、陶罐、谷篮与晾架；门两侧对称放罐
        XiaArchKit.putMat(bp, x0 + 2, 1, z1 + 1);
        XiaArchKit.putMat(bp, x1 - 2, 1, z1 + 1);
        XiaArchKit.putPot(bp, x0 + 4, 1, z1 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x1 - 4, 1, z1 + 1, "pottery_basin");
        XiaArchKit.putPot(bp, x0 + 7, 1, z1 + 1, "grass_basket");
        XiaArchKit.putPot(bp, x1 - 7, 1, z1 + 1, "pottery_li");
        // 室内：两侧草席、中央三处火塘/炊煮、后墙陶器、织机与晾架
        for (int x = x0 + 2; x <= x1 - 2; x += 3) {
            if (Math.abs(x - cx) <= 2) continue;
            XiaArchKit.putMat(bp, x, 1, z0 + 2);
            XiaArchKit.putMat(bp, x, 1, z0 + 4);
        }
        XiaArchKit.putPot(bp, x0 + 2, 1, z1 - 2, "drying_rack");
        XiaArchKit.putPot(bp, x1 - 2, 1, z1 - 2, "drying_rack");
        XiaArchKit.putPot(bp, cx - 4, 1, z0 + 4, "charcoal_ring");
        XiaArchKit.putPot(bp, cx - 4, 1, z0 + 5, "pottery_li");
        XiaArchKit.putPot(bp, cx + 4, 1, z0 + 4, "charcoal_ring");
        XiaArchKit.putPot(bp, cx + 4, 1, z0 + 5, "pottery_basin");
        XiaArchKit.putPot(bp, x0 + 3, 1, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x0 + 4, 1, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x0 + 6, 1, z0 + 1, "pottery_dou");
        XiaArchKit.putPot(bp, x1 - 3, 1, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x1 - 5, 1, z0 + 1, "white_pottery_dou");
        XiaArchKit.putPot(bp, x1 - 6, 1, z0 + 1, "pottery_basin");
        XiaArchKit.putPot(bp, cx + 3, 1, z1 - 4, "loom_placeholder");
        XiaArchKit.putPot(bp, cx + 6, 1, z1 - 4, "grass_basket");
        // 屋前东侧小院：晾架、草席、盆罐
        XiaArchKit.putPot(bp, x1 + 3, 1, z0 + 1, "drying_rack");
        XiaArchKit.putPot(bp, x1 + 3, 1, z0 + 3, "storage_pot");
        XiaArchKit.putMat(bp, x1 + 5, 1, z0 + 2);
        XiaArchKit.putPot(bp, x1 + 5, 1, z0 + 4, "grass_basket");
        XiaArchKit.putPot(bp, x1 + 3, 1, z1 + 2, "pottery_basin");
    }

    // ================================================================== H3 artisan shop-house

    private static void artisanShopHouse(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1) {
        int cx = (x0 + x1) / 2;
        XiaOuterKit.courtyardFloor(bp, x0, x1, z0, z1, RAMMED);
        XiaOuterKit.roomWalls(bp, x0, x1, z0, z1, 4, 5, PALE, 3, true);
        XiaOuterKit.roofGableHip(bp, label + "_roof", x0 - 2, x1 + 2, z0 - 2, z1 + 2, 5, true, MUD, true);
        // 东侧厢披屋：单坡木板顶，作为开放式作坊（陶轮、晾坯、织机）
        int sx0 = x1 + 3, sx1 = x1 + 13, sz0 = z0 + 1, sz1 = z0 + 11;
        XiaOuterKit.shed(bp, label + "_workshop_roof", sx0, sx1, sz0, sz1, 1, 3, "plankLean", XiaDir.WEST, "oak_planks");
        XiaArchKit.putPot(bp, sx0 + 3, 1, sz0 + 3, "pottery_wheel");
        XiaArchKit.putPot(bp, sx0 + 6, 1, sz0 + 3, "pottery_wheel");
        XiaArchKit.putPot(bp, sx0 + 9, 1, sz0 + 3, "drying_rack");
        XiaArchKit.putPot(bp, sx0 + 2, 1, sz0 + 6, "storage_pot");
        XiaArchKit.putPot(bp, sx0 + 3, 1, sz0 + 6, "pottery_basin");
        XiaArchKit.putPot(bp, sx0 + 5, 1, sz0 + 6, "pottery_li");
        XiaArchKit.putPot(bp, sx0 + 7, 1, sz0 + 6, "pottery_dou");
        XiaArchKit.putPot(bp, sx0 + 9, 1, sz0 + 6, "white_pottery_dou");
        XiaArchKit.putMat(bp, sx0 + 4, 1, sz0 + 8);
        XiaArchKit.putPot(bp, sx0 + 8, 1, sz0 + 8, "grass_basket");
        // 作坊前迎街成品列（位于檐下/铺前，不占用巷道）
        for (int x = sx0; x <= sx1; x += 2) {
            String w = switch (Math.floorMod(x, 6)) {
                case 0 -> "pottery_dou";
                case 2 -> "pottery_basin";
                case 4 -> "white_pottery_dou";
                default -> "pottery_li";
            };
            XiaArchKit.putPot(bp, x, 1, sz1 - 1, w);
        }
        // 主屋室内：织机、草席、陶罐与家用器物
        XiaArchKit.putPot(bp, cx - 4, 1, z0 + 4, "loom_placeholder");
        XiaArchKit.putPot(bp, cx + 3, 1, z0 + 4, "pottery_wheel");
        for (int x = x0 + 2; x <= x1 - 2; x += 3) {
            if (Math.abs(x - cx) <= 2) continue;
            XiaArchKit.putMat(bp, x, 1, z0 + 2);
            XiaArchKit.putMat(bp, x, 1, z1 - 2);
        }
        XiaArchKit.putPot(bp, x0 + 2, 1, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x0 + 3, 1, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x1 - 2, 1, z0 + 1, "pottery_basin");
        XiaArchKit.putPot(bp, cx, 1, z0 + 4, "charcoal_ring");
        XiaArchKit.putMat(bp, sx0 + 2, 1, sz1 - 1);
        // 门前一小片菜畦/花草地
        XiaOuterKit.cropBed(bp, -183, -171, 79, 80, "millet_crop", 5);
    }

    // ================================================================== H4 courtyard two-bay house

    private static void courtyardBinomialHouse(XiaBlueprint bp, int salt) {
        int x0 = -232, x1 = -204, z0 = 86, z1 = 112;
        int cx = XiaOuterKit.compoundWall(bp, x0, x1, z0, z1, 3, PALE, 6, 3);
        XiaOuterKit.courtyardFloor(bp, x0 + 1, x1 - 1, z0 + 1, z1 - 1, RAMMED);
        int hx0 = cx - 10, hx1 = cx + 10, hz0 = z0 + 3, hz1 = z0 + 13;
        XiaOuterKit.roomWalls(bp, hx0, hx1, hz0, hz1, 4, 5, WATTLE, 3, true);
        XiaOuterKit.roofGableHip(bp, "home_04_courtyard_roof", hx0 - 2, hx1 + 2, hz0 - 2, hz1 + 3, 5, true, MUD, true);
        // 前廊双柱
        for (int x : new int[]{hx0 + 1, hx1 - 1}) {
            XiaArchKit.post(bp, x, hz1 + 2, 1, 4, true);
            bp.put(x, 4, hz1 + 2, XiaKeys.darkBeamY());
        }
        for (int x = hx0; x <= hx1; x++) bp.put(x, 0, hz1 + 1, RAMMED);
        for (int x = hx0; x <= hx1; x++) bp.put(x, 0, hz1 + 2, RAMMED);
        // 中轴甬道：院门 -> 前廊
        for (int z = hz1 + 3; z <= z1; z++) {
            for (int x = cx - 1; x <= cx + 1; x++) bp.put(x, 0, z, ROAD);
        }
        // 正堂左右两间：各自独立成组（双开间）
        for (int side = -1; side <= 1; side += 2) {
            int bx = cx + side * 5;
            XiaArchKit.putPot(bp, bx, 1, hz0 + 1, "storage_pot");
            XiaArchKit.putPot(bp, bx - 1, 1, hz0 + 1, "pottery_dou");
            XiaArchKit.putPot(bp, bx + 1, 1, hz0 + 1, "white_pottery_dou");
            XiaArchKit.putPot(bp, bx, 1, hz0 + 4, "charcoal_ring");
            XiaArchKit.putPot(bp, bx - 1, 1, hz0 + 4, "pottery_li");
            XiaArchKit.putMat(bp, bx - 2, 1, hz0 + 6);
            XiaArchKit.putMat(bp, bx + 2, 1, hz0 + 6);
            XiaArchKit.putMat(bp, bx, 1, hz0 + 8);
            XiaArchKit.putPot(bp, bx + side * 2, 1, hz0 + 8, side < 0 ? "loom_placeholder" : "drying_rack");
        }
        XiaArchKit.putMat(bp, cx - 2, 1, hz1 + 1);
        XiaArchKit.putMat(bp, cx + 2, 1, hz1 + 1);
        // 院内两侧檐下储物披屋与工具
        XiaOuterKit.shed(bp, "home_04_west_store_roof", x0 + 1, x0 + 8, z1 - 10, z1 - 3, 1, 3, "plankLean", XiaDir.WEST, "spruce_planks");
        XiaOuterKit.shed(bp, "home_04_east_store_roof", x1 - 8, x1 - 1, z1 - 10, z1 - 3, 1, 3, "plankLean", XiaDir.EAST, "oak_planks");
        XiaArchKit.putPot(bp, x0 + 3, 1, z1 - 8, "storage_pot");
        XiaArchKit.putPot(bp, x0 + 4, 1, z1 - 8, "storage_pot");
        XiaArchKit.putPot(bp, x0 + 6, 1, z1 - 8, "grass_basket");
        XiaArchKit.putPot(bp, x0 + 4, 1, z1 - 5, "drying_rack");
        XiaArchKit.putPot(bp, x1 - 3, 1, z1 - 8, "pottery_basin");
        XiaArchKit.putPot(bp, x1 - 5, 1, z1 - 8, "quern");
        XiaArchKit.putPot(bp, x1 - 4, 1, z1 - 5, "stone_mortar");
        XiaArchKit.putPot(bp, x1 - 6, 1, z1 - 5, "storage_pot");
        // 院心生活器物与遮阳席
        XiaArchKit.putMat(bp, cx - 5, 1, z1 - 5);
        XiaArchKit.putMat(bp, cx + 4, 1, z1 - 5);
        XiaArchKit.putPot(bp, cx - 3, 1, z1 - 2, "stone_mortar");
        XiaArchKit.putPot(bp, cx + 3, 1, z1 - 2, "grass_basket");
        XiaArchKit.putPot(bp, cx - 4, 1, z1 - 2, "pottery_basin");
        XiaArchKit.putPot(bp, cx + 5, 1, hz1 + 5, "drying_rack");
        XiaArchKit.putPot(bp, x0 + 2, 1, z1 - 1, "pottery_litter");
    }

    // ================================================================== H5 livestock farmhouse

    private static void livestockFarmhouse(XiaBlueprint bp, int salt) {
        int hx0 = -201, hx1 = -185, hz0 = 89, hz1 = 98, cx = -193;
        XiaOuterKit.courtyardFloor(bp, hx0, hx1, hz0, hz1, RAMMED);
        XiaOuterKit.roomWalls(bp, hx0, hx1, hz0, hz1, 4, 5, WATTLE, 3, true);
        XiaOuterKit.roofGableHip(bp, "home_05_farmhouse_roof", hx0 - 2, hx1 + 2, hz0 - 2, hz1 + 3, 5, true, MUD, true);
        for (int x : new int[]{hx0 + 1, hx1 - 1}) {
            XiaArchKit.post(bp, x, hz1 + 2, 1, 4, true);
        }
        for (int x = hx0; x <= hx1; x++) {
            bp.put(x, 0, hz1 + 1, RAMMED);
            bp.put(x, 0, hz1 + 2, RAMMED);
        }
        // 室内：农家灶台、粮罐、草席、晾架与磨盘
        for (int x = hx0 + 2; x <= hx1 - 2; x += 3) {
            if (Math.abs(x - cx) <= 2) continue;
            XiaArchKit.putMat(bp, x, 1, hz0 + 2);
            XiaArchKit.putMat(bp, x, 1, hz1 - 2);
        }
        XiaArchKit.putPot(bp, cx - 3, 1, hz0 + 4, "charcoal_ring");
        XiaArchKit.putPot(bp, cx - 2, 1, hz0 + 4, "pottery_li");
        XiaArchKit.putPot(bp, cx + 3, 1, hz0 + 4, "pottery_basin");
        for (int x = hx0 + 2; x <= hx1 - 2; x += 2) {
            XiaArchKit.putPot(bp, x, 1, hz0 + 1, (x % 2 == 0) ? "storage_pot" : "grass_basket");
        }
        XiaArchKit.putPot(bp, hx1 - 2, 1, hz1 - 2, "drying_rack");
        XiaArchKit.putPot(bp, hx0 + 2, 1, hz1 - 2, "quern");
        // 入户小径
        for (int z = hz1 + 3; z <= 114; z++) {
            for (int x = cx - 1; x <= cx + 1; x++) bp.put(x, 0, z, ROAD);
        }
        // 东侧畜栏：木栅围合，北端避雨棚，中间分隔成两栏
        int px0 = -180, px1 = -164, pz0 = 88, pz1 = 111;
        XiaOuterKit.fenceRect(bp, px0, px1, pz0, pz1, 1, 0, -172, 3);
        for (int x = px0 + 1; x <= px1 - 1; x++) {
            for (int z = pz0 + 1; z <= pz1 - 1; z++) {
                if (bp.getKey(x, 0, z) == null || GRASS.equals(bp.getKey(x, 0, z))) bp.put(x, 0, z, GRASS);
            }
        }
        XiaOuterKit.shed(bp, "home_05_livestock_shelter", px0 + 1, px1 - 1, pz0 + 1, pz0 + 7, 1, 3, "plankLean", XiaDir.NORTH, "oak_planks");
        for (int x = px0 + 2; x <= px1 - 2; x += 2) {
            XiaArchKit.putMat(bp, x, 1, pz0 + 6);
            XiaArchKit.putMat(bp, x + 1, 1, pz0 + 6);
        }
        XiaArchKit.putPot(bp, px0 + 2, 1, pz0 + 4, "wood_trough");
        XiaArchKit.putPot(bp, px1 - 2, 1, pz0 + 4, "pottery_basin");
        XiaArchKit.putPot(bp, px0 + 2, 1, pz0 + 8, "grass_basket");
        // 分隔栏 z=100，中间留口
        String fence = XiaKeys.fence(true, true, true, true);
        for (int x = px0 + 1; x <= px1 - 1; x++) {
            if (Math.abs(x + 172) <= 1) continue;
            bp.put(x, 1, 100, fence);
        }
        // 南半栏：草垛/草席、槽、菜叶残余、晾架
        for (int x = px0 + 2; x <= px1 - 2; x += 3) XiaArchKit.putMat(bp, x, 1, pz1 - 3);
        XiaArchKit.putPot(bp, px0 + 3, 1, pz1 - 6, "wood_trough");
        XiaArchKit.putPot(bp, px1 - 3, 1, pz1 - 6, "pottery_basin");
        XiaArchKit.putPot(bp, px0 + 2, 1, pz1 - 8, "grass_basket");
        XiaArchKit.putPot(bp, px1 - 4, 1, pz1 - 4, "drying_rack");
        // 屋南两畦菜地（左粟右豆），中间为入户小径
        XiaOuterKit.cropBed(bp, -201, -196, 102, 110, "millet_crop", 6);
        XiaOuterKit.cropBed(bp, -190, -185, 102, 110, "soybean_crop", 5);
        XiaArchKit.putPot(bp, -198, 1, 112, "grass_basket");
        XiaArchKit.putPot(bp, -197, 1, 112, "storage_pot");
        XiaArchKit.putPot(bp, -188, 1, 112, "pottery_basin");
        XiaArchKit.putMat(bp, -187, 1, 112);
        XiaArchKit.putPot(bp, -170, 1, 112, "drying_rack");
    }

    // ================================================================== H6 waterside house

    private static void watersideHouse(XiaBlueprint bp, int salt) {
        int x0 = -90, x1 = -80, z0 = 121, z1 = 131;
        XiaOuterKit.courtyardFloor(bp, x0 + 1, x1 - 1, z0 + 1, z1 - 1, RAMMED);
        XiaOuterKit.hipHouse(bp, "home_06_waterside_house", x0, x1, z0, z1, 4, 5, WATTLE, 2);
        // 登岸木栈桥（池水 y0 之上，木板 y1），支撑立柱插入水底
        for (int x = -99; x <= -93; x++) {
            for (int z = 130; z <= 132; z++) bp.put(x, 1, z, XiaKeys.mc("oak_planks"));
        }
        for (int x : new int[]{-99, -97, -95}) {
            bp.put(x, 0, 130, XiaKeys.darkBeamY());
            bp.put(x, 0, 132, XiaKeys.darkBeamY());
        }
        XiaArchKit.putPot(bp, -96, 2, 131, "pottery_basin");
        XiaArchKit.putMat(bp, -94, 2, 131);
        // 室内：临水人家的草席、陶罐、渔具架、灶
        for (int z = z0 + 2; z <= z1 - 2; z += 2) {
            XiaArchKit.putMat(bp, x0 + 2, 1, z);
            if (z != z0 + 4) XiaArchKit.putMat(bp, x1 - 2, 1, z);
        }
        XiaArchKit.putPot(bp, x0 + 2, 1, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x0 + 3, 1, z0 + 1, "pottery_li");
        XiaArchKit.putPot(bp, x1 - 2, 1, z0 + 1, "pottery_basin");
        XiaArchKit.putPot(bp, x1 - 2, 1, z0 + 4, "drying_rack");
        XiaArchKit.putPot(bp, x0 + 4, 1, z0 + 5, "charcoal_ring");
        XiaArchKit.putPot(bp, x0 + 4, 1, z0 + 6, "white_pottery_dou");
        XiaArchKit.putPot(bp, x1 - 2, 1, z1 - 2, "drying_rack");
        // 屋南小稻畦与水边晾洗
        XiaOuterKit.cropBed(bp, -88, -79, 137, 143, "rice_crop", 7);
        XiaArchKit.putPot(bp, -92, 1, 136, "wood_trough");
        XiaArchKit.putPot(bp, -93, 1, 134, "grass_basket");
        XiaArchKit.putPot(bp, -77, 1, 135, "storage_pot");
        XiaArchKit.putPot(bp, -77, 1, 136, "pottery_basin");
    }

    // ================================================================== H7 clan longhouse

    private static void clanLonghouse(XiaBlueprint bp, int salt) {
        int x0 = -232, x1 = -200, z0 = 118, z1 = 144;
        XiaOuterKit.fenceRect(bp, x0, x1, z0, z1, 1, 0, -216, 5);
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            for (int z = z0 + 1; z <= z1 - 1; z++) bp.put(x, 0, z, RAMMED);
        }
        int hx0 = -228, hx1 = -202, hz0 = 120, hz1 = 130, cx = -215;
        XiaOuterKit.roomWalls(bp, hx0, hx1, hz0, hz1, 5, 5, "mud_wall", 3, true);
        XiaOuterKit.roofGableHip(bp, "home_07_clan_longhouse_roof", hx0 - 2, hx1 + 2, hz0 - 2, hz1 + 3, 6, true, MUD, true);
        for (int x : new int[]{hx0 + 1, hx0 + 7, hx1 - 7, hx1 - 1}) {
            XiaArchKit.post(bp, x, hz1 + 2, 1, 5, true);
            bp.put(x, 5, hz1 + 2, XiaKeys.darkBeamY());
        }
        for (int x = hx0; x <= hx1; x++) {
            bp.put(x, 0, hz1 + 1, RAMMED);
            bp.put(x, 0, hz1 + 2, RAMMED);
        }
        // 长屋内部：两处大火塘分居东西，两边草席睡位，祖先/储物陶器成列
        for (int side = -1; side <= 1; side += 2) {
            int bx = cx + side * 8;
            XiaArchKit.putPot(bp, bx, 1, hz0 + 5, "charcoal_ring");
            XiaArchKit.putPot(bp, bx - 1, 1, hz0 + 5, "pottery_li");
            XiaArchKit.putPot(bp, bx + 1, 1, hz0 + 5, "pottery_basin");
            XiaArchKit.putPot(bp, bx, 1, hz0 + 3, "white_pottery_dou");
            XiaArchKit.putPot(bp, bx - 1, 1, hz0 + 3, "pottery_dou");
            for (int z = hz0 + 2; z <= hz1 - 3; z += 2) {
                XiaArchKit.putMat(bp, bx + side * 4, 1, z);
            }
            XiaArchKit.putPot(bp, bx + side * 4, 1, hz0 + 1, "storage_pot");
            XiaArchKit.putPot(bp, bx + side * 3, 1, hz0 + 1, "storage_pot");
        }
        // 后墙一整排储物罐、谷篮与器物
        for (int x = hx0 + 2; x <= hx1 - 2; x += 2) {
            if (Math.abs(x - cx) <= 2) continue;
            XiaArchKit.putPot(bp, x, 1, hz0 + 1, switch (Math.floorMod(x, 4)) {
                case 0 -> "storage_pot";
                case 2 -> "pottery_dou";
                default -> "grass_basket";
            });
        }
        XiaArchKit.putPot(bp, cx, 1, hz0 + 2, "bronze_ding");
        XiaArchKit.putPot(bp, cx - 1, 1, hz0 + 2, "bronze_jue");
        XiaArchKit.putPot(bp, cx + 1, 1, hz0 + 2, "bronze_jue");
        XiaArchKit.putPot(bp, cx - 6, 1, hz1 - 2, "loom_placeholder");
        XiaArchKit.putPot(bp, cx + 5, 1, hz1 - 2, "drying_rack");
        XiaArchKit.putMat(bp, cx - 3, 1, hz1 + 1);
        XiaArchKit.putMat(bp, cx + 2, 1, hz1 + 1);
        // 前院：公共菜畦、草席与晾架、罐群
        XiaOuterKit.cropBed(bp, -228, -218, 136, 143, "millet_crop", 7);
        XiaOuterKit.cropBed(bp, -215, -206, 136, 143, "soybean_crop", 6);
        for (int x = -230; x <= -202; x += 3) {
            if (x >= -212 && x <= -204) continue;
            XiaArchKit.putMat(bp, x, 1, 134);
        }
        XiaArchKit.putPot(bp, -229, 1, 135, "drying_rack");
        XiaArchKit.putPot(bp, -205, 1, 134, "storage_pot");
        XiaArchKit.putPot(bp, -203, 1, 135, "grass_basket");
        XiaArchKit.putPot(bp, -216, 1, 133, "pottery_basin");
        XiaArchKit.putPot(bp, -223, 1, 134, "storage_pot");
        XiaArchKit.putPot(bp, -231, 1, 143, "storage_pot");
        // 通向巷道的南出入口
        for (int x = -218; x <= -214; x++) for (int z = 144; z <= 148; z++) bp.put(x, 0, z, ROAD);
    }

    // ================================================================== H8 stilt granary house

    private static void stiltGranaryHouse(XiaBlueprint bp, int salt) {
        int bx0 = -187, bx1 = -177, bz0 = 123, bz1 = 133, cx = -182;
        XiaOuterKit.stiltBuilding(bp, "home_08_stilt_granary_house", bx0, bx1, bz0, bz1,
                2, 4, 3, "pale_daub_wall", "gableHip", "oak_planks", MUD, true);
        // 台面周边晾晒/储物（deck y3 顶面，即物品 y4）
        XiaArchKit.putPot(bp, bx0 - 1, 4, bz0 - 1, "storage_pot");
        XiaArchKit.putPot(bp, bx1 + 1, 4, bz0 - 1, "storage_pot");
        XiaArchKit.putPot(bp, bx0 - 1, 4, bz1 + 1, "grass_basket");
        XiaArchKit.putPot(bp, bx1 + 1, 4, bz1 + 1, "pottery_basin");
        // 底层架空储藏：柱间放陶罐/篮/石磨
        XiaArchKit.putPot(bp, bx0 + 1, 1, bz0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, bx0 + 2, 1, bz0 + 1, "pottery_basin");
        XiaArchKit.putPot(bp, bx1 - 1, 1, bz0 + 1, "grass_basket");
        XiaArchKit.putPot(bp, bx0 + 2, 1, bz1 - 1, "quern");
        XiaArchKit.putPot(bp, bx1 - 2, 1, bz1 - 1, "storage_pot");
        // 楼梯前铺道，直达巷道
        for (int z = bz1 + 2; z <= 148; z++) {
            for (int x = cx - 1; x <= cx + 1; x++) bp.put(x, 0, z, ROAD);
        }
        // 院落：两畦作物、晾架、储粮罐与看守用灰烬
        XiaOuterKit.cropBed(bp, -196, -189, 137, 143, "soybean_crop", 6);
        XiaOuterKit.cropBed(bp, -175, -168, 137, 143, "millet_crop", 6);
        XiaArchKit.putPot(bp, -194, 1, 121, "drying_rack");
        XiaArchKit.putPot(bp, -193, 1, 121, "drying_rack");
        XiaArchKit.putPot(bp, -168, 1, 122, "storage_pot");
        XiaArchKit.putPot(bp, -168, 1, 123, "storage_pot");
        XiaArchKit.putPot(bp, -169, 1, 124, "grass_basket");
        XiaArchKit.putMat(bp, -171, 1, 128);
        XiaArchKit.putPot(bp, -194, 1, 130, "pottery_basin");
        XiaArchKit.putPot(bp, -167, 1, 134, "ash_litter");
        // 西侧低矮农具披棚
        XiaOuterKit.shed(bp, "home_08_tool_lean_roof", -196, -189, 126, 134, 1, 3, "plankLean", XiaDir.WEST, "spruce_planks");
        XiaArchKit.putPot(bp, -192, 1, 130, "wood_trough");
        XiaArchKit.putPot(bp, -190, 1, 132, "carpentry_stump");
        XiaArchKit.putPot(bp, -194, 1, 132, "drying_rack");
    }

    // ================================================================== H9 threshing farmhouse

    private static void threshingFarmhouse(XiaBlueprint bp, int salt) {
        int x0 = -129, x1 = -111, z0 = 89, z1 = 99, cx = -120;
        XiaOuterKit.courtyardFloor(bp, x0, x1, z0, z1, RAMMED);
        XiaOuterKit.roomWalls(bp, x0, x1, z0, z1, 4, 5, PALE, 3, true);
        XiaOuterKit.roofGableHip(bp, "home_09_farmhouse_roof", x0 - 2, x1 + 2, z0 - 2, z1 + 3, 5, true, MUD, true);
        for (int x : new int[]{x0 + 1, x1 - 1}) XiaArchKit.post(bp, x, z1 + 2, 1, 4, true);
        for (int x = x0; x <= x1; x++) {
            bp.put(x, 0, z1 + 1, RAMMED);
            bp.put(x, 0, z1 + 2, RAMMED);
        }
        // 室内
        for (int x = x0 + 2; x <= x1 - 2; x += 3) {
            if (Math.abs(x - cx) <= 2) continue;
            XiaArchKit.putMat(bp, x, 1, z0 + 2);
            XiaArchKit.putMat(bp, x, 1, z1 - 2);
        }
        XiaArchKit.putPot(bp, cx - 3, 1, z0 + 4, "charcoal_ring");
        XiaArchKit.putPot(bp, cx - 2, 1, z0 + 4, "pottery_li");
        XiaArchKit.putPot(bp, cx + 3, 1, z0 + 4, "pottery_basin");
        for (int x = x0 + 2; x <= x1 - 2; x += 2) {
            XiaArchKit.putPot(bp, x, 1, z0 + 1, (x % 2 == 0) ? "storage_pot" : "grass_basket");
        }
        XiaArchKit.putPot(bp, x1 - 2, 1, z1 - 2, "drying_rack");
        // 南面大片晒场/打谷场（夯土坪），占满 H9 南院，不进入巷道 z114 以南
        for (int x = -133; x <= -101; x++) {
            for (int z = 103; z <= 112; z++) bp.put(x, 0, z, RAMMED);
        }
        for (int x = -133; x <= -101; x += 4) {
            bp.put(x, 0, 103, RAMMED);
        }
        // 晒场：成排晾架、草席摊晒、谷篮、陶罐、簸箕与石磨
        for (int x = -131; x <= -119; x += 3) {
            XiaArchKit.putPot(bp, x, 1, 105, "drying_rack");
            XiaArchKit.putMat(bp, x + 1, 1, 107);
            XiaArchKit.putPot(bp, x + 1, 1, 109, (x % 2 == 0) ? "grass_basket" : "pottery_dou");
        }
        for (int x = -127; x <= -105; x += 3) {
            XiaArchKit.putMat(bp, x, 1, 111);
            if ((x & 1) == 0) XiaArchKit.putPot(bp, x, 1, 104, "storage_pot");
        }
        XiaArchKit.putPot(bp, -131, 1, 111, "quern");
        XiaArchKit.putPot(bp, -118, 1, 106, "stone_mortar");
        XiaArchKit.putPot(bp, -124, 1, 110, "storage_pot");
        XiaArchKit.putPot(bp, -114, 1, 110, "storage_pot");
        XiaArchKit.putPot(bp, -112, 1, 108, "pottery_basin");
        // 东侧小谷仓披棚（四柱，木板顶，内有粮罐和晾架）
        XiaOuterKit.shed(bp, "home_09_granary_lean_roof", -108, -101, 103, 112, 1, 3, "plankLean", XiaDir.EAST, "spruce_planks");
        XiaArchKit.putPot(bp, -106, 1, 105, "storage_pot");
        XiaArchKit.putPot(bp, -105, 1, 105, "storage_pot");
        XiaArchKit.putPot(bp, -106, 1, 107, "grass_basket");
        XiaArchKit.putPot(bp, -105, 1, 109, "drying_rack");
        XiaArchKit.putPot(bp, -107, 1, 110, "pottery_basin");
        // 农舍东侧菜畦（不进广场）
        XiaOuterKit.cropBed(bp, -110, -102, 89, 99, "broomcorn_millet_crop", 7);
        // 入户铺地
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = 100; z <= 103; z++) bp.put(x, 0, z, ROAD);
        }
    }

    // ================================================================== H10 shared-well terrace

    private static void sharedWellTerrace(XiaBlueprint bp, int salt) {
        int x0 = -61, x1 = -23, z0 = 86, z1 = 111;
        int cx = XiaOuterKit.compoundWall(bp, x0, x1, z0, z1, 2, WATTLE, 6, 3);
        XiaOuterKit.courtyardFloor(bp, x0 + 1, x1 - 1, z0 + 1, z1 - 1, RAMMED);
        // 西户：抬升台明 + 悬山草顶
        int wx0 = -59, wx1 = -45, wz0 = 89, wz1 = 98, wcx = -52;
        XiaOuterKit.roomWallsOnPlatform(bp, wx0 - 1, wx1 + 1, wz0 - 1, wz1 + 1, wx0, wx1, wz0, wz1, 4, 5, PALE, 3, true);
        XiaOuterKit.roofGableHip(bp, "home_10a_west_roof", wx0 - 2, wx1 + 2, wz0 - 2, wz1 + 2, 6, true, MUD, true);
        furnishSmallUnit(bp, wx0, wx1, wz0, wz1, 2, 0);
        // 东户：地面起墙 + 歇山草顶
        int ex0 = -39, ex1 = -25, ez0 = 89, ez1 = 98, ecx = -32;
        XiaOuterKit.courtyardFloor(bp, ex0, ex1, ez0, ez1, RAMMED);
        XiaOuterKit.roomWalls(bp, ex0, ex1, ez0, ez1, 4, 5, PALE, 3, true);
        XiaOuterKit.roofGableHip(bp, "home_10b_east_roof", ex0 - 2, ex1 + 2, ez0 - 2, ez1 + 2, 5, true, MUD, true);
        furnishSmallUnit(bp, ex0, ex1, ez0, ez1, 1, 1);
        // 共井小院
        XiaOuterKit.well(bp, cx, 104);
        XiaArchKit.putPot(bp, cx - 5, 1, 104, "pottery_basin");
        XiaArchKit.putPot(bp, cx + 5, 1, 104, "wood_trough");
        XiaArchKit.putMat(bp, cx - 8, 1, 105);
        XiaArchKit.putMat(bp, cx + 8, 1, 105);
        XiaArchKit.putPot(bp, cx - 12, 1, 105, "storage_pot");
        XiaArchKit.putPot(bp, cx + 12, 1, 105, "storage_pot");
        XiaArchKit.putMat(bp, cx - 3, 1, 107);
        XiaArchKit.putPot(bp, cx + 3, 1, 107, "drying_rack");
        XiaArchKit.putPot(bp, cx - 9, 1, 108, "grass_basket");
        XiaArchKit.putPot(bp, cx + 8, 1, 108, "stone_mortar");
        // 门内中轴铺地
        for (int z = 99; z <= 111; z++) {
            for (int x = cx - 1; x <= cx + 1; x++) {
                if (z >= 102 && z <= 106) continue; // 绕开井台
                bp.put(x, 0, z, ROAD);
            }
        }
        bp.put(cx - 1, 0, 99, ROAD);
        bp.put(cx + 1, 0, 99, ROAD);
    }

    private static void furnishSmallUnit(XiaBlueprint bp, int x0, int x1, int z0, int z1, int fy, int variant) {
        int cx = (x0 + x1) / 2;
        for (int x = x0 + 2; x <= x1 - 2; x += 3) {
            if (Math.abs(x - cx) <= 2) continue;
            XiaArchKit.putMat(bp, x, fy, z0 + 2);
            XiaArchKit.putMat(bp, x, fy, z1 - 2);
        }
        XiaArchKit.putPot(bp, x0 + 2, fy, z0 + 4, "charcoal_ring");
        XiaArchKit.putPot(bp, x0 + 3, fy, z0 + 4, "pottery_li");
        XiaArchKit.putPot(bp, x1 - 2, fy, z0 + 4, "pottery_basin");
        XiaArchKit.putPot(bp, x0 + 2, fy, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x0 + 3, fy, z0 + 1, "pottery_dou");
        XiaArchKit.putPot(bp, x1 - 2, fy, z0 + 1, "white_pottery_dou");
        XiaArchKit.putPot(bp, x1 - 3, fy, z0 + 1, "storage_pot");
        XiaArchKit.putPot(bp, x1 - 2, fy, z1 - 2, variant == 0 ? "loom_placeholder" : "drying_rack");
        XiaArchKit.putPot(bp, x0 + 2, fy, z1 - 2, "grass_basket");
    }

    // ================================================================== community gardens / orchard

    private static void communityGardens(XiaBlueprint bp) {
        // 里社东侧狭长菜圃（x -75..-73）：位于池沼绿地与十号院、作坊区之间的空走廊，不侵占任何院落/作坊。
        XiaOuterKit.cropBed(bp, -75, -73, 118, 124, "millet_crop", 6);
        XiaOuterKit.cropBed(bp, -75, -73, 127, 134, "soybean_crop", 5);
        XiaOuterKit.cropBed(bp, -75, -73, 137, 144, "broomcorn_millet_crop", 7);
        int ti = 0;
        scatterGrass(bp, -74, -62, 117, 145, 630);

        // 西侧南缘：菜畦/稻田/果园（x -233..-143, z 149..183）
        XiaOuterKit.cropBed(bp, -232, -220, 153, 160, "broomcorn_millet_crop", 7);
        XiaOuterKit.cropBed(bp, -217, -205, 153, 160, "soybean_crop", 6);
        XiaOuterKit.cropBed(bp, -232, -220, 165, 173, "millet_crop", 7);
        XiaOuterKit.cropBed(bp, -217, -205, 165, 173, "rice_crop", 7);
        XiaOuterKit.cropBed(bp, -232, -220, 177, 183, "rice_crop", 7);
        XiaOuterKit.cropBed(bp, -217, -205, 177, 183, "millet_crop", 6);
        // 果园（西侧东部 x -200..-146）
        int[][] grove = {{-198, 154}, {-183, 153}, {-166, 154}, {-152, 156}, {-195, 167}, {-177, 169}, {-159, 168},
                {-147, 171}, {-199, 178}, {-179, 180}, {-160, 179}, {-148, 180}, {-190, 162}, {-169, 162}};
        ti = 0;
        for (int[] t : grove) {
            bp.put(t[0], 0, t[1], GRASS);
            bp.air(t[0], 1, t[1]);
            XiaArchKit.tree(bp, t[0], t[1], 640 + ti++);
        }
        scatterGrass(bp, -202, -145, 150, 183, 650);
        // 果园看护小棚
        XiaOuterKit.shed(bp, "orchard_guard_shelter_roof", -152, -145, 160, 166, 1, 3, "plankLean", XiaDir.EAST, "oak_planks");
        XiaArchKit.putPot(bp, -148, 1, 163, "drying_rack");
        XiaArchKit.putPot(bp, -149, 1, 164, "grass_basket");
        XiaArchKit.putMat(bp, -147, 1, 165);

        // 中部南缘（x -134..-75, z 149..184）：井亭、菜畦、稻田与果园
        XiaOuterKit.cropBed(bp, -132, -118, 153, 161, "millet_crop", 7);
        XiaOuterKit.cropBed(bp, -114, -100, 153, 161, "soybean_crop", 6);
        XiaOuterKit.cropBed(bp, -95, -80, 153, 161, "broomcorn_millet_crop", 7);
        for (int z = 162; z <= 170; z++) {
            for (int x = -134; x <= -75; x++) bp.put(x, 0, z, (z == 162 || z == 170) ? RAMMED : ROAD);
        }
        XiaOuterKit.cropBed(bp, -132, -118, 173, 181, "rice_crop", 7);
        XiaOuterKit.cropBed(bp, -114, -100, 173, 181, "rice_crop", 7);
        XiaOuterKit.cropBed(bp, -95, -80, 173, 181, "millet_crop", 7);
        int[][] midGrove = {{-130, 151}, {-102, 150}, {-82, 151}, {-131, 183}, {-107, 183}, {-85, 183}};
        ti = 0;
        for (int[] t : midGrove) {
            if (bp.getKey(t[0], 0, t[1]) == null || GRASS.equals(bp.getKey(t[0], 0, t[1]))) {
                bp.put(t[0], 0, t[1], GRASS);
                XiaArchKit.tree(bp, t[0], t[1], 660 + ti);
            }
            ti++;
        }
        scatterGrass(bp, -134, -75, 150, 183, 670);

        // 东侧南缘（x -63..-10, z 149..164）：公共晾晒场 + 小果树，再南是南条田
        for (int x = -58; x <= -23; x++) {
            for (int z = 152; z <= 162; z++) bp.put(x, 0, z, ((x + z) % 5 == 0) ? ROAD : RAMMED);
        }
        for (int x = -55; x <= -27; x += 3) {
            XiaArchKit.putPot(bp, x, 1, 154, "drying_rack");
            XiaArchKit.putMat(bp, x, 1, 158);
        }
        XiaArchKit.putMat(bp, -52, 1, 157);
        XiaArchKit.putMat(bp, -40, 1, 157);
        XiaArchKit.putMat(bp, -34, 1, 160);
        XiaArchKit.putPot(bp, -58, 1, 153, "storage_pot");
        XiaArchKit.putPot(bp, -58, 1, 154, "storage_pot");
        XiaArchKit.putPot(bp, -24, 1, 153, "grass_basket");
        XiaArchKit.putPot(bp, -24, 1, 158, "pottery_basin");
        XiaArchKit.putPot(bp, -45, 1, 160, "quern");
        XiaArchKit.putPot(bp, -34, 1, 153, "stone_mortar");
        int[][] eastTrees = {{-61, 154}, {-15, 154}, {-61, 163}, {-15, 160}, {-27, 147}, {-59, 147}};
        ti = 0;
        for (int[] t : eastTrees) {
            bp.put(t[0], 0, t[1], GRASS);
            bp.air(t[0], 1, t[1]);
            XiaArchKit.tree(bp, t[0], t[1], 680 + ti++);
        }
    }

    private static void scatterGrass(XiaBlueprint bp, int x0, int x1, int z0, int z1, int salt) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!GRASS.equals(bp.getKey(x, 0, z)) || bp.getKey(x, 1, z) != null) continue;
                int r = XiaCapitalLayout.randInt(x, z, salt, 29);
                if (r == 0) bp.put(x, 1, z, XiaKeys.SHORT_GRASS);
                else if (r == 1) bp.put(x, 1, z, XiaKeys.FERN);
                else if (r == 2) bp.put(x, 1, z, XiaKeys.DANDELION);
                else if (r == 3) bp.put(x, 1, z, XiaKeys.CORNFLOWER);
            }
        }
    }

    // ================================================================== farmland east + south

    private static void buildFarmland(XiaBlueprint bp, int layoutSalt) {
        // ---- irrigation network: head pool, main canal x100..102, clay banks x99/103, service lanes x97..98 and x104..105
        for (int x = 97; x <= 105; x++) for (int z = 68; z <= 184; z++) bp.put(x, 0, z, GRASS);
        for (int x = 97; x <= 98; x++) for (int z = 72; z <= 184; z++) bp.put(x, 0, z, ROAD);
        for (int x = 104; x <= 105; x++) for (int z = 72; z <= 184; z++) bp.put(x, 0, z, ROAD);
        for (int x = 99; x <= 103; x++) for (int z = 72; z <= 184; z++) bp.put(x, 0, z, XiaKeys.CLAY);
        XiaOuterKit.pond(bp, 101, 76, 2, 2);
        for (int z = 80; z <= 178; z++) {
            for (int x = 100; x <= 102; x++) {
                bp.put(x, 0, z, XiaKeys.WATER);
                bp.put(x, -1, z, XiaKeys.CLAY);
                if (x == 101) bp.put(x, -2, z, XiaKeys.CLAY);
            }
        }
        XiaOuterKit.pond(bp, 101, 180, 3, 2);
        // ---- north service road, east margin road, south farm road
        for (int x = 63; x <= 139; x++) for (int z = 69; z <= 71; z++) bp.put(x, 0, z, ROAD);
        for (int z = 69; z <= 184; z++) for (int x = 137; x <= 138; x++) bp.put(x, 0, z, ROAD);
        for (int x = 63; x <= 138; x++) for (int z = 173; z <= 174; z++) bp.put(x, 0, z, ROAD);
        for (int x = 64; x <= 65; x++) for (int z = 72; z <= 172; z++) bp.put(x, 0, z, ROAD);
        // cross lanes z105..109 and z143..147 (avoid canal x99..103)
        for (int z = 105; z <= 109; z++) {
            for (int x = 66; x <= 98; x++) bp.put(x, 0, z, (z == 105 || z == 109) ? RAMMED : ROAD);
            for (int x = 104; x <= 136; x++) bp.put(x, 0, z, (z == 105 || z == 109) ? RAMMED : ROAD);
        }
        for (int z = 143; z <= 147; z++) {
            for (int x = 66; x <= 98; x++) bp.put(x, 0, z, (z == 143 || z == 147) ? RAMMED : ROAD);
            for (int x = 104; x <= 136; x++) bp.put(x, 0, z, (z == 143 || z == 147) ? RAMMED : ROAD);
        }
        // bridges over canal at the two cross-lanes and south farm road
        XiaOuterKit.bridgeEW(bp, 99, 103, 106, 108);
        XiaOuterKit.bridgeEW(bp, 99, 103, 144, 146);
        XiaOuterKit.bridgeEW(bp, 99, 103, 173, 174);
        // Clothoid/straight field-edge ditches were deliberately removed: real irrigation here is
        // the central canal plus people-carried water; rigid blue stripes read as circuit boards.
        // ---- six eastern field plots
        // F1 北块：西半粟、东半高粱，三行一垄
        for (int z = 72; z <= 104; z++) {
            for (int x = 66; x <= 75; x++) putCrop(bp, x, z, 0, 0);
            for (int x = 76; x <= 85; x++) putCrop(bp, x, z, 1, 0);
            for (int x = 86; x <= 95; x++) putCrop(bp, x, z, 0, 0);
        }
        for (int z = 110; z <= 142; z++) {
            for (int x = 66; x <= 95; x++) putCrop(bp, x, z, 2, 0);
        }
        // F4: rain-fed paddy mosaic — ragged shallow pools and muddy gaps, never rows of blue.
        paddyPlot(bp, 107, 110, 136, 142, layoutSalt ^ 21);
        for (int z = 148; z <= 172; z++) {
            for (int x = 66; x <= 95; x++) putCrop(bp, x, z, 1, 0);
            for (int x = 107; x <= 136; x++) putCrop(bp, x, z, 2, 1);
        }
        // second half of plot F2 uses mixed broomcorn/millet by columns for visible variety
        field(bp, 107, 136, 72, 104, 1, 1);
        // extra variety on F1/F5: soybean clumps replace some broomcorn rows
        for (int z = 148; z <= 172; z += 9) {
            for (int x = 66; x <= 95; x++) putCrop(bp, x, z + 2, 2, 0);
        }
        // mid-plot flagstones/mats rarely? keep soil clean, add field ridges as rows already.

        // ---- south strip fields x -52..-8 z165..183 and x 8..52 z165..183
        windingDitchEW(bp, -54, -8, 163, 31);
        XiaOuterKit.cropBed(bp, -52, -33, 165, 183, "rice_crop", 7);
        paddyPlot(bp, -52, 165, -33, 183, layoutSalt ^ 37);
        for (int z = 165; z <= 183; z++) {
            for (int x = -29; x <= -8; x++) putCrop(bp, x, z, (x <= -19) ? 0 : 1, 1);
        }
        windingDitchEW(bp, 8, 52, 163, 41);
        for (int z = 165; z <= 183; z++) {
            for (int x = 8; x <= 28; x++) putCrop(bp, x, z, 2, 1);
            for (int x = 32; x <= 52; x++) putCrop(bp, x, z, (x <= 41) ? 1 : 0, 1);
        }
        // paths between south strip plots
        for (int z = 165; z <= 184; z++) {
            bp.put(-2, 0, z, ROAD); // not needed but gentle path
            for (int x = -32; x <= -30; x++) bp.put(x, 0, z, ROAD);
            for (int x = 29; x <= 31; x++) bp.put(x, 0, z, ROAD);
        }
        // Broken, meandering field-side ditches replace the old rectangular "chip frame" canals.
        windingDitchNS(bp, 53, 165, 183, 43);
        windingDitchNS(bp, 6, 165, 183, 47);
        // ---- threshing shed and yard south of eastern fields
        for (int x = 104; x <= 124; x++) for (int z = 174; z <= 183; z++) bp.put(x, 0, z, RAMMED);
        XiaOuterKit.shed(bp, "farm_threshing_shed_roof", 107, 121, 175, 182, 1, 4, "gableHip", XiaDir.NORTH, null);
        XiaArchKit.putPot(bp, 111, 1, 178, "drying_rack");
        XiaArchKit.putPot(bp, 115, 1, 178, "drying_rack");
        XiaArchKit.putPot(bp, 119, 1, 178, "drying_rack");
        XiaArchKit.putPot(bp, 109, 1, 177, "grass_basket");
        XiaArchKit.putPot(bp, 110, 1, 177, "grass_basket");
        XiaArchKit.putPot(bp, 113, 1, 180, "storage_pot");
        XiaArchKit.putPot(bp, 117, 1, 180, "storage_pot");
        XiaArchKit.putPot(bp, 121, 1, 180, "storage_pot");
        XiaArchKit.putPot(bp, 122, 1, 176, "grass_basket");
        XiaArchKit.putPot(bp, 105, 1, 176, "quern");
        XiaArchKit.putPot(bp, 106, 1, 181, "stone_mortar");
        XiaArchKit.putMat(bp, 113, 1, 176);
        XiaArchKit.putMat(bp, 118, 1, 182);
        XiaArchKit.putMat(bp, 123, 1, 178);
        // field margin trees
        int[][] margin = {{139, 84}, {139, 118}, {139, 156}, {62, 92}, {62, 128}, {-60, 176}, {58, 174}, {60, 80}};
        int ti = 0;
        for (int[] t : margin) {
            bp.put(t[0], 0, t[1], GRASS);
            bp.air(t[0], 1, t[1]);
            XiaArchKit.tree(bp, t[0], t[1], 500 + ti++);
        }
        scatterGrass(bp, 60, 140, 150, 184, 690);
    }

    /** kind: 0 millet, 1 broomcorn, 2 soybean, 3 rice; mode=1 sparse gaps & mixed ages. */
    private static void field(XiaBlueprint bp, int x0, int x1, int z0, int z1, int kind, int mode) {
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) putCrop(bp, x, z, kind, mode);
        }
    }

    private static void putCrop(XiaBlueprint bp, int x, int z, int kind, int mode) {
        int rel = z; // rows are shifted by global z%3 so adjacent plots share consistent ridge alignment
        if (Math.floorMod(rel, 3) == 0) {
            bp.put(x, 0, z, FARMLAND);
            bp.put(x, 1, z, RIDGE);
            return;
        }
        String crop = switch (kind) {
            case 0 -> "millet_crop";
            case 1 -> "broomcorn_millet_crop";
            case 2 -> "soybean_crop";
            default -> "rice_crop";
        };
        if (kind == 2 && mode == 1 && ((x + z) & 3) == 0) {
            bp.put(x, 0, z, FARMLAND);
            bp.air(x, 1, z);
            return;
        }
        int age = ((x * 3 + z * 5 + kind) & 3) == 0 ? 6 : 7;
        bp.put(x, 0, z, FARMLAND);
        bp.put(x, 1, z, XiaKeys.st(crop + "[age=" + age + "]"));
    }

    /** A paddy as people actually dig it: muddy bunds, ragged rain pools, rice everywhere else. */
    private static void paddyPlot(XiaBlueprint bp, int x0, int z0, int x1, int z1, int seed) {
        int cx0 = x0 + (x1 - x0) / 4, cz0 = z0 + (z1 - z0) / 5;
        int cx1 = x0 + (x1 - x0) * 3 / 4, cz1 = z0 + (z1 - z0) / 2;
        int cx2 = x0 + (x1 - x0) / 2, cz2 = z0 + (z1 - z0) * 4 / 5;
        int[][] pools = {
                {cx0, cz0, Math.max(2, (x1 - x0) / 8), Math.max(1, (z1 - z0) / 8)},
                {cx1, cz1, Math.max(2, (x1 - x0) / 6), Math.max(2, (z1 - z0) / 7)},
                {cx2, cz2, Math.max(2, (x1 - x0) / 9), Math.max(1, (z1 - z0) / 9)}
        };
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                boolean wet = false;
                for (int[] p : pools) {
                    double dx = (x - p[0]) / (double) p[2];
                    double dz = (z - p[1]) / (double) p[3];
                    int h = Math.floorMod((x * 73856093) ^ (z * 19349663) ^ seed, 17);
                    if (dx * dx + dz * dz < 0.82 + (h % 5) * 0.055) {
                        wet = true;
                        break;
                    }
                }
                if (Math.floorMod(x * 31 + z * 17 + seed, 53) == 0) wet = true;
                if (wet) {
                    bp.air(x, 1, z);
                    bp.put(x, 0, z, XiaKeys.WATER);
                    bp.put(x, -1, z, XiaKeys.CLAY);
                } else {
                    bp.put(x, 0, z, FARMLAND);
                    bp.put(x, 1, z, XiaKeys.st("rice_crop[age=" + (((x * 7 + z * 3 + seed) & 3) == 0 ? 6 : 7) + "]"));
                }
            }
        }
    }

    /** Meandering one-block field ditch with dry gaps; clay bed visible in the dry stretches. */
    private static void windingDitchEW(XiaBlueprint bp, int x0, int x1, int zBase, int seed) {
        for (int x = x0; x <= x1; x++) {
            int z = zBase + (((x + seed) / 7) & 1);
            boolean dry = Math.floorMod(x * 13 + seed, 11) == 0 || Math.floorMod(x * 7 + seed, 23) == 0;
            bp.air(x, 1, z);
            if (dry) {
                bp.put(x, 0, z, XiaKeys.CLAY);
            } else {
                bp.put(x, 0, z, XiaKeys.WATER);
                bp.put(x, -1, z, XiaKeys.CLAY);
            }
        }
    }

    private static void windingDitchNS(XiaBlueprint bp, int xBase, int z0, int z1, int seed) {
        for (int z = z0; z <= z1; z++) {
            int x = xBase + (((z + seed) / 7) & 1);
            boolean dry = Math.floorMod(z * 13 + seed, 11) == 0 || Math.floorMod(z * 7 + seed, 23) == 0;
            bp.air(x, 1, z);
            if (dry) {
                bp.put(x, 0, z, XiaKeys.CLAY);
            } else {
                bp.put(x, 0, z, XiaKeys.WATER);
                bp.put(x, -1, z, XiaKeys.CLAY);
            }
        }
    }
}
