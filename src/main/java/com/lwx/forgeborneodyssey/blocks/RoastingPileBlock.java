package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;

/**
 * 焙烧堆：把硫化物矿焖烧成氧化物焙砂。
 * <p>
 * 玩家的操作顺序是「放矿 → 放柴 → 弓钻点火 → 中途翻堆 → 等它塌下来 → 取出」。
 * 方块本身不显示任何数字，热与冷只靠光照、烟和颜色区分。
 */
public class RoastingPileBlock extends BaseEntityBlock {

    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 3);
    public static final BooleanProperty DONE = BooleanProperty.create("done");
    /** 堆里矿料的份数档位（0–4），只用于外观，不影响机制。 */
    public static final IntegerProperty ORE = IntegerProperty.create("ore", 0, 4);

    private static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 8.0D, 16.0D);

    /** forge:tools/shovels —— 1.20.1 的 Tags.Items 里没有现成字段，这里自己建。 */
    private static final TagKey<Item> SHOVELS = ItemTags.create(new ResourceLocation("forge", "tools/shovels"));
    private static final TagKey<Item> WOODEN_RODS = ItemTags.create(new ResourceLocation("forge", "rods/wooden"));

    public RoastingPileBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(LIT, false)
                .setValue(HEAT, 0)
                .setValue(DONE, false)
                .setValue(ORE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, HEAT, DONE, ORE);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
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
        return state.getValue(LIT) ? 11 : 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RoastingPileBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModBlocks.ROASTING_PILE_BLOCK_ENTITY.get(), RoastingPileBlockEntity::tick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof RoastingPileBlockEntity pile)) {
            return InteractionResult.PASS;
        }

        ItemStack held = player.getItemInHand(hand);
        boolean lit = state.getValue(LIT);
        boolean done = state.getValue(DONE);

        // 1. 取出焙砂
        if (done && (held.isEmpty() || held.is(SHOVELS))) {
            if (!level.isClientSide) {
                for (ItemStack out : pile.takeOutputs()) {
                    if (!player.addItem(out)) {
                        player.drop(out, false);
                    }
                }
                if (!player.isCreative()) {
                    player.addItem(new ItemStack(ModItems.ROASTING_PILE_ITEM.get()));
                }
                level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.8F, 1.2F);
                level.removeBlock(pos, false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2. 放矿
        if (!lit && !done && (RoastingPileBlockEntity.isRoastable(held.getItem())
                || RoastingPileBlockEntity.isAlreadyOxide(held.getItem())
                || RoastingPileBlockEntity.isForeignOre(held.getItem()))) {
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (RoastingPileBlockEntity.isAlreadyOxide(held.getItem())) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.roasting.reject_oxide"), true);
                return InteractionResult.FAIL;
            }
            if (RoastingPileBlockEntity.isForeignOre(held.getItem())) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.roasting.reject_other"), true);
                return InteractionResult.FAIL;
            }
            if (!pile.canAcceptOre()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.roasting.full"), true);
                return InteractionResult.FAIL;
            }
            if (pile.addOre(held)) {
                if (!player.isCreative()) {
                    held.shrink(1);
                }
                level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS,
                        0.7F, 0.9F + level.random.nextFloat() * 0.2F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3. 放柴
        if (held.is(ModItems.FIREWOOD.get()) && !lit && !done) {
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (!pile.addFirewood()) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.roasting.need_ore"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) {
                held.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS,
                    0.7F, 0.9F + level.random.nextFloat() * 0.2F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 4. 翻堆
        if (lit && (held.is(WOODEN_RODS) || held.is(SHOVELS))) {
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (pile.canTurn()) {
                pile.turn();
            } else {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.roasting.not_yet"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 5. 空手：只给文学化的感受
        if (held.isEmpty()) {
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (lit) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.roasting.hot"), true);
            } else if (done) {
                player.displayClientMessage(
                        Component.translatable("message.forgeborneodyssey.roasting.cooled"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.PASS;
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !state.getValue(LIT)) return;
        if (state.getValue(HEAT) < 2) return;
        if (level.getGameTime() % 20 != 0) return;
        if (entity.fireImmune()) return;
        entity.hurt(level.damageSources().inFire(), 1.0F);
        entity.setSecondsOnFire(2);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        int heat = state.getValue(HEAT);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.35;
        double z = pos.getZ() + 0.5;

        int smokeCount = heat >= 3 ? 4 : heat == 2 ? 2 : 1;
        for (int i = 0; i < smokeCount; i++) {
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    x + random.nextDouble() * 0.3 - 0.15,
                    y + 0.1,
                    z + random.nextDouble() * 0.3 - 0.15,
                    0.0, 0.05 + random.nextDouble() * 0.03, 0.0);
        }
        // 硫烟偏黄：用灰烬粒子混出脏烟的感觉
        level.addParticle(ParticleTypes.ASH,
                x + random.nextDouble() * 0.4 - 0.2,
                y + 0.05,
                z + random.nextDouble() * 0.4 - 0.2,
                0.0, 0.02, 0.0);

        if (heat >= 2) {
            level.addParticle(ParticleTypes.SMALL_FLAME,
                    x + random.nextDouble() * 0.5 - 0.25,
                    y,
                    z + random.nextDouble() * 0.5 - 0.25,
                    0.0, 0.01, 0.0);
        }
        if (heat >= 3 && random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.LAVA, x, y, z, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof RoastingPileBlockEntity pile) {
                pile.dropContents();
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    /** 弓钻点火入口（由 FireDrillItem 调用）。 */
    public static void ignite(Level level, BlockPos pos, BlockState state, Player player) {
        if (!(level.getBlockEntity(pos) instanceof RoastingPileBlockEntity pile)) return;
        if (state.getValue(LIT)) {
            player.displayClientMessage(Component.translatable("message.forgeborneodyssey.roasting.already_lit"), true);
            return;
        }
        if (state.getValue(DONE)) {
            player.displayClientMessage(Component.translatable("message.forgeborneodyssey.roasting.cooled"), true);
            return;
        }
        if (!pile.canLight()) {
            player.displayClientMessage(Component.translatable("message.forgeborneodyssey.roasting.cannot_light"), true);
            return;
        }
        pile.light();
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F,
                level.random.nextFloat() * 0.4F + 0.8F);
    }
}
