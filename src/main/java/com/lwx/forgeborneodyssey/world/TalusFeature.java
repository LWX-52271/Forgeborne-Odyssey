package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.blocks.geology.GeoRockBlock;
import com.lwx.forgeborneodyssey.geology.WorldFeatureProfiler;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.geology.GeoStrataReplacer;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import com.lwx.forgeborneodyssey.geology.RockClass;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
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

/**
 * Phase 5（P5-3）：坡积/岩屑裙（talus / scree）。
 * <p>
 * 在陡坡上沿地表撒布一层棱角状岩屑：基岩碎块、砾石与碎裂基岩的混合物。
 * 坡度越大撒布范围越大，岩屑来自该处地表岩石的真实岩性，
 * 因此陡坡上堆积的永远是附近出露的那套地层，而不是固定方块。
 */
public class TalusFeature extends Feature<NoneFeatureConfiguration> {

    private static final int MIN_Y = 60;
    private static final int MAX_Y = 200;

    public TalusFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        long __t0 = WorldFeatureProfiler.start();
        try {
            return place0(context);
        } finally {
            WorldFeatureProfiler.record("talus", __t0);
        }
    }

    private boolean place0(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (com.lwx.forgeborneodyssey.geology.GeoDebugSwitches.DISABLE_SURFACE_FEATURES) return false;
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        if (!level.getBiome(origin).is(BiomeTags.IS_OVERWORLD) ||
            level.getBiome(origin).is(BiomeTags.IS_OCEAN)) {
            return false;
        }

        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ());
        if (surfaceY < MIN_Y || surfaceY > MAX_Y) {
            return false;
        }

        int slope = maxSlope(level, origin.getX(), origin.getZ(), surfaceY);
        // P1：不再只认 72° 以上的崖（旧阈值 slope>=3 时 Δh>=6/2 格），
        // 改成「坡够陡（45°+）或 4 格内有 3 格抬升」就堆积，山脚才会出现连续岩屑裙。
        int rise = maxRise(level, origin.getX(), origin.getZ(), surfaceY);
        if (slope < 2 && rise < 3) {
            return false;
        }

        long seed = level.getSeed();
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ());
        RockClass surfaceRock = GeoStrataReplacer.getSurfaceRockClass(
            origin.getX(), origin.getZ(), floorY, seed);
        BlockState rock = ModGeoBlocks.getBlock(surfaceRock).defaultBlockState();
        BlockState shattered = ModBlocks.SHATTERED_BEDROCK.get().defaultBlockState();
        BlockState gravel = Blocks.GRAVEL.defaultBlockState();

        int radius = 2 + random.nextInt(3); // 2–4 格
        int attempts = 6 + Math.min(10, slope * 2 + rise); // 上限 16：位置重复时 setBlock 只是白跑
        boolean placed = false;

        for (int i = 0; i < attempts; i++) {
            int dx = random.nextInt(radius * 2 + 1) - radius;
            int dz = random.nextInt(radius * 2 + 1) - radius;
            if (dx * dx + dz * dz > radius * radius) continue;

            BlockPos surfacePos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                new BlockPos(origin.getX() + dx, 0, origin.getZ() + dz));
            if (surfacePos.getY() < MIN_Y || surfacePos.getY() > MAX_Y) continue;

            BlockPos groundPos = surfacePos.below();
            if (!isNaturalGround(level.getBlockState(groundPos))) continue;

            BlockState current = level.getBlockState(surfacePos);
            if (!current.isAir() && !current.canBeReplaced()) continue;

            float roll = random.nextFloat();
            BlockState debris = roll < 0.5f ? rock : roll < 0.8f ? gravel : shattered;
            level.setBlock(surfacePos, debris, 2);
            placed = true;
        }

        return placed;
    }

    private static int maxSlope(WorldGenLevel level, int x, int z, int height) {
        int slope = 0;
        int[][] dirs = { {2, 0}, {-2, 0}, {0, 2}, {0, -2} };
        for (int[] d : dirs) {
            int neighbor = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x + d[0], z + d[1]);
            slope = Math.max(slope, Math.abs(height - neighbor) / 2);
        }
        return slope;
    }

    /** 4 格范围内上坡的最大抬升（格）：崖脚即使单点坡度采样没抓到，也能靠这个判定落石来源。 */
    private static int maxRise(WorldGenLevel level, int x, int z, int height) {
        int rise = 0;
        int[][] dirs = { {1, 0}, {-1, 0}, {0, 1}, {0, -1} };
        for (int[] d : dirs) {
            for (int step = 1; step <= 4; step++) {
                int neighbor = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,
                    x + d[0] * step, z + d[1] * step);
                rise = Math.max(rise, neighbor - height);
            }
        }
        return rise;
    }

    private static boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT)
            || state.is(BlockTags.SAND)
            || state.is(BlockTags.BASE_STONE_OVERWORLD)
            || state.is(Blocks.GRAVEL)
            || state.is(Blocks.CLAY)
            || state.is(Blocks.MOSS_BLOCK)
            // 地层写入后地表大多是本模组的岩石方块，不在 base_stone_overworld 标签里；
            // 旧版漏了这一条，talus 几乎永远找不到"自然地面"。
            || state.getBlock() instanceof GeoRockBlock;
    }
}
