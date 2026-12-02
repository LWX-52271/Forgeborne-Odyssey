package com.lwx.forgeborneodyssey.recipe;

import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.items.BronzeCasting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * 合范：合成台里一次摆齐——两片同一副的陶范、一团草拌泥、一道草筋或绳子，
 * 有銎的器（斧）还得把陶芯一起放进去。
 * <p>
 * 史实上也是这么合的：外范分块、内外范对起来、填泥、扎紧，都是一副范成型时一起做完的。
 * 先合成个"空壳"再往里塞芯是塞不进去的——芯比合缝宽，两块外范合拢后就没有进芯的口了。
 * <p>
 * 走自定义配方而不是 shapeless 的原因：合成配方只认"什么物品"，不认 NBT，
 * 两片凿范和两片斧范在表里长得一模一样，是哪一型的型腔只能到合成时读 NBT 才知道。
 */
public class MoldJoiningRecipe extends CustomRecipe {

    public MoldJoiningRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    /** 绑扎料：草茎纤维或纤维绳，两样都行。 */
    public static final TagKey<Item> BINDING = TagKey.create(Registries.ITEM,
            new ResourceLocation("forgeborneodyssey", "mold_binding"));

    /** 一次合范的输入。泥、绑扎料、芯在匹配时已经验过，不再往结果里带。 */
    public static final class Inputs {
        public final List<ItemStack> halves;
        public final boolean hasCore;

        Inputs(List<ItemStack> halves, boolean hasCore) {
            this.halves = halves;
            this.hasCore = hasCore;
        }
    }

    /** 把输入槽分类：两片陶范 + 草拌泥 + 绑扎料 +（可选）陶芯；多一样、少一样，都算不匹配。 */
    public static Inputs inputs(CraftingContainer container) {
        List<ItemStack> halves = new ArrayList<>(2);
        ItemStack daub = ItemStack.EMPTY;
        ItemStack binding = ItemStack.EMPTY;
        ItemStack core = ItemStack.EMPTY;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.is(ModItems.FIRED_MOLD.get())) {
                halves.add(stack);
            } else if (stack.is(ModItems.DAUB.get())) {
                if (!daub.isEmpty()) return null;
                daub = stack;
            } else if (stack.is(BINDING)) {
                if (!binding.isEmpty()) return null;
                binding = stack;
            } else if (stack.is(ModItems.MOLD_CORE.get())) {
                if (!core.isEmpty()) return null;
                core = stack;
            } else {
                return null;
            }
        }
        if (halves.size() != 2 || daub.isEmpty() || binding.isEmpty()) return null;

        ItemStack a = halves.get(0);
        ItemStack b = halves.get(1);
        String formA = BronzeCasting.formOf(a);
        String formB = BronzeCasting.formOf(b);
        if (formA == null || formB == null || !formA.equals(formB)) return null;
        int partA = BronzeCasting.partOf(a);
        int partB = BronzeCasting.partOf(b);
        if (partA < 0 || partB < 0 || partA == partB) return null;
        if (!BronzeCasting.isFitted(a) || !BronzeCasting.isFitted(b)) return null;

        // 有銎的器必须带芯：两块外范一合拢，芯就塞不进去了
        boolean needCore = BronzeCasting.needsCore(formA);
        if (needCore) {
            if (core.isEmpty()) return null;
            String coreForm = BronzeCasting.formOf(core);
            if (coreForm == null || !coreForm.equals(formA)) return null;
        } else if (!core.isEmpty()) {
            // 实心件没有内腔，配芯是白搭
            return null;
        }
        return new Inputs(halves, needCore);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return inputs(container) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        Inputs found = inputs(container);
        if (found == null) return ItemStack.EMPTY;
        return result(BronzeCasting.formOf(found.halves.get(0)), found.hasCore);
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        return new ItemStack(ModItems.JOINED_MOLD.get());
    }

    private static ItemStack result(String form, boolean withCore) {
        ItemStack joined = new ItemStack(ModItems.JOINED_MOLD.get());
        BronzeCasting.markForm(joined, form);
        if (withCore) {
            BronzeCasting.markCoreSet(joined);
        }
        return joined;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 5;
    }

    @Override
    public boolean isSpecial() {
        // 不进配方书：它认的是 NBT，摆出来也看不出是哪一型
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return com.lwx.forgeborneodyssey.core.registration.ModRecipes.MOLD_JOINING_SERIALIZER.get();
    }
}
