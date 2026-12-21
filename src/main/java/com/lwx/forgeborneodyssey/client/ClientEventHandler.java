package com.lwx.forgeborneodyssey.client;

import com.lwx.forgeborneodyssey.client.model.BisonModel;
import com.lwx.forgeborneodyssey.client.model.BoneArrowModel;
import com.lwx.forgeborneodyssey.client.model.CrudeStoneSpearModel;
import com.lwx.forgeborneodyssey.client.model.GrassChestplateModel;
import com.lwx.forgeborneodyssey.client.model.GrassHelmetModel;
import com.lwx.forgeborneodyssey.client.model.GrassLeggingsModel;
import com.lwx.forgeborneodyssey.client.model.StoneArrowModel;
import com.lwx.forgeborneodyssey.client.model.StoneSpearModel;
import com.lwx.forgeborneodyssey.client.render.AnvilRenderer;
import com.lwx.forgeborneodyssey.client.render.BisonRenderer;
import com.lwx.forgeborneodyssey.client.renderer.XiaVillagerRenderer;
import com.lwx.forgeborneodyssey.client.render.BoneArrowRenderer;
import com.lwx.forgeborneodyssey.client.render.CarpentryStumpRenderer;

import com.lwx.forgeborneodyssey.client.render.DryingRackRenderer;
import com.lwx.forgeborneodyssey.client.render.FirePitRenderer;
import com.lwx.forgeborneodyssey.client.render.GrassBasketRenderer;
import com.lwx.forgeborneodyssey.client.render.GrindstoneRenderer;
import com.lwx.forgeborneodyssey.client.render.LimePitRenderer;
import com.lwx.forgeborneodyssey.client.render.KilnLidRenderer;
import com.lwx.forgeborneodyssey.client.render.PitKilnRenderer;
import com.lwx.forgeborneodyssey.client.render.QuernRenderer;
import com.lwx.forgeborneodyssey.client.render.PotteryWheelRenderer;
import com.lwx.forgeborneodyssey.client.render.PotteryVesselRenderer;
import com.lwx.forgeborneodyssey.client.render.WoodTroughRenderer;
import com.lwx.forgeborneodyssey.client.render.TanneryVatRenderer;
import com.lwx.forgeborneodyssey.client.render.StoneMortarRenderer;
import com.lwx.forgeborneodyssey.client.render.SmeltingFurnaceRenderer;
import com.lwx.forgeborneodyssey.client.render.StoragePotRenderer;
import com.lwx.forgeborneodyssey.client.render.StoragePitMouthRenderer;
import com.lwx.forgeborneodyssey.client.render.StoneArrowRenderer;
import com.lwx.forgeborneodyssey.client.render.CorpseRenderer;
import com.lwx.forgeborneodyssey.client.render.ThrownCrudeStoneSpearRenderer;
import com.lwx.forgeborneodyssey.client.render.ThrownStoneSpearRenderer;
import com.lwx.forgeborneodyssey.client.render.XiaFurnaceRenderer;
import com.lwx.forgeborneodyssey.client.renderer.StressBlockRenderer;
import com.lwx.forgeborneodyssey.client.screen.AnvilMetalSelectionScreen;
import com.lwx.forgeborneodyssey.client.screen.MoldCarvingScreen;
import com.lwx.forgeborneodyssey.client.screen.GrassBasketScreen;
import com.lwx.forgeborneodyssey.client.screen.StoragePotScreen;
import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModFluids;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.core.registration.ModMenuTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 客户端事件处理器
 */
@Mod.EventBusSubscriber(modid = "forgeborneodyssey", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientEventHandler {

    public static final ModelLayerLocation GRASS_HELMET_LAYER =
            new ModelLayerLocation(new ResourceLocation(ForgeborneOdyssey.MOD_ID, "grass_helmet"), "main");

    public static final ModelLayerLocation GRASS_CHESTPLATE_LAYER =
            new ModelLayerLocation(new ResourceLocation(ForgeborneOdyssey.MOD_ID, "grass_chestplate"), "main");

    public static final ModelLayerLocation GRASS_LEGGINGS_LAYER =
            new ModelLayerLocation(new ResourceLocation(ForgeborneOdyssey.MOD_ID, "grass_leggings"), "main");

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // 注册方块实体渲染器
        event.enqueueWork(() -> {
            BlockEntityRenderers.register(ModBlocks.WOODEN_HOOK_BLOCK_ENTITY.get(),
                com.lwx.forgeborneodyssey.client.render.WoodenHookRenderer::new);
        BlockEntityRenderers.register(ModBlocks.ANVIL_BLOCK_ENTITY.get(), AnvilRenderer::new);
            BlockEntityRenderers.register(ModBlocks.FIRE_PIT_BLOCK_ENTITY.get(), FirePitRenderer::new);
            BlockEntityRenderers.register(ModBlocks.PIT_KILN_BLOCK_ENTITY.get(), PitKilnRenderer::new);
            BlockEntityRenderers.register(ModBlocks.KILN_LID_BLOCK_ENTITY.get(), KilnLidRenderer::new);
            BlockEntityRenderers.register(ModBlocks.STRESS_BLOCK_ENTITY.get(), StressBlockRenderer::new);
            BlockEntityRenderers.register(ModBlocks.DRYING_RACK_BLOCK_ENTITY.get(), DryingRackRenderer::new);
            BlockEntityRenderers.register(ModBlocks.QUERN_BLOCK_ENTITY.get(), QuernRenderer::new);
            BlockEntityRenderers.register(ModBlocks.GRINDSTONE_BLOCK_ENTITY.get(), GrindstoneRenderer::new);
            BlockEntityRenderers.register(ModBlocks.STORAGE_POT_BLOCK_ENTITY.get(), StoragePotRenderer::new);
            BlockEntityRenderers.register(ModBlocks.SMELTING_FURNACE_BLOCK_ENTITY.get(), SmeltingFurnaceRenderer::new);
            BlockEntityRenderers.register(ModBlocks.XIA_GATE_ENTITY.get(), com.lwx.forgeborneodyssey.client.render.XiaGateRenderer::new);
            BlockEntityRenderers.register(ModBlocks.XIA_FURNACE_BLOCK_ENTITY.get(), XiaFurnaceRenderer::new);
            BlockEntityRenderers.register(ModBlocks.CARPENTRY_STUMP_BLOCK_ENTITY.get(), CarpentryStumpRenderer::new);
            BlockEntityRenderers.register(ModBlocks.POTTERY_WHEEL_BLOCK_ENTITY.get(), PotteryWheelRenderer::new);
            BlockEntityRenderers.register(ModBlocks.STORAGE_PIT_MOUTH_BLOCK_ENTITY.get(), StoragePitMouthRenderer::new);
            BlockEntityRenderers.register(ModBlocks.POTTERY_VESSEL_BLOCK_ENTITY.get(), PotteryVesselRenderer::new);
            BlockEntityRenderers.register(ModBlocks.WOOD_TROUGH_BLOCK_ENTITY.get(), WoodTroughRenderer::new);
            BlockEntityRenderers.register(ModBlocks.TANNERY_VAT_BLOCK_ENTITY.get(), TanneryVatRenderer::new);
            BlockEntityRenderers.register(ModBlocks.LIME_PIT_BLOCK_ENTITY.get(), LimePitRenderer::new);
            BlockEntityRenderers.register(ModBlocks.STONE_MORTAR_BLOCK_ENTITY.get(), StoneMortarRenderer::new);

            // 注册透明方块渲染层
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.GREASE_TORCH.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.CHARCOAL_RING.get(), RenderType.cutout());
            // 火塘的火苗贴图（原版 campfire_fire）四周是 alpha=0，默认的 solid 层会把透明像素涂成黑色
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.FIRE_PIT_BLOCK.get(), RenderType.cutout());
            // 熔炼炉的火苗、坩埚里的铜粒都是透明贴图，要走 cutout 才不会出现黑底
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SMELTING_FURNACE.get(), RenderType.cutout());
            // B2 作物模型是 Blockbench 重做的交叉平面 + 透明贴图，必须走 cutout，否则透明像素变黑
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.MILLET_CROP.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.BROOMCORN_MILLET_CROP.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.RICE_CROP.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SOYBEAN_CROP.get(), RenderType.cutout());
            // 熔融金属是半透明的液体，得走 translucent
            ItemBlockRenderTypes.setRenderLayer(ModFluids.MOLTEN_COPPER_BLOCK.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ModFluids.MOLTEN_TIN_BLOCK.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ModFluids.MOLTEN_LEAD_BLOCK.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ModFluids.MOLTEN_BRONZE_BLOCK.get(), RenderType.translucent());
            
            // 注册菜单屏幕
            MenuScreens.register(ModMenuTypes.ANVIL_METAL_SELECTION_MENU.get(), AnvilMetalSelectionScreen::new);
            MenuScreens.register(ModMenuTypes.GRASS_BASKET_MENU.get(), GrassBasketScreen::new);
            MenuScreens.register(ModMenuTypes.STORAGE_POT_MENU.get(), StoragePotScreen::new);
            MenuScreens.register(ModMenuTypes.MOLD_CARVING_MENU.get(), MoldCarvingScreen::new);

            // 注册铜鱼竿的钓鱼状态predicate
            ItemProperties.register(
                ModItems.COPPER_FISHING_ROD.get(),
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "fishing"),
                (stack, level, entity, seed) -> {
                    if (entity == null) return 0.0F;
                    boolean isFishing = false;
                    if (entity instanceof net.minecraft.world.entity.player.Player player) {
                        isFishing = player.fishing != null;
                    }
                    return isFishing ? 1.0F : 0.0F;
                }
            );

            // 注册简易鱼竿的cast属性（抛竿/收竿切换贴图）
            ItemProperties.register(
                ModItems.SIMPLE_FISHING_ROD.get(),
                new ResourceLocation("cast"),
                (stack, level, entity, seed) -> {
                    if (entity == null) return 0.0F;
                    if (entity instanceof net.minecraft.world.entity.player.Player player) {
                        return player.fishing != null ? 1.0F : 0.0F;
                    }
                    return 0.0F;
                }
            );

            // 注册投石索的 pulling 和 pull 属性
            ItemProperties.register(
                ModItems.SLING.get(),
                new ResourceLocation("pulling"),
                (stack, level, entity, seed) -> {
                    if (entity == null) return 0.0F;
                    return entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F;
                }
            );
            ItemProperties.register(
                ModItems.SLING.get(),
                new ResourceLocation("pull"),
                (stack, level, entity, seed) -> {
                    if (entity == null) return 0.0F;
                    if (entity.getUseItem() != stack) return 0.0F;
                    int useTime = entity.getTicksUsingItem();
                    int maxDuration = 40;
                    if (entity instanceof Player player) {
                        ItemStack offhand = player.getOffhandItem();
                        com.lwx.forgeborneodyssey.items.weapons.SlingItem.AmmoQuality quality =
                                com.lwx.forgeborneodyssey.items.weapons.SlingItem.getAmmoQuality(offhand.getItem());
                        if (quality != null) maxDuration = quality.maxDrawDuration;
                    }
                    return com.lwx.forgeborneodyssey.items.weapons.SlingItem.getPowerForTime(useTime, maxDuration);
                }
            );

            // 注册简易弓的 pulling 和 pull 属性（与原版弓一致，支持多张贴图动画）
            ItemProperties.register(
                ModItems.SIMPLE_BOW.get(),
                new ResourceLocation("pulling"),
                (stack, level, entity, seed) -> {
                    if (entity == null) return 0.0F;
                    return entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F;
                }
            );
            ItemProperties.register(
                ModItems.SIMPLE_BOW.get(),
                new ResourceLocation("pull"),
                (stack, level, entity, seed) -> {
                    if (entity == null) return 0.0F;
                    if (entity.getUseItem() != stack) return 0.0F;
                    return (float)(stack.getUseDuration() - entity.getUseItemRemainingTicks()) / 20.0F;
                }
            );

            // 注册皮水袋的 filled 属性（装水/空袋切换贴图）
            ItemProperties.register(
                ModItems.WATERSKIN.get(),
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "filled"),
                (stack, level, entity, seed) -> {
                    net.minecraft.nbt.CompoundTag tag = stack.getTag();
                    if (tag != null && tag.contains("Fluid")) {
                        return 1.0F;
                    }
                    return 0.0F;
                }
            );

            // 注册陶水罐的 filled 属性（按水位切换贴图）
            ItemProperties.register(
                ModItems.CERAMIC_WATER_JUG.get(),
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "filled"),
                (stack, level, entity, seed) -> {
                    net.minecraft.nbt.CompoundTag tag = stack.getTag();
                    if (tag != null && tag.contains("Fluid")) {
                        net.minecraftforge.fluids.FluidStack fluid = net.minecraftforge.fluids.FluidStack.loadFluidStackFromNBT(tag.getCompound("Fluid"));
                        return (float) fluid.getAmount() / com.lwx.forgeborneodyssey.items.CeramicWaterJugItem.CAPACITY;
                    }
                    return 0.0F;
                }
            );

            // 注册陶罐颜色
            net.minecraft.client.color.block.BlockColors blockColors = Minecraft.getInstance().getBlockColors();
            blockColors.register((state, level, pos, tintIndex) -> {
                if (level != null && pos != null) {
                    net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(pos);
                    if (be instanceof com.lwx.forgeborneodyssey.blocks.StoragePotBlockEntity pot) {
                        return pot.getColor();
                    }
                }
                return com.lwx.forgeborneodyssey.blocks.StoragePotBlockEntity.DEFAULT_COLOR;
            }, ModBlocks.STORAGE_POT_BLOCK.get());

            // 制革槽清水片的群系水色：只给 tintindex 0 的面，木纹那些面没 tintindex 不受影响
            blockColors.register((state, level, pos, tintIndex) -> {
                if (tintIndex != 0) {
                    return -1;
                }
                if (level != null && pos != null) {
                    return net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(level, pos);
                }
                return 0x3F76E4;
            }, ModBlocks.TANNERY_VAT.get());

            net.minecraft.client.color.item.ItemColors itemColors = Minecraft.getInstance().getItemColors();
            itemColors.register((stack, tintIndex) -> {
                net.minecraft.nbt.CompoundTag blockEntityTag = stack.getTagElement("BlockEntityTag");
                if (blockEntityTag != null && blockEntityTag.contains("Color")) {
                    return blockEntityTag.getInt("Color");
                }
                return com.lwx.forgeborneodyssey.blocks.StoragePotBlockEntity.DEFAULT_COLOR;
            }, ModItems.STORAGE_POT.get());

            });
        
        // 注册实体渲染器
        event.enqueueWork(() -> {
            // 注册投掷金属珠的渲染器
            net.minecraft.client.renderer.entity.EntityRenderers.register(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.METAL_BEAD_THROWN.get(),
                context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context)
            );
            
            // 注册地表圆石投掷物的渲染器
            net.minecraft.client.renderer.entity.EntityRenderers.register(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.SURFACE_COBBLESTONE_THROWN.get(),
                context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context)
            );

            // 注册投石索弹丸的渲染器
            net.minecraft.client.renderer.entity.EntityRenderers.register(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.SLING_STONE_THROWN.get(),
                context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context)
            );

            // 注册石箭渲染器
            net.minecraft.client.renderer.entity.EntityRenderers.register(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.STONE_ARROW.get(),
                StoneArrowRenderer::new
            );

            // 注册骨箭渲染器
            net.minecraft.client.renderer.entity.EntityRenderers.register(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.BONE_ARROW.get(),
                BoneArrowRenderer::new
            );
        });
    }
    
    /**
     * 注册实体渲染器（Forge专用事件，晚于自动注册，确保自定义渲染器不被覆盖）
     */
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.STONE_SPEAR_THROWN.get(),
                ThrownStoneSpearRenderer::new
        );
        event.registerEntityRenderer(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.CRUDE_STONE_SPEAR_THROWN.get(),
                ThrownCrudeStoneSpearRenderer::new
        );
        event.registerEntityRenderer(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.CORPSE.get(),
                CorpseRenderer::new
        );
        event.registerEntityRenderer(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.BISON.get(),
                BisonRenderer::new
        );
        event.registerEntityRenderer(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.XIA_VILLAGER.get(),
                XiaVillagerRenderer::new
        );
        event.registerEntityRenderer(
                com.lwx.forgeborneodyssey.core.registration.ModEntities.XIA_VILLAGER_CHILD.get(),
                XiaVillagerRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.lwx.forgeborneodyssey.core.registration.ModBlocks.GRASS_BASKET_BLOCK_ENTITY.get(),
                GrassBasketRenderer::new
        );
    }

    /**
     * 注册盔甲材质纹理
     */
    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(GRASS_HELMET_LAYER, GrassHelmetModel::createBodyLayer);
        event.registerLayerDefinition(GRASS_CHESTPLATE_LAYER, GrassChestplateModel::createBodyLayer);
        event.registerLayerDefinition(GRASS_LEGGINGS_LAYER, GrassLeggingsModel::createBodyLayer);
        event.registerLayerDefinition(StoneSpearModel.LAYER_LOCATION, StoneSpearModel::createBodyLayer);
        event.registerLayerDefinition(CrudeStoneSpearModel.LAYER_LOCATION, CrudeStoneSpearModel::createBodyLayer);
        event.registerLayerDefinition(StoneArrowModel.LAYER_LOCATION, StoneArrowModel::createBodyLayer);
        event.registerLayerDefinition(BoneArrowModel.LAYER_LOCATION, BoneArrowModel::createBodyLayer);
        event.registerLayerDefinition(BisonModel.LAYER_LOCATION, BisonModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(new ResourceLocation(ForgeborneOdyssey.MOD_ID, "item/quern_upper"));
        // 石臼的杵：不在方块模型里，只在渲染器里单独画，得自己登记才会被烘出来
        event.register(new ResourceLocation(ForgeborneOdyssey.MOD_ID, "item/mortar_pestle"));
        // 窖穴口的木盖：不是注册物品，只由 StoragePitMouthRenderer 单独画，必须登记才会烘出模型，否则是黑紫 missing model
        event.register(new ResourceLocation(ForgeborneOdyssey.MOD_ID, "item/pit_lid"));
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TutorialTaskOverlay.getToggleKey());
        event.register(ClientHandcraft.getKey());
    }
}
