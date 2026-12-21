package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/** 宫城外缘。墙顶 Y=6，南门台 Y=5，角楼台 Y=7。 */
final class PalacePerimeter {
    private static final int AXIS = -68;
    private static final int[] SIDES = {-1, 1};
    private static final int[] BAYS = {-20, -12, -7, -2, 2, 7, 12, 20};
    private static final String FOOT = XiaKeys.st("hall_plinth");
    private static final String CAP = XiaKeys.st("hall_coping");
    private static final String EARTH = XiaArchKit.RAMMED;
    private static final String FORM = XiaKeys.st("formwork_earth_wall");
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String LOW = XiaKeys.slab("rammed_earth_slab", "bottom");
    private static final String TORCH = XiaKeys.modProps("grease_torch", "lit=true", "facing=up");
    private final XiaBlueprint bp;

    private PalacePerimeter(XiaBlueprint bp) { this.bp = bp; }

    static void build(XiaBlueprint bp, int west, int east, int north, int south) {
        PalacePerimeter p = new PalacePerimeter(bp);
        p.wall(XiaDir.NORTH, north, west, east);
        p.wall(XiaDir.SOUTH, south, west, east);
        p.wall(XiaDir.WEST, west, north, south);
        p.wall(XiaDir.EAST, east, north, south);
        p.gate();
        p.tower(west + 2, north + 2, 1, 1, "NW");
        p.tower(east - 2, north + 2, -1, 1, "NE");
        p.tower(east - 2, south - 2, -1, -1, "SE");
        p.tower(west + 2, south - 2, 1, -1, "SW");
    }

    private void fill(int x, int y, int z, int x1, int y1, int z1, String state) {
        XiaBuildUtil.fill(bp, x, y, z, x1, y1, z1, state);
    }

    // 墙段止于墩台，门洞、上层巡道和侧门下行踏步均不叠砌旧墙。
    private void wall(XiaDir out, int edge, int start, int end) {
        for (int k = start + 7; k <= end - 7; k++) {
            if (out == XiaDir.SOUTH && Math.abs(k - AXIS) <= 23) continue;
            if (out.dx != 0 && Math.abs(k) <= 7) continue;
            int x = out.dx == 0 ? k : edge, z = out.dz == 0 ? k : edge;
            // 扶壁沿用旧落点；外城植树会检查墙外五格见方的净空。
            int bay = Math.floorMod(k - start - 10, 14);
            for (int i = 0; i < 3; i++) {
                int px = x - i * out.dx, pz = z - i * out.dz;
                bp.put(px, 1, pz, FOOT);
                fill(px, 2, pz, px, 5, pz, EARTH);
                if (i != 1 && bay >= 2) bp.put(px, 4, pz, FORM);
                bp.put(px, 6, pz, i == 1 ? EARTH : CAP);
            }
            if (out.dx != 0 && Math.abs(k) == 8) continue;
            bp.put(x, 7, z, bay < 3 || bay == 7 || bay == 8 ? CAP : LOW);
            if (bay < 2 && k - bay <= end - 10) {
                int bx = x + out.dx, bz = z + out.dz;
                bp.put(bx, 1, bz, FOOT);
                fill(bx, 2, bz, bx, 4, bz, EARTH);
                bp.put(bx, 5, bz, CAP);
                bp.put(bx, 6, bz, LOW);
            }
        }
    }

    private void gate() {
        fill(AXIS - 23, 1, 42, AXIS + 23, 5, 57, EARTH);
        // 北面贴合 Court 1 门廊，保留其门台原断面。
        fill(AXIS - 23, 5, 42, AXIS + 23, 5, 42, FORM);
        fill(AXIS - 23, 1, 57, AXIS + 23, 1, 57, FOOT);
        fill(AXIS - 23, 3, 57, AXIS + 23, 3, 57, FORM);
        fill(AXIS - 23, 5, 57, AXIS + 23, 5, 57, CAP);
        for (int side : SIDES) {
            int edge = AXIS + 23 * side;
            fill(edge, 1, 42, edge, 1, 57, FOOT);
            fill(edge, 5, 42, edge, 5, 57, CAP);
            String stair = XiaKeys.stair("rammed_earth_stairs", side < 0 ? XiaDir.WEST : XiaDir.EAST, "bottom");
            fill(edge, 6, 48, edge, 6, 49, stair);
            approach(AXIS + side * 16);
            // 外门两翼的夯土扶壁和灯柱。
            for (int offset : new int[]{6, 11, 21}) {
                int x = AXIS + side * offset;
                bp.put(x, 1, 58, FOOT);
                fill(x, 2, 58, x, 4, 58, EARTH);
                bp.put(x, 5, 58, CAP);
                if (offset == 6) bp.put(x, 6, 58, TORCH);
            }
        }
        // 一号院内门廊接 Z=42，不在门道里加装饰或灯柱。
        XiaBuildUtil.airBox(bp, AXIS - 1, 1, 42, AXIS + 1, 3, 57);
        fill(AXIS - 1, 0, 43, AXIS + 1, 0, 59, XiaArchKit.GRAVEL);
        for (int side : SIDES) {
            int x = AXIS + 2 * side;
            fill(x, 1, 43, x, 1, 57, FOOT);
            fill(x, 4, 43, x, 4, 57, BEAM);
            for (int z : new int[]{43, 46, 50, 54, 57}) {
                fill(x, 1, z, x, 3, z, BEAM);
                fill(AXIS - 1, 4, z, AXIS + 1, 4, z, BEAM);
            }
            XiaArchKit.hallColumn(bp, AXIS + side * 3, 58, 1, 5);
        }
        fill(AXIS - 4, 5, 58, AXIS + 4, 5, 58, BEAM);
        fill(AXIS - 2, 5, 58, AXIS + 2, 5, 58, XiaKeys.st("hall_lintel[facing=south]"));
        fill(AXIS - 1, 4, 57, AXIS + 1, 4, 57, XiaKeys.st("hall_lintel[facing=south]"));
        for (int z : new int[]{43, 50}) XiaArchKit.wideDoorZ(bp, AXIS, z, 1, 3, XiaDir.SOUTH);
        gatehouse();
    }

    private void approach(int x) {
        for (int i = 0; i < 5; i++) {
            int y = 5 - i, z = 58 + i;
            fill(x - 4, 0, z, x + 4, 0, z, EARTH);
            if (y > 1) fill(x - 3, 1, z, x + 3, y - 1, z, EARTH);
            fill(x - 3, y, z, x + 3, y, z, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
            for (int side : SIDES) {
                int cheek = x + side * 4;
                fill(cheek, 1, z, cheek, y, z, EARTH);
                bp.put(cheek, y, z, CAP);
                bp.put(cheek, y + 1, z, LOW);
            }
        }
    }

    private void gatehouse() {
        // 前廊八柱，侧门对接东西巡道。两处登台踏道各对一道三格宽开间。
        for (int dx : BAYS) {
            int x = AXIS + dx;
            XiaArchKit.hallColumn(bp, x, 57, 6, 11);
            fill(x, 11, 43, x, 11, 57, BEAM);
            fill(x, 12, 47, x, 12, 53, BEAM);
            fill(x, 13, 49, x, 13, 51, BEAM);
            if (Math.abs(dx) <= 12) bp.put(x, 14, 50, BEAM);
        }
        for (int z : new int[]{45, 54}) {
            XiaDir face = z == 54 ? XiaDir.SOUTH : XiaDir.NORTH;
            for (int i = 1; i < BAYS.length; i++) {
                int a = BAYS[i - 1], b = BAYS[i], center = (a + b) / 2;
                boolean entry = center == 0 || (z == 54 && Math.abs(center) == 16);
                for (int dx = a; dx <= b; dx++) {
                    int x = AXIS + dx;
                    int d = Math.abs(dx - center);
                    if (dx == a || dx == b || (entry && d == 2)) {
                        fill(x, 6, z, x, 10, z, BEAM);
                    } else if (entry && d <= 1) {
                        bp.put(x, 9, z, XiaKeys.st("hall_lintel[facing=" + face.key() + "]"));
                        bp.put(x, 10, z, XiaKeys.lattice(face));
                    } else {
                        bp.put(x, 6, z, BEAM);
                        fill(x, 7, z, x, 10, z, XiaArchKit.PALE);
                        if (d <= 1) fill(x, 7, z, x, 9, z, XiaKeys.lattice(face));
                    }
                }
            }
        }
        for (int z : new int[]{45, 54, 57}) fill(AXIS - 21, 11, z, AXIS + 21, 11, z, BEAM);
        for (int side : SIDES) {
            int x = AXIS + 20 * side;
            for (int z = 46; z <= 53; z++) {
                if (z >= 48 && z <= 50) fill(x, 9, z, x, 10, z, BEAM);
                else fill(x, 6, z, x, 10, z, z == 47 || z == 51 ? BEAM : XiaArchKit.PALE);
            }
            for (int z : new int[]{47, 50, 53})
                XiaArchKit.putMat(bp, AXIS + (side < 0 ? -12 : 10), 6, z);
            XiaArchKit.putPot(bp, AXIS + side * 16, 6, 46, side < 0 ? "pottery_dou" : "pottery_li");
            XiaArchKit.putPot(bp, AXIS + side * 18, 6, 53, side < 0 ? "storage_pot" : "bronze_ding");
        }
        XiaArchKit.hallRoof(bp, "Q_MAIN_GATE", AXIS - 24, AXIS + 24, 42, 58, 12);
    }

    private void tower(int x, int z, int inwardX, int inwardZ, String tag) {
        fill(x - 4, 1, z - 4, x + 4, 1, z + 4, FOOT);
        fill(x - 4, 2, z - 4, x + 4, 6, z + 4, EARTH);
        for (int s : SIDES) {
            fill(x - 3, 4, z + s * 4, x + 3, 4, z + s * 4, FORM);
            fill(x + s * 4, 4, z - 3, x + s * 4, 4, z + 3, FORM);
        }
        fill(x - 4, 7, z - 4, x + 4, 7, z + 4, CAP);
        fill(x - 3, 7, z - 3, x + 3, 7, z + 3, "minecraft:spruce_planks");
        for (int s : SIDES) {
            int px = x + s * 3, pz = z + s * 3;
            for (int t : SIDES) XiaArchKit.hallColumn(bp, px, z + t * 3, 8, 12);
            fill(px, 12, z - 5, px, 12, z + 5, BEAM);
            fill(x - 5, 12, pz, x + 5, 12, pz, BEAM);
            // 外侧留低槛，向城内的两面从巡道直接登楼。
            if (s != inwardX) fill(px, 8, z - 2, px, 8, z + 2, BEAM);
            if (s != inwardZ) fill(x - 2, 8, pz, x + 2, 8, pz, BEAM);
        }
        int tx = x + inwardX * 4, tz = z + inwardZ * 4;
        fill(tx, 7, z, tx, 7, z - inwardZ, XiaKeys.stair("rammed_earth_stairs",
                inwardX > 0 ? XiaDir.WEST : XiaDir.EAST, "bottom"));
        fill(x, 7, tz, x - inwardX, 7, tz, XiaKeys.stair("rammed_earth_stairs",
                inwardZ > 0 ? XiaDir.NORTH : XiaDir.SOUTH, "bottom"));
        fill(x - 3, 13, z, x + 3, 13, z, BEAM);
        fill(x, 13, z - 3, x, 13, z + 3, BEAM);
        fill(x, 14, z, x, 15, z, BEAM);
        bp.put(x - inwardX * 3, 9, z, TORCH);
        bp.put(x, 9, z - inwardZ * 3, TORCH);
        XiaArchKit.hallRoof(bp, "Q_CORNER_" + tag, x - 6, x + 6, z - 6, z + 6, 13);
    }
}
