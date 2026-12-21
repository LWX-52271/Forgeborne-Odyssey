# 夏都离线开发与验收

## 0.1.19 正式阶段 final119

- 先用 `tools/dev/xia/xia.ps1 --stage final119 --summary`。已有正式包需要复核时用 `--verify-existing`。不要对已存在的成品运行发布命令。
- [阶段配置](../tools/dev/xia/profiles/final119.json) 固定 repair5。保留 repair4 用于复查 87 个模型的边界标记。[final119.py](../tools/dev/xia/final119.py) 校验两个基线哈希，复用原有全量检查。源码或基线变化时先定位原因，后续维护另建阶段。
- 历史同名包已占用 build/libs 根目录。正式版通过发布步骤生成的 isolated.gradle 定向到 build/libs/final119，离线执行 reobfJar。不要手动用默认输出覆盖旧包。新环境缺少成品时，先恢复两份基线和对应源码，完成 `--full` 并审图，才用同一阶段 `--release` 一次。
- 正式包须与 repair5 的条目清单一致，仅允许 mods.toml 和 MANIFEST.MF 的版本及时间变化。重新导出两份蓝图，复核区划、门、保护与资源。报告及对照均见[验收记录](XIA_CAPITAL_ACCEPTANCE.md)。
- 工具职责分为 build.py 编译和导出、incremental.py 与 receipts.py 校验缓存、validate.py 和 regression.py 全城回归、check_grid.py 区划、gate_check.py 和 gate_pose.py 门组、support_check.py 承托、cull_faces.py 面剔除、view_cache.py 与 xia_render 渲染、verify_jar.py 复验。阶段配置与早期生成脚本留作历史，不批量重跑。维护工具可用同一 Python 环境执行 `python -B tools/dev/xia/test_pipeline.py`。

## 连续开发的最短路径

在项目根目录执行 `tools/dev/xia/xia.ps1 --stage 阶段名`，阶段名对应 tools/dev/xia/profiles 的 JSON。先用 [源码索引](XIA_SOURCE_INDEX.md) 找目标，再按下表选一个模式。各模式互斥。

| 追加参数 | 运行范围 | 适合使用时机 |
|---|---|---|
| `--summary` | 只读最近一次报告，含耗时、双种子差异、缓存和建议近景 | 接续时核对 |
| `--diagnose` | 只读同一次结果，失败时给出相关日志路径和短摘 | 从第一处错误入手 |
| `--quick` | 双种子，可复用已通过的蓝图专项和分区模拟，不渲染机位 | 逻辑或局部改动 |
| `--check` | 双种子全部专项，不渲染机位 | 强制重查 |
| `--preview-changed` | 增量检查加可能受影响的机位 | 局部修正后 |
| `--incremental` | 增量检查加全部机位 | 联动影响较广时 |
| 默认或 `--full` | 全部专项和完整对照，保留摘要一致的导出与图片 | 正式审图 |
| `--release` | 重做全专项、复核完整预览输入、一次打包和验包 | 仅新版本且已获发布授权 |
| `--verify-existing` | 全专项、完整对照、核对现有 JAR 和包内蓝图，不打包 | 已有成品 |

三种快速模式不生成发行凭据。先看总览和推荐近景，再按风险补看门窗、梁檐、接缝、通道和陈设。修正后重跑。最后只对新成品跑一次发布。已有包一律验包。连续开发时沿用已确认的方案，等待任务完成后查一次结果，异常按摘要定位，按阶段报告新增发现。离线验收不代表实机通过。

### 路径与缓存

- 默认输出根为 `tools/dev/out/xia_capital/pipeline/`。新阶段完整预览、发布使用其下的阶段名。三种快速模式、已有成功发行或验包记录的阶段复核、显式 `--isolated` 均写入 `_runs/模式/阶段名/`。其中完整预览为 preview，局部为 preview_changed，验包为 verify。不要把 `--isolated` 和发布一起用。
- `--summary` 和 `--diagnose` 打印实际报告路径。失败返回 1，无报告返回 2，成功返回 0。通过 `_runs/latest/` 找最近一次结束的任务，首次使用回退到原报告。开始前和结束后都以实际阶段及模式为准，不依据残留图片或旧 error.log 判断。不要并发运行同一阶段。
- 源码、导出器、JDK、类文件、JAR、种子和蓝图按摘要校验。专项缓存绑定双端导出摘要与指标、种子、阶段配置、检查代码和 Python/NumPy 版本。分区缓存另核验编译产物、分区 JSON、Java 测试和地图摘要。默认、全检、发布、验包都重新执行专项，不读取快速专项结论。注册和模型检查每次执行。
- 机位图片跨阶段共享，键包含裁剪蓝图、资源或基线包、客户端、渲染脚本、相机默认值和单机位配置。摘要不符或文件缺失时只重画失效机位。首轮可按原完整键和全部文件摘要导入同阶段旧预览，旧缓存保留。拼接后的 manifest 标有 assembled，耗时看 report.json。
- 局部模式按两种子差异格、透视或正交视锥和两格余量选择，延续种子 42 渲染。无蓝图及资源差异时跳过建筑图片。资源变化、单种子超过 32768 格、裁剪外变更或无命中均回退全部机位。间接光影和相机覆盖盲区仍须人工复核，必要时扩展取景。建议近景只排序，不会取消验收。
- 缓存或脚本首次更新可能需要重算。保留既有工具、基线、离线环境和未跟踪文件。不要靠删除基线或扩大允许差异来修复检查。正式验收记录及项目历史独立保存。

### 工具自检

使用与 xia.ps1 相同的 Python 环境。在项目根目录运行 `python -B -m unittest discover -s tools/dev/xia -p "test_*.py"`。另用 `python -B tools/dev/xia/smoke_views.py` 做小范围真实离线渲染测试，需要现有 gatecheck1/after.bin 和原版资源。两者均不启动游戏或 Gradle。完整复核可用 `tools/dev/xia/xia.ps1 --stage gatecheck1 --verify-existing --isolated`。详见 [项目索引](PROJECT_INDEX.md)。

## 原有入口与历史阶段说明

在项目根目录使用 PowerShell。日常开发只需记住一个入口。省略 `--baseline` 时读取阶段配置。

~~~powershell
.\tools\dev\xia\xia.ps1 --stage temple1 --check
.\tools\dev\xia\xia.ps1 --stage temple1 --baseline rear1
.\tools\dev\xia\xia.ps1 --stage temple1 --release
~~~

第一行适合频繁修改，第二行运行全部离线检查和渲染。先查看总览和重点原图，再运行第三行。阶段尚无改动时不能发布。首次从已有版本接续，可用下列命令核验基线与当前代码是否一致。

~~~powershell
.\tools\dev\xia\xia.ps1 --stage rear1 --verify-existing
~~~

## 结果怎么读

每个阶段单独写入 `tools/dev/out/xia_capital/pipeline/<stage>/`。正常只读控制台摘要。以本次退出码和 `report.json` 中的 `ok`、`mode` 为准。失败时历史图片可能仍在。

| 文件 | 用途 |
|---|---|
| `overview.jpg` | 首轮检查用的本版缩略图，重点看门窗、梁柱、檐角、陈设和行走空间 |
| `compare.html` | 左旧右新，同机位对照，点击查看完整 PNG。离线打开，保留旁边的 before、after 文件夹 |
| `report.json` | 每种子指标、差异格数、耗时，验包后还有发行包路径和摘要 |
| `error.log`、各步骤日志 | 失败时查看最后几行和对应源码。处理根因，复跑同一命令 |

基础检查含种子 42、2026，每次逐格按完整方块状态比较，调色板重排不计为变更。QA 必须通过且悬空、缺屋面列、未设置格数为零。另查床位、登记屋面、门、核心、一号院、宫墙巡道、王寝、灯火支撑、草席配对和新增构件。二号宗庙配置另检查两道门、中轴踏道、两庑通路、前廊柱网、祭台、六坑供物与灯座和 16 领双格草席。四号院配置还检查三处门洞、踏道与席间通路、前廊柱础、23 领双格草席、灯座、礼器、备餐灶位与井架。贵族区另查四宅门轴、脊帽承托、柱廊、53 领双格席、礼器、池岸、三轩与两个核心。西街三署另查院门、正堂、脊帽、仓梯和运粮横路、文书两厢、料棚通道、井架、礼器架及 29 领双格席。

预览读取种子 42 的裁剪蓝图。旧图从基线 JAR 读取资源，新图从工作区读取资源。渲染器沿用 fast 档、原机位尺寸。只放行已有的聚落核心和北向风箱副块无几何体提示，其他缺失或警告终止流程。缩略图仅帮助筛选需要仔细看的部位，不降原图分辨率。实机光照、碰撞、入住与寻路由用户测试。

发布前核对上次成功预览的源码、基线、配置、资源和图片签名。项目版本来自 `gradle.properties`，输出为 `build/libs/forgeborneodyssey-<mod_version>-<stage>.jar`。使用离线 Gradle `reobfJar`，不覆盖同名包。验包检查 ZIP 完整性、受保护的类、资源变化清单、模型和语言，并用包内类重新导出两个种子的蓝图，与源码结果逐字节核对。失败的 JAR 不应作为后续基线。

## 源码与工具索引

Java 路径前缀为 `src/main/java/com/lwx/forgeborneodyssey/`，下表中的世界生成类位于 `world/xia/`。

| 改动目标 | 优先查阅 |
|---|---|
| 全局顺序、地面、外城后写覆盖 | XiaCapitalPlanner、XiaTerrain、OuterCityBuilder |
| 二号宗庙、祭祀坑、四号院 | AncestralTemple、BanquetCourt 与 PalaceBuilder 的 buildNo2、ritualPit、buildNo4 |
| 外城贵族四宅、官署、西市与东园 | OuterCityBuilder.build 调用 XiaOuterCivic，四宅细节在 NobleHouse，官署细节在 OfficialCourt。勿改 OuterCityBuilder 内未调用的旧同名方法 |
| 一号宫殿、内庭、宫城、王寝 | AudienceHall、AudienceCourt、PalacePerimeter、RearResidence |
| 四坊 | XiaOuterCraft、PotteryCourt、BronzeCourt、StoneCourt、TextileCourt、CraftFrame |
| 里居、农田与北郊 | XiaOuterHomes、OuterCityBuilder 原布局，XiaCapitalPlanner 中 HomeRow、HomeCourt、HomeWest、FarmCourt、NorthRites、CityLanes 依次收尾，OuterRenewal 处理民居，CityPlan 处理全城交通和新增棚场 |
| 墙柱、屋顶、状态、离线检查 | XiaArchKit、XiaRoofBuilder、blueprint/XiaKeys、XiaBlueprintQA |
| 方块注册、碰撞、实机状态解析 | core/registration/ModBlocks、blocks/DirectionalShapeBlock、world/XiaCapitalPiece |
| 核心、床位和住户 | XiaCapitalPopulation、blocks/SettlementCoreBlockEntity、blocks/StrawMatBlock |
| 模型、贴图、语言 | src/main/resources/assets/forgeborneodyssey/ |

新阶段从交接指定的最新验包阶段复制 `tools/dev/xia/profiles/<stage>.json` 为新文件，文件名即阶段名。设置上一版 `baseline`，按施工图确定 `boxes`（闭区间 x0,y0,z0,x1,y1,z1）和 `crop`（闭区间 x0,z0,x1,z1）。`views` 指向 tools/dev 下的相机 JSON，`labels` 顺序与相机一致。保留 temple=true、banquet=true、noble=true、official=true 和历次保护项。把上一阶段新建且本次不修改的建筑类加入 protected，另设目标机位。新方向构件在 `blocks` 列出 ID，额外资源在 `extra_resources` 写完整包内路径。登记屋面或床位等确需变化时，按设计更新 `expected` 并记录原因。不要仅为通过测试放宽边界。

入口为 `pipeline.py`。编译与导出在 `build.py`，矩形范围和裁剪在 `compare.py`，验收在 `validate.py`、`regression.py` 和 `../xia_hall_check.py`，渲染、对照页、包校验分别在 `render.py`、`preview.py`、`verify_jar.py`。失败路径测试需使用装有 NumPy 的解释器。本机可运行 `& "$HOME/.codex/tools/markitdown-env/Scripts/python.exe" -B -X utf8 tools/dev/xia/test_pipeline.py`。

## 全城复核

从 pottery1 起逐坐标比较席脚、门下半部和核心。lanes1 还核对五条主街中线两格净高、门上半部、席头位置与朝向。matBeds 只计席脚，配对详情查 routes-42.log 和 routes-2026.log。已知七处单席列在[验收记录](XIA_CAPITAL_ACCEPTANCE.md)。保留全城与各阶段专项约束。

村庄核心与聚落核心共用空模型。render.py 在处理村庄核心的空几何提示前核对蓝图数量、方块状态指向与模型内容，源资源和基线包分别核对。lanes1 检查核心坐标由继承的 farm1 专项执行。

里居和路网版本用 dwellings1、cityplan1，布局阶段增加八个独立屋面，总数 93。离线图用带 NumPy 的 Python 执行 `tools/dev/xia/city_atlas.py`，从 lanes1 和 cityplan1 验包缓存读取种子 42，生成 cityplan1/atlas.html。迁移时保留两阶段相机图和相邻文件夹结构，民居近景从 dwellings1 取图。后续无关阶段将 CityPlan 加入 protected。

## 自然生成复核

worldgen1、terrain1、landscape1、worldcheck1 均相对 cityfinal1，前三阶段未单独发布。使用 `tools/dev/xia/xia.ps1 --stage worldcheck1 --verify-existing` 复核成品。保留 tools/dev/xia 中的 CapitalCheck.java、CapitalReview.java、check_grid.py、阶段配置、pipeline.py 接入和 tools/dev/xia_worldcheck1_views.json。用 JDK 17 的 `java -Dfile.encoding=UTF-8 -cp build/libs/forgeborneodyssey-0.1.19-worldcheck1.jar tools/dev/xia/CapitalReview.java tools/dev/out/xia_capital/pipeline/worldcheck1` 重建剖面对照页。

分区和坡度算法在 world/xia/CapitalGrid。XiaDistrictPlacement 与中心 structure_set 的 spacing、separation、salt 必须同步。两个结构共用 XiaCapitalStructure，生物群系按同一城心校验。XiaCapitalPiece 读取当前列的地面高度并写入本区块。修改注册、地形或分区后另做离线 compileJava，预览导出器只编译 world/xia 下的纯 Java。新阶段沿用网格测试时在 pipeline.py 纳入新阶段名，并按新基线复核资源差异。覆盖模拟不运行 Forge 世界生成，不验证真实高度图、流体、群系、存档或性能。

## 细部整改复核

refine1 以 worldcheck1 为基线。保留 tools/dev/xia/refine_check.py、refine_models.py、profiles/refine1.json、tools/dev/xia_refine1_views.json 和 pipeline.py 中的专项入口。refine_check 逐格检查差异类型和施工位置，另查桥栏与水道、三格门、北侧上段台阶、厢房路、主殿灯位和农田。regression 的 tall 选项仅在三格门位置把第三格空气校验改为上扇校验，旧阶段继续查空气。refine_models 对照本机原版 block/block 展示参数，检查改动模型中有体积交叠且同朝向共面的轴对齐面、火焰、门扇组合和檐角。保留 check_grid 的分区、坡度与包内重映射核验。

源码中 CapitalFinishes.build 在 CityDetails.joints 之前执行，lighting 在 HouseLighting.install 之后执行。WoodenDoubleDoorBlock.Crown 由板门生成，不单独注册物品。XiaCapitalPiece 依据蓝图相邻格分配门轴，静态预览只展示关闭状态。resource 与 class 的手动核对以本轮目标路径为限，旧失败日志可能保留，按 report.json 和进程退出码判断。

## 本机环境与缓存

- JDK 17、Gradle wrapper 与已缓存的 Forge 依赖。需要与阶段匹配的基线 JAR，不能用本次源码冒充。离线渲染需要可用的 OpenGL 3.3、Minecraft 1.20.1 client.jar，可通过 `XIA_MC_CLIENT_JAR` 指定。
- Python 3.11+，需要 NumPy、Pillow、ModernGL、glcontext。启动脚本依次使用 `XIA_PYTHON`、工具目录下的 .venv、本机已有的 markitdown-env、py。现有 Python 3.14 使用输出目录下的 py314 原生扩展。未改系统 Python、代理或 Codex 模型设置。其他电脑可自备装有这些依赖的环境并设置 `XIA_PYTHON`。
- `pipeline/_cache` 按源码、导出程序、JAR 和种子复用编译与导出，蓝图复用前核验摘要。预览另核对摄像机、资源、渲染器和图片。输入或图片变化时重算。不要同时运行同一阶段的两个任务。旧脚本、基线、存档和生成包不会作为缓存清理。
- 开发脚本、检查器和配置按 [tools/.gitignore](../tools/.gitignore) 纳入 Git。迁移时另存基线 JAR、历史蓝图和对照页，依赖环境按需重建。完整旧记录见 [建设历史](XIA_CAPITAL_HISTORY.md)。

## gatecheck1 复核

vegetation1、gate1、gate2 均为阶段快照，最终源码用 `tools/dev/xia/xia.ps1 --stage gatecheck1 --verify-existing` 对 refine1。不要用最终源码覆盖早期预览。保留 ProtectionCheck.java、GateCheck.java、gate_check.py、gate_pose.py、gate_resources.py、xia_gate_all_views.json 和各阶段配置。gate_resources.py 生成 Geo 几何、纹理和静态切片，验包只读，无需重新生成。gate_check 先核实每个新部件和开启侧空间，再按旧状态投影运行通路专项，实际新蓝图仍独立对照验包。门动画由 XiaGateRenderer 按服务端时间计算，swing.png 是根据 Geo 顶点计算的俯视图。protection.png 为固定平地区域及西路的保护和区块缓冲，无法证明特定世界的树来源。
