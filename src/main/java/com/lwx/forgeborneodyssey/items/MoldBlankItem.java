package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 外范生坯：从陶模上翻下、沿中线切开的两片泥范之一，带型式与块号。
 * <p>
 * 顺序是硬的：切开（半干）→ 副手拿凿子修榫卯 → 晾干 → 入窑烧成陶范。
 * 干透了再下凿会崩，所以修边这一步必须赶在半干时做。
 */
public class MoldBlankItem extends Item {

    public MoldBlankItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component named = BronzeCasting.named(stack, "item.forgeborneodyssey.mold_blank.named");
        if (named == null) {
            return super.getName(stack);
        }
        int part = BronzeCasting.partOf(stack);
        // 切开的片子要把块号带上，不然一背包一模一样的片子分不出哪半
        if (part > 0) {
            return Component.translatable("item.forgeborneodyssey.mold_blank.part", named, part);
        }
        return named;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.forgeborneodyssey.mold_blank.tooltip")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(MoldFormLine.describe(stack));
        int part = BronzeCasting.partOf(stack);
        if (part > 0) {
            tooltip.add(Component.translatable("item.forgeborneodyssey.mold_blank.part_line", part)
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable(BronzeCasting.isFitted(stack)
                        ? "item.forgeborneodyssey.mold_blank.fitted"
                        : "item.forgeborneodyssey.mold_blank.unfitted")
                .withStyle(BronzeCasting.isFitted(stack) ? ChatFormatting.DARK_GREEN : ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack blank = player.getItemInHand(hand);
        ItemStack offhand = player.getOffhandItem();

        if (!isChisel(offhand)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.mold_blank.need_chisel"), true);
            }
            return InteractionResultHolder.fail(blank);
        }
        if (BronzeCasting.isFitted(blank)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.mold_blank.already"), true);
            }
            return InteractionResultHolder.fail(blank);
        }
        // 干透的片子一凿就崩：修边只能在半干时做
        if (DryingRackBlockEntity.isDried(blank)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.mold_blank.too_dry"), true);
            }
            return InteractionResultHolder.fail(blank);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.success(blank);
        }

        BronzeCasting.markFitted(blank);
        player.displayClientMessage(Component.translatable(
                "message.forgeborneodyssey.mold_blank.fitted"), true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.STONE_HIT, SoundSource.PLAYERS, 0.4F, 1.6F);
        return InteractionResultHolder.success(blank);
    }

    private static boolean isChisel(ItemStack stack) {
        return stack.is(ModItems.STONE_CHISEL.get()) || stack.is(ModItems.BRONZE_CHISEL.get());
    }
}
