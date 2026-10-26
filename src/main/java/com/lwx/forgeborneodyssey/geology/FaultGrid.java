package com.lwx.forgeborneodyssey.geology;

import java.util.ArrayList;
import java.util.List;

public final class FaultGrid {

    private static final int GRID_SIZE = 256;

    private FaultGrid() {}

    public static List<Fault> getFaultsAt(int x, int z, long worldSeed) {
        int gx = Math.floorDiv(x, GRID_SIZE);
        int gz = Math.floorDiv(z, GRID_SIZE);

        long gridSeed = GeoNoise.seedHashLong(gx, gz, worldSeed + 0xBEEF);

        double threshold = GeoNoise.perlinNoise(gx * 0.5, gz * 0.5, worldSeed + 0xCAFE);
        if (Math.abs(threshold) < 0.4) return List.of();

        int count = 1 + (int)(Math.abs(GeoNoise.seedHash(gx, gz, worldSeed + 0xDEAD, 1)) * 2.99);
        List<Fault> faults = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            faults.add(generateFaultForGrid(gx, gz, i, worldSeed));
        }
        return faults;
    }

    private static Fault generateFaultForGrid(int gx, int gz, int index, long worldSeed) {
        long seed = GeoNoise.seedHashLong(gx * 31 + gz * 37 + index, 0, worldSeed + 0xFACE);

        float strike = (float)((seed & 0xFFFF) / 65535.0 * Math.PI * 2);
        float dip = 30 + ((seed >> 16) & 0xFF) / 255.0f * 55;
        float displacement = 5 + ((seed >> 24) & 0x3F);
        float zoneWidth = 1 + ((seed >> 30) & 0x03);

        int typeCode = (int)((seed >> 20) & 0x03);
        FaultType type = switch (typeCode) {
            case 1 -> FaultType.REVERSE;
            case 2 -> FaultType.STRIKE_SLIP;
            default -> FaultType.NORMAL;
        };

        float centerX = gx * GRID_SIZE + ((seed >> 36) & 0xFF);
        float centerZ = gz * GRID_SIZE + ((seed >> 44) & 0xFF);

        return new Fault(type, strike, dip, displacement, zoneWidth, centerX, centerZ);
    }
}