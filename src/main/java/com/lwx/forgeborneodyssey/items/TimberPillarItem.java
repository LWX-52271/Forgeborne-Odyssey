package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 细木柱。平时放下去就是一整格的柱子；右键下半砖时放「站在砖面上」的那种——
 * 半砖不动，上面那一格放整根柱子，它的模型底上自带一段伸进砖面空处的过渡段
 * （见 {@link com.lwx.forgeborneodyssey.blocks.TimberPillarOnSlabBlock}）。
 *
 * <p>为什么不直接往半砖顶上放：原版的放置只认「点的那一面往外交一格」，
 * 点半砖顶面就等于要求在半砖所在格放一整根柱子，格子里装不下（会变成把半砖顶掉、
 * 或者干脆放不进去）。真正要的是「砖上面那格的 0..8」，所以得手动指到 pos.above()。
 *
 * <p>真正的拦截点在 {@code BlockInteractionHandler#onRightClickBlock}——那条事件双端都会到、
 * 且早于原版放置；这里的 useOn 是同一套判定的第二道口（也是客户端那一侧的回应：
 * 返回 SUCCESS 以保证客户端不自己预测放一块，不然会闪一个幽灵方块）。
 *
 * <p>不谈潜行：蹲着右键半砖照样放这一截，想放整根柱子就点别的方块。
 * 柱子叠高也不用绕——点「半砖细木柱」柱头顶面时它已经不是半砖了，原版会正常往上放。
 */
public class TimberPillarItem extends BlockItem {

    public TimberPillarItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        BlockState clicked = level.getBlockState(pos);

        if (isSlabBase(level, pos, clicked) && postFits(level, pos)) {
            if (!level.isClientSide()) {
                placeOnSlab(level, pos, context.getPlayer(), context.getItemInHand());
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useOn(context);
    }

    /**
     * 这一块是不是「能往上站柱子」的半砖面。
     *
     * <p>认两种：①下半砖（原版半砖 + 本模组那些 extends SlabBlock 的岩石半砖）；
     * ②形状正好是「下半格整面」的方块（别的模组或草顶那类没继承 SlabBlock 的自定义半砖）。
     * 上半砖不认——砖占的是 8..16，顶上没地方站柱子。
     */
    public static boolean isSlabBase(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof SlabBlock) {
            return state.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
        }
        if (state.is(Blocks.SNOW)) {
            return false; // 雪层够厚时也是 0..8，别把它当砖面
        }
        VoxelShape shape = state.getShape(level, pos);
        if (shape.isEmpty()) {
            return false;
        }
        if (shape.min(Direction.Axis.Y) > 1.0E-4D) {
            return false;
        }
        if (Math.abs(shape.max(Direction.Axis.Y) - 0.5D) > 1.0E-4D) {
            return false;
        }
        return shape.min(Direction.Axis.X) < 1.0E-4D && shape.max(Direction.Axis.X) > 0.9999D
                && shape.min(Direction.Axis.Z) < 1.0E-4D && shape.max(Direction.Axis.Z) > 0.9999D;
    }

    /** 半砖上面那一格空着（或可替换）才放得下这一截柱子。 */
    public static boolean postFits(Level level, BlockPos slabPos) {
        BlockPos target = slabPos.above();
        if (level.isOutsideBuildHeight(target)) {
            return false;
        }
        return level.getBlockState(target).canBeReplaced();
    }

    /** 在上面的格子里放整根柱子（模型自带伸进砖面空处的那半截）；半砖原样留着。 */
    public static void placeOnSlab(Level level, BlockPos slabPos, Player player, ItemStack held) {
        BlockPos target = slabPos.above();
        level.setBlockAndUpdate(target, ModBlocks.TIMBER_PILLAR_ON_SLAB.get().defaultBlockState());
        level.playSound(player, target, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.9F, 1.0F);
        if (player == null || !player.getAbilities().instabuild) {
            held.shrink(1);
        }
    }
}
