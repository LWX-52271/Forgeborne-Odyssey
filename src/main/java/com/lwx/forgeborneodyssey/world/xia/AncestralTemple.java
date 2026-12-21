package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

import static com.lwx.forgeborneodyssey.world.xia.XiaArchKit.*;

/** 二号宗庙。沿 X=22 对称，台面 Y=5。院墙与六坑由 PalaceBuilder 放置。 */
final class AncestralTemple {
    private static final int[] BAYS = {4, 10, 16, 20, 24, 28, 34, 40};
    private static final String BEAM = XiaKeys.st("hall_beam");
    private static final String BASE = XiaKeys.st("hall_plinth");
    private static final String CAP = XiaKeys.st("hall_coping");
    private static final String FLOOR = XiaKeys.mc("spruce_planks");
    private static final String FLAME = XiaKeys.modProps("grease_torch", "lit=true", "facing=up");
    private final XiaBlueprint bp;

    AncestralTemple(XiaBlueprint bp) { this.bp = bp; }

    private static String face(String id, XiaDir dir) {
        return XiaKeys.modProps(id, "facing=" + dir.key());
    }

    void build() {
        terrace();
        hall();
        altar();
        gate();
        gallery(-9, -4, XiaDir.WEST, "Q_NO2_W_GALLERY");
        gallery(53, 48, XiaDir.EAST, "Q_NO2_E_GALLERY");
        hallRoof(bp, "Q_NO2_HALL_ROOF", -3, 47, -177, -143, 12);
        hallRoof(bp, "Q_NO2_GATE", 15, 29, -84, -76, 6);
    }

    private void terrace() {
        for (int i = 0; i < 2; i++) {
            int x = -2 + 2*i, z = -178 + 2*i, y = 1 + 2*i;
            fill(bp, x, y, z, 44-x, y+1, -322-z, RAMMED);
            outline(bp, x, 44-x, z, -322-z, y, y, BASE);
            outline(bp, x, 44-x, z, -322-z, y+1, y+1, CAP);
        }
        fill(bp, 1, 5, -175, 43, 5, -145, RAMMED);
        outline(bp, 1, 43, -175, -145, 5, 5, CAP);
        fill(bp, 4, 5, -171, 40, 5, -149, FLOOR);
        fill(bp, 12, 1, -148, 32, 5, -144, RAMMED);
        for (int y = 1; y <= 5; y++) {
            int z = -138-y;
            if (y > 1) fill(bp, 12, 1, z, 32, y-1, z, RAMMED);
            fill(bp, 12, y, z, 32, y, z, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
            for (int x : new int[]{11, 33}) {
                fill(bp, x, 1, z, x, y, z, BASE);
                bp.put(x, y+1, z, CAP);
            }
        }
        for (int x : new int[]{11, 33}) {
            fill(bp, x, 1, -147, x, 5, -144, BASE);
            fill(bp, x, 6, -147, x, 6, -144, CAP);
        }
    }

    private void hall() {
        outline(bp, 4, 40, -171, -149, 6, 6, BASE);
        outline(bp, 4, 40, -171, -149, 7, 11, PALE);
        outline(bp, 1, 43, -174, -146, 11, 11, BEAM);
        outline(bp, 4, 40, -171, -149, 12, 13, BEAM);
        for (int x : BAYS) {
            fill(bp, x, 11, -175, x, 11, -145, BEAM);
            for (int z : new int[]{-174, -146}) hallColumn(bp, x, z, 6, 11);
            for (int z : new int[]{-171, -149}) fill(bp, x, 6, z, x, 11, z, BEAM);
        }
        for (int z : new int[]{-171, -166, -160, -154, -149}) {
            fill(bp, 0, 11, z, 44, 11, z, BEAM);
            for (int x : new int[]{1, 43}) {
                fill(bp, x, 3, z, x, 4, z, BASE);
                hallColumn(bp, x, z, 6, 11);
            }
            for (int x : new int[]{4, 40}) fill(bp, x, 6, z, x, 11, z, BEAM);
        }
        for (int z : new int[]{-166, -154}) fill(bp, 9, 16, z, 35, 16, z, BEAM);
        for (int x : new int[]{10, 34}) {
            fill(bp, x, 12, -171, x, 12, -149, BEAM);
            for (int z : new int[]{-166, -154}) {
                hallColumn(bp, x, z, 6, 11);
                fill(bp, x, 13, z, x, 16, z, BEAM);
            }
        }
        for (int z : new int[]{-171, -149}) {
            XiaDir dir = z == -149 ? XiaDir.SOUTH : XiaDir.NORTH;
            for (int cx : new int[]{7, 13, 18, 26, 31, 37}) {
                int w = cx == 18 || cx == 26 ? 0 : 1;
                fill(bp, cx-w, 7, z, cx+w, 7, z, BEAM);
                fill(bp, cx-w, 8, z, cx+w, 10, z, XiaKeys.lattice(dir));
            }
            fill(bp, 21, 10, z, 23, 10, z, face("hall_lintel", dir));
        }
        for (int x : new int[]{4, 40}) for (int z : new int[]{-169, -163, -157, -152}) {
            fill(bp, x, 7, z-1, x, 7, z+1, BEAM);
            fill(bp, x, 8, z-1, x, 10, z+1, XiaKeys.lattice(x == 4 ? XiaDir.WEST : XiaDir.EAST));
        }
        wideDoorZ(bp, 22, -149, 6, 3, XiaDir.SOUTH);
        fill(bp, 21, 8, -149, 23, 9, -149, face("hall_light", XiaDir.SOUTH));
        for (int z : new int[]{-174, -146}) {
            fill(bp, 1, 12, z, 43, 12, z, BEAM);
            for (int x : new int[]{1, 43}) hallColumn(bp, x, z, 6, 11);
        }
    }

    private void altar() {
        // 中间留出拜道，前低后高，礼器从门口即可看见。
        fill(bp, 12, 6, -168, 32, 6, -157, BASE);
        fill(bp, 13, 6, -167, 31, 6, -158, FLOOR);
        fill(bp, 20, 6, -157, 24, 6, -157, XiaKeys.stair("rammed_earth_stairs", XiaDir.NORTH, "bottom"));
        fill(bp, 14, 7, -167, 30, 7, -164, BEAM);
        for (int x = 12; x <= 32; x++) {
            int d = Math.abs(x-22);
            int top = d <= 2 ? 12 : d <= 7 ? 11 : 10;
            String panel = d == 3 || d == 8 ? BEAM :
                    face(d == 2 || d == 7 || d == 10 ? "hall_border" : "hall_panel", XiaDir.SOUTH);
            fill(bp, x, 6, -169, x, top-1, -169, panel);
            bp.put(x, top, -169, BEAM);
            if (d <= 1) bp.put(x, 10, -169, face(d == 0 ? "hall_seal" : "hall_wings", XiaDir.SOUTH));
        }
        putPot(bp, 22, 8, -165, "bronze_ding");
        putPot(bp, 22, 8, -167, "cinnabar_layer");
        for (int s : new int[]{-1, 1}) {
            putPot(bp, 22+s*6, 8, -165, "white_pottery_dou");
            putPot(bp, 22+s*8, 8, -165, "jade_cong");
            putPot(bp, 22+s*2, 7, -162, "bronze_jue");
            putPot(bp, 22+s*4, 7, -161, "lacquer_tray");
            int x = 22+s*9;
            bp.put(x, 7, -160, XiaKeys.st("hall_foot"));
            bp.put(x, 8, -160, XiaKeys.st("hall_capital"));
            bp.put(x, 9, -160, FLAME);
        }
    }

    private void gate() {
        for (int z : new int[]{-81, -80}) {
            fill(bp, 21, 1, z, 23, 2, z, XiaKeys.AIR);
            fill(bp, 21, 3, z, 23, 3, z, face("hall_light", z == -81 ? XiaDir.NORTH : XiaDir.SOUTH));
            fill(bp, 16, 4, z, 28, 5, z, BEAM);
            for (int x : new int[]{17, 20, 24, 27}) fill(bp, x, 1, z, x, 4, z, BEAM);
            for (int x : new int[]{18, 19, 25, 26}) fill(bp, x, 2, z, x, 3, z, XiaKeys.lattice(z == -81 ? XiaDir.NORTH : XiaDir.SOUTH));
            fill(bp, 21, 4, z, 23, 4, z, face("hall_lintel", z == -81 ? XiaDir.NORTH : XiaDir.SOUTH));
        }
        wideDoorZ(bp, 22, -80, 1, 3, XiaDir.SOUTH);
        for (int x : new int[]{17, 20, 24, 27}) {
            hallColumn(bp, x, -83, 1, 5);
            bp.put(x, 4, -79, XiaKeys.st("hall_capital"));
            fill(bp, x, 5, -83, x, 5, -78, BEAM);
        }
        for (int z : new int[]{-83, -78}) {
            fill(bp, 16, 5, z, 28, 5, z, BEAM);
        }
    }

    private void gallery(int wall, int front, XiaDir high, String label) {
        int step = Integer.signum(front-wall);
        fill(bp, wall, 0, -140, front, 0, -92, FLOOR);
        fill(bp, wall, 1, -140, wall, 1, -92, BASE);
        fill(bp, wall, 2, -140, wall, 7, -92, PALE);
        fill(bp, front, 5, -141, front, 5, -91, BEAM);
        for (int z = -140; z <= -92; z += 6) {
            hallColumn(bp, front, z, 1, 5);
            fill(bp, wall, 1, z, wall, 7, z, BEAM);
            fill(bp, wall, 5, z, front, 5, z, BEAM);
            if (z < -92) {
                fill(bp, wall, 2, z+2, wall, 4, z+4, XiaKeys.lattice(step > 0 ? XiaDir.EAST : XiaDir.WEST));
                fill(bp, wall, 5, z+1, wall, 5, z+5, BEAM);
            }
        }
        leanToRoof(bp, label, Math.min(wall, front+step), Math.max(wall, front+step), -142, -90, 6, high);
    }
}
