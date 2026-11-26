# Crop Events, Per-Crop State & Modifiers

[← Back to Wiki Home](./Home.md) | [← Plants Scripting](./Plants.md) | [Advanced Mechanics & Examples →](./Advanced-and-Examples.md) | [🌐 简体中文](../zh_cn/Crop-Events.md)

AgriCraft Zen++ allows registering **startup event callbacks** that fire lazily on discrete crop events at runtime. You can implement per-crop infusions, conditional drops, perennial crops, environmental bonuses, nearby player NBT checks, and named modifiers — without mutating shared plant definitions or turning crop sticks into ticking tile entities.

```zenscript
import mods.agricraft.Crops;
import mods.agricraft.Plants;
```

---

## 1. Dual Entry Registration & Execution Order

Every crop event can be registered both **globally** and **per plant**:

| Entry Point | Scope | Example |
| :--- | :--- | :--- |
| `mods.agricraft.Crops` | All plants | `Crops.onHarvestPrepare(function(event) { ... });` |
| `PlantBuilder` (`Plants.create/modify`) | Single plant ID | `.onHarvestPrepare(function(event) { ... })` (must end with `.register()`) |

### Execution & Safety Rules
1. **Deterministic Order**: **Global listeners run first, followed by plant-specific listeners**; within each scope, handlers run in script load/registration order.
2. **Multiple `modify` Calls**: Repeated `Plants.modify(id)` calls append callbacks in order; `Plants.create(id)` replaces prior plant-level callbacks for that ID.
3. **Atomic Startup & Per-Callback Rollback**:
   - If a `PlantBuilder` fails startup validation (or its loader fails/aborts), its callbacks are never registered.
   - At runtime, each listener executes against an isolated **draft snapshot**. If a listener throws an exception, **only that listener's partial changes are rolled back** while the crop's previous state and remaining listeners stay intact. Repeated runtime errors are rate-limited per `(scope, eventType, scriptOrigin)`.

---

## 2. Event Reference

### 2.1 `onPlant` (`CropPlantEvent`)
Fires after standard planting checks pass and right before the seed is committed to the crop. You can cancel planting or pre-populate initial `data` / `modifiers` / `tooltips` (committed only if not canceled).

| Member | Type | Description |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | Target crop context (`plantId`, `growth`/`gain`/`strength` already reflect the incoming seed). |
| `event.source` | `string` | `"PLAYER"`, `"AUTOMATED"`, `"SPREAD"`, `"MUTATION"`, `"SPAWN"`, or `"TROWEL"`. |
| `event.player` | `IPlayer` (nullable) | Planting player (`null` for automated/spread/mutation/spawn). |
| `event.seedItem` | `IItemStack` (nullable) | Read-only copy of the planted seed stack (for reading seed NBT; `null` for spread/mutation/spawn). |
| `event.canceled` / `event.cancel()` | `bool` | Cancels planting without consuming the seed (or cancels spread/mutation/spawn). |

### 2.2 `onInteract` (`CropInteractEvent`)
Fires when a player right-clicks a **planted crop**, running **first before all default actions and AgriCraft tools** (Rake, Clipper, Trowel, Debugger, fertilizers, and harvesting).

| Member | Type | Description |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | Target crop context. |
| `event.player` | `IPlayer` | Interacting player. |
| `event.hand` | `string` | `"MAIN_HAND"` or `"OFF_HAND"`. |
| `event.heldItem` | `IItemStack` (nullable) | Read-only copy of the held item (`null` when empty-handed). |
| `event.consumeHeldItem(int count)` | method | Consumes held items on commit (skips Creative mode by default; overload `consumeHeldItem(count, ignoreCreative)`). |
| `event.canceled` / `event.cancel()` | `bool` | Blocks all subsequent default handling, including AgriCraft tools, fertilizers, and harvest. |

### 2.3 `onFertilize` (`CropFertilizeEvent`)
Fires when bonemeal or a scripted fertilizer is applied to a planted crop.

| Member | Type | Description |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | Target crop context. |
| `event.player` | `IPlayer` (nullable) | Player applying fertilizer (`null` for automated dispensers/machines). |
| `event.fertilizerItem` | `IItemStack` (nullable) | Read-only copy of the fertilizer stack. |
| `event.fertilizerId` | `string` (nullable) | `"minecraft:bonemeal"` for bonemeal, or the registered scripted fertilizer ID. |
| `event.canTriggerMutation` | `bool` | Whether this fertilizer can trigger cross-crop mutations. |
| `event.allowed` | `bool` (read/write) | Defaults to the plant's `bonemeal` flag; set `true` to override `bonemeal(false)` or `false` to block. |
| `event.consumeItem` | `bool` (read/write) | Whether to consume the fertilizer item on success (default `true`). |
| `event.skipDefaultGrowth` | `bool` (read/write) | If `true`, accepts the fertilization (honoring `consumeItem`) without running the default growth check. |
| `event.canceled` / `event.cancel()` | `bool` | Rejects the fertilization completely (no growth, no item consumption). |

### 2.4 `onGrowthCheck` (`CropGrowthCheckEvent`)
Fires **before** an immature planted crop rolls for growth (`event.crop.stage` still reflects the pre-growth stage; use `onGrown` to update stage-dependent tooltips or react after growth actually succeeds).

| Member | Type | Description |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | Target crop context. |
| `event.source` | `string` | `"NATURAL"` (random tick) or `"FERTILIZER"`. |
| `event.player` | `IPlayer` (nullable) | Fertilizing player (`null` on natural ticks). |
| `event.baseFertile` | `bool` (read-only) | Standard fertility check result (soil, headroom, light, block conditions). |
| `event.fertile` | `bool` (read/write) | Effective fertility used for this tick; can override standard requirements. |
| `event.growthStep` | `int` (read/write) | Stages advanced on a successful roll (default `1`, must be `>= 0`). |
| `event.modifiers` | `CropModifiers` | Event-scoped temporary modifiers (`growthChance`). |
| `event.canceled` / `event.cancel()` | `bool` | Cancels growth for this check. |

### 2.5 `onGrown` (`CropGrownEvent`)
Non-cancelable post-growth notification fired **after** a crop actually advances stages via natural ticks, sprinklers, or fertilizer. Ideal for refreshing stage-dependent synced `tooltips`, tracking growth counters, or reacting to `becameMature`.

| Member | Type | Description |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | Target crop context (`stage`, `mature`, `matureLocked`, and `renderStage` already reflect the **post-growth** state; supports transactional `data` / `modifiers` / `tooltips` / `setStage` / `setRenderStage` edits with per-callback rollback that preserves the growth step itself). |
| `event.source` | `string` | `"NATURAL"` (random tick / sprinkler) or `"FERTILIZER"`. |
| `event.player` | `IPlayer` (nullable) | Fertilizing player (`null` for natural ticks or automated fertilizers). |
| `event.fromStage` | `int` | Logical stage before growth. |
| `event.toStage` | `int` | Logical stage after growth. |
| `event.delta` | `int` | Actual logical stages gained (`toStage - fromStage`). |
| `event.becameMature` | `bool` | `true` if this growth step transitioned the crop from immature to mature. |

### 2.6 `onHarvestPrepare` (`CropHarvestPrepareEvent`)
Fires before mature harvest drops are rolled — **strictly once per harvest** (never repeated per Gain trial). Shared across manual harvest, automated harvest, block breaking, and raking.

| Member | Type | Description |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | Target crop context. |
| `event.source` | `string` | `"HARVEST"` (real player), `"AUTOMATED"` (`null` or `FakePlayer`), `"BREAK"`, or `"RAKE"`. |
| `event.player` | `IPlayer` (nullable) | Operating player, if any. |
| `event.modifiers` | `CropModifiers` | Event-scoped temporary modifiers (`harvestTrials`, `productChance`, `productAmount`). |
| `event.addExtraDrop(IItemStack stack)` | method | Appends a bonus drop once for this harvest (not multiplied by Gain trials). |
| `event.extraDrops` | `IItemStack[]` | Read-only snapshot of queued extra drops. |
| `event.resetStage` | `int` (read/write) | Post-harvest growth stage (default `0`; applies to `"HARVEST"` / `"AUTOMATED"` for perennial crops). |
| `event.canceled` / `event.cancel()` | `bool` | For `"HARVEST"` / `"AUTOMATED"`: cancels the entire harvest (no drops, stage unchanged).<br>For `"BREAK"` / `"RAKE"`: suppresses **mature product drops only** without preventing removal. |

### 2.7 `onHarvested` (`CropHarvestedEvent`)
Non-cancelable post-harvest notification after drops are rolled.

| Member | Type | Description |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | Crop context (already reset to `resetStage` for harvest sources). |
| `event.source` | `string` | `"HARVEST"`, `"AUTOMATED"`, `"BREAK"`, or `"RAKE"`. |
| `event.player` | `IPlayer` (nullable) | Operating player, if any. |
| `event.drops` | `IItemStack[]` | Read-only snapshot of all items actually generated. |
| `event.resetStage` | `int` | Stage reset value applied. |

### 2.8 `onRemove` (`CropRemoveEvent`)
Non-cancelable notification fired right before a plant is removed from crop sticks (**never fired on chunk unload**).

| Member | Type | Description |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | Target crop context. |
| `event.reason` | `string` | `"BREAK"`, `"TROWEL"`, `"RAKE"`, `"SOIL_LOST"`, `"OVERTAKE"`, or `"REPLACED"`. |
| `event.player` | `IPlayer` (nullable) | Operating player, if any. |
| `event.modifiers` | `CropModifiers` | Event-scoped temporary modifiers (`seedDropChance`). |
| `event.setSeedDropTag(String key, IData value)` | method | Explicitly attaches an NBT key to the dropped seed (seeds omit `customData` by default to remain stackable). |
| `event.setSeedDropData(IData map)` | method | Explicitly merges an NBT map onto the dropped seed. |

---

## 3. Crop Context: `CropContext` (`event.crop`)

### 3.1 Position, Properties & NBT

| Member | Type | Description |
| :--- | :--- | :--- |
| `world` / `pos` / `x` / `y` / `z` / `dimension` | `IWorld` / `IBlockPos` / `int` | Crop world, block position, coordinates, and dimension ID. |
| `hasSeed` / `plantId` / `soilId` / `crossCrop` | `bool` / `string` | Presence of plant, plant ID, soil ID below, cross-crop state. |
| `growth` / `gain` / `strength` / `analyzed` | `int` / `bool` | Seed genetics and analyzed flag. |
| `stage` / `maxStage` / `growthStages` / `baseGrowthStages` | `int` | Current draft logical stage (`0..maxStage`), max stage index, current **effective** stage count, and plant baseline stage count. |
| `mature` / `matureLocked` / `fertile` | `bool` | Maturity state (honoring mature lock and effective stages), mature-lock flag, and fertility. |
| `renderStage` / `textureCount` | `int` | Current effective texture frame index (`0..textureCount-1`) and total stitched plant textures. |
| `setStage(int stage)` | method | Explicitly sets the logical stage (clamped to `0..maxStage`; `< maxStage` clears mature lock and syncs baseline progress, `>= maxStage` matures and locks immediately; transactional draft, ignored in `onRemove`). |
| `setRenderStage(int frame)` / `clearRenderStage()` | method | Explicitly pins the rendered texture frame (`0..textureCount-1`, without changing logical stage or maturity) or clears the override to restore automatic proportional mapping (transactional and client-synced; ignored in `onRemove`). |
| `tileNbt` | `IData` (**read-only**) | Immutable snapshot of the `TileEntityCrop` NBT (including `ForgeData`, current draft `stage` / `agri_zen_stage`, and `customData`). |
| `data` | `CropData` | Persistent per-crop script data (stored under `agri_zen_data`; never synced to clients). |
| `modifiers` | `CropModifiers` | Persistent per-crop modifiers (saved to disk; never synced to clients). |
| `tooltips` | `CropTooltips` | Named per-crop status lines synced to clients and displayed in HWYLA and The One Probe. |

### 3.2 `CropData` & `CropTooltips`

- **`CropData`** (`event.crop.data`): `getInt`/`setInt`, `getDouble`/`setDouble` (finite only), `getBool`/`setBool`, `getString`/`setString`, `getData`/`setData`, `asData()` (read-only snapshot), `has`, `remove`, `clear`, `empty`.
- **`CropTooltips`** (`event.crop.tooltips`): `set(key, text)`, `get(key)`, `has(key)`, `remove(key)`, `clear()`, `empty`.

### 3.3 Environment & Nearby Player Queries

| Member | Return Type | Description |
| :--- | :--- | :--- |
| `light` / `skyLight` / `blockLight` | `int` | Combined, sky, and block light levels. |
| `raining` / `thundering` / `canSeeSky` | `bool` | Weather and sky visibility. |
| `worldTime` / `dayTime` / `daytime` | `long` / `long` / `bool` | World ticks, time of day (`0..23999`), and daytime flag. |
| `biomeId` / `temperature` / `rainfall` / `redstonePower` | `string` / `float` / `int` | Biome ID, climate values, and neighboring redstone power. |
| `countBlocks(IIngredient \| PlantStack, x1, y1, z1, x2, y2, z2)` | `int` | Counts matching blocks in a relative box (max volume 4096 blocks). |
| `nearestPlayer(double radius [, bool includeFake])` | `CropPlayerView` (nullable) | Closest matching player (radius capped at `128`, excludes `FakePlayer`, spectators, and dead players by default; deterministic UUID tie-breaking). |
| `nearbyPlayers(double radius [, bool includeFake])` | `CropPlayerView[]` | All matching players within radius ordered by distance then UUID. |

**`CropPlayerView` properties**: `player` (`IPlayer`), `name`, `uuid`, `distance`, `fake`, `nbt` (read-only full player NBT snapshot), and `forgeData` (read-only `ForgeData` shortcut).

---

## 4. Modifiers & Evaluation Pipeline (`CropModifiers`)

Both `event.crop.modifiers` (persistent) and `event.modifiers` (event-scoped temporary) share the exact same named API. Setting the same `name` replaces its previous value instead of stacking:

| Target | Methods (optional trailing `int priority`, default `0`) | Baseline & Clamp |
| :--- | :--- | :--- |
| Growth Chance | `setGrowthChance(name, op, value [, priority])`<br>`removeGrowthChance(name)` / `hasGrowthChance(name)` | `growthChanceBase + growth * growthChanceBonus`, clamped to `0.0..1.0` |
| Growth Stages (persistent only) | `setGrowthStages(name, op, value [, priority])`<br>`removeGrowthStages(name)` / `hasGrowthStages(name)` | Plant `baseStages`, floored and clamped to `1..64` (**allowed only on persistent `event.crop.modifiers`**; calling on temporary `event.modifiers` throws and rolls back that callback) |
| Harvest Trials | `setHarvestTrials(name, op, value [, priority])`<br>`removeHarvestTrials(name)` / `hasHarvestTrials(name)` | `(gain + 3) / 3`, floored and clamped to `0..64` |
| Product Chance | `setProductChance(productId \| index, name, op, value [, priority])`<br>`removeProductChance(productId \| index, name)` / `hasProductChance(...)` | Product's base `chance`, clamped to `0.0..1.0` (can activate `0.0` products) |
| Product Amount | `setProductAmount(productId \| index, name, op, value [, priority])`<br>`removeProductAmount(productId \| index, name)` / `hasProductAmount(...)` | Rolled `[min, max]` count per trial, floored and clamped to `0..256` |
| Seed Drop Chance | `setSeedDropChance(name, op, value [, priority])`<br>`removeSeedDropChance(name)` / `hasSeedDropChance(name)` | `seedDropChanceBase + stage * seedDropChanceBonus`, clamped to `0.0..1.0` |
| General | `remove(name)` / `clear()` / `empty` | Removes all modifiers matching `name` across targets, or clears all |

- **Operations (`op`)**: `"SET"`, `"ADD"`, `"MULTIPLY"` (case-insensitive).
- **Fixed Pipeline**: `base → SET (highest priority wins; temporary beats persistent on ties; latest order wins ties) → ADD (sum) → MULTIPLY (product) → clamp`.

---

## 5. Dynamic Growth Stages, Progress Conversion & Texture Decoupling

AgriCraft Zen++ lets you set a plant's default logical stage count (`1..64`) at startup via `PlantBuilder.growthStages(int)` and adjust individual crops dynamically at runtime via persistent `event.crop.modifiers.setGrowthStages(...)` (`1..64`). The resulting `effectiveStages` drives growth stepping, maturity checks, harvesting, debugger output, HWYLA / The One Probe progress percentages, and ComputerCraft / OpenComputers (`getGrowthStage`).

Changes to `setGrowthStages` / `removeGrowthStages` / `setStage` / `setRenderStage` take effect immediately on the callback's draft snapshot (so subsequent reads of `event.crop.growthStages`, `stage`, `mature`, and `renderStage` in the same listener see updated values), and roll back atomically if the listener throws an exception.

### 5.1 Progress Conversion & Mature Lock Rules (Split at `baseStages`)

When a crop's `effectiveStages` changes, its progress follows three deterministic rules (examples below use 1-based display steps — on an 8-stage plant, `stage = 5` is `6/8 = 75%` and `stage = 7` is `8/8` Mature):

| Zone / State | Rule | Example (`baseStages = 8`) |
| :--- | :--- | :--- |
| **Mature Lock (No Regression)** | Once mature, a crop locks into maturity and stays mature regardless of subsequent `effectiveStages` increases or decreases. | `8/8 → 4/4 → 8/8`, `8/8 → 12/12` |
| **Penalty Zone (`effectiveStages >= baseStages`)** | Immature crops track **exact absolute steps** so adding stages genuinely acts as a penalty; if progress grew past `baseStages` while penalized, removing the penalty **matures and locks immediately**. | `6/8 → 6/12 → 6/8`; growing to `10/12` then removing the penalty back to `8` matures & locks immediately (`8/8`) |
| **Shrink Zone (`1 < effectiveStages < baseStages`)** | Immature crops scale proportionally (floored, so shrinking with `effectiveStages > 1` never matures prematurely) while preserving internal canonical progress for **lossless restoration**; growing while shrunk scales proportionally and triggers mature lock upon reaching full. | `6/8 → 3/4 → 6/8` (lossless); `7/8 → 3/4` stays immature and restores to `7/8`; growing `+1` at `3/4` reaches `4/4` (locked mature) and stays `8/8` on restore |
| **Single-Stage (`effectiveStages == 1`)** | Immediately matures and locks mature. | `1/8 → 1/1` (immediately mature & locked) |

**Mature Lock Clearing ("Explicit Downgrade Unlocks")**:
- Normal harvest reset when `resetStage < maxStage` (`resetStage == maxStage` keeps the lock);
- Clipping with `ItemClipper` (reduces stage by 1);
- Transplanting with `ItemTrowel` when `trowelDebuff > 0` (`trowelDebuff == 0` with preserved state keeps both mature lock and lossless progress);
- Script calls to `event.crop.setStage(n)` where `n < maxStage` (`n >= maxStage` matures and locks immediately);
- Crop removal or replanting.

### 5.2 Proportional Texture Mapping, Frame Overrides & Lean Sync

- **Automatic Proportional Mapping (No Wrap-Around)**: Logical `stage` maps onto `0 .. textureCount - 1` cleanly:
  - `stage == 0` → frame `0`;
  - `mature == true` or `effectiveStages == 1` → last frame (`textureCount - 1`);
  - intermediate stages → `floor(stage * (textureCount - 1) / (effectiveStages - 1))`.
  - `STEM` rendering no longer hardcodes `stage >= 6` or `Constants.MATURE`, rising smoothly and rendering fruit at visual maturity for any stage or texture count.
- **Optional Per-Crop Frame Override**: Call `event.crop.setRenderStage(frame)` to pin visual rendering to a specific frame in `plant_textures` without altering logical stage or maturity, and `event.crop.clearRenderStage()` to resume automatic mapping. All frames must still be declared at startup for atlas stitching.
- **Lean Client Sync & Legacy Saves**:
  - Update packets sync only `tooltips` and visual stage metadata (`effectiveStages`, `matureLocked`, `renderStageOverride`) — never `customData`, modifier details, or internal `canonicalStep` — keeping HWYLA (client) and The One Probe (server) strictly aligned.
  - Legacy saves lacking `agri_zen_stage` load cleanly with zero extra overhead, and already-mature legacy crops lock mature automatically the first time a stage modifier is applied.

---

## 6. Per-Crop State Lifecycle & Trowel Transplantation

| Action | `data` / `modifiers` / `tooltips` / Stage State Behavior |
| :--- | :--- |
| Harvest reset (to `resetStage`) | **Preserved** (`data` / `modifiers` / `tooltips` / `renderStageOverride`); unlocks mature lock when `resetStage < maxStage` |
| Save/load & chunk unload/reload | **Preserved** (chunk unload does not fire `onRemove`; mature-locked disk saves automatically align to updated `baseStages` after pack updates) |
| Break & replant, mutation, spread, weed overtake, rake | **Cleared** |
| Trowel (`ItemTrowel`) transplant | **Cleared by default**; override per plant via `.keepDataOnTrowel(true / false)` (the global `Trowel Preserve Script Data` config entry in `config.cfg` is currently `[WIP]`, see `WIP.md`). Carried stage is passed into `onPlant`, allowing scripts to inspect or override it via `event.crop.setStage(...)` |
| Dropped seeds & clippings (`ItemClipping`) | **Omitted by default** so identical seeds stay stackable; opt in explicitly via `onRemove` (`setSeedDropTag` / `setSeedDropData`) and read back in `onPlant` via `event.seedItem` |

---

## 7. Complete Example

```zenscript
import mods.agricraft.Crops;
import mods.agricraft.Plants;

// 1. Global rule: +1 harvest trial for every crop open to the rain
Crops.onHarvestPrepare(function(event) {
    if (event.crop.raining && event.crop.canSeeSky) {
        event.modifiers.setHarvestTrials("rain_bonus", "ADD", 1.0);
    }
});

// 2. Plant-specific rule: 12 decoupled stages + dynamic stage modifiers + Nether Star infusion + hidden drop
Plants.modify("vanilla:wheat_plant")
    .growthStages(12)
    .keepDataOnTrowel(true)
    .product(Plants.product(<minecraft:gold_nugget>, 1, 2, 0.0, true).id("hidden_gold"))
    .onInteract(function(event) {
        if (!isNull(event.heldItem) && event.heldItem.matches(<minecraft:nether_star>)) {
            if (!event.crop.data.getBool("star_infused", false)) {
                event.crop.data.setBool("star_infused", true);
                event.crop.modifiers.setGrowthChance("star", "MULTIPLY", 1.5);
                // Halve effective stages for this crop (scales proportionally and restores losslessly if removed)
                event.crop.modifiers.setGrowthStages("star_speed", "MULTIPLY", 0.5);
                event.crop.tooltips.set("star", "§eStar Infused");
                event.consumeHeldItem(1);
                event.cancel();
            }
        } else if (!isNull(event.heldItem) && event.heldItem.matches(<minecraft:ice>)) {
            // Frost curse: +4 penalty stages and pin visual rendering to frame 2
            event.crop.modifiers.setGrowthStages("frost_curse", "ADD", 4.0);
            event.crop.setRenderStage(2);
            event.crop.tooltips.set("frost", "§bFrost Slowed");
            event.consumeHeldItem(1);
            event.cancel();
        }
    })
    .onHarvestPrepare(function(event) {
        val near = event.crop.nearestPlayer(12.0);
        if (!isNull(near) && !isNull(near.forgeData.memberGet("blessed"))) {
            event.modifiers.setProductChance("hidden_gold", "blessing", "SET", 0.35);
        }
        if (event.crop.data.getBool("star_infused", false)) {
            event.resetStage = 3;
        }
    })
    .onHarvested(function(event) {
        val count = event.crop.data.getInt("harvests", 0) + 1;
        event.crop.data.setInt("harvests", count);
    })
    .register();
```
