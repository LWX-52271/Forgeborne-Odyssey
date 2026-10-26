import io, re, sys

ROOT = r"D:/mod/1.20.1/forgeborneodyssey"

def read(p):
    with io.open(ROOT + "/" + p, encoding="utf-8") as f:
        return f.read()

def write(p, s):
    with io.open(ROOT + "/" + p, "w", encoding="utf-8", newline="\n") as f:
        f.write(s)

# ---------- 1. copper tag typo ----------
p = "src/main/resources/data/minecraft/tags/blocks/copper_ores.json"
s = read(p)
s2 = s.replace("cuprovandite_ore", "cuprovanadite_ore")
if s2 != s:
    write(p, s2)
print("copper tag:", "fixed" if s2 != s else "no change")

# ---------- 2. CachedColumn ----------
read("src/main/java/com/lwx/forgeborneodyssey/geology/CachedColumn.java")
cached = '''package com.lwx.forgeborneodyssey.geology;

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
        float faciesNoise = GeoNoise.perlinNoise(x * 0.15, z * 0.15, columnSeed + 911);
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
'''
write("src/main/java/com/lwx/forgeborneodyssey/geology/CachedColumn.java", cached)
print("CachedColumn rewritten")

# ---------- 3. GeoUnconformity: extract oldFoldAmplitude ----------
p = "src/main/java/com/lwx/forgeborneodyssey/geology/GeoUnconformity.java"
s = read(p)
old = '''        float oldStrike = style.foldAxisStrike() + (float)(Math.PI * 0.25);
        float cosA = (float)Math.cos(oldStrike);
        float sinA = (float)Math.sin(oldStrike);
        float dist = x * cosA + z * sinA;
        float oldPhase = (float)(GeoNoise.seedHash(x / 200, z / 200, worldSeed + 0xABCD, 1) * Math.PI);

        float oldFold = style.subUnconformityFoldAmplitude()
            * (float)Math.sin(2 * Math.PI * (dist + oldPhase) / (style.foldWavelength1() * 1.5f));

        float transitionDist = unconformityY - y;
        float fadeIn = Math.min(1.0f, transitionDist / 10.0f);

        return oldFold * fadeIn;
    }
'''
new = '''        float oldFold = oldFoldAmplitude(x, z, style, worldSeed);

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
'''
assert old in s, "unconformity body not found"
write(p, s.replace(old, new))
print("GeoUnconformity patched")

# ---------- 4. buildColumn passes x,z ----------
p = "src/main/java/com/lwx/forgeborneodyssey/geology/GeoStrataReplacer.java"
s = read(p)
old = '''        return new CachedColumn(surfaceY, column, domain, style, worldSeed, columnSeed,
            intrusion, metamorphicCore);'''
new = '''        return new CachedColumn(x, z, surfaceY, column, domain, style, worldSeed, columnSeed,
            intrusion, metamorphicCore);'''
assert old in s
s = s.replace(old, new)

# ---------- 5. computeRock uses cached unconformity / totalThickness ----------
old = '''        float unconformityFold = GeoUnconformity.computeUnconformityFold(
            x, z, y, cached.surfaceY, cached.style, cached.worldSeed);

        float effectiveSurfaceY = cached.surfaceY + foldOffset + unconformityFold;
        float totalThickness = computeTotalThickness(cached.column);

        RockClass rock = baseRock(x, y, z, cached, effectiveSurfaceY, totalThickness, faultResult);
        if (rock == null) return null;

        // Phase 3：先区域变质，再叠加侵入体/接触变质晕
        rock = Metamorphism.regional(rock, cached, cached.surfaceY - y);

        if (cached.intrusion != null) {
            RockClass intrusiveRock = cached.intrusion.resolve(x, y, z, cached.surfaceY);
            if (intrusiveRock != null) {
                rock = intrusiveRock;
            }
        }

        return ModGeoBlocks.getBlock(rock).defaultBlockState();'''
new = '''        float unconformityFold = 0f;
        if (cached.unconformityOldFold != 0f && y <= cached.unconformityY) {
            float fade = Math.min(1.0f, (cached.unconformityY - y) / 10.0f);
            unconformityFold = cached.unconformityOldFold * fade;
        }

        float effectiveSurfaceY = cached.surfaceY + foldOffset + unconformityFold;

        RockClass rock = baseRock(x, y, z, cached, effectiveSurfaceY, cached.totalThickness, faultResult);
        if (rock == null) return null;

        // Phase 3：先区域变质，再叠加侵入体/接触变质晕
        rock = Metamorphism.regional(rock, cached, cached.surfaceY - y);

        if (cached.intrusion != null) {
            RockClass intrusiveRock = cached.intrusion.resolve(x, y, z, cached.surfaceY);
            if (intrusiveRock != null) {
                rock = intrusiveRock;
            }
        }

        return stateOf(rock);'''
assert old in s
s = s.replace(old, new)

# ---------- 6. baseRock uses cached unitRock ----------
old = '''    private static RockClass baseRock(int x, int y, int z, CachedColumn cached,
                                      float effectiveSurfaceY, float totalThickness,
                                      FaultResult faultResult) {
        StratigraphicUnit basement = cached.column.get(cached.column.size() - 1);

        if (y < effectiveSurfaceY - totalThickness) {
            return basement.primaryRock();
        }

        int effectiveDepth = (int)(effectiveSurfaceY - y);
        if (effectiveDepth < 0) return null;

        StratigraphicUnit unit = cached.findUnitAtDepth(effectiveDepth);
        if (unit == null) {
            return basement.primaryRock();
        }

        if (faultResult.inDamageZone()) {
            return faultResult.brecciaRock();
        }

        effectiveDepth += (int)faultResult.verticalOffset();
        unit = cached.findUnitAtDepth(Math.max(0, effectiveDepth));
        if (unit == null) {
            return basement.primaryRock();
        }

        return pickFacies(unit, x, y, z, cached.columnSeed);
    }

    private static float computeTotalThickness(List<StratigraphicUnit> column) {
        float total = 0;
        for (StratigraphicUnit unit : column) {
            total += unit.meanThickness();
        }
        return total;
    }

    private static RockClass pickFacies(StratigraphicUnit unit, int x, int y, int z, long seed) {
        if (unit.secondaryRock() == null || unit.secondaryProbability() <= 0) {
            return unit.primaryRock();
        }
        double noise = GeoNoise.perlinNoise(x * 0.15, z * 0.15, seed + 911);
        return noise > (1.0 - unit.secondaryProbability() * 2.0)
            ? unit.secondaryRock()
            : unit.primaryRock();
    }
'''
new = '''    private static RockClass baseRock(int x, int y, int z, CachedColumn cached,
                                      float effectiveSurfaceY, float totalThickness,
                                      FaultResult faultResult) {
        RockClass[] rocks = cached.unitRock;
        RockClass basement = rocks[rocks.length - 1];

        if (y < effectiveSurfaceY - totalThickness) {
            return basement;
        }

        int effectiveDepth = (int)(effectiveSurfaceY - y);
        if (effectiveDepth < 0) return null;

        if (faultResult.inDamageZone()) {
            return faultResult.brecciaRock();
        }

        effectiveDepth += (int)faultResult.verticalOffset();
        if (effectiveDepth < 0) effectiveDepth = 0;
        return rocks[cached.findUnitIndex(effectiveDepth)];
    }

    /** 岩性 → 方块状态的缓存（注册表冻结后惰性填充）。 */
    private static final BlockState[] ROCK_STATES = new BlockState[RockClass.values().length];

    private static BlockState stateOf(RockClass rock) {
        BlockState state = ROCK_STATES[rock.ordinal()];
        if (state == null) {
            state = ModGeoBlocks.getBlock(rock).defaultBlockState();
            ROCK_STATES[rock.ordinal()] = state;
        }
        return state;
    }
'''
assert old in s
s = s.replace(old, new)

# ---------- 7. fast path in the per-block loop ----------
old = '''                int soilEnd = 3 + weathering.soilDepth();
                int saproliteEnd = soilEnd + weathering.saproliteDepth();
                int weatheredEnd = saproliteEnd + weathering.weatheredDepth();

                for (int y = rockMinY; y < surfaceY; y++) {'''
new = '''                int soilEnd = 3 + weathering.soilDepth();
                int saproliteEnd = soilEnd + weathering.saproliteDepth();
                int weatheredEnd = saproliteEnd + weathering.weatheredDepth();

                // 无侵入体/区域变质/断层变动/角度不整合的“简单列”走纯数组查表，避免逐方块噪声
                int foldShift = (int) foldOffset;
                boolean fastPath = !cached.style.hasAngularUnconformity()
                    && cached.intrusion == null
                    && cached.metamorphicCore <= 0f
                    && !faultResult.inDamageZone()
                    && Math.abs(faultResult.verticalOffset()) < 0.5f;
                if (fastPath) {
                    foldShift = Math.max(foldShift, 0);
                }
                BlockState lastRock = null;

                for (int y = rockMinY; y < surfaceY; y++) {'''
assert old in s
s = s.replace(old, new)

old = '''                    BlockState existing = section.getStates().get(dx, y & 15, dz);
                    if (!isReplaceable(existing)) continue;

                    int depth = surfaceY - y;
                    if (depth >= 3) {
                        if (depth < soilEnd) {
                            section.getStates().set(dx, y & 15, dz, weathering.soil());
                            continue;
                        }
                        if (depth < saproliteEnd) {
                            section.getStates().set(dx, y & 15, dz, ModBlocks.REGOLITH.get().defaultBlockState());
                            continue;
                        }
                        if (depth < weatheredEnd) {
                            section.getStates().set(dx, y & 15, dz, ModBlocks.SHATTERED_BEDROCK.get().defaultBlockState());
                            continue;
                        }
                    } else {
                        // 顶部两格保留原版地表（草方块/沙子），风化剖面从第三格开始
                        continue;
                    }

                    BlockState rock = computeRock(x, y, z, cached, foldOffset, faultResult);
                    if (rock != null) {
                        section.getStates().set(dx, y & 15, dz, rock);
                    }'''
new = '''                    BlockState existing = section.getStates().get(dx, y & 15, dz);
                    if (!isReplaceable(existing)) {
                        lastRock = null;
                        continue;
                    }

                    int depth = surfaceY - y;
                    if (depth >= 3) {
                        if (depth < soilEnd) {
                            section.getStates().set(dx, y & 15, dz, weathering.soil());
                            lastRock = null;
                            continue;
                        }
                        if (depth < saproliteEnd) {
                            section.getStates().set(dx, y & 15, dz, ModBlocks.REGOLITH.get().defaultBlockState());
                            lastRock = null;
                            continue;
                        }
                        if (depth < weatheredEnd) {
                            section.getStates().set(dx, y & 15, dz, ModBlocks.SHATTERED_BEDROCK.get().defaultBlockState());
                            lastRock = null;
                            continue;
                        }
                    } else {
                        // 顶部两格保留原版地表（草方块/沙子），风化剖面从第三格开始
                        lastRock = null;
                        continue;
                    }

                    BlockState rock;
                    if (fastPath) {
                        int d = depth + foldShift;
                        rock = stateOf(cached.unitRock[cached.findUnitIndex(Math.max(0, d))]);
                    } else {
                        rock = computeRock(x, y, z, cached, foldOffset, faultResult);
                    }
                    if (rock == null) {
                        lastRock = null;
                    } else if (rock != lastRock) {
                        section.getStates().set(dx, y & 15, dz, rock);
                        lastRock = rock;
                    }'''
assert old in s
s = s.replace(old, new)

write(p, s)
print("GeoStrataReplacer patched")
