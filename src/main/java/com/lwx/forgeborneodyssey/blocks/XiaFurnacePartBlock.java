package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 竖炉 2×2×3 多方块里除主方块以外的十一格。本身不渲染、没有方块实体，只是一个跟着主方块走的壳：
 * 玩家点到哪一格都算在用炉子，敲掉哪一格都算拆炉子。
 */
public class XiaFurnacePartBlock extends Block {

    /** 1..11，对应 {@link XiaFurnaceShapes#offset(int)} 里的格子索引（索引 = dy*4 + dz*2 + dx）。 */
    public static final IntegerProperty PART = IntegerProperty.create("part", 1, XiaFurnaceShapes.CELLS - 1);

    public XiaFurnacePartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return XiaFurnaceShapes.shape(state.getValue(PART));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        return XiaFurnaceShapes.shape(state.getValue(PART));
    }

    @Override
    public VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return XiaFurnaceShapes.shape(state.getValue(PART));
    }

    public static BlockPos mainPos(BlockState state, BlockPos pos) {
        return pos.subtract(XiaFurnaceShapes.offset(state.getValue(PART)));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        BlockPos mainPos = mainPos(state, pos);
        BlockState main = level.getBlockState(mainPos);
        if (!main.is(ModBlocks.XIA_FURNACE.get())) {
            return InteractionResult.PASS;
        }
        BlockEntity entity = level.getBlockEntity(mainPos);
        if (entity instanceof XiaFurnaceBlockEntity furnace) {
            return furnace.handleUse(level, mainPos, main, player, hand);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            BlockPos mainPos = mainPos(state, pos);
            if (level.getBlockState(mainPos).is(ModBlocks.XIA_FURNACE.get())) {
                // 拆分块等于拆整个炉子，掉落由主方块统一处理
                level.destroyBlock(mainPos, !player.isCreative(), player);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                BlockPos fromPos, boolean moving) {
        if (!level.isClientSide && !level.getBlockState(mainPos(state, pos)).is(ModBlocks.XIA_FURNACE.get())) {
            level.removeBlock(pos, false);
        }
        super.neighborChanged(state, level, pos, block, fromPos, moving);
    }
}
