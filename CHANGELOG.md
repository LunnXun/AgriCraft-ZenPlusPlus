# Changelog

## [2.20.1] - 2026-11-28

### Added
- ProbeZS / ZenScript IntelliSense metadata support: compile mod classes with `javac -parameters` so runtime bytecode preserves real `MethodParameters` names (replacing `arg0`/`arg1`/...) across all ZenScript methods, setters, and functional interfaces, and add `@ZenDoc` documentation annotations across all 34 `mods.agricraft.*` ZenScript API classes, methods, and event handlers (covering valid modifier ops, ranges, and event `source`/`reason`/`hand` values), guarded by `ProbeZSMetadataTest`.
- Complete bilingual documentation wiki under `docs/wiki/` (`en_us` and `zh_cn`) covering getting started, plants, soils, mutations, fertilizers, crop events & dynamic modifiers, advanced examples, VintageFix compatibility notes, and a developer guide, plus a milestone roadmap in `TODO.md`.

### Changed
- Replaced the legacy single-page `docs/zenscript-plants.md` with the structured bilingual wiki under `docs/wiki/` and linked it from `README.md`.

## [2.20.0] - 2026-11-26

### Added
- Optional stable product IDs (`id`) on `AgriProduct` / `PlantProduct` and targeted single-product editing via `PlantBuilder.productAt(int)`, `productById(String)`, `modifyProduct(...)`, and `setProductChance(...)` (`PlantProductModifier` ending with `.build()`), failing fast on ambiguous matches.
- Startup-registered runtime crop event framework with global (`mods.agricraft.Crops`) and plant-specific (`PlantBuilder`) listeners running in deterministic `Global -> Plant` order with per-callback draft/snapshot rollback and rate-limited error logging (`CallbackErrorLimiter`):
  - `onPlant`, `onInteract` (intercepting before default tools and actions), `onFertilize` (capable of overriding `bonemeal(false)`), `onGrowthCheck`, `onGrown` (post-growth notification with `fromStage`, `toStage`, `delta`, `becameMature`), `onHarvestPrepare` (once per harvest across Gain trials), `onHarvested`, and `onRemove` (never fired on chunk unload).
- Per-crop runtime state (`CropInstanceState`): persistent `customData`, persistent/temporary named modifiers (`growthChance`, `growthStages`, `harvestTrials`, `productChance`, `productAmount`, `seedDropChance`) evaluated through a fixed `base -> SET -> ADD -> MULTIPLY -> clamp` pipeline, and synced named tooltips for HWYLA and The One Probe.
- Lazy environment and nearby-player queries on `CropContext` (`light`, weather, time, biome, redstone, bounded `countBlocks`, `nearestPlayer` / `nearbyPlayers` with `FakePlayer`/spectator/dead filtering and read-only player NBT snapshots), plus read-only `tileNbt`, per-plant `.keepDataOnTrowel(boolean)`, and explicit seed-drop NBT tagging via `onRemove`.
- Decoupled dynamic growth stages (1-64): startup `PlantBuilder.growthStages(int)` (optional JSON `growth_stages`) and runtime persistent `event.crop.modifiers.setGrowthStages(...)`, with mature lock (cleared on explicit downgrade via harvest reset, `ItemClipper`, trowel debuff, `event.crop.setStage(int)`, or removal), exact absolute steps in the penalty zone (`effective >= base`), and floored proportional scaling with lossless canonical restoration in the shrink zone (`effective < base`).
- Proportional logical-stage-to-texture mapping replacing modulo wrap-around, `STEM` rendering compatibility without hardcoded stage thresholds, Seed Journal preview capping (up to 16 sampled frames), optional per-crop `event.crop.setRenderStage(int)` / `clearRenderStage()`, and ComputerCraft / OpenComputers `getGrowthStage` support for dynamic stages.
- Base drop chance and per-trial yield hover tooltips on crop product slots in JEI / Had Enough Items and the Agricultural Journal (marking `0%` entries as `Conditional / Scripted`), with localized `en_us` and `zh_cn` strings.
- Automated JUnit and end-to-end ZenScript tests covering single-product editing, crop events, modifiers, rollback, dynamic stages, texture mapping, sync packets, and tooltips (105 tests across 24 suites), plus dedicated-server + two-client multiplayer verification.

### Changed
- Products with `chance = 0.0` remain visible in JEI / HEI and the Agricultural Journal and are ordered after all positive-chance products; runtime modifiers can lift `0.0` products to droppable during harvest.
- `PlantBuilder.plantTextures(...)` and `AgriTexture` now accept 1 to 64 plant texture frames (up from 16).
- `TileEntityCrop` separates full disk NBT from lean client update packets (syncing only tooltips and visual stage metadata -- never `customData`, modifier details, or internal `canonicalStep`) while remaining backward-compatible with legacy saves.

### Known Limitations (WIP)
- `[WIP]` Global `ItemTrowel` settings (`Enable Trowel`, `Trowel Debuff`, `Trowel Preserve Script Data`) in `config/agricraft/config.cfg` are not yet guaranteed across all live server setups; use per-plant `.keepDataOnTrowel(true / false)` in ZenScript instead (see [WIP.md](WIP.md)).

## [2.19.1] - 2026-11-19

### Fixed
- Newly created script soils no longer silently accept dirt. Define each allowed variant explicitly.
- Crop sticks reject planting and trowel transplants when the soil, light, or block conditions are invalid or the space above is blocked. Failed attempts do not consume the seed or empty the trowel.
- JEI cycles eligible soil and ore dictionary block options in the produce and mutation views instead of showing only the first choice. In-world ore dictionary matching is unchanged.

## [2.19.0] - 2026-11-16

First AgriCraft Zen++ release, based on Refitbench AgriCraft 2.18.0.

### Added
- Startup ZenScript APIs for creating and modifying plants, soils, and mutations through CraftTweaker2.
- Preset fertilizer definitions with item or ore dictionary matching, growth ticks, mutation permission, consumption after successful application, and optional bonemeal particles. Script fertilizers take priority over built-in and mod adapters.
- Plant builders covering the existing JSON fields, including seeds, products, soil and block requirements, light, growth, drops, descriptions, and rendering.
- Static item inputs with metadata and NBT support, plus exact ore dictionary name matching.
- Shared loader transactions across all four scripting domains. Failed or aborted loaders discard their staged definitions; invalid individual definitions preserve the previous valid value.
- Stable IDs for existing JSON mutations, derived from their relative paths when no ID is provided.
- API documentation in `docs/zenscript-plants.md` and automated tests for registration, transactions, item matching, textures, and JSON loading.
- GitHub Releases publishing for version tags, including the runtime JAR and this version's changelog entry.

### Changed
- CraftTweaker2 is now required separately. The build and tests use `1.12-4.1.20.711`.
- JSON remains the base configuration, with scripts applied once before the final registries are built. Definitions are not re-applied by runtime reload.
- Custom plant textures retain their actual growth stage count from 1 to 16; default plants retain eight stages.
- Bundled JSON defaults are extracted only when the entire `config/agricraft/json` directory is missing. Existing files, formatting, and deletions are preserved, including an empty directory or deleted `json/defaults`.
- Server-synchronized JSON caches now use `config/agricraft/cache/json`, separate from local definitions. Script definitions are not written into bundled defaults.
- Fork branding, maintainer attribution, packaged license notices, and build setup. Gradle runs on Java 25; compilation and tests target Java 8.

### Fixed
- Ore dictionary block conditions retain the exact requested dictionary name instead of relying on a representative item's other dictionary entries.
- Plant textures no longer gain wheat stages when fewer than eight are supplied, or silently lose stages above eight.
- Bundled JSON resource discovery in development runs.
- The Forge mod version now follows the build version, and the update URL follows the configured metadata instead of legacy placeholders.

### Installation Notes
- Requires Minecraft 1.12.2, Forge (or a compatible Cleanroom environment), and CraftTweaker2. Cleanroom is optional; standard Forge uses Java 8.
- Install `agricraft-2.19.0.jar` in place of the original AgriCraft JAR. InfinityLib is included.
- Clients and servers must use the same mod version, scripts, and custom texture resources. Texture resources must be available at startup.
- Fertilizers use fixed presets; arbitrary script callbacks and runtime registration are outside this release's scope.
- To regenerate bundled JSON defaults, remove the entire `config/agricraft/json` directory before startup. Removing only files or `json/defaults` does not regenerate them, and updates do not automatically add defaults to an existing directory.

## [2.18.0] - 2026-05-31

### Added
- Configuration for how water pads are created, that can be used to circumvent overlapping mod interactions
- Configuration for bonemealing AgriCraft crops
- Language keys for seeds, crops, soils, tooltips and player messages

### Changed
- Maximum crop stat allowed value now increased to max byte

### Fixed
- Bonemealing logic
- Right-clicking logic, now streamlined and optimized

## [2.17.3] - 2026-05-17

### Fixed
- Ambiguity introduced when reobfuscation (IItemHandler <-> IInventory: getStackInSlot)

## [2.17.2] - 2026-03-23

### Fixed
- Fixed normal irrigation channel recipe
- Fixed normal/full irrigation channel conversion recipes not properly copying NBT

## [2.17.1] - 2026-03-16

### Fixed
- Check if a feature is enabled before registering it's recipes

## [2.17.0] - 2026-02-17

### Changed
- Optimized suppression of model errors

### Fixed
- Collision not added on the bottom side of tanks, now it is only ignored when there is another tank below it

### Added
- WAILA/HWYLA support for crop sticks
- TerraFirmaCraft and TFC Rocks+ native soil support

## [2.16.0] - 2026-02-16

### Fixed
- Ambient Occlusion on some selected blocks

### Added
- Proper collision for water tanks

## [2.15.0] - 2026-02-12

### Fixed
- Description not showing up in mod information
- Biomes O' Plenty Compatibility. (PLEASE REFRESH AGRICRAFT CONFIGS!)

## [2.14.0] - 2026-02-12

### Changed
- Cleaning up wood type registrations

### Fixed
- Some recipes still being duplicates

## [2.13.0] - 2026-02-10

### Changed
- Combined InfinityLib, AgriCore, AgriPlants, AgriCraft altogether

### Fixed
- Lighting on blocks in-world and in-GUIs.
- Recipes not differentiated from each other, and being grouped in JEI/HEI together.

### Removed
- Reflections library which incurred a lot of memory usage in instances.
