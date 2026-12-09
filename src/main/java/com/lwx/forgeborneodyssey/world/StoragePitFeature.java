package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * 袋状窖穴：仰韶到二里头那批储粮坑，口小肚大，剖面像个坛子。
 * 口径一格，往下两格后张开成两格见方，深三格，底铺拍实的夯土；口上架木棍压草泥当盖。
 * 考古取值：口径 0.8~1.5 米、底径可达 2 米余、深 2~3 米，这里按一格约一米折。
 */
public class StoragePitFeature extends Feature<NoneFeatureConfiguration> {
    public StoragePitFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource rnd = ctx.random();
        BlockPos origin = ctx.origin();

        int x = origin.getX();
        int z = origin.getZ();
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;

        BlockState mud = ModBlocks.RAMMED_EARTH.get().defaultBlockState();
        BlockState fill = Blocks.DIRT.defaultBlockState();

        // 口部：一格见方，往下两格
        for (int d = 1; d <= 2; d++) {
            level.setBlock(new BlockPos(x, surface - d, z), Blocks.AIR.defaultBlockState(), 2);
        }
        // 肚子：两格见方，再往下两格
        for (int d = 3; d <= 4; d++) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    level.setBlock(new BlockPos(x + dx, surface - d, z + dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        // 底：拍实的夯土
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                level.setBlock(new BlockPos(x + dx, surface - 5, z + dz), mud, 2);
            }
        }
        // 坑壁一圈草拌泥，免得露出原石
        for (int d = 1; d <= 4; d++) {
            int r = d <= 2 ? 1 : 2;
            for (int dx = -1; dx <= r; dx++) {
                for (int dz = -1; dz <= r; dz++) {
                    boolean edge = dx == -1 || dz == -1 || dx == r || dz == r;
                    if (!edge) {
                        continue;
                    }
                    BlockPos p = new BlockPos(x + dx, surface - d, z + dz);
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, mud, 2);
                    }
                }
            }
        }
        // 口上盖：一半木棍一半草泥，留半格缝好下去
        BlockPos lid = new BlockPos(x, surface, z);
        level.setBlock(lid, Blocks.OAK_FENCE.defaultBlockState(), 2);
        if (rnd.nextBoolean()) {
            level.setBlock(lid.relative(Direction.EAST), ModBlocks.THATCH_BLOCK.get().defaultBlockState(), 2);
        } else {
            level.setBlock(lid.relative(Direction.NORTH), ModBlocks.THATCH_BLOCK.get().defaultBlockState(), 2);
        }
        // 坑里存东西：底上摆两只陶罐，一只满一只空着，位置随机错开
        BlockState pot = ModBlocks.STORAGE_POT_BLOCK.get().defaultBlockState();
        level.setBlock(new BlockPos(x + (rnd.nextBoolean() ? 0 : 1), surface - 4, z + (rnd.nextBoolean() ? 0 : 1)), pot, 2);
        if (rnd.nextFloat() < 0.7F) {
            level.setBlock(new BlockPos(x + (rnd.nextBoolean() ? 0 : 1), surface - 4, z + (rnd.nextBoolean() ? 0 : 1)), pot, 2);
        }        // 坑边撒两块灰烬土，表示用过
        level.setBlock(lid.offset(-2, 0, 0), Blocks.COARSE_DIRT.defaultBlockState(), 2);
        return true;
    }
}
