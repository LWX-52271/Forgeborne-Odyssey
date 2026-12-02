package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

/**
 * 焦油窑两种用法：塞桦树皮烧出焦油，或者塞木柴闷成木炭。两种都顺带出草木灰。
 *
 * <p>数量按窑里的阶段算（每块皮推一阶、木柴最多四块），所以「要几块」这一栏用块数，
 * 不用秒数——真正烧多久取决于封泥后玩家什么时候去开封。
 */
public class TarKilnRecipeCategory extends AbstractProcessingRecipeCategory {

    public static final RecipeType<ProcessingRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "tar_kiln_processing", ProcessingRecipe.class);

    public TarKilnRecipeCategory(IGuiHelper guiHelper) {
        super(guiHelper, new ItemStack(ModBlocks.TAR_KILN.get()),
                "jei.forgeborneodyssey.tar_kiln_processing_category");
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
        return List.of(
                // 焦油模式：桦树皮四块起烧，封泥后取焦油
                new ProcessingRecipe(
                        List.of(Ingredient.of(ModItems.BIRCH_BARK.get()),
                                Ingredient.of(ModItems.FIREWOOD.get())),
                        null,
                        List.of(ProcessingRecipe.out(ModItems.BIRCH_TAR.get(), 1),
                                ProcessingRecipe.out(ModItems.PLANT_ASH.get(), 1)),
                        4,
                        "jei.forgeborneodyssey.processing.pieces",
                        "jei.forgeborneodyssey.tar_kiln.mode.tar",
                        "jei.forgeborneodyssey.tar_kiln.hint.tar",
                        null),
                // 木炭模式：木柴闷烧，冷却后取炭（出炭量是木柴数的一半到全数）
                new ProcessingRecipe(
                        List.of(Ingredient.of(ModItems.FIREWOOD.get())),
                        null,
                        List.of(ProcessingRecipe.out(Items.CHARCOAL, 1),
                                ProcessingRecipe.out(ModItems.PLANT_ASH.get(), 1)),
                        4,
                        "jei.forgeborneodyssey.processing.pieces",
                        "jei.forgeborneodyssey.tar_kiln.mode.charcoal",
                        "jei.forgeborneodyssey.tar_kiln.hint.charcoal",
                        null));
    }
}
