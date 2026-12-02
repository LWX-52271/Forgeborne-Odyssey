package com.lwx.forgeborneodyssey.events;

import com.lwx.forgeborneodyssey.quality.AlloyMix;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 青铜器的手感跟着成分走：硬的咬得动、打得重，脆的一使就崩。
 * <p>
 * 为什么挂在事件上而不是写死进 Tier：一件器物的配比在它还是铜水的时候就已经定下了，
 * Tier 是"这一类器物"的数，配比是"这一件"的数——只有 getMaxDamage(ItemStack) 和这些按玩家触发的
 * 事件才拿得到"这一件"。数值不给玩家看，只变成手感：快一点、重一点、偶尔崩一下。
 */
@Mod.EventBusSubscriber(modid = "forgeborneodyssey", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AlloyToolHandler {

    private AlloyToolHandler() {
    }

    /** 挥砍：硬度高一线，落下去就重一线。 */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof Player player)) return;
        if (player.level().isClientSide) return;
        ItemStack held = player.getMainHandItem();
        if (!AlloyMix.has(held) || !held.isDamageableItem()) return;
        float factor = AlloyMix.powerFactor(held);
        if (factor != 1.0F) event.setAmount(event.getAmount() * factor);
        // 一敲就裂的成色：使成一次就可能多崩一块口子
        AlloyMix.chipOnUse(held, player);
    }

    /**
     * 掘进：铜水配得硬，凿进石头就快；软塌塌的铅青铜，一凿下去只在石面上打滑。
     * 只放缩速度，不动挖掘等级——青铜到底只是石级器。
     */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        ItemStack held = event.getEntity().getMainHandItem();
        if (!AlloyMix.has(held) || !held.isDamageableItem()) return;
        float factor = AlloyMix.powerFactor(held);
        if (factor != 1.0F) event.setNewSpeed(event.getNewSpeed() * factor);
    }

    /** 凿下这一块也算"使成一回"：脆器每凿一块都可能多掉一点耐久。 */
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide()) return;
        Player player = event.getPlayer();
        if (player == null) return;
        AlloyMix.chipOnUse(player.getMainHandItem(), player);
    }

    /**
     * 悬停提示：带配比的器物一路看得出成色——成分、锋口、断口，脆的再加一句警告。
     * 锭、毛坯、陶范各有自己的说明；这里只管"已经成器"的那一件（有耐久的那类物品）。
     */
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!AlloyMix.has(stack)) return;
        int[] mix = AlloyMix.get(stack);
        if (stack.isDamageableItem()) {
            event.getToolTip().add(AlloyMix.composition(mix));
            Component purity = AlloyMix.purityText(stack);
            if (purity != null) event.getToolTip().add(purity);
            event.getToolTip().add(Component.translatable(AlloyMix.edgeKey(mix))
                    .withStyle(ChatFormatting.DARK_GRAY));
            event.getToolTip().add(Component.translatable(AlloyMix.fractureKey(mix))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        if (!AlloyMix.isBrittle(mix)) return;
        event.getToolTip().add(Component.translatable("tooltip.forgeborneodyssey.mix.brittle"));
    }
}
