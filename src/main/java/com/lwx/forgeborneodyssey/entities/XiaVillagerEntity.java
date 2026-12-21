package com.lwx.forgeborneodyssey.entities;

import com.lwx.forgeborneodyssey.blocks.FirePitBlock;
import com.lwx.forgeborneodyssey.blocks.FirePitBlockEntity;
import com.lwx.forgeborneodyssey.blocks.StrawCurtainBlock;
import com.lwx.forgeborneodyssey.blocks.TimberPillarBlock;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.mojang.logging.LogUtils;
import com.lwx.forgeborneodyssey.entities.work.VillagerWorkGoal;
import com.lwx.forgeborneodyssey.entities.work.WorkKind;
import com.lwx.forgeborneodyssey.core.registration.ModEntities;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.core.registration.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * 夏朝聚落村民（GeckoLib 动画实体）。
 *
 * <p>七个变体共用一套骨骼与七条动画：idle（2.5s 呼吸与张望）、idle2（6s 换重心 + 抬手挠脸）、
 * walk（1.0s 四拍步，带骨盆侧摆与躯干反向扭转）、
 * work（1.5s 左右手交替捶打）、strike（抡武器）、sleep（6s 躺席）、duck（1.6s 蹲行）。
 * 白天到认领的本命工作站前干活，入夜回草席躺下；草屋顶离地常只有 1.5 格，头顶被挡时
 * 会把碰撞箱压到 1.3 格并播 duck，同时会自己推门、掀草席帘子。
 *
 * <p>作息按一天六段走（{@link Phase}）：黎明从自家门口出来，上午下午在工位，日中回屋，
 * 傍晚先到门口停两秒再进屋，入夜才躺席。每段起点按实体 UUID 抖 ±300 tick，全村不会同时
 * 起床同时回家；走路每 3~6 秒停半秒到一秒，不做匀速直线。
 */
public class XiaVillagerEntity extends PathfinderMob implements GeoEntity {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_WORKING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_DUCKING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    /** 还剩几 tick 抡完这一下：走同步数据，客户端渲染才看得到（服务端字段客户端读不到）。 */
    private static final EntityDataAccessor<Integer> DATA_STRIKE_TICKS =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.INT);
    /** 正在交谈/招呼（站着做 talk 手势）。 */
    private static final EntityDataAccessor<Boolean> DATA_TALKING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    /** 席地而坐（日中歇息、傍晚老人坐门口）。 */
    private static final EntityDataAccessor<Boolean> DATA_SITTING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    /** 坐着吃东西（sit 姿态 + eat 动画）。 */
    private static final EntityDataAccessor<Boolean> DATA_EATING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    /** 出门上工/收工回家路上怀里抱着东西（carry 动画 + 胸前抱物渲染）。 */
    private static final EntityDataAccessor<Boolean> DATA_CARRYING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    /** 挨打后仰动作还剩几 tick（0.5s = 10 tick，同步给客户端播 hurt）。 */
    private static final EntityDataAccessor<Integer> DATA_HURT_TICKS =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.INT);
    /** 打招呼动作还剩几 tick（1s = 20 tick，同步给客户端播 greet）。 */
    private static final EntityDataAccessor<Integer> DATA_GREET_TICKS =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.INT);
    /** 正在躲怪逃回家：走路动画放快一点，跑得慌。 */
    private static final EntityDataAccessor<Boolean> DATA_FLEEING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    /** 坐在火塘边烤手（warm 动画）。 */
    private static final EntityDataAccessor<Boolean> DATA_WARMING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    /** 坐在树荫下扇风（fan 动画）。 */
    private static final EntityDataAccessor<Boolean> DATA_FANNING =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.BOOLEAN);
    /** 小孩正在玩的动作：0 = 没有，1 = 蹲地画圈（play_squat），2 = 拍手跳舞（play_dance）。 */
    private static final EntityDataAccessor<Integer> DATA_PLAY_ACTION =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.INT);
    /** 当前村民真干的工种（WorkKind.id），渲染工具有种地拿镰、舂谷拿锤。 */
    private static final EntityDataAccessor<Integer> DATA_WORK_KIND =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.INT);
    /** 怀里第一摞东西的同步副本，仅供客户端渲染（真实清单在服务端 carried）。 */
    private static final EntityDataAccessor<ItemStack> DATA_CARRIED =
            SynchedEntityData.defineId(XiaVillagerEntity.class, EntityDataSerializers.ITEM_STACK);
    /** 怀里最多抱几摞（收割 3×3 会同时出粮和种子）。 */
    public static final int MAX_CARRIED_STACKS = 8;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.xia_villager.idle");
    /** 第二套站姿（重心的软腿 + 抬手挠脸 + 更大范围张望），与 IDLE 按村民 id 与时间轮换。 */
    private static final RawAnimation IDLE2 = RawAnimation.begin().thenLoop("animation.xia_villager.idle2");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.xia_villager.walk");
    private static final RawAnimation WORK = RawAnimation.begin().thenLoop("animation.xia_villager.work");
    private static final RawAnimation SLEEP = RawAnimation.begin().thenLoop("animation.xia_villager.sleep");
    private static final RawAnimation DUCK = RawAnimation.begin().thenLoop("animation.xia_villager.duck");
    /** 交谈手势（2s）、席地坐（3s）、坐着吃（2s）、抱物行走（1s）。 */
    private static final RawAnimation TALK = RawAnimation.begin().thenLoop("animation.xia_villager.talk");
    private static final RawAnimation SIT = RawAnimation.begin().thenLoop("animation.xia_villager.sit");
    private static final RawAnimation EAT = RawAnimation.begin().thenLoop("animation.xia_villager.eat");
    private static final RawAnimation CARRY = RawAnimation.begin().thenLoop("animation.xia_villager.carry");
    /** 变体步态：老人驼背小碎步、儿童轻快小跑、武士/族长挺胸大步（右手稳握武器不摆）。 */
    private static final RawAnimation WALK_ELDER = RawAnimation.begin().thenLoop("animation.xia_villager.walk_elder");
    private static final RawAnimation WALK_CHILD = RawAnimation.begin().thenLoop("animation.xia_villager.walk_child");
    private static final RawAnimation WALK_WARRIOR = RawAnimation.begin().thenLoop("animation.xia_villager.walk_warrior");
    /** 变体待机：老人交手腹前、妇女扶鬓、陶匠搓手、武士站岗、儿童原地轻颠。 */
    private static final RawAnimation IDLE_ELDER = RawAnimation.begin().thenLoop("animation.xia_villager.idle_elder");
    private static final RawAnimation IDLE_WOMAN = RawAnimation.begin().thenLoop("animation.xia_villager.idle_woman");
    private static final RawAnimation IDLE_POTTER = RawAnimation.begin().thenLoop("animation.xia_villager.idle_potter");
    private static final RawAnimation IDLE_WARRIOR = RawAnimation.begin().thenLoop("animation.xia_villager.idle_warrior");
    private static final RawAnimation IDLE_CHILD = RawAnimation.begin().thenLoop("animation.xia_villager.idle_child");
    /** 抡武器一下（strike 剪辑四拍：蓄力 0.25s → 挥出 0.083s → 击中停顿 0.083s → 收势 0.33s，共 0.75 秒 = 15 tick）。 */
    private static final RawAnimation STRIKE = RawAnimation.begin().thenPlay("animation.xia_villager.strike");
    /** 受击后仰踉跄（0.5s 单次）；打招呼点头挥手（1.0s 单次）。 */
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.xia_villager.hurt");
    private static final RawAnimation GREET = RawAnimation.begin().thenPlay("animation.xia_villager.greet");
    /** 围火烤手、树荫扇风（3s 循环，坐姿）。 */
    private static final RawAnimation WARM = RawAnimation.begin().thenLoop("animation.xia_villager.warm");
    private static final RawAnimation FAN = RawAnimation.begin().thenLoop("animation.xia_villager.fan");
    /** 儿童游戏：蹲地画圈（2.5s 循环）、拍手跳舞（2s 循环）。 */
    private static final RawAnimation PLAY_SQUAT = RawAnimation.begin().thenLoop("animation.xia_villager.play_squat");
    private static final RawAnimation PLAY_DANCE = RawAnimation.begin().thenLoop("animation.xia_villager.play_dance");
    private static final int STRIKE_TICKS = 15;
    private static final int HURT_TICKS = 10;
    private static final int GREET_TICKS = 20;
    /**
     * 抡出到棍头挥到位的那一帧才真扣血。strike 剪辑长 0.75s（15 tick）：
     * 0~0.25s（0~5 tick）蓄力后引，0.25~0.5s 挥出，0.5s 起是棍头送到位的亮相帧（0.5~0.5833s 停留）。
     * 所以击中帧 = 0.5s × 20 = 10 tick；之前给 6 tick 时动画还在蓄力，伤害先于挥棍冒出。
     */
    private static final int STRIKE_HIT_DELAY = 10;
    /** 带家伙（族长/武士）的近战距离（格，中心到中心）：原版约 1.4 格，棍长加前探给到 2.8（另加目标半宽）。 */
    private static final double ARMED_ATTACK_REACH = 2.8D;
    /** 棍头到位后只留半格余量（格²，0.5²）：挥棍这 0.5 秒里目标跑出棍圈就落空，不隔空扣血。 */
    private static final double STRIKE_HIT_SLACK_SQR = 0.25D;
    /** 棍击击退强度（原版冲刺空手 0.5 的量级，木棍略重一点）。 */
    private static final double STRIKE_KNOCKBACK = 0.55D;

    private final AnimatableInstanceCache animatableCache = GeckoLibUtil.createInstanceCache(this);

    /** 剩余捶打时间（仅服务端有意义）。 */
    private int workTicks;
    /** 这一轮捶打动作为了让落地声跟手掌对上，记下切到 WORK 动画那一刻的 tickCount（仅服务端用）。 */
    private int workAnimStartTick;

    /** 真干活时抱在怀里的东西（仅服务端权威）；客户端渲染读同步的 DATA_CARRIED。 */
    private final List<ItemStack> carried = new ArrayList<>();
    /** 所属聚落核心的位置：据此找回本村的田、槽、臼、仓。 */
    @Nullable
    private BlockPos villageCore;

    /** 已抡出、还没结算伤害的这一棍：倒计时 tick 与目标（仅服务端有意义）。 */
    private int strikeHitTicks;
    @Nullable
    private Entity pendingStrikeTarget;

    /** 认领的家（草席）与工作站，写进 NBT；null = 没认领。 */
    @Nullable
    private BlockPos homePos;
    @Nullable
    private BlockPos claimedStation;

    /** 当前作息段：每 tick 由世界时间算出来，不存盘，读档自然对上。 */
    @Nullable
    private Phase phase;
    /** 走进当前段的那一刻（gameTime），起床后先站一会儿用它算。 */
    private long phaseEnteredTick;
    /** 黎明起床后的拖延 tick（20~60），每进一次黎明重抽。 */
    private int dawnDelay = 40;
    /** 每实体固定的 ±300 tick 作息偏移（由 UUID 算，读档还是同一班次）。 */
    private int scheduleJitter;
    private boolean scheduleJitterSet;
    /** 家门口外面那一格（doorOutside）；每 100 tick 复算一次，被堵了就换。 */
    @Nullable
    private BlockPos doorOutside;
    private int doorOutsideRefreshed = -1000;

    /** 走走停停：还剩几 tick 该站着、这一程已经走了几 tick、下一次该停下来是第几 tick。 */
    private int microPause;
    private int microWalk;
    private int microNextPause = 60;

    /** 睡下时脚那半张床的位置；null = 没在睡。 */
    @Nullable
    private BlockPos sleepBedPos;

    /** 刚给哪张草席帘子掀开了、还剩多少 tick 关回去。 */
    @Nullable
    private BlockPos openCurtain;
    private int openCurtainTicks;

    /** 交谈/招呼还剩几 tick（服务端倒计时，到点清 DATA_TALKING）。 */
    private int talkTicks;
    /** 被玩家连续盯着看多久了；被盯满约 6 秒会应一声，之后冷却一会儿。 */
    private int stareTicks;
    private int greetCooldown;

    /** 名字从这批夏代风味的单字里抽，抽的时候尽量避开附近同族已经用掉的。 */
    private static final String[] NAMES = {
            "禾", "稷", "粟", "黍", "麦", "桑", "麻", "陶", "石", "岩", "川", "河", "洛", "渭",
            "土", "水", "火", "木", "金", "玉", "谷", "启", "相", "宁", "安", "平", "乐", "山",
            "林", "田", "井", "邑", "阿", "青", "白", "玄"
    };

    /** 五种性格：影响干活松紧、聊天频率、走路快慢、休闲长短、胆量与嗓音。 */
    public enum Personality {
        DILIGENT("勤快"),
        TALKATIVE("健谈"),
        RESTLESS("好动"),
        STEADY("稳重"),
        TIMID("胆小");

        public final String cnName;

        Personality(String cnName) {
            this.cnName = cnName;
        }

        public static Personality byOrdinal(int ordinal) {
            Personality[] values = values();
            return values[Mth.clamp(ordinal, 0, values.length - 1)];
        }
    }

    /** 性格（服务端逻辑用，不同步给客户端）。 */
    @Nullable
    private Personality personality;
    /** 身体宽/高微差（由 UUID 算出来，读档不变）。 */
    private float widthScale = 1.0F;
    private float heightScale = 1.0F;
    /** 记下的关系：其他实体 UUID → 好感（-60~60）。上限 64 条，满了就清空重记。 */
    private final Map<UUID, Integer> relations = new HashMap<>();
    /** 被记仇的玩家靠近后躲开的冷却。 */
    private int avoidCooldown;

    public XiaVillagerEntity(EntityType<? extends XiaVillagerEntity> entityType, Level level) {
        super(entityType, level);
        this.setMaxUpStep(1.0F);
        // 个体高矮胖瘦微差：同一个村民永远同一个比例，不随读档变
        int hash = this.getUUID().hashCode();
        this.widthScale = 0.96F + Math.floorMod(hash, 9) * 0.01F;
        this.heightScale = 0.94F + Math.floorMod(hash >>> 8, 13) * 0.01F;
        // 会自己拉门：草屋的草门是 DoorBlock，进门要能让寻路把门当通道
        if (this.getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
            ground.setCanPassDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                // 带家伙的人要真打得过僵尸（僵尸 20 血、3 伤、2 秒一击），4.0 才赢
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // 走到草门/木门前会推门（stopWhenBlocked = false：门开不了也继续走，不至于卡死在门口）。
        // 推门必须比走路类 goal 靠前：走路 goal 占着 MOVE 旗时，低优先级 goal 起不来，门就永远开不了
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, false));
        // 夜里遇敌躲屋必须严格排在作息/回家之前：同优先级的 goal 顶不掉已经在跑的 MOVE，怪都进院了还不动
        this.goalSelector.addGoal(2, new FleeHomeGoal(this));
        // 迎击怪物的近战与索敌。变体是刷怪时 setVariant 才写进去的，构造时一律还是 VILLAGER，
        // 所以这里不能判 isArmed()，判定放进这两个 goal 的 canUse 里。
        this.goalSelector.addGoal(2, new ArmedMeleeGoal(this));
        // 傍晚围着燃着的火塘烤烤手，烤够了再回家（比 Schedule/Home 靠前）
        this.goalSelector.addGoal(3, new WarmAtFireGoal(this));
        this.goalSelector.addGoal(3, new ScheduleGoal(this));
        this.goalSelector.addGoal(4, new HomeGoal(this));
        // 日中/雨天在席边坐下歇息、吃东西（比干活靠前，但只在非干活时段生效）
        this.goalSelector.addGoal(5, new NoonRestGoal(this));
        // 武士/族长白天在聚落里巡一圈
        this.goalSelector.addGoal(5, new PatrolGoal(this));
        this.goalSelector.addGoal(5, new VillagerWorkGoal(this));
        // 小孩白天跟着别的孩子/大人玩
        this.goalSelector.addGoal(6, new ChildPlayGoal(this));
        // 闲下来两两结对聊两句（面向对方 + 手势 + 人声）
        this.goalSelector.addGoal(7, new ChatGoal(this));
        this.goalSelector.addGoal(8, new HomeBoundedStrollGoal(this, 0.55D));
        // 闲站着会看附近的路人，也会看同族（对看两秒就移开），更像一群人而不是七个站桩
        this.goalSelector.addGoal(9, new LookAtFolkGoal(this, 8.0F, 5.0F));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new ArmedTargetGoal(this));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_VARIANT, XiaVillagerVariant.VILLAGER.ordinal());
        this.entityData.define(DATA_WORKING, false);
        this.entityData.define(DATA_SLEEPING, false);
        this.entityData.define(DATA_DUCKING, false);
        this.entityData.define(DATA_STRIKE_TICKS, 0);
        this.entityData.define(DATA_TALKING, false);
        this.entityData.define(DATA_SITTING, false);
        this.entityData.define(DATA_EATING, false);
        this.entityData.define(DATA_CARRYING, false);
        this.entityData.define(DATA_HURT_TICKS, 0);
        this.entityData.define(DATA_GREET_TICKS, 0);
        this.entityData.define(DATA_FLEEING, false);
        this.entityData.define(DATA_WARMING, false);
        this.entityData.define(DATA_FANNING, false);
        this.entityData.define(DATA_PLAY_ACTION, 0);
        this.entityData.define(DATA_WORK_KIND, 0);
        this.entityData.define(DATA_CARRIED, ItemStack.EMPTY);
    }

    // ---------------------------------------------------------------- 外观变体

    public XiaVillagerVariant getVariant() {
        if (this.getType() == ModEntities.XIA_VILLAGER_CHILD.get()) {
            return XiaVillagerVariant.CHILD;
        }
        return XiaVillagerVariant.byOrdinal(this.entityData.get(DATA_VARIANT));
    }

    public void setVariant(XiaVillagerVariant variant) {
        this.entityData.set(DATA_VARIANT, variant.ordinal());
    }

    // ---------------------------------------------------------------- 个体：名字 / 性格 / 关系 / 外观微差

    public String getVillagerName() {
        Component name = this.getCustomName();
        return name == null ? "" : name.getString();
    }

    private void applyVillagerName(String name) {
        this.setCustomName(Component.literal(name));
        this.setCustomNameVisible(true);
    }

    /** 抽一个名字；附近 24 格内同族已经用掉的名字尽量避开。 */
    private String rollName(RandomSource random) {
        List<XiaVillagerEntity> near = this.level().getEntitiesOfClass(
                XiaVillagerEntity.class, this.getBoundingBox().inflate(24.0D),
                other -> other != this);
        for (int attempt = 0; attempt < 6; attempt++) {
            String candidate = NAMES[random.nextInt(NAMES.length)];
            boolean taken = false;
            for (XiaVillagerEntity other : near) {
                if (candidate.equals(other.getVillagerName())) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                return candidate;
            }
        }
        return NAMES[random.nextInt(NAMES.length)];
    }

    /** 按变体加权抽性格：妇女多健谈、老人/族长多稳重、武士多稳重、儿童多好动。 */
    private static Personality rollPersonality(RandomSource random, XiaVillagerVariant variant) {
        int[] weights = switch (variant) {
            case WOMAN -> new int[]{25, 35, 5, 20, 15};
            case ELDER, CHIEF -> new int[]{25, 10, 10, 40, 15};
            case WARRIOR -> new int[]{25, 10, 20, 35, 10};
            case CHILD -> new int[]{5, 25, 40, 10, 20};
            default -> new int[]{20, 20, 20, 20, 20};
        };
        int total = 0;
        for (int w : weights) {
            total += w;
        }
        int roll = random.nextInt(total);
        Personality[] values = Personality.values();
        for (int i = 0; i < values.length; i++) {
            roll -= weights[i];
            if (roll < 0) {
                return values[i];
            }
        }
        return Personality.DILIGENT;
    }

    public Personality getPersonality() {
        if (this.personality == null) {
            this.personality = Personality.values()[this.random.nextInt(Personality.values().length)];
        }
        return this.personality;
    }

    public double speedFactor() {
        return switch (this.getPersonality()) {
            case STEADY -> 0.92D;
            case RESTLESS -> 1.08D;
            default -> 1.0D;
        };
    }

    public float voicePitchFactor() {
        return switch (this.getPersonality()) {
            case TALKATIVE -> 1.05F;
            case TIMID -> 1.1F;
            case STEADY -> 0.95F;
            case RESTLESS -> 1.02F;
            default -> 1.0F;
        };
    }

    public int getAffinity(UUID id) {
        return this.relations.getOrDefault(id, 0);
    }

    /** 对别人的好感：玩家默认 0（陌生），同族初见时随机给个 -4~9 的第一印象并存下来。 */
    public int affinityTo(Entity other) {
        if (other instanceof Player) {
            return this.getAffinity(other.getUUID());
        }
        Integer stored = this.relations.get(other.getUUID());
        if (stored != null) {
            return stored;
        }
        int initial = this.random.nextInt(14) - 4;
        this.putAffinity(other.getUUID(), initial);
        return initial;
    }

    /** 改好感（-60~60）。 */
    public void addAffinity(Entity other, int delta) {
        this.putAffinity(other.getUUID(), Mth.clamp(this.getAffinity(other.getUUID()) + delta, -60, 60));
    }

    private void putAffinity(UUID id, int value) {
        if (this.relations.size() >= 64 && !this.relations.containsKey(id)) {
            this.relations.clear();
        }
        this.relations.put(id, value);
    }

    public float getWidthScale() {
        return this.widthScale;
    }

    public float getHeightScale() {
        return this.heightScale;
    }

    // ---------------------------------------------------------------- 工作状态

    public boolean isWorking() {
        return this.entityData.get(DATA_WORKING);
    }

    public void setWorking(boolean working) {
        if (working && !this.isWorking()) {
            // 动画控制器切到 work 是从第 0 帧从头播的，服务端记下起播 tick 才能把声画对齐
            this.workAnimStartTick = this.tickCount;
        }
        this.entityData.set(DATA_WORKING, working);
    }

    /** 当前 work 动画在 30 tick 循环里的相位（0~29），仅服务端在播干活动作时有意义。 */
    public int getWorkAnimPhase() {
        return Math.floorMod(this.tickCount - this.workAnimStartTick, 30);
    }

    // ---------------------------------------------------------------- 社交与休憩状态

    public boolean isTalking() {
        return this.entityData.get(DATA_TALKING);
    }

    private void setTalking(boolean talking) {
        this.talkTicks = 0;
        this.entityData.set(DATA_TALKING, talking);
    }

    /** 让对方张嘴比划一会儿：倒计时在 tick() 里统一清零，调用方不用自己收尾。 */
    public void startTalking(int ticks) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(DATA_TALKING, true);
        this.talkTicks = Math.max(this.talkTicks, ticks);
    }

    public boolean isFleeing() {
        return this.entityData.get(DATA_FLEEING);
    }

    public int getHurtTicks() {
        return this.entityData.get(DATA_HURT_TICKS);
    }

    public int getGreetTicks() {
        return this.entityData.get(DATA_GREET_TICKS);
    }

    public boolean isSitting() {
        return this.entityData.get(DATA_SITTING);
    }

    public void setSitting(boolean sitting) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(DATA_SITTING, sitting);
        if (!sitting) {
            this.entityData.set(DATA_EATING, false);
            this.entityData.set(DATA_WARMING, false);
            this.entityData.set(DATA_FANNING, false);
        }
    }

    public boolean isEating() {
        return this.entityData.get(DATA_EATING);
    }

    private void setEating(boolean eating) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(DATA_EATING, eating && this.isSitting());
    }

    public boolean isCarrying() {
        return this.entityData.get(DATA_CARRYING);
    }

    private void setCarrying(boolean carrying) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(DATA_CARRYING, carrying && !this.isWorking() && !this.isAsleep());
    }

    public boolean isWarming() {
        return this.entityData.get(DATA_WARMING);
    }

    private void setWarming(boolean warming) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(DATA_WARMING, warming && this.isSitting());
        if (warming) {
            this.entityData.set(DATA_EATING, false);
            this.entityData.set(DATA_FANNING, false);
        }
    }

    public boolean isFanning() {
        return this.entityData.get(DATA_FANNING);
    }

    private void setFanning(boolean fanning) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(DATA_FANNING, fanning && this.isSitting());
        if (fanning) {
            this.entityData.set(DATA_EATING, false);
            this.entityData.set(DATA_WARMING, false);
        }
    }

    /** 小孩的玩耍动作：0 = 没有，1 = 蹲地画圈，2 = 拍手跳舞。 */
    public int getPlayAction() {
        return this.entityData.get(DATA_PLAY_ACTION);
    }

    private void setPlayAction(int action) {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(DATA_PLAY_ACTION, action);
    }

    /** 起身/开始走动时把坐与吃的状态一起清掉。 */
    public void wakeFromRest() {
        if (this.level().isClientSide) {
            return;
        }
        this.entityData.set(DATA_SITTING, false);
        this.entityData.set(DATA_EATING, false);
        this.entityData.set(DATA_WARMING, false);
        this.entityData.set(DATA_FANNING, false);
        this.entityData.set(DATA_PLAY_ACTION, 0);
    }

    /** 抱在胸前走路的东西（只用于渲染）：就是手里实际抱着的那一摞，怀里空了就没有。 */
    public ItemStack getCarryStack() {
        return this.entityData.get(DATA_CARRIED);
    }

    public float getCarryScale() {
        return this.getVariant() == XiaVillagerVariant.CHILD ? 0.3F : 0.45F;
    }

    // ---------------------------------------------------------------- 村民真干活：携带 / 工种 / 聚落归属

    /** 所属聚落核心：本村村民认本村的仓、田、臼。 */
    @Nullable
    public BlockPos getVillageCore() {
        return this.villageCore;
    }

    public void setVillageCore(@Nullable BlockPos core) {
        this.villageCore = core == null ? null : core.immutable();
    }

    /** 当前真干的工种：NONE 时按旧变体逻辑出工具。 */
    public WorkKind getWorkKind() {
        return WorkKind.byId(this.entityData.get(DATA_WORK_KIND));
    }

    public void setWorkKind(WorkKind kind) {
        this.entityData.set(DATA_WORK_KIND, kind.id);
    }

    /** 服务端：怀里实际抱着的几摞东西。 */
    public List<ItemStack> getCarriedStacks() {
        return this.carried;
    }

    public boolean hasCarried() {
        for (ItemStack stack : this.carried) {
            if (!stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** 收进怀里：先并同种，再开新摞；满 8 摞还放不下的倒到脚边（不凭空消失）。 */
    public void addCarried(ItemStack stack) {
        if (stack.isEmpty() || this.level().isClientSide) {
            return;
        }
        for (ItemStack slot : this.carried) {
            if (slot.isEmpty() || !ItemStack.isSameItemSameTags(slot, stack)) {
                continue;
            }
            int move = Math.min(slot.getMaxStackSize() - slot.getCount(), stack.getCount());
            if (move > 0) {
                slot.grow(move);
                stack.shrink(move);
            }
            if (stack.isEmpty()) {
                break;
            }
        }
        while (!stack.isEmpty() && this.carried.size() < MAX_CARRIED_STACKS) {
            this.carried.add(stack.split(Math.min(stack.getCount(), stack.getMaxStackSize())));
        }
        while (!stack.isEmpty()) {
            ItemStack spill = stack.split(Math.min(stack.getCount(), stack.getMaxStackSize()));
            this.level().addFreshEntity(new ItemEntity(this.level(), this.getX(), this.getY() + 0.6D, this.getZ(), spill));
        }
        this.syncCarried();
    }

    /** 从怀里按条件拿掉最多 count 件，返回拿出来的那一摞。 */
    public ItemStack removeCarried(Predicate<ItemStack> filter, int count) {
        ItemStack sample = ItemStack.EMPTY;
        int available = 0;
        for (ItemStack slot : this.carried) {
            if (slot.isEmpty() || !filter.test(slot)) {
                continue;
            }
            if (sample.isEmpty()) {
                sample = slot.copyWithCount(1);
            }
            if (ItemStack.isSameItemSameTags(sample, slot)) {
                available += slot.getCount();
            }
        }
        int take = Math.min(count, available);
        if (take <= 0) {
            return ItemStack.EMPTY;
        }
        int left = take;
        for (ItemStack slot : this.carried) {
            if (slot.isEmpty() || !ItemStack.isSameItemSameTags(sample, slot)) {
                continue;
            }
            int move = Math.min(left, slot.getCount());
            slot.shrink(move);
            left -= move;
            if (left <= 0) {
                break;
            }
        }
        this.carried.removeIf(ItemStack::isEmpty);
        this.syncCarried();
        return sample.copyWithCount(take);
    }

    /** 把怀里剩下的全倒在脚边（没有仓可存时用，不凭空消失）。 */
    public void dropCarried() {
        if (this.level().isClientSide) {
            return;
        }
        for (ItemStack stack : this.carried) {
            if (stack.isEmpty()) {
                continue;
            }
            this.level().addFreshEntity(new ItemEntity(this.level(), this.getX(), this.getY() + 0.6D, this.getZ(), stack.copy()));
        }
        this.carried.clear();
        this.syncCarried();
    }

    /** 怀里的东西被外部（仓）消耗后，把第一摞同步给客户端渲染。 */
    public void syncCarried() {
        ItemStack first = ItemStack.EMPTY;
        for (ItemStack stack : this.carried) {
            if (!stack.isEmpty()) {
                first = stack.copy();
                break;
            }
        }
        this.entityData.set(DATA_CARRIED, first);
        this.entityData.set(DATA_CARRYING, !first.isEmpty());
    }

    /** 人死了怀里抱的东西掉在原地。 */
    @Override
    public void die(DamageSource cause) {
        this.dropCarried();
        super.die(cause);
    }

    // ---------------------------------------------------------------- 聚落：家与岗位

    // ---------------------------------------------------------------- 作息表

    /** 一天六段。黎明跨午夜（23000~1000），其余按游戏时间切片。 */
    public enum Phase {
        DAWN, MORNING, NOON, AFTERNOON, EVENING, NIGHT;

        /** 世界时间（0~23999）落在哪一段。 */
        public static Phase of(long dayTime) {
            if (dayTime >= 23000L || dayTime < 1000L) {
                return DAWN;
            }
            if (dayTime < 5000L) {
                return MORNING;
            }
            if (dayTime < 7000L) {
                return NOON;
            }
            if (dayTime < 11000L) {
                return AFTERNOON;
            }
            if (dayTime < 12500L) {
                return EVENING;
            }
            return NIGHT;
        }
    }

    /** 上午与下午算干活时间；日夜边界跟着作息表走，不再用 level.isDay()。 */
    public boolean isWorkTime() {
        Phase current = this.getPhase();
        return current == Phase.MORNING || current == Phase.AFTERNOON;
    }

    /** 当前作息段。 */
    public Phase getPhase() {
        if (this.phase == null) {
            this.refreshPhase();
        }
        return this.phase;
    }

    /** 进当前段已经过了多少 tick（起床后先站一会儿用它）。 */
    public int getPhaseTicks() {
        return (int) Math.max(0L, this.level().getGameTime() - this.phaseEnteredTick);
    }

    /** 起床后先缓 20~60 tick 才动，别秒起。 */
    public int dawnDelay() {
        return this.dawnDelay;
    }

    /** 这一段该待的格子；null = 这一段不用管（交给游荡）。 */
    @Nullable
    public BlockPos destinationFor(Phase current) {
        BlockPos home = this.getHomePos();
        // 下雨：上午下午也先回屋边躲着，别在雨里干活闲逛
        if ((current == Phase.MORNING || current == Phase.AFTERNOON) && this.level().isRaining()) {
            return home == null ? null : this.standNear(home);
        }
        return switch (current) {
            case DAWN, EVENING -> this.getDoorOutside();
            // 上午下午回本命工作站；现在工位由 VillagerWorkGoal 自己领任务、自己走过去，作息表这一段不插手
            case MORNING, AFTERNOON -> null;
            // 日中不干活：回屋里、席旁边停着
            case NOON -> home == null ? null : this.standNear(home);
            case NIGHT -> home;
        };
    }

    /** 每 tick 由世界时间算一遍当前段；换段时记下时刻，黎明重抽起床拖延。 */
    private void refreshPhase() {
        long dayTime = Math.floorMod(this.level().getDayTime(), 24000L);
        long shifted = Math.floorMod(dayTime + this.scheduleJitter(), 24000L);
        Phase next = Phase.of(shifted);
        if (next == this.phase) {
            return;
        }
        this.phase = next;
        this.phaseEnteredTick = this.level().getGameTime();
        if (next == Phase.DAWN) {
            this.dawnDelay = 20 + this.random.nextInt(41);
        }
    }

    /** 每个实体固定的 ±300 tick 偏移：全村不会同一 tick 起床、同一 tick 回家。 */
    private int scheduleJitter() {
        if (!this.scheduleJitterSet) {
            this.scheduleJitter = (int) Math.floorMod(this.getUUID().getLeastSignificantBits(), 601L) - 300;
            this.scheduleJitterSet = true;
        }
        return this.scheduleJitter;
    }

    /** 到某格中心的水平距离平方。 */
    public double horizontalDistSqr(BlockPos pos) {
        double dx = pos.getX() + 0.5D - this.getX();
        double dz = pos.getZ() + 0.5D - this.getZ();
        return dx * dx + dz * dz;
    }

    /** 转身面向某格：身体和头一起转，只转脑袋会像在对着空气说话。 */
    public void faceTowards(BlockPos pos) {
        double dx = pos.getX() + 0.5D - this.getX();
        double dz = pos.getZ() + 0.5D - this.getZ();
        float yaw = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F);
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yBodyRotO = yaw;
        this.setYHeadRot(yaw);
        this.yHeadRotO = yaw;
        this.getLookControl().setLookAt(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
    }

    // ---------------------------------------------------------------- 家门口

    /** 家门口外面那一格：从草席沿「离屋」方向找到的第一个能站人的空气格。 */
    @Nullable
    public BlockPos getDoorOutside() {
        BlockPos home = this.getHomePos();
        if (home == null) {
            this.doorOutside = null;
            return null;
        }
        if (this.doorOutside == null
                || this.tickCount - this.doorOutsideRefreshed >= 100
                || !this.isStandable(this.doorOutside)) {
            this.doorOutside = this.resolveDoorOutside(home);
            this.doorOutsideRefreshed = this.tickCount;
        }
        return this.doorOutside;
    }

    private BlockPos resolveDoorOutside(BlockPos home) {
        BlockState state = this.level().getBlockState(home);
        Direction out = state.hasProperty(BedBlock.FACING) ? state.getValue(BedBlock.FACING) : Direction.NORTH;
        BlockPos foot = home;
        if (state.hasProperty(BedBlock.PART) && state.getValue(BedBlock.PART) == BedPart.HEAD) {
            foot = home.relative(out.getOpposite());
        }
        // 聚落铺席子时 FACING 就是朝井（也就是朝屋外），顺着它从席往外找第一格空地；
        // 玩家自己摆的席子万一是反的，再往反方向找一次
        for (int step = 2; step <= 5; step++) {
            BlockPos p = foot.relative(out, step);
            if (this.isStandable(p)) {
                return p.immutable();
            }
        }
        for (int step = 2; step <= 3; step++) {
            BlockPos p = foot.relative(out.getOpposite(), step);
            if (this.isStandable(p)) {
                return p.immutable();
            }
        }
        return this.standNear(home).immutable();
    }

    private boolean isStandable(BlockPos pos) {
        return this.level().isEmptyBlock(pos)
                && this.level().isEmptyBlock(pos.above())
                && this.level().getBlockState(pos.below())
                        .isFaceSturdy(this.level(), pos.below(), Direction.UP);
    }

    // ---------------------------------------------------------------- 走走停停

    /**
     * 走路不是全程匀速：连续走 3~6 秒就站住 0.5~1 秒。
     * <p>由各个移动类 goal 每 tick 汇报一次「这一 tick 真在走吗」；返回 true 就让它们把路径撤掉。
     */
    public boolean tickMovementPause(boolean walking) {
        if (this.microPause > 0) {
            this.microPause--;
            return true;
        }
        if (!walking) {
            this.microWalk = 0;
            return false;
        }
        if (++this.microWalk < this.microNextPause) {
            return false;
        }
        this.microWalk = 0;
        this.microPause = 10 + this.random.nextInt(11);      // 0.5~1 秒
        this.microNextPause = 60 + this.random.nextInt(61);  // 走 3~6 秒后再停
        return true;
    }

    /** 白天游荡的中心：绕着自己家。 */
    @Nullable
    public BlockPos strollAnchor() {
        return this.getHomePos();
    }

    @Nullable
    public BlockPos getHomePos() {
        if (this.homePos != null && !this.level().getBlockState(this.homePos).is(ModBlocks.STRAW_MAT.get())) {
            this.homePos = null;
        }
        return this.homePos;
    }

    @Nullable
    public BlockPos getClaimedStation() {
        Block block = this.stationBlock();
        if (block == null) {
            this.claimedStation = null;
            return null;
        }
        if (this.claimedStation != null && !this.level().getBlockState(this.claimedStation).is(block)) {
            this.claimedStation = null;
        }
        return this.claimedStation;
    }

    /** 生成时直接把家写死到这片草席（聚落核心 spawn 时用），不走「就近认领」。 */
    public void setHomePos(@Nullable BlockPos pos) {
        this.homePos = pos;
    }

    /** 就近认一领没人睡的草席；返回是否已经有家。默认 16 格：早期存档的村民站得远，8 格常常够不着。 */
    public boolean claimNearbyHome() {
        return this.claimNearbyHome(16);
    }

    /**
     * 在 radius 格内认一领草席：先挑没被同族占的（多人共屋的排期全靠这一步），
     * 全都被占了才挤最近的一领——否则一屋三席两个人也会往同一张席上躺。
     */
    public boolean claimNearbyHome(int radius) {
        if (this.getHomePos() != null) {
            return true;
        }
        BlockPos center = this.blockPosition();
        List<BlockPos> mats = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(
                center.offset(-radius, -4, -radius), center.offset(radius, 3, radius))) {
            BlockState state = this.level().getBlockState(p);
            if (!state.is(ModBlocks.STRAW_MAT.get())) {
                continue;
            }
            // 双格草席只认脚格：认到床头的话躺下时人会偏向一侧、脚踩在墙里
            if (state.hasProperty(BedBlock.PART) && state.getValue(BedBlock.PART) != BedPart.FOOT) {
                continue;
            }
            mats.add(p.immutable());
        }
        if (mats.isEmpty()) {
            return false;
        }
        mats.sort(Comparator.comparingDouble(mat -> mat.distSqr(center)));
        BlockPos chosen = null;
        for (BlockPos mat : mats) {
            if (!this.isPoiClaimedByOther(mat)) {
                chosen = mat;
                break;
            }
        }
        if (chosen == null) {
            chosen = mats.get(0);   // 席子比人少：挤一领，总比整夜在街上晃强
        }
        this.homePos = chosen;
        LOGGER.debug("村民 {} 在 {} 格内认到草席 {}", this.getUUID(), radius, chosen);
        return true;
    }

    /**
     * 兜底：实在没有空席的村民，也让他认一领最近的席子（跟别人挤一挤）。
     * 不加这层的话，席子比人少时那些村民整夜没有目标，只能在街上乱转。
     */
    public boolean claimAnyHome(int radius) {
        if (this.getHomePos() != null) {
            return true;
        }
        BlockPos center = this.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                center.offset(-radius, -4, -radius), center.offset(radius, 3, radius))) {
            if (!this.level().getBlockState(p).is(ModBlocks.STRAW_MAT.get())) {
                continue;
            }
            double dist = p.distSqr(center);
            if (dist < bestDist) {
                bestDist = dist;
                best = p.immutable();
            }
        }
        if (best != null) {
            this.homePos = best;
            LOGGER.debug("村民 {} 兜底挤占草席 {}", this.getUUID(), best);
        }
        return best != null;
    }

    /** 在 10 格内就近占一台没人占的本命工作站。 */
    public boolean claimNearbyStation() {
        Block block = this.stationBlock();
        if (block == null) {
            return false;
        }
        if (this.getClaimedStation() != null) {
            return true;
        }
        BlockPos found = this.findNearestBlock(block, 10);
        if (found != null) {
            this.claimedStation = found;
        }
        return found != null;
    }

    /** 扫一圈拿最近的、没被同族占的同种方块（按距离而不是乱抽，否则几乎永远抽不到）。 */
    @Nullable
    private BlockPos findNearestBlock(Block block, int radius) {
        BlockPos center = this.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                center.offset(-radius, -3, -radius), center.offset(radius, 2, radius))) {
            if (!this.level().getBlockState(p).is(block)) {
                continue;
            }
            if (this.isPoiClaimedByOther(p)) {
                continue;
            }
            double dist = p.distSqr(center);
            if (dist < bestDist) {
                bestDist = dist;
                best = p.immutable();
            }
        }
        return best;
    }

    /** 床旁边能站人的一格：优先本格，否则四个水平邻居里脚下有实心、上方空的那格。 */
    public BlockPos standNear(BlockPos pos) {
        if (this.level().isEmptyBlock(pos)
                && this.level().getBlockState(pos.below()).isFaceSturdy(this.level(), pos.below(), Direction.UP)) {
            return pos;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = pos.relative(d);
            if (this.level().isEmptyBlock(p)
                    && this.level().getBlockState(p.below()).isFaceSturdy(this.level(), p.below(), Direction.UP)) {
                return p;
            }
        }
        return pos;
    }

    private boolean isPoiClaimedByOther(BlockPos pos) {
        for (XiaVillagerEntity other : this.level().getEntitiesOfClass(
                XiaVillagerEntity.class, new AABB(this.blockPosition()).inflate(48.0D))) {
            if (other == this) {
                continue;
            }
            if (pos.equals(other.homePos) || pos.equals(other.claimedStation)) {
                return true;
            }
        }
        return false;
    }

    /** 按岗位播一下干活声，让背影也能听出在做什么。 */
    public void playStationSound() {
        SoundEvent sound = ModSounds.villagerWork(this.getVariant());
        if (sound == null) {
            return;
        }
        this.level().playSound(null, this.getX(), this.getY() + 1.0D, this.getZ(),
                sound, SoundSource.NEUTRAL, 0.55F, 0.94F + this.random.nextFloat() * 0.12F);
    }

    /** 随口应一声/喊一句：用本变体自己的嗓子，按场景调音量和音高。 */
    public void makeVoice(float volume, float pitch) {
        SoundEvent sound = ModSounds.villagerAmbient(this.getVariant());
        if (sound == null) {
            return;
        }
        this.level().playSound(null, this.getX(), this.getY() + 1.2D, this.getZ(),
                sound, SoundSource.NEUTRAL, volume, pitch * this.voicePitchFactor());
    }

    /** 让工作站目标把角色按到岗位上干活。 */
    public void startStationWork(int ticks) {
        this.workTicks = ticks;
        this.setWorking(true);
    }

    public boolean isArmed() {
        XiaVillagerVariant variant = this.getVariant();
        return variant == XiaVillagerVariant.WARRIOR || variant == XiaVillagerVariant.CHIEF;
    }

    /** 干活时右手拿着的东西（只用于渲染）：有真实工种按工种拿（割庄稼拿石镰、舂谷拿石锤），没有就按变体。 */
    public ItemStack getWorkToolStack() {
        return switch (this.getWorkKind()) {
            case HARVEST -> new ItemStack(ModItems.POLISHED_STONE_SICKLE.get());
            case POUND_GRAIN, GRIND -> new ItemStack(ModItems.HANDLE_STONE_HAMMER.get());
            case WEAVE -> new ItemStack(ModItems.BONE_NEEDLE.get());
            case CARPENTRY -> new ItemStack(ModItems.POLISHED_STONE_AXE.get());
            case POTTERY -> new ItemStack(ModItems.SCRAPER.get());
            case FEED_TROUGH, DEPOSIT, RACK_LOAD, GATHER_FIBER, GATHER_BRANCH -> ItemStack.EMPTY;
            case NONE -> switch (this.getVariant()) {
                case VILLAGER -> new ItemStack(ModItems.HANDLE_STONE_HAMMER.get());
                case WOMAN -> new ItemStack(ModItems.BONE_NEEDLE.get());
                case ELDER -> new ItemStack(ModItems.STONE_HOE.get());
                case POTTER -> new ItemStack(ModItems.SCRAPER.get());
                default -> ItemStack.EMPTY;
            };
        };
    }

    public float getWorkToolScale() {
        return switch (this.getWorkKind()) {
            case HARVEST -> 0.7F;
            case POUND_GRAIN, GRIND -> 0.8F;
            case WEAVE -> 0.58F;
            case CARPENTRY -> 0.75F;
            case POTTERY -> 0.6F;
            case FEED_TROUGH, DEPOSIT, RACK_LOAD, GATHER_FIBER, GATHER_BRANCH -> 0.0F;
            case NONE -> switch (this.getVariant()) {
                case VILLAGER -> 0.8F;
                case WOMAN -> 0.58F;
                case ELDER -> 0.72F;
                case POTTER -> 0.6F;
                default -> 0.0F;
            };
        };
    }

    // ---------------------------------------------------------------- 工作站

    /** 各变体对应的本命工作站，没有的返回 null（族长、儿童不干粗活）。 */
    @Nullable
    public Block stationBlock() {
        return switch (this.getVariant()) {
            case VILLAGER -> ModBlocks.STONE_MORTAR.get();
            case WOMAN -> ModBlocks.LOOM.get();
            case ELDER -> ModBlocks.GRINDSTONE.get();
            case POTTER -> ModBlocks.POTTERY_WHEEL.get();
            case WARRIOR -> ModBlocks.CARPENTRY_STUMP.get();
            case CHIEF, CHILD -> null;
        };
    }

    /** 在半径内就近全扫找本命工作站（按距离取最近，跳过已被同族占的）。 */
    @Nullable
    public BlockPos findStation(Block block, int radius) {
        return this.findNearestBlock(block, radius);
    }

    /** 干活时溅出与岗位相配的粒子（陶土、谷屑、木屑、磨石粉）。 */
    public void spawnWorkParticles() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos front = this.blockPosition().relative(this.getDirection());
        switch (this.getVariant()) {
            case POTTER -> serverLevel.sendParticles(ParticleTypes.CLOUD,
                    front.getX() + 0.5D, this.getY() + 0.9D, front.getZ() + 0.5D, 2, 0.16D, 0.1D, 0.16D, 0.0D);
            case WARRIOR -> serverLevel.sendParticles(ParticleTypes.CRIT,
                    front.getX() + 0.5D, this.getY() + 0.9D, front.getZ() + 0.5D, 3, 0.2D, 0.12D, 0.2D, 0.02D);
            default -> serverLevel.sendParticles(ParticleTypes.CRIT,
                    front.getX() + 0.5D, this.getY() + 0.6D, front.getZ() + 0.5D, 2, 0.15D, 0.1D, 0.15D, 0.0D);
        }
    }

    @Override
    public void customServerAiStep() {
        super.customServerAiStep();
        boolean moving = this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5D;
        if (this.isWorking()) {
            if (moving || --this.workTicks <= 0) {
                this.setWorking(false);
            }
        }
        if (this.isWorking()) {
            // 干活时不坐着、不抱东西，免得动画/渲染打架
            this.wakeFromRest();
            this.entityData.set(DATA_CARRYING, false);
        }
    }

    // ---------------------------------------------------------------- 睡觉

    public boolean isAsleep() {
        return this.entityData.get(DATA_SLEEPING);
    }

    /** 躺下时别被其它实体推来推去（我们没用 Pose.SLEEPING，原版不会自动处理）。 */
    @Override
    public boolean isPushable() {
        return !this.isAsleep() && super.isPushable();
    }

    private void setSleeping(boolean sleeping) {
        this.entityData.set(DATA_SLEEPING, sleeping);
    }

    /**
     * 躺到草席上：草席是双格的 BedBlock，按 PART/FACING 找出头脚两格，
     * 实体站到脚格中心并躺平；动画里的 hips 已经把身体放平（头朝 +Z、脚朝 -Z），
     * 所以 yaw 取「脚→头」这个方向，让 +Z 正好对准床头。
     */
    public boolean trySleep(BlockPos bedPos) {
        BlockState state = this.level().getBlockState(bedPos);
        if (!(state.getBlock() instanceof BedBlock) || !state.hasProperty(BedBlock.PART)) {
            return false;
        }
        Direction facing = state.getValue(BedBlock.FACING);
        BlockPos head = state.getValue(BedBlock.PART) == BedPart.HEAD ? bedPos : bedPos.relative(facing);
        BlockPos foot = head.relative(facing.getOpposite());

        this.sleepBedPos = foot;
        this.setSleeping(true);
        this.setWorking(false);
        this.wakeFromRest();
        this.setTalking(false);
        this.entityData.set(DATA_CARRYING, false);
        this.entityData.set(DATA_FLEEING, false);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);

        this.snapToBed(foot, facing);

        // 注意：不要 setPose(Pose.SLEEPING)。原版渲染器一旦看到 SLEEPING 就不做 180-yaw 旋转，
        // 模型会固定在 +Z 朝向、与床成直角，看上去就成了“倒裁葱/躺在席子旁边”。躺下的姿势交给 sleep 动画。
        this.setNoGravity(true);
        this.noPhysics = true;
        return true;
    }

    /**
     * 把身体按草席摆正：脚格中心 + 半个头的偏移，高度取**席面碰撞顶**（不是床的 0.5625），
     * yaw 让动画里的 +Z（头）对准床头。每 10 tick 重算一次，所以旧存档里按床高摆位的浮空会自己落下来。
     */
    private void snapToBed(BlockPos foot, Direction facing) {
        double centerX = foot.getX() + 0.5D + facing.getStepX() * 0.5D;
        double centerZ = foot.getZ() + 0.5D + facing.getStepZ() * 0.5D;
        double matTop = this.level().getBlockState(foot).getShape(this.level(), foot).max(Direction.Axis.Y);
        // 两人共席时按实体 id 奇偶错开半个身位（±0.25 格）：不错开就是两套模型完全重叠、贴图打架
        double side = (this.getId() & 1) == 0 ? 0.25D : -0.25D;
        this.setPos(
                centerX + facing.getStepX() * 0.166D - facing.getStepZ() * side,
                foot.getY() + matTop,
                centerZ + facing.getStepZ() * 0.166D + facing.getStepX() * side);

        // 让动画里的 +Z（头）朝着床头那一侧、脚朝门口：模型 +Z 与 facing 同向时是脚朝墙，
        // 所以要 +90（等于在原基础上翻 180°）。主人反馈「脚朝着墙」，就是这个方向。
        float yaw = Mth.wrapDegrees((float) (Mth.atan2(facing.getStepZ(), facing.getStepX()) * (180.0D / Math.PI)) + 90.0F);
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.setYHeadRot(yaw);
        this.yHeadRotO = yaw;
        this.setYBodyRot(yaw);
    }

    /** 顶着细木柱、墙角这种细碰撞箱时的自救：连着卡住就换目标，别一直往前推。 */
    private int stuckTicks;
    private double stuckAnchorX;
    private double stuckAnchorZ;


    /**
     * 细木柱这类方块碰撞箱只有几像素，寻路又会绕着走，村民有时会卡在它边上一直推。
     * 这里做个体力活：一秒看一次水平位移，两秒没挪动就放弃当前目标、换一个方向。
     */
    private void escapeStuck() {
        if (this.isAsleep() || this.getNavigation().isDone()) {
            this.stuckTicks = 0;
            this.stuckAnchorX = this.getX();
            this.stuckAnchorZ = this.getZ();
            return;
        }
        if (this.tickCount % 20 != 0) {
            return;
        }
        double moved = Math.abs(this.getX() - this.stuckAnchorX) + Math.abs(this.getZ() - this.stuckAnchorZ);
        if (moved < 0.15D) {
            this.stuckTicks++;
        } else {
            this.stuckTicks = 0;
        }
        this.stuckAnchorX = this.getX();
        this.stuckAnchorZ = this.getZ();
        if (this.stuckTicks >= 2) {
            this.stuckTicks = 0;
            this.getNavigation().stop();
            this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
            // 挣脱目标只放在自己身边 2~4 格内，且必须是敞开的落脚格：
            // 以前绕回 home 附近随机 ±5 格，会把村民从柱子夹出的死胡同里拉出来又送回另一条死胡同，
            // 看起来就是在两根细木柱之间来回走。导航一停，当前移动类 goal 下一 tick 会自己重新寻路。
            BlockPos self = this.blockPosition();
            for (int i = 0; i < 12; i++) {
                int dx = this.getRandom().nextInt(7) - 3;
                int dz = this.getRandom().nextInt(7) - 3;
                if (dx == 0 && dz == 0) {
                    continue;
                }
                for (int dy = 1; dy >= -1; dy--) {
                    BlockPos p = self.offset(dx, dy, dz);
                    if (this.isRoomySpot(p)) {
                        this.getNavigation().moveTo(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, 0.6D);
                        return;
                    }
                }
            }
        }
    }

    /**
     * 敞开的落脚格：本格和头顶是空气、脚下是实心，四个水平方向至少有两个敞开，
     * 且不能被两根细木柱夹在中间。用来过滤柱间单格死胡同（高台屋门廊、深坑屋火塘四周），
     * 村民把这种格子当落脚点时会顶到柱子上，到了又只能原路折返，看起来就在两根柱子之间来回走。
     * 只用于挑选「停靠/游荡」目标；寻路本身仍然可以穿过这类格子。
     */
    private boolean isRoomySpot(BlockPos p) {
        if (!this.level().isEmptyBlock(p) || !this.level().isEmptyBlock(p.above())) {
            return false;
        }
        if (!this.level().getBlockState(p.below()).isFaceSturdy(this.level(), p.below(), Direction.UP)) {
            return false;
        }
        int open = 0;
        int pillars = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos side = p.relative(direction);
            if (this.level().isEmptyBlock(side) && this.level().isEmptyBlock(side.above())) {
                open++;
            }
            if (this.level().getBlockState(side).getBlock() instanceof TimberPillarBlock) {
                pillars++;
            }
        }
        return open >= 2 && pillars < 2;
    }

    /** 冷群系（针叶林/雪原一类）：正午会去火边烤火而不是干坐着。 */
    public boolean isColdBiome() {
        return this.level().getBiome(this.blockPosition()).value().getBaseTemperature() < 0.3F;
    }

    /** 热群系（沙漠/热带草原一类）：正午会找树荫扇风。 */
    public boolean isHotBiome() {
        return this.level().getBiome(this.blockPosition()).value().getBaseTemperature() >= 0.9F;
    }

    /** 这一格是不是燃着的火源：本模组火塘、原版营火、普通火焰都算。 */
    private boolean isLitFire(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        if (state.is(ModBlocks.FIRE_PIT_BLOCK.get())) {
            return state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
        }
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) {
            return state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
        }
        return state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE);
    }

    /** 附近最近的燃着火源；没有返回 null。 */
    @Nullable
    public BlockPos findLitFire(int radius) {
        BlockPos center = this.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                center.offset(-radius, -3, -radius), center.offset(radius, 2, radius))) {
            if (!this.isLitFire(p)) {
                continue;
            }
            double dist = p.distSqr(center);
            if (dist < bestDist) {
                bestDist = dist;
                best = p.immutable();
            }
        }
        return best;
    }

    /**
     * 家屋里或附近最近的火塘格（不管点没点着）。村民傍晚要自己把家里的火塘点起来——
     * 老存档里已经生成的村子、被玩家浇灭的火塘都靠这一步复燃。
     */
    @Nullable
    public BlockPos findHomeFirePit() {
        BlockPos home = this.getHomePos();
        if (home == null) {
            return null;
        }
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                home.offset(-8, -3, -8), home.offset(8, 3, 8))) {
            if (!this.level().getBlockState(p).is(ModBlocks.FIRE_PIT_BLOCK.get())) {
                continue;
            }
            double dist = p.distSqr(home);
            if (dist < bestDist) {
                bestDist = dist;
                best = p.immutable();
            }
        }
        return best;
    }

    /** 把火塘点着：补满干柴、置 LIT/HAS_FUEL，并标成长明的村落火塘。 */
    public void lightFirePit(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        if (!state.is(ModBlocks.FIRE_PIT_BLOCK.get())) {
            return;
        }
        if (this.level().getBlockEntity(pos) instanceof FirePitBlockEntity firePit) {
            firePit.setVillageHearth(true);
        }
        this.level().setBlock(pos, state.setValue(FirePitBlock.LIT, Boolean.TRUE)
                .setValue(FirePitBlock.HAS_FUEL, Boolean.TRUE), 3);
        this.level().playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.6F, 1.0F);
    }

    /** 火源四邻里能坐下的空地（要够宽敞、不能被柱子夹着）。 */
    @Nullable
    public BlockPos fireSeatNear(BlockPos fire) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = fire.relative(d);
            if (!this.isRoomySpot(p)) {
                continue;
            }
            double dist = this.horizontalDistSqr(p);
            if (dist < bestDist) {
                bestDist = dist;
                best = p.immutable();
            }
        }
        return best;
    }

    /** 附近的树荫落脚格：头顶看不见天，且上方 2~9 格有树叶或原木（排除屋内）。 */
    @Nullable
    public BlockPos findShadeSpot(int radius) {
        BlockPos center = this.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(
                center.offset(-radius, -2, -radius), center.offset(radius, 2, radius))) {
            if (!this.isRoomySpot(p) || this.level().canSeeSky(p.above())) {
                continue;
            }
            boolean canopy = false;
            for (int dy = 2; dy <= 9; dy++) {
                BlockState above = this.level().getBlockState(p.above(dy));
                if (above.is(BlockTags.LEAVES) || above.is(BlockTags.LOGS)) {
                    canopy = true;
                    break;
                }
            }
            if (!canopy) {
                continue;
            }
            double dist = p.distSqr(center);
            if (dist < bestDist) {
                bestDist = dist;
                best = p.immutable();
            }
        }
        return best;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            this.refreshPhase();
            this.updateDucking();
            this.updateCurtain();
            this.escapeStuck();
            if (this.talkTicks > 0 && --this.talkTicks <= 0) {
                this.entityData.set(DATA_TALKING, false);
            }
            if (this.greetCooldown > 0) {
                this.greetCooldown--;
            }
            if (this.getHurtTicks() > 0) {
                this.entityData.set(DATA_HURT_TICKS, this.getHurtTicks() - 1);
            }
            if (this.getGreetTicks() > 0) {
                this.entityData.set(DATA_GREET_TICKS, this.getGreetTicks() - 1);
            }
            // 走动起来就自动起身，别一边走一边坐着
            boolean movingNow = this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4D;
            if (movingNow && (this.isSitting() || this.isEating() || this.getPlayAction() != 0)) {
                this.wakeFromRest();
            }
            if (this.isCarrying() && (this.isWorking() || this.isAsleep())) {
                this.entityData.set(DATA_CARRYING, false);
            }
            this.updateStare();
            this.updateSocial();
            if (this.getStrikeTicks() > 0) {
                this.entityData.set(DATA_STRIKE_TICKS, this.getStrikeTicks() - 1);
            }
            if (this.strikeHitTicks > 0 && --this.strikeHitTicks == 0) {
                Entity target = this.pendingStrikeTarget;
                this.pendingStrikeTarget = null;
                if (target != null && target.isAlive()
                        && this.distanceToSqr(target) <= this.strikeReachSqr(target) + STRIKE_HIT_SLACK_SQR) {
                    boolean hit = super.doHurtTarget(target);
                    if (hit && target instanceof LivingEntity living) {
                        this.applyStrikeKnockback(living);
                    }
                }
            }
        }
        if (this.level().isClientSide || !this.isAsleep()) {
            return;
        }
        if (this.tickCount % 10 == 0) {
            BlockPos foot = this.sleepBedPos;
            BlockState state = foot == null ? null : this.level().getBlockState(foot);
            if (state == null || !(state.getBlock() instanceof BedBlock) || !state.hasProperty(BedBlock.PART)) {
                this.wakeUp();
            } else {
                this.snapToBed(foot, state.getValue(BedBlock.FACING));
            }
        }
    }

    /**
     * 玩家一直盯着看（连续约 6 秒）就停下转身应一声；平时回看玩家交给 LookAtFolkGoal。
     * 只在服务端调用。
     */
    private void updateStare() {
        Player player = this.level().getNearestPlayer(this, 8.0D);
        boolean stared = false;
        if (player != null && !player.isSpectator() && !player.isInvisible()
                && !this.isAsleep() && !this.isDucking()) {
            Vec3 toMe = this.position().add(0.0D, this.getBbHeight() * 0.65D, 0.0D)
                    .subtract(player.getEyePosition());
            if (toMe.lengthSqr() > 0.01D && toMe.normalize().dot(player.getViewVector(1.0F)) > 0.95D
                    && this.distanceToSqr(player) < 64.0D && player.hasLineOfSight(this)) {
                stared = true;
            }
        }
        if (!stared) {
            this.stareTicks = 0;
            return;
        }
        if (++this.stareTicks >= 120 && this.greetCooldown <= 0 && !this.isTalking()) {
            this.stareTicks = 0;
            this.greetCooldown = 400;
            // 被直勾勾盯久了会不自在：记一笔小仇
            this.addAffinity(player, -6);
            this.faceTowards(player.blockPosition());
            this.startTalking(22);
            this.makeVoice(0.7F, 0.96F + this.random.nextFloat() * 0.08F);
        }
    }

    /**
     * 招呼与回避：熟人（或健谈的村民）看到玩家走近会主动应一声；胆小的人被陌生人凑近会挪开两步；
     * 记了仇（好感 ≤ -20）的玩家靠近时，没拿家伙的村民会主动躲开。只在服务端调用。
     */
    private void updateSocial() {
        if (this.avoidCooldown > 0) {
            this.avoidCooldown--;
        }
        if (this.isAsleep() || this.isDucking() || this.isArmed() || this.getTarget() != null) {
            return;
        }
        Personality personality = this.getPersonality();
        if (this.greetCooldown <= 0 && !this.isTalking() && !this.isWorking()
                && !this.isSitting() && !this.isEating() && !this.level().isRaining()) {
            Player player = this.level().getNearestPlayer(this, 6.0D);
            if (player != null && !player.isSpectator() && !player.isInvisible()
                    && this.hasLineOfSight(player)) {
                int affinity = this.getAffinity(player.getUUID());
                double distSqr = this.distanceToSqr(player);
                boolean friendly = personality == Personality.TALKATIVE ? affinity >= 0 : affinity >= 25;
                double reach = personality == Personality.TALKATIVE ? 3.2D : 3.6D;
                if (friendly && distSqr <= reach * reach) {
                    this.faceTowards(player.blockPosition());
                    this.startTalking(20 + this.random.nextInt(10));
                    this.greetCooldown = 220 + this.random.nextInt(180);
                    this.makeVoice(0.55F, 0.98F + this.random.nextFloat() * 0.08F);
                    this.addAffinity(player, 2);
                    return;
                }
                if (personality == Personality.TIMID && affinity > -20
                        && distSqr <= 2.2D * 2.2D && !player.isShiftKeyDown()) {
                    if (this.stepAwayFrom(player, 3.0D, 0.75D)) {
                        this.faceTowards(player.blockPosition());
                        this.makeVoice(0.4F, 1.02F + this.random.nextFloat() * 0.08F);
                        this.greetCooldown = 50 + this.random.nextInt(50);
                    }
                    return;
                }
            }
        }
        if (!this.isTalking() && !this.isWorking() && !this.isSitting() && !this.isEating()
                && this.avoidCooldown <= 0) {
            Player disliked = this.level().getNearestPlayer(this, 4.5D);
            if (disliked != null && !disliked.isSpectator()
                    && this.getAffinity(disliked.getUUID()) <= -20) {
                if (this.stepAwayFrom(disliked, 4.0D, 0.8D)) {
                    this.avoidCooldown = 70 + this.random.nextInt(40);
                }
            }
        }
    }

    /** 往远离某人的方向挪出去几步；挪成功返回 true。 */
    private boolean stepAwayFrom(Entity from, double distance, double speed) {
        double dx = this.getX() - from.getX();
        double dz = this.getZ() - from.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-3D) {
            return false;
        }
        dx /= len;
        dz /= len;
        for (int attempt = 0; attempt < 3; attempt++) {
            double step = distance + attempt;
            if (this.getNavigation().moveTo(this.getX() + dx * step, this.getY(),
                    this.getZ() + dz * step, speed * this.speedFactor())) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- 低顶弯腰、掀草帘

    /** 草屋顶离地常常只有 1.5 格：头顶被挡就弯腰，走出去再站直。 */
    private void updateDucking() {
        AABB box = this.getBoundingBox();
        EntityDimensions base = super.getDimensions(this.getPose());
        AABB standing = new AABB(box.minX, box.minY, box.minZ, box.maxX, box.minY + base.height, box.maxZ)
                .deflate(0.02D, 0.0D, 0.02D);
        boolean blocked = !this.level().noCollision(this, standing);
        this.setDucking(blocked && !this.isAsleep() && !this.isInWater());
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions base = super.getDimensions(pose);
        // 寻路身高固定压到 1.3 格：草屋顶离地常只有 1.5 格，按 1.75 算节点高度，寻路会直接
        // 判定“过不去”，村民永远不进屋。真站不直时 updateDucking 会播蹲行，观感仍是低着走。
        return base.height > 1.3F ? EntityDimensions.scalable(base.width, 1.3F) : base;
    }

    public boolean isDucking() {
        return this.entityData.get(DATA_DUCKING);
    }

    private void setDucking(boolean ducking) {
        if (this.entityData.get(DATA_DUCKING) == ducking) {
            return;
        }
        this.entityData.set(DATA_DUCKING, ducking);
        this.refreshDimensions();
    }

    /** 走近关着的草席帘子就掀开，约 3 秒后没人经过再放下。 */
    private void updateCurtain() {
        if (this.openCurtain != null && --this.openCurtainTicks <= 0) {
            // 人还在帘子里（或刚挤进去）就先别放，过一会儿再试，别把帘子永久掀着
            this.openCurtainTicks = this.closeCurtain(this.openCurtain) ? 0 : 20;
        }
        Vec3 motion = this.getDeltaMovement();
        if (motion.horizontalDistanceSqr() < 1.0E-4D) {
            return;
        }
        BlockPos ahead = this.blockPosition().offset(Mth.floor(motion.x * 2.0D), 0, Mth.floor(motion.z * 2.0D));
        if (!this.tryOpenCurtain(ahead)) {
            this.tryOpenCurtain(this.blockPosition());
        }
    }

    private boolean tryOpenCurtain(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        if (state.getBlock() instanceof StrawCurtainBlock && !state.getValue(StrawCurtainBlock.OPEN)) {
            this.level().setBlock(pos, state.setValue(StrawCurtainBlock.OPEN, true), Block.UPDATE_ALL);
            this.openCurtain = pos.immutable();
            this.openCurtainTicks = 60;
            return true;
        }
        return false;
    }

    /** @return true 表示帘子已经放下了（或本来就不归它管），false 表示还有人卡在里面、下次再试 */
    private boolean closeCurtain(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        if (!(state.getBlock() instanceof StrawCurtainBlock) || !state.getValue(StrawCurtainBlock.OPEN)) {
            this.openCurtain = null;
            return true;
        }
        boolean occupied = !this.level().getEntitiesOfClass(LivingEntity.class, new AABB(pos), e -> e != this).isEmpty();
        if (occupied) {
            return false;
        }
        this.level().setBlock(pos, state.setValue(StrawCurtainBlock.OPEN, false), Block.UPDATE_ALL);
        this.openCurtain = null;
        return true;
    }

    /** 起身：还原姿势与重力，并挪到床边一格空地（否则会站回床里）。 */
    public void wakeUp() {
        if (!this.isAsleep()) {
            return;
        }
        this.setSleeping(false);
        this.setPose(Pose.STANDING);
        this.setNoGravity(false);
        this.noPhysics = false;
        BlockPos foot = this.sleepBedPos != null ? this.sleepBedPos : this.blockPosition();
        this.sleepBedPos = null;

        BlockPos target = foot;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = foot.relative(d);
            if (this.level().isEmptyBlock(p) && this.level().isEmptyBlock(p.above())) {
                target = p;
                break;
            }
        }
        this.moveTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, this.getYRot(), this.getXRot());
    }

    // ---------------------------------------------------------------- 动画

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<XiaVillagerEntity> main = new AnimationController<>(this, "main", 5, this::mainController);
        // 抡武器由 mainController 按同步字段 DATA_STRIKE_TICKS 播（predicate 驱动，跟 work/sleep 一路）；
        // 不用 triggerAnim：那条路子在本项目里只用于方块实体，实体上的表现不保证。
        // 儿童腿短：同一套 walk/idle 快放 1.45 倍，看起来是小碎步
        // 逃跑时（躲怪回家）脚步再放快 1.3 倍，看着慌
        main.setAnimationSpeedHandler(entity -> {
            double base = entity.getVariant() == XiaVillagerVariant.CHILD ? 1.45D : 1.0D;
            return entity.isFleeing() ? base * 1.3D : base;
        });
        controllers.add(main);
    }

    private PlayState mainController(AnimationState<XiaVillagerEntity> state) {
        if (this.getHurtTicks() > 0) {
            return state.setAndContinue(HURT);
        }
        if (this.getStrikeTicks() > 0) {
            return state.setAndContinue(STRIKE);
        }
        if (this.isAsleep()) {
            return state.setAndContinue(SLEEP);
        }
        if (this.isDucking()) {
            return state.setAndContinue(DUCK);
        }
        if (state.isMoving()) {
            return state.setAndContinue(this.walkAnimation());
        }
        if (this.isSitting()) {
            if (this.isEating()) {
                return state.setAndContinue(EAT);
            }
            if (this.isWarming()) {
                return state.setAndContinue(WARM);
            }
            if (this.isFanning()) {
                return state.setAndContinue(FAN);
            }
            return state.setAndContinue(SIT);
        }
        // 小孩站定玩耍：蹲地画圈 / 拍手跳舞（走动时走 walk_child，不在这两支里）
        if (this.getPlayAction() == 1) {
            return state.setAndContinue(PLAY_SQUAT);
        }
        if (this.getPlayAction() == 2) {
            return state.setAndContinue(PLAY_DANCE);
        }
        if (this.getGreetTicks() > 0) {
            return state.setAndContinue(GREET);
        }
        if (this.isTalking()) {
            return state.setAndContinue(TALK);
        }
        if (this.isWorking()) {
            return state.setAndContinue(WORK);
        }
        // 带家伙的（族长/武士）站定时只走站岗待机：idle2 里有抬手挠脸，手里握着棍子再挠头很出戏
        if (this.isArmed()) {
            return state.setAndContinue(IDLE_WARRIOR);
        }
        return state.setAndContinue(this.idleAnimation());
    }

    /** 按变体挑走路动画；抱着东西一律走 carry（两臂端在腹前）。 */
    private RawAnimation walkAnimation() {
        if (this.isCarrying()) {
            return CARRY;
        }
        switch (this.getVariant()) {
            case ELDER:
                return WALK_ELDER;
            case CHILD:
                return WALK_CHILD;
            case WARRIOR:
            case CHIEF:
                return WALK_WARRIOR;
            default:
                return WALK;
        }
    }

    /** 按变体挑第二套站姿，每 400 tick 与基础 idle 轮换，不同村民错开相位。 */
    private RawAnimation idleAnimation() {
        boolean second = ((this.tickCount / 400 + this.getId()) & 1) != 0;
        if (!second) {
            return IDLE;
        }
        switch (this.getVariant()) {
            case ELDER:
                return IDLE_ELDER;
            case WOMAN:
                return IDLE_WOMAN;
            case POTTER:
                return IDLE_POTTER;
            case CHILD:
                return IDLE_CHILD;
            default:
                return IDLE2;
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animatableCache;
    }

    // ---------------------------------------------------------------- 存档与生成

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        // 结构里刷出来的村民可以被 NBT 指定外观；刷怪蛋 / 自然生成按权重抽
        boolean variantPinned = dataTag != null && dataTag.contains("Variant");
        if (!variantPinned && this.getType() != ModEntities.XIA_VILLAGER_CHILD.get()) {
            this.setVariant(XiaVillagerVariant.randomAdult(level.getRandom()));
        }
        if (!this.hasCustomName()) {
            this.applyVillagerName(this.rollName(level.getRandom()));
        } else {
            this.setCustomNameVisible(true);
        }
        if (this.personality == null) {
            this.personality = rollPersonality(level.getRandom(), this.getVariant());
        }
        return super.finalizeSpawn(level, difficulty, reason, spawnData, dataTag);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", this.getVariant().ordinal());
        tag.putInt("WorkTicks", this.workTicks);
        if (this.homePos != null) {
            tag.putLong("Home", this.homePos.asLong());
        }
        if (this.claimedStation != null) {
            tag.putLong("Station", this.claimedStation.asLong());
        }
        if (this.doorOutside != null) {
            tag.putLong("Door", this.doorOutside.asLong());
        }
        if (this.villageCore != null) {
            tag.putLong("VillageCore", this.villageCore.asLong());
        }
        if (!this.carried.isEmpty()) {
            ListTag carriedTag = new ListTag();
            for (ItemStack stack : this.carried) {
                if (!stack.isEmpty()) {
                    carriedTag.add(stack.save(new CompoundTag()));
                }
            }
            tag.put("Carried", carriedTag);
        }
        if (this.isAsleep() && this.sleepBedPos != null) {
            tag.putLong("Sleep", this.sleepBedPos.asLong());
        }
        tag.putInt("Personality", this.getPersonality().ordinal());
        if (this.hasCustomName()) {
            tag.putString("VillagerName", this.getVillagerName());
        }
        if (!this.relations.isEmpty()) {
            ListTag relationsTag = new ListTag();
            for (Map.Entry<UUID, Integer> entry : this.relations.entrySet()) {
                CompoundTag rel = new CompoundTag();
                rel.putUUID("Id", entry.getKey());
                rel.putInt("Aff", entry.getValue());
                relationsTag.add(rel);
            }
            tag.put("Relations", relationsTag);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Variant")) {
            this.setVariant(XiaVillagerVariant.byOrdinal(tag.getInt("Variant")));
        }
        this.workTicks = tag.getInt("WorkTicks");
        if (tag.contains("Home")) {
            this.homePos = BlockPos.of(tag.getLong("Home"));
        }
        if (tag.contains("Station")) {
            this.claimedStation = BlockPos.of(tag.getLong("Station"));
        }
        if (tag.contains("Door")) {
            // 存过就用存的；之后每 100 tick 还会按席子重算一次，被堆就换到旁边空地
            this.doorOutside = BlockPos.of(tag.getLong("Door"));
            this.doorOutsideRefreshed = this.tickCount;
        }
        this.villageCore = tag.contains("VillageCore") ? BlockPos.of(tag.getLong("VillageCore")) : null;
        this.carried.clear();
        if (tag.contains("Carried", 9)) {
            ListTag carriedTag = tag.getList("Carried", 10);
            for (int i = 0; i < carriedTag.size() && this.carried.size() < MAX_CARRIED_STACKS; i++) {
                ItemStack stack = ItemStack.of(carriedTag.getCompound(i));
                if (!stack.isEmpty()) {
                    this.carried.add(stack);
                }
            }
        }
        this.syncCarried();
        if (tag.contains("Sleep")) {
            this.sleepBedPos = BlockPos.of(tag.getLong("Sleep"));
            this.setSleeping(true);
            this.setNoGravity(true);
            this.noPhysics = true;
        }
        if (tag.contains("VillagerName")) {
            this.applyVillagerName(tag.getString("VillagerName"));
        } else if (this.hasCustomName()) {
            this.setCustomNameVisible(true);
        } else {
            // 老存档里的村民第一次读档：补一个名字
            this.applyVillagerName(this.rollName(this.random));
        }
        if (tag.contains("Personality")) {
            this.personality = Personality.byOrdinal(tag.getInt("Personality"));
        } else {
            this.personality = rollPersonality(this.random, this.getVariant());
        }
        this.relations.clear();
        if (tag.contains("Relations", 10)) {
            ListTag relationsTag = tag.getList("Relations", 10);
            for (int i = 0; i < relationsTag.size(); i++) {
                CompoundTag rel = relationsTag.getCompound(i);
                if (rel.hasUUID("Id")) {
                    this.putAffinity(rel.getUUID("Id"), rel.getInt("Aff"));
                }
            }
        }
    }

    // ---------------------------------------------------------------- 声音

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.villagerAmbient(this.getVariant());
    }

    @Override
    public int getAmbientSoundInterval() {
        // 闲聊别太密：几个人站一起才不会叠成一屋子人声；健谈的略密一点
        int base = this.getPersonality() == Personality.TALKATIVE ? 110 : 160;
        return base + this.random.nextInt(240);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.villagerHurt(this.getVariant());
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.villagerDeath(this.getVariant());
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    /** 玩家右键打招呼：转过来抬手应一句；正在干活就先放下手里的活。 */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || this.isAsleep()) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide) {
            int before = this.getAffinity(player.getUUID());
            if (this.isWorking()) {
                this.workTicks = 0;
                this.setWorking(false);
            }
            this.wakeFromRest();
            if (before <= -20) {
                // 记仇的人不爱搭理：别过脸去，只淡淡应一声
                this.faceTowards(player.blockPosition());
                float away = this.getYRot() + 180.0F;
                this.setYRot(away);
                this.yBodyRot = away;
                this.yBodyRotO = away;
                this.yHeadRot = away;
                this.yHeadRotO = away;
                this.greetCooldown = 100;
                this.avoidCooldown = 60;
                this.makeVoice(0.4F, 0.85F);
                this.addAffinity(player, 4);
            } else {
                this.faceTowards(player.blockPosition());
                this.entityData.set(DATA_GREET_TICKS, GREET_TICKS);
                this.startTalking(38);
                this.greetCooldown = 80;
                this.makeVoice(0.8F, 0.96F + this.random.nextFloat() * 0.1F);
                this.addAffinity(player, 8);
            }
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    /** 自己动手也要有动画：战士迎上去打怪时不能只是平移过去。
     *  <p>带家伙的人不在这里瞬间结算：先起手抡棍，{@link #STRIKE_HIT_DELAY} tick 后棍头挥到位
     *  才在 {@link #tick()} 里真正扣血；距离也按棍长放宽到 {@link #ARMED_ATTACK_REACH} 格。 */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (!this.level().isClientSide && this.isArmed()) {
            this.startStrike();
            this.pendingStrikeTarget = target;
            this.strikeHitTicks = STRIKE_HIT_DELAY;
            return true;
        }
        return super.doHurtTarget(target);
    }

    /** 棍长够得到的距离（格²，中心到中心）。 */
    private double strikeReachSqr(Entity target) {
        double reach = ARMED_ATTACK_REACH + target.getBbWidth() * 0.5D;
        return reach * reach;
    }

    /** 棍头打实了才把人朝远离自己的方向掀出去：方向按击中那一刻两者的连线算，不从起手时算。 */
    private void applyStrikeKnockback(LivingEntity target) {
        double dx = this.getX() - target.getX();
        double dz = this.getZ() - target.getZ();
        if (dx * dx + dz * dz < 1.0E-4D) {
            Vec3 look = this.getLookAngle();
            dx = -look.x;
            dz = -look.z;
        }
        target.knockback(STRIKE_KNOCKBACK, dx, dz);
    }

    /** 开始抡一下：写同步字段，mainController 据此盖掉走路/干活动画。 */
    private void startStrike() {
        if (this.level().isClientSide || !this.isArmed()) {
            return;
        }
        this.entityData.set(DATA_STRIKE_TICKS, STRIKE_TICKS);
    }

    public int getStrikeTicks() {
        return this.entityData.get(DATA_STRIKE_TICKS);
    }

    /** 被打了就转身抡一下手里的戈/杖，让族长与武士看着有威慑力。 */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && this.isAsleep()) {
            this.wakeUp();
        }
        if (hurt && this.isWorking()) {
            // 被打断先把手里的事停下，别一边挨打一边砸
            this.workTicks = 0;
            this.setWorking(false);
        }
        if (hurt) {
            this.setTalking(false);
            this.wakeFromRest();
            this.entityData.set(DATA_GREET_TICKS, 0);
            if (!this.level().isClientSide) {
                this.entityData.set(DATA_HURT_TICKS, HURT_TICKS);
            }
        }
        if (hurt && source.getEntity() instanceof Player attacker) {
            this.addAffinity(attacker, -30);
        }
        if (hurt && this.isArmed() && source.getEntity() instanceof LivingEntity attacker) {
            this.getLookControl().setLookAt(attacker, 40.0F, 40.0F);
            this.startStrike();
        }
        return hurt;
    }

    /** 按作息段把人送到该去的格子：黎明在自家门口，上午下午回工位，日中去屋里停着。
     *  <p>只负责「走过去、站定」，具体动作交给 {@link WorkAtStationGoal} / {@link HomeGoal}；
     *  走到 2 格内就放手，把 MOVE 旗让给别的 goal，所以不会一路顶着别人走。 */
    /**
     * 发现附近有怪就报警往屋里跑（白天也会跑，夜里跑回席子躺下）；战士不躲（他有家伙，迎上去）。
     * <p>优先级 2：必须严格高于作息与回家，否则同优先级的 goal 顶不掉已经在跑的 MOVE，
     * 怪都进院了还会在原地按作息走。
     */
    static class FleeHomeGoal extends Goal {

        /** 12 格内出现怪物就报警往屋里跑。 */
        private static final double DANGER_RANGE = 12.0D;
        /** 抱头跑比平时快（平时走路 0.55）。 */
        private static final double FLEE_SPEED = 0.75D;

        private final XiaVillagerEntity villager;
        @Nullable
        private BlockPos home;
        private int cooldown;

        FleeHomeGoal(XiaVillagerEntity villager) {
            this.villager = villager;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            // 带家伙的（武士、族长）不躲，直接迎上去；其他人抱头往屋里跑
            if (this.villager.isArmed() || this.villager.isAsleep()) {
                return false;
            }
            if (--this.cooldown > 0) {
                return false;
            }
            this.cooldown = 20;
            if (!this.threatNearby()) {
                return false;
            }
            if (this.villager.getHomePos() == null) {
                if (!this.villager.claimNearbyHome()) {
                    this.villager.claimAnyHome(20);
                }
            }
            this.home = this.villager.getHomePos();
            return this.home != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.home != null && !this.villager.isAsleep() && this.threatNearby();
        }

        @Override
        public void start() {
            this.cooldown = 0;
            this.villager.wakeFromRest();
            this.villager.setTalking(false);
            this.villager.entityData.set(DATA_CARRYING, false);
            this.villager.entityData.set(DATA_FLEEING, true);
            //  alarmed 喊一嗓子，让玩家也知道出事了
            this.villager.makeVoice(0.8F, 1.15F + this.villager.random.nextFloat() * 0.1F);
            Monster threat = this.nearestThreat();
            if (threat != null) {
                this.villager.faceTowards(threat.blockPosition());
            }
        }

        @Override
        public void tick() {
            BlockPos home = this.home;
            if (home == null) {
                return;
            }
            BlockPos stand = this.villager.standNear(home);
            if (this.villager.horizontalDistSqr(stand) < 1.7D) {
                this.villager.getNavigation().stop();
                if (this.villager.getPhase() == Phase.NIGHT) {
                    this.villager.faceTowards(home);
                    this.villager.trySleep(home);
                } else {
                    Monster threat = this.nearestThreat();
                    if (threat != null) {
                        this.villager.getLookControl().setLookAt(threat, 50.0F, 50.0F);
                    }
                }
                return;
            }
            Monster threat = this.nearestThreat();
            if (threat != null) {
                this.villager.getLookControl().setLookAt(threat, 50.0F, 50.0F);
            }
            if (this.villager.getNavigation().isDone()) {
                this.villager.getNavigation().moveTo(
                        stand.getX() + 0.5D, stand.getY(), stand.getZ() + 0.5D,
                        FLEE_SPEED * this.villager.speedFactor());
            }
        }

        @Override
        public void stop() {
            this.villager.getNavigation().stop();
            this.villager.entityData.set(DATA_FLEEING, false);
            this.home = null;
            // 故意不 wakeUp：跑到席上躺下之后由这个 goal 放手，别把人从席子上叫起来
        }

        private boolean threatNearby() {
            return this.nearestThreat() != null;
        }

        @Nullable
        private Monster nearestThreat() {
            // 胆小的人警觉半径更大，远远看见怪就往屋里跑
            double range = this.villager.getPersonality() == Personality.TIMID
                    ? DANGER_RANGE * 1.35D : DANGER_RANGE;
            AABB box = this.villager.getBoundingBox().inflate(range);
            Monster best = null;
            double bestDist = Double.MAX_VALUE;
            for (Monster monster : this.villager.level().getEntitiesOfClass(
                    Monster.class, box, monster -> monster.isAlive() && !monster.isSpectator())) {
                double dist = this.villager.distanceToSqr(monster);
                if (dist < bestDist) {
                    bestDist = dist;
                    best = monster;
                }
            }
            return best;
        }
    }

    static class ScheduleGoal extends Goal {

        private final XiaVillagerEntity villager;
        private BlockPos target;
        private int attempts;
        /** 走不过去就歇一会儿，免得在原地反复申请同一条走不通的路。 */
        private int giveUpTicks;

        ScheduleGoal(XiaVillagerEntity villager) {
            this.villager = villager;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.giveUpTicks > 0) {
                this.giveUpTicks--;
                return false;
            }
            if (this.villager.isAsleep() || this.villager.isWorking()) {
                return false;
            }
            if (this.villager.isTalking() || this.villager.isSitting() || this.villager.isEating()) {
                return false;
            }
            Phase phase = this.villager.getPhase();
            if (phase == Phase.EVENING || phase == Phase.NIGHT) {
                return false;   // 回家交给 HomeGoal（先到门口再进屋）
            }
            if (phase == Phase.DAWN && this.villager.getPhaseTicks() < this.villager.dawnDelay()) {
                return false;   // 刚起，先在席上缓 20~60 tick
            }
            BlockPos dest = this.villager.destinationFor(phase);
            if (dest == null || this.villager.horizontalDistSqr(dest) < 4.0D) {
                return false;
            }
            this.target = dest;
            return true;
        }

        @Override
        public void start() {
            this.attempts = 0;
            this.villager.wakeFromRest();
            Phase phase = this.villager.getPhase();
            // 出门上工带料、下午下工带成品回去：身上抱着东西走
            boolean workTrip = (phase == Phase.MORNING || phase == Phase.AFTERNOON)
                    && this.target != null && this.target.equals(this.villager.getClaimedStation());
            this.villager.entityData.set(DATA_CARRYING, workTrip && !this.villager.isArmed());
            this.villager.faceTowards(this.target);
        }

        @Override
        public boolean canContinueToUse() {
            Phase phase = this.villager.getPhase();
            // 天黑了就把路让给 FleeHomeGoal / HomeGoal：目标还在下午的工位就别硬走完了
            return this.target != null && !this.villager.isAsleep()
                    && !this.villager.isTalking() && !this.villager.isSitting() && !this.villager.isEating()
                    && phase != Phase.EVENING && phase != Phase.NIGHT;
        }

        @Override
        public void tick() {
            BlockPos dest = this.target;
            if (dest == null) {
                return;
            }
            if (this.villager.horizontalDistSqr(dest) < 4.0D) {
                this.villager.getNavigation().stop();
                this.villager.entityData.set(DATA_CARRYING, false);
                this.target = null;
                return;
            }
            boolean walking = this.villager.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5D;
            if (this.villager.tickMovementPause(walking)) {
                this.villager.getNavigation().stop();
                return;
            }
            if (!this.villager.getNavigation().isDone()) {
                return;
            }
            if (++this.attempts > 6) {
                this.target = null;
                this.giveUpTicks = 100 + this.villager.random.nextInt(100);
                return;
            }
            this.villager.getNavigation().moveTo(
                    dest.getX() + 0.5D, dest.getY(), dest.getZ() + 0.5D,
                    0.55D * this.villager.speedFactor());
        }

        @Override
        public void stop() {
            this.villager.entityData.set(DATA_CARRYING, false);
            this.target = null;
            this.villager.getNavigation().stop();
        }
    }

    /** 傍晚/夜里回家：先走到自家门口、停 2 秒，再进屋；到入夜才躺到席上。 */
    static class HomeGoal extends Goal {

        /** 0 = 去门口，1 = 在门口停 2 秒，2 = 进屋待着/躺席。 */
        private static final int STAGE_DOOR = 0;
        private static final int STAGE_WAIT = 1;
        private static final int STAGE_ENTER = 2;

        private final XiaVillagerEntity villager;
        private int stage;
        private int waitTicks;
        private int patience;
        private int cooldown;

        HomeGoal(XiaVillagerEntity villager) {
            this.villager = villager;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.villager.isWorking() || this.villager.isAsleep()) {
                return false;
            }
            if (this.villager.isTalking()) {
                return false;
            }
            // 回家只在 EVENING/NIGHT 驱动，但认家要白天就开始试：老存档里没有 Home 的村民
            // 若等到入夜才认，站得又远，会整夜在街上晃。
            if (--this.cooldown <= 0) {
                this.cooldown = 60;
                if (this.villager.getHomePos() == null) {
                    // 先挑空席；没有空的就挤一领别人的，别让他在外面晃一夜
                    if (!this.villager.claimNearbyHome()) {
                        this.villager.claimAnyHome(20);
                    }
                }
            }
            Phase phase = this.villager.getPhase();
            if (phase != Phase.EVENING && phase != Phase.NIGHT) {
                return false;
            }
            return this.villager.getHomePos() != null;
        }

        @Override
        public void start() {
            this.stage = STAGE_DOOR;
            this.waitTicks = 0;
            this.patience = 400;
            this.villager.wakeFromRest();
            // 傍晚收工回家时把东西抱回去
            this.villager.entityData.set(DATA_CARRYING,
                    this.villager.getPhase() == Phase.EVENING && !this.villager.isArmed());
        }

        @Override
        public boolean canContinueToUse() {
            Phase phase = this.villager.getPhase();
            return (phase == Phase.EVENING || phase == Phase.NIGHT)
                    && this.villager.getHomePos() != null
                    && !this.villager.isTalking();
        }

        @Override
        public void tick() {
            BlockPos home = this.villager.getHomePos();
            if (home == null) {
                return;
            }
            if (this.villager.isAsleep()) {
                // 睡着时锁住头与视线，不然 LookAtPlayer / RandomLookAround 会歪头乱看
                this.villager.setYHeadRot(this.villager.getYRot());
                this.villager.yHeadRotO = this.villager.getYRot();
                this.villager.setXRot(0.0F);
                return;
            }
            switch (this.stage) {
                case STAGE_DOOR -> {
                    // 不再靠「草席朝向」推门口那格了：席子朝哪、门开在哪，屋里一挤就算歪，
                    // 人走不过去就整夜在门外顶墙。这里直接朝席边那格走，路自己会从门绕进屋。
                    // 老人傍晚例外：在家门口坐一会儿，入夜才进屋躺下。
                    BlockPos stand = this.restSpot(home);
                    if (this.villager.horizontalDistSqr(stand) < 1.7D) {
                        this.stage = STAGE_WAIT;
                        this.waitTicks = 40;
                        this.villager.getNavigation().stop();
                        this.villager.entityData.set(DATA_CARRYING, false);
                        this.villager.faceTowards(home);
                        return;
                    }
                    this.walkTo(stand);
                    if (--this.patience <= 0) {
                        this.stage = STAGE_ENTER;
                        this.patience = 400;
                    }
                }
                case STAGE_WAIT -> {
                    this.villager.getNavigation().stop();
                    this.villager.faceTowards(home);
                    if (this.villager.getPhase() == Phase.EVENING
                            && this.villager.getVariant() == XiaVillagerVariant.ELDER) {
                        this.villager.setSitting(true);
                        return;
                    }
                    this.villager.setSitting(false);
                    if (--this.waitTicks <= 0) {
                        this.stage = STAGE_ENTER;
                        this.patience = 400;
                    }
                }
                default -> this.enterAndSettle(home);
            }
        }

        /** 进屋：走到席边一格，入夜才真躺下（傍晚只是回屋歇着）。 */
        private void enterAndSettle(BlockPos home) {
            BlockPos stand = this.villager.standNear(home);
            if (this.villager.horizontalDistSqr(stand) < 1.7D) {
                this.villager.getNavigation().stop();
                this.villager.wakeFromRest();
                this.villager.faceTowards(home);
                if (this.villager.getPhase() == Phase.NIGHT) {
                    this.villager.trySleep(home);
                }
                return;
            }
            this.walkTo(stand);
            if (--this.patience <= 0) {
                // 进不去（席子被埋、门被堵）：退回门口再试一次，别一夜顶着墙推
                this.stage = STAGE_WAIT;
                this.waitTicks = 200;
            }
        }

        /** 老人傍晚坐在家门口；其余人走到席边那格。 */
        private BlockPos restSpot(BlockPos home) {
            if (this.villager.getVariant() == XiaVillagerVariant.ELDER
                    && this.villager.getPhase() == Phase.EVENING) {
                BlockPos door = this.villager.getDoorOutside();
                if (door != null) {
                    return door;
                }
            }
            return this.villager.standNear(home);
        }

        private void walkTo(BlockPos dest) {
            boolean walking = this.villager.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5D;
            if (this.villager.tickMovementPause(walking)) {
                this.villager.getNavigation().stop();
                return;
            }
            if (this.villager.getNavigation().isDone()) {
                this.villager.getNavigation().moveTo(
                        dest.getX() + 0.5D, dest.getY(), dest.getZ() + 0.5D,
                        0.55D * this.villager.speedFactor());
            }
        }

        @Override
        public void stop() {
            this.villager.getNavigation().stop();
            this.villager.wakeFromRest();
            this.villager.entityData.set(DATA_CARRYING, false);
            if (this.villager.isAsleep()) {
                this.villager.wakeUp();
            }
        }
    }

    /** 白天在自家/工位附近游荡（不出聚落）；其它时段直接不启动，所以黎明会老实待在门口。 */
    static class HomeBoundedStrollGoal extends WaterAvoidingRandomStrollGoal {

        /** 10 格：多户挨着住时 12 格会串到隔壁院子，收回一档。 */
        private static final int RADIUS = 10;

        private final XiaVillagerEntity villager;

        HomeBoundedStrollGoal(XiaVillagerEntity villager, double speed) {
            super(villager, speed);
            this.villager = villager;
        }

        @Override
        public boolean canUse() {
            Phase phase = this.villager.getPhase();
            if (phase != Phase.MORNING && phase != Phase.AFTERNOON) {
                return false;
            }
            if (this.villager.isAsleep() || this.villager.isWorking()) {
                return false;
            }
            if (this.villager.isTalking() || this.villager.isSitting() || this.villager.isEating()
                    || this.villager.level().isRaining()) {
                return false;
            }
            return super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            Phase phase = this.villager.getPhase();
            return (phase == Phase.MORNING || phase == Phase.AFTERNOON)
                    && !this.villager.isAsleep()
                    && !this.villager.isTalking() && !this.villager.isSitting() && !this.villager.isEating()
                    && !this.villager.level().isRaining()
                    && super.canContinueToUse();
        }

        @Override
        public void tick() {
            // 游荡也要走走停停：RandomStrollGoal 自己的 tick 是空的，路径由 start() 一次申请
            boolean walking = this.villager.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5D;
            if (this.villager.tickMovementPause(walking)) {
                this.villager.getNavigation().stop();
            }
        }

        @Override
        @Nullable
        protected Vec3 getPosition() {
            BlockPos anchor = this.villager.strollAnchor();
            if (anchor == null) {
                return super.getPosition();
            }
            RandomSource random = this.villager.random;
            int radius = this.villager.getPersonality() == Personality.RESTLESS ? 14 : RADIUS;
            for (int attempt = 0; attempt < 10; attempt++) {
                int dx = random.nextInt(radius * 2 + 1) - radius;
                int dz = random.nextInt(radius * 2 + 1) - radius;
                BlockPos column = anchor.offset(dx, 0, dz);
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos p = column.offset(0, dy, 0);
                    if (this.villager.isRoomySpot(p)) {
                        return Vec3.atBottomCenterOf(p);
                    }
                }
            }
            return null;
        }
    }

    /** 闲时抬头看看过路的玩家或同族：附近有玩家先看玩家，否则看 5 格内最近的村民。 */
    static class LookAtFolkGoal extends Goal {

        private final XiaVillagerEntity villager;
        private final float playerRange;
        private final float kinRange;
        @Nullable
        private Entity target;
        private int lookTicks;
        private int cooldown;

        LookAtFolkGoal(XiaVillagerEntity villager, float playerRange, float kinRange) {
            this.villager = villager;
            this.playerRange = playerRange;
            this.kinRange = kinRange;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.cooldown > 0) {
                this.cooldown--;
                return false;
            }
            if (this.villager.isAsleep() || this.villager.isWorking()
                    || this.villager.getTarget() != null) {
                return false;
            }
            Player player = this.villager.level().getNearestPlayer(this.villager, this.playerRange);
            if (player != null && !player.isSpectator() && !player.isInvisible()) {
                // 被记仇的人走近，宁可不看
                if (this.villager.getAffinity(player.getUUID()) > -20) {
                    this.target = player;
                    return true;
                }
            }
            List<XiaVillagerEntity> kin = this.villager.level().getEntitiesOfClass(
                    XiaVillagerEntity.class,
                    this.villager.getBoundingBox().inflate(this.kinRange),
                    other -> other != this.villager && !other.isAsleep() && other.isAlive());
            double best = Double.MAX_VALUE;
            for (XiaVillagerEntity other : kin) {
                int affinity = this.villager.affinityTo(other);
                if (affinity < -15) {
                    continue;   // 不对看有过节的
                }
                double dist = this.villager.distanceToSqr(other) - affinity * 0.4D;
                if (dist < best) {
                    best = dist;
                    this.target = other;
                }
            }
            return this.target != null;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.target == null || !this.target.isAlive()) {
                return false;
            }
            double range = Math.max(this.playerRange, this.kinRange) * 1.44D;
            return this.villager.distanceToSqr(this.target) < range * range;
        }

        @Override
        public void start() {
            int base = this.villager.getPersonality() == Personality.STEADY ? 60
                    : this.villager.getPersonality() == Personality.TIMID ? 30 : 40;
            int span = base == 40 ? 41 : 31;
            this.lookTicks = base + this.villager.random.nextInt(span);
            this.villager.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
        }

        @Override
        public void tick() {
            if (this.target == null) {
                return;
            }
            this.villager.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
            if (--this.lookTicks <= 0) {
                this.target = null;
            }
        }

        @Override
        public void stop() {
            this.target = null;
            this.lookTicks = 0;
            int base = switch (this.villager.getPersonality()) {
                case TIMID -> 40;
                case TALKATIVE -> 90;
                default -> 60;
            };
            this.cooldown = base + this.villager.random.nextInt(base == 90 ? 101 : 81);
        }
    }

    /** 无事时溜达到本命工作站前干一会儿活（捶谷、织布、转陶轮、磨石、劈木）。
     *  <p>只有站到工作站前才会播 work：站位优先取方块 FACING 那一面（织机、木工墩），
     *  其余方块就近找一格空地；干活时每 tick 把身体和头一起拧向方块中心。 */
    static class WorkAtStationGoal extends Goal {

        /** 有人凑到跟前就收手抬头看 10 tick，然后 6 秒内不再被打断，进度不退。 */
        private static final int GLANCE_TICKS = 10;
        private static final int GLANCE_COOLDOWN = 120;
        private static final double GLANCE_RANGE = 4.5D;

        private final XiaVillagerEntity villager;
        private BlockPos station;
        private BlockPos stand;
        private int cooldown;
        /** 连捶的 burst：左手/右手落点每 30 tick 一个循环，一轮干 2~4 个循环（3~6 秒）。 */
        private int burstLeft;
        /** 一轮连捶之后直起腰歇多久（tick），让节律一紧一松。 */
        private int restTicks;
        /** 这一趟还要干几轮 burst。 */
        private int burstsLeft;
        private int glanceTicks;
        private int glanceCooldown;
        /** 到工位先站 20~40 tick 再动手（抬手、蹲下、舀水这些动作都要有个前置）。 */
        private boolean arrived;
        private int settleTicks;

        WorkAtStationGoal(XiaVillagerEntity villager) {
            this.villager = villager;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        /** 工作站正面那一格（优先按 FACING），其次就近空地；都不通就 null。 */
        @Nullable
        private BlockPos pickStand(BlockPos pos) {
            BlockState state = this.villager.level().getBlockState(pos);
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                Direction front = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                BlockPos p = pos.relative(front);
                if (this.isFree(p)) {
                    return p;
                }
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos p = pos.relative(d);
                if (this.isFree(p)) {
                    return p;
                }
            }
            return null;
        }

        private boolean isFree(BlockPos p) {
            return this.villager.level().getBlockState(p).getCollisionShape(this.villager.level(), p).isEmpty()
                    && this.villager.level().getBlockState(p.below()).isSolidRender(this.villager.level(), p.below());
        }

        /** 胆小的更警觉：有人靠近到 6 格就抬头看，而且看得更勤（冷却更短）。 */
        private double glanceRange() {
            return this.villager.getPersonality() == Personality.TIMID ? 6.0D : GLANCE_RANGE;
        }

        private int glanceCooldownValue() {
            return this.villager.getPersonality() == Personality.TIMID ? 70 : GLANCE_COOLDOWN;
        }

        @Override
        public boolean canUse() {
            if (this.villager.isWorking() || this.villager.getTarget() != null) {
                return false;
            }
            if (!this.villager.isWorkTime()) {
                return false;
            }
            if (this.villager.isTalking() || this.villager.isSitting() || this.villager.isEating()
                    || this.villager.level().isRaining()) {
                return false;
            }
            if (--this.cooldown > 0) {
                return false;
            }
            Block block = this.villager.stationBlock();
            if (block == null) {
                this.cooldown = 200;
                return false;
            }
            this.cooldown = 200 + this.villager.random.nextInt(320);
            // 优先回认领过的那台；没认领就就近认一台空的
            BlockPos claimed = this.villager.getClaimedStation();
            if (claimed == null && this.villager.claimNearbyStation()) {
                claimed = this.villager.getClaimedStation();
            }
            if (claimed != null) {
                BlockPos standPos = this.pickStand(claimed);
                if (standPos != null) {
                    this.station = claimed;
                    this.stand = standPos;
                    return true;
                }
            }
            for (int attempt = 0; attempt < 3 && this.stand == null; attempt++) {
                BlockPos probe = this.villager.findStation(block, 12);
                if (probe == null) {
                    return false;
                }
                this.stand = this.pickStand(probe);
                this.station = this.stand == null ? null : probe;
            }
            return this.station != null && this.stand != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.station != null && this.stand != null && this.villager.isWorkTime()
                    && !this.villager.isTalking() && !this.villager.level().isRaining();
        }

        @Override
        public void start() {
            this.burstLeft = 0;
            this.restTicks = 0;
            this.burstsLeft = 0;
            this.arrived = false;
            this.settleTicks = 0;
            this.glanceTicks = 0;
            this.glanceCooldown = 0;
            this.villager.wakeFromRest();
            this.villager.entityData.set(DATA_CARRYING, false);
            this.faceStation();
            this.villager.getNavigation().moveTo(
                    this.stand.getX() + 0.5D, this.stand.getY(), this.stand.getZ() + 0.5D,
                    0.7D * this.villager.speedFactor());
        }

        /** 身体和头一起拧向工作站；只转脑袋会像在对着空气捶。 */
        private void faceStation() {
            double dx = this.station.getX() + 0.5D - this.villager.getX();
            double dz = this.station.getZ() + 0.5D - this.villager.getZ();
            float yaw = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F);
            this.villager.setYRot(yaw);
            this.villager.yBodyRot = yaw;
            this.villager.yBodyRotO = yaw;
            this.villager.yHeadRot = yaw;
            this.villager.yHeadRotO = yaw;
            this.villager.getLookControl().setLookAt(
                    this.station.getX() + 0.5D, this.station.getY() + 0.9D, this.station.getZ() + 0.5D);
        }

        @Override
        public void tick() {
            if (this.station == null || this.stand == null) {
                return;
            }
            if (this.villager.horizontalDistSqr(this.stand) < 0.9D) {
                this.villager.getNavigation().stop();
                if (this.glanceCooldown > 0) {
                    this.glanceCooldown--;
                }
                if (this.glanceTicks > 0) {
                    // 抬头看人的这 10 tick：手停下、workLeft 不退，视线交给 lookControl（这十 tick 不走 faceStation）
                    this.glanceTicks--;
                    this.villager.setWorking(false);
                    Player watcher = this.villager.level().getNearestPlayer(this.villager, this.glanceRange());
                    if (watcher != null && !watcher.isSpectator()) {
                        this.villager.getLookControl().setLookAt(watcher, 30.0F, 30.0F);
                        this.villager.yBodyRot = this.villager.getYRot();
                        this.villager.yBodyRotO = this.villager.getYRot();
                    }
                    return;
                }
                Player nearby = this.villager.level().getNearestPlayer(this.villager, this.glanceRange());
                if (nearby != null && !nearby.isSpectator() && this.glanceCooldown <= 0) {
                    // 遇上一次才抬一次头：玩家一直站着也不会让他永远不干活
                    this.glanceTicks = GLANCE_TICKS;
                    this.glanceCooldown = this.glanceCooldownValue();
                    this.villager.setWorking(false);
                    return;
                }
                this.faceStation();
                if (!this.arrived) {
                    this.arrived = true;
                    Personality personality = this.villager.getPersonality();
                    this.settleTicks = (personality == Personality.STEADY ? 30 : 20)
                            + this.villager.random.nextInt(personality == Personality.STEADY ? 31 : 21);
                    this.burstsLeft = (personality == Personality.DILIGENT ? 3 : 2)
                            + this.villager.random.nextInt(3);
                }
                if (this.settleTicks > 0) {
                    this.settleTicks--;
                    return;
                }
                if (this.restTicks > 0) {
                    this.restTicks--;
                    return;
                }
                if (!this.villager.isWorking()) {
                    if (this.burstLeft <= 0) {
                        this.burstsLeft--;
                        if (this.burstsLeft < 0) {
                            this.station = null;
                            this.stand = null;
                            return;
                        }
                        this.burstLeft = (2 + this.villager.random.nextInt(3)) * 30;
                    }
                    // 刚被抬头打断过：把剩下的连捶重新挂上并从第 0 帧起播，声画才对得上
                    this.villager.startStationWork(this.burstLeft);
                }
                // 两下重音在 work 循环的第 8 与第 23 tick（右手、左手落点各一下），这里才落声与粒子
                int phase = this.villager.getWorkAnimPhase();
                if (phase == 8 || phase == 23) {
                    this.villager.spawnWorkParticles();
                    this.villager.playStationSound();
                }
                this.burstLeft--;
                if (this.burstLeft <= 0) {
                    if (this.burstsLeft <= 0) {
                        this.station = null;
                        this.stand = null;
                    } else {
                        int base = this.villager.getPersonality() == Personality.DILIGENT ? 15
                                : this.villager.getPersonality() == Personality.STEADY ? 40 : 25;
                        this.restTicks = base + this.villager.random.nextInt(51);
                    }
                }
            } else if (this.villager.getNavigation().isDone()) {
                // 走不过去就放弃，等下一个冷却再找
                this.station = null;
                this.stand = null;
                this.cooldown = 200;
            }
        }

        @Override
        public void stop() {
            this.station = null;
            this.stand = null;
            this.arrived = false;
            this.settleTicks = 0;
            this.burstLeft = 0;
            this.restTicks = 0;
            this.burstsLeft = 0;
            this.glanceTicks = 0;
            this.glanceCooldown = 0;
            this.villager.getNavigation().stop();
            // 离开工作站就别再捶了，否则动画会停在砸下的那一帧
            this.villager.setWorking(false);
        }
    }

    /**
     * 日中歇息：回席边坐下，坐一会儿、抬手吃两口，再坐着听蝉。下雨天的上午下午也进屋躲雨。
     * <p>持有 MOVE/LOOK 旗：坐定后其它移动类 goal 起不来，直到换段（下午/夜晚）或玩家来招呼才起身。
     */
    /** 傍晚到燃着的火塘/篝火边坐下来烤手（warm 动画）；烤够或火灭就收工。只在傍晚生效。 */
    static class WarmAtFireGoal extends Goal {

        private final XiaVillagerEntity villager;
        @Nullable
        private BlockPos fire;
        @Nullable
        private BlockPos seat;
        private int warmLeft;
        private int cooldown;
        private boolean arrived;

        WarmAtFireGoal(XiaVillagerEntity villager) {
            this.villager = villager;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private boolean warmTime() {
            return this.villager.getPhase() == Phase.EVENING;
        }

        @Override
        public boolean canUse() {
            if (this.cooldown > 0) {
                this.cooldown--;
                return false;
            }
            if (!this.warmTime() || this.villager.isAsleep() || this.villager.isWorking()
                    || this.villager.isTalking() || this.villager.isDucking()
                    || this.villager.getTarget() != null) {
                return false;
            }
            BlockPos lit = this.villager.findLitFire(10);
            BlockPos near = lit == null ? null : this.villager.fireSeatNear(lit);
            if (lit == null || near == null) {
                // 附近没有点着的火：看看自己家屋里有没有火塘，有就自己去点（老存档的村子也能烧起来）
                if (this.villager.getHomePos() == null) {
                    this.villager.claimNearbyHome(16);
                }
                BlockPos homeFire = this.villager.findHomeFirePit();
                BlockPos homeSeat = homeFire == null ? null : this.villager.fireSeatNear(homeFire);
                if (homeFire == null || homeSeat == null) {
                    return false;
                }
                this.fire = homeFire;
                this.seat = homeSeat;
                this.arrived = false;
                return true;
            }
            this.fire = lit;
            this.seat = near;
            this.arrived = false;
            return true;
        }

        @Override
        public void start() {
            this.villager.wakeFromRest();
            this.villager.entityData.set(DATA_CARRYING, false);
            this.arrived = false;
            this.warmLeft = 140 + this.villager.random.nextInt(141);
            this.villager.getNavigation().moveTo(
                    this.seat.getX() + 0.5D, this.seat.getY(), this.seat.getZ() + 0.5D,
                    0.55D * this.villager.speedFactor());
        }

        @Override
        public boolean canContinueToUse() {
            if (!this.warmTime() || this.fire == null || this.seat == null
                    || this.villager.isAsleep() || this.villager.isWorking()
                    || this.villager.isTalking() || this.villager.isDucking()
                    || this.villager.getTarget() != null) {
                return false;
            }
            // 还在路上时火没点着不要紧（到了就点）；坐下之后火灭了才起身
            return this.warmLeft > 0 && (this.villager.isLitFire(this.fire) || !this.arrived);
        }

        @Override
        public void tick() {
            if (this.fire == null || this.seat == null) {
                return;
            }
            if (this.villager.horizontalDistSqr(this.seat) < 1.5D) {
                this.villager.getNavigation().stop();
                this.arrived = true;
                if (!this.villager.isLitFire(this.fire)) {
                    // 走到火塘边：先把塘火点起来再说
                    this.villager.lightFirePit(this.fire);
                }
                if (!this.villager.isLitFire(this.fire)) {
                    return;
                }
                this.villager.faceTowards(this.fire);
                this.villager.setSitting(true);
                this.villager.setWarming(true);
                this.warmLeft--;
                return;
            }
            boolean walking = this.villager.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5D;
            if (this.villager.tickMovementPause(walking)) {
                this.villager.getNavigation().stop();
                return;
            }
            if (this.villager.getNavigation().isDone()) {
                this.villager.getNavigation().moveTo(
                        this.seat.getX() + 0.5D, this.seat.getY(), this.seat.getZ() + 0.5D,
                        0.55D * this.villager.speedFactor());
            }
        }

        @Override
        public void stop() {
            this.villager.getNavigation().stop();
            this.villager.wakeFromRest();
            this.fire = null;
            this.seat = null;
            this.arrived = false;
            this.cooldown = 160 + this.villager.random.nextInt(160);
        }
    }

    static class NoonRestGoal extends Goal {

        private final XiaVillagerEntity villager;
        @Nullable
        private BlockPos spot;
        @Nullable
        private BlockPos fire;
        private boolean warming;
        private boolean fanning;
        private boolean arrived;
        private int eatTimer;
        private boolean eating;

        NoonRestGoal(XiaVillagerEntity villager) {
            this.villager = villager;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private boolean restTime() {
            Phase phase = this.villager.getPhase();
            if (phase == Phase.NOON) {
                return true;
            }
            return this.villager.isWorkTime() && this.villager.level().isRaining();
        }

        @Override
        public boolean canUse() {
            if (!this.restTime() || this.villager.isAsleep() || this.villager.isWorking()
                    || this.villager.isTalking() || this.villager.isDucking()
                    || this.villager.getTarget() != null) {
                return false;
            }
            this.fire = null;
            this.warming = false;
            this.fanning = false;
            // 雨天或冷群系：附近有燃着的火塘就先烤火，别干坐着
            if (this.villager.level().isRaining() || this.villager.isColdBiome()) {
                BlockPos lit = this.villager.findLitFire(10);
                BlockPos seat = lit == null ? null : this.villager.fireSeatNear(lit);
                if (lit == null || seat == null) {
                    // 没有现成的火：自家火塘也成，到了自己点
                    if (this.villager.getHomePos() == null) {
                        this.villager.claimNearbyHome(16);
                    }
                    BlockPos homeFire = this.villager.findHomeFirePit();
                    BlockPos homeSeat = homeFire == null ? null : this.villager.fireSeatNear(homeFire);
                    if (homeFire != null && homeSeat != null) {
                        lit = homeFire;
                        seat = homeSeat;
                    }
                }
                if (lit != null && seat != null) {
                    this.fire = lit;
                    this.warming = true;
                    this.spot = seat;
                    this.arrived = false;
                    return true;
                }
            }
            // 热群系正午：找块树荫坐着扇风
            if (this.villager.getPhase() == Phase.NOON && !this.villager.level().isRaining()
                    && this.villager.isHotBiome()) {
                BlockPos shade = this.villager.findShadeSpot(8);
                if (shade != null) {
                    this.fanning = true;
                    this.spot = shade;
                    return true;
                }
            }
            BlockPos home = this.villager.getHomePos();
            if (home == null) {
                return false;
            }
            this.spot = this.villager.standNear(home);
            return true;
        }

        @Override
        public void start() {
            this.villager.wakeFromRest();
            this.villager.entityData.set(DATA_CARRYING, false);
            this.eating = false;
            this.arrived = false;
            Personality personality = this.villager.getPersonality();
            int base = personality == Personality.STEADY ? 60
                    : personality == Personality.RESTLESS ? 30 : 40;
            this.eatTimer = base + this.villager.random.nextInt(
                    personality == Personality.RESTLESS ? 40 : 60);
            this.villager.getNavigation().moveTo(
                    this.spot.getX() + 0.5D, this.spot.getY(), this.spot.getZ() + 0.5D,
                    0.55D * this.villager.speedFactor());
        }

        @Override
        public boolean canContinueToUse() {
            if (!this.restTime() || this.spot == null || this.villager.isAsleep()
                    || this.villager.isWorking() || this.villager.isTalking()) {
                return false;
            }
            if (this.warming) {
                return this.fire != null && (this.villager.isLitFire(this.fire) || !this.arrived);
            }
            if (this.fanning) {
                return this.villager.getPhase() == Phase.NOON && !this.villager.level().isRaining()
                        && this.villager.isHotBiome();
            }
            return true;
        }

        @Override
        public void tick() {
            if (this.spot == null) {
                return;
            }
            if (this.villager.horizontalDistSqr(this.spot) < 1.3D) {
                this.villager.getNavigation().stop();
                if (this.warming && this.fire != null) {
                    this.arrived = true;
                    if (!this.villager.isLitFire(this.fire)) {
                        this.villager.lightFirePit(this.fire);
                    }
                    if (!this.villager.isLitFire(this.fire)) {
                        return;
                    }
                    this.villager.faceTowards(this.fire);
                    this.villager.setSitting(true);
                    this.villager.setWarming(true);
                    return;
                }
                if (this.fanning) {
                    BlockPos home = this.villager.getHomePos();
                    if (home != null) {
                        this.villager.faceTowards(home);
                    }
                    this.villager.setSitting(true);
                    this.villager.setFanning(true);
                    return;
                }
                BlockPos home = this.villager.getHomePos();
                if (home != null) {
                    this.villager.faceTowards(home);
                }
                this.villager.setSitting(true);
                if (--this.eatTimer <= 0) {
                    if (this.eating) {
                        this.eating = false;
                        Personality personality = this.villager.getPersonality();
                        int base = personality == Personality.RESTLESS ? 25
                                : personality == Personality.STEADY ? 75 : 50;
                        this.eatTimer = base + this.villager.random.nextInt(70);
                    } else {
                        this.eating = true;
                        Personality personality = this.villager.getPersonality();
                        int base = personality == Personality.RESTLESS ? 50
                                : personality == Personality.STEADY ? 80 : 70;
                        this.eatTimer = base + this.villager.random.nextInt(60);
                        this.villager.makeVoice(0.35F, 1.05F + this.villager.random.nextFloat() * 0.08F);
                    }
                    this.villager.setEating(this.eating);
                }
                return;
            }
            boolean walking = this.villager.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5D;
            if (this.villager.tickMovementPause(walking)) {
                this.villager.getNavigation().stop();
                return;
            }
            if (this.villager.getNavigation().isDone()) {
                this.villager.getNavigation().moveTo(
                        this.spot.getX() + 0.5D, this.spot.getY(), this.spot.getZ() + 0.5D,
                        0.55D * this.villager.speedFactor());
            }
        }

        @Override
        public void stop() {
            this.villager.getNavigation().stop();
            this.villager.wakeFromRest();
            this.spot = null;
            this.fire = null;
            this.warming = false;
            this.fanning = false;
            this.eating = false;
            this.arrived = false;
        }
    }

    /** 两个闲着的村民结对聊几句：互相面向、抬手比划、各出一声；聊完各回各的。 */
    static class ChatGoal extends Goal {

        private final XiaVillagerEntity villager;
        @Nullable
        private XiaVillagerEntity partner;
        private int talkLeft;
        private int cooldown;
        private int soundTick;

        ChatGoal(XiaVillagerEntity villager) {
            this.villager = villager;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.cooldown > 0) {
                this.cooldown--;
                return false;
            }
            Phase phase = this.villager.getPhase();
            if (phase == Phase.NIGHT || phase == Phase.DAWN) {
                return false;
            }
            if (this.villager.getVariant() == XiaVillagerVariant.CHILD || this.villager.isArmed()
                    || this.villager.isAsleep() || this.villager.isWorking() || this.villager.isSitting()
                    || this.villager.isEating() || this.villager.isTalking() || this.villager.isDucking()
                    || this.villager.level().isRaining() || this.villager.getTarget() != null) {
                return false;
            }
            List<XiaVillagerEntity> others = this.villager.level().getEntitiesOfClass(
                    XiaVillagerEntity.class, this.villager.getBoundingBox().inflate(8.0D), other -> other != this.villager
                            && other.getVariant() != XiaVillagerVariant.CHILD
                            && !other.isArmed() && !other.isAsleep() && !other.isWorking()
                            && !other.isSitting() && !other.isEating() && !other.isTalking()
                            && !other.isDucking() && other.isAlive() && other.getTarget() == null
                            && other.getNavigation().isDone()
                            && other.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4D);
            XiaVillagerEntity best = null;
            double bestDist = Double.MAX_VALUE;
            for (XiaVillagerEntity other : others) {
                double dist = this.villager.distanceToSqr(other);
                int affinity = this.villager.affinityTo(other);
                if (affinity < -10) {
                    continue;   // 有过节的不凑上去聊天
                }
                // 熟人和合得来的优先，即使站得稍远一点
                double score = dist - affinity * 0.6D;
                if (dist >= 2.0D && score < bestDist) {
                    bestDist = score;
                    best = other;
                }
            }
            if (best == null) {
                this.cooldown = 60;
                return false;
            }
            int chanceMod = switch (this.villager.getPersonality()) {
                case TALKATIVE -> 2;
                case DILIGENT -> 4;
                default -> 3;
            };
            if (this.villager.random.nextInt(chanceMod) != 0) {
                this.cooldown = 30;
                return false;
            }
            this.partner = best;
            return true;
        }

        @Override
        public void start() {
            XiaVillagerEntity other = this.partner;
            if (other == null) {
                return;
            }
            this.villager.getNavigation().stop();
            this.villager.wakeFromRest();
            this.villager.entityData.set(DATA_CARRYING, false);
            this.villager.faceTowards(other.blockPosition());
            other.getNavigation().stop();
            other.faceTowards(this.villager.blockPosition());
            boolean talkative = this.villager.getPersonality() == Personality.TALKATIVE;
            this.talkLeft = (talkative ? 80 : 60) + this.villager.random.nextInt(talkative ? 71 : 61);
            this.soundTick = 20 + this.villager.random.nextInt(15);
            this.villager.startTalking(this.talkLeft);
            other.startTalking(this.talkLeft + 10);
            this.villager.makeVoice(0.5F, 0.95F + this.villager.random.nextFloat() * 0.1F);
            // 聊完一遭，彼此更熟一点
            this.villager.addAffinity(other, 4);
        }

        @Override
        public boolean canContinueToUse() {
            return this.partner != null && this.talkLeft > 0 && this.partner.isAlive()
                    && !this.partner.isAsleep() && this.villager.distanceToSqr(this.partner) < 64.0D;
        }

        @Override
        public void tick() {
            XiaVillagerEntity other = this.partner;
            if (other == null) {
                return;
            }
            this.talkLeft--;
            this.villager.faceTowards(other.blockPosition());
            other.faceTowards(this.villager.blockPosition());
            if (--this.soundTick <= 0) {
                this.soundTick = 28 + this.villager.random.nextInt(22);
                if (other.isTalking()) {
                    other.makeVoice(0.5F, 0.95F + this.villager.random.nextFloat() * 0.12F);
                }
            }
        }

        @Override
        public void stop() {
            this.partner = null;
            this.talkLeft = 0;
            this.cooldown = this.villager.getPersonality() == Personality.TALKATIVE
                    ? 60 : 90 + this.villager.random.nextInt(120);
            this.villager.getNavigation().stop();
        }
    }

    /** 小孩白天自己玩（蹲地画圈 play_squat / 拍手跳舞 play_dance）或追着别的孩子跑、跟着大人转，不干粗活。 */
    static class ChildPlayGoal extends Goal {

        private static final int MODE_FOLLOW = 0;
        private static final int MODE_CHASE = 1;
        private static final int MODE_SQUAT = 2;
        private static final int MODE_DANCE = 3;

        private final XiaVillagerEntity villager;
        @Nullable
        private XiaVillagerEntity companion;
        private int mode;
        private int playLeft;
        private int repathTimer;
        private int cooldown;
        /** 蹲玩/跳舞时偶尔咯咯笑一声的间隔计时。 */
        private int giggleTimer;

        ChildPlayGoal(XiaVillagerEntity villager) {
            this.villager = villager;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.villager.getVariant() != XiaVillagerVariant.CHILD) {
                return false;
            }
            if (this.cooldown > 0) {
                this.cooldown--;
                return false;
            }
            if (this.villager.isAsleep() || this.villager.isTalking() || this.villager.isDucking()
                    || this.villager.isSitting() || this.villager.isWorking()) {
                return false;
            }
            Phase phase = this.villager.getPhase();
            if (phase == Phase.NIGHT) {
                return false;
            }
            if (this.villager.level().isRaining()) {
                return false;
            }
            // 先找附近能一起玩的小伙伴：小孩优先，成人也能跟着追
            List<XiaVillagerEntity> others = this.villager.level().getEntitiesOfClass(
                    XiaVillagerEntity.class, this.villager.getBoundingBox().inflate(12.0D),
                    other -> other != this.villager && other.isAlive() && !other.isAsleep());
            XiaVillagerEntity best = null;
            double bestScore = Double.MAX_VALUE;
            for (XiaVillagerEntity other : others) {
                double dist = this.villager.distanceToSqr(other);
                int affinity = this.villager.affinityTo(other);
                if (affinity < -10) {
                    continue;   // 有过节的不跟他玩
                }
                double score = (other.getVariant() == XiaVillagerVariant.CHILD ? 0.0D : 8.0D)
                        + dist - affinity * 0.5D;
                if (score < bestScore) {
                    bestScore = score;
                    best = other;
                }
            }
            RandomSource random = this.villager.random;
            if (best == null) {
                // 没人陪也能自己玩：蹲在地上画圈或自己拍手蹦跶
                this.companion = null;
                this.mode = random.nextInt(100) < 55 ? MODE_SQUAT : MODE_DANCE;
                return true;
            }
            this.companion = best;
            int roll = random.nextInt(100);
            if (best.getVariant() == XiaVillagerVariant.CHILD) {
                // 两个小孩：追着跑 / 一起拍手跳 / 各蹲各的玩土
                this.mode = roll < 45 ? MODE_CHASE : (roll < 75 ? MODE_DANCE : MODE_SQUAT);
            } else {
                // 跟着大人：走两步跟着转 / 自己蹲着玩 / 拍手跳
                this.mode = roll < 50 ? MODE_FOLLOW : (roll < 75 ? MODE_SQUAT : MODE_DANCE);
            }
            return true;
        }

        @Override
        public void start() {
            RandomSource random = this.villager.random;
            this.repathTimer = 0;
            this.giggleTimer = 20 + random.nextInt(30);
            this.villager.wakeFromRest();
            this.villager.entityData.set(DATA_CARRYING, false);
            if (this.companion != null && this.villager.distanceToSqr(this.companion) <= 256.0D) {
                this.villager.addAffinity(this.companion, 2);
            }
            switch (this.mode) {
                case MODE_SQUAT -> {
                    this.playLeft = 120 + random.nextInt(100);
                    this.villager.setPlayAction(1);
                    this.villager.getNavigation().stop();
                }
                case MODE_DANCE -> {
                    this.playLeft = 100 + random.nextInt(80);
                    this.villager.setPlayAction(2);
                    this.villager.getNavigation().stop();
                }
                default -> {
                    this.playLeft = 80 + random.nextInt(80);
                    this.villager.setPlayAction(0);
                }
            }
        }

        /** 追跑/跟随需要伙伴出来玩；蹲玩/跳舞不依赖伙伴。 */
        private boolean needsCompanion() {
            return this.mode == MODE_FOLLOW || this.mode == MODE_CHASE;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.villager.getVariant() != XiaVillagerVariant.CHILD
                    || this.villager.isAsleep() || this.villager.isTalking() || this.villager.isDucking()
                    || this.villager.isSitting() || this.villager.getPhase() == Phase.NIGHT
                    || this.villager.level().isRaining() || this.playLeft <= 0) {
                return false;
            }
            if (this.needsCompanion()) {
                return this.companion != null && this.companion.isAlive() && !this.companion.isAsleep()
                        && this.villager.distanceToSqr(this.companion) <= 256.0D;
            }
            return true;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.playLeft--;
            RandomSource random = this.villager.random;
            XiaVillagerEntity other = this.companion;
            if (this.mode == MODE_SQUAT || this.mode == MODE_DANCE) {
                // 站定玩：别被寻路拖着挪位置
                this.villager.getNavigation().stop();
                this.villager.setPlayAction(this.mode == MODE_SQUAT ? 1 : 2);
                if (other != null && other.isAlive() && this.villager.distanceToSqr(other) <= 100.0D) {
                    this.villager.getLookControl().setLookAt(other, 20.0F, 20.0F);
                }
                if (--this.giggleTimer <= 0) {
                    this.giggleTimer = 25 + random.nextInt(40);
                    if (!this.villager.isTalking()) {
                        this.villager.makeVoice(0.35F, 1.2F + random.nextFloat() * 0.15F);
                    }
                }
                return;
            }
            if (other == null) {
                return;
            }
            this.villager.setPlayAction(0);
            double distSqr = this.villager.distanceToSqr(other);
            if (this.mode == MODE_FOLLOW && distSqr < 9.0D) {
                // 跟在大人身边就停下来看对方，偶尔搭句话
                this.villager.getNavigation().stop();
                this.villager.getLookControl().setLookAt(other, 30.0F, 30.0F);
                if (distSqr < 4.0D && other.getVariant() == XiaVillagerVariant.CHILD
                        && !other.isTalking() && random.nextInt(60) == 0) {
                    this.villager.startTalking(30);
                    this.villager.makeVoice(0.55F, 1.1F + random.nextFloat() * 0.15F);
                }
                return;
            }
            if (this.mode == MODE_CHASE && distSqr < 4.0D) {
                // 追上了：停在伙伴身边咯咯笑
                this.villager.getNavigation().stop();
                this.villager.getLookControl().setLookAt(other, 30.0F, 30.0F);
                if (random.nextInt(40) == 0) {
                    this.villager.makeVoice(0.55F, 1.15F + random.nextFloat() * 0.15F);
                }
                return;
            }
            if (--this.repathTimer > 0) {
                return;
            }
            this.repathTimer = this.mode == MODE_CHASE ? 10 : 20;
            boolean walking = this.villager.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5D;
            if (this.mode == MODE_FOLLOW && this.villager.tickMovementPause(walking)) {
                this.villager.getNavigation().stop();
                return;
            }
            double ox = (random.nextDouble() - 0.5D) * 2.0D;
            double oz = (random.nextDouble() - 0.5D) * 2.0D;
            double speed = (this.mode == MODE_CHASE ? 0.85D : 0.7D) * this.villager.speedFactor();
            this.villager.getNavigation().moveTo(
                    other.getX() + ox, other.getY(), other.getZ() + oz, speed);
        }

        @Override
        public void stop() {
            this.villager.setPlayAction(0);
            this.companion = null;
            this.cooldown = 30 + this.villager.random.nextInt(60);
            this.villager.getNavigation().stop();
        }
    }

    /** 武士/族长白天在聚落里巡一圈：武士绕着聚落走大圈，族长在自家门口慢慢踱。 */
    static class PatrolGoal extends Goal {

        private final XiaVillagerEntity villager;
        @Nullable
        private BlockPos target;
        private int cooldown;
        private int holdTicks;

        PatrolGoal(XiaVillagerEntity villager) {
            this.villager = villager;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            XiaVillagerVariant variant = this.villager.getVariant();
            if (variant != XiaVillagerVariant.WARRIOR && variant != XiaVillagerVariant.CHIEF) {
                return false;
            }
            if (!this.villager.isWorkTime() || this.villager.level().isRaining()) {
                return false;
            }
            if (this.villager.isAsleep() || this.villager.isTalking() || this.villager.isDucking()
                    || this.villager.isSitting() || this.villager.getTarget() != null) {
                return false;
            }
            if (--this.cooldown > 0) {
                return false;
            }
            boolean warrior = variant == XiaVillagerVariant.WARRIOR;
            int radius = warrior ? 12 : 6;
            int base = (warrior ? 260 : 200) + switch (this.villager.getPersonality()) {
                case RESTLESS -> -80;
                case STEADY -> 40;
                default -> 0;
            };
            this.cooldown = Math.max(60, base) + this.villager.random.nextInt(240);
            BlockPos anchor = this.villager.strollAnchor();
            if (anchor == null) {
                anchor = this.villager.blockPosition();
            }
            RandomSource random = this.villager.random;
            for (int attempt = 0; attempt < 8; attempt++) {
                int dx = random.nextInt(radius * 2 + 1) - radius;
                int dz = random.nextInt(radius * 2 + 1) - radius;
                BlockPos p = anchor.offset(dx, 0, dz);
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos c = p.offset(0, dy, 0);
                    if (this.villager.isRoomySpot(c)) {
                        this.target = c.immutable();
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        public void start() {
            this.holdTicks = 0;
            this.villager.wakeFromRest();
            this.villager.entityData.set(DATA_CARRYING, false);
            if (this.target != null) {
                this.villager.faceTowards(this.target);
                double speed = this.villager.getVariant() == XiaVillagerVariant.CHIEF ? 0.42D : 0.6D;
                this.villager.getNavigation().moveTo(
                        this.target.getX() + 0.5D, this.target.getY(), this.target.getZ() + 0.5D,
                        speed * this.villager.speedFactor());
            }
        }

        @Override
        public boolean canContinueToUse() {
            return this.target != null && this.villager.isWorkTime() && !this.villager.level().isRaining()
                    && !this.villager.isAsleep() && !this.villager.isTalking()
                    && this.villager.getTarget() == null;
        }

        @Override
        public void tick() {
            if (this.target == null) {
                return;
            }
            if (this.villager.horizontalDistSqr(this.target) < 2.0D) {
                this.villager.getNavigation().stop();
                if (this.villager.getVariant() == XiaVillagerVariant.CHIEF) {
                    this.villager.faceTowards(this.target);
                } else {
                    this.villager.getLookControl().setLookAt(
                            this.target.getX() + 0.5D, this.target.getY() + 1.0D,
                            this.target.getZ() + 0.5D, 30.0F, 30.0F);
                }
                if (++this.holdTicks > 50) {
                    this.target = null;
                }
                return;
            }
            boolean walking = this.villager.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5D;
            if (this.villager.tickMovementPause(walking)) {
                this.villager.getNavigation().stop();
                return;
            }
            if (this.villager.getNavigation().isDone()) {
                double speed = this.villager.getVariant() == XiaVillagerVariant.CHIEF ? 0.42D : 0.6D;
                this.villager.getNavigation().moveTo(
                        this.target.getX() + 0.5D, this.target.getY(), this.target.getZ() + 0.5D,
                        speed * this.villager.speedFactor());
                if (++this.holdTicks > 80) {
                    this.target = null;
                }
            }
        }

        @Override
        public void stop() {
            this.target = null;
            this.villager.getNavigation().stop();
        }
    }

    /**
     * 索敌：只让带家伙的人把怪物记成目标。
     * <p>必须包一层：{@link #registerGoals()} 在构造期跑，那时候变体还没写进去。
     */
    static class ArmedTargetGoal extends NearestAttackableTargetGoal<Monster> {

        private final XiaVillagerEntity villager;

        ArmedTargetGoal(XiaVillagerEntity villager) {
            super(villager, Monster.class, true);
            this.villager = villager;
        }

        @Override
        public boolean canUse() {
            return this.villager.isArmed() && super.canUse();
        }
    }

    /**
     * 近战：带家伙的人走向目标并抡下去（伤害走 {@link #doHurtTarget}，那里顺手触发 strike 动画）。
     * <p>只有真打起来才占 MOVE 旗，平时不运行，作息与生产照常。
     */
    static class ArmedMeleeGoal extends MeleeAttackGoal {

        private final XiaVillagerEntity villager;

        ArmedMeleeGoal(XiaVillagerEntity villager) {
            super(villager, 1.0D, true);
            this.villager = villager;
        }

        @Override
        public boolean canUse() {
            return this.villager.isArmed() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.villager.isArmed() && super.canContinueToUse();
        }

        /** 棍子比拳头长：靠近到 2.8 格左右（再加目标半宽）就起手，而不是原版的 1.4 格。 */
        @Override
        protected double getAttackReachSqr(LivingEntity target) {
            double reach = ARMED_ATTACK_REACH + target.getBbWidth() * 0.5D;
            return reach * reach;
        }
    }
}
