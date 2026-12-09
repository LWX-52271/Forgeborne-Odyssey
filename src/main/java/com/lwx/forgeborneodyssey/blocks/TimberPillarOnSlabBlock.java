package com.lwx.forgeborneodyssey.blocks;

import com.lwx.forgeborneodyssey.items.TimberPillarItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 细木柱（半砖上）：拿细木柱右键一块下半砖时，半砖不动，柱子放进**上面那一格**。
 *
 * <p>这一格里的柱体是**满 16 高**的（跟普通细木柱一样高），另有一段 8 像素的过渡段从自身底面
 * 往下伸进半砖那一格的上半空处（模型元素 y = −8..0）。两段拼起来就是从砖面（y=8）开始
 * 一根连续不断的柱子，往上再叠普通细木柱也接得上。
 *
 * <p>为什么过渡段写在模型里、而不是挂个方块实体用渲染器画：①渲染器只能挂在方块实体上，
 * 半砖那格没有方块实体，要挂就得把那格换掉——那半砖就不再是真半砖，明暗、接缝全都会跟旁边对不上
 * （这就是之前那版的病）；②模型元素允许超出 0..16，超出的部分照样进区块网格，
 * 光照、遮挡、剔除都和同一格里的其它几何一条路，不会单独跑偏。
 *
 * <p>碰撞箱只算本格那 16 高（{@link #POST}）：伸下去那 8 像素在下一格里，而原版的碰撞查询
 * 只问与实体相交的那些方块位置，跨格的包围盒会漏掉，所以不把它算进碰撞。
 *
 * <p>支撑用 {@link #canSurvive} 卡住，半砖被换成别的方块时柱子自己破掉并掉落。
 */
public class TimberPillarOnSlabBlock extends Block {

    /** 柱子本体：六像素见方，占满这一格的 0..16（往下伸的半截不在碰撞箱里）。 */
    public static final VoxelShape POST = Block.box(5.0D, 0.0D, 5.0D, 11.0D, 16.0D, 11.0D);

    public TimberPillarOnSlabBlock() {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.0F, 3.0F)
                .sound(SoundType.WOOD)
                .noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return POST;
    }

    /** 底下那一格必须还是能站柱子的半砖面（下半砖）。 */
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return TimberPillarItem.isSlabBase(level, below, level.getBlockState(below));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && !this.canSurvive(state, level, pos)) {
            // updateShape 拿到的是 LevelAccessor；只有服务端真正的世界才掉东西。
            if (level instanceof ServerLevel serverLevel) {
                Block.dropResources(state, serverLevel, pos);
            }
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }
}
