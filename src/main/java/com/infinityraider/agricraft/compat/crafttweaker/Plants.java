package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IIngredient;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Plants")
@ZenDoc("Entry point for creating or modifying AgriCraft plants and constructing stack, product, and condition values during startup.")
public final class Plants {
    private Plants() {
    }

    @ZenMethod
    @ZenDoc("Starts a builder for a new plant definition with the given lowercase plant id. Finish with .register().")
    public static PlantBuilder create(String id) {
        return new PlantBuilder(id, true);
    }

    @ZenMethod
    @ZenDoc("Starts a builder that patches an existing plant definition with the given plant id. Finish with .register().")
    public static PlantBuilder modify(String id) {
        return new PlantBuilder(id, false);
    }

    @ZenMethod
    @ZenDoc("Wraps a static IItemStack or IOreDictEntry into a configurable PlantStack matcher.")
    public static PlantStack stack(IIngredient ingredient) {
        return new PlantStack(ingredient);
    }

    @ZenMethod
    @ZenDoc("Creates a plant harvest product from an item or ore-dict entry (1 <= min <= max, 0.0 <= chance <= 1.0).")
    public static PlantProduct product(IIngredient ingredient, int min, int max, double chance, boolean required) {
        return product(stack(ingredient), min, max, chance, required);
    }

    @ZenMethod
    @ZenDoc("Creates a plant harvest product from a configured PlantStack (1 <= min <= max, 0.0 <= chance <= 1.0).")
    public static PlantProduct product(PlantStack stack, int min, int max, double chance, boolean required) {
        return new PlantProduct(stack, min, max, chance, required);
    }

    @ZenMethod
    @ZenDoc("Creates a growth condition requiring at least 'amount' matching blocks within the relative box [x1..x2, y1..y2, z1..z2].")
    public static PlantCondition condition(IIngredient ingredient, int amount,
                                           int x1, int y1, int z1, int x2, int y2, int z2) {
        return condition(stack(ingredient), amount, x1, y1, z1, x2, y2, z2);
    }

    @ZenMethod
    @ZenDoc("Creates a growth condition from a configured PlantStack within the relative box [x1..x2, y1..y2, z1..z2].")
    public static PlantCondition condition(PlantStack stack, int amount,
                                           int x1, int y1, int z1, int x2, int y2, int z2) {
        return new PlantCondition(stack, amount, x1, y1, z1, x2, y2, z2);
    }
}
