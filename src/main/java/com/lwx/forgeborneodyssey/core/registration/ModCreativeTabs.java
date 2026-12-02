package com.lwx.forgeborneodyssey.core.registration;

import com.lwx.forgeborneodyssey.blocks.CarpentryStumpBlock;
import com.lwx.forgeborneodyssey.blocks.LoomBlock;
import com.lwx.forgeborneodyssey.blocks.PotteryWheelBlock;
import com.lwx.forgeborneodyssey.blocks.TanneryVatBlock;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = 
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ForgeborneOdyssey.MOD_ID);

    // 方块创造模式标签页
    public static final RegistryObject<CreativeModeTab> BLOCKS_TAB = CREATIVE_MODE_TABS.register("blocks_tab", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.forgeborneodyssey.blocks"))
            .displayItems((parameters, output) -> {
                ModBlocks.BLOCKS.getEntries().forEach(blockRegistryObject -> {
                    var block = blockRegistryObject.get();
                    // 技术性方块（竖炉格子／皮囊／坩埚位）没有物品形态，asItem() 会回 AIR，
                    // 直接 accept 会造出一个 count=0 的空栈，Forge 抛 "The stack count must be 1"。
                    if (block.asItem() == Items.AIR) {
                        return;
                    }
                    // 木工墩一个方块配十件物品（每种木头一件），accept(block) 只会拿 asItem()
                    // 那一件（= 最后注册的诡异），所以这十件单独全列。
                    if (block == ModBlocks.CARPENTRY_STUMP.get()) {
                        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
                            output.accept(CarpentryStumpBlock.itemFor(wood));
                        }
                        return;
                    }
                    // 陶轮同样是一个方块配十件物品（每种木板一件），也得十件全列
                    if (block == ModBlocks.POTTERY_WHEEL.get()) {
                        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
                            output.accept(PotteryWheelBlock.itemFor(wood));
                        }
                        return;
                    }
                    // 织机也是十件物品共用一个方块，同样十件全列
                    // （漏了这一段时，accept(block) 只会拿 asItem()，也就是最后注册的诡异那件）
                    if (block == ModBlocks.LOOM.get()) {
                        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
                            output.accept(LoomBlock.itemFor(wood));
                        }
                        return;
                    }
                    // 制革槽也是十件物品共用一个方块，同样十件全列
                    if (block == ModBlocks.TANNERY_VAT.get()) {
                        for (CarpentryStumpBlock.Wood wood : CarpentryStumpBlock.Wood.values()) {
                            output.accept(TanneryVatBlock.itemFor(wood));
                        }
                        return;
                    }
                    try {
                        output.accept(block);
                    } catch (Exception e) {
                        ForgeborneOdyssey.LOGGER.error("Failed to add block to creative tab: {}",
                            net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block), e);
                    }
                });
                ModGeoBlocks.BLOCKS.getEntries().forEach(blockRegistryObject -> {
                    var block = blockRegistryObject.get();
                    if (block.asItem() == Items.AIR) {
                        return;
                    }
                    try {
                        output.accept(block);
                    } catch (Exception e) {
                        ForgeborneOdyssey.LOGGER.error("Failed to add geo block to creative tab: {}",
                            net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block), e);
                    }
                });
            })
            .icon(() -> new ItemStack(ModBlocks.CUPRITE_ORE.get()))  // 使用模组方块作为图标
            .build()
    );

    // 物品创造模式标签页（除方块外的所有物品，矿石碎块/颗粒除外）
    public static final RegistryObject<CreativeModeTab> ITEMS_TAB = CREATIVE_MODE_TABS.register("items_tab", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.forgeborneodyssey.items"))
            .displayItems((parameters, output) -> {
                ModItems.ITEMS.getEntries().forEach(itemRegistryObject -> {
                    var item = itemRegistryObject.get();
                    if (item instanceof net.minecraft.world.item.BlockItem) {
                        return;
                    }
                    var key = ForgeRegistries.ITEMS.getKey(item);
                    if (key != null) {
                        var path = key.getPath();
                        if (path.startsWith("raw_") && !path.equals("raw_clay")) {
                            return;
                        }
                        // 矿石颗粒都归颗粒标签页；净谷是粮食，名字碰巧也带 _grain，得留在物品页
                        if (path.endsWith("_grain") && !path.equals("hulled_grain")) {
                            return;
                        }
                        if (path.endsWith("_rubble")) {
                            return;
                        }
                    }
                    output.accept(item);
                });
                // 母模：每个器型给一份干透的泥模和一份烧成的陶模（只有陶模能上炉口）
                for (String form : com.lwx.forgeborneodyssey.menu.MoldCarvingMenu.FORMS) {
                    output.accept(driedMaster(form));
                    output.accept(firedMaster(form));
                    output.accept(blank(form));
                    output.accept(wrapped(form));
                    output.accept(firedMold(form, 0));
                    output.accept(firedMold(form, 1));
                    output.accept(joinedMold(form));
                }
                // 陶芯只有斧用得上（有銎）：由烧硬的斧陶模刮出来的那一件
                output.accept(core(ModItems.MOLD_CORE.get(), false));
            })
            .icon(() -> new ItemStack(ModItems.COPPER_BILLET.get()))
            .build()
    );

    // 矿石碎块颗粒创造模式标签页
    public static final RegistryObject<CreativeModeTab> ORE_FRAGMENTS_TAB = CREATIVE_MODE_TABS.register("ore_fragments_tab", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.forgeborneodyssey.ore_fragments"))
            .displayItems((parameters, output) -> {
                // 铜矿石碎块（18种）
                output.accept(ModItems.RAW_CHALCOPYRITE.get());
                output.accept(ModItems.RAW_BORNITE.get());
                output.accept(ModItems.RAW_CHALCOCITE.get());
                output.accept(ModItems.RAW_COVELLITE.get());
                output.accept(ModItems.RAW_CUBANITE.get());
                output.accept(ModItems.RAW_MALACHITE.get());
                output.accept(ModItems.RAW_AZURITE.get());
                output.accept(ModItems.RAW_CUPRITE.get());
                output.accept(ModItems.RAW_TENORITE.get());
                output.accept(ModItems.RAW_CHALCANTHITE.get());
                output.accept(ModItems.RAW_BROCHANTITE.get());
                output.accept(ModItems.RAW_MIXED_COPPER.get());
                output.accept(ModItems.RAW_NATIVE_COPPER.get());
                output.accept(ModItems.RAW_TETRAHEDRITE.get());
                output.accept(ModItems.RAW_TENNANTITE.get());
                output.accept(ModItems.RAW_TORBERNITE.get());
                output.accept(ModItems.RAW_CUPROVANADITE.get());
                output.accept(ModItems.RAW_CHRYSOCOLLA.get());

                // 矽卡岩型矿床原矿碎块（7种）
                output.accept(ModItems.RAW_MAGNETITE.get());
                output.accept(ModItems.RAW_SCHEELITE.get());
                output.accept(ModItems.RAW_GALENA.get());
                output.accept(ModItems.RAW_SPHALERITE.get());
                output.accept(ModItems.RAW_MOLYBDENITE.get());
                output.accept(ModItems.RAW_CASSITERITE.get());
                output.accept(ModItems.RAW_CASSITERITE_SAND.get());

                // 铜矿石颗粒（18种）
                output.accept(ModItems.CHALCOPYRITE_GRAIN.get());
                output.accept(ModItems.BORNITE_GRAIN.get());
                output.accept(ModItems.CHALCOCITE_GRAIN.get());
                output.accept(ModItems.COVELLITE_GRAIN.get());
                output.accept(ModItems.CUBANITE_GRAIN.get());
                output.accept(ModItems.MALACHITE_GRAIN.get());
                output.accept(ModItems.AZURITE_GRAIN.get());
                output.accept(ModItems.CUPRITE_GRAIN.get());
                output.accept(ModItems.TENORITE_GRAIN.get());
                output.accept(ModItems.CHALCANTHITE_GRAIN.get());
                output.accept(ModItems.BROCHANTITE_GRAIN.get());
                output.accept(ModItems.MIXED_COPPER_GRAIN.get());
                output.accept(ModItems.NATIVE_COPPER_GRAIN.get());
                output.accept(ModItems.TETRAHEDRITE_GRAIN.get());
                output.accept(ModItems.TENNANTITE_GRAIN.get());
                output.accept(ModItems.TORBERNITE_GRAIN.get());
                output.accept(ModItems.CUPROVANADITE_GRAIN.get());
                output.accept(ModItems.CHRYSOCOLLA_GRAIN.get());

                // 矽卡岩型矿床原矿颗粒（5种）
                output.accept(ModItems.MAGNETITE_GRAIN.get());
                output.accept(ModItems.SCHEELITE_GRAIN.get());
                output.accept(ModItems.GALENA_GRAIN.get());
                output.accept(ModItems.SPHALERITE_GRAIN.get());
                output.accept(ModItems.MOLYBDENITE_GRAIN.get());

                // 岩石碎片（8种）
                output.accept(ModItems.SHALE_RUBBLE.get());
                output.accept(ModItems.SANDSTONE_RUBBLE.get());
                output.accept(ModItems.LIMESTONE_RUBBLE.get());
                output.accept(ModItems.QUARTZITE_RUBBLE.get());
                output.accept(ModItems.GABBRO_RUBBLE.get());
                output.accept(ModItems.QUARTZ_VEIN_RUBBLE.get());
                output.accept(ModItems.SERICITIZED_RUBBLE.get());
                output.accept(ModItems.CHLORITE_RUBBLE.get());
            })
            .icon(() -> new ItemStack(ModItems.RAW_CHALCOPYRITE.get()))  // 使用黄铜矿碎块作为图标
            .build()
    );

    /** 创造栏里的母模：已经晾干、刻好型腔，能直接拿去烧。 */
    private static ItemStack driedMaster(String form) {
        ItemStack stack = new ItemStack(ModItems.MOLD_MASTER.get());
        com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(stack, form);
        com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity.setDried(stack);
        return stack;
    }

    /** 创造栏里的陶模：烧过的母模，能直接挂炉口浇铸。 */
    private static ItemStack firedMaster(String form) {
        ItemStack stack = driedMaster(form);
        com.lwx.forgeborneodyssey.items.BronzeCasting.markFired(stack);
        return stack;
    }

    /** 创造栏里的外范生坯：从该型式的陶模上翻下来的一整片。 */
    private static ItemStack blank(String form) {
        ItemStack stack = new ItemStack(ModItems.MOLD_BLANK.get());
        com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(stack, form);
        return stack;
    }

    /** 创造栏里的裹泥陶模：已干透，可以直接右键拆开。 */
    private static ItemStack wrapped(String form) {
        ItemStack stack = new ItemStack(ModItems.WRAPPED_MOLD.get());
        com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(stack, form);
        com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity.setDried(stack);
        return stack;
    }

    /** 创造栏里的陶范：一片带型式与块号，能直接挂上炉口。 */
    private static ItemStack firedMold(String form, int part) {
        ItemStack stack = new ItemStack(ModItems.FIRED_MOLD.get());
        com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(stack, form);
        com.lwx.forgeborneodyssey.items.BronzeCasting.markPart(stack, part);
        com.lwx.forgeborneodyssey.items.BronzeCasting.markFitted(stack);
        return stack;
    }

    /** 创造栏里的合范：两片已合，有銎的型式连着芯一起插好。 */
    private static ItemStack joinedMold(String form) {
        ItemStack stack = new ItemStack(ModItems.JOINED_MOLD.get());
        com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(stack, form);
        if (com.lwx.forgeborneodyssey.items.BronzeCasting.needsCore(form)) {
            com.lwx.forgeborneodyssey.items.BronzeCasting.markCoreSet(stack);
        }
        return stack;
    }

    /** 创造栏里的芯：按斧的有銎压好型，干透。 */
    private static ItemStack core(net.minecraft.world.item.Item item, boolean dried) {
        ItemStack stack = new ItemStack(item);
        com.lwx.forgeborneodyssey.items.BronzeCasting.markForm(stack,
                com.lwx.forgeborneodyssey.items.BronzeCasting.FORM_AXE);
        if (dried) {
            com.lwx.forgeborneodyssey.blocks.DryingRackBlockEntity.setDried(stack);
        }
        return stack;
    }
}