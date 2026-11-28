package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Soils")
@ZenDoc("Entry point for creating or modifying AgriCraft soil definitions during startup.")
public final class Soils {
    private Soils() { }

    @ZenMethod
    @ZenDoc("Starts a builder for a new soil definition with the given lowercase soil id. Finish with .register().")
    public static SoilBuilder create(String id) { return new SoilBuilder(id, true); }

    @ZenMethod
    @ZenDoc("Starts a builder that patches an existing soil definition with the given soil id. Finish with .register().")
    public static SoilBuilder modify(String id) { return new SoilBuilder(id, false); }
}
