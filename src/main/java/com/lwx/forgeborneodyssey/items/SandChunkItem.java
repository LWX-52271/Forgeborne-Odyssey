package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.quality.QualityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;
import java.util.List;

/**
 * 沙堆。挖沙子掉下来的散沙，做法与 {@link DirtChunkItem} 相同：
 * 质量由体积 × 沙密度算出，四小撮等于一撮。
 */
public class SandChunkItem extends Item {

    public SandChunkItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        double grams = QualityHelper.getWeightGrams(stack);
        if (grams > 0.0) {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.sand_chunk.weight",
                    Component.literal(String.format("%.0f", grams))).withStyle(ChatFormatting.GRAY));
        }
    }
}
