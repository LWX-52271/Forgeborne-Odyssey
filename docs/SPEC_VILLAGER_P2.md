# 村民系统 P2 开发规格

> 给下一个会话来对着做。现状代码在 `entities/XiaVillagerEntity.java`（1387 行左右）、`blocks/SettlementCoreBlockEntity.java`、`world/SettlementFeature.java`。

## 0. 现状（已落地，别重做）
- 变体：`XiaVillagerVariant`（VILLAGER / WOMAN / ELDER / POTTER / WARRIOR / CHIEF / CHILD），Geo 模型 + 各自贴图。
- 作息：`Phase.of(dayTime)` 六段，DAWN ≥23000 或 <1000 / MORNING <5000 / NOON <7000 / AFTERNOON <11000 / EVENING <12500 / NIGHT 其余。上午下午干活，中午回屋，傍晚收工，夜里睡。
- 目标优先级：3 = `HomeGoal`，4 = `WorkAtStationGoal`，5 = `HomeBoundedStrollGoal`（半径 12，只在 MORNING/AFTERNOON）。
- 认领：生成时 `SettlementCoreBlockEntity.place()` 直接 `setHomePos(席子)`；`claimNearbyHome()` 8 格挑空席，`claimAnyHome(20)` 兜底挤一领。
- 回家：`HomeGoal` 的 STAGE_DOOR 直接走 `standNear(home)`，不再靠草席 FACING 推「门口那一格」。
- 睡觉：`trySleep()` 只切 `sleep` 动画，绝不用 `Pose.SLEEPING`（原版渲染器会按床朝向纠正，模型躺成直角）。
- 不踩：草席、草编篮、细木柱都 `isPathfindable == false`。

## 1. 老存档补认家（必做，改动最小）
**问题**：早先版本的村民没有 `Home` NBT，加载后若站得离席子超过 8 格就永远认不到，整夜在外。
**做法**：
1. `claimNearbyHome()` 半径 8 → 16；新增重载 `claimNearbyHome(int radius)`。
2. `HomeGoal.canUse()` 里把认领从「只在 EVENING/NIGHT」放宽：进 `MORNING` 段也试一次（`cooldown` 仍是 60）。
3. 认领成功后写一条 `LOGGER.debug`，方便排查。
**验收**：老存档进游戏过一夜，街上没人；`data get entity` 看每个村民都有 `Home`。

## 2. 多人共屋排期（中等）
**现状**：一屋一席一人，席子由模板自带，`SettlementCoreBlockEntity` 按席生成人。
**做法**：
1. 席子多于村民时，同一屋的席按顺时针挑最靠门的先给；`claimAnyHome` 已允许共用，这里只是让人数配平。
2. `HomeBoundedStrollGoal` 的 `RADIUS` 从 12 收到 10，减少多户互相串门。
3. 两个村民共席时 `snapToBed` 按实体的 `getId() % 2` 决定躺在席子偏左/偏右 0.25 格，避免完全重叠。
**验收**：摆 3 张席、2 个村民，夜里两个都躺下且不穿模；摆 2 张席、3 个村民，第三个会去挤，不会在外面晃。

## 3. 白天见人抬头（简单，纯表现）
**做法**：`LookAtPlayerGoal` 已有，加一条：进入该 goal 时记 `ackTicks = 10`，这 10 tick 内 `WorkAtStationGoal` 把 `act` 动画暂停（不打断工作进度，只是不当着他的面一直捶），10 tick 后继续。
**验收**：玩家走到正在舂米的村民面前，他会停半秒看你，再继续。

## 4. 夜里遇敌躲屋（较大，注意别写崩）
**做法**：
1. 新增 `FleeHomeGoal`（优先级 2）：`canUse()` 条件为 `Phase == NIGHT` 且 12 格内存在 `Monster` 且自己不在 `isAsleep()`。
2. 目标格 = `standNear(getHomePos())`，速度 0.75；到家后 `trySleep()`，`canContinueToUse()` 只要还有怪且没睡着就继续。
3. 战士变体不躲：`XiaVillagerVariant.WARRIOR` 直接 return false（他有 `isArmed()`）。
**验收**：夜里刷一只僵尸进屋，普通村民跑回席子躺下，战士抄起家伙迎上去。

## 纪律
- 改完先 `gradlew jar` 看 EXIT=0 再发给主人；jar 要 `Copy-Item` 到 `D:\Aurabot\qq-chats` 才能发。
- 报告只说改动点和验收点，别自夸、别重复发同一份包。
- 世界生成的 bug 先查 `world/HouseGround.java` 的高度表，再查模板。
