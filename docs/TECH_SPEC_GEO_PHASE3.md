# Phase 3 技术规格：岩浆-变质

> 版本：v0.4.0-geo
> 目标：让地下出现侵入体与变质分带——花岗岩基、岩脉、岩床，以及它们造成的接触变质晕和造山带核部的区域变质
> 依赖：Phase 1（地层基底）、Phase 2（褶皱/断层/不整合）

---

## 一、本阶段边界

### 1.1 做什么

```
✅ 花岗岩基（batholith）：椭圆柱状侵入体，中心相/边缘相分带
✅ 岩脉（dike）：近垂直板状体，裂谷区为基性岩脉、造山带为酸性岩脉
✅ 岩床（sill）：沉积盆地内近水平板状体
✅ 接触变质晕：角岩（hornfels）→ 斑点板岩（spotted slate）→ 正常围岩
✅ 区域变质：造山带/火山弧核部随深度按变质级改造原岩
✅ 新增 2 种方块：geo_hornfels、geo_spotted_slate（各含楼梯/台阶/墙）
```

### 1.2 不做什么

```
❌ 矿床生成（Phase 4：斑岩铜矿/矽卡岩/石英脉等）
❌ 岩浆房、火山通道、熔岩流
❌ 变质相矿物组合的精细模拟（只做岩石类型级别的映射）
❌ 新增岩石种类（除接触变质 2 种外，全部复用既有 RockClass）
```

### 1.3 与 Phase 2 的关系

Phase 3 不改动褶皱/断层/不整合算法，只在 `computeRock` 的末尾追加两步：

```
地层岩性（Phase 1）
  → 褶皱/断层/不整合（Phase 2）
  → 区域变质（Phase 3，按深度与构造核部接近度）
  → 侵入体覆盖 + 接触变质晕（Phase 3，最后叠加，岩浆切穿一切）
```

这与真实地质顺序一致：**先沉积成层 → 后褶皱断裂 → 最后岩浆侵入与变质**。

---

## 二、新增代码结构

```
新增:
  geology/
    Intrusions.java           — 侵入体分布（岩基/岩脉/岩床）
    IntrusionProfile.java     — 单列侵入体参数 + 判定（含接触变质晕）
    Metamorphism.java         — 区域变质级与岩性映射

修改:
  geology/
    RockClass.java            — 新增 HORNFELS / SPOTTED_SLATE
    CachedColumn.java         — 新增 intrusion / metamorphicCore 字段
    GeoStrataReplacer.java    — buildColumn 预计算、computeRock 接入变质与侵入
    ColumnCache.java          — 同步构造参数
```

`ModGeoBlocks` 无需改动：它对 `RockClass.values()` 自动批量注册主方块 + 楼梯 + 台阶 + 墙。

---

## 三、数据模型

### 3.1 侵入体参数（`IntrusionProfile`）

```java
public final class IntrusionProfile {
    enum Type { BATHOLITH, DIKE, SILL }

    RockClass bodyRock;   // 主体岩性（花岗岩/玄武岩/辉长岩）
    RockClass rimRock;    // 边缘相（仅岩基：花岗闪长岩）

    // 岩基
    float centerX, centerZ, radiusX, radiusZ, roofDepth;

    // 岩脉（列到岩脉中心面的水平距离）
    float dikeDistance, dikeHalfWidth;

    // 岩床
    float sillY, sillHalfThickness;
}
```

判定规则（`resolve(x,y,z,surfaceY)`）：

| 类型 | 内部判定 | 接触变质晕 |
|------|----------|-----------|
| 岩基 | 归一化水平距 `hd<1` 且 `y < surfaceY-roofDepth` | 侧面：`(hd-1)*min(rx,rz)`；顶部：`y-roofY` |
| 岩脉 | `|d| < halfWidth` | `|d| - halfWidth` |
| 岩床 | `|y-sillY| < halfThickness` | `|y-sillY| - halfThickness` |

晕圈分级：**角岩 < 3.5 格**，**斑点板岩 < 11 格**，之外保持原岩。

### 3.2 区域变质级（`Metamorphism`）

```java
grade = clamp01(core * (0.45 + 0.55 * min(depth, 700)/700) * gate)
gate  = clamp01((depth - 25) / 110)     // 25 格开始渐入，135 格后全效
core  = domainBoundaryDecay(x, z, seed, domain)  // 造山带/火山弧核部接近度
```

### 3.3 岩性映射

| 原岩 | 变质产物（随 grade 升高） |
|------|--------------------------|
| 页岩/泥岩/粘土岩/粉砂岩/板岩 | 板岩 → 千枚岩 → 片岩 → 片麻岩 |
| 千枚岩 | 千枚岩 → 片岩 → 片麻岩 |
| 片岩 | 片岩 → 片麻岩（grade>0.82） |
| 砂岩 | 石英岩 |
| 砾岩/漂砾砾岩 | 砾岩 → 片麻岩（grade>0.80） |
| 灰岩/白云岩/白垩/燧石 | 大理岩 |
| 玄武岩/安山岩/凝灰岩 | 角闪岩（grade>0.50）→ 麻粒岩（grade>0.88） |
| 花岗岩类/辉长岩/橄榄岩 | 片麻岩（grade>0.70）→ 麻粒岩（grade>0.90） |
| 构造岩/其它 | 不变 |

---

## 四、分布参数

### 4.1 岩基

| 参数 | 取值 |
|------|------|
| 格网 | 384×384 格 |
| 出现概率 | 约 55% 格子（Perlin mask > -0.05） |
| 水平半径 | 120–320 格（X/Z 独立） |
| 中心偏移 | 格内 40–344 格 |
| 顶部埋深 | 40–140 格；火山弧 ×0.65 |
| 分带 | 归一化半径 <0.6 为花岗岩，其余为花岗闪长岩 |
| 影响范围 | 岩体 + 11 格晕圈 |

模拟结果（seed=12345，2000×2000 采样）：造山带/弧区约 **44%** 的列落在岩基体内，顶板深度 57–135 格。

### 4.2 岩脉

| 参数 | 取值 |
|------|------|
| 出现区域 | 大陆裂谷、造山带、火山弧（mask > 0.05） |
| 间距 | 200 格，随区域走向缓慢摆动 |
| 半宽 | 1.2–3.6 格 |
| 岩性 | 裂谷：玄武岩；造山带/弧区：花岗岩 |
| 模拟覆盖率 | 造山带约 4.3% 列 |

### 4.3 岩床

| 参数 | 取值 |
|------|------|
| 出现区域 | 地台、被动边缘、大陆裂谷（mask > 0.15） |
| 埋深 | 地表以下 60–180 格（Perlin 缓变） |
| 半厚 | 2–4.25 格 |
| 岩性 | 辉长岩 |
| 过滤 | 岩床低于 y=-48 时不生成 |

---

## 五、性能

| 操作 | 开销 |
|------|------|
| `buildColumn`（每列一次） | 岩基候选 9 格网 × 2 次 Perlin；岩脉 4 次 Perlin；岩床 2 次 Perlin |
| `computeRock`（每方块） | 区域变质：1 次浮点运算；侵入判定：≤3 次距离比较 |

所有侵入体参数在列级预计算并缓存在 `CachedColumn`，方块级查询为 O(1)，不新增噪声采样。
按 Phase 2 的每区块 ~12–16ms 基线估算，Phase 3 每区块新增约 1–3ms（列构建）。

---

## 六、调试命令

```
/forgeodyssey geo info
```

输出当前位置的：构造域、地表高度、深度、侵入体（类型 / hd / 顶板 / 岩性）、变质核接近度与变质级、当前方块 ID。示例：

```
Geo: OROGENIC_BELT | surfaceY=94 depth=57 | intrusion=BATHOLITH(hd=0.42, roofY=88, body=GRANITE) | core=1.00 grade=0.31 | block=forgeborneodyssey:geo_slate
```

验收时先站到疑似造山带，用该命令确认 `Domain=OROGENIC_BELT`、`intrusion=BATHOLITH/DIKE` 或 `grade` 升高，再向下挖验证。

---

## 七、方块与资产

| RockClass | 注册名 | 硬度 | 贴图 |
|-----------|--------|------|------|
| HORNFELS | `geo_hornfels` | VERY_HARD (4.0) | 深灰褐致密细粒 |
| SPOTTED_SLATE | `geo_spotted_slate` | HARD (3.0) | 灰黑板岩 + 深色斑点 |

每种含主方块 + 楼梯 + 台阶 + 墙（4 方块 / 4 物品），资产沿用 Phase 1–2 约定：

```
textures/block/geology/{hornfels,spotted_slate}.png
blockstates/geo_<rock>[_stairs/_slab/_wall].json
models/block/geo_<rock>[_stairs/_stairs_inner/_stairs_outer/_slab/_slab_top/_wall_post/_wall_side/_wall_side_tall].json
models/item/geo_<rock>[_stairs/_slab/_wall].json
data/forgeborneodyssey/loot_tables/blocks/geo_<rock>*.json
lang: block.forgeborneodyssey.geo_<rock>[_stairs/_slab/_wall]
tags: mineable/pickaxe（主方块/楼梯/台阶）、walls（墙）
```

新增总量：8 个方块状态、18 个方块模型、8 个物品模型、8 张战利品表、8 组语言键（中英各 8）、11 条标签。

---

## 八、验收标准

- [ ] 造山带地下 60–140 格以下遇到大片花岗岩/花岗闪长岩（岩基），其顶部/边部有角岩与斑点板岩
- [ ] 大陆裂谷的沉积层中能见到切穿层理的玄武岩岩脉（宽 3–8 格），两侧有接触变质晕
- [ ] 地台/被动边缘地下 60–180 格遇到近水平的辉长岩岩床，上下有角岩
- [ ] 造山带同一竖井越深变质级越高：板岩 → 千枚岩 → 片岩 → 片麻岩
- [ ] `geo_hornfels`、`geo_spotted_slate` 及其楼梯/台阶/墙可正常放置、挖掘、掉落
- [ ] `/forgeodyssey geo info` 能正确报告 Domain / intrusion / grade
- [ ] 旧存档：新生成区块有侵入体/变质，已生成区块不受影响
- [ ] 无持续报错，区块加载耗时可接受
- [ ] 编译通过（`./gradlew compileJava`）

---

*文档版本：1.0 · 2026-10-22*
