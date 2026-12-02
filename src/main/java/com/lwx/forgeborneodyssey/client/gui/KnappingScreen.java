package com.lwx.forgeborneodyssey.client.gui;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.network.KnapRequestPacket;
import com.lwx.forgeborneodyssey.network.ModMessages;
import com.lwx.forgeborneodyssey.util.Knapping;
import com.lwx.forgeborneodyssey.util.KnappingProficiency;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 敲石面板：双手各持一块地表圆石时右键打开。
 *
 * <p>上面五个页签：刀 / 铲 / 镰 / 矛 各一页，最后一页是石坯（斧 / 锛 / 铲 / 镰 四选一）。
 * 选中哪页就敲哪样；右下「开敲」按下后弹确认框，
 * 确认了才把请求发给服务端。成不成由服务端掷骰，面板不预判——所以点确认之后
 * 是"敲成了"还是"只剩几片碎燧石"，都在关掉面板之后由准星下方那行字告诉你。</p>
 *
 * <p>画风与营造图面板一致（同一张皮革纹理、同一套双层边框与确认框按钮），
 * 免得同一个模组里两种面板看着像两个模组的东西。</p>
 */
public class KnappingScreen extends Screen {

    private static final int PANEL_W = 276;
    private static final int PANEL_H = 200;
    private static final int PAD = 8;
    private static final int TAB_H = 24;
    private static final int TAB_GAP = 2;
    /** 石坯页里每行坯料占的高度。 */
    private static final int BLANK_ROW_H = 17;

    private static final ResourceLocation TILE =
            new ResourceLocation("forgeborneodyssey", "textures/gui/panel_tile.png");

    private static final int FRAME = 0xFF3B2F23;
    private static final int FRAME_DARK = 0xFF1B150F;
    private static final int INNER_LINE = 0x66A98A5F;
    private static final int TITLE_BG = 0xFF2A2118;
    private static final int TEXT = 0xFFEFE4D0;

    private static final int DLG_W = 208;
    private static final int DLG_H = 86;
    private static final int BTN_W = 64;
    private static final int BTN_H = 18;

    private int left;
    private int top;

    /** 当前页签：0 刀 / 1 铲 / 2 镰 / 3 矛 / 4 石坯，跟 {@link Knapping#toolItem(int)} 的前五页对应。 */
    private int tab;

    /** 石坯页里选中的是第几件坯（0..{@link Knapping#BLANK_COUNT}-1），只在 {@link Knapping#TAB_BLANK} 页有效。 */
    private int blank;

    /** 等确认的那一下：确认了才真正开敲。 */
    private boolean pending;
    /** 正在敲：确认之后要敲够 {@link #KNAP_TICKS} 次，不是一下出来。 */
    private boolean knapping;
    private int knapTicks;

    /** 一回合敲击持续多少 tick（20 tick = 1 秒）：30 tick ≈ 1.5 秒。 */
    private static final int KNAP_TICKS = 30;
    /** 每几 tick 响一声石碰石。 */
    private static final int HIT_INTERVAL = 4;
    private int dlgX;
    private int dlgY;
    private int mouseX;
    private int mouseY;

    private Button knapButton;
    private Button closeButton;

    public KnappingScreen() {
        super(Component.translatable("gui.forgeborneodyssey.knapping.title"));
    }

    @Override
    protected void init() {
        super.init();
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        dlgX = (width - DLG_W) / 2;
        dlgY = (height - DLG_H) / 2;

        int by = top + PANEL_H - 26;
        closeButton = addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(left + PANEL_W - PAD - 50, by, 50, BTN_H)
                .build());
        knapButton = addRenderableWidget(Button.builder(
                        Component.translatable("gui.forgeborneodyssey.knapping.start"),
                        b -> openConfirm())
                .bounds(left + PANEL_W - PAD - 50 - 6 - 54, by, 54, BTN_H)
                .build());

        refreshButtons();
    }

    private void refreshButtons() {
        boolean busy = pending || knapping;
        if (knapButton != null) {
            knapButton.visible = !busy;
        }
        if (closeButton != null) {
            closeButton.visible = !busy;
        }
    }

    // ------------------------------------------------------------------ drawing

    /** 与营造图面板同一套底：平铺皮革纹理 + 压暗 + 内侧高光。 */
    private void drawPanel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0x50000000);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, FRAME_DARK);
        g.fill(x, y, x + w, y + h, FRAME);

        int ix = x + 2, iy = y + 2, iw = w - 4, ih = h - 4;
        for (int ty = 0; ty < ih; ty += 32) {
            for (int tx = 0; tx < iw; tx += 32) {
                int tw = Math.min(32, iw - tx);
                int th = Math.min(32, ih - ty);
                g.blit(TILE, ix + tx, iy + ty, 0, 0, tw, th, 32, 32);
            }
        }
        g.fill(ix, iy, ix + iw, iy + ih, 0xA8120E0A);
        g.fill(ix, iy, ix + iw, iy + 1, INNER_LINE);
        g.fill(ix, iy, ix + 1, iy + ih, 0x33FFFFFF);
    }

    private void drawTitleBar(GuiGraphics g, int x, int y, int w) {
        int h = 20;
        g.fill(x + 2, y + 2, x + w - 2, y + 2 + h, TITLE_BG);
        g.fill(x + 2, y + 2 + h, x + w - 2, y + 3 + h, 0xFF6B4A2A);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, 0x22FFFFFF);
        g.drawString(font, title.getString(), x + 10, y + 8, 0xFFE8D9BF, false);
        int cx = x + w - 14, cy = y + 12;
        g.fill(cx, cy - 1, cx + 3, cy + 2, 0xFF7A5230);
        g.fill(cx - 1, cy, cx + 4, cy + 1, 0xFF7A5230);
    }

    private int tabX(int index) {
        int usable = PANEL_W - 2 * PAD - TAB_GAP * (Knapping.TAB_COUNT - 1);
        int w = usable / Knapping.TAB_COUNT;
        return left + PAD + index * (w + TAB_GAP);
    }

    private int tabY() {
        return top + 24;
    }

    private int tabWidth() {
        int usable = PANEL_W - 2 * PAD - TAB_GAP * (Knapping.TAB_COUNT - 1);
        return usable / Knapping.TAB_COUNT;
    }

    /** 页签上画哪件东西的图标：石坯页拿第一件坯（石斧坯）顶替。 */
    private ItemStack tabIcon(int index) {
        int tool = index == Knapping.TAB_BLANK ? Knapping.BLANK_FIRST : index;
        return new ItemStack(Knapping.toolItem(tool));
    }

    private Component tabLabel(int index) {
        if (index == Knapping.TAB_BLANK) {
            return Component.translatable("gui.forgeborneodyssey.knapping.tab.blank");
        }
        return Knapping.toolItem(index).getDescription();
    }

    /** 当前页签真正要敲的是哪一件：石坯页要先把选中的那行换算成具体坯料 id。 */
    private int selectedTool() {
        return tab == Knapping.TAB_BLANK ? Knapping.BLANK_FIRST + blank : tab;
    }

    /** 石坯四行的起始 y。 */
    private int blankRowsTop() {
        return tabY() + TAB_H + 8 + 12;
    }

    /** 画石坯页的四行坯料，返回画完之后的光标 y。 */
    private int drawBlankRows(GuiGraphics g, int x, int y, int w) {
        for (int i = 0; i < Knapping.BLANK_COUNT; i++) {
            int ry = y + i * BLANK_ROW_H;
            boolean sel = i == blank;
            if (sel) {
                g.fill(x - 2, ry - 1, x + w, ry + BLANK_ROW_H - 1, 0x66B07C3C);
                g.fill(x - 2, ry - 1, x - 1, ry + BLANK_ROW_H - 1, 0xFFB07C3C);
            }
            ItemStack icon = tabIconOf(Knapping.BLANK_FIRST + i);
            g.renderItem(icon, x, ry);
            g.renderItemDecorations(font, icon, x, ry);
            String name = Knapping.toolItem(Knapping.BLANK_FIRST + i).getDescription().getString();
            g.drawString(font, fit(name, w - 22), x + 20, ry + 4, sel ? 0xFFFFF3DC : 0xFFC8BCA4, false);
        }
        return y + Knapping.BLANK_COUNT * BLANK_ROW_H;
    }

    private ItemStack tabIconOf(int tool) {
        return new ItemStack(Knapping.toolItem(tool));
    }

    private void drawTabs(GuiGraphics g) {
        int ty = tabY();
        int tw = tabWidth();
        for (int i = 0; i < Knapping.TAB_COUNT; i++) {
            int x = tabX(i);
            boolean sel = i == tab;
            boolean hot = !pending && mouseX >= x && mouseX <= x + tw
                    && mouseY >= ty && mouseY <= ty + TAB_H;
            int bg = sel ? 0xFF3A3225 : (hot ? 0xFF2C261D : 0x9915130F);
            g.fill(x, ty, x + tw, ty + TAB_H, bg);
            g.fill(x, ty, x + tw, ty + 1, 0x22FFFFFF);
            if (sel) {
                g.fill(x, ty + TAB_H - 2, x + tw, ty + TAB_H, 0xFFB07C3C);
            }

            ItemStack icon = tabIcon(i);
            g.renderItem(icon, x + 4, ty + 4);
            g.renderItemDecorations(font, icon, x + 4, ty + 4);

            String name = tabLabel(i).getString();
            String shown = fit(name, tw - 24);
            g.drawString(font, shown, x + 22, ty + 8, sel ? 0xFFFFF3DC : 0xFFC8BCA4, false);
        }
    }

    private void drawBody(GuiGraphics g) {
        int bx = left + PAD + 4;
        int by = tabY() + TAB_H + 8;
        int bw = PANEL_W - 2 * PAD - 12;
        int cy;

        if (tab == Knapping.TAB_BLANK) {
            // 石坯页：不摆大图，四件坯排成一列，点哪行就敲哪件
            g.drawString(font, fit(Component.translatable(
                    "gui.forgeborneodyssey.knapping.blank_hint").getString(), bw), bx, by, 0xFFBDB4A4, false);
            cy = drawBlankRows(g, bx, blankRowsTop(), bw);
        } else {
            Item item = Knapping.toolItem(tab);
            ItemStack icon = new ItemStack(item);

            g.renderItem(icon, bx, by);
            g.renderItemDecorations(font, icon, bx, by);
            g.drawString(font, fit(item.getDescription().getString(), bw - 24), bx + 22, by + 4,
                    0xFFFFF3DC, false);

            cy = by + 24;
            List<FormattedCharSequence> desc = font.split(
                    Component.translatable("gui.forgeborneodyssey.knapping.desc." + Knapping.TAB_KEYS[tab]), bw);
            for (int i = 0; i < Math.min(desc.size(), 3); i++) {
                g.drawString(font, desc.get(i), bx, cy, 0xFFBDB4A4, false);
                cy += 10;
            }

            cy += 8;
        }

        int pct = minecraft != null && minecraft.player != null
                ? Math.round(KnappingProficiency.getToolChance(minecraft.player) * 100.0F) : 0;
        g.drawString(font, fit(Component.translatable("gui.forgeborneodyssey.knapping.chance", pct).getString(), bw),
                bx, cy, 0xFFB9CDA0, false);
        cy += 12;

        ItemStack stone = new ItemStack(ModItems.SURFACE_COBBLESTONE_BLOCK_ITEM.get());
        g.renderItem(stone, bx, cy - 2);
        g.drawString(font, fit(Component.translatable("gui.forgeborneodyssey.knapping.cost").getString(), bw - 20),
                bx + 20, cy, 0xFFD9C9A8, false);
        cy += 14;

        g.drawString(font, fit(Component.translatable("gui.forgeborneodyssey.knapping.fail").getString(), bw),
                bx, cy, 0xFF8A8172, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        renderBackground(g);
        drawPanel(g, left, top, PANEL_W, PANEL_H);
        drawTitleBar(g, left, top, PANEL_W);
        drawTabs(g);
        drawBody(g);
        if (pending) {
            drawConfirm(g);
        }
        if (knapping) {
            drawKnapProgress(g);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawConfirm(GuiGraphics g) {
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 300.0F);

        g.fill(left - 2, top - 2, left + PANEL_W + 2, top + PANEL_H + 2, 0x99000000);
        drawPanel(g, dlgX, dlgY, DLG_W, DLG_H);

        String ask = Component.translatable("gui.forgeborneodyssey.knapping.confirm_title",
                Knapping.toolItem(selectedTool()).getDescription()).getString();
        g.drawString(font, fit(ask, DLG_W - 20), dlgX + 10, dlgY + 14, 0xFFFFF3DC, false);

        List<FormattedCharSequence> body = font.split(
                Component.translatable("gui.forgeborneodyssey.knapping.confirm_body"), DLG_W - 20);
        int by = dlgY + 28;
        for (int i = 0; i < Math.min(body.size(), 2); i++) {
            g.drawString(font, body.get(i), dlgX + 10, by, 0xFFBDB4A4, false);
            by += 10;
        }

        int btnY = dlgY + DLG_H - 8 - BTN_H;
        drawDialogButton(g, dialogCancelX(), btnY, Component.translatable("gui.cancel").getString(), false);
        drawDialogButton(g, dialogConfirmX(), btnY,
                Component.translatable("gui.forgeborneodyssey.knapping.confirm_yes").getString(), true);

        g.pose().popPose();
    }

    private int dialogCancelX() {
        return dlgX + DLG_W - 8 - BTN_W - 8 - BTN_W;
    }

    private int dialogConfirmX() {
        return dlgX + DLG_W - 8 - BTN_W;
    }

    private void drawDialogButton(GuiGraphics g, int x, int y, String label, boolean primary) {
        boolean hot = mouseX >= x && mouseX <= x + BTN_W && mouseY >= y && mouseY <= y + BTN_H;
        int fill = primary ? (hot ? 0xFF6E5233 : 0xFF5A4327) : (hot ? 0xFF51402E : 0xFF3A2E22);
        g.fill(x, y, x + BTN_W, y + BTN_H, 0xFF1B150F);
        g.fill(x + 1, y + 1, x + BTN_W - 1, y + BTN_H - 1, fill);
        if (hot) {
            g.fill(x + 1, y + 1, x + BTN_W - 1, y + 2, 0x66FFE9C0);
        }
        int tx = x + (BTN_W - font.width(label)) / 2;
        g.drawString(font, label, tx, y + (BTN_H - 8) / 2, hot ? 0xFFFFF3DC : 0xFFE0D2B8, false);
    }

    private void drawKnapProgress(GuiGraphics g) {
        int bw = PANEL_W - 2 * PAD - 48;
        int bx = left + PAD + 24;
        int by = top + PANEL_H - 58;
        float t = Math.min(1.0F, (float) knapTicks / (float) KNAP_TICKS);

        // 先压一层底把正文盖掉，否则文字会和进度条叠在一起
        g.fill(bx - 10, by - 24, bx + bw + 10, by + 16, 0xF018130E);
        g.fill(bx - 10, by - 24, bx + bw + 10, by - 23, 0x33A98A5F);

        g.fill(bx - 1, by - 1, bx + bw + 1, by + 11, FRAME_DARK);
        g.fill(bx, by, bx + bw, by + 10, 0xFF2A2118);
        int fw = (int) (bw * t);
        if (fw > 0) {
            g.fill(bx, by, bx + fw, by + 10, 0xFFB07C3C);
            g.fill(bx, by, bx + fw, by + 1, 0x55FFF3DC);
        }

        String label = Component.translatable("gui.forgeborneodyssey.knapping.working").getString();
        g.drawString(font, label, bx + (bw - font.width(label)) / 2, by - 13, 0xFFE0D2B8, false);
    }

    /** 石碰石：音高每下都略偏，听着才像在修片，不像机器重复点击。 */
    private void playHit() {
        Minecraft mc = minecraft;
        if (mc != null && mc.player != null) {
            float pitch = 0.82F + mc.player.getRandom().nextFloat() * 0.34F;
            mc.player.playSound(SoundEvents.STONE_HIT, 0.65F, pitch);
        }
    }

    /** 确认之后开始敲：进度条走满才把请求发给服务端。 */
    private void startKnapping() {
        pending = false;
        knapping = true;
        knapTicks = 0;
        playHit();
        refreshButtons();
    }

    @Override
    public void tick() {
        super.tick();
        if (!knapping) {
            return;
        }
        knapTicks++;
        if (knapTicks % HIT_INTERVAL == 0) {
            playHit();
        }
        if (knapTicks >= KNAP_TICKS) {
            knapping = false;
            refreshButtons();
            commit();
        }
    }

    /** 单行文本按像素宽度截断，超出的用省略号。 */
    private String fit(String s, int width) {
        if (font.width(s) <= width) {
            return s;
        }
        String ell = "…";
        int ellW = font.width(ell);
        StringBuilder sb = new StringBuilder();
        int acc = 0;
        for (int i = 0; i < s.length(); i++) {
            int cw = font.width(String.valueOf(s.charAt(i)));
            if (acc + cw + ellW > width) {
                break;
            }
            sb.append(s.charAt(i));
            acc += cw;
        }
        return sb + ell;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (knapping) {
            return true;
        }
        if (pending) {
            int btnY = dlgY + DLG_H - 8 - BTN_H;
            if (mouseY >= btnY && mouseY <= btnY + BTN_H) {
                if (mouseX >= dialogCancelX() && mouseX <= dialogCancelX() + BTN_W) {
                    playClick();
                    clearPending();
                    return true;
                }
                if (mouseX >= dialogConfirmX() && mouseX <= dialogConfirmX() + BTN_W) {
                    playClick();
                    startKnapping();
                    return true;
                }
            }
            return true;
        }

        int ty = tabY();
        int tw = tabWidth();
        for (int i = 0; i < Knapping.TAB_COUNT; i++) {
            int x = tabX(i);
            if (mouseX >= x && mouseX <= x + tw && mouseY >= ty && mouseY <= ty + TAB_H) {
                if (i != tab) {
                    tab = i;
                    playClick();
                }
                return true;
            }
        }

        if (tab == Knapping.TAB_BLANK) {
            int rowTop = blankRowsTop();
            for (int i = 0; i < Knapping.BLANK_COUNT; i++) {
                int ry = rowTop + i * BLANK_ROW_H;
                if (mouseX >= left + PAD + 4 && mouseX <= left + PANEL_W - PAD - 8
                        && mouseY >= ry - 1 && mouseY < ry + BLANK_ROW_H - 1) {
                    if (i != blank) {
                        blank = i;
                        playClick();
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void playClick() {
        Minecraft mc = minecraft;
        if (mc != null && mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.get(), 0.55F, 1.15F);
        }
    }

    private void openConfirm() {
        pending = true;
        refreshButtons();
    }

    private void clearPending() {
        pending = false;
        refreshButtons();
    }

    /** 确认开敲：交给服务端掷骰，然后关掉面板看结果。 */
    private void commit() {
        int toolId = selectedTool();
        clearPending();
        ModMessages.CHANNEL.sendToServer(new KnapRequestPacket(toolId));
        if (minecraft != null) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        // 开着确认框时 Esc 只关框、不退面板
        if (pending) {
            clearPending();
            return;
        }
        // 敲到一半按 Esc = 停手，两块石头没扣（请求还没发出去）
        if (knapping) {
            knapping = false;
            knapTicks = 0;
            refreshButtons();
            return;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
