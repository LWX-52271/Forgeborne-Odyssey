package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 草屋顶的一片，做成「半高的原版楼梯」：底下是四像素厚的整块底托，抬起来的一层四像素厚，
 * 铺在 FACING 那一侧。上段（{@code upper=true}）把同一套几何整体抬高八像素，是另一个方块。
 *
 * <p>朝向、形状、接角全部照原版 {@code StairBlock} 的做法，一样好处是摆屋顶的直觉跟摆楼梯完全一致：
 * <ul>
 *   <li>FACING 指<b>上坡</b>（水往哪边流），和楼梯相同，不再反转；</li>
 *   <li>摆放时朝向 = 玩家看的方向，朝北摆就朝北升；</li>
 *   <li>前面一格（上坡那侧）接了垂直方向的另一片 → 外侧转角，左右按对方在顺时针还是逆时针侧定；</li>
 *   <li>后面一格（下坡那侧）接了垂直方向的另一片 → 内侧凹角（天沟）；</li>
 *   <li>邻居一变就重算，没有「自动/锁死」的属性，也就没有手动档——原版楼梯就是这样。</li>
 * </ul>
 *
 * <p>上下两段是两个方块，各自算自己的形状、只跟<b>同一种</b>相接（{@link BlockState#is(Block)}），
 * 所以想怎么接就怎么接，不会出现「上半段把下半段的转角带歪」这种事。
 *
 * <p>模型也按原版楼梯的坐标系摆：y=0 时踏步在东侧，所以 facing=east 就是 y=0，
 * 后面改 blockstate 或加模型，直接拿原版 {@code oak_stairs} 的表来对就行。
 */
public class ThatchRoofStairBlock extends HorizontalDirectionalBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    /**
     * 五种形状，语义与序列化名都照原版楼梯：直段、外侧转角（左/右）、内侧凹角（左/右）。
     *
     * <p>{@code corner} 和 {@code inner} 两个名字是旧版留下的（当时叫「转角」「凹角」），
     * 继续让它们分别表示右外侧、右内侧，旧存档里这两个值读得出来；另外两个是新增的名字。
     */
    public enum RoofShape implements StringRepresentable {
        STRAIGHT("straight"),
        OUTER_RIGHT("corner"),
        OUTER_LEFT("outer_left"),
        INNER_RIGHT("inner"),
        INNER_LEFT("inner_left");

        private final String name;

        RoofShape(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }

        public boolean isLeft() {
            return this == OUTER_LEFT || this == INNER_LEFT;
        }

        /** 镜像里左右互换。 */
        public RoofShape mirrored() {
            return switch (this) {
                case OUTER_LEFT -> OUTER_RIGHT;
                case OUTER_RIGHT -> OUTER_LEFT;
                case INNER_LEFT -> INNER_RIGHT;
                case INNER_RIGHT -> INNER_LEFT;
                case STRAIGHT -> STRAIGHT;
            };
        }
    }

    public static final EnumProperty<RoofShape> SHAPE = EnumProperty.create("shape", RoofShape.class);

    // 原版楼梯的坐标系：y=0 时上坡朝东，踏步占东半。下段四像素底托 + 四像素踏步。
    private static final VoxelShape LOWER_STRAIGHT = Shapes.or(
            Block.box(0, 0, 0, 16, 4, 16),
            Block.box(8, 4, 0, 16, 8, 16));

    private static final VoxelShape LOWER_OUTER = Shapes.or(
            Block.box(0, 0, 0, 16, 4, 16),
            Block.box(8, 4, 8, 16, 8, 16));

    private static final VoxelShape LOWER_INNER = Shapes.or(
            Block.box(0, 0, 0, 16, 4, 16),
            Block.box(8, 4, 0, 16, 8, 16),
            Block.box(0, 4, 8, 8, 8, 16));

    // 上段：同一套几何整体 +8。
    private static final VoxelShape UPPER_STRAIGHT = Shapes.or(
            Block.box(0, 8, 0, 16, 12, 16),
            Block.box(8, 12, 0, 16, 16, 16));

    private static final VoxelShape UPPER_OUTER = Shapes.or(
            Block.box(0, 8, 0, 16, 12, 16),
            Block.box(8, 12, 8, 16, 16, 16));

    private static final VoxelShape UPPER_INNER = Shapes.or(
            Block.box(0, 8, 0, 16, 12, 16),
            Block.box(8, 12, 0, 16, 16, 16),
            Block.box(0, 12, 8, 8, 16, 16));

    /**
     * 和 blockstate 里的 y 旋转同一个方向：每转一次 90°，(x,z) → (16−z, x)。
     * 这样碰撞箱和模型的 y 值永远用同一个数，不会出现「模型转了、碰撞箱没转」。
     */
    private static VoxelShape rotateShape(VoxelShape shape, int quarters) {
        VoxelShape out = shape;
        for (int i = 0; i < quarters; i++) {
            VoxelShape next = Shapes.empty();
            for (net.minecraft.world.phys.AABB box : out.toAabbs()) {
                next = Shapes.or(next, Block.box(
                        (1.0D - box.maxZ) * 16.0D, box.minY * 16.0D, box.minX * 16.0D,
                        (1.0D - box.minZ) * 16.0D, box.maxY * 16.0D, box.maxX * 16.0D));
            }
            out = next;
        }
        return out;
    }

    private final VoxelShape[] straightShapes = new VoxelShape[4];
    private final VoxelShape[] outerShapes = new VoxelShape[4];
    private final VoxelShape[] innerShapes = new VoxelShape[4];

    public ThatchRoofStairBlock(Properties props, boolean upper) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(SHAPE, RoofShape.STRAIGHT));

        VoxelShape straight = upper ? UPPER_STRAIGHT : LOWER_STRAIGHT;
        VoxelShape outer = upper ? UPPER_OUTER : LOWER_OUTER;
        VoxelShape inner = upper ? UPPER_INNER : LOWER_INNER;
        for (int q = 0; q < 4; q++) {
            this.straightShapes[q] = rotateShape(straight, q);
            this.outerShapes[q] = rotateShape(outer, q);
            this.innerShapes[q] = rotateShape(inner, q);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE);
    }

    private boolean isRoof(BlockState state) {
        return state.is(this);
    }

    /**
     * 原版 {@code StairBlock#getStairsShape} 的逐行照搬（少了 HALF 的比较——上下段是两个方块）：
     * 前面（上坡那格）是垂直方向的另一片 → 外侧转角；后面（下坡那格）是垂直方向的另一片 → 内侧凹角。
     * 左右由对方的朝向落在自己顺时针侧还是逆时针侧决定，和原版一字不差。
     */
    private RoofShape getStairsShape(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);

        BlockState front = level.getBlockState(pos.relative(facing));
        if (this.isRoof(front)) {
            Direction frontFacing = front.getValue(FACING);
            if (frontFacing.getAxis() != facing.getAxis()
                    && this.canTakeShape(state, level, pos, frontFacing.getOpposite())) {
                return frontFacing == facing.getCounterClockWise()
                        ? RoofShape.OUTER_LEFT
                        : RoofShape.OUTER_RIGHT;
            }
        }

        BlockState back = level.getBlockState(pos.relative(facing.getOpposite()));
        if (this.isRoof(back)) {
            Direction backFacing = back.getValue(FACING);
            if (backFacing.getAxis() != facing.getAxis()
                    && this.canTakeShape(state, level, pos, backFacing)) {
                return backFacing == facing.getCounterClockWise()
                        ? RoofShape.INNER_LEFT
                        : RoofShape.INNER_RIGHT;
            }
        }

        return RoofShape.STRAIGHT;
    }

    /**
     * 原版 {@code StairBlock#canTakeShape}：要成角的那一侧外面，不能再是一片朝向跟自己一样的屋顶，
     * 否则那是一排顺着走的直段，插个转角反而把形状顶出去。
     */
    private boolean canTakeShape(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        BlockState beyond = level.getBlockState(pos.relative(side));
        return !this.isRoof(beyond) || beyond.getValue(FACING) != state.getValue(FACING);
    }

    /**
     * 跟原版楼梯一样：朝向 = 玩家看的方向（上坡朝前），摆下去时先按四周邻居算一次形状。
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection());
        return state.setValue(SHAPE, this.getStairsShape(state, context.getLevel(), context.getClickedPos()));
    }

    /**
     * 邻居一变就重算，和原版楼梯一致。形状只看邻居的 FACING（不看邻居的 SHAPE），
     * 所以不会出现两块互相推着改、转个没完的情况。
     */
    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return state.setValue(SHAPE, this.getStairsShape(state, level, pos));
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /**
     * 和原版楼梯一样：镜像轴跟朝向轴对得上时，先转 180° 再把左右变体互换；
     * 其余情况交给默认实现（只转朝向）。
     */
    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        Direction facing = state.getValue(FACING);
        boolean swapsSides = (mirror == Mirror.LEFT_RIGHT && facing.getAxis() == Direction.Axis.Z)
                || (mirror == Mirror.FRONT_BACK && facing.getAxis() == Direction.Axis.X);
        if (!swapsSides) {
            return super.mirror(state, mirror);
        }
        return state.rotate(Rotation.CLOCKWISE_180).setValue(SHAPE, state.getValue(SHAPE).mirrored());
    }

    /**
     * 模型 y 值的旋转份数，和 blockstate 里那张原版表一一对应：
     * straigh / corner / inner 用 y=90×朝向份数（东 0、南 1、西 2、北 3）；
     * 两个「左」变体在原版表里是 y−90，所以份数再减一。
     */
    private static int quarters(BlockState state) {
        int base = switch (state.getValue(FACING)) {
            case EAST -> 0;
            case SOUTH -> 1;
            case WEST -> 2;
            default -> 3;
        };
        return state.getValue(SHAPE).isLeft() ? (base + 3) & 3 : base;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int q = quarters(state);
        return switch (state.getValue(SHAPE)) {
            case STRAIGHT -> this.straightShapes[q];
            case OUTER_LEFT, OUTER_RIGHT -> this.outerShapes[q];
            case INNER_LEFT, INNER_RIGHT -> this.innerShapes[q];
        };
    }
}
