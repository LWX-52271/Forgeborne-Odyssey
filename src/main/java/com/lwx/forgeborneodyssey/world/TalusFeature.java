package com.lwx.forgeborneodyssey.world;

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
        // 只在陡坡（每两格高差 >= 6）堆积岩屑；平缓处交给风化剖面。
        if (slope < 3) {
            return false;
        }

        long seed = level.getSeed();
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ());
        RockClass surfaceRock = GeoStrataReplacer.getSurfaceRockClass(
            origin.getX(), origin.getZ(), floorY, seed);
        BlockState rock = ModGeoBlocks.getBlock(surfaceRock).defaultBlockState();
        BlockState shattered = ModBlocks.SHATTERED_BEDROCK.get().defaultBlockState();
        BlockState gravel = Blocks.GRAVEL.defaultBlockState();

        int radius = 2 + random.nextInt(2);
        int attempts = 6 + slope * 2;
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

    private static boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT)
            || state.is(BlockTags.SAND)
            || state.is(BlockTags.BASE_STONE_OVERWORLD)
            || state.is(Blocks.GRAVEL)
            || state.is(Blocks.CLAY)
            || state.is(Blocks.MOSS_BLOCK);
    }
}
