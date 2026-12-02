package com.lwx.forgeborneodyssey.client.jei;

import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlock;
import com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity;
import com.lwx.forgeborneodyssey.blocks.LoomBlock;
import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlock;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.FoodCookingRecipes;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.core.registration.ModRecipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@mezz.jei.api.JeiPlugin
public class JeiPlugin implements IModPlugin {

    private static final ResourceLocation PLUGIN_ID = new ResourceLocation(ForgeborneOdyssey.MOD_ID, "jei_plugin");

    @Nonnull
    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_ID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new ForgingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new OreCrushingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new FirePitCookingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new FirePitSmeltingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new QuernGrindingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new DryingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new PitKilnFiringRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new AxeBendingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new ChiselCarvingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new MoldAssemblyRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new MoldVarietyRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new KnappingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new HammerForgingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new HandcraftRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new GrindstoneRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CarpentryStumpRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new PotteryWheelRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new LoomRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new LimePitRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new HideFrameRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new TanneryRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new MortarRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new RoastingPileRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new TarKilnRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new PitFurnaceRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new XiaFurnaceRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new SmeltingFurnaceRecipeCategory(registration.getJeiHelpers().getGuiHelper())
        );
    }

    @Override
    public void registerRecipes(@Nonnull IRecipeRegistration registration) {
        if (Minecraft.getInstance().level == null) return;

        registration.addRecipes(OreCrushingRecipeCategory.RECIPE_TYPE, buildOreCrushingRecipes());
        registration.addRecipes(FirePitCookingRecipeCategory.RECIPE_TYPE, buildFirePitCookingRecipes());
        registration.addRecipes(FirePitSmeltingRecipeCategory.RECIPE_TYPE, buildFirePitSmeltingRecipes());
        registration.addRecipes(QuernGrindingRecipeCategory.RECIPE_TYPE, buildQuernGrindingRecipes());
        registration.addRecipes(DryingRecipeCategory.RECIPE_TYPE, buildDryingRecipes());
        registration.addRecipes(PitKilnFiringRecipeCategory.RECIPE_TYPE, buildPitKilnFiringRecipes());
        registration.addRecipes(AxeBendingRecipeCategory.RECIPE_TYPE, buildAxeBendingRecipes());
        registration.addRecipes(ChiselCarvingRecipeCategory.RECIPE_TYPE, buildChiselCarvingRecipes());
        registration.addRecipes(MoldAssemblyRecipeCategory.RECIPE_TYPE, buildMoldAssemblyRecipes());
        registration.addRecipes(MoldVarietyRecipeCategory.RECIPE_TYPE, buildMoldVarietyRecipes());
        registration.addRecipes(KnappingRecipeCategory.RECIPE_TYPE, buildKnappingRecipes());
        registration.addRecipes(HammerForgingRecipeCategory.RECIPE_TYPE, buildHammerForgingRecipes());
        registration.addRecipes(SmeltingFurnaceRecipeCategory.RECIPE_TYPE, buildSmeltingFurnaceRecipes());

        // 石砧锻造：配方来自数据包（ModRecipes.FORGING_RECIPE_TYPE），不是上面那些代码里拼的列表，
        // 所以直接从配方管理器取，否则这一页永远是空的。
        registration.addRecipes(ForgingRecipeCategory.RECIPE_TYPE,
                Minecraft.getInstance().level.getRecipeManager()
                        .getAllRecipesFor(ModRecipes.FORGING_RECIPE_TYPE.get()));

        // 徒手活计也一样：配方是数据包里的 forgeborneodyssey:handcraft，从配方管理器取
        registration.addRecipes(HandcraftRecipeCategory.RECIPE_TYPE,
                Minecraft.getInstance().level.getRecipeManager()
                        .getAllRecipesFor(ModRecipes.HANDCRAFT_RECIPE_TYPE.get()));

        // 磨石/木工墩的工序写死在方块里、没有配方 JSON，规则在 Category 的 buildRecipes 里按同一份代码手抄
        registration.addRecipes(GrindstoneRecipeCategory.RECIPE_TYPE,
                GrindstoneRecipeCategory.buildRecipes());
        registration.addRecipes(CarpentryStumpRecipeCategory.RECIPE_TYPE,
                CarpentryStumpRecipeCategory.buildRecipes());
        // 陶轮的器型同样写死在方块里，按同一份 productFor 列出 1/2/4/5 份各自的产物
        registration.addRecipes(PotteryWheelRecipeCategory.RECIPE_TYPE,
                PotteryWheelRecipeCategory.buildRecipes());
        registration.addRecipes(LoomRecipeCategory.RECIPE_TYPE,
                LoomRecipeCategory.buildRecipes());
        registration.addRecipes(LimePitRecipeCategory.RECIPE_TYPE, LimePitRecipeCategory.recipes());
        registration.addRecipes(HideFrameRecipeCategory.RECIPE_TYPE, HideFrameRecipeCategory.recipes());
        registration.addRecipes(TanneryRecipeCategory.RECIPE_TYPE, TanneryRecipeCategory.buildRecipes());
        registration.addRecipes(MortarRecipeCategory.RECIPE_TYPE, MortarRecipeCategory.buildRecipes());
        registration.addRecipes(RoastingPileRecipeCategory.RECIPE_TYPE, RoastingPileRecipeCategory.recipes());
        registration.addRecipes(TarKilnRecipeCategory.RECIPE_TYPE, TarKilnRecipeCategory.recipes());
        registration.addRecipes(PitFurnaceRecipeCategory.RECIPE_TYPE, PitFurnaceRecipeCategory.recipes());
        registration.addRecipes(XiaFurnaceRecipeCategory.RECIPE_TYPE, XiaFurnaceRecipeCategory.recipes());

        registration.addIngredientInfo(
                new ItemStack(ModBlocks.QUARTZITE_ANVIL.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.anvil_usage.desc")
        );

        registration.addIngredientInfo(
                new ItemStack(ModBlocks.FIRE_PIT_BLOCK.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.fire_pit_usage.desc")
        );

        registration.addIngredientInfo(
                new ItemStack(ModBlocks.QUERN.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.quern_usage.desc")
        );

        registration.addIngredientInfo(
                new ItemStack(ModBlocks.DRYING_RACK.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.drying_rack_usage.desc")
        );

        // 皮囊这条线横跨三个方块，配方页看不出来，得单独写一页说明
        registration.addIngredientInfo(
                new ItemStack(ModBlocks.LIME_PIT.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.lime_pit_usage.desc")
        );

        registration.addIngredientInfo(
                new ItemStack(ModBlocks.HIDE_FRAME.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.hide_frame_usage.desc")
        );

        // 制革槽：单宁液的颜色、四块树皮一槽、泡多久，页面上说不完的都在这里
        registration.addIngredientInfo(
                new ItemStack(ModItems.TANNERY_VAT_ITEM.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.tannery_vat_usage.desc")
        );

        registration.addIngredientInfo(
                new ItemStack(ModItems.CARPENTRY_STUMP_ITEM.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.carpentry_stump_usage.desc")
        );

        // 陶轮：十种木头各挂一份用途说明（配方页靠催化剂，说明讲清「拿范料右键」这件事）
        List<ItemStack> potteryWheels = new ArrayList<>();
        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
            potteryWheels.add(new ItemStack(PotteryWheelBlock.itemFor(wood)));
        }
        registration.addIngredientInfo(
                potteryWheels,
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.pottery_wheel_usage.desc")
        );

        // 范料自己也要能点开看：它是上轮的唯一材料，光有配方「怎么搓出来」没说能做什么
        registration.addIngredientInfo(
                new ItemStack(ModItems.MOLD_CLAY.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.mold_clay_usage.desc")
        );

        registration.addIngredientInfo(
                new ItemStack(ModBlocks.GRINDSTONE.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.grindstone_usage.desc")
        );

        // 织机：十种木头各挂一份用途说明（草纤维上经 → 织一纬 → 织成一匹织草布）
        List<ItemStack> looms = new ArrayList<>();
        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
            looms.add(new ItemStack(LoomBlock.itemFor(wood)));
        }
        registration.addIngredientInfo(
                looms,
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.loom_usage.desc")
        );

        registration.addIngredientInfo(
                List.of(
                        new ItemStack(ModItems.SURFACE_COBBLESTONE_BLOCK_ITEM.get())
                ),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.knapping.desc")
        );

        // 冰铜是中间品，没配方也没用途按钮，点它得能看懂这是哪一步
        registration.addIngredientInfo(
                new ItemStack(ModItems.COPPER_MATTE.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.copper_matte.desc")
        );

        // 青铜只剩一种锭，成色全写在配比里——配方页只看得出“铜加锡”，得单独说清配比的门道
        registration.addIngredientInfo(
                List.of(
                        new ItemStack(ModItems.BRONZE_INGOT.get()),
                        new ItemStack(ModItems.BRONZE_SCRAP.get())
                ),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.alloy.desc")
        );

        registration.addIngredientInfo(
                new ItemStack(ModBlocks.PIT_KILN.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.pit_kiln.desc")
        );

        registration.addIngredientInfo(
                List.of(
                        new ItemStack(ModItems.COPPER_BILLET.get()),
                        new ItemStack(ModItems.SILVER_BILLET.get()),
                        new ItemStack(ModItems.GOLD_BILLET.get())
                ),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.fire_pit_smelting.desc")
        );

        // 石臼：放料 / 空手舂 / 蹲下取回，没 GUI 的台子一定要写一段用法
        registration.addIngredientInfo(
                new ItemStack(ModItems.STONE_MORTAR_ITEM.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.stone_mortar_usage.desc")
        );

        // 净谷：面粉的新入口，得告诉玩家先去臼里舂
        registration.addIngredientInfo(
                new ItemStack(ModItems.HULLED_GRAIN.get()),
                VanillaTypes.ITEM_STACK,
                Component.translatable("jei.forgeborneodyssey.hulled_grain.desc")
        );
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        ItemStack quartziteAnvil = new ItemStack(ModBlocks.QUARTZITE_ANVIL.get());
        ItemStack quartzSandstoneAnvil = new ItemStack(ModBlocks.QUARTZ_SANDSTONE_ANVIL.get());
        ItemStack coarseSandstoneAnvil = new ItemStack(ModBlocks.COARSE_SANDSTONE_ANVIL.get());
        ItemStack basaltAnvil = new ItemStack(ModBlocks.BASALT_ANVIL.get());

        registration.addRecipeCatalyst(quartziteAnvil, ForgingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(quartzSandstoneAnvil, ForgingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(coarseSandstoneAnvil, ForgingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(basaltAnvil, ForgingRecipeCategory.RECIPE_TYPE);

        registration.addRecipeCatalyst(quartziteAnvil, OreCrushingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(quartzSandstoneAnvil, OreCrushingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(coarseSandstoneAnvil, OreCrushingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(basaltAnvil, OreCrushingRecipeCategory.RECIPE_TYPE);

        ItemStack firePit = new ItemStack(ModBlocks.FIRE_PIT_BLOCK.get());
        registration.addRecipeCatalyst(firePit, FirePitCookingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(firePit, FirePitSmeltingRecipeCategory.RECIPE_TYPE);

        ItemStack quern = new ItemStack(ModBlocks.QUERN.get());
        registration.addRecipeCatalyst(quern, QuernGrindingRecipeCategory.RECIPE_TYPE);

        ItemStack dryingRack = new ItemStack(ModBlocks.DRYING_RACK.get());
        registration.addRecipeCatalyst(dryingRack, DryingRecipeCategory.RECIPE_TYPE);

        ItemStack pitKiln = new ItemStack(ModBlocks.PIT_KILN.get());
        registration.addRecipeCatalyst(pitKiln, PitKilnFiringRecipeCategory.RECIPE_TYPE);

        registration.addRecipeCatalyst(quartziteAnvil, AxeBendingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(quartzSandstoneAnvil, AxeBendingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(coarseSandstoneAnvil, AxeBendingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(basaltAnvil, AxeBendingRecipeCategory.RECIPE_TYPE);

        registration.addRecipeCatalyst(quartziteAnvil, ChiselCarvingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(quartzSandstoneAnvil, ChiselCarvingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(coarseSandstoneAnvil, ChiselCarvingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(basaltAnvil, ChiselCarvingRecipeCategory.RECIPE_TYPE);

        registration.addRecipeCatalyst(quartziteAnvil, KnappingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(quartzSandstoneAnvil, KnappingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(coarseSandstoneAnvil, KnappingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(basaltAnvil, KnappingRecipeCategory.RECIPE_TYPE);

        registration.addRecipeCatalyst(quartziteAnvil, HammerForgingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(quartzSandstoneAnvil, HammerForgingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(coarseSandstoneAnvil, HammerForgingRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(basaltAnvil, HammerForgingRecipeCategory.RECIPE_TYPE);

        ItemStack smeltingFurnace = new ItemStack(ModBlocks.SMELTING_FURNACE.get());
        registration.addRecipeCatalyst(smeltingFurnace, SmeltingFurnaceRecipeCategory.RECIPE_TYPE);
        // 化铜那一步必须接皮囊，两个都算这条配方的工具
        registration.addRecipeCatalyst(new ItemStack(ModItems.BELLOWS_BAG_TUBED.get()),
                SmeltingFurnaceRecipeCategory.RECIPE_TYPE);

        // 合范在合成台里做，催化剂就用原版工作台
        registration.addRecipeCatalyst(new ItemStack(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE),
                MoldAssemblyRecipeCategory.RECIPE_TYPE);

        // 母模/陶范/合范/陶芯点进去都能看到「这套东西长什么样」
        registration.addRecipeCatalyst(new ItemStack(ModItems.MOLD_MASTER.get()), MoldVarietyRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.FIRED_MOLD.get()), MoldVarietyRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.JOINED_MOLD.get()), MoldVarietyRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.MOLD_CORE.get()), MoldVarietyRecipeCategory.RECIPE_TYPE);

        // 磨石、木工墩：点方块就能翻到各自的加工页（以前只有一段说明文字）
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.GRINDSTONE.get()),
                GrindstoneRecipeCategory.RECIPE_TYPE);
        // 十种木头的织机都能点进织造页
        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
            registration.addRecipeCatalyst(new ItemStack(LoomBlock.itemFor(wood)),
                    LoomRecipeCategory.RECIPE_TYPE);
        }
        registration.addRecipeCatalyst(new ItemStack(ModItems.CARPENTRY_STUMP_ITEM.get()),
                CarpentryStumpRecipeCategory.RECIPE_TYPE);
        // 十种木头的陶轮都能点进拉坯页
        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
            registration.addRecipeCatalyst(new ItemStack(PotteryWheelBlock.itemFor(wood)),
                    PotteryWheelRecipeCategory.RECIPE_TYPE);
        }
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.LIME_PIT.get()),
                LimePitRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.HIDE_FRAME.get()),
                HideFrameRecipeCategory.RECIPE_TYPE);
        // 制革槽：点方块就能翻到「树皮 + 干皮 → 鞣革」这一页
        registration.addRecipeCatalyst(new ItemStack(ModItems.TANNERY_VAT_ITEM.get()),
                TanneryRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.STONE_MORTAR_ITEM.get()),
                MortarRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ROASTING_PILE.get()),
                RoastingPileRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.TAR_KILN.get()),
                TarKilnRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.PIT_FURNACE.get()),
                PitFurnaceRecipeCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.XIA_FURNACE.get()),
                XiaFurnaceRecipeCategory.RECIPE_TYPE);
    }

    private static List<FirePitCookingRecipe> buildFirePitCookingRecipes() {
        List<FirePitCookingRecipe> recipes = new ArrayList<>();
        Map<Item, Item> cookingMap = FoodCookingRecipes.getAllRecipes();
        for (Map.Entry<Item, Item> entry : cookingMap.entrySet()) {
            ItemStack input = new ItemStack(entry.getKey());
            ItemStack output = new ItemStack(entry.getValue());
            int time = FoodCookingRecipes.getCookingTime(input);
            recipes.add(new FirePitCookingRecipe(input, output, time));
        }
        return recipes;
    }

    private static List<QuernGrindingRecipe> buildQuernGrindingRecipes() {
        List<QuernGrindingRecipe> recipes = new ArrayList<>();

        recipes.add(new QuernGrindingRecipe(
                new ItemStack(ModItems.HULLED_GRAIN.get()),
                new ItemStack(ModItems.FLOUR.get(), 2)
        ));
        recipes.add(new QuernGrindingRecipe(
                new ItemStack(Items.BONE),
                new ItemStack(Items.BONE_MEAL, 4)
        ));
        recipes.add(new QuernGrindingRecipe(
                new ItemStack(Items.BONE_BLOCK),
                new ItemStack(Items.BONE_MEAL, 9)
        ));
        recipes.add(new QuernGrindingRecipe(
                new ItemStack(ModItems.SAND_CHUNK_SMALL.get()),
                new ItemStack(ModItems.FINE_SAND.get(), 1)
        ));
        recipes.add(new QuernGrindingRecipe(
                new ItemStack(ModItems.SAND_CHUNK.get()),
                new ItemStack(ModItems.FINE_SAND.get(), 2)
        ));
        recipes.add(new QuernGrindingRecipe(
                new ItemStack(ModItems.SAND_CHUNK_LARGE.get()),
                new ItemStack(ModItems.FINE_SAND.get(), 8)
        ));

        return recipes;
    }

    /** 绿陶生坯晾干后物品本身不变，只打上 Dried 标记；JEI 的输出槽要显示晾干后的那一份。 */
    private static ItemStack dried(ItemStack stack) {
        DryingRackBlockEntity.setDried(stack);
        return stack;
    }

    private static List<DryingRecipe> buildDryingRecipes() {
        List<DryingRecipe> recipes = new ArrayList<>();

        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.GREENWARE_CRUCIBLE.get()),
                dried(new ItemStack(ModItems.GREENWARE_CRUCIBLE.get())),
                6000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.GREENWARE_BRICK.get()),
                dried(new ItemStack(ModItems.GREENWARE_BRICK.get())),
                6000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.GREENWARE_BLOWPIPE.get()),
                new ItemStack(ModItems.CERAMIC_BLOWPIPE.get()),
                2000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.GREENWARE_STORAGE_POT.get()),
                dried(new ItemStack(ModItems.GREENWARE_STORAGE_POT.get())),
                6000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.GREENWARE_WATER_JUG.get()),
                dried(new ItemStack(ModItems.GREENWARE_WATER_JUG.get())),
                6000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.GREENWARE_SPINNING_WHORL.get()),
                dried(new ItemStack(ModItems.GREENWARE_SPINNING_WHORL.get())),
                6000
        ));

        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.GREENWARE_SLING_BULLET.get()),
                dried(new ItemStack(ModItems.GREENWARE_SLING_BULLET.get())),
                6000
        ));
        // 母模也靠晾晒架干透，干透了才能挂上炉口
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.MOLD_MASTER.get()),
                dried(new ItemStack(ModItems.MOLD_MASTER.get())),
                6000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.GREENWARE_LADLE.get()),
                dried(new ItemStack(ModItems.GREENWARE_LADLE.get())),
                6000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.GREENWARE_INGOT_MOLD.get()),
                dried(new ItemStack(ModItems.GREENWARE_INGOT_MOLD.get())),
                6000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(Items.WET_SPONGE),
                new ItemStack(Items.SPONGE),
                2000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(Items.KELP),
                new ItemStack(Items.DRIED_KELP),
                2000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(Items.SUGAR_CANE),
                new ItemStack(Items.PAPER),
                2000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.RAWHIDE.get()),
                new ItemStack(ModItems.DRIED_HIDE.get()),
                1200
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(ModItems.LIMED_HIDE.get()),
                new ItemStack(ModItems.DRIED_HIDE.get()),
                400
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(Items.OAK_LEAVES),
                new ItemStack(Items.DEAD_BUSH),
                2000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(Items.SPRUCE_LEAVES),
                new ItemStack(Items.DEAD_BUSH),
                2000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(Items.BIRCH_LEAVES),
                new ItemStack(Items.DEAD_BUSH),
                2000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(Items.JUNGLE_LEAVES),
                new ItemStack(Items.DEAD_BUSH),
                2000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(Items.ACACIA_LEAVES),
                new ItemStack(Items.DEAD_BUSH),
                2000
        ));
        recipes.add(new DryingRecipe(
                new ItemStack(Items.DARK_OAK_LEAVES),
                new ItemStack(Items.DEAD_BUSH),
                2000
        ));

        return recipes;
    }

    private static List<OreCrushingRecipe> buildOreCrushingRecipes() {
        List<OreCrushingRecipe> recipes = new ArrayList<>();

        Map<Item, Item> oreToGrain = new LinkedHashMap<>();
        oreToGrain.put(ModItems.RAW_CHALCOPYRITE.get(), ModItems.CHALCOPYRITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_BORNITE.get(), ModItems.BORNITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_CHALCOCITE.get(), ModItems.CHALCOCITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_COVELLITE.get(), ModItems.COVELLITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_CUBANITE.get(), ModItems.CUBANITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_MALACHITE.get(), ModItems.MALACHITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_AZURITE.get(), ModItems.AZURITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_CUPRITE.get(), ModItems.CUPRITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_TENORITE.get(), ModItems.TENORITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_CHALCANTHITE.get(), ModItems.CHALCANTHITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_BROCHANTITE.get(), ModItems.BROCHANTITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_MIXED_COPPER.get(), ModItems.MIXED_COPPER_GRAIN.get());
        oreToGrain.put(ModItems.RAW_NATIVE_COPPER.get(), ModItems.NATIVE_COPPER_GRAIN.get());
        oreToGrain.put(ModItems.RAW_TETRAHEDRITE.get(), ModItems.TETRAHEDRITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_TENNANTITE.get(), ModItems.TENNANTITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_TORBERNITE.get(), ModItems.TORBERNITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_CUPROVANADITE.get(), ModItems.CUPROVANADITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_CHRYSOCOLLA.get(), ModItems.CHRYSOCOLLA_GRAIN.get());
        oreToGrain.put(ModItems.RAW_MAGNETITE.get(), ModItems.MAGNETITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_SCHEELITE.get(), ModItems.SCHEELITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_GALENA.get(), ModItems.GALENA_GRAIN.get());
        oreToGrain.put(ModItems.RAW_SPHALERITE.get(), ModItems.SPHALERITE_GRAIN.get());
        oreToGrain.put(ModItems.RAW_MOLYBDENITE.get(), ModItems.MOLYBDENITE_GRAIN.get());

        for (Map.Entry<Item, Item> entry : oreToGrain.entrySet()) {
            recipes.add(new OreCrushingRecipe(
                    new ItemStack(entry.getKey()),
                    new ItemStack(entry.getValue()),
                    new ItemStack(ModItems.TEMPER_GROG.get())
            ));
        }

        return recipes;
    }

    private static List<FirePitSmeltingRecipe> buildFirePitSmeltingRecipes() {
        List<FirePitSmeltingRecipe> recipes = new ArrayList<>();

        recipes.add(new FirePitSmeltingRecipe(
                new ItemStack(ModItems.COPPER_BILLET.get()),
                new ItemStack(ModItems.SOFT_COPPER_BILLET.get()),
                200,
                true
        ));

        return recipes;
    }

    private static List<PitKilnFiringRecipe> buildPitKilnFiringRecipes() {
        List<PitKilnFiringRecipe> recipes = new ArrayList<>();

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.GREENWARE_CRUCIBLE.get()),
                new ItemStack(ModItems.GRAY_CRUCIBLE.get()),
                900,
                -30,
                "jei.forgeborneodyssey.pit_kiln.oxygen_reducing",
                true,
                0
        ));

        // 母模进窑烧成陶模：同一个物品、不同 NBT，JEI 里拿它自个儿对自个儿
        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.MOLD_MASTER.get()),
                new ItemStack(ModItems.MOLD_MASTER.get()),
                850,
                30,
                "jei.forgeborneodyssey.pit_kiln.oxygen_oxidizing",
                true,
                0
        ));

        // 外范生坯进窑烧成陶范：烧硬了才上得炉口
        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.MOLD_BLANK.get()),
                new ItemStack(ModItems.FIRED_MOLD.get()),
                850,
                30,
                "jei.forgeborneodyssey.pit_kiln.oxygen_oxidizing",
                true,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.GREENWARE_BRICK.get()),
                new ItemStack(ModItems.FIRED_BRICK.get()),
                1000,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                true,
                300
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.GREENWARE_BLOWPIPE.get()),
                new ItemStack(ModItems.CERAMIC_BLOWPIPE.get()),
                950,
                -50,
                "jei.forgeborneodyssey.pit_kiln.oxygen_strong_reducing",
                true,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.GREENWARE_STORAGE_POT.get()),
                new ItemStack(ModItems.STORAGE_POT.get()),
                600,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                true,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.GREENWARE_WATER_JUG.get()),
                new ItemStack(ModItems.CERAMIC_WATER_JUG.get()),
                600,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                true,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.GREENWARE_SPINNING_WHORL.get()),
                new ItemStack(ModItems.CERAMIC_SPINNING_WHORL.get()),
                600,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                true,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.GREENWARE_SLING_BULLET.get()),
                new ItemStack(ModItems.CERAMIC_SLING_BULLET.get(), 8),
                600,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                true,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.GREENWARE_LADLE.get()),
                new ItemStack(ModItems.CERAMIC_LADLE.get()),
                600,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                true,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.GREENWARE_INGOT_MOLD.get()),
                new ItemStack(ModItems.CERAMIC_INGOT_MOLD.get()),
                600,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                true,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.LIMESTONE_RUBBLE.get()),
                new ItemStack(ModItems.QUICKLIME.get()),
                900,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                false,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.YELLOW_OCHRE.get()),
                new ItemStack(ModItems.RED_OCHRE.get()),
                500,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                false,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.RED_OCHRE.get()),
                new ItemStack(ModItems.DARK_RED_OCHRE.get()),
                700,
                0,
                "jei.forgeborneodyssey.pit_kiln.oxygen_any",
                false,
                0
        ));

        recipes.add(new PitKilnFiringRecipe(
                new ItemStack(ModItems.RED_OCHRE.get()),
                new ItemStack(ModItems.BLACK_OCHRE.get()),
                800,
                -30,
                "jei.forgeborneodyssey.pit_kiln.oxygen_strong_reducing",
                false,
                0
        ));

        return recipes;
    }

    private static List<AxeBendingRecipe> buildAxeBendingRecipes() {
        List<AxeBendingRecipe> recipes = new ArrayList<>();

        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.COPPER_SHEET.get()),
                new ItemStack(ModItems.COPPER_CURVE.get()),
                "axe",
                true
        ));
        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.SILVER_SHEET.get()),
                new ItemStack(ModItems.SILVER_CURVE.get()),
                "axe",
                true
        ));
        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.GOLD_SHEET.get()),
                new ItemStack(ModItems.GOLD_CURVE.get()),
                "axe",
                true
        ));

        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.COPPER_CURVE.get()),
                new ItemStack(ModItems.COPPER_SLOT.get()),
                "axe",
                true
        ));
        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.SILVER_CURVE.get()),
                new ItemStack(ModItems.SILVER_SLOT.get()),
                "axe",
                true
        ));
        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.GOLD_CURVE.get()),
                new ItemStack(ModItems.GOLD_SLOT.get()),
                "axe",
                true
        ));

        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.COPPER_SLOT.get()),
                new ItemStack(ModItems.COPPER_RING.get()),
                "axe",
                true
        ));

        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.COPPER_RING.get()),
                new ItemStack(ModItems.COPPER_HOOK.get()),
                "axe",
                true
        ));

        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.COPPER_HOOK.get()),
                new ItemStack(ModItems.COPPER_PIN.get()),
                "axe",
                true
        ));

        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.SILVER_SLOT.get()),
                new ItemStack(ModItems.SILVER_PIN.get()),
                "axe",
                true
        ));

        recipes.add(new AxeBendingRecipe(
                new ItemStack(ModItems.GOLD_SLOT.get()),
                new ItemStack(ModItems.GOLD_PIN.get()),
                "axe",
                true
        ));

        return recipes;
    }

    /**
     * 合范：两片陶范 + 草拌泥 + 绑扎料，有銎的器再把陶芯一起放进去，一次合成。
     * 实际配方是 ModRecipes 里的自定义配方（型腔存在 NBT 上），JEI 这里用斧做例子。
     */
    /** 五种型式各一条：陶模、两片外范、合范，有銎的再给一根陶芯。 */
    private static List<MoldVarietyRecipe> buildMoldVarietyRecipes() {
        List<MoldVarietyRecipe> recipes = new ArrayList<>();
        for (String form : com.lwx.forgeborneodyssey.menu.MoldCarvingMenu.FORMS) {
            ItemStack master = new ItemStack(ModItems.MOLD_MASTER.get());
            com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(master, form);
            com.lwx.forgeborneodyssey.items.BronzeCasting.markFired(master);
            com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity.setDried(master);

            ItemStack halfA = new ItemStack(ModItems.FIRED_MOLD.get());
            com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(halfA, form);
            com.lwx.forgeborneodyssey.items.BronzeCasting.markPart(halfA, 0);
            com.lwx.forgeborneodyssey.items.BronzeCasting.markFitted(halfA);

            ItemStack halfB = halfA.copy();
            com.lwx.forgeborneodyssey.items.BronzeCasting.markPart(halfB, 1);

            boolean needCore = com.lwx.forgeborneodyssey.items.BronzeCasting.needsCore(form);

            ItemStack joined = new ItemStack(ModItems.JOINED_MOLD.get());
            com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(joined, form);
            if (needCore) {
                com.lwx.forgeborneodyssey.items.BronzeCasting.markCoreSet(joined);
            }

            ItemStack core = ItemStack.EMPTY;
            if (needCore) {
                core = new ItemStack(ModItems.MOLD_CORE.get());
                com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(core, form);
            }
            recipes.add(new MoldVarietyRecipe(master, halfA, halfB, joined, core));
        }
        return recipes;
    }

    private static List<MoldAssemblyRecipe> buildMoldAssemblyRecipes() {
        List<MoldAssemblyRecipe> recipes = new ArrayList<>();
        String form = com.lwx.forgeborneodyssey.items.BronzeCasting.FORM_AXE;

        ItemStack halfA = new ItemStack(ModItems.FIRED_MOLD.get());
        com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(halfA, form);
        com.lwx.forgeborneodyssey.items.BronzeCasting.markPart(halfA, 0);
        com.lwx.forgeborneodyssey.items.BronzeCasting.markFitted(halfA);

        ItemStack halfB = halfA.copy();
        com.lwx.forgeborneodyssey.items.BronzeCasting.markPart(halfB, 1);

        ItemStack core = new ItemStack(ModItems.MOLD_CORE.get());
        com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(core, form);

        ItemStack joined = new ItemStack(ModItems.JOINED_MOLD.get());
        com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(joined, form);
        com.lwx.forgeborneodyssey.items.BronzeCasting.markCoreSet(joined);

        List<ItemStack> inputs = new ArrayList<>();
        inputs.add(halfA);
        inputs.add(halfB);
        inputs.add(new ItemStack(ModItems.DAUB.get()));
        inputs.add(new ItemStack(ModItems.GRASS_FIBER.get()));
        inputs.add(core);
        recipes.add(new MoldAssemblyRecipe(inputs, joined, true));

        return recipes;
    }

    private static List<ChiselCarvingRecipe> buildChiselCarvingRecipes() {
        List<ChiselCarvingRecipe> recipes = new ArrayList<>();

        recipes.add(new ChiselCarvingRecipe(
                new ItemStack(ModItems.COPPER_PIN.get()),
                new ItemStack(ModItems.COPPER_PIN_CHESTPLATE.get()),
                10
        ));
        recipes.add(new ChiselCarvingRecipe(
                new ItemStack(ModItems.SILVER_PIN.get()),
                new ItemStack(ModItems.SILVER_PIN_CHESTPLATE.get()),
                10
        ));
        recipes.add(new ChiselCarvingRecipe(
                new ItemStack(ModItems.GOLD_PIN.get()),
                new ItemStack(ModItems.GOLD_PIN_CHESTPLATE.get()),
                10
        ));

        recipes.add(new ChiselCarvingRecipe(
                new ItemStack(ModItems.COPPER_SLOT.get()),
                new ItemStack(ModItems.COPPER_KNIFE.get()),
                6
        ));
        recipes.add(new ChiselCarvingRecipe(
                new ItemStack(ModItems.SILVER_SLOT.get()),
                new ItemStack(ModItems.SILVER_KNIFE.get()),
                6
        ));
        recipes.add(new ChiselCarvingRecipe(
                new ItemStack(ModItems.GOLD_SLOT.get()),
                new ItemStack(ModItems.GOLD_KNIFE.get()),
                6
        ));

        return recipes;
    }

    private static List<KnappingRecipe> buildKnappingRecipes() {
        List<KnappingRecipe> recipes = new ArrayList<>();

        List<KnappingRecipe.KnappingOutputEntry> retouchOutputs = new ArrayList<>();
        retouchOutputs.add(new KnappingRecipe.KnappingOutputEntry(
                new ItemStack(ModItems.FLINT_KNIFE_HEAD.get()), 40, 100));
        retouchOutputs.add(new KnappingRecipe.KnappingOutputEntry(
                new ItemStack(ModItems.FLINT_ARROWHEAD.get(), 2), 25, 100));
        retouchOutputs.add(new KnappingRecipe.KnappingOutputEntry(
                new ItemStack(ModItems.FLINT_SPEARHEAD.get()), 15, 100));
        retouchOutputs.add(new KnappingRecipe.KnappingOutputEntry(
                new ItemStack(ModItems.FLINT_SHOVEL_HEAD.get()), 10, 100));
        retouchOutputs.add(new KnappingRecipe.KnappingOutputEntry(
                new ItemStack(ModItems.FLINT_SICKLE_HEAD.get()), 5, 100));
        retouchOutputs.add(new KnappingRecipe.KnappingOutputEntry(
                new ItemStack(ModItems.STONE_AXE_HEAD.get()), 5, 100));

        recipes.add(new KnappingRecipe(
                new ItemStack(ModItems.FLINT_FLAKE.get()),
                retouchOutputs,
                "jei.forgeborneodyssey.knapping.flint_flake_desc",
                3
        ));

        List<KnappingRecipe.KnappingOutputEntry> coreShapingOutputs = new ArrayList<>();
        coreShapingOutputs.add(new KnappingRecipe.KnappingOutputEntry(
                new ItemStack(ModItems.STONE_AXE_HEAD.get()), 40, 100));
        coreShapingOutputs.add(new KnappingRecipe.KnappingOutputEntry(
                new ItemStack(ModItems.FLINT_SHOVEL_HEAD.get()), 30, 100));
        coreShapingOutputs.add(new KnappingRecipe.KnappingOutputEntry(
                new ItemStack(ModItems.STONE_HOE_HEAD.get()), 30, 100));

        recipes.add(new KnappingRecipe(
                new ItemStack(ModItems.STONE_CORE.get()),
                coreShapingOutputs,
                "jei.forgeborneodyssey.knapping.stone_core_desc",
                4
        ));

        return recipes;
    }

    private static List<HammerForgingRecipe> buildHammerForgingRecipes() {
        List<HammerForgingRecipe> recipes = new ArrayList<>();

        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.COPPER_BILLET.get()),
                new ItemStack(ModItems.COPPER_SHEET.get()),
                8
        ));
        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.SILVER_BILLET.get()),
                new ItemStack(ModItems.SILVER_SHEET.get()),
                8
        ));
        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.GOLD_BILLET.get()),
                new ItemStack(ModItems.GOLD_SHEET.get()),
                8
        ));
        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.SOFT_COPPER_BILLET.get()),
                new ItemStack(ModItems.COPPER_SHEET.get()),
                8
        ));

        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.COPPER_CURVE.get()),
                new ItemStack(ModItems.COPPER_AXE.get()),
                6
        ));
        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.SILVER_CURVE.get()),
                new ItemStack(ModItems.SILVER_AXE.get()),
                6
        ));
        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.GOLD_CURVE.get()),
                new ItemStack(ModItems.GOLD_AXE.get()),
                6
        ));

        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.COPPER_SLOT.get()),
                new ItemStack(ModItems.COPPER_SWORD_BLADE.get()),
                7
        ));
        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.SILVER_SLOT.get()),
                new ItemStack(ModItems.SILVER_SWORD_BLADE.get()),
                7
        ));
        recipes.add(new HammerForgingRecipe(
                new ItemStack(ModItems.GOLD_SLOT.get()),
                new ItemStack(ModItems.GOLD_SWORD_BLADE.get()),
                7
        ));

        return recipes;
    }
    /** 熔炼炉的配方全在方块实体的分支里，这里照着抄一份，改机制时记得一起改。 */
    private static List<SmeltingFurnaceRecipe> buildSmeltingFurnaceRecipes() {
        List<SmeltingFurnaceRecipe> recipes = new ArrayList<>();

        ItemStack charcoal = new ItemStack(Items.CHARCOAL);
        ItemStack concentrate = new ItemStack(ModItems.ROASTED_COPPER_CONCENTRATE.get());
        ItemStack matte = new ItemStack(ModItems.COPPER_MATTE.get());
        ItemStack copper = new ItemStack(ModItems.CRUDE_COPPER_INGOT.get());
        ItemStack slag = new ItemStack(ModItems.COPPER_SLAG.get());
        ItemStack prill = new ItemStack(ModItems.COPPER_PRILL.get());

        // 一段：生硫化矿下锅，硫把铜铁抱成冰铜
        recipes.add(new SmeltingFurnaceRecipe(
                new ItemStack(ModItems.RAW_CHALCOPYRITE.get()),
                new ItemStack(Items.CHARCOAL),
                matte,
                slag,
                "jei.forgeborneodyssey.smelting_furnace.note.matte"));

        // 焙砂：硫烧干净了，炭床压厚就是一火出铜
        recipes.add(new SmeltingFurnaceRecipe(
                concentrate,
                new ItemStack(Items.CHARCOAL, 2),
                new ItemStack(ModItems.CRUDE_COPPER_INGOT.get(), 3),
                slag,
                "jei.forgeborneodyssey.smelting_furnace.note.concentrate"));

        // 二段：吹炼，四份冰铜配一把石英砂、炭床撤薄，出两份粗铜
        recipes.add(new SmeltingFurnaceRecipe(
                new ItemStack(ModItems.COPPER_MATTE.get(), 4),
                new ItemStack(Items.SAND),
                new ItemStack(ModItems.CRUDE_COPPER_INGOT.get(), 2),
                new ItemStack(ModItems.COPPER_SLAG.get(), 6),
                "jei.forgeborneodyssey.smelting_furnace.note.blow"));

        // 没坐坩埚：只剩铜粒
        recipes.add(new SmeltingFurnaceRecipe(
                concentrate,
                ItemStack.EMPTY,
                prill,
                ItemStack.EMPTY,
                "jei.forgeborneodyssey.smelting_furnace.note.no_crucible"));

        // 锡
        recipes.add(new SmeltingFurnaceRecipe(
                new ItemStack(ModItems.CASSITERITE_CONCENTRATE.get()),
                charcoal,
                new ItemStack(ModItems.CRUDE_TIN_INGOT.get()),
                new ItemStack(ModItems.TIN_OXIDE_SCORIA.get()),
                "jei.forgeborneodyssey.smelting_furnace.note.tin"));

        // 铅
        recipes.add(new SmeltingFurnaceRecipe(
                new ItemStack(ModItems.ROASTED_LEAD_CONCENTRATE.get()),
                charcoal,
                new ItemStack(ModItems.CRUDE_LEAD_INGOT.get()),
                ItemStack.EMPTY,
                "jei.forgeborneodyssey.smelting_furnace.note.lead"));

        // 合金：配比自由，锡铅随手下，成锭只有青铜这一种
        recipes.add(new SmeltingFurnaceRecipe(
                concentrate,
                new ItemStack(ModItems.CASSITERITE_CONCENTRATE.get()),
                new ItemStack(ModItems.BRONZE_INGOT.get()),
                slag,
                "jei.forgeborneodyssey.smelting_furnace.note.bronze"));
        recipes.add(new SmeltingFurnaceRecipe(
                concentrate,
                new ItemStack(ModItems.CASSITERITE_CONCENTRATE.get(), 3),
                new ItemStack(ModItems.BRONZE_INGOT.get()),
                slag,
                "jei.forgeborneodyssey.smelting_furnace.note.tin_heavy"));
        recipes.add(new SmeltingFurnaceRecipe(
                concentrate,
                new ItemStack(ModItems.ROASTED_LEAD_CONCENTRATE.get()),
                new ItemStack(ModItems.BRONZE_INGOT.get()),
                slag,
                "jei.forgeborneodyssey.smelting_furnace.note.leaded"));

        // 铜粒回锅
        recipes.add(new SmeltingFurnaceRecipe(
                new ItemStack(ModItems.COPPER_PRILL.get(), 4),
                charcoal,
                copper,
                ItemStack.EMPTY,
                "jei.forgeborneodyssey.smelting_furnace.note.prills"));

        // 纯回炉：十块出七块
        recipes.add(new SmeltingFurnaceRecipe(
                new ItemStack(ModItems.BRONZE_INGOT.get(), 10),
                ItemStack.EMPTY,
                new ItemStack(ModItems.BRONZE_INGOT.get(), 7),
                ItemStack.EMPTY,
                "jei.forgeborneodyssey.smelting_furnace.note.remelt"));

        return recipes;
    }

}