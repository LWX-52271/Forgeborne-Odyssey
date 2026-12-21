# 夏朝聚落 B2 技术方案：粟 · 黍 · 稻 · 大豆 作物线

> 日期：2026-12-16　状态：方案定稿，按此实施
> 依据：[XIA_SETTLEMENT_V3_BLOCKKIT.md](XIA_SETTLEMENT_V3_BLOCKKIT.md) B 生产期作物线；接 [SPEC_XIA_SETTLEMENT_B1.md](SPEC_XIA_SETTLEMENT_B1.md) 留下的接口（`WoodTroughBlockEntity` / 石臼 `JOBS`）。

## 一、范围

新增 4 个作物方块 + 8 个物品，并接入 3 条既有链路（三把镰刀、石臼、木槽）。

| 作物 | 方块注册名（中文） | 种子 | 产物 |
|---|---|---|---|
| 粟 | `millet_crop` | `millet_seeds` 粟种 | `millet_grain` 粟粒 |
| 黍 | `broomcorn_millet_crop` | `broomcorn_millet_seeds` 黍种 | `broomcorn_millet_grain` 黍粒 |
| 稻 | `rice_crop` | `rice_seeds` 稻种 | `paddy` 稻谷 |
| 大豆 | `soybean_crop` | `soybean_seeds` 豆种 | `soybean` 大豆 |

不做（本包不涉及）：野外/村庄自然生成（B3）、豆饭/豆酱深加工、田垄上直接种植（田垄是田块边界，作物种在耕地里）、温湿度季节影响。

## 二、作物方块 `XiaCropBlock`

- `extends BushBlock implements BonemealableBlock`；属性 `AGE ∈ 0..7`（`IntegerProperty`），默认 0；方块属性 `mapColor(PLANT).noCollission().randomTicks().instabreak().sound(SoundType.CROP).pushReaction(DESTROY)`。
- 变体由构造参数 `Kind` 枚举给出：`MILlET / BROOMCORN_MILLET / RICE / SOYBEAN`（枚举常量 `MILlET`→`MILLET`），带 `seed/grain` 物品供应器、`grainMin..grainMax = 2..3`、`seedMin..seedMax = 1..2`、生长基数 `growthBase`（粟 25、黍 25、稻 20、大豆 25）、`needsWater`（仅稻 true）。
- 立地：`mayPlaceOn` 只认 `Blocks.FARMLAND`；`canSurvive` 走 `BushBlock` 默认（下方不是耕地就掉）。
- 生长 `randomTick`：`age < 7`、`level.getRawBrightness(pos, 0) >= 9`；稻还要求 `hasNearbyWater(level, pos)`。速度 `f`：基础 1.0；下方耕地每点湿润 +0.75/7；下方 3×3 邻圈（不含下方本身）每块湿润耕地 +0.05，`f` 封顶 1.75。抽随机 `random.nextInt((int)(growthBase / f) + 1) == 0` 时 `age + 1`。
- `hasNearbyWater`：水平 ±4 格、竖直 −1..+1 范围内任一方块 `getFluidState().is(FluidTags.WATER)`（水沟与作物同层或低一层都算）。没有水则稻不推进 `age`，不判枯萎（避免一季绝收）。
- 骨粉：`isValidBonemealTarget = age < 7 && (!needsWater || hasNearbyWater(...))`；`isBonemealSuccess = true`；`performBonemeal` 随机 +2..5 阶段（封顶 7）。
- `isRandomlyTicking = age < 7`。
- 掉落 `getDrops(state, LootParams.Builder)`：成熟（age == 7）→ 产物 `grainMin..grainMax` + 种子 `seedMin..seedMax`；未成熟 → 种子 ×1。随机来源 `params.getLevel().getRandom()`。`getCloneItemStack` 返回该作物种子（创造中键取种）。
- 收割（`harvestWithSickle(ServerLevel, BlockPos center, Player, ItemStack tool)` 静态方法，三把镰刀共用）：遍历 3×3 同层，仅当方块是 `XiaCropBlock` 且 `age == 7` 时：`List<ItemStack> drops = Block.getDrops(targetState, level, targetPos, level.getBlockEntity(targetPos), player, tool)` → `level.destroyBlock(targetPos, false, player)` → 逐个 `Containers.dropItemStack` 掷出；返回收了几株。未成熟作物不碰。

## 三、种子物品 `CropSeedItem`

- `extends ItemNameBlockItem`（放方块走原版 `BlockItem` 逻辑：右键耕地顶面长成 `age = 0` 的作物）。
- 构造 `(Block cropBlock, Item.Properties, String tooltipKey)`；`appendHoverText` 沿用 `TooltipItem` 的 Shift 说明习惯（`tooltip.forgeborneodyssey.shift_for_details`）。
- 其余产物注册：粟粒/黍粒/稻谷用 `tooltipItem(..., 64)`；大豆带食物属性 `nutrition(2).saturationMod(0.4F)`，可生食。

## 四、既有链路接入

- 镰刀（`FlintSickleItem`、`CrudeFlintSickleItem`、`PolishedStoneSickleItem`）：`useOn` 中在 `isGrass` 分支之前加：`state.getBlock() instanceof XiaCropBlock` 时，服务端 `harvestWithSickle(...)`；割到 ≥1 株则 `stack.hurtAndBreak(1, ...)` 并播 `SoundEvents.GRASS_BREAK`（BLOCKS，0.9/1.0）；返回 `InteractionResult.SUCCESS`（点未成熟作物不损耐久）。
- 石臼 `StoneMortarBlockEntity.JOBS` 加三行：`millet_grain` / `broomcorn_millet_grain` / `paddy` 各 ×1，`POUNDS_GRAIN = 4` 下 → `HULLED_GRAIN ×1 + RICE_HUSK ×1`（多件同料原版逻辑按件放大）。大豆不入石臼（留待后续豆制品线）。
- 木槽 `WoodTroughBlockEntity.isFeed` 新增 `MILLET_GRAIN`、`BROOMCORN_MILLET_GRAIN`、`PADDY`、`SOYBEAN`。
- 创造页签：`ModCreativeTabs.ITEMS_TAB` 自动罗列 `ModItems`，无需改动；作物无 BlockItem，`BLOCKS_TAB` 自动跳过。

## 五、美术与模型

- 贴图 16px（`textures/block/`）：每作物 3 张 —— `<crop>_leaf`（青绿茎叶）、`<crop>_ripe`（age ≥ 6 黄绿叶）、`<crop>_grain`（穗/荚：粟黍稻金黄、大豆褐黄）。`textures/item/`：4 张种子 + 4 张产物。
- 方块模型：4 作物 × 8 龄 = 32 个，`models/block/<crop>_stage_<age>.json`；全部用 cuboid 元素（轴对齐；不旋转）。茎、叶、枝用 `#leaf`，穗/荚用 `#grain`（未成熟的穗/荚用 `#leaf`/`#ripe` 表示青穗）。所有面 UV 由 `planar_uv` 生成，1 UV 单位 = 1 像素（B1 规则 0mxpqj5g），全部落在 `0..16`。
- 各作物造型（高度按龄递增，约 AGE0 2px → AGE7 13–15.5px）：
  - **粟**：纤细直立茎，窄叶贴茎轮生；AGE ≥ 4 顶生穗，AGE 6–7 穗粗壮金黄、先上举后逐节外弯下垂（圆柱垂穗）。
  - **黍**：茎略高，叶较宽；AGE ≥ 5 顶生散穗 —— 从茎顶向四周放射出多级小穗分枝，AGE 6–7 米黄。
  - **稻**：多分蘖丛生，细茎窄叶；AGE ≥ 4 数根最高蘖抽穗，AGE 6–7 穗细长、金黄、穗头弯垂。
  - **大豆**：矮株，主茎 + 侧枝；三出复叶（每个叶节三片平展小叶）；AGE ≥ 5 茎节与枝上挂豆荚（细长小盒），AGE 7 荚变褐黄。
- blockstates：`blockstates/<crop>.json`，8 个 `variants`（`"age=0"`…`"age=7"`）各指对应 stage 模型。
- 物品模型：`models/item/<id>.json` 为 `item/generated`，`layer0 = forgeborneodyssey:item/<id>`。
- 生成脚本：`tools/dev/gen_xia_settlement_b2.py`（贴图 + 物品模型 + 32 个方块模型 + blockstates 一次生成、可重跑）。语言键用文件工具单独改。

## 六、代码文件

```
src/main/java/com/lwx/forgeborneodyssey/blocks/XiaCropBlock.java      （含 Kind 枚举、镰刀收割静态方法）
src/main/java/com/lwx/forgeborneodyssey/items/CropSeedItem.java
src/main/java/com/lwx/forgeborneodyssey/core/registration/ModBlocks.java   （+4 作物方块）
src/main/java/com/lwx/forgeborneodyssey/core/registration/ModItems.java    （+8 物品）
src/main/java/com/lwx/forgeborneodyssey/items/tools/FlintSickleItem.java        （+作物收割分支）
src/main/java/com/lwx/forgeborneodyssey/items/tools/CrudeFlintSickleItem.java   （+作物收割分支）
src/main/java/com/lwx/forgeborneodyssey/items/tools/PolishedStoneSickleItem.java（+作物收割分支）
src/main/java/com/lwx/forgeborneodyssey/blocks/StoneMortarBlockEntity.java （JOBS +3）
src/main/java/com/lwx/forgeborneodyssey/blocks/WoodTroughBlockEntity.java  （isFeed +4）
```

## 七、资源文件

- `assets/forgeborneodyssey/blockstates/`：`millet_crop.json`、`broomcorn_millet_crop.json`、`rice_crop.json`、`soybean_crop.json`。
- `assets/forgeborneodyssey/models/block/`：32 个作物模型。
- `assets/forgeborneodyssey/models/item/`：8 个物品模型。
- `assets/forgeborneodyssey/textures/block/`：12 张作物贴图；`textures/item/`：8 张物品贴图。
- `assets/forgeborneodyssey/lang/en_us.json` + `zh_cn.json`：4 个方块名、8 个物品名、4 条种子说明（稻种说明写清「种在耕地、4 格内有水才生长」）、3 条产物说明。
- 不写方块掉落表 JSON（`getDrops` 在代码里给掉落）。

## 八、验收

1. `gradlew reobfJar --daemon` 通过，jar 内含 `XiaCropBlock`/`CropSeedItem` class、4 组 blockstate、32 个模型、12 张方块贴图、8 张物品贴图与物品模型。
2. 创造页「物品」能拿到 4 种子 + 4 产物；手持种子右键耕地上表面长成 `age=0` 作物；耕地上放不住（下方不是耕地则 `canSurvive` 失败）。
3. 生长：8 个阶段模型随 age 逐级升高、颜色由青转黄；稻在没有近水（水平 4 格 / 竖直 ±1）时不长，旁边有水沟（同层或低一层）才长；骨粉只在满足条件时生效。
4. 三把镰刀右键成熟作物：3×3 内成熟的四种作物被割掉并掉产物+种子，未成熟作物不被波及；割到至少一株才损 1 耐久并播草断声；空手/非镰刀破坏按 `getDrops` 给产物或种子。
5. 石臼舂 `millet_grain` / `broomcorn_millet_grain` / `paddy` → `HULLED_GRAIN + RICE_HUSK`，再用磨盘磨净谷 → 面粉；木槽可收四种谷料并显示料堆。
6. UV 核查：32 个作物模型所有面 UV 跨度 = 投影尺寸，0 偏差；每面 UV 在 0..16 内。

## 九、留给后续包

- B1 收尾：畜圈动物到 `wood_trough` 吃这四种料（`WoodTroughBlockEntity.isFeed` 已认）。
- B3 自然村：田块 = 耕地 + 田垄 + 这四种作物 + 近水水沟，生成器直接 `setBlock(作物.defaultBlockState().setValue(XiaCropBlock.AGE, age))`。
- 产出进一步挂钩：粟黍稻可入酿酒（蕖/酒）、大豆可开豆饭/豆酱线。
