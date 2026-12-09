package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.blocks.WellShaftCornerBlock;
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
 * 聚落中心的那口水井。
 * <p>
 * 形制照考古所见：井口两格见方（一格按一米，合两米），井口是空的，压一圈井台石；
 * 木框贴着井壁一圈圈往里撑：对角四格用转角块、正对井口四边那八格用直边块，
 * 拼起来才是完整的「井」字木框，木条贴着井壁、不往井口中间挤。
 * 往下六格见水（约当白营龙山木框井的三米多，比二里头的四五米浅一点）。
 * 木框可以直接攀爬，下井取水不用另搭梯子。
 */
public class WellFeature extends Feature<NoneFeatureConfiguration> {

    /** 井台边长（格）。 */
    private static final int PLATFORM = 4;
    /** 井口边长（格）。 */
    private static final int MOUTH = 2;
    /** 井深（格）。 */
    /** 井深按地形给五到八格：洼地水浅、坡上要深一点，跟夏代三五米到十米的实况对得上 */
    private static final int MIN_SHAFT_DEPTH = 5;
    private static final int MAX_SHAFT_DEPTH = 8;

    public WellFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        int x = origin.getX();
        int z = origin.getZ();

        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (surfaceY < level.getMinBuildHeight() + MAX_SHAFT_DEPTH + 2) {
            return false;
        }

        BlockPos groundPos = new BlockPos(x, surfaceY - 1, z);
        BlockState ground = level.getBlockState(groundPos);
        if (!isNaturalGround(ground)) {
            return false;
        }
        if (!level.getFluidState(groundPos).isEmpty() || !level.getFluidState(groundPos.above()).isEmpty()) {
            return false;
        }
        // 太陡的坡上不摆井，不然井台会悬在半空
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

        int start = -(PLATFORM - MOUTH) / 2;

        // 井台：四格见方，中间两格见方留空当井口
        for (int i = 0; i < PLATFORM; i++) {
            for (int j = 0; j < PLATFORM; j++) {
                int dx = start + i;
                int dz = start + j;
                BlockPos onPlatform = new BlockPos(x + dx, surfaceY, z + dz);
                boolean inMouth = i >= 1 && i < 1 + MOUTH && j >= 1 && j < 1 + MOUTH;
                if (inMouth) {
                    level.setBlock(onPlatform, Blocks.AIR.defaultBlockState(), 2);
                } else {
                    level.setBlock(onPlatform, ModBlocks.WELL_PAVING.get().defaultBlockState(), 2);
                }
            }
        }

        // 井筒：整个 2x2 一路往下，四壁一直用转角木框叠着护住，最后一格是水
        int shaftDepth = MIN_SHAFT_DEPTH + level.getRandom().nextInt(MAX_SHAFT_DEPTH - MIN_SHAFT_DEPTH + 1);
        for (int depth = 0; depth < shaftDepth; depth++) {
            int layerY = surfaceY - 1 - depth;
            boolean bottom = depth == shaftDepth - 1;
            if (bottom) {
                for (int i = 1; i < 1 + MOUTH; i++) {
                    for (int j = 1; j < 1 + MOUTH; j++) {
                        level.setBlock(new BlockPos(x + start + i, layerY, z + start + j),
                                Blocks.WATER.defaultBlockState(), 2);
                    }
                }
            } else {
                placeMouthFrames(level, x, z, layerY, start);
            }
        }

        // 井口那 2x2 四格各压一块转角木框，木条贴着井口外缘、往里收，井心留空能下去
        // 只铺一层，跟地面齐平，不再往上抬第二层
        placeMouthFrames(level, x, z, surfaceY, start);

        return true;
    }

    /**
     * 井口那 2x2 四格各放一块转角木框：木条贴着井口外缘（朝井外那两面），
     * 井心留空，往下就是井筒。抬高一格再放一层，就是井栏。
     */
    private void placeMouthFrames(WorldGenLevel level, int x, int z, int y, int start) {
        for (int i = 1; i < 1 + MOUTH; i++) {
            for (int j = 1; j < 1 + MOUTH; j++) {
                Direction facing = mouthFacing(i, j);
                BlockPos pos = new BlockPos(x + start + i, y, z + start + j);
                BlockState state = ModBlocks.WELL_SHAFT_CORNER.get().defaultBlockState()
                        .setValue(WellShaftCornerBlock.FACING, facing);
                level.setBlock(pos, state, 2);
            }
        }
    }

    /**
     * 井口四格的木条要贴在朝井外的那两面：西北格贴北面和西面，依次类推。
     * 转角块的模型是 facing 面 + 顺时针面，所以按下面的对应关系给。
     */
    private static Direction mouthFacing(int i, int j) {
        boolean west = i == 1;
        boolean north = j == 1;
        if (west && north) {
            return Direction.WEST;   // 贴西面与北面
        }
        if (!west && north) {
            return Direction.NORTH;  // 贴北面与东面
        }
        if (!west) {
            return Direction.EAST;   // 贴东面与南面
        }
        return Direction.SOUTH;      // 贴南面与西面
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
