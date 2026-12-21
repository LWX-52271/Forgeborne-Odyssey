package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.blocks.IndicatorFlowerBlock;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.geology.OreDeposits;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Phase 5（P5-4）：矿床指示植物的实际落位。
 * <p>
 * 放在 {@code ChunkEvent.Load} 之后执行（矿床已经由 {@link OreDeposits} 写入），
 * 这样指示植物与矿床数据严格对应，而不是依赖生成阶段的时序。
 * 只替换可替换方块，区块重载幂等。
 */
public final class IndicatorFlowerPlacer {

    private IndicatorFlowerPlacer() {}

    public static void place(LevelChunk chunk, ServerLevel level, long worldSeed) {
        if (CapitalGuard.protectedArea(chunk, false)) return;
        OreDeposits.Deposit deposit = OreDeposits.select(chunk, worldSeed);
        if (deposit == null) return;

        IndicatorFlowerBlock.Metal metal = switch (deposit.type()) {
            case PORPHYRY_COPPER, SEDIMENTARY_COPPER, SKARN -> IndicatorFlowerBlock.Metal.COPPER;
            case QUARTZ_VEIN_GOLD, PLACER -> IndicatorFlowerBlock.Metal.GOLD;
            case VMS_SULFIDE, SEDEX_PBZN -> IndicatorFlowerBlock.Metal.LEAD_ZINC;
            case BANDED_IRON -> IndicatorFlowerBlock.Metal.IRON;
            // 沉积矿产（煤/蒸发岩/油页岩）暂无地表指示植物
            case COAL_SEAM, EVAPORITE, OIL_SHALE, AGGREGATE -> null;
        };
        if (metal == null) return;

        RandomSource random = RandomSource.create(chunk.getPos().toLong() * 31L + worldSeed);
        BlockState flower = ModBlocks.INDICATOR_FLOWER.get().defaultBlockState()
            .setValue(IndicatorFlowerBlock.METAL, metal);

        for (int i = 0; i < 6; i++) {
            int x = deposit.x() + random.nextInt(9) - 4;
            int z = deposit.z() + random.nextInt(9) - 4;

            // 只碰已经加载的区块：否则 getHeightmapPos/getBlockState 会把远处区块顺手生成出来，
            // 在服务器线程里连锁加载，表现出来就是“跑着跑着整局软卡死、存档卡住”。
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;

            BlockPos surfacePos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                new BlockPos(x, 0, z));
            if (surfacePos.getY() < 60 || surfacePos.getY() > 200) continue;

            if (!level.getBiome(surfacePos).is(BiomeTags.IS_OVERWORLD) ||
                level.getBiome(surfacePos).is(BiomeTags.IS_OCEAN)) {
                continue;
            }

            BlockPos groundPos = surfacePos.below();
            if (!isGround(level.getBlockState(groundPos))) continue;

            BlockState current = level.getBlockState(surfacePos);
            if (!current.isAir() && !current.canBeReplaced()) continue;

            level.setBlock(surfacePos, flower, 2);
        }
    }

    private static boolean isGround(BlockState state) {
        return state.is(BlockTags.DIRT)
            || state.is(BlockTags.SAND)
            || state.is(BlockTags.BASE_STONE_OVERWORLD)
            || state.is(Blocks.GRAVEL)
            || state.is(Blocks.CLAY)
            || state.is(Blocks.MOSS_BLOCK);
    }
}
