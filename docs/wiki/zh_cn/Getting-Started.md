# 快速上手 (Getting Started)

[← 返回 Wiki 首页](./Home.md) | [🌐 English](../en_us/Getting-Started.md)

本页介绍如何安装 **AgriCraft Zen++**、理解脚本与 JSON 的加载顺序、管理本地 JSON 配置文件，并编写你的第一个 ZenScript 农业脚本。

---

## 0. 环境准备与开发工具推荐

本教程强烈建议使用 [Visual Studio Code](https://code.visualstudio.com/) 配合扩展 **ZenScript IntelliSense** 编写脚本，可以大幅减少工作量和反复翻阅 Wiki 的次数。

*如果你已经安装了本模组并且成功启动游戏，可以跳过以下安装说明：*

- **安装方式**：使用本分支发布的 `agricraft-<version>.jar`（如 `agricraft-2.20.0.jar`）直接**替换**原有的 AgriCraft 模组文件。`InfinityLib`、`AgriCore` 与 `AgriPlants` 已内置打包，**无需**单独下载 `InfinityLib`。
- **Minecraft 版本**：`1.12.2`（支持标准 Forge Java 8，或兼容的 Cleanroom 环境）。
- **强制依赖**：[CraftTweaker](https://www.curseforge.com/minecraft/mc-mods/crafttweaker/files/8051578)，推荐最低可用版本为 `1.12-4.1.20.711`（本模组基于该版本进行开发和测试）。
- **强烈推荐的辅助模组**：
  - [ProbeZS](https://github.com/friendlyhj/ProbeZS)：用于在启动游戏后导出 `.dzs` 类型声明文件，配合 VS Code 的 **ZenScript IntelliSense** 插件即可获得 `mods.agricraft.*` 所有类和方法的自动补全与参数提示！
  - [Resource Loader](https://www.curseforge.com/minecraft/mc-mods/resource-loader)：用于方便地加载自定义作物与种子的贴图材质（`resources/<namespace>/textures/...`）。

> [!IMPORTANT]
> **VintageFix 兼容性必读**：
> 如果整合包中安装了 [VintageFix](https://www.curseforge.com/minecraft/mc-mods/vintagefix)，**请务必在其配置文件中关闭 `mixin.mod_opts.agricraft`**（继承自上游 Refitbench/AgriCraft 的要求），否则可能导致游戏崩溃。

> [!WARNING]
> **联机与服务端同步须知**：
> AgriCraft Zen++ 的脚本属于**启动期（Startup）配置**，不支持在游戏运行时通过 `/ct reload` 动态重载。
> 在多人游戏中，**服务端与客户端必须安装相同版本的 Mod、相同的 `.zs` 脚本文件以及相同的自定义贴图资源**。

---

## 1. 启动与加载顺序

游戏启动时，AgriCraft Zen++ 按以下顺序构建注册表：

```
1. 读取本地 JSON 配置 (config/agricraft/json)
       ↓
2. CraftTweaker 执行 .zs 脚本，记录所有已提交 (.register()) 的操作
       ↓
3. 按顺序应用脚本操作：
   (1) 土壤 (Soils)  →  (2) 作物 (Plants)  →  (3) 突变 (Mutations)
       ↓
4. 构建最终的 AgriApi 注册表与材质图集 (Texture Atlas)
       ↓
5. 应用肥料 (Fertilizers) 脚本并锁定注册器
```

正因为**土壤先于作物应用、作物先于突变应用**，你可以在同一个 `.zs` 脚本中先创建一种新土壤，接着创建生长在该土壤上的新作物，最后为该作物配置杂交突变，无需担心定义顺序报错！

---

## 2. JSON 配置文件机制（重要改进）

在原版 AgriCraft 中，删除或修改默认 JSON 往往会在下次启动时被重新生成或覆盖。**AgriCraft Zen++ 彻底重构了这一行为**：

1. **仅首次生成默认配置**：只有当 `config/agricraft/json` 目录**完全不存在**时，Mod 才会解压内置的默认 JSON 文件。
2. **完全只读，保留删改**：一旦 `config/agricraft/json` 目录存在，AgriCraft 对它就是只读的：
   - 你对 JSON 文件的修改和排版格式会被原样保留。
   - 你删除的单个 JSON 文件或子目录**不会被自动恢复**。
   - 旧版的 `Enable JSON Writeback` 配置项已废弃。
   - 脚本中通过 `create` 或 `modify` 定义的数据在内存中生效，**不会**写回 `config/agricraft/json/defaults` 目录。
3. **如何开启“纯脚本（Script-Only）”模式**：
   - 如果你希望清空所有内置植物与突变、完全用 ZenScript 从零编写，只需保留 `config/agricraft/json` 文件夹本身，并删除其下的 `defaults` 子目录（建议保留 `soils` 或在脚本中自行创建所需土壤）。空的 `json` 目录同样会被保留，不会触发默认文件解压。
4. **如何重置回默认 JSON**：
   - 想要重新生成所有内置默认配置，只需在启动游戏前**删除整个 `config/agricraft/json` 文件夹**即可。
5. **联机缓存隔离**：
   - 客户端接收自服务端的同步 JSON 数据现存放在独立的 `config/agricraft/cache/json` 目录中，绝不会污染你本地的 `config/agricraft/json` 定义。

---

## 3. 第一个完整示例：如何用 ZS 自定义第一株作物

在你的游戏目录下创建 `scripts/agricraft_demo.zs`，写入以下内容：

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants;
import mods.agricraft.Mutations;
import mods.agricraft.Fertilizers;

// 1. 创建一个自定义富集土壤（接受铁块或砂土作为耕地底座）
Soils.create("demo:iron_rich_soil")
    .name("Iron-Rich Soil")
    .variant(<minecraft:iron_block>)
    .variant(<minecraft:dirt:1>)
    .register();

// 2. 创建一株长在该土壤上的铁作物
Plants.create("demo:iron_plant")
    .name("Ferrous Crop")
    .seedName("Ferrous Seeds")
    .description("A metallic crop that extracts iron from rich soil.")
    .descriptionTranslation("zh_cn", "从富铁土壤中汲取铁元素的金属作物。")
    .seed(<minecraft:melon_seeds>)
    .soil("demo:iron_rich_soil")
    . soil("farmland_soil") // 同时允许在普通耕地上种植
    .condition(<ore:blockIron>, 1, 0, -2, 0, 0, -2, 0) // 要求作物正下方第 2 格有铁块
    .product(<minecraft:iron_ingot>, 1, 2, 0.75, true)
    .product(<minecraft:iron_nugget>, 2, 5, 1.0, true)
    .growthChance(0.85)
    .growthBonus(0.025)
    .tier(2)
    .register();

// 3. 修改原版小麦，提高其基础生长概率
Plants.modify("vanilla:wheat_plant")
    .growthChance(0.95)
    .register();

// 4. 添加杂交突变：小麦 + 胡萝卜 -> 铁作物
Mutations.create("demo:iron_plant_mutation")
    .child("demo:iron_plant")
    .parents("vanilla:wheat_plant", "vanilla:carrot_plant")
    .chance(0.35)
    .register();

// 5. 让金粒可以当作能触发突变的肥料使用
Fertilizers.create("demo:gold_nugget_fertilizer")
    .item(<minecraft:gold_nugget>)
    .growthTick()
    .canTriggerMutation(true)
    .consume(1)
    .particle("bonemeal")
    .register();
```

### `create(id)` 与 `modify(id)` 的核心区别

| 方法 | 目标 ID 不存在时 | 目标 ID 已存在时（来自 JSON 或前序脚本） |
| :--- | :--- | :--- |
| **`create(id)`** | 使用显式默认值创建一个全新定义。 | **完全替换**原有的同名定义（未在 Builder 中设置的字段全部重置为默认值，而不是合并）。 |
| **`modify(id)`** | 报错并跳过该操作（日志记录 `Cannot modify missing ...`）。 | **增量修改**：仅更新你在 Builder 中调用的字段，其余所有未提及的字段（包括本地化翻译、原土壤、原贴图等）全部原样保留。 |

---

## 下一步阅读

- 深入了解作物的所有属性、方块条件坐标计算与贴图设置：[作物脚本 (Plants)](./Plants.md)
- 查看如何管理土壤变体：[土壤脚本 (Soils)](./Soils.md)
- 查看突变配置与内置突变 ID 规则：[突变脚本 (Mutations)](./Mutations.md)
- 查看自定义肥料配置：[肥料脚本 (Fertilizers)](./Fertilizers.md)
- 查看矿辞/NBT 规则、容错机制与更多复杂剧本：[进阶机制与实战示例 (Advanced & Examples)](./Advanced-and-Examples.md)
