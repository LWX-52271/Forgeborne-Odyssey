# 地质系统资产规范（Phase 1–3）

> 更新：2026-10-22
> 范围：`geology` 包注册的 28 种非原版岩石（Phase 1 地层 + Phase 2 构造岩 + Phase 3 接触变质岩）

---

## 一、岩石与资产总览

`RockClass` 共 33 个枚举值，其中 5 个映射原版方块（花岗岩、闪长岩、玄武岩、安山岩、凝灰岩），
**不注册自定义方块、不需要自定义模型/贴图**，其余 28 种由 `ModGeoBlocks` 自动注册：

```
每种岩石：主方块 + 楼梯 + 台阶 + 墙（4 个方块 / 4 个物品）
28 × 4 = 112 个方块状态、112 个物品模型、112 个战利品表、112 组语言键
```

完整岩石名单：

| 类别 | 岩石 |
|------|------|
| 碎屑沉积 | boulder_conglomerate、conglomerate、sandstone、siltstone、shale、mudstone、claystone |
| 化学/生物化学沉积 | limestone、dolomite、chert、chalk |
| 侵入岩 | granodiorite、gabbro、peridotite |
| 喷出岩 | rhyolite |
| 变质岩 | slate、phyllite、schist、marble、quartzite、gneiss、amphibolite、granulite |
| 构造岩（Phase 2） | fault_breccia、cataclasite、mylonite |
| 接触变质岩（Phase 3） | hornfels、spotted_slate |

---

## 二、目录约定

| 资产 | 路径 | 说明 |
|------|------|------|
| 方块贴图 | `assets/forgeborneodyssey/textures/block/geology/<rock>.png` | 16×16，**统一放 geology 子目录** |
| 方块模型 | `assets/forgeborneodyssey/models/block/geo_<rock>[_stairs/_slab/_wall…].json` | 纹理统一指向 `forgeborneodyssey:block/geology/<rock>` |
| 物品模型 | `assets/forgeborneodyssey/models/item/geo_<rock>[_stairs/_slab/_wall].json` | 父模型指向对应方块模型 |
| 方块状态 | `assets/forgeborneodyssey/blockstates/geo_<rock>[_stairs/_slab/_wall].json` | 注册名 = `geo_<rock>` |
| 战利品表 | **`data/forgeborneodyssey/loot_tables/blocks/geo_<rock>*.json`** | 必须在 `data/` 下，`assets/` 下的战利品表不会被加载 |
| 语言键 | `assets/forgeborneodyssey/lang/{zh_cn,en_us}.json` | `block.forgeborneodyssey.geo_<rock>...` |
| 挖掘标签 | `data/minecraft/tags/blocks/mineable/pickaxe.json` | 主方块 / 楼梯 / 台阶 |
| 墙标签 | `data/minecraft/tags/blocks/walls.json` | `_wall` 变体 |

> ⚠️ 历史坑：早期脚本把 104+ 个 `geo_*` 战利品表写进了 `assets/.../loot_tables/`，
> 游戏完全不会加载，导致所有地质方块掉落为空。现已全部迁到 `data/` 并删除旧文件。

---

## 三、Phase 1–2 资产修复（2026-10-22）

1. **补齐 19 种缺失贴图**
   - 已有独立美术的 17 种岩石（limestone、marble、slate 等）从 `textures/block/*_block.png` 复制到 `textures/block/geology/`，视觉保持不变；
   - 没有美术的 9 种（boulder_conglomerate、claystone、chert、chalk、phyllite、schist、gneiss、amphibolite、granulite）用程序化 16×16 占位贴图生成，风格接近现有贴图（低对比、柔和噪声 + 各自特征纹理）。
2. **234 个方块模型**纹理路径统一改为 `block/geology/<rock>`，不再指向不存在的 `block/<rock>.png`。
3. **104 个战利品表**写入 `data/forgeborneodyssey/loot_tables/blocks/`；台阶表加入 `minecraft:set_count` 逻辑，双台阶正确掉落 2 个。
4. 清理 `assets/` 下放错位置的 112 个 `geo_*` 战利品表。
5. 去掉所有资源 JSON 的 UTF-8 BOM（179 个文件，Minecraft 的 JSON 解析器不认 BOM）。
6. **28 个墙（wall）物品模型**单独引用了旧贴图路径（`block/<rock>`），已改为 `block/geology/<rock>`；此前这些墙在物品栏里显示紫黑（缺失贴图）。
7. 同步更新 `update_geo_models.ps1`（不再映射旧 `_block` 贴图）、`generate_geo_assets.ps1`（战利品表输出到 `data/`）。

---

## 四、Phase 3 资产追增（2026-10-22）

Phase 3 岩浆-变质新增 2 种接触变质岩，沿用同一套自动化流程：

| 岩石 | 中文 | 英文 | 生成方式 |
|------|------|------|----------|
| hornfels | 角岩 | Hornfels | 侵入体接触带 0–3.5 格 |
| spotted_slate | 斑点板岩 | Spotted Slate | 接触带 3.5–11 格 |

- 贴图：`gen_phase3_textures.py` 生成（深灰褐致密角岩 / 灰黑板岩 + 深色斑点）；
- 模型与战利品表：`install_phase3_assets.py` 克隆 `geo_mylonite` 骨架并替换纹理与名称；
- 语言键与标签：同上脚本追加（中英各 8 条、标签 11 条）。

Phase 3 新增资产统计：8 个方块状态、18 个方块模型、8 个物品模型、8 张战利品表、16 条语言键、11 条标签。

---

## 五、校验

```bash
python verify_geo_assets.py
# rocks checked: 28
# distinct geo textures referenced: 28
# ALL CHECKS PASSED
```

校验覆盖：贴图存在且 16×16、模型引用的贴图可解析、方块状态引用的模型存在、物品模型存在、
战利品表存在且可解析（含台阶双掉落逻辑）、`assets/` 无残留战利品表、中英文语言键齐全、挖掘/墙标签齐全。

---

## 六、可行的后续打磨

- 9 张程序化贴图与 Phase 3 的 2 张目前是占位品质，可逐张替换为手绘/更精细的 16×16；
- 可给 `RockClass` 增加“纹理变体”（同一 RockClass 多套贴图，按噪声选取），减少大面积重复感；
- Phase 4 新增矿床方块时沿用同一约定：`geology/<rock>.png` + 自动注册 + `data/` 战利品表。

## 贴图重绘（2026-10-24，v2 → v3）

28 种岩石贴图不再"复制旧图 + 补 9 张"，而是全部程序化重绘，经过两轮迭代：

- **v2（16 px 直出）**：`gen_geo_textures_v2.py`，128 px 生成器（层理/碎屑/片理/条带/矿物斑点按岩类定制）→ LANCZOS 到 16 px → 1 像素颗粒/辉石短划收尾 → 6% 对比度。预览 `_geo_preview/geo_preview_sheet_v2.png`，旧图在 `_geo_preview/backup_v1/`。
- **v3（32 px 渲染 → 16 px 交付，当前使用）**：`gen_geo_textures_v4.py`。渲染固定 32 px，核心是各向异性 fBm（`lat_noise`/`samp_lat`/`aniso_fbm`，沿层理方向拉伸）与 Lambert 光照浮雕（`relief`），再按 16 px 交付（`OUT = 16`）。比 v2 细节更立体、层理不再是规则"条形码"。预览 `_geo_preview/v3_sheet_16.png`，放大样张 `_geo_preview/v3_samples_big.png`，v2 旧图备份在 `_geo_preview/backup_v2/`。

用法：

```bash
python gen_geo_textures_v4.py samples   # 6 张样张
python gen_geo_textures_v4.py all       # 28 张到 _geo_preview/v3_*.png
# 安装：把 _geo_preview/v3_*.png 转 RGBA 覆盖 textures/block/geology/（当前为 16 px 版）
```

切换交付分辨率只改 `OUT`（16 或 32）；若改 32 需同步 `verify_geo_assets.py` 期望尺寸与文档。

## 照片贴图（2026-11-08，v4 试作）

程序化贴图（v3）的"糊"来自噪声本身没有矿物结构。新路线：**真实照片 → 16 px 贴图**，
脚本 `tools/dev/gen_rock_tex_from_photo.py`，源照片放 `tools/dev/rock_src/<rock>/source.jpg`。

处理链：压平光照（除以 σ≈0.4×crop 的自身模糊）→ 去线性梯度 → 亮度统计量拉到目标
（mean/std）→ **面积平均（BOX）** 降到 16 px → gamma/S 曲线 → 可选减色 → 统计量回拉。

关键点：

- **用 BOX 而不是 LANCZOS**：面积平均保住的是真实平均色，颗粒对比度靠后面的
  `--gamma/--contrast` 和统计量回拉补回来；LANCZOS 会在 16 px 上振铃出假边。
- **接缝用"挑窗口"而不是"羽化"**：`--seek` 在整张照片上滑窗，找左右/上下边缘最接得上的
  窗口（先粗搜 40 px，再在候选附近细搜 8 px）。羽化会把颗粒糊掉，实测把内部相邻差从
  0.107 压到 0.052，等于把细节删了一半。搜索同时用 `min_detail` 筛掉"死面窗口"
  （细节太少的面接缝当然好，但做出来是块糊）。
- `--crop` 决定颗粒尺度：`crop/16` = 一个 texel 覆盖的照片像素数。花岗岩类 240 附近
  最合适（≈15 px/texel，正好一两个矿物颗粒）。

首张试作：`granodiorite`，源 `rock_src/granite/source.jpg`（2940×1960），
`--crop 240 --seek` 选中窗口 (2440, 328)，成品 mean=0.596 / std=0.146
（旧程序化版 0.601 / 0.148，亮度统计量对齐）。
预览：`_geo_preview/photo_trial/granodiorite_{preview,wall,cands}.png`，
旧图备份 `_geo_preview/photo_trial/old_granodiorite.png`。

## 原版风格化（2026-11-08，v5 试作）

v4 照片版"颗粒是照片的、皮肤不是原版的"：全彩 200+ 色、1 px 高频噪声，
和原版那种**小调色板 + 2–3 px 同色团**不是一回事（原版 stone 4 色、diorite 6 色、
granite 10 色，均无抖动无渐变，靠色块而不是明暗过渡表达结构）。

因此照片链最后加了一步"调色板化"：

1. `blur_tex(a, 0.5–0.7)`：在 16 px 上先高斯模糊，把 1 px 噪声并成团；
2. `rank01(a, gamma)`：按亮度分位数重排，压掉照片残留的大尺度明暗块（比直接减低频温和，
   不会把对比度打爆）；
3. `palette_auto(a, n, sat, lo, hi)`：**用照片自身的 HSV 色相**生成 n 级色棒
   （lo/hi 是相对平均亮度的最暗/最亮倍率，色棒之间等距），再 `apply_palette` 逐像素最近邻
   落入色棒 → 输出只有 n 个颜色；
4. `despeckle`：去掉孤立的单像素（原版几乎没有 1 px 孤立色）。

**量化后不能再走 `feat_normalize`**，否则调色板会被线性映射洗回连续色。

`granodiorite` 最终参数（已安装）：

```bash
python tools/dev/gen_rock_tex_from_photo.py \
  --src tools/dev/rock_src/granite/source.jpg \
  --crop 240 --crop-px 1640,920 \
  --mean 0.72 --std 0.13 --sat 0.6 --tint 1,0.99,0.97 \
  --palette auto --pal-n 8 --pal-lo 0.62 --pal-hi 1.28 \
  --blur 0 --rank-gamma 0.95 --speckle 0 --sharp 1.0 --sharp-amt 1.6 \
  --out _geo_preview/photo_trial/granodiorite_v7.png
```

成品 mean=0.729 / std=0.140 / 8 色（原版 diorite 0.740/0.136/6，granite 0.451/0.135/10）。
选窗时除了接缝，还按"4×4 块均值的标准差"挑**结构最均匀**的窗口——原版贴图是均匀噪声，
窗口里出现大块黑色矿物团，平铺后就会看出同一个图形的重复。
对照：`_geo_preview/photo_trial/final_v7_{vs_vanilla,real_size}.png`，
`_geo_preview/photo_trial/granodiorite_v7.png`。

### 为什么"小调色板"之后还要锐化（v7）

v5（blur 0.55 + 8 色）色数对了，但用户第一眼仍是"比原版模糊"。量化三个指标才定位到原因
（都在 16×16 上算，亮度归一化后）：

| 指标 | 含义 | v5 | v7 | 原版 diorite |
| --- | --- | --- | --- | --- |
| `lp` | 4×4 块均值的标准差 = 低频（大团块）能量 | 0.056 | **0.034** | 0.035 |
| `adj` | 相邻像素亮度差均值 = 高频（逐像素跳变） | 0.091 | **0.135** | 0.137 |
| `corr` | 相邻像素相关 = 空间相关长度 | +0.68 | **+0.39** | +0.28 |

原版石类贴图几乎是**不相关的白噪声**（corr 0.03–0.6，diorite 只有 0.28），而照片降采样出来
的是一片片相连的矿物团（corr 0.68）——低频多、高频少，眼睛就读成"糊"。
所以正确做法不是模糊，而是**反着来**：`unsharp(a, radius=1.0, amount=1.6)`，只拉 1–2 px
尺度的高频，把矿物团打散成颗粒，同时 `--blur 0`、`--speckle 0` 不要再去孤立像素。
锐化落在量化之前（对连续图做），量化之后不能再动，否则又把调色板洗开。

`--pal-hi/--pal-lo` 收窄到 0.62–1.28 也很重要：色棒跨度太大时，暗部会连成大片，
读起来像阴影而不是颗粒。


## 全部 28 种：批量重做（2026-11-08，photo_v2）

在 v7 的 granodiorite 定稿之后，其余岩性按同一套流程批量重做：

```bash
python tools/dev/fetch_rock_sources.py fetch all --limit 8      # 百度图片抓候选到 rock_src/<rock>/candidates/
# 人工从每个 rock_src/<rock>/candidates/sheet.png 里挑一张，拷成 rock_src/<rock>/source.jpg
python tools/dev/build_geo_photo_textures.py all --install      # 生成 + 覆盖 assets
```

- 每种岩性的参数表在 `tools/dev/build_geo_photo_textures.py` 的 `P` 里（crop / pal_n / mean / std / sat / tint / sharp / amt），
  `mean` 参考改造前的明度，保证 28 种之间的明暗关系不变（白垩最亮、辉长/橄榄岩最暗）。
- **自动收敛**：生成后按 `BAND`（原版石类的 lp / adj / corr 区间）自检，超区间就自动
  加大锐化、加色阶、缩小取样窗重试，最多 4 次，保留最接近区间的那张。
- **色相不跟照片走**：照片打光很容易带偏色（碎屑岩发绿、辉长发蓝），所以调色板的色相/饱和度
  直接取自改造前那版贴图（`_geo_preview/photo_v2/old/<rock>.png`），照片只贡献明暗结构。
- 明暗跨度按这张图自己的亮度 4%/96% 分位数定，固定 0.62–1.28 在低对比岩性（白垩、大理岩）上会塌成一块灰。
- **注意**：`--install` 不带岩性名会重跑全部 28 种（约 20–40 分钟）；只想换某几张就写名字。
- 产物：`_geo_preview/photo_v2/<rock>.png`；改造前的原图备份在 `_geo_preview/photo_v2/old/`。

少数结构极平的岩性（片岩、千枚岩）在原版区间边缘：`lp` 略高或 `adj` 略低，
它们本身就没有颗粒，靠调色板分档已经接近上限；要更"原版"只能换更粗糙的源图。
