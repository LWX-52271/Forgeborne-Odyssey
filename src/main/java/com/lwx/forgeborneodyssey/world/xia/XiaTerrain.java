package com.lwx.forgeborneodyssey.world.xia;

import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaBlueprint;
import com.lwx.forgeborneodyssey.world.xia.blueprint.XiaKeys;

/**
 * Deterministic loess-plain terrain. The whole walled capital sits on one level plain; outside the
 * city the buffer rises into low grassy hills with thicker soil.
 */
public final class XiaTerrain {
    private XiaTerrain() {}

    private static double smooth(double t) { return t * t * (3 - 2 * t); }

    private static double vnoise(double x, double z, int salt) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        double fx = smooth(x - xi), fz = smooth(z - zi);
        double a = XiaCapitalLayout.rnd(xi, zi, salt);
        double b = XiaCapitalLayout.rnd(xi + 1, zi, salt);
        double c = XiaCapitalLayout.rnd(xi, zi + 1, salt);
        double d = XiaCapitalLayout.rnd(xi + 1, zi + 1, salt);
        double ab = a + (b - a) * fx, cd = c + (d - c) * fx;
        return ab + (cd - ab) * fz;
    }

    /** Surface block Y (relative to G) at world column x,z. 0 = default flat plaza level. */
    public static int height(int x, int z) {
        // Flattened urban plain (palace city, outer quarters, cemetery, ritual precinct + apron)
        int dx = Math.max(0, Math.max(-248 - x, x - 152));
        int dz = Math.max(0, Math.max(-284 - z, z - 198));
        if (dx == 0 && dz == 0) return 0;
        double d = Math.sqrt((double) dx * dx + (double) dz * dz);
        double t = Math.min(1.35, d / 112.0);
        double n1 = vnoise(x / 62.0, z / 62.0, 11);
        double n2 = vnoise(x / 21.0, z / 21.0, 12);
        double raw = t * t * (0.55 + 4.0 * n1 * n1 + 1.15 * n1) + t * 0.9 * n2 + 0.25;
        int e = XiaCapitalLayout.BOX_RADIUS - Math.max(Math.abs(x), Math.abs(z));
        if (e < 16) {
            double f = Math.max(0, e) / 16.0;
            raw *= f * f;
        }
        return (int) Math.round(Math.max(0, raw));
    }

    public static boolean inCore(int x, int z) {
        return height(x, z) == 0;
    }

    public static void build(XiaBlueprint bp) {
        int minX = Math.max(bp.minX(), -XiaCapitalLayout.BOX_RADIUS);
        int maxX = Math.min(bp.maxX(), XiaCapitalLayout.BOX_RADIUS);
        int minZ = Math.max(bp.minZ(), -XiaCapitalLayout.BOX_RADIUS);
        int maxZ = Math.min(bp.maxZ(), XiaCapitalLayout.BOX_RADIUS);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int top = height(x, z);
                int stoneTop = Math.min(top - 2, -2);
                for (int y = bp.minY(); y < top; y++) {
                    String key;
                    if (y <= stoneTop) key = XiaKeys.STONE;
                    else if (y <= top - 2) key = (top > 1 && ((x * 7 + z * 13 + y) & 7) == 0) ? XiaKeys.GRAVEL : XiaKeys.DIRT;
                    else key = XiaKeys.DIRT;
                    bp.put(x, y, z, key);
                }
                bp.put(x, top, z, XiaKeys.GRASS);
                for (int y = top + 1; y <= bp.maxY(); y++) bp.air(x, y, z);
            }
        }
    }

    /** West path starts beyond the ring road. Leave trees and built surfaces intact. */
    static void westPath(XiaBlueprint bp) {
        for (int x = -285; x <= -248; x++) for (int z = 63; z <= 65; z++) {
            if (!CapitalGrid.trail(x,z) || !XiaKeys.GRASS.equals(bp.getKey(x,0,z))) continue;
            String plant = bp.getKey(x,1,z);
            if (!XiaKeys.AIR.equals(plant) && !XiaKeys.SHORT_GRASS.equals(plant)
                    && !"minecraft:fern".equals(plant) && !"minecraft:dandelion".equals(plant)) continue;
            bp.air(x,1,z);
            bp.put(x,0,z, XiaCapitalLayout.randInt(x,z,513,7) == 0 ? XiaKeys.GRAVEL : XiaKeys.COARSE_DIRT);
        }
    }

    /** A shallow natural pond carved into outer meadow. Water sits at y=pondLevel. */
    public static void pond(XiaBlueprint bp, int cx, int cz, int rx, int rz, int level) {
        for (int x = cx - rx - 2; x <= cx + rx + 2; x++) {
            for (int z = cz - rz - 2; z <= cz + rz + 2; z++) {
                double d = Math.pow((x - cx) / (double) rx, 2) + Math.pow((z - cz) / (double) rz, 2);
                if (d > 1.15) continue;
                if (d <= 1.0) {
                    for (int y = level; y <= level + 4; y++) bp.air(x, y, z);
                    bp.put(x, level - 1, z, XiaKeys.WATER);
                    bp.put(x, level - 2, z, XiaKeys.CLAY);
                    bp.put(x, level - 3, z, XiaKeys.DIRT);
                    if (d > 0.72) bp.put(x, level, z, XiaKeys.SAND);
                } else {
                    // muddy bank with grass spilling over
                    bp.put(x, level, z, Math.abs(x * 3 + z * 5) % 4 == 0 ? XiaKeys.GRAVEL : XiaKeys.GRASS);
                    for (int y = level + 1; y <= level + 3; y++) bp.air(x, y, z);
                }
            }
        }
    }
}
