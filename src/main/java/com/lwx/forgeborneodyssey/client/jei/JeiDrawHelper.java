package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * JEI 配方页面的手绘元素。
 *
 * <p>各配方类别都用 {@code guiHelper.createBlankDrawable(W, H)}，背景、槽位、箭头全在这里画。
 * 配色照搬原版 GUI 面板：浅灰底板 #C6C6C6 + 一圈深描边 + 1px 立体倒角，槽位是原版那种
 * 凹陷格，箭头和文字用深灰。这样和 JEI 里原版工作台、熔炉的配方摆在一起不会一格浅一格深。</p>
 */
public final class JeiDrawHelper {

    /** 面板底：#C6C6C6，原版 GUI 标准底板色。 */
    private static final int PANEL = 0xFFC6C6C6;
    /** 面板最外圈描边。 */
    private static final int PANEL_OUTLINE = 0xFF555555;
    /** 面板内圈：上、左提亮，下、右压暗，做出 1px 立体倒角。 */
    private static final int PANEL_LIGHT = 0xFFFFFFFF;
    private static final int PANEL_SHADE = 0xFF8B8B8B;

    /** 槽位内底；上、左用深线，下、右用亮线，与原版物品槽一致。 */
    private static final int SLOT_FILL = 0xFF8B8B8B;
    private static final int SLOT_DARK = 0xFF373737;
    private static final int SLOT_LIGHT = 0xFFFFFFFF;

    /** 箭头：浅底上用深灰。 */
    private static final int ARROW = 0xFF5A5A5A;

    /** 文字配色：正文、次要、强调（工序/工具）、警示、信息。 */
    public static final int TEXT = 0xFF3F3F3F;
    public static final int TEXT_MUTED = 0xFF5A5A5A;
    public static final int TEXT_ACCENT = 0xFF7A5C00;
    public static final int TEXT_WARN = 0xFFAA2222;
    public static final int TEXT_INFO = 0xFF2255AA;
    /** 正向状态：已晾干、已完成之类。 */
    public static final int TEXT_GOOD = 0xFF2E7D32;

    private JeiDrawHelper() {}

    /** 画整块配方底板：外描边一圈，里面是浅灰面板加立体倒角。 */
    public static void drawRecipeBackground(GuiGraphics g, int width, int height) {
        g.fill(0, 0, width, height, PANEL_OUTLINE);
        g.fill(1, 1, width - 1, height - 1, PANEL);
        g.fill(1, 1, width - 1, 2, PANEL_LIGHT);
        g.fill(1, 1, 2, height - 1, PANEL_LIGHT);
        g.fill(1, height - 2, width - 1, height - 1, PANEL_SHADE);
        g.fill(width - 2, 1, width - 1, height - 1, PANEL_SHADE);
    }

    /** 画 18×18 的原版风格物品槽，(x, y) 是槽位左上角。 */
    public static void drawSlot(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, SLOT_DARK);
        g.fill(x + 1, y + 1, x + 17, y + 17, SLOT_FILL);
        g.fill(x + 1, y + 17, x + 17, y + 18, SLOT_LIGHT);
        g.fill(x + 17, y + 1, x + 18, y + 17, SLOT_LIGHT);
    }

    /**
     * 画一根右向箭头：(x, y) 是箭头区域左上角（y 对应槽位顶边），width 是总长。
     * 杆 3px 粗、箭头头部 5px 宽 10px 高，垂直居中在 18px 槽位上。
     */
    public static void drawArrow(GuiGraphics g, int x, int y, int width) {
        int headWidth = 5;
        int shaft = Math.max(4, width - headWidth);
        int cy = y + 8;

        g.fill(x, cy, x + shaft, cy + 3, ARROW);
        for (int i = 0; i < headWidth; i++) {
            int half = headWidth - i;
            g.fill(x + shaft + i, cy + 1 - half, x + shaft + i + 1, cy + 2 + half, ARROW);
        }
    }

    public static void drawTimeText(GuiGraphics g, String text, int x, int y) {
        g.drawString(Minecraft.getInstance().font, text, x, y, TEXT_MUTED, false);
    }

    /** 自由位置的单行文字。 */
    public static void drawText(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(Minecraft.getInstance().font, text, x, y, color, false);
    }

    /** 槽位下方的百分比、次数之类的次要说明，居中在 18px 槽位下面。 */
    public static void drawSlotLabel(GuiGraphics g, String text, int x, int y) {
        int tw = Minecraft.getInstance().font.width(text);
        g.drawString(Minecraft.getInstance().font, text, x + 9 - tw / 2, y - 10, TEXT_MUTED, false);
    }
}
