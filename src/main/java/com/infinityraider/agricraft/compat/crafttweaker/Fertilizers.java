package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Fertilizers")
public final class Fertilizers {
    private Fertilizers() { }

    @ZenMethod public static FertilizerBuilder create(String id) { return new FertilizerBuilder(id); }
}
