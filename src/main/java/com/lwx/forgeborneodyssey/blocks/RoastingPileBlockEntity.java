package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.FuelTimes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * 焙烧堆实体：把硫化物矿在通气条件下焖烧成氧化物焙砂。
 * 状态只靠 burnTicks / turns / reducing 三个数活着，不显示任何数值给玩家。
 */
public class RoastingPileBlockEntity extends BlockEntity {

    public static final int MAX_SLOTS = 8;
    public static final int BURN_TICKS = 6000;
    public static final int TURN_INTERVAL = 1500;
    public static final int MAX_TURNS = 3;
    private static final int MIN_TICKS_BETWEEN_TURNS = 300;

    private final List<ItemStack> ores = new ArrayList<>();
    private final List<ItemStack> outputs = new ArrayList<>();
    private int burnTicks;
    private int lastTurnBurnTicks;
    private int turns;
    private boolean reducing;
    private int firewood;
    /** 添的柴还能烧多久：一捆木柴 = FuelTimes.FIREWOOD 刻，烧完了火就闷下去。 */
    private int fuelTicks;

    public RoastingPileBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ROASTING_PILE_BLOCK_ENTITY.get(), pos, state);
    }

    // ---------------------------------------------------------------- 物料判定

    /** 硫化物：必须焙烧的铜矿。 */
    public static boolean isRoastableCopper(Item item) {
        return item == ModItems.RAW_CHALCOPYRITE.get()
                || item == ModItems.CHALCOPYRITE_GRAIN.get()
                || item == ModItems.RAW_BORNITE.get()
                || item == ModItems.BORNITE_GRAIN.get()
                || item == ModItems.RAW_CHALCOCITE.get()
                || item == ModItems.CHALCOCITE_GRAIN.get()
                || item == ModItems.RAW_COVELLITE.get()
                || item == ModItems.COVELLITE_GRAIN.get()
                || item == ModItems.RAW_CUBANITE.get()
                || item == ModItems.CUBANITE_GRAIN.get()
                || item == ModItems.RAW_TETRAHEDRITE.get()
                || item == ModItems.TETRAHEDRITE_GRAIN.get()
                || item == ModItems.RAW_TENNANTITE.get()
                || item == ModItems.TENNANTITE_GRAIN.get();
    }

    /** 硫化物：必须焙烧的铅矿。 */
    public static boolean isRoastableLead(Item item) {
        return item == ModItems.RAW_GALENA.get() || item == ModItems.GALENA_GRAIN.get();
    }

    public static boolean isRoastable(Item item) {
        return isRoastableCopper(item) || isRoastableLead(item);
    }

    /** 已经是氧化物、不需要焙烧的铜矿。 */
    public static boolean isAlreadyOxide(Item item) {
        return item == ModItems.RAW_MALACHITE.get()
                || item == ModItems.MALACHITE_GRAIN.get()
                || item == ModItems.RAW_AZURITE.get()
                || item == ModItems.AZURITE_GRAIN.get()
                || item == ModItems.RAW_CUPRITE.get()
                || item == ModItems.CUPRITE_GRAIN.get()
                || item == ModItems.RAW_TENORITE.get()
                || item == ModItems.TENORITE_GRAIN.get()
                || item == ModItems.RAW_CHRYSOCOLLA.get()
                || item == ModItems.CHRYSOCOLLA_GRAIN.get()
                || item == ModItems.RAW_BROCHANTITE.get()
                || item == ModItems.BROCHANTITE_GRAIN.get()
                || item == ModItems.RAW_CHALCANTHITE.get()
                || item == ModItems.CHALCANTHITE_GRAIN.get()
                || item == ModItems.RAW_MIXED_COPPER.get()
                || item == ModItems.MIXED_COPPER_GRAIN.get()
                || item == ModItems.RAW_NATIVE_COPPER.get()
                || item == ModItems.NATIVE_COPPER_GRAIN.get();
    }

    /** 别的矿：不属于这套工艺。 */
    public static boolean isForeignOre(Item item) {
        return item == ModItems.RAW_CASSITERITE.get()
                || item == ModItems.RAW_CASSITERITE_SAND.get()
                || item == ModItems.CASSITERITE_CONCENTRATE.get()
                || item == ModItems.RAW_MAGNETITE.get()
                || item == ModItems.MAGNETITE_GRAIN.get()
                || item == ModItems.RAW_SCHEELITE.get()
                || item == ModItems.SCHEELITE_GRAIN.get()
                || item == ModItems.RAW_MOLYBDENITE.get()
                || item == ModItems.MOLYBDENITE_GRAIN.get()
                || item == ModItems.RAW_SPHALERITE.get()
                || item == ModItems.SPHALERITE_GRAIN.get();
    }

    // ---------------------------------------------------------------- 状态

    public boolean isLit() {
        BlockState state = getBlockState();
        return state.hasProperty(RoastingPileBlock.LIT) && state.getValue(RoastingPileBlock.LIT);
    }

    public boolean isDone() {
        BlockState state = getBlockState();
        return state.hasProperty(RoastingPileBlock.DONE) && state.getValue(RoastingPileBlock.DONE);
    }

    public boolean canAcceptOre() {
        return !isLit() && !isDone() && ores.size() < MAX_SLOTS;
    }

    public boolean addOre(ItemStack stack) {
        if (!canAcceptOre() || !isRoastable(stack.getItem())) return false;
        ItemStack copy = stack.copy();
        copy.setCount(1);
        ores.add(copy);
        setChanged();
        sync();
        syncVisual();
        return true;
    }

    public boolean addFirewood() {
        // 烧透一炉要 6000 刻，一捆柴 1600：四个捆子才够一炉。
        if (isLit() || isDone() || ores.isEmpty() || firewood >= FuelTimes.ROAST_PILE_FIREWOOD) return false;
        firewood++;
        setChanged();
        sync();
        return true;
    }

    public boolean canLight() {
        return !isLit() && !isDone() && !ores.isEmpty() && firewood > 0;
    }

    public void light() {
        if (!canLight()) return;
        fuelTicks = firewood * FuelTimes.FIREWOOD;
        BlockState state = getBlockState()
                .setValue(RoastingPileBlock.LIT, true)
                .setValue(RoastingPileBlock.HEAT, 1);
        level.setBlock(worldPosition, state, 3);
        sync();
    }

    public boolean canTurn() {
        return isLit() && turns < MAX_TURNS && burnTicks - lastTurnBurnTicks >= MIN_TICKS_BETWEEN_TURNS;
    }

    public void turn() {
        if (!canTurn()) return;
        turns++;
        lastTurnBurnTicks = burnTicks;
        setChanged();
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.GRAVEL_BREAK,
                    SoundSource.BLOCKS, 0.7F, 0.8F + level.random.nextFloat() * 0.2F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.LAVA,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 0.35, worldPosition.getZ() + 0.5,
                        6, 0.3, 0.1, 0.3, 0.01);
                serverLevel.sendParticles(ParticleTypes.ASH,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 0.4, worldPosition.getZ() + 0.5,
                        12, 0.35, 0.15, 0.35, 0.02);
            }
        }
    }

    // ---------------------------------------------------------------- tick

    public static void tick(Level level, BlockPos pos, BlockState state, RoastingPileBlockEntity entity) {
        if (level.isClientSide) return;
        if (!state.getValue(RoastingPileBlock.LIT)) return;

        // 柴烧完了火就闷下去：矿只烧到这儿，烧到哪儿算哪儿
        if (entity.fuelTicks <= 0) {
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 1.0F);
            entity.extinguish();
            return;
        }
        entity.fuelTicks--;

        BlockPos above = pos.above();
        if (level.getBlockState(above).isSolidRender(level, above)) {
            entity.reducing = true;
        }

        // 下雨浇灭：铁律——露天烧矿得搭个棚
        if (level.isRainingAt(above)) {
            entity.extinguish();
            return;
        }

        entity.burnTicks++;

        int intervalIndex = entity.burnTicks / TURN_INTERVAL;
        int previousIndex = (entity.burnTicks - 1) / TURN_INTERVAL;
        if (intervalIndex > previousIndex && entity.burnTicks < BURN_TICKS) {
            level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE,
                    SoundSource.BLOCKS, 0.5F, 0.9F + level.random.nextFloat() * 0.2F);
        }

        BlockState updated = state;
        int heat = Math.min(3, 1 + entity.burnTicks / (BURN_TICKS / 3));
        if (heat != state.getValue(RoastingPileBlock.HEAT)) {
            updated = updated.setValue(RoastingPileBlock.HEAT, heat);
        }
        if (entity.reducing && heat < 3) {
            // 封顶后火闷在里面，烧不足
            entity.burnTicks = Math.min(entity.burnTicks, BURN_TICKS - 1);
        }
        if (updated != state) {
            level.setBlock(pos, updated, 3);
        }

        entity.hurtNearbyPlayers(level, pos);

        if (entity.burnTicks >= BURN_TICKS) {
            entity.settle(level, pos);
            return;
        }
        entity.setChanged();
    }

    private void extinguish() {
        if (level == null) return;
        burnTicks = Math.max(0, burnTicks - BURN_TICKS / 5);
        reducing = true;
        BlockState state = getBlockState()
                .setValue(RoastingPileBlock.LIT, false)
                .setValue(RoastingPileBlock.HEAT, 0);
        level.setBlock(worldPosition, state, 3);
        level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH,
                SoundSource.BLOCKS, 1.0F, 1.0F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.4, worldPosition.getZ() + 0.5,
                    20, 0.4, 0.2, 0.4, 0.03);
        }
        setChanged();
        sync();
    }

    private void hurtNearbyPlayers(Level level, BlockPos pos) {
        if (level.getGameTime() % 50 != 0) return;

        // 烟柱在堆正上方最浓，地面四周 3 格是热浪区
        AABB area = new AABB(pos).inflate(3.0, 2.5, 3.0);
        boolean arsenic = containsArsenicOre();
        for (Player player : level.getEntitiesOfClass(Player.class, area)) {
            int severity = smokeSeverity(pos, player);
            if (severity <= 0) continue;

            int duration = severity >= 2 ? 160 : 80;
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, duration, 0, false, true, true));
            if (severity >= 2) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, false, false, false));
            }
            if (arsenic && level.random.nextFloat() < 0.5F) {
                // 砷铜矿的烟不只是呛，还会让人发虚
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0, false, false, false));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT,
                    SoundSource.PLAYERS, 0.3F, 0.6F);
        }
    }

    /** 1 = 热浪边缘，2 = 烟柱或贴着火堆，0 = 不受影响。 */
    private int smokeSeverity(BlockPos pos, Player player) {
        BlockPos p = player.blockPosition();
        int dx = Math.abs(p.getX() - pos.getX());
        int dz = Math.abs(p.getZ() - pos.getZ());
        int dy = p.getY() - pos.getY();

        if (dx <= 1 && dz <= 1 && dy >= 1 && dy <= 3) {
            return 2;
        }
        if (dx <= 1 && dz <= 1 && dy >= -1 && dy <= 1) {
            if (getBlockState().getValue(RoastingPileBlock.HEAT) >= 2) {
                player.hurt(level.damageSources().inFire(), 1.0F);
                player.setSecondsOnFire(2);
                return 2;
            }
            return 1;
        }
        if (dx <= 3 && dz <= 3 && dy >= 0 && dy <= 2) {
            return 1;
        }
        return 0;
    }

    private boolean containsArsenicOre() {
        for (ItemStack ore : ores) {
            Item item = ore.getItem();
            if (item == ModItems.RAW_TENNANTITE.get() || item == ModItems.TENNANTITE_GRAIN.get()
                    || item == ModItems.RAW_TETRAHEDRITE.get() || item == ModItems.TETRAHEDRITE_GRAIN.get()) {
                return true;
            }
        }
        return false;
    }

    private void settle(Level level, BlockPos pos) {
        outputs.clear();
        for (ItemStack ore : ores) {
            ItemStack result = resolveRoasted(ore.getItem(), level.random::nextFloat);
            if (!result.isEmpty()) {
                mergeInto(outputs, result);
            }
        }
        ores.clear();
        firewood = 0;
        burnTicks = BURN_TICKS;
        BlockState state = getBlockState()
                .setValue(RoastingPileBlock.LIT, false)
                .setValue(RoastingPileBlock.HEAT, 0)
                .setValue(RoastingPileBlock.DONE, true);
        level.setBlock(pos, state, 3);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.7F);
        setChanged();
        sync();
        syncVisual();
    }

    private ItemStack resolveRoasted(Item ore, java.util.function.Supplier<Float> rng) {
        if (reducing) {
            return new ItemStack(ModItems.SINTERED_ORE_CLUMP.get());
        }
        Item roasted = isRoastableLead(ore) ? ModItems.ROASTED_LEAD_CONCENTRATE.get()
                : ModItems.ROASTED_COPPER_CONCENTRATE.get();
        boolean full = turns >= 2;
        if (full || rng.get() < 0.7F) {
            return new ItemStack(roasted);
        }
        return new ItemStack(ModItems.SINTERED_ORE_CLUMP.get());
    }

    private static void mergeInto(List<ItemStack> list, ItemStack stack) {
        for (ItemStack existing : list) {
            if (ItemStack.isSameItemSameTags(existing, stack) && existing.getCount() < 64) {
                existing.grow(1);
                return;
            }
        }
        ItemStack copy = stack.copy();
        copy.setCount(1);
        list.add(copy);
    }

    // ---------------------------------------------------------------- 取货/破坏

    public List<ItemStack> takeOutputs() {
        List<ItemStack> result = new ArrayList<>(outputs);
        outputs.clear();
        setChanged();
        return result;
    }

    public boolean hasOutputs() {
        return !outputs.isEmpty();
    }

    /** 方块被破坏（未取出）时掉落：原矿 + 半烧的柴。 */
    public void dropContents() {
        if (level == null || level.isClientSide) return;
        if (!outputs.isEmpty()) {
            for (ItemStack stack : outputs) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                        worldPosition.getY() + 0.2, worldPosition.getZ() + 0.5, stack);
            }
            outputs.clear();
        }
        for (ItemStack stack : ores) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.2, worldPosition.getZ() + 0.5, stack);
        }
        ores.clear();
        if (firewood > 0) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.2, worldPosition.getZ() + 0.5,
                    new ItemStack(ModItems.CHARCOAL_CLUMP.get(), Math.min(firewood, 2)));
            firewood = 0;
        }
    }

    // ---------------------------------------------------------------- 同步/NBT

    /** 把堆里的料量写成方块状态，客户端据此叠出可见的矿堆/焙砂堆。 */
    public void syncVisual() {
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        if (!state.hasProperty(RoastingPileBlock.ORE)) return;
        int count = 0;
        if (state.getValue(RoastingPileBlock.DONE)) {
            for (ItemStack stack : outputs) {
                count += stack.getCount();
            }
        } else {
            count = ores.size();
        }
        int oreLevel = count <= 0 ? 0 : count <= 2 ? 1 : count <= 4 ? 2 : count <= 6 ? 3 : 4;
        if (state.getValue(RoastingPileBlock.ORE) != oreLevel) {
            level.setBlock(worldPosition, state.setValue(RoastingPileBlock.ORE, oreLevel), 3);
        }
    }

    private void sync() {
        if (level == null) return;
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, 3);
        setChanged();
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag oreList = new ListTag();
        for (ItemStack ore : ores) {
            oreList.add(ore.save(new CompoundTag()));
        }
        tag.put("Ores", oreList);
        ListTag outList = new ListTag();
        for (ItemStack out : outputs) {
            outList.add(out.save(new CompoundTag()));
        }
        tag.put("Outputs", outList);
        tag.putInt("BurnTicks", burnTicks);
        tag.putInt("LastTurnBurnTicks", lastTurnBurnTicks);
        tag.putInt("Turns", turns);
        tag.putBoolean("Reducing", reducing);
        tag.putInt("Firewood", firewood);
        tag.putInt("FuelTicks", fuelTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        ores.clear();
        outputs.clear();
        ListTag oreList = tag.getList("Ores", Tag.TAG_COMPOUND);
        for (int i = 0; i < oreList.size(); i++) {
            ores.add(ItemStack.of(oreList.getCompound(i)));
        }
        ListTag outList = tag.getList("Outputs", Tag.TAG_COMPOUND);
        for (int i = 0; i < outList.size(); i++) {
            outputs.add(ItemStack.of(outList.getCompound(i)));
        }
        burnTicks = tag.getInt("BurnTicks");
        lastTurnBurnTicks = tag.getInt("LastTurnBurnTicks");
        turns = tag.getInt("Turns");
        reducing = tag.getBoolean("Reducing");
        firewood = tag.getInt("Firewood");
        fuelTicks = tag.getInt("FuelTicks");
    }
}
