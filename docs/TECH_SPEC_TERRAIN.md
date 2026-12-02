# 地形技术规格：构造地貌系统（TERRAIN）

> ⚠️ **已废弃（2026-11-02）**：用户否决"自造大陆地形"，改为**原版地形基底 + 局部地貌特征**。
> 本方案的代码（`GeoTerrain` / `TerrainShaper` / `TerrainSpawn` / `NoiseBasedChunkGeneratorMixin`）已全部删除，
> `GeoNoise.CRATON_MIX` 默认值回到 0。本文只作为历史资料保留：§4 的高程参数表、§8.1 的 P0 校准结论、
> §11 的参数表在将来做"地貌尺度起伏"时仍可参考。新的设计见 `TECH_SPEC_LANDFORMS.md`（待写）。

> 状态：**设计稿，未实现**（本文档只定义模型、参数与接入方案，不含代码）
> 起草：2026-11-01
> 目标：地形不再是 vanilla 噪声，而是与地质**同源**——海陆、山系、裂谷、陆架、河谷都由同一套板块构造场推导出来
> 依赖：地质 Phase 1–7（`GeoTectonics` / `GeoStrataReplacer` / `WeatheringProfile` / `SurfaceSediments`）
> 前置阅读：`TECH_SPEC_GEO_PHASE1.md` §构造域、`GEOLOGY_REDESIGN.md` §九、`ROADMAP.md`「世界生成」

---

## 一、现状与问题

### 1.1 代码事实（已核实的现状）

| 项 | 现状 |
|---|---|
| 地形生成 | 完全 vanilla `noise_settings`（`data/minecraft/worldgen` 下的 density_function/noise_settings 是**空目录**，历史残留；commit 14c5f88 曾删除 `overworld/continents.json` 后放弃） |
| 接入点 | `mixin/NoiseBasedChunkGeneratorMixin` 是**空类**，已在 `forgeborneodyssey.mixins.json` 注册 |
| 地层 | `world/StrataFeature`（UNDERGROUND_DECORATION）→ `GeoStrataReplacer.applyStrata(chunk, seed)` |
| 层界 | `effectiveDepth = (cached.surfaceY - y) + foldOffset + dipOffset + unconformityFold`（`GeoStrataReplacer.computeRock`，约 :330） |
| 高度来源 | `chunk.getHeight(WORLD_SURFACE_WG / OCEAN_FLOOR_WG, x, z)`（约 :68 / :75），高度图为空时 `scanSurface` 兜底 |
| 海平面 | 常量 `SEA_LEVEL = 63`（`GeoStrataReplacer:23`、`SurfaceSediments:33`） |
| 构造域 | `GeoTectonics.computeDomain(x, z, seed)`：warp（0.021/±18、0.083/±6）+ `continentalityNoise` + `plateBoundaryNoise`；输出 7 种域 |
| 域的矛盾补丁 | `GeoStrataReplacer.effectiveDomain`（约 :304）用**真实地面高度**反推域：洋盆但地面 ≥57 → 被动陆缘/地台 |
| 构造样式 | `selectColumn` / `computeStyle`（倾角）/ `computeFoldOffset` / `computeDipOffset` / `computeFaultEffect`（3×3 断层网格） |
| 地表 | `WeatheringProfile`（气候 × 坡度 × 硬度）+ `SurfaceSediments`（风成/冲积/海滩，按 **biome** `IS_RIVER`/`IS_BEACH` 判定）+ Talus/Boulder |
| 性能 | strata 生成 **40–80 ms/chunk**（`[geo] strata gen: ... avg N ms/chunk`） |

### 1.2 问题清单

1. **域与地形互相矛盾。** 造山带可能是平地，山出现在洋盆域——`effectiveDomain` 只是事后打补丁，不是模型。
2. **山不是构造山。** vanilla 的山由 3D 噪声巧合形成：没有走向、没有山前带、没有高原面、没有剥蚀出露。
3. **海岸线随意。** 海陆边界由 vanilla 噪声决定，与 `c = -0.1` 的洋盆阈值无关；也没有陆架坡折、深海分带、洋中脊、海沟。
4. **裂谷是空名。** `CONTINENTAL_RIFT` 只有地层柱变了，地形上没有任何谷。
5. **水系是生物群系噪声。** `IS_RIVER` 河是 vanilla 生物学噪声的窄沟，不是汇水系统；砂矿沿用 biome 判定（TECH_SPEC_GEO_PHASE4）。
6. **地形与地层不咬合。** 稳定地台与造山带的地层柱不同，但地形没变高——同一种"地表下 110 格"的层序在不同地貌上无法被解释。山顶不能露老岩，因为没有"剥蚀"这个量。
7. **海拔无气候意义。** 高山不冷、没有雪线，`WeatheringProfile` 只用 biome 温度。
8. **坡度失真。** vanilla 断崖/悬空让"坡度"失去地质意义，风化壳与塌积按错误坡度计算。

---

## 二、设计目标与原则

### 2.1 现象验收（不做数值验收）

站在世界里，应能不看命令、只看画面得出：

- **可读性**：任意一点环视 2 分钟，能判断自己在平原 / 山系 / 裂谷 / 海岸 / 深海。
- **连续性**：从山脊走到海边，能沿一条连续河谷走通；出山口有扇形砾砂，河口有三角洲或沙滩。
- **可解释性**：山脊剥蚀处露出地层下部的老岩或变质核；坡面见露头；河床见砂矿。
- **一致性**：地质剖面与地表对得上——造山带之下是厚沉积+褶皱，盾区之下是变质基底。

### 2.2 设计原则

| 原则 | 落到设计上 |
|---|---|
| 真实优先（用户纲领） | 一切高度都能被"板块构造 → 侵蚀"这条链解释；不为好看添加随机山 |
| 单一事实源 | 只有一个场 `GeoField`；地形、地层、矿、地表、生物群系全部读它，任何两处不得各自算一遍 |
| 无缝 | 所有量都是 `(x,z)` 的连续函数，不允许依赖"已生成区块"的状态 |
| 可回退 | 一个系统属性开关即可退回 vanilla 地形（`-Dforgeborneodyssey.disableTerrain=true`） |
| 不重复造轮子 | 不自己写 `ChunkGenerator`；在 vanilla 生成链上做重塑 |
| 可分阶段交付 | P1 出来就"能看"，P2 才谈"好看" |

### 2.3 不做的事（本周期）

- ❌ 不换 `ChunkGenerator`、不改 dimension JSON、不替换 `NoiseRouter`
- ❌ 不动海平面（63 固定）、不动地层柱总厚（≈110 格）
- ❌ 不做浮空岛/超平坦/自定义 y 范围
- ❌ 不追求与 Terralith 等世界生成 mod 兼容（见 §12）

---

## 三、总体架构

```
                      ┌──────────────────────────────┐
 (x,z,seed) ─────────▶│ GeoField（单一事实源，纯函数） │
                      │  c 大陆度 / b 板块边界        │
                      │  rift 带 / ridge 带 / seg 分段 │
                      └───────────┬──────────────────┘
                                  │ 每列一次，缓存
          ┌───────────────────────┼────────────────────────┐
          ▼                       ▼                        ▼
   GeoTerrain.surfaceHeight   构造域判定（取代          地层参数
   （本文档 §4，四层叠加）      computeDomain 内部实现）  （unroof→层界）
          │
          ▼
   noisy 重塑层（mixin @ SURFACE 之前）→ vanilla SurfaceRules → Carvers → Features
```

新增（设计层命名，实现时可微调）：

```
geology/
  GeoField.java        — 场计算 + 每列缓存（替换 GeoTectonics 内部噪声计算）
  GeoColumnData.java   — 单列快照 record（c, b, rift, ridge, seg, domain, 派生）
world/
  GeoTerrain.java      — surfaceHeight(x,z,seed)、shapeChunk()、调试用采样
  TerrainProfile.java  — E_base(c) 控制点插值表（§5.1）
mixin/
  NoiseBasedChunkGeneratorMixin  — 已有空壳，接入点见 §8
```

`GeoTectonics` 保留公开 API 不变，内部改为读 `GeoField`（对 `GeoStrataReplacer`、矿、地表零改动）。

---

## 四、高程模型

总式（每列）：

```
E_raw(x,z) = E_base(c) + E_orogen + E_foreland + E_rift + E_volcano
             + E_ridge + E_trench + E_detail − E_erosion
E(x,z)     = softCap(E_raw, knee=150, span=45)      // 超 150 后 tanh 压平，渐近 195
```

`softCap` 的理由：硬裁 `min(E,175)` 会在山顶切出一片绝对平的"台面"（P0 第一版就是这样，雪白山顶连成云朵状）；tanh 软上限保留峰值差异，最高约 186。

其中 `c = GeoField.continentality(warp(x,z))`，`b = GeoField.plateBoundary(warp(x,z))`，全部复用 `GeoTectonics` 现有噪声尺度（见 §13 参数表），不新增噪声源。

### 4.1 E_base(c)：海陆基准面（必选）

用控制点 + 单调插值（`np.interp` / 段间线性，斜率即地表坡度）定义基准高程。**P0 校准后控制点**（3 个种子实测，见 §8.1）：

| c | 基准高程 y | 备注 |
|---|---|---|
| −1.00 | 12 | 深海平原（洋壳基底） |
| −0.80 | 15 | |
| −0.60 | 19 | 大洋盆地 |
| −0.45 | 26 | |
| −0.32 | 34 | 陆坡上段 |
| −0.22 | 41 | |
| −0.14 | 46 | 陆架外缘 |
| −0.06 | 50 | |
| +0.02 | 53.5 | 陆架 |
| +0.09 | 56.5 | |
| +0.14 | 59.5 | 近岸浅海 |
| **+0.20** | **63** | **海岸线（海平面）** |
| +0.25 | 66 | 海滩/沿海平原 |
| +0.30 | 69 | |
| +0.38 | 73 | 地台 |
| +0.47 | 79 | |
| +0.57 | 86 | 高原面 |
| +0.70 | 94 | |
| +0.85 | 100 | 盾区/克拉通核 |
| +1.00 | 106 | |

设计要点：

- 海岸线定在 `c ≈ +0.20`（P0 实测：`c` 在 P5/P95 约 −0.67/+0.53，把 63 放在 +0.20 时陆地占 36–63%，见 §8.1）。
- 海岸段（+0.14 … +0.30）4 格/0.06c 的斜率，保证"水陆过渡"是浅海沙滩而非悬崖入海。
- 陆架（−0.22 … +0.14，y 41→59）宽约数百格，坡折在 `c ≈ −0.14` 处斜率最大。
- 陆地内部必须比 P0 第一版**陡**：旧曲线 63→66 跨越 0.07c，实测出大片几百格宽的沙色平原，看上去像没有内陆。

### 4.2 E_orogen：造山带抬升（必选）

```
u   = smoothstep(0.55, 0.95, b)                    // 边界强度 → 造山权重（P0 校准）
seg = fbm(seed+7, x/420, z/420) ∈ [0,1]            // 沿走向分段，山系不连续等宽
land = smoothstep(0.04, 0.25, c)                   // 只在陆上抬升
E_orogen = 75 · u^1.4 · (0.55 + 0.45·seg) · land
```

- `u^1.4` 让山的核心区小而陡、外围平缓。
- `seg` 让山系沿走向有"山口/低谷"，玩家能走过去，不是一堵墙。
- 阈值从 0.42/0.85 抬到 **0.55/0.95**：`b = |a−b|` 的均值约 0.48、P95 约 1.15，`b>0.55` 的造山域本身已占全图 23–52%，再按 0.42 起抬就会让"地图上 1/4 都是山"（P0 第一版实测 >y100 面积 17–30%）。
- 刀脊细节（ridge）单独一层：

```
r = ridgedNoise(seed+11, x·0.006, z·0.006) ∈ [0,1]
E_ridge = 10 · u · (2r − 1) · land
```

### 4.3 E_foreland：山前带（必选）

```
f = smoothstep(0.28, 0.55, b) · (1 − u) · land
E_foreland = 12 · f · (0.5 + 0.5·seg2)              // seg2 = 另一种子分段
```

山前带抬 4–10 格，给冲积扇（§6.2）一个"坡脚"，山脚不直接掉到平原。

### 4.4 E_rift：大陆裂谷（必选）

只在陆内、且 `b` 中等的区域出现（否则与造山带打架）：

```
inContinent = smoothstep(0.30, 0.45, c)
band        = 1 − min(1, |n3| / 0.06)    // n3 = perlin(x·0.0005, z·0.0005, seed+3333)
rim         = exp(−((|n3| − 0.085) / 0.03)^2)
E_rift      = (−22·band^1.5 + 12·rim) · inContinent
```

- 轴部 −22 格（谷底可低于海平面 → 湖盆/盐盘），两侧 +12 格肩部（P0 用高斯肩，比 `smoothstep(0.6,1,band)` 更像地堑）。
- 谷宽 ≈ 2·0.06/尺度 ≈ 数十到百格，走向由 `n3` 等值线决定。
- 断陷的阶梯状几何（地垒/地堑）在 P2 用"按 band 分级的台阶"实现，P1 先做平滑 V 谷。

### 4.5 E_volcano：火山锥（必选，格点驱散）

```
cell = 320                       // 格点间距
cx,cz = gridCell(x,z,cell) + jitter(cellSeed, ±80)
p     = probability(domain) · (0.15 + 0.85·u)   // 远离板块边界几乎不长火山
d     = dist(x,z, cx,cz)
R     = 120 + 80·rand(cell)
H     = 40 + 45·rand(cell)
E_volcano = clamp((195 − 15 − E_before) / 60, 0, 1) · H · (1 − (d/R)^1.8) · step(0 < d < R)
crater    = 10 · 1[d < 0.15R]
```

火山概率（P0 校准后，**按格点 cell 的概率**）：

| 域 | 概率 | 说明 |
|---|---|---|
| 火山弧 VOLCANIC_ARC | 0.10 | 洋弧/岛弧链 |
| 造山带 OROGENIC_BELT | 0.06 | 陆弧 |
| 大陆裂谷 CONTINENTAL_RIFT | 0.03 | |
| 洋盆 OCEANIC_BASIN | 0.008 | 海山 |
| 被动陆缘 / 地台 / 盾区 | 0.002 / 0.001 / 0.0005 | 极罕见 |

- P0 第一版按 0.55/0.12 给概率，地图上撒了 40+ 个一模一样的"绿锥子"；现在靠 `u` 门控 + 低概率，全图只剩个位数。
- 海底火山同样生成，锥顶过 63 即海山/岛。
- 不做熔岩流/柱状节理（P4）；线性火山链（火山弧沿边界排成串）也留给 P4。

### 4.6 洋中脊与海沟（可选，建议 P1 就上，成本极低）

```
在洋内、b 高的带：E_ridgeOcean = +18 · bandOcean^1.2 − 6 · 轴部
在陆洋过渡（c ∈ [−0.28, −0.10] 且 b 高）：E_trench = −20 · gaussian(边界距离, σ=30)
```

两者都是纯函数叠加，代码量与噪声调用可忽略。

### 4.7 E_detail：细节噪声（必选）

按域给幅度，三个固定波长叠加（P0 校准）：

```
E_detail = amp(domain) · (0.50·n180 + 0.15·n60 + 0.35·n380)
```

| 域 | 幅度 | 说明 |
|---|---|---|
| 造山带 | ±12 | 山脊/沟谷（P0 先给平滑起伏，线性山脊留给 P1 的 elongation 项） |
| 火山弧 | ±10 | |
| 裂谷 | ±6 | |
| 地台 PLATFORM | ±5 | |
| 盾区 SHIELD | ±4 | 准平原 |
| 被动陆缘 / 洋盆 | ±5 / ±4 | |

- 60 格那一档权重压到 0.15：P0 第一版给 0.35 时，1024² 预览里山体被高频细节打成了"棉花糖"（法线乱跳），游戏里同样会出现"碎石子山"。
- 幅度合计不超过域基准的 1/3，避免细节盖过构造。

### 4.8 E_erosion：侵蚀与沉积（P2）

P1 不做，但模型必须预留减项（否则 P2 要改总式）。

1. **坡面松弛**：按域限坡 `θmax`（造山 45°、地台 20°、海岸 30°、洋壳 8°），两轮 `E ← E + relax·(avg8(E) − E)`，`relax` 逐列按"超限坡度"截断。纯函数、可并行、无跨区块状态。
2. **水系（D8）**：以 3×3 区块窗口（padding 32 格）在基础场上算流向与累积面积 `A`；河网 = `A > 80`（cell）。下切：

```
incise = k · (A/80)^0.3 · slope^0.5     // 主干河 8–25 格
```

3. **冲积扇**：出山口（坡度从 >18° 变到 <6°，`A` 大）→ 半径 40–90、抬 2–6 格的锥形堆积面。
4. **三角洲**：河口入海 → 海床抬到 61–63，分流。
5. **海滩/海蚀崖**：海岸列按 `topRock` 硬度分叉——硬岩 = 崖 + 0–3 格波切台；软岩 = 3–7 格沙滩。
6. **沙丘**：干旱（dryness>0.6）+ 平坦（坡 <3°）→ 走向一致的沙丘，波长 40–80、高 3–8。

---

## 五、与地质系统的耦合

### 5.1 unroof：剥蚀深度（核心耦合项）

地形抬升必须"吃掉"上覆地层，否则山永远只有山顶一层新岩。定义：

```
unroof(x,z) = clamp( (E(x,z) − 66) · 0.8 + 55·u^1.3 , 0, 90 )
```

写进每列缓存（`CachedColumn.unroof`），层界公式改为：

```java
int effectiveDepth = (cached.surfaceY - y) + cached.unroof
                   + (int) foldOffset + (int) dipOffset + (int) unconformityFold;
```

后果：

- 山越高、越靠造山核，山顶露出的层位越深 → 山顶出现下部层 / 变质核 / 侵入体。
- 地台、平原 `unroof ≈ 0`，层序与现在完全一致 → 已实现的地质行为不回归。
- 地层柱总厚 110 格，`unroof` 上限 90 保证仍能取到基底。

**必须同步**：

| 消费方 | 处理 |
|---|---|
| `WeatheringProfile` | 仍以**真实地表**为基准（风化壳长度不因 unroof 变化），但 `topRock` 换成 unroof 后的深部岩——视觉上山顶是风化壳盖着老岩，符合真实 |
| 变质/侵入体计算 | 同样用 `surfaceY + unroof` 作为"地质地表"，保证变质带不被山体"顶穿" |
| `SurfaceSediments` | 沉积物仍贴在真实地表；`IS_RIVER` 判定改为 `GeoTerrain.isRiver(x,z)`（P2） |
| 矿 | 赋矿层深度不变（`depthInHost` 逻辑不动）；砂矿判定改河/滩（P2） |

### 5.2 露头（P3）

山脊、断崖、河谷切面处：当 `unroof` 变化率大（坡度大）时，把表层风化壳厚度压到 1 格甚至 0 格（裸岩）。规则：`soilThickness = min(profile, 2)` 当坡 > 35°。

### 5.3 剖面与地表一致性（验收）

`/forgeodyssey geo column` 输出某列：地形高度、域、unroof、层序、最高/最低层位——这是人工验收"山的剖面解释得通"的工具。

---

## 六、世界生成接入

### 6.1 路线对比

| 路线 | 做法 | 侵入性 | 风险 | 结论 |
|---|---|---|---|---|
| **A. 原地重塑**（推荐） | mixin `NoiseBasedChunkGenerator`，在 vanilla 填好 noise 之后、`SurfaceRules`/`Carvers` 之前，逐列改成 `E(x,z)` | 小：只改列高，不动 `NoiseRouter` | 中：高度图/水要正确处理 | ✅ P1 采用 |
| B. 自定义 `ChunkGenerator` | dimension JSON 换 generator | 大：还要换 `BiomeSource`，与地形 mod 完全冲突 | 高 | P4 可选 |
| C. 纯 datapack `noise_settings` | 改 density function | 最小 | 表达不了板块边界（只有 vanilla 噪声原语） | ❌ 已放弃（§1.1） |
| D. 代码里组 `NoiseRouter` | 用自定义 `DensityFunction` | 大 | 插值格 4×8×4 → 重塑后仍有台阶 | ❌ |

**选 A 的理由**：改动面小、可回退、与已实现的 `StrataFeature`（UNDERGROUND_DECORATION，在 SURFACE 之后）天然兼容；地层"自顶向下"铺层会自动贴合新地表。

### 6.2 注入时序（关键）

```
ChunkStatus.NOISE
  └ NoiseBasedChunkGenerator.fillFromNoise  → vanilla 地形块
ChunkStatus.SURFACE
  ├ 【我们】mixin 注入 NoiseBasedChunkGenerator.buildSurface 或 SURFACE 阶段前置
  │   ① 逐列算 E(x,z) ② 抬升填石 / 下沉清块 / 补水删水 ③ 重置高度图
  └ vanilla SurfaceRules 铺草/沙（自动贴合新地形与 biome）
ChunkStatus.CARVERS    → 洞穴/峡谷在新地形上开凿（山体里挖出峡谷，符合预期）
FEATURES（UNDERGROUND_DECORATION 等）→ StrataFeature 铺层（读新高度图）
```

注入点备选（P1 实测选一个）：

- **H2（首选）**：`@Inject(method = "buildSurface", at = @At("HEAD"))`——此时 NOISE 已完成、高度图已 prime，我们改完必须**重算高度图**，再让 vanilla 的 `SurfaceRules` 使用。
- **H4（备选）**：沿用 `StrataFeature` 同款模式，加一个 `SURFACE_STRUCTURES`/`UNDERGROUND_DECORATION` 前置的 biome modifier feature 做重塑。优点：不碰 mixin；缺点：此时 `SurfaceRules` 已跑完，草地/沙滩需要自己补或接受错色。**若不碰 mixin 是硬要求，用 H4，代价是 P1 就要写地表重铺。**

### 6.3 实现要点（P1 必做）

1. **高度图重置**：`WORLD_SURFACE_WG`、`OCEAN_FLOOR_WG`、`MOTION_BLOCKING`、`MOTION_BLOCKING_NO_LEAVES` 全部重算（`Heightmap.primeHeightmaps` 若不可直接调，用 mixin accessor 或逐列 `setHeight`）。
2. **水**：新面 < 63 → 从 `E+1` 填到 63 的水；抬升 → 删掉 y 新表面以上到 63 的水；不处理含水层/洞穴水（P4）。
3. **基岩**：重塑只作用于 `[minY+8, maxY]`，不触碰底层；上层抬升用"占位岩"（`ModGeoBlocks` 里已有）——`StrataFeature` 稍后会整列覆盖，颜色只在没地层时可见。
4. **不做跨区块通信**：任何计算只读 `GeoField`（纯函数），不读邻区块方块 → 不会出现"先生成/后生成结果不同"的接缝。
5. **开关**：`-Dforgeborneodyssey.disableTerrain=true` 直接跳过重塑，便于 A/B 对比。
6. **命令**：`/forgeodyssey geo terrain [map|column|rebuild]`（`map` 导出当前区块 256×256 的高度/域 PNG 到 `logs/`）。

### 6.4 生物群系（P3，方案先定）

vanilla `MultiNoiseBiomeSource` 按 climate 参数（含 continentalness/erosion）选群系，与我们的地形无关 → 会出现"山上是海洋群系"。三条路：

| 方案 | 做法 | 成本 | 评价 |
|---|---|---|---|
| **M1 参数重映射**（推荐） | mixin `MultiNoiseBiomeSource.getNoiseBiome`，把 vanilla 的 `continentalness`/`erosion` 参数替换成我们的 `c` 与坡度派生值 | 小 | 山自动成为 windswept/mountain、海成为 ocean；残留气候噪声但整体对得上 |
| M2 自定义 `BiomeSource` | 完全自写 | 大 | P4 |
| M3 不换群系，只改地表 | `SurfaceSediments` 覆盖 | 最小 | 山顶沙地/海洋草方块，做不到 |

M1 具体映射（初值）：`vanillaContinentalness ← inverseE_base(c)`（把我们的高度反推成 vanilla 期望的 c 值），`vanillaErosion ← f(坡度)`（陡=低 erosion=山群系）。

**M1 之前（P1–P2）接受"群系与地形不一致"作为已知缺陷**，验收只看画面是否说得通。

### 6.5 气候与雪线（P3）

- 温度随海拔递减（约 −0.3 °C/10 格 → 1000 格级高原降 30 °C），mixin `Biome#getBaseTemperature` 或 `ClimateSettings` 侧注入。
- 后果：高山雪线、冻土（`WeatheringProfile` 的极地分支自动生效）、雪崩式裸岩。

---

## 七、性能预算

| 项 | 估算（每 chunk 256 列） | 依据 |
|---|---|---|
| `GeoField` | 0.3–0.8 ms | 每列 ~12 次噪声（现有域判定已算 5–8 次），单噪声 ~0.02 µs 级 |
| 重塑写块 | 0.4–0.8 ms | 平均每列改 20–40 格 `setBlockState` |
| 高度图重算 | 0.1–0.2 ms | 4 张图 × 256 列 |
| 侵蚀（P2） | 0.5–1.5 ms/chunk（3×3 窗口摊薄） | D8 在 512×512 上，纯整数 |
| **合计新增** | **≤ 3 ms** | 现状 strata 40–80 ms，可接受 |

不达标时先降级：细节噪声只算 1 档、`GeoField` 按 4×4 列复用（同列内恒定）。侵蚀窗口必须共享缓存，否则 3×3 重复算 9 倍。

---

## 八、分期计划

| 阶段 | 内容 | 交付判据 | 估时 |
|---|---|---|---|
| **P0 离线预览** | `tools/dev/terrain_preview.py`：Python 复刻 `GeoField` + `E_base` + 构造项，输出 3–4 个种子的 2048² 高程/坡度/域/水系 PNG，叠地质域图与海岸线 | 海陆比 25–35%、山系沿 `b` 脊、裂谷在陆内、河谷从山到海连续；参数表定稿 | 2–4 d |
| **P1 骨架地形** | `GeoField` + `GeoTerrain` + mixin 重塑 + 高度图/水 + 开关 + 命令 | 进世界能看出海陆/山系/裂谷；地层照常生成不崩；`/geo terrain map` 可用 | 5–8 d ✅ **代码已落地 2026-11-01，待实测**（见 §8.2） |
| **P2 侵蚀与水系** | 坡面松弛、D8 水系、河谷下切、冲积扇、三角洲、海滩/海蚀崖、沙丘；砂矿改河床判定 | §2.1 连续性验收通过 | 8–12 d |
| **P3 剥蚀与对齐** | unroof 传地层、露头、雪线、生物群系 M1 重映射 | 山顶露老岩；山上是山群系 | 6–10 d |
| **P4 长期** | 自研洞穴（层面洞/喀斯特/断裂破碎带）、含水层、火山（熔岩流/柱状节理）、冰川（U 形谷/冰碛） | —— | —— |

**P1 与 P2 的分界**：P1 出来"像地球"，P2 出来"有故事"（水往哪流、砂在哪沉）。

### 8.1 P0 结果（2026-11-01，`tools/dev/terrain_preview.py`）

脚本：1024² @ 8 格/像素（8192×8192 格视野），与 `GeoNoise`/`GeoTectonics` 的 `mix64`/值噪声/阈值逐条对齐；高程模型含 §4.1–4.5、4.7，不含侵蚀（P2）。

| 种子 | 陆地 | P95 高程 | 峰值 | >y100 | >y130 | 造山域 |
|---|---|---|---|---|---|---|
| 8675309 | 36.2% | 124 | 186 | 9.9% | 3.8% | 34.1% |
| 12345 | 44.2% | 133 | 174 | 14.5% | 5.9% | 51.6% |
| 20261031 | 63.2% | 115 | 184 | 8.3% | 2.6% | 22.8% |

结论与遗留：

1. **基准面曲线可用**，但必须"陆地内部够陡、海岸够窄"（见 §4.1 的教训）。
2. **山高与面积**：+u 阈值 0.55 时 3 个种子 >y100 约 8–15%、峰值 174–186，符合 Q1（+90）。若想更"地球"（>y100 <8%），把 `orogenStart` 再抬到 0.60。
3. **造山域占 23–52%**（`b>0.55`），实际长山只有其中 `u` 高的核部 —— 山系是"团块状山原"而非"线性山链"。**线性山链需要在 P1 加 elongation 项**（沿 `b` 等值线方向拉伸的脊线噪声），P0 未做。
4. **河网**：P0 用"大尺度地形 + 强平滑 + D8"近似，图上河网仍断成短段（未做填洼）。**P2 必须做 priority-flood 填洼**，否则河谷切不出来；P1 的主干河建议先只画"从山口到海"的插值河道。
5. **火山**：格点驱散 + `u` 门控后全图只剩个位数，但位置随机，不成链。P4 要做"沿边界等值线排布"的火山弧。
6. **大陆尺度（Q2）**：现有 `c`（0.001/0.003/0.007 三档）产出的陆地偏"碎岛"，在 8192 格视野内大陆经常只有 1–2 块。脚本里做了实验项 `craton_mix=0.45`（叠加 0.00035 尺度的低频项，增益 1.7）——大陆明显成块、更像地球，但**海陆比随种子波动变大**（36% → 63%）。建议：**保留实验项但降权到 0.3**，或接受"有的种子是群岛世界、有的是泛大陆"。
7. **海岸带**：3 个种子都能看到连续的浅海陆架 + 沙滩环，符合"水陆过渡不悬崖"的目标。

预览图：`_terrain_preview/<seed>_terrain.png`（高程阴影+海岸+河网）、`_domain.png`（构造域，验证山系与 OROGENIC_BELT 对齐）、`_slope.png`（坡度）。

### 8.2 P1 实现状态（2026-11-01）

代码已全部落地，**未编译、未进游戏**（构建由用户执行）。

| 文件 | 内容 |
|---|---|
| `geology/GeoNoise.java` | `continentalityNoise` 叠 0.00035 尺度低频项（`CRATON_MIX`，默认 0.45，读 `-Dforgeborneodyssey.cratonContinentality`）；**c 同时喂地形与构造域** |
| `geology/GeoTectonics.java` | 新增 `continentality(x,z,seed)` / `plateBoundary(x,z,seed)` 访问器（复用记忆化 warp） |
| `world/GeoTerrain.java` | 纯函数高程唯一事实源：§4.1–4.5 + 4.7 + 软上限，参数与 `tools/dev/terrain_preview.py` 的 `P` 表逐项对齐 |
| `world/TerrainShaper.java` | 按列重塑：抬升填 `STONE`、下沉清 `AIR`、低于海平面补 `WATER` 到 63；区间 `[minY+8, minY+height-2]`；完成后 prime `WORLD_SURFACE_WG` + `OCEAN_FLOOR_WG` |
| `mixin/NoiseBasedChunkGeneratorMixin.java` | `@Inject(method="buildSurface", at=HEAD)` → `TerrainShaper.reshape(region, chunk)`（SURFACE 阶段、SurfaceRules 之前） |
| `geology/GeoDebugSwitches.java` | `DISABLE_TERRAIN`（`-Dforgeborneodyssey.disableTerrain=true`） |
| `core/registration/ModCommands.java` | `/forgeodyssey geo terrain column`（`height` 同义）打印 `c b domain E top actual diff` |

与本文档的**有意偏差**（P1 范围内不做）：

1. **§4.6 洋中脊/海沟未做** —— 预览里也没有，先保证"Java 与离线图逐像素对得上"，P2 再补。
2. **无侵蚀**：没有坡面松弛、没有河谷下切，山体是"噪声塑形"而不是"水切出来的"（P2）。
3. **火山取本列构造域**（预览取格点自身像素）——火山稀少，边缘差异可忽略。
4. **生物群系未重映射**（P3 的 M1）：海面上升/下降后，沙滩可能出现在山上、雪线不跟高度走。
5. **只 prime 两张 `_WG` 高度图**：`MOTION_BLOCKING` 系列由 FEATURES 阶段自己 prime，过早写只是多花一次全列扫描。
6. **craton 默认 0.45 会改构造域与地层分布**：与 P0 预览一致；想退回旧地质就 `-Dforgeborneodyssey.cratonContinentality=0`。

实测顺序建议：`geo terrain column` 看 `diff≈0` → 走到海岸看沙滩/水质 → 上山看雪与露头（露头要等 P3）→ `disableTerrain` 对比同种子回归 → 看日志里 `[geo] terrain reshape` 的 avg ms 是否把 tick 拖垮。

---

## 九、风险与兼容

| 风险 | 说明 | 对策 |
|---|---|---|
| 旧存档接缝 | 只影响新生成区块，边界高度突变 | 版本说明提示"建议新世界"；地形/种子参数变更一律视为 breaking |
| 与其他地形 mod | Terralith/Tectonic 类会覆写同一注入点 | 明确不兼容；开关可退回 vanilla |
| 结构/村庄 | 走 vanilla 高度图，重塑后自动适配；但结构可能落在陡坡/水下 | 接受；P2 后加"平坦度检查"（可延后） |
| 出生点 | 可能在深海/峭壁 | 出生点搜索改为"找 `c>0.1` 且坡度<10°"；或给 `/setworldspawn` 提示 |
| 群系错配（P1–P2） | 山上出现海洋群系、地表成沙 | 已知缺陷，P3 M1 修 |
| 重塑后 vanilla surface 规则 | 硬岩上铺草/沙看起来假 | `SurfaceSediments` 与 `WeatheringProfile` 已按岩性分支，P2 再加"硬岩裸面" |
| 性能 | 见 §7 | 降级顺序：细节噪声 → 侵蚀窗口 → 缓存粒度 |

---

## 十、待拍板（带推荐）

| # | 问题 | 选项 | 我的推荐 |
|---|---|---|---|
| Q1 | 山高上限 | +60 温和 / **+90** / +120 夸张 | **+90**（最高约 y=200，`unroof` 90 格刚好能下探到基底） |
| Q2 | 大陆尺度 | 维持现有 / **加大陆尺度项** / 加倍放大 | **加 0.00035 尺度低频项、权重 0.3–0.45**（§8.1 已验证更成块，代价是海陆比随种子波动） |
| Q3 | 水系何时上 | **P1 只做主干河+海岸** / P1 完整 D8 | **P1 主干**：P1 没有水，山看起来像石头堆 |
| Q4 | 群系对齐 | **P3 用 M1 参数重映射** / 不换群系 | **M1**，成本最低、效果最大 |
| Q5 | 旧存档 | **接受接缝 + 建议新世界** / 做迁移 | **接受**：地形与地层强相关，迁移不现实 |
| Q6 | 原版洞穴 | **P1 保留** / P1 关掉等 P4 | **保留**：峡谷会切穿新山，正好当"河谷"用 |

---

## 十一、参数表（P0 校准后）

| 参数 | 值 | 说明 |
|---|---|---|
| `SEA_LEVEL` | 63 | 固定，所有模块共用 |
| `contiScales` | 0.001 / 0.003 / 0.007（权重 0.6/0.3/0.1） | 复用 `GeoTectonics` |
| `cratonScale` / `cratonMix` / `cratonGain` | 0.00035 / 0.3–0.45 / 1.7 | Q2 实验项（P0 验证） |
| `plateScale` | 0.0005 | 板块边界（\|a−b\|） |
| `warp` | 0.021/±18、0.083/±6 | 复用 |
| `baseKnots` | 20 个控制点，海岸在 c=+0.20 | 见 §4.1 |
| `softKnee` / `softSpan` | 150 / 45 | 软上限，渐近 195 |
| `orogenStart/Full` | 0.55 / 0.95 | smoothstep 区间（P0 实测 0.42/0.85 山太多） |
| `orogenMax` | 75 | 造山带最大抬升 |
| `orogenSegScale` | 420 / 160 | 山系分段两个波长 |
| `ridgeAmp` / `ridgeScale` | 10 / 166 | 刀脊幅度与波长 |
| `forelandAmp` / `forelandRange` | 12 / 0.28–0.55 | 山前带 |
| `riftDepth` / `riftShoulder` | 22 / 12 | 裂谷轴部 / 肩 |
| `riftWidth` / `riftRimWidth` | 0.06 / 0.03 | 带半宽 / 肩宽（噪声单位） |
| `volcanoCell` | 320 | 火山格点 |
| `volcanoRadius` | 120–200 | 锥半径 |
| `volcanoHeight` | 40–85 | 锥高 |
| `volcanoProb` | 见 §4.5 表（按格点） | P0 实测按"每像素"给会满图锥子 |
| `oceanRidgeAmp` / `trenchAmp` | 18 / 20 | P1 再加 |
| `detailAmp` | 造山 12 / 弧 10 / 裂谷 6 / 地台 5 / 盾 4 / 被动 5 / 洋盆 4 | 权重 0.50·n180 + 0.15·n60 + 0.35·n380 |
| `slopeMax` | 造山 45° / 地台 20° / 海岸 30° / 洋壳 8° | 侵蚀限坡（P2） |
| `riverThreshold` | 900 cell @8 格（P2 换成 A>80 的正式口径） | P0 预览用 |
| `unroofGain` / `unroofMax` | 0.8 / 90 | 剥蚀深度 |
| `soilClipSlope` | 35° | 超过则风化壳压到 ≤2 格 |

---

## 十二、验收清单（P1 结束）

> 状态（2026-11-01）：代码已落地，下列每项都需**游戏内实测**；打 ✅ 的表示"工具已就位"而非"已验证"。

- [ ] 4 个种子 × 4 个坐标（每种子），截图判读：能指出"这是山/这是谷/这是海岸"
- [ ] 陆地占 35–50%（P0 实测 36–63%，群岛/泛大陆都允许）—— 用 `/geo terrain column` 抽样 + 俯视截图估
- [ ] >y100 面积 ≤ 15%，峰值 ≤ 195（Q1 的 +90）
- [ ] 从任一山脊向海走，能不下水地走到海岸（或明确被峡湾/海沟隔断）
- [ ] 地层生成不报错、`[geo] strata gen` 平均耗时 < 100 ms/chunk
- [ ] ✅ `-Dforgeborneodyssey.disableTerrain=true` 开关（代码就位，待实测回退）
- [ ] ✅ `/forgeodyssey geo terrain column` 能解释一列：`c b domain E top actual diff`（代码就位）
- [ ] 旧存档能进（有接缝，不崩）
