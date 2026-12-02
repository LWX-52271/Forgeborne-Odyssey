package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.world.item.ItemStack;

/**
 * 制革槽的一页配方：四块树皮调一槽单宁液，一槽泡六张皮，泡熟一张出一张鞣革。
 *
 * @param bark         调一槽药液要几块树皮
 * @param hidesPerBath 一槽药液总共能泡几张皮
 * @param ticks        泡熟要多少刻
 * @param product      一张皮泡出来的东西
 */
public record TanneryRecipe(int bark, int hidesPerBath, int ticks, ItemStack product) {
}
