# Forgeborne Odyssey 项目约定

中文交流。先查目标路径状态和源码，保留已有修改、未跟踪文件及历史基线，不清理工作区。除非另有要求，用户负责实测，不启动客户端、服务端或 Forge 游戏测试。

## 夏都建筑

- 先读 `docs/XIA_CAPITAL_HANDOFF.md`。按需查 `docs/XIA_SOURCE_INDEX.md`、`docs/PROJECT_INDEX.md`、相关方法或最新验收。避免全库状态、全历史及长日志。
- 核对坐标、邻接、共用方法、注册与陈设，保留布局、原通道及非目标建筑。专用构件每朝向一个长方体碰撞箱。近看柱础、梁檐、转角、门窗与陈设。
- 入口 `tools/dev/xia/xia.ps1 --stage 阶段名`。接续用 `--summary`，失败看 `--diagnose`。迭代选 `--quick`、`--preview-changed` 或 `--incremental`，长任务等结果，按里程碑汇报。
- 交付前 `--full` 看总览及重点、可疑近景，修正后重跑。审图后才用 `--release` 打包一次，已有包用 `--verify-existing`。保留双种子、全城屋面和悬空、通道陈设、模型资源、同机位和包内蓝图检查，不放宽标准。工具缺失按 `docs/XIA_PIPELINE.md` 恢复或做等价离线核验。
- 更新简短交接，另追加历史。交付成品、对照页与重要差异，避免重复贴图。离线结果不证明实机碰撞、光照、寻路、入住或性能。
