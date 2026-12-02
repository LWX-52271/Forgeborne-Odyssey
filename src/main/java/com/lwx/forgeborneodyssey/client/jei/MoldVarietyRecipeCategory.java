package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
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
 * 母模与范一览：同一件器物在铸造链上会经过的四种东西——陶模、两片外范、合范、陶芯。
 * <p>
 * 这几样都是同一件物品靠 NBT 记型式，物品栏里只显示一个裸图标，所以以前在 JEI 里翻不到
 * "斧的范长什么样"。这一页按型式排开，每种型式一条。
 */
public class MoldVarietyRecipeCategory implements IRecipeCategory<MoldVarietyRecipe> {

    public static final RecipeType<MoldVarietyRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "mold_variety", MoldVarietyRecipe.class);

    private static final int WIDTH = 186;
    private static final int HEIGHT = 64;

    private static final int Y = 26;
    private static final int[] X = { 8, 44, 76, 108, 140 };

    private final IDrawable background;
    private final IDrawable icon;
    private final Component localizedName;

    public MoldVarietyRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.FIRED_MOLD.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.mold_variety");
    }

    @Override
    public RecipeType<MoldVarietyRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, MoldVarietyRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, X[0] + 1, Y + 1).addItemStack(recipe.getMaster());
        builder.addSlot(RecipeIngredientRole.INPUT, X[1] + 1, Y + 1).addItemStack(recipe.getHalfA());
        builder.addSlot(RecipeIngredientRole.INPUT, X[2] + 1, Y + 1).addItemStack(recipe.getHalfB());
        builder.addSlot(RecipeIngredientRole.OUTPUT, X[3] + 1, Y + 1).addItemStack(recipe.getJoined());
        if (!recipe.getCore().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.INPUT, X[4] + 1, Y + 1).addItemStack(recipe.getCore());
        }
    }

    @Override
    public void draw(MoldVarietyRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);

        int slots = recipe.getCore().isEmpty() ? 4 : 5;
        for (int i = 0; i < slots; i++) {
            JeiDrawHelper.drawSlot(guiGraphics, X[i], Y);
        }
        // 外范两片之间画个小加号，表示"两半合成一副"
        var font = net.minecraft.client.Minecraft.getInstance().font;
        guiGraphics.drawString(font, "+", X[2] - 8, Y + 5, JeiDrawHelper.TEXT_MUTED, false);

        JeiDrawHelper.drawSlotLabel(guiGraphics, label("master"), X[0], Y);
        JeiDrawHelper.drawSlotLabel(guiGraphics, label("halves"), X[1], Y);
        JeiDrawHelper.drawSlotLabel(guiGraphics, label("joined"), X[3], Y);
        if (slots == 5) {
            JeiDrawHelper.drawSlotLabel(guiGraphics, label("core"), X[4], Y);
        }

        String form = BronzeCasting.formOf(recipe.getJoined());
        if (form != null) {
            guiGraphics.drawString(font,
                    Component.translatable(BronzeCasting.nameKey(form)).getString(),
                    X[0] + 1, 6, JeiDrawHelper.TEXT_ACCENT, false);
        }
    }

    private static String label(String key) {
        return Component.translatable("jei.forgeborneodyssey.mold_variety." + key).getString();
    }
}
