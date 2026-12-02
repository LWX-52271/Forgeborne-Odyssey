# 地层观感改造：层内薄夹层与随深度放大的褶皱

> 版本：2026-11-02（A+B 方案）
> 目标：解决"游戏内地层像千层糕"——大色块叠大色块、层界永远平行、层厚节奏单一
> 依赖：`geology/CachedColumn.java`、`geology/GeoStrataReplacer.java`、`geology/GeoDebugSwitches.java`
> 前置阅读：`TECH_SPEC_GEO_PHASE1.md`（地层柱）、`TECH_SPEC_GEO_PHASE8_STRUCTURE.md`（褶皱/倾角/断层）

## 一、问题诊断

现网地层之所以"规整"，是五件事叠加的结果：

| # | 成因 | 代码位置 |
| --- | --- | --- |
| 1 | 每列只有 4–6 个单元，单层 11–82 格，且"次岩性"是**整层替换**，不是层内夹层 | `StratigraphicColumns` 各柱、`CachedColumn:63-70` |
| 2 | `foldOffset`/`dipOffset` 对所有深度加**同一个**竖直位移 → 层界永远平行 | `GeoStrataReplacer.computeRock` |
| 3 | 大部分陆地倾角极低（平台 0.8–3°、盾 2–6°、被动陆缘 3–8°），只有造山带 22–42° | `GeoTectonics.dipFor` |
| 4 | 层厚起伏只有 0.012（约 80 格）一档尺度 | `CachedColumn.actualThickness` |
| 5 | 缺层内薄夹层、普遍的角度不整合削截、断层错断 | 全局 |

本次只做 1 的补丁（A）与 2、4 的补丁（B），都是"呈现层"改动，不动地层定义、不动构造场。

## 二、A 方案：层内薄夹层

### 2.1 数据

`CachedColumn` 每个单元多存四样东西（`byte/int` 数组，每列约 24 字节）：

| 字段 | 含义 |
| --- | --- |
| `bedPeriod[i]` | 夹层"桶"周期，3–4 格；0 表示该层不做夹层（基底） |
| `bedDensity[i]` | 成层概率，60–91（百分制） |
| `bedSeed[i]` | 该层的整型哈希种子（由 `seedHashLong(x*31+i, z*17+3, seed+0xBED5)` 得到） |
| `bedRock[i]` | 夹层岩性：优先用本层 `secondaryRock`，与主岩相同则退回 `SILTSTONE` |

### 2.2 判定（写地层时 O(1)）

```java
int bucket = depthInUnit / period;
int within = depthInUnit - bucket * period;
int h = bedSeed + bucket * 0x85EBCA6B;   // 桶号哈希
h ^= h >>> 15; h *= 0xC2B2AE35; h ^= h >>> 13;
if ((h & 0xFF) >= bedDensity) return primary;   // 这个桶不成层
int thick = 1 + ((h >>> 9) & 1);                // 1–2 格
if (within >= thick) return primary;
return bedRock;
```

要点：

- **不做逐格噪声**：一个区块 9.8 万格，逐格 perlin 会直接吃掉性能预算；桶哈希只有几次整数运算。
- **不做等间距条纹**：桶是否成层、厚度都由桶号哈希决定，间距与厚度随桶号跳变，视觉上是不规则的页岩/灰岩互层。
- 断层的角砾带（`FaultResult.inDamageZone()`）优先返回，不叠夹层。
- 基底单元（`meanThickness >= 900`）不做夹层，避免把深部结晶基底打碎。
- 离线统计（`tools/dev/interbed_stats.py`，400 列 × 160 格）：周期 3 时夹层覆盖 11.6–17.6%、周期 4 时 8.7–13.1%，平均厚度 1.48–1.50 格，每 160 格出现 9–19 段。取 `period = 3 + (h&1)`、`density = 60 + ((h>>>3)&31)`，落在约 11–18% 覆盖、每 160 格 12–18 段。

### 2.3 接入点

`GeoStrataReplacer.baseRock(...)` 末尾：

```java
int unitIndex = cached.findUnitIndex(effectiveDepth);
return cached.rockWithInterbeds(unitIndex, effectiveDepth);
```

快速路径同样改走 `rockWithInterbeds`，两条路径必须一致，否则快/慢交界会出现竖直断缝（历史上已踩过两次）。

## 三、B 方案：褶皱随深度放大 + 层厚多尺度

### 3.1 褶皱随深度放大

```java
static int foldShiftFor(int depthBelowSurface, float foldOffset) {
    float factor = 0.55f + 0.7f * Math.min(1f, depthBelowSurface / 90f);
    return (int) (foldOffset * factor);
}
```

- 浅部 0.55 倍、90 格以下 1.25 倍。上部层界平缓、下部被压得更紧，层与层不再平行。
- `computeRock` 与快速路径**都调这个函数**，保证位移公式唯一。
- `dipOffset` 不参与缩放：倾角面板本身就是低频大尺度场，再按深度缩放会让层界在深处收敛成锥形，反而失真。

### 3.2 层厚多尺度

```java
double near = perlin(x*0.012, z*0.012, seed + 31*(i+1));   // 约 80 格
double wide = perlin(x*0.0012, z*0.0012, seed + 13*(i+1)); // 约 830 格
factor = 1 + (near*0.6 + wide*0.4) * variation * 2;
```

单尺度起伏会让整片地层以同一个节奏鼓缩，仍像被统一挤压过；两档叠加才有"这块厚、那块薄"的区域性差异。每列多 4 次 perlin（一个单元一次），有 `ColumnCache` 兜底。

## 四、开关与观测

| 开关 | 作用 |
| --- | --- |
| `-Dforgeborneodyssey.disableInterbeds=true` | 关掉 A（退回整层单一岩性），用于 A/B 对比 |

观测：

- `/forgeodyssey geo info` 看 `block=` 是否在相邻几格之间反复切换（互层区应能看到 page 岩性交替）。
- `geo reveal 96 8` 切一个剖面：应看到"厚层主体 + 若干 1–2 格细粒夹层"，而不是整层一色。
- 用 `/forgeodyssey geo reveal 96 8` 切一条剖面，直接看层界是否还平行（地貌已删，没有崖壁可用作观察点了）。

## 五、验收

- [ ] 进游戏切剖面：800 格内能遇到 ≥3 处互层段，每段 ≥5 条夹层。
- [ ] 崖面 40 格高处与 90 格深处的同一层界不再平行（肉眼可辨）。
- [ ] `disableInterbeds` 对比：开启时崖面颜色层次明显更多。
- [ ] `[geo] strata gen` 的 avg ms/chunk 相对改造前增加 <15%。
- [ ] 无 NPE、无越界（空柱/基底/断层带/侵入体四种边界情况）。

## 六、未做

- 角度不整合的普遍削截（`GeoUnconformity` 目前只对部分域生效）。
- 层内交错层理/透镜体（需要三维噪声，成本高于本次目标）。
- 断层错断的可视化增强（现在只有损伤带与 ≥0.5 格位移才有影响）。

## 七、P1 表生层：陡坡裸岩 + 岩屑裙 + 河岸冲积（2026-11-08）

方山/地貌系统删除后，地形只剩原版高度，而地层只写入 depth≥3，顶部 2 格永远是草/土/砂 —— 陡坡挂草、崖面与岩层无关。P1 只改**材质**、不动高度（因此不需要重算/回写高度图），先解决"看起来不像岩石"。

### 7.1 陡坡裸岩（`GeoStrataReplacer.applySurfaceCover`）

- 坡度用 3 格取样（`columnSteepness`，每个方向取区块内还能走的最远步长，避免区块边界出现量不到坡度的方格缝），而不是原来的单格最大高差。
- 触发阈值 `0.60–0.90`（≈32°–41°，带坐标哈希抖动）；超过阈值后把顶部整段风化壳换成该深度真实岩层。
- 厚度 = `min(8, 3 + 风化剖面总厚)`，最陡处 +2、哈希 ±1，下限 2 格。岩层走与写循环相同的快/慢路径（`rockWithInterbeds` / `computeRock`），保证崖顶与下方剖面连续。
- 只替换草/土/砂/砾/黏土/雪/风化壳/8 种土壤（`isCoverHost`），遇到建筑、水、矿石立即停止；水下列与空柱跳过。
- 开关：`-Dforgeborneodyssey.disableSurfaceCover=true`（A/B 对比"陡坡挂草"）。

### 7.2 岩屑裙（`TalusFeature`）

- 旧判定 `slope >= 3`（≈72°）几乎不触发；且 `isNaturalGround` 不认本模组岩石方块，地层写入后地表根本没有"自然地面"。现在：`坡度≥2 或 4 格内上坡抬升≥3` 即触发，半径 2–4、尝试数 `8 + slope*2 + rise`，并接受 `GeoRockBlock` 作为地面。
- 放在 `underground_ores` 步（先于地层写入），岩性用 `getSurfaceRockClass` 现场算。

### 7.3 河岸冲积（`SurfaceSediments.applyRiverbank`）

- 旧版只有水下河床/海滩铺沉积，陆上河岸不铺。现在 river 生物群系的陆上列按高出海平面高度分带：0–1 格砾/砂边滩、2–3 格砂质天然堤、4–7 格黏土/粗土河漫滩、>7 格只在局部留砂砾坝；坡度 >2 不铺。
- 只按本列高度与生物群系判断，不跨区块读"离河多远"，生成结果与区块加载顺序无关。
- `isSedimentHost` 增加 `GeoRockBlock`，沉积物才能盖在新鲜岩面上。

### 7.4 验收（新区块；旧区块不补改）

- [ ] 陡坡（≥45°）≥50% 的列表面是岩层，不再是草方块。
- [ ] 崖面（≥3 格高）不出现悬空草方块，也不出现"草—土—风化壳—岩"的夹心色带。
- [ ] 山脚有连续岩屑裙（砾石/碎岩/碎裂基岩），不是零星几点。
- [ ] 河岸能看到砂/砾边滩与黏土河漫滩，且不会把整条河谷刷成沙色。
- [ ] 材质边界呈锯齿状，无沿区块边界的整齐直角缝。
- [ ] `disableSurfaceCover` 对比：开启时裸岩面积明显增加。
