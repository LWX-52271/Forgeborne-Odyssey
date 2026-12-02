package com.lwx.forgeborneodyssey.items;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

/**
 * 木工墩的物品形态。
 *
 * <p>方块只有一个 {@code carpentry_stump}，但物品按木头分成十件（橡木、云杉……诡异），
 * 这样背包图标和名字才对得上。物品名走 {@code item.forgeborneodyssey.carpentry_stump_<wood>}，
 * 方块自己的名字仍走 {@code block.forgeborneodyssey.carpentry_stump}。</p>
 */
public class StumpBlockItem extends BlockItem {

    private final String woodName;

    public StumpBlockItem(Block block, Properties properties, String woodName) {
        super(block, properties);
        this.woodName = woodName;
    }

    @Override
    public String getDescriptionId() {
        return "item.forgeborneodyssey.carpentry_stump_" + woodName;
    }
}
