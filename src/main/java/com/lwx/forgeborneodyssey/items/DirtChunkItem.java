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
 * 泥土块。挖泥土类方块掉下来的散土，按大小分三档。
 *
 * <p>重量不写死在这里：由 {@code ItemMassRegistry} 登记体积、
 * {@code MetalMaterial.DIRT} 提供密度算出，四块小的正好等于一块中的。</p>
 */
public class DirtChunkItem extends Item {

    public DirtChunkItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        double grams = QualityHelper.getWeightGrams(stack);
        if (grams > 0.0) {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.dirt_chunk.weight",
                    Component.literal(String.format("%.0f", grams))).withStyle(ChatFormatting.GRAY));
        }
    }
}
