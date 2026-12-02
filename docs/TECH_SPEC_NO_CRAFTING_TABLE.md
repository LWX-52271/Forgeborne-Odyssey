# 弃用合成台（No Crafting Table）—— 施工计划

> 建立：2026-11-27
> 状态：一期已落地；P0 配方归位表已完成（附录 A/B）；P1 徒手面板、P6 手工配料、P4 碎片回炉（铜进熔炼炉、金银进火塘，三条碎片配方已拆）、P7 木工墩（劈柴/剖板/削棍，六条木活网格配方已拆）、P5 石作形状（石块上砧整板/台阶/矮墙，39 条形状与拼块配方已拆）、P8 磨石（敲出的斧坯与水湿磨刃，骨针/鱼钩/光刃石斧改磨石出）、P8 陶轮（快轮成型四件陶器，泥量定器型）、P8 织机（草纤维上经织草布 straw_cloth，六份一匹，草甲三件改用它）、P8 草席（三匹布两股绳缝成一领可睡的薄席）、P8 制革槽（树皮调单宁液泡干皮出鞣革，草木灰碱法退场）、P8 石臼（谷子舂成净谷再去磨粉，捣药迁出网格）已实现（已编译通过），P2 待点单
> 一句话：把「合成台」从模组里彻底拿掉，配方按史实归位到徒手面板与各时代操作台。

## 0. 新会话怎么接手

1. 先读完本文件第 1–5 节（口径、审计、已改动、基础设施地图），不要重新审计一遍。
2. 看第 6 节工作包表的**状态列**，只做用户点的那一项，不要顺手把别的包一起做。
3. 动任何配方前先看第 8 节「已知坑」，至少第 1 条（碎片链路）和第 3 条（背包 2×2）。
4. 不跑 gradle。编译打包由用户自己做（一次 2–6 分钟，他嫌慢）。改完用 JSON 解析 / code_check 自查，然后报告改了哪些文件、行为怎么变。
5. 书稿改动必须中英双语同步：`assets/forgeborneodyssey/patchouli_books/tutorial_guide/{zh_cn,en_us}/`。

## 1. 背景与用户原话

用户原话（2026-11-27）：**「我感觉合成台在我的硬核科技模组里是一个非常超模的东西，非常不合理」**

追问方向时用户回：**「我想还原现实的硬核」** —— 细节数值由我按真实工艺定，不再逐项追问。

本模组（forgeborneodyssey，Forge 1.20.1）的既有教义：能「手搓」的只有冷加工（打制、研磨、钻、锯）；熔化、聚合、烧结、合金化必须过热工设备并消耗燃料与时间。合成台违反这条教义的根源不是某几条配方，而是**整张表零边际成本**：随便摆几格、1 tick 出结果、不耗料不耗时、不需要任何工具。

## 2. 已确认的口径（三项，不再重问）

| # | 问题 | 决定 |
|---|------|------|
| 1 | 网格拆掉后配方在哪儿结算 | **不建通用台。历史上真有的操作台就做那个台；纯徒手的活走「面板」**（用户原话） |
| 2 | 背包 2×2 手搓格 | **一起关掉**（mixin `InventoryMenu`） |
| 3 | 原版 `minecraft:crafting_table` 方块 | **方块留着但不可获得、右键无效**（不动注册表） |

配套定性：面板 = 摊在手上的活（捻绳、绑扎、缝线、剥皮、修整、切分、手工配料）；操作台 = 需要台面/模具/火/砧的活。

## 3. 现状审计（2026-11-27 实测）

- `data/forgeborneodyssey/recipes` 共 **155** 条；其中 **147** 条在合成网格结算，**134** 条连工具都不需要。
- 类型分布：`crafting_shaped` 88、`crafting_shapeless` 40、`tool_shapeless` 12、`fluid_container_shapeless` 6、`tool_shaped` 1、`forging` 4、`smelting` 2、`campfire_cooking` 1、`mold_joining` 1。
- 三类问题：
  1. **绕过整条工序**：腐肉+盐→皮革（已删）、3 碎片→坯料（无火；铜那条已于 P4 拆除，炉子改按克收碎片，金银两条暂留——见 6.3）。
  2. **该有工序却与工序站并列**：金属斧/剑无绑定料一秒成器（已修）、兽皮四件无针无线（已修）、石斧与敲石面板并列。
  3. **表格自身零门槛**：原版 `crafting_table` 配方未删（已覆盖为 2 木板 + 1 绳）。

## 4. 一期已落地（2026-11-27，纯数据，未编译）

| 文件 | 改动 |
|------|------|
| `data/minecraft/recipes/crafting_table.json`（新增） | shapeless：2× tag `minecraft:planks` + 1× `forgeborneodyssey:fiber_rope` → `minecraft:crafting_table` |
| `data/forgeborneodyssey/recipes/fiber_rope_crafting.json` | 改 shapeless：3× `grass_fiber` → `fiber_rope`（原 3×1 竖列；当时解掉「表格→绳→表格」死锁）。**P1 已改为 `handcraft/fiber_rope.json` 并删除此文件** |
| `data/forgeborneodyssey/recipes/leather_from_salt_curing.json` | **删除**（盐+腐肉→`minecraft:leather`）。皮革仍有野牛掉落 1–3 |
| 6 条装柄配方 | `copper/gold/silver_axe_crafting`、`wrought_copper/gold/silver_sword_crafting` 改 shapeless 并多消耗 1× `fiber_rope` |
| 兽皮 4 件 `hide_*` | 改 `forgeborneodyssey:tool_shaped`，tool=`N`（`bone_needle`，不消耗）+ 消耗 1× `sinew_thread`；图案 chestplate `["LSL","LNL","LLL"]`、helmet `["LSL","LNL"]`、leggings `["LLL","LSL","LNL"]`、boots `["LNL","LSL"]` |
| 书稿 `survival_basics.json`（zh_cn + en_us） | 搓绳改手捻、新增「支起案子」、护甲页写骨针筋线 |

验证：14 个改动文件 JSON 全部解析通过；全库仅新文件引用 `minecraft:crafting_table`；原版皮革甲配方本就是死配方（`result: minecraft:air`）。

## 5. 基础设施地图（行号于 2026-11-27 核对，会漂移）

**自定义配方类型** — `src/main/java/com/lwx/forgeborneodyssey/core/registration/ModRecipes.java`
- `forging`(:32) `tool_shaped`(:45) `tool_shapeless`(:58) `fluid_container_shapeless`(:71) `mold_joining`(:89, `SimpleCraftingRecipeSerializer`)，注册入口 `ModRecipes.register(IEventBus)`(:96)
- 实现类在 `recipe/`：`ForgingRecipe` `ToolShapedRecipe` `ToolShapelessRecipe` `FluidContainerShapelessRecipe` `MoldJoiningRecipe`
- `ToolShapedRecipe.java`：`extends ShapedRecipe`，tool 字符必须在 `key` 里（Serializer :94-102 校验），`getRemainingItems` 对每个匹配 toolIngredient 的格子返回一份拷贝（:35-44）。含义：**工具必须真的放进格子**，且 ≤2 宽 / ≤4 件时背包 2×2 也会结算。

**mixin** — `src/main/resources/forgeborneodyssey.mixins.json` 已存在，新 mixin 直接加类即可。

**已有的台（方块，`ModBlocks.java`）**
- 敲石：`surface_cobblestone_block`(:145)
- 石砧四种：`quartzite_anvil`(:218) `quartz_sandstone_anvil`(:219) `coarse_sandstone_anvil`(:220) `basalt_anvil`(:221)
- 火与炉：`fire_pit_block`(:243) `pit_furnace`(:246) `pit_kiln`(:249) `kiln_ash_pile`(:259) `roasting_pile`(:262) `smelting_furnace`(:273) `xia_furnace`(:284) `tar_kiln`(:372) `charcoal_ring`(:386) `grate_block`(:309) `fire_mouth`(:303) `kiln_lid`(:306)
- 皮与灰：`drying_rack`(:294) `lime_pit`(:297) `hide_frame`(:300)
- 研与储：`quern`(:412) `storage_pot`(:419) `grass_basket`(:426)
- 范与模：`ceramic_ingot_mold`(:432) `cast_mold`(:444)
- 结构件：`shaft_frame`(:459) `tunnel_support`(:462)

**已有的界面（新手搓面板的样板）**
- `KnappingScreen`（敲石面板，最有参考价值）、`MoldCarvingMenu/Screen`（母模雕刻，多份料+工具选择）、`AnvilMetalSelectionMenu/Screen`、`GrassBasketMenu/Screen`、`StoragePotMenu/Screen`、`GuideBookScreen`、`StructurePanelScreen`；注册在 `ModMenuTypes.java`

**关键数值**
- `ItemMassRegistry.java`：坯料 90 g(:107)、碎片 **缺省** 4 g(:113；砧上掉的碎片实际带 NBT 重量)、`bronze_scrap` 20 g(:129)、`fiber_rope` 4 g(:336)
- `MoltenMetal.java:64`：`SCRAP_PURITY = 92`
- `SmeltingFurnaceBlockEntity.java`：`scrapTypeOf` 只认 `BRONZE_INGOT`/`BRONZE_SCRAP`(:355-360)、回炉料每件按 700 g(:140)、`scrapUsefulCopper = count*7/10`(:419-421)、`addCopperIngot` 每锭 +800 g(:427)
- `AnvilBlockEntity.java:140`：注释明确「金属碎片不允许放置在石砧上，因为它们无法再次锻造」

**教学链顺序** — `TutorialTaskHandler.java:45-99`
`PICK_UP_STONE → KNAP_STONE → CUT_GRASS → MAKE_ROPE(fiber_rope) → MAKE_HAMMER → MINE_COPPER → BUILD_FIRE_PIT → FORGE_COPPER_AXE`

**运行时删配方的手法（可复用）** — `events/VanillaToolHandler.java`
`ServerStartedEvent` 里反射拿 `RecipeManager` 的 `recipes`/`byName` 两个 Map，删 `minecraft:charcoal` 与全部原版工具配方；同时 cancel 手持原版工具时的 `BlockEvent.BreakEvent` 与右键事件。

## 6. 工作包

| ID | 工作包 | 复杂度 | 依赖 | 状态 |
|----|--------|--------|------|------|
| P0 | 配方归位表（128 条逐条判给面板/某台，单列「需新增的台」） | M | — | ✅ 见附录 A/B |
| P1 | 徒手面板（无网格 GUI + 新配方类型） | L | P0 | ✅ 见 6.1 |
| P2 | 关闭背包 2×2 手搓格 | S | **P1 之后** | ⬜ |
| P3 | 废掉原版合成台方块（放置拒绝 + 右键无效） | S | P2 同期 | ⬜ |
| P4 | 碎片回炉（熔炼炉按克收铜碎片 + 火塘按克收金银）+ 拆 3 条碎片→坯料 | M | — | ✅ 见 6.3 / 6.4 |
| P5 | 形状类配方搬迁（slab/stairs/wall/拼块 → 砧/磨石） | M | P0 | ✅ 见 6.6 |
| P6 | 手工配料搬迁（配泥/灰浆/陶浆/颜料 → 面板或灰池） | S | P1 | ✅ 见 6.2（9 条，3 条卡流体语义） |
| P7 | 木工（木板/木棍/木器：持斧劈木 vs 面板） | M | P0 | ✅ 见 6.5 |
| P8 | 新增历史操作台（逐台单点：磨石 / 陶轮 / 织机 / 制革槽 / 石臼 / 案） | S–L | P0 | 🟡 磨石、陶轮、织机、草席、制革槽、石臼已做（见 6.7–6.12），案待点 |
| P9 | JEI 分类 + 书稿中英 + 教学链同步 | M | P1 + 至少一个搬迁包 | ⬜ |
| P10 | 收尾清理（死配方、创造标签、advancements 引用） | S | P2 + P3 | ⬜ |

**推荐顺序**：P0 → P1 →（P4 并行）→ P5/P6/P7 → P2+P3（同一批断电）→ P8 逐台 → P9 → P10。

**P2/P3 是断电开关**，必须等替代工位能跑之后再上；先断电等于让模组在开发期不可玩。

### P0 配方归位表
不写代码。读全部配方，逐条判定：徒手 / 敲石 / 石砧 / 火塘 / 坑炉 / 窑 / 熔炼炉 / 竖炉 / 灰池 / 皮架 / 晾架 / 磨盘 / 范铸 / 需新增台。产出本文件附录表格 + 「需新增的台」清单。不做 P0，后面的包只能凭感觉分配。

### P1 徒手面板
像敲石面板那样从世界打开，但没有网格：列出此刻手上能做的活，玩家点选，输入从背包/双持取用，带工时与动作栏进度（报「3/4 件」「还差 2 秒」这类具体数）。新增配方类型（或给 tool_* 加 panel 变体），承载捻绳、绑扎、缝线、剥皮、修整、切分、手工配料。

#### 6.1 P1 实现（2026-11-27，未编译）

**配方类型** `forgeborneodyssey:handcraft`，JSON：

```json
{ "type": "forgeborneodyssey:handcraft", "category": "twisting",
  "ingredients": [{"item": "forgeborneodyssey:grass_fiber", "count": 3}],
  "tool": {"item": "forgeborneodyssey:flint_knife"},
  "result": {"item": "forgeborneodyssey:fiber_rope", "count": 1},
  "ticks": 60, "weight": 4.0 }
```

- `category` 九选一：`handle` 装柄 / `binding` 绑扎 / `sewing` 缝制 / `twisting` 捻线 / `weaving` 编织 / `molding` 泥塑 / `dividing` 分装 / `washing` 淘洗 / `building` 搭建；未知值落到第一页。
- `tool` 可选，**只验存在、不消耗**（对应旧 `tool_shapeless` 的 `tool:"N"`）。
- `ticks` 是工时（20 tick = 1 秒），`weight` 可选，产出定克重（`QualityHelper.setWeightGrams`）。
- 判定与结算都在服务端重算（`util/Handcrafting.java`），客户端只发配方 id：**不信任客户端背包状态**。
- 用料可以写成 `{"tag": "minecraft:logs", "count": 1}`。`Ingredient` 解 tag 后只剩一串物品、tag 名会丢，所以 `HandcraftRecipe.Requirement` 额外带着 tag 名一起走网络；面板优先显示 `gui.forgeborneodyssey.tag.<命名空间>.<路径>`（`minecraft:logs` → 「任意原木」、`minecraft:planks` → 「任意木板」、`forge:tools/knives` → 「任意小刀」、`forgeborneodyssey:fine_sand` → 「细砂」），翻不到才退回 tag 里第一件的名字。（2026-11-28：此前只报第一件，木工墩在面板上看着像只认深色橡木——实际判定一直是整条 tag，橡木/云杉/白桦都能做。）

**入口**：按键 `V`（`key.forgeborneodyssey.handcraft`，可在按键设置改），不挂物品、不挂方块。面板 `isPauseScreen()=false`，与敲石面板同一张 `panel_tile.png` 画风。

**界面**：九页签横排 + 6 行可视列表；行内「图标 + 名字 + ×数量 + 用料列（草纤维 2/3）+ 工时 3s」；右上「✓ 只看够做」开关默认开；标题与开关之间是**搜索框**（2026-11-28 加：跨全部页签按产物名 / 产物 id / 页签名 / 用料名与 tag 做包含匹配，搜索时不受「只看够做」限制，最多 24 字；`HandcraftScreen#query` + `matches()`）；底部空闲显示「本页 N 条 · 能做 M 条（共 K）」，忙碌显示进度条 + 「还差 N 秒」。点可用行开始做，走满才发包；料不齐点行会响并提示「料不齐」，不会误扣料。

**已迁移的 5 条**（旧 `*_crafting.json` 已删除，git 可恢复）：

| 旧文件 | 新文件 | 页签 | 工时 |
|---|---|---|---|
| `fiber_rope_crafting` | `handcraft/fiber_rope` | twisting | 60 |
| `fiber_rope_with_whorl_crafting` | `handcraft/fiber_rope_with_whorl`（tool=陶纺轮） | twisting | 40 |
| `sinew_thread_crafting` | `handcraft/sinew_thread`（tool=燧石刀） | sewing | 60 |
| `handle_stone_hammer_crafting` | `handcraft/handle_stone_hammer` | handle | 80 |
| `copper_axe_crafting` | `handcraft/copper_axe` | handle | 100 |

书稿 `entries/stone_tools.json`（zh_cn + en_us，assets 与 data 两份）里「带柄石锤」的 `patchouli:crafting` 页已改成文字页，写明按 V 开面板；其余 84 条仍在网格，等 P6/P7 迁。

#### 6.2 JEI 分类（2026-11-28）

P1 面板上线后，这批配方在 JEI 里一条也看不到——JEI 只认它自己注册过的类别。补法：

- `client/jei/HandcraftRecipeCategory.java`（新）：`RecipeType.create(MOD_ID, "handcraft", HandcraftRecipe.class)`；2×2 用料格（最多 4 条，按 `Requirement.count` 画数量角标，tag 用料按解出来的物品集显示）、箭头、产物格；工具格用 `RecipeIngredientRole.CATALYST`（不消耗，不能算成会少掉的材料）；产物下方写「耗时 x.x 秒」，左上角写页签名（复用 `gui.forgeborneodyssey.handcraft.tab.<category>`），底部一行「按 V 打开面板」。
- `JeiPlugin`：`registerCategories` 加一个实例；`registerRecipes` 用 `Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(ModRecipes.HANDCRAFT_RECIPE_TYPE.get())` 取数据包配方（与石砧锻造同一套写法，**不要**在客户端手拼列表）。
- 催化剂：面板不挂方块也不挂物品（按键 V 打开），所以这一类没有催化剂，只能从 JEI 左侧分类栏进。
- 顺带补了木工墩、磨石两张说明页（`carpentry_stump_usage.desc` / `grindstone_usage.desc`，中英各一份），把潜行右键装料/取料、斧劈 3 板或 4 柴、小刀削 2 棍、磨石 16 点水与 6/4 下产物写清；这两个方块此前在 JEI 里完全没有词条。

**6.2.1 加工台要有配方页，不能只有说明（2026-11-28，用户原话「JEI中不应该只是在信息中有描述，应该有配方」）**

审计后确认：`tool_shaped` / `tool_shapeless` / `fluid_container_shapeless` 都 `extends` 原版 Shaped/ShapelessRecipe、`getType()` 返回 `RecipeType.CRAFTING`，本来就在 JEI 原版合成页里；`mold_joining` 由 `MoldAssemblyRecipeCategory` 覆盖。真正的空白是**没有任何配方 JSON、纯代码流程产出**的那批：磨石、木工墩（以及绷皮架、浸灰池，尚未做）。它们此前只有 `addIngredientInfo` 的一段说明，玩家看不到「什么料 + 什么工具 → 出什么」。

补法（两张页子，规则手抄自方块代码，改数值时两边都得改）：

- `client/jei/GrindstoneRecipeCategory.java` + `GrindstoneRecipe.java`：`RecipeType.create(MOD_ID, "grindstone_processing", GrindstoneRecipe.class)`；左列料 + 右列工具（`CATALYST`，磨完还在手上），一条箭头，产物格，标「磨 N 下」+ 红字「得先注水」；四条与 `GrindstoneBlockEntity#outputFor` 一致（斧坯+燧石片/刀头 6 下、骨头+刀头/燧石片 4 下，骨料出 2 件）。
- `client/jei/CarpentryStumpRecipeCategory.java` + `CarpentryStumpRecipe.java`：`RecipeType.create(MOD_ID, "carpentry_stump_processing", CarpentryStumpRecipe.class)`；三条（剖板 / 整根劈柴 / 削棍），潜行那条在用料格下写「潜行右键」；条数取 `CarpentryStumpBlockEntity.CHOPS_FOR_*`，产物数取 `BOARDS_PER_LOG` / `FIREWOOD_PER_LOG` / `STICKS_PER_BRANCH`（**不要写字面量**，否则改数值页面不改）。
- 两张页都用 `Ingredient` 当用料（`ItemTags.LOGS` / `ItemTags.PLANKS` / `forge:tools/axes` / `forge:tools/knives`），所以「任意原木」会自己轮换，不像手写标签那样只露深色橡木。数量大于 1 时靠 `addCountedIngredient` 把候选栈逐件 `copy()+setCount()`（JEI 只按 ItemStack 画数量角标）。
- `JeiPlugin`：`registerCategories` 各加一实例；`registerRecipes` 用 `GrindstoneRecipeCategory.buildRecipes()` / `CarpentryStumpRecipeCategory.buildRecipes()`（无配方 JSON，不能从 RecipeManager 取）；`registerRecipeCatalysts` 把 `ModBlocks.GRINDSTONE` / `ModBlocks.CARPENTRY_STUMP` 挂上，右键方块在 JEI 里能直接翻到。
- 同一原则又补了两个多步台：`AbstractProcessingRecipeCategory`（模板：最多两格用料 + 一格工具 + 最多两件产物 + 次数/秒数 + 底部提示）+ `ProcessingRecipe`（记录），子类 `LimePitRecipeCategory`（刮过的皮 + 生石灰 → 浸灰皮，`SOAK_TICKS/20` 秒）、`HideFrameRecipeCategory`（生皮 + 刮刀 → 刮过的皮 `SCRAPES_NEEDED`；干皮 + 脂肪 → 软革 `OIL_RUBBINGS`；软革 + 筋线 + 骨针 → 皮囊 `STITCHES_NEEDED`）。催化剂挂 `ModBlocks.LIME_PIT` / `ModBlocks.HIDE_FRAME`。
- 仍未做（同样只有说明）：焦油窑 `TAR_KILN`、烘焙堆 `ROASTING_PILE`、坑炉 `PIT_FURNACE`、下窑 `XIA_FURNACE`。

**6.2.2 剩下四个台子也补上配方页（2026-11-28，用户 m01129「行」）**

四个台子的产物差异很大，拆成两类写：

- 物品→物品的（继续用 `AbstractProcessingRecipeCategory` + `ProcessingRecipe`）：
  - `client/jei/RoastingPileRecipeCategory.java`：`"roasting_pile_processing"`，三条 —— 铜硫化物（`RoastingPileBlockEntity#isRoastableCopper` 那 14 件）→ 铜精矿、方铅矿 → 铅精矿、顶上压住（`reducing`）→ 烧结矿团；翻的次数取 `MAX_TURNS`。物料组用 `BuiltInRegistries.ITEM.stream().filter(判定方法)` 现建，**判定方法一改，页面自动跟着变**，不再手抄清单。
  - `client/jei/TarKilnRecipeCategory.java`：`"tar_kiln_processing"`，两条 —— 桦树皮 → 焦油 + 草木灰、木柴 → 木炭 + 草木灰；这一页的「几块」不是秒数（实际烧多久取决于玩家何时开封），所以新增 `processing.pieces` 词条。
- 产物是流体的（把 `ProcessingRecipe` 加第 8 个组件 `@Nullable FluidStack fluidOutput`，静态工厂 `ProcessingRecipe.molten(...)`；模板 `AbstractProcessingRecipeCategory` 在 `setRecipe` 里 `slot.addFluidStack(fluid, amount)`、`draw` 里多画一个产物槽）：
  - `client/jei/PitFurnaceRecipeCategory.java`：`"pit_furnace_processing"`，一条 —— 可用矿（直接问 `PitFurnaceBlockEntity#acceptsOre`，硫化物/硅质矿被它挡掉）+ 柴 → `MoltenMetal.INGOT_MB` mB 铜水，标 `HOLD_MIN_COPPER`（1080℃）。
  - `client/jei/XiaFurnaceRecipeCategory.java`：`"xia_furnace_processing"`，一条 —— 铜精矿 + 木炭（`Items.CHARCOAL`，项目没有自己的炭物品）→ 铜水，标 `SMELT_TEMPERATURE`（1120℃）。
- `JeiPlugin`：`registerCategories` 四个实例、`registerRecipes` 四行静态 `recipes()`、`registerRecipeCatalysts` 挂 `ROASTING_PILE` / `TAR_KILN` / `PIT_FURNACE` / `XIA_FURNACE`。
- 新增词条：`processing.turns`（翻 %s 次）、`processing.celsius`（%s℃）、`processing.pieces`（%s 块），加上四页各自的分类名、模式名、提示，中英各 20 条。
- 数值一律取方块里的 `public static final`，页面不写字面量；液体量取 `MoltenMetal.INGOT_MB = 80`（一锭的量），真实出多少看玩家往埚里放了几份料，提示里写明了。

### P6 手工配料搬迁
> 配泥、灰浆、陶浆、颜料从网格搬到面板「泥塑」页；含水的（灰浆/熟石灰/面团）留给灰池扩或给 handcraft 加流体字段。

#### 6.2 P6 实现（2026-11-27，未编译）

**已搬进面板 9 条**（`category` 一律 `molding`，旧 `*_crafting.json` 已删除）：4 条颜料配方在 HEAD 里（`git checkout` 可恢复）；`mold_clay` / `daub` / `wet_mud_sheet` 三变体这 5 条从未提交过，只能按本表重写回去（内容就是下表这几行）。

| 新文件 | 料 | 产出 | 工时 |
|---|---|---|---|
| `handcraft/mold_clay` | 原生黏土团 + tag `forgeborneodyssey:fine_sand` + 草木灰 | 范料 ×2 | 80 |
| `handcraft/daub` | 原生黏土团 + 草茎纤维 | 抹泥 ×2 | 60 |
| `handcraft/wet_mud_sheet` | 粉砂 + 细砂 | 湿泥片 ×2 | 40 |
| `handcraft/wet_mud_sheet_from_ash` | 粉砂 + 草木灰 | 湿泥片 ×2 | 40 |
| `handcraft/wet_mud_sheet_from_grass` | 粉砂 + 草茎纤维 | 湿泥片 ×2 | 40 |
| `handcraft/red_plaster` / `black_plaster` / `yellow_plaster` / `dark_red_plaster` | 对应赭石 + 熟石灰 + 草木灰 | 颜料 ×1 | 80 |

**未搬 3 条（卡在流体语义）**：`dough_crafting`、`slaked_lime_crafting`、`lime_mortar_crafting` 都是 `fluid_container_shapeless`——水容器只扣水、不消耗容器（`fluid_ingredient` 1~2 + tag `forgeborneodyssey:water_containers`）。handcraft 目前没有流体字段，硬搬会把水桶当料吃掉。两条出路：①给 handcraft 加 `fluid` + `container` 字段（面板显示「水桶 → 空桶」）；②把灰池扩成拌浆台——但 `LimePitBlockEntity` 现只有 `soakTicks` 计时器和 `SOAK_TICKS=1200`，没有物品库存、没有收水逻辑，等于新写一台，不属于 S 级顺手活。

**未搬（归其它工作包）**：`temper_grog` 是 `tool_shaped`（石砧上敲），归附录 A.3；`lime_mortar_cobblestone` / `lime_mortar_stone_bricks` 是砌筑动作，归 P8。

**书稿**：`entries/pit_kiln.json`（zh_cn + en_us，assets 与 data 共 4 份）里「范料」页从 `patchouli:crafting` 改成文字页，写明按 V 开面板、翻「泥塑」页、一次出 2 份。

### P4 碎片回炉
熔炼炉收金属碎片，按实际克重攒成铜料，再把 3 条「碎片→坯料」网格配方拆掉。**必须先补回炉再删配方**，否则碎片刻度成死物（石砧明确不收）。

#### 6.3 P4 实现（2026-11-27，未编译）

**计划书的两个假设被实测推翻**：
1. **碎片不是固定 4 g**。`ItemMassRegistry.java:113` 的 4.0 g 只是注册表缺省；`AnvilBlockEntity.java:1746-1788 handleForgingFailure` 给碎片写 NBT 重量：原物重量的 40%~50%、随机 1~2 片（90 g 坯料失败 → 18~45 g/片）。只有无 NBT 的碎片（珠子崩渣、教程奖励、创造拿的）才按 4 g 记。所以「3 片→坯料」对砧上的碎片其实接近不亏，只有小渣才是爆赚口子。
2. **炉子没有金银流道**。`MoltenMetal` 只有 COPPER / TIN / LEAD / BRONZE，`scrapTypeOf` 的 700 g/件也只对青铜件有意义；金/银碎片无处可去。

**实际做法**：
- `SmeltingFurnaceBlockEntity` 新增 `FRAGMENT_PART_G = 120`、`fragmentGramG`（未满一份的克数）、`fragmentParts`（已折份数）与 `isCopperFragment/addFragment/fragmentMassG/fragmentGramG/fragmentParts/takeFragmentStacks`。碎片按 `QualityHelper.getWeightGrams(stack)` 记重（不足 1 g 回退 4 g），累计满 120 g 折一份铜料（与一份焙砂同重）。
- 接入点：`chargeMassG()` 计入 `fragmentGramG + fragmentParts*120`；`hasCharge/hasSmeltableCharge`；混炼 `oreCopper` 与 `splitYield` 分母各加 `fragmentParts`；`consumeAlloyCharge` 清零；`removeAllCharge/dropContents` 退料；`saveAdditional/load` 存 `FragmentG/FragmentParts`；`visualOreLevel` 计入份数。
- 交互：`SmeltingFurnaceBlock` 新增「3f. 铜碎片」分支（要先有坩埚，与铜粒同理），动作栏报「碎铜攒在埚里：%s/%s 克，已折 %s 份铜料」。
- 拆配方：`copper_fragment_recycle_crafting.json` 已删（无任何书稿/成就引用）。
- 文案：`item.forgeborneodyssey.copper_fragment.tooltip` 中英各加一句「可在熔炼炉里攒着化：一百二十克折一份铜料」。

#### 6.4 P4 收尾：金银回收炉台（2026-11-27，未编译）

金银不进熔炼炉——那炉子只有铜、锡、铅三条流道，前面已经写过；而 `FirePitBlockEntity` 本来就是「软金属站」（坯料→软化坯料），所以把回炉台定在**火塘**，自洽且不新开方块：
- `FirePitBlockEntity` 新增 `PRECIOUS_BILLET_G = 90`（与 `ItemMassRegistry` 里坯料 90 g 对齐）、`PRECIOUS_MELT_TICKS = 240`、`PRECIOUS_CAP_G = 180`（一口塘最多攒两块坯料的量），以及 `goldGramG/silverGramG/preciousMeltTicks/preciousMetal` 四个状态与 `isPreciousFragment/preciousMassG/addPreciousFragment/goldGramG/silverGramG/takePreciousStacks`。
- 化开：塘里空着、正在烧、且某种金属攒够 90 g 时，每 40 刻响一声 `LAVA_POP`，240 刻后把 90 g 折成一块该金属坯料放进塘里（`QualityHelper.setWeightGrams(billet, 90)`），玩家自己拿钳子夹出来。
- 交互：`FirePitBlock` 在放置分支前插一条「金银碎片」分支（不占塘里的格子、不磨钳子，仍需塘里有燃料，与其它放置一致），动作栏报「碎金/碎银攒在塘里：x/90 克」；**蹲下空手右键**把塘里没化的碎料倒回去（一片最多 45 g，按克均分，总量守恒）；拆掉火塘也会把碎料全部倒出来。
- 拆配方：`gold_fragment_recycle_crafting.json` 与 `silver_fragment_recycle_crafting.json` **已删**——碎片链路现在完全断在网格之外，三条回收配方全部不见。
- 文案：金银碎片 tooltip 中英各补「可在火塘里攒着化：九十克折一块坯料」；新增 4 个 firepit 动作栏键。
- 已知取舍：现实中金银熔点 ~1000 ℃，明火塘得靠强制鼓风；这里不另做风箱要求，否则又是一台设备——写到书稿里时只能算「灰塘里用炭火慢慢化」。

#### 6.5 P7 实现：木工墩（2026-11-27，未编译）

分工口径：**有工具的活给台，纯徒手的装配给面板**。劈柴、剖板、削棍要斧和刀，落在一张真的台（木工墩）上；井框、支架、木钳、长木钳是「削好的料拼起来」，留徒手面板。

**木工墩 `carpentry_stump`**（无 GUI，右键交互；`blocks/CarpentryStumpBlock.java` + `blocks/CarpentryStumpBlockEntity.java`）：

> **选择框（2026-11-28 改）**：`getShape` 在有料（`FILLED=true`）时返回 `SHAPE_WITH_ITEM`（1..15 × 0..16），没料时仍是 `SHAPE`（0..13）；`getCollisionShape` 始终 `SHAPE`。原因：渲染出来的原木/韧枝高到 1.0 格，若选择框只到 13/16，玩家瞄着画出来的那截木头射线打不中方块，只能点墩身才能交互。碰撞不变，所以还能从上面走过矮墩子。
>
> **材质跟着原木走（2026-11-28 加）**：方块状态多一个 `EnumProperty<Wood> WOOD`（OAK/SPRUCE/BIRCH/JUNGLE/ACACIA/DARK_OAK/MANGROVE/CHERRY/CRIMSON/WARPED）。**1.20.1 没有 `StringProperty`（已被移除），必须用 `EnumProperty` + `StringRepresentable`**。颜色链路：`Handcrafting.perform` 扣料前从用料里找那根原木 → `CarpentryStumpBlock.woodOfLog`（去 `stripped_` 前缀、去 `_log/_wood/_stem/_hyphae` 后缀）→ `stampWood` 写 NBT `StumpWood` → `getStateForPlacement` 搬到方块状态；拆下来时 `getDrops` 把状态写回物品，所以摆第二次颜色不会掉。模型侧：`blockstates/carpentry_stump.json` 十个 `wood=xxx` 变体（键可以只写一部分属性，`filled` 不用重现），十个变体模型各只是一个 `parent` 指向 `block/carpentry_stump` + 覆盖 `side`/`top`/`particle` 三张贴图，**直接引用原版 `<wood>_log` / `<wood>_log_top`，零新美术**。 **2026-11-28 改：物品也按木头分成了十件**（`carpentry_stump` 当橡木 + `carpentry_stump_spruce` … `_warped` 九件，`StumpBlockItem` 覆写 `getDescriptionId()` 返回 `item.forgeborneodyssey.carpentry_stump_<wood>`），所以背包图标、名字、创造选项卡都对得上；`woodOfStumpItem(ItemStack)` 从物品反推木头，`itemFor(Wood)` 给回去，`getDrops` 用 `BlockItem#getBlock() == this` 匹配（十件共用一个方块，**不能再用 `asItem()` 反查**），`Handcrafting` 产物直接换成对应那件的 `new ItemStack`，`StumpWood` NBT 整条链路已删。老存档里的 `carpentry_stump` 按橡木算。
> **配方改成每种木头一条（2026-11-28 再改）**：`recipes/handcraft/carpentry_stump_<wood>.json` 十份，用料分别是 `minecraft:<wood>_logs`（绯红/诡异用 `crimson_stems`/`warped_stems`），产物直接写对应那件墩子。原来那条认 `#minecraft:logs` 的通配方已删，`Handcrafting` 里「按原木换产物」的代码也一并删掉——**选哪种木头就在面板里点哪一行**，面板十行各带图标与名字，不会因为背包里有好几种原木而替玩家猜。

| 手上拿着 | 墩上有 | 结果 |
|---|---|---|
| 空手 + 潜行 | 任何料 | 把料取回来（不潜行只给一句提示） |
| 斧（`AxeItem` 或 `forge:tools/axes`） | 原木 | 剖成**同种木板料 ×6 + 柴 ×1**（板料三条在面板里拼木板方块 ×2，一根原木正好四块板） |
| 斧 + 潜行 | 原木 | **整根劈成柴 ×4** |
| 刀（`forge:tools/knives`） | 韧枝 | **木棍 ×2** |
| 原木 / 韧枝 + 潜行 | 空 | 卡上墩（非创造扣 1 件；不潜行只给一句提示） |
| 原木 / 韧枝 + 潜行 | 已有料 | 不动墩上的东西，发 `stump.occupied` 提示（否则手里这块会被当成方块贴在墩顶） |

- 数量常量：`BOARDS_PER_LOG = 6`、`FIREWOOD_PER_LOG = 4`、`STICKS_PER_BRANCH = 2`；板料按原木名推导（去 `stripped_` 前缀与 `_log/_wood/_stem/_hyphae` 后缀拼 `plank_strip_<wood>`，十件物品在 `ModItems` 里），**认不出原木的退回柴 ×4**，不让人白劈。木板方块不再由墩子直出：`recipes/handcraft/planks_from_strips_<wood>.json` 三条板料拼两块板，一根原木六条料 → 四块板，与原版持平（2026-11-28 改）。
- 状态存在方块实体里（`Stored` 一个 NBT 键），`dropContents()` 在拆方块时把料倒出来；斧与刀每次消耗 1 点耐久。
- **放料/取料都在潜行右键下（2026-11-28 改）**：普通右键拿原木碰墩子不再上料，只发 `stump.sneak_place` 提示；空手普通右键不再取料，只发 `stump.sneak_take` 提示。这样右键墩子不会误卡料/误取料。斧劈与刀削仍是普通右键，斧劈的潜行仍是「整根劈柴」——两者手上拿的东西不同，不会撞车。
- **「潜行 + 手上有物品」时原版不叫方块（2026-11-28 修）**：`ServerPlayerGameMode#useItemOn` 里 `flag1 = 潜行 && 手上有物品`，为真就整个跳过 `Block#use` 直接走物品的 `useOn`——手拿原木蹲着点墩子，那块原木被当方块贴到墩顶上（磨石浇不了水、火塘浇不灭同因）。修法：`events/BlockInteractionHandler#onRightClickBlock` 在两端都给这些方块 `event.setUseBlock(Result.ALLOW)`，把方块那一半按回来，判定仍留在各自 `use` 里；被点名的方块见 `wantsSneakUse(...)`（木工墩、磨石、火塘）。客户端也得按回来，否则客户端先自己放一块，服务端不改方块 → 幽灵方块。
- 无新贴图：模型用 `minecraft:block/oak_log` 与 `oak_log_top` 拼成墩身 + 顶盖。
- **产物不进世界了（2026-11-28 改）**：斧劈与刀削的产物原来 `Containers.dropItemStack` 丢在 `pos.getY() + 0.9`，正好落在墩顶上站着，与 `client/render/CarpentryStumpRenderer` 画的「料卡在墩上」叠在一起——玩家会以为料没处理成功。现在统一走 `handOver(player, products)`：先 `Inventory#add` 塞背包，塞不下才 `player.drop` 丢在玩家脚下（墩顶永远是干净的）。
- **「墩上有没有料」另存一份方块状态（2026-11-28 改）**：`CarpentryStumpBlock.FILLED`（`filled`）由方块实体在每次料变时用 `level.setBlock(...)` 回写，`CarpentryStumpRenderer` 开头先看这个属性，为 `false` 就直接不画。原因是客户端手里那份方块实体数据不可靠时，渲染器会拿旧内容物一直画（削完树枝墩上还留着一根）。让方块状态当闸门，最坏也是「该画没画」，不会再出现「清空了还画着」。`blockstates/carpentry_stump.json` 里 `filled=false` / `filled=true` 两个变体都指向同一个模型；旧存档靠 `onLoad()` 按 `storedItem` 回填一次。
- **附：`level.sendBlockUpdated` 确实会推方块实体数据（反编译实证）**：`ChunkHolder` 的批量下发里，每个变更点先发 `ClientboundBlockUpdatePacket`，再 `if (state.hasBlockEntity())` 调 `be.getUpdatePacket()` 广播给跟踪该区块的玩家。所以只要方块实体覆了 `getUpdatePacket()` 并在改料后调一次 `sendBlockUpdated`，客户端就会 `load()` 到新内容——不需要手动按距离发包。
- **木屑粒子（2026-11-28 加）**：四个动作各配一层：斧劈原木（按被劈的那根料发 `ItemParticleOption(ParticleTypes.ITEM, ...)`，12 粒；整根劈柴 16 粒、飞得更开，再补 3 粒柴）、刀削韧枝（8 粒韧枝碎屑 + 2 粒木棍）、潜行放料（4 粒）、空手取料（5 粒），都从 `y = 14/16`（墩面）起。只能用 `ServerLevel#sendParticles`（`Level` 上没有这个方法），所以 `chips(...)` 里做了 `instanceof ServerLevel` 守卫；粒子栈一律在扣料之前 `copy()`，否则 `Inventory#add` 会把它 setCount(0) 变成空气。
- **斧劈要连敲几下（2026-11-28 改）**：一斧子出板的时代结束。`CarpentryStumpBlockEntity` 记 `chops`（NBT `Chops` / `ChopFuel`），剖板 `CHOPS_FOR_BOARDS = 4`、整根劈柴 `CHOPS_FOR_FUEL = 5`；`addChop(intoFuel)` 每下 +1（存目标，换目标归零），到数才 `splitLog` 出料。每一下：`hurtAndBreak(1, ...)`、`AXE_STRIP` 音高 `0.95F - 0.07F * done`（逐下变闷）、木屑 `4 + done` 粒（越是最后越密）；没敲满走 `ActionBarGate` 发 `stump.chopping`（「斧劈中… 3/4 下」）。进度**只存方块实体**，不进方块状态、不发客户端——渲染样子不跟进度变，玩家背包里那根料也没被动过。插入/取回/劈完/刀削/方块被拆都会 `resetChops()`。
  - 取舍：每下扣 1 点耐久，一根原木 4~5 点（木斧 59 点 ≈ 12 根）；嫌贵就把 `hurtAndBreak` 那行改成 `done == need` 时扣一次。

**迁进徒手面板的 5 条**（`recipes/handcraft/`）：

| 配方 | 页签 | 料 | 产出 | ticks |
|---|---|---|---|---|
| carpentry_stump | 搭建 | `minecraft:logs` ×1 | 木工墩 ×1 | 60 |
| shaft_frame | 搭建 | `minecraft:logs` ×6 | 井框 ×12 | 120 |
| tunnel_support | 搭建 | `minecraft:planks` ×3 | 支架 ×4 | 100 |
| wooden_clamp | 装柄 | `minecraft:stick` ×2 | 木钳 ×1 | 60 |
| long_wooden_tongs | 装柄 | `flexible_branch` ×2 + `fiber_rope` ×1，tool = `forge:tools/knives` | 长木钳 ×1 | 80 |

木工墩自己也在面板里做（否则先有鸡还是先有蛋）；`tunnel_support` 的料从原版的 `oak_planks` 放宽到 `minecraft:planks`。

**删掉的网格配方（6 条）**：`firewood_crafting`、`shaft_frame_crafting`、`tunnel_support_crafting`、`stick_from_branch_crafting`、`long_wooden_tongs_crafting`、`wooden_clamp_crafting`。

**书稿**：`stone_tools.json` 的木钳页、`charcoal_kiln.json` 的第一步页都改成了文字页（教玩家「原木/韧枝卡上木工墩，斧劈或刀削」）。

**已知取舍**：① 仓库里没有「楔」这个物品，潜行斧当楔用；要真的楔与锤，等 P8 的木工细分再说。② 原版 `stick` 已于 2026-11-29 禁掉（`data/minecraft/recipes/stick.json`，`forge:conditional` + 假 modid `forgeborneodyssey_no_vanilla_stick`），木棍只剩「韧枝 + 刀」一条路；原版 `planks` 仍是 2×2 网格，等断电（P2/P3）。③ 木工墩没有挖矿标签，与石磨盘一致，暂不做。

#### 6.6 P5 实现：石作形状（2026-11-28，未编译）

分工口径：**石块上砧，按工具分工整形状**——石凿剖板、青铜凿出台阶、石锤夯成矮墙。石板/台阶/矮墙是同一块石头的三种整法，靠手上的工具区分，不必各开一台。

| 手上拿着 | 砧上 | 敲几次 | 结果 |
|---|---|---|---|
| 石凿 | 可凿石块 | 2 | 石板 ×2 |
| 青铜凿 | 可凿石块 | 3 | 台阶 ×2 |
| 石锤 | 可凿石块 | 3 | 矮墙 ×2 |

- 命名推导（`AnvilBlockEntity.shapeOf`）：把方块 id 末尾的 `_block` 去掉，再拼 `_slab` / `_stairs` / `_wall`；查不到对应物品就**不可凿**（`isShapeable` 判空）。因此 `chlorite_rock_block` → `chlorite_rock_slab`、`geo_limestone` → `geo_limestone_slab`、`lime_concrete` → `lime_concrete_slab` 全部自动成立，不必维护材料表。
- 一块石头整一块，每块出 `SHAPE_OUTPUT = 2` 件；每次敲击仍过 `PlayerStrengthManager.getForgingEfficiencyMultiplier`，没力就白挥并报「手臂太累」，与雕刻同一条规则。
- 进度存方块实体（`ShapeCount` / `ShapeKind` 两个 NBT 键），换料清零；凿子每下扣 1 点耐久并给锻打经验。
- **磨光石灰岩改走磨石**：`geo_limestone` 在石磨盘上磨一次得 `polished_limestone_block`（`QuernBlockEntity.getGrindResult`）。磨面是磨出来的，不是拼花拼出来的。

**搬进面板的 2 条**：`rock_salt_block`（盐 ×9 → 岩盐块，泥塑页，80 tick）、`bricks`（烧砖 ×4 → `minecraft:bricks`，搭建页，60 tick）。

**删掉的网格配方（37 条）**：`recipes/rock_variants/` 整个目录共 37 个文件——36 条形状配方（12 材料 × 板/台阶/墙）+ `polished_limestone_block_crafting`；另加 `rock_salt_block_from_salt.json`、`fired_brick_block_crafting.json`，合计 39 个文件。全部在 git 索引里跟踪，可 `git cat-file` 取回。

**顺手发现的死配方**：那 36 条里有一半是坏的——`limestone/shale/marble/gabbro/quartzite/sandstone` 六种材料的 18 条配方写的是 `forgeborneodyssey:<rock>_block`，但仓库里根本没有这个 id（真名是 `geo_<rock>`），所以这 18 条配方在 JEI 里是空图标、永远合不出东西。删掉它们本来就是该做的清理，不是损失。

**未动、留给 P8 的 4 条**：`limestone_rubble_to_block`（9 碎石胶结成块，要灰浆）、`lime_concrete_crafting` / `lime_mortar_cobblestone_crafting` / `lime_mortar_stone_bricks_crafting`（都吃 `lime_mortar` 物品，是砌筑不是形状）。

#### 6.7 P8 实现：磨石（2026-11-28，未编译）

方块 `forgeborneodyssey:grindstone`（磨石），无 GUI，全靠右键：

| 手上 | 磨石上 | 结果 |
|---|---|---|
| 水桶 / 装着水的皮水袋·陶水罐 + 潜行 | 任意 | 浇湿，够磨 16 下（水桶换空桶，容器扣 250 mB 水不消失） |
| 尸骨 | 空 | 把骨料放上去 |
| 燧石刀头 | 尸骨 | 磨 4 下 → 骨针 ×2 |
| 燧石片 | 尸骨 | 磨 4 下 → 骨鱼钩 ×2 |
| 空手 | 石斧坯 | 磨 6 下 → 磨光斧头（180 g） |
| 空手 + 潜行 | 有料 | 把料取回 |
| — | 磨石干着 | 磨不动，报「先浇水」 |

- 常量：`WET_MAX=16`、`STROKES_BONE=4`、`STROKES_AXE_HEAD=6`、`WET_WATER_MB=250`；NBT 存 `Stored` / `Strokes` / `Wet`；拆方块掉料。
- **补上断链**：`stone_axe_head` / `polished_axe_head` 之前**没有任何产出口径**，整条石斧链是死的。现在三段接通：敲石面板新第 5 页签「斧」（`TOOL_AXE=4`、`TOOL_COUNT=5`、`TAB_KEYS` 追加 `axe`）敲出 `stone_axe_head`（200 g）→ 磨石磨成 `polished_axe_head` → 徒手面板「装柄」页 `polished_axe_head + birch_tar + fiber_rope + stick` 装成 `polished_stone_axe`。
- 新增面板配方 2 条：`handcraft/grindstone`（`geo_sandstone`×1 + `fine_sand`×2，building，100 tick）、`handcraft/polished_stone_axe`（handle，120 tick）。
- 删除 4 条网格配方：`bone_needle_crafting`、`bone_fish_hook_crafting`、`polished_stone_axe_crafting`、`stone_axe_crafting`（四条都在 HEAD 里，`git checkout` 可恢复）。书稿无一处引用这四条。
- **已知取舍**：①磨料不另耗砂——磨石本体已经用细砂做过，磨时不再扣（要更硬核可加「每 N 下耗 1 细砂」）。②浇水要潜行，与木工墩「潜行 = 特殊动作」保持一致。③骨料只认 `minecraft:bone`，角、牙暂时没有料。④磨石与木工墩一样没有挖矿标签。

#### 6.8 P8 实现：陶轮（2026-11-29，未编译）

方块 `forgeborneodyssey:pottery_wheel`（陶轮），无 GUI，三个动作全在右键：

| 手上 | 轮上 | 结果 |
|---|---|---|
| 范料 `mold_clay` | 泥未满 | 按上一份（最多 5 份），报「往轮心按上一份泥：n/5」 |
| 空手 | 有泥 | 蹬一下轮、提拉一下，报「蹬轮提拉：1/3」 |
| 空手潜行 | 有泥 | 把还没成形的泥整团刮回（成整份 `mold_clay`） |
| 空手 | 空轮 | 报「轮上空着，先拿泥按上去」 |

- 成型靠**泥量定器型**，不靠界面点选（`PotteryWheelBlockEntity.productFor`）：1 份 → 弹丸×8、2 份 → 纺轮、4 份 → 水罐、5 份 → 储物罐；3 份这种尴尬量报「拉不成规整器型」，泥留着让玩家自己再加或刮掉。
- 常量 `MAX_CLAY=5`、`PULLS_NEEDED=3`；NBT 存 `Clay` / `Pulls`；每提拉一下播 `WOOD_HIT` 并甩两点泥屑（`ItemParticleOption`，拍面用范料自己的贴图）。
- 成型直接掉在轮旁（`Containers.dropItemStack`），接既有链：晾晒架晾干 → 竖穴窑烧成器。
- **不上轮的东西**：坩埚、吹管、浇包、锭模、砖仍走捏制（`MoldCarvingMenu` 的陶坯行）——轮上做不出方器，耐火土也不该被甩成薄胎；捏制的四条圆形陶器行保留，作为没建轮时的粗陶路子。
- 建造：面板配方 `handcraft/pottery_wheel`（`minecraft:planks`×2 + `surface_cobblestone_block`×1，building，100 tick）。
- 资源：`blockstates/pottery_wheel.json`、自建模型（木盘＋立轴，贴图全用原版 `dark_oak_log`）、物品模型、loot table。
- **轮盘会转**：`client/render/PotteryWheelRenderer.java` 在 `ClientEventHandler.onClientSetup` 里注册，按住方块中心绕 Y 轴整块转着画（`getRenderShape` 因此改成 `INVISIBLE`，否则静态模型会和转盘叠在一起穿模；注意 `BlockRenderDispatcher#renderSingleBlock` 开头就判 `INVISIBLE` 直接返回，所以几何是 `getBlockModel(state)` + `tesselateBlock` 自己铺的）；轮上有泥才转，约 2 秒一圈，拉成器型（泥归零）就停下——这本身就是「拉完了」的反馈；泥也按份数大小画在盘面上，低头就能看见还剩几份。
- **已知取舍**：①转动角度取 `level.getGameTime()`，不额外同步网络（泥量变化本来就会同步），所以多人下所有人看到的转速一致但不是严格连续动作；②快轮薄壁没有减重（产物仍按注册表 80/40 g）；③泥是即时按上去的，没有「揉泥排气」这道前置（气孔炸胎暂未模拟）。

#### 6.9 P8 实现：织机（2026-11-29，未编译）

方块 `forgeborneodyssey:loom`（织机，踞织机造型：立柱 + 上下卷轴 + 竖直织面，无 GUI），三个动作全在右键：

| 手上 | 经架上 | 结果 |
|---|---|---|
| 草纤维 `grass_fiber` | 未满 6 份 | 挂上一份上经，报「把草纤维绷上经架：n/6 份」 |
| 空手 | 纤维 ≥2 份 | 织一纬，报「一纬一纬织：n/3」；满 3 纬织成一匹织草布 `straw_cloth` |
| 空手 | 纤维不足 2 份 | 报「经架上的纤维不够：先拿草纤维再绷几份」 |
| 空手潜行 | 有纤维 | 把还没织完的纤维整把取回（纬数一并作废） |

- **织机的价值在唯一产出**（2026-11-29 改）：织机只出 `straw_cloth`（织草布），草甲三件全从它裁，面板做不出来——这才是它存在的理由（旧版「省料折扣」被用户判为职能不合理）。成本 `FIBER_PER_WEAVE(2) × WEAVES_NEEDED(3) = 6` 份草纤维一匹。常量 `FIBER_PER_WEAVE=2`、`WEAVES_NEEDED=3`、`MAX_FIBER=6`；NBT 存 `Fiber` / `Wefts`；拆方块掉料。
- 织机只管织布：`straw_bale` 退回面板手捆（只当燃料）；草甲三件改用 `straw_cloth`，草编篮仍草捆 + 绳，投石索仍草纤维。
- 建造：面板配方按木板分十件 —— `handcraft/loom_oak.json` … `loom_warped.json`（`minecraft:<wood>_planks`×2 + `minecraft:stick`×4 + `fiber_rope`×2，building，100 tick），做出来就是那种木头的织机。所以织机是「有斧与木工墩之后」的台子，早期仍走面板手捆。
- 编织页 6 条：`straw_bale`（草纤维×9，120 tick，纯手捆燃料）、`grass_helmet`（织草布×3 + 绳×2，80）、`grass_chestplate`（织草布×1 + 绳×4，100）、`grass_leggings`（织草布×3 + 绳×4，100）、`grass_basket`（干草捆×2 + 绳×2，60）、`sling`（草纤维×3，40）。
- 删除 6 条网格配方：`straw_bale_crafting`、`grass_helmet_crafting`、`grass_chestplate_crafting`、`grass_leggings_crafting`、`grass_basket_crafting`、`sling_crafting`（六条都在 HEAD 里，`git cat-file -p HEAD:<path>` 可恢复）。书稿无一处引用这六条。
- 资源：`blockstates/loom.json`（十木种 × 四朝向 = 40 个变体）、模型（**2026-11-29 重画：在 Blockbench 里建的 8 个部件**——两根通高立柱、顶梁当卷经轴、底梁当卷布轴、两端摇柄、横在柱间织面之前的综杆、绷在上下两轴之间的竖直织面）、物品模型、loot table。
  - 建模链路：`tools/dev/bb_build_loom.py` 走 Blockbench 桥（8787）在 BB 里建方块 → `export_project` 导出 java_block → `tools/dev/bb_model_post.py` 把占位贴图映射成 `minecraft:block/oak_planks` / `white_wool`、补 `parent` 与 display、去掉 uv 噪声 → `tools/dev/model_coplanar_check.py` 查同向共面（0 对）→ `tools/dev/preview_block_model.py` 出预览图（现在会沿 `parent` 链找几何，变体模型也能直接预览）。
- **朝向与碰撞箱（2026-11-29 修）**：方块带 `FACING`（`BlockStateProperties.HORIZONTAL_FACING`），放置时取 `context.getHorizontalDirection().getOpposite()`，让竖直织面（北面 −Z）正对放下的玩家；`blockstates/loom.json` 每木种给 y=0/90/180/270 四个朝向。碰撞箱随朝向换四个盒：北 `(0,0,4)-(16,16,8)`、南 `(0,0,8)-(16,16,12)`、东 `(8,0,0)-(12,16,16)`、西 `(4,0,0)-(8,16,16)`——只覆盖深 4 格的立柱与上下轴，不再是旧的 `16×13×16` 整块；模型高 16，碰撞箱也到 16。
- **木种换材（2026-11-29 加）**：与木工墩同一套做法——方块只有一个 `loom`，`WOOD` 枚举属性（`oak/spruce/birch/jungle/acacia/dark_oak/mangrove/cherry/crimson/warped`，复用 `CarpentryStumpBlock.Wood`）决定用哪张木板贴图；物品按木种分十件（`loom`、`loom_spruce`…`loom_warped`，`LoomBlockItem` 的 `getDescriptionId()` 走 `item.forgeborneodyssey.loom_<wood>`）；`models/block/loom_<wood>.json` 各自 parent 基础模型、只覆盖 `"0"` 贴图为 `minecraft:block/<wood>_planks`（织物 `"1"` 恒为 `white_wool`，十个木种都一个色）；`getDrops`/`getCloneItemStack` 按 `WOOD` 换成对应那件，拆下来不会变回橡木。
- **JEI（2026-11-29 补）**：新增分类 `loom_weaving`（`LoomRecipeCategory`，`LoomRecipe(fibers, weaves, product)`）——一条「草纤维 ×6 → 织草布 ×1」，份数与纬数直接读 `LoomBlockEntity.MAX_FIBER / WEAVES_NEEDED`，不另抄数字；页脚写「每纬 2 份，满 3 纬织成一匹」与「草甲三件都从织草布上裁，布只有织机出得来」；十种木头的织机都作催化剂，另挂 `jei.forgeborneodyssey.loom_usage.desc` 用途说明（上经 / 织 / 取回 / 用途四步）。
- **已知取舍**：①没有踏板与综片动画，织一纬只报进度、不掉丝缕；②草布只有 `straw_cloth` 一级，没有粗布/细布分级；③草甲因织机（木板×2 + 棍×4 + 绳×2）而前移一步，没建织机拿不到草甲，但草甲本就是可有可无的早期护具；④放弃压纬降品质（quality 即 weight，见 6.9）。

#### 6.10 P8 实现：草席（2026-11-29，未编译）

方块 `forgeborneodyssey:straw_mat`（草席）——织草布拼缝而成的一领薄席，铺在地上能躺下过夜。这是「织机织出宽幅织物面」这条思路的第一个成品：布是料，席是物。

- **为什么继承 `BedBlock`**：原版 `Player#startSleeping` 要先看方块自己的 `isBed(...)` 为真（`BedBlock` 覆写成 true），重生点校验也只认 `BedBlock`；自己从 `Block` 起写就等于重做睡姿、重生点、叫醒整套逻辑。
- **席占两格（头 + 脚）**：史蒂夫躺下本身就要占两格，一格席躺不下一个人（2026-11-29 用户判「不太合理」后从单块改成两格）。placement 与配对拆除**全部交给父类**：用户点的那格是 `part=foot`（`getStateForPlacement` 只把 `FACING` 设成玩家朝向），`BedBlock#setPlacedBy` 再往 `pos.relative(FACING)` 铺 `part=head`；拆任一半时 `updateShape` 把另一半变空气（生存下只掉一件，创造下 `playerWillDestroy` 顺手清另一半）。`getConnectedDirection(state)` 的语义：`HEAD → FACING.getOpposite()`，`FOOT → FACING`。
- **右鍵点哪格都行**：`use` 一开头先把 `PART != HEAD` 的点击挪到 `pos.relative(FACING)` 的头那一格再走后续（睡姿朝向与重生点都记在头上），这正是原版床的做法。
- **铺法**：只能铺在方块顶面（`getStateForPlacement` 里 `getClickedFace() != Direction.UP` 返回 null）；而且**两格都得有地面**：头那一格 `canBeReplaced` 且 `pos.below()` 顶面 `isFaceSturdy(UP)`，脚那一格同理——任一条不满足就返回 null 不耗物品。这是以前「一领当两领」刷法的正解：不再事后靠 `canSurvive` 拆掉多余的半张，而是放置前就不让放。`canSurvive` 与 `neighborChanged`（底下方块被挖走 → `destroyBlock(pos, true)`）仍然保留。
- **睡觉**：右键时依次过三道门——`OCCUPIED` 已占报 `message.forgeborneodyssey.straw_mat.occupied`；非主世界（`!level.dimensionType().natural()`，即下界/末地）报 `message.forgeborneodyssey.straw_mat.cannot_sleep`；白天且无雷雨报原版 `block.minecraft.bed.no_sleep`。过门后调 **`player.startSleepInBed(pos)`**（不是 `startSleeping`），返回的 `Either<BedSleepingProblem, Unit>` 左边就把原因翻成原版文案（`not_safe` / `obstructed` / `too_far_away` / `no_sleep`）；右边成功则 `OCCUPIED=TRUE` 并播 `SoundEvents.WOOL_PLACE`（草席没有床的弹簧声）。
- **为什么必须走 `startSleepInBed`**：javap 实证 `ServerPlayer#startSleeping` 只重置 `TIME_SINCE_REST` 统计再转 `Player#startSleeping`；真正调 `ServerLevel#updateSleepingPlayerList()`（→ `SleepStatus.update(players)` → `announceSleepStatus` → 夜深时 `areEnoughSleeping/areEnoughDeepSleeping` → `wakeUpAllPlayers`）的是 `ServerPlayer#startSleepInBed` 的末尾。直接 `startSleeping` 等于没告诉服务器「有人在睡」，夜里永远跳不到天亮，人也起不来——症状就是「睡不醒」。
- **拆席会叫醒人**：`onRemove` 在 `new AABB(pos).inflate(3.0)` 里找 `getSleepingPos()` 等于本格**或其另一半**的玩家并 `stopSleeping()`（另一半由 `getConnectedDirection(state)` 算），不然人会停在睡姿对着空气。
- **外形**：碰撞箱 `Block.box(0, 0, 0, 16, 2, 16)`——2 像素厚，走过去不用跳，也看得出是「铺的」不是「摆的」；`MapColor.COLOR_ORANGE`、`strength(0.4F)`、`SoundType.GRASS`、`noOcclusion()`、`ignitedByLava()`。`blockstates/straw_mat.json` 覆盖 `facing × part × occupied = 16` 个变体（全指 `block/straw_mat`，按 `facing` 给 y=0/90/180/270）；方块模型是一个 `[0,0,0]-[16,2,16]` 的六面同贴图元素——**上/下皮面用 `uv [0,0,16,16]`，四个侧面必须用 `uv [0,14,16,16]`**（只取贴图底部两行草绳边）：侧面是 16×2 的窄条，`uv` 是相对面自身的 0–16 坐标、不按面实际像素缩放，写成 `[0,0,16,16]` 会把整张 16×16 压进 2 像素高，看上去就是“纹理被压扁”；物品模型是 `item/generated` 单层，直接用方块贴图。
- **继承 BedBlock 必须自己改回来的四点**（每一条不改都会看得出来；签名均已用 `javap` 对 `forge-1.20.1-47.2.0_mapped_official_1.20.1.jar` 核过）：
  1. `getRenderShape` → `RenderShape.MODEL`。原版床固定返回 `ENTITYBLOCK_ANIMATED`，靠 `BedRenderer` 画木头与被褥；不改就什么都不显示（客户端找不到对应的方块实体渲染器）。
  2. `newBlockEntity()` → `null`（`Block`/`BlockBehaviour` 在 1.20.1 里没有 `hasBlockEntity()` 可覆，`hasBlockEntity()` 其实在 `BlockBehaviour$BlockStateBase` 上，覆不了）。床的方块实体只存床单颜色喂给 `BedRenderer`，但它的类型是 `BlockEntityType.BED`——只要实体存在，`BedRenderer` 就会在席的位置画一整张床；`newBlockEntity` 返回 null，原版就创建不出这个实体。
  3. `fallOn` 改回全额摔伤（`causeFallDamage(fallDistance, 1.0F, level.damageSources().fall())`）：父类把伤害打了个对折，薄席不该是免费坐垫。
  4. `updateEntityAfterFallOn` 覆成空方法：原版床会把人**弹起来**（床是蹦床），草席不该弹。

  注：`setPlacedBy` / `updateShape` / `playerWillDestroy` 现在**都调 super**——两格席就是要父类那套“放一格补齐另一格、拆一半连带另一半”的行为；早先单块版把这三条全部按住，结果 `setPlacedBy` 多铺的半张床因为无支撑被 `canSurvive` 拆掉并**掉一件**，成了刷物品路（2026-11-29 实踩，改成两格后自然消失）。
- **构造要一个 `DyeColor`**：`BedBlock(DyeColor, Properties)` 是唯一构造子，传 `DyeColor.YELLOW` 即可——它只喂给 BedRenderer，而草席已经不走那条渲染路径。
- **贴图**：`tools/dev/gen_straw_mat_texture.py` 生成 16×16 人字纹草席（每 4 行换一次织向，一条斜股四像素从暗到亮，股与股靠亮度断崖分开；外圈一像素草绳收边，内侧压暗一格作厚度）。
- **配方**：面板「缝制」页 `handcraft/straw_mat.json`——织草布 ×3 + 纤维绳 ×2，80 tick，`weight` 320.0（三匹布 240 g + 两股绳）。织机仍只出布，席是拿布去缝的，所以织机多了一层向下游的价值，但没有被塞成万能台。
- **已知取舍**：①睡姿高度仍是原版 `+0.6875`，人会在两像素席面上浮空一点（原版床是 0.5625 床面）；②草席不挡雨、不给盖顶判定，屋顶那层语义还没有；③席只有草一级，没有苇席/竹席/皮褥分级；④一领席占两格，拆任一半整领回收为**一件**物品（与原版床一致）。

#### 6.11 P8 实现：制革槽（2026-11-29，未编译）

方块 `forgeborneodyssey:tannery_vat`（制革槽，无 GUI），把「干皮 → 鞣革」从网格配方搬到台子上。**史实口径的修正**：旧配方 `tanned_leather_crafting` 用 3 份草木灰当鞣剂，那是碱法（烂皮/脱毛用的），不是鞣；真正的植鞣是树皮里的单宁，所以这台子以树皮起药液。

| 手上 | 槽里 | 结果 |
|---|---|---|
| 水桶 / 装满水的皮水袋 / 陶水罐 | 空槽 | 注满一槽清水，报「注满一槽清水，可以投树皮了」 |
| 树皮（tag `forgeborneodyssey:tannin_bark`） | 清水槽，手上 ≥4 块 | 投入 4 块树皮调出一槽单宁液（够泡 6 张皮），播 `SAND_PLACE` |
| 树皮 | 清水槽，手上不足 4 块 | 整批不动，报「调一槽药液要 4 块树皮，你手上只有 n 块」 |
| 干皮 `dried_hide` | 单宁液、没泡着皮 | 一次把手上全部按进槽里（最多 4 张，受药液余量限制） |
| 空手 | 泡着皮、未熟 | 报「皮子在药液里泡着：还差 n 秒」 |
| 空手 | 泡着皮、熟了 | 起出鞣革（按张数一次给），药液额度已用尽则自动回清水阶段 |
| 空手潜行 | 任意 | 报全状态「药液 a/b 张 · 泡着 c/d 张 · 还差 n 秒」 |

- 常量（`TanneryVatBlockEntity`）：`TAN_TICKS=2400`（两分钟）、`BARK_PER_BATH=4`、`MAX_HIDES=4`、`HIDES_PER_BATH=6`；清水量 `TanneryVatBlock.WATER_NEEDED=1000` mB。NBT 存 `Liquor` / `Hides` / `Soak`。
- **一槽药液泡六张皮**：投皮时按张数扣 `liquor`，泡完六张药液见底、自动退回清水阶段，得重新投树皮——这就是「一锅药液的寿命」；泡不满六张的药液仍留在槽里可以续泡。
- 阶段由方块状态 `STAGE` 表示（0 空 / 1 清水 / 2 单宁液 / 3 泡皮），`blockstates/tannery_vat.json` 改成 multipart：槽帮按 `wood` 状态给十张贴图（橡木复用 `tannery_vat`，其余 `tannery_vat_<wood>` 以它为父模型、只换 `#0`），液面单拆一个薄片模型 `tannery_vat_water`（`water_still`）；`tannery_vat_liquor` 以水面模型为父、把 `#1` 换成 `mud`。`stage=1` 叠水层、`stage=2|3` 叠药液层。
- **十种木板十件物品**：方块仍只有一个 `tannery_vat`，状态属性 `WOOD` 与木工墩/织机共用 `CarpentryStumpBlock.Wood`；物品 `TanneryVatItem`（`descriptionId` = `item.forgeborneodyssey.tannery_vat_<wood>`），橡木那件 id 仍为 `tannery_vat`。`getStateForPlacement` / `getDrops` / `getCloneItemStack` 都走 `TanneryVatBlock.itemFor(wood)` / `woodOfItem(stack)`（认不出退橡木），创造模式方块页十件全列。
- **方块实体渲染**：`client/render/TanneryVatRenderer.java`（注册在 `ClientEventHandler.onClientSetup`）在槽口 `y=0.40` 的四宫格里画泡着的干皮，每张按 `seed` 转一个随机角度、随 `soakTicks/TAN_TICKS` 下沉 0.06 格；潜行看不见也没关系，动作栏的数字就是账本。
- **JEI**：分类 `tannery`（`TanneryRecipe(bark, hidesPerBath, ticks, product)`），一条「树皮 ×4 → 鞣革 ×1」，份数与张数直接读方块实体常量；制革槽物品挂 `jei.forgeborneodyssey.tannery_vat_usage.desc`（注水 / 调液 / 泡皮 / 起皮 / 药液寿命 / 拆槽退皮六步）。
- 建造：面板「搭建」页十条 `handcraft/tannery_vat_<wood>.json`（指定木板 `minecraft:<wood>_planks`×4 + `surface_cobblestone_block`×2，100 tick），result 各自对应那件；橡木那条 result 仍为 `forgeborneodyssey:tannery_vat`。
- 删除 `tanned_leather_crafting.json`（`tool_shapeless`：干皮 + 刮刀 + 3×草木灰 + 水瓶）。下游五条（`hide_helmet` / `hide_chestplate` / `hide_leggings` / `hide_boots` / `hide_flap`）全部改吃制革槽的鞣革，所以**建台配方与删配方必须同批**，否则皮革甲断链。
- **已知取舍**：①树皮只有 `birch_bark`（`BlockInteractionHandler` 每根桦木最多刮 4 块），一槽正好用掉一根树的皮，暂不扩到橡树/云杉；②没有「泡久了过鞣」的失败态，只有「泡够就熟」；③药液是抽象张数账，不是真流体，不参与流体管道；④拆槽把泡着的皮按原张数退回 `dried_hide`，已耗的药液不退。

### 6.12 P8 实现：石臼（2026-11-30）

史实依据：臼杵早于旋转磨盘（磁山、裴李岗已有石磨盘石磨棒，二里头有臼与杵），所以「舂」必须在「磨」之前——上一版磨盘直接吃 `minecraft:wheat` 出面粉，把脱壳这道工序跳过去了；现在谷子得先在石臼里舂成净谷，磨盘只磨净谷。

- 方块 `stone_mortar`（石臼），无朝向、`Block.box(0,0,0,16,9,16)`，方块实体 `stone_mortar_block_entity`。
- 常量（`StoneMortarBlockEntity`）：`MAX_CHARGE=3`、`POUNDS_GRAIN=4`、`POUNDS_POULTICE=5`；NBT 存 `Charge`（ListTag）/`Pounds`。
- 两道活（`JOBS` 表）：①`minecraft:wheat` ×1 → `hulled_grain` ×1 + `rice_husk` ×1（4 下）；②`grass_fiber` ×2 + tag `minecraft:small_flowers` 任一朵 → `herb_poultice` ×1（5 下）。代码用 `Ingredient.of(ItemTags.SMALL_FLOWERS)`，所以其他模组的花也能用。
- 交互（无 GUI）：手持可捣料右键放一件（同一道活的料可以混着放，凑成另一道活就拒收）→ 空手右键捣一下（每下动作栏报「舂：n/m」）→ 捣满下数把产物掉在臼旁 → 蹲下空手把料取回 → 空臼报空。
- **连带改动**：`QuernBlockEntity.getGrindResult` 把「小麦→面粉×2」改成「净谷→面粉×2」；其余四条（骨、骨块、三种砂、石灰岩）不动。`dough_crafting` 依旧吃 `flour`，所以链变成 谷子 →（臼）净谷 →（磨盘）面粉 →（面板）面团 →（火塘）煎饼。
- **方块实体渲染**：`client/render/StoneMortarRenderer.java`（注册在 `ClientEventHandler.onClientSetup`）把臼里最多三件料按三处落点躺平画出来（每件转角不同，看得出是几件）。
- **JEI**：分类 `mortar_pounding`（`MortarRecipe(inputs, pounds, outputs)`），每条活逐件列 `Ingredient`（所以「两纤维一花」在 JEI 里就是三个输入槽），下数与产物直接读 `StoneMortarBlockEntity` 常量；石臼物品挂 `jei.forgeborneodyssey.stone_mortar_usage.desc`，`hulled_grain` 挂 `hulled_grain.desc`（告诉玩家「先去臼里舂」）。
- 建造：面板「搭建」页 `handcraft/stone_mortar`（`minecraft:cobblestone`×3 + `surface_cobblestone_block`×2，80 tick）。
- 删除 `herb_poultice_crafting.json`（`minecraft:crafting_shapeless`：2 草纤维 + 任意小花），捣药改为臼里出；**建台配方与删配方同批**，否则草药敷料断链。
- 新增 `hulled_grain`：`tooltipItem` 注册 + `assets/.../models/item/hulled_grain.json` + 16×16 手绘贴图（谷粒堆）+ `ItemMassRegistry` 2.0 g + 中英 tooltip。
- **已知取舍**：①模组没有稻/粟方块，用香草 `wheat` 代表谷（不新造作物方块）；②臼只收这两道活的料，矿石仍上石砧、骨仍上磨盘；③捣的进度不存档（`Pounds` 存了，但取料会清零），算是有意的——中途反悔不损失料；④石臼无朝向、无 GUI，与磨石同一套「潜行 + 空手」的取放习惯。

### P8 候选台（按史实顺序，逐台报）
1. 磨石（磨制石器刃口研磨）—— 二里头确凿，S —— **已做，见 6.7**
2. 陶轮（快轮成型）—— 二里头有快轮，L —— **已做，见 6.8**
3. 织机（纤维编织、草甲、绳网）—— 二里头踞织机，草布唯一来路，L —— **已做，见 6.9**
4. 制革槽（树皮单宁鞣革）—— 植鞣是皮革工艺的正路，草木灰碱法退场，S —— **已做，见 6.11**
5. 石臼（舂谷、捣药）—— 臼杵早于旋转磨盘，S —— **已做，见 6.12**
6. 案/砧板（骨角牙器切割修整）—— 与面板职能重叠，S

## 7. 断电时机（重要）

替代工位（P1 至少能跑一遍教学链：捻绳 → 木锤 → 铜斧）成型之前，不要合并 P2/P3。用户是开发者，愿意自己编译试玩；但断电后模组不可推进，他会立刻卡在 MAKE_ROPE。

## 8. 已知坑

1. **碎片链路**：碎片重量是 NBT 变量（砧上失败掉的是原重 40%~50%），4 g 只是缺省值——任何按「片数」算的配方都会错。铜碎片进熔炼炉按克折份（120 g/份），金银碎片进火塘按克折块（90 g/块），三条「碎片→坯料」网格配方全拆（见 6.3/6.4）。
2. **皮革不是断根**：`loot_tables/entities/bison.json` 掉 `minecraft:leather` 1–3。
3. **背包 2×2 是免费工位**：`fiber_rope` 现在是 shapeless 3 件，2×2 能搓 —— 这正是教学链能起来的原因。关 P2 之前确保面板能顶。
4. **原版配方废弃惯用法**：两条路都已在用 —— `forge:conditional` + 假 modid（见 `data/minecraft/recipes/furnace.json`），或 `forge:not(mod_loaded minecraft)` + `result: minecraft:air`（见 `data/minecraft/recipes/stone_axe.json`）。
5. **运行时删配方**：见 `VanillaToolHandler`，反射改 `RecipeManager` 的 `recipes`/`byName`。
6. **JEI 与书稿必须跟着改**：改配方不改 JEI 分类，玩家会看到一栏点不动的配方。
7. **工作区整洁**：临时脚本放 `tools/dev/` 或 `%TEMP%`，产物不进仓库根目录。

## 9. 约束（长期有效）

- 不跑 gradle（`./gradlew build` / `compileJava` / `jar` 一律不跑），编译打包由用户自己做。
- 一次只做一个工作包，用户点单。
- 版本号由用户掌控，不擅自升。
- 中文交流；改动用 DSH 文件工具直接改，不用脚本批量写仓库文件。

## 10. 附录 A：P0 配方归位表（2026-11-27）

**口径**：按「这件活在史实里由哪个工作面完成」判，不看现有实现是否支持；现有实现撑不住的写「需扩」。摊在手上的活（绑扎、缝、编、塑泥、分装、淘洗）一律归徒手面板，不再为它造新台。

**条数更正**：第 3 节的 155/147 是一期改动前的快照。现库 `data/forgeborneodyssey/recipes` = **128** 条，其中网格结算 **125** 条（另 2 条 `smelting`、1 条 `campfire_cooking`）；`data/minecraft/recipes` 另有 60 条原版覆盖（禁用类，含 2026-11-29 新增的 `stick`），不逐条判。

| 归位 | 条数 | 占比 | 依赖包 |
|---|---|---|---|
| 徒手面板（P1） | 84 | 65.6% | P1 |
| 石砧（现有） | 12 | 9.4% | 随时可迁 |
| 灰池（现有，需扩拌浆/砌筑） | 10 | 7.8% | P6 |
| 待删 | 11 | 8.6% | P4 / P10 |
| 磨石（新台） | 3 | 2.3% | P8 |
| 木工墩（新台） | 3 | 2.3% | P7 |
| 火塘（现有） | 2 | 1.6% | — |
| 焦油窑（现有，需扩收页岩） | 1 | 0.8% | — |
| 皮架（现有） | 1 | 0.8% | P6 |
| 敲石面板（现有，需扩页签） | 1 | 0.8% | — |

### A.1 徒手面板 84 条（P1）

**P1 的硬要求**：84 条一次列不下，面板必须按页签分组、且只列「手上材料够做」的条目，否则就是一堵按钮墙。「页签」列即 P1 的分组建议。

| 页签 | 配方 | 产出 | 备注 |
|---|---|---|---|
| 装柄 | flint_knife / flint_shovel / flint_sickle / stone_hoe / stone_spear / stone_axe | 燧石与石 刀铲镰锄矛斧 | 焦油粘接 + 绳绑 + 柄，三样缺一不可 |
| 装柄 | copper_axe / gold_axe / silver_axe | 锻打金属斧 | 刃部来自石砧，柄与绳在此绑 |
| 装柄 | wrought_copper_sword / wrought_gold_sword / wrought_silver_sword | 锻打金属剑 | 刃来自石砧的槽片 |
| 装柄 | handle_stone_hammer / scraper / long_wooden_tongs | 带柄石锤 / 刮刀 / 长木钳 | 锤头是圆石块、刮刀是燧石片；石片 + 枝 + 绳 |
| 绑扎 | fire_drill | 弓钻 | 枝 + 绳 + 木板 |
| 绑扎 | bellows_bag_tubed | 带管风囊 | 皮囊 + 绳 + 陶吹管，绑嘴 |
| 绑扎 | simple_fishing_rod | 简易钓竿 | 竿 + 绳 + 骨钩 |
| 绑扎 | copper_fishing_rod | 铜钓竿 | 竿 + 绳 + 铜环 + 铜钩 |
| 绑扎 | bone_arrow | 骨箭 ×2 | 杆 + 箭头 + 羽，筋线缠 |
| 绑扎 | stone_arrow | 石箭 ×4 | 同上 |
| 绑扎 | drying_rack | 晾晒架 | 枝 + 板，随手扎 |
| 绑扎 | hide_frame | 绷皮架 | 枝 + 绳，四角绷紧 |
| 缝制 | hide_helmet / hide_chestplate / hide_leggings / hide_boots | 兽皮四件 | 骨针入格 + 筋线；迁移时保留「针不消耗、线消耗」 |
| 缝制 | waterskin | 皮水袋 | 缝 + 绑口，需骨针 |
| 缝制 | hide_flap | 整皮切片 ×2 | 刀切整皮，属「切分」页 |
| 捻线 | fiber_rope | 纤维绳 | 手捻 3 草茎纤维；教学链第一步，P1 首批必做 |
| 捻线 | fiber_rope_with_whorl | 纤维绳（带陶纺轮） | 纺轮入格，应比手捻快且省料（建议 2 纤维出 1、耗时减半） |
| 捻线 | sinew_thread | 筋线 ×3 | 骨 + 刀，刮筋成线 |
| 编织 | grass_basket | 草编篮 | 干草捆 + 绳，编结（P8 已迁面板「编织」页） |
| 编织 | grass_helmet / grass_chestplate / grass_leggings | 草甲三件 | 织草布 + 绳；布只有织机出得来（P8 已迁面板） |
| 编织 | sling | 投石索 | 三股草纤维编绳（P8 已迁面板） |
| 缝制 | straw_mat | 草席 | 织草布×3 + 绳×2 手缝成一领席，铺地可睡（P8，见 6.10） |
| 编织 | straw_cloth | 织草布 | 织机织：6 草纤维一匹，草甲三件的唯一料（P8，非面板） |
| 编织 | straw_bale | 干草捆 | 草纤维×9 手捆，只当窑炉燃料（不在织机上做） |
| 泥塑 | mold_clay | 范料 ×2 | 生土 + 细砂 + 草木灰，配泥 |
| 泥塑 | daub | 草拌泥 ×2 | 泥 + 草筋，踩揉 |
| 泥塑 | wet_mud_sheet / wet_mud_sheet_from_ash / wet_mud_sheet_from_grass | 湿泥片 ×2 | 淤土 + 砂/灰/草，三条同用途 |
| 泥塑 | fire_mouth | 火门 | 泥塑生坯；现在直接出方块，应改成生坯入窑 |
| 泥塑 | kiln_lid | 窑顶盖 | 同上 |
| 泥塑 | grate_block | 窑箅 | 同上 |
| 泥塑 | roasting_pile | 焙烧堆 | 泥筑 |
| 泥塑 | pit_kiln | 竖穴升焰窑 | 就地泥筑窑体，不是「做出一个窑方块」 |
| 分装 | dirt_block / dirt_chunk / dirt_chunk_large / dirt_chunk_large_splitting / dirt_chunk_splitting | 土：块↔大块↔中块↔小块 | 单位换算类，面板给「拆分 / 团合」通用动作即可，不必逐条列 |
| 分装 | loess_block / loess_chunk / loess_chunk_large / loess_chunk_large_splitting / loess_chunk_splitting | 黄土 | 同上 |
| 分装 | sand_block / sand_chunk / sand_chunk_large / sand_chunk_large_splitting / sand_chunk_splitting | 砂 | 同上 |
| 分装 | red_sand_block / red_sand_chunk / red_sand_chunk_large / red_sand_chunk_large_splitting / red_sand_chunk_splitting | 红砂 | 同上 |
| 淘洗 | copper_billet / gold_billet / silver_billet | 金属坯料 | 自然金属块 + 水容器，洗掉土壳取金属；判徒手，不另设淘洗台 |
| 和面 | dough | 面团 | 面粉 + 水 |
| 捣 | herb_poultice | 草药敷料 | 草纤维 + 花，石锤捣碎（工具入格）；以后若建石臼则迁过去 |
| 搭建 | fire_pit | 火塘 | 8 圆石围灶，就地垒 |
| 搭建 | lime_pit | 灰池 | 挖坑 |
| 搭建 | charcoal_ring | 炭圈 | 摆炭成圈 |
| 搭建 | rock_salt_block_from_salt | 岩盐块 | 9 盐码成块 |
| 搭建 | torch_from_shale_oil | 火把 ×4 | 木棍蘸页岩油 |
| 搭建 | grease_torch | 脂火把 ×2 | 木棍缠脂 + 绳 |
| 搭建 | building_plan | 营造图样 | 纸 + 炭 + 泥，书写画图 |
| 削 | stick_from_branch | 木棍 ×2 | 枝 + 刀，削 |
| 削 | wooden_clamp | 木夹 | 削/烤弯成夹 |
| 装配 | mold_joining | 合范 | 两片外范 + 泥 + 绑扎料 + 芯；现是自定义网格配方，必须迁面板装配页并保留「同副不同块号」校验 |
| 装配 | simple_bow | 简易弓 | 一期放徒手（刀削枝 + 绳弦）；终态进木工墩（削胎 + 烤弯 + 上弦），P7 再迁 |

### A.2 敲石面板 1 条

| 台 | 配方 | 产出 | 备注 |
|---|---|---|---|
| 敲石 | stone_chisel | 石凿 | 现配方「圆石 + 木棍」直接成器，等于石头自动长柄；应改为敲石面板打制出凿刃（加页签「凿」），柄另由装柄页绑 |

### A.3 石砧 12 条

| 台 | 配方 | 产出 | 备注 |
|---|---|---|---|
| 石砧 | copper_slag_crushing / furnace_mass_crushing / sintered_clump_crushing / roasted_lead_recycle | 铜粒 / 方铅颗粒 | 锤碎；石砧已有「矿碎块敲碎」机制，扩成通用敲碎，tool_shapeless 全废 |
| 石砧 | crude_copper_to_billet | 铜坯料 | 粗铜锭上砧敲掉飞边成坯 |
| 石砧 | temper_grog | 熟料 ×2 | 废陶片敲碎做掺和料 |
| 石砧 | salt_from_rock_salt | 盐 ×9 | 岩盐块敲碎 |
| 石砧 | copper_sheet_to_bead | 铜珠 ×4 | 片材冲切成珠，需凿子入工具位 |
| 石砧 | gold_sheet_to_bar / silver_sheet_to_bar | 金属条 | 片材卷边收条，锤打；铜没有条配方（金比铜软才这样收，铜条要走熔铸或拉丝，本模组暂无） |
| 石砧 | quern / quern_upper | 磨盘 / 磨棒 | 琢制石器：凿子琢（chisel carve 已有），柄另行绑 |
| 石砧 | （新）石块 → slab/stairs/wall | 石板 / 台阶 / 矮墙 | P5 已落地（见 6.6）：石块上砧，石凿剖板×2、青铜凿台阶×2、石锤夯墙×2 |

### A.4 灰池 10 条

| 台 | 配方 | 产出 | 备注 |
|---|---|---|---|
| 灰池 | slaked_lime | 熟石灰 | 生石灰 + 水，消化放热；灰池现在只支持泡（soak），需扩 |
| 灰池 | lime_mortar | 灰浆 ×2 | 熟石灰 + 砂 + 水，拌浆 |
| 灰池 | lime_concrete / lime_mortar_cobblestone / lime_mortar_stone_bricks | 砌块 ×8 / ×4 | 骨料 + 浆砌成块，是砌筑不是合成 |
| 灰池 | fired_brick_block | 砖块 | 4 块烧砖 + 灰浆；现在是无浆 4 砖出 1 块（P5 已改到面板「搭建」页，见 6.6） |
| 灰池 | black_plaster / red_plaster / dark_red_plaster / yellow_plaster | 四色抹面泥 | 赭石 + 熟石灰 + 草木灰 |

### A.5 磨石（新台）3 条 —— P8 已落地

| 台 | 配方 | 产出 | 现状（见 6.7） |
|---|---|---|---|
| 磨石 | bone_needle | 骨针 ×2 | 骨料放上磨石，手拿燧石刀头磨 4 下；干磨不动，要先浇水 |
| 磨石 | bone_fish_hook | 骨鱼钩 ×2 | 同上，手拿燧石片磨 4 下 |
| 磨石 | polished_stone_axe | 磨制石斧 | 现在分两段：敲石新页签「斧」出斧坯 → 磨石磨 6 下出光刃 → 徒手「装柄」页装配 |

### A.6 木工墩（新台）3 条 —— P7 已落地

| 台 | 配方 | 产出 | 现状（见 6.5） |
|---|---|---|---|
| 木工墩 | firewood | 柴 ×4 | 墩上潜行斧劈（整根）；默认斧劈是「同种木板料 ×6 + 柴 ×1」 |
| 徒手面板·搭建 | shaft_frame | 井框 ×12 | 劈好的料自己拼，纯徒手活 |
| 徒手面板·搭建 | tunnel_support | 支架 ×4 | 同上，料放宽到 `minecraft:planks` |

### A.7 火塘 2 条

| 台 | 配方 | 产出 | 备注 |
|---|---|---|---|
| 火塘 | rice_husk_char_campfire / rice_husk_char_smelting | 稻壳炭 | 两条重复，留一条；史实是余烬焖炭，火塘现在收不了稻壳，需扩 |

### A.8 焦油窑 1 条

| 台 | 配方 | 产出 | 备注 |
|---|---|---|---|
| 焦油窑 | shale_oil_from_smelting | 页岩油 | 干馏不是熔炼；TarKiln 现只收桦树皮/木柴，需扩收页岩 |

### A.9 皮架 1 条

| 台 | 配方 | 产出 | 备注 |
|---|---|---|---|
| 皮架 | tanned_leather | 鞣革 | 一步出皮不合理，拆四步：皮架刮肉（已有 scrapes）→ 灰池浸灰脱毛 → 晾架干 → 皮架揉油鞣制；配方里的 potion 应换成水容器 |

### A.10 待删 11 条

| 处置 | 配方 | 产出 | 备注 |
|---|---|---|---|
| 删（P4） | copper_fragment_recycle（已删） | 坯料 | 已由熔炼炉「按克折份」接管（6.3） |
| 删（P4 收尾） | gold_fragment_recycle（已删）/ silver_fragment_recycle（已删） | 坯料 | 熔炼炉只有铜/锡/铅/青铜四条流道；金银改在火塘按克汇块（6.4） |
| 删（P10） | chlorite_rubble_to_cobblestone / gabbro_rubble_to_cobblestone / quartz_vein_rubble_to_cobblestone / quartzite_rubble_to_cobblestone / sandstone_rubble_to_cobblestone / sericitized_rubble_to_cobblestone / shale_rubble_to_cobblestone | 圆石 | 9 块碎石压成「圆石」不成立——圆石是河床捡的；碎石改作掺和料或干砌。删前确认圆石仍有来源（挖石 / 地表圆石块） |
| 删（P10） | limestone_rubble_to_block | 灰岩 | 同上；灰岩碎石正该进窑烧生石灰，不该变回整石 |

## 11. 附录 B：需新增的台（按史实顺序）

| # | 台 | 承接 | 史实依据 | 复杂度 |
|---|---|---|---|---|
| 1 | 木工墩（+楔） | ✅ P7 已建：劈柴/剖板/削棍；井框/支架/木钳/长木钳进面板 | 劈木靠墩与楔（暂以潜行斧代楔），削木靠刀 | M |
| 2 | 磨石（砥石） | ✅ P8 已建：骨料磨针/鱼钩、斧坯开刃；见 6.7 | 二里头磨石确凿 | S |
| 3 | 制革槽（可并入灰池） | 鞣革链的浸灰与植鞣 | 浸灰脱毛、树皮单宁鞣制是两道独立工序 | S |
| 4 | 石臼（可并入磨石台） | 捣药、舂谷 | 臼杵早于旋转磨盘 | S |
| 5 | 陶轮（快轮） | ✅ P8 已建：弹丸/纺轮/水罐/储物罐，泥量定器型；见 6.8 | 二里头有快轮 | L |
| 6 | 织机 | ✅ P8 已建：草纤维上经一纬一纬织，6 份出一匹织草布；草甲三件改用它（唯一来路），干草捆退回手捆燃料；织草布再缝成草席（3 布 + 2 绳，可睡）；木种十件；见 6.9 / 6.10 | 踞织机；草布是草甲的唯一料 | L |
| 7 | 砌筑（动作，不是方块） | 灰浆砌块 4 条 | 手执灰浆右键方块即为砌筑，不必造台 | S |

## 12. P0 得出的四条结论

1. **84 条压进徒手面板**（65.6%）：P1 的分组页签 + 「只看手上够做的」筛选是成败关键，不是界面美化问题。
2. **P5 的前提部分落空**：现库 128 条里没有任何 slab/stairs/wall 配方，P5 实际只剩「砌块 4 条 + 碎石 8 条」，可以并进 P6/P10。
3. **教学链三步（捻绳、木锤、铜斧）全在徒手页签**：P1 首批必须把这三条跑通，否则 P2/P3 断电后卡在 MAKE_ROPE。
4. **文本口径 6 处**提到合成台（`natural_{copper,gold,silver}_block.tooltip`、`guidebook...chapter3.craft_billet`、`jei...mold_assembly` 与 `.crafting_table`，中英各一份），随 P9 一并改；另外窑具（火门/窑顶盖/窑箅/焙烧堆/窑体）现在都是「一步出方块」，与「生坯入窑」教义冲突，建议随 P6 改成生坯。
