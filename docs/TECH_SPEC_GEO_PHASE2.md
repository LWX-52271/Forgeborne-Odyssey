# Phase 2 技术规格：构造深化

> 版本：v0.3.0-geo
> 目标：地层不再是水平叠放——褶皱弯曲、断层错断、不整合突变，让地下真正有"地质构造"
> 依赖：Phase 1（地层基底）
> 前置阅读：`GEOLOGY_REDESIGN.md` 第五章（构造样式层）

---

## 一、本阶段边界

### 1.1 做什么

```
✅ 多波长褶皱系统（正弦叠加，确定性噪声驱动）
✅ 断层系统（正/逆/走滑）含断层破碎带
✅ 断层破碎带方块替换（启用 Phase-1-预留的 FAULT_BRECCIA / CATACLASITE / MYLONITE）
✅ 角度不整合面（下伏地层有独立褶皱，与上覆地层分离）
✅ 柱状缓存性能优化（区域级缓存替代每区块重建）
```

### 1.2 不做什么

```
❌ Mixin 注入生成阶段（延后至 Phase 3，当前 ChunkEvent.Load 方案功能完备）
❌ 岩浆侵入体（Phase 3）
❌ 矿床生成（Phase 4）
❌ 新岩石种类（仅启用 Phase 1 已定义的 3 种构造岩）
❌ 连脉/节理组（超出层状构造范围）
❌ 纹理重绘（继续使用纯色/简单纹理占位）
```

### 1.3 为什么继续用 ChunkEvent.Load

```
Phase 1 已验证后处理方案在生产环境中功能正确、性能可接受。
Phase 2 的褶皱/断层计算与 Phase 1 的 computeRock 共享同一个 (x,y,z) 查询接口，
迁移到 Mixin 只改变调用时机，不改变核心算法。
将 Mixin 推迟到 Phase 3（岩浆侵入体需要 Mixin 访问密度函数上下文）是更自然的时机。
```

---

## 二、包结构变化

```
新增:
  geology/
    GeoStructure.java             — 褶皱/断层核心计算（新增）
    GeoUnconformity.java          — 不整合面判定与叠加（新增）
    FaultGrid.java                — 断层空间哈希格网（新增）
    StructuralStyle.java          — 构造样式参数 record（新增）

修改:
  geology/
    GeoStrataReplacer.java        — computeRock() 加入褶皱偏移和断层判定
    CachedColumn.java             — 增加构造样式缓存字段
    StratigraphicUnit.java        — 增加 isUnconformable() 字段
    GeoTectonics.java             — computeDomain() 同时返回 StructuralStyle
    ModGeoBlocks.java             — 注册 3 种构造岩方块

删除:
    无
```

---

## 三、数据模型

### 3.1 构造样式参数

```java
// geology/StructuralStyle.java

/**
 * 一个 (x,z) 位置的构造样式。
 * 由构造域类型和局部噪声共同决定。
 */
public record StructuralStyle(
    float foldAmplitude,      // 褶皱总幅度（m），0 = 水平地层
    float foldWavelength1,    // 大褶皱波长（m），200-400
    float foldWavelength2,    // 中褶皱波长（m），50-80
    float foldWavelength3,    // 小褶皱波长（m），10-25
    float foldAxisStrike,     // 褶皱轴走向（弧度），0=NS, 1.57=EW
    boolean hasAngularUnconformity,  // 是否存在角度不整合
    float unconformityDepth,  // 不整合面深度（地表以下 m）
    float subUnconformityFoldAmplitude  // 不整合面以下地层的额外褶皱幅度
)
```

**构造域默认参数：**

| 域 | foldAmplitude | wavelengths | 说明 |
|----|---------------|-------------|------|
| SHIELD | 5-10 | 300/80/15 | 古老基底有轻微褶皱 |
| PLATFORM | 2-5 | 400/100/20 | 地台近乎水平 |
| OROGENIC_BELT | 20-40 | 200/60/12 | 强烈褶皱 |
| CONTINENTAL_RIFT | 8-15 | 250/70/15 | 裂谷边缘倾斜 |
| PASSIVE_MARGIN | 3-8 | 350/90/18 | 向海微倾 |
| VOLCANIC_ARC | 10-20 | 200/55/12 | 弧区中等褶皱 |
| OCEANIC_BASIN | 0-2 | 500/120/25 | 洋壳近乎水平 |

### 3.2 不整合面标记（扩展 StratigraphicUnit）

```java
// geology/StratigraphicUnit.java 新增字段

public record StratigraphicUnit(
    // --- 原有字段 ---
    String name,
    RockClass primaryRock,
    RockClass secondaryRock,
    float secondaryProbability,
    float meanThickness,
    float thicknessVariation,
    DepositionalEnvironment depoEnv,
    String thicknessReason,

    // --- Phase 2 新增 ---
    boolean isUnconformable,  // 该组的底界是否为不整合面
    UnconformityType unconformityType  // 不整合类型
)

public enum UnconformityType {
    NONE,                  // 正常整合接触
    ANGULAR,               // 角度不整合（下伏地层曾褶皱/倾斜）
    DISCONFORMITY,         // 平行不整合（侵蚀面）
    NONCONFORMITY          // 非整合（沉积岩→变质基底）
}
```

### 3.3 断层数据结构

```java
// geology/FaultGrid.java

/**
 * 断层空间哈希格网。
 * 世界被划分为 256×256 的格网单元，每个单元最多 3 条断层。
 * 查询时 O(1) 定位到所在格网。
 */
public class FaultGrid {

    private static final int GRID_SIZE = 256;  // 格网单元边长

    /**
     * 返回影响 (x,z) 的所有断层。
     * 最多返回 3 条（设计上限）。
     */
    public static List<Fault> getFaultsAt(int x, int z, long worldSeed) {
        int gx = Math.floorDiv(x, GRID_SIZE);
        int gz = Math.floorDiv(z, GRID_SIZE);

        // 确定性生成该格网的断层列表
        long gridSeed = GeoNoise.seedHashLong(gx, gz, worldSeed + 0xBEEF);

        // 该格网是否含断层？（约 30% 概率）
        double threshold = GeoNoise.perlinNoise(gx * 0.5, gz * 0.5, worldSeed + 0xCAFE);
        if (Math.abs(threshold) < 0.4) return List.of();  // 70% 格子无断层

        // 该格网有 1-3 条断层
        int count = 1 + (int)(Math.abs(GeoNoise.seedHash(gx, gz, worldSeed + 0xDEAD, 1)) * 2.99);
        List<Fault> faults = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            faults.add(generateFaultForGrid(gx, gz, i, worldSeed));
        }
        return faults;
    }

    private static Fault generateFaultForGrid(int gx, int gz, int index, long worldSeed) {
        long seed = GeoNoise.seedHashLong(gx * 31 + gz * 37 + index, 0, worldSeed + 0xFACE);

        // 走向：0-360°
        float strike = (float)((seed & 0xFFFF) / 65535.0 * Math.PI * 2);
        // 倾角：30°-85°
        float dip = (float)(30 + ((seed >> 16) & 0xFF) / 255.0 * 55);
        // 断距：5-40 格
        float displacement = 5 + ((seed >> 24) & 0x3F);
        // 破碎带宽度：1-5 格
        float zoneWidth = 1 + ((seed >> 30) & 0x03);

        FaultType type;
        int typeCode = (int)((seed >> 20) & 0x03);
        type = switch (typeCode) {
            case 0 -> FaultType.NORMAL;
            case 1 -> FaultType.REVERSE;
            case 2 -> FaultType.STRIKE_SLIP;
            default -> FaultType.NORMAL;
        };

        // 断层中心在格网内的偏移（0-256）
        float centerX = ((seed >> 36) & 0xFF);
        float centerZ = ((seed >> 44) & 0xFF);
        float absX = gx * GRID_SIZE + centerX;
        float absZ = gz * GRID_SIZE + centerZ;

        return new Fault(type, strike, dip, displacement, zoneWidth, absX, absZ);
    }
}

record Fault(
    FaultType type,
    float strike,         // 走向（弧度）
    float dipAngle,       // 倾角（度）
    float displacement,   // 断距（格）
    float zoneWidth,      // 破碎带宽度（格）
    float centerX,        // 断层线中心 X
    float centerZ         // 断层线中心 Z
)

enum FaultType {
    NORMAL,       // 正断层：拉张，上盘下降
    REVERSE,      // 逆断层：挤压，上盘上升
    STRIKE_SLIP   // 走滑断层：水平错动
}
```

---

## 四、算法设计

### 4.1 五步查询管线（扩展自 Phase 1 的四步）

```
输入：(x, y, z) 世界坐标
──────────────────────────────────────────
Step 1: 构造域判定 + 构造样式参数
   GeoTectonics.computeStyle(x,z,seed) → StructuralStyle
   └─ 同时判定域类型 + 褶皱幅度/波长

Step 2: 序列选择（同 Phase 1）
   GeoTectonics.selectColumn(x,z,seed,domain) → List<StratigraphicUnit>

Step 3: 构造样式变换
   foldOffset = computeFoldOffset(x,z,style,seed)
   faultOffset = computeFaultOffset(x,y,z,seed)
   effectiveY = y + foldOffset + faultOffset
   └─ 如果 effectiveY > surfaceY：地层被抬升至地表以上 → 应用风化处理
   └─ 如果 effectiveY < surfaceY - totalThickness：超出序列 → 返回基底

Step 4: 地层单位定位（同 Phase 1，但用 effectiveY）
   effectiveDepth = surfaceY - effectiveY
   findUnitAtDepth(effectiveDepth) → StratigraphicUnit

Step 5: 岩相变化 + 断层破碎带替换
   └─ 如果在断层破碎带：替换为 FAULT_BRECCIA / CATACLASITE / MYLONITE
   └─ 否则：pickFacies() → primaryRock / secondaryRock
──────────────────────────────────────────
输出：BlockState
```

### 4.2 Step 3a: 褶皱偏移计算

```java
// geology/GeoStructure.java

/**
 * 多波长褶皱叠加。
 *
 * 地质原理：
 *   褶皱不是单一波长的正弦波。造山带的褶皱是多个构造事件叠加的结果——
 *   区域褶皱（波长数百米）+ 局部揉皱（波长数十米）+ 层间小褶皱（波长数米）。
 *
 * 算法：
 *   1. 计算 (x,z) 到褶皱轴的带符号距离
 *   2. 距离 = (x - cx) * cos(axisStrike) + (z - cz) * sin(axisStrike)
 *   3. 多个正弦波叠加
 *
 * 边界效应衰减：
 *   在构造域边界，褶皱幅度使用平滑插值衰减，避免突变。
 */
public static float computeFoldOffset(int x, int z, StructuralStyle style, long worldSeed, TectonicDomain domain) {

    // 1. 构造域边界衰减因子（0-1）
    float domainDecay = GeoTectonics.domainBoundaryDecay(x, z, worldSeed, domain);

    // 2. 计算到褶皱轴的带符号距离
    float cosA = (float)Math.cos(style.foldAxisStrike());
    float sinA = (float)Math.sin(style.foldAxisStrike());

    // 基频相位偏移（不同位置褶皱相位不同，避免全图同步弯曲）
    float phaseShift = (float)(GeoNoise.perlinNoise(x * 0.03, z * 0.03, worldSeed + 1111) * Math.PI);

    // 褶皱轴距离（基频）
    float baseDistX = (x - 0) * cosA + (z - 0) * sinA;  // 相对于世界原点
    float baseDist = baseDistX + phaseShift * style.foldWavelength1() / (float)(2 * Math.PI);

    // 3. 多波长叠加
    float offset = 0;

    // 大褶皱：波长 200-400，幅度 15-40
    offset += style.foldAmplitude() * 0.6f
        * (float)Math.sin(2 * Math.PI * baseDist / style.foldWavelength1());

    // 中褶皱：波长 50-80，幅度叠加
    float midPhase = (float)(GeoNoise.seedHash((int)(baseDist / 10), 0, worldSeed + 2222, 1) * Math.PI);
    float midDist = baseDistX + midPhase * style.foldWavelength2() / (float)(2 * Math.PI);
    offset += style.foldAmplitude() * 0.3f
        * (float)Math.sin(2 * Math.PI * midDist / style.foldWavelength2());

    // 小褶皱：波长 10-25，低幅度揉皱
    float finePhase = (float)(GeoNoise.seedHash((int)(baseDist / 5), 1, worldSeed + 3333, 1) * Math.PI);
    float fineDist = baseDistX + finePhase * style.foldWavelength3() / (float)(2 * Math.PI);
    offset += style.foldAmplitude() * 0.1f
        * (float)Math.sin(2 * Math.PI * fineDist / style.foldWavelength3());

    // 4. 应用衰减
    return offset * domainDecay;
}
```

**视觉效果验证：**

```
幅度 30 格的大褶皱：
  在向斜核部（offset = -30），地表以下 30 格就能看到基底——岩层被"压缩"了
  在背斜核部（offset = +30），挖到 -64 都还是浅层岩石——岩层被"拉深"了
  同一高度上，不同水平位置看到不同的岩石 ← 验收关键
```

### 4.3 Step 3b: 断层偏移与破碎带判定

```java
// geology/GeoStructure.java (续)

/**
 * 计算 (x,y,z) 处的断层垂直偏移量，并判定是否在破碎带内。
 *
 * 正断层：上盘下降 → 位于上盘的点的 effectiveY += displacement（被下移了）
 * 逆断层：上盘上升 → 位于上盘的点的 effectiveY -= displacement（被上移了）
 * 走滑断层：无垂直偏移，仅破碎带替换
 *
 * @return FaultResult 包含偏移量和破碎带岩性（或 null）
 */
public record FaultResult(float verticalOffset, RockClass brecciaRock) {
    public static final FaultResult NONE = new FaultResult(0, null);
    public boolean inDamageZone() { return brecciaRock != null; }
}

public static FaultResult computeFaultEffect(int x, int y, int z, long worldSeed) {

    List<Fault> localFaults = FaultGrid.getFaultsAt(x, z, worldSeed);

    for (Fault fault : localFaults) {
        // 1. 计算 (x,z) 到断层面的带符号距离（垂直断层走向）
        float cosS = (float)Math.cos(fault.strike());
        float sinS = (float)Math.sin(fault.strike());
        float signedDistance = -(x - fault.centerX()) * sinS + (z - fault.centerZ()) * cosS;

        // 2. 判定在断层面的上盘还是下盘
        boolean isHangingWall = signedDistance > 0;  // 上盘 = 断层面上方

        // 3. 破碎带判定（与断层面的水平距离在 zoneWidth/2 内）
        float horizontalDist = Math.abs(signedDistance);
        boolean inDamageZone = horizontalDist < fault.zoneWidth() / 2.0f;

        if (inDamageZone) {
            // 判定破碎带岩性
            RockClass breccia = computeBrecciaType(fault, horizontalDist, fault.zoneWidth());
            float offset = 0;
            // 即使破碎带内也应用位移
            if (fault.type() != FaultType.STRIKE_SLIP) {
                offset = isHangingWall ? fault.displacement() : 0;
                if (fault.type() == FaultType.REVERSE) offset = -offset;
            }
            return new FaultResult(offset, breccia);
        }

        // 4. 不在破碎带，但可能有垂直偏移（上下盘整体位移）
        if (fault.type() != FaultType.STRIKE_SLIP && isHangingWall) {
            float offset = fault.type() == FaultType.REVERSE
                ? -fault.displacement()
                : fault.displacement();
            return new FaultResult(offset, null);
        }
    }

    return FaultResult.NONE;
}

/**
 * 断层破碎带岩性：核部猫棱岩(碎裂岩) → 中部碎裂岩 → 边缘角砾岩
 *
 * 距断层面距离：
 *   0 - zoneWidth/6  → MYLONITE（核部，强研磨，硬度最高）
 *   zoneWidth/6 - zoneWidth/3 → CATACLASITE（中部，碎裂岩）
 *   zoneWidth/3 - zoneWidth/2 → FAULT_BRECCIA（边缘，角砾岩）
 */
private static RockClass computeBrecciaType(Fault fault, float dist, float halfWidth) {
    float ratio = dist / halfWidth;  // 0=核部, 1=边缘
    if (ratio < 0.33f) return RockClass.MYLONITE;
    if (ratio < 0.66f) return RockClass.CATACLASITE;
    return RockClass.FAULT_BRECCIA;
}
```

**视觉效果验证：**

```
正断层（断距 15 格，破碎带宽 3 格）：
  挖到断层一侧：同一深度突然从砂岩变成灰岩（你穿过了断层）
  在断层面上：挖到 3 格宽的碎裂岩带（FAULT_BRECCIA → CATACLASITE → MYLONITE）
```

### 4.4 Step 3c: 角度不整合叠加

```java
// geology/GeoUnconformity.java

/**
 * 角度不整合处理。
 *
 * 地质原理：
 *   下伏地层先沉积 → 褶皱变形 → 抬升剥蚀 → 上覆地层沉积。
 *   因此不整合面以下的地层经历了两次变形：(a) 造山褶皱 + (b) 沉积后的新构造运动。
 *   不整合面以上的地层只经历了一次变形 (b)。
 *
 * 实现：
 *   判定 (x,y,z) 在不整合面以上还是以下。
 *   如果在以下 → 额外叠加一个"古老褶皱"（独立于上层构造的褶皱）。
 */
public static float computeUnconformityFold(int x, int z, int y, int surfaceY,
                                            StructuralStyle style, long worldSeed) {
    if (!style.hasAngularUnconformity()) return 0;

    float unconformityY = surfaceY - style.unconformityDepth();

    // 在不整合面以上 → 正常褶皱（已在 foldOffset 中处理）
    if (y > unconformityY) return 0;

    // 在不整合面以下 → 叠加"古褶皱"
    // 古褶皱轴的走向可能与现代褶皱不同（模拟构造旋转）
    float oldStrike = style.foldAxisStrike() + (float)(Math.PI * 0.25);  // 旋转 45°
    float cosA = (float)Math.cos(oldStrike);
    float sinA = (float)Math.sin(oldStrike);
    float dist = x * cosA + z * sinA;
    float oldPhase = (float)(GeoNoise.seedHash(x / 200, z / 200, worldSeed + 0xABCD, 1) * Math.PI);

    float oldFold = style.subUnconformityFoldAmplitude()
        * (float)Math.sin(2 * Math.PI * (dist + oldPhase) / (style.foldWavelength1() * 1.5f));

    // 靠近不整合面逐渐过渡（10 格过渡带，避免突变面）
    float transitionDist = unconformityY - y;
    float fadeIn = Math.min(1.0f, transitionDist / 10.0f);

    return oldFold * fadeIn;
}
```

### 4.5 修改后的 computeRock

```java
// geology/GeoStrataReplacer.java (修改后)

public static BlockState computeRock(int x, int y, int z, CachedColumn cached) {
    if (cached.column.isEmpty()) {
        return ModGeoBlocks.BASALT_BLOCK.get().defaultBlockState();
    }

    // ── Phase 2 新增：构造样式变换 ──
    StructuralStyle style = cached.style;
    long worldSeed = cached.worldSeed;

    // 1. 褶皱偏移
    float foldOffset = GeoStructure.computeFoldOffset(x, z, style, worldSeed, cached.domain);

    // 2. 不整合面以下叠加古褶皱
    float unconformityFold = GeoUnconformity.computeUnconformityFold(
        x, z, y, cached.surfaceY, style, worldSeed);

    // 3. 有效表面高度（考虑褶皱）
    float effectiveSurfaceY = cached.surfaceY + foldOffset + unconformityFold;

    // 4. 如果 effectiveSurfaceY < cached.surfaceY - totalColumnThickness：
    //    超出最底部组 → 返回基底
    float totalColumnThickness = computeTotalThickness(cached.column, cached.columnSeed);
    if (y < effectiveSurfaceY - totalColumnThickness) {
        StratigraphicUnit basement = cached.column.get(cached.column.size() - 1);
        return ModGeoBlocks.getBlock(basement.primaryRock()).defaultBlockState();
    }

    // 5. 计算有效深度
    int effectiveDepth = (int)(effectiveSurfaceY - y);
    if (effectiveDepth < 0) return null;  // 抬升至地表以上

    // 6. 查找地层组
    StratigraphicUnit unit = cached.findUnitAtDepth(effectiveDepth);
    if (unit == null) {
        StratigraphicUnit basement = cached.column.get(cached.column.size() - 1);
        return ModGeoBlocks.getBlock(basement.primaryRock()).defaultBlockState();
    }

    // ── Phase 2 新增：断层破碎带 ──
    FaultResult faultEffect = GeoStructure.computeFaultEffect(x, y, z, worldSeed);
    if (faultEffect.inDamageZone()) {
        return ModGeoBlocks.getBlock(faultEffect.brecciaRock()).defaultBlockState();
    }

    // 7. 应用断层垂直偏移到深度计算
    effectiveDepth += (int)faultEffect.verticalOffset();
    if (effectiveDepth < 0) return null;
    unit = cached.findUnitAtDepth(effectiveDepth);  // 重新查找（偏移后可能跨越组界）
    if (unit == null) {
        StratigraphicUnit basement = cached.column.get(cached.column.size() - 1);
        return ModGeoBlocks.getBlock(basement.primaryRock()).defaultBlockState();
    }

    // 8. 岩相变化
    RockClass rock = pickFacies(unit, x, y, z, cached.columnSeed);
    return ModGeoBlocks.getBlock(rock).defaultBlockState();
}
```

---

## 五、缓存优化

### 5.1 问题诊断

Phase 1 中 `CachedColumn` 在 `applyStrata()` 内部按 16×16 数组创建，处理完即丢弃。每个区块需要：
- 1 次 `computeDomain()` 
- 1 次 `selectColumn()`
- 16×16 个 `CachedColumn` 构建（包括 `precomputeBoundaries`）

对于相邻区块，大部分列的计算结果可以复用——相邻 `(x,z)` 通常属于同一个构造省区，选择相同的序列。

### 5.2 区域级缓存

```java
// geology/ColumnCache.java (新增)

/**
 * 区域级列缓存。
 * 以 64×64 区域为缓存粒度，避免每个区块重复计算。
 * 使用确定性哈希，跨区块、跨存档完全一致。
 */
public final class ColumnCache {

    private static final int REGION_SIZE = 64;  // 缓存区域边长
    private static final int MAX_REGIONS = 64;  // 最大缓存区域数

    // key = regionKey(x,z), value = 该区域的列数据
    private static final Map<Long, RegionCache> cache = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, RegionCache> eldest) {
            return size() > MAX_REGIONS;
        }
    };

    /**
     * 获取 (x,z) 的 CachedColumn。
     * 如果所在区域已缓存，直接返回。否则构建整个区域并缓存。
     */
    public static CachedColumn get(int x, int z, long worldSeed,
                                   java.util.function.IntFunction<Integer> surfaceYProvider) {
        long regionKey = regionKey(x, z);
        RegionCache region = cache.get(regionKey);
        if (region == null) {
            region = buildRegion(x, z, worldSeed, surfaceYProvider);
            cache.put(regionKey, region);
        }
        return region.getColumn(x, z);
    }

    private static long regionKey(int x, int z) {
        int rx = Math.floorDiv(x, REGION_SIZE);
        int rz = Math.floorDiv(z, REGION_SIZE);
        return ((long)rx << 32) | (rz & 0xFFFFFFFFL);
    }

    private static RegionCache buildRegion(int x, int z, long worldSeed,
                                           java.util.function.IntFunction<Integer> surfaceYProvider) {
        int rx = Math.floorDiv(x, REGION_SIZE) * REGION_SIZE;
        int rz = Math.floorDiv(z, REGION_SIZE) * REGION_SIZE;

        // 该区域共用一个 TectonicDomain 和序列（假定 64 格内不变）
        int centerX = rx + REGION_SIZE / 2;
        int centerZ = rz + REGION_SIZE / 2;
        TectonicDomain domain = GeoTectonics.computeDomain(centerX, centerZ, worldSeed);
        List<StratigraphicUnit> column = GeoTectonics.selectColumn(centerX, centerZ, worldSeed, domain);
        StructuralStyle style = GeoTectonics.computeStyle(centerX, centerZ, worldSeed, domain);

        CachedColumn[] columns = new CachedColumn[REGION_SIZE * REGION_SIZE];
        for (int dx = 0; dx < REGION_SIZE; dx++) {
            for (int dz = 0; dz < REGION_SIZE; dz++) {
                int cx = rx + dx;
                int cz = rz + dz;
                int sy = surfaceYProvider.apply(cx * REGION_SIZE + cz);  // TODO: 使用实际的 surfaceY
                columns[dx * REGION_SIZE + dz] = new CachedColumn(sy, column, domain, style, worldSeed,
                    GeoNoise.seedHashLong(cx, cz, worldSeed + 314159));
            }
        }

        return new RegionCache(columns);
    }

    record RegionCache(CachedColumn[] columns) {
        CachedColumn getColumn(int x, int z) {
            int dx = Math.floorMod(x, REGION_SIZE);
            int dz = Math.floorMod(z, REGION_SIZE);
            return columns[dx * REGION_SIZE + dz];
        }
    }
}
```

### 5.3 CachedColumn 扩展

```java
// geology/CachedColumn.java (修改后)

class CachedColumn {
    final int surfaceY;
    final List<StratigraphicUnit> column;
    final TectonicDomain domain;
    final long columnSeed;
    final StructuralStyle style;     // Phase 2: 构造样式
    final long worldSeed;            // Phase 2: 世界种子（供褶皱/断层计算）
    final int[] unitDepthBoundaries;

    CachedColumn(int surfaceY, List<StratigraphicUnit> column, TectonicDomain domain,
                 StructuralStyle style, long worldSeed, long columnSeed) {
        this.surfaceY = surfaceY;
        this.column = column;
        this.domain = domain;
        this.style = style;
        this.worldSeed = worldSeed;
        this.columnSeed = columnSeed;
        this.unitDepthBoundaries = precomputeBoundaries(surfaceY, column);
    }

    // ... 其余不变
}
```

---

## 六、GeoTectonics 扩展

### 6.1 新增 computeStyle

```java
// geology/GeoTectonics.java (新增)

/**
 * 为 (x,z) 计算构造样式。
 * 由构造域 + 局部噪声共同决定褶皱/不整合参数。
 */
public static StructuralStyle computeStyle(int x, int z, long worldSeed, TectonicDomain domain) {
    // 基频噪声用于微调参数
    double varNoise = GeoNoise.perlinNoise(x * 0.01, z * 0.01, worldSeed + 5555);

    return switch (domain) {
        case SHIELD -> new StructuralStyle(
            5 + (float)(varNoise * 5),       // foldAmplitude 5-10
            300, 80, 15,                      // wavelengths
            (float)(GeoNoise.seedHash(x / 300, z / 300, worldSeed + 6666, 1) * Math.PI),  // axisStrike
            true,                              // hasAngularUnconformity
            15 + (float)(Math.abs(varNoise) * 20),  // unconformityDepth
            8 + (float)(Math.abs(varNoise) * 4)      // subUnconformityFold
        );
        case PLATFORM -> new StructuralStyle(
            2 + (float)(varNoise * 3),
            400, 100, 20,
            (float)(GeoNoise.seedHash(x / 400, z / 400, worldSeed + 6666, 1) * Math.PI),
            false, 0, 0
        );
        case OROGENIC_BELT -> new StructuralStyle(
            20 + (float)(Math.abs(varNoise) * 20),   // 20-40
            200, 60, 12,
            computeOrogenicStrike(x, z, worldSeed),   // 造山带走向由板块边界决定
            true,
            10 + (float)(Math.abs(varNoise) * 10),
            10 + (float)(Math.abs(varNoise) * 10)
        );
        case CONTINENTAL_RIFT -> new StructuralStyle(
            8 + (float)(Math.abs(varNoise) * 7),
            250, 70, 15,
            computeRiftStrike(x, z, worldSeed),
            false, 0, 0
        );
        case PASSIVE_MARGIN -> new StructuralStyle(
            3 + (float)(Math.abs(varNoise) * 5),
            350, 90, 18,
            computeMarginDip(x, z, worldSeed),   // 向海倾斜方向
            false, 0, 0
        );
        case VOLCANIC_ARC -> new StructuralStyle(
            10 + (float)(Math.abs(varNoise) * 10),
            200, 55, 12,
            computeOrogenicStrike(x, z, worldSeed),
            true,
            8 + (float)(Math.abs(varNoise) * 8),
            6 + (float)(Math.abs(varNoise) * 6)
        );
        case OCEANIC_BASIN -> new StructuralStyle(
            0 + (float)(Math.abs(varNoise) * 2),
            500, 120, 25,
            0,
            false, 0, 0
        );
    };
}

private static float computeOrogenicStrike(int x, int z, long worldSeed) {
    // 造山带走向：大致垂直于板块边界方向
    double noise = GeoNoise.perlinNoise(x * 0.002, z * 0.002, worldSeed + 7777);
    return (float)(noise * Math.PI);  // 0-180°
}

private static float computeRiftStrike(int x, int z, long worldSeed) {
    // 裂谷走向：大致平行于大陆边缘
    double noise = GeoNoise.perlinNoise(x * 0.003, z * 0.003, worldSeed + 8888);
    return (float)(noise * Math.PI);
}

private static float computeMarginDip(int x, int z, long worldSeed) {
    // 被动边缘倾斜方向：向海倾斜
    double noise = GeoNoise.perlinNoise(x * 0.004, z * 0.004, worldSeed + 9999);
    return (float)(noise * Math.PI);
}

/** 构造域边界衰减因子：在域边缘平滑过渡褶皱幅度 */
public static float domainBoundaryDecay(int x, int z, long worldSeed, TectonicDomain domain) {
    double boundary = GeoNoise.plateBoundaryNoise(x, z, worldSeed);
    return switch (domain) {
        case OROGENIC_BELT -> (float)Math.min(1.0, boundary / 0.55);
        case SHIELD -> (float)Math.min(1.0, (1.0 - boundary) / 0.70);
        case PLATFORM, PASSIVE_MARGIN, CONTINENTAL_RIFT, VOLCANIC_ARC -> 1.0f;
        case OCEANIC_BASIN -> (float)Math.max(0.0, (0.10 - boundary) / 0.10);
    };
}
```

---

## 七、不整合面标记

### 7.1 在现有序列中标记

修改 `StratigraphicColumns.java`，给特定组标记不整合面：

| 序列 | 不整合位置 | 类型 |
|------|-----------|------|
| PLATFORM_NORTH_CHINA | sinian_quartzite / basement_gneiss | NONCONFORMITY（沉积岩→变质基底） |
| PLATFORM_SOUTH_CHINA | silurian_shale / cambrian_basement | NONCONFORMITY |
| OROGENIC_A | schist_zone / gneiss_zone | ANGULAR（变质等级突变） |
| OROGENIC_B | meta_carbonate / basement_gneiss | NONCONFORMITY |
| RIFT_CONTINENTAL | rift_basalt_lower / pre_rift_basement | ANGULAR（裂谷前褶皱基底） |
| PASSIVE_MARGIN_CARBONATE | basal_sandstone / rift_basement | ANGULAR |

### 7.2 StratigraphicUnit 扩展后示例

```java
// 华北型序列（修改后）
new StratigraphicUnit("quaternary_loess",   SANDSTONE,  SILTSTONE, 0.2f,  15, 0.3f, AEOLIAN,        "第四纪黄土覆盖", false, NONE),
new StratigraphicUnit("permian_sandstone",  SANDSTONE,  SHALE,     0.3f, 120, 0.3f, FLUVIAL,        "二叠纪河流相",   false, NONE),
new StratigraphicUnit("carboniferous_coal", SHALE,      SANDSTONE, 0.2f, 150, 0.3f, DELTAIC,        "石炭纪三角洲",   false, NONE),
new StratigraphicUnit("ordovician_lst",     LIMESTONE,  DOLOMITE,  0.1f, 400, 0.4f, SHALLOW_MARINE, "奥陶纪浅海灰岩", false, NONE),
new StratigraphicUnit("cambrian_shale",     SHALE,      LIMESTONE, 0.1f, 300, 0.3f, DEEP_MARINE,    "寒武纪深海页岩", false, NONE),
new StratigraphicUnit("sinian_quartzite",   QUARTZITE,  SANDSTONE, 0.1f, 200, 0.2f, COASTAL,        "震旦纪滨岸石英砂岩", false, NONE),
new StratigraphicUnit("basement_gneiss",    GNEISS,     null,      0f,   999, 0.0f, BASEMENT,       "太古宙基底",     true,  NONCONFORMITY),
```

---

## 八、构造岩方块注册

### 8.1 修改 ModGeoBlocks 跳过逻辑

当前 `ModGeoBlocks` 跳过 `isPhase2Only()` 的构造岩。Phase 2 移除此跳过：

```java
// geology/ModGeoBlocks.java
// 修改：移除 Phase-1 的跳过逻辑

for (RockClass rock : RockClass.values()) {
    // Phase 2: 不再跳过构造岩
    // if (rock.isPhase2Only()) continue;  ← 删除这行

    String name = "geo_" + rock.getSerializedName();
    // ... 注册主方块 + stairs + slab + wall
}
```

### 8.2 新增注册清单

| RockClass | 注册名 | hardness | 外观 |
|-----------|--------|----------|------|
| FAULT_BRECCIA | `geo_fault_breccia` | 1.2 (SOFT) | 角砾纹理（灰色碎块） |
| CATACLASITE | `geo_cataclasite` | 2.0 (MEDIUM) | 碎裂纹理（细粒灰色） |
| MYLONITE | `geo_mylonite` | 3.0 (HARD) | 糜棱纹理（灰白条带） |

每个 4 变体（主方块 + stairs + slab + wall），共 12 个新方块。模型和前阶段一样：纯色占位 / 指向 stone。

---

## 九、applyStrata 改造

### 9.1 适应 StructuralStyle 的分区处理

Phase 1 中 `applyStrata` 遍历 16×16 列，每列独立计算 `CachedColumn`。
Phase 2 中同一区块内的列可能归属于相邻但褶皱方向不同的区域。

**方案：** 按构造样式分组处理。先扫描 16×16 列，将列按 `(domain, columnIdentity, style)` 分组，同组列共享缓存。

```java
// geology/GeoStrataReplacer.java (applyStrata 修改)

public static void applyStrata(LevelChunk chunk, long worldSeed) {
    int chunkStartX = chunk.getPos().getMinBlockX();
    int chunkStartZ = chunk.getPos().getMinBlockZ();

    // 为每个 (dx, dz) 预建 CachedColumn
    CachedColumn[] columns = new CachedColumn[256];

    for (int dx = 0; dx < 16; dx++) {
        for (int dz = 0; dz < 16; dz++) {
            int x = chunkStartX + dx;
            int z = chunkStartZ + dz;
            int surfaceY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, dx, dz);

            columns[dx * 16 + dz] = buildColumn(x, z, surfaceY, worldSeed);
        }
    }

    // 遍历 Y
    int rockMinY = chunk.getMinBuildHeight();
    for (int dx = 0; dx < 16; dx++) {
        for (int dz = 0; dz < 16; dz++) {
            int x = chunkStartX + dx;
            int z = chunkStartZ + dz;
            CachedColumn cached = columns[dx * 16 + dz];
            int surfaceY = cached.surfaceY;
            int soilBaseY = surfaceY - 4;

            for (int y = rockMinY; y < surfaceY; y++) {
                LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                if (section == null) continue;

                BlockState existing = section.getStates().get(dx, y & 15, dz);
                if (!isReplaceable(existing)) continue;

                // ── G-13 过渡层 ──
                if (y >= soilBaseY) {
                    if (y >= surfaceY - 2) continue;
                    BlockState transitionBlock = (y == surfaceY - 3)
                        ? ModBlocks.REGOLITH.get().defaultBlockState()
                        : ModBlocks.SHATTERED_BEDROCK.get().defaultBlockState();
                    section.getStates().set(dx, y & 15, dz, transitionBlock);
                    continue;
                }

                // ── Phase 2: 带构造样式的岩石计算 ──
                BlockState rock = computeRock(x, y, z, cached);
                if (rock != null) {
                    section.getStates().set(dx, y & 15, dz, rock);
                }
            }
        }
    }
}

/** 构建带构造样式的 CachedColumn */
public static CachedColumn buildColumn(int x, int z, int surfaceY, long worldSeed) {
    TectonicDomain domain = GeoTectonics.computeDomain(x, z, worldSeed);
    List<StratigraphicUnit> column = GeoTectonics.selectColumn(x, z, worldSeed, domain);
    StructuralStyle style = GeoTectonics.computeStyle(x, z, worldSeed, domain);
    long columnSeed = GeoNoise.seedHashLong(x, z, worldSeed + 314159);
    return new CachedColumn(surfaceY, column, domain, style, worldSeed, columnSeed);
}
```

---

## 十、事件与集成

### 10.1 GeoEventHandler 不变

Phase 2 不改变事件调用方式。`ChunkEvent.Load → applyStrata` 保持不变。

### 10.2 兼容性

| 场景 | 预期行为 |
|------|----------|
| **Phase 1 存档** | 加载后新生成区块有褶皱/断层；已生成区块保持不变（除非触发 ChunkEvent.Load 重新处理） |
| **相位边界** | 褶皱幅度用 `domainBoundaryDecay` 平滑过渡，无突变线 |
| **Ocean 区块** | `computeRock` 对空列返回 BASALT，不触发褶皱计算 |
| **地表特征** | `getSurfaceRockClass/getSurfaceRock` 不受褶皱影响（仍取最顶组），`BoulderFeature` 正常工作 |

---

## 十一、性能评估

### 11.1 计算增量

| 操作 | Phase 1 | Phase 2 | 增量 |
|------|---------|---------|------|
| `computeRock` | 3 步 | 5 步 | +67% 步骤 |
| 每列计算 | hash + perlin | hash + 3×sin + fault check | +40% |
| CachedColumn 构建 | 2 次 | 2 次（cache 命中则 0） | 负增长 |
| 分区块 | ~50,000 block/区 | ~50,000 block/区 | 不变 |

**每区块预计耗时：** Phase 1: ~8-10ms → Phase 2: ~12-16ms（仍在可接受范围内）

### 11.2 缓存收益

`ColumnCache` 区域级缓存将相邻区块的列构建从 O(16×16) 降为 O(1)（首次构建后缓存命中）。3 个相邻区块处理中仅第一个构建区域缓存。

---

## 十二、风险与缓解

| 风险 | 概率 | 影响 | 缓解 |
|------|------|------|------|
| 褶皱导致 `effectiveDepth` 为负 | 高 | 空指针 | `computeRock` 中 `if (effectiveDepth < 0) return null` 守卫 |
| 断层使 `findUnitAtDepth` 跨组 | 中 | 岩性突变（符合预期） | 非 bug，是 feature |
| 破碎带与褶皱叠加计算复杂 | 低 | 局部异常 | 计算的先后顺序（先褶皱→后断层）在地质学上也合理 |
| 不整合面过渡带过窄 | 低 | 视觉生硬 | 10 格 fadeIn 过渡，后续可调 |
| `Domain` 判定粒度粗导致 64 格内序列相同 | 低 | 地层单一 | `optionsFor` 已有区域变化，Phase 3 可加省内变化 |

---

## 十三、任务分解

| ID | 任务 | 文件 | 工时 |
|----|------|------|------|
| **P2-01** | 创建 `StructuralStyle` record | 新建 | 0.5h |
| **P2-02** | 创建 `GeoStructure.java`（褶皱 + 断层计算） | 新建 | 4h |
| **P2-03** | 创建 `FaultGrid.java`（断层空间哈希） | 新建 | 2h |
| **P2-04** | 创建 `GeoUnconformity.java`（不整合叠加） | 新建 | 1.5h |
| **P2-05** | 创建 `ColumnCache.java`（区域缓存） | 新建 | 2h |
| **P2-06** | 扩展 `CachedColumn`（新增字段） | 修改 | 0.5h |
| **P2-07** | 扩展 `GeoTectonics`（computeStyle + 褶皱轴/倾角） | 修改 | 2h |
| **P2-08** | 修改 `GeoStrataReplacer.computeRock`（集成构造样式） | 修改 | 3h |
| **P2-09** | 修改 `GeoStrataReplacer.applyStrata`（buildColumn 适配） | 修改 | 1h |
| **P2-10** | 扩展 `StratigraphicUnit`（不整合面字段） | 修改 | 0.5h |
| **P2-11** | 更新 `StratigraphicColumns`（标记不整合面） | 修改 | 0.5h |
| **P2-12** | 修改 `ModGeoBlocks`（移除构造岩跳过） | 修改 | 0.5h |
| **P2-13** | adapter/boulder feature 验证 | 测试 | 1h |
| **P2-14** | 生成 12 个新 blockstate/model JSON + lang | 资源 | 1h |

**总工时估算：20-25h**

---

## 十四、验收标准

- [ ] 在造山带地区（F3 查看 `TectonicDomain:OROGENIC_BELT`），同一高度上不同水平位置挖到不同岩石（褶皱判定生效）
- [ ] 在造山带从山顶向下挖，经历：顶组 → 中组 → 底组 → 基底（完整序列可见）
- [ ] 在造山带相邻几个区块内，偶尔遇到岩性突变（断层穿过），突变位置附近有 FAULT_BRECCIA / CATACLASITE / MYLONITE
- [ ] 在地台区（PLATFORM），岩层近乎水平，褶皱幅度小（< 5 格）
- [ ] 在 SHIELD 区挖掘，在较浅深度遇到变质基底（角度不整合，沉积盖层薄）
- [ ] 所有 3 种构造岩方块可正常放置、挖掘、合成 stairs/slab/wall
- [ ] F3 调试屏幕无持续报错
- [ ] 旧存档加载正常，新生成区块有构造样式
- [ ] 编译无警告

---

*文档版本：1.0 · 2026-10-19*