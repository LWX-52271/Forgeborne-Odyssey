package com.lwx.forgeborneodyssey.geology;

public final class GeoUnconformity {
    private GeoUnconformity() {}

    public static float computeUnconformityFold(int x, int z, int y, int surfaceY,
                                                StructuralStyle style, long worldSeed) {
        if (!style.hasAngularUnconformity()) return 0;

        float unconformityY = surfaceY - style.unconformityDepth();

        if (y > unconformityY) return 0;

        float oldFold = oldFoldAmplitude(x, z, style, worldSeed);

        float transitionDist = unconformityY - y;
        float fadeIn = Math.min(1.0f, transitionDist / 10.0f);

        return oldFold * fadeIn;
    }

    /** 不整合面以下的旧褶皱幅度（只与列 x/z 有关，可整列缓存）。 */
    public static float oldFoldAmplitude(int x, int z, StructuralStyle style, long worldSeed) {
        float oldStrike = style.foldAxisStrike() + (float)(Math.PI * 0.25);
        float cosA = (float)Math.cos(oldStrike);
        float sinA = (float)Math.sin(oldStrike);
        float dist = x * cosA + z * sinA;
        float oldPhase = (float)(GeoNoise.seedHash(x / 200, z / 200, worldSeed + 0xABCD, 1) * Math.PI);

        return style.subUnconformityFoldAmplitude()
            * (float)Math.sin(2 * Math.PI * (dist + oldPhase) / (style.foldWavelength1() * 1.5f));
    }
}