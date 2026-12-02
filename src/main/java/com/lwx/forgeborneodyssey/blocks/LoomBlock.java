package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * 织机：两根立柱绷着一片经线，一纬一纬把草纤维织成织草布。
 *
 * <p>没有 GUI——三个动作全在右键里：
 * <ol>
 *   <li>拿草纤维右键：挂上一份上经</li>
 *   <li>空手右键：织一纬，满三纬织成一匹织草布</li>
 *   <li>空手蹲下右键：把架上还没织完的纤维整把取回</li>
 * </ol>
 * 织布的手续在机上，裁衣在面板：草甲三件用织草布 + 绳在徒手面板「编织」页做，
 * 草编篮仍用干草捆，投石索仍用草纤维。
 *
 * <p>木种靠 {@link #WOOD} 状态属性换贴图：方块只有一个 {@code loom}，物品与配方按
 * 木头分成十件，立柱与横轴的木纹才跟手里的木板对得上（做法与木工墩一致）。</p>
 */
public class LoomBlock extends BaseEntityBlock {

    protected static final VoxelShape SHAPE_NORTH = Block.box(0.0D, 0.0D, 4.0D, 16.0D, 16.0D, 8.0D);
    protected static final VoxelShape SHAPE_SOUTH = Block.box(0.0D, 0.0D, 8.0D, 16.0D, 16.0D, 12.0D);
    protected static final VoxelShape SHAPE_EAST = Block.box(8.0D, 0.0D, 0.0D, 12.0D, 16.0D, 16.0D);
    protected static final VoxelShape SHAPE_WEST = Block.box(4.0D, 0.0D, 0.0D, 8.0D, 16.0D, 16.0D);

    /** 织面朝哪边：立起来的时候正面（草布那一面）对着玩家。 */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /**
     * 织机用的是哪种木头：做的时候从哪种木板来，模型就用那种板材的贴图。
     *
     * <p>与木工墩共用同一套木种枚举，免得两处各写一份、改一个漏一个。</p>
     */
    public static final EnumProperty<CarpentryStumpBlock.Wood> WOOD = CarpentryStumpBlock.WOOD;

    public LoomBlock() {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F, 3.0F)
                .sound(SoundType.WOOD)
                .noOcclusion());
        registerDefaultState(defaultBlockState()
                .setValue(WOOD, CarpentryStumpBlock.Wood.OAK)
                .setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WOOD, FACING);
    }

    /** 放下织机时按手里的织机物品定木种，模型才会跟着换贴图；正面转向玩家。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(WOOD, woodOfLoomItem(context.getItemInHand()))
                .setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** 拆下来时换成对应木种的那件织机（掉落表给的是橡木那件，这里替换掉）。 */
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack woodDrop = new ItemStack(itemFor(state.getValue(WOOD)));
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack drop : super.getDrops(state, params)) {
            if (drop.getItem() instanceof BlockItem blockItem && blockItem.getBlock() == this) {
                result.add(woodDrop.copyWithCount(drop.getCount()));
            } else {
                result.add(drop);
            }
        }
        return result;
    }

    /** 创造模式中键取方块：拿回来的得是这一种木头的织机，不是默认橡木那件。 */
    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(itemFor(state.getValue(WOOD)));
    }

    /** 碰撞箱只覆盖两立柱与上下轴的占地（深 4 格），不是整块 16×16。 */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_NORTH;
        };
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LoomBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof LoomBlockEntity loom)) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);

        // 1. 上经：一次一份草纤维
        if (LoomBlockEntity.isFiber(held)) {
            if (!loom.addFiber()) {
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.loom.full",
                        LoomBlockEntity.MAX_FIBER),
                    true
                );
                return InteractionResult.CONSUME;
            }
            if (!player.isCreative()) {
                held.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS,
                0.6F, 1.15F + level.random.nextFloat() * 0.1F);
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.loom.placed",
                    loom.fiberCount(), LoomBlockEntity.MAX_FIBER),
                true
            );
            return InteractionResult.CONSUME;
        }

        // 2. 空手蹲下：把架上纤维整把取回
        if (held.isEmpty() && player.isShiftKeyDown() && loom.fiberCount() > 0) {
            ItemStack back = loom.takeFiber();
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.loom.taken", back.getCount()),
                true
            );
            return InteractionResult.CONSUME;
        }

        // 3. 空手：织一纬
        if (held.isEmpty()) {
            loom.weave(player);
            return InteractionResult.CONSUME;
        }

        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof LoomBlockEntity loom) {
                loom.dropContents();
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    /** 木头种类到织机物品的对应（方块只有一个，物品按木头分成十件）。 */
    public static Item itemFor(CarpentryStumpBlock.Wood wood) {
        return switch (wood) {
            case SPRUCE -> ModItems.LOOM_SPRUCE_ITEM.get();
            case BIRCH -> ModItems.LOOM_BIRCH_ITEM.get();
            case JUNGLE -> ModItems.LOOM_JUNGLE_ITEM.get();
            case ACACIA -> ModItems.LOOM_ACACIA_ITEM.get();
            case DARK_OAK -> ModItems.LOOM_DARK_OAK_ITEM.get();
            case MANGROVE -> ModItems.LOOM_MANGROVE_ITEM.get();
            case CHERRY -> ModItems.LOOM_CHERRY_ITEM.get();
            case CRIMSON -> ModItems.LOOM_CRIMSON_ITEM.get();
            case WARPED -> ModItems.LOOM_WARPED_ITEM.get();
            case OAK -> ModItems.LOOM_ITEM.get();
        };
    }

    /** 手里的织机物品对应哪种木头；不是织机物品就按木板名推，认不出退橡木。 */
    public static CarpentryStumpBlock.Wood woodOfLoomItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return CarpentryStumpBlock.Wood.OAK;
        }
        Item item = stack.getItem();
        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
            if (itemFor(wood) == item) {
                return wood;
            }
        }
        return woodOfPlanks(stack);
    }

    /** 从木板物品名拆出木种：{@code dark_oak_planks} → {@code DARK_OAK}，认不出退橡木。 */
    public static CarpentryStumpBlock.Wood woodOfPlanks(ItemStack planks) {
        if (planks.isEmpty()) {
            return CarpentryStumpBlock.Wood.OAK;
        }
        String path = BuiltInRegistries.ITEM.getKey(planks.getItem()).getPath();
        if (path.endsWith("_planks")) {
            path = path.substring(0, path.length() - "_planks".length());
        }
        CarpentryStumpBlock.Wood wood = CarpentryStumpBlock.Wood.byName(path);
        return wood == null ? CarpentryStumpBlock.Wood.OAK : wood;
    }
}
