package com.lwx.forgeborneodyssey.geology;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.Holder;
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

    /** 地层写入版本：写进区块 NBT，已处理过的区块重载时直接跳过。 */
    public static final int GEO_VERSION = 3;

    public static void applyStrata(ChunkAccess chunk, long worldSeed) {
        if (GeoDebugSwitches.DISABLE_GEOLOGY) return;
        int chunkStartX = chunk.getPos().getMinBlockX();
        int chunkStartZ = chunk.getPos().getMinBlockZ();

        long phaseBuild = System.nanoTime();
        CachedColumn[] columns = new CachedColumn[256];
        float[] foldOffsets = new float[256];
        float[] dipOffsets = new float[256];
        FaultResult[][] faultBands = new FaultResult[256][];
        WeatheringProfile[] weatherings = new WeatheringProfile[256];
        boolean[] fastPaths = new boolean[256];
        int[] foldShifts = new int[256];
        int[] dipShifts = new int[256];
        int[] surfaceYs = new int[256];
        int[] oceanFloors = new int[256];
        boolean[] skip = new boolean[256];
        Holder<Biome>[] biomes = new Holder[256];
        Biome.ClimateSettings[] climates = new Biome.ClimateSettings[256];
        int[] slopes = new int[256];
        boolean[] underwaters = new boolean[256];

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
                CachedColumn cached = buildColumn(x, z, surfaceY, oceanFloorY, worldSeed);
                columns[idx] = cached;
                foldOffsets[idx] = GeoStructure.computeFoldOffset(
                    x, z, cached.style, worldSeed, cached.domain);
                // Phase 8-0：真倾角——层界倾斜面
                dipOffsets[idx] = GeoStructure.computeDipOffset(
                    x, z, cached.style, worldSeed, cached.domain);
                // Phase 8-0：断层按每个 section 的中心高度采样，得到随深度倾斜的断层面
                FaultResult[] bands = new FaultResult[chunk.getSectionsCount()];
                int minY = chunk.getMinBuildHeight();
                for (int b = 0; b < bands.length; b++) {
                    bands[b] = GeoStructure.computeFaultEffect(x, minY + b * 16 + 8, z, worldSeed);
                }
                faultBands[idx] = bands;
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
                slopes[idx] = columnSlope(columns, dx, dz);
                underwaters[idx] = oceanFloors[idx] < surfaceY - 2;
                biomes[idx] = chunk.getNoiseBiome(dx >> 2, 4, dz >> 2);
                climates[idx] = biomes[idx].value().getModifiedClimateSettings();
                weatherings[idx] = WeatheringProfile.compute(
                    climates[idx].temperature(), climates[idx].downfall(), slopes[idx], underwaters[idx],
                    cached.column.get(0).primaryRock(), x, z, worldSeed);
                boolean faultFree = true;
                for (FaultResult fr : faultBands[idx]) {
                    if (fr.inDamageZone() || Math.abs(fr.verticalOffset()) >= 0.5f) {
                        faultFree = false;
                        break;
                    }
                }
                fastPaths[idx] = !cached.style.hasAngularUnconformity()
                    && cached.intrusion == null
                    && cached.metamorphicCore <= 0f
                    && faultFree;
                foldShifts[idx] = fastPaths[idx] ? Math.max((int) foldOffsets[idx], 0) : 0;
                dipShifts[idx] = fastPaths[idx] ? (int) dipOffsets[idx] : 0;
            }
        }

        // 按 section 外层循环：整段没有可替换方块的 section（空气、已纯地质层）直接跳过，
        // 避免逐方块扫描 98k 格，这是创建世界时的主要开销。
        NS_BUILD.addAndGet(System.nanoTime() - phaseBuild);
        long phaseWrite = System.nanoTime();
        // 注意：getSection(int) 要的是 0..getSectionsCount()-1 的数组下标，
        // 不是 section Y（-4..19），所以用下标循环再换算 y0。
        for (int si = 0; si < chunk.getSectionsCount(); si++) {
            LevelChunkSection section = chunk.getSection(si);
            if (section == null) continue;
            if (!section.getStates().maybeHas(GeoStrataReplacer::isReplaceable)) continue;
            int y0 = chunk.getSectionYFromSectionIndex(si) * 16;
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    int idx = dx * 16 + dz;
                    if (skip[idx]) continue;
                    int surfaceY = surfaceYs[idx];
                    int top = Math.min(surfaceY - 1, y0 + 15);
                    if (y0 > top) continue;

                    WeatheringProfile weathering = weatherings[idx];
                    CachedColumn cached = columns[idx];
                    FaultResult[] bands = faultBands[idx];
                    float foldOffset = foldOffsets[idx];
                    float dipOffset = dipOffsets[idx];
                    boolean fastPath = fastPaths[idx];
                    int foldShift = foldShifts[idx];
                    int dipShift = dipShifts[idx];
                    int minBuildY = chunk.getMinBuildHeight();
                    int bandCount = bands.length;

                    int soilEnd = 3 + weathering.soilDepth();
                    int saproliteEnd = soilEnd + weathering.saproliteDepth();
                    int weatheredEnd = saproliteEnd + weathering.weatheredDepth();

                    for (int y = y0; y <= top; y++) {
                        BlockState existing = section.getStates().get(dx, y & 15, dz);
                        if (!isReplaceable(existing)) {
                            continue;
                        }

                        int depth = surfaceY - y;
                        if (depth >= 3) {
                            if (depth < soilEnd) {
                                section.getStates().set(dx, y & 15, dz, weathering.soil());
                                continue;
                            }
                            if (depth < saproliteEnd) {
                                section.getStates().set(dx, y & 15, dz, ModBlocks.REGOLITH.get().defaultBlockState());
                                continue;
                            }
                            if (depth < weatheredEnd) {
                                section.getStates().set(dx, y & 15, dz, ModBlocks.SHATTERED_BEDROCK.get().defaultBlockState());
                                continue;
                            }
                        } else {
                            // 顶部两格保留原版地表（草方块/沙子），风化剖面从第三格开始
                            continue;
                        }

                        BlockState rock;
                        if (fastPath) {
                            int d = depth + foldShift + dipShift;
                            rock = stateOf(cached.unitRock[cached.findUnitIndex(Math.max(0, d))]);
                        } else {
                            int bi = Math.min(bandCount - 1, Math.max(0, (y - minBuildY) >> 4));
                            rock = computeRock(chunkStartX + dx, y, chunkStartZ + dz, cached,
                                foldOffset, dipOffset, bands[bi]);
                        }
                        // 必须跟“这一格现有的方块”比较：只跳过本来就正确的写入，
                        // 而不是跟上一格的岩石比较（那样同层连续方块会被整段漏掉）。
                        if (rock != null && rock != existing) {
                            // Phase 6-5 成岩：浅埋沉积岩按压实率退回松散沉积物
                            section.getStates().set(dx, y & 15, dz,
                                DiageneticState.soften(rock, chunkStartX + dx, y, chunkStartZ + dz, depth));
                        }
                    }
                }
            }
        }

        NS_WRITE.addAndGet(System.nanoTime() - phaseWrite);
        long phaseSed = System.nanoTime();
        // Phase 6：在风化剖面之上叠加第四纪地表沉积（风成砂/钙结层/河流冲积/海滩砂）
        if (!GeoDebugSwitches.DISABLE_SURFACE_SEDIMENTS) {
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    int idx = dx * 16 + dz;
                    if (skip[idx]) continue;
                    SurfaceSediments.apply(chunk, dx, dz, surfaceYs[idx], chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, dx, dz),
                        slopes[idx], underwaters[idx], biomes[idx], climates[idx], worldSeed);
                }
            }
        }

        NS_SED.addAndGet(System.nanoTime() - phaseSed);
        long phaseOre = System.nanoTime();
        // Phase 4：地层就位后，按地质条件叠加矿床
        if (!GeoDebugSwitches.DISABLE_ORE_DEPOSITS) {
            OreDeposits.generate(chunk, worldSeed);
        }
        NS_ORE.addAndGet(System.nanoTime() - phaseOre);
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
     */
    private static int columnSlope(CachedColumn[] columns, int dx, int dz) {
        int height = columns[dx * 16 + dz].surfaceY;
        int maxDiff = 0;
        if (dx > 0) maxDiff = Math.max(maxDiff, Math.abs(height - columns[(dx - 1) * 16 + dz].surfaceY));
        if (dx < 15) maxDiff = Math.max(maxDiff, Math.abs(height - columns[(dx + 1) * 16 + dz].surfaceY));
        if (dz > 0) maxDiff = Math.max(maxDiff, Math.abs(height - columns[dx * 16 + (dz - 1)].surfaceY));
        if (dz < 15) maxDiff = Math.max(maxDiff, Math.abs(height - columns[dx * 16 + (dz + 1)].surfaceY));
        return maxDiff;
    }

    public static CachedColumn buildColumn(int x, int z, int surfaceY, long worldSeed) {
        return buildColumn(x, z, surfaceY, surfaceY, worldSeed);
    }

    public static CachedColumn buildColumn(int x, int z, int surfaceY, int oceanFloorY, long worldSeed) {
        TectonicDomain domain = effectiveDomain(x, z, oceanFloorY, worldSeed);
        List<StratigraphicUnit> column = GeoTectonics.selectColumn(x, z, worldSeed, domain);
        StructuralStyle style = GeoTectonics.computeStyle(x, z, worldSeed, domain);
        long columnSeed = GeoNoise.seedHashLong(x, z, worldSeed + 314159);

        IntrusionProfile intrusion = Intrusions.compute(x, z, surfaceY, domain, worldSeed);

        float metamorphicCore = (domain == TectonicDomain.OROGENIC_BELT || domain == TectonicDomain.VOLCANIC_ARC)
            ? GeoTectonics.domainBoundaryDecay(x, z, worldSeed, domain)
            : 0f;

        return new CachedColumn(x, z, surfaceY, column, domain, style, worldSeed, columnSeed,
            intrusion, metamorphicCore);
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

        // 真倾角：倾角偏移把水平层理转成倾斜层界（层界随 u 线性抬降）
        float effectiveSurfaceY = cached.surfaceY + foldOffset + dipOffset + unconformityFold;

        RockClass rock = baseRock(x, y, z, cached, effectiveSurfaceY, cached.totalThickness, faultResult);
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
                                      float effectiveSurfaceY, float totalThickness,
                                      FaultResult faultResult) {
        RockClass[] rocks = cached.unitRock;
        RockClass basement = rocks[rocks.length - 1];

        if (y < effectiveSurfaceY - totalThickness) {
            return basement;
        }

        int effectiveDepth = (int)(effectiveSurfaceY - y);
        if (effectiveDepth < 0) return null;

        if (faultResult.inDamageZone()) {
            return faultResult.brecciaRock();
        }

        effectiveDepth += (int)faultResult.verticalOffset();
        if (effectiveDepth < 0) effectiveDepth = 0;
        return rocks[cached.findUnitIndex(effectiveDepth)];
    }

    /** 岩性 → 方块状态的缓存（注册表冻结后惰性填充）。 */
    private static final BlockState[] ROCK_STATES = new BlockState[RockClass.values().length];

    private static BlockState stateOf(RockClass rock) {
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
}
