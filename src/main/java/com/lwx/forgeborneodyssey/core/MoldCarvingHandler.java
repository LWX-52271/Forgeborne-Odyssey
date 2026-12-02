package com.lwx.forgeborneodyssey.core;

import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlock;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.menu.MoldCarvingMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

/**
 * 主手攥着范料、另一手空着，右键就开捏模的单子。
 * 客户端不接管，让原版把这次右键发到服务端，服务端开单并吃掉这次交互。
 */
@Mod.EventBusSubscriber(modid = ForgeborneOdyssey.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MoldCarvingHandler {

    private MoldCarvingHandler() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        // 陶轮自己吃范料：拿范料右键陶轮是把泥按上轮，不能被捏制面板截走。
        // 想看捏制面板就对着空气右键（RightClickItem 那条路照旧）。
        if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof PotteryWheelBlock) {
            return;
        }
        if (tryOpen(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (tryOpen(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    private static boolean tryOpen(Player player) {
        if (player == null || player.isSpectator()) return false;
        ItemStack main = player.getMainHandItem();
        if (!main.is(ModItems.MOLD_CLAY.get())) {
            return false;
        }
        // 两只手都得腾出来：另一只手空着，才捏得动
        if (!player.getOffhandItem().isEmpty()) {
            return false;
        }
        // 客户端放行，等服务端那一侧开单；两边都开会出现两个界面
        if (player.level().isClientSide) return false;
        if (player instanceof ServerPlayer serverPlayer) {
            // 翻开一面簿子的声，只给开单的人听
            serverPlayer.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.5F, 1.0F);
            NetworkHooks.openScreen(serverPlayer, new SimpleMenuProvider(
                    (windowId, inventory, p) -> new MoldCarvingMenu(windowId, inventory),
                    Component.translatable("container.forgeborneodyssey.mold_carving")));
        }
        return true;
    }
}
