package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CopperGrassFlowerBlock extends BushBlock implements BonemealableBlock {

    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 4);
    public static final BooleanProperty FROZEN = BooleanProperty.create("frozen");

    private static final VoxelShape SHAPE_SEEDLING = Block.box(2.0, 0.0, 2.0, 14.0, 6.0, 14.0);
    private static final VoxelShape SHAPE_MATURE = Block.box(2.0, 0.0, 2.0, 14.0, 12.0, 14.0);
    private static final VoxelShape SHAPE_BLOOM = Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);
    private static final VoxelShape SHAPE_WITHERED = Block.box(2.0, 0.0, 2.0, 14.0, 8.0, 14.0);

    public CopperGrassFlowerBlock() {
        super(Properties.of()
                .noCollission()
                .instabreak()
                .offsetType(OffsetType.XZ));
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(AGE, 0)
                .setValue(FROZEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, FROZEN);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int age = state.getValue(AGE);
        if (age >= 4) return SHAPE_WITHERED;
        if (age >= 3) return SHAPE_BLOOM;
        if (age >= 2) return SHAPE_MATURE;
        return SHAPE_SEEDLING;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).is(BlockTags.DIRT);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(FROZEN) && state.getValue(AGE) < 4;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(FROZEN)) return;

        int age = state.getValue(AGE);
        if (age >= 4) return;

        if (hasNearbyPlayer(level, pos) && random.nextInt(4) == 0) {
            level.setBlock(pos, state.setValue(AGE, age + 1), 2);
            if (age + 1 >= 3) {
                spawnBloomParticles(level, pos, random);
            }
        }
    }

    private static boolean hasNearbyPlayer(ServerLevel level, BlockPos pos) {
        return !level.getEntitiesOfClass(Player.class,
                new AABB(pos).inflate(16.0)).isEmpty();
    }

    private void spawnBloomParticles(ServerLevel level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 3; i++) {
            double x = pos.getX() + random.nextDouble();
            double y = pos.getY() + random.nextDouble();
            double z = pos.getZ() + random.nextDouble();
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(AGE) >= 3 && !state.getValue(FROZEN)) {
            if (random.nextInt(4) == 0) {
                double x = pos.getX() + random.nextDouble();
                double y = pos.getY() + random.nextDouble() * 0.5;
                double z = pos.getZ() + random.nextDouble();
                level.addParticle(ParticleTypes.HAPPY_VILLAGER, x, y, z, 0.0, 0.0, 0.0);
            }
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean isClient) {
        return !state.getValue(FROZEN) && state.getValue(AGE) < 4;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        int age = state.getValue(AGE);
        if (age < 4) {
            level.setBlock(pos, state.setValue(AGE, Math.min(4, age + random.nextIntBetweenInclusive(1, 2))), 2);
        }
    }

    public static int countCopperOresBelow(BlockAndTintGetter level, BlockPos pos) {
        int count = 0;
        BlockPos.MutableBlockPos mutablePos = pos.mutable();
        for (int y = pos.getY() - 1; y >= level.getMinBuildHeight(); y--) {
            mutablePos.setY(y);
            BlockState state = level.getBlockState(mutablePos);
            if (isCopperOre(state)) {
                count++;
            }
            if (count >= 10) break;
        }
        return count;
    }

    public static boolean isCopperOre(BlockState state) {
        return state.is(BlockTags.COPPER_ORES);
    }

    public static int getColorForCopperCount(int count) {
        if (count >= 8) return 0x4FC3F7;
        if (count >= 5) return 0x81D4FA;
        if (count >= 2) return 0xB3E5FC;
        return 0xE8F5E9;
    }
}