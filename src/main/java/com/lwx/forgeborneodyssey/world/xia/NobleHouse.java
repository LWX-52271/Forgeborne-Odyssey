package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

/** 东街四宅。坐标沿用原院落，床脚位置决定核心扫描与分户。 */
final class NobleHouse {
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String BASE = XiaKeys.st("hall_plinth");
    private static final String FLOOR = XiaKeys.mc("spruce_planks");
    private static final String TORCH = XiaKeys.modProps("grease_torch", "lit=true", "facing=up");
    private static final int[] SIDES = {-1, 1};

    private NobleHouse() {}

    private static String face(String id, XiaDir dir) {
        return XiaKeys.modProps(id, "facing=" + dir.key());
    }

    private static void mat(XiaBlueprint bp, int x, int y, int z, XiaDir dir) {
        String facing = "facing=" + dir.key();
        bp.put(x, y, z, XiaKeys.modProps("straw_mat", facing, "part=foot", "occupied=false"));
        bp.put(x+dir.dx, y, z+dir.dz, XiaKeys.modProps("straw_mat", facing, "part=head", "occupied=false"));
    }

    private static void lamp(XiaBlueprint bp, int x, int z) {
        bp.put(x, 1, z, XiaKeys.st("hall_foot"));
        bp.put(x, 2, z, XiaKeys.st("hall_capital"));
        bp.put(x, 3, z, TORCH);
    }

    static void boundary(XiaBlueprint bp, int left, int right, int north, int south, String wall) {
        outline(bp, left, right, north, south, 1, 1, BASE);
        outlineAxis(bp, left, right, north, south, 2, 2, wall);
        outline(bp, left, right, north, south, 3, 3, BEAM);
        for (int x : new int[]{left, right}) {
            for (int z = north; z < south; z += 6) fill(bp, x, 1, z, x, 3, z, BEAM);
        }
        int cx = (left+right)/2;
        for (int z : new int[]{north, south}) {
            for (int s : SIDES) for (int x = 5; x <= right-cx; x += 6) {
                fill(bp, cx+s*x, 1, z, cx+s*x, 3, z, BEAM);
            }
        }
        wideDoorZ(bp, cx, south, 1, 3, XiaDir.SOUTH);
    }

    static void gate(XiaBlueprint bp, int cx, int z) {
        for (int s : SIDES) {
            int x = cx+2*s;
            hallColumn(bp, x, z, 1, 4);
            fill(bp, x, 4, z-1, x, 4, z, BEAM);
            lamp(bp, cx+5*s, z-1);
        }
        fill(bp, cx-3, 4, z, cx+3, 4, z, BEAM);
        fill(bp, cx-1, 3, z, cx+1, 3, z, face("hall_lintel", XiaDir.SOUTH));
        // 门房值守席和石臼分列两边。
        fill(bp, cx+3, 0, z-4, cx+5, 0, z-2, FLOOR);
        mat(bp, cx+3, 1, z-3, XiaDir.SOUTH);
        bp.put(cx+4, 1, z-3, face("hall_table", XiaDir.WEST));
        putPot(bp, cx-3, 1, z-2, "stone_mortar");
    }

    static void hall(XiaBlueprint bp, int type, int cx, int north, int south, int width, String wall) {
        int left = cx-width, right = cx+width, beamY = type == 0 ? 6 : 7;
        int porch = south+2;
        fill(bp, left-1, 1, north-1, right+1, 1, porch, BASE);
        fill(bp, left, 1, north, right, 1, south, FLOOR);
        fill(bp, cx-3, 1, porch+1, cx+3, 1, porch+1,
                XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
        // 实墙嵌窗，按中轴对称分间，柱与格扇不占同一格。
        outline(bp, left, right, north, south, 2, 2, BASE);
        outlineAxis(bp, left, right, north, south, 3, beamY-1, wall);
        outline(bp, left, right, north, south, beamY, beamY, BEAM);
        fill(bp, left-1, beamY, porch, right+1, beamY, porch, BEAM);
        for (int s : SIDES) {
            int end = cx+s*width;
            for (int z : new int[]{north+3, north+9}) {
                fill(bp, end, 3, z-1, end, 3, z+1, BEAM);
                fill(bp, end, 4, z-1, end, beamY-1, z+1, XiaKeys.lattice(s < 0 ? XiaDir.WEST : XiaDir.EAST));
            }
            fill(bp, end, 2, north+6, end, beamY, north+6, BEAM);
            int[] bays = type == 2 ? new int[]{2, 7, 12, 17, width} : new int[]{2, 7, 12, width};
            int last = 0;
            for (int d : bays) {
                int x = cx+s*d;
                hallColumn(bp, x, porch, 2, beamY);
                fill(bp, x, beamY, north-1, x, beamY, porch, BEAM);
                for (int z : new int[]{north, south}) {
                    fill(bp, x, 2, z, x, beamY, z, BEAM);
                    if (last == 0) continue;
                    int center = cx+s*((last+d)/2);
                    fill(bp, center-1, 3, z, center+1, 3, z, BEAM);
                    fill(bp, center-1, 4, z, center+1, beamY-1, z,
                            XiaKeys.lattice(z == south ? XiaDir.SOUTH : XiaDir.NORTH));
                }
                last = d;
            }
            int room = cx+s*(width-5);
            // 屏隔两端为寝区，中间留三格相通。
            for (int z = north+1; z < south; z++) {
                if (z >= north+5 && z <= north+7) continue;
                fill(bp, room, 2, z, room, 3, z, BEAM);
                fill(bp, room, 4, z, room, beamY-1, z, XiaKeys.lattice(s < 0 ? XiaDir.EAST : XiaDir.WEST));
            }
            fill(bp, room, beamY, north, room, beamY, south, BEAM);
            int bed = end-2*s;
            for (int z = north+3; z <= south-3; z += 3) {
                mat(bp, bed, 2, z, XiaDir.SOUTH);
                bp.put(bed, 2, z-1, face("palace_headrest", XiaDir.SOUTH));
            }
            bp.put(bed, 2, north+1, face("palace_coffer", XiaDir.SOUTH));
            putPot(bp, bed, 2, south-1, s < 0 ? "pottery_basin" : "storage_pot");
            fill(bp, cx+6*s, 2, north+1, cx+9*s, 2, north+1, BEAM);
            putPot(bp, cx+6*s, 3, north+1, "storage_pot");
            putPot(bp, cx+7*s, 3, north+1, "pottery_dou");
            putPot(bp, cx+8*s, 3, north+1, s < 0 ? "pottery_li" : "pottery_basin");
            putPot(bp, cx+9*s, 3, north+1, "white_pottery_dou");
            for (int z : new int[]{north+5, north+8}) {
                bp.put(cx+6*s, 2, z, face("hall_seat", s < 0 ? XiaDir.EAST : XiaDir.WEST));
                bp.put(cx+5*s, 2, z, face("hall_table", s < 0 ? XiaDir.EAST : XiaDir.WEST));
            }
            putPot(bp, cx+s*6, 1, porch+1, s < 0 ? "storage_pot" : "pottery_basin");
            putPot(bp, cx+s*8, 1, porch+1, s < 0 ? "grass_basket" : "drying_rack");
        }
        wideDoorZ(bp, cx, south, 2, 3, XiaDir.SOUTH);
        fill(bp, cx-1, 4, south, cx+1, beamY-2, south, face("hall_light", XiaDir.SOUTH));
        fill(bp, cx-1, beamY-1, south, cx+1, beamY-1, south, face("hall_lintel", XiaDir.SOUTH));
        reception(bp, type, cx, north);
        XiaOuterKit.roofGableHip(bp, "noble_" + type + (type == 2 ? "_grand_hall" : "_main_hall"),
                left-2, right+2, north-2, porch+1, beamY+1, true, MUD, true);
        // 四宅屋深 18 或 19 格，歇山收山三格。端饰下原是两层薄脊帽，改用整茅块承托。
        for (int x : new int[]{left, right}) {
            for (int z : new int[]{north, south+1}) bp.put(x, beamY+2, z, THATCH);
        }
    }

    private static void reception(XiaBlueprint bp, int type, int cx, int z) {
        int span = type == 2 ? 4 : 3;
        for (int i = -span; i <= span; i++) {
            String part = Math.abs(i) == span ? "hall_border" : "hall_panel";
            fill(bp, cx+i, 2, z+2, cx+i, 4, z+2, face(part, XiaDir.SOUTH));
            bp.put(cx+i, 5, z+2, BEAM);
        }
        if (type == 2) bp.put(cx, 4, z+2, face("hall_seal", XiaDir.SOUTH));
        fill(bp, cx-2, 2, z+4, cx+2, 2, z+4, BEAM);
        for (int i = -2; i <= 2; i++) {
            String item = switch (i) {
                case -1 -> "jade_cong";
                case 0 -> "bronze_ding";
                case 1 -> "white_pottery_dou";
                default -> "bronze_jue";
            };
            putPot(bp, cx+i, 3, z+4, item);
        }
        putPot(bp, cx-2, 2, z+6, "lacquer_tray");
        putPot(bp, cx+2, 2, z+6, "cinnabar_layer");
        putPot(bp, cx-4, 2, z+1, "charcoal_ring");
        if (type == 2) {
            putPot(bp, cx-10, 2, z+3, "bronze_ding");
            putPot(bp, cx-12, 2, z+3, "bronze_jue");
            putPot(bp, cx+10, 2, z+3, "bronze_jue");
        }
    }

    static void wing(XiaBlueprint bp, int left, int right, int north, int south) {
        int cx = (left+right)/2;
        boolean narrow = right-left == 6;
        outline(bp, left, right, north, south, 4, 4, BEAM);
        for (int z : new int[]{north, south}) {
            for (int x = left+1; x < right; x++) {
                if (z == south && Math.abs(x-cx) <= 1) continue;
                bp.put(x, 1, z, BASE);
                fill(bp, x, 2, z, x, 3, z, PALE);
                if (Math.abs(x-cx) == (narrow ? 2 : 4)) bp.put(x, 3, z, XiaKeys.lattice(z == north ? XiaDir.NORTH : XiaDir.SOUTH));
            }
        }
        fill(bp, left+1, 0, north+1, right-1, 0, south-1, FLOOR);
        for (int s : SIDES) {
            int x = s < 0 ? left : right;
            fill(bp, x, 1, north, x, 1, south, BASE);
            for (int z = north; z <= south; z += 4) fill(bp, x, 1, z, x, 4, z, BEAM);
            fill(bp, x, 1, south, x, 4, south, BEAM);
            fill(bp, cx+s, 1, south, cx+s, 4, south, BEAM);
            for (int z = north+2; z <= south-2; z += 4) {
                fill(bp, x, 2, z-1, x, 3, z+1, XiaKeys.lattice(s < 0 ? XiaDir.WEST : XiaDir.EAST));
            }
        }
        bp.put(cx, 3, south, face("hall_light", XiaDir.SOUTH));
        fill(bp, left, 4, south, right, 4, south, BEAM);
        fill(bp, cx-1, 0, south, cx+1, 0, south+1, ROAD);
        for (int z = north+(narrow ? 4 : 2); z <= south-2; z += 2) {
            if (narrow) mat(bp, cx, 1, z, cx < 111 ? XiaDir.WEST : XiaDir.EAST);
            else for (int x : new int[]{left+2, right-2}) mat(bp, x, 1, z, XiaDir.SOUTH);
        }
        if (narrow) {
            int lane = cx < 111 ? cx+1 : cx-1;
            fill(bp, lane, 0, north+3, lane, 0, south-1, PLANK);
        } else {
            for (int x : new int[]{left+4, right-4}) {
                bp.put(x, 1, north+4, face("palace_coffer", XiaDir.SOUTH));
                bp.put(x, 1, north+6, face("hall_table", XiaDir.SOUTH));
            }
        }
    }

    static void pavilion(XiaBlueprint bp, String label, int cx, int cz) {
        fill(bp, cx-4, 0, cz-4, cx+4, 0, cz+4, BASE);
        fill(bp, cx-3, 0, cz-3, cx+3, 0, cz+3, FLOOR);
        outline(bp, cx-3, cx+3, cz-3, cz+3, 4, 4, BEAM);
        for (int s : SIDES) {
            for (int t : SIDES) hallColumn(bp, cx+3*s, cz+3*t, 1, 4);
            fill(bp, cx+3*s, 1, cz-1, cx+3*s, 1, cz+1, BEAM);
            bp.put(cx+s, 1, cz-1, face("hall_table", XiaDir.SOUTH));
        }
        mat(bp, cx, 1, cz, XiaDir.SOUTH);
        putPot(bp, cx+2, 1, cz, "storage_pot");
        putPot(bp, cx, 1, cz-1, "pottery_dou");
        hallRoof(bp, label, cx-5, cx+5, cz-5, cz+5, 5);
    }
}
