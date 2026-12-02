package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.entities.ThrownSurfaceCobblestone;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import javax.annotation.Nullable;
import java.util.List;

/**
 * 可投掷的地表圆石物品
 */
public class ThrowableSurfaceCobblestoneItem extends BlockItem {
    
    public ThrowableSurfaceCobblestoneItem(Block block) {
        super(block, new Properties().stacksTo(64).durability(3));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltipComponents, TooltipFlag isAdvanced) {
        super.appendHoverText(stack, level, tooltipComponents, isAdvanced);
        // 品级/重量/纯度已由全局 ItemTooltipEvent（OreQualityTooltipHandler）统一追加，避免双份。
        if (Screen.hasShiftDown()) {
            tooltipComponents.add(Component.translatable("block.forgeborneodyssey.surface_cobblestone_block.tooltip"));
        } else {
            tooltipComponents.add(Component.translatable("tooltip.forgeborneodyssey.shift_for_details"));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // 主手一块、副手也一块：右键开敲石面板（面板里选器物、确认，才真的开敲）
        if (hand == InteractionHand.MAIN_HAND) {
            ItemStack offhandStack = player.getOffhandItem();
            if (!offhandStack.isEmpty() && offhandStack.is(ModItems.SURFACE_COBBLESTONE_BLOCK_ITEM.get())) {
                if (level.isClientSide) {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> com.lwx.forgeborneodyssey.client.ClientKnapping::openPanel);
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
        }

        // 检查玩家是否对准了方块（使用 BlockHitResult）
        var hitResult = player.pick(5.0, 0.0F, false);
        
        // 如果对准了方块，允许放置（调用父类的 useOn 逻辑）
        if (hitResult instanceof BlockHitResult blockHitResult && 
            blockHitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            // 返回 PASS，让 Minecraft 继续处理放置逻辑
            return InteractionResultHolder.pass(stack);
        }
        
        // 如果没有对准方块，执行投掷
        if (!level.isClientSide) {
            // 创建投掷物实体
            ThrownSurfaceCobblestone thrown = new ThrownSurfaceCobblestone(level, player, stack);
            
            // 设置投掷位置和初始速度
            thrown.setPos(player.getX(), player.getY() + player.getEyeHeight(), player.getZ());
            
            // 根据玩家的视线方向投掷
            var lookAngle = player.getLookAngle();
            double speed = 1.5; // 投掷速度
            thrown.setDeltaMovement(
                lookAngle.x * speed,
                lookAngle.y * speed + 0.1, // 增加向上分量，提高抛物线
                lookAngle.z * speed
            );
            
            // 添加到世界
            level.addFreshEntity(thrown);
            
            // 播放声音
            level.playSound(null, player.getX(), player.getY(), player.getZ(), 
                SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1.0f, 1.0f);
            
            // 消耗物品
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.success(stack);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, (e) -> e.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
        return true;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stack.getDamageValue() > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F - (float) stack.getDamageValue() * 13.0F / (float) stack.getMaxDamage());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float f = Math.max(0.0F, (float) (stack.getMaxDamage() - stack.getDamageValue()) / (float) stack.getMaxDamage());
        return (int) (f * 100.0F) << 16 | (int) ((1.0F - f) * 100.0F) << 8;
    }
}