package com.lwx.forgeborneodyssey.world.structure;

import com.lwx.forgeborneodyssey.blocks.SmeltingFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * 结构的落地：能不能建、缺什么料、真正建起来。
 * <p>
 * 客户端预览和服务端校验都走 {@link #canBuild}，两边规则必须一致，否则预览是绿的却建不起来。
 */
public final class StructurePlacement {

    private StructurePlacement() {
    }

    /** 目标格是否都空着、底座下面是否有实地、是否超出世界高度。 */
    public static boolean canBuild(Level level, StructureDef def, BlockPos origin, int steps) {
        List<BlockPos> cells = def.positions(origin, steps);
        for (BlockPos p : cells) {
            if (level.isOutsideBuildHeight(p)) {
                return false;
            }
            if (!level.getBlockState(p).canBeReplaced()) {
                return false;
            }
        }
        // 2×2 底座下面四格要撑得住
        for (BlockPos p : cells) {
            if (p.getY() != origin.getY()) {
                continue;
            }
            BlockPos below = p.below();
            BlockState support = level.getBlockState(below);
            if (!support.isFaceSturdy(level, below, Direction.UP)) {
                return false;
            }
        }
        return true;
    }

    /** 材料够不够；返回缺的部分（空列表 = 够）。 */
    public static List<ItemStack> missing(Player player, StructureDef def) {
        List<ItemStack> lack = new ArrayList<>();
        for (ItemStack need : def.cost) {
            int have = player.getInventory().countItem(need.getItem());
            if (have < need.getCount()) {
                lack.add(new ItemStack(need.getItem(), need.getCount() - have));
            }
        }
        return lack;
    }

    /** 扣材料。 */
    private static void consume(Player player, StructureDef def) {
        for (ItemStack need : def.cost) {
            int left = need.getCount();
            var inv = player.getInventory();
            for (int slot = 0; slot < inv.getContainerSize() && left > 0; slot++) {
                ItemStack stack = inv.getItem(slot);
                if (stack.isEmpty() || !ItemStack.isSameItemSameTags(stack, need)) {
                    continue;
                }
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
        }
    }

    /** 真正建起来：先校验，再扣料，最后逐格摆放。 */
    public static boolean build(Level level, Player player, StructureDef def, BlockPos origin, int steps) {
        if (level.isClientSide) {
            return false;
        }
        if (!canBuild(level, def, origin, steps) || !missing(player, def).isEmpty()) {
            return false;
        }
        consume(player, def);
        Direction facing = Structures.facingOf(steps);
        List<BlockPos> cells = def.positions(origin, steps);
        for (int i = 0; i < def.cells.size(); i++) {
            BlockState state = def.cells.get(i).stateFor().apply(facing);
            level.setBlock(cells.get(i), state, 3);
        }
        // 刚建好就播一次「一块块垒起来」——只有主方块带这个 BE
        if (level.getBlockEntity(origin) instanceof XiaFurnaceBlockEntity furnace) {
            furnace.startBuild();
        } else if (level.getBlockEntity(origin) instanceof SmeltingFurnaceBlockEntity furnace) {
            furnace.startBuild();
        }
        return true;
    }
}
