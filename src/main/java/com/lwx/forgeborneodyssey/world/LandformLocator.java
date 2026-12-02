package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.jetbrains.annotations.Nullable;

/**
 * 五大地形的“纯噪声”定位器：只采样密度函数，不生成任何区块。
 *
 * <p>地形省份由 tools/dev/gen_real_terrain_worldgen.py 写进
 * {@code forgeborneodyssey:uplift/offset}（→ depth → sloped_cheese）。密度函数的零交叉
 * 高度就是地表基准高度：{@code y = 128 + 128 * offset}，而 depth 在 y=0 处的值正好是
 * {@code 1 + offset}，所以 {@code 每列基准高度 = 128 * depth(x, 0, z)}。
 *
 * <p>海拔常量必须和生成脚本里的 PLAIN_Y / HILLS_Y / BASIN_Y / MOUNT_Y / MESO_Y / PLATEAU_Y 保持一致。
 */
public final class LandformLocator {

    public static final String SETTINGS_ID = "forgeborneodyssey:real_terrain";

    /** 地形：id 用于命令补全，海拔是省份梯级的基准值，容差用来只接受“省份核心区”。 */
    public enum Landform {
        PLAIN("plain", "平原", 70, 5),
        HILLS("hills", "丘陵", 155, 16),
        BASIN("basin", "盆地", 50, 6),
        /** 低山：相对高度 270（150-350），山麓有折点。 */
        MOUNTAIN("mountain", "低山", 340, 25),
        /** 中山：相对高度 530（350-1000），峰群 500-690，雪线以上。 */
        MIDMOUNT("midmount", "中山", 600, 45),
        PLATEAU("plateau", "高原", 480, 12),
        /**
         * 岱崮：高原面（480）上长出来的平顶方山，崮顶在 499/518/538/557 三级台阶上。
         * 容差盖住整段台阶，所以几个高度都能被 /locate landform daigu 找到。
         */
        DAIGU("daigu", "岱崮", 528, 33);

        public final String id;
        public final String zh;
        public final double baseY;
        public final double tolerance;

        Landform(String id, String zh, double baseY, double tolerance) {
            this.id = id;
            this.zh = zh;
            this.baseY = baseY;
            this.tolerance = tolerance;
        }

        public boolean matches(double surfaceY) {
            return Math.abs(surfaceY - baseY) <= tolerance;
        }

        @Nullable
        public static Landform byId(String id) {
            for (Landform value : values()) {
                if (value.id.equalsIgnoreCase(id)) {
                    return value;
                }
            }
            return null;
        }
    }

    /** 命中的位置（含真实地表高度）。 */
    public record Hit(BlockPos pos, int surfaceY) {
    }

    private LandformLocator() {
    }

    /** 当前世界是不是“真实地形”生成器（只有这种世界才有省份海拔）。 */
    public static boolean isRealTerrain(ServerLevel level) {
        ResourceKey<NoiseGeneratorSettings> key = settingsKey(level);
        return key != null && key.location().toString().equals(SETTINGS_ID);
    }

    /** 当前世界是不是本模组提供的任意地形预设（真实地形 / 岱崮样片 / 以后的 DEM 世界）。 */
    public static boolean isOurTerrain(ServerLevel level) {
        ResourceKey<NoiseGeneratorSettings> key = settingsKey(level);
        return key != null && key.location().getNamespace().equals(ForgeborneOdyssey.MOD_ID);
    }

    @Nullable
    private static ResourceKey<NoiseGeneratorSettings> settingsKey(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)) {
            return null;
        }
        return generator.generatorSettings().unwrapKey().orElse(null);
    }

    /**
     * 从 {@code from} 向外按环搜索最近的一处指定地形。
     *
     * @return 命中的地表点；范围内没有则返回 null
     */
    @Nullable
    public static Hit findNear(ServerLevel level, BlockPos from, Landform type, int maxRadius) {
        ServerChunkCache cache = level.getChunkSource();
        if (!(cache.getGenerator() instanceof NoiseBasedChunkGenerator generator) || !isRealTerrain(level)) {
            return null;
        }
        RandomState randomState = cache.randomState();
        DensityFunction depth = randomState.router().depth();

        int cx = from.getX();
        int cz = from.getZ();
        int step = 96;
        int ringSpacing = 48;

        for (int radius = step; radius <= maxRadius; radius += step) {
            int samples = Math.max(8, (int) Math.round(2.0 * Math.PI * radius / ringSpacing));
            for (int i = 0; i < samples; i++) {
                double angle = 2.0 * Math.PI * i / samples;
                int x = cx + (int) Math.round(Math.cos(angle) * radius);
                int z = cz + (int) Math.round(Math.sin(angle) * radius);
                if (type.matches(baseSurfaceY(depth, x, z))) {
                    BlockPos refined = refine(depth, x, z, type);
                    int surfaceY = generator.getBaseHeight(refined.getX(), refined.getZ(),
                            Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                    if (surfaceY > level.getSeaLevel() + 1) {
                        return new Hit(refined.atY(surfaceY), surfaceY);
                    }
                }
            }
        }
        return null;
    }

    /** 省份基准高度（不含 base_3d_noise 等细节起伏）。 */
    private static double baseSurfaceY(DensityFunction depth, int x, int z) {
        double value = depth.compute(new DensityFunction.SinglePointContext(x, 0, z));
        return 128.0 * value;
    }

    /** 在命中点附近找“最典型”的一列：越接近该地形基准海拔越好。 */
    private static BlockPos refine(DensityFunction depth, int x, int z, Landform type) {
        int bestX = x;
        int bestZ = z;
        double bestDelta = Math.abs(baseSurfaceY(depth, x, z) - type.baseY);
        for (int step : new int[]{16, 4}) {
            for (int dx = -step; dx <= step; dx += step) {
                for (int dz = -step; dz <= step; dz += step) {
                    double delta = Math.abs(baseSurfaceY(depth, bestX + dx, bestZ + dz) - type.baseY);
                    if (delta < bestDelta) {
                        bestDelta = delta;
                        bestX += dx;
                        bestZ += dz;
                    }
                }
            }
        }
        return new BlockPos(bestX, 0, bestZ);
    }
}
