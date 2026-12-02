package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 坩埚地炉：地面上一个浅坑，坑底坐着一只灰陶坩埚，四周堆柴炭。
 *
 * 这是科技树最底层——没有炉体、没有炉膛、没有出铜口，人蹲在坑边用吹管把火吹到能化铜。
 * 坑口和地面齐平，走上去不会掉进去；埚沿露在地面之上，看得见。
 */
public class PitFurnaceBlock extends Block implements EntityBlock {

    public static final BooleanProperty CRUCIBLE = BooleanProperty.create("crucible"); // 坑里坐着埚
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 3);
    public static final IntegerProperty ORE = IntegerProperty.create("ore", 0, 2); // 埚里料的多少，0 空/1 半/2 满
    public static final IntegerProperty MOLTEN = IntegerProperty.create("molten", 0, 2); // 埚里铜水多少，0 没有/1 半锅/2 满

    // 土沿一圈，坑口和地面齐平
    private static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 6.0D, 16.0D);

    public PitFurnaceBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .strength(0.35F)
                .sound(SoundType.GRAVEL)
                .noOcclusion()
                .isViewBlocking((state, level, pos) -> false)
                .pushReaction(PushReaction.DESTROY)
                .lightLevel((state) -> state.getValue(LIT) ? 7 : (state.getValue(MOLTEN) > 0 ? 10 : 0)));
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(CRUCIBLE, Boolean.FALSE)
                .setValue(LIT, Boolean.FALSE)
                .setValue(HEAT, 0)
                .setValue(ORE, 0)
                .setValue(MOLTEN, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRUCIBLE, LIT, HEAT, ORE, MOLTEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState();
    }

    /** 下面必须是实心方块——坑是挖在土里的，悬空放不了。 */
    @Override
    public boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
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
        return new PitFurnaceBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type == ModBlocks.PIT_FURNACE_BLOCK_ENTITY.get()) {
            return (BlockEntityTicker<T>) (lvl, pos, st, blockEntity) -> {
                if (blockEntity instanceof PitFurnaceBlockEntity furnace) {
                    furnace.tick();
                }
            };
        }
        return null;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.45;
        double z = pos.getZ() + 0.5;
        for (int i = 0; i < 2; i++) {
            double dx = x + (random.nextDouble() - 0.5) * 0.55;
            double dz = z + (random.nextDouble() - 0.5) * 0.55;
            level.addParticle(ParticleTypes.SMALL_FLAME, dx, y, dz, 0.0, 0.012, 0.0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, x, y + 0.2, z, 0.0, 0.03, 0.0);
        }
        if (state.getValue(HEAT) >= 2 && random.nextInt(14) == 0) {
            level.addParticle(ParticleTypes.LAVA, x, y, z, 0.0, 0.05, 0.0);
        }
    }

    // ------------------------------------------------------------------ 交互

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof PitFurnaceBlockEntity furnace)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        boolean client = level.isClientSide;

        // 1) 放埚
        if (!furnace.hasCrucible()) {
            if (held.is(ModItems.GRAY_CRUCIBLE.get())) {
                if (!client) {
                    furnace.setCrucibleItem(held);
                    furnace.updateBlockState();
                    if (!player.isCreative()) {
                        held.shrink(1);
                    }
                    level.playSound(null, pos, SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 0.7f, 1.0f);
                    ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.crucible_placed"));
                }
                return InteractionResult.sidedSuccess(client);
            }
            if (!held.isEmpty() && !PitFurnaceBlockEntity.isFuel(held)
                    && !held.is(ModItems.GRAY_CRUCIBLE.get())
                    && !(held.getItem() instanceof com.lwx.forgeborneodyssey.items.tools.FireDrillItem)
                    && !held.is(ModItems.CERAMIC_BLOWPIPE.get())
                    && !com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem.isTongs(held)) {
                if (!client) {
                    ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.no_crucible"));
                }
                return InteractionResult.sidedSuccess(client);
            }
        }

        // 2) 端埚：蹲下空手，或者拿着长木夹钳——普通空手右键只报炉况
        if (furnace.hasCrucible()) {
            boolean tongs = WoodenTongsItem.isTongs(held) || WoodenTongsItem.isTongs(player.getOffhandItem());
            boolean wantsHarvest = tongs || (held.isEmpty() && player.isShiftKeyDown());
            if (wantsHarvest) {
                if (furnace.isHot() && !tongs) {
                    if (!client) {
                        ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.take_hot"));
                    }
                    return InteractionResult.sidedSuccess(client);
                }
                if (!client) {
                    harvestCrucible(furnace, player, pos);
                    if (tongs) {
                        ItemStack tongsStack = WoodenTongsItem.isTongs(held) ? held : player.getOffhandItem();
                        tongsStack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                    }
                }
                return InteractionResult.sidedSuccess(client);
            }
        }

        // 3) 投料
        if (!held.isEmpty()) {
            if (PitFurnaceBlockEntity.isFuel(held)) {
                if (!client) {
                    if (!furnace.canAddFuel()) {
                        ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.fuel_full"));
                        return InteractionResult.sidedSuccess(false);
                    }
                    int burn = PitFurnaceBlockEntity.fuelTicksOf(held);
                    furnace.addFuel(burn);
                    if (!player.isCreative()) {
                        held.shrink(1);
                    }
                    level.playSound(null, pos,
                            held.is(ModItems.FIREWOOD.get()) ? SoundEvents.WOOD_PLACE : SoundEvents.GRAVEL_PLACE,
                            SoundSource.BLOCKS, 0.7f, 0.9f);
                    ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.fuel_added",
                            held.getItem().getDescription(), furnace.getFuelUnits()));
                }
                return InteractionResult.sidedSuccess(client);
            }

            if (PitFurnaceBlockEntity.isSulfide(held)) {
                if (!client) {
                    ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.ore_sulfide"));
                }
                return InteractionResult.sidedSuccess(client);
            }
            if (PitFurnaceBlockEntity.isSilicaOre(held)) {
                if (!client) {
                    ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.ore_silica"));
                }
                return InteractionResult.sidedSuccess(client);
            }
            if (PitFurnaceBlockEntity.acceptsOre(held)) {
                if (!client) {
                    if (!furnace.hasCrucible()) {
                        ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.no_crucible"));
                        return InteractionResult.sidedSuccess(false);
                    }
                    if (!furnace.addOre(held)) {
                        ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.ore_full"));
                        return InteractionResult.sidedSuccess(false);
                    }
                    if (!player.isCreative()) {
                        held.shrink(1);
                    }
                    level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.6f, 0.9f);
                    ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.ore_added",
                            1, held.getItem().getDescription(), furnace.getOreUnits(), PitFurnaceBlockEntity.MAX_ORE));
                }
                return InteractionResult.sidedSuccess(client);
            }

            // 4) 弓钻：长按蓄力后松手点火，逻辑在 FireDrillItem.releaseUsing 里
            //    吹管同理：交给 CeramicBlowpipeItem 自己接管（右键一搂就吹会让模型切不过来，只有挥臂）
        }

        // 6) 空手报炉况
        if (held.isEmpty() && !client) {
            ActionBarGate.notify(player, furnace.statusLine());
            return InteractionResult.sidedSuccess(false);
        }

        return InteractionResult.PASS;
    }

    private static String statusKey(PitFurnaceBlockEntity furnace) {
        if (!furnace.isLit()) {
            return furnace.hasCrucible()
                    ? "message.forgeborneodyssey.pit_furnace.status_cold"
                    : "message.forgeborneodyssey.pit_furnace.empty";
        }
        return switch (furnace.getHeatLevel()) {
            case 3 -> "message.forgeborneodyssey.pit_furnace.status_boil";
            case 2 -> "message.forgeborneodyssey.pit_furnace.status_hot";
            case 1 -> "message.forgeborneodyssey.pit_furnace.status_orange";
            default -> "message.forgeborneodyssey.pit_furnace.status_dull";
        };
    }

    private static void harvestCrucible(PitFurnaceBlockEntity furnace, Player player, BlockPos pos) {
        boolean cracked = furnace.isCracked();
        boolean hadMolten = furnace.getMolten() > 0;
        ItemStack carried = cracked ? ItemStack.EMPTY : furnace.takeCrucible();
        var drops = furnace.harvest();
        if (cracked) {
            player.level().playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.0f, 0.7f);
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.cracked"));
        } else {
            player.level().playSound(null, pos, SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 0.7f, 0.8f);
            if (hadMolten) {
                player.level().playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.8f, 0.7f);
            }
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.pit_furnace.took"));
            player.getInventory().placeItemBackInInventory(carried);
        }
        for (ItemStack stack : drops) {
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    private static boolean isFuel(ItemStack stack) {
        return PitFurnaceBlockEntity.isFuel(stack);
    }

    private static int burnTicksOf(ItemStack stack) {
        return PitFurnaceBlockEntity.fuelTicksOf(stack);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PitFurnaceBlockEntity furnace) {
                furnace.dropAll();
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
