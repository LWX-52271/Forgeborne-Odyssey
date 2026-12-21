package com.lwx.forgeborneodyssey.entities.work;

import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlock;
import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlockEntity;
import com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity;
import com.lwx.forgeborneodyssey.blocks.LoomBlockEntity;
import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlockEntity;
import com.lwx.forgeborneodyssey.blocks.QuernBlockEntity;
import com.lwx.forgeborneodyssey.blocks.SettlementCoreBlockEntity;
import com.lwx.forgeborneodyssey.blocks.StoneMortarBlockEntity;
import com.lwx.forgeborneodyssey.blocks.StoragePitMouthBlockEntity;
import com.lwx.forgeborneodyssey.blocks.WoodTroughBlockEntity;
import com.lwx.forgeborneodyssey.blocks.XiaCropBlock;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.entities.XiaVillagerEntity;
import com.lwx.forgeborneodyssey.entities.XiaVillagerVariant;
import com.lwx.forgeborneodyssey.events.BlockInteractionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * 村民真干活的总控 goal：领活 → 走到地方 → 动手（真的有产出/消耗）→ 抱回仓 → 再领下一件。
 *
 * <p>它替掉了老的 {@code WorkAtStationGoal}（那个只在固定工位前做动作、不碰任何东西）。
 * 现在只干「看得见结果、而且真有东西进出仓」的活：</p>
 * <ul>
 *     <li>下地（{@link WorkKind#HARVEST}）：走到熟庄稼边，挥两轮镰，按玩家镰刀的 3×3 规则割掉熟株，
 *     用刚收的种子回种同一块田，粮和种抱回仓。</li>
 *     <li>添料（{@link WorkKind#FEED_TROUGH}）：从仓里取料，把料不足一半的木槽补上（一次最多 6 份）；
 *     动物吃槽里的料是既有 {@code TroughEatGoal} 的事。</li>
 *     <li>舂谷（{@link WorkKind#POUND_GRAIN}）：从仓里拿一件原粮放进空石臼，捶够下数（每下走臼的
 *     {@code poundOnce()}，与真人共用），净谷和稻壳进怀里，抱回仓。</li>
 *     <li>回仓（{@link WorkKind#DEPOSIT}）：怀里有东西就先回最近的、收得下的窖口放下，再领下一件活。</li>
 *     <li>加工（P2）：织机添草纤维织草布（{@link WorkKind#WEAVE}）、石磨转磨出粉（{@link WorkKind#GRIND}）、
 *     木工墩劈原木出板条/削韧枝出木棍（{@link WorkKind#CARPENTRY}）、陶轮按份按泥拉坯（{@link WorkKind#POTTERY}），
 *     湿陶坯只能摆到 <b>头顶有遮挡</b> 的空晾架（{@link WorkKind#RACK_LOAD}）上阴干，露天的架子会把青坯晒裂。</li>
 * </ul>
 *
 * <p>所有产出与消耗都走真实的 {@code ItemStack} 与真实的方块实体；干到一半被打断（挨打、天黑、下雨、
 * 被叫走）时，已经拿在怀里的东西不凭空消失，已经舂进臼里的也不算丢——下次有人接手。</p>
 */
public class VillagerWorkGoal extends Goal {

    private static final double WORK_SPEED = 0.55D;
    /** 一轮干活动作的长度：30 tick（原 1.5 秒锤打循环，两声落在相位 8 与 23）。 */
    private static final int WORK_BURST = 30;
    /** 全聚落同时在外干活的村民上限。 */
    private static final int MAX_CONCURRENT = 8;
    /** 一条路最多试几次走不到就放弃这件活。 */
    private static final int MAX_TRIES = 3;
    private static final double GLANCE_RANGE = 4.5D;
    private static final int GLANCE_COOLDOWN = 140;
    /** 木槽料少于一半（8 份）才去添。 */
    private static final int FEED_TRIGGER = WoodTroughBlockEntity.CAPACITY / 2;
    /** 一趟最多添几份料，免得空槽一口气搬 16 份走太远。 */
    private static final int FEED_TRIPS = 6;
    private static final double MAX_TASK_DIST_SQR = 44.0D * 44.0D;
    /** 一趟割草最多薅几根草纤维（两丛草）。 */
    private static final int FIBER_TRIP = 6;
    /** 仓里草纤维存到这么多就先不割了，留给织机用、免得割出来没处放。 */
    private static final int FIBER_STOCK_CAP = 48;
    /** 一趟最多捡几根地上的韧枝。 */
    private static final int BRANCH_TRIP = 16;

    private enum State {
        /** 去仓里取料。 */
        GO_STORE,
        /** 去干活的地方（或去放东西的仓）。 */
        GO_TARGET,
        /** 到了，正在动手。 */
        WORK,
        /** 这一轮结束了，等 goal 调度器收尾。 */
        DONE
    }

    private record Candidate(BlockPos pos, WorkKind kind, double score) {
    }

    private final XiaVillagerEntity villager;
    private final RandomSource random;
    private State state = State.DONE;
    private WorkKind kind = WorkKind.NONE;
    @Nullable
    private VillagerLedger ledger;
    /** 动手的方块：熟庄稼 / 木槽 / 石臼 / 窖口。 */
    @Nullable
    private BlockPos target;
    /** 动手时该站的位置。 */
    @Nullable
    private BlockPos standPos;
    /** 取料的仓。 */
    @Nullable
    private BlockPos storePos;
    @Nullable
    private BlockPos storeStand;
    /** 添料时对槽里原有料的样本（空 = 什么料都行）。 */
    private ItemStack feedSample = ItemStack.EMPTY;
    private int cooldown;
    private int tries;
    private int repathTicks;
    private int idleWalkTicks;
    private int burstLeft;
    private int burstDone;
    /** 这次动手已经起了几轮动作（防止舂谷补轮时无限循环）。 */
    private int burstsStarted;
    private int glanceTicks;
    private int glanceCooldown;

    public VillagerWorkGoal(XiaVillagerEntity villager) {
        this.villager = villager;
        this.random = villager.getRandom();
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    // ---------------------------------------------------------------- 调度入口

    @Override
    public boolean canUse() {
        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }
        if (this.villager.level().isClientSide) {
            return false;
        }
        if (!this.villager.isWorkTime() || this.villager.level().isRaining()) {
            return false;
        }
        if (this.villager.isWorking() || this.villager.isAsleep() || this.villager.isSitting()
                || this.villager.isEating() || this.villager.isTalking() || this.villager.isDucking()) {
            return false;
        }
        if (this.villager.getTarget() != null) {
            return false;
        }
        XiaVillagerVariant variant = this.villager.getVariant();
        // 孩子、族长不排正式活（族长管村务，巡逻/串门由 PatrolGoal 负责）
        if (variant == XiaVillagerVariant.CHILD || variant == XiaVillagerVariant.CHIEF) {
            return false;
        }
        BlockPos core = this.resolveCore();
        if (core == null || !(this.villager.level() instanceof ServerLevel level)) {
            return false;
        }
        VillagerLedger l = VillagerLedger.of(level, core);
        if (l == null) {
            return false;
        }
        this.reset();
        this.ledger = l;
        if (this.villager.hasCarried()) {
            // 怀里有东西：陶坯先送阴凉晾架，其余回仓放下，再谈别的
            if (!this.beginDeposit(level) && this.cooldown <= 0) {
                this.cooldown = 25 + this.random.nextInt(25);
            }
            return this.state != State.DONE;
        }
        if (l.activeWorkers() >= MAX_CONCURRENT) {
            return false;
        }
        if (!this.pickTask(l, level)) {
            this.cooldown = 25 + this.random.nextInt(25);
            return false;
        }
        return this.state != State.DONE;
    }

    @Override
    public void start() {
        this.villager.wakeFromRest();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.state == State.DONE) {
            return false;
        }
        if (!this.villager.isWorkTime() || this.villager.level().isRaining()) {
            return false;
        }
        return !this.villager.isAsleep() && this.villager.getTarget() == null;
    }

    @Override
    public void stop() {
        this.villager.setWorking(false);
        this.villager.setWorkKind(WorkKind.NONE);
        this.villager.getNavigation().stop();
        this.releaseClaim();
        this.state = State.DONE;
        this.cooldown = Math.max(this.cooldown, 20);
    }

    @Override
    public void tick() {
        if (!(this.villager.level() instanceof ServerLevel level)) {
            return;
        }
        switch (this.state) {
            case GO_STORE -> {
                if (this.storeStand == null) {
                    this.abortTask();
                    return;
                }
                int result = this.walkTo(this.storeStand);
                if (result == 1) {
                    this.onReachStore(level);
                } else if (result < 0) {
                    this.abortTask();
                }
            }
            case GO_TARGET -> {
                if (this.standPos == null) {
                    this.abortTask();
                    return;
                }
                int result = this.walkTo(this.standPos);
                if (result == 1) {
                    this.onReachTarget(level);
                } else if (result < 0) {
                    this.abortTask();
                }
            }
            case WORK -> this.tickWork();
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------- 选活

    private boolean pickTask(VillagerLedger l, ServerLevel level) {
        BlockPos origin = this.villager.blockPosition();
        UUID me = this.villager.getUUID();
        List<Candidate> list = new ArrayList<>();
        for (BlockPos p : l.mortars()) {
            if (l.isTargetedByOther(p, me)) {
                continue;
            }
            if (p.distSqr(origin) > MAX_TASK_DIST_SQR) {
                continue;
            }
            if (!(level.getBlockEntity(p) instanceof StoneMortarBlockEntity mortar) || mortar.wet()) {
                continue;
            }
            boolean ongoing = mortar.hasGrainJob();
            if (!mortar.isEmpty() && !ongoing) {
                continue;
            }
            // 已经在臼里捣了一半的优先接手（差几下就出料），空臼要从仓拿粮出门、排后一点
            double score = p.distSqr(origin) + (ongoing ? 0.0D : 300.0D);
            list.add(new Candidate(p, WorkKind.POUND_GRAIN, score));
        }
        for (BlockPos p : l.troughs()) {
            if (l.isTargetedByOther(p, me)) {
                continue;
            }
            if (p.distSqr(origin) > MAX_TASK_DIST_SQR) {
                continue;
            }
            if (!(level.getBlockEntity(p) instanceof WoodTroughBlockEntity trough)) {
                continue;
            }
            if (trough.getFeedCount() >= FEED_TRIGGER) {
                continue;
            }
            list.add(new Candidate(p, WorkKind.FEED_TROUGH, p.distSqr(origin) + 100.0D));
        }
        for (BlockPos p : l.crops()) {
            if (l.isTargetedByOther(p, me)) {
                continue;
            }
            if (p.distSqr(origin) > MAX_TASK_DIST_SQR) {
                continue;
            }
            list.add(new Candidate(p, WorkKind.HARVEST, p.distSqr(origin) + 200.0D));
        }
        for (BlockPos p : l.looms()) {
            if (l.isTargetedByOther(p, me) || p.distSqr(origin) > MAX_TASK_DIST_SQR) {
                continue;
            }
            if (!(level.getBlockEntity(p) instanceof LoomBlockEntity loom)) {
                continue;
            }
            boolean ready = loom.fiberCount() >= LoomBlockEntity.FIBER_PER_WEAVE;
            if (!ready && (loom.fiberCount() >= LoomBlockEntity.MAX_FIBER
                    || this.findStoreWithItem(l, level, s -> LoomBlockEntity.isFiber(s)
                    && StoragePitMouthBlockEntity.isStorable(s)) == null)) {
                continue;
            }
            // 经上已经挂好纤维的优先（缺的只是手）；空织机要先跑一趟仓
            list.add(new Candidate(p, WorkKind.WEAVE, p.distSqr(origin) + (ready ? 60.0D : 320.0D)));
        }
        for (BlockPos p : l.querns()) {
            if (l.isTargetedByOther(p, me) || p.distSqr(origin) > MAX_TASK_DIST_SQR) {
                continue;
            }
            if (!(level.getBlockEntity(p) instanceof QuernBlockEntity quern) || !quern.hasUpperPart()) {
                continue;
            }
            boolean ready = quern.hasItem();
            if (!ready && this.findStoreWithItem(l, level, s -> QuernBlockEntity.isGrindable(s)
                    && StoragePitMouthBlockEntity.isStorable(s)) == null) {
                continue;
            }
            list.add(new Candidate(p, WorkKind.GRIND, p.distSqr(origin) + (ready ? 40.0D : 300.0D)));
        }
        for (BlockPos p : l.stumps()) {
            if (l.isTargetedByOther(p, me) || p.distSqr(origin) > MAX_TASK_DIST_SQR) {
                continue;
            }
            if (!(level.getBlockEntity(p) instanceof CarpentryStumpBlockEntity stump)) {
                continue;
            }
            boolean ready = !stump.storedItem().isEmpty();
            if (!ready && this.findStoreWithItem(l, level, s -> CarpentryStumpBlock.isPlaceable(s)
                    && StoragePitMouthBlockEntity.isStorable(s)) == null) {
                continue;
            }
            list.add(new Candidate(p, WorkKind.CARPENTRY, p.distSqr(origin) + (ready ? 50.0D : 310.0D)));
        }
        boolean safeRack = this.findRackWithRoom(l, level) != null;
        if (safeRack) {
            for (BlockPos p : l.wheels()) {
                if (l.isTargetedByOther(p, me) || p.distSqr(origin) > MAX_TASK_DIST_SQR) {
                    continue;
                }
                if (!(level.getBlockEntity(p) instanceof PotteryWheelBlockEntity wheel)) {
                    continue;
                }
                int units = wheel.clayUnits();
                boolean ready = units > 0 && !PotteryWheelBlockEntity.productFor(units).isEmpty();
                // 三轮上三份泥这种尴尬量：不碰，留给玩家自己加或刮
                if (units > 0 && !ready) {
                    continue;
                }
                if (!ready && this.findStoreWithItem(l, level, s -> PotteryWheelBlockEntity.isClay(s)
                        && StoragePitMouthBlockEntity.isStorable(s)) == null) {
                    continue;
                }
                list.add(new Candidate(p, WorkKind.POTTERY, p.distSqr(origin) + (ready ? 70.0D : 330.0D)));
            }
        }
        // 取材：割草搓纤维（有每日配额、仓里够用就先不割）；捡村域地上掉的韧枝
        if (l.fiberQuotaLeft(level) > 0
                && this.totalStored(l, level, LoomBlockEntity::isFiber) < FIBER_STOCK_CAP) {
            for (BlockPos p : l.grasses()) {
                if (l.isTargetedByOther(p, me) || p.distSqr(origin) > MAX_TASK_DIST_SQR) {
                    continue;
                }
                list.add(new Candidate(p, WorkKind.GATHER_FIBER, p.distSqr(origin) + 150.0D));
            }
        }
        for (BlockPos p : l.branches()) {
            if (l.isTargetedByOther(p, me) || p.distSqr(origin) > MAX_TASK_DIST_SQR) {
                continue;
            }
            list.add(new Candidate(p, WorkKind.GATHER_BRANCH, p.distSqr(origin) + 130.0D));
        }
        list.sort(Comparator.comparingDouble(Candidate::score));
        for (Candidate c : list) {
            if (this.tryStart(l, level, c.kind(), c.pos())) {
                return true;
            }
        }
        return false;
    }

    private boolean tryStart(VillagerLedger l, ServerLevel level, WorkKind workKind, BlockPos pos) {
        UUID me = this.villager.getUUID();
        switch (workKind) {
            case POUND_GRAIN -> {
                if (!(level.getBlockEntity(pos) instanceof StoneMortarBlockEntity mortar) || mortar.wet()) {
                    return false;
                }
                boolean ongoing = mortar.hasGrainJob();
                if (!ongoing && !mortar.isEmpty()) {
                    return false;
                }
                BlockPos stand = findStand(level, pos);
                if (stand == null) {
                    return false;
                }
                if (ongoing) {
                    if (!l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.state = State.GO_TARGET;
                } else {
                    BlockPos store = this.findStoreWithItem(l, level,
                            s -> StoneMortarBlockEntity.isGrainInput(s) && StoragePitMouthBlockEntity.isStorable(s));
                    if (store == null) {
                        return false;
                    }
                    BlockPos storeStand = findStand(level, store);
                    if (storeStand == null) {
                        return false;
                    }
                    if (!l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.storePos = store;
                    this.storeStand = storeStand;
                    this.state = State.GO_STORE;
                }
                this.target = pos;
                this.standPos = stand;
                this.kind = workKind;
                this.villager.setWorkKind(workKind);
                return true;
            }
            case FEED_TROUGH -> {
                if (!(level.getBlockEntity(pos) instanceof WoodTroughBlockEntity trough)
                        || trough.getFeedCount() >= FEED_TRIGGER) {
                    return false;
                }
                BlockPos stand = findStand(level, pos);
                if (stand == null) {
                    return false;
                }
                ItemStack sample = trough.getFeed().isEmpty() ? ItemStack.EMPTY : trough.getFeed().copyWithCount(1);
                BlockPos store = this.findStoreWithItem(l, level, s -> WoodTroughBlockEntity.isFeed(s)
                        && (sample.isEmpty() || ItemStack.isSameItemSameTags(s.copyWithCount(1), sample)));
                if (store == null) {
                    return false;
                }
                BlockPos storeStand = findStand(level, store);
                if (storeStand == null) {
                    return false;
                }
                if (!l.reserve(pos, workKind, me)) {
                    return false;
                }
                this.feedSample = sample;
                this.storePos = store;
                this.storeStand = storeStand;
                this.target = pos;
                this.standPos = stand;
                this.kind = workKind;
                this.villager.setWorkKind(workKind);
                this.state = State.GO_STORE;
                return true;
            }
            case HARVEST -> {
                BlockState st = level.getBlockState(pos);
                if (!(st.getBlock() instanceof XiaCropBlock) || !XiaCropBlock.isMature(st)) {
                    return false;
                }
                BlockPos stand = findStand(level, pos);
                if (stand == null) {
                    return false;
                }
                if (!l.reserve(pos, workKind, me)) {
                    return false;
                }
                this.target = pos;
                this.standPos = stand;
                this.kind = workKind;
                this.villager.setWorkKind(workKind);
                this.state = State.GO_TARGET;
                return true;
            }
            case WEAVE -> {
                if (!(level.getBlockEntity(pos) instanceof LoomBlockEntity loom)) {
                    return false;
                }
                BlockPos stand = findStand(level, pos);
                if (stand == null) {
                    return false;
                }
                boolean ready = loom.fiberCount() >= LoomBlockEntity.FIBER_PER_WEAVE;
                if (!ready) {
                    if (loom.fiberCount() >= LoomBlockEntity.MAX_FIBER) {
                        return false;
                    }
                    BlockPos store = this.findStoreWithItem(l, level, s -> LoomBlockEntity.isFiber(s)
                            && StoragePitMouthBlockEntity.isStorable(s));
                    if (store == null) {
                        return false;
                    }
                    BlockPos storeStand = findStand(level, store);
                    if (storeStand == null || !l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.storePos = store;
                    this.storeStand = storeStand;
                    this.state = State.GO_STORE;
                } else {
                    if (!l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.state = State.GO_TARGET;
                }
                this.target = pos;
                this.standPos = stand;
                this.kind = workKind;
                this.villager.setWorkKind(workKind);
                return true;
            }
            case GRIND -> {
                if (!(level.getBlockEntity(pos) instanceof QuernBlockEntity quern) || !quern.hasUpperPart()) {
                    return false;
                }
                BlockPos stand = findStand(level, pos);
                if (stand == null) {
                    return false;
                }
                if (quern.hasItem()) {
                    if (!l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.state = State.GO_TARGET;
                } else {
                    BlockPos store = this.findStoreWithItem(l, level, s -> QuernBlockEntity.isGrindable(s)
                            && StoragePitMouthBlockEntity.isStorable(s));
                    if (store == null) {
                        return false;
                    }
                    BlockPos storeStand = findStand(level, store);
                    if (storeStand == null || !l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.storePos = store;
                    this.storeStand = storeStand;
                    this.state = State.GO_STORE;
                }
                this.target = pos;
                this.standPos = stand;
                this.kind = workKind;
                this.villager.setWorkKind(workKind);
                return true;
            }
            case CARPENTRY -> {
                if (!(level.getBlockEntity(pos) instanceof CarpentryStumpBlockEntity stump)) {
                    return false;
                }
                BlockPos stand = findStand(level, pos);
                if (stand == null) {
                    return false;
                }
                if (!stump.storedItem().isEmpty()) {
                    if (!l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.state = State.GO_TARGET;
                } else {
                    BlockPos store = this.findStoreWithItem(l, level, s -> CarpentryStumpBlock.isPlaceable(s)
                            && StoragePitMouthBlockEntity.isStorable(s));
                    if (store == null) {
                        return false;
                    }
                    BlockPos storeStand = findStand(level, store);
                    if (storeStand == null || !l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.storePos = store;
                    this.storeStand = storeStand;
                    this.state = State.GO_STORE;
                }
                this.target = pos;
                this.standPos = stand;
                this.kind = workKind;
                this.villager.setWorkKind(workKind);
                return true;
            }
            case POTTERY -> {
                if (!(level.getBlockEntity(pos) instanceof PotteryWheelBlockEntity wheel)) {
                    return false;
                }
                int units = wheel.clayUnits();
                boolean ready = units > 0 && !PotteryWheelBlockEntity.productFor(units).isEmpty();
                if (units > 0 && !ready) {
                    return false;
                }
                if (this.findRackWithRoom(l, level) == null) {
                    return false;
                }
                BlockPos stand = findStand(level, pos);
                if (stand == null) {
                    return false;
                }
                if (ready) {
                    if (!l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.state = State.GO_TARGET;
                } else {
                    BlockPos store = this.findStoreWithItem(l, level, s -> PotteryWheelBlockEntity.isClay(s)
                            && StoragePitMouthBlockEntity.isStorable(s));
                    if (store == null) {
                        return false;
                    }
                    BlockPos storeStand = findStand(level, store);
                    if (storeStand == null || !l.reserve(pos, workKind, me)) {
                        return false;
                    }
                    this.storePos = store;
                    this.storeStand = storeStand;
                    this.state = State.GO_STORE;
                }
                this.target = pos;
                this.standPos = stand;
                this.kind = workKind;
                this.villager.setWorkKind(workKind);
                return true;
            }
            case GATHER_FIBER -> {
                if (!VillagerLedger.isGatherableFiber(level, pos) || l.fiberQuotaLeft(level) <= 0) {
                    return false;
                }
                BlockPos stand = findStand(level, pos);
                if (stand == null) {
                    return false;
                }
                if (!l.reserve(pos, workKind, me)) {
                    return false;
                }
                this.target = pos;
                this.standPos = stand;
                this.kind = workKind;
                this.villager.setWorkKind(workKind);
                this.state = State.GO_TARGET;
                return true;
            }
            case GATHER_BRANCH -> {
                if (VillagerLedger.findBranchNear(level, pos, 2.0D) == null) {
                    return false;
                }
                BlockPos stand = isStandable(level, pos) ? pos : findStand(level, pos);
                if (stand == null) {
                    return false;
                }
                if (!l.reserve(pos, workKind, me)) {
                    return false;
                }
                this.target = pos;
                this.standPos = stand;
                this.kind = workKind;
                this.villager.setWorkKind(workKind);
                this.state = State.GO_TARGET;
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    // ---------------------------------------------------------------- 走路

    /**
     * 走向某个站脚位置：1 = 到了，0 = 还在走 / 正在歇脚，-1 = 试了几次走不到放弃。
     */
    private int walkTo(BlockPos stand) {
        if (this.isAt(stand)) {
            this.villager.getNavigation().stop();
            return 1;
        }
        boolean walking = this.villager.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5D;
        if (this.villager.tickMovementPause(walking)) {
            this.villager.getNavigation().stop();
            return 0;
        }
        if (!this.villager.getNavigation().isInProgress()) {
            if (++this.idleWalkTicks > 50) {
                this.idleWalkTicks = 0;
                if (++this.tries > MAX_TRIES) {
                    return -1;
                }
            }
        } else {
            this.idleWalkTicks = 0;
        }
        if (--this.repathTicks <= 0) {
            this.repathTicks = 25;
            this.villager.getNavigation().moveTo(stand.getX() + 0.5D, stand.getY(), stand.getZ() + 0.5D,
                    WORK_SPEED * this.villager.speedFactor());
        }
        return 0;
    }

    private boolean isAt(BlockPos pos) {
        return this.villager.horizontalDistSqr(pos) < 1.6D && Math.abs(this.villager.getY() - pos.getY()) < 1.4D;
    }

    /** 找动手时该站的相邻格：同层优先，其次高一格（目标在田埂/围栏上时）；八向都可。 */
    @Nullable
    public static BlockPos findStand(ServerLevel level, BlockPos target) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos s = target.offset(dx, dy, dz);
                    if (level.isOutsideBuildHeight(s) || !level.isLoaded(s)) {
                        continue;
                    }
                    if (!isStandable(level, s)) {
                        continue;
                    }
                    double d = s.distSqr(target);
                    if (d < bestD) {
                        bestD = d;
                        best = s.immutable();
                    }
                }
            }
        }
        return best;
    }

    private static boolean isStandable(ServerLevel level, BlockPos s) {
        BlockState at = level.getBlockState(s);
        if (!at.getCollisionShape(level, s).isEmpty()) {
            return false;
        }
        BlockPos below = s.below();
        BlockState floor = level.getBlockState(below);
        return !floor.getCollisionShape(level, below).isEmpty();
    }

    // ---------------------------------------------------------------- 到仓取料

    private void onReachStore(ServerLevel level) {
        if (this.storePos == null || !(level.getBlockEntity(this.storePos) instanceof StoragePitMouthBlockEntity pit)) {
            this.abortTask();
            return;
        }
        switch (this.kind) {
            case POUND_GRAIN -> {
                ItemStack got = pit.extract(
                        s -> StoneMortarBlockEntity.isGrainInput(s) && StoragePitMouthBlockEntity.isStorable(s), 1);
                if (got.isEmpty()) {
                    this.abortTask();
                    return;
                }
                this.villager.addCarried(got);
            }
            case FEED_TROUGH -> {
                BlockEntity tbe = this.target == null ? null : level.getBlockEntity(this.target);
                if (!(tbe instanceof WoodTroughBlockEntity trough)) {
                    this.abortTask();
                    return;
                }
                int room = WoodTroughBlockEntity.CAPACITY - trough.getFeedCount();
                if (trough.getFeedCount() >= FEED_TRIGGER || room <= 0) {
                    this.abortTask();
                    return;
                }
                int want = Math.min(FEED_TRIPS, room);
                ItemStack got = pit.extract(this.feedFilter(), want);
                if (got.isEmpty()) {
                    this.abortTask();
                    return;
                }
                this.villager.addCarried(got);
            }
            case WEAVE -> {
                if (!(this.target != null
                        && level.getBlockEntity(this.target) instanceof LoomBlockEntity loom)) {
                    this.abortTask();
                    return;
                }
                int want = LoomBlockEntity.MAX_FIBER - loom.fiberCount();
                if (want <= 0) {
                    this.abortTask();
                    return;
                }
                ItemStack got = pit.extract(LoomBlockEntity::isFiber, want);
                if (got.isEmpty()) {
                    this.abortTask();
                    return;
                }
                this.villager.addCarried(got);
            }
            case GRIND -> {
                ItemStack got = pit.extract(s -> QuernBlockEntity.isGrindable(s)
                        && StoragePitMouthBlockEntity.isStorable(s), 1);
                if (got.isEmpty()) {
                    this.abortTask();
                    return;
                }
                this.villager.addCarried(got);
            }
            case CARPENTRY -> {
                ItemStack got = pit.extract(s -> CarpentryStumpBlock.isPlaceable(s)
                        && StoragePitMouthBlockEntity.isStorable(s), 1);
                if (got.isEmpty()) {
                    this.abortTask();
                    return;
                }
                this.villager.addCarried(got);
            }
            case POTTERY -> {
                if (!(this.target != null
                        && level.getBlockEntity(this.target) instanceof PotteryWheelBlockEntity wheel)) {
                    this.abortTask();
                    return;
                }
                if (wheel.clayUnits() > 0) {
                    // 到达前已有人给轮上按了泥：手里的泥带回去，只接着拉轮上的
                    break;
                }
                int available = pit.countMatching(PotteryWheelBlockEntity::isClay);
                // 成器的泥量只有 1 / 2 / 4 / 5 份，三份不成器：按能凑出的最大成器量取
                int units = 0;
                for (int c : new int[]{5, 4, 2, 1}) {
                    if (c <= available) {
                        units = c;
                        break;
                    }
                }
                if (units <= 0) {
                    this.abortTask();
                    return;
                }
                ItemStack got = pit.extract(PotteryWheelBlockEntity::isClay, units);
                if (got.isEmpty()) {
                    this.abortTask();
                    return;
                }
                this.villager.addCarried(got);
            }
            default -> {
                this.abortTask();
                return;
            }
        }
        this.state = State.GO_TARGET;
        this.tries = 0;
        this.idleWalkTicks = 0;
        this.repathTicks = 0;
    }

    private Predicate<ItemStack> feedFilter() {
        ItemStack sample = this.feedSample;
        return s -> WoodTroughBlockEntity.isFeed(s)
                && (sample.isEmpty() || ItemStack.isSameItemSameTags(s.copyWithCount(1), sample));
    }

    // ---------------------------------------------------------------- 到岗动手

    private void onReachTarget(ServerLevel level) {
        if (this.kind == WorkKind.DEPOSIT) {
            this.depositCarried(level);
            this.finishTask();
            return;
        }
        if (this.kind == WorkKind.RACK_LOAD) {
            this.loadRack(level);
            return;
        }
        if (this.target == null || !this.validateTarget()) {
            this.abortTask();
            return;
        }
        switch (this.kind) {
            case POUND_GRAIN -> {
                if (!(level.getBlockEntity(this.target) instanceof StoneMortarBlockEntity mortar)) {
                    this.abortTask();
                    return;
                }
                if (mortar.isEmpty()) {
                    ItemStack grain = this.villager.removeCarried(StoneMortarBlockEntity::isGrainInput, 1);
                    if (grain.isEmpty()) {
                        this.abortTask();
                        return;
                    }
                    if (!mortar.canAccept(grain)) {
                        this.villager.addCarried(grain);
                        this.abortTask();
                        return;
                    }
                    mortar.insert(grain);
                }
            }
            case WEAVE -> {
                if (!(level.getBlockEntity(this.target) instanceof LoomBlockEntity loom)) {
                    this.abortTask();
                    return;
                }
                // 把怀里带来的草纤维一份一份挂上经架（满了就留手里，回头放回仓）
                while (loom.fiberCount() < LoomBlockEntity.MAX_FIBER) {
                    ItemStack fiber = this.villager.removeCarried(LoomBlockEntity::isFiber, 1);
                    if (fiber.isEmpty()) {
                        break;
                    }
                    if (!loom.addFiber()) {
                        this.villager.addCarried(fiber);
                        break;
                    }
                }
                this.villager.syncCarried();
            }
            case GRIND -> {
                if (!(level.getBlockEntity(this.target) instanceof QuernBlockEntity quern)) {
                    this.abortTask();
                    return;
                }
                if (!quern.hasItem()) {
                    ItemStack grain = this.villager.removeCarried(s -> QuernBlockEntity.isGrindable(s)
                            && StoragePitMouthBlockEntity.isStorable(s), 1);
                    if (grain.isEmpty()) {
                        this.abortTask();
                        return;
                    }
                    if (!quern.insertItem(grain)) {
                        this.villager.addCarried(grain);
                        this.abortTask();
                        return;
                    }
                }
            }
            case CARPENTRY -> {
                if (!(level.getBlockEntity(this.target) instanceof CarpentryStumpBlockEntity stump)) {
                    this.abortTask();
                    return;
                }
                if (stump.storedItem().isEmpty()) {
                    ItemStack mat = this.villager.removeCarried(s -> CarpentryStumpBlock.isPlaceable(s)
                            && StoragePitMouthBlockEntity.isStorable(s), 1);
                    if (mat.isEmpty()) {
                        this.abortTask();
                        return;
                    }
                    if (!stump.insertItem(mat)) {
                        this.villager.addCarried(mat);
                        this.abortTask();
                        return;
                    }
                }
            }
            case POTTERY -> {
                if (!(level.getBlockEntity(this.target) instanceof PotteryWheelBlockEntity wheel)) {
                    this.abortTask();
                    return;
                }
                if (wheel.clayUnits() <= 0) {
                    while (wheel.clayUnits() < PotteryWheelBlockEntity.MAX_CLAY) {
                        ItemStack clay = this.villager.removeCarried(PotteryWheelBlockEntity::isClay, 1);
                        if (clay.isEmpty()) {
                            break;
                        }
                        if (!wheel.addClay()) {
                            this.villager.addCarried(clay);
                            break;
                        }
                    }
                    this.villager.syncCarried();
                }
                if (wheel.clayUnits() <= 0
                        || PotteryWheelBlockEntity.productFor(wheel.clayUnits()).isEmpty()) {
                    // 泥量不成器型（或没按上泥）：不硬拉，剩下的抱回去
                    this.abortTask();
                    return;
                }
            }
            default -> {
            }
        }
        this.state = State.WORK;
        this.burstLeft = WORK_BURST;
        this.burstDone = 0;
        this.burstsStarted = 1;
        this.glanceTicks = 0;
        this.glanceCooldown = 60 + this.random.nextInt(80);
        this.villager.faceTowards(this.target);
    }

    private void tickWork() {
        if (this.target == null) {
            this.abortTask();
            return;
        }
        this.villager.getNavigation().stop();
        BlockPos focus = this.target;
        this.villager.getLookControl().setLookAt(focus.getX() + 0.5D, focus.getY() + 0.5D, focus.getZ() + 0.5D,
                30.0F, 30.0F);
        // 有人凑近：抬头看一眼，手停下（不丢进度）
        if (this.glanceTicks > 0) {
            this.glanceTicks--;
            return;
        }
        if (this.glanceCooldown > 0) {
            this.glanceCooldown--;
        }
        if (this.glanceCooldown <= 0 && this.villager.getTarget() == null) {
            Player player = this.villager.level().getNearestPlayer(this.villager, GLANCE_RANGE);
            if (player != null && !player.isSpectator()) {
                this.glanceTicks = 8;
                this.glanceCooldown = GLANCE_COOLDOWN + this.random.nextInt(80);
                this.villager.setWorking(false);
                this.villager.getLookControl().setLookAt(player, 30.0F, 30.0F);
                return;
            }
        }
        // 目标在动手之前被人抢了（玩家先割了/槽满了/臼被泼水）：停下重新评估
        if (!this.validateTarget()) {
            this.abortTask();
            return;
        }
        if (!this.villager.isWorking()) {
            this.villager.startStationWork(this.burstLeft);
        }
        this.burstLeft--;
        int phase = this.villager.getWorkAnimPhase();
        if (phase == 8 || phase == 23) {
            this.villager.spawnWorkParticles();
            this.onStrike(phase);
        }
        if (this.burstLeft <= 0) {
            this.burstDone++;
            if (this.burstDone < this.burstsNeeded()) {
                this.burstLeft = WORK_BURST;
                this.villager.startStationWork(this.burstLeft);
            } else {
                this.villager.setWorking(false);
                this.onBurstsDone();
            }
        }
    }

    private int burstsNeeded() {
        if (this.kind == WorkKind.GATHER_FIBER) {
            // 一把一把薅：怀里够一趟了、配额用完了、或这丛草已经没了就收手（其余交给 onBurstsDone）
            if (this.fiberCarried() >= FIBER_TRIP) {
                return this.burstDone;
            }
            if (this.ledger == null || this.target == null
                    || !(this.villager.level() instanceof ServerLevel level)) {
                return this.burstDone;
            }
            if (this.ledger.fiberQuotaLeft(level) <= 0 || !VillagerLedger.isGatherableFiber(level, this.target)) {
                return this.burstDone;
            }
            return this.burstDone + 1;
        }
        if (this.kind != WorkKind.CARPENTRY && this.kind != WorkKind.WEAVE
                && this.kind != WorkKind.GRIND && this.kind != WorkKind.POTTERY) {
            return switch (this.kind) {
                case HARVEST, POUND_GRAIN -> 2;
                default -> 1;
            };
        }
        if (this.target == null || !(this.villager.level() instanceof ServerLevel level)) {
            return 1;
        }
        // 加工类的活一轮一轮来：只要器具上还有得干就得再起一轮（抬头看人会把动作循环从头播，每轮可能少落一下）
        return switch (this.kind) {
            case CARPENTRY -> (level.getBlockEntity(this.target) instanceof CarpentryStumpBlockEntity stump
                    && stump.holdsLog()) ? 2 : 1;
            case WEAVE -> (level.getBlockEntity(this.target) instanceof LoomBlockEntity loom
                    && loom.fiberCount() >= LoomBlockEntity.FIBER_PER_WEAVE
                    && loom.wefts() < LoomBlockEntity.WEAVES_NEEDED) ? 2 : 1;
            case GRIND -> (level.getBlockEntity(this.target) instanceof QuernBlockEntity quern
                    && quern.hasItem()) ? 2 : 1;
            case POTTERY -> {
                if (level.getBlockEntity(this.target) instanceof PotteryWheelBlockEntity wheel) {
                    int u = wheel.clayUnits();
                    yield (u > 0 && !PotteryWheelBlockEntity.productFor(u).isEmpty()) ? 2 : 1;
                }
                yield 1;
            }
            default -> 1;
        };
    }

    /** 每一锤落下时真正发生的事（与动画相位对齐：两声在相位 8 与 23）。 */
    private void onStrike(int phase) {
        if (this.target == null) {
            return;
        }
        ServerLevel level = (ServerLevel) this.villager.level();
        switch (this.kind) {
            case HARVEST -> {
                if (phase == 8) {
                    level.playSound(null, this.target, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.7F,
                            0.9F + this.random.nextFloat() * 0.2F);
                }
            }
            case POUND_GRAIN -> {
                if (level.getBlockEntity(this.target) instanceof StoneMortarBlockEntity mortar) {
                    List<ItemStack> out = mortar.poundOnce();
                    for (ItemStack stack : out) {
                        this.villager.addCarried(stack);
                    }
                }
            }
            case WEAVE -> {
                if (level.getBlockEntity(this.target) instanceof LoomBlockEntity loom) {
                    ItemStack cloth = loom.weaveOnce();
                    if (!cloth.isEmpty()) {
                        this.villager.addCarried(cloth);
                    }
                }
            }
            case GRIND -> {
                if (level.getBlockEntity(this.target) instanceof QuernBlockEntity quern && quern.hasUpperPart()) {
                    ItemStack out = quern.crankOnce();
                    if (!out.isEmpty()) {
                        this.villager.addCarried(out);
                    }
                }
            }
            case CARPENTRY -> {
                if (level.getBlockEntity(this.target) instanceof CarpentryStumpBlockEntity stump) {
                    if (stump.holdsLog()) {
                        int need = CarpentryStumpBlockEntity.CHOPS_FOR_BOARDS;
                        int done = Math.min(stump.addChop(false), need);
                        level.playSound(null, this.target, SoundEvents.AXE_STRIP, SoundSource.BLOCKS,
                                0.75F, 0.95F - 0.07F * done);
                        if (done >= need) {
                            for (ItemStack p : stump.splitLog(false)) {
                                this.villager.addCarried(p);
                            }
                        }
                    } else if (stump.holdsBranch()) {
                        for (ItemStack p : stump.shaveBranch()) {
                            this.villager.addCarried(p);
                        }
                        level.playSound(null, this.target, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.8F, 1.4F);
                    }
                }
            }
            case POTTERY -> {
                if (level.getBlockEntity(this.target) instanceof PotteryWheelBlockEntity wheel) {
                    ItemStack out = wheel.pullOnce();
                    if (!out.isEmpty()) {
                        this.villager.addCarried(out);
                    }
                }
            }
            case GATHER_FIBER -> {
                if (this.ledger == null || this.fiberCarried() >= FIBER_TRIP) {
                    break;
                }
                if (!BlockInteractionHandler.pluckGrassFiber(level, this.target)) {
                    break;
                }
                this.ledger.consumeFiberQuota(level);
                this.villager.addCarried(new ItemStack(ModItems.GRASS_FIBER.get()));
            }
            default -> {
            }
        }
    }

    private void onBurstsDone() {
        if (!(this.villager.level() instanceof ServerLevel level)) {
            this.abortTask();
            return;
        }
        switch (this.kind) {
            case HARVEST -> this.doHarvest(level);
            case FEED_TROUGH -> this.doFeed(level);
            case GATHER_BRANCH -> this.collectBranches(level);
            case POUND_GRAIN -> {
                // 抬头看人会把动作循环从头播，每一轮可能少落一下：臼里还没捣够就再补一轮
                if (level.getBlockEntity(this.target) instanceof StoneMortarBlockEntity mortar
                        && mortar.hasGrainJob()) {
                    if (this.burstsStarted >= 8) {
                        this.abortTask();
                        return;
                    }
                    this.burstDone = 0;
                    this.burstLeft = WORK_BURST;
                    this.burstsStarted++;
                    this.villager.startStationWork(this.burstLeft);
                    return;
                }
            }
            default -> {
            }
        }
        this.villager.setWorkKind(WorkKind.NONE);
        this.releaseClaim();
        if (this.villager.hasCarried()) {
            this.beginDeposit(level);
        } else {
            this.finishTask();
        }
    }

    // ---------------------------------------------------------------- 取材：割草搓纤维 / 捡地上的韧枝

    private int fiberCarried() {
        int n = 0;
        for (ItemStack s : this.villager.getCarriedStacks()) {
            if (!s.isEmpty() && s.is(ModItems.GRASS_FIBER.get())) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** 村里所有窖口仓里符合条件的物品总数（判断仓里存量够不够了）。 */
    private int totalStored(VillagerLedger l, ServerLevel level, Predicate<ItemStack> filter) {
        int total = 0;
        for (BlockPos p : l.pits()) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof StoragePitMouthBlockEntity pit) {
                total += pit.countMatching(filter);
            }
        }
        return total;
    }

    /** 把脚边地上躺着的韧枝捡进怀里（一趟最多 BRANCH_TRIP 根；捡的是真实掉落地上的物品实体）。 */
    private void collectBranches(ServerLevel level) {
        BlockPos t = this.target;
        if (t == null) {
            return;
        }
        int already = 0;
        for (ItemStack s : this.villager.getCarriedStacks()) {
            if (!s.isEmpty() && s.is(ModItems.FLEXIBLE_BRANCH.get())) {
                already += s.getCount();
            }
        }
        int room = BRANCH_TRIP - already;
        for (int i = 0; i < 8 && room > 0; i++) {
            ItemEntity item = VillagerLedger.findBranchNear(level, t, 2.5D);
            if (item == null) {
                break;
            }
            ItemStack onGround = item.getItem();
            int take = Math.min(room, onGround.getCount());
            if (take <= 0) {
                break;
            }
            ItemStack picked = onGround.split(take);
            this.villager.addCarried(picked);
            room -= take;
            if (onGround.isEmpty()) {
                item.discard();
            } else {
                item.setItem(onGround.copy());
            }
            level.playSound(null, item.getX(), item.getY(), item.getZ(), SoundEvents.ITEM_PICKUP,
                    SoundSource.PLAYERS, 0.2F, 1.0F + this.random.nextFloat() * 0.4F);
        }
    }

    // ---------------------------------------------------------------- 割庄稼 + 补种

    private void doHarvest(ServerLevel level) {
        BlockPos t = this.target;
        if (t == null) {
            return;
        }
        int harvested = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = t.offset(dx, 0, dz);
                BlockState st = level.getBlockState(p);
                if (!(st.getBlock() instanceof XiaCropBlock crop) || !XiaCropBlock.isMature(st)) {
                    continue;
                }
                XiaCropBlock.Kind cropKind = crop.getKind();
                List<ItemStack> drops = Block.getDrops(st, level, p, null, this.villager, ItemStack.EMPTY);
                // 先在收成里留一粒自己的种子，割完立刻回种同一块田
                ItemStack replantSeed = ItemStack.EMPTY;
                if (level.getBlockState(p.below()).is(Blocks.FARMLAND)) {
                    for (ItemStack d : drops) {
                        if (d.is(cropKind.seed.get())) {
                            replantSeed = d.split(1);
                            break;
                        }
                    }
                }
                level.destroyBlock(p, false);
                if (!replantSeed.isEmpty()) {
                    level.setBlock(p, crop.defaultBlockState().setValue(XiaCropBlock.AGE, 0), 3);
                }
                for (ItemStack d : drops) {
                    if (!d.isEmpty()) {
                        this.villager.addCarried(d);
                    }
                }
                harvested++;
            }
        }
        if (harvested > 0) {
            level.playSound(null, t, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 0.7F,
                    0.9F + this.random.nextFloat() * 0.2F);
        }
        this.villager.getCarriedStacks().removeIf(ItemStack::isEmpty);
        this.villager.syncCarried();
    }

    // ---------------------------------------------------------------- 添料

    private void doFeed(ServerLevel level) {
        BlockPos t = this.target;
        if (t == null) {
            return;
        }
        if (!(level.getBlockEntity(t) instanceof WoodTroughBlockEntity trough)) {
            return;
        }
        Predicate<ItemStack> filter = this.feedFilter();
        for (ItemStack stack : this.villager.getCarriedStacks()) {
            if (stack.isEmpty() || !filter.test(stack)) {
                continue;
            }
            int moved = trough.insert(stack);
            if (moved > 0) {
                level.playSound(null, t, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.6F, 1.0F);
            }
            break;
        }
        this.villager.getCarriedStacks().removeIf(ItemStack::isEmpty);
        this.villager.syncCarried();
    }

    // ---------------------------------------------------------------- 回仓

    /**
     * 怀里有东西时安排去处：还湿着的青坯先上阴凉的空晾架，其余的送回能收得下的窖口。
     *
     * @return 是否安排出了下一步（false = 没地方放/走不到，已收尾，东西仍抱在怀里）
     */
    private boolean beginDeposit(ServerLevel level) {
        this.releaseClaim();
        this.villager.setWorking(false);
        this.villager.setWorkKind(WorkKind.NONE);
        if (this.villager.hasCarried() && this.carriedHasGreenware()) {
            BlockPos rack = this.findRackWithRoom(this.ledger, level);
            if (rack != null && this.ledger != null
                    && this.ledger.reserve(rack, WorkKind.RACK_LOAD, this.villager.getUUID())) {
                BlockPos stand = findStand(level, rack);
                if (stand != null) {
                    this.kind = WorkKind.RACK_LOAD;
                    this.villager.setWorkKind(WorkKind.RACK_LOAD);
                    this.target = rack;
                    this.standPos = stand;
                    this.state = State.GO_TARGET;
                    this.tries = 0;
                    this.idleWalkTicks = 0;
                    this.repathTicks = 0;
                    return true;
                }
                this.releaseClaim();
            }
            // 青坯没处上的时候，怀里若是还有能入仓的东西，先把那些放下
            if (!this.carriedHasPitGood()) {
                this.finishTask();
                return false;
            }
        }
        this.kind = WorkKind.DEPOSIT;
        this.villager.setWorkKind(WorkKind.DEPOSIT);
        BlockPos pit = this.findStoreWithRoom(this.ledger, level);
        if (pit == null) {
            // 村里没有收得下的仓：先抱着，下次再来，不凭空丢掉
            this.finishTask();
            return false;
        }
        BlockPos stand = findStand(level, pit);
        if (stand == null) {
            this.finishTask();
            return false;
        }
        this.target = pit;
        this.storePos = pit;
        this.standPos = stand;
        this.state = State.GO_TARGET;
        this.tries = 0;
        this.idleWalkTicks = 0;
        this.repathTicks = 0;
        return true;
    }

    /** 到晾架了：把怀里还湿着的陶坯逐件摆到空槽里，摆不下的接着找别处。 */
    private void loadRack(ServerLevel level) {
        BlockPos t = this.target;
        if (!(t != null && level.getBlockEntity(t) instanceof DryingRackBlockEntity rack)) {
            this.abortTask();
            return;
        }
        int placed = 0;
        for (ItemStack stack : this.villager.getCarriedStacks()) {
            if (stack.isEmpty() || !DryingRackBlockEntity.isGreenwareItem(stack)) {
                continue;
            }
            while (!stack.isEmpty() && rack.insertItem(stack)) {
                placed++;
            }
            if (rack.isFull()) {
                break;
            }
        }
        this.villager.getCarriedStacks().removeIf(ItemStack::isEmpty);
        this.villager.syncCarried();
        if (placed > 0) {
            level.playSound(null, t, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6F,
                    1.0F + this.random.nextFloat() * 0.1F);
        }
        this.releaseClaim();
        this.villager.setWorkKind(WorkKind.NONE);
        if (this.villager.hasCarried()) {
            // 还抱着东西：能继续安置就接着走（下一处晾架，或把其余东西送回仓）
            if (this.beginDeposit(level)) {
                return;
            }
        } else {
            this.finishTask();
        }
    }

    private boolean carriedHasGreenware() {
        for (ItemStack s : this.villager.getCarriedStacks()) {
            if (!s.isEmpty() && DryingRackBlockEntity.isGreenwareItem(s)) {
                return true;
            }
        }
        return false;
    }

    private boolean carriedHasPitGood() {
        for (ItemStack s : this.villager.getCarriedStacks()) {
            if (!s.isEmpty() && StoragePitMouthBlockEntity.isStorable(s)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 找一处能安全阴干青坯的空晾架：头顶必须有遮挡（棚顶/屋檐/室内），露天的不算——
     * 晾架 6000 tick 到点时若正逢白天且露天，青坯会裂成废陶片，不能把村民的坯往那儿摆。
     */
    @Nullable
    private BlockPos findRackWithRoom(@Nullable VillagerLedger l, ServerLevel level) {
        if (l == null) {
            return null;
        }
        BlockPos origin = this.villager.blockPosition();
        UUID me = this.villager.getUUID();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : l.racks()) {
            if (l.isTargetedByOther(p, me)) {
                continue;
            }
            double d = p.distSqr(origin);
            if (d >= bestD || d > MAX_TASK_DIST_SQR || !level.isLoaded(p)) {
                continue;
            }
            if (!(level.getBlockEntity(p) instanceof DryingRackBlockEntity rack) || rack.getEmptySlot() < 0) {
                continue;
            }
            if (level.canSeeSky(p)) {
                continue;
            }
            best = p;
            bestD = d;
        }
        return best;
    }

    private void depositCarried(ServerLevel level) {
        List<BlockPos> pits = new ArrayList<>(this.ledger == null ? List.of() : this.ledger.pits());
        pits.sort(Comparator.comparingDouble(p -> p.distSqr(this.villager.blockPosition())));
        for (BlockPos p : pits) {
            if (!this.villager.hasCarried() || !level.isLoaded(p)) {
                continue;
            }
            if (!(level.getBlockEntity(p) instanceof StoragePitMouthBlockEntity pit)) {
                continue;
            }
            for (ItemStack stack : this.villager.getCarriedStacks()) {
                if (stack.isEmpty() || !StoragePitMouthBlockEntity.isStorable(stack) || !pit.hasRoomFor(stack)) {
                    continue;
                }
                pit.insert(stack);
            }
        }
        this.villager.getCarriedStacks().removeIf(ItemStack::isEmpty);
        this.villager.syncCarried();
    }

    // ---------------------------------------------------------------- 状态校验与收尾

    private boolean validateTarget() {
        if (this.target == null) {
            return false;
        }
        ServerLevel level = (ServerLevel) this.villager.level();
        if (!level.isLoaded(this.target)) {
            return false;
        }
        BlockState st = level.getBlockState(this.target);
        return switch (this.kind) {
            case HARVEST -> st.getBlock() instanceof XiaCropBlock && XiaCropBlock.isMature(st);
            case FEED_TROUGH -> st.is(ModBlocks.WOOD_TROUGH.get())
                    && level.getBlockEntity(this.target) instanceof WoodTroughBlockEntity trough
                    && trough.getFeedCount() < WoodTroughBlockEntity.CAPACITY;
            case POUND_GRAIN -> st.is(ModBlocks.STONE_MORTAR.get())
                    && level.getBlockEntity(this.target) instanceof StoneMortarBlockEntity mortar
                    && !mortar.wet() && (mortar.isEmpty() || mortar.hasGrainJob());
            case DEPOSIT -> st.is(ModBlocks.STORAGE_PIT_MOUTH.get());
            case WEAVE -> st.is(ModBlocks.LOOM.get()) && level.getBlockEntity(this.target) instanceof LoomBlockEntity;
            case GRIND -> st.is(ModBlocks.QUERN.get()) && level.getBlockEntity(this.target) instanceof QuernBlockEntity quern
                    && quern.hasUpperPart();
            case CARPENTRY -> st.is(ModBlocks.CARPENTRY_STUMP.get())
                    && level.getBlockEntity(this.target) instanceof CarpentryStumpBlockEntity;
            case POTTERY -> st.is(ModBlocks.POTTERY_WHEEL.get())
                    && level.getBlockEntity(this.target) instanceof PotteryWheelBlockEntity;
            case RACK_LOAD -> st.is(ModBlocks.DRYING_RACK.get())
                    && level.getBlockEntity(this.target) instanceof DryingRackBlockEntity rack
                    && rack.getEmptySlot() >= 0;
            case GATHER_FIBER -> VillagerLedger.isGatherableFiber(level, this.target);
            case GATHER_BRANCH -> VillagerLedger.findBranchNear(level, this.target, 2.0D) != null;
            default -> false;
        };
    }

    private void releaseClaim() {
        if (this.ledger != null) {
            this.ledger.release(this.villager.getUUID());
        }
    }

    /** 这件活干完了/干不下去了：收手、还活、松手站一会儿。怀里的东西不动。 */
    private void finishTask() {
        this.villager.setWorking(false);
        this.villager.setWorkKind(WorkKind.NONE);
        this.villager.getNavigation().stop();
        this.releaseClaim();
        this.state = State.DONE;
        this.cooldown = 50 + this.random.nextInt(70);
    }

    /** 中途被打断（目标消失、走不到、没料了）：收手还活，冷却短一点。 */
    private void abortTask() {
        this.villager.setWorking(false);
        this.villager.setWorkKind(WorkKind.NONE);
        this.villager.getNavigation().stop();
        this.releaseClaim();
        this.state = State.DONE;
        this.cooldown = 40 + this.random.nextInt(60);
    }

    private void reset() {
        this.state = State.DONE;
        this.kind = WorkKind.NONE;
        this.target = null;
        this.standPos = null;
        this.storePos = null;
        this.storeStand = null;
        this.feedSample = ItemStack.EMPTY;
        this.tries = 0;
        this.repathTicks = 0;
        this.idleWalkTicks = 0;
        this.burstLeft = 0;
        this.burstDone = 0;
        this.burstsStarted = 0;
        this.glanceTicks = 0;
        this.glanceCooldown = 0;
    }

    // ---------------------------------------------------------------- 仓与聚落

    @Nullable
    private BlockPos findStoreWithItem(VillagerLedger l, ServerLevel level, Predicate<ItemStack> filter) {
        BlockPos origin = this.villager.blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : l.pits()) {
            double d = p.distSqr(origin);
            if (d >= bestD || !level.isLoaded(p)) {
                continue;
            }
            if (!(level.getBlockEntity(p) instanceof StoragePitMouthBlockEntity pit)) {
                continue;
            }
            if (pit.countMatching(filter) <= 0) {
                continue;
            }
            best = p;
            bestD = d;
        }
        return best;
    }

    @Nullable
    private BlockPos findStoreWithRoom(@Nullable VillagerLedger l, ServerLevel level) {
        if (l == null) {
            return null;
        }
        BlockPos origin = this.villager.blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : l.pits()) {
            double d = p.distSqr(origin);
            if (d >= bestD || !level.isLoaded(p)) {
                continue;
            }
            if (!(level.getBlockEntity(p) instanceof StoragePitMouthBlockEntity pit)) {
                continue;
            }
            boolean room = false;
            for (ItemStack stack : this.villager.getCarriedStacks()) {
                if (!stack.isEmpty() && StoragePitMouthBlockEntity.isStorable(stack) && pit.hasRoomFor(stack)) {
                    room = true;
                    break;
                }
            }
            if (!room) {
                continue;
            }
            best = p;
            bestD = d;
        }
        return best;
    }

    /**
     * 找到（或认下）所属聚落核心。新刷出来的村民在生成时就记了所属核心；
     * 老存档里的村民没记过，就近找一个核心认下来并写回 NBT。
     */
    @Nullable
    private BlockPos resolveCore() {
        if (!(this.villager.level() instanceof ServerLevel level)) {
            return null;
        }
        BlockPos core = this.villager.getVillageCore();
        if (core != null && isCore(level, core)) {
            return core;
        }
        BlockPos origin = this.villager.blockPosition();
        int cx = origin.getX() >> 4;
        int cz = origin.getZ() >> 4;
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int ddx = -3; ddx <= 3; ddx++) {
            for (int ddz = -3; ddz <= 3; ddz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + ddx, cz + ddz);
                if (chunk == null) {
                    continue;
                }
                for (Map.Entry<BlockPos, BlockEntity> e : chunk.getBlockEntities().entrySet()) {
                    if (!(e.getValue() instanceof SettlementCoreBlockEntity)) {
                        continue;
                    }
                    double d = e.getKey().distSqr(origin);
                    if (d < bestD) {
                        bestD = d;
                        best = e.getKey().immutable();
                    }
                }
            }
        }
        if (best != null) {
            this.villager.setVillageCore(best);
        }
        return best;
    }

    private static boolean isCore(ServerLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        return st.is(ModBlocks.VILLAGE_CORE.get()) || st.is(ModBlocks.SETTLEMENT_CORE.get());
    }
}
