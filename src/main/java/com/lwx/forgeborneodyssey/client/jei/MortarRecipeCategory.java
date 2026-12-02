package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.StoneMortarBlockEntity;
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

import java.util.ArrayList;
import java.util.List;

/**
 * 石臼页：谷子 + 杵 → 净谷与稻壳；草纤维两份 + 花 → 草药敷料。
 *
 * <p>这条页要解决的不是"配方是什么"，而是"面粉从哪儿来"——以前磨盘直接吃小麦，
 * 现在得先用臼舂成净谷再去磨。所以页脚一定写清"舂几下"与"舂完再去磨盘磨"。
 */
public class MortarRecipeCategory implements IRecipeCategory<MortarRecipe> {

    public static final RecipeType<MortarRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "mortar_pounding", MortarRecipe.class);

    private static final int WIDTH = 160;
    private static final int HEIGHT = 96;
    private static final int INPUT_X = 8;
    private static final int INPUT_Y = 14;
    private static final int INPUT_STEP = 20;
    private static final int OUTPUT_X = 96;
    private static final int OUTPUT_Y = 14;
    private static final int ARROW_X = 74;
    private static final int ARROW_Y = 17;
    private static final int ARROW_W = 18;

    private final IDrawable background;
    private final IDrawable icon;
    private final Component localizedName;

    public MortarRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.STONE_MORTAR_ITEM.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.mortar_category");
    }

    @Override
    public RecipeType<MortarRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, MortarRecipe recipe, IFocusGroup focuses) {
        for (int i = 0; i < recipe.inputs().size(); i++) {
            builder.addSlot(RecipeIngredientRole.INPUT,
                            INPUT_X + i * INPUT_STEP + 1, INPUT_Y + 1)
                    .addIngredients(recipe.inputs().get(i));
        }
        List<ItemStack> outputs = recipe.outputs();
        if (!outputs.isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                    .addItemStack(outputs.get(0));
        }
        if (outputs.size() > 1) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 21)
                    .addItemStack(outputs.get(1));
        }
    }

    @Override
    public void draw(MortarRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);
        for (int i = 0; i < recipe.inputs().size(); i++) {
            JeiDrawHelper.drawSlot(guiGraphics, INPUT_X + i * INPUT_STEP, INPUT_Y);
        }
        JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y);
        if (recipe.outputs().size() > 1) {
            JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y + 20);
        }
        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.mortar.pounds",
                        String.valueOf(recipe.pounds())).getString(),
                5, 6, JeiDrawHelper.TEXT_ACCENT);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.mortar.hint").getString(),
                5, HEIGHT - 26, JeiDrawHelper.TEXT_MUTED);
    }

    /** 捣活的条目直接由方块实体那张表生成，数字不在这里另抄一份。 */
    public static List<MortarRecipe> buildRecipes() {
        List<MortarRecipe> recipes = new ArrayList<>();
        for (StoneMortarBlockEntity.PoundJob job : StoneMortarBlockEntity.JOBS) {
            recipes.add(new MortarRecipe(job.inputs(), job.pounds(), job.outputs()));
        }
        return recipes;
    }
}
