package com.lwx.forgeborneodyssey.mixin;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 关掉原版洞穴的另一半：雕挖式隧道（carver）。
 *
 * noise_settings 里被拆掉的只是噪声洞穴；minecraft:cave / minecraft:canyon 这两个
 * carver 来自群系数据，会在实心地形里再挖一遍隧道。这里在区块雕刻阶段直接跳过。
 * 只在 forgeborneodyssey:real_terrain 这份 noise_settings 下生效，原版维度照旧。
 */
@Mixin(NoiseBasedChunkGenerator.class)
public class NoVanillaCarversMixin {

    @Inject(method = "applyCarvers", at = @At("HEAD"), cancellable = true)
    private void fb$skipCarvers(WorldGenRegion region, long seed, RandomState random,
                                BiomeManager biomes, StructureManager structures,
                                ChunkAccess chunk, GenerationStep.Carving step, CallbackInfo ci) {
        NoiseBasedChunkGenerator self = (NoiseBasedChunkGenerator) (Object) this;
        boolean realTerrain = self.generatorSettings().unwrapKey()
                .map(key -> key.location().getNamespace().equals("forgeborneodyssey")
                        && key.location().getPath().equals("real_terrain"))
                .orElse(false);
        if (realTerrain) {
            ci.cancel();
        }
    }
}
