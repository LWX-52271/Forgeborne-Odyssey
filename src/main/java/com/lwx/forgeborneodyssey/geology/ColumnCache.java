package com.lwx.forgeborneodyssey.geology;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 列级缓存：{@link CachedColumn} 是 {@code (x, z, worldSeed)} 的纯函数（只额外依赖地表/海床高度，
 * 而那两个高度在世界生成里同样是确定值），所以完全可以跨调用复用。
 *
 * <p>为什么是**逐列**而不是逐区域：区域缓存（64×64 一个构造域/地层柱）会让域边界退化成
 * 64 格网格上的台阶——构造域本来靠 {@code BOUNDARY_WARP} 把等值线推歪来避免笔直界线，
 * 按区域量化等于把那个努力又抹掉，玩家会看到横平竖直的接触面。逐列缓存值完全相同，
 * 唯一代价是内存。
 *
 * <p>调用点：{@code applyStrata} 每列建好后存进来，同一区块里的
 * {@code OreDeposits}、{@code getSurfaceRockClass}、{@code weatheringAt} 直接命中，
 * 不再为同一列重跑一遍 {@code selectColumn}/{@code computeStyle}/{@code Intrusions}。
 */
public final class ColumnCache {

    /** 上限：一次探索 512 个区块 ≈ 13 万列，这里只留最近用到的 4096 列（约 16 个区块）。 */
    private static final int MAX_ENTRIES = 4096;

    private static final Map<Long, CachedColumn> CACHE = new LinkedHashMap<>(512, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, CachedColumn> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    private ColumnCache() {}

    /** 世界生成是多线程的（feature 在 worker 线程上跑），缓存必须同步。 */
    private static long key(int x, int z, long worldSeed) {
        return (long)x * 0x9E3779B97F4A7C15L
             ^ (long)z * 0xC6A4A7935BD1E995L
             ^ worldSeed * 0xBF58476D1CE4E5B9L;
    }

    public static synchronized CachedColumn find(int x, int z, long worldSeed) {
        return CACHE.get(key(x, z, worldSeed));
    }

    public static synchronized void store(int x, int z, long worldSeed, CachedColumn column) {
        CACHE.put(key(x, z, worldSeed), column);
    }

    /**
     * 取列：命中缓存直接返回；未命中才现建（并写回缓存）。
     * 高度参数只在未命中时使用——同一列的高度由世界生成决定，不会两种值。
     */
    public static CachedColumn get(int x, int z, int surfaceY, int oceanFloorY, long worldSeed) {
        CachedColumn cached = find(x, z, worldSeed);
        if (cached != null) return cached;
        CachedColumn built = GeoStrataReplacer.buildColumn(x, z, surfaceY, oceanFloorY, worldSeed);
        store(x, z, worldSeed, built);
        return built;
    }

    /** 停服/换世界时清空：不同世界的地层不能串。 */
    public static synchronized void clear() {
        CACHE.clear();
    }

    public static synchronized int size() {
        return CACHE.size();
    }
}
