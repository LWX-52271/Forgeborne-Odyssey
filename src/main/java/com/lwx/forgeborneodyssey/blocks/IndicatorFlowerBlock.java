package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.tags.BlockTags;

/**
 * Phase 5（P5-4）：矿化指示植物（geobotanical indicator）。
 * <p>
 * 同一株植物按下方矿床的主导金属呈现不同花色：铜矿蓝绿、金矿金黄、
 * 铅锌矿紫罗兰、铁（BIF）锈红。花色由 block state 决定，随矿床类型生成，
 * 与 {@link com.lwx.forgeborneodyssey.world.IndicatorFlowerFeature} 配合使用。
 */
public class IndicatorFlowerBlock extends BushBlock {

    public enum Metal implements StringRepresentable {
        COPPER("copper", 0x67C1A5),
        GOLD("gold", 0xE3C03C),
        LEAD_ZINC("lead_zinc", 0x9B7FCB),
        IRON("iron", 0xB5744E);

        private final String name;
        private final int color;

        Metal(String name, int color) {
            this.name = name;
            this.color = color;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public int color() {
            return color;
        }
    }

    public static final EnumProperty<Metal> METAL = EnumProperty.create("metal", Metal.class);

    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 13.0, 13.0);

    public IndicatorFlowerBlock() {
        super(Properties.of()
            .noCollission()
            .instabreak()
            .offsetType(OffsetType.XZ));
        this.registerDefaultState(this.stateDefinition.any().setValue(METAL, Metal.COPPER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(METAL);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT)
            || state.is(BlockTags.SAND)
            || state.is(BlockTags.BASE_STONE_OVERWORLD)
            || state.is(Blocks.GRAVEL)
            || state.is(Blocks.CLAY)
            || state.is(Blocks.MOSS_BLOCK);
    }
}
