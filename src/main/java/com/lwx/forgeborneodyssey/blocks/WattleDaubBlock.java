package com.lwx.forgeborneodyssey.blocks;

import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/**
 * 木骨泥墙板（{@code wattle_daub_wall}）：半格厚的草拌泥墙板，四向可接成连续的墙（仿 {@code WoodenFenceBlock} 的连接态）。
 * <p>每格中心是一根旧木骨柱（4..12 × 0..16 × 4..12），朝有连接的一侧伸出板臂直到格边；
 * 孤立一格时只剩中心的 8×8 板桩。除同类墙板外，也与柱础、木柱、木门、草门相邻时伸臂相接，
 * 避免墙与柱/门之间露出单根木骨（看起来像镂空）。模型见 {@code models/block/wattle_daub_wall_*.json}。
 * <p>旧的整块泥墙 {@code wattle_daub} 仍保持普通方块不变，旧存档与旧屋模板不受影响。
 */
public class WattleDaubBlock extends Block {

    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;

    private static final Map<Direction, BooleanProperty> PROPERTY_BY_DIRECTION = ImmutableMap.of(
            Direction.NORTH, NORTH,
            Direction.EAST, EAST,
            Direction.SOUTH, SOUTH,
            Direction.WEST, WEST);

    /** 中心柱：4..12 × 0..16 × 4..12。 */
    private static final VoxelShape POST = Block.box(4.0D, 0.0D, 4.0D, 12.0D, 16.0D, 12.0D);
    private static final VoxelShape ARM_NORTH = Block.box(4.0D, 0.0D, 0.0D, 12.0D, 16.0D, 8.0D);
    private static final VoxelShape ARM_SOUTH = Block.box(4.0D, 0.0D, 8.0D, 12.0D, 16.0D, 16.0D);
    private static final VoxelShape ARM_WEST = Block.box(0.0D, 0.0D, 4.0D, 8.0D, 16.0D, 12.0D);
    private static final VoxelShape ARM_EAST = Block.box(8.0D, 0.0D, 4.0D, 16.0D, 16.0D, 12.0D);

    /** 按下标取外形：bit0=north，bit1=east，bit2=south，bit3=west。 */
    private final VoxelShape[] shapeByMask = new VoxelShape[16];

    public WattleDaubBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, Boolean.FALSE)
                .setValue(EAST, Boolean.FALSE)
                .setValue(SOUTH, Boolean.FALSE)
                .setValue(WEST, Boolean.FALSE));
        for (int mask = 0; mask < 16; mask++) {
            VoxelShape shape = POST;
            if ((mask & 1) != 0) {
                shape = Shapes.or(shape, ARM_NORTH);
            }
            if ((mask & 2) != 0) {
                shape = Shapes.or(shape, ARM_EAST);
            }
            if ((mask & 4) != 0) {
                shape = Shapes.or(shape, ARM_SOUTH);
            }
            if ((mask & 8) != 0) {
                shape = Shapes.or(shape, ARM_WEST);
            }
            this.shapeByMask[mask] = shape;
        }
    }

    public static Properties props() {
        return Properties.of()
                .mapColor(MapColor.DIRT)
                .strength(1.2F, 3.0F)
                .sound(SoundType.WOOD)
                .noOcclusion();
    }

    /** 相邻方块是否应当与墙板相接（伸臂到格边）：同类墙板、柱础、木柱、木门、草门。 */
    public static boolean connectsTo(BlockState neighbor) {
        Block b = neighbor.getBlock();
        return b instanceof WattleDaubBlock
                || b instanceof PostBaseBlock
                || b instanceof TimberPillarBlock
                || b instanceof WoodenDoubleDoorBlock
                || b instanceof StrawDoorBlock;
    }

    private int maskOf(BlockState state) {
        int mask = 0;
        if (state.getValue(NORTH)) {
            mask |= 1;
        }
        if (state.getValue(EAST)) {
            mask |= 2;
        }
        if (state.getValue(SOUTH)) {
            mask |= 4;
        }
        if (state.getValue(WEST)) {
            mask |= 8;
        }
        return mask;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapeByMask[this.maskOf(state)];
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        return this.defaultBlockState()
                .setValue(NORTH, connectsTo(level.getBlockState(pos.north())))
                .setValue(EAST, connectsTo(level.getBlockState(pos.east())))
                .setValue(SOUTH, connectsTo(level.getBlockState(pos.south())))
                .setValue(WEST, connectsTo(level.getBlockState(pos.west())));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis().isHorizontal()) {
            return state.setValue(PROPERTY_BY_DIRECTION.get(direction), connectsTo(neighborState));
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        switch (rotation) {
            case CLOCKWISE_180:
                return state.setValue(NORTH, state.getValue(SOUTH))
                        .setValue(EAST, state.getValue(WEST))
                        .setValue(SOUTH, state.getValue(NORTH))
                        .setValue(WEST, state.getValue(EAST));
            case COUNTERCLOCKWISE_90:
                return state.setValue(NORTH, state.getValue(EAST))
                        .setValue(EAST, state.getValue(SOUTH))
                        .setValue(SOUTH, state.getValue(WEST))
                        .setValue(WEST, state.getValue(NORTH));
            case CLOCKWISE_90:
                return state.setValue(NORTH, state.getValue(WEST))
                        .setValue(EAST, state.getValue(NORTH))
                        .setValue(SOUTH, state.getValue(EAST))
                        .setValue(WEST, state.getValue(SOUTH));
            default:
                return state;
        }
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        switch (mirror) {
            case LEFT_RIGHT:
                return state.setValue(NORTH, state.getValue(SOUTH)).setValue(SOUTH, state.getValue(NORTH));
            case FRONT_BACK:
                return state.setValue(EAST, state.getValue(WEST)).setValue(WEST, state.getValue(EAST));
            default:
                return state;
        }
    }
}
