package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * 白灰泥墙：浅暖灰白的草拌泥/白灰抹面墙，等级高于黄泥 mud_wall 与木骨泥墙 wattle_daub_wall，
 * 给二里头式高等级宫殿、宗庙的院墙与房身用。整格实心，外观由 pale_daub_wall 贴图给出。
 */
public class PaleDaubWallBlock extends Block {
    public PaleDaubWallBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.SAND)
                .strength(1.5F, 3.0F)
                .sound(SoundType.WOOD));
    }
}
