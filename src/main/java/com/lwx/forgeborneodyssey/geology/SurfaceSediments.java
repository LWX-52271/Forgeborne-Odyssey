package com.lwx.forgeborneodyssey.geology;

import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashSet;
import java.util.Set;

/**
 * Phase 6：地表沉积与现代地质作用。
 * <p>
 * 在风化剖面（Phase 5）与地层就位之后，按现代气候/水文条件在近地表叠加第四纪沉积物：
 * <ul>
 *   <li><b>风成黄土</b>（干旱与半干旱的草原边缘）：成片的粉砂覆盖，厚 2–4 格，能立成崖；</li>
 *   <li><b>风成沉积</b>（干旱区）：片状沙丘/沙席覆盖，下部为风成砂岩；</li>
 *   <li><b>钙结层</b>（干旱平坦区）：沙层之下的方解石胶结层；</li>
 *   <li><b>河流冲积</b>（河漫滩/河床）：河道砂砾石、河漫滩粉砂/黏土，按离河道距离分选；</li>
 *   <li><b>海滩/滨岸</b>：分选良好的石英砂。</li>
 * </ul>
 * 只替换自然地表方块（草/土/沙/砾/黏土/风化壳/原版岩石），不会改写玩家建筑。
 */
public final class SurfaceSediments {

    /** 海平面（1.20.1 主世界为 63）。 */
    private static final int SEA_LEVEL = 63;

    private SurfaceSediments() {
    }

    /**
     * 对单列应用地表沉积。
     *
     * @param baseY 沉积基底高度：陆上为 WORLD_SURFACE，水下为 OCEAN_FLOOR
     */
    public static void apply(ChunkAccess chunk, int dx, int dz, int surfaceY, int oceanFloorY, int slope,
                             boolean underwater, boolean coastal, Holder<Biome> biome,
                             Biome.ClimateSettings climate, long worldSeed) {
        int x = chunk.getPos().getMinBlockX() + dx;
        int z = chunk.getPos().getMinBlockZ() + dz;
        int baseY = underwater ? oceanFloorY : surfaceY;

        // 深海与高空不铺第四纪沉积
        if (baseY < SEA_LEVEL - 10 || baseY >= 200) return;

        boolean river = biome.is(BiomeTags.IS_RIVER);
        boolean beach = biome.is(BiomeTags.IS_BEACH);
        if (underwater && !(river || beach || coastal)) return;

        boolean badlands = biome.is(BiomeTags.IS_BADLANDS);
        WeatheringProfile.Climate c = WeatheringProfile.climate(climate.temperature(), climate.downfall());

        double patch = unit(GeoNoise.seedHashLong(x >> 2, z >> 2, worldSeed + 0x5B03L));

        if (underwater && (river || beach || coastal)) {
            // A：贴着海的浅水海底也铺分选砂，衔接岸上沙滩；真正的深海仍然提前返回。
            applyWaterlaid(chunk, dx, dz, baseY, x, z, slope, river, beach || coastal, patch, worldSeed);
            return;
        }

        // P1：陆上河岸——把冲积从水下拓宽到岸上（边滩/河漫滩）。只按本列高度判断，
        // 不跨区块读"离河道多远"，避免生成结果随区块加载顺序变化。
        if (river) {
            applyRiverbank(chunk, dx, dz, baseY, x, z, slope, worldSeed);
            return;
        }

        // A：滨海窄沙滩——原版只在 IS_BEACH 生态域铺沙，其余海岸草地会一路长到水线，
        // 看起来像把海堤切掉了一半。这里按"贴海 + 海平面以上 0–3 格"补一条窄沙带。
        if (coastal) {
            applyBeach(chunk, dx, dz, baseY, x, z, slope, patch, worldSeed);
            return;
        }

        // 风成黄土：粉砂从沙漠边缘被风搬到草原上堆下来，成片、比沙席厚。
        // 铺上了就不再铺风成沙——黄土是粉砂，跟沙席是两回事，不能叠成夹心。
        if (applyLoess(chunk, dx, dz, baseY, x, z, slope, climate, worldSeed)) return;

        if (c == WeatheringProfile.Climate.ARID) {
            applyAeolian(chunk, dx, dz, baseY, x, z, slope, badlands, patch, worldSeed);
        }
    }

    /**
     * 风积黄土。
     *
     * <p>现实里黄土是冰期干冷风把粉砂从沙漠边缘吹到草原带堆积而成，所以出现条件不是"最干"，
     * 而是<b>干旱区的下风侧与半干旱草原</b>——太湿的地方被雨水冲走、植被拦住，太干的地方只剩沙。
     * 成片分布（低频噪声），比风成沙席厚（风积层是几十米堆出来的），坡度大处不积。
     * <p>
     * 铺在风化剖面之上而不是替掉它：黄土下面压着原来的土壤层，正是野外地层里看到的
     * “黄土-古土壤”交替序列，挖开能看出一层黄一层暗。
     *
     * @return 是否铺了黄土（铺了就不再铺沙）
     */
    private static boolean applyLoess(ChunkAccess chunk, int dx, int dz, int baseY, int x, int z, int slope,
                                      Biome.ClimateSettings climate, long worldSeed) {
        if (slope > 1) return false;              // 陡坡站不住，风积物被冲走
        if (baseY <= SEA_LEVEL + 1) return false; // 水线附近留给沙滩

        WeatheringProfile.Climate c = WeatheringProfile.climate(climate.temperature(), climate.downfall());
        boolean arid = c == WeatheringProfile.Climate.ARID;
        // 半干旱草原是黄土的主场：干冷风把粉砂从沙漠边缘吹出来，落在草上、被草拦住。
        // 阈值放到降水 < 0.45，原版平原（0.4）、风袭丘陵（0.3）、稀树草原边缘都算得进来。
        boolean semiaridGrass = climate.downfall() < 0.45f && climate.temperature() >= 0.25f
                && (c == WeatheringProfile.Climate.TEMPERATE || c == WeatheringProfile.Climate.ARID);
        if (!arid && !semiaridGrass) return false;

        double patch = unit(GeoNoise.seedHashLong(x >> 3, z >> 3, worldSeed + 0x5B07L));
        // 沙漠/稀树草原正身：只留零星斑块，免得把沙海糊成土海；草原带上成片出现。
        double threshold = arid ? 0.85 : 0.58;
        if (patch < threshold) return false;

        double edge = unit(GeoNoise.seedHashLong(x, z, worldSeed + 0x5B08L));
        int thickness = 2 + (int) (edge * 3);     // 2–4 格
        placeLoess(chunk, dx, dz, baseY, thickness);
        return true;
    }

    /** 铺黄土；不套成岩（黄土深埋也是黄土，不会变成砂岩）。 */
    private static void placeLoess(ChunkAccess chunk, int dx, int dz, int baseY, int thickness) {
        BlockState loess = com.lwx.forgeborneodyssey.core.registration.ModBlocks.LOESS.get().defaultBlockState();
        int minY = chunk.getMinBuildHeight();
        for (int i = 0; i < thickness; i++) {
            int y = baseY - 1 - i;
            if (y <= minY || y >= chunk.getMaxBuildHeight()) return;
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
            if (section == null) return;
            BlockState existing = section.getStates().get(dx, y & 15, dz);
            if (!isSedimentHost(existing)) return; // 遇到人工/异质方块即停止，避免破坏建筑
            section.getStates().set(dx, y & 15, dz, loess);
        }
    }

    /** 河床/海滩：按距河心分选（砾石→砂→黏土）。 */
    private static void applyWaterlaid(ChunkAccess chunk, int dx, int dz, int baseY, int x, int z, int slope,
                                       boolean river, boolean beach, double patch, long worldSeed) {
        if (patch < 0.25) return; // 滩/河床并非处处有沉积

        double r = unit(GeoNoise.seedHashLong(x, z, worldSeed + 0x5B01L));
        BlockState sed;
        int thickness;
        if (beach) {
            sed = Blocks.SAND.defaultBlockState();
            thickness = 2 + (int) (patch * 2);
        } else if (r < 0.40) {
            sed = Blocks.GRAVEL.defaultBlockState();      // 河道滞留砾石
            thickness = 1 + (slope > 1 ? 1 : 0);
        } else if (r < 0.70) {
            sed = Blocks.SAND.defaultBlockState();       // 河道砂坝
            thickness = 1 + (int) (patch * 2);
        } else if (r < 0.88) {
            sed = Blocks.CLAY.defaultBlockState();       // 河漫滩黏土
            thickness = 1;
        } else {
            return;                                       // 基岩河床露头
        }
        place(chunk, dx, dz, baseY, thickness, sed);
    }

    /**
     * P1：陆上河岸冲积。
     *
     * <p>按高出海平面的高度分带：0–1 格为砾石/砂质边滩（洪水期过水），2–3 格为砂质天然堤，
     * 4–7 格为粉砂/黏土质河漫滩；更高的河谷只在陡岸脚下零星留砂砾坝，避免把整条山谷刷成沙色。
     */
    private static void applyRiverbank(ChunkAccess chunk, int dx, int dz, int baseY, int x, int z,
                                       int slope, long worldSeed) {
        if (slope > 2) return; // 陡岸不铺（会把崖面刷成沙）
        int above = baseY - SEA_LEVEL;
        if (above < 0 || above > 20) return;

        double p = unit(GeoNoise.seedHashLong(x >> 1, z >> 1, worldSeed + 0x5B05L));
        if (p < 0.20) return; // 河岸也并非处处有沉积

        BlockState sed;
        int thickness;
        if (above <= 1) {
            sed = p < 0.5 ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
            thickness = 1 + (p > 0.70 ? 1 : 0);
        } else if (above <= 3) {
            sed = Blocks.SAND.defaultBlockState();
            thickness = 1 + (p > 0.60 ? 1 : 0);
        } else if (above <= 7) {
            sed = p < 0.55 ? Blocks.CLAY.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            thickness = 1;
        } else {
            if (p < 0.75) return; // 山地河谷：只在局部留砂砾坝
            sed = p < 0.88 ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
            thickness = 1;
        }
        place(chunk, dx, dz, baseY, thickness, sed);
    }

    /**
     * A：滨海窄沙滩。
     *
     * <p>只作用于海平面以上 0–3 格、坡度 ≤ 2 的贴海陆列；陡岸（>2）不铺沙，
     * 保留礁岩/砾石岸原样。宽度由噪声打断，避免整条海岸线变成一条等高沙带。
     */
    private static void applyBeach(ChunkAccess chunk, int dx, int dz, int baseY, int x, int z,
                                   int slope, double patch, long worldSeed) {
        if (baseY > SEA_LEVEL + 3 || slope > 2) return;

        double p = unit(GeoNoise.seedHashLong(x, z, worldSeed + 0x5B06L));
        if (p < 0.35) return; // 沙滩并非处处连续：礁石岬角处断开

        BlockState sed;
        int thickness;
        if (baseY <= SEA_LEVEL + 1) {
            sed = p < 0.70 ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
            thickness = 2 + (int) (patch * 2);
        } else {
            sed = p < 0.55 ? Blocks.SAND.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            thickness = 1 + (int) patch;
        }
        place(chunk, dx, dz, baseY, thickness, sed);
    }

    /** 干旱区风成沙席 + 钙结层。 */
    private static void applyAeolian(ChunkAccess chunk, int dx, int dz, int baseY, int x, int z, int slope,
                                     boolean badlands, double patch, long worldSeed) {
        if (slope > 1) return; // 陡坡不积沙

        // 平坦低地容易形成钙结层（钙质胶结的硬壳）
        if (slope == 0) {
            double cal = unit(GeoNoise.seedHashLong(x + 11, z - 5, worldSeed + 0x5B04L));
            if (cal > 0.86) {
                place(chunk, dx, dz, baseY - 1, 1, Blocks.CALCITE.defaultBlockState());
            }
        }

        if (patch < 0.30) return; // 片状沙丘/沙席

        BlockState sand = badlands ? Blocks.RED_SAND.defaultBlockState() : Blocks.SAND.defaultBlockState();
        int thickness = 1 + (int) (patch * 2);
        place(chunk, dx, dz, baseY, thickness, sand);

        // 沙层之下为风成砂岩（风成砂胶结成岩）
        if (patch > 0.55) {
            place(chunk, dx, dz, baseY - thickness, 1, Blocks.SANDSTONE.defaultBlockState());
        }
    }

    /** 从 baseY 向下用沉积物替换自然方块。 */
    private static void place(ChunkAccess chunk, int dx, int dz, int baseY, int thickness, BlockState sed) {
        int minY = chunk.getMinBuildHeight();
        for (int i = 0; i < thickness; i++) {
            int y = baseY - 1 - i;
            if (y <= minY || y >= chunk.getMaxBuildHeight()) return;
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
            if (section == null) return;
            BlockState existing = section.getStates().get(dx, y & 15, dz);
            if (!isSedimentHost(existing)) return; // 遇到人工/异质方块即停止，避免破坏建筑
            // Phase 6-5 成岩：浅埋保持松散沉积物，深埋固结成砂岩/砾岩/页岩
            int depth = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, dx, dz) - y;
            BlockState diagenetic = DiageneticState.consolidate(sed, dx + chunk.getPos().getMinBlockX(), y,
                dz + chunk.getPos().getMinBlockZ(), depth, 0.0);
            section.getStates().set(dx, y & 15, dz, diagenetic);
        }
    }

    /** 允许被沉积物覆盖的自然地表方块。 */
    private static boolean isSedimentHost(BlockState state) {
        if (state.isAir()) return false;
        if (state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SAND)
                || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.CALCITE)) {
            return true;
        }
        if (state.is(BlockTags.BASE_STONE_OVERWORLD)) return true;
        if (state.getBlock() instanceof com.lwx.forgeborneodyssey.blocks.geology.GeoRockBlock) return true;
        if (state.is(com.lwx.forgeborneodyssey.core.registration.ModBlocks.REGOLITH.get())
                || state.is(com.lwx.forgeborneodyssey.core.registration.ModBlocks.SHATTERED_BEDROCK.get())
                || state.is(com.lwx.forgeborneodyssey.core.registration.ModBlocks.LOESS.get())) {
            return true;
        }
        // 8 种土壤方块（*_soil / *_grass_soil）
        return isSoilBlock(state);
    }

    /** 8 种土壤方块（*_soil / *_grass_soil）缓存：避免逐方块做注册表查询。 */
    private static Set<Block> soilBlocks;

    private static Set<Block> soils() {
        Set<Block> set = soilBlocks;
        if (set == null) {
            set = new HashSet<>();
            for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
                String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
                if (path.startsWith("mollisol") || path.startsWith("alfisol") || path.startsWith("spodosol")
                        || path.startsWith("oxisol") || path.startsWith("vertisol") || path.startsWith("histosol")
                        || path.startsWith("entisol") || path.startsWith("gelisol")) {
                    set.add(block);
                }
            }
            soilBlocks = set;
        }
        return set;
    }

    private static boolean isSoilBlock(BlockState state) {
        return soils().contains(state.getBlock());
    }

    private static double unit(long hash) {
        return ((hash >>> 11) & 0x1FFFFFL) / (double) 0x1FFFFFL;
    }
}
