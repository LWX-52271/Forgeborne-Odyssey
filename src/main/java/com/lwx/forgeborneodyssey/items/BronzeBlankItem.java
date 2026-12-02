package com.lwx.forgeborneodyssey.items;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import com.lwx.forgeborneodyssey.quality.AlloyMix;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 范铸出来的粗坯：从范里取出来时只是一块带着浇口的毛坯，还得上石砧冷锻定型。
 * 每块只能拿一件，比好样子之后敲八下成器；没比样子就敲，只会敲成一团回炉料。
 * 名字跟着配比走：纯铜铸出来的是红铜毛坯，加了锡才叫青铜毛坯。
 */
public class BronzeBlankItem extends Item {

    public BronzeBlankItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public Component getName(ItemStack stack) {
        // 没有配比的老档毛坯：给回原来的名字，别变成一片空白
        if (!AlloyMix.has(stack)) return super.getName(stack);
        String form = BronzeCasting.formOf(stack);
        // 比过范的毛坯把型式也写进名字里：红铜凿毛坯、青铜镞毛坯
        if (form != null) {
            return Component.translatable("item.forgeborneodyssey.bronze_blank.named",
                    Component.translatable(AlloyMix.blankMetalKey(AlloyMix.get(stack))),
                    Component.translatable(BronzeCasting.nameKey(form)));
        }
        return Component.translatable(AlloyMix.blankNameKey(AlloyMix.get(stack)));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.forgeborneodyssey.bronze_blank.tooltip")
                .withStyle(ChatFormatting.GRAY));
        String form = BronzeCasting.formOf(stack);
        if (form != null) {
            tooltip.add(Component.translatable("item.forgeborneodyssey.bronze_blank.form_line",
                    Component.translatable(BronzeCasting.nameKey(form)))
                    .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("item.forgeborneodyssey.bronze_blank.no_form")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
