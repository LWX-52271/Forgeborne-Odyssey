package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.RoastingPileBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;
import java.util.function.Predicate;

/**
 * 烘焙堆：硫化物矿石盖着柴火堆烧，逼出硫。翻够次数出精矿，顶上压住就还原成烧结矿团。
 *
 * <p>这一台没有配方 JSON，规则在 {@link RoastingPileBlockEntity#resolveRoasted} 里；
 * 页面按那三个判定方法自动生成物料组，以后往判定里加矿石，页面跟着变。
 */
public class RoastingPileRecipeCategory extends AbstractProcessingRecipeCategory {

    public static final RecipeType<ProcessingRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "roasting_pile_processing", ProcessingRecipe.class);

    public RoastingPileRecipeCategory(IGuiHelper guiHelper) {
        super(guiHelper, new ItemStack(ModBlocks.ROASTING_PILE.get()),
                "jei.forgeborneodyssey.roasting_pile_processing_category");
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
                // 铜硫化物（黄铜矿、斑铜矿、辉铜矿…）→ 铜精矿
                new ProcessingRecipe(
                        List.of(group(RoastingPileBlockEntity::isRoastableCopper),
                                Ingredient.of(ModItems.FIREWOOD.get())),
                        null,
                        List.of(ProcessingRecipe.out(ModItems.ROASTED_COPPER_CONCENTRATE.get(), 1)),
                        RoastingPileBlockEntity.MAX_TURNS,
                        "jei.forgeborneodyssey.processing.turns",
                        "jei.forgeborneodyssey.roasting_pile.mode.copper",
                        "jei.forgeborneodyssey.roasting_pile.hint",
                        null),
                // 方铅矿 → 铅精矿
                new ProcessingRecipe(
                        List.of(group(RoastingPileBlockEntity::isRoastableLead),
                                Ingredient.of(ModItems.FIREWOOD.get())),
                        null,
                        List.of(ProcessingRecipe.out(ModItems.ROASTED_LEAD_CONCENTRATE.get(), 1)),
                        RoastingPileBlockEntity.MAX_TURNS,
                        "jei.forgeborneodyssey.processing.turns",
                        "jei.forgeborneodyssey.roasting_pile.mode.lead",
                        "jei.forgeborneodyssey.roasting_pile.hint",
                        null),
                // 顶上压一块实心方块 → reducing，出烧结矿团（留给火法还原用）
                new ProcessingRecipe(
                        List.of(group(RoastingPileBlockEntity::isRoastable),
                                Ingredient.of(ModItems.FIREWOOD.get())),
                        null,
                        List.of(ProcessingRecipe.out(ModItems.SINTERED_ORE_CLUMP.get(), 1)),
                        RoastingPileBlockEntity.MAX_TURNS,
                        "jei.forgeborneodyssey.processing.turns",
                        "jei.forgeborneodyssey.roasting_pile.mode.reduced",
                        "jei.forgeborneodyssey.roasting_pile.hint.reduced",
                        null));
    }

    /** 直接用方块里的判定方法建物料组，避免页面和代码各抄一份清单。 */
    private static Ingredient group(Predicate<Item> test) {
        return Ingredient.of(BuiltInRegistries.ITEM.stream().filter(test).map(ItemStack::new));
    }
}
