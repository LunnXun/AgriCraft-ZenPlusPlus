# 突变脚本 (Mutations)

[← 土壤脚本](./Soils.md) | [返回 Wiki 首页](./Home.md) | [肥料脚本 →](./Fertilizers.md) | [🌐 English](../en_us/Mutations.md)

在 AgriCraft 中，**突变（Mutation）**定义了两株相邻的亲本作物（Parent 1 与 Parent 2）在中间的双层作物架（Cross-Crop Sticks）上杂交出子代作物（Child）的配方及成功概率。

在原版 AgriCraft 的 JSON 中，突变文件没有独立的 `id` 字段，导致很难按 ID 定向修改或禁用某一条突变。**AgriCraft Zen++ 为所有突变引入了稳定的命名空间 ID**，并通过 `mods.agricraft.Mutations` 与 `MutationBuilder` 提供创建与修改支持。

```zenscript
import mods.agricraft.Mutations;
```

---

## 1. 静态入口类：`mods.agricraft.Mutations`

| 方法签名 | 返回类型 | 说明 |
| :--- | :--- | :--- |
| `Mutations.create(String id)` | `MutationBuilder` | 创建一个全新杂交突变配方（若 `id` 已存在则替换该突变）。<br>**注意**：突变的 `id` **必须包含命名空间**（格式为 `namespace:path`，全部小写字母、数字、`_`、`.`、`-`、`/`，不能包含 `".."`），例如 `"example:iron_mutation"`。 |
| `Mutations.modify(String id)` | `MutationBuilder` | 根据稳定 ID 修改一个已存在的 JSON 突变或前序脚本突变，未设置的字段保留原值。 |

---

## 2. `Mutations.create(id)` 的默认值与必填项

调用 `Mutations.create(id)` 时，各字段的初始状态如下：

| 字段 | 默认值 | 校验要求 |
| :--- | :--- | :--- |
| `id` | 传入的 `id` | **必须带命名空间**（如 `"mypack:rose_gold_mutation"`）。 |
| `child` | `null` | **必填**：子代作物的 Plant ID（该作物在应用突变时必须已存在于作物注册表中）。 |
| `parent1` / `parent2` | `null` / `null` | **必填**：通过 `.parents(parent1, parent2)` 一次性指定两个亲本的 Plant ID（均必须存在于作物注册表中）。 |
| `chance` | `0.5` (`50%`) | 杂交触发时的突变成功概率（`0.0 <= chance <= 1.0`）。 |
| `enabled` | `true` | 是否启用该突变（设为 `false` 可禁用突变）。 |

---

## 3. `MutationBuilder` 方法详解

所有方法均支持链式调用，最后必须调用 `.register()` 提交。

| 方法签名 | 参数要求 | 说明 |
| :--- | :--- | :--- |
| `.child(String id)` | 非空作物 ID 字符串 | 设置杂交产出的子代作物 ID（如 `"example:iron_plant"`）。 |
| `.parents(String parent1, String parent2)` | 两个非空作物 ID 字符串 | 设置杂交所需的两株亲本作物 ID（顺序无关，例如 `"vanilla:wheat_plant", "vanilla:carrot_plant"`）。 |
| `.chance(double value)` | `0.0 ~ 1.0` | 设置杂交突变的成功概率（如 `0.25` 表示 25%）。 |
| `.enabled(boolean value)` | `true` / `false` | 启用或禁用该突变配方。 |
| `.register()` | 无 | 完成构建并提交该突变操作。 |

---

## 4. 内置 JSON 突变的稳定 ID 推导规则

由于 AgriCraft 默认生成的 JSON 突变文件（位于 `config/agricraft/json/defaults/<目录>/mutations/<文件名>.json`）内部没有 `"id"` 字段，AgriCraft Zen++ 会根据 JSON 文件的**相对路径**自动为其推导一个固定的命名空间 ID，方便你在 `Mutations.modify(id)` 中直接引用！

### 推导规则：
1. 取 `mutations/` 目录的**上一级目录名**作为命名空间（转为全小写）：
   - 如果上一级目录是 `vanilla`，命名空间自动映射为 **`minecraft`**。
   - 如果上一级目录以 `mod_` 开头（如 `mod_Botania`、`mod_Thaumcraft`），则去掉 `mod_` 前缀并转为全小写（如 **`botania`**、**`thaumcraft`**）。
   - 如果路径中没有 `mutations/` 目录，则默认命名空间为 **`agricraft`**。
2. 取 JSON **文件名去掉 `.json` 后缀**作为路径部分。
3. 拼接为 `<命名空间>:<文件名>`。

### 常见内置突变 ID 对照表

| JSON 相对路径 | 自动推导的突变 ID (`Mutations.modify(...)` 使用) |
| :--- | :--- |
| `vanilla/mutations/carrot_mutation.json` | `"minecraft:carrot_mutation"` |
| `vanilla/mutations/potato_mutation.json` | `"minecraft:potato_mutation"` |
| `vanilla/mutations/melon_mutation.json` | `"minecraft:melon_mutation"` |
| `vanilla/mutations/pumpkin_mutation.json` | `"minecraft:pumpkin_mutation"` |
| `vanilla/mutations/sugarcane_mutation.json` | `"minecraft:sugarcane_mutation"` |
| `vanilla/mutations/dandelion_mutation.json` | `"minecraft:dandelion_mutation"` |
| `vanilla/mutations/poppy_mutation.json` | `"minecraft:poppy_mutation"` |
| `mod_Botania/mutations/botania_black_mutation.json` | `"botania:botania_black_mutation"` |
| `resource/mutations/iron_mutation.json` | `"resource:iron_mutation"` |

---

## 5. 常用示例

### 示例 1：为自定义作物添加杂交突变链
```zenscript
import mods.agricraft.Mutations;

// 第一阶：小麦 + 胡萝卜 -> 铜作物 (50% 概率，使用默认 chance 也行)
Mutations.create("mypack:copper_mutation")
    .child("mypack:copper_plant")
    .parents("vanilla:wheat_plant", "vanilla:carrot_plant")
    .chance(0.5)
    .register();

// 第二阶：铜作物 + 马铃薯 -> 铁作物 (25% 概率)
Mutations.create("mypack:iron_mutation")
    .child("mypack:iron_plant")
    .parents("mypack:copper_plant", "vanilla:potato_plant")
    .chance(0.25)
    .register();
```

### 示例 2：修改内置 JSON 突变的概率或亲本
```zenscript
import mods.agricraft.Mutations;

// 提高原版胡萝卜突变的成功概率到 90%
Mutations.modify("minecraft:carrot_mutation")
    .chance(0.9)
    .register();

// 更改植物魔法黑色神秘花突变的亲本要求
Mutations.modify("botania:botania_black_mutation")
    .parents("vanilla:poppy_plant", "vanilla:brown_mushroom_plant")
    .chance(0.4)
    .register();
```

### 示例 3：禁用某个现有的内置突变
如果你不希望玩家通过杂交获得某种作物（例如要求只能通过地牢宝箱或合成获取该种子），可以直接禁用对应的突变：

```zenscript
import mods.agricraft.Mutations;

Mutations.modify("minecraft:melon_mutation")
    .enabled(false)
    .register();
```
