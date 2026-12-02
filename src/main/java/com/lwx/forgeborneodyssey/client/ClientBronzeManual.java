package com.lwx.forgeborneodyssey.client;

import com.lwx.forgeborneodyssey.client.gui.BronzeManualScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

/**
 * 铸铜谱的客户端入口：只做两件事——翻纸的一声响，然后把面板推上去。
 * <p>
 * 单独一个类是为了让物品类不碰客户端代码（服务端也要能加载 BronzeManualItem）。
 */
public final class ClientBronzeManual {

    private ClientBronzeManual() {
    }

    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            // 一片干木牍翻过来的脆响，比界面音效更像手里的东西
            mc.player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.55F, 1.05F);
        }
        mc.setScreen(new BronzeManualScreen());
    }
}
