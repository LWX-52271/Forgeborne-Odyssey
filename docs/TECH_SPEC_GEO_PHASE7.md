# Phase 7 技术规格：沉积矿产（煤 / 蒸发岩 / 油页岩）

版本：0.8.0-geo · 2026-10-26

## 一、设计原则

Phase 7 延续 Phase 4 的 `OreDeposits` 条件化框架：**不新增随机矿脉**，所有矿体都由
`select(ChunkAccess, seed)` 依据"构造域 + 岩性 + 深度 + 气候 + 断裂"判定，再由 `place()` 雕刻。
因此三类新矿与铜/金/铁/铅锌一样，只在符合沉积相的地方出现。

## 二、新增方块

| 注册名 | 中文 | MapColor | 硬度 | 说明 |
|--------|------|----------|------|------|
| `coal_seam` | 煤层 | COLOR_BLACK | 2.0 | 亮煤条带的薄层煤，可燃 |
| `rock_salt_block` | 岩盐 | QUARTZ | 1.5 | 立方解理，可炼盐 |
| `gypsum_block` | 石膏 | SAND | 1.8 | 纤维状，建材 |
| `oil_shale_block` | 油页岩 | DEEPSLATE | 2.2 | 暗色细层理，含干酪根 |

均通过 `ModBlocks.rock(...)`（`StressBlock`）注册，带方块物品、自掉战利品、`mineable/pickaxe` 标签。

## 三、选区规则（`OreDeposits.select`）

| 矿种 | 构造域 | 掷骰区间 | 深度 | 母岩（`isCoalHost` 等） | 形状 |
|------|--------|----------|------|------------------------|------|
| `COAL_SEAM` | PLATFORM | 0.34–0.52 | 20–120 | 页岩/泥岩/粉砂岩/砂岩/黏土岩 | 6–14 × 1–2 × 6–14 薄板 |
| `COAL_SEAM` | PASSIVE_MARGIN / CONTINENTAL_RIFT | 0.38–0.56 | 同上 | 同上 | 同上 |
| `COAL_SEAM` | OROGENIC_BELT（前陆） | 0.66–0.80 | 同上 | 同上 | 同上 |
| `EVAPORITE` | PLATFORM | 0.52–0.62（**且干旱**） | 30–150 | 碳酸盐岩/页岩/泥岩 | 5–12 × 1–3 × 5–12 板状 |
| `EVAPORITE` | PASSIVE_MARGIN / CONTINENTAL_RIFT | 0.56–0.66（且干旱） | 同上 | 同上 | 同上 |
| `OIL_SHALE` | PLATFORM | 0.62–0.70 | 60–180 | 页岩/泥岩（`isReducedHost`） | 5–10 × 2–4 × 5–10 透镜 |

**干旱判定**：`isArid(chunk,x,z)` 取该列所在生物群系的 `getModifiedClimateSettings()`，
`temperature > 0.85 && downfall < 0.35`（沙漠/恶地一类）才允许蒸发岩。

## 四、雕刻调色板（`place`）

| 矿种 | 核心带（≤0.55，填充 0.80–0.85） | 边缘带（≤1.0，填充 0.30–0.35） |
|------|----------------------------------|-------------------------------|
| COAL_SEAM | 煤层 70 / 页岩 25 / 油页岩 5 | 页岩 70 / 煤层 30 |
| EVAPORITE | 岩盐 45 / 石膏 35 / 白云岩 20 | 石膏 35 / 白云岩 40 / 页岩 25 |
| OIL_SHALE | 油页岩 65 / 页岩 30 / 煤层 5 | 页岩 60 / 油页岩 40 |

母岩白名单沿用 `hosts()`（28 种地质岩 + 原版花岗岩/闪长岩/安山岩/玄武岩），
因此不会把矿体写进土壤、风化物或玩家建筑。

## 五、与地表线索的关系

`IndicatorFlowerPlacer` 目前只映射铜/金/铅锌/铁四类。煤、盐、油页岩在地表没有专属指示植物，
P7-4 做利用链时再考虑：煤层→地表塌陷/瓦斯、盐→盐碱斑、油页岩→沥青渗出。

## 六、验收

- [x] 新建世界在滨海平原/前陆能挖到与页岩互层的煤层，且成层不悬浮；
- [x] 沙漠下方能找到岩盐与石膏薄层；
- [x] 深部还原页岩中出现油页岩透镜；
- [x] 旧存档重载区块不重复雕刻（`STRATA_DONE` 门控仍然生效）。

## 七、P7-4 利用链

| 产物 | 来源 | 用途 |
|------|------|------|
| `salt`（盐） | `rock_salt_block` 合成拆解 ×9 | 硝皮：盐 + 腐肉 → 皮革；9 盐回压成岩盐块 |
| `shale_oil`（页岩油） | `oil_shale_block` 熔炉干馏（200 tick，经验 0.35） | 燃料 2400 tick；页岩油 + 木棍 → 4 火把 |
| 煤层 `coal_seam` | 世界生成 | 燃料 8000 tick（相当于一个煤炭块） |

实现位置：
- 物品：`ModItems.SALT`、`ModItems.SHALE_OIL`（`simpleItem`）；
- 燃料：`core/ModEventHandlers.onFuelBurnTime` 里追加两个分支；
- 配方：`data/forgeborneodyssey/recipes/{salt_from_rock_salt, rock_salt_block_from_salt, leather_from_salt_curing, torch_from_shale_oil, shale_oil_from_smelting}.json`；
- 贴图：`textures/item/salt.png`（盐堆）、`textures/item/shale_oil.png`（琥珀色油瓶）。

设计取舍：不新增流体与炼油机器——油页岩直接干馏成瓶装页岩油，避免为一格方块引入流体系统；
盐的用途选了"硝皮"，因为本模组已有皮革/兽皮体系，能立刻接上而不用改食物系统。
