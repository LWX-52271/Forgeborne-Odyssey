package com.lwx.forgeborneodyssey.util;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 敲石（打制石器）的判定。
 *
 * <p>玩家双手各持一块地表圆石，右键打开敲石面板：刀 / 铲 / 镰 / 矛 各占一页，最后一页是石坯
 * （斧 / 锛 / 铲 / 镰 四种坯子四选一）。选中之后才真的开敲：先掷一次成功率，成了得所选器物，
 * 失手就只剩几片碎燧石。</p>
 *
 * <p>成功率沿用熟练度体系（{@link KnappingProficiency}）：三成起步，每敲一次长一点手感，
 * 练满最多五成。以前是"随机出一样"，现在玩家能指定想要什么——代价就是可能什么都敲不出来。</p>
 */
public final class Knapping {

    public static final int TOOL_KNIFE = 0;
    public static final int TOOL_SHOVEL = 1;
    public static final int TOOL_SICKLE = 2;
    public static final int TOOL_SPEAR = 3;
    /** 石坯组第一件：石斧坯。敲出来只是坯，刃口还得上磨石磨（P8）。 */
    public static final int TOOL_AXE = 4;
    /** 石锛坯：跟斧坯一样得上磨石，锛是横刃。 */
    public static final int TOOL_ADZE = 5;
    /** 石铲坯：刃宽，劈土用。 */
    public static final int TOOL_SHOVEL_HEAD = 6;
    /** 石镰坯：弧刃，割草用。 */
    public static final int TOOL_SICKLE_HEAD = 7;
    public static final int TOOL_COUNT = 8;

    /** 四件石坯挤在同一个页签里四选一：页签不因为坯料多而变窄。 */
    public static final int BLANK_FIRST = TOOL_AXE;
    public static final int BLANK_COUNT = 4;

    /** 面板页签数：刀 / 铲 / 镰 / 矛 各一页，最后一页是石坯。 */
    public static final int TAB_COUNT = 5;
    public static final int TAB_BLANK = 4;

    /** 面板页签的次序标识，仅用于拼 lang key（gui.forgeborneodyssey.knapping.desc.*）。 */
    public static final String[] TAB_KEYS = {"knife", "shovel", "sickle", "spear", "blank"};

    /** 一片燧石片的固定质量（克）：固定值才能叠成一格。 */
    private static final double FLINT_FLAKE_GRAMS = 12.0;

    private Knapping() {
    }

    public static Item toolItem(int toolId) {
        return switch (toolId) {
            case TOOL_KNIFE -> ModItems.CRUDE_FLINT_KNIFE.get();
            case TOOL_SHOVEL -> ModItems.CRUDE_FLINT_SHOVEL.get();
            case TOOL_SICKLE -> ModItems.CRUDE_FLINT_SICKLE.get();
            case TOOL_SPEAR -> ModItems.CRUDE_STONE_SPEAR.get();
            case TOOL_AXE -> ModItems.STONE_AXE_HEAD.get();
            case TOOL_ADZE -> ModItems.STONE_ADZE_HEAD.get();
            case TOOL_SHOVEL_HEAD -> ModItems.STONE_SHOVEL_HEAD.get();
            case TOOL_SICKLE_HEAD -> ModItems.STONE_SICKLE_HEAD.get();
            default -> ModItems.CRUDE_FLINT_KNIFE.get();
        };
    }

    /** 打制石器（无柄燧石质）的真实质量，单位克。 */
    public static double toolWeight(int toolId) {
        return switch (toolId) {
            case TOOL_KNIFE -> 70.0;
            case TOOL_SHOVEL -> 120.0;
            case TOOL_SICKLE -> 90.0;
            case TOOL_SPEAR -> 160.0;
            case TOOL_AXE -> 200.0;
            case TOOL_ADZE -> 200.0;
            case TOOL_SHOVEL_HEAD -> 140.0;
            case TOOL_SICKLE_HEAD -> 120.0;
            default -> 80.0;
        };
    }

    /** 双手都得握着地表圆石 —— 一块当石砧、一块当锤。 */
    public static boolean canKnap(Player player) {
        Item stone = ModItems.SURFACE_COBBLESTONE_BLOCK_ITEM.get();
        return player.getMainHandItem().is(stone) && player.getOffhandItem().is(stone);
    }

    /**
     * 正式开敲：扣料、掷成败、掉产物。
     *
     * @return 是否敲成
     */
    public static boolean perform(ServerPlayer player, int toolId) {
        if (toolId < 0 || toolId >= TOOL_COUNT) {
            return false;
        }
        if (!canKnap(player)) {
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.knapping.need_stones"));
            return false;
        }

        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();
        if (!player.getAbilities().instabuild) {
            mainHand.shrink(1);
            offHand.shrink(1);
        }

        RandomSource random = player.getRandom();

        // 响是敲，不是砸：石碰石，音高随每一下手感浮动
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.8F, 0.8F + random.nextFloat() * 0.4F);

        float chance = KnappingProficiency.getToolChance(player);
        KnappingProficiency.addProficiency(player);

        if (random.nextFloat() < chance) {
            ItemStack tool = new ItemStack(toolItem(toolId));
            QualityHelper.setWeightGrams(tool, toolWeight(toolId) * (0.90 + random.nextDouble() * 0.20));
            Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), tool);
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.knapping.success",
                    toolItem(toolId).getDescription()));
            return true;
        }

        int count = 2 + random.nextInt(2);
        for (int i = 0; i < count; i++) {
            ItemStack flake = new ItemStack(ModItems.FLINT_FLAKE.get());
            QualityHelper.setWeightGrams(flake, FLINT_FLAKE_GRAMS);
            Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), flake);
        }
        ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.knapping.fail", count));
        return false;
    }
}
