package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import com.lwx.forgeborneodyssey.quality.AlloyMix;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.fluids.FluidStack;

import javax.annotation.Nullable;

/**
 * 合范立在地上：两片陶范竖着合在一起，合缝抹一层草拌泥（daub）、外面用麻绳捆几道，
 * 底下培一圈湿土把范箍住，顶上留一个浇口杯——铜水从杯里灌进型腔。
 * <p>
 * 用法是三步——先浇（端坩埚右键）、等它凉透、空手一敲取毛坯。
 * 没浇之前蹲下空手右键还能把范收回去。
 */
public class CastMoldBlock extends BaseEntityBlock {

    /** 培土 14/16 宽、浇口杯顶到 13.75/16 高，整个模型不是满格方块。 */
    private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 13.75D, 15.0D);

    /** 浇了没有（外观换一套贴图）。 */
    public static final BooleanProperty CASTING = BooleanProperty.create("casting");
    /** 凉透了没有：凉透才敲得开。 */
    public static final BooleanProperty READY = BooleanProperty.create("ready");

    public CastMoldBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(CASTING, false)
                .setValue(READY, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CASTING, READY);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CastMoldBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModBlocks.CAST_MOLD_BLOCK_ENTITY.get(), CastMoldBlockEntity::tick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CastMoldBlockEntity mold)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);

        if (level.isClientSide) return InteractionResult.SUCCESS;

        // 1) 浇注：手里端着装了铜水的坩埚
        if (!mold.isCasting() && MoltenMetal.hasMolten(held)) {
            return pour(level, pos, mold, player, held);
        }

        // 2) 已经浇了：凉透就敲，没凉透就等
        if (mold.isCasting()) {
            if (!mold.isReady()) {
                int ticks = mold.readyIn();
                say(player, Component.translatable("message.forgeborneodyssey.cast_mold.waiting",
                        String.format("%.1f", ticks / 20.0F)));
                return InteractionResult.CONSUME;
            }
            return knockOut(level, pos, mold, player);
        }

        // 3) 还没浇：蹲下空手把范收回去
        if (held.isEmpty() && player.isShiftKeyDown()) {
            ItemStack back = mold.toItem(level.getGameTime());
            mold.markTaken();
            level.removeBlock(pos, false);
            if (!player.getInventory().add(back)) player.drop(back, false);
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.6F, 1.2F);
            say(player, Component.translatable("message.forgeborneodyssey.cast_mold.picked_up"));
            return InteractionResult.CONSUME;
        }

        // 4) 空手只报状态
        if (held.isEmpty()) {
            float heat = mold.currentHeat(level.getGameTime());
            say(player, Component.translatable("message.forgeborneodyssey.cast_mold.idle",
                    String.format("%.0f", heat)));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    /** 端坩埚浇一范。 */
    private InteractionResult pour(Level level, BlockPos pos, CastMoldBlockEntity mold,
                                   Player player, ItemStack crucible) {
        if (!mold.hasForm()) {
            say(player, Component.translatable("message.forgeborneodyssey.cast_mold.empty"));
            return InteractionResult.CONSUME;
        }
        if (!MoltenMetal.isPourable(crucible)) {
            say(player, Component.translatable("message.forgeborneodyssey.cast_mold.too_cold"));
            return InteractionResult.CONSUME;
        }

        // 范太凉：热铜水一激，范壁炸开
        float heat = mold.currentHeat(level.getGameTime());
        if (heat < CastMoldBlockEntity.COLD_MOLD_LIMIT) {
            BlockState crackedState = level.getBlockState(pos);
            mold.markTaken();
            level.removeBlock(pos, false);
            // 炸的是范不是铜：铜水还在埚里没倒进去，地上只剩一堆没人要的碎陶片
            ItemStack shards = new ItemStack(ModItems.KILN_WASTE_SHARD.get(), 2 + level.random.nextInt(3));
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, shards);
            level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
            if (level instanceof ServerLevel serverLevel) {
                burstMold(serverLevel, pos, crackedState);
            }
            say(player, Component.translatable("message.forgeborneodyssey.cast_mold.cracked"));
            return InteractionResult.CONSUME;
        }

        FluidStack molten = MoltenMetal.getMolten(crucible);
        int needed = mold.neededMb();
        if (molten.getAmount() < needed) {
            say(player, Component.translatable("message.forgeborneodyssey.cast_mold.not_enough",
                    molten.getAmount(), needed));
            return InteractionResult.CONSUME;
        }

        // 先抄下这锅水的配比，再排铜水：排完埚里成分就没了，先记后排才不会丢
        mold.recordMix(crucible);
        MoltenMetal.drainMolten(crucible, needed);
        MoltenMetal.setTemp(crucible, Math.max(0, MoltenMetal.getTemp(crucible) - 20));
        mold.startCast(level.getGameTime());
        BlockState filled = mold.getBlockState().setValue(CASTING, true).setValue(READY, false);
        level.setBlock(pos, filled, 3);
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 1.2F);
        say(player, Component.translatable("message.forgeborneodyssey.cast_mold.poured"));
        return InteractionResult.CONSUME;
    }

    /**
     * 凉范吃热铜水炸开那一下：范壁的陶片朝四面崩、铜水泼在湿范上炸成火星、水汽从裂口顶出来。
     * 这是「这副范废了」的当头一棒，得让人看见，不能只响一声玻璃。
     */
    private static void burstMold(ServerLevel level, BlockPos pos, BlockState moldState) {
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        double wall = pos.getY() + 0.55;
        // 范壁崩片：用的就是这副合范自己的块材质，碎的是它自己
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, moldState),
                x, wall, z, 30, 0.32, 0.34, 0.32, 0.22);
        // 铜水泼在凉范上：先炸火星，再烧成明火
        level.sendParticles(ParticleTypes.LAVA, x, wall + 0.16, z, 24, 0.32, 0.26, 0.32, 0.18);
        level.sendParticles(ParticleTypes.FLAME, x, wall + 0.22, z, 12, 0.26, 0.20, 0.26, 0.06);
        // 生范里的湿气被逼出来，顺着裂缝冒白汽，再接一层黑烟
        level.sendParticles(ParticleTypes.CLOUD, x, wall + 0.22, z, 14, 0.30, 0.24, 0.30, 0.05);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, wall + 0.30, z, 8, 0.26, 0.22, 0.26, 0.04);
    }

    /** 凉透后敲开范：出毛坯（带型式），浇口敲下来算废料。 */
    private InteractionResult knockOut(Level level, BlockPos pos, CastMoldBlockEntity mold, Player player) {
        String form = mold.form();
        ItemStack blank = new ItemStack(ModItems.BRONZE_BLANK.get());
        BronzeCasting.markForm(blank, form);
        if (mold.isCoreSet()) BronzeCasting.markCoreSet(blank);
        BronzeCasting.setBlankHeat(blank, CastMoldBlockEntity.KNOCKOUT_HEAT, level.getGameTime());
        // 毛坯带着这一锅的配比出范：后面在砧上锻，铜锡铅砷是一直跟到底的账
        int[] mix = mold.mix();
        AlloyMix.set(blank, mix);
        AlloyMix.setPurity(blank, mold.purity());

        mold.markTaken();
        level.removeBlock(pos, false);
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5, blank);
        // 浇口、飞边敲下来就是废料，回炉重化；废料也带着同一锅的配比，回炉时才能按件记账
        ItemStack sprue = new ItemStack(ModItems.BRONZE_SCRAP.get(), 1);
        AlloyMix.set(sprue, mix);
        AlloyMix.setPurity(sprue, mold.purity());
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5, sprue);
        level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F);
        say(player, Component.translatable("message.forgeborneodyssey.cast_mold.took"));
        return InteractionResult.CONSUME;
    }

    private static void say(Player player, Component message) {
        player.displayClientMessage(message, true);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CastMoldBlockEntity mold
                && !mold.isTaken()) {
            if (mold.isCasting()) {
                // 浇到一半把范敲了：铜水淌一地，只剩废料
                ItemStack spilled = new ItemStack(ModItems.BRONZE_SCRAP.get(), 1 + level.random.nextInt(2));
                AlloyMix.set(spilled, mold.mix());
                AlloyMix.setPurity(spilled, mold.purity());
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, spilled);
            } else {
                // 没浇的范：拆下来还能收回手上
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5,
                        mold.toItem(level.getGameTime()));
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
