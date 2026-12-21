package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModEntities;
import com.lwx.forgeborneodyssey.entities.XiaVillagerEntity;
import com.lwx.forgeborneodyssey.entities.XiaVillagerVariant;
import com.lwx.forgeborneodyssey.entities.work.VillagerLedger;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 聚落核心的结算逻辑：等这一块地真正加载后，把居民刷到各自草席旁边。
 *
 * <p>刷怪规则：一栋房子是一户，一户住两位成年人、最多带一个孩子，
 * 三到五栋房就是 6~10 位成年人；席子多出来的只是家具，不算床位。
 * 成年人按配额排身份——一位酋长、一位长老、一两位陶匠、大村才有一位武士，其余按男女劳力平分。
 */
public class SettlementCoreBlockEntity extends BlockEntity {

    /** 已经刷过没有：写进 NBT，重进存档不会再来一批。 */
    private boolean spawned;
    /** 试了几次：结构刚生成那几秒周边区块常没加载好，要允许重试。 */
    private int tries;

    /** 找草席的扫描半径（格）。 */
    // 聚落外墙 ±21、房子中心最远 ±12 + 半个面宽，草席最远约 ±18：扫 24 才不漏掉外圈住户
    private static final int SCAN_RADIUS = 24;
    /** 数人头时认多远算“本村人”。 */
    private static final double ALIVE_RADIUS = 48.0D;
    /** 一栋房子（一户）住两位成年人。 */
    private static final int ADULTS_PER_HOUSEHOLD = 2;
    /** 五栋房最多五户、十位成年人。 */
    private static final int MAX_ADULTS = 10;
    /** 抢席位的孩子上限，跟首刷一致。 */
    private static final int MAX_CHILDREN = 4;
    /** 同一栋房里的草席彼此相距不超过 4 格；不同房子的草席相距 8 格以上。 */
    private static final double HOUSEHOLD_LINK = 4.0D;

    /* ---- 自然村（village_core）口径：村大、无外墙，8~12 户 ---- */
    private static final int VILLAGE_SCAN_RADIUS = 40;
    private static final double VILLAGE_ALIVE_RADIUS = 56.0D;
    private static final int VILLAGE_MAX_ADULTS = 24;
    private static final int VILLAGE_MAX_CHILDREN = 6;
    private static final int VILLAGE_TROUGH_RADIUS = 42;

    /** 这块核心是不是自然村的（按方块类型区分，存档里不用另存）。 */
    private final boolean village;
    /** 自然村的圈养牲畜是否已经刷过。 */
    private boolean animalsSpawned;

    public SettlementCoreBlockEntity(BlockPos pos, BlockState state) {
        super(state.is(ModBlocks.VILLAGE_CORE.get())
                ? ModBlocks.VILLAGE_CORE_BLOCK_ENTITY.get()
                : ModBlocks.SETTLEMENT_CORE_BLOCK_ENTITY.get(), pos, state);
        this.village = state.is(ModBlocks.VILLAGE_CORE.get());
    }

    private int scanRadius() {
        return village ? VILLAGE_SCAN_RADIUS : SCAN_RADIUS;
    }

    private double aliveRadius() {
        return village ? VILLAGE_ALIVE_RADIUS : ALIVE_RADIUS;
    }

    private int maxAdults() {
        return village ? VILLAGE_MAX_ADULTS : MAX_ADULTS;
    }

    private int maxChildren() {
        return village ? VILLAGE_MAX_CHILDREN : MAX_CHILDREN;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SettlementCoreBlockEntity core) {
        if (level.isClientSide) {
            return;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        // 聚落簿：让村民有活可干的账本（慢慢扫一圈周边的田/槽/臼/窖）
        VillagerLedger workLedger = VillagerLedger.of(serverLevel, pos);
        if (workLedger != null) {
            workLedger.tick(serverLevel);
        }
        if (core.spawned) {
            if (core.village && !core.animalsSpawned && level.getGameTime() % 40L == 0L) {
                core.spawnPenAnimals(serverLevel);
                if (core.animalsSpawned) {
                    core.setChanged();
                }
            }
            // 补员：每 10 秒数一次人头，缺人才补，别每秒把 48 格扫一遍
            if (level.getGameTime() % 200L == 0L) {
                core.replenish(serverLevel);
                core.bindWorkers(serverLevel);
            }
            return;
        }
        // 每隔一秒数一次草席。结构刚生成时周边区块可能还没加载完、草席没落位，
        // 数不到就下一秒再来；只有真的刷出人才记 spawned，免得空数一次就再也不刷。
        if (level.getGameTime() % 20L != 0L) {
            return;
        }
        core.tries++;
        if (core.spawnVillagers(serverLevel)) {
            core.spawned = true;
            if (core.village) {
                core.spawnPenAnimals(serverLevel);
            }
            core.setChanged();
        } else if (core.tries > 120) {
            // 两分钟都没找到草席，这块地大概是空的，别再试了
            core.spawned = true;
            core.setChanged();
        }
    }

    /** 扫核心周围半径内的草席脚格（床尾），一张席算一个床位。 */
    private List<BlockPos> findMats(ServerLevel level) {
        List<BlockPos> mats = new ArrayList<>();
        int radius = this.scanRadius();
        BlockPos min = worldPosition.offset(-radius, -6, -radius);
        BlockPos max = worldPosition.offset(radius, 6, radius);
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            BlockState state = level.getBlockState(p);
            if (!state.is(ModBlocks.STRAW_MAT.get())) {
                continue;
            }
            if (state.getValue(BedBlock.PART) != BedPart.FOOT) {
                continue;
            }
            mats.add(p.immutable());
        }
        return mats;
    }

    /**
     * 把草席按房子归户：同一栋房里相邻（横竖斜距 ≤4 格）的草席并成一户。
     * 一栋房里多出来的第三领席只是家具，不会多算一户人家。
     */
    private static List<List<BlockPos>> groupHouseholds(List<BlockPos> mats) {
        List<List<BlockPos>> homes = new ArrayList<>();
        boolean[] used = new boolean[mats.size()];
        for (int i = 0; i < mats.size(); i++) {
            if (used[i]) {
                continue;
            }
            List<BlockPos> home = new ArrayList<>();
            List<Integer> queue = new ArrayList<>();
            used[i] = true;
            queue.add(i);
            for (int q = 0; q < queue.size(); q++) {
                int cur = queue.get(q);
                BlockPos a = mats.get(cur);
                home.add(a);
                for (int j = 0; j < mats.size(); j++) {
                    if (used[j]) {
                        continue;
                    }
                    BlockPos b = mats.get(j);
                    double dx = a.getX() - b.getX();
                    double dz = a.getZ() - b.getZ();
                    if (dx * dx + dz * dz <= HOUSEHOLD_LINK * HOUSEHOLD_LINK) {
                        used[j] = true;
                        queue.add(j);
                    }
                }
            }
            homes.add(home);
        }
        return homes;
    }

    private boolean spawnVillagers(ServerLevel level) {
        RandomSource random = level.getRandom();
        List<BlockPos> mats = this.findMats(level);
        if (mats.isEmpty()) {
            return false;
        }
        List<List<BlockPos>> homes = groupHouseholds(mats);

        // 一户住两位成年人：三栋房 6 人，四栋 8 人，五栋 10 人
        int adults = Math.min(homes.size() * ADULTS_PER_HOUSEHOLD, this.maxAdults());
        List<XiaVillagerVariant> roster = buildRoster(adults);
        Collections.shuffle(roster, new java.util.Random(random.nextLong()));
        Collections.shuffle(homes, new java.util.Random(random.nextLong()));
        int next = 0;
        for (List<BlockPos> home : homes) {
            List<BlockPos> homeMats = new ArrayList<>(home);
            Collections.shuffle(homeMats, new java.util.Random(random.nextLong()));
            for (int a = 0; a < ADULTS_PER_HOUSEHOLD && next < roster.size() && a < homeMats.size(); a++) {
                spawn(level, homeMats.get(a), roster.get(next++), random);
            }
        }

        // 孩子跟大人挤一张席：一家最多一个，六人以上的村子补 2~4 个
        int children = adults >= 6
                ? Math.min(1 + adults / 5 + random.nextInt(2), this.maxChildren())
                : random.nextInt(2);
        children = Math.min(children, homes.size());
        for (int i = 0; i < children; i++) {
            List<BlockPos> home = homes.get(i);
            BlockPos mat = home.get(random.nextInt(home.size()));
            XiaVillagerEntity child = new XiaVillagerEntity(ModEntities.XIA_VILLAGER_CHILD.get(), level);
            place(level, child, mat, random);
        }
        return true;
    }

    /**
     * 补员：哪户缺成年人才补哪户，一户最多两位；族长、长老、陶匠、武士优先补回。
     * <p>不补孩子（孩子跟大人挤一张席，人数推不出来），死了就少一个。
     * 复活的居民同样在席子上生成，所以会自己认这张席当家（{@link #place}）。
     */
    private void replenish(ServerLevel level) {
        List<BlockPos> mats = this.findMats(level);
        if (mats.isEmpty()) {
            return;
        }
        List<XiaVillagerEntity> alive = level.getEntitiesOfClass(XiaVillagerEntity.class,
                new AABB(this.worldPosition).inflate(this.aliveRadius()), XiaVillagerEntity::isAlive);
        List<List<BlockPos>> homes = groupHouseholds(mats);
        int adultsWanted = Math.min(homes.size() * ADULTS_PER_HOUSEHOLD, this.maxAdults());
        List<XiaVillagerEntity> adultAlive = alive.stream()
                .filter(v -> v.getVariant() != XiaVillagerVariant.CHILD)
                .toList();
        if (adultAlive.size() >= adultsWanted) {
            return;
        }
        // 只补没住满的户：一户两位成年人，孩子跟大人挤席不占床位
        List<BlockPos> free = new ArrayList<>();
        for (List<BlockPos> home : homes) {
            long inHome = adultAlive.stream().filter(v -> home.contains(v.getHomePos())).count();
            if (inHome >= ADULTS_PER_HOUSEHOLD) {
                continue;
            }
            for (BlockPos mat : home) {
                boolean taken = adultAlive.stream().anyMatch(v -> mat.equals(v.getHomePos()));
                if (!taken) {
                    free.add(mat);
                }
            }
        }
        if (free.isEmpty()) {
            return;
        }
        RandomSource random = level.getRandom();
        BlockPos mat = free.get(random.nextInt(free.size()));
        this.spawn(level, mat, this.pickMissingVariant(alive, adultsWanted), random);
    }

    /**
     * 缺人就按同一份配额表补：先补缺的酋长、长老、陶匠、武士，再补男女劳力。
     * 老存档里某个特殊身份可能比新配额多，这时不会再多刷它的份额。
     */
    private XiaVillagerVariant pickMissingVariant(List<XiaVillagerEntity> alive, int adultsWanted) {
        List<XiaVillagerVariant> wanted = buildRoster(adultsWanted);
        Map<XiaVillagerVariant, Integer> need = new EnumMap<>(XiaVillagerVariant.class);
        Map<XiaVillagerVariant, Integer> have = new EnumMap<>(XiaVillagerVariant.class);
        for (XiaVillagerVariant variant : wanted) {
            need.merge(variant, 1, Integer::sum);
        }
        for (XiaVillagerEntity v : alive) {
            XiaVillagerVariant variant = v.getVariant();
            if (variant != XiaVillagerVariant.CHILD) {
                have.merge(variant, 1, Integer::sum);
            }
        }
        for (XiaVillagerVariant variant : wanted) {
            if (have.getOrDefault(variant, 0) < need.getOrDefault(variant, 0)) {
                return variant;
            }
        }
        // 所有配额都满了但人数还差（老存档多出来的特殊身份占了名额）：按男女填平
        long women = have.getOrDefault(XiaVillagerVariant.WOMAN, 0);
        long men = have.getOrDefault(XiaVillagerVariant.VILLAGER, 0);
        return women < men ? XiaVillagerVariant.WOMAN : XiaVillagerVariant.VILLAGER;
    }

    /**
     * 按配额排一份名单，不再纯随机：一村必有酋长和长老，
     * 五口以上一位陶匠、十口以上两位；九口以上才有一位武士；
     * 剩下的都是普通人，按男女劳力平分（女性先排，偶数正好一半）。
     */
    private static List<XiaVillagerVariant> buildRoster(int adults) {
        List<XiaVillagerVariant> out = new ArrayList<>();
        if (adults >= 4) {
            out.add(XiaVillagerVariant.CHIEF);
            out.add(XiaVillagerVariant.ELDER);
        }
        if (adults >= 5) {
            out.add(XiaVillagerVariant.POTTER);
            if (adults >= 10) {
                out.add(XiaVillagerVariant.POTTER);
            }
        }
        if (adults >= 9) {
            out.add(XiaVillagerVariant.WARRIOR);
        }
        while (out.size() < adults) {
            long women = out.stream().filter(v -> v == XiaVillagerVariant.WOMAN).count();
            long men = out.stream().filter(v -> v == XiaVillagerVariant.VILLAGER).count();
            out.add(women <= men ? XiaVillagerVariant.WOMAN : XiaVillagerVariant.VILLAGER);
        }
        while (out.size() > adults) {
            out.remove(out.size() - 1);
        }
        return out;
    }


    private static XiaVillagerVariant pickVariant(RandomSource random, boolean chiefPlaced) {
        XiaVillagerVariant variant = XiaVillagerVariant.randomAdult(random);
        if (variant == XiaVillagerVariant.CHIEF && chiefPlaced) {
            return XiaVillagerVariant.VILLAGER;
        }
        return variant;
    }

    private void spawn(ServerLevel level, BlockPos mat, XiaVillagerVariant variant, RandomSource random) {
        XiaVillagerEntity villager = new XiaVillagerEntity(ModEntities.XIA_VILLAGER.get(), level);
        villager.setVariant(variant);
        place(level, villager, mat, random);
    }

    private void place(ServerLevel level, XiaVillagerEntity villager, BlockPos mat, RandomSource random) {
        villager.setHomePos(mat);
        double x = mat.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.4D;
        double z = mat.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.4D;
        villager.moveTo(x, mat.getY() + 0.125D, z, faceYaw(mat, worldPosition), 0.0F);
        villager.setPersistenceRequired();
        villager.setVillageCore(this.worldPosition);
        level.addFreshEntity(villager);
    }

    /** 老存档里没有记聚落归属的村民：补绑到本村，让他们也认这个村的仓、田、臼。 */
    private void bindWorkers(ServerLevel level) {
        for (XiaVillagerEntity v : level.getEntitiesOfClass(XiaVillagerEntity.class,
                new AABB(this.worldPosition).inflate(this.aliveRadius()), XiaVillagerEntity::isAlive)) {
            if (v.getVillageCore() == null) {
                v.setVillageCore(this.worldPosition);
            }
        }
    }

    /** 让它站定之后看着井心。yaw 0 朝南（+Z），视线向量是 (-sin, 0, cos)。 */
    private static float faceYaw(BlockPos from, BlockPos lookAt) {
        double dx = lookAt.getX() + 0.5D - (from.getX() + 0.5D);
        double dz = lookAt.getZ() + 0.5D - (from.getZ() + 0.5D);
        return (float) (Mth.atan2(-dx, dz) * (180.0D / Math.PI));
    }

    /* ---- 自然村：给每个木槽配几只牲畜（牛/猪/羊），由 TroughEatGoal 自动接管吃料 ---- */

    private List<BlockPos> findTroughs(ServerLevel level) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos min = worldPosition.offset(-VILLAGE_TROUGH_RADIUS, -8, -VILLAGE_TROUGH_RADIUS);
        BlockPos max = worldPosition.offset(VILLAGE_TROUGH_RADIUS, 8, VILLAGE_TROUGH_RADIUS);
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (level.getBlockState(p).is(ModBlocks.WOOD_TROUGH.get())) {
                out.add(p.immutable());
            }
        }
        return out;
    }

    private void spawnPenAnimals(ServerLevel level) {
        if (this.animalsSpawned) {
            return;
        }
        List<BlockPos> troughs = this.findTroughs(level);
        if (troughs.isEmpty()) {
            // 畜圈所在区块可能还没加载，下一次再试
            return;
        }
        RandomSource random = level.getRandom();
        boolean allReady = true;
        for (BlockPos trough : troughs) {
            // 只认木槽所在畜圈的栅栏边界：刷怪点必须落在栅栏里面，
            // 否则随机偏移 3 格很容易把牛/猪/羊刷到圈外的草地上。
            int[] pen = penInterior(level, trough);
            if (pen == null) {
                allReady = false;
                continue;
            }
            List<Entity> nearby = level.getEntitiesOfClass(Entity.class,
                    new AABB(trough).inflate(10.0D, 6.0D, 10.0D),
                    e -> e instanceof Pig || e instanceof Cow || e instanceof Sheep || e instanceof Wolf);
            if (!nearby.isEmpty()) {
                continue;
            }
            int pick = Math.floorMod(trough.asLong(), 3);
            int count = 2 + random.nextInt(2);
            for (int i = 0; i < count; i++) {
                BlockPos spot = findStandSpot(level, trough, random, pen);
                if (spot == null) {
                    continue;
                }
                Mob mob;
                if (pick == 0) {
                    mob = new Cow(EntityType.COW, level);
                } else if (pick == 1) {
                    mob = new Pig(EntityType.PIG, level);
                } else {
                    mob = new Sheep(EntityType.SHEEP, level);
                }
                mob.moveTo(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
                mob.setPersistenceRequired();
                level.addFreshEntity(mob);
            }
        }
        // 所有木槽的栅栏圈都找到、都处理过才算刷完；有圈还没加载就下次再试
        this.animalsSpawned = allReady;
    }

    /**
     * 从木槽向东西南北四个方向找同一高度上的栅栏/栏门，量出圈内矩形。
     * 返回 {minX, minZ, maxX, maxZ}（含端点，不含栅栏本身）；有一面找不到边界就返回 null。
     */
    private static int[] penInterior(ServerLevel level, BlockPos trough) {
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        int west = -1;
        int east = -1;
        int north = -1;
        int south = -1;
        for (int d = 0; d < 4; d++) {
            int dist = -1;
            for (int k = 1; k <= 10; k++) {
                BlockPos p = trough.offset(dirs[d][0] * k, 0, dirs[d][1] * k);
                BlockState st = level.getBlockState(p);
                if (st.getBlock() instanceof WoodenFenceBlock || st.getBlock() instanceof PenGateBlock) {
                    dist = k;
                    break;
                }
            }
            if (dist < 0) {
                return null;
            }
            switch (d) {
                case 0 -> west = dist;
                case 1 -> east = dist;
                case 2 -> north = dist;
                default -> south = dist;
            }
        }
        return new int[]{
                trough.getX() - west + 1,
                trough.getZ() - north + 1,
                trough.getX() + east - 1,
                trough.getZ() + south - 1};
    }

    /** 在圈内木槽旁找一个能站的高 2 格空位（羊要头顶有空间），脚下要结实。 */
    private static BlockPos findStandSpot(ServerLevel level, BlockPos trough, RandomSource random, int[] pen) {
        int minX = Math.max(pen[0], trough.getX() - 6);
        int maxX = Math.min(pen[2], trough.getX() + 6);
        int minZ = Math.max(pen[1], trough.getZ() - 6);
        int maxZ = Math.min(pen[3], trough.getZ() + 6);
        int spanX = maxX - minX + 1;
        int spanZ = maxZ - minZ + 1;
        if (spanX <= 0 || spanZ <= 0) {
            return null;
        }
        for (int attempt = 0; attempt < 24; attempt++) {
            int x = minX + random.nextInt(spanX);
            int z = minZ + random.nextInt(spanZ);
            BlockPos p = new BlockPos(x, trough.getY(), z);
            if (p.equals(trough)) {
                continue;
            }
            BlockState below = level.getBlockState(p.below());
            if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
                    && below.isFaceSturdy(level, p.below(), Direction.UP)) {
                return p;
            }
        }
        return null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Spawned", this.spawned);
        tag.putInt("Tries", this.tries);
        tag.putBoolean("AnimalsSpawned", this.animalsSpawned);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.spawned = tag.getBoolean("Spawned");
        this.tries = tag.getInt("Tries");
        this.animalsSpawned = tag.getBoolean("AnimalsSpawned");
    }
}
