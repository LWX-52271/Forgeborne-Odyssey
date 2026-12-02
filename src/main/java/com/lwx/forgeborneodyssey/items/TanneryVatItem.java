package com.lwx.forgeborneodyssey.items;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/**
 * 制革槽的物品形态。
 *
 * <p>方块只有一个 {@code tannery_vat}，但物品按木板分成十件（橡木、云杉……诡异），
 * 这样背包图标和名字才对得上。物品名走 {@code item.forgeborneodyssey.tannery_vat_<wood>}，
 * 方块自己的名字仍走 {@code block.forgeborneodyssey.tannery_vat}。</p>
 */
public class TanneryVatItem extends BlockItem {

    private final String woodName;

    public TanneryVatItem(Block block, Properties properties, String woodName) {
        super(block, properties);
        this.woodName = woodName;
    }

    @Override
    public String getDescriptionId() {
        return "item.forgeborneodyssey.tannery_vat_" + woodName;
    }
}
