# Work In Progress (`[WIP]`) Features

本文件记录 **AgriCraft Zen++** 中尚未完成最终实机验收、暂不保证在所有运行环境下正常生效的功能（`[WIP]`）。以下条目在正式移除 `[WIP]` 标记前请勿在生产整合包中强依赖。

---

## 1. `[WIP]` 园艺铲全局配置项写入与加载（`ItemTrowel` in `config.cfg`）

- **涉及配置项**（`config/agricraft/config.cfg` → `tools` 分类）：
  - `B:"Enable Trowel"`（代码默认 `true`）
  - `I:"Trowel Debuff"`（代码默认 `1`）
  - `B:"Trowel Preserve Script Data"`（代码默认 `false`）
- **当前状态**：`[WIP]` — 单元测试（`ItemTrowelConfigTest`）已通过，但实机专用服环境下尚未确认可靠生效，暂不保证 `config.cfg` 中能够稳定生成或覆写上述全局开关。
- **已验收可用的替代方案**：
  - 植物级 ZenScript 配置 `.keepDataOnTrowel(true / false)` 已通过专用服 + 双客户端联机验收，可正常控制单株 `customData`、持续修饰器、动态阶段状态与提示在园艺铲移植时的保留/清空行为；
  - 园艺铲默认 `trowelDebuff = 1` 下的扣阶与成熟锁解除行为已通过联机验收。
- **后续排查线索**（供日后继续修复时参考）：
  - 核对真实 Forge / Cleanroom 启动生命周期中 `ItemTrowel` 类初始化（`AgriItems.getInstance()`）与 `CoreHandler.preInit()` / `CoreHandler.init()` 调用 `AgriCore.getConfig().load()` / `save()` 的先后顺序，确认是否因旧版 `config.cfg` 已存在或注册晚于首轮加载/保存而未写盘。
