package com.lwx.forgeborneodyssey.events;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 空手伐木惩罚。
 *
 * <p>原版不加斧头时，一处原木只要 3 秒（硬度 2.0、手速 1.0、每 tick 掉 1/60 进度），
 * 空手就能把整片林子砍光，石斧变成可选项。这里把「手上不是斧头」的原木/木头
 * 挖掘速度压到三成，一个原木约 10 秒，逼玩家先打片做斧头。</p>
 *
 * <p>斧头（含模组的石斧/铜斧/青铜斧，都继承 {@code AxeItem}）完全不受影响；
 * 倍率乘在 {@code getNewSpeed()} 上，负重/寒冷造成的挖掘疲劳也会被同样放大，
 * 不会出现「越累砍得越快」。</p>
 */
@Mod.EventBusSubscriber(modid = "forgeborneodyssey")
public final class LogBreakSpeedHandler {

    /** 拿的不是斧头时，原木/木头的挖掘速度倍率（0.3 → 一个原木约 10 秒）。 */
    private static final float HAND_FELLING_MULTIPLIER = 0.3F;

    private LogBreakSpeedHandler() {
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getEntity().isCreative()) {
            return;
        }
        BlockState state = event.getState();
        if (!state.is(BlockTags.LOGS)) {
            return;
        }
        ItemStack held = event.getEntity().getMainHandItem();
        // 斧头本来就有正确工具的倍率，不再叠加；其余工具（凿/锤等）按空手算。
        if (held.getItem() instanceof AxeItem) {
            return;
        }
        event.setNewSpeed(event.getNewSpeed() * HAND_FELLING_MULTIPLIER);
    }
}
