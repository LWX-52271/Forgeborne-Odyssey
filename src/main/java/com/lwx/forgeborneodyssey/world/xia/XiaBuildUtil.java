package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaDir;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/** Shared primitives for the capital planners. */
public final class XiaBuildUtil {
    private XiaBuildUtil() {}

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
        if (x0 > x1) { int t = x0; x0 = x1; x1 = t; }
        if (y0 > y1) { int t = y0; y0 = y1; y1 = t; }
        if (z0 > z1) { int t = z0; z0 = z1; z1 = t; }
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                for (int y = y0; y <= y1; y++)
                    bp.air(x, y, z);
    }

    /** Wall rectangle outline from y0..y1 with block key. Corners included once. */
    public static void wallOutline(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y0, int y1, String key) {
        for (int y = y0; y <= y1; y++) {
            fill(bp, x0, y, z0, x1, y, z0, key);
            fill(bp, x0, y, z1, x1, y, z1, key);
            fill(bp, x0, y, z0 + 1, x0, y, z1 - 1, key);
            fill(bp, x1, y, z0 + 1, x1, y, z1 - 1, key);
        }
    }

    public static void groundFlat(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y, String key) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                bp.put(x, y, z, key);
    }

    /** Paint the current terrain surface (block at XiaTerrain.height) within a rectangle. */
    public static void paintSurface(XiaBlueprint bp, int x0, int x1, int z0, int z1, String key) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                bp.put(x, XiaTerrain.height(x, z), z, key);
    }

    /** Paint terrain surface only where the column is still natural grass (keeps structures). */
    public static void paintSurfaceIfGrass(XiaBlueprint bp, int x0, int x1, int z0, int z1, String key) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                int y = XiaTerrain.height(x, z);
                if (XiaKeys.GRASS.equals(bp.getKey(x, y, z))) bp.put(x, y, z, key);
            }
    }

    /**
     * Flatten a building pad to siteTop (block Y of the resulting surface). Fills foundation down
     * to terrain and clears air above up to clearHeight. Returns nothing; callers build at siteTop.
     */
    public static void pad(XiaBlueprint bp, int x0, int x1, int z0, int z1, int siteTop, String fillKey, String surfaceKey) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int h = XiaTerrain.height(x, z);
                if (h < siteTop) {
                    for (int y = h + 1; y < siteTop; y++) bp.put(x, y, z, fillKey);
                } else if (h > siteTop) {
                    for (int y = siteTop + 1; y <= h; y++) bp.air(x, y, z);
                }
                bp.put(x, siteTop, z, surfaceKey);
                for (int y = siteTop + 1; y <= Math.min(bp.maxY(), siteTop + 24); y++) bp.air(x, y, z);
            }
        }
    }

    // ------------------------------------------------------------------ trees

    public static void oak(XiaBlueprint bp, int x, int z, int trunkTopY, int baseTrunk, int salt, String logId, String leavesId) {
        int ground = XiaTerrain.height(x, z);
        int trunk = baseTrunk + XiaCapitalLayout.randInt(x, z, salt, 2);
        String log = XiaKeys.log(logId, "y");
        for (int y = ground + 1; y <= ground + trunk; y++) bp.put(x, y, z, log);
        int topY = ground + trunk;
        String leaf = XiaKeys.leaves(leavesId);
        int r = 2;
        for (int dy = -2; dy <= 1; dy++) {
            int rr = dy == 1 ? 1 : (dy == 0 ? 2 : 2);
            for (int dx = -rr; dx <= rr; dx++) {
                for (int dz = -rr; dz <= rr; dz++) {
                    if (Math.abs(dx) == rr && Math.abs(dz) == rr && ((dx * 3 + dz * 5 + dy + salt) & 1) == 0) continue;
                    if (dy == 1 && Math.abs(dx) + Math.abs(dz) > 1) continue;
                    int yy = topY + dy + 1;
                    if (bp.getId(x + dx, yy, z + dz) == XiaBlueprint.UNSET || XiaKeys.AIR.equals(bp.getKey(x + dx, yy, z + dz))) {
                        // only replace air/unset and not wood
                        if (!XiaKeys.AIR.equals(bp.getKey(x + dx, yy, z + dz)) && bp.getId(x + dx, yy, z + dz) != XiaBlueprint.UNSET) continue;
                        bp.put(x + dx, yy, z + dz, leaf);
                    }
                }
            }
        }
        bp.put(x, topY + 2, z, leaf);
    }

    /** Small shrub cluster (leaves) growing on grass. */
    public static void bush(XiaBlueprint bp, int x, int z, String leavesId) {
        int gy = XiaTerrain.height(x, z);
        if (!XiaKeys.GRASS.equals(bp.getKey(x, gy, z))) return;
        bp.put(x, gy + 1, z, XiaKeys.leaves(leavesId));
    }

    /** Wooden fence square pen with an opening on one side. */
    public static void fenceRect(XiaBlueprint bp, int x0, int x1, int z0, int z1, int y, String id, int openSide, int openAt, int openW) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!(x == x0 || x == x1 || z == z0 || z == z1)) continue;
                if (openSide == 0 && z == z1 && Math.abs(x - openAt) <= openW / 2) continue; // south
                if (openSide == 1 && x == x0 && Math.abs(z - openAt) <= openW / 2) continue; // west
                if (openSide == 2 && z == z0 && Math.abs(x - openAt) <= openW / 2) continue; // north
                if (openSide == 3 && x == x1 && Math.abs(z - openAt) <= openW / 2) continue; // east
                bp.put(x, y, z, id);
            }
        }
    }
}
