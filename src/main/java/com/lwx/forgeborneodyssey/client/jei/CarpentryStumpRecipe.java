package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

/**
 * 木工墩的一条工序：墩上放什么、手上拿什么、要不要潜行、敲几下、出什么。
 *
 * <p>木工墩的加工也写死在代码里（{@code CarpentryStumpBlockEntity} + {@code CarpentryStumpBlock}），
 * 没有配方 JSON；用料用 {@link Ingredient}，这样「任意原木」「任意木板」在 JEI 里会自己轮换显示，
 * 不会像以前那样只露一件、看着像只认深色橡木。
 */
public record CarpentryStumpRecipe(Ingredient input, Ingredient tool, boolean sneak,
                                   List<Output> outputs, int chops, String modeKey) {

    /** 一个产物格：可以是整条 tag（木板跟原木同种），带数量。 */
    public record Output(Ingredient ingredient, int count) {
    }
}
