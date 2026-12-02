package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.geology.WorldFeatureProfiler;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.geology.GeoStrataReplacer;
import com.lwx.forgeborneodyssey.geology.RockClass;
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

public class BoulderFeature extends Feature<NoneFeatureConfiguration> {

    public static final Codec<BoulderFeature> CODEC = NoneFeatureConfiguration.CODEC
        .xmap(config -> new BoulderFeature((Codec<NoneFeatureConfiguration>) config), feature -> NoneFeatureConfiguration.INSTANCE);

    private static final BlockPos[] WATER_CHECK_OFFSETS = new BlockPos[] {
        new BlockPos(1, 0, 0), new BlockPos(-1, 0, 0),
        new BlockPos(0, 0, 1), new BlockPos(0, 0, -1),
        new BlockPos(1, 0, 1), new BlockPos(-1, 0, -1),
        new BlockPos(1, 0, -1), new BlockPos(-1, 0, 1),
        new BlockPos(0, -1, 0)
    };

    public BoulderFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        long __t0 = WorldFeatureProfiler.start();
        try {
            return place0(context);
        } finally {
            WorldFeatureProfiler.record("boulder", __t0);
        }
    }

    private boolean place0(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (com.lwx.forgeborneodyssey.geology.GeoDebugSwitches.DISABLE_SURFACE_FEATURES) return false;
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        if (!level.getBiome(origin).is(BiomeTags.IS_OVERWORLD) ||
            level.getBiome(origin).is(BiomeTags.IS_DEEP_OCEAN)) {
            return false;
        }

        // 尝试两种生成模式：水下（沙砾/黏土床上）、地表（附近有水）
        BlockPos targetPos = null;
        boolean underwater = false;

        // 模式 1：水下生成（海床表面）
        BlockPos oceanFloorPos = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR_WG, origin);
        BlockPos aboveOceanPos = oceanFloorPos.above();
        BlockState oceanFloorState = level.getBlockState(oceanFloorPos);
        BlockState aboveOceanState = level.getBlockState(aboveOceanPos);

        boolean aboveIsWater = aboveOceanState.is(Blocks.WATER) &&
            aboveOceanState.getFluidState().is(Fluids.WATER);
        boolean floorIsSediment = oceanFloorState.is(Blocks.GRAVEL) ||
            oceanFloorState.is(Blocks.CLAY) ||
            oceanFloorState.is(Blocks.SAND) ||
            oceanFloorState.is(Blocks.RED_SAND);

        if (aboveIsWater && floorIsSediment) {
            targetPos = oceanFloorPos;
            underwater = true;
        }

        // 模式 2：地表生成（固体地面之上有空位）
        if (targetPos == null) {
            BlockPos surfacePos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin);
            BlockPos abovePos = surfacePos.above();
            BlockState aboveState = level.getBlockState(abovePos);
            BlockState groundState = level.getBlockState(surfacePos);

            // Phase 5（P5-3）：地表漂砾只出现在有风化壳的地方，风化薄的裸岩区由露头/坡积表现。
            // 门槛原为 5 格，后降到 3 格；玩家仍反馈「砾石难找」，现降到 2 格，
            // 让坡脚、河滩和贫瘠平地都有机会出整块砾石（石砧的唯一来源）。
            boolean thickWeathering = GeoStrataReplacer.weatheringAt(level,
                surfacePos.getX(), surfacePos.getZ()).totalDepth() >= 2;

            if (surfacePos.getY() >= 60 && thickWeathering &&
                (aboveState.isAir() || aboveState.canBeReplaced()) &&
                groundState.isSolid() &&
                !groundState.is(Blocks.WATER) && !groundState.is(Blocks.LAVA)) {

                boolean nearWater = hasNearbyWater(level, surfacePos);
                // 水边几乎必出（河滩/湖岸的漂砾），平地 60%。
                if (nearWater || random.nextFloat() < 0.60f) {
                    targetPos = abovePos;
                    underwater = false;
                }
            }
        }

        if (targetPos == null) {
            return false;
        }

        BlockState boulderState = getBoulderState(level, origin, random);
        boulderState = boulderState.setValue(
            com.lwx.forgeborneodyssey.blocks.BoulderBlock.FACING,
            Direction.Plane.HORIZONTAL.getRandomDirection(random));

        if (underwater || level.getBlockState(targetPos).is(Blocks.WATER) ||
            level.getFluidState(targetPos).is(Fluids.WATER)) {
            boulderState = boulderState.setValue(
                com.lwx.forgeborneodyssey.blocks.BoulderBlock.WATERLOGGED, true);
        }

        level.setBlock(targetPos, boulderState, 2);

        // 三成概率在附近补一两块，形成一眼能认出的「砾石滩」，而不是孤零零一块。
        if (!underwater && random.nextFloat() < 0.30f) {
            placeCluster(level, targetPos, random);
        }
        return true;
    }

    /** 在主砾石周围 3 格内补放 1-2 块同类砾石（同一片风化壳上，形态与主块一致）。 */
    private void placeCluster(WorldGenLevel level, BlockPos center, RandomSource random) {
        int extra = 1 + random.nextInt(2);
        for (int i = 0; i < extra; i++) {
            int dx = random.nextInt(7) - 3;
            int dz = random.nextInt(7) - 3;
            if (dx == 0 && dz == 0) {
                continue;
            }
            BlockPos surfacePos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                center.offset(dx, 0, dz));
            if (Math.abs(surfacePos.getY() - center.getY()) > 2) {
                continue;
            }
            BlockPos placePos = surfacePos.above();
            BlockState aboveState = level.getBlockState(placePos);
            BlockState groundState = level.getBlockState(surfacePos);
            if (!(aboveState.isAir() || aboveState.canBeReplaced())) {
                continue;
            }
            if (!groundState.isSolid() || groundState.is(Blocks.WATER) || groundState.is(Blocks.LAVA)) {
                continue;
            }
            BlockState state = getBoulderState(level, surfacePos, random).setValue(
                com.lwx.forgeborneodyssey.blocks.BoulderBlock.FACING,
                Direction.Plane.HORIZONTAL.getRandomDirection(random));
            level.setBlock(placePos, state, 2);
        }
    }

    private boolean hasNearbyWater(WorldGenLevel level, BlockPos pos) {
        for (BlockPos offset : WATER_CHECK_OFFSETS) {
            BlockPos checkPos = pos.offset(offset);
            if (level.getBlockState(checkPos).is(Blocks.WATER)) {
                return true;
            }
        }
        // 额外搜索 Y+1 方向（相邻一格高的水面）
        for (BlockPos offset : WATER_CHECK_OFFSETS) {
            BlockPos checkPos = pos.offset(offset).above();
            if (level.getBlockState(checkPos).is(Blocks.WATER)) {
                return true;
            }
        }
        return false;
    }

    private BlockState getBoulderState(WorldGenLevel level, BlockPos origin, RandomSource random) {
        long worldSeed = ((ServerLevel) level.getLevel()).getSeed();
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ());
        RockClass surfaceRock = GeoStrataReplacer.getSurfaceRockClass(
            origin.getX(), origin.getZ(), floorY, worldSeed);

        return switch (surfaceRock.category) {
            case PLUTONIC, VOLCANIC ->
                ModBlocks.BASALT_BOULDER.get().defaultBlockState();
            case METAMORPHIC ->
                ModBlocks.QUARTZITE_BOULDER.get().defaultBlockState();
            case CHEMICAL ->
                ModBlocks.QUARTZ_SANDSTONE_BOULDER.get().defaultBlockState();
            default ->
                ModBlocks.COARSE_SANDSTONE_BOULDER.get().defaultBlockState();
        };
    }
}