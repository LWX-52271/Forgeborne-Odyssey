package com.lwx.forgeborneodyssey.world.dem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * 在「省份地形」与「DEM 高度图」之间做矩形羽化混合。
 *
 * <p>用途：把 2 km 的岱崮样片直接嵌进普通的「真实地形」世界，而不是单开一个预设。
 * 中心的 {@code halfSize} 方块内完全用 patch（DEM），外圈 {@code feather} 方块内
 * 用 smoothstep 从 1 淡到 0，回到 base（省份地形）。两套密度在过渡带里线性插值，
 * 所以地表的零交叉点会连续地从一个高度过渡到另一个高度，不会出现接缝墙。
 */
public record DemBlendDensityFunction(Holder<DensityFunction> base,
                                      Holder<DensityFunction> patch,
                                      double centerX,
                                      double centerZ,
                                      double halfSize,
                                      double feather) implements DensityFunction {

    public static final Codec<DemBlendDensityFunction> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            DensityFunction.CODEC.fieldOf("base").forGetter(DemBlendDensityFunction::base),
            DensityFunction.CODEC.fieldOf("patch").forGetter(DemBlendDensityFunction::patch),
            Codec.DOUBLE.fieldOf("center_x").forGetter(DemBlendDensityFunction::centerX),
            Codec.DOUBLE.fieldOf("center_z").forGetter(DemBlendDensityFunction::centerZ),
            Codec.DOUBLE.fieldOf("half_size").forGetter(DemBlendDensityFunction::halfSize),
            Codec.DOUBLE.fieldOf("feather").forGetter(DemBlendDensityFunction::feather)
    ).apply(instance, DemBlendDensityFunction::new));

    /** 混合权重：矩形内 1，外圈 feather 内 smoothstep 到 0。 */
    public double weightAt(double x, double z) {
        double d = Math.max(Math.abs(x - centerX), Math.abs(z - centerZ));
        if (d <= halfSize) {
            return 1.0D;
        }
        if (feather <= 0.0D || d >= halfSize + feather) {
            return 0.0D;
        }
        double t = (d - halfSize) / feather;
        return 1.0D - t * t * (3.0D - 2.0D * t);
    }

    @Override
    public double compute(final DensityFunction.FunctionContext context) {
        double w = weightAt(context.blockX(), context.blockZ());
        if (w <= 0.0D) {
            return base.value().compute(context);
        }
        if (w >= 1.0D) {
            return patch.value().compute(context);
        }
        return base.value().compute(context) * (1.0D - w) + patch.value().compute(context) * w;
    }

    @Override
    public void fillArray(final double[] values, final DensityFunction.ContextProvider provider) {
        provider.fillAllDirectly(values, this);
    }

    @Override
    public DensityFunction mapAll(final DensityFunction.Visitor visitor) {
        return new DemBlendDensityFunction(
                new Holder.Direct<>(base.value().mapAll(visitor)),
                new Holder.Direct<>(patch.value().mapAll(visitor)),
                centerX, centerZ, halfSize, feather);
    }

    @Override
    public double minValue() {
        return Math.min(base.value().minValue(), patch.value().minValue());
    }

    @Override
    public double maxValue() {
        return Math.max(base.value().maxValue(), patch.value().maxValue());
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return KeyDispatchDataCodec.of(CODEC);
    }

    /** 调试用：把「这里是 DEM 还是省份地形」打印成一句话。 */
    public String describe(double x, double z) {
        double w = weightAt(x, z);
        return String.format(java.util.Locale.ROOT, "%s(x=%.0f,z=%.0f,w=%.2f)",
                new ResourceLocation("forgeborneodyssey", "dem_blend"), x, z, w);
    }
}
