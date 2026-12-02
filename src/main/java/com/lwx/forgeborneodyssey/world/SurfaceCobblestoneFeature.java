package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.geology.WorldFeatureProfiler;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.blocks.SurfaceCobblestoneBlock;
import com.lwx.forgeborneodyssey.geology.GeoStrataReplacer;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import com.lwx.forgeborneodyssey.geology.RockClass;
import com.lwx.forgeborneodyssey.geology.WeatheringProfile;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/**
 * 地表基岩露头（outcrop）。
 * <p>
 * 不再生成单个孤立的岩石方块，而是成片生成一块直径约 5–9 格、起伏 1–2 格的岩体：
 * 表层土壤被替换为基岩，中心区域再向上凸起一到两格，边缘轮廓随机不规则。
 * 生成频率由 placed_feature 的 count 控制（每区块 1 次，且约一半概率被跳过）。
 */
public class SurfaceCobblestoneFeature extends Feature<NoneFeatureConfiguration> {

    public static final Codec<SurfaceCobblestoneFeature> CODEC = NoneFeatureConfiguration.CODEC
        .xmap(config -> new SurfaceCobblestoneFeature((Codec<NoneFeatureConfiguration>) config),
                feature -> NoneFeatureConfiguration.INSTANCE);

    private static final int MIN_Y = 60;
    private static final int MAX_Y = 200;

    public SurfaceCobblestoneFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        long __t0 = WorldFeatureProfiler.start();
        try {
            return place0(context);
        } finally {
            WorldFeatureProfiler.record("surface", __t0);
        }
    }

    private boolean place0(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (com.lwx.forgeborneodyssey.geology.GeoDebugSwitches.DISABLE_SURFACE_FEATURES) return false;
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        // 只在合适的生物群系生成，排除沙漠和海洋
        if (!level.getBiome(origin).is(BiomeTags.IS_OVERWORLD) ||
            level.getBiome(origin).is(BiomeTags.IS_OCEAN) ||
            level.getBiome(origin).is(BiomeTags.HAS_DESERT_PYRAMID)) {
            return false;
        }

        // 野外散石：草坡、山坡上随手可捡的小石块（玩家石器链的起点）。
        // 露头只在风化薄处出现，光靠露头边缘那几块，平原/厚风化区要走很久才有石头。
        boolean scattered = scatterLooseStones(level, origin, random);

        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ());
        if (surfaceY < MIN_Y || surfaceY > MAX_Y) {
            return scattered;
        }

        // Phase 5（P5-3）：只有风化剖面薄的地方才露出基岩；风化厚的地方由土壤覆盖。
        // 温带放宽到 7 格：原先 >4 几乎只在陡坡/干旱/极地露头，平原玩家见不到圆石。
        var climateSettings = level.getBiome(origin).value().getModifiedClimateSettings();
        WeatheringProfile.Climate climate = WeatheringProfile.climate(
            climateSettings.temperature(), climateSettings.downfall());
        int maxWeatheringDepth = climate == WeatheringProfile.Climate.TROPICAL ? 4 : 7;
        if (GeoStrataReplacer.weatheringAt(level, origin.getX(), origin.getZ()).totalDepth() > maxWeatheringDepth) {
            return scattered;
        }

        // 降低出现频率：约四分之一的放置尝试会真正生成
        if (random.nextFloat() > 0.25f) {
            return scattered;
        }

        long worldSeed = ((ServerLevel) level.getLevel()).getSeed();
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ());

        // 形状：不规则圆丘（大石头），中心高 3–4 格，向边缘收拢到地面
        int radius = 3 + random.nextInt(2);          // 3..4 格半径
        int maxHeight = 3 + random.nextInt(2);       // 中心凸起 3..4 格
        double phase1 = random.nextDouble() * Math.PI * 2;
        double phase2 = random.nextDouble() * Math.PI * 2;

        boolean placed = false;

        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                double angle = Math.atan2(dz, dx);

                // 不规则轮廓，避免正圆形的“石饼”
                double edge = radius * (0.85
                    + 0.12 * Math.sin(3 * angle + phase1)
                    + 0.06 * Math.sin(7 * angle + phase2));
                if (distance > edge) continue;

                // 圆丘高度剖面：中心最高，向边缘平滑收拢
                double t = distance / edge;
                int height = (int)Math.round(maxHeight * Math.sqrt(Math.max(0, 1 - t * t)));
                if (random.nextFloat() < 0.25f) height--; // 局部凹陷，避免规则的穹顶
                if (height < 0) height = 0;

                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (y < MIN_Y || y > MAX_Y) continue;

                BlockPos groundPos = new BlockPos(x, y - 1, z);
                BlockState ground = level.getBlockState(groundPos);

                if (!isNaturalGround(ground)) continue;
                if (level.getFluidState(groundPos).is(Fluids.WATER)) continue;
                if (level.getFluidState(groundPos.above()).is(Fluids.WATER)) continue;

                BlockState rock = rockStateAt(x, z, floorY, worldSeed);

                // 把表层土壤替换为基岩，形成露头
                level.setBlock(groundPos, rock, 2);

                for (int h = 1; h <= height; h++) {
                    BlockPos above = groundPos.above(h);
                    BlockState current = level.getBlockState(above);
                    if (!current.isAir() && !current.canBeReplaced()) break;
                    if (level.getFluidState(above).is(Fluids.WATER)) break;
                    level.setBlock(above, rock, 2);
                }
                placed = true;
            }
        }

        if (!placed) {
            return scattered;
        }

        // 风化崩落：露头边缘散落 1-3 块地表圆石。玩家可右键捡起，
        // 用于打制石锤/石凿、点火塘——这是新档石器链的起点。
        int scatter = 1 + random.nextInt(3);
        for (int i = 0; i < scatter; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = radius * (0.6 + random.nextDouble() * 0.5);
            int x = origin.getX() + (int)Math.round(Math.cos(angle) * dist);
            int z = origin.getZ() + (int)Math.round(Math.sin(angle) * dist);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y < MIN_Y || y > MAX_Y) continue;

            BlockPos cobblePos = new BlockPos(x, y, z);
            BlockState current = level.getBlockState(cobblePos);
            if (!current.isAir() && !current.canBeReplaced()) continue;
            if (level.getFluidState(cobblePos).is(Fluids.WATER)) continue;
            if (level.getBlockState(cobblePos.below()).isAir()) continue;

            level.setBlock(cobblePos, randomCobbleState(random), 2);
        }

        return true;
    }

    /**
     * 在原点附近撒 1–3 块可右键捡起的小石块，风化厚、没露头的地方也有。
     * <p>小石块是石器链的第一步（石锤/石凿/火塘），不能只靠稀少的露头边缘掉落。
     */
    private boolean scatterLooseStones(WorldGenLevel level, BlockPos origin, RandomSource random) {
        int count = 1 + random.nextInt(3);
        int placed = 0;
        for (int i = 0; i < count; i++) {
            int x = origin.getX() + random.nextInt(7) - 3;
            int z = origin.getZ() + random.nextInt(7) - 3;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y < MIN_Y || y > MAX_Y) continue;

            BlockPos pos = new BlockPos(x, y, z);
            BlockState current = level.getBlockState(pos);
            if (!current.isAir() && !current.canBeReplaced()) continue;
            if (level.getFluidState(pos).is(Fluids.WATER)) continue;
            if (!isNaturalGround(level.getBlockState(pos.below()))) continue;

            level.setBlock(pos, randomCobbleState(random), 2);
            placed++;
        }
        return placed > 0;
    }

    /** 随机形状 + 随机朝向的地表圆石块，避免满地图同一堆石头。 */
    private BlockState randomCobbleState(RandomSource random) {
        return ModBlocks.SURFACE_COBBLESTONE_BLOCK.get().defaultBlockState()
            .setValue(SurfaceCobblestoneBlock.VARIANT, random.nextInt(4))
            .setValue(SurfaceCobblestoneBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random));
    }

    private BlockState rockStateAt(int x, int z, int floorY, long seed) {
        RockClass rock = GeoStrataReplacer.getSurfaceRockClass(x, z, floorY, seed);
        return ModGeoBlocks.getBlock(rock).defaultBlockState();
    }

    private boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT)
            || state.is(BlockTags.SAND)
            || state.is(BlockTags.BASE_STONE_OVERWORLD)
            || state.is(Blocks.GRAVEL)
            || state.is(Blocks.CLAY)
            || state.is(Blocks.MOSS_BLOCK)
            // 地层铺完后地表常是本模组岩石（裸岩区），裸岩上也会落碎石。
            || state.getBlock() instanceof com.lwx.forgeborneodyssey.blocks.geology.GeoRockBlock;
    }
}
