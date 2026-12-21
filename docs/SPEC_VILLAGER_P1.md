# 开发规格：夏朝村民 · 一期「按一天过日子」

> 这份文档是自包含的，接手的人不需要翻聊天记录。照着第 3、4 节改代码，按第 7 节验收。

## 0. 环境与仓库

- 工程根：`D:\mod\1.20.1\forgeborneodyssey`
- Minecraft 1.20.1 + Forge 47.2+，Java 17
- 包名：`com.lwx.forgeborneodyssey`，主类 `com.lwx.forgeborneodyssey.core.ForgeborneOdyssey`（MOD_ID 定义在 `core/ForgeborneOdyssey.java`）
- 构建：在工程根执行 `gradlew.bat jar`，产物 `build/libs/forgeborneodyssey-0.1.19.jar`
- 产物必须这样发出去：`Copy-Item build\libs\forgeborneodyssey-0.1.19.jar D:\Aurabot\qq-chats\forgeborneodyssey-0.1.19.jar`，再把这一个文件发到 QQ
- 构建前先看 `EXIT`：编译失败时 `build/libs` 里的还是上一版旧包，直接发出去会被当成「没改」
- 相关目录：
  - `src/main/java/com/lwx/forgeborneodyssey/entities/` 实体（村民在这里）
  - `.../blocks/` 方块
  - `.../world/` 结构生成（`SettlementFeature.java`、`HouseGround.java`）
  - `.../core/registration/ModEntities.java`、`ModBlocks.java`、`ModItems.java`
  - `src/main/resources/assets/forgeborneodyssey/` 模型、贴图、语言
  - `src/main/resources/data/forgeborneodyssey/structures/*.nbt` 建筑模板
  - `docs/` 设计文档与 CHANGELOG

## 1. 目标

让村民像「过日子的人」：早上从自家门口出来，白天在自家工位做事，日中就歇，傍晚回屋，夜里躺席睡觉；走路上会停、会张望，不是匀速直线推着走。

一期**只做作息和进出家门**，不做社交、送礼、节日、小孩、村民之间对话。

## 2. 现状（读代码得到的事实，别重复实现）

`entities/XiaVillagerEntity.java`：

- 类声明 `public class XiaVillagerEntity extends PathfinderMob implements GeoEntity`
- `registerGoals()`：
  - `FloatGoal(0)`
  - `HomeGoal(1)`
  - `OpenDoorGoal(this, false)(2)`
  - `WaterAvoidingRandomStrollGoal(this, 0.55D)(2)`
  - `WorkAtStationGoal(3)`
  - `LookAtPlayerGoal(Player.class, 8.0F)(4)`
  - `RandomLookAroundGoal(5)`
- `defineSynchedData()` 里有 `DATA_VARIANT / DATA_WORKING / DATA_SLEEPING / DATA_DUCKING`
- `isWorkTime()` 现在就是 `this.level().isDay()`（0~12000 tick 全算工作）
- 家的字段：`private BlockPos homePos`，`getHomePos()` 会检查那格是不是 `ModBlocks.STRAW_MAT.get()`，不是就清空
- 岗位：`private BlockPos claimedStation`，`startStationWork(int ticks)`、`spawnWorkParticles()`
- NBT：`Variant`(int)、`WorkTicks`(int)、`Home`(long, `BlockPos.asLong()`)
- `HomeGoal`：白天只 `claimNearbyHome()`，夜里 `trySleep(home)`；cooldown 白天 200 / 夜里 60
- `WorkAtStationGoal`：`!isWorkTime()` 直接 `return false`；`workLeft = 120 + random.nextInt(120)`
- 走路速度 0.55D；已开 `ground.setCanOpenDoors(true)` / `setCanPassDoors(true)`

## 3. 要加的东西

### 3.1 新建 `entities/villager/DayPhase.java`

```java
public enum DayPhase {
    DAWN, MORNING, NOON, AFTERNOON, EVENING, NIGHT;
    public static DayPhase of(long dayTime) { ... }
}
```

映射（`dayTime` 已对 24000 取模）：

| 段 | 区间 |
|---|---|
| DAWN | 23000–24000 与 0–1000 |
| MORNING | 1000–5000 |
| NOON | 5000–7000 |
| AFTERNOON | 7000–11000 |
| EVENING | 11000–12500 |
| NIGHT | 12500–23000 |

### 3.2 `XiaVillagerEntity` 新增

- 字段：`@Nullable private BlockPos doorOutside;`
- `public DayPhase getPhase()`：`DayPhase.of(this.level().getDayTime())`，每 tick 现算，不存盘
- `public long getPhaseTicks()`：本段已经过了多少 tick，用于「起床先站一会儿」「到门口先停 2 秒」
- `@Nullable public BlockPos getDoorOutside()`：
  1. 缓存有效（那格可站、`level.getBlockState(pos).isAir()`）就直接返回
  2. 否则以 `getHomePos()` 为起点，向外找第一个空气格（先水平四个方向，再往上），找到后缓存
  3. `getHomePos()` 为空则返回 null
- `public boolean shouldBeAtWork()`：`MORNING` 或 `AFTERNOON`
- 把 `isWorkTime()` 的实现改成 `return shouldBeAtWork();`（其他 goal 全部复用这一个判断，不要另写一份时间判断）
- NBT：`saveAdditional` 写 `if (doorOutside != null) tag.putLong("DoorOut", doorOutside.asLong());`，`readAdditionalSaveData` 对称读回
- 起床抖动：`getPhaseTicks()` 用 `(this.getId() % 600)` 做偏移，避免全村同时起床

### 3.3 新建 `entities/ai/ScheduleGoal.java`（priority 1，排在 `HomeGoal` 前面）

```
canUse(): getHomePos() != null && 目标位置与当前位置水平距离 > 2
        目标位置 = shouldBeAtWork() ? claimedStation : (isNight() ? homePos : doorOutside)
start(): navigation.moveTo(目标.x + 0.5, 目标.y, 目标.z + 0.5, 0.6D)
       （夜里目标在屋内时，先用 doorOutside 作为中间点：连续两次 start() 走门口再进屋）
tick(): 到点(水平距离 < 1.5)就 stop()，并记 20~40 tick 的停顿
stop(): navigation.stop()
```

实现细节：

- 到门口后不要立刻进屋：进 `PhaseTicks < 40` 时 `canUse=false`
- `doorOutside == null` 时退回「席旁边一格」

### 3.4 改现有两个 goal 的开关

- `HomeGoal.canUse()` 改成只在 `EVENING || NIGHT` 生效（现在的 `!isWorkTime()` 会让它白天也跑）
- `WorkAtStationGoal` 不需要改（它读 `isWorkTime()`），但把 `canUse()` 里再加一条：`getPhase() != NOON`
- `WaterAvoidingRandomStrollGoal`：包一层自定义 `RestrictedStrollGoal`，构造时传 `home`、半径 12，只在 `MORNING || AFTERNOON` 生效

### 3.5 微观停顿（去傻气的关键，最后做）

- 独立 `PauseTracker`：每 `60 + random(60)` tick 触发一次「停 10~25 tick」，停的时候 `navigation.stop()`、`getLookControl().setLookAt(...)` 朝随机方向
- 被打断（被撞、被雨淋、玩家右键）先 `stop()` 再响应
- 别写进 goal 里和寻路抢控制权，用 `tick()` 里的计时器统一管

## 4. 不要做的事

- 不要新建第二套时间判断（`level().isDay()` 之外还写 `getDayTime()` 判断），一律走 `getPhase()`
- 不要给村民加 `trySleep` 之外的自定义睡眠逻辑，现有 `DATA_SLEEPING` / `duck` 动画沿用
- 不要在生成阶段（`SettlementFeature`）给村民硬塞 `doorOutside`，运行时算，避免结构和实体不同步
- 不要改 `HomeGoal` 的 NBT 键名，`Home` 已经在存档里

## 5. 编码约定（这个工程一直这么写）

- 类名 PascalCase，字段 camelCase，常量 UPPER_SNAKE
- 中文注释，写「为什么」不写「是什么」；对照原版写的地方注明「照着原版 XxxGoal」
- 注册走 `ModEntities` / `ModBlocks` / `ModItems` 里的 `DeferredRegister`，不要手动 `new` 注册
- 新增资源文件后必须在 `assets/forgeborneodyssey/lang/zh_cn.json` 和 `en_us.json` 各补一条
- 改完代码先 `gradlew.bat jar`，`EXIT=0` 才算过；有 `error:` 先修再谈发版

## 6. 落地顺序（每步单独出一版包，让他验一轮再往下）

1. `DayPhase` + `getPhase()` + 把 `isWorkTime()` 接上（只改判断，不动 goal）
2. `doorOutside` + NBT + `ScheduleGoal`
3. 三个 goal 的开关收窄
4. 微观停顿

## 7. 验收点（进游戏照着看）

1. 游戏时间 1000 之前，村民都在自家门口附近，不会散在村子中间
2. 上午/下午各自在自己工作站附近来回，但不出聚落；速度有快有慢，不是匀速直线
3. 日中没有人在干活，都在屋里或屋边阴影处
4. 12500 之后全部回到席上，不再走动
5. 盯住一个村民一分钟：至少停两三次，停顿里有抬头张望
6. 拆掉一个村民家的席，他不再往那格走，改成在附近 8 格内游荡，不卡死不动

## 8. 已知坑

- `StructureTemplate#palettes` 是私有字段，取模板方块要用 `palette.blocks()`（返回 `List`，不是 Map）
- `BlockSetType` 是 final record，想给门换音效只能客户端 `PlaySoundEvent` 拦声音
- 生成类方块别用 `palette.blocks().values()`
- 发 jar 前 `Copy-Item` 到 `D:\Aurabot\qq-chats`，否则发送端会拒（不在允许目录）
