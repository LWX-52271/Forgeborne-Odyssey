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
 * 黄土块。挖黄土掉下来的散粉砂，按大小分三档。
 *
 * <p>与 {@link DirtChunkItem}、{@link SandChunkItem} 同构：重量由 {@code ItemMassRegistry}
 * 登记的体积 × {@code MetalMaterial.LOESS} 的密度（1.35 g/cm³）算出，
 * 四块小的正好等于一块中的。黄土比土松（1.20）、比沙细（1.60），密度取中间。</p>
 */
public class LoessChunkItem extends Item {

    public LoessChunkItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        double grams = QualityHelper.getWeightGrams(stack);
        if (grams > 0.0) {
            tooltip.add(Component.translatable("tooltip.forgeborneodyssey.loess_chunk.weight",
                    Component.literal(String.format("%.0f", grams))).withStyle(ChatFormatting.GRAY));
        }
    }
}
