# 夏都 0.1.19 · 正式验收与维护

2026-12-21 · [正式 JAR](../build/libs/final119/forgeborneodyssey-0.1.19.jar) · [完整报告](../tools/dev/out/xia_capital/pipeline/final119/report.json) · [总览](../tools/dev/out/xia_capital/pipeline/final119/overview.jpg) · [29 组对照](../tools/dev/out/xia_capital/pipeline/final119/compare.html) · [收尾计划](XIA_CAPITAL_CLOSEOUT_PLAN.md)

**正式包位于 build/libs/final119 子目录。** 7,738,917 字节，SHA-256 `4e9b7cd55da01d5dc6f7f95587aff29dbb752da14407681d96005500da1e5618`。根目录同名旧包以 68008bd1 开头，保留作历史。不要同时安装多个版本。用户已明确确认 [repair5](../build/libs/forgeborneodyssey-0.1.19-repair5.jar) 实测通过，并授权按其收尾。用户实测的具体种子、设备、依赖小版本、逐项操作与性能采样未提供。以下 42 和 2026 均为离线检查种子。

## 玩家更新说明和旧档

夏都修葺涵盖宫殿、官署与居住区、作坊、市集、园林、祭祀墓葬、道路、池桥与农渠。调整柱础和梁檐、屋顶转角、灯具与器物落地，修复田垄、油脂火把、草席和门槛的承托问题，加入双开木门，改善建筑贴面剔除。加强城区及西路的矿物、地层、植被、岩浆和其他结构生成保护。

升级前备份存档。原有城区不会自动重建或找回已掉落、被覆盖的方块。完整新布局须在新生成夏都查看。与 repair5 相比未改变注册、存档字段、方块状态、玩法或资源。客户端和服务端请统一版本。正式版未对外发布。

## S0、S1、S7 · 基线、技术验收与构建

[基线清单](../tools/dev/out/xia_capital/closeout119/baseline.json) 记录工作文件摘要、索引摘要及 44 个历史包。repair5 为 7,738,928 字节，SHA-256 `7686b9b771c231f60ab9a10676591735b8d506d041da3a92a1def4d87b5d8185`。本轮只改离线工具和文档，游戏源码和资源均未变。保留旧包，借助独立 Gradle 输出目录完成一次正式构建。

| 种子 | 蓝图与状态分布 | 非空气格 | 承托检查格 | SHA-256 |
|---|---|---:|---:|---|
| 42 | [蓝图](../tools/dev/out/xia_capital/pipeline/_cache/4e9b7cd55da01d5dc6f7f95587aff29dbb752da14407681d96005500da1e5618-v2-3b4893639f7fc1da-42/city.bin) · [状态](../tools/dev/out/xia_capital/closeout119/states-42.json) | 3,343,251 | 70,586 | `809f22fed1264ff8b56ba8703a370ef480c1bda0a06cf503b96883d16e2a4a2c` |
| 2026 | [蓝图](../tools/dev/out/xia_capital/pipeline/_cache/4e9b7cd55da01d5dc6f7f95587aff29dbb752da14407681d96005500da1e5618-v2-4b42432431e68b60-2026/city.bin) · [状态](../tools/dev/out/xia_capital/closeout119/states-2026.json) | 3,341,836 | 69,246 | `31235cc95ddea86d21f51d15a6743143fceb879b1111558bc3f9b479bf043295` |

- 两种子相对 repair5 均零变化。每份 571 × 57 × 571，351 个调色板项含两个保留项，未设格为零。93 个屋面、56,369 格屋面方块、355 对草席、12 个核心、1,918 格田垄。47 组双开门和 7 扇草门。通道、器物、承托、祭坑、农田和桥梁等既有规则通过，越界、悬空均为零。
- [九区](../tools/dev/out/xia_capital/pipeline/final119/grid-package.log) 主区与八外围区覆盖测试按双轴 763 格、70 个正负锚点验证，打乱顺序后合成地形最大阶差 2。[保护图](../tools/dev/out/xia_capital/pipeline/final119/protection.png) 对应城区和西路，额外保护相邻特征写入。[门组测试](../tools/dev/out/xia_capital/pipeline/final119/gate-package.log) 24,576 例，含跨区块 4,096 例、反向切换 15 例。[门扇范围](../tools/dev/out/xia_capital/pipeline/final119/swing.png)。
- 29 组前后图片逐对一致，与已审阅的 repair5 总览及近景相同。核查主殿、灯柱、台阶、檐角、门窗、井沿。离线画面不模拟实机光照、动态剔除、流体更新和实际寻路。
- Java 17.0.12、Gradle 8.1.1、ForgeGradle 6 系列、Minecraft 1.20.1、Forge 47.2.0、GeckoLib 4.8.4。离线 reobfJar 成功。成品无重复条目，CRC 通过，与 repair5 逐条目比对只变 mods.toml 和 MANIFEST.MF 的版本与构建时间。Mixin、映射、内嵌依赖、类、数据和资源一致。成品重新导出双蓝图与源码一致。未启动客户端、服务端或 Forge 游戏测试。

## S2、S3 · 源码与性能审查

- XiaCapitalPlanner 在各区布局完成后依次处理西路、细节、连接、照明、席位、GateLayout、CapitalRepairs、QA 和不可见核心。桥头、门槛、陈设与花草的后写入有顺序依赖。保留旧门、状态、NBT 和注册。XiaCapitalPiece 取当前包围盒交集，缓存调色板解析，非法状态记录错误并保留原格。结构避让与地层写入边界见[源码索引](XIA_SOURCE_INDEX.md)。
- 蓝图按布局种子同步构建，最多保留两份，单份 short 数组 37,168,674 字节。跨世界可能复用同种子蓝图，不持有世界对象。首次构建和超过两个种子时的淘汰重建是主要风险。每个种子在 repair5、正式包各一次独立 JVM 导出，42 用时 7.878 / 7.115 秒，2026 用时 7.997 / 8.212 秒。仅计构建，不含落盘。样本少且负载波动，不据此推断加速。
- [隔离计数](../tools/dev/out/xia_capital/closeout119/measure.txt) 使用输出目录的 XiaBlueprint 副本，按 put 和 airBox 两处计数，逐项对比成品调色板与格值。42 总写入 19,198,817，同值 115,541，异值覆盖 498,939。2026 分别为 19,197,384、115,526、497,521。三轮各十万次缓存读取均返回同一对象，分别为 44.827 / 32.094 / 25.542 毫秒和 50.988 / 38.640 / 8.344 毫秒。计数代码未进入成品。没有足够收益依据改动覆盖顺序。
- 门实体仅同步端点和起始时间，无常驻方块实体 ticker。渲染范围覆盖门扇。GateRemovalQueue 按区块存地址，加载后检查状态再清残件。VillagerWorkGoal 对工作位寻路有 25 tick 间隔。未量化长时区块切换、村民并发寻路和满城动画成本，缺少实机 FPS、TPS、MSPT 和长期采样。

## S4、S5 · 资源与工程

[资源扫描](../tools/dev/out/xia_capital/closeout119/assets.json) 解析 2,643 份 JSON 与 mcmeta，无重复键。681 张模组 PNG 可读，最大边长 512，8 张带动画元数据，无全透明图。5 组内容相同的图片分别用于物品、方块或装备层，原位保留。other_png 仅代表未被所扫模型直接引用，动态渲染和其他资源仍可使用。未发现成品中混入开发脚本、日志或所查个人目录。

双种子合计 99 种实际放置的模组方块，含调色板未落地方块共 101 种。沿状态追踪的 246 个本地模型含父模型，1,557 个元素、8,693 个显式面，未发现缺失的本地模型与直接贴图、UV 长度或旋转中心维数异常。87 个模型的 494 个新增剔除标记及四种完整主体纹理通过专项。门几何、动画资源、标签和数据均与已验基线相同。未逐个实测物品展示或每个配方。

工具职责、换机恢复和基线见[流水线](XIA_PIPELINE.md)。工具自测 4 项通过。保留 43 份阶段配置。收尾前 build/libs 约 332 MB，build 合计 517 MB，tools/dev/out 约 10.73 GB，其中流水线缓存约 8.11 GB，均未清理。迁移时单独备份忽略目录中的包、蓝图、报告和对照图。脚本环境优先使用 XIA_PYTHON，历史个人路径回退需按机器核对。

## S6、S8、S9 · 维护与封存

- P2 生成边界。特征缓冲圈会减少普通矿物与植被，跨边界的其他结构可能被截断。保留深层地质。收到具体种子和坐标后再做局部回归。
- P3 资源。未发现已注册物品或其他模型直接调用 greenware_storage_pot_dried 和五个旧物品模板，分别引用缺失的 item/tinted_dried 父模型与 item/placeholder 贴图。隐形 village_core 缺两种语言名称。保留兼容资源，后续启用前补齐。没有将全部旧资源判为无缺陷。
- P3 性能。其余模型先核实旋转、越界、透明和遮挡形状，再决定剔除。P4 长时性能与极端地形保留为后续采样项。本轮未识别新增 P0 或 P1，未改变已验游戏行为。
- 分支 `0.1.19-backup`，收尾时 HEAD `f101e22c163fb3f6bf15b83a050260f116e54a2e`。成品包含未提交工作树，不能仅靠该提交还原。S0 目标范围内 296 个已暂存文件，其中 8 个另有工作树修改，另有 151 个仅未暂存修改及 656 个未跟踪文件。未发现暂存删除，抽查范围内无超过 5 MiB 的改动文件，文本 UTF-8 解码正常，存在混合换行，未批量重排。常见密钥模式扫描未命中。
- 若获授权，先核对工具索引与工作树差异，再分批处理离线工具及配置、布局与构件及其注册资源、生成保护与门组、最终回归工具与文档。强依赖同批，核对可构建性及成品对应关系后再决定标签。未调整索引，未提交、打标签、推送、对外发布或清理历史。0.2.0 未启动。

---

## 0.1.19-gatecheck1 · 植被与双扇木门

[成品](../build/libs/forgeborneodyssey-0.1.19-gatecheck1.jar) · [23 组同机位](../tools/dev/out/xia_capital/pipeline/gatecheck1/compare.html) · [保护范围](../tools/dev/out/xia_capital/pipeline/gatecheck1/protection.png) · [转轴俯视](../tools/dev/out/xia_capital/pipeline/gatecheck1/swing.png) · [报告](../tools/dev/out/xia_capital/pipeline/gatecheck1/report.json)

SHA-256 `04a9dab3e22cfd85babb047c1cc3a4782c902185f67fbcbee1fea73698e774a3`。四阶段均以 refine1 为基线，只有末阶段打包。旧 gate1.jar 属于历史版本，不对应本轮 gate1 预览。

- vegetation1 两份蓝图零差异。TreeFeature 入口仅处理 WorldGenRegion，用生成中心区块已有结构引用还原九区城心。按 FEATURES 可写的 3×3 区块范围预防跨界树冠，整棵跳过。保护图棕色为城区平地及西路包围范围，浅黄为保守缓冲，绿色为不干预区。不会移除已有树木或拦截常规玩家树苗生长。夏村通过自身选址后，再用夏都注册的分布、地形和群系条件排除冲突。其他模组独立写方块、绕开 TreeFeature 的特征以及数据包改写分布不在此保证内。实测树木的唯一来源未确定。
- gate1 14 组 3×3 宫门变更 126 格。gate2 和 gatecheck1 加入 30 组 3×2、3 组 5×2，总计两种子各变化 336 格。7 组草门保留。逐格检查主从、层次、门向、开门侧空间和新旧门投影，全城其他格零差异。42 个顶部构件单列，旧口径门方块 308。93 屋面、355 完整席、12 核心、9 井、28 道路目标，越界与悬空为零。39 项资源差异通过，包内蓝图、分区、保护范围和门布局模拟与源码一致。门逻辑覆盖 24,576 组布局，其中 4,096 组跨区块，另查 15 个反向进度。
- 三种门为一组一实体，GeckoLib 两骨骼按游戏时间缓动，开 14 tick、关 16 tick，支持中途反向。采用原版木门开关音，通行碰撞按进度切换。伸出门洞的门扇使用临时单箱占位。木门标签保留下两层寻路语义，生物请求开门时留出通行时间。模型按两侧旋转各 101 个位置核验，门轴内移、收窄拉手并去除束绳与横木重面。对照页为同源几何静态闭门预览。
- 新物品 xia_gate、xia_house_gate、xia_store_gate 点门洞底部中央的地面放置，向远离放置者的一侧开启，需有足够空位和支撑。旧门 ID 及旧城保留。跨区拆除只为未加载部件保存坐标和预期状态，加载后核对处理。

用户实测请优先检查新城八片田、九区接缝、城郊、西路、田边树和玩家种树。检查寝门 (-68,1,-140)、灯侧 (22,1,40)、仓门 (-190,1,-137) 等局部坐标的开合、反向、音效、关门避让、村民连续通行、拆装掉落、区块重载、重进存档及渲染性能。离线模拟未运行游戏，亦未验证旧有光照、闪烁、入住等实机项目。未启动 0.2.0。

---

## 0.1.19-refine1 · 实测细部整改

[实测包](../build/libs/forgeborneodyssey-0.1.19-refine1.jar) · [16 组同机位对照](../tools/dev/out/xia_capital/pipeline/refine1/compare.html) · [报告](../tools/dev/out/xia_capital/pipeline/refine1/report.json)

以 worldcheck1 为基线。SHA-256 `9b48bb47adbdab279adc054a0a3dec2e94d374fe060d6aa2aa8ecabdc6e098d9`。双种子各变化 4898 格，93 处登记屋面、308 个门方块、355 张完整席、12 个核心，越界与悬空为零。9 口井、28 个道路目标、分区与坡度模拟、资源差异 162 项、包内蓝图及重映射核对通过。未启动游戏。

1. 普通路土恢复遮挡。车辙路土保留沟槽所需侧面，同状态水平相邻剔除，轴端面补 cullface。
2. 陶油灯改分层浅盏，木架和灯盘使用按几何尺寸取样的 UV。
3. 八处田块在两份蓝图内无田中树干。保留田边遮荫树，190 个空播种点补低龄大豆，未全局禁用树木生成。其他模组、原版后续植被以及实机反馈中的具体树位仍待核对。
4. 三座农渠桥接通双侧栏杆和桥下三格水道，东园长桥调整边梁。增加 26 个束绳桥柱帽，碰撞为单箱。
5. 用户选择宫殿高门、民居两格。宫城 42 扇板门增加第三段，上扇跟随上半门开合，保留原版 DoorBlock 下两格及木门标签。板门手动放置时若第三格空、第四格为殿梁或殿门楣则补上扇。调整生成门轴与播放音效时的玩家排除逻辑。
6. 处理门扇、脊帽、井圈、陶器等模型中同平面重叠的面。专项覆盖改动模型内未旋转且体积交叠的同向面，不能据此保证所有相邻模型、旋转面或光影包无闪烁。
7. 四向茅草檐角模型旋转 180 度，调整相连的 1460 处直檐方向。
8. 105 个已有方块物品和新桥柱帽采用本机 1.20.1 原版 block/block 展示参数。
9. 殿柱、石础木段、束绳柱头统一木纹采样，梁和门楣同步处理环境光遮蔽。
10. 六种展示陈设复用各自的单一选取箱作为碰撞，作物、帘幕和隐形核心保留原行为。
11. 火把与陶油灯用两片交叉的动画火焰，实体部分按尺寸取样。
12. 里居、北郊等处释放屋面下实心填充，保留完整外层、屋脊和梁架。
13. 王寝两翼横路中心由 Z=-147 改为 -146，对准两侧门洞。
14. 主殿新增 14 盏成组灯具，X=-69..-67、Z=-116/-115 增设两排南向台阶接通 Y=5 到 Y=7。
15. 按屋面中线居中或成对布灯，尽量复用偏位旧灯。全城 447 盏吊灯，319/355 处席脚十格内有光源，距离统计未计遮挡。非对称空间、支撑不足和原有陈设可能限制配对。

需新生成都邑检查三格门与村民、开关音、旧门兼容、田间植被、桥面与台阶通行、整体照明、色差、闪烁和性能。旧区块不会自动重铺，0.2.0 尚未启动。

---

## 0.1.19-worldcheck1 · 自然生成与城郊衔接

[实测包](../build/libs/forgeborneodyssey-0.1.19-worldcheck1.jar) · [剖面与近景](../tools/dev/out/xia_capital/pipeline/worldcheck1/review.html) · [报告](../tools/dev/out/xia_capital/pipeline/worldcheck1/report.json)

SHA-256 `a3c024603e10e38a0557ebca9c3c8004145addeaf7bc33f2bb4235d4f5fab1e3`。四阶段均与 cityfinal1 比较，只在末阶段发布一次。

- worldgen1 保留中心随机散布与定位入口，八个外围起点偏移 16 区块。每区按城心选址、取种和判定群系，持久化城心。区块仅写自身范围。初验 571×571 覆盖，双种子蓝图零差异。
- terrain1 外加最多 96 格圆角过渡，按本列地面与河床插值，低洼填到支撑面，清除超出蓝图上界的高地。双种子蓝图零差异。
- landscape1 加入坡面起伏、岸边砂砾、部分原生表土、草丛和西侧渐窄土径。双种子各改 96 格，限 X=-285..-248、Y=0..1、Z=63..65。四组同机位核对，渲染底板不代表真实城郊。
- worldcheck1 按 8 区块引用半径模拟九区覆盖，含过渡带的 763×763 外接范围逐列无重叠和遗漏。检查 70 个正负区域起点样本。42、2026 两组合成地形乱序与顺序结果一致，最大相邻高差各 2 格，仅限该样本。源码与包内网格、双种子蓝图一致。各 93 屋面、308 门、355 完整席、12 核心、9 井、28 铺装目标，悬空和越界为零。包内检查未见未重映射的 Shapes.box 六参数调用。

待新生成都邑实测。旧区块不会重铺，新旧区块交界可能残留断面。检查四边、四角、距中心约 136 格的分区交界、河谷与山坡、加载和存读档性能。仍需核实启动、真实流体及植被、村民、碰撞、渲染和夜间光照。未启动游戏或 0.2.0。

---

## 2026-12-20 · cityfinal1 八阶段实机反馈整改

[八阶段对照](../tools/dev/out/xia_capital/pipeline/cityfinal1/review.html) · [整合包](../build/libs/forgeborneodyssey-0.1.19-cityfinal1.jar) · [报告](../tools/dev/out/xia_capital/pipeline/cityfinal1/report.json)

| 阶段 | 相对上版变化格数 42 / 2026 | 结果 |
|---|---|---|
| [blockfix1](../tools/dev/out/xia_capital/pipeline/blockfix1/compare.html) | 243 / 243 | 按最终邻居重算栅栏四向连接，补齐 25 个建筑物品，取消路土对相邻面的遮挡。 |
| [timber1](../tools/dev/out/xia_capital/pipeline/timber1/compare.html) | 2347 / 2347 | 在木梁上补接头，连接相邻梁柱和墙面，保留单长方体碰撞箱。 |
| [doors1](../tools/dev/out/xia_capital/pipeline/doors1/compare.html) | 0 / 0 | 每格一整扇，沿用门洞高度，相邻同向板门联动。接入原版木门类及标签，实际开门寻路待测。 |
| [roof1](../tools/dev/out/xia_capital/pipeline/roof1/compare.html) | 390 / 390 | 深色橡木台阶改为下半格，纠正南侧两角方向，新增上层垂脊和茅草檐角。 |
| [street1](../tools/dev/out/xia_capital/pipeline/street1/compare.html) | 6734 / 6743 | 巷口公井移到 (-201,112)，恢复 (-106,168) 井口，统一住宅横巷和外环路肩。 |
| [palace1](../tools/dev/out/xia_capital/pipeline/palace1/compare.html) | 909 / 909 | 寝门从 Z=-136 北退至 -140，北墙新增三格通道和五级台阶，接两翼。宫城圆石铺装改用夯土和砂砾。 |
| [lighting1](../tools/dev/out/xia_capital/pipeline/lighting1/compare.html) | 363 / 363 | 重做油脂火把，新增 346 盏悬吊陶油灯及 17 支火把。319 处席脚距最近光源不超过十格。 |
| [cityfinal1](../tools/dev/out/xia_capital/pipeline/cityfinal1/compare.html) | 14 / 14 | 原位转向七处席脚，补齐七个席头。双种子各 355 张完整席。 |

包摘要 SHA-256 为 `23986eb2d1a0889e1c4bfee4a50cd2a23a3ac70d14b13becd7663e46862af4d4`。八阶段共 39 组同机位对照，每阶段通过双种子、全城与专项、模型资源及包内蓝图核验。93 屋面、308 门、12 核心、355 张完整席、28 个道路目标。工具环境运行 `tools/dev/xia/audit_cityfinal.py` 可复核包链、28 个新增物品模型、64 种门状态及连接。双种子各 324 格木栅栏、2352 格深色木梁，蓝图无上半格深色橡木台阶和地表圆石块。

七处单席已按原方案修复，原席脚坐标全部保留。两颗种子各有 468 个火把或吊灯光源。按曼哈顿距离统计，36 处席位距光源超过十格，距离统计忽略墙体遮挡。游戏实测由用户负责，重点检查板门与村民、半地穴、北阶、车辙侧壁、夜间亮度、入住、存读档和性能。建议新生成都邑，旧区块不会自动重新铺设。未启动 0.2.0。

---

以下保留 cityplan1 及更早版本的原始记录，未决事项以文首为准。

# 夏都 0.1.19 离线阶段验收 · 2026-12-20

当前候选为 [cityplan1 整合包](../build/libs/forgeborneodyssey-0.1.19-cityplan1.jar)。[新旧布局与近景](../tools/dev/out/xia_capital/pipeline/cityplan1/atlas.html) · [机器报告](../tools/dev/out/xia_capital/pipeline/cityplan1/report.json)。SHA-256 为 `52babf48be1f71bc56b170e097617ad098fe406e68f97bf3fa9a7eedb544119d`。

## 里居与布局复核

| 阶段 | 对照 | 相对基线变化 42 / 2026 | 检查重点 |
|---|---|---|---|
| dwellings1 | [22 组](../tools/dev/out/xia_capital/pipeline/dwellings1/compare.html) | 5150 / 5150 | 十组里居十一栋主屋、七座附棚、束帘木格窗、双仓残板及干栏楼西檐 |
| cityplan1 | [22 组](../tools/dev/out/xia_capital/pipeline/cityplan1/compare.html) | 17591 / 17351 | 外环、南北集散地、八座公共建筑、街巷通行 |

保留宫城主轴和各区原有主体位置。在街区间增设外环、宅巷、集散场和洗晒等设施。双种子均通过 93 处屋面、308 处门、12 个核心、既有陈设、资源和包内蓝图校验。检查铺装时从西大街 X=-138、Z=64 出发，只允许地面有铺装、上方两格净空的四向相邻格，28 个目标均连通。实际游戏寻路、光照、入住、碰撞和性能仍待用户验证。席位冲突与下方记录一致。

## lanes1 及此前的复查结果

已按顺序核对阶段报告、JAR 摘要、相邻基线和前后图片。pottery1 接续既有发布结果。stone1 初验缺骨坯盘资源登记，补登记后用 --verify-existing 核验同一包。图像为种子 42 离线预览。全城与专项检查和包内蓝图比较使用 42、2026 两个种子。

| 同机位对照 | 区域 | 相对上版变化格数 42 / 2026 | 组数 | SHA-256 前缀 |
|---|---|---:|---:|---|
| [pottery1](../tools/dev/out/xia_capital/pipeline/pottery1/compare.html) | 陶坊收尾 | 1693 / 1693 | 15 | 88b830a4b4c1 |
| [bronze1](../tools/dev/out/xia_capital/pipeline/bronze1/compare.html) | 铸铜坊 | 2173 / 2173 | 14 | c274c796cb6d |
| [stone1](../tools/dev/out/xia_capital/pipeline/stone1/compare.html) | 石骨木作 | 2990 / 2990 | 14 | dd3153d8e1b2 |
| [textile1](../tools/dev/out/xia_capital/pipeline/textile1/compare.html) | 纺织制革 | 3074 / 3074 | 14 | 980acbed4923 |
| [homes1](../tools/dev/out/xia_capital/pipeline/homes1/compare.html) | H1–H3 | 590 / 590 | 14 | 389973830866 |
| [courts1](../tools/dev/out/xia_capital/pipeline/courts1/compare.html) | H4–H6 | 1010 / 1010 | 15 | 963374d1d7b9 |
| [terrace1](../tools/dev/out/xia_capital/pipeline/terrace1/compare.html) | H7–H10 | 1125 / 1125 | 16 | 5ae0bf2fd39d |
| [farm1](../tools/dev/out/xia_capital/pipeline/farm1/compare.html) | 农作与三桥 | 302 / 302 | 15 | 308e31baedf4 |
| [rites1](../tools/dev/out/xia_capital/pipeline/rites1/compare.html) | 祭场和墓地 | 2738 / 2738 | 18 | 4b716f3364a6 |
| [lanes1](../tools/dev/out/xia_capital/pipeline/lanes1/compare.html) | 主街与全城 | 248 / 248 | 18 | c45882dc8dbb |

双种子均有 85 处登记屋面、308 处门下半部及对应上半部、12 个核心和 355 个席脚。越界及悬空报告均为零。主街 X=-138、74、-68 与 Z=64、-198 按各自路段核对中线两格净高。渠道 X=101、Z=76..180 水线连续。工具链的四项失败路径测试通过。

## 未决的七处单席

348 张完整。下列七处原席脚均向南。两颗种子已核对东西相邻格地面为夯土，上方有两格空气。仅建议原位转向，未改变保护规则。坐标为蓝图局部坐标。

| 席脚 (X,Y,Z) | 向南的冲突 | 建议 |
|---|---|---|
| (-80,6,47)、(-58,6,47) | Z48 宫门巡行道 | 分别向东、向西 |
| (-80,6,53)、(-58,6,53) | Z54 宫门梁 | 分别向东、向西 |
| (-45,1,107) | Z108 陶坊横巷 | 向西 |
| (-52,1,157)、(-40,1,157) | Z158 已有席脚 | 向东 |

现行 preserved_positions 逐格比较席脚完整状态。若用户同意原位转向，下一阶段单独校验这七处旧状态与指定新状态，继续锁定所有坐标和其余状态。逐对核对 355 张席、门、核心和全部既有专项，复查巡道、晒场、共井院的近景。不得靠取消通道检查或降低计数通过。

## 用户实测与下一版

- 走宫门巡道、半地穴入口、H8 仓梯、H6 桥头、农渠南桥与王墓坡道，检查实际碰撞和寻路。
- 检查夜间照明与器具朝向。核对双种子入住、席位有效性、存读档和性能。离线结果无法证明这些行为。
- 夏都认可与启动 0.2.0 分别需要用户决定。确认前保持 0.1.19。按[版本计划](VERSION_PLAN.md)，下一版首项为技术手记与石器、取火引导，准备测试新档石刀、点火、先实践后读书、重进不丢记录与不重复领奖。尚未启动开发。
