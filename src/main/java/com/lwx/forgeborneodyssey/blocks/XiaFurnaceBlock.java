package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 夏代城外的竖炉：一口立起来的泥筑炉子，底下是炉缸，上面收成筒。
 * <p>
 * 正面是鼓风口 —— 面朝玩家的那一面对着人，玩家蹲下来吹风、插吹管都在这一面。
 */
public class XiaFurnaceBlock extends BaseEntityBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** 点火那一下冒的烟：只持续一轮动画，之后自己落回 false，平时不冒。 */
    public static final BooleanProperty SMOKING = BooleanProperty.create("smoking");
    /** 鼓风口上装了带管鼓风皮囊没有：进 blockstate 才能在客户端决定画不画皮囊骨头。 */
    public static final BooleanProperty BELLOWS = BooleanProperty.create("bellows");
    /** 金门口摆了一只灰坩埚没有：摆上就画坩埚骨头，并开始接铜水。 */
    public static final BooleanProperty POT = BooleanProperty.create("pot");
    /** 坩埚里装到第几层（0..6）：客户端按这个值决定画几层铜水面，一格一格往上长。 */
    public static final IntegerProperty POT_FILL = IntegerProperty.create("pot_fill", 0, 6);
    /** 此刻是不是真的在往埚里滴铜水（否则不播淌水动画）。 */
    public static final BooleanProperty POURING = BooleanProperty.create("pouring");
    /** 刚建好的那一会儿：播一次「一块块垒起来」的建造动画，播完自己落回 false。 */
    public static final BooleanProperty BUILDING = BooleanProperty.create("building");

    /** 炉身按模型原尺寸渲染，整座是 2×2×3，碰撞箱由 {@link XiaFurnaceShapes} 按模型外沿给出。 */
    private static final VoxelShape SHAPE = XiaFurnaceShapes.MAIN;

    /** 2×2×3 里除主方块以外的十一格（主方块永远在最小角的底座上）。 */
    private static final int[] PART_INDICES = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};

    public XiaFurnaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false)
                .setValue(SMOKING, false)
                .setValue(BELLOWS, false)
                .setValue(POT, false)
                .setValue(POT_FILL, 0)
                .setValue(POURING, false)
                .setValue(BUILDING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, SMOKING, BELLOWS, POT, POT_FILL, POURING, BUILDING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!canPlaceStructure(level, pos)) {
            return null;
        }
        Player player = context.getPlayer();
        if (!hasSolidGround(level, pos)) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.xia_furnace.soft_ground"), true);
            }
            return null;
        }
        // 鼓风口对着放炉子的人
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /**
     * 竖炉得立在实地上：2×2 底座底下四格都要能撑住。掏空的、水面、台阶边角都不算，
     * 半格高差会让炉子看起来悬空或者坐不进去。
     */
    private static boolean hasSolidGround(Level level, BlockPos pos) {
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                BlockPos below = pos.offset(dx, -1, dz);
                BlockState support = level.getBlockState(below);
                if (!support.isFaceSturdy(level, below, Direction.UP)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** 2×2×3 的十一格（除主方块自己）都得是空的。 */
    private static boolean canPlaceStructure(Level level, BlockPos pos) {
        for (int part = 1; part < XiaFurnaceShapes.CELLS; part++) {
            if (!level.getBlockState(pos.offset(XiaFurnaceShapes.offset(part))).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) {
            return;
        }
        for (int part : PART_INDICES) {
            BlockPos partPos = pos.offset(XiaFurnaceShapes.offset(part));
            level.setBlock(partPos, ModBlocks.XIA_FURNACE_PART.get().defaultBlockState()
                    .setValue(XiaFurnacePartBlock.PART, part), 3);
        }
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
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(LIT) ? 13 : 0;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof XiaFurnaceBlockEntity furnace)) {
            return InteractionResult.PASS;
        }
        return furnace.handleUse(level, pos, state, player, hand);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new XiaFurnaceBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModBlocks.XIA_FURNACE_BLOCK_ENTITY.get(), XiaFurnaceBlockEntity::tick);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof XiaFurnaceBlockEntity furnace && !level.isClientSide) {
                furnace.dropContents(level, pos);
            }
            if (!level.isClientSide) {
                for (int part : PART_INDICES) {
                    BlockPos partPos = pos.offset(XiaFurnaceShapes.offset(part));
                    if (level.getBlockState(partPos).is(ModBlocks.XIA_FURNACE_PART.get())) {
                        level.removeBlock(partPos, false);
                    }
                }
                // 皮囊四格一并拔掉（物品由 dropContents 吐）
                for (int part = 1; part <= XiaFurnaceBellowsBlock.PART_COUNT; part++) {
                    BlockPos bellowsPos = XiaFurnaceBellowsBlock.bellowsPos(pos, state.getValue(FACING), part);
                    if (level.getBlockState(bellowsPos).is(ModBlocks.XIA_FURNACE_BELLOWS.get())) {
                        level.removeBlock(bellowsPos, false);
                    }
                }
                // 金门口那两格坩埚方块（坩埚物品由 dropContents 吐）
                for (int part = 1; part <= XiaFurnacePotBlock.PART_COUNT; part++) {
                    BlockPos potPos = XiaFurnacePotBlock.potPos(pos, state.getValue(FACING), part);
                    if (level.getBlockState(potPos).is(ModBlocks.XIA_FURNACE_POT.get())) {
                        level.removeBlock(potPos, false);
                    }
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** 弓钻/打火石点炉子：炉膛里得有炭，点着以后自己会续。 */
    public static void ignite(Level level, BlockPos pos, BlockState state, Player player) {
        if (state.getValue(LIT)) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.xia_furnace.already_lit"), true);
            return;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof XiaFurnaceBlockEntity furnace)) return;
        if (!furnace.canLight()) {
            player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.xia_furnace.no_fuel"), true);
            return;
        }
        furnace.light(level, pos, state);
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F,
                level.random.nextFloat() * 0.4F + 0.8F);
        player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.xia_furnace.lit"), false);
    }
}
