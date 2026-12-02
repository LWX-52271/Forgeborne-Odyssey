package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * 陶轮：木轴上的一块圆盘，蹲着都能用。
 *
 * <p>没有 GUI——按泥、拉坯、刮泥全在右键里：
 * <ol>
 *   <li>拿泥右键：往轮心按一份范料</li>
 *   <li>空手右键：蹬一下轮、提拉一下，拉满三下成型</li>
 *   <li>空手蹲下右键：把轮上还没成形的泥整团刮回去</li>
 * </ol>
 * 成型靠泥量定器型（见 {@link PotteryWheelBlockEntity#productFor(int)}），不靠界面点选。
 */
public class PotteryWheelBlock extends BaseEntityBlock {

    /** 木头种类：方块只有一个，物品按木板分成十件（与木工墩共用同一套 Wood）。 */
    public static final EnumProperty<CarpentryStumpBlock.Wood> WOOD =
            EnumProperty.create("wood", CarpentryStumpBlock.Wood.class);

    protected static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 4.0D, 15.0D);

    public PotteryWheelBlock() {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F, 3.0F)
                .sound(SoundType.WOOD)
                .noOcclusion());
        registerDefaultState(defaultBlockState().setValue(WOOD, CarpentryStumpBlock.Wood.OAK));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WOOD);
    }

    /** 放下时按手里那件陶轮定木头种类，转盘贴图才会跟着换。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(WOOD, woodOfItem(context.getItemInHand()));
    }

    /**
     * 拆下来时换成对应木头的那件物品。掉落表只认方块 id，给的是橡木那件，这里按方块状态替换掉。
     */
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

    /** 创造模式中键取方块：拿回来的得是这一种木头的陶轮，不是默认橡木那件。 */
    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(itemFor(state.getValue(WOOD)));
    }

    /** 木头种类到陶轮物品的对应（方块只有一个，物品按木头分成十件）。 */
    public static Item itemFor(CarpentryStumpBlock.Wood wood) {
        return switch (wood) {
            case SPRUCE -> ModItems.POTTERY_WHEEL_SPRUCE_ITEM.get();
            case BIRCH -> ModItems.POTTERY_WHEEL_BIRCH_ITEM.get();
            case JUNGLE -> ModItems.POTTERY_WHEEL_JUNGLE_ITEM.get();
            case ACACIA -> ModItems.POTTERY_WHEEL_ACACIA_ITEM.get();
            case DARK_OAK -> ModItems.POTTERY_WHEEL_DARK_OAK_ITEM.get();
            case MANGROVE -> ModItems.POTTERY_WHEEL_MANGROVE_ITEM.get();
            case CHERRY -> ModItems.POTTERY_WHEEL_CHERRY_ITEM.get();
            case CRIMSON -> ModItems.POTTERY_WHEEL_CRIMSON_ITEM.get();
            case WARPED -> ModItems.POTTERY_WHEEL_WARPED_ITEM.get();
            case OAK -> ModItems.POTTERY_WHEEL_ITEM.get();
        };
    }

    /** 手里的陶轮物品对应哪种木头；认不出（旧存档、命令给的默认件）按橡木。 */
    public static CarpentryStumpBlock.Wood woodOfItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return CarpentryStumpBlock.Wood.OAK;
        }
        Item item = stack.getItem();
        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
            if (itemFor(wood) == item) {
                return wood;
            }
        }
        return CarpentryStumpBlock.Wood.OAK;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // 本体不出静态模型：木盘要绕着中心转，由 PotteryWheelRenderer 整块转着画
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PotteryWheelBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof PotteryWheelBlockEntity wheel)) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);

        // 1. 按泥：一次一份
        if (PotteryWheelBlockEntity.isClay(held)) {
            if (!wheel.addClay()) {
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.pottery_wheel.full",
                        PotteryWheelBlockEntity.MAX_CLAY),
                    true
                );
                return InteractionResult.CONSUME;
            }
            if (!player.isCreative()) {
                held.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS,
                0.7F, 0.95F + level.random.nextFloat() * 0.15F);
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.pottery_wheel.placed",
                    wheel.clayUnits(), PotteryWheelBlockEntity.MAX_CLAY),
                true
            );
            return InteractionResult.CONSUME;
        }

        // 2. 空手蹲下：把泥整团刮回来
        if (held.isEmpty() && player.isShiftKeyDown() && wheel.clayUnits() > 0) {
            ItemStack back = wheel.takeClay();
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.pottery_wheel.taken", back.getCount()),
                true
            );
            return InteractionResult.CONSUME;
        }

        // 3. 空手：蹬轮提拉
        if (held.isEmpty()) {
            wheel.pull(player);
            return InteractionResult.CONSUME;
        }

        // 4. 拿着别的东西：直接告诉玩家轮上按的是范料，光说「要泥」玩家不知道拿哪件
        if (held.is(ModItems.RAW_CLAY.get())) {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.pottery_wheel.raw_clay",
                    new ItemStack(ModItems.MOLD_CLAY.get()).getHoverName()),
                true
            );
        } else if (wheel.clayUnits() == 0) {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.pottery_wheel.wrong_item",
                    held.getHoverName(),
                    new ItemStack(ModItems.MOLD_CLAY.get()).getHoverName()),
                true
            );
        }

        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PotteryWheelBlockEntity wheel) {
                wheel.dropContents();
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
