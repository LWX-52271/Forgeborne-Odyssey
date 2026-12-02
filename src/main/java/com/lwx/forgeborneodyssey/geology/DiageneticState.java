package com.lwx.forgeborneodyssey.geology;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Phase 6-5：沉积物的成岩作用。
 *
 * <p>把"松散的第四纪沉积物"和"已经固结成岩的沉积岩"分开：
 * <ul>
 *   <li>{@link Grain}：按搬运距离/水动力划分的粒度相。河道里是砾石、近岸是砂、远岸是粉砂与黏土；</li>
 *   <li>{@link #compaction(int, Grain)}：压实率 = 埋深 × 泥质含量，深埋的细粒沉积物压实率最高；</li>
 *   <li>{@link #consolidate}：按"压实率 + 胶结物"给出成岩后的方块：
 *       砂 → 砂岩（胶结差时仍是砂），砾 → 砾岩（差时仍是砾石），黏土 → 页岩/泥岩。</li>
 * </ul>
 *
 * <p>成岩不改变岩性大类，只决定"这一层是松的还是硬的"，所以它排在
 * {@link SurfaceSediments} 之后、{@link OreDeposits} 之前生效；
 * 因为它只做"松散沉积物 → 沉积岩"的替换，对已经成岩的地层是恒等变换。
 */
public final class DiageneticState {

    private DiageneticState() {}

    /** 粒度相：由水动力与搬运距离决定。 */
    public enum Grain {
        GRAVEL(1.0),
        SAND(0.45),
        SILT(0.2),
        CLAY(0.1);

        private final double compactionFactor;

        Grain(double compactionFactor) {
            this.compactionFactor = compactionFactor;
        }

        public double compactionFactor() {
            return compactionFactor;
        }
    }

    /**
     * 粒度相分类：粗碎屑 → 砾；砂质 → 砂；泥/黏土 → 细粒。
     */
    public static Grain grainOf(BlockState state) {
        if (state.is(Blocks.GRAVEL)) return Grain.GRAVEL;
        if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) return Grain.SAND;
        if (state.is(Blocks.CLAY)) return Grain.CLAY;
        if (state.is(Blocks.MUD) || state.is(Blocks.SOUL_SAND) || state.is(Blocks.SOUL_SOIL)) return Grain.SILT;
        return Grain.SAND;
    }

    /** 生物群系是否属于"水动力强"的河道/滨岸环境（用于粗碎屑与骨料判定）。 */
    public static boolean isHighEnergy(Level level, net.minecraft.core.BlockPos pos) {
        var biome = level.getBiome(pos);
        return biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH);
    }

    /**
     * 压实率：0（未压实）~1（完全压实）。
     *
     * <p>公式：{@code clamp01((depth - 4) / 70) * grain.compactionFactor() * 1.15}，
     * 即埋深每增加约 70 格增加一份压实，细粒沉积物比砾石更容易压实。
     */
    public static double compaction(ChunkAccess chunk, int x, int y, int z) {
        int surfaceY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x & 15, z & 15);
        BlockState state = stateAt(chunk, x, y, z);
        return state == null ? 0.0 : compaction(surfaceY - y, grainOf(state));
    }

    public static double compaction(int depth, Grain grain) {
        return clamp01(clamp01((depth - 4) / 70.0) * grain.compactionFactor() * 1.15);
    }

    /**
     * 成岩：把松散沉积物替换为对应的沉积岩。
     *
     * @param state      原始方块
     * @param x,y,z      用于哈希的坐标（胶结不均一）
     * @param depth      埋深（格）
     * @param cementBias 额外胶结偏向（例如钙结层、蒸发岩附近 +0.15）
     * @return 成岩后的方块；若不是松散沉积物或压实不足则原样返回
     */
    public static BlockState consolidate(BlockState state, int x, int y, int z, int depth, double cementBias) {
        Grain grain = grainOf(state);
        // 胶结不均一：同一层里既有胶结也有未胶结的部分
        double jitter = (unit(GeoNoise.seedHashLong(x, z, y * 31L + 0x6C17L)) - 0.5) * 0.25;
        double compaction = compaction(depth, grain) + cementBias + jitter;
        if (compaction < 0.35) {
            return state;
        }
        boolean wellCemented = compaction >= 0.6;

        if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) {
            return wellCemented ? rock(RockClass.SANDSTONE) : state;
        }
        if (state.is(Blocks.GRAVEL)) {
            return wellCemented ? rock(RockClass.CONGLOMERATE) : state;
        }
        if (state.is(Blocks.CLAY) || state.is(Blocks.MUD)) {
            // 黏土：浅埋 → 泥岩；深埋 → 页岩
            return compaction >= 0.5 ? rock(RockClass.SHALE) : rock(RockClass.MUDSTONE);
        }
        return state;
    }

    /**
     * 反向成岩（去固结）：浅埋的沉积岩还没压实到固结程度，按压实率概率退回松散沉积物。
     * 与 {@link #consolidate} 配对，让"地表附近松、深部硬"连续过渡。
     */
    public static BlockState soften(BlockState rock, int x, int y, int z, int depth) {
        if (depth > 40) return rock;
        double compaction;
        BlockState loose;
        if (rock.is(ModGeoBlocks.getBlock(RockClass.SANDSTONE))) {
            compaction = compaction(depth, Grain.SAND);
            loose = Blocks.SAND.defaultBlockState();
        } else if (rock.is(ModGeoBlocks.getBlock(RockClass.CONGLOMERATE))) {
            compaction = compaction(depth, Grain.GRAVEL);
            loose = Blocks.GRAVEL.defaultBlockState();
        } else if (rock.is(ModGeoBlocks.getBlock(RockClass.SHALE))) {
            compaction = compaction(depth, Grain.CLAY);
            loose = Blocks.CLAY.defaultBlockState();
        } else if (rock.is(ModGeoBlocks.getBlock(RockClass.MUDSTONE))) {
            compaction = compaction(depth, Grain.SILT);
            loose = Blocks.MUD.defaultBlockState();
        } else {
            return rock;
        }
        double probability = (1.0 - compaction / 0.35) * 0.75;
        double roll = unit(GeoNoise.seedHashLong(x, z, y * 17L + 0x5D31L));
        return roll < probability ? loose : rock;
    }

    /** 骨料/建筑用砂砾：河道与滨海砂砾层中的近地表矿集。 */
    public static boolean isAggregateHost(BlockState state) {
        return state.is(Blocks.GRAVEL) || state.is(Blocks.SAND)
            || state.is(Blocks.RED_SAND) || state.is(ModGeoBlocks.getBlock(RockClass.CONGLOMERATE));
    }

    private static BlockState stateAt(ChunkAccess chunk, int x, int y, int z) {
        var section = chunk.getSection(chunk.getSectionIndex(y));
        if (section == null) return null;
        return section.getStates().get(x & 15, y & 15, z & 15);
    }

    private static BlockState rock(RockClass rock) {
        return ModGeoBlocks.getBlock(rock).defaultBlockState();
    }

    private static double clamp01(double value) {
        return value < 0 ? 0 : Math.min(value, 1);
    }

    private static double unit(long hash) {
        return ((hash >>> 11) & 0x1FFFFFL) / (double) 0x1FFFFFL;
    }
}
