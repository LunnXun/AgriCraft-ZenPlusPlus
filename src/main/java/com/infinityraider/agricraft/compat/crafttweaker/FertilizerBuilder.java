package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.CraftTweakerAPI;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IIngredient;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.FertilizerBuilder")
@ZenDoc("Fluent builder for defining a preset fertilizer during startup. Requires item(), growthTick(), and register().")
public final class FertilizerBuilder {
    private final FertilizerPatch patch;
    private final FertilizerScriptRegistry registry;
    private boolean closed;
    private boolean valid = true;

    FertilizerBuilder(String id) {
        this(id, FertilizerScriptRegistry.INSTANCE);
    }

    FertilizerBuilder(String id, FertilizerScriptRegistry registry) {
        patch = new FertilizerPatch(id);
        this.registry = registry;
        if (id == null || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || id.contains("..")) {
            invalid("Fertilizer id must be a namespaced lowercase identifier without parent directory segments");
        }
    }

    @ZenMethod
    @ZenDoc("Sets the fertilizer item or ore-dict ingredient (required).")
    public FertilizerBuilder item(IIngredient ingredient) {
        if (open()) {
            if (ingredient == null) invalid("Fertilizer item must not be null");
            else patch.item = new PlantStack(ingredient);
        }
        return this;
    }

    @ZenMethod
    @ZenDoc("Enables the standard growth-tick preset effect when applied to a crop (required).")
    public FertilizerBuilder growthTick() { if (open()) patch.growthTick = true; return this; }

    @ZenMethod
    @ZenDoc("Sets whether this fertilizer can trigger cross-crop mutations.")
    public FertilizerBuilder canTriggerMutation(boolean value) { if (open()) patch.canTriggerMutation = value; return this; }

    @ZenMethod
    @ZenDoc("Sets how many items are consumed per use (must be >= 1).")
    public FertilizerBuilder consume(int amount) {
        if (!open()) return this;
        if (amount < 1) invalid("Fertilizer consumption must be positive");
        else patch.consume = amount;
        return this;
    }

    @ZenMethod
    @ZenDoc("Sets the particle effect preset (currently only \"bonemeal\" is supported).")
    public FertilizerBuilder particle(String value) {
        if (!open()) return this;
        if (value == null || !"bonemeal".equalsIgnoreCase(value.trim())) invalid("Only the bonemeal particle preset is supported");
        else patch.particle = value.trim().toLowerCase(java.util.Locale.ROOT);
        return this;
    }

    @ZenMethod
    @ZenDoc("Finalizes and registers this fertilizer definition.")
    public void register() {
        if (!open()) return;
        closed = true;
        patch.origin = CraftTweakerAPI.getScriptFileAndLine();
        if (patch.item == null) invalid("Fertilizer item is required");
        if (!patch.growthTick) invalid("growthTick() is required");
        if (valid) registry.submit(patch);
        else FertilizerScriptRegistry.log("Skipping invalid fertilizer definition: " + patch.id);
    }

    private boolean open() {
        if (closed) { FertilizerScriptRegistry.log("Fertilizer builder already registered: " + patch.id); return false; }
        return true;
    }

    private void invalid(String message) { valid = false; FertilizerScriptRegistry.log(patch.id + ": " + message); }
}
