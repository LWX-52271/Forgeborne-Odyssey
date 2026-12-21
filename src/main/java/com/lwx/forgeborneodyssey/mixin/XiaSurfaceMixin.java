package com.lwx.forgeborneodyssey.mixin;

import com.lwx.forgeborneodyssey.world.CapitalGuard;
import com.lwx.forgeborneodyssey.world.StrataFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ConfiguredFeature.class)
public abstract class XiaSurfaceMixin {
    // Cancel the whole feature before it excavates, schedules fluid ticks or writes across a seam.
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void forgeborne$protectSurface(WorldGenLevel level, ChunkGenerator generator,
            RandomSource random, BlockPos origin, CallbackInfoReturnable<Boolean> result) {
        if (!(level instanceof WorldGenRegion region)) return;
        Feature<?> f = ((ConfiguredFeature<?, ?>)(Object)this).feature();
        // The city is built before ores, vegetation and several other decoration steps.
        // Only strata have a dedicated, depth-limited capital protection of their own.
        if (!(f instanceof StrataFeature) && CapitalGuard.near(region)) result.setReturnValue(false);
    }
}
