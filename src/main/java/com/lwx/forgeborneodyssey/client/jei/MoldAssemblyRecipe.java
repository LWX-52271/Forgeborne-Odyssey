package com.lwx.forgeborneodyssey.client.jei;

import java.util.List;

import net.minecraft.world.item.ItemStack;

/** JEI 里展示的"合成台合范"一条：几个输入 → 一件合范。 */
public class MoldAssemblyRecipe {

    private final List<ItemStack> inputs;
    private final ItemStack output;
    private final boolean withCore;

    public MoldAssemblyRecipe(List<ItemStack> inputs, ItemStack output, boolean withCore) {
        this.inputs = inputs;
        this.output = output;
        this.withCore = withCore;
    }

    public List<ItemStack> getInputs() {
        return inputs;
    }

    public ItemStack getOutput() {
        return output;
    }

    /** 这一条是不是"再加一根陶芯"的那一步。 */
    public boolean isWithCore() {
        return withCore;
    }
}
