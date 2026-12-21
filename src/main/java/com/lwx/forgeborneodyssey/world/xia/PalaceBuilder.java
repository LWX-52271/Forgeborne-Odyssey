package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/**
 * 宫城（P1 重构）：
 *  - 外宫城墙、角楼、南大门、东西便门、宫巷；
 *  - 1 号宫殿：三级夯土台基 + 重檐庑殿主殿 + 前廊柱网 + 东西长庑 + 前庭；
 *  - 王寝后殿院（悬山/两坡顶）；
 *  - 2 号宗庙院（正殿、东西庑、祭祀坑）；
 *  - 4 号朝堂/宴飨院（正殿、东西庑、水井、灶储）。
 *
 * 施工纪律：所有地面/台基/墙体/柱网/门窗/室内陈设先完成，屋面最后铺设；
 * 屋面只通过 XiaArchKit.* 写入并登记 QA，任何地方都不允许在盖顶之后再 airBox。
 */
public final class PalaceBuilder {
    private PalaceBuilder() {}

    // 宫城外围
    private static final int WX0 = -126, WX1 = 66, WZ0 = -190, WZ1 = 50;
    private static final String F = XiaKeys.st("formwork_earth_wall");
    private static final String PALE = XiaKeys.st("pale_daub_wall");
    private static final String WATER = XiaKeys.WATER;
    private static final String WELL_PAVING = XiaKeys.st("well_paving");
    private static final String WELL_CASING = XiaKeys.st("well_casing");

    /** 兼容旧外城施工方：铺草席。 */
    public static void putMat(XiaBlueprint bp, int x, int y, int z) {
        XiaArchKit.putMat(bp, x, y, z);
    }

    /** 兼容旧外城施工方：放置器物/作坊方块。 */
    public static void putPot(XiaBlueprint bp, int x, int y, int z, String raw) {
        XiaArchKit.putPot(bp, x, y, z, raw);
    }

    public static void build(XiaBlueprint bp) {
        groundWorks(bp);
        PalacePerimeter.build(bp, WX0, WX1, WZ0, WZ1);
        buildPosterns(bp);
        buildNo1(bp);
        buildRearPalace(bp);
        buildNo2(bp);
        buildNo4(bp);
    }

    // ------------------------------------------------------------ small generic helpers

    private static void fill(XiaBlueprint bp, int x0, int y0, int z0, int x1, int y1, int z1, String key) {
        XiaArchKit.fill(bp, x0, y0, z0, x1, y1, z1, key);
    }

    private static void ringFill(XiaBlueprint bp, int x0, int x1, int z0, int z1, int t, int y0, int y1, String key) {
        for (int y = y0; y <= y1; y++) {
            fill(bp, x0, y, z0, x1, y, z0 + t - 1, key);
            fill(bp, x0, y, z1 - t + 1, x1, y, z1, key);
            fill(bp, x0, y, z0 + t, x0 + t - 1, y, z1 - t, key);
            fill(bp, x1 - t + 1, y, z0 + t, x1, y, z1 - t, key);
        }
    }

    private static void ringAxis(XiaBlueprint bp, int x0, int x1, int z0, int z1, int t, int y0, int y1, String id) {
        String kx = XiaArchKit.axisWall(id, true);
        String kz = XiaArchKit.axisWall(id, false);
        for (int y = y0; y <= y1; y++) {
            fill(bp, x0, y, z0, x1, y, z0 + t - 1, kx);
            fill(bp, x0, y, z1 - t + 1, x1, y, z1, kx);
            fill(bp, x0, y, z0 + t, x0 + t - 1, y, z1 - t, kz);
            fill(bp, x1 - t + 1, y, z0 + t, x1, y, z1 - t, kz);
        }
    }

    /** 院墙：下二皮夯土墙脚，上 2~3 皮泥墙，顶部压一道木梁。 */
    private static void compoundWall(XiaBlueprint bp, int x0, int x1, int z0, int z1, int h) {
        ringFill(bp, x0, x1, z0, z1, 2, 1, 2, XiaArchKit.RAMMED);
        if (h > 2) ringAxis(bp, x0, x1, z0, z1, 2, 3, h, "mud_wall");
        // 墙帽：顶部压深色木梁/木骨
        for (int x = x0; x <= x1; x++) {
            bp.put(x, h, z0, XiaArchKit.DARK_X);
            bp.put(x, h, z1, XiaArchKit.DARK_X);
        }
        for (int z = z0 + 1; z < z1; z++) {
            bp.put(x0, h, z, XiaArchKit.DARK_Z);
            bp.put(x1, h, z, XiaArchKit.DARK_Z);
        }
    }

    /** 在沿 X 的南墙上开院门并加门楼小屋顶（屋顶最后调用，之前不得再有 airBox）。 */
    private static void southGate(XiaBlueprint bp, String label, int cx, int zWall, int x0, int x1, int h) {
        // 门洞：3 格宽，高 3（门两格 + 过梁一格）；墙厚2
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = 1; y <= 3; y++) {
                bp.air(cx + dx, y, zWall);
                bp.air(cx + dx, y, zWall - 1);
            }
        }
        XiaArchKit.wideDoorZ(bp, cx, zWall, 1, 3, XiaDir.SOUTH);
        // 门楣与腮墙木骨
        fill(bp, cx - 2, 4, zWall, cx + 2, h, zWall, PALE);
        fill(bp, cx - 2, 4, zWall - 1, cx + 2, h, zWall - 1, PALE);
        for (int dx = -2; dx <= 2; dx += 4) {
            fill(bp, cx + dx, 1, zWall, cx + dx, h + 1, zWall, XiaArchKit.DARK_Y);
        }
        XiaArchKit.beamX(bp, cx - 3, cx + 3, h, zWall);
        // 门楼小庑殿顶
        XiaArchKit.hipRoof(bp, label, cx - 7, cx + 7, zWall - 4, zWall + 4, h + 1);
    }

    private static void wideDoorX(XiaBlueprint bp, int x, int zc, int yBottom, int width, XiaDir facing) {
        for (int dz = -(width / 2); dz <= width / 2; dz++) {
            bp.put(x, yBottom, zc + dz, XiaKeys.door(facing, true, false));
            bp.put(x, yBottom + 1, zc + dz, XiaKeys.door(facing, false, false));
        }
    }

    /** 东墙便门（门洞沿 X 方向穿过墙）。 */
    private static void sideGateX(XiaBlueprint bp, String label, int xWall, int zc, int z0, int z1, int h) {
        for (int y = 1; y <= 3; y++) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) bp.air(xWall + dx, y, zc + dz);
            }
        }
        wideDoorX(bp, xWall, zc, 1, 3, XiaDir.EAST);
        // 门楼梁柱
        fill(bp, xWall - 1, 1, zc - 5, xWall - 1, 5, zc - 5, XiaArchKit.DARK_Y);
        fill(bp, xWall - 1, 1, zc + 5, xWall - 1, 5, zc + 5, XiaArchKit.DARK_Y);
        fill(bp, xWall, 1, zc - 5, xWall, 5, zc - 5, XiaArchKit.DARK_Y);
        fill(bp, xWall, 1, zc + 5, xWall, 5, zc + 5, XiaArchKit.DARK_Y);
        XiaArchKit.beamX(bp, xWall - 1, xWall, 5, zc - 5);
        XiaArchKit.beamX(bp, xWall - 1, xWall, 5, zc + 5);
        XiaArchKit.beamZ(bp, xWall - 1, 5, zc - 5, zc + 5);
        XiaArchKit.beamZ(bp, xWall, 5, zc - 5, zc + 5);
        XiaArchKit.hipRoof(bp, label, xWall - 4, xWall + 4, zc - 8, zc + 8, 6);
    }

    private static void stairsSouth(XiaBlueprint bp, int cx, int halfW, int zTop, int topY, int steps) {
        for (int i = 0; i < steps; i++) {
            int z = zTop + 1 + i;
            int sy = topY - 1 - i;
            // 清掉旧台基/台阶
            for (int x = cx - halfW; x <= cx + halfW; x++) {
                for (int y = 1; y <= topY + 1; y++) bp.air(x, y, z);
            }
            if (sy > 0) fill(bp, cx - halfW, 1, z, cx + halfW, sy - 1, z, XiaArchKit.RAMMED);
            for (int x = cx - halfW; x <= cx + halfW; x++) {
                if (x == cx - halfW || x == cx + halfW) {
                    if (sy + 1 > 0) bp.put(x, sy, z, XiaArchKit.stairs("rammed_earth_stairs", XiaDir.NORTH, "bottom", "straight"));
                } else {
                    bp.put(x, sy, z, XiaArchKit.stairs("rammed_earth_stairs", XiaDir.NORTH, "bottom", "straight"));
                }
            }
            // 两侧扶手矮墙
            if (sy >= 0) {
                bp.put(cx - halfW - 1, sy, z, XiaArchKit.RAMMED);
                bp.put(cx + halfW + 1, sy, z, XiaArchKit.RAMMED);
                bp.put(cx - halfW - 1, sy + 1, z, XiaArchKit.RAMMED);
                bp.put(cx + halfW + 1, sy + 1, z, XiaArchKit.RAMMED);
            }
        }
        // 扶手起点柱
        bp.put(cx - halfW - 1, topY, zTop + 1, XiaArchKit.RAMMED);
        bp.put(cx + halfW + 1, topY, zTop + 1, XiaArchKit.RAMMED);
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
                    bp.put(x, -3, z, WATER);
                } else {
                    bp.put(x, 1, z, WELL_PAVING);
                    bp.put(x, 0, z, XiaArchKit.RAMMED);
                }
            }
        }
    }

    private static void plantTree(XiaBlueprint bp, int x, int z, int salt) {
        fill(bp, x - 1, 0, z - 1, x + 1, 0, z + 1, XiaKeys.GRASS);
        XiaArchKit.tree(bp, x, z, salt);
    }

    private static void lampPost(XiaBlueprint bp, int x, int z, int h) {
        XiaArchKit.post(bp, x, z, 1, h, true);
        bp.put(x, h + 1, z, XiaKeys.modProps("grease_torch", "lit=true", "facing=up"));
    }

    // ------------------------------------------------------------ ground / lanes

    private static void groundWorks(XiaBlueprint bp) {
        // 宫城内基底为夯土，各院再局部铺装
        fill(bp, WX0 + 3, 0, WZ0 + 3, WX1 - 3, 0, WZ1 - 3, XiaArchKit.RAMMED);
        // 宫城南门内主路（中轴）
        fill(bp, -71, 0, 43, -65, 0, 49, XiaArchKit.ROAD);
        // 中央宫巷（南北向）
        fill(bp, -23, 0, WZ0 + 3, -13, 0, WZ1 - 3, XiaArchKit.ROAD);
        fill(bp, -20, 0, WZ0 + 3, -20, 0, WZ1 - 3, XiaArchKit.RUT_NS);
        fill(bp, -16, 0, WZ0 + 3, -16, 0, WZ1 - 3, XiaArchKit.RUT_NS);
        // 西侧宫巷
        fill(bp, -123, 0, WZ0 + 3, -114, 0, WZ1 - 3, XiaArchKit.ROAD);
        fill(bp, -120, 0, WZ0 + 3, -120, 0, WZ1 - 3, XiaArchKit.RUT_NS);
        fill(bp, -117, 0, WZ0 + 3, -117, 0, WZ1 - 3, XiaArchKit.RUT_NS);
        // 东西横巷：后寝与1号院之间
        fill(bp, -123, 0, -135, -13, 0, -131, XiaArchKit.ROAD);
        // 2号宗庙与4号院之间的横街
        fill(bp, -13, 0, -78, 60, 0, -70, XiaArchKit.ROAD);
        fill(bp, -13, 0, -76, 60, 0, -76, XiaArchKit.RUT_EW);
        fill(bp, -13, 0, -72, 60, 0, -72, XiaArchKit.RUT_EW);
        // 各宫门前连接支路
        fill(bp, -72, 0, -136, -64, 0, -131, XiaArchKit.RAMMED);
        fill(bp, -2, 0, -90, 46, 0, -79, XiaArchKit.GRAVEL);
        fill(bp, 20, 0, -70, 24, 0, -69, XiaArchKit.RAMMED);
        fill(bp, 20, 0, 41, 24, 0, 49, XiaArchKit.RAMMED);
        fill(bp, -10, 0, -92, 54, 0, -86, XiaArchKit.GRAVEL);
    }

    // ------------------------------------------------------------ city wall and gates

    private static void buildPosterns(XiaBlueprint bp) {
        // 西便门：z=0，墙厚3 x=-126..-124；平台加宽
        buildSidePostern(bp, "Q_POSTERN_W", WX0, 0, true);
        buildSidePostern(bp, "Q_POSTERN_E", WX1 - 2, 0, false);
    }

    private static void buildSidePostern(XiaBlueprint bp, String label, int xWallIn, int zc, boolean west) {
        // 覆盖墙体的门台 x 范围
        int x0 = xWallIn - 4;
        int x1 = xWallIn + 6;
        fill(bp, x0, 1, zc - 6, x1, 4, zc + 6, XiaArchKit.RAMMED);
        // 门洞宽3格，穿过门台
        for (int x = x0; x <= x1; x++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = 1; y <= 3; y++) bp.air(x, y, zc + dz);
            }
        }
        // 门框
        for (int dz = -2; dz <= 2; dz += 4) {
            fill(bp, x0, 1, zc + dz, x1, 4, zc + dz, XiaArchKit.RAMMED);
        }
        int doorX = west ? x0 + 2 : x1 - 2;
        wideDoorX(bp, doorX, zc, 1, 3, west ? XiaDir.WEST : XiaDir.EAST);
        // 巡道从 Y=6 下降到便门台 Y=4，檐口下方留足通行高度。
        for (int side : new int[]{-1, 1}) {
            String step = XiaKeys.stair("rammed_earth_stairs", side < 0 ? XiaDir.NORTH : XiaDir.SOUTH, "bottom");
            int edge = zc + side * 7;
            fill(bp, xWallIn, 1, edge, xWallIn + 2, 4, edge, XiaArchKit.RAMMED);
            fill(bp, xWallIn, 5, edge, xWallIn + 2, 5, edge, step);
            fill(bp, xWallIn, 6, edge + side, xWallIn + 2, 6, edge + side, step);
        }
        // 门台顶木骨小门楼
        for (int sx : new int[]{x0 + 1, xWallIn - 1, xWallIn + 3, x1 - 1}) {
            for (int sz = zc - 5; sz <= zc + 5; sz += 10) XiaArchKit.hallColumn(bp, sx, sz, 5, 8);
            fill(bp, sx, 8, zc - 6, sx, 8, zc + 6, XiaKeys.st("hall_beam"));
        }
        for (int z : new int[]{zc - 5, zc + 5})
            fill(bp, x0 + 1, 8, z, x1 - 1, 8, z, XiaKeys.st("hall_beam"));
        XiaArchKit.hallRoof(bp, label, x0, x1, zc - 7, zc + 7, 9);
    }

    // ================================================================== 1号宫殿

    private static void buildNo1(XiaBlueprint bp) {
        int X0 = -112, X1 = -24, Z0 = -130, Z1 = 46;
        // 院内铺装与中轴御道
        fill(bp, X0 + 2, 0, Z0 + 2, X1 - 2, 0, Z1 - 2, XiaArchKit.RAMMED);
        fill(bp, -72, 0, -45, -64, 0, 42, XiaArchKit.GRAVEL);
        // 前庭两侧铺装带
        fill(bp, -100, 0, -46, -83, 0, 38, XiaArchKit.ROAD);
        fill(bp, -53, 0, -46, -36, 0, 38, XiaArchKit.ROAD);

        AudienceCourt.build(bp, X0, X1, Z0, Z1);
        AudienceHall.build(bp);

        // 庑内陈设
        XiaArchKit.putPot(bp, -106, 1, -42, "loom");
        XiaArchKit.putPot(bp, -106, 1, -20, "loom");
        XiaArchKit.putPot(bp, -105, 1, -2, "storage_pot");
        XiaArchKit.putPot(bp, -105, 1, 0, "storage_pot");
        XiaArchKit.putPot(bp, -106, 1, 12, "pottery_dou");
        XiaArchKit.putPot(bp, -105, 1, 22, "drying_rack");
        XiaArchKit.putMat(bp, -107, 1, 4);
        XiaArchKit.putMat(bp, -107, 1, 6);
        XiaArchKit.putPot(bp, -30, 1, -40, "drying_rack");
        XiaArchKit.putPot(bp, -30, 1, -18, "grass_basket");
        XiaArchKit.putPot(bp, -30, 1, -14, "grass_basket");
        XiaArchKit.putPot(bp, -30, 1, 0, "storage_pot");
        XiaArchKit.putPot(bp, -30, 1, 14, "pottery_li");
        XiaArchKit.putMat(bp, -31, 1, 8);

        smallWell(bp, -75, 28);
        AudienceCourt.forecourt(bp);
    }

    /** 东西庑廊（单坡顶，z0..z1 为廊身范围；west=true 表示靠西院墙高、面向东侧院子）。 */
    private static void buildGallery(XiaBlueprint bp, String label, int xLow, int xHigh, int z0, int z1, boolean west) {
        // 靠墙柱/背墙
        if (west) {
            // xLow=-109 靠背墙, xHigh=-102 檐柱
            fill(bp, xLow, 0, z0, xLow, 0, z1, XiaArchKit.RAMMED);
            fill(bp, xLow, 1, z0, xLow, 7, z1, PALE);
            for (int z = z0 + 2; z <= z1; z += 5) {
                XiaArchKit.post(bp, xHigh, z, 1, 4, true);
                XiaArchKit.post(bp, xHigh, z, 5, 5, false);
            }
            XiaArchKit.leanToRoof(bp, label, xLow, xHigh, z0 - 2, z1 + 2, 5, XiaDir.WEST);
            XiaArchKit.beamZ(bp, xHigh, 4, z0, z1);
        } else {
            // xHigh=-27 靠背墙, xLow=-34 檐柱
            fill(bp, xHigh, 0, z0, xHigh, 0, z1, XiaArchKit.RAMMED);
            fill(bp, xHigh, 1, z0, xHigh, 7, z1, PALE);
            for (int z = z0 + 2; z <= z1; z += 5) {
                XiaArchKit.post(bp, xLow, z, 1, 4, true);
                XiaArchKit.post(bp, xLow, z, 5, 5, false);
            }
            XiaArchKit.leanToRoof(bp, label, xLow, xHigh, z0 - 2, z1 + 2, 5, XiaDir.EAST);
            XiaArchKit.beamZ(bp, xLow, 4, z0, z1);
        }
        // 廊内地面整平
        fill(bp, xLow, 0, z0, xHigh, 0, z1, XiaArchKit.RAMMED);
    }

    // ================================================================== 王寝后殿院

    private static void buildRearPalace(XiaBlueprint bp) {
        fill(bp, -108, 0, -182, -28, 0, -138, XiaArchKit.RAMMED);
        compoundWall(bp, -110, -26, -184, -136, 4);
        smallWell(bp, -56, -144);
        RearResidence.build(bp);
        // Short postern on the rear axis. Five risers climb south onto the main terrace.
        fill(bp,-69,1,-130,-67,3,-129,XiaKeys.AIR);
        fill(bp,-70,4,-130,-66,4,-130,XiaArchKit.DARK_X);
        fill(bp,-70,4,-129,-66,4,-129,XiaKeys.mc("dark_oak_planks"));
        for (int x : new int[]{-70,-66}) {
            fill(bp,x,1,-130,x,3,-130,XiaArchKit.DARK_Y);
            fill(bp,x,1,-129,x,3,-129,XiaKeys.mc("dark_oak_planks"));
        }
        fill(bp,-69,0,-139,-67,0,-127,XiaArchKit.GRAVEL);
        for (int y=1; y<=5; y++) {
            int z = -127 + y;
            fill(bp,-69,y,z,-67,y+2,z,XiaKeys.AIR);
            fill(bp,-69,y,z,-67,y,z,XiaArchKit.stairs("rammed_earth_stairs", XiaDir.SOUTH,"bottom","straight"));
        }
        fill(bp,-98,5,-120,-38,5,-118,XiaArchKit.RAMMED);
        for (int side : new int[]{-1,1}) {
            int x = -68 + 29 * side;
            fill(bp,x-1,5,-117,x+1,5,-69,XiaArchKit.RAMMED);
        }
    }

    // ================================================================== 2号宗庙

    private static void buildNo2(XiaBlueprint bp) {
        int X0 = -12, X1 = 56, Z0 = -182, Z1 = -80;
        int axis = 22;
        // 院内铺地
        fill(bp, X0 + 2, 0, Z0 + 2, X1 - 2, 0, Z1 - 2, XiaArchKit.RAMMED);
        fill(bp, axis - 2, 0, -143, axis + 2, 0, -82, XiaArchKit.GRAVEL);
        fill(bp, axis - 3, 0, -143, axis - 3, 0, -82, XiaArchKit.RAMMED);
        fill(bp, axis + 3, 0, -143, axis + 3, 0, -82, XiaArchKit.RAMMED);
        compoundWall(bp, X0, X1, Z0, Z1, 5);
        new AncestralTemple(bp).build();

        // 两侧配享位：陶器、酒器、草席
        for (int z = -164; z <= -158; z += 3) {
            templeMat(bp, 8, 6, z);
            templeMat(bp, 36, 6, z);
        }
        XiaArchKit.putPot(bp, 7, 6, -161, "pottery_dou");
        XiaArchKit.putPot(bp, 37, 6, -161, "pottery_dou");
        XiaArchKit.putPot(bp, 9, 6, -156, "storage_pot");
        XiaArchKit.putPot(bp, 35, 6, -156, "storage_pot");
        // 廊内祭器/乐悬陈设
        for (int z = -136; z <= -100; z += 8) {
            XiaArchKit.putPot(bp, -7, 1, z, "storage_pot");
            templeMat(bp, -8, 1, z + 3);
            XiaArchKit.putPot(bp, 51, 1, z, "pottery_dou");
            templeMat(bp, 52, 1, z + 3);
        }
        XiaArchKit.putPot(bp, -7, 1, -117, "bronze_jue");
        XiaArchKit.putPot(bp, 51, 1, -117, "lacquer_tray");

        // 前庭祭祀坑/献牲坑 6 座（对称）
        int[][] pits = {{6, -134}, {6, -120}, {6, -106}, {38, -134}, {38, -120}, {38, -106}};
        for (int i = 0; i < pits.length; i++) {
            ritualPit(bp, pits[i][0], pits[i][1], 7, 5, i);
        }
        // 祭祀坑旁燎祭台/石磬架
        for (int sx = -1; sx <= 1; sx += 2) {
            int px = axis + sx * 7;
            fill(bp, px - 1, 1, -138, px + 1, 1, -137, XiaKeys.st("hall_plinth"));
            XiaArchKit.putPot(bp, px, 2, -138, "white_pottery_dou");
            XiaArchKit.putPot(bp, px - sx, 2, -138, "bronze_jue");
        }
        plantTree(bp, 7, -141, 31);
        plantTree(bp, 37, -141, 32);
        plantTree(bp, -5, -88, 33);
        plantTree(bp, 49, -88, 34);
        lampPost(bp, axis - 5, -85, 4);
        lampPost(bp, axis + 5, -85, 4);
    }

    private static void templeMat(XiaBlueprint bp, int x, int y, int z) {
        XiaArchKit.putMat(bp, x, y, z);
        bp.put(x, y, z + 1, XiaKeys.modProps("straw_mat", "facing=south", "part=head", "occupied=false"));
    }

    /** 真实下挖的祭祀坑：地面留夯土/板筑坑沿，坑底与坑壁用焦土、炭屑、朱砂和祭器表达。 */
    private static void ritualPit(XiaBlueprint bp, int cx, int cz, int w, int d, int variant) {
        int x0 = cx - w / 2, x1 = cx + w / 2, z0 = cz - d / 2, z1 = cz + d / 2;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                if (rim) {
                    boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                    bp.put(x, -1, z, F);
                    bp.put(x, 0, z, corner ? XiaKeys.st("hall_plinth") :
                            XiaKeys.mcProps("stripped_spruce_log", x == x0 || x == x1 ? "axis=z" : "axis=x"));
                } else {
                    bp.air(x, 0, z);
                    bp.air(x, -1, z);
                }
            }
        }
        // 外圈石铺与南侧献器位，保留坑口及两侧通行空间。
        XiaArchKit.outline(bp, x0 - 1, x1 + 1, z0 - 1, z1 + 1, 0, 0, WELL_PAVING);
        for (int x : new int[]{x0, x1}) {
            bp.put(x, 1, z0, XiaKeys.st("hall_foot"));
            bp.put(x, 2, z0, XiaKeys.st("hall_capital"));
            bp.put(x, 3, z0, XiaKeys.modProps("grease_torch", "lit=true", "facing=up"));
        }
        XiaArchKit.putPot(bp, cx - 2, 1, z1 + 1, "lacquer_tray");
        XiaArchKit.putPot(bp, cx + 2, 1, z1 + 1, "pottery_dou");
        // 坑底（y=-2 的方块顶面即坑底 y=-1）
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                int r = Math.floorMod(x * 7 + z * 13 + variant * 31, 11);
                String bottom;
                if (variant % 2 == 0 && r < 4) bottom = XiaKeys.st("charcoal_ring");
                else if (r == 4 || r == 5) bottom = XiaKeys.st("ash_litter");
                else if (r == 6) bottom = XiaKeys.st("cinnabar_layer");
                else if (r < 9) bottom = XiaKeys.mc("dirt");
                else bottom = XiaArchKit.RAMMED;
                bp.put(x, -2, z, bottom);
                // 部分坑壁压炭屑
                if ((r == 0 || r == 1) && (x == x0 + 1 || x == x1 - 1)) bp.put(x, -1, z, XiaKeys.st("ash_litter"));
            }
        }
        // 坑内祭器/献牲（放在坑底方块上：y=-1）
        switch (variant % 6) {
            case 0 -> {
                XiaArchKit.putPot(bp, cx, -1, cz, "bronze_ding");
                XiaArchKit.putPot(bp, cx - 2, -1, cz, "bronze_jue");
                XiaArchKit.putPot(bp, cx + 2, -1, cz, "bronze_jue");
                XiaArchKit.putPot(bp, cx, -1, cz + 1, "cinnabar_layer");
            }
            case 1 -> {
                XiaArchKit.putPot(bp, cx - 1, -1, cz, "white_pottery_dou");
                XiaArchKit.putPot(bp, cx + 1, -1, cz, "white_pottery_dou");
                XiaArchKit.putPot(bp, cx, -1, cz - 1, "jade_cong");
                bp.put(cx, -1, cz + 1, XiaKeys.st("charcoal_ring"));
            }
            case 2 -> {
                XiaArchKit.putPot(bp, cx, -1, cz, "pottery_dou");
                XiaArchKit.putPot(bp, cx - 2, -1, cz, "pottery_li");
                XiaArchKit.putPot(bp, cx + 2, -1, cz, "pottery_basin");
                bp.put(cx, -1, cz + 1, XiaKeys.st("ash_litter"));
            }
            case 3 -> {
                XiaArchKit.putPot(bp, cx - 2, -1, cz, "bronze_jue");
                XiaArchKit.putPot(bp, cx + 2, -1, cz, "bronze_jue");
                XiaArchKit.putPot(bp, cx, -1, cz, "lacquer_tray");
                XiaArchKit.putPot(bp, cx, -1, cz + 1, "cinnabar_layer");
            }
            case 4 -> {
                XiaArchKit.putPot(bp, cx, -1, cz, "storage_pot");
                XiaArchKit.putPot(bp, cx - 2, -1, cz, "storage_pot");
                bp.put(cx + 2, -1, cz, XiaKeys.st("charcoal_ring"));
                bp.put(cx, -1, cz - 1, XiaKeys.st("ash_litter"));
            }
            default -> {
                XiaArchKit.putPot(bp, cx, -1, cz, "white_pottery_dou");
                XiaArchKit.putPot(bp, cx - 2, -1, cz, "pottery_basin");
                bp.put(cx + 2, -1, cz, XiaKeys.st("charcoal_ring"));
                bp.put(cx, -1, cz + 1, XiaKeys.st("cinnabar_layer"));
            }
        }
    }

    // ================================================================== 4号朝堂/宴飨院

    private static void buildNo4(XiaBlueprint bp) {
        int X0 = -12, X1 = 56, Z0 = -68, Z1 = 40;
        int axis = 22;
        // 院内铺装
        fill(bp, X0 + 2, 0, Z0 + 2, X1 - 2, 0, Z1 - 2, XiaArchKit.RAMMED);
        fill(bp, X0 + 6, 0, -18, X1 - 6, 0, 10, XiaArchKit.ROAD);
        compoundWall(bp, X0, X1, Z0, Z1, 5);
        plantTree(bp, 10, -16, 41);
        plantTree(bp, 34, -16, 42);
        plantTree(bp, 8, 34, 43);
        plantTree(bp, 36, 34, 44);
        smallWell(bp, 44, -15);
        lampPost(bp, axis - 6, 36, 4);
        lampPost(bp, axis + 6, 36, 4);
        new BanquetCourt(bp).build();
    }
}
