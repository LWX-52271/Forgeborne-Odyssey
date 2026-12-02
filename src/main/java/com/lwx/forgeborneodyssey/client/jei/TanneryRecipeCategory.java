package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.TanneryVatBlock;
import com.lwx.forgeborneodyssey.blocks.TanneryVatBlockEntity;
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
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

/**
 * 制革槽页：树皮 + 干皮 → 鞣革。
 *
 * <p>以前鞣革是网格配方「干皮 + 刮刀 + 三把草木灰 + 一药水水」，草木灰当鞣剂其实是碱法，
 * 跟「拿树皮泡单宁液」不是一回事。这条改成槽里的工序后，配方页得把「四块树皮调一槽、
 * 一槽泡六张、两分钟熟」三件事一次说清，否则玩家会拿一块树皮来试。
 */
public class TanneryRecipeCategory implements IRecipeCategory<TanneryRecipe> {

    public static final RecipeType<TanneryRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "tannery", TanneryRecipe.class);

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

    public TanneryRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.TANNERY_VAT_ITEM.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.tannery_category");
    }

    @Override
    public RecipeType<TanneryRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, TanneryRecipe recipe, IFocusGroup focuses) {
        // 树皮写标签而不是单件桦树皮：以后加橡树皮不用改这一页
        builder.addSlot(RecipeIngredientRole.INPUT, INPUT_X + 1, INPUT_Y + 1)
                .addIngredients(Ingredient.of(TanneryVatBlock.TANNIN_BARK));
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                .addItemStack(recipe.product());
    }

    @Override
    public void draw(TanneryRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);
        JeiDrawHelper.drawSlot(guiGraphics, INPUT_X, INPUT_Y);
        JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y);
        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.tannery.bark",
                        String.valueOf(recipe.bark())).getString(),
                4, 6, JeiDrawHelper.TEXT_ACCENT);

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.tannery.bath",
                        String.valueOf(recipe.hidesPerBath())).getString(),
                5, HEIGHT - 26, JeiDrawHelper.TEXT_MUTED);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.tannery.ticks",
                        String.valueOf(recipe.ticks() / 20)).getString(),
                5, HEIGHT - 14, JeiDrawHelper.TEXT_MUTED);
    }

    /** 只有一道工序，数字全部读方块常量，别在页面上另抄一份。 */
    public static List<TanneryRecipe> buildRecipes() {
        return List.of(new TanneryRecipe(
                TanneryVatBlockEntity.BARK_PER_BATH,
                TanneryVatBlockEntity.HIDES_PER_BATH,
                TanneryVatBlockEntity.TAN_TICKS,
                new ItemStack(ModItems.TANNED_LEATHER.get())));
    }
}
