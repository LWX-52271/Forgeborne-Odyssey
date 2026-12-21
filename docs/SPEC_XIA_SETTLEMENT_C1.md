# 夏朝聚落 C1 技术方案：都邑构件 · 建筑件

> 日期：2026-12-17　状态：已实施（含当日兼容补丁：木骨泥墙板另起 ID `wattle_daub_wall`，旧 `wattle_daub` 还原整块）
> 依据：[XIA_SETTLEMENT_V3_BLOCKKIT.md](XIA_SETTLEMENT_V3_BLOCKKIT.md) 的 C 期（都邑构件 + 建筑件）。本包只做六个方块本体与资源；都邑的 StructurePiece 组装（宫城、一号宫殿、井字路、作坊区、居住组团）留给 D 期。

## 一、范围

新增 6 个方块（旧的 `wattle_daub` 整块泥墙保持原样、不计入新增），无方块实体、无渲染器：

| 注册名 | 中文名 | 类别 | 关键状态 |
|---|---|---|---|
| `post_base` | 柱础 | 都邑构件 | 无状态 |
| `formwork_earth_wall` | 版筑夯土墙 | 都邑构件 | 无状态 |
| `pottery_drain_pipe` | 陶排水管 | 都邑构件 | `shape`(straight/bend/tee)，`facing` |
| `wooden_double_door` | 板门 | 都邑构件 | `facing`，`half`(lower/upper)，`open` |
| `wattle_daub_wall` | 木骨泥墙板 | 建筑件 | `north/east/south/west` |
| `thatch_eave` | 茅草檐口 | 建筑件 | `facing` |

> 兼容说明：A 期的 `wattle_daub`（木骨泥墙，整块立方体、无属性）**原样保留**——5 个旧屋模板 146 格与旧存档都只存方块名、没有连接属性，原地改成连接方块会被读成全 false 的细木桩。半格连接墙板改为新 ID `wattle_daub_wall`。

不做（本包不涉及）：切石机配方、世界生成、都邑模板 nbt、陶管实际导水（纯陈设，水不能流进管里）、板门的红石/动力与双格宽门扇、木骨泥墙自动替换村庄土墙。除 `wattle_daub_wall` 的一张手搓配方（daub 4 + stick 4 + stone_chisel → 8 块墙板，120 tick）外，其余新方块不带配方。

## 二、各方块规格

### 1. 柱础 post_base
- 继承 `Block`，`noOcclusion`，无状态；石质（`MapColor.STONE`、`SoundType.STONE`、`strength(1.5F, 6.0F)`、`requiresCorrectToolForDrops()`）。
- **整格高**的石础墩，顶面正好在 y=16——木柱（`timber_pillar`，6×6 截面 `5..11`）放在它正上方就落在顶面，不会悬空。为什么不压成 7 像素矮墩：原版放置只把方块放在「点中的面往外交一格」，矮墩上面再放柱子必然浮空一截；要做矮墩就得再学半砖细木柱那样加拦截器与过渡段方块，超出本包范围。
- 外形自下而上：
  - 底板 `1..15 × 0..3.5 × 1..15`
  - 墩身 `3..13 × 3.5..12.5 × 3..13`
  - 顶帽石四边围成一圈 `2..14 × 12.5..16`，中央留 `5..11` 的方柱窝，窝底 `5..11 × 12.5..13.5 × 5..11`
- 碰撞/外形 = 上述并集。
- 材质：`post_base.png` 灰黄砂岩质凿石、带细凿痕与土沁；`post_base_top.png` 顶面同心凿纹。模型侧面取样 `post_base`，顶面用 `post_base_top`。

### 2. 版筑夯土墙 formwork_earth_wall
- 整块立方体，继承 `Block`；`MapColor.DIRT`、`SoundType.GRAVEL`、`strength(1.5F, 5.0F)`、`requiresCorrectToolForDrops()`（`FormworkEarthWallBlock` 只作类型标记，属性走 `props()`）。
- 与现有 `rammed_earth` 的区别看贴图：两侧留横向夯层与**木模板夹痕**（一排排竖向板缝、两端夹棍留下的对拉孔与系绳痕），顶面是夯窝与板边压痕。
- 材质：`formwork_earth_wall.png`（侧）、`formwork_earth_wall_top.png`（顶/底）。

### 3. 陶排水管 pottery_drain_pipe
- 继承 `HorizontalDirectionalBlock`，状态 `shape ∈ {straight, bend, tee}` + `facing`（水平四向）。默认 `shape=straight, facing=north`。
- 朝向与模型（模型基准 `facing=north`，即 blockstate `y=0`）：
  - `straight`：管沿 Z 轴贯通南北。
  - `bend`：连通北、东两方向（弯头）。
  - `tee`：连通北、东、西三方向（横管东西向，支管朝北）。
  - 其它朝向由 blockstate `y` 旋转映射（north=0，east=90，south=180，west=270）。
- 放置：`facing = 玩家水平朝向`，`shape=straight`。
- 交互：非潜行右击（任意手）依次切换 `shape`：直管 → 弯头 → 三通 → 直管，播放 Stone 类轻响；潜行 + 空手右击：`facing` 顺时针转 90°（与 `DirectionalShapeBlock` 同约定），用来把弯头/三通转到需要的接法。
- 外形：管身用三层同心盒近似圆管（最外层 `4..12` 见方，层间 0.25 像素错台），轴心在格中（y=8），外径 8 像素；两端管口一圈承口 `3.5..12.5`（外径 9 像素、长 1.5 像素），端面贴深色管口贴片表示中空（`pottery_drain_pipe_bore`）。管身高度范围 y 4..12，承口 y 3.5..12.5。
- 碰撞/外形（也就是选中指示框）：改用统一的 8×8 方截面管身（y 4..12），不再做八边形切角与承口细台阶——`straight` = 沿 facing 轴的一根长盒 `4..12 × 4..12 × 0..16`；`bend` = 两段方管并集（北腿 + 东腿）；`tee` = 东西横管 `0..16 × 4..12 × 4..12` ∪ 北支 `4..12 × 4..12 × 0..8`，全部按 `facing` 顺时针旋转。视觉模型不变。
- 材质：`pottery_drain_pipe.png` 灰陶绳纹筒身（暖灰陶胎、沿管身的轮制旋痕、横向绳纹压痕 3 像素一档并带断口、低对比窑火云斑与砂粒；2026-12-17 重做，替换掉原来像粗格纹的对角线纹）；`pottery_drain_pipe_bore.png` 深色管口（软边孔洞 + 受光唇口 + 外侧细阴影）。

### 4. 板门 wooden_double_door
- 继承 `HorizontalDirectionalBlock`，状态 `facing` + `half ∈ {lower, upper}` + `open`。默认 `facing=north, half=lower, open=false`。
- 两格高、一格宽、同一格宽内**双扇**各 8 像素：
  - `facing=north, open=false`：左扇 `0..8 × 0..16 × 6..10`，右扇 `8..16 × 0..16 × 6..10`（两扇在 x=8 合拢，板厚 4 像素）。
  - `facing=north, open=true`：两扇都朝同一侧开（朝向侧）：左扇绕西侧门枢（x≈0）转 90° 后为 `0..3 × 0..16 × 0..8`；右扇绕东侧门枢（x≈16）转 90° 后为 `13..16 × 0..16 × 0..8`。都留在本格内，不越界，不再一扇朝前、一扇朝后。
  - `lower` 模型贴图用 `wooden_double_door_lower.png`（板面+底横枨），`upper` 用 `wooden_double_door_upper.png`（板面+顶横枨+门环座）。每个半块模型都占满本格 y 0..16。
  - 四个基准模型：`wooden_double_door_lower_closed/open`、`wooden_double_door_upper_closed/open`，blockstate 4 朝向 × 2 half × 2 open = 16 变体。
- 放置：只入 `lower`，`facing = 玩家水平朝向`，`open=false`；要求上方一格可被替换，否则返回 null。`setPlacedBy` 在上方放置 `upper`（同 facing/open）。点着已有 `lower` 的顶面放物品时直接补 `upper`。
- 掉落/破坏：两半由 `updateShape` 互相绑定——任一半缺失，另一半立即变空气。`getDrops` 无论敲哪半都掉 1 个板门（不走掉落表 JSON，以免敲上半不掉的毛病）。
- 交互：非潜行右击（主动手）切换 `open`，两半同步并播放 `WOODEN_DOOR_OPEN` / `WOODEN_DOOR_CLOSE`；潜行右击 PASS。
- 碰撞/外形：与模型一致（关闭 = 中线 4 像素厚整板；打开 = 两扇各 3 像素厚的侧立板，同在一侧 z 0..8），两半相同。
- 材质：`wooden_double_door_lower.png`、`wooden_double_door_upper.png`（竖拼木板、上下横枨、深色门枢五金点）。物品模型用 `lower_closed`。

### 5. 木骨泥墙板 wattle_daub_wall
- 2026-12-17 兼容决定：旧 `wattle_daub` 完全还原（普通 `Block`、整块 `cube_all`、旧贴图、旧 blockstate/物品模型/配方/掉落表，全部与 A 期一致），新的半格连接墙板另起 ID `wattle_daub_wall`（中文名“木骨泥墙板”），只给 D 期都邑大屋用。
- 仿 `WoodenFenceBlock`：继承 `Block`，四个水平布尔连接属性 `north/east/south/west`，默认全 false；只与同种方块连接（`connectsTo`）。`getStateForPlacement`/`updateShape`/`rotate`/`mirror`/`getShape` 结构同栅栏。
- 几何：半格厚（8 像素）墙板。中心柱 `4..12 × 0..16 × 4..12`；每个连接方向伸出一条板臂到格边，如北臂 `4..12 × 0..16 × 0..8`。孤立时只剩中心 8×8 的板桩。
- 模型：
  - `wattle_daub_wall_post`：中心木骨柱 `6.5..9.5 × 0..16 × 6.5..9.5`，旧木纹。
  - `wattle_daub_wall_side`：北臂——草拌泥板 `4..12 × 0..13.5 × 0.5..6.5`（泥面抹痕与细裂缝），顶上露出的木骨压顶 `4..12 × 13.5..16 × 0..6.5`（旧木纹），板端露出的两排荆条/木骨端头 `5..11 × 5.5..7 / 9..10.5 × 0..1.2`（深色荆条纹）。
  - `wattle_daub_wall_inventory`：中心柱 + 南北两臂，供物品栏。
  - `blockstates/wattle_daub_wall.json`：multipart，基础 post，四向 `when` 加 side 并带 y 旋转（同栅栏）。
- 材质：`wattle_daub_wall.png`（黄褐草拌泥抹面，草茎碎屑、龟裂纹）、`wattle_daub_wall_wood.png`（旧木纹）、`wattle_daub_wall_wattle.png`（深色编荆条束）。
- 属性：`MapColor.DIRT`、`SoundType.WOOD`、`strength(1.2F, 3.0F)`、`noOcclusion`。
- 掉落与配方：`loot_tables/blocks/wattle_daub_wall.json` 掉自身；`recipes/handcraft/wattle_daub_wall.json`：daub 4 + stick 4 + stone_chisel → 8 块墙板，120 tick（同料按体积出旧整块 4 块的两倍块数）。旧 `wattle_daub` 配方/掉落表不动。

### 6. 茅草檐口 thatch_eave
- 直接复用 `DirectionalShapeBlock`（新加 `facingByLook=true` 构造重载）：`new DirectionalShapeBlock(Block.box(0, 9.5, 0, 16, 16, 4.5), MapColor.COLOR_YELLOW, SoundType.GRASS, true)`；外形/碰撞按 `facing` 旋转。**放置时 `facing = 玩家水平朝向`，檐口模型（facing=north 时在北沿 z 0..4.5）就落在玩家对边那一沿**，不再贴着玩家这边；潜行 + 空手右击顺时针转 90°。旧的两参构造保持 `facing = 反方向`，其它 `DirectionalShapeBlock` 方块不受影响。
- 模型 `facing=north`：檐口草穗挂在本格北沿，从 y=16 往下垂，底边参差：分五段 `0..3/3..5/5..9/9..13/13..16`，底端高低不同（y 最低约 7.5），厚度约 4 像素，全部带草秆竖纹、上端靠屋檐处较暗。
- 材质：`thatch_eave.png`。
- 摆放：任意面放置（与草屋顶段一致），朝向可用空手潜行右击转。

## 三、注册与资源清单

- `ModBlocks`：6 个新增 `RegistryObject<Block>`（`POST_BASE`、`FORMWORK_EARTH_WALL`、`POTTERY_DRAIN_PIPE`、`WOODEN_DOUBLE_DOOR`、`WATTLE_DAUB_WALL`、`THATCH_EAVE`）；`WATTLE_DAUB` 还原为 A 期的普通 `Block`（整块泥墙，不改动）。
- `ModItems`：6 个新增 `createBlockItem`（`wattle_daub_wall` 等）；`WATTLE_DAUB_ITEM` 保持不变。
- 新类：`blocks/PostBaseBlock.java`、`blocks/FormworkEarthWallBlock.java`、`blocks/PotteryDrainPipeBlock.java`、`blocks/WoodenDoubleDoorBlock.java`、`blocks/WattleDaubBlock.java`（只用于 `wattle_daub_wall`）；`thatch_eave` 不建类，直接用 `DirectionalShapeBlock`。
- 资源：`assets/forgeborneodyssey/textures/block/` 下 12 张新 16×16 贴图（`wattle_daub_wall.png`、`wattle_daub_wall_wood.png`、`wattle_daub_wall_wattle.png` 等）；`models/block/` 下 13 个新模型（柱础 1、版筑墙 1、陶管 3：straight/bend/tee、板门 4、木骨泥墙板 3、檐口 1）；`models/item/` 6 个新物品模型；`blockstates/` 6 个新文件（`wattle_daub_wall.json` 等）；`loot_tables/blocks/` 5 个新表（post_base、formwork_earth_wall、pottery_drain_pipe、wattle_daub_wall、thatch_eave；板门用 `getDrops` 不建表）；`recipes/handcraft/wattle_daub_wall.json` 1 张。旧 `wattle_daub` 的贴图/模型/blockstate/物品模型/配方/掉落表全部与 A 期一致、无改动。
- `lang/en_us.json`、`lang/zh_cn.json`：每个方块一条 `block.forgeborneodyssey.<id>`。
- 生成脚本：`tools/dev/gen_xia_settlement_c1.py`（纯 stdlib 写 PNG/JSON，可重跑；与 B1/B2 脚本同规矩）。

## 四、验收

1. `validate_model_refs.mjs` 无缺失引用；模型面片无共面重叠（`model_coplanar_check.py`）。
2. `gradlew reobfJar --daemon` 通过；jar 内含 6 个方块类、贴图、模型、blockstate、lang。
3. 创造物品栏能拿到 6 个新物品并正常放置；柱础上能立细木柱；陶管右击切形/潜行转朝向；板门放置成两格高、右击开关、敲任一半各掉一个；木骨泥墙板四邻连成墙；檐口潜行空手转四向；旧 `wattle_daub` 仍是整块泥墙，旧存档与旧屋模板不受影响。
