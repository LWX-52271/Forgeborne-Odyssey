package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/**
 * 第二阶段重构的建筑工具箱：统一的墙体/柱梁/门窗/屋面/家具原语。
 * 所有高层建筑都通过这里写蓝图，写屋顶的同时向 {@link XiaBlueprintQA} 登记检查矩形，
 * 从流程上避免 D6 中"先盖屋顶、后面 airBox 又把屋顶清掉"的事故再次发生。
 */
public final class XiaArchKit {
    private XiaArchKit() {}

    public static final String RAMMED = XiaKeys.st("rammed_earth");
    public static final String RAMMED_PLASTER = XiaKeys.st("pale_daub_wall");
    public static final String MUD = XiaKeys.st("mud_wall");
    public static final String PALE = XiaKeys.st("pale_daub_wall");
    public static final String WATTLE = XiaKeys.wattle(true, true, true, true);
    public static final String THATCH = XiaKeys.st("thatch_block");
    public static final String PLANK = XiaKeys.mc("oak_planks");
    public static final String PLANK_SLAB_TOP = XiaKeys.mcProps("oak_slab", "type=top", "waterlogged=false");
    public static final String PLANK_SLAB_BOTTOM = XiaKeys.mcProps("oak_slab", "type=bottom", "waterlogged=false");
    public static final String PLANK_STAIRS = XiaKeys.mc("oak_stairs");
    public static final String DARK_X = XiaKeys.darkBeamX();
    public static final String DARK_Y = XiaKeys.darkBeamY();
    public static final String DARK_Z = XiaKeys.darkBeamZ();
    public static final String ROAD = XiaKeys.st("road_soil");
    public static final String RUT_NS = XiaKeys.modProps("rutted_road_soil", "axis=z");
    public static final String RUT_EW = XiaKeys.modProps("rutted_road_soil", "axis=x");
    public static final String COBBLE = XiaKeys.st("surface_cobblestone_block");
    public static final String GRAVEL = XiaKeys.mc("gravel");
    public static final String DIRT_PATH = XiaKeys.mc("dirt_path");

    /** Accepts either a bare id (pale_daub_wall) or a namespaced/stateful id and keeps one namespace. */
    private static String bareId(String id) {
        int colon = id.indexOf(':');
        if (colon >= 0) id = id.substring(colon + 1);
        int bracket = id.indexOf('[');
        if (bracket >= 0) id = id.substring(0, bracket);
        return id;
    }

    public static String axisWall(String id, boolean alongX) {
        String block = bareId(id);
        return switch (block) {
            case "wattle_daub_wall" -> XiaKeys.wattle(!alongX, alongX, !alongX, alongX);
            case "mud_wall", "pale_daub_wall", "formwork_earth_wall" -> XiaKeys.st(block);
            default -> XiaKeys.modProps(block, "axis=" + (alongX ? "x" : "z"));
        };
    }

    public static String stairs(String blockId, XiaDir facing, String half, String shape) {
        return XiaKeys.modProps(blockId, "facing=" + facing.key(), "half=" + half,
                "shape=" + shape, "waterlogged=false");
    }

    public static void fill(XiaBlueprint bp, int x0, int y0, int z0, int x1, int y1, int z1, String key) {
        if (x0 > x1) { int t = x0; x0 = x1; x1 = t; }
        if (y0 > y1) { int t = y0; y0 = y1; y1 = t; }
        if (z0 > z1) { int t = z0; z0 = z1; z1 = t; }
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                for (int y = y0; y <= y1; y++)
                    bp.put(x, y, z, key);
    }

    public static void airBox(XiaBlueprint bp, int x0, int y0, int z0, int x1, int y1, int z1) {
        XiaBuildUtil.airBox(bp, x0, y0, z0, x1, y1, z1);
    }

    public static void ground(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y, String key) {
        fill(bp, x0, y, z0, x1, y, z1, key);
    }

    /** 1 格厚矩形墙圈。alongX 时 X 向墙用 axis=x 的方块，Z 向墙用 axis=z。 */
    public static void outlineAxis(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y0, int y1, String blockId) {
        String kx = axisWall(blockId, true);
        String kz = axisWall(blockId, false);
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                bp.put(x, y, z0, kx);
                bp.put(x, y, z1, kx);
            }
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                bp.put(x0, y, z, kz);
                bp.put(x1, y, z, kz);
            }
        }
    }

    public static void outline(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y0, int y1, String key) {
        for (int y = y0; y <= y1; y++) {
            if (key.contains("axis=") || key.startsWith("forgeborneodyssey:wattle_daub")) {
                outlineAxis(bp, x0, x1, z0, z1, y, y, key.contains("axis=") ? key.replaceAll("axis=[xz]", "axis=%s") : key);
            } else {
                XiaBuildUtil.wallOutline(bp, x0, x1, z0, z1, y, y, key);
            }
        }
    }

    /** 柱：使用深色木梁竖置，渲染效果比细柱更像夏代木骨。 */
    public static void post(XiaBlueprint bp, int x, int z, int y0, int y1, boolean dark) {
        String key = dark ? DARK_Y : XiaKeys.modProps("timber_pillar", "axis=y", "north=false", "east=false", "south=false", "west=false");
        for (int y = y0; y <= y1; y++) bp.put(x, y, z, key);
    }

    public static void beamX(XiaBlueprint bp, int x0, int x1, int y, int z) {
        for (int x = x0; x <= x1; x++) bp.put(x, y, z, DARK_X);
    }

    public static void beamZ(XiaBlueprint bp, int x, int y, int z0, int z1) {
        for (int z = z0; z <= z1; z++) bp.put(x, y, z, DARK_Z);
    }

    /** 木骨泥墙：地栿/夯土墙脚 + 泥墙墙身 + 木柱与顶梁。 */
    public static void timberFrameWalls(XiaBlueprint bp, int x0, int x1, int z0, int z1, int yBase, int wallH, int bay, String infill) {
        String kx = axisWall(infill, true);
        String kz = axisWall(infill, false);
        for (int y = yBase; y < yBase + wallH; y++) {
            boolean base = y == yBase;
            String kx2 = base ? XiaKeys.st("formwork_earth_wall") : kx;
            String kz2 = base ? XiaKeys.st("formwork_earth_wall") : kz;
            for (int x = x0; x <= x1; x++) {
                bp.put(x, y, z0, kx2);
                bp.put(x, y, z1, kx2);
            }
            for (int z = z0; z <= z1; z++) {
                bp.put(x0, y, z, kz2);
                bp.put(x1, y, z, kz2);
            }
        }
        // vertical posts every bay cells on outer wall line, including corners
        for (int x = x0; x <= x1; x += bay) {
            int xx = Math.min(x, x1 - ((x1 - x0) % bay == 0 ? bay : 0));
            post(bp, xx, z0, yBase, yBase + wallH - 1, true);
            post(bp, xx, z1, yBase, yBase + wallH - 1, true);
        }
        post(bp, x1, z0, yBase, yBase + wallH - 1, true);
        post(bp, x1, z1, yBase, yBase + wallH - 1, true);
        for (int z = z0 + bay; z < z1; z += bay) {
            post(bp, x0, z, yBase, yBase + wallH - 1, true);
            post(bp, x1, z, yBase, yBase + wallH - 1, true);
        }
        // top ring beam
        beamX(bp, x0, x1, yBase + wallH - 1, z0);
        beamX(bp, x0, x1, yBase + wallH - 1, z1);
        beamZ(bp, x0, yBase + wallH - 1, z0 + 1, z1 - 1);
        beamZ(bp, x1, yBase + wallH - 1, z0 + 1, z1 - 1);
    }

    /** 在沿 X 的墙(固定 z)上开一个窗，替换为木格窗。 */
    public static void windowAlongX(XiaBlueprint bp, int x, int y, int z) {
        bp.put(x, y, z, XiaKeys.lattice(XiaDir.NORTH));
    }

    public static void windowAlongZ(XiaBlueprint bp, int x, int y, int z) {
        bp.put(x, y, z, XiaKeys.lattice(XiaDir.WEST));
    }

    /** 一樘单格稻草门（下+上两格），位于沿 X 的墙的 z 处。 */
    public static void strawDoorZ(XiaBlueprint bp, int x, int z, int yBottom, XiaDir facing, String hinge) {
        bp.put(x, yBottom, z, XiaKeys.strawDoor(facing, true, hinge));
        bp.put(x, yBottom + 1, z, XiaKeys.strawDoor(facing, false, hinge));
    }

    public static void strawDoorX(XiaBlueprint bp, int x, int z, int yBottom, XiaDir facing, String hinge) {
        bp.put(x, yBottom, z, XiaKeys.strawDoor(facing, true, hinge));
        bp.put(x, yBottom + 1, z, XiaKeys.strawDoor(facing, false, hinge));
    }

    /** 三格宽的木门/板门，用于高等级院落与宫殿门塾。 */
    public static void wideDoorZ(XiaBlueprint bp, int cx, int z, int yBottom, int width, XiaDir facing) {
        for (int dx = -(width / 2); dx <= width / 2; dx++) {
            bp.put(cx + dx, yBottom, z, XiaKeys.door(facing, true, false));
            bp.put(cx + dx, yBottom + 1, z, XiaKeys.door(facing, false, false));
        }
    }

    public static void putMat(XiaBlueprint bp, int x, int y, int z) {
        bp.put(x, y, z, XiaKeys.modProps("straw_mat", "facing=south", "part=foot", "occupied=false"));
    }

    public static void putPot(XiaBlueprint bp, int x, int y, int z, String raw) {
        bp.put(x, y, z, potKey(raw));
    }

    public static String potKey(String raw) {
        if (raw.startsWith(XiaKeys.MOD) || raw.startsWith(XiaKeys.MC)) return raw;
        return switch (raw) {
            case "loom_placeholder", "loom" -> XiaKeys.modProps("loom", "wood=oak", "facing=south");
            case "loom_n", "loom_facing_north" -> XiaKeys.modProps("loom", "wood=oak", "facing=north");
            case "pottery_wheel" -> XiaKeys.modProps("pottery_wheel", "wood=oak");
            case "drying_rack" -> XiaKeys.st("drying_rack");
            case "drying_rack_e" -> XiaKeys.st("drying_rack");
            case "drying_rack_w" -> XiaKeys.st("drying_rack");
            case "wood_trough" -> XiaKeys.modProps("wood_trough", "facing=east");
            case "quern" -> XiaKeys.st("quern");
            case "quern_n" -> XiaKeys.st("quern");
            case "stone_mortar" -> XiaKeys.st("stone_mortar");
            case "grindstone" -> XiaKeys.st("grindstone");
            case "bellows" -> XiaKeys.modProps("xia_furnace_bellows", "facing=north", "part=1");
            case "hide_frame" -> XiaKeys.modProps("hide_frame", "stage=0");
            case "tannery_vat" -> XiaKeys.st("tannery_vat");
            case "pit_kiln" -> XiaKeys.modProps("pit_kiln", "facing=south", "stage=0");
            case "xia_furnace" -> XiaKeys.modProps("xia_furnace", "facing=south");
            case "xia_furnace_part" -> XiaKeys.modProps("xia_furnace_part", "part=1");
            default -> XiaKeys.st(raw);
        };
    }

    // ---------------------------------------------------------------- roofs (with QA registration)

    static void hallColumn(XiaBlueprint bp, int x, int z, int foot, int head) {
        bp.put(x, foot, z, XiaKeys.st("hall_foot"));
        fill(bp, x, foot + 1, z, x, head - 2, z, XiaKeys.st("hall_post"));
        bp.put(x, head - 1, z, XiaKeys.st("hall_capital"));
        bp.put(x, head, z, XiaKeys.st("hall_beam"));
    }

    /** 四坡薄茅顶，每升一格在下方设一道承檩。 */
    static void hallRoof(XiaBlueprint bp, String label, int x0, int x1, int z0, int z1, int base) {
        XiaBlueprintQA.registerRoof(label, x0, x1, z0, z1, base);
        boolean alongX = x1 - x0 > z1 - z0;
        int ridge = Math.min(x1 - x0, z1 - z0) / 2;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            int r = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
            int y = base + r / 2;
            if (r == 0) {
                XiaDir face = z == z0 ? XiaDir.NORTH : z == z1 ? XiaDir.SOUTH :
                        x == x0 ? XiaDir.WEST : XiaDir.EAST;
                bp.put(x, y, z, XiaKeys.modProps("hall_eave", "facing=" + face.key()));
            } else {
                bp.put(x, y, z, XiaArchKit.THATCH);
                if (r % 2 == 0 || r == ridge) bp.put(x, y - 1, z, XiaKeys.st("hall_beam"));
                if (r == ridge) bp.put(x, y + 1, z, XiaKeys.ridgeCap(alongX));
                else if (r % 2 == 1) bp.put(x, y + 1, z, XiaKeys.st("hall_thatch"));
            }
        }
    }

    public static void hipRoof(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase) {
        XiaRoofBuilder.hipRoof(bp, xa, xb, za, zb, yBase);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void pyramidRoof(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase) {
        XiaRoofBuilder.hipRoof(bp, xa, xb, za, zb, yBase);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void gableRoof(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase,
                                 boolean ridgeAlongX, String gableKey) {
        XiaRoofBuilder.gableRoof(bp, xa, xb, za, zb, yBase, ridgeAlongX, gableKey, true);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void leanToRoof(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase, XiaDir highDir) {
        XiaRoofBuilder.leanToRoof(bp, xa, xb, za, zb, yBase, highDir);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    public static void skirtRoof(XiaBlueprint bp, String label, int xa, int xb, int za, int zb, int yBase, int rStop, boolean fillCore) {
        XiaRoofBuilder.skirtRoof(bp, xa, xb, za, zb, yBase, rStop, fillCore);
        XiaBlueprintQA.registerRoof(label, Math.min(xa, xb), Math.max(xa, xb), Math.min(za, zb), Math.max(za, zb), yBase);
    }

    // ---------------------------------------------------------------- ground / yard details

    public static void tree(XiaBlueprint bp, int x, int z, int salt) {
        int gy = XiaTerrain.height(x, z);
        if (!XiaKeys.GRASS.equals(bp.getKey(x, gy, z))) return;
        int kind = XiaCapitalLayout.randInt(x, z, salt, 3);
        String log = kind == 0 ? "birch_log" : "oak_log";
        String leaves = kind == 0 ? "birch_leaves" : "oak_leaves";
        XiaBuildUtil.oak(bp, x, z, gy, 4 + (salt & 1), salt, log, leaves);
    }

    public static void flowerPatch(XiaBlueprint bp, int x0, int x1, int z0, int z1, int salt) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int gy = XiaTerrain.height(x, z);
                if (!XiaKeys.GRASS.equals(bp.getKey(x, gy, z))) continue;
                int r = XiaCapitalLayout.randInt(x, z, salt, 23);
                String k = switch (r) {
                    case 0, 1, 2 -> XiaKeys.SHORT_GRASS;
                    case 3 -> XiaKeys.DANDELION;
                    case 4 -> XiaKeys.POPPY;
                    case 5 -> XiaKeys.CORNFLOWER;
                    case 6 -> XiaKeys.FERN;
                    default -> null;
                };
                if (k != null) bp.put(x, gy + 1, z, k);
            }
        }
    }
}
