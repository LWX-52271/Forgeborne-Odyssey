# 石臼（Stone Mortar）—— 技术方案

> 建立：2026-11-30
> 所属：P8 候选台第 5 项（修正后序号；`docs/TECH_SPEC_NO_CRAFTING_TABLE.md` 第 11 节附录 B）
> 目标：给「舂」这道工序一个工位，落实「臼杵早于旋转磨盘」这条技术顺序。
> 状态：**已实现（2026-11-30，`gradle build` 通过，jar 已出）**；实现细节见 `docs/TECH_SPEC_NO_CRAFTING_TABLE.md` 6.12。

## 一、为什么是石臼（证据）

1. **工艺顺序**：杵臼（臼 + 杵，上下捣击）是新石器到青铜时代最基本的粉碎工具；旋转磨盘（石磨）要到战国才普及。夏代（二里头文化）考古里，石杵、石臼与磨盘、磨棒并存，但**脱壳与舂粉靠杵臼**是主体。模组现在的 `quern`（石磨盘）直接吃小麦出面粉，等于跳过了「舂」这一步。
2. **模组内的空白**：`docs/TECH_SPEC_NO_CRAFTING_TABLE.md` A.1 表格第 506 行已写明「捣 | herb_poultice | 草纤维 + 花，石锤捣碎（工具入格）；**以后若建石臼则迁过去**」——草药敷料现在借石锤在网格里完成，是明确的迁移债。
3. **稻壳的来路**：`rice_husk` 目前只有「手持刀具右键成熟作物有几率掉落」一条来源，舂谷该是它最自然的来路；`rice_husk` 与 `rice_husk_char` 已经是既有燃料链，不需要新造。

## 二、方案对比

| 方案 | 做法 | 评价 |
|---|---|---|
| A | 并进磨石（`grindstone` 加「干磨 / 舂打」两套动作） | 磨石是「加水研磨」，臼是「干捣」，两套动作挤一个方块会让状态机与贴图都乱；且磨石已经承担磨刃、磨沙、磨石灰岩 |
| **B（采用）** | **独立方块 `stone_mortar`，无 GUI，多料位 + 捣击计数** | 一个方块一件工具，职能单一；料位表可继续加「捣矿」「捣纤维」 |
| C | 只加面板配方（草纤维 + 花 → 草药敷料） | 违反「台要有独有能力」；舂谷没有面板可言 |

## 三、职能（臼只做「上下捣」的活）

| 料（臼里） | 捣几下 | 产出 |
|---|---|---|
| 小麦 `minecraft:wheat` ×1 | 4 | **净谷 `hulled_grain` ×1 + 稻壳 `rice_husk` ×1** |
| 草纤维 `grass_fiber` ×2 + 花（`minecraft:small_flowers`）×1 | 5 | 草药敷料 `herb_poultice` ×1 |

- **净谷 → 面粉改由磨盘磨**：`QuernBlockEntity.getGrindResult` 里「小麦 → 面粉 ×2」换成「净谷 → 面粉 ×2」。这就是「臼杵早于磨盘」：不舂谷，磨不出粉。磨盘其余四条（骨 → 骨粉、骨块 → 骨粉、砂块 → 细砂、石灰岩 → 磨光石灰岩）不动。
- 臼**不收**矿石与碎块：矿石破碎仍走石砧 + 石锤（那条路已经有粒度与重选口径），臼不重复。
- 臼**不收**骨料：磨盘已经给骨粉，臼再给就是重复工位。

## 四、交互（全右键，无 GUI）

| 手上 | 臼里 | 结果 |
|---|---|---|
| 可捣的料 | 未满（≤3 件）且与该臼现有料同一组合 | 放进一件，报「臼里：n 件」 |
| 可捣的料 | 换一种料会破坏现有组合 | 拒收，报「臼里是别的料，先取空」 |
| 空手 | 有料 | 捣一下，报「舂：n/N」；满 N 下出料（输出掉在臼旁） |
| 空手潜行 | 有料 | 把料原样取回（捣击数清零） |
| 空手 | 空臼 | 报「臼里空着」 |

- 常量：`MAX_CHARGE = 3`（最多三件料）、`POUNDS_GRAIN = 4`、`POUNDS_POULTICE = 5`；NBT 存 `Charge`（列表）与 `Pounds`。
- 每捣一下播 `STONE_HIT`，并从臼口甩两点料屑（`ItemParticleOption`，用第一件料的贴图）。
- 拆方块把臼里的料原样掉出。

## 五、常量与文件清单

新增文件：

| 文件 | 说明 |
|---|---|
| `blocks/StoneMortarBlock.java` | 方块本体，`SHAPE = Block.box(0,0,0,16,9,16)`，`STONE / strength(1.8F,6.0F)`，无朝向 |
| `blocks/StoneMortarBlockEntity.java` | 料位、捣击计数、`poundTable` |
| `client/render/StoneMortarRenderer.java` | 在臼口画出臼里的料（最多 3 件），无动画 |
| `client/jei/MortarRecipe.java` / `MortarRecipeCategory.java` | JEI 分类 `mortar_pounding` |
| `assets/.../textures/item/hulled_grain.png` | 净谷贴图（16×16） |
| `assets/.../models/block/stone_mortar.json` 等 | 方块模型（臼体 + 斜靠的杵）、物品模型、blockstate、loot table |
| `data/.../recipes/handcraft/stone_mortar.json` | 建造：圆石 ×3 + 地表圆石块 ×2，building，80 tick |

改动文件：

| 文件 | 改动 |
|---|---|
| `core/registration/ModBlocks.java` | `STONE_MORTAR` + `STONE_MORTAR_BLOCK_ENTITY` |
| `core/registration/ModItems.java` | `STONE_MORTAR_ITEM`、`HULLED_GRAIN` |
| `quality/ItemMassRegistry.java` | `hulled_grain` 2.0 g |
| `blocks/QuernBlockEntity.java` | 删「小麦 → 面粉」，加「净谷 → 面粉 ×2」 |
| `client/ClientEventHandler.java` | 注册臼的方块实体渲染器 |
| `client/jei/JeiPlugin.java` | 磨盘条目改用净谷；新增臼分类、用途说明、催化剂 |
| `lang/zh_cn.json` / `en_us.json` | 方块名、物品名、产物名、动作栏、JEI |
| `docs/TECH_SPEC_NO_CRAFTING_TABLE.md` | 新增 6.12；状态行；候选台第 4 项标 ✅ |
| 删除 `recipes/herb_poultice_crafting.json` | 迁到臼里（已在 HEAD，可 `git checkout` 恢复） |

## 六、风险与回退

1. **面粉入口变深一站**：以前磨盘吃小麦，现在要先舂。早期若没臼就做不出面团与煎饼——臼的建造配方只有圆石与地表圆石块，P1 面板「搭建」页就能做，成本低于磨盘，不会卡死。
2. **旧存档**：方块状态与方块实体都是新增，不涉及旧 NBT 迁移；磨盘里若正卡着小麦，取出即按新规则算（不再可磨）。
3. **回退**：`git checkout -- src/main/resources/data/forgeborneodyssey/recipes/herb_poultice_crafting.json` 恢复草药敷料旧配方；`QuernBlockEntity.getGrindResult` 把净谷那行改回 `Items.WHEAT` 即恢复旧面粉入口。
