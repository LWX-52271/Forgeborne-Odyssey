package com.lwx.forgeborneodyssey.mixin;

import com.lwx.forgeborneodyssey.world.CapitalGuard;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TreeFeature.class)
public abstract class XiaTreeMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void forgeborne$protectCapital(FeaturePlaceContext<TreeConfiguration> ctx,
                                          CallbackInfoReturnable<Boolean> result) {
        if (!(ctx.level() instanceof WorldGenRegion region)) return;
        if (CapitalGuard.near(region)) result.setReturnValue(false);
    }
}
