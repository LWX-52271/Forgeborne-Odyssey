package com.lwx.forgeborneodyssey.client.jei;

import java.util.List;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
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

/** 合成台合范：两片陶范 + 草拌泥 + 绑扎料，有銎的再加一根陶芯。 */
public class MoldAssemblyRecipeCategory implements IRecipeCategory<MoldAssemblyRecipe> {

    public static final RecipeType<MoldAssemblyRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "mold_assembly", MoldAssemblyRecipe.class);

    private static final int WIDTH = 176;
    private static final int HEIGHT = 66;

    /** 两片陶范 + 草拌泥 + 绑扎料（+ 有銎器的陶芯）：3 列 2 行摆得下。 */
    private static final int[] INPUT_X = { 8, 28, 48, 8, 28 };
    private static final int[] INPUT_Y = { 10, 10, 10, 30, 30 };
    private static final int OUTPUT_X = 128;
    private static final int OUTPUT_Y = 20;
    private static final int ARROW_X = 78;
    private static final int ARROW_Y = 20;
    private static final int ARROW_W = 40;

    private final IDrawable background;
    private final IDrawable icon;
    private final Component localizedName;

    public MoldAssemblyRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.JOINED_MOLD.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.mold_assembly");
    }

    @Override
    public RecipeType<MoldAssemblyRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, MoldAssemblyRecipe recipe, IFocusGroup focuses) {
        List<ItemStack> inputs = recipe.getInputs();
        for (int i = 0; i < inputs.size() && i < INPUT_X.length; i++) {
            builder.addSlot(RecipeIngredientRole.INPUT, INPUT_X[i] + 1, INPUT_Y[i] + 1)
                    .addItemStack(inputs.get(i));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                .addItemStack(recipe.getOutput());
    }

    @Override
    public void draw(MoldAssemblyRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);

        int slots = Math.min(recipe.getInputs().size(), INPUT_X.length);
        for (int i = 0; i < slots; i++) {
            JeiDrawHelper.drawSlot(guiGraphics, INPUT_X[i], INPUT_Y[i]);
        }
        JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y);
        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);

        var font = net.minecraft.client.Minecraft.getInstance().font;
        String hintKey = recipe.isWithCore()
                ? "jei.forgeborneodyssey.mold_assembly.core"
                : "jei.forgeborneodyssey.mold_assembly.hint";
        guiGraphics.drawString(font, Component.translatable(hintKey).getString(), 4, 2,
                JeiDrawHelper.TEXT_ACCENT, false);
        guiGraphics.drawString(font, Component.translatable("jei.forgeborneodyssey.mold_assembly.crafting_table").getString(),
                OUTPUT_X - 12, 46, JeiDrawHelper.TEXT_MUTED, false);
    }
}
