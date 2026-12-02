package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.items.GrayCrucibleItem;
import com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * 陶制锭模：一锭一穴，浇满一穴得等它凉，再亲手脱模。
 * <p>
 * 只能收一锭（80 mB）。浇进去的是一汪金属，得走完三段：还化着（取不了）→ 凝住但还烫
 * （得拿木夹钳）→ 凉透（空手就能脱模）。模子不会自己把锭弹出来，放着不管就一直躺在里头。
 */
public class IngotMoldBlock extends BaseEntityBlock {

    /*
     * 模型会按 FACING 绕 Y 转 90°（顺时针，看得见的浇口跟着转），碰撞箱不跟着转就会
     * 朝向一换就点不中、踩不准。下面四把是同一个盒绕 Y 顺时针转 0/90/180/270 的结果：
     * (x, z) → (1 - z, x)。
     * 底座外框 0.74..15.9 × 0..5 × 2.98..13 —— 模型实际包围盒。
     */
    private static final VoxelShape SHAPE_NORTH = Shapes.box(0.046D, 0.0D, 0.186D, 0.994D, 0.3125D, 0.8125D);
    private static final VoxelShape SHAPE_EAST = Shapes.box(0.1875D, 0.0D, 0.046D, 0.814D, 0.3125D, 0.994D);
    private static final VoxelShape SHAPE_SOUTH = Shapes.box(0.006D, 0.0D, 0.1875D, 0.954D, 0.3125D, 0.814D);
    private static final VoxelShape SHAPE_WEST = Shapes.box(0.186D, 0.0D, 0.006D, 0.8125D, 0.3125D, 0.954D);

    private static VoxelShape shapeFor(BlockState state) {
        return switch (state.getValue(FACING)) {
            case EAST -> SHAPE_EAST;
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_NORTH;
        };
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** 模子里有没有待凉透的金属（只影响外观）。 */
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    /** 里头的金属凝住了没（凝了换成冷锭模型）：只影响外观。 */
    public static final BooleanProperty SOLID = BooleanProperty.create("solid");

    public IngotMoldBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(FILLED, false)
                .setValue(SOLID, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILLED, SOLID);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IngotMoldBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModBlocks.INGOT_MOLD_BLOCK_ENTITY.get(), IngotMoldBlockEntity::tick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof IngotMoldBlockEntity mold)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;

        // 手里端着坩埚就整段让开：方块 use() 排在物品 useOn() 前面，
        // 只要这里返回成功，坩埚那边的浇铸逻辑永远跑不到（表现就是“一直提示空模子，又浇不进去”）
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof GrayCrucibleItem) {
            return InteractionResult.PASS;
        }

        if (mold.isEmpty()) {
            player.displayClientMessage(Component.translatable(mold.isMoldWarm()
                    ? "message.forgeborneodyssey.ingot_mold.empty_warm"
                    : "message.forgeborneodyssey.ingot_mold.empty_cold"), true);
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4F, 1.2F);
            return InteractionResult.sidedSuccess(false);
        }

        // 还化着：别指望现在拿出来
        if (!mold.isSolid()) {
            player.displayClientMessage(Component.translatable(
                    "message.forgeborneodyssey.ingot_mold.still_liquid",
                    Component.translatable(mold.getHeatWord())), true);
            return InteractionResult.sidedSuccess(false);
        }

        // 凝住了但还烫：空手拿会炌着，得用木夹钳
        if (!mold.isTakeReady() && !WoodenTongsItem.isTongs(held)) {
            player.displayClientMessage(Component.translatable(
                    "message.forgeborneodyssey.ingot_mold.too_hot",
                    Component.translatable(mold.getHeatWord())), true);
            return InteractionResult.FAIL;
        }

        ItemStack ingot = mold.takeOut();
        if (ingot.isEmpty()) return InteractionResult.sidedSuccess(false);
        // 名字先取：Inventory#add 会把传进去的那栈清空
        Component takenName = ingot.getHoverName();
        if (!player.getInventory().add(ingot)) player.drop(ingot, false);
        player.displayClientMessage(Component.translatable(
                "message.forgeborneodyssey.ingot_mold.taken", takenName), true);
        level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.6F, 1.1F);
        return InteractionResult.sidedSuccess(false);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof IngotMoldBlockEntity mold) {
            mold.dropContents();
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
