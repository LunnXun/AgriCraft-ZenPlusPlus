package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropGrowthCheckHandler")
@ZenDoc("Callback interface for CropGrowthCheckEvent listeners.")
@FunctionalInterface
public interface CropGrowthCheckHandler {
    @ZenDoc("Handles a crop growth check event.")
    void handle(CropGrowthCheckEvent event);
}
