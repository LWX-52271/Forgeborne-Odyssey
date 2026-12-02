package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlockEntity;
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
 * 陶轮拉坯页：几份范料能拉出什么。
 *
 * <p>以前陶轮在 JEI 里既没有配方页、也没有用途说明，玩家拿着范料右键陶轮，先被捏制面板截走，
 * 根本没机会知道「泥是可以按到这口轮子上的」。这一页把 1/2/4/5 份各自拉成什么摆出来，
 * 点陶轮本身（十种木头都算催化剂）就能翻到。
 */
public class PotteryWheelRecipeCategory implements IRecipeCategory<PotteryWheelRecipe> {

    public static final RecipeType<PotteryWheelRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "pottery_wheel_forming", PotteryWheelRecipe.class);

    private static final int WIDTH = 150;
    private static final int HEIGHT = 96;
    private static final int INPUT_X = 10;
    private static final int INPUT_Y = 20;
    private static final int OUTPUT_X = 68;
    private static final int OUTPUT_Y = 20;
    private static final int ARROW_X = 36;
    private static final int ARROW_Y = 23;
    private static final int ARROW_W = 22;

    private final IDrawable background;
    private final IDrawable icon;
    private final Component localizedName;

    public PotteryWheelRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.POTTERY_WHEEL_ITEM.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.pottery_wheel_category");
    }

    @Override
    public RecipeType<PotteryWheelRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, PotteryWheelRecipe recipe, IFocusGroup focuses) {
        // 泥的份数直接画在角标上：一格五份，就是按上去五下
        builder.addSlot(RecipeIngredientRole.INPUT, INPUT_X + 1, INPUT_Y + 1)
                .addItemStack(new ItemStack(ModItems.MOLD_CLAY.get(), recipe.clayUnits()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                .addItemStack(recipe.product());
    }

    @Override
    public void draw(PotteryWheelRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);
        JeiDrawHelper.drawSlot(guiGraphics, INPUT_X, INPUT_Y);
        JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y);
        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.pottery_wheel.units",
                        String.valueOf(recipe.clayUnits())).getString(),
                4, 6, JeiDrawHelper.TEXT_ACCENT);

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.pottery_wheel.pulls",
                        String.valueOf(PotteryWheelBlockEntity.PULLS_NEEDED)).getString(),
                5, HEIGHT - 26, JeiDrawHelper.TEXT_MUTED);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.pottery_wheel.bad_amount").getString(),
                5, HEIGHT - 14, JeiDrawHelper.TEXT_MUTED);
    }

    /** 陶轮的器型表：与 {@code PotteryWheelBlockEntity#productFor} 用同一份规则，不另抄一张表。 */
    public static List<PotteryWheelRecipe> buildRecipes() {
        List<PotteryWheelRecipe> recipes = new ArrayList<>();
        for (int units = 1; units <= PotteryWheelBlockEntity.MAX_CLAY; units++) {
            ItemStack product = PotteryWheelBlockEntity.productFor(units);
            if (product.isEmpty()) {
                // 三份拉不出规整器型，不硬造一条配方；页脚有提示
                continue;
            }
            recipes.add(new PotteryWheelRecipe(units, product));
        }
        return recipes;
    }
}
