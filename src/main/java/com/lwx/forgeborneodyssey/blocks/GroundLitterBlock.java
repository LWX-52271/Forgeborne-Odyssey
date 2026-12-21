package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 贴地的一层碎屑：灰烬、碎陶堆。只有两像素厚，踩上去不当障碍，也不挡视线。
 */
public class GroundLitterBlock extends Block {

    private final VoxelShape shape;

    public GroundLitterBlock(MapColor color, SoundType sound, int heightInPixels) {
        super(Properties.of()
                .mapColor(color)
                .strength(0.3F)
                .sound(sound)
                .noOcclusion()
                .noLootTable());
        this.shape = Block.box(0.0D, 0.0D, 0.0D, 16.0D, heightInPixels, 16.0D);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }
}
