package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 路土 / 车辙路土：踩实了的路面，15 像素厚（比完整方块低一层，和原版草径一样）。
 * <p>二里头宫城外的道路是夯/踩出来的硬土面，车辙是双轮车压出的两道浅沟。踩不坏：
 * 这一包不写踩踏变薄；给一点行走加速（getSpeedFactor），走上去比走草地略快。</p>
 * <p>车辙路土是两个轴状态之一（辙印沿 X 还是沿 Z 走）：放置时按玩家朝向定轴，
 * 潜行 + 空手右击把车辙转 90°。</p>
 * <p>注意：方块状态属性表由 {@code Block} 的父类构造器在子类字段初始化之前就构建好，
 * 所以"有没有 AXIS"不能靠实例字段判断——否则状态表里没有 AXIS，注册默认状态时直接抛
 * IllegalArgumentException。带轴的车辙版本因此单独成类 {@link Rutted}。</p>
 */
public class RoadSoilBlock extends Block {

    private static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 15.0D, 16.0D);

    public RoadSoilBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** 原版土路踩上去是 1.15 倍速，这里同档。 */
    @Override
    public float getSpeedFactor() {
        return 1.15F;
    }

    /** 车辙路土：多一个水平轴状态，辙印方向与轴一致。 */
    public static class Rutted extends RoadSoilBlock {

        public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

        public Rutted(Properties properties) {
            // Only the grooved neighbour exposes the last pixel of the next road tile.
            super(properties.noOcclusion());
            this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X));
        }

        @Override
        public boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
            return side.getAxis().isHorizontal() && state == adjacent
                    || super.skipRendering(state, adjacent, side);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(AXIS);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction horizontal = context.getHorizontalDirection();
            Direction.Axis axis = horizontal.getAxis() == Direction.Axis.X ? Direction.Axis.X : Direction.Axis.Z;
            return this.defaultBlockState().setValue(AXIS, axis);
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return switch (rotation) {
                case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS,
                        state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
                default -> state;
            };
        }

        @Override
        public BlockState mirror(BlockState state, Mirror mirror) {
            return state;
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                     InteractionHand hand, BlockHitResult hit) {
            if (!player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty()) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(AXIS,
                        state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X), 3);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }
}
