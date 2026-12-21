package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/**
 * Outer capital (郭城): avenues, elite compounds east of the palace, western official quarter and
 * market, noble park, walled craft quarter, commoner lanes, irrigated fields, the northern ritual
 * precinct and the royal cemetery. All coordinates are city-local (y=0 is the ground block).
 */
public final class OuterCityBuilder {
    private OuterCityBuilder() {}

    private static final String RAMMED = XiaKeys.st("rammed_earth");
    private static final String FORMWORK = XiaKeys.st("formwork_earth_wall");
    private static final String MUD = XiaKeys.st("mud_wall");
    private static final String PALE = XiaKeys.st("pale_daub_wall");
    private static final String ROAD = XiaKeys.st("road_soil");
    private static final String RUT_NS = XiaKeys.modProps("rutted_road_soil", "axis=z");
    private static final String RUT_EW = XiaKeys.modProps("rutted_road_soil", "axis=x");
    private static final String DARK_X = XiaKeys.darkBeamX();
    private static final String DARK_Y = XiaKeys.darkBeamY();
    private static final String DARK_Z = XiaKeys.darkBeamZ();
    private static final String WELL_PAVING = XiaKeys.st("well_paving");
    private static final String WELL_CASING = XiaKeys.st("well_casing");
    private static final String[] CROPS = {
            "millet_crop", "broomcorn_millet_crop", "soybean_crop"
    };

    public static void build(XiaBlueprint bp, long seed) {
        int salt = (int) XiaCapitalLayout.hash((int) seed, (int) (seed >>> 32), 987);
        buildRoads(bp);
        // D7：贵族/官署/市/园、四坊、里居/农田分别由独立模块从零重做。
        XiaOuterCivic.build(bp);
        XiaOuterCraft.build(bp);
        XiaOuterHomes.build(bp, salt);
        buildRitual(bp);
        buildCemetery(bp);
        wearAvenues(bp, salt);
        plantNeighborhoods(bp, salt);
        decorateOutskirts(bp, salt);
    }

    // Work on the finished ground so cross streets, walls and entrances retain priority.
    private static void wearAvenues(XiaBlueprint bp, int salt) {
        for (int x = -240; x <= 145; x++) {
            for (int z = -203; z <= 187; z++) {
                int ns = z >= -201 && z <= 185 ? Math.abs(x + 138) : 999;
                if (z >= 61 && z <= 185) ns = Math.min(ns, Math.abs(x + 68));
                if (z >= -201 && z <= 61) ns = Math.min(ns, Math.abs(x - 74));
                int ew = x >= -238 && x <= 143 ? Math.min(Math.abs(z - 64), Math.abs(z + 198)) : 999;
                int edge = Math.min(ns, ew);
                if (edge > 5 || bp.getId(x, 1, z) != XiaBlueprint.AIR) continue;
                String ground = bp.getKey(x, 0, z);
                boolean vertical = ns < ew;
                int along = vertical ? z : x;
                int across = vertical ? x : z;
                double patch = XiaCapitalLayout.rnd(Math.floorDiv(along, 6), across, salt);
                double grain = XiaCapitalLayout.rnd(x, z, salt + 1);
                if (RUT_NS.equals(ground) || RUT_EW.equals(ground)) {
                    if (patch < .32 || grain < .08) bp.put(x, 0, z, ROAD);
                } else if (edge == 3 && RAMMED.equals(ground) && patch + grain < 1.2) {
                    bp.put(x, 0, z, grain < .12 ? XiaKeys.GRAVEL : ROAD);
                } else if (edge >= 4 && XiaKeys.GRASS.equals(ground) && patch + grain < (edge == 4 ? .95 : .48)) {
                    bp.put(x, 0, z, grain < .14 ? XiaKeys.COARSE_DIRT : XiaKeys.DIRT);
                }
            }
        }
    }

    private static void plantNeighborhoods(XiaBlueprint bp, int salt) {
        // Keep the palace, processional axis, furnace yards and irrigated plots open.
        // Connect the well apron to the avenue, leaving room to draw water from either side.
        for (int x = -83; x <= -72; x++) {
            int center = x < -79 ? 103 : 104;
            for (int z = center - 1; z <= center + 1; z++) {
                if (XiaKeys.GRASS.equals(bp.getKey(x, 0, z)) && bp.getId(x, 1, z) == XiaBlueprint.AIR)
                    bp.put(x, 0, z, ROAD);
            }
        }
        shadeTree(bp, -94, 99, salt + 91);
        shadeTree(bp, -81, 98, salt + 92);
        int[][] zones = {{-234,-189,-152,54}, {83,-188,140,54}, {-232,75,-148,178}, {-129,75,-79,178}};
        for (int[] zone : zones) {
            for (int i = 0; i < 85; i++) {
                int x = zone[0] + XiaCapitalLayout.randInt(zone[0], i, salt + 7, zone[2] - zone[0]);
                int z = zone[1] + XiaCapitalLayout.randInt(zone[0], i, salt + 8, zone[3] - zone[1]);
                shadeTree(bp, x, z, salt + i);
            }
        }
    }

    private static void shadeTree(XiaBlueprint bp, int x, int z, int salt) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (!XiaKeys.GRASS.equals(bp.getKey(x + dx, 0, z + dz))) return;
                for (int y = 1; y <= 8; y++) {
                    if (bp.getId(x + dx, y, z + dz) != XiaBlueprint.AIR) return;
                }
            }
        }
        XiaArchKit.flowerPatch(bp, x - 2, x + 2, z - 2, z + 2, salt + 4);
        XiaArchKit.tree(bp, x, z, salt);
    }

    // ================================================================== roads

    private static void roadEW(XiaBlueprint bp, int x0, int x1, int z0, int z1) {
        for (int z = z0; z <= z1; z++) {
            String key;
            if (z == z0 || z == z1) key = RAMMED;
            else if ((z - z0) % 2 == 0) key = RUT_EW;
            else key = ROAD;
            XiaBuildUtil.fill(bp, x0, 0, z, x1, 0, z, key);
        }
    }

    private static void roadNS(XiaBlueprint bp, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            String key;
            if (x == x0 || x == x1) key = RAMMED;
            else if ((x - x0) % 2 == 0) key = RUT_NS;
            else key = ROAD;
            XiaBuildUtil.fill(bp, x, 0, z0, x, 0, z1, key);
        }
    }

    private static void buildRoads(XiaBlueprint bp) {
        roadEW(bp, -238, 143, 61, 67);        // east-west avenue south of the palace
        roadNS(bp, -71, -65, 61, 185);       // main south avenue on the palace axis
        roadNS(bp, 71, 77, -201, 61);        // east avenue along the noble quarter
        roadNS(bp, -141, -135, -201, 185);   // west avenue
        roadEW(bp, -238, 143, -201, -195);   // north road below the ritual precinct/cemetery
        XiaBuildUtil.groundFlat(bp, -134, -128, -3, 3, 0, ROAD);   // west postern crossing
        XiaBuildUtil.groundFlat(bp, -148, -142, -2, 2, 0, ROAD);   // market link
        XiaBuildUtil.groundFlat(bp, -2, 2, 68, 71, 0, ROAD);       // craft north gate approach
        XiaBuildUtil.groundFlat(bp, -2, 2, 156, 162, 0, ROAD);     // craft south gate approach
        XiaBuildUtil.groundFlat(bp, -32, -28, -204, -201, 0, ROAD);// ritual gate approach
        XiaBuildUtil.groundFlat(bp, -188, -186, -204, -201, 0, ROAD); // cemetery gate approach
    }

    // ================================================================== reusable buildings

    /** Timber-framed gatehouse with double doors on its north and south sides. */
    private static void gatehouse(XiaBlueprint bp, int cx, int zc) {
        int x0 = cx - 4, x1 = cx + 4, z0 = zc - 4, z1 = zc + 2;
        bcClear(bp, x0, 1, z0, x1, 16, z1);
        for (int y = 1; y <= 4; y++) {
            String key = y == 1 ? FORMWORK : MUD;
            XiaBuildUtil.wallOutline(bp, x0, x1, z0, z1, y, y, key);
        }
        // top beams at y5
        XiaBuildUtil.fill(bp, x0, 5, z0, x1, 5, z0, DARK_X);
        XiaBuildUtil.fill(bp, x0, 5, z1, x1, 5, z1, DARK_X);
        XiaBuildUtil.fill(bp, x0, 5, z0 + 1, x0, 5, z1 - 1, DARK_Z);
        XiaBuildUtil.fill(bp, x1, 5, z0 + 1, x1, 5, z1 - 1, DARK_Z);
        // corner posts
        for (int y = 1; y <= 5; y++) {
            bp.put(x0, y, z0, DARK_Y);
            bp.put(x1, y, z0, DARK_Y);
            bp.put(x0, y, z1, DARK_Y);
            bp.put(x1, y, z1, DARK_Y);
        }
        // north and south doorways (3 wide) with lattice transoms and dark lintels
        for (int dx = -1; dx <= 1; dx++) {
            bp.put(cx + dx, 1, z0, XiaKeys.door(XiaDir.NORTH, true, false));
            bp.put(cx + dx, 2, z0, XiaKeys.door(XiaDir.NORTH, false, false));
            bp.put(cx + dx, 4, z0, XiaKeys.lattice(XiaDir.NORTH));
            bp.put(cx + dx, 1, z1, XiaKeys.door(XiaDir.SOUTH, true, false));
            bp.put(cx + dx, 2, z1, XiaKeys.door(XiaDir.SOUTH, false, false));
            bp.put(cx + dx, 4, z1, XiaKeys.lattice(XiaDir.SOUTH));
        }
        for (int dx = -2; dx <= 2; dx++) {
            bp.put(cx + dx, 3, z0, DARK_X);
            bp.put(cx + dx, 3, z1, DARK_X);
        }
        // side lattice windows
        for (int z = zc - 1; z <= zc + 1; z++) {
            bp.put(x0, 3, z, XiaKeys.lattice(XiaDir.WEST));
            bp.put(x1, 3, z, XiaKeys.lattice(XiaDir.EAST));
        }
        XiaRoofBuilder.hipRoof(bp, cx - 8, cx + 8, zc - 8, zc + 6, 4);
    }

    /** Main hall on a two-block podium with hip roof, doors, lattice windows and interior goods. */
    private static void hallBuilding(XiaBlueprint bp, int cx, int hw, int hz0, int hz1, boolean rich) {
        int x0 = cx - hw, x1 = cx + hw;
        bcClear(bp, x0, 1, hz0, x1, 22, hz1);
        int px0 = cx - hw - 2, px1 = cx + hw + 2, pz0 = hz0 - 2, pz1 = hz1 + 2;
        XiaBuildUtil.fill(bp, px0, 1, pz0, px1, 2, pz1, RAMMED);
        // framed terrace edge
        for (int x = px0; x <= px1; x++) {
            for (int z = pz0; z <= pz1; z++) {
                if (x == px0 || x == px1 || z == pz0 || z == pz1) {
                    bp.put(x, 1, z, FORMWORK);
                    bp.put(x, 2, z, FORMWORK);
                }
            }
        }
        // walls y3..6
        for (int y = 3; y <= 6; y++) {
            String key;
            if (y == 3) key = FORMWORK;
            else if (y == 6) key = RAMMED;
            else key = rich ? PALE : MUD;
            XiaBuildUtil.wallOutline(bp, x0, x1, hz0, hz1, y, y, key);
        }
        // corner posts and top plates y7
        for (int y = 3; y <= 7; y++) {
            bp.put(x0, y, hz0, DARK_Y);
            bp.put(x1, y, hz0, DARK_Y);
            bp.put(x0, y, hz1, DARK_Y);
            bp.put(x1, y, hz1, DARK_Y);
        }
        XiaBuildUtil.fill(bp, x0, 7, hz0, x1, 7, hz0, DARK_X);
        XiaBuildUtil.fill(bp, x0, 7, hz1, x1, 7, hz1, DARK_X);
        XiaBuildUtil.fill(bp, x0, 7, hz0 + 1, x0, 7, hz1 - 1, DARK_Z);
        XiaBuildUtil.fill(bp, x1, 7, hz0 + 1, x1, 7, hz1 - 1, DARK_Z);
        // three-leaf south doorway with lattice transom
        for (int dx = -1; dx <= 1; dx++) {
            bp.put(cx + dx, 3, hz1, XiaKeys.door(XiaDir.SOUTH, true, false));
            bp.put(cx + dx, 4, hz1, XiaKeys.door(XiaDir.SOUTH, false, false));
            bp.put(cx + dx, 5, hz1, XiaKeys.lattice(XiaDir.SOUTH));
        }
        // side lattice windows
        int zm = (hz0 + hz1) / 2;
        for (int z = zm - 1; z <= zm + 1; z++) {
            bp.put(x0, 5, z, XiaKeys.lattice(XiaDir.WEST));
            bp.put(x1, 5, z, XiaKeys.lattice(XiaDir.EAST));
        }
        XiaRoofBuilder.hipRoof(bp, cx - hw - 4, cx + hw + 4, hz0 - 4, hz1 + 4, 6);
        // two-step south approach
        for (int dx = -2; dx <= 2; dx++) {
            bp.put(cx + dx, 2, pz1, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
            bp.put(cx + dx, 1, pz1 + 1, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
        }
        // interior at standing y=3
        int fy = 3;
        for (int z = hz0 + 2; z <= hz1 - 2; z += 2) {
            PalaceBuilder.putMat(bp, x0 + 2, fy, z);
            PalaceBuilder.putMat(bp, x1 - 2, fy, z);
        }
        String[] northKinds = {"storage_pot", "pottery_dou", "pottery_li", "white_pottery_dou",
                "pottery_basin", "pottery_dou", "storage_pot"};
        int k = 0;
        for (int x = x0 + 2; x <= x1 - 2; x += 3) {
            PalaceBuilder.putPot(bp, x, fy, hz0 + 1, northKinds[k % northKinds.length]);
            k++;
        }
        PalaceBuilder.putPot(bp, cx, fy, hz0 + 3, "bronze_ding");
        PalaceBuilder.putPot(bp, cx - 2, fy, hz0 + 3, "bronze_jue");
        PalaceBuilder.putPot(bp, cx + 2, fy, hz0 + 3, "bronze_jue");
        PalaceBuilder.putPot(bp, cx - 2, fy, hz0 + 5, "jade_cong");
        PalaceBuilder.putPot(bp, cx + 2, fy, hz0 + 5, "lacquer_tray");
        PalaceBuilder.putPot(bp, cx, fy, hz0 + 5, "white_pottery_dou");
        PalaceBuilder.putPot(bp, cx, fy, hz0 + 7, "cinnabar_layer");
        PalaceBuilder.putPot(bp, x1 - 2, fy, hz1 - 1, "storage_pot");
        PalaceBuilder.putPot(bp, x0 + 2, fy, hz1 - 1, "pottery_basin");
    }

    /** Walled elite residence: enclosure, gatehouse, main hall, processional path and planted beds. */
    private static void eliteCompound(XiaBlueprint bp, int x0, int x1, int z0, int z1, int cx,
                                      int halfW, boolean rich) {
        // enclosure wall thickness 2, height 4
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean band = x <= x0 + 1 || x >= x1 - 1 || z <= z0 + 1 || z >= z1 - 1;
                if (!band) continue;
                bp.put(x, 1, z, FORMWORK);
                for (int y = 2; y <= 4; y++) bp.put(x, y, z, RAMMED);
            }
        }
        XiaBuildUtil.groundFlat(bp, x0 + 2, x1 - 2, z0 + 2, z1 - 2, 0, RAMMED);
        gatehouse(bp, cx, z1 - 2);
        int hz0 = z0 + 9, hz1 = z0 + 21;
        hallBuilding(bp, cx, halfW, hz0, hz1, rich);
        // path from the hall stairs through the gatehouse
        XiaBuildUtil.groundFlat(bp, cx - 1, cx + 1, hz0 + 2, z1 - 2, 0, ROAD);
        plantedBed(bp, cx - 13, cx - 5, z0 + 26, z0 + 27);
        plantedBed(bp, cx + 5, cx + 13, z0 + 26, z0 + 27);
        PalaceBuilder.putPot(bp, cx - 16, 1, z0 + 29, "storage_pot");
        PalaceBuilder.putPot(bp, cx + 16, 1, z0 + 29, "storage_pot");
        PalaceBuilder.putPot(bp, cx - 20, 1, z0 + 27, "quern");
        PalaceBuilder.putPot(bp, cx + 20, 1, z0 + 27, "stone_mortar");
        PalaceBuilder.putPot(bp, cx - 16, 1, z0 + 31, "drying_rack");
        PalaceBuilder.putPot(bp, cx + 16, 1, z0 + 31, "grass_basket");
    }

    private static void plantedBed(XiaBlueprint bp, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                bp.put(x, 0, z, XiaKeys.GRASS);
                if (edge) {
                    bp.put(x, 1, z, XiaKeys.slab("rammed_earth_slab", "bottom"));
                } else {
                    double r = XiaCapitalLayout.rnd(x, z, 88);
                    if (r > 0.78) bp.put(x, 1, z, XiaKeys.SHORT_GRASS);
                    else if (r > 0.70) bp.put(x, 1, z, XiaKeys.DANDELION);
                    else if (r > 0.64) bp.put(x, 1, z, XiaKeys.CORNFLOWER);
                }
            }
        }
    }

    /** Open timber shed / pavilion with posts, top plates and a hip roof without low eave fringe. */
    private static void openShed(XiaBlueprint bp, int x0, int x1, int z0, int z1, int postH) {
        bp.airBox(x0 + 1, 1, z0 + 1, x1 - 1, 24, z1 - 1);
        int wd = x1 - x0, dd = z1 - z0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                if (!edge) continue;
                boolean post = (x == x0 || x == x1) && (z == z0 || z == z1);
                if (wd >= 12 && (z == z0 || z == z1) && (x == x0 + 4 || x == x1 - 4)) post = true;
                if (dd >= 12 && (x == x0 || x == x1) && (z == z0 + 4 || z == z1 - 4)) post = true;
                if (post) {
                    for (int y = 1; y <= postH; y++) bp.put(x, y, z, DARK_Y);
                }
            }
        }
        XiaBuildUtil.fill(bp, x0, postH, z0, x1, postH, z0, DARK_X);
        XiaBuildUtil.fill(bp, x0, postH, z1, x1, postH, z1, DARK_X);
        XiaBuildUtil.fill(bp, x0, postH, z0 + 1, x0, postH, z1 - 1, DARK_Z);
        XiaBuildUtil.fill(bp, x1, postH, z0 + 1, x1, postH, z1 - 1, DARK_Z);
        XiaRoofBuilder.hipRoof(bp, x0 - 2, x1 + 2, z0 - 2, z1 + 2, postH, true, false);
    }

    private static void bcClear(XiaBlueprint bp, int x0, int y0, int z0, int x1, int y1, int z1) {
        bp.airBox(x0, y0, z0, x1, y1, z1);
    }

    private static void smallWell(XiaBlueprint bp, int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = cx + dx, z = cz + dz;
                if (dx == 0 && dz == 0) {
                    bp.air(x, 1, z);
                    bp.put(x, 0, z, WELL_CASING);
                    bp.put(x, -1, z, WELL_CASING);
                    bp.put(x, -2, z, WELL_CASING);
                    bp.put(x, -3, z, XiaKeys.WATER);
                } else {
                    bp.put(x, 1, z, WELL_PAVING);
                    bp.put(x, 0, z, RAMMED);
                }
            }
        }
    }

    private static void oakTree(XiaBlueprint bp, int x, int z, int salt) {
        int trunk = 5 + XiaCapitalLayout.randInt(x, z, salt, 2);
        boolean birch = XiaCapitalLayout.randInt(x, z, salt + 3, 4) == 0;
        if (birch) XiaBuildUtil.oak(bp, x, z, 0, trunk, salt, "birch_log", "birch_leaves");
        else XiaBuildUtil.oak(bp, x, z, 0, trunk, salt, "oak_log", "oak_leaves");
    }

    // ================================================================== noble & official quarters

    private static void buildNobleDistrict(XiaBlueprint bp) {
        int[] zs = {-176, -131, -86, -41};
        for (int z0 : zs) {
            eliteCompound(bp, 82, 140, z0, z0 + 39, 111, 19, true);
        }
    }

    private static void buildOfficialDistrict(XiaBlueprint bp) {
        int[] zs = {-176, -131, -86};
        for (int z0 : zs) {
            eliteCompound(bp, -234, -146, z0, z0 + 39, -190, 23, true);
        }
    }

    // ================================================================== market

    private static void buildMarket(XiaBlueprint bp) {
        XiaBuildUtil.groundFlat(bp, -232, -148, -32, 44, 0, RAMMED);
        XiaBuildUtil.groundFlat(bp, -232, -148, -2, 2, 0, ROAD);
        XiaBuildUtil.groundFlat(bp, -192, -188, -32, 44, 0, ROAD);
        int[] xs = {-218, -163};
        int[] zs = {-27, -14, 13, 27, 39};
        int idx = 0;
        for (int z : zs) {
            for (int x : xs) {
                marketStall(bp, x, z, idx);
                idx++;
            }
        }
        smallWell(bp, -182, 39);
        // storage jars and racks along the plaza edges
        PalaceBuilder.putPot(bp, -230, 1, -29, "storage_pot");
        PalaceBuilder.putPot(bp, -230, 1, -28, "storage_pot");
        PalaceBuilder.putPot(bp, -229, 1, 41, "pottery_basin");
        PalaceBuilder.putPot(bp, -150, 1, 41, "storage_pot");
        PalaceBuilder.putPot(bp, -150, 1, 9, "drying_rack");
        PalaceBuilder.putPot(bp, -150, 1, 12, "grass_basket");
        PalaceBuilder.putPot(bp, -150, 1, -9, "quern");
        PalaceBuilder.putPot(bp, -150, 1, -12, "stone_mortar");
    }

    private static void marketStall(XiaBlueprint bp, int cx, int cz, int type) {
        openShed(bp, cx - 4, cx + 4, cz - 2, cz + 2, 3);
        XiaBuildUtil.fill(bp, cx - 3, 1, cz - 1, cx + 3, 1, cz - 1, RAMMED);
        String a, b, c;
        switch (type % 5) {
            case 0 -> { a = "pottery_li"; b = "pottery_dou"; c = "pottery_basin"; }
            case 1 -> { a = "grass_basket"; b = "storage_pot"; c = "pottery_dou"; }
            case 2 -> { a = "bronze_jue"; b = "bronze_ding"; c = "bronze_jue"; }
            case 3 -> { a = "white_pottery_dou"; b = "lacquer_tray"; c = "grass_basket"; }
            default -> { a = "pottery_li"; b = "storage_pot"; c = "pottery_basin"; }
        }
        PalaceBuilder.putPot(bp, cx - 2, 2, cz - 1, a);
        PalaceBuilder.putPot(bp, cx, 2, cz - 1, b);
        PalaceBuilder.putPot(bp, cx + 2, 2, cz - 1, c);
        PalaceBuilder.putMat(bp, cx - 2, 1, cz + 1);
        PalaceBuilder.putMat(bp, cx + 2, 1, cz + 1);
        PalaceBuilder.putPot(bp, cx - 3, 1, cz + 1, type % 5 == 1 ? "pottery_basin" : "grass_basket");
    }

    // ================================================================== noble park

    private static void buildPark(XiaBlueprint bp) {
        // central path north-south
        for (int z = 5; z <= 58; z++) {
            for (int x = 125; x <= 129; x++) {
                bp.put(x, 0, z, (x == 125 || x == 129) ? RAMMED : ROAD);
            }
        }
        XiaBuildUtil.groundFlat(bp, 116, 125, 36, 38, 0, ROAD);
        XiaTerrain.pond(bp, 100, 36, 13, 9, 0);
        // open pavilion over the path, flanked by mats and vessels
        openShed(bp, 122, 132, 34, 42, 4);
        for (int z = 35; z <= 41; z += 2) {
            PalaceBuilder.putMat(bp, 124, 1, z);
            PalaceBuilder.putMat(bp, 130, 1, z);
        }
        PalaceBuilder.putPot(bp, 123, 1, 35, "storage_pot");
        PalaceBuilder.putPot(bp, 123, 1, 41, "white_pottery_dou");
        PalaceBuilder.putPot(bp, 131, 1, 35, "bronze_jue");
        PalaceBuilder.putPot(bp, 131, 1, 41, "lacquer_tray");
        // shade trees around pond and lawns
        int[][] trees = {{86, 7}, {136, 7}, {98, 10}, {114, 8}, {136, 20}, {86, 20}, {86, 55},
                {118, 55}, {136, 55}, {120, 50}, {120, 22}};
        int i = 0;
        for (int[] t : trees) oakTree(bp, t[0], t[1], 300 + i++);
    }

    // ================================================================== craft quarter

    private static void buildCraftQuarter(XiaBlueprint bp) {
        int x0 = -56, x1 = 58, z0 = 72, z1 = 155;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                if (!edge) continue;
                bp.put(x, 1, z, FORMWORK);
                bp.put(x, 2, z, RAMMED);
                bp.put(x, 3, z, RAMMED);
            }
        }
        XiaBuildUtil.groundFlat(bp, x0 + 1, x1 - 1, z0 + 1, z1 - 1, 0, RAMMED);
        // central north-south street and cross street
        XiaBuildUtil.groundFlat(bp, -2, 2, z0, z1, 0, ROAD);
        XiaBuildUtil.groundFlat(bp, -53, 55, 111, 115, 0, ROAD);
        // short spurs into the four workshop yards
        XiaBuildUtil.groundFlat(bp, -8, -2, 91, 93, 0, ROAD);
        XiaBuildUtil.groundFlat(bp, 2, 8, 91, 93, 0, ROAD);
        XiaBuildUtil.groundFlat(bp, -8, -2, 133, 135, 0, ROAD);
        XiaBuildUtil.groundFlat(bp, 2, 8, 133, 135, 0, ROAD);
        // north gatehouse
        gatehouse(bp, 0, 76);
        // south simple gateway with timber jambs and lintel
        for (int x = -2; x <= 2; x++) {
            bp.air(x, 1, z1);
            bp.air(x, 2, z1);
        }
        for (int y = 1; y <= 3; y++) {
            bp.put(-3, y, z1, DARK_Y);
            bp.put(3, y, z1, DARK_Y);
        }
        craftPottery(bp);
        craftBronze(bp);
        craftStone(bp);
        craftTextile(bp);
        // jars lining the central street
        PalaceBuilder.putPot(bp, -4, 1, 84, "storage_pot");
        PalaceBuilder.putPot(bp, 4, 1, 86, "pottery_basin");
        PalaceBuilder.putPot(bp, -4, 1, 104, "storage_pot");
        PalaceBuilder.putPot(bp, 4, 1, 106, "grass_basket");
        PalaceBuilder.putPot(bp, -4, 1, 124, "storage_pot");
        PalaceBuilder.putPot(bp, 4, 1, 126, "storage_pot");
        PalaceBuilder.putPot(bp, -4, 1, 144, "pottery_basin");
        PalaceBuilder.putPot(bp, 4, 1, 144, "storage_pot");
    }

    private static void craftPottery(XiaBlueprint bp) {
        openShed(bp, -40, -28, 82, 94, 3);
        PalaceBuilder.putPot(bp, -35, 1, 88, "pottery_wheel");
        PalaceBuilder.putPot(bp, -32, 1, 90, "pottery_wheel");
        PalaceBuilder.putPot(bp, -38, 1, 84, "drying_rack");
        PalaceBuilder.putPot(bp, -30, 1, 84, "drying_rack");
        PalaceBuilder.putPot(bp, -38, 1, 92, "storage_pot");
        PalaceBuilder.putPot(bp, -29, 1, 92, "pottery_basin");
        PalaceBuilder.putPot(bp, -36, 1, 86, "pottery_litter");
        // three open pit kilns with ash piles
        int[][] kilns = {{-18, 88}, {-14, 84}, {-16, 98}};
        for (int[] k : kilns) {
            bp.put(k[0], 1, k[1], XiaKeys.st("pit_kiln"));
            bp.put(k[0] + 1, 1, k[1], XiaKeys.st("kiln_ash_pile"));
            bp.put(k[0], 1, k[1] + 1, XiaKeys.st("ash_litter"));
        }
        // raw clay heaps
        bp.put(-22, 1, 84, "minecraft:clay");
        bp.put(-23, 1, 84, "minecraft:clay");
        bp.put(-22, 1, 85, "minecraft:clay");
        // drying shelves of finished pottery
        String[] row = {"pottery_dou", "pottery_basin", "white_pottery_dou", "pottery_li"};
        int i = 0;
        for (int x = -46; x <= -24; x += 2) {
            PalaceBuilder.putPot(bp, x, 1, 106, row[i % row.length]);
            i++;
        }
        PalaceBuilder.putPot(bp, -48, 1, 80, "storage_pot");
        PalaceBuilder.putPot(bp, -46, 1, 80, "storage_pot");
        PalaceBuilder.putPot(bp, -44, 1, 80, "storage_pot");
        PalaceBuilder.putPot(bp, -44, 1, 100, "drying_rack");
        PalaceBuilder.putPot(bp, -42, 1, 100, "drying_rack");
    }

    private static void craftBronze(XiaBlueprint bp) {
        openShed(bp, 14, 28, 82, 94, 3);
        PalaceBuilder.putPot(bp, 20, 1, 88, "crucible");
        PalaceBuilder.putPot(bp, 24, 1, 88, "charcoal_ring");
        PalaceBuilder.putPot(bp, 18, 1, 86, "pottery_mold");
        PalaceBuilder.putPot(bp, 16, 1, 90, "bronze_slag_pile");
        PalaceBuilder.putPot(bp, 26, 1, 86, "bronze_slag_pile");
        PalaceBuilder.putPot(bp, 22, 1, 84, "turquoise_blank_pile");
        PalaceBuilder.putPot(bp, 23, 1, 84, "turquoise_raw_pile");
        PalaceBuilder.putPot(bp, 24, 1, 91, "bronze_ding");
        PalaceBuilder.putPot(bp, 20, 1, 86, "cast_mold");
        // open casting yard
        bp.put(36, 1, 84, XiaKeys.st("charcoal_ring"));
        bp.put(37, 1, 84, XiaKeys.st("charcoal_ring"));
        bp.put(36, 1, 85, XiaKeys.st("ash_litter"));
        PalaceBuilder.putPot(bp, 42, 1, 88, "crucible");
        PalaceBuilder.putPot(bp, 40, 1, 90, "bronze_slag_pile");
        PalaceBuilder.putPot(bp, 38, 1, 98, "bronze_slag_pile");
        PalaceBuilder.putPot(bp, 34, 1, 96, "cast_mold");
        PalaceBuilder.putPot(bp, 44, 1, 84, "turquoise_raw_pile");
        PalaceBuilder.putPot(bp, 46, 1, 84, "turquoise_blank_pile");
        for (int x = 32; x <= 46; x += 3) {
            PalaceBuilder.putPot(bp, x, 1, 80, (x % 2 == 0) ? "storage_pot" : "pottery_basin");
        }
        PalaceBuilder.putPot(bp, 46, 1, 92, "bronze_ding");
        PalaceBuilder.putPot(bp, 48, 1, 92, "bronze_jue");
        PalaceBuilder.putPot(bp, 47, 1, 94, "bronze_jue");
        PalaceBuilder.putPot(bp, 36, 1, 102, "pottery_mold");
        PalaceBuilder.putPot(bp, 32, 1, 102, "pottery_basin");
    }

    private static void craftStone(XiaBlueprint bp) {
        openShed(bp, -40, -28, 122, 134, 3);
        PalaceBuilder.putPot(bp, -36, 1, 128, "stone_mortar");
        PalaceBuilder.putPot(bp, -33, 1, 128, "quern");
        PalaceBuilder.putPot(bp, -30, 1, 126, "grindstone");
        PalaceBuilder.putPot(bp, -37, 1, 124, "grass_basket");
        PalaceBuilder.putPot(bp, -30, 1, 124, "grass_basket");
        PalaceBuilder.putPot(bp, -37, 1, 132, "storage_pot");
        PalaceBuilder.putPot(bp, -30, 1, 132, "pottery_basin");
        PalaceBuilder.putMat(bp, -34, 1, 124);
        // bone/stone working yard
        PalaceBuilder.putPot(bp, -20, 1, 130, "stone_mortar");
        PalaceBuilder.putPot(bp, -18, 1, 126, "quern");
        PalaceBuilder.putPot(bp, -22, 1, 126, "grindstone");
        PalaceBuilder.putPot(bp, -16, 1, 138, "grass_basket");
        PalaceBuilder.putPot(bp, -15, 1, 138, "grass_basket");
        PalaceBuilder.putPot(bp, -24, 1, 144, "carpentry_stump");
        PalaceBuilder.putPot(bp, -26, 1, 144, "carpentry_stump");
        PalaceBuilder.putPot(bp, -32, 1, 142, "wood_trough");
        PalaceBuilder.putPot(bp, -30, 1, 142, "wood_trough");
        PalaceBuilder.putPot(bp, -44, 1, 140, "drying_rack");
        for (int x = -48; x <= -12; x += 4) {
            PalaceBuilder.putPot(bp, x, 1, 120, "storage_pot");
        }
        PalaceBuilder.putPot(bp, -44, 1, 148, "pottery_basin");
        PalaceBuilder.putPot(bp, -30, 1, 148, "ash_litter");
        PalaceBuilder.putPot(bp, -24, 1, 148, "pottery_litter");
    }

    private static void craftTextile(XiaBlueprint bp) {
        openShed(bp, 14, 28, 122, 134, 3);
        PalaceBuilder.putPot(bp, 18, 1, 128, "loom_placeholder");
        PalaceBuilder.putPot(bp, 22, 1, 128, "loom_placeholder");
        PalaceBuilder.putPot(bp, 26, 1, 128, "loom_placeholder");
        PalaceBuilder.putMat(bp, 20, 1, 124);
        PalaceBuilder.putMat(bp, 24, 1, 124);
        PalaceBuilder.putPot(bp, 17, 1, 132, "storage_pot");
        PalaceBuilder.putPot(bp, 27, 1, 132, "storage_pot");
        PalaceBuilder.putPot(bp, 25, 1, 132, "grass_basket");
        PalaceBuilder.putPot(bp, 16, 1, 124, "loom_placeholder");
        // drying frames and vats in the open yard
        PalaceBuilder.putPot(bp, 34, 1, 124, "drying_rack");
        PalaceBuilder.putPot(bp, 35, 1, 124, "drying_rack");
        PalaceBuilder.putPot(bp, 42, 1, 124, "drying_rack");
        PalaceBuilder.putPot(bp, 43, 1, 124, "drying_rack");
        PalaceBuilder.putPot(bp, 38, 1, 132, "storage_pot");
        PalaceBuilder.putPot(bp, 40, 1, 132, "storage_pot");
        PalaceBuilder.putPot(bp, 46, 1, 126, "hide_frame");
        PalaceBuilder.putPot(bp, 48, 1, 130, "hide_frame");
        PalaceBuilder.putPot(bp, 50, 1, 130, "tannery_vat");
        PalaceBuilder.putPot(bp, 48, 1, 134, "tannery_vat");
        PalaceBuilder.putPot(bp, 40, 1, 140, "woven_awning");
        PalaceBuilder.putPot(bp, 41, 1, 140, "woven_awning");
        PalaceBuilder.putPot(bp, 36, 1, 140, "pottery_basin");
        PalaceBuilder.putPot(bp, 34, 1, 140, "pottery_basin");
        PalaceBuilder.putPot(bp, 30, 1, 144, "straw_mat");
        PalaceBuilder.putPot(bp, 32, 1, 144, "straw_mat");
    }

    // ================================================================== commoner quarter

    private static void buildCommoner(XiaBlueprint bp) {
        int[] lanes = {82, 114, 146};
        for (int z : lanes) {
            XiaBuildUtil.groundFlat(bp, -234, -146, z, z + 2, 0, ROAD);
            XiaBuildUtil.groundFlat(bp, -132, -79, z, z + 2, 0, ROAD);
        }
        // Row A (z 74..80, w15 d7)
        cottage(bp, -221, 74, 15, 7, false, 0);
        cottage(bp, -190, 74, 15, 7, true, 1);
        cottage(bp, -159, 74, 15, 7, false, 2);
        cottage(bp, -118, 74, 15, 7, true, 1);
        cottage(bp, -93, 74, 15, 7, false, 0);
        // Row B (z 88..96, w17 d9) with yards behind
        int[] bxw = {-222, -190, -158};
        for (int i = 0; i < bxw.length; i++) {
            cottage(bp, bxw[i], 88, 17, 9, false, i);
            yardItems(bp, bxw[i], 98, i);
        }
        int[] bxe = {-118, -93};
        for (int i = 0; i < bxe.length; i++) {
            cottage(bp, bxe[i], 88, 17, 9, false, i + 1);
            yardItems(bp, bxe[i], 98, i + 1);
        }
        // Row C west only (z 121..131, w17 d11); east is the neighborhood pond garden
        int[] cxw = {-222, -190, -158};
        for (int i = 0; i < cxw.length; i++) {
            cottage(bp, cxw[i], 121, 17, 11, (i == 1), i + 2);
            yardItems(bp, cxw[i], 133, i + 2);
        }
        // Row D (z 155..165, w19 d11) with long yards
        int[] dxw = {-220, -190, -160};
        for (int i = 0; i < dxw.length; i++) {
            cottage(bp, dxw[i], 155, 19, 11, false, i);
            yardItems(bp, dxw[i], 167, i);
        }
        int[] dxe = {-118, -92};
        for (int i = 0; i < dxe.length; i++) {
            cottage(bp, dxe[i], 155, 19, 11, false, i + 1);
            yardItems(bp, dxe[i], 167, i + 1);
        }
        // wells
        smallWell(bp, -190, 104);
        smallWell(bp, -105, 171);
        // neighborhood pond garden in sector E, row C band
        XiaBuildUtil.groundFlat(bp, -106, -104, 117, 121, 0, ROAD);
        XiaTerrain.pond(bp, -105, 131, 13, 8, 0);
        int[][] trees = {{-128, 121}, {-82, 141}, {-127, 143}, {-83, 120}, {-110, 120},
                {-100, 120}, {-128, 138}, {-84, 126}};
        int ti = 0;
        for (int[] t : trees) oakTree(bp, t[0], t[1], 400 + ti++);
    }

    private static void cottage(XiaBlueprint bp, int cx, int z0, int w, int d, boolean pit, int variant) {
        int x0 = cx - w / 2, x1 = cx + w / 2, z1 = z0 + d - 1;
        int wallBot = pit ? -1 : 1, wallTop = pit ? 3 : 4;
        int floorY = pit ? -1 : 0;
        int standY = floorY + 1;
        XiaBuildUtil.airBox(bp, x0, wallBot, z0, x1, 24, z1);
        XiaBuildUtil.fill(bp, x0 + 1, floorY, z0 + 1, x1 - 1, floorY, z1 - 1, RAMMED);
        String wattle = XiaKeys.wattle(true, true, true, true);
        for (int y = wallBot; y <= wallTop; y++) {
            String key = (y == wallBot) ? FORMWORK : wattle;
            XiaBuildUtil.wallOutline(bp, x0, x1, z0, z1, y, y, key);
        }
        // south doorway
        int doorBottom = pit ? 0 : 1;
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int y = doorBottom; y <= doorBottom + 2; y++) bp.air(x, y, z1);
            if (pit) bp.put(x, floorY, z1, RAMMED);
        }
        // side lattice windows
        int wy = pit ? 2 : 3;
        int[] wz = {z0 + 2, z1 - 2};
        for (int z : wz) {
            bp.put(x0, wy, z, XiaKeys.lattice(XiaDir.WEST));
            bp.put(x1, wy, z, XiaKeys.lattice(XiaDir.EAST));
        }
        // compact roof sitting flush on the wall plates
        XiaRoofBuilder.hipRoof(bp, x0, x1, z0, z1, pit ? 4 : 5);
        // interior
        for (int z = z0 + 2; z <= z1 - 2; z += 2) {
            PalaceBuilder.putMat(bp, x0 + 1, standY, z);
            PalaceBuilder.putMat(bp, x1 - 1, standY, z);
        }
        PalaceBuilder.putPot(bp, x0 + 1, standY, z0 + 1, "storage_pot");
        String sidePot = switch (variant % 3) {
            case 0 -> "pottery_li";
            case 1 -> "pottery_dou";
            default -> "white_pottery_dou";
        };
        PalaceBuilder.putPot(bp, x1 - 1, standY, z0 + 1, sidePot);
        String centerItem = switch (variant % 3) {
            case 0 -> "drying_rack";
            case 1 -> "loom_placeholder";
            default -> "pottery_wheel";
        };
        PalaceBuilder.putPot(bp, cx, standY, z0 + 1, centerItem);
        if ((variant & 1) == 0) PalaceBuilder.putPot(bp, cx, standY, z0 + 2, "charcoal_ring");
        else PalaceBuilder.putPot(bp, cx, standY, z0 + 2, "ash_litter");
        PalaceBuilder.putPot(bp, x1 - 1, standY, z1 - 1, "pottery_basin");
    }

    private static void yardItems(XiaBlueprint bp, int cx, int zStart, int variant) {
        PalaceBuilder.putPot(bp, cx - 5, 1, zStart, "drying_rack");
        PalaceBuilder.putPot(bp, cx + 5, 1, zStart, "storage_pot");
        PalaceBuilder.putPot(bp, cx + 7, 1, zStart + 1, "pottery_basin");
        PalaceBuilder.putPot(bp, cx - 4, 1, zStart + 3, (variant & 1) == 0 ? "quern" : "stone_mortar");
        PalaceBuilder.putPot(bp, cx + 3, 1, zStart + 4, "grass_basket");
        if ((variant % 3) == 0) PalaceBuilder.putPot(bp, cx - 7, 1, zStart + 1, "pottery_li");
    }

    // ================================================================== farmland

    private static void buildFarmland(XiaBlueprint bp) {
        // farm lanes between the plots
        XiaBuildUtil.groundFlat(bp, 99, 103, 68, 183, 0, ROAD);
        XiaBuildUtil.groundFlat(bp, 66, 136, 105, 109, 0, ROAD);
        XiaBuildUtil.groundFlat(bp, 66, 136, 143, 147, 0, ROAD);
        // six eastern plots
        field(bp, 66, 98, 72, 104, 0);
        field(bp, 104, 136, 72, 104, 1);
        field(bp, 66, 98, 110, 142, 2);
        field(bp, 104, 136, 110, 142, 0);
        field(bp, 66, 98, 148, 172, 1);
        field(bp, 104, 136, 148, 172, 2);
        // two southern strip plots below the craft quarter
        field(bp, -52, -8, 165, 183, 0);
        field(bp, 8, 52, 165, 183, 2);
        // threshing shed and yard at the southern edge of the eastern fields
        XiaBuildUtil.groundFlat(bp, 108, 120, 175, 181, 0, RAMMED);
        openShed(bp, 108, 120, 175, 181, 3);
        PalaceBuilder.putPot(bp, 112, 1, 178, "drying_rack");
        PalaceBuilder.putPot(bp, 116, 1, 178, "drying_rack");
        PalaceBuilder.putPot(bp, 111, 1, 176, "grass_basket");
        PalaceBuilder.putPot(bp, 117, 1, 176, "grass_basket");
        PalaceBuilder.putPot(bp, 109, 1, 180, "storage_pot");
        PalaceBuilder.putPot(bp, 119, 1, 180, "storage_pot");
        PalaceBuilder.putPot(bp, 124, 1, 178, "drying_rack");
        PalaceBuilder.putPot(bp, 126, 1, 178, "storage_pot");
        // sheltered field trees along the eastern margin
        int[][] trees = {{139, 84}, {139, 118}, {139, 156}, {62, 92}, {62, 128}, {-60, 176}, {58, 174}};
        int ti = 0;
        for (int[] t : trees) oakTree(bp, t[0], t[1], 500 + ti++);
    }

    private static void field(XiaBlueprint bp, int x0, int x1, int z0, int z1, int kind) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                bp.put(x, 0, z, "minecraft:farmland[moisture=0]");
                int rel = z - z0;
                if (rel % 3 == 0) {
                    bp.put(x, 1, z, XiaKeys.modProps("field_ridge", "shape=straight", "facing=east"));
                } else {
                    String crop = CROPS[Math.floorMod(kind + Math.floorDiv(x, 11), CROPS.length)];
                    if (crop.equals("soybean_crop") && ((x + z) & 3) == 0) {
                        // occasional gaps keep the rows from looking machine-printed
                        continue;
                    }
                    int age = ((x * 3 + z * 5 + kind) & 3) == 0 ? 6 : 7;
                    bp.put(x, 1, z, XiaKeys.modProps(crop, "age=" + age));
                }
            }
        }
    }

    // ================================================================== ritual precinct

    private static void buildRitual(XiaBlueprint bp) {
        int x0 = -120, x1 = 60, z0 = -262, z1 = -205, cx = -30;
        // enclosure wall thickness 2, height 4
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean band = x <= x0 + 1 || x >= x1 - 1 || z <= z0 + 1 || z >= z1 - 1;
                if (!band) continue;
                bp.put(x, 1, z, FORMWORK);
                for (int y = 2; y <= 4; y++) bp.put(x, y, z, RAMMED);
            }
        }
        XiaBuildUtil.groundFlat(bp, x0 + 2, x1 - 2, z0 + 2, z1 - 2, 0, RAMMED);
        // processional path from gate to altar
        XiaBuildUtil.groundFlat(bp, -31, -29, -225, -212, 0, ROAD);
        gatehouse(bp, cx, -207);
        // three-tier open-air altar
        altarTier(bp, -42, -18, -250, -226, 1);
        altarTier(bp, -38, -22, -246, -230, 2);
        altarTier(bp, -34, -26, -242, -234, 3);
        PalaceBuilder.putPot(bp, -30, 4, -241, "bronze_ding");
        PalaceBuilder.putPot(bp, -32, 4, -241, "white_pottery_dou");
        PalaceBuilder.putPot(bp, -28, 4, -241, "white_pottery_dou");
        PalaceBuilder.putPot(bp, -32, 4, -238, "bronze_jue");
        PalaceBuilder.putPot(bp, -28, 4, -238, "bronze_jue");
        PalaceBuilder.putPot(bp, -30, 4, -238, "charcoal_ring");
        PalaceBuilder.putPot(bp, -30, 4, -236, "jade_cong");
        PalaceBuilder.putPot(bp, -32, 4, -236, "lacquer_tray");
        PalaceBuilder.putPot(bp, -28, 4, -236, "cinnabar_layer");
        // flanking shrine halls
        hallBuilding(bp, -89, 17, -228, -214, true);
        hallBuilding(bp, 29, 17, -228, -214, true);
        // eight offering pits around the court
        int[][] pits = {{-58, -220}, {-58, -212}, {-2, -220}, {-2, -212},
                {-60, -255}, {-60, -247}, {-2, -255}, {-2, -247}};
        for (int i = 0; i < pits.length; i++) {
            offeringPit(bp, pits[i][0], pits[i][1], i % 4);
        }
        // sacred trees in the northern corners
        int[][] trees = {{-115, -256}, {55, -256}, {-115, -236}, {55, -236}};
        int ti = 0;
        for (int[] t : trees) oakTree(bp, t[0], t[1], 600 + ti++);
    }

    private static void altarTier(XiaBlueprint bp, int x0, int x1, int z0, int z1, int topY) {
        XiaBuildUtil.fill(bp, x0, 1, z0, x1, topY, z1, RAMMED);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (x == x0 || x == x1 || z == z0 || z == z1) bp.put(x, topY, z, FORMWORK);
            }
        }
    }

    private static void offeringPit(XiaBlueprint bp, int cx, int cz, int type) {
        // decorative flanged rim at courtyard level
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx, z = cz + dz;
                boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (rim) bp.put(x, 0, z, FORMWORK);
                else {
                    bp.air(x, 1, z);
                    bp.air(x, 2, z);
                    bp.air(x, 0, z);
                }
            }
        }
        XiaBuildUtil.fill(bp, cx - 1, -1, cz - 1, cx + 1, -1, cz + 1, RAMMED);
        switch (type) {
            case 0 -> {
                PalaceBuilder.putPot(bp, cx, 0, cz, "pottery_dou");
                PalaceBuilder.putPot(bp, cx - 1, 0, cz, "pottery_li");
                PalaceBuilder.putPot(bp, cx + 1, 0, cz, "pottery_basin");
                PalaceBuilder.putPot(bp, cx, 0, cz - 1, "white_pottery_dou");
                PalaceBuilder.putPot(bp, cx, 0, cz + 1, "pottery_dou");
            }
            case 1 -> {
                PalaceBuilder.putPot(bp, cx, 0, cz, "jade_cong");
                PalaceBuilder.putPot(bp, cx - 1, 0, cz, "cinnabar_layer");
                PalaceBuilder.putPot(bp, cx + 1, 0, cz, "lacquer_tray");
                PalaceBuilder.putPot(bp, cx, 0, cz - 1, "cinnabar_layer");
                PalaceBuilder.putPot(bp, cx, 0, cz + 1, "white_pottery_dou");
            }
            case 2 -> {
                PalaceBuilder.putPot(bp, cx, 0, cz, "bronze_ding");
                PalaceBuilder.putPot(bp, cx - 1, 0, cz, "bronze_jue");
                PalaceBuilder.putPot(bp, cx + 1, 0, cz, "bronze_jue");
                PalaceBuilder.putPot(bp, cx, 0, cz + 1, "charcoal_ring");
            }
            default -> {
                PalaceBuilder.putPot(bp, cx, 0, cz, "charcoal_ring");
                PalaceBuilder.putPot(bp, cx - 1, 0, cz, "ash_litter");
                PalaceBuilder.putPot(bp, cx + 1, 0, cz, "ash_litter");
                PalaceBuilder.putPot(bp, cx, 0, cz - 1, "pottery_litter");
                PalaceBuilder.putPot(bp, cx, 0, cz + 1, "ash_litter");
            }
        }
    }

    // ================================================================== royal cemetery

    private static void buildCemetery(XiaBlueprint bp) {
        int x0 = -232, x1 = -142, z0 = -268, z1 = -204, cx = -187;
        // low enclosure wall
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                if (!edge) continue;
                bp.put(x, 1, z, FORMWORK);
                bp.put(x, 2, z, RAMMED);
            }
        }
        gatehouse(bp, cx, -206);
        // path from gatehouse to the tomb precinct
        XiaBuildUtil.groundFlat(bp, -188, -186, -229, -210, 0, ROAD);
        // paved tomb precinct
        XiaBuildUtil.groundFlat(bp, -205, -169, -260, -230, 0, RAMMED);
        for (int x = -205; x <= -169; x++) {
            bp.put(x, 0, -260, FORMWORK);
            bp.put(x, 0, -230, FORMWORK);
        }
        for (int z = -260; z <= -230; z++) {
            bp.put(-205, 0, z, FORMWORK);
            bp.put(-169, 0, z, FORMWORK);
        }
        // royal shaft tomb
        int px0 = -200, px1 = -174, pz0 = -255, pz1 = -235;
        bp.airBox(px0, -2, pz0, px1, 8, pz1);
        XiaBuildUtil.fill(bp, px0, -3, pz0, px1, -3, pz1, RAMMED);
        // lined shaft walls at the outer ring of the pit
        for (int y = -2; y <= 0; y++) {
            String key = (y == 0) ? FORMWORK : RAMMED;
            XiaBuildUtil.fill(bp, px0 - 1, y, pz0 - 1, px1 + 1, y, pz0 - 1, key);
            XiaBuildUtil.fill(bp, px0 - 1, y, pz1 + 1, px1 + 1, y, pz1 + 1, key);
            XiaBuildUtil.fill(bp, px0 - 1, y, pz0, px0 - 1, y, pz1, key);
            XiaBuildUtil.fill(bp, px1 + 1, y, pz0, px1 + 1, y, pz1, key);
        }
        // southern stair ramp down into the shaft
        for (int x = -190; x <= -184; x++) {
            bp.put(x, 0, -234, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
            bp.put(x, -2, -235, RAMMED);
            bp.put(x, -1, -235, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
            bp.put(x, -2, -236, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
        }
        // wooden burial platform and railing
        XiaBuildUtil.fill(bp, -194, -2, -247, -180, -2, -241, "minecraft:oak_planks");
        for (int y = -1; y <= 1; y++) {
            bp.put(-194, y, -247, DARK_Y);
            bp.put(-180, y, -247, DARK_Y);
            bp.put(-194, y, -241, DARK_Y);
            bp.put(-180, y, -241, DARK_Y);
        }
        XiaBuildUtil.fill(bp, -194, 1, -247, -180, 1, -247, DARK_X);
        XiaBuildUtil.fill(bp, -194, 1, -241, -180, 1, -241, DARK_X);
        XiaBuildUtil.fill(bp, -194, 1, -246, -194, 1, -242, DARK_Z);
        XiaBuildUtil.fill(bp, -180, 1, -246, -180, 1, -242, DARK_Z);
        // grave goods on the platform
        PalaceBuilder.putPot(bp, -187, -1, -244, "bronze_ding");
        PalaceBuilder.putPot(bp, -187, -1, -243, "jade_cong");
        PalaceBuilder.putPot(bp, -189, -1, -244, "lacquer_tray");
        PalaceBuilder.putPot(bp, -185, -1, -244, "white_pottery_dou");
        PalaceBuilder.putPot(bp, -190, -1, -243, "bronze_jue");
        PalaceBuilder.putPot(bp, -184, -1, -243, "bronze_jue");
        PalaceBuilder.putPot(bp, -187, -1, -242, "cinnabar_layer");
        PalaceBuilder.putPot(bp, -192, -1, -245, "pottery_basin");
        PalaceBuilder.putPot(bp, -182, -1, -245, "pottery_dou");
        // north niche shelf stocked with offering vessels
        XiaBuildUtil.fill(bp, -198, -2, -255, -176, -2, -255, "minecraft:oak_planks");
        int idx = 0;
        for (int x = -197; x <= -177; x += 2) {
            String item;
            if (x == -197 || x == -177) item = "storage_pot";
            else {
                switch (idx % 4) {
                    case 0 -> item = "pottery_li";
                    case 1 -> item = "pottery_dou";
                    case 2 -> item = "pottery_basin";
                    default -> item = "white_pottery_dou";
                }
            }
            PalaceBuilder.putPot(bp, x, -1, -255, item);
            idx++;
        }
        // processional path between gatehouse and precinct
        PalaceBuilder.putPot(bp, -191, 1, -226, "storage_pot");
        PalaceBuilder.putPot(bp, -183, 1, -226, "storage_pot");
        // medium elite mound tombs in two rows flanking the royal tomb
        int[] txs = {-219, -155};
        int[] tzs = {-258, -246, -234, -222};
        for (int i = 0; i < txs.length; i++) {
            for (int j = 0; j < tzs.length; j++) {
                moundTomb(bp, txs[i], tzs[j], ((i + j) & 1) == 0);
            }
        }
        // smaller graves in the south-west / south-east corners
        for (int x : new int[]{-221, -155}) {
            smallGrave(bp, x, -214);
            smallGrave(bp, x, -207);
        }
    }

    private static void moundTomb(XiaBlueprint bp, int cx, int cz, boolean rich) {
        XiaBuildUtil.fill(bp, cx - 4, 1, cz - 3, cx + 4, 1, cz + 3, RAMMED);
        XiaBuildUtil.fill(bp, cx - 3, 2, cz - 2, cx + 3, 2, cz + 2, RAMMED);
        XiaBuildUtil.fill(bp, cx - 2, 3, cz - 1, cx + 2, 3, cz + 1, XiaKeys.GRASS);
        bp.put(cx, 4, cz, DARK_Y);
        bp.put(cx, 5, cz, DARK_Y);
        // offering row south of the mound
        XiaBuildUtil.groundFlat(bp, cx - 2, cx + 2, cz + 4, cz + 4, 0, RAMMED);
        PalaceBuilder.putPot(bp, cx - 2, 1, cz + 4, "pottery_li");
        PalaceBuilder.putPot(bp, cx - 1, 1, cz + 4, "pottery_dou");
        PalaceBuilder.putPot(bp, cx, 1, cz + 4, rich ? "bronze_jue" : "white_pottery_dou");
        PalaceBuilder.putPot(bp, cx + 1, 1, cz + 4, "pottery_basin");
        PalaceBuilder.putPot(bp, cx + 2, 1, cz + 4, "pottery_li");
    }

    private static void smallGrave(XiaBlueprint bp, int cx, int cz) {
        XiaBuildUtil.fill(bp, cx - 2, 1, cz - 1, cx + 2, 1, cz + 1, RAMMED);
        XiaBuildUtil.fill(bp, cx - 1, 2, cz, cx + 1, 2, cz, XiaKeys.GRASS);
        bp.put(cx, 3, cz, DARK_Y);
        bp.put(cx, 4, cz, DARK_Y);
        XiaBuildUtil.groundFlat(bp, cx - 1, cx + 1, cz + 2, cz + 2, 0, RAMMED);
        PalaceBuilder.putPot(bp, cx - 1, 1, cz + 2, "pottery_li");
        PalaceBuilder.putPot(bp, cx, 1, cz + 2, "pottery_dou");
        PalaceBuilder.putPot(bp, cx + 1, 1, cz + 2, "pottery_li");
        if ((cx + cz) % 4 == 0) PalaceBuilder.putPot(bp, cx, 1, cz - 2, "pottery_basin");
    }

    // ================================================================== outskirts

    private static void decorateOutskirts(XiaBlueprint bp, int salt) {
        int step = 11;
        for (int gx = -272; gx <= 272; gx += step) {
            for (int gz = -272; gz <= 272; gz += step) {
                int jx = gx + XiaCapitalLayout.randInt(gx, gz, salt + 101, 7) - 3;
                int jz = gz + XiaCapitalLayout.randInt(gx, gz, salt + 102, 7) - 3;
                if (jx > -256 && jx < 160 && jz > -292 && jz < 206) continue;
                if (Math.max(Math.abs(jx), Math.abs(jz)) > 271) continue;
                if (XiaCapitalLayout.rnd(jx, jz, salt + 103) < 0.44) continue;
                int ground = XiaTerrain.height(jx, jz);
                if (ground <= 0 || !XiaKeys.GRASS.equals(bp.getKey(jx, ground, jz))) continue;
                oakTree(bp, jx, jz, 700 + gx * 3 + gz);
            }
        }
    }
}
