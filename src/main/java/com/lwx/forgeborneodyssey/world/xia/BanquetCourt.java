package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

/** 四号朝堂。南北轴 X=22，东西便道 Z=16。 */
final class BanquetCourt {
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String BASE = XiaKeys.st("hall_plinth");
    private static final String CAP = XiaKeys.st("hall_coping");
    private static final String FLOOR = XiaKeys.mc("spruce_planks");
    private static final String TORCH = XiaKeys.modProps("grease_torch", "lit=true", "facing=up");
    private static final int[] SIDES = {-1, 1};
    private static final int[] POSTS = {2, 8, 14, 20, 24, 30, 36, 42};
    private final XiaBlueprint bp;

    BanquetCourt(XiaBlueprint bp) { this.bp = bp; }

    private static String face(String id, XiaDir dir) {
        return XiaKeys.modProps(id, "facing=" + dir.key());
    }

    void build() {
        terrace();
        hall();
        feast();
        yard();
        gallery(false);
        gallery(true);
        gates();
        hallRoof(bp, "Q_NO4_HALL_ROOF", -4, 48, -62, -26, 11);
        hallRoof(bp, "Q_NO4_GATE", 15, 29, 36, 44, 6);
        hallRoof(bp, "Q_NO4_EAST_GATE", 54, 59, 8, 24, 6);
    }

    private void terrace() {
        for (int i = 0; i < 2; i++) {
            int x = -8 + 4*i, z = -64 + 4*i, y = 1 + 2*i;
            fill(bp, x, y, z, 44-x, y+1, -84-z, RAMMED);
            outline(bp, x, 44-x, z, -84-z, y, y, BASE);
            outline(bp, x, 44-x, z, -84-z, y+1, y+1, CAP);
        }
        fill(bp, 2, 4, -56, 42, 4, -32, FLOOR);
        // 踏步嵌在下层台基中，最低两级须先挖出净空。
        airBox(bp, 11, 1, -23, 33, 2, -20);
        for (int y = 1; y <= 4; y++) {
            int z = -19-y;
            if (y > 1) fill(bp, 11, 1, z, 33, y-1, z, RAMMED);
            fill(bp, 11, y, z, 33, y, z, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
            for (int x : new int[]{10, 34}) {
                fill(bp, x, 1, z, x, y, z, BASE);
                bp.put(x, y+1, z, CAP);
            }
        }
        for (int s : SIDES) {
            int x = 22 + s*12;
            fill(bp, x, 5, -26, x, 5, -24, CAP);
            lamp(x, 5, -26);
            for (int k : new int[]{16, 20}) {
                int post = 22 + s*k;
                fill(bp, post, 1, -23, post, 2, -20, BASE);
                bp.put(post, 3, -20, CAP);
            }
        }
    }

    private void lamp(int x, int y, int z) {
        bp.put(x, y, z, XiaKeys.st("hall_foot"));
        bp.put(x, y+1, z, XiaKeys.st("hall_capital"));
        bp.put(x, y+2, z, TORCH);
    }

    private void hall() {
        outline(bp, 2, 42, -56, -32, 5, 5, BASE);
        outline(bp, 2, 42, -56, -32, 6, 9, PALE);
        outline(bp, 2, 42, -56, -32, 10, 13, BEAM);
        outline(bp, -1, 45, -59, -29, 10, 11, BEAM);
        for (int x : POSTS) {
            fill(bp, x, 10, -60, x, 10, -28, BEAM);
            for (int z : new int[]{-56, -32}) fill(bp, x, 5, z, x, 9, z, BEAM);
            for (int z : new int[]{-59, -29}) hallColumn(bp, x, z, 5, 10);
        }
        for (int z : new int[]{-59, -56, -50, -44, -38, -32, -29}) {
            fill(bp, -2, 10, z, 46, 10, z, BEAM);
            for (int x : new int[]{-1, 45}) hallColumn(bp, x, z, 5, 10);
            if (z >= -56 && z <= -32) {
                for (int x : new int[]{2, 42}) fill(bp, x, 5, z, x, 9, z, BEAM);
            }
        }
        for (int s : SIDES) {
            int z = -44 + 12*s;
            for (int x : new int[]{5, 11, 17, 27, 33, 39}) {
                fill(bp, x-1, 6, z, x+1, 6, z, BEAM);
                fill(bp, x-1, 7, z, x+1, 9, z, XiaKeys.lattice(s > 0 ? XiaDir.SOUTH : XiaDir.NORTH));
            }
            int wall = 22 + 20*s;
            for (int k : new int[]{-53, -47, -41, -35}) {
                fill(bp, wall, 6, k-1, wall, 6, k+1, BEAM);
                fill(bp, wall, 7, k-1, wall, 9, k+1, XiaKeys.lattice(s > 0 ? XiaDir.EAST : XiaDir.WEST));
            }
            // 内柱让开席间通道，短柱承上层横梁。
            int x = 22 + 8*s;
            for (int k : new int[]{-50, -44, -38}) {
                hallColumn(bp, x, k, 5, 10);
                fill(bp, x, 11, k, x, 14, k, BEAM);
            }
            fill(bp, x, 14, -54, x, 14, -34, BEAM);
        }
        for (int z : new int[]{-50, -44, -38}) fill(bp, 14, 14, z, 30, 14, z, BEAM);
        wideDoorZ(bp, 22, -32, 5, 3, XiaDir.SOUTH);
        fill(bp, 21, 7, -32, 23, 8, -32, face("hall_light", XiaDir.SOUTH));
        fill(bp, 21, 9, -32, 23, 9, -32, face("hall_lintel", XiaDir.SOUTH));
    }

    private void mat(int x, int y, int z) {
        putMat(bp, x, y, z);
        bp.put(x, y, z+1, XiaKeys.modProps("straw_mat", "facing=south", "part=head", "occupied=false"));
    }

    private void feast() {
        fill(bp, 15, 5, -52, 29, 5, -42, BASE);
        fill(bp, 16, 5, -51, 28, 5, -43, FLOOR);
        fill(bp, 17, 6, -51, 27, 6, -46, BEAM);
        for (int y = 5; y <= 6; y++) {
            int z = y == 5 ? -42 : -46;
            fill(bp, 20, y, z, 24, y, z, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
        }
        for (int x = 10; x <= 34; x++) {
            int d = Math.abs(x-22), top = d <= 4 ? 11 : 9;
            String panel = d == 5 || d == 12 ? BEAM : d > 5 ? XiaKeys.lattice(XiaDir.SOUTH)
                    : face(d == 4 ? "hall_border" : "hall_panel", XiaDir.SOUTH);
            fill(bp, x, 5, -53, x, top-1, -53, panel);
            bp.put(x, top, -53, BEAM);
            if (d <= 1) bp.put(x, 9, -53, face(d == 0 ? "hall_seal" : "hall_wings", XiaDir.SOUTH));
        }
        fill(bp, 21, 7, -51, 23, 7, -50, face("hall_royal_mat", XiaDir.SOUTH));
        fill(bp, 21, 7, -49, 23, 7, -49, face("hall_table", XiaDir.SOUTH));
        putPot(bp, 22, 7, -48, "bronze_ding");
        for (int s : SIDES) {
            putPot(bp, 22+4*s, 7, -47, "bronze_jue");
            putPot(bp, 22+2*s, 7, -48, "white_pottery_dou");
            putPot(bp, 22+6*s, 6, -45, "lacquer_tray");
            lamp(22+6*s, 6, -43);
            int x = 22+13*s;
            XiaDir dir = s < 0 ? XiaDir.EAST : XiaDir.WEST;
            for (int z : new int[]{-44, -41, -38}) {
                for (int i = -1; i <= 1; i++) mat(x+i, 5, z);
                bp.put(x-2*s, 5, z, face("hall_table", dir));
                putPot(bp, x-2*s, 5, z+1, z == -41 ? "lacquer_tray" : s < 0 ? "white_pottery_dou" : "pottery_dou");
            }
            putPot(bp, x+2*s, 5, -51, "storage_pot");
            bp.put(x, 5, -51, face("palace_coffer", XiaDir.SOUTH));
        }
    }

    private void yard() {
        fill(bp, 20, 0, -19, 24, 0, 38, GRAVEL);
        for (int x : new int[]{19, 25}) fill(bp, x, 0, -19, x, 0, 38, BASE);
        fill(bp, 25, 0, 15, 56, 0, 17, ROAD);
        for (int s : SIDES) {
            int x = 22 + 10*s;
            fill(bp, x-2, 0, 25, x+2, 0, 29, FLOOR);
            fill(bp, x-1, 1, 26, x+1, 1, 28, BASE);
            fill(bp, x-1, 2, 26, x+1, 2, 28, CAP);
            putPot(bp, x, 3, 27, "bronze_ding");
            putPot(bp, x-s, 3, 27, "bronze_jue");
            putPot(bp, x+s, 3, 27, "lacquer_tray");
            lamp(x+2*s, 1, 27);
            hallColumn(bp, 44+2*s, -15, 1, 4);
        }
        fill(bp, 42, 4, -15, 46, 4, -15, BEAM);
        bp.put(44, 4, -15, face("court_well_axle", XiaDir.EAST));
        putPot(bp, 42, 1, -13, "pottery_basin");
        putPot(bp, 46, 1, -13, "storage_pot");
    }

    private void gallery(boolean east) {
        int wall = east ? 53 : -9, front = east ? 48 : -4;
        XiaDir dir = east ? XiaDir.WEST : XiaDir.EAST;
        fill(bp, wall, 0, -14, front, 0, 32, FLOOR);
        fill(bp, wall, 1, -14, wall, 1, 32, BASE);
        fill(bp, wall, 2, -14, wall, 7, 32, PALE);
        fill(bp, front, 5, -15, front, 5, 33, BEAM);
        for (int z : new int[]{-14, -8, -2, 4, 10, 14, 18, 24, 30, 32}) {
            hallColumn(bp, front, z, 1, 5);
            fill(bp, wall, 1, z, wall, 7, z, BEAM);
            fill(bp, wall, 5, z, front, 5, z, BEAM);
            if (z < 30 && z != 14) fill(bp, wall, 2, z+1, wall, 4, z+3, XiaKeys.lattice(dir));
        }
        if (east) {
            // 便门前一整跨横穿东庑，不设窗、柱或器架。
            fill(bp, 48, 0, 15, 53, 0, 17, ROAD);
            airBox(bp, 53, 1, 15, 53, 3, 17);
            fill(bp, 53, 4, 15, 53, 4, 17, face("hall_lintel", dir));
            for (int z : new int[]{-11, -5, 2, 9, 21}) {
                fill(bp, 52, 1, z-1, 52, 1, z+1, BEAM);
                putPot(bp, 52, 2, z-1, "bronze_jue");
                putPot(bp, 52, 2, z, "lacquer_tray");
                putPot(bp, 52, 2, z+1, "white_pottery_dou");
                bp.put(51, 1, z+2, face("palace_coffer", dir));
            }
            putPot(bp, 52, 1, 28, "storage_pot");
        } else {
            for (int z = -10; z <= 22; z += 8) {
                fill(bp, -8, 0, z, -7, 0, z+2, BASE);
                putPot(bp, -8, 1, z, "storage_pot");
                bp.put(-8, 1, z+1, XiaKeys.modProps("fire_pit_block", "lit=false", "facing=east", "has_bottle_0=false"));
                putPot(bp, -8, 1, z+2, "pottery_li");
                mat(-7, 1, z+4);
                bp.put(-8, 1, z+4, face("hall_table", dir));
            }
        }
        leanToRoof(bp, east ? "Q_NO4_E_GALLERY" : "Q_NO4_W_GALLERY",
                east ? 47 : -9, east ? 53 : -3, -16, 34, 6, east ? XiaDir.EAST : XiaDir.WEST);
    }

    private void gates() {
        airBox(bp, 21, 1, 39, 23, 2, 40);
        wideDoorZ(bp, 22, 40, 1, 3, XiaDir.SOUTH);
        for (int x : new int[]{17, 20, 24, 27}) {
            hallColumn(bp, x, 37, 1, 5);
            fill(bp, x, 1, 39, x, 4, 40, BEAM);
            fill(bp, x, 5, 37, x, 5, 43, BEAM);
            bp.put(x, 4, 41, XiaKeys.st("hall_capital"));
        }
        for (int z : new int[]{37, 39, 40, 43}) fill(bp, 16, 5, z, 28, 5, z, BEAM);
        for (int z : new int[]{39, 40}) {
            XiaDir dir = z == 39 ? XiaDir.NORTH : XiaDir.SOUTH;
            fill(bp, 21, 3, z, 23, 3, z, face("hall_light", dir));
            fill(bp, 21, 4, z, 23, 4, z, face("hall_lintel", dir));
            for (int x : new int[]{18, 19, 25, 26}) fill(bp, x, 2, z, x, 3, z, XiaKeys.lattice(dir));
        }
        airBox(bp, 55, 1, 15, 56, 3, 17);
        for (int z = 15; z <= 17; z++) {
            bp.put(55, 1, z, XiaKeys.door(XiaDir.EAST, true, false));
            bp.put(55, 2, z, XiaKeys.door(XiaDir.EAST, false, false));
        }
        for (int z : new int[]{11, 14, 18, 21}) {
            hallColumn(bp, 54, z, 1, 5);
            fill(bp, 55, 1, z, 56, 4, z, BEAM);
            fill(bp, 54, 5, z, 58, 5, z, BEAM);
            bp.put(57, 4, z, XiaKeys.st("hall_capital"));
        }
        for (int x : new int[]{54, 55, 56, 58}) fill(bp, x, 5, 9, x, 5, 23, BEAM);
        for (int x : new int[]{55, 56}) {
            XiaDir dir = x == 55 ? XiaDir.WEST : XiaDir.EAST;
            fill(bp, x, 3, 15, x, 3, 17, face("hall_light", dir));
            fill(bp, x, 4, 15, x, 4, 17, face("hall_lintel", dir));
            for (int z : new int[]{12, 13, 19, 20}) fill(bp, x, 2, z, x, 3, z, XiaKeys.lattice(dir));
        }
    }
}
