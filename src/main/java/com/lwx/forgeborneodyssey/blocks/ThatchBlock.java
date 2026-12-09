package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 茅草块：一捆压实的茅草，屋顶的正文，也能当墙裙和铺地。
 */
public class ThatchBlock extends Block {
    public ThatchBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    public static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of()
                .mapColor(net.minecraft.world.level.material.MapColor.COLOR_YELLOW)
                .strength(0.6F, 0.8F)
                .sound(net.minecraft.world.level.block.SoundType.GRASS);
    }
}
