# Getting Started

[← Back to Wiki Home](./Home.md) | [🌐 简体中文](../zh_cn/Getting-Started.md)

This page covers installing **AgriCraft Zen++**, setting up recommended script editing tools, understanding the startup loading order and JSON management rules, and writing your first custom crop script.

---

## 0. Prerequisites & Recommended Tools

We strongly recommend using [Visual Studio Code](https://code.visualstudio.com/) with the **ZenScript IntelliSense** extension to write your scripts. It drastically reduces workload and saves you from constantly looking up method names in the Wiki.

*If you have already installed the mod and launched the game successfully, you can skip the installation notes below:*

- **Installation**: Use the `agricraft-<version>.jar` release from this fork (e.g., `agricraft-2.20.0.jar`) to **replace** the original AgriCraft JAR. `InfinityLib`, `AgriCore`, and `AgriPlants` are all bundled inside—**do not** download `InfinityLib` separately.
- **Minecraft Version**: `1.12.2` (supports standard Forge on Java 8, or a compatible Cleanroom environment).
- **Required Dependency**: [CraftTweaker](https://www.curseforge.com/minecraft/mc-mods/crafttweaker/files/8051578), minimum recommended version `1.12-4.1.20.711` (used for development and automated tests).
- **Highly Recommended Companion Mods**:
  - [ProbeZS](https://github.com/friendlyhj/ProbeZS): Dumps `.dzs` declaration files on startup so that **ZenScript IntelliSense** in VS Code provides full autocompletion and parameter hints for `mods.agricraft.*`!
  - [Resource Loader](https://www.curseforge.com/minecraft/mc-mods/resource-loader): Allows loading custom seed and crop textures directly from `resources/<namespace>/textures/...`.

> [!IMPORTANT]
> **VintageFix Compatibility**:
> If [VintageFix](https://www.curseforge.com/minecraft/mc-mods/vintagefix) is installed, **disable `mixin.mod_opts.agricraft`** in its configuration (inherited from upstream Refitbench/AgriCraft), otherwise the game may crash.

> [!WARNING]
> **Multiplayer & Dedicated Server Notice**:
> AgriCraft Zen++ scripts are **startup configurations**. They are not re-applied by runtime `/ct reload` commands.
> In multiplayer, **both the server and all clients must launch with the exact same mod version, `.zs` scripts, and custom texture assets**.

---

## 1. Startup & Loading Order

During game startup, AgriCraft Zen++ builds its registries in the following sequence:

```
1. Load local JSON configurations (config/agricraft/json)
       ↓
2. CraftTweaker executes .zs scripts and stages all submitted (.register()) operations
       ↓
3. Apply committed script operations in dependency order:
   (1) Soils  →  (2) Plants  →  (3) Mutations
       ↓
4. Build final AgriApi registries and stitch the Texture Atlas
       ↓
5. Apply Fertilizers script operations and lock the script coordinator
```

Because **Soils are applied before Plants, and Plants are applied before Mutations**, you can define a new soil, create a new plant that grows on that soil, and register a cross-breeding mutation for that plant all within the same `.zs` script without worrying about execution order!

---

## 2. JSON Configuration Management (Important Changes)

In legacy AgriCraft, editing or deleting default JSON files often resulted in them being overwritten or restored on the next launch. **AgriCraft Zen++ completely redesigns this behavior**:

1. **Defaults Extracted Only Once**: Bundled default JSON files are extracted **only** when the `config/agricraft/json` directory **does not exist at all**.
2. **Strictly Read-Only Afterwards**: Once `config/agricraft/json` exists, loading JSON is read-only:
   - Your edits and custom formatting in existing JSON files are preserved intact.
   - Deleted JSON files or subdirectories are **never restored automatically**.
   - The legacy `Enable JSON Writeback` config option is no longer used.
   - Definitions created or modified via ZenScript take effect in memory and are **not** written into `config/agricraft/json/defaults`.
3. **Enabling a "Script-Only" Setup**:
   - If you want to remove all built-in plants and mutations and define everything purely in ZenScript, keep the `config/agricraft/json` directory itself and delete the `defaults` subdirectory inside it (you may keep `soils` or define your own soils via `Soils.create(...)`). An empty `json` folder is also preserved without triggering default extraction.
4. **Regenerating Default JSONs**:
   - To restore all bundled default JSON files, simply **delete the entire `config/agricraft/json` folder** before starting the game.
5. **Isolated Multiplayer Cache**:
   - Client caches of server-synchronized JSON definitions are stored separately in `config/agricraft/cache/json` and never touch your local `config/agricraft/json` directory.

---

## 3. First Complete Example: Creating Your First Custom Crop

Create `scripts/agricraft_demo.zs` in your instance directory and add the following script:

```zenscript
import mods.agricraft.Soils;
import mods.agricraft.Plants;
import mods.agricraft.Mutations;
import mods.agricraft.Fertilizers;

// 1. Create a custom iron-rich soil (accepts Iron Blocks or Coarse Dirt)
Soils.create("demo:iron_rich_soil")
    .name("Iron-Rich Soil")
    .variant(<minecraft:iron_block>)
    .variant(<minecraft:dirt:1>)
    .register();

// 2. Create a custom iron plant that grows on that soil
Plants.create("demo:iron_plant")
    .name("Ferrous Crop")
    .seedName("Ferrous Seeds")
    .description("A metallic crop that extracts iron from rich soil.")
    .descriptionTranslation("zh_cn", "从富铁土壤中汲取铁元素的金属作物。")
    .seed(<minecraft:melon_seeds>)
    .soil("demo:iron_rich_soil")
    .soil("farmland_soil") // Also allow planting on regular farmland
    .condition(<ore:blockIron>, 1, 0, -2, 0, 0, -2, 0) // Require an iron block 2 blocks below the crop
    .product(<minecraft:iron_ingot>, 1, 2, 0.75, true)
    .product(<minecraft:iron_nugget>, 2, 5, 1.0, true)
    .growthChance(0.85)
    .growthBonus(0.025)
    .tier(2)
    .register();

// 3. Modify vanilla wheat to increase its base growth chance
Plants.modify("vanilla:wheat_plant")
    .growthChance(0.95)
    .register();

// 4. Add a cross-breeding mutation: Wheat + Carrot -> Ferrous Crop
Mutations.create("demo:iron_plant_mutation")
    .child("demo:iron_plant")
    .parents("vanilla:wheat_plant", "vanilla:carrot_plant")
    .chance(0.35)
    .register();

// 5. Register Gold Nuggets as a custom fertilizer that can trigger mutations
Fertilizers.create("demo:gold_nugget_fertilizer")
    .item(<minecraft:gold_nugget>)
    .growthTick()
    .canTriggerMutation(true)
    .consume(1)
    .particle("bonemeal")
    .register();
```

### Key Difference Between `create(id)` and `modify(id)`

| Method | If Target ID Does Not Exist | If Target ID Already Exists (from JSON or earlier script) |
| :--- | :--- | :--- |
| **`create(id)`** | Creates a brand-new definition starting from explicit AgriCraft defaults. | **Completely replaces** the existing definition (any fields not set on the builder reset to defaults rather than merging). |
| **`modify(id)`** | Logs a warning (`Cannot modify missing ...`) and skips the operation. | **Incremental patch**: only updates the fields you explicitly call on the builder; every other field (localization, soils, textures, requirements) is retained intact. |

---

## Next Steps

- Learn every plant setting, block condition coordinate offset, and texture method: [Plants Scripting](./Plants.md)
- Manage custom soils and block state variants: [Soils Scripting](./Soils.md)
- Configure mutations and look up built-in mutation IDs: [Mutations Scripting](./Mutations.md)
- Register custom fertilizers: [Fertilizers Scripting](./Fertilizers.md)
- Explore OreDict/NBT matching rules, fault tolerance, and cookbook scripts: [Advanced Mechanics & Examples](./Advanced-and-Examples.md)
