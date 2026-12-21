package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/** 王寝。正脊中心为原点，南为正，台面 Y=2，院面 Y=0。 */
final class RearResidence {
    private static final int X = -68, Z = -168;
    private static final int[] SIDES = {-1, 1};
    private static final int[] BAYS = {-18, -12, -6, -2, 2, 6, 12, 18};
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String FOOT = XiaKeys.st("hall_plinth");
    private static final String CAP = XiaKeys.st("hall_coping");
    private static final String PALE = XiaArchKit.PALE;
    private static final String TORCH = XiaKeys.modProps("grease_torch", "lit=true", "facing=up");
    private final XiaBlueprint bp;

    private RearResidence(XiaBlueprint bp) { this.bp = bp; }

    static void build(XiaBlueprint bp) {
        RearResidence r = new RearResidence(bp);
        r.terrace();
        r.frame();
        r.chambers();
        r.court();
        for (int side : SIDES) r.wing(side);
        r.gable();
    }

    private void at(int x, int y, int z, String state) {
        bp.put(X + x, y, Z + z, state);
    }

    private void fill(int x, int y, int z, int x1, int y1, int z1, String state) {
        XiaBuildUtil.fill(bp, X + x, y, Z + z, X + x1, y1, Z + z1, state);
    }

    private static String facing(String name, XiaDir face) {
        return XiaKeys.modProps(name, "facing=" + face.key());
    }

    private void terrace() {
        fill(-22, 1, -12, 22, 2, 12, XiaArchKit.RAMMED);
        for (int s : SIDES) {
            fill(-22, 1, s * 12, 22, 1, s * 12, FOOT);
            fill(-22, 2, s * 12, 22, 2, s * 12, CAP);
            fill(22 * s, 1, -12, 22 * s, 1, 12, FOOT);
            fill(22 * s, 2, -12, 22 * s, 2, 12, CAP);
        }
        fill(-17, 2, -7, 17, 2, 7, "minecraft:spruce_planks");
        fill(-5, 1, 13, 5, 1, 13, XiaArchKit.RAMMED);
        for (int i = 0; i < 2; i++) {
            int y = 2 - i, z = 13 + i;
            fill(-5, y, z, 5, y, z, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
            for (int s : SIDES) {
                fill(s * 6, 1, z, s * 6, y, z, CAP);
                at(s * 6, y + 1, z, XiaKeys.slab("rammed_earth_slab", "bottom"));
            }
        }
    }

    private void frame() {
        for (int s : SIDES) {
            int z = s * 8;
            for (int x = -18; x <= 18; x++) {
                int d = Math.abs(x);
                if (s > 0 && d < 2) {
                    at(x, 5, z, facing("hall_lintel", XiaDir.SOUTH));
                    fill(x, 6, z, x, 7, z, XiaKeys.st("hall_light"));
                } else {
                    at(x, 3, z, BEAM);
                    fill(x, 4, z, x, 7, z, PALE);
                    if (d == 4 || d >= 8 && d <= 10 || d >= 14 && d <= 16)
                        fill(x, 4, z, x, 6, z, XiaKeys.lattice(s > 0 ? XiaDir.SOUTH : XiaDir.NORTH));
                }
            }
            fill(-23, 8, z, 23, 8, z, BEAM);
            for (int x : BAYS) fill(x, 3, z, x, 7, z, BEAM);
            for (int k = -7; k <= 7; k++) {
                int x = 18 * s;
                at(x, 3, k, BEAM);
                fill(x, 4, k, x, 7, k, k % 4 == 0 ? BEAM : PALE);
                if (Math.abs(k) % 4 == 2)
                    fill(x, 4, k, x, 6, k, XiaKeys.lattice(s > 0 ? XiaDir.EAST : XiaDir.WEST));
            }
            for (int k : new int[]{-8, 0, 8})
                XiaArchKit.hallColumn(bp, X + 21 * s, Z + k, 3, 8);
            fill(s * 21, 8, -10, s * 21, 8, 10, BEAM);
        }
        XiaArchKit.wideDoorZ(bp, X, Z + 8, 3, 3, XiaDir.SOUTH);
        for (int x : BAYS) {
            XiaArchKit.hallColumn(bp, X + x, Z + 10, 3, 8);
            fill(x, 8, -11, x, 8, 11, BEAM);
        }
        fill(-21, 8, 10, 21, 8, 10, BEAM);
        fill(-23, 8, 0, 23, 8, 0, BEAM);
    }

    /** 薄双坡茅顶。山墙落在殿身两端，挑出部分下方保留侧廊。 */
    private void gable() {
        XiaBlueprintQA.registerRoof("Q_REAR_HALL_ROOF", X - 24, X + 24, Z - 12, Z + 12, 9);
        for (int z = -12; z <= 12; z++) {
            int r = 12 - Math.abs(z), y = 9 + r / 2;
            for (int side : SIDES) {
                int x = 18 * side;
                if (y > 9) fill(x, 9, z, x, y - 1, z, z % 4 == 0 ? BEAM : PALE);
                if (Math.abs(z) <= 2 && z != 0)
                    fill(x, 10, z, x, 12, z, facing("hall_light", side > 0 ? XiaDir.EAST : XiaDir.WEST));
            }
            if (r % 2 == 0 && r > 0) fill(-23, y - 1, z, 23, y - 1, z, BEAM);
            String cover = r == 0 ? facing("hall_eave", z > 0 ? XiaDir.SOUTH : XiaDir.NORTH) : XiaArchKit.THATCH;
            fill(-24, y, z, 24, y, z, cover);
            if (r % 2 == 1) fill(-24, y + 1, z, 24, y + 1, z, XiaKeys.st("hall_thatch"));
            if (z == 0) fill(-24, y + 1, z, 24, y + 1, z, XiaKeys.ridgeCap(true));
        }
        for (int x : BAYS) {
            fill(x, 9, 0, x, 14, 0, BEAM);
            for (int i = 1; i <= 5; i++) {
                int span = 12 - 2 * i;
                for (int s : SIDES) fill(x, 8 + i, s * span, x, 8 + i, s * (span - 2), BEAM);
            }
        }
    }

    // 草席要有配对的床头与床尾。聚落核心只按床尾计数。
    private void bed(int x, int y, int z, XiaDir dir) {
        String face = "facing=" + dir.key();
        at(x, y, z, XiaKeys.modProps("straw_mat", face, "part=foot", "occupied=false"));
        at(x + dir.dx, y, z + dir.dz, XiaKeys.modProps("straw_mat", face, "part=head", "occupied=false"));
    }

    private void chambers() {
        // 前堂与寝室以两道侧口相通，正门视线落在漆屏上。
        for (int x = -5; x <= 5; x++) {
            int d = Math.abs(x);
            if (d <= 2) {
                fill(x, 3, 0, x, 6, 0, facing(d == 2 ? "hall_border" : "hall_panel", XiaDir.SOUTH));
                if (d < 2) at(x, 5, 0, facing(d == 0 ? "hall_seal" : "hall_wings", XiaDir.SOUTH));
            }
            at(x, 7, 0, BEAM);
        }
        fill(-2, 3, -6, 2, 3, -3, BEAM);
        fill(-1, 3, -2, 1, 3, -2, "minecraft:spruce_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]");
        fill(-2, 3, -7, 2, 3, -7, BEAM);
        fill(-2, 4, -7, 2, 4, -7, facing("hall_panel", XiaDir.SOUTH));
        fill(-2, 5, -7, 2, 5, -7, facing("hall_border", XiaDir.SOUTH));
        at(0, 5, -7, facing("hall_seal", XiaDir.SOUTH));
        for (int s : SIDES) {
            bed(s, 4, -4, XiaDir.NORTH);
            at(s, 4, -6, facing("palace_headrest", XiaDir.SOUTH));
            at(2 * s, 6, -7, XiaKeys.modProps("grease_torch", "lit=true", "facing=south"));
            at(5 * s, 5, 1, XiaKeys.modProps("grease_torch", "lit=true", s > 0 ? "facing=west" : "facing=east"));
            at(11 * s, 6, -1, XiaKeys.modProps("grease_torch", "lit=true", "facing=north"));
            at(11 * s, 6, 1, XiaKeys.modProps("grease_torch", "lit=true", "facing=south"));
            at(3 * s, 3, -6, facing("palace_coffer", XiaDir.SOUTH));
            at(3 * s, 3, -3, XiaKeys.st("hall_table"));
            for (int z : new int[]{3, 5}) {
                at(s * 4, 3, z, XiaKeys.st("hall_seat"));
                at(s * 3, 3, z, facing("hall_table", s > 0 ? XiaDir.WEST : XiaDir.EAST));
            }
            at(s * 2, 3, 1, XiaKeys.st("white_pottery_dou"));
            // 两侧卧间各留一处门洞通前堂，后排和前排之间可绕过短隔断。
            int x = s * 6;
            for (int z = -7; z <= 7; z++) {
                if (z >= 2 && z <= 4) {
                    fill(x, 6, z, x, 7, z, BEAM);
                } else {
                    fill(x, 3, z, x, 7, z, z % 4 == 0 || z == 1 || z == 5 ? BEAM : PALE);
                    if (z >= -3 && z <= -1) fill(x, 5, z, x, 6, z, facing("hall_light", XiaDir.EAST));
                }
            }
            fill(11 * s, 3, 0, 17 * s, 6, 0, PALE);
            fill(11 * s, 7, 0, 17 * s, 7, 0, BEAM);
            fill(11 * s, 3, 0, 11 * s, 6, 0, BEAM);
            // 核心在相对 X=-12，扫描半径 24。东卧间床尾最远只能到 X=12。
            for (int d : new int[]{8, 10, 12}) {
                bed(s * d, 3, -5, XiaDir.NORTH);
                bed(s * d, 3, 5, XiaDir.SOUTH);
            }
            for (int z : new int[]{-3, -1, 2}) bed(12 * s, 3, z, s > 0 ? XiaDir.EAST : XiaDir.WEST);
            at(16 * s, 3, -6, facing("palace_coffer", XiaDir.SOUTH));
            at(16 * s, 3, 6, XiaKeys.st("storage_pot"));
            at(16 * s, 3, -1, XiaKeys.st("hall_table"));
            at(16 * s, 3, 1, XiaKeys.st("pottery_dou"));
        }
    }

    private void court() {
        // Recess the gate without moving the chambers, side wings, beds or well.
        fill(-5, 1, 31, 5, 4, 32, XiaKeys.AIR);
        fill(-5, 1, 27, 5, 3, 28, XiaArchKit.RAMMED);
        fill(-5, 4, 27, 5, 4, 28, BEAM);
        for (int s : SIDES) {
            fill(5*s, 1, 29, 5*s, 3, 32, XiaArchKit.RAMMED);
            fill(5*s, 4, 29, 5*s, 4, 32, BEAM);
        }
        fill(-2, 0, 15, 2, 0, 32, XiaArchKit.GRAVEL);
        for (int s : SIDES) {
            fill(3 * s, 0, 21, 27 * s, 0, 23, XiaArchKit.ROAD);
            fill(3 * s, 0, 15, 3 * s, 0, 31, CAP);
            int x = 21 * s;
            fill(x - 1, 0, 25, x + 1, 0, 27, XiaKeys.GRASS);
            fill(x, 1, 26, x, 5, 26, XiaKeys.log("oak_log", "y"));
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                int d = dx * dx + dz * dz;
                if (d > 5) continue;
                fill(x + dx, d == 0 ? 6 : 5, 26 + dz, x + dx, d <= 2 ? 7 : 6, 26 + dz, XiaKeys.leaves("oak_leaves"));
            }
            for (int z : new int[]{16, 28}) {
                at(7 * s, 1, z, XiaKeys.st("hall_foot"));
                at(7 * s, 2, z, XiaKeys.st("hall_capital"));
                at(7 * s, 3, z, TORCH);
            }
            XiaArchKit.hallColumn(bp, X + 5 * s, Z + 26, 1, 5);
            fill(5 * s, 5, 25, 5 * s, 5, 29, BEAM);
            fill(2 * s, 1, 27, 2 * s, 4, 28, BEAM);
            garden(s);
        }
        at(-12, 1, 24, XiaKeys.st("storage_pot"));
        at(-13, 1, 24, XiaKeys.st("pottery_basin"));
        at(16, 1, 24, XiaKeys.st("drying_rack"));
        for (int x : new int[]{10, 14}) XiaArchKit.hallColumn(bp, X + x, Z + 24, 1, 4);
        fill(10, 4, 24, 14, 4, 24, BEAM);
        at(12, 4, 24, facing("court_well_axle", XiaDir.EAST));
        XiaBuildUtil.airBox(bp, X - 1, 1, Z + 27, X + 1, 3, Z + 28);
        XiaArchKit.wideDoorZ(bp, X, Z + 28, 1, 3, XiaDir.SOUTH);
        fill(-1, 4, 28, 1, 4, 28, facing("hall_lintel", XiaDir.SOUTH));
        for (int z : new int[]{26, 28}) fill(-6, 5, z, 6, 5, z, BEAM);
        XiaArchKit.hallRoof(bp, "Q_REAR_GATE", X - 7, X + 7, Z + 24, Z + 32, 6);
    }

    private void garden(int side) {
        int x = 32 * side;
        fill(x - 4, 0, -7, x + 4, 0, 5, XiaKeys.GRASS);
        for (int s : SIDES) {
            int z = -1 + 4 * s;
            int trunk = x + s * 2;
            fill(trunk, 1, z, trunk, 6, z, XiaKeys.log("oak_log", "y"));
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                int d = dx * dx + dz * dz;
                if (d > 10) continue;
                fill(trunk + dx, d == 0 ? 7 : 5, z + dz, trunk + dx, d <= 4 ? 8 : 6,
                        z + dz, XiaKeys.leaves("oak_leaves"));
            }
            for (int i = 0; i < 3; i++) at(x + i * s, 1, z - s, XiaKeys.leaves("azalea_leaves"));
            at(x - 2 * s, 1, z, XiaKeys.FERN);
        }
        fill(x - 4, 0, -2, x + 4, 0, 0, XiaArchKit.ROAD);
        fill(x + 3 * side, 0, -2, x + 3 * side, 0, 0, XiaArchKit.RAMMED);
        fill(x + 3 * side, 1, -2, x + 3 * side, 1, 0, "minecraft:spruce_slab[type=bottom,waterlogged=false]");
        for (int i = 1; i <= 2; i++) {
            int sx = side * (22 + i);
            if (i == 1) fill(sx, 1, 2, sx, 1, 4, XiaArchKit.RAMMED);
            fill(sx, 3 - i, 2, sx, 3 - i, 4, XiaKeys.stair("rammed_earth_stairs",
                    side > 0 ? XiaDir.WEST : XiaDir.EAST, "bottom"));
        }
    }

    private void wing(int s) {
        int x = s * 33, front = s * 28;
        XiaDir face = s > 0 ? XiaDir.WEST : XiaDir.EAST;
        fill(x - 5, 0, 16, x + 5, 0, 28, "minecraft:spruce_planks");
        for (int t : SIDES) {
            int wall = x + t * 5;
            for (int z = 16; z <= 28; z++) {
                if (wall == front && Math.abs(z - 22) <= 1) {
                    at(wall, 1, z, XiaKeys.door(face, true, false));
                    at(wall, 2, z, XiaKeys.door(face, false, false));
                    at(wall, 3, z, facing("hall_lintel", face));
                    at(wall, 4, z, BEAM);
                } else {
                    fill(wall, 1, z, wall, 4, z, z == 16 || z == 20 || z == 24 || z == 28 ? BEAM : PALE);
                    if (z == 18 || z == 26) fill(wall, 2, z, wall, 3, z, XiaKeys.lattice(t > 0 ? XiaDir.EAST : XiaDir.WEST));
                }
            }
            int end = 22 + 6 * t;
            fill(x - 4, 1, end, x + 4, 4, end, PALE);
            fill(x - 1, 2, end, x + 1, 3, end, XiaKeys.lattice(t > 0 ? XiaDir.SOUTH : XiaDir.NORTH));
            fill(x - 6, 5, end, x + 6, 5, end, BEAM);
            fill(wall, 5, 15, wall, 5, 29, BEAM);
            XiaArchKit.hallColumn(bp, X + 27 * s, Z + 22 + 3 * t, 1, 5);
        }
        fill(27 * s, 5, 18, 27 * s, 5, 26, BEAM);
        for (int dx : new int[]{-2, 0, 2}) bed(x + dx, 1, 19, XiaDir.NORTH);
        at(x + 3 * s, 1, 20, facing("palace_coffer", face));
        at(x + 4 * s, 3, 20, XiaKeys.modProps("grease_torch", "lit=true", "facing=" + face.key()));
        at(x + 3 * s, 1, 26, XiaKeys.st("storage_pot"));
        at(x, 1, 25, facing("hall_table", face));
        at(x + s, 1, 25, XiaKeys.st("hall_seat"));
        XiaArchKit.putPot(bp, X + x, 1, Z + 26, s < 0 ? "loom" : "pottery_li");
        XiaArchKit.hallRoof(bp, s < 0 ? "Q_REAR_W_ROOM" : "Q_REAR_E_ROOM",
                X + x - 7, X + x + 7, Z + 14, Z + 30, 6);
    }
}
