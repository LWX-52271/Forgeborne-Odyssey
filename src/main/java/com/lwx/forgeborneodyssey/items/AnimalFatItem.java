package com.lwx.forgeborneodyssey.items;

import net.minecraft.world.food.FoodProperties;

/**
 * 动物脂。生脂可以吃，但几乎是纯能量、饱食度低（3，同生肉），
 * 真正顶饿的是火塘熬出来的脂油。顺便还能揉进皮子里软化生皮。
 */
public class AnimalFatItem extends TooltipItem {

    public AnimalFatItem() {
        super(new Properties().stacksTo(64).food(
                        new FoodProperties.Builder().nutrition(3).saturationMod(0.3F).build()),
                "item.forgeborneodyssey.animal_fat.tooltip");
    }
}
