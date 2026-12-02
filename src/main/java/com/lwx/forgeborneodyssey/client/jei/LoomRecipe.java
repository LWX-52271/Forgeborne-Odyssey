package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.world.item.ItemStack;

/**
 * 织机的一条织造：上经几份草纤维、织几纬之后落下什么。
 *
 * <p>织机没有配方 JSON——份数与纬数都写在 {@code LoomBlockEntity} 里，这一层只做展示，
 * 规则由 {@code LoomRecipeCategory#buildRecipes} 从同一份常量取，改数时不会与方块脱节。</p>
 */
public record LoomRecipe(int fibers, int weaves, ItemStack product) {
}
