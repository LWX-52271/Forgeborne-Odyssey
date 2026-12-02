package com.lwx.forgeborneodyssey.client.gui;

import com.lwx.forgeborneodyssey.blocks.anvils.AnvilBlockEntity;
import com.lwx.forgeborneodyssey.network.ModMessages;
import com.lwx.forgeborneodyssey.network.SelectStoneShapePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;

/**
 * 石作面板：石块上了石砧之后，空手右键打开，挑这块石头要整成半砖、楼梯还是墙。
 *
 * <p>在这儿选定只是「定下样子」——面板不扣料、不掉耐久。关掉面板之后，
 * 拿对应的工具（半砖要石凿、楼梯要青铜凿、墙要石锤）到砧上右键，才开始一下一下地凿。
 * 拿错工具服务端会拦下来，只报一句「这块定的是台阶，得用青铜凿」。</p>
 *
 * <p>画风与敲石 / 营造图面板一致（同一张皮革纹理、同一套双层边框），
 * 免得同一个模组里两种面板看着像两个模组的东西。</p>
 */
public class StoneShapeScreen extends Screen {

    private static final int PANEL_W = 276;
    private static final int PANEL_H = 200;
    private static final int PAD = 8;
    private static final int ROW_H = 32;
    private static final int ROW_GAP = 3;
    private static final int BTN_W = 64;
    private static final int BTN_H = 18;

    private static final ResourceLocation TILE =
            new ResourceLocation("forgeborneodyssey", "textures/gui/panel_tile.png");

    private static final int FRAME = 0xFF3B2F23;
    private static final int FRAME_DARK = 0xFF1B150F;
    private static final int INNER_LINE = 0x66A98A5F;
    private static final int TITLE_BG = 0xFF2A2118;

    private final BlockPos pos;

    private int left;
    private int top;
    private int mouseX;
    private int mouseY;

    /** 面板里正在挑的样子，-1 = 这块石头一样都整不出来。 */
    private int sel = -1;
    private boolean initialised;

    private Button confirmButton;

    public StoneShapeScreen(BlockPos pos) {
        super(Component.translatable("gui.forgeborneodyssey.stone_shape.title"));
        this.pos = pos;
    }

    // ------------------------------------------------------------------ data

    /** 砧上那块石头；方块实体没同步过来或者石头已经被取走就是空的。 */
    private ItemStack storedStone() {
        Minecraft mc = minecraft;
        if (mc == null || mc.level == null) {
            return ItemStack.EMPTY;
        }
        BlockEntity be = mc.level.getBlockEntity(pos);
        if (be instanceof AnvilBlockEntity anvil) {
            return anvil.getStoredItem();
        }
        return ItemStack.EMPTY;
    }

    private List<Integer> variants() {
        return AnvilBlockEntity.shapeVariants(storedStone());
    }

    /** 第一次打开时默认落在砧上已经定过的那个样子上，没定过就落第一行。 */
    private void ensureSelection() {
        if (initialised) {
            return;
        }
        initialised = true;
        List<Integer> kinds = variants();
        if (kinds.isEmpty()) {
            sel = -1;
            return;
        }
        int current = -1;
        Minecraft mc = minecraft;
        if (mc != null && mc.level != null
                && mc.level.getBlockEntity(pos) instanceof AnvilBlockEntity anvil) {
            current = anvil.getShapeKind();
        }
        sel = kinds.contains(current) ? current : kinds.get(0);
    }

    @Override
    protected void init() {
        super.init();
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        ensureSelection();

        int by = top + PANEL_H - 26;
        confirmButton = addRenderableWidget(Button.builder(
                        Component.translatable("gui.forgeborneodyssey.stone_shape.confirm"),
                        b -> commit())
                .bounds(left + PANEL_W - PAD - BTN_W, by, BTN_W, BTN_H)
                .build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(left + PANEL_W - PAD - BTN_W - 6 - 50, by, 50, BTN_H)
                .build());
        refreshButtons();
    }

    private void refreshButtons() {
        if (confirmButton != null) {
            confirmButton.visible = sel >= 0;
        }
    }

    // ------------------------------------------------------------------ drawing

    /** 与敲石 / 营造图面板同一套底：平铺皮革纹理 + 压暗 + 内侧高光。 */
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

    private int rowX() {
        return left + PAD + 4;
    }

    private int rowW() {
        return PANEL_W - 2 * PAD - 8;
    }

    private int firstRowY() {
        return top + 50;
    }

    private int rowY(int index) {
        return firstRowY() + index * (ROW_H + ROW_GAP);
    }

    private void drawHeader(GuiGraphics g) {
        ItemStack stone = storedStone();
        int x = rowX();
        int y = top + 26;
        if (stone.isEmpty()) {
            g.drawString(font, fit(Component.translatable(
                    "gui.forgeborneodyssey.stone_shape.gone").getString(), rowW()), x, y + 4, 0xFFD9A08C, false);
            return;
        }
        g.renderItem(stone, x, y - 2);
        g.renderItemDecorations(font, stone, x, y - 2);
        g.drawString(font, fit(Component.translatable("gui.forgeborneodyssey.stone_shape.stone",
                stone.getHoverName()).getString(), rowW() - 20), x + 20, y + 1, 0xFFE8D9BF, false);
        g.drawString(font, fit(Component.translatable(
                "gui.forgeborneodyssey.stone_shape.hint").getString(), rowW()), x + 20, y + 11, 0xFF9C9486, false);
    }

    private void drawRows(GuiGraphics g) {
        List<Integer> kinds = variants();
        ItemStack stone = storedStone();
        for (int i = 0; i < kinds.size(); i++) {
            int kind = kinds.get(i);
            int x = rowX();
            int y = rowY(i);
            int w = rowW();
            boolean selected = kind == sel;
            boolean hot = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + ROW_H;

            g.fill(x, y, x + w, y + ROW_H, selected ? 0xFF3A3225 : (hot ? 0xFF2C261D : 0x9915130F));
            g.fill(x, y, x + w, y + 1, 0x22FFFFFF);
            if (selected) {
                g.fill(x, y, x + 3, y + ROW_H, 0xFFB07C3C);
            }

            ItemStack out = AnvilBlockEntity.shapeResultOf(stone, kind);
            g.renderItem(out, x + 8, y + 8);
            g.renderItemDecorations(font, out, x + 8, y + 8);

            String name = out.isEmpty()
                    ? AnvilBlockEntity.shapeName(kind).getString()
                    : out.getHoverName().getString();
            g.drawString(font, fit(name, w - 40), x + 30, y + 5,
                    selected ? 0xFFFFF3DC : 0xFFE0D2B8, false);

            // 三种工具都能整，各自的下数写在一行里；顺手的那个数最小
            int[] hits = AnvilBlockEntity.shapeHitsAll(kind);
            String need = Component.translatable("gui.forgeborneodyssey.stone_shape.tool_hits",
                    hits[0], hits[1], hits[2]).getString();
            g.drawString(font, fit(need, w - 40), x + 30, y + 16, 0xFF9C9486, false);

            // 三件工具一件都没带，提前说一声，免得关掉面板白跑
            if (!hasAnyShapingTool()) {
                g.drawString(font, "!", x + w - 12, y + 6, 0xFFD9A08C, false);
            }
        }
    }

    /** 手上有没有任意一件石作工具（只认物品，不认 NBT：用旧的凿子一样算有）。 */
    private boolean hasAnyShapingTool() {
        Minecraft mc = minecraft;
        if (mc == null || mc.player == null) {
            return true;
        }
        if (AnvilBlockEntity.isShapingTool(mc.player.getOffhandItem())) {
            return true;
        }
        for (ItemStack carried : mc.player.getInventory().items) {
            if (AnvilBlockEntity.isShapingTool(carried)) {
                return true;
            }
        }
        return false;
    }

    private void drawFooter(GuiGraphics g) {
        int x = rowX();
        g.drawString(font, fit(Component.translatable(
                "gui.forgeborneodyssey.stone_shape.take_back").getString(), rowW()), x, top + PANEL_H - 44,
                0xFF7B7264, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        renderBackground(g);
        drawPanel(g, left, top, PANEL_W, PANEL_H);
        drawTitleBar(g, left, top, PANEL_W);
        drawHeader(g);
        drawRows(g);
        drawFooter(g);
        super.render(g, mouseX, mouseY, partialTick);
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
        List<Integer> kinds = variants();
        for (int i = 0; i < kinds.size(); i++) {
            int x = rowX();
            int y = rowY(i);
            int w = rowW();
            if (mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + ROW_H) {
                if (kinds.get(i) != sel) {
                    sel = kinds.get(i);
                    playClick();
                }
                return true;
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

    /** 定下样子：只把选择发给服务端，扣料与凿击都留到关掉面板之后。 */
    private void commit() {
        if (sel < 0) {
            return;
        }
        ModMessages.CHANNEL.sendToServer(new SelectStoneShapePacket(pos, sel));
        if (minecraft != null) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
