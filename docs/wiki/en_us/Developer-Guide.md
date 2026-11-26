# Developer Guide

[← Advanced Mechanics & Examples](./Advanced-and-Examples.md) | [Back to Wiki Home](./Home.md) | [🌐 简体中文](../zh_cn/Developer-Guide.md)

Welcome to the **AgriCraft Zen++** developer guide! This document is written for contributors who want to explore the codebase, fix bugs, extend the ZenScript API, or submit Pull Requests. It covers setting up a local build environment, understanding the two-tier architecture, and adding new ZenScript methods with unit tests in minutes.

---

## 1. Local Development Environment Setup

This project builds with **RetroFuturaGradle (RFG) 2.0.2** and **Gradle 9.2.1**. Thanks to Gradle's toolchain auto-provisioning, you don't need to manually juggle system environment variables.

### 1.1 The Dual-Java Setup (Important!)
Before importing the project, understand the two distinct Java versions used:
- **Gradle Daemon JVM**: Requires **Java 25**.
  - `gradle/gradle-daemon-jvm.properties` automatically selects or downloads Java 25 for the Gradle daemon, even if your shell's `JAVA_HOME` points to Java 8.
- **Compilation, Unit Tests & Minecraft Runtime Toolchain**: Uses **Java 8** (`JavaLanguageVersion.of(8)`, preferring Azul Zulu 8).
  - **Do not** change the project's Java language level to 25 in your IDE! All mod and test source code must remain strictly **Java 8 compatible** (`use_modern_java_syntax = false`).

### 1.2 Essential Gradle Commands

Run these commands from the repository root in PowerShell or bash:

```powershell
# 1. Compile the mod, run all JUnit 5 tests, and produce packaged JARs under build/libs/
.\gradlew.bat build

# 2. Run unit tests only (completes in a few seconds — use this frequently during development!)
.\gradlew.bat test

# 3. Launch the development Minecraft client (includes CraftTweaker and JEI)
.\gradlew.bat runClient

# 4. Launch the development Minecraft server
.\gradlew.bat runServer
```

### 1.3 Importing into IntelliJ IDEA
1. Open the repository root folder in IntelliJ IDEA.
2. Go to **Settings -> Build, Execution, Deployment -> Build Tools -> Gradle**:
   - **Use Gradle from**: `gradle-wrapper.properties file`.
   - **Gradle JVM**: Select **Java 25**.
3. Go to **File -> Project Structure -> Project**:
   - Keep **Project SDK** and **Project language level** set to **Java 8 (1.8)**.
4. Once Gradle sync finishes, IDEA automatically generates the `1. Run Client` and `2. Run Server` run configurations.

---

## 2. Repository & Package Architecture

Inherited from Refitbench's cleanup, this repository uses an **All-In-One (AIO)** layout that merges three formerly separate repositories (`AgriCore`, `InfinityLib`, and `AgriCraft`) into a single source tree under `src/main/java`:

```
src/main/java/
├── com/agricraft/agricore/              # [1] AgriCore: Minecraft-independent data & JSON layer
│   ├── core/AgriCore.java               #     Central singleton holding raw AgriSoils / AgriPlants / AgriMutations
│   ├── json/AgriLoader.java             #     Read-only JSON directory walker and GSON deserializer
│   ├── plant/                           #     Raw data models: AgriPlant, AgriSoil, AgriMutation, AgriStack, etc.
│   ├── registry/                        #     Raw in-memory registries (prior to Minecraft Block/ItemStack resolution)
│   └── util/ResourceHelper.java         #     One-time default JSON extraction (only runs if config/agricraft/json is missing)
│
├── com/infinityraider/infinitylib/      # [2] InfinityLib: Bundled foundation library (registration, networking, rendering, proxies)
│
└── com/infinityraider/agricraft/        # [3] AgriCraft Main Mod: Minecraft 1.12.2 gameplay implementation
    ├── AgriCraft.java                   #     @Mod entrypoint; hooks CraftTweakerLifecycle.register() in its constructor
    ├── api/v1/                          #     Public AgriApi interfaces (IAgriPlant, IAgriSoil, IAgriFertilizer, etc.)
    ├── impl/v1/                         #     Concrete AgriApi registry implementations
    ├── core/                            #     Bridge layer: CoreHandler wraps AgriCore models into JsonPlant/JsonSoil for AgriApi
    ├── tiles/TileEntityCrop.java        #     Crop sticks TileEntity (planting validation, growth ticks, cross-breeding, harvest)
    ├── items/ItemTrowel.java            #     Trowel item (enforces growth requirements when transplanting)
    ├── compat/
    │   ├── crafttweaker/                # ★ [CORE] AgriCraft Zen++ CraftTweaker/ZenScript implementation
    │   └── jei/                         #     JEI plugin (GrowthRecipeInputs cycles soil variants and OreDict condition blocks)
    └── network/json/                    #     Server-to-client JSON sync packets (cached in config/agricraft/cache/json)
```

### The Two-Tier Registry Design (`AgriCore` vs. `AgriApi`)

The most important architectural concept in AgriCraft is its **two-tier data pipeline**:
1. **Tier 1 — Raw Data Layer (`AgriCore`)**:
   - Holds `AgriSoil`, `AgriPlant`, `AgriMutation`, and `AgriStack`.
   - These objects are direct **in-memory representations of JSON definitions** (items are stored as strings like `"minecraft:wheat"` or `"oredict:blockIron"`), which makes them trivial to serialize over the network to clients.
   - **ZenScript's `Soils`, `Plants`, and `Mutations` builders operate directly on this layer!**
2. **Tier 2 — Runtime Gameplay Layer (`AgriApi`)**:
   - At the end of `FMLInitializationEvent` (`CoreHandler.init()`), AgriCraft calls `ScriptRegistries.applyCoreData()` to apply all committed ZenScript patches onto `AgriCore`, validates them, wraps them into `JsonSoil` (`IAgriSoil`), `JsonPlant` (`IAgriPlant`), and `Mutation` (`IAgriMutation`), and registers them into `AgriApi`.
   - **Fertilizers (`Fertilizers`)** are runtime adapters rather than JSON data, so `ScriptRegistries.applyFertilizersAndClose()` runs at the start of `FMLPostInitializationEvent` (`IProxy.postInitStart`) to register `ScriptedFertilizer` instances into `AgriApi.getFertilizerRegistry()`.

---

## 3. Deep Dive: CraftTweaker (`compat.crafttweaker`) Module

All ZenScript integration lives in `com.infinityraider.agricraft.compat.crafttweaker` and follows a clean **`Entry -> Builder -> Patch -> Data -> Registry`** pattern:

| Layer | Classes | Responsibility |
| :--- | :--- | :--- |
| **1. Zen Entry Points** | `Plants`, `Soils`, `Mutations`, `Fertilizers` | Annotated with `@ZenRegister` and `@ZenClass("mods.agricraft.XXX")`. Expose static factory methods (`create(id)`, `modify(id)`, `stack(...)`, etc.) to `.zs` scripts. |
| **2. Fluent Builders** | `PlantBuilder`, `SoilBuilder`, `MutationBuilder`, `FertilizerBuilder` | Expose fluent `@ZenMethod` configuration calls. Mutations to fields are recorded into an internal `Patch` instance until `.register()` is called. Immediately flags obviously invalid arguments (e.g., `null`, out-of-range probabilities) via `invalid(msg)`. |
| **3. Change Patches** | `PlantPatch`, `SoilPatch`, `MutationPatch`, `FertilizerPatch` | Stores only the deltas requested by the script. Unset scalar fields remain `null` (so `modify` retains existing values). List modifications (`seedOperations`, etc.) are stored as `List<Consumer<List<...>>>` so `add`, `set`, and `clear` replay in exact call order. |
| **4. Mutable Snapshots** | `PlantData`, `SoilData`, `MutationData` | Provides deep-copying between immutable/shared `AgriPlant`/`AgriSoil`/`AgriMutation` objects and mutable builder state (`defaults(id)` for `create`, `from(existing)` for `modify`, and `toPlant()` to build the final candidate). |
| **5. Transactions & Registries** | `CraftTweakerLifecycle`, `ScriptTransactionCoordinator`, `XXXScriptRegistry` | Hooks CraftTweaker loader events (`Started`, `Finished`, `Aborted`) and `ILogger.logError`. Commits staged patches only if a loader completes without errors and is not a `/ct syntax` run, then applies and validates candidates during `init` / `postInit`. |

### FML Lifecycle & Script Execution Timeline

```mermaid
sequenceDiagram
    participant FML as Forge Lifecycle
    participant CT as CraftTweaker
    participant Coord as ScriptTransactionCoordinator
    participant Core as CoreHandler / AgriCore
    participant API as AgriApi Registries

    FML->>Coord: @Mod Constructor: CraftTweakerLifecycle.register()
    FML->>Core: preInit: Initialize AgriCore & load local JSONs into AgriCore
    Note over FML,CT: CraftTweaker runs startup scripts (between PreInit & Init)
    CT->>Coord: CrTLoaderLoadingEvent.Started -> begin(loader)
    CT->>Coord: Script calls Builder.register() -> submit(patch)
    CT->>Coord: CrTLoaderLoadingEvent.Finished -> finish(loader) (Commits if no errors)
    FML->>Core: initEnd: CoreHandler.init()
    Core->>Coord: ScriptRegistries.applyCoreData()
    Coord->>Core: 1. SoilScriptRegistry.apply() -> Updates AgriCore.getSoils()
    Coord->>Core: 2. PlantScriptRegistry.apply() -> Updates AgriCore.getPlants()
    Coord->>Core: 3. MutationScriptRegistry.apply() -> Updates AgriCore.getMutations()
    Core->>API: initSoils() / initPlants() / initMutations() -> Populates AgriApi
    FML->>Coord: postInitStart: ScriptRegistries.applyFertilizersAndClose()
    Coord->>API: 4. FertilizerScriptRegistry.apply(true) -> Registers adapters & closes Coordinator
```

---

## 4. Step-by-Step Guide: Adding a New ZenScript Method

Suppose you want to expose a new property on `PlantBuilder` (or add a new option to `FertilizerBuilder`). Follow this standard 5-step workflow:

### Step 1: Add a Nullable Field to the `Patch` Class
In `PlantPatch.java`, declare a boxed field (using boxed types like `Boolean`, `Double`, `Integer` allows `null` to represent "unchanged in `modify` mode"):
```java
Boolean myNewFlag;
```
Apply it inside `PlantPatch.apply(PlantData source)`:
```java
if (myNewFlag != null) data.myNewFlag = myNewFlag;
```

### Step 2: Copy the Field in the `Data` Class
In `PlantData.java`, ensure the field is initialized in `defaults(id)` and copied in `from(AgriPlant)`, `copy()`, and `toPlant()`.

### Step 3: Expose the `@ZenMethod` on the `Builder` Class
In `PlantBuilder.java`, add the fluent method annotated with `@ZenMethod`. Always check `open()` first so a registered builder cannot be mutated after `.register()`:
```java
@ZenMethod
public PlantBuilder myNewFlag(boolean value) {
    if (open()) {
        patch.myNewFlag = value;
    }
    return this;
}
```
If the parameter has domain constraints, call `invalid("Descriptive error message")` when validation fails and return `this`.

### Step 4: Add Cross-Field or Registry Validation in `ScriptRegistry.validate(...)`
If the setting requires cross-field validation (like `minLight <= maxLight`) or checks another registry (like verifying a soil ID exists), throw an `IllegalArgumentException("Reason")` inside `PlantScriptRegistry.validate(AgriPlant plant, PlantPatch patch)`. The registry automatically catches it, logs the script filename and line number, and preserves the previous valid definition.

### Step 5: Write a Unit Test!
Add a `@Test` method in `src/test/java/com/infinityraider/agricraft/compat/crafttweaker/` (e.g., `PlantScriptRegistryTest.java` or `PlantScriptZenTest.java`) and run `.\gradlew.bat test` to verify!

---

## 5. Unit Test Suite Overview

AgriCraft Zen++ includes a fast JUnit 5 test suite under `src/test/java` that runs **without launching a full Minecraft client**:

| Test Class | What It Tests |
| :--- | :--- |
| `PlantScriptZenTest` | Invokes the real CraftTweaker ZenScript compiler (`ScriptProviderCustom`) on `.zs` script strings to verify `@ZenClass` and `@ZenMethod` bindings end-to-end. |
| `PlantScriptRegistryTest` | Tests `PlantBuilder` defaults, `create` replacement vs. `modify` retention, list operation ordering (`add`/`set`/`clear`), loader error rollback, `/ct syntax` isolation, and invalid builder skipping. |
| `PlantStackTest` | Tests `PlantStack` resolution for static `IItemStack`s, metadata, NBT, `ignoreTags`, and `IOreDictEntry`, as well as rejection of dynamic transformers and compound ingredients. |
| `PlantScriptIntegrationTest` | Uses `Bootstrap.register()` to verify 1/8/16 growth stage textures, NBT survival across network packet serialization, in-world OreDict block condition counting, and JEI `ProduceRecipeWrapper` / `MutationRecipeWrapper` input cycling. |
| `ScriptDomainTest` | Tests `Soils`, `Mutations`, and `Fertilizers` creation/modification, legacy mutation path ID derivation, OreDict soils/seeds, and cross-domain atomic loader rollback. |
| `TileEntityCropPlantingTest` | Tests crop sticks planting and trowel transplanting against soil, light, block conditions, and overhead space requirements, verifying that failed attempts never consume seeds or empty the trowel. |
| `AgriLoaderTest` / `JsonDefaultsTest` | Verifies one-time extraction of `config/agricraft/json`, preservation of user edits and file deletions, and support for empty/script-only JSON directories. |

---

## 6. Coding Conventions & Release Workflow

1. **Maintain Strict Java 8 Compatibility**: Avoid Java 9+ syntax or APIs (`var`, `List.of()`, switch expressions, etc.).
2. **Never Clobber User JSONs**: Any changes to JSON loading must keep `AgriLoaderTest` and `JsonDefaultsTest` green and must never write back files into `config/agricraft/json`.
3. **Graceful Script Error Handling**: User mistakes in `.zs` scripts must **never crash the game with an uncaught exception**. Always mark builders invalid via `invalid(...)` or catch validation exceptions in `Registry.apply()` and log them through `ScriptTransactionCoordinator.log(...)` so the faulty definition is skipped cleanly.
4. **Releasing a New Version**:
   - Bump `mod_version` in `gradle.properties`.
   - Add a matching version section at the top of `CHANGELOG.md` (e.g., `## [2.19.2] - YYYY-MM-DD`).
   - Push a matching Git tag (e.g., `v2.19.2` or `2.19.2`). GitHub Actions (`.github/workflows/deploy.yml`) will automatically build and test the project, extract the matching `CHANGELOG.md` entry as release notes, and publish the runtime JAR to GitHub Releases.
