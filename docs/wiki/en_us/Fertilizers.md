# Fertilizers Scripting

[← Mutations Scripting](./Mutations.md) | [Back to Wiki Home](./Home.md) | [Advanced Mechanics & Examples →](./Advanced-and-Examples.md) | [🌐 简体中文](../zh_cn/Fertilizers.md)

In AgriCraft, **Fertilizers** are runtime item adapters registered to `AgriApi.getFertilizerRegistry()`, rather than static JSON files.

Through `mods.agricraft.Fertilizers` and `FertilizerBuilder`, you can register any static item stack or OreDictionary entry as an AgriCraft fertilizer, and configure whether it can trigger cross-crop mutations, how many items it consumes on successful application, and its particle preset.

```zenscript
import mods.agricraft.Fertilizers;
```

---

## 1. Static Entry Class: `mods.agricraft.Fertilizers`

Because fertilizers are runtime adapters rather than JSON definitions, only `create(id)` is provided:

| Method Signature | Return Type | Description |
| :--- | :--- | :--- |
| `Fertilizers.create(String id)` | `FertilizerBuilder` | Creates a new fertilizer adapter definition.<br>**Note**: A fertilizer `id` **must include a namespace** (`namespace:path` using lowercase letters, digits, `_`, `.`, `-`, `/`, and no `".."`), e.g., `"example:gold_fertilizer"`. |

---

## 2. Default Values, Required Calls & Matching Priority

When you start a fertilizer with `Fertilizers.create(id)`, its fields have the following initial state:

| Field / Method | Default Value | Required / Validation Rules |
| :--- | :--- | :--- |
| `id` | The passed `id` | **Required**, and must be namespaced (e.g., `"mypack:magic_dust"`). If the same `id` is registered again later, the new adapter unregisters and replaces the earlier one. |
| `.item(IIngredient)` | `null` | **Required**: Must specify a valid static `IItemStack` or `IOreDictEntry`. |
| `.growthTick()` | `false` | **Required**: You must explicitly call `.growthTick()` to invoke AgriCraft's standard crop fertilizer growth path. Omitting `.growthTick()` marks the builder invalid on `.register()`. |
| `.canTriggerMutation(boolean)` | `false` | Controls whether right-clicking **empty Cross-Crop Sticks** with this fertilizer can trigger a cross-breeding/spread roll. |
| `.consume(int)` | `1` | Number of items deducted from the player's stack after a **successful** application (`>= 1`). Creative players never consume items; failed applications (e.g., mature crop or rejected fertilizer) do not consume items. |
| `.particle(String)` | `"bonemeal"` | Client particle preset played on successful application. Currently supports `"bonemeal"` (vanilla green bonemeal stars, case-insensitive). |

### Matching Priority (Overriding Built-in Fertilizers)
Scripted fertilizer adapters are registered **after** built-in vanilla bonemeal (`BonemealWrapper`) and other mod adapters, giving them the **highest matching priority** in AgriCraft's adapter registry!
- This means you can even register a scripted fertilizer for vanilla Bone Meal (`<minecraft:dye:15>`) to override its default behavior on AgriCraft crops (for example, changing its consumption count to 2 or enabling `.canTriggerMutation(true)`).
- If two different scripted fertilizer IDs match the same item stack, the one registered later takes priority (and logs an overlap warning).

---

## 3. `FertilizerBuilder` Method Reference

All methods support fluent chaining and must end with `.register()`.

| Method Signature | Parameter Requirements | Description |
| :--- | :--- | :--- |
| `.item(IIngredient ingredient)` | Static `IItemStack` or `IOreDictEntry` | Sets the item or OreDict entry matched by this fertilizer (must not be `null`; dynamic ingredients with transformers or predicates are rejected). |
| `.growthTick()` | None | **Required call**: Enables AgriCraft's standard crop growth tick effect when applied. |
| `.canTriggerMutation(boolean value)` | `true` / `false` | Sets whether this fertilizer can trigger mutations on cross-crops (default `false`). |
| `.consume(int amount)` | Positive integer (`>= 1`) | Sets how many items are consumed per successful use (default `1`). |
| `.particle(String value)` | `"bonemeal"` | Sets the particle preset played on application (default `"bonemeal"`). |
| `.register()` | None | Finalizes and submits the fertilizer operation. |

> [!NOTE]
> **Interaction with Plant `.bonemeal(boolean)`**:
> By default, a plant configured with `.bonemeal(false)` rejects standard non-mutating fertilizers. However, a fertilizer configured with `.canTriggerMutation(true)` can both fertilize crops that require mutation-capable fertilizers (depending on AgriCraft config) and be applied directly to Cross-Crop Sticks to trigger cross-breeding!

---

## 4. Common Examples

### Example 1: Creating a Magical Fertilizer That Triggers Mutations
In many progression modpacks, regular bonemeal is disabled on resource crops or cannot trigger cross-crop mutations. You can register a dedicated magical fertilizer for breeding:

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

### Example 2: Registering an Entire OreDictionary Category as Fertilizer
If your modpack has multiple compost or fertilizer items from different mods sharing an OreDict entry (such as `<ore:fertilizer>` or `<ore:dustSaltpeter>`), a single definition turns all of them into valid AgriCraft fertilizers:

```zenscript
import mods.agricraft.Fertilizers;

Fertilizers.create("mypack:oredict_compost")
    .item(<ore:fertilizer>)
    .growthTick()
    .canTriggerMutation(false)
    .consume(1)
    .register();
```

### Example 3: Overriding Vanilla Bone Meal Behavior
Because scripted fertilizers take priority over built-in adapters, registering `<minecraft:dye:15>` directly overrides vanilla Bone Meal on AgriCraft crops:

```zenscript
import mods.agricraft.Fertilizers;

Fertilizers.create("mypack:custom_bonemeal")
    .item(<minecraft:dye:15>)
    .growthTick()
    .canTriggerMutation(true)
    .consume(2) // Consume 2 Bone Meal per application
    .particle("bonemeal")
    .register();
```
