package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Soils")
public final class Soils {
    private Soils() { }

    @ZenMethod public static SoilBuilder create(String id) { return new SoilBuilder(id, true); }
    @ZenMethod public static SoilBuilder modify(String id) { return new SoilBuilder(id, false); }
}
