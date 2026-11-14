package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IIngredient;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Plants")
public final class Plants {
    private Plants() {
    }

    @ZenMethod
    public static PlantBuilder create(String id) {
        return new PlantBuilder(id, true);
    }

    @ZenMethod
    public static PlantBuilder modify(String id) {
        return new PlantBuilder(id, false);
    }

    @ZenMethod
    public static PlantStack stack(IIngredient ingredient) {
        return new PlantStack(ingredient);
    }

    @ZenMethod
    public static PlantProduct product(IIngredient ingredient, int min, int max, double chance, boolean required) {
        return product(stack(ingredient), min, max, chance, required);
    }

    @ZenMethod
    public static PlantProduct product(PlantStack stack, int min, int max, double chance, boolean required) {
        return new PlantProduct(stack, min, max, chance, required);
    }

    @ZenMethod
    public static PlantCondition condition(IIngredient ingredient, int amount,
                                           int x1, int y1, int z1, int x2, int y2, int z2) {
        return condition(stack(ingredient), amount, x1, y1, z1, x2, y2, z2);
    }

    @ZenMethod
    public static PlantCondition condition(PlantStack stack, int amount,
                                           int x1, int y1, int z1, int x2, int y2, int z2) {
        return new PlantCondition(stack, amount, x1, y1, z1, x2, y2, z2);
    }
}
