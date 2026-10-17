# Phase 1 技术规格：地层基底

> 版本：v0.2.0-geo  
> 目标：地下不再是 stone/deepslate 二分法，而是基于真实沉积序列的多层岩石  
> 依赖：无（Phase 1 是地质系统重做的起点）  
> 总工时估算：40-50h  
> 前置阅读：`GEOLOGY_REDESIGN.md` 第三、四、九章

---

## 一、本阶段边界

### 1.1 做什么

```
✅ 构造域-省区两级分区（噪声驱动）
✅ 8 种预定义 StratigraphicColumn，覆盖 4 种构造省区类型
✅ RockClass 枚举 + 方块映射（复用现有 16 种岩石 + 新增 2-4 种）
✅ 经 ChunkEvent.Load 后处理替换石头（架构与旧 StrataComputer 相同，逻辑替换）
✅ 初版倾角（区域倾斜，不做褶皱）
✅ 自动生成岩石的 slab/stairs/wall
✅ 清理旧 StrataComputer + rockvariants 旧体系
```

### 1.2 不做什么

```
❌ 褶皱/断层（Phase 2）
❌ 岩浆侵入体（Phase 3）
❌ 矿床生成（Phase 4）
❌ 风化剖面深度化（Phase 5）
❌ Mixin 注入生成阶段（性能优化延后到 Phase 2）
❌ 岩石纹理重绘（暂用纯色或简单纹理占位）
```

### 1.3 为什么保留后处理方案

旧系统的 `ChunkEvent.Load` 后处理方案在功能上是正确的——玩家永远看到的是被替换后的正确岩石。延迟到 Phase 2 改用 Mixin 注入的原因是：

1. **风险最小化：** 后处理方案已在生产环境运行验证
2. **Phase 1 改动已经很大：** 新数据模型 + 新地层算法 + 旧代码清理，叠加 Mixin 增加调试难度
3. **Phase 2 自然时机：** 褶皱需要访问密度函数的数据，届时换 Mixin 能拿到更多上下文

---

## 二、包结构变化

```
新增:
  geology/
    GeoTectonics.java             — 构造域/省区判定
    StratigraphicColumn.java      — 地层柱定义 + 查询
    GeologicalColumnCache.java    — 每 (x,z) 列的缓存
    RockClass.java                — 岩石学分类枚举
    GeoNoise.java                 — 噪声工具集
    GeoStrataReplacer.java        — 岩石+土壤替换（替代旧 StrataComputer）
    DepositionalEnvironment.java  — 沉积相枚举
    TectonicProvince.java         — 构造省区 record

保留（当前周期继续使用，Phase 2-5 逐步迁移）:
  world/
    CopperOreGeneration.java      — 铜矿生成（不改）
    NaturalMetalsGeneration.java  — 自然金属（不改）
    SkarnDeposit*.java            — 矽卡岩（不改）
    CassiteritePlacer*.java       — 砂锡矿（不改）
    ModDensityFunctions.java      — 密度函数（保留，供构造判定）
    OreDropCalculator.java        — 矿石掉落（不改）
    OreGrade.java                 — 品位系统（不改）
    GroundCover*.java             — 地表覆盖（不改）

待删除/重写:
  world/StrataComputer.java       → GeoStrataReplacer 替代
  blocks/rockvariants/**          → 自动生成系统替代
  world/ModWorldGenEvents.java    → 指向新类
```

---

## 三、数据模型

### 3.1 构造域与省区

```java
// geology/TectonicProvince.java

public enum TectonicDomain {
    SHIELD,             // 地盾：古老变质基底出露，近乎无沉积盖层
    PLATFORM,           // 地台：克拉通上的沉积盖层区
    OROGENIC_BELT,      // 造山带：板块碰撞带，变质+侵入+强烈变形
    CONTINENTAL_RIFT,   // 大陆裂谷：玄武岩+粗碎屑+正断层
    PASSIVE_MARGIN,     // 被动大陆边缘：浅海碳酸盐+碎屑楔
    VOLCANIC_ARC,       // 火山弧
    OCEANIC_BASIN       // 大洋盆地
}

public record TectonicProvince(
    TectonicDomain domain,     // 构造域类型
    long regionSeed,           // 省区种子（驱动地层选择和局部变化）
    int centerX, int centerZ   // 省区中心（用于计算边缘效应）
)
```

### 3.2 地层单位

```java
// geology/StratigraphicUnit.java

/**
 * 一个地层单位，对应地质学中的 "组"(Formation)。
 * 
 * 设计原则：
 *   - 一个组只对应一种主要 RockClass（同一组内可以有次要岩性夹层，由岩相变化函数处理）
 *   - thicknessReason 解释该组为什么是这个厚度（防止后期盲目调整）
 *   - 序列是自顶向下排列的（index 0 = 最年轻 = 最靠近地表）
 */
public record StratigraphicUnit(
    String name,                        // 如 "ordovician_limestone"
    RockClass primaryRock,              // 主要岩性
    RockClass secondaryRock,            // 次要岩性（夹层，可为 null）
    float secondaryProbability,         // 次要岩性出现的概率 (0-1)
    float meanThickness,                // 平均厚度（m，垂直）
    float thicknessVariation,           // 厚度变异系数 (0-1)，0=均匀, 1=±100%
    DepositionalEnvironment depoEnv,    // 沉积环境
    String thicknessReason              // 厚度地质依据注释
)

// geology/DepositionalEnvironment.java
public enum DepositionalEnvironment {
    // 陆相
    ALLUVIAL_FAN,       // 冲积扇：砾岩、砂岩
    FLUVIAL,            // 河流：砂岩、砾岩→泛滥平原页岩
    LACUSTRINE,         // 湖泊：页岩、粉砂岩、泥灰岩
    AEOLIAN,            // 风成：砂岩（大型交错层理）
    GLACIAL,            // 冰川：混杂堆积（冰碛岩）

    // 过渡相
    DELTAIC,            // 三角洲：砂岩→页岩互层，含煤线
    COASTAL,            // 滨岸：石英砂岩

    // 海相
    SHALLOW_MARINE,     // 浅海：灰岩、白云岩、砂岩（陆棚）
    DEEP_MARINE,        // 深海：页岩、燧石、浊积岩
    REEF,               // 礁：生物灰岩

    // 火山
    VOLCANIC,           // 火山：玄武岩、凝灰岩
    PYROCLASTIC,        // 火山碎屑：凝灰岩、集块岩

    // 特殊
    BASEMENT             // 基底：片麻岩、麻粒岩（最古老岩石，不属于沉积）
}
```

### 3.3 岩石分类

```java
// geology/RockClass.java

/**
 * 岩石学分类。
 * 不是 1:1 映射到方块——一个 RockClass 可以有多个纹理变体，
 * 但变体之间力学属性完全相同。
 */
public enum RockClass {
    // ── 沉积岩（碎屑岩）──
    BOULDER_CONGLOMERATE( "boulder_conglomerate",   RockCategory.SEDIMENTARY,  RockHardness.MEDIUM,   "fracture.rough"  ),
    CONGLOMERATE(          "conglomerate",           RockCategory.SEDIMENTARY,  RockHardness.MEDIUM,   "fracture.rough"  ),
    SANDSTONE(             "sandstone",              RockCategory.SEDIMENTARY,  RockHardness.SOFT,     "fracture.grainy" ),
    SILTSTONE(             "siltstone",              RockCategory.SEDIMENTARY,  RockHardness.SOFT,     "fracture.smooth" ),
    SHALE(                 "shale",                  RockCategory.SEDIMENTARY,  RockHardness.VERY_SOFT,"fracture.platy"  ),
    MUDSTONE(              "mudstone",               RockCategory.SEDIMENTARY,  RockHardness.SOFT,     "fracture.smooth" ),
    CLAYSTONE(             "claystone",              RockCategory.SEDIMENTARY,  RockHardness.VERY_SOFT,"fracture.smooth" ),

    // ── 沉积岩（化学/生物化学岩）──
    LIMESTONE(             "limestone",              RockCategory.CHEMICAL,     RockHardness.MEDIUM,   "fracture.conchoidal"),
    DOLOMITE(              "dolomite",               RockCategory.CHEMICAL,     RockHardness.HARD,     "fracture.conchoidal"),
    CHERT(                 "chert",                  RockCategory.CHEMICAL,     RockHardness.HARD,     "fracture.conchoidal"),
    CHALK(                 "chalk",                  RockCategory.CHEMICAL,     RockHardness.VERY_SOFT,"fracture.crumbly"),

    // ── 火成岩（侵入岩）──
    GRANITE(               "granite",                RockCategory.PLUTONIC,     RockHardness.HARD,     "fracture.rough"  ),
    GRANODIORITE(          "granodiorite",           RockCategory.PLUTONIC,     RockHardness.HARD,     "fracture.rough"  ),
    DIORITE(               "diorite",                RockCategory.PLUTONIC,     RockHardness.HARD,     "fracture.rough"  ),
    GABBRO(                "gabbro",                 RockCategory.PLUTONIC,     RockHardness.VERY_HARD,"fracture.rough"  ),
    PERIDOTITE(            "peridotite",             RockCategory.PLUTONIC,     RockHardness.VERY_HARD,"fracture.rough"  ),

    // ── 火成岩（喷出岩）──
    BASALT(                "basalt",                 RockCategory.VOLCANIC,     RockHardness.HARD,     "fracture.conchoidal"),
    ANDESITE(              "andesite",               RockCategory.VOLCANIC,     RockHardness.HARD,     "fracture.rough"  ),
    RHYOLITE(              "rhyolite",               RockCategory.VOLCANIC,     RockHardness.HARD,     "fracture.rough"  ),
    TUFF(                  "tuff",                   RockCategory.VOLCANIC,     RockHardness.SOFT,     "fracture.crumbly"),

    // ── 变质岩 — 低级 ──
    SLATE(                 "slate",                  RockCategory.METAMORPHIC,  RockHardness.HARD,     "fracture.platy"  ),
    PHYLLITE(              "phyllite",               RockCategory.METAMORPHIC,  RockHardness.HARD,     "fracture.platy"  ),
    SCHIST(                "schist",                 RockCategory.METAMORPHIC,  RockHardness.HARD,     "fracture.platy"  ),
    MARBLE(                "marble",                 RockCategory.METAMORPHIC,  RockHardness.MEDIUM,   "fracture.grainy" ),
    QUARTZITE(             "quartzite",              RockCategory.METAMORPHIC,  RockHardness.VERY_HARD,"fracture.conchoidal"),

    // ── 变质岩 — 高级 ──
    GNEISS(                "gneiss",                 RockCategory.METAMORPHIC,  RockHardness.VERY_HARD,"fracture.banded" ),
    AMPHIBOLITE(           "amphibolite",            RockCategory.METAMORPHIC,  RockHardness.VERY_HARD,"fracture.rough"  ),
    GRANULITE(             "granulite",              RockCategory.METAMORPHIC,  RockHardness.VERY_HARD,"fracture.grainy" ),

    // ── 特殊构造岩（Phase 2 启用）──
    FAULT_BRECCIA(         "fault_breccia",          RockCategory.SPECIAL,      RockHardness.SOFT,     "fracture.crumbly"),
    CATACLASITE(           "cataclasite",            RockCategory.SPECIAL,      RockHardness.MEDIUM,   "fracture.crumbly"),
    MYLONITE(              "mylonite",               RockCategory.SPECIAL,      RockHardness.HARD,     "fracture.banded" ),

    ;

    public enum RockCategory {
        SEDIMENTARY,     // 沉积岩
        CHEMICAL,        // 化学/生物化学沉积岩
        PLUTONIC,        // 深成岩
        VOLCANIC,        // 火山岩
        METAMORPHIC,     // 变质岩
        SPECIAL          // 构造岩/其他
    }

    public enum RockHardness {
        VERY_SOFT(0.8f, 1.0f),   // 页岩、黏土岩
        SOFT(1.2f, 1.5f),        // 砂岩、粉砂岩、泥岩、凝灰岩
        MEDIUM(2.0f, 2.5f),      // 石灰岩、砾岩、大理岩
        HARD(3.0f, 3.5f),        // 花岗岩、片岩、板岩、玄武岩
        VERY_HARD(4.0f, 5.0f);   // 辉长岩、石英岩、片麻岩

        public final float strength;
        public final float explosionResistance;
        RockHardness(float strength, float explosionResistance) {
            this.strength = strength;
            this.explosionResistance = explosionResistance;
        }
    }

    public final String serializedName;
    public final RockCategory category;
    public final RockHardness hardness;
    public final String fractureType;  // 断口类型（影响破碎产物外观）

    RockClass(String serializedName, RockCategory category, RockHardness hardness, String fractureType) {
        this.serializedName = serializedName;
        this.category = category;
        this.hardness = hardness;
        this.fractureType = fractureType;
    }
}
```

### 3.4 预定义地层序列

```java
// geology/StratigraphicColumns.java

/**
 * 预定义的地层柱。
 * 每个构造省区会随机选取一种（或根据种子确定性地选择）。
 * 
 * 设计依据参见 GEOLOGY_REDESIGN.md §4.2。
 */

public final class StratigraphicColumns {
    private StratigraphicColumns() {}

    // ============================================================
    // A组：地台型序列（克拉通/PLATFORM）—— 稳定沉积环境
    // ============================================================

    /** 华北型：浅海碳酸盐-细碎屑旋回 */
    public static final List<StratigraphicUnit> PLATFORM_NORTH_CHINA = List.of(
        // 自顶向下 = 从新到老
        new StratigraphicUnit("quaternary_loess",   SANDSTONE,    SILTSTONE, 0.2f,  15, 0.3f, DepositionalEnvironment.AEOLIAN,       "第四纪黄土覆盖"),
        new StratigraphicUnit("permian_sandstone",  SANDSTONE,    SHALE,     0.3f, 120, 0.3f, DepositionalEnvironment.FLUVIAL,       "二叠纪河流相：砂岩夹页岩"),
        new StratigraphicUnit("carboniferous_coal", SHALE,        SANDSTONE, 0.2f, 150, 0.3f, DepositionalEnvironment.DELTAIC,       "石炭纪三角洲：页岩夹煤层"),
        new StratigraphicUnit("ordovician_lst",     LIMESTONE,    DOLOMITE,  0.1f, 400, 0.4f, DepositionalEnvironment.SHALLOW_MARINE,"奥陶纪浅海灰岩"),
        new StratigraphicUnit("cambrian_shale",     SHALE,        LIMESTONE, 0.1f, 300, 0.3f, DepositionalEnvironment.DEEP_MARINE,    "寒武纪深海页岩"),
        new StratigraphicUnit("sinian_quartzite",   QUARTZITE,    SANDSTONE, 0.1f, 200, 0.2f, DepositionalEnvironment.COASTAL,        "震旦纪滨岸石英砂岩"),
        new StratigraphicUnit("basement_gneiss",    GNEISS,       null,      0f,   999, 0.0f, DepositionalEnvironment.BASEMENT,       "太古宙基底：片麻岩")
    );

    /** 华南型：被动边缘——巨厚碳酸盐 + 生物礁 */
    public static final List<StratigraphicUnit> PLATFORM_SOUTH_CHINA = List.of(
        new StratigraphicUnit("quaternary_cover",   SANDSTONE,    null,      0f,    10, 0.2f, DepositionalEnvironment.FLUVIAL,       "第四纪河流砂砾"),
        new StratigraphicUnit("triassic_lst",       LIMESTONE,    DOLOMITE,  0.1f, 600, 0.5f, DepositionalEnvironment.REEF,           "三叠纪礁灰岩（巨厚）"),
        new StratigraphicUnit("permian_coal_lst",   SHALE,        LIMESTONE, 0.2f, 200, 0.3f, DepositionalEnvironment.DELTAIC,        "二叠纪含煤页岩与灰岩互层"),
        new StratigraphicUnit("devonian_lst",       LIMESTONE,    SHALE,     0.1f, 350, 0.3f, DepositionalEnvironment.SHALLOW_MARINE,"泥盆纪浅海灰岩"),
        new StratigraphicUnit("silurian_shale",     SHALE,        SILTSTONE, 0.2f, 200, 0.3f, DepositionalEnvironment.DEEP_MARINE,    "志留纪深海页岩"),
        new StratigraphicUnit("cambrian_basement",  SLATE,        PHYLLITE,  0.1f, 400, 0.2f, DepositionalEnvironment.BASEMENT,       "寒武纪浅变质基底")
    );

    // ============================================================
    // B组：造山带型序列（OROGENIC_BELT）
    // ============================================================

    /** 造山带序列A：浅部变质 + 深部侵入 */
    public static final List<StratigraphicUnit> OROGENIC_A = List.of(
        new StratigraphicUnit("colluvium",           CONGLOMERATE, null,      0f,     5, 0.5f, DepositionalEnvironment.ALLUVIAL_FAN,  "崩积物"),
        new StratigraphicUnit("slate_phyllite_zone", SLATE,        PHYLLITE,  0.3f, 200, 0.3f, DepositionalEnvironment.BASEMENT,       "低级变质带：板岩-千枚岩"),
        new StratigraphicUnit("schist_zone",         SCHIST,       QUARTZITE, 0.1f, 250, 0.3f, DepositionalEnvironment.BASEMENT,       "中级变质带：片岩"),
        new StratigraphicUnit("gneiss_zone",         GNEISS,       AMPHIBOLITE,0.1f,300, 0.2f, DepositionalEnvironment.BASEMENT,       "高级变质带：片麻岩"),
        new StratigraphicUnit("granulite_basement",  GRANULITE,    null,      0f,   999, 0.0f, DepositionalEnvironment.BASEMENT,       "麻粒岩基底")
    );

    /** 造山带序列B：弧后-前陆盆地 → 造山变形 */
    public static final List<StratigraphicUnit> OROGENIC_B = List.of(
        new StratigraphicUnit("molasse_conglom",     CONGLOMERATE, SANDSTONE, 0.2f, 100, 0.4f, DepositionalEnvironment.ALLUVIAL_FAN,  "磨拉石砾岩"),
        new StratigraphicUnit("molasse_sandstone",   SANDSTONE,    SHALE,     0.2f, 150, 0.3f, DepositionalEnvironment.FLUVIAL,       "磨拉石砂岩"),
        new StratigraphicUnit("flysch_shale",        SHALE,        SILTSTONE, 0.3f, 300, 0.3f, DepositionalEnvironment.DEEP_MARINE,    "复理石页岩"),
        new StratigraphicUnit("meta_carbonate",      MARBLE,       SCHIST,    0.1f, 200, 0.3f, DepositionalEnvironment.BASEMENT,       "变质碳酸盐（大理岩+片岩）"),
        new StratigraphicUnit("basement_gneiss",     GNEISS,       GRANITE,   0.1f, 999, 0.0f, DepositionalEnvironment.BASEMENT,       "结晶基底")
    );

    // ============================================================
    // C组：大陆裂谷型序列（CONTINENTAL_RIFT）
    // ============================================================

    /** 裂谷序列：基性火山岩 + 湖相沉积 */
    public static final List<StratigraphicUnit> RIFT_CONTINENTAL = List.of(
        new StratigraphicUnit("lacustrine_silt",     SILTSTONE,    SHALE,     0.3f,  80, 0.3f, DepositionalEnvironment.LACUSTRINE,     "湖相粉砂岩"),
        new StratigraphicUnit("rift_basalt_upper",   BASALT,       TUFF,      0.1f, 100, 0.4f, DepositionalEnvironment.VOLCANIC,       "裂谷玄武岩（上）"),
        new StratigraphicUnit("rift_conglomerate",   CONGLOMERATE, SANDSTONE, 0.2f, 120, 0.3f, DepositionalEnvironment.ALLUVIAL_FAN,  "裂谷边缘冲积扇砾岩"),
        new StratigraphicUnit("rift_basalt_lower",   BASALT,       null,      0f,   150, 0.3f, DepositionalEnvironment.VOLCANIC,       "裂谷玄武岩（下）"),
        new StratigraphicUnit("pre_rift_basement",   GRANITE,      GNEISS,    0.1f, 999, 0.0f, DepositionalEnvironment.BASEMENT,       "前裂谷基底")
    );

    // ============================================================
    // D组：被动大陆边缘型序列（PASSIVE_MARGIN）
    // ============================================================

    /** 被动边缘序列：碳酸盐台地 + 碎屑楔 */
    public static final List<StratigraphicUnit> PASSIVE_MARGIN_CARBONATE = List.of(
        new StratigraphicUnit("shelf_sand",           SANDSTONE,    null,       0f,   30, 0.3f, DepositionalEnvironment.COASTAL,        "陆棚砂"),
        new StratigraphicUnit("platform_lst",         LIMESTONE,    DOLOMITE,   0.1f, 500, 0.5f, DepositionalEnvironment.REEF,           "台地灰岩（厚层）"),
        new StratigraphicUnit("basal_sandstone",      SANDSTONE,    CONGLOMERATE,0.1f,150, 0.3f, DepositionalEnvironment.COASTAL,        "基底砂岩（裂后热沉降）"),
        new StratigraphicUnit("rift_basement",        GNEISS,       GRANITE,    0.1f, 999, 0.0f, DepositionalEnvironment.BASEMENT,       "裂谷期基底")
    );

    // ============================================================
    // 选取表
    // ============================================================

    /** 返回指定构造域类型的所有可选地层序列 */
    public static List<List<StratigraphicUnit>> optionsFor(TectonicDomain domain) {
        return switch (domain) {
            case PLATFORM       -> List.of(PLATFORM_NORTH_CHINA, PLATFORM_SOUTH_CHINA);
            case SHIELD         -> List.of(PLATFORM_NORTH_CHINA);  // 地盾用薄的地台序列
            case OROGENIC_BELT  -> List.of(OROGENIC_A, OROGENIC_B);
            case CONTINENTAL_RIFT->List.of(RIFT_CONTINENTAL);
            case PASSIVE_MARGIN -> List.of(PASSIVE_MARGIN_CARBONATE);
            case VOLCANIC_ARC   -> List.of(OROGENIC_A);  // 弧区暂用造山序列
            case OCEANIC_BASIN  -> List.of();             // 海洋：全为玄武岩（特殊处理）
        };
    }
}
```

**设计说明：** Phase 1 只定义 8 种序列。每个序列 5-7 个组。后续 Phase 可以不断扩充序列库，已有世界不受影响（因为序列由种子确定性选择）。

---

## 四、算法设计

### 4.1 四步查询管线

```
输入：(x, y, z) 世界坐标
──────────────────────────────────────────
Step 1: 构造域判定
   tectonicNoise(x, z, worldSeed)
   → TectonicDomain (PLATFORM / OROGENIC_BELT / ...)
   → 查询对应的序列列表

Step 2: 序列选择
   hash(regionX, regionZ, worldSeed)
   → 从序列列表中确定性选取一个 StratigraphicColumn

Step 3: 地层单位定位
   自顶向下累加各组厚度，找到 (x,y,z) 所属的 StratigraphicUnit
   → primaryRock / secondaryRock

Step 4: 岩相变化
   在组内用中频噪声判定 primaryRock vs secondaryRock
   → RockClass
   → BlockState
```

### 4.2 Step 1: 构造域判定

利用现有的 `ModDensityFunctions` 板块模型：

```java
// geology/GeoTectonics.java

public class GeoTectonics {

    private static final int TECTONIC_REGION_SCALE = 1024;  // 构造域特征尺度
    private static final int PROVINCE_SCALE = 256;          // 省区尺度

    /**
     * 判定 (x,z) 所属的构造域。
     * 使用双层判定：
     *   1. continentality = 大陆性（已有密度函数）
     *   2. plateBoundary = 板块边界强度（|plate_a - plate_b|）
     */
    public static TectonicDomain computeDomain(int x, int z, long worldSeed) {
        double conti = continentalityNoise(x, z, worldSeed);
        double boundary = plateBoundaryNoise(x, z, worldSeed);

        if (boundary > 0.55) {
            // 强板块边界 → 造山带
            return TectonicDomain.OROGENIC_BELT;
        }
        if (conti > 0.30) {
            // 大陆内部
            if (conti > 0.65) {
                // 大陆核心 → 地盾 vs 地台（用年龄噪声区分）
                return isShield(x, z, worldSeed) 
                    ? TectonicDomain.SHIELD 
                    : TectonicDomain.PLATFORM;
            }
            // 近海大陆 → 裂谷或被动边缘
            return boundary > 0.30 && continentalityNoise(x, z, worldSeed + 999) > 0.5
                ? TectonicDomain.CONTINENTAL_RIFT
                : TectonicDomain.PASSIVE_MARGIN;
        }
        if (conti > -0.10) {
            // 边缘海 → 火山弧
            return TectonicDomain.VOLCANIC_ARC;
        }
        // 大洋
        return TectonicDomain.OCEANIC_BASIN;
    }

    /** 判定是否为古老地盾 */
    private static boolean isShield(int x, int z, long seed) {
        // 低频噪声 > 阈值 → 地盾（古老克拉通核心）
        return GeoNoise.seedHash(x, z, seed + 777, TECTONIC_REGION_SCALE * 4) > 0.5;
    }

    // ... 噪声函数见 §4.5
}
```

### 4.3 Step 2: 序列选取

```java
// geology/GeoTectonics.java (续)

/** 为 (x,z) 确定性选取地层序列 */
public static List<StratigraphicUnit> selectColumn(
        int x, int z, long worldSeed, TectonicDomain domain) {
    
    var options = StratigraphicColumns.optionsFor(domain);
    if (options.isEmpty()) return List.of();  // 大洋

    // 以 PROVINCE_SCALE 分区，用 hash 确定性选择
    int px = Math.floorDiv(x, PROVINCE_SCALE);
    int pz = Math.floorDiv(z, PROVINCE_SCALE);
    long hash = GeoNoise.seedHashLong(px, pz, worldSeed + 42);

    int index = (int)(Math.abs(hash) % options.size());
    return options.get(index);
}
```

### 4.4 Step 3 + 4: 地层定位 + 岩相变化

```java
// geology/GeoStrataReplacer.java

/**
 * 给定 (x, y, z)，返回该位置的岩石方块。
 * 替代旧 StrataComputer.computeRock()。
 */
public static BlockState computeRock(
        int x, int y, int z,
        int surfaceY,
        List<StratigraphicUnit> column,
        long provinceSeed) {

    if (column.isEmpty()) return ModBlocks.BASALT.get().defaultBlockState();

    // Step 1: 计算有效深度（Phase 1: 水平地层，有效深度 = surface - y）
    int effectiveDepth = surfaceY - y;
    if (effectiveDepth < 0) return null;  // 在地表以上，不处理

    // Step 2: 自顶向下查找所属组
    StratigraphicUnit unit = findUnitAtDepth(effectiveDepth, column, x, z, provinceSeed);
    if (unit == null) {
        // 超出序列范围 → 返回基底
        StratigraphicUnit last = column.get(column.size() - 1);
        return getBlockForRockClass(last.primaryRock());
    }

    // Step 3: 岩相变化判定
    RockClass rock = pickFacies(unit, x, y, z, provinceSeed);

    return getBlockForRockClass(rock);
}

/** 考虑厚度变异的组查找 */
private static StratigraphicUnit findUnitAtDepth(
        int depth, List<StratigraphicUnit> column,
        int x, int z, long seed) {

    int accumulated = 0;
    int unitIndex = 0;
    for (StratigraphicUnit unit : column) {
        int actualThickness = computeActualThickness(unit, x, z, seed + unitIndex * 31);
        accumulated += actualThickness;
        if (depth < accumulated) {
            return unit;
        }
        unitIndex++;
    }
    return null;  // 超出所有组，返回基底
}

/** 根据噪声计算组的实际厚度（带变异） */
private static int computeActualThickness(StratigraphicUnit unit, int x, int z, long seed) {
    float base = unit.meanThickness();
    float variation = unit.thicknessVariation();
    if (variation <= 0) return Math.round(base);

    // 低频噪声驱动厚度变化
    double noise = GeoNoise.perlinNoise(x * 0.02, z * 0.02, seed);  // 很低的频率
    float factor = 1.0f + (float)noise * variation;
    return Math.max(1, Math.round(base * factor));
}

/** 岩相变化：判定用 primary 还是 secondary */
private static RockClass pickFacies(StratigraphicUnit unit, int x, int y, int z, long seed) {
    if (unit.secondaryRock() == null || unit.secondaryProbability() <= 0) {
        return unit.primaryRock();
    }
    double noise = GeoNoise.perlinNoise(x * 0.15, z * 0.15, seed + 911);
    // noise: [-1, 1] → probability mapped to upper tail
    return noise > (1.0 - unit.secondaryProbability() * 2.0)
        ? unit.secondaryRock()
        : unit.primaryRock();
}
```

### 4.5 噪声函数

```java
// geology/GeoNoise.java

/**
 * 地质系统专用噪声工具。
 * 不使用 Minecraft 的 DensityFunction API（那是生成阶段的工具），
 * 使用独立的纯数学噪声实现，确保后处理阶段可计算。
 */
public final class GeoNoise {
    private GeoNoise() {}

    // ====== 确定性哈希（离散事件判定）======

    /** 返回 [-1, 1] 的确定性值 */
    public static double seedHash(int x, int z, long seed, int scale) {
        int ix = Math.floorDiv(x, scale);
        int iz = Math.floorDiv(z, scale);
        long h = mix64(ix * 0x9E3779B97F4A7C15L + iz * 0xC6A4A7935BD1E995L + seed);
        return (double)(h & 0xFFFFFFFFL) / (double)0x7FFFFFFFL - 1.0;
    }

    /** 返回确定性 long 值 */
    public static long seedHashLong(int x, int z, long seed) {
        return mix64(x * 0x9E3779B97F4A7C15L + z * 0xC6A4A7935BD1E995L + seed);
    }

    // ====== 平滑噪声（用于过渡带）======

    /** 
     * 基于值噪声+平滑插值的伪 Perlin 噪声。
     * scale=4 为高频岩相变化，scale=256 为省区过渡。
     */
    public static double perlinNoise(double x, double z, long seed) {
        int ix = (int)Math.floor(x);
        int iz = (int)Math.floor(z);
        double fx = x - ix;
        double fz = z - iz;

        // 平滑曲线
        fx = fx * fx * (3.0 - 2.0 * fx);
        fz = fz * fz * (3.0 - 2.0 * fz);

        double v00 = hashUnit(ix, iz, seed);
        double v10 = hashUnit(ix + 1, iz, seed);
        double v01 = hashUnit(ix, iz + 1, seed);
        double v11 = hashUnit(ix + 1, iz + 1, seed);

        // 双线性插值
        return (v00 * (1.0 - fx) + v10 * fx) * (1.0 - fz)
             + (v01 * (1.0 - fx) + v11 * fx) * fz;
    }

    // ====== 内部 ======

    private static long mix64(long x) {
        x = (x ^ (x >>> 30)) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        x = (x ^ (x >>> 31));
        return x;
    }

    private static double hashUnit(int x, int z, long seed) {
        long h = mix64(x * 0x9E3779B97F4A7C15L + z * 0xC6A4A7935BD1E995L + seed);
        return (double)(h & 0xFFFFFFFFL) / (double)0x7FFFFFFFL - 1.0;  // [-1, 1]
    }

    // ====== 特定噪声 ======

    /** 大陆性噪声（复用密度函数逻辑，但纯噪声实现） */
    public static double continentalityNoise(int x, int z, long worldSeed) {
        // 使用大尺度 perlin 模拟 continentality
        double c1 = perlinNoise(x * 0.001, z * 0.001, worldSeed);
        double c2 = perlinNoise(x * 0.003, z * 0.003, worldSeed + 111);
        double c3 = perlinNoise(x * 0.007, z * 0.007, worldSeed + 222);
        return c1 * 0.6 + c2 * 0.3 + c3 * 0.1;
    }

    /** 板块边界强度 */
    public static double plateBoundaryNoise(int x, int z, long worldSeed) {
        double a = perlinNoise(x * 0.0005, z * 0.0005, worldSeed + 333);
        double b = perlinNoise(x * 0.0005, z * 0.0005 + 1000, worldSeed + 444);
        return Math.abs(a - b);  // [0, 2] → normalize 后类似 [0, 1]
    }
}
```

---

## 五、方块注册

### 5.1 新方块注册体系

与旧系统不同，岩石不再分散继承不同的 Block 子类。统一基类：

```java
// blocks/geology/GeoRockBlock.java

/**
 * 地质岩石方块基类。
 * 所有岩石共用此类，通过 RockClass 参数化属性。
 * 不需要为每种岩石创建新类。
 */
public class GeoRockBlock extends Block {
    private final RockClass rockClass;

    public GeoRockBlock(RockClass rockClass) {
        super(Block.Properties.of()
            .mapColor(rockClass.getMapColor())
            .strength(rockClass.hardness.strength, rockClass.hardness.explosionResistance)
            .sound(rockClass.getSoundType())
            .requiresCorrectToolForDrops());
        this.rockClass = rockClass;
    }

    public RockClass getRockClass() {
        return rockClass;
    }
}
```

### 5.2 自动批量注册

```java
// core/registration/ModBlocks.java 新增部分

// 不再手动逐个注册岩石方块。
// 为 RockClass 中的每个枚举值自动生成方块 + 变体。

public static final Map<RockClass, RegistryObject<Block>> GEO_ROCKS = new LinkedHashMap<>();
public static final Map<RockClass, RegistryObject<Block>> GEO_ROCK_STAIRS = new LinkedHashMap<>();
public static final Map<RockClass, RegistryObject<Block>> GEO_ROCK_SLABS = new LinkedHashMap<>();
public static final Map<RockClass, RegistryObject<Block>> GEO_ROCK_WALLS = new LinkedHashMap<>();

static {
    for (RockClass rock : RockClass.values()) {
        // 跳过 Phase 2 才用的构造岩
        if (rock.fractureType.equals("fracture.crumbly")) continue;

        String name = rock.serializedName;

        // 主方块
        RegistryObject<Block> block = BLOCKS.register(name, 
            () -> new GeoRockBlock(rock));
        GEO_ROCKS.put(rock, block);

        // 楼梯
        RegistryObject<Block> stair = BLOCKS.register(name + "_stairs",
            () -> new StairBlock(() -> block.get().defaultBlockState(),
                Block.Properties.copy(block.get())));
        GEO_ROCK_STAIRS.put(rock, stair);

        // 台阶
        RegistryObject<Block> slab = BLOCKS.register(name + "_slab",
            () -> new SlabBlock(Block.Properties.copy(block.get())));
        GEO_ROCK_SLABS.put(rock, slab);

        // 墙
        RegistryObject<Block> wall = BLOCKS.register(name + "_wall",
            () -> new WallBlock(Block.Properties.copy(block.get())));
        GEO_ROCK_WALLS.put(rock, wall);
    }
}
```

**影响：** 20+ 种岩石 × 4 种变体 → 删除 `blocks/rockvariants/` 下的 48 个手动类文件。

### 5.3 迁移旧方块

旧 16 种岩石需要迁移到新体系。保留旧的注册名（防止已有存档损坏），但底层改用 GeoRockBlock：

```
旧注册名                  → 映射到 RockClass
─────────────────────────────────────────────
shale_block               → SHALE
sandstone_block           → SANDSTONE
limestone_block           → LIMESTONE
polished_limestone_block  → 保留（装饰方块，非地质生成）
marble_block              → MARBLE
quartzite_block           → QUARTZITE
gabbro_block              → GABBRO
quartz_vein_block         → 保留（特殊矿床方块，非地质生成）
sericitized_rock_block    → 保留（热液蚀变，非地质生成）
chlorite_rock_block       → 保留（热液蚀变）
conglomerate_block        → CONGLOMERATE
siltstone_block           → SILTSTONE
mudstone_block            → MUDSTONE
dolomite_block            → DOLOMITE
slate_block               → SLATE
```

**策略：** 暂不做硬迁移。新旧方块并行存在。地层替换逻辑使用新方块。旧方块保留但 `StrataComputer` 停止调用后它们不再在地层中生成（仅在采矿/合成中可用）。

---

## 六、后处理替换流程

### 6.1 新入口

```java
// geology/GeoStrataReplacer.java

/**
 * 替代旧 StrataComputer.applyRockStrata()。
 * 在 ChunkEvent.Load 中调用。
 */
public static void applyStrata(ChunkAccess chunk, long worldSeed) {
    int chunkStartX = chunk.getPos().getMinBlockX();
    int chunkStartZ = chunk.getPos().getMinBlockZ();

    // 预计算列的缓存
    CachedColumn[] columns = new CachedColumn[256];  // 16×16

    for (int dx = 0; dx < 16; dx++) {
        for (int dz = 0; dz < 16; dz++) {
            int x = chunkStartX + dx;
            int z = chunkStartZ + dz;

            int surfaceY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            if (surfaceY < -60) continue;  // 太浅，跳过

            // ---- 预计算这一列的地质数据 ----
            TectonicDomain domain = GeoTectonics.computeDomain(x, z, worldSeed);
            List<StratigraphicUnit> column = GeoTectonics.selectColumn(x, z, worldSeed, domain);
            CachedColumn cached = new CachedColumn(surfaceY, column, domain);
            columns[dx * 16 + dz] = cached;

            // ---- 遍历 Y ----
            int rockMaxY = surfaceY - 1;  // 地表以下都算
            int rockMinY = chunk.getMinBuildHeight();

            for (int y = rockMinY; y <= rockMaxY; y++) {
                LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                if (section == null) continue;

                BlockState existing = section.getStates().get(dx, y & 15, dz);
                if (!isReplaceable(existing)) continue;

                // 土壤层处理（保留现有 SoilBlock 系统）
                if (y >= surfaceY - 4) {
                    // 走风化/土壤替换（§八）
                    continue;
                }

                BlockState rock = computeRock(x, y, z, cached);
                if (rock != null) {
                    section.getStates().set(dx, y & 15, dz, rock);
                }
            }
        }
    }
}

private static boolean isReplaceable(BlockState state) {
    return state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)
        || state.is(Blocks.TUFF) || state.is(Blocks.GRANITE)
        || state.is(Blocks.DIORITE) || state.is(Blocks.ANDESITE);
    // 同时替换原版的石头变种，因为它们也是地质上不合理的
}

public static BlockState computeRock(int x, int y, int z, CachedColumn cached) {
    if (cached.column.isEmpty()) {
        return ModBlocks.BASALT.get().defaultBlockState();  // 大洋地壳
    }

    int effectiveDepth = cached.surfaceY - y;
    StratigraphicUnit unit = findUnit(effectiveDepth, cached);
    if (unit == null) {
        // 超出序列 → 返回基底组
        StratigraphicUnit basement = cached.column.get(cached.column.size() - 1);
        return getBlock(basement.primaryRock());
    }

    RockClass rock = pickFacies(unit, x, y, z, cached.columnSeed());
    return getBlock(rock);
}
```

### 6.2 缓存结构

```java
// geology/CachedColumn.java

/**
 * 单个 (x,z) 列的地质元数据缓存。
 * 在区块处理时创建，处理完销毁。不跨区块持久化。
 */
class CachedColumn {
    final int surfaceY;
    final List<StratigraphicUnit> column;
    final TectonicDomain domain;
    final long columnSeed;

    // 预计算的组厚度（考虑局部噪声变异）
    final int[] unitDepthBoundaries;  // unitDepthBoundaries[i] = 第 i 组的底界深度

    CachedColumn(int surfaceY, List<StratigraphicUnit> column, TectonicDomain domain) {
        this.surfaceY = surfaceY;
        this.column = column;
        this.domain = domain;
        this.columnSeed = 0;  // TODO: 从世界种子计算

        this.unitDepthBoundaries = precomputeBoundaries(surfaceY, column);
    }

    private static int[] precomputeBoundaries(int surfaceY, List<StratigraphicUnit> column) {
        int[] boundaries = new int[column.size()];
        int accumulated = surfaceY;
        for (int i = 0; i < column.size(); i++) {
            StratigraphicUnit unit = column.get(i);
            accumulated -= (int) unit.meanThickness();  // 简化：暂不引入噪声变异
            boundaries[i] = Math.max(-64, accumulated);
        }
        return boundaries;
    }
}
```

---

## 七、现有代码清理

### 7.1 删除清单

| 文件 | 原因 |
|------|------|
| `world/StrataComputer.java` | 被 `GeoStrataReplacer` 替代 |
| `blocks/rockvariants/**` (48 个文件) | 自动生成替代 |
| `blocks/BoulderBlock.java` 相关的地层引用 | 保留 BoulderBlock 本身，删除对 StrataComputer 的引用 |
| `blocks/RegolithBlock.java` 相关 | 保留方块定义，逻辑迁移到新系统或保留 |
| `blocks/SoilBlock.java` + `SoilType.java` 相关 | 土壤系统暂保留，但入口从 StrataComputer 改为 GeoStrataReplacer |
| `blocks/SurfaceCobblestoneBlock.java` 相关 | 保留方块 |

### 7.2 修改清单

| 文件 | 改动 |
|------|------|
| `world/ModWorldGenEvents.java` | 调用入口从 `StrataComputer.applyRockStrata` → `GeoStrataReplacer.applyStrata` |
| `core/registration/ModBlocks.java` | 新增 GeoRockBlock 注册；保留旧方块注册但在文档标记为 deprecated |
| `resources/META-INF/mods.toml` 或 build.gradle | 无版本号变化 |
| 语言文件 (zh_cn.json / en_us.json) | 新增所有 RockClass 的本地化名称 |

---

## 八、地表处理（保留 + 改进）

### 8.1 土壤层策略

Phase 1 中土壤层暂时保留 `SoilBlock` + `SoilType` 体系，但入口简化：

```
地表 (surfaceY)
   ├── 1格: 草方块变体（SoilBlock.grassBlock(soilType)）
   ├── 1-4格: 裸土（SoilBlock.bareBlock(soilType)）—— 深度由气候+坡度决定
   └── 过渡带: 风化壳（Regolith）或直接过渡到基岩
```

保留旧 `SoilType` 枚举（8种土纲 + 生物群系映射），暂不做改动。

### 8.2 地表岩石特征

保留 `SurfaceRockFeature`、`BoulderFeature`、`SurfaceStrataFeature`。

这些特征需要查询当前位置的基岩类型。改为从 `GeoStrataReplacer` 查询。

```java
// SurfaceRockFeature.java 改动
// 旧: BlockState surfaceRock = StrataComputer.computeRock(x, surfaceY-1, z, ...)
// 新: TectonicDomain domain = GeoTectonics.computeDomain(x, z, seed);
//     List<StratigraphicUnit> col = GeoTectonics.selectColumn(x, z, seed, domain);
//     BlockState surfaceRock = GeoStrataReplacer.computeRock(x, surfaceY-1, z, 
//         new CachedColumn(surfaceY, col, domain));
```

---

## 九、纹理需求

Phase 1 最小纹理集：每个 RockClass 只需要一张 `_stone` 纹理。

```
assets/forgeborneodyssey/textures/block/geology/
  ├── sandstone.png           (黄褐色，细粒)
  ├── siltstone.png           (浅灰褐色，更细粒)
  ├── shale.png               (深灰色，层理可见)
  ├── mudstone.png            (灰色，块状)
  ├── conglomerate.png        (杂色，圆形砾石)
  ├── limestone.png           (浅灰白，微晶)
  ├── dolomite.png            (浅褐灰，砂糖状)
  ├── granite.png             (粉灰白，等粒，暗色矿物斑点)
  ├── gabbro.png              (暗绿灰色，粗粒)
  ├── basalt.png              (深黑色，细粒，气孔可见)
  ├── slate.png               (暗灰，具劈理)
  ├── schist.png              (银灰色，可见片理)
  ├── marble.png              (白色，糖粒状)
  ├── quartzite.png           (浅灰白，玻璃光泽)
  ├── gneiss.png              (深浅条带交替)
  └── phyllite.png            (暗灰绿，丝绢光泽)
```

**简化策略：** Phase 1 先全部使用 16×16 纯色方块占位，颜色从 `MapColor` 自动派生。纹理留到 Phase 2-3 再绘制。

---

## 十、任务拆分

### P0（必须完成，约 25h）

| ID | 任务 | 估时 | 输出 |
|----|------|------|------|
| **G-01** | 创建 `geology/` 包 + `RockClass` 枚举 + `DepositionalEnvironment` 枚举 | 2h | 可编译的枚举类 |
| **G-02** | 实现 `GeoNoise` 噪声工具（seedHash, perlinNoise, continentalityNoise, plateBoundaryNoise） | 3h | 单元测试验证噪声统计性质 |
| **G-03** | 实现 `TectonicProvince` + `GeoTectonics`（构造域/省区判定） | 4h | 可输出世界内任意坐标的构造域 |
| **G-04** | 定义 8 种 `StratigraphicColumns` + `StratigraphicUnit` | 3h | 地质序列数据文件 |
| **G-05** | 实现 `GeoRockBlock` + 自动批量注册（方块 + stairs/slab/wall） | 3h | 启动游戏可看到所有新岩石方块 |
| **G-06** | 实现 `CachedColumn` + `GeoStrataReplacer.computeRock()` | 4h | 核心算法：给定 (x,y,z) 返回岩石 |
| **G-07** | 实现 `GeoStrataReplacer.applyStrata()` 后处理入口 | 3h | 替换石头 |
| **G-08** | 修改 `ModWorldGenEvents` 指向新入口 | 1h | 验证：不同区域挖出不同岩石 |
| **G-09** | **启动游戏验证** | 2h | 世界生成无崩溃，岩石替换正确 |

### P1（改进体验，约 15h）

| ID | 任务 | 估时 | 输出 |
|----|------|------|------|
| **G-10** | 岩石方块模型生成（blockstate + model JSON 自动生成） | 3h | 方块在物品栏和世界中正常渲染 |
| **G-11** | 所有 RockClass 的本地化名称（zh_cn + en_us） | 1h | 鼠标悬停显示"石灰岩""Sandstone" |
| **G-12** | 岩相变化（Facies Variation）—— 组内的 primary↔secondary 切换 | 2h | 同一地层中偶尔看到次要岩性夹层 |
| **G-13** | 土壤层与基岩的过渡（用 RegolithBlock 作为缓冲层） | 2h | 挖 2-3 格后从土壤过渡到基岩 |
| **G-14** | SurfaceRockFeature 适配新系统 | 2h | 地表散落石块与地下岩性一致 |
| **G-15** | 清理旧 rockvariants 代码 | 3h | 删除 48 个旧变体文件 |
| **G-16** | StrataComputer 标记为 @Deprecated，保留但不再调用 | 2h | 降级为参考代码 |

### P2（可选优化，约 8h）

| ID | 任务 | 估时 | 输出 |
|----|------|------|------|
| **G-17** | 单元测试：所有构造域判定覆盖 | 2h | 回归安全网 |
| **G-18** | 单元测试：8 种序列的厚度总和合理性 | 1h | |
| **G-19** | 性能 profiling：单区块处理时间 < 50ms | 2h | |
| **G-20** | 厚度变异的噪声驱动（目前用固定 meanThickness） | 2h | 地层边界不再笔直 |
| **G-21** | 构造域过渡带平滑（domain 边缘不突变） | 1h | |

---

## 十一、验收标准

- [ ] 在平原生物群系地下挖掘，看到多层不同颜色/纹理的岩石，而非 uniform stone
- [ ] 在山地/造山带地区地下岩石与平原不同（造山带多变质岩，平原多沉积岩）
- [ ] 所有岩石方块有正确的硬度、颜色、声音
- [ ] F3 调试屏幕无持续报错
- [ ] 旧存档可加载（地表以下 stone/deepslate 会被新岩石替换）
- [ ] 土壤层正常生成（草方块→土壤→风化岩→基岩过渡流畅）
- [ ] Surface/Boulder 特征仍然正常工作

---

*文档版本：1.0 · 2026-10-19*