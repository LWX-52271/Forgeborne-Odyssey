package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.LoomBlockEntity;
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
 * 织机织造页：上满经架之后一纬一纬织出织草布。
 *
 * <p>织机的动作全在方块里、没有配方 JSON，所以这一页按 {@link LoomBlockEntity} 的常量
 * 拼出一条「草纤维 ×6 → 织草布 ×1」：这匹布只有织机织得出来，草甲三件都从它裁。
 * 十种木头的织机都算催化剂，点织机本身就能翻到。</p>
 */
public class LoomRecipeCategory implements IRecipeCategory<LoomRecipe> {

    public static final RecipeType<LoomRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "loom_weaving", LoomRecipe.class);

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

    public LoomRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.LOOM_ITEM.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.loom_category");
    }

    @Override
    public RecipeType<LoomRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, LoomRecipe recipe, IFocusGroup focuses) {
        // 一格六份就是上满经架：玩家照着往手上攒六份草纤维即可
        builder.addSlot(RecipeIngredientRole.INPUT, INPUT_X + 1, INPUT_Y + 1)
                .addItemStack(new ItemStack(ModItems.GRASS_FIBER.get(), recipe.fibers()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                .addItemStack(recipe.product());
    }

    @Override
    public void draw(LoomRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);
        JeiDrawHelper.drawSlot(guiGraphics, INPUT_X, INPUT_Y);
        JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y);
        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.loom.fibers",
                        String.valueOf(recipe.fibers()), String.valueOf(LoomBlockEntity.MAX_FIBER)).getString(),
                4, 6, JeiDrawHelper.TEXT_ACCENT);

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.loom.weaves",
                        String.valueOf(recipe.weaves())).getString(),
                5, HEIGHT - 26, JeiDrawHelper.TEXT_MUTED);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.loom.saves").getString(),
                5, HEIGHT - 14, JeiDrawHelper.TEXT_MUTED);
    }

    /** 与 {@code LoomBlockEntity} 用同一份常量，别在这里另抄数字。 */
    public static List<LoomRecipe> buildRecipes() {
        List<LoomRecipe> recipes = new ArrayList<>();
        recipes.add(new LoomRecipe(
                LoomBlockEntity.MAX_FIBER,
                LoomBlockEntity.WEAVES_NEEDED,
                new ItemStack(ModItems.STRAW_CLOTH.get())));
        return recipes;
    }
}
