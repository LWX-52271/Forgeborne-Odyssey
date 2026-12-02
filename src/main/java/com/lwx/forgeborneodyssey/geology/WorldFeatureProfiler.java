package com.lwx.forgeborneodyssey.geology;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 临时性能探针：统计各地表 feature 的调用次数与耗时，每 64 个区块打一行日志。
 */
public final class WorldFeatureProfiler {

    private static final Map<String, long[]> STATS = new ConcurrentHashMap<>();
    private static final AtomicLong CHUNKS = new AtomicLong();

    private WorldFeatureProfiler() {
    }

    public static long start() {
        return System.nanoTime();
    }

    public static void record(String name, long startNanos) {
        long[] stats = STATS.computeIfAbsent(name, k -> new long[2]);
        synchronized (stats) {
            stats[0]++;
            stats[1] += System.nanoTime() - startNanos;
        }
    }

    public static void onChunk() {
        long chunks = CHUNKS.incrementAndGet();
        if (chunks % 64L != 0L) {
            return;
        }
        StringBuilder sb = new StringBuilder("[geo] features over ").append(chunks).append(" chunks:");
        STATS.forEach((name, stats) -> {
            synchronized (stats) {
                sb.append(' ').append(name).append('=').append(stats[1] / 1_000_000L)
                    .append("ms/").append(stats[0]).append("calls");
            }
        });
        ForgeborneOdyssey.LOGGER.info(sb.toString());
    }
}
