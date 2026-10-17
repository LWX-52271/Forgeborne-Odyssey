package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.blocks.CopperGrassFlowerBlock;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class CopperGrassFlowerFeature extends Feature<NoneFeatureConfiguration> {

    private static final int MAX_SCAN_DEPTH = 48;

    public CopperGrassFlowerFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        int placedCount = 0;
        int radius = 2;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                BlockPos scanPos = origin.offset(dx, 0, dz);

                if (scanPos.getX() < origin.getX() - radius || scanPos.getX() > origin.getX() + radius
                        || scanPos.getZ() < origin.getZ() - radius || scanPos.getZ() > origin.getZ() + radius) {
                    continue;
                }

                BlockPos surfacePos = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, scanPos);
                if (surfacePos.getY() < MAX_SCAN_DEPTH) continue;

                BlockPos groundPos = surfacePos.below();
                BlockState groundState = level.getBlockState(groundPos);
                if (!isValidGround(groundState)) continue;

                BlockState airState = level.getBlockState(surfacePos);
                if (!airState.isAir() && !airState.canBeReplaced()) continue;

                level.setBlock(surfacePos,
                        ModBlocks.COPPER_GRASS_FLOWER.get().defaultBlockState()
                                .setValue(CopperGrassFlowerBlock.AGE, 2),
                        2);
                placedCount++;
            }
        }

        return placedCount > 0;
    }

    private static boolean isValidGround(BlockState state) {
        return state.is(BlockTags.DIRT);
    }
}