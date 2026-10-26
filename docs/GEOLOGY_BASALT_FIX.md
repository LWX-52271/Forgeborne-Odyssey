# 地下全是玄武岩：原因与修复

> 2026-10-22 · 对应 jar `forgeborneodyssey-0.1.17`

## 现象

在陆地上向下挖，几乎整列都是玄武岩，只有地表几格是泥土/草方块。

## 原因

1. **构造域是纯噪声判定的，与真实海岸线无关。**
   `GeoTectonics.computeDomain` 用两套低频 Perlin 噪声（大陆度 + 板块边界）划分构造域，判定结果与地形生成器无关。世界约 15%–30% 的面积会落在 `OCEANIC_BASIN`（洋盆）域，其中一部分正好压在陆地下方。
2. **洋盆域没有地层序列。**
   `StratigraphicColumns.optionsFor(OCEANIC_BASIN)` 原本返回空列表，`GeoStrataReplacer.computeRock` 对空列直接回退成玄武岩：

   ```java
   if (cached.column.isEmpty()) {
       return ModGeoBlocks.BASALT_BLOCK.get().defaultBlockState();
   }
   ```

   于是该列的整段地下（-64 ~ 地表）都被填成玄武岩。
3. 已生成区块中的玄武岩不在 `isReplaceable` 白名单里，重新加载区块时不会被改写，所以旧存档里已经生成的部分会一直保持玄武岩。

## 修复内容

### 1. 用真实地形修正海陆判定

`GeoStrataReplacer.effectiveDomain()` 现在会读取 `OCEAN_FLOOR_WG`（固体地面高度）：

| 构造域噪声 | 真实固体地面 | 实际采用 |
|-----------|--------------|----------|
| `OCEANIC_BASIN` | ≥ 57（大陆架及陆地） | 海岸：`PASSIVE_MARGIN`（57–74）<br>内陆：`PLATFORM`（≥75） |
| `OCEANIC_BASIN` | < 57（深海） | 保持洋壳序列 |

这样“草地下全是玄武岩”的情况不会再出现；浅海陆架也按陆壳沉积处理（地质上大陆架本来就是沉积岩）。

### 2. 洋壳序列补全（真海洋下的层状洋壳）

`OCEANIC_BASIN` 不再是空列，新增 `OCEANIC_CRUST` 序列：

| 层位 | 岩性 | 厚度 |
|------|------|------|
| 洋壳层 2A | 枕状玄武岩（BASALT） | 60 格 |
| 洋壳层 3 | 席状岩墙杂岩 / 辉长岩（GABBRO） | 120 格 |
| 地幔 | 橄榄岩（PERIDOTITE） | 999 格 |

海底向下挖掘会依次看到 玄武岩 → 辉长岩 → 橄榄岩，而不是无限玄武岩。

### 3. 地表特征同步修正

`BoulderFeature` 现在按真实地面高度取地表岩性，内陆不会再生成玄武岩巨石；`/forgeodyssey geo info` 输出新增 `floor=` 字段，便于确认海陆判定。

## 验证方法

1. 站在陆地上执行：

   ```
   /forgeodyssey geo info
   ```

   输出示例：

   ```
   Geo: PLATFORM | surfaceY=94 floor=94 depth=57 | intrusion=none | core=0.00 grade=0.00 | block=...
   ```

   `floor` 明显高于 63 时，`Domain` 不应显示 `OCEANIC_BASIN`。

2. 在真实海底向下挖：约 60 格玄武岩后进入辉长岩。

3. 旧存档：已生成区块不会自动改写；请开新世界或前往从未加载过的区域测试。

如果更新后某处仍然“整列玄武岩”，把该位置的 `/forgeodyssey geo info` 输出发我，可以按 `Domain/floor/depth` 直接定位。
