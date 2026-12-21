package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/**
 * Thatch roof generators: full four-slope hip roofs with raised ridge/hip caps and hanging eave
 * fringe, two-slope gable roofs, and single-slope lean-to roofs for galleries and sheds.
 */
public final class XiaRoofBuilder {
    private XiaRoofBuilder() {}

    // ------------------------------------------------------------------ hip roof

    public static void hipRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase) {
        hipRoof(bp, xa, xb, za, zb, yBase, true, true);
    }

    /**
     * Four-slope hip roof. Footprint should have odd width and depth (>=5). The outer ring sits at
     * yBase; each concentric ring rises half a block per ring step (every two rings rise one block).
     */
    public static void hipRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase,
                               boolean ridgeCap, boolean addEave) {
        if (xa > xb) { int t = xa; xa = xb; xb = t; }
        if (za > zb) { int t = za; za = zb; zb = t; }
        if (!bp.intersects(xa - 2, xb + 2, za - 2, zb + 2)) {
            return;
        }
        int topR = 0, topY = yBase;
        int xL = xa, xR = xb;
        boolean alongX = (xb - xa) >= (zb - za);
        for (int r = 0; ; r++) {
            int x0 = xa + r, x1 = xb - r, z0 = za + r, z1 = zb - r;
            if (x0 > x1 || z0 > z1) break;
            int w = x1 - x0 + 1, d = z1 - z0 + 1;
            int y = yBase + (r / 2);
            if (w == 1 || d == 1) {
                for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                    bp.put(x, y, z, XiaKeys.st("thatch_block"));
                    fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                }
                topR = r; topY = y; xL = x0; xR = x1;
                break;
            }
            boolean upper = (r & 1) == 1;
            boolean canHipCorner = w > 1 && d > 1;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                    boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                    if (corner && canHipCorner) {
                        int c = z == z0 ? (x == x0 ? 0 : 1) : (x == x0 ? 3 : 2); // NW0 NE1 SE2 SW3
                        bp.put(x, y, z, XiaKeys.hipCap(c, upper));
                        fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                        continue;
                    }
                    XiaDir facing = ringFacing(x, z, x0, x1, z0, z1);
                    String shape = roofShape(x, z, x0, x1, z0, z1, facing);
                    bp.put(x, y, z, XiaKeys.roof(upper, facing, shape));
                    fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                }
            }
        }
        if (ridgeCap) {
            // The top line was filled with thatch_block at topY; put a raised cap on the central line.
            if (alongX) {
                int zc = (za + zb) / 2;
                for (int x = xL; x <= xR; x++) {
                    bp.put(x, topY + 1, zc, XiaKeys.ridgeCap(true));
                }
            } else {
                int xc = (xa + xb) / 2;
                for (int z = za + topR; z <= zb - topR; z++) {
                    bp.put(xc, topY + 1, z, XiaKeys.ridgeCap(false));
                }
            }
        }
        if (addEave) {
            addEaveRing(bp, xa, xb, za, zb, yBase);
        }
    }

    public static void addEaveRing(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase) {
        int ey = yBase - 1;
        String north = XiaKeys.eave(XiaDir.NORTH);
        String south = XiaKeys.eave(XiaDir.SOUTH);
        String west = XiaKeys.eave(XiaDir.WEST);
        String east = XiaKeys.eave(XiaDir.EAST);
        // 檐口直接挂在屋面最外圈的正下方（同一平面范围），保证每块檐板都与屋面/墙体面相邻，
        // 不再悬空到 footprint 之外一格。
        for (int x = xa; x <= xb; x++) {
            bp.put(x, ey, za, north);
            bp.put(x, ey, zb, south);
        }
        for (int z = za; z <= zb; z++) {
            bp.put(xa, ey, z, west);
            bp.put(xb, ey, z, east);
        }
        bp.put(xa, ey, za, XiaKeys.modProps("thatch_eave_corner", "facing=north"));
        bp.put(xb, ey, za, XiaKeys.modProps("thatch_eave_corner", "facing=east"));
        bp.put(xa, ey, zb, XiaKeys.modProps("thatch_eave_corner", "facing=west"));
        bp.put(xb, ey, zb, XiaKeys.modProps("thatch_eave_corner", "facing=south"));
    }

    /**
     * 重檐下檐（裙檐）：只铺最外 {@code rStop + 1} 圈，中心留给上层楼身/屋顶，不生成屋脊。
     * 外层第 0 圈落在 yBase，每两圈抬高 1 格，与 hipRoof 的坡度完全一致。
     * fillCore=true 时把最内圈围成的矩形用茅草填实，作为上层楼身的承托面。
     */
    public static void skirtRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase,
                                 int rStop, boolean fillCore) {
        if (xa > xb) { int t = xa; xa = xb; xb = t; }
        if (za > zb) { int t = za; za = zb; zb = t; }
        if (!bp.intersects(xa - 2, xb + 2, za - 2, zb + 2)) return;
        for (int r = 0; r <= rStop; r++) {
            int x0 = xa + r, x1 = xb - r, z0 = za + r, z1 = zb - r;
            if (x0 > x1 || z0 > z1) break;
            int y = yBase + (r / 2);
            boolean upper = (r & 1) == 1;
            int w = x1 - x0 + 1, d = z1 - z0 + 1;
            if (w == 1 || d == 1) {
                for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                    bp.put(x, y, z, XiaKeys.st("thatch_block"));
                    fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                }
                break;
            }
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                    boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                    if (corner) {
                        int c = z == z0 ? (x == x0 ? 0 : 1) : (x == x0 ? 3 : 2);
                        bp.put(x, y, z, XiaKeys.hipCap(c, upper));
                        fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                    } else {
                        XiaDir facing = ringFacing(x, z, x0, x1, z0, z1);
                        String shape = roofShape(x, z, x0, x1, z0, z1, facing);
                        bp.put(x, y, z, XiaKeys.roof(upper, facing, shape));
                        fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                    }
                }
            }
        }
        if (fillCore) {
            int x0 = xa + rStop, x1 = xb - rStop, z0 = za + rStop, z1 = zb - rStop;
            int y = yBase + (rStop / 2) + 1;
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                bp.put(x, y, z, XiaKeys.st("thatch_block"));
            }
        }
        addEaveRing(bp, xa, xb, za, zb, yBase);
    }

    /** 攒尖/方锥顶：与四坡顶同一套排水坡度，用于角楼、望楼、圆形粮仓的近似方锥。 */
    public static void pyramidRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase) {
        hipRoof(bp, xa, xb, za, zb, yBase, true, true);
    }

    private static XiaDir ringFacing(int x, int z, int x0, int x1, int z0, int z1) {
        if (x < x0 || x > x1 || z < z0 || z > z1) return null;
        if (x != x0 && x != x1 && z != z0 && z != z1) return null;
        if (x == x0) return XiaDir.EAST;
        if (x == x1) return XiaDir.WEST;
        return z == z0 ? XiaDir.SOUTH : XiaDir.NORTH;
    }

    /** 把阶梯状屋面的每一级向下填到檐口高度，避免半格抬升造成仅对角相接的空腔与悬空屋面。 */
    private static void fillUnder(XiaBlueprint bp, int x, int z, int y, int yBase, String key) {
        for (int yy = y - 1; yy >= yBase; yy--) {
            if (bp.getId(x, yy, z) <= XiaBlueprint.AIR) bp.put(x, yy, z, key);
        }
    }

    private static boolean canTakeShape(int x, int z, XiaDir facing, XiaDir side, int x0, int x1, int z0, int z1) {
        int bx = x + side.dx, bz = z + side.dz;
        XiaDir beyond = ringFacing(bx, bz, x0, x1, z0, z1);
        return beyond == null || beyond != facing;
    }

    private static String roofShape(int x, int z, int x0, int x1, int z0, int z1, XiaDir facing) {
        XiaDir frontFacing = ringFacing(x + facing.dx, z + facing.dz, x0, x1, z0, z1);
        if (frontFacing != null && frontFacing.axis().charAt(0) != facing.axis().charAt(0)
                && canTakeShape(x, z, facing, frontFacing.opposite(), x0, x1, z0, z1)) {
            return frontFacing == facing.counterClockwise() ? "outer_left" : "corner";
        }
        XiaDir back = facing.opposite();
        XiaDir backFacing = ringFacing(x + back.dx, z + back.dz, x0, x1, z0, z1);
        if (backFacing != null && backFacing.axis().charAt(0) != facing.axis().charAt(0)
                && canTakeShape(x, z, facing, backFacing, x0, x1, z0, z1)) {
            return backFacing == facing.counterClockwise() ? "inner_left" : "inner";
        }
        return "straight";
    }

    // ------------------------------------------------------------------ gable roof

    /**
     * Two-slope thatch roof. ridgeAlongX=true: ridge runs east-west, footprint depth (zb-za+1)
     * must be odd. Gable ends are filled below the roof slope with {@code gableKey} when non-null.
     * yBase is the height of the lowest side rows (eaves); roof rises inward.
     */
    public static void gableRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase,
                                 boolean ridgeAlongX, String gableKey, boolean addEave) {
        if (xa > xb) { int t = xa; xa = xb; xb = t; }
        if (za > zb) { int t = za; za = zb; zb = t; }
        if (!bp.intersects(xa - 2, xb + 2, za - 2, zb + 2)) return;
        if (ridgeAlongX) {
            int D = zb - za + 1;
            int half = D / 2;
            int zc = za + half;
            for (int r = 0; r < half; r++) {
                int y = yBase + r / 2;
                boolean upper = (r & 1) == 1;
                int zn = za + r, zs = zb - r;
                String northKey = XiaKeys.roof(upper, XiaDir.SOUTH, "straight");
                String southKey = XiaKeys.roof(upper, XiaDir.NORTH, "straight");
                for (int x = xa; x <= xb; x++) {
                    bp.put(x, y, zn, northKey);
                    bp.put(x, y, zs, southKey);
                    fillUnder(bp, x, zn, y, yBase, XiaKeys.st("thatch_block"));
                    fillUnder(bp, x, zs, y, yBase, XiaKeys.st("thatch_block"));
                }
                if (gableKey != null) {
                    for (int x : new int[]{xa, xb}) {
                        for (int z = zn + 1; z < zs; z++) {
                            for (int yy = y; yy > y - 1; yy--) bp.air(x, yy, z);
                        }
                    }
                }
            }
            int yTop = yBase + (half - 1) / 2;
            for (int x = xa; x <= xb; x++) {
                bp.put(x, yTop, zc, XiaKeys.st("thatch_block"));
                fillUnder(bp, x, zc, yTop, yBase, XiaKeys.st("thatch_block"));
            }
            for (int x = xa; x <= xb; x++) bp.put(x, yTop + 1, zc, XiaKeys.ridgeCap(true));
            // Fill gable triangles under the slopes at both ends.
            if (gableKey != null) {
                for (int r = 0; r < half; r++) {
                    int y = yBase + r / 2;
                    int zn = za + r, zs = zb - r;
                    for (int z = zn + 1; z < zs; z++) {
                        int triBase = yBase;
                        for (int x : new int[]{xa, xb}) {
                            for (int yy = triBase; yy <= y; yy++) {
                                if (bp.getId(x, yy, z) == XiaBlueprint.UNSET) bp.put(x, yy, z, gableKey);
                            }
                        }
                    }
                }
                for (int x : new int[]{xa, xb}) {
                    for (int yy = yBase; yy <= yTop; yy++) bp.put(x, yy, zc, gableKey);
                }
            }
        } else {
            int W = xb - xa + 1;
            int half = W / 2;
            int xc = xa + half;
            for (int r = 0; r < half; r++) {
                int y = yBase + r / 2;
                boolean upper = (r & 1) == 1;
                int xw = xa + r, xe = xb - r;
                String westKey = XiaKeys.roof(upper, XiaDir.EAST, "straight");
                String eastKey = XiaKeys.roof(upper, XiaDir.WEST, "straight");
                for (int z = za; z <= zb; z++) {
                    bp.put(xw, y, z, westKey);
                    bp.put(xe, y, z, eastKey);
                    fillUnder(bp, xw, z, y, yBase, XiaKeys.st("thatch_block"));
                    fillUnder(bp, xe, z, y, yBase, XiaKeys.st("thatch_block"));
                }
            }
            int yTop = yBase + (half - 1) / 2;
            for (int z = za; z <= zb; z++) {
                bp.put(xc, yTop, z, XiaKeys.st("thatch_block"));
                fillUnder(bp, xc, z, yTop, yBase, XiaKeys.st("thatch_block"));
            }
            for (int z = za; z <= zb; z++) bp.put(xc, yTop + 1, z, XiaKeys.ridgeCap(false));
            if (gableKey != null) {
                for (int r = 0; r < half; r++) {
                    int y = yBase + r / 2;
                    int xw = xa + r, xe = xb - r;
                    for (int x = xw + 1; x < xe; x++) {
                        for (int z : new int[]{za, zb}) {
                            for (int yy = yBase; yy <= y; yy++) {
                                if (bp.getId(x, yy, z) == XiaBlueprint.UNSET) bp.put(x, yy, z, gableKey);
                            }
                        }
                    }
                }
                for (int z : new int[]{za, zb}) {
                    for (int yy = yBase; yy <= yTop; yy++) bp.put(xc, yy, z, gableKey);
                }
            }
        }
        if (addEave) addEaveRing(bp, xa, xb, za, zb, yBase);
    }

    // ------------------------------------------------------------------ lean-to roof

    /**
     * Single-slope shed roof. highDir points toward the high side (wall side); low side is opposite.
     * Footprint spans xa..xb, za..zb. yBase is the lowest (low side) row height.
     */
    public static void leanToRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase, XiaDir highDir) {
        if (!bp.intersects(xa - 2, xb + 2, za - 2, zb + 2)) return;
        if (highDir == XiaDir.NORTH) {
            for (int r = 0; zb - r >= za; r++) {
                int y = yBase + r / 2;
                String key = XiaKeys.roof((r & 1) == 1, XiaDir.NORTH, "straight");
                for (int x = xa; x <= xb; x++) {
                    bp.put(x, y, zb - r, key);
                    fillUnder(bp, x, zb - r, y, yBase, XiaKeys.st("thatch_block"));
                }
            }
            for (int x = xa; x <= xb; x++) bp.put(x, yBase - 1, zb, XiaKeys.eave(XiaDir.NORTH));
        } else if (highDir == XiaDir.SOUTH) {
            for (int r = 0; za + r <= zb; r++) {
                int y = yBase + r / 2;
                String key = XiaKeys.roof((r & 1) == 1, XiaDir.SOUTH, "straight");
                for (int x = xa; x <= xb; x++) {
                    bp.put(x, y, za + r, key);
                    fillUnder(bp, x, za + r, y, yBase, XiaKeys.st("thatch_block"));
                }
            }
            for (int x = xa; x <= xb; x++) bp.put(x, yBase - 1, za, XiaKeys.eave(XiaDir.SOUTH));
        } else if (highDir == XiaDir.WEST) {
            for (int r = 0; xb - r >= xa; r++) {
                int y = yBase + r / 2;
                String key = XiaKeys.roof((r & 1) == 1, XiaDir.WEST, "straight");
                for (int z = za; z <= zb; z++) {
                    bp.put(xb - r, y, z, key);
                    fillUnder(bp, xb - r, z, y, yBase, XiaKeys.st("thatch_block"));
                }
            }
            for (int z = za; z <= zb; z++) bp.put(xb, yBase - 1, z, XiaKeys.eave(XiaDir.WEST));
        } else {
            for (int r = 0; xa + r <= xb; r++) {
                int y = yBase + r / 2;
                String key = XiaKeys.roof((r & 1) == 1, XiaDir.EAST, "straight");
                for (int z = za; z <= zb; z++) {
                    bp.put(xa + r, y, z, key);
                    fillUnder(bp, xa + r, z, y, yBase, XiaKeys.st("thatch_block"));
                }
            }
            for (int z = za; z <= zb; z++) bp.put(xa, yBase - 1, z, XiaKeys.eave(XiaDir.EAST));
        }
    }

    // ------------------------------------------------------------------ second-stage additions

    /** 歇山顶（四坡下檐 + 两坡上部 + 山花）：用于官署、宗庙侧殿、贵族正堂，兼作攒尖以外的礼制屋顶。 */
    public static void gableHipRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase,
                                    boolean ridgeAlongX, String gableKey, boolean addEave) {
        if (xa > xb) { int t = xa; xa = xb; xb = t; }
        if (za > zb) { int t = za; za = zb; zb = t; }
        if (!bp.intersects(xa - 2, xb + 2, za - 2, zb + 2)) return;
        int W = xb - xa + 1, D = zb - za + 1;
        if (W < 7 || D < 7) { hipRoof(bp, xa, xb, za, zb, yBase, true, addEave); return; }
        if (ridgeAlongX) {
            int half = D / 2;
            int hipR = Math.min(4, Math.max(2, Math.min(W, D) / 6));
            if (hipR >= half) hipR = Math.max(1, half - 1);
            for (int r = 0; r < half; r++) {
                int y = yBase + r / 2;
                boolean upper = (r & 1) == 1;
                if (r <= hipR) {
                    int x0 = xa + r, x1 = xb - r, z0 = za + r, z1 = zb - r;
                    for (int x = x0; x <= x1; x++) {
                        for (int z = z0; z <= z1; z++) {
                            if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                            boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                            if (corner) {
                                int c = z == z0 ? (x == x0 ? 0 : 1) : (x == x0 ? 3 : 2);
                                bp.put(x, y, z, XiaKeys.hipCap(c, upper));
                                fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                            } else {
                                XiaDir facing = ringFacing(x, z, x0, x1, z0, z1);
                                bp.put(x, y, z, XiaKeys.roof(upper, facing, roofShape(x, z, x0, x1, z0, z1, facing)));
                                fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                            }
                        }
                    }
                } else {
                    int xL = xa + hipR, xR = xb - hipR;
                    int zn = za + r, zs = zb - r;
                    for (int x = xL; x <= xR; x++) {
                        bp.put(x, y, zn, XiaKeys.roof(upper, XiaDir.SOUTH, "straight"));
                        bp.put(x, y, zs, XiaKeys.roof(upper, XiaDir.NORTH, "straight"));
                        fillUnder(bp, x, zn, y, yBase, XiaKeys.st("thatch_block"));
                        fillUnder(bp, x, zs, y, yBase, XiaKeys.st("thatch_block"));
                    }
                }
            }
            int xL = xa + hipR, xR = xb - hipR;
            // 山花：在下檐以上的山墙端面填实到屋面下皮
            int gableBase = yBase + hipR / 2;
            for (int z = za + hipR + 1; z <= zb - hipR - 1; z++) {
                int r = Math.min(z - za, zb - z);
                int yRoof = yBase + r / 2;
                for (int yy = gableBase + 1; yy < yRoof; yy++) {
                    if (gableKey != null) {
                        bp.put(xL, yy, z, gableKey);
                        bp.put(xR, yy, z, gableKey);
                    }
                }
            }
            // 正脊
            int zc = (za + zb) / 2;
            if ((D & 1) == 1) {
                int yTop = yBase + half / 2;
                for (int x = xL; x <= xR; x++) {
                    bp.put(x, yTop, zc, XiaKeys.st("thatch_block"));
                    fillUnder(bp, x, zc, yTop, yBase, XiaKeys.st("thatch_block"));
                }
                for (int x = xL; x <= xR; x++) bp.put(x, yTop + 1, zc, XiaKeys.ridgeCap(true));
            } else {
                int z0 = za + half - 1, z1 = za + half;
                int yTop = yBase + (half - 1) / 2;
                for (int z = z0; z <= z1; z++) {
                    for (int x = xL; x <= xR; x++) {
                        bp.put(x, yTop, z, XiaKeys.st("thatch_block"));
                        fillUnder(bp, x, z, yTop, yBase, XiaKeys.st("thatch_block"));
                    }
                    for (int x = xL; x <= xR; x++) bp.put(x, yTop + 1, z, XiaKeys.ridgeCap(true));
                }
            }
            // 戗脊端饰：四条垂脊在 hipR 圈的四角加脊帽
            for (int c = 0; c < 4; c++) {
                int cx = (c == 0 || c == 3) ? xa + hipR - 1 : xb - hipR + 1;
                int cz = (c < 2) ? za + hipR - 1 : zb - hipR + 1;
                bp.put(cx, yBase + (hipR - 1) / 2 + 1, cz, XiaKeys.hipCap(c));
            }
        } else {
            // 纵向歇山：交换 X/Z 角色，使用同一逻辑的镜像
            int half = W / 2;
            int hipR = Math.min(4, Math.max(2, Math.min(W, D) / 6));
            if (hipR >= half) hipR = Math.max(1, half - 1);
            for (int r = 0; r < half; r++) {
                int y = yBase + r / 2;
                boolean upper = (r & 1) == 1;
                if (r <= hipR) {
                    int x0 = xa + r, x1 = xb - r, z0 = za + r, z1 = zb - r;
                    for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                        if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                        boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                        if (corner) {
                            int c = z == z0 ? (x == x0 ? 0 : 1) : (x == x0 ? 3 : 2);
                            bp.put(x, y, z, XiaKeys.hipCap(c, upper));
                            fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                        } else {
                            XiaDir facing = ringFacing(x, z, x0, x1, z0, z1);
                            bp.put(x, y, z, XiaKeys.roof(upper, facing, roofShape(x, z, x0, x1, z0, z1, facing)));
                            fillUnder(bp, x, z, y, yBase, XiaKeys.st("thatch_block"));
                        }
                    }
                } else {
                    int zL = za + hipR, zR = zb - hipR;
                    int xw = xa + r, xe = xb - r;
                    for (int z = zL; z <= zR; z++) {
                        bp.put(xw, y, z, XiaKeys.roof(upper, XiaDir.EAST, "straight"));
                        bp.put(xe, y, z, XiaKeys.roof(upper, XiaDir.WEST, "straight"));
                        fillUnder(bp, xw, z, y, yBase, XiaKeys.st("thatch_block"));
                        fillUnder(bp, xe, z, y, yBase, XiaKeys.st("thatch_block"));
                    }
                }
            }
            int zL = za + hipR, zR = zb - hipR;
            int gableBase = yBase + hipR / 2;
            for (int x = xa + hipR + 1; x <= xb - hipR - 1; x++) {
                int r = Math.min(x - xa, xb - x);
                int yRoof = yBase + r / 2;
                for (int yy = gableBase + 1; yy < yRoof; yy++) {
                    if (gableKey != null) {
                        bp.put(x, yy, zL, gableKey);
                        bp.put(x, yy, zR, gableKey);
                    }
                }
            }
            int xc = (xa + xb) / 2;
            if ((W & 1) == 1) {
                int yTop = yBase + half / 2;
                for (int z = zL; z <= zR; z++) {
                    bp.put(xc, yTop, z, XiaKeys.st("thatch_block"));
                    fillUnder(bp, xc, z, yTop, yBase, XiaKeys.st("thatch_block"));
                }
                for (int z = zL; z <= zR; z++) bp.put(xc, yTop + 1, z, XiaKeys.ridgeCap(false));
            } else {
                int x0 = xa + half - 1, x1 = xa + half;
                int yTop = yBase + (half - 1) / 2;
                for (int x = x0; x <= x1; x++) {
                    for (int z = zL; z <= zR; z++) {
                        bp.put(x, yTop, z, XiaKeys.st("thatch_block"));
                        fillUnder(bp, x, z, yTop, yBase, XiaKeys.st("thatch_block"));
                    }
                    for (int z = zL; z <= zR; z++) bp.put(x, yTop + 1, z, XiaKeys.ridgeCap(false));
                }
            }
            for (int c = 0; c < 4; c++) {
                int cx = (c == 0 || c == 3) ? xa + hipR - 1 : xb - hipR + 1;
                int cz = (c < 2) ? za + hipR - 1 : zb - hipR + 1;
                bp.put(cx, yBase + (hipR - 1) / 2 + 1, cz, XiaKeys.hipCap(c));
            }
        }
        if (addEave) addEaveRing(bp, xa, xb, za, zb, yBase);
    }

    /** 木瓦/树皮两坡顶：深色木板叠涩成坡，山面以 gableKey 封闭；檐口用木板收边。 */
    public static void plankGableRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase,
                                       boolean ridgeAlongX, String plankKey, String gableKey) {
        if (xa > xb) { int t = xa; xa = xb; xb = t; }
        if (za > zb) { int t = za; za = zb; zb = t; }
        if (!bp.intersects(xa - 2, xb + 2, za - 2, zb + 2)) return;
        
        String ridgeProp = XiaKeys.mcProps("dark_oak_slab", "type=bottom", "waterlogged=false");
        String edgeProp = XiaKeys.mcProps("spruce_slab", "type=top", "waterlogged=false");
        if (ridgeAlongX) {
            int D = zb - za + 1, half = D / 2;
            for (int r = 0; r < half; r++) {
                int y = yBase + r / 2;
                int zn = za + r, zs = zb - r;
                for (int x = xa; x <= xb; x++) {
                    bp.put(x, y, zn, plankKey);
                    bp.put(x, y, zs, plankKey);
                    fillUnder(bp, x, zn, y, yBase, plankKey);
                    fillUnder(bp, x, zs, y, yBase, plankKey);
                }
            }
            int yTop = yBase + (half - 1) / 2;
            if ((D & 1) == 1) {
                int zc = za + half;
                for (int x = xa; x <= xb; x++) {
                    bp.put(x, yTop, zc, plankKey);
                    fillUnder(bp, x, zc, yTop, yBase, plankKey);
                }
                for (int x = xa; x <= xb; x++) bp.put(x, yTop + 1, zc, ridgeProp);
            }
            if (gableKey != null) {
                for (int z = za + 1; z <= zb - 1; z++) {
                    int r = Math.min(z - za, zb - z);
                    int yRoof = yBase + r / 2;
                    for (int yy = yBase; yy < yRoof; yy++) {
                        bp.put(xa, yy, z, gableKey);
                        bp.put(xb, yy, z, gableKey);
                    }
                }
                // 山面露出深色木骨中柱
                for (int yy = yBase; yy <= yTop; yy++) {
                    bp.put(xa, yy, za + half, XiaKeys.darkBeamY());
                    bp.put(xb, yy, za + half, XiaKeys.darkBeamY());
                }
            }
            for (int x = xa; x <= xb; x++) {
                bp.put(x, yBase - 1, za, edgeProp);
                bp.put(x, yBase - 1, zb, edgeProp);
            }
            for (int z = za; z <= zb; z++) {
                bp.put(xa, yBase - 1, z, edgeProp);
                bp.put(xb, yBase - 1, z, edgeProp);
            }
        } else {
            int W = xb - xa + 1, half = W / 2;
            for (int r = 0; r < half; r++) {
                int y = yBase + r / 2;
                int xw = xa + r, xe = xb - r;
                for (int z = za; z <= zb; z++) {
                    bp.put(xw, y, z, plankKey);
                    bp.put(xe, y, z, plankKey);
                    fillUnder(bp, xw, z, y, yBase, plankKey);
                    fillUnder(bp, xe, z, y, yBase, plankKey);
                }
            }
            int yTop = yBase + (half - 1) / 2;
            if ((W & 1) == 1) {
                int xc = xa + half;
                for (int z = za; z <= zb; z++) {
                    bp.put(xc, yTop, z, plankKey);
                    fillUnder(bp, xc, z, yTop, yBase, plankKey);
                }
                for (int z = za; z <= zb; z++) bp.put(xc, yTop + 1, z, ridgeProp);
            }
            if (gableKey != null) {
                for (int x = xa + 1; x <= xb - 1; x++) {
                    int r = Math.min(x - xa, xb - x);
                    int yRoof = yBase + r / 2;
                    for (int yy = yBase; yy < yRoof; yy++) {
                        bp.put(x, yy, za, gableKey);
                        bp.put(x, yy, zb, gableKey);
                    }
                }
                for (int yy = yBase; yy <= yTop; yy++) {
                    bp.put(xa + half, yy, za, XiaKeys.darkBeamY());
                    bp.put(xa + half, yy, zb, XiaKeys.darkBeamY());
                }
            }
            for (int z = za; z <= zb; z++) {
                bp.put(xa, yBase - 1, z, edgeProp);
                bp.put(xb, yBase - 1, z, edgeProp);
            }
            for (int x = xa; x <= xb; x++) {
                bp.put(x, yBase - 1, za, edgeProp);
                bp.put(x, yBase - 1, zb, edgeProp);
            }
        }
    }

    /** 木板单坡顶（工棚、窑棚、晾棚、廊道）。highDir 指向高侧；yBase 是低侧檐口层。 */
    public static void plankLeanToRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase,
                                        XiaDir highDir, String plankKey) {
        if (xa > xb) { int t = xa; xa = xb; xb = t; }
        if (za > zb) { int t = za; za = zb; zb = t; }
        String edgeProp = XiaKeys.mcProps("spruce_slab", "type=top", "waterlogged=false");
        if (highDir == XiaDir.NORTH) {
            for (int r = 0; zb - r >= za; r++) {
                int y = yBase + r / 2;
                for (int x = xa; x <= xb; x++) {
                    bp.put(x, y, zb - r, plankKey);
                    fillUnder(bp, x, zb - r, y, yBase, plankKey);
                }
            }
            for (int x = xa; x <= xb; x++) bp.put(x, yBase - 1, zb, edgeProp);
        } else if (highDir == XiaDir.SOUTH) {
            for (int r = 0; za + r <= zb; r++) {
                int y = yBase + r / 2;
                for (int x = xa; x <= xb; x++) {
                    bp.put(x, y, za + r, plankKey);
                    fillUnder(bp, x, za + r, y, yBase, plankKey);
                }
            }
            for (int x = xa; x <= xb; x++) bp.put(x, yBase - 1, za, edgeProp);
        } else if (highDir == XiaDir.WEST) {
            for (int r = 0; xb - r >= xa; r++) {
                int y = yBase + r / 2;
                for (int z = za; z <= zb; z++) {
                    bp.put(xb - r, y, z, plankKey);
                    fillUnder(bp, xb - r, z, y, yBase, plankKey);
                }
            }
            for (int z = za; z <= zb; z++) bp.put(xb, yBase - 1, z, edgeProp);
        } else {
            for (int r = 0; xa + r <= xb; r++) {
                int y = yBase + r / 2;
                for (int z = za; z <= zb; z++) {
                    bp.put(xa + r, y, z, plankKey);
                    fillUnder(bp, xa + r, z, y, yBase, plankKey);
                }
            }
            for (int z = za; z <= zb; z++) bp.put(xa, yBase - 1, z, edgeProp);
        }
    }

    /** 泥/夯土平顶带女儿墙（仓储、手工业平台、附属用房）。 */
    public static void flatRoof(XiaBlueprint bp, int xa, int xb, int za, int zb, int yBase,
                                String deckKey, String parapetKey) {
        if (xa > xb) { int t = xa; xa = xb; xb = t; }
        if (za > zb) { int t = za; za = zb; zb = t; }
        for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++) bp.put(x, yBase, z, deckKey);
        for (int y = yBase + 1; y <= yBase + 2; y++) {
            for (int x = xa; x <= xb; x++) { bp.put(x, y, za, parapetKey); bp.put(x, y, zb, parapetKey); }
            for (int z = za + 1; z <= zb - 1; z++) { bp.put(xa, y, z, parapetKey); bp.put(xb, y, z, parapetKey); }
        }
        for (int x = xa; x <= xb; x += 4) {
            bp.put(x, yBase + 3, za, XiaKeys.darkBeamX());
            bp.put(x, yBase + 3, zb, XiaKeys.darkBeamX());
        }
    }
}
