package com.lwx.forgeborneodyssey.geology;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Phase 4：矿床生成。
 * <p>
 * 先判定地质前提（大地构造域、岩性、侵入体、断裂、沉积相），再在区块内雕刻矿体；
 * 每个矿床内部按“中心→边缘”做品位分带：中心高品位、边部低品位（低品位大矿 vs 高品位小矿）。
 * 矿体只替换地质系统生成的可替换围岩，不会覆盖玩家建筑或空气/水；区块反复加载结果一致。
 *
 * <ul>
 *   <li>{@link DepositType#PORPHYRY_COPPER} 斑岩铜钼矿：岩基顶部筒状，低品位大储量，中心富铜钼、边缘浸染状；</li>
 *   <li>{@link DepositType#SKARN} 矽卡岩多金属矿：岩基外缘与碳酸盐岩接触带，小体积高品位 Fe-Cu-W；</li>
 *   <li>{@link DepositType#QUARTZ_VEIN_GOLD} 石英脉型金矿：断裂带控制，脉状；</li>
 *   <li>{@link DepositType#BANDED_IRON} 条带状铁建造（BIF）：前寒武纪变质基底，薄层状条带；</li>
 *   <li>{@link DepositType#SEDIMENTARY_COPPER} 沉积型（层控）铜矿：还原性页岩/粉砂岩层位，透镜状；</li>
 *   <li>{@link DepositType#VMS_SULFIDE} VMS 海相火山成因块状硫化物：洋壳玄武岩顶部，近海底；</li>
 *   <li>{@link DepositType#SEDEX_PBZN} SEDEX 喷流-沉积型铅锌矿：裂谷/被动边缘深水相，层状透镜；</li>
 *   <li>{@link DepositType#PLACER} 砂矿（锡/金）：河床、滨海砂砾层中的近地表透镜。</li>
 * </ul>
 */
public final class OreDeposits {

    private OreDeposits() {}

    /** 一个待成型的矿体（选区结果，尚未雕刻） */
    public record Deposit(DepositType type, int x, int y, int z, int rx, int ry, int rz, long seed) {}

    /** 围岩白名单（延迟构建：注册完成后才能解析 RegistryObject） */
    private static Set<Block> hostBlocks;

    private static Set<Block> hosts() {
        Set<Block> set = hostBlocks;
        if (set == null) {
            set = new HashSet<>();
            set.add(Blocks.GRANITE);
            set.add(Blocks.DIORITE);
            set.add(Blocks.ANDESITE);
            set.add(Blocks.BASALT);
            for (Supplier<Block> rock : ModGeoBlocks.GEO_ROCKS.values()) {
                set.add(rock.get());
            }
            hostBlocks = set;
        }
        return set;
    }

    // ------------------------------------------------------------------
    // 选区：只做条件判定与几何计算，不写方块
    // ------------------------------------------------------------------

    public static Deposit select(ChunkAccess chunk, long worldSeed) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();

        long h = GeoNoise.seedHashLong(chunk.getPos().x, chunk.getPos().z, worldSeed + 0xD0E5);
        double roll = unit(h >>> 12);

        int lx = 3 + (int)((h >>> 20) % 11); // 3..13
        int lz = 3 + (int)((h >>> 27) % 11);
        int x = minX + lx;
        int z = minZ + lz;
        int surfaceY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, lx, lz);
        int oceanFloorY = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, lx, lz);
        if (surfaceY <= 0) return null;

        // 该列在 applyStrata 里已经建过（同一区块、同一 x/z），直接命中列缓存
        CachedColumn cached = ColumnCache.get(x, z, surfaceY, oceanFloorY, worldSeed);
        if (cached.column.isEmpty()) return null;

        long seed = GeoNoise.seedHashLong(chunk.getPos().x, chunk.getPos().z, worldSeed + 0xE0D);
        int minY = chunk.getMinBuildHeight() + 8;
        int maxY = surfaceY - 8;

        Deposit deposit = switch (cached.domain) {
            case OROGENIC_BELT, VOLCANIC_ARC -> {
                // 斑岩铜矿：岩基顶部，筒状，低品位大储量
                if (cached.intrusion != null
                        && cached.intrusion.type == IntrusionProfile.Type.BATHOLITH
                        && insideBatholith(cached.intrusion, x, z)
                        && roll < 0.22) {
                    int roofY = (int)(surfaceY - cached.intrusion.roofDepth);
                    int cy = clampY(roofY - 8 - rand(seed, x, 1, z, 22), minY, maxY);
                    yield new Deposit(DepositType.PORPHYRY_COPPER, x, cy, z,
                        6 + rand(seed, x, 2, z, 5), 24 + rand(seed, x, 4, z, 16),
                        6 + rand(seed, x, 3, z, 5), seed);
                }
                // 矽卡岩：岩基外缘与碳酸盐岩接触带，小体积高品位
                if (cached.intrusion != null && roll >= 0.22 && roll < 0.50
                        && batholithRim(cached.intrusion, x, z)) {
                    // 交代作用只发生在碳酸盐岩层：按层位取最浅的碳酸盐层，而不是按
                    // roofDepth + 常数硬算（旧算法对不上重标定后的层界，命中率 ~0.4%）。
                    int depth = depthInHost(cached, OreDeposits::isCarbonateHost, 8, 130, seed, x, z, 29);
                    if (depth < 0) yield null;
                    int cy = surfaceY - depth;
                    if (cy < minY || cy > maxY) yield null;
                    yield new Deposit(DepositType.SKARN, x, cy, z,
                        3 + rand(seed, x, 30, z, 3), 2 + rand(seed, x, 31, z, 3),
                        3 + rand(seed, x, 32, z, 3), seed);
                }
                // 石英脉型金矿：断裂带控制
                if (roll >= 0.50 && roll < 0.66 && nearFault(x, z, worldSeed)) {
                    int cy = clampY(surfaceY - (30 + rand(seed, x, 5, z, 96)), minY, maxY);
                    yield new Deposit(DepositType.QUARTZ_VEIN_GOLD, x, cy, z,
                        2 + rand(seed, x, 6, z, 2), 16 + rand(seed, x, 8, z, 18),
                        2 + rand(seed, x, 7, z, 2), seed);
                }
                if (roll >= 0.66 && roll < 0.80) {
                    yield coalSeam(cached, seed, x, z, surfaceY, minY, maxY);
                }
                yield null;
            }
            case SHIELD, PLATFORM -> {
                if (roll < 0.14) {
                    int depth = depthInHost(cached, OreDeposits::isBasementHost, 8, 125, seed, x, z, 9);
                    if (depth < 0) yield null;
                    int cy = surfaceY - depth;
                    if (cy < minY || cy > maxY) yield null;
                    yield new Deposit(DepositType.BANDED_IRON, x, cy, z,
                        8 + rand(seed, x, 10, z, 5), 1 + rand(seed, x, 12, z, 2),
                        8 + rand(seed, x, 11, z, 5), seed);
                }
                if (roll < 0.34) {
                    yield sedimentaryCopper(cached, seed, x, z, surfaceY, minY, maxY);
                }
                if (roll < 0.52) {
                    yield coalSeam(cached, seed, x, z, surfaceY, minY, maxY);
                }
                if (roll < 0.62 && isArid(chunk, x, z, surfaceY)) {
                    yield evaporite(cached, seed, x, z, surfaceY, minY, maxY);
                }
                if (roll < 0.70) {
                    yield oilShale(cached, seed, x, z, surfaceY, minY, maxY);
                }
                yield null;
            }
            case PASSIVE_MARGIN, CONTINENTAL_RIFT -> {
                if (roll < 0.15) {
                    yield sedex(cached, seed, x, z, surfaceY, minY, maxY);
                }
                if (roll < 0.38) {
                    yield sedimentaryCopper(cached, seed, x, z, surfaceY, minY, maxY);
                }
                if (roll < 0.56) {
                    yield coalSeam(cached, seed, x, z, surfaceY, minY, maxY);
                }
                if (roll < 0.66 && isArid(chunk, x, z, surfaceY)) {
                    yield evaporite(cached, seed, x, z, surfaceY, minY, maxY);
                }
                if (roll < 0.74) {
                    yield oilShale(cached, seed, x, z, surfaceY, minY, maxY);
                }
                yield null;
            }
            case OCEANIC_BASIN -> {
                // VMS：洋中脊/弧后盆地的海底热液喷流，沿断裂上升，矿体位于洋壳玄武岩顶部
                if (roll < 0.30 && nearFault(x, z, worldSeed)) {
                    int cy = clampY(oceanFloorY - 8 - rand(seed, x, 17, z, 24), minY, oceanFloorY - 2);
                    yield new Deposit(DepositType.VMS_SULFIDE, x, cy, z,
                        4 + rand(seed, x, 18, z, 4), 2 + rand(seed, x, 19, z, 3),
                        4 + rand(seed, x, 20, z, 4), seed);
                }
                yield null;
            }
            default -> null;
        };

        // 主类型没能落地（围岩不存在、断层条件不满足、气候不符……）时再试一轮浅部沉积矿。
        // 以前这种情况整块概率区间直接白掷，造山带约一半区块因此完全没有矿。
        if (deposit == null) {
            deposit = fallbackDeposit(cached, chunk, seed, x, z, surfaceY, minY, maxY);
        }

        if (deposit != null) {
            return deposit;
        }

        // 骨料矿集：河道/滨岸砂砾层中的建筑用砂砾，独立掷骰
        if (unit(GeoNoise.seedHashLong(x, z, seed + 0xA6617L)) < 0.06
                && isHighEnergyBiome(chunk, x, z, surfaceY)) {
            int depth = 6 + rand(seed, x, 52, z, 24);
            int cy = surfaceY - depth;
            if (cy >= minY && cy <= maxY) {
                return new Deposit(DepositType.AGGREGATE, x, cy, z,
                    5 + rand(seed, x, 53, z, 6), 2 + rand(seed, x, 54, z, 2),
                    5 + rand(seed, x, 55, z, 6), seed);
            }
        }

        // 砂矿：河床/滨海砂砾中的近地表锡金矿，独立掷骰（与骨料用不同哈希，避免相关）
        if (unit(GeoNoise.seedHashLong(x, z, seed + 0x9B0DEL)) < 0.12) {
            return placer(chunk, seed, x, z, oceanFloorY, minY);
        }
        return null;
    }

    private static boolean isHighEnergyBiome(ChunkAccess chunk, int x, int z, int surfaceY) {
        // 按**该列地表高度**取生物群系，而不是写死 y=64：地形起伏大时海平面处的
        // 生物群系和地表完全不是一回事，判据会失效。
        var biome = chunk.getNoiseBiome(x >> 2, Math.max(chunk.getMinBuildHeight(), surfaceY) >> 2, z >> 2);
        return biome.is(net.minecraft.tags.BiomeTags.IS_RIVER) || biome.is(net.minecraft.tags.BiomeTags.IS_BEACH);
    }

    private static boolean isArid(ChunkAccess chunk, int x, int z, int surfaceY) {
        var climate = chunk.getNoiseBiome(x >> 2, Math.max(chunk.getMinBuildHeight(), surfaceY) >> 2, z >> 2)
            .value().getModifiedClimateSettings();
        return climate.temperature() > 0.85f && climate.downfall() < 0.35f;
    }

    /**
     * 兜底矿：主类型没落地时再试一轮。只挑「浅部、常见」的沉积矿，
     * 让每个区块至少有机会拿到一种矿，而不是整块概率区间白掷。
     */
    private static Deposit fallbackDeposit(CachedColumn cached, ChunkAccess chunk, long seed,
                                           int x, int z, int surfaceY, int minY, int maxY) {
        double r = unit(GeoNoise.seedHashLong(x, z, seed + 0x0FA11L));
        if (r < 0.30) return coalSeam(cached, seed, x, z, surfaceY, minY, maxY);
        if (r < 0.55) return oilShale(cached, seed, x, z, surfaceY, minY, maxY);
        if (r < 0.75) return sedimentaryCopper(cached, seed, x, z, surfaceY, minY, maxY);
        if (r < 0.88 && isArid(chunk, x, z, surfaceY)) return evaporite(cached, seed, x, z, surfaceY, minY, maxY);
        return sedex(cached, seed, x, z, surfaceY, minY, maxY);
    }

    /** 煤系：滨海平原/前陆盆地的沼泽相，浅部薄层。 */    private static Deposit coalSeam(CachedColumn cached, long seed, int x, int z,
                                    int surfaceY, int minY, int maxY) {
        int depth = depthInHost(cached, OreDeposits::isCoalHost, 8, 120, seed, x, z, 40);
        if (depth < 0) return null;
        int cy = surfaceY - depth;
        if (cy < minY || cy > maxY) return null;
        return new Deposit(DepositType.COAL_SEAM, x, cy, z,
            6 + rand(seed, x, 41, z, 8), 1 + rand(seed, x, 42, z, 2),
            6 + rand(seed, x, 43, z, 8), seed);
    }

    /** 蒸发岩：干旱气候局限盆地，岩盐/石膏呈薄板层。 */
    private static Deposit evaporite(CachedColumn cached, long seed, int x, int z,
                                     int surfaceY, int minY, int maxY) {
        int depth = depthInHost(cached, OreDeposits::isEvaporiteHost, 8, 120, seed, x, z, 44);
        if (depth < 0) return null;
        int cy = surfaceY - depth;
        if (cy < minY || cy > maxY) return null;
        return new Deposit(DepositType.EVAPORITE, x, cy, z,
            5 + rand(seed, x, 45, z, 7), 1 + rand(seed, x, 46, z, 3),
            5 + rand(seed, x, 47, z, 7), seed);
    }

    /** 油页岩：深水还原环境富有机质页岩层。 */
    private static Deposit oilShale(CachedColumn cached, long seed, int x, int z,
                                    int surfaceY, int minY, int maxY) {
        int depth = depthInHost(cached, OreDeposits::isReducedHost, 10, 140, seed, x, z, 48);
        if (depth < 0) return null;
        int cy = surfaceY - depth;
        if (cy < minY || cy > maxY) return null;
        return new Deposit(DepositType.OIL_SHALE, x, cy, z,
            5 + rand(seed, x, 49, z, 5), 2 + rand(seed, x, 50, z, 3),
            5 + rand(seed, x, 51, z, 5), seed);
    }

    private static Deposit sedex(CachedColumn cached, long seed, int x, int z,
                                 int surfaceY, int minY, int maxY) {
        int depth = depthInHost(cached, OreDeposits::isReducedHost, 10, 160, seed, x, z, 24);
        if (depth < 0) return null;
        int cy = surfaceY - depth;
        if (cy < minY || cy > maxY) return null;
        return new Deposit(DepositType.SEDEX_PBZN, x, cy, z,
            5 + rand(seed, x, 25, z, 4), 2 + rand(seed, x, 26, z, 2),
            5 + rand(seed, x, 27, z, 4), seed);
    }

    private static Deposit placer(ChunkAccess chunk, long seed, int x, int z,
                                  int floorY, int minY) {
        // 只在河床/滨海一带（接近海平面）的砂砾层中形成，避免沙漠沙丘
        if (floorY < 60 || floorY > 66) return null;
        BlockState bed = blockAt(chunk, x, floorY - 1, z);
        if (!isSediment(bed)) return null;

        int cy = floorY - 2 - rand(seed, x, 21, z, 2);
        if (cy < minY) return null;
        return new Deposit(DepositType.PLACER, x, cy, z,
            3 + rand(seed, x, 22, z, 2), 1,
            3 + rand(seed, x, 23, z, 2), seed);
    }

    private static Deposit sedimentaryCopper(CachedColumn cached, long seed, int x, int z,
                                             int surfaceY, int minY, int maxY) {
        int depth = depthInHost(cached, OreDeposits::isReducedHost, 8, 140, seed, x, z, 13);
        if (depth < 0) return null;
        int cy = surfaceY - depth;
        if (cy < minY || cy > maxY) return null;
        return new Deposit(DepositType.SEDIMENTARY_COPPER, x, cy, z,
            6 + rand(seed, x, 14, z, 4), 2 + rand(seed, x, 16, z, 2),
            6 + rand(seed, x, 15, z, 4), seed);
    }

    // ------------------------------------------------------------------
    // 成型：按选区结果雕刻矿体（供世界生成与调试命令共用）
    // ------------------------------------------------------------------

    public static void generate(ChunkAccess chunk, long worldSeed) {
        Deposit deposit = select(chunk, worldSeed);
        if (deposit != null) {
            placeSelected(chunk, deposit);
        }
    }

    static void placeSelected(ChunkAccess chunk, Deposit deposit) {
        place(chunk, fitInChunk(chunk, deposit));
    }

    /**
     * 把椭球收进本区块。
     *
     * <p>矿体只在本区块里雕刻，坐标又被裁到区块边界，于是中心贴近边界时椭球必然缺一瓣
     * （体积保留率 49%–97%，看起来像"被墙切了一刀"）。既然不能跨区块生成，就把半径
     * 收到区块内、把中心挪进来——半径上限 7（区块 16 宽，7 才能完整放下），
     * 大矿体会稍小一点，但形状完整。
     */
    private static Deposit fitInChunk(ChunkAccess chunk, Deposit d) {
        int rx = Math.min(d.rx(), 7);
        int rz = Math.min(d.rz(), 7);
        int lx = Math.max(rx, Math.min(d.x() - chunk.getPos().getMinBlockX(), 15 - rx));
        int lz = Math.max(rz, Math.min(d.z() - chunk.getPos().getMinBlockZ(), 15 - rz));
        int ry = Math.max(1, Math.min(d.ry(), d.y() - chunk.getMinBuildHeight() - 1));
        int x = chunk.getPos().getMinBlockX() + lx;
        int z = chunk.getPos().getMinBlockZ() + lz;
        if (x == d.x() && z == d.z() && rx == d.rx() && ry == d.ry() && rz == d.rz()) return d;
        return new Deposit(d.type(), x, d.y(), z, rx, ry, rz, d.seed());
    }

    public static void place(ChunkAccess chunk, Deposit deposit) {
        switch (deposit.type()) {
            // 斑岩：中心高品位细脉浸染，边部低品位；筒状大体积
            case PORPHYRY_COPPER -> carveLayered(chunk, deposit, new Stratum[]{
                new Stratum(0.25, 0.80, new Block[]{
                    ModBlocks.CHALCOPYRITE_ORE.get(), ModBlocks.BORNITE_ORE.get(),
                    ModBlocks.MOLYBDENITE_ORE.get(), ModBlocks.QUARTZ_VEIN_BLOCK.get()
                }, new int[]{45, 15, 10, 30}),
                new Stratum(0.65, 0.40, new Block[]{
                    ModBlocks.MIXED_COPPER_ORE.get(), ModBlocks.CHALCOPYRITE_ORE.get(),
                    ModBlocks.BORNITE_ORE.get(), ModBlocks.QUARTZ_VEIN_BLOCK.get()
                }, new int[]{35, 25, 10, 30}),
                new Stratum(1.0, 0.15, new Block[]{
                    ModBlocks.QUARTZ_VEIN_BLOCK.get(), ModBlocks.MIXED_COPPER_ORE.get(),
                    ModBlocks.CHALCOPYRITE_ORE.get()
                }, new int[]{55, 30, 15})
            }, OreDeposits::isIntrusiveHost);
            // 矽卡岩：内接触带磁铁矿+白钨矿，中部铜铅锌，外带矽卡岩矿物；小体积高品位
            case SKARN -> carveLayered(chunk, deposit, new Stratum[]{
                new Stratum(0.30, 0.90, new Block[]{
                    ModBlocks.MAGNETITE_ORE.get(), ModBlocks.SCHEELITE_ORE.get(),
                    ModBlocks.CHALCOPYRITE_ORE.get(), ModBlocks.MASSIVE_SKARN_ORE.get()
                }, new int[]{35, 15, 25, 25}),
                new Stratum(0.70, 0.60, new Block[]{
                    ModBlocks.CHALCOPYRITE_ORE.get(), ModBlocks.GALENA_ORE.get(),
                    ModBlocks.SPHALERITE_ORE.get(), ModBlocks.MASSIVE_SKARN_ORE.get()
                }, new int[]{30, 25, 25, 20}),
                new Stratum(1.0, 0.25, new Block[]{
                    ModBlocks.GARNET_SKARN_BLOCK.get(), ModBlocks.EPIDOTE_SKARN_BLOCK.get(),
                    ModBlocks.PYROXENE_SKARN_BLOCK.get(), ModBlocks.MASSIVE_SKARN_ORE.get(),
                    ModGeoBlocks.getBlock(RockClass.MARBLE)
                }, new int[]{30, 25, 20, 15, 10})
            }, OreDeposits::isSkarnHost);
            // 石英脉金：热液脉本来就会切穿任何围岩，这里保留默认谓词（全部地质岩石）
            case QUARTZ_VEIN_GOLD -> carveLayered(chunk, deposit, new Stratum[]{
                new Stratum(0.45, 0.75, new Block[]{
                    ModBlocks.NATURAL_GOLD_BLOCK.get(), ModBlocks.NATURAL_SILVER_BLOCK.get(),
                    ModBlocks.QUARTZ_VEIN_BLOCK.get()
                }, new int[]{20, 10, 70}),
                new Stratum(1.0, 0.30, new Block[]{
                    ModBlocks.QUARTZ_VEIN_BLOCK.get(), ModBlocks.CHALCOPYRITE_ORE.get()
                }, new int[]{75, 25})
            });
            case BANDED_IRON -> carveBanded(chunk, deposit,
                ModBlocks.MAGNETITE_ORE.get(), ModGeoBlocks.getBlock(RockClass.CHERT));
            // 沉积铜：中心还原相辉铜矿/斑铜矿，边部氧化相孔雀石/蓝铜矿
            case SEDIMENTARY_COPPER -> carveLayered(chunk, deposit, new Stratum[]{
                new Stratum(0.45, 0.70, new Block[]{
                    ModBlocks.CHALCOCITE_ORE.get(), ModBlocks.BORNITE_ORE.get(),
                    ModBlocks.CHALCOPYRITE_ORE.get(), ModBlocks.QUARTZ_VEIN_BLOCK.get()
                }, new int[]{40, 25, 15, 20}),
                new Stratum(1.0, 0.35, new Block[]{
                    ModBlocks.MALACHITE_ORE.get(), ModBlocks.AZURITE_ORE.get(),
                    ModBlocks.CHALCOPYRITE_ORE.get(), ModBlocks.QUARTZ_VEIN_BLOCK.get()
                }, new int[]{35, 25, 20, 20})
            }, hostedBy(RockClass.SHALE, RockClass.MUDSTONE, RockClass.SILTSTONE,
                        RockClass.LIMESTONE, RockClass.DOLOMITE, RockClass.CHALK));
            case VMS_SULFIDE -> carveLayered(chunk, deposit, new Stratum[]{
                new Stratum(0.50, 0.70, new Block[]{
                    ModBlocks.CHALCOPYRITE_ORE.get(), ModBlocks.SPHALERITE_ORE.get(),
                    ModBlocks.GALENA_ORE.get(), ModBlocks.BORNITE_ORE.get(),
                    ModBlocks.QUARTZ_VEIN_BLOCK.get()
                }, new int[]{30, 25, 20, 15, 10}),
                new Stratum(1.0, 0.35, new Block[]{
                    ModBlocks.QUARTZ_VEIN_BLOCK.get(), ModBlocks.CHALCOPYRITE_ORE.get(),
                    ModBlocks.SPHALERITE_ORE.get(), ModBlocks.GALENA_ORE.get()
                }, new int[]{40, 20, 20, 20})
            }, hostedBy(RockClass.BASALT, RockClass.GABBRO, RockClass.ANDESITE));
            case SEDEX_PBZN -> carveLayered(chunk, deposit, new Stratum[]{
                new Stratum(0.55, 0.65, new Block[]{
                    ModBlocks.GALENA_ORE.get(), ModBlocks.SPHALERITE_ORE.get(),
                    ModBlocks.QUARTZ_VEIN_BLOCK.get()
                }, new int[]{35, 40, 25}),
                new Stratum(1.0, 0.30, new Block[]{
                    ModBlocks.QUARTZ_VEIN_BLOCK.get(), ModBlocks.GALENA_ORE.get(),
                    ModBlocks.SPHALERITE_ORE.get(), ModBlocks.CHALCOPYRITE_ORE.get()
                }, new int[]{50, 20, 20, 10})
            }, hostedBy(RockClass.LIMESTONE, RockClass.DOLOMITE, RockClass.SHALE, RockClass.MARBLE));
            case AGGREGATE -> carveSediment(chunk, deposit, new Stratum[]{
                new Stratum(0.60, 0.80, new Block[]{
                    Blocks.GRAVEL.defaultBlockState().getBlock(), Blocks.SAND, Blocks.CLAY
                }, new int[]{55, 35, 10}),
                new Stratum(1.0, 0.40, new Block[]{
                    Blocks.SAND, Blocks.GRAVEL.defaultBlockState().getBlock()
                }, new int[]{60, 40})
            });
            case COAL_SEAM -> carveLayered(chunk, deposit, new Stratum[]{
                new Stratum(0.55, 0.85, new Block[]{
                    ModBlocks.COAL_SEAM.get(), ModGeoBlocks.getBlock(RockClass.SHALE),
                    ModBlocks.OIL_SHALE_BLOCK.get()
                }, new int[]{70, 25, 5}),
                new Stratum(1.0, 0.35, new Block[]{
                    ModGeoBlocks.getBlock(RockClass.SHALE), ModBlocks.COAL_SEAM.get()
                }, new int[]{70, 30})
            }, hostedBy(RockClass.SHALE, RockClass.SANDSTONE, RockClass.SILTSTONE,
                        RockClass.MUDSTONE, RockClass.CLAYSTONE));
            case EVAPORITE -> carveLayered(chunk, deposit, new Stratum[]{
                new Stratum(0.55, 0.85, new Block[]{
                    ModBlocks.ROCK_SALT_BLOCK.get(), ModBlocks.GYPSUM_BLOCK.get(),
                    ModGeoBlocks.getBlock(RockClass.DOLOMITE)
                }, new int[]{45, 35, 20}),
                new Stratum(1.0, 0.35, new Block[]{
                    ModBlocks.GYPSUM_BLOCK.get(), ModGeoBlocks.getBlock(RockClass.DOLOMITE),
                    ModGeoBlocks.getBlock(RockClass.SHALE)
                }, new int[]{35, 40, 25})
            }, hostedBy(RockClass.LIMESTONE, RockClass.DOLOMITE, RockClass.SHALE,
                        RockClass.MUDSTONE, RockClass.SILTSTONE, RockClass.MARBLE));
            case OIL_SHALE -> carveLayered(chunk, deposit, new Stratum[]{
                new Stratum(0.55, 0.80, new Block[]{
                    ModBlocks.OIL_SHALE_BLOCK.get(), ModGeoBlocks.getBlock(RockClass.SHALE),
                    ModBlocks.COAL_SEAM.get()
                }, new int[]{65, 30, 5}),
                new Stratum(1.0, 0.30, new Block[]{
                    ModGeoBlocks.getBlock(RockClass.SHALE), ModBlocks.OIL_SHALE_BLOCK.get()
                }, new int[]{60, 40})
            }, hostedBy(RockClass.SHALE, RockClass.MUDSTONE, RockClass.SILTSTONE, RockClass.LIMESTONE));
            case PLACER -> carveSediment(chunk, deposit, new Stratum[]{
                new Stratum(0.50, 0.60, new Block[]{
                    ModBlocks.CASSITERITE_PLACER_BLOCK.get(), ModBlocks.NATURAL_GOLD_BLOCK.get(),
                    ModBlocks.MAGNETITE_ORE.get()
                }, new int[]{70, 10, 20}),
                new Stratum(1.0, 0.30, new Block[]{
                    ModBlocks.CASSITERITE_PLACER_BLOCK.get(), ModBlocks.MAGNETITE_ORE.get(),
                    ModBlocks.QUARTZ_VEIN_BLOCK.get()
                }, new int[]{40, 30, 30})
            });
        }
    }

    /** 人类可读的选区描述（调试命令用） */
    public static String describe(ChunkAccess chunk, long worldSeed) {
        Deposit deposit = select(chunk, worldSeed);
        if (deposit == null) return "none";
        return deposit.type().name()
            + " @ (" + deposit.x() + ", " + deposit.y() + ", " + deposit.z() + ")"
            + " r=" + deposit.rx() + "x" + deposit.ry() + "x" + deposit.rz();
    }

    // ------------------------------------------------------------------
    // 雕刻：椭球体分带
    // ------------------------------------------------------------------

    /** 一个品位带：maxDistSq 为椭球归一化距离平方上界，fill 为矿石填充率。 */
    private record Stratum(double maxDistSq, double fill, Block[] palette, int[] weights) {
        Stratum {
            if (palette.length != weights.length) throw new IllegalArgumentException("palette/weights mismatch");
        }
    }

    private static void carveLayered(ChunkAccess chunk, Deposit deposit, Stratum[] strata) {
        carveLayered(chunk, deposit, strata, state -> hosts().contains(state.getBlock()));
    }

    private static void carveLayered(ChunkAccess chunk, Deposit deposit, Stratum[] strata,
                                     Predicate<BlockState> host) {
        int[] totals = new int[strata.length];
        for (int i = 0; i < strata.length; i++) {
            int t = 0;
            for (int w : strata[i].weights()) t += w;
            totals[i] = t;
        }

        int cx = deposit.x(), cy = deposit.y(), cz = deposit.z();
        int rx = deposit.rx(), ry = deposit.ry(), rz = deposit.rz();
        long seed = deposit.seed();

        int minY = Math.max(chunk.getMinBuildHeight() + 1, cy - ry);
        int maxY = Math.min(cy + ry, chunk.getMaxBuildHeight() - 1);

        for (int y = minY; y <= maxY; y++) {
            // section 每层只取一次：内层是逐体素循环，这层查找省下来是实打实的
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
            if (section == null) continue;
            int ly = y & 15;
            float dy = (y - cy) / (float)ry;
            for (int x = Math.max(chunk.getPos().getMinBlockX(), cx - rx);
                 x <= Math.min(chunk.getPos().getMaxBlockX(), cx + rx); x++) {
                int lx = x & 15;
                float dx = (x - cx) / (float)rx;
                for (int z = Math.max(chunk.getPos().getMinBlockZ(), cz - rz);
                     z <= Math.min(chunk.getPos().getMaxBlockZ(), cz + rz); z++) {
                    float dz = (z - cz) / (float)rz;
                    double d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 > 1.0) continue;

                    Stratum stratum = null;
                    for (Stratum s : strata) {
                        if (d2 <= s.maxDistSq()) {
                            stratum = s;
                            break;
                        }
                    }
                    if (stratum == null) stratum = strata[strata.length - 1];

                    if (rand01(seed, x, y, z) > stratum.fill()) continue;
                    if (!host.test(section.getStates().get(lx, ly, z & 15))) continue;

                    int total = totals[strata.length - 1];
                    int idx = 0;
                    for (int i = 0; i < strata.length; i++) {
                        if (strata[i] == stratum) { total = totals[i]; idx = i; break; }
                    }
                    int pick = rand(seed, x, y + 77 + idx * 13, z, total);
                    int acc = 0;
                    Block ore = stratum.palette()[stratum.palette().length - 1];
                    for (int i = 0; i < stratum.palette().length; i++) {
                        acc += stratum.weights()[i];
                        if (pick < acc) {
                            ore = stratum.palette()[i];
                            break;
                        }
                    }
                    setBlockIn(section, lx, ly, z & 15, ore.defaultBlockState());
                }
            }
        }
    }

    private static void carveBanded(ChunkAccess chunk, Deposit deposit, Block band, Block gangue) {
        int cx = deposit.x(), cy = deposit.y(), cz = deposit.z();
        int rx = deposit.rx(), ry = deposit.ry(), rz = deposit.rz();
        long seed = deposit.seed();

        int minY = Math.max(chunk.getMinBuildHeight() + 1, cy - ry);
        int maxY = Math.min(cy + ry, chunk.getMaxBuildHeight() - 1);

        for (int y = minY; y <= maxY; y++) {
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
            if (section == null) continue;
            int ly = y & 15;
            float dy = (y - cy) / (float)ry;
            for (int x = Math.max(chunk.getPos().getMinBlockX(), cx - rx);
                 x <= Math.min(chunk.getPos().getMaxBlockX(), cx + rx); x++) {
                int lx = x & 15;
                float dx = (x - cx) / (float)rx;
                for (int z = Math.max(chunk.getPos().getMinBlockZ(), cz - rz);
                     z <= Math.min(chunk.getPos().getMaxBlockZ(), cz + rz); z++) {
                    float dz = (z - cz) / (float)rz;
                    if (dx * dx + dy * dy + dz * dz > 1f) continue;
                    if (rand01(seed + 31, x, y, z) > 0.85) continue;
                    if (!hosts().contains(section.getStates().get(lx, ly, z & 15).getBlock())) continue;

                    boolean ironBand = (((y - cy) & 3) < 2);
                    Block ore = ironBand ? band : gangue;
                    setBlockIn(section, lx, ly, z & 15, ore.defaultBlockState());
                }
            }
        }
    }

    /** 砂矿：按层分带，只替换河床/滨海砂砾层。 */
    private static void carveSediment(ChunkAccess chunk, Deposit deposit, Stratum[] strata) {
        carveLayered(chunk, deposit, strata, OreDeposits::isSediment);
    }

    // ------------------------------------------------------------------
    // 查询与工具
    // ------------------------------------------------------------------

    private static boolean insideBatholith(IntrusionProfile profile, int x, int z) {
        float dx = (x - profile.centerX) / profile.radiusX;
        float dz = (z - profile.centerZ) / profile.radiusZ;
        return dx * dx + dz * dz < 0.9f;
    }

    /** 岩基外缘（0.35–1.0 半径环带）：矽卡岩接触带位置 */
    private static boolean batholithRim(IntrusionProfile profile, int x, int z) {
        float dx = (x - profile.centerX) / profile.radiusX;
        float dz = (z - profile.centerZ) / profile.radiusZ;
        float d2 = dx * dx + dz * dz;
        return d2 > 0.35f && d2 < 1.0f;
    }

    private static boolean nearFault(int x, int z, long seed) {
        List<Fault> faults = FaultGrid.getFaultsAt(x, z, seed);
        for (Fault fault : faults) {
            float cos = (float)Math.cos(fault.strike());
            float sin = (float)Math.sin(fault.strike());
            float distance = Math.abs(-(x - fault.centerX()) * sin + (z - fault.centerZ()) * cos);
            if (distance < fault.zoneWidth() / 2f + 10f) {
                return true;
            }
        }
        return false;
    }

    /**
     * 在列中找第一个赋矿层位，返回落在该层内部的深度（相对地表）。
     *
     * <p>以前各矿种写死深度窗口（煤 20–119、油页岩 60–179…），窗口是按旧的
     * "几百格厚"地层柱标定的；层厚重标定后窗口大半落到不含矿的层里，煤、蒸发岩、
     * 油页岩、SEDEX、沉积铜在好几个构造域直接变成 0%。改成"找赋矿层、在层内取深度"，
     * 矿就永远落在它该在的岩性里，与厚度常数解耦。
     *
     * <p>判定用 {@link CachedColumn#unitRock}（含次岩性），而不是 {@code unit.primaryRock()}：
     * 真正写进世界的是 unitRock，用 primaryRock 会出现"判定是页岩、实际是砂岩"的错位。
     *
     * @return 深度（&gt;= minDepth）；找不到返回 -1
     */
    private static int depthInHost(CachedColumn cached, Predicate<RockClass> host,
                                   int minDepth, int maxDepth, long seed, int x, int z, int salt) {
        int top = 0;
        for (int i = 0; i < cached.unitDepthLimit.length; i++) {
            int bottom = cached.unitDepthLimit[i];
            if (bottom > top && top < maxDepth) {
                RockClass rock = i < cached.unitRock.length ? cached.unitRock[i] : null;
                if (rock != null && host.test(rock)) {
                    int lo = Math.max(top, minDepth);
                    int hi = Math.min(bottom - 1, maxDepth);
                    if (hi >= lo) {
                        return lo + rand(seed, x, salt, z, hi - lo + 1);
                    }
                }
            }
            top = bottom;
        }
        return -1;
    }

    private static int clampY(int y, int minY, int maxY) {
        return Math.max(minY, Math.min(maxY, y));
    }

    private static boolean isBasementHost(RockClass rock) {
        return switch (rock) {
            case GNEISS, GRANITE, GRANODIORITE, QUARTZITE, CHERT, MARBLE, AMPHIBOLITE, SCHIST, GRANULITE -> true;
            default -> false;
        };
    }

    private static boolean isCoalHost(RockClass rock) {
        return switch (rock) {
            case SHALE, MUDSTONE, SILTSTONE, SANDSTONE, CLAYSTONE -> true;
            default -> false;
        };
    }

    private static boolean isReducedHost(RockClass rock) {
        return switch (rock) {
            case SHALE, MUDSTONE, SILTSTONE, LIMESTONE, DOLOMITE, CHALK -> true;
            default -> false;
        };
    }

    private static boolean isCarbonateHost(RockClass rock) {
        return switch (rock) {
            case LIMESTONE, DOLOMITE, MARBLE, CHALK -> true;
            default -> false;
        };
    }

    /** 蒸发岩的赋矿围岩：局限盆地里的碳酸盐岩与细粒碎屑岩（含粉砂岩）。 */
    private static boolean isEvaporiteHost(RockClass rock) {
        return switch (rock) {
            case LIMESTONE, DOLOMITE, MARBLE, CHALK, SHALE, MUDSTONE, SILTSTONE, CLAYSTONE -> true;
            default -> false;
        };
    }

    private static boolean isIntrusiveHost(BlockState state) {
        return state.is(Blocks.GRANITE) || state.is(Blocks.DIORITE) || state.is(Blocks.ANDESITE)
            || state.is(ModGeoBlocks.getBlock(RockClass.GRANITE))
            || state.is(ModGeoBlocks.getBlock(RockClass.GRANODIORITE))
            || state.is(ModGeoBlocks.getBlock(RockClass.GABBRO));
    }

    /** 矽卡岩矿体只交代碳酸盐岩与中酸性侵入体接触带。 */
    private static boolean isSkarnHost(BlockState state) {
        return isCarbonateHost(state) || isIntrusiveHost(state);
    }

    private static boolean isCarbonateHost(BlockState state) {
        return state.is(ModGeoBlocks.getBlock(RockClass.LIMESTONE))
            || state.is(ModGeoBlocks.getBlock(RockClass.DOLOMITE))
            || state.is(ModGeoBlocks.getBlock(RockClass.MARBLE))
            || state.is(ModGeoBlocks.getBlock(RockClass.CHALK));
    }

    /**
     * 只允许替换指定岩性的围岩谓词。
     *
     * <p>雕刻时的默认谓词是 {@link #hosts()}（所有地质岩石），于是煤层可以长在花岗岩里、
     * 蒸发岩可以长在玄武岩里 —— 判定端（isCoalHost 等）和写入端脱节。
     * 沉积类矿床一律用这个明确围岩。
     */
    private static Predicate<BlockState> hostedBy(RockClass... allowed) {
        Block[] blocks = new Block[allowed.length];
        for (int i = 0; i < allowed.length; i++) {
            blocks[i] = ModGeoBlocks.getBlock(allowed[i]);
        }
        return state -> {
            for (Block block : blocks) {
                if (state.is(block)) return true;
            }
            return false;
        };
    }

    private static BlockState blockAt(ChunkAccess chunk, int x, int y, int z) {
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        if (section == null) return Blocks.AIR.defaultBlockState();
        return section.getStates().get(x & 15, y & 15, z & 15);
    }

    private static boolean isSediment(BlockState state) {
        return state.is(Blocks.SAND)
            || state.is(Blocks.RED_SAND)
            || state.is(Blocks.GRAVEL)
            || state.is(Blocks.CLAY);
    }

    /** 直接写已取到的 section（内层循环用，省掉逐体素的 section 查找）。 */
    private static void setBlockIn(LevelChunkSection section, int lx, int ly, int lz, BlockState state) {
        section.getStates().set(lx, ly, lz, state);
    }

    /** 0..1 确定性随机（左闭右开，绝不返回 1.0，避免 rand() 越界） */
    private static double rand01(long seed, int x, int y, int z) {
        long h = GeoNoise.seedHashLong(x, z, seed + y * 0x9E3779B97F4A7C15L);
        return (h >>> 11 & 0x1FFFFF) / (double)0x200000;
    }

    /** 0..max-1 确定性整数 */
    private static int rand(long seed, int x, int y, int z, int max) {
        return (int)(rand01(seed, x, y, z) * max);
    }

    private static double unit(long v) {
        return (v & 0x3FF) / 1023.0;
    }
}
