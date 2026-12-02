package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * 熔炼炉：一道料两个入口（料 + 木炭/熔剂），右边出主产物和副产物，底下一行写火候与门槛。
 */
public class SmeltingFurnaceRecipeCategory implements IRecipeCategory<SmeltingFurnaceRecipe> {

    public static final RecipeType<SmeltingFurnaceRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "smelting_furnace", SmeltingFurnaceRecipe.class);

    private static final int WIDTH = 152;
    private static final int HEIGHT = 84;

    private static final int INPUT_X = 10;
    private static final int INPUT_Y = 8;
    private static final int AUX_X = 10;
    private static final int AUX_Y = 38;
    private static final int OUTPUT_X = 112;
    private static final int OUTPUT_Y = 8;
    private static final int BYPRODUCT_X = 112;
    private static final int BYPRODUCT_Y = 38;
    private static final int ARROW_X = 44;
    private static final int ARROW_Y = 24;
    private static final int ARROW_W = 36;

    private final IDrawable background;
    private final IDrawable icon;
    private final Component localizedName;

    public SmeltingFurnaceRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModBlocks.SMELTING_FURNACE.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.smelting_furnace");
    }

    @Override
    public RecipeType<SmeltingFurnaceRecipe> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return localizedName;
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, SmeltingFurnaceRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, INPUT_X + 1, INPUT_Y + 1)
                .addItemStack(recipe.getInput());
        if (!recipe.getAux().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.INPUT, AUX_X + 1, AUX_Y + 1)
                    .addItemStack(recipe.getAux());
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                .addItemStack(recipe.getOutput());
        if (!recipe.getByproduct().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, BYPRODUCT_X + 1, BYPRODUCT_Y + 1)
                    .addItemStack(recipe.getByproduct());
        }
    }

    @Override
    public void draw(SmeltingFurnaceRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);

        JeiDrawHelper.drawSlot(guiGraphics, INPUT_X, INPUT_Y);
        JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y);
        if (!recipe.getAux().isEmpty()) {
            JeiDrawHelper.drawSlot(guiGraphics, AUX_X, AUX_Y);
            JeiDrawHelper.drawSlotLabel(guiGraphics,
                    Component.translatable("jei.forgeborneodyssey.smelting_furnace.aux").getString(),
                    AUX_X, AUX_Y);
        }
        if (!recipe.getByproduct().isEmpty()) {
            JeiDrawHelper.drawSlot(guiGraphics, BYPRODUCT_X, BYPRODUCT_Y);
            JeiDrawHelper.drawSlotLabel(guiGraphics,
                    Component.translatable("jei.forgeborneodyssey.smelting_furnace.byproduct").getString(),
                    BYPRODUCT_X, BYPRODUCT_Y);
        }

        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);

        Component note = Component.translatable(recipe.getNoteKey());
        JeiDrawHelper.drawText(guiGraphics, note.getString(), 6, 63, JeiDrawHelper.TEXT_ACCENT);
    }
}
