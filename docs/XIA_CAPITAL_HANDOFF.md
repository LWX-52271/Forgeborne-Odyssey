# 夏都接续 · 0.1.19 正式收尾完成

2026-12-21 用户确认 repair5 实测通过。已完成 [S0～S9 收尾](XIA_CAPITAL_CLOSEOUT_PLAN.md) 中获授权的工作。**等待用户下一条任务。未启动 0.2.0。**

[正式 JAR](../build/libs/final119/forgeborneodyssey-0.1.19.jar) · [验收与维护](XIA_CAPITAL_ACCEPTANCE.md) · [29 组对照](../tools/dev/out/xia_capital/pipeline/final119/compare.html) · [成品报告](../tools/dev/out/xia_capital/pipeline/final119/report.json) · [历史](XIA_CAPITAL_HISTORY.md) · [工具](XIA_PIPELINE.md) · [源码定位](XIA_SOURCE_INDEX.md)

SHA-256 `4e9b7cd55da01d5dc6f7f95587aff29dbb752da14407681d96005500da1e5618`。使用 build/libs/final119 的成品。build/libs 根目录同名包是历史版本，勿覆盖或混装。正式包与 repair5 只有版本和构建时间不同，代码、资源和两份蓝图一致。需要接续时先用 `tools/dev/xia/xia.ps1 --stage final119 --summary`。维护另建阶段，保留 repair4、repair5 和正式版。

旧城不自动重建。保护区边缘矿物、结构截断、旧物品模板缺失引用及性能采样见验收记录。Git 索引和历史基线保持原状，未提交、打标签、推送或对外发布。所有 Git 写操作及后续版本须另行授权。
