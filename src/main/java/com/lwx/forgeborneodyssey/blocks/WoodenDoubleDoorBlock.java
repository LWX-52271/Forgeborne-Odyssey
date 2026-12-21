package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/** One full-width leaf per bay. Adjacent bays share the same opening action. */
public class WoodenDoubleDoorBlock extends DoorBlock {
    @Override
    public boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return super.canSurvive(state,level,pos)
                || state.getValue(HALF)==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                && level.getBlockState(pos.below()).getBlock() instanceof RoadSoilBlock;
    }

    private static final VoxelShape CLOSED_Z = box(0,0,6,16,16,10);
    private static final VoxelShape CLOSED_X = box(6,0,0,10,16,16);

    public WoodenDoubleDoorBlock(Properties properties) {
        super(properties.noOcclusion(), BlockSetType.OAK);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        BlockPos top = pos.above(2);
        if (level.isClientSide || level.isOutsideBuildHeight(top.above()) || !level.isEmptyBlock(top)) return;
        BlockState lintel = level.getBlockState(top.above());
        if (lintel.is(ModBlocks.HALL_LINTEL.get()) || lintel.is(ModBlocks.HALL_BEAM.get())) {
            level.setBlock(top, ModBlocks.PALACE_DOOR_TOP.get().defaultBlockState()
                    .setValue(FACING, state.getValue(FACING)).setValue(HINGE, state.getValue(HINGE))
                    .setValue(OPEN, state.getValue(OPEN)), 3);
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Crown.panel(state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        boolean open = !state.getValue(OPEN);
        if (!level.isClientSide) {
            // Server-only interaction: do not exclude the clicking player from the sound.
            setOpen(null, level, state, pos, open);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void setOpen(@Nullable Entity entity, Level level, BlockState state, BlockPos pos, boolean open) {
        super.setOpen(entity, level, state, pos, open);
        Direction along = state.getValue(FACING).getClockWise();
        for (int sign : new int[]{-1,1}) {
            for (int i = 1; i <= 4; i++) {
                BlockPos next = pos.relative(along, i * sign);
                BlockState leaf = level.getBlockState(next);
                if (!leaf.is(this) || leaf.getValue(FACING) != state.getValue(FACING)
                        || leaf.getValue(HALF) != state.getValue(HALF)) break;
                // Update the adjacent leaf without playing another sound per bay.
                if (leaf.getValue(OPEN) != open) level.setBlock(next, leaf.setValue(OPEN, open), 10);
            }
        }
    }

    /** The upper panel follows the vanilla upper half, also on redstone updates. */
    public static final class Crown extends net.minecraft.world.level.block.Block {
        public Crown() {
            super(Properties.of().strength(2, 4).sound(net.minecraft.world.level.block.SoundType.WOOD)
                    .noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
            registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(OPEN, false)
                    .setValue(HINGE, net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT));
        }

        @Override
        protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<
                net.minecraft.world.level.block.Block, BlockState> b) {
            b.add(FACING, HINGE, OPEN);
        }

        @Override
        public BlockState updateShape(BlockState state, Direction side, BlockState below,
                net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighbor) {
            if (side != Direction.DOWN) return state;
            if (!(below.getBlock() instanceof WoodenDoubleDoorBlock) || below.getValue(HALF) != DoubleBlockHalf.UPPER)
                return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            return state.setValue(FACING, below.getValue(FACING)).setValue(HINGE, below.getValue(HINGE))
                    .setValue(OPEN, below.getValue(OPEN));
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return panel(state);
        }

        private static VoxelShape panel(BlockState state) {
            if (!state.getValue(OPEN)) return state.getValue(FACING).getAxis()==Direction.Axis.Z ? CLOSED_Z : CLOSED_X;
            Direction facing = state.getValue(FACING);
            Direction side = state.getValue(HINGE) == net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT
                    ? facing.getCounterClockWise() : facing.getClockWise();
            return switch (side) {
                case WEST -> WEST_EDGE;
                case EAST -> EAST_EDGE;
                case NORTH -> NORTH_EDGE;
                default -> SOUTH_EDGE;
            };
        }
        private static final VoxelShape WEST_EDGE = box(0,0,0,3,16,16), EAST_EDGE = box(13,0,0,16,16,16);
        private static final VoxelShape NORTH_EDGE = box(0,0,0,16,16,3), SOUTH_EDGE = box(0,0,13,16,16,16);

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                     InteractionHand hand, BlockHitResult hit) {
            BlockState below = level.getBlockState(pos.below());
            return below.getBlock() instanceof WoodenDoubleDoorBlock door
                    ? door.use(below, level, pos.below(), player, hand, hit) : InteractionResult.PASS;
        }

        @Override
        public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            BlockPos foot = pos.below(2);
            if (!level.isClientSide && level.getBlockState(foot).getBlock() instanceof WoodenDoubleDoorBlock)
                level.destroyBlock(foot, !player.isCreative(), player);
            super.playerWillDestroy(level, pos, state, player);
        }
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                ? List.of(new ItemStack(this)) : List.of();
    }
}
