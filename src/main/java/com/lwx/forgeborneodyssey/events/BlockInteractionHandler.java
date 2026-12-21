package com.lwx.forgeborneodyssey.events;

import com.lwx.forgeborneodyssey.blocks.BoulderBlock;
import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlock;
import com.lwx.forgeborneodyssey.blocks.FirePitBlock;
import com.lwx.forgeborneodyssey.blocks.GrindstoneBlock;
import com.lwx.forgeborneodyssey.blocks.TarKilnBlock;
import com.lwx.forgeborneodyssey.blocks.anvils.AbstractAnvilBlock;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import com.lwx.forgeborneodyssey.geology.RockClass;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = "forgeborneodyssey", bus = Mod.EventBusSubscriber.Bus.FORGE)
public class BlockInteractionHandler {

    private static final int MAX_USAGE = 3;
    private static final int BIRCH_BARK_MAX_SCRAPE = 4;
    private static final int PIT_DIG_DURATION = 40;
    private static final int ANVIL_CHISEL_HITS = 4;

    private static final Map<BlockPos, Integer> blockUsageCount = new HashMap<>();
    private static final Map<BlockPos, Integer> birchBarkScrapeCount = new HashMap<>();
    private static final Map<BlockPos, AnvilChiselProgress> anvilChiselProgress = new HashMap<>();
    private static final Map<Player, PitDiggingProgress> pitDiggingProgress = new HashMap<>();

    private static final int CLEANUP_INTERVAL = 12000;
    private static int cleanupCounter = 0;

    private static class PitDiggingProgress {
        final BlockPos pos;
        int ticks;

        PitDiggingProgress(BlockPos pos) {
            this.pos = pos;
            this.ticks = 0;
        }
    }

    /** 凿石砧的进度；同一坐标换了方块（拆掉重放砾石）就从头算。 */
    private static class AnvilChiselProgress {
        final Block boulder;
        int hits;

        AnvilChiselProgress(Block boulder) {
            this.boulder = boulder;
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Player player = event.player;
        if (player.level().isClientSide()) return;

        PitDiggingProgress progress = pitDiggingProgress.get(player);
        if (progress == null) return;

        if (!com.lwx.forgeborneodyssey.network.PitDiggingInputPacket.isKeepAliveRecent(player)) {
            pitDiggingProgress.remove(player);
            return;
        }

        ItemStack held = player.getMainHandItem();

        if (!player.isShiftKeyDown() || !isShovel(held)) {
            pitDiggingProgress.remove(player);
            return;
        }

        if (!player.level().isLoaded(progress.pos)) {
            pitDiggingProgress.remove(player);
            return;
        }

        BlockState state = player.level().getBlockState(progress.pos);
        if (!isDirtLike(state)) {
            pitDiggingProgress.remove(player);
            return;
        }

        HitResult hit = player.pick(5.0, 0.0f, false);
        if (hit.getType() != HitResult.Type.BLOCK || !((BlockHitResult) hit).getBlockPos().equals(progress.pos)) {
            pitDiggingProgress.remove(player);
            return;
        }

        progress.ticks++;
        if (progress.ticks >= PIT_DIG_DURATION) {
            Direction playerFacing = player.getDirection().getOpposite();
            BlockState kilnState = ModBlocks.TAR_KILN.get().defaultBlockState()
                    .setValue(TarKilnBlock.FACING, playerFacing);
            player.level().setBlock(progress.pos, kilnState, 3);
            held.hurtAndBreak(1, player, e -> e.broadcastBreakEvent(InteractionHand.MAIN_HAND));
            player.level().playSound(null, progress.pos, SoundEvents.SHOVEL_FLATTEN, SoundSource.BLOCKS, 1.0F, 1.0F);
            player.swing(InteractionHand.MAIN_HAND);
            com.lwx.forgeborneodyssey.network.PitDiggingInputPacket.clearKeepAlive(player);
            pitDiggingProgress.remove(player);
            return;
        }

        if (progress.ticks % 5 == 0 && player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, state),
                    progress.pos.getX() + 0.5, progress.pos.getY() + 1.0, progress.pos.getZ() + 0.5,
                    3, 0.2, 0.1, 0.2, 0.0);
        }
    }

    /** 这些方块在「潜行 + 手上有东西」时还有话要说，得让原版照旧叫到它们。 */
    private static boolean wantsSneakUse(BlockState state, ItemStack held) {
        if (state.is(ModBlocks.CARPENTRY_STUMP.get())) return CarpentryStumpBlock.caresAboutStump(held);
        if (state.is(ModBlocks.GRINDSTONE.get())) return GrindstoneBlock.isWaterSource(held);
        if (state.is(ModBlocks.FIRE_PIT_BLOCK.get())) return FirePitBlock.caresAboutSneakUse(held);
        return false;
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        BlockPos pos = event.getHitVec().getBlockPos();
        BlockState state = event.getLevel().getBlockState(pos);
        ItemStack held = player.getItemInHand(event.getHand());

        // 潜行 + 手上有东西时，原版 ServerPlayerGameMode#useItemOn 里的 flag1
        // （潜行 && 手上有物品）会整个跳过方块自己的 use，直接走物品的 useOn——
        // 手拿原木蹲着点木工墩，那块原木就被当方块贴到墩顶上了；磨石浇不了水、
        // 火塘浇不灭也是同一个原因。这里用 setUseBlock(ALLOW) 把方块那一半按回来，
        // 判定仍留在各方块自己的 use 里。客户端也得按回来，否则客户端会先自己放一块（幽灵方块）。
        if (player.isShiftKeyDown() && !held.isEmpty() && wantsSneakUse(state, held)) {
            event.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
            return;
        }

        if (event.getLevel().isClientSide()) return;

        // 细木柱右键半砖：半砖不动，上面那一格放整根柱子（模型底上自带伸进砖面空处的过渡段）。
        // 挂在这里而不是只靠物品自己的 useOn：这条事件双端都会到、且早于原版任何放置；
        // 不 cancel 的话原版会把整根柱子贴到半砖上面那一格（整格高，不是这一截）。蹲不蹲都管用。
        if (held.is(ModItems.TIMBER_PILLAR_ITEM.get())
                && com.lwx.forgeborneodyssey.items.TimberPillarItem.isSlabBase(event.getLevel(), pos, state)
                && com.lwx.forgeborneodyssey.items.TimberPillarItem.postFits(event.getLevel(), pos)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            com.lwx.forgeborneodyssey.items.TimberPillarItem.placeOnSlab(
                    event.getLevel(), pos, player, held);
            player.swing(event.getHand(), true);
            return;
        }

        if ((held.getItem() instanceof com.lwx.forgeborneodyssey.items.tools.FlintKnifeItem
                || held.getItem() instanceof com.lwx.forgeborneodyssey.items.tools.CrudeFlintKnifeItem)
                && state.is(Blocks.BIRCH_LOG)) {
            int scrape = birchBarkScrapeCount.getOrDefault(pos, 0) + 1;
            birchBarkScrapeCount.put(pos, scrape);
            ItemStack bark = new ItemStack(ModItems.BIRCH_BARK.get(), 1);
            net.minecraft.world.Containers.dropItemStack(event.getLevel(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, bark);
            event.getLevel().playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 0.6F, 1.0F);
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
            player.swing(event.getHand());
            if (scrape >= BIRCH_BARK_MAX_SCRAPE) {
                birchBarkScrapeCount.remove(pos);
                BlockState strippedState = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,
                                state.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS));
                event.getLevel().setBlock(pos, strippedState, 3);
                event.getLevel().playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (held.is(ModItems.STONE_CHISEL.get()) && event.getHand() == InteractionHand.MAIN_HAND) {
            Block anvil = anvilForBoulder(state);
            if (anvil != null) {
                Level level = event.getLevel();
                AnvilChiselProgress progress = anvilChiselProgress.get(pos);
                if (progress == null || progress.boulder != state.getBlock()) {
                    progress = new AnvilChiselProgress(state.getBlock());
                    anvilChiselProgress.put(pos, progress);
                }
                progress.hits++;

                level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS,
                        0.7F, 1.0F + level.random.nextFloat() * 0.15F);
                player.swing(event.getHand());
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                            pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                            6, 0.3, 0.15, 0.3, 0.05);
                }
                wearChisel(held, player, event.getHand());

                if (progress.hits >= ANVIL_CHISEL_HITS) {
                    anvilChiselProgress.remove(pos);
                    // 石砧模型就是「砾石模型减去顶上那层石料」，凿刻不该让石头原地转个角：
                    // 沿用砾石自身的朝向（放置时砾石是正面朝玩家的）。
                    Direction facing = state.getValue(BoulderBlock.FACING);
                    level.setBlock(pos, anvil.defaultBlockState()
                            .setValue(AbstractAnvilBlock.FACING, facing), 3);
                    // 石砧合成配方已删，凿出来的砧子不进背包，原「获得石砧」进度得在这里补发
                    if (player instanceof ServerPlayer serverPlayer) {
                        var anvilAdvancement = serverPlayer.getServer() == null ? null
                                : serverPlayer.getServer().getAdvancements()
                                        .getAdvancement(new ResourceLocation("forgeborneodyssey", "anvil"));
                        if (anvilAdvancement != null) {
                            serverPlayer.getAdvancements().award(anvilAdvancement, "get_anvil");
                        }
                    }
                    level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.anvil.chisel_done"));
                } else {
                    ActionBarGate.notify(player,
                            Component.translatable("message.forgeborneodyssey.anvil.chisel_progress",
                                    progress.hits, ANVIL_CHISEL_HITS));
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
        }

        if (isKnappableStone(state) && event.getHand() == InteractionHand.MAIN_HAND) {
            if (held.is(ModItems.SURFACE_COBBLESTONE_BLOCK_ITEM.get()) && player.isShiftKeyDown()) {
                held.shrink(1);
                int flakes = event.getLevel().random.nextFloat() < 0.60f ? 2 : 1;
                ItemStack flake = new ItemStack(ModItems.FLINT_FLAKE.get(), flakes);
                net.minecraft.world.Containers.dropItemStack(event.getLevel(), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, flake);
                event.getLevel().playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.6F, 1.4F);
                player.swing(event.getHand());
                if (event.getLevel() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.CRIT,
                            pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                            6, 0.2, 0.1, 0.2, 0.1);
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }

            if (held.is(ModItems.SURFACE_COBBLESTONE_BLOCK_ITEM.get())) {
                ItemStack cobblestone = findSurfaceCobblestone(player);
                if (!cobblestone.isEmpty()) {
                    cobblestone.shrink(1);
                    held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
                    int flakes = event.getLevel().random.nextFloat() < 0.80f ? 3 : 2;
                    ItemStack flake = new ItemStack(ModItems.FLINT_FLAKE.get(), flakes);
                    net.minecraft.world.Containers.dropItemStack(event.getLevel(), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, flake);
                    event.getLevel().playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.7F, 1.2F);
                    player.swing(event.getHand());
                    if (event.getLevel() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.CRIT,
                                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                                10, 0.3, 0.1, 0.3, 0.15);
                    }
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                    return;
                }
            }
        }

        if (isShovel(held) && isDirtLike(state) && player.isShiftKeyDown()) {
            PitDiggingProgress existing = pitDiggingProgress.get(player);
            boolean freshDig = existing == null || !existing.pos.equals(pos);
            if (freshDig) {
                pitDiggingProgress.put(player, new PitDiggingProgress(pos));

                // 潜行+铲按在土上：既是挖窑坑的起手（按住不放），也顺手翻一遍土（一下即算）。
                // 蚯蚓只在这一下里掷：按住时客户端会反复发右键事件，不能每次掷。
                if (event.getLevel().getRandom().nextFloat() < 0.50F) {
                    int count = 2 + event.getLevel().getRandom().nextInt(3);
                    ItemStack earthworm = new ItemStack(ModItems.EARTHWORM.get(), count);
                    if (!player.getInventory().add(earthworm)) {
                        player.drop(earthworm, false);
                    }
                    held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
                    event.getLevel().playSound(null, pos, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 0.6F, 1.0F);
                    useBlock(event.getLevel(), pos, MAX_USAGE);

                    if (event.getLevel() instanceof ServerLevel serverLevel) {
                        ItemStack displayStack = new ItemStack(ModItems.EARTHWORM.get());
                        for (int i = 0; i < 6; i++) {
                            double offsetX = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                            double offsetY = serverLevel.random.nextDouble() * 0.3;
                            double offsetZ = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                            serverLevel.sendParticles(
                                new ItemParticleOption(ParticleTypes.ITEM, displayStack),
                                pos.getX() + 0.5 + offsetX,
                                pos.getY() + 0.5 + offsetY,
                                pos.getZ() + 0.5 + offsetZ,
                                1, 0.0, 0.0, 0.0, 0.0);
                        }
                    }
                } else {
                    event.getLevel().playSound(null, pos, SoundEvents.GRASS_HIT, SoundSource.BLOCKS, 0.3F, 1.0F);
                    if (event.getLevel() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(
                            new BlockParticleOption(ParticleTypes.BLOCK, state),
                            pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                            3, 0.2, 0.1, 0.2, 0.0);
                    }
                }
            }
            return;
        }

        if (isShovel(held) && isClaySource(state)) {
            Level clayLevel = event.getLevel();
            boolean looseClay = state.is(Blocks.CLAY) || state.is(Blocks.MUD);
            int count = 1 + clayLevel.getRandom().nextInt(2);
            ItemStack clay = new ItemStack(ModItems.RAW_CLAY.get(), count);
            if (!player.getInventory().add(clay)) {
                player.drop(clay, false);
            }
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
            clayLevel.playSound(null, pos, looseClay ? SoundEvents.GRAVEL_BREAK : SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
            if (looseClay) {
                useBlock(clayLevel, pos, MAX_USAGE);
            } else {
                // 黏土岩/泥岩是岩石，刮净后连带掉下岩块，不至于白挖
                useBlock(clayLevel, pos, MAX_USAGE + 1, true);
            }

            if (event.getLevel() instanceof ServerLevel serverLevel) {
                ItemStack displayStack = new ItemStack(ModItems.RAW_CLAY.get());
                for (int i = 0; i < 8; i++) {
                    double offsetX = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                    double offsetY = serverLevel.random.nextDouble() * 0.5;
                    double offsetZ = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                    serverLevel.sendParticles(
                        new ItemParticleOption(ParticleTypes.ITEM, displayStack),
                        pos.getX() + 0.5 + offsetX,
                        pos.getY() + 0.5 + offsetY,
                        pos.getZ() + 0.5 + offsetZ,
                        1, 0.0, 0.0, 0.0, 0.0);
                }
            }

            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (event.getHand() == InteractionHand.MAIN_HAND && held.is(Items.STICK) && isDirtLike(state)
                && player.isShiftKeyDown()) {
            if (event.getLevel().getRandom().nextFloat() < 0.40F) {
                int count = 1 + event.getLevel().getRandom().nextInt(3);
                ItemStack earthworm = new ItemStack(ModItems.EARTHWORM.get(), count);
                if (!player.getInventory().add(earthworm)) {
                    player.drop(earthworm, false);
                }
                event.getLevel().playSound(null, pos, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 0.6F, 1.0F);
                useBlock(event.getLevel(), pos, MAX_USAGE);

                if (event.getLevel() instanceof ServerLevel serverLevel) {
                    ItemStack displayStack = new ItemStack(ModItems.EARTHWORM.get());
                    for (int i = 0; i < 5; i++) {
                        double offsetX = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                        double offsetY = serverLevel.random.nextDouble() * 0.3;
                        double offsetZ = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                        serverLevel.sendParticles(
                            new ItemParticleOption(ParticleTypes.ITEM, displayStack),
                            pos.getX() + 0.5 + offsetX,
                            pos.getY() + 0.5 + offsetY,
                            pos.getZ() + 0.5 + offsetZ,
                            1, 0.0, 0.0, 0.0, 0.0);
                    }
                }
            } else {
                event.getLevel().playSound(null, pos, SoundEvents.GRASS_HIT, SoundSource.BLOCKS, 0.3F, 1.0F);
                if (event.getLevel() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, state),
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        3, 0.2, 0.1, 0.2, 0.0);
                }
            }
            if (!player.isCreative()) {
                held.shrink(1);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (event.getHand() == InteractionHand.MAIN_HAND && held.isEmpty() && isDirtLike(state)
                && player.isShiftKeyDown()) {
            if (event.getLevel().getRandom().nextFloat() < 0.12F) {
                ItemStack earthworm = new ItemStack(ModItems.EARTHWORM.get(), 1);
                if (!player.getInventory().add(earthworm)) {
                    player.drop(earthworm, false);
                }
                event.getLevel().playSound(null, pos, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 0.6F, 1.0F);
                useBlock(event.getLevel(), pos, MAX_USAGE);

                if (event.getLevel() instanceof ServerLevel serverLevel) {
                    ItemStack displayStack = new ItemStack(ModItems.EARTHWORM.get());
                    for (int i = 0; i < 4; i++) {
                        double offsetX = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                        double offsetY = serverLevel.random.nextDouble() * 0.3;
                        double offsetZ = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                        serverLevel.sendParticles(
                            new ItemParticleOption(ParticleTypes.ITEM, displayStack),
                            pos.getX() + 0.5 + offsetX,
                            pos.getY() + 0.5 + offsetY,
                            pos.getZ() + 0.5 + offsetZ,
                            1, 0.0, 0.0, 0.0, 0.0);
                    }
                }
            } else {
                event.getLevel().playSound(null, pos, SoundEvents.GRASS_HIT, SoundSource.BLOCKS, 0.3F, 1.0F);
                if (event.getLevel() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, state),
                        pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        3, 0.2, 0.1, 0.2, 0.0);
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (event.getHand() == InteractionHand.MAIN_HAND && held.isEmpty() && isGrassLike(state)
                && player.isShiftKeyDown()) {
            ItemStack fiber = new ItemStack(ModItems.GRASS_FIBER.get(), 1);
            if (!player.getInventory().add(fiber)) {
                player.drop(fiber, false);
            }
            event.getLevel().playSound(null, pos, SoundEvents.GRASS_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
            useBlock(event.getLevel(), pos, MAX_USAGE);

            if (event.getLevel() instanceof ServerLevel serverLevel) {
                ItemStack displayStack = new ItemStack(ModItems.GRASS_FIBER.get());
                for (int i = 0; i < 4; i++) {
                    double offsetX = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                    double offsetY = serverLevel.random.nextDouble() * 0.5;
                    double offsetZ = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                    serverLevel.sendParticles(
                        new ItemParticleOption(ParticleTypes.ITEM, displayStack),
                        pos.getX() + 0.5 + offsetX,
                        pos.getY() + 0.5 + offsetY,
                        pos.getZ() + 0.5 + offsetZ,
                        1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (held.is(TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/knives"))) && isGrassLike(state)
                && player.isShiftKeyDown()) {
            int count = 1 + event.getLevel().getRandom().nextInt(2);
            ItemStack fiber = new ItemStack(ModItems.GRASS_FIBER.get(), count);
            if (!player.getInventory().add(fiber)) {
                player.drop(fiber, false);
            }
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
            event.getLevel().playSound(null, pos, SoundEvents.GRASS_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
            useBlock(event.getLevel(), pos, MAX_USAGE);

            if (event.getLevel() instanceof ServerLevel serverLevel) {
                ItemStack displayStack = new ItemStack(ModItems.GRASS_FIBER.get());
                for (int i = 0; i < 8; i++) {
                    double offsetX = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                    double offsetY = serverLevel.random.nextDouble() * 0.5;
                    double offsetZ = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                    serverLevel.sendParticles(
                        new ItemParticleOption(ParticleTypes.ITEM, displayStack),
                        pos.getX() + 0.5 + offsetX,
                        pos.getY() + 0.5 + offsetY,
                        pos.getZ() + 0.5 + offsetZ,
                        1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)
                && held.is(TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/knives")))) {
            if (event.getLevel().getRandom().nextFloat() < 0.30F) {
                ItemStack riceHusk = new ItemStack(ModItems.RICE_HUSK.get());
                if (!player.getInventory().add(riceHusk)) {
                    player.drop(riceHusk, false);
                }
            }
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
            event.getLevel().playSound(null, pos, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
            useBlock(event.getLevel(), pos, MAX_USAGE);

            if (event.getLevel() instanceof ServerLevel serverLevel) {
                ItemStack displayStack = new ItemStack(ModItems.RICE_HUSK.get());
                for (int i = 0; i < 8; i++) {
                    double offsetX = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                    double offsetY = serverLevel.random.nextDouble() * 0.5;
                    double offsetZ = (serverLevel.random.nextDouble() - 0.5) * 0.5;
                    serverLevel.sendParticles(
                        new ItemParticleOption(ParticleTypes.ITEM, displayStack),
                        pos.getX() + 0.5 + offsetX,
                        pos.getY() + 0.5 + offsetY,
                        pos.getZ() + 0.5 + offsetZ,
                        1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
    }

    /**
     * 燧石铲、粗制燧石铲、磨制石铲都算铲：挖黏土、挖窑坑、翻土出蚯蚓一律走这一个判断，
     * 特意不写 instanceof ShovelItem——原版铁铲不该绕过石器进度；以后再加铲子在这里添一行。
     */
    private static boolean isShovel(ItemStack stack) {
        return stack.is(ModItems.FLINT_SHOVEL.get())
                || stack.is(ModItems.CRUDE_FLINT_SHOVEL.get())
                || stack.is(ModItems.POLISHED_STONE_SHOVEL.get());
    }

    private static boolean isDirtLike(BlockState state) {
        return state.is(Blocks.DIRT) ||
                state.is(Blocks.GRASS_BLOCK) ||
                state.is(Blocks.COARSE_DIRT) ||
                state.is(Blocks.PODZOL) ||
                state.is(Blocks.MYCELIUM) ||
                state.is(Blocks.ROOTED_DIRT);
    }

    /**
     * 能刮出原生黏土团的方块：黏土块、泥，以及地质系统里由黏土压实而成的黏土岩与泥岩。
     * 沙子/砂砾不再产出黏土。
     */
    private static boolean isClaySource(BlockState state) {
        return state.is(Blocks.CLAY) ||
                state.is(Blocks.MUD) ||
                state.is(ModGeoBlocks.getBlock(RockClass.CLAYSTONE)) ||
                state.is(ModGeoBlocks.getBlock(RockClass.MUDSTONE));
    }

    private static boolean isGrassLike(BlockState state) {
        return state.is(Blocks.GRASS) ||
                state.is(Blocks.TALL_GRASS) ||
                state.is(Blocks.FERN) ||
                state.is(Blocks.LARGE_FERN);
    }

    /** 这一格是不是能薅草纤维的草（草 / 高草 / 蕨 / 大蕨）。 */
    public static boolean isPluckableGrass(BlockState state) {
        return isGrassLike(state);
    }

    /**
     * 村民割草：与玩家空手潜行右键同一条规则、同一份磨损计数——
     * 薅一把得 1 根草纤维，累计 3 把把这丛草薅没（destroyBlock 不掉种子）。
     *
     * @return 这一格确实有草、薅到了；没草返回 false
     */
    public static boolean pluckGrassFiber(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!isGrassLike(state)) {
            return false;
        }
        level.playSound(null, pos, SoundEvents.GRASS_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
        ItemStack displayStack = new ItemStack(ModItems.GRASS_FIBER.get());
        for (int i = 0; i < 4; i++) {
            double offsetX = (level.random.nextDouble() - 0.5) * 0.5;
            double offsetY = level.random.nextDouble() * 0.5;
            double offsetZ = (level.random.nextDouble() - 0.5) * 0.5;
            level.sendParticles(
                    new ItemParticleOption(ParticleTypes.ITEM, displayStack),
                    pos.getX() + 0.5 + offsetX,
                    pos.getY() + 0.5 + offsetY,
                    pos.getZ() + 0.5 + offsetZ,
                    1, 0.0, 0.0, 0.0, 0.0);
        }
        useBlock(level, pos, MAX_USAGE);
        return true;
    }

    private static boolean isKnappableStone(BlockState state) {
        return state.is(Blocks.STONE) ||
                state.is(Blocks.GRANITE) ||
                state.is(Blocks.ANDESITE) ||
                state.is(Blocks.DIORITE) ||
                state.is(Blocks.DEEPSLATE) ||
                state.is(Blocks.TUFF) ||
                state.is(Blocks.BASALT) ||
                state.is(Blocks.SMOOTH_BASALT) ||
                state.is(Blocks.CALCITE) ||
                state.is(Blocks.DRIPSTONE_BLOCK) ||
                state.is(Blocks.SANDSTONE) ||
                state.is(Blocks.OBSIDIAN);
    }

    private static ItemStack findSurfaceCobblestone(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ModItems.SURFACE_COBBLESTONE_BLOCK_ITEM.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void useBlock(Level level, BlockPos pos, int maxUsage) {
        useBlock(level, pos, maxUsage, false);
    }

    private static void useBlock(Level level, BlockPos pos, int maxUsage, boolean dropBlock) {
        int count = blockUsageCount.getOrDefault(pos, 0) + 1;
        if (count >= maxUsage) {
            blockUsageCount.remove(pos);
            level.destroyBlock(pos, dropBlock);
        } else {
            blockUsageCount.put(pos, count);
        }
    }

    /** 四种大砾石 → 对应石砧；别的方块不接这一手。 */
    private static Block anvilForBoulder(BlockState state) {
        if (state.is(ModBlocks.QUARTZITE_BOULDER.get())) {
            return ModBlocks.QUARTZITE_ANVIL.get();
        }
        if (state.is(ModBlocks.QUARTZ_SANDSTONE_BOULDER.get())) {
            return ModBlocks.QUARTZ_SANDSTONE_ANVIL.get();
        }
        if (state.is(ModBlocks.COARSE_SANDSTONE_BOULDER.get())) {
            return ModBlocks.COARSE_SANDSTONE_ANVIL.get();
        }
        if (state.is(ModBlocks.BASALT_BOULDER.get())) {
            return ModBlocks.BASALT_ANVIL.get();
        }
        return null;
    }

    /** 凿一下石头：磨损 1 点；到最后一刻跟敲人时一样改成给碎石，不至于白坏一把凿子。 */
    private static void wearChisel(ItemStack chisel, Player player, InteractionHand hand) {
        if (chisel.isEmpty() || player.isCreative()) {
            return;
        }
        if (chisel.getDamageValue() >= chisel.getMaxDamage() - 1) {
            ActionBarGate.notify(player,
                    Component.translatable("message.forgeborneodyssey.chisel_worn_out"));
            chisel.setDamageValue(chisel.getMaxDamage() - 2);
        } else {
            chisel.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
    }
}