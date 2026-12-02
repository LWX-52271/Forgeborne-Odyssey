package com.lwx.forgeborneodyssey.world;

import com.lwx.forgeborneodyssey.geology.GeoDebugSwitches;
import com.lwx.forgeborneodyssey.geology.GeoEventHandler;
import com.lwx.forgeborneodyssey.geology.GeoStrataReplacer;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * 把地层写入并进世界生成流程（TFC 思路：生成时一次成型，而不是区块加载后逐格替换）。
 *
 * 在 {@code UNDERGROUND_DECORATION} 步运行，此时 {fillFromNoise} 已完成、方块都已落地，
 * 直接改写当前 ProtoChunk 的 section palette；区块真正进入 Level 时不会再被重算。
 */
public class StrataFeature extends Feature<NoneFeatureConfiguration> {

    private static final java.util.concurrent.atomic.AtomicLong GEO_CHUNKS =
            new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong GEO_NANOS =
            new java.util.concurrent.atomic.AtomicLong();

    public StrataFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (GeoDebugSwitches.DISABLE_GEOLOGY || GeoDebugSwitches.DISABLE_STRATA_IN_GEN) {
            return false;
        }
        var level = context.level();
        if (!level.getLevel().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
            return false;
        }
        var origin = context.origin();
        ChunkPos pos = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
        ChunkAccess chunk = level.getChunk(pos.x, pos.z);
        if (chunk == null) {
            return false;
        }
        // 每个区块只处理一次（同一区块可能有多个生物群系各触发一遍）
        if (!GeoEventHandler.markStrataGenerated(pos)) {
            return false;
        }
        long t0 = System.nanoTime();
        GeoStrataReplacer.applyStrata(chunk, level.getSeed(), level.registryAccess());
        long done = GEO_CHUNKS.incrementAndGet();
        GEO_NANOS.addAndGet(System.nanoTime() - t0);
        chunk.setUnsaved(true);
        if (done % 64 == 0) {
            long ms = GEO_NANOS.get() / 1_000_000L;
            long fb = GeoStrataReplacer.FALLBACK_COLUMNS.get();
            com.lwx.forgeborneodyssey.core.ForgeborneOdyssey.LOGGER.info(
                    "[geo] strata gen: {} chunks, avg {} ms/chunk, heightmap-fallbacks {}",
                    done, ms / done, fb);
        }
        return true;
    }
}
