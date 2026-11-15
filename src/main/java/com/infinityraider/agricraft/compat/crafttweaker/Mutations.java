package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Mutations")
public final class Mutations {
    private Mutations() { }

    @ZenMethod public static MutationBuilder create(String id) { return new MutationBuilder(id, true); }
    @ZenMethod public static MutationBuilder modify(String id) { return new MutationBuilder(id, false); }
}
