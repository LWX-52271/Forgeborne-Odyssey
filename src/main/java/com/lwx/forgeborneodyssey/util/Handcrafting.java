package com.lwx.forgeborneodyssey.util;

import com.lwx.forgeborneodyssey.core.registration.ModRecipes;
import com.lwx.forgeborneodyssey.quality.QualityHelper;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
import com.lwx.forgeborneodyssey.recipe.HandcraftRecipe;
import com.lwx.forgeborneodyssey.recipe.MoldJoiningRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 徒手活计的判定：背包里够不够、扣哪几格、出什么。
 *
 * <p>客户端（面板）与服务端共用这一套：面板拿 {@link #canCraft(Player, HandcraftRecipe)} 画行、
 * 用 {@link #count(Player, Ingredient)} 报「3/4 件」；服务端在 {@link #perform} 里重算一遍再扣料，
 * 绝不信客户端说的「我做完了」。</p>
 */
public final class Handcrafting {

    /** 面板页签的固定次序。配方 json 里的 category 必须落在这九个里，否则落到 misc 页。 */
    public static final String[] CATEGORIES = {
            "handle", "binding", "sewing", "twisting", "weaving", "molding", "dividing", "building"
    };

    /** 认不出的 category 归到这里（面板不显示这一页，但配方不会丢）。 */
    public static final String FALLBACK_CATEGORY = "misc";

    private Handcrafting() {
    }

    public static List<HandcraftRecipe> all(RecipeManager manager) {
        // 1.20.1 的 getAllRecipesFor 直接给配方本体（RecipeHolder 是 1.20.2 才有的）
        return List.copyOf(manager.getAllRecipesFor(ModRecipes.HANDCRAFT_RECIPE_TYPE.get()));
    }

    @Nullable
    public static HandcraftRecipe byId(RecipeManager manager, net.minecraft.resources.ResourceLocation id) {
        for (HandcraftRecipe recipe : all(manager)) {
            if (recipe.getId().equals(id)) {
                return recipe;
            }
        }
        return null;
    }

    /**
     * 手上能数到的数量：背包 36 格 + 副手。
     *
     * <p>盔甲格不算——那些是穿在身上的，不算「手上」。</p>
     */
    public static int count(Player player, Ingredient ingredient) {
        int total = 0;
        for (ItemStack stack : reachable(player)) {
            if (!stack.isEmpty() && ingredient.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public static boolean canCraft(Player player, HandcraftRecipe recipe) {
        return plan(reachable(player), recipe) != null;
    }

    /** 背包 36 格 + 副手的活引用：扣料直接扣在这些栈上。 */
    private static List<ItemStack> reachable(Player player) {
        List<ItemStack> stacks = new ArrayList<>(40);
        stacks.addAll(player.getInventory().items);
        stacks.addAll(player.getInventory().offhand);
        return stacks;
    }

    /**
     * 算一份扣料方案：每一格扣几件；料不够返回 {@code null}。
     *
     * <p>按"预算"分配，而不是逐条 requirement 各自数一遍——两条 requirement 若撞到同一格
     * （比如都要木板），逐条数会把同一件料数两遍，做出来凭空多出一份。</p>
     */
    /** 合范那一页的配方 id 前缀：每条对应一种器型，后面跟器型名。 */
    public static final String MOLD_JOIN_PREFIX = "mold_join_";

    public static boolean isMoldJoin(HandcraftRecipe recipe) {
        return recipe.getId().getPath().startsWith(MOLD_JOIN_PREFIX);
    }

    public static String moldJoinForm(HandcraftRecipe recipe) {
        return recipe.getId().getPath().substring(MOLD_JOIN_PREFIX.length());
    }

    @Nullable
    private static int[] plan(List<ItemStack> stacks, HandcraftRecipe recipe) {
        int[] budget = new int[stacks.size()];
        for (int i = 0; i < stacks.size(); i++) {
            budget[i] = stacks.get(i).getCount();
        }

        // 合范：两片外范得是同一种器型、两个不同的半、都烧过；有銎的还要同器型的陶芯
        if (isMoldJoin(recipe)) {
            return moldJoinPlan(stacks, budget, moldJoinForm(recipe), recipe.getTool());
        }

        for (HandcraftRecipe.Requirement requirement : recipe.getRequirements()) {
            int need = requirement.count();
            for (int i = 0; i < stacks.size() && need > 0; i++) {
                ItemStack stack = stacks.get(i);
                if (budget[i] <= 0 || stack.isEmpty() || !requirement.ingredient().test(stack)) {
                    continue;
                }
                int take = Math.min(need, budget[i]);
                budget[i] -= take;
                need -= take;
            }
            if (need > 0) {
                return null;
            }
        }

        Ingredient tool = recipe.getTool();
        if (tool != null) {
            boolean found = false;
            for (ItemStack stack : stacks) {
                if (!stack.isEmpty() && tool.test(stack)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return null;
            }
        }

        int[] takes = new int[stacks.size()];
        for (int i = 0; i < takes.length; i++) {
            takes[i] = stacks.get(i).getCount() - budget[i];
        }
        return takes;
    }

    /**
     * 合范的扣料方案：外范按 NBT 挑，别的要求照常扣。
     */
    @Nullable
    private static int[] moldJoinPlan(List<ItemStack> stacks, int[] budget, String form,
                                     Ingredient tool) {
        int[] takes = new int[stacks.size()];
        int halves = 0;
        int lastPart = -1;
        for (int i = 0; i < stacks.size() && halves < 2; i++) {
            ItemStack stack = stacks.get(i);
            if (budget[i] <= 0 || stack.isEmpty() || !stack.is(ModItems.FIRED_MOLD.get())) {
                continue;
            }
            if (!form.equals(BronzeCasting.formOf(stack)) || !BronzeCasting.isFitted(stack)) {
                continue;
            }
            int part = BronzeCasting.partOf(stack);
            if (part < 0 || part == lastPart) {
                continue;
            }
            lastPart = part;
            budget[i] -= 1;
            takes[i] += 1;
            halves++;
        }
        if (halves < 2) {
            return null;
        }

        Ingredient daub = Ingredient.of(ModItems.DAUB.get());
        Ingredient binding = Ingredient.of(MoldJoiningRecipe.BINDING);
        List<Ingredient> extra = new ArrayList<>(3);
        extra.add(daub);
        extra.add(binding);
        if (BronzeCasting.needsCore(form)) {
            extra.add(Ingredient.of(ModItems.MOLD_CORE.get()));
        }
        for (Ingredient ingredient : extra) {
            int need = 1;
            for (int i = 0; i < stacks.size() && need > 0; i++) {
                ItemStack stack = stacks.get(i);
                if (budget[i] <= 0 || stack.isEmpty() || !ingredient.test(stack)) {
                    continue;
                }
                budget[i] -= 1;
                takes[i] += 1;
                need--;
            }
            if (need > 0) {
                return null;
            }
        }

        if (tool != null) {
            boolean found = false;
            for (ItemStack stack : stacks) {
                if (!stack.isEmpty() && tool.test(stack)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return null;
            }
        }
        return takes;
    }

    /**
     * 服务端结算：重验料 → 扣料 → 给成品。
     *
     * @return 是否做成
     */
    public static boolean perform(ServerPlayer player, net.minecraft.resources.ResourceLocation recipeId) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        HandcraftRecipe recipe = byId(server.getRecipeManager(), recipeId);
        if (recipe == null) {
            return false;
        }

        List<ItemStack> stacks = reachable(player);
        int[] takes = plan(stacks, recipe);
        if (takes == null) {
            ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.handcraft.need"));
            return false;
        }

        ItemStack out = recipe.getResultItem(RegistryAccess.EMPTY).copy();
        if (isMoldJoin(recipe)) {
            String form = moldJoinForm(recipe);
            BronzeCasting.markForm(out, form);
            if (BronzeCasting.needsCore(form)) {
                BronzeCasting.markCoreSet(out);
            }
        }

        if (!player.getAbilities().instabuild) {
            for (int i = 0; i < takes.length; i++) {
                if (takes[i] > 0) {
                    stacks.get(i).shrink(takes[i]);
                }
            }
        }

        if (recipe.getWeightGrams() > 0.0) {
            QualityHelper.setWeightGrams(out, recipe.getWeightGrams());
        }
        if (!player.getInventory().add(out)) {
            Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), out);
        }

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.45F,
                1.15F + player.getRandom().nextFloat() * 0.15F);
        ActionBarGate.notify(player, Component.translatable("message.forgeborneodyssey.handcraft.done",
                recipe.getResultItem(RegistryAccess.EMPTY).getHoverName()));
        return true;
    }
}
