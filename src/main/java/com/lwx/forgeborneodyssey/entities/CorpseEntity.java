package com.lwx.forgeborneodyssey.entities;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.registries.ForgeRegistries;

public class CorpseEntity extends Entity {

    private static final EntityDataAccessor<String> DATA_ENTITY_TYPE_ID =
            SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_ENTITY_NBT =
            SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_SPAWN_DEATH_YROT =
            SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> DATA_SPAWN_TICK =
            SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> DATA_SPAWN_Y =
            SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_GROUND_Y =
            SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.FLOAT);

    private static final int MAX_AGE = 6000;
    /** 空手撕尸要撕三次：第一下拿到肉与随身物品，第二下骨头，第三下脂。皮永远撕不下来。 */
    private static final int TEAR_STAGES = 3;
    public static final int FALL_TICKS_PER_BLOCK = 2;
    private static final TagKey<Item> KNIFE_TAG = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/knives"));
    public static final int FALL_DURATION_TICKS = 20;

    private CompoundTag cachedNbt = null;
    private int age = 0;
    /** 已被徒手撕开几道（0=完整，3=掏空）。带在身上存档，读档后不会白送一次整皮。 */
    private int tearStage = 0;

    public CorpseEntity(EntityType<? extends CorpseEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    public void setSpawnY(float y) {
        this.entityData.set(DATA_SPAWN_Y, y);
    }

    public float getSpawnY() {
        return this.entityData.get(DATA_SPAWN_Y);
    }

    public void setTargetGroundY(float y) {
        this.entityData.set(DATA_TARGET_GROUND_Y, y);
    }

    public float getTargetGroundY() {
        return this.entityData.get(DATA_TARGET_GROUND_Y);
    }

    public void setDeadEntityData(EntityType<?> type, CompoundTag nbt) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (key != null) {
            this.entityData.set(DATA_ENTITY_TYPE_ID, key.toString());
        }
        this.entityData.set(DATA_ENTITY_NBT, nbt.toString());
        this.cachedNbt = nbt.copy();
    }

    public void setSpawnDeathYRot(float yRot) {
        this.entityData.set(DATA_SPAWN_DEATH_YROT, yRot);
    }

    public float getSpawnDeathYRot() {
        return this.entityData.get(DATA_SPAWN_DEATH_YROT);
    }

    public void setSpawnTick(long tick) {
        this.entityData.set(DATA_SPAWN_TICK, tick);
    }

    public long getSpawnTick() {
        return this.entityData.get(DATA_SPAWN_TICK);
    }

    public String getDeadEntityTypeId() {
        return this.entityData.get(DATA_ENTITY_TYPE_ID);
    }

    public CompoundTag getEntityNbt() {
        if (cachedNbt != null) {
            return cachedNbt;
        }
        String nbtStr = this.entityData.get(DATA_ENTITY_NBT);
        if (nbtStr != null && !nbtStr.isEmpty()) {
            try {
                cachedNbt = TagParser.parseTag(nbtStr);
            } catch (Exception e) {
                cachedNbt = new CompoundTag();
            }
        } else {
            cachedNbt = new CompoundTag();
        }
        return cachedNbt;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            age++;
            if (age >= MAX_AGE) {
                this.discard();
            }
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ENTITY_TYPE_ID, "");
        this.entityData.define(DATA_ENTITY_NBT, "");
        this.entityData.define(DATA_SPAWN_DEATH_YROT, 0.0F);
        this.entityData.define(DATA_SPAWN_TICK, 0L);
        this.entityData.define(DATA_SPAWN_Y, 0.0F);
        this.entityData.define(DATA_TARGET_GROUND_Y, 0.0F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (DATA_ENTITY_NBT.equals(key) || DATA_ENTITY_TYPE_ID.equals(key)) {
            this.cachedNbt = null;
        }
        super.onSyncedDataUpdated(key);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.age = tag.getInt("Age");
        this.tearStage = tag.getInt("TearStage");
        if (tag.contains("EntityTypeId")) {
            this.entityData.set(DATA_ENTITY_TYPE_ID, tag.getString("EntityTypeId"));
        }
        if (tag.contains("EntityNbt")) {
            this.entityData.set(DATA_ENTITY_NBT, tag.getString("EntityNbt"));
            this.cachedNbt = null;
        }
        if (tag.contains("SpawnDeathYRot")) {
            this.entityData.set(DATA_SPAWN_DEATH_YROT, tag.getFloat("SpawnDeathYRot"));
        }
        if (tag.contains("SpawnTick")) {
            this.entityData.set(DATA_SPAWN_TICK, tag.getLong("SpawnTick"));
        }
        if (tag.contains("SpawnY")) {
            this.entityData.set(DATA_SPAWN_Y, tag.getFloat("SpawnY"));
        }
        if (tag.contains("TargetGroundY")) {
            this.entityData.set(DATA_TARGET_GROUND_Y, tag.getFloat("TargetGroundY"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", age);
        tag.putInt("TearStage", tearStage);
        tag.putString("EntityTypeId", this.entityData.get(DATA_ENTITY_TYPE_ID));
        tag.putString("EntityNbt", this.entityData.get(DATA_ENTITY_NBT));
        tag.putFloat("SpawnDeathYRot", this.entityData.get(DATA_SPAWN_DEATH_YROT));
        tag.putLong("SpawnTick", this.entityData.get(DATA_SPAWN_TICK));
        tag.putFloat("SpawnY", this.entityData.get(DATA_SPAWN_Y));
        tag.putFloat("TargetGroundY", this.entityData.get(DATA_TARGET_GROUND_Y));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean canRide(Entity entity) {
        return false;
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pPose) {
        CompoundTag nbt = getEntityNbt();
        float origW = 1.0f;
        float origH = 1.0f;
        if (nbt.contains("CorpseOrigWidth", 5) && nbt.contains("CorpseOrigHeight", 5)) {
            origW = nbt.getFloat("CorpseOrigWidth");
            origH = nbt.getFloat("CorpseOrigHeight");
        }

        float progress = Math.min(1.0F, (float) this.tickCount / (float) FALL_DURATION_TICKS);
        float t = easeOutCubic(progress);

        float w = origW + (origH - origW) * t;
        float h = origH + (origW - origH) * t;

        return net.minecraft.world.entity.EntityDimensions.fixed(w, h);
    }

    private static float easeOutCubic(float t) {
        float m = t - 1.0F;
        return m * m * m + 1.0F;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack heldItem = player.getItemInHand(hand);

        if (heldItem.is(KNIFE_TAG)) {
            if (!this.level().isClientSide) {
                harvestWithKnife(player, heldItem, hand);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (heldItem.isEmpty()) {
            if (!this.level().isClientSide) {
                tearWithBareHands(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return InteractionResult.PASS;
    }

    /**
     * 只 roll 原版战利品表（肉、羽毛……），并且用 Raw 版本绕开 Forge 全局战利品修改器：
     * 生皮与脂由本类按部位单独给，否则修改器与本类各发一份，同一具尸体收两遍。
     * 皮革（minecraft:leather）始终不给——模组的皮革链路是 生皮→刮皮→浸灰→鞣制。
     *
     * @return 掉出的物品堆数
     */
    @SuppressWarnings("deprecation")
    private int dropLootTableItems(Player player, boolean reduceDrops) {
        EntityType<?> entityType = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(getDeadEntityTypeId()));
        if (entityType == null) {
            return 0;
        }

        CompoundTag nbt = getEntityNbt();
        ResourceLocation lootTableId = null;
        if (nbt.contains("DeathLootTable", 8)) {
            lootTableId = new ResourceLocation(nbt.getString("DeathLootTable"));
        }
        if (lootTableId == null) {
            lootTableId = entityType.getDefaultLootTable();
        }
        if (lootTableId == null) {
            return 0;
        }

        LootTable lootTable = this.level().getServer().getLootData().getLootTable(lootTableId);

        Entity dummy = entityType.create(this.level());
        if (dummy == null) {
            return 0;
        }

        CompoundTag cleanedNbt = nbt.copy();
        String[] keysToRemove = {"Pos", "Motion", "Rotation", "FallDistance", "Fire",
            "OnGround", "UUID", "Air", "Passengers", "Leash",
            "HurtTime", "HurtByTimestamp", "DeathTime", "Health",
            "DeathLootTable", "DeathLootTableSeed"};
        for (String key : keysToRemove) {
            cleanedNbt.remove(key);
        }
        try {
            dummy.load(cleanedNbt);
        } catch (Exception e) {
            ForgeborneOdyssey.LOGGER.warn("Failed to load NBT into corpse dummy entity", e);
        }

        dummy.setPos(this.getX(), this.getY(), this.getZ());
        LootParams params = new LootParams.Builder((ServerLevel) this.level())
                .withParameter(LootContextParams.THIS_ENTITY, dummy)
                .withParameter(LootContextParams.ORIGIN, this.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, this.damageSources().playerAttack(player))
                .withOptionalParameter(LootContextParams.KILLER_ENTITY, player)
                .withOptionalParameter(LootContextParams.DIRECT_KILLER_ENTITY, player)
                .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                .withLuck(player.getLuck())
                .create(LootContextParamSets.ENTITY);

        int[] dropped = {0};
        lootTable.getRandomItemsRaw(params, drop -> {
            if (drop.is(Items.LEATHER)) {
                return;
            }
            if (reduceDrops) {
                // 空手撕：约一半的东西拽不下来，整堆的再减半
                if (this.random.nextInt(2) == 0) {
                    return;
                }
                if (drop.getCount() > 1) {
                    drop.setCount(Math.max(1, drop.getCount() / 2));
                }
            }
            this.spawnAtLocation(drop);
            dropped[0]++;
        });
        dummy.discard();
        return dropped[0];
    }

    private int dropEquipment(boolean reduceDrops) {
        CompoundTag nbt = getEntityNbt();

        return dropInventoryList(nbt, "HandItems", reduceDrops)
                + dropInventoryList(nbt, "ArmorItems", reduceDrops);
    }

    private int dropInventoryList(CompoundTag nbt, String key, boolean reduceDrops) {
        if (!nbt.contains(key, 9)) return 0;
        ListTag list = nbt.getList(key, 10);
        int dropped = 0;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag itemTag = list.getCompound(i);
            ItemStack stack = ItemStack.of(itemTag);
            if (stack.isEmpty()) {
                continue;
            }
            if (reduceDrops) {
                // 空手搜身：装备约一半的概率不会掉落
                if (this.random.nextInt(2) == 0) {
                    continue;
                }
            }
            if (stack.isDamageableItem() && stack.getDamageValue() == 0) {
                int maxDamage = stack.getMaxDamage();
                int minDamage = (int)(maxDamage * 0.15);
                int maxRandomDamage = (int)(maxDamage * 0.75);
                int randomDamage = this.random.nextIntBetweenInclusive(minDamage, maxRandomDamage);
                stack.setDamageValue(randomDamage);
            }
            this.spawnAtLocation(stack);
            dropped++;
        }
        return dropped;
    }

    private void playHarvestSound() {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.PUMPKIN_CARVE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /**
     * 持刀：完整一次取净。尸体要是已经被徒手撕过，生皮就取不下来了——那层皮早就烂在肉里。
     */
    private void harvestWithKnife(Player player, ItemStack knife, InteractionHand hand) {
        playHarvestSound();

        if (this.tearStage <= 0) {
            dropLootTableItems(player, false);
            dropEquipment(false);
            dropHide();
        } else {
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.corpse.torn_hide"));
        }

        if (this.tearStage < 2) {
            dropBones(false);
        }
        if (this.tearStage < TEAR_STAGES) {
            dropFat(false);
        }
        dropExperience();

        knife.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        this.discard();
    }

    /**
     * 徒手：得撕三次，一次只拆一拨，而且皮永远是碎的。
     * 第一下：战利品表（肉、羽毛……）与随身装备，各自减半；第二下：骨头；第三下：脂与经验。
     */
    private void tearWithBareHands(Player player) {
        playHarvestSound();
        this.tearStage++;

        if (this.tearStage == 1) {
            int things = dropLootTableItems(player, true) + dropEquipment(true);
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.corpse.tear_meat", things, this.tearStage, TEAR_STAGES));
        } else if (this.tearStage == 2) {
            int things = dropBones(true);
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.corpse.tear_bone", things, this.tearStage, TEAR_STAGES));
        } else {
            int things = dropFat(true);
            dropExperience();
            ActionBarGate.notify(player, Component.translatable(
                    "message.forgeborneodyssey.corpse.tear_fat", things, this.tearStage, TEAR_STAGES));
            this.discard();
        }
    }

    /** 经验按杀死时存下的灵魂算，用什么工具取都是全额。 */
    private void dropExperience() {
        CompoundTag nbt = getEntityNbt();
        if (!nbt.contains("CorpseStoredXp", 3)) {
            return;
        }
        int xp = nbt.getInt("CorpseStoredXp");
        if (xp > 0) {
            ExperienceOrb.award((ServerLevel) this.level(), this.position(), xp);
        }
    }

    /** 生皮的唯一来源：只有完整尸体上的那层皮能整张剥下。 */
    private void dropHide() {
        if (!isHideAnimal(getDeadEntityTypeId())) {
            return;
        }
        int count = this.random.nextInt(3) + 1;
        this.spawnAtLocation(new ItemStack(ModItems.RAWHIDE.get(), count));
    }

    private int dropBones(boolean reduceDrops) {
        if (!isMeatAnimal(getDeadEntityTypeId())) {
            return 0;
        }
        int count = this.random.nextInt(3) + 1;
        if (reduceDrops) {
            count /= 2;
        }
        if (count <= 0) {
            return 0;
        }
        this.spawnAtLocation(new ItemStack(Items.BONE, count));
        return 1;
    }

    private int dropFat(boolean reduceDrops) {
        if (!isMeatAnimal(getDeadEntityTypeId())) {
            return 0;
        }
        int count = this.random.nextInt(2) + 1;
        if (reduceDrops) {
            count /= 2;
        }
        if (count <= 0) {
            return 0;
        }
        this.spawnAtLocation(new ItemStack(ModItems.ANIMAL_FAT.get(), count));
        return 1;
    }

    private boolean isHideAnimal(String typeId) {
        if (typeId == null || typeId.isEmpty()) {
            return false;
        }
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(typeId));
        if (type == null) {
            return false;
        }
        Entity tempEntity = type.create(this.level());
        if (tempEntity == null) {
            return false;
        }
        boolean result = tempEntity instanceof Cow
                || tempEntity instanceof Pig
                || tempEntity instanceof Sheep
                || tempEntity instanceof Goat
                || tempEntity instanceof AbstractHorse
                || tempEntity instanceof Fox
                || tempEntity instanceof Wolf
                || tempEntity instanceof BisonEntity;
        tempEntity.discard();
        return result;
    }

    private boolean isMeatAnimal(String typeId) {
        if (typeId == null || typeId.isEmpty()) {
            return false;
        }
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(typeId));
        if (type == null) {
            return false;
        }
        Entity tempEntity = type.create(this.level());
        if (tempEntity == null) {
            return false;
        }
        boolean result = tempEntity instanceof Cow
                || tempEntity instanceof Pig
                || tempEntity instanceof Sheep
                || tempEntity instanceof Chicken
                || tempEntity instanceof Rabbit
                || tempEntity instanceof Goat
                || tempEntity instanceof BisonEntity;
        tempEntity.discard();
        return result;
    }

    @Override
    public Component getName() {
        CompoundTag nbt = getEntityNbt();
        if (nbt.contains("CustomName", 8)) {
            try {
                return Component.Serializer.fromJson(nbt.getString("CustomName"));
            } catch (Exception e) {
                ForgeborneOdyssey.LOGGER.warn("Failed to parse custom name from corpse NBT", e);
            }
        }
        String typeId = getDeadEntityTypeId();
        if (typeId != null && !typeId.isEmpty()) {
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(typeId));
            if (type != null) {
                return type.getDescription();
            }
        }
        return super.getName();
    }
}