package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

/** 西街三署。各院南门与正堂共轴，仓、厢、棚沿用原址。 */
final class OfficialCourt {
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String BASE = XiaKeys.st("hall_plinth");
    private static final String FLOOR = XiaKeys.mc("spruce_planks");
    private static final String LIGHT = XiaKeys.modProps("grease_torch", "lit=true", "facing=up");
    private static final int[] SIDES = {-1, 1};

    private OfficialCourt() {}

    private static String front(String id) {
        return XiaKeys.modProps(id, "facing=south");
    }

    static void mat(XiaBlueprint bp, int x, int y, int z) {
        putMat(bp, x, y, z);
        bp.put(x, y, z+1, XiaKeys.modProps("straw_mat", "facing=south", "part=head", "occupied=false"));
    }

    private static void lamp(XiaBlueprint bp, int x, int z) {
        bp.put(x, 1, z, XiaKeys.st("hall_foot"));
        bp.put(x, 2, z, XiaKeys.st("hall_capital"));
        bp.put(x, 3, z, LIGHT);
    }

    static void enclosure(XiaBlueprint bp, int x0, int x1, int z0, int z1, String wall) {
        int cx = (x0+x1)/2;
        outline(bp, x0, x1, z0, z1, 1, 1, BASE);
        outlineAxis(bp, x0, x1, z0, z1, 2, 3, wall);
        outline(bp, x0, x1, z0, z1, 4, 4, BEAM);
        for (int x : new int[]{x0, x1}) {
            for (int z = z0; z <= z1; z += 6) fill(bp, x, 1, z, x, 4, z, BEAM);
        }
        for (int s : SIDES) {
            for (int d = 4; d <= 44; d += 8) {
                int x = cx+s*d;
                for (int z : new int[]{z0,z1}) fill(bp, x, 1, z, x, 4, z, BEAM);
            }
            hallColumn(bp, cx+3*s, z1, 1, 4);
            fill(bp, cx+3*s, 5, z1-1, cx+3*s, 5, z1, BEAM);
            lamp(bp, cx+10*s, z1-1);
        }
        fill(bp, cx-4, 5, z1, cx+4, 5, z1, BEAM);
        fill(bp, cx-2, 3, z1, cx+2, 3, z1, front("hall_light"));
        fill(bp, cx-2, 4, z1, cx+2, 4, z1, front("hall_lintel"));
        wideDoorZ(bp, cx, z1, 1, 5, XiaDir.SOUTH);
    }

    static void hall(XiaBlueprint bp, int kind, int cx, int north, int south, int span, String wall) {
        int left = cx-span, right = cx+span, porch = south+2, top = kind == 0 ? 7 : 6;
        fill(bp, left-1, 1, north-1, right+1, 1, porch, BASE);
        fill(bp, left, 1, north, right, 1, south, FLOOR);
        fill(bp, cx-3, 1, porch+1, cx+3, 1, porch+1, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
        outline(bp, left, right, north, south, 2, 2, BASE);
        outlineAxis(bp, left, right, north, south, 3, top-1, wall);
        outline(bp, left, right, north, south, top, top, BEAM);
        fill(bp, left-1, top, porch, right+1, top, porch, BEAM);

        int[] bays = kind == 0 ? new int[]{2,8,14,20,26} : new int[]{2,7,12,17,span};
        for (int s : SIDES) {
            int last = 0;
            for (int d : bays) {
                int x = cx+s*d;
                hallColumn(bp, x, porch, 2, top);
                fill(bp, x, top, north-1, x, top, porch, BEAM);
                for (int z : new int[]{north,south}) {
                    fill(bp, x, 2, z, x, top, z, BEAM);
                    if (last == 0) continue;
                    int a = cx+s*(last+2), b = cx+s*(d-2);
                    fill(bp, a, 3, z, b, 3, z, BEAM);
                    fill(bp, a, 4, z, b, top-1, z, XiaKeys.lattice(z == north ? XiaDir.NORTH : XiaDir.SOUTH));
                }
                last = d;
            }
            int end = cx+s*span;
            for (int z : new int[]{north+3,south-3}) {
                fill(bp, end, 3, z-1, end, 3, z+1, BEAM);
                fill(bp, end, 4, z-1, end, top-1, z+1, XiaKeys.lattice(s < 0 ? XiaDir.WEST : XiaDir.EAST));
            }
            fill(bp, end, 2, north+6, end, top, north+6, BEAM);
            int partition = end-5*s;
            for (int z = north+1; z < south; z++) {
                if (z >= north+5 && z <= north+7) continue;
                fill(bp, partition, 2, z, partition, 3, z, BEAM);
                fill(bp, partition, 4, z, partition, top-1, z, XiaKeys.lattice(s < 0 ? XiaDir.EAST : XiaDir.WEST));
            }
            fill(bp, partition, top, north, partition, top, south, BEAM);
            int bed = end-2*s;
            for (int z = north+3; z <= south-3; z += 3) {
                mat(bp, bed, 2, z);
                bp.put(bed, 2, z-1, front("palace_headrest"));
            }
            putPot(bp, bed, 2, south-1, s < 0 ? "pottery_basin" : "storage_pot");
            for (int z : new int[]{north+4,north+8}) hallColumn(bp, cx+s*12, z, 2, top);
            fill(bp, cx+12*s, top, north, cx+12*s, top, south, BEAM);
            for (int z : new int[]{north+5,north+8}) {
                int desk = cx+6*s;
                bp.put(desk, 2, z, XiaKeys.modProps("hall_table", s < 0 ? "facing=east" : "facing=west"));
                bp.put(desk+s, 2, z, front("hall_seat"));
            }
            lamp(bp, cx+s*5, porch+1);
        }
        wideDoorZ(bp, cx, south, 2, 3, XiaDir.SOUTH);
        fill(bp, cx-1, 4, south, cx+1, top-2, south, front("hall_light"));
        fill(bp, cx-1, top-1, south, cx+1, top-1, south, front("hall_lintel"));
        dais(bp, cx, north, kind);
        // 三署歇山屋深 18 或 19 格，端饰下留整块承托。
        int back = Math.min(north-2, porch-16);
        XiaOuterKit.roofGableHip(bp, "official_"+kind+"_main_hall", left-2, right+2,
                back, porch+1, top+1, true, MUD, true);
        for (int x : new int[]{left,right}) {
            for (int z : new int[]{back+2,porch-1}) bp.put(x, top+2, z, THATCH);
        }
    }

    private static void dais(XiaBlueprint bp, int cx, int n, int kind) {
        for (int d = -4; d <= 4; d++) {
            String part = Math.abs(d) == 4 ? "hall_border" : "hall_panel";
            fill(bp, cx+d, 2, n+1, cx+d, 4, n+1, front(part));
            bp.put(cx+d, 5, n+1, BEAM);
        }
        bp.put(cx, 4, n+1, front("hall_seal"));
        fill(bp, cx-3, 2, n+4, cx+3, 2, n+4, BEAM);
        putPot(bp, cx, 3, n+4, "bronze_ding");
        putPot(bp, cx-1, 3, n+4, "jade_cong");
        putPot(bp, cx+1, 3, n+4, "white_pottery_dou");
        putPot(bp, cx-3, 3, n+4, "lacquer_tray");
        putPot(bp, cx+3, 3, n+4, "cinnabar_layer");
        putPot(bp, cx, 2, n+2, "charcoal_ring");
        for (int s : SIDES) {
            putPot(bp, cx+2*s, 3, n+4, "bronze_jue");
            fill(bp, cx+6*s, 2, n+1, cx+11*s, 2, n+1, BEAM);
            String[] stock = {"storage_pot","pottery_dou","pottery_li","white_pottery_dou","pottery_basin"};
            for (int i = 0; i < stock.length; i++) putPot(bp, cx+(6+i)*s, 3, n+1, stock[i]);
            for (int z : new int[]{n+3,n+6,n+9}) {
                int x = cx+s*14;
                switch (kind) {
                    case 0 -> putPot(bp, x, 2, z, "grass_basket");
                    case 1 -> bp.put(x, 2, z, front("palace_coffer"));
                    default -> putPot(bp, x, 2, z, "bronze_jue");
                }
            }
        }
    }

    static void granary(XiaBlueprint bp, int cx, int cz, boolean west) {
        for (int dx = -3; dx <= 3; dx += 3) {
            for (int dz = -3; dz <= 3; dz += 3) {
                bp.put(cx+dx, 1, cz+dz, XiaKeys.st("hall_foot"));
                bp.put(cx+dx, 2, cz+dz, XiaKeys.st("hall_post"));
            }
        }
        fill(bp, cx-4, 3, cz-4, cx+4, 3, cz+4, west ? PLANK : FLOOR);
        outline(bp, cx-3, cx+3, cz-3, cz+3, 4, 4, BASE);
        outline(bp, cx-3, cx+3, cz-3, cz+3, 5, 6, PALE);
        outline(bp, cx-3, cx+3, cz-3, cz+3, 7, 7, BEAM);
        for (int s : SIDES) {
            int side = cx+3*s;
            for (int z : new int[]{cz-3,cz,cz+3}) fill(bp, side, 4, z, side, 7, z, BEAM);
            for (int z : new int[]{cz-2,cz+2}) bp.put(side, 6, z, XiaKeys.lattice(s < 0 ? XiaDir.WEST : XiaDir.EAST));
            fill(bp, cx+2*s, 4, cz+3, cx+2*s, 7, cz+3, BEAM);
            for (int z = cz-2; z <= cz+1; z++) putPot(bp, cx+2*s, 4, z, s < 0 ? "storage_pot" : "grass_basket");
            bp.put(cx+s, 4, cz-2, front("palace_coffer"));
        }
        wideDoorZ(bp, cx, cz+3, 4, 3, XiaDir.SOUTH);
        fill(bp, cx-1, 6, cz+3, cx+1, 6, cz+3, front("hall_lintel"));
        // 门外保留一格卸粮平台，三列踏步逐层退进。
        for (int y = 1; y <= 3; y++) {
            int z = cz+8-y;
            if (y > 1) fill(bp, cx-1, 1, z, cx+1, y-1, z, BASE);
            fill(bp, cx-1, y, z, cx+1, y, z, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
            for (int s : SIDES) {
                int x = cx+s*2;
                fill(bp, x, 1, z, x, y, z, BEAM);
                bp.put(x, y+1, z, XiaKeys.st("hall_coping"));
            }
        }
        hallRoof(bp, west ? "official_0_west_granary" : "official_0_east_granary",
                cx-5, cx+5, cz-5, cz+5, 8);
    }

    static void office(XiaBlueprint bp, int left, int right, int north, int south, boolean west) {
        int cx = (left+right)/2;
        fill(bp, left, 0, north, right, 0, south, west ? FLOOR : PLANK);
        outline(bp, left, right, north, south, 1, 1, BASE);
        outlineAxis(bp, left, right, north, south, 2, 3, west ? "pale_daub_wall" : "wattle_daub_wall");
        outline(bp, left, right, north, south, 4, 4, BEAM);
        for (int s : SIDES) {
            int x = cx+11*s;
            for (int z : new int[]{north+2,south-2}) {
                fill(bp, x, 2, z-1, x, 3, z+1, XiaKeys.lattice(s < 0 ? XiaDir.WEST : XiaDir.EAST));
            }
            for (int d : new int[]{1,6,11}) {
                int post = cx+d*s;
                for (int z : new int[]{north,south}) fill(bp, post, 1, z, post, 4, z, BEAM);
                fill(bp, post, 4, north, post, 4, south, BEAM);
            }
            for (int d : new int[]{3,8}) {
                int window = cx+d*s;
                fill(bp, window-1, 2, south, window+1, 3, south, XiaKeys.lattice(XiaDir.SOUTH));
                fill(bp, window-1, 3, north, window+1, 3, north, XiaKeys.lattice(XiaDir.NORTH));
            }
            bp.put(cx+5*s, 1, south-2, front(west ? "palace_coffer" : "hall_seat"));
        }
        strawDoorZ(bp, cx, south, 1, XiaDir.SOUTH, "left");
        bp.put(cx, 3, south, front("hall_light"));
        for (int x = cx-8; x <= cx+8; x += 4) {
            mat(bp, x, 1, north+2);
            putPot(bp, x, 1, north+1, "pottery_dou");
            bp.put(x, 1, north+4, front("hall_table"));
            bp.put(x-1, 1, north+1, front(west ? "palace_coffer" : "palace_headrest"));
        }
        putPot(bp, cx+1, 1, north+4, "lacquer_tray");
        putPot(bp, cx-2, 1, north+4, "white_pottery_dou");
        putPot(bp, cx+2, 1, north+4, "bronze_jue");
        putPot(bp, right-2, 1, south-1, "storage_pot");
        putPot(bp, left+2, 1, south-1, "pottery_basin");
        XiaOuterKit.roofPlankGable(bp, west ? "official_1_west_office" : "official_1_east_office",
                left-1, right+1, north-1, south+1, 5, true, west ? "dark_oak_planks" : "spruce_planks", MUD);
    }

    static void shed(XiaBlueprint bp, int left, int right, int north, int south) {
        fill(bp, left, 0, north, right, 0, south, FLOOR);
        fill(bp, left+1, 0, north+7, right, 0, north+8, PLANK);
        outline(bp, left, right, north, south, 5, 5, BEAM);
        for (int d : new int[]{0,6,12,17,23}) {
            int x = left+d;
            for (int z : new int[]{north,south}) hallColumn(bp, x, z, 1, 5);
            fill(bp, x, 5, north, x, 5, south, BEAM);
        }
        for (int x : new int[]{left,right}) {
            for (int z : new int[]{north+4,south-3}) hallColumn(bp, x, z, 1, 5);
        }
        for (int z = north+1; z <= north+3; z++) {
            fill(bp, left+2, 1, z, left+8, 1, z, XiaKeys.log("oak_log", "x"));
            if (z == north+2) fill(bp, left+2, 2, z, left+8, 2, z, XiaKeys.log("spruce_log", "x"));
        }
        fill(bp, left+13, 1, north+1, right-2, 1, north+2, PLANK);
        for (int x : new int[]{left+14,left+17,right-3}) putPot(bp, x, 2, north+1, "grass_basket");
        XiaOuterKit.roofPlankGable(bp, "official_2_materials_shed", left-1, right+1, north-1, south+1,
                6, true, "spruce_planks", null);
    }

    static void wellAndRack(XiaBlueprint bp, int cx, int cz) {
        XiaOuterKit.well(bp, cx, cz);
        for (int s : SIDES) for (int t : SIDES) hallColumn(bp, cx+s, cz+t, 1, 4);
        outline(bp, cx-1, cx+1, cz-1, cz+1, 4, 4, BEAM);
        bp.put(cx, 4, cz, XiaKeys.modProps("court_well_axle", "facing=east"));
        int z = cz-5;
        fill(bp, cx, 1, z, cx+6, 1, z, BEAM);
        for (int x : new int[]{cx,cx+6}) hallColumn(bp, x, z, 1, 4);
        fill(bp, cx, 4, z, cx+6, 4, z, BEAM);
        fill(bp, cx, 4, z-1, cx+6, 4, z-1, BEAM);
        for (int x : new int[]{cx,cx+6}) fill(bp, x, 1, z-1, x, 3, z-1, BEAM);
        fill(bp, cx+1, 2, z-1, cx+5, 3, z-1, front("hall_panel"));
        for (int x : new int[]{cx+1,cx+5}) fill(bp, x, 2, z-1, x, 3, z-1, front("hall_border"));
        fill(bp, cx+1, 1, z-1, cx+5, 1, z-1, BASE);
        putPot(bp, cx+2, 2, z, "lacquer_tray");
        putPot(bp, cx+3, 2, z, "bronze_ding");
        putPot(bp, cx+4, 2, z, "jade_cong");
    }
}
