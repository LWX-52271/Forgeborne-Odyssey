package com.lwx.forgeborneodyssey.geology;

import java.util.List;

public final class GeoStructure {
    private GeoStructure() {}

    /** 断层面向深部倾斜时的参考高度：此处断层迹线位于 centerX/centerZ。 */
    private static final float FAULT_REF_Y = 64f;

    public static float computeFoldOffset(int x, int z, StructuralStyle style, long worldSeed, TectonicDomain domain) {
        return computeFoldOffset(x, z, style, worldSeed, domain,
            GeoTectonics.domainBoundaryDecay(x, z, worldSeed, domain));
    }

    /**
     * 同 {@link #computeFoldOffset(int, int, StructuralStyle, long, TectonicDomain)}，
     * 但边界衰减由调用方算好传进来：建列时同一个衰减量被褶皱/倾角/变质核各用一次，
     * 每列因此少调 4 次 {@code plateBoundaryNoise}（共 4 个 perlin）。
     */
    public static float computeFoldOffset(int x, int z, StructuralStyle style, long worldSeed,
                                          TectonicDomain domain, float domainDecay) {

        if (domainDecay <= 0) return 0;

        float cosA = (float)Math.cos(style.foldAxisStrike());
        float sinA = (float)Math.sin(style.foldAxisStrike());

        // 主阶的蜿蜒：走向现在按构造域取常数（见 GeoTectonics.domainStrike），
        // 褶皱轴靠这个低频弯曲场来回摆动，梯度有界，不会再出现随距离放大的锯齿。
        float phaseShift = (float)(GeoNoise.perlinNoise(x * 0.004, z * 0.004, worldSeed + 1111) * Math.PI);

        float baseDistX = x * cosA + z * sinA;
        float baseDist = baseDistX + phaseShift * style.foldWavelength1() / (float)(2 * Math.PI);

        float offset = 0;

        offset += style.foldAmplitude() * 0.6f
            * (float)Math.sin(2 * Math.PI * baseDist / style.foldWavelength1());

        // 二、三阶假频的相位必须取连续噪声：原来是「按 10 / 5 格单元哈希」，
        // 相位每 5~10 格重掷一次，sin 值随之跳变 —— 造山带（幅度 0.3×20~40）每 10 格
        // 最多跳 12~24 格，取整后就是一道道竖直台阶。噪声相位处处连续，褶皱只是被
        // 扭曲，不会错断。
        float midPhase = (float)(GeoNoise.perlinNoise(x * 0.037, z * 0.037, worldSeed + 2222) * Math.PI);
        float midDist = baseDistX + midPhase * style.foldWavelength2() / (float)(2 * Math.PI);
        offset += style.foldAmplitude() * 0.3f
            * (float)Math.sin(2 * Math.PI * midDist / style.foldWavelength2());

        float finePhase = (float)(GeoNoise.perlinNoise(x * 0.089, z * 0.089, worldSeed + 3333) * Math.PI);
        float fineDist = baseDistX + finePhase * style.foldWavelength3() / (float)(2 * Math.PI);
        offset += style.foldAmplitude() * 0.1f
            * (float)Math.sin(2 * Math.PI * fineDist / style.foldWavelength3());

        return offset * domainDecay;
    }

    /**
     * 真倾角：把区域倾角折成每个水平位置的垂直偏移，使层界成为倾斜面。
     *
     * <p>沿倾向方向 u 走一个面板宽度，层界的抬降幅度为 {@code tan(dip)·panel/(2π)}，
     * 保证在零点处的斜率正好等于倾角；再用 {@code 4 + dip×0.6} 格封顶，避免陡倾域
     * 把地层整体推出地表。
     *
     * <p>这里必须用正弦而不是原来的三角波：三角波在面板中线处从 +0.5 直接翻到 −0.5，
     * 相邻两列的整体错断会突然相差两倍幅度，于是地下每隔一个面板就出现一张贯穿全深、
     * 笔直的竖直岩墙（地台约 9 格，造山带可达 44 格）。
     */
    public static float computeDipOffset(int x, int z, StructuralStyle style, long worldSeed, TectonicDomain domain) {
        return computeDipOffset(x, z, style, worldSeed, domain,
            GeoTectonics.domainBoundaryDecay(x, z, worldSeed, domain));
    }

    /** 同 {@link #computeDipOffset(int, int, StructuralStyle, long, TectonicDomain)}，边界衰减由调用方传入。 */
    public static float computeDipOffset(int x, int z, StructuralStyle style, long worldSeed,
                                         TectonicDomain domain, float decay) {
        if (style.dipDegrees() <= 0.05f) return 0f;

        if (decay <= 0f) return 0f;

        float azimuth = style.dipAzimuth();
        float u = x * (float)Math.sin(azimuth) + z * (float)Math.cos(azimuth);

        float panel = Math.max(64f, style.dipPanelWidth());
        // 面板边界同样加低频弯曲，否则走向固定之后面板是一刀切直的。
        u += (float)(GeoNoise.perlinNoise(x * 0.0035, z * 0.0035, worldSeed + 0x9E11L) * 0.45) * panel;
        float slope = (float)Math.tan(Math.toRadians(style.dipDegrees()));
        float amplitude = Math.min(slope * panel / (float)(2 * Math.PI), 4f + style.dipDegrees() * 0.6f);

        return amplitude * (float)Math.sin(2 * Math.PI * u / panel) * decay;
    }

    public static FaultResult computeFaultEffect(int x, int z, long worldSeed) {
        return computeFaultEffect(x, (int)FAULT_REF_Y, z, worldSeed);
    }

    /**
     * 断层效应。断层面按 {@link Fault#dipAngle()} 向深部倾斜：深度每变化 1 格，
     * 断层迹线在法向上平移 {@code 1/tan(dip)} 格，因此同一条断层在不同深度
     * 的错断位置会移动，而不是一根竖直的缝。
     *
     * <p>位移沿走向（超过 {@link FaultGrid#FAULT_HALF_LENGTH}）与法向
     * （超过 {@link FaultGrid#FAULT_PERP_HALF_WIDTH}）衰减到 0：断层因此是有限的，
     * 不会像以前那样"半平面无限延伸"，也就不会在 256 格网格线上被切断。
     * 多条断层重叠时取**离断层面最近**的一条，而不是列表里的第一条。
     */
    public static FaultResult computeFaultEffect(int x, int y, int z, long worldSeed) {

        List<Fault> localFaults = FaultGrid.getFaultsAt(x, z, worldSeed);

        Fault nearFault = null;
        float nearDist = Float.MAX_VALUE;
        float nearFade = 0f;
        boolean nearHanging = false;

        for (Fault fault : localFaults) {
            float cosS = (float)Math.cos(fault.strike());
            float sinS = (float)Math.sin(fault.strike());
            float signedDistance = -(x - fault.centerX()) * sinS + (z - fault.centerZ()) * cosS;

            // 断层面向深部倾斜：把当前高度折算到断层面的法向距离
            float dipRad = (float)Math.toRadians(Math.max(5f, Math.min(89f, fault.dipAngle())));
            float cot = 1f / (float)Math.tan(dipRad);
            signedDistance += (FAULT_REF_Y - y) * cot;

            // 沿走向的有限长与法向的衰减带：越靠近断层中心越接近满位移
            float along = (x - fault.centerX()) * cosS + (z - fault.centerZ()) * sinS;
            float alongFade = clamp01((FaultGrid.FAULT_HALF_LENGTH - Math.abs(along)) / FaultGrid.FAULT_LENGTH_FADE);
            float perpFade = clamp01((FaultGrid.FAULT_PERP_HALF_WIDTH - Math.abs(signedDistance)) / FaultGrid.FAULT_PERP_FADE);
            float fade = alongFade * perpFade;
            if (fade <= 0f) continue;

            float horizontalDist = Math.abs(signedDistance);
            if (horizontalDist < nearDist) {
                nearDist = horizontalDist;
                nearFade = fade;
                nearHanging = signedDistance > 0;
                nearFault = fault;
            }
        }

        if (nearFault == null) return FaultResult.NONE;

        boolean inDamageZone = nearDist < nearFault.zoneWidth() / 2.0f;
        if (inDamageZone) {
            RockClass breccia = computeBrecciaType(nearFault, nearDist, nearFault.zoneWidth() / 2.0f);
            return new FaultResult(slipOffset(nearFault, nearHanging) * nearFade, breccia);
        }

        float offset = slipOffset(nearFault, nearHanging);
        return offset == 0f ? FaultResult.NONE : new FaultResult(offset * nearFade, null);
    }

    /** 盘内竖直位移：走滑断层没有垂直落差，正断层上盘下降，逆断层上盘抬升。 */
    private static float slipOffset(Fault fault, boolean hangingWall) {
        if (fault.type() == FaultType.STRIKE_SLIP || !hangingWall) return 0f;
        return fault.type() == FaultType.REVERSE ? -fault.displacement() : fault.displacement();
    }

    private static float clamp01(float v) {
        return v <= 0f ? 0f : Math.min(v, 1f);
    }

    private static RockClass computeBrecciaType(Fault fault, float dist, float halfWidth) {
        float ratio = dist / halfWidth;
        if (ratio < 0.33f) return RockClass.MYLONITE;
        if (ratio < 0.66f) return RockClass.CATACLASITE;
        return RockClass.FAULT_BRECCIA;
    }
}
