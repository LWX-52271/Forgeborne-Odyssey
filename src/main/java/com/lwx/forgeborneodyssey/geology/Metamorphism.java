package com.lwx.forgeborneodyssey.geology;

/**
 * Phase 3：变质作用。
 * <p>
 * 区域变质：造山带/火山弧核部随深度升温升压，按变质级把原岩改造成对应的变质岩：
 * <pre>
 * 泥质岩：页岩/泥岩 → 板岩 → 千枚岩 → 片岩 → 片麻岩
 * 砂岩  ：砂岩 → 石英岩
 * 碳酸盐：灰岩/白云岩/白垩/燧石 → 大理岩
 * 基性岩：玄武岩/安山岩/凝灰岩 → 角闪岩 → 麻粒岩
 * 花岗质：花岗岩/花岗闪长岩/闪长岩/辉长岩/橄榄岩 → 片麻岩 → 麻粒岩
 * </pre>
 * 接触变质（角岩/斑点板岩）由 {@link IntrusionProfile} 在侵入体附近直接覆盖。
 */
public final class Metamorphism {

    private Metamorphism() {}

    /** 变质级低于此值视为未变质 */
    private static final float MIN_GRADE = 0.30f;

    /**
     * 计算变质级（0–1）。
     *
     * @param core  构造核部接近度（0 = 无变质背景，1 = 造山核部）
     * @param depth 地表以下深度（格）
     */
    public static float grade(float core, float depth) {
        if (core <= 0f || depth <= 25f) return 0f;
        float gate = clamp01((depth - 25f) / 110f);          // 25–135 格渐入
        float thermal = 0.45f + 0.55f * Math.min(depth, 700f) / 700f;
        return clamp01(core * thermal * gate);
    }

    /** 对原岩应用区域变质；未达到变质门槛时原样返回。 */
    public static RockClass regional(RockClass protolith, CachedColumn cached, float depth) {
        float grade = grade(cached.metamorphicCore, depth);
        if (grade < MIN_GRADE) return protolith;

        return switch (protolith) {
            case SHALE, MUDSTONE, CLAYSTONE, SILTSTONE, SLATE -> pelitic(grade);
            case PHYLLITE -> pelitic(grade);
            case SCHIST -> grade > 0.82f ? RockClass.GNEISS : protolith;

            case SANDSTONE -> RockClass.QUARTZITE;
            case CONGLOMERATE, BOULDER_CONGLOMERATE ->
                grade > 0.80f ? RockClass.GNEISS : protolith;
            case LIMESTONE, DOLOMITE, CHALK, CHERT -> RockClass.MARBLE;

            case BASALT, ANDESITE, TUFF -> {
                if (grade > 0.88f) yield RockClass.GRANULITE;
                if (grade > 0.50f) yield RockClass.AMPHIBOLITE;
                yield protolith;
            }

            case GRANITE, GRANODIORITE, DIORITE, GABBRO, PERIDOTITE -> {
                if (grade > 0.90f) yield RockClass.GRANULITE;
                if (grade > 0.70f) yield RockClass.GNEISS;
                yield protolith;
            }

            default -> protolith;
        };
    }

    private static RockClass pelitic(float grade) {
        if (grade < 0.45f) return RockClass.SLATE;
        if (grade < 0.62f) return RockClass.PHYLLITE;
        if (grade < 0.80f) return RockClass.SCHIST;
        return RockClass.GNEISS;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }
}
