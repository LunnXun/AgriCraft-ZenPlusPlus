package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriProduct;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.PlantProduct")
public final class PlantProduct {
    private final PlantStack stack;
    private final int min;
    private final int max;
    private final double chance;
    private final boolean required;

    PlantProduct(PlantStack stack, int min, int max, double chance, boolean required) {
        this.stack = stack;
        this.min = min;
        this.max = max;
        this.chance = chance;
        this.required = required;
    }

    AgriProduct resolve() {
        if (stack == null || min < 1 || max < min || !Double.isFinite(chance) || chance < 0 || chance > 1) {
            throw new IllegalArgumentException("Invalid product stack, amount range, or probability");
        }
        return new AgriProduct(stack.resolve(), min, max, chance, required);
    }
}
