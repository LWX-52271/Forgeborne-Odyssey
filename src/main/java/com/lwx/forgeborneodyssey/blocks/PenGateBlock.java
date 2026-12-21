package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 栏门：插在圈栏线上的木栅门。
 * <p>两侧各立一根 2x3 像素的铰柱（高 14），两扇 2 像素厚的门板挂在柱上、关时在中线（x=8）合拢。
 * 空手/拿东西右击都切换开关（潜行右击不切，留给放方块），开合播放栅栏门的声响。
 * 打开时每扇门板各自绕一侧铰柱的实际转轴（朝向 north 时分别为 x=0.75/z=8.25 与
 * x=15.25/z=8.25）刚性转 90°，向南摆到格边（南侧 z 9.5..15.5），中间 x 2..14 让出通道——
 * 和原版栅栏门一样是绕侧铰链推开，而不是整块板绕格心转成屏风。</p>
 */
public class PenGateBlock extends HorizontalDirectionalBlock {

    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    /** 关闭 / 打开时（朝向 north）的形状：铰柱 + 合拢的两扇门板 / 铰柱 + 摆向南侧的两扇门板。 */
    private static final VoxelShape CLOSED_NORTH = Shapes.or(
            Block.box(0.0D, 0.0D, 6.5D, 2.0D, 14.0D, 9.5D),
            Block.box(14.0D, 0.0D, 6.5D, 16.0D, 14.0D, 9.5D),
            Block.box(2.0D, 1.0D, 7.0D, 8.0D, 13.0D, 9.0D),
            Block.box(8.0D, 1.0D, 7.0D, 14.0D, 13.0D, 9.0D));
    private static final VoxelShape OPEN_NORTH = Shapes.or(
            Block.box(0.0D, 0.0D, 6.5D, 2.0D, 14.0D, 9.5D),
            Block.box(14.0D, 0.0D, 6.5D, 16.0D, 14.0D, 9.5D),
            Block.box(0.0D, 1.0D, 9.5D, 2.0D, 13.0D, 15.5D),
            Block.box(14.0D, 1.0D, 9.5D, 16.0D, 13.0D, 15.5D));

    private final VoxelShape[] closedShapes = new VoxelShape[4];
    private final VoxelShape[] openShapes = new VoxelShape[4];

    public PenGateBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(OPEN, Boolean.FALSE));
        for (int turns = 0; turns < 4; turns++) {
            this.closedShapes[turns] = rotateShape(CLOSED_NORTH, turns);
            this.openShapes[turns] = rotateShape(OPEN_NORTH, turns);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    /** 绕竖轴顺时针转 quarter 个 90 度，与 blockstate 的 y 旋转一致。 */
    private static VoxelShape rotateShape(VoxelShape base, int quarter) {
        int turns = ((quarter % 4) + 4) % 4;
        if (turns == 0) {
            return base;
        }
        VoxelShape result = Shapes.empty();
        for (AABB start : base.toAabbs()) {
            AABB box = start;
            for (int i = 0; i < turns; i++) {
                double x1 = 1.0D - box.maxZ;
                double x2 = 1.0D - box.minZ;
                double z1 = box.minX;
                double z2 = box.maxX;
                box = new AABB(x1, box.minY, z1, x2, box.maxY, z2);
            }
            result = Shapes.or(result, Shapes.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ));
        }
        return result;
    }

    /** 朝向 → 模型 y 旋转的圈数：north=0, east=1, south=2, west=3。 */
    private static int turnsOf(Direction facing) {
        return switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        // 两侧有栅栏就顺着栅栏线架门，否则按玩家朝向（对着门的方向）立
        boolean alongX = WoodenFenceBlock.connectsTo(context.getLevel().getBlockState(pos.east()))
                || WoodenFenceBlock.connectsTo(context.getLevel().getBlockState(pos.west()));
        boolean alongZ = WoodenFenceBlock.connectsTo(context.getLevel().getBlockState(pos.north()))
                || WoodenFenceBlock.connectsTo(context.getLevel().getBlockState(pos.south()));
        Direction facing;
        if (alongX && !alongZ) {
            facing = Direction.NORTH;
        } else if (alongZ && !alongX) {
            facing = Direction.EAST;
        } else {
            facing = context.getHorizontalDirection();
        }
        return this.defaultBlockState().setValue(FACING, facing).setValue(OPEN, Boolean.FALSE);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            boolean open = state.getValue(OPEN);
            level.setBlock(pos, state.setValue(OPEN, !open), 10);
            level.playSound(null, pos, open ? SoundEvents.FENCE_GATE_CLOSE : SoundEvents.FENCE_GATE_OPEN,
                    SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int turns = turnsOf(state.getValue(FACING));
        return state.getValue(OPEN) ? this.openShapes[turns] : this.closedShapes[turns];
    }
}
