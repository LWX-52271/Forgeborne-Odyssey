package com.lwx.forgeborneodyssey.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

/**
 * 树叶不再掉木棍。
 *
 * <p>原版树叶有 2% 概率直接掉一根成品木棍，等于白送「柄」。这里把它从树叶产出里
 * 摘掉，木棍只能由 {@code flexible_branch}（有韧性的树枝）用刀削出来——
 * 掉落侧由 {@link LeafBranchLootInjector} 补树枝，加工侧走
 * {@code tool_shapeless} 配方。</p>
 *
 * <p>只过滤 {@code #minecraft:leaves} 方块表里的 {@code minecraft:stick}，
 * 别的来源（箱子、掉落的木棍、其他方块）一概不动。</p>
 */
public class LeafStickRemovalModifier extends LootModifier {

    public static final Codec<LeafStickRemovalModifier> CODEC = RecordCodecBuilder.create(
            instance -> codecStart(instance).apply(instance, LeafStickRemovalModifier::new));

    public LeafStickRemovalModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(@NotNull ObjectArrayList<ItemStack> generatedLoot,
                                                         @NotNull LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state == null || !state.is(BlockTags.LEAVES)) {
            return generatedLoot;
        }
        generatedLoot.removeIf(stack -> stack.is(Items.STICK));
        return generatedLoot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
