package com.lwx.forgeborneodyssey.geology;

import java.util.List;

public final class GeoStructure {
    private GeoStructure() {}

    /** 断层面向深部倾斜时的参考高度：此处断层迹线位于 centerX/centerZ。 */
    private static final float FAULT_REF_Y = 64f;

    public static float computeFoldOffset(int x, int z, StructuralStyle style, long worldSeed, TectonicDomain domain) {

        float domainDecay = GeoTectonics.domainBoundaryDecay(x, z, worldSeed, domain);
        if (domainDecay <= 0) return 0;

        float cosA = (float)Math.cos(style.foldAxisStrike());
        float sinA = (float)Math.sin(style.foldAxisStrike());

        float phaseShift = (float)(GeoNoise.perlinNoise(x * 0.03, z * 0.03, worldSeed + 1111) * Math.PI);

        float baseDistX = x * cosA + z * sinA;
        float baseDist = baseDistX + phaseShift * style.foldWavelength1() / (float)(2 * Math.PI);

        float offset = 0;

        offset += style.foldAmplitude() * 0.6f
            * (float)Math.sin(2 * Math.PI * baseDist / style.foldWavelength1());

        float midPhase = (float)(GeoNoise.seedHash((int)(baseDist / 10), 0, worldSeed + 2222, 1) * Math.PI);
        float midDist = baseDistX + midPhase * style.foldWavelength2() / (float)(2 * Math.PI);
        offset += style.foldAmplitude() * 0.3f
            * (float)Math.sin(2 * Math.PI * midDist / style.foldWavelength2());

        float finePhase = (float)(GeoNoise.seedHash((int)(baseDist / 5), 1, worldSeed + 3333, 1) * Math.PI);
        float fineDist = baseDistX + finePhase * style.foldWavelength3() / (float)(2 * Math.PI);
        offset += style.foldAmplitude() * 0.1f
            * (float)Math.sin(2 * Math.PI * fineDist / style.foldWavelength3());

        return offset * domainDecay;
    }

    /**
     * 真倾角：把区域倾角折成每个水平位置的垂直偏移，使层界成为倾斜面。
     *
     * <p>沿倾向方向 u 走 {@code dipPanelWidth/2} 格，垂直落差为 {@code tan(dip) * u}；
     * 每个带用三角波（到中线折返）保证连续，超过 {@code 4 + dip*0.6} 格时饱和，
     * 避免陡倾域把地层整体推出地表。
     */
    public static float computeDipOffset(int x, int z, StructuralStyle style, long worldSeed, TectonicDomain domain) {
        if (style.dipDegrees() <= 0.05f) return 0f;

        float decay = GeoTectonics.domainBoundaryDecay(x, z, worldSeed, domain);
        if (decay <= 0f) return 0f;

        float azimuth = style.dipAzimuth();
        float u = x * (float)Math.sin(azimuth) + z * (float)Math.cos(azimuth);

        float panel = Math.max(64f, style.dipPanelWidth());
        float frac = u / panel - (float)Math.floor(u / panel + 0.5f); // [-0.5, 0.5)
        float raw = (float)Math.tan(Math.toRadians(style.dipDegrees())) * frac * panel * 0.5f;

        float max = 4f + style.dipDegrees() * 0.6f;
        return Math.max(-max, Math.min(max, raw)) * decay;
    }

    public static FaultResult computeFaultEffect(int x, int z, long worldSeed) {
        return computeFaultEffect(x, (int)FAULT_REF_Y, z, worldSeed);
    }

    /**
     * 断层效应。断层面按 {@link Fault#dipAngle()} 向深部倾斜：深度每变化 1 格，
     * 断层迹线在法向上平移 {@code 1/tan(dip)} 格，因此同一条断层在不同深度
     * 的错断位置会移动，而不是一根竖直的缝。
     */
    public static FaultResult computeFaultEffect(int x, int y, int z, long worldSeed) {

        List<Fault> localFaults = FaultGrid.getFaultsAt(x, z, worldSeed);

        for (Fault fault : localFaults) {
            float cosS = (float)Math.cos(fault.strike());
            float sinS = (float)Math.sin(fault.strike());
            float signedDistance = -(x - fault.centerX()) * sinS + (z - fault.centerZ()) * cosS;

            // 断层面向深部倾斜：把当前高度折算到断层面的法向距离
            float dipRad = (float)Math.toRadians(Math.max(5f, Math.min(89f, fault.dipAngle())));
            float cot = 1f / (float)Math.tan(dipRad);
            signedDistance += (FAULT_REF_Y - y) * cot;

            boolean isHangingWall = signedDistance > 0;

            float horizontalDist = Math.abs(signedDistance);
            boolean inDamageZone = horizontalDist < fault.zoneWidth() / 2.0f;

            if (inDamageZone) {
                RockClass breccia = computeBrecciaType(fault, horizontalDist, fault.zoneWidth() / 2.0f);
                float offset = 0;
                if (fault.type() != FaultType.STRIKE_SLIP) {
                    offset = isHangingWall ? fault.displacement() : 0;
                    if (fault.type() == FaultType.REVERSE) offset = -offset;
                }
                return new FaultResult(offset, breccia);
            }

            if (fault.type() != FaultType.STRIKE_SLIP && isHangingWall) {
                float offset = fault.type() == FaultType.REVERSE
                    ? -fault.displacement()
                    : fault.displacement();
                return new FaultResult(offset, null);
            }
        }

        return FaultResult.NONE;
    }

    private static RockClass computeBrecciaType(Fault fault, float dist, float halfWidth) {
        float ratio = dist / halfWidth;
        if (ratio < 0.33f) return RockClass.MYLONITE;
        if (ratio < 0.66f) return RockClass.CATACLASITE;
        return RockClass.FAULT_BRECCIA;
    }
}
