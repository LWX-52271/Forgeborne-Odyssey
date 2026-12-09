package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import com.lwx.forgeborneodyssey.geology.ModGeoBlocks;
import com.lwx.forgeborneodyssey.geology.RockClass;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ForgeBiomeModifiers;

import java.util.List;

/**
 * 简化的世界生成测试类
 */
public class SimpleWorldGen {
    // 简单的测试配置
    public static final ResourceKey<ConfiguredFeature<?, ?>> SIMPLE_ORE_KEY = 
        ResourceKey.create(Registries.CONFIGURED_FEATURE, 
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "simple_test_ore"));
    
    public static final ResourceKey<PlacedFeature> SIMPLE_ORE_PLACED_KEY = 
        ResourceKey.create(Registries.PLACED_FEATURE, 
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "simple_test_ore_placed"));
    
    public static final ResourceKey<BiomeModifier> ADD_SIMPLE_ORE = 
        ResourceKey.create(net.minecraftforge.registries.ForgeRegistries.Keys.BIOME_MODIFIERS, 
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "add_simple_test_ore"));

    public static final ResourceKey<ConfiguredFeature<?, ?>> OCHRE_DEPOSIT_KEY = 
        ResourceKey.create(Registries.CONFIGURED_FEATURE, 
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "ochre_deposit"));
    
    public static final ResourceKey<PlacedFeature> OCHRE_DEPOSIT_PLACED_KEY = 
        ResourceKey.create(Registries.PLACED_FEATURE, 
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "ochre_deposit_placed"));
    
    public static final ResourceKey<BiomeModifier> ADD_OCHRE_DEPOSIT = 
        ResourceKey.create(net.minecraftforge.registries.ForgeRegistries.Keys.BIOME_MODIFIERS, 
            new ResourceLocation(ForgeborneOdyssey.MOD_ID, "add_ochre_deposit"));
    
    public static void bootstrapConfigured(BootstapContext<ConfiguredFeature<?, ?>> context) {
        var stoneReplaceables = new TagMatchTest(net.minecraft.tags.BlockTags.STONE_ORE_REPLACEABLES);
        var deepslateReplaceables = new TagMatchTest(net.minecraft.tags.BlockTags.DEEPSLATE_ORE_REPLACEABLES);
        
        List<OreConfiguration.TargetBlockState> targets = List.of(
            OreConfiguration.target(stoneReplaceables, ModGeoBlocks.getBlock(RockClass.SHALE).defaultBlockState()),
            OreConfiguration.target(deepslateReplaceables, ModGeoBlocks.getBlock(RockClass.SHALE).defaultBlockState())
        );
        
        context.register(SIMPLE_ORE_KEY, new ConfiguredFeature<>(
            Feature.ORE, 
            new OreConfiguration(targets, 15)
        ));
        
        // 注册地表圆石配置特征 - 使用已注册的 Feature 实例
        ResourceKey<ConfiguredFeature<?, ?>> surfaceCobblestoneKey =
            ResourceKey.create(Registries.CONFIGURED_FEATURE,
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "surface_cobblestone"));

        context.register(surfaceCobblestoneKey, new ConfiguredFeature<>(
            ForgeborneOdyssey.SURFACE_COBBLESTONE_FEATURE.get(),
            NoneFeatureConfiguration.INSTANCE
        ));

        // 注册砾石配置特征
        ResourceKey<ConfiguredFeature<?, ?>> boulderKey =
            ResourceKey.create(Registries.CONFIGURED_FEATURE,
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "boulder"));

        context.register(boulderKey, new ConfiguredFeature<>(
            ForgeborneOdyssey.BOULDER_FEATURE.get(),
            NoneFeatureConfiguration.INSTANCE
        ));

        ResourceKey<ConfiguredFeature<?, ?>> talusKey =
            ResourceKey.create(Registries.CONFIGURED_FEATURE,
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "talus"));

        context.register(talusKey, new ConfiguredFeature<>(
            ForgeborneOdyssey.TALUS_FEATURE.get(),
            NoneFeatureConfiguration.INSTANCE
        ));


        ResourceKey<ConfiguredFeature<?, ?>> wellKey =
            ResourceKey.create(Registries.CONFIGURED_FEATURE,
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "well"));

        context.register(wellKey, new ConfiguredFeature<>(
            ForgeborneOdyssey.WELL_FEATURE.get(),
            NoneFeatureConfiguration.INSTANCE
        ));

        context.register(OCHRE_DEPOSIT_KEY, new ConfiguredFeature<>(
            Feature.ORE,
            new OreConfiguration(
                List.of(
                    OreConfiguration.target(new BlockMatchTest(net.minecraft.world.level.block.Blocks.DIRT), ModBlocks.OCHRE_DEPOSIT.get().defaultBlockState()),
                    OreConfiguration.target(new BlockMatchTest(net.minecraft.world.level.block.Blocks.GRASS_BLOCK), ModBlocks.OCHRE_DEPOSIT.get().defaultBlockState()),
                    OreConfiguration.target(new BlockMatchTest(net.minecraft.world.level.block.Blocks.COARSE_DIRT), ModBlocks.OCHRE_DEPOSIT.get().defaultBlockState()),
                    OreConfiguration.target(new BlockMatchTest(net.minecraft.world.level.block.Blocks.RED_SAND), ModBlocks.OCHRE_DEPOSIT.get().defaultBlockState()),
                    OreConfiguration.target(new BlockMatchTest(net.minecraft.world.level.block.Blocks.SAND), ModBlocks.OCHRE_DEPOSIT.get().defaultBlockState()),
                    OreConfiguration.target(new BlockMatchTest(net.minecraft.world.level.block.Blocks.CLAY), ModBlocks.OCHRE_DEPOSIT.get().defaultBlockState()),
                    OreConfiguration.target(new BlockMatchTest(net.minecraft.world.level.block.Blocks.GRAVEL), ModBlocks.OCHRE_DEPOSIT.get().defaultBlockState())
                ),
                4
            )
        ));
    }
    
    public static void bootstrapPlaced(BootstapContext<PlacedFeature> context) {

        // 水井：很稀疏，一片平原走很久才遇上一口（后面接上了再调密度）
        var wellConfigured = context.lookup(Registries.CONFIGURED_FEATURE)
            .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE,
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "well")));

        ResourceKey<PlacedFeature> wellPlacedKey =
            ResourceKey.create(Registries.PLACED_FEATURE,
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "well_placed"));

        context.register(wellPlacedKey, new PlacedFeature(
            wellConfigured,
            List.of(
                RarityFilter.onAverageOnceEvery(48),
                InSquarePlacement.spread(),
                HeightmapPlacement.onHeightmap(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES),
                BiomeFilter.biome()
            )
        ));
        var configuredFeature = context.lookup(Registries.CONFIGURED_FEATURE).getOrThrow(SIMPLE_ORE_KEY);
        
        context.register(SIMPLE_ORE_PLACED_KEY, new PlacedFeature(
            configuredFeature,
            List.of(
                CountPlacement.of(8),
                InSquarePlacement.spread(),
                HeightRangePlacement.uniform(
                    VerticalAnchor.absolute(40), 
                    VerticalAnchor.absolute(70)
                ),
                BiomeFilter.biome()
            )
        ));
        
        // 注册地表圆石放置特征 - 修改为地表生成配置
        var surfaceCobblestoneFeature = context.lookup(Registries.CONFIGURED_FEATURE)
            .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, 
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "surface_cobblestone")));
        
        ResourceKey<PlacedFeature> surfaceCobblestonePlacedKey = 
            ResourceKey.create(Registries.PLACED_FEATURE, 
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "surface_cobblestone_placed"));
        
        context.register(surfaceCobblestonePlacedKey, new PlacedFeature(
            surfaceCobblestoneFeature,
            List.of(
                CountPlacement.of(1), // 每区块最多一次露头，由特征内部再降低概率
                InSquarePlacement.spread(),
                HeightRangePlacement.uniform(
                    VerticalAnchor.absolute(60),
                    VerticalAnchor.absolute(200)
                ),
                BiomeFilter.biome()
            )
        ));
        
        // 注册砾石放置特征
        var boulderFeature = context.lookup(Registries.CONFIGURED_FEATURE)
            .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, 
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "boulder")));
        
        ResourceKey<PlacedFeature> boulderPlacedKey = 
            ResourceKey.create(Registries.PLACED_FEATURE, 
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "boulder_placed"));
        
        context.register(boulderPlacedKey, new PlacedFeature(
            boulderFeature,
            List.of(
                CountPlacement.of(8),
                InSquarePlacement.spread(),
                HeightRangePlacement.uniform(
                    VerticalAnchor.absolute(60),
                    VerticalAnchor.absolute(200)
                ),
                BiomeFilter.biome()
            )
        ));

        // Phase 5（P5-3）：坡积岩屑
        var talusFeature = context.lookup(Registries.CONFIGURED_FEATURE)
            .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE,
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "talus")));

        ResourceKey<PlacedFeature> talusPlacedKey =
            ResourceKey.create(Registries.PLACED_FEATURE,
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "talus_placed"));

        context.register(talusPlacedKey, new PlacedFeature(
            talusFeature,
            List.of(
                CountPlacement.of(4),
                InSquarePlacement.spread(),
                HeightRangePlacement.uniform(
                    VerticalAnchor.absolute(60),
                    VerticalAnchor.absolute(200)
                ),
                BiomeFilter.biome()
            )
        ));

        var ochreFeature = context.lookup(Registries.CONFIGURED_FEATURE).getOrThrow(OCHRE_DEPOSIT_KEY);
        
        context.register(OCHRE_DEPOSIT_PLACED_KEY, new PlacedFeature(
            ochreFeature,
            List.of(
                RarityFilter.onAverageOnceEvery(3),
                CountPlacement.of(1),
                InSquarePlacement.spread(),
                HeightRangePlacement.triangle(
                    VerticalAnchor.absolute(55),
                    VerticalAnchor.absolute(85)
                ),
                BiomeFilter.biome()
            )
        ));
    }
    
    public static void bootstrapBiomeModifier(BootstapContext<BiomeModifier> context) {
        var placedFeatures = context.lookup(Registries.PLACED_FEATURE);
        var biomes = context.lookup(Registries.BIOME);
        
        HolderSet<Biome> overworldBiomes = biomes.getOrThrow(BiomeTags.IS_OVERWORLD);

        // Phase 4：SIMPLE_ORE（页岩随机矿脉）已下线，改由 OreDeposits 生成。

        // 注册地表圆石生物群系修饰符
        ResourceKey<BiomeModifier> addSurfaceCobblestone = 
            ResourceKey.create(net.minecraftforge.registries.ForgeRegistries.Keys.BIOME_MODIFIERS, 
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "add_surface_cobblestone"));
        
        context.register(addSurfaceCobblestone, new ForgeBiomeModifiers.AddFeaturesBiomeModifier(
            overworldBiomes,
            HolderSet.direct(placedFeatures.getOrThrow(
                ResourceKey.create(Registries.PLACED_FEATURE, 
                    new ResourceLocation(ForgeborneOdyssey.MOD_ID, "surface_cobblestone_placed")))),
            GenerationStep.Decoration.UNDERGROUND_ORES
        ));
        
        // 注册砾石生物群系修饰符
        ResourceKey<BiomeModifier> addBoulder = 
            ResourceKey.create(net.minecraftforge.registries.ForgeRegistries.Keys.BIOME_MODIFIERS, 
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "add_boulder"));
        
        context.register(addBoulder, new ForgeBiomeModifiers.AddFeaturesBiomeModifier(
            overworldBiomes,
            HolderSet.direct(placedFeatures.getOrThrow(
                ResourceKey.create(Registries.PLACED_FEATURE, 
                    new ResourceLocation(ForgeborneOdyssey.MOD_ID, "boulder_placed")))),
            GenerationStep.Decoration.UNDERGROUND_ORES
        ));

        ResourceKey<BiomeModifier> addTalus =
            ResourceKey.create(net.minecraftforge.registries.ForgeRegistries.Keys.BIOME_MODIFIERS,
                new ResourceLocation(ForgeborneOdyssey.MOD_ID, "add_talus"));

        context.register(addTalus, new ForgeBiomeModifiers.AddFeaturesBiomeModifier(
            overworldBiomes,
            HolderSet.direct(placedFeatures.getOrThrow(
                ResourceKey.create(Registries.PLACED_FEATURE,
                    new ResourceLocation(ForgeborneOdyssey.MOD_ID, "talus_placed")))),
            GenerationStep.Decoration.UNDERGROUND_ORES
        ));

        context.register(ADD_OCHRE_DEPOSIT, new ForgeBiomeModifiers.AddFeaturesBiomeModifier(
            overworldBiomes,
            HolderSet.direct(placedFeatures.getOrThrow(OCHRE_DEPOSIT_PLACED_KEY)),
            GenerationStep.Decoration.UNDERGROUND_ORES
        ));
    }
}