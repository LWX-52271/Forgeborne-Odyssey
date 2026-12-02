package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

/**
 * 石臼页的一道活：逐件列出用料 + 要舂几下 + 出什么。
 *
 * <p>用 {@link Ingredient} 而不是 ItemStack，是因为捣药里有「任意小花」这一条；
 * 逐件列出（两件草纤维就是两条 Ingredient）则让 JEI 直接把三个输入槽填满，
 * 玩家一眼看出"两纤维一花"，不必猜数量。
 */
public record MortarRecipe(List<Ingredient> inputs, int pounds, List<ItemStack> outputs) {
}
