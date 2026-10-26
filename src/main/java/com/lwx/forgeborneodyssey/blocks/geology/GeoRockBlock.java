package com.lwx.forgeborneodyssey.blocks.geology;

import com.lwx.forgeborneodyssey.blocks.StressBlock;
import com.lwx.forgeborneodyssey.geology.RockClass;

public class GeoRockBlock extends StressBlock {
    private final RockClass rockClass;

    public GeoRockBlock(RockClass rockClass) {
        super(Properties.of()
            .mapColor(rockClass.mapColor)
            .strength(rockClass.hardness.strength, rockClass.hardness.explosionResistance)
            .sound(rockClass.getSoundType())
            .requiresCorrectToolForDrops());
        this.rockClass = rockClass;
    }

    public RockClass getRockClass() {
        return rockClass;
    }
}