package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.tags.BlockTags;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.blocks.FirePitBlock;
import com.lwx.forgeborneodyssey.blocks.FirePitBlockEntity;

/**
 * 半地穴房：建筑本体交给 nbt 模板，这里只负责选地和对齐地表。
 * 把方子搞好以后直接照旧放进 resources/data/forgeborneodyssey/structures，再加到 TEMPLATES 里就行。
 */
public class PitHouseFeature extends Feature<NoneFeatureConfiguration> {

    private static final String[] DEFAULT_TEMPLATES = {
            "square_shallow_pit_house"
    };

    private final String[] templates;

    public PitHouseFeature(Codec<NoneFeatureConfiguration> codec) {
        this(codec, DEFAULT_TEMPLATES);
    }

    /** 每个 feature 绑一组模板，名字对得上就能单独放置、单独调密度。 */
    public PitHouseFeature(Codec<NoneFeatureConfiguration> codec, String... templates) {
        super(codec);
        this.templates = templates;
    }


    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();

        // worldgen 传进来的 level 是 WorldGenRegion（不是 ServerLevel）：模板找真实 ServerLevel 要，方块写进 level
        ServerLevel serverLevel = level.getLevel();

        String name = templates[random.nextInt(templates.length)];
        java.util.Optional<StructureTemplate> maybe = serverLevel.getStructureManager()
                .get(new ResourceLocation(ForgeborneOdyssey.MOD_ID, name));
        if (maybe.isEmpty()) {
            return false;
        }
        StructureTemplate template = maybe.get();
        net.minecraft.core.Vec3i size = template.getSize();

        int surfaceY = HouseGround.surfaceTop(level, origin.getX(), origin.getZ());
        BlockPos ground = new BlockPos(origin.getX(), surfaceY, origin.getZ());
        if (!isNaturalGround(level.getBlockState(ground))) {
            return false;
        }

        // 模板的户外地面层对齐地表，沿底层往上放
        BlockPos corner = new BlockPos(
                origin.getX() - (size.getX() - 1) / 2,
                surfaceY - HouseGround.top(name),
                origin.getZ() - (size.getZ() - 1) / 2);

        // 不再整体随机旋转：放完之后按位置手动校正每个带朝向的方块
        // knownShape：跳过逐块 updateFromNeighbourShapes，否则双格草席（床）会在放置瞬间被邻居检查拆掉
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true);
        template.placeInWorld(level, corner, corner, settings, random, 2);
        orientFacing(level, corner, size);
        // 门前地形常有起伏：把门口那 3×2 的地带压到跟房子地面层同高，台阶才不会显得高一格
        BlockPos front = HouseGround.frontPos(template);
        if (front != null) {
            BlockPos center = new BlockPos((size.getX() - 1) / 2, 0, (size.getZ() - 1) / 2);
            Direction outward = Direction.getNearest(front.getX() - center.getX(), 0, front.getZ() - center.getZ());
            HouseGround.levelDoorApron(level, corner, Rotation.NONE, corner, size, front, outward,
                    corner.getY() + HouseGround.top(name));
        }
        return true;
    }

    private static boolean isNaturalGround(BlockState state) {
        Block block = state.getBlock();
        return state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SAND)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.MOSS_BLOCK)
                || state.is(BlockTags.DIRT) || state.is(ModBlocks.SURFACE_COBBLESTONE_BLOCK.get());
    }

    /**
     * 手动校正朝向：把模板里每个带水平朝向的方块，朝着「房子中心」摆。
     * ——织机、挂钩、草帘这类朝屋内才合理；门单独反一下，让它朝外。
     */
    private static void orientFacing(WorldGenLevel level, BlockPos corner, Vec3i size) {
        double cx = corner.getX() + (size.getX() - 1) / 2.0D;
        double cz = corner.getZ() + (size.getZ() - 1) / 2.0D;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < size.getX(); dx++) {
            for (int dy = 0; dy < size.getY(); dy++) {
                for (int dz = 0; dz < size.getZ(); dz++) {
                    cursor.set(corner.getX() + dx, corner.getY() + dy, corner.getZ() + dz);
                    BlockState state = level.getBlockState(cursor);
                    // 火塘底下补一块夯土，免得坐在半砖或空处
                    if (state.is(ModBlocks.FIRE_PIT_BLOCK.get())) {
                        BlockPos under = cursor.below();
                        if (!level.getBlockState(under).is(ModBlocks.RAMMED_EARTH.get())) {
                            level.setBlock(under, ModBlocks.RAMMED_EARTH.get().defaultBlockState(), 2);
                        }
                        igniteVillageHearth(level, cursor);
                        state = level.getBlockState(cursor);
                    }
                    if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                        continue;
                    }
                    // 草席是「头 + 脚」两格一体的，改朝向会把配对拆掉（拆了就掉一件、留个坑），一律不动
                    if (state.is(ModBlocks.STRAW_MAT.get())) {
                        continue;
                    }
                    // 草屋顶两段（下段/上段）的形状跟朝向绑在一起，模板里怎么摆就怎么留，别去改
                    if (state.is(ModBlocks.THATCH_ROOF.get()) || state.is(ModBlocks.THATCH_ROOF_UPPER.get())) {
                        continue;
                    }
                    Direction towardsCenter = horizontalTowards(cursor, cx, cz);
                    Direction facing = state.getBlock() == ModBlocks.STRAW_DOOR.get()
                            ? towardsCenter
                            : towardsCenter.getOpposite();
                    if (state.getValue(BlockStateProperties.HORIZONTAL_FACING) != facing) {
                        level.setBlock(cursor, state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing), 2);
                    }
                }
            }
        }
    }

    /**
     * 村庄火塘：生成时就点着并标成长明火种（不耗柴），傍晚村民围着取暖、正午烤火才有火可用。
     * 玩家手动摆的火塘不走这里，仍要自己添柴+弓钻点着。
     */
    public static void igniteVillageHearth(WorldGenLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(ModBlocks.FIRE_PIT_BLOCK.get())) {
            return;
        }
        BlockState lit = state.setValue(FirePitBlock.LIT, Boolean.valueOf(true))
                .setValue(FirePitBlock.HAS_FUEL, Boolean.valueOf(true));
        level.setBlock(pos, lit, 2);
        if (level.getBlockEntity(pos) instanceof FirePitBlockEntity firePit) {
            firePit.setVillageHearth(true);
        }
    }

    private static Direction horizontalTowards(BlockPos pos, double cx, double cz) {
        double ox = cx - (pos.getX() + 0.5D);
        double oz = cz - (pos.getZ() + 0.5D);
        if (Math.abs(ox) >= Math.abs(oz)) {
            return ox > 0 ? Direction.EAST : Direction.WEST;
        }
        return oz > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
