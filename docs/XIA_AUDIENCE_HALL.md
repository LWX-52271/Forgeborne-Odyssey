# 一号主殿 · 重檐朝会大殿

本轮只修改夏都一号宫殿的台基、踏道、殿身和静态陈设。宫墙、长庑和其余城区沿用原布局。已有区块不会自动重建，跨版本生成未完成的宫殿可能出现接缝。测试时应备份存档并使用新生成的都邑。

## 尺度与连接

- AudienceHall 以蓝图坐标 (-68, -95) 为中心，南为正。面阔 45 格，进深 33 格。下檐 55 × 47 格，含南侧前廊。上檐 41 × 33 格。
- 南门净通道宽 5 格、高 4 格，门扇固定为敞开状态。踏道依次上升 5 格和 2 格。中轴线延伸到后方礼台。
- 前廊 8 根独立柱，内圈 18 根。石础、柱身、柱头和梁按同一坐标排列。墙内柱采用整格木构以免窄柱两侧出现漏缝。
- 下檐是环形薄屋面。高窗沿周边梁布置，上檐收至正脊。中央无楼板。座席、礼案和屏风为静态构件，不计为床位。
- 18 个 hall_ 方块由 tools/dev/gen_xia_hall.py 生成。专用纹理区分立柱、横梁、椽头，台基以石护脚和夯层压顶收边。漆屏中央为玉菱，两侧为展翼纹。保留自然村共用模型。构件用于结构生成，没有独立的物品栏条目。

## 离线复核

在仓库根目录使用 JDK 17。Python 检查需要 NumPy。渲染使用项目原有离线渲染环境。

~~~powershell
$x = 'src/main/java/com/lwx/forgeborneodyssey/world/xia'
$o = 'tools/dev/out/xia_capital'
$src = Get-ChildItem $x -Recurse -Filter *.java
javac -encoding UTF-8 -d $o/hallclasses $src.FullName tools/dev/xia_dump/XiaDumpMain.java
java -Xmx2G -cp $o/hallclasses XiaDumpMain $o/hall2.bin $o/hall2.txt 42
python tools/dev/xia_hall_check.py $o/hall2.bin --crop $o/hall_crop.bin
python tools/dev/xia_capital_render.py --config tools/dev/xia_hall_views.json --dump $o/hall_crop.bin --out-dir $o/hall_final --quality fast --only approach,steps,porch,entrance,court,frame,reverse,corner,dais
python tools/dev/xia_capital_render.py --config tools/dev/xia_hall_views.json --dump $o/hall_crop.bin --out-dir $o/hall_final --quality fast --only ew --clip=-68,13,-95,0,0,1
python tools/dev/xia_capital_render.py --config tools/dev/xia_hall_views.json --dump $o/hall_crop.bin --out-dir $o/hall_final --quality fast --only ns --clip=-68,13,-95,1,0,0
~~~

前庭对比使用 approach，沿用旧相机高度的 front 只作历史对照。脚本核对柱身、柱头、梁底的接触面和所在格，检查门洞、中轴、挑空区、高窗采样点、上下屋面及模型纹理引用。离线检查不验证游戏注册表解析、实际光照、碰撞及寻路。实机由用户验证。


## Hall 2 精修与碰撞

碰撞由生成脚本的 bounds 单独指定。每种方块每个方向只有一个长方体，沿用 DirectionalShapeBlock 初始化时缓存的四向形状。屏风纹样使用贴图。低案碰撞覆盖案腿间空隙，案上小器物不单独阻挡移动。窗棂按薄板计算。独立柱身宽 12/16 格，席面高 2/16 或 3/16 格。没有测量实机帧率。

同种子回归时保留上一版 hall2.bin，精修版另存 hall3.bin，然后运行以下命令。

~~~powershell
python tools/dev/xia_hall_check.py $o/hall3.bin --compare $o/hall2.bin --crop $o/hall3crop.bin
python tools/dev/xia_capital_render.py --config tools/dev/xia_hall_views.json --dump $o/hall3crop.bin --out-dir $o/refined_final --quality fast --width 1120 --height 630 --only approach,porch,corner,frame,court,dais,entrance,reverse,terrace
~~~

比较按完整方块状态而非调色板序号进行。旧区块只会看到保留 ID 的方块材质与碰撞变化，石护脚、压顶和新屏风排布需新生成主殿。
