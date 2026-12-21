# 夏都源码定位

接续先看 [当前交接](XIA_CAPITAL_HANDOFF.md)。下表路径相对 [Java 根目录](../src/main/java/com/lwx/forgeborneodyssey)，建筑包为 [world/xia](../src/main/java/com/lwx/forgeborneodyssey/world/xia)。按任务选行即可。

| 任务 | 入口与核对顺序 |
|---|---|
| 总体布局、生成覆盖顺序 | `world/xia/XiaCapitalPlanner.buildBlueprint` → XiaCapitalLayout → 对应 Builder → 收尾方法。后写入可能替换早期陈设 |
| 九区、选址和地形 | `world/XiaCapitalStructure.findGenerationPoint`、XiaDistrictPlacement、`world/xia/CapitalGrid`、XiaTerrain、`world/XiaCapitalPiece.postProcess` 与 blend。核对 [structure 与 structure_set](../src/main/resources/data/forgeborneodyssey/worldgen) |
| 自然树与夏村冲突 | `mixin/XiaTreeMixin` → `world/xia/CapitalProtection`；另查 `world/CapitalGuard.overlapsCapital`、XiaVillagePiece.placeTree。蓝图检查不能替代真实植被生成 |
| 地层与结构侵入 | world/CapitalGuard、mixin/XiaSurfaceMixin、XiaStructureMixin、geology/GeoStrataReplacer。普通特征与直接写区块的地层分别核查 |
| 最终修复与验收 | GateLayout.install → CapitalRepairs.apply → XiaBlueprintQA.run → XiaCapitalPopulation.placeCores。承托见 tools/dev/xia/support_check.py，边界面见 cull_faces.py、blocks/DirectionalShapeBlock.solidCube |
| 宫殿、围墙、庭院 | 宫城从 PalaceBuilder 进入，查 AudienceCourt、PalacePerimeter、AncestralTemple、BanquetCourt、NobleHouse |
| 市场、园林、作坊 | OuterCityBuilder → WestMarket、EastGarden、OfficialCourt、PotteryCourt、BronzeCourt、StoneCourt、TextileCourt；共用构件看 CraftFrame |
| 民居、农田、道路、祭祀 | XiaOuterHomes.buildFarmland、HomeRow、HomeCourt、HomeWest、FarmCourt、CityLanes、CityPlan、NorthRites、OuterRenewal |
| 柱础、门窗、屋面与材质 | XiaArchKit、XiaOuterKit、XiaRoofBuilder、CityDetails.joints；`blueprint/XiaKeys`、XiaBlueprint、XiaDir，配合 ModBlocks 和 assets |
| 灯、路桥、床与聚落核心 | CapitalFinishes.build、HouseLighting.install、CapitalFinishes.lighting、CityDetails.pairMats、XiaCapitalPopulation.placeCores |
| 大门生成与开合 | GateLayout.install → `blocks/XiaGateBlock`、XiaGateWing、XiaGateEntity、XiaGateItem、GateRemovalQueue → `client/render/XiaGateRenderer`。旧门另查 WoodenDoubleDoorBlock.Crown |
| 村民与通行 | `entities/XiaVillagerEntity`、`entities/work/VillagerWorkGoal`、VillagerLedger、[木门标签](../src/main/resources/data/minecraft/tags/blocks/wooden_doors.json) |
| 蓝图与检查 | XiaBlueprintQA、[离线导出器](../tools/dev/xia_dump/XiaDumpMain.java)、[工具目录](../tools/dev/xia)。门、分区和植被专项分别看 gate_check.py、GateCheck.java、CapitalCheck.java、ProtectionCheck.java |
| 增量与渲染 | pipeline.py 调度，build.py 编译与导出，incremental.py 选择检查和机位，view_cache.py 复用图片，render.py 运行原渲染器，brief.py 提取摘要 |

检查当前状态用 `tools/dev/xia/xia.ps1 --stage final119 --summary`。开发阶段名按实际配置替换。完整命令、失效条件与测试见 [流水线说明](XIA_PIPELINE.md)。
