package com.lwx.forgeborneodyssey.core;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.HotItemState;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * 杂项模组事件处理器
 * 包含：赭石颜料涂色、燃料、软化铜坯料冷却、玩家事件、定期清理
 */
@Mod.EventBusSubscriber(modid = "forgeborneodyssey", bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ModEventHandlers {

    private static final Map<Player, Map<Integer, Integer>> softCopperCooldownMap = new HashMap<>();

    private static int cleanupCounter = 0;
    private static final int CLEANUP_INTERVAL = 12000;

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        if (level.getServer() != null && !level.getServer().isReady()) return;

        cleanupCounter++;
        if (cleanupCounter >= CLEANUP_INTERVAL) {
            cleanupCounter = 0;
            performPeriodicCleanup(level);
        }
    }

    private static void performPeriodicCleanup(ServerLevel level) {
        softCopperCooldownMap.entrySet().removeIf(entry -> {
            Player player = entry.getKey();
            return player.level() == null || player.level().isClientSide;
        });
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Player player = event.player;

        updateWoodenTongs(player.getMainHandItem(), player.level());
        updateWoodenTongs(player.getOffhandItem(), player.level());

        updateSoftCopperCooling(player);
        updateHotItems(player);
    }

    /** 出窑成品的“烫手”标记：到点自动清掉（纯表现，不拦任何逻辑） */
    private static void updateHotItems(Player player) {
        if (player.level().isClientSide) return;
        long time = player.level().getGameTime();
        if (time % 20L != 0L) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (HotItemState.isHot(stack) && HotItemState.remainingSeconds(stack, time) <= 0) {
                HotItemState.clearHot(stack);
            }
        }
    }

    private static void updateWoodenTongs(ItemStack stack, net.minecraft.world.level.Level level) {
        if (stack.getItem() instanceof com.lwx.forgeborneodyssey.items.tools.WoodenTongsItem tongsItem) {
            tongsItem.updateUsing(stack, level);
        }
    }

    private static void updateSoftCopperCooling(Player player) {
        if (player.level().isClientSide) return;

        softCopperCooldownMap.putIfAbsent(player, new HashMap<>());
        Map<Integer, Integer> cooldowns = softCopperCooldownMap.get(player);

        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);

            if (stack.getItem() == ModItems.SOFT_COPPER_BILLET.get()) {
                int cooldown = cooldowns.getOrDefault(i, 0);
                cooldown++;
                cooldowns.put(i, cooldown);

                if (cooldown >= 1800) {
                    ItemStack copperBillet = new ItemStack(ModItems.COPPER_BILLET.get(), stack.getCount());

                    if (stack.hasTag()) {
                        copperBillet.setTag(stack.getTag().copy());
                    }

                    player.getInventory().setItem(i, copperBillet);
                    cooldowns.remove(i);
                }
            } else {
                cooldowns.remove(i);
            }
        }
    }

    private static final int[] OCHRE_COLORS = {
        0xBC4A3C,
        0x8B2A1F,
        0x2A1F1A,
        0xE8C547
    };

    private static boolean isOchrePigment(ItemStack stack) {
        return stack.is(ModItems.YELLOW_OCHRE.get())
            || stack.is(ModItems.RED_OCHRE.get())
            || stack.is(ModItems.DARK_RED_OCHRE.get())
            || stack.is(ModItems.BLACK_OCHRE.get());
    }

    private static int getOchreColor(Item item) {
        if (item == ModItems.YELLOW_OCHRE.get()) return OCHRE_COLORS[3];
        if (item == ModItems.RED_OCHRE.get()) return OCHRE_COLORS[0];
        if (item == ModItems.DARK_RED_OCHRE.get()) return OCHRE_COLORS[1];
        if (item == ModItems.BLACK_OCHRE.get()) return OCHRE_COLORS[2];
        return 0;
    }

    private static String getOchreColorName(int color) {
        if (color == OCHRE_COLORS[0]) return "red_ochre";
        if (color == OCHRE_COLORS[1]) return "dark_red_ochre";
        if (color == OCHRE_COLORS[2]) return "black_ochre";
        if (color == OCHRE_COLORS[3]) return "yellow_ochre";
        return "";
    }

    private static boolean isPaintableItem(ItemStack stack) {
        Item item = stack.getItem();
        return item == ModItems.GREENWARE_CRUCIBLE.get()
            || item == ModItems.GREENWARE_BRICK.get()
            || item == ModItems.GREENWARE_BLOWPIPE.get()
            || item == ModItems.GREENWARE_STORAGE_POT.get()
            || item == ModItems.GREENWARE_WATER_JUG.get()
            || item == ModItems.GREENWARE_SPINNING_WHORL.get()
            || item == ModItems.GREENWARE_SLING_BULLET.get()
            || item == ModItems.GREENWARE_LADLE.get()
            || item == ModItems.CERAMIC_BLOWPIPE.get()
            || item == ModItems.CERAMIC_WATER_JUG.get()
            || item == ModItems.CERAMIC_SPINNING_WHORL.get()
            || item == ModItems.CERAMIC_SLING_BULLET.get()
            || item == ModItems.CERAMIC_LADLE.get()
            || item == ModItems.STORAGE_POT.get()
            || item == ModItems.FIRED_BRICK.get()
            || item == ModItems.GRAY_CRUCIBLE.get();
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack itemStack = event.getItemStack();
        Player player = event.getEntity();
        ItemStack offHand = player.getOffhandItem();

        if (itemStack.is(Items.FISHING_ROD)) {
            event.setCanceled(true);
            return;
        }

        if (isOchrePigment(offHand) && isPaintableItem(itemStack)) {
            int color = getOchreColor(offHand.getItem());
            if (color != 0 && !player.level().isClientSide) {
                CompoundTag tag = itemStack.getOrCreateTag();
                tag.putInt("OchreColor", color);
                offHand.shrink(1);
                player.level().playSound(null, player.blockPosition(),
                    SoundEvents.HONEYCOMB_WAX_ON, SoundSource.PLAYERS, 0.8F, 1.2F);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (HotItemState.isHot(stack)) {
            long time = event.getEntity() != null && event.getEntity().level() != null
                    ? event.getEntity().level().getGameTime() : 0L;
            int seconds = HotItemState.remainingSeconds(stack, time);
            if (seconds > 0) {
                event.getToolTip().add(Component.translatable("tooltip.forgeborneodyssey.hot", seconds)
                        .withStyle(ChatFormatting.RED));
            }
        }
        if (stack.hasTag() && stack.getTag().contains("OchreColor")) {
            int color = stack.getTag().getInt("OchreColor");
            String name = getOchreColorName(color);
            if (!name.isEmpty()) {
                Component line = Component.translatable("tooltip.forgeborneodyssey.pigment." + name)
                    .withStyle(ChatFormatting.GRAY);
                event.getToolTip().add(line);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        var data = player.getPersistentData();
        String key = ForgeborneOdyssey.MOD_ID + ":tutorial_book_received";

        if (data.getBoolean(key)) {
            return;
        }

        ItemStack book = new ItemStack(ModItems.TUTORIAL_GUIDE_BOOK.get());
        if (!player.getInventory().add(book)) {
            player.drop(book, false);
        }

        data.putBoolean(key, true);
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && event.getEntity() instanceof ServerPlayer newPlayer
                && event.getOriginal() instanceof ServerPlayer oldPlayer) {
            String key = ForgeborneOdyssey.MOD_ID + ":tutorial_book_received";
            if (oldPlayer.getPersistentData().getBoolean(key)) {
                newPlayer.getPersistentData().putBoolean(key, true);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        softCopperCooldownMap.remove(event.getEntity());
        ActionBarGate.forget(event.getEntity());
    }

    @SubscribeEvent
    public static void onFuelBurnTime(FurnaceFuelBurnTimeEvent event) {
        // 秒数只认 FuelTimes 一张表：原版熔炉与模组里各口炉子烧同一件东西得同样久。
        int burnTime = FuelTimes.of(event.getItemStack());
        if (burnTime > 0) {
            event.setBurnTime(burnTime);
        }
    }

    /**
     * 蹲下拿铲子右键泥土：就地挖个浅坑（M0 坩埚地炉）。
     * 必须蹲下——不蹲的原版右键是拍土径，让它先走原版逻辑。
     * 坑必须是实心地面、头上是空气，否则挖了也站不住。
     */
    @SubscribeEvent
    public static void onShovelDigPitFurnace(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Player player = event.getEntity();
        if (!player.isShiftKeyDown()) return;
        // 只从顶面往下挖，不从侧面掏坑
        if (event.getFace() != Direction.UP) return;

        ItemStack held = event.getItemStack();
        if (!(held.getItem() instanceof ShovelItem)) return;

        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.DIRT)) return;
        if (!level.getBlockState(pos.above()).isAir()) return;

        BlockPos below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return;

        if (!level.isClientSide) {
            level.setBlock(pos, ModBlocks.PIT_FURNACE.get().defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.8F, 0.9F);
            if (level instanceof ServerLevel serverLevel) {
                // 土块挖开，一阵土腥味
                serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        pos.getX() + 0.5D, pos.getY() + 0.6D, pos.getZ() + 0.5D,
                        18, 0.35D, 0.25D, 0.35D, 0.02D);
                serverLevel.sendParticles(ParticleTypes.POOF,
                        pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D,
                        4, 0.25D, 0.15D, 0.25D, 0.01D);
            }
            if (!player.getAbilities().instabuild) {
                held.hurtAndBreak(1, player, p -> {
                });
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}