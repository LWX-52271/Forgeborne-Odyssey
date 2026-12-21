package com.lwx.forgeborneodyssey.geology;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

public final class GeoStrataReplacer {

    /** 诊断计数：因为高度图未就绪而走了 scanSurface 兜底的列数。 */
    public static final java.util.concurrent.atomic.AtomicLong FALLBACK_COLUMNS =
            new java.util.concurrent.atomic.AtomicLong();
    private GeoStrataReplacer() {}

    /** 海平面高度（1.20.1 主世界） */
    public static final int SEA_LEVEL = 63;

    /** 分阶段耗时统计（纳秒）：建列 / 写方块 / 地表沉积 / 矿床，供性能定位。 */
    public static final java.util.concurrent.atomic.AtomicLong NS_BUILD =
        new java.util.concurrent.atomic.AtomicLong();
    public static final java.util.concurrent.atomic.AtomicLong NS_WRITE =
        new java.util.concurrent.atomic.AtomicLong();
    public static final java.util.concurrent.atomic.AtomicLong NS_SED =
        new java.util.concurrent.atomic.AtomicLong();
    public static final java.util.concurrent.atomic.AtomicLong NS_ORE =
        new java.util.concurrent.atomic.AtomicLong();

    /** 上一区块各阶段耗时（毫秒），供卡顿诊断打印。 */
    public static final long[] LAST_PHASE_MS = new long[4];
    public static final long[] LAST_TOTAL_MS = new long[1];

    /** 地层写入版本：写进区块 NBT，已处理过的区块重载时直接跳过。 */
    public static final int GEO_VERSION = 3;

    /**
     * 玩家动过的方块位置（世界坐标打包）。
     *
     * <p>地层是延迟铺的：区块加载之后、铺地层之前玩家完全可能先动手。铺地层时如果照着
     * "自然土可以覆盖"的规则走过去，玩家刚放的土/刚挖的坑就被填回岩石了——表现成
     * "泥土自己变成片麻岩"。这里记下所有放置与破坏的位置，铺地层时一律跳过。
     */
    public static final it.unimi.dsi.fastutil.longs.LongOpenHashSet PLAYER_EDITS =
        new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

    /** 记录一次玩家改动；超出上限就不记了，避免长存档无限涨。 */
    public static void markPlayerEdit(BlockPos pos) {
        if (PLAYER_EDITS.size() < MAX_PLAYER_EDITS) {
            PLAYER_EDITS.add(pos.asLong());
        }
    }

    private static final int MAX_PLAYER_EDITS = 200_000;

    private static boolean playerTouched(int wx, int y, int wz) {
        return !PLAYER_EDITS.isEmpty() && PLAYER_EDITS.contains(BlockPos.asLong(wx, y, wz));
    }

    public static void applyStrata(ChunkAccess chunk, long worldSeed) {
        applyStrata(chunk, worldSeed, null);
    }

    public static void applyStrata(ChunkAccess chunk, long worldSeed, RegistryAccess registries) {
        if (GeoDebugSwitches.DISABLE_GEOLOGY) return;
        int chunkStartX = chunk.getPos().getMinBlockX();
        int chunkStartZ = chunk.getPos().getMinBlockZ();

        long phaseBuild = System.nanoTime();
        CachedColumn[] columns = new CachedColumn[256];
        float[] foldOffsets = new float[256];
        float[] dipOffsets = new float[256];
        boolean[] hasFaults = new boolean[256];
        WeatheringProfile[] weatherings = new WeatheringProfile[256];
        boolean[] fastPaths = new boolean[256];
        int[] dipShifts = new int[256];
        int[] surfaceYs = new int[256];
        int[] oceanFloors = new int[256];
        boolean[] skip = new boolean[256];
        Holder<Biome>[] biomes = new Holder[256];
        Biome.ClimateSettings[] climates = new Biome.ClimateSettings[256];
        int[] slopes = new int[256];
        /** P1：3 格取样得到的平均坡度（格/格），只用于判断"这一列算不算陡坡"。 */
        float[] steepness = new float[256];
        boolean[] underwaters = new boolean[256];
        /** A：贴海列（5×5 邻域内有海底低于海平面的列），用来铺窄沙滩。 */
        boolean[] coastals = new boolean[256];
        /** 岱崮：这一列所属崮顶的绝对海拔（0 = 不是崮）。 */
        int[] capYs = new int[256];
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = chunkStartX + dx;
                int z = chunkStartZ + dz;
                int surfaceY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, dx, dz);
                if (surfaceY <= chunk.getMinBuildHeight() + 1) {
                    // 生成阶段的 ProtoChunk 有时高度图还没写好：直接从上往下扫第一格固体
                    surfaceY = scanSurface(chunk, dx, dz);
                    FALLBACK_COLUMNS.incrementAndGet();
                }
                // 用于区分真实海洋与“噪声误判为洋盆”的陆地：取固体地面高度
                int oceanFloorY = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, dx, dz);

                int idx = dx * 16 + dz;
                surfaceYs[idx] = surfaceY;
                oceanFloors[idx] = oceanFloorY;
                // 构造域与边界衰减各算一次：建列、褶皱、倾角都要用
                TectonicDomain domain = effectiveDomain(x, z, oceanFloorY, worldSeed);
                float decay = GeoTectonics.domainBoundaryDecay(x, z, worldSeed, domain);
                CachedColumn cached = buildColumn(x, z, surfaceY, worldSeed, domain, decay);
                columns[idx] = cached;
                ColumnCache.store(x, z, worldSeed, cached);
                foldOffsets[idx] = GeoStructure.computeFoldOffset(
                    x, z, cached.style, worldSeed, cached.domain, decay);
                // Phase 8-0：真倾角——层界倾斜面
                dipOffsets[idx] = GeoStructure.computeDipOffset(
                    x, z, cached.style, worldSeed, cached.domain, decay);
                // Phase 8-0：只判断该列是否有断层效应（损伤带 / 显著位移），
                // 不储存 FaultResult 数组：每区块省掉 256×24 ≈ 6144 个对象和 256 个数组头。
                int sectionCount = chunk.getSectionsCount();
                int minFill = chunk.getMinBuildHeight();
                boolean colFault = false;
                for (int b = 0; b < sectionCount; b++) {
                    FaultResult fr = GeoStructure.computeFaultEffect(x, minFill + b * 16 + 8, z, worldSeed);
                    if (fr.inDamageZone() || Math.abs(fr.verticalOffset()) >= 0.5f) {
                        colFault = true;
                        break;
                    }
                }
                hasFaults[idx] = colFault;
            }
        }


        // 第二遍：坡度要读四邻列，必须等 256 列全部建好后再算
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int idx = dx * 16 + dz;
                int x = chunkStartX + dx;
                int z = chunkStartZ + dz;
                CachedColumn cached = columns[idx];
                if (cached.column.isEmpty()) {
                    // 构造域无地层：跳过风化与地表叠加，避免越界
                    skip[idx] = true;
                    continue;
                }
                int surfaceY = surfaceYs[idx];
                slopes[idx] = columnSlope(surfaceYs, dx, dz);
                steepness[idx] = columnSteepness(surfaceYs, dx, dz);
                underwaters[idx] = oceanFloors[idx] < surfaceY - 2;
                coastals[idx] = nearSea(oceanFloors, dx, dz);
                biomes[idx] = chunk.getNoiseBiome(dx >> 2, 4, dz >> 2);
                climates[idx] = biomes[idx].value().getModifiedClimateSettings();
                weatherings[idx] = WeatheringProfile.compute(
                    climates[idx].temperature(), climates[idx].downfall(), slopes[idx], underwaters[idx],
                    cached.column.get(0).primaryRock(), x, z, worldSeed);
                fastPaths[idx] = !cached.style.hasAngularUnconformity()
                    && cached.intrusion == null
                    && cached.metamorphicCore <= 0f
                    && !hasFaults[idx];
                // 快速路径与慢路径必须用同一个位移（foldShiftFor）：原来快路径用的是
                // (int) foldOffset，而慢路径按深度缩放，两边不一致就会在交界处错开成竖直断缝。
                dipShifts[idx] = fastPaths[idx] ? (int) dipOffsets[idx] : 0;
            }
        }

        // 按 section 外层循环：整段没有可替换方块的 section（空气、已纯地质层）直接跳过，
        // 避免逐方块扫描 98k 格，这是创建世界时的主要开销。
        // 岱崮：用生成器里的同名密度函数判断这一列是不是崮、崮顶在哪个海拔。
        boolean capital = com.lwx.forgeborneodyssey.world.CapitalGuard.protectedArea(chunk, false);
        int capitalLimit = capital
                ? com.lwx.forgeborneodyssey.world.xia.CapitalProtection.deepLimit(java.util.Arrays.stream(surfaceYs).min().orElseThrow())
                : Integer.MAX_VALUE;
        if (!capital) capYs = computeDaiguCaps(chunk, surfaceYs, registries);

        long buildNs = System.nanoTime() - phaseBuild;
        NS_BUILD.addAndGet(buildNs);
        LAST_PHASE_MS[0] = buildNs / 1_000_000L;
        long phaseWrite = System.nanoTime();
        // 注意：getSection(int) 要的是 0..getSectionsCount()-1 的数组下标，
        // 不是 section Y（-4..19），所以用下标循环再换算 y0。
        for (int si = 0; si < chunk.getSectionsCount(); si++) {
            LevelChunkSection section = chunk.getSection(si);
            if (section == null) continue;
            var states = section.getStates();
            if (!states.maybeHas(GeoStrataReplacer::isReplaceable)) continue;
            int y0 = chunk.getSectionYFromSectionIndex(si) * 16;
            for (int dx = 0; dx < 16; dx++) {
                int wx = chunkStartX + dx;
                for (int dz = 0; dz < 16; dz++) {
                    int idx = dx * 16 + dz;
                    if (skip[idx]) continue;
                    int surfaceY = surfaceYs[idx];
                    // 768 格高的世界里，从地表一路铺到基岩是 600+ 格/列，单区块能到 300ms，
                    // 传送时区块生成被拖死（日志里 avg 309 ms/chunk）。只铺地表以下有限深度，
                    // 更深处保持原版石头；需要全深度时用 -Dforgeborneodyssey.strataDepth 调大。
                    if (y0 + 15 < surfaceY - STRATA_DEPTH_BELOW_SURFACE) continue;
                    int top = Math.min(Math.min(surfaceY - 1, capitalLimit), y0 + 15);
                    if (y0 > top) continue;

                    WeatheringProfile weathering = weatherings[idx];
                    CachedColumn cached = columns[idx];
                    int capY = capYs[idx];
                    if (capY > 0) {
                        // 岱崮：层理由“崮顶绝对海拔”起算，而不是本列地表。
                        // 这样崖面上的层界是水平的；顶面是裸灰岩不铺土。
                        int capTop = Math.min(surfaceY, y0 + 15);
                        for (int y = capTop; y >= y0; y--) {
                            int ly = y & 15;
                            BlockState existing = states.get(dx, ly, dz);
                            boolean bareTop = y >= surfaceY;
                            if (!isReplaceable(existing) && !(bareTop && isSoilLike(existing))) continue;
                            int d = capY - y;
                            if (d < 0) continue;
                            int dd = Math.min(d, (int) cached.totalThickness);
                            BlockState rock = d < DAIGU_CAP_THICKNESS
                                ? stateOf(RockClass.LIMESTONE)
                                : stateOf(cached.rockWithInterbeds(cached.findUnitIndex(dd), dd));
                            if (rock != existing) states.set(dx, ly, dz, rock);
                        }
                        continue;
                    }
                    float foldOffset = foldOffsets[idx];
                    float dipOffset = dipOffsets[idx];
                    boolean fastPath = fastPaths[idx];
                    int dipShift = dipShifts[idx];
                    // 慢路径：在本 section 中心计算断层效应（与旧版 bands[bi] 等价；
                    // bi = (y - minBuildY) >> 4，同一个 section 内所有 y 的 bi 相同）
                    FaultResult sectionFault = fastPath ? FaultResult.NONE
                        : GeoStructure.computeFaultEffect(wx, y0 + 8, chunkStartZ + dz, worldSeed);

                    int soilEnd = 3 + weathering.soilDepth();
                    int saproliteEnd = soilEnd + weathering.saproliteDepth();
                    int weatheredEnd = saproliteEnd + weathering.weatheredDepth();

                    for (int y = y0; y <= top; y++) {
                        int ly = y & 15;
                        BlockState existing = states.get(dx, ly, dz);
                        if (!isReplaceable(existing)) {
                            continue;
                        }
                        if (playerTouched(wx, y, chunkStartZ + dz)) {
                            continue;
                        }

                        int depth = surfaceY - y;
                        int rockDepth = depth;
                        if (depth >= 3) {
                            if (depth < soilEnd) {
                                states.set(dx, ly, dz, weathering.soil());
                                continue;
                            }
                            if (depth < saproliteEnd) {
                                states.set(dx, ly, dz, ModBlocks.REGOLITH.get().defaultBlockState());
                                continue;
                            }
                            if (depth < weatheredEnd) {
                                states.set(dx, ly, dz, ModBlocks.SHATTERED_BEDROCK.get().defaultBlockState());
                                continue;
                            }
                        } else {
                            // 顶部两格保留原版地表（草方块/沙子），风化剖面从第三格开始
                            continue;
                        }

                        BlockState rock;
                        if (fastPath) {
                            int d = rockDepth + foldShiftFor(rockDepth, foldOffset) + dipShift;
                            d = Math.max(0, d);
                            rock = stateOf(cached.rockWithInterbeds(cached.findUnitIndex(d), d));
                        } else {
                            rock = computeRock(wx, y, chunkStartZ + dz, cached,
                                foldOffset, dipOffset, sectionFault);
                        }
                        // 必须跟“这一格现有的方块”比较：只跳过本来就正确的写入，
                        // 而不是跟上一格的岩石比较（那样同层连续方块会被整段漏掉）。
                        if (rock != null && rock != existing) {
                            // Phase 6-5 成岩：浅埋沉积岩按压实率退回松散沉积物。
                            // 这里用岩层深度（原始地表起算）：崖顶那层盖层岩原本埋在几十米下，
                            // 剥露后不该被当成"浅埋松散沉积"。
                            states.set(dx, ly, dz, rockDepth > 40
                                ? rock
                                : DiageneticState.soften(rock, wx, y, chunkStartZ + dz, rockDepth));
                        }
                    }
                }
            }
        }

        // P1：陡坡裸岩——把顶部几格草/土/砂换成同深度的真实岩层。只改材质不改高度，
        // 因此不需要重算高度图；必须在地表沉积之前做，河岸/风成砂才有机会覆盖在新鲜岩面上。
        // Preserve deep strata and deposits, skip all three surface passes on the city footprint.
        if (capital) java.util.Arrays.fill(skip, true);
        if (!GeoDebugSwitches.DISABLE_SURFACE_COVER) {
            applySurfaceCover(chunk, columns, surfaceYs, steepness, weatherings, fastPaths, dipShifts,
                foldOffsets, dipOffsets, underwaters, skip, capYs, worldSeed);
        }

        long writeNs = System.nanoTime() - phaseWrite;
        NS_WRITE.addAndGet(writeNs);
        LAST_PHASE_MS[1] = writeNs / 1_000_000L;
        long phaseSed = System.nanoTime();
        // Phase 6：在风化剖面之上叠加第四纪地表沉积（风成砂/钙结层/河流冲积/海滩砂）
        if (!GeoDebugSwitches.DISABLE_SURFACE_SEDIMENTS) {
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    int idx = dx * 16 + dz;
                    if (skip[idx] || capYs[idx] > 0) continue;
                    SurfaceSediments.apply(chunk, dx, dz, surfaceYs[idx], chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, dx, dz),
                        slopes[idx], underwaters[idx], coastals[idx], biomes[idx], climates[idx], worldSeed);
                }
            }
        }

        long sedNs = System.nanoTime() - phaseSed;
        NS_SED.addAndGet(sedNs);
        LAST_PHASE_MS[2] = sedNs / 1_000_000L;
        // 高山分带：雪线以上铺雪，林线以上草与砾石混杂。只改表层一格，不动高度。
        if (!GeoDebugSwitches.DISABLE_ALPINE_BANDS) {
            AlpineBands.apply(chunk, surfaceYs, steepness, underwaters, skip, capYs, climates, worldSeed);
        }
        long phaseOre = System.nanoTime();
        // Phase 4：地层就位后，按地质条件叠加矿床
        if (!GeoDebugSwitches.DISABLE_ORE_DEPOSITS) {
            if (capital) {
                // Keep shallow deposits out of the constructed foundation, including paths in courtyards.
                OreDeposits.Deposit deposit = OreDeposits.select(chunk, worldSeed);
                if (deposit != null && deposit.y() + deposit.ry() <= capitalLimit)
                    OreDeposits.placeSelected(chunk, deposit);
            } else OreDeposits.generate(chunk, worldSeed);
        }
        long oreNs = System.nanoTime() - phaseOre;
        NS_ORE.addAndGet(oreNs);
        LAST_PHASE_MS[3] = oreNs / 1_000_000L;
        LAST_TOTAL_MS[0] = LAST_PHASE_MS[0] + LAST_PHASE_MS[1] + LAST_PHASE_MS[2] + LAST_PHASE_MS[3];
    }

    /** 高度图不可用时的兜底：从区块顶部向下找第一格非空气方块。 */
    private static int scanSurface(ChunkAccess chunk, int dx, int dz) {
        int topY = chunk.getMaxBuildHeight() - 1;
        for (int si = chunk.getSectionsCount() - 1; si >= 0; si--) {
            LevelChunkSection section = chunk.getSection(si);
            if (section == null || section.hasOnlyAir()) continue;
            int y0 = chunk.getSectionYFromSectionIndex(si) * 16;
            for (int y = y0 + 15; y >= y0; y--) {
                if (!section.getStates().get(dx, y & 15, dz).isAir()) {
                    return y + 1;
                }
            }
        }
        return chunk.getMinBuildHeight();
    }

    /**
     * 列坡度（0=平地）：取四邻域地表高度差的最大值，作为风化剖面的坡度因子。
     *
     * <p>必须用 {@code surfaceYs}（可能被地貌削平过的新地表），不能用 {@code columns[].surfaceY}
     * （原始地表）——否则崖面在风化里会被当成缓坡，长出一层不该有的土壤。
     */
    private static int columnSlope(int[] surfaceYs, int dx, int dz) {
        int height = surfaceYs[dx * 16 + dz];
        int maxDiff = 0;
        if (dx > 0) maxDiff = Math.max(maxDiff, Math.abs(height - surfaceYs[(dx - 1) * 16 + dz]));
        if (dx < 15) maxDiff = Math.max(maxDiff, Math.abs(height - surfaceYs[(dx + 1) * 16 + dz]));
        if (dz > 0) maxDiff = Math.max(maxDiff, Math.abs(height - surfaceYs[dx * 16 + (dz - 1)]));
        if (dz < 15) maxDiff = Math.max(maxDiff, Math.abs(height - surfaceYs[dx * 16 + (dz + 1)]));
        return maxDiff;
    }

    /**
     * A：这一列是否贴着海——5×5 邻域里有列的海底面低于海平面即算。
     *
     * <p>区块边界的列按钳制坐标取最近的内侧列，否则每 16 格会出现一条量不到"近海"的环带，
     * 沙滩会沿着区块缝断成方格。
     */
    private static boolean nearSea(int[] oceanFloors, int dx, int dz) {
        for (int ox = -2; ox <= 2; ox++) {
            for (int oz = -2; oz <= 2; oz++) {
                if (ox == 0 && oz == 0) continue;
                int nx = Math.max(0, Math.min(15, dx + ox));
                int nz = Math.max(0, Math.min(15, dz + oz));
                if (oceanFloors[nx * 16 + nz] <= SEA_LEVEL - 2) return true;
            }
        }
        return false;
    }

    /**
     * P1：3 格取样的平均坡度（格/格），比 {@link #columnSlope} 的单格最大高差稳定。
     *
     * <p>每个方向取"还能走的最远步长"（最多 3 格）而不是固定 3 格：区块边缘只有一侧有邻居，
     * 固定步长会在每区块边界留一圈量不到坡度的窄带，裸岩面积上因此出现整齐的方格缝。
     */
    private static float columnSteepness(int[] surfaceYs, int dx, int dz) {
        int height = surfaceYs[dx * 16 + dz];
        float best = 0f;
        int[][] dirs = { {1, 0}, {-1, 0}, {0, 1}, {0, -1} };
        for (int[] dir : dirs) {
            for (int step = 3; step >= 1; step--) {
                int nx = dx + dir[0] * step;
                int nz = dz + dir[1] * step;
                if (nx < 0 || nx > 15 || nz < 0 || nz > 15) continue;
                float grade = Math.abs(surfaceYs[nx * 16 + nz] - height) / (float) step;
                if (grade > best) best = grade;
                break;
            }
        }
        return best;
    }

    /**
     * P1：陡坡裸岩。
     *
     * <p>坡度超过随机阈值（约 32°–41°）后，把风化剖面整段换成该深度真实的岩层；
     * 实际厚度取「风化底界」但限制在 2–8 格，避免热带厚风化壳在 45° 坡上被整面剥光。
     * 阈值与厚度都带坐标抖动，裸岩边界因此是锯齿状而不是一条整齐的等高线。
     *
     * <p>岩层用与写循环相同的快/慢路径计算，保证崖顶露出的岩性与下方剖面连续；
     * 只替换自然地表方块，遇到建筑/矿石/水立即停止。
     */
    private static void applySurfaceCover(ChunkAccess chunk, CachedColumn[] columns, int[] surfaceYs,
                                          float[] steepness, WeatheringProfile[] weatherings,
                                          boolean[] fastPaths, int[] dipShifts,
                                          float[] foldOffsets, float[] dipOffsets,
                                          boolean[] underwaters, boolean[] skip, int[] capYs, long worldSeed) {
        int chunkStartX = chunk.getPos().getMinBlockX();
        int chunkStartZ = chunk.getPos().getMinBlockZ();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int idx = dx * 16 + dz;
                if (skip[idx] || underwaters[idx] || capYs[idx] > 0) continue;
                int wx = chunkStartX + dx;
                int wz = chunkStartZ + dz;
                float grade = steepness[idx];
                float threshold = 0.60f + 0.30f * coverHash(wx, wz, 0x5C0A1L);
                if (grade < threshold) continue;

                // 陡坡上整段风化壳都不该保留：露出的是它下面那层岩。
                int weatheredEnd = 3 + weatherings[idx].totalDepth();
                // A：剥离厚度跟陡度挂钩——刚过阈值的缓陡交界只剥薄薄一层（留土缝与草根），
                // 真正的崖面才整段剥到风化底界，避免整片山坡糊成一整块灰岩。
                float excess = grade - threshold;
                int cover;
                if (excess > 0.60f) {
                    cover = Math.min(8, weatheredEnd);
                } else if (excess > 0.28f) {
                    cover = Math.min(6, Math.max(2, weatheredEnd - 1));
                } else {
                    cover = Math.min(3, Math.max(2, weatheredEnd - 2));
                }
                if (coverHash(wx, wz, 0x5C0A2L) < 0.30f) cover++;
                else if (coverHash(wx, wz, 0x5C0A2L) > 0.75f) cover--;
                if (cover < 2) cover = 2;
                if (cover > 8) cover = 8;
                // A：缓陡交界留草岛，裸岩边界不会像等高线一样整齐。
                if (excess < 0.35f && coverHash(wx, wz, 0x5C0A3L) < 0.22f) continue;

                int surfaceY = surfaceYs[idx];
                CachedColumn cached = columns[idx];
                boolean fastPath = fastPaths[idx];
                float foldOffset = foldOffsets[idx];
                float dipOffset = dipOffsets[idx];
                int dipShift = dipShifts[idx];
                for (int i = 0; i < cover; i++) {
                    int y = surfaceY - 1 - i;
                    if (y < chunk.getMinBuildHeight() || y >= chunk.getMaxBuildHeight()) break;
                    LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                    if (section == null) break;
                    BlockState existing = section.getStates().get(dx, y & 15, dz);
                    if (!isCoverHost(existing)) break; // 建筑/水/矿石：不碰，也不再往下替换
                    if (playerTouched(wx, y, wz)) break; // 玩家刚动过的格子：整列都不再剥

                    int depth = surfaceY - y;
                    BlockState rock;
                    if (fastPath) {
                        int d = depth + foldShiftFor(depth, foldOffset) + dipShift;
                        d = Math.max(0, d);
                        rock = stateOf(cached.rockWithInterbeds(cached.findUnitIndex(d), d));
                    } else {
                        FaultResult fr = GeoStructure.computeFaultEffect(wx, y, wz, worldSeed);
                        rock = computeRock(wx, y, wz, cached, foldOffset, dipOffset, fr);
                    }
                    if (rock != null && rock != existing) {
                        section.getStates().set(dx, y & 15, dz, rock);
                    }
                }
            }
        }
    }

    /** P1：允许被裸岩替换的自然地表方块（草/土/砂/砾/黏土/雪/风化壳/8 种土壤）。 */
    static boolean isCoverHost(BlockState state) {
        if (state.isAir()) return false;
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.SNOW)
                || state.is(Blocks.SNOW_BLOCK)) {
            return true;
        }
        if (state.is(ModBlocks.REGOLITH.get()) || state.is(ModBlocks.SHATTERED_BEDROCK.get())) {
            return true;
        }
        // 8 种土壤方块（*_soil / *_grass_soil）：按注册名判断，避免依赖标签同步
        String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK
            .getKey(state.getBlock()).getPath();
        return path.startsWith("mollisol") || path.startsWith("alfisol") || path.startsWith("spodosol")
            || path.startsWith("oxisol") || path.startsWith("vertisol") || path.startsWith("histosol")
            || path.startsWith("entisol") || path.startsWith("gelisol");
    }

    /** P1：0–1 的坐标哈希，用来抖动裸岩阈值与覆盖厚度（避免整齐边界）。 */
    private static float coverHash(int x, int z, long salt) {
        long h = GeoNoise.seedHashLong(x, z, salt);
        return ((h >>> 11) & 0xFFFF) / (float) 0xFFFF;
    }

    public static CachedColumn buildColumn(int x, int z, int surfaceY, long worldSeed) {
        return buildColumn(x, z, surfaceY, surfaceY, worldSeed);
    }

    public static CachedColumn buildColumn(int x, int z, int surfaceY, int oceanFloorY, long worldSeed) {
        TectonicDomain domain = effectiveDomain(x, z, oceanFloorY, worldSeed);
        return buildColumn(x, z, surfaceY, worldSeed, domain,
            GeoTectonics.domainBoundaryDecay(x, z, worldSeed, domain));
    }

    /**
     * 建列核心：构造域与边界衰减由调用方传入。
     *
     * <p>这两样在 {@code applyStrata} 里本来就要算（域用来判断"陆地误判成洋盆"、衰减用来算褶皱与倾角），
     * 每列各算一次等于白跑一遍 {@code computeDomain}（约 13 个 perlin）与 2 个 perlin。
     *
     * @param decay 边界衰减 {@link GeoTectonics#domainBoundaryDecay}，用于变质核范围
     */
    public static CachedColumn buildColumn(int x, int z, int surfaceY, long worldSeed,
                                           TectonicDomain domain, float decay) {
        List<StratigraphicUnit> column = GeoTectonics.selectColumn(x, z, worldSeed, domain);
        StructuralStyle style = GeoTectonics.computeStyle(x, z, worldSeed, domain);
        // 次岩性分布用一个**全局连续**的种子：省区种子在省界两侧不相关，
        // 岩相斑块会沿着省界线突然截断。
        long faciesSeed = faciesSeed(worldSeed);

        IntrusionProfile intrusion = Intrusions.compute(x, z, surfaceY, domain, worldSeed);

        float metamorphicCore = (domain == TectonicDomain.OROGENIC_BELT || domain == TectonicDomain.VOLCANIC_ARC)
            ? decay
            : 0f;

        return new CachedColumn(x, z, surfaceY, column, domain, style, worldSeed, faciesSeed,
            intrusion, metamorphicCore);
    }

    /** 次岩性种子的缓存：它与坐标无关、只随世界种子变，原先每列都重算一次。 */
    private static volatile long cachedFaciesSeedKey = Long.MIN_VALUE;
    private static volatile long cachedFaciesSeedValue;

    private static long faciesSeed(long worldSeed) {
        long key = worldSeed + 0xFA0E5L;
        if (cachedFaciesSeedKey != key) {
            cachedFaciesSeedValue = GeoNoise.seedHashLong(17, 29, key);
            cachedFaciesSeedKey = key;
        }
        return cachedFaciesSeedValue;
    }

    /**
     * 修正“陆地被构造域噪声判定为洋盆”的不一致：
     * 固体地面高于大陆架下限（海平面 - 6 格）时，不再使用洋壳玄武岩，
     * 而按海拔改用海岸/陆相序列（浅海陆架同样属于陆壳沉积，不应是玄武岩）。
     */
    public static TectonicDomain effectiveDomain(int x, int z, int oceanFloorY, long worldSeed) {
        TectonicDomain domain = GeoTectonics.computeDomain(x, z, worldSeed);
        if (domain == TectonicDomain.OCEANIC_BASIN && oceanFloorY >= SEA_LEVEL - 6) {
            return oceanFloorY >= SEA_LEVEL + 12
                ? TectonicDomain.PLATFORM
                : TectonicDomain.PASSIVE_MARGIN;
        }
        return domain;
    }

    /**
     * B 方案：褶皱位移随深度放大 —— 浅部 0.55 倍、90 格以下 1.25 倍。
     *
     * <p>所有深度加同一个位移时，层界永远互相平行（只是整包一起上下起伏），看着就像
     * 被人拿尺子对齐过的千层糕。按深度缩放后，上部层界平缓、下部层界被压得更紧，
     * 层与层的间距随深度变化，才像被挤压过的岩层。
     */
    static int foldShiftFor(int depthBelowSurface, float foldOffset) {
        float factor = 0.55f + 0.7f * Math.min(1f, depthBelowSurface / 90f);
        return (int) (foldOffset * factor);
    }

    public static BlockState computeRock(int x, int y, int z, CachedColumn cached,
                                          float foldOffset, float dipOffset, FaultResult faultResult) {
        if (cached.column.isEmpty()) {
            return ModGeoBlocks.BASALT_BLOCK.get().defaultBlockState();
        }

        float unconformityFold = 0f;
        if (cached.unconformityOldFold != 0f && y <= cached.unconformityY) {
            float fade = Math.min(1.0f, (cached.unconformityY - y) / 10.0f);
            unconformityFold = cached.unconformityOldFold * fade;
        }

        // 真倾角：倾角偏移把水平层理转成倾斜层界（层界随 u 线性抬降）。
        // 两条路径（本方法与快速路径）必须用**同一个**位移公式，否则交界处会多出一道台阶：
        // 这里统一走 foldShiftFor(depth, foldOffset)，快速路径也调它。
        int effectiveDepth = (cached.surfaceY - y)
            + foldShiftFor(cached.surfaceY - y, foldOffset) + (int)dipOffset + (int)unconformityFold;

        RockClass rock = baseRock(x, y, z, cached, effectiveDepth, faultResult);
        if (rock == null) return null;

        // Phase 3：先区域变质，再叠加侵入体/接触变质晕
        rock = Metamorphism.regional(rock, cached, cached.surfaceY - y);

        if (cached.intrusion != null) {
            RockClass intrusiveRock = cached.intrusion.resolve(x, y, z, cached.surfaceY);
            if (intrusiveRock != null) {
                rock = intrusiveRock;
            }
        }

        return stateOf(rock);
    }

    private static RockClass baseRock(int x, int y, int z, CachedColumn cached,
                                      int effectiveDepth,
                                      FaultResult faultResult) {
        RockClass[] rocks = cached.unitRock;
        RockClass basement = rocks[rocks.length - 1];

        if (effectiveDepth < 0) return null;
        if (effectiveDepth > cached.totalThickness) {
            return basement;
        }

        if (faultResult.inDamageZone()) {
            return faultResult.brecciaRock();
        }

        effectiveDepth += (int)faultResult.verticalOffset();
        if (effectiveDepth < 0) effectiveDepth = 0;
        if (effectiveDepth > cached.totalThickness) return basement;
        // A 方案：层内薄夹层叠在基础岩性之上（断层的角砾带在上一步已经返回，不叠夹层）
        int unitIndex = cached.findUnitIndex(effectiveDepth);
        return cached.rockWithInterbeds(unitIndex, effectiveDepth);
    }

    /** 岩性 → 方块状态的缓存（注册表冻结后惰性填充）。 */
    private static final BlockState[] ROCK_STATES = new BlockState[RockClass.values().length];

    static BlockState stateOf(RockClass rock) {
        BlockState state = ROCK_STATES[rock.ordinal()];
        if (state == null) {
            state = ModGeoBlocks.getBlock(rock).defaultBlockState();
            ROCK_STATES[rock.ordinal()] = state;
        }
        return state;
    }

    public static RockClass getSurfaceRockClass(int x, int z, long worldSeed) {
        return getSurfaceRockClass(x, z, 0, worldSeed);
    }

    public static RockClass getSurfaceRockClass(int x, int z, int oceanFloorY, long worldSeed) {
        CachedColumn cached = ColumnCache.find(x, z, worldSeed);
        if (cached != null && !cached.column.isEmpty()) {
            return cached.column.get(0).primaryRock();
        }
        TectonicDomain domain = effectiveDomain(x, z, oceanFloorY, worldSeed);
        List<StratigraphicUnit> column = GeoTectonics.selectColumn(x, z, worldSeed, domain);
        if (column.isEmpty()) return RockClass.BASALT;
        return column.get(0).primaryRock();
    }

    /**
     * Phase 5（P5-3）：供地表特征使用——计算某列的风化剖面。
     * <p>
     * 露头、砾石与坡积岩屑据此判断“某处是否已经风化到基岩裸露”。
     */
    public static WeatheringProfile weatheringAt(net.minecraft.world.level.WorldGenLevel level, int x, int z) {
        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        int oceanFloorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        int slope = 0;
        int[][] dirs = { {2, 0}, {-2, 0}, {0, 2}, {0, -2} };
        for (int[] d : dirs) {
            int neighbor = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x + d[0], z + d[1]);
            slope = Math.max(slope, Math.abs(surfaceY - neighbor) / 2);
        }
        boolean underwater = oceanFloorY < surfaceY - 2;
        Biome.ClimateSettings climate = level.getBiome(new net.minecraft.core.BlockPos(x, surfaceY, z))
            .value().getModifiedClimateSettings();
        RockClass topRock = getSurfaceRockClass(x, z, oceanFloorY, level.getSeed());
        return WeatheringProfile.compute(climate.temperature(), climate.downfall(), slope, underwater,
            topRock, x, z, level.getSeed());
    }

    public static BlockState getSurfaceRock(int x, int z, long worldSeed) {
        RockClass rock = getSurfaceRockClass(x, z, worldSeed);
        return ModGeoBlocks.getBlock(rock).defaultBlockState();
    }

    public static boolean isReplaceable(BlockState state) {
        return state.is(Blocks.STONE)
            || state.is(Blocks.DEEPSLATE)
            || state.is(Blocks.TUFF)
            || state.is(Blocks.GRANITE)
            || state.is(Blocks.DIORITE)
            || state.is(Blocks.ANDESITE);
    }

    // ── 岱崮 ────────────────────────────────────────────────────────────────
    // 崮是“上硬下软”的方山：顶平、身陡、麓缓。地形那一侧由 noise_settings 的
    // uplift/daigu_mask、uplift/daigu_level 两个密度函数生成（见
    // tools/dev/gen_real_terrain_worldgen.py），这里负责把岩性与这两个函数对齐：
    // 顶层是张夏组鲕粒灰岩帽，帽下的层界以崮顶海拔为基准，所以崖面上看到的是水平层理。

    /** 崮顶灰岩帽厚度（格）：张夏组鲕粒灰岩，实际 4–32 米，这里取一个稳定值。 */
    private static final int DAIGU_CAP_THICKNESS = 7;

    /**
     * 地层只铺到地表以下多少格。768 格高的世界里按整列铺到基岩要 600+ 格/列，单区块能到 300ms，
     * 传送时区块生成被拖死（日志 avg 309 ms/chunk）。默认 160 格，够矿洞/崖面看层理；
     * 需要全深度时加 JVM 参数 -Dforgeborneodyssey.strataDepth=800。
     */
    private static final int STRATA_DEPTH_BELOW_SURFACE =
        Integer.getInteger("forgeborneodyssey.strataDepth", 160);

    /** 与生成器同名的密度函数（data/forgeborneodyssey/worldgen/density_function/uplift/）。 */
    private static final ResourceLocation DAIGU_MASK_ID =
        new ResourceLocation("forgeborneodyssey", "uplift/daigu_mask");
    private static final ResourceLocation DAIGU_LEVEL_ID =
        new ResourceLocation("forgeborneodyssey", "uplift/daigu_level");

    /**
     * 算出每列的崮顶海拔。
     *
     * <p>密度函数每列算一次（只在 435 米以上的列算，代价可忽略），返回 0 表示这一列
     * 不在崮上；否则返回崮顶的绝对 y。崖壁列（地表低于崮顶）也算在崮上，
     * 这样它们也能拿到水平层理。
     */
    private static int[] computeDaiguCaps(ChunkAccess chunk, int[] surfaceYs, RegistryAccess registries) {
        int[] caps = new int[256];
        if (registries == null) return caps;
        DensityFunction mask;
        DensityFunction level;
        try {
            Registry<DensityFunction> registry = registries.registryOrThrow(Registries.DENSITY_FUNCTION);
            mask = registry.get(DAIGU_MASK_ID);
            level = registry.get(DAIGU_LEVEL_ID);
        } catch (RuntimeException ex) {
            return caps;
        }
        if (mask == null || level == null) return caps;

        int chunkStartX = chunk.getPos().getMinBlockX();
        int chunkStartZ = chunk.getPos().getMinBlockZ();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int idx = dx * 16 + dz;
                int surfaceY = surfaceYs[idx];
                if (surfaceY < 435) continue;
                DensityFunction.SinglePointContext ctx =
                    new DensityFunction.SinglePointContext(chunkStartX + dx, 0, chunkStartZ + dz);
                if (mask.compute(ctx) < 0.12) continue;
                int capY = (int) Math.round(128.0 + 128.0 * level.compute(ctx));
                // 崖壁列的地表低于崮顶，但仍在崮体范围内；比地面高 100 格以上的不算。
                if (capY >= surfaceY - 1 && capY - surfaceY <= 100) {
                    caps[idx] = capY;
                }
            }
        }
        return caps;
    }

    /** 地表薄土层：崮顶要换成裸灰岩，所以这几类方块也允许被覆盖。 */
    private static boolean isSoilLike(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.GRASS_BLOCK
            || block == Blocks.DIRT
            || block == Blocks.COARSE_DIRT
            || block == Blocks.ROOTED_DIRT
            || block == Blocks.PODZOL
            || block == Blocks.MYCELIUM
            || block == Blocks.SAND
            || block == Blocks.RED_SAND
            || block == Blocks.GRAVEL;
    }
}
