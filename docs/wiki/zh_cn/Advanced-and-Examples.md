# 进阶机制与实战示例 (Advanced & Examples)

[← 肥料脚本](./Fertilizers.md) | [返回 Wiki 首页](./Home.md) | [开发者指南 →](./Developer-Guide.md) | [🌐 English](../en_us/Advanced-and-Examples.md)

本页深入讲解 **AgriCraft Zen++** 的底层列表操作顺序、物品与矿辞（OreDict）在输入与输出端的差异、种植条件强制校验、CraftTweaker 加载器事务与容错回滚机制，并提供可直接用于整合包开发的综合实战示例。

---

## 1. 列表操作的执行顺序（追加、替换与清空）

在 `PlantBuilder` 和 `SoilBuilder` 中，所有涉及列表的属性（种子 `seed`、产物 `product`、土壤 `soil`、环境条件 `condition`、土壤变体 `variant`）都提供三类操作方法：

| 操作类型 | 作物 (`PlantBuilder`) 方法 | 土壤 (`SoilBuilder`) 方法 | 作用 |
| :--- | :--- | :--- | :--- |
| **追加 (Append)** | `seed` / `addSeed`<br>`product` / `addProduct`<br>`soil` / `addSoil`<br>`condition` / `addCondition` | `variant` / `addVariant` | 在当前列表末尾追加一项。 |
| **替换 (Replace)** | `setSeeds` / `setSeedStacks`<br>`setProducts`<br>`setSoils`<br>`setConditions` | `setVariants` / `setVariantStacks` | 清空之前的列表内容，并替换为本次传入的数组。 |
| **清空 (Clear)** | `clearSeeds`<br>`clearProducts`<br>`clearSoils`<br>`clearConditions` | `clearVariants` | 将当前列表完全清空。 |

**核心规则**：这些列表操作会**严格按照你在链式调用中书写的先后顺序**依次执行！
- 如果你在同一个 Builder 中先调用 `.seed(A)`，紧接着调用 `.setSeeds(B)`，再调用 `.addSeed(C)`，最终列表中包含的是 `[B, C]`（因为中间的 `setSeeds` 清空了 `A`）。
- 在 `modify(id)` 模式下，初始列表是原作物/土壤已有的列表：
  - 直接调用 `addProduct(...)` 会在原有产物基础上**追加**新产物。
  - 调用 `setProducts(...)` 或 `clearProducts().addProduct(...)` 则会**抹掉**原有产物并换上新产物。

---

## 2. 物品栈 (`IItemStack`) 与矿辞 (`IOreDictEntry`) 匹配规则

### 2.1 仅支持静态 Ingredient
AgriCraft 的数据模型需要将物品定义序列化并在服务端与客户端之间同步。因此，传入脚本的所有 `IIngredient` 必须是：
- **静态 `IItemStack`**（例如 `<minecraft:wheat_seeds>`、`<minecraft:dye:15>`、`<minecraft:iron_ingot>.withTag({...})`、`<minecraft:farmland:*>`）
- **静态 `IOreDictEntry`**（例如 `<ore:blockIron>`、`<ore:ingotCopper>`）

> [!CAUTION]
> **不支持动态 Ingredient**：
> 任何带有 CraftTweaker **Transformer**（如 `.reuse()`、`.transformDamage()`）、条件谓词（`.only(...)`）或合并的多物品或运算（`<itemA> | <itemB>`）在 `.register()` 解析时都会被拒绝！如果需要匹配多个不同物品，请分别多次调用 `.seed(...)` / `.variant(...)` 或将它们注册到同一个矿辞中。

### 2.2 输入端 vs 输出端的矿辞行为差异

AgriCraft Zen++ 针对矿辞（`<ore:...>`）在**输入匹配**与**产出掉落**两端做了严谨区分：

| 使用场景 | 属于输入还是输出？ | 传入 `<ore:xxx>` 时的实际行为 | JEI 显示行为 |
| :--- | :--- | :--- | :--- |
| **作物额外种子** (`seed`) | 输入匹配 | 该矿辞下的**所有成员物品**均可作为该作物的种子种下或分析。 | 显示代表种子与 AgriCraft 动态种子。 |
| **土壤变体** (`variant`) | 输入匹配 | 该矿辞下的**所有方块成员**在世界中均被识别为有效土壤。 | **自动轮播**该土壤下的所有有效候选方块。 |
| **环境方块条件** (`condition`) | 输入匹配 | 在指定区域内，只要属于该矿辞的方块总数达到 `amount` 即满足条件（支持混搭，如 1 个铁块 + 1 个特定同矿辞方块）。 | **自动轮播**该矿辞下的所有有效方块（数量显示为 `amount`）。 |
| **肥料物品** (`Fertilizers.item`) | 输入匹配 | 该矿辞下的**所有成员物品**均可作为该肥料施放。 | — |
| **收获产物** (`product`) | **具体输出** | 收获掉落必须是具体的 `ItemStack`，因此会固定产出该矿辞中**第一个注册的成员物品**。 | 显示该矿辞第一个注册的成员物品。 |

> [!TIP]
> 如果整合包中安装了多个提供铜锭的 Mod（如热力膨胀、沉浸工程、林业），为了避免收获产物因 Mod 加载顺序不同而变动，建议在 `.product(...)` 中直接指定具体的物品 ID（如 `<thermalfoundation:material:128>`），而在 `.condition(...)` 和 `.soil(...)` 中大胆使用矿辞（如 `<ore:blockCopper>`）。

---

## 3. 严格的种植与移栽校验机制 (2.19.1+)

在 AgriCraft Zen++ 中，当玩家尝试将种子**种入作物架（Crop Sticks）**，或者使用**园艺铲（Trowel）移栽作物**时，服务端与客户端会立即强制校验该作物的全部生长要求：

1. **兼容土壤**：作物架正下方（`Y - 1`）的方块必须属于该作物 `.soil(...)` 列表中的某一种有效土壤。
2. **光照范围**：作物架位置的实际光照等级必须满足 `minLight <= light <= maxLight`。
3. **所有附加方块条件**：作物 `.condition(...)` 中的每一条环境方块要求（包括指定坐标区域内的方块类型与数量 `amount`）都必须同时满足。
4. **顶部空间**：作物架正上方不能被阻挡。

如果以上任意一条不满足：
- **拒绝种植/移栽**，并在状态栏向玩家提示具体的不满足原因（土壤不符、光照不足/过强、缺少环境方块等）。
- **绝不吞物品**：失败的尝试**不会消耗玩家手中的种子**，也**不会清空园艺铲中已铲起的作物**。

---

## 4. 加载器事务、错误回滚与执行机制

为了保证整合包脚本的稳定性，AgriCraft Zen++ 实现了一套跨越所有四个领域（`Soils`、`Plants`、`Mutations`、`Fertilizers`）的**事务协调器（`ScriptTransactionCoordinator`）**：

1. **按 Loader 原子提交**：
   - CraftTweaker 的每个 `ScriptLoader` 对应一个独立事务。
   - 如果某个 Loader 在执行过程中**被中止（Aborted）、加载失败，或者记录了任何一条 ZenScript 运行时/编译错误（`logError`）**，该 Loader 中提交的所有土壤、作物、突变和肥料操作都会被**整体丢弃回滚**，以防止半成品脚本污染注册表。
2. **单条定义独立校验与隔离**：
   - 在成功完成的 Loader 内部，所有操作按脚本执行顺序依次应用。
   - 如果某一条具体的 `create` 或 `modify` 定义在校验时失败（例如：`minLight > maxLight`、概率超出 `0..1`、引用了不存在的土壤 ID、或者 `modify` 了一个不存在的 ID）：
     - AgriCraft 会在 `crafttweaker.log` 和游戏日志中输出详细的警告信息（包含出错的**脚本文件名与行号**！）。
     - **仅跳过这一条无效操作**，并完整保留该 ID 之前已有的有效定义（原 JSON 数据或前序成功脚本的数据），不会影响后续其他正常作物的注册。
3. **`/ct syntax` 语法检查安全**：
   - 执行 `/ct syntax` 命令时，系统只做语法检查，不会向注册器提交任何实际的农业操作。
4. **启动后冻结**：
   - 一旦启动期的注册表构建与肥料应用完成，协调器即关闭（`close()`）。此后任何迟到的调用都会被忽略并记录警告。

---

## 5. 自定义贴图与多人联机指南

1. **贴图文件存放位置**：
   - 当你在脚本中指定 `.texture("mypack:items/seed_ruby", "mypack:blocks/ruby_0", "mypack:blocks/ruby_1", "mypack:blocks/ruby_2", "mypack:blocks/ruby_3")` 时：
   - 对应的 PNG 贴图应当放置在资源包或 **Resource Loader** 的以下路径：
     - `resources/mypack/textures/items/seed_ruby.png`
     - `resources/mypack/textures/blocks/ruby_0.png` ~ `ruby_3.png`
2. **动态生长阶段数（1 ~ 16 阶）**：
   - `plantTextures` 传入了多少张贴图，该作物在游戏内就拥有多少个生长阶段（支持 `1` 到 `16` 个阶段）。例如传入 4 张贴图，作物就只需生长 3 次即可达到 100% 成熟度（第 4 阶段）。
3. **多人游戏（Server & Client）同步要求**：
   - 虽然服务端在玩家进服时会自动将最终的 `AgriSoil`、`AgriPlant`、`AgriMutation` 数据通过网络包同步给客户端（缓存于客户端的 `config/agricraft/cache/json`），但**贴图注册（Texture Atlas Stitching）和肥料适配器注册必须在客户端启动阶段完成**。
   - 因此，请务必确保**服务端和客户端拥有完全一致的 `scripts/*.zs` 脚本文件与贴图资源**。

---

## 6. 综合实战示例集 (Cookbook)

### 实战一：打造一套完整的“下界烈焰合金”农业生产链

这个剧本演示了如何从零创建下界专属土壤、两阶新矿石作物（带多语言描述、自定义阶段贴图、矿辞方块底座要求、带 NBT 的副产物）、杂交突变链以及烈焰粉专属催熟肥料：

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants;
import mods.agricraft.Mutations;
import mods.agricraft.Fertilizers;

// ==========================================
// 1. 定义专属土壤：灵魂熔岩土
// ==========================================
Soils.create("netherpack:magma_soul_soil")
    .name("Magma Soul Soil")
    .variant(<minecraft:magma>)
    .variant(<minecraft:soul_sand>)
    .register();

// ==========================================
// 2. 定义一阶作物：余烬草 (Ember Grass) - 4 个生长阶段
// ==========================================
Plants.create("netherpack:ember_grass_plant")
    .name("Ember Grass")
    .seedName("Ember Grass Seeds")
    .description("A fiery grass that thrives on magma and soul sand in dim environments.")
    .descriptionTranslation("zh_cn", "在昏暗环境下生长于岩浆块或灵魂沙上的炽热草本植物。")
    .soil("netherpack:magma_soul_soil")
    .minLight(0)
    .maxLight(15)
    .tier(2)
    .growthChance(0.8)
    .growthBonus(0.03)
    .bonemeal(false) // 禁止普通骨粉催熟
    .renderType("cross")
    .texture(
        "minecraft:items/seeds_melon",
        "minecraft:blocks/nether_wart_stage_0",
        "minecraft:blocks/nether_wart_stage_1",
        "minecraft:blocks/nether_wart_stage_1",
        "minecraft:blocks/nether_wart_stage_2"
    )
    .product(<minecraft:blaze_powder>, 1, 2, 0.8, true)
    .product(<minecraft:gunpowder>, 1, 3, 0.5, false)
    .register();

// ==========================================
// 3. 定义二阶作物：烈焰金莲 (Blazing Gold Lotus)
//    要求下方垫金块，产出金粒与带特殊 NBT 的金锭
// ==========================================
val pureGoldIngot = <minecraft:gold_ingot>.withTag({
    display: {
        Name: "§6Blazing Pure Gold Ingot",
        Lore: ["§7Crystallized from Blazing Gold Lotus"]
    },
    Purity: 100
});

Plants.create("netherpack:blazing_gold_plant")
    .name("Blazing Gold Lotus")
    .seedName("Blazing Gold Seeds")
    .description("Absorbs gold from beneath the magma soil.")
    .descriptionTranslation("zh_cn", "从熔岩土壤下方的金块中汲取黄金精华。")
    .soil("netherpack:magma_soul_soil")
    // 要求土壤正下方 1 格 (0, -2, 0) 必须有 1 个 blockGold 矿辞方块
    .condition(<ore:blockGold>, 1, 0, -2, 0, 0, -2, 0)
    .minLight(7)
    .maxLight(16)
    .tier(4)
    .growthChance(0.6)
    .growthBonus(0.025)
    .bonemeal(false)
    .product(<minecraft:gold_nugget>, 2, 6, 1.0, true)
    .product(Plants.product(pureGoldIngot, 1, 1, 0.25, true))
    .register();

// ==========================================
// 4. 配置杂交突变路线
// ==========================================
// 地狱疣 + 仙人掌 -> 余烬草 (40% 概率)
Mutations.create("netherpack:ember_grass_mutation")
    .child("netherpack:ember_grass_plant")
    .parents("vanilla:nether_wart_plant", "vanilla:cactus_plant")
    .chance(0.4)
    .register();

// 余烬草 + 胡萝卜 -> 烈焰金莲 (20% 概率)
Mutations.create("netherpack:blazing_gold_mutation")
    .child("netherpack:blazing_gold_plant")
    .parents("netherpack:ember_grass_plant", "vanilla:carrot_plant")
    .chance(0.2)
    .register();

// ==========================================
// 5. 配置专属烈焰肥料（可催熟并触发突变）
// ==========================================
Fertilizers.create("netherpack:blaze_fertilizer")
    .item(<minecraft:blaze_powder>)
    .growthTick()
    .canTriggerMutation(true)
    .consume(1)
    .particle("bonemeal")
    .register();
```

---

### 实战二：批量平衡与改造内置原版作物

如果你在制作高难度专家包，想要批量调整原版内置作物的生长速率、关闭骨粉催熟并调整部分突变概率：

```zenscript
import mods.agricraft.Plants;
import mods.agricraft.Mutations;

// 将所有基础粮食作物设为禁止骨粉催熟，并降低基础生长概率
val basicCrops as string[] = [
    "vanilla:wheat_plant",
    "vanilla:carrot_plant",
    "vanilla:potato_plant",
    "vanilla:beet_root_plant"
];

for cropId in basicCrops {
    Plants.modify(cropId)
        .bonemeal(false)
        .growthChance(0.5)
        .growthBonus(0.02)
        .register();
}

// 让甘蔗作物也可以直接种在普通耕地上，并增加糖作为副产物
Plants.modify("vanilla:sugarcane_plant")
    .addSoil("farmland_soil")
    .addProduct(<minecraft:sugar>, 1, 2, 0.5, false)
    .register();

// 降低西瓜和南瓜的杂交突变概率
Mutations.modify("minecraft:melon_mutation")
    .chance(0.25)
    .register();

Mutations.modify("minecraft:pumpkin_mutation")
    .chance(0.25)
    .register();
```

---

## 7. 常见报错排查表 (Troubleshooting)

当脚本定义未生效时，请打开游戏目录下的 `crafttweaker.log`，搜索 `[AgriCraft]` 查看具体原因：

| `crafttweaker.log` 警告信息 | 原因分析 | 解决方案 |
| :--- | :--- | :--- |
| `Cannot modify missing plant/soil/mutation: <id>` | 调用了 `modify(id)`，但该 `id` 既不在 JSON 中，也没有在前面的脚本里 `create`。 | 检查 ID 拼写（如原版植物是 `vanilla:wheat_plant`，原版突变是 `minecraft:carrot_mutation`），或改用 `create(id)`。 |
| `Unknown soil: <soil_id>` | 作物通过 `.soil(...)` 显式引用了一个不存在的土壤 ID。 | 检查土壤 ID 是否拼写正确（内置耕地为 `"farmland_soil"`），或者确保 `Soils.create("<soil_id>")` 没有因为缺少变体而校验失败。 |
| `Soil must contain at least one variant` | `Soils.create(id)` 没有添加任何 `.variant(...)`，或者 `modify` 时清空了变体却没加新变体。 | 为该土壤添加至少一个有效的 `.variant(<block>)`。 |
| `Mutation/Fertilizer id must be a namespaced lowercase identifier...` | 突变或肥料的 ID 没有带命名空间（`:`），或包含了大写字母/`..`。 | 将 ID 改为全小写的 `namespace:path` 格式，例如 `"mypack:my_mutation"`。 |
| `Expected a texture resource id without .png: <value>` | 贴图路径末尾带了 `.png`，或者缺少命名空间（`:`），或者包含大写字母。 | 去掉 `.png` 后缀并加上命名空间，如 `"mypack:blocks/crop_0"`。 |
| `Only static IItemStack and IOreDictEntry inputs are supported` | 传入了 `null`、带有 `.reuse()` 等 Transformer 的物品，或 `<itemA> \| <itemB>` 组合 Ingredient。 | 改用单一静态 `<mod:item:meta>` 或 `<ore:dictName>`。 |
| `Invalid condition amount or range` | `.condition(...)` 中的 `amount < 1`，或者 `amount` 大于坐标范围 `(maxX-minX+1)*(maxY-minY+1)*(maxZ-minZ+1)` 的总方块格数。 | 确保 `amount` 不超过设定立方体区域内的总格数。 |
| `Discarded AgriCraft ZenScript operations from failed loader ...` | 当前 CraftTweaker 加载器中有其他脚本报了语法或运行时 Error，触发了整批事务回滚。 | 先修复 `crafttweaker.log` 中的 `ERROR` 级别脚本错误。 |

### 其他常见兼容性问题

- **安装了 VintageFix 导致启动或运行崩溃**：如果整合包中安装了 [VintageFix](https://www.curseforge.com/minecraft/mc-mods/vintagefix)，请在其配置文件中关闭 `mixin.mod_opts.agricraft`（与上游 Refitbench/AgriCraft 要求一致）。
