# 地貌系统技术规格（TECH_SPEC_LANDFORMS）

> ⚠️ **已废弃（2026-11-08）**：用户判定"方山做不好"，`Landforms` / `MesaSites` / `MesaIndex` / `LandformLocator` 与 `/forgeodyssey locate`、`geo landform`、`-Dforgeborneodyssey.disableMesa` 全部删除；`GeoStrataReplacer` 回到"不做任何地貌改造"的纯地层铺写。本文仅作历史与教训留存。

> 版本：v1 草案（2026-11-02）
> 状态：**已废弃（代码已删除）**
> 前置阅读：`GEOLOGY_REDESIGN.md`、`TECH_SPEC_GEO_PHASE1.md` ~ `TECH_SPEC_GEO_PHASE8.md`
> 已废弃：`TECH_SPEC_TERRAIN.md`（大陆高程方案，代码已全部删除，仅作历史资料）

---

## 一、目标与边界

### 1.1 用户原话（2026-11-02）

> "现在我不想要大陆这样的地形了，改回原版那样。我要的地形是指各种地貌"

> "就这三个" —— 确认优先级：**崖壁/方山 → 阶地/冲积扇 → 喀斯特**

### 1.2 目标

- **基底 = 原版地形**。不动 noise settings、不动大陆度、不写 `ChunkGenerator`、不 mixin。世界生成仍是 vanilla 的山川河流。
- **地貌是"在原版地形上做局部改造"**：把原本"一刀切出来的山坡"改成有地质逻辑的地貌形态。
- 三种地貌，按优先级：
  1. **崖壁 / 方山**（台地 + 陡崖 + 崖脚堆积）
  2. **阶地 / 冲积扇 / 三角洲**（流水地貌）
  3. **喀斯特**（溶蚀地貌）

### 1.3 判据（感官优先，不引入新数值）

- 站在地貌里，玩家能一眼说出"这是台地 / 这是阶地 / 这是喀斯特"，而不是"这是个有点怪的山坡"。
- 地貌必须与既有岩性、气候、地层柱、矿床一致：台顶是硬岩盖层、阶地是河流沉积、喀斯特只在碳酸盐岩 + 湿润区。
- 不做全屏特效、不加 HUD、不解释原理。

### 1.4 不做

- 不改生物群系分布（群系仍由 vanilla 噪声决定；地貌会让"山顶长草""崖壁挂草"之类错配保留）。
- 不重做洞穴系统（喀斯特只借用现有洞穴空腔）。
- 不做冰川、雅丹、风成沙丘（后续可选，见第八章 P4）。

---

## 二、总体架构

### D1：唯一落点 = 现有 `StrataFeature` 那一遍

地貌改造**不新开 Feature**，而是作为 `GeoStrataReplacer.applyStrata` 内部的第 2 步执行。

理由：`applyStrata` 每列已经算好了地貌需要的全部输入——

| 输入 | 来源（`GeoStrataReplacer`） |
| --- | --- |
| `surfaceY` | `chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, dx, dz)`（:68） |
| `slope` | `columnSlope(columns, dx, dz)`（:121，返回四邻最大高差，单位=格） |
| `underwater` | `oceanFloors[idx] < surfaceY - 2`（:122） |
| `biome` / `climate` | `chunk.getNoiseBiome(dx>>2, 4, dz>>2)`（:123），`climates[idx].temperature()/downfall()`（:124） |
| 岩性柱 | `CachedColumn.column`（`List<RockClass>`，自顶向下） |
| 构造域 | `effectiveDomain(...)`（`GeoStrataReplacer.java:339`） |

再开一个 Feature 就要把 256 列重算一遍（本项目已经因为"每列重算 domain"吃过 40–80 ms/chunk 的亏，见 `ColumnCache` 与令牌桶那一轮修复）。

### D2：只做"列内竖直改造"

所有地貌都表达成同一个函数：

```
newSurfaceY = f(x, z, seed, surfaceY, slope, column, climate, domain)
```

- **逐列确定、无跨区块状态** → 天然无接缝、可并行、可回退。
- 唯一例外是"三角洲"需要看邻近列是否水下；P1 用同区块内 16×16 邻域近似，P4 才考虑跨区块窗口。

### D3：改完必须重算高度图

`applyStrata` 末尾（写完地表块之后）：

```java
Heightmap.primeHeightmaps(chunk, EnumSet.of(
    Heightmap.Types.WORLD_SURFACE_WG,
    Heightmap.Types.OCEAN_FLOOR_WG,
    Heightmap.Types.MOTION_BLOCKING,
    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES));
```

不重算的后果：`VEGETAL_DECORATION` 阶段的树、草、雪会按**旧**地表高度落，出现悬空树/悬空雪。

> 上一轮踩过的坑：`ChunkAccess.getHeight()` 返回的**已经是最高方块的 y**（内部做过 `-1`），不要再减。

### D4：开关

| 开关 | 作用 |
| --- | --- |
| `-Dforgeborneodyssey.disableLandforms=true` | 总开关，全部地貌不生效（退回纯 vanilla 地形 + 地层） |
| `-Dforgeborneodyssey.disableMesa=true` | 只关崖壁/方山 |
| `-Dforgeborneodyssey.disableTerraces=true` | 只关阶地/冲积扇 |
| `-Dforgeborneodyssey.disableKarst=true` | 只关喀斯特 |

开关统一进 `geology/GeoDebugSwitches.java`，与既有 `disableGeology` / `disableSurfaceSediments` 并列。

---

## 三、通用底层：地貌场 `LandformField`

新建 `geology/landform/LandformField.java`（纯函数、无状态）：

```java
public record LandformMasks(float mesa, float terrace, float karst, float fan) {}

public static LandformMasks masks(int x, int z, long seed);
```

| 场 | 尺度（perlin 频率） | 作用 |
| --- | --- | --- |
| `mesaMask` | 0.0012（≈830 格） | 台地/方山成片出现 |
| `terraceMask` | 0.0018（≈550 格） | 阶地段沿河谷分布 |
| `karstMask` | 0.0015（≈660 格） | 喀斯特片区 |
| `fanMask` | 0.0024（≈420 格） | 冲积扇个体 |

- 每个 mask 都过 `smoothstep(0.35, 0.75, v)` 得到 0..1 权重。
- **互斥**：同一列取权重最大者生效（避免"台地上长石林"）。并列时优先级 `mesa > karst > terrace`。

### 3.1 岩性门槛（关键）

复用 `WeatheringProfile` 的抗风化式（`WeatheringProfile.java:32`）：

```java
float resistance = clamp(1.45f - topRock.hardness.strength * 0.22f, 0.45f, 1.25f);
```

`RockHardness`（`RockClass.java:74`）：`VERY_SOFT(0.8f)` / `SOFT(1.2f)` / `MEDIUM(2.0f)` / `HARD(3.0f)` / `VERY_HARD(4.0f)`（第一个数即 `strength`）。

| 地貌 | 岩性门槛 |
| --- | --- |
| 崖壁/方山 | 柱内存在 `hardness >= HARD` 的盖层（玄武岩/花岗岩/石英岩/白云岩/硬砂岩—注意本项目 `SANDSTONE` 是 `SOFT`，所以典型盖层是火成岩或石英岩） |
| 喀斯特 | 顶层或上 12 格内出现碳酸盐岩：`LIMESTONE` / `DOLOMITE` / `CHALK` / `MARBLE`（`RockClass.java` 里 `RockCategory.CHEMICAL` 的三种 + 变质大理岩） |
| 阶地 | 无门槛（任何岩性都能有河流阶地），但软岩区台阶更明显 |

### 3.2 气候门槛

`climates[idx]`（vanilla `Biome.ClimateSettings`）：

| 地貌 | 温度 | 降雨 |
| --- | --- | --- |
| 方山 | 任意 | `< 0.5`（干旱/半干旱更典型） |
| 喀斯特 | `> 0.25` | `> 0.5`（湿润） |
| 阶地 | 任意 | 任意 |

### 3.3 侵蚀代理 `den`（历史，2026-11-06 起方山改站点式，不再使用）

```
region   = smoothstep(0.455, 0.465, mesaMask)   // 陡门控：边缘 4–10 格内完成 0→1
envelope = smoothstep(0.405, 0.515, mesaMask)   // 只在强区释放残余保护，避免环形空洞
core     = smoothstep(0.58, 0.62, perlin(x*0.006, z*0.006, seed+501)) * envelope
cut      = (capDepth + MESA_DEEPEN) * region * (1 - core)
```

> **已被 §4.2 取代**：掩膜只能说明"适不适合"，不能保证"真的有"，导致 `/locate` 必须生成区块盲搜。
> 现在方山的位置由站点网格（纯数学）决定，下切模式整体停用，`den` 只留作历史参考（P2 阶地仍可复用类似思路）。

> **P1 前离线预览修正（2026-11-02）**：最早的写法是"mask 越强、切得越深"，预览出来是**盆地**——
> 因为整片区域一起下沉，四周反而更高。正确形态是**区域剥蚀到盖层、残余核心保留**：
> 剥蚀量按 `region * (1 - core)` 走，得到"低地上的平顶方山 + 环形陡崖"。

- `den` 越大 → 剥蚀越强（台地被剥到底、台阶被切深）。
- 这里刻意**不用时间维度**：Minecraft 没有"几百万年"，用空间上的 `rel`/`slope` 代替。

> **P1 实装后修正（2026-11-05）**：`region` 早期用 `smoothstep(0.10, 0.45)`，在 833 格波长的掩膜上
> 要铺开约 200 格才从 0 到 1，实测平均坡度只有 0.17 格/格（≈10°）——玩家跑遍全图也"没见过方山"。
> 现在把过渡压到 0.01 个掩膜单位（≈4–10 格），边缘才是真崖；同时加 `MESA_DEEPEN` 弥补
> "硬盖层顶常只有 5–15 格深"导致的崖高不足。

---

## 四、地貌 1：崖壁 / 方山（Mesa & Escarpment）

### 4.1 物理逻辑

软岩被剥蚀掉 → 硬盖层保护下方岩体 → 台地（mesa / butte）+ 环形陡崖 + 崖脚堆积裙（talus）。

### 4.2 站点式分布（2026-11-06 起）

方山不再是"噪声掩膜覆盖到的区域"，而是**网格站点**——和原版结构一个思路：

```
site(rx, rz) = 网格 (SPACING=384) 内按种子哈希取偏移 (96..288) → 台心 (cx, cz)
               半径 radius = 44..88，性格值 tone = 0..1
```

| 性质 | 值 | 原因 |
| --- | --- | --- |
| 网格边长 | 384 格 | 相邻台心最小间距实测 ≈198 格，直径最大 176 → 永不粘连 |
| 台心离网格边 | ≥96 格 | 同上，保证最小间距 |
| 半径 | 44–76 格 | 小的像孤峰、大的像 tepui |
| 4096 半径内站点数 | ≈380 | 走 1–2 km 必遇一座（是否陆地另说） |

**为什么必须这样**：掩膜只能回答"这一列适不适合"，真正抬没抬还得建出地层柱才算，于是
`/forgeodyssey locate mesa` 只能一个个加载区块去验——实测 160 个候选要十几秒，还会 park 住
服务端线程触发 watchdog。改成站点后，位置**只取决于种子**，纯数学即可列出，定位不需要生成任何区块
（和原版 `/locate structure` 一样快）。

> 旧世界的区块不会因为这次改动变形：站点只对**新生成**的区块生效。

### 4.3 列内算法 `liftAt` / `applyUplift`

```
1. site = MesaSites.nearest(x, z, seed)
2. r = site.radius × (1 + wallWobble × 1.6)          // 台缘轮廓抖动：冲沟/扶壁柱
3. region = 1 - smoothstep(r-2, r+2, dist(x,z,site))  // 台面内 1、外 0，边缘 4 格过渡
4. 台内 → lift = (30 + 12·region·core) × (0.85 + 1.05·tone) 夹到 26..72
5. 从原地面那一格起，填到 surfaceY+lift：崖壁逐格取该列真实岩层（镜像，capDepth 夹 6 保层理连贯），
   顶面：tone>0.5 的座铺 3 格草土，其余整顶裸岩
6. 外侧塔裙：conePotential 在 40 格内按 (1−d/40)^1.7 加高，最大 26 格
7. 台檐：贴已抬列的外侧一列，在台面高度补 2 格盖层岩（只探 1 格，必须贴住已抬列）
```

- 台子的"存在性"只看站点，不看地表高度——所以定位与生成永远一致（这也是"山上有台"的由来，可接受）。
- **准入只看 `region`（是否在站点圆盘内），`core` 只做盘内起伏**：2026-11-07 之前把 `core ≥ 0.55` 也当准入，`core = smoothstep(0.58,0.62,coreN)` 只在 2% 的列成立，整片台子被切成 1–5 格大的碎块（日志 1728 区块才 20269 列，平均每区块 12 列），玩家看到的就是"一个区块里一小块方东西、区块外什么都没有"。
- `applyMesa`（下切型）**已停用**：两套判据并存必然再次出现"算得出、看不到"，现在一律抬升。
- 抬升必须写在 `applyStrata` **最末尾**（沉积、矿床之后），否则地层循环会按 `rockDepth` 把硬盖层覆盖回软岩；写完要重算四张高度图。

### 4.3.1 多样性（"不用所有方山都是一种模式"）

同一世界里方山分几档，靠站点哈希 + 一条边缘噪声决定，彼此独立：

| 维度 | 机制 | 常量 |
| --- | --- | --- |
| 高矮 | 每座台子按 `tone` 取高度倍率 `0.85–1.90`：矮方山 26–35 格，常见 40–55，tepui 级 60–72 格（封顶 72） | `UPLIFT_BASE=30`、`MIN_LIFT=26`、`MAX_LIFT=72` |
| 崖面形态 | 台缘半径按 50 格级噪声抖动 ±10%，边缘出现**竖向冲沟与凸出的扶壁柱** | `WALL_SCALE=0.02`、`WALL_WOBBLE=0.05` |
| 顶面 | 按座抽签：`tone>0.5` 铺草土长树，否则整顶裸岩 | `grassyTop()` |
| 崖壁冲沟 | 短波（0.085 尺度）噪声直接加在半径上（±5 格）：缘线出现 10 格级凹口与探出的扶壁柱 | `gully` |
| 薄台 + 环崖 | 台心只轻抬 5–11 格（`liftFor`），**崖缘最外 5 格**再抬 `RING_EXTRA=10` → 看到的是"围着主体的一圈盖层岩壁"，主体仍接近原地形 | `Profile.edge` |

> 站点解析只写在 `MesaSites` / `Profile` 里，`applyUplift` / `liftAt` / `MesaSites.nearest` / `locate` 全部共用——不能各算一套，否则"算得出、看不到"。

> 设计稿原写法"`effectiveDepth` 原点换成新地表"已被实现证伪：那会让崖顶重新算成最顶层软岩、盖层白找。正确做法是 `cached.surfaceY` 不动，写循环里拆 `depth`（风化，按新地表）与 `rockDepth`（岩层，按原始地表）。

> **孤柱过滤（2026-11-06）**：抬升分两遍——第一遍只判"这一列该不该抬"，第二遍要求四邻里至少三列也够格才写。
> 否则岸边/坡肩那种"只有一两列高于海平面+2"的地方会立起 30–70 格的石柱（层理是真的，所以玩家会误认成方山）。
> 区块外的邻居按"够格"计，避免区块缝被误删。

> **台面起伏（2026-11-06 加入，2026-11-07 用户要求撤回）**：曾给 `top` 叠 ±5 格低频噪声，
> 用户反馈"顶部改回原来那样"后已恢复 `top = surfaceY + lift`。若以后再想做起伏，注意
> `locate` 的"台面平整 ±6"判据与它同源，幅度不能超过 ±5。

> **坡裙区块缝（2026-11-07）**：粗网格势能旧实现以 `chunkStartX - CONE_RADIUS` 为原点，
> 每个区块的采样相位不同 → 锥面在区块缝处跳一格，俯视看外缘是一圈 16×16 的方形缺口。
> 现在网格锚在世界坐标的 4 格整数倍上（`floorDiv(chunkStart - CONE_RADIUS, CONE_GRID) * CONE_GRID`）。

> **崖面色带（2026-11-06）**：崖壁取岩原本是 `min(capDepth,6) + (top-y)`，`capDepth` 逐列不同 →
> 相邻列色带错位，整面墙是一根根竖条纹（像木纹）。改为只按 `(top - y) + CLIFF_DEPTH_OFFSET`（常量 6）取岩，
> 全台子共用同一套 depth→岩层映射，层理才是横的、连成一片的。

### 4.4 与地层的一致性

- 抬升发生在所有地层写入之后，台面因此是"该列真实岩层柱"的镜像——崖面有横向层理。
- 风化剖面用新地表高度（`surfaceYs[idx] = top`），所以台顶不会有 4–8 格厚的土壤。
- `CachedColumn.surfaceY` 保持**原始**地表：它是岩层深度的原点，不是世界里的地表高度。
- **只在"区块刚生成"时做地貌**：`applyStrata(chunk, seed, applyLandforms)`，生成路径传 `true`，
  延迟补铺路径（`GeoEventHandler` 对旧存档区块重铺地层）传 `false`。
  地貌不是幂等的——它读 `chunk.getHeight()` 当"原始地表"，对已经抬过的区块再跑一次
  就会在同一位置再加 `lift` 格，玩家看到的是"边缘一整块区块凭空高出一截"。

### 4.5 参数表

| 参数 | 默认 | 说明 |
| --- | --- | --- |
| `MESA_SPACING / SEPARATION` | 384 / 96 | 站点网格与最小边距 |
| `MESA_MIN_RADIUS / MAX_RADIUS` | 44 / 76 | 台子半径 |
| `MESA_UPLIFT_BASE` | 8 | 台心抬升基数（薄台） |
| `MESA_MAX_LIFT` | 14 | 台心单列最大抬升（薄台 + 环崖） |
| `MESA_MIN_LIFT` | 7 | 台心单列最小抬升 |
| `MESA_RING_WIDTH / EXTRA` | 5 / 18 | 崖缘环带宽度与相对台心的额外高度——这才是玩家看到的那道崖；台心只轻抬，主体仍是原地形 |
| `MESA_ADAPT_SLOPE` | 2–7（格/格） | 地形自适应：**逐列局部坡度** `slope=|dh/dx|+|dh/dz|（跨 3 格）`，`adapt=smoothstep(2,7,slope)`；`lift×(1−0.45·adapt)`、`ring×(1−0.28·adapt)`；区块内有水时 `ring×0.75`。逐列连续、跨区块不跳变（早先用区块 min/max 落差 → 每 16 格换一次倍率，正是一个区块一个区块的台阶） |
| `MESA_WALL_SCALE / WOBBLE` | 0.02 / 0.05 | 台缘抖动（冲沟/扶壁） |
| `MESA_LOBES` | 0.19/0.13/0.07（3/5/9 瓣）+ 0.10（2 瓣） | 平面轮廓角向多瓣，相位按站点抽签；另加大凹湾（0.012 尺度吃掉 0–14 格）与平面扭曲（0.021×26 + 0.007×22）；半径上限 **1.22×**——实测相邻台心最近 198 格，76×1.22=93，两盘 185 格不相交，避免 Voronoi 缝出现"直角墙" |
| `MESA_FOOTPRINT_WARP` | 0.021 尺度 / ±14 格 | 采样点平面扭曲：缘线不是同心圆，侧壁有凸出与凹进的垛口 |
| `MESA_CONE_RADIUS / MAX / FRACTION` | 40 / 18 / 0.35 | 崖脚坡裙：半径、最大加高、占台高比例 |
| `MESA_CONE_ROUGH` | 22 格/±2 格 | 坡裙表面起伏（`perlin(wx*0.09, wz*0.09)`），避免锥面被整数高度切成宽台阶 |
| `MESA_CAP_SCAN` | 56 | 找硬盖层的最大深度 |
| `CLIFF_DEPTH_OFFSET` | 6 | 崖面取岩的固定深度偏移（保证色带横向连续） |
| `MESA_FLUTE_DEPTH / MAX` | 4.5 / 4 格 | 崖缘内退：缘圈列的顶面按"沿缘位置 × 内退权重 × (1−edge/4.5)"压低 1–4 格，冲沟靠相邻列高差表现；**不再檐下掏空**（那样会留下 8 格厚悬挑檐，侧看墙是空心的） |
| `MESA_RIM_NOISE` | 0.045 尺度 / ±2 格 + 0–1 | 崖缘起伏：只作用于 `edge < 5` 的一圈，打碎"一条水平尺子"式的天际线；台心仍为平面 |
| `MESA_TOP_GROOVE` | >0.18 → 1 格 / >0.55 → 2 格 | 顶面浅洼（`perlin(wx*0.06,wz*0.06)`），不做整面起伏，保留平顶感 |
| `MESA_DIP_DEG` | 2–8°（按 `tone`） | 层理微倾：崖面取岩深度叠 `(x-cx)·tan + (z-cz)·0.6·tan`，色带整体斜一点 |
| `MESA_PEDIMENT_RADIUS / MAX` | 56 / 6 格 | 山前侵蚀面：崖脚外侧的基岩台面；表面叠径向冲沟（`perlin(0.035)` 下切 0–2.6 格）+ 外缘 0–2 格碎裂抖动 + 1/9 列崩积块，避免变成"一圈平整的石头台子" |

### 4.6 观感判据

- 站在台地上：四周是环形陡崖，台面有裸岩斑块。
- F3 沿直线走：高度在 60–150 格内有 20+ 格的垂直落差的连续段落。

---

## 五、地貌 2：阶地 / 冲积扇 / 三角洲

### 5.1 阶地（river terraces）

```
触发：slope ∈ [2, 10] && surfaceY ∈ [seaLevel+2, 140] && !underwater && terraceMask > 0.3
base  = seaLevel + 2                    // P1 简化：以海平面为基准，P2 换成本地谷底估计
step  = 4 + rand(0, 3)                  // 4..7 格一级
k     = floor((surfaceY - base) / step)
newSurf = base + k*step + softness
softness = 0.35*step * smoothstep(0, 1, terraceMask)   // 台面略倾，避免绝对平坦
```

- **台面材料**：`SurfaceSediments` 新增 `DepositionalEnvironment.RIVER_TERRACE` → 顶部 1–2 格粉砂/壤土，其下 2–4 格砂砾（分选：越往下越粗）。
- **台缘**：相邻两级之间只保留 1–2 格宽的陡坎，形成等高线状阶梯。
- 不做：切沟、牛轭湖（P4）。

### 5.2 冲积扇（alluvial fan）

```
触发：upstreamSlope = max(四邻 surfaceY) - surfaceY >= 12   // 上方有陡坡
      && slope <= 4                                        // 本列已平缓
      && fanMask > 0.4
newSurf = surfaceY + fanRise(0..4)      // 扇面比周围略高，向外倾
沉积    = 2..8 格，径向分选：近顶点砾石 → 中段粗砂 → 远端粉砂
```

- 扇的"顶点"由 `upstreamSlope` 最大的那批列给出；扇缘用 `fanMask` 衰减自然收边。
- 与 `OreDeposits`：扇内砂矿（`placer`）按新沉积层重算 `depthInHost`。

### 5.3 三角洲（delta，P4）

- 需要"河 → 海"过渡信息，列内函数做不到，必须跨列窗口。
- P1 只做近似：`surfaceY ∈ [61, 65]` 且区块内存在 `surfaceY < 61` 的邻列 → 抬到 63–65，铺细砂/淤泥（`DepositionalEnvironment.DELTA`）。
- P4 再做真正的河口扇形展开（在 `TOP_LAYER_MODIFICATION` 用一个 32×32 窗口的 feature）。

### 5.4 参数表

| 参数 | 默认（2026-11-02 离线预览校准后） |
| --- | --- |
| `TERRACE_SLOPE_MAX` | 1.5（格/列，即相邻列高差；`[2,10]` 是 63°+ 陡坡，spec 初稿写错了） |
| `TERRACE_LOCAL_RELIEF_MAX` | 8（32 格窗口内平均高差） |
| `TERRACE_HEIGHT_RANGE` | 64–120 |
| `TERRACE_STEP` | 4 + rand(0,3) |
| `TERRACE_SOFT` | 0.35 * step |
| `TERRACE_BASE` | 65 |
| `FAN_MIN_UPSTREAM_SLOPE` | 12 |
| `FAN_MAX_LOCAL_SLOPE` | 4 |
| `FAN_RISE` | 0..4 |
| `DELTA_HEIGHT_RANGE` | 61–65 |

### 5.5 观感判据

- 河谷两侧能看到 2–4 级逐级抬高的平台，台面平整、边缘是短陡坎。
- 山口外能看到扇形展开的、颜色比周围浅的沉积体。

---

## 六、地貌 3：喀斯特（Karst）

### 6.1 触发条件

- 顶层 12 格内出现碳酸盐岩：`LIMESTONE` / `DOLOMITE` / `CHALK` / `MARBLE`（`RockClass` 里 `RockCategory.CHEMICAL` 的三类 + 变质大理岩）。
- `climate.downfall() > 0.5`（湿润）。
- `karstMask` 权重 > 0.25。

### 6.2 列内算法

```
sinkNoise = perlin(x*0.006, z*0.006, seed+0x4A25)     // 溶蚀洼地
towerNoise = perlin(x*0.004, z*0.004, seed+0x4A26)    // 残丘/峰林
holeNoise  = perlin(x*0.012, z*0.012, seed+0x4A27)    // 落水洞

sink  = 1 + 6 * smoothstep(0.45, 0.85, sinkNoise)     // 下切 1..7
tower = smoothstep(0.62, 0.80, towerNoise)
newSurf = surfaceY - sink
if (tower > 0) newSurf = surfaceY + (2..6) * tower     // 残丘凸起，与洼地交替
```

- **落水洞**：`sink >= 5 && holeNoise > 0.80` → 在洼地中心挖 1–3 格宽、8–20 格深的竖井；若竖井底 5 格内已存在洞穴空腔（读 `chunk.getBlockState`），直接连通。
- **溶沟石芽**：洼地之外，`surfaceY += 0.5..1.5` 的高频起伏（尺度 0.02），表面块换"石灰岩 + 苔藓/风化皮"。
- **喀斯特湖**：`newSurf < seaLevel` 的洼地补 `WATER` 到 63，并置 `underwater = true`（沿用现有 `underwater` 逻辑）。

### 6.3 参数表

| 参数 | 默认 |
| --- | --- |
| `KARST_SINK_SCALE` | 0.006（≈165 格） |
| `KARST_SINK_MIN/MAX` | 1 / 7 |
| `KARST_TOWER_SCALE` | 0.004（≈250 格） |
| `KARST_TOWER_START/FULL` | 0.62 / 0.80 |
| `KARST_HOLE_SCALE` | 0.012（≈83 格） |
| `KARST_HOLE_THRESHOLD` | 0.80 |

### 6.4 观感判据

- 一片圆洼地 + 孤立的石柱/残丘，洼地中心偶见竖直洞口。
- `/forgeodyssey geo info` 顶层岩为石灰岩/白云岩。

---

## 七、与既有系统的接口

### 7.1 同一遍 `applyStrata` 内的执行顺序

现有顺序（`GeoStrataReplacer.applyStrata`）：

```
① 建 256 列（buildColumn + fold + dip + faultBands）
② 坡度 / 风化 / fastPath
③ 按 section 写 palette
④ SurfaceSediments.apply
⑤ OreDeposits
```

改造后：

```
① 建 256 列
② 坡度 / 气候 / 水下判定
③ 【新】LandformShaper.compute → newSurfaceY + 标记（每列）
④ 【新】用 newSurfaceY 重算 topRock / weathering / underwater
⑤ 写 palette（地层用 newSurfaceY 为原点 + capTop 作为局部不整合面）
⑥ 【新】地貌装饰（崖面硬岩化、崖脚 talus/boulder、落水洞、喀斯特湖）
⑦ SurfaceSediments.apply（新增 RIVER_TERRACE / DELTA / FAN 环境）
⑧ OreDeposits（砂矿用新地表）
⑨ 【新】primeHeightmaps
```

### 7.2 新增/改动的类

P1 实际落地的文件（比原计划收敛：先只有一个 `Landforms`，等地貌多了再拆包）：

| 文件 | 内容 |
| --- | --- |
| `geology/Landforms.java` | 崖壁/方山的全部逻辑：mask、找硬盖层、算 cut、物理削平、重算高度图、`describe()` 调试输出、两个计数器 |
| `geology/CachedColumn.java` | 注释补上"surfaceY 是原始地表，地貌削平不改它"（岩层网格对齐，削掉的是岩石不是把岩层上抬） |
| `geology/GeoStrataReplacer.java` | 在"建列之后、坡度之前"调 `Landforms.applyMesa`；写循环拆出 `depth`（风化用新地表）与 `rockDepth`（岩层用原始地表）；`isReplaceable` 之外单独允许"削平列填空气"；`columnSlope` 改用 `surfaceYs` |
| `geology/GeoDebugSwitches.java` | `DISABLE_MESA`（`-Dforgeborneodyssey.disableMesa`） |
| `core/registration/ModCommands.java` | `geo landform`（输出当前列的 mask/region/core/capDepth/cut/新旧地表）；`locate mesa [半径]` 与 `locate tp <x> <z>` |
| `geology/LandformLocator.java` | 自建"找地貌"：按 `Landforms.mesaStrength` 螺旋搜索（步长 64，命中后 ±96 内 8 格细化），输出候选点与可点击传送 |

**尚未实现**：`Terrace` / `Karst` / 三角洲、`DepositionalEnvironment` 的新枚举（属 P2/P3），以及 `geo landform map|preview`。

### 7.3 调试命令

| 命令 | 输出 |
| --- | --- |
| `/forgeodyssey geo landform` | 当前列：`mask`、`region`、`gate`、`core`、`capDepth`、`cap` 岩性、`cut`、`surfaceY -> 新地表`、mesa 开关状态 |
| `/forgeodyssey geo stats` | 末尾多了 `mesaCols=`（累计被削列数）、`mesaCut=`（累计下切格数）、`lastChunkMs: ... landform=`（地貌阶段耗时） |
| `/forgeodyssey locate mesa [半径]` | **纯数学**：`MesaSites.within(seed, x, z, 半径)` 直接列出站点（不加载区块），按距离从近到远，只给每座台子加载**台心那一个区块**校验真实方块。报最近命中点、距离、实测落差；行尾有可点击的 `[传送]` |
| `/forgeodyssey locate tp <x> <z>` | 先加载区块，再按真实地表高度把玩家放到候选点上；由上一行的点击触发，也可手输 |

**为什么不是 `/locate biome`**：原版命令最终走 `ChunkGenerator.getBiomeSource().findBiomeHorizontal(...)`，只认群系注册表。要让它原生可用，得把地貌做成真群系/结构——真结构方案（`Structure` + `StructurePlacement`）见 §10 Q7，当前先用站点数学做到同等速度。

> 2026-11-06 之前是"索引优先 + 掩膜盲搜"：位置由掩膜决定，必须先建列才知道抬没抬，160 个候选要十几秒。改成站点后，**哪里有台子只取决于种子**，定位和原版 `/locate structure` 一样是查表。

`MesaIndex`（`SavedData`，`data/forgeborneodyssey_mesa_index.dat`）仍然在生成时记录抬过台子的区块，供 /locate 之外的用途（统计、将来的 rebuild 命令），但定位本身已不再依赖它。

---

## 八、分期与工时

| 期 | 内容 | 工时 | 验收 |
| --- | --- | --- | --- |
| P1 | 崖壁/方山：`Landforms` + 崖面/崖脚 + 地层对齐 | 3–5d | ✅ 代码 2026-11-02 落地，待实测 |
| P2 | 阶地 + 冲积扇：量化台阶 + `RIVER_TERRACE`/`FAN` 沉积 | 4–6d | 河谷 2–4 级台阶、山口扇体 |
| P3 | 喀斯特：洼地/残丘/落水洞 + 喀斯特湖 | 3–5d | 洼地+石柱、洞口连通洞穴 |
| P4 | 三角洲（跨列窗口）+ 可选：冰川/风成 | 2–3d | 河口扇形 |

### 8.1 P1 实现状态（2026-11-02，2026-11-06 改为站点式）

已落地：`geology/MesaSites.java`（站点网格，纯数学）+ `geology/Landforms.java`（抬升/崖面/崖脚）+ 在 `GeoStrataReplacer.applyStrata` 末尾接线 + `DISABLE_MESA` 开关 + `geo landform` / `locate mesa` 命令 + `geo stats` 计数。

与本文档原设计的**有意偏差**（都是实现时发现原方案不对/不必要）：

| # | 原设计 | 实际 | 原因 |
| --- | --- | --- | --- |
| 1 | 新增 `landform/` 子包、拆 `LandformField`/`Mesa`/`LandformShaper` | `geology/Landforms.java` + `geology/MesaSites.java` | 两个地貌都没到需要拆包的量；P2 加阶地时再拆 |
| 2 | `CachedColumn` 新增 `newSurfaceY` 字段，`effectiveDepth` 原点换成新地表 | **不改** `cached.surfaceY`，写循环另算 `rockDepth` | 削平/抬升是"改世界里的地表"，不是"把岩层整体上抬"。原点换掉会让崖顶重新变回最顶层软岩 |
| 3 | 方山由掩膜决定（"掩膜强区才抬"） | 改为**站点网格** | 掩膜要建列才知道抬没抬，locate 只能盲搜生成区块，十几秒且常空手；站点纯数学，和原版结构一样快 |
| 4 | 下切型（沿盖层剥蚀）与抬升型并存 | 只保留抬升型，`applyMesa` 停用 | 两套判据必然再次出现"算得出、看不到" |
| 5 | `geo landform info\|map\|preview` 三条 | 只有 `geo landform`（单列） | map/preview 等 P2 做多地貌时一起做 |

P1 验收要靠眼睛看的三件事：
1. `/forgeodyssey locate mesa` 应**秒出结果**（不生成区块就能列出站点），传送后 `geo landform` 报 `lift > 0`、`cap` 是硬岩、台心距离与半径对得上。
2. 站在台缘往下看：崖面是层理裸岩、顶面按座抽签长草，崖脚有 1–2 圈绿坡。
3. `-Dforgeborneodyssey.disableMesa=true` 重进同种子：台地消失——说明改造是**加法**而不是替换。

### 8.2 离线预览结果（2026-11-02，seed 8675309，768² @ 8 格）

每期开工前先做**离线预览**：`tools/dev/landform_preview.py`（numpy 复刻 mask 与列内算法，输出 mask 图、典型剖面 PNG、统计），再进游戏验证。理由见 P0 那轮经验：参数问题离线 10 分钟能看出来，游戏里要 10 小时。

用合成地形（不是本模组地表）+ 合成岩性柱跑的，看的是**算法形态**，不是最终世界。

| 指标 | 值 |
| --- | --- |
| 陆地占比 | 43.1% |
| 三种地貌合计占用陆地 | 33.7%（方山 7.6% / 阶地 5.9% / 喀斯特 3.3%） |
| 下切深度 | 均值 6.0、P95 19.1、最大 43 |
| 抬升高度 | 均值 0.9、最大 4 |
| 单格落差 ≥15 的陡坎 | 1.64%（崖壁存在的证据） |
| 高程 P5/P50/P95 | 42 / 61 / 79 |

结论：
1. **方山必须"剥区域、留核心"**，反过来（mask 越强切越深）得到的是盆地，不是方山。
2. 必须夹住海平面（`seaLevel + 2`），否则剥蚀会把海岸带削成大片"蓝色平顶"。
3. `mask` 阈值要用 0.15/0.55；spec 初稿的 0.35/0.75 只能覆盖 6% 的地面，看不出地貌。
4. 阶地判据是 `slope ≤ 1.5 格/列` + 32 格窗口 `local_relief < 8`；`slope ∈ [2,10]` 那是 63° 以上的陡坡，永远落不到"河谷阶地"。
5. 喀斯特的 sink/tower 尺度（0.006 / 0.004）在 8 格像素下形态正常，下一步只需确认游戏里不会把洞穴口封死。

### 8.3 实装后修正：玩家"跑遍全图没见过方山"（2026-11-05）

> **本节是站点式之前的诊断记录**，其中"掩膜 → 下切"的做法已被 §4.2 的站点式抬升整体取代；
> 保留它是因为那轮试错解释了"为什么不能按掩膜筛高度"。

现象：用户实测反馈"事实上在游戏里根本没有见过方山和崖壁，已经疯狂跑图了"。

量化（`MesaProbe` 直接调 `Landforms.cutAt`，1024² 网格步长 16，合成地表 70–139）：

| 版本 | `strength>0` | `cut>0` | `maxCut` | 平均坡度 | 最大坡度 |
| --- | --- | --- | --- | --- | --- |
| 原参数（region 0.10–0.45） | 66.6% | 5.3% | 15 | 0.17 格/格（≈10°） | 0.94 |
| 现参数（region 0.455–0.465 + DEEPEN 18） | 51.0% | 4.6% | 48（撞上限） | 0.82 格/格（≈39°） | 3.0 |

结论与改法：
1. 方山**算得出来**（5% 的列 `cut>0`），但旧参数的 `region` 在 833 格波长掩膜上铺开约 200 格，
   15 格落差摊到 200 格里就是 10° 缓坡——视觉上等于普通山坡，玩家自然"没见过"。
2. `region` 过渡收窄到 0.01 个掩膜单位（0.455→0.465），边缘才成为真正的崖（横向 4–10 格）。
3. 崖高不足的第二因：`findCap` 找到的硬盖层顶往往只有 5–15 格深，`cut` 随之只有 5–15 格。
   新增 `MESA_DEEPEN=18`，剥到盖层后继续往下削，崖高落到 20–48 格。
4. 三个调用方（`applyMesa` / `cutAt` / `describe`）原来各抄一份阈值，改完容易漏；
   现统一走 `profile(x, z, seed)` 单一实现，`mesaStrength` 也从它派生。

---

## 九、参数总表（2026-11-06 站点式）

| 参数 | 默认 | 备注 |
| --- | --- | --- |
| `MESA_SPACING` | 384 | 站点网格边长（格） |
| `MESA_SEPARATION` | 96 | 台心离网格边的最小距离；实测相邻台心最近 ≈198 格 |
| `MESA_MIN_RADIUS / MAX_RADIUS` | 44 / 76 | 台子半径 |
| `MESA_UPLIFT_BASE` | 8 | 台心抬升基数，`lift = (8 + 5·region·core) × (0.85 + 0.30·tone)` |
| `MESA_MAX_LIFT` | 14 | 台心最大抬升（薄台） |
| `MESA_MIN_LIFT` | 7 | 台心最小抬升 |
| `MESA_RING_WIDTH / EXTRA` | 5 / 18 | 崖缘环带：只有最外 5 格再抬 18 格，形成一圈盖层岩壁 |
| `MESA_WALL_SCALE / WOBBLE` | 0.02 / 0.05 | 台缘半径抖动 ±10%：竖向冲沟与扶壁柱 |
| `MESA_CONE_RADIUS / GRID / MAX / FRACTION` | 40 / 4 / 18 / 0.35 | 崖脚坡裙：势能半径、采样步长、最大加高、占台高比例 |
| `MESA_CAP_SCAN` | 56 | 向下找硬盖层的最大深度 |
| `MESA_HARDNESS_MIN` | `HARD`（3.0f） | 硬盖层门槛 |
| `MESA_SEA_MARGIN` | 2 | 抬升列不得从水下起 |
| `MAX_VERIFY`（locate） | 8 | 最多验几座站点（每座只加载台心一个区块） |
| `MESA_CONE_RADIUS/GRID/MAX/FRACTION` | 40 / 4 / 18 / 0.35 | 台脚缓坡：势能图半径、采样步长、最大加高、占台高比例 |
| `TERRACE_MASK_SCALE` | 0.0018 | |
| `TERRACE_STEP` | 4 + rand(0,3) | |
| `KARST_MASK_SCALE` | 0.0015 | |
| `KARST_SINK_SCALE` | 0.006 | |
| `KARST_TOWER_SCALE` | 0.004 | |
| `KARST_HOLE_SCALE` | 0.012 | |
| `KARST_TOWER_START/FULL` | 0.62 / 0.80 | 石柱出现的 smoothstep 区间 |

---

## 十、风险与回退

| 风险 | 影响 | 对策 |
| --- | --- | --- |
| 结构（村庄、遗迹）地基悬空 | 台地/阶地把结构脚下的地切掉 | P1 先记录，实测后决定是否读 `chunk.getAllStarts()` 跳过包围盒 |
| 群系错配（崖壁顶长草、台顶是雨林） | 观感 | 接受，群系重映射不在本期 |
| 高度图 prime 时机 | 树/雪悬空 | 见 D3，`applyStrata` 末尾统一 prime 四张 |
| 地层与地貌错位（台顶露出深部岩） | 破坏"内容一致性" | 用 `newSurfaceY` 作 `effectiveDepth` 原点 + `capTop` 作局部不整合面 |
| 性能 | 每列多 4–6 次 perlin + 柱扫描 | 预算 ≤2 ms/chunk；超了就把 mask 缓存到 32×32 格 |
| 与 `ColumnCache` 不一致 | 二次 buildColumn 拿到旧地表 | `CachedColumn` 一起缓存地貌结果（key 不变） |

回退：四个 `-Dforgeborneodyssey.disable*` 开关逐个关；总开关关掉后，代码路径等价于当前版本（只多一次 `masks()` 调用，可忽略）。

---

## 十一、验收清单

离线部分（已完成，2026-11-02）：

- [x] `tools/dev/landform_preview.py` 跑通，三种子出 before/after/kind/section 图
- [x] 方山形态正确（区域剥蚀 + 残余核心，不再是盆地）
- [x] 剥蚀后地表不低于 `seaLevel + 2`，海岸带不被削成海
- [x] 阶地判据改为 `slope ≤ 1.5 格/列` + `local_relief(32) < 8` + `h ∈ (64,120)`
- [x] 陡坎（单格落差 ≥15）占 1.64%，量级合理（崖壁存在但不至于碎掉）

进游戏部分（P1 起逐项验）：

- [ ] 台地：3 处不同种子抽查，台面面积 > 800 格²，边缘落差 20+ 格
- [ ] 台顶岩性 = 盖层岩性（`geo info` 核对）
- [ ] 崖脚有 talus/boulder，无裸露浮空方块
- [ ] 阶地：河谷两侧 2–4 级、台阶高度 4–7 格
- [ ] 冲积扇：山口外有径向分选的沉积体
- [ ] 喀斯特：洼地 + 残丘 + 至少 1 处落水洞连通洞穴
- [ ] `disableLandforms=true` 时世界与原版逐块一致（同种子同坐标对比）
- [ ] `[geo] strata gen` 平均耗时 ≤ 现值的 1.3 倍
- [ ] 树木/雪不悬空（`primHeightmaps` 生效）

---

## 十二、待定问题

| # | 问题 | 倾向 |
| --- | --- | --- |
| Q1 | 台地最大下切 48 格是否太狠（会把原版山切出巨坑）？ | 离线实测下切 P95 = 19、最大 43，48 没被顶满；P1 先留 48，实测若出现"深坑"再降到 32 |
| Q2 | 阶地基准用"海平面 + 2"还是"本地谷底"？ | P1 海平面，P2 换谷底 |
| Q3 | 喀斯特是否只限石灰岩/白云岩，还是"任何碳酸盐 + 湿润"？ | 只限碳酸盐 |
| Q4 | 结构地基悬空是否 P1 就处理？ | 先记录，不处理 |
| Q5 | 是否需要 `/forgeodyssey geo landform preview` 剖面图（生成 PNG？） | P1 出文字剖面即可 |
| Q6 | 要不要让地貌也能被 `/locate biome` 找到？ | 现在用自建 `/forgeodyssey locate mesa`（掩膜同源，够用）；等 P3 做群系重映射时再顺带把方山/喀斯特注册成群系，届时 `/locate biome` 原生可用 |

---

## 附录 A：与废弃的 `TECH_SPEC_TERRAIN.md` 的关系

- 旧方案（GeoField + 大陆高程 + mixin 重塑 + 出生点重定）已全部删除，代码零残留。
- 旧方案的知识保留在本文档里三条：①`getHeight` 已含 `-1`；②削平必须清到 `WORLD_SURFACE_WG` 否则留浮空地皮；③改地形后高度图必须重算。
- 新方案与旧方案的本质区别：**不再改"大高度场"，只在原版地形上做局部形态改造**。
