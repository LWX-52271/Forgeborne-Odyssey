# 地质收尾（Phase 8-0）：真倾角与断层位移

本轮只补两件事：**地层倾角**与**断层面的空间形态**。目标是把此前"水平层 + 垂直断移"的近似，换成"层界倾斜、断层面也倾斜"的几何，不新增方块、不改矿床框架。

## 1. 真倾角

### 1.1 参数

| 构造域 | 倾角 | 说明 |
| --- | --- | --- |
| 盾区 SHIELD | 2–6° | 克拉通内部近水平 |
| 地台 PLATFORM | 0.8–3° | 几乎水平，只有轻微掀斜 |
| 造山带 OROGENIC_BELT | 22–42° | 褶皱-逆冲带，倾角大 |
| 陆内裂谷 CONTINENTAL_RIFT | 10–22° | 半地堑式掀斜 |
| 被动陆缘 PASSIVE_MARGIN | 3–8° | 向海缓倾 |
| 火山弧 VOLCANIC_ARC | 15–30° | 火山岩系掀斜 |
| 洋盆 OCEANIC_BASIN | 0° | 保持水平（洋壳层理近平） |

倾角方位角取 `foldAxisStrike() + 90°`：褶皱轴走向与倾向垂直，倾角块体沿轴向一致、沿倾向抬降，视觉上就是"层界斜着切过剖面"。

### 1.2 位移公式

`GeoStructure.computeDipOffset(x, z, style, seed, domain)`：

```
u    = x * sin(azimuth) + z * cos(azimuth)          // 沿倾向的连续坐标
frac = u / panel - round(u / panel)               // 相邻断块/倾斜面板的锯齿，[-0.5, 0.5]
raw  = tan(dip) * frac * panel * 0.5              // 倾角 × 水平跨度 = 高差
max  = 4 + dip * 0.6                              // 饱和上限，避免陡倾时地面被拉出大坑
raw  = clamp(raw, -max, max) * domainBoundaryDecay
```

- `panel = style.dipPanelWidth()`（默认 256 格）：同一面板内层界线性抬降，面板之间用锯齿回折，形成"倾斜岩层被一系列缓坡台阶切过"的效果，而不是整片地面变成斜面。
- 饱和上限保证地表附近不会出现 ±20 格的悬崖；`domainBoundaryDecay` 在构造域交界 96 格内衰减到 0，避免相邻域倾角突变产生断层墙。

### 1.3 接入点

`GeoStrataReplacer.applyStrata` 每列算一次 `dipOffsets[idx]`，`computeRock` 里

```java
float effectiveSurfaceY = cached.surfaceY + foldOffset + dipOffset + unconformityFold;
```

于是"深度 = 地表 - 该点高度"整体随倾斜层界平移；快速路径用 `depth + foldShift + dipShift`（`dipShift = (int) dipOffset`）。

## 2. 断层位移

### 2.1 断层面倾斜

`GeoStructure.computeFaultEffect(x, y, z, seed)` 中，断层面的水平距离随深度校正：

```
signedDistance += (FAULT_REF_Y - y) * cot(dipRad)      // FAULT_REF_Y = 64，dip 夹在 5–89°
```

即浅部断层面偏一侧、深部偏另一侧，剖面上是一条斜线；`dip` 取该点构造域倾角（无倾角时回退 5°，保持近垂直）。

### 2.2 逐 section 采样

原来每个区块只用 y=64 一个采样点算断层，深部与浅部看到的是同一位置、同一断距——这是"垂直断移"的观感来源。现在：

```java
FaultResult[] bands = new FaultResult[chunk.getSectionsCount()];
for (int b = 0; b < bands.length; b++) {
    bands[b] = GeoStructure.computeFaultEffect(x, minY + b * 16 + 8, z, worldSeed);
}
...
int bi = Math.min(bandCount - 1, Math.max(0, (y - minBuildY) >> 4));
FaultResult fault = bands[bi];
```

每个 16 格高的 section 用其中心高度采一次断层，块循环里按 y 取对应 band；这样同一断层面在不同深度给出不同的水平位置与断距，剖面上出现"上盘下滑、断层面斜切层理"的真实关系。

断距仍是整数格（`round(verticalOffset)`），因为 1.20.1 的方块世界无法做亚格错断；亚格部分由 2.1 的 `signedDistance` 平滑掉。

### 2.3 快速路径门控

`fastPath` 现在要求**该列所有 band** 都满足 `!inDamageZone() && |verticalOffset| < 0.5`：

```java
boolean faultFree = true;
for (FaultResult fr : faultBands[idx]) {
    if (fr.inDamageZone() || Math.abs(fr.verticalOffset()) >= 0.5f) { faultFree = false; break; }
}
fastPaths[idx] = ... && faultFree;
```

否则浅部无断层、深部过断层时，快速路径会把断层带整段铺成同一岩性。

## 3. 观测

`/forgeodyssey geo info` 新增一段：

```
structure= dip=28° az=137° fold=1.83 dipOff=-2.41 fault(throw=3)
```

- `dip` / `az`：该列构造倾角与方位；
- `fold`：原有褶皱位移；
- `dipOff`：倾斜层界带来的额外深度偏移（正=地表层界下移）；
- `fault(throw=N)` 或 `faultZone(breccia=cataclasite)`：该点所处深度对应的断层带。

## 4. 验收

1. 造山带剖面（`/forgeodyssey geo info` 多取几个 x）应看到 `dip` 20–42°，`dipOff` 随 x 线性变化，层界斜切；
2. 跨断层带（`dipOff` 突变处）向下挖，断距应随深度改变，断层角砾岩带随深度侧移；
3. 地台/盾区 `dip` 应 < 6°，肉眼看层界接近水平，只有微弱的区域性掀斜；
4. 性能：`[geo] strata gen ... avg X ms/chunk` 不应明显高于改动前的 41–52 ms（每列多 1 次倾角运算 + `sectionsCount` 次断层采样）。

## 5. 未做（留给后续）

- 断层两侧岩性对比度（currently 只搬移层界，不换岩性）；
- 倾角与褶皱叠加时的面积守恒（现在两者是简单相加，陡倾+紧闭褶皱会局部压缩层厚）；
- 逆冲推覆体（duplex）、走滑断层的水平位移。
