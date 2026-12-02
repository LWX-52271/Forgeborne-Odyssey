package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.world.item.ItemStack;

/** JEI「母模与范」一页：某一型器物对应的陶模、两片外范、合范、陶芯长什么样。 */
public class MoldVarietyRecipe {

    private final ItemStack master;
    private final ItemStack halfA;
    private final ItemStack halfB;
    private final ItemStack joined;
    private final ItemStack core;

    public MoldVarietyRecipe(ItemStack master, ItemStack halfA, ItemStack halfB, ItemStack joined, ItemStack core) {
        this.master = master;
        this.halfA = halfA;
        this.halfB = halfB;
        this.joined = joined;
        this.core = core;
    }

    public ItemStack getMaster() {
        return master;
    }

    public ItemStack getHalfA() {
        return halfA;
    }

    public ItemStack getHalfB() {
        return halfB;
    }

    public ItemStack getJoined() {
        return joined;
    }

    /** 实心件没有芯，这里会是空栈。 */
    public ItemStack getCore() {
        return core;
    }
}
