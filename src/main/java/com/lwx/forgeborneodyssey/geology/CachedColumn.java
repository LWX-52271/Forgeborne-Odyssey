package com.lwx.forgeborneodyssey.geology;

import java.util.List;

class CachedColumn {
    /** 原始地表高度。地貌削平不改它——地层是网格对齐的，削掉的是岩石，不是把岩层上抬。 */
    final int surfaceY;
    final List<StratigraphicUnit> column;
    final TectonicDomain domain;
    final long faciesSeed;
    final StructuralStyle style;
    final long worldSeed;
    /** 每个地层单元的下界深度（相对地表），unitDepthLimit[i] 为第 i 层结束处 */
    final int[] unitDepthLimit;
    /** 每层按列级噪声一次性选定的岩性（主/次岩性），免去逐方块噪声 */
    final RockClass[] unitRock;
    /**
     * A 方案（层内薄夹层）：每个单元一层「夹层表」——周期（格）、密度（%）、种子、夹层岩性。
     * 周期 0 表示该层不做夹层（基底）。判定在写地层时按深度 O(1) 做，不需要逐格噪声，
     * 也不需要每列存一整张深度→岩性的表。
     */
    final byte[] bedPeriod;
    final byte[] bedDensity;
    final int[] bedSeed;
    final RockClass[] bedRock;
    final float totalThickness;
    /** 不整合面折叠幅度；无角度不整合时为 0 */
    final float unconformityOldFold;
    final float unconformityY;

    /** Phase 3：影响本列的侵入体；无侵入体时为 null */
    final IntrusionProfile intrusion;
    /** Phase 3：区域变质核部接近度（0–1），0 表示无区域变质 */
    final float metamorphicCore;

    CachedColumn(int x, int z, int surfaceY, List<StratigraphicUnit> column, TectonicDomain domain,
                 StructuralStyle style, long worldSeed, long faciesSeed,
                 IntrusionProfile intrusion, float metamorphicCore) {
        this.surfaceY = surfaceY;
        this.column = column;
        this.domain = domain;
        this.style = style;
        this.worldSeed = worldSeed;
        this.faciesSeed = faciesSeed;
        this.intrusion = intrusion;
        this.metamorphicCore = metamorphicCore;

        this.unitDepthLimit = new int[column.size()];
        float accumulated = 0f;
        float total = 0f;
        // 层界深度上限 = 世界底部所在的深度（overworld minBuildHeight = -64）。
        // 超过这个深度的单元在游戏里根本不存在，压到同一深度即可。
        int floorDepth = surfaceY + 64;
        for (int i = 0; i < column.size(); i++) {
            StratigraphicUnit unit = column.get(i);
            total += unit.meanThickness();
            accumulated += actualThickness(x, z, unit, i, worldSeed);
            unitDepthLimit[i] = (int) Math.min(accumulated, floorDepth);
        }
        this.totalThickness = total;

        // 次岩性分布只取决于 (x,z,faciesSeed)，每层各取一次噪声。
        // faciesSeed 取「省区种子」而不是「逐列种子」：逐列随机会让同一层里出现一格宽、
        // 贯穿全层高的竖直条纹（不同岩石竖着相接一条直线），按省区取样则是一片片连成
        // 片的岩相斑块，边界自然不规则。
        // 每层用**各自的**噪声：同一列所有层共用一个值时，整列会一起换成次岩性，
        // 结果就是一道从上到下的竖直岩性带（看似"竖线"）。
        this.unitRock = new RockClass[column.size()];
        this.bedPeriod = new byte[column.size()];
        this.bedDensity = new byte[column.size()];
        this.bedSeed = new int[column.size()];
        this.bedRock = new RockClass[column.size()];
        boolean interbeds = !GeoDebugSwitches.DISABLE_INTERBEDS;
        for (int i = 0; i < column.size(); i++) {
            StratigraphicUnit unit = column.get(i);
            RockClass rock = unit.primaryRock();
            if (unit.secondaryRock() != null && unit.secondaryProbability() > 0) {
                float faciesNoise = (float) GeoNoise.perlinNoise(
                    x * 0.07, z * 0.07, faciesSeed + 911 + i * 7919L);
                if (faciesNoise > (1.0 - unit.secondaryProbability() * 2.0)) {
                    rock = unit.secondaryRock();
                }
            }
            unitRock[i] = rock;

            // 层内薄夹层：基底（999 格）不做；其余按 3–6 格一个"桶"，45–75% 的桶里放 1–2 格夹层。
            // 岩性优先用本层的次岩性（页岩夹灰岩、灰岩夹页岩这种互层），没有就退到粉砂岩。
            if (interbeds && unit.meanThickness() < 900f) {
                int h = (int) GeoNoise.seedHashLong(x * 31 + i, z * 17 + 3, worldSeed + 0xBED5L);
                bedPeriod[i] = (byte) (3 + (h & 1));
                bedDensity[i] = (byte) (60 + ((h >>> 3) & 31));
                bedSeed[i] = h * 0x9E3779B1 + i * 0x85EBCA6B;
                RockClass bed = unit.secondaryRock();
                if (bed == null || bed == rock) bed = RockClass.SILTSTONE;
                bedRock[i] = bed;
            } else {
                bedPeriod[i] = 0;
                bedRock[i] = rock;
            }
        }

        if (style.hasAngularUnconformity()) {
            this.unconformityY = surfaceY - style.unconformityDepth();
            this.unconformityOldFold = GeoUnconformity.oldFoldAmplitude(x, z, style, worldSeed);
        } else {
            this.unconformityY = Float.NaN;
            this.unconformityOldFold = 0f;
        }
    }

    /**
     * 层厚随位置平滑起伏（TECH_SPEC Phase 1 里 computeActualThickness 的设计，此前一直没落地）。
     *
     * <p>原始实现直接累加 {@code (int) meanThickness}，同一省区内层界深度是同一个整数，
     * 层界因此是一张绝对水平的平面。这里按 80 格尺度的噪声给每层乘一个 1±2·variation
     * 的系数：同一层在不同 (x,z) 厚度不同，层界变成缓波形。
     *
     * <p>B 方案：再叠一档 830 格的超低频项（权重 0.4）——单尺度起伏会让整片地层的厚度
     * 以同一个节奏鼓起/收缩，看上去仍像被统一挤压过的千层糕；两档叠起来才有"有的地方
     * 厚、有的地方薄"的区域性差异。
     */
    private static float actualThickness(int x, int z, StratigraphicUnit unit, int index, long worldSeed) {
        float base = unit.meanThickness();
        float variation = unit.thicknessVariation();
        if (variation <= 0f || base >= 900f) {
            return base; // 基底不做起伏
        }
        double near = GeoNoise.perlinNoise(x * 0.012, z * 0.012, worldSeed + 31L * (index + 1));
        double wide = GeoNoise.perlinNoise(x * 0.0012, z * 0.0012, worldSeed + 13L * (index + 1));
        float factor = 1f + (float) (near * 0.6 + wide * 0.4) * variation * 2f;
        factor = Math.max(0.35f, Math.min(1.9f, factor));
        return Math.max(1f, base * factor);
    }

    /** 按相对地表深度定位地层单元索引。 */
    int findUnitIndex(int effectiveDepth) {
        for (int i = 0; i < unitDepthLimit.length; i++) {
            if (effectiveDepth < unitDepthLimit[i]) {
                return i;
            }
        }
        return unitDepthLimit.length - 1;
    }

    /** 第 i 层的顶界深度（相对地表）。 */
    int unitTopDepth(int unitIndex) {
        return unitIndex <= 0 ? 0 : unitDepthLimit[unitIndex - 1];
    }

    /**
     * A 方案：在给定深度上取该层的岩性，并把层内薄夹层叠进去。
     *
     * <p>夹层用「按周期分桶 + 整型哈希」生成：同一个桶内 1–2 格是夹层、其余是主岩，
     * 桶之间是否成层由哈希决定。这样既不需要逐格噪声（每区块 9.8 万格），
     * 也不会出现等间距的均匀条纹——间距与厚度都随桶号跳变。
     */
    RockClass rockWithInterbeds(int unitIndex, int rockDepth) {
        RockClass primary = unitRock[unitIndex];
        int period = bedPeriod[unitIndex];
        if (period <= 0) return primary;

        int depthInUnit = rockDepth - unitTopDepth(unitIndex);
        if (depthInUnit < 0) return primary;

        int bucket = depthInUnit / period;
        int within = depthInUnit - bucket * period;
        int h = bedSeed[unitIndex] + bucket * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0xC2B2AE35;
        h ^= h >>> 13;
        if ((h & 0xFF) >= bedDensity[unitIndex]) return primary; // 这个桶不成层
        int thick = 1 + ((h >>> 9) & 1);                        // 1–2 格
        if (within >= thick) return primary;
        RockClass bed = bedRock[unitIndex];
        return bed == primary ? primary : bed;
    }

    StratigraphicUnit findUnitAtDepth(int effectiveDepth) {
        return column.get(findUnitIndex(effectiveDepth));
    }
}
