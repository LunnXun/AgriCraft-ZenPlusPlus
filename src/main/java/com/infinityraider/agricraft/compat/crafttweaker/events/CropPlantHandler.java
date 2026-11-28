package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropPlantHandler")
@ZenDoc("Callback interface for CropPlantEvent listeners.")
@FunctionalInterface
public interface CropPlantHandler {
    @ZenDoc("Handles a crop planting event.")
    void handle(CropPlantEvent event);
}
