# AgriCraft Zen++ scripts

AgriCraft Zen++ loads the normal JSON data first. CraftTweaker then records script operations, and AgriCraft applies them once during startup before the final soil, plant, mutation, and API registries are built.

Scripts are startup configuration. They are not re-applied by a later CraftTweaker reload, and the server and client must start with the same scripts and texture resources.

## JSON files

Bundled defaults are extracted only when `config/agricraft/json` does not exist. Once that directory exists, loading JSON is read-only: edited files keep their contents and formatting, and deleted files or subdirectories are not restored. An empty `json` directory is also preserved, so removing only `json/defaults` allows a script-only setup.

To regenerate all bundled defaults, remove the entire `config/agricraft/json` directory before starting the game. Mod updates do not automatically add new default files to an existing directory. The old `Enable JSON Writeback` setting is no longer used.

Client caches of server-synchronized JSON use `config/agricraft/cache/json` and do not write into the local JSON definitions directory.

## Basic definition

```zenscript
import mods.agricraft.Plants;

Plants.create("example:iron_plant")
    .name("Iron Plant")
    .seedName("Iron Seeds")
    .description("Produces iron.")
    .seed(<minecraft:wheat_seeds>)
    .soil("farmland_soil")
    .condition(<ore:blockIron>, 1, 0, -2, 0, 0, -2, 0)
    .product(<minecraft:iron_ingot>, 1, 2, 1.0, true)
    .growthChance(0.9)
    .growthBonus(0.025)
    .texture(
        "agricraft:items/seeds_iron",
        "agricraft:blocks/iron_plant/0",
        "agricraft:blocks/iron_plant/1"
    )
    .register();
```

`create(id)` starts from explicit AgriCraft defaults. If the id already exists in JSON, the script definition replaces that JSON plant. `modify(id)` requires an existing JSON or script plant and retains every field that the builder does not set.

```zenscript
Plants.modify("example:iron_plant")
    .growthChance(0.8)
    .product(<minecraft:iron_ingot>, 1, 1, 1.0, true)
    .register();
```

Every builder must end with `register()`. A builder cannot be submitted twice.

## Soil scripts

Soils can be created or modified by id. Variants are block or item matches, and the list methods have the same append, replace, and clear behavior as plant lists.

```zenscript
import mods.agricraft.Soils;

Soils.create("example:rich_soil")
    .name("Rich Soil")
    .variant(<minecraft:farmland>)
    .variant(<minecraft:dirt>)
    .register();

Soils.modify("dirt_soil")
    .name("Garden Soil")
    .enabled(true)
    .register();
```

Available methods are `create`, `modify`, `name`, `enabled`, `variant`, `addVariant`, `setVariants`, `setVariantStacks`, and `clearVariants`. New soils start with no variants; add at least one valid variant. `modify` retains the existing variants unless you replace or clear them.

## Mutation scripts

Mutations use explicit namespaced ids and two parent plants, matching the existing AgriCraft mutation engine.

```zenscript
import mods.agricraft.Mutations;

Mutations.create("example:iron_mutation")
    .child("example:iron_plant")
    .parents("example:parent_a", "example:parent_b")
    .chance(0.5)
    .register();
```

`modify(id)` retains fields that are not set. The available fields are `child`, `parents`, `chance`, and `enabled`. Existing JSON mutations receive stable ids from their path, such as `mod_Botania/mutations/botania_black_mutation.json` becoming `botania:botania_black_mutation`.

## Fertilizer scripts

Fertilizers are runtime adapters, so they use `create` and do not modify JSON.

```zenscript
import mods.agricraft.Fertilizers;

Fertilizers.create("example:gold_fertilizer")
    .item(<minecraft:gold_nugget>)
    .growthTick()
    .canTriggerMutation(true)
    .consume(1)
    .particle("bonemeal")
    .register();
```

`growthTick()` is required and invokes the existing crop fertilizer path. `canTriggerMutation` controls cross-crop use, `consume` controls the number of items removed after successful application, and the first release supports the `bonemeal` particle preset. Creative players do not consume items. Scripted adapters are registered after built-in and mod adapters, so they have the highest matching priority.

## Lists and stacks

The singular methods append to a list: `seed`, `addSeed`, `product`, `addProduct`, `soil`, `addSoil`, `condition`, and `addCondition`.

The `setSeeds`, `setSeedStacks`, `setProducts`, `setSoils`, and `setConditions` methods replace the complete list. The corresponding `clear...` methods empty it. Calls are applied in script order, so a later call can replace or clear an earlier call.

The supported stack inputs are static `IItemStack` values and `IOreDictEntry` values:

```zenscript
Plants.create("example:tagged_plant")
    .seed(Plants.stack(<minecraft:wheat_seeds>).ignoreMeta(false).ignoreTags("Damage"))
    .product(Plants.product(<ore:ingotIron>, 1, 1, 1.0, true))
    .register();
```

Dynamic ingredients, predicates, and transformers are rejected when `register()` resolves the stack. Ore dictionary entries are preserved by name and can be used directly as static stack inputs.

Seed inputs, soil variants, block conditions, and fertilizer inputs match members of the requested ore dictionary entry, not just its first member. JEI cycles the alternatives for soil and the displayed block condition. A crop's produced seed and each harvest product must be a concrete stack: an ore dictionary output uses its first registered member. Use a specific item if the output must not depend on registration order.

## Plant settings

The builder exposes the JSON plant fields through these methods:

- Text: `name`, `seedName`, `description`, `descriptionTranslation`, `clearDescriptionTranslations`
- Items and requirements: `seed`, `addSeed`, `setSeeds`, `setSeedStacks`, `clearSeeds`, `product`, `addProduct`, `setProducts`, `clearProducts`, `soil`, `addSoil`, `setSoils`, `clearSoils`, `condition`, `addCondition`, `setConditions`, `clearConditions`
- Growth and drops: `growthChance`, `growthBonus`, `bonemeal`, `tier`, `weedable`, `aggressive`, `spreadChance`, `spawnChance`, `grassDropChance`, `seedDropChance`, `seedDropBonus`, `enabled`
- Requirements and rendering: `minLight`, `maxLight`, `renderType`, `seedTexture`, `plantTextures`, `texture`

Textures use resource identifiers without `.png`, for example `example:blocks/iron_plant/0`. A plant can have 1 to 16 growth stages. The built-in JSON plants continue to use their usual eight wheat stages where no custom texture is supplied.

`renderType` accepts `hash` and `cross` (case insensitive). New plants are enabled, use their id as their name, and use `<id> Seeds` as their seed name. Their description and all item, soil, product, and condition lists start empty. Growth chance is `0.9`, growth bonus is `0.025`, bonemeal is enabled, and tier is `1`. Weedable and aggressive are false; spread chance is `0.1`, spawn and grass drop chances are `0`, seed drop chance is `1`, and seed drop bonus is `0`. Light defaults to `10..16`, rendering to `hash`, and textures to the vanilla wheat seed and eight wheat stages. Add a soil before attempting to plant the new crop.

Planting into crop sticks requires compatible soil, valid light, all block conditions, and free space above the sticks. An unsuccessful attempt does not consume the seed or empty the trowel.

## Failure and ordering rules

Operations from every domain are staged per CraftTweaker loader. A loader that aborts, fails, or reports a script error loses all of its plant, soil, mutation, and fertilizer operations. Successful loaders are committed in completion order; operations within one loader retain script execution order. An invalid operation is skipped while earlier valid definitions remain available.

The `syntax` command only checks scripts. It does not create plant operations.

## Resources and multiplayer

Script plants are not written into `config/agricraft/json/defaults`. A client receives the final `AgriPlant` data through AgriCraft's existing synchronization, but textures are part of the startup texture atlas. Put the same `.zs` files and texture assets on the server and client before launching both sides.
