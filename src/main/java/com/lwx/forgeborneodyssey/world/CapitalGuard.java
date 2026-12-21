package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.world.xia.CapitalGrid;
import com.lwx.forgeborneodyssey.world.xia.CapitalProtection;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** Only existing references, including during post-load geology. Never fetch a start chunk. */
public final class CapitalGuard {
    private CapitalGuard() {}

    public static boolean near(WorldGenRegion region) {
        ChunkPos pos = region.getCenter();
        return protectedArea(region.getChunk(pos.x, pos.z), true);
    }

    /** Reject overlapping structure starts using the capital's own placement and terrain checks. */
    public static boolean overlapsCapital(Structure.GenerationContext ctx, int centerX, int centerZ, int radius) {
        ResourceLocation id = new ResourceLocation("forgeborneodyssey", "xia_capital");
        var set = ctx.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(id);
        var city = ctx.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
        if (set == null || !(city instanceof XiaCapitalStructure)
                || !(set.placement() instanceof RandomSpreadStructurePlacement spread)) return false;
        ChunkPos p = ctx.chunkPos();
        for (int i=-1; i<=1; i++) for (int j=-1; j<=1; j++) {
            ChunkPos anchor = spread.getPotentialStructureChunk(ctx.seed(),
                    p.x + i*CapitalGrid.SPACING, p.z + j*CapitalGrid.SPACING);
            int dx = centerX-anchor.getMiddleBlockX(), dz = centerZ-anchor.getMiddleBlockZ();
            if (!CapitalProtection.intersects(dx-radius, dz-radius, dx+radius, dz+radius)) continue;
            var probe = new Structure.GenerationContext(ctx.registryAccess(), ctx.chunkGenerator(),
                    ctx.biomeSource(), ctx.randomState(), ctx.structureTemplateManager(),
                    ctx.seed(), anchor, ctx.heightAccessor(), city.biomes()::contains);
            if (city.findValidGenerationPoint(probe).isPresent()) return true;
        }
        return false;
    }

    public static boolean protectedArea(ChunkAccess source, boolean neighbours) {
        ChunkPos chunk = source.getPos();
        for (var entry : source.getAllReferences().entrySet()) {
            if (!(entry.getKey() instanceof XiaCapitalStructure capital)) continue;
            for (long packed : entry.getValue()) {
                int x = ChunkPos.getX(packed), z = ChunkPos.getZ(packed);
                if (capital.isDistrict()) {
                    x -= CapitalGrid.sector(x) * CapitalGrid.STEP;
                    z -= CapitalGrid.sector(z) * CapitalGrid.STEP;
                }
                int dx = chunk.x - x, dz = chunk.z - z;
                if (neighbours ? CapitalProtection.blocksTree(dx, dz)
                        : CapitalProtection.intersects(dx*16-8, dz*16-8, dx*16+7, dz*16+7)) return true;
            }
        }
        return false;
    }
}
