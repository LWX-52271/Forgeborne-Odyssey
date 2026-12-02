package com.lwx.forgeborneodyssey.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 原版云层是一块以玩家为中心、边长约 670 格的有限平面（buildClouds 里 -3..4 共 8 个云格，
 * 每格 8 格坐标再整体 scale 12）。云层抬到 560 后这块平面的张角只有三十来度，
 * 抬头就能看到方形边缘。这里把云格范围扩大到 -12..13（约 2400 格见方），
 * 让边缘落在雾/地平线之外。只改 FANCY 分支的循环上下界，不动云格尺寸与贴图映射。
 */
@Mixin(LevelRenderer.class)
public class CloudExtentMixin {

    private static final int FB_CLOUD_MIN_CELL = -12;
    private static final int FB_CLOUD_MAX_CELL = 13;

    @ModifyConstant(method = "buildClouds", constant = @Constant(intValue = -3), require = 2)
    private int fb$cloudMinCell(int original) {
        return FB_CLOUD_MIN_CELL;
    }

    @ModifyConstant(method = "buildClouds", constant = @Constant(intValue = 4, ordinal = 1), require = 1)
    private int fb$cloudMaxCellOuter(int original) {
        return FB_CLOUD_MAX_CELL;
    }

    @ModifyConstant(method = "buildClouds", constant = @Constant(intValue = 4, ordinal = 2), require = 1)
    private int fb$cloudMaxCellInner(int original) {
        return FB_CLOUD_MAX_CELL;
    }
}
