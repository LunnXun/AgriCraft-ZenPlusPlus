# AgriCraft Zen++ Wiki

[🌐 English](../en_us/Home.md) | [双语总入口 / Root Index](../Home.md)

欢迎来到 **AgriCraft Zen++** 官方 Wiki！

**AgriCraft Zen++** 是基于 [Refitbench/AgriCraft](https://github.com/Refitbench/AgriCraft) (Minecraft 1.12.2) 的增强分支，专门为整合包作者与高级玩家引入了完整的 **CraftTweaker (ZenScript)** 启动期脚本支持，并改进了 JSON 配置管理、种植条件校验以及 JEI 交互展示。

---

## 目录导航

| 页面 | 内容简介 |
| :--- | :--- |
| **[快速上手 (Getting Started)](./Getting-Started.md)** | 安装前置、启动加载流程、JSON 只读与全脚本模式配置，以及第一个完整脚本示例。 |
| **[作物脚本 (Plants)](./Plants.md)** | `mods.agricraft.Plants`、`PlantBuilder`、`PlantStack`、`PlantProduct`、`PlantProductModifier` 与 `PlantCondition` 的完整方法参考、默认值表及用法。 |
| **[土壤脚本 (Soils)](./Soils.md)** | `mods.agricraft.Soils` 与 `SoilBuilder` 的完整方法参考，如何创建新土壤、修改内置土壤与配置变体方块。 |
| **[突变脚本 (Mutations)](./Mutations.md)** | `mods.agricraft.Mutations` 与 `MutationBuilder` 的完整方法参考，以及内置 JSON 突变的稳定 ID 推导规则。 |
| **[肥料脚本 (Fertilizers)](./Fertilizers.md)** | `mods.agricraft.Fertilizers` 与 `FertilizerBuilder` 的完整方法参考，自定义催熟与突变触发物品。 |
| **[作物事件与修饰器 (Crop Events)](./Crop-Events.md)** | 全局 `mods.agricraft.Crops` 与植物级事件回调、单株 `customData`、具名修饰器、动态生长阶段与贴图映射、环境/附近玩家查询及 HWYLA/TOP 状态提示。 |
| **[进阶机制与实战示例 (Advanced & Examples)](./Advanced-and-Examples.md)** | 物品与矿辞匹配细节、列表增删改顺序、加载器事务与容错回滚、贴图与联机同步，以及综合实战示例集。 |
| **[开发者指南 (Developer Guide)](./Developer-Guide.md)** | 本地构建与 IDEA 导入（Java 25 + Java 8 工具链）、双层注册表架构解析、如何新增 ZenScript 方法及单元测试指南。 |

---

## ZenScript 核心入口速览

在 `.zs` 脚本中，你可以通过以下五个入口类来管理 AgriCraft 的所有核心数据与运行时作物事件：

```zenscript
import mods.agricraft.Plants;
import mods.agricraft.Soils;
import mods.agricraft.Mutations;
import mods.agricraft.Fertilizers;
import mods.agricraft.Crops;
```

| 入口类 | 支持的操作 | 作用范围 |
| :--- | :--- | :--- |
| `mods.agricraft.Plants` | `create(id)`, `modify(id)`, `stack(...)`, `product(...)`, `condition(...)` | 创建或修改作物定义（种子、产物、生长条件、光照、贴图及植物级事件回调） |
| `mods.agricraft.Soils` | `create(id)`, `modify(id)` | 创建或修改作物可生长的土壤及其匹配的方块变体 |
| `mods.agricraft.Mutations` | `create(id)`, `modify(id)` | 创建或修改双亲杂交突变配方及突变概率 |
| `mods.agricraft.Fertilizers` | `create(id)` | 注册运行时预设肥料适配器（催熟、是否允许触发突变、消耗量、粒子效果） |
| `mods.agricraft.Crops` | `onPlant`, `onInteract`, `onFertilize`, `onGrowthCheck`, `onGrown`, `onHarvestPrepare`, `onHarvested`, `onRemove` | 注册全局作物事件回调（在植物级回调之前执行） |

> [!IMPORTANT]
> 所有 Builder（构建器）链式调用结束后，**必须调用 `.register()`** 才会提交更改。每个 Builder 实例只能调用一次 `.register()`。

---

## 分支核心特性亮点

1. **原生 ZenScript 定义与修改**：无需手动维护冗长的 JSON 文件，即可在 `scripts/` 中直接用 ZenScript 创建新植物、土壤、杂交突变和自定义肥料，或者按需覆写现有 JSON 数据中的某几个字段。
2. **非破坏性 JSON 管理**：仅当 `config/agricraft/json` 目录**完全不存在**时才会解压默认 JSON。一旦目录生成，你的修改、格式化甚至删除整个 `defaults` 子目录都会被永久保留，不会在下次启动时被强制写回或还原。
3. **精确的物品、NBT 与矿辞支持**：
   - 输入端（种子识别、土壤方块、环境方块条件、肥料物品）完整支持具体物品（含 Meta / NBT / 忽略指定 Tag）与矿辞（`IOreDictEntry`，匹配该矿辞下的所有成员）。
   - JEI 界面会自动轮播展示所有满足条件的土壤变体与矿辞环境方块。
4. **严格的种植校验**：在作物架上种植或使用园艺铲（Trowel）移栽时，会立即校验土壤、光照、附加方块条件和顶部空间；不满足条件时拒绝种植且**不会吞掉种子或清空园艺铲**。
5. **1 ~ 64 动态生长阶段与贴图解耦**：启动期可通过 `.growthStages(int)` 或最多 64 帧贴图配置基准阶段数，运行时亦可通过单株持续修饰器动态调整有效阶段数（含成熟锁、惩罚绝对步数、缩减无损换算、自动比例贴图映射与可选显式渲染帧覆盖）。
6. **安全的事务与容错机制**：按 CraftTweaker Loader 原子提交操作；单个定义若参数不合法会被跳过并保留原有定义，不会导致整个游戏崩溃。
