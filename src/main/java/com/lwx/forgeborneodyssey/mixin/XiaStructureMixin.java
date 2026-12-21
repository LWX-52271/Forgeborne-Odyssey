package com.lwx.forgeborneodyssey.mixin;

import com.lwx.forgeborneodyssey.world.CapitalGuard;
import com.lwx.forgeborneodyssey.world.XiaCapitalStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureStart.class)
public abstract class XiaStructureMixin {
    @Inject(method = "placeInChunk", at = @At("HEAD"), cancellable = true)
    private void forgeborne$protectCapital(WorldGenLevel level, StructureManager manager,
            ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos pos, CallbackInfo ci) {
        if (!(level instanceof WorldGenRegion region)) return;
        if (((StructureStart)(Object)this).getStructure() instanceof XiaCapitalStructure) return;
        if (CapitalGuard.protectedArea(region.getChunk(pos.x,pos.z), false)) ci.cancel();
    }
}
