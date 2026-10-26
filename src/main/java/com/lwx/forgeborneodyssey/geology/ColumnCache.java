package com.lwx.forgeborneodyssey.geology;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

public final class ColumnCache {

    private static final int REGION_SIZE = 64;
    private static final int MAX_REGIONS = 64;

    private static final Map<Long, RegionCache> cache = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, RegionCache> eldest) {
            return size() > MAX_REGIONS;
        }
    };

    private ColumnCache() {}

    public static CachedColumn get(int x, int z, long worldSeed,
                                   BiFunction<Integer, Integer, Integer> surfaceYProvider) {
        long regionKey = regionKey(x, z);
        RegionCache region = cache.get(regionKey);
        if (region == null) {
            region = buildRegion(x, z, worldSeed, surfaceYProvider);
            cache.put(regionKey, region);
        }
        return region.getColumn(x, z);
    }

    private static long regionKey(int x, int z) {
        int rx = Math.floorDiv(x, REGION_SIZE);
        int rz = Math.floorDiv(z, REGION_SIZE);
        return ((long)rx << 32) | (rz & 0xFFFFFFFFL);
    }

    private static RegionCache buildRegion(int x, int z, long worldSeed,
                                           BiFunction<Integer, Integer, Integer> surfaceYProvider) {
        int rx = Math.floorDiv(x, REGION_SIZE) * REGION_SIZE;
        int rz = Math.floorDiv(z, REGION_SIZE) * REGION_SIZE;

        int centerX = rx + REGION_SIZE / 2;
        int centerZ = rz + REGION_SIZE / 2;
        TectonicDomain domain = GeoTectonics.computeDomain(centerX, centerZ, worldSeed);
        List<StratigraphicUnit> column = GeoTectonics.selectColumn(centerX, centerZ, worldSeed, domain);
        StructuralStyle style = GeoTectonics.computeStyle(centerX, centerZ, worldSeed, domain);

        CachedColumn[] columns = new CachedColumn[REGION_SIZE * REGION_SIZE];
        for (int dx = 0; dx < REGION_SIZE; dx++) {
            for (int dz = 0; dz < REGION_SIZE; dz++) {
                int cx = rx + dx;
                int cz = rz + dz;
                int sy = surfaceYProvider.apply(cx, cz);
                long columnSeed = GeoNoise.seedHashLong(cx, cz, worldSeed + 314159);
                IntrusionProfile intrusion = Intrusions.compute(cx, cz, sy, domain, worldSeed);
                float metamorphicCore = (domain == TectonicDomain.OROGENIC_BELT
                    || domain == TectonicDomain.VOLCANIC_ARC)
                    ? GeoTectonics.domainBoundaryDecay(cx, cz, worldSeed, domain)
                    : 0f;
                columns[dx * REGION_SIZE + dz] = new CachedColumn(cx, cz, sy, column, domain, style,
                    worldSeed, columnSeed, intrusion, metamorphicCore);
            }
        }

        return new RegionCache(columns);
    }

    record RegionCache(CachedColumn[] columns) {
        CachedColumn getColumn(int x, int z) {
            int dx = Math.floorMod(x, REGION_SIZE);
            int dz = Math.floorMod(z, REGION_SIZE);
            return columns[dx * REGION_SIZE + dz];
        }
    }
}