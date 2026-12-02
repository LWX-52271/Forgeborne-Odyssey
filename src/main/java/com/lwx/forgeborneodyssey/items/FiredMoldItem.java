package com.lwx.forgeborneodyssey.items;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 陶范：外范生坯修好榫卯、晾干、入窑烧硬之后的那一片。
 * <p>
 * 它才是真正浇铜水的东西——型腔由两片合起来围成，一左一右按块号咬合。
 * 合范要到合成台做：两片 + 一坨草拌泥 + 一道绑扎料，接缝靠泥和筋咬住（见 MoldJoiningRecipe）。
 * 陶模只是母模，翻完范就没它的事。陶范浇一次就崩，拆范时连同铸件一起砸开。
 */
public class FiredMoldItem extends Item {

    public FiredMoldItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component named = BronzeCasting.named(stack, "item.forgeborneodyssey.fired_mold.named");
        if (named == null) {
            return super.getName(stack);
        }
        int part = BronzeCasting.partOf(stack);
        if (part >= 0) {
            return Component.translatable("item.forgeborneodyssey.fired_mold.part", named, part + 1);
        }
        return named;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.forgeborneodyssey.fired_mold.tooltip")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(MoldFormLine.describe(stack));
        int part = BronzeCasting.partOf(stack);
        if (part >= 0) {
            tooltip.add(Component.translatable("item.forgeborneodyssey.fired_mold.part_line", part + 1)
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
