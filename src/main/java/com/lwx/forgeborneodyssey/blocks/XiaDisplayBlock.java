package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * D5 夏都复原：单箱碰撞、无遮挡的静态陈设方块（青铜礼器、白陶、玉器、漆盘、坩埚等）。
 * 模型与贴图走普通 block model JSON，不需要方块实体；碰撞与选取共用外形。
 */
public class XiaDisplayBlock extends Block {

    private final VoxelShape shape;

    public XiaDisplayBlock(Properties properties, double x0, double y0, double z0,
                           double x1, double y1, double z1) {
        super(properties);
        this.shape = Block.box(x0, y0, z0, x1, y1, z1);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shape;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
