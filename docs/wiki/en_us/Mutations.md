# Mutations Scripting

[← Soils Scripting](./Soils.md) | [Back to Wiki Home](./Home.md) | [Fertilizers Scripting →](./Fertilizers.md) | [🌐 简体中文](../zh_cn/Mutations.md)

In AgriCraft, a **Mutation** defines a cross-breeding recipe where two adjacent parent crops (`parent1` and `parent2`) can mutate into a child crop (`child`) on an empty set of Cross-Crop Sticks with a given probability (`chance`).

In legacy AgriCraft JSON files, mutations had no explicit `"id"` field, making it difficult to target a specific mutation for modification or removal. **AgriCraft Zen++ assigns a stable namespaced ID to every mutation** and exposes `mods.agricraft.Mutations` and `MutationBuilder` to create or modify them.

```zenscript
import mods.agricraft.Mutations;
```

---

## 1. Static Entry Class: `mods.agricraft.Mutations`

| Method Signature | Return Type | Description |
| :--- | :--- | :--- |
| `Mutations.create(String id)` | `MutationBuilder` | Creates a new mutation recipe (or replaces an existing mutation if `id` already exists).<br>**Note**: A mutation `id` **must include a namespace** (`namespace:path` using lowercase letters, digits, `_`, `.`, `-`, `/`, and no `".."`), e.g., `"example:iron_mutation"`. |
| `Mutations.modify(String id)` | `MutationBuilder` | Modifies an existing JSON or script mutation by its stable ID, retaining any fields not explicitly updated on the builder. |

---

## 2. Default Values & Required Fields for `Mutations.create(id)`

When you start a new mutation with `Mutations.create(id)`, its fields have the following initial state:

| Field | Default Value | Validation Requirements |
| :--- | :--- | :--- |
| `id` | The passed `id` | **Must be namespaced** (e.g., `"mypack:rose_gold_mutation"`). |
| `child` | `null` | **Required**: The Plant ID of the resulting child crop (must exist in the plant registry when mutations are applied). |
| `parent1` / `parent2` | `null` / `null` | **Required**: Set together via `.parents(parent1, parent2)`. Both parent Plant IDs must exist in the plant registry. |
| `chance` | `0.5` (`50%`) | Mutation success probability when a cross-breeding tick occurs (`0.0 <= chance <= 1.0`). |
| `enabled` | `true` | Whether the mutation is enabled (set to `false` to disable a mutation). |

---

## 3. `MutationBuilder` Method Reference

All methods support fluent chaining and must end with `.register()`.

| Method Signature | Parameter Requirements | Description |
| :--- | :--- | :--- |
| `.child(String id)` | Non-empty plant ID string | Sets the child plant ID produced by this mutation (e.g., `"example:iron_plant"`). |
| `.parents(String parent1, String parent2)` | Two non-empty plant ID strings | Sets the two parent plant IDs required for cross-breeding (order-independent, e.g., `"vanilla:wheat_plant", "vanilla:carrot_plant"`). |
| `.chance(double value)` | `0.0 ~ 1.0` | Sets the probability of a successful mutation (e.g., `0.25` for 25%). |
| `.enabled(boolean value)` | `true` / `false` | Enables or disables the mutation recipe. |
| `.register()` | None | Finalizes and submits the mutation operation. |

---

## 4. Stable ID Derivation Rules for Built-in JSON Mutations

Because default AgriCraft mutation JSON files (located under `config/agricraft/json/defaults/<folder>/mutations/<filename>.json`) do not contain an `"id"` field inside the JSON object, AgriCraft Zen++ automatically derives a deterministic namespaced ID from each file's **relative path** so you can easily target it with `Mutations.modify(id)`!

### Derivation Algorithm:
1. Take the **directory name immediately preceding `mutations/`** as the namespace (converted to lowercase):
   - If the folder is `vanilla`, the namespace is mapped to **`minecraft`**.
   - If the folder starts with `mod_` (such as `mod_Botania` or `mod_Thaumcraft`), the `mod_` prefix is stripped and the remainder is lowercased (**`botania`**, **`thaumcraft`**).
   - If the path has no `mutations/` segment, the namespace defaults to **`agricraft`**.
2. Take the **JSON filename without `.json`** as the path segment.
3. Combine them as `<namespace>:<filename>`.

### Examples of Derived Built-in Mutation IDs

| Relative JSON Path | Derived Mutation ID (for `Mutations.modify(...)`) |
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

## 5. Common Examples

### Example 1: Creating a Multi-Tier Mutation Chain
```zenscript
import mods.agricraft.Mutations;

// Tier 1: Wheat + Carrot -> Copper Plant (50% chance)
Mutations.create("mypack:copper_mutation")
    .child("mypack:copper_plant")
    .parents("vanilla:wheat_plant", "vanilla:carrot_plant")
    .chance(0.5)
    .register();

// Tier 2: Copper Plant + Potato -> Iron Plant (25% chance)
Mutations.create("mypack:iron_mutation")
    .child("mypack:iron_plant")
    .parents("mypack:copper_plant", "vanilla:potato_plant")
    .chance(0.25)
    .register();
```

### Example 2: Modifying the Chance or Parents of a Built-in Mutation
```zenscript
import mods.agricraft.Mutations;

// Boost vanilla carrot mutation chance to 90%
Mutations.modify("minecraft:carrot_mutation")
    .chance(0.9)
    .register();

// Change the parent crops required for Botania's Black Mystical Flower mutation
Mutations.modify("botania:botania_black_mutation")
    .parents("vanilla:poppy_plant", "vanilla:brown_mushroom_plant")
    .chance(0.4)
    .register();
```

### Example 3: Disabling a Built-in Mutation
If you want players to obtain a certain seed exclusively through dungeon loot, quests, or crafting recipes rather than cross-breeding, disable its mutation:

```zenscript
import mods.agricraft.Mutations;

Mutations.modify("minecraft:melon_mutation")
    .enabled(false)
    .register();
```
