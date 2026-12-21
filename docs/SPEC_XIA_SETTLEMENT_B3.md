# 夏朝聚落 B3：自然村（无墙版）技术规格

> 依据 `docs/XIA_SETTLEMENT_V3_BLOCKKIT.md` 第二节谱系与 B1/B2 已交付方块；目标：「河边自然村，无墙，60~80 格」。

## 1. 形态与数量

| 项 | 规格 | 本实现的落法 |
|---|---|---|
| 规模 | 60~80 格，无夯土墙、无门楼 | 可见范围直径约 74~88 格（外缘半径 37~44，3/5/7 次谐波起伏）；外缘 9 格宽度按 smoothstep 缓回原地形高度（±10 格内），整平区顶面一律铺草方块+绿化 |
| 住户 | 8~10 户分 2~3 簇 | 2 簇时 8~9 户、3 簇时 9~10 户；现有 8 种房屋模板（新增抬台式 raised_platform_house）随机复用，门朝簇心；户间距 1 格；随机尝试 700 次 + 全村系统扫描兜底，保证每簇户数 |
| 井 | 2~3 口 | 村心 1 口 4×4 大井（木框井筒+井台）；空地上再随机放 1~2 口 1×1 小井（井台石+井圈，井底有水） |
| 窖穴群 | 4~6 个 | 带盖窖穴口 `storage_pit_mouth` 抬高一格（放在 `baseY+1`）、下挖 1×1 两口深转 2×2，夯壁夯底，坑底 1~2 只陶罐 |
| 灰坑 | 2~4 个 | 2~3 格见方、下挖 1 格，坑底铺灰烬碎屑 `ash_litter`，偶有碎陶片 `pottery_litter`（重做：6 块小陶片模型＋分片图集贴图） |
| 陶窑 | 2 座 | 每座 1 台 `pit_kiln`（随机朝向）+ 旁边一堆 `kiln_ash_pile` |
| 畜圈 | 1~2 个 | 7~9 × 8~11 栅栏圈，朝村心一侧留 1 格 `pen_gate`（关闭，右击开门）；圈内放 1 个 `wood_trough`（朝向随机，预装 8 份麦作料）；随机尝试 600 次 + 全村系统扫描兜底，保证生成 |
| 田块 | 4~6 块 | 6~7 × 7~8；外圈 1 圈 `field_ridge`（直垄/转角按邻接自动定形），内圈耕地 `farmland`（湿润度 7）+ 作物（AGE 2~6）；前 4 块必含粟、黍、稻、豆各一种，多出的随机；稻田内每 3 列留 1 列水渠（水源，保证 ±4 格内有水）；随机尝试 600 次 + 系统扫描兜底，保证每块都生成 |
| 路 | 路土 | 村心半径 3 格铺 `road_soil` 小广场；从村心到每个簇心各一条 3 格宽 L 形路土路（遇已有建筑/田/畜圈避让） |
| 平民墓 | 村外 20~30 格，陶器随葬，不出青铜 | 2~3 簇，每簇 3~5 座（共 6~12 座），位于村外半径 52~66 格；每座 2×1 竖井 2 格深，一格底放陶鬲 `pottery_li`、另一格底铺碎陶 `pottery_litter`，无任何青铜/铁器 |

## 2. 生成方式

- 新建结构类型 `forgeborneodyssey:xia_village`（`world/XiaVillageStructure`）与单块 `XiaVillagePiece`，`step=surface_structures`，`terrain_adaptation=none`。
- 选址（`findGenerationPoint`）：
  1. 生物群系带 `#forgeborneodyssey:has_xia_village`：温带平原/森林/萨凡纳/草甸类；
  2. 「河边」：在中心 60 格半径内按 4 格步长采样噪声生物群系，须出现 river 类群系；
  3. 中心地表高度 63~200（海平面以上）；
  4. 半径 28 格内按 4 格步长采样，所有高度与中心差 ≤4 格；半径 40 格内抽样差 ≤14 格，否则不生成（保证削平后不形成悬崖）。
- 撒点密度：`random_spread` spacing=18、separation=6（线性、salt 57190831）→ 候选密度约 1/324 区块（对应「先试 1/300」），经群系+河+平整筛选后更低。
- 本版改动（2026-12-16 验收反馈）：外缘延长缓坡、顶面一律铺草并绿化、户数 8~10 且带系统扫描兜底、窖口盖抬到 `baseY+1`、碎陶片重做模型与贴图；畜圈与田块**提前到房屋之后立即占位**（`inFlat` 按角度用满整平核 28~35 格），随机 600 次失败后常规尺寸网格→紧凑 5×6 网格两层兜底；模板放置 `setKnownShape(true)` 修草席被拆；整平跳过含原木/树叶的列修半截树。
- 跨区块：结构 boundingBox 半径 70（±x、±z），y 为 `baseY-18 .. baseY+42`。`postProcess` 只在本区块的 `writeBox` 内写方块；模板用 `StructurePlaceSettings.setBoundingBox(writeBox).setKnownShape(true)` 让 `placeInWorld` 自己过滤并保留双格草席/门；其余所有写入走 `put()` 过滤。房屋、田、路、绿化的判定条件都用 `inFlat`/`outerRadius` 按角度算，postProcess 触发 buildVillage 的半径也放大到 FLAT_LIMIT+4=39。布局只由 `seed/baseY/中心` 决定、每次 `postProcess` 全量确定性重算，因此各区块拼出来的是同一座村。
- 地形整平：每个区块只处理自己的列：取地表实顶 → 村内平坦区（半径 R(θ)-9，R∈[37,44]，整平核半径 28~35）压到 `baseY`；外缘 9 格按 smoothstep 混合回原地形（±10 格内）；整平区内清空地面以上至 `baseY+42`（含原木/树叶的列整列跳过，保留完整树木），顶面一律铺草方块，之后建筑、田、路再覆盖顶面。
- 可放地块的「整平核」按角度判断（`inFlat`：四角各自 `r ≤ outerRadius(θ)-BLEND-1`），不再用固定 28 圆；buildVillage 的区块触发半径放大到 `FLAT_LIMIT+4=39`。
- 放置顺序：村心大井 → 房屋 → **畜圈、田块先占位** → 小井 → 窖穴 → 灰坑 → 陶窑 → 路土 → 绿化。畜圈/田块先随机尝试（各 600 次），失败后两层系统网格扫描：常规尺寸（畜圈 7×8、田 6×7）→ 紧凑尺寸（均 5×6），保证每个村至少有 1 个畜圈、4 块田（含粟黍稻豆各一）。
- 门坪（3×2 粗泥地）下补土（若目标低于原地形）、上方清空 8 格，保证门口不会被整平残留的高台堵住。
- 地基高度 `baseY` 记录在 piece NBT（`BaseY`/`Seed`），无其它存档状态；`SUN_LIGHT` 等常规方块更新用 flag 2。

## 3. 村核心（`village_core`）

- 新隐形方块 `village_core` + 专用 BE 类型 `village_core_block_entity`，放在村心广场井旁地面下一格（`baseY-1`），不占可通行空间、不发光、无碰撞、不掉落、无物品。
- 复用 `SettlementCoreBlockEntity` 的发村民逻辑，按方块类型区分「老城邑核心」与「自然村核心」：
  - 扫描草席半径：24 → 40；认人头半径：48 → 56；
  - 成人上限：10 → 24（8~10 户 × 2 成人 = 16~20，上限留冗余）；儿童上限：4 → 6；
  - 身份配额沿用原表（酋长、长老、陶匠×2、武士 1、余下男女劳力平分）；儿童数按 `min(1+adults/5+rand(2), 6)` 得 4~6。
- 首次刷出村民后（`spawned=true`）额外执行一次 `AnimalsSpawned`：
  - 扫描核心 42 格内的 `wood_trough`；每个槽 10 格内若没有猪/牛/羊/狼，则按槽位哈希选畜种（牛/猪/羊），在槽旁可站立草方格刷 2~3 只、`setPersistenceRequired()`；实体加入世界时由现有 `TroughEatGoal` 自动接管吃料（每口减 1 份，2~4 分钟后回来再吃）。
  - `AnimalsSpawned` 写入 NBT，避免重复刷。
- 村民/儿童仍由 chunk 首次 tick 后生成（worldgen 阶段不刷实体）。

## 4. 注册与资源清单

- `ModBlocks`：`VILLAGE_CORE`、`VILLAGE_CORE_BLOCK_ENTITY`；`blocks/VillageCoreBlock`（继承 SettlementCoreBlock，仅覆盖 newBlockEntity）。
- `ModStructures`：`XIA_VILLAGE`、`XIA_VILLAGE_PIECE`。
- `ForgeborneOdyssey`：`RegistrySetBuilder` 的 STRUCTURE / STRUCTURE_SET 两段各加 `XiaVillageGeneration::bootstrapStructure(Set)`。
- `world/XiaVillageGeneration`、`XiaVillageStructure`、`XiaVillagePiece`（新增）。
- 资源：
  - `data/forgeborneodyssey/worldgen/structure/xia_village.json`
  - `data/forgeborneodyssey/worldgen/structure_set/xia_village.json`
  - `data/forgeborneodyssey/tags/worldgen/biome/has_xia_village.json`
  - `assets/forgeborneodyssey/blockstates/village_core.json`（复用 settlement_core 模型）
- 不新增物品、配方、贴图；不改动已有 7 个房屋模板与 B2 作物。

## 5. 验收要点

1. `/locate structure forgeborneodyssey:xia_village` 能找到；村无墙无门楼，规模约 60~80 格。
2. 8~10 栋房分 2~3 簇，房屋不悬空、不互相穿插，门有出入空地；村心大井 + 1~2 口小井。
3. 窖穴口可开合取物、坑底有陶罐；灰坑底是灰烬层；2 座陶窑带灰堆。
4. 1~2 个畜圈栅栏连接正确、栏门可开合；槽内有料堆（8 份），首刷后圈内有牛/猪/羊，会走到槽边低头吃料、料堆减少。
5. 4~6 块田：外圈田垄转角正确、内圈耕地+作物；稻田水渠有水且稻长势正常；粟黍豆不要求水。
6. 村外 2~3 簇陶鬲随葬平民墓，无青铜。
7. 村民 16~20 成人 + 4~6 儿童：屋中草席被认作床位，夜归家、陶匠在窑边干活；杀一位成人后约 10 秒补回。
8. 村边与原地形过渡自然，树不被留成浮空树冠；跨区块边界无裂缝/无 "Detected setBlock in a far chunk" 日志。

## 6. 修订记录（2026-12-16 晚）

- 村内整平顶面由「沿用原地表方块」改为**一律草方块**；整平区空地上新增绿化：按坐标哈希约 30% 格子长短草/蕨/野花（蒲公英、虞美人、矢车菊、滨菊、蓝花琉璃繁缕）/高草，另按种子撒 6~8 棵橡树或白桦小树（树干 4~5 格、树冠避让房屋/田/圈/井/路/门坪）。修复碎陶片黑紫块：模型 element rotation 角度非法（-20/15/-18/25/-8 不在 ±22.5/±45/0 允许集内）导致整个模型解析失败，已全部改为 ±22.5。
