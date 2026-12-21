# 夏朝村民与变体：Blockbench 管线

- `xia_villager*.bbmodel`：Blockbench 工程（现有 25 条动画：基础 7 条 idle 2.5s / idle2 6s / walk 1.0s / work 1.5s / strike 0.75s / sleep 6s / duck 1.6s；P1 4 条 talk / sit / eat / carry；P3 变体步态 walk_elder / walk_child / walk_warrior 与变体待机 idle_elder / idle_woman / idle_potter / idle_warrior / idle_child；P4 2 条 hurt 0.5s / greet 1.0s 并按 P4 重做 sleep；P5 2 条 warm 3s / fan 3s；变体几何共用这些动画，Java 侧按变体挑）。`xia_anim_v2.js` 重写基础七条，`xia_anim_p1.js` 追加 P1 四条，`xia_anim_p3.js` 追加 P3 八条，`xia_anim_p4.js` 追加 P4 两条并重写 sleep，`xia_anim_p5.js` 追加 P5 两条；在 Blockbench 里用 `node tools/dev/bb_run.mjs <脚本>` 运行，保存用 `bb.mjs save_project`，导出用 `bb.mjs export_animation`。
- `gen_variants.py`：从 `base_geo.json` 派生变体的 spec（骨骼+立方体+每面 UV）与贴图，写完在 `D:/tmp` 下生成 `spec_<key>.json` 与 `xia_villager_<key>.png`（脚本内路径是绝对路径，历史遗留，重跑时把输出改到本目录即可）。
- `paint_var.py`：按 spec 的手工图集矩形填色（参数：atlas json / 输出 png / 尺寸 128 或 256），负责麻布织格、皮革斑、五官与各变体专属涂装。
- `gen_geo.py`：spec → Bedrock `geo.json`（`emit` / `roundtrip` / `cmp` 三个子命令）。几何导出用它，不走 Blockbench 的多 tab `export_model`——多 tab 时 `Group.all` 是全局状态，骨骼树会嵌套重复。
- `build_v2.js` / `atlas_uv128b.js`：在 Blockbench 里按 spec 重建几何、导出逐面 UV 矩形的脚本。

已知约定：geo 的 X 轴在导出时对 spec 做镜像（Blockbench 约定），上/下面用负 `uv_size` + 右下角 uv。`gen_geo.py cmp` 已对基础版、族长、武士三份 Blockbench 导出做过零差异验证。
