package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.core.registration.ModBlocks;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstapContext;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.heightproviders.UniformHeight;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ForgeBiomeModifiers;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

public class CopperGrassFlowerGeneration {

    public static final ResourceKey<ConfiguredFeature<?, ?>> COPPER_GRASS_FLOWER_KEY =
            ResourceKey.create(Registries.CONFIGURED_FEATURE,
                    new ResourceLocation(ForgeborneOdyssey.MOD_ID, "copper_grass_flower"));

    public static final ResourceKey<PlacedFeature> COPPER_GRASS_FLOWER_PLACED_KEY =
            ResourceKey.create(Registries.PLACED_FEATURE,
                    new ResourceLocation(ForgeborneOdyssey.MOD_ID, "copper_grass_flower_placed"));

    public static void bootstrapConfigured(BootstapContext<ConfiguredFeature<?, ?>> context) {
        context.register(COPPER_GRASS_FLOWER_KEY, new ConfiguredFeature<>(
                ForgeborneOdyssey.COPPER_GRASS_FLOWER_FEATURE.get(),
                NoneFeatureConfiguration.INSTANCE
        ));
    }

    public static void bootstrapPlaced(BootstapContext<PlacedFeature> context) {
        var configuredFeature = context.lookup(Registries.CONFIGURED_FEATURE)
                .getOrThrow(COPPER_GRASS_FLOWER_KEY);

        context.register(COPPER_GRASS_FLOWER_PLACED_KEY, new PlacedFeature(
                configuredFeature,
                List.of(
                        CountPlacement.of(2),
                        InSquarePlacement.spread(),
                        HeightRangePlacement.uniform(
                                VerticalAnchor.absolute(48),
                                VerticalAnchor.absolute(128)
                        ),
                        BiomeFilter.biome()
                )
        ));
    }

    public static void bootstrapBiomeModifier(BootstapContext<BiomeModifier> context) {
        var placedFeatures = context.lookup(Registries.PLACED_FEATURE);
        var biomes = context.lookup(Registries.BIOME);

        HolderSet<Biome> overworldBiomes = biomes.getOrThrow(BiomeTags.IS_OVERWORLD);

        context.register(
                ResourceKey.create(ForgeRegistries.Keys.BIOME_MODIFIERS,
                        new ResourceLocation(ForgeborneOdyssey.MOD_ID, "add_copper_grass_flower_hill")),
                new ForgeBiomeModifiers.AddFeaturesBiomeModifier(
                        overworldBiomes,
                        HolderSet.direct(placedFeatures.getOrThrow(COPPER_GRASS_FLOWER_PLACED_KEY)),
                        GenerationStep.Decoration.VEGETAL_DECORATION
                ));
    }
}