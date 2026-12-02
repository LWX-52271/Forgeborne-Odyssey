package com.lwx.forgeborneodyssey.geology;

/**
 * 排查用开关：启动参数里加 {@code -Dforgeborneodyssey.xxx=true} 即可临时停用对应的生成阶段，
 * 用于定位“创建世界卡 100%/OOM”的具体环节。默认全部为 false（正常运行）。
 */
public final class GeoDebugSwitches {

    /** 整个地层改写管线（GeoStrataReplacer.applyStrata）。 */
    public static final boolean DISABLE_GEOLOGY =
        Boolean.getBoolean("forgeborneodyssey.disableGeology");

    /** Phase 6 地表沉积（风成/钙结层/冲积/海滩）。 */
    public static final boolean DISABLE_SURFACE_SEDIMENTS =
        Boolean.getBoolean("forgeborneodyssey.disableSurfaceSediments");

    /** P1 陡坡裸岩（顶部草/土换成真实岩层）。关掉后退回"陡坡挂草"的旧观感，用于 A/B 对比。 */
    public static final boolean DISABLE_SURFACE_COVER =
        Boolean.getBoolean("forgeborneodyssey.disableSurfaceCover");

    /** 所有地表地物（露头、滚石、坡积）。 */
    /** 关掉"地层并入世界生成"：退回区块加载后的延迟队列铺写（用于 A/B 测量）。 */
    public static final boolean DISABLE_STRATA_IN_GEN =
        Boolean.getBoolean("forgeborneodyssey.disableStrataInGen");

    public static final boolean DISABLE_SURFACE_FEATURES =
        Boolean.getBoolean("forgeborneodyssey.disableSurfaceFeatures");

    /** 指示植物（矿化指示花）。 */
    public static final boolean DISABLE_INDICATOR_FLOWERS =
        Boolean.getBoolean("forgeborneodyssey.disableIndicatorFlowers");

    /** 矿床生成（OreDeposits）。 */
    public static final boolean DISABLE_ORE_DEPOSITS =
        Boolean.getBoolean("forgeborneodyssey.disableOreDeposits");

    /** 层内薄夹层（A 方案）。关掉后退回"整层单一岩性"的旧观感，用于 A/B 对比。 */
    public static final boolean DISABLE_INTERBEDS =
        Boolean.getBoolean("forgeborneodyssey.disableInterbeds");

    /** 高山分带（雪线/林线）。关掉后退回"高山顶一片草"的旧观感。 */
    public static final boolean DISABLE_ALPINE_BANDS =
        Boolean.getBoolean("forgeborneodyssey.disableAlpineBands");

    private GeoDebugSwitches() {
    }
}
