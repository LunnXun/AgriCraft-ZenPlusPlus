# 作物脚本 (Plants)

[← 返回 Wiki 首页](./Home.md) | [快速上手](./Getting-Started.md) | [土壤脚本 →](./Soils.md) | [🌐 English](../en_us/Plants.md)

作物系统通过 `mods.agricraft.Plants` 入口类以及五个辅助构建类（`PlantBuilder`、`PlantStack`、`PlantProduct`、`PlantProductModifier`、`PlantCondition`）进行操作，完整覆盖了 AgriCraft JSON 作物格式的所有配置项。

```zenscript
import mods.agricraft.Plants;
```

---

## 1. 静态入口类：`mods.agricraft.Plants`

`Plants` 提供创建/修改作物的构建器入口，以及创建高级物品匹配（`PlantStack`）、产物对象（`PlantProduct`）和生长方块条件对象（`PlantCondition`）的工厂方法。

| 方法签名 | 返回类型 | 说明 |
| :--- | :--- | :--- |
| `Plants.create(String id)` | `PlantBuilder` | 创建一个全新作物（若 `id` 已存在则完全替换原有作物）。`id` 必须为小写字母、数字、`_`、`.`、`-`、`/` 组成的标识符（可选带命名空间，如 `"example:iron_plant"`，不能包含 `".."`）。 |
| `Plants.modify(String id)` | `PlantBuilder` | 修改一个已存在的 JSON 或脚本作物，未设置的字段保留原值。 |
| `Plants.stack(IIngredient ingredient)` | `PlantStack` | 将静态 `IItemStack` 或 `IOreDictEntry` 包装为 `PlantStack`，以便进一步配置 `ignoreMeta`、`useOreDict` 或 `ignoreTags`。 |
| `Plants.product(IIngredient ingredient, int min, int max, double chance, boolean required)` | `PlantProduct` | 创建一个收获产物定义对象（常用于传入 `setProducts(...)`）。 |
| `Plants.product(PlantStack stack, int min, int max, double chance, boolean required)` | `PlantProduct` | 使用自定义匹配规则的 `PlantStack` 创建收获产物定义对象。 |
| `Plants.condition(IIngredient ingredient, int amount, int x1, int y1, int z1, int x2, int y2, int z2)` | `PlantCondition` | 创建一个环境方块条件对象（常用于传入 `setConditions(...)`）。 |
| `Plants.condition(PlantStack stack, int amount, int x1, int y1, int z1, int x2, int y2, int z2)` | `PlantCondition` | 使用自定义匹配规则的 `PlantStack` 创建环境方块条件对象。 |

> [!TIP]
> **内置作物 ID 命名规律**：
> AgriCraft 内置原版作物的 ID 均以 `vanilla:` 开头并以 `_plant` 结尾，例如 `"vanilla:wheat_plant"`、`"vanilla:carrot_plant"`、`"vanilla:potato_plant"`、`"vanilla:nether_wart_plant"`。其他联动 Mod 的内置作物通常为 `<modid>:<name>_plant`（可打开 `config/agricraft/json/defaults` 查看对应 JSON 中的 `"id"` 字段）。

---

## 2. `Plants.create(id)` 的默认值一览

当你调用 `Plants.create("example:my_plant")` 时，新作物的各个字段会初始化为以下默认值：

| 属性分类 | 字段 / 对应方法 | 默认值 | 注意事项 |
| :--- | :--- | :--- | :--- |
| **状态** | `enabled` | `true` | 若设为 `false`，该作物将被禁用且跳过注册表校验。 |
| **显示文本** | `name` | `<id>`（即传入的 ID 字符串） | 建议显式调用 `.name(...)` 设置。 |
| | `seedName` | `"<id> Seeds"` | AgriCraft 生成的动态种子显示名称。 |
| | `description` | `""`（空字符串） | 农业日志（Agricultural Journal）中的描述。 |
| **列表项** | `seeds` (额外种子物品) | 空列表 `[]` | 除了 AgriCraft 自身生成的动态种子外，额外视作该作物种子的物品。 |
| | `soils` (兼容土壤) | **空列表 `[]`** | **极其重要**：新作物默认没有任何土壤！必须调用 `.soil(...)` 添加至少一种有效土壤，否则无法种植到作物架上。 |
| | `products` (收获产物) | 空列表 `[]` | 若不添加产物，收获时将不掉落任何物品。 |
| | `conditions` (附加方块条件) | 空列表 `[]` | 默认无额外周围方块要求。 |
| **环境要求** | `minLight` / `maxLight` | `10` / `16` | 允许种植与生长的光照等级范围（`0 <= min <= max <= 16`）。 |
| **生长与属性** | `tier` | `1` | 作物等级（必须 `>= 0`）。 |
| | `growthChance` | `0.9` | 基础生长概率（`0.0 ~ 1.0`）。 |
| | `growthBonus` | `0.025` | 每点 Growth（生长）属性带来的额外生长概率加成（`0.0 ~ 1.0`）。 |
| | `growthStages` | 跟随 `plantTextures` 数量 | 默认逻辑生长阶段数（可选独立设置为 `1 ~ 64`，与贴图张数解耦）。 |
| | `bonemeal` | `true` | 是否允许被骨粉（以及常规肥料）催熟。 |
| | `weedable` | `false` | 是否允许在该作物上长出杂草。 |
| | `aggressive` | `false` | 是否具有侵略性（向邻近作物架蔓延覆盖）。 |
| | `spreadChance` | `0.1` | 向四周扩散/杂交的基础概率（`0.0 ~ 1.0`）。 |
| | `spawnChance` | `0.0` | 自然生成概率（`0.0 ~ 1.0`）。 |
| **掉落概率** | `grassDropChance` | `0.0` | 破坏杂草时掉落该种子的概率（`0.0 ~ 1.0`）。 |
| | `seedDropChance` | `1.0` | 破坏作物时掉落种子的基础概率（`0.0 ~ 1.0`）。 |
| | `seedDropBonus` | `0.0` | 每级生长阶段对种子掉落概率的额外加成（`0.0 ~ 1.0`）。 |
| **渲染与贴图** | `renderType` | `"hash"` (`#` 字井字形渲染) | 可选 `"hash"` 或 `"cross"`（`X` 字交叉形渲染）。 |
| | `seedTexture` | `"minecraft:items/seeds_wheat"` | 种子物品贴图资源路径（不带 `.png`）。 |
| | `plantTextures` | 原版小麦的 8 个阶段贴图 | `minecraft:blocks/wheat_stage_0` 到 `7`。 |

---

## 3. `PlantBuilder` 方法详解

所有配置方法均支持链式调用（返回 `PlantBuilder` 自身），最后以 `.register()` 结束。

### 3.1 文本与多语言描述

| 方法 | 说明 |
| :--- | :--- |
| `.name(String value)` | 设置作物的默认显示名称（如 `"Iron Plant"`）。 |
| `.seedName(String value)` | 设置种子的默认显示名称（如 `"Iron Seeds"`）。 |
| `.description(String value)` | 设置在农业日志（Journal）中显示的默认描述文本（也可传入本地化键名）。 |
| `.descriptionTranslation(String locale, String value)` | 为特定语言环境（如 `"zh_cn"`、`"en_us"`）添加或覆盖描述翻译。可多次调用以添加多种语言。 |
| `.clearDescriptionTranslations()` | 清空已有的所有多语言描述翻译（在 `modify` 模式下可用于清除原 JSON 自带的翻译表）。 |

**示例**：
```zenscript
Plants.create("example:jade_plant")
    .name("Jade Lotus")
    .seedName("Jade Lotus Seeds")
    .description("A mystical lotus that crystallizes jade.")
    .descriptionTranslation("zh_cn", "能够凝结翡翠的神秘莲花。")
    .descriptionTranslation("ja_jp", "翡翠を結晶化させる神秘的な蓮。")
    .soil("farmland_soil")
    .register();
```

---

### 3.2 种子物品配置 (Seeds)

AgriCraft 会为每一种作物自动生成带 NBT（`agri_seed`）的专属动态种子。如果你希望**原版或其他 Mod 的现成物品**（例如原版小麦种子 `<minecraft:wheat_seeds>`，或者某个矿辞 `<ore:listAllseed>`）也能直接种在作物架上变成该作物，或被种子分析仪识别为该作物，可以通过以下方法添加：

| 方法 | 行为类型 | 说明 |
| :--- | :--- | :--- |
| `.seed(IIngredient ingredient)` | 追加 | 向额外种子列表追加一个物品或矿辞（等同于 `addSeed`）。 |
| `.seed(PlantStack stack)` | 追加 | 向额外种子列表追加一个带匹配选项的 `PlantStack`。 |
| `.addSeed(IIngredient ingredient)` | 追加 | 同 `.seed(ingredient)`。 |
| `.addSeed(PlantStack stack)` | 追加 | 同 `.seed(stack)`。 |
| `.setSeeds(IIngredient... ingredients)` | **替换** | 清空当前的额外种子列表，并替换为传入的一个或多个 `IIngredient`。 |
| `.setSeedStacks(PlantStack... stacks)` | **替换** | 清空当前的额外种子列表，并替换为传入的一个或多个 `PlantStack`。 |
| `.clearSeeds()` | **清空** | 清空所有额外种子物品（只保留 AgriCraft 动态生成的专属种子）。 |

**示例**：
```zenscript
// 允许使用特定 NBT 或忽略特定 Tag 的物品作为种子
Plants.create("example:custom_seed_plant")
    .seed(<minecraft:melon_seeds>)
    .seed(Plants.stack(<minecraft:dye:3>).ignoreMeta(false)) // 可可豆
    .soil("farmland_soil")
    .register();
```

---

### 3.3 收获产物配置 (Products)

配置作物成熟后右键收获时掉落的物品。一种植物可以配置多种产物，各产物按每轮 Gain 判定独立计算概率，不要求概率之和为 `1.0`。

| 方法 | 行为类型 | 参数说明 |
| :--- | :--- | :--- |
| `.product(IIngredient ingredient, int min, int max, double chance, boolean required)` | 追加 | 追加一个收获产物：<br>• `ingredient`: 掉落的物品（`IItemStack`）或矿辞（`IOreDictEntry`）<br>• `min`: 最小掉落数量（必须 `>= 1`）<br>• `max`: 最大掉落数量（必须 `>= min`）<br>• `chance`: 掉落概率（`0.0 ~ 1.0`）<br>• `required`: 是否为必需依赖（若为 `true` 且该物品/矿辞在当前游戏环境中不存在，整株作物会校验失败并自动禁用；若为 `false`，找不到该物品时仅移除该产物，作物仍正常生效）。 |
| `.product(PlantProduct product)` | 追加 | 追加一个由 `Plants.product(...)` 创建的产物对象（支持通过 `.id(...)` 绑定稳定标识）。 |
| `.addProduct(IIngredient ingredient, int min, int max, double chance, boolean required)` | 追加 | 同 `.product(...)`。 |
| `.addProduct(PlantProduct product)` | 追加 | 同 `.product(product)`。 |
| `.setProducts(PlantProduct... products)` | **替换** | 清空当前所有产物，并替换为传入的一个或多个 `PlantProduct` 对象。 |
| `.clearProducts()` | **清空** | 清空所有收获产物。 |
| `.productAt(int index)` | **单项修改** | 按 0 基索引定位已有产物，返回 `PlantProductModifier` 进行单项编辑（对应 JSON / 当前产物列表顺序）。 |
| `.productById(String id)` | **单项修改** | 按稳定产物 `id` 定位已有产物，返回 `PlantProductModifier`。 |
| `.modifyProduct(IIngredient ingredient)` | **单项修改** | 按物品/矿辞精确匹配已有产物，返回 `PlantProductModifier`。 |
| `.modifyProduct(PlantStack stack)` | **单项修改** | 按带 `ignoreMeta` / `ignoreTags` 选项的 `PlantStack` 匹配已有产物，返回 `PlantProductModifier`。 |
| `.setProductChance(int index, double chance)` | **快捷改概率** | 等同于 `.productAt(index).setChance(chance).build()`。 |
| `.setProductChance(String id, double chance)` | **快捷改概率** | 等同于 `.productById(id).setChance(chance).build()`。 |
| `.setProductChance(IIngredient ingredient, double chance)` | **快捷改概率** | 等同于 `.modifyProduct(ingredient).setChance(chance).build()`。 |
| `.setProductChance(PlantStack stack, double chance)` | **快捷改概率** | 等同于 `.modifyProduct(stack).setChance(chance).build()`。 |

#### `PlantProduct` 链式配置与稳定标识 (`id`)

`Plants.product(...)` 返回不可变的 `PlantProduct` 对象，支持链式调整属性并绑定稳定 `id`（需满足 `[a-z0-9_.-]+` 且在同一植物内唯一）：

| `PlantProduct` 方法 | 说明 |
| :--- | :--- |
| `.id(String value)` | 为产物绑定稳定标识（如 `"bonus_iron"`），便于后续脚本定位修改及未来事件修饰器引用。 |
| `.setChance(double value)` | 设置掉落概率（`0.0 ~ 1.0` 的有限数值）。 |
| `.amount(int min, int max)` | 设置最小与最大掉落数量（`1 <= min <= max`）。 |
| `.required(boolean value)` | 设置该产物是否为必需依赖。 |

#### `PlantProductModifier` 单项产物编辑

通过 `.productAt(...)`、`.productById(...)` 或 `.modifyProduct(...)` 获得 `PlantProductModifier`，修改已有植物时无需重建整个产物列表：

| `PlantProductModifier` 方法 | 说明 |
| :--- | :--- |
| `.id(String value)` | 为既有产物补绑或重命名稳定 `id`（须匹配 `[a-z0-9_.-]+` 且同株唯一）。 |
| `.setChance(double value)` | 修改掉落概率（`0.0 ~ 1.0` 的有限数值；`0.0` 表示默认不掉落，`1.0` 表示每轮必掉）。 |
| `.amount(int min, int max)` | 修改最小与最大掉落数量（`1 <= min <= max`）。 |
| `.required(boolean value)` | 修改是否为必需依赖。 |
| `.remove()` | 删除定位到的该项产物（不可与同一次编辑里的其他修改混用）。 |
| `.build()` | 返回所属的 `PlantBuilder`，用于继续链式调用并 `.register()`。 |

> [!IMPORTANT]
> **单项定位与匹配规则**：
> 1. **歧义直接报错**：`modifyProduct(...)` 同时校验物品 ID、Metadata（除非查询方或目标方 `ignoreMeta = true`）以及规范化后的 NBT（忽略 JSON 键顺序，支持 `ignoreTags(...)` 及 `"*"`）。如果命中 **0 条** 或 **2 条及以上**（例如重复产物、不同 NBT 都被通配扫到），本次 `PlantBuilder` 将校验失败并保留原植物，日志会列出命中的索引，提示改用 `productAt(index)`、`productById(id)` 或更精确的 `PlantStack`。
> 2. **严格按调用顺序执行**：单项修改与 `addProduct` / `setProducts` / `clearProducts` 按脚本调用顺序依次执行，因此可以先 `.productAt(0).id("main").build()` 再用 `.productById("main")` 引用。
> 3. **概率为 `0` 的展示顺序与悬停提示**：将产物概率设为 `0.0` 后，该条目默认不会掉落，但仍会保留在 JEI / HEI 与农业日志的可能产物列表中并自动排在所有正概率产物之后；鼠标悬停在 JEI / HEI 与农业日志的产物槽位上时，会直接显示基础掉率（`0%` 标注为「条件 / 脚本解锁」）与单轮产量区间。
> 4. **矿辞产物说明**：当产物使用矿辞（如 `<ore:ingotCopper>`）时，由于实际掉落必须是具体的物品栈，AgriCraft 会选取该矿辞下**第一个注册的成员**作为产出物品。如果你希望固定产出某一个特定 Mod 的铜锭，请直接传入具体的 `<thermalfoundation:material:128>`。

**示例：直接修改已有作物的单项产物概率、补绑标识或移除条目**
```zenscript
// 1. 快捷改概率：不重建整个列表，直接把原版小麦掉落概率改成 0.6
Plants.modify("vanilla:wheat_plant")
    .setProductChance(<minecraft:wheat>, 0.6)
    .register();

// 2. 给既有 JSON 产物补绑 id、改数量与概率，并追加带 id 的额外产物
Plants.modify("vanilla:wheat_plant")
    .modifyProduct(<minecraft:wheat>)
        .id("main_wheat")
        .setChance(0.8)
        .amount(2, 4)
        .build()
    .product(Plants.product(<minecraft:iron_ingot>, 1, 1, 0.25, true).id("bonus_iron"))
    .register();

// 3. 遇到重复物品或仅靠索引区分时，使用 productAt(index) 精确定位并支持 remove()
Plants.modify("example:multi_drop_plant")
    .productAt(1)
        .setChance(0.0)
        .build()
    .productAt(2)
        .remove()
        .build()
    .register();
```

**示例：替换现有作物的全部产物**
```zenscript
Plants.modify("vanilla:wheat_plant")
    .setProducts(
        Plants.product(<minecraft:wheat>, 2, 4, 1.0, true).id("main_wheat"),
        Plants.product(<minecraft:tallgrass:1>, 1, 1, 0.15, false).id("bonus_grass")
    )
    .register();
```

---

### 3.4 土壤要求配置 (Soils)

指定该作物可以种植在哪些土壤（由土壤 ID 标识）上。

| 方法 | 行为类型 | 说明 |
| :--- | :--- | :--- |
| `.soil(String id)` | 追加 | 追加一个兼容的土壤 ID（等同于 `addSoil`）。 |
| `.addSoil(String id)` | 追加 | 追加一个兼容的土壤 ID。 |
| `.setSoils(String... ids)` | **替换** | 清空当前兼容土壤列表，并替换为传入的一个或多个土壤 ID。 |
| `.clearSoils()` | **清空** | 清空所有兼容土壤。 |

> [!WARNING]
> 在脚本中通过 `soil` / `addSoil` / `setSoils` **显式添加**的每个土壤 ID 都必须在土壤注册表中存在（无论是内置 JSON 土壤还是你在脚本中用 `Soils.create(...)` 创建的土壤）。如果引用了不存在的土壤 ID，该次作物操作将校验失败并被跳过！

**常见内置土壤 ID**：
- `"farmland_soil"`（原版耕地）
- `"dirt_soil"` / `"podzol_soil"` / `"grass_soil"` / `"mycelium_soil"` / `"sand_soil"` / `"soul_sand_soil"` / `"gravel_soil"`

---

### 3.5 环境方块条件配置 (Conditions)

许多高阶作物（如矿石作物）需要作物周围（通常是耕地正下方）存在特定方块（如矿石或金属块）才能种植和生长。

| 方法 | 行为类型 | 说明 |
| :--- | :--- | :--- |
| `.condition(IIngredient ingredient, int amount, int minX, int minY, int minZ, int maxX, int maxY, int maxZ)` | 追加 | 追加一个方块环境要求。 |
| `.condition(PlantCondition condition)` | 追加 | 追加一个由 `Plants.condition(...)` 构造的条件对象。 |
| `.addCondition(IIngredient ingredient, int amount, int minX, int minY, int minZ, int maxX, int maxY, int maxZ)` | 追加 | 同 `.condition(...)`。 |
| `.addCondition(PlantCondition condition)` | 追加 | 同 `.condition(condition)`。 |
| `.setConditions(PlantCondition... conditions)` | **替换** | 清空当前所有方块条件，并替换为传入的 `PlantCondition` 列表。 |
| `.clearConditions()` | **清空** | 移除该作物的所有附加方块条件（例如让原本需要矿块垫底的作物无需矿块即可生长）。 |

#### 坐标偏移量 `(minX, minY, minZ)` ~ `(maxX, maxY, maxZ)` 详解

坐标原点 `(0, 0, 0)` 是**作物架（Crop Sticks）所在的方块位置**：
- `Y = -1` 是作物架正下方的**土壤（耕地）**位置。
- `Y = -2` 是**土壤正下方第 1 格**的位置（即 AgriCraft 经典的“耕地下方垫矿石/金属块”位置！）。
- `amount` 表示在 `[minX..maxX, minY..maxY, minZ..maxZ]` 构成的立方体区域内，至少需要存在多少个匹配的方块（要求 `1 <= amount <= 区域总格数`）。即使传入的起止坐标顺序反了（例如 `x1 > x2`），构建器也会自动取 `min` 和 `max`。

**常见坐标范例**：
```zenscript
// 范例 A：经典垫块 —— 要求土壤正下方 1 格 (0, -2, 0) 必须是铁块（或 blockIron 矿辞下的任意方块）
.condition(<ore:blockIron>, 1, 0, -2, 0, 0, -2, 0)

// 范例 B：范围计数 —— 要求作物周围 3x3（与土壤同一水平面 Y=-1）内至少有 4 格水或指定方块
.condition(<minecraft:gold_block>, 4, -1, -2, -1, 1, -2, 1)

// 范例 C：移除现有 JSON 作物的垫块需求
Plants.modify("Resource:diamond_plant")
    .clearConditions()
    .register();
```

---

### 3.6 光照、生长、等级与掉落属性

| 方法 | 参数要求 | 说明 |
| :--- | :--- | :--- |
| `.minLight(int value)` | `0 <= minLight <= maxLight <= 16` | 允许种植和生长的最低光照等级（默认 `10`）。 |
| `.maxLight(int value)` | `0 <= minLight <= maxLight <= 16` | 允许种植和生长的最高光照等级（默认 `16`；蘑菇类喜阴作物可设为 `12` 等）。 |
| `.growthChance(double value)` | `0.0 ~ 1.0` | 每次随机刻的基础生长概率（默认 `0.9`）。 |
| `.growthBonus(double value)` | `0.0 ~ 1.0` | 每点 `Growth` 基因属性提供的额外生长概率（默认 `0.025`）。 |
| `.growthStages(int stages)` | `1 ~ 64` | 显式设置该植物的默认逻辑生长阶段数，与 `plantTextures` 贴图张数解耦（例如 8 张贴图配 20 阶段；未设置时沿用贴图张数）。 |
| `.bonemeal(boolean value)` | `true` / `false` | 是否允许对作物使用骨粉或常规催熟肥料（默认 `true`）。 |
| `.tier(int value)` | `>= 0` | 作物等级（默认 `1`）。 |
| `.weedable(boolean value)` | `true` / `false` | 是否会长杂草（默认 `false`）。 |
| `.aggressive(boolean value)` | `true` / `false` | 是否具有侵略性（默认 `false`）。 |
| `.spreadChance(double value)` | `0.0 ~ 1.0` | 向邻近双作物架传播/杂交的基础概率（默认 `0.1`）。 |
| `.spawnChance(double value)` | `0.0 ~ 1.0` | 自然生成概率（默认 `0.0`）。 |
| `.grassDropChance(double value)` | `0.0 ~ 1.0` | 清理杂草时掉落该种子的概率（默认 `0.0`）。 |
| `.seedDropChance(double value)` | `0.0 ~ 1.0` | 破坏作物时掉落种子的基础概率（默认 `1.0`）。 |
| `.seedDropBonus(double value)` | `0.0 ~ 1.0` | 每个生长阶段对种子掉落概率的额外加成（默认 `0.0`）。 |
| `.enabled(boolean value)` | `true` / `false` | 启用或禁用该作物（默认 `true`）。若在 `modify` 中设为 `false`，可彻底禁用某个内置 JSON 作物。 |
| `.keepDataOnTrowel(boolean value)` | `true` / `false` | 覆写园艺铲（Trowel）移栽时是否保留单株 `customData`、持续修饰器与状态提示（未设置时回退全局配置，默认 `false`）。 |
| `.onPlant(...)` / `.onInteract(...)` / `.onFertilize(...)` / `.onGrowthCheck(...)` / `.onGrown(...)` / `.onHarvestPrepare(...)` / `.onHarvested(...)` / `.onRemove(...)` | 对应事件回调 | 注册仅针对该作物的运行时事件回调（详见 [作物事件与修饰器](./Crop-Events.md)）。 |

---

### 3.7 渲染与贴图配置 (Rendering & Textures)

AgriCraft Zen++ 支持为作物配置自定义的种子贴图以及 **1 到 64 帧**的作物方块贴图，并支持通过 `.growthStages(int)` 或运行时单株修饰器将**逻辑生长阶段数与贴图张数彻底解耦**。

| 方法 | 参数要求 | 说明 |
| :--- | :--- | :--- |
| `.renderType(String value)` | `"hash"` 或 `"cross"`（不区分大小写） | 设置作物在作物架上的渲染模型类型：<br>• `"hash"`: `#` 字形四面井字渲染（类似原版小麦）<br>• `"cross"`: `X` 字形交叉渲染（类似原版花朵/树苗） |
| `.seedTexture(String value)` | 资源 ID（不带 `.png`） | 单独设置 AgriCraft 动态种子的物品贴图，例如 `"agricraft:items/seed_iron"`。 |
| `.plantTextures(String... textures)` | 1 ~ 64 个资源 ID（不带 `.png`） | 单独设置作物从幼苗到成熟的渲染贴图帧。未显式调用 `.growthStages(int)` 时，默认以贴图张数作为基准阶段数；若逻辑阶段数与贴图张数不同，渲染会自动按比例映射（`0 → 第 0 帧`、成熟 `→ 最后一帧`），不会发生取模回绕。 |
| `.texture(String seedTexture, String... plantTextures)` | 1 个种子贴图 + 1 ~ 64 个阶段贴图 | 快捷方法：同时设置 `.seedTexture(seedTexture)` 和 `.plantTextures(plantTextures)`。 |

> [!IMPORTANT]
> **贴图资源 ID 与解耦规则**：
> 1. 必须包含命名空间（格式为 `namespace:path`），仅包含小写字母、数字、`_`、`.`、`-`、`/`。
> 2. **不要带 `assets/` 前缀，也不要带 `.png` 后缀**！
>    - 错误写法：`"assets/example/textures/blocks/crop_0.png"` 或 `"example:blocks/crop_0.png"`
>    - 正确写法：`"example:blocks/crop_0"`（对应资源包或 Resource Loader 中的 `assets/example/textures/blocks/crop_0.png`）。
> 3. 所有需要显示的贴图仍须在启动期声明并完成图集拼接；运行时如需对单株动态调整阶段总数或显式指定贴图帧，详见 [作物事件与修饰器](./Crop-Events.md#5-动态生长阶段进度换算与贴图解耦)。
> 4. 在 `modify(id)` 中单独调用 `.renderType("cross")` 或 `.seedTexture(...)` **不会**覆盖原有的阶段贴图。
> 5. 农业日志（Seed Journal）中的阶段预览图标会自动按贴图帧数展示并上限采样为 16 格，不会因高阶段数或大量贴图溢出书页。

**示例：创建一个只有 4 个生长阶段的交叉渲染花卉作物**
```zenscript
Plants.create("example:blue_rose_plant")
    .name("Blue Rose")
    .seedName("Blue Rose Seeds")
    .soil("farmland_soil")
    .renderType("cross")
    .texture(
        "example:items/seed_blue_rose",
        "example:blocks/blue_rose_stage_0",
        "example:blocks/blue_rose_stage_1",
        "example:blocks/blue_rose_stage_2",
        "example:blocks/blue_rose_stage_3"
    )
    .product(<minecraft:dye:4>, 1, 2, 1.0, true)
    .register();
```

---

## 4. `PlantStack` 高级物品匹配

当你需要精细控制种子、产物、方块条件或土壤变体对 **Metadata（子 ID / 耐久）**、**NBT 标签**或**矿辞转换**的匹配行为时，可以使用 `Plants.stack(IIngredient)` 创建 `PlantStack`：

| `PlantStack` 方法 | 默认行为 | 说明 |
| :--- | :--- | :--- |
| `.ignoreMeta(boolean value)` | 若物品带通配符 `<mod:item:*>` 则默认为 `true`，否则为 `false` | 是否在匹配时忽略物品的 Metadata。 |
| `.useOreDict(boolean value)` | 传入 `IOreDictEntry` 时恒为 `true`；传入 `IItemStack` 时默认为 `false` | 是否启用矿辞等效匹配。 |
| `.ignoreTags(String... keys)` | 空列表 `[]` | 在匹配 NBT 时忽略指定的顶层 NBT 键名（例如 `.ignoreTags("Damage", "RepairCost")` 或 `.ignoreTags("*")` 忽略所有 NBT）。不能传入 `null`。 |

**示例**：
```zenscript
val specialSeed = Plants.stack(<minecraft:wheat_seeds>.withTag({quality: 5}))
    .ignoreMeta(false)
    .ignoreTags("display");

Plants.create("example:quality_wheat")
    .seed(specialSeed)
    .soil("farmland_soil")
    .product(Plants.product(specialSeed, 1, 2, 1.0, true))
    .register();
```
