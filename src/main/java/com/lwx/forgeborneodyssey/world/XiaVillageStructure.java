package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.core.registration.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import java.util.Optional;

/**
 * 河边自然村（无墙版）的选址：群系带里有它、60 格内采得到 river 群系、
 * 场地够平（半径 28 内高差 ≤4，半径 40 抽样差 ≤14）、中心在海平面以上。
 */
public class XiaVillageStructure extends Structure {

    public static final Codec<XiaVillageStructure> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(settingsCodec(instance)).apply(instance, XiaVillageStructure::new));

    public XiaVillageStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        ChunkGenerator generator = context.chunkGenerator();
        RandomState randomState = context.randomState();
        int cx = chunkPos.getMiddleBlockX();
        int cz = chunkPos.getMiddleBlockZ();

        if (!isNearRiver(context, cx, cz)) {
            return Optional.empty();
        }
        int topY = generator.getFirstFreeHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), randomState) - 1;
        if (topY < generator.getSeaLevel() + 1 || topY > 200) {
            return Optional.empty();
        }
        // 村内：半径 28 格内每 4 格抽样，高差不超过 4 格
        for (int dx = -28; dx <= 28; dx += 4) {
            for (int dz = -28; dz <= 28; dz += 4) {
                if (dx * dx + dz * dz > 28 * 28) {
                    continue;
                }
                int h = generator.getFirstFreeHeight(cx + dx, cz + dz, Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), randomState) - 1;
                if (Math.abs(h - topY) > 4) {
                    return Optional.empty();
                }
            }
        }
        // 村外过渡带：半径 40 格内抽样，高差不超过 14 格，免得削平后贴崖
        for (int dx = -40; dx <= 40; dx += 8) {
            for (int dz = -40; dz <= 40; dz += 8) {
                if (dx * dx + dz * dz > 40 * 40) {
                    continue;
                }
                int h = generator.getFirstFreeHeight(cx + dx, cz + dz, Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), randomState) - 1;
                if (Math.abs(h - topY) > 14) {
                    return Optional.empty();
                }
            }
        }

        if (CapitalGuard.overlapsCapital(context, cx, cz, XiaVillagePiece.BOX_RADIUS)) return Optional.empty();
        BlockPos pos = new BlockPos(cx, topY, cz);
        long seed = context.random().nextLong();
        return Optional.of(new GenerationStub(pos, builder -> builder.addPiece(new XiaVillagePiece(pos, topY, seed))));
    }

    /** 60 格半径内按 4 格步长采样噪声生物群系，出现 river 群系即算“河边”。 */
    private static boolean isNearRiver(GenerationContext context, int cx, int cz) {
        BiomeSource source = context.chunkGenerator().getBiomeSource();
        Climate.Sampler sampler = context.randomState().sampler();
        int qx0 = cx >> 2;
        int qz0 = cz >> 2;
        for (int dx = -15; dx <= 15; dx++) {
            for (int dz = -15; dz <= 15; dz++) {
                if (dx * dx + dz * dz > 15 * 15) {
                    continue;
                }
                Holder<Biome> biome = source.getNoiseBiome(qx0 + dx, 64 >> 2, qz0 + dz, sampler);
                if (biome.is(BiomeTags.IS_RIVER)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.XIA_VILLAGE.get();
    }
}
