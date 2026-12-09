package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 井台铺石：围在井口外那一圈台面，一层碎石压平，比地面高两指，踩上去不打滑。
 * <p>
 * 井台不铺整块石料——夏代井口边上多是随手捡的石子夯进去，石头大小不一，
 * 这里用三块高低错开的小石面拼出一格，四格一转就看不出重复了。
 */
public class WellPavingBlock extends Block {

    // 一层薄石面 + 三块错开的小石子，都在 4 像素以下，走上去几乎不挡脚
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 3, 16),
            Block.box(1, 3, 2, 6, 5, 7),
            Block.box(9, 3, 4, 15, 4, 10),
            Block.box(4, 3, 10, 11, 5, 15)
    );

    public WellPavingBlock() {
        super(Properties.of()
                .mapColor(MapColor.STONE)
                .strength(1.5F, 6.0F)
                .sound(SoundType.STONE)
                .requiresCorrectToolForDrops());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
