package com.lwx.forgeborneodyssey.items;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** 母模上那行说明：型腔是什么器型。 */
public final class MoldFormLine {

    private MoldFormLine() {
    }

    public static Component describe(ItemStack stack) {
        String form = BronzeCasting.formOf(stack);
        if (form == null) {
            return Component.translatable("item.forgeborneodyssey.mold.blank").withStyle(ChatFormatting.DARK_GRAY);
        }
        return Component.translatable("item.forgeborneodyssey.mold.form",
                Component.translatable(BronzeCasting.nameKey(form))).withStyle(ChatFormatting.GOLD);
    }
}
