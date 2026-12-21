# 夏朝聚落村民 · 模型与动画（2026-12-09）

> 用 Blockbench 做的第一个「人」：草原/平原聚落里的普通村民。后续做进模组，当聚落生成时的住户。
> 预览图：[`xia_villager_preview.png`](xia_villager_preview.png)

## 一、规格

| 项 | 值 |
| --- | --- |
| 尺度 | 28 单位高（1.75 格），一格 = 16 单位；朝向 -Z，模型右手在 +X |
| 立方体 | 28 个，22 根骨骼 |
| 贴图 | `xia_villager.png` 128×128（2 px/单位，手写 per-face 图集） |
| 动画 | `idle` 2.5s / `walk` 1.0s / `work` 1.5s / `sleep` 6.0s，均循环（`strike` 0.5s 一次性），关键帧全部落在 1/24s 帧格上 |
| 源文件 | `tools/dev/bb/xia_villager.bbmodel` |

资源路径（已在仓库里）：

```
assets/forgeborneodyssey/geo/xia_villager.geo.json
assets/forgeborneodyssey/animations/xia_villager.animation.json
assets/forgeborneodyssey/textures/entity/xia_villager.png
```

离线校验：geo 0 error（4 条「纯关节骨骼没有 cube」提示，root/neck/shoulder 是有意留空）、anim 0 error 0 warning。

## 二、服饰：哪些是考古实证、哪些是合理复原

**上衣下裳 + 交领右衽**：二里头—夏家店下层这一段的普通人只有麻/葛平纹布，无染色或只染赭石；上衣交领右衽（左襟压右襟）、下裳为筒裙式，腰束带。上身做成米黄麻布 `linen`，领缘、下摆压深褐 `trim`，前胸画交领 V 与一条闭合缝线。

**蔽膝（前腹垂布）**：商周礼制里明确，夏这一段属于**推断**。做成赭石染的窄幅垂布（`ochre`），上缘掖进腰带，下摆到裙摆中段。

**腰带 + 布结**：皮革/织带都说得通，做深褐宽带，正面一个布结；右侧挂一个皮袋（装火石、谷种）。

**绑腿**：行縢在秦汉有明确实物，夏代没有直接证据，按田间劳作的实际需要补的（割草、走泥地防虫蛇）——这是**复原取舍**，不是实证。

**鞋**：草编底 + 两道草绳横带（麻鞋/草鞋这个层级不需要证据也说得通）。

**头**：布包头（`scarf`）压住额发，脑后一个低髻用骨笄别住（骨笄在二里头有实物）。不做冠——冠是贵族的东西。

**佩饰**：胸口一枚绿松石小坠（二里头嵌绿松石铜牌饰是标志性器物，这里缩小成平民也会戴的坠子），这是全模型唯一的亮色。

体块级别按「原版量级」来：整身只有头、帽、髻、躯干、领、腰带、裙、蔽膝、胸坠、四肢、脚这些大块，细节只在 1–2 px 的贴图层面做，不倒角、不加薄片。

**质感**：麻布的每块面在底色上压了一层 2px 织格 + 每行一道纬线暗线 + 自上而下 4% 的褶影，皮肤只做 ±4% 的斑驳加零星深孔，头发按纵向丝缕、草鞋按斜向草茎、皮革按横向纹做——远看是布，近看不是色块。

## 三、动画

| 名称 | 时长 | 内容 |
| --- | --- | --- |
| `animation.xia_villager.idle` | 2.5s | 呼吸起伏（hips 上下 0.3）+ 头部左右各 13° 缓慢张望（同一帧上 x/y/z 三个轴向写在同一关键帧里）+ 手臂微摆 + 髻/皮袋轻晃 |
| `animation.xia_villager.walk` | 1.0s | 四拍步行：大腿 ±22°、小腿摆动相屈膝 30°、脚踝贴地 ±10°，手臂反相 ±18°，躯干前倾 3°、髋部上下 0.25 |
| `animation.xia_villager.work` | 1.5s | **左右手交替捶打**：单臂抬起（上臂 52°、小臂 46°，手落在胸前偏下 8 单位）→ 线性下砸到腰线（上臂 16°、小臂 8°）→ 回弹；另一只手垂在身侧，躯干随下捶前倾 13°、低头 12°、髋降 0.3（脚底始终贴地） |
| `animation.xia_villager.strike` | 0.5s | 一次性抡击（族长/武士受击时播）：右臂先沉身蓄力、再向前上方送出，躯干跟一口气，末帧回零，`loop:false` |
| `animation.xia_villager.sleep` | 6.0s | 躺下睡：`hips` 绕 X +90° 把整个人放平（头朝 +Z、脚朝 −Z、脸朝上），髋降到 −10.3 落在草席面；胸/腹随呼吸微起伏 0.14，睡中间头慢慢左右各转 5°，双臂摊在体侧（z ±12），头顶草席一端像枕着 |
| `animation.xia_villager.duck` | 1.6s | 蹲行：`hips` 前倾 38° 且髋降到 −2.2，`spine` 再折 38°、`chest` 10°、头回抬 −78° 保持看前方，双臂前垂 26°/34°，双腿屈膝 32°/−50°；实测头顶 **1.27 格**（压进 1.3 的碰撞箱），髋部呼吸 ±0.12 |

`work` 是为聚落「一眼看出有活干」准备的：GeckoLib 侧按状态切 `thenLoop("work")` 即可，不需要道具。**第一版是双臂同步前扑，看着像振翅**（2026-12-10 用户反馈「工作的动画太奇怪了」），已改成单臂交替捶打。工作只在**本命工作站前**播放（同日用户要求「工作的时候应该对着对应工作台」）：站到台前、身体和头一起拧向方块中心才触发，离开就停；站在空地上不再凭空捶。

**循环不卡顿的两条硬规矩**（踩过）：①关键帧时间必须落在 1/24s 帧格上（Bedrock 导出按帧取整），否则导出后时间被吸到最近的 1/24，最后一个关键帧会被推到 `animation_length` 之外，播放到结尾时永远到不了终点姿态、循环回起点就跳一下——表现为「待机一动一顿」。②同一骨骼同一时间只能有一组关键帧：分几次、每次只填一个轴，会在同一时间堆出多组关键帧，导出时只剩一组，另外两个轴的摆动直接丢失（`animation_length` 用整数帧，`idle` 2.5s=60 帧、`work` 1.25s=30 帧就是这么定的）。

**手写 JSON 的符号规矩**（2026-12-10 踩过「睡了浮起来两格高」）：Blockbench 导出的 geo 是 X 镜像的，所以**rotation 的 X、Y 要取负**；**position 只有 X 取负，Y、Z 保持原样**（GeckoLib `RenderUtils.translateMatrixToBone` 写的是 `(-posX, +posY, +posZ)/16`，`rotateMatrixAroundBone` 直接用 `getRotX/Y/Z` 的弧度）。判定基准：BB 导出的 `idle` 里 hips position y 是 `+0.3`（向上抬），照它的符号写就不会错。把 position 的 Y 也取负的后果是整段竖直位移反向——躺下会离席面高 0.64 格，蹲/捶打会把下身抬起来。

## 四、接线（已进游戏）

| 文件 | 作用 |
| --- | --- |
| `entities/XiaVillagerVariant.java` | 七个变体的资产名、中文名、抽签权重（10/10/6/6/4/2/0） |
| `entities/XiaVillagerEntity.java` | `extends PathfinderMob implements GeoEntity`；同步变体与工作状态；三条动画；服务端空闲计时器随机触发捶打 |
| `client/model/XiaVillagerModel.java` | `GeoModel`，几何/贴图按 `variant.assetName()` 拼路径，动画固定一份 |
| `client/renderer/XiaVillagerRenderer.java` | `GeoEntityRenderer`，`shadowRadius = 0.42` |

注册位置：`ModEntities`（`xia_villager` 0.6×1.75、`xia_villager_child` 0.45×1.2）、`ModItems`（两个刷怪蛋）、`ClientEventHandler.registerRenderers`、`ForgeborneOdyssey.onEntityAttributeCreation`。

**动画名必须写全名**：GeckoLib 4.8 的 `AnimationProcessor.buildAnimationQueue` 直接拿 `RawAnimation` 里的字符串去动画文件的 `animations` 表里查（jar 里唯一带 `animation.` 的字符串是 `DefaultedGeoModel` 的 `.animation.json` 路径后缀，没有任何自动加前缀的逻辑）。所以 `thenLoop("animation.xia_villager.idle")`，写短名 `idle` 会查不到、实体直接定格。

**怎么用**：

```
/summon forgeborneodyssey:xia_villager ~ ~ ~                      # 按权重抽：成年/女性各 10、老人/陶匠各 6、武士 4、族长 2
/summon forgeborneodyssey:xia_villager ~ ~ ~ {Variant:4}          # 钉死变体（0 成年 1 女性 2 老人 3 陶匠 4 武士 5 族长）
/summon forgeborneodyssey:xia_villager_child ~ ~ ~                # 儿童（独立实体类型，碰撞箱更小）
```

刷怪蛋：`夏朝村民刷怪蛋`（随机成年变体）、`夏朝儿童刷怪蛋`，已在创造物品栏里。村民只在走到本命工作站前才干活（`work` 动画 + 对应粒子），且身体面向工作台；走动时切 `walk`、停下切 `idle`，过渡 5 tick；不打人、不嚎叫，被动。

**贴图维护**：工程里只保留一张贴图。每次换图要么在 Blockbench 里删掉旧贴图、要么只改文件名覆盖同一张 PNG——工程里堆着多张贴图时，3D 预览会一直显示最早那张，改了半天以为没生效。

## 五、变体：七个角色

七个角色与基础版**共用 22 根骨骼和同一套动画**（动画只绑骨骼名，不绑几何），区别只在尺寸、几个部件与配色。

| 变体 | 尺寸（x/y/z 系数） | 专属部件 | 辨识点 |
| --- | --- | --- | --- |
| 基础 · 成年男性 | 1 / 1 / 1 | — | 赭色蔽膝、麻布交领 |
| 女性 | 0.93 / 0.96 / 0.96 | `hair_tail`（脑后长发，塞在兜帽下） | 黑发、细眉、裙摆加长到 5.9 单位、蔽膝改麻布+底边赭红条 |
| 老人 | 0.97 / 0.93 / 0.97 | `beard` + `beard_tip`（两段胡须错位 0.1 避免共面） | 灰白头发与胡须、眼角与额头皱纹、肩更窄 |
| 陶匠 | 1.0 / 0.99 / 1.0 | 无（改部件尺寸） | 皮革围裙加宽加长、小臂与手染陶土色、赭色头巾 |
| 族长 | 1.0 / 1.0 / 1.0 | `crown` + `crest`（冠顶玉片）、`staff` + `staff_head`（玉钺杖） | 深色冠 + 1px 玉环、玉钺、更宽的裙摆 |
| 武士 | 1.0 / 1.0 / 1.0 | `vest`（皮甲）、`pad_left`/`pad_right`（髹肩）、`spear` + `spear_tip`（骨矛） | 皮甲 V 领 + 骨钉、肩甲、矛高过头顶 |
| 儿童 | 0.68（头与发髻不缩） | 无（改部件尺寸） | 头身比 1:2.2、短眉圆脸、裙长齐膝 |

资源（每个变体各一套 geo + 贴图，动画复用基础版那一份）：

```
geo/xia_villager_{,woman,elder,potter,chief,warrior,child}.geo.json
animations/xia_villager.animation.json          # 七个变体共用
  textures/entity/xia_villager{,_woman,_elder,_potter,_chief,_warrior,_child}.png
```

贴图尺寸：基础/女性/老人/陶匠/儿童 128×128，族长/武士 256×256（多了冠/甲/武器部件）。

**变体管线**（改一个变体只动数据，不重建模型）：

1. `tools/dev/bb/gen_variants.py` 里的变体表：`scale`（整体缩放）、`add`（新增立方体）、`edit`（改已有立方体的 from/to）、`pal`（换调色板）、`mat`（把某个立方体改材质）、`tex`（贴图尺寸 128/256）、`head_rigid`（儿童：头不随身体缩放，只整体下移）、`flags`（`feminine` 细眉/去胡茬/腮红、`apron_linen` 围裙改麻布、`moustache` 胡须嘴线、`child` 短眉圆脸）。
2. 脚本产出三件东西：spec（骨骼+立方体+每面 UV 矩形）、贴图、`spec_<key>.json`。
3. 贴图的 UV 用阶梯式 shelf 排布（宽面一行、扁面一行；加部件后可换成首适应行装箱），加一个立方体也不会撞车。
4. 几何导出走 `tools/dev/bb/gen_geo.py`（spec → Bedrock geo），并在写完后跑 `mc-model-check geo` 校验；它已用基础版与族长/武士的 Blockbench 导出做过零差异往返验证（含 X 轴镜像与上/下面负 `uv_size` 两条约定）。

> 坑：Blockbench 的 `Group.all` / `Cube.all` / `Outliner.root` 是**跨 tab 的全局状态**。同一次会话里同时开着两个工程再 `new_project` 建组，骨骼树会嵌套重复（曾导出成 108 骨骼/202 立方体），所以变体几何走脚本导出，不依赖多 tab 下的 `export_model`。

## 五½、行为（实体侧）

| 行为 | 触发 | 实现 |
| --- | --- | --- |
| 岗位干活 | 闲着时随机（冷却 10~26 秒）在 12 格内找本命工作站，走到**台前那一格**站定（方块有 FACING 就站正面），身体与头都朝方块，干 6~12 秒 | `XiaVillagerEntity.WorkAtStationGoal`：`findStation()` 随机抽点 32 次，`pickStand()` 先试 FACING 面、再试四邻空格（脚下要实心），到站 0.95 格内 `startStationWork()` 播 `work` 并按变体溅粒子 |
| 儿童碎步 | 常态 | 同一条 `walk`/`idle` 用 `setAnimationSpeedHandler` 对儿童放 1.45 倍速，不改动画本身 |
| 抡武器 | 被生物打中 | 族长/武士在 `hurt()` 里 `triggerAnim("main", "strike")`，播一次 `animation.xia_villager.strike` |
| 躺下睡 | 夜里走到认领的草席前 | `HomeGoal` 到 1.5 格内调 `trySleep(草席)`：按 `BedBlock.PART/FACING` 求出头脚两格，实体摆到**两张中间**（脚格中心 + facing×0.5，再 +0.166 格补身体中心；y = 席面碰撞顶（2 像素厚 → 0.125，取 `getShape().max(Y)` 而不是原版床的 0.5625））、`yaw = atan2(facing.x, -facing.z)` 让动画里的 +Z（头）对准床头，关重力 + 关碰撞；主控制器最先判 `isAsleep()` 切 `sleep`。**不能用 `setPose(Pose.SLEEPING)`**：原版渲染器看到 SLEEPING 就跳过 `180-yaw` 旋转，模型会与床成直角、看着像躺在席子旁边。实体每 10 tick 按席面碰撞顶重贴一次位置（旧存档里按床高摆的浮空会在半秒内落下来）；yaw 用 `atan2(facing.z, facing.x) - 90°`，让动画的头朝床头（写成 `atan2(dx, -dz)` 会差 180°、头脚颠倒）。天亮 / 被打 / 床被挖掉 → `wakeUp()` 还原并挪到床边空地 |

本命工作站：基础=石臼、女性=织机、老人=磨石、陶匠=陶轮、武士=木工墩；族长与儿童没有（不干粗活）。

| 行为 | 触发 | 实现 |
| --- | --- | --- |
| 开门 | 走到关着的草门前 | `registerGoals` 加 `OpenDoorGoal(this, false)`（优先级 2，和闲逛同级）；构造器把 `GroundPathNavigation` 的 `setCanOpenDoors(true)` / `setCanPassDoors(true)` 都打开；草门 `StrawDoorBlock extends DoorBlock` 必须写进 `data/minecraft/tags/blocks/wooden_doors.json`——`OpenDoorGoal` 是按 `BlockTags.WOODEN_DOORS` 认门的，不挂标签它永远不推 |
| 掀草帘 | 走着撞进草帘那一格 | `updateCurtain()`：按移动方向前方 2 格找 `StrawCurtainBlock` 且 `OPEN=false`，置开、记下坐标、60 tick 后若格子里没别人再放下（有人就 +20 tick 重试） |
| 低顶弯腰 | 站直会顶到方块 | `getDimensions()` 把寻路身高固定 1.3 格（草屋顶离地常 1.5 格，按 1.75 算寻路直接判“过不去”、村民永远不进屋）；`updateDucking()` 每 tick 用 1.75 的站立 AABB 试 `noCollision`，被挡就置同步位 `DATA_DUCKING`，主控制器在 `sleep` 之后、`moving` 之前判 `DUCK` |

### 低顶与门（2026-12-11 新增）

- **草帘碰撞恒为空**：`StrawCurtainBlock.getCollisionShape()` 直接返回 `Shapes.empty()`。留一层面碰撞会让寻路把门洞判成死路——8 份房子里有 5 份用的是 `straw_curtain`，村民永远进不去；碰撞去掉后开合只影响外观与选中框，村民走近时自动掀、走远放下，玩家也能一撩就过。
- **村民身高两套数**：实体注册仍是 0.6×1.75，但 `getDimensions()` 恒定返回 1.3（否则 1.5 格高的屋门在寻路阶段就被否掉）；视觉上靠 `duck` 动画把头顶压到 1.27 格，和碰撞箱对齐，不会出现“碰撞箱小、模型穿顶”。
- 草门是 `StrawDoorBlock extends DoorBlock`，出生时由结构生成、默认关闭；`wooden_doors` 标签补上以后，`OpenDoorGoal` 才会认它。

### 认领与作息（2026-12-10 新增）

- **认领**：村民在 **8 格内就近全扫**找草席（工作站 10 格），按距离取最近、跳过已被同族占的格子，不用随机探针（旧版 48 次乱抽命中率只有 0.5%，等于永远认不到）。占住就写进 NBT（`Station`/`Home` 存 `BlockPos.asLong()`）。同一坐标只会被一只认领（`isPoiClaimedByOther` 扫 48 格内同族比坐标），避免一窝蜂挤同一台。工作站被挖掉/换方块时认领自动作废，下次重新占。
- **作息**：`isWorkTime()` = `level.isDay()`。白天到认领的工作站前干活（6~12 秒一轮，冷却 10~26 秒）；入夜前（含夜里）会就近认领草席，`HomeGoal`（优先级 1）把人带回床边**能站的那一格**（`standNear()`：床格或四邻里脚下实心、上方空的格子），到床 1.5 格内直接躺下睡（`trySleep()` → `sleep` 动画），天亮或被打才起身。没认领到家的暂时夜游。
- **岗位音效**：站定干活时每 10 tick 播一声——基础=`STONE_HIT`、女性=`WOOD_HIT`(1.7)、老人=`GRINDSTONE_USE`、陶匠=`SAND_STEP`(0.8)、武士=`WOOD_HIT`(0.7)，音高带 ±0.06 随机（`playStationSound()`）。

## 六、还没做的

- 儿童只有碎步、没有真正的儿童体型动画（跑动张臂、蹦跳），要真做得再生一套 `child_*` 动画。
- `duck` 只有静态蹲姿，蹲着走路时腿部只是微屈、会有一点滑步感；要更真实得再加一条 `duck_walk`（蹲姿下的小碎步循环）。
- 睡姿固定仰躺、不能侧卧/翻身；也没做鼾声、睡醒伸懒腰。
- 职业行为只到「走到岗位做 work+音效」，还没有取水、看门、引路、交易、交谈、火塘聚会；产出也没有跟方块/堆子联动。
- 武器是骨骼上的静态部件，`strike` 只动右臂，没有换手、投掷与盾击。
- 没有脚步音效与脚步声事件。
- `work` 在抬臂 52° 时，肩窝能看到 1–2 px 的接缝阴影；要更干净就把袖子内侧再往躯干里嵌 0.1 单位。胳膊只绕 X 轴转、没有横向摆幅，贴近看会觉得动作都在同一平面里。
