package com.lwx.forgeborneodyssey.world.dem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * 直接把一张真实地形高度图变成密度场：density = (height(x,z) - y) * scale。
 *
 * <p>高度以上为空气、以下为实心；surface rules 仍由原版按 density 正负铺草/沙。</p>
 *
 * <p>JSON 用法：</p>
 * <pre>{"type":"forgeborneodyssey:dem_height","heightmap":"forgeborneodyssey:daigu_512"}</pre>
 */
public record DemHeightDensityFunction(ResourceLocation heightmap, double scale) implements DensityFunction {
    public static final MapCodec<DemHeightDensityFunction> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            ResourceLocation.CODEC.fieldOf("heightmap").forGetter(DemHeightDensityFunction::heightmap),
            Codec.DOUBLE.optionalFieldOf("scale", 0.0625D).forGetter(DemHeightDensityFunction::scale)
    ).apply(inst, DemHeightDensityFunction::new));

    @Override
    public double compute(FunctionContext ctx) {
        double h = DemHeightmap.get(heightmap).heightAt(ctx.blockX(), ctx.blockZ());
        return (h - ctx.blockY()) * scale;
    }

    @Override
    public void fillArray(double[] values, ContextProvider provider) {
        provider.fillAllDirectly(values, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return this;
    }

    @Override
    public double minValue() {
        return -4.0E4D;
    }

    @Override
    public double maxValue() {
        return 4.0E4D;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return KeyDispatchDataCodec.of(CODEC);
    }
}
