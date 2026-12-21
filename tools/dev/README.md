# 开发脚本（dev tools）

这些是开发期用的小工具，**不参与编译**，也不会打进 jar。统一放在这里，别再把脚本散落在仓库根目录。

## Git 管理范围

- [工具规则](../.gitignore) 按目录放行脚本、检查器、地形输入和夏都阶段及机位配置。新增工具用 `git check-ignore -v --no-index 路径` 和 `git status --short -uall -- 路径` 核对。新目录或特殊文件名需精确放行，避免强制添加整个目录。
- 本地依赖、虚拟环境、临时迁移、备份、工作模型、素材、缓存、日志、截图、渲染输出、编译结果和历史 JAR 单独保存。Git 不会备份被忽略的文件。旧脚本可能依赖本机绝对路径，迁移前核对工具链与输入。
- 夏都从 `tools/dev/xia/xia.ps1` 进入。离线测试用该脚本选定的 Python，在项目根目录执行 `python -B -m unittest discover -s tools/dev/xia -p "test_*.py"`。完整验包需要另外保留基线与目标 JAR，不要用当前源码冒充历史包。

## 熔炼炉 / 焙烧堆（M1 / M2）

| 脚本 | 作用 |
| --- | --- |
| `gen_furnace_visuals.py` | 生成熔炼炉的 16px 贴图 + 6 个炉体模型 + `blockstates/smelting_furnace.json`（**唯一**写这个 blockstate 的脚本，共 18 条 multipart：炉体 5 + 坩埚 1 + 炭堆 4 + 埚内焙砂 4 + 地上焙砂 2 + 熔剂 2） |
| `gen_furnace_contents.py` | 生成炉内物料贴图 + 12 个叠加件模型（炭堆 / 焙砂 / 熔剂） |
| `render_furnace_preview.py` | 把模型粗略渲染成等轴测预览图，输出到 `build/`。**只有 3/4 俯视可信**，正交前视图和内腔遮挡不准 |

用法（需要 Pillow）：

```
py tools/dev/gen_furnace_contents.py
py tools/dev/gen_furnace_visuals.py   # 必须最后跑：它会重建 blockstate
py tools/dev/render_furnace_preview.py
```

## 地质 / 贴图（Phase 1–7 遗留）

`gen_geo_textures_v2..v5.py`、`gen_geology_textures.py`、`gen_ore_textures*.py`、
`gen_phase3_textures.py`、`gen_phase7_textures.py` 是各阶段贴图生成器（v2–v5 为迭代版本，最新为 v5）；
`install_phase3_assets.py`、`verify_geo_assets.py`、`generate_geo_assets.ps1`、`add_geo_lang.ps1`、
`update_geo_models.ps1`、`fix_recipes.ps1` 是配套的安装 / 校验 / 修补脚本。

`vanilla_overworld.json`、`compile_output.txt` 是历史参考数据；`_check_lang.py`、`nbt_level.py`、`edit_moditems.py` 是零散的临时脚本。

## 地形（P0 离线预览）

| 脚本 | 作用 |
| --- | --- |
| `geo_section_preview.py` | 地质层理的逐行 Python 移植（纯 Python，慢但精确），出剖面/平面图到 `_geo_preview/`，用于核对 `GeoStrataReplacer` 的层界 |
| `terrain_preview.py` | 地形高程模型（`docs/TECH_SPEC_TERRAIN.md` §4）的 numpy 复刻，出 `_terrain_preview/<seed>_{terrain,domain,slope}.png` + 统计（海陆比、高程分位、域占比）。调参改文件顶部的 `P` 字典 |

```
py tools/dev/terrain_preview.py                # 3 个种子，1024² @ 8 格/像素
py tools/dev/terrain_preview.py --stats        # 只出统计，快
py tools/dev/terrain_preview.py --seed 12345 --size 2048 --scale 4
```

注意：它与 `GeoNoise`/`GeoTectonics` 的 `mix64`/值噪声/阈值逐条对齐，所以图上的海陆位置 = 游戏里地层/矿会认定的位置（vanilla 地形本身不算）。改 Java 侧噪声参数时**两边要一起改**。

## 地貌（P1 离线预览）

| 脚本 | 作用 |
| --- | --- |
| `landform_preview.py` | 地貌（`docs/TECH_SPEC_LANDFORMS.md`）的 numpy 复刻：合成地形 + 合成岩性柱，出 `_landform_preview/<seed>_{before,after,kind,section,zoom_*}.png` 与统计（方山/阶地/喀斯特覆盖率、下切分位、陡坎占比）。调参改文件顶部的 `P` 字典 |

```
py tools/dev/landform_preview.py                    # 默认种子，768² @ 8 格/像素
py tools/dev/landform_preview.py --stats            # 只出统计
py tools/dev/landform_preview.py --seed 12345 --zoom 1024 512 128
```

## 离线编译检查

| 脚本 | 作用 |
| --- | --- |
| `javac_check.sh` | 不跑 gradle 的单/多文件 javac 检查：拼好 mapped forge jar + brigadier/log4j/eventbus/fmlcore/fmlloader/javafmllanguage/datafixerupper，编到 `_javac_check/out` 并报错。用法 `bash tools/dev/javac_check.sh <java 文件...>` |

注意：Java 侧真打包仍由用户跑 gradle；这个脚本只用于"改完先确认编得过"。

## 资源引用校验

| 脚本 | 作用 |
| --- | --- |
| `validate_model_refs.mjs` | 扫 `assets/<modid>` 下所有 blockstate 与模型，检查 blockstate→模型、parent→模型、face 贴图→png 是否存在（只查本模组命名空间，孤儿模型不报）。用法 `node tools/dev/validate_model_refs.mjs`，有缺失时 exit 1 并列出清单——黑紫方块/物品先跑它 |

## Blockbench 建模（2026-11-29 加）

| 脚本 | 作用 |
| --- | --- |
| `bb_exec.py` | 把一段 JS 文件丢给 Blockbench 桥跑（`execute_script`，脚本必须 `return`）。用法 `python tools/dev/bb_exec.py <code.js> [params.json]` |
| `bb_build_loom.py` | 在 Blockbench 里建织机（8 个部件），导出 java_block 到 `tmp/loom_export.json` 并截一张图到 `tmp/loom_bb.png` |
| `bb_model_post.py` | 把 BB 导出的 java_block 收成 Minecraft 方块模型：占位贴图映射成原版贴图、补 `parent`/display、去掉 uv 噪声。用法 `python tools/dev/bb_model_post.py <导出.json> <目标模型.json>` |
| `model_coplanar_check.py` | 查同向共面的面片对（z-fighting 的根因），有就 exit 1。用法 `python tools/dev/model_coplanar_check.py <模型.json>` |
| `preview_block_model.py` | 把方块模型粗略渲染成等轴测预览图，交付前先看图。用法 `python tools/dev/preview_block_model.py <模型名> <输出.png>`；会沿 `parent` 链找几何，所以 `loom_spruce` 这种只覆盖贴图的变体模型也能直接预览（配色是示意图用的固定色，不读贴图） |
| `gen_oak_tree_textures.py` | 生成古橡树的 1024² 图集（`oak_tree.png` + `oak_tree_atlas.json`）：树皮/苔藓/树瘤/年轮/12 张透明叶簇/4 张草丛/8 张密叶内芯/橡果，并出叶簇与图集预览。改贴图后先重跑它 |
| `bb_build_oak_tree.py` | 在 Blockbench 里重建整棵古橡树（GeckoLib Animated Model 格式），保存 `oak_tree.bbmodel`、经 Bedrock codec 导出真正的 `oak_tree.geo.json`，再截多视角图 + 拼 `oak_tree_views.png` 与 `oak_tree_showcase.png`。用法 `python tools/dev/bb_build_oak_tree.py --stage full --shots hero,front,back,left,right,top --sheet`；详细交付与接模说明见 `tools/dev/bb_projects/oak_tree/README.md` |
| `bb_rig_oak_tree.py` | 给古橡树绑定砍伐动画：以 `oak_tree_base.bbmodel` 为基准建骨（倾覆/枝冠惯性/12 颗橡果脱落），导出 `oak_tree.animation.json` 与带 19 bones 的 `oak_tree.geo.json`，并重载已保存工程输出 GIF/关键帧表/海报。用法 `python tools/dev/bb_rig_oak_tree.py --shots`；详见 `tools/dev/bb_projects/oak_tree/README.md` 第六节 |

Blockbench 侧前提：`C:\Users\86134\AppData\Roaming\Blockbench\plugins\blockbench_mcp.js` 装着，桥监听 `127.0.0.1:8787`。该插件原本只在菜单里手动点才起服务，2026-11-29 把 onload 里的自启条件改成无条件（原文件备份为 `blockbench_mcp.js.bak_before_autostart`）；改了插件后要重启 Blockbench 才生效。

## 注意

- 同一份资源只允许一个脚本生成，否则后跑的会覆盖前一个的成果（`smelting_furnace.json` 就踩过这个坑）。
- 这些脚本都按「向上找到含 `src/main` 的目录」来定位仓库根目录，移动位置不用改路径。
