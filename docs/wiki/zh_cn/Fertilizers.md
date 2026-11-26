# 肥料脚本 (Fertilizers)

[← 突变脚本](./Mutations.md) | [返回 Wiki 首页](./Home.md) | [进阶机制与实战示例 →](./Advanced-and-Examples.md) | [🌐 English](../en_us/Fertilizers.md)

在 AgriCraft 中，**肥料（Fertilizer）**是运行时注册到 `AgriApi.getFertilizerRegistry()` 的物品适配器（Adapter），而不像作物、土壤、突变那样来自 JSON 文件。

通过 `mods.agricraft.Fertilizers` 与 `FertilizerBuilder`，你可以将任意静态物品或矿辞注册为 AgriCraft 肥料，并控制它是否能触发双层作物架的跨作物杂交突变、每次成功施放消耗的数量以及粒子效果。

```zenscript
import mods.agricraft.Fertilizers;
```

---

## 1. 静态入口类：`mods.agricraft.Fertilizers`

由于肥料是运行时适配器而非 JSON 数据，因此仅提供 `create(id)` 方法：

| 方法签名 | 返回类型 | 说明 |
| :--- | :--- | :--- |
| `Fertilizers.create(String id)` | `FertilizerBuilder` | 创建一个肥料适配器定义。<br>**注意**：肥料的 `id` **必须包含命名空间**（格式为 `namespace:path`，全部小写字母、数字、`_`、`.`、`-`、`/`，不能包含 `".."`），例如 `"example:gold_fertilizer"`。 |

---

## 2. 默认值、必填项与匹配优先级

调用 `Fertilizers.create(id)` 时，各字段的初始状态如下：

| 字段 / 方法 | 默认值 | 是否必填 / 规则 |
| :--- | :--- | :--- |
| `id` | 传入的 `id` | **必填**，且必须包含命名空间（如 `"mypack:magic_dust"`）。若多次使用相同 `id` 注册，后注册的定义会注销并替换前一个同名定义。 |
| `.item(IIngredient)` | `null` | **必填**：必须指定一个有效的静态 `IItemStack` 或 `IOreDictEntry`。 |
| `.growthTick()` | `false` | **必填**：必须显式调用 `.growthTick()` 以启用 AgriCraft 标准作物催熟逻辑，未调用此方法的构建器在 `.register()` 时会被判定为无效并跳过。 |
| `.canTriggerMutation(boolean)` | `false` | 是否允许对**空的双层作物架（Cross-Crop Sticks）**使用该肥料以直接触发一次杂交/蔓延判定。 |
| `.consume(int)` | `1` | 每次**成功**对作物施放肥料后扣除的物品数量（必须 `>= 1`；创造模式玩家不消耗；若目标作物拒绝接受该肥料或已成熟，则不会消耗物品）。 |
| `.particle(String)` | `"bonemeal"` | 施放成功时播放的客户端粒子预设。当前版本仅支持 `"bonemeal"`（原版骨粉绿星粒子，不区分大小写）。 |

### 匹配优先级（极其有用！）
脚本注册的肥料适配器会在**原版骨粉适配器和其他 Mod 内置肥料适配器之后**注册，因此在 AgriCraft 的适配器栈中拥有**最高匹配优先级**！
- 这意味着你甚至可以对原版骨粉 `<minecraft:dye:15>` 注册一个脚本肥料，从而覆盖原版骨粉在 AgriCraft 作物上的默认行为（例如：让骨粉每次消耗 2 个，或者强制允许骨粉触发杂交突变）。
- 如果两个不同的脚本肥料匹配了同一个物品，后注册的肥料优先生效（日志中会输出一条重叠提示警告）。

---

## 3. `FertilizerBuilder` 方法详解

所有方法均支持链式调用，最后必须调用 `.register()` 提交。

| 方法签名 | 参数要求 | 说明 |
| :--- | :--- | :--- |
| `.item(IIngredient ingredient)` | 静态 `IItemStack` 或 `IOreDictEntry` | 设置作为肥料的物品或矿辞（不可为 `null`，不支持带 Transformer 或条件谓词的动态 Ingredient）。 |
| `.growthTick()` | 无 | **必调方法**：声明该肥料执行 AgriCraft 作物生长催熟刻逻辑。 |
| `.canTriggerMutation(boolean value)` | `true` / `false` | 设置该肥料是否能触发双层作物架的杂交突变（默认为 `false`）。 |
| `.consume(int amount)` | 正整数 (`>= 1`) | 设置每次成功施放后消耗的物品数量（默认为 `1`）。 |
| `.particle(String value)` | `"bonemeal"` | 设置施放成功时的粒子效果预设（默认为 `"bonemeal"`）。 |
| `.register()` | 无 | 完成构建并提交该肥料操作。 |

> [!NOTE]
> **与作物 `.bonemeal(boolean)` 属性的关系**：
> 当一株作物的 `.bonemeal(false)` 被设为禁用催熟时，默认情况下它会拒绝无法触发突变的普通骨粉类肥料；而若肥料开启了 `.canTriggerMutation(true)`（或者根据 AgriCraft 的 `bonemeal` 配置规则），则不仅可以对普通作物使用，还能对着双层作物架右键加速杂交！

---

## 4. 常用示例

### 示例 1：创建可触发杂交突变的高级魔法肥料
在许多整合包中，原版骨粉被禁止触发高阶作物催熟或突变，作者可以制作一种专门用于农业催熟和加速杂交的肥料：

```zenscript
import mods.agricraft.Fertilizers;

Fertilizers.create("mypack:arcane_fertilizer")
    .item(<minecraft:glowstone_dust>)
    .growthTick()
    .canTriggerMutation(true)
    .consume(1)
    .particle("bonemeal")
    .register();
```

### 示例 2：使用矿辞批量将一类物品注册为普通肥料
如果整合包中有多种不同 Mod 的堆肥/有机肥共享同一个矿辞（如 `<ore:fertilizer>` 或 `<ore:dustSaltpeter>`），只需一条定义即可让该矿辞下的所有物品都成为 AgriCraft 肥料：

```zenscript
import mods.agricraft.Fertilizers;

Fertilizers.create("mypack:oredict_compost")
    .item(<ore:fertilizer>)
    .growthTick()
    .canTriggerMutation(false)
    .consume(1)
    .register();
```

### 示例 3：覆盖原版骨粉行为（提高消耗量并允许触发突变）
由于脚本肥料优先级高于内置的 `BonemealWrapper`，直接针对 `<minecraft:dye:15>` 创建脚本肥料即可覆盖原版骨粉：

```zenscript
import mods.agricraft.Fertilizers;

Fertilizers.create("mypack:custom_bonemeal")
    .item(<minecraft:dye:15>)
    .growthTick()
    .canTriggerMutation(true)
    .consume(2) // 每次催熟消耗 2 个骨粉
    .particle("bonemeal")
    .register();
```
