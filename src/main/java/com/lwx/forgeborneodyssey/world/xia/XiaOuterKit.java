package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/**
 * 第二阶段外城营造工具：统一登记屋顶、墙/门/窗、敞开棚屋、干栏仓楼、围栏与院落小品的公共原语。
 * 所有通过本工具生成的屋顶都会向 {@link XiaBlueprintQA} 注册，便于离线验收阶段定位残缺屋顶。
 */
public final class XiaOuterKit {
    private XiaOuterKit() {}

    public static final String RAMMED = XiaArchKit.RAMMED;
    public static final String MUD = XiaArchKit.MUD;
    public static final String PALE = XiaArchKit.PALE;
    public static final String PLANK = XiaArchKit.PLANK;
    public static final String THATCH = XiaArchKit.THATCH;
    public static final String PLANK_DARK = XiaKeys.mc("spruce_planks");
    public static final String BARK = XiaKeys.mc("dark_oak_planks");
    public static final String SAKURA = XiaKeys.mc("birch_planks");
    public static final String MUD_BLOCK = XiaKeys.st("mud_wall");
    public static final String STRAW_DOOR = "straw_door";

    public static final String[] IN_FILLS = {"mud_wall", "pale_daub_wall", "wattle_daub_wall"};
    public static final String[] PLANKS = {"oak_planks", "spruce_planks", "birch_planks", "dark_oak_planks"};

    // ------------------------------------------------------------------ roofs with QA registration

    public static void roofHip(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase) {
        XiaRoofBuilder.hipRoof(bp, xa, xb, za, zb, yBase);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void roofGableHip(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase,
                                    boolean ridgeAlongX, String gableKey, boolean addEave) {
        XiaRoofBuilder.gableHipRoof(bp, xa, xb, za, zb, yBase, ridgeAlongX, gableKey, addEave);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void roofGable(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase,
                                 boolean ridgeAlongX, String gableKey) {
        XiaRoofBuilder.gableRoof(bp, xa, xb, za, zb, yBase, ridgeAlongX, gableKey, true);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void roofPlankGable(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase,
                                      boolean ridgeAlongX, String plankKey, String gableKey) {
        XiaRoofBuilder.plankGableRoof(bp, xa, xb, za, zb, yBase, ridgeAlongX, plankKey, gableKey);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void roofPlankLean(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase,
                                     XiaDir highDir, String plankKey) {
        XiaRoofBuilder.plankLeanToRoof(bp, xa, xb, za, zb, yBase, highDir, plankKey);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void roofLean(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase, XiaDir highDir) {
        XiaRoofBuilder.leanToRoof(bp, xa, xb, za, zb, yBase, highDir);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void roofFlat(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase,
                                String deckKey, String parapetKey) {
        XiaRoofBuilder.flatRoof(bp, xa, xb, za, zb, yBase, deckKey, parapetKey);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void roofSkirt(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase, int rStop, boolean fillCore) {
        XiaRoofBuilder.skirtRoof(bp, xa, xb, za, zb, yBase, rStop, fillCore);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    // ------------------------------------------------------------------ wall / door / window primitives

    public static void surfaceFill(XiaBlueprint bp, int x0, int x1, int z0, int z1, String key) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) bp.put(x, 0, z, key);
    }

    public static void lowWallRect(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y, String key) {
        for (int x = x0; x <= x1; x++) {
            bp.put(x, y, z0, key);
            bp.put(x, y, z1, key);
        }
        for (int z = z0 + 1; z <= z1 - 1; z++) {
            bp.put(x0, y, z, key);
            bp.put(x1, y, z, key);
        }
    }

    public static void lowWallWithSouthGate(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y, String key, int gateX, int gateW) {
        lowWallRect(bp, x0, x1, z0, z1, y, key);
        int half = gateW / 2;
        for (int x = gateX - half; x <= gateX + half; x++) bp.air(x, y, z1);
    }

    public static void lowWallWithNorthGate(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y, String key, int gateX, int gateW) {
        lowWallRect(bp, x0, x1, z0, z1, y, key);
        int half = gateW / 2;
        for (int x = gateX - half; x <= gateX + half; x++) bp.air(x, y, z0);
    }

    /**
     * 复合院落墙：木骨泥墙 + 顶圈梁 + 南墙板门。门洞上仍留过梁，避免出现无支撑的孤立门楣。
     * 返回院落中央 x 坐标（门轴）。
     */
    public static int compoundWall(XiaBlueprint bp, int x0, int x1, int z0, int z1, int wallH, String infill, int bay, int gateW) {
        XiaArchKit.timberFrameWalls(bp, x0, x1, z0, z1, 1, wallH, bay, infill);
        int cx = (x0 + x1) / 2;
        int half = gateW / 2;
        // 清除门洞两格高
        for (int x = cx - half; x <= cx + half; x++) {
            bp.air(x, 1, z1);
            bp.air(x, 2, z1);
        }
        XiaArchKit.wideDoorZ(bp, cx, z1, 1, gateW, XiaDir.SOUTH);
        // 门两侧的小柱增强门脸
        XiaArchKit.post(bp, cx - half - 1, z1, 1, Math.min(wallH, 4), true);
        XiaArchKit.post(bp, cx + half + 1, z1, 1, Math.min(wallH, 4), true);
        return cx;
    }

    /** 清除墙内空间并铺砌院落地面（仅改 y=0）。 */
    public static void courtyardFloor(XiaBlueprint bp, int x0, int x1, int z0, int z1, String groundKey) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) bp.put(x, 0, z, groundKey);
    }

    /** 在地面 y=1 起墙、朝南开门的通用房屋墙体；内部清空并加木格窗。 */
    public static void roomWalls(XiaBlueprint bp, int x0, int x1, int z0, int z1, int wallH, int bay,
                                 String infill, int doorW, boolean windows) {
        int cx = (x0 + x1) / 2;
        XiaArchKit.airBox(bp, x0 + 1, 1, z0 + 1, x1 - 1, wallH + 2, z1 - 1);
        XiaArchKit.timberFrameWalls(bp, x0, x1, z0, z1, 1, wallH, bay, infill);
        int half = doorW / 2;
        for (int x = cx - half; x <= cx + half; x++) {
            bp.air(x, 1, z1);
            bp.air(x, 2, z1);
        }
        if (doorW <= 1) {
            XiaArchKit.strawDoorZ(bp, cx, z1, 1, XiaDir.SOUTH, "left");
        } else {
            XiaArchKit.wideDoorZ(bp, cx, z1, 1, doorW, XiaDir.SOUTH);
        }
        if (windows && wallH >= 4) {
            int wy = 3;
            for (int x = x0 + 2; x <= x1 - 2; x += 4) {
                if (Math.abs(x - cx) <= half + 1) continue;
                bp.put(x, wy, z1, XiaKeys.lattice(XiaDir.SOUTH));
                bp.put(x, wy, z0, XiaKeys.lattice(XiaDir.NORTH));
            }
            for (int z = z0 + 2; z <= z1 - 2; z += 4) {
                bp.put(x0, wy, z, XiaKeys.lattice(XiaDir.WEST));
                bp.put(x1, wy, z, XiaKeys.lattice(XiaDir.EAST));
            }
        }
    }

    /** 高台（抬升 1 格）上的厅堂墙体：墙从 y=2 起，南侧自动退台。 */
    public static void roomWallsOnPlatform(XiaBlueprint bp, int px0, int px1, int pz0, int pz1,
                                            int x0, int x1, int z0, int z1, int wallH, int bay,
                                            String infill, int doorW, boolean windows) {
        XiaArchKit.fill(bp, px0, 1, pz0, px1, 1, pz1, RAMMED);
        XiaArchKit.airBox(bp, x0 + 1, 2, z0 + 1, x1 - 1, wallH + 4, z1 - 1);
        XiaArchKit.timberFrameWalls(bp, x0, x1, z0, z1, 2, wallH, bay, infill);
        int cx = (x0 + x1) / 2;
        int half = doorW / 2;
        for (int x = cx - half; x <= cx + half; x++) {
            bp.air(x, 2, z1);
            bp.air(x, 3, z1);
            // 南侧台阶：退台一级，与台基顶面平齐
            bp.put(x, 1, z1 + 1, XiaArchKit.stairs("rammed_earth_stairs", XiaDir.NORTH, "bottom", "straight"));
        }
        if (doorW <= 1) XiaArchKit.strawDoorZ(bp, cx, z1, 2, XiaDir.SOUTH, "left");
        else XiaArchKit.wideDoorZ(bp, cx, z1, 2, doorW, XiaDir.SOUTH);
        if (windows && wallH >= 4) {
            int wy = 4;
            for (int x = x0 + 2; x <= x1 - 2; x += 4) {
                if (Math.abs(x - cx) <= half + 1) continue;
                bp.put(x, wy, z1, XiaKeys.lattice(XiaDir.SOUTH));
                bp.put(x, wy, z0, XiaKeys.lattice(XiaDir.NORTH));
            }
            for (int z = z0 + 2; z <= z1 - 2; z += 4) {
                bp.put(x0, wy, z, XiaKeys.lattice(XiaDir.WEST));
                bp.put(x1, wy, z, XiaKeys.lattice(XiaDir.EAST));
            }
        }
    }

    // ------------------------------------------------------------------ generic houses (ground y=1)

    public static void hipHouse(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1,
                                int wallH, int bay, String infill, int overhang) {
        roomWalls(bp, x0, x1, z0, z1, wallH, bay, infill, 1, wallH >= 4);
        roofHip(bp, label, x0 - overhang, x1 + overhang, z0 - overhang, z1 + overhang, 1 + wallH);
    }

    public static void gableHipHouse(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1,
                                     int wallH, int bay, String infill, String gableKey, int overhang) {
        roomWalls(bp, x0, x1, z0, z1, wallH, bay, infill, 1, wallH >= 4);
        roofGableHip(bp, label, x0 - overhang, x1 + overhang, z0 - overhang, z1 + overhang, 1 + wallH, true, gableKey, true);
    }

    public static void thatchGableHouse(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1,
                                        int wallH, int bay, String infill, int overhang) {
        roomWalls(bp, x0, x1, z0, z1, wallH, bay, infill, 1, wallH >= 4);
        roofGable(bp, label, x0 - overhang, x1 + overhang, z0 - overhang, z1 + overhang, 1 + wallH, true, XiaKeys.st("mud_wall"));
    }

    public static void plankGableHouse(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1,
                                       int wallH, int bay, String infill, String plankKey, boolean ridgeAlongX, int overhang) {
        roomWalls(bp, x0, x1, z0, z1, wallH, bay, infill, 1, wallH >= 4);
        roofPlankGable(bp, label, x0 - overhang, x1 + overhang, z0 - overhang, z1 + overhang, 1 + wallH,
                ridgeAlongX, plankKey, XiaKeys.st("mud_wall"));
    }

    public static void flatHouse(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1,
                                 int wallH, int bay, String infill) {
        roomWalls(bp, x0, x1, z0, z1, wallH, bay, infill, 1, wallH >= 4);
        roofFlat(bp, label, x0 - 1, x1 + 1, z0 - 1, z1 + 1, 1 + wallH, RAMMED, MUD);
    }

    // ------------------------------------------------------------------ open sheds

    /**
     * 敞开式工棚：四周立柱（落在院地面上）承托屋面，不砌墙；屋面在柱顶之上。
     * kind: plankGable / gableHip / gable / hip / plankLean。
     */
    public static void shed(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1,
                            int yPostStart, int postH, String kind, XiaDir leanHighDir, String plankBlock) {
        int base = yPostStart + postH;
        // 周边列柱：角柱 + 每 4 格一柱，柱顶伸到 eave/roof 下层
        for (int x = x0; x <= x1; x++) {
            boolean col = x == x0 || x == x1 || (x - x0) % 4 == 0;
            if (col) {
                XiaArchKit.post(bp, x, z0, yPostStart, base - 1, true);
                XiaArchKit.post(bp, x, z1, yPostStart, base - 1, true);
            }
        }
        for (int z = z0; z <= z1; z++) {
            boolean row = z == z0 || z == z1 || (z - z0) % 4 == 0;
            if (row && z != z0 && z != z1) {
                XiaArchKit.post(bp, x0, z, yPostStart, base - 1, true);
                XiaArchKit.post(bp, x1, z, yPostStart, base - 1, true);
            }
        }
        switch (kind) {
            case "plankGable" -> roofPlankGable(bp, label, x0, x1, z0, z1, base, true, plankBlock, null);
            case "gableHip" -> roofGableHip(bp, label, x0, x1, z0, z1, base, true, null, true);
            case "gable" -> roofGable(bp, label, x0, x1, z0, z1, base, true, null);
            case "hip" -> roofHip(bp, label, x0, x1, z0, z1, base);
            case "plankLean" -> roofPlankLean(bp, label, x0, x1, z0, z1, base, leanHighDir, plankBlock);
            default -> roofGable(bp, label, x0, x1, z0, z1, base, true, null);
        }
    }

    // ------------------------------------------------------------------ stilt granary / raised house

    /**
     * 干栏式仓楼/高脚屋：四周（及边中）木柱架空，上铺板台，台上砌墙，屋面压在墙/柱顶。
     * body 由调用者给出墙线范围；deck 自动向四周挑出 1 格。
     */
    public static void stiltBuilding(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1,
                                     int legH, int wallH, int bay, String infill, String roofKind,
                                     String plankBlock, String gableKey, boolean addStairs) {
        // 木柱：四角、四边中点、内部若够大也加中柱；柱高 y=1..legH
        int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
        int[][] legs = {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}, {cx, z0}, {cx, z1}, {x0, cz}, {x1, cz}, {cx, cz}};
        for (int[] l : legs) {
            XiaArchKit.post(bp, l[0], l[1], 1, legH, true);
        }
        int deckY = legH + 1;
        XiaArchKit.fill(bp, x0 - 1, deckY, z0 - 1, x1 + 1, deckY, z1 + 1, PLANK);
        int wallY = deckY + 1;
        XiaArchKit.airBox(bp, x0 + 1, wallY, z0 + 1, x1 - 1, wallY + wallH + 2, z1 - 1);
        XiaArchKit.timberFrameWalls(bp, x0, x1, z0, z1, wallY, wallH, bay, infill);
        // 面向院落开门
        for (int x = cx - 1; x <= cx + 1; x++) {
            bp.air(x, wallY, z1);
            bp.air(x, wallY + 1, z1);
        }
        XiaArchKit.wideDoorZ(bp, cx, z1, wallY, 3, XiaDir.SOUTH);
        if (addStairs) {
            for (int y = 1; y <= deckY; y++) {
                bp.put(cx, y, z1 + 1, XiaArchKit.stairs("rammed_earth_stairs", XiaDir.NORTH, "bottom", "straight"));
            }
        }
        int roofBase = wallY + wallH;
        int ox = x0 - 2, xx = x1 + 2, oz = z0 - 2, zz = z1 + 2;
        switch (roofKind) {
            case "hip" -> roofHip(bp, label, ox, xx, oz, zz, roofBase);
            case "gableHip" -> roofGableHip(bp, label, ox, xx, oz, zz, roofBase, true, gableKey, true);
            case "plankGable" -> roofPlankGable(bp, label, x0 - 1, x1 + 1, z0 - 1, z1 + 1, roofBase, true, plankBlock, gableKey);
            case "thatchGable" -> roofGable(bp, label, x0 - 1, x1 + 1, z0 - 1, z1 + 1, roofBase, true, gableKey);
            default -> roofHip(bp, label, ox, xx, oz, zz, roofBase);
        }
    }

    // ------------------------------------------------------------------ yard details

    public static void fenceRect(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y, int openSide, int openAt, int openW) {
        String fence = XiaKeys.fence(true, true, true, true);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!(x == x0 || x == x1 || z == z0 || z == z1)) continue;
                if (openSide == 0 && z == z1 && Math.abs(x - openAt) <= openW / 2) continue; // south
                if (openSide == 1 && x == x0 && Math.abs(z - openAt) <= openW / 2) continue; // west
                if (openSide == 2 && z == z0 && Math.abs(x - openAt) <= openW / 2) continue; // north
                if (openSide == 3 && x == x1 && Math.abs(z - openAt) <= openW / 2) continue; // east
                bp.put(x, y, z, fence);
            }
        }
    }

    public static String fenceState(boolean n, boolean e, boolean s, boolean w) {
        return XiaKeys.fence(n, e, s, w);
    }

    /** 浅水池/染池/泥浆坑：水面与地面同层，边缘铺黏土/砾石。 */
    public static void puddle(XiaBlueprint bp, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                bp.put(x, 0, z, rim ? XiaKeys.CLAY : XiaKeys.WATER);
            }
        }
    }

    /** 仿 PalaceBuilder.smallWell：3x3 石砌井台 + 深井。 */
    public static void well(XiaBlueprint bp, int cx, int cz) {
        String casing = XiaKeys.st("well_casing");
        String paving = XiaKeys.st("well_paving");
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = cx + dx, z = cz + dz;
                if (dx == 0 && dz == 0) {
                    bp.air(x, 1, z);
                    bp.put(x, 0, z, casing);
                    bp.put(x, -1, z, casing);
                    bp.put(x, -2, z, casing);
                    bp.put(x, -3, z, XiaKeys.WATER);
                } else {
                    bp.put(x, 1, z, paving);
                    bp.put(x, 0, z, RAMMED);
                }
            }
        }
        // 井亭柱与横梁（无屋顶也可作提水架）
        XiaArchKit.post(bp, cx - 1, cz - 1, 1, 4, true);
        XiaArchKit.post(bp, cx + 1, cz - 1, 1, 4, true);
        XiaArchKit.post(bp, cx - 1, cz + 1, 1, 4, true);
        XiaArchKit.post(bp, cx + 1, cz + 1, 1, 4, true);
        XiaArchKit.beamX(bp, cx - 1, cx + 1, 4, cz - 1);
        XiaArchKit.beamX(bp, cx - 1, cx + 1, 4, cz + 1);
        XiaArchKit.beamZ(bp, cx - 1, 4, cz - 1, cz + 1);
        XiaArchKit.beamZ(bp, cx + 1, 4, cz - 1, cz + 1);
    }

    public static void lampPost(XiaBlueprint bp, int x, int z, int groundY, int h) {
        XiaArchKit.post(bp, x, z, groundY + 1, groundY + h, true);
        bp.put(x, groundY + h + 1, z, XiaKeys.modProps("grease_torch", "lit=true", "facing=up"));
    }

    /** 宅前生活散件：在门侧/檐下确定性摆放陶罐、草篮、谷篮、石磨、席、灰烬等。 */
    public static void clutter(XiaBlueprint bp, int cx, int zFront, int salt) {
        int gy = 1;
        int pick = XiaCapitalLayout.randInt(cx, zFront, salt, 7);
        switch (pick) {
            case 0 -> {
                XiaArchKit.putPot(bp, cx - 2, gy, zFront, "storage_pot");
                XiaArchKit.putPot(bp, cx + 2, gy, zFront, "pottery_dou");
            }
            case 1 -> {
                XiaArchKit.putPot(bp, cx - 2, gy, zFront, "drying_rack");
                XiaArchKit.putPot(bp, cx + 2, gy, zFront, "grass_basket");
            }
            case 2 -> {
                XiaArchKit.putPot(bp, cx - 2, gy, zFront, "quern");
                XiaArchKit.putPot(bp, cx + 2, gy, zFront, "storage_pot");
            }
            case 3 -> {
                XiaArchKit.putMat(bp, cx - 2, gy, zFront);
                XiaArchKit.putPot(bp, cx + 2, gy, zFront, "grass_basket");
            }
            case 4 -> {
                XiaArchKit.putPot(bp, cx - 2, gy, zFront, "stone_mortar");
                XiaArchKit.putPot(bp, cx + 2, gy, zFront, "pottery_li");
            }
            case 5 -> {
                XiaArchKit.putPot(bp, cx - 2, gy, zFront, "storage_pot");
                bp.put(cx + 2, gy, zFront, XiaKeys.st("charcoal_ring"));
            }
            default -> {
                XiaArchKit.putPot(bp, cx - 2, gy, zFront, "wood_trough");
                XiaArchKit.putPot(bp, cx + 2, gy, zFront, "pottery_basin");
            }
        }
    }

    public static String plankBlock(int idx) {
        return XiaKeys.mc(PLANKS[Math.floorMod(idx, PLANKS.length)]);
    }

    public static String infillBlock(int idx) {
        return IN_FILLS[Math.floorMod(idx, IN_FILLS.length)];
    }

    // ------------------------------------------------------------------ farmland / ponds / bridges / garden pavilions

    /** 规整小片菜畦/粟田：边缘土埂，内部湿耕地与成片作物。 */
    public static void cropBed(XiaBlueprint bp, int x0, int x1, int z0, int z1, String crop, int age) {
        String cropKey = XiaKeys.st(crop + "[age=" + age + "]");
        String farm = XiaKeys.mc("farmland[moisture=7]");
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                bp.put(x, 0, z, edge ? RAMMED : farm);
                if (edge) bp.air(x, 1, z);
                else bp.put(x, 1, z, cropKey);
            }
        }
    }

    public static void irrigationDitch(XiaBlueprint bp, int x0, int z0, int x1, int z1) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                bp.put(x, 0, z, XiaKeys.WATER);
                bp.put(x, -1, z, XiaKeys.CLAY);
            }
        }
    }

    /** 椭圆池沼：水面与地面同层，岸圈铺黏土/砾石，中心略深。 */
    public static void pond(XiaBlueprint bp, int cx, int cz, int rx, int rz) {
        for (int dx = -rx - 1; dx <= rx + 1; dx++) {
            for (int dz = -rz - 1; dz <= rz + 1; dz++) {
                double outer = (double) dx * dx / ((rx + 0.7) * (rx + 0.7)) + (double) dz * dz / ((rz + 0.7) * (rz + 0.7));
                double inner = (double) dx * dx / ((double) rx * rx) + (double) dz * dz / ((double) rz * rz);
                int x = cx + dx, z = cz + dz;
                if (inner <= 1.0) {
                    bp.put(x, 0, z, XiaKeys.WATER);
                    if (inner <= 0.55) {
                        bp.put(x, -1, z, XiaKeys.WATER);
                        bp.put(x, -2, z, XiaKeys.CLAY);
                    } else {
                        bp.put(x, -1, z, XiaKeys.CLAY);
                        bp.put(x, -2, z, RAMMED);
                    }
                } else if (outer <= 1.0) {
                    bp.put(x, 0, z, XiaKeys.CLAY);
                    bp.put(x, -1, z, RAMMED);
                }
            }
        }
    }

    /** 木板小桥：桥面 y=1，两侧木栏；x0..x1 为桥宽（建议3），z0..z1 为跨向（南北）。 */
    public static void bridgeNS(XiaBlueprint bp, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                bp.put(x, 1, z, PLANK);
            }
        }
        String rail = XiaKeys.fence(true, true, true, true);
        for (int z = z0; z <= z1; z += 2) {
            bp.put(x0, 2, z, rail);
            bp.put(x1, 2, z, rail);
        }
        for (int z = z0; z <= z1; z += 3) {
            XiaArchKit.post(bp, x0, z, 0, 0, true);
            XiaArchKit.post(bp, x1, z, 0, 0, true);
        }
    }

    /** 东西向木板小桥：桥面 y=1，两侧木栏；z0..z1 为桥宽（建议3），x0..x1 为跨向（东西）。 */
    public static void bridgeEW(XiaBlueprint bp, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                bp.put(x, 1, z, PLANK);
            }
        }
        String rail = XiaKeys.fence(true, true, true, true);
        for (int x = x0; x <= x1; x += 2) {
            bp.put(x, 2, z0, rail);
            bp.put(x, 2, z1, rail);
        }
        for (int x = x0; x <= x1; x += 3) {
            XiaArchKit.post(bp, x, z0, 0, 0, true);
            XiaArchKit.post(bp, x, z1, 0, 0, true);
        }
    }

    /** 园中敞轩：四角/边柱 + 四坡攒尖顶，柱顶与檐口相接。 */
    public static void gardenPavilion(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1, int postH, boolean register) {
        surfaceFill(bp, x0, x1, z0, z1, RAMMED);
        for (int x = x0; x <= x1; x++) {
            boolean col = x == x0 || x == x1 || (x - x0) % 3 == 0;
            if (col) {
                XiaArchKit.post(bp, x, z0, 1, postH, true);
                XiaArchKit.post(bp, x, z1, 1, postH, true);
            }
        }
        for (int z = z0 + 1; z < z1; z++) {
            if ((z - z0) % 3 == 0) {
                XiaArchKit.post(bp, x0, z, 1, postH, true);
                XiaArchKit.post(bp, x1, z, 1, postH, true);
            }
        }
        if (register) roofHip(bp, label, x0, x1, z0, z1, postH + 1);
        else {
            XiaRoofBuilder.hipRoof(bp, x0, x1, z0, z1, postH + 1);
            XiaBlueprintQA.registerRoof(label, x0, x1, z0, z1, postH + 1);
        }
        XiaArchKit.putMat(bp, (x0 + x1) / 2, 1, (z0 + z1) / 2);
        XiaArchKit.putPot(bp, (x0 + x1) / 2 + 2, 1, (z0 + z1) / 2, "storage_pot");
    }

    /** 只在空草地上点栽野花、蕨与矮草；不覆盖道路、屋基、水面与任何已有方块。 */
    public static void flowerPatch(XiaBlueprint bp, int x0, int x1, int z0, int z1, int salt) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!XiaKeys.GRASS.equals(bp.getKey(x, 0, z)) || bp.getKey(x, 1, z) != null) continue;
                int r = XiaCapitalLayout.randInt(x, z, salt, 37);
                if (r == 0) bp.put(x, 1, z, XiaKeys.SHORT_GRASS);
                else if (r == 1) bp.put(x, 1, z, XiaKeys.FERN);
                else if (r == 2) bp.put(x, 1, z, XiaKeys.DANDELION);
                else if (r == 3) bp.put(x, 1, z, XiaKeys.CORNFLOWER);
            }
        }
    }
}
