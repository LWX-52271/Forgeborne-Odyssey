package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 陶排水管：灰陶绳纹筒身，埋在宫城路边或院墙根下走水的陈设件（水本身不会流进管里）。
 * <p>三种形制：直管（straight）、弯头（bend）、三通（tee）。模型以 facing=north 为基准：
 * 直管沿南北轴贯通；弯头连北、东两口；三通横管走东西、支管朝北。其它朝向由 blockstate 的 y 旋转得到。
 * <p>非潜行右击（任意手）依次换形制；潜行 + 空手右击把朝向顺时针转 90°，用来把弯头 / 三通拧到需要的接法。
 */
public class PotteryDrainPipeBlock extends HorizontalDirectionalBlock {

    public enum Shape implements StringRepresentable {
        STRAIGHT("straight"),
        BEND("bend"),
        TEE("tee");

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

    /**
     * 选中指示框 / 碰撞外形用的管身：统一的 8×8 方截面（4..12），不再按八边形切角与承口细台阶去细分，
     * 指示框只是简单的方管轮廓（直管 1 盒，弯头 / 三通 = 两段方管并集）。视觉模型仍是原来的圆管。
     */
    private static final VoxelShape STRAIGHT_NORTH = Block.box(4.0D, 4.0D, 0.0D, 12.0D, 12.0D, 16.0D);

    /** 南弯头（连北、东）：两段 8×8 方管并集——北腿 z 0..12，东腿 x 4..16。 */
    private static final VoxelShape BEND_NORTH = Shapes.or(
            Block.box(4.0D, 4.0D, 0.0D, 12.0D, 12.0D, 12.0D),
            Block.box(4.0D, 4.0D, 4.0D, 16.0D, 12.0D, 12.0D));

    /** 三通（东西横管 + 北支）：两段 8×8 方管并集。 */
    private static final VoxelShape TEE_NORTH = Shapes.or(
            Block.box(0.0D, 4.0D, 4.0D, 16.0D, 12.0D, 12.0D),
            Block.box(4.0D, 4.0D, 0.0D, 12.0D, 12.0D, 8.0D));

    private final VoxelShape[] straight = rotateAll(STRAIGHT_NORTH);
    private final VoxelShape[] bend = rotateAll(BEND_NORTH);
    private final VoxelShape[] tee = rotateAll(TEE_NORTH);

    public PotteryDrainPipeBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(SHAPE, Shape.STRAIGHT));
    }

    // ---------------------------------------------------------------- 碰撞 / 外形

    /** 下标：0=north，1=east，2=south，3=west。 */
    private static VoxelShape[] rotateAll(VoxelShape north) {
        VoxelShape[] out = new VoxelShape[4];
        for (int i = 0; i < 4; i++) {
            out[i] = DirectionalShapeBlock.rotateShape(north, i);
        }
        return out;
    }

    private static int facingIndex(Direction facing) {
        switch (facing) {
            case EAST:
                return 1;
            case SOUTH:
                return 2;
            case WEST:
                return 3;
            default:
                return 0;
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int i = facingIndex(state.getValue(FACING));
        switch (state.getValue(SHAPE)) {
            case BEND:
                return this.bend[i];
            case TEE:
                return this.tee[i];
            default:
                return this.straight[i];
        }
    }

    // ---------------------------------------------------------------- 状态

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection())
                .setValue(SHAPE, Shape.STRAIGHT);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // ---------------------------------------------------------------- 交互

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            // 潜行 + 空手：朝向顺时针转 90°
            if (!player.getItemInHand(hand).isEmpty()) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()), 3);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        // 普通右击（任意手）：直管 → 弯头 → 三通 → 直管
        if (!level.isClientSide) {
            Shape next;
            switch (state.getValue(SHAPE)) {
                case STRAIGHT:
                    next = Shape.BEND;
                    break;
                case BEND:
                    next = Shape.TEE;
                    break;
                default:
                    next = Shape.STRAIGHT;
            }
            level.setBlock(pos, state.setValue(SHAPE, next), 3);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 0.65F + level.getRandom().nextFloat() * 0.1F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
