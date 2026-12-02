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
 * 母模／陶模：一块刻着型腔的板。刻好后晾干、入窑焙烧，就成了能翻外范的陶模。
 * <p>
 * 翻完外范，陶模还在手上——这时拿刮刀沿板面刮掉一层，剩下的就是<b>陶芯</b>：
 * 芯比模小一圈，小的那一圈正是器壁的厚度。史实里的芯就是这么来的，不是另捏一块。
 */
public class MoldMasterItem extends Item {

    public MoldMasterItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component named = BronzeCasting.named(stack, BronzeCasting.isFired(stack)
                ? "item.forgeborneodyssey.mold_master.named_fired"
                : "item.forgeborneodyssey.mold_master.named");
        return named != null ? named : super.getName(stack);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.forgeborneodyssey.mold_master.tooltip")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(MoldFormLine.describe(stack));
        if (BronzeCasting.isFired(stack)) {
            tooltip.add(Component.translatable("item.forgeborneodyssey.mold_master.fired")
                    .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable(com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity.isDried(stack)
                            ? "item.forgeborneodyssey.mold_master.dry"
                            : "item.forgeborneodyssey.mold_master.wet")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    /**
     * 刮芯：烧硬的陶模 + 副手刮刀 → 一副陶芯。模刮掉一层就废了，这是不可逆的。
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack master = player.getItemInHand(hand);
        ItemStack tool = player.getOffhandItem();

        if (!isScraper(tool)) {
            return InteractionResultHolder.pass(master);
        }
        String form = BronzeCasting.formOf(master);
        if (form == null) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.mold_master.no_form"), true);
            }
            return InteractionResultHolder.fail(master);
        }
        // 泥模一刮就散，得先烧成陶模
        if (!BronzeCasting.isFired(master)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.mold_master.not_fired"), true);
            }
            return InteractionResultHolder.fail(master);
        }
        // 实心件没有内腔，刮出来的芯无处可用，白废一块模
        if (!BronzeCasting.needsCore(form)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.mold_master.no_hollow",
                        Component.translatable(BronzeCasting.nameKey(form))), true);
            }
            return InteractionResultHolder.fail(master);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.success(master);
        }

        ItemStack core = new ItemStack(ModItems.MOLD_CORE.get());
        BronzeCasting.markForm(core, form);
        master.shrink(1);
        if (!player.getInventory().add(core)) {
            player.drop(core, false);
        }
        player.displayClientMessage(Component.translatable(
                "message.forgeborneodyssey.mold_master.scraped",
                Component.translatable(BronzeCasting.nameKey(form))), true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.5F, 1.1F);
        return InteractionResultHolder.success(master);
    }

    private static boolean isScraper(ItemStack stack) {
        return stack.is(ModItems.SCRAPER.get())
                || stack.is(ModItems.STONE_CHISEL.get())
                || stack.is(ModItems.BRONZE_CHISEL.get());
    }
}
