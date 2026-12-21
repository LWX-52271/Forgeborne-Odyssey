package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.registration.ModStructures;
import com.lwx.forgeborneodyssey.world.xia.CapitalGrid;
import com.mojang.serialization.Codec;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.*;
import java.util.Optional;

/** Eight outlying starts, without adding eight extra locate targets to xia_capital. */
public final class XiaDistrictPlacement extends StructurePlacement {
    public static final Codec<XiaDistrictPlacement> CODEC = Codec.unit(XiaDistrictPlacement::new);
    private static final RandomSpreadStructurePlacement CENTRAL = new RandomSpreadStructurePlacement(
            CapitalGrid.SPACING, CapitalGrid.SEPARATION, RandomSpreadType.LINEAR, CapitalGrid.SALT);

    private XiaDistrictPlacement() {
        super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1F, CapitalGrid.SALT, Optional.empty());
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
        int sx = CapitalGrid.sector(x), sz = CapitalGrid.sector(z);
        if (sx > 1 || sz > 1 || (sx == 0 && sz == 0)) return false;
        int cx = x - sx * CapitalGrid.STEP, cz = z - sz * CapitalGrid.STEP;
        ChunkPos anchor = CENTRAL.getPotentialStructureChunk(state.getLevelSeed(), cx, cz);
        return anchor.x == cx && anchor.z == cz;
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModStructures.XIA_DISTRICT_PLACEMENT.get();
    }
}
