package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.geology.WorldFeatureProfiler;

import com.lwx.forgeborneodyssey.geology.GeoStrataReplacer;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import com.lwx.forgeborneodyssey.geology.RockClass;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/**
 * 地表基岩露头（outcrop）。
 * <p>
 * 不再生成单个孤立的岩石方块，而是成片生成一块直径约 5–9 格、起伏 1–2 格的岩体：
 * 表层土壤被替换为基岩，中心区域再向上凸起一到两格，边缘轮廓随机不规则。
 * 生成频率由 placed_feature 的 count 控制（每区块 1 次，且约一半概率被跳过）。
 */
public class SurfaceCobblestoneFeature extends Feature<NoneFeatureConfiguration> {

    public static final Codec<SurfaceCobblestoneFeature> CODEC = NoneFeatureConfiguration.CODEC
        .xmap(config -> new SurfaceCobblestoneFeature((Codec<NoneFeatureConfiguration>) config),
                feature -> NoneFeatureConfiguration.INSTANCE);

    private static final int MIN_Y = 60;
    private static final int MAX_Y = 200;

    public SurfaceCobblestoneFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        long __t0 = WorldFeatureProfiler.start();
        try {
            return place0(context);
        } finally {
            WorldFeatureProfiler.record("surface", __t0);
        }
    }

    private boolean place0(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (com.lwx.forgeborneodyssey.geology.GeoDebugSwitches.DISABLE_SURFACE_FEATURES) return false;
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        // 只在合适的生物群系生成，排除沙漠和海洋
        if (!level.getBiome(origin).is(BiomeTags.IS_OVERWORLD) ||
            level.getBiome(origin).is(BiomeTags.IS_OCEAN) ||
            level.getBiome(origin).is(BiomeTags.HAS_DESERT_PYRAMID)) {
            return false;
        }

        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ());
        if (surfaceY < MIN_Y || surfaceY > MAX_Y) {
            return false;
        }

        // Phase 5（P5-3）：只有风化剖面薄的地方才露出基岩；风化厚的地方由土壤覆盖。
        if (GeoStrataReplacer.weatheringAt(level, origin.getX(), origin.getZ()).totalDepth() > 4) {
            return false;
        }

        // 降低出现频率：约四分之一的放置尝试会真正生成
        if (random.nextFloat() > 0.25f) {
            return false;
        }

        long worldSeed = ((ServerLevel) level.getLevel()).getSeed();
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ());

        // 形状：不规则圆丘（大石头），中心高 3–4 格，向边缘收拢到地面
        int radius = 3 + random.nextInt(2);          // 3..4 格半径
        int maxHeight = 3 + random.nextInt(2);       // 中心凸起 3..4 格
        double phase1 = random.nextDouble() * Math.PI * 2;
        double phase2 = random.nextDouble() * Math.PI * 2;

        boolean placed = false;

        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                double angle = Math.atan2(dz, dx);

                // 不规则轮廓，避免正圆形的“石饼”
                double edge = radius * (0.85
                    + 0.12 * Math.sin(3 * angle + phase1)
                    + 0.06 * Math.sin(7 * angle + phase2));
                if (distance > edge) continue;

                // 圆丘高度剖面：中心最高，向边缘平滑收拢
                double t = distance / edge;
                int height = (int)Math.round(maxHeight * Math.sqrt(Math.max(0, 1 - t * t)));
                if (random.nextFloat() < 0.25f) height--; // 局部凹陷，避免规则的穹顶
                if (height < 0) height = 0;

                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (y < MIN_Y || y > MAX_Y) continue;

                BlockPos groundPos = new BlockPos(x, y - 1, z);
                BlockState ground = level.getBlockState(groundPos);

                if (!isNaturalGround(ground)) continue;
                if (level.getFluidState(groundPos).is(Fluids.WATER)) continue;
                if (level.getFluidState(groundPos.above()).is(Fluids.WATER)) continue;

                BlockState rock = rockStateAt(x, z, floorY, worldSeed);

                // 把表层土壤替换为基岩，形成露头
                level.setBlock(groundPos, rock, 2);

                for (int h = 1; h <= height; h++) {
                    BlockPos above = groundPos.above(h);
                    BlockState current = level.getBlockState(above);
                    if (!current.isAir() && !current.canBeReplaced()) break;
                    if (level.getFluidState(above).is(Fluids.WATER)) break;
                    level.setBlock(above, rock, 2);
                }
                placed = true;
            }
        }

        return placed;
    }

    private BlockState rockStateAt(int x, int z, int floorY, long seed) {
        RockClass rock = GeoStrataReplacer.getSurfaceRockClass(x, z, floorY, seed);
        return ModGeoBlocks.getBlock(rock).defaultBlockState();
    }

    private boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT)
            || state.is(BlockTags.SAND)
            || state.is(BlockTags.BASE_STONE_OVERWORLD)
            || state.is(Blocks.GRAVEL)
            || state.is(Blocks.CLAY)
            || state.is(Blocks.MOSS_BLOCK);
    }
}
