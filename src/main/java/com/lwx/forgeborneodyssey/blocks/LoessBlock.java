package com.lwx.forgeborneodyssey.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * 黄土：风积粉砂，颗粒细、疏松多孔，颜色淡黄。
 * <p>
 * 照现实里那几条来：
 * <ul>
 *     <li>垂直节理发育——能干着立成一堵崖，所以不吃重力，不像沙那样一放就塌；</li>
 *     <li>湿陷性——干燥时结实，一泡水就崩解下沉，这里表现为遇水化成泥；</li>
 *     <li>质地松，一铲就下，但要铲子才挖得动（挖下来的也是黄土本身）。</li>
 * </ul>
 * 另有一条没做进方块：黄土遇水湿陷是"上覆重量 + 浸水"共同作用，逐格模拟太重，只保留
 * 表层遇水崩解这一条最直观的表现。
 */
public class LoessBlock extends Block {

    /** 一次随机刻里崩解的概率；随机刻平均 68 秒来一次，四分之一就够显眼又不至于处处塌。 */
    private static final float COLLAPSE_CHANCE = 0.25F;

    public LoessBlock() {
        super(Block.Properties.of()
                .mapColor(MapColor.SAND)
                .strength(0.45F, 0.6F)
                .sound(SoundType.SAND)
                .requiresCorrectToolForDrops()
                .randomTicks());
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() >= COLLAPSE_CHANCE) return;
        if (!touchesWater(level, pos)) return;
        // 湿陷：粉砂骨架一进水就散，塌成一摊泥
        level.setBlockAndUpdate(pos, Blocks.MUD.defaultBlockState());
        level.playSound(null, pos, SoundEvents.MUD_BREAK, SoundSource.BLOCKS, 0.7F, 0.9F);
    }

    /** 四邻与上方有没有水；下方有水不算（水从底下来是渗，不是浸顶）。 */
    private static boolean touchesWater(Level level, BlockPos pos) {
        for (Direction dir : new Direction[]{Direction.UP, Direction.NORTH,
                Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockState near = level.getBlockState(pos.relative(dir));
            if (near.is(Blocks.WATER) || !near.getFluidState().isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
