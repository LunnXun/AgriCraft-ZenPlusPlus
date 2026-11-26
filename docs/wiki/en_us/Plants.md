# Plants Scripting

[← Back to Wiki Home](./Home.md) | [Getting Started](./Getting-Started.md) | [Soils Scripting →](./Soils.md) | [🌐 简体中文](../zh_cn/Plants.md)

The plant scripting domain operates through the `mods.agricraft.Plants` entry class and five helper classes (`PlantBuilder`, `PlantStack`, `PlantProduct`, `PlantProductModifier`, and `PlantCondition`), providing full coverage of all AgriCraft JSON plant fields.

```zenscript
import mods.agricraft.Plants;
```

---

## 1. Static Entry Class: `mods.agricraft.Plants`

`Plants` provides entry methods to create or modify plants, as well as factory methods for building advanced item matchers (`PlantStack`), harvest products (`PlantProduct`), and block conditions (`PlantCondition`).

| Method Signature | Return Type | Description |
| :--- | :--- | :--- |
| `Plants.create(String id)` | `PlantBuilder` | Creates a new plant definition (or completely replaces an existing plant if `id` already exists). `id` must be a lowercase identifier containing `[a-z0-9_./-]` with an optional namespace (e.g., `"example:iron_plant"`) and must not contain `".."`. |
| `Plants.modify(String id)` | `PlantBuilder` | Modifies an existing JSON or script plant, retaining all fields not explicitly updated on the builder. |
| `Plants.stack(IIngredient ingredient)` | `PlantStack` | Wraps a static `IItemStack` or `IOreDictEntry` in a `PlantStack` so you can configure `ignoreMeta`, `useOreDict`, or `ignoreTags`. |
| `Plants.product(IIngredient ingredient, int min, int max, double chance, boolean required)` | `PlantProduct` | Creates a harvest product definition object (commonly passed to `setProducts(...)`). |
| `Plants.product(PlantStack stack, int min, int max, double chance, boolean required)` | `PlantProduct` | Creates a harvest product definition from a configured `PlantStack`. |
| `Plants.condition(IIngredient ingredient, int amount, int x1, int y1, int z1, int x2, int y2, int z2)` | `PlantCondition` | Creates a nearby block requirement object (commonly passed to `setConditions(...)`). |
| `Plants.condition(PlantStack stack, int amount, int x1, int y1, int z1, int x2, int y2, int z2)` | `PlantCondition` | Creates a nearby block requirement object from a configured `PlantStack`. |

> [!TIP]
> **Built-in Plant ID Naming Convention**:
> Built-in vanilla AgriCraft crops use the `vanilla:` namespace and end with `_plant`, such as `"vanilla:wheat_plant"`, `"vanilla:carrot_plant"`, `"vanilla:potato_plant"`, and `"vanilla:nether_wart_plant"`. Mod-compat crops generally follow `<modid>:<name>_plant` (check the `"id"` field inside `config/agricraft/json/defaults`).

---

## 2. Default Values for `Plants.create(id)`

When you start a new plant with `Plants.create("example:my_plant")`, its fields are initialized to these explicit defaults:

| Category | Field / Builder Method | Default Value | Notes |
| :--- | :--- | :--- | :--- |
| **State** | `enabled` | `true` | If set to `false`, the plant is disabled and skipped during registry validation. |
| **Display Text** | `name` | `<id>` (the passed ID string) | You should explicitly set a human-readable name via `.name(...)`. |
| | `seedName` | `"<id> Seeds"` | Default display name for the dynamically generated AgriCraft seed. |
| | `description` | `""` (empty string) | Description displayed in the Agricultural Journal. |
| **Lists** | `seeds` (extra seed items) | Empty list `[]` | External items recognized as this plant's seed in addition to AgriCraft's generated seed. |
| | `soils` (compatible soils) | **Empty list `[]`** | **Crucial**: New plants start with **no soils**! You must add at least one valid soil via `.soil(...)` before attempting to plant it in crop sticks. |
| | `products` (harvest drops) | Empty list `[]` | If left empty, harvesting the mature crop drops nothing. |
| | `conditions` (block requirements) | Empty list `[]` | No extra nearby block conditions by default. |
| **Environment** | `minLight` / `maxLight` | `10` / `16` | Required light level range for planting and growing (`0 <= min <= max <= 16`). |
| **Growth & Stats** | `tier` | `1` | Crop tier (must be `>= 0`). |
| | `growthChance` | `0.9` | Base growth probability per random tick (`0.0 ~ 1.0`). |
| | `growthBonus` | `0.025` | Additional growth probability per point of the `Growth` stat (`0.0 ~ 1.0`). |
| | `growthStages` | Matches `plantTextures` length | Default logical growth stage count (optionally decoupled as `1 ~ 64`). |
| | `bonemeal` | `true` | Whether bonemeal and regular fertilizers can be applied to this crop. |
| | `weedable` | `false` | Whether weeds can spawn on this crop. |
| | `aggressive` | `false` | Whether the crop aggressively spreads over neighboring crops. |
| | `spreadChance` | `0.1` | Base probability to spread/cross-breed into adjacent cross-crops (`0.0 ~ 1.0`). |
| | `spawnChance` | `0.0` | Natural world generation/spawn chance (`0.0 ~ 1.0`). |
| **Drop Chances** | `grassDropChance` | `0.0` | Chance to drop from breaking weeds (`0.0 ~ 1.0`). |
| | `seedDropChance` | `1.0` | Base chance to drop its seed when broken (`0.0 ~ 1.0`). |
| | `seedDropBonus` | `0.0` | Additional seed drop chance per growth stage (`0.0 ~ 1.0`). |
| **Rendering** | `renderType` | `"hash"` (`#` pattern) | Accepts `"hash"` or `"cross"` (`X` pattern, case-insensitive). |
| | `seedTexture` | `"minecraft:items/seeds_wheat"` | Seed item texture resource location (without `.png`). |
| | `plantTextures` | Vanilla wheat's 8 stages | `minecraft:blocks/wheat_stage_0` through `7`. |

---

## 3. `PlantBuilder` Method Reference

All configuration methods return `PlantBuilder` for fluent chaining and must end with `.register()`.

### 3.1 Text & Localized Descriptions

| Method | Description |
| :--- | :--- |
| `.name(String value)` | Sets the default display name of the plant (e.g., `"Iron Plant"`). |
| `.seedName(String value)` | Sets the default display name of the plant's seed (e.g., `"Iron Seeds"`). |
| `.description(String value)` | Sets the default description text (or translation key) shown in the Agricultural Journal. |
| `.descriptionTranslation(String locale, String value)` | Adds or overrides a localized description for a specific locale code (e.g., `"zh_cn"`, `"en_us"`). Can be called multiple times for different locales. |
| `.clearDescriptionTranslations()` | Clears all existing localized description entries (useful in `modify` mode to strip translations inherited from JSON). |

**Example**:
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

### 3.2 Seed Items (`seeds`)

AgriCraft automatically generates a dynamic seed item (carrying the `agri_seed` NBT tag) for every registered plant. If you also want **existing vanilla or modded items** (such as `<minecraft:wheat_seeds>` or an OreDict entry like `<ore:listAllseed>`) to be directly plantable into crop sticks or analyzable as this plant, add them to the seed list:

| Method | Operation | Description |
| :--- | :--- | :--- |
| `.seed(IIngredient ingredient)` | Append | Appends an item or OreDict entry to the extra seed list (alias for `addSeed`). |
| `.seed(PlantStack stack)` | Append | Appends a configured `PlantStack` to the extra seed list. |
| `.addSeed(IIngredient ingredient)` | Append | Same as `.seed(ingredient)`. |
| `.addSeed(PlantStack stack)` | Append | Same as `.seed(stack)`. |
| `.setSeeds(IIngredient... ingredients)` | **Replace** | Clears the current extra seed list and replaces it with the given `IIngredient` values. |
| `.setSeedStacks(PlantStack... stacks)` | **Replace** | Clears the current extra seed list and replaces it with the given `PlantStack` values. |
| `.clearSeeds()` | **Clear** | Empties the extra seed list (only AgriCraft's generated seed item will remain valid). |

**Example**:
```zenscript
Plants.create("example:custom_seed_plant")
    .seed(<minecraft:melon_seeds>)
    .seed(Plants.stack(<minecraft:dye:3>).ignoreMeta(false)) // Cocoa Beans
    .soil("farmland_soil")
    .register();
```

---

### 3.3 Harvest Products (`products`)

Configures the items dropped when a mature crop is harvested. A plant may have multiple products; each product rolls its probability independently on every Gain trial, and probabilities do not need to sum to `1.0`.

| Method | Operation | Parameters & Description |
| :--- | :--- | :--- |
| `.product(IIngredient ingredient, int min, int max, double chance, boolean required)` | Append | Appends a harvest product:<br>• `ingredient`: Dropped item (`IItemStack`) or OreDict entry (`IOreDictEntry`)<br>• `min`: Minimum drop count (`>= 1`)<br>• `max`: Maximum drop count (`>= min`)<br>• `chance`: Drop probability (`0.0 ~ 1.0`)<br>• `required`: Whether this product is a required dependency (if `true` and the item/ore does not exist, the entire plant fails validation; if `false`, missing optional products are simply stripped while the plant remains active). |
| `.product(PlantProduct product)` | Append | Appends a `PlantProduct` created via `Plants.product(...)` (optionally with a stable `.id(...)`). |
| `.addProduct(IIngredient ingredient, int min, int max, double chance, boolean required)` | Append | Same as `.product(...)`. |
| `.addProduct(PlantProduct product)` | Append | Same as `.product(product)`. |
| `.setProducts(PlantProduct... products)` | **Replace** | Clears all existing products and replaces them with the provided `PlantProduct` array. |
| `.clearProducts()` | **Clear** | Empties the product list. |
| `.productAt(int index)` | **Edit Single** | Targets an existing product by 0-based index (matching the JSON / current list order) and returns a `PlantProductModifier`. |
| `.productById(String id)` | **Edit Single** | Targets an existing product by its stable `id` and returns a `PlantProductModifier`. |
| `.modifyProduct(IIngredient ingredient)` | **Edit Single** | Targets an existing product by exact item/OreDict match and returns a `PlantProductModifier`. |
| `.modifyProduct(PlantStack stack)` | **Edit Single** | Targets an existing product using a `PlantStack` (`ignoreMeta`, `ignoreTags`, etc.) and returns a `PlantProductModifier`. |
| `.setProductChance(int index, double chance)` | **Shorthand** | Equivalent to `.productAt(index).setChance(chance).build()`. |
| `.setProductChance(String id, double chance)` | **Shorthand** | Equivalent to `.productById(id).setChance(chance).build()`. |
| `.setProductChance(IIngredient ingredient, double chance)` | **Shorthand** | Equivalent to `.modifyProduct(ingredient).setChance(chance).build()`. |
| `.setProductChance(PlantStack stack, double chance)` | **Shorthand** | Equivalent to `.modifyProduct(stack).setChance(chance).build()`. |

#### Fluent `PlantProduct` & Stable Product IDs

`Plants.product(...)` returns an immutable `PlantProduct` that supports chaining additional configuration and binding a stable `id` (`[a-z0-9_.-]+`, unique per plant):

| `PlantProduct` Method | Description |
| :--- | :--- |
| `.id(String value)` | Assigns a stable identifier (e.g., `"bonus_iron"`) for later script lookup and future runtime modifiers. |
| `.setChance(double value)` | Sets the drop probability (finite value in `0.0 ~ 1.0`). |
| `.amount(int min, int max)` | Sets the minimum and maximum drop count (`1 <= min <= max`). |
| `.required(boolean value)` | Sets whether this product is a required dependency. |

#### Single-Product Editing with `PlantProductModifier`

Obtained from `.productAt(...)`, `.productById(...)`, or `.modifyProduct(...)`, allowing targeted edits to existing plants without rebuilding the entire product list:

| `PlantProductModifier` Method | Description |
| :--- | :--- |
| `.id(String value)` | Assigns or renames the product's stable `id` (`[a-z0-9_.-]+`, unique per plant). |
| `.setChance(double value)` | Sets the drop probability (finite `0.0 ~ 1.0`; `0.0` disables default drops, `1.0` drops on every trial). |
| `.amount(int min, int max)` | Updates the minimum and maximum drop count (`1 <= min <= max`). |
| `.required(boolean value)` | Updates the `required` flag. |
| `.remove()` | Removes the targeted product entry (cannot be combined with other edits on the same modifier). |
| `.build()` | Returns the parent `PlantBuilder` to continue chaining and call `.register()`. |

> [!IMPORTANT]
> **Matching, Ordering & Display Rules**:
> 1. **Fail-Fast on Ambiguity**: `modifyProduct(...)` compares item ID, metadata (unless `ignoreMeta = true` on either side), and normalized NBT (key-order independent, honoring `ignoreTags(...)` including `"*"`). If **0** or **2+** entries match (e.g. duplicate items or wildcard matches), the `PlantBuilder` operation fails and preserves the original plant, logging the matched indices so you can switch to `productAt(index)`, `productById(id)`, or a more specific `PlantStack`.
> 2. **Sequential Execution**: Single-product edits run in exact call order alongside `addProduct`, `setProducts`, and `clearProducts` — so you can bind an ID via `.productAt(0).id("main").build()` and reference `.productById("main")` immediately afterward or in a later script.
> 3. **Zero-Chance Display Order & Hover Tooltips**: Products with `chance = 0.0` never drop by default, remain visible in JEI / HEI and the Seed Journal, and are automatically ordered **after** all positive-chance products. Hovering any product slot in JEI / HEI or the Agricultural Journal displays its base drop chance (marking `0%` as `Conditional / Scripted`) and per-trial yield range.
> 4. **OreDict Outputs**: When an `IOreDictEntry` (e.g., `<ore:ingotCopper>`) is used as a harvest product, AgriCraft resolves it to its **first registered member**. Pass a concrete `IItemStack` (such as `<thermalfoundation:material:128>`) if you want a specific mod's item regardless of load order.

**Example: Editing a single product in place without rebuilding the list**
```zenscript
// 1. One-line chance update for an existing JSON plant
Plants.modify("vanilla:wheat_plant")
    .setProductChance(<minecraft:wheat>, 0.6)
    .register();

// 2. Bind a stable ID, adjust chance & amount, and append a named bonus drop
Plants.modify("vanilla:wheat_plant")
    .modifyProduct(<minecraft:wheat>)
        .id("main_wheat")
        .setChance(0.8)
        .amount(2, 4)
        .build()
    .product(Plants.product(<minecraft:iron_ingot>, 1, 1, 0.25, true).id("bonus_iron"))
    .register();

// 3. Disambiguate duplicate entries by index and remove an unwanted product
Plants.modify("example:multi_drop_plant")
    .productAt(1)
        .setChance(0.0)
        .build()
    .productAt(2)
        .remove()
        .build()
    .register();
```

**Example: Replacing all products of an existing crop**
```zenscript
Plants.modify("vanilla:wheat_plant")
    .setProducts(
        Plants.product(<minecraft:wheat>, 2, 4, 1.0, true).id("main_wheat"),
        Plants.product(<minecraft:tallgrass:1>, 1, 1, 0.15, false).id("bonus_grass")
    )
    .register();
```

---

### 3.4 Soil Requirements (`soils`)

Specifies which soil IDs this plant can grow on.

| Method | Operation | Description |
| :--- | :--- | :--- |
| `.soil(String id)` | Append | Appends a compatible soil ID (alias for `addSoil`). |
| `.addSoil(String id)` | Append | Appends a compatible soil ID. |
| `.setSoils(String... ids)` | **Replace** | Clears the current soil list and replaces it with the provided soil IDs. |
| `.clearSoils()` | **Clear** | Empties the compatible soil list. |

> [!WARNING]
> Every soil ID **explicitly added** in a script via `soil`, `addSoil`, or `setSoils` is validated against the soil registry. If an explicitly referenced soil ID does not exist (neither in JSON nor created via `Soils.create(...)`), the plant operation fails validation and is skipped!

**Common Built-in Soil IDs**:
- `"farmland_soil"` (Vanilla Farmland)
- `"dirt_soil"`, `"podzol_soil"`, `"grass_soil"`, `"mycelium_soil"`, `"sand_soil"`, `"soul_sand_soil"`, `"gravel_soil"`

---

### 3.5 Nearby Block Conditions (`conditions`)

Resource and high-tier crops often require specific blocks (such as ore blocks or storage blocks) to be placed near or beneath the soil in order to be planted and grow.

| Method | Operation | Description |
| :--- | :--- | :--- |
| `.condition(IIngredient ingredient, int amount, int minX, int minY, int minZ, int maxX, int maxY, int maxZ)` | Append | Appends a nearby block requirement. |
| `.condition(PlantCondition condition)` | Append | Appends a `PlantCondition` created via `Plants.condition(...)`. |
| `.addCondition(IIngredient ingredient, int amount, int minX, int minY, int minZ, int maxX, int maxY, int maxZ)` | Append | Same as `.condition(...)`. |
| `.addCondition(PlantCondition condition)` | Append | Same as `.condition(condition)`. |
| `.setConditions(PlantCondition... conditions)` | **Replace** | Clears all current block conditions and replaces them with the given `PlantCondition` array. |
| `.clearConditions()` | **Clear** | Removes all nearby block conditions from the plant. |

#### Understanding Coordinate Offsets `(minX, minY, minZ)` to `(maxX, maxY, maxZ)`

The origin `(0, 0, 0)` is the **block position of the Crop Sticks**:
- `Y = -1` is the **soil block** directly underneath the crop sticks.
- `Y = -2` is the block **directly underneath the soil** (the classic AgriCraft "base block below farmland" position!).
- `amount` specifies how many matching blocks must exist within the bounding box `[minX..maxX, minY..maxY, minZ..maxZ]` (must satisfy `1 <= amount <= box volume`). If `x1 > x2`, the builder automatically normalizes the minimum and maximum bounds.

**Common Coordinate Examples**:
```zenscript
// Example A: Classic base block — require 1 block matching <ore:blockIron> directly below the soil at (0, -2, 0)
.condition(<ore:blockIron>, 1, 0, -2, 0, 0, -2, 0)

// Example B: Area count — require at least 4 Gold Blocks in a 3x3 layer below the soil (Y = -2)
.condition(<minecraft:gold_block>, 4, -1, -2, -1, 1, -2, 1)

// Example C: Remove the base block requirement from an existing JSON plant
Plants.modify("resource:diamond_plant")
    .clearConditions()
    .register();
```

---

### 3.6 Light, Growth, Tier & Drop Settings

| Method | Valid Range | Description |
| :--- | :--- | :--- |
| `.minLight(int value)` | `0 <= minLight <= maxLight <= 16` | Minimum light level required to plant and grow (default `10`). |
| `.maxLight(int value)` | `0 <= minLight <= maxLight <= 16` | Maximum light level allowed to plant and grow (default `16`). |
| `.growthChance(double value)` | `0.0 ~ 1.0` | Base growth probability per random tick (default `0.9`). |
| `.growthBonus(double value)` | `0.0 ~ 1.0` | Extra growth probability per point of the `Growth` stat (default `0.025`). |
| `.growthStages(int stages)` | `1 ~ 64` | Explicitly sets the plant's default logical growth stage count, decoupled from `plantTextures.length` (e.g., 8 textures with 20 stages; defaults to texture count when omitted). |
| `.bonemeal(boolean value)` | `true` / `false` | Whether bonemeal and basic fertilizers can be applied (default `true`). |
| `.tier(int value)` | `>= 0` | Plant tier (default `1`). |
| `.weedable(boolean value)` | `true` / `false` | Whether weeds can grow on this plant (default `false`). |
| `.aggressive(boolean value)` | `true` / `false` | Whether the plant spreads aggressively over neighboring crops (default `false`). |
| `.spreadChance(double value)` | `0.0 ~ 1.0` | Base probability to spread or mutate into adjacent cross-crops (default `0.1`). |
| `.spawnChance(double value)` | `0.0 ~ 1.0` | Natural spawn probability (default `0.0`). |
| `.grassDropChance(double value)` | `0.0 ~ 1.0` | Probability to drop from clearing weeds (default `0.0`). |
| `.seedDropChance(double value)` | `0.0 ~ 1.0` | Base probability to drop its seed when broken (default `1.0`). |
| `.seedDropBonus(double value)` | `0.0 ~ 1.0` | Extra seed drop probability per growth stage (default `0.0`). |
| `.enabled(boolean value)` | `true` / `false` | Enables or disables the plant (default `true`). Setting `.enabled(false)` in `modify` disables a built-in JSON plant. |
| `.keepDataOnTrowel(boolean value)` | `true` / `false` | Overrides whether transplanting with a Trowel preserves per-crop `customData`, persistent modifiers, and tooltips (defaults to global config `false` when unset). |
| `.onPlant(...)` / `.onInteract(...)` / `.onFertilize(...)` / `.onGrowthCheck(...)` / `.onGrown(...)` / `.onHarvestPrepare(...)` / `.onHarvested(...)` / `.onRemove(...)` | Event handler | Registers runtime event callbacks bound to this plant (see [Crop Events & Modifiers](./Crop-Events.md)). |

---

### 3.7 Rendering & Textures

AgriCraft Zen++ supports custom seed textures and **1 to 64 plant texture frames**, with **logical growth stage count fully decoupled from texture count** via startup `.growthStages(int)` or runtime per-crop modifiers.

| Method | Valid Input | Description |
| :--- | :--- | :--- |
| `.renderType(String value)` | `"hash"` or `"cross"` (case-insensitive) | Sets the crop model rendering pattern:<br>• `"hash"`: 4-plane `#` pattern (like vanilla wheat)<br>• `"cross"`: 2-plane `X` pattern (like vanilla flowers/saplings) |
| `.seedTexture(String value)` | Resource location (without `.png`) | Sets the texture of the generated AgriCraft seed item, e.g., `"agricraft:items/seed_iron"`. |
| `.plantTextures(String... textures)` | 1 to 64 resource locations (without `.png`) | Sets the crop block texture frames from seedling to mature. When `.growthStages(int)` is not set, the texture count is used as the default stage count. When logical stages differ from texture count, frames map proportionally (`0 → frame 0`, mature `→ last frame`) with no modulo wrap-around. |
| `.texture(String seedTexture, String... plantTextures)` | 1 seed texture + 1 to 64 plant stage textures | Shorthand that sets both `.seedTexture(seedTexture)` and `.plantTextures(plantTextures)`. |

> [!IMPORTANT]
> **Texture Resource ID & Decoupling Rules**:
> 1. Must include a namespace (`namespace:path`) using only lowercase letters, digits, `_`, `.`, `-`, and `/`.
> 2. **Do not include `assets/` or the `.png` file extension!**
>    - Invalid: `"assets/example/textures/blocks/crop_0.png"` or `"example:blocks/crop_0.png"`
>    - Valid: `"example:blocks/crop_0"` (which resolves to `assets/example/textures/blocks/crop_0.png`).
> 3. All textures used at runtime must still be declared at startup so they are stitched into the block texture atlas. For runtime per-crop stage modifiers and explicit frame overrides, see [Crop Events & Modifiers](./Crop-Events.md#5-dynamic-growth-stages-progress-conversion--texture-decoupling).
> 4. Calling `.renderType("cross")` or `.seedTexture(...)` alone in `modify(id)` preserves the existing plant stage textures.
> 5. The Agricultural Journal caps stage preview icons to at most 16 proportionally sampled frames so high stage counts or large texture sets never overflow the page.

**Example: Creating a 4-stage cross-rendered flower crop**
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

## 4. Advanced Item Matching with `PlantStack`

When you need fine-grained control over how a seed, product, block condition, or soil variant matches **Metadata**, **NBT tags**, or **OreDictionary equivalence**, wrap the ingredient with `Plants.stack(IIngredient)`:

| `PlantStack` Method | Default Behavior | Description |
| :--- | :--- | :--- |
| `.ignoreMeta(boolean value)` | `true` if the stack uses wildcard metadata (`<mod:item:*>`), otherwise `false` | Whether to ignore item/block metadata when matching. |
| `.useOreDict(boolean value)` | Always `true` for `IOreDictEntry`; defaults to `false` for `IItemStack` | Whether to enable OreDictionary equivalence matching. |
| `.ignoreTags(String... keys)` | Empty list `[]` | Ignores specific top-level NBT keys when matching (e.g., `.ignoreTags("Damage", "RepairCost")` or `.ignoreTags("*")` to ignore all NBT). Must not contain `null`. |

**Example**:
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
