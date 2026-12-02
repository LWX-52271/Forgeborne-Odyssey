package com.lwx.forgeborneodyssey.geology;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FaultGrid {

    /** 断层网格：256 格 = 16 区块。 */
    private static final int GRID_SIZE = 256;

    /** 断层沿走向的半长（格）。超过这个距离位移衰减到 0 —— 断层因此是**有限长**的。 */
    static final float FAULT_HALF_LENGTH = 160f;
    /** 走向两端的衰减带宽度（格）。 */
    static final float FAULT_LENGTH_FADE = 40f;
    /** 断层带之外法向的半宽（格）：离断层面超过这个距离就不再受位移影响。 */
    static final float FAULT_PERP_HALF_WIDTH = 72f;
    /** 法向衰减带宽度（格）。 */
    static final float FAULT_PERP_FADE = 48f;

    private FaultGrid() {}

    /**
     * 与 (x,z) 有关的断层：所在网格 + 一圈邻格。
     *
     * <p>原来只取**所在网格**的断层，跨过网格线的断层就凭空消失：悬挂盘位移最大 68 格，
     * 在 256 格直线上从 68 突然归零 —— 每 16 个区块一道笔直断崖。
     * 断层现在是有限长的（{@link #FAULT_HALF_LENGTH}）/ 有限宽的
     * （{@link #FAULT_PERP_HALF_WIDTH}），影响半径不超过
     * {@code sqrt(160² + 72²) ≈ 212} 格 &lt; 256，取 3×3 邻格即可完整覆盖。
     */
    public static List<Fault> getFaultsAt(int x, int z, long worldSeed) {
        int gx = Math.floorDiv(x, GRID_SIZE);
        int gz = Math.floorDiv(z, GRID_SIZE);

        // 先看 9 格有没有断层再决定分配：区块生成时这个方法每列每 section 调用一次
        // （16×16×24 ≈ 6144 次/区块），空数组分配是实打实的开销。
        @SuppressWarnings("unchecked")
        List<Fault>[] cells = new List[9];
        int total = 0;
        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                List<Fault> cell = cellFaults(gx + ox, gz + oz, worldSeed);
                cells[(ox + 1) * 3 + (oz + 1)] = cell;
                total += cell.size();
            }
        }
        if (total == 0) return List.of();

        List<Fault> out = new ArrayList<>(total);
        for (List<Fault> cell : cells) {
            out.addAll(cell);
        }
        return out;
    }

    // 每线程缓存最近访问的网格断层表：区块生成时同一个网格会被问上万次，
    // 而 3×3 邻格意味着 getFaultsAt 每次要生成 9 个网格的断层。
    // 使用 LinkedHashMap(access-order=true, LRU) 替代 clear-all 策略：
    // 超过上限只淘汰最旧条目，热点网格始终在缓存中命中。
    private static final ThreadLocal<Map<Long, List<Fault>>> CELLS =
        ThreadLocal.withInitial(() -> new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, List<Fault>> eldest) {
                return size() > CACHE_LIMIT;
            }
        });
    private static final int CACHE_LIMIT = 256;

    private static List<Fault> cellFaults(int gx, int gz, long worldSeed) {
        Map<Long, List<Fault>> cache = CELLS.get();
        long key = GeoNoise.seedHashLong(gx, gz, worldSeed + 0x1CEBL);
        List<Fault> hit = cache.get(key);
        if (hit != null) return hit;

        List<Fault> faults = buildCell(gx, gz, worldSeed);
        cache.put(key, faults);
        return faults;
    }

    private static List<Fault> buildCell(int gx, int gz, long worldSeed) {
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