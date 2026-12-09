package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 夯土楼梯：半地穴房的下沉门道、夯土台基的踏阶都靠它，一层层夯出来的土也能削出台阶。
 */
public class RammedEarthStairsBlock extends StairBlock {
    public RammedEarthStairsBlock(BlockBehaviour.Properties props) {
        super(() -> com.lwx.forgeborneodyssey.core.registration.ModBlocks.RAMMED_EARTH.get().defaultBlockState(), props);
    }

    public static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of()
                .mapColor(net.minecraft.world.level.material.MapColor.DIRT)
                .strength(1.2F, 4.0F)
                .sound(net.minecraft.world.level.block.SoundType.GRAVEL)
                .requiresCorrectToolForDrops();
    }
}
