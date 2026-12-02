package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.world.item.ItemStack;

/**
 * 陶轮的一条拉坯：轮上按几份范料、蹬轮提拉之后出来什么。
 *
 * <p>陶轮没有配方 JSON——器型是按泥量定死的（{@code PotteryWheelBlockEntity#productFor}），
 * 所以这里只做「份数 → 产物」这一层展示，规则由 {@code buildRecipes} 从同一份代码取。
 */
public record PotteryWheelRecipe(int clayUnits, ItemStack product) {
}
