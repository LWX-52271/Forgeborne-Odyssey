package com.lwx.forgeborneodyssey.blocks;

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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 木槽：一段掏空的长木槽架在两条短腿上，给猪狗牛羊放草料、谷料。
 * <ul>
 *   <li>手持料（麦、净谷、种子、草、蕨）右击：往槽里放，最多 16 份，提示当前 x/16；</li>
 *   <li>拿别的东西右击：不管它（返回 PASS），不会挡着你在槽上放别的方块；</li>
 *   <li>空手右击：取 1 份；蹲下空手右击：整摞取走。</li>
 * </ul>
 * 槽里放的是什么、还剩几份，在 {@link WoodTroughBlockEntity} 里；画的料堆由
 * {@code client.render.WoodTroughRenderer} 负责（槽体本身是方块模型）。
 */
public class WoodTroughBlock extends BaseEntityBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** 碰撞/外形用外包盒：腿、槽底、槽壁围成的区域整体算实心，不挡人。模型沿 X，随 facing 绕轴转。 */
    private static final VoxelShape SHAPE_X = Block.box(1.0D, 0.0D, 4.0D, 15.0D, 10.0D, 12.0D);
    private static final VoxelShape SHAPE_Z = Block.box(4.0D, 0.0D, 1.0D, 12.0D, 10.0D, 15.0D);

    public WoodTroughBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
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
        return state.hasProperty(FACING) && state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_Z : SHAPE_X;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WoodTroughBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof WoodTroughBlockEntity trough)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);

        if (held.isEmpty()) {
            if (trough.isEmpty()) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                ItemStack given = player.isShiftKeyDown() ? trough.takeAll() : trough.takeOne();
                if (!given.isEmpty()) {
                    if (!player.getInventory().add(given)) {
                        player.drop(given, false);
                    }
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 1.1F);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!WoodTroughBlockEntity.isFeed(held)) {
            // 不是料就不接这一下，别挡着往槽上垫方块
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            ItemStack test = held.copy();
            int inserted = trough.insert(test);
            if (inserted <= 0) {
                if (trough.getFeedCount() >= WoodTroughBlockEntity.CAPACITY) {
                    player.displayClientMessage(Component.translatable(
                            "message.forgeborneodyssey.wood_trough.full", WoodTroughBlockEntity.CAPACITY), true);
                } else {
                    player.displayClientMessage(Component.translatable(
                            "message.forgeborneodyssey.wood_trough.mismatch"), true);
                }
            } else {
                if (!player.getAbilities().instabuild) {
                    held.shrink(inserted);
                    player.setItemInHand(hand, held);
                }
                level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
                player.displayClientMessage(Component.translatable(
                        "message.forgeborneodyssey.wood_trough.feed",
                        trough.getFeedCount(), WoodTroughBlockEntity.CAPACITY), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof WoodTroughBlockEntity trough) {
                trough.dropContents(level);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
