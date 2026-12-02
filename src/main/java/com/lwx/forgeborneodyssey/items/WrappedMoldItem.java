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
 * 裹泥陶模：湿泥片整个裹在陶模外面，这时候泥片还取不下来。
 * 先上晾晒架「晾到半干」——收掉一部分水、还有点塑性，挺得住也切得动（皮革硬）。
 * 半干后拿刀沿中线切开，得到两片外范生坯，陶模还回原样；全干就脆了，一刀就碎。
 */
public class WrappedMoldItem extends Item {

    public WrappedMoldItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component named = BronzeCasting.named(stack, "item.forgeborneodyssey.wrapped_mold.named");
        return named != null ? named : super.getName(stack);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(DryingRackBlockEntity.isDried(stack)
                        ? "item.forgeborneodyssey.wrapped_mold.dry"
                        : "item.forgeborneodyssey.wrapped_mold.wet")
                .withStyle(DryingRackBlockEntity.isDried(stack) ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        tooltip.add(MoldFormLine.describe(stack));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack wrapped = player.getItemInHand(hand);
        String form = BronzeCasting.formOf(wrapped);

        if (form == null) {
            return InteractionResultHolder.pass(wrapped);
        }
        if (!DryingRackBlockEntity.isDried(wrapped)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.wrapped_mold.not_dried"), true);
            }
            return InteractionResultHolder.fail(wrapped);
        }
        // 得拿刀切：泥片贴死在模上，徒手揭不下来
        ItemStack offhand = player.getOffhandItem();
        if (!isKnife(offhand)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.wrapped_mold.need_knife"), true);
            }
            return InteractionResultHolder.fail(wrapped);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.success(wrapped);
        }

        // 沿中线切成两半：两片各自带块号，合范时要按号配对
        int pieces = BronzeCasting.piecesFor(form);
        for (int i = 1; i <= pieces; i++) {
            ItemStack blank = new ItemStack(ModItems.MOLD_BLANK.get());
            BronzeCasting.markForm(blank, form);
            BronzeCasting.markPart(blank, i);
            if (!player.getInventory().add(blank)) {
                player.drop(blank, false);
            }
        }
        // 陶模被泥片包了这么久，擦干净还能再翻下一副
        ItemStack master = new ItemStack(ModItems.MOLD_MASTER.get());
        BronzeCasting.markForm(master, form);
        BronzeCasting.markFired(master);
        DryingRackBlockEntity.setDried(master);
        if (!player.getInventory().add(master)) {
            player.drop(master, false);
        }
        if (!player.getAbilities().instabuild) {
            wrapped.shrink(1);
        }
        player.displayClientMessage(Component.translatable(
                "message.forgeborneodyssey.wrapped_mold.cut", pieces,
                Component.translatable(BronzeCasting.nameKey(form))), true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.6F, 0.9F);
        return InteractionResultHolder.success(wrapped);
    }

    private static boolean isKnife(ItemStack stack) {
        return stack.is(ModItems.FLINT_KNIFE.get())
                || stack.is(ModItems.CRUDE_FLINT_KNIFE.get())
                || stack.is(ModItems.BRONZE_KNIFE.get());
    }
}
