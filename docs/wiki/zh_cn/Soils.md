# 土壤脚本 (Soils)

[← 作物脚本](./Plants.md) | [返回 Wiki 首页](./Home.md) | [突变脚本 →](./Mutations.md) | [🌐 English](../en_us/Soils.md)

在 AgriCraft 中，**土壤（Soil）**定义了一类可以放置作物架或供特定作物生长的底座方块集合。每种土壤都有一个唯一 ID（如 `"farmland_soil"`）以及一个或多个**变体方块（Variants）**。

通过 `mods.agricraft.Soils` 与 `SoilBuilder`，你可以在启动期创建全新的自定义土壤，或向已有土壤中增删变体方块。

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants; // 若需要使用 Plants.stack(...) 精细控制变体匹配
```

---

## 1. 静态入口类：`mods.agricraft.Soils`

| 方法签名 | 返回类型 | 说明 |
| :--- | :--- | :--- |
| `Soils.create(String id)` | `SoilBuilder` | 创建一个全新土壤（若 `id` 已存在则完全替换该土壤）。`id` 必须为小写字母、数字、`_`、`.`、`-`、`/` 组成的标识符（可选带命名空间，如 `"example:rich_soil"` 或 `"custom_soil"`，不能包含 `".."`）。 |
| `Soils.modify(String id)` | `SoilBuilder` | 修改一个已存在的 JSON 或脚本土壤，未设置的字段与原有变体列表均会保留。 |

---

## 2. `Soils.create(id)` 的默认值与校验规则

调用 `Soils.create(id)` 时，新土壤具有以下初始状态：

| 字段 | 默认值 | 校验规则与注意事项 |
| :--- | :--- | :--- |
| `id` | 传入的 `id` | 供作物 `.soil(id)` 引用。 |
| `name` | 传入的 `id` | 土壤在 WAILA/HWYLA、提示框或日志中的默认显示名称。 |
| `enabled` | `true` | 是否启用该土壤。 |
| `variants` | **空列表 `[]`** | **重要（2.19.1+ 修复）**：新创建的土壤默认没有任何变体（**不会**隐式包含泥土 `minecraft:dirt`）。你**必须至少添加一个有效的方块变体**，否则该土壤在提交应用时会因 `Soil must contain at least one variant` 而被跳过！ |

---

## 3. `SoilBuilder` 方法详解

所有方法均支持链式调用，最后必须调用 `.register()` 提交。

| 方法签名 | 行为类型 | 说明 |
| :--- | :--- | :--- |
| `.name(String value)` | 设置属性 | 设置土壤的显示名称（不可为 `null`）。 |
| `.enabled(boolean value)` | 设置属性 | 启用或禁用该土壤。 |
| `.variant(IIngredient ingredient)` | 追加 | 向该土壤追加一个方块物品或矿辞变体（等同于 `addVariant`）。 |
| `.variant(PlantStack stack)` | 追加 | 向该土壤追加一个由 `Plants.stack(...)` 包装的带匹配规则的变体。 |
| `.addVariant(IIngredient ingredient)` | 追加 | 同 `.variant(ingredient)`。 |
| `.addVariant(PlantStack stack)` | 追加 | 同 `.variant(stack)`。 |
| `.setVariants(IIngredient... ingredients)` | **替换** | 清空该土壤原有的所有变体，并替换为传入的一个或多个 `IIngredient`。 |
| `.setVariantStacks(PlantStack... stacks)` | **替换** | 清空该土壤原有的所有变体，并替换为传入的一个或多个 `PlantStack`。 |
| `.clearVariants()` | **清空** | 清空所有变体（注意：清空后必须在注册前重新添加至少一个变体，否则校验不通过）。 |
| `.register()` | 提交 | 完成构建并提交该土壤操作。 |

---

## 4. 关键细节：方块状态（Metadata）与矿辞变体

### 4.1 带有状态变化的方块（如耕地湿润度）
在 Minecraft 1.12.2 中，像原版耕地（`minecraft:farmland`）这样的方块在干湿状态变化时会有不同的方块 Metadata（`0` 到 `7`）。
- 如果你直接写 `.variant(<minecraft:farmland>)`（默认 `meta = 0, ignoreMeta = false`），那么只有完全干燥（`meta = 0`）的耕地才会被识别为该土壤，湿润耕地反而会失效！
- **解决方法**：使用通配符 `<minecraft:farmland:*>`，或者使用 `Plants.stack(<minecraft:farmland>).ignoreMeta(true)`，以忽略方块状态带来的 Metadata 差异：

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants;

Soils.create("example:all_farmland_soil")
    .name("Universal Farmland")
    .variant(Plants.stack(<minecraft:farmland>).ignoreMeta(true))
    .register();
```

### 4.2 区分具有相同 ID 但不同子类型的方块（如泥土 vs 灰化土/砂土）
相反，对于原版泥土（`minecraft:dirt:0`）、砂土（`minecraft:dirt:1`）和灰化土（`minecraft:dirt:2`），它们共用 `minecraft:dirt` 这一个方块 ID：
- 如果你只希望接受普通泥土而不接受灰化土，直接传入 `.variant(<minecraft:dirt:0>)`（默认 `ignoreMeta = false`），它就只会精确匹配普通泥土。

### 4.3 使用矿辞作为土壤变体与 JEI 轮播
你可以直接将包含方块的矿辞（`IOreDictEntry`）作为土壤变体传入：
- 在世界中，该矿辞下的**所有方块成员**都会被识别为有效土壤。
- 在 **JEI** 的作物产物与杂交突变界面中，底座土壤槽位会自动**轮播展示**该土壤下的所有候选方块！

---

## 5. 常用示例

### 示例 1：创建下界岩/末地石专属土壤
```zenscript
import mods.agricraft.Soils;

Soils.create("example:nether_stone_soil")
    .name("Nether Stone Soil")
    .variant(<minecraft:netherrack>)
    .variant(<minecraft:magma>)
    .register();

Soils.create("example:end_soil")
    .name("End Stone Soil")
    .variant(<ore:endstone>) // 匹配原版末地石及任何注册了 endstone 矿辞的方块
    .register();
```

### 示例 2：向原版耕地土壤追加其他 Mod 的自定义耕地
如果你安装了带有自定义耕地但未默认加入 `farmland_soil` 的 Mod，无需逐个修改上百个作物的 JSON，只需用 `Soils.modify("farmland_soil")` 把新耕地追加进去，所有使用 `farmland_soil` 的作物都会立刻支持该耕地：

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants;

Soils.modify("farmland_soil")
    // 保留原有的变体，追加新的变体（忽略湿润度 Meta）
    .addVariant(Plants.stack(<minecraft:grass_path>).ignoreMeta(true))
    .register();
```

### 示例 3：彻底替换某个内置土壤的方块列表
```zenscript
import mods.agricraft.Soils;

// 将 gravel_soil 替换为只允许黑曜石和基岩
Soils.modify("gravel_soil")
    .name("Hardened Soil")
    .setVariants(<minecraft:obsidian>, <minecraft:bedrock>)
    .register();
```
