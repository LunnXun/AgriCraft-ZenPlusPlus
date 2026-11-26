package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropGrowthCheckHandler")
@FunctionalInterface
public interface CropGrowthCheckHandler {
    void handle(CropGrowthCheckEvent event);
}
