package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlockEntity;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 陶轮的物品形态。
 *
 * <p>方块只有一个 {@code pottery_wheel}，但物品按木板分成十件（橡木、云杉……诡异），
 * 这样背包图标、名字与放下去转盘的木纹才对得上。物品名走
 * {@code item.forgeborneodyssey.pottery_wheel_<wood>}，方块自己的名字仍走
 * {@code block.forgeborneodyssey.pottery_wheel}。</p>
 *
 * <p>提示里点名「范料」：轮上的提示只说「要泥」，可游戏里没有叫「泥」的物品，
 * 不写清是哪一件，玩家只会拿原生黏土团干瞪眼。</p>
 */
public class PotteryWheelItem extends BlockItem {

    private final String woodName;

    public PotteryWheelItem(Block block, Properties properties, String woodName) {
        super(block, properties);
        this.woodName = woodName;
    }

    @Override
    public String getDescriptionId() {
        return "item.forgeborneodyssey.pottery_wheel_" + woodName;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        Component clay = new ItemStack(ModItems.MOLD_CLAY.get()).getHoverName();
        tooltip.add(Component.translatable("item.forgeborneodyssey.pottery_wheel.tooltip",
            clay, PotteryWheelBlockEntity.MAX_CLAY));
        if (Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("item.forgeborneodyssey.pottery_wheel.tooltip.detail",
                PotteryWheelBlockEntity.PULLS_NEEDED));
        }
    }
}
