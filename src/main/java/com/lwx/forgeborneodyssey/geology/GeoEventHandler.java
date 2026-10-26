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
     * 待铺地层的区块。地层写入每个区块约 50-80ms，如果全在区块加载回调里同步做，
     * 出生点 441 个区块会把“生成世界”卡住半分钟以上。改为在服务器 tick 里按时间片处理：
     * 世界先以原版速度生成进入，地层随后在几秒内逐块补齐。
     */
    private static final Queue<ChunkPos> PENDING_STRATA = new ConcurrentLinkedQueue<>();
    /** 队列上限。 */
    private static final int MAX_PENDING_STRATA = 8192;
    /** 每个 tick 给地层铺写的时间预算（纳秒）。 */
    private static final long STRATA_BUDGET_NS = 8_000_000L;
    /** 已完成铺写（用于决定区块保存时是否写版本号）。 */
    private static final Set<Long> STRATA_DONE = ConcurrentHashMap.newKeySet();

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
        if (!PROCESSED_CHUNKS.add(chunkKey)) return;
        WorldFeatureProfiler.onChunk();
        if (STRATA_DONE.contains(chunkKey)) return; // 世界生成阶段已经铺好（StrataFeature）
        Integer loadedVersion = LOADED_GEO_VERSION.remove(chunkKey);
        if (loadedVersion != null && loadedVersion >= GeoStrataReplacer.GEO_VERSION) {
            // 该区块已经按当前版本铺过地层：跳过整列扫描（世界生成提速的关键）
            return;
        }
        if (GeoDebugSwitches.DISABLE_GEOLOGY) return;
        // 不在这里同步铺：入队，交给服务器 tick 按时间片处理
        if (PENDING_STRATA.size() < MAX_PENDING_STRATA) {
            PENDING_STRATA.add(chunk.getPos());
        }
    }

    private static volatile Thread watchdog;
    private static volatile boolean watchdogStop = false;

    /** 看门狗：世界生成卡住时，把服务器线程的栈打进日志（卡住时没有 tick，只能靠独立线程采样）。 */
    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        watchdogStop = true;
        Thread old = watchdog;
        if (old != null) old.interrupt();
        watchdogStop = false;
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(20_000L);
                while (!watchdogStop) {
                    long queued = PENDING_STRATA.size();
                    Thread server = null;
                    for (Thread th : Thread.getAllStackTraces().keySet()) {
                        if ("Server thread".equals(th.getName())) {
                            server = th;
                            break;
                        }
                    }
                    if (server != null && server.getState() != Thread.State.WAITING
                        && server.getState() != Thread.State.TIMED_WAITING) {
                        StringBuilder sb = new StringBuilder("[geo] watchdog: server thread stack (queued strata=" + queued + ")\n");
                        StackTraceElement[] stack = server.getStackTrace();
                        for (int i = 0; i < Math.min(stack.length, 24); i++) {
                            sb.append("    at ").append(stack[i]).append('\n');
                        }
                        ForgeborneOdyssey.LOGGER.info(sb.toString());
                    }
                    Thread.sleep(10_000L);
                }
            } catch (InterruptedException ignored) {
                // 正常退出
            }
        }, "geo-watchdog");
        t.setDaemon(true);
        t.start();
        watchdog = t;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        watchdogStop = true;
        Thread t = watchdog;
        if (t != null) t.interrupt();
        watchdog = null;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        long worldSeed = overworld.getSeed();

        // 1) 地层：按时间片铺写（每 tick 最多 STRATA_BUDGET_NS，至少 1 个区块）
        if (!PENDING_STRATA.isEmpty()) {
            long deadline = System.nanoTime() + STRATA_BUDGET_NS;
            int doneThisTick = 0;
            do {
                ChunkPos pos = PENDING_STRATA.poll();
                if (pos == null) break;
                LevelChunk chunk = overworld.getChunkSource().getChunkNow(pos.x, pos.z);
                if (chunk == null) continue;
                long t0 = System.nanoTime();
                try {
                    GeoStrataReplacer.applyStrata(chunk, worldSeed);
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
                DEFERRED_MILLIS.addAndGet((System.nanoTime() - t0) / 1_000_000L);
                long applied = DEFERRED_APPLIED.get();
                if (applied % 128L == 0L) {
                    ForgeborneOdyssey.LOGGER.info("[geo] deferred strata done {}, avg {} ms/chunk, queued {}",
                        applied, DEFERRED_MILLIS.get() / applied, PENDING_STRATA.size());
                }
                doneThisTick++;
            } while (!PENDING_STRATA.isEmpty() && System.nanoTime() < deadline);
        }

        // 2) 指示植物
        for (int i = 0; i < PER_TICK && !PENDING_INDICATORS.isEmpty(); i++) {
            ChunkPos pos = PENDING_INDICATORS.poll();
            if (pos == null) return;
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
    public static String stats() {
        return "processed=" + PROCESSED_CHUNKS.size()
                + " strataDone=" + STRATA_DONE.size()
                + " versionCache=" + LOADED_GEO_VERSION.size()
                + " queuedStrata=" + PENDING_STRATA.size()
                + " queuedIndicators=" + PENDING_INDICATORS.size();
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
        PROCESSED_CHUNKS.remove(chunk.getPos().toLong());
    }
}
