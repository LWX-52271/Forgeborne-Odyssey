package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.HideFrameBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

/**
 * 绷皮架：生皮刮两下成刮过的皮、浸灰晾干后抹三遍油成软革、再缝成皮囊。
 *
 * <p>三步都写在 {@code HideFrameBlock#use} 的分支里（阶段机，不是配方），这里按同一条链摆出来。
 * 每一步的「几下」取方块实体里的常量，改数值页面会跟着变。
 */
public class HideFrameRecipeCategory extends AbstractProcessingRecipeCategory {

    public static final RecipeType<ProcessingRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "hide_frame_processing", ProcessingRecipe.class);

    public HideFrameRecipeCategory(IGuiHelper guiHelper) {
        super(guiHelper, new ItemStack(ModBlocks.HIDE_FRAME.get()),
                "jei.forgeborneodyssey.hide_frame_processing_category");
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
                // 生皮上架，拿刮刀刮两下
                new ProcessingRecipe(
                        List.of(Ingredient.of(ModItems.RAWHIDE.get())),
                        Ingredient.of(ModItems.SCRAPER.get()),
                        List.of(ProcessingRecipe.out(ModItems.SCRAPED_HIDE.get(), 1)),
                        HideFrameBlockEntity.SCRAPES_NEEDED,
                        "jei.forgeborneodyssey.processing.times",
                        "jei.forgeborneodyssey.hide_frame.mode.scrape",
                        "jei.forgeborneodyssey.hide_frame.hint.scrape",
                        null),
                // 浸灰 → 晾干 → 上架抹油，油是生脂肪或熬过的脂肪都行
                new ProcessingRecipe(
                        List.of(Ingredient.of(ModItems.DRIED_HIDE.get())),
                        Ingredient.of(ModItems.ANIMAL_FAT.get(), ModItems.RENDERED_FAT.get()),
                        List.of(ProcessingRecipe.out(ModItems.SOFT_LEATHER.get(), 1)),
                        HideFrameBlockEntity.OIL_RUBBINGS,
                        "jei.forgeborneodyssey.processing.times",
                        "jei.forgeborneodyssey.hide_frame.mode.oil",
                        "jei.forgeborneodyssey.hide_frame.hint.oil",
                        null),
                // 软革 + 骨针（筋线）缝成皮囊，最后抹桦树焦油封缝
                new ProcessingRecipe(
                        List.of(Ingredient.of(ModItems.SOFT_LEATHER.get()),
                                Ingredient.of(ModItems.SINEW_THREAD.get())),
                        Ingredient.of(ModItems.BONE_NEEDLE.get()),
                        List.of(ProcessingRecipe.out(ModItems.BELLOWS_BAG.get(), 1)),
                        HideFrameBlockEntity.STITCHES_NEEDED,
                        "jei.forgeborneodyssey.processing.times",
                        "jei.forgeborneodyssey.hide_frame.mode.stitch",
                        "jei.forgeborneodyssey.hide_frame.hint.stitch",
                        null));
    }
}
