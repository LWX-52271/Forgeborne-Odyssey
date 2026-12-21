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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 草帘门：挂在门道口的草帘，右击掀开或放下。
 * 放下是一片贴地的薄面挡视线，掀开就缩到一侧；两者都不挡人（碰撞为空），否则寻路会认定门洞堵死。
 */
public class StrawCurtainBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty OPEN = BooleanProperty.create("open");

    private static final VoxelShape CLOSED_NS = Block.box(0.0D, 0.0D, 7.0D, 16.0D, 16.0D, 9.0D);
    private static final VoxelShape CLOSED_EW = Block.box(7.0D, 0.0D, 0.0D, 9.0D, 16.0D, 16.0D);
    private static final VoxelShape OPEN_N = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 2.5D);
    private static final VoxelShape OPEN_S = Block.box(0.0D, 0.0D, 13.5D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape OPEN_W = Block.box(0.0D, 0.0D, 0.0D, 2.5D, 16.0D, 16.0D);
    private static final VoxelShape OPEN_E = Block.box(13.5D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);

    public StrawCurtainBlock() {
        super(Block.Properties.of()
                .mapColor(MapColor.COLOR_YELLOW)
                .strength(0.6F)
                .sound(SoundType.GRASS)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(OPEN, false);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    private static VoxelShape shapeOf(Direction facing, boolean open) {
        if (open) {
            switch (facing) {
                case SOUTH: return OPEN_S;
                case WEST: return OPEN_W;
                case EAST: return OPEN_E;
                default: return OPEN_N;
            }
        }
        return (facing == Direction.NORTH || facing == Direction.SOUTH) ? CLOSED_NS : CLOSED_EW;
    }

    /**
     * 选中框不管开合都用同一块范围，指哪就是整扇门，不会因为掀开缩成一条。
     */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeOf(state.getValue(FACING), false);
    }

    /**
     * 碰撞恒为空：草帘是软帘子，挡视线不挡人。
     *
     * <p>留一层面碰撞会让寻路把门洞当成堵死，村民永远进不了那些用草帘的房子（玩家也会被
     * 一片草帘卡在门口）；开合只影响外观与选中框，村民走近时照样把它掰开又放下。
     */
    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        boolean open = state.getValue(OPEN);
        level.setBlock(pos, state.setValue(OPEN, !open), 3);
        level.playSound(player, pos, open
                ? net.minecraft.sounds.SoundEvents.GRASS_PLACE
                : net.minecraft.sounds.SoundEvents.GRASS_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.0F);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
