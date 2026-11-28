# Advanced Mechanics & Examples

[← Fertilizers Scripting](./Fertilizers.md) | [Back to Wiki Home](./Home.md) | [Developer Guide →](./Developer-Guide.md) | [🌐 简体中文](../zh_cn/Advanced-and-Examples.md)

This page dives into **AgriCraft Zen++**'s list operation ordering, input vs. output OreDictionary resolution, strict planting & transplanting validation, atomic loader transactions and error rollback rules, custom textures & multiplayer synchronization, and production-ready cookbook examples.

---

## 1. List Operation Execution Order (Append, Replace & Clear)

In `PlantBuilder` and `SoilBuilder`, all list-based properties (seeds, products, soils, conditions, and soil variants) provide three categories of methods:

| Operation Type | `PlantBuilder` Methods | `SoilBuilder` Methods | Behavior |
| :--- | :--- | :--- | :--- |
| **Append** | `seed` / `addSeed`<br>`product` / `addProduct`<br>`soil` / `addSoil`<br>`condition` / `addCondition` | `variant` / `addVariant` | Appends a single entry to the end of the current list. |
| **Replace** | `setSeeds` / `setSeedStacks`<br>`setProducts`<br>`setSoils`<br>`setConditions` | `setVariants` / `setVariantStacks` | Clears the entire current list and replaces it with the passed array. |
| **Clear** | `clearSeeds`<br>`clearProducts`<br>`clearSoils`<br>`clearConditions` | `clearVariants` | Empties the current list completely. |

**Core Rule**: List operations are applied **strictly in the order they are called on the builder**!
- Calling `.seed(A)` followed by `.setSeeds(B)` and `.addSeed(C)` on the same builder results in `[B, C]` (because `setSeeds` cleared `A`).
- In `modify(id)` mode, the list starts with the existing entries of the target plant or soil:
  - Calling `addProduct(...)` **appends** to the existing products.
  - Calling `setProducts(...)` or `clearProducts().addProduct(...)` **replaces** the existing products.

---

## 2. `IItemStack` & `IOreDictEntry` Matching Rules

### 2.1 Static Ingredients Only
Because AgriCraft serializes definitions and synchronizes them between servers and clients, every `IIngredient` passed to an AgriCraft builder must be:
- A **static `IItemStack`** (e.g., `<minecraft:wheat_seeds>`, `<minecraft:dye:15>`, `<minecraft:iron_ingot>.withTag({...})`, `<minecraft:farmland:*>`)
- A **static `IOreDictEntry`** (e.g., `<ore:blockIron>`, `<ore:ingotCopper>`)

> [!CAUTION]
> **Dynamic Ingredients Are Rejected**:
> Any ingredient carrying CraftTweaker **Transformers** (such as `.reuse()`, `.transformDamage()`), conditions/predicates (`.only(...)`), or compound OR ingredients (`<itemA> | <itemB>`) is rejected when `.register()` resolves the stack! To allow multiple distinct items, either call `.seed(...)` / `.variant(...)` multiple times or add them to a shared OreDictionary entry.

### 2.2 Input vs. Output OreDictionary Behavior

AgriCraft Zen++ distinguishes between **input matching** and **concrete item outputs** when an `IOreDictEntry` (`<ore:...>`) is used:

| Context | Input or Output? | Behavior When Given `<ore:xxx>` | JEI Display Behavior |
| :--- | :--- | :--- | :--- |
| **Extra Seeds** (`seed`) | Input Matcher | **All member items** of the OreDict entry are accepted when planting or analyzing seeds. | Displays the generated AgriCraft seed and representative seed. |
| **Soil Variants** (`variant`) | Input Matcher | **All member blocks** of the OreDict entry are recognized as valid soil in the world. | **Cycles through all eligible block variants** in the soil slot. |
| **Block Conditions** (`condition`) | Input Matcher | Counts all blocks in the target volume belonging to the exact OreDict entry (mixing different member blocks of the same OreDict is supported!). | **Cycles through all eligible member blocks** (with stack size equal to `amount`). |
| **Fertilizer Items** (`Fertilizers.item`) | Input Matcher | **All member items** of the OreDict entry work as that fertilizer. | — |
| **Harvest Products** (`product`) | **Concrete Output** | Harvest drops must be concrete `ItemStack`s, so an OreDict product always drops its **first registered member**. | Displays the first registered member of the OreDict entry. |

> [!TIP]
> If your modpack contains multiple mods registering `<ore:ingotCopper>`, use a concrete `<modid:item:meta>` in `.product(...)` so the harvest output does not depend on mod load order, while freely using `<ore:blockCopper>` in `.condition(...)` and `.soil(...)`.

---

## 3. Strict Planting & Transplanting Validation (2.19.1+)

When a player attempts to **plant a seed into Crop Sticks** or **transplant a crop using a Trowel**, AgriCraft Zen++ immediately enforces all growth requirements:

1. **Compatible Soil**: The block directly below the crop sticks (`Y - 1`) must match one of the plant's valid `.soil(...)` entries.
2. **Light Range**: The block light/sky light at the crop sticks must satisfy `minLight <= light <= maxLight`.
3. **All Nearby Block Conditions**: Every `.condition(...)` defined on the plant (both block identity/OreDict and minimum count `amount` within the bounding box) must be satisfied.
4. **Free Space Above**: The space above the crop sticks must not be obstructed.

If any requirement is not met:
- The planting or transplant attempt is **rejected**, and an informative message is shown to the player.
- **No items are lost**: Failed attempts **never consume the seed** from the player's hand and **never empty the trowel**.

---

## 4. Loader Transactions, Error Rollback & Execution Lifecycle

To keep modpack configurations predictable and resilient, AgriCraft Zen++ coordinates operations across all four domains (`Soils`, `Plants`, `Mutations`, `Fertilizers`) through `ScriptTransactionCoordinator`:

1. **Atomic Commits per CraftTweaker Loader**:
   - Operations are staged per `ScriptLoader`.
   - If a loader **aborts, fails, or logs any script error (`logError`)**, **all** plant, soil, mutation, and fertilizer operations staged during that loader are **discarded and rolled back** together.
2. **Per-Definition Validation & Isolation**:
   - Within a successful loader, operations are applied in script execution order.
   - If an individual `create` or `modify` builder fails validation (e.g., `minLight > maxLight`, probability outside `0..1`, referencing an unknown soil ID, or calling `modify` on a missing ID):
     - AgriCraft logs a detailed warning to `crafttweaker.log` and the game log, including the **exact `.zs` script filename and line number**!
     - **Only that invalid operation is skipped**, preserving the previous valid definition (from JSON or an earlier script operation) while allowing all subsequent valid definitions to succeed.
3. **`/ct syntax` Safety**:
   - Running the `/ct syntax` command only checks script syntax; it never stages or commits AgriCraft operations.
4. **Post-Startup Freeze**:
   - Once startup registry construction and fertilizer registration finish, the coordinator closes. Any late calls after startup are ignored with a warning.

---

## 5. Custom Textures & Multiplayer Synchronization

1. **Where to Place Texture Files**:
   - When you specify `.texture("mypack:items/seed_ruby", "mypack:blocks/ruby_0", "mypack:blocks/ruby_1", "mypack:blocks/ruby_2", "mypack:blocks/ruby_3")`:
   - Place the corresponding `.png` files in your resource pack or **Resource Loader** directory at:
     - `resources/mypack/textures/items/seed_ruby.png`
     - `resources/mypack/textures/blocks/ruby_0.png` through `ruby_3.png`
2. **Dynamic Growth Stages (1 to 16 Stages)**:
   - The number of textures passed to `plantTextures` directly sets the crop's growth stage count (`1` to `16`). Passing 4 textures creates a 4-stage crop.
3. **Multiplayer (Server & Client) Synchronization**:
   - While a server synchronizes final `AgriSoil`, `AgriPlant`, and `AgriMutation` definitions to connecting clients (cached under `config/agricraft/cache/json`), **textures are stitched into the startup Texture Atlas and fertilizer adapters are registered at startup**.
   - Always distribute the exact same `.zs` script files and texture assets to both the server and client before launching.

---

## 6. Cookbook Examples

### Cookbook 1: Complete "Nether Blazing Alloy" Agricultural Progression Line

This complete script demonstrates creating a custom Nether soil, two tiered resource crops (with localized descriptions, custom 4-stage textures, OreDict base block conditions, and NBT-tagged products), a mutation chain, and a custom Blaze Powder fertilizer:

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants;
import mods.agricraft.Mutations;
import mods.agricraft.Fertilizers;

// ==========================================
// 1. Define a custom soil: Magma Soul Soil
// ==========================================
Soils.create("netherpack:magma_soul_soil")
    .name("Magma Soul Soil")
    .variant(<minecraft:magma>)
    .variant(<minecraft:soul_sand>)
    .register();

// ==========================================
// 2. Tier 1 Crop: Ember Grass (4 Growth Stages)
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
    .bonemeal(false) // Disable regular bonemeal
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
// 3. Tier 2 Crop: Blazing Gold Lotus
//    Requires a Gold Block below the soil and drops NBT-tagged gold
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
    // Require 1 <ore:blockGold> block directly underneath the soil at (0, -2, 0)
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
// 4. Cross-Breeding Mutation Chain
// ==========================================
// Nether Wart + Cactus -> Ember Grass (40% chance)
Mutations.create("netherpack:ember_grass_mutation")
    .child("netherpack:ember_grass_plant")
    .parents("vanilla:nether_wart_plant", "vanilla:cactus_plant")
    .chance(0.4)
    .register();

// Ember Grass + Carrot -> Blazing Gold Lotus (20% chance)
Mutations.create("netherpack:blazing_gold_mutation")
    .child("netherpack:blazing_gold_plant")
    .parents("netherpack:ember_grass_plant", "vanilla:carrot_plant")
    .chance(0.2)
    .register();

// ==========================================
// 5. Custom Blaze Fertilizer (triggers growth & mutations)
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

### Cookbook 2: Batch-Rebalancing Built-in Vanilla Crops

In an expert modpack, you can loop over built-in crop IDs to adjust growth rates, disable bonemealing, and tweak mutation chances in bulk:

```zenscript
import mods.agricraft.Plants;
import mods.agricraft.Mutations;

// Disable bonemeal and reduce base growth rate across basic food crops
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

// Allow Sugarcane to also grow on regular farmland and drop Sugar as a secondary product
Plants.modify("vanilla:sugarcane_plant")
    .addSoil("farmland_soil")
    .addProduct(<minecraft:sugar>, 1, 2, 0.5, false)
    .register();

// Lower the mutation chances for Melon and Pumpkin
Mutations.modify("minecraft:melon_mutation")
    .chance(0.25)
    .register();

Mutations.modify("minecraft:pumpkin_mutation")
    .chance(0.25)
    .register();
```

---

## 7. Troubleshooting Guide (`crafttweaker.log`)

If a script definition does not appear in-game, open `crafttweaker.log` and search for `[AgriCraft]`:

| Warning Message in `crafttweaker.log` | Cause | Solution |
| :--- | :--- | :--- |
| `Cannot modify missing plant/soil/mutation: <id>` | Called `modify(id)` on an ID that does not exist in JSON or earlier script calls. | Check the ID spelling (vanilla plants use `vanilla:wheat_plant`; vanilla mutations use `minecraft:carrot_mutation`) or use `create(id)`. |
| `Unknown soil: <soil_id>` | A plant explicitly referenced a soil ID via `.soil(...)` that does not exist in the soil registry. | Verify the soil ID (vanilla farmland is `"farmland_soil"`) or check that your `Soils.create("<soil_id>")` call did not fail validation. |
| `Soil must contain at least one variant` | `Soils.create(id)` was registered without any `.variant(...)`, or `modify` cleared all variants without adding new ones. | Add at least one valid block variant via `.variant(<block>)`. |
| `Mutation/Fertilizer id must be a namespaced lowercase identifier...` | The mutation or fertilizer ID is missing a namespace (`:`), contains uppercase characters, or contains `..`. | Format the ID as lowercase `namespace:path` (e.g., `"mypack:my_mutation"`). |
| `Expected a texture resource id without .png: <value>` | A texture string ends with `.png`, lacks a namespace (`:`), or contains uppercase characters. | Remove `.png` and include a lowercase namespace, e.g., `"mypack:blocks/crop_0"`. |
| `Only static IItemStack and IOreDictEntry inputs are supported` | Passed `null`, an ingredient with transformers (`.reuse()`), or a compound OR ingredient (`<itemA> \| <itemB>`). | Pass a single static `<mod:item:meta>` or `<ore:dictName>`. |
| `Invalid condition amount or range` | In `.condition(...)`, `amount < 1` or `amount` exceeds the total number of blocks inside `(maxX-minX+1)*(maxY-minY+1)*(maxZ-minZ+1)`. | Ensure `amount` is between `1` and the volume of the coordinate box. |
| `Discarded AgriCraft ZenScript operations from failed loader ...` | Another script in the same CraftTweaker loader logged a compile or runtime `ERROR`, triggering an atomic transaction rollback. | Fix the script errors reported as `ERROR` in `crafttweaker.log`. |

### Other Common Compatibility Issues

- **Game crashes when VintageFix is installed**: If [VintageFix](https://www.curseforge.com/minecraft/mc-mods/vintagefix) is present in your modpack, disable `mixin.mod_opts.agricraft` in its configuration (same requirement as upstream Refitbench/AgriCraft).
