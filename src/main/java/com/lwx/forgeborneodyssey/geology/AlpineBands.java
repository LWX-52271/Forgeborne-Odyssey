package com.lwx.forgeborneodyssey.geology;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.biome.Biome;

/**
 * 高山分带：把抬升后的高山顶从"一片草"改成雪线 + 碎石坡。
 *
 * <p>1 格 = 1 米，所以分带直接按海拔给：
 * <ul>
 *   <li>雪线以上（约 400 米，随低频噪声上下浮动 ±6 格）：表层换成雪块；</li>
 *   <li>240 米到雪线：草逐步让位给砾石/粗土/裸岩，越高越荒；</li>
 *   <li>240 以下的丘陵不动——真正的草甸本来就该长草。</li>
 * </ul>
 *
 * <p>只在气候够冷的生物群系给雪，避免把抬高的沙漠/恶地顶成雪山。
 * 只替换表层一格，不动高度，因此不需要重算高度图。
 */
public final class AlpineBands {

    /** 雪线基准高度（米）。中山峰群 550-650，雪线取 500：峰顶全雪、高原面（480）不积雪。 */
    public static final int SNOW_LINE = 500;
    /** 裸岩线（米）：以上草开始让位给砾石/裸岩；低山（340）刚进入裸岩带。 */
    public static final int BARE_LINE = 300;

    private static final long SALT = 0x5EED0FA19BC0DEL;

    private AlpineBands() {
    }

    public static void apply(ChunkAccess chunk, int[] surfaceYs, float[] steepness,
                             boolean[] underwaters, boolean[] skip, int[] capYs,
                             Biome.ClimateSettings[] climates, long worldSeed) {
        int chunkStartX = chunk.getPos().getMinBlockX();
        int chunkStartZ = chunk.getPos().getMinBlockZ();

        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int idx = dx * 16 + dz;
                if (skip[idx] || underwaters[idx] || capYs[idx] > 0) continue;
                int h = surfaceYs[idx];
                if (h < BARE_LINE) continue;

                int wx = chunkStartX + dx;
                int wz = chunkStartZ + dz;
                int topY = h - 1;
                if (topY < chunk.getMinBuildHeight() || topY >= chunk.getMaxBuildHeight()) continue;

                // 雪线本身跟着 14 格尺度的平滑噪声上下浮动 ±14 格，再叠 35 格过渡带；
                // 否则雪线就是一条干净的等高线，山坡上会突然“一半白一半褐”。
                float bandNoise = valueNoise(wx, wz, 14, 0x33L) * 14.0f;
                float snowLine = SNOW_LINE + bandNoise + (hash01(wx, wz, 0x11L) - 0.5f) * 3.0f;
                boolean cold = climates[idx] != null && climates[idx].temperature() < 0.6f;
                int patchTop = Math.round(snowLine) - 35;

                if (cold && h >= patchTop) {
                    BlockState existing = get(chunk, dx, topY, dz);
                    if (!isHost(existing)) continue;
                    float ramp = Math.min(1.0f, (h - patchTop) / 35.0f);
                    // 陡壁挂不住雪：露成裸岩，雪线边界就变成锯齿而不是一条等高线。
                    if (steepness[idx] >= 5.0f) {
                        if (!existing.is(Blocks.SNOW_BLOCK)) {
                            set(chunk, dx, topY, dz, hash01(wx, wz, 0x55L) < 0.35f
                                    ? Blocks.GRAVEL.defaultBlockState() : Blocks.STONE.defaultBlockState());
                        }
                        continue;
                    }
                    // 斑块：6 格尺度噪声决定“这片坡容易积雪还是容易化”，逐格哈希决定斑块边界。
                    float patch = 0.5f + 0.5f * valueNoise(wx, wz, 6, 0x66L);
                    float p = ramp * (0.30f + 0.70f * patch);
                    if (hash01(wx, wz, 0x22L) < p) {
                        if (!existing.is(Blocks.SNOW_BLOCK)) {
                            set(chunk, dx, topY, dz, Blocks.SNOW_BLOCK.defaultBlockState());
                        }
                    } else if (h < snowLine - 8 && existing.is(Blocks.GRASS_BLOCK)
                            && hash01(wx, wz, 0x77L) < 0.4f) {
                        set(chunk, dx, topY, dz, Blocks.COARSE_DIRT.defaultBlockState());
                    }
                    continue;
                }
                {
                    float t = (h - BARE_LINE) / (float) Math.max(1, patchTop - BARE_LINE);
                    t = Math.max(0.0f, Math.min(1.0f, t));
                    if (steepness[idx] >= 4.0f) t = Math.min(1.0f, t + 0.25f);
                    float r = hash01(wx, wz, 0x23L);
                    BlockState surface = Blocks.AIR.defaultBlockState();
                    if (r < t * 0.55f) {
                        surface = r < t * 0.15f ? Blocks.STONE.defaultBlockState()
                                                : Blocks.GRAVEL.defaultBlockState();
                    } else if (r < t * 0.78f) {
                        surface = Blocks.COARSE_DIRT.defaultBlockState();
                    }
                    if (surface.isAir()) continue;
                    BlockState existing = get(chunk, dx, topY, dz);
                    if (isHost(existing) && existing != surface) {
                        set(chunk, dx, topY, dz, surface);
                    }
                }
            }
        }
    }

    private static BlockState get(ChunkAccess chunk, int dx, int y, int dz) {
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        return section.getStates().get(dx, y & 15, dz);
    }

    private static void set(ChunkAccess chunk, int dx, int y, int dz, BlockState state) {
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        section.getStates().set(dx, y & 15, dz, state);
    }

    /** 只替换自然地表：草/土/砂/砾/雪/风化壳/岩层；建筑、水、矿石一律不碰。 */
    private static boolean isHost(BlockState state) {
        if (state.isAir()) return false;
        if (GeoStrataReplacer.isCoverHost(state)) return true;
        return state.is(Blocks.STONE) || state.is(Blocks.ANDESITE) || state.is(Blocks.DIORITE)
            || state.is(Blocks.GRANITE) || state.is(Blocks.TUFF) || state.is(Blocks.DEEPSLATE);
    }

    /**
     * 平滑值噪声（-1..1）：在 {@code cell} 格网格上取哈希再双线性 + smoothstep 插值。
     * 比直接按格哈希平滑，又比逐格哈希少了锯齿——雪线才不会一格一格地跳。
     */
    private static float valueNoise(int wx, int wz, int cell, long salt) {
        float fx = wx / (float) cell;
        float fz = wz / (float) cell;
        int x0 = (int) Math.floor(fx);
        int z0 = (int) Math.floor(fz);
        float tx = fx - x0;
        float tz = fz - z0;
        tx = tx * tx * (3.0f - 2.0f * tx);
        tz = tz * tz * (3.0f - 2.0f * tz);
        float a = hash01(x0, z0, salt);
        float b = hash01(x0 + 1, z0, salt);
        float c = hash01(x0, z0 + 1, salt);
        float d = hash01(x0 + 1, z0 + 1, salt);
        float ab = a + (b - a) * tx;
        float cd = c + (d - c) * tx;
        return (ab + (cd - ab) * tz) * 2.0f - 1.0f;
    }

    private static float hash01(int x, int z, long salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt ^ SALT;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) / (float) (1L << 53);
    }
}
