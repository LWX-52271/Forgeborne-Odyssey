package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 磨石的一条工序：砧上放什么、手上拿什么、磨几下、出什么。
 *
 * <p>磨石没有配方 JSON（都写死在 {@code GrindstoneBlockEntity#outputFor} 里），
 * 所以 JEI 这边按同一份规则手搓成条目——改那边的时候记得一起改这里。
 */
public record GrindstoneRecipe(ItemStack input, ItemStack tool, List<ItemStack> outputs, int strokes) {
}
