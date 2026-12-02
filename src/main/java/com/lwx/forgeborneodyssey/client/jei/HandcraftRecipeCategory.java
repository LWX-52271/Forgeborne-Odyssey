package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.recipe.HandcraftRecipe;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 徒手活计（按 V 打开的面板）在 JEI 里的分类。
 *
 * <p>配方来自数据包（forgeborneodyssey:handcraft），所以内容直接从配方管理器取，
 * 不在客户端手拼列表。用料里的 count 是「一共要几件」，tag 用料显示成「任意原木」这类
 * 泛称由 HandcraftScreen 负责，这里只把数量画在格子上。</p>
 */
public class HandcraftRecipeCategory implements IRecipeCategory<HandcraftRecipe> {

    public static final RecipeType<HandcraftRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "handcraft", HandcraftRecipe.class);

    private static final int WIDTH = 168;
    private static final int HEIGHT = 104;

    /** 最多 4 条用料，2×2 摆开（当前配方里最多就是 4 条）。 */
    private static final int[][] INPUT_POSITIONS = {
            {10, 18},
            {32, 18},
            {10, 40},
            {32, 40}
    };

    private static final int ARROW_X = 58;
    private static final int ARROW_Y = 28;
    private static final int ARROW_W = 22;
    private static final int OUTPUT_X = 84;
    private static final int OUTPUT_Y = 24;
    private static final int TOOL_X = 10;
    private static final int TOOL_Y = 66;

    private final IDrawable background;
    private final IDrawable icon;
    private final Component localizedName;

    public HandcraftRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.FIBER_ROPE.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.handcraft");
    }

    @Override
    public RecipeType<HandcraftRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, HandcraftRecipe recipe, IFocusGroup focuses) {
        List<HandcraftRecipe.Requirement> requirements = recipe.getRequirements();
        for (int i = 0; i < Math.min(requirements.size(), INPUT_POSITIONS.length); i++) {
            IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.INPUT,
                    INPUT_POSITIONS[i][0] + 1, INPUT_POSITIONS[i][1] + 1);
            addCountedIngredient(slot, requirements.get(i));
        }

        Ingredient tool = recipe.getTool();
        if (tool != null && !tool.isEmpty()) {
            // 工具不消耗，用 CATALYST 角色，免得被当成「会少掉的材料」
            builder.addSlot(RecipeIngredientRole.CATALYST, TOOL_X + 1, TOOL_Y + 1)
                    .addIngredients(tool);
        }

        ItemStack result = recipe.getResult();
        if (!result.isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                    .addItemStack(result);
        }
    }

    /**
     * 把「要几件」画进格子：JEI 只按 ItemStack 的数量画角标，
     * 所以把每种可能的料复制一份、改数量再塞进去。
     */
    private static void addCountedIngredient(IRecipeSlotBuilder slot, HandcraftRecipe.Requirement requirement) {
        int count = Math.max(1, requirement.count());
        if (count == 1) {
            slot.addIngredients(requirement.ingredient());
            return;
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack stack : requirement.ingredient().getItems()) {
            ItemStack shown = stack.copy();
            shown.setCount(Math.min(count, Math.max(1, shown.getMaxStackSize())));
            stacks.add(shown);
        }
        slot.addItemStacks(stacks);
    }

    @Override
    public void draw(HandcraftRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);

        List<HandcraftRecipe.Requirement> requirements = recipe.getRequirements();
        for (int i = 0; i < Math.min(requirements.size(), INPUT_POSITIONS.length); i++) {
            JeiDrawHelper.drawSlot(guiGraphics, INPUT_POSITIONS[i][0], INPUT_POSITIONS[i][1]);
        }

        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);
        JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y);

        String seconds = String.format(Locale.ROOT, "%.1f", recipe.getTicks() / 20.0F);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.handcraft.time", seconds).getString(),
                OUTPUT_X, OUTPUT_Y + 22, JeiDrawHelper.TEXT_MUTED);

        Ingredient tool = recipe.getTool();
        if (tool != null && !tool.isEmpty()) {
            JeiDrawHelper.drawSlot(guiGraphics, TOOL_X, TOOL_Y);
            JeiDrawHelper.drawText(guiGraphics,
                    Component.translatable("jei.forgeborneodyssey.handcraft.tool").getString(),
                    TOOL_X + 22, TOOL_Y + 5, JeiDrawHelper.TEXT_MUTED);
        }

        // 左上角标出这一条属于面板里的哪一页（装柄/绑扎/搭建……）
        String category = Component.translatableWithFallback(
                "gui.forgeborneodyssey.handcraft.tab." + recipe.getCategory(),
                recipe.getCategory()).getString();
        JeiDrawHelper.drawText(guiGraphics, category, 4, 3, JeiDrawHelper.TEXT_MUTED);

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.handcraft.hint").getString(),
                4, HEIGHT - 12, JeiDrawHelper.TEXT_MUTED);
    }
}
