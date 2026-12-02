package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.blocks.CastMoldBlockEntity;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 合范：两片陶范按中间的线合起来，型腔围成一整圈，内芯夹在两片之间。
 * <p>
 * 一副范在合成台里一次成形——两片外范、草拌泥、绑扎料，有銎的器连陶芯一起下锅。
 * 合好之后芯就取不出来了：它比合缝宽，两块外范合拢后根本没有进芯的口子。
 * <p>
 * 合好的一副才是挂到炉口去的东西：炉口只认整套，不再让人一片一片往上摆。
 * 芯由陶模刮削而来（只有斧这类有銎器要用），和范一起浇、一起碎。
 */
public class JoinedMoldItem extends Item {

    public JoinedMoldItem(Properties properties) {
        super(properties);
    }

    /**
     * 把合好的范放到地上：浇注要在范躺平、四周培土箍住的时候做，端着浇不稳。
     * 蹲下空手能把没浇的范收回去。
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        ItemStack stack = context.getItemInHand();
        BlockPos target = context.getClickedPos().relative(context.getClickedFace());
        if (!level.getBlockState(target).canBeReplaced()) return InteractionResult.PASS;
        if (!level.getBlockState(target.below()).isFaceSturdy(level, target.below(), net.minecraft.core.Direction.UP)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;

        level.setBlock(target, ModBlocks.CAST_MOLD.get().defaultBlockState(), 3);
        if (level.getBlockEntity(target) instanceof CastMoldBlockEntity mold) {
            mold.setFromItem(stack, level.getGameTime());
        }
        stack.shrink(1);
        level.playSound(null, target, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
        return InteractionResult.sidedSuccess(false);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component named = BronzeCasting.named(stack, "item.forgeborneodyssey.joined_mold.named");
        return named != null ? named : super.getName(stack);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.forgeborneodyssey.joined_mold.tooltip")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(MoldFormLine.describe(stack));
        // 范的温度：预热是单独一步，得让人看得见它现在多少度、凉到哪去了
        long now = level != null ? level.getGameTime() : 0L;
        float heat = BronzeCasting.getMoldHeat(stack, now);
        tooltip.add(Component.translatable("item.forgeborneodyssey.joined_mold.heat",
                        Component.literal(String.format("%.0f", heat)))
                .withStyle(heat >= 250.0F ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        String form = BronzeCasting.formOf(stack);
        if (form == null) return;
        if (!BronzeCasting.needsCore(form)) {
            tooltip.add(Component.translatable("item.forgeborneodyssey.joined_mold.solid")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        boolean coreSet = BronzeCasting.isCoreSet(stack);
        tooltip.add(Component.translatable(coreSet
                        ? "item.forgeborneodyssey.joined_mold.core_set"
                        : "item.forgeborneodyssey.joined_mold.core_missing")
                .withStyle(coreSet ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
        // 兜底：老存档里可能有没带芯的斧合范，进来先说明白
        if (!coreSet) {
            tooltip.add(Component.translatable("item.forgeborneodyssey.joined_mold.core_lost_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
