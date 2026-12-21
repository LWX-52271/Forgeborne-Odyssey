package com.lwx.forgeborneodyssey.world.xia;

/** Coordinates relative to the start chunk's middle block. No block scans or world access. */
public final class CapitalProtection {
    private CapitalProtection() {}

    // Flat urban apron in XiaTerrain plus the narrow western approach. The slopes stay wild.
    public static boolean intersects(int x0, int z0, int x1, int z1) {
        return x1 >= -248 && x0 <= 152 && z1 >= -284 && z0 <= 198
                || x1 >= -340 && x0 <= -248 && z1 >= 59 && z0 <= 69;
    }

    // FEATURES can write into its centre chunk and the eight neighbours. Reject the
    // entire tree before roots, dirt, foliage or decorators can make partial changes.
    public static boolean blocksTree(int dxChunks, int dzChunks) {
        int x = dxChunks * 16, z = dzChunks * 16;
        return intersects(x - 24, z - 24, x + 23, z + 23);
    }

    /** Highest safe geology layer, even when the heightmap measures a palace roof. */
    public static int deepLimit(int lowestSurface) {
        return lowestSurface - (XiaCapitalPlanner.MAX_Y - XiaCapitalPlanner.MIN_Y + 1);
    }
}
