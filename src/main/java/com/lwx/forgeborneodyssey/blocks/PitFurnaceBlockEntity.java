package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.FuelTimes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * 坩埚地炉：地上挖的浅坑里坐一只灰陶坩埚，四周堆柴炭，人蹲在旁边吹。
 *
 * 还原边界（见 docs/TECH_SPEC_HISTORY_XIA_M0.md）：
 *  - 只收氧化矿（孔雀石碎块/颗粒/铜焙砂）与自然铜，硫化矿必须先去焙烧堆；
 *  - 不配熔剂、不出合金、不做冰铜——那些是 M2 熔炼炉和竖炉的事；
 *  - 温度靠"吹"堆上去，不吹就停在 900℃ 上下，化不了铜；
 *  - 温度不够时铜留在渣里变成铜粒，攒够了还能回熔炼炉化锭。
 */
public class PitFurnaceBlockEntity extends BlockEntity {

    /** 一份料=一块孔雀石碎块/颗粒/铜焙砂。 */
    public static final int MAX_ORE = 4;
    /** 已聚成的铜水（锭当量）。 */
    public static final int MAX_MOLTEN = 2;
    /** 本次已出的铜粒，最多 4 颗（回熔炼炉 4 颗 = 1 锭）。 */
    public static final int MAX_PRILL = 4;
    /** 燃料最多堆 3 份，再多是白填。 */
    public static final int MAX_FUEL = 3;

    /** 自然上限：只靠柴火烧不到铜水线。 */
    public static final int NATURAL_TEMPERATURE = 900;
    /** 铜水线。 */
    public static final int HOLD_MIN_COPPER = 1080;
    /** 埚耐受线，超过开始累计超温。 */
    public static final int CRUCIBLE_LIMIT = 1150;
    /** 温度上限，吹不上去。 */
    public static final int MAX_TEMPERATURE = 1200;
    /** 铜水保持时间：1080℃ 以上持续这么久才聚得成铜水。 */
    public static final int HOLD_TICKS = 200;
    /** 超温累计这么久，埚裂。 */
    public static final int OVERHEAT_TICKS = 120;
    /** 环境温度。 */
    public static final int AMBIENT = 20;
    /** 每吹一口立刻抬多少度（之后靠 boost 缓慢爬）。 */
    public static final int BLOW_HEAT = 60;
    /** 吹风加温的上限（自然上限之外能抬起来的部分）——压到 240，全速吹也就 1140℃，不会必裂。 */
    public static final int MAX_BLOW_BOOST = 240;
    /** 每 tick 升温速度：慢火，别一秒从凉到白。 */
    public static final int HEAT_RATE = 2;
    /** 每 tick 降温速度。 */
    public static final int COOL_RATE = 1;

    private boolean crucible;
    /** 坑里那只埚本身（带 NBT）——端出来还是原来那只，不能凭空造一只新的。 */
    private ItemStack crucibleItem = ItemStack.EMPTY;
    /** 埚里带进来的不足一锭的铜水（mB）。 */
    private int moltenRemainder;
    private int oreUnits;
    private int molten;
    private int prills;
    private int fuelTicks;
    private int fuelUnits;
    private boolean lit;
    private int temperature = AMBIENT;
    private int blowBoost;
    private int overheatTicks;
    private int holdTicks;
    private boolean cracked;
    /** 先烧过的料：结算时出渣。 */
    private int workedOre;

    public PitFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PIT_FURNACE_BLOCK_ENTITY.get(), pos, state);
    }

    // ------------------------------------------------------------------ 状态

    public boolean hasCrucible() {
        return crucible;
    }

    public boolean isLit() {
        return lit;
    }

    public boolean isCracked() {
        return cracked;
    }

    public int getOreUnits() {
        return oreUnits;
    }

    public int getMolten() {
        return molten;
    }

    public int getPrills() {
        return prills;
    }

    public int getFuelTicks() {
        return fuelTicks;
    }

    public int getFuelUnits() {
        return fuelUnits;
    }

    public int getTemperature() {
        return temperature;
    }

    public boolean isHot() {
        return temperature > 300;
    }

    /** 0 冷 / 1 暗红 / 2 橙黄 / 3 白。 */
    public int getHeatLevel() {
        if (temperature >= 1100) return 3;
        if (temperature >= 1000) return 2;
        if (temperature >= 900) return 1;
        return 0;
    }

    public void setCrucible(boolean value) {
        crucible = value;
        if (!value) {
            crucibleItem = ItemStack.EMPTY;
            moltenRemainder = 0;
        }
        setChanged();
    }

    /** 把玩家手里那只埚放进坑里：铜水、温度、锡量这些 NBT 都跟着走。 */
    public void setCrucibleItem(ItemStack stack) {
        crucibleItem = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        crucible = !crucibleItem.isEmpty();
        moltenRemainder = 0;
        if (crucible && MoltenMetal.hasMolten(crucibleItem)) {
            net.minecraftforge.fluids.FluidStack fluid = MoltenMetal.getMolten(crucibleItem);
            String metal = MoltenMetal.metalOf(fluid);
            String alloy = MoltenMetal.alloyOf(fluid);
            int mb = fluid.getAmount();
            boolean plainCopper = MoltenMetal.COPPER.equals(metal) && (alloy == null || alloy.isEmpty());
            // 只接「刚好装得进坑里两锭」的纯铜水；超过的整只埚原样留着，不吞
            if (plainCopper && mb <= MAX_MOLTEN * MoltenMetal.INGOT_MB) {
                int carriedTemp = MoltenMetal.getTemp(crucibleItem);
                molten = mb / MoltenMetal.INGOT_MB;
                moltenRemainder = mb % MoltenMetal.INGOT_MB;
                MoltenMetal.drainMolten(crucibleItem, mb);
                temperature = Math.max(temperature, Math.min(MAX_TEMPERATURE, carriedTemp));
            }
        }
        setChanged();
    }

    public void addFuel(int ticks) {
        fuelTicks += ticks;
        fuelUnits = Math.min(MAX_FUEL, fuelUnits + 1);
        setChanged();
    }

    public boolean canAddFuel() {
        return fuelUnits < MAX_FUEL;
    }

    public boolean ignite() {
        if (lit || fuelTicks <= 0 || !crucible) {
            return false;
        }
        lit = true;
        setChanged();
        return true;
    }

    /** 吹一口气：风续上去，火气慢慢顶高（不立刻跳温，靠 tick 里的升温速度更陡）。 */
    public void blow() {
        if (!lit) {
            return;
        }
        blowBoost = Math.min(MAX_BLOW_BOOST, blowBoost + BLOW_HEAT);
        setChanged();
    }

    public boolean addOre(ItemStack stack) {
        if (oreUnits >= MAX_ORE) {
            return false;
        }
        // 自然铜本来就是铜，不用还原，直接化出铜粒
        if (stack.is(ModItems.RAW_NATIVE_COPPER.get())) {
            if (prills >= MAX_PRILL) {
                return false;
            }
            prills++;
            workedOre++;
            setChanged();
            updateBlockState();
            return true;
        }
        oreUnits++;
        workedOre++;
        setChanged();
        updateBlockState();
        return true;
    }

    /** 能不能收这份料（只判断种类，不管满没满）。 */
    public static boolean acceptsOre(ItemStack stack) {
        return stack.is(ModItems.RAW_MALACHITE.get())
                || stack.is(ModItems.MALACHITE_GRAIN.get())
                || stack.is(ModItems.ROASTED_COPPER_CONCENTRATE.get())
                || stack.is(ModItems.RAW_NATIVE_COPPER.get());
    }

    /** 硫化矿：得先去焙烧堆。 */
    public static boolean isSulfide(ItemStack stack) {
        return stack.is(ModItems.RAW_CHALCOPYRITE.get())
                || stack.is(ModItems.CHALCOPYRITE_GRAIN.get())
                || stack.is(ModItems.RAW_CHALCOCITE.get())
                || stack.is(ModItems.CHALCOCITE_GRAIN.get())
                || stack.is(ModItems.RAW_TETRAHEDRITE.get())
                || stack.is(ModItems.TETRAHEDRITE_GRAIN.get());
    }

    /** 柴炭判定：木柴、炭化结块、稻壳炭，还有炭窑烧出来的原版木炭。 */
    public static boolean isFuel(ItemStack stack) {
        return stack.is(ModItems.FIREWOOD.get())
                || stack.is(ModItems.CHARCOAL_CLUMP.get())
                || stack.is(ModItems.RICE_HUSK_CHAR.get())
                || stack.is(Items.CHARCOAL);
    }

    /** 一份燃料能烧多少 tick：与全模组同一本账（FuelTimes）。 */
    public static int fuelTicksOf(ItemStack stack) {
        if (!isFuel(stack)) return 0;
        return FuelTimes.of(stack);
    }

    /** 硅孔雀石：硅太高，地炉烧不动。 */
    public static boolean isSilicaOre(ItemStack stack) {
        return stack.is(ModItems.RAW_CHRYSOCOLLA.get())
                || stack.is(ModItems.CHRYSOCOLLA_GRAIN.get());
    }

    // ------------------------------------------------------------------ tick

    public void tick() {
        if (level == null || level.isClientSide) {
            return;
        }

        boolean dirty = false;
        int beforeTemp = temperature;

        if (lit) {
            if (fuelTicks > 0) {
                fuelTicks--;
                if (fuelTicks == 0) {
                    fuelUnits = 0;
                    // 柴烧尽，火塌下去，按当前温度结算
                    lit = false;
                    settle();
                    playSound(SoundEvents.FIRE_EXTINGUISH, 0.6f, 0.8f);
                    dirty = true;
                }
            }
            // 雨天浇灭（坑炉露天）
            if (lit && level.isRainingAt(worldPosition.above())) {
                lit = false;
                settle();
                playSound(SoundEvents.GENERIC_EXTINGUISH_FIRE, 1.0f, 1.0f);
                dirty = true;
            }
        }

        int target = lit ? Math.min(MAX_TEMPERATURE, NATURAL_TEMPERATURE + blowBoost) : AMBIENT;
        if (temperature < target) {
            // 有风的时候火苗被吹旺，升温也快一档
            int heatRate = lit ? (blowBoost > 0 ? HEAT_RATE + 4 : HEAT_RATE) : HEAT_RATE + 1;
            temperature = Math.min(target, temperature + heatRate);
        } else if (temperature > target) {
            temperature = Math.max(target, temperature - (lit ? COOL_RATE : COOL_RATE + 1));
        }
        if (blowBoost > 0) {
            blowBoost--;
        }

        // 铜水线以上持续保温，料才聚得成铜水
        if (temperature >= HOLD_MIN_COPPER && oreUnits >= 2 && molten < MAX_MOLTEN) {
            holdTicks++;
            if (holdTicks >= HOLD_TICKS) {
                molten++;
                oreUnits -= 2;
                holdTicks = 0;
                dirty = true;
                setChanged();
            }
        } else {
            holdTicks = 0;
        }

        // 超温把埚烧裂
        if (lit && temperature > CRUCIBLE_LIMIT) {
            overheatTicks++;
            if (overheatTicks > OVERHEAT_TICKS) {
                crack();
                dirty = true;
            }
        }

        if (temperature != beforeTemp) {
            dirty = true;
        }
        if (dirty) {
            setChanged();
            updateBlockState();
        }

        // 埚在坑里就报炉温（凉着也要看得见），玩家不用反复右键查
        if ((lit || hasCrucible()) && level.getGameTime() % 20 == 0) {
            broadcastStatus();
        }
    }

    /** 一句话的炉温 + 下一步提示。 */
    public Component statusLine() {
        return Component.translatable("message.forgeborneodyssey.pit_furnace.temp_line",
                temperature, Component.translatable(hintKey()));
    }

    /** 下一步该干什么。 */
    public String hintKey() {
        if (!hasCrucible()) {
            return "message.forgeborneodyssey.pit_furnace.hint_place_crucible";
        }
        if (!lit) {
            if (fuelTicks <= 0) {
                return "message.forgeborneodyssey.pit_furnace.hint_add_fuel";
            }
            return oreUnits >= 2
                    ? "message.forgeborneodyssey.pit_furnace.hint_ignite"
                    : "message.forgeborneodyssey.pit_furnace.hint_add_ore";
        }
        if (molten >= MAX_MOLTEN) {
            return "message.forgeborneodyssey.pit_furnace.hint_take";
        }
        if (temperature > CRUCIBLE_LIMIT - 30) {
            return "message.forgeborneodyssey.pit_furnace.hint_risky";
        }
        if (temperature < HOLD_MIN_COPPER) {
            return "message.forgeborneodyssey.pit_furnace.hint_blow";
        }
        if (oreUnits < 2) {
            return "message.forgeborneodyssey.pit_furnace.hint_add_ore";
        }
        return "message.forgeborneodyssey.pit_furnace.hint_wait";
    }

    private void broadcastStatus() {
        if (level == null) {
            return;
        }
        Component line = statusLine();
        for (Player player : level.players()) {
            if (player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0D) {
                ActionBarGate.notify(player, line);
            }
        }
    }

    /** 熄火时结算：1080℃ 以上照常出铜水，900℃ 以上出铜粒，再低全成渣。 */
    private void settle() {
        if (temperature >= HOLD_MIN_COPPER) {
            while (oreUnits >= 2 && molten < MAX_MOLTEN) {
                oreUnits -= 2;
                molten++;
            }
        }
        if (temperature >= NATURAL_TEMPERATURE) {
            prills = Math.min(MAX_PRILL, prills + oreUnits);
        }
        oreUnits = 0;
        holdTicks = 0;
        setChanged();
        updateBlockState();
    }

    /** 埚裂：铜泼在炭灰里，只剩渣和一点铜粒，埚也废了。 */
    private void crack() {
        cracked = true;
        lit = false;
        molten = 0;
        prills = Math.min(MAX_PRILL, prills + 1);
        oreUnits = 0;
        holdTicks = 0;
        overheatTicks = 0;
        temperature = Math.max(AMBIENT, temperature - 200);
        playSound(SoundEvents.GLASS_BREAK, 1.0f, 0.6f);
        setChanged();
        updateBlockState();
    }

    private void playSound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        if (level != null && !level.isClientSide) {
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
        }
    }

    /** 同步 blockstate 的 lit / heat，贴图与光照跟着走。 */
    public void updateBlockState() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (!state.hasProperty(PitFurnaceBlock.LIT)) {
            return;
        }
        BlockState next = state
                .setValue(PitFurnaceBlock.LIT, lit)
                .setValue(PitFurnaceBlock.CRUCIBLE, crucible)
                .setValue(PitFurnaceBlock.HEAT, getHeatLevel())
                .setValue(PitFurnaceBlock.ORE, oreUnits <= 0 ? 0 : (oreUnits <= 2 ? 1 : 2))
                .setValue(PitFurnaceBlock.MOLTEN, Math.min(2, Math.max(0, molten)));
        if (next != state) {
            level.setBlock(worldPosition, next, 3);
            level.sendBlockUpdated(worldPosition, state, next, 3);
        }
    }

    // ------------------------------------------------------------------ 取埚

    /** 端出来的埚：本来是哪只就还哪只，里头还热着的那锅铜水一起带走，不直接变成锭。 */
    public ItemStack takeCrucible() {
        ItemStack stack = crucibleItem.isEmpty()
                ? new ItemStack(ModItems.GRAY_CRUCIBLE.get())
                : crucibleItem.copyWithCount(1);
        crucibleItem = ItemStack.EMPTY;
        if (molten > 0 && !MoltenMetal.hasMolten(stack)) {
            int amount = molten * MoltenMetal.INGOT_MB + moltenRemainder;
            MoltenMetal.setMolten(stack, MoltenMetal.molten(MoltenMetal.COPPER, "", amount));
            MoltenMetal.setTemp(stack, Math.max(1200, temperature));
            // 坑炼只出铜，成分就整锅算铜：坩埚悬停得报得出来
            MoltenMetal.setComposition(stack, amount, 0, 0, 0);
        }
        moltenRemainder = 0;
        return stack;
    }

    /** 把埚从坑里端出来：返回这一炉的产物，埚本身由调用方决定放哪。 */
    public List<ItemStack> harvest() {
        List<ItemStack> drops = new ArrayList<>();
        int slag = 0;

        if (cracked) {
            drops.add(new ItemStack(ModItems.COPPER_SLAG.get(), 3));
            drops.add(new ItemStack(ModItems.COPPER_PRILL.get(), 1));
            drops.add(new ItemStack(ModItems.FURNACE_MASS.get(), 1));
        } else {
            if (molten > 0) {
                slag++;
            }
            if (prills > 0) {
                drops.add(new ItemStack(ModItems.COPPER_PRILL.get(), prills));
                slag++;
            }
            if (workedOre > 0) {
                slag = Math.max(1, slag);
            }
            if (slag > 0) {
                drops.add(new ItemStack(ModItems.COPPER_SLAG.get(), 1));
            }
            // 正常开炉也有四分之一的埚会裂——埚是耗材
            if (workedOre > 0 && level != null && level.random.nextFloat() < 0.25f) {
                drops.add(new ItemStack(ModItems.FURNACE_MASS.get(), 1));
            }
        }

        // 端出来就等于收工，坑里剩的东西不带走
        if (oreUnits > 0) {
            drops.add(new ItemStack(ModItems.COPPER_SLAG.get(), 1));
        }

        crucible = false;
        crucibleItem = ItemStack.EMPTY;
        moltenRemainder = 0;
        cracked = false;
        oreUnits = 0;
        molten = 0;
        prills = 0;
        holdTicks = 0;
        overheatTicks = 0;
        workedOre = 0;
        // 埚端走了，坑里那点火也该灭了
        lit = false;
        fuelTicks = 0;
        fuelUnits = 0;
        setChanged();
        updateBlockState();
        return drops;
    }

    /** 炉子被破坏时，坑里的东西全吐出来。 */
    public List<ItemStack> dumpContents() {
        List<ItemStack> drops = new ArrayList<>();
        if (crucible) {
            drops.add(takeCrucible());
            if (prills > 0) {
                drops.add(new ItemStack(ModItems.COPPER_PRILL.get(), prills));
            }
            if (workedOre > 0) {
                drops.add(new ItemStack(ModItems.COPPER_SLAG.get(), 1));
            }
            if (cracked) {
                drops.add(new ItemStack(ModItems.FURNACE_MASS.get(), 1));
            }
        }
        return drops;
    }

    // ------------------------------------------------------------------ 音画

    /** 客户端火焰/烟粒子。 */
    public void spawnParticles() {
        if (level == null || !lit) {
            return;
        }
        var random = level.random;
        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 0.25;
        double z = worldPosition.getZ() + 0.5;
        int count = temperature >= HOLD_MIN_COPPER ? 3 : 2;
        for (int i = 0; i < count; i++) {
            double dx = x + (random.nextDouble() - 0.5) * 0.5;
            double dz = z + (random.nextDouble() - 0.5) * 0.5;
            level.addParticle(ParticleTypes.SMALL_FLAME, dx, y + 0.35, dz, 0.0, 0.01, 0.0);
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.SMOKE, dx, y + 0.6, dz, 0.0, 0.03, 0.0);
            }
        }
        if (temperature >= HOLD_MIN_COPPER && random.nextInt(12) == 0) {
            level.addParticle(ParticleTypes.LAVA, x, y + 0.4, z, 0.0, 0.05, 0.0);
        }
    }

    // ------------------------------------------------------------------ NBT

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Crucible", crucible);
        if (!crucibleItem.isEmpty()) {
            tag.put("CrucibleItem", crucibleItem.save(new CompoundTag()));
        }
        tag.putInt("MoltenRemainder", moltenRemainder);
        tag.putInt("OreUnits", oreUnits);
        tag.putInt("Molten", molten);
        tag.putInt("Prills", prills);
        tag.putInt("FuelTicks", fuelTicks);
        tag.putInt("FuelUnits", fuelUnits);
        tag.putBoolean("Lit", lit);
        tag.putInt("Temperature", temperature);
        tag.putInt("BlowBoost", blowBoost);
        tag.putInt("OverheatTicks", overheatTicks);
        tag.putInt("HoldTicks", holdTicks);
        tag.putBoolean("Cracked", cracked);
        tag.putInt("WorkedOre", workedOre);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        crucible = tag.getBoolean("Crucible");
        crucibleItem = tag.contains("CrucibleItem")
                ? ItemStack.of(tag.getCompound("CrucibleItem"))
                : ItemStack.EMPTY;
        if (!crucibleItem.isEmpty()) {
            crucible = true;
        }
        moltenRemainder = tag.getInt("MoltenRemainder");
        oreUnits = tag.getInt("OreUnits");
        molten = tag.getInt("Molten");
        prills = tag.getInt("Prills");
        fuelTicks = tag.getInt("FuelTicks");
        fuelUnits = tag.getInt("FuelUnits");
        lit = tag.getBoolean("Lit");
        temperature = tag.contains("Temperature") ? tag.getInt("Temperature") : AMBIENT;
        blowBoost = tag.getInt("BlowBoost");
        overheatTicks = tag.getInt("OverheatTicks");
        holdTicks = tag.getInt("HoldTicks");
        cracked = tag.getBoolean("Cracked");
        workedOre = tag.getInt("WorkedOre");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** 破坏时吐出坑里的东西。 */
    public void dropAll() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (ItemStack stack : dumpContents()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                    worldPosition.getZ() + 0.5, stack);
        }
    }
}
