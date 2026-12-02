package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.XiaFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModFluids;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fluids.FluidStack;

import java.util.List;

/**
 * 下窑：把烘焙过的铜精矿投进埚、顶上填木炭鼓风，炼出铜水可以直接浇模。
 *
 * <p>一百来秒一炉，炉温压在 {@link XiaFurnaceBlockEntity#SMELT_TEMPERATURE} ℃ 以上才走熔炼；
 * 硫化物原料必须先过烘焙堆，这里只列已经精矿化的料。
 */
public class XiaFurnaceRecipeCategory extends AbstractProcessingRecipeCategory {

    public static final RecipeType<ProcessingRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "xia_furnace_processing", ProcessingRecipe.class);

    public XiaFurnaceRecipeCategory(IGuiHelper guiHelper) {
        super(guiHelper, new ItemStack(ModBlocks.XIA_FURNACE.get()),
                "jei.forgeborneodyssey.xia_furnace_processing_category");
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
                new ProcessingRecipe(
                        List.of(Ingredient.of(ModItems.ROASTED_COPPER_CONCENTRATE.get()),
                                Ingredient.of(Items.CHARCOAL)),
                        Ingredient.of(ModItems.GRAY_CRUCIBLE.get()),
                        List.of(),
                        XiaFurnaceBlockEntity.SMELT_TEMPERATURE,
                        "jei.forgeborneodyssey.processing.celsius",
                        "jei.forgeborneodyssey.xia_furnace.mode.smelt",
                        "jei.forgeborneodyssey.xia_furnace.hint",
                        new FluidStack(ModFluids.MOLTEN_COPPER.get(), MoltenMetal.INGOT_MB)));
    }
}
