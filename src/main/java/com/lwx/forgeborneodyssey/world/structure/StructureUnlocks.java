package com.lwx.forgeborneodyssey.world.structure;

import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 结构的解锁判定。服务端看 advancement 做没做；客户端自己看不到进度，
 * 所以由服务端把「哪些解锁了」回传过来，面板拿 {@link #clientUnlocked} 判断灰/亮。
 */
public final class StructureUnlocks {

    private static final Set<String> CLIENT_UNLOCKED = new HashSet<>();
    private static boolean clientSynced;

    private StructureUnlocks() {
    }

    /** 服务端：这个结构的解锁进度做完了没有。没挂进度的算解锁。 */
    public static boolean isDone(ServerPlayer player, StructureDef def) {
        if (def.unlockAdvancement == null || def.unlockAdvancement.isEmpty()) {
            return true;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }
        Advancement adv = server.getAdvancements()
                .getAdvancement(new ResourceLocation(def.unlockAdvancement));
        return adv != null && player.getAdvancements().getOrStartProgress(adv).isDone();
    }

    /** 客户端：收到服务端回执。 */
    public static void acceptClient(List<String> unlockedIds) {
        CLIENT_UNLOCKED.clear();
        CLIENT_UNLOCKED.addAll(unlockedIds);
        clientSynced = true;
    }

    /** 客户端：这张卡片解没解锁。回执还没到时，挂进度的先按锁着画。 */
    public static boolean clientUnlocked(StructureDef def) {
        if (def.unlockAdvancement == null || def.unlockAdvancement.isEmpty()) {
            return true;
        }
        return clientSynced && CLIENT_UNLOCKED.contains(def.id);
    }
}
