package com.lwx.forgeborneodyssey.client.screen;

import com.lwx.forgeborneodyssey.menu.MoldCarvingMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/** 捏模的界面：左栏铜器母模五种，右栏陶坯八种，右边写着这一件要吃几份范料。 */
public class MoldCarvingScreen extends AbstractContainerScreen<MoldCarvingMenu> {

    private static final int ROW_HEIGHT = 18;
    private static final int ROW_TOP = 34;
    private static final int MARGIN = 6;
    private static final int COLUMN_WIDTH = 112;
    private static final int MASTER_COLUMN_X = MARGIN;
    private static final int POTTERY_COLUMN_X = MARGIN + COLUMN_WIDTH + 6;
    /** 料不够时在本屏底部弹一句话——用动作栏会被界面遮住，玩家看不见。 */
    private static final long HINT_MILLIS = 2200L;

    private Component hint;
    private long hintUntil;
    /** 上一次听到的刻数，用来每十刻敲一声。 */
    private int lastCarveTicks = -1;

    public MoldCarvingScreen(MoldCarvingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = POTTERY_COLUMN_X + COLUMN_WIDTH + MARGIN;
        int potteryRows = MoldCarvingMenu.ROWS.length - MoldCarvingMenu.MASTER_ROWS;
        this.imageHeight = ROW_TOP + potteryRows * ROW_HEIGHT + 14;
        this.inventoryLabelY = this.imageHeight + 100;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xC0140E08);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + 1, 0xFF6B4A2A);
        graphics.fill(leftPos + 1, topPos + imageHeight - 1, leftPos + imageWidth - 1,
                topPos + imageHeight, 0xFF6B4A2A);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);

        int have = menu.getHeldClay();
        int carvingIndex = menu.getCarvingIndex() - 1;
        boolean carving = menu.isCarving();

        // 两栏的小标题
        graphics.drawString(font, Component.translatable(
                        "container.forgeborneodyssey.mold_carving.section.master"),
                leftPos + MASTER_COLUMN_X + 2, topPos + 22, 0xB08A5A);
        graphics.drawString(font, Component.translatable(
                        "container.forgeborneodyssey.mold_carving.section.pottery"),
                leftPos + POTTERY_COLUMN_X + 2, topPos + 22, 0xB08A5A);

        for (int i = 0; i < MoldCarvingMenu.ROWS.length; i++) {
            MoldCarvingMenu.Row row = MoldCarvingMenu.ROWS[i];
            int x = rowX(i);
            int y = rowY(i);
            boolean hovered = isInsideRow(mouseX, mouseY, x, y) && !carving;
            boolean enough = have >= row.cost;
            boolean busyRow = carving && i == carvingIndex;

            graphics.fill(x, y, x + COLUMN_WIDTH, y + ROW_HEIGHT - 2,
                    hovered ? 0x66B07A3C : 0x30000000);

            graphics.renderItem(row.icon(), x + 2, y);

            Component cost = Component.translatable(
                    "container.forgeborneodyssey.mold_carving.cost", row.cost);
            int nameRoom = COLUMN_WIDTH - 22 - font.width(cost) - 4;
            int nameColor = carving && !busyRow ? 0x7A6A58 : 0xE8C89A;
            // 名字长了就截断，别压到右边的份数上
            graphics.drawString(font, font.plainSubstrByWidth(row.label().getString(), nameRoom),
                    x + 20, y + 4, nameColor);
            graphics.drawString(font, cost, x + COLUMN_WIDTH - 4 - font.width(cost),
                    y + 4, enough ? 0x9BD37A : 0xC05A46);

            // 正在捏的那一行：行底长出一条进度
            if (busyRow) {
                int full = COLUMN_WIDTH - 2;
                int filled = (int) Math.round(full
                        * (double) menu.getCarveTicks() / Math.max(1, menu.getCarveTotal()));
                graphics.fill(x, y + ROW_HEIGHT - 6, x + full, y + ROW_HEIGHT - 3, 0x40000000);
                graphics.fill(x, y + ROW_HEIGHT - 6, x + filled, y + ROW_HEIGHT - 3, 0xFFD9A441);
            }
        }

        // 底部一行：捏制中就报进度，否则平时报主手有多少范料，料不够就报那句话
        int percent = menu.getCarveTotal() <= 0 ? 0
                : Math.min(100, menu.getCarveTicks() * 100 / menu.getCarveTotal());
        boolean showingHint = hint != null && Util.getMillis() < hintUntil;
        if (carving) {
            graphics.drawString(font, Component.translatable(
                            "container.forgeborneodyssey.mold_carving.progress", percent),
                    leftPos + MARGIN, topPos + imageHeight - 12, 0xD9A441);
        } else if (showingHint) {
            graphics.drawString(font, hint, leftPos + MARGIN, topPos + imageHeight - 12, 0xE07050);
        } else {
            graphics.drawString(font, Component.translatable(
                            "container.forgeborneodyssey.mold_carving.clay", have),
                    leftPos + MARGIN, topPos + imageHeight - 12, 0xC8B49A);
        }

        // 捏制中每十刻出一声，音高随进度微升
        int ticks = menu.getCarveTicks();
        if (carving) {
            if (ticks != lastCarveTicks && ticks % 10 == 5 && minecraft != null) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                        SoundEvents.STONE_HIT, 0.18F, 0.95F + (ticks % 40) * 0.004F));
            }
            lastCarveTicks = ticks;
        } else {
            lastCarveTicks = -1;
        }
    }

    private int rowY(int index) {
        int local = MoldCarvingMenu.ROWS[index].pottery
                ? index - MoldCarvingMenu.MASTER_ROWS : index;
        return topPos + ROW_TOP + local * ROW_HEIGHT;
    }

    private int rowX(int index) {
        return leftPos + (MoldCarvingMenu.ROWS[index].pottery ? POTTERY_COLUMN_X : MASTER_COLUMN_X);
    }

    private boolean isInsideRow(double mouseX, double mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + COLUMN_WIDTH
                && mouseY >= y && mouseY < y + ROW_HEIGHT - 2;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < MoldCarvingMenu.ROWS.length; i++) {
            if (!isInsideRow(mouseX, mouseY, rowX(i), rowY(i))) continue;

            // 正在捏就别再点了（换型得等它捏完）
            if (menu.isCarving()) {
                hint = Component.translatable(
                        "container.forgeborneodyssey.mold_carving.busy");
                hintUntil = Util.getMillis() + HINT_MILLIS;
                return true;
            }

            // 先在本地拦一道：料不够就直接在本屏底部报，别等动作栏（会被界面遮住）
            int cost = MoldCarvingMenu.ROWS[i].cost;
            if (menu.getHeldClay() < cost) {
                hint = Component.translatable(
                        "container.forgeborneodyssey.mold_carving.short", cost);
                hintUntil = Util.getMillis() + HINT_MILLIS;
                if (minecraft != null) {
                    // NOTE_BLOCK_BASS 在 1.20.1 是 Holder<SoundEvent>，取出来再交给 forUI
                    minecraft.getSoundManager().play(
                            SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.get(), 0.7F));
                }
                return true;
            }
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
