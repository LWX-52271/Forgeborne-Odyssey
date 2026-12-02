package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

import java.util.Optional;

/**
 * 磨石：一块平放的砂岩板。
 *
 * <p>没有 GUI——浇水、放料、开磨都在一次右键里。磨出来的东西直接掉在磨石旁。
 */
public class GrindstoneBlock extends BaseEntityBlock {

    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 5.0D, 16.0D);

    /** 浇一次水倒多少：四分之一桶，够调一次砂浆的量。 */
    public static final int WET_WATER_MB = 250;

    /** 石面湿不湿：只用来换顶上的贴图，磨得动磨不动仍看方块实体里的水量。 */
    public static final BooleanProperty WET = BooleanProperty.create("wet");

    public GrindstoneBlock() {
        super(Properties.of()
                .mapColor(MapColor.SAND)
                .strength(2.0F, 6.0F)
                .sound(SoundType.STONE)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(WET, Boolean.valueOf(false)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WET);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GrindstoneBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof GrindstoneBlockEntity grind)) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);

        // 1. 浇水：水桶或装着水的皮水袋 / 陶水罐，倒上去，容器还你（创造模式不算账）
        if (!held.isEmpty() && grind.wetCharges() >= GrindstoneBlockEntity.WET_MAX && isWaterSource(held)) {
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.grindstone.already_wet"), true);
            return InteractionResult.CONSUME;
        }
        if (!held.isEmpty() && player.isShiftKeyDown() && isWaterSource(held) && grind.wetCharges() < GrindstoneBlockEntity.WET_MAX) {
            if (splashWater(player, hand)) {
                grind.addWater();
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS,
                    0.7F, 0.9F + level.random.nextFloat() * 0.2F);
                pouringEffect(level, pos);
                player.displayClientMessage(
                    Component.translatable("message.forgeborneodyssey.grindstone.wet", GrindstoneBlockEntity.WET_MAX), true);
            }
            return InteractionResult.CONSUME;
        }

        // 2. 空手蹲下把料取回去
        if (held.isEmpty() && player.isShiftKeyDown() && !grind.storedItem().isEmpty()) {
            ItemStack back = grind.takeItem();
            // 名字先取：Inventory#add 会把传进去的那栈清空
            Component takenName = back.getHoverName();
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.grindstone.taken", takenName), true);
            return InteractionResult.CONSUME;
        }

        // 3. 放料
        if (grind.storedItem().isEmpty() && GrindstoneBlockEntity.isGrindable(held)) {
            ItemStack one = held.copy();
            one.setCount(1);
            grind.insertItem(one);
            if (!player.isCreative()) {
                held.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS,
                0.8F, 0.9F + level.random.nextFloat() * 0.2F);
            player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.grindstone.placed", one.getHoverName()), true);
            return InteractionResult.CONSUME;
        }

        // 4. 开磨
        if (!grind.storedItem().isEmpty()) {
            grind.grind(player, held);
            return InteractionResult.CONSUME;
        }

        return InteractionResult.PASS;
    }

    /** 手上拿的是不是能给磨石浇水的东西：水桶，或装着水的皮水袋 / 陶水罐。 */
    public static boolean isWaterSource(ItemStack stack) {
        if (stack.is(Items.WATER_BUCKET)) {
            return true;
        }
        Optional<IFluidHandlerItem> handler = stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve();
        if (handler.isEmpty()) {
            return false;
        }
        FluidStack simulated = handler.get().drain(new FluidStack(Fluids.WATER, WET_WATER_MB), IFluidHandler.FluidAction.SIMULATE);
        return simulated.getAmount() >= WET_WATER_MB;
    }

    /** 倒水：水桶换空桶，皮水袋 / 陶水罐扣水不扣容器。 */
    private static boolean splashWater(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.WATER_BUCKET)) {
            if (!player.isCreative()) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            }
            return true;
        }
        Optional<IFluidHandlerItem> optional = held.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve();
        if (optional.isEmpty()) {
            return false;
        }
        IFluidHandlerItem handler = optional.get();
        FluidStack drained = handler.drain(new FluidStack(Fluids.WATER, WET_WATER_MB), IFluidHandler.FluidAction.EXECUTE);
        if (drained.getAmount() < WET_WATER_MB) {
            return false;
        }
        player.setItemInHand(hand, handler.getContainer());
        return true;
    }

    /**
     * 湿着的磨面会不时滴几滴水。
     *
     * <p>只在客户端跑（{@code animateTick} 本来就是客户端调用）。跟“顶面变深”配合：
     * 远看是颜色，近看是水珠，不用回头盯动作条也知道这石面还没干。
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(WET) || random.nextInt(14) != 0) {
            return;
        }
        level.addParticle(ParticleTypes.DRIPPING_WATER,
            pos.getX() + 0.2D + random.nextDouble() * 0.6D,
            pos.getY() + 5.0D / 16.0D + 0.02D,
            pos.getZ() + 0.2D + random.nextDouble() * 0.6D,
            0.0D, 0.0D, 0.0D);
    }

    /**
     * 倒水那一下：水面溅开一小圈。
     *
     * <p>只管服务端发播（{@link ServerLevel#sendParticles} 会自动广播给看得见的玩家），
     * 倒完只在动作条报一句“浇了水”而没有画面，会让人怀疑到底没浇上去。
     */
    private static void pouringEffect(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        serverLevel.sendParticles(ParticleTypes.SPLASH,
            pos.getX() + 0.5D, pos.getY() + 0.36D, pos.getZ() + 0.5D,
            16, 0.3D, 0.05D, 0.3D, 0.02D);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof GrindstoneBlockEntity grind) {
                grind.dropContents();
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
