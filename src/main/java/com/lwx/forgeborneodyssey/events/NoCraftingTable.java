package com.lwx.forgeborneodyssey.events;

import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 原版合成台在这个模组里没有位置。
 *
 * <p>所有能合成的活都拆到徒手面板、石砧、木工墩、磨石那些地方去了，
 * 玩家要是还能掏出一张合成台往地上一摆，前面那些工序就全白绕了。
 * 所以合成台的物品和方块都还在注册表里（不动注册表，老存档不会炸），
 * 但放不下来、右键也打不开：抓到就挡回去，顺手说一句该去哪做。</p>
 */
@Mod.EventBusSubscriber(modid = "forgeborneodyssey", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NoCraftingTable {

    private NoCraftingTable() {
    }

    /** 拿在手上往地上摆：直接拒。 */
    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!event.getPlacedBlock().is(Blocks.CRAFTING_TABLE)) {
            return;
        }
        event.setCanceled(true);
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
            ActionBarGate.notify(player,
                    Component.translatable("message.forgeborneodyssey.no_crafting_table.place"));
        }
    }

    /** 世上已经有的合成台：右键只报一句，别开菜单。 */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        BlockState state = event.getLevel().getBlockState(event.getHitVec().getBlockPos());
        if (!state.is(Blocks.CRAFTING_TABLE)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!event.getLevel().isClientSide()) {
            ActionBarGate.notify(event.getEntity(),
                    Component.translatable("message.forgeborneodyssey.no_crafting_table.use"));
        }
    }
}