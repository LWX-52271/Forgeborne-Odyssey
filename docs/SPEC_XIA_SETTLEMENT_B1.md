# 夏朝聚落 B1 技术方案：畜圈 · 田垄 · 路土

> 日期：2026-12-16　状态：方案定稿，按此实施
> 依据：[XIA_SETTLEMENT_V3_BLOCKKIT.md](XIA_SETTLEMENT_V3_BLOCKKIT.md) 的 B 生产期，先做畜圈/田垄/路土三组构件，作物线 B2、自然村 B3 另开一包。

## 一、范围

新增 6 个方块 + 1 个方块实体 + 1 个方块实体渲染器：

| 注册名 | 中文名 | 类别 | 关键状态 |
|---|---|---|---|
| `wooden_fence` | 木栅栏 | 畜圈 | `north/east/south/west` |
| `pen_gate` | 栏门 | 畜圈 | `facing`, `open` |
| `wood_trough` | 木槽 | 畜圈 | `facing` + 方块实体 |
| `field_ridge` | 田垄 | 田地 | `shape`(straight/corner), `facing` |
| `road_soil` | 路土 | 道路 | 无状态 |
| `rutted_road_soil` | 车辙路土 | 道路 | `axis`(x/z) |

不做（本包不涉及）：作物与田垄联动、动物吃槽里的料、木槽合成配方、田垄/路土的合成配方、自然村生成。木槽的料格与查询方法留好，B2/动物逻辑直接读 `WoodTroughBlockEntity.getFeed()`。

## 二、各方块规格

### 1. 木栅栏 wooden_fence
- 继承 `Block`，四个水平布尔连接属性，默认全 false。连接对象：同种栅栏 + 栏门。
- 碰撞/外形：中间木桩 `5.5..10.5 × 0..14 × 5.5..10.5`（14px 高，格内留空透气）；连接方向伸出一段横臂 `x/z 6.5..9.5, y 4.4..11.6`，从桩心一直到格边。
- 摆放：`getStateForPlacement` 按四邻即时算连接；`updateShape` 邻居变时只改对应方向。
- 模型：`blockstates/wooden_fence.json` 用 multipart（每方向 when 加一个臂模型，无方向时只有桩）。
- 材质：`wooden_fence.png`，16px 竖纹旧木。

### 2. 栏门 pen_gate
- 继承 `HorizontalDirectionalBlock`，`facing` + `open`（`BlockStateProperties.OPEN`）。
- 摆放：`facing = 点击面水平朝向`（点侧面用该面，点顶/底取玩家朝向）；默认关。
- 右击（非潜行）：切换 `open`，播放 `FENCE_GATE_OPEN` / `FENCE_GATE_CLOSE`（`SoundSource.BLOCKS`）；潜行右击 PASS（留给放方块）。
- 外形：关 = 16×13.5 高、3px 厚的门板（沿 facing 横向）；开 = 同样门板绕中心转 90°（插销拉开的样子用模型里的错位表达）。
- 模型：单一模型沿 X，blockstate 用 y 旋转映射到 4 朝向 × open。
- 材质：`pen_gate.png`，横板拼成的木门。

### 3. 田垄 field_ridge
- 继承 `Block`，`shape ∈ {straight, corner}` + `facing`；高 7/16（14 单位中的 7px），不完整方块，`noOcclusion`。
- 外形：直 = 中线 7px 宽（x/z 4.5..11.5）贯通全格；转角 = 从中心到两条相邻边的 L 形。
- 连接规则（四邻）：只看 4 水平邻。有南北 = 有 Z 向；有东西 = 有 X 向。只有一轴 → `straight`（Z 轴朝 north，X 轴朝 east）；两轴都有 → `corner`，朝 N/E/S/W 取 `(n&&e)->north, (e&&s)->east, (s&&w)->south, (w&&n)->west`（优先顺序按此判定，三面/四面连接时取最先匹配，形状上仍连通）。孤立时保持原朝向（直/角都行），不自己消失。
- `updateShape`：水平邻变化时重算；下方不坚实 → 破坏掉落（`canSurvive`）。
- 碰撞/外形同形，允许走在垄沟里；`isPathfindable` 保持默认。
- 模型：一个模型给 `straight`（沿 X）与 `corner`（NE 角），blockstate 4 朝向 × 2 形状 = 8 变体，y 旋转与 Java 的 `rotateShape` 一致（north=0, east=90, south=180, west=270；corner 的 straight 轴与朝向关系同上）。
- 材质：`field_ridge.png`，翻起的耕土块。

### 4. 路土 road_soil
- 继承 `Block`，无状态；高 15/16（`box(0,0,0,16,15,16)`）；踩不坏（不写踩踏逻辑）。
- `getSpeedFactor()` 返回 `1.15F`（与原版土路同档的「略快」）。
- 模型：整面薄层 + 斑驳踩实土面，`road_soil.png`。

### 5. 车辙路土 rutted_road_soil
- 继承 `Block`，`axis ∈ {x, z}`（`BlockStateProperties.HORIZONTAL_AXIS`），默认 x。
- 摆放按玩家水平朝向的轴；潜行 + 空手右击 90° 换轴（同 `TimberPillarBlock` 的轴切换）。
- 形状同路土 15/16；模型：沿轴两道压凹 1/16 的辙印（元素顶面比两侧低 1px），两条平行辙印；`axis=z` 用 blockstate y=90 复用同一模型。
- 材质：`road_soil_rut.png`，辙底更深更压实的颜色；模型 UV 让辙印面取贴图下部深色带。
- 其它同路土：`getSpeedFactor() = 1.15F`。

### 6. 木槽 wood_trough（BaseEntityBlock）
- 继承 `BaseEntityBlock`，`facing` 四向（模型沿 X，facing=east 对应 y=0、south=90、west=180、north=270）；摆放取玩家水平朝向。
- 外形：掏空长木槽架两条短腿：腿 `x 2..4 / 12..14, z 5..11, y 0..4`；槽底 `y 4..6.5`；槽壁到 `y 10`；内腔能看见里层。碰撞用外包盒 `1..15 × 0..10 × 4..12`（简化，不挡人不卡脚）。
- 方块实体 `WoodTroughBlockEntity`：
  - 单槽 `ItemStack feed`，上限 `CAPACITY = 16`；允许：`Items.WHEAT`、`ModItems.HULLED_GRAIN`、`Items.WHEAT_SEEDS`、`Items.BEETROOT_SEEDS`、`Items.GRASS`（草料）。`isFeed(ItemStack)` 静态判定。
  - `insert(ItemStack source)` 消耗 source，返回实际放入数；`takeOne()` / `takeAll()`；`isEmpty()`、`getFeed()`（只读展示用）。
  - NBT 存 `Feed`（`ItemStack.save`）；`setChanged`、`sync()`（`sendBlockUpdated` flag 3）；`getUpdatePacket`/`getUpdateTag` 带 Feed；`onRemove` 拆掉时 `Containers.dropItemStack` 吐出。
- 交互（服务端）：
  - 手持允许的料右击：`test = held.copy(); inserted = trough.insert(test);` 成功后（非创造）`held.shrink(inserted)`；`instabuild` 不扣；成功播 `SAND_PLACE` 低音；actionbar 翻译键 `message.forgeborneodyssey.wood_trough.feed` 参数 `%s/%s`（当前/16）；放满时 `wood_trough.full`。
  - 手持非饲料：`return PASS`（不消费、不提示，不挡在槽上放方块）。
  - 空手右击：槽空 → PASS；不空 → 潜行全取、否则取 1 件，`ITEM_PICKUP` 音效，给玩家（背包满则 `player.drop`）。
  - 返回 `InteractionResult.sidedSuccess(level.isClientSide)`。
- 渲染 `WoodTroughRenderer`：模型走 `RenderShape.MODEL`（槽体在 JSON）；方块实体渲染器只画料。1–16 份**每份都画**：每层 4 列 × 2 排（长轴 4 列，短轴两排），底层 `y=0.435`、第二层 `y=0.47`，每层最多 8 件、共 16 个槽位；4 件以内单排居中；平躺（`Axis.XP -90°`）、`scale 0.17`、`ItemDisplayContext.GROUND`；长轴由 `facing` 的轴决定（x 轴或 z 轴）。动物吃掉或玩家取走一份就少画一件。
- 材质：`wood_trough.png`，掏空后的旧木面。

### 7. 圈养动物吃料（2026-12-16 补）
- 新类 `com.lwx.forgeborneodyssey.entities.TroughEatGoal`（extends Goal，flags MOVE+LOOK）：猪 / 牛（含哞菇）/ 羊 / 已驯服未坐下未发怒的狗 / `BisonEntity`；幼崽不参与。
- 安装：`EntityEventHandler.onEntityJoinLevel`（服务端）里 `TroughEatGoal.install(mob)`，按 `goalSelector` 已有优先度从 6 往后找空位，避免和原版同优先度目标抢顺序；已有同类 Goal 不重复装。
- 行为：空闲时 20 tick 一次、在水平 8 格 / 垂直 ±3 格内找最近的「有料的木槽」；在槽四周找可站相邻格（下方为实心支撑面、脚与头两格无碰撞、无液体）；走到槽边 1.6 格内低头吃 30 tick（每 10 tick 咀嚼音 + 料粒粒子），吃完从 `takeOne()` 扣 1 份并播进食声，之后 2–4 分钟（2400–4800 tick）冷却；被挤开重新走，寻路超时/卡住则放弃本顿、100 tick 后再找。
- 验收：围栏圈内放猪/牛/羊并放有料木槽 → 动物自己走到槽边低头咀嚼、料粒粒子、料堆少一份（渲染少一件）；料吃空后不再前往；幼崽不去；坐下的狗不去。

## 三、代码文件

```
src/main/java/com/lwx/forgeborneodyssey/blocks/WoodenFenceBlock.java
src/main/java/com/lwx/forgeborneodyssey/blocks/PenGateBlock.java
src/main/java/com/lwx/forgeborneodyssey/blocks/FieldRidgeBlock.java
src/main/java/com/lwx/forgeborneodyssey/blocks/RoadSoilBlock.java
src/main/java/com/lwx/forgeborneodyssey/blocks/WoodTroughBlock.java
src/main/java/com/lwx/forgeborneodyssey/blocks/WoodTroughBlockEntity.java
src/main/java/com/lwx/forgeborneodyssey/client/render/WoodTroughRenderer.java
src/main/java/com/lwx/forgeborneodyssey/entities/TroughEatGoal.java
```
- `ModBlocks`：6 个 BLOCKS 注册 + `WOOD_TROUGH_BLOCK_ENTITY`。
- `ModItems`：6 个 `createBlockItem`。
- `ClientEventHandler`：注册 `WoodTroughRenderer`。
- 形状旋转统一用「顺时针 (x,z)→(1−z,x)」，与 `DirectionalShapeBlock`/blockstate y 旋转一致。

## 四、资源文件

- `assets/forgeborneodyssey/blockstates/`：`wooden_fence.json`(multipart)、`pen_gate.json`、`field_ridge.json`、`road_soil.json`、`rutted_road_soil.json`、`wood_trough.json`。
- `models/block/`：对应 6 类模型（栅栏拆桩/臂，或用父模型 `wooden_fence_post` / `wooden_fence_side` 简化）、`models/item/<id>.json` 指向方块模型（栅栏、栏门、田垄、木槽用方块模型；路土同）。
- `textures/block/`：`wooden_fence.png`、`pen_gate.png`、`field_ridge.png`、`road_soil.png`、`road_soil_rut.png`、`wood_trough.png`，16px。
- `data/forgeborneodyssey/loot_tables/blocks/`：6 个掉落表（掉落自身，`survives_explosion`）。
- `lang/en_us.json` + `lang/zh_cn.json`：6 个方块名 + `message.forgeborneodyssey.wood_trough.feed` / `.full`。
- 生成脚本：`tools/dev/gen_xia_settlement_b1.py`（贴图 + 模型 + blockstate + 物品模型 + 掉落表一次生成、可重跑），语言键单独用文件工具改（不批量重写 lang）。

## 五、验收

1. `gradlew reobfJar --daemon` 构建通过，jar 内包含上述 class 与资源。
2. 创造页「建筑方块」自动收录 6 个物品（ModCreativeTabs 遍历 BLOCKS）。
3. 世界内：栅栏四面可接、接栏门；栏门右键开关有声音；田垄孤立/直/角/三通四种接法形状正确；路土 15px 高可站；车辙路土换轴正确；木槽空手右击取料、持料右击放入并显示 `x/16`、槽满提示、拆除掉料、渲染可见料。
4. 不破坏既有方块行为：路土/田垄不完整高度不造成窒息或悬空；`PASS` 路径不拦截在方块上继续放置其它方块。

## 六、留下的接口（后续包）

- `WoodTroughBlockEntity.isFeed` / `getFeed` / `takeOne`：B2 的动物吃食、田垄作物直接复用。
- 田垄的 `shape`/`facing` 状态与相邻判定已独立成静态方法，B3 的村庄生成器可照此摆放。
- 路土/车辙路土之间不自动转换（照方案「踩不坏」）；如之后要「路土被踩出车辙」，只需在 `Block` 加踩踏事件，不动现有状态。
