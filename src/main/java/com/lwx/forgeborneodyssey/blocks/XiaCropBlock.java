package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 夏朝聚落 B2 作物线：粟 / 黍 / 稻 / 大豆，共用一个方块类，按 {@link Kind} 区分数值、产物与需水。
 *
 * <p>AGE 0..7 共 8 个阶段，直接对应 8 组模型；成熟（AGE 7）后用镰刀 3×3 收割，
 * 未成熟作物不会被镰刀波及。稻是唯一需要近水的作物：水平 ±4 格、竖直 −1..+1 内有水才生长。</p>
 */
public class XiaCropBlock extends BushBlock implements BonemealableBlock {

    public static final int MAX_AGE = 7;
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, MAX_AGE);
    /** 稻的找水半径（水平格数）。 */
    public static final int WATER_RADIUS = 4;

    private static final VoxelShape[] SHAPES = new VoxelShape[MAX_AGE + 1];

    static {
        for (int age = 0; age <= MAX_AGE; age++) {
            double height = 2.0D + age * 1.8D;
            SHAPES[age] = Block.box(1.5D, 0.0D, 1.5D, 14.5D, Math.min(16.0D, height + 1.5D), 14.5D);
        }
    }

    /** 作物种类：产物/种子、掉落数量、生长基数与是否需水。 */
    public enum Kind {
        MILLET("millet", 25, false,
                () -> ModItems.MILLET_SEEDS.get(), () -> ModItems.MILLET_GRAIN.get()),
        BROOMCORN_MILLET("broomcorn_millet", 25, false,
                () -> ModItems.BROOMCORN_MILLET_SEEDS.get(), () -> ModItems.BROOMCORN_MILLET_GRAIN.get()),
        RICE("rice", 20, true,
                () -> ModItems.RICE_SEEDS.get(), () -> ModItems.PADDY.get()),
        SOYBEAN("soybean", 25, false,
                () -> ModItems.SOYBEAN_SEEDS.get(), () -> ModItems.SOYBEAN.get());

        public final String id;
        public final int growthBase;
        public final boolean needsWater;
        public final Supplier<Item> seed;
        public final Supplier<Item> grain;
        public final int grainMin = 2;
        public final int grainMax = 3;
        public final int seedMin = 1;
        public final int seedMax = 2;

        Kind(String id, int growthBase, boolean needsWater, Supplier<Item> seed, Supplier<Item> grain) {
            this.id = id;
            this.growthBase = growthBase;
            this.needsWater = needsWater;
            this.seed = seed;
            this.grain = grain;
        }
    }

    private final Kind kind;

    public XiaCropBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0));
    }

    public Kind getKind() {
        return this.kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(Blocks.FARMLAND);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AGE)];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < MAX_AGE;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isAreaLoaded(pos, 1)) {
            return;
        }
        int age = state.getValue(AGE);
        if (age >= MAX_AGE) {
            return;
        }
        if (this.kind.needsWater && !hasNearbyWater(level, pos)) {
            return;
        }
        if (level.getRawBrightness(pos, 0) < 9) {
            return;
        }
        float f = growthSpeed(level, pos);
        int roll = random.nextInt((int) (this.kind.growthBase / f) + 1);
        if (roll == 0) {
            level.setBlock(pos, state.setValue(AGE, age + 1), 2);
        }
    }

    /** 湿润耕地加成：下方每点湿润值 +0.75/7，下方 3×3 邻圈每点湿润值 +0.05（上限 1.75）。 */
    private static float growthSpeed(BlockGetter level, BlockPos pos) {
        float f = 1.0F;
        BlockPos below = pos.below();
        BlockState soil = level.getBlockState(below);
        if (soil.is(Blocks.FARMLAND)) {
            f += 0.75F * (soil.getValue(FarmBlock.MOISTURE) / 7.0F);
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                BlockState neighbor = level.getBlockState(below.offset(dx, 0, dz));
                if (neighbor.is(Blocks.FARMLAND)) {
                    f += 0.05F * neighbor.getValue(FarmBlock.MOISTURE);
                }
            }
        }
        return Math.min(1.75F, f);
    }

    /** 稻是否近水：水平 ±4、竖直 −1..+1 内有任意水方块（含水沟、水田表层）。 */
    public static boolean hasNearbyWater(BlockGetter level, BlockPos pos) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -WATER_RADIUS; dx <= WATER_RADIUS; dx++) {
            for (int dz = -WATER_RADIUS; dz <= WATER_RADIUS; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    cursor.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    FluidState fluid = level.getBlockState(cursor).getFluidState();
                    if (fluid.is(FluidTags.WATER)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean isClient) {
        return state.getValue(AGE) < MAX_AGE
                && (!this.kind.needsWater || hasNearbyWater(level, pos));
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        int age = state.getValue(AGE);
        int next = Math.min(MAX_AGE, age + random.nextIntBetweenInclusive(2, 5));
        level.setBlock(pos, state.setValue(AGE, next), 2);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(state));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>();
        RandomSource random = params.getLevel().getRandom();
        if (state.getValue(AGE) >= MAX_AGE) {
            drops.add(new ItemStack(this.kind.grain.get(),
                    random.nextIntBetweenInclusive(this.kind.grainMin, this.kind.grainMax)));
            drops.add(new ItemStack(this.kind.seed.get(),
                    random.nextIntBetweenInclusive(this.kind.seedMin, this.kind.seedMax)));
        } else {
            drops.add(new ItemStack(this.kind.seed.get(), 1));
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(this.kind.seed.get());
    }

    /** 该状态是否是成熟期的本模组作物。 */
    public static boolean isMature(BlockState state) {
        return state.getBlock() instanceof XiaCropBlock && state.getValue(AGE) >= MAX_AGE;
    }

    /**
     * 三把镰刀共用：以中心格为 3×3 同层，割掉所有成熟的本模组作物，按 getDrops 掷出产物+种子。
     * 未成熟作物保持原样。返回实际割到的株数。
     */
    public static int harvestWithSickle(ServerLevel level, BlockPos center, Player player, ItemStack tool) {
        int harvested = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos targetPos = center.offset(dx, 0, dz);
                BlockState targetState = level.getBlockState(targetPos);
                if (!isMature(targetState)) {
                    continue;
                }
                List<ItemStack> drops = Block.getDrops(targetState, level, targetPos,
                        level.getBlockEntity(targetPos), player, tool);
                level.destroyBlock(targetPos, false, player);
                for (ItemStack drop : drops) {
                    if (!drop.isEmpty()) {
                        Containers.dropItemStack(level, targetPos.getX() + 0.5D, targetPos.getY() + 0.5D,
                                targetPos.getZ() + 0.5D, drop);
                    }
                }
                harvested++;
            }
        }
        return harvested;
    }
}
