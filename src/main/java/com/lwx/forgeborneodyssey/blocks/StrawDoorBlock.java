package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;

/**
 * 草门：照着原版门做的两块结构（下半 + 上半），关着挡人、右击摆动开放。
 * 开关的声音不走木门那套，由客户端换成草的沙沙声。
 */
public class StrawDoorBlock extends DoorBlock {
    @Override
    public boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return super.canSurvive(state,level,pos)
                || state.getValue(HALF)==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                && level.getBlockState(pos.below()).getBlock() instanceof RoadSoilBlock;
    }

    public StrawDoorBlock() {
        super(Properties.of()
                .mapColor(MapColor.COLOR_YELLOW)
                .strength(1.0F)
                .sound(SoundType.GRASS)
                .noOcclusion(), BlockSetType.OAK);
    }

    // 草门比原版木门薄，而且门框在方块中间，碰撞箱不能沿用原版那种贴边的
    private static final VoxelShape SHAPE_CLOSED_Z = box(0.0D, 0.0D, 7.0D, 16.0D, 16.0D, 9.0D);
    private static final VoxelShape SHAPE_CLOSED_X = box(7.0D, 0.0D, 0.0D, 9.0D, 16.0D, 16.0D);
    private static final VoxelShape SHAPE_OPEN_Z = box(7.0D, 0.0D, 0.0D, 9.0D, 16.0D, 16.0D);
    private static final VoxelShape SHAPE_OPEN_X = box(0.0D, 0.0D, 7.0D, 16.0D, 16.0D, 9.0D);

    /**
     * 指示框（准星挑中时的高亮框）永远按关门那条薄板画，开门也不跟着转，
     * 免得一开门框就跑到旁边去。
     */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == net.minecraft.core.Direction.Axis.Z
                ? SHAPE_CLOSED_Z : SHAPE_CLOSED_X;
    }

    /**
     * 关着才有碰撞；开着就让人直接走过去，跟真门一样。
     */
    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(OPEN)) {
            return net.minecraft.world.phys.shapes.Shapes.empty();
        }
        return state.getValue(FACING).getAxis() == net.minecraft.core.Direction.Axis.Z
                ? SHAPE_CLOSED_Z : SHAPE_CLOSED_X;
    }
}
