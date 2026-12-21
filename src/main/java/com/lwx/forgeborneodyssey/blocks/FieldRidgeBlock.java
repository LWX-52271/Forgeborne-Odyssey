package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 田垄：翻起来的土垄，7 像素高（一格 16 像素约合一米，垄高约四十厘米），挡水、给庄稼扎根。
 * <p>垄是连成线的：单独一段是直垄，拐弯处是 L 形转角；四邻里的田垄决定当前是哪种。
 * 直垄沿 facing 的轴走（facing=north/south → 沿 Z，east/west → 沿 X）；
 * 转角朝 facing 对着的方向拐：facing=north 是北+东两条臂，顺时针依次轮转。
 * 孤零零一格时保持 straight，不自己消失；底下没有实地就掉。</p>
 */
public class FieldRidgeBlock extends HorizontalDirectionalBlock {

    public enum Shape implements StringRepresentable {
        STRAIGHT("straight"),
        CORNER("corner");

        private final String name;

        Shape(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);

    /** 直垄沿 Z 轴（贯通南北）/ 沿 X 轴（贯通东西）。 */
    private static final VoxelShape STRAIGHT_Z = Block.box(4.5D, 0.0D, 0.0D, 11.5D, 7.0D, 16.0D);
    private static final VoxelShape STRAIGHT_X = Block.box(0.0D, 0.0D, 4.5D, 16.0D, 7.0D, 11.5D);
    /** 转角（朝向 north 的 NE 臂）：中心到北边的一条臂 + 中心到东边的一条臂。 */
    private static final VoxelShape CORNER_NE = Shapes.or(
            Block.box(4.5D, 0.0D, 0.0D, 11.5D, 7.0D, 11.5D),
            Block.box(4.5D, 0.0D, 4.5D, 16.0D, 7.0D, 11.5D));

    private final VoxelShape[] cornerShapes = new VoxelShape[4];

    public FieldRidgeBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(SHAPE, Shape.STRAIGHT)
                .setValue(FACING, Direction.NORTH));
        for (int turns = 0; turns < 4; turns++) {
            this.cornerShapes[turns] = rotateShape(CORNER_NE, turns);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, FACING);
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

    private static boolean isRidge(BlockState state) {
        return state.getBlock() instanceof FieldRidgeBlock;
    }

    /**
     * 按四邻重新算形状/朝向：只看水平四邻的田垄。
     * 只有南北向 → 直垄（facing=north，模型沿 Z）；只有东西向 → 直垄（facing=east，模型沿 X）；
     * 两向都有 → 转角；一面都不接 → 直垄保持原朝向，转角退成直垄。
     */
    private static BlockState shapeFromNeighbors(BlockState state, BlockGetter level, BlockPos pos) {
        boolean north = isRidge(level.getBlockState(pos.north()));
        boolean east = isRidge(level.getBlockState(pos.east()));
        boolean south = isRidge(level.getBlockState(pos.south()));
        boolean west = isRidge(level.getBlockState(pos.west()));
        boolean alongZ = north || south;
        boolean alongX = east || west;
        if (alongZ && alongX) {
            Direction facing;
            if (north && east) {
                facing = Direction.NORTH;
            } else if (east && south) {
                facing = Direction.EAST;
            } else if (south && west) {
                facing = Direction.SOUTH;
            } else if (west && north) {
                facing = Direction.WEST;
            } else {
                // 三面或四面连接都会落在上面四种里的头一种；这里只是兜底
                facing = north ? Direction.NORTH : east ? Direction.EAST : south ? Direction.SOUTH : Direction.WEST;
            }
            return state.setValue(SHAPE, Shape.CORNER).setValue(FACING, facing);
        }
        if (alongZ) {
            return state.setValue(SHAPE, Shape.STRAIGHT).setValue(FACING, Direction.NORTH);
        }
        if (alongX) {
            return state.setValue(SHAPE, Shape.STRAIGHT).setValue(FACING, Direction.EAST);
        }
        if (state.getValue(SHAPE) == Shape.CORNER) {
            return state.setValue(SHAPE, Shape.STRAIGHT).setValue(FACING, Direction.NORTH);
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction horizontal = context.getHorizontalDirection();
        Direction facing = horizontal.getAxis() == Direction.Axis.X ? Direction.EAST : Direction.NORTH;
        BlockState state = this.defaultBlockState().setValue(SHAPE, Shape.STRAIGHT).setValue(FACING, facing);
        return shapeFromNeighbors(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState support = level.getBlockState(below);
        // 耕地只有 15 像素高，但田垄可以铺在其上。
        return support.is(Blocks.FARMLAND) || support.isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (!state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (direction.getAxis().isHorizontal()) {
            return shapeFromNeighbors(state, level, pos);
        }
        return state;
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
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(SHAPE) == Shape.CORNER) {
            return this.cornerShapes[turnsOf(state.getValue(FACING))];
        }
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? STRAIGHT_X : STRAIGHT_Z;
    }
}
