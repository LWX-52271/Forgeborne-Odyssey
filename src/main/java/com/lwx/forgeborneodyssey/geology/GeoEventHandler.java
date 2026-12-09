package com.lwx.forgeborneodyssey.geology;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.world.IndicatorFlowerPlacer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

@Mod.EventBusSubscriber(modid = ForgeborneOdyssey.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class GeoEventHandler {

    private static final Set<Long> PROCESSED_CHUNKS = ConcurrentHashMap.newKeySet();

    /** 区块 NBT 中记录“地层已写入版本”的键；已是最新版本的区块重载时整段跳过。 */
    private static final String GEO_VERSION_TAG = "forgeborneodyssey_geo";
    /** 区块读档时记录下来的版本号（区块坐标 -> 版本），供 ChunkEvent.Load 快速判断。 */
    private static final ConcurrentHashMap<Long, Integer> LOADED_GEO_VERSION = new ConcurrentHashMap<>();

    /** 诊断计数：已处理区块数 / 累计耗时毫秒。 */
    private static final java.util.concurrent.atomic.AtomicLong APPLIED_CHUNKS = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong APPLIED_MILLIS = new java.util.concurrent.atomic.AtomicLong();
    /** 延后铺写的统计。 */
    private static final java.util.concurrent.atomic.AtomicLong DEFERRED_APPLIED = new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong DEFERRED_MILLIS = new java.util.concurrent.atomic.AtomicLong();

    /**
     * 待落位的指示植物（主世界区块坐标）。
     * <p>
     * 指示植物用 {@code level.setBlock}/{@code getHeightmapPos} 直接改方块。
     * 如果在 {@link ChunkEvent.Load} 里执行，会在服务器线程已经处于“加载区块”的调用栈中
     * 再次查询相邻区块，极端情况下造成区块加载嵌套、大量区块滞留内存而 OOM。
     * 因此这里只入队，真正落位延后到服务器 tick 中分批处理。
     */
    private static final Queue<ChunkPos> PENDING_INDICATORS = new ConcurrentLinkedQueue<>();

    /**
     * 待铺地层的区块。地层写入每个区块约 40–80ms，如果全在区块加载回调里同步做，
     * 出生点 441 个区块会把“生成世界”卡住半分钟以上。改为在服务器 tick 里用令牌桶限速：
     * 世界先以原版速度生成、玩家先走，地层在后面以约 4ms/tick 的平均开销逐步补齐
     * （探索太快时队列会有限丢弃，区块下次加载时再补）。
     */
    private static final Queue<ChunkPos> PENDING_STRATA = new ConcurrentLinkedQueue<>();
    /**
     * 队列上限。探索时区块加载速度远快于地层铺写速度（单块 40–80ms），
     * 队列无限堆积只会让内存和延迟一起变大：上限之外的新区块直接放弃，
     * 靠区块 NBT 里的 {@code GEO_VERSION} 在下次加载时重试。
     */
    private static final int MAX_PENDING_STRATA = 512;
    /** 每个 tick 给地层铺写的预算（纳秒）：令牌桶每 tick 充这么多，铺一块按真实耗时扣。 */
    private static final long STRATA_TICK_BUDGET_NS = 4_000_000L;
    /** 允许的最大透支额度：一块 80ms 就歇约 20 个 tick，不会无限期拖住。 */
    private static final long STRATA_MAX_DEBT_NS = 300_000_000L;
    /** 当前预算余额（可为负 = 正在还债）。 */
    private static long strataBudgetNs = 0L;
    /** 服务器已经落后时（平均 tick 超过此值）本 tick 完全不铺地层，先把世界跑顺。 */
    private static final float STRATA_SKIP_WHEN_TICK_MS = 35.0f;
    /** 因队列满而被放弃的区块数（诊断用）。 */
    private static final java.util.concurrent.atomic.AtomicLong DROPPED_STRATA =
        new java.util.concurrent.atomic.AtomicLong();
    /** 最近一次服务器 tick 的时间戳（毫秒），看门狗据此判断是否真的卡住。 */
    private static volatile long lastServerTickMs = System.currentTimeMillis();

    /**
     * 已完成铺写（用于决定区块保存时是否写版本号）。
     *
     * <p>以前是 {@code ConcurrentHashMap.newKeySet()}——**无上限**：跑图时每经过一个区块就多一个
     * Long，一次长途探索就是几十万个条目常驻堆。现在换成 LRU 上限集合，超出后淘汰最旧的；
     * 代价只是"被淘汰的区块保存时少写一次版本号"，下次加载按 {@code GEO_VERSION=0} 重铺一遍——
     * 正确性不受影响，只是那一块慢一点。
     */
    private static final int MAX_STRATA_DONE = 65536;
    // 注意：LinkedHashMap.keySet() 是**只读视图**，add() 会抛 UnsupportedOperationException
    // （世界生成期直接崩 "Feature placement"）。必须用 Collections.newSetFromMap，
    // 它才是把 put/remove 代理到那个 LRU map 的可写 Set。
    private static final Set<Long> STRATA_DONE = java.util.Collections.synchronizedSet(
        java.util.Collections.newSetFromMap(
            new java.util.LinkedHashMap<Long, Boolean>(1024, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<Long, Boolean> eldest) {
                    return size() > MAX_STRATA_DONE;
                }
            }));

    /** 队列上限，防止极端情况下无限堆积。 */
    private static final int MAX_PENDING = 512;
    /** 每个 tick 最多处理的数量，避免卡 tick。 */
    private static final int PER_TICK = 4;

    @SubscribeEvent
    public static void onChunkDataLoad(ChunkDataEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return;
        int version = event.getData().getInt(GEO_VERSION_TAG);
        if (version > 0) {
            LOADED_GEO_VERSION.put(event.getChunk().getPos().toLong(), version);
        }
    }

    @SubscribeEvent
    public static void onChunkDataSave(ChunkDataEvent.Save event) {
        // 版本号随区块一起保存：同一区块以后重载不会再整列重写
        if (STRATA_DONE.contains(event.getChunk().getPos().toLong())) {
            event.getData().putInt(GEO_VERSION_TAG, GeoStrataReplacer.GEO_VERSION);
        }
    }

    /** 由世界生成阶段的 StrataFeature 调用：标记该区块已铺好地层。 */
    public static boolean markStrataGenerated(net.minecraft.world.level.ChunkPos pos) {
        return STRATA_DONE.add(pos.toLong());
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getChunk() instanceof LevelChunk chunk)) return;
        if (event.getLevel().isClientSide()) return;
        // 只处理主世界：下界/末地没有这套沉积岩地层，铺进去只会破坏维度方块
        if (!(event.getLevel() instanceof ServerLevel serverLevel)
                || !serverLevel.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
            return;
        }

        long chunkKey = chunk.getPos().toLong();
        // 先取走版本号，**任何一条**返回路径都不能把它留在缓存里：
        // 以前"已处理"分支直接 return，读档写进来的版本号就永远留在 LOADED_GEO_VERSION 里，
        // 同一个区块反复加载/卸载会无限往这个 map 里堆（跑图久了就是内存溢出的一路来源）。
        Integer loadedVersion = LOADED_GEO_VERSION.remove(chunkKey);
        if (PROCESSED_CHUNKS.contains(chunkKey)) return;
        WorldFeatureProfiler.onChunk();
        if (STRATA_DONE.contains(chunkKey)) { // 世界生成阶段已经铺好（StrataFeature）
            PROCESSED_CHUNKS.add(chunkKey);
            return;
        }
        if (loadedVersion != null && loadedVersion >= GeoStrataReplacer.GEO_VERSION) {
            // 该区块已经按当前版本铺过地层：跳过整列扫描（世界生成提速的关键）
            PROCESSED_CHUNKS.add(chunkKey);
            return;
        }
        if (GeoDebugSwitches.DISABLE_GEOLOGY) {
            PROCESSED_CHUNKS.add(chunkKey);
            return;
        }
        // 不在这里同步铺：入队，交给服务器 tick 按时间片处理。
        // 只有**真的入队**才标记已处理：以前是无条件先占位，队列满了或区块在 tick 时
        // 已经卸载（getChunkNow 返回 null）就永远没有第二次机会——那块地永久没有地层。
        // 队列满时丢**最旧的**（玩家早走远了）：留下的永远是刚进视野的区块，
        // 被丢的那些没有标记已处理，下次加载会重新排队。
        while (PENDING_STRATA.size() >= MAX_PENDING_STRATA) {
            if (PENDING_STRATA.poll() == null) break;
            DROPPED_STRATA.incrementAndGet();
        }
        PENDING_STRATA.add(chunk.getPos());
        PROCESSED_CHUNKS.add(chunkKey);
    }

    private static volatile Thread watchdog;
    private static volatile boolean watchdogStop = false;
    /** 服务器是否已经真正开始 tick：准备出生点区块（Preparing start region）阶段本来就不 tick，不能算卡死。 */
    private static volatile boolean serverRunning = false;

    /** 看门狗：世界生成卡住时，把服务器线程的栈打进日志（卡住时没有 tick，只能靠独立线程采样）。 */
    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        watchdogStop = true;
        Thread old = watchdog;
        if (old != null) old.interrupt();
        watchdogStop = false;
        serverRunning = false;
        lastServerTickMs = System.currentTimeMillis();
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(20_000L);
                int stallReports = 0;
                long nextGenNotice = 0L;
                while (!watchdogStop) {
                    Thread.sleep(10_000L);
                    if (watchdogStop) return;
                    long idleMs = System.currentTimeMillis() - lastServerTickMs;
                    if (idleMs < 5_000L) {
                        stallReports = 0;
                        nextGenNotice = 0L;
                        continue; // 服务器在正常 tick，不做任何昂贵的线程采样
                    }
                    if (!serverRunning) {
                        // 启动/加载阶段还没有 tick：报进度即可，不能当卡死采样栈（会把日志刷满）。
                        if (nextGenNotice == 0L || System.currentTimeMillis() >= nextGenNotice) {
                            nextGenNotice = System.currentTimeMillis() + 15_000L;
                            ForgeborneOdyssey.LOGGER.info(
                                "[geo] 世界生成/加载中，已等待 {}s（queued strata={}, indicators={}）",
                                idleMs / 1000L, PENDING_STRATA.size(), PENDING_INDICATORS.size());
                        }
                        continue;
                    }
                    if (stallReports >= 3) continue; // 同一段卡死最多打 3 次，避免日志刷屏
                    Thread server = findServerThread();
                    StringBuilder sb = new StringBuilder("[geo] watchdog: server thread stalled " + idleMs
                        + "ms (queued strata=" + PENDING_STRATA.size() + ", queued indicators="
                        + PENDING_INDICATORS.size() + ")\n");
                    if (server != null) {
                        StackTraceElement[] stack = server.getStackTrace();
                        for (int i = 0; i < Math.min(stack.length, 24); i++) {
                            sb.append("    at ").append(stack[i]).append('\n');
                        }
                    } else {
                        sb.append("    (server thread not found)\n");
                    }
                    ForgeborneOdyssey.LOGGER.warn(sb.toString());
                    stallReports++;
                }
            } catch (InterruptedException ignored) {
                // 正常退出
            }
        }, "geo-watchdog");
        t.setDaemon(true);
        t.start();
        watchdog = t;
    }

    private static Thread findServerThread() {
        for (Thread th : Thread.getAllStackTraces().keySet()) {
            if ("Server thread".equals(th.getName())) return th;
        }
        return null;
    }

    /** 服务器真正开始 tick 之后，watchdog 才把“长时间没有 tick”当成运行期卡死。 */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        serverRunning = true;
        lastServerTickMs = System.currentTimeMillis();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        serverRunning = false;
        watchdogStop = true;
        Thread t = watchdog;
        if (t != null) t.interrupt();
        watchdog = null;
        // 静态缓存跨世界保留会越攒越大（换存档/重进世界后还占着），停服时全部清掉
        PENDING_STRATA.clear();
        PENDING_INDICATORS.clear();
        PROCESSED_CHUNKS.clear();
        STRATA_DONE.clear();
        LOADED_GEO_VERSION.clear();
        ColumnCache.clear();
        DROPPED_STRATA.set(0L);
        strataBudgetNs = 0L;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        lastServerTickMs = System.currentTimeMillis();
        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        long worldSeed = overworld.getSeed();

        // 1) 地层：单块 40–80ms，绝不能每 tick 都铺。用"令牌桶"控制平均占用：
        //    每 tick 充 4ms 预算，铺一块就把真实耗时从预算里扣掉（允许透支到 -300ms，
        //    即最坏也就是歇 20 个 tick）。这样地层工作长期只占约 4ms/tick，
        //    探索时不再把 TPS 拖到个位数。服务器已经落后时干脆一块都不铺。
        strataBudgetNs = Math.min(strataBudgetNs + STRATA_TICK_BUDGET_NS, STRATA_TICK_BUDGET_NS);
        if (!PENDING_STRATA.isEmpty() && strataBudgetNs > 0
                && server.getAverageTickTime() < STRATA_SKIP_WHEN_TICK_MS) {
            ChunkPos pos = PENDING_STRATA.poll();
            if (pos != null) {
                LevelChunk chunk = overworld.getChunkSource().getChunkNow(pos.x, pos.z);
                if (chunk == null) {
                    // 区块已卸载：撤掉"已处理"标记，等它重新加载时 onChunkLoad 再排队。
                    // 只写注释不撤标记的话，重载后第 108 行直接 return，这块地永久没有地层。
                    PROCESSED_CHUNKS.remove(pos.toLong());
                } else {
                    long t0 = System.nanoTime();
                    try {
                        GeoStrataReplacer.applyStrata(chunk, worldSeed, overworld.registryAccess());
                        // applyStrata 直接改 section palette，不会把区块标脏：不补这一句，
                        // 区块就不会重新落盘，写进 NBT 的地层版本号也随之丢失，
                        // 结果每次重进世界都把同一批区块从头再铺一遍（表现为持续软卡）。
                        chunk.setUnsaved(true);
                        STRATA_DONE.add(pos.toLong());
                        DEFERRED_APPLIED.incrementAndGet();
                        // 地层铺好之后再排队指示植物（它需要知道最终的地表与矿床）
                        if (!GeoDebugSwitches.DISABLE_INDICATOR_FLOWERS
                            && PENDING_INDICATORS.size() < MAX_PENDING) {
                            PENDING_INDICATORS.add(pos);
                        }
                    } catch (Exception e) {
                        ForgeborneOdyssey.LOGGER.error("GeoEventHandler: deferred strata failed for chunk {}", pos, e);
                    }
                    long cost = System.nanoTime() - t0;
                    strataBudgetNs = Math.max(strataBudgetNs - cost, -STRATA_MAX_DEBT_NS);
                    DEFERRED_MILLIS.addAndGet(cost / 1_000_000L);
                    long applied = DEFERRED_APPLIED.get();
                    if (cost > 120_000_000L) {
                        long[] ph = GeoStrataReplacer.LAST_PHASE_MS;
                        ForgeborneOdyssey.LOGGER.warn(
                            "[geo] strata heavy {} ms for chunk {} -> build {} / write {} / sed {} / ore {} (queued {})",
                            cost / 1_000_000L, pos, ph[0], ph[1], ph[2], ph[3], PENDING_STRATA.size());
                    }
                    if (applied % 128L == 0L) {
                        ForgeborneOdyssey.LOGGER.info(
                            "[geo] deferred strata done {}, avg {} ms/chunk, queued {}, dropped {}",
                            applied, DEFERRED_MILLIS.get() / applied, PENDING_STRATA.size(), DROPPED_STRATA.get());
                    }
                }
            }
        }

        // 2) 指示植物：每 tick 最多一个区块，且只处理已加载的区块（否则会顺手把远处区块生成出来）
        for (int i = 0; i < PER_TICK && !PENDING_INDICATORS.isEmpty(); i++) {
            ChunkPos pos = PENDING_INDICATORS.poll();
            if (pos == null) break;
            LevelChunk chunk = overworld.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk == null) continue; // 区块已卸载：随区块重载重新排队
            try {
                IndicatorFlowerPlacer.place(chunk, overworld, worldSeed);
            } catch (Exception e) {
                ForgeborneOdyssey.LOGGER.error("GeoEventHandler: failed to place indicator flowers in chunk {}",
                    pos, e);
            }
        }
    }

    /** 供 /forgeodyssey geo stats 打印：缓存规模与延迟队列积压。 */
    public static String stats() {        long[] ph = GeoStrataReplacer.LAST_PHASE_MS;
        return "processed=" + PROCESSED_CHUNKS.size()
                + " strataDone=" + STRATA_DONE.size()
                + " versionCache=" + LOADED_GEO_VERSION.size()
                + " queuedStrata=" + PENDING_STRATA.size()
                + " droppedStrata=" + DROPPED_STRATA.get()
                + " queuedIndicators=" + PENDING_INDICATORS.size()
                + " columns=" + ColumnCache.size()
                + " | lastChunkMs: build=" + ph[0] + " write=" + ph[1] + " sed=" + ph[2] + " ore=" + ph[3];
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getChunk() instanceof LevelChunk chunk)) return;
        if (event.getLevel().isClientSide()) return;
        // 只处理主世界：下界/末地没有这套沉积岩地层，铺进去只会破坏维度方块
        if (!(event.getLevel() instanceof ServerLevel serverLevel)
                || !serverLevel.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
            return;
        }
        long chunkKey = chunk.getPos().toLong();
        PROCESSED_CHUNKS.remove(chunkKey);
        // 区块卸载时清理排队中的地层与指示植物，避免在已卸载的区块上空转
        PENDING_STRATA.remove(chunk.getPos());
        PENDING_INDICATORS.remove(chunk.getPos());
    }

    /** 玩家放置方块：记下来，铺地层时跳过，避免刚放的土被填成岩石。 */
    @SubscribeEvent
    public static void onPlace(net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            GeoStrataReplacer.markPlayerEdit(event.getPos());
        }
    }

    /** 玩家破坏方块：同样记下来（挖开的坑不该被重新填平）。 */
    @SubscribeEvent
    public static void onBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            GeoStrataReplacer.markPlayerEdit(event.getPos());
        }
    }
}