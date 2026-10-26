package com.lwx.forgeborneodyssey.geology;

/**
 * 构造样式：褶皱 + 区域倾角（dip）+ 不整合。
 *
 * <p>Phase 8-0（地质收尾）新增真倾角三件套：
 * <ul>
 *   <li>{@code dipDegrees}：区域地层倾角（度），0 表示水平层理；</li>
 *   <li>{@code dipAzimuth}：倾向（弧度，倾向 = 层面法线在水平面的投影方向）；</li>
 *   <li>{@code dipPanelWidth}：单斜带的水平宽度，控制"每隔多远换一次坡向"。</li>
 * </ul>
 * 倾角通过 {@link GeoStructure#computeDipOffset} 转成每个水平位置的垂直偏移，
 * 使层界成为真正的倾斜面，而不是整列垂直错动。
 */
public record StructuralStyle(
    float foldAmplitude,
    float foldWavelength1,
    float foldWavelength2,
    float foldWavelength3,
    float foldAxisStrike,
    boolean hasAngularUnconformity,
    float unconformityDepth,
    float subUnconformityFoldAmplitude,
    float dipDegrees,
    float dipAzimuth,
    float dipPanelWidth
) {

    /** 兼容旧调用（无倾角）：等价于水平层理。 */
    public StructuralStyle(float foldAmplitude, float foldWavelength1, float foldWavelength2, float foldWavelength3,
                           float foldAxisStrike, boolean hasAngularUnconformity,
                           float unconformityDepth, float subUnconformityFoldAmplitude) {
        this(foldAmplitude, foldWavelength1, foldWavelength2, foldWavelength3, foldAxisStrike,
            hasAngularUnconformity, unconformityDepth, subUnconformityFoldAmplitude, 0f, 0f, 256f);
    }

    public StructuralStyle withDip(float degrees, float azimuth) {
        return new StructuralStyle(foldAmplitude, foldWavelength1, foldWavelength2, foldWavelength3,
            foldAxisStrike, hasAngularUnconformity, unconformityDepth, subUnconformityFoldAmplitude,
            degrees, azimuth, dipPanelWidth);
    }

    public static final StructuralStyle NONE = new StructuralStyle(
        0, 500, 120, 25, 0, false, 0, 0
    );
}
