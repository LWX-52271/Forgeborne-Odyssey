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
