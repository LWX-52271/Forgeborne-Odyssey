# Forgeborne Odyssey 代码入口

Minecraft 1.20.1 Forge，Java 17。按任务查本表，只打开目标入口、调用者和必要依赖。版本、发行结果和未决问题以对应交接为准。

| 要找的内容 | 从这里开始 |
|---|---|
| 0.1.19 夏都收尾 | [执行计划](XIA_CAPITAL_CLOSEOUT_PLAN.md) · [验收与维护](XIA_CAPITAL_ACCEPTANCE.md) · [正式阶段工具](XIA_PIPELINE.md) |
| 夏都建筑与验收 | [当前交接](XIA_CAPITAL_HANDOFF.md) → [源码定位](XIA_SOURCE_INDEX.md) → 按需查 [工具](XIA_PIPELINE.md)、[最新验收](XIA_CAPITAL_ACCEPTANCE.md) |
| 版本边界与规划 | [路线图](ROADMAP.md)、[版本计划](VERSION_PLAN.md)、[文明科技计划](TECH_CIVILIZATION_PLAN.md)。计划不代表已实现 |
| 构建、依赖、映射、版本 | [build.gradle](../build.gradle)、[gradle.properties](../gradle.properties) |
| 模组入口、注册、创造栏 | [ForgeborneOdyssey](../src/main/java/com/lwx/forgeborneodyssey/core/ForgeborneOdyssey.java) 和 [registration](../src/main/java/com/lwx/forgeborneodyssey/core/registration) 下的 ModBlocks、ModItems、ModCreativeTabs、ModEntities、ModStructures 等 |
| 方块交互、物品、方块实体 | [blocks](../src/main/java/com/lwx/forgeborneodyssey/blocks)、[items](../src/main/java/com/lwx/forgeborneodyssey/items)，再用注册 ID 查资源和标签 |
| 客户端渲染与网络 | [ClientEventHandler](../src/main/java/com/lwx/forgeborneodyssey/client/ClientEventHandler.java)、[ModMessages](../src/main/java/com/lwx/forgeborneodyssey/network/ModMessages.java) |
| 生物行为与工作 | [XiaVillagerEntity](../src/main/java/com/lwx/forgeborneodyssey/entities/XiaVillagerEntity.java)、[work](../src/main/java/com/lwx/forgeborneodyssey/entities/work) |
| 配方与菜单 | [recipe](../src/main/java/com/lwx/forgeborneodyssey/recipe)、[menu](../src/main/java/com/lwx/forgeborneodyssey/menu)，注册看 ModRecipes、ModMenuTypes |
| 世界生成与地质 | [world](../src/main/java/com/lwx/forgeborneodyssey/world)、[geology](../src/main/java/com/lwx/forgeborneodyssey/geology)、[世界生成数据](../src/main/resources/data/forgeborneodyssey/worldgen) |
| 玩家结构放置与解锁 | [world/structure](../src/main/java/com/lwx/forgeborneodyssey/world/structure) 中的 StructurePlacement、StructureUnlocks，与自然生成分开 |
| 客户端资源及数据 | [assets](../src/main/resources/assets/forgeborneodyssey)、[data](../src/main/resources/data)、[Mixin 配置](../src/main/resources/forgeborneodyssey.mixins.json) |

定位时先缩小目录，再用 `rg -n "注册名或方法名" 目标目录`。同名类先查注册与实际调用，避免只凭文件名推断。索引只维护入口，历史与测试数字留在交接和验收。
