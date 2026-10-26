package com.lwx.forgeborneodyssey.geology;

import java.util.List;

public final class GeoTectonics {

    private static final int TECTONIC_REGION_SCALE = 1024;
    private static final int PROVINCE_SCALE = 256;

    private GeoTectonics() {}

    public static TectonicDomain computeDomain(int x, int z, long worldSeed) {
        double conti = GeoNoise.continentalityNoise(x, z, worldSeed);
        double boundary = GeoNoise.plateBoundaryNoise(x, z, worldSeed);

        if (boundary > 0.55) {
            return TectonicDomain.OROGENIC_BELT;
        }
        if (conti > 0.30) {
            if (conti > 0.65) {
                return isShield(x, z, worldSeed)
                    ? TectonicDomain.SHIELD
                    : TectonicDomain.PLATFORM;
            }
            return boundary > 0.30 && GeoNoise.continentalityNoise(x, z, worldSeed + 999) > 0.5
                ? TectonicDomain.CONTINENTAL_RIFT
                : TectonicDomain.PASSIVE_MARGIN;
        }
        if (conti > -0.10) {
            return TectonicDomain.VOLCANIC_ARC;
        }
        return TectonicDomain.OCEANIC_BASIN;
    }

    private static boolean isShield(int x, int z, long seed) {
        return GeoNoise.seedHash(x, z, seed + 777, TECTONIC_REGION_SCALE * 4) > 0.5;
    }

    public static List<StratigraphicUnit> selectColumn(
            int x, int z, long worldSeed, TectonicDomain domain) {

        var options = StratigraphicColumns.optionsFor(domain);
        if (options.isEmpty()) return List.of();

        int px = Math.floorDiv(x, PROVINCE_SCALE);
        int pz = Math.floorDiv(z, PROVINCE_SCALE);
        long hash = GeoNoise.seedHashLong(px, pz, worldSeed + 42);

        int index = (int)(Math.abs(hash) % options.size());
        return options.get(index);
    }

    public static StructuralStyle computeStyle(int x, int z, long worldSeed, TectonicDomain domain) {
        double varNoise = GeoNoise.perlinNoise(x * 0.01, z * 0.01, worldSeed + 5555);

        StructuralStyle base = switch (domain) {
            case SHIELD -> new StructuralStyle(
                5 + (float)(varNoise * 5),
                300, 80, 15,
                (float)(GeoNoise.seedHash(x / 300, z / 300, worldSeed + 6666, 1) * Math.PI),
                true,
                15 + (float)(Math.abs(varNoise) * 20),
                8 + (float)(Math.abs(varNoise) * 4)
            );
            case PLATFORM -> new StructuralStyle(
                1.5f + (float)(varNoise * 2f),
                400, 100, 20,
                (float)(GeoNoise.seedHash(x / 400, z / 400, worldSeed + 6666, 1) * Math.PI),
                false, 0, 0
            );
            case OROGENIC_BELT -> new StructuralStyle(
                20 + (float)(Math.abs(varNoise) * 20),
                200, 60, 12,
                computeOrogenicStrike(x, z, worldSeed),
                true,
                10 + (float)(Math.abs(varNoise) * 10),
                10 + (float)(Math.abs(varNoise) * 10)
            );
            case CONTINENTAL_RIFT -> new StructuralStyle(
                8 + (float)(Math.abs(varNoise) * 7),
                250, 70, 15,
                computeRiftStrike(x, z, worldSeed),
                false, 0, 0
            );
            case PASSIVE_MARGIN -> new StructuralStyle(
                3 + (float)(Math.abs(varNoise) * 5),
                350, 90, 18,
                computeMarginDip(x, z, worldSeed),
                false, 0, 0
            );
            case VOLCANIC_ARC -> new StructuralStyle(
                10 + (float)(Math.abs(varNoise) * 10),
                200, 55, 12,
                computeOrogenicStrike(x, z, worldSeed),
                true,
                8 + (float)(Math.abs(varNoise) * 8),
                6 + (float)(Math.abs(varNoise) * 6)
            );
            case OCEANIC_BASIN -> new StructuralStyle(
                0 + (float)(Math.abs(varNoise) * 2),
                500, 120, 25,
                0,
                false, 0, 0
            );
        };

        // Phase 8-0：给每个构造域配一个区域倾角与倾向（倾向垂直于褶皱轴，即岩层向盆地/山前倾斜）
        float dip = dipFor(domain, varNoise);
        return dip <= 0f ? base : base.withDip(dip, base.foldAxisStrike() + (float)(Math.PI / 2));
    }

    /** 各构造域的区域倾角（度）：褶皱带最陡，克拉通平台最平，洋壳近水平。 */
    private static float dipFor(TectonicDomain domain, double varNoise) {
        float v = (float) Math.abs(varNoise);
        return switch (domain) {
            case SHIELD -> 2f + v * 4f;            // 2–6°，缓倾
            case PLATFORM -> 0.8f + v * 2.2f;      // ~1–3°，近水平
            case OROGENIC_BELT -> 22f + v * 20f;   // 22–42°，造山带陡倾
            case CONTINENTAL_RIFT -> 10f + v * 12f;// 10–22°，裂谷肩部掀斜
            case PASSIVE_MARGIN -> 3f + v * 5f;    // 3–8°，向海掀斜
            case VOLCANIC_ARC -> 15f + v * 15f;    // 15–30°
            case OCEANIC_BASIN -> 0f;              // 洋壳层理近水平
        };
    }

    private static float computeOrogenicStrike(int x, int z, long worldSeed) {
        double noise = GeoNoise.perlinNoise(x * 0.002, z * 0.002, worldSeed + 7777);
        return (float)(noise * Math.PI);
    }

    private static float computeRiftStrike(int x, int z, long worldSeed) {
        double noise = GeoNoise.perlinNoise(x * 0.003, z * 0.003, worldSeed + 8888);
        return (float)(noise * Math.PI);
    }

    private static float computeMarginDip(int x, int z, long worldSeed) {
        double noise = GeoNoise.perlinNoise(x * 0.004, z * 0.004, worldSeed + 9999);
        return (float)(noise * Math.PI);
    }

    public static float domainBoundaryDecay(int x, int z, long worldSeed, TectonicDomain domain) {
        double boundary = GeoNoise.plateBoundaryNoise(x, z, worldSeed);
        return switch (domain) {
            case OROGENIC_BELT -> (float)Math.min(1.0, boundary / 0.55);
            case SHIELD -> (float)Math.min(1.0, (1.0 - boundary) / 0.70);
            case VOLCANIC_ARC -> (float)Math.min(1.0, boundary / 0.40);
            case OCEANIC_BASIN -> (float)Math.max(0.0, (0.10 - boundary) / 0.10);
            case PLATFORM, PASSIVE_MARGIN, CONTINENTAL_RIFT -> 1.0f;
        };
    }
}