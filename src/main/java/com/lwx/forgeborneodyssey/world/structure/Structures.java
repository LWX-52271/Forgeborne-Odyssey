package com.lwx.forgeborneodyssey.world.structure;

import com.lwx.forgeborneodyssey.blocks.SmeltingFurnaceBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnacePartBlock;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceShapes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 所有可建造的多方块结构：熔炼炉、铜绿山式竖炉。后面加新的结构往 {@link #build()} 里追加即可。
 */
public final class Structures {

    private static Map<String, StructureDef> cache;

    private Structures() {
    }

    public static List<StructureDef> all() {
        return List.copyOf(map().values());
    }

    public static StructureDef byId(String id) {
        return map().get(id);
    }

    private static Map<String, StructureDef> map() {
        if (cache == null) {
            Map<String, StructureDef> m = new LinkedHashMap<>();
            for (StructureDef def : build()) {
                m.put(def.id, def);
            }
            cache = m;
        }
        return cache;
    }

    /** 绕原点顺时针转 steps 档：第 1 档把 (x,z) 转到 (-z,x)，与 {@link Direction#getClockWise()} 一致。 */
    public static BlockPos rotate(int steps, BlockPos p) {
        int x = p.getX();
        int z = p.getZ();
        for (int i = 0; i < (steps & 3); i++) {
            int nx = -z;
            z = x;
            x = nx;
        }
        return new BlockPos(x, p.getY(), z);
    }

    /** 同一套旋转法则作用在朝向枚举上。 */
    public static Direction facingOf(int steps) {
        Direction d = Direction.NORTH;
        for (int i = 0; i < (steps & 3); i++) {
            d = d.getClockWise();
        }
        return d;
    }

    private static List<StructureDef> build() {
        List<StructureDef> out = new ArrayList<>();
        out.add(smeltingFurnace());
        out.add(xiaFurnace());
        return out;
    }

    /**
     * 熔炼炉：不靠合成台出成品，跟竖炉一样拿营造图在地上选点，用草拌泥一层层垒起来。
     * 它本身是单方块（整座炉子由一个方块实体渲染），所以只有一格。
     */
    private static StructureDef smeltingFurnace() {
        List<StructureDef.Cell> cells = new ArrayList<>(1);
        cells.add(new StructureDef.Cell(BlockPos.ZERO,
                facing -> ModBlocks.SMELTING_FURNACE.get().defaultBlockState()
                        .setValue(SmeltingFurnaceBlock.FACING, facing)));

        return new StructureDef(
                "smelting_furnace",
                "structure.forgeborneodyssey.smelting_furnace",
                "structure.forgeborneodyssey.smelting_furnace.desc",
                null,
                List.of(new ItemStack(ModItems.DAUB.get(), 8)),
                cells,
                1, 1, 1,
                () -> new ItemStack(ModBlocks.SMELTING_FURNACE.get()));
    }

    private static StructureDef xiaFurnace() {
        List<StructureDef.Cell> cells = new ArrayList<>(16);

        // 主方块：带着 FACING，其余属性用默认值；它自己会负责渲染整座炉子
        cells.add(new StructureDef.Cell(BlockPos.ZERO,
                facing -> ModBlocks.XIA_FURNACE.get().defaultBlockState()
                        .setValue(XiaFurnaceBlock.FACING, facing)));

        // 炉身另外 11 格
        for (int part = 1; part < XiaFurnaceShapes.CELLS; part++) {
            BlockPos offset = XiaFurnaceShapes.offset(part);
            int p = part;
            cells.add(new StructureDef.Cell(offset,
                    facing -> ModBlocks.XIA_FURNACE_PART.get().defaultBlockState()
                            .setValue(XiaFurnacePartBlock.PART, p)));
        }

        // 鼓风皮囊不包含在建造里：它是玩家另拿「带管皮囊」右键装上去的

        return new StructureDef(
                "xia_furnace",
                "structure.forgeborneodyssey.xia_furnace",
                "structure.forgeborneodyssey.xia_furnace.desc",
                "forgeborneodyssey:bronze_age",
                List.of(
                        new ItemStack(ModItems.FIRED_BRICK.get(), 16),
                        new ItemStack(ModItems.RAW_CLAY.get(), 8)),
                cells,
                2, 3, 2,
                () -> new ItemStack(ModBlocks.XIA_FURNACE.get()));
    }
}
