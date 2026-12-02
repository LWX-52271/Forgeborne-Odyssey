package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.util.FluidHelper;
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
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * 石臼：一块凿出凹坑的石头，杵斜插在旁边。
 *
 * <p>没有 GUI——放料、开舂、取回都在右键里。臼比磨盘矮，碰撞箱只到 10 像素（含杵柄），
 * 走过去不用跳；凹坑的深度靠模型与方块实体渲染里露出来的料表示。
 */
public class StoneMortarBlock extends BaseEntityBlock {

    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 10.0D, 16.0D);

    public StoneMortarBlock() {
        super(Properties.of()
                .mapColor(MapColor.STONE)
                .strength(1.8F, 6.0F)
                .sound(SoundType.STONE)
                .noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StoneMortarBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof StoneMortarBlockEntity mortar)) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);

        // 1. 空手蹲下：把臼里的料原样取回，捣击数作废
        if (held.isEmpty() && player.isShiftKeyDown() && !mortar.isEmpty()) {
            List<ItemStack> back = mortar.takeCharge();
            // 件数先数好：Inventory#add 会把传进去的那栈清空
            int count = 0;
            for (ItemStack stack : back) {
                count += stack.getCount();
            }
            for (ItemStack stack : back) {
                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
            }
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.stone_mortar.taken", count), true);
            return InteractionResult.CONSUME;
        }

        // 手上有水容器：往臼里倒一份水（和面这类活要先有水；倒空了容器退回来）
        if (FluidHelper.isWaterContainer(held)) {
            if (!mortar.wet()) {
                mortar.pourWater();
                ItemStack empty = held.hasCraftingRemainingItem()
                        ? held.getCraftingRemainingItem() : ItemStack.EMPTY;
                if (!player.isCreative()) {
                    held.shrink(1);
                }
                if (!empty.isEmpty() && !player.getInventory().add(empty)) {
                    player.drop(empty, false);
                }
                level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.7F, 1.1F);
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.stone_mortar.water_added"), true);
            } else {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.stone_mortar.water_full"), true);
            }
            return InteractionResult.CONSUME;
        }

        // 2. 放料：只收这道捣活用得上的东西，且放了它还能凑成一道活
        if (!held.isEmpty()) {
            if (!StoneMortarBlockEntity.isPoundable(held)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.stone_mortar.not_poundable"), true);
                return InteractionResult.CONSUME;
            }
            if (mortar.charge().size() >= StoneMortarBlockEntity.MAX_CHARGE) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.stone_mortar.full",
                                StoneMortarBlockEntity.MAX_CHARGE), true);
                return InteractionResult.CONSUME;
            }
            if (!mortar.canAccept(held)) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.stone_mortar.mismatch"), true);
                return InteractionResult.CONSUME;
            }
            ItemStack one = held.copyWithCount(1);
            // 名字在 shrink 之前取
            Component placedName = one.getHoverName();
            mortar.insert(one);
            if (!player.isCreative()) {
                held.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS,
                    0.7F, 0.9F + level.random.nextFloat() * 0.2F);
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.stone_mortar.placed",
                            placedName, mortar.charge().size(), StoneMortarBlockEntity.MAX_CHARGE), true);
            return InteractionResult.CONSUME;
        }

        // 3. 空手：舂一下
        mortar.pound(player);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof StoneMortarBlockEntity mortar) {
                mortar.dropContents();
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
