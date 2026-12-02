package com.lwx.forgeborneodyssey.util;

import com.lwx.forgeborneodyssey.quality.QualityHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerStrengthManager {

    private static final Map<UUID, CachedWeight> WEIGHT_CACHE = new HashMap<>();

    private static final class CachedWeight {
        private final double grams;
        private final long tick;

        private CachedWeight(double grams, long tick) {
            this.grams = grams;
            this.tick = tick;
        }
    }

    public static final String KEY_STRENGTH = "forgeborneodyssey:strength";
    public static final String KEY_PROGRESS = "forgeborneodyssey:strength_progress";

    public static boolean isSystemEnabled() {
        return ConfigManager.INSTANCE.enableStrengthSystem.get();
    }

    public static final int MIN_STRENGTH_LEVEL = 0;

    private static final double QUALITY_TO_WEIGHT = 1000.0;

    public static int getStrengthLevel(Player player) {
        CompoundTag persistentData = player.getPersistentData();
        return persistentData.getInt(KEY_STRENGTH);
    }

    public static void setStrengthLevel(Player player, int level) {
        int max = ConfigManager.INSTANCE.maxStrengthLevel.get();
        int clamped = Math.max(MIN_STRENGTH_LEVEL, Math.min(max, level));
        CompoundTag persistentData = player.getPersistentData();
        persistentData.putInt(KEY_STRENGTH, clamped);
        applyStrengthAttributes(player);
    }

    public static float getTrainingProgress(Player player) {
        CompoundTag persistentData = player.getPersistentData();
        return persistentData.getFloat(KEY_PROGRESS);
    }

    public static void setTrainingProgress(Player player, float progress) {
        CompoundTag persistentData = player.getPersistentData();
        persistentData.putFloat(KEY_PROGRESS, Math.max(0.0f, progress));
    }

    public static float getProgressRequired(int currentLevel) {
        return (float) (ConfigManager.INSTANCE.progressPerLevelBase.get()
                + currentLevel * ConfigManager.INSTANCE.progressPerLevelIncrement.get());
    }

    public static double getMaxCarryCapacity(Player player) {
        if (!isSystemEnabled()) {
            return Double.MAX_VALUE;
        }
        int level = getStrengthLevel(player);
        return ConfigManager.INSTANCE.baseCarryCapacity.get() + level * ConfigManager.INSTANCE.strengthBonusPerLevel.get();
    }

    public static int getDebuffReduction(Player player) {
        return getStrengthLevel(player) / 10;
    }

    public static double getStrengthBonusPerLevel() {
        return ConfigManager.INSTANCE.strengthBonusPerLevel.get();
    }

    public static float getBaseTrainingRate() {
        return ConfigManager.INSTANCE.baseTrainingRate.get().floatValue();
    }

    public static double getTrainingActivationRatio() {
        return ConfigManager.INSTANCE.trainingActivationRatio.get();
    }

    public static int getMaxStrengthLevel() {
        return ConfigManager.INSTANCE.maxStrengthLevel.get();
    }

    private static final UUID HEALTH_MODIFIER_UUID = UUID.fromString("a1b2c3d4-1111-4e5f-8a9b-0c1d2e3f4a5b");
    private static final UUID DAMAGE_MODIFIER_UUID = UUID.fromString("a1b2c3d4-2222-4e5f-8a9b-0c1d2e3f4a5b");
    private static final UUID KNOCKBACK_MODIFIER_UUID = UUID.fromString("a1b2c3d4-3333-4e5f-8a9b-0c1d2e3f4a5b");

    private static final double HEALTH_PER_LEVEL = 0.5;
    private static final double DAMAGE_PER_LEVEL = 0.03;
    private static final double KNOCKBACK_PER_LEVEL = 0.01;

    public static void applyStrengthAttributes(Player player) {
        if (!isSystemEnabled()) {
            applyModifier(player, Attributes.MAX_HEALTH, HEALTH_MODIFIER_UUID,
                    "strength_health", 0.0, AttributeModifier.Operation.ADDITION);
            applyModifier(player, Attributes.ATTACK_DAMAGE, DAMAGE_MODIFIER_UUID,
                    "strength_damage", 0.0, AttributeModifier.Operation.ADDITION);
            applyModifier(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_MODIFIER_UUID,
                    "strength_knockback", 0.0, AttributeModifier.Operation.ADDITION);
            return;
        }
        int level = getStrengthLevel(player);
        applyModifier(player, Attributes.MAX_HEALTH, HEALTH_MODIFIER_UUID,
                "strength_health", level * HEALTH_PER_LEVEL, AttributeModifier.Operation.ADDITION);
        applyModifier(player, Attributes.ATTACK_DAMAGE, DAMAGE_MODIFIER_UUID,
                "strength_damage", level * DAMAGE_PER_LEVEL, AttributeModifier.Operation.ADDITION);
        applyModifier(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_MODIFIER_UUID,
                "strength_knockback", level * KNOCKBACK_PER_LEVEL, AttributeModifier.Operation.ADDITION);
    }

    private static void applyModifier(Player player, net.minecraft.world.entity.ai.attributes.Attribute attribute,
            UUID uuid, String name, double value, AttributeModifier.Operation operation) {
        var instance = player.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(uuid);
        if (value != 0.0) {
            instance.addPermanentModifier(new AttributeModifier(uuid, name, value, operation));
        }
    }

    public static boolean addTrainingProgress(Player player, float amount) {
        if (!isSystemEnabled()) {
            return false;
        }
        int currentLevel = getStrengthLevel(player);
        if (currentLevel >= getMaxStrengthLevel()) {
            return false;
        }

        float currentProgress = getTrainingProgress(player);
        float required = getProgressRequired(currentLevel);
        float newProgress = currentProgress + amount;

        if (newProgress >= required) {
            newProgress -= required;
            setStrengthLevel(player, currentLevel + 1);
            setTrainingProgress(player, newProgress);
            player.heal((float) HEALTH_PER_LEVEL);
            return true;
        } else {
            setTrainingProgress(player, newProgress);
            return false;
        }
    }

    public static final float FORGING_TRAINING_AMOUNT = 5.0f;
    public static final float ROCK_MINING_TRAINING_AMOUNT = 2.0f;
    public static final float FIRE_CRACK_TRAINING_AMOUNT = 1.0f;
    public static final float ARCHERY_TRAINING_AMOUNT = 2.0f;

    public static void rewardForgingTraining(Player player) {
        addTrainingProgress(player, FORGING_TRAINING_AMOUNT);
    }

    public static void rewardRockMiningTraining(Player player) {
        addTrainingProgress(player, ROCK_MINING_TRAINING_AMOUNT);
    }

    public static void rewardFireCrackTraining(Player player) {
        addTrainingProgress(player, FIRE_CRACK_TRAINING_AMOUNT);
    }

    public static void rewardArcheryTraining(Player player) {
        addTrainingProgress(player, ARCHERY_TRAINING_AMOUNT);
    }

    public static double getArcheryDamageBonus(Player player) {
        if (!isSystemEnabled()) return 0.0;
        return getStrengthLevel(player) * DAMAGE_PER_LEVEL;
    }

    private static final float[] STRESS_MULTIPLIER = { 1.0f, 0.85f, 0.7f, 0.5f, 0.3f };
    private static final float[] COOLDOWN_MULTIPLIER = { 1.0f, 1.1f, 1.25f, 1.5f, 2.0f };
    // 轻超重不再白挥：等级 1（≤1.25× 上限）也是 100%，只有明显负重才失手。
    // 石作/雕刻一件只要 2–3 下，每下 10% 左右的失手率会让人感觉「挥不动」，故把曲线往后推一档。
    private static final float[] FORGING_MULTIPLIER = { 1.0f, 1.0f, 0.92f, 0.8f, 0.6f };
    private static final float[] CAVEIN_BONUS = { 0.0f, 0.03f, 0.06f, 0.10f, 0.15f };
    private static final float[] CLIMB_MULTIPLIER = { 1.0f, 0.9f, 0.75f, 0.55f, 0.35f };

    private static final float STRENGTH_BONUS_PER_LEVEL = 0.006f;
    private static final float STRENGTH_FORGE_BONUS_PER_LEVEL = 0.004f;
    private static final float STRENGTH_CAVEIN_REDUCTION_PER_LEVEL = 0.001f;
    private static final float COOLDOWN_MIN_MULTIPLIER = 0.3f;

    public static int getEffectiveWeightLevel(Player player) {
        if (!isSystemEnabled()) {
            return 0;
        }
        double totalWeight = calculateTotalWeight(player);
        double maxCapacity = getMaxCarryCapacity(player);

        if (totalWeight <= maxCapacity) {
            return 0;
        }

        double ratio = totalWeight / maxCapacity;
        int strengthLevel = getStrengthLevel(player);
        int reduction = strengthLevel / 10;

        int rawLevel;
        if (ratio >= 2.0) rawLevel = 4;
        else if (ratio >= 1.5) rawLevel = 3;
        else if (ratio >= 1.25) rawLevel = 2;
        else rawLevel = 1;

        return Math.max(0, rawLevel - reduction);
    }

    public static float getMiningStressMultiplier(Player player) {
        if (!isSystemEnabled()) return 1.0f;
        int level = getStrengthLevel(player);
        return STRESS_MULTIPLIER[getEffectiveWeightLevel(player)] * (1.0f + level * STRENGTH_BONUS_PER_LEVEL);
    }

    public static float getMiningCooldownMultiplier(Player player) {
        if (!isSystemEnabled()) return 1.0f;
        int level = getStrengthLevel(player);
        return COOLDOWN_MULTIPLIER[getEffectiveWeightLevel(player)]
                * Math.max(COOLDOWN_MIN_MULTIPLIER, 1.0f - level * STRENGTH_BONUS_PER_LEVEL);
    }

    public static float getForgingEfficiencyMultiplier(Player player) {
        if (!isSystemEnabled()) return 1.0f;
        int level = getStrengthLevel(player);
        return Math.min(1.0f,
                FORGING_MULTIPLIER[getEffectiveWeightLevel(player)] * (1.0f + level * STRENGTH_FORGE_BONUS_PER_LEVEL));
    }

    public static float getCaveInChanceBonus(Player player) {
        if (!isSystemEnabled()) return 0.0f;
        int level = getStrengthLevel(player);
        return CAVEIN_BONUS[getEffectiveWeightLevel(player)] - level * STRENGTH_CAVEIN_REDUCTION_PER_LEVEL;
    }

    public static float getClimbCrawlMultiplier(Player player) {
        if (!isSystemEnabled()) return 1.0f;
        return CLIMB_MULTIPLIER[getEffectiveWeightLevel(player)];
    }

    public static double calculateTotalWeight(Player player) {
        // 同一 tick 内负重会被 WeightDebuffHandler、StrengthTrainingHandler 和 HUD 反复索取，
        // 而每次都要遍历 41 格并递归解析容器 NBT，故按 tick 缓存一份。
        long tick = player.level().getGameTime();
        UUID id = player.getUUID();
        CachedWeight cached = WEIGHT_CACHE.get(id);
        if (cached != null && cached.tick == tick) {
            return cached.grams;
        }
        double total = computeTotalWeight(player);
        if (WEIGHT_CACHE.size() > 128) {
            WEIGHT_CACHE.clear();
        }
        WEIGHT_CACHE.put(id, new CachedWeight(total, tick));
        return total;
    }

    private static double computeTotalWeight(Player player) {
        double total = 0.0;
        Inventory inventory = player.getInventory();

        for (ItemStack stack : inventory.items) {
            total += getStackWeight(stack);
        }
        for (ItemStack stack : inventory.armor) {
            total += getStackWeight(stack);
        }
        total += getStackWeight(player.getOffhandItem());

        return total;
    }

    /**
     * 流体按 1 g/mB 当克数只对水碰巧合适：岩浆约 3 g/mB，熔融金属 7–9 g/mB。
     */
    private static double fluidGramsPerMb(FluidStack fluidStack) {
        ResourceLocation key = ForgeRegistries.FLUIDS.getKey(fluidStack.getFluid());
        String path = key == null ? "" : key.getPath();
        if (path.contains("molten")) {
            return 7.0;
        }
        if (path.equals("lava")) {
            return 3.0;
        }
        return 1.0;
    }

    private static double getStackWeight(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0;
        }
        // 不再要求栈上已有质量标签：原版物品，以及从创造模式、/give、箱子 shift 取出、
        // 漏斗/发射器转移进来的物品都不经过拾取事件，若只认标签就会一直按 0 g 计重。
        // getWeightForCalc 对未赋质量的栈会回退到档位计算并写回，等于顺手补齐。
        double weight = QualityHelper.getWeightForCalc(stack) * stack.getCount();
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            if (tag.contains("Items")) {
                ListTag items = tag.getList("Items", CompoundTag.TAG_COMPOUND);
                double contentsWeight = 0.0;
                for (int i = 0; i < items.size(); i++) {
                    CompoundTag itemTag = items.getCompound(i);
                    ItemStack containedStack = ItemStack.of(itemTag);
                    contentsWeight += getStackWeight(containedStack);
                }
                weight += contentsWeight * stack.getCount();
            }
            if (tag.contains("Fluid")) {
                FluidStack fluidStack = FluidStack.loadFluidStackFromNBT(tag.getCompound("Fluid"));
                if (!fluidStack.isEmpty()) {
                    weight += fluidStack.getAmount() * fluidGramsPerMb(fluidStack) * stack.getCount();
                }
            }
        }
        return weight;
    }

    public static String getStrengthLevelName(int level) {
        if (level >= 45) return "铁人";
        if (level >= 35) return "壮汉";
        if (level >= 25) return "结实";
        if (level >= 15) return "健壮";
        if (level >= 8) return "有力";
        if (level >= 3) return "初窥门径";
        return "弱不禁风";
    }

    public static void resetStrength(Player player) {
        setStrengthLevel(player, 0);
        setTrainingProgress(player, 0.0f);
    }
}