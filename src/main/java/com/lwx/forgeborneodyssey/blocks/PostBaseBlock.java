package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 柱础：一截整格高的石础墩，底板宽、墩身收窄、顶帽石围出一圈方柱窝。
 * <p>顶面正好落在 y=16，所以细木柱（{@code timber_pillar}，6×6 截面 5..11）放在正上方
 * 就落在顶面上，不会悬空。柱窝内口同样是 5..11，柱子像是插进帽石里。
 * <p>不是 7 像素矮墩：原版放置只把方块放到「点中的面往外交一格」，矮墩上再放柱子
 * 必然浮空一截；要做矮墩得另加拦截器与向下延伸的过渡段方块（同半砖细木柱），不在 C1 范围。
 */
public class PostBaseBlock extends Block {

    /** 底板。 */
    private static final VoxelShape FOOT = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 3.5D, 15.0D);
    /** 墩身。 */
    private static final VoxelShape SHAFT = Block.box(3.0D, 3.5D, 3.0D, 13.0D, 12.5D, 13.0D);
    /** 顶帽石四边（中央 5..11 留给柱窝）。 */
    private static final VoxelShape CAP_NORTH = Block.box(2.0D, 12.5D, 2.0D, 14.0D, 16.0D, 5.0D);
    private static final VoxelShape CAP_SOUTH = Block.box(2.0D, 12.5D, 11.0D, 14.0D, 16.0D, 14.0D);
    private static final VoxelShape CAP_WEST = Block.box(2.0D, 12.5D, 5.0D, 5.0D, 16.0D, 11.0D);
    private static final VoxelShape CAP_EAST = Block.box(11.0D, 12.5D, 5.0D, 14.0D, 16.0D, 11.0D);
    /** 柱窝底。 */
    private static final VoxelShape SOCKET = Block.box(5.0D, 12.5D, 5.0D, 11.0D, 13.5D, 11.0D);

    private static final VoxelShape SHAPE = Shapes.or(FOOT, SHAFT, CAP_NORTH, CAP_SOUTH, CAP_WEST, CAP_EAST, SOCKET);

    public PostBaseBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
