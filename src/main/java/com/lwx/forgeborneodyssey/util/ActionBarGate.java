package com.lwx.forgeborneodyssey.util;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 准星上方那一条（actionbar）只有一个位置：窑炉每秒刷新的状态行，
 * 会和自己的一次性提示（装窑、开关窑门、燃料不够……）抢同一条，
 * 两个文字来回闪、谁也看不清。
 * <p>
 * 这里做一道闸：任何一次性提示都经过 {@link #notify(Player, Component)} 发出去，
 * 并让该玩家在之后 {@link #SUPPRESS_TICKS} tick 内不再收到窑炉的状态行。
 * 状态行发送方只需先问 {@link #isMuted(Player)}。
 */
public final class ActionBarGate {

    /** 一次性提示发出后，状态行静默的时长（2.25 秒）。 */
    public static final int SUPPRESS_TICKS = 45;

    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    private ActionBarGate() {
    }

    /** 发一条一次性提示，并压住同样占 actionbar 的状态行。 */
    public static void notify(Player player, Component message) {
        player.displayClientMessage(message, true);
        UNTIL.put(player.getUUID(), player.level().getGameTime() + SUPPRESS_TICKS);
    }

    /** 该玩家的 actionbar 是否正被一条更重要的提示占用。 */
    public static boolean isMuted(Player player) {
        Long until = UNTIL.get(player.getUUID());
        if (until == null) {
            return false;
        }
        if (player.level().getGameTime() >= until) {
            UNTIL.remove(player.getUUID());
            return false;
        }
        return true;
    }

    /** 玩家退出时清掉计时，避免 UUID 表长期残留。 */
    public static void forget(Player player) {
        UNTIL.remove(player.getUUID());
    }
}
