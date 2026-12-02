package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 贴在竖炉鼓风口上的带管鼓风皮囊：占 2×2 格（横向两格、纵深两格），把陶管和囊体完整罩住。
 * 四格都不可见（几何在竖炉模型里由主方块渲染），只负责碰撞、准星框和「压一下」。
 * <p>
 * 皮囊模型是绕炉子中心转的，所以这四格的位置随炉子朝向变：正北是主方块正前方两块两格深，
 * 正东要整体错开（因为主方块在 2×2 底座的一个角上）。
 */
public class XiaFurnaceBellowsBlock extends Block {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    /** 皮囊占 4 格：part = 1 + 横向(0/1) + 纵深(0/1) * 2，part 1~2 贴着炉子，3~4 再往外一格。 */
    public static final int PART_COUNT = 4;
    public static final IntegerProperty PART = IntegerProperty.create("part", 1, PART_COUNT);

    /** 1 模型单位 = SCALE/16 格；下面所有包围盒都直接按模型量到的值换算（正北朝向、相对主方块）。 */
    private static final double U = XiaFurnaceShapes.SCALE / 16.0D;
    /** 模型原点在 2×2 底座中心，也就是主方块的 (1,1) 那条竖棱。 */
    private static final double C = 1.0D;

    // 下面所有数值都是拿当前这具皮囊（geo 里 40 + 84 个 cube）现量的，别再抄上一版那组
    // x −12.40~7.20、y −8.95~10.65，比现在的囊体宽出好几个模型单位。
    // 另外：模型 x+ 与世界 x+ 是反的（Blockbench 里是站在正面看的），所以囊体的两个 x 端点要镜像着写，
    // 不然皮囊会挂到另一只手去。

    /** 陶管：模型单位 x ±1.33、y 6.95~8.90、z −27.50~−16.15。 */
    private static final double NECK_X0 = C - 1.33D * U;
    private static final double NECK_X1 = C + 1.33D * U;
    private static final double NECK_Y0 = 6.95D * U;
    private static final double NECK_Y1 = 8.90D * U;
    private static final double NECK_Z0 = C - 27.50D * U;
    private static final double NECK_Z1 = C - 16.15D * U;

    /** 囊体：模型单位 x −7.70~3.50（镜像后落在世界 +x 一侧）、y 1.10~9.91、z −45.60~−25.24。 */
    private static final double BAG_X0 = C - 3.50D * U;
    private static final double BAG_X1 = C + 7.70D * U;
    private static final double BAG_Y0 = 1.10D * U;
    private static final double BAG_Y1 = 9.91D * U;
    private static final double BAG_Z0 = C - 45.60D * U;
    private static final double BAG_Z1 = C - 25.24D * U;

    /** [朝向步数][part-1]：指示框/准星用的粗盒（陶管+囊体各一个） */
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][PART_COUNT];

    /** [朝向步数][part-1]：只给碰撞用，只留陶管那侧一条窄盒，宽的那半边不拦人 */
    private static final VoxelShape[][] COLLISION_SHAPES = new VoxelShape[4][PART_COUNT];

    /**
     * [朝向步数][part-1]：准星框用的整个皮囊（陶管+囊体）外接盒，故意不按格切开。
     * 以前按格切，四格各自画一次框，格与格之间就多出内部边（陶管与囊体交界那条线）；
     * 现在不管指到哪一格，都返回同一个盒子，框出来就是一个完整的轮廓。
     */
    private static final VoxelShape[][] OUTLINE_SHAPES = new VoxelShape[4][PART_COUNT];

    static {
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            int steps = steps(facing);
            for (int part = 1; part <= PART_COUNT; part++) {
                VoxelShape shape = cellSlice(steps, part, NECK_X0, NECK_Y0, NECK_Z0, NECK_X1, NECK_Y1, NECK_Z1);
                shape = merge(shape, cellSlice(steps, part, BAG_X0, BAG_Y0, BAG_Z0, BAG_X1, BAG_Y1, BAG_Z1));
                SHAPES[steps][part - 1] = shape == null ? Shapes.empty() : shape.optimize();

                double[] narrow = union(null, steps, part, NECK_X0, 0.0D, BAG_Z0, NECK_X1, NECK_Y1, NECK_Z1);
                COLLISION_SHAPES[steps][part - 1] = narrow == null ? Shapes.empty()
                        : Shapes.box(narrow[0], narrow[1], narrow[2], narrow[3], narrow[4], narrow[5]);

                // 准星框：整个皮囊一个盒子，不按格切，也就没有内部那条线
                BlockPos cell = cellOffset(steps, part);
                double cx = cell.getX();
                double cz = cell.getZ();
                double ox0 = Math.min(NECK_X0, BAG_X0);
                double ox1 = Math.max(NECK_X1, BAG_X1);
                double oz0 = Math.min(NECK_Z0, BAG_Z0);
                double oz1 = Math.max(NECK_Z1, BAG_Z1);
                double[] whole = rotateBox(steps, ox0, 0.0D, oz0, ox1, BAG_Y1, oz1);
                OUTLINE_SHAPES[steps][part - 1] = Shapes.box(whole[0] - cx, whole[1], whole[2] - cz,
                        whole[3] - cx, whole[4], whole[5] - cz).optimize();
            }
        }
    }

    /** 只把包围盒按朝向转过去，不裁格（准星框要用整个皮囊）。 */
    private static double[] rotateBox(int steps, double x0, double y0, double z0,
                                      double x1, double y1, double z1) {
        for (int i = 0; i < steps; i++) {
            double nx0 = 2.0D - z1;
            double nx1 = 2.0D - z0;
            z0 = x0;
            z1 = x1;
            x0 = nx0;
            x1 = nx1;
        }
        return new double[]{x0, y0, z0, x1, y1, z1};
    }

    private static VoxelShape merge(VoxelShape base, VoxelShape piece) {
        if (piece == null) return base;
        return base == null ? piece : Shapes.or(base, piece);
    }

    /**
     * 把一个（正北朝向的）包围盒按朝向转到世界坐标，再裁到指定那一格里。
     * 陶管与囊体分别切、分别保留形状：合起来的「外接粗盒」会把两件之间的空气也算进去，
     * 准星上就会多出一个框住空气的方块。
     */
    private static VoxelShape cellSlice(int steps, int part,
                                        double x0, double y0, double z0, double x1, double y1, double z1) {
        for (int i = 0; i < steps; i++) {
            double nx0 = 2.0D - z1;
            double nx1 = 2.0D - z0;
            z0 = x0;
            z1 = x1;
            x0 = nx0;
            x1 = nx1;
        }
        BlockPos cell = cellOffset(steps, part);
        double cx = cell.getX();
        double cz = cell.getZ();

        double ix0 = Math.max(x0, cx);
        double ix1 = Math.min(x1, cx + 1.0D);
        double iy0 = Math.max(y0, 0.0D);
        double iy1 = Math.min(y1, 1.0D);
        double iz0 = Math.max(z0, cz);
        double iz1 = Math.min(z1, cz + 1.0D);
        if (ix1 - ix0 < 1.0E-4 || iy1 - iy0 < 1.0E-4 || iz1 - iz0 < 1.0E-4) {
            return null;
        }
        return Shapes.box(ix0 - cx, iy0, iz0 - cz, ix1 - cx, iy1, iz1 - cz);
    }

    /**
     * 把一个（正北朝向的）包围盒按朝向转到世界坐标，裁到指定那一格；同一格里的陶管和囊体
     * 只取一个并起来的外接粗盒——碰撞箱/准星框求「大致贴合」，不跟着模型逐面扣细节。
     */
    private static double[] union(double[] acc, int steps, int part,
                                  double x0, double y0, double z0, double x1, double y1, double z1) {
        for (int i = 0; i < steps; i++) {
            double nx0 = 2.0D - z1;
            double nx1 = 2.0D - z0;
            z0 = x0;
            z1 = x1;
            x0 = nx0;
            x1 = nx1;
        }
        BlockPos cell = cellOffset(steps, part);
        double cx = cell.getX();
        double cz = cell.getZ();

        double ix0 = Math.max(x0, cx) - cx;
        double ix1 = Math.min(x1, cx + 1.0D) - cx;
        double iy0 = Math.max(y0, 0.0D);
        double iy1 = Math.min(y1, 1.0D);
        double iz0 = Math.max(z0, cz) - cz;
        double iz1 = Math.min(z1, cz + 1.0D) - cz;
        if (ix1 <= ix0 || iy1 <= iy0 || iz1 <= iz0) {
            return acc;
        }
        if (acc == null) {
            return new double[]{ix0, iy0, iz0, ix1, iy1, iz1};
        }
        acc[0] = Math.min(acc[0], ix0);
        acc[1] = Math.min(acc[1], iy0);
        acc[2] = Math.min(acc[2], iz0);
        acc[3] = Math.max(acc[3], ix1);
        acc[4] = Math.max(acc[4], iy1);
        acc[5] = Math.max(acc[5], iz1);
        return acc;
    }

    public XiaFurnaceBellowsBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(PART, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** 朝北是 0 步，往东转一次 90°。 */
    private static int steps(Direction facing) {
        return switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** 皮囊某一格相对主方块的位置（正北是主方块正前方的 2×2 块）。 */
    public static BlockPos cellOffset(Direction facing, int part) {
        return cellOffset(steps(facing), part);
    }

    private static BlockPos cellOffset(int steps, int part) {
        int index = Math.max(1, Math.min(PART_COUNT, part)) - 1;
        int x0 = index & 1;
        int z0 = -1 - (index >> 1);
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
        return new BlockPos(x0, 0, z0);
    }

    /** 主方块坐标 → 皮囊某一格。 */
    public static BlockPos bellowsPos(BlockPos mainPos, Direction facing, int part) {
        return mainPos.offset(cellOffset(facing, part));
    }

    /** 皮囊某一格 → 主方块坐标。 */
    public static BlockPos mainPos(BlockPos pos, Direction facing, int part) {
        return pos.subtract(cellOffset(facing, part));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE_SHAPES[steps(state.getValue(FACING))][state.getValue(PART) - 1];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPES[steps(state.getValue(FACING))][state.getValue(PART) - 1];
    }

    @Override
    public VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SHAPES[steps(state.getValue(FACING))][state.getValue(PART) - 1];
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        Direction facing = state.getValue(FACING);
        BlockPos mainPos = mainPos(pos, facing, state.getValue(PART));
        BlockEntity entity = level.getBlockEntity(mainPos);
        if (!(entity instanceof XiaFurnaceBlockEntity furnace)) {
            return InteractionResult.PASS;
        }
        // 压一下皮囊＝鼓一口气：炉子那边放动画、临时抬一档风
        if (!level.isClientSide) {
            furnace.pumpBellows(level, mainPos, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** 玩家拆任意一格：另外三格一起消失，掉一个「带管鼓风皮囊」。 */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            Direction facing = state.getValue(FACING);
            int part = state.getValue(PART);
            BlockPos mainPos = mainPos(pos, facing, part);
            for (int other = 1; other <= PART_COUNT; other++) {
                if (other == part) continue;
                BlockPos sibling = bellowsPos(mainPos, facing, other);
                if (level.getBlockState(sibling).is(this)) {
                    level.removeBlock(sibling, false);
                }
            }
            if (!player.isCreative()) {
                Block.popResource(level, pos, new ItemStack(ModItems.BELLOWS_BAG_TUBED.get()));
            }
            clearMainBellows(level, pos, facing, part);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            clearMainBellows(level, pos, state.getValue(FACING), state.getValue(PART));
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /**
     * 只清方块实体里的标记；blockstate 由炉子自己的 tick 收尾，
     * 免得在主方块正在被拆的时候反手再写它一块方块。
     */
    private static void clearMainBellows(Level level, BlockPos pos, Direction facing, int part) {
        BlockPos mainPos = mainPos(pos, facing, part);
        BlockState mainState = level.getBlockState(mainPos);
        if (!mainState.is(ModBlocks.XIA_FURNACE.get()) || !mainState.getValue(XiaFurnaceBlock.BELLOWS)) {
            return;
        }
        BlockEntity entity = level.getBlockEntity(mainPos);
        if (entity instanceof XiaFurnaceBlockEntity furnace) {
            furnace.setBellows(false);
        }
        level.playSound(null, mainPos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.8F, 0.9F);
    }
}
