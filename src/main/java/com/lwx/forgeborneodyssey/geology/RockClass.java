package com.lwx.forgeborneodyssey.geology;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

import java.util.function.Supplier;

/**
 * 岩石学分类。
 * 不是 1:1 映射到方块——一个 RockClass 可以有多个纹理变体，
 * 但变体之间力学属性完全相同。
 */
public enum RockClass {
    // ── 沉积岩（碎屑岩）──
    BOULDER_CONGLOMERATE("boulder_conglomerate", RockCategory.SEDIMENTARY, RockHardness.MEDIUM, "fracture.rough", MapColor.TERRACOTTA_BROWN),
    CONGLOMERATE("conglomerate", RockCategory.SEDIMENTARY, RockHardness.MEDIUM, "fracture.rough", MapColor.TERRACOTTA_BROWN),
    SANDSTONE("sandstone", RockCategory.SEDIMENTARY, RockHardness.SOFT, "fracture.grainy", MapColor.SAND),
    SILTSTONE("siltstone", RockCategory.SEDIMENTARY, RockHardness.SOFT, "fracture.smooth", MapColor.TERRACOTTA_LIGHT_GRAY),
    SHALE("shale", RockCategory.SEDIMENTARY, RockHardness.VERY_SOFT, "fracture.platy", MapColor.STONE),
    MUDSTONE("mudstone", RockCategory.SEDIMENTARY, RockHardness.SOFT, "fracture.smooth", MapColor.TERRACOTTA_GRAY),
    CLAYSTONE("claystone", RockCategory.SEDIMENTARY, RockHardness.VERY_SOFT, "fracture.smooth", MapColor.TERRACOTTA_LIGHT_GRAY),

    // ── 沉积岩（化学/生物化学岩）──
    LIMESTONE("limestone", RockCategory.CHEMICAL, RockHardness.MEDIUM, "fracture.conchoidal", MapColor.TERRACOTTA_WHITE),
    DOLOMITE("dolomite", RockCategory.CHEMICAL, RockHardness.HARD, "fracture.conchoidal", MapColor.TERRACOTTA_LIGHT_BLUE),
    CHERT("chert", RockCategory.CHEMICAL, RockHardness.HARD, "fracture.conchoidal", MapColor.COLOR_GRAY),
    CHALK("chalk", RockCategory.CHEMICAL, RockHardness.VERY_SOFT, "fracture.crumbly", MapColor.TERRACOTTA_WHITE),

    // ── 火成岩（侵入岩）──
    GRANITE("granite", RockCategory.PLUTONIC, RockHardness.HARD, "fracture.rough", MapColor.TERRACOTTA_PINK, () -> Blocks.GRANITE),
    GRANODIORITE("granodiorite", RockCategory.PLUTONIC, RockHardness.HARD, "fracture.rough", MapColor.TERRACOTTA_LIGHT_GRAY),
    DIORITE("diorite", RockCategory.PLUTONIC, RockHardness.HARD, "fracture.rough", MapColor.QUARTZ, () -> Blocks.DIORITE),
    GABBRO("gabbro", RockCategory.PLUTONIC, RockHardness.VERY_HARD, "fracture.rough", MapColor.COLOR_BLACK),
    PERIDOTITE("peridotite", RockCategory.PLUTONIC, RockHardness.VERY_HARD, "fracture.rough", MapColor.COLOR_GREEN),

    // ── 火成岩（喷出岩）──
    BASALT("basalt", RockCategory.VOLCANIC, RockHardness.HARD, "fracture.conchoidal", MapColor.COLOR_BLACK, () -> Blocks.BASALT),
    ANDESITE("andesite", RockCategory.VOLCANIC, RockHardness.HARD, "fracture.rough", MapColor.STONE, () -> Blocks.ANDESITE),
    RHYOLITE("rhyolite", RockCategory.VOLCANIC, RockHardness.HARD, "fracture.rough", MapColor.TERRACOTTA_LIGHT_GRAY),
    TUFF("tuff", RockCategory.VOLCANIC, RockHardness.SOFT, "fracture.crumbly", MapColor.TERRACOTTA_GRAY, () -> Blocks.TUFF),

    // ── 变质岩 — 低级 ──
    SLATE("slate", RockCategory.METAMORPHIC, RockHardness.HARD, "fracture.platy", MapColor.COLOR_GRAY),
    PHYLLITE("phyllite", RockCategory.METAMORPHIC, RockHardness.HARD, "fracture.platy", MapColor.COLOR_GREEN),
    SCHIST("schist", RockCategory.METAMORPHIC, RockHardness.HARD, "fracture.platy", MapColor.TERRACOTTA_LIGHT_GRAY),
    MARBLE("marble", RockCategory.METAMORPHIC, RockHardness.MEDIUM, "fracture.grainy", MapColor.TERRACOTTA_WHITE),
    QUARTZITE("quartzite", RockCategory.METAMORPHIC, RockHardness.VERY_HARD, "fracture.conchoidal", MapColor.QUARTZ),

    // ── 变质岩 — 高级 ──
    GNEISS("gneiss", RockCategory.METAMORPHIC, RockHardness.VERY_HARD, "fracture.banded", MapColor.TERRACOTTA_LIGHT_GRAY),
    AMPHIBOLITE("amphibolite", RockCategory.METAMORPHIC, RockHardness.VERY_HARD, "fracture.rough", MapColor.COLOR_BLACK),
    GRANULITE("granulite", RockCategory.METAMORPHIC, RockHardness.VERY_HARD, "fracture.grainy", MapColor.TERRACOTTA_LIGHT_GRAY),

    // ── 特殊构造岩（Phase 2 启用）──
    FAULT_BRECCIA("fault_breccia", RockCategory.SPECIAL, RockHardness.SOFT, "fracture.crumbly", MapColor.TERRACOTTA_GRAY),
    CATACLASITE("cataclasite", RockCategory.SPECIAL, RockHardness.MEDIUM, "fracture.crumbly", MapColor.TERRACOTTA_GRAY),
    MYLONITE("mylonite", RockCategory.SPECIAL, RockHardness.HARD, "fracture.banded", MapColor.TERRACOTTA_LIGHT_GRAY),

    // ── 接触变质岩（Phase 3 启用）──
    HORNFELS("hornfels", RockCategory.METAMORPHIC, RockHardness.VERY_HARD, "fracture.conchoidal", MapColor.COLOR_BLACK),
    SPOTTED_SLATE("spotted_slate", RockCategory.METAMORPHIC, RockHardness.HARD, "fracture.platy", MapColor.TERRACOTTA_GRAY);

    public enum RockCategory {
        SEDIMENTARY,
        CHEMICAL,
        PLUTONIC,
        VOLCANIC,
        METAMORPHIC,
        SPECIAL
    }

    public enum RockHardness {
        VERY_SOFT(0.8f, 1.0f),
        SOFT(1.2f, 1.5f),
        MEDIUM(2.0f, 2.5f),
        HARD(3.0f, 3.5f),
        VERY_HARD(4.0f, 5.0f);

        public final float strength;
        public final float explosionResistance;

        RockHardness(float strength, float explosionResistance) {
            this.strength = strength;
            this.explosionResistance = explosionResistance;
        }
    }

    public final String serializedName;
    public final RockCategory category;
    public final RockHardness hardness;
    public final String fractureType;
    public final MapColor mapColor;
    public final Supplier<Block> vanillaBlock;

    RockClass(String serializedName, RockCategory category, RockHardness hardness,
              String fractureType, MapColor mapColor) {
        this(serializedName, category, hardness, fractureType, mapColor, null);
    }

    RockClass(String serializedName, RockCategory category, RockHardness hardness,
              String fractureType, MapColor mapColor, Supplier<Block> vanillaBlock) {
        this.serializedName = serializedName;
        this.category = category;
        this.hardness = hardness;
        this.fractureType = fractureType;
        this.mapColor = mapColor;
        this.vanillaBlock = vanillaBlock;
    }

    public boolean isVanilla() {
        return vanillaBlock != null;
    }

    public SoundType getSoundType() {
        return switch (hardness) {
            case VERY_SOFT -> SoundType.CALCITE;
            case SOFT -> SoundType.TUFF;
            default -> SoundType.STONE;
        };

    }
}