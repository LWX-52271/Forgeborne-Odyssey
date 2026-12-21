package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 聚落核心：井边一块看不见的「村碑」。
 *
 * <p>为什么需要它：村民不能在 worldgen 阶段刷出来——那时候 chunk 还没开始 tick，
 * {@code ServerLevel#addFreshEntity} 加进去的实体会跟着生成中的 protochunk 一起丢掉。
 * 所以聚落生成时只在这里埋一个带 BlockEntity 的标记块，等 chunk 真正加载、第一次 tick 时，
 * 由 {@link SettlementCoreBlockEntity} 把居民和儿童刷到各自草席旁边。
 *
 * <p>它不可见、无碰撞、不发光、不掉落，玩家唯一能察觉到的就是「这块地有村」。
 */
public class SettlementCoreBlock extends BaseEntityBlock {

    private static final VoxelShape SHAPE = Shapes.empty();

    public SettlementCoreBlock() {
        super(Block.Properties.of()
                .mapColor(MapColor.NONE)
                .strength(-1.0F, 3600000.0F)
                .noOcclusion()
                .noLootTable()
                .sound(SoundType.STONE));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SettlementCoreBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof SettlementCoreBlockEntity core) {
                SettlementCoreBlockEntity.tick(lvl, pos, st, core);
            }
        };
    }
}
