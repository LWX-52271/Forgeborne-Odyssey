package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.registration.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import java.util.Optional;

import com.lwx.forgeborneodyssey.world.xia.CapitalGrid;

/** All nine starts sample the original center, including the biome test at the stub position. */
public class XiaCapitalStructure extends Structure {
    private final boolean district;
    public static final Codec<XiaCapitalStructure> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(settingsCodec(instance), Codec.BOOL.optionalFieldOf("district", false)
                    .forGetter(s -> s.district)).apply(instance, XiaCapitalStructure::new));

    public boolean isDistrict() { return district; }

    // Keep the cheap center and corner height probes used by /locate.
    private static final int SITE_PROBE = 224;
    /** 四角最低可比中心低多少：蓝图基座只向下延伸到 baseY-8。 */
    private static final int MAX_SITE_DROP = 6;
    /** 四角最高可比中心高多少：高于这个值的山体会在蓝图清空高度之外露出。 */
    private static final int MAX_SITE_RISE = 14;
    private static final int[][] SITE_PROBES = {
            {0, 0},
            {SITE_PROBE, SITE_PROBE},
            {SITE_PROBE, -SITE_PROBE},
            {-SITE_PROBE, SITE_PROBE},
            {-SITE_PROBE, -SITE_PROBE}
    };

    public XiaCapitalStructure(StructureSettings settings, boolean district) {
        super(settings);
        this.district = district;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos start = context.chunkPos();
        int sx = district ? CapitalGrid.sector(start.x) : 0;
        int sz = district ? CapitalGrid.sector(start.z) : 0;
        if (district && (sx > 1 || sz > 1 || (sx == 0 && sz == 0))) return Optional.empty();
        ChunkPos chunkPos = new ChunkPos(start.x - sx * CapitalGrid.STEP, start.z - sz * CapitalGrid.STEP);
        if (district) {
            context = new GenerationContext(context.registryAccess(), context.chunkGenerator(),
                    context.biomeSource(), context.randomState(), context.structureTemplateManager(),
                    context.seed(), chunkPos, context.heightAccessor(), context.validBiome());
        }
        ChunkGenerator generator = context.chunkGenerator();
        RandomState randomState = context.randomState();
        int cx = chunkPos.getMiddleBlockX();
        int cz = chunkPos.getMiddleBlockZ();

        int topY = generator.getFirstFreeHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), randomState) - 1;
        if (topY < generator.getSeaLevel() + 2 || topY > 180) {
            return Optional.empty();
        }
        for (int i = 1; i < SITE_PROBES.length; i++) {
            int dx = SITE_PROBES[i][0];
            int dz = SITE_PROBES[i][1];
            int h = generator.getFirstFreeHeight(cx + dx, cz + dz, Heightmap.Types.WORLD_SURFACE_WG,
                    context.heightAccessor(), randomState) - 1;
            if (h < topY - MAX_SITE_DROP || h > topY + MAX_SITE_RISE) {
                return Optional.empty();
            }
        }

        BlockPos pos = new BlockPos(cx, topY, cz);
        long seed = context.random().nextLong();
        return Optional.of(new GenerationStub(pos, builder -> builder.addPiece(new XiaCapitalPiece(pos, topY, seed, sx, sz))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.XIA_CAPITAL.get();
    }
}
