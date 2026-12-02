package com.lwx.forgeborneodyssey.client.jei;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.List;

/**
 * 多步加工台（浸灰池、绷皮架…）共用的页面骨架：左边最多两格用料 + 一格工具，箭头，右边产物。
 *
 * <p>这些台的工序写在方块代码里、没有配方 JSON，页面只是把同一份规则画出来，
 * 所以子类只需要给标题、图标、{@code RECIPE_TYPE} 和 {@link #buildRecipes()}。
 */
public abstract class AbstractProcessingRecipeCategory implements IRecipeCategory<ProcessingRecipe> {

    private static final int WIDTH = 168;
    private static final int HEIGHT = 100;
    private static final int FIRST_INPUT_X = 10;
    private static final int FIRST_INPUT_Y = 20;
    private static final int SECOND_INPUT_X = 32;
    private static final int SECOND_INPUT_Y = 20;
    private static final int TOOL_X = 10;
    private static final int TOOL_Y = 52;
    private static final int ARROW_X = 58;
    private static final int ARROW_Y = 23;
    private static final int ARROW_W = 22;
    private static final int OUTPUT_X = 86;
    private static final int OUTPUT_Y = 20;

    private final IDrawable background;
    private final IDrawable icon;
    private final Component localizedName;

    protected AbstractProcessingRecipeCategory(IGuiHelper guiHelper, ItemStack iconStack, String titleKey) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK, iconStack);
        this.localizedName = Component.translatable(titleKey);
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

    public abstract List<ProcessingRecipe> buildRecipes();

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ProcessingRecipe recipe, IFocusGroup focuses) {
        List<Ingredient> inputs = recipe.inputs();
        if (!inputs.isEmpty()) {
            builder.addSlot(RecipeIngredientRole.INPUT, FIRST_INPUT_X + 1, FIRST_INPUT_Y + 1)
                    .addIngredients(inputs.get(0));
        }
        if (inputs.size() > 1) {
            builder.addSlot(RecipeIngredientRole.INPUT, SECOND_INPUT_X + 1, SECOND_INPUT_Y + 1)
                    .addIngredients(inputs.get(1));
        }
        if (recipe.tool() != null) {
            builder.addSlot(RecipeIngredientRole.CATALYST, TOOL_X + 1, TOOL_Y + 1)
                    .addIngredients(recipe.tool());
        }
        if (recipe.fluidOutput() != null) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                    .addFluidStack(recipe.fluidOutput().getFluid(), recipe.fluidOutput().getAmount());
        }
        for (int i = 0; i < Math.min(recipe.outputs().size(), 2); i++) {
            ProcessingRecipe.Output output = recipe.outputs().get(i);
            IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.OUTPUT,
                    OUTPUT_X + i * 22 + 1, OUTPUT_Y + 1);
            addCountedIngredient(slot, output.ingredient(), output.count());
        }
    }

    /** JEI 只按 ItemStack 上的数量画角标，{@link Ingredient} 本身不带数量。 */
    protected static void addCountedIngredient(IRecipeSlotBuilder slot, Ingredient ingredient, int count) {
        if (count <= 1) {
            slot.addIngredients(ingredient);
            return;
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack candidate : ingredient.getItems()) {
            ItemStack copy = candidate.copy();
            copy.setCount(Math.min(count, copy.getMaxStackSize()));
            stacks.add(copy);
        }
        slot.addItemStacks(stacks);
    }

    @Override
    public void draw(ProcessingRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);
        JeiDrawHelper.drawSlot(guiGraphics, FIRST_INPUT_X, FIRST_INPUT_Y);
        if (recipe.inputs().size() > 1) {
            JeiDrawHelper.drawSlot(guiGraphics, SECOND_INPUT_X, SECOND_INPUT_Y);
        }
        if (recipe.tool() != null) {
            JeiDrawHelper.drawSlot(guiGraphics, TOOL_X, TOOL_Y);
            JeiDrawHelper.drawText(guiGraphics,
                    Component.translatable("jei.forgeborneodyssey.processing.tool").getString(),
                    32, 56, JeiDrawHelper.TEXT_MUTED);
        }
        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);
        if (recipe.fluidOutput() != null) {
            JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y);
        }
        for (int i = 0; i < Math.min(recipe.outputs().size(), 2); i++) {
            JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X + i * 22, OUTPUT_Y);
        }

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable(recipe.modeKey()).getString(), 5, 6, JeiDrawHelper.TEXT_ACCENT);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable(recipe.stepsKey(), String.valueOf(recipe.steps())).getString(),
                OUTPUT_X, OUTPUT_Y + 24, JeiDrawHelper.TEXT_MUTED);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable(recipe.hintKey()).getString(), 5, HEIGHT - 12,
                JeiDrawHelper.TEXT_WARN);
    }
}
