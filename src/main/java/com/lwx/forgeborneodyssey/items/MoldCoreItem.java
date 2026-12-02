package com.lwx.forgeborneodyssey.items;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;
import java.util.List;

/**
 * 陶芯：烧硬了的内范，只能配同型式的外范。
 *
 * 芯与范同属一副，型式不对壁厚就错，所以说明里必须报出它能配哪一道范。
 */
public class MoldCoreItem extends TooltipItem {

    public MoldCoreItem(Properties properties, String tooltipKey) {
        super(properties, tooltipKey);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(MoldFormLine.describe(stack));
    }
}
