package com.lwx.forgeborneodyssey.client;

import com.lwx.forgeborneodyssey.client.gui.KnappingScreen;
import net.minecraft.client.Minecraft;

/**
 * 敲石面板的客户端入口。物品类在通用侧通过 DistExecutor 调到这儿，
 * 免得把 Minecraft 客户端类拖进物品实现里。
 */
public final class ClientKnapping {

    private ClientKnapping() {
    }

    public static void openPanel() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.setScreen(new KnappingScreen());
        }
    }
}
