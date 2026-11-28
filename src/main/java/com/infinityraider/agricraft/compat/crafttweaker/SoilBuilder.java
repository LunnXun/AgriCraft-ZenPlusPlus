package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriStack;
import crafttweaker.CraftTweakerAPI;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IIngredient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.SoilBuilder")
@ZenDoc("Fluent builder for defining or modifying an AgriCraft soil during startup. Must finish with .register().")
public final class SoilBuilder {
    private final SoilPatch patch;
    private final SoilScriptRegistry registry;
    private final List<Runnable> conversions = new ArrayList<>();
    private boolean closed;
    private boolean valid = true;

    SoilBuilder(String id, boolean create) {
        this(id, create, SoilScriptRegistry.INSTANCE);
    }

    SoilBuilder(String id, boolean create, SoilScriptRegistry registry) {
        patch = new SoilPatch(id, create);
        this.registry = registry;
        if (id == null || !id.matches("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+") || id.contains("..")) {
            invalid("Soil id must be a lowercase identifier without parent directory segments");
        }
    }

    @ZenMethod
    @ZenDoc("Sets the display name of this soil.")
    public SoilBuilder name(String value) { if (text(value)) patch.name = value; return this; }

    @ZenMethod
    @ZenDoc("Enables or disables this soil definition.")
    public SoilBuilder enabled(boolean value) { if (open()) patch.enabled = value; return this; }

    @ZenMethod
    @ZenDoc("Alias of addVariant(ingredient). Adds a block/item variant matching this soil.")
    public SoilBuilder variant(IIngredient ingredient) { return addVariant(new PlantStack(ingredient)); }

    @ZenMethod
    @ZenDoc("Adds a block/item or ore-dict variant matching this soil.")
    public SoilBuilder addVariant(IIngredient ingredient) { return addVariant(new PlantStack(ingredient)); }

    @ZenMethod
    @ZenDoc("Alias of addVariant(stack). Adds a configured PlantStack variant matching this soil.")
    public SoilBuilder variant(PlantStack stack) { return addVariant(stack); }

    @ZenMethod
    @ZenDoc("Adds a configured PlantStack variant matching this soil.")
    public SoilBuilder addVariant(PlantStack stack) {
        if (open()) conversions.add(() -> {
            AgriStack value = stack.resolve();
            patch.variantOperations.add(values -> values.add(value));
        });
        return this;
    }

    @ZenMethod
    @ZenDoc("Replaces all soil variants with the given item or ore-dict entries.")
    public SoilBuilder setVariants(IIngredient... ingredients) {
        clearVariants();
        if (ingredients == null) invalid("Variant array must not be null");
        else Arrays.stream(ingredients).forEach(this::addVariant);
        return this;
    }

    @ZenMethod
    @ZenDoc("Replaces all soil variants with the given PlantStack entries.")
    public SoilBuilder setVariantStacks(PlantStack... stacks) {
        clearVariants();
        if (stacks == null) invalid("Variant array must not be null");
        else Arrays.stream(stacks).forEach(this::addVariant);
        return this;
    }

    @ZenMethod
    @ZenDoc("Removes all soil variants.")
    public SoilBuilder clearVariants() {
        if (open()) conversions.add(() -> patch.variantOperations.add(List::clear));
        return this;
    }

    @ZenMethod
    @ZenDoc("Finalizes and submits this soil definition or patch.")
    public void register() {
        if (!open()) return;
        closed = true;
        for (Runnable conversion : conversions) {
            try { conversion.run(); }
            catch (RuntimeException e) { invalid(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()); }
        }
        patch.origin = CraftTweakerAPI.getScriptFileAndLine();
        if (valid) registry.submit(patch);
        else SoilScriptRegistry.log("Skipping invalid soil definition: " + patch.id);
    }

    private boolean open() {
        if (closed) { SoilScriptRegistry.log("Soil builder already registered: " + patch.id); return false; }
        return true;
    }

    private boolean text(String value) {
        if (!open()) return false;
        if (value == null) { invalid("Text value must not be null"); return false; }
        return true;
    }

    private void invalid(String message) { valid = false; SoilScriptRegistry.log(patch.id + ": " + message); }
}
