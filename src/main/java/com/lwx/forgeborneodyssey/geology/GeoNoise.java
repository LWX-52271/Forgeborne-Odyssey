package com.lwx.forgeborneodyssey.geology;

public final class GeoNoise {

    /**
     * 克拉通低频项权重。2026-11-02 起默认 0（大陆地形方案已弃用，地质恢复三档混合），
     * 想再叠一层 0.00035 超低频大陆块可用 {@code -Dforgeborneodyssey.cratonContinentality=0.45}。
     */
    private static final double CRATON_MIX = cratonMix();

    private static double cratonMix() {
        String raw = System.getProperty("forgeborneodyssey.cratonContinentality", "0.0");
        try {
            double v = Double.parseDouble(raw.trim());
            return Math.max(0.0, Math.min(1.0, v));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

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
        return continentalityNoise((double) x, (double) z, worldSeed);
    }

    /** 连续坐标版本：供“被边界抖动扭曲后的坐标”使用。 */
    public static double continentalityNoise(double x, double z, long worldSeed) {
        double c1 = perlinNoise(x * 0.001, z * 0.001, worldSeed);
        double c2 = perlinNoise(x * 0.003, z * 0.003, worldSeed + 111);
        double c3 = perlinNoise(x * 0.007, z * 0.007, worldSeed + 222);
        double base = c1 * 0.6 + c2 * 0.3 + c3 * 0.1;
        if (CRATON_MIX <= 0.0) {
            return base;
        }
        // 克拉通尺度（TECH_SPEC_TERRAIN Q2，P0 校准 0.45/1.7）：叠加一层 0.00035 超低频，
        // 让大陆成块而不是一堆碎岛。它同时影响构造域与地形，两边必须用同一个 c。
        double craton = perlinNoise(x * 0.00035, z * 0.00035, worldSeed + 555) * 1.7;
        return (1.0 - CRATON_MIX) * base + CRATON_MIX * craton;
    }

    public static double plateBoundaryNoise(int x, int z, long worldSeed) {
        return plateBoundaryNoise((double) x, (double) z, worldSeed);
    }

    /** 连续坐标版本：供“被边界抖动扭曲后的坐标”使用。 */
    public static double plateBoundaryNoise(double x, double z, long worldSeed) {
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