# Phase 6 技术规格：现代地表沉积（P6-1 ~ P6-4）

> 对应 `GEOLOGY_REDESIGN.md` 第十章 Phase 6 / v0.7.0-geo。
> 代码：`src/main/java/com/lwx/forgeborneodyssey/geology/SurfaceSediments.java`，
> 由 `GeoStrataReplacer.applyStrata` 在每列地层与风化剖面写入之后调用。

## 1. 目标

Phase 5 把"地表以下"做成了风化剖面，但地表最上两格仍保留原版草/沙。Phase 6 在此之上引入**第四纪（现代）沉积作用**，让不同气候/水文背景的地表由沉积过程塑造：

- 干旱区：风成沙席、沙丘、钙结层；
- 河漫滩/河床：按水动力分选的砾石—砂—黏土；
- 海滩：分选良好的石英砂。

所有替换只作用于**自然地表方块**（草方块、土、沙、砾石、黏土、苔藓、方解石、原版基岩类、风化壳/半风化岩、8 种土壤方块），遇到人工方块或异质方块立即停止，避免破坏玩家建筑。

## 2. 规则

| 环境判定 | 沉积物 | 厚度 | 说明 |
| --- | --- | --- | --- |
| 水下 + 河流群系 | 砾石（河道滞留）/ 砂（砂坝）/ 黏土（河漫滩） | 1–3 | 按 hash 分选，近河道中心偏粗 |
| 水下 + 海滩群系 | 砂 | 2–4 | 分选良好的石英砂 |
| 干旱（温度/降水判定）+ 坡度 ≤ 1 | 砂（恶地→红沙）+ 风成砂岩 | 1–3 + 1 | 片状沙席，patch 噪声控制覆盖率约 70% |
| 干旱 + 坡度 = 0 | 方解石钙结层 | 1 | 位于沙层之下，hash > 0.86 的斑块 |
| 其他气候 / 陡坡 | 无沉积 | 0 | 保持岩石/风化剖面 |

阈值（`SurfaceSediments`）：

- 海平面 `SEA_LEVEL = 63`；沉积基底 `baseY` 水下取 `OCEAN_FLOOR`、陆上取 `WORLD_SURFACE`；
- `baseY < 53` 或 `>= 200` 不沉积（深海/高空）；
- 风成 patch 噪声 `GeoNoise.seedHashLong(x>>2, z>>2, seed+0x5B03)`，覆盖率 ~70%；
- 冲积分选 hash `0x5B01`，钙结层 hash `0x5B04`。

## 3. 代码位置

- `geology/SurfaceSediments.apply(...)`：单列入口，按 `underwater`、`biome`、`WeatheringProfile.Climate` 分流。
- `applyWaterlaid(...)`：河床/海滩，按 hash 分选。
- `applyAeolian(...)`：风成沙席 + 钙结层。
- `place(...)`：从 `baseY` 向下替换，遇非沉积宿主方块即停（建筑保护）。
- 调用点：`GeoStrataReplacer.applyStrata` 每列 y 循环之后、`OreDeposits.generate` 之前。

## 4. 验收

1. 沙漠/恶地平原：地表出现片状沙席，沙层下方可见砂岩；部分平坦斑块沙层下有方解石薄层。
2. 河谷：河床内出现砾石与砂坝，河漫滩为黏土；同一河段粗细有分选。
3. 海滩：沿岸 2–4 格厚石英砂。
4. 河流/海岸以外的水下区域、陡坡、深海不出现第四纪沉积。
5. 玩家建筑（木板/石砖等）不会被沉积物覆盖。
6. `/forgeodyssey geo info` 不受影响；区块重复加载结果幂等。

## 5. 后续（P6-5）

- 成岩作用：砂→砂岩、砾→砾岩随埋深与地温增加，接入地层序列；
- 坡积扇（山前冲积扇）与河道迁移；
- 蒸发岩（盐湖石膏/岩盐）、红土/铝土矿与气候-矿床耦合（Phase 4 待办）。

## 九、P6-5 成岩作用（DiageneticState）

**目标**：让"松散的砂/砾/黏土"和"已经固结的砂岩/砾岩/页岩"在同一个世界里按埋深自然过渡，
而不是一生成就全是硬岩石。

### 9.1 粒度相（`DiageneticState.Grain`）

| 粒度 | 对应方块 | 压实系数 |
|------|----------|----------|
| GRAVEL | 砾石 | 1.00（最难压实） |
| SAND | 沙/红沙 | 0.45 |
| SILT | 泥/灵魂沙 | 0.20 |
| CLAY | 黏土 | 0.10（最易压实） |

### 9.2 压实率

```
compaction = clamp01(clamp01((depth - 4) / 70) * grain.compactionFactor * 1.15)
```

埋深每 +70 格增加一份压实；再叠加 ±0.125 的哈希抖动，让同一层里既有胶结段也有未胶结段。

### 9.3 成岩转换（`consolidate`）

| 原始 | 条件 | 结果 |
|------|------|------|
| 沙/红沙 | compaction ≥ 0.60 | 砂岩 |
| 沙/红沙 | 0.35 ≤ compaction < 0.60 | 保持沙 |
| 砾石 | compaction ≥ 0.60 | 砾岩 |
| 黏土/泥 | compaction ≥ 0.50 | 页岩 |
| 黏土/泥 | 0.35 ≤ compaction < 0.50 | 泥岩 |

`cementBias` 留给后续按环境加胶结（钙结层 +0.15、蒸发岩附近 +0.1）。

### 9.4 调用点

`SurfaceSediments.place(...)` 在写入每个沉积方块前调用
`DiageneticState.consolidate(sed, worldX, y, worldZ, depth, 0.0)`，
depth 取 `WORLD_SURFACE_WG - y`。因为成岩只做"松散 → 硬"的单向替换，
对已成岩地层是恒等变换，区块重载幂等。

### 9.5 骨料矿集（`DepositType.AGGREGATE`）

河道/滨岸（`BiomeTags.IS_RIVER`、`IS_BEACH`）独立掷骰 6%，深度 6–30 的砂砾透镜：
核心 55% 砾石 / 35% 沙 / 10% 黏土，边缘 60% 沙 / 40% 砾石，用 `carveSediment` 只替换沉积物。

### 9.6 反向成岩（浅埋去固结）

`DiageneticState.soften(rock, x, y, z, depth)` 在 `GeoStrataReplacer` 每次写岩石时调用：
砂岩 → 沙、砾岩 → 砾石、页岩 → 黏土、泥岩 → 泥，概率为
`(1 - compaction/0.35) * 0.75`（depth 10 时沙约 65%，depth 30 时降到约 34%，depth 50 后不再退回）。
于是"新近沉积的浅部还松、深部已固结"是连续过渡，而不是一刀切。
