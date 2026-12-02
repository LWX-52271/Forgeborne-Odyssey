package com.lwx.forgeborneodyssey.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.lwx.forgeborneodyssey.core.registration.ModRecipes;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 徒手活计：摊在手上做、用不着台面的活（捻绳、绑扎、缝线、剥皮、修整、切分、手工配料）。
 *
 * <p>它不是网格配方：没有摆放位置，只有「要哪些料、各几件」「顺手的工具（不消耗）」
 * 「要摆弄多少 tick」。面板（{@code HandcraftScreen}）负责把这些列出来、玩家点一样、
 * 进度条走完才把这活派给服务端；扣料与校验一律在服务端重做一遍。</p>
 *
 * <p>为什么不复用 {@code tool_shapeless}：网格配方只认「摆进哪几格」，一旦关掉合成台与
 * 背包 2×2 就没有结算场所；而面板要的是「背包里有没有、够不够」，两套判定完全不同。</p>
 */
public class HandcraftRecipe implements Recipe<Container> {

    /**
     * 一条用料：一样材料 + 需要几件 + 它是用哪条标签写的（没有就是 null）。
     *
     * <p>{@link Ingredient} 只留下「解出来的一串物品」，tag 名本身会丢。面板却要写
     * 「任意原木」而不是「深色橡木原木」，所以 json 里的 tag 名得原样记住。</p>
     */
    public record Requirement(Ingredient ingredient, int count, @Nullable String tag) {
    }

    private final ResourceLocation id;
    private final String category;
    private final List<Requirement> requirements;
    @Nullable
    private final Ingredient tool;
    /** tool 若写成 tag（如 forge:tools/knives），把名字留着给面板写「任意小刀」。 */
    @Nullable
    private final String toolTag;
    private final ItemStack result;
    private final int ticks;
    private final double weightGrams;

    public HandcraftRecipe(ResourceLocation id, String category, List<Requirement> requirements,
                           @Nullable Ingredient tool, @Nullable String toolTag,
                           ItemStack result, int ticks, double weightGrams) {
        this.id = id;
        this.category = category;
        this.requirements = List.copyOf(requirements);
        this.tool = tool;
        this.toolTag = toolTag;
        this.result = result;
        this.ticks = Math.max(1, ticks);
        this.weightGrams = weightGrams;
    }

    public String getCategory() {
        return category;
    }

    public List<Requirement> getRequirements() {
        return requirements;
    }

    /** 顺手工具：得在背包里，但不扣。没写就是空手能做。 */
    @Nullable
    public Ingredient getTool() {
        return tool;
    }

    /** 顺手工具是用哪条标签写的；null 表示直接指的某件物品，或者压根没写工具。 */
    @Nullable
    public String getToolTag() {
        return toolTag;
    }

    public ItemStack getResult() {
        return result;
    }

    /** 干完这一件要多少 tick（20 tick = 1 秒）。 */
    public int getTicks() {
        return ticks;
    }

    /** 成品的固定克重；0 表示不设（交给物品自己的默认质量）。 */
    public double getWeightGrams() {
        return weightGrams;
    }

    // ------------------------------------------------------------------ Recipe

    /** 永远不在网格里结算：关掉合成台之后它只走面板。 */
    @Override
    public boolean matches(Container container, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        return result.copy();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        for (Requirement requirement : requirements) {
            list.add(requirement.ingredient());
        }
        if (tool != null) {
            list.add(tool);
        }
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.HANDCRAFT_RECIPE_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.HANDCRAFT_RECIPE_TYPE.get();
    }

    @Override
    public boolean isSpecial() {
        // 不进配方书：面板自己会把能做的列出来
        return true;
    }

    // ------------------------------------------------------------------ json / network

    public static class Serializer implements RecipeSerializer<HandcraftRecipe> {

        @Override
        public HandcraftRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            String category = GsonHelper.getAsString(json, "category", "misc");

            JsonArray ingredientArray = GsonHelper.getAsJsonArray(json, "ingredients");
            List<Requirement> requirements = new ArrayList<>(ingredientArray.size());
            for (int i = 0; i < ingredientArray.size(); i++) {
                JsonObject entry = ingredientArray.get(i).getAsJsonObject();
                int count = GsonHelper.getAsInt(entry, "count", 1);
                // tag 名先抄下来：交绘 Ingredient 之后只剩一串物品，看不出原本是哪条标签
                String tag = GsonHelper.getAsString(entry, "tag", null);
                // count 是自造的字段，挑出去再交给 Ingredient，免得它把未知键当坏配方
                JsonObject ingredientJson = entry.deepCopy();
                ingredientJson.remove("count");
                requirements.add(new Requirement(Ingredient.fromJson(ingredientJson), Math.max(1, count), tag));
            }

            Ingredient tool = null;
            String toolTag = null;
            if (json.has("tool")) {
                JsonObject toolJson = GsonHelper.getAsJsonObject(json, "tool");
                toolTag = GsonHelper.getAsString(toolJson, "tag", null);
                tool = Ingredient.fromJson(toolJson);
            }

            JsonObject resultJson = GsonHelper.getAsJsonObject(json, "result");
            ItemStack result = new ItemStack(
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                            new ResourceLocation(GsonHelper.getAsString(resultJson, "item"))),
                    GsonHelper.getAsInt(resultJson, "count", 1));

            int ticks = GsonHelper.getAsInt(json, "ticks", 40);
            double weight = GsonHelper.getAsDouble(json, "weight", 0.0);

            return new HandcraftRecipe(recipeId, category, requirements, tool, toolTag, result, ticks, weight);
        }

        @Nullable
        @Override
        public HandcraftRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buffer) {
            String category = buffer.readUtf();

            int requirementCount = buffer.readVarInt();
            List<Requirement> requirements = new ArrayList<>(requirementCount);
            for (int i = 0; i < requirementCount; i++) {
                Ingredient ingredient = Ingredient.fromNetwork(buffer);
                int count = buffer.readVarInt();
                String tag = buffer.readUtf();
                requirements.add(new Requirement(ingredient, count, tag.isEmpty() ? null : tag));
            }

            String toolTag = buffer.readUtf();
            Ingredient tool = buffer.readBoolean() ? Ingredient.fromNetwork(buffer) : null;
            ItemStack result = buffer.readItem();
            int ticks = buffer.readVarInt();
            double weight = buffer.readDouble();

            return new HandcraftRecipe(recipeId, category, requirements, tool,
                    toolTag.isEmpty() ? null : toolTag, result, ticks, weight);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, HandcraftRecipe recipe) {
            buffer.writeUtf(recipe.category);

            buffer.writeVarInt(recipe.requirements.size());
            for (Requirement requirement : recipe.requirements) {
                requirement.ingredient().toNetwork(buffer);
                buffer.writeVarInt(requirement.count());
                buffer.writeUtf(requirement.tag() == null ? "" : requirement.tag());
            }

            buffer.writeUtf(recipe.toolTag == null ? "" : recipe.toolTag);
            buffer.writeBoolean(recipe.tool != null);
            if (recipe.tool != null) {
                recipe.tool.toNetwork(buffer);
            }
            buffer.writeItemStack(recipe.result, false);
            buffer.writeVarInt(recipe.ticks);
            buffer.writeDouble(recipe.weightGrams);
        }
    }
}
