package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Fertilizers")
@ZenDoc("Entry point for defining preset AgriCraft fertilizers during startup.")
public final class Fertilizers {
    private Fertilizers() { }

    @ZenMethod
    @ZenDoc("Starts a builder for a new preset fertilizer with a namespaced lowercase id (e.g. \"pack:super_meal\"). Finish with .register().")
    public static FertilizerBuilder create(String id) { return new FertilizerBuilder(id); }
}
