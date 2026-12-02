package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 金门口那两格隐形方块：坩埚摆上去之后，它们是坩埚唯一能被点到的「实体」。
 * <p>
 * 坩埚正好骑在 2×2 底座中线上，横跨两格，所以这里也是两格（{@code part=1/2}），
 * 每格只认领坩埚在自己这一格里的那一半，两半合起来才是完整的坩埚轮廓。
 * 模型仍画在竖炉那张 geo 里（由主方块的 POT blockstate 控制显隐），这两格自己渲染成空气。
 */
public class XiaFurnacePotBlock extends Block {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** 1..2：坩埚跨的那两格。 */
    public static final IntegerProperty PART = IntegerProperty.create("part", 1, 2);

    public static final int PART_COUNT = 2;

    /** 1 模型单位 = SCALE/16 格。 */
    private static final double U = XiaFurnaceShapes.SCALE / 16.0D;

    /** 正北朝向下坩埚跨的两格：主方块 −X 侧（金门那侧）第 1 格，z 分别在 0 与 1。 */
    private static final BlockPos[] NORTH_CELLS = {
            new BlockPos(-1, 0, 0),
            new BlockPos(-1, 0, 1),
    };

    /** 坩埚在「主方块 + 北朝向」坐标系里的外接盒（geo 里 crucible 的 x 24.25..29.65 / z −2.85..2.85）。 */
    private static final double[] NORTH_BOX = {
            1.0D - 29.65D * U, 0.0D, 1.0D - 2.85D * U,
            1.0D - 24.25D * U, Math.min(0.95D, 2.25D * U + 0.10D), 1.0D + 2.85D * U,
    };

    private static final VoxelShape[][] SHAPES = new VoxelShape[4][PART_COUNT];

    static {
        for (int steps = 0; steps < 4; steps++) {
            for (int part = 1; part <= PART_COUNT; part++) {
                BlockPos cell = rotateCell(steps, NORTH_CELLS[part - 1]);
                // 两格都返回**整只**坩埚的盒子（不裁格）：盯着哪一格看，框出来都是完整的坩埚，
                // 不会出现“只框到一半”或者中间多一条缝
                double[] box = rotateBox(steps, NORTH_BOX);
                SHAPES[steps][part - 1] = Shapes.box(
                        box[0] - cell.getX(), box[1], box[2] - cell.getZ(),
                        box[3] - cell.getX(), box[4], box[5] - cell.getZ()).optimize();
            }
        }
    }

    public XiaFurnacePotBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(PART, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[steps(state.getValue(FACING))][state.getValue(PART) - 1];
    }

    /** 有碰撞：坩埚才十几厘米高，做成实心也不绊脚，但能摸得到、看得到框。 */
    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        return SHAPES[steps(state.getValue(FACING))][state.getValue(PART) - 1];
    }

    @Override
    public VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SHAPES[steps(state.getValue(FACING))][state.getValue(PART) - 1];
    }

    /** 主方块坐标 → 坩埚第 part 格。 */
    public static BlockPos potPos(BlockPos mainPos, Direction facing, int part) {
        return mainPos.offset(rotateCell(steps(facing), NORTH_CELLS[clamp(part) - 1]));
    }

    /** 坩埚某格 → 主方块坐标。 */
    public static BlockPos mainPos(BlockPos pos, Direction facing, int part) {
        return pos.subtract(rotateCell(steps(facing), NORTH_CELLS[clamp(part) - 1]));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        BlockPos mainPos = mainPos(pos, state.getValue(FACING), state.getValue(PART));
        BlockState main = level.getBlockState(mainPos);
        if (!main.is(ModBlocks.XIA_FURNACE.get())) {
            return InteractionResult.PASS;
        }
        BlockEntity entity = level.getBlockEntity(mainPos);
        if (entity instanceof XiaFurnaceBlockEntity furnace) {
            return furnace.handleUse(level, mainPos, main, player, hand);
        }
        return InteractionResult.PASS;
    }

    private static int clamp(int part) {
        return Math.max(1, Math.min(PART_COUNT, part));
    }

    private static int steps(Direction facing) {
        return switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** 和 {@link XiaFurnaceBellowsBlock#cellOffset(Direction, int)} 同一套整数旋转。 */
    private static BlockPos rotateCell(int steps, BlockPos cell) {
        int x0 = cell.getX();
        int z0 = cell.getZ();
        int x1 = x0 + 1;
        int z1 = z0 + 1;
        for (int i = 0; i < steps; i++) {
            int nx0 = 2 - z1;
            int nx1 = 2 - z0;
            z0 = x0;
            z1 = x1;
            x0 = nx0;
            x1 = nx1;
        }
        return new BlockPos(x0, cell.getY(), z0);
    }

    private static double[] rotateBox(int steps, double[] box) {
        double x0 = box[0], z0 = box[2], x1 = box[3], z1 = box[5];
        for (int i = 0; i < steps; i++) {
            double nx0 = 2.0D - z1;
            double nx1 = 2.0D - z0;
            z0 = x0;
            z1 = x1;
            x0 = nx0;
            x1 = nx1;
        }
        return new double[]{x0, box[1], z0, x1, box[4], z1};
    }
}
