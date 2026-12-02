package com.lwx.forgeborneodyssey.items;

import com.lwx.forgeborneodyssey.blocks.LoomBlockEntity;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 织机的物品形态。
 *
 * <p>方块只有一个 {@code loom}，物品按木头分成十件（橡木、云杉……诡异），
 * 立柱与横轴放下去是哪种木纹，手里就得是哪一件。物品名走
 * {@code item.forgeborneodyssey.loom_<wood>}，方块自己的名字仍走
 * {@code block.forgeborneodyssey.loom}。</p>
 *
 * <p>提示里点名草纤维：织机不吃木板，只把草纤维绷成经线再一纬一纬织，
 * 不写清楚玩家会拿着草捆愣在机器前。</p>
 */
public class LoomBlockItem extends BlockItem {

    private final String woodName;

    public LoomBlockItem(Block block, Properties properties, String woodName) {
        super(block, properties);
        this.woodName = woodName;
    }

    @Override
    public String getDescriptionId() {
        return "item.forgeborneodyssey.loom_" + woodName;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        Component fiber = new ItemStack(ModItems.GRASS_FIBER.get()).getHoverName();
        tooltip.add(Component.translatable("item.forgeborneodyssey.loom.tooltip",
            fiber, LoomBlockEntity.FIBER_PER_WEAVE, LoomBlockEntity.WEAVES_NEEDED));
    }
}
