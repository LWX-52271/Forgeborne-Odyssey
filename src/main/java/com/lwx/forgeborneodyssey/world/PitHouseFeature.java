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
import net.minecraft.world.level.levelgen.Heightmap;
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


    /**
     * 每份模板的地面标高不一定一样：方形那间搭的时候比地表低两格，双室的低一格，
     * 所以往下的偏移分开写，别一份一个常量全局改。
     */
    private static int yOffsetFor(String name) {
        return switch (name) {
            case "two_room_pit_house" -> -2;
            case "rectangular_pit_house_with_hall" -> -2;
            // 高架台基房要整个抬起来，比半地穴那些高两格
            case "raised_platform_house" -> -1;
            // 圆形地面房：不挖坑，地坪就是地表
            case "round_ground_house" -> -1;
            case "gallery_ground_house" -> -1;
            default -> -3;
        };
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();

        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }

        String name = templates[random.nextInt(templates.length)];
        java.util.Optional<StructureTemplate> maybe = serverLevel.getStructureManager()
                .get(new ResourceLocation(ForgeborneOdyssey.MOD_ID, name));
        if (maybe.isEmpty()) {
            return false;
        }
        StructureTemplate template = maybe.get();
        net.minecraft.core.Vec3i size = template.getSize();

        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ());
        BlockPos ground = new BlockPos(origin.getX(), surfaceY - 1, origin.getZ());
        if (!isNaturalGround(level.getBlockState(ground))) {
            return false;
        }

        // 模板的底层在地表之下一格，沿底层往上放
        BlockPos corner = new BlockPos(
                origin.getX() - (size.getX() - 1) / 2,
                surfaceY + yOffsetFor(name),
                origin.getZ() - (size.getZ() - 1) / 2);

        // 不再整体随机旋转：放完之后按位置手动校正每个带朝向的方块
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);
        template.placeInWorld(serverLevel, corner, corner, settings, random, 2);
        orientFacing(serverLevel, corner, size);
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
    private static void orientFacing(ServerLevel level, BlockPos corner, Vec3i size) {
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

    private static Direction horizontalTowards(BlockPos pos, double cx, double cz) {
        double ox = cx - (pos.getX() + 0.5D);
        double oz = cz - (pos.getZ() + 0.5D);
        if (Math.abs(ox) >= Math.abs(oz)) {
            return ox > 0 ? Direction.EAST : Direction.WEST;
        }
        return oz > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
