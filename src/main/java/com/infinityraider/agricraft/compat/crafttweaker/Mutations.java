package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Mutations")
@ZenDoc("Entry point for creating or modifying AgriCraft crop mutations during startup.")
public final class Mutations {
    private Mutations() { }

    @ZenMethod
    @ZenDoc("Starts a builder for a new mutation with a namespaced lowercase id (e.g. \"pack:my_mutation\"). Finish with .register().")
    public static MutationBuilder create(String id) { return new MutationBuilder(id, true); }

    @ZenMethod
    @ZenDoc("Starts a builder that patches an existing mutation with the given namespaced id. Finish with .register().")
    public static MutationBuilder modify(String id) { return new MutationBuilder(id, false); }
}
