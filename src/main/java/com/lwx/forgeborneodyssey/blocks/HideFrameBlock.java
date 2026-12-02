package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 绷皮架：一张皮从生皮到光囊，全在这架子上过手。
 * <p>
 * stage 0 空架 → 1 生皮绷好（等刮）→ 2 净皮（刮完肉脂，得取下拿去浸灰）→
 * 3 干皮（揉油的三遍）→ 4 软革（先缝舌阀，再用骨针缝四针）→ 5 带阀光囊（取下即「鼓风皮囊」）。
 * <p>
 * 浸灰脱毛不在架子上：那是浸灰池的活，泡完还得上晾晒架阴干，干透了再抱回这里揉油。
 */
public class HideFrameBlock extends BaseEntityBlock {

    public static final int STAGE_EMPTY = 0;
    public static final int STAGE_RAW = 1;
    public static final int STAGE_SCRAPED = 2;
    public static final int STAGE_DRIED = 3;
    public static final int STAGE_SOFT = 4;
    public static final int STAGE_BAG = 5;

    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 5);

    protected static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 14.0D, 16.0D);

    public HideFrameBlock() {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F)
                .sound(SoundType.WOOD)
                .noOcclusion()
                .isViewBlocking((s, l, p) -> false));
        registerDefaultState(stateDefinition.any().setValue(STAGE, STAGE_EMPTY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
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
        return new HideFrameBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;

        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof HideFrameBlockEntity frame)) return InteractionResult.PASS;

        ItemStack held = player.getItemInHand(hand);
        int stage = state.getValue(STAGE);

        switch (stage) {
            case STAGE_EMPTY -> {
                if (held.is(ModItems.RAWHIDE.get())) {
                    if (!player.isCreative()) held.shrink(1);
                    frame.resetWork();
                    setStage(level, pos, state, STAGE_RAW);
                    playSound(level, pos, SoundEvents.WOOL_PLACE, 0.8F, 0.8F);
                    say(player, "rawhide_stretched");
                    return InteractionResult.CONSUME;
                }
                if (held.is(ModItems.DRIED_HIDE.get())) {
                    // 直接晒硬的生皮不行：没浸过灰水，毛根还在，揉不透
                    if (!LimePitBlock.isDriedFromLime(held)) {
                        say(player, "need_limed");
                        return InteractionResult.sidedSuccess(false);
                    }
                    if (!player.isCreative()) held.shrink(1);
                    frame.resetWork();
                    setStage(level, pos, state, STAGE_DRIED);
                    playSound(level, pos, SoundEvents.WOOL_PLACE, 0.8F, 0.7F);
                    say(player, "dried_stretched");
                    return InteractionResult.CONSUME;
                }
                say(player, "need_hide");
                return InteractionResult.sidedSuccess(false);
            }
            case STAGE_RAW -> {
                if (held.is(ModItems.SCRAPER.get())) {
                    int scrapes = frame.scrape();
                    held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                    playSound(level, pos, SoundEvents.WOOL_BREAK, 0.6F, 1.2F);
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.CRIT,
                                pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D,
                                4, 0.25D, 0.2D, 0.25D, 0.0D);
                    }
                    if (scrapes >= HideFrameBlockEntity.SCRAPES_NEEDED) {
                        setStage(level, pos, state, STAGE_SCRAPED);
                        say(player, "scraped_clean");
                    } else {
                        say(player, "scraped_flesh");
                    }
                    return InteractionResult.CONSUME;
                }
                if (held.isEmpty()) {
                    if (!player.isCreative()) give(player, level, pos, new ItemStack(ModItems.RAWHIDE.get()));
                    frame.resetWork();
                    setStage(level, pos, state, STAGE_EMPTY);
                    return InteractionResult.CONSUME;
                }
                say(player, "need_scraper");
                return InteractionResult.sidedSuccess(false);
            }
            case STAGE_SCRAPED -> {
                if (held.isEmpty()) {
                    if (!player.isCreative()) give(player, level, pos, new ItemStack(ModItems.SCRAPED_HIDE.get()));
                    frame.resetWork();
                    setStage(level, pos, state, STAGE_EMPTY);
                    say(player, "scraped_taken");
                    return InteractionResult.CONSUME;
                }
                say(player, "scraped_take_hint");
                return InteractionResult.sidedSuccess(false);
            }
            case STAGE_DRIED -> {
                if (held.is(ModItems.ANIMAL_FAT.get()) || held.is(ModItems.RENDERED_FAT.get())) {
                    int rubs = frame.rubOil();
                    if (rubs == 1 && !player.isCreative()) held.shrink(1);
                    playSound(level, pos, SoundEvents.HONEY_BLOCK_SLIDE, 0.6F, 1.4F);
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.CRIT,
                                pos.getX() + 0.5D, pos.getY() + 0.6D, pos.getZ() + 0.5D,
                                3, 0.3D, 0.15D, 0.3D, 0.0D);
                    }
                    if (rubs >= HideFrameBlockEntity.OIL_RUBBINGS) {
                        setStage(level, pos, state, STAGE_SOFT);
                        say(player, "oiled_soft");
                    } else {
                        say(player, "oiled_partial", rubs, HideFrameBlockEntity.OIL_RUBBINGS);
                    }
                    return InteractionResult.CONSUME;
                }
                if (held.isEmpty()) {
                    if (!player.isCreative()) give(player, level, pos, LimePitBlock.driedFromLime());
                    frame.resetWork();
                    setStage(level, pos, state, STAGE_EMPTY);
                    say(player, "dried_taken");
                    return InteractionResult.CONSUME;
                }
                say(player, "need_fat");
                return InteractionResult.sidedSuccess(false);
            }
            case STAGE_SOFT -> {
                if (held.is(ModItems.HIDE_FLAP.get())) {
                    if (frame.hasValve()) {
                        say(player, "valve_already");
                        return InteractionResult.sidedSuccess(false);
                    }
                    frame.sewValve();
                    if (!player.isCreative()) held.shrink(1);
                    playSound(level, pos, SoundEvents.WOOL_PLACE, 0.6F, 1.4F);
                    say(player, "valve_sewn");
                    return InteractionResult.CONSUME;
                }
                if (held.is(ModItems.BONE_NEEDLE.get())) {
                    if (!frame.hasValve()) {
                        say(player, "valve_first");
                        return InteractionResult.sidedSuccess(false);
                    }
                    if (!hasSinew(player)) {
                        say(player, "no_sinew");
                        return InteractionResult.sidedSuccess(false);
                    }
                    int stitches = frame.stitch();
                    consumeSinew(player);
                    held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                    playSound(level, pos, SoundEvents.WOOL_HIT, 0.7F, 1.5F);
                    if (stitches >= HideFrameBlockEntity.STITCHES_NEEDED) {
                        setStage(level, pos, state, STAGE_BAG);
                        say(player, "bag_done");
                    } else {
                        say(player, "stitched", stitches, HideFrameBlockEntity.STITCHES_NEEDED);
                    }
                    return InteractionResult.CONSUME;
                }
                if (held.isEmpty()) {
                    return takeBack(level, pos, state, player, frame);
                }
                say(player, "need_needle");
                return InteractionResult.sidedSuccess(false);
            }
            case STAGE_BAG -> {
                // 缝完还得抹缝：血调油脂那套在游戏里用桦树焦油代替，不然针脚漏风
                if (held.is(ModItems.BIRCH_TAR.get())) {
                    if (frame.isSealed()) {
                        say(player, "seal_already");
                        return InteractionResult.sidedSuccess(false);
                    }
                    frame.sealSeams();
                    if (!player.isCreative()) held.shrink(1);
                    playSound(level, pos, SoundEvents.HONEY_BLOCK_SLIDE, 0.5F, 1.8F);
                    say(player, "sealed");
                    return InteractionResult.CONSUME;
                }
                if (held.isEmpty()) {
                    if (!frame.isSealed()) {
                        say(player, "need_seal");
                        return InteractionResult.sidedSuccess(false);
                    }
                    if (!player.isCreative()) give(player, level, pos, new ItemStack(ModItems.BELLOWS_BAG.get()));
                    frame.resetWork();
                    setStage(level, pos, state, STAGE_EMPTY);
                    playSound(level, pos, SoundEvents.ARMOR_EQUIP_LEATHER, 0.9F, 0.9F);
                    say(player, "bag_taken");
                    return InteractionResult.CONSUME;
                }
                say(player, "bag_take_hint");
                return InteractionResult.sidedSuccess(false);
            }
            default -> {
                return InteractionResult.PASS;
            }
        }
    }

    /** 软革阶段空手取回：布还没缝完，把软革和缝上去的舌阀都退给玩家。 */
    private InteractionResult takeBack(Level level, BlockPos pos, BlockState state, Player player,
                                       HideFrameBlockEntity frame) {
        if (!player.isCreative()) {
            give(player, level, pos, new ItemStack(ModItems.SOFT_LEATHER.get()));
            if (frame.hasValve()) {
                give(player, level, pos, new ItemStack(ModItems.HIDE_FLAP.get()));
            }
        }
        frame.resetWork();
        setStage(level, pos, state, STAGE_EMPTY);
        say(player, "soft_taken");
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        // 架子被拆、被炸、被 /setblock 顶掉都走这里，别只在玩家手拆时退料
        if (!state.is(newState.getBlock())) {
            dropContent(level, pos, state);
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    /** 拆架子时把架子上的皮按当前是哪一步还回去，别让玩家白搭料。 */
    private static void dropContent(Level level, BlockPos pos, BlockState state) {
        BlockEntity entity = level.getBlockEntity(pos);
        boolean valve = entity instanceof HideFrameBlockEntity frame && frame.hasValve();
        switch (state.getValue(STAGE)) {
            case STAGE_RAW -> Block.popResource(level, pos, new ItemStack(ModItems.RAWHIDE.get()));
            case STAGE_SCRAPED -> Block.popResource(level, pos, new ItemStack(ModItems.SCRAPED_HIDE.get()));
            case STAGE_DRIED -> Block.popResource(level, pos, LimePitBlock.driedFromLime());
            case STAGE_SOFT -> {
                Block.popResource(level, pos, new ItemStack(ModItems.SOFT_LEATHER.get()));
                if (valve) Block.popResource(level, pos, new ItemStack(ModItems.HIDE_FLAP.get()));
            }
            case STAGE_BAG -> Block.popResource(level, pos, new ItemStack(ModItems.BELLOWS_BAG.get()));
            default -> {
            }
        }
    }

    private static void setStage(Level level, BlockPos pos, BlockState state, int stage) {
        level.setBlock(pos, state.setValue(STAGE, stage), 3);
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null) entity.setChanged();
    }

    private static void playSound(Level level, BlockPos pos, net.minecraft.sounds.SoundEvent sound,
                                  float volume, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch);
    }

    /** 先往背包塞，塞不下再吐到地上。 */
    private static void give(Player player, Level level, BlockPos pos, ItemStack stack) {
        if (!player.addItem(stack)) {
            Block.popResource(level, pos, stack);
        }
    }

    private static boolean hasSinew(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.SINEW_THREAD.get())) return true;
        }
        return false;
    }

    private static void consumeSinew(Player player) {
        if (player.isCreative()) return;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.SINEW_THREAD.get())) {
                stack.shrink(1);
                return;
            }
        }
    }

    private static void say(Player player, String key, Object... args) {
        player.displayClientMessage(
                Component.translatable("message.forgeborneodyssey.hide_frame." + key, args), true);
    }
}
