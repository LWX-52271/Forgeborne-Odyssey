package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.quality.AlloyMix;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;
import java.util.List;

/**
 * 青铜锭：一种锭，一身配比。
 * <p>
 * 旧做法是把青铜分成"好青铜 / 脆青铜 / 铅青铜 / 砷铜"四种锭，可现实里匠人手里只有"这一炉"——
 * 锡多抓一把就脆一点，铅多掺一点就好铸一点，中间没有台阶。所以这里只留一种锭，
 * 配比记在锭自己身上，悬停时把铜锡铅砷各占多少、颜色、断口、铜水活不活一并报出来。
 * <p>
 * 报的是匠人能看见的东西（发赤发黄、断面细不细、铜水滞不滞），不报硬度韧性这类数字：
 * 数字是后人拿仪器量的，这一炉铜在作坊里只凭眼和手。
 */
public class BronzeIngotItem extends TooltipItem {

    public BronzeIngotItem(Properties properties, String tooltipKey) {
        super(properties, tooltipKey);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int[] mix = AlloyMix.get(stack);
        tooltip.add(AlloyMix.composition(mix));
        Component purity = AlloyMix.purityText(stack);
        if (purity != null) {
            // 配比与纯度是两本账：铜锡铅砷多少是一本，夹带多少铁硫又是另一本
            tooltip.add(purity);
        }
        tooltip.add(Component.translatable(AlloyMix.colourKey(mix)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(AlloyMix.fractureKey(mix)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(AlloyMix.castKey(mix)).withStyle(ChatFormatting.GRAY));
        String fume = AlloyMix.fumeKey(mix);
        if (fume != null) {
            // 砷味的提示要显眼一点：这是"别凑近闻"的一句话，不是风味文字
            tooltip.add(Component.translatable(fume).withStyle(ChatFormatting.DARK_GREEN));
        }
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
