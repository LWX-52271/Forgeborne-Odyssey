package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.quality.QualityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SurfaceCobblestoneBlock extends FallingBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** 0 = 原始碎石堆（按朝向），1 = 单块扁石，2 = 两大块，3 = 四小块 */
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 3);
    
    // 简化的长方体碰撞箱 - 包围整个模型
    // 根据模型边界计算: minX=4.37745, minY=0, minZ=3.59, maxX=13.5, maxY=3, maxZ=11.92492
    private static final VoxelShape SHAPE_NORTH = Block.box(4.37745, 0, 3.59, 13.5, 3, 11.92492);
    
    // 四个方向使用相同的长方体形状（因为是矩形包围盒）
    private static final VoxelShape SHAPE_SOUTH = Block.box(2.5, 0, 4.07508, 11.62255, 3, 12.41);
    private static final VoxelShape SHAPE_WEST = Block.box(3.59, 0, 2.5, 12.41, 3, 11.62255);
    private static final VoxelShape SHAPE_EAST = Block.box(4.37745, 0, 4.37745, 13.5, 3, 12.41);

    // 多形状变体的碰撞箱（与 models/block/surface_cobblestone_block_{1,2,3}.json 对齐）
    // 这里写的是 facing=north（blockstate 中 y=0）时的投影，其余朝向由 rotatedVariants 旋转得到
    private static final VoxelShape SHAPE_V1_NORTH = Shapes.or(
        Block.box(4, 0, 3, 12, 3, 13),
        Block.box(11, 0, 2, 14, 2, 5));
    private static final VoxelShape SHAPE_V2_NORTH = Shapes.or(
        Block.box(2, 0, 2, 9, 3, 10),
        Block.box(9, 0, 8, 14, 2, 14));
    private static final VoxelShape SHAPE_V3_NORTH = Shapes.or(
        Block.box(2, 0, 4, 6, 2, 9),
        Block.box(8, 0, 2, 12, 2, 7),
        Block.box(5, 0, 10, 9, 1, 14),
        Block.box(11, 0, 9, 15, 1, 13));

    // 索引依次对应 facing：0=north(y=0), 1=east(y=90), 2=south(y=180), 3=west(y=270)
    private static final VoxelShape[] SHAPES_V1 = rotatedVariants(SHAPE_V1_NORTH);
    private static final VoxelShape[] SHAPES_V2 = rotatedVariants(SHAPE_V2_NORTH);
    private static final VoxelShape[] SHAPES_V3 = rotatedVariants(SHAPE_V3_NORTH);

    private static VoxelShape[] rotatedVariants(VoxelShape northShape) {
        VoxelShape east = rotateClockwise(northShape);
        VoxelShape south = rotateClockwise(east);
        VoxelShape west = rotateClockwise(south);
        return new VoxelShape[]{northShape, east, south, west};
    }

    /**
     * 俯视顺时针旋转 90°。
     * blockstate 里 facing=east 用 y=90、south 用 y=180、west 用 y=270，模型视觉上就是按这个方向转的，
     * 所以碰撞箱也按同一方向转，保证和看到的碎石堆对得上。
     */
    private static VoxelShape rotateClockwise(VoxelShape shape) {
        VoxelShape result = Shapes.empty();
        for (AABB box : shape.toAabbs()) {
            result = Shapes.or(result, Shapes.create(new AABB(
                1.0D - box.maxZ, box.minY, box.minX,
                1.0D - box.minZ, box.maxY, box.maxX)));
        }
        return result;
    }

    public SurfaceCobblestoneBlock() {
        super(Block.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(2.0f, 6.0f)
            .sound(SoundType.STONE)
            .requiresCorrectToolForDrops()
            .noOcclusion() // 禁用遮挡剔除
            .randomTicks()); // 启用随机刻以触发掉落
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(VARIANT, 0)
            .setValue(WATERLOGGED, Boolean.FALSE));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluidstate = context.getLevel().getFluidState(context.getClickedPos());
        return this.defaultBlockState()
            .setValue(FACING, context.getHorizontalDirection().getOpposite())
            .setValue(VARIANT, context.getLevel().getRandom().nextInt(4))
            .setValue(WATERLOGGED, fluidstate.getType() == Fluids.WATER);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, VARIANT, WATERLOGGED);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        int facingIndex = switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
        return switch (state.getValue(VARIANT)) {
            case 1 -> SHAPES_V1[facingIndex];
            case 2 -> SHAPES_V2[facingIndex];
            case 3 -> SHAPES_V3[facingIndex];
            default -> switch (facing) {
                case SOUTH -> SHAPE_SOUTH;
                case WEST -> SHAPE_WEST;
                case EAST -> SHAPE_EAST;
                default -> SHAPE_NORTH;
            };
        };
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true; // 使用形状进行光照计算
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // 重力检查逻辑已在FallingBlock中实现
        super.tick(state, level, pos, random);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) {
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5f, 1.0f);
            
            ItemStack blockItem = new ItemStack(this);
            QualityHelper.ensurePhysicalWeight(blockItem);
            if (!player.getInventory().add(blockItem)) {
                player.drop(blockItem, false);
            }
            
            level.destroyBlock(pos, false);
        }
        return InteractionResult.SUCCESS;
    }
    
    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.NORMAL; // 允许被活塞推动
    }
}