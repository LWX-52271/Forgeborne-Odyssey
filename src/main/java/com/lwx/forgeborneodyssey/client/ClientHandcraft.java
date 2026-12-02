package com.lwx.forgeborneodyssey.client;

import com.lwx.forgeborneodyssey.client.gui.HandcraftScreen;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * 徒手面板的客户端入口：按 V（可在按键设置里改）摊开手。
 *
 * <p>不像敲石面板要双手各持一块石头——徒手活本来就是空手做的，所以给一个按键，
 * 不挂在任何物品上。开着的界面里按 V 不会再叠一层。</p>
 */
@Mod.EventBusSubscriber(modid = ForgeborneOdyssey.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientHandcraft {

    private static KeyMapping key;

    private ClientHandcraft() {
    }

    public static KeyMapping getKey() {
        if (key == null) {
            key = new KeyMapping(
                    "key.forgeborneodyssey.handcraft",
                    KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_V,
                    "key.categories.forgeborneodyssey");
        }
        return key;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        // 无论开不开面板都要把点击吃干净，否则关掉面板后一按就弹
        boolean clicked = false;
        KeyMapping mapping = getKey();
        while (mapping.consumeClick()) {
            clicked = true;
        }
        if (!clicked) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.player.isSpectator()) {
            return;
        }
        mc.setScreen(new HandcraftScreen());
    }
}
