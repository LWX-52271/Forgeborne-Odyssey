package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/** 一号宫院。南侧与宫城门台共用门洞，东西庑的进深从中轴向外量。 */
final class AudienceCourt {
    private static final int AXIS = -68;
    private static final int[] SIDES = {-1, 1};
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String FOOT = XiaKeys.st("hall_plinth");
    private static final String CAP = XiaKeys.st("hall_coping");
    private final XiaBlueprint bp;

    private AudienceCourt(XiaBlueprint bp) { this.bp = bp; }

    static void build(XiaBlueprint bp, int west, int east, int north, int south) {
        AudienceCourt court = new AudienceCourt(bp);
        court.walls(west, east, north, south);
        court.gate();
        court.postern(east);
        for (int side : SIDES) court.gallery(side);
    }

    private void fill(int x, int y, int z, int x1, int y1, int z1, String state) {
        XiaBuildUtil.fill(bp, x, y, z, x1, y1, z1, state);
    }

    private void walls(int west, int east, int north, int south) {
        for (int y = 1; y <= 5; y++) {
            String layer = switch (y) {
                case 1 -> FOOT;
                case 2 -> XiaArchKit.RAMMED;
                case 5 -> CAP;
                default -> XiaKeys.st("formwork_earth_wall");
            };
            fill(west, y, north, east, y, north + 1, layer);
            // 门台占据中间 47 格，院墙只砌到台侧，避免封堵上下两层门道。
            fill(west, y, south - 1, AXIS - 24, y, south, layer);
            fill(AXIS + 24, y, south - 1, east, y, south, layer);
            for (int x : new int[]{west, east - 1})
                fill(x, y, north + 2, x + 1, y, south - 2, layer);
        }
        for (int side : SIDES) {
            int x = AXIS + side * 42;
            for (int z = north + 2; z <= south - 2; z += 12) {
                if (side > 0 && Math.abs(z - 18) <= 3) continue;
                bp.put(x, 1, z, FOOT);
                fill(x, 2, z, x, 3, z, XiaArchKit.RAMMED);
                bp.put(x, 4, z, CAP);
            }
        }
    }

    private void column(int x, int z, int head) {
        XiaArchKit.hallColumn(bp, x, z, 1, head);
    }

    static void forecourt(XiaBlueprint bp) {
        AudienceCourt court = new AudienceCourt(bp);
        for (int side : SIDES) {
            court.approach(side);
            court.pavilion(side);
            court.altar(AXIS + side * 10);
            court.tree(AXIS + side * 25, -38, side, 8);
            court.tree(AXIS + side * 25, 30, -side, 7);
            for (int z : new int[]{-30, -14, 12, 32}) court.lamp(AXIS + side * 13, z);
            court.lamp(AXIS + side * 10, 40);
        }
        // 保留原井筒和井底水源，井架沿南北跨过井口。
        for (int z : new int[]{26, 30}) court.column(-75, z, 4);
        court.fill(-75, 4, 26, -75, 4, 30, BEAM);
        bp.put(-75, 4, 28, XiaKeys.st("court_well_axle[facing=north]"));
        for (int z : new int[]{27, 29})
            for (int x : new int[]{-76, -74}) bp.put(x, 1, z, XiaKeys.slab("rammed_earth_slab", "bottom"));
    }

    private void approach(int side) {
        int rim = AXIS + side * 5, drain = rim + side;
        for (int z = -45; z <= 42; z++) {
            // 石边外侧留半格浅沟，亭前、便门、井旁和踏道口平接。
            boolean crossing = z <= -36 || Math.abs(z - 2) <= 2 || Math.abs(z - 18) <= 1
                    || Math.abs(z - 28) <= 2 || z >= 35;
            bp.put(rim, 0, z, "minecraft:andesite");
            bp.put(drain, 0, z, crossing ? CAP : "minecraft:cobblestone_slab[type=bottom,waterlogged=false]");
            if (z > -44 && z < 35) {
                bp.put(rim - side, 0, z, XiaArchKit.ROAD);
                bp.put(rim - 2 * side, 0, z, XiaArchKit.ROAD);
            }
        }
        fill(AXIS + 7 * side, 0, 1, AXIS + 20 * side, 0, 3, XiaArchKit.ROAD);
        for (int z : new int[]{0, 4})
            fill(AXIS + 7 * side, 0, z, AXIS + 21 * side, 0, z, CAP);
    }

    private void pavilion(int side) {
        int x = AXIS + 26 * side;
        XiaDir inward = side < 0 ? XiaDir.EAST : XiaDir.WEST;
        // 路土仅高 15/16，台基和踏步下换整格夯土。
        fill(x - 4, 0, -2, x + 4, 0, 6, XiaArchKit.RAMMED);
        fill(x - 4, 1, -2, x + 4, 1, 6, FOOT);
        fill(x - 3, 1, -1, x + 3, 1, 5, "minecraft:spruce_planks");
        int step = x - 5 * side;
        fill(step, 0, 1, step, 0, 3, XiaArchKit.RAMMED);
        fill(step, 1, 1, step, 1, 3, XiaKeys.stair("rammed_earth_stairs", inward.opposite(), "bottom"));
        for (int s : SIDES) {
            int post = x + 3 * s;
            for (int z : new int[]{-1, 5}) XiaArchKit.hallColumn(bp, post, z, 2, 6);
            fill(post, 6, -2, post, 6, 6, BEAM);
            int end = 2 + s * 3;
            fill(x - 4, 6, end, x + 4, 6, end, BEAM);
            fill(x - 2, 2, end, x + 2, 2, end, XiaKeys.slab("rammed_earth_slab", "bottom"));
            bp.put(x + 2 * side, 2, 2 + s, XiaKeys.st("hall_seat"));
            bp.put(x + side, 2, 2 + s, XiaKeys.st("hall_table[facing=" + inward.key() + "]"));
        }
        int front = x - 3 * side;
        fill(front, 6, 0, front, 6, 4, XiaKeys.st("hall_lintel[facing=" + inward.key() + "]"));
        fill(x - 3, 7, 2, x + 3, 7, 2, BEAM);
        fill(x, 7, -1, x, 7, 5, BEAM);
        // 背面坐槛中央嵌漆屏，两侧仍可从长庑看进亭内。
        int rear = x + 3 * side;
        fill(rear, 2, 0, rear, 2, 4, BEAM);
        for (int z = 1; z <= 3; z++) {
            fill(rear, 3, z, rear, 5, z, XiaKeys.st("hall_panel[facing=" + inward.key() + "]"));
            bp.put(rear, 4, z, XiaKeys.st((z == 2 ? "hall_seal" : "hall_wings") + "[facing=" + inward.key() + "]"));
        }
        bp.put(rear, 3, 0, XiaKeys.st("white_pottery_dou"));
        bp.put(rear, 3, 4, XiaKeys.st("bronze_jue"));
        XiaArchKit.hallRoof(bp, side < 0 ? "Q_NO1_PAVILION_W" : "Q_NO1_PAVILION_E", x - 5, x + 5, -3, 7, 7);
    }

    private void altar(int x) {
        fill(x - 3, 1, -42, x + 3, 1, -38, FOOT);
        fill(x - 2, 2, -42, x + 2, 2, -40, CAP);
        String step = XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom");
        fill(x - 1, 1, -37, x + 1, 1, -37, step);
        fill(x - 1, 2, -39, x + 1, 2, -39, step);
        bp.put(x, 3, -41, XiaKeys.st("hall_lintel[facing=south]"));
        bp.put(x, 4, -41, XiaKeys.st("bronze_ding"));
        for (int s : SIDES) {
            bp.put(x + s * 2, 3, -41, XiaKeys.st("jade_cong"));
            bp.put(x + s, 3, -40, XiaKeys.st("white_pottery_dou"));
            bp.put(x + s * 2, 2, -38, XiaKeys.st("lacquer_tray"));
        }
    }

    private void lamp(int x, int z) {
        bp.put(x, 1, z, XiaKeys.st("hall_foot"));
        bp.put(x, 2, z, XiaKeys.st("hall_post"));
        bp.put(x, 3, z, XiaKeys.st("hall_capital"));
        bp.put(x, 4, z, XiaKeys.modProps("grease_torch", "lit=true", "facing=up"));
    }

    private void tree(int x, int z, int lean, int height) {
        // 院内地面已整平到 Y=0，不能按原始地形高度栽树。
        fill(x - 1, 0, z - 1, x + 1, 0, z + 1, XiaKeys.GRASS);
        fill(x, 1, z, x, height, z, XiaKeys.log("oak_log", "y"));
        for (int s : SIDES) {
            int y = height - (s == lean ? 2 : 3);
            fill(x + s, y, z, x + 2 * s, y, z, XiaKeys.log("oak_wood", "x"));
            bp.put(x + 2 * s, y + 1, z, XiaKeys.log("oak_log", "y"));
            bp.put(x + s, 1, z + lean * s, XiaKeys.leaves("azalea_leaves"));
        }
        crown(x + 2 * lean, height, z - 1, 3);
        crown(x - 2 * lean, height - 1, z + 1, 2);
        crown(x, height + 1, z, 3);
    }

    private void crown(int x, int y, int z, int radius) {
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++)
            for (int dy = -1; dy <= 1; dy++) {
                if (dx * dx + dz * dz + 4 * dy * dy > radius * radius + 1) continue;
                if (XiaKeys.AIR.equals(bp.getKey(x + dx, y + dy, z + dz))
                        || bp.getId(x + dx, y + dy, z + dz) == XiaBlueprint.UNSET)
                    bp.put(x + dx, y + dy, z + dz, XiaKeys.leaves("oak_leaves"));
            }
    }

    private void gate() {
        // 门廊向庭内挑出，南檐止于宫城门楼北檐之下。
        for (int side : SIDES) {
            int jamb = AXIS + side * 2;
            fill(jamb, 1, 42, jamb, 4, 46, BEAM);
            fill(jamb, 1, 40, jamb, 3, 41,
                    XiaKeys.modProps("hall_door_leaf", side < 0 ? "facing=east" : "facing=west"));
            for (int bay : new int[]{3, 9}) {
                int x = AXIS + side * bay;
                column(x, 36, 6);
                column(x, 41, 6);
                fill(x, 6, 35, x, 6, 42, BEAM);
                bp.put(x, 7, 38, BEAM);
            }
            for (int i = 4; i <= 8; i++) {
                int x = AXIS + side * i;
                bp.put(x, 1, 42, FOOT);
                fill(x, 2, 42, x, 4, 42, i == 4 || i == 8 ? BEAM : XiaArchKit.PALE);
                bp.put(x, 5, 42, CAP);
            }
        }
        fill(AXIS - 1, 4, 42, AXIS + 1, 4, 42, XiaKeys.st("hall_lintel"));
        fill(AXIS - 2, 5, 42, AXIS + 2, 5, 42, BEAM);
        for (int z : new int[]{36, 41}) fill(AXIS - 10, 6, z, AXIS + 10, 6, z, BEAM);
        fill(AXIS - 2, 6, 36, AXIS + 2, 6, 36, XiaKeys.st("hall_lintel"));
        XiaArchKit.hallRoof(bp, "Q_NO1_GATE", AXIS - 11, AXIS + 11, 34, 42, 7);
    }

    private void postern(int east) {
        for (int z = 17; z <= 19; z++) {
            fill(east - 1, 1, z, east - 1, 3, z, XiaKeys.AIR);
            bp.put(east, 1, z, XiaKeys.door(XiaDir.EAST, true, false));
            bp.put(east, 2, z, XiaKeys.door(XiaDir.EAST, false, false));
            bp.air(east, 3, z);
        }
        for (int z : new int[]{16, 20}) {
            fill(east - 1, 1, z, east, 5, z, BEAM);
            column(east + 2, z, 5);
            fill(east, 5, z, east + 2, 5, z, BEAM);
        }
        fill(east, 4, 17, east, 4, 19, XiaKeys.st("hall_lintel[facing=east]"));
        fill(east + 2, 5, 15, east + 2, 5, 21, BEAM);
        XiaArchKit.hallRoof(bp, "Q_NO1_EAST_GATE", east - 1, east + 3, 13, 23, 6);
    }

    private void gallery(int side) {
        int front = AXIS + side * 34, back = AXIS + side * 41;
        int left = Math.min(front, back), right = Math.max(front, back);
        fill(left, 0, -48, right, 0, 30, XiaArchKit.RAMMED);
        fill(front, 0, -48, front, 0, 30, CAP);
        for (int z = -48; z <= 30; z++) {
            int offset = Math.abs(z - 18);
            boolean opening = side > 0 && offset <= 1;
            boolean frame = (z % 6 == 0 && !opening) || (side > 0 && offset == 3);
            if (frame) {
                column(front, z, 5);
                fill(back, 1, z, back, 5, z, BEAM);
                fill(left, 5, z, right, 5, z, BEAM);
                fill(AXIS + side * 36, 6, z, AXIS + side * 39, 6, z, BEAM);
            } else if (side > 0 && offset == 2) {
                fill(back, 1, z, back, 4, z, BEAM);
            } else if (opening) {
                bp.put(back, 4, z, XiaKeys.st("hall_lintel[facing=west]"));
                fill(front, 0, z, back + side, 0, z, XiaArchKit.ROAD);
            } else {
                bp.put(back, 1, z, FOOT);
                fill(back, 2, z, back, 4, z, XiaArchKit.PALE);
                if (Math.abs(z % 6) >= 2 && Math.abs(z % 6) <= 4)
                    fill(back, 3, z, back, 4, z, XiaKeys.lattice(side < 0 ? XiaDir.EAST : XiaDir.WEST));
            }
        }
        for (int x : new int[]{front, back}) fill(x, 5, -49, x, 5, 31, BEAM);
        XiaArchKit.hallRoof(bp, side < 0 ? "Q_NO1_W_GALLERY" : "Q_NO1_E_GALLERY", left - (side < 0 ? 1 : 2),
                right + (side < 0 ? 2 : 1), -50, 32, 6);
    }
}
