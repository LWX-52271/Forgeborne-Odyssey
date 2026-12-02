package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.world.item.ItemStack;

/**
 * 熔炼炉的一条「料 → 产物」。熔炼炉的配方不在数据包里，全写在
 * {@code SmeltingFurnaceBlockEntity} 的分支里，所以这里只能照着手写一份给 JEI 看。
 * 副产物（炼渣、铜粒）和辅料（木炭、熔剂）都可以是空的 ItemStack。
 */
public class SmeltingFurnaceRecipe {

    private final ItemStack input;
    private final ItemStack aux;
    private final ItemStack output;
    private final ItemStack byproduct;
    private final String noteKey;

    public SmeltingFurnaceRecipe(ItemStack input, ItemStack aux, ItemStack output, ItemStack byproduct,
                                 String noteKey) {
        this.input = input;
        this.aux = aux;
        this.output = output;
        this.byproduct = byproduct;
        this.noteKey = noteKey;
    }

    public ItemStack getInput() {
        return input;
    }

    public ItemStack getAux() {
        return aux;
    }

    public ItemStack getOutput() {
        return output;
    }

    public ItemStack getByproduct() {
        return byproduct;
    }

    public String getNoteKey() {
        return noteKey;
    }
}
