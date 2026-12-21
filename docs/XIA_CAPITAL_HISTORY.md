# 夏都开发接续记录 · Rear 1

项目位于 D:/mod/1.20.1/forgeborneodyssey，Minecraft 1.20.1 Forge，Java 17。接手时先读本文和 [一号主殿说明](XIA_AUDIENCE_HALL.md)，按需查源码即可。工作区有大量已有修改和未跟踪文件，不要重置或清理。

## 当前停点

Rear 1（`0.1.19-rear1`）完成王寝后殿、东西卧间、侍从厢房、内庭、侧园及院门。保留 Gate 1 宫城外围、一号院及其他城区。下一阶段建议精修二号宗庙与祭祀坑，先核对实测反馈。

## Rear 1 王寝后殿院

- `PalaceBuilder.buildRearPalace` 保留院墙和井筒，调用 `RearResidence.build`。寝殿正脊中心 (-68,-168)，南为正，台面 Y=2。主屋用双坡薄茅顶、连续山墙和侧廊。东西侍从厢房改为朝内庭开门。前堂坐席为静态陈设，后室用两格草席。新构件 `palace_headrest`、`palace_coffer` 均为静态装饰，复用已有材质，每个方向仅一个长方体碰撞箱。
- 王寝及两厢共 26 领卧席，各有头尾。全城仍有 355 个床尾，QA 报告 381 格草席含新增的 26 个床头。核心 (-80,-1,-170) 按现有半径 24 仍覆盖 23 个床尾，另 3 个在范围外的东厢。按原 4 格分户规则，分组从 [3,9,11] 变为 [2,3,9,9]，预计初始成年人从 6 增至 8，未修改 NPC 代码。实机人数、床位、光照、碰撞和寻路待用户验证。
- 种子 42、2026 各自与 Gate 1 比对，均有 12,351 格变化，全部在王寝院及门檐范围。两次均 85 座登记屋面通过，悬空 0。专项检查包括卧席配对、灯火支撑、山墙、踏道、内庭横路、前堂两侧通道、井筒和核心。离线渲染跳过一格不可见的聚落核心。
- 导出使用 `rear1classes`、`rear1.bin`、`rear1.txt`，保留 `gate1.bin` 基线。依次运行 `python tools/dev/xia_hall_check.py $o/rear1.bin` 和 `python tools/dev/xia_rear1_check.py`。后者生成 `rear1crop.bin`，渲染配置 `tools/dev/xia_rear1_views.json`，输出 `$o/rear1_views`。十二组对照见 `$o/rear1-compare.html`。构建用 `.\gradlew.bat reobfJar --offline --daemon '-Pmod_version=0.1.19-rear1'`。

## Gate 1 宫城外围

- `PalacePerimeter.build` 接管原 PalaceBuilder 的外墙、南门和四角墩台。东西便门下层仍由 `PalaceBuilder.buildSidePostern` 建造，上层改用殿柱与露椽茅顶。原 AudienceCourt 的木柱与薄屋面方法已提取至 `XiaArchKit.hallColumn` 和 `hallRoof`，沿用现有构件与碰撞。
- 南门两处登台踏道中心 X=-84、-52，Z=62..58 从 Y=1 升至 5。内门廊接 Z=42，Z=43、50 两道活动门保留。墙顶巡道 Y=6，南门楼台面 Y=5，便门台 Y=4，角楼台 Y=7。东、西侧便门前后各用两级踏步。不要在门台范围叠砌墙体。扶壁沿用原 14 格间距，避免影响 OuterCityBuilder 对植树空间的检查。
- 种子 42 和 2026 对比同种子的 Court 2，分别有 21,700 和 21,699 格状态变化，均在外围区域。两次均为 85 座登记屋面通过，悬空 0。已检查主殿、前庭、门洞、巡道两格净高、角楼入口与柱梁。实机碰撞、光照、寻路和帧率仍由用户验证。
- 导出名使用 `gate1classes`、`gate1.bin`、`gate1.txt`，保留 `court2.bin` 基线。依次运行 `python tools/dev/xia_hall_check.py $o/gate1.bin` 和 `python tools/dev/xia_gate1_check.py`。后者生成 `gate1crop.bin`，渲染配置 `tools/dev/xia_gate1_views.json`，输出 `$o/gate1_views`。八组同机位对照见 `$o/gate1-compare.html`。两版离线渲染都跳过 4 个聚落核心与 3 个风箱副方块。构建命令为 `.\gradlew.bat reobfJar --offline --daemon '-Pmod_version=0.1.19-gate1'`。

## Court 2 前庭

- `PalaceBuilder.buildNo1` 保留原井筒、水源及长庑陈设，调用 `AudienceCourt.forecourt` 生成庭内建筑。两亭中心 (-94,2)、(-42,2)，亭面 Y=1，三格宽踏步朝中轴。祭台中心 X=-78、-58，鼎在 Y=4、Z=-41。主路两边有半格浅沟，横路处平接。浅沟和缠绳井轴仅作建筑陈设。
- 四棵树从整平的 Y=0 起算，十座灯柱使用已有油脂火把。井轴 `court_well_axle` 单独注册在 hall parts 生成区外，复用殿木与绳纹。每个朝向一个长方体碰撞箱，绳尾不单独阻挡。
- 种子 42 对比 Court 1 共 2,936 格状态变化，限定在前庭。85 座登记屋面通过，悬空 0。离线渲染跳过一格不可见的 settlement_core。未验证实机照明、碰撞或寻路。请备份存档后在新生成的夏都测试。
- 复核沿用主殿说明的导出方法，使用 `court2classes`、`court2.bin`、`court2.txt`，保留上一版 `court.bin`。依次运行 `python tools/dev/xia_hall_check.py $o/court2.bin` 和 `python tools/dev/xia_court2_check.py`。后者生成 `court2crop.bin`。渲染配置 `tools/dev/xia_court2_views.json`，输出 `$o/court2_views`。构建命令为 `.\gradlew.bat reobfJar --offline --daemon '-Pmod_version=0.1.19-court2'`。

## 用户偏好与设计决定

- 中文交流。用户负责游戏实测，不启动客户端、服务端或 Forge 游戏测试。可以离线导出、渲染、编译和打包。实机光照、碰撞、帧率、寻路和指令效果不能宣称已验证。
- 优先建筑近景。原版光照下从地面看，柱础、梁架、檐口、转角、门窗都要衔接合理。允许专用模型和贴图。每种新增构件每个朝向只用一个长方体碰撞箱，不按装饰细节拼接。
- 保留城市布局，分批重做建筑。一号主殿为重檐挑空的朝会兼礼仪大殿，高窗、夯土高台、木柱、茅顶。古朴庄严，朱黑漆饰与玉色纹样局部点缀。避免后世宫殿元素。
- 王席、臣属席、低案、屏风目前为静态陈设。多人右键入座、专用跪坐姿势、潜行离席和 NPC 功能已明确暂缓。

## 代码与验证

Java 根目录为 `src/main/java/com/lwx/forgeborneodyssey/`。

- `world/xia/PalaceBuilder.java` 的 buildNo1 先调用 AudienceCourt，再调用 AudienceHall。其他院落仍使用共享方法。南门台占 Z=42..57，院墙不能横穿门台。新内门廊在 Z=34..42，沿用 Z=43、50 的两道活动门，X=-69..-67、Y=1..3 除活动门外须畅通。东廊留出 Z=17..19 三格横道接东便门。
- Court 1 复用 Hall 2 构件。长庑为四坡茅顶，檐下每六格一跨，东便门前调整柱距。种子 42 对比 Hall 2 有 11,700 格状态变化，均在院墙、门廊、便门和长庑范围。全城 85 座屋面通过，悬空 0。主殿专项检查通过。没有实机测试。
- 离线命令沿用主殿说明，导出名换成 `court.bin`、`court.txt`，保留 `hall3.bin`。先运行 `python tools/dev/xia_hall_check.py $o/court.bin`，再运行 `python tools/dev/xia_court_check.py`（固定比较种子 42 并生成 courtcrop.bin）。渲染配置为 `tools/dev/xia_court_views.json`，输出目录 `$o/court_views`。本次用本机已有的 markitdown-env Python 3.14 运行 NumPy 和 Pillow，渲染前从 `$o/py314` 预加载 moderngl 和 glcontext，避免加载 .pydeps 里的 Python 3.12 扩展。
- `world/xia/AudienceHall.java` 以 (-68,-95) 为局部原点，南向为正。面阔 45 格，下檐宽 55 格，主台面 Y=7。主殿有 26 根独立柱。Hall 2 使用三档木色、石护脚、夯土压顶、中央玉菱和两侧展翼纹。
- `core/registration/ModBlocks.java` 中 18 个 hall_ 构件及资源由 `tools/dev/gen_xia_hall.py` 维护。tools/ 被 Git 忽略，工具留在本机。不要无意覆盖手动调整。
- `world/xia/XiaBlueprintQA.java` 分层检查屋面。Hall 2 种子 42 的离线结果为 85 座屋面通过，悬空 0。与 Hall 1 比较，1611 格状态变化都在台基或屏风范围内，包内非主殿模型、状态、贴图无变化。未做实机性能测试。
- `tools/dev/out/xia_capital/` 中 hall2.bin 是 Hall 1 基线，hall3.bin 是 Hall 2。hall2-compare.html 为同机位对照，refined_final/ 为最新近景。导出、回归和渲染命令见主殿说明。打包使用 PowerShell 命令 `.\gradlew.bat reobfJar --offline --daemon '-Pmod_version=0.1.19-hall2'`，后续版本换新后缀。
- 旧版曾因 mud_wall 等方块写入非法属性导致生成崩溃。fix1 已修正，XiaCapitalPiece 对非法状态记录错误并跳过。新增状态要和注册定义核对。旧区块不会自动重建，测试建议备份并使用新生成的都邑。

## 2026-12-19 · 工具链收尾

核对 rear1-qa 的 release 报告、Gradle 成功记录和测试包 SHA-256（e00305f43629d08f332a7bd729cefd1fd7ccf0e93eb62cc57040ff9e9145b51e）。temple1 原版预览通过，正式基线仍用 rear1。保留本机测试配置与产物。用入口对应的 Python 环境复跑 test_pipeline.py，4 项通过。

## 2026-12-19 · Temple 1

正式包 forgeborneodyssey-0.1.19-temple1.jar，SHA-256 `7ed440846a30d2dad59c9317954c4170ad55b43344922d41fd00e4e2568573cb`。沿用 Rear 1 的方块与模型。AncestralTemple 负责三级台基、五级踏道、环廊梁柱、正殿、分层祭台、南门和两庑。PalaceBuilder 保留院界、道路、四树、配享与六坑原供物，补齐 16 领草席，重做坑沿、灯座和献器位。未修改四号院共用算法。首轮预览后修正前廊柱下承托与细梁坑沿缝隙，调整前廊及西南角机位。双种子各变化 18,218 格，越界 0，85 屋面、悬空 0、308 门、355 床位、12 核心。13 组同机位对照，资源差异 0，包内两份蓝图与源码一致。专项检查在 tools/dev/xia/validate.py。未启动游戏。

## 2026-12-20 · Banquet 1

正式包 forgeborneodyssey-0.1.19-banquet1.jar，SHA-256 `be7b118881fab00f304d6dd8831d06d44d609b25e262a564cc79f4698edd48a1`。以 temple1 为基线，保留院界、四树、井位、南门与东便门位置。PalaceBuilder.buildNo4 调用 BanquetCourt，重做台基、四级踏道、柱网梁檐、屏风高座、六组宴席和两庑。补齐殿内 18 领与西庑 5 领草席，西灶默认熄灭。东庑为 Z=15..17 让出三格横道，复看近景后补东门透窗、侧窗与檐下承托，铺平中轴两侧收边。
种子 42、2026 各变化 19,674 格，越界与悬空均为 0。85 座屋面、308 门、355 床位、12 核心。15 组对照，资源差异 0，包内双种子蓝图与源码一致。保留 temple 专项，新增 banquet 专项。未进行游戏实测。

## 2026-12-20 · Noble 1

forgeborneodyssey-0.1.19-noble1.jar，SHA-256 `e734a7f2b71b4dcf55be38448ef06520c547eb806bfe42c934d284687c3c27e7`，正式基线 banquet1。外城实际入口为 OuterCityBuilder.build → XiaOuterCivic.build → buildNobleDistrict。NobleHouse 精修四宅院门、柱廊、正堂屏隔、寝席、两院厢房与三轩，苑宅西岸加木台。保留原格局、菜畦、花坛和水面。修正墙材状态、墙梁缝隙和正堂歇山端饰薄帽叠放问题。只在四宅内改动，未改公共屋顶算法和模型。逐格比较两版在贵族区的 53 床脚、24 木门与 4 草门下半格、2 核心和池水 Y=-1..0 共 94 格，坐标不变。床脚已配齐席头。
双种子各变更 12,729 格，越界、悬空 0，全城 85 屋面、308 门、355 床位、12 核心。17 组同机位对照、历次回归、四宅专项、资源与包内蓝图通过。未启动游戏。

## 2026-12-20 · Official 1

正式包 forgeborneodyssey-0.1.19-official1.jar，SHA-256 `81321e2d21c4dce162a1cc8a7dc613d37a5accc4f3a0f695945125dca84bd91f`，基线 noble1。XiaOuterCivic.buildOfficialDistrict 与 OfficialCourt 重做三院门墙、正堂歇山端饰承托、柱廊、侧室和礼器。两座干栏仓由竖叠踏步改为三列三级退进踏道，保留卸粮平台；文书两厢接南门，工正院增料棚木料、提水架与礼器架。首轮后移开运粮横路上的灯座，调整料棚横道、端柱与架背收口。42 号裁剪蓝图逐格核对 29 床脚、30 木门下半格与 2 草门下半格位置未变，新增 29 席头。双种子各变化 13,930 格，越界、悬空 0，85 屋面、308 门、355 床位、12 核心。19 组对照，历次回归与三署专项通过，资源差异 0，包内双种子蓝图与源码一致。未启动游戏。

## 2026-12-20 · market1

正式包 build/libs/forgeborneodyssey-0.1.19-market1.jar，基线 official1，SHA-256 2be70301fb28d9c1563bda4a8a8c718cc77173d19d97f7fc02a8aad3b7737df4。西市 XiaOuterCivic.buildMarket 与 WestMarket 保留十铺、22 个床脚和井，增内街、席棚、分货案、木料场与树下坐凳，修正梁头、木脊与井周高差。16 组对照，双种子各改 7095 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。 双种子及历史专项、模型和包内蓝图通过。未启动游戏，碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · garden1

正式包 build/libs/forgeborneodyssey-0.1.19-garden1.jar，基线 market1，SHA-256 28380f6aaefb2116b41a4a836ba682ff27f7369ae4d320d56809719af02c51c3。东园 XiaOuterCivic.buildPark 与 EastGarden 保留主径、桥轴和三席，增加临水台、浅湾、林下环路及四灯，重做桥桩、夯土桥台与三格踏步。修正园路草丛、双格转折与岸生植株。15 组对照，双种子各改 1454 格，越界、悬空 0，85 屋面、308 门、355 床位、12 核心。 双种子及历史专项、模型和包内蓝图通过。未启动游戏，碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · pottery1

正式包 build/libs/forgeborneodyssey-0.1.19-pottery1.jar，基线 garden1，SHA-256 88b830a4b4c1d0a50dd1b69e738e47d34a55c13c1dd8faec94d9c38120b3bb1b。陶坊沿北、东侧呈 L 形，保护 H10 共井院和横巷，四轮四窑，原蓝图六个床脚已配齐。H10 井架与住户半席留住宅阶段。 42 / 2026 各变化 1693 / 1693 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。15 组对照，资源差异 0，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · bronze1

正式包 build/libs/forgeborneodyssey-0.1.19-bronze1.jar，基线 pottery1，SHA-256 c274c796cb6d62e7ba9f7e8b29103cb8d35dfaa7d7c2b2da4a3f12b18f0d2f42。铸铜坊 BronzeCourt 与 CraftFrame 重做两棚、沙床、储料和展架，补两席。三处孤立风箱副块改独立静态皮囊 foundry_hide_bellows，单箱四向，非生产系统。补查 village_core。 42 / 2026 各变化 2173 / 2173 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。14 组对照，资源差异 4，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · stone1

正式包 build/libs/forgeborneodyssey-0.1.19-stone1.jar，基线 bronze1，SHA-256 dd3153d8e1b29782d8ad24dc2af6f32c499ac7d1e801450c40f628d74018deee。石骨器两棚、南场磨石改实心墩、骨坯盘 bone_blank_tray、四席和住宅横巷。住宅后写后 StoneCourt.trimLane 仅剪 Z145 通道低桦叶。补登记骨坯盘后用 --verify-existing 验原包。 42 / 2026 各变化 2990 / 2990 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。14 组对照，资源差异 4，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · textile1

正式包 build/libs/forgeborneodyssey-0.1.19-textile1.jar，基线 stone1，SHA-256 980acbed4923a2ba4cab2dabaae4bc80f00744b4ad9e958f382b301a0c1cb122。织棚、漂洗场、制革棚和麻布案，五台织机配独立绕线架 ramie_reel，四架四缸，补齐九席。 42 / 2026 各变化 3074 / 3074 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。14 组对照，资源差异 4，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · homes1

正式包 build/libs/forgeborneodyssey-0.1.19-homes1.jar，基线 textile1，SHA-256 389973830866989ec3acbb59e8b0e9fcb331805d7feb99b2f527656ab852347e。H1–H3 半地穴入口、长屋门廊、匠铺通道及整木檐梁，补 22 席。 42 / 2026 各变化 590 / 590 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。14 组对照，资源差异 0，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · courts1

正式包 build/libs/forgeborneodyssey-0.1.19-courts1.jar，基线 homes1，SHA-256 963374d1d7b9c3f1eeff40322e5cd3ef0a1c73556089c78ba836396927ce5315。H4–H6 保留43个席脚，双开间门廊、两仓、畜棚南檐及栈桥踏步。 42 / 2026 各变化 1010 / 1010 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。15 组对照，资源差异 0，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · terrace1

正式包 build/libs/forgeborneodyssey-0.1.19-terrace1.jar，基线 courts1，SHA-256 5ae0bf2fd39d2afbdb3c39ee70a805f082ca81e46201078bcfd83daf10e16bcb。H7–H10 长屋、仓楼三级梯、粮架、晒场与井轴。H10 (-45,1,107) 原单席南向与陶坊 Z108 净空冲突，保留原席脚和净空，待用户决定能否调整。 42 / 2026 各变化 1125 / 1125 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。16 组对照，资源差异 0，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · farm1

正式包 build/libs/forgeborneodyssey-0.1.19-farm1.jar，基线 terrace1，SHA-256 308e31baedf470edda07751241644a0ed11bc5c73256ce6e2154fae15d4b1734。主渠、三桥、三处取水点和打谷场。补村庄核心空模型、计数和坐标校验。 42 / 2026 各变化 302 / 302 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。15 组对照，资源差异 0，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · rites1

正式包 build/libs/forgeborneodyssey-0.1.19-rites1.jar，基线 farm1，SHA-256 4b716f3364a6e13680c8d3b2cf2663828ac5739e643a2704528407b64d2df63e。两配殿 24 席、廊柱、祭坛三级阶、八坑、墓道坡向、葬台和供案。 42 / 2026 各变化 2738 / 2738 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。18 组对照，资源差异 0，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · lanes1

正式包 build/libs/forgeborneodyssey-0.1.19-lanes1.jar，基线 rites1，SHA-256 c45882dc8dbbf5da851ead4acd40c58002443f842571f2cd136085186657b32f。五处路口、三口里井、公共晒场、宫内与守席，补 20 个席头。主街中线和门对复核通过，355 指席脚，348 张完整，7 处原有冲突。 42 / 2026 各变化 248 / 248 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。18 组对照，资源差异 0，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · dwellings1

正式包 build/libs/forgeborneodyssey-0.1.19-dwellings1.jar，基线 lanes1，SHA-256 f404850b4013e8d865cf612d91862de687857f87aebef8990e371ca8a31357c4。整体重做十组民居的十一栋主屋、七处附棚，新增单箱四向束帘木格窗 reed_shutter。两轮复查修正双仓残板、仓楼西檐交叠和地穴窗台。 42 / 2026 各变化 5150 / 5150 格，越界及悬空 0，85 屋面、308 门、355 床位、12 核心。22 组对照，资源差异 4，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

## 2026-12-20 · cityplan1

正式包 build/libs/forgeborneodyssey-0.1.19-cityplan1.jar，基线 dwellings1，SHA-256 52babf48be1f71bc56b170e097617ad098fe406e68f97bf3fa9a7eedb544119d。包含 dwellings1 十组住宅、七处附棚与束帘木格窗。西东南外环接北街，打通官署和宅区横巷，新增北仓两棚、候客庭、南市两棚、草料间、洗晒院和田南收粮棚。两颗种子分别从西大街核过 28 个铺地连通点。 42 / 2026 各变化 17591 / 17351 格，越界及悬空 0，93 屋面、308 门、355 床位、12 核心。22 组对照，资源差异 0，双种子及历史专项、模型与包内蓝图通过。游戏内碰撞、光照、寻路、入住和性能待用户实测。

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

## 0.1.19-worldcheck1 · 自然生成与城郊衔接

[实测包](../build/libs/forgeborneodyssey-0.1.19-worldcheck1.jar) · [剖面与近景](../tools/dev/out/xia_capital/pipeline/worldcheck1/review.html) · [报告](../tools/dev/out/xia_capital/pipeline/worldcheck1/report.json)

SHA-256 `a3c024603e10e38a0557ebca9c3c8004145addeaf7bc33f2bb4235d4f5fab1e3`。四阶段均与 cityfinal1 比较，只在末阶段发布一次。

- worldgen1 保留中心随机散布与定位入口，八个外围起点偏移 16 区块。每区按城心选址、取种和判定群系，持久化城心。区块仅写自身范围。初验 571×571 覆盖，双种子蓝图零差异。
- terrain1 外加最多 96 格圆角过渡，按本列地面与河床插值，低洼填到支撑面，清除超出蓝图上界的高地。双种子蓝图零差异。
- landscape1 加入坡面起伏、岸边砂砾、部分原生表土、草丛和西侧渐窄土径。双种子各改 96 格，限 X=-285..-248、Y=0..1、Z=63..65。四组同机位核对，渲染底板不代表真实城郊。
- worldcheck1 按 8 区块引用半径模拟九区覆盖，含过渡带的 763×763 外接范围逐列无重叠和遗漏。检查 70 个正负区域起点样本。42、2026 两组合成地形乱序与顺序结果一致，最大相邻高差各 2 格，仅限该样本。源码与包内网格、双种子蓝图一致。各 93 屋面、308 门、355 完整席、12 核心、9 井、28 铺装目标，悬空和越界为零。包内检查未见未重映射的 Shapes.box 六参数调用。

待新生成都邑实测。旧区块不会重铺，新旧区块交界可能残留断面。检查四边、四角、距中心约 136 格的分区交界、河谷与山坡、加载和存读档性能。仍需核实启动、真实流体及植被、村民、碰撞、渲染和夜间光照。未启动游戏或 0.2.0。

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


## 0.1.19-gatecheck1 · 植被与双扇木门

[成品](../build/libs/forgeborneodyssey-0.1.19-gatecheck1.jar) · [23 组同机位](../tools/dev/out/xia_capital/pipeline/gatecheck1/compare.html) · [保护范围](../tools/dev/out/xia_capital/pipeline/gatecheck1/protection.png) · [转轴俯视](../tools/dev/out/xia_capital/pipeline/gatecheck1/swing.png) · [报告](../tools/dev/out/xia_capital/pipeline/gatecheck1/report.json)

SHA-256 `04a9dab3e22cfd85babb047c1cc3a4782c902185f67fbcbee1fea73698e774a3`。四阶段均以 refine1 为基线，只有末阶段打包。旧 gate1.jar 属于历史版本，不对应本轮 gate1 预览。

- vegetation1 两份蓝图零差异。TreeFeature 入口仅处理 WorldGenRegion，用生成中心区块已有结构引用还原九区城心。按 FEATURES 可写的 3×3 区块范围预防跨界树冠，整棵跳过。保护图棕色为城区平地及西路包围范围，浅黄为保守缓冲，绿色为不干预区。不会移除已有树木或拦截常规玩家树苗生长。夏村通过自身选址后，再用夏都注册的分布、地形和群系条件排除冲突。其他模组独立写方块、绕开 TreeFeature 的特征以及数据包改写分布不在此保证内。实测树木的唯一来源未确定。
- gate1 14 组 3×3 宫门变更 126 格。gate2 和 gatecheck1 加入 30 组 3×2、3 组 5×2，总计两种子各变化 336 格。7 组草门保留。逐格检查主从、层次、门向、开门侧空间和新旧门投影，全城其他格零差异。42 个顶部构件单列，旧口径门方块 308。93 屋面、355 完整席、12 核心、9 井、28 道路目标，越界与悬空为零。39 项资源差异通过，包内蓝图、分区、保护范围和门布局模拟与源码一致。门逻辑覆盖 24,576 组布局，其中 4,096 组跨区块，另查 15 个反向进度。
- 三种门为一组一实体，GeckoLib 两骨骼按游戏时间缓动，开 14 tick、关 16 tick，支持中途反向。采用原版木门开关音，通行碰撞按进度切换。伸出门洞的门扇使用临时单箱占位。木门标签保留下两层寻路语义，生物请求开门时留出通行时间。模型按两侧旋转各 101 个位置核验，门轴内移、收窄拉手并去除束绳与横木重面。对照页为同源几何静态闭门预览。
- 新物品 xia_gate、xia_house_gate、xia_store_gate 点门洞底部中央的地面放置，向远离放置者的一侧开启，需有足够空位和支撑。旧门 ID 及旧城保留。跨区拆除只为未加载部件保存坐标和预期状态，加载后核对处理。

用户实测请优先检查新城八片田、九区接缝、城郊、西路、田边树和玩家种树。检查寝门 (-68,1,-140)、灯侧 (22,1,40)、仓门 (-190,1,-137) 等局部坐标的开合、反向、音效、关门避让、村民连续通行、拆装掉落、区块重载、重进存档及渲染性能。离线模拟未运行游戏，亦未验证旧有光照、闪烁、入住等实机项目。未启动 0.2.0。


## gatecheck1 之后 · 开发效率优化（仅工具和文档）

保留原有阶段、基线、工具及已有发行报告。新增 [项目索引](PROJECT_INDEX.md)、[夏都索引](XIA_SOURCE_INDEX.md)，[流水线](XIA_PIPELINE.md) 增加快速、增量、局部预览、全量、隔离复核及只读摘要和诊断。不同阶段可按摘要复用机位，局部预览不能直接发布。tools 仍受 Git 忽略，迁移时一并保留。

- 原四项与新增十二项离线测试全部通过。小范围真实渲染测试中，跨目录两张均命中，改一个视角或损坏一张图片时各重画一张。
- [隔离验包](../tools/dev/out/xia_capital/pipeline/_runs/verify/gatecheck1/report.json) 对既有 JAR 重跑专项，双种子指标、分区、资源差异 39 项及包内蓝图与原记录一致。46 张机位图、对照页、总览、坡度图、门轴图及保护图逐字节一致。快速复核命中两份专项及分区缓存。实际耗时取决于机器负载，不等同于模型额度。
- 未改游戏内容，未打包，未启动游戏或 0.2.0。最新成品仍为 gatecheck1，实机待验项目不变。

## 开发工具 Git 管理

根目录单独放行 tools，由 tools/.gitignore 按用途筛选。原有 opt_geo.py 保留，新增脚本、检查器、配置和工具说明已暂存，包含 37 个阶段配置及其机位。已检查暂存内容和 26 个忽略样本，16 项工具自检通过。未修改游戏、未打包。旧脚本中的本机路径和原有空白字符保留，迁移前核实路径并另行备份被忽略的历史 JAR、蓝图、对照及本地素材。


### gatecheck1 交接存档


当前候选 [0.1.19-gatecheck1](../build/libs/forgeborneodyssey-0.1.19-gatecheck1.jar) · [23 组对照](../tools/dev/out/xia_capital/pipeline/gatecheck1/compare.html) · [验收](XIA_CAPITAL_ACCEPTANCE.md) · [历史](XIA_CAPITAL_HISTORY.md) · [工具](XIA_PIPELINE.md) · [源码定位](XIA_SOURCE_INDEX.md)
SHA-256 `04a9dab3e22cfd85babb047c1cc3a4782c902185f67fbcbee1fea73698e774a3`。基线 refine1。四阶段只在末轮发行。双种子各变化 336 格，仅替换原门洞。93 屋面、308 门下两段、42 顶部、355 完整席、12 核心。全城、九区、门布局、保护范围、39 项资源及包内双种子通过。

TreeFeature 自然生成保护城区与西路，夏村增加选址排斥。14 组宫门、30 组院门、3 组仓门换 GeckoLib 双开，7 组草门和旧门 ID 保留。用户需在新城实测田中树、田边树和城郊、九区接缝、门动画/声音/碰撞/村民/拆装/重载及性能。旧城不自动重铺，未确认完工，不启动 0.2.0。

已有包使用 `tools/dev/xia/xia.ps1 --stage gatecheck1 --verify-existing`。本次 gate1 仅为中途预览，勿覆盖历史同名 JAR。脚本、检查器及配置按 [工具规则](../tools/.gitignore) 纳管，保留本地忽略文件和既有基线。

工具更新后用 `--summary` 查最近任务，`--diagnose` 看失败短摘。[隔离验包报告](../tools/dev/out/xia_capital/pipeline/_runs/verify/gatecheck1/report.json) 与原发行分开保存，局部预览不作发布依据。

## 0.1.19-repair1 · 夏都实测反馈第一轮

基线 gatecheck1。SHA-256 `742b9d91dfdd9ac3de49743885837baef217cc172782982308285a3abd27e7f3`。[29 组对照](../tools/dev/out/xia_capital/pipeline/repair1/compare.html) · [发行记录](../tools/dev/out/xia_capital/pipeline/repair1/report.json)。

- CapitalGuard 复用九区结构引用，XiaSurfaceMixin 在湖、泉、石堆、沉积盘和本模组地表特征落笔前拦截，覆盖邻区块写入。GeoStrataReplacer 对保护区块保留表层八格，跳过表土、沉积、高山覆盖和过浅矿体，跳过指示花。边界以区块计，可能影响城郊及地下泉湖。
- 殿梁、柱础、柱头、殿柱、门楣启用环境光遮蔽。路土顶面仅 15/16，开门邻接更新会触发支撑检查。新城 51 格双开门和 4 格草门改木槛，旧城三类门允许路土支撑。28 格陈设下路土改夯土，25 格被覆盖的井铺石、炭圈、灰层、朱砂薄层改安山岩。
- 社区池桥 x=-116..-93、z=130..132 补连续栏、落底桥柱、柱帽与西踏步，保留东端坐席、陶盆。农渠桥 x=99..103、z=107/145/173 补端梁。东园桥保持原布置。
- quick、full 审图后一次 release。42/2026 各变 255 格，越界、悬空均为零，93 屋面、355 完整席、12 核心、47 组双开门及 7 扇草门，九区、通道、模型、保护和包内蓝图通过。未启动游戏。工具新改动未暂存，保留原索引。

## 0.1.19-repair2 · 田垄耕地承托修复

基线 repair1。SHA-256 `99f48609dbc4005270e98e0405abd10209930d092940ae3328a84f4471633520`。[29 组对照](../tools/dev/out/xia_capital/pipeline/repair2/compare.html) · [发行记录](../tools/dev/out/xia_capital/pipeline/repair2/report.json)。

- FieldRidgeBlock.canSurvive 原先只接受完整顶面，15/16 格高的耕地会在田垄邻接更新时导致掉落。新增原版耕地承托条件，仍要求其他地基具有坚固顶面，适用于夏都、夏村和玩家自行放置的田垄。
- 双种子各 1918 格田垄均位于耕地上，相对 repair1 完整蓝图零差异、资源零差异。保留原形状、田垄连线及农田布置。full 审图后一次 release，29 组对照、九区、门、包内双种子通过。验包确认仅 FieldRidgeBlock 类发生变化，反汇编核对耕地分支及原坚固顶面分支。
- 待用户实测耕地放置、邻接更新、直角连接、移除地基和重载；已经掉落的田垄需要重新放置或在新城验证。收尾未启动，保持原 Git 暂存区和历史基线。

## 0.1.19-repair3 · 全城承托专项

基线 repair2。SHA-256 `4a068bfe2056c94ccb2aa0d0d64f246f794eb6fac00429dd9ddb087c801c6380`。[29 组对照](../tools/dev/out/xia_capital/pipeline/repair3/compare.html) · [验包记录](../tools/dev/out/xia_capital/pipeline/repair3/report.json)。

- 统一 GreaseTorchBlock 两种历史立式朝向的下向承托检查，立式使用中心顶面承托，使四处竖木梁上的火把可存活。墙挂保持坚固侧面判定。StrawMatBlock 兼容路土，XiaGateItem 与 XiaGateBlock 共用门槛判定。
- CapitalRepairs 将道路、黏土上的无效花草移至四格内空草地，两种子各四处，完整蓝图各变八格，资源零差异。新增 support_check.py 分类检查全蓝图存活相关方块，两种子分别查 70,586、69,246 格，包含田垄、庄稼、草席、门、火把、花草、甘蔗、砂砾、地毯、持久树叶和耕地。
- 完整预览及一次打包成功，首次验包发现 GreaseTorchBlock$1、StrawMatBlock$1 合成类差异，反汇编核对仅行号表变化。补充精确允许清单后使用 --verify-existing 核验原包，双种子及资源、九区、全城和包内蓝图通过。未启动游戏，实测待用户确认。

## 0.1.19-repair4 · 都邑后续生成保护

基线 repair3。SHA-256 `5d4a66481514bb1b5a8507bfee6c1e315588a530b01c97819db27c0c9b5bd4ed`。[29 组对照](../tools/dev/out/xia_capital/pipeline/repair4/compare.html) · [验包记录](../tools/dev/out/xia_capital/pipeline/repair4/report.json)。

- SimpleWorldGen 的赭石结核走地下矿石阶段，可替换泥土、砂砾等，旧拦截清单漏掉了 Feature.ORE。XiaSurfaceMixin 改为按夏都引用拦截普通配置特征，含邻区写入范围，兼顾其他矿石、菌类、植被及冰雪。保护圈内普通地下矿物也受影响。
- 独立写区块的 StrataFeature 保留。GeoStrataReplacer 用区块最低地表减去蓝图全高限制地层和矿床，避免屋顶抬高写入上限。ProtectionCheck 增加屋顶与地基边界核查。
- 露天矿、竖井矿、石器作坊遗迹与夏村共用 CapitalGuard 选址避让。XiaStructureMixin 在保护区块跳过其他结构放置，保留夏都主体与分区。跨边界的其他结构可能被截断。
- 完整预览、审图、一次 release 及验包通过。42、2026 蓝图差异各零格，资源零差异，屋面 93，悬空 0，床位 355，包内双蓝图与源码一致。未启动游戏。新城生成、边缘过渡和重载仍待实测，旧城不回填。

## 0.1.19-repair5 · 夏都模型边界面剔除

基线 repair4。SHA-256 `7686b9b771c231f60ab9a10676591735b8d506d041da3a92a1def4d87b5d8185`。[29 组对照](../tools/dev/out/xia_capital/pipeline/repair5/compare.html) · [验包记录](../tools/dev/out/xia_capital/pipeline/repair5/report.json)。

- 全模组初筛 192 个有候选面的模型，本轮限定夏都建筑和陈设等 87 个模型。仅为格内、未倾斜且外向贴边的 494 个面补 cullface。其余模型未统一处理。同步主殿生成脚本与 cull_faces.py，逐模型与基线比对，保留几何、UV、纹理和 AO 设置。
- DirectionalShapeBlock.solidCube 仅用于 hall_beam、hall_lintel、hall_plinth、hall_coping。验证六面及主体纹理不透明，异形块仍保留原遮挡属性。种子 42 和 2026 各含 37,691 个这四类方块，按三轴相邻对计双面共 95,594 个候选内部面，不代表实测帧率。
- 完整预览和重点近景检查，29 组图逐对相同。一次 release 后首次验包发现 DirectionalShapeBlock$1 差异，javap -p -c -l 对比仅行号 136 变 142，补列该合成类后 --verify-existing 原包通过。资源差异 87，双种子蓝图变化 0/0，包内与源码一致，屋面 93，悬空 0，床位 355。未启动游戏。实际面剔除、光照、性能与 repair4 生成保护仍待用户实测。

## 2026-12-21 · 0.1.19 正式收尾

用户确认 repair5 实测通过并要求按其收尾。S0～S9 的获授权部分完成。[正式包](../build/libs/final119/forgeborneodyssey-0.1.19.jar) · [详细记录](XIA_CAPITAL_ACCEPTANCE.md) · [29 组对照](../tools/dev/out/xia_capital/pipeline/final119/compare.html) · [报告](../tools/dev/out/xia_capital/pipeline/final119/report.json)。SHA-256 `4e9b7cd55da01d5dc6f7f95587aff29dbb752da14407681d96005500da1e5618`。

- 保护同名历史包，新增 final119 离线阶段及输出路径，接入原九区、门、保护与剔除专项。未修改游戏代码和资源。完整预览、审图、一次离线构建与成品复验通过。双种子差异 0 / 0，仅版本和构建时间改变。用户实测结论对应 repair5，未另启游戏。
- 已审查缓存、覆盖写入、资源、工具与版本文档。复核 44 个历史包和 Git 索引摘要一致。旧资源、生成边缘、性能风险详见验收记录。Git 写操作未获授权，0.2.0 待用户决定。
