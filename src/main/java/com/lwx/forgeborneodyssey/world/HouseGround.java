package com.lwx.forgeborneodyssey.world;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * 模板的「户外地面层」：模板里那块应该跟地形地表齐平的方块在第几层（模板本地 y）。
 * 数值是拿 8 份 nbt 的四角列实测出来的——取草方块/土块最高的一层。
 * 放置时把这一层摆到 {@link #surfaceTop} 上，房子就不会整体高/低一格。
 */
public final class HouseGround {

    private HouseGround() {
    }

    public static int top(String name) {
        return switch (name) {
            // 四角草方块在第 2 层（下面两层土）
            case "square_shallow_pit_house",
                 "round_single_chamber_pit_house",
                 "round_deep_pit_house",
                 "round_ground_house" -> 2;
            // 四角草方块在第 1 层（下面一层土）
            case "two_room_pit_house",
                 "rectangular_pit_house_with_hall" -> 1;
            // 廊房：底座压在草方块上面一层，地面层记 -1，摆的时候整体再抬一格
            case "gallery_ground_house" -> -1;
            // 高架房：底座（夯土半砖/土）就在第 0 层
            default -> 0;
        };
    }

    /**
     * 取「最上一层非空气方块」的 y——两种调用环境都要对得上：
     * <ul>
     *   <li>worldgen 的 {@code WorldGenRegion#getHeight} 返回的是第一个空气格（地表实心块 + 1）；</li>
     *   <li>{@code /place feature} 直接用 ServerLevel，{@code Level#getHeight} 返回的就是地表实心块。</li>
     * </ul>
     * 统一往上取一次再往下扫到非空气，两边都得到同一个数。
     */
    public static int surfaceTop(LevelAccessor level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int min = level.getMinBuildHeight();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        while (y > min && level.getBlockState(pos.set(x, y, z)).isAir()) {
            y--;
        }
        return y;
    }

    /** 模板里第一个“门口部件”（草帘或草门）的本地坐标；找不到返回 null。 */
    @SuppressWarnings("unchecked")
    public static BlockPos frontPos(StructureTemplate template) {
        // 1.20.1 里 palettes 是私有字段，只能反射取
        List<StructureTemplate.Palette> palettes = null;
        for (java.lang.reflect.Field f : StructureTemplate.class.getDeclaredFields()) {
            if (!List.class.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(template);
                if (v instanceof List && !((List<?>) v).isEmpty()
                        && ((List<?>) v).get(0) instanceof StructureTemplate.Palette) {
                    palettes = (List<StructureTemplate.Palette>) v;
                    break;
                }
            } catch (ReflectiveOperationException ignored) {
                // 拿不到就当作没门
            }
        }
        if (palettes == null) {
            return null;
        }
        for (StructureTemplate.Palette palette : palettes) {
            for (StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                BlockState state = info.state();
                String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                if (state.getBlock() instanceof DoorBlock || path.contains("curtain")) {
                    return info.pos();
                }
            }
        }
        return null;
    }

    /**
     * 门口整平：把门前 3 格宽（左右各 1）、2 格深的地带压到跟房子户外地面层同高。
     * 台阶本来就在地面层上，但门前地形若是坡、低了一格，看上去就成了“台阶高一格”。
     *
     * @param pivot    与 placeInWorld 用的是同一个旋转轴心（模板本地坐标）
     * @param size     模板尺寸：足迹内的格子跳过，免得削到墙体
     * @param frontLocal 门口部件在模板本地的坐标，只取它的 x/z
     * @param outward  模板本地坐标里“朝门外”的方向
     * @param worldGroundY 户外地面层在世界里的 y（corner.y + top(name)）
     */
    public static void levelDoorApron(WorldGenLevel level, BlockPos corner, Rotation rotation, BlockPos pivot,
                                      net.minecraft.core.Vec3i size,
                                      BlockPos frontLocal, Direction outward, int worldGroundY) {
        Direction side = outward.getClockWise();
        for (int d = 1; d <= 2; d++) {
            for (int i = -1; i <= 1; i++) {
                int lx = frontLocal.getX() + outward.getStepX() * d + side.getStepX() * i;
                int lz = frontLocal.getZ() + outward.getStepZ() * d + side.getStepZ() * i;
                // 模板足迹内的格子属于房子本身，碰不得
                if (lx >= 0 && lx < size.getX() && lz >= 0 && lz < size.getZ()) {
                    continue;
                }
                BlockPos p = StructureTemplate.transform(new BlockPos(lx, 0, lz), Mirror.NONE, rotation, pivot)
                        .offset(corner.getX(), 0, corner.getZ());
                BlockPos ground = new BlockPos(p.getX(), worldGroundY, p.getZ());
                if (level.getBlockState(ground).isAir()) {
                    level.setBlock(ground, Blocks.COARSE_DIRT.defaultBlockState(), 2);
                }
                level.setBlock(ground.above(), Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(ground.above(2), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
