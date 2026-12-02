package com.lwx.forgeborneodyssey.world.dem;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * 崮顶清理：把 DEM 样片里平顶（崮盖）上的树、积雪抹掉，露出裸灰岩和薄土草甸。
 *
 * <p>注册在 {@code top_layer_modification} 阶段 —— 这是唯一晚于 {@code vegetal_decoration}
 * 的生成阶段，否则刚清的树又会被后面生成的树补回来。</p>
 *
 * <p>只作用于 DEM 样片范围内（|x|,|z| 距原点不超过半幅）且坡度很缓、海拔较高的列，
 * 其它世界/其它地形一律不动。</p>
 */
public class MesaTopCleanFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceLocation HEIGHTMAP = new ResourceLocation("forgeborneodyssey", "daigu_2km");
    /** 样片中心半幅（方块），超出即视为样片外。 */
    private static final int HALF_SIZE = 1030;
    /** 崮盖最低海拔，低于此值视为普通高地/坡地。 */
    private static final double CAP_MIN_Y = 560.0D;
    /** 坡度阈值（格/格）：盖顶本身是平的（抖动 ±0.7），坡地远大于此。 */
    private static final double CAP_MAX_SLOPE = 0.06D;

    public MesaTopCleanFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        DemHeightmap map = DemHeightmap.get(HEIGHTMAP);
        int cx = origin.getX() & ~15;
        int cz = origin.getZ() & ~15;
        boolean changed = false;

        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                if (Math.abs(x) > HALF_SIZE || Math.abs(z) > HALF_SIZE) {
                    continue;
                }
                double h = map.heightAt(x + 0.5D, z + 0.5D);
                if (h < CAP_MIN_Y) {
                    continue;
                }
                double gx = (map.heightAt(x + 2.5D, z + 0.5D) - map.heightAt(x - 1.5D, z + 0.5D)) / 4.0D;
                double gz = (map.heightAt(x + 0.5D, z + 2.5D) - map.heightAt(x + 0.5D, z - 1.5D)) / 4.0D;
                if (Math.abs(gx) > CAP_MAX_SLOPE || Math.abs(gz) > CAP_MAX_SLOPE) {
                    continue;
                }
                // 自检：真实地表必须与高度图对得上，避免在别的世界/别的地形上误伤
                int actual = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, x, z);
                if (Math.abs(actual - h) > 8.0D) {
                    continue;
                }
                changed |= cleanColumn(level, x, z, (int) Math.round(h), random);
            }
        }
        return changed;
    }

    private boolean cleanColumn(WorldGenLevel level, int x, int z, int capY, RandomSource random) {
        boolean changed = false;
        int top = Math.min(capY + 40, level.getMaxBuildHeight() - 1);
        for (int y = top; y > capY - 1; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(BlockTags.SNOW)
                    || state.is(Blocks.SNOW) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.VINE)
                    || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                changed = true;
                continue;
            }
            // 第一块实体方块就是地表：换成裸岩 / 薄土，草和土都让位
            BlockState cover = capCover(random, levelsOf(state));
            if (cover != null) {
                level.setBlock(pos, cover, 2);
                changed = true;
            }
            break;
        }
        return changed;
    }

    private static int levelsOf(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) ? 1 : 0;
    }

    private static BlockState capCover(RandomSource random, int soil) {
        int roll = random.nextInt(100);
        if (soil > 0) {
            // 盖顶保留薄土草甸，但只有三成
            if (roll < 30) {
                return Blocks.GRASS_BLOCK.defaultBlockState();
            }
            if (roll < 45) {
                return Blocks.COARSE_DIRT.defaultBlockState();
            }
        }
        if (roll < 70) {
            return Blocks.STONE.defaultBlockState();
        }
        if (roll < 88) {
            return Blocks.GRAVEL.defaultBlockState();
        }
        return Blocks.ANDESITE.defaultBlockState();
    }
}
