package com.lwx.forgeborneodyssey.client.jei;

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 「多步加工台」的通用一条记录：几个用料、一个工具、出什么、要几下/几秒。
 *
 * <p>浸灰池、绷皮架这类台子的规则写死在方块代码里（没有配方 JSON），每台只有几条主线工序，
 * 用它当记录类型就够，不必每台各写一个 record。
 */
public record ProcessingRecipe(
        List<Ingredient> inputs,
        @Nullable Ingredient tool,
        List<Output> outputs,
        int steps,
        String stepsKey,
        String modeKey,
        String hintKey,
        @Nullable FluidStack fluidOutput) {

    public record Output(Ingredient ingredient, int count) {
    }

    public static Output out(Ingredient ingredient, int count) {
        return new Output(ingredient, count);
    }

    public static Output out(net.minecraft.world.item.Item item, int count) {
        return new Output(Ingredient.of(item), count);
    }

    /**
     * 坑炉、下窑这类「产物是埚里的铜水」的台子：物品产物留空，输出槽画液体。
     */
    public static ProcessingRecipe molten(List<Ingredient> inputs, @Nullable Ingredient tool, FluidStack fluid,
                                          int steps, String stepsKey, String modeKey, String hintKey) {
        return new ProcessingRecipe(inputs, tool, List.of(), steps, stepsKey, modeKey, hintKey, fluid);
    }
}
