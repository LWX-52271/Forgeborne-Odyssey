package com.lwx.forgeborneodyssey.core;

import com.lwx.forgeborneodyssey.blocks.CopperGrassFlowerBlock;
import com.lwx.forgeborneodyssey.entities.BisonEntity;
import com.lwx.forgeborneodyssey.world.ModBiomeModifiers;
import com.lwx.forgeborneodyssey.core.registration.ModBiomeModifiersRegistry;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.core.registration.ModFluids;
import com.lwx.forgeborneodyssey.core.registration.ModCreativeTabs;
import com.lwx.forgeborneodyssey.core.registration.ModEntities;
import com.lwx.forgeborneodyssey.core.registration.ModItems;
import com.lwx.forgeborneodyssey.core.registration.ModMenuTypes;
import com.lwx.forgeborneodyssey.core.registration.ModPotions;
import com.lwx.forgeborneodyssey.core.registration.ModRecipes;
import com.lwx.forgeborneodyssey.core.registration.ModSounds;
import com.lwx.forgeborneodyssey.core.registration.ModStructures;
import com.lwx.forgeborneodyssey.loot.GradeLootModifier;
import com.lwx.forgeborneodyssey.loot.DirtCobbleLootModifier;
import com.lwx.forgeborneodyssey.loot.LeafStickRemovalModifier;
import com.lwx.forgeborneodyssey.loot.AnimalFatLootModifier;
import com.lwx.forgeborneodyssey.loot.RawhideLootModifier;
import com.lwx.forgeborneodyssey.world.BoulderFeature;
import com.lwx.forgeborneodyssey.world.CopperGrassFlowerFeature;
import com.lwx.forgeborneodyssey.world.CopperGrassFlowerGeneration;
import com.lwx.forgeborneodyssey.world.CopperOrePlacedFeatures;
import com.lwx.forgeborneodyssey.world.ModNaturalMetalConfiguredFeatures;
import com.lwx.forgeborneodyssey.world.ModNaturalMetalPlacedFeatures;
import com.lwx.forgeborneodyssey.world.ModPlacedFeatures;
import com.lwx.forgeborneodyssey.world.NaturalMetalsGeneration;
import com.lwx.forgeborneodyssey.world.StrataFeature;
import com.lwx.forgeborneodyssey.world.dem.MesaTopCleanFeature;
import com.lwx.forgeborneodyssey.world.TalusFeature;
import com.lwx.forgeborneodyssey.blocks.IndicatorFlowerBlock;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import com.lwx.forgeborneodyssey.world.SimpleWorldGen;
import com.lwx.forgeborneodyssey.world.SurfaceCobblestoneFeature;

import com.lwx.forgeborneodyssey.world.TestOreGeneration;
import com.mojang.serialization.Codec;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.data.DatapackBuiltinEntriesProvider;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.data.event.GatherDataEvent;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Set;

/**
 * Forgeborne Odyssey 主类
 */
@Mod("forgeborneodyssey")
@Mod.EventBusSubscriber(modid = "forgeborneodyssey", bus = Mod.EventBusSubscriber.Bus.MOD)
public class ForgeborneOdyssey {
    public static final Logger LOGGER = LogManager.getLogger();
    public static final String MOD_ID = "forgeborneodyssey";
    
    // 网络通道
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel PACKET_HANDLER = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(MOD_ID, "main_channel"),
        () -> PROTOCOL_VERSION,
        PROTOCOL_VERSION::equals,
        PROTOCOL_VERSION::equals
    );
    
    // 添加特征注册
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, MOD_ID);
    
    // 注册全局战利品修改器
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT_MODIFIERS = 
        DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);
    public static final RegistryObject<Codec<GradeLootModifier>> GRADE_LOOT_MODIFIER = 
        LOOT_MODIFIERS.register("grade_loot_modifier", () -> GradeLootModifier.CODEC);
    
    public static final RegistryObject<Codec<AnimalFatLootModifier>> ANIMAL_FAT_LOOT_MODIFIER = 
        LOOT_MODIFIERS.register("animal_fat_loot_modifier", () -> AnimalFatLootModifier.CODEC);

    public static final RegistryObject<Codec<RawhideLootModifier>> RAWHIDE_LOOT_MODIFIER = 
        LOOT_MODIFIERS.register("rawhide_loot_modifier", () -> RawhideLootModifier.CODEC);

    /** 树叶不再掉木棍：把树叶产出里的 minecraft:stick 滤掉，只留「有韧性的树枝」。 */
    public static final RegistryObject<Codec<LeafStickRemovalModifier>> LEAF_STICK_REMOVAL_MODIFIER =
        LOOT_MODIFIERS.register("leaf_stick_removal", () -> LeafStickRemovalModifier.CODEC);

    /** 挖泥土偶尔掉一块地表圆石块，给开局一个稳定的石头来源。 */
    public static final RegistryObject<Codec<DirtCobbleLootModifier>> DIRT_COBBLE_LOOT_MODIFIER =
        LOOT_MODIFIERS.register("dirt_cobble", () -> DirtCobbleLootModifier.CODEC);
    
    // 注册地表圆石特征
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> SURFACE_COBBLESTONE_FEATURE = 
        FEATURES.register("surface_cobblestone_feature", () -> new SurfaceCobblestoneFeature(NoneFeatureConfiguration.CODEC));
    
    // 崮顶清理：top_layer_modification 阶段抹掉盖顶的树与积雪（见 MesaTopCleanFeature）
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> MESA_TOP_CLEAN_FEATURE =
        FEATURES.register("mesa_top_clean", () -> new MesaTopCleanFeature(NoneFeatureConfiguration.CODEC));

    // 注册砾石特征
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> BOULDER_FEATURE = 
        FEATURES.register("boulder_feature", () -> new BoulderFeature(NoneFeatureConfiguration.CODEC));
    
    // 注册自然金属特征（使用独立的 Codec）
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> NATURAL_COPPER_FEATURE = 
        FEATURES.register("natural_copper_feature", () -> new NaturalMetalsGeneration.NaturalMetalSurfaceFeature(ModBlocks.NATURAL_COPPER_BLOCK));
    
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> NATURAL_SILVER_FEATURE = 
        FEATURES.register("natural_silver_feature", () -> new NaturalMetalsGeneration.NaturalMetalSurfaceFeature(ModBlocks.NATURAL_SILVER_BLOCK));
    
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> NATURAL_GOLD_FEATURE = 
        FEATURES.register("natural_gold_feature", () -> new NaturalMetalsGeneration.NaturalMetalSurfaceFeature(ModBlocks.NATURAL_GOLD_BLOCK));

    public static final RegistryObject<Feature<NoneFeatureConfiguration>> COPPER_GRASS_FLOWER_FEATURE = 
        FEATURES.register("copper_grass_flower_feature", () -> new CopperGrassFlowerFeature(NoneFeatureConfiguration.CODEC));

    // Phase 5（P5-3）：坡积岩屑
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> TALUS_FEATURE =
        FEATURES.register("talus_feature", () -> new TalusFeature(NoneFeatureConfiguration.CODEC));

    /** 聚落水井：方形木井框 + 地表圆石井台，井底见水。 */
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> WELL_FEATURE =
        FEATURES.register("well_feature", () -> new com.lwx.forgeborneodyssey.world.WellFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> SMALL_WELL_FEATURE =
        FEATURES.register("small_well_feature", () -> new com.lwx.forgeborneodyssey.world.SmallWellFeature(NoneFeatureConfiguration.CODEC));
    /** 袋状窖穴：口一格、肚两格、深三格，口上盖草泥。 */
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> SETTLEMENT_FEATURE =
        FEATURES.register("settlement_feature", () -> new com.lwx.forgeborneodyssey.world.SettlementFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> STORAGE_PIT_FEATURE =
        FEATURES.register("storage_pit_feature", () -> new com.lwx.forgeborneodyssey.world.StoragePitFeature(NoneFeatureConfiguration.CODEC));    public static final RegistryObject<Feature<NoneFeatureConfiguration>> SQUARE_SHALLOW_PIT_HOUSE_FEATURE =
        FEATURES.register("square_shallow_pit_house_feature", () -> new com.lwx.forgeborneodyssey.world.PitHouseFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> TWO_ROOM_PIT_HOUSE_FEATURE =
            FEATURES.register("two_room_pit_house_feature", () -> new com.lwx.forgeborneodyssey.world.PitHouseFeature(
                    NoneFeatureConfiguration.CODEC, "two_room_pit_house"));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> ROUND_SINGLE_CHAMBER_PIT_HOUSE_FEATURE =
            FEATURES.register("round_single_chamber_pit_house_feature", () -> new com.lwx.forgeborneodyssey.world.PitHouseFeature(
                    NoneFeatureConfiguration.CODEC, "round_single_chamber_pit_house"));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> RECTANGULAR_PIT_HOUSE_WITH_HALL_FEATURE =
            FEATURES.register("rectangular_pit_house_with_hall_feature", () -> new com.lwx.forgeborneodyssey.world.PitHouseFeature(
                    NoneFeatureConfiguration.CODEC, "rectangular_pit_house_with_hall"));

    public static final RegistryObject<Feature<NoneFeatureConfiguration>> ROUND_DEEP_PIT_HOUSE_FEATURE =
            FEATURES.register("round_deep_pit_house_feature", () -> new com.lwx.forgeborneodyssey.world.PitHouseFeature(
                    NoneFeatureConfiguration.CODEC, "round_deep_pit_house"));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> ROUND_GROUND_HOUSE_FEATURE =
            FEATURES.register("round_ground_house_feature", () -> new com.lwx.forgeborneodyssey.world.PitHouseFeature(
                    NoneFeatureConfiguration.CODEC, "round_ground_house"));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> GALLERY_GROUND_HOUSE_FEATURE =
            FEATURES.register("gallery_ground_house_feature", () -> new com.lwx.forgeborneodyssey.world.PitHouseFeature(
                    NoneFeatureConfiguration.CODEC, "gallery_ground_house"));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> RAISED_PLATFORM_HOUSE_FEATURE =
            FEATURES.register("raised_platform_house_feature", () -> new com.lwx.forgeborneodyssey.world.PitHouseFeature(
                    NoneFeatureConfiguration.CODEC, "raised_platform_house"));

    // 地层：在世界生成阶段一次成型（替代区块加载后的逐格替换）
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> STRATA_FEATURE =
        FEATURES.register("strata_feature", () -> new StrataFeature(NoneFeatureConfiguration.CODEC));


    

    public static ResourceLocation loc(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    public ForgeborneOdyssey() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // 注册所有内容
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModGeoBlocks.BLOCKS.register(modEventBus);
        ModGeoBlocks.ITEMS.register(modEventBus);
        ModPotions.POTIONS.register(modEventBus);
        ModItems.initMetalContainers(); // 初始化金属物品容器
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        // 注册 BlockEntity
        ModBlocks.BLOCK_ENTITIES.register(modEventBus);
        // 注册熔融金属流体（类型 / 源与流 / 流体方块）
        ModFluids.FLUID_TYPES.register(modEventBus);
        ModFluids.FLUIDS.register(modEventBus);
        ModFluids.FLUID_BLOCKS.register(modEventBus);
        // 注册菜单类型
        ModMenuTypes.MENUS.register(modEventBus);
                
        // 注册自定义音效
        ModSounds.register(modEventBus);
        
        // 注册配方类型和序列化器
        ModRecipes.register(modEventBus);
        
        // 注册特征
        FEATURES.register(modEventBus);
        LOOT_MODIFIERS.register(modEventBus);

        // 注册结构
        ModStructures.PLACEMENTS.register(modEventBus);
        ModStructures.STRUCTURE_TYPES.register(modEventBus);
        ModStructures.STRUCTURE_PIECE_TYPES.register(modEventBus);

        // 添加生物群系修饰符注册（重要！）
        ModBiomeModifiersRegistry.BIOME_MODIFIERS.register(modEventBus);
        // 调用 ModBiomeModifiers 的注册方法
        ModBiomeModifiers.register(modEventBus);
        
        // 注册数据生成事件
        modEventBus.addListener(this::gatherData);
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::onRegister);
        
        // 客户端专用注册
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modEventBus.addListener(this::registerBlockColors);
        }
        
        // 初始化配置文件
        com.lwx.forgeborneodyssey.util.ConfigManager.initialize();

        // 注册命令监听器（ModEventHandlers 已通过 @Mod.EventBusSubscriber 自动注册，无需显式注册）

        LOGGER.info("Forgeborne Odyssey v1.0 已加载");
    }

    /**
     * 注册自定义密度函数类型：
     * {@code forgeborneodyssey:dem_height}（真实地形高度图）与
     * {@code forgeborneodyssey:dem_blend}（把 DEM 样片羽化嵌进省份地形）。
     */
    private void onRegister(final net.minecraftforge.registries.RegisterEvent event) {
        if (event.getRegistryKey().equals(net.minecraft.core.registries.Registries.DENSITY_FUNCTION_TYPE)) {
            event.register(net.minecraft.core.registries.Registries.DENSITY_FUNCTION_TYPE,
                    new net.minecraft.resources.ResourceLocation(MOD_ID, "dem_height"),
                    () -> net.minecraft.util.KeyDispatchDataCodec
                            .of(com.lwx.forgeborneodyssey.world.dem.DemHeightDensityFunction.CODEC).codec());
            event.register(net.minecraft.core.registries.Registries.DENSITY_FUNCTION_TYPE,
                    new net.minecraft.resources.ResourceLocation(MOD_ID, "dem_blend"),
                    () -> net.minecraft.util.KeyDispatchDataCodec
                            .of(com.lwx.forgeborneodyssey.world.dem.DemBlendDensityFunction.CODEC).codec());
        }
    }

    /**
     * 把地形参数的版本戳打进日志，避免“到底打没打包进新 JSON”这种反复猜。
     * 戳由 tools/dev/gen_real_terrain_worldgen.py 生成。
     */
    private static void logTerrainBuildStamp() {
        try (java.io.InputStream in = ForgeborneOdyssey.class.getResourceAsStream("/forgeborneodyssey_terrain_build.txt")) {
            if (in == null) {
                LOGGER.warn("真实地形参数版本: <未找到版本戳文件>");
                return;
            }
            String stamp = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
            LOGGER.info("真实地形参数版本: {}", stamp);
        } catch (Exception e) {
            LOGGER.warn("读取地形版本戳失败", e);
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        // 通用设置代码
        LOGGER.info("Forgeborne Odyssey 通用设置完成");
        logTerrainBuildStamp();
        
        // 注册网络消息
        event.enqueueWork(() -> {
            com.lwx.forgeborneodyssey.network.ModMessages.register();
        });

        // 火塘熬脂：生动物脂 → 脂油（20 秒）
        event.enqueueWork(() -> {
            FoodCookingRecipes.addRecipe(ModItems.ANIMAL_FAT.get(), ModItems.RENDERED_FAT.get(), 400);
        });

        // 连线土壤草皮↔裸土配对
        event.enqueueWork(() -> {
            com.lwx.forgeborneodyssey.blocks.SoilBlock.registerPair(
                com.lwx.forgeborneodyssey.blocks.SoilType.MOLLISOL,
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.MOLLISOL_GRASS_SOIL.get(),
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.MOLLISOL_SOIL.get());
            com.lwx.forgeborneodyssey.blocks.SoilBlock.registerPair(
                com.lwx.forgeborneodyssey.blocks.SoilType.ALFISOL,
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.ALFISOL_GRASS_SOIL.get(),
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.ALFISOL_SOIL.get());
            com.lwx.forgeborneodyssey.blocks.SoilBlock.registerPair(
                com.lwx.forgeborneodyssey.blocks.SoilType.SPODOSOL,
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.SPODOSOL_GRASS_SOIL.get(),
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.SPODOSOL_SOIL.get());
            com.lwx.forgeborneodyssey.blocks.SoilBlock.registerPair(
                com.lwx.forgeborneodyssey.blocks.SoilType.OXISOL,
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.OXISOL_GRASS_SOIL.get(),
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.OXISOL_SOIL.get());
            com.lwx.forgeborneodyssey.blocks.SoilBlock.registerPair(
                com.lwx.forgeborneodyssey.blocks.SoilType.VERTISOL,
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.VERTISOL_GRASS_SOIL.get(),
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.VERTISOL_SOIL.get());
            com.lwx.forgeborneodyssey.blocks.SoilBlock.registerPair(
                com.lwx.forgeborneodyssey.blocks.SoilType.HISTOSOL,
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.HISTOSOL_GRASS_SOIL.get(),
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.HISTOSOL_SOIL.get());
            com.lwx.forgeborneodyssey.blocks.SoilBlock.registerPair(
                com.lwx.forgeborneodyssey.blocks.SoilType.ENTISOL,
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.ENTISOL_GRASS_SOIL.get(),
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.ENTISOL_SOIL.get());
            com.lwx.forgeborneodyssey.blocks.SoilBlock.registerPair(
                com.lwx.forgeborneodyssey.blocks.SoilType.GELISOL,
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.GELISOL_GRASS_SOIL.get(),
                (com.lwx.forgeborneodyssey.blocks.SoilBlock) ModBlocks.GELISOL_SOIL.get());
        });

        // 铜草花酿造配方：粗制药水 + 铜草花 → 矿工药剂
        event.enqueueWork(() -> {
            ItemStack minerPotion = PotionUtils.setPotion(
                    new ItemStack(Items.POTION), ModPotions.MINER_POTION.get());
            ItemStack awkwardPotion = PotionUtils.setPotion(
                    new ItemStack(Items.POTION), Potions.AWKWARD);
            BrewingRecipeRegistry.addRecipe(
                    Ingredient.of(awkwardPotion),
                    Ingredient.of(ModItems.COPPER_GRASS_FLOWER_ITEM.get()),
                    minerPotion);
        });

        // 注册野牛生成放置规则（在草地等固体方块上生成）
        event.enqueueWork(() -> {
            SpawnPlacements.register(
                ModEntities.BISON.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Animal::checkAnimalSpawnRules
            );
        });
    }

    private void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((BlockState state, BlockAndTintGetter level, BlockPos pos, int tintIndex) -> {
            if (level == null || pos == null) {
                return CopperGrassFlowerBlock.getColorForCopperCount(0);
            }
            int copperCount = CopperGrassFlowerBlock.countCopperOresBelow(level, pos);
            return CopperGrassFlowerBlock.getColorForCopperCount(copperCount);
        }, ModBlocks.COPPER_GRASS_FLOWER.get());

        // Phase 5（P5-4）：指示植物的花色由矿床金属类型决定
        event.register((state, level, pos, tintIndex) ->
            state.getValue(IndicatorFlowerBlock.METAL).color(), ModBlocks.INDICATOR_FLOWER.get());

        // 清水面按当地水色染色：储物罐的水面模型带 tintindex 0（制革槽的清水改由 BER 画，直接用群系水色）
        event.register((state, level, pos, tintIndex) -> {
            if (level != null && pos != null) {
                return BiomeColors.getAverageWaterColor(level, pos);
            }
            return 0x3F76E4;
        }, ModBlocks.STORAGE_POT_BLOCK.get());
    }

    @SubscribeEvent
    public static void onEntityAttributeCreation(net.minecraftforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(ModEntities.BISON.get(), BisonEntity.createAttributes().build());
        event.put(ModEntities.XIA_VILLAGER.get(), com.lwx.forgeborneodyssey.entities.XiaVillagerEntity.createAttributes().build());
        event.put(ModEntities.XIA_VILLAGER_CHILD.get(), com.lwx.forgeborneodyssey.entities.XiaVillagerEntity.createAttributes().build());
    }

    @SubscribeEvent
    public void gatherData(GatherDataEvent event) {
        if (event.includeServer()) {
            var generator = event.getGenerator();
            var packOutput = generator.getPackOutput();
            var lookupProvider = event.getLookupProvider();

            RegistrySetBuilder registryBuilder = new RegistrySetBuilder()
                    .add(Registries.CONFIGURED_FEATURE, context -> {
                        com.lwx.forgeborneodyssey.world.ModConfiguredFeatures.bootstrap(context);
                        com.lwx.forgeborneodyssey.world.CopperOreGeneration.bootstrapConfigured(context);
                        com.lwx.forgeborneodyssey.world.TestOreGeneration.bootstrapConfigured(context);
                        com.lwx.forgeborneodyssey.world.ModNaturalMetalConfiguredFeatures.bootstrap(context);
                        com.lwx.forgeborneodyssey.world.SimpleWorldGen.bootstrapConfigured(context);
                        com.lwx.forgeborneodyssey.world.CopperGrassFlowerGeneration.bootstrapConfigured(context);
                    })
                    .add(Registries.PLACED_FEATURE, context -> {
                        com.lwx.forgeborneodyssey.world.ModPlacedFeatures.bootstrap(context);
                        com.lwx.forgeborneodyssey.world.CopperOrePlacedFeatures.bootstrapPlaced(context);
                        com.lwx.forgeborneodyssey.world.TestOreGeneration.bootstrapPlaced(context);
                        com.lwx.forgeborneodyssey.world.ModNaturalMetalPlacedFeatures.bootstrap(context);
                        com.lwx.forgeborneodyssey.world.SimpleWorldGen.bootstrapPlaced(context);
                        com.lwx.forgeborneodyssey.world.CopperGrassFlowerGeneration.bootstrapPlaced(context);
                    })
                    .add(ForgeRegistries.Keys.BIOME_MODIFIERS, context -> {
                        com.lwx.forgeborneodyssey.world.ModBiomeModifiers.bootstrap(context);
                        com.lwx.forgeborneodyssey.world.CopperOreBiomeModifiers.bootstrap(context);
                        com.lwx.forgeborneodyssey.world.TestOreGeneration.bootstrapBiomeModifier(context);
                        com.lwx.forgeborneodyssey.world.NaturalMetalBiomeModifiers.bootstrap(context);
                        com.lwx.forgeborneodyssey.world.SimpleWorldGen.bootstrapBiomeModifier(context);
                        com.lwx.forgeborneodyssey.world.CopperGrassFlowerGeneration.bootstrapBiomeModifier(context);
                        })
                    .add(Registries.STRUCTURE, context -> {
                        com.lwx.forgeborneodyssey.world.OpenPitMineRuinGeneration.bootstrapStructure(context);
                        com.lwx.forgeborneodyssey.world.ShaftMineRuinGeneration.bootstrapStructure(context);
                        com.lwx.forgeborneodyssey.world.StoneWorkshopRemainsGeneration.bootstrapStructure(context);
                        com.lwx.forgeborneodyssey.world.XiaVillageGeneration.bootstrapStructure(context);
                    })
                    .add(Registries.STRUCTURE_SET, context -> {
                        com.lwx.forgeborneodyssey.world.OpenPitMineRuinGeneration.bootstrapStructureSet(context);
                        com.lwx.forgeborneodyssey.world.ShaftMineRuinGeneration.bootstrapStructureSet(context);
                        com.lwx.forgeborneodyssey.world.StoneWorkshopRemainsGeneration.bootstrapStructureSet(context);
                        com.lwx.forgeborneodyssey.world.XiaVillageGeneration.bootstrapStructureSet(context);
                    });

            generator.addProvider(event.includeServer(),
                    new DatapackBuiltinEntriesProvider(packOutput, lookupProvider, registryBuilder, Set.of(MOD_ID)));
        }
    }
}