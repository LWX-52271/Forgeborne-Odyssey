# 地质系统重做规划

> 目标：从零重建真实地质模拟系统  
> 当前代码库将作为设计参照，但架构上完全推倒  
> 每条设计决策标注地质学和 Minecraft 实现依据

---

## 目录

- [一、设计哲学](#一设计哲学)
- [二、全局架构](#二全局架构)
- [三、构造框架层 —— 板块与大地构造](#三构造框架层----板块与大地构造)
- [四、地层序列层 —— 岩石成因与分布](#四地层序列层----岩石成因与分布)
- [五、构造样式层 —— 褶皱·断层·不整合](#五构造样式层----褶皱断层不整合)
- [六、岩浆与变质层 —— 深部地质过程](#六岩浆与变质层----深部地质过程)
- [七、成矿系统层 —— 矿床成因](#七成矿系统层----矿床成因)
- [八、风化与地表层 —— 从基岩到土壤](#八风化与地表层----从基岩到土壤)
- [九、世界生成集成方案](#九世界生成集成方案)
- [十、开发阶段划分](#十开发阶段划分)
- [十一、技术风险与决策](#十一技术风险与决策)

---

## 一、设计哲学

### 1.1 核心原则

| 原则 | 说明 |
|------|------|
| **地质过程驱动，不是图案填充** | 岩石出现在那里是因为地质过程把它放在了那里，不是因为 biome → rock_type 的查表 |
| **省区 > 噪声** | 大尺度用省区定义框架，噪声只负责小尺度的局部变异 |
| **成因关联** | 岩石-矿物-矿床有成因链，玩家可以用地质知识推测矿藏位置 |
| **纵向优先** | 先做地层柱的纵向变化（挖下去看到不同岩石），再做横向变化 |
| **可计算性** | 所有公式必须在 O(1) 或 O(log n) 内完成，禁止遍历 |

### 1.2 "真实"的边界

Minecraft 的世界生成是块状的、有限噪声分辨率的、实时计算的。以下我们追求真实，以下我们承认局限：

| 追求真实 | 承认局限 |
|----------|----------|
| 岩石类型分布反映板块构造 | 不做真实大陆漂移模拟（那是 4D 问题） |
| 矿床成因与围岩相关 | 不做热液流体运移的物理模拟 |
| 地层有倾角和褶皱 | 倾角分辨率受限于 1m 方块 |
| 风化剖面反映气候 | 不做百万年时间尺度的侵蚀 |

---

## 二、全局架构

### 2.1 分层架构

```
7  地表层 SURFACE       土壤、风化壳、崩积层、冲积层、地表散落物
────────────────────────────────────────────────────────
6  成矿层 ORE            岩浆热液矿床 / 沉积矿床 / 变质矿床 / 表生矿床
────────────────────────────────────────────────────────
5  岩浆-变质层 IGNEOMETA  侵入体、火山岩、接触变质晕、区域变质带
────────────────────────────────────────────────────────
4  构造样式层 STRUCTURE   褶皱轴面 · 断层位移 · 不整合面 · 节理组
────────────────────────────────────────────────────────
3  地层序列层 STRATA      各时代地层单位：组(Formation) → 段(Member) → 层(Bed)
────────────────────────────────────────────────────────
2  构造框架层 TECTONIC    板块省区类型 · 造山带 · 克拉通 · 裂谷 · 俯冲带
────────────────────────────────────────────────────────
1  基底 BASEMENT          地壳类型（陆壳/洋壳/过渡壳）
```

**计算流程：**

```
输入：(x, y, z) 世界坐标
  ↓
Layer 1-2:   从世界种子确定 (x,z) 所在的构造省区和板块类型 [O(log n)]
  ↓
Layer 3:     查省区对应的地层总柱 [O(1)]
             → 判定 (x,y,z) 属于哪个组(Formation)
  ↓
Layer 4:     应用构造样式（褶皱位移、断层偏移、倾角旋转）[O(1)]
             → 计算构造校正后的等效深度
  ↓
Layer 5:     岩浆-变质叠加（侵入体穿透、变质改造）[O(1)]
  ↓
Layer 6:     矿床条件判定 [O(1)]
  ↓
Layer 7:     地表风化覆盖 [O(1)]
  ↓
输出：BlockState
```

### 2.2 关键数据结构

```java
// ====== 构造省区（世界级，每个省区数百到数千格宽） ======
record TectonicProvince(
    ProvinceType type,          // CRATON / OROGENIC_BELT / RIFT / FOREARC / BACKARC / PASSIVE_MARGIN / BASIN
    float age,                  // 主要构造活动年龄 Ga（10亿年），0.0=现代, 3.8=最古老
    float crustalThickness,     // 地壳厚度 km（25-75）
    long seed                   // 省区种子
)

// ====== 地层单位（省区级，定义该区域有什么岩石） ======
record StratigraphicUnit(
    String name,                // 组名，如 "taishan_formation"
    RockClass dominantLithology,// 主要岩性
    float thickness,            // 平均厚度（m，垂直）
    DepositionalEnvironment env,// 沉积环境
    float ageTop,               // 顶界年龄 Ga
    float ageBase,              // 底界年龄 Ga
    boolean isMetamorphosed,    // 是否已变质
    MetamorphicGrade metaGrade  // 变质等级
)

// ====== 岩性 ======
enum RockClass {
    // 沉积岩
    CONGLOMERATE, SANDSTONE, SILTSTONE, SHALE, MUDSTONE,
    LIMESTONE, DOLOMITE, CHERT, EVAPORITE, COAL,
    // 火成岩 - 侵入
    GRANITE, GRANODIORITE, DIORITE, GABBRO, PERIDOTITE,
    // 火成岩 - 喷出
    BASALT, ANDESITE, RHYOLITE, TUFF,
    // 变质岩
    SLATE, PHYLLITE, SCHIST, GNEISS, MARBLE, QUARTZITE,
    AMPHIBOLITE, GRANULITE, ECLOGITE, SERPENTINITE
}

// ====== 构造样式（层内局部变化） ======
record StructuralStyle(
    float dipAngle,         // 倾角 0°-90°
    float dipDirection,     // 倾向 0°-360°
    float foldAmplitude,    // 褶皱幅度（m）
    float foldWavelength,   // 褶皱波长（m）
    FoldType foldType       // ANTICLINE / SYNCLINE / MONOCLINE / NONE
)

// ====== 侵入体 ======
record IgneousIntrusion(
    IntrusionType type,     // PLUTON / BATHOLITH / DIKE / SILL / LACCOLITH
    RockClass composition,  // 岩性
    BlockPos center,        // 侵入中心
    float radiusX, float radiusZ,  // 水平半轴
    float topY, float bottomY,     // 垂直范围
    long seed
)
```

---

## 三、构造框架层 —— 板块与大地构造

### 3.1 地质依据

地球岩石圈的分布不是随机的。真正的岩石分布由以下大地构造单元决定：

| 构造单元 | 特征岩石组合 | 地壳厚度 | 变形程度 |
|----------|-------------|----------|----------|
| **克拉通** | 厚层沉积岩（砂岩-页岩-灰岩旋回），基底为片麻岩/花岗岩 | 35-45 km | 极弱，近乎水平 |
| **造山带** | 变质岩 + 花岗岩侵入体 + 褶皱断裂 | 50-75 km | 极强 |
| **裂谷** | 玄武岩 + 粗碎屑岩（砾岩-砂岩）+ 湖相沉积 | 20-30 km | 中等，正断层发育 |
| **被动大陆边缘** | 浅海碳酸盐岩 + 碎屑岩楔状体 | 15-35 km | 弱，向海倾斜 |
| **前陆盆地** | 巨厚陆源碎屑（磨拉石建造），含煤线 | 30-40 km | 弱-中等 |
| **弧前盆地** | 火山碎屑 + 浊积岩 | 20-30 km | 弱 |
| **弧后盆地** | 火山岩 + 海相沉积 + 热水沉积 | 20-30 km | 中等 |

### 3.2 实现方案：两级分区

```
第一级：构造域 (Tectonic Domain)  — 覆盖整张世界地图，约 2000-8000 格宽
  定义世界的"骨架"，使用大尺度低频噪声

第二级：构造省区 (Tectonic Province)  — 域内细分，约 200-800 格宽
  定义具体的构造类型和地层序列
```

#### 构造域定义

```java
enum TectonicDomain {
    SHIELD,             // 地盾 — 古老克拉通核心，前寒武纪变质基底出露
    PLATFORM,           // 地台 — 克拉通上的沉积盖层区
    OROGENIC_BELT,      // 造山带 — 板块碰撞带
    CONTINENTAL_RIFT,   // 大陆裂谷
    VOLCANIC_ARC,       // 火山弧（岛弧或陆缘弧）
    OCEANIC_BASIN,      // 大洋盆地
    PASSIVE_MARGIN      // 被动大陆边缘
}
```

#### 构造域的空间生成

基于已有的 `ModDensityFunctions` 中的板块构造模型扩写：

```
1. tectonic_plate_a / tectonic_plate_b  
   → 两个独立的大尺度噪声，模拟两块"板块"的空间分布

2. plate_boundary = |plate_a - plate_b|  
   → 板块边界 = 造山带位置
   → plate_a > plate_b：陆壳在板块A侧
   → plate_a < plate_b：陆壳在板块B侧

3. continentality signal  
   → 用 continentality 和 shelf 密度函数定义大陆内部→边缘→海洋的过渡
   → 大陆内部 = 克拉通/地台
   → 大陆边缘 = 被动边缘
   → 大洋 = 大洋盆地
   → 弧区 = 板块边界附近的大洋侧

4. 分类决策树：
   if |plate_a - plate_b| < 阈值:
       → OROGENIC_BELT（造山带）
   elif continentality > 0.6:
       → 古老 SHIELD  vs 年轻 PLATFORM（由额外噪声决定）
   elif continentality > 0.2:
       → PASSIVE_MARGIN
   elif plate_a + plate_b > 0 AND continentality < 0:
       → VOLCANIC_ARC
   else:
       → OCEANIC_BASIN

   特殊处理：
   - CONTINENTAL_RIFT：在大陆内部随机出现（低频噪声阈值触发）
```

### 3.3 两层棋盘格方案（备选，更可控）

如果噪声方案不够可控，可以采用**固定格子**方案：

```
将世界划分为 4096×4096 的宏块
每块定义一个 TectonicProvince
相邻宏块之间的边界关系定义构造样式（碰撞带/转换边界/离散边界）

默认世界约 3000 万 × 3000 万格
→ 约 7324×7324 个宏块
→ 用种子驱动的 Hash 生成，不需要存储
```

**选择：优先用噪声方案（已有基础），宏块方案作备选。**

---

## 四、地层序列层 —— 岩石成因与分布

### 4.1 地质依据：地层柱

真实的地层不是"底中顶"三层。一个典型的地台沉积序列可能是：

```
真实地层柱示例（华北地台）：
───────────────────────────────
第四系        0-100m    黄土、冲积物
奥陶系        500-800m   石灰岩、白云岩（浅海碳酸盐台地）
寒武系        600-1200m  页岩→鲕粒灰岩→竹叶状灰岩（海进序列）
震旦系        300-600m   石英砂岩→页岩→灰岩（滨岸→浅海）
青白口系      200-400m   砂岩、页岩
太古宇        基底      片麻岩、麻粒岩（变质基底）
───────────────────────────────
```

**关键特征：**
- 每个组(Formation)是一个独立的岩石单元，有明确的厚度范围
- 组与组之间有岩性界面（Lithological Boundary）
- 海洋环境变化形成海进-海退旋回：砂岩（近岸）→ 页岩（远岸）→ 灰岩（清澈浅海）

### 4.2 每个省区的地层总柱

为每个构造省区类型预定义 4-8 种可选的地层序列（从数据库随机选一种）：

```java
// 克拉通地台型序列 示例
StratigraphicColumn cratonPlatform_1 = List.of(
    new StratigraphicUnit("quaternary_cover",     SAND_GRAVEL,    20),
    new StratigraphicUnit("permian_sandstone",    SANDSTONE,     150),
    new StratigraphicUnit("carboniferous_coal",   SHALE_COAL,    200),
    new StratigraphicUnit("ordovician_limestone", LIMESTONE,     600),
    new StratigraphicUnit("cambrian_shale",       SHALE,         400),
    new StratigraphicUnit("sinian_quartzite",     QUARTZ_SANDSTONE, 300),
    new StratigraphicUnit("basement_gneiss",      GNEISS,        999)      // 基底，延伸到 Y=-64 以下
);

// 造山带型序列 示例
StratigraphicColumn orogenic_1 = List.of(
    new StratigraphicUnit("quaternary_colluvium", COLLUVIUM,     10),
    new StratigraphicUnit("orogenic_granite",     GRANITE,       800),
    new StratigraphicUnit("meta_sediment_schist", SCHIST,        400),
    new StratigraphicUnit("orthogneiss",          GNEISS,        600),
    new StratigraphicUnit("basement_granulite",   GRANULITE,     999)
);

// 裂谷型序列 示例
StratigraphicColumn rift_1 = List.of(
    new StratigraphicUnit("lacustrine_sediment",  SILTSTONE_SHALE, 100),
    new StratigraphicUnit("rift_basalt",          BASALT,         300),
    new StratigraphicUnit("rift_conglomerate",    CONGLOMERATE,   200),
    new StratigraphicUnit("pre_rift_basement",    GRANITE,        999)
);
```

### 4.3 岩性推断算法

对于给定的世界坐标 (x, y, z)：

```
1. 确定 (x,z) 所在的 TectonicProvince
2. 查 Province → StratigraphicColumn
3. 对 StratigraphicColumn 应用构造校正（见第五章）
4. 在校正后的深度上，查找属于哪个 StratigraphicUnit
5. 返回该 Unit 的 RockClass
6. 对 RockClass 做局部岩相变化：同一 Unit 内可以有次要岩性夹层
```

### 4.4 岩相变化（Facies Variation）

即使在一个组(Formation)内部，岩性也不是均一的。例如一个砂岩组内可能有页岩夹层：

```java
// 在组内对 (x,z) 做中频噪声，产生岩相变化
// 主岩性占 ~80%，次要岩性占 ~20%
BlockState computeFacies(RockClass main, int x, int y, int z, long seed) {
    float faciesNoise = perlinNoise(x * 0.1, z * 0.1, seed);
    
    if (faciesNoise > 0.8) {
        // 夹层：灰岩组中夹页岩薄层，或砂岩组中夹砾岩透镜体
        return getSecondaryRock(main, faciesNoise, seed);
    }
    return getPrimaryRock(main);
}
```

### 4.5 岩石与方块映射

每个 RockClass 映射到一个或多个 BlockState：

| RockClass | 方块 | 颜色 | 硬度 | 工具 |
|-----------|------|------|------|------|
| SANDSTONE | `sandstone_v1` | 黄褐 #C4A45A | 1.5 | 镐 |
| SHALE | `shale_v1` | 暗灰 #4A4A4A | 1.0 | 镐 |
| LIMESTONE | `limestone_v1` | 浅灰 #D4C8B4 | 1.8 | 镐 |
| GRANITE | `granite_v1` | 粉灰 #C49A8C | 3.0 | 镐 |
| GABBRO | `gabbro_v1` | 暗绿灰 #3A3A40 | 3.5 | 镐 |
| SCHIST | `schist_v1` | 银灰带片理 | 2.0 | 镐 |
| GNEISS | `gneiss_v1` | 条带状深浅交替 | 3.0 | 镐 |
| BASALT | `basalt_v1` | 深黑 #1A1A1E | 3.2 | 镐 |
| MARBLE | `marble_v1` | 白色糖粒状 | 2.0 | 镐 |
| QUARTZITE | `quartzite_v1` | 白色玻璃状 | 4.0 | 镐 |

**每种岩石可以保留一些变体（纯净/含杂质/节理发育），反映在纹理差异上。**

---

## 五、构造样式层 —— 褶皱·断层·不整合

### 5.1 地质依据

沉积岩原本是水平堆积的（原始水平定律）。我们今天看到的倾斜、弯曲、断裂的岩层，是后期构造运动的结果。

### 5.2 倾角系统

倾角是地层层面与水平面的夹角。这是地质学最基本的几何元素。

```
倾角 = dipAngle（0°-90°）
倾向 = dipDirection（0°-360°）

倾角由以下因素决定：
- 构造省区类型：克拉通倾角 <5°，造山带倾角可达 30°-70°
- 与褶皱轴的距离：靠近褶皱轴面处倾角最大
- 断层带附近：倾角可局部突变
```

#### 给 (x,y,z) 计算构造校正后的等效地层深度

```
原始地层深度 = surfaceY - y  （假设地层水平）

构造校正步骤：
1. 计算 (x,z) 在区域倾斜面下的等效深度
   effectiveDepth = y / cos(dipAngle) - x * sin(dipDirection) * tan(dipAngle) - z * cos(dipDirection) * tan(dipAngle)

2. 简化为：在世界生成过程中，给每个 (x,z) 一个垂直偏移
   verticalOffset = f_noise(x, z) * foldAmplitude
   effectiveSurfaceY = surfaceY + verticalOffset
   
   这样在 anticline 顶部（偏移向上），挖相同深度看到更老的地层（更下层的地层单位被抬升了）
   在 syncline 底部（偏移向下），挖相同深度看到更新的地层
```

### 5.3 褶皱实现

```java
// 正弦褶皱模型
float computeFoldOffset(int x, int z, StructuralStyle style) {
    // 计算 (x,z) 相对于褶皱轴的距离
    float distToAxis = distanceToFoldAxis(x, z, style);
    
    // 正弦褶皱
    return style.foldAmplitude() 
        * (float) Math.sin(distToAxis / style.foldWavelength() * 2 * Math.PI);
}

// 复杂褶皱：多个波长的叠加
float computeFoldOffset(int x, int z) {
    float offset = 0;
    offset += 30.0f * sin(dist / 200.0f);   // 大褶皱，波长200格，幅度30格
    offset += 10.0f * sin(dist / 60.0f);     // 中褶皱
    offset += 3.0f * sin(dist / 15.0f);      // 小褶皱
    return offset;
}
```

**视觉效果：在造山带挖矿，岩层弯曲起伏，同一高度上不同位置看到不同的岩石。**

### 5.4 断层实现

断层是岩石沿破裂面发生位移的地质构造。

```java
enum FaultType {
    NORMAL,      // 正断层（拉张，上盘下降）
    REVERSE,     // 逆断层（挤压，上盘上升）
    STRIKE_SLIP  // 走滑断层（水平错动）
}

record Fault(
    FaultType type,
    float strike,       // 走向 0°-360°
    float dipDirection, // 倾角方向
    float dipAngle,     // 倾角
    float displacement, // 断距（m）
    float zoneWidth     // 断层破碎带宽度（m）
)
```

**实现：**
- 断层面是一个在 (x,z) 空间中的平面
- 断层面两侧，地层柱被整体垂直偏移 `displacement`
- 断层破碎带：断层面附近 ±zoneWidth/2 范围内，方块替换为断层角砾(faultBreccia)或碎裂岩(cataclasite)

**视觉效果：你在挖矿时，突然从砂岩变成了石灰岩——你刚刚穿过了一个断层。**

### 5.5 不整合面

不整合代表地层记录中的时间间断。上下两套地层之间有明显的岩性突变和时间缺失。

```
平行不整合：上下地层平行，但岩性突变
角度不整合：下伏地层倾斜，上覆地层水平
```

**实现：** 不整合面作为一个特殊的 StylisticBoundary，在 StratigraphicColumn 中标出。穿越此面时，无论局部倾斜如何，上下地层都会有一个清楚的界面。

---

## 六、岩浆与变质层

### 6.1 侵入体

#### 地质依据

花岗岩基（Batholith）、岩株（Stock）、岩脉（Dike）、岩床（Sill）是常见的侵入体形态。

#### 实现方案

侵入体独立于地层柱，作为"叠加"存在：

```java
// 侵入体生成算法（世界生成时预处理）
// 在指定构造省区内，以低频噪声确定侵入体中心
// 以椭球体或分形体构建侵入体形状

花岗岩基：
- 仅出现在造山带和大陆弧
- 形态：巨大的不规则椭球体 (X半径: 200-800格, Z半径: 200-800格, Y: 地表-基岩)
- 内部可再分带（中心相/过渡相/边缘相，矿物粒度不同）

玄武岩岩脉（Dike）：
- 在裂谷区常见，造山区也可见
- 形态：近垂直的板状体，宽 1-5 格，高可达 100 格
- 切穿所有地层（不管构造样式）

岩床（Sill）：
- 在沉积盆地区域
- 沿层理面水平或近水平侵入
```

### 6.2 接触变质晕

侵入体周围，围岩受热发生接触变质：

```
侵入体中心
│
├─ 高温带（距接触面 0-5格）：角岩(hornfels) — 致密、玻璃质
├─ 中温带（距接触面 5-15格）：斑点板岩(spottedSlate) — 可见热变质斑点
└─ 外围（距接触面 15-30格）：轻微重结晶 — 原岩颜色变暗
```

**关键：** 接触变质晕的计算在 Layer 5（岩浆-变质层），它会 override Layer 3-4 的岩性。

### 6.3 区域变质

在造山带核部，大规模的区域变质形成变质带：

```
低级变质带（绿片岩相）：  板岩(slate)、千枚岩(phyllite)
中级变质带（角闪岩相）：  片岩(schist)、角闪岩(amphibolite)
高级变质带（麻粒岩相）：  片麻岩(gneiss)、麻粒岩(granulite)
```

**实现：** 在造山带省区内，根据褶皱轴距离和深度计算变质等级。靠近造山核心、深度越深，变质等级越高。

---

## 七、成矿系统层

### 7.1 地质依据

矿床不是随机散布的，而是特定地质过程的产物。

### 7.2 矿床成因分类

| 成因类型 | 主要矿种 | 产出地质环境 | 空间形态 |
|----------|----------|-------------|----------|
| **斑岩铜矿** | Cu, Mo, Au | 大陆弧、岛弧的中酸性斑岩体顶部 | 筒状, 直径 50-300格 |
| **矽卡岩** | Fe, Cu, W, Sn, Pb-Zn | 中酸性侵入体与碳酸盐岩接触带 | 透镜状, 5-20格厚, 20-100格长 |
| **VMS** | Cu, Zn, Pb, Ag, Au | 海相火山岩（弧后盆地/大洋中脊） | 层状或透镜状 |
| **SEDEX** | Pb, Zn, Ag | 大陆裂谷或被动边缘盆地 | 层状, 薄但广 |
| **BIF** | Fe | 前寒武纪克拉通盆地 | 条带状, 大面积薄层 |
| **砂矿** | Sn, Au, 宝石 | 河流/滨海沉积物 | 透镜状, 近地表 |
| **蒸发岩** | 盐, 石膏 | 干旱盆地 | 层状, 厚度不等 |
| **红土型** | Fe, Al, Ni | 热带风化壳 | 不规则盖层 |
| **石英脉型** | Au, W, Sn | 造山带、花岗岩体内外 | 脉状, 窄而长 |
| **层控铜矿** | Cu, Co | 沉积盆地中的还原层位 | 层控, 大面积 |

### 7.3 矿床判定算法

核心思路：矿床不是用"feature"随机撒，而是在地层和构造确定后，用条件判定是否存在矿床。

```java
// 对于每种矿床类型，定义其"判定函数"
// 生成的每一步检查：这块岩石满足这种矿床的所有地质前提条件吗？

boolean canFormPorphyryCopper(int x, int y, int z, TectonicProvince prov, RockClass rock) {
    return prov.type() in [VOLCANIC_ARC, OROGENIC_BELT]
        && rock in [GRANITE, GRANODIORITE, DIORITE]
        && y > surfaceY - 500  // 斑岩体在浅部
        && hasNearbyFault(x, z, prov);  // 断裂提供流体通道
}

boolean canFormSkarn(int x, int y, int z, RockClass rock, RockClass adjacentRock) {
    return isIntrusion(rock)  // 一侧是侵入岩
        && isCarbonate(adjacentRock)  // 另一侧是碳酸盐岩
        && distanceToContact(x, y, z) < 20;  // 在接触带附近
}

boolean canFormBIF(int x, int y, int z, TectonicProvince prov, RockClass rock) {
    return prov.type() in [SHIELD, PLATFORM]
        && prov.age() > 2.5  // 前寒武纪（>25亿年）
        && rock in [CHERT, BANDED_IRON];
}
```

### 7.4 品位判定

已有 `OreGrade` 系统保留，但品位分布与矿床类型挂钩：

- 斑岩铜矿：低品位大储量（Cu 0.4-1.0%）
- 矽卡岩（富矿）：高品位小储量（Cu 2-8%）
- VMS：极高品位（Cu 5-15%，但矿体小）
- BIF：低品位（Fe 25-40%，但储量巨大）

---

## 八、风化与地表层

### 8.1 风化剖面

从地表往下，岩石经历不同程度的风化：

```
地表
 │  土壤层 (Soil)         — 0-4格 (取决于气候+坡度)
 │  风化壳 (Saprolite)    — 原岩结构保留但已化学风化，易碎
 │  半风化岩              — 部分风化，颜色变浅
 │  新鲜基岩              — 未风化
```

### 8.2 气候对风化的影响

| 气候 | 风化壳厚度 | 土壤类型 |
|------|-----------|----------|
| 热带雨林 | 10-30格厚 | 氧化土(Oxisol)，红土 |
| 温带 | 3-8格厚 | 淋溶土(Alfisol)/软土(Mollisol) |
| 干旱 | 1-3格厚 | 干旱土(Aridisol) |
| 极地 | 1-2格厚 | 冻土(Gelisol) |

风化壳厚度 = 基岩类型耐风化性 × 气候因子 × 坡度因子

### 8.3 地表特征

保留和改进现有的地表岩石系统：

| 特征 | 生成条件 | 密度 |
|------|----------|------|
| 地表圆石（Boulder） | 风化壳厚度 > 5 的地区 | 稀疏 |
| 地表岩屑 | 陡坡 | 沿坡分布 |
| 基岩露头（Outcrop） | 风化壳厚度 < 2 的地区 | 常见 |
| 指示植物 | 特定矿床上方 | 稀疏但有规律 |

---

## 九、世界生成集成方案

### 9.1 与 Minecraft 世界生成器的接口

Minecraft 的世界生成分为几个阶段：

```
1. NoiseChunkGenerator 的密度函数 → 地形形状
2. SurfaceSystem → 地表方块替换（草、泥土、沙子）
3. Feature 阶段 → 树木、花、散落方块（但只在地表）
4. Structure 阶段 → 村庄、废弃矿井等
```

**我们的地质系统需要在两个位置介入：**

#### A. 地下岩石替换 — 替代原版的 stone/deepslate 二分法

```
在原版的 "stone.ore_replaceable" → "deepslate.ore_replaceable" 体系之前：
用自定义的 ChunkGenerator 或 mixin 到 NoiseChunkGenerator.fillFromNoise
```

方案：**DensityFunction 驱动的岩石类型**

在 `ModNoiseSettings` 中植入 "depth_to_bedrock → rock_type" 的密度函数。Forge 的 noise settings 支持通过 `initial_density_without_jaggedness` 控制岩石类型。但是 Minecraft 的 NoiseChunkGenerator 本身不直接支持多种岩石——它只区分 stone/deepslate。

**因此需要两种方案选一：**

| 方案 | 做法 | 优势 | 劣势 |
|------|------|------|------|
| **Mixin 注入** | Mixin NoiseChunkGenerator.doFill，在放置方块时查地质系统 | 完全控制 | 侵入性强，兼容性风险 |
| **数据包 + SurfaceRule 扩展** | 在 noise_settings 的 surface_rule 中定义多层规则 | Forge 原生支持 | 规则表达能力有限 |
| **ChunkGenerator 子类** | 继承 NoiseChunkGenerator，覆写填充逻辑 | 最干净 | 需要实现全套 ChunkGenerator API |

**→ 推荐 Mixin 方案**，因为你的项目已经在用 Mixin，且此方案侵入点最小。

#### B. 地表覆盖 — 土壤/风化壳/地表散落

利用现有的 SurfaceSystem 扩展 + Feature 阶段。

### 9.2 性能模型

核心要求：**worldgen 中的每一个方块查询必须 O(1)。**

```
假设玩家挖掘一个区块（16×16×384 = 98304 个方块）
每个方块的岩石类型查询：~50次数学运算（噪声采样 + 查表）
98304 × 50 = ~500万次运算
在 JVM 上不可接受

→ 需要分块缓存！
```

**缓存策略：**

对于每个 (x, z) 列（16×16 区块 = 256 列），在区块加载时预计算：
- 所属 TectonicProvince
- 构造矫正所需的垂直偏移数组（256 个 double 值）
- RockColumnData（最多 10 层的压缩表示）

```java
class CachedGeologicalColumn {
    TectonicProvince province;
    StratigraphicColumn stratColumn;
    float[] verticalOffset;       // 256个值：每列的褶皱-断层垂直偏移
    int[] unitBoundaries;         // 压缩的层界面 Y 坐标
    byte[] unitRockClassIds;      // 每层的 RockClass ID
}
```

这样每个方块的查询变成：
```
1. computeRock(x, y, z):
   col = cache[(x&15)<<4|(z&15)]
   effectiveY = y - col.verticalOffset[xzIndex]  ← O(1)
   unitIndex = binarySearch(col.unitBoundaries, effectiveY)  ← O(log 10) ≈ O(1)
   rockClass = col.unitRockClassIds[unitIndex]
   return applyIntrusionsAndOre(x, effectiveY, z, rockClass, col.province)
```

---

## 十、开发阶段划分

### Phase 1：地层基底 —— v0.2.0-geo

**目标：** 让世界的地下不再是 stone/deepslate，而是基于真实岩性的多层岩石。

| 任务 | 说明 |
|------|------|
| P1-1 | TectonicProvince 数据结构 + 噪声生成 | 新包 `geology.tectonics` |
| P1-2 | StratigraphicColumn + 8 种预定义序列 | 新包 `geology.strata` |
| P1-3 | RockClass 枚举 + BlockState 映射 | 新包 `geology.rock` |
| P1-4 | ChunkGenerator Mixin 注入岩石替换 | Mixin |
| P1-5 | 垂直偏移（初步倾角 + 简单褶皱） | 新包 `geology.structure` |
| P1-6 | 岩石纹理（至少 Sandstone/Shale/Limestone/Granite/Basalt 五种） | assets |
| P1-7 | 移除旧的 StrataComputer 和 rockvariants | ✅ StrataComputer 已移除；旧 `blocks/rockvariants` 仅剩 18 个（6 族 ×3：chlorite_rock、quartz_vein、sericitized_rock、lime_concrete、lime_mortar_cobblestone、lime_mortar_stone_bricks），属现行建筑方块（保留兼容旧存档，不再作为遗物）；其余 11 族的旧 `<rock>_block` 家族（砂岩、板岩、页岩、石灰岩、大理岩、石英岩、辉长岩、砾岩、粉砂岩、泥岩、白云岩，含楼梯/半砖/墙共 44 块）已全部删除，统一由 `geology.ModGeoBlocks` 的 `geo_<rock>` 家族承担，代码与 tag/配方/语言文件引用均已改指；随机矿脉 configured/placed 定义已清理，仅留 boulder/surface_cobblestone/ochre/talus/copper_grass_flower |

**验收：** 不同生物群系下挖，看到不同的多层岩石序列。造山带有倾斜岩层。

### Phase 2：构造深化 —— v0.3.0-geo

| 任务 | 说明 |
|------|------|
| P2-1 | 完整褶皱系统（多波长叠加） | 新包 |
| P2-2 | 断层系统（正/逆/走滑） + 断层角砾岩 | 新包 |
| P2-3 | 不整合面实现 | |
| P2-4 | 柱状缓存优化（性能） | |

**验收：** 在造山带挖矿能看到弯曲的岩层。穿越明显的不整合界面。

### Phase 3：岩浆-变质 —— v0.4.0-geo

| 任务 | 说明 |
|------|------|
| P3-1 | 花岗岩基生成（椭球体侵入体） | |
| P3-2 | 岩脉/岩床生成 | |
| P3-3 | 接触变质晕计算 | |
| P3-4 | 区域变质带（在造山带核部） | |

### Phase 4：成矿系统 —— v0.5.0-geo

| 任务 | 说明 |
|------|------|
| P4-1 | 矿床判定框架（Condition-based 生成） | ✅ 已实现（`OreDeposits`） |
| P4-2 | 斑岩铜矿 | ✅ 已实现（中心富铜钼、边部浸染） |
| P4-3 | 矽卡岩矿床（已有基础可迁移） | ✅ 已迁入条件化框架（`DepositType.SKARN`，岩基外缘×碳酸盐岩接触带；原结构已下线） |
| P4-4 | 热液脉型金矿 | ✅ |
| P4-5 | 沉积铁矿（BIF）/ 煤矿 | ✅ BIF；煤矿未做 |
| P4-6 | 砂矿（锡/金） | ✅ 已迁入条件化框架（`DepositType.PLACER`，河床/滨海砂砾层；原结构已下线） |

**品位分带（2026-10-23 补全）：** 所有矿床按椭球体归一化距离分带雕刻（`OreDeposits.Stratum`）：
中心带高填充率+高品位矿物组合，向外过渡到中带/边部低品位浸染或氧化相。
- 斑岩铜：中心黄铜矿/斑铜矿/辉钼矿（fill 0.80），外带石英+少量铜（fill 0.15），大体积低品位；
- 矽卡岩：中心磁铁矿/白钨矿/黄铜矿（fill 0.90），中带铜铅锌，外带石榴石/绿帘石矽卡岩，小体积高品位；
- 沉积铜：中心辉铜矿/斑铜矿（还原相），边部孔雀石/蓝铜矿（氧化相）；
- VMS/SEDEX/石英脉/砂矿同样按中心—边部分带。

### Phase 5：地表与风化 —— v0.6.0-geo

| 任务 | 说明 |
|------|------|
| P5-1 | 气候驱动的风化剖面 | ✅ 已实现（`WeatheringProfile`，见 `TECH_SPEC_GEO_PHASE5.md`） |
| P5-2 | 土壤生成（已有基础可迁移） | ✅ 已实现（mollisol/alfisol/spodosol/oxisol/entisol/gelisol 接入世界生成） |
| P5-3 | 基岩露头 + 地表岩屑 | ✅ |
| P5-4 | 指示植物关联 | ✅ |

### Phase 6：现代地表沉积 —— v0.7.0-geo

**目标：** 在地层/风化之上叠加第四纪沉积作用，让沙漠、河谷、海滩的地表看起来由沉积过程塑造，而不是单纯换贴图。

| 任务 | 说明 |
|------|------|
| P6-1 | 风成沉积：干旱区片状沙席 + 风成砂岩底积 | ✅ 已实现（`SurfaceSediments`，见 `TECH_SPEC_GEO_PHASE6.md`） |
| P6-2 | 钙结层：干旱平坦区沙层之下的方解石胶结层 | ✅ |
| P6-3 | 河流冲积：河道砾石/砂坝/河漫滩黏土按距河心分选 | ✅ |
| P6-4 | 海滩/滨岸沉积：分选良好的石英砂 | ✅ |
| P6-5 | 沉积物热成岩（成岩作用：砂→砂岩、砾→砾岩随埋深） | ✅ 已实现（`DiageneticState`，见 `TECH_SPEC_GEO_PHASE6.md` §九） |

### Phase 7：沉积矿产 —— v0.8.0-geo

**目标：** 把煤、盐、油页岩三类只由沉积过程形成的矿产接进 Phase 4 的 `OreDeposits` 条件化框架，让"哪里有矿"由沉积相决定，而不是随机矿脉。

| 任务 | 说明 |
|------|------|
| P7-1 | 煤系：滨海平原/前陆盆地沼泽相薄煤层（`coal_seam`） | ✅ 已实现（`DepositType.COAL_SEAM`，见 `TECH_SPEC_GEO_PHASE7.md`） |
| P7-2 | 蒸发岩：干旱气候局限盆地的岩盐/石膏层（`rock_salt_block`/`gypsum_block`） | ✅ 依赖生物群系温度/降水判定干旱 |
| P7-3 | 油页岩：深水还原页岩中的富有机质层（`oil_shale_block`） | ✅ |
| P7-4 | 煤/盐/油页岩的利用链（燃料、炼盐、页岩油） | ✅ 已实现（盐→硝皮、页岩油→火把/燃料，见 `TECH_SPEC_GEO_PHASE7.md` §七） |

### Phase 8-0：地质收尾 —— 真倾角与断层位移

**目标：** 把"水平层 + 垂直断移"的近似换成真实几何：层界按构造域倾角倾斜、断层面随深度倾斜。不新增方块。

| 任务 | 说明 |
|------|------|
| P8-0-1 | 真倾角：`StructuralStyle.dipDegrees/dipAzimuth`，`GeoStructure.computeDipOffset` 按倾向锯齿面板抬降层界 | ✅ 各域 0.8–42° |
| P8-0-2 | 断层面倾斜：`computeFaultEffect(x,y,z)` 用 `(64-y)*cot(dip)` 校正水平距离 | ✅ |
| P8-0-3 | 断层按 section 采样：每 16 格采一次断层，`faultBands` 按 y 取带；fastPath 要求全列无断层 | ✅ |
| P8-0-4 | `/forgeodyssey geo info` 输出 `structure= dip/az/fold/dipOff/fault` | ✅ |

详见 `TECH_SPEC_GEO_PHASE8_STRUCTURE.md`。

---

## 十一、技术风险与决策

| 风险 | 严重度 | 缓解 |
|------|--------|------|
| ChunkGenerator Mixin 与 Forge/原版更新不兼容 | 中 | 最小侵入点，仅 hook doFill 方法 |
| 分块缓存内存占用过大 | 中 | 每列 <200 bytes，每区块 <50KB，可接受 |
| 地质知识不足导致岩性搭配不合理 | 低 | 8 种预定义序列由地质学资料验证 |
| 岩石类型过多导致纹理工作爆炸 | 中 | 每个 Phase 只新增 2-4 种新纹理 |
| 与现有铜矿系统的迁移 | 中 | Phase 1-3 保留旧系统，Phase 4 中逐步替换 |

---

## 附录 A：关键噪声函数

```java
// 所有噪声函数汇集到此工具类
public class GeoNoise {
    // 大尺度（板块/省区级）
    public static double tectonicNoise(long seed, int x, int z, double scale);
    
    // 中尺度（褶皱/断层级）
    public static double structuralNoise(long seed, int x, int z, double scale);
    
    // 小尺度（岩相变化）
    public static double faciesNoise(long seed, int x, int z, double scale);
    
    // 确定性Hash（用于省区判定等高散事件）
    public static long hash(long seed, int regionX, int regionZ);
}
```

## 附录 B：推荐岩石方块列表（Phase 1 最小集）

| 注册名 | 中文 | RockClass | 颜色 |
|--------|------|-----------|------|
| `shale` | 页岩 | SHALE | 暗灰 |
| `sandstone` | 砂岩 | SANDSTONE | 黄褐 |
| `limestone` | 石灰岩 | LIMESTONE | 浅灰白 |
| `granite` | 花岗岩 | GRANITE | 粉白灰 |
| `basalt` | 玄武岩 | BASALT | 深黑 |
| `schist` | 片岩 | SCHIST | 银灰（片理纹理） |
| `gneiss` | 片麻岩 | GNEISS | 深浅条带 |
| `conglomerate` | 砾岩 | CONGLOMERATE | 杂色砾石 |

---

*文档版本：1.0 · 2026-10-19*  
*后续：待用户审阅后进入 Phase 1 详细技术规格拆解*