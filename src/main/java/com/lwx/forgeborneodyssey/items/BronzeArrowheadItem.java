package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.quality.AlloyMix;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 青铜镞：小件也是范里浇出来的，红铜镞、锡青铜镞、砷铜镞各不一样——
 * 名字跟配比走，别让一炉砷铜浇的镞也叫"青铜镞"。
 */
public class BronzeArrowheadItem extends Item {

    public BronzeArrowheadItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        // 老档里没有配比标签的退回注册名
        if (!AlloyMix.has(stack)) return super.getName(stack);
        return AlloyMix.toolName(stack, BronzeCasting.FORM_ARROWHEAD);
    }
}
