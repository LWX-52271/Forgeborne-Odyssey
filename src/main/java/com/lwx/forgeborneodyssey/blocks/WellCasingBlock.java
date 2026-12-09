package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 小井的井壁：一格见方的井筒，四面各贴一层薄木框，中间是空的。
 * <p>
 * 大井用转角块拼 2x2 的井字框，小井一格见方放不下转角块，就用这个四面贴边的方框，
 * 一层层叠下去护住井壁。木框同样能爬。
 */
public class WellCasingBlock extends Block {

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 2.0D),
            Block.box(0.0D, 0.0D, 14.0D, 16.0D, 16.0D, 16.0D),
            Block.box(0.0D, 0.0D, 2.0D, 2.0D, 16.0D, 14.0D),
            Block.box(14.0D, 0.0D, 2.0D, 16.0D, 16.0D, 14.0D));

    public WellCasingBlock(Properties properties) {
        super(properties);
    }

    public static Properties props() {
        return Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F, 3.0F)
                .sound(SoundType.LADDER)
                .noOcclusion();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return true;
    }
}
