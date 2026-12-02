package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.LimePitBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

/**
 * 浸灰池：池水 + 生石灰 = 石灰水，把刮过的皮丢进去泡一小时出浸灰皮。
 *
 * <p>泡够没泡够只有池子自己知道，玩家以前只能靠 JEI 那段说明去猜；至少「放什么、出什么、多久」
 * 现在能在配方页里直接看到。注水这一步没有物品产出，放在页面提示里。
 */
public class LimePitRecipeCategory extends AbstractProcessingRecipeCategory {

    public static final RecipeType<ProcessingRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "lime_pit_processing", ProcessingRecipe.class);

    public LimePitRecipeCategory(IGuiHelper guiHelper) {
        super(guiHelper, new ItemStack(ModBlocks.LIME_PIT.get()),
                "jei.forgeborneodyssey.lime_pit_processing_category");
    }

    @Override
    public RecipeType<ProcessingRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public List<ProcessingRecipe> buildRecipes() {
        return recipes();
    }

    public static List<ProcessingRecipe> recipes() {
        return List.of(new ProcessingRecipe(
                List.of(Ingredient.of(ModItems.SCRAPED_HIDE.get())),
                Ingredient.of(ModItems.QUICKLIME.get()),
                List.of(ProcessingRecipe.out(ModItems.LIMED_HIDE.get(), 1)),
                LimePitBlockEntity.SOAK_TICKS / 20,
                "jei.forgeborneodyssey.processing.seconds",
                "jei.forgeborneodyssey.lime_pit.mode.soak",
                "jei.forgeborneodyssey.lime_pit.hint",
                null));
    }
}
