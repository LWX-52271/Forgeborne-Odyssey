package com.lwx.forgeborneodyssey.items;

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
 * 湿泥片：趁湿把陶模整个包起来，得到「裹泥陶模」这件整体。
 * 湿的时候泥片还拿不下来，得先上晾晒架阴干，泥片定了形才能拆。
 */
public class WetMudSheetItem extends Item {

    public WetMudSheetItem(Properties properties, String tooltipKey) {
        super(properties);
        this.tooltipKey = tooltipKey;
    }

    private final String tooltipKey;

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack sheet = player.getItemInHand(hand);
        ItemStack mold = player.getOffhandItem();

        // 副手没拿陶模：安安静静什么也不做，泥片还能拿去干别的
        if (!mold.is(ModItems.MOLD_MASTER.get())) {
            return InteractionResultHolder.pass(sheet);
        }

        String form = BronzeCasting.formOf(mold);
        if (form == null && !level.isClientSide) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.wet_mud_sheet.no_form"), true);
            return InteractionResultHolder.fail(sheet);
        }
        if (!BronzeCasting.isFired(mold)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.wet_mud_sheet.not_fired",
                        Component.translatable(BronzeCasting.nameKey(form))), true);
            }
            return InteractionResultHolder.fail(sheet);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.success(sheet);
        }

        ItemStack wrapped = new ItemStack(ModItems.WRAPPED_MOLD.get());
        BronzeCasting.markForm(wrapped, form);
        if (!player.getInventory().add(wrapped)) {
            player.drop(wrapped, false);
        }
        if (!player.getAbilities().instabuild) {
            sheet.shrink(1);
            // 陶模被泥片整个裹进去，得等拆开才还回来
            mold.shrink(1);
        }
        player.displayClientMessage(Component.translatable(
                "message.forgeborneodyssey.wet_mud_sheet.made",
                Component.translatable(BronzeCasting.nameKey(form))), true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F, 0.85F);
        return InteractionResultHolder.success(sheet);
    }
}
