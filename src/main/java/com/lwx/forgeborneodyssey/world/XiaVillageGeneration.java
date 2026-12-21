package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import java.util.List;
import java.util.Map;

/**
 * 自然村（无墙版）的 structure / structure_set 注册数据，以及生物群系标签键。
 * 撒点密度先按 1/300 量级试：spacing 18、separation 6。
 */
public class XiaVillageGeneration {

    public static final TagKey<Biome> HAS_XIA_VILLAGE =
            TagKey.create(Registries.BIOME,
                    new ResourceLocation(ForgeborneOdyssey.MOD_ID, "has_xia_village"));

    public static final ResourceKey<Structure> XIA_VILLAGE_KEY =
            ResourceKey.create(Registries.STRUCTURE,
                    new ResourceLocation(ForgeborneOdyssey.MOD_ID, "xia_village"));

    public static final ResourceKey<StructureSet> XIA_VILLAGE_SET_KEY =
            ResourceKey.create(Registries.STRUCTURE_SET,
                    new ResourceLocation(ForgeborneOdyssey.MOD_ID, "xia_village"));

    public static void bootstrapStructure(BootstapContext<Structure> context) {
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        context.register(XIA_VILLAGE_KEY,
                new XiaVillageStructure(
                        new Structure.StructureSettings(
                                biomes.getOrThrow(HAS_XIA_VILLAGE),
                                Map.of(),
                                GenerationStep.Decoration.SURFACE_STRUCTURES,
                                TerrainAdjustment.NONE
                        )
                ));
    }

    public static void bootstrapStructureSet(BootstapContext<StructureSet> context) {
        HolderGetter<Structure> structures = context.lookup(Registries.STRUCTURE);
        context.register(XIA_VILLAGE_SET_KEY,
                new StructureSet(
                        List.of(
                                new StructureSet.StructureSelectionEntry(
                                        structures.getOrThrow(XIA_VILLAGE_KEY), 1
                                )
                        ),
                        new RandomSpreadStructurePlacement(
                                18,
                                6,
                                RandomSpreadType.LINEAR,
                                57190831
                        )
                ));
    }
}
