package com.lwx.forgeborneodyssey.geology;

import java.util.List;

class CachedColumn {
    final int surfaceY;
    final List<StratigraphicUnit> column;
    final TectonicDomain domain;
    final long columnSeed;
    final StructuralStyle style;
    final long worldSeed;
    /** 每个地层单元的下界深度（相对地表），unitDepthLimit[i] 为第 i 层结束处 */
    final int[] unitDepthLimit;
    /** 每层按列级噪声一次性选定的岩性（主/次岩性），免去逐方块噪声 */
    final RockClass[] unitRock;
    final float totalThickness;
    /** 不整合面折叠幅度；无角度不整合时为 0 */
    final float unconformityOldFold;
    final float unconformityY;

    /** Phase 3：影响本列的侵入体；无侵入体时为 null */
    final IntrusionProfile intrusion;
    /** Phase 3：区域变质核部接近度（0–1），0 表示无区域变质 */
    final float metamorphicCore;

    CachedColumn(int x, int z, int surfaceY, List<StratigraphicUnit> column, TectonicDomain domain,
                 StructuralStyle style, long worldSeed, long columnSeed,
                 IntrusionProfile intrusion, float metamorphicCore) {
        this.surfaceY = surfaceY;
        this.column = column;
        this.domain = domain;
        this.style = style;
        this.worldSeed = worldSeed;
        this.columnSeed = columnSeed;
        this.intrusion = intrusion;
        this.metamorphicCore = metamorphicCore;

        this.unitDepthLimit = new int[column.size()];
        int accumulated = 0;
        float total = 0f;
        for (int i = 0; i < column.size(); i++) {
            StratigraphicUnit unit = column.get(i);
            total += unit.meanThickness();
            accumulated += (int) unit.meanThickness();
            unitDepthLimit[i] = Math.min(accumulated, surfaceY + 64);
        }
        this.totalThickness = total;

        // 次岩性分布只取决于 (x,z,columnSeed)，每列只算一次噪声
        float faciesNoise = (float) GeoNoise.perlinNoise(x * 0.15, z * 0.15, columnSeed + 911);
        this.unitRock = new RockClass[column.size()];
        for (int i = 0; i < column.size(); i++) {
            StratigraphicUnit unit = column.get(i);
            RockClass rock = unit.primaryRock();
            if (unit.secondaryRock() != null && unit.secondaryProbability() > 0
                    && faciesNoise > (1.0 - unit.secondaryProbability() * 2.0)) {
                rock = unit.secondaryRock();
            }
            unitRock[i] = rock;
        }

        if (style.hasAngularUnconformity()) {
            this.unconformityY = surfaceY - style.unconformityDepth();
            this.unconformityOldFold = GeoUnconformity.oldFoldAmplitude(x, z, style, worldSeed);
        } else {
            this.unconformityY = Float.NaN;
            this.unconformityOldFold = 0f;
        }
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

    StratigraphicUnit findUnitAtDepth(int effectiveDepth) {
        return column.get(findUnitIndex(effectiveDepth));
    }
}
