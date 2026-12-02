package com.lwx.forgeborneodyssey.client.gui;

import com.lwx.forgeborneodyssey.client.ClientBlueprint;
import com.lwx.forgeborneodyssey.network.ModMessages;
import com.lwx.forgeborneodyssey.network.RequestStructureUnlocksPacket;
import com.lwx.forgeborneodyssey.world.structure.StructureDef;
import com.lwx.forgeborneodyssey.world.structure.StructurePlacement;
import com.lwx.forgeborneodyssey.world.structure.StructureUnlocks;
import com.lwx.forgeborneodyssey.world.structure.Structures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 营造图面板：左边是结构列表（目前只有夏朝竖窑），右边显示它的说明和用料。
 * 点一下卡片 → 闪一下、响一声，弹出确认框；确认后才关掉面板进入选点状态，准星上会出现绿/红的幽灵预览。
 */
public class StructurePanelScreen extends Screen {

    private static final int PANEL_W = 300;
    private static final int PANEL_H = 182;
    private static final int ROW_H = 32;
    private static final int LIST_W = 150;
    private static final int PAD = 8;

    private static final ResourceLocation TILE =
            new ResourceLocation("forgeborneodyssey", "textures/gui/panel_tile.png");

    private static final int FRAME = 0xFF3B2F23;
    private static final int FRAME_DARK = 0xFF1B150F;
    private static final int INNER_LINE = 0x66A98A5F;
    private static final int TITLE_BG = 0xFF2A2118;
    private static final int TEXT = 0xFFEFE4D0;

    private int left;
    private int top;
    private StructureDef hovered;
    private StructureDef picked;

    /** 刚点下的卡片：先闪一下、响一声，再弹确认框。 */
    private StructureDef pressed;
    private long pressedAt;
    private static final long PRESS_NANOS = 110_000_000L;

    /** 等确认的那条结构：确认了才进预览，免得手滑点了就直接开始选点。 */
    private StructureDef pending;
    private static final int DLG_W = 196;
    private static final int DLG_H = 78;
    private int dlgX;
    private int dlgY;
    private static final int BTN_W = 64;
    private static final int BTN_H = 18;
    private int mouseX;
    private int mouseY;
    private Button doneButton;

    public StructurePanelScreen() {
        super(Component.translatable("gui.forgeborneodyssey.structure_panel.title"));
        List<StructureDef> all = Structures.all();
        this.picked = all.isEmpty() ? null : all.get(0);
    }

    @Override
    protected void init() {
        super.init();
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        doneButton = addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(left + PANEL_W - 62, top + PANEL_H - 26, 54, 18)
                .build());

        dlgX = (width - DLG_W) / 2;
        dlgY = (height - DLG_H) / 2;
        doneButton.visible = pending == null;

        // 客户端看不到 advancement 进度；问服务端要一份解锁表，回执到了再重画
        ModMessages.CHANNEL.sendToServer(new RequestStructureUnlocksPacket());
    }

    // ------------------------------------------------------------------ drawing

    /** 把那张 32×32 的旧皮革纹理平铺进面板内部，再压一层暗色让文字吃得开。 */
    private void drawPanel(GuiGraphics g, int x, int y, int w, int h) {
        // 外投影
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0x50000000);
        // 双层边框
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
        // 压暗 + 内侧一圈高光，看起来有厚度
        g.fill(ix, iy, ix + iw, iy + ih, 0xA8120E0A);
        g.fill(ix, iy, ix + iw, iy + 1, INNER_LINE);
        g.fill(ix, iy, ix + 1, iy + ih, 0x33FFFFFF);
    }

    private void drawTitleBar(GuiGraphics g, int x, int y, int w) {
        int h = 20;
        g.fill(x + 2, y + 2, x + w - 2, y + 2 + h, TITLE_BG);
        g.fill(x + 2, y + 2 + h, x + w - 2, y + 3 + h, 0xFF6B4A2A);   // 下沿那道光
        g.fill(x + 2, y + 2, x + w - 2, y + 3, 0x22FFFFFF);
        String t = title.getString();
        g.drawString(font, t, x + 10, y + 8, 0xFFE8D9BF, false);
        // 右边挂个装饰性小菱形
        int cx = x + w - 14, cy = y + 12;
        g.fill(cx, cy - 1, cx + 3, cy + 2, 0xFF7A5230);
        g.fill(cx - 1, cy, cx + 4, cy + 1, 0xFF7A5230);
    }

    private void drawRow(GuiGraphics g, int x, int y, int w, int h, StructureDef def, boolean hot, boolean sel,
                         float flash, boolean locked) {
        int bg = locked ? 0x99100E0B : (sel ? 0xFF3A3225 : (hot ? 0xFF2C261D : 0x9915130F));
        g.fill(x, y, x + w, y + h, bg);
        if (sel && !locked) {
            g.fill(x, y, x + 3, y + h, 0xFFB07C3C);      // 左边那条重点色
        }
        if (flash > 0F && !locked) {
            // 按下去那一下：整张卡片蒙一层暖光，逐渐褪掉
            int a = (int) (Math.min(1F, flash) * 0x78);
            g.fill(x, y, x + w, y + h, (a << 24) | 0xE8C48A);
            g.fill(x, y, x + w, y + 1, (a << 24) | 0xFFEAC4);
        }
        g.fill(x, y, x + w, y + 1, 0x22FFFFFF);          // 上沿高光
        g.fill(x, y + h - 1, x + w, y + h, 0x55000000);  // 下沿阴影

        ItemStack icon = def.icon.get();
        g.renderItem(icon, x + 8, y + h / 2 - 8);
        g.renderItemDecorations(font, icon, x + 8, y + h / 2 - 8);
        if (locked) {
            // 没解锁的卡片连图标一起压灰，看一眼就知道点不动
            g.fill(x + 8, y + h / 2 - 8, x + 24, y + h / 2 + 8, 0xAA0E0C0A);
        }

        String name = Component.translatable(def.nameKey).getString();
        g.drawString(font, fit(name, w - 40), x + 30, y + 6,
                locked ? 0xFF6B655C : (sel ? 0xFFFFF3DC : TEXT), false);
        String size = Component.translatable("gui.forgeborneodyssey.structure_panel.size",
                def.sizeX, def.sizeY, def.sizeZ).getString();
        g.drawString(font, size, x + 30, y + 18, locked ? 0xFF5B564E : 0xFF9C9384, false);
        if (locked) {
            String tag = Component.translatable("gui.forgeborneodyssey.structure_panel.locked_short").getString();
            g.drawString(font, tag, x + w - 6 - font.width(tag), y + 18, 0xFF8A8172, false);
        }
    }

    /** 单行文本按像素宽度截断，超出的用省略号，绝不越界。 */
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

    /** 这张卡片解没解锁：客户端看不到进度，用服务端回传的解锁表。 */
    private boolean unlocked(StructureDef def) {
        return StructureUnlocks.clientUnlocked(def);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        renderBackground(g);
        drawPanel(g, left, top, PANEL_W, PANEL_H);
        drawTitleBar(g, left, top, PANEL_W);

        // ---- 左：结构列表
        int listX = left + PAD;
        int y = top + 26;
        hovered = null;
        long now = System.nanoTime();
        for (StructureDef def : Structures.all()) {
            boolean press = def == pressed;
            int ox = press ? 1 : 0;
            int oy = press ? 1 : 0;
            boolean hot = pending == null && !press && mouseX >= listX && mouseX <= listX + LIST_W
                    && mouseY >= y && mouseY <= y + ROW_H - 2;
            if (hot) {
                hovered = def;
            }
            float flash = press ? 1F - Math.min(1F, (now - pressedAt) / (float) PRESS_NANOS) : 0F;
            drawRow(g, listX + ox, y + oy, LIST_W, ROW_H - 2, def, hot, def == picked, flash, !unlocked(def));
            y += ROW_H;
        }
        // 列表和右栏之间一条竖隔线
        int divX = left + PAD + LIST_W + 6;
        g.fill(divX, top + 26, divX + 1, top + PANEL_H - PAD, 0x44FFFFFF);

        // ---- 右：说明 + 用料
        int px = divX + 8;
        int rightW = left + PANEL_W - PAD - px;
        StructureDef show = hovered != null ? hovered : picked;
        if (show != null) {
            boolean showLocked = !unlocked(show);
            int cy = top + 26;
            // 说明自动换行，最多 4 行
            List<FormattedCharSequence> lines = font.split(
                    Component.translatable(show.descKey), rightW);
            int maxLines = 4;
            for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
                FormattedCharSequence line = lines.get(i);
                g.drawString(font, line, px, cy, 0xFFBDB4A4, false);
                cy += 10;
            }
            cy += 6;

            g.drawString(font, Component.translatable("gui.forgeborneodyssey.structure_panel.cost")
                    .getString(), px, cy, 0xFFD9C9A8, false);
            cy += 12;

            boolean enough = this.minecraft != null && this.minecraft.player != null
                    && StructurePlacement.missing(this.minecraft.player, show).isEmpty();
            int colW = Math.max(46, rightW / 2);
            int col = 0;
            int rowX = px;
            for (ItemStack need : show.cost) {
                int itemX = rowX + col * colW;
                g.renderItem(need, itemX, cy - 1);
                g.renderItemDecorations(font, need, itemX, cy - 1);
                String cnt = "×" + need.getCount();
                g.drawString(font, cnt, itemX + 19, cy + 3,
                        showLocked ? 0xFF6B655C : (enough ? 0xFFB9CDA0 : 0xFFD98C7A), false);
                if (++col >= 2) {
                    col = 0;
                    cy += 18;
                }
            }
            if (col != 0) {
                cy += 18;
            }

            cy += 4;
            Component status = showLocked
                    ? Component.translatable("gui.forgeborneodyssey.structure_panel.locked")
                    : Component.translatable(enough
                            ? "gui.forgeborneodyssey.structure_panel.ready"
                            : "gui.forgeborneodyssey.structure_panel.lacking");
            g.drawString(font, fit(status.getString(), rightW), px, cy,
                    showLocked ? 0xFF8A8172 : (enough ? 0xFF9FD07A : 0xFFD98C7A), false);

            int hy = top + PANEL_H - PAD - 26;
            g.drawString(font, fit(Component.translatable(
                            "gui.forgeborneodyssey.structure_panel.hint").getString(), rightW),
                    px, hy, 0xFF8A8172, false);
        }

        if (pending != null) {
            drawConfirm(g);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    /** 确认框：就一句话，料够才弹，不够就留在面板上看红字。 */
    private void drawConfirm(GuiGraphics g) {
        // 面板里的物品画在 z=100，确认框得整体抬到更高一层才盖得住
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 300.0F);

        // 后面的面板先压暗，视线自然落到中间
        g.fill(left - 2, top - 2, left + PANEL_W + 2, top + PANEL_H + 2, 0x99000000);
        drawPanel(g, dlgX, dlgY, DLG_W, DLG_H);

        String ask = Component.translatable("gui.forgeborneodyssey.structure_panel.confirm_title",
                Component.translatable(pending.nameKey)).getString();
        g.drawString(font, fit(ask, DLG_W - 20), dlgX + 10, dlgY + 16, 0xFFFFF3DC, false);

        int by = dlgY + DLG_H - 8 - BTN_H;
        drawDialogButton(g, dialogCancelX(), by, Component.translatable("gui.cancel").getString(), false);
        drawDialogButton(g, dialogBuildX(), by,
                Component.translatable("gui.forgeborneodyssey.structure_panel.build").getString(), true);

        g.pose().popPose();
    }

    private int dialogCancelX() {
        return dlgX + DLG_W - 8 - BTN_W - 8 - BTN_W;
    }

    private int dialogBuildX() {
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

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (pending != null) {
            int by = dlgY + DLG_H - 8 - BTN_H;
            if (mouseY >= by && mouseY <= by + BTN_H) {
                if (mouseX >= dialogCancelX() && mouseX <= dialogCancelX() + BTN_W) {
                    playClick();
                    clearPending();
                    return true;
                }
                if (mouseX >= dialogBuildX() && mouseX <= dialogBuildX() + BTN_W) {
                    playClick();
                    commit();
                    return true;
                }
            }
            return true;
        }
        int listX = left + PAD;
        int y = top + 26;
        for (StructureDef def : Structures.all()) {
            if (mouseX >= listX && mouseX <= listX + LIST_W
                    && mouseY >= y && mouseY <= y + ROW_H - 2) {
                if (!unlocked(def)) {
                    // 灰着的卡片点了不响不应：别给假反馈
                    return true;
                }
                picked = def;
                pressed = def;
                pressedAt = System.nanoTime();
                playClick();
                return true;
            }
            y += ROW_H;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** 选结构的那一下：一声木牌似的轻响，比什么都没有强。 */
    private void playClick() {
        Minecraft mc = minecraft;
        if (mc != null && mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.get(), 0.55F, 1.15F);
        }
    }

    /** 卡片闪完：料齐就弹确认框，料不齐就留在面板上不动。 */
    @Override
    public void tick() {
        super.tick();
        if (pressed == null || System.nanoTime() - pressedAt < PRESS_NANOS) {
            return;
        }
        StructureDef def = pressed;
        pressed = null;
        if (minecraft == null || minecraft.player == null
                || !StructurePlacement.missing(minecraft.player, def).isEmpty()) {
            // 料不齐就留在面板上，右边那行红字已经说清楚了
            return;
        }
        openConfirm(def);
    }

    private void openConfirm(StructureDef def) {
        pending = def;
        picked = def;
        doneButton.visible = false;
    }

    private void clearPending() {
        pending = null;
        if (doneButton != null) {
            doneButton.visible = true;
        }
    }

    private void commit() {
        StructureDef def = pending;
        clearPending();
        if (def == null) {
            return;
        }
        ClientBlueprint.start(def);
        if (minecraft != null) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        // 开着确认框时 Esc 只关框、不退面板
        if (pending != null) {
            clearPending();
            return;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
