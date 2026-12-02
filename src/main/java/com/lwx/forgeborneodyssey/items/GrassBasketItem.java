package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.blocks.GrassBasketBlockEntity;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.menu.GrassBasketMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 草编篮。
 *
 * 右手拿在手里右键空气 = 打开 3x3 收纳界面；对着地面右键 = 把篮子摆下去，
 * 里面的东西跟着篮子一起放进方块（内容物始终存在篮子自身的 "Items" 标签里）。
 */
public class GrassBasketItem extends Item {

    public static final int SLOTS = 9;

    public GrassBasketItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, new SimpleMenuProvider(
                    (windowId, inventory, p) -> new GrassBasketMenu(windowId, inventory, stack),
                    stack.getHoverName()
            ), buf -> buf.writeBoolean(false));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** 对着方块右键把篮子摆下去；篮子里的东西随 NBT 一起进方块实体。 */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        // 潜行右键点已摆下的篮子时让方块自己处理（拿起来）；点别的方块照常放下
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown()
                && context.getLevel().getBlockState(context.getClickedPos()).is(ModBlocks.GRASS_BASKET.get())) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        BlockState existing = level.getBlockState(pos);
        if (!existing.canBeReplaced()) {
            return InteractionResult.FAIL;
        }

        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player != null && !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        level.setBlock(pos, ModBlocks.GRASS_BASKET.get().defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof GrassBasketBlockEntity basket) {
            basket.setBasket(stack.copy());
        }
        level.playSound(null, pos, SoundType.GRASS.getPlaceSound(), SoundSource.BLOCKS, 0.9F, 0.9F);
        if (player != null && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.forgeborneodyssey.grass_basket.tooltip"));
    }

    public static CompoundTag getOrCreateInventoryTag(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains("Items")) {
            tag.put("Items", new ListTag());
        }
        return tag;
    }

    public static ListTag getItemsList(ItemStack stack) {
        return getOrCreateInventoryTag(stack).getList("Items", CompoundTag.TAG_COMPOUND);
    }

    public static void saveItems(ItemStack stack, ListTag items) {
        stack.getOrCreateTag().put("Items", items);
    }
}
