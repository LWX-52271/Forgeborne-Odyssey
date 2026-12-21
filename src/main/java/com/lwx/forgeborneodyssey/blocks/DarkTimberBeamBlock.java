package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 深色粗木梁（枋）：八像素见方、沿 AXIS 贯通整格的深色承重木构件，给二里头式宫殿的木构梁架用。
 * 默认竖放（axis=y）当立柱/中柱，点侧面横放成梁（axis=x/z）。
 * 比细木柱（timber_pillar，六像素、浅木色）更粗、更深一号，用来区分承重主梁与普通细柱。
 */
public class DarkTimberBeamBlock extends Block {

    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;

    private static BooleanProperty joint(Direction side) {
        return switch (side) {
            case UP -> BlockStateProperties.UP;
            case DOWN -> BlockStateProperties.DOWN;
            case NORTH -> BlockStateProperties.NORTH;
            case SOUTH -> BlockStateProperties.SOUTH;
            case EAST -> BlockStateProperties.EAST;
            case WEST -> BlockStateProperties.WEST;
        };
    }

    private static final VoxelShape POST_Y = Block.box(4.0D, 0.0D, 4.0D, 12.0D, 16.0D, 12.0D);
    private static final VoxelShape BEAM_X = Block.box(0.0D, 4.0D, 4.0D, 16.0D, 12.0D, 12.0D);
    private static final VoxelShape BEAM_Z = Block.box(4.0D, 4.0D, 0.0D, 12.0D, 12.0D, 16.0D);

    public DarkTimberBeamBlock() {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(2.0F, 3.0F)
                .sound(SoundType.WOOD)
                .noOcclusion());
        BlockState post = stateDefinition.any().setValue(AXIS, Direction.Axis.Y);
        for (Direction d : Direction.values()) post = post.setValue(joint(d), false);
        registerDefaultState(post);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
        for (Direction d : Direction.values()) builder.add(joint(d));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // 和原版原木一样：点哪个面就沿那个面的法线躺下；默认（如命令放置）取 y。
        BlockState state = defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis());
        for (Direction d : Direction.values()) {
            BlockPos pos = context.getClickedPos().relative(d);
            state = connect(state, d, context.getLevel().getBlockState(pos), context.getLevel(), pos);
        }
        return state;
    }

    private BlockState connect(BlockState state, Direction d, BlockState other, BlockGetter level, BlockPos pos) {
        boolean link = d.getAxis() != state.getValue(AXIS)
                && (other.is(this) || other.isFaceSturdy(level, pos, d.getOpposite()));
        return state.setValue(joint(d), link);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction d, BlockState other, LevelAccessor world,
                                  BlockPos pos, BlockPos neighbor) {
        return connect(state, d, other, world, neighbor);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state;
        for (Direction d : Direction.Plane.HORIZONTAL)
            rotated = rotated.setValue(joint(rotation.rotate(d)), state.getValue(joint(d)));
        state = rotated;
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> switch (state.getValue(AXIS)) {
                case X -> state.setValue(AXIS, Direction.Axis.Z);
                case Z -> state.setValue(AXIS, Direction.Axis.X);
                default -> state;
            };
            default -> state;
        };
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state;
        for (Direction d : Direction.Plane.HORIZONTAL)
            mirrored = mirrored.setValue(joint(mirror.mirror(d)), state.getValue(joint(d)));
        return mirrored;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction.Axis axis = state.getValue(AXIS);
        if (axis == Direction.Axis.X) return BEAM_X;
        if (axis == Direction.Axis.Z) return BEAM_Z;
        return POST_Y;
    }

    /** 与细木柱一致：梁柱是死障，不让寻路 mob 当能穿过去的东西。 */
    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }
}
