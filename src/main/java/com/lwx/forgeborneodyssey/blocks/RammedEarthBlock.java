package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * 夯土：湿黄土一层层夯打出来的墙体和台基。
 * <p>
 * 侧面留着一道道夯层，跟草拌泥抹出来的墙裙一眼就能分开。
 */
public class RammedEarthBlock extends Block {

    public RammedEarthBlock(Properties properties) {
        super(properties);
    }

    public static Properties props() {
        return Properties.of()
                .mapColor(MapColor.DIRT)
                .strength(1.2F, 4.0F)
                .sound(SoundType.GRAVEL)
                .requiresCorrectToolForDrops();
    }
}
