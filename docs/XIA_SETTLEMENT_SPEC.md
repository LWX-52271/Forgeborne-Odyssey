# 聚落生成 · 可执行规格（A）

> 目标：世界生成时自然出现「井 + 房 + 矮墙 + 土路」的夏朝聚落，村民在聚落里出生、各自有家。
> 版本：0.1.19 期间；不做存档迁移，旧档不回溯。

## 一、现状核对（先纠一个硬问题）

`PitHouseFeature`、`SmallWellFeature`、`StoragePitFeature`、`SettlementFeature` 四个类都这么开头：

```java
if (!(level instanceof ServerLevel serverLevel)) {
    return false;
}
```

而世界生成时 `FeaturePlaceContext#level()` 给的是 `WorldGenRegion`（`WorldGenLevel` 的实现，**不是** `ServerLevel`）。
所以现在 `data/forgeborneodyssey/forge/biome_modifier/` 里那批房屋/井的 modifier **全部空转**——世界里刷不出房，只有结构面板（`PlaceStructurePacket`）手动放才见效。

结论：A 的第一步不是加 modifier，而是让 feature 能在 `WorldGenLevel` 上干活。

## 二、生成链路改造

| 项 | 做法 |
| --- | --- |
| 取模板 | `ServerLevel server = level.getLevel();`（`WorldGenLevel#getLevel` 返回真实 ServerLevel），模板从 `server.getStructureManager()` 取 |
| 落方块 | 仍然用 `level`（`WorldGenLevel extends ServerLevelAccessor`），写进当前 chunk 的生成区域 |
| 垂直对齐 | `HouseGround.surfaceTop(level, x, z)` 取「最上一层非空气方块」：worldgen 里 `WorldGenRegion#getHeight` 返回地表+1、`/place feature` 直接用 ServerLevel 返回地表本身，所以先取高度再往下扫到非空气块，两种上下文统一。模板的「户外地面层」`HouseGround.top(name)` 就落在这个 y 上：聚落里 `cornerY = pos.y - HouseGround.top(name)`，散房里 `cornerY = surfaceTop - HouseGround.top(name)`。2026-12-11 按实机反馈整体再降一格（原为 `pos.y + 1 - top`，高了一格） |
| 草方块层高 | 不再做模板试放探测（生成区域外写不了），改成 `HouseGround.top(name)` 硬表：方形/圆单室/圆深坑/圆形地面房 = 2，双室/带厅 = 1，廊房/高架房 = 0（四角列实测） |
| 木钩子 | `WorldGenRegion` 里拿不到 BlockEntity，worldgen 下只放钩子方块、不挂物品；手动放置路径保持原样 |

`PitHouseFeature` / `SmallWellFeature` / `StoragePitFeature` 同样改一遍（它们比聚落更早失效，顺手修）。

## 三、聚落布局参数

| 参数 | 取值 | 说明 |
| --- | --- | --- |
| 生成频率 | `rarity_filter` chance **160** | 约每 160 个候选点一处；配合 `in_square` + `heightmap` |
| 房子数 | 3 ~ 5 | `3 + random.nextInt(3)`；四象限基准中心 (±11, ±11) 可抖 ±1，第 5 栋窄房在非工坊侧轴心 (0, ±12)；详细约束见 `XIA_SETTLEMENT_LAYOUT_SPEC.md` |
| 中心位置 | **钉在 chunk 正中** | feature 的写方块范围只有当前 chunk ±1 块（约 48 格），所有写入限制在中心 ±23 内 |
| 地形 | **保留原地起伏**（总坡差 ≤4），只清树、不整块推平 | 仅压平广场/门内/每栋房脚印/工坊院；墙体逐列贴各自地面 |
| 围墙 | 不规则圆角超椭圆（A=20.8，p=4.4~4.8，半径扰动 ±3.6%），逐列贴地 | 东/西或南/北两座门楼，门洞净宽 5；不再用方形墙 |
| 井 | 房子 ≤3 用小井，≥4 用 4×4 大井 | 沿用现状 |
| 土路 | 3 格宽主路贯穿两门与广场（±1 格轻微摆动、逐格缓坡）；每栋房门 3 格宽入户巷按每格 ≤1 接主路 | 广场圆内保留夯土 |
| 工坊院 | 垂直主路的轴带 x=±4，z=side*7..18 | 粗土面 + 成行物件；不再有沿街随机草棚、墙根/门前/广场外缘杂物 |
| 绿化 | 无第 5 栋时另一轴带四棵树成行；3 栋时空象限三棵树 | 装饰做减法，保持村落整洁 |

## 三点五、门口净空（模板硬规则）

- 门洞净空按「站立面往上 ≥2 格」算：`straw_curtain` 无碰撞匣、`straw_door` 占所在格（两格门就是两格净空）。
- 五份坑屋模板原来在门外那列把 `thatch_roof_upper` 压在台阶正上方，站立面上只剩 1 格，1.3 格高的村民卡在「楼梯与草屋顶之间」。现在把 `square_shallow_pit_house`、`round_single_chamber_pit_house`、`two_room_pit_house` 三份门檐那一格换成 `forgeborneodyssey:woven_awning`（草编棚，4/16 厚、无碰撞干扰），站立面往上留足 2 格；`raised_platform_house` 门侧本来就是泥墙没有草檐，不用换。原文件备份在 `structures/*.nbt.bak`。
- 以后加模板：门口那一列从站立面往上数两格必须是空气或草帘，否则村民进不去。
- **门口整平（2026-12-11）**：台阶本身在模板第 G 层、跟草方块齐平（五份带台阶的模板逐层核过），所以「台阶高一格」不是模板错层，而是门前的**地形**比房子地面层低。现在每次摆房之后调 `HouseGround.levelDoorApron(...)`：从门口部件沿「朝门外」方向取 2 格深、左右各 1 格（3×2），落在模板足迹之外的格子，把该格补成 `粗土`、其上 2 格清空。整平带只动足迹外的地形，不碰墙体。
- 副作用预期：整平带落在新生成的区块上；已生成的旧聚落不会自己变平。

## 三点六、木构与挂件（2026-12-11）

- 木构就是模组已有的 `timber_pillar`（`axis=y` 立柱、`axis=x/z` 横梁）。**模板本身已经有柱与梁**（方形浅穴 28 块、圆深穴 60、长廊 51…），所以不要再往模板里加柱/梁——两次乱加（屋心十字横梁、墙内侧立柱）都被用户回滚了。
- 2026-12-11 现状：八份模板已全部恢复到加东西之前的原样（`D:/tmp/nbt_backup/*.nbt.prebeam`）；挂件部分保留。
- 若以后要做「木骨泥墙」的墙面木构，先拿用户已放置的参考建筑（截图或导出的 .nbt）对齐柱子/梁的位置再动手，不要自己推断。
- 屋里挂东西：`SettlementFeature.placeInteriorHook(...)` 在摆完房后从门口往里走 1~8 格，遇到墙就在墙前那格挂 `wooden_hook`，`FACING` 朝屋内；挂件由 `pickHangable(random)` 从陶罐/纤维绳/水囊/草筐/干皮/鞣革/骨鱼钩里抽。门口外侧仍保留原来那只钩子（`placeHook`）。
- 钩子的挂件存在 BlockEntity 里，NBT 模板存不下，所以只能靠世界生成后的后处理填；以后加新挂件记得同步 `pickHangable` 与 `hangable` 物品标签。


## 四、村民进驻（延迟生成）

worldgen 阶段 `ServerLevel.addFreshEntity` 不可靠（chunk 还没 tick，实体可能被丢）。
做法：井口旁放一个**聚落核心方块** `settlement_core`（无模型、无碰撞、不可见），带 BlockEntity：

1. `tick()` 只在服务端跑一次（`spawned` 标志 + `setChanged`）。
2. 首次 tick：在 24 格内找所有 `STRAW_MAT`（草席），把同房相邻（横竖斜距 ≤4 格，跨房 ≥8 格）的草席并成一户；**一户住 2 位成年人**，3~5 栋房即 6 / 8 / 10 位成年人（最多 5 户 10 人），每户多出来的第三领席只是家具；每个随机家庭先按家庭分组、成年名单洗牌后每户取两领不同的席；再按人口补 2~4 个儿童（`1 + adults / 5 + rand(0..1)`，上限 4，且一家最多一个，分散到不同家庭）。
3. 生成：`new XiaVillagerEntity(type, level)` → `setVariant(...)` → `setHomePos(matPos)` → `moveTo(席边)`；
   儿童用 `ModEntities.XIA_VILLAGER_CHILD`。
4. 朝向：面向井心（`setYRot`/`setYHeadRot` 同值），进村第一眼看到的是围着井站的人。
5. 身份配额（`buildRoster`）：每村酋长 1、长老 1；五口以上陶匠 1（十口以上 2）；九口以上武士 1；剩下的全部是男女劳力，按女性先排平摊（`WOMAN`/`VILLAGER` 各约一半）。补员（`replenish`）每 10 秒：只补不足 2 位成年人的户、只占该户空闲的席，用同一份配额表（`pickMissingVariant`）先补酋长/长老/陶匠/武士；孩子跟大人挤席、不占床位，幼年不补员。`XiaVillagerVariant#spawnWeight` 只用于刷怪蛋/手动生成的随机成年变体。
6. 儿童体型动画已由控制器 speed 1.45 处理，无需额外资源。

## 五、改动文件清单

```
新增
  src/main/java/.../blocks/SettlementCoreBlock.java
  src/main/java/.../blocks/SettlementCoreBlockEntity.java
  src/main/resources/data/forgeborneodyssey/forge/biome_modifier/add_settlement.json
  src/main/resources/assets/forgeborneodyssey/blockstates/settlement_core.json
  src/main/resources/assets/forgeborneodyssey/models/block/settlement_core.json   （空 elements，不可见）
修改
  world/SettlementFeature.java      去掉 instanceof、加矮墙、门口铺席、放核心方块
  world/PitHouseFeature.java        取模板方式同改
  world/SmallWellFeature.java       取模板方式同改
  world/StoragePitFeature.java      取模板方式同改
  core/registration/ModBlocks.java  注册 settlement_core + BE
  entities/XiaVillagerEntity.java   增加 public setHomePos(BlockPos)
  resources/.../lang/*.json         block.forgeborneodyssey.settlement_core
  worldgen/placed_feature/settlement_placed.json  加 rarity_filter
```

## 六、验收

- 新开世界飞图找：不规则的圆角起伏围墙 + 两座门楼 + 圆形夯土广场与井 + 3~5 栋各自成台地、门朝主路的房 + 工坊院 + 入户土路；村内保留缓坡起伏。
- 进村 2 秒后出现 6/8/10 位成年人（每户 2 人）+ 2~4 个儿童（一家最多一个），站在自家草席旁、面朝井。
- 夜里回席躺下（已有行为），白天去本命工作站。
- 旧档不受影响；`/place feature forgeborneodyssey:settlement ~ ~ ~` 可手动召唤调试。
