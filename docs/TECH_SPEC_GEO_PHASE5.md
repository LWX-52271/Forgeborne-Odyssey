# Phase 5 技术规格：地表与风化

> 对应 `docs/GEOLOGY_REDESIGN.md` Phase 5（P5-1、P5-2）。本次实现气候驱动的风化剖面与土壤类型；P5-3（基岩露头/地表岩屑关联）与 P5-4（指示植物）保留为后续任务。

## 1. 目标

用气候（温度/降水）× 坡度 × 基岩抗风化能力决定地表的垂直风化剖面，并把已注册的土壤方块真正用于世界生成，替代原先固定的 4 格风化壳。

## 2. 剖面结构

从地表向下：

| 层位 | 方块 | 深度（相对地表，1 = 最上面一格） |
|------|------|----------------------------------|
| 原版地表 | 草方块 / 沙子等（不替换） | 1–2 |
| 土壤 | 气候对应土壤方块 | 3 – (3 + soilDepth - 1) |
| 风化壳 | `regolith` | 紧随土壤之下 `saproliteDepth` 格 |
| 半风化岩 | `shattered_bedrock` | 再向下 `weatheredDepth` 格 |
| 新鲜基岩 | 地层计算的岩石 | 其余 |

顶部两格保留原版地表方块（避免破坏草地/沙滩外观），风化剖面从第 3 格开始替换石头。

## 3. 气候分类

依据 `Biome#getModifiedClimateSettings()` 的 `temperature` / `downfall`：

| 气候 | 判定 | 土壤方块 | 土壤深度 | 风化壳基础厚度 |
|------|------|----------|----------|----------------|
| POLAR 极地 | temp < 0.15 | `gelisol_soil` | 0–1 | 1–3 |
| ARID 干旱 | downfall < 0.2 且 temp > 0.9 | `entisol_soil` | 0–1 | 1–4 |
| TROPICAL 热带 | downfall ≥ 0.5 且 temp ≥ 0.8 | `oxisol_soil` | 2–4 | 10–30 |
| TEMPERATE 温带 | 其余 | downfall ≥ 0.55 `spodosol_soil`；≥ 0.25 `alfisol_soil`；否则 `mollisol_soil` | 1–3 | 4–9 |

## 4. 厚度公式

```
soilDepth       = round(baseSoil       × slopeFactor)
saproliteDepth  = round(baseSaprolite  × resistance × slopeFactor)
weatheredDepth  = round((1 + rand(0..4)) × slopeFactor)   // 至少 1
resistance      = clamp(1.45 - hardness.strength × 0.22, 0.45, 1.25)
slopeFactor     = {0:1.0, 1:0.75, 2:0.5, 3:0.3, ≥4:0.15}
```

- `slope` 取四邻域地表高度差的最大值（`GeoStrataReplacer.columnSlope`）。
- 水下（`oceanFloorY < surfaceY - 2`）：不生成土壤，风化壳 1 格、半风化 2 格。
- 陡坡（slope ≥ 3）时土壤与风化壳大幅减薄，露出半风化/新鲜基岩。

## 5. 代码位置

- 新增 `geology/WeatheringProfile.java`：`compute(temperature, downfall, slope, underwater, topRock, x, z, worldSeed)`，返回 `(soilDepth, saproliteDepth, weatheredDepth, soil)`；`climate(...)` 与 `soilBlock(...)` 为静态辅助方法。
- `geology/GeoStrataReplacer#applyStrata`：每列读取 `chunk.getNoiseBiome(dx >> 2, 4, dz >> 2)`、`getModifiedClimateSettings()`、`getHeight(OCEAN_FLOOR_WG)` 与 `columnSlope`，再按剖面深度写入土壤/风化壳/半风化岩；地层岩石计算与 Phase 4 矿床叠加顺序不变（矿床仍在地层之后）。
- 随机性：`GeoNoise.seedHashLong(x, z, worldSeed + 0x5A17/0x5A18)`，逐列确定，重载一致。

## 6. 验收

1. `./gradlew compileJava/build -x test --offline --no-daemon --console=plain` 通过。
2. 游戏内抽查：
   - 丛林（热带）：草下 3 格内应出现 `oxisol_soil`，风化壳明显加厚，向下 10–30 格仍为 `regolith`；
   - 沙漠（干旱）：几乎只有 1 格 `entisol_soil`，快速过渡到基岩；
   - 雪山/冰原：`gelisol_soil`，风化壳 1–3 格；
   - 陡峭山脊：土壤/风化壳显著变薄，可见 `shattered_bedrock` 或新鲜岩石。
3. 区块重载不重复刷块（幂等：只替换可替换方块，已生成的土壤/风化壳不会被二次覆盖）。

## 7. P5-3：露头 / 漂砾 / 坡积岩屑

| 特征 | 规则 | 实现 |
| --- | --- | --- |
| 基岩露头 `SurfaceCobblestoneFeature` | 仅当风化剖面 `totalDepth() <= 4`（风化薄、接近裸露）时生成；每区块一次、25% 概率 | `GeoStrataReplacer#weatheringAt` 新增，特征内提前返回 |
| 地表漂砾 `BoulderFeature` | 地表模式要求 `totalDepth() >= 5`（风化厚的土壤区才有漂砾）；水下模式不变 | 模式 2 增加风化厚度门槛 |
| 坡积岩屑 `TalusFeature` | 只在陡坡（两格高差 ≥ 6）撒布岩屑：地表岩块 50% / 砾石 30% / 碎裂基岩 20%，数量随坡度增加（6 + 2×slope） | 新增 `world/TalusFeature.java`，`talus` configured + `talus_placed`（Count 4）+ `add_talus` biome modifier |

坡积岩屑的岩性来自 `GeoStrataReplacer.getSurfaceRockClass`，因此陡坡堆的总是当地真实地层岩屑。

## 8. P5-4：矿床指示植物

- 新增方块 `indicator_flower`（`blocks/IndicatorFlowerBlock.java`）：四种 `metal` 变体——`copper`（蓝绿 0x67C1A5）、`gold`（金黄 0xE3C03C）、`lead_zinc`（紫罗兰 0x9B7FCB）、`iron`（锈红 0xB5744E）；单张白色 cross 贴图由方块颜色处理器染色。
- 落位逻辑 `world/IndicatorFlowerPlacer`：在 `ChunkEvent.Load` 中于 `applyStrata` 之后执行（矿床已写入），每区块查询 `OreDeposits.select`，只有存在矿床才生成（稀疏但有规律）；按矿床类型映射花色：
  - `PORPHYRY_COPPER` / `SEDIMENTARY_COPPER` → copper；
  - `QUARTZ_VEIN_GOLD` / `PLACER` → gold；
  - `VMS_SULFIDE` / `SEDEX_PBZN` → lead_zinc；
  - `BANDED_IRON` → iron。
- 落位：矿床上方地表 9×9 内最多 6 株，只替换可替换方块，区块重载幂等；不注册 placed_feature。
- 注册：`ModBlocks.INDICATOR_FLOWER`、`ModItems.INDICATOR_FLOWER_ITEM`、`ForgeborneOdyssey.registerBlockColors` 按 `metal` 染色。
- 资源：`models/block/indicator_flower.json`（cross）、`models/item/indicator_flower.json`、`blockstates`（4 变体同模型）、`loot_tables/blocks/indicator_flower.json`（自掉落）、`lang`（矿化指示花 / Geobotanical Indicator）。
- 铜草花修复：`data/minecraft/tags/blocks/copper_ores.json` 收录模组 18 种铜矿石，`CopperGrassFlowerBlock.countCopperOresBelow` 的 `BlockTags.COPPER_ORES` 检测不再漏检。

## 9. 后续

- 土壤顶部草变体（目前顶部两格保留原版草方块/沙）；
- 热带后期红土（laterite）独立方块、干旱区钙积层；
- 指示植物扩展到更多矿床类型与生物群系限制（当前为全主世界）。
