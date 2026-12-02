package com.lwx.forgeborneodyssey.geology;

import java.util.ArrayList;
import java.util.List;

/**
 * Phase 3：侵入体空间分布。
 * <p>
 * 与断层相同，全部由 worldSeed + 坐标确定性生成，不需要任何持久化数据：
 * <ul>
 *   <li>岩基：384×384 格网中约 60% 的格子存在，半径 140–360 格，顶部埋深 40–140 格；</li>
 *   <li>岩脉：约 200 格间距的平行岩脉群，随区域走向缓慢摆动；</li>
 *   <li>岩床：沉积盆地内 60–180 格深的近水平板状体。</li>
 * </ul>
 * 每个 (x,z) 列只在 {@code buildColumn} 时计算一次，方块查询为常数时间。
 */
public final class Intrusions {

    private Intrusions() {}

    private static final int BATHOLITH_GRID = 384;
    private static final float DIKE_SPACING = 200f;
    private static final float DIKE_INFLUENCE = 12f;

    /**
     * 计算影响该列的侵入体；没有侵入体时返回 null。
     * 优先岩基 → 岩脉 → 岩床（同一列同时命中的概率极低）。
     */
    public static IntrusionProfile compute(int x, int z, int surfaceY,
                                           TectonicDomain domain, long worldSeed) {
        return switch (domain) {
            case OROGENIC_BELT, VOLCANIC_ARC -> {
                IntrusionProfile batholith = batholith(x, z, domain, worldSeed);
                if (batholith != null) yield batholith;
                yield dike(x, z, domain, worldSeed);
            }
            case CONTINENTAL_RIFT -> {
                IntrusionProfile dike = dike(x, z, domain, worldSeed);
                if (dike != null) yield dike;
                yield sill(x, z, surfaceY, worldSeed);
            }
            case PLATFORM, PASSIVE_MARGIN -> sill(x, z, surfaceY, worldSeed);
            case SHIELD, OCEANIC_BASIN -> null;
        };
    }

    // ------------------------------------------------------------------
    // 岩基（花岗岩基）
    // ------------------------------------------------------------------

    private static IntrusionProfile batholith(int x, int z, TectonicDomain domain, long seed) {
        int gx = Math.floorDiv(x, BATHOLITH_GRID);
        int gz = Math.floorDiv(z, BATHOLITH_GRID);

        float bestHd = Float.MAX_VALUE;
        long bestHash = 0L;
        float bestCx = 0f, bestCz = 0f, bestRx = 0f, bestRz = 0f;

        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                int cellX = gx + ox;
                int cellZ = gz + oz;

                double mask = GeoNoise.perlinNoise(cellX * 0.9, cellZ * 0.9, seed + 0x1F0L);
                if (mask < -0.05) continue; // 约 55% 的格子有岩基

                long h = GeoNoise.seedHashLong(cellX, cellZ, seed + 0xBA7L);
                float rx = 120f + ((h >>> 8) & 0xFF) / 255f * 200f;
                float rz = 120f + ((h >>> 16) & 0xFF) / 255f * 200f;
                float cx = cellX * BATHOLITH_GRID + 40f + ((h >>> 24) & 0xFF) / 255f * (BATHOLITH_GRID - 80);
                float cz = cellZ * BATHOLITH_GRID + 40f + ((h >>> 32) & 0xFF) / 255f * (BATHOLITH_GRID - 80);

                float dx = (x - cx) / rx;
                float dz = (z - cz) / rz;
                float hd = (float)Math.sqrt(dx * dx + dz * dz);

                if (hd < bestHd) {
                    bestHd = hd;
                    bestHash = h;
                    bestCx = cx;
                    bestCz = cz;
                    bestRx = rx;
                    bestRz = rz;
                }
            }
        }

        // 影响范围：岩体本身 + 接触变质晕（约 11 格）
        if (bestHd > 1.05f) {
            float horizontal = (bestHd - 1f) * Math.min(bestRx, bestRz);
            if (horizontal > IntrusionProfile.SPOTTED_RADIUS) return null;
        }

        float roofDepth = 40f + ((bestHash >>> 40) & 0x3F) / 63f * 100f;
        // 顶板起伏：沿走向 50 格尺度起伏 ±16 格，避免笔直的水平接触面
        roofDepth += (float)(GeoNoise.perlinNoise(x * 0.02, z * 0.02, seed + 0xBA8L) * 16);
        roofDepth = Math.max(25f, roofDepth);
        if (domain == TectonicDomain.VOLCANIC_ARC) {
            roofDepth *= 0.65f; // 弧区侵入体更浅
        }

        return IntrusionProfile.batholith(RockClass.GRANITE, RockClass.GRANODIORITE,
            bestCx, bestCz, bestRx, bestRz, roofDepth);
    }

    // ------------------------------------------------------------------
    // 岩脉（基性/酸性脉岩）
    // ------------------------------------------------------------------

    private static IntrusionProfile dike(int x, int z, TectonicDomain domain, long seed) {
        double mask = GeoNoise.perlinNoise(x * 0.003, z * 0.003, seed + 0xD1CEL);
        if (mask < 0.05) return null;

        // 区域走向缓慢变化，形成大致平行的岩脉群
        double strike = GeoNoise.perlinNoise(x * 0.0015, z * 0.0015, seed + 0xD1CFL) * Math.PI;
        float sin = (float)Math.sin(strike);
        float cos = (float)Math.cos(strike);

        float offset = (float)(GeoNoise.perlinNoise(x * 0.002, z * 0.002, seed + 0xD1D0L) * DIKE_SPACING * 0.5);
        float t = -x * sin + z * cos + offset;
        float distance = t - Math.round(t / DIKE_SPACING) * DIKE_SPACING;

        long h = GeoNoise.seedHashLong(x, z, seed + 0xD1D1L);
        float halfWidth = 1.2f + (h & 0x03) * 0.8f;

        float gap = Math.abs(distance) - halfWidth;
        if (gap > DIKE_INFLUENCE) return null;

        RockClass rock = domain == TectonicDomain.CONTINENTAL_RIFT
            ? RockClass.BASALT
            : RockClass.GRANITE;

        return IntrusionProfile.dike(rock, distance, halfWidth);
    }

    // ------------------------------------------------------------------
    // 岩床（基性岩床）
    // ------------------------------------------------------------------

    private static IntrusionProfile sill(int x, int z, int surfaceY, long seed) {
        double mask = GeoNoise.perlinNoise(x * 0.0025, z * 0.0025, seed + 0x5117L);
        if (mask < 0.15) return null;

        double variation = GeoNoise.perlinNoise(x * 0.004, z * 0.004, seed + 0x5118L);
        float depth = 60f + (float)((variation * 0.5 + 0.5) * 120f); // 60–180 格
        float sillY = surfaceY - depth;
        if (sillY < -48f) return null; // 低于基岩则无意义

        long h = GeoNoise.seedHashLong(x, z, seed + 0x5119L);
        float halfThickness = 2f + (h & 0x03) * 0.75f;

        return IntrusionProfile.sill(RockClass.GABBRO, sillY, halfThickness);
    }

    // ------------------------------------------------------------------
    // 导览支持（调试/拍摄用）：格子级枚举岩基，不经过逐列采样，
    // 因此能拿到那些「格子中心离岩体中心很远、逐列查询会返回 null」的岩基。
    // ------------------------------------------------------------------

    /** 一个 384×384 网格内的岩基：中心、水平半径、中心点处的顶板埋深。 */
    public record BatholithCell(float cx, float cz, float rx, float rz, float roofDepth, long hash) {}

    /**
     * 枚举 (2×radiusCells+1)² 个 384 网格内存在的岩基。
     *
     * @param radiusCells 网格半径，2 表示 5×5（约 ±960 格）
     */
    public static List<BatholithCell> batholithCells(int x, int z, long seed, int radiusCells) {
        int gx = Math.floorDiv(x, BATHOLITH_GRID);
        int gz = Math.floorDiv(z, BATHOLITH_GRID);
        List<BatholithCell> out = new ArrayList<>();

        for (int ox = -radiusCells; ox <= radiusCells; ox++) {
            for (int oz = -radiusCells; oz <= radiusCells; oz++) {
                int cellX = gx + ox;
                int cellZ = gz + oz;

                if (GeoNoise.perlinNoise(cellX * 0.9, cellZ * 0.9, seed + 0x1F0L) < -0.05) continue;

                long h = GeoNoise.seedHashLong(cellX, cellZ, seed + 0xBA7L);
                float rx = 120f + ((h >>> 8) & 0xFF) / 255f * 200f;
                float rz = 120f + ((h >>> 16) & 0xFF) / 255f * 200f;
                float cx = cellX * BATHOLITH_GRID + 40f + ((h >>> 24) & 0xFF) / 255f * (BATHOLITH_GRID - 80);
                float cz = cellZ * BATHOLITH_GRID + 40f + ((h >>> 32) & 0xFF) / 255f * (BATHOLITH_GRID - 80);

                float roofDepth = 40f + ((h >>> 40) & 0x3F) / 63f * 100f
                    + (float)(GeoNoise.perlinNoise(cx * 0.02, cz * 0.02, seed + 0xBA8L) * 16);
                roofDepth = Math.max(25f, roofDepth);

                out.add(new BatholithCell(cx, cz, rx, rz, roofDepth, h));
            }
        }
        return out;
    }
}
