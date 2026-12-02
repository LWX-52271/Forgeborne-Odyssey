package com.lwx.forgeborneodyssey.client.gui;

import com.google.common.collect.Multimap;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
import com.lwx.forgeborneodyssey.quality.AlloyMix;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * 铸铜谱面板，分两页：一页只讲配比，一页只讲这一炉浇出来的器。
 * <p>
 * 一页一件事是有意的——同一页里既列配比又列耐久伤害，字就挤成一片，翻着找不着。
 * 数字一个都没写死在界面里：器名走 {@link AlloyMix#toolName}，耐久走器物自己的
 * getMaxDamage(stack)，伤害与攻速走属性表，改平衡不必回来改界面。
 */
public class BronzeManualScreen extends Screen {

    private static final int PANEL_W = 300;
    private static final int PANEL_H = 208;
    private static final int PAD = 8;
    /** 面板内可写的宽度：行里所有右对齐的列都对着它收边。 */
    private static final int CW = PANEL_W - PAD * 2;

    private static final ResourceLocation TILE =
            new ResourceLocation("forgeborneodyssey", "textures/gui/panel_tile.png");

    private static final int FRAME = 0xFF3B2F23;
    private static final int FRAME_DARK = 0xFF1B150F;
    private static final int INNER_LINE = 0x66A98A5F;
    private static final int TITLE_BG = 0xFF2A2118;
    private static final int ACCENT = 0xFFB07C3C;
    private static final int TEXT = 0xFFEFE4D0;
    private static final int DIM = 0xFF9C9384;
    private static final int FAINT = 0xFF8A8172;
    private static final int WARN = 0xFFD98C7A;
    private static final int GOOD = 0xFFB9CDA0;

    /** 谱上列的几炉：铜、锡、铅、砷按千分比记，跟炉里那本账同一个口径。 */
    private static final String[] SPEC_KEYS = {"red", "tin5", "tin10", "tin15", "leaded", "arsenical"};

    private static final int[][] SPEC_MIXES = {
            {1000, 0, 0, 0},      // 红铜：不掺锡
            {950, 50, 0, 0},      // 半成锡
            {900, 100, 0, 0},     // 一成锡：韧头最好
            {850, 150, 0, 0},     // 一成五锡：开始一敲就裂
            {800, 100, 100, 0},   // 铅锡青铜：好浇，器软
            {970, 0, 0, 30}       // 砷铜：硬，冒蒜味
    };

    /** 谱的后半页：一炉水能浇成哪几件器。 */
    private static final String[] FORMS = {
            BronzeCasting.FORM_CHISEL,
            BronzeCasting.FORM_KNIFE,
            BronzeCasting.FORM_ARROWHEAD,
            BronzeCasting.FORM_AWL,
            BronzeCasting.FORM_AXE
    };

    private static final int ROW_H = 24;
    private static final int FORM_ROW_H = 28;
    private static final int ICON_W = 16;
    /** 三页：配比 / 器 / 料；页签之间的空隙。 */
    private static final int TABS = 3;
    private static final int TAB_GAP = 8;
    private static final int FEED_ROW_H = 28;
    /** 料页每行的元素（拼 tooltip.forgeborneodyssey.element.*）与右侧折算说法。 */
    private static final String[] FEED_ELEMENTS = {"copper", "tin", "tin", "lead", "arsenic"};
    private static final String[] FEED_NOTES = {
            "gui.forgeborneodyssey.bronze_manual.feed.one",
            "gui.forgeborneodyssey.bronze_manual.feed.one",
            "gui.forgeborneodyssey.bronze_manual.feed.two",
            "gui.forgeborneodyssey.bronze_manual.feed.one",
            "gui.forgeborneodyssey.bronze_manual.feed.one"
    };
    /** 配比页三段的边界：炉名宽度、用料从此起画、熔点右对齐到 CW。 */
    private static final int NAME_W = 74;
    /** 用料列最多占到这儿：再往右就是熔点那一列的地盘了。 */
    private static final int RATIO_MAX = 220;
    /** 器页三列的右边缘（相对面板内左上角）。 */
    private static final int COL_DURA = 150;
    private static final int COL_HIT = 210;
    private static final int COL_COST = CW;

    private int left;
    private int top;
    private int selected = 2;
    private int page = 0;
    /** 鼠标压着哪块料，名字就跟着鼠标走；每帧重置一次。 */
    private ItemStack tip;
    private int tipX;
    private int tipY;
    /** 名字是钉在图标上方（料页），还是跟着鼠标跑（配比页）。 */
    private boolean tipAbove;

    /** 这一炉配比浇出来的五件器，换个配比就重算一次，不在 render 里现算。 */
    private final ItemStack[] outs = new ItemStack[FORMS.length];
    private final int[] outDurability = new int[FORMS.length];
    private final float[] outDamage = new float[FORMS.length];
    private final float[] outSpeed = new float[FORMS.length];

    public BronzeManualScreen() {
        super(Component.translatable("gui.forgeborneodyssey.bronze_manual.title"));
    }

    @Override
    protected void init() {
        super.init();
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        recalc();
    }

    // ---------------------------------------------------------------- 算账

    /** 把这一炉配比套到五件器上：名字、耐久、伤害、攻速都按器物自己的规矩算。 */
    private void recalc() {
        int[] mix = mixOf(selected);
        float power = AlloyMix.powerFactor(mix);
        for (int i = 0; i < FORMS.length; i++) {
            ItemStack st = BronzeCasting.productOf(FORMS[i]);
            if (st.isEmpty()) {
                outs[i] = ItemStack.EMPTY;
                outDurability[i] = 0;
                outDamage[i] = 0F;
                outSpeed[i] = 0F;
                continue;
            }
            // 给这一件记上这一炉的配比：名字与耐久就都跟着这一炉走了
            AlloyMix.set(st, mix);
            outs[i] = st;
            outDurability[i] = st.getItem().getMaxDamage(st);

            float addDamage = 0F;
            float addSpeed = 0F;
            Multimap<Attribute, AttributeModifier> mods = st.getAttributeModifiers(EquipmentSlot.MAINHAND);
            for (var entry : mods.entries()) {
                if (Attributes.ATTACK_DAMAGE.equals(entry.getKey())) {
                    addDamage += (float) entry.getValue().getAmount();
                } else if (Attributes.ATTACK_SPEED.equals(entry.getKey())) {
                    addSpeed += (float) entry.getValue().getAmount();
                }
            }
            // 玩家本身有一格伤害、四格攻速；配比只管往上乘那一记手劲
            outDamage[i] = (1.0F + addDamage) * power;
            outSpeed[i] = 4.0F + addSpeed;
        }
    }

    private static int[] mixOf(int index) {
        return AlloyMix.normalize(SPEC_MIXES[index][0], SPEC_MIXES[index][1],
                SPEC_MIXES[index][2], SPEC_MIXES[index][3]);
    }

    private static String fmt(float v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    /** 一炉要的几块料：千分比先约成最简整数，写成玩家手里真拿的东西。 */
    private static int[] countsOf(int[] mix) {
        int gcd = 0;
        for (int v : mix) {
            gcd = gcd(gcd, v);
        }
        if (gcd <= 0) {
            gcd = 1;
        }
        int[] out = new int[4];
        for (int i = 0; i < 4; i++) {
            out[i] = mix[i] / gcd;
        }
        return out;
    }

    private static int gcd(int a, int b) {
        while (b != 0) {
            int t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    /** 炉里认那几块料：铜焙砂、锡精矿、铅焙砂、砷矿，跟 SmeltingFurnace 的投料表一致。 */
    private static Item feedItem(int element) {
        return switch (element) {
            case 0 -> ModItems.ROASTED_COPPER_CONCENTRATE.get();
            case 1 -> ModItems.CASSITERITE_CONCENTRATE.get();
            case 2 -> ModItems.ROASTED_LEAD_CONCENTRATE.get();
            case 3 -> ModItems.RAW_TENNANTITE.get();
            default -> ModItems.ROASTED_COPPER_CONCENTRATE.get();
        };
    }

    // ---------------------------------------------------------------- 画

    /** 那张 32×32 的旧皮革纹理平铺进面板内部，再压一层暗色让字吃得开。 */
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

    /** 标题条：左边书名，右边三个页签——翻页就在这里点。 */
    private void drawTitleBar(GuiGraphics g, int x, int y, int w) {
        int h = 20;
        g.fill(x + 2, y + 2, x + w - 2, y + 2 + h, TITLE_BG);
        g.fill(x + 2, y + 2 + h, x + w - 2, y + 3 + h, 0xFF6B4A2A);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, 0x22FFFFFF);
        g.drawString(font, title.getString(), x + 10, y + 8, 0xFFE8D9BF, false);

        for (int i = 0; i < TABS; i++) {
            String label = Component.translatable(tabKey(i)).getString();
            int tx = tabX(i) + tabW(i) - font.width(label);
            boolean on = page == i;
            g.drawString(font, label, tx, y + 8, on ? TEXT : FAINT, false);
            if (on) {
                g.fill(tabX(i), y + 18, tabX(i) + tabW(i), y + 19, ACCENT);
            }
        }
    }

    private static String tabKey(int i) {
        return switch (i) {
            case 0 -> "gui.forgeborneodyssey.bronze_manual.tab.ratio";
            case 1 -> "gui.forgeborneodyssey.bronze_manual.tab.form";
            default -> "gui.forgeborneodyssey.bronze_manual.tab.feeds";
        };
    }

    /** 页签的点击区：从右往左排，两签之间留八格空隙。 */
    private int tabW(int i) {
        String label = Component.translatable(tabKey(i)).getString();
        return font.width(label) + 6;
    }

    private int tabX(int i) {
        int x = left + PANEL_W - 12;
        for (int k = TABS - 1; k >= i; k--) {
            x -= tabW(k);
            if (k > i) {
                x -= TAB_GAP;
            }
        }
        return x;
    }

    /** 一炉配比一行：左名字、中料（图标+块数）、右熔点，三列各管一段。 */
    private void drawSpec(GuiGraphics g, int x, int y, int w, int h, int index, boolean hot, boolean sel,
                          double mouseX, double mouseY) {
        int[] mix = mixOf(index);
        int bg = sel ? 0xFF3A3225 : (hot ? 0xFF2C261D : 0x9915130F);
        g.fill(x, y, x + w, y + h, bg);
        if (sel) {
            g.fill(x, y, x + 3, y + h, ACCENT);
        }
        g.fill(x, y, x + w, y + 1, 0x22FFFFFF);
        g.fill(x, y + h - 1, x + w, y + h, 0x55000000);

        String name = Component.translatable("gui.forgeborneodyssey.bronze_manual.spec." + SPEC_KEYS[index])
                .getString();
        g.drawString(font, fit(name, NAME_W), x + 8, y + 8, sel ? 0xFFFFF3DC : TEXT, false);

        // 用料列画的是真东西：铜焙砂/锡精矿/铅焙砂/砷矿的图标，后面跟块数；从同一道线上起画，行行对得齐
        int[] counts = countsOf(mix);
        int cx = x + NAME_W + 12;
        for (int e = 0; e < 4; e++) {
            if (counts[e] <= 0) {
                continue;
            }
            String n = String.valueOf(counts[e]);
            int cellW = ICON_W + 2 + font.width(n);
            if (cx + cellW > x + RATIO_MAX) {
                break;
            }
            ItemStack icon = new ItemStack(feedItem(e));
            g.renderItem(icon, cx, y + 3);
            g.drawString(font, n, cx + ICON_W + 2, y + 8, sel ? 0xFFD9C9A8 : DIM, false);
            if (mouseX >= cx && mouseX < cx + cellW && mouseY >= y + 2 && mouseY < y + 20) {
                tip = icon;
                tipX = (int) mouseX;
                tipY = (int) mouseY;
                tipAbove = false;
            }
            cx += cellW + 6;
        }

        boolean brittle = AlloyMix.isBrittle(mix);
        String tail = brittle
                ? Component.translatable("gui.forgeborneodyssey.bronze_manual.brittle").getString()
                : Component.translatable("gui.forgeborneodyssey.bronze_manual.melt",
                        AlloyMix.meltingPoint(mix)).getString();
        g.drawString(font, tail, x + CW - 6 - font.width(tail), y + 8, brittle ? WARN : FAINT, false);
    }

    /** 器页的表头：三列各一个短词，下面的数字都对着它排。 */
    private void drawFormHead(GuiGraphics g, int x, int y) {
        drawRight(g, Component.translatable("gui.forgeborneodyssey.bronze_manual.head.durability")
                .getString(), x + COL_DURA, y, FAINT);
        drawRight(g, Component.translatable("gui.forgeborneodyssey.bronze_manual.head.hit")
                .getString(), x + COL_HIT, y, FAINT);
        drawRight(g, Component.translatable("gui.forgeborneodyssey.bronze_manual.head.cost")
                .getString(), x + COL_COST, y, FAINT);
    }

    /** 一件器一行：图标名字一列，耐久、伤/速、水/锤各占一列，都是短数字。 */
    private void drawForm(GuiGraphics g, int x, int y, int index) {
        ItemStack st = outs[index];
        if (st == null || st.isEmpty()) {
            return;
        }
        g.fill(x, y, x + CW, y + FORM_ROW_H - 2, 0x9915130F);
        g.fill(x, y, x + CW, y + 1, 0x22FFFFFF);
        g.fill(x, y + FORM_ROW_H - 3, x + CW, y + FORM_ROW_H - 2, 0x55000000);

        g.renderItem(st, x + 2, y + 5);
        g.renderItemDecorations(font, st, x + 2, y + 5);

        String name = fit(st.getHoverName().getString(), 96);
        g.drawString(font, name, x + 22, y + 9, TEXT, false);
        if (outDurability[index] <= 0) {
            // 不可损耗的（箭镞）：名字后头补一句短的；耐久与伤速两列空着，写破折号
            int room = x + COL_DURA - 8 - (x + 22 + font.width(name));
            if (room > 24) {
                String ammo = Component.translatable("gui.forgeborneodyssey.bronze_manual.ammo").getString();
                g.drawString(font, fit(ammo, room - 4), x + 26 + font.width(name), y + 9, FAINT, false);
            }
            drawRight(g, "—", x + COL_DURA, y + 9, FAINT);
            drawRight(g, "—", x + COL_HIT, y + 9, FAINT);
        } else {
            drawRight(g, String.valueOf(outDurability[index]), x + COL_DURA, y + 9, GOOD);
            drawRight(g, fmt(outDamage[index]) + "/" + fmt(outSpeed[index]), x + COL_HIT, y + 9, DIM);
        }
        drawRight(g, Component.translatable("gui.forgeborneodyssey.bronze_manual.cost.format",
                        BronzeCasting.volumeOf(FORMS[index]), BronzeCasting.hitsFor(FORMS[index])).getString(),
                x + COL_COST, y + 9, DIM);
    }

    private void drawRight(GuiGraphics g, String s, int rightX, int y, int color) {
        g.drawString(font, s, rightX - font.width(s), y, color, false);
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

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        drawPanel(g, left, top, PANEL_W, PANEL_H);
        drawTitleBar(g, left, top, PANEL_W);

        int x = left + PAD;
        switch (page) {
            case 0 -> renderRatios(g, x, mouseX, mouseY);
            case 1 -> renderForms(g, x);
            default -> renderFeeds(g, x, mouseX, mouseY);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    /** 配比页：六炉一行一炉，底下两行交代料怎么折成"份"。 */
    private void renderRatios(GuiGraphics g, int x, int mouseX, int mouseY) {
        tip = null;
        int y = top + 28;
        for (int i = 0; i < SPEC_MIXES.length; i++) {
            boolean hot = inRatioRow(mouseX, mouseY, i);
            drawSpec(g, x, y, CW, ROW_H - 2, i, hot, i == selected, mouseX, mouseY);
            y += ROW_H;
        }

        int noteY = top + 178;
        g.drawString(font, Component.translatable("gui.forgeborneodyssey.bronze_manual.note.metal").getString(),
                x, noteY, FAINT, false);
        g.drawString(font, Component.translatable("gui.forgeborneodyssey.bronze_manual.note.tin").getString(),
                x, noteY + 11, FAINT, false);

        if (tip != null) {
            drawTip(g, tip.getHoverName().getString());
        }
    }

    /** 名字写在图标正上方，压在图标上层：图标认不出是铜是铅的时候，得有话说。 */
    private void drawTip(GuiGraphics g, String name) {
        int w = font.width(name) + 8;
        int tx;
        int ty;
        if (tipAbove) {
            // 以图标中心为轴摆，压过相邻图标也不怕，反正画在最上层
            tx = tipX - w / 2;
            ty = tipY - 16;
            if (ty < top + 1) {
                ty = tipY + ICON_W + 2;
            }
        } else {
            tx = tipX + 10;
            ty = tipY - 6;
        }
        tx = Math.max(left + 2, Math.min(tx, left + PANEL_W - 4 - w));
        g.fill(tx - 1, ty - 1, tx + w + 1, ty + 15, 0xFF1B150F);
        g.fill(tx, ty, tx + w, ty + 14, 0xFF2A2118);
        g.drawString(font, name, tx + 4, ty + 3, TEXT, false);
    }

    /** 器页：表头一行，五件器各一行——就这一件事，不再夹别的。 */
    private void renderForms(GuiGraphics g, int x) {
        drawFormHead(g, x, top + 30);
        int y = top + 42;
        for (int i = 0; i < FORMS.length; i++) {
            drawForm(g, x, y, i);
            y += FORM_ROW_H;
        }
    }

    /** 料页：炉子到底认哪几种料，一种料一行；同一行里是能互相替换的。 */
    private void renderFeeds(GuiGraphics g, int x, int mouseX, int mouseY) {
        tip = null;
        Item[][] rows = feeds();
        int y = top + 28;
        for (int i = 0; i < rows.length; i++) {
            drawFeedRow(g, x, y, i, rows[i], mouseX, mouseY);
            y += FEED_ROW_H;
        }

        g.drawString(font, Component.translatable("gui.forgeborneodyssey.bronze_manual.note.frag").getString(),
                x, top + 178, FAINT, false);
        g.drawString(font, Component.translatable("gui.forgeborneodyssey.bronze_manual.note.tin").getString(),
                x, top + 189, FAINT, false);

        if (tip != null) {
            drawTip(g, tip.getHoverName().getString());
        }
    }

    /** 一行料：左元素名，中间图标，右边一句几块折一份。 */
    private void drawFeedRow(GuiGraphics g, int x, int y, int index, Item[] items, double mouseX, double mouseY) {
        g.fill(x, y, x + CW, y + FEED_ROW_H - 2, 0x9915130F);
        g.fill(x, y, x + CW, y + 1, 0x22FFFFFF);
        g.fill(x, y + FEED_ROW_H - 3, x + CW, y + FEED_ROW_H - 2, 0x55000000);

        g.drawString(font, Component.translatable("tooltip.forgeborneodyssey.element." + FEED_ELEMENTS[index])
                .getString(), x + 8, y + 9, TEXT, false);

        int cx = x + 40;
        for (Item item : items) {
            ItemStack icon = new ItemStack(item);
            g.renderItem(icon, cx, y + 4);
            if (mouseX >= cx && mouseX < cx + ICON_W && mouseY >= y + 4 && mouseY < y + 20) {
                tip = icon;
                tipX = cx + ICON_W / 2;
                tipY = y + 4;
                tipAbove = true;
            }
            cx += ICON_W + 6;
        }

        drawRight(g, Component.translatable(FEED_NOTES[index]).getString(), x + CW - 6, y + 9, FAINT);
    }

    /** 炉子认的料：同一行互相等值。铜碎片按克重凑满一百二十克折一份，所以不写成“一块”。 */
    private static Item[][] feeds() {
        return new Item[][]{
                {ModItems.ROASTED_COPPER_CONCENTRATE.get(), ModItems.CRUDE_COPPER_INGOT.get(),
                        ModItems.COPPER_FRAGMENT.get()},
                {ModItems.CASSITERITE_CONCENTRATE.get(), ModItems.CRUDE_TIN_INGOT.get()},
                {ModItems.ROUGH_CASSITERITE_SAND.get(), ModItems.RAW_CASSITERITE.get()},
                {ModItems.ROASTED_LEAD_CONCENTRATE.get(), ModItems.CRUDE_LEAD_INGOT.get()},
                {ModItems.RAW_TENNANTITE.get(), ModItems.TENNANTITE_GRAIN.get()}
        };
    }

    private boolean inRatioRow(double mouseX, double mouseY, int index) {
        int x = left + PAD;
        int y = top + 28 + index * ROW_H;
        return mouseX >= x && mouseX <= x + CW && mouseY >= y && mouseY <= y + ROW_H - 2;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // 先看页签
        for (int i = 0; i < TABS; i++) {
            int tx = tabX(i);
            int ty = top + 2;
            if (mouseX >= tx && mouseX <= tx + tabW(i) && mouseY >= ty && mouseY <= ty + 20) {
                if (page != i) {
                    page = i;
                    playClick();
                }
                return true;
            }
        }
        // 配比页上点一行，就定下那一炉，并直接跳到器页看它浇出来什么
        if (page == 0) {
            for (int i = 0; i < SPEC_MIXES.length; i++) {
                if (inRatioRow(mouseX, mouseY, i)) {
                    if (i != selected) {
                        selected = i;
                        recalc();
                    }
                    page = 1;
                    playClick();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** 翻页、换炉的那一下：一声木牌似的轻响，比什么都没有强。 */
    private void playClick() {
        Minecraft mc = minecraft;
        if (mc != null && mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.get(), 0.55F, 1.15F);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
