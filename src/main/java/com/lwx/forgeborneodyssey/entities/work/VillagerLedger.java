package com.lwx.forgeborneodyssey.entities.work;

import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlockEntity;
import com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity;
import com.lwx.forgeborneodyssey.blocks.LoomBlockEntity;
import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlockEntity;
import com.lwx.forgeborneodyssey.blocks.QuernBlockEntity;
import com.lwx.forgeborneodyssey.blocks.SoilBlock;
import com.lwx.forgeborneodyssey.blocks.StoneMortarBlockEntity;
import com.lwx.forgeborneodyssey.blocks.WoodTroughBlockEntity;
import com.lwx.forgeborneodyssey.blocks.XiaCropBlock;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.events.BlockInteractionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 聚落簿：一个聚落（村庄/定居点）核心周围「有什么活可干」的账本。
 *
 * <p>核心每 tick 滴答它一次：每 tick 只扫几列，慢慢把核心周围一圈的熟庄稼、木槽、石臼、窖口、
 * 加工器具（织机、石磨、陶轮、晾架、木工墩）登记下来，
 * 扫完一轮再整体换上去（双缓冲），所以登记簿偶尔滞后几秒，但不会读到写了一半的清单。
 * 村民借这本账用「预留」占住一个目标（同一块田/槽/臼同一时间只派一个人），干完或死了回来释放。</p>
 *
 * <p>账本只是内存里的索引：真正的状态永远以世界里的方块为准，拿起来用之前都要复核。</p>
 */
public final class VillagerLedger {

    /** 每 tick 扫多少列（一列 21 格高）。 */
    private static final int COLUMNS_PER_TICK = 96;
    private static final int Y_BELOW = 10;
    private static final int Y_ABOVE = 10;
    /** 自然村口径的半径，与 SettlementCoreBlockEntity.VILLAGE_SCAN_RADIUS 一致。 */
    private static final int VILLAGE_RADIUS = 40;
    private static final int SETTLEMENT_RADIUS = 24;
    /** 每村每天最多薅多少把草（一把 = 1 根草纤维；一丛草经得起 3 把）。采完即止，不刷新。 */
    public static final int DAILY_FIBER_QUOTA = 18;
    /** 每隔多少 tick 扫一次村域地上掉的韧枝。 */
    private static final int BRANCH_SCAN_INTERVAL = 20;

    /** 一份活的目标被谁占住了。 */
    public record Claim(BlockPos pos, WorkKind kind, UUID worker) {
    }

    private static final Map<ServerLevel, Map<Long, VillagerLedger>> LEDGERS = new WeakHashMap<>();

    private final BlockPos core;
    private final int radius;
    private final int side;
    private final int totalColumns;
    private int cursor;
    private int tickCount;

    private final List<BlockPos> crops = new ArrayList<>();
    private final List<BlockPos> troughs = new ArrayList<>();
    private final List<BlockPos> mortars = new ArrayList<>();
    private final List<BlockPos> pits = new ArrayList<>();
    private final List<BlockPos> racks = new ArrayList<>();
    private final List<BlockPos> looms = new ArrayList<>();
    private final List<BlockPos> wheels = new ArrayList<>();
    private final List<BlockPos> querns = new ArrayList<>();
    private final List<BlockPos> stumps = new ArrayList<>();
    private final List<BlockPos> grasses = new ArrayList<>();
    private final List<BlockPos> branches = new ArrayList<>();
    private final List<BlockPos> cropsNext = new ArrayList<>();
    private final List<BlockPos> troughsNext = new ArrayList<>();
    private final List<BlockPos> mortarsNext = new ArrayList<>();
    private final List<BlockPos> pitsNext = new ArrayList<>();
    private final List<BlockPos> racksNext = new ArrayList<>();
    private final List<BlockPos> loomsNext = new ArrayList<>();
    private final List<BlockPos> wheelsNext = new ArrayList<>();
    private final List<BlockPos> quernsNext = new ArrayList<>();
    private final List<BlockPos> stumpsNext = new ArrayList<>();
    private final List<BlockPos> grassesNext = new ArrayList<>();

    /** 割草配额记的是游戏内的「第几天」（level.getDayTime() / 24000）。 */
    private long quotaDay = -1L;
    private int fiberPickedToday;
    /** 薅草进度按格里算，和玩家共用 BlockInteractionHandler 的那份计数；这里不用重复记。 */

    private final Map<BlockPos, Claim> reservedBy = new HashMap<>();
    private final Map<UUID, Claim> claimOf = new HashMap<>();

    private VillagerLedger(BlockPos core, int radius) {
        this.core = core;
        this.radius = radius;
        this.side = radius * 2 + 1;
        this.totalColumns = this.side * this.side;
    }

    /** 取某个核心的账本；那格已经不是聚落/村庄核心时返回 null。 */
    public static VillagerLedger of(ServerLevel level, BlockPos core) {
        BlockState state = level.getBlockState(core);
        boolean village = state.is(ModBlocks.VILLAGE_CORE.get());
        boolean settlement = state.is(ModBlocks.SETTLEMENT_CORE.get());
        Map<Long, VillagerLedger> map = LEDGERS.computeIfAbsent(level, k -> new HashMap<>());
        if (!village && !settlement) {
            map.remove(core.asLong());
            return null;
        }
        return map.computeIfAbsent(core.asLong(),
                k -> new VillagerLedger(core.immutable(), village ? VILLAGE_RADIUS : SETTLEMENT_RADIUS));
    }

    // ---------------------------------------------------------------- 扫描

    /** 由聚落核心每 tick 调用。 */
    public void tick(ServerLevel level) {
        this.tickCount++;
        this.scan(level);
        if ((this.tickCount % BRANCH_SCAN_INTERVAL) == 0) {
            this.scanBranches(level);
        }
        if ((this.tickCount & 31) == 0) {
            this.validate(level);
        }
    }

    /** 地上掉落的韧枝（真实掉落的物品实体，被捡走就没了）。 */
    private void scanBranches(ServerLevel level) {
        this.branches.clear();
        AABB box = new AABB(this.core).inflate(this.radius, 16.0D, this.radius);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box,
                e -> !e.isRemoved() && e.getItem().is(ModItems.FLEXIBLE_BRANCH.get()))) {
            this.branches.add(item.blockPosition().immutable());
        }
    }

    /** 找某格附近地上躺着的韧枝（取最近的那一件）；没有返回 null。 */
    @Nullable
    public static ItemEntity findBranchNear(ServerLevel level, BlockPos pos, double radius) {
        AABB box = new AABB(pos).inflate(radius, 2.5D, radius);
        ItemEntity best = null;
        double bestD = Double.MAX_VALUE;
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 0.5D;
        double cz = pos.getZ() + 0.5D;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box,
                e -> !e.isRemoved() && e.getItem().is(ModItems.FLEXIBLE_BRANCH.get()))) {
            double d = item.distanceToSqr(cx, cy, cz);
            if (d < bestD) {
                bestD = d;
                best = item;
            }
        }
        return best;
    }

    /**
     * 这一格是不是村民能薅的草：一丛完整的草/蕨（高草只认下半截），长在天然地表上，
     * 而且离铺过的路、田、夯土房、村里设施至少 3 格（水平切比雪夫距离 > 2）——
     * 玩家在房前屋后自己摆的装饰草不会被动。
     */
    public static boolean isGatherableFiber(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!BlockInteractionHandler.isPluckableGrass(state)) {
            return false;
        }
        if (state.hasProperty(DoublePlantBlock.HALF)
                && state.getValue(DoublePlantBlock.HALF) != DoubleBlockHalf.LOWER) {
            return false;
        }
        BlockState below = level.getBlockState(pos.below());
        boolean naturalGround = below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.DIRT) || below.is(Blocks.COARSE_DIRT)
                || below.is(Blocks.PODZOL) || below.is(Blocks.ROOTED_DIRT) || below.is(Blocks.MOSS_BLOCK)
                || below.getBlock() instanceof SoilBlock;
        if (!naturalGround) {
            return false;
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                BlockPos n = pos.offset(dx, 0, dz);
                if (!level.hasChunkAt(n)) {
                    continue;
                }
                BlockState nb = level.getBlockState(n);
                if (nb.is(Blocks.FARMLAND) || nb.is(ModBlocks.ROAD_SOIL.get()) || nb.is(ModBlocks.RUTTED_ROAD_SOIL.get())
                        || nb.is(ModBlocks.RAMMED_EARTH.get()) || nb.is(ModBlocks.STORAGE_PIT_MOUTH.get())
                        || nb.is(ModBlocks.WOOD_TROUGH.get()) || nb.is(ModBlocks.STONE_MORTAR.get())
                        || nb.is(ModBlocks.DRYING_RACK.get()) || nb.is(ModBlocks.LOOM.get())
                        || nb.is(ModBlocks.POTTERY_WHEEL.get()) || nb.is(ModBlocks.QUERN.get())
                        || nb.is(ModBlocks.CARPENTRY_STUMP.get())) {
                    return false;
                }
            }
        }
        return true;
    }

    /** 今天还能薅几把草（每村每天 DAILY_FIBER_QUOTA 把；过了零点自动回满）。 */
    public int fiberQuotaLeft(ServerLevel level) {
        long day = level.getDayTime() / 24000L;
        if (day != this.quotaDay) {
            this.quotaDay = day;
            this.fiberPickedToday = 0;
        }
        return Math.max(0, DAILY_FIBER_QUOTA - this.fiberPickedToday);
    }

    /** 记一把薅过的草；配额用完了返回 false。 */
    public boolean consumeFiberQuota(ServerLevel level) {
        if (this.fiberQuotaLeft(level) <= 0) {
            return false;
        }
        this.fiberPickedToday++;
        return true;
    }

    private void scan(ServerLevel level) {
        if (this.cursor == 0) {
            this.cropsNext.clear();
            this.troughsNext.clear();
            this.mortarsNext.clear();
            this.pitsNext.clear();
            this.racksNext.clear();
            this.loomsNext.clear();
            this.wheelsNext.clear();
            this.quernsNext.clear();
            this.stumpsNext.clear();
            this.grassesNext.clear();
        }
        int end = Math.min(this.cursor + COLUMNS_PER_TICK, this.totalColumns);
        for (int i = this.cursor; i < end; i++) {
            int dx = i % this.side - this.radius;
            int dz = i / this.side - this.radius;
            BlockPos colBase = this.core.offset(dx, 0, dz);
            if (!level.hasChunkAt(colBase)) {
                continue;
            }
            for (int dy = -Y_BELOW; dy <= Y_ABOVE; dy++) {
                BlockPos p = colBase.offset(0, dy, 0);
                BlockState st = level.getBlockState(p);
                if (st.isAir()) {
                    continue;
                }
                Block b = st.getBlock();
                if (b instanceof XiaCropBlock) {
                    if (XiaCropBlock.isMature(st)) {
                        this.cropsNext.add(p.immutable());
                    }
                } else if (st.is(ModBlocks.WOOD_TROUGH.get())) {
                    this.troughsNext.add(p.immutable());
                } else if (st.is(ModBlocks.STONE_MORTAR.get())) {
                    this.mortarsNext.add(p.immutable());
                } else if (st.is(ModBlocks.STORAGE_PIT_MOUTH.get())) {
                    this.pitsNext.add(p.immutable());
                } else if (st.is(ModBlocks.DRYING_RACK.get())) {
                    this.racksNext.add(p.immutable());
                } else if (st.is(ModBlocks.LOOM.get())) {
                    this.loomsNext.add(p.immutable());
                } else if (st.is(ModBlocks.POTTERY_WHEEL.get())) {
                    this.wheelsNext.add(p.immutable());
                } else if (st.is(ModBlocks.QUERN.get())) {
                    this.quernsNext.add(p.immutable());
                } else if (st.is(ModBlocks.CARPENTRY_STUMP.get())) {
                    this.stumpsNext.add(p.immutable());
                } else if (isGatherableFiber(level, p)) {
                    this.grassesNext.add(p.immutable());
                }
            }
        }
        this.cursor = end;
        if (this.cursor >= this.totalColumns) {
            this.cursor = 0;
            swap(this.crops, this.cropsNext);
            swap(this.troughs, this.troughsNext);
            swap(this.mortars, this.mortarsNext);
            swap(this.pits, this.pitsNext);
            swap(this.racks, this.racksNext);
            swap(this.looms, this.loomsNext);
            swap(this.wheels, this.wheelsNext);
            swap(this.querns, this.quernsNext);
            swap(this.stumps, this.stumpsNext);
            swap(this.grasses, this.grassesNext);
        }
    }

    private static void swap(List<BlockPos> live, List<BlockPos> next) {
        live.clear();
        live.addAll(next);
        next.clear();
    }

    public BlockPos core() {
        return this.core;
    }

    /** 已登记（最近一轮扫到）的成熟作物。 */
    public List<BlockPos> crops() {
        return this.crops;
    }

    public List<BlockPos> troughs() {
        return this.troughs;
    }

    public List<BlockPos> mortars() {
        return this.mortars;
    }

    public List<BlockPos> pits() {
        return this.pits;
    }

    public List<BlockPos> racks() {
        return this.racks;
    }

    public List<BlockPos> looms() {
        return this.looms;
    }

    public List<BlockPos> wheels() {
        return this.wheels;
    }

    public List<BlockPos> querns() {
        return this.querns;
    }

    public List<BlockPos> stumps() {
        return this.stumps;
    }

    /** 已登记的、能薅的草（天然地表上、离路/田/房/设施至少 3 格的草与蕨，只记下半截）。 */
    public List<BlockPos> grasses() {
        return this.grasses;
    }

    /** 最近一次扫到的、村域地上掉落的韧枝位置。 */
    public List<BlockPos> branches() {
        return this.branches;
    }

    // ---------------------------------------------------------------- 预留

    public Claim claimOf(UUID worker) {
        return this.claimOf.get(worker);
    }

    /** 这个目标有没有被别人占住。 */
    public boolean isTargetedByOther(BlockPos pos, UUID me) {
        Claim c = this.reservedBy.get(pos);
        return c != null && !c.worker().equals(me);
    }

    /** 占住一份活；已被别人占住、或这个人自己身上还挂着一份活时返回 false。 */
    public boolean reserve(BlockPos pos, WorkKind kind, UUID me) {
        BlockPos key = pos.immutable();
        Claim existing = this.reservedBy.get(key);
        if (existing != null && !existing.worker().equals(me)) {
            return false;
        }
        if (this.claimOf.containsKey(me)) {
            return false;
        }
        Claim claim = new Claim(key, kind, me);
        this.reservedBy.put(key, claim);
        this.claimOf.put(me, claim);
        return true;
    }

    /** 干完了 / 放弃了：把这个人占的那份活还回去。 */
    public void release(UUID me) {
        Claim claim = this.claimOf.remove(me);
        if (claim != null) {
            this.reservedBy.remove(claim.pos(), claim);
        }
    }

    public int activeWorkers() {
        return this.claimOf.size();
    }

    private void validate(ServerLevel level) {
        Iterator<Map.Entry<UUID, Claim>> it = this.claimOf.entrySet().iterator();
        while (it.hasNext()) {
            Claim claim = it.next().getValue();
            BlockPos pos = claim.pos();
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (!isClaimValid(level, claim)) {
                it.remove();
                this.reservedBy.remove(pos, claim);
            }
        }
    }

    private static boolean isClaimValid(ServerLevel level, Claim claim) {
        BlockState state = level.getBlockState(claim.pos());
        switch (claim.kind()) {
            case HARVEST -> {
                return XiaCropBlock.isMature(state);
            }
            case FEED_TROUGH -> {
                BlockEntity be = level.getBlockEntity(claim.pos());
                return be instanceof WoodTroughBlockEntity trough
                        && trough.getFeedCount() < WoodTroughBlockEntity.CAPACITY;
            }
            case POUND_GRAIN -> {
                BlockEntity be = level.getBlockEntity(claim.pos());
                return be instanceof StoneMortarBlockEntity mortar && !mortar.wet()
                        && (mortar.isEmpty() || mortar.hasGrainJob());
            }
            case WEAVE -> {
                return level.getBlockEntity(claim.pos()) instanceof LoomBlockEntity;
            }
            case GRIND -> {
                return level.getBlockEntity(claim.pos()) instanceof QuernBlockEntity quern && quern.hasUpperPart();
            }
            case CARPENTRY -> {
                return level.getBlockEntity(claim.pos()) instanceof CarpentryStumpBlockEntity;
            }
            case POTTERY -> {
                return level.getBlockEntity(claim.pos()) instanceof PotteryWheelBlockEntity;
            }
            case RACK_LOAD -> {
                return level.getBlockEntity(claim.pos()) instanceof DryingRackBlockEntity rack
                        && rack.getEmptySlot() >= 0;
            }
            case GATHER_FIBER -> {
                return isGatherableFiber(level, claim.pos());
            }
            case GATHER_BRANCH -> {
                return findBranchNear(level, claim.pos(), 2.0D) != null;
            }
            default -> {
                return true;
            }
        }
    }
}
