package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropHarvestPrepareHandler")
@ZenDoc("Callback interface for CropHarvestPrepareEvent listeners.")
@FunctionalInterface
public interface CropHarvestPrepareHandler {
    @ZenDoc("Handles a pre-harvest crop event.")
    void handle(CropHarvestPrepareEvent event);
}
