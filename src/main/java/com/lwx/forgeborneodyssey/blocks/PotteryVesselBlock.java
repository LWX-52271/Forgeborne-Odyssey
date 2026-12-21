package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.FoodCookingRecipes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 夏代三件日用陶器（共用一套方块实体）：
 * <ul>
 *   <li>{@link VesselKind#LI} 陶鬲——三袋足炊器，对着火塘右键架进火塘格里（普通摆放被禁止），投进生食就慢慢煮熟；</li>
 *   <li>{@link VesselKind#DOU} 陶豆——高座浅盘，收任何可食用物品（生熟都收）；</li>
 *   <li>{@link VesselKind#BASIN} 陶盆——宽沿平底盆，放粮、放物都行（什么都能收）。</li>
 * </ul>
 * 交互：拿着能放的东西右击放进 1 件；空手右击取 1 件；蹲下空手一次全取。
 */
public class PotteryVesselBlock extends BaseEntityBlock {

    public enum VesselKind { LI, DOU, BASIN }

    private static final VoxelShape LI_SHAPE = Block.box(2.0D, 0.0D, 2.0D, 14.0D, 14.6D, 14.0D);
    private static final VoxelShape DOU_SHAPE = Block.box(2.5D, 0.0D, 2.5D, 13.5D, 10.6D, 13.5D);
    private static final VoxelShape BASIN_SHAPE = Block.box(1.5D, 0.0D, 1.5D, 14.5D, 5.5D, 14.5D);

    private final VesselKind kind;
    private final VoxelShape shape;

    public PotteryVesselBlock(VesselKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        this.shape = switch (kind) {
            case LI -> LI_SHAPE;
            case DOU -> DOU_SHAPE;
            case BASIN -> BASIN_SHAPE;
        };
    }

    public VesselKind getKind() {
        return kind;
    }

    /** 这件器皿收不收这种物品。 */
    private boolean accepts(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return switch (kind) {
            // 陶鬲是炊器：只收能煮熟的生食
            case LI -> FoodCookingRecipes.canBeCooked(stack) && !FoodCookingRecipes.getCookedResult(stack).isEmpty();
            // 陶豆盛熟食、瓜果
            case DOU -> stack.getItem().isEdible();
            // 陶盆放粮放物都行
            case BASIN -> true;
        };
    }

    @Override
    public VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PotteryVesselBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type == ModBlocks.POTTERY_VESSEL_BLOCK_ENTITY.get()) {
            return (lvl, pos, st, be) -> PotteryVesselBlockEntity.tick(lvl, pos, st, (PotteryVesselBlockEntity) be);
        }
        return null;
    }

    private static void give(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof PotteryVesselBlockEntity vessel)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);

        if (player.isShiftKeyDown()) {
            if (held.isEmpty() && !vessel.isEmpty()) {
                if (!level.isClientSide) give(player, vessel.takeAll());
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            return InteractionResult.PASS;
        }

        if (held.isEmpty()) {
            if (vessel.isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide) {
                give(player, vessel.takeOne());
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5F, 1.2F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!vessel.hasRoomFor(held) || !accepts(held)) return InteractionResult.PASS;

        if (!level.isClientSide) {
            if (vessel.insertOne(held) && !player.getAbilities().instabuild) {
                held.shrink(1);
                player.setItemInHand(hand, held);
            }
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.5F, 1.3F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PotteryVesselBlockEntity vessel) {
                vessel.dropContents(level);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
