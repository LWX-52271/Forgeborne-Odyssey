package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.PitFurnaceBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModFluids;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.MoltenMetal;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fluids.FluidStack;

import java.util.List;

/**
 * 坑炉：把氧化铜矿塞进埚、架柴鼓风，出来的不是物品而是埚里的铜水。
 *
 * <p>因为产物是流体，这一页的输出槽画的是 molten copper（{@link MoltenMetal#INGOT_MB} mB，
 * 一锭的量），真实数量取决于玩家往埚里放了几份料。硫化物不能直接进坑炉，得先去烘焙堆。
 */
public class PitFurnaceRecipeCategory extends AbstractProcessingRecipeCategory {

    public static final RecipeType<ProcessingRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "pit_furnace_processing", ProcessingRecipe.class);

    public PitFurnaceRecipeCategory(IGuiHelper guiHelper) {
        super(guiHelper, new ItemStack(ModBlocks.PIT_FURNACE.get()),
                "jei.forgeborneodyssey.pit_furnace_processing_category");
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
                        List.of(ores(), Ingredient.of(ModItems.FIREWOOD.get())),
                        Ingredient.of(ModItems.GRAY_CRUCIBLE.get()),
                        List.of(),
                        PitFurnaceBlockEntity.HOLD_MIN_COPPER,
                        "jei.forgeborneodyssey.processing.celsius",
                        "jei.forgeborneodyssey.pit_furnace.mode.melt",
                        "jei.forgeborneodyssey.pit_furnace.hint",
                        new FluidStack(ModFluids.MOLTEN_COPPER.get(), MoltenMetal.INGOT_MB)));
    }

    /** 能用坑炉的矿：直接问方块自己的判定，硫化物/硅质矿会被它挡掉。 */
    private static Ingredient ores() {
        return Ingredient.of(BuiltInRegistries.ITEM.stream()
                .filter(item -> PitFurnaceBlockEntity.acceptsOre(new ItemStack(item)))
                .map(ItemStack::new));
    }
}
