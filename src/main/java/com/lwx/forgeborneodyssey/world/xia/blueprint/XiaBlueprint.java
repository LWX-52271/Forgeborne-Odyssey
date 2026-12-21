package com.lwx.forgeborneodyssey.world.xia.blueprint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dense, palette-compressed pure-Java block blueprint used by both the Minecraft structure piece
 * and the offline preview dump. Coordinates are city-local (x east, z south) and y relative to G
 * (the surface block column index; y=0 is the surface block, y=1 the first block above it).
 */
public final class XiaBlueprint {
    public static final int UNSET = 0;
    public static final int AIR = 1;
    public static final String AIR_KEY = "minecraft:air";

    private final int minX, minY, minZ, sizeX, sizeY, sizeZ;
    private final short[] cells;
    private final List<String> palette = new ArrayList<>();
    private final Map<String, Integer> paletteIndex = new HashMap<>();

    public XiaBlueprint(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.cells = new short[sizeX * sizeY * sizeZ];
        this.palette.add("<unset>");
        this.palette.add(AIR_KEY);
        this.paletteIndex.put(AIR_KEY, AIR);
    }

    public int minX() { return minX; }
    public int minY() { return minY; }
    public int minZ() { return minZ; }
    public int maxX() { return minX + sizeX - 1; }
    public int maxY() { return minY + sizeY - 1; }
    public int maxZ() { return minZ + sizeZ - 1; }
    public int sizeX() { return sizeX; }
    public int sizeY() { return sizeY; }
    public int sizeZ() { return sizeZ; }
    public short[] raw() { return cells; }
    public List<String> palette() { return palette; }

    public boolean hasXZ(int x, int z) {
        return x >= minX && x < minX + sizeX && z >= minZ && z < minZ + sizeZ;
    }

    public boolean has(int x, int y, int z) {
        return hasXZ(x, z) && y >= minY && y < minY + sizeY;
    }

    public boolean intersects(int x0, int x1, int z0, int z1) {
        return x1 >= minX && x0 <= maxX() && z1 >= minZ && z0 <= maxZ();
    }

    private int index(int x, int y, int z) {
        return ((x - minX) * sizeZ + (z - minZ)) * sizeY + (y - minY);
    }

    public int idFor(String key) {
        Integer id = paletteIndex.get(key);
        if (id != null) {
            return id;
        }
        int next = palette.size();
        if (next > 32000) {
            throw new IllegalStateException("XiaBlueprint palette overflow");
        }
        palette.add(key);
        paletteIndex.put(key, next);
        return next;
    }

    public void put(int x, int y, int z, String key) {
        if (key == null || !has(x, y, z)) {
            return;
        }
        int id = idFor(key);
        cells[index(x, y, z)] = (short) id;
    }

    public void air(int x, int y, int z) {
        put(x, y, z, AIR_KEY);
    }

    /** Clears a volume to air (bounded to the blueprint). */
    public void airBox(int x0, int y0, int z0, int x1, int y1, int z1) {
        if (x0 > x1) { int t = x0; x0 = x1; x1 = t; }
        if (y0 > y1) { int t = y0; y0 = y1; y1 = t; }
        if (z0 > z1) { int t = z0; z0 = z1; z1 = t; }
        x0 = Math.max(x0, minX); x1 = Math.min(x1, maxX());
        y0 = Math.max(y0, minY); y1 = Math.min(y1, maxY());
        z0 = Math.max(z0, minZ); z1 = Math.min(z1, maxZ());
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int base = index(x, y0, z);
                for (int y = y0; y <= y1; y++) {
                    cells[base + (y - y0)] = (short) AIR;
                }
            }
        }
    }

    public int getId(int x, int y, int z) {
        if (!has(x, y, z)) {
            return 0;
        }
        return cells[index(x, y, z)] & 0xFFFF;
    }

    public String getKey(int x, int y, int z) {
        int id = getId(x, y, z);
        return id == 0 ? null : palette.get(id);
    }

    public Map<String, Long> counts() {
        long[] c = new long[palette.size()];
        for (short s : cells) {
            c[s & 0xFFFF]++;
        }
        Map<String, Long> out = new LinkedHashMap<>();
        for (int i = 2; i < palette.size(); i++) {
            if (c[i] > 0) {
                out.put(palette.get(i), c[i]);
            }
        }
        return out;
    }
}
