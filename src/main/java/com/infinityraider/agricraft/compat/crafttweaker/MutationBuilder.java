package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.CraftTweakerAPI;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.MutationBuilder")
@ZenDoc("Fluent builder for defining or modifying a crop mutation during startup. Must finish with .register().")
public final class MutationBuilder {
    private final MutationPatch patch;
    private final MutationScriptRegistry registry;
    private boolean closed;
    private boolean valid = true;

    MutationBuilder(String id, boolean create) {
        this(id, create, MutationScriptRegistry.INSTANCE);
    }

    MutationBuilder(String id, boolean create, MutationScriptRegistry registry) {
        patch = new MutationPatch(id, create);
        this.registry = registry;
        if (id == null || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || id.contains("..")) {
            invalid("Mutation id must be a namespaced lowercase identifier without parent directory segments");
        }
    }

    @ZenMethod
    @ZenDoc("Sets the child plant id produced by this mutation.")
    public MutationBuilder child(String id) { if (text(id)) patch.child = id; return this; }

    @ZenMethod
    @ZenDoc("Sets the two parent plant ids required for this mutation.")
    public MutationBuilder parents(String parent1, String parent2) {
        if (text(parent1) && text(parent2)) { patch.parent1 = parent1; patch.parent2 = parent2; }
        return this;
    }

    @ZenMethod
    @ZenDoc("Sets the mutation probability (0.0 to 1.0).")
    public MutationBuilder chance(double value) {
        if (!open()) return this;
        if (!Double.isFinite(value) || value < 0 || value > 1) invalid("Probability must be between 0 and 1");
        else patch.chance = value;
        return this;
    }

    @ZenMethod
    @ZenDoc("Enables or disables this mutation.")
    public MutationBuilder enabled(boolean value) { if (open()) patch.enabled = value; return this; }

    @ZenMethod
    @ZenDoc("Finalizes and submits this mutation definition or patch.")
    public void register() {
        if (!open()) return;
        closed = true;
        patch.origin = CraftTweakerAPI.getScriptFileAndLine();
        if (valid) registry.submit(patch);
        else MutationScriptRegistry.log("Skipping invalid mutation definition: " + patch.id);
    }

    private boolean open() {
        if (closed) { MutationScriptRegistry.log("Mutation builder already registered: " + patch.id); return false; }
        return true;
    }

    private boolean text(String value) {
        if (!open()) return false;
        if (value == null || value.trim().isEmpty()) { invalid("Plant id must not be empty"); return false; }
        return true;
    }

    private void invalid(String message) { valid = false; MutationScriptRegistry.log(patch.id + ": " + message); }
}
