package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriProduct;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.PlantProduct")
@ZenDoc("Immutable harvest product definition for a plant. Modifier methods return a new PlantProduct copy.")
public final class PlantProduct {
    private final PlantStack stack;
    private final int min;
    private final int max;
    private final double chance;
    private final boolean required;
    private final String id;
    private final boolean idSpecified;

    PlantProduct(PlantStack stack, int min, int max, double chance, boolean required) {
        this(stack, min, max, chance, required, null, false);
    }

    private PlantProduct(PlantStack stack, int min, int max, double chance, boolean required,
                         String id, boolean idSpecified) {
        this.stack = stack;
        this.min = min;
        this.max = max;
        this.chance = chance;
        this.required = required;
        this.id = id;
        this.idSpecified = idSpecified;
    }

    @ZenMethod
    @ZenDoc("Returns a copy with the given product id (must match [a-z0-9_.-]+), usable by productById and CropModifiers.")
    public PlantProduct id(String value) {
        return new PlantProduct(stack, min, max, chance, required, value, true);
    }

    @ZenMethod
    @ZenDoc("Returns a copy with the given drop probability (0.0 to 1.0).")
    public PlantProduct setChance(double value) {
        return new PlantProduct(stack, min, max, value, required, id, idSpecified);
    }

    @ZenMethod
    @ZenDoc("Returns a copy with the given drop amount range (1 <= min <= max).")
    public PlantProduct amount(int min, int max) {
        return new PlantProduct(stack, min, max, chance, required, id, idSpecified);
    }

    @ZenMethod
    @ZenDoc("Returns a copy with the given required flag.")
    public PlantProduct required(boolean value) {
        return new PlantProduct(stack, min, max, chance, value, id, idSpecified);
    }

    AgriProduct resolve() {
        if (stack == null || min < 1 || max < min || !Double.isFinite(chance) || chance < 0 || chance > 1) {
            throw new IllegalArgumentException("Invalid product stack, amount range, or probability");
        }
        if (idSpecified && !AgriProduct.isValidId(id)) {
            throw new IllegalArgumentException("Product id must match [a-z0-9_.-]+: " + id);
        }
        return new AgriProduct(stack.resolve(), min, max, chance, required, idSpecified ? id : null);
    }
}
