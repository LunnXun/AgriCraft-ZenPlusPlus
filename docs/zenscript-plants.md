# AgriCraft Zen++ plant scripts

AgriCraft Zen++ loads the normal JSON plants first. CraftTweaker then records plant operations, and AgriCraft applies them once during startup before the final plant, mutation, and API registries are built.

Scripts are startup configuration. They are not re-applied by a later CraftTweaker reload, and the server and client must start with the same scripts and texture resources.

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

## Plant settings

The builder exposes the JSON plant fields through these methods:

- Text: `name`, `seedName`, `description`, `descriptionTranslation`, `clearDescriptionTranslations`
- Items and requirements: `seed`, `addSeed`, `setSeeds`, `setSeedStacks`, `clearSeeds`, `product`, `addProduct`, `setProducts`, `clearProducts`, `soil`, `addSoil`, `setSoils`, `clearSoils`, `condition`, `addCondition`, `setConditions`, `clearConditions`
- Growth and drops: `growthChance`, `growthBonus`, `bonemeal`, `tier`, `weedable`, `aggressive`, `spreadChance`, `spawnChance`, `grassDropChance`, `seedDropChance`, `seedDropBonus`, `enabled`
- Requirements and rendering: `minLight`, `maxLight`, `renderType`, `seedTexture`, `plantTextures`, `texture`

Textures use resource identifiers without `.png`, for example `example:blocks/iron_plant/0`. A plant can have 1 to 16 growth stages. The built-in JSON plants continue to use their usual eight wheat stages where no custom texture is supplied.

`renderType` accepts `hash` and `cross` (case insensitive). New plants are enabled, use their id as their name, and use `<id> Seeds` as their seed name. Their description and all item, soil, product, and condition lists start empty. Growth chance is `0.9`, growth bonus is `0.025`, bonemeal is enabled, and tier is `1`. Weedable and aggressive are false; spread chance is `0.1`, spawn and grass drop chances are `0`, seed drop chance is `1`, and seed drop bonus is `0`. Light defaults to `10..16`, rendering to `hash`, and textures to the vanilla wheat seed and eight wheat stages. Add a soil before attempting to plant the new crop.

## Failure and ordering rules

Operations are staged per CraftTweaker loader. A loader that aborts, fails, or reports a script error loses all of its plant operations. Successful loaders are committed in completion order; operations within one loader retain script execution order. An invalid operation is skipped while earlier valid plants remain available.

The `syntax` command only checks scripts. It does not create plant operations.

## Resources and multiplayer

Script plants are not written into `config/agricraft/json/defaults`. A client receives the final `AgriPlant` data through AgriCraft's existing synchronization, but textures are part of the startup texture atlas. Put the same `.zs` files and texture assets on the server and client before launching both sides.
