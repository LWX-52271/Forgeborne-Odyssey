package com.lwx.forgeborneodyssey.world;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /forgeodyssey geo probe [半径] [步长]}：不生成区块，直接采样 noise router，
 * 把当前“真实地形”的高度分布打出来。用来判断省份梯级到底有没有落到 300/430。
 */
public final class TerrainProbe {

    private TerrainProbe() {
    }

    public static int run(CommandContext<CommandSourceStack> context, int radius, int step) {
        ServerLevel level = context.getSource().getLevel();
        BlockPos center = BlockPos.containing(context.getSource().getPosition());
        if (!LandformLocator.isRealTerrain(level)) {
            context.getSource().sendFailure(Component.literal("当前维度不是真实地形（forgeborneodyssey:real_terrain）"));
            return 0;
        }
        RandomState randomState = level.getChunkSource().randomState();
        NoiseRouter router = randomState.router();
        DensityFunction depth = router.depth();

        List<Component> lines = new ArrayList<>();

        double d0 = depth.compute(new DensityFunction.SinglePointContext(center.getX(), 0, center.getZ()));
        lines.add(Component.literal(String.format(Locale.ROOT,
                "§e[probe] §f中心 %d,%d  depth(0)=%.3f  →基准海拔 %.0f   continents=%.3f erosion=%.3f temperature=%.3f",
                center.getX(), center.getZ(), d0, 128.0 * d0,
                router.continents().compute(new DensityFunction.SinglePointContext(center.getX(), 0, center.getZ())),
                router.erosion().compute(new DensityFunction.SinglePointContext(center.getX(), 0, center.getZ())),
                router.temperature().compute(new DensityFunction.SinglePointContext(center.getX(), 0, center.getZ())))));

        int side = 2 * (radius / step) + 1;
        int n = side * side;
        int[] heights = new int[n];
        int[] erosionBuckets = new int[4];
        int idx = 0;
        Map<String, Integer> surfBiomes = new HashMap<>();
        Map<String, Integer> underBiomes = new HashMap<>();
        MultiNoiseBiomeSource biomeSource = level.getChunkSource().getGenerator().getBiomeSource() instanceof MultiNoiseBiomeSource m ? m : null;
        Climate.Sampler sampler = randomState.sampler();
        long start = System.nanoTime();
        for (int dz = -radius; dz <= radius; dz += step) {
            for (int dx = -radius; dx <= radius; dx += step) {
                if (idx >= n) {
                    break;
                }
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                double d = depth.compute(new DensityFunction.SinglePointContext(x, 0, z));
                heights[idx++] = (int) Math.round(128.0 * d);
                if (biomeSource != null) {
                    int h = (int) Math.round(128.0 * d);
                    surfBiomes.merge(biomeName(biomeSource, sampler, x, Math.max(-64, h - 1), z), 1, Integer::sum);
                    underBiomes.merge(biomeName(biomeSource, sampler, x, Math.max(-64, h - 40), z), 1, Integer::sum);
                }
                double e = router.erosion().compute(new DensityFunction.SinglePointContext(x, 0, z));
                if (e < -0.4) {
                    erosionBuckets[0]++;
                } else if (e < 0.1) {
                    erosionBuckets[1]++;
                } else if (e < 0.45) {
                    erosionBuckets[2]++;
                } else {
                    erosionBuckets[3]++;
                }
            }
        }
        int used = idx;
        int[] sorted = Arrays.copyOf(heights, used);
        Arrays.sort(sorted);
        long ms = (System.nanoTime() - start) / 1_000_000L;

        lines.add(Component.literal(String.format(Locale.ROOT,
                "§e[probe] §f网格 ±%d 步长 %d：%d 个采样（%d ms）  min=%d p05=%d p50=%d p95=%d max=%d",
                radius, step, used, ms,
                sorted[0], sorted[(int) (used * 0.05)], sorted[used / 2],
                sorted[(int) (used * 0.95)], sorted[used - 1])));

        int[][] bands = {{-64, 90}, {90, 150}, {150, 280}, {280, 380}, {380, 520}, {520, 800}};
        StringBuilder band = new StringBuilder("§e[probe] §f高度分带：");
        for (int[] b : bands) {
            int c = 0;
            for (int i = 0; i < used; i++) {
                if (sorted[i] >= b[0] && sorted[i] < b[1]) {
                    c++;
                }
            }
            band.append(String.format(Locale.ROOT, " %d~%d=%.0f%%", b[0], b[1], 100.0 * c / used));
        }
        lines.add(Component.literal(band.toString()));

        int belowSea = 0;
        for (int i = 0; i < used; i++) {
            if (sorted[i] < 63) {
                belowSea++;
            }
        }
        lines.add(Component.literal(String.format(Locale.ROOT,
                "§e[probe] §f低于海平面(63)：%.0f%%（%d 个）", 100.0 * belowSea / used, belowSea)));

        int binSize = 50;
        int bins = 14;
        int[] hist = new int[bins];
        for (int i = 0; i < used; i++) {
            int bin = Mth.clamp((sorted[i] + 64) / binSize, 0, bins - 1);
            hist[bin]++;
        }
        StringBuilder bar = new StringBuilder("§e[probe] §f直方图：");
        for (int b = 0; b < bins; b++) {
            bar.append(String.format(Locale.ROOT, " %d:%d", b * binSize - 64, hist[b]));
        }
        lines.add(Component.literal(bar.toString()));
        if (biomeSource != null) {
            lines.add(Component.literal("§e[probe] §f地表群系：" + top(surfBiomes, used)));
            lines.add(Component.literal("§e[probe] §f地表下40格群系：" + top(underBiomes, used)));
        }
        lines.add(Component.literal(String.format(Locale.ROOT,
                "§e[probe] §ferosion 分布：<-0.4=%.0f%%  -0.4~0.1=%.0f%%  0.1~0.45=%.0f%%  >0.45=%.0f%%",
                100.0 * erosionBuckets[0] / used, 100.0 * erosionBuckets[1] / used,
                100.0 * erosionBuckets[2] / used, 100.0 * erosionBuckets[3] / used)));

        int cols = 48;
        int rows = 14;
        lines.add(Component.literal("§e[probe] §f地形略图（~<63  .<90  ,<160  *<280  ^<420  #≥420）："));
        for (int r = 0; r < rows; r++) {
            int z = center.getZ() - radius + r * 2 * radius / rows;
            StringBuilder row = new StringBuilder("§7");
            for (int c = 0; c < cols; c++) {
                int x = center.getX() - radius + c * 2 * radius / cols;
                double d = depth.compute(new DensityFunction.SinglePointContext(x, 0, z));
                int h = (int) Math.round(128.0 * d);
                row.append(h < 63 ? '~' : h < 90 ? '.' : h < 160 ? ',' : h < 280 ? '*' : h < 420 ? '^' : '#');
            }
            lines.add(Component.literal(row.toString()));
        }
        if (level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator) {
            int[][] probes = {{0, 0}, {512, 0}, {0, 512}, {-512, 0}};
            StringBuilder cmp = new StringBuilder("§e[probe] §fheightmap 对照：");
            for (int[] p : probes) {
                int x = center.getX() + p[0];
                int z = center.getZ() + p[1];
                double d = depth.compute(new DensityFunction.SinglePointContext(x, 0, z));
                int base = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                cmp.append(String.format(Locale.ROOT, " (%d,%d) %.0f/%d", x, z, 128.0 * d, base));
            }
            lines.add(Component.literal(cmp.toString()));
        }

        for (Component line : lines) {
            context.getSource().sendSuccess(() -> line, false);
        }
        return 1;
    }

    private static String biomeName(MultiNoiseBiomeSource source, Climate.Sampler sampler, int x, int y, int z) {
        Holder<Biome> biome = source.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler);
        return biome.unwrapKey().map(k -> k.location().getPath()).orElse("?");
    }

    private static String top(Map<String, Integer> counts, int total) {
        StringBuilder sb = new StringBuilder();
        counts.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(5)
                .forEach(e -> sb.append(String.format(Locale.ROOT, " %s %.0f%%", e.getKey(), 100.0 * e.getValue() / total)));
        return sb.toString();
    }
}
