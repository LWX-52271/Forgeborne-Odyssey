package com.lwx.forgeborneodyssey.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 一个「多方块结构」的静态定义：占哪些格、每格放什么方块、要扣什么料。
 * <p>
 * 格子坐标以主方块为原点、facing = NORTH 为基准朝向；实际摆放时由
 * {@link Structures#rotate(int, BlockPos)} 转到玩家要的朝向上。
 */
public final class StructureDef {

    /** 一格：相对主方块的偏移（未旋转） + 按朝向取方块状态。 */
    public record Cell(BlockPos offset, java.util.function.Function<net.minecraft.core.Direction, BlockState> stateFor) {
    }

    public final String id;
    /** 名称的翻译键。 */
    public final String nameKey;
    /** 说明文字的翻译键。 */
    public final String descKey;
    /** 解锁条件：advancement 的 id（如 forgeborneodyssey:bronze_age）；null = 一直可用。 */
    public final String unlockAdvancement;
    /** 建造要扣的材料（每项的数量即所需总数）。 */
    public final List<ItemStack> cost;
    /** 结构占的格子，第 0 项必须是主方块。 */
    public final List<Cell> cells;
    /** 预览用的包围盒尺寸（格）。 */
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    /** GUI 里显示用的图标。 */
    public final Supplier<ItemStack> icon;

    public StructureDef(String id, String nameKey, String descKey, String unlockAdvancement,
                        List<ItemStack> cost, List<Cell> cells,
                        int sizeX, int sizeY, int sizeZ, Supplier<ItemStack> icon) {
        this.id = id;
        this.nameKey = nameKey;
        this.descKey = descKey;
        this.unlockAdvancement = unlockAdvancement;
        this.cost = cost;
        this.cells = cells;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.icon = icon;
    }

    /** 转角数（0..3，顺时针 90° 一档）。 */
    public static int stepsOf(net.minecraft.core.Direction facing) {
        return switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** 把一格转到实际朝向上：主方块位置 = origin + 旋转后的偏移。 */
    public List<BlockPos> positions(BlockPos origin, int steps) {
        List<BlockPos> out = new ArrayList<>(cells.size());
        for (Cell c : cells) {
            out.add(origin.offset(Structures.rotate(steps, c.offset())));
        }
        return out;
    }

    /** 主方块那一格。 */
    public Cell main() {
        return cells.get(0);
    }
}
