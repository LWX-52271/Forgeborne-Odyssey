package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * 泥墙：整块高的草拌泥墙，贴图沿用矮泥墙那张 mud_wall。
 * 和矮泥墙的区别只在高矮——这个是整格，用来围圆房和长方屋。
 */
public class MudWallBlock extends Block {
    public MudWallBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .strength(0.5F)
                .sound(SoundType.GRAVEL));
    }
}
