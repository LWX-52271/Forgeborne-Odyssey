package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlockEntity;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 木工墩的加工页：原木怎么变成木板和柴、韧枝怎么削成木棍。
 *
 * <p>以前木工墩在 JEI 里只有一段说明，没有任何配方页——玩家得先听人说才知道「潜行」是干什么的。
 * 这些工序没有配方 JSON（都写死在 {@code CarpentryStumpBlock#use} 与
 * {@code CarpentryStumpBlockEntity#splitLog/#shaveBranch} 里），所以在这里按同一份规则手搓。
 * 用料用 {@link Ingredient}，所以「任意原木」会自己轮换显示，不会只露一件。
 */
public class CarpentryStumpRecipeCategory implements IRecipeCategory<CarpentryStumpRecipe> {

    public static final RecipeType<CarpentryStumpRecipe> RECIPE_TYPE =
            RecipeType.create(ForgeborneOdyssey.MOD_ID, "carpentry_stump_processing", CarpentryStumpRecipe.class);

    private static final int WIDTH = 168;
    private static final int HEIGHT = 96;
    private static final int INPUT_X = 10;
    private static final int INPUT_Y = 20;
    private static final int TOOL_X = 10;
    private static final int TOOL_Y = 50;
    private static final int ARROW_X = 36;
    private static final int ARROW_Y = 23;
    private static final int ARROW_W = 22;

    private static final int[][] OUTPUT_POSITIONS = {
            {70, 20},
            {100, 20}
    };

    private static final TagKey<Item> AXE_TAG =
            TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/axes"));
    private static final TagKey<Item> KNIFE_TAG =
            TagKey.create(Registries.ITEM, new ResourceLocation("forge", "tools/knives"));

    private final IDrawable background;
    private final IDrawable icon;
    private final Component localizedName;

    public CarpentryStumpRecipeCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.CARPENTRY_STUMP_ITEM.get()));
        this.localizedName = Component.translatable("jei.forgeborneodyssey.carpentry_stump_processing_category");
    }

    @Override
    public RecipeType<CarpentryStumpRecipe> getRecipeType() {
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
    public void setRecipe(IRecipeLayoutBuilder builder, CarpentryStumpRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, INPUT_X + 1, INPUT_Y + 1)
                .addIngredients(recipe.input());
        // 斧/刀是工具，不进产物
        builder.addSlot(RecipeIngredientRole.CATALYST, TOOL_X + 1, TOOL_Y + 1)
                .addIngredients(recipe.tool());

        List<CarpentryStumpRecipe.Output> outputs = recipe.outputs();
        for (int i = 0; i < Math.min(outputs.size(), OUTPUT_POSITIONS.length); i++) {
            CarpentryStumpRecipe.Output output = outputs.get(i);
            IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.OUTPUT,
                    OUTPUT_POSITIONS[i][0] + 1, OUTPUT_POSITIONS[i][1] + 1);
            addCountedIngredient(slot, output.ingredient(), output.count());
        }
    }

    /**
     * JEI 只按 ItemStack 上的数量画角标，{@link Ingredient} 本身不带数量。
     * 所以数量大于 1 时把候选栈逐件 copy 出来设好 count；数量 1 就直接吃整条 tag。
     */
    private static void addCountedIngredient(IRecipeSlotBuilder slot, Ingredient ingredient, int count) {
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
    public void draw(CarpentryStumpRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        JeiDrawHelper.drawRecipeBackground(guiGraphics, WIDTH, HEIGHT);
        JeiDrawHelper.drawSlot(guiGraphics, INPUT_X, INPUT_Y);
        JeiDrawHelper.drawSlot(guiGraphics, TOOL_X, TOOL_Y);
        JeiDrawHelper.drawArrow(guiGraphics, ARROW_X, ARROW_Y, ARROW_W);

        List<CarpentryStumpRecipe.Output> outputs = recipe.outputs();
        for (int i = 0; i < Math.min(outputs.size(), OUTPUT_POSITIONS.length); i++) {
            JeiDrawHelper.drawSlot(guiGraphics, OUTPUT_POSITIONS[i][0], OUTPUT_POSITIONS[i][1]);
        }

        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable(recipe.modeKey()).getString(), 5, 6, JeiDrawHelper.TEXT_ACCENT);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.processing.tool").getString(), 32, 54,
                JeiDrawHelper.TEXT_MUTED);
        if (recipe.sneak()) {
            JeiDrawHelper.drawText(guiGraphics,
                    Component.translatable("jei.forgeborneodyssey.carpentry_stump.sneak").getString(),
                    6, 41, JeiDrawHelper.TEXT_ACCENT);
        }
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.carpentry_stump.chops",
                        String.valueOf(recipe.chops())).getString(), 5, HEIGHT - 24,
                JeiDrawHelper.TEXT_MUTED);
        JeiDrawHelper.drawText(guiGraphics,
                Component.translatable("jei.forgeborneodyssey.carpentry_stump.planks_note").getString(),
                5, HEIGHT - 12, JeiDrawHelper.TEXT_MUTED);
    }

    /** 木工墩的三条工序：与 {@code CarpentryStumpBlock#use} 一一对应。 */
    public static List<CarpentryStumpRecipe> buildRecipes() {
        Ingredient logs = Ingredient.of(ItemTags.LOGS);
        Ingredient axes = Ingredient.of(AXE_TAG);
        Ingredient knives = Ingredient.of(KNIFE_TAG);
        Ingredient branches = Ingredient.of(ModItems.FLEXIBLE_BRANCH.get());
        // 木板料按木头分十件，一件件列出来：这样「任意原木」那一页能轮换显示各种板料
        Ingredient strips = Ingredient.of(Stream.of(
                        ModItems.PLANK_STRIP_OAK, ModItems.PLANK_STRIP_SPRUCE, ModItems.PLANK_STRIP_BIRCH,
                        ModItems.PLANK_STRIP_JUNGLE, ModItems.PLANK_STRIP_ACACIA, ModItems.PLANK_STRIP_DARK_OAK,
                        ModItems.PLANK_STRIP_MANGROVE, ModItems.PLANK_STRIP_CHERRY, ModItems.PLANK_STRIP_CRIMSON,
                        ModItems.PLANK_STRIP_WARPED)
                .map(RegistryObject::get)
                .map(ItemStack::new));

        return List.of(
                new CarpentryStumpRecipe(logs, axes, false,
                        List.of(new CarpentryStumpRecipe.Output(strips,
                                        CarpentryStumpBlockEntity.BOARDS_PER_LOG),
                                new CarpentryStumpRecipe.Output(
                                        Ingredient.of(ModItems.FIREWOOD.get()), 1)),
                        CarpentryStumpBlockEntity.CHOPS_FOR_BOARDS,
                        "jei.forgeborneodyssey.carpentry_stump.mode.boards"),
                new CarpentryStumpRecipe(logs, axes, true,
                        List.of(new CarpentryStumpRecipe.Output(
                                Ingredient.of(ModItems.FIREWOOD.get()),
                                CarpentryStumpBlockEntity.FIREWOOD_PER_LOG)),
                        CarpentryStumpBlockEntity.CHOPS_FOR_FUEL,
                        "jei.forgeborneodyssey.carpentry_stump.mode.fuel"),
                new CarpentryStumpRecipe(logs, Ingredient.of(ModItems.POLISHED_STONE_ADZE.get()), false,
                        List.of(new CarpentryStumpRecipe.Output(strips,
                                        CarpentryStumpBlockEntity.BOARDS_PER_LOG),
                                new CarpentryStumpRecipe.Output(
                                        Ingredient.of(ModItems.FIREWOOD.get()), 1)),
                        CarpentryStumpBlockEntity.CHOPS_FOR_BOARDS_ADZE,
                        "jei.forgeborneodyssey.carpentry_stump.mode.adze"),
                new CarpentryStumpRecipe(branches, knives, false,
                        List.of(new CarpentryStumpRecipe.Output(Ingredient.of(Items.STICK),
                                CarpentryStumpBlockEntity.STICKS_PER_BRANCH)),
                        1,
                        "jei.forgeborneodyssey.carpentry_stump.mode.sticks"));
    }
}
