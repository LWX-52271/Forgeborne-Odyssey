package com.lwx.forgeborneodyssey.geology;

public final class GeoNoise {
    private GeoNoise() {}

    public static double seedHash(int x, int z, long seed, int scale) {
        int ix = Math.floorDiv(x, scale);
        int iz = Math.floorDiv(z, scale);
        long h = mix64(ix * 0x9E3779B97F4A7C15L + iz * 0xC6A4A7935BD1E995L + seed);
        return (double)(h & 0xFFFFFFFFL) / (double)0x7FFFFFFFL - 1.0;
    }

    public static long seedHashLong(int x, int z, long seed) {
        return mix64(x * 0x9E3779B97F4A7C15L + z * 0xC6A4A7935BD1E995L + seed);
    }

    public static double perlinNoise(double x, double z, long seed) {
        int ix = (int)Math.floor(x);
        int iz = (int)Math.floor(z);
        double fx = x - ix;
        double fz = z - iz;

        fx = fx * fx * (3.0 - 2.0 * fx);
        fz = fz * fz * (3.0 - 2.0 * fz);

        double v00 = hashUnit(ix, iz, seed);
        double v10 = hashUnit(ix + 1, iz, seed);
        double v01 = hashUnit(ix, iz + 1, seed);
        double v11 = hashUnit(ix + 1, iz + 1, seed);

        return (v00 * (1.0 - fx) + v10 * fx) * (1.0 - fz)
             + (v01 * (1.0 - fx) + v11 * fx) * fz;
    }

    public static double continentalityNoise(int x, int z, long worldSeed) {
        double c1 = perlinNoise(x * 0.001, z * 0.001, worldSeed);
        double c2 = perlinNoise(x * 0.003, z * 0.003, worldSeed + 111);
        double c3 = perlinNoise(x * 0.007, z * 0.007, worldSeed + 222);
        return c1 * 0.6 + c2 * 0.3 + c3 * 0.1;
    }

    public static double plateBoundaryNoise(int x, int z, long worldSeed) {
        double a = perlinNoise(x * 0.0005, z * 0.0005, worldSeed + 333);
        double b = perlinNoise(x * 0.0005, z * 0.0005 + 1000, worldSeed + 444);
        return Math.abs(a - b);
    }

    private static long mix64(long x) {
        x = (x ^ (x >>> 30)) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        x = (x ^ (x >>> 31));
        return x;
    }

    private static double hashUnit(int x, int z, long seed) {
        long h = mix64(x * 0x9E3779B97F4A7C15L + z * 0xC6A4A7935BD1E995L + seed);
        return (double)(h & 0xFFFFFFFFL) / (double)0x7FFFFFFFL - 1.0;
    }
}