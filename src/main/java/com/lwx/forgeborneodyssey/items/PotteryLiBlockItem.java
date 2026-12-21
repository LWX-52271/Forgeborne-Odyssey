package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.blocks.FirePitBlock;
import com.lwx.forgeborneodyssey.util.ActionBarGate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

/**
 * 陶鬲的物品形态：只能对着火塘右键架进去（由火塘方块接管），不能像普通方块一样摆在地上，
 * 也不能摆在火塘上方一格。这样就不会再出现「陶鬲摆在火塘上、看起来浮在空中」的旧用法。
 */
public class PotteryLiBlockItem extends BlockItem {
    public PotteryLiBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof FirePitBlock) {
            // BlockItem.useOn 会先调火塘的 use()，架陶鬲走火塘那边的处理；若那里没消费（理论上不会），也绝不退回原版「放方块」
            return super.useOn(context);
        }
        Player player = context.getPlayer();
        if (player != null && !context.getLevel().isClientSide) {
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.firepit.li_use_on_firepit"));
        }
        return InteractionResult.FAIL;
    }
}
