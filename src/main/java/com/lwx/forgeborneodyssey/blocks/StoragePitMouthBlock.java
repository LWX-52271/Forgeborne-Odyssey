package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 窖穴口：地面上一圈夯土口沿，上面盖木板盖。下面的窖身（口小肚大）由世界生成挖出来。
 * <ul>
 *   <li>空手右击：掀盖 / 合盖（盖着时合不上，得先把东西取空）；</li>
 *   <li>掀着盖、手持粮食右击：往里存；</li>
 *   <li>蹲下空手右击：整摞取出一格。</li>
 * </ul>
 * 木盖本身在 {@code client.render.StoragePitMouthRenderer} 里按 OPEN 状态绕北缘铰链翻起。
 */
public class StoragePitMouthBlock extends BaseEntityBlock {

    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 4.8D, 16.0D);

    public StoragePitMouthBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StoragePitMouthBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type == ModBlocks.STORAGE_PIT_MOUTH_BLOCK_ENTITY.get()) {
            return (lvl, pos, st, be) -> StoragePitMouthBlockEntity.tick(lvl, pos, st, (StoragePitMouthBlockEntity) be);
        }
        return null;
    }

    private static void give(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof StoragePitMouthBlockEntity pit)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        boolean open = state.getValue(OPEN);

        if (held.isEmpty()) {
            // 蹲下空手：从最上面一格取出一摞
            if (player.isShiftKeyDown() && open && !pit.isEmpty()) {
                if (!level.isClientSide) {
                    give(player, pit.takeOneStack());
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 1.1F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            // 空手：掀盖 / 合盖
            if (open && !pit.isEmpty()) {
                if (!level.isClientSide) {
                    player.displayClientMessage(
                            Component.translatable("message.forgeborneodyssey.storage_pit.close_blocked"), true);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(OPEN, !open), 3);
                level.playSound(null, pos, open ? SoundEvents.BARREL_CLOSE : SoundEvents.BARREL_OPEN,
                        SoundSource.BLOCKS, 1.0F, 0.9F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 手里有东西：打开盖子后才能往里存
        if (!open) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.storage_pit.open_first"), true);
            }
            // 这里必须消费掉这次右键：若返回 PASS，客户端会继续走物品使用/方块放置，
            // 结果就是一边提示「先把窖盖掀开」，一边把手里的方块盖到窖口上。
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!StoragePitMouthBlockEntity.isStorable(held)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            ItemStack test = held.copy();
            int inserted = pit.insert(test);
            if (inserted <= 0) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.storage_pit.full"), true);
            } else {
                if (!player.getAbilities().instabuild) {
                    held.shrink(inserted);
                    player.setItemInHand(hand, held);
                }
                level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof StoragePitMouthBlockEntity pit) {
                pit.dropContents(level);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
