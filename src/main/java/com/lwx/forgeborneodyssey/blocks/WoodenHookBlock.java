package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 木钩子：钉在墙上的一根斜木钩，能挂一件东西（草鞋、皮囊、绳子、陶罐都行）。
 * 挂在钩上的东西由 {@link WoodenHookBlockEntity} 存着，渲染在钩尖下面。
 */
public class WoodenHookBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** 钩上有没有东西：改这个状态是为了让客户端一定收到方块更新，渲染才跟得上。 */
    public static final BooleanProperty HAS_ITEM = BooleanProperty.create("has_item");
    /** 能挂上钩子的东西：绳子、皮囊、草筐、陶罐这些。 */
    public static final TagKey<net.minecraft.world.item.Item> HANGABLE =
            TagKey.create(Registries.ITEM, new ResourceLocation("forgeborneodyssey", "hangable"));

    /** 挂杆默认伸向 +Z（朝南），四向按 facing 转；碰撞箱按整块外轮廓给长方体，好点好挂。 */
    private static final VoxelShape SHAPE_SOUTH = Block.box(7.0D, 4.0D, 10.0D, 9.0D, 12.0D, 16.0D);
    private static final VoxelShape SHAPE_NORTH = Block.box(7.0D, 4.0D, 0.0D, 9.0D, 12.0D, 6.0D);
    private static final VoxelShape SHAPE_WEST = Block.box(0.0D, 4.0D, 7.0D, 6.0D, 12.0D, 9.0D);
    private static final VoxelShape SHAPE_EAST = Block.box(10.0D, 4.0D, 7.0D, 16.0D, 12.0D, 9.0D);

    public WoodenHookBlock() {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.0F, 3.0F)
                .sound(SoundType.WOOD)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(HAS_ITEM, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HAS_ITEM);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> SHAPE_NORTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_SOUTH;
        };
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof WoodenHookBlockEntity hook)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        ItemStack hung = hook.getHung();
        if (hung.isEmpty() && !held.isEmpty()) {
            if (!held.is(HANGABLE)) {
                return InteractionResult.PASS;
            }
            hook.setHung(held.copyWithCount(1));
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            return InteractionResult.CONSUME;
        }
        if (!hung.isEmpty()) {
            ItemStack out = hung.copy();
            boolean sameAsHeld = ItemStack.isSameItemSameTags(held, hung);
            if (held.isEmpty() || (player.getAbilities().instabuild && sameAsHeld)) {
                player.setItemInHand(hand, out);
                hook.setHung(ItemStack.EMPTY);
            } else {
                if (!held.is(HANGABLE)) {
                    return InteractionResult.PASS;
                }
                hook.setHung(held.copyWithCount(1));
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                if (!player.getInventory().add(out)) {
                    player.drop(out, false);
                }
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof WoodenHookBlockEntity hook && !hook.getHung().isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        hook.getHung());
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WoodenHookBlockEntity(pos, state);
    }
}
