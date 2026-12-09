package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 井壁木框（转角块）。
 * <p>
 * 井口是 2x2，四角各一块，每块只在朝井心的那两面有木条，木条两根横两根竖交叠成「井」字——
 * 一层木框其实是一圈四块拼成的方框，木头在角上互相咬住，护住井壁不塌。
 * 朝向决定木条贴在哪两面：facing 是朝井心的第一面，第二面在它顺时针一侧。
 */
public class WellShaftCornerBlock extends HorizontalDirectionalBlock {

    public WellShaftCornerBlock() {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(2.0F, 3.0F)
                .sound(SoundType.LADDER)
                .noOcclusion());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction a = state.getValue(FACING);
        Direction b = a.getClockWise();
        return Shapes.or(side(a), side(b));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    private static VoxelShape side(Direction direction) {
        return switch (direction) {
            case NORTH -> Block.box(0, 0, 0, 16, 16, 3);
            case SOUTH -> Block.box(0, 0, 13, 16, 16, 16);
            case WEST -> Block.box(0, 0, 0, 3, 16, 16);
            case EAST -> Block.box(13, 0, 0, 16, 16, 16);
            default -> Shapes.empty();
        };
    }

    /**
     * 木框也是梯子：井壁上四角立着圆木，人踩着一层层横木就能上下，下井清淤、取水都靠它。
     * 碰撞箱只有朝井心的两面，站到井口 2x2 里就能顺着木框爬。
     */
    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return true;
    }
}
