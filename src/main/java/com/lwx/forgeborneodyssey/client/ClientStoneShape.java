package com.lwx.forgeborneodyssey.client;

import com.lwx.forgeborneodyssey.client.gui.StoneShapeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * 石作面板的客户端入口。方块类在通用侧通过 DistExecutor 调到这儿，
 * 免得把 Minecraft 客户端类拖进方块实现里。
 */
public final class ClientStoneShape {

    private ClientStoneShape() {
    }

    public static void open(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null) {
            mc.setScreen(new StoneShapeScreen(pos));
        }
    }
}
