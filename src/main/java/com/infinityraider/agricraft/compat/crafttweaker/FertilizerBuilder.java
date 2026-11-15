package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.CraftTweakerAPI;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IIngredient;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.FertilizerBuilder")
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

    @ZenMethod public FertilizerBuilder item(IIngredient ingredient) {
        if (open()) {
            if (ingredient == null) invalid("Fertilizer item must not be null");
            else patch.item = new PlantStack(ingredient);
        }
        return this;
    }

    @ZenMethod public FertilizerBuilder growthTick() { if (open()) patch.growthTick = true; return this; }
    @ZenMethod public FertilizerBuilder canTriggerMutation(boolean value) { if (open()) patch.canTriggerMutation = value; return this; }
    @ZenMethod public FertilizerBuilder consume(int amount) {
        if (!open()) return this;
        if (amount < 1) invalid("Fertilizer consumption must be positive");
        else patch.consume = amount;
        return this;
    }
    @ZenMethod public FertilizerBuilder particle(String value) {
        if (!open()) return this;
        if (value == null || !"bonemeal".equalsIgnoreCase(value.trim())) invalid("Only the bonemeal particle preset is supported");
        else patch.particle = value.trim().toLowerCase(java.util.Locale.ROOT);
        return this;
    }

    @ZenMethod public void register() {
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
