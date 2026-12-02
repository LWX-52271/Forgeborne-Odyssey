package com.lwx.forgeborneodyssey.client;

import com.lwx.forgeborneodyssey.client.gui.HandcraftScreen;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 背包里那块二格手搓格换成「手工活计」按钮。
 *
 * <p>能塞进两格的活全挪进徒手面板了，格子留着只是占地方，所以把它盖掉：
 * 糊一块和背包一样的底色，再画一个按钮，点一下直接摊开手。
 * 槽位本体改不了坐标（Slot 的 x/y 是 final），所以在被盖住的区域把点击吃掉，
 * 免得点到看不见的槽位。</p>
 */
@Mod.EventBusSubscriber(modid = ForgeborneOdyssey.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientInventoryAddon {

    private static final int GUI_W = 176;
    private static final int GUI_H = 166;
    /** 二格手搓格那块地方（相对背包左上角）。 */
    private static final int AREA_X = 88;
    private static final int AREA_Y = 16;
    private static final int AREA_W = 84;
    private static final int AREA_H = 40;
    private static final int BUTTON_W = 76;
    private static final int BUTTON_H = 20;
    /** 原版背包底色的灰。 */
    private static final int GUI_GREY = 0xFFC6C6C6;

    private static Button button;
    private static boolean pressed;

    private ClientInventoryAddon() {
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        button = null;
        pressed = false;
        if (!(event.getScreen() instanceof InventoryScreen screen)) {
            return;
        }
        if (recipeBookOpen(screen)) {
            // 配方书摊开时背包整体右移，这块先不盖，免得按钮压在别处
            return;
        }
        int left = (screen.width - GUI_W) / 2;
        int top = (screen.height - GUI_H) / 2;
        button = new Button.Builder(
                Component.translatable("button.forgeborneodyssey.handcraft"),
                b -> Minecraft.getInstance().setScreen(new HandcraftScreen()))
                .bounds(left + AREA_X + (AREA_W - BUTTON_W) / 2, top + AREA_Y + (AREA_H - BUTTON_H) / 2,
                        BUTTON_W, BUTTON_H)
                .build();
        event.addListener(button);
    }

    /** 盖掉的那块地方别再让槽位吃点击；按钮按下去要有个按下的样子。 */
    @SubscribeEvent
    public static void onMousePress(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!active(event.getScreen())) {
            return;
        }
        boolean onButton = button.isMouseOver(event.getMouseX(), event.getMouseY());
        if (onButton) {
            pressed = true;
            return;
        }
        if (inside((InventoryScreen) event.getScreen(), event.getMouseX(), event.getMouseY())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMouseRelease(ScreenEvent.MouseButtonReleased.Post event) {
        pressed = false;
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        if (!active(event.getScreen())) {
            return;
        }
        InventoryScreen screen = (InventoryScreen) event.getScreen();
        GuiGraphics g = event.getGuiGraphics();
        int left = (screen.width - GUI_W) / 2;
        int top = (screen.height - GUI_H) / 2;
        // 先糊掉原来那张槽位贴图，再把按钮画回去
        g.fill(left + AREA_X, top + AREA_Y, left + AREA_X + AREA_W, top + AREA_Y + AREA_H, GUI_GREY);

        int bx = button.getX();
        int by = button.getY();
        int bw = button.getWidth();
        int bh = button.getHeight();
        boolean hover = button.isHoveredOrFocused();
        boolean down = pressed && hover;
        int edge = down ? 0xFF2B2B2B : 0xFF373737;
        int mid = down ? 0xFF8B8B8B : (hover ? 0xFFB4B4B4 : 0xFF9E9E9E);
        int face = down ? 0xFFA6A6A6 : (hover ? 0xFFCDCDCD : 0xFFB8B8B8);
        g.fill(bx, by, bx + bw, by + bh, edge);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, mid);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 2, face);
        int push = down ? 1 : 0;
        g.drawCenteredString(screen.getMinecraft().font, button.getMessage().getString(),
                bx + bw / 2 + push, by + (bh - 8) / 2 + push,
                down ? 0xFF1A1A1A : 0xFF303030);
    }

    private static boolean active(Object screen) {
        return button != null && screen instanceof InventoryScreen inv && !recipeBookOpen(inv);
    }

    private static boolean recipeBookOpen(InventoryScreen screen) {
        return screen.getRecipeBookComponent() != null && screen.getRecipeBookComponent().isVisible();
    }

    private static boolean inside(InventoryScreen screen, double mx, double my) {
        int left = (screen.width - GUI_W) / 2;
        int top = (screen.height - GUI_H) / 2;
        return mx >= left + AREA_X && mx < left + AREA_X + AREA_W
                && my >= top + AREA_Y && my < top + AREA_Y + AREA_H;
    }
}