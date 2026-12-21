package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 自然村核心：跟老城邑核心同一套逻辑，只是配方不同（扫得更远、装得下 8~12 户，
 * 还会给每个木槽配圈养牲畜）。方块本身沿用隐形的 {@link SettlementCoreBlock}，
 * 仅把自己挂成另一个 BlockEntity 类型，存档里凭方块类型就能区分是谁。
 */
public class VillageCoreBlock extends SettlementCoreBlock {

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SettlementCoreBlockEntity(pos, state);
    }
}
