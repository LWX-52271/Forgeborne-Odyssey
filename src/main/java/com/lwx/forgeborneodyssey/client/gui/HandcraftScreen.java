package com.lwx.forgeborneodyssey.client.gui;

import com.lwx.forgeborneodyssey.network.HandcraftRequestPacket;
import com.lwx.forgeborneodyssey.network.ModMessages;
import com.lwx.forgeborneodyssey.recipe.HandcraftRecipe;
import com.lwx.forgeborneodyssey.util.Handcrafting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 徒手面板：摊在手边做的活。
 *
 * <p>没有网格——上面九个页签是活的类别（装柄 / 绑扎 / 缝制 / 捻线 / 编织 / 泥塑 / 分装 / 淘洗 / 搭建），
 * 下面一列是本页的活：图标、名字、用料「已备/需要」、工时。点一样就开始摆弄，进度条走完才把请求
 * 发给服务端；料不够的行是灰的，点了只回一句「料不齐」。</p>
 *
 * <p>「只看够做」默认打开：84 条活一次铺开谁也找不着，先只看手上够的。
 * 画风与敲石面板、营造图面板同一套（同一张皮革纹理、同一套边框），免得同一个模组里三种面板。</p>
 */
public class HandcraftScreen extends Screen {

    private static final int PANEL_W = 320;
    private static final int PANEL_H = 220;
    private static final int PAD = 8;
    private static final int TITLE_H = 20;
    private static final int TAB_H = 22;
    private static final int TAB_GAP = 2;
    private static final int ROW_H = 20;
    private static final int VISIBLE_ROWS = 6;
    /** 右边滚条的宽与它和列表之间的间距。 */
    private static final int BAR_W = 3;
    private static final int BAR_GAP = 6;
    private static final int CHIP_W = 78;
    private static final int CHIP_H = 14;
    private static final int SEARCH_H = 14;
    /** 搜索框最多认这么多个字符：再长也塞不下，且没人真会打这么多。 */
    private static final int SEARCH_MAX = 24;

    private static final ResourceLocation TILE =
            new ResourceLocation("forgeborneodyssey", "textures/gui/panel_tile.png");

    private static final int FRAME = 0xFF3B2F23;
    private static final int FRAME_DARK = 0xFF1B150F;
    private static final int INNER_LINE = 0x66A98A5F;
    private static final int TITLE_BG = 0xFF2A2118;
    private static final int TEXT = 0xFFEFE4D0;
    private static final int TEXT_DIM = 0xFFBDB4A4;
    private static final int TEXT_MUTED = 0xFF7A7266;
    private static final int OK = 0xFFB9CDA0;
    private static final int WARN = 0xFFE0A85C;
    private static final int AMBER = 0xFFB07C3C;

    /** 一条活 + 它归的页签（算一次存着，不必每帧重比字符串）。 */
    private record Entry(HandcraftRecipe recipe, int tab) {
    }

    private int left;
    private int top;

    private int tab;
    private int scroll;
    private boolean draggingBar;
    /** 材料那一栏的横向滚动：料多的配方一行放不下，可以拖拉滑段看后面的。 */
    private int costScroll;
    private int costScrollMax;
    private boolean draggingCostBar;
    private boolean onlyAvailable = true;
    private String query = "";
    private boolean searchFocused;
    private int caretTicks;
    private int mouseX;
    private int mouseY;

    private List<Entry> entries = new ArrayList<>();
    private List<Entry> shown = new ArrayList<>();
    private final Map<ResourceLocation, Boolean> available = new HashMap<>();
    private int tabTotal;
    private int tabCraftable;
    private int refreshTimer;

    private HandcraftRecipe working;
    private int workTicks;

    private String status = "";
    private int statusTicks;

    public HandcraftScreen() {
        super(Component.translatable("gui.forgeborneodyssey.handcraft.title"));
    }

    @Override
    protected void init() {
        super.init();
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        refresh();
    }

    // ------------------------------------------------------------------ 数据

    private static int tabOf(String category) {
        for (int i = 0; i < Handcrafting.CATEGORIES.length; i++) {
            if (Handcrafting.CATEGORIES[i].equals(category)) {
                return i;
            }
        }
        // category 写错的配方落到第一页，至少还能看见，不至于凭空消失
        return 0;
    }

    private void refresh() {
        Minecraft mc = minecraft != null ? minecraft : Minecraft.getInstance();
        Player player = mc.player;
        RecipeManager manager = mc.level != null ? mc.level.getRecipeManager() : null;

        List<Entry> rebuilt = new ArrayList<>();
        if (manager != null) {
            for (HandcraftRecipe recipe : Handcrafting.all(manager)) {
                rebuilt.add(new Entry(recipe, tabOf(recipe.getCategory())));
            }
            rebuilt.sort(Comparator.comparing(
                    (Entry e) -> e.recipe().getResultItem(RegistryAccess.EMPTY).getHoverName().getString()));
        }
        entries = rebuilt;

        available.clear();
        for (Entry entry : rebuilt) {
            available.put(entry.recipe().getId(), player != null && Handcrafting.canCraft(player, entry.recipe()));
        }

        // 有搜索词时跨全部页签找，并且不受「只看够做」限制——搜索的用途正是「我记得有这么个活」
        boolean searching = searching();
        List<Entry> filtered = new ArrayList<>();
        tabTotal = 0;
        tabCraftable = 0;
        for (Entry entry : entries) {
            if (!searching && entry.tab() != tab) {
                continue;
            }
            boolean can = Boolean.TRUE.equals(available.get(entry.recipe().getId()));
            tabTotal++;
            if (can) {
                tabCraftable++;
            }
            if (searching) {
                if (!matches(entry)) {
                    continue;
                }
            } else if (onlyAvailable && !can) {
                continue;
            }
            filtered.add(entry);
        }
        shown = filtered;
        clampScroll();
    }

    private void clampScroll() {
        int max = maxScroll();
        scroll = Math.max(0, Math.min(max, scroll));
    }

    private int maxScroll() {
        return Math.max(0, shown.size() - VISIBLE_ROWS);
    }

    // ------------------------------------------------------------------ 滚动条

    /** 条目装得下就不画滚条，省得面板看起来能滚其实不能。 */
    private boolean barVisible() {
        return shown.size() > VISIBLE_ROWS;
    }

    private int barX() {
        return rowX() + listW() + BAR_GAP;
    }

    private int barTrackY() {
        return listY();
    }

    private int barTrackH() {
        return VISIBLE_ROWS * ROW_H - 1;
    }

    private int barThumbH() {
        int track = barTrackH();
        int total = Math.max(VISIBLE_ROWS, shown.size());
        int h = (int) Math.round((double) track * VISIBLE_ROWS / (double) total);
        return Math.max(12, Math.min(track, h));
    }

    private int barThumbY() {
        int free = barTrackH() - barThumbH();
        if (free <= 0 || maxScroll() <= 0) {
            return barTrackY();
        }
        return barTrackY() + (int) Math.round((double) free * scroll / (double) maxScroll());
    }

    /** 拖到哪算哪：滑块的中间跟着鼠标走，两头各留半个滑块。 */
    private void scrollToThumbY(double my) {
        int free = barTrackH() - barThumbH();
        if (free <= 0) {
            scroll = 0;
            return;
        }
        double rel = (my - barTrackY() - barThumbH() / 2.0D) / (double) free;
        scroll = (int) Math.max(0, Math.min(maxScroll(), Math.round(rel * maxScroll())));
    }

    private void drawScrollbar(GuiGraphics g) {
        if (!barVisible()) {
            return;
        }
        int x = barX(), ty = barTrackY(), th = barTrackH();
        g.fill(x, ty, x + BAR_W, ty + th, 0x33000000);
        int y = barThumbY();
        int h = barThumbH();
        boolean hot = draggingBar || inside(mouseX, mouseY, x - 2, y, BAR_W + 4, h);
        g.fill(x, y, x + BAR_W, y + h, hot ? 0xFFA97B4C : 0xFF7A5230);
    }

    // ------------------------------------------------------------------ 布局

    /** 材料栏的左边：产物名最多 84 像素宽，再往前一点就够。 */
    private int costX() {
        return rowX() + 110;
    }

    /** 材料栏的右边：给右侧的耗时留一截。 */
    private int costRight() {
        return rowX() + listW() - 26;
    }

    private int costViewW() {
        return Math.max(1, costRight() - costX());
    }

    /** 当前列表里最长的材料文本，决定能往右滑多远。 */
    private void updateCostScroll() {
        // 按整页算，不按看得见的几行算：否则上下滚一格，底下的横条就会忽隐忽现
        int widest = 0;
        for (Entry entry : shown) {
            HandcraftRecipe recipe = entry.recipe();
            boolean can = Boolean.TRUE.equals(available.get(recipe.getId()));
            widest = Math.max(widest, font.width(costSummary(recipe, can)));
        }
        costScrollMax = Math.max(0, widest - costViewW());
        costScroll = Math.max(0, Math.min(costScrollMax, costScroll));
    }

    /** 横滑条放在列表外面、面板底部那一行，跟右边那根竖条一样随时能摸。 */
    private int costBarY() {
        return bottomY() + 24;
    }

    private int costBarX() {
        return rowX();
    }

    private int costBarW() {
        return rowW() - (barVisible() ? BAR_W + BAR_GAP : 0);
    }

    private static final int COST_BAR_H = 4;

    private int costThumbW() {
        int view = costViewW();
        int total = view + costScrollMax;
        int w = (int) Math.round((double) costBarW() * view / (double) Math.max(1, total));
        return Math.max(16, Math.min(costBarW(), w));
    }

    private int costThumbX() {
        int free = costBarW() - costThumbW();
        if (free <= 0 || costScrollMax <= 0) {
            return costBarX();
        }
        return costBarX() + (int) Math.round((double) free * costScroll / (double) costScrollMax);
    }

    /** 拖到哪算哪：滑块中间跟着鼠标走。 */
    private void costScrollTo(double mx) {
        int free = costBarW() - costThumbW();
        if (free <= 0) {
            costScroll = 0;
            return;
        }
        double rel = (mx - costBarX() - costThumbW() / 2.0D) / (double) free;
        costScroll = (int) Math.max(0, Math.min(costScrollMax, Math.round(rel * costScrollMax)));
    }

    private void drawCostBar(GuiGraphics g) {
        if (costScrollMax <= 0) {
            return;
        }
        int x = costBarX(), y = costBarY(), w = costBarW();
        g.fill(x, y, x + w, y + COST_BAR_H, 0x33000000);
        int tx = costThumbX(), tw = costThumbW();
        boolean hot = draggingCostBar || inside(mouseX, mouseY, tx, y - 2, tw, COST_BAR_H + 4);
        g.fill(tx, y, tx + tw, y + COST_BAR_H, hot ? 0xFFA97B4C : 0xFF7A5230);
    }

    private int tabWidth() {
        int usable = PANEL_W - 2 * PAD - TAB_GAP * (Handcrafting.CATEGORIES.length - 1);
        return usable / Handcrafting.CATEGORIES.length;
    }

    private int tabX(int index) {
        return left + PAD + index * (tabWidth() + TAB_GAP);
    }

    private int tabY() {
        return top + TITLE_H + 4;
    }

    private int listY() {
        return tabY() + TAB_H + 6;
    }

    private int rowX() {
        return left + PAD;
    }

    private int rowW() {
        return PANEL_W - 2 * PAD;
    }

    /** 列表内容的可用宽度：留出右边滚条的位置。 */
    private int listW() {
        return rowW() - (barVisible() ? BAR_W + BAR_GAP : 0);
    }

    /** 搜索框左边贴着标题文字的尾巴，右边到「只看够做」前 6px。 */
    private int searchX() {
        return left + 10 + font.width(title.getString()) + 8;
    }

    private int searchW() {
        return Math.max(40, chipX() - 6 - searchX());
    }

    private int searchY() {
        return top + 3;
    }

    /** 有搜索词就算在搜（纯空格不算）。 */
    private boolean searching() {
        return !query.trim().isEmpty();
    }

    /** 这条活是否配得上搜索词：产物名 / 产物 id / 页签名 / 每样料的名字或 tag 都算。 */
    private boolean matches(Entry entry) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return true;
        }
        HandcraftRecipe recipe = entry.recipe();
        ItemStack result = recipe.getResult();
        if (contains(result.getHoverName().getString(), q)
                || contains(BuiltInRegistries.ITEM.getKey(result.getItem()).toString(), q)) {
            return true;
        }
        String tabName = Component.translatable(
                "gui.forgeborneodyssey.handcraft.tab." + Handcrafting.CATEGORIES[entry.tab()]).getString();
        if (contains(tabName, q)) {
            return true;
        }
        for (HandcraftRecipe.Requirement requirement : recipe.getRequirements()) {
            if (contains(label(requirement.ingredient(), requirement.tag()), q)) {
                return true;
            }
            if (requirement.tag() != null && contains(requirement.tag(), q)) {
                return true;
            }
        }
        Ingredient tool = recipe.getTool();
        return tool != null && contains(label(tool, recipe.getToolTag()), q);
    }

    private static boolean contains(String haystack, String needle) {
        return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(needle);
    }

    private int bottomY() {
        return top + PANEL_H - 34;
    }

    private int chipX() {
        return left + PANEL_W - PAD - CHIP_W - 14;
    }

    private int chipY() {
        return top + 3;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    // ------------------------------------------------------------------ 绘制

    /** 与敲石面板同一套底：平铺皮革纹理 + 压暗 + 内侧高光。 */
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

    private void drawTitleBar(GuiGraphics g) {
        int x = left, y = top, w = PANEL_W;
        int h = TITLE_H - 2;
        g.fill(x + 2, y + 2, x + w - 2, y + 2 + h, TITLE_BG);
        g.fill(x + 2, y + 2 + h, x + w - 2, y + 3 + h, 0xFF6B4A2A);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, 0x22FFFFFF);
        g.drawString(font, title.getString(), x + 10, y + 7, 0xFFE8D9BF, false);
        drawSearch(g);
        drawFilterChip(g);
        int cx = x + w - 12, cy = y + 10;
        g.fill(cx, cy - 1, cx + 3, cy + 2, 0xFF7A5230);
        g.fill(cx - 1, cy, cx + 4, cy + 1, 0xFF7A5230);
    }

    private void drawFilterChip(GuiGraphics g) {
        int x = chipX(), y = chipY();
        boolean hot = inside(mouseX, mouseY, x, y, CHIP_W, CHIP_H);
        // 搜索中这个开关不生效（搜的就是「手上还没有的活」），所以画成灰的
        boolean active = onlyAvailable && !searching();
        g.fill(x, y, x + CHIP_W, y + CHIP_H, FRAME_DARK);
        g.fill(x + 1, y + 1, x + CHIP_W - 1, y + CHIP_H - 1, hot ? 0xFF4A3A29 : 0xFF2E2418);
        String mark = active ? "✓" : "□";
        String label = Component.translatable("gui.forgeborneodyssey.handcraft.filter").getString();
        String shownText = fit(mark + " " + label, CHIP_W - 8);
        g.drawString(font, shownText, x + 4, y + 3, active ? 0xFFFFF3DC : TEXT_MUTED, false);
    }

    private void drawSearch(GuiGraphics g) {
        int x = searchX(), y = searchY(), w = searchW();
        boolean hot = inside(mouseX, mouseY, x, y, w, SEARCH_H);
        g.fill(x, y, x + w, y + SEARCH_H, FRAME_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + SEARCH_H - 1,
                searchFocused ? 0xFF3A3024 : (hot ? 0xFF30271C : 0xFF241C12));
        if (searching()) {
            int cx = x + w - 10;
            g.drawString(font, "✕", cx, y + 3, inside(mouseX, mouseY, cx - 2, y, 12, SEARCH_H)
                    ? 0xFFFFF3DC : TEXT_MUTED, false);
        }
        String hint = Component.translatable("gui.forgeborneodyssey.handcraft.search").getString();
        boolean caret = searchFocused && (caretTicks / 8) % 2 == 0;
        String drawn = fit((query.isEmpty() ? hint : query) + (caret ? "|" : ""),
                w - (searching() ? 18 : 8));
        g.drawString(font, drawn, x + 4, y + 3, query.isEmpty() ? TEXT_MUTED : 0xFFFFF3DC, false);
    }

    private void drawTabs(GuiGraphics g) {
        int ty = tabY(), tw = tabWidth();
        for (int i = 0; i < Handcrafting.CATEGORIES.length; i++) {
            int x = tabX(i);
            boolean selected = i == tab;
            boolean hot = working == null && inside(mouseX, mouseY, x, ty, tw, TAB_H);
            g.fill(x, ty, x + tw, ty + TAB_H, selected ? 0xFF3A3225 : (hot ? 0xFF2C261D : 0x9915130F));
            g.fill(x, ty, x + tw, ty + 1, 0x22FFFFFF);
            if (selected) {
                g.fill(x, ty + TAB_H - 2, x + tw, ty + TAB_H, AMBER);
            }
            String label = fit(Component.translatable(
                    "gui.forgeborneodyssey.handcraft.tab." + Handcrafting.CATEGORIES[i]).getString(), tw - 4);
            g.drawString(font, label, x + (tw - font.width(label)) / 2, ty + 7,
                    selected ? 0xFFFFF3DC : 0xFFC8BCA4, false);
        }
    }

    private void drawList(GuiGraphics g) {
        int x = rowX(), w = listW(), y0 = listY();
        updateCostScroll();
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= shown.size()) {
                break;
            }
            Entry entry = shown.get(idx);
            HandcraftRecipe recipe = entry.recipe();
            boolean can = Boolean.TRUE.equals(available.get(recipe.getId()));
            boolean busy = working != null && working.getId().equals(recipe.getId());
            boolean hot = working == null && inside(mouseX, mouseY, x, y0 + i * ROW_H, w, ROW_H - 1);
            int y = y0 + i * ROW_H;
            int bg = busy ? 0xFF4A3520 : (hot ? 0xFF35291C : (i % 2 == 0 ? 0x40120E0A : 0));
            if (bg != 0) {
                g.fill(x, y, x + w, y + ROW_H - 1, bg);
            }
            g.fill(x, y + ROW_H - 1, x + w, y + ROW_H, 0x22000000);

            ItemStack icon = recipe.getResult();
            g.renderItem(icon, x + 2, y + 2);
            g.renderItemDecorations(font, icon, x + 2, y + 2);

            String name = fit(icon.getHoverName().getString(), 84);
            g.drawString(font, name, x + 22, y + 6, can ? 0xFFFFF3DC : TEXT_MUTED, false);
            if (icon.getCount() > 1) {
                g.drawString(font, "×" + icon.getCount(), x + 22 + font.width(name) + 3, y + 6,
                        TEXT_DIM, false);
            }

            String time = Math.max(1, recipe.getTicks() / 20) + "s";
            int costLeft = costX();
            int costRight = Math.min(costRight(), x + w - 6 - font.width(time));
            // 横向滚动区间：只在这个矩形里画材料，超出部分裁掉
            g.enableScissor(costLeft, y, costRight, y + ROW_H);
            g.drawString(font, costSummary(recipe, can), costLeft - costScroll, y + 6,
                    can ? OK : WARN, false);
            g.disableScissor();

            g.drawString(font, time, x + w - 4 - font.width(time), y + 6, TEXT_MUTED, false);
        }

        if (shown.isEmpty()) {
            String empty = Component.translatable(searching()
                    ? "gui.forgeborneodyssey.handcraft.no_match"
                    : "gui.forgeborneodyssey.handcraft.empty").getString();
            g.drawString(font, fit(empty, rowW() - 8),
                    left + (PANEL_W - font.width(empty)) / 2, listY() + 40, TEXT_MUTED, false);
        }

        drawScrollbar(g);
    }

    private void drawBottom(GuiGraphics g) {
        int x = rowX(), w = rowW(), y = bottomY();

        if (working != null) {
            int bw = w - 8;
            int bx = x + 4;
            int by = y + 10;
            float t = Math.min(1.0F, (float) workTicks / (float) working.getTicks());
            g.fill(bx - 1, by - 1, bx + bw + 1, by + 11, FRAME_DARK);
            g.fill(bx, by, bx + bw, by + 10, 0xFF2A2118);
            int fw = (int) (bw * t);
            if (fw > 0) {
                g.fill(bx, by, bx + fw, by + 10, AMBER);
                g.fill(bx, by, bx + fw, by + 1, 0x55FFF3DC);
            }
            g.drawString(font, fit(working.getResult().getHoverName().getString(), 150), bx, y,
                    0xFFFFF3DC, false);
            int secs = Math.max(1, (working.getTicks() - workTicks + 19) / 20);
            String remain = Component.translatable(
                    "gui.forgeborneodyssey.handcraft.remain", secs).getString();
            g.drawString(font, remain, bx + bw - font.width(remain), y, TEXT_DIM, false);
            return;
        }

        String count = searching()
                ? Component.translatable("gui.forgeborneodyssey.handcraft.matched", shown.size()).getString()
                : Component.translatable("gui.forgeborneodyssey.handcraft.count",
                        shown.size(), tabCraftable, tabTotal).getString();
        g.drawString(font, fit(count, w / 2), x, y + 2, TEXT_DIM, false);

        if (statusTicks > 0 && !status.isEmpty()) {
            g.drawString(font, fit(status, w / 2 - 4), x + w / 2, y + 2, WARN, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        renderBackground(g);
        drawPanel(g, left, top, PANEL_W, PANEL_H);
        drawTitleBar(g);
        drawTabs(g);
        drawList(g);
        drawBottom(g);
        drawCostBar(g);
        super.render(g, mouseX, mouseY, partialTick);
    }

    // ------------------------------------------------------------------ 文本

    /**
     * 一样料的显示名。
     *
     * <p>用 tag 写成的料（{@code minecraft:logs}）解出来是一长串物品，只报第一件会让人以为
     * 「只能用深色橡木」——所以 tag 名优先翻成「任意原木」，翻不到才退回第一件的名字。</p>
     */
    private static String label(Ingredient ingredient, String tag) {
        ItemStack[] items = ingredient.getItems();
        if (items.length == 0) {
            return "?";
        }
        String first = items[0].getHoverName().getString();
        if (tag != null) {
            String key = "gui.forgeborneodyssey.tag." + tag.replace(':', '.').replace('/', '.');
            return Component.translatableWithFallback(key, first).getString();
        }
        return first;
    }

    /** 「草纤维 2/3 · 陶纺轮 ✓」：每样料都报已备/需要，工具报有没有。 */
    private String costSummary(HandcraftRecipe recipe, boolean canCraft) {
        Player player = minecraft != null ? minecraft.player : null;
        // 料多的配方一行放不下，后面的会被省略号截掉；把还没凑齐的排前面，
        // 这样缺什么永远先看见，凑齐的那些被截掉也不碍事。
        List<HandcraftRecipe.Requirement> sorted = new ArrayList<>(recipe.getRequirements());
        sorted.sort(Comparator.comparingInt(r -> {
            int have = player == null ? 0 : Handcrafting.count(player, r.ingredient());
            return have >= r.count() ? 1 : 0;
        }));
        StringBuilder sb = new StringBuilder();
        for (HandcraftRecipe.Requirement requirement : sorted) {
            int have = player == null ? 0 : Handcrafting.count(player, requirement.ingredient());
            if (sb.length() > 0) {
                sb.append("  ");
            }
            sb.append(label(requirement.ingredient(), requirement.tag())).append(' ')
                    .append(Math.min(have, requirement.count())).append('/').append(requirement.count());
        }
        Ingredient tool = recipe.getTool();
        if (tool != null) {
            if (sb.length() > 0) {
                sb.append("  ");
            }
            sb.append(label(tool, recipe.getToolTag())).append(canCraft ? " ✓" : " ✗");
        }
        return sb.toString();
    }

    /** 单行文本按像素宽度截断，超出的用省略号。 */
    private String fit(String s, int width) {
        if (width <= 0) {
            return "";
        }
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

    // ------------------------------------------------------------------ 输入

    private int rowAt(double mx, double my) {
        if (mx < rowX() || mx > rowX() + listW() || my < listY()) {
            return -1;
        }
        int rel = (int) ((my - listY()) / ROW_H);
        if (rel < 0 || rel >= VISIBLE_ROWS) {
            return -1;
        }
        return scroll + rel < shown.size() ? rel : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) {
            return super.mouseClicked(mx, my, button);
        }
        // 正忙着：只认 Esc（onClose 会停手），别的点击一律吞掉
        if (working != null) {
            return true;
        }

        if (inside(mx, my, searchX(), searchY(), searchW(), SEARCH_H)) {
            // 点右边那个 ✕ 是清空，点别处是聚焦
            if (searching() && mx >= searchX() + searchW() - 12) {
                query = "";
                scroll = 0;
                searchFocused = true;
                refresh();
                playClick();
                return true;
            }
            searchFocused = true;
            return true;
        }
        searchFocused = false;

        if (inside(mx, my, chipX(), chipY(), CHIP_W, CHIP_H)) {
            query = "";
            onlyAvailable = !onlyAvailable;
            scroll = 0;
            refresh();
            playClick();
            return true;
        }

        int ty = tabY(), tw = tabWidth();
        for (int i = 0; i < Handcrafting.CATEGORIES.length; i++) {
            if (inside(mx, my, tabX(i), ty, tw, TAB_H)) {
                if (i != tab || searching()) {
                    tab = i;
                    query = "";
                    scroll = 0;
                    refresh();
                    playClick();
                }
                return true;
            }
        }

        if (barVisible() && inside(mx, my, barX() - 2, barTrackY(), BAR_W + 4, barTrackH())) {
            draggingBar = true;
            scrollToThumbY(my);
            return true;
        }

        // 材料栏下面那根横滑段：点哪儿就滑到哪儿，按住能拖
        if (costScrollMax > 0
                && inside(mx, my, costBarX(), costBarY() - 2, costBarW(), COST_BAR_H + 4)) {
            draggingCostBar = true;
            costScrollTo(mx);
            return true;
        }

        int row = rowAt(mx, my);
        if (row >= 0) {
            Entry entry = shown.get(scroll + row);
            if (!Boolean.TRUE.equals(available.get(entry.recipe().getId()))) {
                status = Component.translatable("gui.forgeborneodyssey.handcraft.need").getString();
                statusTicks = 40;
                playDeny();
                return true;
            }
            working = entry.recipe();
            workTicks = 0;
            status = "";
            statusTicks = 0;
            playClick();
            return true;
        }

        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int max = maxScroll();
        if (max > 0) {
            int next = (int) Math.max(0, Math.min(max, scroll - Math.signum(delta)));
            if (next != scroll) {
                scroll = next;
                return true;
            }
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingCostBar) {
            costScrollTo(mx);
            return true;
        }
        if (draggingBar) {
            scrollToThumbY(my);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (draggingCostBar) {
            draggingCostBar = false;
            return true;
        }
        if (draggingBar) {
            draggingBar = false;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (searchFocused) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                // 光标在搜索框里时，Esc 只清词/收光标，不关面板
                if (searching()) {
                    query = "";
                    scroll = 0;
                    refresh();
                } else {
                    searchFocused = false;
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!query.isEmpty()) {
                    query = query.substring(0, query.length() - 1);
                    scroll = 0;
                    refresh();
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                searchFocused = false;
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (searchFocused) {
            if (query.length() < SEARCH_MAX && codePoint >= 32 && codePoint != 127) {
                query += codePoint;
                scroll = 0;
                refresh();
            }
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void tick() {
        super.tick();
        caretTicks++;
        if (statusTicks > 0) {
            statusTicks--;
        }
        if (minecraft == null || minecraft.player == null) {
            return;
        }

        if (working != null) {
            workTicks++;
            if (workTicks % 10 == 0) {
                playWork();
            }
            if (workTicks >= working.getTicks()) {
                commit();
            }
            return;
        }

        if (--refreshTimer <= 0) {
            refreshTimer = 10;
            refresh();
        }
    }

    /** 摆弄完了：把这活交给服务端重验。料在这时还没扣，扣料由服务端做。 */
    private void commit() {
        HandcraftRecipe done = working;
        working = null;
        workTicks = 0;
        if (done != null) {
            ModMessages.CHANNEL.sendToServer(new HandcraftRequestPacket(done.getId()));
            playDone();
        }
        refreshTimer = 2;
        refresh();
    }

    @Override
    public void onClose() {
        // 做到一半按 Esc = 停手，料没扣（请求还没发出去）
        if (working != null) {
            working = null;
            workTicks = 0;
            return;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ 声音

    private void sound(net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
        Minecraft mc = minecraft;
        if (mc != null && mc.player != null) {
            mc.player.playSound(event, volume, pitch);
        }
    }

    private void playClick() {
        sound(SoundEvents.UI_BUTTON_CLICK.get(), 0.55F, 1.15F);
    }

    private void playWork() {
        Minecraft mc = minecraft;
        float pitch = mc != null && mc.player != null
                ? 0.9F + mc.player.getRandom().nextFloat() * 0.25F : 1.0F;
        sound(SoundEvents.WOOL_PLACE, 0.22F, pitch);
    }

    private void playDone() {
        sound(SoundEvents.ITEM_PICKUP, 0.6F, 1.1F);
    }

    private void playDeny() {
        sound(SoundEvents.STONE_BUTTON_CLICK_ON, 0.4F, 0.7F);
    }
}
