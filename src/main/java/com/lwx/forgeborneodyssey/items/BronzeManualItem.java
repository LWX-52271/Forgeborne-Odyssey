package com.lwx.forgeborneodyssey.items;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * 铸铜谱：一块写了字的木牍，拿在手上右键翻开。
 * <p>
 * 谱上记的是作坊里口传的那几笔账——铜锡铅砷各下几份、出来是什么成色，
 * 以及这一炉水浇成凿、刀、镞、锥、斧之后各能撑多久。它是照着改炉子的对照本，
 * 不是给玩家看数值表的说明书：翻开来对着炉口比一比，就知道下一炉该添哪一样。
 */
public class BronzeManualItem extends Item {

    public BronzeManualItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> com.lwx.forgeborneodyssey.client.ClientBronzeManual::open);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, java.util.List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("item.forgeborneodyssey.bronze_manual.tooltip"));
    }
}
