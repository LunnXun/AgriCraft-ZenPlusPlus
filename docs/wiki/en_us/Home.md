# AgriCraft Zen++ Wiki

[🌐 简体中文](../zh_cn/Home.md) | [Bilingual Root Index](../Home.md)

Welcome to the official **AgriCraft Zen++** Wiki!

**AgriCraft Zen++** is an enhanced fork of [Refitbench/AgriCraft](https://github.com/Refitbench/AgriCraft) for Minecraft 1.12.2. Built for modpack developers and power users, it introduces comprehensive startup **CraftTweaker (ZenScript)** scripting support along with non-destructive JSON management, strict planting requirement enforcement, and JEI alternative cycling.

---

## Table of Contents

| Page | Summary |
| :--- | :--- |
| **[Getting Started](./Getting-Started.md)** | Prerequisites, recommended editing tools, startup loading lifecycle, read-only JSON & script-only setups, and your first complete ZenScript example. |
| **[Plants Scripting](./Plants.md)** | Complete API reference, default values, and usage examples for `mods.agricraft.Plants`, `PlantBuilder`, `PlantStack`, `PlantProduct`, `PlantProductModifier`, and `PlantCondition`. |
| **[Soils Scripting](./Soils.md)** | Complete API reference for `mods.agricraft.Soils` and `SoilBuilder`, creating custom soils, modifying built-in soils, and configuring block state variants. |
| **[Mutations Scripting](./Mutations.md)** | Complete API reference for `mods.agricraft.Mutations` and `MutationBuilder`, plus the automatic stable ID derivation rules for legacy JSON mutations. |
| **[Fertilizers Scripting](./Fertilizers.md)** | Complete API reference for `mods.agricraft.Fertilizers` and `FertilizerBuilder`, registering custom crop growth and mutation-triggering items. |
| **[Crop Events & Modifiers](./Crop-Events.md)** | Global `mods.agricraft.Crops` and plant-level event callbacks, per-crop `customData`, named modifiers, dynamic growth stages & texture mapping, environment & nearby player queries, and synced HWYLA/TOP tooltips. |
| **[Advanced Mechanics & Examples](./Advanced-and-Examples.md)** | Item and OreDict matching behavior, list operation ordering, atomic loader transactions & rollback rules, custom textures & multiplayer sync, cookbook examples, and troubleshooting. |
| **[Developer Guide](./Developer-Guide.md)** | Local build & IDEA setup (Java 25 daemon + Java 8 toolchain), two-tier registry architecture, step-by-step guide to adding new ZenScript methods, and JUnit 5 test suite reference. |

---

## ZenScript Entry Points at a Glance

Inside your `.zs` scripts, you can manage all core AgriCraft registries and runtime crop events through five entry classes:

```zenscript
import mods.agricraft.Plants;
import mods.agricraft.Soils;
import mods.agricraft.Mutations;
import mods.agricraft.Fertilizers;
import mods.agricraft.Crops;
```

| Entry Class | Supported Entry Methods | Scope |
| :--- | :--- | :--- |
| `mods.agricraft.Plants` | `create(id)`, `modify(id)`, `stack(...)`, `product(...)`, `condition(...)` | Create or modify crop definitions (seeds, harvest products, growth conditions, light range, textures, and plant-level event callbacks) |
| `mods.agricraft.Soils` | `create(id)`, `modify(id)` | Create or modify crop soils and their matching block variants |
| `mods.agricraft.Mutations` | `create(id)`, `modify(id)` | Create or modify two-parent cross-breeding mutation recipes and probabilities |
| `mods.agricraft.Fertilizers` | `create(id)` | Register runtime preset fertilizer adapters (growth tick, mutation triggering, item consumption, particles) |
| `mods.agricraft.Crops` | `onPlant`, `onInteract`, `onFertilize`, `onGrowthCheck`, `onGrown`, `onHarvestPrepare`, `onHarvested`, `onRemove` | Register global crop event callbacks (executed before plant-level callbacks) |

> [!IMPORTANT]
> Every builder chain **must end with `.register()`** to submit its changes. A builder instance can only be registered once.

---

## Key Highlights of AgriCraft Zen++

1. **Native ZenScript Definitions & Patches**: Create new plants, soils, mutations, and custom fertilizers directly in `scripts/`, or selectively patch individual fields on existing JSON definitions without duplicating entire JSON files.
2. **Non-Destructive JSON Configuration**: Bundled JSON defaults are extracted **only** when the `config/agricraft/json` directory does not exist at all. Once created, your edits, formatting, and deleted files (even deleting the entire `defaults/` folder) are permanently preserved and never overwritten on startup.
3. **Precise Item, NBT & OreDict Support**:
   - Inputs (seed recognition, soil blocks, nearby block conditions, fertilizer items) support concrete item stacks (with metadata, NBT, and ignored NBT tag keys) as well as OreDictionary entries (`IOreDictEntry`, matching all registered members).
   - JEI automatically cycles through all eligible soil variants and OreDict block condition alternatives in produce and mutation views.
4. **Strict Planting & Transplant Validation**: Planting seeds into crop sticks or transplanting crops with a trowel immediately validates compatible soil, light level, nearby block conditions, and free overhead space. Unsuccessful attempts never consume the seed or empty the trowel.
5. **Dynamic 1 to 64 Growth Stages & Texture Decoupling**: Decouple logical growth stages (`1..64`) from plant texture count at startup via `.growthStages(int)` or dynamically per crop via persistent stage modifiers — complete with mature lock, proportional shrink/restore, proportional texture mapping, and optional render-frame overrides.
6. **Atomic Transactions & Fault Isolation**: Operations are staged per CraftTweaker loader. If a loader fails or errors, its staged definitions are rolled back cleanly; an invalid individual builder logs the exact script file and line number and is skipped while preserving the previous valid definition.
