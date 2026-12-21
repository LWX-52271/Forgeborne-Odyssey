package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.menu.GrassBasketMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/**
 * 摆放出来的草编篮。
 *
 * 篮子只提供「放着好看 + 点开整理」这两件事：内容物永远存在内部的篮子 ItemStack 里，
 * 所以敲掉方块时把那只 ItemStack 原样掉出来就行。
 */
public class GrassBasketBlock extends BaseEntityBlock {

    private static final VoxelShape SHAPE = Block.box(2.5D, 0.0D, 2.5D, 13.5D, 10.0D, 13.5D);

    public GrassBasketBlock() {
        super(Properties.of()
                .mapColor(MapColor.COLOR_YELLOW)
                .strength(0.4F)
                .sound(SoundType.GRASS)
                .noOcclusion()
                .instabreak());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GrassBasketBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof GrassBasketBlockEntity basketEntity) {
                ItemStack basket = basketEntity.getBasket().copy();
                if (basket.isEmpty()) {
                    basket = new ItemStack(ModItems.GRASS_BASKET.get());
                }
                // 先清空 BE，避免接下来移除方块时重复掉一份
                basketEntity.setBasket(ItemStack.EMPTY);
                level.removeBlock(pos, false);
                if (!player.getInventory().add(basket)) {
                    player.drop(basket, false);
                }
                level.playSound(null, pos, SoundType.GRASS.getBreakSound(), SoundSource.BLOCKS, 0.8F, 1.1F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof GrassBasketBlockEntity basket) {
            if (basket.getBasket().isEmpty()) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer,
                        new SimpleMenuProvider(
                                (windowId, inventory, p) -> new GrassBasketMenu(windowId, inventory,
                                        basket.getBasket(), pos),
                                basket.getBasket().getHoverName()),
                        buf -> {
                            buf.writeBoolean(true);
                            buf.writeBlockPos(pos);
                        });
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (be instanceof GrassBasketBlockEntity basket && !basket.getBasket().isEmpty()) {
            return List.of(basket.getBasket().copy());
        }
        return super.getDrops(state, params);
    }

    /** 给创造模式中键取方块用不到（没有方块物品），但保留一个稳定的显示名。 */
    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof GrassBasketBlockEntity basket && !basket.getBasket().isEmpty()) {
            return basket.getBasket().copy();
        }
        return new ItemStack(ModItems.GRASS_BASKET.get());
    }

    /**
     * 寻路直接当障碍：草席是躺的地方、草编篮是装东西的、细木柱是根杆子，
     * 现实里没人踩上去。返回 false 之后 mob 会绕开，不会站上去原地蹦。
     */
    @Override
    public boolean isPathfindable(BlockState state, net.minecraft.world.level.BlockGetter level,
                                  net.minecraft.core.BlockPos pos,
                                  net.minecraft.world.level.pathfinder.PathComputationType type) {
        return false;
    }
}
