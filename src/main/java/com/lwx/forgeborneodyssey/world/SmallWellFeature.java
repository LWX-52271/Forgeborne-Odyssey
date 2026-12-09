package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * 院子里那口小井。一格见方，是自家喝水用的，不供整个聚落。
 * <p>
 * 井台三格见方铺碎石，中间一格是井口；往下四到六格见水，
 * 井壁每层压一块四面贴边的木框，一层层叠着护住，木框能爬。
 */
public class SmallWellFeature extends Feature<NoneFeatureConfiguration> {

    private static final int PLATFORM = 3;
    private static final int MIN_DEPTH = 4;
    private static final int MAX_DEPTH = 6;

    public SmallWellFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        int x = origin.getX();
        int z = origin.getZ();

        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (surfaceY < level.getMinBuildHeight() + MAX_DEPTH + 2) {
            return false;
        }
        BlockPos groundPos = new BlockPos(x, surfaceY - 1, z);
        if (!isNaturalGround(level.getBlockState(groundPos))) {
            return false;
        }
        if (!level.getFluidState(groundPos).isEmpty() || !level.getFluidState(groundPos.above()).isEmpty()) {
            return false;
        }
        int minNeighbour = surfaceY;
        int maxNeighbour = surfaceY;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            int sideY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    x + direction.getStepX(), z + direction.getStepZ());
            minNeighbour = Math.min(minNeighbour, sideY);
            maxNeighbour = Math.max(maxNeighbour, sideY);
        }
        if (maxNeighbour - minNeighbour > 2) {
            return false;
        }

        // 井台三格见方，中间一格留空当井口
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos onPlatform = new BlockPos(x + dx, surfaceY, z + dz);
                boolean mouth = dx == 0 && dz == 0;
                level.setBlock(onPlatform, mouth
                        ? Blocks.AIR.defaultBlockState()
                        : ModBlocks.WELL_PAVING.get().defaultBlockState(), 2);
            }
        }

        int depth = MIN_DEPTH + level.getRandom().nextInt(MAX_DEPTH - MIN_DEPTH + 1);
        for (int d = 0; d < depth; d++) {
            int layerY = surfaceY - 1 - d;
            boolean bottom = d == depth - 1;
            level.setBlock(new BlockPos(x, layerY, z), bottom
                    ? Blocks.WATER.defaultBlockState()
                    : ModBlocks.WELL_CASING.get().defaultBlockState(), 2);
        }
        return true;
    }

    private boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND)
                || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.MOSS_BLOCK)
                || state.getBlock() instanceof com.lwx.forgeborneodyssey.blocks.geology.GeoRockBlock;
    }
}
