package com.lwx.forgeborneodyssey.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

/**
 * 挖松软地表时偶尔带上地表圆石块。
 *
 * <p>地表的圆石块本来就散落在地上，翻土翻出一两块也说得过去；更重要的是给「开局
 * 打石器」补一条稳定的来源——不然第一块石头的获取完全看地表散石的脸色。</p>
 *
 * <p>判据是 {@code #minecraft:dirt}（泥土、草方块、灰化土、缠根泥土、菌丝土、泥巴等），
 * 外加沙与砾石——现实里地表散石本来就多躺在砂砾层上，河滩、海边开局不该反而更难
 * 摸到第一块石头。排除耕地（{@code FarmBlock}）——那是玩家自己开垦的地，挖了只该掉土。</p>
 */
public class DirtCobbleLootModifier extends LootModifier {

    public static final Codec<DirtCobbleLootModifier> CODEC = RecordCodecBuilder.create(
            instance -> codecStart(instance).apply(instance, DirtCobbleLootModifier::new));

    /** 每块松软地表带出圆石块的概率（约 7 块出一块石头）。 */
    private static final float CHANCE = 0.15F;

    public DirtCobbleLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(@NotNull ObjectArrayList<ItemStack> generatedLoot,
                                                         @NotNull LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state == null || !isSoftGround(state) || state.getBlock() instanceof FarmBlock) {
            return generatedLoot;
        }
        // 被水浸着的地不算「松土」，不给。
        if (state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED)) {
            return generatedLoot;
        }
        if (context.getRandom().nextFloat() < CHANCE) {
            generatedLoot.add(new ItemStack(ModItems.SURFACE_COBBLESTONE_BLOCK_ITEM.get()));
        }
        return generatedLoot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    /** 松软地表：土类，以及沙、砾石（河滩/海滩那层）。 */
    private static boolean isSoftGround(BlockState state) {
        return state.is(BlockTags.DIRT)
                || state.is(Blocks.SAND)
                || state.is(Blocks.RED_SAND)
                || state.is(Blocks.GRAVEL);
    }
}
