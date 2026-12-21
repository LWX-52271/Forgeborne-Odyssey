package com.lwx.forgeborneodyssey.world.xia;

/** Block offsets relative to the middle block (+8) of the original start chunk. */
public final class CapitalGrid {
    private CapitalGrid() {}
    public static final int STEP = 16;
    public static final int SPACING = 80;
    public static final int SALT = 63190517;
    public static final int SEPARATION = 70;
    public static final int CITY = XiaCapitalPlanner.RADIUS;
    public static final int WIDTH = 96;
    public static final int EDGE = CITY + WIDTH;

    public static double distance(int x, int z) {
        int dx = Math.max(0, Math.abs(x) - CITY);
        int dz = Math.max(0, Math.abs(z) - CITY);
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static int grade(int x, int z, int base, int ground, long seed) {
        double t = Math.min(1, distance(x, z) / WIDTH);
        // Gentle variation in width and relief, fading to zero at both seams.
        double phase = (seed & 65535) * 0.0001;
        double wave = Math.sin(x * .046 + phase) * Math.cos(z * .052 - phase);
        double weight = t * (1 - t);
        double u = t + .16 * wave * weight;
        double relief = 16 * weight * weight * (1.3 * wave + .45 * Math.sin((x + z) * .13));
        if (ground <= base) relief *= .35;
        return base + (int)Math.round((ground - base) * u * u * (3 - 2 * u) + relief);
    }

    public static boolean trail(int x, int z) {
        int step = -x - 248;
        if (step < 0 || step > 92) return false;
        int line = 64 + (int)Math.round(Math.sin(Math.max(0, step - 9) * .09)
                * Math.min(5, Math.max(0, step - 37) * .17));
        if (step < 18) return Math.abs(z - line) <= 1;
        if (step < 38) return z == line || z == line - 1;
        return z == line && (step < 73 || XiaCapitalLayout.rnd(x, z, 731) < (93-step) / 20.0);
    }

    public static int sector(int chunk) {
        // Random spread starts are in slots 0..9. Map each of the three disjoint
        // windows back to that range, also on the negative side of the origin.
        int slot = Math.floorMod(chunk + STEP, SPACING);
        return slot < 3 * STEP && slot % STEP < SPACING - SEPARATION
                ? slot / STEP - 1 : 2;
    }

    public static int min(int sector) { return sector < 0 ? -EDGE : sector == 0 ? -136 : 136; }
    public static int max(int sector) { return sector > 0 ? EDGE : sector == 0 ? 135 : -137; }
}
