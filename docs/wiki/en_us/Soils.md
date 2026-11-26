# Soils Scripting

[← Plants Scripting](./Plants.md) | [Back to Wiki Home](./Home.md) | [Mutations Scripting →](./Mutations.md) | [🌐 简体中文](../zh_cn/Soils.md)

In AgriCraft, a **Soil** represents a category of base blocks on which crop sticks can be placed and specific plants can grow. Each soil has a unique ID (such as `"farmland_soil"`) and one or more matching **block variants**.

Through `mods.agricraft.Soils` and `SoilBuilder`, you can define brand-new custom soils or add/replace block variants on existing soils during startup.

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants; // Needed if using Plants.stack(...) for fine-grained variant matching
```

---

## 1. Static Entry Class: `mods.agricraft.Soils`

| Method Signature | Return Type | Description |
| :--- | :--- | :--- |
| `Soils.create(String id)` | `SoilBuilder` | Creates a new soil definition (or replaces an existing soil if `id` already exists). `id` must be a lowercase identifier containing `[a-z0-9_./-]` with an optional namespace (e.g., `"example:rich_soil"` or `"custom_soil"`) and must not contain `".."`. |
| `Soils.modify(String id)` | `SoilBuilder` | Modifies an existing JSON or script soil, retaining any fields and variants that are not replaced or cleared. |

---

## 2. Default Values & Validation for `Soils.create(id)`

When you start a new soil with `Soils.create(id)`, it has the following initial state:

| Field | Default Value | Validation Rules & Notes |
| :--- | :--- | :--- |
| `id` | The passed `id` | Referenced by plants via `.soil(id)`. |
| `name` | The passed `id` | Default display name shown in WAILA/HWYLA, tooltips, and logs. |
| `enabled` | `true` | Whether the soil is enabled. |
| `variants` | **Empty list `[]`** | **Important (Fixed in 2.19.1+)**: Newly created soils start with **no variants** (they do **not** implicitly inherit `minecraft:dirt`). You **must add at least one valid block variant**, or the soil will fail validation with `Soil must contain at least one variant` and be skipped! |

---

## 3. `SoilBuilder` Method Reference

All methods support fluent chaining and must end with `.register()`.

| Method Signature | Operation | Description |
| :--- | :--- | :--- |
| `.name(String value)` | Set Property | Sets the display name of the soil (must not be `null`). |
| `.enabled(boolean value)` | Set Property | Enables or disables the soil. |
| `.variant(IIngredient ingredient)` | Append | Appends a block item or OreDict variant to the soil (alias for `addVariant`). |
| `.variant(PlantStack stack)` | Append | Appends a `PlantStack` variant configured via `Plants.stack(...)`. |
| `.addVariant(IIngredient ingredient)` | Append | Same as `.variant(ingredient)`. |
| `.addVariant(PlantStack stack)` | Append | Same as `.variant(stack)`. |
| `.setVariants(IIngredient... ingredients)` | **Replace** | Clears all existing variants and replaces them with the provided `IIngredient` array. |
| `.setVariantStacks(PlantStack... stacks)` | **Replace** | Clears all existing variants and replaces them with the provided `PlantStack` array. |
| `.clearVariants()` | **Clear** | Clears all variants (note: you must add at least one variant before calling `.register()`, or validation will fail). |
| `.register()` | Submit | Finalizes and submits the soil operation. |

---

## 4. Important Details: Block States (Metadata) & OreDict Variants

### 4.1 Blocks with Changing BlockState Metadata (e.g., Farmland Moisture)
In Minecraft 1.12.2, blocks like vanilla Farmland (`minecraft:farmland`) use block metadata (`0` through `7`) to store their moisture level.
- If you pass `.variant(<minecraft:farmland>)` directly (which defaults to `meta = 0, ignoreMeta = false`), only completely dry farmland (`meta = 0`) will match, and hydrated farmland will be rejected!
- **Solution**: Use wildcard metadata `<minecraft:farmland:*>` or `Plants.stack(<minecraft:farmland>).ignoreMeta(true)` so that all moisture states are accepted:

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants;

Soils.create("example:all_farmland_soil")
    .name("Universal Farmland")
    .variant(Plants.stack(<minecraft:farmland>).ignoreMeta(true))
    .register();
```

### 4.2 Distinguishing Sub-Blocks Sharing the Same ID (e.g., Dirt vs. Coarse Dirt / Podzol)
Conversely, vanilla Dirt (`minecraft:dirt:0`), Coarse Dirt (`minecraft:dirt:1`), and Podzol (`minecraft:dirt:2`) share the `minecraft:dirt` block ID:
- Passing `.variant(<minecraft:dirt:0>)` (where `ignoreMeta` defaults to `false`) ensures that only regular dirt matches, excluding Coarse Dirt and Podzol.

### 4.3 OreDictionary Variants & JEI Cycling
You can pass an `IOreDictEntry` containing blocks directly to `.variant(<ore:...>)`:
- In the world, **every block registered to that OreDict entry** is accepted as a valid soil block.
- In **JEI**'s Crop Produce and Crop Mutation views, the soil slot automatically **cycles through all eligible block variants**!

---

## 5. Common Examples

### Example 1: Creating Custom Nether and End Soils
```zenscript
import mods.agricraft.Soils;

Soils.create("example:nether_stone_soil")
    .name("Nether Stone Soil")
    .variant(<minecraft:netherrack>)
    .variant(<minecraft:magma>)
    .register();

Soils.create("example:end_soil")
    .name("End Stone Soil")
    .variant(<ore:endstone>) // Matches vanilla End Stone and any modded endstone in the OreDict
    .register();
```

### Example 2: Adding Modded Farmland to the Built-in `farmland_soil`
If your modpack includes a mod with custom farmland blocks that aren't registered to `farmland_soil` by default, you don't need to edit hundreds of plant JSON files. Just append the new farmland block to `"farmland_soil"` with `Soils.modify`, and every crop that grows on `farmland_soil` will immediately accept it:

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants;

Soils.modify("farmland_soil")
    // Retains existing farmland variants and appends a new one (ignoring moisture metadata)
    .addVariant(Plants.stack(<minecraft:grass_path>).ignoreMeta(true))
    .register();
```

### Example 3: Replacing All Variants of a Built-in Soil
```zenscript
import mods.agricraft.Soils;

// Replace gravel_soil so it only accepts Obsidian and Bedrock
Soils.modify("gravel_soil")
    .name("Hardened Soil")
    .setVariants(<minecraft:obsidian>, <minecraft:bedrock>)
    .register();
```
