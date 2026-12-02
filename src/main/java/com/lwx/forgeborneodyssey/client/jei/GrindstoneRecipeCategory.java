package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.GrindstoneBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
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
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * 磨石：给石器开刃、磨骨针鱼钩。
 *
 * <p>以前磨石在 JEI 里只有一段说明文字、没有一张配方页，玩家看不到「什么料配什么工具磨出什么」。
 * 这里把 {@code GrindstoneBlockEntity#outputFor} 那套规则摆成页面，催化剂是磨石本身。
 */
public class GrindstoneRecipeCategory implements IRecipeCategory<GrindstoneRecipe> {

    public static final RecipeType<GrindstoneRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "grindstone_processing", GrindstoneRecipe.class);

    private static final int WIDTH = 168;
    private static final int HEIGHT = 84;
    private static final int INPUT_X = 10;
    private static final int INPUT_Y = 18;
    private static final int TOOL_X = 10;
    private static final int TOOL_Y = 46;
    private static final int ARROW_X = 36;
    private static final int ARROW_Y = 21;
    private static final int ARROW_W = 24;
    private static final int OUTPUT_X = 74;
    private static final int OUTPUT_Y = 18;

    private final IDrawable background;
    private final IDrawable icon;
    private final Component localizedName;

    public GrindstoneRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModBlocks.GRINDSTONE.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.grindstone_processing_category");
    }

    @Override
    public RecipeType<GrindstoneRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, GrindstoneRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, INPUT_X + 1, INPUT_Y + 1)
                .addItemStack(recipe.input());
        // 燧石片/刀头是工具，磨完还在手上，所以按催化剂放，不标成消耗品。
        // 石斧头是按在湿砂上徒手推的，没有工具槽——手艺在那儿，不在那把片子上。
        if (!recipe.tool().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.CATALYST, TOOL_X + 1, TOOL_Y + 1)
                    .addItemStack(recipe.tool());
        }
        for (ItemStack output : recipe.outputs()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                    .addItemStack(output);
        }
    }

    @Override
    public void draw(GrindstoneRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);
        JeiDrawHelper.drawSlot(guiGraphics, INPUT_X, INPUT_Y);
        JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_X, OUTPUT_Y);
        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);

        if (recipe.tool().isEmpty()) {
            // 没工具的那几页（石斧头）写一句“空手”，别让空槽看着像漏画了
            JeiDrawHelper.drawText(guiGraphics,
                    Component.translatable("jei.forgeborneodyssey.processing.hand").getString(),
                    TOOL_X, TOOL_Y + 4, JeiDrawHelper.TEXT_MUTED);
        } else {
            JeiDrawHelper.drawSlot(guiGraphics, TOOL_X, TOOL_Y);
            JeiDrawHelper.drawText(guiGraphics,
                    Component.translatable("jei.forgeborneodyssey.processing.tool").getString(), 32, 50,
                    JeiDrawHelper.TEXT_MUTED);
        }
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.grindstone.strokes",
                        String.valueOf(recipe.strokes())).getString(), 56, 22,
                JeiDrawHelper.TEXT_MUTED);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.grindstone.wet_hint").getString(),
                5, HEIGHT - 12, JeiDrawHelper.TEXT_WARN);
    }

    /** 磨石的几条工序：与 {@code GrindstoneBlockEntity#outputFor} 一一对应。 */
    public static List<GrindstoneRecipe> buildRecipes() {
        ItemStack axeHead = new ItemStack(ModItems.STONE_AXE_HEAD.get());
        ItemStack flake = new ItemStack(ModItems.FLINT_FLAKE.get());
        ItemStack knifeHead = new ItemStack(ModItems.FLINT_KNIFE_HEAD.get());
        ItemStack bone = new ItemStack(Items.BONE);
        ItemStack polished = new ItemStack(ModItems.POLISHED_AXE_HEAD.get());

        return List.of(
                // 石斧头徒手按着推就行：湿砂是磨料，手是夹具
                new GrindstoneRecipe(axeHead, ItemStack.EMPTY, List.of(polished.copy()),
                        GrindstoneBlockEntity.STROKES_AXE_HEAD),
                // 石锛坯同理：锛头横刃，磨的手法一样
                new GrindstoneRecipe(new ItemStack(ModItems.STONE_ADZE_HEAD.get()), ItemStack.EMPTY,
                        List.of(new ItemStack(ModItems.POLISHED_ADZE_HEAD.get())),
                        GrindstoneBlockEntity.STROKES_AXE_HEAD),
                new GrindstoneRecipe(new ItemStack(ModItems.STONE_SHOVEL_HEAD.get()), ItemStack.EMPTY,
                        List.of(new ItemStack(ModItems.POLISHED_SHOVEL_HEAD.get())),
                        GrindstoneBlockEntity.STROKES_AXE_HEAD),
                new GrindstoneRecipe(new ItemStack(ModItems.STONE_SICKLE_HEAD.get()), ItemStack.EMPTY,
                        List.of(new ItemStack(ModItems.POLISHED_SICKLE_HEAD.get())),
                        GrindstoneBlockEntity.STROKES_AXE_HEAD),
                new GrindstoneRecipe(bone.copy(), knifeHead,
                        List.of(new ItemStack(ModItems.BONE_NEEDLE.get(), 2)),
                        GrindstoneBlockEntity.STROKES_BONE),
                new GrindstoneRecipe(bone.copy(), flake,
                        List.of(new ItemStack(ModItems.BONE_FISH_HOOK.get(), 2)),
                        GrindstoneBlockEntity.STROKES_BONE));
    }
}
